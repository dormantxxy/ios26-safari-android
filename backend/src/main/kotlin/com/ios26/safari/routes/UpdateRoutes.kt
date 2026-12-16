package com.ios26.safari.routes

import com.ios26.safari.config.AppConfig
import com.ios26.safari.data.remote.dto.UpdateCheckResponse
import com.ios26.safari.plugins.ApiException
import com.ios26.safari.plugins.enforceRateLimit
import com.ios26.safari.plugins.validation
import com.ios26.safari.service.Services
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** GET /v1/updates/latest —— 匿名；版本信息来自 application.conf / 环境变量 */
fun Route.updateRoutes(config: AppConfig, services: Services) {
    get("/updates/latest") {
        call.enforceRateLimit(services.rateLimiter, "public", config.rateLimit.publicPerMinute)

        val params = call.request.queryParameters
        val platform = params["platform"] ?: "android"
        if (platform != "android") {
            throw validation("目前仅支持 android 平台", mapOf("field" to "platform"))
        }

        val channel = params["channel"] ?: "stable"
        val update = config.update
        if (channel != update.channel) {
            throw ApiException(HttpStatusCode.NotFound, "NOT_FOUND", "发布通道不存在：$channel")
        }

        val currentVersionCode = params["currentVersionCode"]?.let {
            it.toIntOrNull()
                ?: throw validation("currentVersionCode 必须是整数", mapOf("field" to "currentVersionCode"))
        }
        val belowMinimum = currentVersionCode != null &&
            update.minSupportedVersionCode?.let { currentVersionCode < it } == true

        call.respond(
            UpdateCheckResponse(
                version = update.version,
                versionCode = update.versionCode,
                channel = update.channel,
                releaseNotes = update.releaseNotes,
                publishedAt = update.publishedAt,
                downloadUrl = update.downloadUrl,
                checksumSha256 = update.checksumSha256,
                sizeBytes = update.sizeBytes,
                mandatory = update.mandatory || belowMinimum,
                minSupportedVersionCode = update.minSupportedVersionCode,
            )
        )
    }
}
