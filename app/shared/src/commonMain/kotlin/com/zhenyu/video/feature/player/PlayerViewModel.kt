package com.zhenyu.video.feature.player

import com.zhenyu.video.core.base.BaseViewModel
import com.zhenyu.video.core.model.PlayerState
import com.zhenyu.video.core.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 长视频播放页 ViewModel（阶段 2 实现入口）。
 *
 * 状态流：
 * ```
 * PlayerActivity ──▶ PlayerViewModel ──▶ VideoRepository
 *      │                   │
 *      │                   ├──▶ UiState<VideoDetail>（视频详情）
 *      │                   └──▶ StateFlow<PlayerState>（播放状态）
 *      └── observe 双 StateFlow，渲染到 PlayerView + 控制栏
 * ```
 *
 * 后续阶段实现：
 * - 阶段 2：视频详情加载、播放/暂停/进度/倍速/记忆位置。
 * - 阶段 2：横竖屏切换、手势亮度/音量/进度、控制栏自动隐藏。
 * - 阶段 3：弹幕同步与设置。
 *
 * 与 [com.zhenyu.video.platform.player.PlayerManager] 的关系：
 * - ViewModel 不直接调用 PlayerManager，由 View 层绑定。
 * - ViewModel 只负责数据与状态，播放器实例由 View 层生命周期管理。
 *
 * @see com.zhenyu.video.data.repository.VideoRepository 视频数据源
 * @see PlayerState 播放状态密封类
 */
class PlayerViewModel : BaseViewModel<Any>() {

    /** 播放页初始状态：加载中。 */
    override val initialState: UiState<Any> = UiState.Loading

    /** 播放器状态流，View 层订阅以更新控制栏/加载动画/错误提示。 */
    private val _playerState = MutableStateFlow<PlayerState>(PlayerState.Idle)
    val playerState: StateFlow<PlayerState> get() = _playerState.asStateFlow()

    // TODO(T2-1): 对接 PlayerManager 播放状态
    // TODO(T2-3): 实现播放/暂停/进度拖拽/上一集/下一集
    // TODO(T2-4): 实现倍速/静音/循环/记忆播放位置
    // TODO(T2-8): 实现手势浮窗提示状态
}
