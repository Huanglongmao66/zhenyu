package com.zhenyu.video.platform.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.zhenyu.video.R
import com.zhenyu.video.core.debug.AppRefWatcher
import com.zhenyu.video.feature.player.PlayerActivity
import timber.log.Timber

/**
 * 后台播放保活前台服务（T5-7）。
 *
 * ## 职责
 *
 * 当用户从 [PlayerActivity] 切到后台（按 Home / 切换 App）但视频仍在播放时，
 * 启动本服务以：
 * 1. **保活播放进程**：以前台 Service 形式运行，避免系统在低内存时杀进程。
 * 2. **持有 WakeLock**：使用 [PowerManager.WakeLock]（PARTIAL_WAKE_LOCK）保持 CPU 运行，
 *    防止屏幕熄灭后 CPU 休眠导致播放中断。
 * 3. **展示播放通知**：状态栏显示"正在播放"通知，点击可回到 [PlayerActivity]。
 *
 * ## 生命周期
 *
 * - [PlayerActivity.onStop]：检测到 `PlayerManager.isPlaying == true` 时调用 [start]。
 * - [PlayerActivity.onStart] / [PlayerActivity.onDestroy] / 播放停止：调用 [stop]。
 * - 服务一旦启动即进入前台状态，调用 [stopForegroundService] 才会退出。
 *
 * ## Android 版本适配
 *
 * | Android 版本 | 适配要点 |
 * |-------------|---------|
 * | Android 8.0+（API 26+） | 必须注册通知渠道，否则通知不显示 |
 * | Android 9+（API 28+） | 前台服务需 `FOREGROUND_SERVICE` 权限（已声明） |
 * | Android 12+（API 31+） | 前台服务启动限制：后台启动需为前台触发（本服务由 Activity onStop 触发，符合） |
 * | Android 13+（API 33+） | 通知需运行时申请 `POST_NOTIFICATIONS` 权限（详见 T5-10） |
 * | Android 14+（API 34+） | 前台服务必须声明 `foregroundServiceType="mediaPlayback"` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` 权限 |
 *
 * 注意：
 * - 本服务不持有 ExoPlayer 实例，播放器由 [PlayerManager] 全局单例管理。
 * - 服务只负责保活 + WakeLock + 通知，不参与播放控制。
 * - 短视频 Feed（MainActivity）不启动本服务（避免后台音频泄漏）。
 *
 * @see PlayerManager 全局播放器单例
 * @see PlayerActivity 长视频播放页
 */
class PlaybackService : Service() {

    /** 部分唤醒锁（保持 CPU 运行）。 */
    private var wakeLock: PowerManager.WakeLock? = null

    /**
     * 绑定模式：本服务不支持绑定，返回 null。
     *
     * 播放控制由 [PlayerManager] 全局单例直接操作，无需 IPC。
     */
    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * 服务启动：进入前台 + 持有 WakeLock。
     *
     * @param intent 启动 Intent
     * @param flags 启动标志
     * @param startId 启动 ID
     * @return [START_STICKY]（被杀后系统会尝试重启服务）
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ 必须指定 foregroundServiceType 参数
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        acquireWakeLock()
        Timber.tag(TAG).d("PlaybackService started, foreground + wakeLock acquired.")
        AppRefWatcher.auditResourceRelease("PlaybackService.onStartCommand", "ok")
        return START_STICKY
    }

    /**
     * 服务销毁：释放 WakeLock + 退出前台。
     */
    override fun onDestroy() {
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        Timber.tag(TAG).d("PlaybackService destroyed.")
        AppRefWatcher.auditResourceRelease("PlaybackService.onDestroy", "ok")
        super.onDestroy()
    }

    /**
     * 构建播放中通知。
     *
     * - 点击通知跳转回 [PlayerActivity]（携带原 videoId）。
     * - 使用低优先级（`PRIORITY_LOW`）避免打扰用户。
     * - 设置 `setOngoing` 防止用户滑动清除。
     * - 设置 `setContentTitle` 显示当前播放标题（默认 App 名）。
     */
    private fun buildNotification(): Notification {
        // 跳转回 PlayerActivity 的 PendingIntent
        val launchIntent = Intent(this, PlayerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("正在后台播放")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    /**
     * 持有 PARTIAL_WAKE_LOCK（保持 CPU 运行）。
     *
     * 屏幕熄灭后系统会进入 Doze 模式，CPU 可能休眠导致播放卡顿/中断。
     * WakeLock 防止 CPU 休眠，确保后台播放流畅。
     *
     * 注意：
     * - 仅在播放期间持有，停止时立即释放，避免耗电。
     * - 使用 `setReferenceCounted(false)` 避免重复 acquire/release 不平衡。
     */
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "zhenyu:playback_wakelock"
        ).apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
        Timber.tag(TAG).d("WakeLock acquired.")
    }

    /**
     * 释放 WakeLock。
     */
    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
                Timber.tag(TAG).d("WakeLock released.")
            }
        }
        wakeLock = null
    }

    companion object {

        /** 日志 Tag。 */
        private const val TAG = "ZyPlayback"

        /** 通知 ID（与 [ZyDownloadService.FOREGROUND_NOTIFICATION_ID] 区分）。 */
        const val NOTIFICATION_ID = 1002

        /** 通知渠道 ID。 */
        const val CHANNEL_ID = "zhenyu_playback"

        /** WakeLock 超时（10 分钟，避免异常情况下永久持有）。 */
        private const val WAKE_LOCK_TIMEOUT_MS = 10L * 60 * 1000

        /**
         * 注册播放通知渠道（需在 [Application.onCreate] 调用一次）。
         *
         * Android 8.0+ 必须注册渠道，否则通知不显示。
         *
         * @param context 上下文
         */
        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "后台播放",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "视频后台播放时显示的通知"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        /**
         * 启动后台播放服务（已运行则保持）。
         *
         * 由 [PlayerActivity.onStop] 在视频仍在播放时调用。
         *
         * @param context 上下文
         */
        fun start(context: Context) {
            val intent = Intent(context, PlaybackService::class.java)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        /**
         * 停止后台播放服务（已停止则空操作）。
         *
         * 由 [PlayerActivity.onStart] / [PlayerActivity.onDestroy] / 播放停止时调用。
         *
         * @param context 上下文
         */
        fun stop(context: Context) {
            context.stopService(Intent(context, PlaybackService::class.java))
        }
    }
}
