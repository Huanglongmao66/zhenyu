package com.zhenyu.video.platform.crypto

import androidx.media3.datasource.DataSink
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSourceException
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.crypto.AesCryptoException
import com.zhenyu.video.core.crypto.KeyFetchException
import com.zhenyu.video.core.crypto.KeyProvider
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-128-CBC 加密缓存写入 Sink（T4-5 本地缓存文件二次 AES 加密）。
 *
 * 包装 [CacheDataSink]，在数据写入 SimpleCache 时实时加密，
 * 缓存文件落盘即为密文，**禁止明文缓存落地**，防止本地扒资源。
 *
 * **设计要点**：
 * - AES-CBC 模式，分片对齐 16 字节（[AppConstants.Crypto.ALIGN_SIZE]）。
 * - 使用 [Cipher] 流式加密，保持 IV 链式更新。
 * - 密钥由 [KeyProvider] 提供，与 [AesCipherDataSource] 共享同一密钥。
 * - 写入 [CacheDataSink] 前，对明文进行流式加密，密文落盘。
 * - 读取时由 [AesCipherDataSource] 流式解密，形成完整闭环。
 *
 * **安全策略**：
 * - 缓存文件名为 contentId（不含明文 URL）。
 * - 缓存目录权限私有（MODE_PRIVATE），禁止其他进程访问。
 * - 密钥用完即清（fill 0），防止内存转储泄露。
 *
 * 使用方式：
 * ```
 * val keyProvider: KeyProvider = RemoteKeyProvider()
 * val cacheSink = CacheDataSink(cache, fragmentSize)
 * val encryptedSink = EncryptedCacheSink(cacheSink, keyProvider)
 * val cacheDataSourceFactory = CacheDataSource.Factory()
 *     .setCache(cache)
 *     .setCacheWriteDataSink(encryptedSink)
 *     .setCacheReadDataSource(AesCipherDataSource.Factory(...))
 * ```
 *
 * @see CacheDataSink Media3 缓存写入 Sink
 * @see AesCipherDataSource 缓存读取解密数据源
 * @see KeyProvider 密钥提供者
 */
class EncryptedCacheSink(
    /** 上游缓存写入 Sink。 */
    private val upstream: CacheDataSink,
    /** AES 密钥提供者。 */
    private val keyProvider: KeyProvider
) : DataSink {

    /** 加密 Cipher（流式，CBC 模式保持状态）。 */
    private var cipher: Cipher? = null

    /** 缓冲区（待加密的明文）。 */
    private val plainBuffer = ByteArray(BUFFER_SIZE)

    /** 缓冲区有效数据长度。 */
    private var plainBufferLen = 0

    /**
     * 打开 Sink，初始化 Cipher。
     *
     * @param dataSpec 数据规格
     * @throws IOException 打开失败
     */
    override fun open(dataSpec: DataSpec) {
        upstream.open(dataSpec)
        initCipher()
        plainBufferLen = 0
        Timber.tag(TAG).d("EncryptedCacheSink opened for ${dataSpec.key}")
    }

    /**
     * 加密并写入数据。
     *
     * 流程：
     * 1. 明文存入 [plainBuffer]。
     * 2. 对齐 16 字节，调用 [Cipher.update] 流式加密。
     * 3. 加密后密文写入上游 [CacheDataSink]。
     * 4. 不足对齐的尾部数据保留，等待下次或 [close] 时 [Cipher.doFinal]。
     *
     * @param buffer 输入缓冲区（明文）
     * @param offset 偏移
     * @param length 写入长度
     * @throws IOException 写入失败
     */
    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        val c = cipher ?: throw DataSourceException(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED
        )

        // 把 buffer 中的明文合并到 plainBuffer
        val merged = plainBufferLen + length
        if (merged > plainBuffer.size) {
            // 缓冲区不够大，先 flush
            flushBuffer(c, partial = false)
        }

        System.arraycopy(buffer, offset, plainBuffer, plainBufferLen, length)
        plainBufferLen += length

        // 对齐 16 字节加密
        val aligned = plainBufferLen - (plainBufferLen % AppConstants.Crypto.ALIGN_SIZE)
        if (aligned > 0) {
            val encrypted = c.update(plainBuffer, 0, aligned)
            if (encrypted != null && encrypted.isNotEmpty()) {
                upstream.write(encrypted, 0, encrypted.size)
            }
            // 剩余未对齐数据前移
            val remaining = plainBufferLen - aligned
            if (remaining > 0) {
                System.arraycopy(plainBuffer, aligned, plainBuffer, 0, remaining)
            }
            plainBufferLen = remaining
        }
    }

    /**
     * 冲刷缓冲区（仅内部使用）。
     */
    private fun flushBuffer(c: Cipher, partial: Boolean) {
        if (plainBufferLen == 0) return
        val aligned = plainBufferLen - (plainBufferLen % AppConstants.Crypto.ALIGN_SIZE)
        if (aligned > 0) {
            val encrypted = c.update(plainBuffer, 0, aligned)
            if (encrypted != null && encrypted.isNotEmpty()) {
                upstream.write(encrypted, 0, encrypted.size)
            }
            val remaining = plainBufferLen - aligned
            if (remaining > 0) {
                System.arraycopy(plainBuffer, aligned, plainBuffer, 0, remaining)
            }
            plainBufferLen = remaining
        }
    }

    /**
     * 关闭 Sink，flush 剩余数据 + padding。
     *
     * @throws IOException 关闭失败
     */
    override fun close() {
        try {
            cipher?.let { c ->
                if (plainBufferLen > 0) {
                    // 处理剩余不足对齐的数据（带 padding）
                    val tail = c.doFinal(plainBuffer, 0, plainBufferLen)
                    if (tail.isNotEmpty()) {
                        upstream.write(tail, 0, tail.size)
                    }
                    plainBufferLen = 0
                } else {
                    // 即使没有剩余数据也要 doFinal 一次输出 padding
                    val padding = c.doFinal()
                    if (padding.isNotEmpty()) {
                        upstream.write(padding, 0, padding.size)
                    }
                }
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e("Cache sink close error: ${e.message}")
        } finally {
            cipher = null
            plainBufferLen = 0
            upstream.close()
        }
        Timber.tag(TAG).d("EncryptedCacheSink closed.")
    }

    /**
     * 初始化 Cipher，阻塞拉取密钥。
     *
     * @throws DataSourceException 密钥拉取失败
     */
    private fun initCipher() {
        try {
            val key = runBlocking { keyProvider.getKey() }
            val iv = runBlocking { keyProvider.getIv() }
            val c = Cipher.getInstance(AppConstants.Crypto.TRANSFORMATION)
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            cipher = c
            // 用完即清（防止内存转储泄露）
            key.fill(0)
            iv.fill(0)
        } catch (e: KeyFetchException) {
            Timber.tag(TAG).e("Key fetch failed during Cipher init: ${e.msg}")
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        } catch (e: AesCryptoException) {
            Timber.tag(TAG).e("Cipher init failed: ${e.message}")
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        } catch (e: Exception) {
            Timber.tag(TAG).e("Cipher init unknown error: ${e.message}")
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        }
    }

    companion object {
        private const val TAG = "ZyEncryptedSink"

        /** 缓冲区大小（64KB，对齐 16 字节）。 */
        private const val BUFFER_SIZE = 64 * 1024
    }

    /**
     * DataSink 工厂（用于 [CacheDataSource.Factory.setCacheWriteDataSinkFactory]）。
     *
     * 包装上游 [CacheDataSink.Factory]，每次创建时包装一层 [EncryptedCacheSink]。
     *
     * @param upstreamFactory 上游 CacheDataSink 工厂
     * @param keyProvider 密钥提供者
     */
    class Factory(
        private val upstreamFactory: CacheDataSink.Factory,
        private val keyProvider: KeyProvider
    ) : DataSink.Factory {
        override fun createDataSink(): EncryptedCacheSink {
            val upstream = upstreamFactory.createDataSink() as CacheDataSink
            return EncryptedCacheSink(upstream, keyProvider)
        }
    }
}
