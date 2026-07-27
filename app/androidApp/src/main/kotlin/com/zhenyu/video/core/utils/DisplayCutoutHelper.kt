package com.zhenyu.video.core.utils

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.View
import android.view.WindowManager
import android.view.WindowMetrics
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * 刘海屏 / 挖孔屏 / 折叠屏适配工具（T5-8）。
 *
 * ## 背景
 *
 * 自 Android 9（API 28）起，系统提供 [DisplayCutout] API 用于查询刘海/挖孔位置，
 * 应用需根据安全 insets 调整 UI，避免关键内容被遮挡。
 *
 * 折叠屏适配：
 * - 横折（折叠后竖屏小屏）：检测屏幕宽度 < 600dp 切换为简化布局。
 * - 竖折（折叠后竖屏正常屏）：基本兼容，无需特殊处理。
 * - 展开后大屏：可考虑双栏布局（阶段 6 接入，首期沿用单列）。
 *
 * ## 本工程策略
 *
 * - **播放器页**（[com.zhenyu.video.feature.player.PlayerActivity]）：
 *   - 主题 `Theme.Zhenyu.Player` 设置 `windowLayoutInDisplayCutoutMode=shortEdges`，
 *     横屏时视频内容延伸到刘海区域，提供沉浸式全屏。
 *   - 控制栏 / 手势浮窗通过 [applySafeInsetsForPlayer] 添加边距，避免被刘海遮挡。
 * - **五大主页**（MainActivity）：
 *   - 默认 `default` 模式，系统自动避开刘海区域。
 *   - Toolbar / FAB 等 View 通过 [applySafeInsets] 统一添加 padding。
 *
 * @see ViewCompat.setOnApplyWindowInsetsListener 推荐 API
 * @see WindowInsetsCompat.Type 系统栏类型常量
 */
object DisplayCutoutHelper {

    /**
     * 判断设备是否有刘海/挖孔（API 28+）。
     *
     * @param context 上下文
     * @return true=存在刘海/挖孔
     */
    fun hasCutout(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val activity = context as? Activity ?: return false
        return activity.window.decorView.rootWindowInsets?.displayCutout != null
    }

    /**
     * 为 View 应用安全边距（systemBars + displayCutout）。
     *
     * 适用于 MainActivity 各 Fragment 的根 View：自动根据系统栏与刘海添加 padding，
     * 防止内容被遮挡。
     *
     * 使用方式：
     * ```
     * DisplayCutoutHelper.applySafeInsets(binding.root)
     * ```
     *
     * @param view 待适配的根 View
     */
    fun applySafeInsets(view: View) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val displayCutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val top = maxOf(systemBars.top, displayCutout.top)
            val bottom = maxOf(systemBars.bottom, displayCutout.bottom)
            val left = maxOf(systemBars.left, displayCutout.left)
            val right = maxOf(systemBars.right, displayCutout.right)
            v.setPadding(
                v.paddingLeft + left,
                v.paddingTop + top,
                v.paddingRight + right,
                v.paddingBottom + bottom
            )
            insets
        }
    }

    /**
     * 为播放器页面的控制栏 / 手势浮窗应用安全边距。
     *
     * 与 [applySafeInsets] 区别：
     * - 横屏时不应用 top padding（视频内容应延伸到刘海区域）。
     * - 仅对左右两侧添加 padding，避免控制栏被刘海遮挡。
     *
     * @param view 控制栏根 View
     * @param isLandscape 当前是否横屏
     */
    fun applySafeInsetsForPlayer(view: View, isLandscape: Boolean) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val displayCutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (isLandscape) {
                // 横屏：仅左右 padding，避免刘海遮挡控制栏
                v.setPadding(
                    v.paddingLeft + maxOf(displayCutout.left, systemBars.left),
                    v.paddingTop,
                    v.paddingRight + maxOf(displayCutout.right, systemBars.right),
                    v.paddingBottom
                )
            } else {
                // 竖屏：上下也保留（状态栏可见）
                v.setPadding(
                    v.paddingLeft + maxOf(displayCutout.left, systemBars.left),
                    v.paddingTop + maxOf(displayCutout.top, systemBars.top),
                    v.paddingRight + maxOf(displayCutout.right, systemBars.right),
                    v.paddingBottom + maxOf(displayCutout.bottom, systemBars.bottom)
                )
            }
            insets
        }
    }

    /**
     * 判断是否为折叠屏展开态（大屏）。
     *
     * 启发式判断：屏幕最短边 ≥ 600dp 视为大屏（展开态）。
     * 准确判断需 Jetpack WindowManager（`WindowInfoTracker`），首期不引入依赖，
     * 通过 [Configuration] 的 `smallestScreenWidthDp` 近似判断。
     *
     * @param context 上下文
     * @return true=大屏（展开态或平板）
     */
    fun isLargeScreen(context: Context): Boolean {
        return context.resources.configuration.smallestScreenWidthDp >= 600
    }

    /**
     * 判断当前是否为横折设备（折叠后宽度 < 600dp）。
     *
     * 注：仅做启发式判断，准确判断需设备厂商 API。
     *
     * @param context 上下文
     * @return true=可能为横折设备折叠态
     */
    fun isFoldedCompactMode(context: Context): Boolean {
        val widthDp = context.resources.configuration.screenWidthDp
        return widthDp in 320..599 && isLikelyFoldable(context)
    }

    /**
     * 启发式判断是否可能为折叠屏设备。
     *
     * 通过 [WindowManager] 获取屏幕物理尺寸，折叠屏设备通常对角线 ≥ 7 英寸。
     *
     * @param context 上下文
     * @return true=可能为折叠屏
     */
    private fun isLikelyFoldable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics: WindowMetrics = wm.maximumWindowMetrics
        val bounds = metrics.bounds
        val widthInch = bounds.width() / 160f // xhdpi ~ 320dpi → 320/160=2 → assume 2x dpi
        val heightInch = bounds.height() / 160f
        val diagonal = Math.sqrt((widthInch * widthInch + heightInch * heightInch).toDouble())
        return diagonal >= 7.0
    }
}
