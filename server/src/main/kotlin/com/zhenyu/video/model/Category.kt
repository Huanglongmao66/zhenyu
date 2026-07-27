package com.zhenyu.video.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Category(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("icon") val icon: String? = null,
    @SerialName("sort") val sort: Int = 0
)
