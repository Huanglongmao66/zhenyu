package com.zhenyu.video.core.permission

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.zhenyu.video.R
import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.ui.dialog.DialogRegistry

/**
 * 运行时权限申请统一封装（T5-10）。
 *
 * 设计目标：
 * - **统一三态处理**：已授权直通 / 曾被拒绝弹说明 / 永久拒绝引导设置页。
 * - **文案友好**：通过 [DialogRegistry.showPermissionRationaleDialog] 友好展示，禁止系统原生突兀弹窗。
 * - **无强制骚扰**：永久拒绝后不再重复申请，仅提示一次去设置页。
 * - **Android 版本自适应**：低于 [AppConstants.Device.POST_NOTIFICATIONS_VERSION] 时通知权限视为已授予。
 *
 * 使用方式（在 Activity 的 `onCreate` 中注册 launcher，并持有引用）：
 * ```
 * class PlayerActivity : BaseActivity<ActivityPlayerBinding>() {
 *     private val notificationPermissionLauncher by lazy {
 *         PermissionHelper.createPermissionLauncher(this) { granted ->
 *             // 处理授权结果
 *         }
 *     }
 *
 *     override fun onCreateView(savedInstanceState: Bundle?) {
 *         // ...
 *         PermissionHelper.requestNotificationIfNeeded(this, notificationPermissionLauncher)
 *     }
 * }
 * ```
 *
 * @see DialogRegistry.showPermissionRationaleDialog
 * @see AppConstants.Device.POST_NOTIFICATIONS_VERSION
 */
object PermissionHelper {

    /**
     * 权限申请结果回调。
     *
     * @param granted true 表示已授权；false 表示被拒绝（含永久拒绝）。
     */
    typealias PermissionCallback = (granted: Boolean) -> Unit

    /**
     * 创建权限申请 Launcher，必须在 Activity `onCreate` 阶段调用并持有返回值。
     *
     * Activity 必须在 `STARTED` 状态之前注册 `ActivityResultLauncher`，
     * 因此不能在普通函数中动态注册——必须由 Activity 在字段初始化时持有本返回值。
     *
     * @param activity 宿主 Activity
     * @param callback 授权结果回调
     * @return 已注册的 Launcher，调用 [ActivityResultLauncher.launch] 触发系统权限对话框
     */
    fun createPermissionLauncher(
        activity: AppCompatActivity,
        callback: PermissionCallback
    ): ActivityResultLauncher<String> {
        return activity.registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            callback(granted)
        }
    }

    /**
     * 检查权限是否已授予。
     *
     * @param context 任意 Context
     * @param permission 权限名（如 [android.Manifest.permission.POST_NOTIFICATIONS]）
     * @return true 表示已授权
     */
    fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    /**
     * 申请通知权限（仅 Android 13+ 触发申请，低版本直接回调 granted=true）。
     *
     * 三态处理：
     * 1. 已授权 → 直接回调 onGranted(true)，不弹任何 UI
     * 2. 曾被拒绝但未勾选"不再询问" → 弹 [DialogRegistry.showPermissionRationaleDialog] 解释 →
     *    用户确认后调用 launcher.launch；用户取消则回调 onGranted(false)
     * 3. 永久拒绝（shouldShowRequestPermissionRationale=false 且未授权） →
     *    弹"去设置"引导对话框，用户确认跳转设置页，取消则回调 onGranted(false)
     *
     * @param activity 宿主 Activity
     * @param launcher 已注册的权限 Launcher
     * @param onGranted 授权结果回调（主线程）
     */
    fun requestNotificationIfNeeded(
        activity: AppCompatActivity,
        launcher: ActivityResultLauncher<String>,
        onGranted: PermissionCallback = {}
    ) {
        // Android 13 以下无需运行时申请通知权限，直接视为已授予
        if (Build.VERSION.SDK_INT < AppConstants.Device.POST_NOTIFICATIONS_VERSION) {
            onGranted(true)
            return
        }

        val permission = android.Manifest.permission.POST_NOTIFICATIONS

        // 状态 1：已授权，直通
        if (isGranted(activity, permission)) {
            onGranted(true)
            return
        }

        // 状态 2 / 3：未授权，判断是否曾被拒绝
        val hasBeenDenied = activity.shouldShowRequestPermissionRationale(permission)
        if (hasBeenDenied) {
            // 状态 2：曾被拒绝但未勾选"不再询问"，友好解释后申请
            DialogRegistry.showPermissionRationaleDialog(
                activity = activity,
                titleRes = R.string.permission_notification_title,
                messageRes = R.string.permission_notification_msg,
                positiveRes = R.string.permission_dialog_grant,
                negativeRes = R.string.permission_dialog_dismiss,
                onPositive = {
                    launcher.launch(permission)
                },
                onNegative = {
                    onGranted(false)
                }
            )
        } else {
            // 状态 3：首次申请 或 永久拒绝
            // 区分首次与永久拒绝：通过 SharedPreferences 记录是否已申请过
            val hasRequestedBefore = hasRequestedBefore(activity, permission)
            if (!hasRequestedBefore) {
                // 首次申请，直接发起系统权限对话框
                markRequested(activity, permission)
                launcher.launch(permission)
            } else {
                // 永久拒绝，引导去设置页
                DialogRegistry.showPermissionDeniedForeverDialog(
                    activity = activity,
                    messageRes = R.string.permission_notification_rationale,
                    onPositive = {
                        gotoAppSettings(activity)
                        onGranted(false)
                    },
                    onNegative = {
                        onGranted(false)
                    }
                )
            }
        }
    }

    /**
     * 申请悬浮窗权限（[Settings.ACTION_MANAGE_OVERLAY_PERMISSION]）。
     *
     * 悬浮窗权限无系统对话框，需用户跳转设置页手动开启。本方法仅负责：
     * - 已授权 → 回调 onGranted(true)
     * - 未授权 → 弹友好解释对话框 → 用户确认后跳转设置页
     *
     * 跳转后无法立即拿到结果（用户在设置页操作），调用方需在 [Activity.onResume] 中重新检查。
     *
     * @param activity 宿主 Activity
     * @param onGranted 授权结果回调
     */
    fun requestOverlayIfNeeded(
        activity: AppCompatActivity,
        onGranted: PermissionCallback = {}
    ) {
        if (Settings.canDrawOverlays(activity)) {
            onGranted(true)
            return
        }

        DialogRegistry.showPermissionRationaleDialog(
            activity = activity,
            titleRes = R.string.permission_overlay_title,
            messageRes = R.string.permission_overlay_msg,
            positiveRes = R.string.permission_dialog_positive,
            negativeRes = R.string.permission_dialog_negative,
            onPositive = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${activity.packageName}")
                )
                activity.startActivity(intent)
                onGranted(false)
            },
            onNegative = {
                onGranted(false)
            }
        )
    }

    /**
     * 跳转到 App 详情设置页（用户可手动开启权限）。
     *
     * 目标：[Settings.ACTION_APPLICATION_DETAILS_SETTINGS] + `package:包名` URI
     *
     * @param activity 宿主 Activity
     */
    fun gotoAppSettings(activity: Activity) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", activity.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(intent)
    }

    // ===== 内部状态记录（区分首次申请与永久拒绝） =====

    private const val PREF_NAME = "permission_state"
    private const val KEY_PREFIX = "requested_"

    /**
     * 是否已申请过指定权限（用于区分"首次申请"与"永久拒绝"）。
     *
     * 系统的 `shouldShowRequestPermissionRationale` 在两种情况下都返回 false：
     * 1. 用户从未见过权限对话框（首次申请）
     * 2. 用户曾拒绝并勾选"不再询问"（永久拒绝）
     *
     * 通过本 SharedPreferences 记录区分这两种情况，避免首次申请前弹出不必要的解释对话框。
     */
    private fun hasRequestedBefore(context: Context, permission: String): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PREFIX + permission, false)
    }

    /**
     * 标记权限已申请过。
     */
    private fun markRequested(context: Context, permission: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PREFIX + permission, true).apply()
    }
}
