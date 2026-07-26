package com.zhenyu.video.feature.mine

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.tabs.TabLayoutMediator
import com.zhenyu.video.core.base.BaseFragment
import com.zhenyu.video.databinding.FragmentMineBinding
import kotlinx.coroutines.launch

/**
 * 我的 Fragment。
 *
 * 结构（从上至下）：
 * 1. 顶部折叠头部（[com.google.android.material.appbar.CollapsingToolbarLayout]）
 *    - 背景大图
 *    - 头像 + 昵称 + 简介
 *    - 数据统计（获赞/关注/粉丝）
 * 2. TabLayout（作品/收藏/喜欢）
 * 3. ViewPager2 + 双列 Grid 列表
 *
 * 折叠头部滑动联动，Tab 与 ViewPager2 双向联动。
 *
 * 数据绑定：
 * - [MineViewModel.userInfoState]：用户信息状态。
 *
 * @see MineViewModel 我的页 ViewModel
 * @see MinePagerAdapter ViewPager2 Adapter
 * @see MineGridFragment 视频 Grid 列表 Fragment
 */
class MineFragment : BaseFragment<FragmentMineBinding>() {

    /** 我的页 ViewModel（委托 [viewModels] 创建）。 */
    private val viewModel: MineViewModel by viewModels()

    /** ViewPager2 Adapter。 */
    private lateinit var pagerAdapter: MinePagerAdapter

    /**
     * 提供 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @param container 父容器
     * @return [FragmentMineBinding] 实例
     */
    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): FragmentMineBinding {
        return FragmentMineBinding.inflate(inflater, container, false)
    }

    /**
     * View 创建完成，初始化 ViewPager2、TabLayout、ViewModel 订阅。
     *
     * @param view 根视图
     * @param savedInstanceState 保存的状态
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initViewPager()
        initTabLayout()
        observeViewModel()

        // 加载用户信息
        viewModel.loadUserInfo()
    }

    /**
     * 初始化 ViewPager2。
     */
    private fun initViewPager() {
        pagerAdapter = MinePagerAdapter(requireActivity())
        binding.vpMine.adapter = pagerAdapter
        // 预加载相邻页面
        binding.vpMine.offscreenPageLimit = 2
    }

    /**
     * 初始化 TabLayout，与 ViewPager2 双向联动。
     *
     * 使用 [TabLayoutMediator] 实现 TabLayout 与 ViewPager2 的联动，
     * 包括 Tab 文字设置、滑动同步。
     */
    private fun initTabLayout() {
        val tabTitles = listOf(
            getString(com.zhenyu.video.R.string.mine_tab_works),
            getString(com.zhenyu.video.R.string.mine_tab_favorite),
            getString(com.zhenyu.video.R.string.mine_tab_like)
        )

        TabLayoutMediator(binding.tlMineTabs, binding.vpMine) { tab, position ->
            tab.text = tabTitles[position]
        }.attach()
    }

    /**
     * 订阅 ViewModel 状态，渲染 UI。
     *
     * 使用 [repeatOnLifecycle] 确保仅在 STARTED 状态收集，避免后台浪费资源。
     */
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.userInfoState.collect {
                        // 阶段 2 骨架：用户信息使用默认占位，后续接入真实数据
                    }
                }
            }
        }
    }
}
