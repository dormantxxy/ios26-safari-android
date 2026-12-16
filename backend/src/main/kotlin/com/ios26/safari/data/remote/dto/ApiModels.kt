/**
 * iOS 26 Safari（Android）— 服务端 API DTO 唯一来源。
 *
 * 配套契约：docs/API_CONTRACT.md
 * 依赖：kotlinx.serialization 1.7.3（见 TECH_DECISIONS.md）
 * backend 副本：由 docs/ApiModels.kt 原样复制，作为服务端 DTO 唯一来源。
 * 客户端副本由数据层成员（储得当）落位到 app/src/main/java/com/ios26/safari/data/remote/dto/。
 *
 * 约定：
 *  - 字段命名统一 camelCase，服务端与客户端均用 kotlinx.serialization 默认策略，不配置 namingStrategy。
 *  - 时间字段为 ISO 8601 UTC 字符串（形如 2024-12-17T08:30:00Z），以 String 承载。
 *  - 所有字段均给出默认值或可空，缺失字段向后兼容。
 *  - 本文件仅含 data class，不含任何逻辑实现。
 */
@file:Suppress("unused")

package com.ios26.safari.data.remote.dto

import kotlinx.serialization.Serializable

// =====================================================================
// 通用
// =====================================================================

/** 统一错误响应信封（所有非 2xx 响应体） */
@Serializable
data class ApiErrorEnvelope(
    val error: ApiError,
)

/**
 * 错误详情。
 * code 取值见 API_CONTRACT.md §3.2：VALIDATION_ERROR / UNAUTHORIZED / FORBIDDEN /
 * NOT_FOUND / CONFLICT / PAYLOAD_TOO_LARGE / UNPROCESSABLE_ENTITY / RATE_LIMITED /
 * INTERNAL_ERROR / UPSTREAM_FETCH_FAILED / SERVICE_UNAVAILABLE
 */
@Serializable
data class ApiError(
    val code: String,
    val message: String,
    val details: Map<String, String>? = null,
    val traceId: String? = null,
)

/** GET /v1/health 响应 */
@Serializable
data class HealthResponse(
    val status: String,
    val serverTime: String,
    val version: String,
)

// =====================================================================
// 起始页推荐站点
// =====================================================================

/** GET /v1/discover/sites 响应 */
@Serializable
data class RecommendedSitesResponse(
    val items: List<RecommendedSite>,
    val total: Int,
    val fetchedAt: String,
)

/**
 * 单个推荐站点。
 * category 取值：news / tech / dev / design / reading / product / science
 */
@Serializable
data class RecommendedSite(
    val id: String,
    val title: String,
    val url: String,
    val category: String,
    /** 服务端清洗后的内联 SVG 文本；客户端禁止以 HTML 注入 WebView */
    val iconSvg: String,
    /** SVG 直链，作为 iconSvg 的兜底来源 */
    val iconUrl: String? = null,
    val description: String? = null,
)

// =====================================================================
// 云同步（书签 / 历史）
// =====================================================================

/** POST /v1/sync/pull 请求。cursors key 为 resource，value 为空串表示全量 */
@Serializable
data class SyncPullRequest(
    val deviceId: String,
    /** resource 取值：bookmark / history */
    val resources: List<String>,
    val cursors: Map<String, String> = emptyMap(),
    val limit: Int = 500,
)

/** POST /v1/sync/pull 响应 */
@Serializable
data class SyncPullResponse(
    /** key 为 resource，value 为该资源的增量分页 */
    val changes: Map<String, ResourceChangePage>,
    val serverTime: String,
)

/** 单个资源的增量分页。nextCursor 为不透明游标，客户端原样回传 */
@Serializable
data class ResourceChangePage(
    val items: List<SyncRecord>,
    val nextCursor: String,
    val hasMore: Boolean,
)

/** POST /v1/sync/push 请求 */
@Serializable
data class SyncPushRequest(
    val deviceId: String,
    val changes: List<SyncRecord>,
)

/** POST /v1/sync/push 响应。逐条结果，部分失败不影响整体 200 */
@Serializable
data class SyncPushResponse(
    val results: List<SyncApplyResult>,
    val serverTime: String,
)

/**
 * 同步记录（pull 与 push 共用）。
 * resource 取值：bookmark / history；deleted=true 表示 tombstone（软删除）。
 * 非删除记录按 resource 填充对应的 bookmark 或 history，另一字段为 null。
 */
@Serializable
data class SyncRecord(
    val id: String,
    val resource: String,
    val deviceId: String,
    val updatedAt: String,
    val deleted: Boolean = false,
    val bookmark: BookmarkPayload? = null,
    val history: HistoryPayload? = null,
)

/** 书签数据体 */
@Serializable
data class BookmarkPayload(
    val title: String,
    val url: String,
    val folder: String? = null,
    val dateAdded: String? = null,
    val faviconUrl: String? = null,
)

/** 历史数据体 */
@Serializable
data class HistoryPayload(
    val title: String,
    val url: String,
    val visitCount: Int = 1,
    val lastVisitTime: String,
)

/**
 * 单条推送结果。
 * status 取值：accepted / conflict（见 conflictWith）/ rejected（见 reason）
 */
@Serializable
data class SyncApplyResult(
    val id: String,
    val status: String,
    val serverUpdatedAt: String? = null,
    val conflictWith: SyncRecord? = null,
    val reason: String? = null,
)

// =====================================================================
// 阅读器模式内容提取
// =====================================================================

/** POST /v1/reader/extract 请求 */
@Serializable
data class ReaderExtractRequest(
    val url: String,
    val preferredLanguage: String? = null,
    val includeImages: Boolean = true,
)

/**
 * 结构化正文块。type 与字段对应：
 *  - paragraph: text
 *  - heading:   level(1-6), text
 *  - image:     src, alt
 *  - quote:     text
 *  - list:      ordered, items
 *  - code:      text
 *  - divider:   无额外字段
 */
@Serializable
data class ReaderBlock(
    val type: String,
    val text: String? = null,
    val level: Int? = null,
    val src: String? = null,
    val alt: String? = null,
    val ordered: Boolean? = null,
    val items: List<String>? = null,
)

/** POST /v1/reader/extract 响应 */
@Serializable
data class ReaderExtractResponse(
    val url: String,
    val finalUrl: String,
    val title: String,
    val byline: String? = null,
    val excerpt: String? = null,
    val siteName: String? = null,
    val language: String? = null,
    val publishedAt: String? = null,
    val readingTimeMinutes: Int? = null,
    /** 服务端白名单清洗后的安全 HTML */
    val contentHtml: String,
    val blocks: List<ReaderBlock>,
    val extractedAt: String,
    val cached: Boolean = false,
)

// =====================================================================
// 版本更新检查
// =====================================================================

/** GET /v1/updates/latest 响应 */
@Serializable
data class UpdateCheckResponse(
    val version: String,
    val versionCode: Int,
    val channel: String = "stable",
    val releaseNotes: String? = null,
    val publishedAt: String,
    val downloadUrl: String,
    /** APK 的 SHA-256，客户端下载后必须校验 */
    val checksumSha256: String,
    val sizeBytes: Long,
    val mandatory: Boolean = false,
    val minSupportedVersionCode: Int? = null,
)
