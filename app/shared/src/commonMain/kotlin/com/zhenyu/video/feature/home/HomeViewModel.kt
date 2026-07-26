package com.zhenyu.video.feature.home

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState

/**
 * 首页（短视频 Feed）ViewModel（阶段 3 实现入口）。
 *
 * 状态流：
 * ```
 * HomeFragment ──▶ HomeViewModel ──▶ VideoRepository
 *      │                │
 *      │                └──▶ UiState<List<ShortVideo>>
 *      └── observe StateFlow，渲染到 ViewPager2
 * ```
 *
 * 后续阶段实现：
 * - 阶段 3：短视频 Feed 列表加载、播放器池联动、手势优先级、音频焦点。
 * - 阶段 3：上下滑动预加载、首帧极速、可见性联动播放。
 *
 * @see com.zhenyu.video.data.repository.VideoRepository 视频数据源
 */
class HomeViewModel : BaseViewModel<List<Any>>() {

    /** 首页初始状态：加载中。 */
    override val initialState: UiState<List<Any>> = UiState.Loading

    // TODO(T3-1): 实现 loadFeed()，对接 VideoRepository.loadShortVideoList()
    // TODO(T3-2): 实现预加载与首帧极速联动
    // TODO(T3-3): 实现手势优先级（上下翻页/单击/双击/左右侧滑）
}
