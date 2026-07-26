package com.zhenyu.video.core.crypto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * [checkKeyAndIv] 密钥与 IV 长度校验单元测试。
 *
 * 本测试为跨平台通用逻辑（纯 Kotlin），可在 commonTest 运行于全部 KMP 目标。
 * AES 加解密往返测试见 jvmTest/[AesCryptoJvmTest]（依赖 javax.crypto）。
 */
class AesCryptoValidationTest {

    /** 合法 16 字节密钥 + 16 字节 IV，校验应通过。 */
    @Test
    fun `valid key and iv pass validation`() {
        val key = ByteArray(16) { it.toByte() }
        val iv = ByteArray(16) { (it + 16).toByte() }
        // 不抛异常即通过
        checkKeyAndIv(key, iv)
    }

    /** 密钥长度非 16 字节，应抛 [IllegalArgumentException]。 */
    @Test
    fun `key length mismatch throws illegal argument`() {
        val shortKey = ByteArray(15)
        val iv = ByteArray(16)
        assertFailsWith<IllegalArgumentException> {
            checkKeyAndIv(shortKey, iv)
        }
    }

    /** IV 长度非 16 字节，应抛 [IllegalArgumentException]。 */
    @Test
    fun `iv length mismatch throws illegal argument`() {
        val key = ByteArray(16)
        val shortIv = ByteArray(15)
        assertFailsWith<IllegalArgumentException> {
            checkKeyAndIv(key, shortIv)
        }
    }

    /** 自定义 keySize / ivSize 参数应生效。 */
    @Test
    fun `custom size parameters work`() {
        val key = ByteArray(32)
        val iv = ByteArray(16)
        // 32 字节密钥（AES-256），自定义 keySize=32 应通过
        checkKeyAndIv(key, iv, keySize = 32, ivSize = 16)
    }
}
