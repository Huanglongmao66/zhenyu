package com.zhenyu.video.network

import com.zhenyu.video.BuildConfig
import com.zhenyu.video.core.constants.AppConstants

/**
 * 网络配置常量。
 *
 * 集中管理 BaseUrl、超时、连接池、重试等网络层全局配置，
 * 业务代码禁止硬编码网络参数，统一引用本对象。
 *
 * **T5-12 环境隔离**：
 * - `BASE_URL`、`VIDEO_CDN_BASE_URL`、`USE_MOCK` 改为引用 `BuildConfig` 字段，
 *   由 `app/androidApp/build.gradle.kts` 中 `defaultConfig` / `buildTypes` 按 debug/release 切换。
 * - 测试包（debug）：mock 数据 + 测试域名
 * - 正式包（release）：真实域名 + 关闭 mock
 *
 * @see AppConstants.Network 网络常量
 * @see com.zhenyu.video.BuildConfig
 */
object NetworkConfig {

    /**
     * 接口 BaseUrl（T5-12 改为 BuildConfig 注入）。
     *
     * - Debug 构建：`https://api-dev.zhenyu.video/`（测试环境）
     * - Release 构建：`https://api.zhenyu.video/`（正式环境）
     */
    val BASE_URL: String get() = BuildConfig.BASE_URL

    /**
     * 视频分片下载 BaseUrl（T5-12 改为 BuildConfig 注入）。
     *
     * - Debug 构建：`https://cdn-dev.zhenyu.video/`（测试 CDN）
     * - Release 构建：`https://cdn.zhenyu.video/`（正式 CDN）
     */
    val VIDEO_CDN_BASE_URL: String get() = BuildConfig.VIDEO_CDN_BASE_URL

    /**
     * 是否启用本地 Mock 数据（T5-12 改为 BuildConfig 注入）。
     *
     * - true：[com.zhenyu.video.data.repository.VideoRepository] 等仓库直接返回
     *   [com.zhenyu.video.data.mock.MockDataStore] 内存数据，不发起真实 HTTP 请求。
     * - false：走真实 OkHttp 接口（阶段 4 接入服务端后切 false）。
     *
     * 默认 Debug 构建启用 mock（避免无服务端时阻塞 UI 联调），Release 构建关闭。
     */
    val USE_MOCK: Boolean get() = BuildConfig.USE_MOCK

    /** Mock 模式下模拟网络延迟（单位：ms），用于真实呈现 Loading/刷新状态。 */
    const val MOCK_LATENCY_MS: Long = 600L

    /** 普通接口超时（单位：ms，见 [AppConstants.Network.API_TIMEOUT]）。 */
    const val API_TIMEOUT_MS: Long = AppConstants.Network.API_TIMEOUT * 1000L

    /** 视频分片下载超时（单位：ms，见 [AppConstants.Network.SLICE_TIMEOUT]）。 */
    const val SLICE_TIMEOUT_MS: Long = AppConstants.Network.SLICE_TIMEOUT * 1000L

    /** 连接池最大空闲连接数（见 [AppConstants.Network.MAX_IDLE_CONNECTIONS]）。 */
    const val MAX_IDLE_CONNECTIONS: Int = AppConstants.Network.MAX_IDLE_CONNECTIONS

    /** 空闲连接存活时间（单位：ms，见 [AppConstants.Network.KEEP_ALIVE_DURATION]）。 */
    const val KEEP_ALIVE_MS: Long = AppConstants.Network.KEEP_ALIVE_DURATION * 1000L

    /** 网络重试间隔（单位：ms，见 [AppConstants.Network.RETRY_INTERVAL]）。 */
    const val RETRY_INTERVAL_MS: Long = AppConstants.Network.RETRY_INTERVAL

    /** 请求重试最大次数（接口失败重试，区别于播放器重试 [AppConstants.Player.MAX_RETRY]）。 */
    const val MAX_RETRY: Int = 2

    /** 全局请求头：User-Agent 标识。 */
    const val HEADER_USER_AGENT: String = "zhenyu-video/1.0 (Android)"

    /** 全局请求头：平台标识。 */
    const val HEADER_PLATFORM: String = "android"

    /** 全局请求头：App 版本号。 */
    const val HEADER_APP_VERSION: String = "1.0.0"

    /** 全局请求头：Token 字段名。 */
    const val HEADER_TOKEN_KEY: String = "Authorization"

    /** 全局请求头：签名字段名。 */
    const val HEADER_SIGN_KEY: String = "X-Sign"

    /** 全局请求头：时间戳字段名（用于签名防篡改）。 */
    const val HEADER_TIMESTAMP_KEY: String = "X-Timestamp"
}
