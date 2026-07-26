package com.zhenyu.video.data.repository

import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.core.network.NetworkError
import com.zhenyu.video.data.model.ApiResponse
import com.zhenyu.video.network.HttpClient
import com.zhenyu.video.network.NetworkConfig
import com.zhenyu.video.network.NetworkException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder

/**
 * Repository 基类。
 *
 * 封装 OkHttp 请求执行、JSON 解析、统一异常映射，
 * 子类只需声明接口路径与请求方式，禁止业务代码裸 `catch IOException`。
 *
 * 职责：
 * - 执行 HTTP 请求（[HttpClient.apiClient]）。
 * - JSON 反序列化为业务模型（[kotlinx.serialization.json.Json]）。
 * - 统一异常映射为 [ApiResult.Error]（[NetworkError]）。
 *
 * 使用方式：
 * ```
 * class VideoRepository : BaseRepository() {
 *     suspend fun fetchVideo(id: String): ApiResult<Video> = apiGet("video/$id")
 * }
 * ```
 *
 * @see ApiResult 请求结果密封类
 * @see NetworkError 统一错误枚举
 */
abstract class BaseRepository {

    /** JSON 解析器（宽容模式，忽略未知字段）。 */
    protected val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    /** OkHttp 客户端（普通接口，超时 15s）。 */
    protected val client get() = HttpClient.apiClient

    /**
     * 执行 GET 请求并解析响应。
     *
     * @param T 业务数据类型
     * @param path 接口路径（相对 [NetworkConfig.BASE_URL]，如 `"video/list"`）
     * @param query 查询参数（可空）
     * @return [ApiResult] 包装的响应
     */
    protected suspend inline fun <reified T> apiGet(
        path: String,
        query: Map<String, String>? = null
    ): ApiResult<T> {
        val request = buildGetRequest(path, query)
        return execute(request) { resp -> parseBody<T>(resp) }
    }

    /**
     * 执行 POST 请求并解析响应。
     *
     * @param T 业务数据类型
     * @param path 接口路径
     * @param bodyJson 请求体 JSON 字符串（默认空对象）
     * @return [ApiResult] 包装的响应
     */
    protected suspend inline fun <reified T> apiPost(
        path: String,
        bodyJson: String = "{}"
    ): ApiResult<T> {
        val request = buildPostRequest(path, bodyJson)
        return execute(request) { resp -> parseBody<T>(resp) }
    }

    /**
     * 执行请求并统一异常映射。
     *
     * @param T 业务数据类型
     * @param request OkHttp 请求
     * @param parser 响应解析器
     * @return [ApiResult] 包装的响应
     */
    protected suspend inline fun <T> execute(
        request: Request,
        crossinline parser: (Response) -> T
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(mapHttpError(resp.code))
                }
                ApiResult.Success(parser(resp))
            }
        } catch (e: NetworkException) {
            ApiResult.Error(e.error)
        } catch (e: IOException) {
            ApiResult.Error(NetworkError.Unknown(e))
        } catch (e: BusinessException) {
            ApiResult.Error(NetworkError.Unknown(e))
        } catch (e: Throwable) {
            ApiResult.Error(NetworkError.ParseError)
        }
    }

    /**
     * 解析响应 body 为业务模型。
     *
     * @param T 业务数据类型
     * @param resp OkHttp 响应
     * @return 业务数据
     * @throws BusinessException 业务码非 0
     */
    protected inline fun <reified T> parseBody(resp: Response): T {
        val bodyStr = resp.body?.string().orEmpty()
        val apiResp = json.decodeFromString(ApiResponse.serializer(serializer<T>()), bodyStr)
        if (apiResp.code != 0) {
            throw BusinessException(apiResp.code, apiResp.msg)
        }
        return apiResp.data ?: throw BusinessException(apiResp.code, "数据为空")
    }

    /**
     * 构建 GET 请求。
     *
     * @param path 接口路径
     * @param query 查询参数
     * @return OkHttp 请求
     */
    protected fun buildGetRequest(path: String, query: Map<String, String>?): Request {
        val urlBuilder = StringBuilder(NetworkConfig.BASE_URL).append(path.trimStart('/'))
        if (!query.isNullOrEmpty()) {
            urlBuilder.append('?')
            query.entries.joinTo(urlBuilder, "&") { (k, v) ->
                "${urlEncode(k)}=${urlEncode(v)}"
            }
        }
        return Request.Builder().url(urlBuilder.toString()).get().build()
    }

    /**
     * 构建 POST 请求（JSON body）。
     *
     * @param path 接口路径
     * @param bodyJson 请求体 JSON 字符串
     * @return OkHttp 请求
     */
    protected fun buildPostRequest(path: String, bodyJson: String): Request {
        val url = NetworkConfig.BASE_URL + path.trimStart('/')
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = bodyJson.toRequestBody(mediaType)
        return Request.Builder().url(url).post(body).build()
    }

    /**
     * HTTP 状态码映射为 [NetworkError]。
     *
     * @param httpCode HTTP 状态码
     * @return [NetworkError]
     */
    protected fun mapHttpError(httpCode: Int): NetworkError {
        return when (httpCode) {
            in 400..499 -> NetworkError.ClientError(httpCode)
            in 500..599 -> NetworkError.ServerError(httpCode)
            else -> NetworkError.Unknown(RuntimeException("HTTP $httpCode"))
        }
    }

    /** URL 编码工具方法。 */
    protected fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}

/**
 * 业务异常（服务端业务码非 0）。
 *
 * @property code 业务错误码
 * @property msg 错误提示
 */
class BusinessException(val code: Int, val msg: String) : RuntimeException(msg)
