package com.zhenyu.video.core.network

import com.zhenyu.video.core.model.UiState

/**
 * 网络请求结果密封类。
 *
 * Repository 层统一返回 [ApiResult]，由调用方（ViewModel）转换为 [UiState] 渲染到 View 层。
 * 与 [UiState] 的区别：[ApiResult] 描述网络/数据层结果，[UiState] 描述 UI 层状态。
 *
 * 使用方式：
 * ```
 * // Repository 中
 * suspend fun loadVideo(id: String): ApiResult<Video> {
 *     return try {
 *         val resp = api.fetchVideo(id)
 *         ApiResult.Success(resp.toModel())
 *     } catch (e: IOException) {
 *         ApiResult.Error(NetworkError.Timeout)
 *     }
 * }
 *
 * // ViewModel 中
 * fun load() {
 *     viewModelScope.launch {
 *         _uiState.value = UiState.Loading
 *         when (val result = repository.loadVideo(id)) {
 *             is ApiResult.Success -> _uiState.value = UiState.Success(result.data)
 *             is ApiResult.Error -> _uiState.value = UiState.Error(result.error.code, result.error.msg)
 *         }
 *     }
 * }
 * ```
 *
 * @param T 成功状态携带的数据类型
 * @see UiState UI 状态密封类
 */
sealed class ApiResult<out T> {

    /**
     * 请求成功。
     *
     * @param data 业务数据
     */
    data class Success<T>(val data: T) : ApiResult<T>()

    /**
     * 请求失败。
     *
     * @param error 统一错误码与提示
     */
    data class Error(val error: NetworkError) : ApiResult<Nothing>()

    // TODO(T1-4): 接入 BaseRepository 统一异常映射，禁止业务代码裸 catch
}

/**
 * 网络错误统一枚举。
 *
 * 全局统一错误码，便于排查、统计、国际化文案。
 *
 * @property code 错误码（整数，按区间分类：1xxx 网络、2xx HTTP、3xx 业务）
 * @property msg 用户可见提示文案
 */
sealed class NetworkError(val code: Int, val msg: String) {
    /** 无网络连接。 */
    data object NoNetwork : NetworkError(1001, "无网络连接")

    /** 请求超时。 */
    data object Timeout : NetworkError(1002, "网络请求超时")

    /** 弱网。 */
    data object WeakNetwork : NetworkError(1003, "网络较差")

    /** HTTP 4xx 客户端错误。 */
    data class ClientError(val httpCode: Int) : NetworkError(httpCode, "请求错误（$httpCode）")

    /** HTTP 5xx 服务端错误。 */
    data class ServerError(val httpCode: Int) : NetworkError(httpCode, "服务器异常（$httpCode）")

    /** 响应解析失败。 */
    data object ParseError : NetworkError(3001, "数据解析失败")

    /** 请求被取消（页面销毁等）。 */
    data object Cancelled : NetworkError(3002, "请求已取消")

    /** 未知错误。 */
    data class Unknown(val throwable: Throwable) : NetworkError(9999, "未知错误")
}
