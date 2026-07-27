package com.zhenyu.video.route

import com.zhenyu.video.model.ApiResponse
import com.zhenyu.video.model.KeyResponse
import com.zhenyu.video.service.CryptoService
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.cryptoRoutes() {
    val cryptoService = CryptoService.instance

    route("/api") {

        get("/key") {
            val keyResponse: KeyResponse = cryptoService.generateKeyResponse()
            call.respond(ApiResponse.success(keyResponse))
        }
    }
}
