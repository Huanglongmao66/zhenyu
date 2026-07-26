package com.zhenyu.video.platform.ffmpeg

/**
 * FFmpeg 辅助工具（阶段 4 实现入口）。
 *
 * **仅作辅助**，不替换 ExoPlayer 内核。负责奇葩编码兼容、视频截取、帧图片提取、
 * 短视频裁剪、视频修复。
 *
 * 强制规范（详见 [注意事项 §五](docs/注意事项.md)）：
 * - **仅作辅助**，不替换 ExoPlayer 内核。
 * - 所有执行放 `Dispatchers.IO` 子线程，**严禁主线程**，杜绝 ANR。
 * - 命令统一工具类封装，禁止业务代码拼接命令。
 * - 每次执行完**必须释放 native 资源、销毁会话**，防 OOM。
 * - 异常视频兼容做降级封装：硬解 → 软解 → FFmpeg，禁止硬编码机型。
 * - 截图/帧提取/裁剪统一返回密封状态类（成功/失败/取消）。
 * - ABI 仅适配 `arm64-v8a`/`armeabi-v7a`，放弃 x86。
 * - ⚠️ `ffmpeg-kit` 已停维，阶段 4 前必须评估替代（自编 so / Media3 Transformer）。
 *
 * 降级链路：
 * ```
 * ExoPlayer 硬解（默认） → Media3 内置软解 → FFmpeg 转码
 * ```
 */
object FfmpegManager {

    // TODO(T4-1): 评估 ffmpeg-kit 替代方案（自编 so / Media3 Transformer）
    // TODO(T4-8): 集成 FFmpeg so 库（ABI: arm64-v8a, armeabi-v7a）
    // TODO(T4-9): 实现命令统一封装、Dispatchers.IO 子线程、native 资源释放
    // TODO(T4-10): 实现异常格式兼容播放降级链路（硬解→软解→FFmpeg 转码）
    // TODO(T4-11): 实现视频帧截图 / 封面提取（密封状态类返回）
    // TODO(T4-12): 实现短视频裁剪 / 片段截取（密封状态类返回）
}
