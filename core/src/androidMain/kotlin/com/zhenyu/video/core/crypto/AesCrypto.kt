package com.zhenyu.video.core.crypto

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-128-CBC 加解密 actual 实现（Android 平台）。
 *
 * 基于 `javax.crypto.Cipher`，模式 `AES/CBC/PKCS5Padding`。
 *
 * 注意事项：
 * - 必须在子线程调用，禁止主线程（加解密为 CPU 密集型操作）。
 * - 密钥与 IV 在内存中用完即清（阶段 4 强化）。
 * - 加解密异常统一包装为 [AesCryptoException]，业务层无需捕获 `javax.crypto` 异常。
 *
 * @see AesCrypto expect 声明
 */
actual object AesCrypto {

    /** 加密算法转换名称，固定 `AES/CBC/PKCS5Padding`（禁止 ECB）。 */
    private const val TRANSFORMATION =
        com.zhenyu.video.core.constants.AppConstants.Crypto.TRANSFORMATION

    /**
     * AES-128-CBC 加密。
     *
     * @param plain 明文字节流
     * @param key 密钥（必须 16 字节）
     * @param iv IV 偏移量（必须 16 字节）
     * @return 密文字节流
     * @throws IllegalArgumentException 密钥或 IV 长度非法
     * @throws AesCryptoException 加密失败
     */
    actual fun encrypt(plain: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            cipher.doFinal(plain)
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Throwable) {
            throw AesCryptoException("AES encrypt failed.", e)
        }
    }

    /**
     * AES-128-CBC 解密。
     *
     * @param cipherText 密文字节流
     * @param key 密钥（必须 16 字节）
     * @param iv IV 偏移量（必须 16 字节）
     * @return 明文字节流
     * @throws IllegalArgumentException 密钥或 IV 长度非法
     * @throws AesCryptoException 解密失败
     */
    actual fun decrypt(cipherText: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            cipher.doFinal(cipherText)
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Throwable) {
            throw AesCryptoException("AES decrypt failed.", e)
        }
    }

    /**
     * 分片流式解密（边解边播）。
     *
     * 当前实现等价于 [decrypt]，阶段 4 将引入分片对齐与多分片连续解密优化。
     *
     * @param sliceChunk 单个密文分片
     * @param key 密钥
     * @param iv IV 偏移量
     * @return 解密后的明文分片
     * @throws AesCryptoException 解密失败
     */
    actual fun decryptSlice(sliceChunk: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        return decrypt(sliceChunk, key, iv)
    }
}
