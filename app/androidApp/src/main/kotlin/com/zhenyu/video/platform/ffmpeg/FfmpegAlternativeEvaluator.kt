package com.zhenyu.video.platform.ffmpeg

/**
 * FFmpeg 替代方案评估（T4-1）。
 *
 * 背景：`ffmpeg-kit` 自 2025 年起已停止维护（社区停维 + 无 Android 14 适配），
 * 需评估替代方案以承担"异常格式兼容播放降级 + 短视频裁剪 + 帧截图"等辅助能力。
 *
 * 评估结论（T4-1）：
 * - 主用 **Media3 Transformer + MediaMetadataRetriever** 替代 FFmpeg：
 *   1. 视频帧截图 / 封面提取 → [com.zhenyu.video.platform.media.VideoFrameExtractor]（MediaMetadataRetriever）。
 *   2. 短视频裁剪 / 片段截取 → [com.zhenyu.video.platform.media.VideoTrimmer]（Media3 Transformer）。
 *   3. 异常格式兼容播放降级链路 → [com.zhenyu.video.platform.media.PlaybackFallback]
 *      （ExoPlayer 硬解 → ExoPlayer 软解 → Media3 Transformer 转码为 MP4/H264）。
 * - 不集成 FFmpeg so 库（保留 [FfmpegManager] 占位，仅在 Media3 Transformer 无法覆盖时再评估自编 so）。
 *
 * 评估理由：
 * 1. **维护风险**：`ffmpeg-kit` 已停维，APK 体积增加 30+ MB 且无法适配新 Android 版本。
 * 2. **能力覆盖**：本项目的 FFmpeg 辅助需求（截图、裁剪、转码降级）均能被 Media3 原生能力覆盖。
 * 3. **体积收益**：Media3 已为核心播放依赖，复用 Transformer 不增加额外体积。
 * 4. **性能**：Media3 Transformer 基于 MediaCodec 硬件加速，性能优于软编 FFmpeg。
 *
 * 残留风险：
 * - 极少数上古编码（如 RV30/RV40 RealVideo）Media3 无法解码，需走服务端转码兜底（不在客户端处理）。
 *
 * @see FfmpegManager FFmpeg 辅助工具入口（仅作占位，阶段 4 不集成 so）
 */
object FfmpegAlternativeEvaluator {

    /**
     * 方案选项枚举。
     *
     * 用于记录评估对比的候选方案。
     */
    enum class Alternative(val description: String) {
        /** 方案 A：复用 Media3 Transformer + MediaMetadataRetriever（推荐）。 */
        MEDIA3_TRANSFORMER("Media3 Transformer + MediaMetadataRetriever（推荐，已选用）"),

        /** 方案 B：自编 FFmpeg so 库（arm64-v8a + armeabi-v7a）。 */
        SELF_COMPILED_SO("自编 FFmpeg so（维护成本高，未选用）"),

        /** 方案 C：继续使用停维的 ffmpeg-kit（不推荐）。 */
        FFMPEG_KIT_DEPRECATED("ffmpeg-kit（已停维，禁用）")
    }

    /** 最终选用方案。 */
    val chosen: Alternative = Alternative.MEDIA3_TRANSFORMER

    /**
     * 输出评估结论到日志（启动时由 [com.zhenyu.video.security.SecurityChecker] 调用）。
     */
    fun logSummary() {
        timber.log.Timber.tag("ZyFfmpegEval")
            .i("T4-1 评估结论：选用 ${chosen.description}，不集成 FFmpeg so 库。")
    }
}
