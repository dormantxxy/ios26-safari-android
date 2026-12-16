package com.ios26.safari.ui.downloads

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class DownloadInfo(
    val id: Long,
    val title: String,
    val uri: String,
    val statusText: String,
    val bytesDownloaded: Long,
    val bytesTotal: Long,
    val progress: Int,
)

/** 下载管理：基于系统 DownloadManager，无需数据层 Repository。 */
@HiltViewModel
class DownloadsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val _downloads = MutableStateFlow<List<DownloadInfo>>(emptyList())
    val downloads: StateFlow<List<DownloadInfo>> = _downloads.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _downloads.value = withContext(Dispatchers.IO) { queryAll() }
        }
    }

    private fun queryAll(): List<DownloadInfo> {
        val result = mutableListOf<DownloadInfo>()
        val cursor: Cursor? = manager.query(DownloadManager.Query())
        cursor?.use { c ->
            val idIdx = c.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleIdx = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val uriIdx = c.getColumnIndex(DownloadManager.COLUMN_URI)
            val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val reasonIdx = c.getColumnIndex(DownloadManager.COLUMN_REASON)
            val bytesIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            while (c.moveToNext()) {
                val status = if (statusIdx >= 0) c.getInt(statusIdx) else -1
                val reason = if (reasonIdx >= 0) c.getInt(reasonIdx) else 0
                val bytes = if (bytesIdx >= 0) c.getLong(bytesIdx) else 0L
                val total = if (totalIdx >= 0) c.getLong(totalIdx) else 0L
                val statusText = when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> "已完成"
                    DownloadManager.STATUS_FAILED -> "失败（code=$reason）"
                    DownloadManager.STATUS_RUNNING -> "下载中"
                    DownloadManager.STATUS_PAUSED -> "已暂停"
                    DownloadManager.STATUS_PENDING -> "等待中"
                    else -> "未知"
                }
                result.add(
                    DownloadInfo(
                        id = if (idIdx >= 0) c.getLong(idIdx) else -1L,
                        title = if (titleIdx >= 0) c.getString(titleIdx) ?: "下载" else "下载",
                        uri = if (uriIdx >= 0) c.getString(uriIdx) ?: "" else "",
                        statusText = statusText,
                        bytesDownloaded = bytes,
                        bytesTotal = total,
                        progress = if (total > 0) (bytes * 100 / total).toInt().coerceIn(0, 100) else 0,
                    )
                )
            }
        }
        return result
    }

    fun remove(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { manager.remove(id) }
            refresh()
        }
    }
}
