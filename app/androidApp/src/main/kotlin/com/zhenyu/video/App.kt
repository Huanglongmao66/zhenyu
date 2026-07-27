package com.zhenyu.video

import android.app.Application
import com.zhenyu.video.BuildConfig
import com.zhenyu.video.core.debug.AppRefWatcher
import com.zhenyu.video.core.log.ReleaseTree
import com.zhenyu.video.core.perf.PerformanceMonitor
import com.zhenyu.video.network.HttpClient
import com.zhenyu.video.network.MockSignKeyProvider
import com.zhenyu.video.network.MockTokenProvider
import com.zhenyu.video.network.NetworkMonitor
import com.zhenyu.video.network.SignKeyProvider
import com.zhenyu.video.network.TokenProvider
import com.zhenyu.video.platform.player.PlaybackService
import com.zhenyu.video.storage.StorageHolder
import timber.log.Timber

/**
 * 全局 Application 类。
 *
 * 负责：
 * - 初始化日志框架（Timber）：
 *   - Debug 构建：种植 [Timber.DebugTree]，开启详细日志（含调用栈）。
 *   - Release 构建：种植 [ReleaseTree]，仅 WARN/ERROR，并脱敏敏感字段（密钥/Token/视频地址/手机号）。
 * - 初始化 DataStore（密钥缓存/历史搜索/播放记忆/用户偏好）。
 * - 初始化网络监听（[NetworkMonitor]）。
 * - 初始化内存泄漏检测（[AppRefWatcher] / LeakCanary，T5-3）。
 * - 初始化性能监控（[PerformanceMonitor]：帧率/卡顿/ANR，T5-4）。
 * - 注册后台播放通知渠道（[PlaybackService]，T5-7）。
 * - 后续阶段将在此初始化 OkHttp、密钥管理等全局单例。
 *
 * 在 [AndroidManifest.xml] 中通过 `android:name=".App"` 注册。
 *
 * @see BuildConfig.DEBUG 构建类型开关
 * @see ReleaseTree Release 脱敏 Tree
 * @see NetworkMonitor 网络状态监听器
 * @see AppRefWatcher 内存泄漏检测管理器
 * @see PerformanceMonitor 性能监控器
 * @see PlaybackService 后台播放保活服务
 */
class App : Application() {

    /** 网络状态监听器（全局单例）。 */
    lateinit var networkMonitor: NetworkMonitor
        private set

    /**
     * 应用启动入口，初始化全局组件。
     *
     * 注意：禁止在此方法中执行耗时操作，避免影响冷启动速度。
     * 步骤1：初始化 Timber 日志（按构建类型种植不同 Tree）。
     * 步骤2：初始化 DataStore（密钥缓存/历史搜索/播放记忆/用户偏好）。
     * 步骤3：初始化网络监听（注册 ConnectivityManager 回调）。
     * 步骤4：初始化 OkHttp 客户端（注入 Token/签名提供者，阶段 2+ 替换 mock）。
     * 步骤5：初始化内存泄漏检测（LeakCanary 自动检测 Activity/Fragment/ViewModel/View）。
     * 步骤6：初始化性能监控（帧率监控 + 卡顿检测 + ANR 监听，仅 Debug 构建）。
     * 步骤7：注册后台播放通知渠道（Android 8.0+ 必需，T5-7）。
     */
    override fun onCreate() {
        super.onCreate()

        // 步骤1：初始化 Timber 日志（T5-12 改用 BuildConfig.DEBUG，区分 Debug/Release 构建）
        if (BuildConfig.DEBUG) {
            // Debug 构建：开启详细日志，打印调用栈
            Timber.plant(Timber.DebugTree())
        } else {
            // Release 构建：脱敏日志，仅 WARN/ERROR
            // 避坑：禁止在 Release 种植 DebugTree，会泄露密钥/视频地址/隐私信息
            Timber.plant(ReleaseTree())
        }

        // 步骤2：初始化 DataStore（密钥缓存/历史搜索/播放记忆/用户偏好）
        StorageHolder.init(this)

        // 步骤3：初始化网络监听（注册 ConnectivityManager 回调，UI/Repository 订阅 networkStatus）
        networkMonitor = NetworkMonitor(this).also { it.start() }

        // 步骤4：初始化 OkHttp 客户端（T5-12 按 BuildConfig.USE_MOCK 注入 Mock 或真实 Provider）
        // - Debug 构建（USE_MOCK=true）：注入 MockTokenProvider / MockSignKeyProvider
        // - Release 构建（USE_MOCK=false）：注入真实 Token/签名密钥（从 BuildConfig 读取）
        val tokenProvider: TokenProvider = if (BuildConfig.USE_MOCK) {
            MockTokenProvider()
        } else {
            TokenProvider { BuildConfig.API_TOKEN }
        }
        val signKeyProvider: SignKeyProvider = if (BuildConfig.USE_MOCK) {
            MockSignKeyProvider()
        } else {
            SignKeyProvider { BuildConfig.SIGN_KEY }
        }
        HttpClient.init(tokenProvider, signKeyProvider)

        // 步骤5：初始化内存泄漏检测（仅 Debug 构建，自动检测 Activity/Fragment/ViewModel/View 泄漏）
        AppRefWatcher.init(this)

        // 步骤6：初始化性能监控（帧率监控 + 卡顿检测 + ANR 监听，仅 Debug 构建）
        PerformanceMonitor.start()

        // 步骤7：注册后台播放通知渠道（T5-7，Android 8.0+ 必需）
        PlaybackService.createNotificationChannel(this)
    }

    /**
     * 应用终止时注销网络监听、性能监控，避免回调泄漏。
     *
     * 注意：Android 不保证调用 [onTerminate]（仅模拟器可靠），
     * 真机进程被杀时直接退出，无需手动注销（进程级资源）。
     */
    override fun onTerminate() {
        super.onTerminate()
        PerformanceMonitor.stop()
        if (::networkMonitor.isInitialized) {
            networkMonitor.stop()
        }
    }
}
