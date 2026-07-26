package com.zhenyu.video.feature.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.zhenyu.video.core.base.BaseFragment
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.databinding.FragmentHomeBinding
import com.zhenyu.video.ui.widget.StateView
import kotlinx.coroutines.launch

/**
 * 首页 Fragment — 短视频 Feed（阶段 1 临时列表版）。
 *
 * 阶段 1：使用 [androidx.recyclerview.widget.RecyclerView] 单列列表 + [SwipeRefreshLayout] 下拉刷新，
 * 验证完整 MVVM 数据流（Repository → [HomeViewModel] → [UiState] → View）。
 *
 * 阶段 3：将替换为 [androidx.viewpager2.widget.ViewPager2] 竖直短视频沉浸式 Feed
 *（见 [开发任务规划](docs/开发任务规划.md) T2-13 / T3-1），包括：
 * - 3 实例 ExoPlayer 播放器池、首帧极速、无缝切换
 * - 单击暂停/双击点赞/上下翻页/左右侧滑弹窗
 * - 右侧功能栏（头像/关注/点赞/评论/收藏/分享）+ 底部文案区
 *
 * 数据绑定：
 * - [HomeViewModel.uiState]：整体列表状态（Loading/Success/Error/Empty）。
 * - [HomeViewModel.isRefreshing]：下拉刷新标记。
 * - [HomeViewModel.isLoadingMore]：上拉加载更多标记。
 * - [HomeViewModel.hasMore]：是否还有更多分页。
 *
 * @see HomeViewModel 首页 ViewModel
 * @see VideoListAdapter 视频列表 Adapter
 * @see StateView 状态页控制器
 */
class HomeFragment : BaseFragment<FragmentHomeBinding>() {

    /** 首页 ViewModel（委托 [viewModels] 创建）。 */
    private val viewModel: HomeViewModel by viewModels()

    /** 视频列表 Adapter。 */
    private val adapter = VideoListAdapter()

    /** 状态页控制器。 */
    private lateinit var stateView: StateView

    /**
     * 提供 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @param container 父容器
     * @return [FragmentHomeBinding] 实例
     */
    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): FragmentHomeBinding {
        return FragmentHomeBinding.inflate(inflater, container, false)
    }

    /**
     * View 创建完成，初始化列表、状态页、下拉刷新、ViewModel 订阅。
     *
     * @param view 根视图
     * @param savedInstanceState 保存的状态
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initRecyclerView()
        initStateView()
        initRefresh()
        observeViewModel()

        // 首次加载数据
        viewModel.load()
    }

    /**
     * 初始化 RecyclerView + Adapter + 滚动监听（上拉加载更多）。
     */
    private fun initRecyclerView() {
        binding.rvHomeList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHomeList.adapter = adapter
        // 滚动到底部自动加载更多
        binding.rvHomeList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                val lm = rv.layoutManager as? LinearLayoutManager ?: return
                val lastVisible = lm.findLastVisibleItemPosition()
                val total = lm.itemCount
                if (lastVisible >= total - 3 && dy > 0) {
                    viewModel.loadMore()
                }
            }
        })
        adapter.onItemClick = { video ->
            // T2-11：跳转到长视频播放页，传递视频 ID 供 PlayerActivity 拉取详情
            startActivity(
                com.zhenyu.video.feature.player.PlayerActivity.intent(requireContext(), video.id)
            )
        }
    }

    /**
     * 初始化状态页控制器。
     */
    private fun initStateView() {
        stateView = StateView(binding.flHomeStateContainer)
    }

    /**
     * 初始化下拉刷新。
     */
    private fun initRefresh() {
        binding.srlHomeRefresh.setOnRefreshListener { viewModel.refresh() }
        // 配置刷新圈颜色（主色）
        binding.srlHomeRefresh.setColorSchemeResources(com.zhenyu.video.R.color.color_primary)
    }

    /**
     * 订阅 ViewModel 状态，渲染 UI。
     *
     * 使用 [repeatOnLifecycle] 确保仅在 STARTED 状态收集，避免后台浪费资源。
     */
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderUiState(it) } }
                launch { viewModel.isRefreshing.collect { binding.srlHomeRefresh.isRefreshing = it } }
            }
        }
    }

    /**
     * 渲染 UI 状态。
     *
     * @param state UI 状态
     */
    private fun renderUiState(state: UiState<List<com.zhenyu.video.data.model.Video>>) {
        when (state) {
            is UiState.Loading -> stateView.showLoading()
            is UiState.Success -> {
                stateView.showContent()
                adapter.submitList(state.data)
            }
            is UiState.Error -> stateView.showError(state.msg) { viewModel.load() }
            is UiState.Empty -> stateView.showEmpty()
        }
    }
}
