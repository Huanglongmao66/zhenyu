package com.zhenyu.video.platform.crypto

import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DataSourceException
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.crypto.AesCrypto
import com.zhenyu.video.core.crypto.AesCryptoException
import com.zhenyu.video.core.crypto.KeyFetchException
import com.zhenyu.video.core.crypto.KeyProvider
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-128-CBC 内存解密数据源（T4-4 边解边播）。
 *
 * 包装上游 [DataSource]（HTTP/CacheDataSource），在数据读取时实时解密，
 * **明文仅在内存中流转，禁止落地文件**，防止本地扒资源。
 *
 * **设计要点**：
 * - AES-CBC 模式，分片对齐 16 字节（[AppConstants.Crypto.ALIGN_SIZE]）。
 * - 使用 [Cipher] 流式解密（`AES/CBC/PKCS5Padding`），保持 IV 链式更新。
 * - 密钥由 [KeyProvider] 提供，禁止硬编码。
 * - 解密在 [DataSource.read] 同步执行（ExoPlayer 加载线程已是 IO 线程）。
 * - 整分片缓存为密文，仅在 ExoPlayer 读取时解密，缓存文件不存明文。
 *
 * **降级策略**：
 * - 密钥拉取失败：抛 [DataSourceException] 中止播放（避免明文播放泄露）。
 * - 解密失败：抛 [DataSourceException]（`ERROR_CODE_IO_UNSPECIFIED`）。
 *
 * 使用方式：
 * ```
 * val keyProvider: KeyProvider = RemoteKeyProvider()
 * val httpFactory = DefaultHttpDataSource.Factory()
 * val encryptedFactory = AesCipherDataSource.Factory(httpFactory, keyProvider)
 * exoPlayer.setMediaSourceFactory(DefaultMediaSourceFactory(encryptedFactory))
 * ```
 *
 * @see KeyProvider 密钥提供者
 * @see AesCrypto AES 加解密工具
 * @see AppConstants.Crypto.ALIGN_SIZE 分片对齐大小
 */
@UnstableApi
class AesCipherDataSource(
    /** 上游数据源（HTTP 或 Cache）。 */
    private val upstream: DataSource,
    /** AES 密钥提供者。 */
    private val keyProvider: KeyProvider
) : BaseDataSource(true) {

    /** 解密 Cipher（流式，CBC 模式保持状态）。 */
    private var cipher: Cipher? = null

    /** 缓冲区（待解密的密文）。 */
    private val cipherBuffer = ByteArray(BUFFER_SIZE)

    /** 缓冲区有效数据长度。 */
    private var cipherBufferLen = 0

    /** 是否已初始化 Cipher。 */
    private var cipherInitialized = false

    /**
     * 打开数据源，初始化 Cipher。
     *
     * @param dataSpec 数据规格
     * @throws DataSourceException 打开失败
     */
    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val length = upstream.open(dataSpec)
        // 初始化 Cipher（阻塞拉取密钥，ExoPlayer 加载线程已是 IO 线程）
        if (!cipherInitialized) {
            initCipher()
            cipherInitialized = true
        }
        cipherBufferLen = 0
        transferStarted(dataSpec)
        Timber.tag(TAG).d("AesCipherDataSource opened. length=$length")
        return length
    }

    /**
     * 读取并解密数据。
     *
     * 流程：
     * 1. 从上游读取密文到 [cipherBuffer]。
     * 2. 对齐 16 字节，调用 [Cipher.update] 流式解密。
     * 3. 不足对齐的尾部数据保留在缓冲区，等待下次读取或 [close] 时 [Cipher.doFinal]。
     *
     * @param buffer 输出缓冲区（明文）
     * @param offset 偏移
     * @param length 读取长度
     * @return 实际读取的字节数（-1=结束）
     * @throws DataSourceException 读取失败
     */
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        val c = cipher ?: throw DataSourceException(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED
        )

        // 缓冲区有数据优先解密输出
        if (cipherBufferLen > 0) {
            return drainDecrypted(buffer, offset, length)
        }

        // 从上游读取密文
        val readLen = upstream.read(cipherBuffer, 0, minOf(BUFFER_SIZE, length))
        if (readLen < 0) {
            // 上游已结束，flush 剩余数据 + padding
            val tail = c.doFinal()
            if (tail.isEmpty()) return -1
            bytesTransferred(tail.size)
            System.arraycopy(tail, 0, buffer, offset, tail.size)
            return tail.size
        }

        // 对齐 16 字节，尾部不足部分保留
        val aligned = readLen - (readLen % AppConstants.Crypto.ALIGN_SIZE)
        if (aligned > 0) {
            val decrypted = c.update(cipherBuffer, 0, aligned)
            if (decrypted != null && decrypted.isNotEmpty()) {
                val out = minOf(decrypted.size, length)
                System.arraycopy(decrypted, 0, buffer, offset, out)
                bytesTransferred(out)
                // 剩余解密数据存回 cipherBuffer
                if (decrypted.size > out) {
                    System.arraycopy(decrypted, out, cipherBuffer, 0, decrypted.size - out)
                    cipherBufferLen = decrypted.size - out
                }
                return out
            }
        }
        // 不足对齐的部分留到下次
        if (aligned < readLen) {
            val remaining = readLen - aligned
            System.arraycopy(cipherBuffer, aligned, cipherBuffer, 0, remaining)
            cipherBufferLen = remaining
        }
        return 0
    }

    /**
     * 输出缓冲区中已解密的数据。
     */
    private fun drainDecrypted(buffer: ByteArray, offset: Int, length: Int): Int {
        val out = minOf(cipherBufferLen, length)
        System.arraycopy(cipherBuffer, 0, buffer, offset, out)
        bytesTransferred(out)
        // 剩余数据前移
        if (out < cipherBufferLen) {
            System.arraycopy(cipherBuffer, out, cipherBuffer, 0, cipherBufferLen - out)
        }
        cipherBufferLen -= out
        return out
    }

    /**
     * 关闭数据源，释放 Cipher。
     */
    override fun close() {
        cipher?.let {
            try {
                it.doFinal()
            } catch (_: Exception) {
                // 关闭时 doFinal 失败可忽略
            }
        }
        cipher = null
        cipherInitialized = false
        cipherBufferLen = 0
        upstream.close()
        Timber.tag(TAG).d("AesCipherDataSource closed.")
    }

    /**
     * 获取上游数据源的 URI。
     */
    override fun getUri() = upstream.uri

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
            c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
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

    /**
     * 数据源工厂，封装上游工厂与密钥提供者。
     *
     * 用于注入 ExoPlayer 的 [androidx.media3.exoplayer.source.MediaSource.Factory]。
     *
     * @param upstreamFactory 上游工厂（如 [androidx.media3.datasource.DefaultHttpDataSource.Factory]）
     * @param keyProvider 密钥提供者
     */
    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val keyProvider: KeyProvider
    ) : DataSource.Factory {
        override fun createDataSource(): AesCipherDataSource {
            return AesCipherDataSource(upstreamFactory.createDataSource(), keyProvider)
        }
    }

    companion object {
        private const val TAG = "ZyAesDataSource"

        /** 缓冲区大小（64KB，对齐 16 字节）。 */
        private const val BUFFER_SIZE = 64 * 1024
    }
}
