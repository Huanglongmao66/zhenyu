package com.zhenyu.video.core.base

import com.zhenyu.video.core.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ViewModel 基类（阶段 1 实现入口）。
 *
 * 封装通用状态管理、错误统一处理、协程作用域。
 * 所有业务 ViewModel 必须继承本类，禁止直接使用 `androidx.lifecycle.ViewModel`。
 *
 * 职责：
 * - 托管 UI 状态（[UiState]）通过 [StateFlow] 暴露给 View 层。
 * - 在 `viewModelScope` 中调度协程，禁止在 ViewModel 中创建全局协程。
 * - 不持有 View 引用、不操作控件、不处理 UI。
 * - 错误统一映射为 [UiState.Error]，禁止抛异常到 View 层。
 *
 * 使用方式：
 * ```
 * class HomeViewModel : BaseViewModel<HomeUiState>() {
 *     fun loadFeed() {
 *         launch {
 *             _uiState.value = UiState.Loading
 *             when (val result = repository.loadFeed()) {
 *                 is ApiResult.Success -> _uiState.value = UiState.Success(result.data)
 *                 is ApiResult.Error -> _uiState.value = UiState.Error(result.error.code, result.error.msg)
 *             }
 *         }
 *     }
 * }
 * ```
 *
 * @param T UI 状态携带的数据类型
 * @see UiState UI 状态密封类
 */
abstract class BaseViewModel<T> {

    /** UI 状态初始值，子类覆盖以提供具体初始状态。 */
    protected abstract val initialState: UiState<T>

    /** 可变 UI 状态，子类可写。 */
    protected val _uiState: MutableStateFlow<UiState<T>> by lazy { MutableStateFlow(initialState) }

    /** 只读 UI 状态，View 层订阅。 */
    val uiState: StateFlow<UiState<T>> get() = _uiState.asStateFlow()

    // TODO(T1-3): 接入 androidx.lifecycle.ViewModel + viewModelScope（Android 端）
    // TODO(T1-3): 实现 launch/CGLaunch 统一协程错误处理
    // TODO(T1-3): 实现统一异常 → UiState.Error 映射
}
