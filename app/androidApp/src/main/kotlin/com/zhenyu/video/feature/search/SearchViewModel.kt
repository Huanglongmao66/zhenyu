package com.zhenyu.video.feature.search

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.data.model.Category
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 找片页 ViewModel。
 *
 * 负责找片页的热搜词、分类列表、推荐视频的数据加载与状态管理。
 *
 * 状态管理：
 * - [hotSearchState]：热门搜索词状态。
 * - [categoriesState]：分类列表状态。
 * - [recommendState]：猜你喜欢视频列表状态。
 *
 * 数据流：Repository 返回 [ApiResult]，ViewModel 转为 [UiState] 推送到 View 层。
 *
 * @see VideoRepository 视频数据仓库
 * @see UiState UI 状态密封类
 */
class SearchViewModel : BaseViewModel() {

    /** 视频数据仓库。 */
    private val repository = VideoRepository()

    /** 热门搜索词 UI 状态。 */
    private val _hotSearchState = MutableStateFlow<UiState<List<String>>>(UiState.Loading)
    val hotSearchState: StateFlow<UiState<List<String>>> = _hotSearchState.asStateFlow()

    /** 分类列表 UI 状态。 */
    private val _categoriesState = MutableStateFlow<UiState<List<Category>>>(UiState.Loading)
    val categoriesState: StateFlow<UiState<List<Category>>> = _categoriesState.asStateFlow()

    /** 猜你喜欢视频列表 UI 状态。 */
    private val _recommendState = MutableStateFlow<UiState<List<Video>>>(UiState.Loading)
    val recommendState: StateFlow<UiState<List<Video>>> = _recommendState.asStateFlow()

    /**
     * 首次加载找片页数据（热搜 + 分类 + 推荐）。
     */
    fun load() {
        loadHotSearch()
        loadCategories()
        loadRecommend()
    }

    /**
     * 加载热门搜索词。
     */
    private fun loadHotSearch() {
        launchWith {
            _hotSearchState.value = UiState.Loading
            val result = repository.fetchHotSearch()
            _hotSearchState.value = when (result) {
                is ApiResult.Success -> {
                    if (result.data.isEmpty()) UiState.Empty else UiState.Success(result.data)
                }
                is ApiResult.Error -> UiState.Error(result.error.code, result.error.msg)
            }
        }
    }

    /**
     * 加载分类列表。
     */
    private fun loadCategories() {
        launchWith {
            _categoriesState.value = UiState.Loading
            val result = repository.fetchCategories()
            _categoriesState.value = when (result) {
                is ApiResult.Success -> {
                    if (result.data.isEmpty()) UiState.Empty else UiState.Success(result.data)
                }
                is ApiResult.Error -> UiState.Error(result.error.code, result.error.msg)
            }
        }
    }

    /**
     * 加载猜你喜欢视频列表（取首页 Feed 前 N 条）。
     */
    private fun loadRecommend() {
        launchWith {
            _recommendState.value = UiState.Loading
            val result = repository.fetchHomeFeed(page = 1, pageSize = 10)
            _recommendState.value = when (result) {
                is ApiResult.Success -> {
                    val list = result.data.list
                    if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                is ApiResult.Error -> UiState.Error(result.error.code, result.error.msg)
            }
        }
    }

    /**
     * 搜索视频（阶段 2 骨架，后续完善搜索结果页）。
     *
     * @param keyword 搜索关键词
     */
    fun search(keyword: String) {
        // TODO(T2-16): 搜索结果列表逻辑，后续阶段完善
    }
}
