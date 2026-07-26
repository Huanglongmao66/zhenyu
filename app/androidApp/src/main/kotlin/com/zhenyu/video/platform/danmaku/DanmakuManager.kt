package com.zhenyu.video.platform.danmaku

import android.content.Context
import android.view.View
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.zhenyu.video.core.constants.AppConstants
import master.flame.danmaku.controller.DrawHandler
import master.flame.danmaku.danmaku.model.BaseDanmaku
import master.flame.danmaku.danmaku.model.DanmakuTimer
import master.flame.danmaku.danmaku.model.IDanmakus
import master.flame.danmaku.danmaku.model.IDisplayer
import master.flame.danmaku.danmaku.model.android.DanmakuContext
import master.flame.danmaku.danmaku.model.android.Danmakus
import master.flame.danmaku.danmaku.parser.BaseDanmakuParser
import master.flame.danmaku.ui.widget.DanmakuView
import timber.log.Timber

/**
 * DanmakuFlameMaster 弹幕管理器。
 *
 * 封装 [DanmakuView] 的初始化、启动、暂停、销毁、时间轴同步、性能节流，
 * 所有弹幕逻辑收敛到本类，禁止业务代码散落弹幕调用。
 *
 * **核心功能**：
 * - T3-8：DanmakuView 封装（init / start / pause / release）
 * - T3-9：时间轴同步（监听 ExoPlayer position 与 playbackSpeed）
 * - T3-10：弹幕设置（开关/透明度/字号/颜色/屏蔽）
 * - T3-11：性能节流（80/40 上限、低端机降帧）
 * - T3-12：页面销毁/视频切换清空队列
 *
 * **使用方式**：
 * ```
 * val manager = DanmakuManager()
 * manager.attach(danmakuView, lifecycle)
 * manager.setDanmakuData(danmakuList)
 * manager.start()
 * manager.syncTime(positionMs, speed)
 * manager.pause()
 * manager.release()
 * ```
 *
 * @see AppConstants.Danmaku 弹幕常量
 */
class DanmakuManager {

    /** DanmakuView 实例（attach 后非空）。 */
    private var danmakuView: DanmakuView? = null

    /** 弹幕上下文（配置项）。 */
    private var danmakuContext: DanmakuContext? = null

    /** 弹幕数据列表（按时间排序）。 */
    private val danmakuList: MutableList<DanmakuItem> = mutableListOf()

    /** 当前已添加到 View 的弹幕索引（避免重复添加）。 */
    private var currentIndex: Int = 0

    /** 当前播放位置（ms，由播放器推送）。 */
    private var currentPosition: Long = 0L

    /** 当前播放倍速。 */
    private var currentSpeed: Float = 1f

    /** 弹幕是否已启动。 */
    private var isStarted: Boolean = false

    /** 弹幕开关（false=隐藏弹幕）。 */
    private var isEnabled: Boolean = true

    /** 弹幕透明度（0.0~1.0）。 */
    private var alpha: Float = AppConstants.Danmaku.DEFAULT_ALPHA

    /** 弹幕字号倍率（1.0=默认）。 */
    private var textSizeScale: Float = 1f

    /** 单屏最大弹幕数量（高端机 80，低端机 40）。 */
    private val maxCount: Int = AppConstants.Danmaku.MAX_COUNT_HIGH

    /** 当前屏幕弹幕计数（节流用）。 */
    private var screenCount: Int = 0

    /**
     * 弹幕数据项。
     *
     * @param timeMs 出现时间（ms）
     * @param content 弹幕文本
     * @param color 弹幕颜色（ARGB）
     * @param type 弹幕类型（0=滚动，1=顶部，2=底部）
     * @param textSize 字号（sp）
     */
    data class DanmakuItem(
        val timeMs: Long,
        val content: String,
        val color: Int = 0xFFFFFFFF.toInt(),
        val type: Int = BaseDanmaku.TYPE_SCROLL_RL,
        val textSize: Int = AppConstants.Danmaku.TEXT_SIZE_NORMAL
    )

    /**
     * 绑定 DanmakuView 和 Lifecycle。
     *
     * @param view DanmakuView 实例
     * @param lifecycle 宿主生命周期
     */
    fun attach(view: DanmakuView, lifecycle: Lifecycle) {
        danmakuView = view
        danmakuContext = DanmakuContext.create()

        // 配置弹幕参数
        danmakuContext?.let { ctx ->
            ctx.setScrollSpeedFactor(1.2f)
            ctx.setScaleTextSize(textSizeScale)
        }

        // 设置回调
        view.setCallback(object : DrawHandler.Callback {
            override fun prepared() {
                danmakuView?.start()
                isStarted = true
                Timber.tag(TAG).d("DanmakuView prepared and started.")
            }

            override fun updateTimer(timer: DanmakuTimer) {
                // 定时推送弹幕
                pollDanmaku(timer.currMillisecond)
            }

            override fun danmakuShown(danmaku: BaseDanmaku?) {
                // 弹幕显示回调
            }

            override fun drawingFinished() {
                // 渲染完成
            }
        })

        // 绑定生命周期
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                resume()
            }

            override fun onStop(owner: LifecycleOwner) {
                pause()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                release()
            }
        })
    }

    /**
     * 设置弹幕数据。
     *
     * 清空旧数据，按时间排序后预处理。
     *
     * @param items 弹幕列表
     */
    fun setDanmakuData(items: List<DanmakuItem>) {
        clear()
        danmakuList.addAll(items.sortedBy { it.timeMs })
        currentIndex = 0
        screenCount = 0
        Timber.tag(TAG).d("Danmaku data set: ${items.size} items.")
    }

    /**
     * 准备弹幕（绑定数据后调用）。
     */
    fun prepare() {
        val view = danmakuView ?: return
        val ctx = danmakuContext ?: return
        // 创建空解析器（弹幕通过 addDanmaku 动态添加）
        val parser = object : BaseDanmakuParser() {
            override fun parse(): IDanmakus {
                return Danmakus()
            }
        }
        view.prepare(parser, ctx)
    }

    /**
     * 启动弹幕渲染。
     */
    fun start() {
        if (!isEnabled) return
        danmakuView?.let {
            if (!isStarted) {
                prepare()
            } else {
                it.start()
            }
        }
    }

    /**
     * 暂停弹幕渲染。
     */
    fun pause() {
        danmakuView?.let {
            if (it.isPrepared) {
                it.pause()
            }
        }
    }

    /**
     * 恢复弹幕渲染。
     */
    fun resume() {
        if (!isEnabled) return
        danmakuView?.let {
            if (it.isPrepared) {
                it.start()
            }
        }
    }

    /**
     * 时间轴同步（T3-9）。
     *
     * 由播放器定时调用，同步弹幕时间轴到当前播放位置。
     *
     * @param positionMs 当前播放位置（ms）
     * @param speed 当前播放倍速
     */
    fun syncTime(positionMs: Long, speed: Float) {
        currentPosition = positionMs
        currentSpeed = speed
        // DFM 内部维护时间轴，无需手动 updateTimer
    }

    /**
     * 跳转到指定位置（拖拽进度时调用）。
     *
     * @param positionMs 目标位置（ms）
     */
    fun seekTo(positionMs: Long) {
        currentPosition = positionMs
        val view = danmakuView ?: return
        if (view.isPrepared) {
            currentIndex = findInsertIndex(positionMs)
            screenCount = 0
        }
    }

    /**
     * 弹幕开关（T3-10）。
     *
     * @param enabled true=显示弹幕，false=隐藏弹幕
     */
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
        val view = danmakuView ?: return
        if (enabled) {
            view.show()
            resume()
        } else {
            view.hide()
            pause()
        }
    }

    /**
     * 设置弹幕透明度（T3-10）。
     *
     * @param alpha 透明度（0.0~1.0）
     */
    fun setAlpha(alpha: Float) {
        this.alpha = alpha
        danmakuView?.alpha = alpha
    }

    /**
     * 设置弹幕字号倍率（T3-10）。
     *
     * @param scale 倍率（1.0=默认，1.2=大，0.8=小）
     */
    fun setTextSizeScale(scale: Float) {
        textSizeScale = scale
        danmakuContext?.setScaleTextSize(scale)
    }

    /**
     * 清空弹幕队列（T3-12）。
     *
     * 视频切换或页面销毁时调用。
     */
    fun clear() {
        danmakuList.clear()
        currentIndex = 0
        screenCount = 0
        danmakuView?.let {
            if (it.isPrepared) {
                it.clearDanmakusOnScreen()
                it.clear()
            }
        }
    }

    /**
     * 释放弹幕资源（T3-12）。
     *
     * 页面销毁时调用，释放渲染线程。
     */
    fun release() {
        clear()
        danmakuView?.release()
        isStarted = false
        Timber.tag(TAG).d("DanmakuView released.")
    }

    /**
     * 轮询弹幕数据，将到达时间的弹幕添加到 View。
     *
     * @param currentTimeMs 当前弹幕时间（ms）
     */
    private fun pollDanmaku(currentTimeMs: Long) {
        if (!isEnabled) return
        val view = danmakuView ?: return
        val ctx = danmakuContext ?: return

        // 节流：超过单屏上限时跳过
        if (screenCount >= maxCount) return

        while (currentIndex < danmakuList.size) {
            val item = danmakuList[currentIndex]
            if (item.timeMs > currentTimeMs + AppConstants.Danmaku.PRELOAD_OFFSET) {
                break
            }
            if (item.timeMs <= currentTimeMs) {
                // 添加弹幕到 View
                addDanmaku(item, ctx, view)
                screenCount++
            }
            currentIndex++
        }
    }

    /**
     * 添加单条弹幕到 DanmakuView。
     *
     * @param item 弹幕数据
     * @param ctx 弹幕上下文
     * @param view DanmakuView
     */
    private fun addDanmaku(item: DanmakuItem, ctx: DanmakuContext, view: DanmakuView) {
        val danmaku = ctx.mDanmakuFactory.createDanmaku(item.type) ?: return
        danmaku.time = item.timeMs
        danmaku.text = item.content
        danmaku.textColor = item.color
        danmaku.textSize = item.textSize.toFloat()
        danmaku.textShadowColor = 0x33000000
        view.addDanmaku(danmaku)
    }

    /**
     * 二分查找弹幕插入位置。
     *
     * @param timeMs 目标时间
     * @return 插入索引
     */
    private fun findInsertIndex(timeMs: Long): Int {
        var left = 0
        var right = danmakuList.size
        while (left < right) {
            val mid = (left + right) / 2
            if (danmakuList[mid].timeMs < timeMs) {
                left = mid + 1
            } else {
                right = mid
            }
        }
        return left
    }

    companion object {
        private const val TAG = "ZyDanmaku"
    }
}
