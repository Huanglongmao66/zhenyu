package com.zhenyu.video.ui.widget

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import com.zhenyu.video.R

/**
 * 通用状态页控制器。
 *
 * 封装加载中 / 错误 / 空数据 / 内容四种状态的视图切换，
 * 页面通过 [showLoading] / [showError] / [showEmpty] / [showContent] 控制。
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

    /** 加载中进度条。 */
    private val loadingBar: ProgressBar = rootView.findViewById(R.id.pb_state_loading)

    /** 状态文案。 */
    private val msgText: TextView = rootView.findViewById(R.id.tv_state_msg)

    /** 重试按钮。 */
    private val retryBtn: TextView = rootView.findViewById(R.id.btn_state_retry)

    /** 当前状态页是否已添加到容器。 */
    private var isAttached: Boolean = false

    init {
        retryBtn.setOnClickListener { onRetryListener?.invoke() }
    }

    /** 重试回调（点击重试按钮触发）。 */
    private var onRetryListener: (() -> Unit)? = null

    /**
     * 显示加载中状态。
     *
     * @param msg 加载提示文案（默认"加载中…"）
     */
    fun showLoading(msg: String = container.context.getString(R.string.player_loading)) {
        attachIfNeeded()
        loadingBar.visibility = View.VISIBLE
        msgText.visibility = View.VISIBLE
        msgText.text = msg
        retryBtn.visibility = View.GONE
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
    }

    /**
     * 隐藏状态页，显示内容。
     *
     * 从容器移除状态页视图，露出底层内容视图。
     */
    fun showContent() {
        if (isAttached) {
            container.removeView(rootView)
            isAttached = false
        }
    }

    /**
     * 按需将状态页视图添加到容器。
     */
    private fun attachIfNeeded() {
        if (!isAttached) {
            container.addView(rootView)
            isAttached = true
        }
    }
}
