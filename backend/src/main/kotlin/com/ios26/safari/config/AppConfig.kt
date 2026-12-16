package com.ios26.safari.config

import com.typesafe.config.Config
import com.typesafe.config.ConfigFactory
import org.slf4j.LoggerFactory

data class DiscoveryConfig(
    val cacheSeconds: Long,
)

data class ReaderConfig(
    val connectTimeoutMs: Int,
    val readTimeoutMs: Int,
    val callTimeoutMs: Int,
    val maxResponseBytes: Long,
    val maxRedirects: Int,
    val maxConcurrentFetches: Int,
    val cacheTtlSeconds: Long,
)

data class RateLimitConfig(
    val readerPerMinute: Int,
    val syncPerMinute: Int,
    val publicPerMinute: Int,
)

data class UpdateConfig(
    val version: String,
    val versionCode: Int,
    val channel: String,
    val releaseNotes: String?,
    val publishedAt: String,
    val downloadUrl: String,
    val checksumSha256: String,
    val sizeBytes: Long,
    val mandatory: Boolean,
    val minSupportedVersionCode: Int?,
)

data class AppConfig(
    val host: String,
    val port: Int,
    /** 支持多个 token 逗号分隔，便于平滑轮换（契约 §2.3） */
    val tokens: List<String>,
    val serverVersion: String,
    val discovery: DiscoveryConfig,
    val reader: ReaderConfig,
    val rateLimit: RateLimitConfig,
    val update: UpdateConfig,
)

private val log = LoggerFactory.getLogger("Config")

/** 从 classpath application.conf + 环境变量（PORT/HOST/API_TOKEN）加载配置 */
fun loadConfig(): AppConfig {
    val cfg: Config = ConfigFactory.load()

    val tokens = cfg.getString("app.token")
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    require(tokens.isNotEmpty()) { "app.token 不能为空，请设置 API_TOKEN 环境变量" }
    if (tokens.any { it.length < 16 }) {
        log.warn("app.token 长度过短；生产环境请注入强随机 API_TOKEN（建议 >=32 字符）")
    }

    val updateCfg = cfg.getConfig("app.update")
    val readerCfg = cfg.getConfig("app.reader")
    val rateCfg = cfg.getConfig("app.rateLimit")

    return AppConfig(
        host = System.getenv("HOST") ?: cfg.getString("ktor.deployment.host"),
        port = System.getenv("PORT")?.toIntOrNull() ?: cfg.getInt("ktor.deployment.port"),
        tokens = tokens,
        serverVersion = cfg.getString("app.serverVersion"),
        discovery = DiscoveryConfig(
            cacheSeconds = cfg.getLong("app.discovery.cacheSeconds"),
        ),
        reader = ReaderConfig(
            connectTimeoutMs = readerCfg.getInt("connectTimeoutMs"),
            readTimeoutMs = readerCfg.getInt("readTimeoutMs"),
            callTimeoutMs = readerCfg.getInt("callTimeoutMs"),
            maxResponseBytes = readerCfg.getLong("maxResponseBytes"),
            maxRedirects = readerCfg.getInt("maxRedirects"),
            maxConcurrentFetches = readerCfg.getInt("maxConcurrentFetches"),
            cacheTtlSeconds = readerCfg.getLong("cacheTtlSeconds"),
        ),
        rateLimit = RateLimitConfig(
            readerPerMinute = rateCfg.getInt("readerPerMinute"),
            syncPerMinute = rateCfg.getInt("syncPerMinute"),
            publicPerMinute = rateCfg.getInt("publicPerMinute"),
        ),
        update = UpdateConfig(
            version = updateCfg.getString("version"),
            versionCode = updateCfg.getInt("versionCode"),
            channel = updateCfg.getString("channel"),
            releaseNotes = updateCfg.getString("releaseNotes").ifBlank { null },
            publishedAt = updateCfg.getString("publishedAt"),
            downloadUrl = updateCfg.getString("downloadUrl"),
            checksumSha256 = updateCfg.getString("checksumSha256"),
            sizeBytes = updateCfg.getLong("sizeBytes"),
            mandatory = updateCfg.getBoolean("mandatory"),
            minSupportedVersionCode = runCatching {
                if (updateCfg.hasPath("minSupportedVersionCode")) updateCfg.getInt("minSupportedVersionCode") else null
            }.getOrNull(),
        ),
    )
}
