package com.zhenyu.video.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class KeyResponse(
    @SerialName("key") val key: String = "",
    @SerialName("iv") val iv: String = "",
    @SerialName("expire_at") val expireAt: Long = 0L,
    @SerialName("version") val version: Int = 1
)
