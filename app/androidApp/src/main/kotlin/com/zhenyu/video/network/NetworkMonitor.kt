package com.zhenyu.video.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.stateIn

/**
 * 网络状态枚举。
 *
 * 用于 UI 层渲染无网提示、弱网降级、流量计费警告等。
 *
 * @see NetworkMonitor 网络监听器
 */
sealed class NetworkStatus {

    /** 无网络连接。 */
    data object Disconnected : NetworkStatus()

    /** WiFi 连接（不计费，可放心缓存/播放）。 */
    data object Wifi : NetworkStatus()

    /** 移动网络（计费，需提示用户是否继续播放/缓存）。 */
    data object Mobile : NetworkStatus()

    /** 弱网（信号差，需降级画质/减少预加载）。 */
    data object Weak : NetworkStatus()

    /** 以太网（有线连接，不计费）。 */
    data object Ethernet : NetworkStatus()

    /** 未知网络类型（无法判定）。 */
    data object Unknown : NetworkStatus()
}

/**
 * 网络状态监听器（基于 [ConnectivityManager.NetworkCallback]）。
 *
 * 提供 [networkStatus] StateFlow，UI/Repository 通过订阅感知网络变化，
 * 避免在每次请求前同步调用 `getActiveNetworkInfo()`（已废弃且阻塞主线程）。
 *
 * 应用场景：
 * - 无网时展示无网页，禁止发起请求。
 * - WiFi→流量切换时提示用户是否继续播放（流量计费警告）。
 * - 弱网时降低预加载、关闭高清画质。
 * - 缓存任务仅在 WiFi 下执行。
 *
 * 强制规范：
 * - 必须在 [com.zhenyu.video.App.onCreate] 调用 [start] 注册回调。
 * - 在 [com.zhenyu.video.App.onTerminate] 或 ComponentCallbacks 调用 [stop] 注销。
 * - 通过 [NetworkStatus] 枚举判断，禁止业务代码直接访问 [ConnectivityManager]。
 *
 * @param context 应用上下文
 */
class NetworkMonitor(private val context: Context) {

    /** 系统连接管理器。 */
    private val connectivityManager: ConnectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /** 网络状态 StateFlow（默认 Unknown，[start] 后更新）。 */
    private val _networkStatus = MutableStateFlow<NetworkStatus>(NetworkStatus.Unknown)
    val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    /** 网络回调（注册/注销时使用）。 */
    private var callback: ConnectivityManager.NetworkCallback? = null

    /**
     * 启动网络监听（注册 [ConnectivityManager.NetworkCallback]）。
     *
     * 必须在 [com.zhenyu.video.App.onCreate] 调用。
     */
    fun start() {
        if (callback != null) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _networkStatus.value = queryCurrentStatus()
            }

            override fun onLost(network: Network) {
                _networkStatus.value = NetworkStatus.Disconnected
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                _networkStatus.value = mapCapabilities(capabilities)
            }
        }
        connectivityManager.registerNetworkCallback(request, cb)
        callback = cb
        // 立即查询一次初始状态
        _networkStatus.value = queryCurrentStatus()
    }

    /**
     * 停止网络监听（注销回调）。
     *
     * 在 [com.zhenyu.video.App.onTerminate] 调用，避免回调泄漏。
     */
    fun stop() {
        callback?.let { connectivityManager.unregisterNetworkCallback(it) }
        callback = null
    }

    /**
     * 同步查询当前网络状态（仅用于首启动冷读，禁止频繁调用）。
     *
     * @return 当前网络状态
     */
    fun queryCurrentStatus(): NetworkStatus {
        val network = connectivityManager.activeNetwork ?: return NetworkStatus.Disconnected
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return NetworkStatus.Unknown
        return mapCapabilities(caps)
    }

    /**
     * 将 [NetworkCapabilities] 映射为 [NetworkStatus]。
     *
     * @param caps 系统网络能力
     * @return 网络状态枚举
     */
    private fun mapCapabilities(caps: NetworkCapabilities): NetworkStatus {
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return NetworkStatus.Disconnected
        }
        // 弱网判定：信号强度低（API 29+ 可用，低版本跳过弱网判定）
        val isWeak = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val signalStrength = caps.signalStrength
            signalStrength in 0..30
        } else {
            false
        }
        if (isWeak) {
            return NetworkStatus.Weak
        }
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkStatus.Wifi
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkStatus.Mobile
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkStatus.Ethernet
            else -> NetworkStatus.Unknown
        }
    }

    /**
     * 便捷判断是否联网（任何可上网状态）。
     *
     * @return true=已联网（WiFi/移动/以太网/弱网），false=无网/未知
     */
    fun isOnline(): Boolean = when (_networkStatus.value) {
        NetworkStatus.Wifi, NetworkStatus.Mobile, NetworkStatus.Ethernet, NetworkStatus.Weak -> true
        else -> false
    }

    /**
     * 便捷判断是否 WiFi 网络（用于缓存任务判断）。
     *
     * @return true=WiFi，false=其他
     */
    fun isWifi(): Boolean = _networkStatus.value == NetworkStatus.Wifi

    /**
     * 便捷判断是否计费网络（移动网络/弱网）。
     *
     * @return true=计费，false=不计费（WiFi/以太网/无网）
     */
    fun isMetered(): Boolean = when (_networkStatus.value) {
        NetworkStatus.Mobile, NetworkStatus.Weak -> true
        else -> false
    }
}
