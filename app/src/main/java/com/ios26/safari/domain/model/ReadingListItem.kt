package com.ios26.safari.domain.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 阅读列表（稍后阅读）条目：领域模型兼 Room 实体。
 *
 * - id 自增主键，0 表示尚未落库；
 * - addedAt 使用 Unix 毫秒时间戳，DAO 按该字段倒序输出；
 * - iconUrl 可空，用于起始页/阅读列表的站点图标。
 */
@Entity(tableName = "reading_list")
data class ReadingListItem(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "iconUrl")
    val iconUrl: String? = null,
    @ColumnInfo(name = "addedAt")
    val addedAt: Long = 0,
)
