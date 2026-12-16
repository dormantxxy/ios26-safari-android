# iOS 26 Safari 配套轻量后端（Ktor）

自用场景的增强型服务端：为安卓浏览器 App 提供推荐站点、云同步、阅读器内容提取与版本检查。
**服务端是可选增强项**：无后端时客户端按 `docs/API_CONTRACT.md` §4 的降级策略完整可用。

契约与 DTO 来源：[`docs/API_CONTRACT.md`](../docs/API_CONTRACT.md)、[`docs/ApiModels.kt`](../docs/ApiModels.kt)。
本模块源码中的 `data/remote/dto/ApiModels.kt` 是契约 DTO 的复制副本，字段保持一致。

---

## 1. 技术栈（版本锚点：docs/TECH_DECISIONS.md）

| 项 | 版本 |
|---|---|
| Kotlin | 2.0.21 |
| Ktor | 2.3.12（Netty engine） |
| kotlinx.serialization | 1.7.3 |
| OkHttp（安全抓取） | 4.12.0 |
| Jsoup（正文提取/HTML 清洗） | 1.18.3 |
| typesafe config / logback | 1.4.3 / 1.5.16 |
| Gradle Wrapper | 8.9（JVM Target 17） |

---

## 2. 目录结构

```
backend/
├── build.gradle.kts                 # 依赖与 Kotlin/JVM 配置
├── settings.gradle.kts              # Gradle 插件仓库镜像（plugins.gradle.org 不可达时使用）
├── gradlew / gradlew.bat / gradle/  # Gradle 8.9 wrapper
└── src/main/
    ├── kotlin/com/ios26/safari/
    │   ├── Application.kt           # main()+module()，embeddedServer Netty
    │   ├── config/AppConfig.kt      # HOCON + 环境变量配置
    │   ├── plugins/                 # 插件、错误信封、鉴权、限流、请求体限制
    │   ├── routes/                  # 6 个端点，按资源分文件
    │   ├── data/                    # 推荐站点目录、同步仓储、DTO
    │   ├── service/                 # 阅读器提取、SSRF 防护、服务容器
    │   └── util/Time.kt             # ISO 8601 UTC 工具
    └── resources/
        ├── application.conf         # 端口/token/阅读器/限流/版本信息
        └── logback.xml
```

---

## 3. 本地运行

### 环境
- JDK 17 或更高（构建产物 target 17）
- 无需预装 Gradle，使用自带 wrapper（8.9）

### 启动

```bash
cd backend
export API_TOKEN='your-long-random-token-at-least-32-chars'
./gradlew run
# 或构建后直接运行 fat jar
./gradlew shadowJar
java -jar build/libs/safari-backend-all.jar
```

默认监听 `0.0.0.0:8080`。端口/ host 可通过 `PORT` / `HOST` 环境变量或 `application.conf` 的
`ktor.deployment` 覆盖（安卓模拟器联调用 `http://10.0.2.2:8080/v1`）。

### 配置优先级

`环境变量 > application.conf > 代码默认值`

| 环境变量 | 对应配置项 | 说明 |
|---|---|---|
| `PORT` | `ktor.deployment.port` | 监听端口 |
| `HOST` | `ktor.deployment.host` | 监听地址 |
| `API_TOKEN` | `app.token` | Bearer Token，多个用逗号分隔便于轮换 |

> **安全**：`application.conf` 里的默认 token 仅用于本地开发。部署前务必通过 `API_TOKEN` 注入强随机值。

---

## 4. 接口速查（完整定义见 API_CONTRACT.md）

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/v1/health` | 匿名 | 健康检查 |
| GET | `/v1/discover/sites?category=&limit=&offset=` | 匿名 | 推荐站点（内联 SVG 图标） |
| POST | `/v1/sync/pull` | Bearer | 增量拉取（opaque 游标、`hasMore` 翻页） |
| POST | `/v1/sync/push` | Bearer | 增量推送（LWW 冲突、tombstone 软删除） |
| POST | `/v1/reader/extract` | Bearer | 正文清洗与结构化提取 |
| GET | `/v1/updates/latest?platform=android&channel=stable` | 匿名 | 版本更新检查 |

### curl 示例

```bash
BASE=http://127.0.0.1:8080/v1
TOKEN='your-long-random-token-at-least-32-chars'

curl "$BASE/health"
curl "$BASE/discover/sites?category=tech&limit=10"

curl -X POST "$BASE/sync/push" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"deviceId":"d1","changes":[{"id":"b1","resource":"bookmark","deviceId":"d1","updatedAt":"2024-12-17T08:30:00Z","deleted":false,"bookmark":{"title":"Apple","url":"https://www.apple.com"},"history":null}]}'

curl -X POST "$BASE/sync/pull" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"deviceId":"d2","resources":["bookmark","history"],"cursors":{},"limit":500}'

curl -X POST "$BASE/reader/extract" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"url":"https://example.com/article","preferredLanguage":"zh-CN","includeImages":true}'

curl "$BASE/updates/latest?currentVersionCode=3"
```

所有非 2xx 均返回统一错误信封：

```json
{"error":{"code":"VALIDATION_ERROR","message":"...","details":{...},"traceId":"..."}}
```

每个响应头带 `X-Trace-Id`，与日志中的 `traceId` MDC 对应。

---

## 5. 安全实现说明

- **鉴权**：Bearer 静态 Token；SHA-256 摘要 + `MessageDigest.isEqual` 恒定时间比较；
  公开读接口匿名，写接口强制 Token（阅读器强制 Token 主要为抑制滥用/SSRF 面）。
- **SSRF 五重防护**（`service/SsrfGuard.kt`，契约 §8.1）：
  1. scheme 白名单仅 `http`/`https`，拒绝 `userinfo`；
  2. DNS 解析后拒绝回环、私有、链路本地、CGNAT、保留/多播地址，含 IPv4-mapped IPv6 与 6to4/Teredo；
  3. 重定向逐跳重新校验（最多 `maxRedirects` 跳），`SafeDns` 让连接使用与校验同一批 IP，防 DNS rebinding；
  4. 连接/读取/总超时、响应体上限 5 MiB、并发上限 4（配置可调）；
  5. 命中禁止策略一律 `400 VALIDATION_ERROR`，不暴露内部解析细节。
- **HTML 清洗**（契约 §8.2）：Jsoup `Safelist.basic()` 白名单，移除 `script/style/iframe` 与事件属性，
  相对 URL 基于 `finalUrl` 绝对化；客户端仍须用禁用 JS 的本地 WebView 渲染。
- **限流**：按 token/IP 维度，reader 与 sync 独立配额；超限 `429` + `Retry-After`。
- **请求体上限**：写接口 `Content-Length > 1 MiB` 直接 `413`；push 单次最多 1000 条。
- 日志不打印请求头，避免 Token 泄露。

---

## 6. 从自用内存实现升级到生产

当前为**内存实现**，进程重启后同步数据与阅读器缓存丢失。替换为正式存储的位置：

| 组件 | 当前实现 | 生产替换点 |
|---|---|---|
| 云同步 | `data/InMemorySyncRepository.kt` | PostgreSQL 16：`sync_record(owner,resource,id,device_id,updated_at,deleted,payload_json)`；LWW 用 `INSERT ... ON CONFLICT ... WHERE excluded.updated_at > ...` 原子完成；pull 用 `(updated_at,id) > cursor` 复合游标；tombstone 定期清理 |
| 阅读器缓存 | `service/ReaderService.kt` 内 `ConcurrentHashMap` | Redis 7：key = 规范化 URL 的 SHA-256，TTL = `app.reader.cacheTtlSeconds` |
| 推荐站点 | `data/RecommendedSiteCatalog.kt` 内置列表 | PostgreSQL 16 内容表；保持 `query()` 签名不变 |
| 限流 | `plugins/RateLimiting.kt` 内存窗口 | Redis + Lua 原子计数 |
| 版本信息 | `application.conf` 的 `app.update` 段 | CI 发布后写入数据库/配置中心，或直接更新该段 |

部署建议：容器化运行，必须终止 HTTPS（客户端仅通过 HTTPS 传 Token），并限制出站网络以配合 SSRF 防护。

---

## 7. 已知限制

- 阅读器为**简化 Readability**（候选选择器 + 文本长度打分），对复杂页面/动态渲染页面的提取质量有限；
  失败时客户端按契约降级为本地 Readability.js 提取。
- 内存同步仓储不持久化；token 轮换后旧 token 下的数据不会自动迁移。
- `X-Trace-Id` 为契约 §1.4 的"建议"项，成功响应也返回，便于排障。

## 8. 构建故障排查

若构建时报错指向 `~/.gradle/init.gradle` 语法错误（环境预置脚本问题），可用干净 user home 绕开：

```bash
GRADLE_USER_HOME=/tmp/gradle-home-clean ./gradlew build
```

本工程的 `settings.gradle.kts` 已配置插件门户镜像，`build.gradle.kts` 已配置 Maven 镜像；
网络可直连官方仓库时可按需移除这些镜像。
