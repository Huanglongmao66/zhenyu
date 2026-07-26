package com.zhenyu.video.data.mock

import com.zhenyu.video.data.model.Author
import com.zhenyu.video.data.model.Category
import com.zhenyu.video.data.model.Episode
import com.zhenyu.video.data.model.PageResult
import com.zhenyu.video.data.model.Video
import com.zhenyu.video.data.model.VideoDetail

/**
 * 内存 Mock 数据中心（阶段 2-3 占位）。
 *
 * 在 [com.zhenyu.video.network.NetworkConfig.USE_MOCK] 为 true 时，
 * 由 [com.zhenyu.video.data.repository.VideoRepository] 直接读取本对象内存数据返回，
 * 不发起真实 HTTP 请求，便于在无服务端情况下完成 UI 联调。
 *
 * 数据范围：
 * - 首页 Feed / 分类列表 / 排行榜 / 搜索 / 详情 / 热搜词。
 * - 涵盖长视频（带剧集）与短视频（单条）两种形态。
 * - 封面/头像统一使用 picsum.photos 占位图，播放地址使用 Google 公开测试流。
 *
 * 强制规范：
 * - **禁止**在 Release 构建中依赖本类数据，阶段 4 接入真实服务端后必须将
 *   [com.zhenyu.video.network.NetworkConfig.USE_MOCK] 置 false。
 * - Mock 数据不带敏感字段（无 Token / 无真实签名密钥）。
 * - 修改 mock 数据请同步更新 [开发要点记录]（docs/开发要点记录.md）。
 *
 * @see Video 视频基础 DTO
 * @see VideoDetail 视频详情 DTO
 */
object MockDataStore {

    /** 单页默认条数（与 [com.zhenyu.video.feature.home.HomeViewModel] 的 pageSize 一致）。 */
    private const val DEFAULT_PAGE_SIZE: Int = 20

    /** Mock 总视频数（足够支持多页加载测试）。 */
    private const val TOTAL_VIDEO_COUNT: Int = 47

    /** 分类列表（发现页 Tab + 找片页分类筛选共用）。 */
    private val categories: List<Category> = listOf(
        Category(id = "c_recommend", name = "推荐", sort = 0),
        Category(id = "c_movie", name = "影视", sort = 1),
        Category(id = "c_anime", name = "动漫", sort = 2),
        Category(id = "c_game", name = "游戏", sort = 3),
        Category(id = "c_music", name = "音乐", sort = 4),
        Category(id = "c_tech", name = "科技", sort = 5),
        Category(id = "c_life", name = "生活", sort = 6),
        Category(id = "c_sport", name = "体育", sort = 7)
    )

    /** 热门搜索词（找片页搜索框点击时展示）。 */
    private val hotSearchKeywords: List<String> = listOf(
        "庆余年", "流浪地球", "三体", "原神", "黑神话悟空",
        "AI 大模型", "iPhone 16", "巴黎奥运", "周杰伦", "B 站晚会"
    )

    /** 视频池（按 id 顺序生成，用于 Feed/分类/搜索/榜单）。 */
    private val allVideos: List<Video> = buildList {
        // 已知的开源/公共测试视频流，ExoPlayer 可直接播放
        val samplePlayUrls = listOf(
            "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny.mp4",
            "https://storage.googleapis.com/exoplayer-test-media-0/ElephantsDream.mp4",
            "https://storage.googleapis.com/exoplayer-test-media-0/ForBiggerBlazes.mp4",
            "https://storage.googleapis.com/exoplayer-test-media-0/ForBiggerEscapes.mp4",
            "https://storage.googleapis.com/exoplayer-test-media-0/ForBiggerFun.mp4",
            "https://storage.googleapis.com/exoplayer-test-media-0/ForBiggerJoyrides.mp4",
            "https://storage.googleapis.com/exoplayer-test-media-0/ForBiggerMeltdowns.mp4",
            "https://storage.googleapis.com/exoplayer-test-media-0/Sintel.mp4"
        )
        // 标题素材池（轮询组合）
        val titlePrefixes = listOf(
            "【4K】年度必看", "【独家】深度解析", "【完整版】经典重温",
            "【高燃】名场面", "【治愈】深夜放送", "【硬核】技术拆解",
            "【幕后】花絮揭秘", "【纯享】演唱会版"
        )
        val titleSuffixes = listOf(
            "之巅 - 真宇解说",
            "全记录 - 真宇出品",
            "完整版 - 1080P 收藏",
            "高燃剪辑 - 第一视角",
            "深度剖析 - 行业揭秘",
            "幕后故事 - 一线采访"
        )
        val tagPool = listOf(
            "影视", "动漫", "游戏", "音乐", "科技", "生活", "体育",
            "4K", "高燃", "治愈", "硬核", "纯享", "解说", "幕后"
        )
        // 作者素材池
        val authors = listOf(
            Author(id = "u_001", name = "真宇影视", avatar = "https://picsum.photos/id/1011/100/100"),
            Author(id = "u_002", name = "动漫杂谈社", avatar = "https://picsum.photos/id/1012/100/100"),
            Author(id = "u_003", name = "硬核科技局", avatar = "https://picsum.photos/id/1013/100/100"),
            Author(id = "u_004", name = "音乐现场", avatar = "https://picsum.photos/id/1014/100/100"),
            Author(id = "u_005", name = "游戏时刻", avatar = "https://picsum.photos/id/1015/100/100"),
            Author(id = "u_006", name = "生活美学家", avatar = "https://picsum.photos/id/1016/100/100"),
            Author(id = "u_007", name = "体育直击", avatar = "https://picsum.photos/id/1017/100/100"),
            Author(id = "u_008", name = "幕后探班", avatar = "https://picsum.photos/id/1018/100/100")
        )

        repeat(TOTAL_VIDEO_COUNT) { idx ->
            val id = "v_${(idx + 1).toString().padStart(3, '0')}"
            val catIdx = idx % categories.size
            val categoryId = categories[catIdx].id
            // 时长 30s ~ 25min（ms）
            val durationMs = (30_000L + (idx * 37L) % 1500_000L).coerceAtLeast(30_000L)
            // 播放量 1k ~ 5亿
            val playCount = 1_000L + (idx * 7919L) % 500_000_000L
            val likeCount = playCount / 10L
            // 标签 2-3 个
            val tagCount = 2 + (idx % 2)
            val tags = (0 until tagCount).map { i -> tagPool[(idx + i * 3) % tagPool.size] }.distinct()
            // 标题
            val title = "${titlePrefixes[idx % titlePrefixes.size]} ${
                titleSuffixes[idx % titleSuffixes.size]
            } #${idx + 1}"
            // 封面（picsum 随机图，固定尺寸 16:9）
            val cover = "https://picsum.photos/id/${1000 + idx}/640/360"
            // 播放地址（轮询使用公开测试流）
            val playUrl = samplePlayUrls[idx % samplePlayUrls.size]
            // 作者
            val author = authors[idx % authors.size].copy(
                isFollowing = idx % 3 == 0
            )

            add(
                Video(
                    id = id,
                    title = title,
                    cover = cover,
                    duration = durationMs,
                    playUrl = playUrl,
                    categoryId = categoryId,
                    tags = tags,
                    playCount = playCount,
                    likeCount = likeCount,
                    author = author
                )
            )
        }
    }

    /**
     * 拉取首页 Feed 分页数据（按视频池切片）。
     *
     * @param page 页码（从 1 开始）
     * @param pageSize 每页条数
     * @return 分页结果
     */
    fun fetchHomeFeed(page: Int, pageSize: Int = DEFAULT_PAGE_SIZE): PageResult<Video> {
        return paginate(allVideos, page, pageSize)
    }

    /**
     * 拉取分类列表。
     *
     * @return 分类列表
     */
    fun fetchCategories(): List<Category> = categories

    /**
     * 按分类拉取视频列表（按 categoryId 过滤后分页）。
     *
     * @param categoryId 分类 ID
     * @param page 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    fun fetchVideosByCategory(
        categoryId: String,
        page: Int,
        pageSize: Int = DEFAULT_PAGE_SIZE
    ): PageResult<Video> {
        val filtered = if (categoryId.isBlank() || categoryId == "c_recommend") {
            allVideos
        } else {
            allVideos.filter { it.categoryId == categoryId }
        }
        return paginate(filtered, page, pageSize)
    }

    /**
     * 拉取排行榜视频列表（按播放量倒序，取 Top N）。
     *
     * @param type 榜单类型（day/week/month），不同类型取不同数量
     * @return 视频列表
     */
    fun fetchRankList(type: String): List<Video> {
        val limit = when (type) {
            "day" -> 10
            "week" -> 20
            "month" -> 30
            else -> 10
        }
        return allVideos.sortedByDescending { it.playCount }.take(limit)
    }

    /**
     * 搜索视频（按标题/标签模糊匹配）。
     *
     * @param keyword 关键词
     * @param page 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    fun search(keyword: String, page: Int, pageSize: Int = DEFAULT_PAGE_SIZE): PageResult<Video> {
        val kw = keyword.trim()
        val filtered = if (kw.isEmpty()) {
            emptyList()
        } else {
            allVideos.filter { v ->
                v.title.contains(kw, ignoreCase = true) ||
                    v.tags.any { it.contains(kw, ignoreCase = true) } ||
                    (v.author?.name?.contains(kw, ignoreCase = true) == true)
            }
        }
        return paginate(filtered, page, pageSize)
    }

    /**
     * 拉取视频详情（含剧集与相关推荐）。
     *
     * - 长视频（duration > 5min）生成 6 集。
     * - 短视频不生成剧集，仅返回 base + 相关推荐。
     *
     * @param videoId 视频 ID
     * @return 详情（找不到返回 null）
     */
    fun fetchVideoDetail(videoId: String): VideoDetail? {
        val base = allVideos.firstOrNull { it.id == videoId } ?: return null
        // 长视频（>5min）生成 6 集列表
        val episodes = if (base.duration > 5 * 60 * 1000L) {
            (1..6).map { epIdx ->
                Episode(
                    id = "${base.id}_ep$epIdx",
                    index = epIdx,
                    title = "第 $epIdx 集",
                    duration = base.duration,
                    playUrl = base.playUrl,
                    isFree = epIdx <= 2 // 前 2 集免费
                )
            }
        } else {
            emptyList()
        }
        // 相关推荐：同分类的其他视频，取 6 条
        val related = allVideos
            .filter { it.categoryId == base.categoryId && it.id != base.id }
            .take(6)
        return VideoDetail(
            base = base,
            episodes = episodes,
            related = related,
            danmakuUrl = "https://mock.zhenyu.video/danmaku/${base.id}.json"
        )
    }

    /**
     * 拉取热门搜索词。
     *
     * @return 热搜词列表
     */
    fun fetchHotSearch(): List<String> = hotSearchKeywords

    /**
     * 通用分页切片工具。
     *
     * @param list 源列表
     * @param page 页码（从 1 开始）
     * @param pageSize 每页条数
     * @return 分页结果（自动计算 hasMore）
     */
    private fun <T> paginate(list: List<T>, page: Int, pageSize: Int): PageResult<T> {
        val safePage = page.coerceAtLeast(1)
        val safeSize = pageSize.coerceAtLeast(1)
        val from = (safePage - 1) * safeSize
        val to = (from + safeSize).coerceAtMost(list.size)
        val slice = if (from >= list.size) emptyList() else list.subList(from, to)
        return PageResult(
            list = slice,
            total = list.size.toLong(),
            page = safePage,
            pageSize = safeSize,
            hasMore = to < list.size
        )
    }
}
