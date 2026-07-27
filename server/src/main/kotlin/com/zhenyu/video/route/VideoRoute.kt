package com.zhenyu.video.route

import com.zhenyu.video.model.ApiResponse
import com.zhenyu.video.model.PageResult
import com.zhenyu.video.model.Video
import com.zhenyu.video.model.VideoDetail
import com.zhenyu.video.service.MockDataService
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.videoRoutes() {
    val mockService = MockDataService.instance

    route("/api") {

        get("/videos") {
            val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 1
            val pageSize = call.request.queryParameters["page_size"]?.toIntOrNull() ?: 20
            val categoryId = call.request.queryParameters["category_id"] ?: ""
            val keyword = call.request.queryParameters["keyword"] ?: ""

            val result: PageResult<Video> = if (keyword.isNotBlank()) {
                mockService.search(keyword, page, pageSize)
            } else if (categoryId.isNotBlank()) {
                mockService.fetchVideosByCategory(categoryId, page, pageSize)
            } else {
                mockService.fetchHomeFeed(page, pageSize)
            }

            call.respond(ApiResponse.success(result))
        }

        get("/video/{id}") {
            val id = call.parameters["id"] ?: throw IllegalArgumentException("视频ID不能为空")
            val detail = mockService.fetchVideoDetail(id)
                ?: throw IllegalArgumentException("视频不存在: $id")
            call.respond(ApiResponse.success(detail))
        }

        get("/categories") {
            val categories = mockService.fetchCategories()
            call.respond(ApiResponse.success(categories))
        }

        get("/rank") {
            val type = call.request.queryParameters["type"] ?: "day"
            val videos = mockService.fetchRankList(type)
            call.respond(ApiResponse.success(videos))
        }

        get("/hot-search") {
            val keywords = mockService.fetchHotSearch()
            call.respond(ApiResponse.success(keywords))
        }
    }
}
