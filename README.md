# zhenyu（帧遇视频）

商用级视频播放 APP — KMP 共享业务层 + Android 原生 UI，覆盖长视频点播 + 抖音式竖屏短视频，含弹幕、缓存、加密、5 大主页（首页/发现/排行榜/找片/我的）。

> 当前状态：**阶段 5 收尾中**。T5-1~T5-13 已完成（播放器 UI、动画、内存/性能监控、机型适配、分区存储、后台保活、刘海屏/折叠屏、深色模式、权限 UI、R8 混淆、环境隔离、自动化测试通过），T5-14 Bug 修复与 T5-15 上线验收待完成。

---

## 一、项目简介

- **项目名称**：zhenyu（帧遇视频）
- **包名**：`com.zhenyu.video`
- **项目类型**：Kotlin Multiplatform（KMP）共享业务层 + Android 原生 UI 层
- **首期上线目标**：Android 端商用包

### 技术栈

- **Kotlin + Jetpack**：项目基础架构、生命周期管理、状态管理、组件化适配
- **ExoPlayer（Media3）**：核心播放器内核，流媒体解码、播放控制、自适应码率、离线缓存
- **Media3 Transformer**：替代 FFmpeg，视频裁剪/转码（T4-12）、帧提取（T4-11），复用核心 Media3 依赖无额外体积
- **DanmakuFlameMaster**：B 站开源弹幕渲染框架（Maven Central `com.github.ctiao:dfm:0.9.25`）
- **OkHttp**：网络请求、视频分片下载、断点续传、请求拦截
- **AES 加密**：视频分片加密、本地缓存加密、接口数据加密

### 核心能力（已实现）
- 长视频：HLS/DASH/MP4/FLV 播放、倍速、记忆播放、断点续传、离线缓存
- 短视频：上下滑动沉浸式 Feed、3 实例播放器池、秒开、无缝切换
- 弹幕：开关/透明度/字号/颜色/屏蔽、与播放精准同步
- 5 大主页：首页 / 发现 / 排行榜 / 找片 / 我的
- 安全：AES-128-CBC 分片加密、动态密钥、内存解密、防盗录防盗链
- 性能：帧率监控、卡顿检测、ANR WatchDog、内存泄漏检测（LeakCanary）
- 适配：分区存储、后台播放保活、刘海屏/挖孔屏/折叠屏、深色/浅色模式、高低端机型降级

---

## 二、架构概览

```
zhenyu (root)
├── :core                 # KMP 跨平台基础层（常量、模型、AES、日志、工具）
├── :app:shared           # KMP 共享业务层（ViewModel/Repository/网络/加密）
├── :app:androidApp       # Android 原生 UI（XML/ViewBinding/ExoPlayer/弹幕/FFmpeg）
├── :app:desktopApp       # Desktop(JVM) 入口（后续阶段）
├── :app:webApp           # Web(WasmJs/JS) 入口（后续阶段）
├── :app:iosApp           # iOS SwiftUI 入口（后续阶段）
└── :server               # Ktor 服务端（密钥下发、视频元数据、签名）
```

**分层**：`View(Activity/Fragment) → ViewModel(StateFlow) → Repository → {Remote(OkHttp), Local, Cache}`

Android 端严格遵循原始需求文档的 View 体系规范（XML 布局 + ViewBinding + Jetpack + ExoPlayer + ViewPager2 + RecyclerView + ConstraintLayout + TextureView）。详细架构见 [技术文档](./docs/技术文档.md)。

---

## 三、模块

| 模块 | 路径 | 说明 |
|------|------|------|
| Core | [core/](./core/src) | KMP 跨平台基础工具、模型、常量、加解密、日志 |
| Shared | [app/shared/](./app/shared/src) | KMP 共享业务逻辑（ViewModel/Repository/网络/加密） |
| Android | [app/androidApp/](./app/androidApp) | Android 原生 UI 入口、5 大 Fragment、播放器/弹幕/FFmpeg |
| Desktop | [app/desktopApp/](./app/desktopApp) | Desktop JVM 入口（后续阶段） |
| Web | [app/webApp/](./app/webApp) | Web WasmJs/JS 入口（后续阶段） |
| iOS | [app/iosApp/](./app/iosApp) | iOS SwiftUI 入口（后续阶段） |
| Server | [server/](./server/src/main/kotlin) | Ktor 服务端 |

---

## 四、快速开始

### 4.1 环境要求
- JDK 21、Android SDK（compileSdk 36）、Android Studio / IntelliJ IDEA
- Xcode 15+（iOS，后续阶段）、现代浏览器（Web，后续阶段）

### 4.2 构建与运行

| 目标 | 命令 |
|------|------|
| Android Debug | `./gradlew :app:androidApp:assembleDebug` |
| Android Release | `./gradlew :app:androidApp:assembleRelease` |
| Desktop 运行 | `./gradlew :app:desktopApp:run` |
| Web (Wasm) | `./gradlew :app:webApp:wasmJsBrowserDevelopmentRun` |
| Server | `./gradlew :server:run` |
| iOS | Xcode 打开 [app/iosApp](./app/iosApp) 运行 |

> Windows 使用 `gradlew.bat` 代替 `./gradlew`。

### 4.3 测试

```bash
./gradlew :app:shared:testAndroidHostTest   # Android
./gradlew :app:shared:jvmTest               # Desktop
./gradlew :app:shared:wasmJsTest            # Web Wasm
./gradlew :app:shared:jsTest                # Web JS
./gradlew :app:shared:iosSimulatorArm64Test # iOS
./gradlew :server:test                      # Server
```

---

## 五、文档索引

完整文档位于 [docs/](./docs)，建议阅读顺序：

| 文档 | 说明 | 适用对象 |
|------|------|----------|
| [技术文档](./docs/技术文档.md) | 架构基线、技术选型、MVVM 分层、业务方案、常量与色值（**必读**） | 全员 |
| [开发文档](./docs/开发文档.md) | 环境、构建、代码规范、Git、测试 | 开发者 |
| [开发任务规划](./docs/开发任务规划.md) | 6 阶段任务清单与依赖 | 开发者 / PM |
| [注意事项](./docs/注意事项.md) | 全局避坑要点、上线验收清单 | 全员 |
| [开发要点记录](./docs/开发要点记录.md) | 每次会话/会议要点档案 | 全员 |
| [使用文档](./docs/使用文档.md) | 构建/部署/运行/排查 | 运维 / 测试 / 集成方 |
| [用户文档](./docs/用户文档.md) | 产品功能、5 大主页、播放器、FAQ | 终端用户 |

### 原始需求文档（参考）

- [Kotlin+Jetpack+ExoPlayer+FFmpeg+DanmakuFlameMaster+OkHttp+AES 开发文档](./docs/Kotlin+Jetpack+ExoPlayer+FFmpeg+DanmakuFlameMaster+OkHttp+AES视频APP开发文档（注意事项+开发任务+分阶段开发）.md)
- [短视频 APP 五页面布局方案](./docs/短视频APP【首页_发现_排行榜_找片_我的】五页面标准布局方案与开发注意事项.md)
- [视频 APP 两大核心页面布局方案](./docs/视频APP两大核心页面布局方案（长视频%20+%20短视频%20商用最优方案）.md)

---

## 六、技术栈

- Kotlin `2.4.10`、AGP `9.0.1`、Kotlinx Coroutines `1.11.0`
- AndroidX Lifecycle `2.11.0-beta01`、AppCompat `1.7.1`、Core `1.15.0`、Activity `1.10.1`
- Ktor `3.5.1`（Server + Client）、Logback `1.5.38`
- Android：compileSdk 36 / minSdk 24 / targetSdk 36
- 已引入：Media3 `1.4.1`（ExoPlayer/HLS/DASH/UI/datasource-okhttp/Transformer）、OkHttp `4.12.0`、Coil `2.7.0`、Timber `5.0.1`、Jetpack Navigation `2.8.0`、androidx.datastore `1.1.1`、kotlinx-serialization `1.7.3`、Material `1.12.0`、ConstraintLayout `2.1.4`、ViewPager2 `1.1.0`、RecyclerView `1.3.2`、DanmakuFlameMaster `0.9.25`、LeakCanary `2.14`
- 依赖统一管理：[gradle/libs.versions.toml](./gradle/libs.versions.toml)
- CI/CD：[GitHub Actions](.github/workflows/build-apk.yml) 自动构建 Debug/Release APK + 单元测试

> **开发优先级**：以手机端（Android）为主，所有功能/UI/适配/性能优化均以手机端体验为首要目标。
> **代码注释**：全量 KDoc 注释，接入 Dokka 自动生成 API 文档，详见 [开发文档 §4.2](./docs/开发文档.md)。

---

## 七、开发流程

1. 阅读 [技术文档](./docs/技术文档.md) 与 [注意事项](./docs/注意事项.md)
2. 按 [开发任务规划](./docs/开发任务规划.md) 阶段任务推进
3. 遵守 [开发文档](./docs/开发文档.md) 中的代码规范与 Git 工作流
4. 每次会话结束后在 [开发要点记录](./docs/开发要点记录.md) 追加要点
5. 架构决策变更必须先更新技术文档，再编码

---

## 八、参考

- [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html)
- [Media3 / ExoPlayer](https://developer.android.com/media/media3)
- [DanmakuFlameMaster](https://github.com/Bilibili/DanmakuFlameMaster)
- [OkHttp](https://square.github.io/okhttp/)
- [Ktor](https://ktor.io/)
