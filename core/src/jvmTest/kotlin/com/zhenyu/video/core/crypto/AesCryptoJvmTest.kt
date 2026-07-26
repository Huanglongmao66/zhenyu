package com.zhenyu.video.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * [AesCrypto] AES-128-CBC 加解密单元测试（JVM 平台）。
 *
 * 验证加密 → 解密往返一致性、异常处理、分片解密等核心行为。
 * 仅在 jvmTest 运行（依赖 javax.crypto actual 实现）。
 *
 * @see AesCrypto expect 声明
 */
class AesCryptoJvmTest {

    /** 测试用 16 字节密钥。 */
    private val key = ByteArray(16) { it.toByte() }

    /** 测试用 16 字节 IV。 */
    private val iv = ByteArray(16) { (it + 16).toByte() }

    /** 加密后解密应还原原文。 */
    @Test
    fun `encrypt then decrypt returns original plaintext`() {
        val plain = "震宇视频 AES 加解密测试 Hello AES!".toByteArray(Charsets.UTF_8)
        val cipher = AesCrypto.encrypt(plain, key, iv)
        val decrypted = AesCrypto.decrypt(cipher, key, iv)
        assertContentEquals(plain, decrypted)
    }

    /** 空明文加解密应正常往返（PKCS5Padding 处理空块）。 */
    @Test
    fun `empty plaintext encrypt decrypt round trip`() {
        val plain = ByteArray(0)
        val cipher = AesCrypto.encrypt(plain, key, iv)
        val decrypted = AesCrypto.decrypt(cipher, key, iv)
        assertContentEquals(plain, decrypted)
    }

    /** 大数据块加解密应正常往返（验证分块处理）。 */
    @Test
    fun `large plaintext encrypt decrypt round trip`() {
        val plain = ByteArray(10_000) { (it % 256).toByte() }
        val cipher = AesCrypto.encrypt(plain, key, iv)
        val decrypted = AesCrypto.decrypt(cipher, key, iv)
        assertContentEquals(plain, decrypted)
    }

    /** 密钥长度非法应抛 [IllegalArgumentException]。 */
    @Test
    fun `invalid key length throws illegal argument`() {
        val shortKey = ByteArray(15)
        assertFailsWith<IllegalArgumentException> {
            AesCrypto.encrypt("test".toByteArray(), shortKey, iv)
        }
    }

    /** 解密失败应抛 [AesCryptoException]（错误密文）。 */
    @Test
    fun `invalid ciphertext throws aes crypto exception`() {
        val invalidCipher = ByteArray(32) { 0xFF.toByte() }
        assertFailsWith<AesCryptoException> {
            AesCrypto.decrypt(invalidCipher, key, iv)
        }
    }

    /** 分片解密应与整块解密结果一致。 */
    @Test
    fun `decrypt slice equals full decrypt`() {
        val plain = "分片流式解密测试".toByteArray(Charsets.UTF_8)
        val cipher = AesCrypto.encrypt(plain, key, iv)
        val sliceDecrypted = AesCrypto.decryptSlice(cipher, key, iv)
        assertContentEquals(plain, sliceDecrypted)
    }
}
