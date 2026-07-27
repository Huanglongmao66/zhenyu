package com.zhenyu.video.core.perf

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Printer
import android.view.Choreographer
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.debug.AppRefWatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import java.util.concurrent.atomic.AtomicLong

/**
 * 性能监控器（T5-4：卡顿优化 + 帧率监控 + ANR 修复）。
 *
 * 集成三大性能监控能力，统一在 Debug 构建启用，Release 自动 no-op：
 *
 * **1. 帧率监控（[FrameRateMonitor]）**：
 * - 基于 [Choreographer.FrameCallback] 监听 VSYNC，统计每 60 帧平均帧时长。
 * - 帧时长 > 16ms（60fps 标线）记 W，> 33ms（30fps）记 E。
 * - 通过 [currentFps] StateFlow 暴露实时帧率，供 UI 展示与阈值告警。
 *
 * **2. 卡顿检测（[blockThresholdMs]）**：
 * - 通过 [Looper.setMessageLogging] 监控主线程消息处理耗时。
 * - 单条消息 > 100ms 记 W（轻微卡顿），> 500ms 记 E（严重卡顿，疑似 ANR 前兆）。
 * - 自动记录堆栈到 [AppRefWatcher.auditResourceRelease] 便于排查。
 *
 * **3. ANR 监听（[AnrWatchDog]）**：
 * - 子线程定时 ping 主线程（默认 5s 一次）。
 * - 主线程连续 5s 未响应即判定为 ANR，记录主线程堆栈。
 * - 与系统 ANR 弹窗互补，可在系统弹窗前主动记录现场。
 *
 * **使用约束**：
 * - 仅在 [AppConstants.DEBUG]=true 时启用，Release 自动 no-op 避免线上损耗。
 * - 监控本身不能引入额外卡顿（如禁用耗时回调、避免在 VSYNC 回调中做重计算）。
 *
 * 使用方式：
 * ```
 * // App.onCreate
 * PerformanceMonitor.start()
 * // 业务订阅帧率
 * PerformanceMonitor.currentFps.collect { fps -> updateFpsView(fps) }
 * // App.onTerminate
 * PerformanceMonitor.stop()
 * ```
 *
 * @see AppConstants.DEBUG 调试开关
 */
object PerformanceMonitor {

    private const val TAG = "ZyPerf"

    /** 卡顿警告阈值（ms，单条主线程消息处理超过此值记 W）。 */
    private const val BLOCK_WARN_THRESHOLD_MS: Long = 100L

    /** 严重卡顿阈值（ms，单条主线程消息处理超过此值记 E，疑似 ANR 前兆）。 */
    private const val BLOCK_SEVERE_THRESHOLD_MS: Long = 500L

    /** ANR 判定阈值（ms，主线程无响应超过此值判定为 ANR）。 */
    private const val ANR_THRESHOLD_MS: Long = 5000L

    /** ANR 检测轮询间隔（ms）。 */
    private const val ANR_CHECK_INTERVAL_MS: Long = 2000L

    /** 帧率统计窗口（每 N 帧输出一次平均帧率）。 */
    private const val FPS_FRAME_WINDOW: Int = 60

    /** 60 FPS 标线（每帧最长 16ms）。 */
    private const val FPS_60_FRAME_MS: Long = 16L

    /** 30 FPS 标线（每帧最长 33ms）。 */
    private const val FPS_30_FRAME_MS: Long = 33L

    /** 当前实时帧率（FPS，每 60 帧更新一次）。 */
    private val _currentFps = MutableStateFlow(60)
    val currentFps: StateFlow<Int> = _currentFps.asStateFlow()

    /** 当前是否已启动监控。 */
    @Volatile
    private var started: Boolean = false

    /** 帧率回调（Choreographer）。 */
    private val frameCallback = Choreographer.FrameCallback {
        onFrame()
    }

    /** 帧数计数（达到 [FPS_FRAME_WINDOW] 输出一次）。 */
    private val frameCount = AtomicLong(0)

    /** 帧统计起始时间戳（纳秒）。 */
    private val frameStartTime = AtomicLong(0)

    /** ANR 检测线程。 */
    private var anrThread: Thread? = null

    /** ANR 检测 Handler（子线程）。 */
    private var anrHandler: Handler? = null

    /** ANR 检测主线程 ping Handler。 */
    private val mainHandler = Handler(Looper.getMainLooper())

    /** ANR 检测 ping 时间戳（主线程收到即更新）。 */
    private val anrPingTimestamp = AtomicLong(0)

    /** 卡顿检测消息开始时间戳（仅用于 [Looper.setMessageLogging]）。 */
    private val blockStartTime = AtomicLong(0)

    /** ANR 主线程 ping Runnable。 */
    private val anrPingRunnable = Runnable {
        anrPingTimestamp.set(SystemClock.uptimeMillis())
    }

    /**
     * 启动性能监控。
     *
     * - Debug 构建：启用帧率监控 + 卡顿检测 + ANR 监听。
     * - Release 构建：直接返回，无任何操作。
     *
     * 调用时机：[com.zhenyu.video.App.onCreate] 中调用，应用退出时调用 [stop]。
     */
    fun start() {
        if (!AppConstants.DEBUG) return
        if (started) return
        started = true

        startFrameMonitor()
        startBlockMonitor()
        startAnrWatchDog()

        Timber.tag(TAG).i("PerformanceMonitor started.")
    }

    /**
     * 停止性能监控，释放所有监听。
     *
     * 调用时机：[com.zhenyu.video.App.onTerminate] 或测试代码清理时。
     */
    fun stop() {
        if (!started) return
        started = false

        stopFrameMonitor()
        stopBlockMonitor()
        stopAnrWatchDog()

        Timber.tag(TAG).i("PerformanceMonitor stopped.")
    }

    // ============================
    // 1. 帧率监控
    // ============================

    /**
     * 启动帧率监控。
     *
     * 注册 [Choreographer.FrameCallback]，监听 VSYNC 信号统计帧时长。
     */
    private fun startFrameMonitor() {
        frameStartTime.set(System.nanoTime())
        frameCount.set(0)
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    /**
     * 停止帧率监控。
     */
    private fun stopFrameMonitor() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    /**
     * VSYNC 帧回调处理。
     *
     * 每收到一帧累加计数，达到 [FPS_FRAME_WINDOW] 计算平均帧时长与 FPS。
     */
    private fun onFrame() {
        if (!started) return
        val count = frameCount.incrementAndGet()
        if (count % FPS_FRAME_WINDOW.toLong() == 0L) {
            val startNanos = frameStartTime.get()
            val nowNanos = System.nanoTime()
            val durationNanos = nowNanos - startNanos
            val avgFrameMs = durationNanos / FPS_FRAME_WINDOW / 1_000_000
            val fps = if (avgFrameMs > 0) (1000 / avgFrameMs).toInt() else 0
            _currentFps.value = fps
            // 阈值告警
            when {
                avgFrameMs > FPS_30_FRAME_MS -> {
                    Timber.tag(TAG).e("Frame drop: avg=${avgFrameMs}ms, fps=$fps (<30fps)")
                }
                avgFrameMs > FPS_60_FRAME_MS -> {
                    Timber.tag(TAG).w("Frame slow: avg=${avgFrameMs}ms, fps=$fps (<60fps)")
                }
            }
            // 重置窗口
            frameStartTime.set(nowNanos)
        }
        // 继续监听下一帧
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    // ============================
    // 2. 卡顿检测（主线程消息耗时监控）
    // ============================

    /**
     * 启动卡顿检测。
     *
     * 通过 [Looper.setMessageLogging] 监听主线程每条消息处理开始/结束，
     * 计算耗时，超过阈值记录日志。
     *
     * 注意：此 API 已被废弃（API 30+ 推荐使用 [android.os.Trace]），
     * 但作为兼容方案，仍是检测主线程消息耗时的有效手段。
     */
    private fun startBlockMonitor() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Looper.getMainLooper().setMessageLogging(Printer { log ->
                if (log.startsWith(">>>>> Dispatching")) {
                    // 消息开始分发：记录起始时间（独立于 ANR 检测变量）
                    blockStartTime.set(SystemClock.uptimeMillis())
                } else if (log.startsWith("<<<<< Finished")) {
                    // 消息处理结束：计算耗时
                    val duration = SystemClock.uptimeMillis() - blockStartTime.get()
                    if (duration > BLOCK_SEVERE_THRESHOLD_MS) {
                        Timber.tag(TAG).e("Severe block: ${duration}ms (疑似 ANR 前兆)")
                        AppRefWatcher.auditResourceRelease("PerformanceMonitor.block", "severe: ${duration}ms")
                    } else if (duration > BLOCK_WARN_THRESHOLD_MS) {
                        Timber.tag(TAG).w("Block: ${duration}ms")
                    }
                }
            })
        }
    }

    /**
     * 停止卡顿检测。
     */
    private fun stopBlockMonitor() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Looper.getMainLooper().setMessageLogging(null)
        }
    }

    // ============================
    // 3. ANR 监听
    // ============================

    /**
     * 启动 ANR 监听。
     *
     * 子线程定时（[ANR_CHECK_INTERVAL_MS]）向主线程发送 ping，
     * 主线程收到后更新 [anrPingTimestamp]。
     * 若主线程连续 [ANR_THRESHOLD_MS] 未更新时间戳，判定为 ANR。
     */
    private fun startAnrWatchDog() {
        anrThread = Thread({
            anrPingTimestamp.set(SystemClock.uptimeMillis())
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(ANR_CHECK_INTERVAL_MS)
                } catch (_: InterruptedException) {
                    break
                }
                val lastPing = anrPingTimestamp.get()
                val now = SystemClock.uptimeMillis()
                // 发送 ping 到主线程
                mainHandler.post(anrPingRunnable)
                // 检查主线程是否响应
                Thread.sleep(200)
                val afterPing = anrPingTimestamp.get()
                val silentDuration = now - lastPing
                if (afterPing < now && silentDuration >= ANR_THRESHOLD_MS) {
                    // 主线程已 ANR_THRESHOLD_MS 未响应，判定为 ANR
                    reportAnr(silentDuration)
                }
            }
        }, "ZyAnrWatchDog").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    /**
     * 停止 ANR 监听。
     */
    private fun stopAnrWatchDog() {
        anrThread?.interrupt()
        anrThread = null
    }

    /**
     * 报告 ANR，记录主线程堆栈。
     *
     * @param silentDuration 主线程无响应时长（ms）
     */
    private fun reportAnr(silentDuration: Long) {
        val mainThread = Looper.getMainLooper().thread
        val mainStack = mainThread.stackTrace
        val stackTraceStr = mainStack.joinToString("\n") { "  at $it" }
        Timber.tag(TAG).e("ANR detected: main thread silent ${silentDuration}ms\n$stackTraceStr")
        AppRefWatcher.auditResourceRelease("PerformanceMonitor.anr", "silent=${silentDuration}ms")
    }
}
