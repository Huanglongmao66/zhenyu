package com.zhenyu.video.core.storage

/**
 * 跨平台持久化存储抽象（阶段 1 实现入口）。
 *
 * 抽象 SharedPreferences / DataStore / 文件缓存 / 内存缓存等存储能力，
 * 业务代码统一通过 [Storage] 接口访问，禁止直接调用平台存储 API。
 *
 * 存储分类：
 * - **键值存储**：用户偏好、密钥缓存、播放记忆、历史搜索（Android 用 DataStore）。
 * - **文件缓存**：视频分片缓存、图片缓存（Android 用分区存储）。
 * - **内存缓存**：热门数据、配置信息（用 Map + 过期时间）。
 *
 * 强制规范：
 * - 视频缓存根目录名：[com.zhenyu.video.core.constants.AppConstants.Cache.CACHE_DIR_NAME]。
 * - 缓存目录隔离：每个视频独立子目录，禁止混放。
 * - 缓存上限：[com.zhenyu.video.core.constants.AppConstants.Cache.MAX_CACHE_SIZE]，达阈值自动清理。
 * - 分区存储：Android 10+ 严格遵循分区存储规范。
 *
 * @see com.zhenyu.video.core.constants.AppConstants.Cache 缓存常量
 */
interface Storage {

    // TODO(T1-10): 实现 Key-Value 读写（Boolean / Int / String / ByteArray）
    // TODO(T1-10): 实现文件缓存读写（视频分片、图片）
    // TODO(T1-10): 实现内存缓存读写（带过期时间）
    // TODO(T3-13): 接入 Media3 DownloadManager 视频分片缓存
}
