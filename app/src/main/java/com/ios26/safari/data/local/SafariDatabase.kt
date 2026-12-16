package com.ios26.safari.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.model.HistoryEntry
import com.ios26.safari.domain.model.ReadingListItem
import com.ios26.safari.domain.model.TabEntity

/**
 * 本地持久库（书签 / 历史 / 标签 / 阅读列表），版本 1。
 *
 * 阅读列表在首次发布前直接纳入 v1 表结构，无需 Migration；
 * 设置项不入库：由 PreferencesDataStore 单独持久化（见 SettingsRepositoryImpl）。
 * 后续版本新增字段时提供 Migration 对象并在 DatabaseModule 中 .addMigrations(...)。
 */
@Database(
    entities = [Bookmark::class, HistoryEntry::class, TabEntity::class, ReadingListItem::class],
    version = 1,
    exportSchema = false,
)
abstract class SafariDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun tabDao(): TabDao
    abstract fun readingListDao(): ReadingListDao
}
