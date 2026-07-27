package com.zhenyu.video.route

import com.zhenyu.video.model.ApiResponse
import com.zhenyu.video.model.Danmaku
import com.zhenyu.video.service.MockDataService
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.danmakuRoutes() {
    val mockService = MockDataService.instance

    route("/api") {

        get("/danmaku/{id}") {
            val id = call.parameters["id"] ?: throw IllegalArgumentException("视频ID不能为空")
            val danmakuList: List<Danmaku> = mockService.fetchDanmakuList(id)
            call.respond(ApiResponse.success(danmakuList))
        }
    }
}
