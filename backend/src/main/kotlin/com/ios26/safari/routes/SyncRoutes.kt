package com.ios26.safari.routes

import com.ios26.safari.config.AppConfig
import com.ios26.safari.data.parseSyncCursor
import com.ios26.safari.data.remote.dto.SyncPullRequest
import com.ios26.safari.data.remote.dto.SyncPullResponse
import com.ios26.safari.data.remote.dto.SyncPushRequest
import com.ios26.safari.data.remote.dto.SyncPushResponse
import com.ios26.safari.plugins.TokenPrincipal
import com.ios26.safari.plugins.checkBodySize
import com.ios26.safari.plugins.enforceRateLimit
import com.ios26.safari.plugins.payloadTooLarge
import com.ios26.safari.plugins.validation
import com.ios26.safari.service.Services
import com.ios26.safari.util.nowIso
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post

private val RESOURCES = setOf("bookmark", "history")
private const val MAX_BATCH = 1000

/** POST /v1/sync/pull 与 /v1/sync/push —— 强制 Bearer Token（契约 §6.2） */
fun Route.syncRoutes(config: AppConfig, services: Services) {
    authenticate("auth-token") {
        post("/sync/pull") {
            call.checkBodySize()
            call.enforceRateLimit(services.rateLimiter, "sync", config.rateLimit.syncPerMinute)
            val request = call.receive<SyncPullRequest>()
            validatePull(request)

            val owner = call.principal<TokenPrincipal>()!!.tokenId
            val serverTime = nowIso()
            val changes = request.resources.associateWith { resource ->
                services.syncRepository.pull(
                    owner = owner,
                    resource = resource,
                    cursor = request.cursors[resource] ?: "",
                    limit = request.limit,
                )
            }
            call.respond(SyncPullResponse(changes = changes, serverTime = serverTime))
        }

        post("/sync/push") {
            call.checkBodySize()
            call.enforceRateLimit(services.rateLimiter, "sync", config.rateLimit.syncPerMinute)
            val request = call.receive<SyncPushRequest>()
            if (request.deviceId.isBlank()) {
                throw validation("deviceId 不能为空", mapOf("field" to "deviceId"))
            }
            if (request.changes.size > MAX_BATCH) throw payloadTooLarge("单次最多推送 $MAX_BATCH 条记录")

            val owner = call.principal<TokenPrincipal>()!!.tokenId
            val serverTime = nowIso()
            val results = services.syncRepository.push(owner, request.changes, serverTime)
            call.respond(SyncPushResponse(results = results, serverTime = serverTime))
        }
    }
}

private fun validatePull(request: SyncPullRequest) {
    if (request.deviceId.isBlank()) throw validation("deviceId 不能为空", mapOf("field" to "deviceId"))
    if (request.resources.isEmpty()) throw validation("resources 至少包含一项", mapOf("field" to "resources"))

    val invalid = request.resources.filter { it !in RESOURCES }
    if (invalid.isNotEmpty()) throw validation("非法 resource：$invalid", mapOf("field" to "resources"))
    if (request.limit !in 1..MAX_BATCH) throw validation("limit 必须在 1..$MAX_BATCH 之间", mapOf("field" to "limit"))

    for ((resource, cursor) in request.cursors) {
        if (resource !in RESOURCES) throw validation("非法 resource：$resource", mapOf("field" to "cursors"))
        if (cursor.isNotBlank() && parseSyncCursor(cursor) == null) {
            throw validation(
                "游标格式非法，应为 <updatedAt>|<id>",
                mapOf("field" to "cursors.$resource"),
            )
        }
    }
}
