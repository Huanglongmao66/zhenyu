package com.zhenyu.video.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * 公共请求头拦截器。
 *
 * 为所有请求统一注入：User-Agent、平台标识、App 版本号、时间戳。
 * 禁止在业务代码中单独设置这些头，必须由本拦截器统一处理。
 *
 * 注意：Token 与签名由 [TokenInterceptor]、[SignInterceptor] 单独处理，
 * 职责单一，便于单元测试与替换。
 *
 * @see NetworkConfig 全局请求头常量
 */
class HeaderInterceptor : Interceptor {

    /**
     * 拦截请求，注入公共请求头。
     *
     * @param chain 拦截链
     * @return 响应
     */
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("User-Agent", NetworkConfig.HEADER_USER_AGENT)
            .header("X-Platform", NetworkConfig.HEADER_PLATFORM)
            .header("X-App-Version", NetworkConfig.HEADER_APP_VERSION)
            .header(NetworkConfig.HEADER_TIMESTAMP_KEY, System.currentTimeMillis().toString())
            .build()
        return chain.proceed(request)
    }
}
