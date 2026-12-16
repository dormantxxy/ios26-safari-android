package com.ios26.safari.domain.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 书签实体（领域模型兼 Room 实体）。
 *
 * - id 自增主键，0 表示尚未落库（与 UI 层约定签名一致）。
 * - iconUrl 可空：后端 favicon 或本地站点图标均可能缺失。
 * - createdAt 使用 Unix 毫秒时间戳（Long），与 Room 排序查询对齐。
 */
@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "iconUrl")
    val iconUrl: String? = null,
    @ColumnInfo(name = "createdAt")
    val createdAt: Long = 0,
)
