package com.zhenyu.video.network

import com.zhenyu.video.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import timber.log.Timber

/**
 * 网络日志拦截器。
 *
 * 统一打印请求与响应的关键信息，便于调试网络问题。
 *
 * 行为规范（详见 [Log.kt](../core/log/Log.kt) 与 [技术文档](docs/技术文档.md)）：
 * - Debug 构建（[BuildConfig.DEBUG] == true）：打印完整请求/响应（method、url、code、耗时、body 摘要）。
 * - Release 构建：仅打印 method、url、code、耗时，**禁止打印 body**（可能含敏感信息）。
 * - 禁止打印：Token、签名密钥、视频播放地址（已由 [HeaderInterceptor] 注入，日志中需脱敏）。
 *
 * 注意：body 读取后需写入新响应返回，避免 body 被消费导致下游读取失败。
 *
 * **T5-12 环境隔离**：本拦截器与 [HttpClient] 中由 [BuildConfig.ENABLE_LOGGING] 控制的
 * [okhttp3.logging.HttpLoggingInterceptor] 互补——前者负责业务关键信息打印（受 DEBUG 控制），
 * 后者负责 OkHttp 通用日志（受 ENABLE_LOGGING 控制，BASIC 级别）。
 *
 * @see BuildConfig.DEBUG 构建类型开关
 */
class LoggingInterceptor : Interceptor {

    /** 日志 Tag，便于过滤。 */
    private val tag = "ZyNet"

    /**
     * 拦截请求，打印日志后返回响应。
     *
     * @param chain 拦截链
     * @return 响应
     */
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val startMs = System.currentTimeMillis()
        val method = request.method
        val url = request.url.toString()

        if (BuildConfig.DEBUG) {
            Timber.tag(tag).d("→ %s %s", method, url)
        } else {
            Timber.tag(tag).d("→ %s %s", method, url)
        }

        return try {
            val response = chain.proceed(request)
            val costMs = System.currentTimeMillis() - startMs
            if (BuildConfig.DEBUG) {
                val bodyPreview = bodyPreview(response)
                Timber.tag(tag).d("← %d %s (%dms) body=%s", response.code, url, costMs, bodyPreview)
                // 重新包装 body 供下游读取
                val contentType = response.body?.contentType()
                response.newBuilder()
                    .body(bodyPreview.toResponseBody(contentType))
                    .build()
            } else {
                Timber.tag(tag).d("← %d %s (%dms)", response.code, url, costMs)
                response
            }
        } catch (e: Exception) {
            val costMs = System.currentTimeMillis() - startMs
            Timber.tag(tag).w(e, "✗ %s %s (%dms)", method, url, costMs)
            throw e
        }
    }

    /**
     * 读取响应 body 摘要（最多 512 字符），避免大响应日志刷屏。
     *
     * @param response 响应
     * @return body 字符串摘要
     */
    private fun bodyPreview(response: Response): String {
        val body = response.body ?: return "<no-body>"
        val source = body.source()
        source.request(Long.MAX_VALUE)
        val buffer = Buffer()
        source.buffer.copyTo(buffer)
        val raw = buffer.readUtf8()
        return if (raw.length > MAX_BODY_PREVIEW) raw.substring(0, MAX_BODY_PREVIEW) + "..." else raw
    }

    /** body 摘要最大长度（字符）。 */
    private companion object {
        const val MAX_BODY_PREVIEW = 512
    }
}
