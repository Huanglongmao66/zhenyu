package com.zhenyu.video.core.crypto

/**
 * AES-128-CBC 加解密 actual 实现（JS 平台 stub）。
 *
 * 视频应用首期不发布 Web 端，JS 平台暂不实现 AES。
 * 后续如需 Web 端，可基于 `crypto.subtle` 实现。
 *
 * @see AesCrypto expect 声明
 */
actual object AesCrypto {

    /** @see AesCrypto.encrypt */
    actual fun encrypt(plain: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        throw UnsupportedOperationException("AesCrypto on JS is not supported in current stage.")
    }

    /** @see AesCrypto.decrypt */
    actual fun decrypt(cipherText: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        throw UnsupportedOperationException("AesCrypto on JS is not supported in current stage.")
    }

    /** @see AesCrypto.decryptSlice */
    actual fun decryptSlice(sliceChunk: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        checkKeyAndIv(key, iv)
        throw UnsupportedOperationException("AesCrypto on JS is not supported in current stage.")
    }
}
