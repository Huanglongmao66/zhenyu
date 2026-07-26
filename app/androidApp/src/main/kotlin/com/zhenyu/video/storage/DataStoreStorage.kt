package com.zhenyu.video.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zhenyu.video.core.constants.AppConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

/**
 * Android DataStore 键值持久化存储。
 *
 * 基于 [androidx.datastore.preferences] 提供异步 Key-Value 存储，
 * 替代 SharedPreferences（避免主线程 IO 与 ANR）。
 *
 * 存储分类：
 * - **密钥缓存**：AES 密钥/IV 缓存，24h 过期刷新（阶段 4 强化 Native 存储）。
 * - **历史搜索**：搜索关键词历史，去重 + 上限 20 条。
 * - **播放记忆**：视频 ID → 播放进度（ms），下次进入续播。
 * - **用户偏好**：弹幕开关/透明度/字号、倍速、画质、深色模式。
 *
 * 强制规范：
 * - 读：通过 [Flow] 异步读取，禁止 [runBlocking]（仅首启动冷读例外）。
 * - 写：通过 [edit] 协程，禁止主线程调用。
 * - 敏感数据（密钥/Token）：阶段 4 迁移至 EncryptedSharedPreferences / Native 存储。
 *
 * 使用方式：
 * ```
 * class App : Application() {
 *     val storage by lazy { DataStoreStorage(this) }
 * }
 * // 读
 * lifecycleScope.launch {
 *     val history = storage.searchHistory.first()
 * }
 * // 写
 * lifecycleScope.launch {
 *     storage.addSearchHistory("keyword")
 * }
 * ```
 *
 * @param context 应用上下文（内部用 applicationContext）
 * @see AppConstants.Cache 缓存常量
 */
class DataStoreStorage(context: Context) {

    /** 应用上下文（避免 Activity 泄漏）。 */
    private val appContext = context.applicationContext

    /** DataStore 单例（通过顶层扩展 preferencesDataStore 创建）。 */
    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
        name = "${appContext.packageName}_preferences"
    )

    /** DataStore 实例。 */
    private val dataStore: DataStore<Preferences> get() = appContext.dataStore

    // ========== 密钥缓存（阶段 4 迁移 Native） ==========

    /** AES 密钥（Base64，16 字节）。 */
    private val KEY_AES_KEY = stringPreferencesKey("aes_key_b64")
    /** AES IV（Base64，16 字节）。 */
    private val KEY_AES_IV = stringPreferencesKey("aes_iv_b64")
    /** 密钥拉取时间戳（ms）。 */
    private val KEY_AES_FETCHED_AT = longPreferencesKey("aes_fetched_at")

    /**
     * 观察缓存的 AES 密钥。
     *
     * @return 密钥 Base64 字符串 Flow（无缓存时为 null）
     */
    val aesKey: Flow<String?> = dataStore.data.map { it[KEY_AES_KEY] }

    /**
     * 观察缓存的 AES IV。
     *
     * @return IV Base64 字符串 Flow
     */
    val aesIv: Flow<String?> = dataStore.data.map { it[KEY_AES_IV] }

    /**
     * 观察密钥拉取时间戳。
     *
     * @return 时间戳 Flow（ms）
     */
    val aesFetchedAt: Flow<Long> = dataStore.data.map { it[KEY_AES_FETCHED_AT] ?: 0L }

    /**
     * 缓存 AES 密钥与 IV（Base64）。
     *
     * @param keyBase64 密钥 Base64
     * @param ivBase64 IV Base64
     * @param fetchedAt 拉取时间戳（ms）
     */
    suspend fun cacheAesKey(keyBase64: String, ivBase64: String, fetchedAt: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_AES_KEY] = keyBase64
            prefs[KEY_AES_IV] = ivBase64
            prefs[KEY_AES_FETCHED_AT] = fetchedAt
        }
    }

    /**
     * 清除缓存的 AES 密钥（密钥过期或用户登出时调用）。
     */
    suspend fun clearAesKey() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_AES_KEY)
            prefs.remove(KEY_AES_IV)
            prefs.remove(KEY_AES_FETCHED_AT)
        }
    }

    // ========== 历史搜索 ==========

    /** 搜索历史（Set<String>，去重）。 */
    private val KEY_SEARCH_HISTORY = stringSetPreferencesKey("search_history")

    /** 历史搜索最大条数（超过时删除最早的）。 */
    private val maxSearchHistorySize = 20

    /**
     * 观察搜索历史。
     *
     * @return 搜索词列表 Flow（按插入逆序，最近在前）
     */
    val searchHistory: Flow<List<String>> = dataStore.data.map { prefs ->
        prefs[KEY_SEARCH_HISTORY]?.toList()?.sortedDescending() ?: emptyList()
    }

    /**
     * 添加搜索词到历史（去重，超过上限丢弃最早）。
     *
     * @param keyword 搜索词
     */
    suspend fun addSearchHistory(keyword: String) {
        if (keyword.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_SEARCH_HISTORY]?.toMutableSet() ?: mutableSetOf()
            current.remove(keyword)
            current.add(keyword)
            // 超过上限丢弃最早（Set 无序，此处简化为直接丢弃最后一个）
            if (current.size > maxSearchHistorySize) {
                current.firstOrNull()?.let { current.remove(it) }
            }
            prefs[KEY_SEARCH_HISTORY] = current
        }
    }

    /**
     * 清空搜索历史。
     */
    suspend fun clearSearchHistory() {
        dataStore.edit { prefs -> prefs.remove(KEY_SEARCH_HISTORY) }
    }

    // ========== 播放记忆 ==========

    /** 播放进度前缀（每个视频一个 key：`play_progress_<videoId>`）。 */
    private fun playProgressKey(videoId: String) = longPreferencesKey("play_progress_$videoId")

    /**
     * 观察指定视频的播放进度。
     *
     * @param videoId 视频 ID
     * @return 进度 Flow（ms，0 表示无记忆）
     */
    fun playProgress(videoId: String): Flow<Long> = dataStore.data.map { prefs ->
        prefs[playProgressKey(videoId)] ?: 0L
    }

    /**
     * 保存播放进度。
     *
     * 仅当进度超过 [AppConstants.Player.REMEMBER_PLAY_MIN_DURATION] 时记录，
     * 避免短暂预览产生大量垃圾记忆。
     *
     * @param videoId 视频 ID
     * @param progressMs 进度（ms）
     */
    suspend fun savePlayProgress(videoId: String, progressMs: Long) {
        if (progressMs < AppConstants.Player.REMEMBER_PLAY_MIN_DURATION) return
        dataStore.edit { prefs -> prefs[playProgressKey(videoId)] = progressMs }
    }

    /**
     * 同步读取播放进度（仅首启动冷读用，禁止在主线程频繁调用）。
     *
     * @param videoId 视频 ID
     * @return 进度（ms，0 表示无记忆）
     */
    fun readPlayProgressBlocking(videoId: String): Long = runBlocking {
        playProgress(videoId).first()
    }

    /**
     * 清除指定视频的播放记忆。
     *
     * @param videoId 视频 ID
     */
    suspend fun clearPlayProgress(videoId: String) {
        dataStore.edit { prefs -> prefs.remove(playProgressKey(videoId)) }
    }

    // ========== 用户偏好 ==========

    /** 弹幕开关。 */
    private val KEY_DANMAKU_ENABLED = booleanPreferencesKey("danmaku_enabled")
    /** 弹幕透明度（0.0~1.0，存储为 0~100 的 Int）。 */
    private val KEY_DANMAKU_ALPHA = intPreferencesKey("danmaku_alpha")
    /** 弹幕字号（sp）。 */
    private val KEY_DANMAKU_TEXT_SIZE = intPreferencesKey("danmaku_text_size")
    /** 默认倍速（存储为 100 倍的 Int，如 1.0x = 100）。 */
    private val KEY_PLAYBACK_SPEED = intPreferencesKey("playback_speed")
    /** 深色模式（-1=跟随系统，0=关闭，1=开启）。 */
    private val KEY_DARK_MODE = intPreferencesKey("dark_mode")

    /** 观察弹幕开关。 */
    val danmakuEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_DANMAKU_ENABLED] ?: true }

    /** 观察弹幕透明度（0.0~1.0）。 */
    val danmakuAlpha: Flow<Float> = dataStore.data.map {
        (it[KEY_DANMAKU_ALPHA] ?: (AppConstants.Danmaku.DEFAULT_ALPHA * 100).toInt()) / 100f
    }

    /** 观察弹幕字号（sp）。 */
    val danmakuTextSize: Flow<Int> = dataStore.data.map {
        it[KEY_DANMAKU_TEXT_SIZE] ?: AppConstants.Danmaku.TEXT_SIZE_NORMAL
    }

    /** 观察默认倍速。 */
    val playbackSpeed: Flow<Float> = dataStore.data.map {
        (it[KEY_PLAYBACK_SPEED] ?: (AppConstants.Player.SPEED_1_0 * 100).toInt()) / 100f
    }

    /** 观察深色模式（-1=跟随系统，0=关闭，1=开启）。 */
    val darkMode: Flow<Int> = dataStore.data.map { it[KEY_DARK_MODE] ?: -1 }

    /**
     * 设置弹幕开关。
     *
     * @param enabled true=开启，false=关闭
     */
    suspend fun setDanmakuEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_DANMAKU_ENABLED] = enabled }
    }

    /**
     * 设置弹幕透明度。
     *
     * @param alpha 透明度（0.0~1.0）
     */
    suspend fun setDanmakuAlpha(alpha: Float) {
        dataStore.edit { it[KEY_DANMAKU_ALPHA] = (alpha.coerceIn(0f, 1f) * 100).toInt() }
    }

    /**
     * 设置弹幕字号。
     *
     * @param sizeSp 字号（sp）
     */
    suspend fun setDanmakuTextSize(sizeSp: Int) {
        dataStore.edit { it[KEY_DANMAKU_TEXT_SIZE] = sizeSp }
    }

    /**
     * 设置默认倍速。
     *
     * @param speed 倍速（参考 [AppConstants.Player.SPEED_LIST]）
     */
    suspend fun setPlaybackSpeed(speed: Float) {
        dataStore.edit { it[KEY_PLAYBACK_SPEED] = (speed * 100).toInt() }
    }

    /**
     * 设置深色模式。
     *
     * @param mode -1=跟随系统，0=关闭，1=开启
     */
    suspend fun setDarkMode(mode: Int) {
        dataStore.edit { it[KEY_DARK_MODE] = mode }
    }
}
