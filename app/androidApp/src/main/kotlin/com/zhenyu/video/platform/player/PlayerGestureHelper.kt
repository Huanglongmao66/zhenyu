package com.zhenyu.video.platform.player

import android.content.Context
import android.media.AudioManager
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import com.zhenyu.video.core.utils.TimeUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 播放器手势控制器。
 *
 * 处理播放器区域的触摸手势，支持：
 * - **左侧上下滑动**：调节屏幕亮度
 * - **右侧上下滑动**：调节音量
 * - **左右滑动**：快进/快退视频进度
 * - **单击**：显示/隐藏控制栏
 * - **双击**：播放/暂停
 *
 * 手势浮窗（亮度/音量/进度）通过 [GestureFloatController] 显示，
 * 位于屏幕中央，半透明黑色背景。
 *
 * 规范：
 * - 手势优先级：纵向 > 横向（先判断方向，再决定处理类型）。
 * - 滑动阈值：8dp 以下视为点击，超过才进入滑动调节。
 * - 亮度调节范围：0 ~ 1.0（Window.attributes.screenBrightness）。
 * - 音量调节范围：0 ~ [AudioManager.getStreamMaxVolume]。
 * - 进度调节：每像素对应 1 秒（总时长 100s 以上时按比例缩放）。
 *
 * @param context 上下文
 * @param window 用于调节亮度的 Activity Window
 * @param view 手势作用的 View（用于获取尺寸和显示浮窗）
 * @param listener 手势回调（控制栏显隐、播放暂停、seek）
 */
class PlayerGestureHelper(
    private val context: Context,
    private val window: Window,
    private val view: View,
    private val listener: OnGestureListener
) {

    /** 手势类型枚举。 */
    private enum class GestureType {
        NONE,
        BRIGHTNESS,
        VOLUME,
        PROGRESS
    }

    /** 手势回调接口。 */
    interface OnGestureListener {
        /** 单击：显示/隐藏控制栏。 */
        fun onSingleTap()

        /** 双击：播放/暂停。 */
        fun onDoubleTap()

        /**
         * 进度调节完成，执行 seek。
         *
         * @param positionMs 目标位置（ms）
         */
        fun onSeek(positionMs: Long)

        /**
         * 获取当前播放位置（ms）。
         */
        fun getCurrentPosition(): Long

        /**
         * 获取视频总时长（ms）。
         */
        fun getDuration(): Long

        /**
         * 获取当前是否正在播放。
         */
        fun isPlaying(): Boolean
    }

    /** 音频管理器（调节音量）。 */
    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** 手势浮窗控制器。 */
    private val gestureFloat = GestureFloatController(context, view)

    /** 手势检测器。 */
    private val gestureDetector: GestureDetector

    /** 当前手势类型。 */
    private var currentGesture = GestureType.NONE

    /** 手势按下时的 X 坐标。 */
    private var downX = 0f

    /** 手势按下时的 Y 坐标。 */
    private var downY = 0f

    /** 手势按下时的亮度值。 */
    private var downBrightness = 0f

    /** 手势按下时的音量值。 */
    private var downVolume = 0

    /** 手势按下时的播放位置。 */
    private var downPosition = 0L

    /** 进度调节的目标位置（ms）。 */
    private var targetPosition = 0L

    /** 是否已经触发过滑动（避免小幅度移动误触发）。 */
    private var hasMoved = false

    /** 滑动阈值（dp，超过才视为滑动手势）。 */
    private val touchSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop

    init {
        gestureDetector = GestureDetector(context, GestureListener())
        gestureDetector.setOnDoubleTapListener(DoubleTapListener())
    }

    /**
     * 处理触摸事件。
     *
     * @param event 触摸事件
     * @return 是否消费了事件
     */
    fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                hasMoved = false
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY

                if (!hasMoved) {
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        hasMoved = true
                        determineGestureType(dx, dy)
                        onGestureStart()
                    }
                }

                if (hasMoved && currentGesture != GestureType.NONE) {
                    onGestureProgress(dx, dy)
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                if (hasMoved && currentGesture == GestureType.PROGRESS) {
                    listener.onSeek(targetPosition)
                }
                if (hasMoved) {
                    gestureFloat.hide()
                }
                currentGesture = GestureType.NONE
            }
        }

        return true
    }

    /**
     * 根据滑动方向和按下位置判断手势类型。
     *
     * @param dx 水平位移
     * @param dy 垂直位移
     */
    private fun determineGestureType(dx: Float, dy: Float) {
        if (abs(dy) > abs(dx)) {
            val viewWidth = view.width
            currentGesture = if (downX < viewWidth / 2f) {
                GestureType.BRIGHTNESS
            } else {
                GestureType.VOLUME
            }
        } else {
            currentGesture = GestureType.PROGRESS
        }
    }

    /**
     * 手势开始时记录初始值。
     */
    private fun onGestureStart() {
        when (currentGesture) {
            GestureType.BRIGHTNESS -> {
                downBrightness = window.attributes.screenBrightness
                if (downBrightness < 0f) downBrightness = 0.5f
                gestureFloat.showBrightness(downBrightness)
            }
            GestureType.VOLUME -> {
                downVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                gestureFloat.showVolume(downVolume, max)
            }
            GestureType.PROGRESS -> {
                downPosition = listener.getCurrentPosition()
                targetPosition = downPosition
                gestureFloat.showProgress(
                    listener.getCurrentPosition(),
                    listener.getDuration()
                )
            }
            GestureType.NONE -> Unit
        }
    }

    /**
     * 手势进行中更新数值。
     *
     * @param dx 水平位移
     * @param dy 垂直位移
     */
    private fun onGestureProgress(dx: Float, dy: Float) {
        val viewHeight = view.height
        val viewWidth = view.width

        when (currentGesture) {
            GestureType.BRIGHTNESS -> {
                val delta = -dy / viewHeight
                val brightness = max(0f, min(1f, downBrightness + delta))
                val layoutParams = window.attributes
                layoutParams.screenBrightness = brightness
                window.attributes = layoutParams
                gestureFloat.updateBrightness(brightness)
            }

            GestureType.VOLUME -> {
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val delta = (-dy / viewHeight) * maxVol * 1.5f
                val volume = max(0, min(maxVol, downVolume + delta.toInt()))
                audioManager.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    volume,
                    0
                )
                gestureFloat.updateVolume(volume, maxVol)
            }

            GestureType.PROGRESS -> {
                val duration = listener.getDuration()
                if (duration <= 0) return
                val secondsPerPixel = when {
                    duration > 3600_000L -> 5
                    duration > 1800_000L -> 3
                    else -> 2
                }
                val deltaMs = (dx / viewWidth) * duration * 0.5f
                targetPosition = max(0L, min(duration, downPosition + deltaMs.toLong()))
                gestureFloat.updateProgress(targetPosition, duration)
            }

            GestureType.NONE -> Unit
        }
    }

    /**
     * 单击/双击手势监听器。
     */
    private inner class GestureListener : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            listener.onSingleTap()
            return true
        }
    }

    /**
     * 双击手势监听器。
     */
    private inner class DoubleTapListener : GestureDetector.OnDoubleTapListener {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            return true
        }

        override fun onDoubleTapEvent(e: MotionEvent): Boolean {
            if (e.action == MotionEvent.ACTION_UP) {
                listener.onDoubleTap()
            }
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            return false
        }
    }
}
