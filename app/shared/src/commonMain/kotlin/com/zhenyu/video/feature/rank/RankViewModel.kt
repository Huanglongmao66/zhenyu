package com.zhenyu.video.feature.rank

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState

/**
 * 排行榜 ViewModel（阶段 2 实现入口）。
 *
 * 状态流：
 * ```
 * RankFragment ──▶ RankViewModel ──▶ VideoRepository
 *      │                │
 *      │                └──▶ UiState<RankUiModel>
 *      └── observe StateFlow，渲染到 TabLayout + RecyclerView
 * ```
 *
 * 后续阶段实现：
 * - 阶段 2：日/周/月榜 Tab 切换，单列榜单数据加载。
 * - 阶段 2：前三名金银铜牌特殊样式，榜单数据本地缓存。
 *
 * @see com.zhenyu.video.data.repository.VideoRepository 视频数据源
 */
class RankViewModel : BaseViewModel<Any>() {

    /** 排行榜初始状态：加载中。 */
    override val initialState: UiState<Any> = UiState.Loading

    // TODO(T2-15): 实现 loadRankList(period: RankPeriod)，period ∈ {DAY, WEEK, MONTH}
}
