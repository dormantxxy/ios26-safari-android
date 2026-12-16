package com.ios26.safari.domain.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 标签页实体（领域模型兼 Room 实体）。
 *
 * - id 为字符串主键（UUID，客户端生成，便于无痕/普通标签统一管理）。
 * - isIncognito 标记无痕标签，无痕标签在会话结束时由 UI 层负责清理。
 * - order 映射到列名 "tab_order"：ORDER 是 SQL 保留字，避免原生排序语句冲突。
 */
@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "isIncognito")
    val isIncognito: Boolean = false,
    @ColumnInfo(name = "tab_order")
    val order: Int = 0,
)
