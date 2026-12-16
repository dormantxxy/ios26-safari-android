package com.ios26.safari.data

import com.ios26.safari.data.remote.dto.ResourceChangePage
import com.ios26.safari.data.remote.dto.SyncApplyResult
import com.ios26.safari.data.remote.dto.SyncRecord
import com.ios26.safari.util.parseIso
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

private val VALID_RESOURCES = setOf("bookmark", "history")

/** 数据隔离：owner 为 tokenId，同 token 多设备共享，不同 token 完全隔离（契约 §6.2.2） */
interface SyncRepository {
    fun push(owner: String, records: List<SyncRecord>, serverTime: String): List<SyncApplyResult>
    fun pull(owner: String, resource: String, cursor: String, limit: Int): ResourceChangePage
}

/**
 * 解析 opaque 游标 "<updatedAt>|<id>"。
 * @return null 表示格式非法；Pair(null, "") 表示全量拉取
 */
fun parseSyncCursor(cursor: String): Pair<Instant?, String>? {
    if (cursor.isBlank()) return null to ""
    val parts = cursor.split('|', limit = 2)
    val time = parseIso(parts[0]) ?: return null
    return time to (parts.getOrNull(1) ?: "")
}

/**
 * 内存仓储实现（自用足够）。
 *
 * 生产接入 PostgreSQL 的替换点：
 *  - 表 sync_record(owner, resource, id, device_id, updated_at, deleted, payload_json, PRIMARY KEY(owner,resource,id))
 *  - push 用 `INSERT ... ON CONFLICT ... WHERE excluded.updated_at > sync_record.updated_at` 原子实现 LWW
 *  - pull 用 `(updated_at, id) > (:cursorTime, :cursorId) ORDER BY updated_at, id LIMIT :limit`
 *  - tombstone 定期清理（Retention），避免无限增长
 */
class InMemorySyncRepository : SyncRepository {

    /** key = "$owner:$resource" → value = id 到记录的映射 */
    private val stores = ConcurrentHashMap<String, ConcurrentHashMap<String, SyncRecord>>()

    private fun storeFor(owner: String, resource: String): ConcurrentHashMap<String, SyncRecord> =
        stores.computeIfAbsent("$owner:$resource") { ConcurrentHashMap() }

    override fun push(owner: String, records: List<SyncRecord>, serverTime: String): List<SyncApplyResult> =
        records.map { applyOne(storeFor(owner, it.resource), it, serverTime) }

    /** 单条 LWW：仅当本地版本更新时覆盖；相等视为幂等；更旧返回 conflict + 服务端版本 */
    private fun applyOne(
        store: ConcurrentHashMap<String, SyncRecord>,
        incoming: SyncRecord,
        serverTime: String,
    ): SyncApplyResult {
        if (incoming.resource !in VALID_RESOURCES) {
            return rejected(incoming.id, "resource 必须是 bookmark 或 history")
        }
        val incomingTime = parseIso(incoming.updatedAt)
            ?: return rejected(incoming.id, "updatedAt 不是合法 ISO 8601 时间")
        if (!incoming.deleted) {
            when (incoming.resource) {
                "bookmark" -> {
                    val payload = incoming.bookmark
                        ?: return rejected(incoming.id, "bookmark 记录缺少 bookmark 字段")
                    if (payload.title.isBlank() || payload.url.isBlank()) {
                        return rejected(incoming.id, "bookmark.title 与 url 不能为空")
                    }
                }
                "history" -> {
                    val payload = incoming.history
                        ?: return rejected(incoming.id, "history 记录缺少 history 字段")
                    if (payload.url.isBlank()) {
                        return rejected(incoming.id, "history.url 不能为空")
                    }
                }
            }
        }

        var conflictWith: SyncRecord? = null
        var accepted = false

        store.compute(incoming.id) { _, existing ->
            if (existing == null) {
                accepted = true
                incoming
            } else {
                val existingTime = parseIso(existing.updatedAt) ?: Instant.EPOCH
                when {
                    incomingTime > existingTime -> {
                        accepted = true
                        incoming                       // 新版本覆盖（含 tombstone 覆盖）
                    }
                    incomingTime == existingTime -> {
                        accepted = true
                        existing                       // 幂等，保留原记录
                    }
                    else -> {
                        conflictWith = existing         // 本地更旧，返回服务端版本
                        existing
                    }
                }
            }
        }

        return if (conflictWith != null) {
            SyncApplyResult(
                id = incoming.id,
                status = "conflict",
                serverUpdatedAt = null,
                conflictWith = conflictWith,
                reason = "服务端版本更新，请以 conflictWith 为准",
            )
        } else {
            SyncApplyResult(
                id = incoming.id,
                status = "accepted",
                serverUpdatedAt = serverTime,
                conflictWith = null,
                reason = null,
            )
        }
    }

    override fun pull(owner: String, resource: String, cursor: String, limit: Int): ResourceChangePage {
        val (cursorTime, cursorId) = parseSyncCursor(cursor) ?: (null to "")
        val store = storeFor(owner, resource)

        val candidates = store.values
            .asSequence()
            .filter { record ->
                if (cursorTime == null) return@filter true
                val time = parseIso(record.updatedAt) ?: Instant.EPOCH
                time > cursorTime || (time == cursorTime && record.id > cursorId)
            }
            .sortedWith(compareBy<SyncRecord> { parseIso(it.updatedAt) ?: Instant.EPOCH }.thenBy { it.id })
            .toList()

        val page = candidates.take(limit)
        val hasMore = candidates.size > limit
        val nextCursor = page.lastOrNull()
            ?.let { "${it.updatedAt}|${it.id}" }
            ?: cursor

        return ResourceChangePage(items = page, nextCursor = nextCursor, hasMore = hasMore)
    }

    private fun rejected(id: String, reason: String) = SyncApplyResult(
        id = id,
        status = "rejected",
        serverUpdatedAt = null,
        conflictWith = null,
        reason = reason,
    )
}
