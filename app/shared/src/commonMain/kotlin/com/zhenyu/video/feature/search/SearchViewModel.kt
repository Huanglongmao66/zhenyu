package com.zhenyu.video.feature.search

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState

/**
 * 找片 ViewModel（阶段 2 实现入口）。
 *
 * 状态流：
 * ```
 * SearchFragment ──▶ SearchViewModel ──▶ VideoRepository
 *      │                   │
 *      │                   └──▶ UiState<SearchUiModel>
 *      └── observe StateFlow，渲染到 ScrollView + 多横向 RecyclerView
 * ```
 *
 * 后续阶段实现：
 * - 阶段 2：热门搜索标签、全部分类横向列表、多分区横向视频卡片。
 * - 阶段 2：搜索历史、搜索结果列表（搜索后隐藏分类区）。
 *
 * 布局强制规范：
 * - **严禁**竖向 RecyclerView 嵌套横向 RecyclerView，采用 ScrollView 承载多分区。
 *
 * @see com.zhenyu.video.data.repository.VideoRepository 视频数据源
 */
class SearchViewModel : BaseViewModel<Any>() {

    /** 找片页初始状态：加载中。 */
    override val initialState: UiState<Any> = UiState.Loading

    // TODO(T2-16): 实现 loadHotKeywords() + loadCategories() + loadSections()
    // TODO(T2-16): 实现 search(keyword: String)，搜索后切换为结果列表
    // TODO(T2-16): 实现搜索历史本地持久化
}
