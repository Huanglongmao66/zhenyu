package com.zhenyu.video.core.model

/**
 * UI 状态密封类。
 *
 * 统一封装页面/控件的加载状态，替代零散的 Boolean 变量标记。
 * View 层根据不同状态渲染对应的加载动画、错误页、空数据页。
 *
 * 使用方式：
 * ```
 * // ViewModel 中
 * private val _uiState = MutableStateFlow<UiState<VideoList>>(UiState.Loading)
 * val uiState: StateFlow<UiState<VideoList>> = _uiState
 *
 * // View 层（Activity/Fragment）
 * repeatOnLifecycle(Lifecycle.State.STARTED) {
 *     viewModel.uiState.collect { state ->
 *         when (state) {
 *             is UiState.Loading -> showLoading()
 *             is UiState.Success -> showContent(state.data)
 *             is UiState.Error -> showError(state.code, state.msg)
 *             is UiState.Empty -> showEmpty()
 *         }
 *     }
 * }
 * ```
 *
 * @param T 成功状态携带的数据类型
 */
sealed class UiState<out T> {

    /**
     * 加载中状态。
     *
     * View 层应展示加载动画（如环形旋转进度条）。
     */
    data object Loading : UiState<Nothing>()

    /**
     * 加载成功状态。
     *
     * @param data 业务数据
     */
    data class Success<T>(val data: T) : UiState<T>()

    /**
     * 加载失败状态。
     *
     * @param code 错误码（统一错误码，便于排查与统计）
     * @param msg 用户可见的错误提示文案
     */
    data class Error(val code: Int, val msg: String) : UiState<Nothing>()

    /**
     * 空数据状态。
     *
     * View 层应展示空状态插画与文案。
     */
    data object Empty : UiState<Nothing>()
}
