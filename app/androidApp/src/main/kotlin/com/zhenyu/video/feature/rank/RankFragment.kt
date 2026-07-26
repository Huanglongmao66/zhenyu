package com.zhenyu.video.feature.rank

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.tabs.TabLayout
import com.zhenyu.video.core.base.BaseFragment
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.databinding.FragmentRankBinding
import com.zhenyu.video.ui.widget.StateView
import kotlinx.coroutines.launch

/**
 * 排行榜 Fragment。
 *
 * 结构（从上至下）：
 * 1. 顶部标题栏 + 日/周/月 Tab
 * 2. 排行榜单列列表（[androidx.recyclerview.widget.RecyclerView]）
 * 3. 前三名金银铜牌特殊样式
 *
 * 数据绑定：
 * - [RankViewModel.rankListState]：排行榜列表状态。
 * - [RankViewModel.currentRankType]：当前榜单类型。
 *
 * 榜单类型：
 * - 日榜：当日 Top 10
 * - 周榜：当周 Top 20
 * - 月榜：当月 Top 30
 *
 * @see RankViewModel 排行榜 ViewModel
 * @see RankListAdapter 排行榜 Adapter
 * @see StateView 状态页控制器
 */
class RankFragment : BaseFragment<FragmentRankBinding>() {

    /** 排行榜 ViewModel（委托 [viewModels] 创建）。 */
    private val viewModel: RankViewModel by viewModels()

    /** 排行榜列表 Adapter。 */
    private val adapter = RankListAdapter()

    /** 状态页控制器。 */
    private lateinit var stateView: StateView

    /**
     * 提供 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @param container 父容器
     * @return [FragmentRankBinding] 实例
     */
    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): FragmentRankBinding {
        return FragmentRankBinding.inflate(inflater, container, false)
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
     * 初始化榜单类型 TabLayout（日/周/月）。
     *
     * 设置 Tab 选中监听，切换榜单时通知 ViewModel 加载对应数据。
     */
    private fun initTabLayout() {
        val rankTypes = listOf(
            "day" to getString(com.zhenyu.video.R.string.rank_tab_day),
            "week" to getString(com.zhenyu.video.R.string.rank_tab_week),
            "month" to getString(com.zhenyu.video.R.string.rank_tab_month)
        )

        rankTypes.forEach { (type, name) ->
            val tab = binding.tlRankType.newTab()
            tab.text = name
            tab.tag = type
            binding.tlRankType.addTab(tab)
        }

        binding.tlRankType.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                val rankType = tab.tag as? String ?: return
                viewModel.selectRankType(rankType)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit

            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    /**
     * 初始化 RecyclerView + LinearLayoutManager + Adapter。
     *
     * 使用单列列表，前三名展示金银铜牌特殊样式。
     */
    private fun initRecyclerView() {
        binding.rvRankList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRankList.adapter = adapter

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
        stateView = StateView(binding.flRankStateContainer)
    }

    /**
     * 订阅 ViewModel 状态，渲染 UI。
     *
     * 使用 [repeatOnLifecycle] 确保仅在 STARTED 状态收集，避免后台浪费资源。
     */
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.rankListState.collect { renderRankList(it) } }
                launch {
                    viewModel.currentRankType.collect { type ->
                        // 同步 Tab 选中状态
                        val tabCount = binding.tlRankType.tabCount
                        for (i in 0 until tabCount) {
                            val tab = binding.tlRankType.getTabAt(i)
                            if (tab?.tag == type) {
                                tab.select()
                                break
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * 渲染排行榜列表 UI 状态。
     *
     * @param state 排行榜列表状态
     */
    private fun renderRankList(state: UiState<List<Video>>) {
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
