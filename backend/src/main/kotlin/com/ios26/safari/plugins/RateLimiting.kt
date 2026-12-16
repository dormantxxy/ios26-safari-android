package com.ios26.safari.plugins

import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.principal
import io.ktor.server.request.header
import java.util.concurrent.ConcurrentHashMap

/** 从 token 主体或 IP 取限流标识；key 前缀区分 reader/sync/public 独立配额 */
suspend fun ApplicationCall.enforceRateLimit(limiter: RateLimiter, keyPrefix: String, limit: Int) {
    val identity = principal<TokenPrincipal>()?.tokenId
        ?: request.header("X-Forwarded-For")?.substringBefore(',')?.trim()
        ?: request.local.remoteHost
    val retryAfter = limiter.check("$keyPrefix:$identity", limit)
    if (retryAfter != null) throw rateLimited(retryAfter)
}

/**
 * 轻量滑动窗口计数器（自用规模足够；生产可换 Redis + Lua 原子计数）。
 * 按 token/IP 维度限流，reader 与 sync 使用独立 key 前缀（契约 §8.3）。
 */
class RateLimiter {
    private data class Window(var start: Long, var count: Int)

    private val windows = ConcurrentHashMap<String, Window>()

    /**
     * @return null 表示放行；非 null 为建议的 Retry-After 秒数
     */
    fun check(key: String, limit: Int, windowMs: Long = 60_000): Long? {
        if (limit <= 0) return null
        val now = System.currentTimeMillis()
        val window = windows.compute(key) { _, current ->
            when {
                current == null || now - current.start >= windowMs -> Window(now, 1)
                else -> current.apply { count++ }
            }
        }!!

        return if (window.count > limit) {
            ((window.start + windowMs - now).coerceAtLeast(0) / 1000) + 1
        } else {
            null
        }
    }

    fun clear() = windows.clear()
}
