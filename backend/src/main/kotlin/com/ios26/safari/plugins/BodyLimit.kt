package com.ios26.safari.plugins

import io.ktor.server.application.ApplicationCall

const val MAX_BODY_BYTES = 1024L * 1024L

/** 写接口请求体上限保护：在路由入口调用，超限抛 413 错误信封 */
fun ApplicationCall.checkBodySize() {
    val length = request.headers["Content-Length"]?.toLongOrNull() ?: 0L
    if (length > MAX_BODY_BYTES) throw payloadTooLarge("请求体超过 1 MiB 上限")
}
