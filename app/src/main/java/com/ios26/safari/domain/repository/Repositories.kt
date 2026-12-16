package com.ios26.safari.domain.repository

import com.ios26.safari.data.remote.dto.RecommendedSiteDto
import com.ios26.safari.data.remote.dto.SyncPullResponseDto
import com.ios26.safari.data.remote.dto.SyncPushRequestDto
import com.ios26.safari.data.remote.dto.SyncPushResponseDto
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.model.HistoryEntry
import com.ios26.safari.domain.model.ReadingListItem
import com.ios26.safari.domain.model.TabEntity
import kotlinx.coroutines.flow.Flow

/**
 * 客户端数据层对 UI 层暴露的唯一契约（与任务下发的签名逐字一致，不可更改）。
 * 实现类位于 com.ios26.safari.data.repository，由 Hilt RepositoryModule 注入。
 */

interface BookmarkRepository {
    fun all(): Flow<List<Bookmark>>
    suspend fun add(b: Bookmark)
    suspend fun delete(id: Long)
}

interface HistoryRepository {
    fun all(): Flow<List<HistoryEntry>>
    suspend fun add(e: HistoryEntry)
    suspend fun clear()
}

interface TabRepository {
    fun all(): Flow<List<TabEntity>>
    suspend fun upsert(t: TabEntity)
    suspend fun delete(id: String)
}

interface SettingsRepository {
    fun settings(): Flow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

/**
 * 云同步。cursor 为不透明游标，首轮传 null；原样回传服务端 nextCursor。
 * localOnly 或后端不可用时返回 Result.success(空增量)，UI 据此显示"云同步未启用"。
 */
interface SyncRepository {
    suspend fun pull(cursor: String?): Result<SyncPullResponseDto>
    suspend fun push(request: SyncPushRequestDto): Result<SyncPushResponseDto>
}

/**
 * 起始页推荐站点。localOnly 或任意网络失败时返回内置推荐站点（优雅降级）。
 */
interface DiscoverRepository {
    suspend fun sites(): Result<List<RecommendedSiteDto>>
}

/**
 * 阅读列表（稍后阅读）：纯本地数据源，与 localOnly 无关，始终可用。
 */
interface ReadingListRepository {
    fun all(): Flow<List<ReadingListItem>>
    suspend fun add(item: ReadingListItem)
    suspend fun delete(id: Long)
}
