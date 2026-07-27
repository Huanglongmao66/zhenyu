package com.zhenyu.video

import com.zhenyu.video.plugins.configureCors
import com.zhenyu.video.plugins.configureHTTP
import com.zhenyu.video.plugins.configureSerialization
import com.zhenyu.video.plugins.configureStatusPages
import com.zhenyu.video.route.cryptoRoutes
import com.zhenyu.video.route.danmakuRoutes
import com.zhenyu.video.route.signRoutes
import com.zhenyu.video.route.videoRoutes
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    configureSerialization()
    configureHTTP()
    configureCors()
    configureStatusPages()
    configureRouting()
}

fun Application.configureRouting() {
    routing {
        get("/") {
            call.respondText("zhenyu-video-server is running")
        }

        get("/health") {
            call.respondText("OK")
        }

        videoRoutes()
        cryptoRoutes()
        danmakuRoutes()
        signRoutes()
    }
}
