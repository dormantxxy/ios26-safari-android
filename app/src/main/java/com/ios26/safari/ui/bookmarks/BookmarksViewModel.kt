package com.ios26.safari.ui.bookmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.repository.BookmarkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val repository: BookmarkRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val bookmarks: StateFlow<List<Bookmark>> = combine(repository.all(), _query) { all, q ->
        if (q.isBlank()) all
        else all.filter { it.title.contains(q, true) || it.url.contains(q, true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onQueryChange(value: String) { _query.value = value }

    fun delete(id: Long) = viewModelScope.launch { repository.delete(id) }

    fun add(title: String, url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            repository.add(
                Bookmark(
                    id = 0L,
                    title = title.trim().ifBlank { trimmed },
                    url = if (trimmed.startsWith("http", true)) trimmed else "https://$trimmed",
                    iconUrl = null,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
    }
}
