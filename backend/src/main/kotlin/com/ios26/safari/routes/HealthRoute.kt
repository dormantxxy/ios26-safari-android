package com.ios26.safari.routes

import com.ios26.safari.config.AppConfig
import com.ios26.safari.data.remote.dto.HealthResponse
import com.ios26.safari.util.nowIso
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** GET /v1/health —— 匿名，客户端据此决定是否进入本地模式 */
fun Route.healthRoute(config: AppConfig) {
    get("/health") {
        call.respond(
            HealthResponse(
                status = "ok",
                serverTime = nowIso(),
                version = config.serverVersion,
            )
        )
    }
}
