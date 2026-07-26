package com.zhenyu.video.core.base

import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.core.network.NetworkError

/**
 * Repository 基类（阶段 1 实现入口）。
 *
 * 统一封装网络/缓存/本地数据访问，是 View/ViewModel 的唯一数据源。
 * 所有业务 Repository 必须继承本类，禁止 View/ViewModel 直接调用网络或文件读写。
 *
 * 职责：
 * - 统一异常映射：捕获网络/解析异常，转换为 [ApiResult.Error] + [NetworkError]。
 * - 缓存策略：网络优先 / 缓存优先 / 仅缓存，子类按需选择。
 * - 生命周期绑定：所有请求绑定调用方协程作用域，页面销毁自动取消。
 *
 * 强制规范：
 * - View / ViewModel **禁止**直接调用 OkHttp / Ktor / 文件读写。
 * - 业务代码**禁止**裸 `try/catch`，统一走 [safeApiCall]。
 * - 所有请求在 `Dispatchers.IO` 执行，禁止主线程调用。
 *
 * 使用方式：
 * ```
 * class VideoRepository : BaseRepository() {
 *     suspend fun loadVideo(id: String): ApiResult<Video> = safeApiCall {
 *         api.fetchVideo(id).toModel()
 *     }
 * }
 * ```
 *
 * @see ApiResult 网络结果密封类
 * @see NetworkError 网络错误统一枚举
 */
abstract class BaseRepository {

    /**
     * 统一异常映射入口。
     *
     * 步骤1：在 `Dispatchers.IO` 中执行 [block]。
     * 步骤2：捕获 IOException → [NetworkError.Timeout] / [NetworkError.NoNetwork]。
     * 步骤3：捕获 HttpException → [NetworkError.ClientError] / [NetworkError.ServerError]。
     * 步骤4：捕获 SerializationException → [NetworkError.ParseError]。
     * 步骤5：捕获 CancellationException → 原样抛出，禁止吞掉协程取消。
     * 步骤6：其他异常 → [NetworkError.Unknown]。
     *
     * @param block 业务请求块，返回业务数据
     * @return [ApiResult.Success] 或 [ApiResult.Error]
     */
    protected suspend fun <T> safeApiCall(block: suspend () -> T): ApiResult<T> {
        // TODO(T1-4): 接入 OkHttp 异常分类与统一映射
        return try {
            ApiResult.Success(block())
        } catch (e: Throwable) {
            // 避坑：CancellationException 必须原样抛出，禁止吞掉协程取消信号
            if (e is kotlinx.coroutines.CancellationException) throw e
            ApiResult.Error(NetworkError.Unknown(e))
        }
    }
}
