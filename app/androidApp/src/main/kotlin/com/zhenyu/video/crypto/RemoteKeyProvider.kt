package com.zhenyu.video.crypto

import android.util.Base64
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.crypto.KeyFetchException
import com.zhenyu.video.core.crypto.KeyPair
import com.zhenyu.video.core.crypto.KeyProvider
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.data.repository.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * 远程密钥提供者（T4-2/T4-3）。
 *
 * 从服务端动态拉取 AES 密钥，支持 24h 自动过期刷新。
 *
 * **安全策略**：
 * - 密钥由服务端动态下发，禁止硬编码明文。
 * - 密钥 24h 过期自动刷新（[AppConstants.Crypto.KEY_EXPIRE_HOURS]）。
 * - 密钥在内存中用完即清（copyOf 返回副本，原始数组不暴露）。
 * - 拉取失败时使用过期密钥（如果有），并记录日志。
 * - 并发安全：使用 [Mutex] 保护密钥读写。
 *
 * **密钥刷新流程**：
 * 1. [getKey] 被调用时检查密钥是否过期。
 * 2. 过期则调用 [refresh] 从服务端拉取新密钥。
 * 3. 拉取成功更新缓存，失败抛出 [KeyFetchException]。
 *
 * **真实接口接入（T4-3）**：
 * - 调用 [VideoRepository.fetchCryptoKey] 获取服务端下发的 Base64 编码密钥。
 * - Mock 模式下走 [com.zhenyu.video.network.NetworkConfig.USE_MOCK]，返回固定 mock 密钥。
 * - 阶段 4+ 服务端就绪后将 USE_MOCK 置 false 自动切换为真实接口。
 *
 * @see KeyProvider 密钥提供者接口
 * @see AppConstants.Crypto.KEY_EXPIRE_HOURS 密钥过期时间
 * @see com.zhenyu.video.data.model.KeyResponse 服务端密钥响应 DTO
 */
class RemoteKeyProvider : KeyProvider {

    /** 密钥仓库（拉取密钥的网络调用）。 */
    private val repository = VideoRepository()

    /** 并发锁（保护密钥读写）。 */
    private val mutex = Mutex()

    /** 缓存的密钥对（volatile 保证可见性）。 */
    @Volatile
    private var cached: KeyPair? = null

    /** 密钥过期时间（ms）。 */
    private val expireMs: Long = AppConstants.Crypto.KEY_EXPIRE_HOURS * 3600_000L

    /**
     * 获取当前 AES 密钥（16 字节）。
     *
     * - 密钥未过期：返回缓存。
     * - 密钥过期或不存在：阻塞拉取新密钥。
     * - 拉取失败：如果有旧密钥则返回旧密钥，否则抛异常。
     *
     * @return 16 字节 AES 密钥（副本）
     * @throws KeyFetchException 密钥拉取失败
     */
    override suspend fun getKey(): ByteArray = mutex.withLock {
        val current = cached
        if (current != null && !isExpired(current)) {
            return current.key.copyOf()
        }
        // 需要刷新
        val refreshed = try {
            refreshInternal()
        } catch (e: KeyFetchException) {
            // 刷新失败，使用旧密钥（如果有）
            if (current != null) {
                Timber.tag(TAG).w("Key refresh failed, using expired key: ${e.msg}")
                return current.key.copyOf()
            } else {
                throw e
            }
        }
        refreshed.key.copyOf()
    }

    /**
     * 获取当前 IV 偏移量（16 字节）。
     *
     * @return 16 字节 IV（副本）
     */
    override suspend fun getIv(): ByteArray = mutex.withLock {
        val current = cached
        if (current != null && !isExpired(current)) {
            return current.iv.copyOf()
        }
        val refreshed = try {
            refreshInternal()
        } catch (e: KeyFetchException) {
            if (current != null) {
                return current.iv.copyOf()
            } else {
                throw e
            }
        }
        refreshed.iv.copyOf()
    }

    /**
     * 强制刷新密钥。
     *
     * 从服务端拉取新密钥对，更新缓存。
     *
     * @return 新的密钥对
     * @throws KeyFetchException 拉取失败
     */
    override suspend fun refresh(): KeyPair = mutex.withLock {
        refreshInternal()
    }

    /**
     * 内部刷新实现（不加锁）。
     *
     * 在子线程执行网络请求拉取密钥：
     * 1. 调用 [VideoRepository.fetchCryptoKey] 获取 Base64 编码的密钥响应。
     * 2. Base64 解码为原始字节流（密钥 + IV）。
     * 3. 校验长度（必须 16 字节）。
     * 4. 更新缓存并返回。
     *
     * 失败处理：
     * - 网络失败/解析失败：抛 [KeyFetchException]。
     * - 业务码非 0：抛 [KeyFetchException]（含业务码）。
     *
     * @return 新的密钥对
     * @throws KeyFetchException 拉取失败
     */
    private suspend fun refreshInternal(): KeyPair = withContext(Dispatchers.IO) {
        when (val result = repository.fetchCryptoKey()) {
            is ApiResult.Success -> {
                val resp = result.data
                try {
                    val keyBytes = Base64.decode(resp.key, Base64.NO_WRAP)
                    val ivBytes = Base64.decode(resp.iv, Base64.NO_WRAP)
                    ensureLength(keyBytes, ivBytes)
                    val newPair = KeyPair(keyBytes, ivBytes)
                    cached = newPair
                    Timber.tag(TAG).d("Key refreshed successfully. version=${resp.version}")
                    newPair
                } catch (e: IllegalArgumentException) {
                    Timber.tag(TAG).e("Key decode/length invalid: ${e.message}")
                    throw KeyFetchException(5003, "密钥解码失败: ${e.message}")
                } catch (e: Exception) {
                    Timber.tag(TAG).e("Key refresh failed: ${e.message}")
                    throw KeyFetchException(5002, "密钥拉取失败: ${e.message}")
                }
            }
            is ApiResult.Error -> {
                Timber.tag(TAG).e("Key fetch API error: code=${result.error.code}, msg=${result.error.msg}")
                throw KeyFetchException(result.error.code, "密钥拉取失败: ${result.error.msg}")
            }
        }
    }

    /**
     * 校验密钥与 IV 长度。
     *
     * @param key 密钥字节流
     * @param iv IV 字节流
     * @throws IllegalArgumentException 长度不匹配
     */
    private fun ensureLength(key: ByteArray, iv: ByteArray) {
        require(key.size == AppConstants.Crypto.KEY_SIZE) {
            "AES key length must be ${AppConstants.Crypto.KEY_SIZE} bytes, but was ${key.size}."
        }
        require(iv.size == AppConstants.Crypto.IV_SIZE) {
            "AES IV length must be ${AppConstants.Crypto.IV_SIZE} bytes, but was ${iv.size}."
        }
    }

    /**
     * 判断密钥是否过期。
     *
     * @param pair 密钥对
     * @return true=已过期
     */
    private fun isExpired(pair: KeyPair): Boolean {
        return System.currentTimeMillis() - pair.fetchedAt > expireMs
    }

    companion object {
        private const val TAG = "ZyKeyProvider"
    }
}
