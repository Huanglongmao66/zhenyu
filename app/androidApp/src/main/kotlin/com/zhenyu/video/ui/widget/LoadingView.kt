package com.zhenyu.video.ui.widget

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.ui.anim.AnimRegistry

/**
 * 加载/缓冲自定义视图（T5-1）。
 *
 * 实现规范要求的"环形匀速旋转 + 透明度呼吸"加载效果，
 * 替换系统默认 `ProgressBar`，统一播放器加载/缓冲视觉表现。
 *
 * **设计要点**：
 * - 环形：3/4 圆弧（缺口朝右上），主色 [com.zhenyu.video.core.constants.AppConstants] 未直接持有 color，
 *   通过 `R.color.color_primary` 取色，4dp 描边，圆角端点。
 * - 旋转：[AnimRegistry.createLoadingRotation] 匀速 360° 旋转，1000ms 一周，无限循环。
 * - 呼吸：[AnimRegistry.createLoadingBreathing] 透明度 1.0↔0.4 循环，低端机降级为恒定透明度。
 * - 与生命周期联动：[onAttachedToWindow] 启动动画，[onDetachedFromWindow] 取消动画，避免内存泄漏。
 * - 低端机：通过 [AnimRegistry] 内部降级，自动关闭呼吸动画。
 *
 * 使用方式（XML）：
 * ```xml
 * <com.zhenyu.video.ui.widget.LoadingView
 *     android:layout_width="48dp"
 *     android:layout_height="48dp" />
 * ```
 *
 * 使用方式（代码）：
 * ```
 * val loading = LoadingView(context)
 * container.addView(loading)
 * // 自动启停，无需手动控制
 * ```
 *
 * @see AnimRegistry 动画工具
 */
class LoadingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    /** 环形绘制画笔。 */
    private val ringPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = STROKE_WIDTH_DP * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        color = context.getColor(com.zhenyu.video.R.color.color_primary)
    }

    /** 环形绘制区域。 */
    private val rectF = RectF()

    /** 当前旋转角度（0~360）。ObjectAnimator 反射访问 setRotationAngle。 */
    private var rotationAngle: Float = 0f

    /**
     * ObjectAnimator 反射调用的 setter（需保持 public + 不被混淆）。
     *
     * @param angle 旋转角度
     */
    fun setRotationAngle(angle: Float) {
        rotationAngle = angle
    }

    /**
     * ObjectAnimator 反射调用的 getter。
     *
     * @return 当前旋转角度
     */
    fun getRotationAngle(): Float = rotationAngle

    /** 旋转动画器（匀速 360° 循环）。 */
    private var rotationAnimator: ObjectAnimator? = null

    /** 呼吸动画器（透明度循环）。 */
    private var breathingAnimator: ObjectAnimator? = null

    init {
        // 初始不可见，由 onAttachedToWindow 启动
        alpha = 1f
    }

    /**
     * 测量视图尺寸，固定为正方形（取最小边）。
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val size = measuredWidth.coerceAtMost(measuredHeight).coerceAtLeast(1)
        setMeasuredDimension(size, size)
    }

    /**
     * 尺寸变化时更新绘制区域。
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val padding = (ringPaint.strokeWidth / 2).toInt() + PADDING_DP * (resources.displayMetrics.density).toInt()
        rectF.set(
            padding.toFloat(),
            padding.toFloat(),
            (w - padding).toFloat(),
            (h - padding).toFloat()
        )
    }

    /**
     * 绘制环形（3/4 圆弧 + 旋转）。
     *
     * @param canvas 画布
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.rotate(rotationAngle, width / 2f, height / 2f)
        // 3/4 圆弧：从 0° 到 270°，缺口朝右上
        canvas.drawArc(rectF, START_ANGLE, SWEEP_ANGLE, false, ringPaint)
        canvas.restore()
    }

    /**
     * 视图附加到窗口时启动旋转 + 呼吸动画。
     *
     * 避免在不可见时浪费 GPU 资源。
     */
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimations()
    }

    /**
     * 视图从窗口分离时取消动画，避免内存泄漏。
     */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopAnimations()
    }

    /**
     * 启动旋转 + 呼吸动画。
     *
     * 通过属性动画更新 [rotationAngle] 并触发重绘。
     */
    private fun startAnimations() {
        stopAnimations()
        // 旋转动画：通过属性动画驱动 rotationAngle，触发 invalidate 重绘
        rotationAnimator = ObjectAnimator.ofFloat(this, ROTATION_ANGLE_PROP, 0f, 360f).apply {
            duration = ROTATION_DURATION_MS
            interpolator = android.view.animation.LinearInterpolator()
            repeatCount = android.animation.ValueAnimator.INFINITE
            repeatMode = android.animation.ValueAnimator.RESTART
            addUpdateListener { invalidate() }
            start()
        }
        // 呼吸动画：透明度循环（低端机由 AnimRegistry 自动降级为恒定透明度）
        breathingAnimator = AnimRegistry.createLoadingBreathing(this).apply {
            start()
        }
    }

    /**
     * 取消所有动画。
     */
    private fun stopAnimations() {
        rotationAnimator?.cancel()
        rotationAnimator = null
        breathingAnimator?.cancel()
        breathingAnimator = null
    }

    companion object {
        /** 环形描边宽度（dp）。 */
        private const val STROKE_WIDTH_DP = 4f

        /** 环形内边距（dp）。 */
        private const val PADDING_DP = 2

        /** 圆弧起始角度（缺口朝右上）。 */
        private const val START_ANGLE = -45f

        /** 圆弧扫过角度（3/4 圆 = 270°）。 */
        private const val SWEEP_ANGLE = 270f

        /** 旋转一周时长（ms）。 */
        private const val ROTATION_DURATION_MS = 1000L

        /** 旋转角度属性名（用于 ObjectAnimator）。 */
        private const val ROTATION_ANGLE_PROP = "rotationAngle"
    }
}
