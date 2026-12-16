package com.ios26.safari.plugins

import com.ios26.safari.data.remote.dto.ApiError
import com.ios26.safari.data.remote.dto.ApiErrorEnvelope
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.util.AttributeKey
import java.util.UUID

/** 每个请求唯一，贯穿日志与错误体（契约 §1.4） */
val TraceIdKey: AttributeKey<String> = AttributeKey("TraceId")

/**
 * 业务异常：由路由/服务层抛出，统一经 StatusPages 转成契约 §3.1 错误信封。
 * code 取值见 API_CONTRACT.md §3.2。
 */
class ApiException(
    val status: HttpStatusCode,
    val code: String,
    message: String,
    val details: Map<String, String>? = null,
    val retryAfterSeconds: Long? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

fun ApplicationCall.traceIdOrGenerate(): String =
    if (attributes.contains(TraceIdKey)) attributes[TraceIdKey] else UUID.randomUUID().toString()

/** 统一错误响应（所有非 2xx） */
suspend fun ApplicationCall.respondError(
    status: HttpStatusCode,
    code: String,
    message: String,
    details: Map<String, String>? = null,
    retryAfterSeconds: Long? = null,
) {
    val traceId = traceIdOrGenerate()
    response.status(status)
    response.header("X-Trace-Id", traceId)
    retryAfterSeconds?.let { response.header("Retry-After", it.toString()) }
    respond(ApiErrorEnvelope(ApiError(code, message, details, traceId)))
}

/** 便捷构造器 */
fun validation(message: String, details: Map<String, String>? = null) =
    ApiException(HttpStatusCode.BadRequest, "VALIDATION_ERROR", message, details)

fun unauthorized(message: String = "缺少或无效的访问令牌") =
    ApiException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", message)

fun payloadTooLarge(message: String) =
    ApiException(HttpStatusCode.PayloadTooLarge, "PAYLOAD_TOO_LARGE", message)

fun unprocessable(message: String, details: Map<String, String>? = null) =
    ApiException(HttpStatusCode.UnprocessableEntity, "UNPROCESSABLE_ENTITY", message, details)

fun upstreamFailed(message: String, cause: Throwable? = null) =
    ApiException(HttpStatusCode.BadGateway, "UPSTREAM_FETCH_FAILED", message, cause = cause)

fun rateLimited(retryAfterSeconds: Long) = ApiException(
    HttpStatusCode.TooManyRequests,
    "RATE_LIMITED",
    "请求过于频繁，请稍后重试",
    retryAfterSeconds = retryAfterSeconds,
)
