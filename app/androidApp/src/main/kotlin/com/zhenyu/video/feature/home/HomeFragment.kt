package com.zhenyu.video.feature.home

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.widget.ViewPager2
import com.zhenyu.video.core.base.BaseFragment
import com.zhenyu.video.core.model.PlayerState
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.databinding.FragmentHomeBinding
import com.zhenyu.video.platform.player.PlayerManager
import com.zhenyu.video.ui.widget.StateView
import kotlinx.coroutines.launch

/**
 * 首页 Fragment — 短视频 Feed（阶段 3 实现）。
 *
 * 使用 [ViewPager2] 竖直方向滑动，全屏沉浸式短视频体验。
 *
 * **核心功能**：
 * - T3-1：ViewPager2(vertical) + ExoPlayer 单例复用
 * - T3-3：单击暂停/播放，双击点赞，上下滑动翻页
 * - T3-4：右侧功能栏（头像/关注/点赞/评论/收藏/分享）+ 底部文案
 * - T3-7：屏幕常亮 + 竖屏锁定 + 沉浸式（隐藏状态栏/导航栏）
 * - T3-5：音频焦点管理（切后台自动暂停）
 *
 * **播放策略**：
 * - 页面选中时：初始化 PlayerManager（如未初始化），播放当前视频
 * - 页面切走时：暂停播放（不释放实例）
 * - Fragment 不可见时：暂停（由 PlayerManager LifecycleObserver 处理）
 *
 * **进度更新**：
 * - 订阅 [PlayerManager.currentPosition] 和 [PlayerManager.duration]
 * - 更新当前 ViewHolder 的底部进度条
 *
 * @see HomeViewModel 首页 ViewModel
 * @see ShortVideoAdapter 短视频适配器
 */
class HomeFragment : BaseFragment<FragmentHomeBinding>() {

    /** 首页 ViewModel。 */
    private val viewModel: HomeViewModel by viewModels()

    /** 短视频适配器。 */
    private val adapter = ShortVideoAdapter()

    /** 状态页控制器。 */
    private lateinit var stateView: StateView

    /** 当前播放位置。 */
    private var currentPosition: Int = 0

    /**
     * 提供 ViewBinding 实例。
     */
    override fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): FragmentHomeBinding {
        return FragmentHomeBinding.inflate(inflater, container, false)
    }

    /**
     * View 创建完成，初始化 ViewPager2、状态页、沉浸式、ViewModel 订阅。
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initImmersive()
        initViewPager()
        initStateView()
        observeViewModel()
        observePlayerState()

        // 首次加载数据
        viewModel.load()
    }

    /**
     * 初始化沉浸式模式（T3-7）。
     *
     * - 隐藏状态栏和导航栏
     * - 保持屏幕常亮
     * - 竖屏锁定
     */
    private fun initImmersive() {
        val activity = requireActivity()
        // 竖屏锁定
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // 沉浸式：内容延伸至状态栏下方
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        // 隐藏系统栏
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        // 屏幕常亮
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /**
     * 初始化 ViewPager2 + Adapter + 页面切换监听。
     */
    private fun initViewPager() {
        binding.vpHomeFeed.adapter = adapter
        // 禁止预加载（仅当前页播放）
        binding.vpHomeFeed.offscreenPageLimit = ViewPager2.OFFSCREEN_PAGE_LIMIT_DEFAULT
        // 页面切换回调
        binding.vpHomeFeed.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                currentPosition = position
                playCurrentVideo(position)
                // 滚动到接近末尾时加载更多
                if (position >= adapter.itemCount - 3) {
                    viewModel.loadMore()
                }
            }
        })
    }

    /**
     * 初始化状态页控制器。
     */
    private fun initStateView() {
        stateView = StateView(binding.flHomeStateContainer)
    }

    /**
     * 订阅 ViewModel 状态。
     */
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderUiState(it) } }
            }
        }
    }

    /**
     * 订阅播放器状态和进度。
     */
    private fun observePlayerState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 进度更新
                launch {
                    PlayerManager.currentPosition.collect { position ->
                        updateProgress(position, PlayerManager.duration.value)
                    }
                }
            }
        }
    }

    /**
     * 渲染 UI 状态。
     */
    private fun renderUiState(state: UiState<List<com.zhenyu.video.data.model.Video>>) {
        when (state) {
            is UiState.Loading -> stateView.showLoading()
            is UiState.Success -> {
                stateView.showContent()
                adapter.setData(state.data)
                // 首次加载后播放第一个
                if (state.data.isNotEmpty()) {
                    binding.vpHomeFeed.post {
                        playCurrentVideo(0)
                    }
                }
            }
            is UiState.Error -> stateView.showError(state.msg) { viewModel.load() }
            is UiState.Empty -> stateView.showEmpty()
        }
    }

    /**
     * 播放指定位置的视频。
     *
     * @param position 视频位置
     */
    private fun playCurrentVideo(position: Int) {
        if (position < 0 || position >= adapter.itemCount) return
        // 初始化 PlayerManager（仅首次）
        val activity = requireActivity()
        PlayerManager.initialize(activity, activity.lifecycle)
        // 通知 Adapter 切换
        adapter.setCurrentPosition(position)
        // 找到当前 ViewHolder 并播放
        val recyclerView = binding.vpHomeFeed.getChildAt(0) as? androidx.recyclerview.widget.RecyclerView
        val holder = recyclerView?.findViewHolderForAdapterPosition(position)
        if (holder is ShortVideoAdapter.ShortVideoHolder) {
            holder.play()
        }
    }

    /**
     * 更新当前视频的进度条。
     *
     * @param position 当前位置（ms）
     * @param duration 总时长（ms）
     */
    private fun updateProgress(position: Long, duration: Long) {
        if (duration <= 0) return
        val recyclerView = binding.vpHomeFeed.getChildAt(0) as? androidx.recyclerview.widget.RecyclerView
        val holder = recyclerView?.findViewHolderForAdapterPosition(currentPosition)
        if (holder is ShortVideoAdapter.ShortVideoHolder) {
            holder.updateProgress(position, duration)
        }
    }

    /**
     * Fragment 对用户可见时恢复沉浸式。
     */
    override fun onResume() {
        super.onResume()
        initImmersive()
    }

    /**
     * Fragment 不可见时恢复系统栏显示。
     */
    override fun onPause() {
        super.onPause()
        val activity = requireActivity()
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /**
     * Fragment 销毁视图时解绑播放器。
     */
    override fun onDestroyView() {
        super.onDestroyView()
        PlayerManager.detachLifecycle(requireActivity().lifecycle)
        binding.vpHomeFeed.adapter = null
    }
}
