package com.zhenyu.video.core.utils

/**
 * 时间格式化工具（阶段 1 实现入口）。
 *
 * 统一处理播放器时间显示、弹幕时间戳、缓存过期时间等格式化需求，
 * 业务代码禁止手写时间格式化逻辑。
 *
 * 强制规范：
 * - 播放器时间显示格式：`mm:ss` / `HH:mm:ss`（超过 1 小时时）。
 * - 时间戳统一毫秒（ms），禁止秒与毫秒混用。
 * - 缓存过期判断统一用 [isExpired]。
 */
object TimeUtils {

    /**
     * 将毫秒数格式化为播放器时间显示字符串。
     *
     * 示例：
     * - `formatPlayerTime(0)` → `"00:00"`
     * - `formatPlayerTime(65_000)` → `"01:05"`
     * - `formatPlayerTime(3_661_000)` → `"01:01:01"`
     *
     * @param ms 毫秒数（范围：≥0）
     * @return `mm:ss` 或 `HH:mm:ss` 格式字符串
     */
    fun formatPlayerTime(ms: Long): String {
        // TODO(T1-2): 实现格式化逻辑
        val totalSeconds = ms / 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    /**
     * 判断时间戳是否已过期。
     *
     * @param timestamp 待判断的时间戳（ms）
     * @param ttl 有效期（ms）
     * @param now 当前时间戳（ms），默认为系统时间
     * @return true=已过期，false=未过期
     */
    fun isExpired(timestamp: Long, ttl: Long, now: Long = System.currentTimeMillis()): Boolean {
        return now - timestamp >= ttl
    }
}
