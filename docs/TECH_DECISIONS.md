# 技术决策清单（全团队对齐锚点 / 唯一版本真相源）

> 主理人 段周全 制定。所有成员必须严格遵循，不得擅自更换选型；有异议回传主理人协调。
> 项目：iOS 26 Safari 高保真复刻（Android 端，系统默认 WebView 内核，自用不上架）

## 一、客户端技术栈

| 项 | 选型 | 版本 | 备注 |
|---|---|---|---|
| 语言 | Kotlin | 2.0.21 | 当前稳定版 |
| UI 框架 | Jetpack Compose + Material 3 | BOM 2024.12.01 | Compose Compiler Plugin 2.0.21 |
| 构建插件 | Android Gradle Plugin | 8.7.3 | 稳定版 |
| Gradle | Gradle Wrapper | 8.9 | 由 wrapper 统一，勿手改 |
| DI | Hilt | 2.51.1 | 二选一：Hilt（本项目选定） |
| 网络库 | Retrofit + OkHttp | 2.11.0 / 4.12.0 | 二选一：Retrofit（本项目选定） |
| 序列化 | kotlinx.serialization | 1.7.3 | JSON，与 Retrofit 通过 converter 集成 |
| 本地库 | Room | 2.6.1 | 书签/历史/标签/设置 |
| WebView 增强 | androidx.webkit | 1.12.1 | 内核使用系统默认 Android System WebView |
| 图片加载 | Coil | 2.7.0 | 起始页站点图标 |
| 首选项 | DataStore | 1.1.1 | 设置项持久化 |

## 二、SDK 与编译目标

| 项 | 值 |
|---|---|
| minSdk | 24（Android 7.0） |
| targetSdk | 35 |
| compileSdk | 35 |
| JVM Target | 17 |
| 命名空间 | `com.ios26.safari` |

## 三、后端技术栈

| 项 | 选型 | 版本 |
|---|---|---|
| 框架 | Ktor（二选一，本项目选定） | 2.3.12 |
| 序列化 | kotlinx.serialization | 1.7.3 |
| 数据库 | PostgreSQL（云同步/推荐源） | 16 |
| 缓存 | Redis | 7 |
| 部署 | Docker / 可运行于 CI | — |

## 四、关键实现约束

1. **高斯模糊 / Liquid Glass 适配**：
   - Android 12（API 31）及以上用 `RenderEffect.createBlurEffect` 实现真高斯模糊。
   - 低于 API 31 走降级：半透明着色 + `renderscript`/`Bitmap` 模糊工具，保证视觉一致。
   - 悬浮工具栏、地址栏、标签卡片、菜单弹层统一使用毛玻璃组件封装。
2. **内核**：使用系统默认 WebView（`android.webkit.WebView`），不集成第三方内核。
3. **界面还原基线**（iOS 26 Safari）：
   - Liquid Glass 液态玻璃材质；悬浮三按钮（后退 / 地址 / 菜单）。
   - 滚动时地址栏收缩为药丸，上滑恢复。
   - 三种地址栏布局：Compact（默认）/ Top / Bottom。
   - 卡片式多标签管理、起始页（收藏格 + 隐私报告）、深浅色跟随系统。
4. **功能范围（尽可能完整）**：多标签、地址栏搜索/导航、前进后退刷新、书签、历史、无痕模式、下载、分享、阅读器、页面查找、设置、起始页。

## 五、模块划分与落盘路径

| 模块 | 负责成员 | 落盘根路径 |
|---|---|---|
| 构建脚手架 / Gradle / CI / 签名打包 | 步可复（devops） | `app/build.gradle.kts`、`build.gradle.kts`、`gradle/`、`settings.gradle.kts`、`.github/workflows/` |
| Compose 界面 / 状态管理 / 动效 | 寇界面（ui） | `app/src/main/java/com/ios26/safari/ui/` |
| 数据模型 / Room / 网络层 / Repository | 储得当（data） | `app/src/main/java/com/ios26/safari/data/`、`domain/` |
| 服务端 API | 毕联通（backend） | `backend/src/main/kotlin/`、`docs/API_CONTRACT.md` |
| 单元测试 / UI 测试 / 质量门禁 | 严过关（qa） | `app/src/test/`、`app/src/androidTest/` |

## 六、统一回传格式（所有成员）

```
【产出摘要】…
【关键决策】…
【文件清单】<落盘的绝对路径>
【风险与待确认】…
```
