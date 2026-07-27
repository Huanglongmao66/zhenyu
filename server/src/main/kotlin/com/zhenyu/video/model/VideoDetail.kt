package com.zhenyu.video.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class VideoDetail(
    @SerialName("base") val base: Video = Video(),
    @SerialName("episodes") val episodes: List<Episode> = emptyList(),
    @SerialName("related") val related: List<Video> = emptyList(),
    @SerialName("danmaku_url") val danmakuUrl: String = ""
)
