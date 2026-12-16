package com.ios26.safari.data.remote

import com.ios26.safari.data.remote.dto.HealthResponseDto
import com.ios26.safari.data.remote.dto.ReaderExtractRequestDto
import com.ios26.safari.data.remote.dto.ReaderExtractResponseDto
import com.ios26.safari.data.remote.dto.RecommendedSitesResponseDto
import com.ios26.safari.data.remote.dto.SyncPullRequestDto
import com.ios26.safari.data.remote.dto.SyncPullResponseDto
import com.ios26.safari.data.remote.dto.SyncPushRequestDto
import com.ios26.safari.data.remote.dto.SyncPushResponseDto
import com.ios26.safari.data.remote.dto.UpdateCheckResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.POST

/**
 * 服务端 6 个端点，严格对齐 docs/API_CONTRACT.md §5。
 * 路径为相对路径：baseUrl 已包含版本前缀 /v1/（由 ApiClientFactory.normalizeBaseUrl 保证）。
 *
 * 鉴权（§2.3）：
 * - health / discover / updates 匿名可访问；
 * - sync 与 reader/extract 相关接口需 Bearer Token，由 AuthInterceptor 统一注入，接口层不显式声明 header。
 */
interface ApiService {

    /** #0 GET /v1/health — 后端可用性探测 */
    @GET("health")
    suspend fun health(): HealthResponseDto

    /** #1 GET /v1/discover/sites — 起始页推荐站点 */
    @GET("discover/sites")
    suspend fun discoverSites(
        @Query("category") category: String? = null,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
    ): RecommendedSitesResponseDto

    /** #2 POST /v1/sync/pull — 拉取书签/历史增量（需 Token） */
    @POST("sync/pull")
    suspend fun syncPull(@Body request: SyncPullRequestDto): SyncPullResponseDto

    /** #3 POST /v1/sync/push — 推送本地变更（需 Token） */
    @POST("sync/push")
    suspend fun syncPush(@Body request: SyncPushRequestDto): SyncPushResponseDto

    /** #4 POST /v1/reader/extract — 正文清洗与结构化提取（需 Token） */
    @POST("reader/extract")
    suspend fun readerExtract(@Body request: ReaderExtractRequestDto): ReaderExtractResponseDto

    /** #5 GET /v1/updates/latest — 版本更新检查 */
    @GET("updates/latest")
    suspend fun updatesLatest(
        @Query("platform") platform: String = "android",
        @Query("channel") channel: String = "stable",
        @Query("currentVersionCode") currentVersionCode: Int? = null,
    ): UpdateCheckResponseDto
}
