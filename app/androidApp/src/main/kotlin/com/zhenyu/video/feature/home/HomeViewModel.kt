package com.zhenyu.video.feature.home

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.data.model.PageResult
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 首页 ViewModel。
 *
 * 负责首页 Feed 视频列表的数据加载、分页、刷新状态管理，
 * View 层通过订阅 [uiState] 渲染加载/成功/错误/空状态。
 *
 * 状态管理：
 * - [uiState]：首页列表整体状态（首次加载/刷新）。
 * - [isRefreshing]：下拉刷新中标记。
 * - [hasMore]：是否还有更多分页。
 *
 * 分页规则：
 * - 首次加载：[page] = 1，[uiState] 走 Loading → Success/Error。
 * - 加载更多：[page] += 1，列表追加，不切换整体状态。
 * - 下拉刷新：重置 [page] = 1，[uiState] 走 Loading。
 *
 * 数据流：Repository 返回 [ApiResult]<[PageResult]<[Video]>>，
 * ViewModel 提取 [PageResult.list] 转为 [UiState]<[List]<[Video]>> 推送到 View 层。
 *
 * @see VideoRepository 视频数据仓库
 * @see UiState UI 状态密封类
 */
class HomeViewModel : BaseViewModel() {

    /** 视频数据仓库。 */
    private val repository = VideoRepository()

    /** 当前页码（从 1 开始）。 */
    private var page: Int = 1

    /** 每页条数。 */
    private val pageSize: Int = 20

    /** 首页列表整体 UI 状态。 */
    private val _uiState = MutableStateFlow<UiState<List<Video>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<Video>>> = _uiState.asStateFlow()

    /** 下拉刷新中标记（区别于首次加载，刷新时不展示全屏 Loading）。 */
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /** 加载更多中标记（避免重复触发）。 */
    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    /** 是否还有更多分页数据。 */
    private val _hasMore = MutableStateFlow(true)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    /**
     * 首次加载首页数据。
     *
     * 切换 [uiState] 为 Loading，调用仓库拉取首页 Feed，
     * 成功时提取 [PageResult.list] 推送 Success，空列表推送 Empty。
     */
    fun load() {
        page = 1
        _hasMore.value = true
        launchWith {
            _uiState.value = UiState.Loading
            val result = repository.fetchHomeFeed(page, pageSize)
            _uiState.value = mapPageResult(result)
        }
    }

    /**
     * 下拉刷新。
     *
     * 重置页码，拉取首页数据，保留旧数据展示直到刷新完成。
     * 刷新失败时保留旧列表，不切换整体状态。
     */
    fun refresh() {
        launchWith {
            _isRefreshing.value = true
            page = 1
            _hasMore.value = true
            val result = repository.fetchHomeFeed(page, pageSize)
            when (val state = mapPageResult(result)) {
                is UiState.Success -> _uiState.value = state
                else -> {
                    // 刷新失败，保留旧数据，不切换整体状态
                    if (_uiState.value !is UiState.Success) _uiState.value = state
                }
            }
            _isRefreshing.value = false
        }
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
            val result = repository.fetchHomeFeed(nextPage, pageSize)
            when (result) {
                is ApiResult.Success -> {
                    val pageResult: PageResult<Video> = result.data
                    page = nextPage
                    _hasMore.value = pageResult.hasMore
                    val current = (_uiState.value as? UiState.Success)?.data.orEmpty()
                    _uiState.update { UiState.Success(current + pageResult.list) }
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
