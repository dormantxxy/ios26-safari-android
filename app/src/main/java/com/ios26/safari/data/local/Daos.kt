package com.ios26.safari.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.model.HistoryEntry
import com.ios26.safari.domain.model.ReadingListItem
import com.ios26.safari.domain.model.TabEntity
import kotlinx.coroutines.flow.Flow

/** 书签 DAO：按创建时间倒序输出；提供按 URL 查重，供 UI 去重收藏。 */
@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun all(): Flow<List<Bookmark>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: Bookmark)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun delete(id: Long)

    /** 按 URL 查重（返回最新一条），UI 可用它避免重复添加同一站点。 */
    @Query("SELECT * FROM bookmarks WHERE url = :url ORDER BY createdAt DESC LIMIT 1")
    suspend fun findByUrl(url: String): Bookmark?

    @Query("SELECT COUNT(*) FROM bookmarks WHERE url = :url")
    suspend fun countByUrl(url: String): Int
}

/** 历史 DAO：按访问时间倒序输出，支持一次性清空（无痕/手动清历史）。 */
@Dao
interface HistoryDao {
    @Query("SELECT * FROM history_entries ORDER BY visitedAt DESC")
    fun all(): Flow<List<HistoryEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntry)

    @Query("DELETE FROM history_entries")
    suspend fun clear()

    /** 按 URL 查最近访问记录，便于地址栏补全与去重统计。 */
    @Query("SELECT * FROM history_entries WHERE url = :url ORDER BY visitedAt DESC LIMIT 1")
    suspend fun findByUrl(url: String): HistoryEntry?
}

/** 标签 DAO：按 tab_order 升序输出，保证卡片顺序稳定。 */
@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY tab_order ASC")
    fun all(): Flow<List<TabEntity>>

    /** UPSERT：相同 id（UUID）覆盖，满足 upsert 语义。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tab: TabEntity)

    @Query("DELETE FROM tabs WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM tabs WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): TabEntity?
}

/** 阅读列表 DAO：按加入时间倒序输出；提供 URL 查重（findByUrl / countByUrl）。 */
@Dao
interface ReadingListDao {
    @Query("SELECT * FROM reading_list ORDER BY addedAt DESC")
    fun all(): Flow<List<ReadingListItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ReadingListItem)

    @Query("DELETE FROM reading_list WHERE id = :id")
    suspend fun delete(id: Long)

    /** 按 URL 查重（返回最新一条），UI 可据此避免重复加入阅读列表。 */
    @Query("SELECT * FROM reading_list WHERE url = :url ORDER BY addedAt DESC LIMIT 1")
    suspend fun findByUrl(url: String): ReadingListItem?

    @Query("SELECT COUNT(*) FROM reading_list WHERE url = :url")
    suspend fun countByUrl(url: String): Int
}
