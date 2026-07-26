package com.zhenyu.video.feature.mine

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState

/**
 * 我的 ViewModel（阶段 2 实现入口）。
 *
 * 状态流：
 * ```
 * MineFragment ──▶ MineViewModel ──▶ VideoRepository
 *      │               │
 *      │               └──▶ UiState<MineUiModel>
 *      └── observe StateFlow，渲染到 CoordinatorLayout + TabLayout + ViewPager2 + Grid
 * ```
 *
 * 后续阶段实现：
 * - 阶段 2：用户资料（头像/昵称/简介/数据统计）、Tab 切换（作品/私密/收藏/喜欢）。
 * - 阶段 2：双列 Grid 视频作品列表、空状态页面。
 *
 * @see com.zhenyu.video.data.repository.VideoRepository 视频数据源
 */
class MineViewModel : BaseViewModel<Any>() {

    /** 我的页初始状态：加载中。 */
    override val initialState: UiState<Any> = UiState.Loading

    // TODO(T2-17): 实现 loadUserProfile() + loadUserWorks(tab: MineTab, page: Int)
}
