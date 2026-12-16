package com.ios26.safari.domain.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 历史记录实体（领域模型兼 Room 实体）。
 * visitedAt 使用 Unix 毫秒时间戳，DAO 按该字段倒序输出。
 */
@Entity(tableName = "history_entries")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "visitedAt")
    val visitedAt: Long = 0,
)
