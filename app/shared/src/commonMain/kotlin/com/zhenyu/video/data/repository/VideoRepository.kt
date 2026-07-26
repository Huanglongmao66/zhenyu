package com.zhenyu.video.data.repository

import com.zhenyu.video.core.base.BaseRepository
import com.zhenyu.video.core.network.ApiResult

/**
 * 视频数据 Repository（阶段 1 实现入口）。
 *
 * 作为视频相关业务的唯一数据源，整合网络、缓存、本地数据访问。
 * ViewModel 通过本类获取视频列表、详情、弹幕等数据，禁止直接调用 [com.zhenyu.video.data.api.ApiService]。
 *
 * 数据流：
 * ```
 * VideoViewModel ──▶ VideoRepository ──▶ ApiService（网络）
 *                                  └──▶ Storage（缓存/本地）
 *                                  └──→ MemoryCache（内存缓存）
 * ```
 *
 * 缓存策略：
 * - 视频列表：网络优先，失败回退缓存。
 * - 视频详情：缓存优先，过期再请求网络。
 * - 弹幕：实时拉取，不缓存。
 *
 * @see com.zhenyu.video.core.base.BaseRepository Repository 基类
 * @see com.zhenyu.video.data.api.ApiService API 接口定义
 */
class VideoRepository : BaseRepository() {

    // TODO(T2-19): 实现 loadVideoList(page: Int): ApiResult<List<VideoMeta>>
    // TODO(T2-19): 实现 loadVideoDetail(id: String): ApiResult<VideoDetail>
    // TODO(T2-19): 实现 loadDanmaku(videoId: String): ApiResult<List<Danmaku>>
}
