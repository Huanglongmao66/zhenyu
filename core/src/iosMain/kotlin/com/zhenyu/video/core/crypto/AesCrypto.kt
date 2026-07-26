package com.zhenyu.video.core.crypto

/**
 * AES-128-CBC 加解密 actual 实现（iOS 平台 stub）。
 *
 * 首期不接入 iOS，阶段 4 将基于 `CommonCrypto` 实现真实加解密。
 * 当前调用任意方法均抛出 [UnsupportedOperationException]，避免误用。
 *
 * @see AesCrypto expect 声明
 */
actual object AesCrypto {

    /** @see AesCrypto.encrypt */
    actual fun encrypt(plain: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        throw UnsupportedOperationException("AesCrypto on iOS will be implemented in stage 4 (CommonCrypto).")
    }

    /** @see AesCrypto.decrypt */
    actual fun decrypt(cipherText: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        throw UnsupportedOperationException("AesCrypto on iOS will be implemented in stage 4 (CommonCrypto).")
    }

    /** @see AesCrypto.decryptSlice */
    actual fun decryptSlice(sliceChunk: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        throw UnsupportedOperationException("AesCrypto on iOS will be implemented in stage 4 (CommonCrypto).")
    }
}
