package com.zhenyu.video.core.utils

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * 设备性能检测工具（T3-16 + T5-5 增强）。
 *
 * 判断设备是否为低端机，并据此降级：
 * - **判断标准**：CPU 核数 ≤ 4 或 运行内存 ≤ 2GB
 * - **降级策略**：
 *   - 关闭弹幕动画
 *   - 弹幕降帧率（60→30fps）
 *   - 单实例播放器（不预加载）
 *   - 降低预加载数量
 *   - 关闭过渡动画
 *   - 播放器限制最大分辨率（4K→1080p）
 *   - 限制目标码率（8Mbps→2Mbps）
 *   - 关闭高帧率播放（>60fps）
 *
 * 使用方式：
 * ```
 * if (DevicePerformanceHelper.isLowEndDevice(context)) {
 *     // 降级逻辑
 * }
 * ```
 */
object DevicePerformanceHelper {

    /** 低端机 CPU 核数阈值。 */
    private const val LOW_END_CPU_CORES = 4

    /** 低端机内存阈值（MB）。 */
    private const val LOW_END_MEMORY_MB = 2048L

    /** 高端机最大视频宽度（4K UHD：3840）。 */
    private const val MAX_VIDEO_WIDTH_HIGH: Int = 3840

    /** 高端机最大视频高度（4K UHD：2160）。 */
    private const val MAX_VIDEO_HEIGHT_HIGH: Int = 2160

    /** 低端机最大视频宽度（1080p FHD：1920）。 */
    private const val MAX_VIDEO_WIDTH_LOW: Int = 1920

    /** 低端机最大视频高度（1080p FHD：1080）。 */
    private const val MAX_VIDEO_HEIGHT_LOW: Int = 1080

    /** 高端机目标码率（bps，8Mbps）。 */
    private const val TARGET_BITRATE_HIGH: Int = 8_000_000

    /** 低端机目标码率（bps，2Mbps，降低带宽与解码压力）。 */
    private const val TARGET_BITRATE_LOW: Int = 2_000_000

    /** 缓存判断结果（避免重复计算）。 */
    @Volatile
    private var cachedIsLowEnd: Boolean? = null

    /**
     * 判断是否为低端设备。
     *
     * 综合判断标准：
     * 1. CPU 核数 ≤ 4
     * 2. 运行内存 ≤ 2GB
     * 3. SDK 版本 < 26（Android 8.0 以下视为低端）
     *
     * @param context 上下文
     * @return true=低端设备
     */
    fun isLowEndDevice(context: Context): Boolean {
        cachedIsLowEnd?.let { return it }

        val isLowEnd = checkCpuCores() || checkMemory(context) || checkSdkVersion()
        cachedIsLowEnd = isLowEnd
        return isLowEnd
    }

    /**
     * 获取 CPU 核数。
     */
    private fun checkCpuCores(): Boolean {
        return Runtime.getRuntime().availableProcessors() <= LOW_END_CPU_CORES
    }

    /**
     * 检查运行内存大小。
     */
    private fun checkMemory(context: Context): Boolean {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalMemMb = memInfo.totalMem / (1024 * 1024)
        return totalMemMb <= LOW_END_MEMORY_MB
    }

    /**
     * 检查 SDK 版本。
     */
    private fun checkSdkVersion(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O
    }

    /**
     * 获取弹幕最大数量（低端机 40，高端机 80）。
     */
    fun getDanmakuMaxCount(context: Context): Int {
        return if (isLowEndDevice(context)) {
            com.zhenyu.video.core.constants.AppConstants.Danmaku.MAX_COUNT_LOW
        } else {
            com.zhenyu.video.core.constants.AppConstants.Danmaku.MAX_COUNT_HIGH
        }
    }

    /**
     * 获取弹幕渲染帧率（低端机 30，高端机 60）。
     */
    fun getDanmakuFps(context: Context): Int {
        return if (isLowEndDevice(context)) {
            com.zhenyu.video.core.constants.AppConstants.Danmaku.FPS_LOW
        } else {
            com.zhenyu.video.core.constants.AppConstants.Danmaku.FPS_HIGH
        }
    }

    /**
     * 是否启用过渡动画。
     */
    fun shouldEnableAnimations(context: Context): Boolean {
        return !isLowEndDevice(context)
    }

    /**
     * 是否启用预加载（低端机关闭预加载）。
     */
    fun shouldEnablePreload(context: Context): Boolean {
        return !isLowEndDevice(context)
    }

    /**
     * 获取 ExoPlayer 预缓冲数量（低端机 0，高端机 1）。
     */
    fun getPreloadCount(context: Context): Int {
        return if (isLowEndDevice(context)) 0 else 1
    }

    /**
     * 获取播放器最大视频宽度（T5-5）。
     *
     * - 高端机：3840（4K UHD）
     * - 低端机：1920（1080p FHD），降低解码压力避免花屏/卡顿
     *
     * 调用方应在 ExoPlayer 的 TrackSelection 中根据此值限制 maxVideoSize。
     *
     * @param context 上下文
     * @return 最大视频宽度（px）
     */
    fun getMaxVideoWidth(context: Context): Int {
        return if (isLowEndDevice(context)) MAX_VIDEO_WIDTH_LOW else MAX_VIDEO_WIDTH_HIGH
    }

    /**
     * 获取播放器最大视频高度（T5-5）。
     *
     * - 高端机：2160（4K UHD）
     * - 低端机：1080（1080p FHD）
     *
     * @param context 上下文
     * @return 最大视频高度（px）
     */
    fun getMaxVideoHeight(context: Context): Int {
        return if (isLowEndDevice(context)) MAX_VIDEO_HEIGHT_LOW else MAX_VIDEO_HEIGHT_HIGH
    }

    /**
     * 获取目标码率（T5-5）。
     *
     * - 高端机：8 Mbps
     * - 低端机：2 Mbps，降低带宽与解码压力
     *
     * @param context 上下文
     * @return 目标码率（bps）
     */
    fun getTargetBitrate(context: Context): Int {
        return if (isLowEndDevice(context)) TARGET_BITRATE_LOW else TARGET_BITRATE_HIGH
    }

    /**
     * 是否启用高帧率播放（>60fps，T5-5）。
     *
     * - 高端机：true（支持 90/120fps）
     * - 低端机：false（限制 60fps，避免解码压力）
     *
     * @param context 上下文
     * @return true=启用高帧率
     */
    fun shouldEnableHighFrameRate(context: Context): Boolean {
        return !isLowEndDevice(context)
    }

    /**
     * 获取首选视频质量标签（T5-5）。
     *
     * 用于 UI 显示当前适配的清晰度档位。
     *
     * @param context 上下文
     * @return "4K" 或 "1080p"
     */
    fun getPreferredVideoQualityLabel(context: Context): String {
        return if (isLowEndDevice(context)) "1080p" else "4K"
    }
}
