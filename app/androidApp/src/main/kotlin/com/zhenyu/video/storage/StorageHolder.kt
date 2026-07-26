package com.zhenyu.video.storage

import android.content.Context

/**
 * DataStore 全局持有者。
 *
 * 解耦 View 层与 DataStore 实例化：在 [com.zhenyu.video.App] 中初始化一次，
 * 其他模块通过 [StorageHolder.get] 获取单例，禁止重复创建 DataStore（会导致文件锁冲突）。
 *
 * 强制规范：
 * - 必须在 [com.zhenyu.video.App.onCreate] 中调用 [init]。
 * - 其他模块禁止直接 `new DataStoreStorage`，统一通过 [get] 获取。
 *
 * @see DataStoreStorage DataStore 实现
 */
object StorageHolder {

    /** DataStore 单例（[init] 后非空）。 */
    @Volatile
    private var instance: DataStoreStorage? = null

    /**
     * 初始化 DataStore 单例（在 [com.zhenyu.video.App.onCreate] 调用）。
     *
     * @param context 应用上下文
     */
    fun init(context: Context) {
        if (instance == null) {
            synchronized(this) {
                if (instance == null) {
                    instance = DataStoreStorage(context.applicationContext)
                }
            }
        }
    }

    /**
     * 获取 DataStore 单例。
     *
     * @return DataStore 实例
     * @throws IllegalStateException 未初始化时抛出
     */
    fun get(): DataStoreStorage = instance ?: error(
        "DataStoreStorage not initialized. Call StorageHolder.init(context) in App.onCreate()."
    )
}
