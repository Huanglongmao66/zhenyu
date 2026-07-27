package com.zhenyu.video.platform.media

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * 视频帧提取工具（T4-11）。
 *
 * 使用 [MediaMetadataRetriever] 提取视频帧、封面、时长等信息。
 *
 * **功能**：
 * - 提取指定时间点的视频帧（Bitmap）
 * - 提取视频封面（首帧）
 * - 获取视频时长
 * - 获取视频宽高
 *
 * **替代 FFmpeg**：
 * - 对于基本的帧提取需求，[MediaMetadataRetriever] 足够，无需引入 FFmpeg。
 * - 复杂的视频裁剪/转码使用 Media3 Transformer（T4-12 评估）。
 *
 * 使用方式：
 * ```
 * val bitmap = VideoFrameExtractor.extractFrame(context, url, 1000L)
 * val cover = VideoFrameExtractor.extractCover(context, url)
 * ```
 */
object VideoFrameExtractor {

    private const val TAG = "ZyFrameExtract"

    /**
     * 提取指定时间点的视频帧。
     *
     * @param uri 视频地址
     * @param timeMs 时间点（ms）
     * @return Bitmap，失败返回 null
     */
    suspend fun extractFrame(uri: Uri, timeMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(uri.toString())
            val bitmap = retriever.getFrameAtTime(
                timeMs * 1000, // MediaMetadataRetriever 使用微秒
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            Timber.tag(TAG).d("Frame extracted at ${timeMs}ms: ${bitmap != null}")
            bitmap
        } catch (e: Exception) {
            Timber.tag(TAG).e("Frame extraction failed: ${e.message}")
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 提取视频封面（首帧）。
     *
     * @param uri 视频地址
     * @return Bitmap，失败返回 null
     */
    suspend fun extractCover(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(uri.toString())
            val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            Timber.tag(TAG).d("Cover extracted: ${bitmap != null}")
            bitmap
        } catch (e: Exception) {
            Timber.tag(TAG).e("Cover extraction failed: ${e.message}")
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 获取视频时长（ms）。
     *
     * @param uri 视频地址
     * @return 时长（ms），失败返回 0
     */
    suspend fun getDuration(uri: Uri): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(uri.toString())
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationStr?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            Timber.tag(TAG).e("Get duration failed: ${e.message}")
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 获取视频宽高。
     *
     * @param uri 视频地址
     * @return Pair(width, height)，失败返回 Pair(0, 0)
     */
    suspend fun getVideoSize(uri: Uri): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(uri.toString())
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            Pair(width, height)
        } catch (e: Exception) {
            Timber.tag(TAG).e("Get video size failed: ${e.message}")
            Pair(0, 0)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
