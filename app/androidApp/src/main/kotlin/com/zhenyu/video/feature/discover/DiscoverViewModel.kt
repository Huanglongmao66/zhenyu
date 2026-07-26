package com.zhenyu.video.feature.discover

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.data.model.Category
import com.zhenyu.video.data.model.PageResult
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 发现页 ViewModel。
 *
 * 负责发现页的分类标签、视频双列 Grid 列表的数据加载与状态管理。
 * 包含分类列表、当前选中分类、视频分页列表三个核心状态。
 *
 * 状态管理：
 * - [categoriesState]：分类列表状态。
 * - [videoListState]：当前分类下的视频列表状态。
 * - [currentCategoryId]：当前选中的分类 ID。
 * - [isLoadingMore]：加载更多中标记。
 * - [hasMore]：是否还有更多分页。
 *
 * 分页规则：
 * - 切换分类：重置页码为 1，[videoListState] 走 Loading → Success/Error。
 * - 加载更多：页码 +1，列表追加，不切换整体状态。
 *
 * 数据流：Repository 返回 [ApiResult]<[PageResult]<[Video]>>，
 * ViewModel 提取 [PageResult.list] 转为 [UiState]<[List]<[Video]>> 推送到 View 层。
 *
 * @see VideoRepository 视频数据仓库
 * @see UiState UI 状态密封类
 */
class DiscoverViewModel : BaseViewModel() {

    /** 视频数据仓库。 */
    private val repository = VideoRepository()

    /** 当前页码（从 1 开始）。 */
    private var page: Int = 1

    /** 每页条数。 */
    private val pageSize: Int = 20

    /** 当前选中的分类 ID。 */
    private val _currentCategoryId = MutableStateFlow("c_recommend")
    val currentCategoryId: StateFlow<String> = _currentCategoryId.asStateFlow()

    /** 分类列表 UI 状态。 */
    private val _categoriesState = MutableStateFlow<UiState<List<Category>>>(UiState.Loading)
    val categoriesState: StateFlow<UiState<List<Category>>> = _categoriesState.asStateFlow()

    /** 视频列表整体 UI 状态。 */
    private val _videoListState = MutableStateFlow<UiState<List<Video>>>(UiState.Loading)
    val videoListState: StateFlow<UiState<List<Video>>> = _videoListState.asStateFlow()

    /** 加载更多中标记（避免重复触发）。 */
    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    /** 是否还有更多分页数据。 */
    private val _hasMore = MutableStateFlow(true)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    /**
     * 首次加载发现页数据（分类 + 推荐视频）。
     */
    fun load() {
        loadCategories()
        loadVideosByCategory(_currentCategoryId.value, isRefresh = false)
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
     * 切换分类并加载对应视频列表。
     *
     * @param categoryId 分类 ID
     */
    fun selectCategory(categoryId: String) {
        if (_currentCategoryId.value == categoryId) return
        _currentCategoryId.value = categoryId
        loadVideosByCategory(categoryId, isRefresh = false)
    }

    /**
     * 按分类加载视频列表。
     *
     * @param categoryId 分类 ID
     * @param isRefresh 是否为刷新操作
     */
    private fun loadVideosByCategory(categoryId: String, isRefresh: Boolean) {
        page = 1
        _hasMore.value = true
        launchWith {
            if (!isRefresh) {
                _videoListState.value = UiState.Loading
            }
            val result = repository.fetchVideosByCategory(categoryId, page, pageSize)
            _videoListState.value = mapPageResult(result)
        }
    }

    /**
     * 下拉刷新当前分类视频列表。
     */
    fun refresh() {
        loadVideosByCategory(_currentCategoryId.value, isRefresh = true)
    }

    /**
     * 加载更多分页数据。
     *
     * 仅在 [hasMore] 为 true 且未在加载中时触发，列表追加。
     * 失败时不切换整体状态，等待用户重试。
     */
    fun loadMore() {
        if (!_hasMore.value || _isLoadingMore.value) return
        launchWith {
            _isLoadingMore.value = true
            val nextPage = page + 1
            val result = repository.fetchVideosByCategory(_currentCategoryId.value, nextPage, pageSize)
            when (result) {
                is ApiResult.Success -> {
                    val pageResult: PageResult<Video> = result.data
                    page = nextPage
                    _hasMore.value = pageResult.hasMore
                    val current = (_videoListState.value as? UiState.Success)?.data.orEmpty()
                    _videoListState.update { UiState.Success(current + pageResult.list) }
                }
                else -> {
                    // 加载更多失败，不切换整体状态
                }
            }
            _isLoadingMore.value = false
        }
    }

    /**
     * 将 [ApiResult]<[PageResult]<[Video]>> 映射为 [UiState]<[List]<[Video]>>。
     *
     * 成功时提取 [PageResult.list] 推送 Success，空列表推送 Empty；
     * 失败时推送 Error。同时更新 [hasMore]。
     *
     * @param result 仓库返回的分页结果
     * @return UI 状态
     */
    private fun mapPageResult(
        result: ApiResult<PageResult<Video>>
    ): UiState<List<Video>> {
        return when (result) {
            is ApiResult.Success -> {
                val pageResult = result.data
                _hasMore.value = pageResult.hasMore
                if (pageResult.list.isEmpty()) {
                    UiState.Empty
                } else {
                    UiState.Success(pageResult.list)
                }
            }
            is ApiResult.Error -> UiState.Error(result.error.code, result.error.msg)
        }
    }
}
