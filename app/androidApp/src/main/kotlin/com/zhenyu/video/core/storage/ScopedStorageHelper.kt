package com.zhenyu.video.core.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.zhenyu.video.core.debug.AppRefWatcher
import timber.log.Timber
import java.io.File
import java.io.OutputStream

/**
 * 分区存储适配统一入口（T5-6）。
 *
 * ## 背景：Android 分区存储（Scoped Storage）
 *
 * 自 Android 10（API 29）起引入分区存储，自 Android 11（API 30）起强制启用：
 * - 应用默认只能访问 **App 私有目录**（`cacheDir` / `filesDir` / `getExternalFilesDir`），
 *   无需任何存储权限。
 * - 访问 **共享存储**（DCIM / Pictures / Movies / Downloads 等公共目录）必须通过
 *   [MediaStore] API 或系统文件选择器（SAF），不能直接 `File` 操作。
 * - 旧版 `Environment.getExternalStorageDirectory()` 在 targetSdk 29+ 上废弃；
 *   `WRITE_EXTERNAL_STORAGE` 在 targetSdk 30+ 上完全无效。
 *
 * ## 本项目存储策略
 *
 * 本工程 **完全采用 App 私有存储**，无需声明任何存储权限：
 *
 * | 用途 | 目录 | 说明 |
 * |------|------|------|
 * | 短暂下载缓存 | `cacheDir/download/` | Media3 DownloadManager 下载分片 |
 * | LRU 媒体缓存 | `cacheDir/media/` | SimpleCache 5GB LRU 自动淘汰 |
 * | 转码临时文件 | `cacheDir/transcoded/` | VideoTrimmer 输出，播放后清理 |
 * | 截图临时文件 | `cacheDir/frames/` | VideoFrameExtractor 落盘（可选） |
 * | 持久用户视频 | `getExternalFilesDir/Movies/` | 用户主动下载到 App 目录的离线视频（卸载即清除） |
 *
 * 优点：
 * - 零权限（无需 `READ/WRITE_EXTERNAL_STORAGE`）。
 * - 系统自动管理（卸载即清除，不残留）。
 * - Android 10/11/12/13+ 全版本兼容。
 *
 * ## 文件分享
 *
 * App 私有目录的 `File` 无法直接通过 `file://` URI 分享给其他 App（Android 7.0+ FileUriExposedException）。
 * 必须使用 [FileProvider] 生成 `content://` URI，详见 [getShareableUri]。
 *
 * 如需保存文件到 **公共目录**（让用户在相册看到），使用 [MediaStore] API，详见 [saveToPublicMovies]。
 *
 * ## 配套配置
 *
 * - `AndroidManifest.xml` 已显式声明 `android:requestLegacyExternalStorage="false"`（即使默认，
 *   显式声明防止后续误改）。
 * - `AndroidManifest.xml` 已注册 `androidx.core.content.FileProvider`。
 * - `res/xml/file_paths.xml` 已配置 FileProvider 可访问的路径映射。
 *
 * @see FileProvider 安卓文件分享组件
 * @see MediaStore 共享存储访问 API
 * @see com.zhenyu.video.platform.download.DownloadManagerWrapper 下载缓存使用方
 * @see com.zhenyu.video.platform.media.VideoTrimmer 转码临时文件使用方
 */
object ScopedStorageHelper {

    private const val TAG = "ZyStorage"

    /** 下载分片目录名（Media3 DownloadManager）。 */
    const val DIR_DOWNLOAD = "download"

    /** LRU 媒体缓存目录名（SimpleCache）。 */
    const val DIR_MEDIA_CACHE = "media"

    /** 转码临时文件目录名（VideoTrimmer）。 */
    const val DIR_TRANSCODED = "transcoded"

    /** 视频帧截图临时目录名。 */
    const val DIR_FRAMES = "frames"

    /** 持久化用户视频子目录名（位于 getExternalFilesDir/Movies/ 下）。 */
    const val DIR_USER_MOVIES = "zhenyu"

    /**
     * 获取下载分片目录（App 私有内部缓存，无需权限）。
     *
     * 路径：`/data/data/<pkg>/cache/download/`
     *
     * 用于 Media3 DownloadManager 存储下载分片与元数据。
     *
     * @param context 上下文
     * @return 下载目录（已创建）
     */
    fun getDownloadDir(context: Context): File {
        return ensureDir(File(context.cacheDir, DIR_DOWNLOAD))
    }

    /**
     * 获取 LRU 媒体缓存目录（App 私有内部缓存，无需权限）。
     *
     * 路径：`/data/data/<pkg>/cache/media/`
     *
     * 用于 SimpleCache 存储播放缓存（5GB LRU 自动淘汰）。
     *
     * @param context 上下文
     * @return 媒体缓存目录（已创建）
     */
    fun getMediaCacheDir(context: Context): File {
        return ensureDir(File(context.cacheDir, DIR_MEDIA_CACHE))
    }

    /**
     * 获取转码临时文件目录（App 私有内部缓存，无需权限）。
     *
     * 路径：`/data/data/<pkg>/cache/transcoded/`
     *
     * 用于 VideoTrimmer 输出 MP4 临时文件，播放后应调用 [cleanupTranscodedDir] 清理。
     *
     * @param context 上下文
     * @return 转码目录（已创建）
     */
    fun getTranscodedDir(context: Context): File {
        return ensureDir(File(context.cacheDir, DIR_TRANSCODED))
    }

    /**
     * 获取视频帧截图临时目录（App 私有内部缓存，无需权限）。
     *
     * 路径：`/data/data/<pkg>/cache/frames/`
     *
     * 用于 VideoFrameExtractor 落盘临时帧文件（可选，默认返回内存 Bitmap）。
     *
     * @param context 上下文
     * @return 截图临时目录（已创建）
     */
    fun getFramesDir(context: Context): File {
        return ensureDir(File(context.cacheDir, DIR_FRAMES))
    }

    /**
     * 获取持久化用户视频目录（App 私有外部存储，无需权限）。
     *
     * 路径：`/sdcard/Android/data/<pkg>/files/Movies/zhenyu/`
     *
     * 用于用户主动下载的离线视频（区别于 LRU 缓存），卸载即清除。
     *
     * 优势：
     * - 系统不会自动清理（不像 cacheDir 在低存储时被清理）。
     * - 用户可通过文件管理器访问（在 `Android/data/<pkg>/files/` 下）。
     * - Android 10+ 完全兼容，无需任何存储权限。
     *
     * @param context 上下文
     * @return 持久化视频目录（已创建），若外部存储不可用则回退到内部 filesDir
     */
    fun getPersistentVideoDir(context: Context): File {
        val externalMovies = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
        val dir = if (externalMovies != null) {
            File(externalMovies, DIR_USER_MOVIES)
        } else {
            // 外部存储不可用时回退到内部 filesDir（不会自动清理，但卸载即清除）
            File(context.filesDir, DIR_USER_MOVIES)
        }
        return ensureDir(dir)
    }

    /**
     * 生成转码临时输出文件（位于 [getTranscodedDir]）。
     *
     * @param context 上下文
     * @param prefix 文件名前缀（如 "trim" / "transcoded"）
     * @return 临时输出 File
     */
    fun createTranscodedFile(context: Context, prefix: String): File {
        return File(getTranscodedDir(context), "${prefix}_${System.currentTimeMillis()}.mp4")
    }

    /**
     * 清理转码临时目录。
     *
     * 应在播放结束或按需触发，避免磁盘占用无限增长。
     *
     * @param context 上下文
     * @return 清理的文件数量
     */
    fun cleanupTranscodedDir(context: Context): Int {
        val dir = getTranscodedDir(context)
        var count = 0
        dir.listFiles()?.forEach { file ->
            if (file.delete()) count++
        }
        AppRefWatcher.auditResourceRelease("ScopedStorage.cleanupTranscodedDir", "deleted=$count")
        Timber.tag(TAG).d("Cleaned transcoded dir: $count files")
        return count
    }

    /**
     * 生成可分享的 [Uri]（通过 FileProvider）。
     *
     * 用于将 App 私有目录的文件分享给其他 App（如系统分享面板、第三方播放器）。
     *
     * 使用前需在 `AndroidManifest.xml` 注册 FileProvider，并在 `res/xml/file_paths.xml` 配置路径映射。
     *
     * @param context 上下文
     * @param file 待分享的文件（必须位于 FileProvider 配置的可访问路径内）
     * @return content:// URI
     *
     * @see FileProvider
     */
    fun getShareableUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * 授予其他应用对该 URI 的读写权限（用于 Intent 分享）。
     *
     * @param intent 分享 Intent
     * @param uri 由 [getShareableUri] 生成的 URI
     */
    fun grantUriPermission(intent: Intent, uri: Uri) {
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }

    /**
     * 将视频文件保存到公共 Movies 目录（Android 10+ 通过 MediaStore）。
     *
     * 适用于用户主动"保存到相册"的场景（区别于 App 私有持久化）。
     *
     * Android 10+（API 29+）：
     * - 使用 [MediaStore.Video] 插入一条记录，获取 [OutputStream] 写入。
     * - 无需 `WRITE_EXTERNAL_STORAGE` 权限（Q+ 分区存储）。
     *
     * Android 9 及以下：
     * - 直接使用 `Environment.getExternalStoragePublicDirectory(Movies)` 写文件。
     * - 需要 `WRITE_EXTERNAL_STORAGE` 权限（由调用方申请，本工程 minSdk 24 可能涉及）。
     *
     * @param context 上下文
     * @param sourceFile 源视频文件（位于 App 私有目录）
     * @param displayName 显示名（如 "video_123.mp4"）
     * @param mimeType MIME 类型（如 "video/mp4"）
     * @return 成功返回 [Uri]（公共目录 URI），失败返回 null
     */
    fun saveToPublicMovies(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String = "video/mp4"
    ): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToPublicMoviesViaMediaStore(context, sourceFile, displayName, mimeType)
            } else {
                saveToPublicMoviesLegacy(sourceFile, displayName)
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "saveToPublicMovies failed: ${e.message}")
            AppRefWatcher.auditResourceRelease("ScopedStorage.saveToPublicMovies", "fail: ${e.message}")
            null
        }
    }

    /**
     * Android 10+ 通过 MediaStore 写入公共 Movies。
     */
    private fun saveToPublicMoviesViaMediaStore(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): Uri? {
        val resolver = context.contentResolver
        val collection = MediaStore.Video.Media.getContentUri(
            MediaStore.VOLUME_EXTERNAL_PRIMARY
        )
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/${DIR_USER_MOVIES}")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return null
        resolver.openOutputStream(uri)?.use { output ->
            sourceFile.inputStream().use { input ->
                input.copyTo(output)
            }
        } ?: run {
            resolver.delete(uri, null, null)
            return null
        }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        Timber.tag(TAG).d("Saved to public Movies: $uri")
        return uri
    }

    /**
     * Android 9 及以下旧版写入公共 Movies（直接 File 操作）。
     *
     * 注意：本工程 minSdk = 24，Android 9 及以下设备仍需走此分支，
     * 调用方需先申请 `WRITE_EXTERNAL_STORAGE` 权限。
     */
    @Suppress("DEPRECATION")
    private fun saveToPublicMoviesLegacy(
        sourceFile: File,
        displayName: String
    ): Uri? {
        val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val targetDir = File(moviesDir, DIR_USER_MOVIES).apply { mkdirs() }
        val targetFile = File(targetDir, displayName)
        sourceFile.inputStream().use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        Timber.tag(TAG).d("Saved to legacy Movies: ${targetFile.absolutePath}")
        return Uri.fromFile(targetFile)
    }

    /**
     * 确保目录存在（不存在则创建）。
     */
    private fun ensureDir(dir: File): File {
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }
}
