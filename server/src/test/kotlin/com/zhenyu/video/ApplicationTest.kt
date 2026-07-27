package com.zhenyu.video

import com.zhenyu.video.model.ApiResponse
import com.zhenyu.video.model.PageResult
import com.zhenyu.video.model.Video
import com.zhenyu.video.model.VideoDetail
import com.zhenyu.video.model.KeyResponse
import com.zhenyu.video.model.Danmaku
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import kotlin.test.*

class ApplicationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun testRoot() = testApplication {
        application {
            module()
        }
        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("zhenyu-video-server"))
    }

    @Test
    fun testHealth() = testApplication {
        application {
            module()
        }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("OK", response.bodyAsText())
    }

    @Test
    fun testGetVideos() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/videos?page=1&page_size=10")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<PageResult<Video>>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
        assertEquals(10, apiResponse.data!!.list.size)
        assertEquals(1, apiResponse.data!!.page)
        assertTrue(apiResponse.data!!.hasMore)
    }

    @Test
    fun testGetVideoDetail() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/video/v_001")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<VideoDetail>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
        assertEquals("v_001", apiResponse.data!!.base.id)
    }

    @Test
    fun testGetVideoNotFound() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/video/nonexistent")
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun testGetCryptoKey() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/key")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<KeyResponse>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
        assertTrue(apiResponse.data!!.key.isNotEmpty())
        assertTrue(apiResponse.data!!.iv.isNotEmpty())
        assertTrue(apiResponse.data!!.expireAt > 0)
        assertTrue(apiResponse.data!!.version >= 1)
    }

    @Test
    fun testGetDanmaku() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/danmaku/v_001")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<List<Danmaku>>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
        assertTrue(apiResponse.data!!.isNotEmpty())
    }

    @Test
    fun testGetCategories() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/categories")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<List<com.zhenyu.video.model.Category>>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
        assertTrue(apiResponse.data!!.isNotEmpty())
    }

    @Test
    fun testRankList() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/rank?type=day")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<List<Video>>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
        assertEquals(10, apiResponse.data!!.size)
    }

    @Test
    fun testHotSearch() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/hot-search")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<List<String>>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
        assertTrue(apiResponse.data!!.isNotEmpty())
    }

    @Test
    fun testSearchVideos() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/videos?keyword=4K&page=1&page_size=5")
        assertEquals(HttpStatusCode.OK, response.status)

        val apiResponse = json.decodeFromString<ApiResponse<PageResult<Video>>>(response.bodyAsText())
        assertEquals(0, apiResponse.code)
        assertNotNull(apiResponse.data)
    }

    @Test
    fun testNotFound() = testApplication {
        application {
            module()
        }
        val response = client.get("/api/nonexistent")
        assertEquals(HttpStatusCode.NotFound, response.status)
    }
}
