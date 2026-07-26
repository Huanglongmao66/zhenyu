package com.zhenyu.video.feature.discover

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.zhenyu.video.core.base.BaseFragment
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.data.model.Category
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.databinding.FragmentDiscoverBinding
import com.zhenyu.video.feature.home.VideoListAdapter
import com.zhenyu.video.ui.widget.StateView
import kotlinx.coroutines.launch

/**
 * 发现页 Fragment。
 *
 * 结构（从上至下）：
 * 1. 顶部搜索栏（点击跳转找片页）
 * 2. Banner 轮播占位（阶段 2 骨架，后续细化）
 * 3. 分类 Tab（[TabLayout]，横向滚动，8 个分类）
 * 4. 视频 Grid 双列卡片列表（[RecyclerView] + [GridLayoutManager] 2 列）
 *
 * 数据绑定：
 * - [DiscoverViewModel.categoriesState]：分类列表状态。
 * - [DiscoverViewModel.videoListState]：当前分类的视频列表状态。
 * - [DiscoverViewModel.currentCategoryId]：当前选中分类 ID。
 * - [DiscoverViewModel.isLoadingMore]：加载更多中标记。
 * - [DiscoverViewModel.hasMore]：是否还有更多分页。
 *
 * @see DiscoverViewModel 发现页 ViewModel
 * @see VideoListAdapter 视频列表 Adapter
 * @see StateView 状态页控制器
 */
class DiscoverFragment : BaseFragment<FragmentDiscoverBinding>() {

    /** 发现页 ViewModel（委托 [viewModels] 创建）。 */
    private val viewModel: DiscoverViewModel by viewModels()

    /** 视频列表 Adapter（双列 Grid 复用首页 Adapter）。 */
    private val adapter = VideoListAdapter()

    /** 状态页控制器。 */
    private lateinit var stateView: StateView

    /**
     * 提供 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @param container 父容器
     * @return [FragmentDiscoverBinding] 实例
     */
    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): FragmentDiscoverBinding {
        return FragmentDiscoverBinding.inflate(inflater, container, false)
    }

    /**
     * View 创建完成，初始化 TabLayout、RecyclerView、状态页、ViewModel 订阅。
     *
     * @param view 根视图
     * @param savedInstanceState 保存的状态
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initTabLayout()
        initRecyclerView()
        initStateView()
        observeViewModel()

        // 首次加载数据
        viewModel.load()
    }

    /**
     * 初始化分类 TabLayout。
     *
     * 设置 Tab 选中监听，切换分类时通知 ViewModel 加载对应视频列表。
     */
    private fun initTabLayout() {
        binding.tlDiscoverCategory.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                val categoryId = tab.tag as? String ?: return
                viewModel.selectCategory(categoryId)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit

            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    /**
     * 初始化 RecyclerView + GridLayoutManager + Adapter + 滚动监听（上拉加载更多）。
     *
     * 使用 2 列 Grid 布局，视频卡片复用 [VideoListAdapter]。
     */
    private fun initRecyclerView() {
        val gridLayoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvDiscoverGrid.layoutManager = gridLayoutManager
        binding.rvDiscoverGrid.adapter = adapter

        // 滚动到底部自动加载更多
        binding.rvDiscoverGrid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                val lm = rv.layoutManager as? GridLayoutManager ?: return
                val lastVisible = lm.findLastVisibleItemPosition()
                val total = lm.itemCount
                if (lastVisible >= total - 3 && dy > 0) {
                    viewModel.loadMore()
                }
            }
        })

        // 点击跳转到播放页
        adapter.onItemClick = { video ->
            startActivity(
                com.zhenyu.video.feature.player.PlayerActivity.intent(requireContext(), video.id)
            )
        }
    }

    /**
     * 初始化状态页控制器。
     */
    private fun initStateView() {
        stateView = StateView(binding.flDiscoverStateContainer)
    }

    /**
     * 订阅 ViewModel 状态，渲染 UI。
     *
     * 使用 [repeatOnLifecycle] 确保仅在 STARTED 状态收集，避免后台浪费资源。
     */
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.categoriesState.collect { renderCategories(it) } }
                launch { viewModel.videoListState.collect { renderVideoList(it) } }
            }
        }
    }

    /**
     * 渲染分类列表状态到 TabLayout。
     *
     * @param state 分类列表状态
     */
    private fun renderCategories(state: UiState<List<Category>>) {
        when (state) {
            is UiState.Success -> {
                binding.tlDiscoverCategory.removeAllTabs()
                state.data.forEach { category ->
                    val tab = binding.tlDiscoverCategory.newTab()
                    tab.text = category.name
                    tab.tag = category.id
                    binding.tlDiscoverCategory.addTab(tab)
                }
                // 默认选中当前分类
                val currentId = viewModel.currentCategoryId.value
                val tabIndex = state.data.indexOfFirst { it.id == currentId }
                if (tabIndex >= 0) {
                    binding.tlDiscoverCategory.getTabAt(tabIndex)?.select()
                }
            }
            else -> {
                // 分类加载失败或空，不展示 Tab（保留空白）
            }
        }
    }

    /**
     * 渲染视频列表 UI 状态。
     *
     * @param state 视频列表状态
     */
    private fun renderVideoList(state: UiState<List<Video>>) {
        when (state) {
            is UiState.Loading -> stateView.showLoading()
            is UiState.Success -> {
                stateView.showContent()
                adapter.submitList(state.data)
            }
            is UiState.Error -> stateView.showError(state.msg) { viewModel.refresh() }
            is UiState.Empty -> stateView.showEmpty()
        }
    }
}
