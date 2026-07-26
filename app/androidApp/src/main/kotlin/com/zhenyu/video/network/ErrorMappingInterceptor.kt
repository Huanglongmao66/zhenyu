package com.zhenyu.video.network

import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.core.network.NetworkError
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 网络异常映射拦截器。
 *
 * 将底层 [IOException] 统一映射为 [NetworkError]，业务层只需捕获 [ApiResult.Error]，
 * 禁止业务代码裸 catch `IOException`。
 *
 * 异常映射规则：
 * - [UnknownHostException] → [NetworkError.NoNetwork]（DNS 解析失败，视为无网）
 * - [SocketTimeoutException] → [NetworkError.Timeout]（连接/读取超时）
 * - 其他 [IOException] → [NetworkError.Unknown]
 *
 * 注意：HTTP 状态码错误（4xx/5xx）不在此处理，由 [BaseRepository] 根据 [Response.code] 映射。
 * 本拦截器仅处理"请求未到达服务端"或"连接异常"的网络层错误。
 *
 * @see NetworkError 统一错误枚举
 * @see ApiResult 网络请求结果
 */
class ErrorMappingInterceptor : Interceptor {

    /**
     * 拦截请求，将 [IOException] 包装为 [NetworkException] 便于上层统一处理。
     *
     * @param chain 拦截链
     * @return 响应
     * @throws NetworkException 网络层异常（含 [NetworkError]）
     */
    override fun intercept(chain: Interceptor.Chain): Response {
        return try {
            chain.proceed(chain.request())
        } catch (e: UnknownHostException) {
            throw NetworkException(NetworkError.NoNetwork, e)
        } catch (e: SocketTimeoutException) {
            throw NetworkException(NetworkError.Timeout, e)
        } catch (e: IOException) {
            throw NetworkException(NetworkError.Unknown(e), e)
        }
    }
}

/**
 * 网络层统一异常。
 *
 * 携带 [NetworkError] 枚举，业务层捕获本异常后转换为 [ApiResult.Error]。
 *
 * @property error 统一错误码与提示
 * @see ErrorMappingInterceptor
 */
class NetworkException(
    val error: NetworkError,
    cause: Throwable? = null
) : IOException(error.msg, cause)
