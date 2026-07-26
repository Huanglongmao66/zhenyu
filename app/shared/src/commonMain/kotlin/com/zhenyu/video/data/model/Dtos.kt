package com.zhenyu.video.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 视频基础信息 DTO。
 *
 * 用于首页 Feed、发现页、排行榜、搜索结果等列表场景。
 * 详情页使用 [VideoDetail] 携带更完整的剧集与播放信息。
 *
 * 字段全部带默认值，避免服务端字段缺失导致解析失败。
 *
 * @property id 视频 ID（全局唯一）
 * @property title 标题
 * @property cover 封面图 URL
 * @property duration 时长（单位：ms）
 * @property playUrl 播放地址（首期 mock，阶段 4 接入加密分片地址）
 * @property categoryId 分类 ID
 * @property tags 标签列表
 * @property playCount 播放次数
 * @property likeCount 点赞数
 * @property author 作者信息（可空，UGC 内容必填）
 */
@Serializable
data class Video(
    @SerialName("id") val id: String = "",
    @SerialName("title") val title: String = "",
    @SerialName("cover") val cover: String = "",
    @SerialName("duration") val duration: Long = 0L,
    @SerialName("play_url") val playUrl: String = "",
    @SerialName("category_id") val categoryId: String = "",
    @SerialName("tags") val tags: List<String> = emptyList(),
    @SerialName("play_count") val playCount: Long = 0L,
    @SerialName("like_count") val likeCount: Long = 0L,
    @SerialName("author") val author: Author? = null
)

/**
 * 视频详情 DTO。
 *
 * 在 [Video] 基础上扩展剧集列表、相关推荐、弹幕地址等详情页所需信息。
 *
 * @property base 基础信息
 * @property episodes 剧集列表（长视频，短视频为空）
 * @property related 相关推荐
 * @property danmakuUrl 弹幕数据地址（阶段 3 接入）
 */
@Serializable
data class VideoDetail(
    @SerialName("base") val base: Video = Video(),
    @SerialName("episodes") val episodes: List<Episode> = emptyList(),
    @SerialName("related") val related: List<Video> = emptyList(),
    @SerialName("danmaku_url") val danmakuUrl: String = ""
)

/**
 * 剧集 DTO（长视频分集）。
 *
 * @property id 剧集 ID
 * @property index 集序号（从 1 开始）
 * @property title 集标题
 * @property duration 时长（单位：ms）
 * @property playUrl 播放地址
 * @property isFree 是否免费
 */
@Serializable
data class Episode(
    @SerialName("id") val id: String = "",
    @SerialName("index") val index: Int = 0,
    @SerialName("title") val title: String = "",
    @SerialName("duration") val duration: Long = 0L,
    @SerialName("play_url") val playUrl: String = "",
    @SerialName("is_free") val isFree: Boolean = true
)

/**
 * 作者/UP 主 DTO。
 *
 * @property id 用户 ID
 * @property name 昵称
 * @property avatar 头像 URL
 * @property isFollowing 当前登录用户是否已关注
 */
@Serializable
data class Author(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("avatar") val avatar: String = "",
    @SerialName("is_following") val isFollowing: Boolean = false
)

/**
 * 分类 DTO。
 *
 * 用于发现页顶部分类 Tab、找片页分类筛选。
 *
 * @property id 分类 ID
 * @property name 分类名（如"推荐""影视""游戏"）
 * @property icon 分类图标 URL（可空）
 * @property sort 排序号
 */
@Serializable
data class Category(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("icon") val icon: String? = null,
    @SerialName("sort") val sort: Int = 0
)

/**
 * 分页列表响应包装。
 *
 * 统一服务端分页结构，避免每个接口重复定义分页字段。
 *
 * @property T 列表元素类型
 * @property list 数据列表
 * @property total 总数
 * @property page 当前页码（从 1 开始）
 * @property pageSize 每页条数
 * @property hasMore 是否还有更多
 */
@Serializable
data class PageResult<T>(
    @SerialName("list") val list: List<T> = emptyList(),
    @SerialName("total") val total: Long = 0L,
    @SerialName("page") val page: Int = 1,
    @SerialName("page_size") val pageSize: Int = 20,
    @SerialName("has_more") val hasMore: Boolean = false
)

/**
 * 通用接口响应包装。
 *
 * 统一服务端业务码结构：
 * - code == 0：成功，data 为业务数据
 * - code != 0：业务失败，msg 为错误提示
 *
 * @property T 业务数据类型
 * @property code 业务码（0=成功）
 * @property msg 提示文案
 * @property data 业务数据
 */
@Serializable
data class ApiResponse<T>(
    @SerialName("code") val code: Int = 0,
    @SerialName("msg") val msg: String = "",
    @SerialName("data") val data: T? = null
)
