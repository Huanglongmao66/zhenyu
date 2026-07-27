package com.zhenyu.video.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Episode(
    @SerialName("id") val id: String = "",
    @SerialName("index") val index: Int = 0,
    @SerialName("title") val title: String = "",
    @SerialName("duration") val duration: Long = 0L,
    @SerialName("play_url") val playUrl: String = "",
    @SerialName("is_free") val isFree: Boolean = true
)
