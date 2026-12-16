package com.ios26.safari.ui.startpage

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.repository.BookmarkRepository
import com.ios26.safari.ui.theme.SafariTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

/**
 * 起始页 Compose UI 测试（androidTest，运行于设备/模拟器）。
 *
 * 策略：
 * - 手写 FakeBookmarkRepository（避免 Hilt + MockK-android 依赖），构造真实 StartPageViewModel
 *   并在 setContent 中显式传入，绕过默认 hiltViewModel()。
 * - 包一层 SafariTheme 提供 Material3 配色。
 *
 * 覆盖：核心区块渲染（搜索框 / 个人收藏 / 隐私报告 / 快捷入口）、内置站点展示、收藏点击回调、
 *      空态书签、动态追加书签后的 UI 刷新。
 *
 * 注意：GlassSurface 使用 AndroidView + RenderEffect（API31+），本测试需在真机/模拟器运行；
 *      源码侧 Blocker（见 QA_FINDINGS B-01）修复后方可编译。
 */
class StartPageScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeBookmarkRepository(
        initial: List<Bookmark> = emptyList(),
    ) : BookmarkRepository {
        val flow = MutableStateFlow(initial)
        override fun all(): Flow<List<Bookmark>> = flow
        override suspend fun add(b: Bookmark) { flow.value = flow.value + b }
        override suspend fun delete(id: Long) { flow.value = flow.value.filterNot { it.id == id } }
    }

    private fun setStartPage(
        repository: FakeBookmarkRepository = FakeBookmarkRepository(),
        onOpenUrl: (String) -> Unit = {},
        onSearchFocus: () -> Unit = {},
        onOpenBookmarks: () -> Unit = {},
        onOpenHistory: () -> Unit = {},
    ) {
        val viewModel = StartPageViewModel(repository)
        composeTestRule.setContent {
            SafariTheme {
                StartPageScreen(
                    onOpenUrl = onOpenUrl,
                    onSearchFocus = onSearchFocus,
                    onOpenBookmarks = onOpenBookmarks,
                    onOpenHistory = onOpenHistory,
                    viewModel = viewModel,
                )
            }
        }
        // 等待 ViewModel init 中的 collect 完成首帧聚合
        composeTestRule.waitForIdle()
    }

    @Test
    fun startPage_rendersCoreSections() {
        setStartPage()

        composeTestRule.onNodeWithText("起始页").assertIsDisplayed()
        composeTestRule.onNodeWithText("搜索或输入网址").assertIsDisplayed()
        composeTestRule.onNodeWithText("个人收藏").assertIsDisplayed()
        composeTestRule.onNodeWithText("隐私报告").assertIsDisplayed()
        composeTestRule.onNodeWithText("仅本机统计").assertIsDisplayed()
        composeTestRule.onNodeWithText("书签").assertIsDisplayed()
        composeTestRule.onNodeWithText("历史").assertIsDisplayed()
    }

    @Test
    fun startPage_showsBuiltInFavoriteSites() {
        setStartPage()

        composeTestRule.onNodeWithText("Apple").assertIsDisplayed()
        composeTestRule.onNodeWithText("GitHub").assertIsDisplayed()
        composeTestRule.onNodeWithText("MDN").assertIsDisplayed()
    }

    @Test
    fun startPage_showsPrivacyStats() {
        setStartPage()

        composeTestRule.onNodeWithText("已拦截跟踪器").assertIsDisplayed()
        composeTestRule.onNodeWithText("隐藏请求").assertIsDisplayed()
        composeTestRule.onNodeWithText("访问站点").assertIsDisplayed()
    }

    @Test
    fun startPage_clickFavorite_invokesOnOpenUrl() {
        var openedUrl: String? = null
        setStartPage(onOpenUrl = { openedUrl = it })

        composeTestRule.onNodeWithText("Apple").performClick()

        composeTestRule.waitForIdle()
        assert(openedUrl == "https://www.apple.com") { "期望打开 Apple，实际=$openedUrl" }
    }

    @Test
    fun startPage_clickSearchBox_invokesOnSearchFocus() {
        var focused = false
        setStartPage(onSearchFocus = { focused = true })

        composeTestRule.onNodeWithText("搜索或输入网址").performClick()

        assert(focused) { "点击搜索框应触发 onSearchFocus" }
    }

    @Test
    fun startPage_clickShortcuts_invokeCallbacks() {
        var bookmarks = false
        var history = false
        setStartPage(onOpenBookmarks = { bookmarks = true }, onOpenHistory = { history = true })

        composeTestRule.onNodeWithText("书签").performClick()
        composeTestRule.onNodeWithText("历史").performClick()

        assert(bookmarks && history) { "书签/历史快捷入口回调未触发" }
    }

    @Test
    fun startPage_dynamicBookmarkAppears() {
        val repository = FakeBookmarkRepository()
        setStartPage(repository)
        composeTestRule.onNodeWithText("我的站点").assertDoesNotExist()

        composeTestRule.runOnUiThread {
            repository.flow.value = listOf(
                Bookmark(id = 1L, title = "我的站点", url = "https://my.example.com"),
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("我的站点").assertIsDisplayed()
    }
}
