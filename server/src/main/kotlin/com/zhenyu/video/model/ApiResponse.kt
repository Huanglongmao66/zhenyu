package com.zhenyu.video.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiResponse<T>(
    @SerialName("code") val code: Int = 0,
    @SerialName("msg") val msg: String = "",
    @SerialName("data") val data: T? = null
) {
    companion object {
        fun <T> success(data: T): ApiResponse<T> = ApiResponse(code = 0, msg = "success", data = data)
        fun <T> success(msg: String = "success", data: T): ApiResponse<T> = ApiResponse(code = 0, msg = msg, data = data)
        fun error(code: Int, msg: String): ApiResponse<Unit> = ApiResponse(code = code, msg = msg, data = null)
    }
}
