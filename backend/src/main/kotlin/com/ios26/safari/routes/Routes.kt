package com.ios26.safari.routes

import com.ios26.safari.config.AppConfig
import com.ios26.safari.service.Services
import io.ktor.server.application.Application
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

/** 统一挂载 /v1 前缀；公开读接口匿名，写接口在各自文件内用 authenticate 包裹 */
fun Application.configureRouting(config: AppConfig, services: Services) {
    routing {
        route("/v1") {
            healthRoute(config)
            discoverRoutes(config, services)
            syncRoutes(config, services)
            readerRoutes(config, services)
            updateRoutes(config, services)
        }
    }
}
