package com.zhenyu.video.network

import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import com.zhenyu.video.BuildConfig
import java.util.concurrent.TimeUnit

/**
 * OkHttp 客户端工厂与单例。
 *
 * 统一管理 [OkHttpClient] 实例，避免重复创建浪费连接池资源。
 * 提供两种客户端：
 * - [apiClient]：普通接口请求（超时 15s，见 [NetworkConfig.API_TIMEOUT_MS]）。
 * - [sliceClient]：视频分片下载（超时 30s，见 [NetworkConfig.SLICE_TIMEOUT_MS]）。
 *
 * 拦截器顺序（请求方向）：
 * 1. [HeaderInterceptor]（注入公共头）
 * 2. [TokenInterceptor]（注入 Token）
 * 3. [SignInterceptor]（注入签名）
 * 4. [LoggingInterceptor]（打印日志，放在最后便于看到完整请求头）
 * 5. [ErrorMappingInterceptor]（异常映射，最内层，捕获真实网络异常）
 *
 * 注意：Media3 ExoPlayer 的 [androidx.media3.datasource.okhttp.OkHttpDataSource]
 * 需注入 [sliceClient]，复用连接池，统一拦截器链路。
 *
 * @see NetworkConfig 网络配置
 */
object HttpClient {

    /** 连接池（全局共享，最大空闲 5 连接，存活 60s）。 */
    private val connectionPool = ConnectionPool(
        maxIdleConnections = NetworkConfig.MAX_IDLE_CONNECTIONS,
        keepAliveDuration = NetworkConfig.KEEP_ALIVE_MS,
        timeUnit = TimeUnit.MILLISECONDS
    )

    /** Token 提供者（默认 mock，阶段 2 接入账户模块替换）。 */
    private var tokenProvider: TokenProvider = MockTokenProvider()

    /** 签名密钥提供者（默认 mock，阶段 4 接入动态密钥替换）。 */
    private var signKeyProvider: SignKeyProvider = MockSignKeyProvider()

    /**
     * 普通接口客户端（超时 15s）。
     *
     * 用于列表、详情、弹幕、用户信息等接口请求。
     */
    val apiClient: OkHttpClient by lazy { buildClient(NetworkConfig.API_TIMEOUT_MS) }

    /**
     * 视频分片下载客户端（超时 30s）。
     *
     * 用于 HLS/DASH 分片下载、离线缓存下载。
     */
    val sliceClient: OkHttpClient by lazy { buildClient(NetworkConfig.SLICE_TIMEOUT_MS) }

    /**
     * 初始化提供者（账户/密钥模块就绪后调用）。
     *
     * 阶段 2+ 账户模块初始化后调用本方法替换 mock 提供者。
     * 注意：必须在 [apiClient] / [sliceClient] 首次访问前调用，否则无效。
     *
     * @param tokenProvider Token 提供者
     * @param signKeyProvider 签名密钥提供者
     */
    fun init(tokenProvider: TokenProvider, signKeyProvider: SignKeyProvider) {
        this.tokenProvider = tokenProvider
        this.signKeyProvider = signKeyProvider
    }

    /**
     * 构建 OkHttpClient。
     *
     * @param timeoutMs 超时时间（ms）
     * @return OkHttpClient 实例
     */
    private fun buildClient(timeoutMs: Long): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectionPool(connectionPool)
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)

        // 拦截器顺序：请求方向 1→5
        builder.addInterceptor(HeaderInterceptor())
        builder.addInterceptor(TokenInterceptor(tokenProvider))
        builder.addInterceptor(SignInterceptor(signKeyProvider))
        builder.addInterceptor(LoggingInterceptor())
        builder.addInterceptor(ErrorMappingInterceptor())

        // T5-12 环境隔离：OkHttp Body 日志由 BuildConfig.ENABLE_LOGGING 控制
        // Debug 构建启用 BASIC 级日志；Release 构建完全关闭，避免泄露接口数据
        if (BuildConfig.ENABLE_LOGGING) {
            val httpLog = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            builder.addInterceptor(httpLog)
        }

        return builder.build()
    }
}
