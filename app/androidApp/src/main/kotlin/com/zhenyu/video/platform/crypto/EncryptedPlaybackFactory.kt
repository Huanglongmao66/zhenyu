package com.zhenyu.video.platform.crypto

import android.content.Context
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import com.zhenyu.video.core.crypto.KeyProvider
import com.zhenyu.video.platform.download.DownloadManagerWrapper

/**
 * 加密播放数据源工厂（T4-4/T4-5 集成入口）。
 *
 * 统一封装加密数据源的创建逻辑，供 [com.zhenyu.video.platform.player.PlayerManager]
 * 与 [com.zhenyu.video.platform.download.DownloadManagerWrapper] 调用。
 *
 * **数据流**：
 * ```
 * 上游 HTTP（密文）
 *   ↓
 * AesCipherDataSource（边解边播，内存解密）
 *   ↓
 * ExoPlayer（明文播放）
 *
 * 缓存写入：
 *   HTTP（明文）→ EncryptedCacheSink（加密）→ SimpleCache（密文落盘）
 * 缓存读取：
 *   SimpleCache（密文）→ AesCipherDataSource（解密）→ ExoPlayer（明文）
 * ```
 *
 * **降级策略**：
 * - 密钥拉取失败：抛 [androidx.media3.common.PlaybackException]，中止播放。
 * - 解密/加密失败：抛 [androidx.media3.datasource.DataSourceException]。
 *
 * 使用方式：
 * ```
 * val keyProvider = RemoteKeyProvider()
 * val factory = EncryptedPlaybackFactory.create(context, keyProvider)
 * exoPlayer.setMediaSourceFactory(DefaultMediaSourceFactory(factory))
 * ```
 *
 * @see AesCipherDataSource 边解边播数据源
 * @see EncryptedCacheSink 缓存加密写入 Sink
 * @see KeyProvider 密钥提供者
 */
object EncryptedPlaybackFactory {

    /**
     * 创建加密缓存数据源工厂（边解边播 + 缓存加密）。
     *
     * - 上游 HTTP 读取：[AesCipherDataSource]（密文→明文）。
     * - 缓存写入：[EncryptedCacheSink]（明文→密文）。
     * - 缓存读取：[AesCipherDataSource]（密文→明文）。
     *
     * @param context 上下文
     * @param keyProvider 密钥提供者
     * @return 加密 CacheDataSource.Factory
     */
    fun create(context: Context, keyProvider: KeyProvider): CacheDataSource.Factory {
        val appContext = context.applicationContext
        val cache: SimpleCache = DownloadManagerWrapper.getCache(appContext)

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("zhenyu/1.0")
            .setConnectTimeoutMs(30_000)
            .setReadTimeoutMs(30_000)

        // 上游 HTTP 读取时解密
        val encryptedHttpFactory = AesCipherDataSource.Factory(httpFactory, keyProvider)

        // 缓存写入时加密：Media3 1.4.x 使用 setCacheWriteDataSinkFactory 接受 DataSink.Factory
        val cacheSinkFactory = CacheDataSink.Factory()
            .setCache(cache)
            .setFragmentSize(AppConstants_FRAGMENT_SIZE)
        val encryptedSinkFactory = EncryptedCacheSink.Factory(cacheSinkFactory, keyProvider)

        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(encryptedHttpFactory)
            .setCacheWriteDataSinkFactory(encryptedSinkFactory)
            .setCacheReadDataSourceFactory(encryptedHttpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * 仅边解边播（不写缓存，用于流式播放无缓存场景）。
     *
     * @param keyProvider 密钥提供者
     * @return 加密 DataSource.Factory
     */
    fun createStreamingOnly(keyProvider: KeyProvider): DataSource.Factory {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("zhenyu/1.0")
            .setConnectTimeoutMs(30_000)
            .setReadTimeoutMs(30_000)
        return AesCipherDataSource.Factory(httpFactory, keyProvider)
    }

    /**
     * 缓存分片大小（2MB，见 [com.zhenyu.video.core.constants.AppConstants.Cache.SLICE_SIZE]）。
     *
     * 直接引用常量，避免循环依赖。
     */
    private const val AppConstants_FRAGMENT_SIZE: Long = 2L * 1024 * 1024
}
