package com.zhenyu.video.feature.mine

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.UiState
import com.zhenyu.video.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 我的页 ViewModel（阶段 2 骨架）。
 *
 * 负责我的页的用户信息、作品/收藏/喜欢列表的数据加载与状态管理。
 *
 * 状态管理：
 * - [userInfoState]：用户信息状态。
 * - 作品/收藏/喜欢列表状态：后续接入本地数据库/服务端后补充。
 *
 * 数据流：Repository 返回 [ApiResult]，ViewModel 转为 [UiState] 推送到 View 层。
 *
 * @see VideoRepository 视频数据仓库
 * @see UiState UI 状态密封类
 */
class MineViewModel : BaseViewModel() {

    /** 用户信息 UI 状态（阶段 2 骨架：占位数据）。 */
    private val _userInfoState = MutableStateFlow<UiState<Any>>(UiState.Loading)
    val userInfoState: StateFlow<UiState<Any>> = _userInfoState.asStateFlow()

    /**
     * 加载用户信息（阶段 2 骨架，后续接入真实接口）。
     */
    fun loadUserInfo() {
        // TODO(T2-17): 接入真实用户信息接口
        _userInfoState.value = UiState.Success(Any())
    }
}
