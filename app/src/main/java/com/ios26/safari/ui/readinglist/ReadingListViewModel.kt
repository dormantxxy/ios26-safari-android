package com.ios26.safari.ui.readinglist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ios26.safari.domain.model.ReadingListItem
import com.ios26.safari.domain.repository.ReadingListRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 阅读列表状态：列表由 Repository 驱动，删除经 ViewModel。 */
@HiltViewModel
class ReadingListViewModel @Inject constructor(
    private val repository: ReadingListRepository,
) : ViewModel() {

    val items: StateFlow<List<ReadingListItem>> = repository.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }
}
