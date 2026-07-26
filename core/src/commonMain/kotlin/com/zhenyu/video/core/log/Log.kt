package com.zhenyu.video.core.log

import com.zhenyu.video.core.constants.AppConstants

/**
 * 跨平台日志统一入口（阶段 1 实现入口）。
 *
 * 将 Android `Timber`、iOS `os_log`、JVM `java.util.logging` 等平台日志统一抽象，
 * 业务代码统一调用 [Log] 而非直接调用平台 API。
 *
 * 行为规范：
 * - Debug 构建（[AppConstants.DEBUG] == true）：开启详细日志，允许打印调用栈。
 * - Release 构建：关闭密钥/视频地址/隐私信息打印，仅保留错误日志。
 * - 禁止在日志中打印：AES 密钥、IV、用户 token、视频播放地址、个人隐私信息。
 *
 * @see AppConstants.DEBUG 全局调试开关
 */
object Log {

    // TODO(T1-9): 实现 i(tag, msg) / d / w / e(msg, throwable) 跨平台日志接口
    // TODO(T1-9): Android 端委托 Timber，iOS 端委托 os_log，JVM 端委托 java.util.logging
    // TODO(T1-9): Release 构建接入日志脱敏过滤器
}
