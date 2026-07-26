package com.zhenyu.video.core.crypto

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-128-CBC 加解密 actual 实现（JVM 平台）。
 *
 * 实现与 Android 平台一致，基于 `javax.crypto.Cipher`。
 * 用于桌面端、服务端、JVM 测试场景。
 *
 * @see AesCrypto expect 声明
 */
actual object AesCrypto {

    /** 加密算法转换名称，固定 `AES/CBC/PKCS5Padding`。 */
    private const val TRANSFORMATION =
        com.zhenyu.video.core.constants.AppConstants.Crypto.TRANSFORMATION

    /** @see AesCrypto.encrypt */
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

    /** @see AesCrypto.decrypt */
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

    /** @see AesCrypto.decryptSlice */
    actual fun decryptSlice(sliceChunk: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        return decrypt(sliceChunk, key, iv)
    }
}
