package com.zhenyu.video.network

import okhttp3.Interceptor
import okhttp3.Response
import java.security.MessageDigest

/**
 * 请求签名拦截器。
 *
 * 为所有请求生成防篡改签名，签名算法：`MD5(method + path + timestamp + signKey)`。
 * 服务端按相同算法校验，确保请求未被中间人篡改。
 *
 * 强制规范：
 * - 签名密钥由 [SignKeyProvider] 提供，**禁止硬编码**。
 * - 时间戳由 [HeaderInterceptor] 注入，签名包含时间戳防止重放攻击。
 * - 签名失败（密钥缺失）跳过签名头，由服务端判定是否拒绝。
 *
 * 阶段 4 将升级为 HMAC-SHA256 + 动态密钥（见 [开发任务规划](docs/开发任务规划.md) T4-6）。
 *
 * @see SignKeyProvider 签名密钥提供者
 * @see NetworkConfig.HEADER_SIGN_KEY 签名头字段名
 */
class SignInterceptor(
    /** 签名密钥提供者，解耦密钥管理模块。 */
    private val signKeyProvider: SignKeyProvider
) : Interceptor {

    /**
     * 拦截请求，生成并注入签名。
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
        val signSource = "$method$path$timestamp$signKey"
        val sign = md5Hex(signSource)
        val signed = original.newBuilder()
            .header(NetworkConfig.HEADER_SIGN_KEY, sign)
            .build()
        return chain.proceed(signed)
    }

    /**
     * 计算 MD5 摘要并转 16 进制小写字符串。
     *
     * @param input 待摘要字符串
     * @return 32 位 16 进制摘要
     */
    private fun md5Hex(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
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
