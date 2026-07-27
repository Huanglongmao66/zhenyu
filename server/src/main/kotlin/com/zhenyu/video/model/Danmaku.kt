package com.zhenyu.video.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Danmaku(
    @SerialName("id") val id: String = "",
    @SerialName("time_ms") val timeMs: Long = 0L,
    @SerialName("content") val content: String = "",
    @SerialName("color") val color: String = "#FFFFFF",
    @SerialName("type") val type: Int = 0,
    @SerialName("text_size") val textSize: Int = 14,
    @SerialName("user_id") val userId: String = ""
)
