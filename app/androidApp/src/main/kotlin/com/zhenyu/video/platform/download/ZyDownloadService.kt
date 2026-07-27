package com.zhenyu.video.platform.download

import android.app.Notification
import android.content.Context
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.PlatformScheduler
import androidx.media3.exoplayer.scheduler.Scheduler
import com.zhenyu.video.R

/**
 * Media3 下载服务。
 * 
 * 负责：
 * - 前台保活下载进程
 * - 下载通知（进度/完成/失败）
 * - 断点续传（DownloadManager 内置支持）
 */
class ZyDownloadService : DownloadService(
    FOREGROUND_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    "zhenyu_download_channel",
    R.string.app_name,
    0
) {
    companion object {
        const val ZY_DOWNLOAD_SERVICE = "ZyDownloadService"
        const val FOREGROUND_NOTIFICATION_ID = 1001
    }

    override fun getDownloadManager(): DownloadManager {
        return DownloadManagerWrapper.getDownloadManager(this)
    }

    override fun getScheduler(): Scheduler? {
        return PlatformScheduler(this, 1001)
    }

    override fun getForegroundNotification(
        downloads: List<Download>,
        notMetRequirements: Int
    ): Notification {
        val helper = DownloadNotificationHelper(this, "zhenyu_download_channel")
        return helper.buildProgressNotification(
            this,
            android.R.drawable.stat_sys_download,
            null,
            "下载中",
            downloads,
            notMetRequirements
        )
    }
}
