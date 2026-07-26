package com.zhenyu.video.data.api

/**
 * 服务端 API 接口定义（阶段 1 实现入口）。
 *
 * 集中声明所有 HTTP 接口，对应 [技术文档 §6.7 服务端接口表](docs/技术文档.md)。
 * 实现由 OkHttp（Android）/ Ktor Client（其他端）完成，Repository 调用本接口而非裸 HTTP。
 *
 * 接口列表：
 * | 方法 | 路径 | 说明 |
 * |------|------|------|
 * | GET | `/api/key` | 动态 AES 密钥下发 |
 * | GET | `/api/videos` | 视频元数据列表 |
 * | GET | `/api/video/{id}` | 单视频详情 + 时效播放地址 |
 * | GET | `/api/danmaku/{id}` | 弹幕列表 |
 * | POST | `/api/sign` | 请求签名校验 |
 *
 * 强制规范：
 * - 普通接口超时：[com.zhenyu.video.core.constants.AppConstants.Network.API_TIMEOUT]（15s）。
 * - 视频分片下载超时：[com.zhenyu.video.core.constants.AppConstants.Network.SLICE_TIMEOUT]（30s）。
 * - 所有请求统一携带 Token、签名、防篡改头。
 */
interface ApiService {

    // TODO(T1-5): 实现 fetchAesKey(): AesKeyResponse
    // TODO(T1-5): 实现 fetchVideoList(page: Int): List<VideoMeta>
    // TODO(T1-5): 实现 fetchVideoDetail(id: String): VideoDetail
    // TODO(T2-19): 实现 fetchDanmaku(videoId: String): List<Danmaku>
    // TODO(T4-6): 实现签名校验接口
}
