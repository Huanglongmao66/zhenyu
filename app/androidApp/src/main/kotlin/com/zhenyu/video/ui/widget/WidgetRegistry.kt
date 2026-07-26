package com.zhenyu.video.ui.widget

/**
 * 自定义控件集合（阶段 2/3 实现入口）。
 *
 * 集中放置播放器控制栏、弹幕设置面板、手势浮窗、状态页等自定义 View，
 * 全局复用，禁止各页面重复实现。
 *
 * 规划控件：
 * - **PlayerControllerView**：播放器控制栏（播放/暂停/进度/倍速/全屏，自动隐藏 3s）。
 * - **DanmakuSettingPanel**：弹幕设置面板（开关/透明度/字号/颜色/屏蔽）。
 * - **GestureFloatView**：手势调节浮窗（亮度/音量/进度实时提示）。
 * - **StatePageView**：统一状态页（加载/空数据/错误/重试）。
 * - **BannerViewPager**：发现页顶部 Banner 轮播。
 * - **FlowTagLayout**：找片页热门搜索标签流式布局。
 *
 * 强制规范：
 * - 控件点击事件统一 lambda，禁止匿名内部类。
 * - 触控区域 ≥ [com.zhenyu.video.core.constants.AppConstants.Ui.MIN_TOUCH_TARGET] dp。
 * - 尺寸统一 dp/sp，禁止 px。
 * - 主题色/文字色全局复用资源，禁止硬编码色值。
 */
object WidgetRegistry {

    // TODO(T2-9): 实现 PlayerControllerView
    // TODO(T2-10): 实现 StatePageView
    // TODO(T2-14): 实现 BannerViewPager
    // TODO(T2-16): 实现 FlowTagLayout
    // TODO(T3-10): 实现 DanmakuSettingPanel
    // TODO(T2-8): 实现 GestureFloatView
}
