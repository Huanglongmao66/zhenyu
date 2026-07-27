package com.zhenyu.video.data.repository

import com.zhenyu.video.core.constants.AppConstants
import com.zhenyu.video.core.network.ApiResult
import com.zhenyu.video.core.network.NetworkError
import com.zhenyu.video.data.mock.MockDataStore
import com.zhenyu.video.data.model.Category
import com.zhenyu.video.data.model.KeyResponse
import com.zhenyu.video.data.model.PageResult
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.data.model.VideoDetail
import com.zhenyu.video.network.NetworkConfig
import kotlinx.coroutines.delay

/**
 * 视频数据仓库。
 *
 * 提供视频列表、详情、分类等数据访问能力，ViewModel 通过本仓库获取数据，
 * 禁止 ViewModel 直接调用 OkHttp 或解析 JSON。
 *
 * 阶段 1 首期接口路径为 mock 定义，阶段 4 接入真实服务端后切换。
 * 所有方法均为 `suspend`，必须在协程中调用。
 *
 * 数据源切换：
 * - [NetworkConfig.USE_MOCK] = true（阶段 1-3 默认）：直接读取 [MockDataStore] 内存数据，
 *   并模拟 [NetworkConfig.MOCK_LATENCY_MS] 网络延迟，便于真实呈现 Loading/刷新状态。
 * - [NetworkConfig.USE_MOCK] = false（阶段 4+）：走 [BaseRepository.apiGet] 真实 OkHttp 请求。
 *
 * @see BaseRepository 仓库基类
 * @see MockDataStore 内存 Mock 数据中心
 */
class VideoRepository : BaseRepository() {

    /**
     * 拉取首页 Feed 视频列表。
     *
     * @param page 页码（从 1 开始）
     * @param pageSize 每页条数
     * @return 分页视频列表
     */
    suspend fun fetchHomeFeed(page: Int = 1, pageSize: Int = 20): ApiResult<PageResult<Video>> {
        if (NetworkConfig.USE_MOCK) {
            return mockDelay { MockDataStore.fetchHomeFeed(page, pageSize) }
        }
        return apiGet(
            path = "video/feed",
            query = mapOf("page" to page.toString(), "page_size" to pageSize.toString())
        )
    }

    /**
     * 拉取发现页分类列表。
     *
     * @return 分类列表
     */
    suspend fun fetchCategories(): ApiResult<List<Category>> {
        if (NetworkConfig.USE_MOCK) {
            return mockDelay { MockDataStore.fetchCategories() }
        }
        return apiGet(path = "category/list")
    }

    /**
     * 按分类拉取视频列表（发现页/找片页）。
     *
     * @param categoryId 分类 ID
     * @param page 页码
     * @param pageSize 每页条数
     * @return 分页视频列表
     */
    suspend fun fetchVideosByCategory(
        categoryId: String,
        page: Int = 1,
        pageSize: Int = 20
    ): ApiResult<PageResult<Video>> {
        if (NetworkConfig.USE_MOCK) {
            return mockDelay { MockDataStore.fetchVideosByCategory(categoryId, page, pageSize) }
        }
        return apiGet(
            path = "video/list",
            query = mapOf(
                "category_id" to categoryId,
                "page" to page.toString(),
                "page_size" to pageSize.toString()
            )
        )
    }

    /**
     * 拉取排行榜视频列表。
     *
     * @param type 榜单类型（`day`/`week`/`month`）
     * @return 视频列表
     */
    suspend fun fetchRankList(type: String): ApiResult<List<Video>> {
        if (NetworkConfig.USE_MOCK) {
            return mockDelay { MockDataStore.fetchRankList(type) }
        }
        return apiGet(
            path = "video/rank",
            query = mapOf("type" to type)
        )
    }

    /**
     * 搜索视频。
     *
     * @param keyword 关键词
     * @param page 页码
     * @param pageSize 每页条数
     * @return 分页视频列表
     */
    suspend fun search(
        keyword: String,
        page: Int = 1,
        pageSize: Int = 20
    ): ApiResult<PageResult<Video>> {
        if (NetworkConfig.USE_MOCK) {
            return mockDelay { MockDataStore.search(keyword, page, pageSize) }
        }
        return apiGet(
            path = "video/search",
            query = mapOf(
                "keyword" to keyword,
                "page" to page.toString(),
                "page_size" to pageSize.toString()
            )
        )
    }

    /**
     * 拉取视频详情。
     *
     * @param videoId 视频 ID
     * @return 视频详情（找不到时返回 404 错误）
     */
    suspend fun fetchVideoDetail(videoId: String): ApiResult<VideoDetail> {
        if (NetworkConfig.USE_MOCK) {
            delay(NetworkConfig.MOCK_LATENCY_MS)
            val detail = MockDataStore.fetchVideoDetail(videoId)
            return if (detail != null) {
                ApiResult.Success(detail)
            } else {
                ApiResult.Error(NetworkError.ClientError(404))
            }
        }
        return apiGet(
            path = "video/detail",
            query = mapOf("id" to videoId)
        )
    }

    /**
     * 拉取热门搜索词。
     *
     * @return 热搜词列表
     */
    suspend fun fetchHotSearch(): ApiResult<List<String>> {
        if (NetworkConfig.USE_MOCK) {
            return mockDelay { MockDataStore.fetchHotSearch() }
        }
        return apiGet(path = "search/hot")
    }

    /**
     * 拉取 AES 密钥（T4-2 服务端动态密钥下发接口）。
     *
     * 服务端返回 Base64 编码的密钥与 IV，客户端 24h 过期自动刷新。
     * 接口需走 HTTPS + 签名 + Token 鉴权。
     *
     * Mock 模式下返回固定 mock 密钥（仅用于阶段 1-3 单元测试联调），
     * 阶段 4+ 服务端就绪后将 [NetworkConfig.USE_MOCK] 置 false 自动切换为真实接口。
     *
     * @return 密钥响应（Base64 编码的 key/iv + 过期时间 + 版本号）
     */
    suspend fun fetchCryptoKey(): ApiResult<KeyResponse> {
        if (NetworkConfig.USE_MOCK) {
            // mock 模式：返回固定 mock 密钥，24h 后过期
            return mockDelay {
                KeyResponse(
                    key = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
                    iv = "EBESExQVFhcYGRobHB0eHwICEQkSGRsdHiAhIiMk",
                    expireAt = System.currentTimeMillis() +
                        AppConstants.Crypto.KEY_EXPIRE_HOURS * 3600_000L,
                    version = 1
                )
            }
        }
        return apiGet(path = "crypto/key")
    }

    /**
     * Mock 模式统一延迟包装：模拟网络耗时后返回 [ApiResult.Success]。
     *
     * @param T 业务数据类型
     * @param block 数据生产块
     * @return 成功结果（包装为 [ApiResult.Success]）
     */
    private suspend fun <T> mockDelay(block: () -> T): ApiResult<T> {
        delay(NetworkConfig.MOCK_LATENCY_MS)
        return ApiResult.Success(block())
    }
}
