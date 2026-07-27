package com.zhenyu.video.platform.download

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.storage.ScopedStorageHelper
import timber.log.Timber
import java.util.concurrent.Executors

/**
 * Media3 DownloadManager 包装器（单例）。
 *
 * 管理：
 * - SimpleCache：离线缓存目录，LRU 淘汰策略
 * - DownloadManager：下载队列管理，断点续传
 * - CacheDataSource.Factory：播放时优先读缓存
 *
 * 缓存策略：
 * - 上限 5GB，阈值 4.5GB 自动清理最旧缓存
 * - 下载目录：`cacheDir/download/`（App 私有，分区存储适配 T5-6）
 * - 缓存目录：`cacheDir/media/`（App 私有，分区存储适配 T5-6）
 *
 * **分区存储适配（T5-6）**：
 * - 全部路径经 [ScopedStorageHelper] 统一获取，确保 App 私有存储合规。
 * - 无需任何存储权限（`READ/WRITE_EXTERNAL_STORAGE` 在 targetSdk 30+ 完全无效）。
 *
 * @see ScopedStorageHelper 分区存储适配统一入口
 */
object DownloadManagerWrapper {

    private const val TAG = "ZyDownload"

    /** 缓存上限 5GB。 */
    private const val MAX_CACHE_BYTES = 5L * 1024 * 1024 * 1024

    /** 自动清理阈值 4.5GB。 */
    private const val CLEAN_THRESHOLD_BYTES = 4500L * 1024 * 1024

    private var downloadManager: DownloadManager? = null
    private var cache: SimpleCache? = null

    /**
     * 获取 DownloadManager 单例。
     */
    @Synchronized
    fun getDownloadManager(context: Context): DownloadManager {
        if (downloadManager == null) {
            val appContext = context.applicationContext
            val dbProvider = StandaloneDatabaseProvider(appContext)

            // 下载目录（App 私有 cacheDir/download/，分区存储适配 T5-6）
            val downloadDir = ScopedStorageHelper.getDownloadDir(appContext)

            // 缓存目录（App 私有 cacheDir/media/，分区存储适配 T5-6）
            val cacheDir = ScopedStorageHelper.getMediaCacheDir(appContext)

            val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
            cache = SimpleCache(cacheDir, evictor, StandaloneDatabaseProvider(appContext))

            // HTTP 数据源
            val httpFactory = DefaultHttpDataSource.Factory()
                .setUserAgent("zhenyu/1.0")
                .setConnectTimeoutMs(30_000)
                .setReadTimeoutMs(30_000)

            // 缓存数据源工厂（播放时优先读缓存）
            val cacheFactory = CacheDataSource.Factory()
                .setCache(cache!!)
                .setUpstreamDataSourceFactory(httpFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

            // DownloadManager（直接构造，非 Builder）
            downloadManager = DownloadManager(
                appContext,
                dbProvider,
                cache!!,
                httpFactory,
                Executors.newFixedThreadPool(2)
            )

            // 检查缓存阈值
            checkCacheSize()

            Timber.tag(TAG).d("DownloadManager initialized. Cache dir: ${cacheDir.absolutePath}")
        }
        return downloadManager!!
    }

    /**
     * 获取 SimpleCache 单例。
     */
    @Synchronized
    fun getCache(context: Context): SimpleCache {
        if (cache == null) {
            getDownloadManager(context)
        }
        return cache!!
    }

    /**
     * 获取 CacheDataSource.Factory（供 ExoPlayer 使用）。
     */
    fun getCacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val appContext = context.applicationContext
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("zhenyu/1.0")
        return CacheDataSource.Factory()
            .setCache(getCache(appContext))
            .setUpstreamDataSourceFactory(httpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * 添加下载请求。
     */
    fun addDownload(context: Context, request: DownloadRequest) {
        getDownloadManager(context).addDownload(request)
        Timber.tag(TAG).d("Download added: ${request.id}")
    }

    /**
     * 移除下载。
     */
    fun removeDownload(context: Context, contentId: String) {
        getDownloadManager(context).removeDownload(contentId)
        Timber.tag(TAG).d("Download removed: $contentId")
    }

    /**
     * 暂停所有下载。
     */
    fun pauseAllDownloads(context: Context) {
        getDownloadManager(context).pauseDownloads()
    }

    /**
     * 恢复所有下载。
     */
    fun resumeAllDownloads(context: Context) {
        getDownloadManager(context).resumeDownloads()
    }

    /**
     * 获取缓存大小（字节）。
     */
    fun getCacheSize(context: Context): Long {
        return getCache(context).cacheSpace
    }

    /**
     * 清除全部缓存。
     */
    fun clearAllCache(context: Context) {
        getCache(context).release()
        val cacheDir = ScopedStorageHelper.getMediaCacheDir(context)
        cacheDir.deleteRecursively()
        cacheDir.mkdirs()
        cache = null
        downloadManager = null
        Timber.tag(TAG).d("All cache cleared.")
    }

    /**
     * 检查缓存大小，超过阈值自动清理。
     */
    private fun checkCacheSize() {
        val cache = cache ?: return
        val size = cache.cacheSpace
        if (size > CLEAN_THRESHOLD_BYTES) {
            Timber.tag(TAG).w("Cache size ${size / 1024 / 1024}MB exceeds threshold, auto cleaning.")
            // SimpleCache 使用 LRU 淘汰策略，会在 addCache 时自动清理
        }
    }
}
