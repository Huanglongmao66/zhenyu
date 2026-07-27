package com.zhenyu.video.route

import com.zhenyu.video.model.ApiResponse
import com.zhenyu.video.service.CryptoService
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable
data class SignVerifyRequest(
    val method: String = "",
    val path: String = "",
    val timestamp: String = "",
    val body: String? = null,
    val sign: String = ""
)

@Serializable
data class SignGenerateRequest(
    val method: String = "",
    val path: String = "",
    val timestamp: String = "",
    val body: String? = null
)

@Serializable
data class SignResponse(
    val sign: String = "",
    val valid: Boolean = false
)

fun Route.signRoutes() {
    val cryptoService = CryptoService.instance

    route("/api") {

        post("/sign/verify") {
            val request = call.receive<SignVerifyRequest>()

            if (request.method.isBlank() || request.path.isBlank() ||
                request.timestamp.isBlank() || request.sign.isBlank()
            ) {
                call.respond(ApiResponse.error(400, "参数不完整"))
                return@post
            }

            if (!cryptoService.isTimestampValid(request.timestamp)) {
                call.respond(ApiResponse.error(401, "请求时间戳无效"))
                return@post
            }

            val isValid = cryptoService.verifySign(
                method = request.method,
                path = request.path,
                timestamp = request.timestamp,
                body = request.body,
                sign = request.sign
            )

            call.respond(ApiResponse.success(SignResponse(valid = isValid)))
        }

        post("/sign/generate") {
            val request = call.receive<SignGenerateRequest>()

            if (request.method.isBlank() || request.path.isBlank() || request.timestamp.isBlank()) {
                call.respond(ApiResponse.error(400, "参数不完整"))
                return@post
            }

            val sign = cryptoService.computeSign(
                method = request.method,
                path = request.path,
                timestamp = request.timestamp,
                body = request.body
            )

            call.respond(ApiResponse.success(SignResponse(sign = sign)))
        }
    }
}
