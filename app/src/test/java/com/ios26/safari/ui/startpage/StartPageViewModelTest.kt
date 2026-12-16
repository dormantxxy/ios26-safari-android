package com.ios26.safari.ui.startpage

import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.repository.BookmarkRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * StartPageViewModel 单元测试。
 * 覆盖：内置站点兜底、书签追加（上限 8）、faviconUrl 降级、隐私报告默认值。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StartPageViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val bookmarksFlow = MutableStateFlow<List<Bookmark>>(emptyList())

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newViewModel(): StartPageViewModel {
        val repo = mockk<BookmarkRepository>()
        every { repo.all() } returns bookmarksFlow
        return StartPageViewModel(repo)
    }

    @Test
    fun `empty bookmarks still show 8 built-in sites`() = runTest {
        val vm = newViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(8, vm.uiState.value.favorites.size)
        assertTrue(vm.uiState.value.favorites.any { it.title == "Apple" })
        assertTrue(vm.uiState.value.favorites.any { it.title == "GitHub" })
    }

    @Test
    fun `bookmarks are appended after built-in sites`() = runTest {
        bookmarksFlow.value = listOf(
            Bookmark(id = 1L, title = "我的站点", url = "https://my.example.com", iconUrl = null),
        )
        val vm = newViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val favorites = vm.uiState.value.favorites
        assertEquals(9, favorites.size)
        assertEquals("我的站点", favorites.last().title)
    }

    @Test
    fun `bookmarks are capped at 8`() = runTest {
        bookmarksFlow.value = (1..12).map {
            Bookmark(id = it.toLong(), title = "B$it", url = "https://b$it.com")
        }
        val vm = newViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // 8 内置 + 最多 8 书签 = 16
        assertEquals(16, vm.uiState.value.favorites.size)
    }

    @Test
    fun `privacy report has local-only defaults`() = runTest {
        val vm = newViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val report = vm.uiState.value.privacyReport
        assertEquals(128, report.blockedTrackers)
        assertEquals(37, report.hiddenRequests)
        assertEquals(12, report.sitesVisited)
    }

    @Test
    fun `faviconUrl prefers custom icon`() {
        val url = StartPageViewModel.faviconUrl("https://cdn/icon.png", "https://apple.com")
        assertEquals("https://cdn/icon.png", url)
    }

    @Test
    fun `faviconUrl falls back to google favicon service`() {
        val url = StartPageViewModel.faviconUrl(null, "https://www.apple.com/path")
        assertEquals("https://www.google.com/s2/favicons?domain=www.apple.com&sz=128", url)
    }

    @Test
    fun `faviconUrl returns empty for invalid url without custom icon`() {
        val url = StartPageViewModel.faviconUrl(null, "not a url")
        assertEquals("", url)
    }
}
