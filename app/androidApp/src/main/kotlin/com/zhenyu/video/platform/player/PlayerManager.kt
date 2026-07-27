package com.zhenyu.video.platform.player

import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.debug.AppRefWatcher
import com.zhenyu.video.core.model.PlayerState
import com.zhenyu.video.core.utils.DevicePerformanceHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * 全局 ExoPlayer 单例管理器。
 *
 * 负责播放器的初始化、复用、释放、状态分发。所有页面共用同一实例，
 * 切换视频时只切换 MediaItem，**禁止 new 新实例**。
 *
 * 强制规范（详见 [注意事项 §二](docs/注意事项.md)）：
 * - 全局单例，禁止每页面 new 实例。
 * - 监听统一封装，禁止页面零散添加监听。
 * - 进度更新用 Flow 定时推送，禁止 `Handler` 轮询。
 * - 切视频固定顺序：`reset → setMediaItem → prepare → play`。
 * - 异常统一拦截、统一错误码、3 次重试 + 友好弹窗。
 * - 缓存统一走 Media3 `DownloadManager`，禁止自写下载逻辑。
 * - 横竖屏切换/页面重建**不销毁播放器实例**，只保存/恢复进度与状态。
 *
 * 使用方式：
 * ```
 * PlayerManager.initialize(context, lifecycle)
 * PlayerManager.play(mediaItem)
 * // 页面销毁时
 * PlayerManager.detachLifecycle(lifecycle)
 * ```
 *
 * @see PlayerState 播放状态密封类
 * @see AppConstants.Player 播放器常量
 */
object PlayerManager {

    private const val TAG = "ZyPlayer"

    /** ExoPlayer 实例（[initialize] 后非空）。 */
    @Volatile
    private var player: ExoPlayer? = null

    /** 进度推送协程作用域（与播放器生命周期一致）。 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** 进度推送任务（定时推送当前播放位置）。 */
    private var progressJob: Job? = null

    /** 当前播放状态（[StateFlow] 供 View 层订阅）。 */
    private val _state = MutableStateFlow<PlayerState>(PlayerState.Idle)
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    /** 当前视频尺寸变化 Flow（View 层用于适配 SurfaceView 尺寸）。 */
    private val _videoSize = MutableStateFlow(VideoSize.UNKNOWN)
    val videoSize: StateFlow<VideoSize> = _videoSize.asStateFlow()

    /** 当前播放位置（ms）。 */
    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    /** 当前总时长（ms）。 */
    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    /** 当前是否正在播放。 */
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    /** 异常重试计数器（达到 [AppConstants.Player.MAX_RETRY] 后停止重试）。 */
    private var retryCount: Int = 0

    /** 当前绑定的 Lifecycle（用于自动暂停/恢复）。 */
    private var boundLifecycle: Lifecycle? = null

    /**
     * 是否启用后台播放保活（T5-7）。
     *
     * - `true`（长视频 [PlayerActivity]）：onStop 不自动暂停，由 [PlaybackService] 保活继续播放。
     * - `false`（默认，短视频 Feed）：onStop 自动暂停，避免后台音频泄漏。
     */
    @Volatile
    private var enableBackgroundPlayback: Boolean = false

    /** 生命周期观察者（自动暂停/恢复）。 */
    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            // 页面回到前台：恢复播放（仅当之前在播放时）
            if (_state.value is PlayerState.Ready) {
                player?.play()
            }
        }

        override fun onStop(owner: LifecycleOwner) {
            // 页面切到后台：
            // - 启用后台播放保活（长视频）：保持播放，由 PlaybackService 接管保活
            // - 未启用（短视频 Feed）：自动暂停，保留实例与进度
            if (enableBackgroundPlayback) {
                Timber.tag(TAG).d("Background playback enabled, keep playing.")
            } else {
                player?.pause()
            }
        }
    }

    /**
     * 设置是否启用后台播放保活（T5-7）。
     *
     * - 长视频 [PlayerActivity] 应在 [initialize] 后调用 `setEnabled(true)`，
     *   并在 [onStop] 时启动 [PlaybackService] 保活。
     * - 短视频 Feed（[com.zhenyu.video.feature.home.HomeFragment] 等）保持默认 `false`，
     *   页面切后台自动暂停。
     *
     * @param enabled true=允许后台播放，false=切后台自动暂停
     */
    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        enableBackgroundPlayback = enabled
        Timber.tag(TAG).d("Background playback enabled=$enabled")
    }

    /**
     * 初始化 ExoPlayer 单例（绑定 [Lifecycle] 自动暂停/恢复）。
     *
     * 必须在 Activity/Fragment 的 `onCreate` 调用，
     * 横竖屏切换/页面重建时重复调用安全（仅绑定一次）。
     *
     * **T5-5 高低端机适配**：
     * - 通过 [DefaultTrackSelector] 设置 [DefaultTrackSelector.Parameters.setMaxVideoSize]，
     *   低端机限制 1080p，高端机放行 4K，降低解码压力避免花屏/卡顿。
     * - 通过 [DefaultTrackSelector.Parameters.setMaxVideoBitrate] 限制目标码率。
     *
     * @param context 应用上下文
     * @param lifecycle 宿主生命周期
     */
    fun initialize(context: Context, lifecycle: Lifecycle) {
        if (player == null) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            // T5-5：高低端机适配 - 通过 TrackSelector 限制视频尺寸与码率
            val trackSelector = DefaultTrackSelector(context.applicationContext).apply {
                parameters = buildUponParameters()
                    .setMaxVideoSize(
                        DevicePerformanceHelper.getMaxVideoWidth(context),
                        DevicePerformanceHelper.getMaxVideoHeight(context)
                    )
                    .setMaxVideoBitrate(DevicePerformanceHelper.getTargetBitrate(context))
                    .build()
            }
            player = ExoPlayer.Builder(context.applicationContext)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true) // 拔耳机自动暂停
                .setTrackSelector(trackSelector)
                .build().also {
                    it.addListener(PlayerListener)
                }
            Timber.tag(TAG).d("ExoPlayer initialized. lowEnd=${DevicePerformanceHelper.isLowEndDevice(context)}, maxVideo=${DevicePerformanceHelper.getMaxVideoWidth(context)}x${DevicePerformanceHelper.getMaxVideoHeight(context)}")
        }
        // 绑定新 Lifecycle（解绑旧的）
        boundLifecycle?.removeObserver(lifecycleObserver)
        boundLifecycle = lifecycle
        lifecycle.addObserver(lifecycleObserver)
    }

    /**
     * 解绑 Lifecycle（页面销毁时调用，不释放播放器）。
     *
     * @param lifecycle 宿主生命周期
     */
    fun detachLifecycle(lifecycle: Lifecycle) {
        lifecycle.removeObserver(lifecycleObserver)
        if (boundLifecycle === lifecycle) {
            boundLifecycle = null
        }
    }

    /**
     * 播放指定 MediaItem（固定顺序：reset → setMediaItem → prepare → play）。
     *
     * @param mediaItem 待播放的媒体项
     * @param startPositionMs 起始播放位置（ms，0=从头，>0=续播）
     */
    fun play(mediaItem: MediaItem, startPositionMs: Long = 0L) {
        val p = player ?: run {
            Timber.tag(TAG).w("Player not initialized. Call initialize() first.")
            return
        }
        retryCount = 0
        // 固定顺序：reset → setMediaItem → prepare → play
        p.stop()
        p.clearMediaItems()
        p.setMediaItem(mediaItem, startPositionMs)
        p.prepare()
        p.play()
        startProgressLoop()
        _state.value = PlayerState.Buffering
    }

    /**
     * 播放列表（用于剧集连续播放）。
     *
     * @param mediaItems 媒体项列表
     * @param startIndex 起始索引
     * @param startPositionMs 起始播放位置（ms）
     */
    fun playList(mediaItems: List<MediaItem>, startIndex: Int = 0, startPositionMs: Long = 0L) {
        val p = player ?: return
        retryCount = 0
        p.stop()
        p.setMediaItems(mediaItems, startIndex, startPositionMs)
        p.prepare()
        p.play()
        startProgressLoop()
        _state.value = PlayerState.Buffering
    }

    /**
     * 暂停播放（保留进度）。
     */
    fun pause() {
        player?.pause()
    }

    /**
     * 继续播放。
     */
    fun resume() {
        player?.play()
    }

    /**
     * 跳转到指定位置（进度拖拽）。
     *
     * @param positionMs 目标位置（ms）
     */
    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs)
    }

    /**
     * 下一集。
     */
    fun next() {
        player?.seekToNext()
    }

    /**
     * 上一集。
     */
    fun previous() {
        player?.seekToPrevious()
    }

    /**
     * 设置倍速。
     *
     * @param speed 倍速值（参考 [AppConstants.Player.SPEED_LIST]）
     */
    fun setPlaybackSpeed(speed: Float) {
        player?.setPlaybackSpeed(speed)
    }

    /**
     * 设置静音。
     *
     * @param muted true=静音，false=取消静音
     */
    fun setMuted(muted: Boolean) {
        player?.volume = if (muted) 0f else 1f
    }

    /**
     * 设置循环模式。
     *
     * @param mode 循环模式（[Player.REPEAT_MODE_OFF] / [Player.REPEAT_MODE_ONE] / [Player.REPEAT_MODE_ALL]）
     */
    fun setRepeatMode(mode: Int) {
        player?.repeatMode = mode
    }

    /**
     * 释放播放器（仅应用退出时调用，禁止页面销毁时调用）。
     *
     * 横竖屏切换/页面重建**不应**调用本方法，使用 [detachLifecycle] 代替。
     *
     * **T5-3 资源释放审计**：调用 [AppRefWatcher.auditResourceRelease] 记录释放结果，
     * 便于排查"未调用 release 导致 ExoPlayer 持有 native 资源"等泄漏。
     */
    fun release() {
        progressJob?.cancel()
        progressJob = null
        boundLifecycle?.removeObserver(lifecycleObserver)
        boundLifecycle = null
        player?.removeListener(PlayerListener)
        try {
            player?.release()
            AppRefWatcher.auditResourceRelease("PlayerManager.release", "ok")
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Player release failed.")
            AppRefWatcher.auditResourceRelease("PlayerManager.release", "fail: ${e.message}")
        }
        player = null
        _state.value = PlayerState.Idle
        _currentPosition.value = 0L
        _duration.value = 0L
        _isPlaying.value = false
        Timber.tag(TAG).d("ExoPlayer released.")
    }

    /**
     * 获取 ExoPlayer 实例（仅供 PlayerView 绑定使用）。
     *
     * 注意：返回值可能为 null（未初始化时），调用方需判空。
     *
     * @return ExoPlayer 实例
     */
    fun getPlayer(): Player? = player

    /**
     * 启动进度推送循环（按 [AppConstants.Player.PROGRESS_UPDATE_INTERVAL] 间隔）。
     */
    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                player?.let { p ->
                    _currentPosition.value = p.currentPosition.coerceAtLeast(0L)
                    _duration.value = p.duration.coerceAtLeast(0L)
                }
                delay(AppConstants.Player.PROGRESS_UPDATE_INTERVAL)
            }
        }
    }

    /**
     * ExoPlayer 事件监听器（统一处理状态变化、错误、视频尺寸等）。
     */
    private object PlayerListener : Player.Listener {

        /** 播放状态变化。 */
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_IDLE -> {
                    _state.value = PlayerState.Idle
                    progressJob?.cancel()
                }
                Player.STATE_BUFFERING -> {
                    _state.value = PlayerState.Buffering
                }
                Player.STATE_READY -> {
                    retryCount = 0
                    _state.value = PlayerState.Ready(isPlaying = player?.isPlaying == true)
                }
                Player.STATE_ENDED -> {
                    _state.value = PlayerState.Ended
                    progressJob?.cancel()
                }
            }
        }

        /** isPlaying 变化（用户暂停/恢复或系统暂停）。 */
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            // 同步更新 Ready 状态的 isPlaying 标记
            val current = _state.value
            if (current is PlayerState.Ready) {
                _state.value = current.copy(isPlaying = isPlaying)
            }
        }

        /** 播放异常（统一拦截 + 重试）。 */
        override fun onPlayerErrorChanged(error: PlaybackException?) {
            if (error == null) return
            Timber.tag(TAG).e(error, "Playback error: ${error.errorCodeName}")
            if (retryCount < AppConstants.Player.MAX_RETRY) {
                retryCount++
                Timber.tag(TAG).w("Retrying ($retryCount/${AppConstants.Player.MAX_RETRY})...")
                // 重新 prepare 当前 MediaItem
                player?.prepare()
            } else {
                _state.value = PlayerState.Error(
                    code = error.errorCode,
                    msg = "视频播放失败，请稍后重试"
                )
                progressJob?.cancel()
            }
        }

        /** 视频尺寸变化（View 层用于适配 SurfaceView 宽高比）。 */
        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _videoSize.value = videoSize
        }

        /** 媒体元数据变化（标题、艺术家等）。 */
        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            // 阶段 2 后续接入：更新 UI 显示的标题/作者
        }
    }
}
