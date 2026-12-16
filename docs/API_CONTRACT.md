# iOS 26 Safari（Android）— 服务端 API 接口契约（草案）

| 项 | 值 |
|---|---|
| 文档状态 | Draft（Phase 1 接口契约，待主理人评审） |
| 负责人 | 毕联通（backend） |
| 依赖锚点 | `docs/TECH_DECISIONS.md`（唯一版本真相源） |
| 后端框架 | Ktor **2.3.12** + kotlinx.serialization **1.7.3** |
| 客户端网络栈 | Retrofit **2.11.0** / OkHttp **4.12.0** + kotlinx.serialization **1.7.3** converter |
| 存储 | PostgreSQL **16**（同步/推荐源）、Redis **7**（缓存/限流） |
| 命名空间 | `com.ios26.safari` |
| Kotlin 数据模型 | 见 `docs/ApiModels.kt`（本契约的 DTO 唯一来源） |

> **范围声明**：本文仅定义接口契约与数据模型，不包含任何服务端实现代码（路由、插件、仓储等属于 Phase 2）。客户端可直接依据 `ApiModels.kt` 生成 DTO，无需字段名转换。

---

## 1. 通用约定

### 1.1 Base URL 与环境

| 环境 | Base URL | 说明 |
|---|---|---|
| 生产/自用 | `https://safari-api.example.com/v1` | 占位域名，部署时通过配置注入 |
| 本地联调 | `http://10.0.2.2:8080/v1` | 安卓模拟器访问宿主机 |

- 客户端 Retrofit `baseUrl` 必须可配置，且提供**本地模式开关**：关闭后端时所有接口调用被短路，直接使用本地数据。
- 版本前缀固定为 `/v1`；未来不兼容变更通过 `/v2` 并行，不破坏老客户端。

### 1.2 请求/响应约定

- `Content-Type: application/json; charset=utf-8`；请求与响应均为 JSON。
- **字段命名统一 camelCase**，服务端与客户端均使用 kotlinx.serialization 默认命名策略，**不做任何 namingStrategy 转换**（无需 `@SerialName` 注解）。
- **时间格式**：ISO 8601 UTC，形如 `2024-12-17T08:30:00Z`，精度到秒；kotlinx.serialization 侧以 `String` 承载，避免 `Instant` 序列化器配置依赖。
- **ID 约定**：客户端生成 UUID 字符串作为记录主键（便于离线写入与冲突合并）；服务端不重新分配主键。
- 所有响应体（含成功与失败）均为 JSON 对象，不存在空 body 成功响应。

### 1.3 分页与游标

- 列表类接口支持 `limit`（默认见各接口，范围 1–100）与 `offset`。
- 增量同步（§6.2）使用 **opaque 游标**：由服务端基于 `(updatedAt, id)` 复合排序生成，对外表现为字符串，客户端**原样回传，不得自行构造**。首次全量拉取传空串 `""`。

### 1.4  traceId

每个响应（成功与失败）建议在 header 返回 `X-Trace-Id`；错误体 `error.traceId` 与之对应，便于自用排障。

---

## 2. 鉴权方案与取舍

### 2.1 结论

采用 **Bearer API Token（静态令牌）**，按接口分级：`公开读` 与 `需令牌`。

### 2.2 取舍分析

| 方案 | 优点 | 缺点 | 结论 |
|---|---|---|---|
| 全匿名 | 接入最简单 | 同步写入可被任意覆盖；阅读器 URL 抓取沦为开放 SSRF 代理与流量放大器 | ❌ 否决 |
| OAuth2 / 第三方登录 | 标准、可轮换 | 自用单用户无需授权码、refresh、scope 体系，实现与运维成本过高 | ❌ 否决 |
| **Bearer 静态 Token** | 足够隔离写操作、可按 token 限流、客户端实现极简（DataStore 存一个字符串） | 需妥善保管 token；无自动过期 | ✅ **选定** |

### 2.3 使用规则

- 传输：仅 HTTPS；请求头 `Authorization: Bearer <token>`。
- 令牌签发：由服务端管理员生成（自用可命令行/配置导入），支持多 token 并存以便平滑轮换。
- 客户端存储：DataStore（加密首选项优先），**禁止硬编码进 APK 或日志输出**。
- 服务端校验：恒定时间比较（防时序侧信道）；按 token 维度限流。
- 接口分级：

| 接口 | 鉴权 |
|---|---|
| `GET /health`、`GET /discover/sites`、`GET /updates/latest` | 匿名可访问（携带 token 时用于配额，可选） |
| `POST /sync/pull`、`POST /sync/push`、 `POST /reader/extract` | **必须携带有效 token** |

> 说明：阅读器接口强制鉴权的核心原因不是数据敏感，而是**抑制 SSRF/滥用面**；配合限流与 §8 的出站校验形成纵深防御。

---

## 3. 统一错误码规范

### 3.1 错误响应结构（所有非 2xx 一致）

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "url 必须符合 http/https 协议且非空",
    "details": { "field": "url", "reason": "invalid_scheme" },
    "traceId": "b7f3c1a0-9d2e-4f5b-8a11-6c0e2f9d7a33"
  }
}
```

### 3.2 错误码表

| HTTP | `code` | 含义 | 客户端建议处理 |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | 参数/请求体校验失败 | 不重试，修正请求；提示用户 |
| 401 | `UNAUTHORIZED` | 缺少或无效 token | 清除本地 token，提示重新导入 |
| 403 | `FORBIDDEN` | token 无权访问该资源 | 不重试 |
| 404 | `NOT_FOUND` | 资源不存在 | 不重试 |
| 409 | `CONFLICT` | 同步冲突（服务端版本更新） | 按 `conflictWith` 以服务端为准合并 |
| 413 | `PAYLOAD_TOO_LARGE` | 请求体/批量超限 | 拆分批次后重试 |
| 422 | `UNPROCESSABLE_ENTITY` | 语义错误（如正文不可提取） | 不重试，降级为本地提取 |
| 429 | `RATE_LIMITED` | 触发限流 | 指数退避重试；尊重 `Retry-After` |
| 500 | `INTERNAL_ERROR` | 服务端内部错误 | 有限退避重试；降级 |
| 502 | `UPSTREAM_FETCH_FAILED` | 源站抓取失败（阅读器） | 可重试一次；降级 |
| 503 | `SERVICE_UNAVAILABLE` | 依赖不可用/维护中 | 退避重试；进入本地模式 |

---

## 4. 服务端可选：本地降级总策略

设计原则：**后端是增强项，不是依赖项**。无后端或任意请求失败时，App 仍完整可用。

| 能力 | 服务端接口 | 无后端 / 失败时客户端降级 |
|---|---|---|
| 推荐站点 | `GET /discover/sites` | 使用 App 内置默认站点集（随包发布），失败即回落 |
| 隐私报告 | **无接口** | 由客户端本地统计（拦截跟踪器数、请求隐藏等），**数据不上传**，符合隐私设计 |
| 云同步 | `POST /sync/*` | 仅本地 Room；UI 显示"云同步未启用"，禁用同步入口 |
| 阅读器 | `POST /reader/extract` | 本地注入 Readability.js 提取，结构化结果对齐 `ReaderBlock` |
| 版本检查 | `GET /updates/latest` | 跳过检查；或读取编译期配置的静态版本信息 |
| 后端探测 | `GET /health` | 探测失败/超时（建议 2s）即进入本地模式，UI 不阻塞 |

- 客户端 Repository 层应把"网络不可用"视为**正常分支**而非异常，统一返回本地数据源。
- 所有超时、重试、降级开关由客户端配置，本契约不强制参数值。

---

## 5. 接口总览

| # | 路径 | 方法 | 鉴权 | 用途 |
|---|---|---|---|---|
| 0 | `/v1/health` | GET | 匿名 | 后端可用性探测 |
| 1 | `/v1/discover/sites` | GET | 匿名 | 起始页推荐站点（含 SVG 图标） |
| 2 | `/v1/sync/pull` | POST | Token | 拉取书签/历史增量 |
| 3 | `/v1/sync/push` | POST | Token | 推送书签/历史本地变更 |
| 4 | `/v1/reader/extract` | POST | Token | 正文清洗与结构化提取 |
| 5 | `/v1/updates/latest` | GET | 匿名 | 版本更新检查 |

---

## 6. 接口详情

### 6.0 后端健康检查

- **路径**：`GET /v1/health`
- **鉴权**：匿名
- **请求参数**：无
- **响应 200** `HealthResponse`

```json
{ "status": "ok", "serverTime": "2024-12-17T08:30:00Z", "version": "1.0.0" }
```

- **状态码**：`200` 正常；`503` 依赖异常（返回错误体）。
- **降级**：超时或任意非 2xx → 客户端进入本地模式。

---

### 6.1 推荐站点列表

- **路径**：`GET /v1/discover/sites`
- **鉴权**：匿名（携带 token 时用于配额）
- **请求参数（query）**：

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `category` | String | 否 | 全部 | 分类过滤，见下方枚举 |
| `limit` | Int | 否 | 20 | 1–100 |
| `offset` | Int | 否 | 0 | ≥0 |

- `category` 枚举：`news` / `tech` / `dev` / `design` / `reading` / `product` / `science`；未知值按 400 处理。
- **响应 200** `RecommendedSitesResponse`

```json
{
  "items": [
    {
      "id": "site_apple",
      "title": "Apple",
      "url": "https://www.apple.com",
      "category": "tech",
      "iconSvg": "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 64 64\">...</svg>",
      "iconUrl": "https://cdn.example.com/icons/apple.svg",
      "description": "官方网站"
    }
  ],
  "total": 12,
  "fetchedAt": "2024-12-17T08:30:00Z"
}
```

- **状态码**：`200` 成功；`400 VALIDATION_ERROR`；`503 SERVICE_UNAVAILABLE`。
- **示例请求**：`GET /v1/discover/sites?category=tech&limit=20&offset=0`
- **降级**：请求失败 → 加载 App 内置默认站点集（含内置 SVG 图标）。
- **安全提示**：`iconSvg` 为服务端清洗后的可信 SVG（已移除 `<script>`、`on*` 事件、`foreignObject`）。客户端**禁止将 SVG 以 HTML 形式注入 WebView**，应使用 SVG 图片库渲染。

---

### 6.2 云同步（书签 / 历史）

采用统一的"记录流 + 按 `resource` 区分"协议。`resource` 取值：`bookmark` / `history`。删除采用 tombstone（`deleted=true`）。

#### 6.2.1 拉取增量

- **路径**：`POST /v1/sync/pull`
- **鉴权**：必须 Bearer Token
- **请求体** `SyncPullRequest`

```json
{
  "deviceId": "d3f1a9c0-7b2e-4a11-9c33-0e5d8a7b6f10",
  "resources": ["bookmark", "history"],
  "cursors": {
    "bookmark": "",
    "history": "2024-12-01T00:00:00Z|h_8f21"
  },
  "limit": 500
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `deviceId` | String | 是 | 发起设备 UUID，用于统计与冲突追溯 |
| `resources` | List<String> | 是 | 至少一个，取值 `bookmark`/`history` |
| `cursors` | Map<String,String> | 否 | key=resource；value 为空串表示全量，否则传上一次的 `nextCursor` |
| `limit` | Int | 否 | 默认 500，1–1000 |

- **响应 200** `SyncPullResponse`

```json
{
  "changes": {
    "bookmark": {
      "items": [
        {
          "id": "b_1a2b",
          "resource": "bookmark",
          "deviceId": "device-A",
          "updatedAt": "2024-12-17T08:30:00Z",
          "deleted": false,
          "bookmark": {
            "title": "Apple",
            "url": "https://www.apple.com",
            "folder": "常用",
            "dateAdded": "2024-12-01T09:00:00Z",
            "faviconUrl": "https://www.apple.com/favicon.ico"
          },
          "history": null
        }
      ],
      "nextCursor": "2024-12-17T08:30:00Z|b_1a2b",
      "hasMore": false
    },
    "history": {
      "items": [],
      "nextCursor": "2024-12-17T08:30:00Z|h_8f21",
      "hasMore": false
    }
  },
  "serverTime": "2024-12-17T08:31:02Z"
}
```

- **状态码**：`200`；`400 VALIDATION_ERROR`（非法 resource/limit）；`401`；`429`。
- **分页**：客户端循环调用直到对应 resource 的 `hasMore=false`，每轮用返回的 `nextCursor` 替换请求中的游标。

#### 6.2.2 推送本地变更

- **路径**：`POST /v1/sync/push`
- **鉴权**：必须 Bearer Token
- **请求体** `SyncPushRequest`

```json
{
  "deviceId": "d3f1a9c0-7b2e-4a11-9c33-0e5d8a7b6f10",
  "changes": [
    {
      "id": "b_1a2b",
      "resource": "bookmark",
      "deviceId": "device-A",
      "updatedAt": "2024-12-17T08:30:00Z",
      "deleted": false,
      "bookmark": {
        "title": "Apple",
        "url": "https://www.apple.com",
        "folder": "常用",
        "dateAdded": "2024-12-01T09:00:00Z",
        "faviconUrl": "https://www.apple.com/favicon.ico"
      },
      "history": null
    }
  ]
}
```

- **响应 200** `SyncPushResponse`

```json
{
  "results": [
    {
      "id": "b_1a2b",
      "status": "accepted",
      "serverUpdatedAt": "2024-12-17T08:31:05Z",
      "conflictWith": null,
      "reason": null
    }
  ],
  "serverTime": "2024-12-17T08:31:05Z"
}
```

- `status` 枚举：`accepted`（已落库）/ `conflict`（服务端版本更新，见 `conflictWith`）/ `rejected`（校验失败，见 `reason`）。
- **状态码**：`200`（部分记录可失败，逐条见 `results.status`）；`400`；`401`；`413 PAYLOAD_TOO_LARGE`（单次 >1000 条或 >1MB，建议拆分重试）；`429`。
- **冲突策略**：Last-Write-Wins。服务端比较 `updatedAt`，仅当本地版本更新时覆盖；否则返回 `conflict` 并携带服务端记录，客户端以服务端为准回写本地。
- **数据隔离**：同一 token 下的所有设备共享书签/历史（按 token 归属用户）；不同 token 之间完全隔离。
- **降级**：无后端 → 仅本地 Room，UI 提示"云同步未启用"。

---

### 6.3 阅读器模式内容提取

- **路径**：`POST /v1/reader/extract`
- **鉴权**：必须 Bearer Token
- **请求体** `ReaderExtractRequest`

| 字段 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `url` | String | 是 | — | 要提取的页面 URL，http/https |
| `preferredLanguage` | String? | 否 | null | 期望语言（如 `zh-CN`），用于多语言页面选择 |
| `includeImages` | Boolean | 否 | true | 是否保留正文图片块 |

```json
{
  "url": "https://example.com/article/123",
  "preferredLanguage": "zh-CN",
  "includeImages": true
}
```

- **响应 200** `ReaderExtractResponse`

```json
{
  "url": "https://example.com/article/123",
  "finalUrl": "https://example.com/article/123?utm=reader",
  "title": "文章标题",
  "byline": "作者名",
  "excerpt": "摘要……",
  "siteName": "Example",
  "language": "zh-CN",
  "publishedAt": "2024-12-10T08:00:00Z",
  "readingTimeMinutes": 5,
  "contentHtml": "<article><p>清洗后的正文……</p></article>",
  "blocks": [
    { "type": "heading", "level": 2, "text": "小标题" },
    { "type": "paragraph", "text": "正文段落……" },
    { "type": "image", "src": "https://example.com/img.jpg", "alt": "配图" },
    { "type": "quote", "text": "引用内容" },
    { "type": "list", "ordered": false, "items": ["第一项", "第二项"] }
  ],
  "extractedAt": "2024-12-17T08:32:00Z",
  "cached": true
}
```

- `blocks[].type` 枚举与字段对应：

| type | 使用字段 | 说明 |
|---|---|---|
| `paragraph` | `text` | 普通段落 |
| `heading` | `level`, `text` | 标题，level 1–6 |
| `image` | `src`, `alt` | 图片；`includeImages=false` 时不产出 |
| `quote` | `text` | 引用块 |
| `list` | `ordered`, `items` | 列表 |
| `code` | `text` | 代码块 |
| `divider` | 无 | 分隔线 |

- **状态码**：`200`；`400 VALIDATION_ERROR`（URL 非法/协议或目标被 SSRF 策略拒绝）；`401`；`422 UNPROCESSABLE_ENTITY`（页面无可提取正文，如首页/登录页）；`429`；`502 UPSTREAM_FETCH_FAILED`（源站超时/不可达）。
- **缓存**：服务端以 URL 规范化后的哈希为 key 缓存于 Redis，命中时 `cached=true`；正文提取失败不缓存。
- **降级**：任意失败 → 客户端本地注入 Readability.js 提取，输出结构对齐 `ReaderBlock`。
- **安全要点**：见 §8.1（SSRF）、§8.2（HTML 清洗）。客户端渲染 `contentHtml` 需用本地 WebView 加载 asset，**禁用 JavaScript 与文件访问**。

---

### 6.4 版本更新检查

- **路径**：`GET /v1/updates/latest`
- **鉴权**：匿名
- **请求参数（query）**：

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `platform` | String | 否 | `android` | 目前仅 `android` |
| `channel` | String | 否 | `stable` | 发布通道 |
| `currentVersionCode` | Int | 否 | — | 客户端当前 versionCode，服务端可据此在响应中标注 `mandatory` |

- **响应 200** `UpdateCheckResponse`

```json
{
  "version": "1.2.0",
  "versionCode": 12,
  "channel": "stable",
  "releaseNotes": "新增云同步与阅读器模式",
  "publishedAt": "2024-12-15T10:00:00Z",
  "downloadUrl": "https://dl.example.com/app/release/safari-1.2.0.apk",
  "checksumSha256": "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
  "sizeBytes": 18329344,
  "mandatory": false,
  "minSupportedVersionCode": 5
}
```

- **状态码**：`200` 成功（若已是最新版本仍返回 200，客户端本地比较 `versionCode`）；`400`；`503`。
- **示例请求**：`GET /v1/updates/latest?platform=android&channel=stable&currentVersionCode=10`
- **CI 衔接**：CI 发布 APK 后，将版本元信息写入服务端数据源（上传流程属 Phase 2/DevOps，不在本契约范围）。
- **完整性校验**：客户端下载后必须校验 `checksumSha256`，一致方可安装。
- **降级**：无后端 → 跳过检查或读取编译期静态版本信息。

---

## 7. 数据模型索引

全部 DTO 定义在 `docs/ApiModels.kt`，与本文字段一一对应，客户端可直接复制或生成：

| 接口 | 请求模型 | 响应模型 |
|---|---|---|
| Health | — | `HealthResponse` |
| 推荐站点 | — | `RecommendedSitesResponse` / `RecommendedSite` |
| 同步拉取 | `SyncPullRequest` | `SyncPullResponse` / `ResourceChangePage` / `SyncRecord` |
| 同步推送 | `SyncPushRequest` | `SyncPushResponse` / `SyncApplyResult` |
| 阅读器 | `ReaderExtractRequest` | `ReaderExtractResponse` / `ReaderBlock` |
| 版本检查 | — | `UpdateCheckResponse` |
| 错误 | — | `ApiErrorEnvelope` / `ApiError` |

所有字段均设了合理的 `default` 值，缺失字段向后兼容，便于平滑加字段。

---

## 8. 安全要点（服务端实现约束，Phase 2 必须落实）

### 8.1 SSRF 防护（阅读器接口，最高优先级）

服务端抓取用户提交的 URL 时**必须**：

1. 仅允许 `http` / `https` scheme，拒绝 `file`、`ftp`、`gopher`、`data` 等；
2. DNS 解析后校验 IP，拒绝回环（`127.0.0.0/8`、`::1`）、私有（`10/8`、`172.16/12`、`192.168/16`、`fc00::/7`）、链路本地（`169.254/16`、`fe80::/10`）、保留/多播地址；
3. 重定向同样逐跳校验目标，最多跟随 3 次；防 DNS rebinding（解析与连接使用同一 IP）；
4. 连接/读取超时（建议 ≤10s）、响应体大小上限（建议 ≤5MB）、并发上限；
5. 命中禁止策略返回 `400 VALIDATION_ERROR`，不暴露内部解析细节。

### 8.2 HTML 清洗

- `contentHtml` 采用白名单标签/属性清洗，移除 `<script>`、`<style>`、`<iframe>`、`on*` 事件属性、`javascript:` URL、`srcdoc` 等。
- 相对 URL 改写为绝对 URL（基于 `finalUrl`），便于离线渲染。

### 8.3 其他

- 全链路 HTTPS；token 恒定时间比较；按 token/IP 限流（reader 与 sync 独立配额）。
- SVG 图标服务端预清洗；客户端禁止以 HTML 方式注入 WebView。
- APK 下载客户端校验 SHA-256 后方可安装。

---

## 9. 变更记录

| 版本 | 日期 | 说明 |
|---|---|---|
| 0.1 | 2024-12-17 | 初稿：6 个接口、统一错误码、鉴权与降级策略 |
