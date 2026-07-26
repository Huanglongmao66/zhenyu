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

/**
 * 手势浮窗控制器。
 *
 * 用于显示亮度/音量/进度调节时的中央浮窗提示，
 * 包含图标、文字、进度条三部分。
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
    }

    /**
     * 显示亮度调节浮窗。
     *
     * @param brightness 亮度值（0 ~ 1）
     */
    fun showBrightness(brightness: Float) {
        iconView.setImageResource(R.drawable.ic_brightness)
        updateBrightness(brightness)
        floatView.visibility = View.VISIBLE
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
     * @param volume 当前音量
     * @param maxVolume 最大音量
     */
    fun showVolume(volume: Int, maxVolume: Int) {
        iconView.setImageResource(
            if (volume == 0) R.drawable.ic_volume_mute else R.drawable.ic_volume
        )
        updateVolume(volume, maxVolume)
        floatView.visibility = View.VISIBLE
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
     * @param positionMs 当前位置（ms）
     * @param durationMs 总时长（ms）
     */
    fun showProgress(positionMs: Long, durationMs: Long) {
        iconView.setImageResource(R.drawable.ic_seek)
        updateProgress(positionMs, durationMs)
        floatView.visibility = View.VISIBLE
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
     */
    fun hide() {
        floatView.visibility = View.GONE
    }
}
