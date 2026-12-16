package com.ios26.safari.ui.startpage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.repository.BookmarkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 起始页站点（内置兜底集 + 用户书签）。 */
data class FavoriteSite(
    val id: String,
    val title: String,
    val url: String,
    val iconUrl: String,
)

data class PrivacyReport(
    val blockedTrackers: Int = 128,
    val hiddenRequests: Int = 37,
    val sitesVisited: Int = 12,
)

data class StartPageUiState(
    val favorites: List<FavoriteSite> = emptyList(),
    val privacyReport: PrivacyReport = PrivacyReport(),
)

/**
 * 起始页状态。内置默认站点由 App 随包发布，作为无后端时的降级数据；
 * 用户书签经 [BookmarkRepository] 追加，数据不上传。
 */
@HiltViewModel
class StartPageViewModel @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StartPageUiState())
    val uiState: StateFlow<StartPageUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            bookmarkRepository.all().collect { bookmarks ->
                _uiState.value = _uiState.value.copy(
                    favorites = builtInSites + bookmarks.take(8).map { it.toFavorite() },
                )
            }
        }
    }

    private fun Bookmark.toFavorite() = FavoriteSite(
        id = id.toString(),
        title = title,
        url = url,
        iconUrl = faviconUrl(iconUrl, url),
    )

    companion object {
        /** Google Favicon 服务；加载失败时 UI 层回落为首字母占位。 */
        fun faviconUrl(custom: String?, url: String): String =
            custom?.takeIf { it.isNotBlank() }
                ?: runCatching {
                    val host = java.net.URL(url).host
                    "https://www.google.com/s2/favicons?domain=$host&sz=128"
                }.getOrDefault("")

        private val builtInSites = listOf(
            FavoriteSite("apple", "Apple", "https://www.apple.com", "https://www.apple.com/favicon.ico"),
            FavoriteSite("github", "GitHub", "https://github.com", "https://github.com/favicon.ico"),
            FavoriteSite("mdn", "MDN", "https://developer.mozilla.org", "https://developer.mozilla.org/favicon.ico"),
            FavoriteSite("bilibili", "哔哩哔哩", "https://www.bilibili.com", "https://www.bilibili.com/favicon.ico"),
            FavoriteSite("zhihu", "知乎", "https://www.zhihu.com", "https://static.zhihu.com/heifetz/favicon.ico"),
            FavoriteSite("weibo", "微博", "https://weibo.com", "https://weibo.com/favicon.ico"),
            FavoriteSite("douban", "豆瓣", "https://www.douban.com", "https://www.douban.com/favicon.ico"),
            FavoriteSite("sspai", "少数派", "https://sspai.com", "https://sspai.com/favicon.ico"),
        )
    }
}
