package com.zhenyu.video.platform.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.zhenyu.video.core.debug.AppRefWatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 视频裁剪 / 片段截取 / 转码工具（T4-12）。
 *
 * 基于 Media3 Transformer 替代 FFmpeg 实现：
 * 1. 短视频裁剪（指定起止时间）。
 * 2. 视频转码（统一为 MP4/H264/AAC，用于 [PlaybackFallback] 降级链路）。
 * 3. 片段截取（截取视频中的某一段）。
 *
 * **设计要点**：
 * - 所有方法在 `Dispatchers.IO` 子线程执行，禁止主线程调用。
 * - 转码结果返回密封状态类（[TrimResult]），统一成功/失败/取消语义。
 * - 临时文件落盘临时目录，调用方负责清理。
 * - Transformer 资源随 [Transformer.cancel] / [Transformer.release] 释放，防 OOM。
 *
 * **降级链路集成**：
 * - [PlaybackFallback] 在硬解 + 软解均失败时调用 [transcodeToMp4] 转码后重播。
 *
 * 使用方式：
 * ```
 * val result = VideoTrimmer.trim(context, sourceUri, startMs, endMs)
 * when (result) {
 *     is TrimResult.Success -> play(result.outputUri)
 *     is TrimResult.Error -> showError(result.message)
 *     is TrimResult.Cancelled -> Unit
 * }
 * ```
 *
 * @see Transformer Media3 转码核心
 * @see PlaybackFallback 播放降级链路
 */
object VideoTrimmer {

    private const val TAG = "ZyVideoTrimmer"

    /** 临时输出目录名。 */
    private const val OUTPUT_DIR = "transcoded"

    /**
     * 裁剪结果密封状态类（成功 / 失败 / 取消）。
     *
     * 强制规范（详见 [注意事项 §五](docs/注意事项.md)）：
     * - 截图/裁剪统一返回密封状态类，禁止裸抛异常。
     */
    sealed class TrimResult {
        /** 成功：携带输出 URI 与文件大小。 */
        data class Success(
            val outputUri: Uri,
            val outputFile: File,
            val fileSize: Long
        ) : TrimResult()

        /** 失败：携带错误码与提示。 */
        data class Error(
            val errorCode: Int,
            val message: String,
            val cause: Throwable? = null
        ) : TrimResult()

        /** 取消（用户主动取消或超时）。 */
        data object Cancelled : TrimResult()
    }

    /**
     * 裁剪视频片段（指定起止时间）。
     *
     * @param context 上下文
     * @param sourceUri 源视频 URI
     * @param startMs 起始时间（ms）
     * @param endMs 结束时间（ms）
     * @return 裁剪结果
     */
    suspend fun trim(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long
    ): TrimResult = withContext(Dispatchers.IO) {
        if (startMs < 0 || endMs <= startMs) {
            return@withContext TrimResult.Error(4001, "起止时间非法: start=$startMs, end=$endMs")
        }
        val outputFile = createOutputFile(context, "trim")
        val mediaItem = MediaItem.Builder()
            .setUri(sourceUri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()
        val edited = EditedMediaItem.Builder(mediaItem).build()
        val transformer = createTransformer(context)
        try {
            val result = export(transformer, edited, outputFile)
            when (result) {
                is ExportOutcome.Success -> TrimResult.Success(
                    Uri.fromFile(outputFile), outputFile, outputFile.length()
                )
                is ExportOutcome.Error -> TrimResult.Error(result.code, result.message, result.cause)
                is ExportOutcome.Cancelled -> TrimResult.Cancelled
            }
        } finally {
            // Media3 1.4.x Transformer 无 release 方法，通过 cancel 释放资源
            try {
                transformer.cancel()
                AppRefWatcher.auditResourceRelease("VideoTrimmer.trim.transformer", "ok")
            } catch (e: Exception) {
                AppRefWatcher.auditResourceRelease("VideoTrimmer.trim.transformer", "fail: ${e.message}")
            }
        }
    }

    /**
     * 转码为 MP4/H264/AAC（用于 [PlaybackFallback] 降级链路）。
     *
     * 当硬解 + 软解均失败时，调用本方法将原视频转码为标准 MP4 后重播。
     *
     * @param context 上下文
     * @param sourceUri 源视频 URI
     * @return 转码结果
     */
    suspend fun transcodeToMp4(
        context: Context,
        sourceUri: Uri
    ): TrimResult = withContext(Dispatchers.IO) {
        val outputFile = createOutputFile(context, "transcoded")
        val mediaItem = MediaItem.Builder()
            .setUri(sourceUri)
            .build()
        val edited = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(false)
            .setRemoveVideo(false)
            .build()
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .build()
        try {
            val result = export(transformer, edited, outputFile)
            when (result) {
                is ExportOutcome.Success -> TrimResult.Success(
                    Uri.fromFile(outputFile), outputFile, outputFile.length()
                )
                is ExportOutcome.Error -> TrimResult.Error(result.code, result.message, result.cause)
                is ExportOutcome.Cancelled -> TrimResult.Cancelled
            }
        } finally {
            // Media3 1.4.x Transformer 无 release 方法，通过 cancel 释放资源
            try {
                transformer.cancel()
                AppRefWatcher.auditResourceRelease("VideoTrimmer.transcode.transformer", "ok")
            } catch (e: Exception) {
                AppRefWatcher.auditResourceRelease("VideoTrimmer.transcode.transformer", "fail: ${e.message}")
            }
        }
    }

    /**
     * 清理临时转码目录（T5-3 资源释放审计）。
     *
     * 转码产生的临时 MP4 文件落盘 `cacheDir/transcoded/`，应在播放结束后清理，
     * 避免磁盘占用无限增长导致 OOM 或存储满。
     *
     * @param context 上下文
     * @return 清理的文件数量
     */
    fun cleanupTempFiles(context: Context): Int {
        val dir = File(context.cacheDir, OUTPUT_DIR)
        if (!dir.exists()) return 0
        var count = 0
        dir.listFiles()?.forEach { file ->
            if (file.delete()) count++
        }
        AppRefWatcher.auditResourceRelease("VideoTrimmer.cleanupTempFiles", "deleted=$count")
        return count
    }

    /**
     * 创建 Transformer 实例（默认配置）。
     */
    private fun createTransformer(context: Context): Transformer {
        return Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .build()
    }

    /**
     * 创建临时输出文件。
     */
    private fun createOutputFile(context: Context, prefix: String): File {
        val dir = File(context.cacheDir, OUTPUT_DIR).apply { mkdirs() }
        return File(dir, "${prefix}_${System.currentTimeMillis()}.mp4")
    }

    /**
     * 执行 Transformer 导出，等待结果。
     *
     * 使用 [suspendCancellableCoroutine] 将异步回调转为挂起函数。
     */
    private suspend fun export(
        transformer: Transformer,
        edited: EditedMediaItem,
        outputFile: File
    ): ExportOutcome = suspendCancellableCoroutine { cont ->
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, result: ExportResult) {
                Timber.tag(TAG).d("Export completed: ${outputFile.absolutePath}")
                if (cont.isActive) cont.resume(ExportOutcome.Success)
            }

            override fun onError(
                composition: Composition,
                result: ExportResult,
                exception: ExportException
            ) {
                Timber.tag(TAG).e("Export error: code=${exception.errorCode}, msg=${exception.message}")
                if (cont.isActive) cont.resume(
                    ExportOutcome.Error(exception.errorCode, exception.message ?: "导出失败", exception)
                )
            }
        }
        transformer.addListener(listener)
        transformer.start(edited, outputFile.absolutePath)
        cont.invokeOnCancellation {
            try {
                transformer.cancel()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 导出结果密封类。
     */
    private sealed class ExportOutcome {
        data object Success : ExportOutcome()
        data class Error(val code: Int, val message: String, val cause: Throwable?) : ExportOutcome()
        data object Cancelled : ExportOutcome()
    }
}
