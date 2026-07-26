package com.zhenyu.video.core.model

/**
 * 播放器状态密封类。
 *
 * 封装 ExoPlayer 的全部播放状态，统一通过 [kotlinx.coroutines.flow.StateFlow] 分发，
 * 避免多页面状态不同步。View 层根据不同状态渲染控制栏、加载动画、错误提示。
 *
 * 使用方式：
 * ```
 * val playerState: StateFlow<PlayerState> = playerManager.state
 * ```
 *
 * @see com.zhenyu.video.core.constants.AppConstants.Player 播放器常量
 */
sealed class PlayerState {

    /** 空闲状态：尚未开始播放或已停止。 */
    data object Idle : PlayerState()

    /** 缓冲中状态：正在加载数据，View 层应展示加载动画。 */
    data object Buffering : PlayerState()

    /**
     * 就绪状态：缓冲完成，可以播放。
     *
     * @param isPlaying 是否正在播放（true=播放中，false=已暂停但就绪）
     */
    data class Ready(val isPlaying: Boolean) : PlayerState()

    /** 播放结束状态：视频已播放完毕。 */
    data object Ended : PlayerState()

    /**
     * 错误状态：播放失败。
     *
     * @param code 错误码（统一错误码）
     * @param msg 用户可见的错误提示文案
     */
    data class Error(val code: Int, val msg: String) : PlayerState()
}
