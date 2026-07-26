package com.zhenyu.video.core.crypto

/**
 * AES-128-CBC 加解密工具类（跨平台 expect 声明）。
 *
 * 负责视频分片加解密、本地缓存文件加解密、接口数据加解密，
 * 全部加解密逻辑收敛到本类，禁止业务代码散落加解密实现。
 *
 * 强制规范（详见 [技术文档 §6.5](docs/技术文档.md)）：
 * - 算法：`AES/CBC/PKCS5Padding`，**禁止 ECB**。
 * - 密钥长度：16 字节（128bit）。
 * - IV：固定 16 字节，全局统一。
 * - 密钥来源：服务端动态下发，24h 过期自动更新，**禁止硬编码明文**。
 * - 内存解密：禁止明文落地文件，边解边播。
 * - 子线程执行：禁止主线程调用，避免卡顿。
 *
 * 各平台 actual 实现：
 * - Android / JVM：基于 `javax.crypto.Cipher`（`AES/CBC/PKCS5Padding`）。
 * - iOS：基于 `CommonCrypto`（阶段 4 接入，首期 stub）。
 * - JS / wasmJS：暂不支持（首期 stub，抛出 [UnsupportedOperationException]）。
 *
 * @see com.zhenyu.video.core.constants.AppConstants.Crypto 加密常量
 */
expect object AesCrypto {

    /**
     * AES-128-CBC 加密。
     *
     * @param plain 明文字节流
     * @param key 密钥（必须 16 字节，否则抛 [IllegalArgumentException]）
     * @param iv IV 偏移量（必须 16 字节，否则抛 [IllegalArgumentException]）
     * @return 密文字节流
     * @throws IllegalArgumentException 密钥或 IV 长度非法
     * @throws AesCryptoException 加密失败（含底层异常原因）
     */
    fun encrypt(plain: ByteArray, key: ByteArray, iv: ByteArray): ByteArray

    /**
     * AES-128-CBC 解密。
     *
     * @param cipherText 密文字节流
     * @param key 密钥（必须 16 字节）
     * @param iv IV 偏移量（必须 16 字节）
     * @return 明文字节流
     * @throws IllegalArgumentException 密钥或 IV 长度非法
     * @throws AesCryptoException 解密失败（含底层异常原因）
     */
    fun decrypt(cipherText: ByteArray, key: ByteArray, iv: ByteArray): ByteArray

    /**
     * 分片流式解密（边解边播）。
     *
     * 对单个分片执行解密，分片大小必须是 [com.zhenyu.video.core.constants.AppConstants.Crypto.ALIGN_SIZE]
     * （16 字节）的整数倍，最后一个分片允许不足对齐（由 padding 处理）。
     *
     * @param sliceChunk 单个密文分片
     * @param key 密钥
     * @param iv IV 偏移量
     * @return 解密后的明文分片
     * @throws AesCryptoException 解密失败
     */
    fun decryptSlice(sliceChunk: ByteArray, key: ByteArray, iv: ByteArray): ByteArray
}

/**
 * AES 加解密统一异常。
 *
 * 业务层捕获本异常即可，无需关心底层 `javax.crypto` 异常类型。
 *
 * @property cause 底层原始异常
 */
class AesCryptoException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

/**
 * 校验密钥与 IV 长度（公共逻辑，各平台 actual 复用）。
 *
 * @param key 密钥
 * @param iv IV 偏移量
 * @param keySize 期望密钥长度（默认 16，见 [com.zhenyu.video.core.constants.AppConstants.Crypto.KEY_SIZE]）
 * @param ivSize 期望 IV 长度（默认 16，见 [com.zhenyu.video.core.constants.AppConstants.Crypto.IV_SIZE]）
 * @throws IllegalArgumentException 长度不匹配
 */
fun checkKeyAndIv(
    key: ByteArray,
    iv: ByteArray,
    keySize: Int = com.zhenyu.video.core.constants.AppConstants.Crypto.KEY_SIZE,
    ivSize: Int = com.zhenyu.video.core.constants.AppConstants.Crypto.IV_SIZE
) {
    require(key.size == keySize) {
        "AES key length must be $keySize bytes, but was ${key.size}."
    }
    require(iv.size == ivSize) {
        "AES IV length must be $ivSize bytes, but was ${iv.size}."
    }
}
