package com.zhenyu.video.platform.download

import android.content.Context
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import timber.log.Timber
import java.io.File

/**
 * 缓存管理器。
 * 
 * 提供缓存查询、清理、统计功能。
 * 
 * T3-13: DownloadManager 分片缓存 + 断点续传
 * T3-14: 缓存管理页（查看/清理/上限 5GB/阈值 4.5GB）
 * T3-15: 缓存进度展示
 */
object CacheManager {

    private const val TAG = "ZyCache"

    /**
     * 获取缓存大小（格式化字符串）。
     */
    fun getCacheSizeFormatted(context: Context): String {
        val bytes = DownloadManagerWrapper.getCacheSize(context)
        return formatSize(bytes)
    }

    /**
     * 获取缓存大小（字节）。
     */
    fun getCacheSize(context: Context): Long {
        return DownloadManagerWrapper.getCacheSize(context)
    }

    /**
     * 添加视频下载。
     *
     * @param context 上下文
     * @param videoId 视频 ID
     * @param url 视频 URL
     * @param data 自定义数据（如标题）
     */
    fun addDownload(context: Context, videoId: String, url: String, data: ByteArray? = null) {
        val request = DownloadRequest.Builder(videoId, android.net.Uri.parse(url))
            .setData(data)
            .build()
        DownloadManagerWrapper.addDownload(context, request)
        Timber.tag(TAG).d("Download added: $videoId, url=$url")
    }

    /**
     * 移除视频下载。
     */
    fun removeDownload(context: Context, videoId: String) {
        DownloadManagerWrapper.removeDownload(context, videoId)
    }

    /**
     * 暂停所有下载。
     */
    fun pauseAll(context: Context) {
        DownloadManagerWrapper.pauseAllDownloads(context)
    }

    /**
     * 恢复所有下载。
     */
    fun resumeAll(context: Context) {
        DownloadManagerWrapper.resumeAllDownloads(context)
    }

    /**
     * 清除全部缓存。
     */
    fun clearAll(context: Context) {
        DownloadManagerWrapper.clearAllCache(context)
    }

    /**
     * 格式化文件大小。
     */
    fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 * 1024 -> String.format("%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0)
            bytes >= 1024 * 1024 -> String.format("%.2f MB", bytes / 1024.0 / 1024.0)
            bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
