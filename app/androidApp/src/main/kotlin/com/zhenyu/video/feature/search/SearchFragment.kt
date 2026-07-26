package com.zhenyu.video.feature.search

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.zhenyu.video.core.base.BaseFragment
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.data.model.Category
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.databinding.FragmentSearchBinding
import com.zhenyu.video.feature.home.VideoListAdapter
import kotlinx.coroutines.launch

/**
 * 找片 Fragment。
 *
 * 结构（从上至下，整体可滚动）：
 * 1. 顶部搜索框（可输入搜索）
 * 2. 热门搜索标签（[com.google.android.material.chip.ChipGroup] 流式布局）
 * 3. 全部分类横向列表（[androidx.recyclerview.widget.RecyclerView] 横向滚动）
 * 4. 猜你喜欢横向列表（[androidx.recyclerview.widget.RecyclerView] 横向滚动）
 *
 * **注意**：严禁竖向 RecyclerView 嵌套横向 RecyclerView，
 * 采用 [androidx.core.widget.NestedScrollView] 承载所有分区，
 * 每个分区使用独立的横向 [androidx.recyclerview.widget.RecyclerView]。
 *
 * 数据绑定：
 * - [SearchViewModel.hotSearchState]：热门搜索词状态。
 * - [SearchViewModel.categoriesState]：分类列表状态。
 * - [SearchViewModel.recommendState]：猜你喜欢视频列表状态。
 *
 * @see SearchViewModel 找片页 ViewModel
 * @see CategoryTagAdapter 分类标签 Adapter
 * @see VideoListAdapter 视频列表 Adapter
 */
class SearchFragment : BaseFragment<FragmentSearchBinding>() {

    /** 找片页 ViewModel（委托 [viewModels] 创建）。 */
    private val viewModel: SearchViewModel by viewModels()

    /** 分类标签 Adapter（横向滚动）。 */
    private val categoryAdapter = CategoryTagAdapter()

    /** 猜你喜欢视频 Adapter（横向滚动，复用首页 Adapter）。 */
    private val recommendAdapter = VideoListAdapter()

    /**
     * 提供 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @param container 父容器
     * @return [FragmentSearchBinding] 实例
     */
    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): FragmentSearchBinding {
        return FragmentSearchBinding.inflate(inflater, container, false)
    }

    /**
     * View 创建完成，初始化搜索框、热门搜索、分类、推荐列表、ViewModel 订阅。
     *
     * @param view 根视图
     * @param savedInstanceState 保存的状态
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initSearchBar()
        initCategoryList()
        initRecommendList()
        observeViewModel()

        // 首次加载数据
        viewModel.load()
    }

    /**
     * 初始化搜索栏。
     *
     * 设置输入法搜索按钮监听，点击后触发搜索。
     */
    private fun initSearchBar() {
        binding.etSearchInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                event?.keyCode == KeyEvent.KEYCODE_ENTER
            ) {
                val keyword = binding.etSearchInput.text.toString().trim()
                if (keyword.isNotEmpty()) {
                    viewModel.search(keyword)
                }
                true
            } else {
                false
            }
        }
    }

    /**
     * 初始化分类横向列表。
     */
    private fun initCategoryList() {
        binding.rvSearchCategories.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvSearchCategories.adapter = categoryAdapter

        categoryAdapter.onCategoryClick = { category ->
            // TODO(T2-16): 点击分类跳转到分类结果页或刷新列表
        }
    }

    /**
     * 初始化猜你喜欢横向列表。
     */
    private fun initRecommendList() {
        binding.rvSearchRecommend.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvSearchRecommend.adapter = recommendAdapter

        recommendAdapter.onItemClick = { video ->
            startActivity(
                com.zhenyu.video.feature.player.PlayerActivity.intent(requireContext(), video.id)
            )
        }
    }

    /**
     * 订阅 ViewModel 状态，渲染 UI。
     *
     * 使用 [repeatOnLifecycle] 确保仅在 STARTED 状态收集，避免后台浪费资源。
     */
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.hotSearchState.collect { renderHotSearch(it) } }
                launch { viewModel.categoriesState.collect { renderCategories(it) } }
                launch { viewModel.recommendState.collect { renderRecommend(it) } }
            }
        }
    }

    /**
     * 渲染热门搜索词。
     *
     * @param state 热门搜索词状态
     */
    private fun renderHotSearch(state: UiState<List<String>>) {
        when (state) {
            is UiState.Success -> {
                binding.cgHotSearch.removeAllViews()
                state.data.forEach { keyword ->
                    val chip = Chip(requireContext()).apply {
                        text = keyword
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            binding.etSearchInput.setText(keyword)
                            viewModel.search(keyword)
                        }
                    }
                    binding.cgHotSearch.addView(chip)
                }
            }
            else -> {
                // 加载失败或空，隐藏热门搜索区域
            }
        }
    }

    /**
     * 渲染分类列表。
     *
     * @param state 分类列表状态
     */
    private fun renderCategories(state: UiState<List<Category>>) {
        when (state) {
            is UiState.Success -> {
                categoryAdapter.submitList(state.data)
            }
            else -> {
                // 加载失败或空，隐藏分类区域
            }
        }
    }

    /**
     * 渲染猜你喜欢视频列表。
     *
     * @param state 视频列表状态
     */
    private fun renderRecommend(state: UiState<List<Video>>) {
        when (state) {
            is UiState.Success -> {
                recommendAdapter.submitList(state.data)
            }
            else -> {
                // 加载失败或空，隐藏推荐区域
            }
        }
    }
}
