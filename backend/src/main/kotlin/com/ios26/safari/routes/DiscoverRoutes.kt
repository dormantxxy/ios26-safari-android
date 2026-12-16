package com.ios26.safari.routes

import com.ios26.safari.config.AppConfig
import com.ios26.safari.data.RecommendedSiteCatalog
import com.ios26.safari.data.remote.dto.RecommendedSitesResponse
import com.ios26.safari.plugins.enforceRateLimit
import com.ios26.safari.plugins.validation
import com.ios26.safari.service.Services
import com.ios26.safari.util.nowIso
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** GET /v1/discover/sites —— 匿名，分页与分类参数严格校验（契约 §6.1） */
fun Route.discoverRoutes(config: AppConfig, services: Services) {
    get("/discover/sites") {
        call.enforceRateLimit(services.rateLimiter, "public", config.rateLimit.publicPerMinute)

        val params = call.request.queryParameters
        val category = params["category"]?.trim()?.takeIf { it.isNotBlank() }
        if (category != null && !RecommendedSiteCatalog.isKnownCategory(category)) {
            throw validation("未知的分类：$category", mapOf("field" to "category"))
        }

        val limit = params["limit"]?.let {
            it.toIntOrNull() ?: throw validation("limit 必须是整数", mapOf("field" to "limit"))
        } ?: 20
        if (limit !in 1..100) throw validation("limit 必须在 1..100 之间", mapOf("field" to "limit"))

        val offset = params["offset"]?.let {
            it.toIntOrNull() ?: throw validation("offset 必须是整数", mapOf("field" to "offset"))
        } ?: 0
        if (offset < 0) throw validation("offset 必须 >= 0", mapOf("field" to "offset"))

        val (items, total) = services.recommendations.query(category, limit, offset)
        call.respond(RecommendedSitesResponse(items = items, total = total, fetchedAt = nowIso()))
    }
}
