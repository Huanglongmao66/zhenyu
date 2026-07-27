# =============================================================================
# zhenyu 视频 APP ProGuard / R8 混淆规则（T5-11）
# =============================================================================
# 本规则文件配套 build.gradle.kts 的 release { isMinifyEnabled = true } 使用。
# 设计原则：
# 1. 保留所有对外暴露的入口类（Application/Activity/Service/Receiver/Provider）
# 2. 保留反射调用的核心类（播放器/加密/弹幕/FFmpeg 替代/网络）
# 3. 保留序列化数据类（kotlinx.serialization @Serializable）
# 4. 保留 KMP expect/actual 共享业务层（跨平台反射访问）
# 5. 保留第三方库的反射入口（OkHttp/Media3/DanmakuFlameMaster/Coil/Timber）
# =============================================================================

# ---------- 通用属性保留 ----------
# 保留注解、内部类、签名、异常、源文件名（堆栈可读性）
-keepattributes *Annotation*,InnerClasses,Signature,Exceptions,EnclosingMethod,SourceFile,LineNumberTable
# 保留泛型签名（序列化反反射需要）
-keepattributes Signature
# 保留 Kotlin Metadata（反射访问 Kotlin 类需要）
-keep class kotlin.Metadata { *; }

# =============================================================================
# 一、应用核心类（com.zhenyu.video 包下）
# =============================================================================

# ---------- 1.1 入口类（Application/Activity/Service/Receiver/Provider） ----------
# Application 入口（App.kt 在 AndroidManifest.xml 中注册）
-keep class com.zhenyu.video.App { *; }

# 所有 Activity / Fragment（反射实例化 + ViewBinding 引用）
-keep class com.zhenyu.video.feature.** extends android.app.Activity { *; }
-keep class com.zhenyu.video.feature.** extends androidx.fragment.app.Fragment { *; }
-keep class com.zhenyu.video.MainActivity { *; }

# Service（PlaybackService / ZyDownloadService 等前台服务）
-keep class com.zhenyu.video.platform.player.PlaybackService { *; }
-keep class com.zhenyu.video.platform.download.** { *; }
-keep class com.zhenyu.video.platform.download.ZyDownloadService { *; }

# ---------- 1.2 播放器核心（platform/player + platform/media） ----------
# PlayerManager（全局 ExoPlayer 单例，外部反射访问）
-keep class com.zhenyu.video.platform.player.PlayerManager { *; }
# 播放降级链路（PlaybackFallback 三级降级，sealed class 反射）
-keep class com.zhenyu.video.platform.media.PlaybackFallback { *; }
-keep class com.zhenyu.video.platform.media.PlaybackFallback$* { *; }
# 视频裁剪/转码（Media3 Transformer 替代 FFmpeg）
-keep class com.zhenyu.video.platform.media.VideoTrimmer { *; }
-keep class com.zhenyu.video.platform.media.VideoTrimmer$* { *; }
-keep class com.zhenyu.video.platform.media.VideoFrameExtractor { *; }
-keep class com.zhenyu.video.platform.media.VideoFrameExtractor$* { *; }
# FFmpeg 替代评估器
-keep class com.zhenyu.video.platform.ffmpeg.FfmpegAlternativeEvaluator { *; }
# 手势/控制器（被 Activity 反射调用）
-keep class com.zhenyu.video.platform.player.PlayerGestureHelper { *; }
-keep class com.zhenyu.video.platform.player.GestureFloatController { *; }

# ---------- 1.3 加密核心（platform/crypto + core/crypto） ----------
# AES 加解密（KMP expect/actual，反射访问）
-keep class com.zhenyu.video.core.crypto.AesCrypto { *; }
-keep class com.zhenyu.video.core.crypto.AesCryptoException { *; }
# Android actual 实现
-keep class com.zhenyu.video.core.crypto.** { *; }
# 视频分片解密 DataSource（Media3 反射创建 Factory）
-keep class com.zhenyu.video.platform.crypto.AesCipherDataSource { *; }
-keep class com.zhenyu.video.platform.crypto.AesCipherDataSource$Factory { *; }
# 缓存加密 Sink（Media3 反射创建 Factory）
-keep class com.zhenyu.video.platform.crypto.EncryptedCacheSink { *; }
-keep class com.zhenyu.video.platform.crypto.EncryptedCacheSink$Factory { *; }
# 加密播放统一入口工厂
-keep class com.zhenyu.video.platform.crypto.EncryptedPlaybackFactory { *; }
# 动态密钥 Provider（接口 + 实现，反射访问）
-keep class com.zhenyu.video.core.crypto.KeyProvider { *; }
-keep class com.zhenyu.video.core.crypto.KeyProvider$* { *; }
-keep class com.zhenyu.video.platform.crypto.RemoteKeyProvider { *; }

# ---------- 1.4 弹幕核心（platform/danmaku） ----------
# DanmakuManager（封装 DanmakuFlameMaster）
-keep class com.zhenyu.video.platform.danmaku.DanmakuManager { *; }
-keep class com.zhenyu.video.platform.danmaku.DanmakuManager$DanmakuItem { *; }

# ---------- 1.5 下载与存储（platform/download + core/storage） ----------
# DownloadManagerWrapper（封装 Media3 DownloadManager）
-keep class com.zhenyu.video.platform.download.DownloadManagerWrapper { *; }
# 分区存储适配（T5-6）
-keep class com.zhenyu.video.core.storage.ScopedStorageHelper { *; }

# ---------- 1.6 权限申请（core/permission，T5-10） ----------
-keep class com.zhenyu.video.core.permission.PermissionHelper { *; }

# ---------- 1.7 调试与性能（core/debug + core/perf） ----------
# LeakCanary 包装（仅 Debug 生效，但避免 Release 反射报错）
-keep class com.zhenyu.video.core.debug.AppRefWatcher { *; }
# 性能监控
-keep class com.zhenyu.video.core.perf.PerformanceMonitor { *; }
# 机型适配
-keep class com.zhenyu.video.core.utils.DevicePerformanceHelper { *; }
# 刘海屏适配（T5-8）
-keep class com.zhenyu.video.core.utils.DisplayCutoutHelper { *; }

# ---------- 1.8 基础设施（ui/base + ui/anim + ui/dialog + ui/widget） ----------
# BaseActivity / BaseFragment / BaseViewModel（被继承，放在 ui/base 避免与 shared 模块 core.base 包名冲突）
-keep class com.zhenyu.video.ui.base.** { *; }
# BaseRepository（shared 模块 core.base，KMP 共享层）
-keep class com.zhenyu.video.data.repository.BaseRepository { *; }
# 动画工具（AnimRegistry 反射访问）
-keep class com.zhenyu.video.ui.anim.AnimRegistry { *; }
# 弹窗注册（DialogRegistry 反射访问）
-keep class com.zhenyu.video.ui.dialog.DialogRegistry { *; }
# 自定义 Widget（StateView / LoadingView 反射实例化）
-keep class com.zhenyu.video.ui.widget.StateView { *; }
-keep class com.zhenyu.video.ui.widget.LoadingView { *; }
-keep class com.zhenyu.video.ui.widget.WidgetRegistry { *; }

# ---------- 1.9 数据层（data/repository + data/model + data/api） ----------
# Repository（接口 + 实现被 ViewModel 反射访问）
-keep class com.zhenyu.video.data.repository.VideoRepository { *; }
-keep class com.zhenyu.video.data.repository.BaseRepository { *; }
-keep class com.zhenyu.video.data.api.** { *; }
# DTO 数据类（kotlinx.serialization @Serializable 反射访问，详见第四节）
-keep class com.zhenyu.video.data.model.** { *; }

# ---------- 1.10 ViewModel（feature/*） ----------
# ViewModel 子类（Activity/Fragment 通过 ViewModelProvider 反射创建）
-keep class com.zhenyu.video.feature.**ViewModel { *; }

# ---------- 1.11 网络层（network + core/network） ----------
# OkHttp 客户端单例 + 拦截器（反射注册到 OkHttpClient）
-keep class com.zhenyu.video.network.** { *; }
-keep class com.zhenyu.video.core.network.** { *; }

# ---------- 1.12 KMP 共享层常量（core/constants） ----------
# AppConstants（被全工程反射访问常量）
-keep class com.zhenyu.video.core.constants.AppConstants { *; }
-keep class com.zhenyu.video.core.constants.AppConstants$* { *; }

# =============================================================================
# 二、第三方库 keep 规则
# =============================================================================

# ---------- 2.1 Media3 / ExoPlayer ----------
# Media3 已自带 consumer proguard，以下为补充：
# HLS / DASH 解析器使用 org.xmlpull.v1（部分设备无内置，需保留）
-keep class org.xmlpull.v1.** { *; }
-keepclassmembers class org.xmlpull.v1.** { *; }
# Media3 Transformer（视频转码/裁剪，T4-12）
-keep class androidx.media3.transformer.** { *; }
# Media3 DataSource 扩展点（自定义 AesCipherDataSource 继承 BaseDataSource）
-keep class androidx.media3.datasource.BaseDataSource { *; }
-keep class androidx.media3.datasource.DataSource { *; }
-keep class androidx.media3.datasource.DataSink { *; }

# ---------- 2.2 OkHttp / Okio ----------
# OkHttp 已自带 consumer proguard，但为反射注册拦截器保留：
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }
# OkHttp 平台检测（Platform.findPlatform 反射）
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ---------- 2.3 DanmakuFlameMaster（弹幕） ----------
# 群组 com.github.ctiao，包含 native 渲染器与 JNI 调用
-keep class tv.cjump.master.** { *; }
-keep class master.flame.danmaku.** { *; }
# 弹幕 JSON 解析（底层用 org.json，需保留）
-keep class org.json.** { *; }

# ---------- 2.4 Coil（图片加载） ----------
# Coil 已自带 consumer proguard，无需额外配置
# 仅保留 Coil 的 Extension 函数反射入口
-keep class coil.** { *; }

# ---------- 2.5 Timber（日志） ----------
-keep class timber.log.Timber { *; }
-keep class timber.log.Timber$* { *; }
-keep class timber.log.Timber$Tree { *; }

# ---------- 2.6 LeakCanary（仅 Debug 生效，但避免 Release 误报） ----------
-dontwarn com.squareup.leakcanary.**
-keep class com.squareup.leakcanary.** { *; }

# =============================================================================
# 三、Kotlin / Kotlinx 库 keep 规则
# =============================================================================

# ---------- 3.1 Kotlin Coroutines ----------
-keep class kotlinx.coroutines.** { *; }
-keepclassmembers class kotlinx.coroutines.** { *; }
# 协程内部状态机（suspend 函数编译产物）
-keepclassmembers class kotlin.coroutines.Continuation { *; }
# 协程异常处理器（CoroutineExceptionHandler 反射）
-keep class kotlinx.coroutines.CoroutineExceptionHandler { *; }
-keep class kotlinx.coroutines.CoroutineExceptionHandler$Key { *; }

# ---------- 3.2 Kotlinx Serialization ----------
# @Serializable 注解的类保留（DTO 反射访问）
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
# Kotlinx Serialization 编译产物（serializer 反射）
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
# @Serializable 标注的类（companion.serializer() 反射）
-keep,includedescriptorclasses class com.zhenyu.video.**$$serializer { *; }
# 序列化器接口
-keep class kotlinx.serialization.** { *; }

# ---------- 3.3 Kotlin Reflect（如使用） ----------
-dontwarn kotlin.reflect.**

# =============================================================================
# 四、Android 基础 keep 规则
# =============================================================================

# ---------- 4.1 ViewBinding ----------
# ViewBinding 生成的 Binding 类（Activity/Fragment 反射 inflate）
-keep class com.zhenyu.video.databinding.** { *; }
-keep class com.zhenyu.video.databinding.**$* { *; }

# ---------- 4.2 R 资源类 ----------
# 防止 R 类被移除（资源 id 反射访问）
-keep class com.zhenyu.video.R { *; }
-keep class com.zhenyu.video.R$* { *; }

# ---------- 4.3 Native 方法 ----------
-keepclasseswithmembernames class * {
    native <methods>;
}

# ---------- 4.4 枚举 ----------
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ---------- 4.5 Parcelable ----------
-keep class android.os.Parcelable { *; }
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}

# =============================================================================
# 五、KMP 跨平台 expect/actual 类保留
# =============================================================================
# KMP 的 expect/actual 在 Android 端被编译为同一个类，
# 跨平台反射访问（如 AesCrypto）需要保留 actual 实现类。

# :core 模块 actual 实现（androidMain）
-keep class com.zhenyu.video.core.crypto.android.** { *; }
-keep class com.zhenyu.video.core.log.android.** { *; }
-keep class com.zhenyu.video.core.storage.android.** { *; }
-keep class com.zhenyu.video.core.utils.android.** { *; }

# :app:shared 模块 actual 实现（androidMain）
-keep class com.zhenyu.video.data.repository.android.** { *; }
-keep class com.zhenyu.video.feature.android.** { *; }

# =============================================================================
# 六、优化与压缩
# =============================================================================
# 启用 R8 完整模式（AGP 8.0+ 默认）后以下规则可减少包体：
# 移除未使用的 Log.d 调用（Release 包仅保留 w/e）
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
}
-assumenosideeffects class timber.log.Timber$Tree {
    public void d(...);
    public void v(...);
}
# 注意：保留 Timber.tag().w()/e()/i()，便于线上问题排查
