package com.zhenyu.video.core.base

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.core.network.NetworkError
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel 基类。
 *
 * 封装 [viewModelScope] 协程启动、统一异常处理、[UiState] 推送，
 * 子类通过 [launchWith] 启动协程，禁止子类直接使用 `viewModelScope.launch`。
 *
 * 职责：
 * - 提供 [launchWith] 启动协程，自动捕获异常并推送 [UiState.Error]。
 * - 提供 [ApiResult] 转 [UiState] 的工具方法 [toUiState]。
 * - 统一异常处理，禁止子类裸 `try/catch`。
 *
 * 使用方式：
 * ```
 * class HomeViewModel : BaseViewModel() {
 *     private val _uiState = MutableStateFlow<UiState<List<Video>>>(UiState.Loading)
 *     val uiState: StateFlow<UiState<List<Video>>> = _uiState.asStateFlow()
 *
 *     fun load() = launchWith {
 *         _uiState.value = UiState.Loading
 *         _uiState.value = toUiState(repository.fetchHomeFeed())
 *     }
 * }
 * ```
 *
 * @see UiState UI 状态密封类
 * @see ApiResult 网络请求结果
 */
abstract class BaseViewModel : ViewModel() {

    /** 全局异常处理器，捕获未处理异常并推送错误。 */
    protected val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        onError(throwable)
    }

    /**
     * 启动协程，自动接入异常处理器。
     *
     * @param block 协程体
     */
    protected fun launchWith(block: suspend () -> Unit) {
        viewModelScope.launch(exceptionHandler) {
            try {
                block()
            } catch (e: Throwable) {
                onError(e)
            }
        }
    }

    /**
     * 统一异常处理入口，子类可覆盖扩展（如推送错误状态到对应 UiState）。
     *
     * @param throwable 异常
     */
    protected open fun onError(throwable: Throwable) {
        // 默认仅打印，子类按需覆盖
        throwable.printStackTrace()
    }

    /**
     * 将 [ApiResult] 转换为 [UiState]。
     *
     * @param T 业务数据类型
     * @param result 网络请求结果
     * @return UI 状态
     */
    protected fun <T> toUiState(result: ApiResult<T>): UiState<T> {
        return when (result) {
            is ApiResult.Success -> {
                if (isEmptyData(result.data)) UiState.Empty else UiState.Success(result.data)
            }
            is ApiResult.Error -> UiState.Error(result.error.code, result.error.msg)
        }
    }

    /**
     * 判断业务数据是否为空（子类可覆盖，如空列表判定）。
     *
     * @param data 业务数据
     * @return true=空数据
     */
    protected open fun <T> isEmptyData(data: T): Boolean {
        return when (data) {
            is Collection<*> -> data.isEmpty()
            is Array<*> -> data.isEmpty()
            is Map<*, *> -> data.isEmpty()
            else -> false
        }
    }
}
