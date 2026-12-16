/**
 * iOS 26 Safari（Android）— 服务端 API DTO 唯一来源。
 *
 * 配套契约：docs/API_CONTRACT.md
 * 来源：docs/ApiModels.kt（18 个 DTO，字段名与契约 camelCase 一一对应）。
 * 命名：按任务约定统一追加 "Dto" 后缀，以匹配 UI 层接口签名中的
 *       SyncPullResponseDto / SyncPushRequestDto / SyncPushResponseDto / RecommendedSiteDto。
 *
 * 约定：
 *  - 字段命名 camelCase，kotlinx.serialization 默认策略，不配置 namingStrategy。
 *  - 时间字段为 ISO 8601 UTC 字符串，以 String 承载。
 *  - 所有字段均给出默认值或可空，缺失字段向后兼容。
 */
@file:Suppress("unused")

package com.ios26.safari.data.remote.dto

import kotlinx.serialization.Serializable

// =====================================================================
// 通用
// =====================================================================

/** 统一错误响应信封（所有非 2xx 响应体） */
@Serializable
data class ApiErrorEnvelopeDto(
    val error: ApiErrorDto,
)

/**
 * 错误详情。
 * code 取值见 API_CONTRACT.md §3.2。
 */
@Serializable
data class ApiErrorDto(
    val code: String,
    val message: String,
    val details: Map<String, String>? = null,
    val traceId: String? = null,
)

/** GET /v1/health 响应 */
@Serializable
data class HealthResponseDto(
    val status: String,
    val serverTime: String,
    val version: String,
)

// =====================================================================
// 起始页推荐站点
// =====================================================================

/** GET /v1/discover/sites 响应 */
@Serializable
data class RecommendedSitesResponseDto(
    val items: List<RecommendedSiteDto>,
    val total: Int,
    val fetchedAt: String,
)

/**
 * 单个推荐站点。
 * category 取值：news / tech / dev / design / reading / product / science
 */
@Serializable
data class RecommendedSiteDto(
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
data class SyncPullRequestDto(
    val deviceId: String,
    /** resource 取值：bookmark / history */
    val resources: List<String>,
    val cursors: Map<String, String> = emptyMap(),
    val limit: Int = 500,
)

/** POST /v1/sync/pull 响应 */
@Serializable
data class SyncPullResponseDto(
    /** key 为 resource，value 为该资源的增量分页 */
    val changes: Map<String, ResourceChangePageDto>,
    val serverTime: String,
)

/** 单个资源的增量分页。nextCursor 为不透明游标，客户端原样回传 */
@Serializable
data class ResourceChangePageDto(
    val items: List<SyncRecordDto>,
    val nextCursor: String,
    val hasMore: Boolean,
)

/** POST /v1/sync/push 请求 */
@Serializable
data class SyncPushRequestDto(
    val deviceId: String,
    val changes: List<SyncRecordDto>,
)

/** POST /v1/sync/push 响应。逐条结果，部分失败不影响整体 200 */
@Serializable
data class SyncPushResponseDto(
    val results: List<SyncApplyResultDto>,
    val serverTime: String,
)

/**
 * 同步记录（pull 与 push 共用）。
 * resource 取值：bookmark / history；deleted=true 表示 tombstone（软删除）。
 */
@Serializable
data class SyncRecordDto(
    val id: String,
    val resource: String,
    val deviceId: String,
    val updatedAt: String,
    val deleted: Boolean = false,
    val bookmark: BookmarkPayloadDto? = null,
    val history: HistoryPayloadDto? = null,
)

/** 书签数据体 */
@Serializable
data class BookmarkPayloadDto(
    val title: String,
    val url: String,
    val folder: String? = null,
    val dateAdded: String? = null,
    val faviconUrl: String? = null,
)

/** 历史数据体 */
@Serializable
data class HistoryPayloadDto(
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
data class SyncApplyResultDto(
    val id: String,
    val status: String,
    val serverUpdatedAt: String? = null,
    val conflictWith: SyncRecordDto? = null,
    val reason: String? = null,
)

// =====================================================================
// 阅读器模式内容提取
// =====================================================================

/** POST /v1/reader/extract 请求 */
@Serializable
data class ReaderExtractRequestDto(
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
data class ReaderBlockDto(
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
data class ReaderExtractResponseDto(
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
    val blocks: List<ReaderBlockDto>,
    val extractedAt: String,
    val cached: Boolean = false,
)

// =====================================================================
// 版本更新检查
// =====================================================================

/** GET /v1/updates/latest 响应 */
@Serializable
data class UpdateCheckResponseDto(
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
