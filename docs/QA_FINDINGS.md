# Phase 3 静态质量审查发现清单（QA_FINDINGS）

> 审查人：严过关（qa） ｜ 依赖锚点：`docs/TECH_DECISIONS.md`、`docs/API_CONTRACT.md`
> 审查范围：客户端 52 个 Kotlin 文件 + 后端 21 个 Kotlin 文件 + `application.conf` + `build.gradle.kts`（后端）
> 审查方法：全量逐文件人工静态审阅 + 符号交叉检索 + 后端 fat jar 接口冒烟
> **重要前提**：客户端 `app/build.gradle.kts` 尚未落盘（DevOps Phase 4 负责），**无法真实编译**。以下编译类结论均为静态推断，**需编译门禁复验**。后端 fat jar 可运行，已实测冒烟（见 §5）。

---

## 0. 严重级别定义

| 级别 | 含义 |
|---|---|
| **Blocker** | 必然导致编译失败或 APK 无法构建，必须在合入前修复 |
| **Major** | 不一定阻断编译，但导致运行期崩溃/功能错误/契约破坏，或高概率编译问题 |
| **Minor** | 代码质量、可维护性、边界体验问题，可排期修复 |

---

## 1. Blocker（编译失败，APK 构建关键路径）

### B-01 `GlassSurface.kt` 缺少 `Bitmap` import —— 必然编译失败
- **位置**：`app/src/main/java/com/ios26/safari/ui/components/GlassSurface.kt:106`
- **现象**：`private var fallbackBitmap: Bitmap? = null`，第 161 行 `fallbackBitmap?.let { bitmap -> ... }` 也引用 `Bitmap`，但文件 import 区（第 3–27 行）**没有 `import android.graphics.Bitmap`**。
- **判定**：Kotlin 中 `Bitmap` 无法解析 → `Unresolved reference: Bitmap`，编译失败。同包 `GlassBitmapUtils.kt` 有该 import 但 import 不跨文件生效。
- **修复建议**：在第 5 行后补充 `import android.graphics.Bitmap`。
- **需编译门禁复验**：是（根因明确，静态可定为 Blocker）。

### B-02 `TokenStore.kt` 对 Boolean 调用 `.get()` —— 必然编译失败
- **位置**：`app/src/main/java/com/ios26/safari/data/remote/TokenStore.kt:45`
- **现象**：字段声明 `@Volatile private var loaded = false`（第 28 行），类型为 `Boolean`；第 45 行写 `if (!loaded.get()) { ... }`。`Boolean` 没有 `get()` 成员（第 32 行 `if (loaded)` 才是正确写法）。
- **判定**：`Unresolved reference: get`，编译失败。
- **修复建议**：改为 `if (!loaded) { kotlinx.coroutines.runBlocking { get() } }`。
- **需编译门禁复验**：是。

### B-03 `BrowserCommand.DesktopMode` 类型不存在 —— 必然编译失败
- **位置**：`app/src/main/java/com/ios26/safari/ui/browser/BrowserScreen.kt:96`
- **现象**：`when (command)` 分支中出现 `is BrowserCommand.DesktopMode -> webView.setDesktopMode(enabled)`；但 `BrowserViewModel.kt:41-47` 的 `sealed interface BrowserCommand` **只定义了** `GoBack / GoForward / Reload / FindInPage / ClearFind`，没有 `DesktopMode`。
- **判定**：`Unresolved reference: DesktopMode`；同时分支内 `enabled` 标识符在作用域内也没有定义（second error）。编译失败。
- **修复建议**：二选一——(a) 在 `BrowserCommand` 增加 `data class DesktopMode(val enabled: Boolean) : BrowserCommand`，并把分支改为 `is BrowserCommand.DesktopMode -> webView.setDesktopMode(it.enabled)`；(b) 删除该 `when` 分支，因为桌面模式已在 `BrowserScreen.kt:309-313` 的 `onDesktopMode` 回调里直接 `webViewRef?.setDesktopMode(desktopMode)` 处理，不需要经过命令通道。推荐 (b)，改动最小且与现有调用一致。
- **需编译门禁复验**：是。

### B-04 `FindInPageBar` 参数名 `onPrevious` 与调用点 `onPrev` 不一致 —— 必然编译失败（两处）
- **位置**：
  - 定义：`app/src/main/java/com/ios26/safari/ui/find/FindInPageBar.kt:40` —— `onPrevious: () -> Unit`
  - **函数体内**第 76 行：`IconButton(onClick = onPrev, ...)` —— 引用了不存在的 `onPrev`
  - **调用点**：`app/src/main/java/com/ios26/safari/ui/browser/BrowserScreen.kt:269` —— 传参 `onPrev = { ... }`
- **判定**：①`FindInPageBar.kt:76` 在自己函数体内引用未定义标识符 `onPrev` → `Unresolved reference`；②`BrowserScreen.kt` 用命名参数 `onPrev` 调用，而形参名是 `onPrevious` → `No parameter named 'onPrev'`。两处均编译失败。
- **修复建议**：统一命名。推荐把定义处 `onPrevious` 改名为 `onPrev`（同时第 40 行形参名与第 76 行引用、BrowserScreen 调用点三处一致）。
- **需编译门禁复验**：是。

### B-05 `MainActivity.kt` 缺少 `setContent` import —— 必然编译失败
- **位置**：`app/src/main/java/com/ios26/safari/ui/MainActivity.kt:34`
- **现象**：调用了 `setContent { ... }`，但 import 区（第 3–19 行）只有 `androidx.activity.ComponentActivity`，**没有 `import androidx.activity.compose.setContent`**。`setContent` 是 `androidx.activity.compose` 包的扩展函数。
- **判定**：`Unresolved reference: setContent`，编译失败。
- **修复建议**：补充 `import androidx.activity.compose.setContent`。
- **需编译门禁复验**：是。

### B-06 `FindInPageBar.kt` `KeyboardOptions` 重复且错误的 import —— 必然编译失败
- **位置**：`app/src/main/java/com/ios26/safari/ui/find/FindInPageBar.kt:11` 与 `:27`
  - 第 11 行：`import androidx.compose.foundation.text.KeyboardOptions`（正确包）
  - 第 27 行：`import androidx.compose.ui.text.input.KeyboardOptions`（**该包下不存在 `KeyboardOptions` 类**；`androidx.compose.ui.text.input` 只有 `ImeAction`/`KeyboardType` 等）
- **判定**：重复导入同名类 → `Conflicting import`；且第 27 行指向不存在的类 → `Unresolved reference`。编译失败。
- **修复建议**：删除第 27 行 `import androidx.compose.ui.text.input.KeyboardOptions`，保留第 11 行。注意同文件第 26 行 `import androidx.compose.ui.text.input.ImeAction` 是正确的，勿删。
- **需编译门禁复验**：是。

### B-07 客户端缺少 `AndroidManifest.xml` 且未声明 `INTERNET` 权限 —— APK 无法构建/联网失效
- **位置**：全项目检索 `**/AndroidManifest.xml` → **0 个文件**。
- **现象**：
  1. 无 Manifest 时 AGP 无法构建 APK（除非 DevOps 在 `sourceSets` 指定外部 Manifest，但当前仓库内不存在）；
  2. `SafariWebView`、`ApiClientFactory`、`DiscoverRepositoryImpl` 等强依赖网络，**必须声明 `<uses-permission android:name="android.permission.INTERNET"/>`**，否则 WebView 所有网络请求失败；
  3. `SafariApplication`（`@HiltAndroidApp`）与 `MainActivity`（`@AndroidEntryPoint`）需在 Manifest 中注册。
- **判定**：构建期 Blocker + 运行期功能失效。此项归属 DevOps Phase 4，但作为质量门禁必须拦截。
- **修复建议**：由 DevOps 落盘 `app/src/main/AndroidManifest.xml`，至少包含：
  ```xml
  <manifest xmlns:android="http://schemas.android.com/apk/res/android">
      <uses-permission android:name="android.permission.INTERNET"/>
      <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>
      <application android:name=".SafariApplication" android:usesCleartextTraffic="true" ...>
          <activity android:name=".ui.MainActivity" android:exported="true" .../>
      </application>
  </manifest>
  ```
  注：`usesCleartextTraffic=true` 用于 `http://10.0.2.2:8080/v1` 本地联调（契约 §1.1）；生产可改为 network_security_config 仅放行本地。
- **需编译门禁复验**：是。

---

## 2. Major（跨模块契约不一致 / 运行期功能错误）

### M-01 枚举值大小写跨模块不一致 —— 设置选中态错乱
- **位置与证据**：
  - `domain/model/AppSettings.kt:15-17`：默认值 `"COMPACT" / "GOOGLE" / "SYSTEM"`（大写），常量 `LAYOUT_COMPACT="COMPACT"`、`THEME_SYSTEM="SYSTEM"`
  - `data/repository/SettingsRepositoryImpl.kt:29-33, 40-44`：DataStore 默认回退值同样用大写 `"COMPACT" / "GOOGLE" / "SYSTEM"`
  - `ui/settings/SettingsViewModel.kt:35-37`：`DEFAULT = AppSettings("compact","google","system",...)`（小写）
  - `ui/MainActivity.kt:37-39`：collectAsState 初始值用小写
  - `ui/settings/SettingsScreen.kt:48,60,74`：选项 value 全部小写 `"compact"/"top"/"bottom"`、`"google"/...`、`"system"/"light"/"dark"`
- **后果**：`SettingsScreen.ChoiceRow` 用 `isSelected = value == selected`（第 131 行）做严格相等比较。真实持久化值是大写 `"COMPACT"`，选项是小写 `"compact"` → **首屏三个设置组的选中高亮全部失效**；用户点选后 `viewModel::setAddressBarLayout` 写入的是小写值，此时才能匹配。另 `BrowserScreen.kt:103` 用 `state.settings.addressBarLayout.lowercase()` 再比较，说明 UI 层默认流转的是小写，与数据层默认值冲突。
- **修复建议**：全链路统一。推荐数据层与 UI 层**统一为小写**（`AppSettings` 默认值与常量、`SettingsRepositoryImpl` 回退值改为 `"compact"/"google"/"system"`），`BrowserScreen.kt:103` 的 `.lowercase()` 可保留作防御。或统一大写，则 `SettingsScreen` 选项 value 与 `SettingsViewModel.DEFAULT`、`MainActivity` 初始值同步改大写。
- **需编译门禁复验**：否（非编译问题，功能 bug）。

### M-02 `ReaderViewModel` 未使用 import（潜在 lint 告警，非阻断）
- **位置**：`ui/reader/ReaderViewModel.kt:4` `import androidx.lifecycle.viewModelScope`，文件内未使用。detekt/ktlint 会报 UnusedImport。Minor-Major 视门禁严格度。
- **修复建议**：删除该 import。

### M-03 客户端 DTO 命名与 `docs/ApiModels.kt` 不一致（已注释说明，需确认）
- **现象**：`docs/ApiModels.kt` 与后端 `data/remote/dto/ApiModels.kt` 类名为 `RecommendedSite / SyncPullResponse / ...`（无后缀）；客户端 `data/remote/dto/ApiModels.kt` 统一追加 `Dto` 后缀（`RecommendedSiteDto / SyncPullResponseDto / ...`）。
- **判定**：字段名与 JSON 序列化策略一致（camelCase，无 namingStrategy），**序列化层面互操作无问题**；但"DTO 唯一来源"文档与实际客户端代码类名不同，文件头注释已声明是任务约定。属于文档一致性风险，非编译问题。
- **修复建议**：确认 API_CONTRACT.md §7 索引补充一句"客户端实现类名附加 Dto 后缀，字段一一对应"，避免后续成员误改。

---

## 3. Android 12（API 31）高斯模糊适配审查

**结论：版本分支设计正确，但受 B-01 阻断，该文件当前无法编译。**

- 正确点：
  - `GlassSurface.kt:120,139,157` 均以 `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S`（API 31）做分支判断。
  - API 31+ 走 `applyRenderEffect()`（第 128-135 行），带 `@RequiresApi(Build.VERSION_CODES.S)` 注解，调用 `RenderEffect.createBlurEffect(...)`，并用 `renderEffect = ...`（View.setRenderEffect，API 31+）施加真高斯模糊，半径 `coerceIn(1f,64f)` 防非法值。✓
  - API <31 走 `GlassBitmapUtils.createFallbackGlassBitmap`（`BlurMaskFilter`，自 API 1 可用，无 RenderScript 依赖），在 `onSizeChanged`（第 137-142 行）重建位图，`onDraw`（第 161-166 行）绘制，兜底还有 `drawRoundRect` 半透明着色。✓
  - `configure()` 中 `sizeChanged` 标志避免低版本重复重建位图。✓
- 风险点：
  - **B-01**：`Bitmap` 未 import → 编译失败，整个玻璃组件（含模糊）不可用。必修。
  - **潜在 lint NewApi**：`fillPaint.color`/`Shader.TileMode.CLAMP`/`RenderEffect` 相关调用在 `@RequiresApi(S)` 方法内，静态可过；但 AGP lint 对 `minSdk 24` 下引用 `RenderEffect` 类型可能触发 `NewApi` 警告。建议 DevOps 在 `lint` 中对 `GlassSurface.kt` 保留 `@RequiresApi` + 版本守卫，不要简单 `@SuppressLint("NewApi")` 全局压制。**需编译/lint 门禁复验**。
  - `resolvedTint.red/green/blue`（第 78-80 行）为 Compose `Color` 的 0..1 浮点分量，`*255` 转 ARGB 正确。✓

---

## 4. 权限与 Manifest 审查

- **结论**：见 B-07。客户端无 Manifest，`INTERNET` 等权限无法确认，属构建 Blocker，交 DevOps。
- 后端无 Android 权限概念，略过。

---

## 5. 后端接口冒烟结果（fat jar 实测，全部通过）

- 启动方式：`cd backend && java -jar build/libs/safari-backend-all.jar`（默认 `0.0.0.0:8080`，默认 token `dev-token-please-change-me-2024`）。服务原未启动，QA 主动启动后测试，测毕已停止。
- 依赖核对：`backend/build.gradle.kts` 已声明 okhttp 4.12.0、jsoup 1.18.3、Ktor 2.3.12、kotlinx-serialization 1.7.3，与 `SsrfGuard.kt`/`ReaderService.kt` 的 import 一致，**后端无静态缺失依赖**。

| # | 用例 | 期望 | 实测 |
|---|---|---|---|
| T1 | `GET /v1/health` | 200 + `status=ok` | ✅ 200 |
| T2 | `GET /v1/discover/sites`（默认） | 200，items 非空 | ✅ 200，含 site_apple 等 |
| T3 | `GET /v1/discover/sites?category=tech&limit=2` | 200，过滤生效 | ✅ 200 |
| T4 | `?category=hack` | 400 VALIDATION_ERROR | ✅ 400，details.field=category |
| T5 | `?limit=0` | 400 | ✅ 400 |
| T6 | `GET /v1/updates/latest` | 200，versionCode=12 | ✅ 200 |
| T7 | `POST /v1/sync/pull` 无 token | 401 UNAUTHORIZED | ✅ 401 |
| T8 | `POST /v1/sync/pull` 带 token | 200，changes 含 bookmark/history | ✅ 200 |
| T9 | `POST /v1/sync/push` 带 token | 200，status=accepted | ✅ 200 |
| T10 | sync/pull `resources=[evil]` | 400 | ✅ 400 |
| T11 | `POST /v1/reader/extract` 无 token | 401 | ✅ 401 |
| T12 | reader `url=http://127.0.0.1:...` | 400 forbidden_ip | ✅ 400 |
| T13 | reader `url=http://localhost/` | 400 forbidden_ip | ✅ 400 |
| T14 | reader `url=file:///etc/passwd` | 400 invalid_scheme | ✅ 400 |
| T15 | reader `url=http://192.168.1.1/` | 400 forbidden_ip | ✅ 400 |
| T16 | reader 空 url | 400 field=url | ✅ 400 |
| T17 | reader `url=https://example.com/` | 200，title=Example Domain | ✅ 200，正文提取成功 |

- **安全观察**：SSRF 防护（scheme/回环/私网/链路本地）与鉴权、限流、错误信封均符合契约 §3/§8。默认 token 为开发弱口令，`application.conf` 已注明部署需用 `API_TOKEN` 覆盖——建议 CI 发布前强制校验，避免弱口令进生产（Minor）。

---

## 6. 潜在编译风险清单（无法通过静态 100% 定论，需编译门禁复验）

| 编号 | 文件 | 风险 | 说明 |
|---|---|---|---|
| R-01 | 全部 Compose 文件 | Material Icons 可用性 | 使用了 `Icons.Default.{Article, CloudOff, VisibilityOff, Download, Web, StarBorder, Bookmark, History}` 等图标。其中 `Article/Web/CloudOff/VisibilityOff` 属于 **material-icons-extended**，若 DevOps 仅引入 `material-icons-core` 会 `Unresolved reference`。**需确认 Gradle 依赖含 `androidx.compose.material:material-icons-extended`**。 |
| R-02 | `ui/find/FindInPageUtils.kt` | JS 注入转义 | `escapeJs` 已处理 `\ " ' \n \r`，但页面查找词若含 `</script>` 不适用（走 evaluateJavascript 非 HTML 注入，安全）；无需改动。 |
| R-03 | `data/remote/ApiClientFactory.kt:5` | 依赖坐标 | `com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory` 需 `com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter` 依赖； TECH_DECISIONS 未列此坐标，需 DevOps 补齐并确认与 Retrofit 2.11.0 / kotlinx.serialization 1.7.3 兼容。 |
| R-04 | 全局 | Kotlin 2.0.21 + Compose Compiler 2.0.21 | 需 `composeOptions { kotlinCompilerExtensionVersion = "2.0.21" }` 与 Kotlin 2.0 的 compose plugin（`org.jetbrains.kotlin.plugin.compose`）配套；旧 `kotlinCompilerExtensionVersion` 机制在 Kotlin 2.0 已变更。需 DevOps 按 2.0.21 正确配置，否则编译失败。 |
| R-05 | `ui/MainActivity.kt` 等 | Hilt 插件 | 使用 `@HiltAndroidApp/@AndroidEntryPoint/@HiltViewModel`，需 `com.google.dagger:hilt-android-gradle-plugin:2.51.1` 且 `kapt`/`ksp` 正确配置；否则注解处理失败。需编译门禁复验。 |

---

## 7. 修复优先级建议

1. **第一优先（合入前必改）**：B-01 ~ B-07 全部 7 个 Blocker。
2. **第二优先**：M-01 枚举大小写统一（否则设置页功能错误，且 UI 自动化测试的选中态断言无法通过）。
3. **第三优先**：R-01/R-03/R-04/R-05 依赖坐标确认（DevOps Phase 4 落盘 build.gradle.kts 时逐项核对）。
4. **回归**：以上修复后，跑 `TEST_PLAN.md` 定义的单元 + UI + 编译门禁全量复验。

> 本报告所有 Blocker/Major 均**未修改源码**（QA 职责边界），修复由主理人协调对应成员（UI：寇界面 / data：储得当 / devops：步可复）执行。
