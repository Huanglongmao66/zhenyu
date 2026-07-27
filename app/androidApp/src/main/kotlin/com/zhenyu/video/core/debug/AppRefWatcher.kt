package com.zhenyu.video.core.debug

import android.app.Application
import com.zhenyu.video.core.constants.AppConstants
import leakcanary.AppWatcher
import leakcanary.LeakCanary

/**
 * 内存泄漏检测管理器（T5-3）。
 *
 * 基于 [LeakCanary](https://square.github.io/leakcanary/) 实现，覆盖播放器/弹幕/网络/Media3 Transformer
 * 等关键模块的泄漏检测：
 *
 * **自动检测**（LeakCanary 默认开启）：
 * - `Activity` 销毁后弱引用回收检测（如 [com.zhenyu.video.feature.player.PlayerActivity]）。
 * - `Fragment` 销毁后检测（如首页/发现/排行榜/找片/我的）。
 * - `ViewModel` 销毁后检测（如 [com.zhenyu.video.feature.home.HomeViewModel]）。
 * - `View` 从窗口 detach 后检测（自定义 View 含动画时尤为重要，如 [com.zhenyu.video.ui.widget.LoadingView]）。
 *
 * **手动 watch**（[watch]）：
 * - 全局单例持有的临时对象（如 `boundLifecycle`、`OkHttpClient` 连接池）。
 * - 异步任务中持有的对象（如 [com.zhenyu.video.platform.media.VideoTrimmer] 的 Transformer 回调）。
 *
 * **资源释放审计**（[auditResourceRelease]）：
 * - 统一记录关键模块释放调用情况，便于排查"未调用 release/cancel"导致的泄漏。
 *
 * **使用约束**：
 * - 仅在 [AppConstants.DEBUG]=true 时启用，Release 包不接入，避免影响线上性能。
 * - LeakCanary 通过 `debugImplementation` 引入，Release 构建自动剔除。
 *
 * 使用方式：
 * ```
 * // App.onCreate 中
 * AppRefWatcher.init(this)
 *
 * // 手动 watch
 * AppRefWatcher.watch(weaklyHeldObject, "PlayerManager.boundLifecycle")
 *
 * // 释放审计
 * AppRefWatcher.auditResourceRelease("PlayerManager.release", "ok")
 * ```
 *
 * @see AppConstants.DEBUG 全局调试开关
 */
object AppRefWatcher {

    /** 是否已初始化（避免重复初始化）。 */
    @Volatile
    private var initialized: Boolean = false

    /**
     * 初始化 LeakCanary（仅 Debug 构建生效）。
     *
     * LeakCanary 2.x 通过 ContentProvider 自动完成内部初始化，
     * 此方法仅用于覆盖默认配置（dump heap 开关等）。
     *
     * - Debug：覆盖 LeakCanary.config，启用 Activity/Fragment/ViewModel/View 自动检测。
     * - Release：直接返回，不接入任何检测逻辑。
     *
     * @param app Application 实例（保留参数以便未来切换到手动初始化）
     */
    fun init(app: Application) {
        if (!AppConstants.DEBUG) {
            // Release 构建：不接入 LeakCanary
            return
        }
        if (initialized) return
        initialized = true

        // 覆盖 LeakCanary 默认配置：
        // - dumpHeap：保留 heap dump，便于线下分析
        @Suppress("UnusedVariable")
        val ignored = app // 预留参数，便于未来切换到手动初始化方案
        val config = LeakCanary.config.copy(
            dumpHeap = true
        )
        LeakCanary.config = config
    }

    /**
     * 手动 watch 一个应该被弱引用回收的对象。
     *
     * 适用于全局单例持有的临时对象（如 `boundLifecycle`），弱引用 5s 后仍未回收则判定为泄漏。
     *
     * 注意：仅 Debug 构建生效；Release 包为 no-op。
     *
     * @param obj 待检测对象
     * @param name 描述名（用于泄漏报告定位）
     */
    fun watch(obj: Any, name: String) {
        if (!AppConstants.DEBUG) return
        if (!initialized) return
        AppWatcher.objectWatcher.expectWeaklyReachable(obj, name)
    }

    /**
     * 资源释放审计日志。
     *
     * 记录关键模块（播放器/弹幕/网络/Transformer）的释放调用情况，
     * 便于在出现泄漏时回溯"是否调用了 release/cancel"。
     *
     * 使用方式：
     * ```
     * AppRefWatcher.auditResourceRelease("PlayerManager.release", "ok")
     * AppRefWatcher.auditResourceRelease("DanmakuView.release", "skip: not attached")
     * ```
     *
     * @param module 模块名（如 "PlayerManager.release"）
     * @param result 释放结果（"ok" / "skip: 原因" / "fail: 原因"）
     */
    fun auditResourceRelease(module: String, result: String) {
        if (!AppConstants.DEBUG) return
        timber.log.Timber.tag("ZyLeakAudit").d("$module -> $result")
    }

    /**
     * 是否启用了 LeakCanary 检测。
     *
     * 用于业务代码判断是否需要做额外的检测逻辑（如手动 watch）。
     *
     * @return true=已启用，false=未启用（Release 构建）
     */
    fun isEnabled(): Boolean {
        return AppConstants.DEBUG && initialized
    }
}
