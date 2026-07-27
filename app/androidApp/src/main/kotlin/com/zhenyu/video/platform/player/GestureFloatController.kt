package com.zhenyu.video.platform.player

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.zhenyu.video.R
import com.zhenyu.video.core.utils.TimeUtils
import com.zhenyu.video.ui.anim.AnimRegistry

/**
 * 手势浮窗控制器。
 *
 * 用于显示亮度/音量/进度调节时的中央浮窗提示，
 * 包含图标、文字、进度条三部分。
 *
 * **T5-1 增强**：浮窗显隐接入 [AnimRegistry]：
 * - 显示：透明度 0→1 + 缩放 0.8→1.0，200ms 减速插值。
 * - 隐藏：透明度 1→0 + 缩放 1.0→0.9，300ms 加速插值，动画结束后置 GONE。
 * - 同一类型连续更新（如亮度调节中）：仅刷新数据，不重复播放进入动画。
 * - 低端机：自动降级为纯透明度渐变（详见 [AnimRegistry]）。
 *
 * 使用方式：
 * ```
 * val controller = GestureFloatController(context, containerView)
 * controller.showBrightness(0.5f)
 * controller.updateBrightness(0.8f)
 * controller.hide()
 * ```
 *
 * @param context 上下文
 * @param container 浮窗挂载的容器 View
 */
class GestureFloatController(
    private val context: Context,
    private val container: View
) {

    /** 浮窗根 View。 */
    private val floatView: View

    /** 图标 ImageView。 */
    private val iconView: ImageView

    /** 文字 TextView。 */
    private val textView: TextView

    /** 进度条。 */
    private val progressBar: ProgressBar

    /** 当前是否处于可见态（用于区分首次显示与连续更新）。 */
    private var isCurrentlyVisible: Boolean = false

    init {
        val inflater = LayoutInflater.from(context)
        floatView = inflater.inflate(R.layout.view_gesture_float, null)
        iconView = floatView.findViewById(R.id.iv_gesture_icon)
        textView = floatView.findViewById(R.id.tv_gesture_text)
        progressBar = floatView.findViewById(R.id.pb_gesture_progress)

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            leftMargin = 0
            topMargin = 0
        }
        (container as? FrameLayout)?.addView(floatView, params)
        // 初始隐藏，等待手势触发时再播放进入动画
        floatView.visibility = View.GONE
        floatView.alpha = 0f
    }

    /**
     * 显示亮度调节浮窗。
     *
     * - 当前不可见：播放 [AnimRegistry.animateGestureFloatIn] 进入动画。
     * - 当前可见：仅刷新图标与数值，不重复进入动画。
     *
     * @param brightness 亮度值（0 ~ 1）
     */
    fun showBrightness(brightness: Float) {
        iconView.setImageResource(R.drawable.ic_brightness)
        updateBrightness(brightness)
        playShowIfNeeded()
    }

    /**
     * 更新亮度值。
     *
     * @param brightness 亮度值（0 ~ 1）
     */
    fun updateBrightness(brightness: Float) {
        val percent = (brightness * 100).toInt()
        textView.text = "$percent%"
        progressBar.progress = percent
    }

    /**
     * 显示音量调节浮窗。
     *
     * - 当前不可见：播放 [AnimRegistry.animateGestureFloatIn] 进入动画。
     * - 当前可见：仅刷新图标与数值，不重复进入动画。
     *
     * @param volume 当前音量
     * @param maxVolume 最大音量
     */
    fun showVolume(volume: Int, maxVolume: Int) {
        iconView.setImageResource(
            if (volume == 0) R.drawable.ic_volume_mute else R.drawable.ic_volume
        )
        updateVolume(volume, maxVolume)
        playShowIfNeeded()
    }

    /**
     * 更新音量值。
     *
     * @param volume 当前音量
     * @param maxVolume 最大音量
     */
    fun updateVolume(volume: Int, maxVolume: Int) {
        iconView.setImageResource(
            if (volume == 0) R.drawable.ic_volume_mute else R.drawable.ic_volume
        )
        val percent = if (maxVolume > 0) (volume * 100 / maxVolume) else 0
        textView.text = "$percent%"
        progressBar.progress = percent
    }

    /**
     * 显示进度调节浮窗。
     *
     * - 当前不可见：播放 [AnimRegistry.animateGestureFloatIn] 进入动画。
     * - 当前可见：仅刷新图标与数值，不重复进入动画。
     *
     * @param positionMs 当前位置（ms）
     * @param durationMs 总时长（ms）
     */
    fun showProgress(positionMs: Long, durationMs: Long) {
        iconView.setImageResource(R.drawable.ic_seek)
        updateProgress(positionMs, durationMs)
        playShowIfNeeded()
    }

    /**
     * 更新进度值。
     *
     * @param positionMs 当前位置（ms）
     * @param durationMs 总时长（ms）
     */
    fun updateProgress(positionMs: Long, durationMs: Long) {
        val current = TimeUtils.formatPlayerTime(positionMs)
        val total = TimeUtils.formatPlayerTime(durationMs)
        textView.text = "$current / $total"
        val percent = if (durationMs > 0) (positionMs * 100 / durationMs).toInt() else 0
        progressBar.progress = percent
    }

    /**
     * 隐藏浮窗。
     *
     * **T5-1**：使用 [AnimRegistry.animateGestureFloatOut] 播放退出动画（300ms），
     * 动画结束后置 GONE，避免遮挡播放器。
     */
    fun hide() {
        if (!isCurrentlyVisible) return
        isCurrentlyVisible = false
        AnimRegistry.animateGestureFloatOut(floatView)
    }

    /**
     * 按需播放进入动画。
     *
     * 仅在当前不可见时调用 [AnimRegistry.animateGestureFloatIn]，避免重复动画干扰手势操作。
     */
    private fun playShowIfNeeded() {
        if (isCurrentlyVisible) return
        isCurrentlyVisible = true
        AnimRegistry.animateGestureFloatIn(floatView)
    }
}
