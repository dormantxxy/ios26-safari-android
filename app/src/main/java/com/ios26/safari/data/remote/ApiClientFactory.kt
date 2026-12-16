@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.ios26.safari.data.remote

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 网络客户端工厂：支持运行时可配置 baseUrl（来自 AppSettings.backendUrl）。
 *
 * 设计要点：
 * - Retrofit 实例按 baseUrl 缓存复用，避免每次请求重建（设置切换时才产生新实例）。
 * - normalizeBaseUrl 保证以 "/" 结尾且保留 /v1 前缀，符合 Retrofit 对 baseUrl 的硬性要求。
 * - localOnly 开关不在此处短路，而在 Repository 层短路：网络层保持纯粹，便于单测与复用。
 * - 超时按契约 §4：连接 2s（健康探测不阻塞 UI）；读写 15s。
 */
@Singleton
class ApiClientFactory @Inject constructor(
    private val json: Json,
    private val authInterceptor: AuthInterceptor,
) {
    private val cache = ConcurrentHashMap<String, ApiService>()

    fun create(baseUrl: String): ApiService {
        val normalized = normalizeBaseUrl(baseUrl)
        return cache.getOrPut(normalized) { build(normalized) }
    }

    /** 供 DI 提供默认 ApiService 时使用（占位域名，未配置后端时不发起请求）。 */
    fun default(): ApiService = create(DEFAULT_BASE_URL)

    private fun build(baseUrl: String): ApiService {
        val client = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(READ_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
            .build()
            .create(ApiService::class.java)
    }

    companion object {
        /** API_CONTRACT.md §1.1 占位生产域名，注意 Retrofit 要求结尾斜杠。 */
        const val DEFAULT_BASE_URL = "https://safari-api.example.com/v1/"

        private const val CONNECT_TIMEOUT_SECONDS = 2L
        private const val READ_WRITE_TIMEOUT_SECONDS = 15L
        private const val JSON_MEDIA_TYPE = "application/json"

        /**
         * 归一化 baseUrl：去尾部斜杠后统一补一个 "/"。
         * 若用户配置未带 /v1（历史配置），自动补齐以符合契约的固定版本前缀。
         */
        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return DEFAULT_BASE_URL
            return if (trimmed.endsWith("/v1")) "$trimmed/" else "$trimmed/v1/"
        }
    }
}
