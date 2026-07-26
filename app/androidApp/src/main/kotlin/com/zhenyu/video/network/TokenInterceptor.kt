package com.zhenyu.video.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * 鉴权 Token 拦截器。
 *
 * 为需要鉴权的请求注入 Token（[NetworkConfig.HEADER_TOKEN_KEY]）。
 * 通过 [TokenProvider] 解耦账户模块，避免网络层直接依赖账户实现。
 *
 * 行为：
 * - Token 为 null（未登录）：跳过 Token 头，由服务端判定是否允许匿名访问。
 * - Token 非空：注入 `Authorization: <token>` 头。
 *
 * 注意：401 Token 过期刷新逻辑由 [ErrorInterceptor] 统一处理，避免重复刷新。
 *
 * @see TokenProvider Token 提供者
 */
class TokenInterceptor(
    /** Token 提供者，解耦账户模块。 */
    private val tokenProvider: TokenProvider
) : Interceptor {

    /**
     * 拦截请求，按需注入 Token 头。
     *
     * @param chain 拦截链
     * @return 响应
     */
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenProvider.getToken()
        val request = if (token.isNullOrBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header(NetworkConfig.HEADER_TOKEN_KEY, token)
                .build()
        }
        return chain.proceed(request)
    }
}
