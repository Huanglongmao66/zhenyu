package com.zhenyu.video.feature.rank

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 排行榜 ViewModel。
 *
 * 负责排行榜（日/周/月榜）的数据加载与状态管理。
 *
 * 状态管理：
 * - [rankListState]：排行榜列表状态。
 * - [currentRankType]：当前榜单类型（day/week/month）。
 *
 * 榜单类型：
 * - `day`：日榜（Top 10）
 * - `week`：周榜（Top 20）
 * - `month`：月榜（Top 30）
 *
 * 数据流：Repository 返回 [ApiResult]<[List]<[Video]>>，
 * ViewModel 转为 [UiState]<[List]<[Video]>> 推送到 View 层。
 *
 * @see VideoRepository 视频数据仓库
 * @see UiState UI 状态密封类
 */
class RankViewModel : BaseViewModel() {

    /** 视频数据仓库。 */
    private val repository = VideoRepository()

    /** 当前榜单类型（day/week/month）。 */
    private val _currentRankType = MutableStateFlow("day")
    val currentRankType: StateFlow<String> = _currentRankType.asStateFlow()

    /** 排行榜列表 UI 状态。 */
    private val _rankListState = MutableStateFlow<UiState<List<Video>>>(UiState.Loading)
    val rankListState: StateFlow<UiState<List<Video>>> = _rankListState.asStateFlow()

    /**
     * 首次加载排行榜数据（默认日榜）。
     */
    fun load() {
        loadRankList(_currentRankType.value)
    }

    /**
     * 切换榜单类型并加载对应数据。
     *
     * @param type 榜单类型（day/week/month）
     */
    fun selectRankType(type: String) {
        if (_currentRankType.value == type) return
        _currentRankType.value = type
        loadRankList(type)
    }

    /**
     * 刷新当前榜单数据。
     */
    fun refresh() {
        loadRankList(_currentRankType.value)
    }

    /**
     * 加载指定类型的榜单数据。
     *
     * @param type 榜单类型
     */
    private fun loadRankList(type: String) {
        launchWith {
            _rankListState.value = UiState.Loading
            val result = repository.fetchRankList(type)
            _rankListState.value = when (result) {
                is ApiResult.Success -> {
                    if (result.data.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Success(result.data)
                    }
                }
                is ApiResult.Error -> UiState.Error(result.error.code, result.error.msg)
            }
        }
    }
}
