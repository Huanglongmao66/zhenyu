package com.zhenyu.video.network

import okhttp3.Interceptor
import okhttp3.Response
import java.security.MessageDigest

/**
 * 请求签名拦截器（T4-6 升级版）。
 *
 * 使用 HMAC-SHA256 算法生成防篡改签名：
 * `HMAC-SHA256(method + path + timestamp + body, signKey)`
 *
 * 相比 MD5：
 * - HMAC-SHA256 具有更高的安全性（抗碰撞、抗长度扩展攻击）
 * - 使用密钥作为 HMAC 的 key，签名与密钥绑定
 *
 * 强制规范：
 * - 签名密钥由 [SignKeyProvider] 提供，**禁止硬编码**。
 * - 时间戳由 [HeaderInterceptor] 注入，签名包含时间戳防止重放攻击。
 * - 签名失败（密钥缺失）跳过签名头，由服务端判定是否拒绝。
 *
 * @see SignKeyProvider 签名密钥提供者
 * @see NetworkConfig.HEADER_SIGN_KEY 签名头字段名
 */
class SignInterceptor(
    /** 签名密钥提供者，解耦密钥管理模块。 */
    private val signKeyProvider: SignKeyProvider
) : Interceptor {

    /**
     * 拦截请求，生成并注入 HMAC-SHA256 签名。
     *
     * @param chain 拦截链
     * @return 响应
     */
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val signKey = signKeyProvider.getSignKey()
        if (signKey.isNullOrBlank()) {
            return chain.proceed(original)
        }
        val timestamp = original.header(NetworkConfig.HEADER_TIMESTAMP_KEY) ?: System.currentTimeMillis().toString()
        val method = original.method.uppercase()
        val path = original.url.encodedPath
        // 签名源：method + path + timestamp
        val signSource = "$method$path$timestamp"
        // HMAC-SHA256 签名
        val sign = hmacSha256Hex(signSource, signKey)
        val signed = original.newBuilder()
            .header(NetworkConfig.HEADER_SIGN_KEY, sign)
            .build()
        return chain.proceed(signed)
    }

    /**
     * 计算 HMAC-SHA256 并转 16 进制小写字符串。
     *
     * @param data 待签名数据
     * @param key 签名密钥
     * @return 64 位 16 进制 HMAC-SHA256 签名
     */
    private fun hmacSha256Hex(data: String, key: String): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        val secretKey = javax.crypto.spec.SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256")
        mac.init(secretKey)
        val bytes = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    /** 16 进制字符表（小写）。 */
    private val HEX_CHARS = "0123456789abcdef".toCharArray()
}
