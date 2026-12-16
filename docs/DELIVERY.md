# iOS 26 Safari 安卓高保真复刻 — 完整交付方案

> 编排：段周全（技术总监 / 主理人） ｜ 交付形态：Android 浏览器 App（系统默认 WebView 内核，自用）
> 全链路：架构 → 界面 → 后端 → 数据 → 测试 → 发布
> 版本基线：`docs/TECH_DECISIONS.md`（唯一真相源） ｜ 接口契约：`docs/API_CONTRACT.md`

---

## 0. 重要说明（合规与可行性边界）

- **用途**：本项目按用户要求"照搬、仅自用、不上架"实现。苹果的 Safari 名称、罗盘图标、界面视觉受知识产权保护，本方案已履行风险告知义务，用户确认自用并自行承担。
- **"一比一"的现实边界**：安卓与 iOS 在字体（SF Pro vs Roboto/系统字体）、渲染内核（Safari 用 WebKit，安卓用系统 WebView 即 Chromium）、系统控件与动画曲线上不同，无法做到像素级一致；本方案做到**视觉与交互的高度还原**（Liquid Glass 材质、悬浮三按钮、滚动药丸收缩、卡片标签、起始页、深浅色）。

---

## 1. 架构总览

```
┌────────────────────────────────────────────────────────────┐
│                      界面层 (Compose + Material 3)          │
│  MainActivity / SafariNavHost / BrowserScreen / StartPage   │
│  TabManager / Bookmarks / History / ReadingList / Downloads  │
│  Reader / Settings / PrivacyReport / MenuPanel               │
│  └─ GlassSurface (Liquid Glass: API31+ RenderEffect / 低版本降级) │
├────────────────────────────────────────────────────────────┤
│                    ViewModel 层 (MVVM / Hilt)               │
│  StateFlow 单向数据流 ｜ Activity 作用域共享 BrowserViewModel  │
├────────────────────────────────────────────────────────────┤
│                    领域层 (Domain)                          │
│  Model: Bookmark/HistoryEntry/TabEntity/AppSettings/ReadingItem│
│  Repository 接口: Bookmark/History/Tab/Settings/Sync/Discover/ReadingList │
├────────────────────────────────────────────────────────────┤
│                    数据层 (Data)                            │
│  Room(SafariDatabase) ｜ DataStore ｜ Retrofit+OkHttp+序列化  │
│  Repository 实现 ｜ localOnly 优雅降级 ｜ 内置推荐站点兜底      │
├────────────────────────────────────────────────────────────┤
│                  内核: 系统默认 Android System WebView        │
└────────────────────────────────────────────────────────────┘
                          │ HTTP (可选, 服务端可选)
┌────────────────────────────────────────────────────────────┐
│              后端 (Ktor 2.3.12 / 可独立运行)                │
│  6 端点: health / discover / sync(pull,push) / reader / updates │
│  Bearer Token 鉴权 ｜ SSRF 五重防护 ｜ 内存仓储(生产可接 PG+Redis) │
└────────────────────────────────────────────────────────────┘
```

- **分层**：UI → ViewModel → Domain(Repository 接口) → Data(实现)。UI 不直接访问 Room/Retrofit。
- **DI**：Hilt 全链路注入；**状态**：StateFlow 单向数据流，跨屏共享 BrowserViewModel。
- **服务端可选**：`localOnly=true` 或无后端时，App 全功能可用（内置推荐站点 + 本地 Room + 本地阅读器降级）。

---

## 2. 技术决策清单（要点）

| 项 | 选型 | 版本 |
|---|---|---|
| Kotlin / AGP / Gradle | Kotlin + AGP + Wrapper | 2.0.21 / 8.7.3 / 8.9 |
| UI | Jetpack Compose + Material 3 | BOM 2024.12.01 |
| DI | Hilt | 2.51.1（KSP） |
| 网络 | Retrofit + OkHttp + kotlinx.serialization | 2.11.0 / 4.12.0 / 1.7.3 |
| 本地库 | Room + DataStore | 2.6.1 / 1.1.1 |
| 图片 | Coil | 2.7.0 |
| 内核 | 系统默认 WebView（androidx.webkit 增强） | 1.12.1 |
| 后端 | Ktor + PostgreSQL + Redis | 2.3.12 / 16 / 7 |
| minSdk / targetSdk / JVM | 24 / 35 / 17 | — |

完整版见 `docs/TECH_DECISIONS.md`。

---

## 3. 接口契约（后端 6 端点）

| 路径 | 方法 | 鉴权 | 用途 |
|---|---|---|---|
| `/v1/health` | GET | 匿名 | 后端探测，失败进本地模式 |
| `/v1/discover/sites` | GET | 匿名 | 起始页推荐站点（内联 SVG 图标） |
| `/v1/sync/pull` | POST | Token | 书签/历史增量拉取（opaque 游标 + 翻页） |
| `/v1/sync/push` | POST | Token | 本地变更推送（LWW 冲突 + tombstone 软删） |
| `/v1/reader/extract` | POST | Token | 正文清洗（7 类结构化块 + SSRF 防护） |
| `/v1/updates/latest` | GET | 匿名 | 版本更新检查（SHA-256 校验） |

统一错误信封 11 个错误码、鉴权取舍、本地降级表、SSRF 五重防护见 `docs/API_CONTRACT.md`；18 个 `@Serializable` DTO 见 `docs/ApiModels.kt`。

---

## 4. 各模块要点与出处

### 4.1 界面（`app/src/main/java/com/ios26/safari/ui/`）
- **Liquid Glass**：统一 `GlassSurface` 组件，API≥31 用 `RenderEffect.createBlurEffect` 真高斯模糊，API<31 用 `BlurMaskFilter` 预模糊位图降级；工具栏/地址栏/药丸/菜单/标签卡/隐私卡全部复用。折射高光 + 底部内阴影 + 斜向亮带三层叠加。
- **主浏览**：系统 WebView + 悬浮三按钮（后退/地址/菜单），滚动时收缩为药丸、上滑恢复（spring 弹簧动画）；三种布局 Compact/Top/Bottom。
- **补齐功能**：手势导航（边缘滑动前进后退）、下拉刷新、请求桌面网站、文本大小 7 档、翻译入口、保存 PDF/打印、添加到主屏幕入口、阅读列表、隐私报告详情、标签页组、收藏夹栏、搜索建议、空状态。
- **页面**：起始页、书签、历史、无痕、阅读器、设置、下载、页面查找。出处：UI 工程师返工清单。

### 4.2 数据（`app/src/main/java/com/ios26/safari/{data,domain,di}/`）
- Room v1 含 4 张表（bookmark/history/tab/reading_list）；DataStore 持久化 5 项设置 + Token。
- Retrofit 动态 baseUrl（设置可配）+ Bearer 拦截器 + `localOnly` 降级；DTO 统一 `Dto` 后缀，camelCase 零转换。
- Repository 7 个接口全部实现，Hilt 模块齐全；`SafariApplication` 为 Hilt 入口。

### 4.3 后端（`backend/src/main/kotlin/`）
- Ktor 分层：Application → plugins（ContentNegotiation/StatusPages/Auth/CORS/CallLogging/限流/体积限制）→ routes → data/service。
- Bearer 静态 Token（SHA-256 摘要 + 恒定时间比较，支持轮换）；同步内存仓储（LWW + tombstone + opaque 游标）。
- 阅读器：OkHttp + SafeDns（防 DNS rebinding）+ 逐跳重定向校验 + IPv4/IPv6 黑名单 + Jsoup Safelist 清洗。fat jar 实测 17/17 冒烟通过。出处：后端工程师 Phase 2 回传。

### 4.4 测试（`app/src/test/`、`app/src/androidTest/`、`docs/TEST_PLAN.md`）
- 7 个单元测试文件（60 个 @Test）+ 2 个 Compose UI 测试（16 个 @Test）。
- 静态审查发现 7 Blocker + 3 Major（见 `docs/QA_FINDINGS.md`），已在返工阶段全部修复。

### 4.5 工程化与发布（脚手架 + CI）
- Gradle 8.9 wrapper + AGP 8.7.3 + Kotlin 2.0 Compose 官方插件；Manifest 权限齐全（INTERNET 等）。
- GitHub Actions：push/PR/dispatch → assembleDebug → upload-artifact；`v*` 标签 → release APK + GitHub Release。密钥不入库，release 无密钥回退 debug 签名。

---

## 5. 集成与运行步骤

**客户端（需 Android Studio / SDK 35）**
```bash
cd iOS26Safari
./gradlew assembleDebug        # 产物 app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

**CI 构建（无需本地 SDK）**
- 仓库：`https://github.com/dormantxxy/ios26-safari-android`
- push 任意分支自动构建 debug APK，在 Actions 页面下载 artifact。
- 打 `v1.0.0` 标签触发 release APK + GitHub Release。

**后端（可选）**
```bash
cd backend
API_TOKEN='your-strong-token' java -jar build/libs/safari-backend-all.jar
# 客户端设置页填入后端地址（模拟器 http://10.0.2.2:8080/v1），关闭"本地模式"
```

---

## 6. 风险清单

| 级别 | 风险 | 状态 |
|---|---|---|
| 合规 | 品牌照搬侵权（用户确认自用承担） | 已告知 |
| 技术 | 非像素级 1:1（平台差异） | 已说明，高度还原 |
| 构建 | KSP2 + Room2.6.1/Hilt2.51.1 兼容性 | 待 CI 实测 |
| 功能 | 翻译/添加主屏幕为入口降级（无在线服务/系统策略限制） | 已知限制 |
| 状态 | 文本大小/桌面模式/收藏栏为会话内，未持久化 | 已知限制 |
| 后端 | 同步/阅读器缓存为内存实现，重启丢失 | 自用可接受，生产需接 PG+Redis |
| 安全 | 后端默认 token 为开发弱口令，部署须用 API_TOKEN 覆盖 | 部署前必改 |

---

## 7. 构建结果（已验证）

| 验证项 | 结果 |
|---|---|
| 本地 `./gradlew assembleDebug` | **BUILD SUCCESSFUL**（40 tasks，JDK17 + SDK35） |
| GitHub Actions CI（run #49934395649） | **conclusion: success**，artifact `ios26-safari-debug-apk` |
| APK 元数据 | 包名 `com.ios26.safari` / v1.0.0 / minSdk 24 / targetSdk 35 / label "Safari" |
| 权限 | INTERNET / ACCESS_NETWORK_STATE / POST_NOTIFICATIONS / WRITE_EXTERNAL_STORAGE(maxSdk28) |
| 签名 | APK Signature Scheme v2 有效（debug keystore） |
| 成品大小 | 约 19 MB |

**成品 APK**（`/workspace/交付/`）：
- `Safari-iOS26-复刻-v1.0.0-CI构建.apk` —— GitHub Actions CI 构建产物（主交付）
- `Safari-iOS26-复刻-v1.0.0-debug.apk` —— 本地编译产物（校验备份）
- 两份源于同一源码，因构建路径与 debug 签名不同导致字节不同（非确定性构建，均有效可安装）。

**源码仓库**：https://github.com/dormantxxy/ios26-safari-android （CI 历史含 4 轮构建，最终 success）
**CI 构建记录**：https://github.com/dormantxxy/ios26-safari-android/actions/runs/49934395649

> 构建过程中修复的问题（供追溯）：① CI `setup-android@v3` 与新版 cmdline-tools 不兼容 → 改用直接 sdkmanager；② ApiService.kt 注释内 `sync/*` 触发未闭合块注释 → 改写注释；③ UI 6 处缺失 import 与 lambda 类型推断 → 逐一补全修复。

---

## 8. 文件索引

- 技术决策：`docs/TECH_DECISIONS.md`
- 接口契约：`docs/API_CONTRACT.md`、`docs/ApiModels.kt`
- 测试方案/发现：`docs/TEST_PLAN.md`、`docs/QA_FINDINGS.md`
- 项目说明：`README.md`
- 客户端源码：`app/src/main/java/com/ios26/safari/`
- 后端源码：`backend/src/main/kotlin/`
- CI 流水线：`.github/workflows/build.yml`
