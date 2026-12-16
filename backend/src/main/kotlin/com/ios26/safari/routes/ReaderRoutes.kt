package com.ios26.safari.routes

import com.ios26.safari.config.AppConfig
import com.ios26.safari.data.remote.dto.ReaderExtractRequest
import com.ios26.safari.plugins.checkBodySize
import com.ios26.safari.plugins.enforceRateLimit
import com.ios26.safari.plugins.validation
import com.ios26.safari.service.Services
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post

/** POST /v1/reader/extract —— 强制 Token（抑制 SSRF/滥用面）+ 独立限流（契约 §6.3/§8.3） */
fun Route.readerRoutes(config: AppConfig, services: Services) {
    authenticate("auth-token") {
        post("/reader/extract") {
            call.checkBodySize()
            call.enforceRateLimit(services.rateLimiter, "reader", config.rateLimit.readerPerMinute)
            val request = call.receive<ReaderExtractRequest>()
            if (request.url.isBlank()) throw validation("url 不能为空", mapOf("field" to "url"))
            call.respond(services.reader.extract(request))
        }
    }
}
