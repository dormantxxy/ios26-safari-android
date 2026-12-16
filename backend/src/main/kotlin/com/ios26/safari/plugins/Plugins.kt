package com.ios26.safari.plugins

import com.ios26.safari.config.AppConfig
import com.ios26.safari.service.Services
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.bearer
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.callloging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.header
import io.ktor.server.request.path
import io.ktor.server.response.header
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.slf4j.event.Level
import java.util.UUID

private val log = LoggerFactory.getLogger("Plugins")

/**
 * traceId 插件：Ktor 2 的 onCall 回调中 call 为显式参数，稳定拿到请求头并写响应头。
 * 契约 §1.4：X-Trace-Id 贯穿日志与错误体。
 */
private val TraceIdPlugin = createApplicationPlugin(name = "TraceId") {
    onCall { call ->
        val traceId = call.request.header("X-Trace-Id")
            ?.takeIf { value -> value.length in 1..64 && value.none { c -> c == '\n' || c == '\r' } }
            ?: UUID.randomUUID().toString()
        call.attributes.put(TraceIdKey, traceId)
        call.response.header("X-Trace-Id", traceId)
    }
}

/** 集中安装所有 Ktor 插件（Ktor 2.3.12 API） */
fun Application.configurePlugins(config: AppConfig, services: Services) {
    install(TraceIdPlugin)

    install(CallLogging) {
        level = Level.INFO
        filter { call -> call.request.path() != "/v1/health" }
        mdc("traceId") { call ->
            if (call.attributes.contains(TraceIdKey)) call.attributes[TraceIdKey] else null
        }
    }

    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true   // 客户端新增字段时服务端向后兼容
            encodeDefaults = true      // 契约示例中 deleted/hasMore 等默认值需显式输出
            explicitNulls = true       // 契约示例含 "history": null，不能裁剪 null
            prettyPrint = false
        })
    }

    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respondError(
                cause.status,
                cause.code,
                cause.message ?: cause.code,
                cause.details,
                cause.retryAfterSeconds,
            )
        }
        exception<BadRequestException> { call, cause ->
            call.respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", cause.message ?: "请求格式错误")
        }
        exception<SerializationException> { call, cause ->
            call.respondError(HttpStatusCode.BadRequest, "VALIDATION_ERROR", "JSON 反序列化失败：${cause.message}")
        }
        exception<Throwable> { call, cause ->
            log.error("未处理异常 traceId={}", call.traceIdOrGenerate(), cause)
            call.respondError(HttpStatusCode.InternalServerError, "INTERNAL_ERROR", "服务内部错误")
        }
        status(HttpStatusCode.NotFound) { call, _ ->
            call.respondError(HttpStatusCode.NotFound, "NOT_FOUND", "接口或资源不存在")
        }
        status(HttpStatusCode.MethodNotAllowed) { call, _ ->
            call.respondError(HttpStatusCode.MethodNotAllowed, "VALIDATION_ERROR", "HTTP 方法不被允许")
        }
        status(HttpStatusCode.PayloadTooLarge) { call, _ ->
            call.respondError(HttpStatusCode.PayloadTooLarge, "PAYLOAD_TOO_LARGE", "请求体过大")
        }
        status(HttpStatusCode.Unauthorized) { call, _ ->
            call.respondError(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "缺少或无效的访问令牌")
        }
        status(HttpStatusCode.Forbidden) { call, _ ->
            call.respondError(HttpStatusCode.Forbidden, "FORBIDDEN", "无权访问该资源")
        }
        status(HttpStatusCode.ServiceUnavailable) { call, _ ->
            call.respondError(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE", "服务暂不可用")
        }
    }

    install(CORS) {
        // 自用场景：仅放行本机与安卓模拟器联调来源；生产请按实际域名收窄
        allowHost("localhost", schemes = listOf("http", "https"))
        allowHost("127.0.0.1", schemes = listOf("http", "https"))
        allowHost("10.0.2.2", schemes = listOf("http"))
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowHeader("X-Trace-Id")
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Options)
        maxAgeInSeconds = 3600
    }

    install(Authentication) {
        bearer("auth-token") {
            realm = "ios26-safari"
            authenticate { credential ->
                val token = credential.token
                if (services.tokenManager.isValid(token)) {
                    TokenPrincipal(services.tokenManager.tokenIdOf(token))
                } else {
                    null
                }
            }
        }
    }
}
