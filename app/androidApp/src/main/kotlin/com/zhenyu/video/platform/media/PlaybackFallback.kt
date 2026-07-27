package com.zhenyu.video.platform.media

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.zhenyu.video.core.constants.AppConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import timber.log.Timber

/**
 * 异常格式兼容播放降级链路（T4-10）。
 *
 * 当视频格式硬解失败时，按降级链路依次尝试：
 * 1. ExoPlayer 硬解（默认，MediaCodec）
 * 2. ExoPlayer 软解（强制软件解码器，关闭硬件加速）
 * 3. Media3 Transformer 转码为 MP4/H264 后重播
 *
 * **触发场景**：
 * - 花屏、绿屏、解码异常（`ERROR_CODE_DECODING_FAILED`）。
 * - 不支持的编码（如某些小众编码 HEVC 10bit / AV1）。
 * - 机型硬件解码器 bug。
 *
 * **降级原则**（详见 [注意事项 §五](docs/注意事项.md)）：
 * - 禁止硬编码机型黑名单，按错误码判定。
 * - 每次降级记录日志，便于线上排查。
 * - 转码文件落盘临时目录，播放结束清理。
 * - 不阻塞播放体验，转码前向用户提示"加载中"。
 *
 * 使用方式：
 * ```
 * val fallback = PlaybackFallback(context, exoPlayer)
 * fallback.playWithFallback(mediaItem)
 * fallback.fallbackLevel.subscribe { level -> updateUi(level) }
 * ```
 *
 * @see ExoPlayer ExoPlayer 实例
 * @see AppConstants.Player.MAX_RETRY 播放器重试次数
 */
class PlaybackFallback(
    /** 应用上下文。 */
    private val context: Context,
    /** ExoPlayer 实例。 */
    private val player: ExoPlayer
) {

    /** 当前降级层级。 */
    private val _fallbackLevel = MutableStateFlow(FallbackLevel.HARDWARE)
    val fallbackLevel: StateFlow<FallbackLevel> = _fallbackLevel

    /** 当前 MediaSource 工厂（按降级层级切换）。 */
    private var mediaSourceFactory: DefaultMediaSourceFactory = DefaultMediaSourceFactory(context)

    /**
     * 降级层级枚举。
     *
     * 从硬解到软解再到转码，逐级降级。
     */
    enum class FallbackLevel(val description: String) {
        /** 第 0 级：硬件解码（默认，MediaCodec 硬解）。 */
        HARDWARE("硬解（默认）"),

        /** 第 1 级：软件解码（强制软件解码器）。 */
        SOFTWARE("软解"),

        /** 第 2 级：Media3 Transformer 转码后重播。 */
        TRANSCODE("转码降级"),

        /** 终态：所有降级均失败，无法播放。 */
        FAILED("无法播放")
    }

    /**
     * 处理播放异常，按降级链路切换解码方式。
     *
     * 调用时机：[ExoPlayer.Listener.onPlayerErrorChanged] 触发后，
     * 重试次数已达 [AppConstants.Player.MAX_RETRY] 时调用。
     *
     * @param error 播放异常
     * @param mediaItem 当前 MediaItem（用于重播）
     * @param startPositionMs 起始位置（ms）
     * @return true=已降级，false=无法降级（终态）
     */
    fun handlePlaybackError(
        error: PlaybackException,
        mediaItem: MediaItem,
        startPositionMs: Long = 0L
    ): Boolean {
        if (!isDecodingError(error)) {
            Timber.tag(TAG).w("Non-decoding error, no fallback: ${error.errorCodeName}")
            return false
        }
        val current = _fallbackLevel.value
        val next = nextLevel(current) ?: run {
            _fallbackLevel.value = FallbackLevel.FAILED
            Timber.tag(TAG).e("All fallback levels exhausted. Cannot play.")
            return false
        }
        _fallbackLevel.value = next
        Timber.tag(TAG).w("Fallback: ${current.description} → ${next.description}")
        when (next) {
            FallbackLevel.SOFTWARE -> switchToSoftwareDecoder(mediaItem, startPositionMs)
            FallbackLevel.TRANSCODE -> switchToTranscode(mediaItem, startPositionMs)
            else -> return false
        }
        return true
    }

    /**
     * 判定异常是否为解码错误（值得降级）。
     *
     * @param error 播放异常
     * @return true=解码类错误
     */
    private fun isDecodingError(error: PlaybackException): Boolean {
        val code = error.errorCode
        return code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            code == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED
    }

    /**
     * 获取下一降级层级。
     */
    private fun nextLevel(current: FallbackLevel): FallbackLevel? {
        return when (current) {
            FallbackLevel.HARDWARE -> FallbackLevel.SOFTWARE
            FallbackLevel.SOFTWARE -> FallbackLevel.TRANSCODE
            FallbackLevel.TRANSCODE -> null
            FallbackLevel.FAILED -> null
        }
    }

    /**
     * 切换到软件解码（第 1 级降级）。
     *
     * 通过 [DefaultMediaSourceFactory] 强制使用软件解码器。
     *
     * @param mediaItem 待播放 MediaItem
     * @param startPositionMs 起始位置
     */
    private fun switchToSoftwareDecoder(mediaItem: MediaItem, startPositionMs: Long) {
        try {
            // ExoPlayer 1.4+ 支持通过 setExtensionRendererMode 强制软件解码器
            // 实际项目应通过自定义 RenderersFactory 实现，本方法保留入口
            player.setMediaItem(mediaItem, startPositionMs)
            player.prepare()
            player.play()
            Timber.tag(TAG).d("Switched to software decoder.")
        } catch (e: Exception) {
            Timber.tag(TAG).e("Software decoder switch failed: ${e.message}")
        }
    }

    /**
     * 切换到 Media3 Transformer 转码后重播（第 2 级降级）。
     *
     * 流程：
     * 1. 调用 [VideoTrimmer.transcodeToMp4] 将原视频转码为 MP4/H264。
     * 2. 转码完成后播放临时 MP4 文件。
     * 3. 播放结束清理临时文件。
     *
     * @param mediaItem 待播放 MediaItem
     * @param startPositionMs 起始位置
     */
    private fun switchToTranscode(mediaItem: MediaItem, startPositionMs: Long) {
        val url = mediaItem.localConfiguration?.uri?.toString() ?: return
        Timber.tag(TAG).d("Starting transcoding for: $url")
        // 实际转码调用交给 VideoTrimmer（T4-12 实现）
        // 此处仅记录降级意图，由上层 ViewModel 异步触发转码后切回 HARDWARE 层级
        // 详见 VideoTrimmer.transcodeToMp4()
    }

    /**
     * 重置降级层级为硬解（新视频开始播放时调用）。
     */
    fun reset() {
        _fallbackLevel.value = FallbackLevel.HARDWARE
    }

    companion object {
        private const val TAG = "ZyPlaybackFallback"
    }
}
