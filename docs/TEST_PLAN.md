# Phase 3 质量保障测试方案（TEST_PLAN）

> 制定人：严过关（qa） ｜ 版本：v1.0 ｜ 依赖锚点：`docs/TECH_DECISIONS.md`、`docs/API_CONTRACT.md`
> 项目：iOS 26 Safari 高保真复刻（Android，系统 WebView 内核，自用）
>
> **执行前提**：客户端 `app/build.gradle.kts` 由 DevOps（步可复）在 Phase 4 落盘。当前客户端无法真实编译，
> 本方案中的单元/UI 测试需待编译门禁就绪后执行；静态审查结论见 `docs/QA_FINDINGS.md`，其中 7 个 Blocker
> 必须先修复。后端 fat jar 已可运行，接口冒烟已实测通过（见 QA_FINDINGS §5）。

---

## 1. 测试分层与职责

| 层 | 范围 | 技术栈 | 运行环境 | 当前状态 |
|---|---|---|---|---|
| **L1 单元测试** | 纯逻辑：UrlUtils / FindInPageUtils / AppSettings / Repository 降级 / ViewModel 状态 | JUnit4 + kotlinx-coroutines-test 1.8.1 + MockK 1.13.12 | JVM（local unit test） | 已编写 7 个文件，待编译门禁执行 |
| **L2 Compose UI 测试** | 起始页 / 设置页关键渲染与交互 | androidx.compose.ui:ui-test-junit4（BOM 2024.12.01） | 真机/模拟器（androidTest） | 已编写 2 个文件，待编译门禁执行 |
| **L3 接口测试** | 后端 6 个端点 + 错误码 + SSRF/鉴权 | curl 冒烟（Ktor 服务）/ 后续可补 Ktor test-host 自动化测试 | 本地 8080 | fat jar 冒烟 17/17 通过 |
| **L4 质量门禁** | 编译 / 覆盖率 / 静态分析 / 崩溃与性能基线 | Gradle + detekt + ktlint + Android Lint + JaCoCo | CI | 规则建议见 §5，待 DevOps 集成 |

---

## 2. 覆盖矩阵

### 2.1 单元层覆盖矩阵

| 被测对象 | 测试文件 | 覆盖维度 | 用例数 |
|---|---|---|---|
| `UrlUtils` | `ui/browser/UrlUtilsTest.kt` | 网址/搜索词判定、5 种搜索引擎 URL、域名提取、编码、空/空格/中文/无协议/IP/localhost 边界、isHttpUrl | 19 |
| `FindInPageUtils` | `ui/find/FindInPageUtilsTest.kt` | JS 字符串转义（引号/反斜杠/单引号/换行）、大小写匹配、高亮/还原/滚动脚本、索引替换、注入防护 | 13 |
| `AppSettings` | `domain/model/AppSettingsTest.kt` | 默认值契约、常量一致性、不可变 copy、默认后端地址 | 6 |
| `DiscoverRepositoryImpl` | `data/repository/DiscoverRepositoryImplTest.kt` | localOnly 降级、空 URL 降级、在线成功、空列表回落、网络异常回落 | 5 |
| `SyncRepositoryImpl` | `data/repository/SyncRepositoryImplTest.kt` | localOnly pull/push 空增量、空 URL、游标透传、网络异常 failure | 5 |
| `SettingsViewModel` | `ui/settings/SettingsViewModelTest.kt` | 初始状态、布局/引擎/主题/URL/localOnly setter 转发、字段隔离 | 5 |
| `StartPageViewModel` | `ui/startpage/StartPageViewModelTest.kt` | 内置站点兜底、书签追加、8 条上限、隐私报告默认、favicon 降级 | 7 |
| **合计** | **7 文件** | | **60** |

### 2.2 UI 层覆盖矩阵

| 被测界面 | 测试文件 | 覆盖场景 | 用例数 |
|---|---|---|---|
| `StartPageScreen` | `ui/startpage/StartPageScreenTest.kt` | 核心区块渲染、内置站点、隐私统计、收藏点击、搜索聚焦、快捷入口、动态书签刷新 | 7 |
| `SettingsScreen` | `ui/settings/SettingsScreenTest.kt` | 分组渲染、布局选项、引擎选项、布局切换（top/bottom）、引擎切换、主题切换、本地模式开关、返回 | 9 |
| **合计** | **2 文件** | | **16** |

### 2.3 接口层覆盖矩阵（已实测）

| 接口 | 正常路径 | 参数校验 | 鉴权 | 安全 |
|---|---|---|---|---|
| `GET /v1/health` | ✅ | — | 匿名 | — |
| `GET /v1/discover/sites` | ✅ category/limit/offset | ✅ 非法 category、limit=0 | 匿名 | SVG 清洗（代码审查） |
| `POST /v1/sync/pull` | ✅ | ✅ 非法 resource | ✅ 401 | token 隔离（代码审查） |
| `POST /v1/sync/push` | ✅ accepted | — | ✅ 401 | LWW（代码审查） |
| `POST /v1/reader/extract` | ✅ example.com | ✅ 空 url | ✅ 401 | ✅ SSRF 6 类、HTML 清洗 |
| `GET /v1/updates/latest` | ✅ | — | 匿名 | SHA-256 字段存在 |

### 2.4 风险/未覆盖维度（明确标注）

| 维度 | 状态 | 说明 |
|---|---|---|
| WebView 真实加载 / JS 注入 | 未自动化 | `SafariWebView` / `FindInPageBar` 依赖真实网页与 WebView，需手工或 Espresso-WebView 补充；本轮仅测 JS 字符串生成 |
| 高斯模糊视觉一致性 | 未自动化 | RenderEffect（API31+）与 BlurMaskFilter 降级的视觉差异需真机人工比对；静态审查已确认分支正确（QA_FINDINGS §3） |
| 滚动地址栏收缩动效 | 未自动化 | AnimatedVisibility + onScrollChanged 交互需 UI 手工验证 |
| 云同步端到端（客户端↔后端） | 部分 | 客户端降级路径已单测、后端接口已冒烟；真实联调待 DevOps 配置 baseUrl 后补 |
| 多设备同步冲突（LWW） | 代码审查 | 后端 `InMemorySyncRepository` 逻辑已读，未做并发自动化 |
| 下载 / 分享 | 未覆盖 | 依赖系统 DownloadManager / IntentChooser，需 Robolectric 或手工 |
| 版本更新 APK 下载校验 | 未覆盖 | checksumSha256 客户端校验逻辑尚未实现（代码层未见），需主理人确认归属 |

---

## 3. 通过标准（Definition of Done）

### 3.1 单元与 UI 测试
- 全部测试用例 **100% 通过**，无 flaky（连跑 3 次结果一致）。
- 使用 `kotlinx-coroutines-test` 替换 Main dispatcher，测试不依赖真实延时/网络。
- UI 测试在 `minSdk 24 ~ targetSdk 35` 至少覆盖 1 个低版本（验证模糊降级）和 1 个 API31+（验证 RenderEffect 分支）设备。

### 3.2 覆盖率目标（JaCoCo）
| 层 | 行覆盖率目标 | 分支覆盖率目标 |
|---|---|---|
| `domain/` + `data/repository/` + UrlUtils/FindInPageUtils | ≥ 80% | ≥ 70% |
| ViewModel 层 | ≥ 70% | ≥ 60% |
| Compose UI（按行） | ≥ 50%（仅统计关键屏幕） | 不强制 |
| 全项目整体 | ≥ 60% | ≥ 50% |

### 3.3 质量门禁（CI 阻断项）
1. **编译门禁**：`./gradlew assembleDebug` 与 `compileDebugUnitTestKotlin` / `compileDebugAndroidTestKotlin` 全部成功；QA_FINDINGS 中 7 个 Blocker 清零。
2. **测试门禁**：`./gradlew testDebugUnitTest` 全绿；`connectedAndroidTest` 全绿。
3. **静态分析门禁**：detekt 无 error 级告警；ktlint 零格式违规；Android Lint 无 fatal。
4. **接口门禁**：后端冒烟脚本 17 项全绿（可 CI 化）。
5. **安全门禁**：SSRF 6 类攻击用例全部返回 400；未授权写接口全部 401。

---

## 4. 测试依赖坐标（交 DevOps 配置，版本遵循 TECH_DECISIONS）

> 以下坐标为 QA 建议稳定版本；最终以 DevOps 落盘的 `app/build.gradle.kts` 为准，需与
> Kotlin 2.0.21 / Compose BOM 2024.12.01 / AGP 8.7.3 兼容。

```kotlin
// local unit test
testImplementation("junit:junit:4.13.2")
testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
testImplementation("io.mockk:mockk:1.13.12")
testImplementation("io.mockk:mockk-agent-jvm:1.13.12")
testImplementation("androidx.arch.core:core-testing:2.2.0") // 如需 InstantTaskExecutorRule

// Compose UI test（androidTest）
androidTestImplementation("androidx.compose.ui:ui-test-junit4")           // 版本由 BOM 2024.12.01 管理
androidTestImplementation("androidx.test.ext:junit:1.2.1")
androidTestImplementation("androidx.test:runner:1.6.2")
debugImplementation("androidx.compose.ui:ui-test-manifest")               // 由 BOM 管理

// 覆盖率
jacoco { toolVersion = "0.8.12" }
```

**关键版本注意**：
- Kotlin 2.0 + Compose Compiler 2.0.21 需使用 `org.jetbrains.kotlin.plugin.compose` 插件并配置
  `composeOptions { kotlinCompilerExtensionVersion = "2.0.21" }`（见 QA_FINDINGS R-04）。
- `com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter` 需显式声明（QA_FINDINGS R-03）。
- Material Icons 非核心图标需 `androidx.compose.material:material-icons-extended`（QA_FINDINGS R-01）。

---

## 5. 静态检查规则建议（detekt / ktlint / Android Lint）

### 5.1 detekt（`detekt.yml`）
- `complexity`：LongParameterList（阈值 8，注意 `MenuPanel`/`SettingsScreen` 参数较多，可局部 @Suppress）、LongMethod（阈值 60 行，ReaderService.buildResponse 需关注）。
- `exceptions`：SwallowedException（SyncRepositoryImpl 的 `catch (t: Throwable)` 需确认日志）、TooGenericExceptionCaught。
- `coroutines`：GlobalCoroutineUsage、InjectDispatcher（建议使用 Dispatchers.IO 注入）。
- `performance`：UnnecessaryTemporaryInstantiation。
- 开启 `UnusedPrivateMember`、`UnusedImport`（可捕获 QA_FINDINGS M-02 的未使用 import）。

### 5.2 ktlint
- 官方规则集，indent=4、no-wildcard-imports、trailing-comma-on-declaration-site（与现有代码风格一致）。
- 禁用 `filename` 规则对 Compose 文件名的限制，或统一文件名。

### 5.3 Android Lint（`lint.xml`）
- `fatal`：NewApi（重点校验 GlassSurface 的 RenderEffect 分支）、MissingPermission（INTERNET）、
  InvalidPackage、WrongManifestParent、UnresolvedPackageAlias。
- `error`：SetJavaScriptEnabled（WebView 启用 JS 需 @Suppress 注释说明自用场景，见 SafariWebView）、
  MixedContentMode（MIXED_CONTENT_ALWAYS_ALLOW 需降级为 COMPATIBLE 或加注释）、
  HardcodedText（复刻 UI 中文文案较多，建议降级为 warning 或批量 @Suppress）。
- 关闭 `MissingApplicationIcon`、`GoogleAppIndexingWarning` 等非自用场景告警。

---

## 6. 执行顺序与责任分工

1. **DevOps（步可复）**：落盘 build.gradle.kts + AndroidManifest.xml + 补齐依赖坐标 → 打通编译门禁。
2. **UI（寇界面）**：修复 QA_FINDINGS 中 B-01/B-03/B-04/B-05/B-06 及 M-01/M-02。
3. **Data（储得当）**：修复 B-02（TokenStore）。
4. **QA（严过关）**：编译门禁就绪后执行全部测试，回归 QA_FINDINGS，更新本报告通过状态。
5. **主理人（段周全）**：协调跨成员契约（枚举大小写 M-01、DTO 命名 M-03、版本更新 APK 校验归属）。

> 备注：QA 严格不修改任何业务源码；所有修复由上述责任成员执行后，QA 复验并关闭问题。
