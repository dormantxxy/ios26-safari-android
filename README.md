# iOS 26 Safari（Android 高保真复刻）

基于系统默认 WebView 内核，复刻 iOS 26 Safari 视觉与交互的安卓浏览器（自用，不上架）。
UI 采用 Jetpack Compose + Material 3，Liquid Glass（毛玻璃）在 API 31+ 使用 `RenderEffect` 真高斯模糊，低版本走 Bitmap 降级方案。

包名：`com.ios26.safari` ｜ 版本锚点：[docs/TECH_DECISIONS.md](docs/TECH_DECISIONS.md)

## 技术栈

| 项 | 版本 |
|---|---|
| Kotlin / Compose Compiler | 2.0.21（官方 `org.jetbrains.kotlin.plugin.compose`） |
| AGP / Gradle Wrapper | 8.7.3 / 8.9 |
| Compose BOM | 2024.12.01（Material 3 + icons-extended） |
| Hilt / KSP | 2.51.1 / 2.0.21-1.0.27 |
| Room / Retrofit / OkHttp | 2.6.1 / 2.11.0 / 4.12.0 |
| kotlinx.serialization | 1.7.3 |
| DataStore / Coil / Coroutines | 1.1.1 / 2.7.0 / 1.9.0 |
| minSdk / targetSdk / compileSdk | 24 / 35 / 35 ｜ JVM Target 17 |

## 构建方式

### 本地构建

需要 JDK 17 与 Android SDK Platform 35（`ANDROID_HOME` 已配置），在项目根目录执行：

```bash
chmod +x ./gradlew        # Windows 用 gradlew.bat
./gradlew assembleDebug   # 产物：app/build/outputs/apk/debug/app-debug.apk
```

其他常用命令：

```bash
./gradlew test                # 本地单元测试
./gradlew lint                # 静态检查
./gradlew assembleRelease     # release 包（无注入密钥时回退 debug 签名）
```

### CI 构建（GitHub Actions）

将仓库推送到新建 GitHub 仓库即可自动触发 `.github/workflows/build.yml`：

- 触发条件：`push`、`pull_request`、`workflow_dispatch`
- 环境：`ubuntu-latest` + JDK 17 (Temurin) + Android SDK（GitHub 托管 runner 自带）
- 流程：`chmod +x gradlew` → `assembleDebug` → 上传 APK 为 Artifact
- 下载：进入对应 Actions 运行详情页，从 **Artifacts** 下载 `ios26-safari-debug-apk`

推送 `v*` 标签时额外触发 release job：构建 `assembleRelease` 并用 `softprops/action-gh-release` 创建 Release、附加 APK。

### 签名说明

- `debug` 使用 AGP 默认 `debug.keystore`，开箱即用，**CI 无需任何密钥即可产出可安装 APK**。
- `release` 优先读取环境变量 `SIGNING_KEYSTORE_FILE` / `SIGNING_KEYSTORE_PASSWORD` /
  `SIGNING_KEY_ALIAS` / `SIGNING_KEY_PASSWORD`；未注入时自动回退 debug 签名以保证出包。
- 密钥文件与密码**不得提交进仓库**，应存入 GitHub Secrets，并在 CI 中写入 runner 临时文件后注入上述变量。

## 功能

- 标签页管理、起始页（收藏格 / 隐私报告）、地址栏搜索与导航
- 前进 / 后退 / 刷新、页面查找、阅读器模式
- 书签、历史、无痕模式、下载、系统分享
- 设置（地址栏布局 Compact/Top/Bottom、搜索引擎、深浅色主题、后端地址）
- 三种地址栏布局、滚动收缩药丸地址栏、悬浮三按钮菜单、Liquid Glass 视觉

## 模块结构

```
.
├── app/
│   ├── build.gradle.kts              # 依赖与构建配置（DevOps）
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # 权限 / Application / Activity（B-07）
│       │   ├── java/com/ios26/safari/
│       │   │   ├── SafariApplication.kt   # @HiltAndroidApp
│       │   │   ├── ui/                    # Compose 界面 / 状态 / 动效
│       │   │   ├── data/                  # Room / 网络 / Repository
│       │   │   ├── domain/                # 领域模型 / 接口
│       │   │   └── di/                    # Hilt Module
│       │   └── res/                       # 主题 / 字符串 / 自适应图标
│       ├── test/                          # 本地单元测试
│       └── androidTest/                   # Compose UI 测试
├── backend/                               # Ktor 服务端（可选联调）
├── docs/                                  # 技术决策 / QA 发现 / API 契约
├── gradle/wrapper/                        # Gradle 8.9 wrapper
├── .github/workflows/build.yml            # CI 流水线
├── settings.gradle.kts / build.gradle.kts / gradle.properties
```

## 已知限制 / 待复验

- 本地沙箱无 Android SDK，**客户端尚未经过真实编译**；脚手架已按版本锚点静态核对，正确性以 CI 首次真实构建为准。
- QA 静态审查中的 Blocker（B-01~B-06：`Bitmap`/`setContent` import、Boolean `.get()`、
  `BrowserCommand.DesktopMode`、`onPrev` 命名统一、`KeyboardOptions` 去重）经复核**已由 UI/data 成员返工修复**；
  但仍需以 CI 真实编译为最终门禁，若首次构建报错请对照 `docs/QA_FINDINGS.md` §1 定位。
- 后端为可选联调项（默认 token 为开发弱口令），自用场景下可不部署；`usesCleartextTraffic=true` 为本地
  `http://10.0.2.2:8080` 联调开放，正式使用时建议收敛为 network security config。
- release 当前 `isMinifyEnabled=false`（优先保证出包），后续可按需开启 R8 并复核 `proguard-rules.pro`。
