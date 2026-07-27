package com.zhenyu.video.feature.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import androidx.activity.result.ActivityResultLauncher
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.ui.PlayerView
import com.zhenyu.video.core.base.BaseActivity
import com.zhenyu.video.core.debug.AppRefWatcher
import com.zhenyu.video.core.model.PlayerState
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.core.permission.PermissionHelper
import com.zhenyu.video.data.model.VideoDetail
import com.zhenyu.video.data.repository.VideoRepository
import com.zhenyu.video.databinding.ActivityPlayerBinding
import com.zhenyu.video.platform.player.GestureFloatController
import com.zhenyu.video.platform.player.PlaybackService
import com.zhenyu.video.platform.player.PlayerGestureHelper
import com.zhenyu.video.platform.player.PlayerManager
import com.zhenyu.video.ui.anim.AnimRegistry
import com.zhenyu.video.ui.widget.StateView
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * 长视频播放 Activity。
 *
 * 承载长视频播放页，使用全局单例 [PlayerManager]（ExoPlayer）+ [PlayerView] 渲染，
 * 支持弹幕、手势、控制栏（后续阶段接入）。
 *
 * **导航入口**（T2-11）：
 * - 由 [com.zhenyu.video.feature.home.HomeFragment] 等列表页通过 [intent] 工厂方法启动。
 * - 启动参数：[EXTRA_VIDEO_ID]（视频 ID），用于拉取视频详情与播放地址。
 * - 不接收 ID 时进入空闲态并提示错误。
 *
 * **生命周期绑定**：
 * - [onCreateView]：初始化 [PlayerManager]，绑定本 Activity [Lifecycle]。
 * - [onStop]：自动暂停（由 [PlayerManager] 的 LifecycleObserver 处理）。
 * - [onDestroy]：解绑 Lifecycle（**不释放播放器**，保留实例供下次复用）。
 *
 * **横竖屏切换**：
 * - AndroidManifest 已配置 `configChanges`，横竖屏切换不重建 Activity。
 * - PlayerView 自行适配画布尺寸，播放器实例与进度保持不变。
 *
 * **数据流**：
 * [VideoRepository.fetchVideoDetail] → [VideoDetail.base.playUrl] →
 * [MediaItem.Builder] → [PlayerManager.play] → [PlayerView] 渲染。
 *
 * @see PlayerManager 全局播放器单例
 * @see PlayerView Media3 渲染容器
 * @see ActivityPlayerBinding ViewBinding 绑定类
 */
class PlayerActivity : BaseActivity<ActivityPlayerBinding>() {

    /** 视频数据仓库（首期 mock，阶段 4 接入真实服务端）。 */
    private val repository = VideoRepository()

    /** 状态页控制器（加载/错误状态遮罩）。 */
    private lateinit var stateView: StateView

    /** 当前播放的视频 ID（从 Intent extra 读取）。 */
    private val videoId: String?
        get() = intent.getStringExtra(EXTRA_VIDEO_ID)

    /** 是否处于全屏（横屏）状态。 */
    private var isFullScreen: Boolean = false

    /** 窗口 Insets 控制器（用于隐藏/显示状态栏和导航栏）。 */
    private lateinit var windowInsetsController: WindowInsetsControllerCompat

    /** 手势控制器（亮度/音量/进度调节）。 */
    private lateinit var gestureHelper: PlayerGestureHelper

    /** 控制栏是否可见。 */
    private var isControllerVisible: Boolean = true

    /** 控制栏自动隐藏延时（ms）。 */
    private val controllerHideDelayMs: Long = 3000

    /** 控制栏自动隐藏的 Runnable。 */
    private val hideControllerRunnable = Runnable { hideController() }

    /**
     * 通知权限申请 Launcher（T5-10）。
     *
     * 使用 `by lazy` 在首次访问时注册 `ActivityResultLauncher`。
     * 首次访问发生在 [onCreateView]（`onStart` 之前），符合 ActivityResult API 的注册时机要求。
     *
     * 用于在 Android 13+ 申请 [android.Manifest.permission.POST_NOTIFICATIONS]，
     * 配合 [PlaybackService] 后台播放保活通知。
     */
    private val notificationPermissionLauncher: ActivityResultLauncher<String> by lazy {
        PermissionHelper.createPermissionLauncher(this) { granted ->
            Timber.tag(TAG).d("Notification permission granted=$granted")
        }
    }

    /**
     * 提供 ViewBinding 实例。
     *
     * @param inflater 布局加载器
     * @return [ActivityPlayerBinding] 实例
     */
    override fun inflateBinding(inflater: LayoutInflater): ActivityPlayerBinding {
        return ActivityPlayerBinding.inflate(inflater)
    }

    /**
     * View 创建完成，初始化播放器、状态页、ViewModel 订阅，并加载视频。
     *
     * 步骤1：初始化窗口 Insets 控制器（用于全屏切换时隐藏/显示系统栏）。
     * 步骤2：初始化 [StateView] 状态页。
     * 步骤3：初始化 [PlayerManager] 并绑定本 Activity [Lifecycle]。
     * 步骤4：绑定 [PlayerView] 到 [PlayerManager] 的 ExoPlayer 实例。
     * 步骤5：订阅播放状态，渲染加载/错误遮罩。
     * 步骤6：拉取视频详情并开始播放。
     *
     * @param savedInstanceState 保存的状态（用于恢复播放进度，阶段 2-4 接入）
     */
    override fun onCreateView(savedInstanceState: Bundle?) {
        initWindowController()
        initPlayerView()
        initGesture()
        initStateView()
        observePlayerState()
        loadVideo()
        ensureNotificationPermission()

        // 初始化全屏状态
        isFullScreen = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (isFullScreen) {
            hideSystemBars()
        }
    }

    /**
     * 申请通知权限（T5-10）。
     *
     * Android 13+ 后台播放保活服务（[PlaybackService]）需要通知栏控件，在播放前申请：
     * - 已授权：直通，不弹任何 UI
     * - 首次申请：弹系统权限对话框
     * - 曾被拒绝：弹友好说明对话框（[DialogRegistry.showPermissionRationaleDialog]）后申请
     * - 永久拒绝：引导去设置页
     *
     * 未授权时仍可播放，但后台播放时不会显示通知控件（前台服务保活不受影响）。
     *
     * @see PermissionHelper.requestNotificationIfNeeded
     */
    private fun ensureNotificationPermission() {
        PermissionHelper.requestNotificationIfNeeded(
            activity = this,
            launcher = notificationPermissionLauncher
        ) { granted ->
            if (!granted) {
                Timber.tag(TAG).d("Notification permission denied, background playback notification will not show.")
            }
        }
    }

    /**
     * 初始化窗口 Insets 控制器。
     *
     * 使用 [WindowInsetsControllerCompat] 控制状态栏和导航栏的显示/隐藏，
     * 支持沉浸式全屏播放。
     */
    private fun initWindowController() {
        windowInsetsController = WindowInsetsControllerCompat(window, window.decorView)
        // 设置全屏时系统栏行为：沉浸式，滑动显示
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    /**
     * 初始化 PlayerView：绑定到全局 [PlayerManager] 的 ExoPlayer 实例。
     *
     * 注意：[PlayerView] 仅持有 ExoPlayer 弱引用，Activity 销毁时需主动解绑
     *（见 [onDestroy]）。
     *
     * **T5-1 控制栏动画**：
     * - 启用 PlayerView 默认控制器（含 alpha 渐变动画）。
     * - 注册 [PlayerView.ControllerVisibilityListener]，控制栏显隐时联动：
     *   - 显示：重置 3s 自动隐藏倒计时（[resetControllerHideTimer]）。
     *   - 隐藏：清理倒计时，避免残留 Runnable。
     * - 自定义控制栏时（未来扩展）应改用 [AnimRegistry.animateControllerShow] /
     *   [AnimRegistry.animateControllerHide]，统一 250/200ms 时长。
     */
    private fun initPlayerView() {
        PlayerManager.initialize(this, lifecycle)
        // T5-7 启用后台播放保活：onStop 不自动暂停，由 PlaybackService 接管
        PlayerManager.setBackgroundPlaybackEnabled(true)
        PlayerManager.getPlayer()?.let { player ->
            binding.playerView.player = player
        }
        // 启用 PlayerView 默认控制栏（含 alpha 渐变动画）
        binding.playerView.useController = true
        // 监听控制栏显隐，联动自动隐藏倒计时
        binding.playerView.setControllerVisibilityListener(
            PlayerView.ControllerVisibilityListener { visibility ->
                isControllerVisible = visibility == View.VISIBLE
                if (isControllerVisible) {
                    resetControllerHideTimer()
                } else {
                    binding.playerView.removeCallbacks(hideControllerRunnable)
                }
            }
        )
    }

    /**
     * 初始化手势控制器。
     *
     * 支持：左侧上下滑调节亮度、右侧上下滑调节音量、左右滑动快进快退、
     * 单击显示/隐藏控制栏、双击播放/暂停。
     */
    private fun initGesture() {
        gestureHelper = PlayerGestureHelper(
            context = this,
            window = window,
            view = binding.playerView,
            listener = object : PlayerGestureHelper.OnGestureListener {
                override fun onSingleTap() {
                    toggleController()
                }

                override fun onDoubleTap() {
                    if (PlayerManager.isPlaying.value) {
                        PlayerManager.pause()
                    } else {
                        PlayerManager.resume()
                    }
                }

                override fun onSeek(positionMs: Long) {
                    PlayerManager.seekTo(positionMs)
                }

                override fun getCurrentPosition(): Long {
                    return PlayerManager.currentPosition.value
                }

                override fun getDuration(): Long {
                    return PlayerManager.duration.value
                }

                override fun isPlaying(): Boolean {
                    return PlayerManager.isPlaying.value
                }
            }
        )
        // 把触摸事件转发给手势控制器
        binding.playerView.setOnTouchListener { _, event ->
            gestureHelper.onTouchEvent(event)
        }
    }

    /**
     * 初始化状态页控制器。
     */
    private fun initStateView() {
        stateView = StateView(binding.flPlayerStateContainer)
    }

    /**
     * 订阅 [PlayerManager.state]，渲染加载/错误遮罩。
     *
     * 使用 [repeatOnLifecycle] 确保仅在 STARTED 状态收集，避免后台浪费资源。
     */
    private fun observePlayerState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                PlayerManager.state.collect { renderPlayerState(it) }
            }
        }
    }

    /**
     * 渲染播放器状态。
     *
     * - [PlayerState.Idle]：不展示遮罩（等待首次加载）。
     * - [PlayerState.Buffering]：展示加载中。
     * - [PlayerState.Ready]：隐藏遮罩，显示内容。
     * - [PlayerState.Ended]：阶段 2-6 接入下一集/重播弹窗。
     * - [PlayerState.Error]：展示错误遮罩 + 重试。
     *
     * @param state 播放器状态
     */
    private fun renderPlayerState(state: PlayerState) {
        when (state) {
            is PlayerState.Idle -> Unit
            is PlayerState.Buffering -> stateView.showLoading()
            is PlayerState.Ready -> stateView.showContent()
            is PlayerState.Ended -> {
                // 阶段 2-6 接入：自动播放下一集 / 弹出"重播"提示
                Timber.tag(TAG).d("Playback ended.")
            }
            is PlayerState.Error -> stateView.showError(state.msg) { loadVideo() }
        }
    }

    /**
     * 拉取视频详情并开始播放。
     *
     * 流程：
     * 1. 校验 [videoId] 非空。
     * 2. 调用 [VideoRepository.fetchVideoDetail]（首期走 mock）。
     * 3. 成功：构建 [MediaItem]（含标题/作者元数据），调用 [PlayerManager.play]。
     * 4. 失败：展示错误遮罩 + 重试。
     */
    private fun loadVideo() {
        val id = videoId
        if (id.isNullOrBlank()) {
            stateView.showError("视频 ID 缺失") { finish() }
            return
        }
        stateView.showLoading()
        lifecycleScope.launch {
            when (val result = repository.fetchVideoDetail(id)) {
                is ApiResult.Success -> playVideo(result.data)
                is ApiResult.Error -> stateView.showError(result.error.msg) { loadVideo() }
            }
        }
    }

    /**
     * 构建 [MediaItem] 并开始播放。
     *
     * @param detail 视频详情
     */
    private fun playVideo(detail: VideoDetail) {
        val base = detail.base
        if (base.playUrl.isBlank()) {
            stateView.showError("播放地址无效") { loadVideo() }
            return
        }
        val mediaItem = MediaItem.Builder()
            .setUri(base.playUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(base.title)
                    .setArtist(base.author?.name)
                    .setArtworkUri(android.net.Uri.parse(base.cover))
                    .build()
            )
            .build()
        PlayerManager.play(mediaItem)
    }

    /**
     * 横竖屏配置变化回调（不重建 Activity）。
     *
     * 由于 AndroidManifest 已配置 `configChanges`，横竖屏切换时 Activity 不会重建，
     * [PlayerManager] 单例与播放进度保持不变，只需：
     * 1. 更新 [isFullScreen] 状态标记。
     * 2. 同步系统栏显示状态（横屏隐藏，竖屏显示）。
     * 3. PlayerView 自动适配新的画布尺寸。
     *
     * @param newConfig 新的配置
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        isFullScreen = isLandscape
        if (isLandscape) {
            hideSystemBars()
        } else {
            showSystemBars()
        }
        Timber.tag(TAG).d("Configuration changed: landscape=$isLandscape")
    }

    /**
     * 切换全屏/非全屏。
     *
     * 横屏 = 全屏，竖屏 = 非全屏。通过设置 [requestedOrientation] 触发配置变化，
     * 实际的状态切换在 [onConfigurationChanged] 中处理。
     */
    fun toggleFullScreen() {
        if (isFullScreen) {
            // 退出全屏：切回竖屏
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            // 进入全屏：切横屏
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
    }

    /**
     * Activity 回到前台：停止后台播放服务（前台可见时无需保活通知）。
     *
     * **T5-7 后台播放保活**：
     * - [onStop] 时若仍在播放已启动 [PlaybackService] 接管保活。
     * - [onStart] 时停止服务（用户回到 Activity，前台 UI 即可控制播放）。
     * - 横竖屏切换不走 [onStop]/[onStart]（已配置 configChanges）。
     */
    override fun onStart() {
        super.onStart()
        PlaybackService.stop(this)
    }

    /**
     * Activity 切到后台：若仍在播放，启动 [PlaybackService] 保活。
     *
     * 条件：
     * - `PlayerManager.isPlaying == true`（确实在播放，避免暂停时也启动服务）。
     * - 启用后台播放保活（长视频 [PlayerActivity] 默认 true）。
     *
     * Android 12+ 后台启动前台服务限制：
     * - [onStop] 由用户主动切后台触发，属于"前台响应手势"，允许启动前台服务。
     * - 严禁在 [BroadcastReceiver] / 后台 Service 中再启动前台服务（会被系统拒绝）。
     */
    override fun onStop() {
        super.onStop()
        if (PlayerManager.isPlaying.value) {
            PlaybackService.start(this)
        }
    }

    /**
     * 隐藏系统栏（沉浸式全屏）。
     *
     * 隐藏状态栏和导航栏，配合 [WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE]
     * 实现沉浸式播放，用户从边缘滑动可临时显示系统栏。
     */
    private fun hideSystemBars() {
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        // 保持屏幕常亮（播放时）
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /**
     * 显示系统栏（退出全屏）。
     */
    private fun showSystemBars() {
        windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        // 取消屏幕常亮
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /**
     * 切换控制栏显示/隐藏。
     */
    private fun toggleController() {
        if (isControllerVisible) {
            hideController()
        } else {
            showController()
        }
    }

    /**
     * 显示控制栏并启动自动隐藏倒计时。
     */
    private fun showController() {
        isControllerVisible = true
        binding.playerView.useController = true
        binding.playerView.showController()
        resetControllerHideTimer()
    }

    /**
     * 隐藏控制栏。
     */
    private fun hideController() {
        isControllerVisible = false
        binding.playerView.hideController()
    }

    /**
     * 重置控制栏自动隐藏倒计时。
     */
    private fun resetControllerHideTimer() {
        binding.playerView.removeCallbacks(hideControllerRunnable)
        binding.playerView.postDelayed(hideControllerRunnable, controllerHideDelayMs)
    }

    /**
     * Activity 销毁：解绑 [PlayerView] 与 [PlayerManager] 的 Lifecycle。
     *
     * **T5-3 内存泄漏防护**：
     * - 取消控制栏自动隐藏 Runnable，避免 Handler 持有 Activity 引用。
     * - 取消 PlayerView 与 ExoPlayer 的绑定，避免播放器持有已销毁的 View。
     * - 调用 [AnimRegistry.cancelAll] 取消所有动画，避免动画持有 View 引用导致泄漏。
     * - 调用 [AppRefWatcher.auditResourceRelease] 记录释放审计日志，便于排查未调用 release 的情况。
     *
     * **T5-7 后台播放保活**：
     * - 停止 [PlaybackService]（Activity 销毁后不再需要保活通知）。
     * - 关闭后台播放开关（避免影响后续播放器复用，如短视频 Feed）。
     *
     * 注意：**不释放 [PlayerManager]**（全局单例，由 App 退出时统一释放）。
     * 横竖屏切换不走 [onDestroy]（已配置 configChanges）。
     */
    override fun onDestroy() {
        super.onDestroy()
        binding.playerView.removeCallbacks(hideControllerRunnable)
        // 取消控制栏相关动画（避免持有 View 引用）
        AnimRegistry.cancelAll(binding.playerView)
        binding.playerView.player = null
        // T5-7 关闭后台播放开关 + 停止保活服务
        PlayerManager.setBackgroundPlaybackEnabled(false)
        PlaybackService.stop(this)
        PlayerManager.detachLifecycle(lifecycle)
        AppRefWatcher.auditResourceRelease("PlayerActivity.onDestroy", "ok")
    }

    companion object {
        /** 日志 Tag。 */
        private const val TAG = "ZyPlayer"

        /** Intent Extra Key：视频 ID。 */
        const val EXTRA_VIDEO_ID: String = "extra_video_id"

        /**
         * 构建 [PlayerActivity] 启动 Intent（T2-11 导航入口）。
         *
         * 使用方式：
         * ```
         * startActivity(PlayerActivity.intent(requireContext(), video.id))
         * ```
         *
         * @param context 启动方 Context
         * @param videoId 视频 ID（用于拉取详情与播放地址）
         * @return 启动 Intent
         */
        fun intent(context: Context, videoId: String): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_ID, videoId)
            }
        }
    }
}
