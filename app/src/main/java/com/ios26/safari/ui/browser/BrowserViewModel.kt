package com.ios26.safari.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.model.HistoryEntry
import com.ios26.safari.domain.model.ReadingListItem
import com.ios26.safari.domain.model.TabEntity
import com.ios26.safari.domain.repository.BookmarkRepository
import com.ios26.safari.domain.repository.HistoryRepository
import com.ios26.safari.domain.repository.ReadingListRepository
import com.ios26.safari.domain.repository.SettingsRepository
import com.ios26.safari.domain.repository.TabRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class BrowserUiState(
    val tabs: List<TabEntity> = emptyList(),
    val currentTabId: String? = null,
    val url: String = UrlUtils.HOME_URL,
    val title: String = "",
    val progress: Int = 100,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val settings: AppSettings = AppSettings("compact", "google", "system", "", true),
    val incognito: Boolean = false,
    val desktopMode: Boolean = false,
    val textZoom: Int = 100,
    val showFavoritesBar: Boolean = false,
)

/** 需要 WebView 执行的一次性指令。 */
sealed interface BrowserCommand {
    data object GoBack : BrowserCommand
    data object GoForward : BrowserCommand
    data object Reload : BrowserCommand
    data class FindInPage(val query: String) : BrowserCommand
    data object ClearFind : BrowserCommand
    data class SetTextZoom(val percent: Int) : BrowserCommand
}

data class AddressSuggestion(val text: String, val source: String)

/**
 * 主浏览界面状态中枢。所有数据访问经 Repository，UI 不直接触达 Room/Retrofit。
 */
@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val tabRepository: TabRepository,
    private val historyRepository: HistoryRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val settingsRepository: SettingsRepository,
    private val readingListRepository: ReadingListRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    /** 触发 WebView.loadUrl 的目标（用户提交 / 切换标签时更新）。 */
    private val _loadTarget = MutableStateFlow(UrlUtils.HOME_URL)
    val loadTarget: StateFlow<String> = _loadTarget.asStateFlow()

    private val _commands = MutableSharedFlow<BrowserCommand>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val commands: SharedFlow<BrowserCommand> = _commands.asSharedFlow()

    private var cachedHistory: List<HistoryEntry> = emptyList()
    private var cachedBookmarks: List<Bookmark> = emptyList()
    private var initialized = false

    init {
        viewModelScope.launch {
            historyRepository.all().collect { cachedHistory = it }
        }
        viewModelScope.launch {
            bookmarkRepository.all().collect { cachedBookmarks = it }
        }
        viewModelScope.launch {
            combine(tabRepository.all(), settingsRepository.settings()) { tabs, settings -> tabs to settings }
                .collectLatest { (tabs, settings) ->
                    val current = tabs.find { it.id == _uiState.value.currentTabId }
                        ?: tabs.minByOrNull { it.order }
                    _uiState.value = _uiState.value.copy(
                        tabs = tabs,
                        currentTabId = current?.id,
                        settings = settings,
                        incognito = current?.isIncognito ?: false,
                    )
                    if (!initialized) {
                        initialized = true
                        if (current == null) {
                            newTab(incognito = false)
                        } else {
                            _loadTarget.value = current.url.ifBlank { UrlUtils.HOME_URL }
                        }
                    }
                }
        }
    }

    // ---------------------------------------------------------------- 导航

    fun submitInput(input: String) {
        val url = UrlUtils.resolve(input, _uiState.value.settings.searchEngine)
        navigateTo(url)
    }

    fun navigateTo(url: String) {
        if (url.isBlank()) return
        _uiState.value = _uiState.value.copy(url = url, title = "", progress = 0, isLoading = true)
        _loadTarget.value = url
        val tabId = _uiState.value.currentTabId
        if (tabId != null) {
            val tab = _uiState.value.tabs.find { it.id == tabId }
            if (tab != null) {
                viewModelScope.launch {
                    tabRepository.upsert(tab.copy(url = url, title = url))
                }
            }
        }
        if (UrlUtils.isHttpUrl(url)) {
            viewModelScope.launch {
                historyRepository.add(
                    HistoryEntry(id = 0L, title = url, url = url, visitedAt = System.currentTimeMillis())
                )
            }
        }
    }

    fun onPageStarted(url: String) {
        _uiState.value = _uiState.value.copy(url = url, progress = 0, isLoading = true)
    }

    fun onPageFinished(url: String, title: String) {
        _uiState.value = _uiState.value.copy(
            url = url,
            title = title.ifBlank { UrlUtils.displayHost(url) },
            progress = 100,
            isLoading = false,
        )
        val tabId = _uiState.value.currentTabId
        if (tabId != null && url != UrlUtils.HOME_URL) {
            val tab = _uiState.value.tabs.find { it.id == tabId }
            if (tab != null) {
                viewModelScope.launch {
                    tabRepository.upsert(tab.copy(url = url, title = title.ifBlank { tab.title }))
                }
            }
        }
    }

    fun onProgressChanged(progress: Int) {
        _uiState.value = _uiState.value.copy(
            progress = progress,
            isLoading = progress in 1..99,
        )
    }

    fun onTitleChanged(title: String) {
        _uiState.value = _uiState.value.copy(title = title)
    }

    fun updateNavState(canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.value = _uiState.value.copy(canGoBack = canGoBack, canGoForward = canGoForward)
    }

    fun send(command: BrowserCommand) {
        _commands.tryEmit(command)
    }

    // ---------------------------------------------------------------- 阅读列表 / 视图偏好

    /** 添加当前页面到阅读列表。 */
    fun addToReadingList() {
        val state = _uiState.value
        if (state.url == UrlUtils.HOME_URL) return
        viewModelScope.launch {
            readingListRepository.add(
                ReadingListItem(
                    id = 0L,
                    title = state.title.ifBlank { UrlUtils.displayHost(state.url) },
                    url = state.url,
                    iconUrl = null,
                    addedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    fun setDesktopMode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(desktopMode = enabled)
    }

    fun setTextZoom(percent: Int) {
        val value = percent.coerceIn(50, 200)
        _uiState.value = _uiState.value.copy(textZoom = value)
        send(BrowserCommand.SetTextZoom(value))
    }

    fun setShowFavoritesBar(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(showFavoritesBar = enabled)
    }

    // ---------------------------------------------------------------- 标签

    fun newTab(incognito: Boolean = _uiState.value.incognito) {
        viewModelScope.launch {
            val maxOrder = _uiState.value.tabs.maxOfOrNull { it.order } ?: -1
            val tab = TabEntity(
                id = UUID.randomUUID().toString(),
                title = "新标签页",
                url = UrlUtils.HOME_URL,
                isIncognito = incognito,
                order = maxOrder + 1,
            )
            tabRepository.upsert(tab)
            _uiState.value = _uiState.value.copy(
                currentTabId = tab.id,
                url = UrlUtils.HOME_URL,
                title = "新标签页",
                incognito = incognito,
            )
            _loadTarget.value = UrlUtils.HOME_URL
        }
    }

    fun selectTab(id: String) {
        val tab = _uiState.value.tabs.find { it.id == id } ?: return
        _uiState.value = _uiState.value.copy(
            currentTabId = tab.id,
            url = tab.url,
            title = tab.title,
            incognito = tab.isIncognito,
        )
        _loadTarget.value = tab.url.ifBlank { UrlUtils.HOME_URL }
    }

    fun closeTab(id: String) {
        viewModelScope.launch {
            tabRepository.delete(id)
            if (_uiState.value.currentTabId == id) {
                val remaining = _uiState.value.tabs.filter { it.id != id }
                val next = remaining.minByOrNull { it.order }
                if (next != null) {
                    selectTab(next.id)
                } else {
                    newTab(incognito = false)
                }
            }
        }
    }

    // ---------------------------------------------------------------- 书签 / 建议

    fun addBookmark() {
        val state = _uiState.value
        if (state.url == UrlUtils.HOME_URL) return
        viewModelScope.launch {
            bookmarkRepository.add(
                Bookmark(
                    id = 0L,
                    title = state.title.ifBlank { UrlUtils.displayHost(state.url) },
                    url = state.url,
                    iconUrl = null,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
    }

    fun suggestions(query: String): List<AddressSuggestion> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val fromHistory = cachedHistory
            .filter { it.title.contains(q, true) || it.url.contains(q, true) }
            .distinctBy { it.url }
            .take(4)
            .map { AddressSuggestion(it.url, "历史") }
        val fromBookmarks = cachedBookmarks
            .filter { it.title.contains(q, true) || it.url.contains(q, true) }
            .distinctBy { it.url }
            .take(3)
            .map { AddressSuggestion(it.url, "书签") }
        val search = AddressSuggestion(q, "搜索 ${_uiState.value.settings.searchEngine}")
        return (listOf(search) + fromBookmarks + fromHistory).distinctBy { it.text }.take(8)
    }
}
