package com.zhenyu.video.ui.widget

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.zhenyu.video.R
import com.zhenyu.video.ui.anim.AnimRegistry

/**
 * 通用状态页控制器。
 *
 * 封装加载中 / 错误 / 空数据 / 内容四种状态的视图切换，
 * 页面通过 [showLoading] / [showError] / [showEmpty] / [showContent] 控制。
 *
 * **T5-1 增强**：状态切换接入 [AnimRegistry] 统一动画时长。
 * - 首次显示：淡入（250ms 减速插值）。
 * - 切换到内容：淡出（200ms 加速插值）后从容器移除。
 * - 状态间切换（loading→error→empty）：保留视图，仅切换子控件显隐，避免重复动画干扰。
 *
 * 使用方式：
 * ```
 * class HomeFragment : BaseFragment<FragmentHomeBinding>() {
 *     private lateinit var stateView: StateView
 *     override fun onViewCreated(...) {
 *         stateView = StateView(binding.flStateContainer)
 *     }
 *     fun render(state: UiState<List<Video>>) {
 *         when (state) {
 *             is UiState.Loading -> stateView.showLoading()
 *             is UiState.Success -> { stateView.showContent(); adapter.submitList(state.data) }
 *             is UiState.Error -> stateView.showError(state.msg) { viewModel.load() }
 *             is UiState.Empty -> stateView.showEmpty()
 *         }
 *     }
 * }
 * ```
 *
 * @param container 状态页宿主容器（FrameLayout），状态页将填充该容器
 */
class StateView(private val container: ViewGroup) {

    /** 状态页根视图。 */
    private val rootView: View = LayoutInflater.from(container.context)
        .inflate(R.layout.layout_state_view, container, false)

    /** 加载中视图（[LoadingView] 自定义环形旋转 + 呼吸动画，T5-1）。 */
    private val loadingBar: View = rootView.findViewById<View>(R.id.pb_state_loading)

    /** 状态文案。 */
    private val msgText: TextView = rootView.findViewById(R.id.tv_state_msg)

    /** 重试按钮。 */
    private val retryBtn: TextView = rootView.findViewById(R.id.btn_state_retry)

    /** 当前状态页是否已添加到容器。 */
    private var isAttached: Boolean = false

    /** 当前状态（用于状态间切换时跳过重复淡入动画）。 */
    private var currentState: State = State.IDLE

    init {
        retryBtn.setOnClickListener { onRetryListener?.invoke() }
    }

    /** 重试回调（点击重试按钮触发）。 */
    private var onRetryListener: (() -> Unit)? = null

    /**
     * 显示加载中状态。
     *
     * - 首次显示：淡入动画。
     * - 已显示其他状态：仅切换子控件显隐。
     *
     * @param msg 加载提示文案（默认"加载中…"）
     */
    fun showLoading(msg: String = container.context.getString(R.string.player_loading)) {
        attachIfNeeded()
        loadingBar.visibility = View.VISIBLE
        msgText.visibility = View.VISIBLE
        msgText.text = msg
        retryBtn.visibility = View.GONE
        currentState = State.LOADING
    }

    /**
     * 显示错误状态。
     *
     * @param msg 错误文案
     * @param onRetry 重试回调（null 时不显示重试按钮）
     */
    fun showError(msg: String, onRetry: (() -> Unit)? = null) {
        attachIfNeeded()
        loadingBar.visibility = View.GONE
        msgText.visibility = View.VISIBLE
        msgText.text = msg
        onRetryListener = onRetry
        retryBtn.visibility = if (onRetry != null) View.VISIBLE else View.GONE
        currentState = State.ERROR
    }

    /**
     * 显示空数据状态。
     *
     * @param msg 空数据文案（默认"暂无数据"）
     */
    fun showEmpty(msg: String = container.context.getString(R.string.state_empty)) {
        attachIfNeeded()
        loadingBar.visibility = View.GONE
        msgText.visibility = View.VISIBLE
        msgText.text = msg
        retryBtn.visibility = View.GONE
        currentState = State.EMPTY
    }

    /**
     * 隐藏状态页，显示内容。
     *
     * **T5-1**：使用 [AnimRegistry.animateStateOut] 淡出（200ms 加速插值），
     * 动画结束后从容器移除视图，避免残留动画持有引用。
     */
    fun showContent() {
        if (!isAttached) return
        currentState = State.CONTENT
        AnimRegistry.animateStateOut(rootView) {
            container.removeView(rootView)
            isAttached = false
            currentState = State.IDLE
        }
    }

    /**
     * 按需将状态页视图添加到容器，并播放首次淡入动画。
     *
     * - 首次 attach：调用 [AnimRegistry.animateStateIn] 淡入。
     * - 已 attach：直接返回，不重复播放动画。
     */
    private fun attachIfNeeded() {
        if (isAttached) return
        container.addView(rootView)
        isAttached = true
        AnimRegistry.animateStateIn(rootView)
        currentState = State.LOADING
    }

    /**
     * 状态枚举（内部使用，用于区分 attach 后的当前展示状态）。
     */
    private enum class State {
        /** 未添加到容器。 */
        IDLE,

        /** 加载中。 */
        LOADING,

        /** 错误。 */
        ERROR,

        /** 空数据。 */
        EMPTY,

        /** 内容（淡出中或已移除）。 */
        CONTENT
    }
}
