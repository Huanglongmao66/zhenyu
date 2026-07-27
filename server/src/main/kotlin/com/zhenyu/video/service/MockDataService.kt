package com.zhenyu.video.service

import com.zhenyu.video.model.Author
import com.zhenyu.video.model.Category
import com.zhenyu.video.model.Danmaku
import com.zhenyu.video.model.Episode
import com.zhenyu.video.model.PageResult
import com.zhenyu.video.model.Video
import com.zhenyu.video.model.VideoDetail

class MockDataService {

    private val defaultPageSize: Int = 20
    private val totalVideoCount: Int = 47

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

    private val hotSearchKeywords: List<String> = listOf(
        "庆余年", "流浪地球", "三体", "原神", "黑神话悟空",
        "AI 大模型", "iPhone 16", "巴黎奥运", "周杰伦", "B 站晚会"
    )

    private val allVideos: List<Video> = buildList {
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

        repeat(totalVideoCount) { idx ->
            val id = "v_${(idx + 1).toString().padStart(3, '0')}"
            val catIdx = idx % categories.size
            val categoryId = categories[catIdx].id
            val durationMs = (30_000L + (idx * 37L) % 1500_000L).coerceAtLeast(30_000L)
            val playCount = 1_000L + (idx * 7919L) % 500_000_000L
            val likeCount = playCount / 10L
            val tagCount = 2 + (idx % 2)
            val tags = (0 until tagCount).map { i -> tagPool[(idx + i * 3) % tagPool.size] }.distinct()
            val title = "${titlePrefixes[idx % titlePrefixes.size]} ${
                titleSuffixes[idx % titleSuffixes.size]
            } #${idx + 1}"
            val cover = "https://picsum.photos/id/${1000 + idx}/640/360"
            val playUrl = samplePlayUrls[idx % samplePlayUrls.size]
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

    fun fetchHomeFeed(page: Int, pageSize: Int = defaultPageSize): PageResult<Video> {
        return paginate(allVideos, page, pageSize)
    }

    fun fetchCategories(): List<Category> = categories

    fun fetchVideosByCategory(
        categoryId: String,
        page: Int,
        pageSize: Int = defaultPageSize
    ): PageResult<Video> {
        val filtered = if (categoryId.isBlank() || categoryId == "c_recommend") {
            allVideos
        } else {
            allVideos.filter { it.categoryId == categoryId }
        }
        return paginate(filtered, page, pageSize)
    }

    fun fetchRankList(type: String): List<Video> {
        val limit = when (type) {
            "day" -> 10
            "week" -> 20
            "month" -> 30
            else -> 10
        }
        return allVideos.sortedByDescending { it.playCount }.take(limit)
    }

    fun search(keyword: String, page: Int, pageSize: Int = defaultPageSize): PageResult<Video> {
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

    fun fetchVideoDetail(videoId: String): VideoDetail? {
        val base = allVideos.firstOrNull { it.id == videoId } ?: return null
        val episodes = if (base.duration > 5 * 60 * 1000L) {
            (1..6).map { epIdx ->
                Episode(
                    id = "${base.id}_ep$epIdx",
                    index = epIdx,
                    title = "第 $epIdx 集",
                    duration = base.duration,
                    playUrl = base.playUrl,
                    isFree = epIdx <= 2
                )
            }
        } else {
            emptyList()
        }
        val related = allVideos
            .filter { it.categoryId == base.categoryId && it.id != base.id }
            .take(6)
        return VideoDetail(
            base = base,
            episodes = episodes,
            related = related,
            danmakuUrl = "/api/danmaku/${base.id}"
        )
    }

    fun fetchHotSearch(): List<String> = hotSearchKeywords

    fun fetchDanmakuList(videoId: String): List<Danmaku> {
        val video = allVideos.firstOrNull { it.id == videoId } ?: return emptyList()
        val durationSeconds = video.duration / 1000
        val danmakuCount = (durationSeconds / 3).coerceAtLeast(10).coerceAtMost(200).toInt()

        val contents = listOf(
            "666", "前排", "哈哈哈哈", "神作", "打卡",
            "催更", "好看", "厉害", "学到了", "太强了",
            "泪目", "高能预警", "名场面", "这段绝了", "循环播放",
            "爷青回", "有内味了", "好听到爆", "视觉盛宴", "制作精良"
        )
        val colors = listOf("#FFFFFF", "#FFFFDD00", "#FFFF5555", "#FF55FF55", "#FF55AAFF")
        val types = listOf(0, 0, 0, 0, 1, 2)
        val userIds = listOf("u_001", "u_002", "u_003", "u_004", "u_005")

        return buildList {
            repeat(danmakuCount) { idx ->
                val timeMs = (idx.toLong() * 3000 + (idx % 7) * 500).coerceAtMost(video.duration - 1000)
                add(
                    Danmaku(
                        id = "d_${videoId}_$idx",
                        timeMs = timeMs,
                        content = contents[idx % contents.size],
                        color = colors[idx % colors.size],
                        type = types[idx % types.size],
                        textSize = 14 + (idx % 3) * 2,
                        userId = userIds[idx % userIds.size]
                    )
                )
            }
        }
    }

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

    companion object {
        val instance = MockDataService()
    }
}
