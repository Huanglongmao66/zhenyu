package com.zhenyu.video.ui.anim

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.utils.DevicePerformanceHelper

/**
 * 全局动画集合（T5-1/T5-2 实现）。
 *
 * 统一管理播放器控制栏显隐、手势浮窗、播放按钮按压、加载动画、状态页切换等动画，
 * 全局三档时长，禁止超长动画。
 *
 * 强制规范（详见 [注意事项 §九](docs/注意事项.md) 与 [技术文档 §8](docs/技术文档.md)）：
 * - 时长三档：[AppConstants.Anim.ANIM_FAST]（200ms）/ [AppConstants.Anim.ANIM_NORMAL]（250ms）/ [AppConstants.Anim.ANIM_SLOW]（300ms）。
 * - **禁止** >500ms 超长动画。
 * - **禁止**对视频画布（`TextureView`/`SurfaceView`）做缩放/位移/旋转动画（极易黑屏、闪烁、解码异常）。
 * - **禁止**帧动画/GIF 高频循环（高耗电、占播放线程）。
 * - **禁止**弹簧抖动动画（破坏沉浸式极简风格）。
 * - **禁止**弹幕图层叠加动画（弹幕错位、渲染卡顿）。
 * - 低端机关闭复杂动画，仅保留基础渐变（详见 [shouldSkipComplexAnim]）。
 * - 动画与播放/控件状态联动，无无效/残留动画。
 *
 * 必做动画：
 * - 控制栏显隐：透明度渐变 + 垂直位移回弹（显示 250ms、隐藏 200ms）。
 * - 手势反馈浮窗：透明度渐变 + 缩放微动（出现 200ms、消失 300ms）。
 * - 播放按钮状态：按压 1.0f→0.95f→1.0f 回弹。
 * - 加载/缓冲：环形匀速旋转 + 透明度呼吸。
 * - 横竖屏切换：全局画布平滑缩放过渡，**不重建播放器实例**。
 * - 弹幕设置弹窗：底部弹出平移 + 背景变暗渐变。
 * - 视频切换：画面淡入淡出交叉渐变。
 * - 缓存进度：属性值平滑更新，不瞬间跳变。
 *
 * 使用方式：
 * ```
 * AnimRegistry.animateControllerShow(controllerView) { /* 动画结束 */ }
 * AnimRegistry.animateButtonPress(playButton)
 * val loading = AnimRegistry.createLoadingBreathing(loadingView)
 * loading.start()
 * ```
 *
 * @see AppConstants.Anim 动画时长常量
 * @see DevicePerformanceHelper 低端机检测
 */
object AnimRegistry {

    /** 控制栏垂直位移幅度（dp，显示时从下方回弹进入）。 */
    private const val CONTROLLER_TRANSLATE_DP: Float = 24f

    /** 按钮按压回弹最小缩放值。 */
    private const val BUTTON_PRESS_SCALE: Float = 0.95f

    /** 呼吸动画最大透明度。 */
    private const val BREATHING_MAX_ALPHA: Float = 1.0f

    /** 呼吸动画最小透明度。 */
    private const val BREATHING_MIN_ALPHA: Float = 0.4f

    /** 加载环形旋转一周时长（ms）。 */
    private const val LOADING_ROTATE_DURATION: Int = 1000

    /**
     * 控制栏显示动画（T5-1）。
     *
     * 透明度 0→1 + 垂直位移（CONTROLLER_TRANSLATE_DP dp → 0），250ms 减速插值。
     * 低端机降级为纯透明度渐变。
     *
     * @param view 控制栏根视图
     * @param onEnd 动画结束回调（可空）
     */
    fun animateControllerShow(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.visibility = View.VISIBLE
        view.alpha = 0f
        view.translationY = if (shouldSkipComplexAnim(view)) 0f else dpToPx(view, CONTROLLER_TRANSLATE_DP).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(AppConstants.Anim.ANIM_NORMAL.toLong())
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * 控制栏隐藏动画（T5-1）。
     *
     * 透明度 1→0 + 垂直位移（0 → CONTROLLER_TRANSLATE_DP dp），200ms 加速插值。
     * 低端机降级为纯透明度渐变。
     *
     * @param view 控制栏根视图
     * @param onEnd 动画结束回调（动画结束后通常会设置 View.GONE）
     */
    fun animateControllerHide(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.alpha = 1f
        view.translationY = 0f
        view.animate()
            .alpha(0f)
            .translationY(if (shouldSkipComplexAnim(view)) 0f else dpToPx(view, CONTROLLER_TRANSLATE_DP).toFloat())
            .setDuration(AppConstants.Anim.ANIM_FAST.toLong())
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                view.visibility = View.GONE
                onEnd?.invoke()
            }
            .start()
    }

    /**
     * 状态页淡入动画（T5-1）。
     *
     * 用于加载/错误/空状态切换时，状态视图进入时的透明度渐变，250ms 减速插值。
     *
     * @param view 状态页根视图
     * @param onEnd 动画结束回调
     */
    fun animateStateIn(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.visibility = View.VISIBLE
        view.alpha = 0f
        view.animate()
            .alpha(1f)
            .setDuration(AppConstants.Anim.ANIM_NORMAL.toLong())
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * 状态页淡出动画（T5-1）。
     *
     * 用于内容加载完成、状态页退出时的透明度渐变，200ms 加速插值。
     * 动画结束后视图被移除，避免残留。
     *
     * @param view 状态页根视图
     * @param onEnd 动画结束回调（通常会从父容器移除该视图）
     */
    fun animateStateOut(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.alpha = 1f
        view.animate()
            .alpha(0f)
            .setDuration(AppConstants.Anim.ANIM_FAST.toLong())
            .setInterpolator(AccelerateInterpolator())
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * 手势浮窗出现动画（T5-1）。
     *
     * 透明度 0→1 + 缩放 0.8f→1.0f，200ms 减速插值。
     * 用于亮度/音量/进度手势触发时的浮窗显示。
     *
     * @param view 手势浮窗视图
     * @param onEnd 动画结束回调
     */
    fun animateGestureFloatIn(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.visibility = View.VISIBLE
        view.alpha = 0f
        view.scaleX = if (shouldSkipComplexAnim(view)) 1f else 0.8f
        view.scaleY = if (shouldSkipComplexAnim(view)) 1f else 0.8f
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(AppConstants.Anim.ANIM_FAST.toLong())
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * 手势浮窗消失动画（T5-1）。
     *
     * 透明度 1→0 + 缩放 1.0f→0.9f，300ms 加速插值。
     * 动画结束后视图被隐藏，避免遮挡播放器。
     *
     * @param view 手势浮窗视图
     * @param onEnd 动画结束回调
     */
    fun animateGestureFloatOut(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.alpha = 1f
        view.animate()
            .alpha(0f)
            .scaleX(if (shouldSkipComplexAnim(view)) 1f else 0.9f)
            .scaleY(if (shouldSkipComplexAnim(view)) 1f else 0.9f)
            .setDuration(AppConstants.Anim.ANIM_SLOW.toLong())
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                view.visibility = View.GONE
                onEnd?.invoke()
            }
            .start()
    }

    /**
     * 播放按钮按压回弹动画（T5-1）。
     *
     * 缩放 1.0f→0.95f→1.0f，总时长 200ms（按下 100ms + 回弹 100ms）。
     * 用于播放/暂停/上一集/下一集等按钮点击反馈。
     *
     * @param view 按钮视图
     */
    fun animateButtonPress(view: View) {
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
        view.animate()
            .scaleX(BUTTON_PRESS_SCALE)
            .scaleY(BUTTON_PRESS_SCALE)
            .setDuration((AppConstants.Anim.ANIM_FAST / 2).toLong())
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration((AppConstants.Anim.ANIM_FAST / 2).toLong())
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .start()
            }
            .start()
    }

    /**
     * 视频切换淡入动画（T5-1）。
     *
     * 用于切集、切换视频时的画面淡入，避免黑屏突兀。300ms 减速插值。
     * 注意：禁止对 TextureView/SurfaceView 直接做缩放/旋转动画，仅做透明度渐变。
     *
     * @param view 视频画布容器（如 PlayerView 的父容器）
     * @param onEnd 动画结束回调
     */
    fun animateVideoSwitchIn(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.visibility = View.VISIBLE
        view.alpha = 0f
        view.animate()
            .alpha(1f)
            .setDuration(AppConstants.Anim.ANIM_SLOW.toLong())
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * 弹幕设置弹窗底部进入动画（T5-1）。
     *
     * 平移（屏幕底部→原位）+ 透明度渐变，250ms 减速插值。
     * 配合背景变暗渐变使用。
     *
     * @param view 弹窗内容视图
     * @param onEnd 动画结束回调
     */
    fun animateDanmakuDialogIn(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.visibility = View.VISIBLE
        view.alpha = 0f
        view.translationY = view.height.toFloat().takeIf { it > 0 } ?: dpToPx(view, 200f).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(AppConstants.Anim.ANIM_NORMAL.toLong())
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * 弹幕设置弹窗底部退出动画（T5-1）。
     *
     * 平移（原位→屏幕底部）+ 透明度渐变，200ms 加速插值。
     *
     * @param view 弹窗内容视图
     * @param onEnd 动画结束回调
     */
    fun animateDanmakuDialogOut(view: View, onEnd: (() -> Unit)? = null) {
        view.clearAnimation()
        view.animate().cancel()
        view.alpha = 1f
        view.translationY = 0f
        view.animate()
            .alpha(0f)
            .translationY(view.height.toFloat().takeIf { it > 0 } ?: dpToPx(view, 200f).toFloat())
            .setDuration(AppConstants.Anim.ANIM_FAST.toLong())
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                view.visibility = View.GONE
                onEnd?.invoke()
            }
            .start()
    }

    /**
     * 创建加载环形旋转动画（T5-1）。
     *
     * 匀速旋转（1000ms 一周，线性插值），无限循环。
     * 用于加载/缓冲视图的环形旋转效果。
     *
     * 使用方式：
     * ```
     * val animator = AnimRegistry.createLoadingRotation(loadingRing)
     * animator.start()
     * // 取消时
     * animator.cancel()
     * ```
     *
     * @param view 旋转视图（如 LoadingView 中的环形 drawable 容器）
     * @return [ObjectAnimator] 旋转动画器，调用方负责 start/cancel
     */
    fun createLoadingRotation(view: View): ObjectAnimator {
        return ObjectAnimator.ofFloat(view, View.ROTATION, 0f, 360f).apply {
            duration = LOADING_ROTATE_DURATION.toLong()
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
        }
    }

    /**
     * 创建加载呼吸动画（T5-1）。
     *
     * 透明度 1.0→0.4→1.0 循环，300ms 一个来回（呼吸节奏），无限循环。
     * 用于加载/缓冲视图的呼吸效果，避免单调的持续旋转。
     *
     * 注意：低端机返回的 [ObjectAnimator] 直接设置为目标透明度并取消，
     * 避免低端机持续重绘导致卡顿。
     *
     * @param view 呼吸视图
     * @return [ObjectAnimator] 呼吸动画器，调用方负责 start/cancel
     */
    fun createLoadingBreathing(view: View): ObjectAnimator {
        if (shouldSkipComplexAnim(view)) {
            view.alpha = BREATHING_MAX_ALPHA
            return ObjectAnimator.ofFloat(view, View.ALPHA, BREATHING_MAX_ALPHA, BREATHING_MAX_ALPHA).apply {
                duration = 0
            }
        }
        return ObjectAnimator.ofFloat(
            view, View.ALPHA,
            BREATHING_MAX_ALPHA, BREATHING_MIN_ALPHA, BREATHING_MAX_ALPHA
        ).apply {
            duration = AppConstants.Anim.ANIM_SLOW.toLong() * 2
            interpolator = AccelerateDecelerateInterpolator()
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
    }

    /**
     * 缓存进度条平滑过渡动画（T5-1）。
     *
     * 用于缓存下载进度更新时避免瞬间跳变，250ms 减速插值。
     * 通过属性动画从当前进度过渡到目标进度。
     *
     * @param view 进度条视图（需支持 setProgress）
     * @param from 起始进度（0.0~1.0）
     * @param to 目标进度（0.0~1.0）
     * @param updater 进度更新回调
     * @param onEnd 动画结束回调
     */
    fun animateProgressSmooth(
        view: View,
        from: Float,
        to: Float,
        updater: (Float) -> Unit,
        onEnd: (() -> Unit)? = null
    ) {
        view.clearAnimation()
        val animator = ValueAnimator.ofFloat(from, to).apply {
            duration = AppConstants.Anim.ANIM_NORMAL.toLong()
            interpolator = DecelerateInterpolator()
            addUpdateListener { updater(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onEnd?.invoke()
                }
            })
        }
        animator.start()
    }

    /**
     * 取消视图所有动画（清理工具方法）。
     *
     * 用于页面销毁或视图回收时，避免动画持有 View 引用导致内存泄漏。
     *
     * @param view 待清理的视图
     */
    fun cancelAll(view: View?) {
        view?.animate()?.cancel()
        view?.clearAnimation()
    }

    /**
     * 判断是否跳过复杂动画（低端机降级）。
     *
     * 低端机（CPU 核心数 ≤ [AppConstants.Device.LOW_END_CPU_CORES]）关闭缩放/位移等复杂动画，
     * 仅保留透明度渐变，降低 GPU 压力，避免卡顿。
     *
     * @param view 用于获取 Context 的视图
     * @return true=低端机，应跳过复杂动画
     */
    private fun shouldSkipComplexAnim(view: View): Boolean {
        return DevicePerformanceHelper.isLowEndDevice(view.context)
    }

    /**
     * dp 转 px（避免每次都写 `resources.displayMetrics.density` 转换）。
     *
     * @param view 用于获取 Resources 的视图
     * @param dp dp 值
     * @return px 值
     */
    private fun dpToPx(view: View, dp: Float): Int {
        val density = view.resources.displayMetrics.density
        return (dp * density).toInt()
    }
}
