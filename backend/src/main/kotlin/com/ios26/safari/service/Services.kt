package com.ios26.safari.service

import com.ios26.safari.config.AppConfig
import com.ios26.safari.data.RecommendedSiteCatalog
import com.ios26.safari.data.InMemorySyncRepository
import com.ios26.safari.data.SyncRepository
import com.ios26.safari.plugins.RateLimiter
import com.ios26.safari.plugins.TokenManager

/** 应用级服务容器：module 中构造一次，注入到插件与路由 */
class Services(config: AppConfig) {
    val tokenManager: TokenManager = TokenManager(config.tokens)
    val rateLimiter: RateLimiter = RateLimiter()
    val recommendations: RecommendedSiteCatalog = RecommendedSiteCatalog(config.discovery.cacheSeconds)
    val syncRepository: SyncRepository = InMemorySyncRepository()
    val reader: ReaderService = ReaderService(config.reader)
}
