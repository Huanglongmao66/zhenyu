package com.zhenyu.video.core.utils

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * 设备性能检测工具（T3-16）。
 *
 * 判断设备是否为低端机，并据此降级：
 * - **判断标准**：CPU 核数 ≤ 4 或 运行内存 ≤ 2GB
 * - **降级策略**：
 *   - 关闭弹幕动画
 *   - 弹幕降帧率（60→30fps）
 *   - 单实例播放器（不预加载）
 *   - 降低预加载数量
 *   - 关闭过渡动画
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
}
