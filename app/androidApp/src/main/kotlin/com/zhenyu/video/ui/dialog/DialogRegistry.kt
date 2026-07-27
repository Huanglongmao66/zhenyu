package com.zhenyu.video.ui.dialog

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.zhenyu.video.R

/**
 * 自定义弹窗集合（阶段 2/3/5 实现入口）。
 *
 * 集中放置全局通用弹窗，统一风格：居中、圆角、与 APP 主题一致，
 * **禁止系统原生突兀弹窗**。
 *
 * 规划弹窗：
 * - **ErrorRetryDialog**：播放失败重试弹窗（统一错误码 + 友好文案 + 重试按钮）。
 * - **MobileNetworkDialog**：流量播放轻量提示（继续播放 / 暂停，**无强制阻断**）。
 * - **PermissionDialog**：权限申请说明弹窗（存储/后台/悬浮窗，文案友好）。
 * - **SpeedPickerDialog**：倍速选择弹窗（0.5x~2.0x 六档）。
 * - **QualityPickerDialog**：画质选择弹窗。
 *
 * 强制规范：
 * - 弱网/流量播放轻量提示，支持继续/暂停，**无强制阻断**。
 * - 权限弹窗文案友好，说明用途，**无强制骚扰**。
 * - 自定义弹窗居中、圆角，与 APP 风格统一。
 *
 * @see com.zhenyu.video.core.constants.AppConstants.Player.SPEED_LIST 倍速档位
 */
object DialogRegistry {

    // TODO(T2-6): 实现 ErrorRetryDialog
    // TODO(T2-9): 实现 SpeedPickerDialog
    // TODO(T2-10): 实现 MobileNetworkDialog（已实现 showMobileNetworkDialog）

    /**
     * 显示流量播放提示对话框（T5-10）。
     *
     * 用户在移动网络下播放视频时弹出，提示可能产生流量费用。
     *
     * **无强制阻断**：
     * - 正向按钮"继续播放"：用户确认后继续播放，不做任何拦截。
     * - 负向按钮"暂停"：用户取消后暂停播放（而非禁止），用户可随时手动恢复。
     * - 默认允许继续播放，不强制用户必须选择。
     *
     * @param activity 宿主 Activity
     * @param onContinue 用户点击"继续播放"回调
     * @param onPause 用户点击"暂停"回调
     */
    fun showMobileNetworkDialog(
        activity: AppCompatActivity,
        onContinue: () -> Unit = {},
        onPause: () -> Unit = {}
    ) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.network_mobile_warning)
            .setPositiveButton(R.string.network_continue) { dialog, _ ->
                dialog.dismiss()
                onContinue()
            }
            .setNegativeButton(R.string.network_pause) { dialog, _ ->
                dialog.dismiss()
                onPause()
            }
            .setCancelable(true)
            .show()
    }

    /**
     * 显示权限说明对话框（T5-10）。
     *
     * 使用 [MaterialAlertDialogBuilder] 构造 Material3 风格圆角居中弹窗，
     * 自动适配亮色/暗色主题（颜色由 [com.zhenyu.video.R.style.Theme_Zhenyu] 控制）。
     *
     * **无强制骚扰**：
     * - 负向按钮文案统一为"暂不"或"拒绝"，用户取消后不再重复弹（由调用方控制频次）。
     * - 正向按钮文案根据场景灵活配置（"允许"/"去设置"）。
     *
     * @param activity 宿主 Activity
     * @param titleRes 标题字符串资源
     * @param messageRes 说明文案字符串资源（必须明确权限用途）
     * @param positiveRes 正向按钮文案
     * @param negativeRes 负向按钮文案
     * @param onPositive 正向按钮点击回调
     * @param onNegative 负向按钮点击回调（默认空，用户取消即关闭对话框）
     */
    fun showPermissionRationaleDialog(
        activity: AppCompatActivity,
        @StringRes titleRes: Int,
        @StringRes messageRes: Int,
        @StringRes positiveRes: Int,
        @StringRes negativeRes: Int,
        onPositive: () -> Unit = {},
        onNegative: () -> Unit = {}
    ) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(titleRes)
            .setMessage(messageRes)
            .setPositiveButton(positiveRes) { dialog, _ ->
                dialog.dismiss()
                onPositive()
            }
            .setNegativeButton(negativeRes) { dialog, _ ->
                dialog.dismiss()
                onNegative()
            }
            .setCancelable(true)
            .show()
    }

    /**
     * 显示"权限已被永久拒绝"对话框（T5-10）。
     *
     * 用户曾拒绝并勾选"不再询问"后调用，引导用户跳转系统设置页手动开启权限。
     *
     * 文案规范：
     * - 标题使用 [R.string.permission_rationale_title]（"权限说明"）
     * - 内容使用调用方传入的 [messageRes]（如"通知权限被拒绝后，... 是否前往设置开启？"）
     * - 正向按钮 [R.string.permission_dialog_positive]（"去设置"）
     * - 负向按钮 [R.string.permission_dialog_negative]（"暂不"）
     *
     * @param activity 宿主 Activity
     * @param messageRes 引导去设置的文案资源
     * @param onPositive 用户点击"去设置"回调（应跳转设置页）
     * @param onNegative 用户点击"暂不"回调
     */
    fun showPermissionDeniedForeverDialog(
        activity: AppCompatActivity,
        @StringRes messageRes: Int,
        onPositive: () -> Unit = {},
        onNegative: () -> Unit = {}
    ) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.permission_rationale_title)
            .setMessage(messageRes)
            .setPositiveButton(R.string.permission_dialog_positive) { dialog, _ ->
                dialog.dismiss()
                onPositive()
            }
            .setNegativeButton(R.string.permission_dialog_negative) { dialog, _ ->
                dialog.dismiss()
                onNegative()
            }
            .setCancelable(true)
            .show()
    }
}
