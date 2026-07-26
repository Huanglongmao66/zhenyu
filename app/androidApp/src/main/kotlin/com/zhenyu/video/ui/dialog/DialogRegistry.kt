package com.zhenyu.video.ui.dialog

/**
 * 自定义弹窗集合（阶段 2/3 实现入口）。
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
    // TODO(T2-10): 实现 MobileNetworkDialog
    // TODO(T5-10): 实现 PermissionDialog
}
