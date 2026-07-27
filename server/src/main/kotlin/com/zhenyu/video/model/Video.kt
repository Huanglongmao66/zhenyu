package com.zhenyu.video.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
