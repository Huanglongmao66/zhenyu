package com.zhenyu.video.core.crypto

import kotlin.coroutines.cancellation.CancellationException

/**
 * AES 密钥提供者接口。
 *
 * 解耦加解密与密钥来源：[AesCrypto] 通过本接口获取视频分片加解密密钥与 IV，
 * 避免加解密层直接依赖服务端拉取逻辑。
 *
 * 强制规范（详见 [技术文档 §6.5](docs/技术文档.md)）：
 * - 密钥由服务端动态下发，**禁止硬编码明文**。
 * - 密钥 24h 过期自动更新（见 [com.zhenyu.video.core.constants.AppConstants.Crypto.KEY_EXPIRE_HOURS]）。
 * - 密钥在内存中用完即清，禁止长期持有（阶段 4 强化 Native 存储）。
 * - 拉取密钥必须在子线程，禁止主线程网络请求。
 *
 * 实现方：
 * - 阶段 1：[com.zhenyu.video.crypto.MockKeyProvider] 提供 mock 密钥。
 * - 阶段 4：账户/安全模块实现真实密钥拉取 + 24h 过期刷新 + Native 存储。
 *
 * @see AesCrypto AES 加解密工具
 */
interface KeyProvider {

    /**
     * 获取当前 AES 密钥（16 字节）。
     *
     * 实现需保证：
     * - 密钥未过期时直接返回缓存。
     * - 密钥过期或不存在时阻塞拉取新密钥（suspend）。
     * - 拉取失败抛出 [KeyFetchException]。
     *
     * @return 16 字节 AES 密钥
     * @throws KeyFetchException 密钥拉取失败
     * @throws CancellationException 协程被取消
     */
    suspend fun getKey(): ByteArray

    /**
     * 获取当前 IV 偏移量（16 字节）。
     *
     * IV 全局统一，可与密钥一同下发或固定值（阶段 4 评估）。
     *
     * @return 16 字节 IV
     * @throws KeyFetchException IV 拉取失败
     */
    suspend fun getIv(): ByteArray

    /**
     * 强制刷新密钥（密钥过期或服务端通知更新时调用）。
     *
     * @throws KeyFetchException 刷新失败
     */
    suspend fun refresh(): KeyPair
}

/**
 * AES 密钥对（密钥 + IV）。
 *
 * @property key 16 字节密钥
 * @property iv 16 字节 IV
 * @property fetchedAt 拉取时间戳（ms），用于过期判断
 */
data class KeyPair(
    val key: ByteArray,
    val iv: ByteArray,
    val fetchedAt: Long = System.currentTimeMillis()
) {
    /** 便捷重写，按密钥内容判定相等（避免数组引用比较）。 */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is KeyPair) return false
        return key.contentEquals(other.key) && iv.contentEquals(other.iv)
    }

    /** 与 [equals] 配套的 hashCode。 */
    override fun hashCode(): Int {
        var result = key.contentHashCode()
        result = 31 * result + iv.contentHashCode()
        return result
    }
}

/**
 * 密钥拉取异常。
 *
 * @property code 错误码
 * @property msg 错误提示
 */
class KeyFetchException(val code: Int, val msg: String) : RuntimeException(msg)
