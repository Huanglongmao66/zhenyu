package com.zhenyu.video.crypto

import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.crypto.KeyFetchException
import com.zhenyu.video.core.crypto.KeyPair
import com.zhenyu.video.core.crypto.KeyProvider

/**
 * Mock 密钥提供者（阶段 1 占位）。
 *
 * 返回固定 mock 密钥与 IV，用于阶段 1 单元测试与加解密链路验证。
 *
 * 强制警告：
 * - **禁止用于生产环境**，mock 密钥不安全。
 * - 阶段 4 必须替换为 [RealKeyProvider]（服务端拉取 + 24h 过期 + Native 存储）。
 *
 * @see KeyProvider 密钥提供者接口
 * @see AppConstants.Crypto.KEY_SIZE 密钥长度（16 字节）
 */
class MockKeyProvider : KeyProvider {

    /** Mock AES 密钥（16 字节，固定值，仅用于阶段 1 测试）。 */
    private val mockKey: ByteArray = byteArrayOf(
        0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07,
        0x08, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F
    )

    /** Mock IV（16 字节，固定值）。 */
    private val mockIv: ByteArray = byteArrayOf(
        0x10, 0x11, 0x12, 0x13, 0x14, 0x15, 0x16, 0x17,
        0x18, 0x19, 0x1A, 0x1B, 0x1C, 0x1D, 0x1E, 0x1F
    )

    /** 缓存的密钥对。 */
    private val cached: KeyPair = KeyPair(mockKey, mockIv)

    /** @see KeyProvider.getKey */
    override suspend fun getKey(): ByteArray {
        ensureLength(cached.key)
        return cached.key.copyOf()
    }

    /** @see KeyProvider.getIv */
    override suspend fun getIv(): ByteArray {
        ensureLength(cached.iv)
        return cached.iv.copyOf()
    }

    /** @see KeyProvider.refresh */
    override suspend fun refresh(): KeyPair {
        // mock 实现直接返回缓存，阶段 4 替换为真实拉取
        return cached
    }

    /**
     * 校验密钥/IV 长度。
     *
     * @param data 待校验字节数组
     * @throws KeyFetchException 长度非法
     */
    private fun ensureLength(data: ByteArray) {
        if (data.size != AppConstants.Crypto.KEY_SIZE) {
            throw KeyFetchException(5001, "密钥长度非法：期望 ${AppConstants.Crypto.KEY_SIZE}，实际 ${data.size}")
        }
    }
}
