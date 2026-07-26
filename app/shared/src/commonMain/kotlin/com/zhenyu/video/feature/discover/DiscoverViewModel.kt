package com.zhenyu.video.feature.discover

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState

/**
 * 发现页 ViewModel（阶段 2 实现入口）。
 *
 * 状态流：
 * ```
 * DiscoverFragment ──▶ DiscoverViewModel ──▶ VideoRepository
 *      │                      │
 *      │                      └──▶ UiState<DiscoverUiModel>
 *      └── observe StateFlow，渲染到 ConstraintLayout + Banner + RecyclerView
 * ```
 *
 * 后续阶段实现：
 * - 阶段 2：顶部 Banner 轮播数据、横向分类 Tab、双列 Grid 视频卡片信息流。
 * - 阶段 2：下拉刷新、上拉加载分页。
 *
 * @see com.zhenyu.video.data.repository.VideoRepository 视频数据源
 */
class DiscoverViewModel : BaseViewModel<Any>() {

    /** 发现页初始状态：加载中。 */
    override val initialState: UiState<Any> = UiState.Loading

    // TODO(T2-14): 实现 loadBanner() + loadCategories() + loadVideoFeed(page)
}
