package com.ios26.safari.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.repository.SettingsRepository
import com.ios26.safari.ui.theme.SafariTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

/**
 * 设置页 Compose UI 测试（androidTest）。
 *
 * 策略：
 * - 手写 FakeSettingsRepository（MutableStateFlow），update 就地应用 transform，模拟 DataStore 原子写；
 * - 构造真实 SettingsViewModel 并在 setContent 显式传入，绕过 hiltViewModel()；
 * - 覆盖渲染、地址栏布局切换、搜索引擎切换、本地模式开关。
 *
 * 已知偏差（QA_FINDINGS M-01）：SettingsViewModel.DEFAULT 用小写 "compact"，
 * 而 AppSettings 默认大写 "COMPACT"。本测试 Fake 初始注入小写 "compact" 以匹配
 * SettingsScreen 选项 value（小写），使选中态断言可通过；待大小写统一后应同步调整。
 */
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeSettingsRepository(
        initial: AppSettings,
    ) : SettingsRepository {
        val flow = MutableStateFlow(initial)
        override fun settings(): Flow<AppSettings> = flow
        override suspend fun update(transform: (AppSettings) -> AppSettings) {
            flow.value = transform(flow.value)
        }
    }

    /** 小写初值，匹配 SettingsScreen 选项 value（见类注释 M-01）。 */
    private fun lowerCaseDefault() = AppSettings(
        addressBarLayout = "compact",
        searchEngine = "google",
        theme = "system",
        backendUrl = "",
        localOnly = true,
    )

    private fun setSettings(
        repository: FakeSettingsRepository = FakeSettingsRepository(lowerCaseDefault()),
        onBack: () -> Unit = {},
    ): FakeSettingsRepository {
        val viewModel = SettingsViewModel(repository)
        composeTestRule.setContent {
            SafariTheme {
                SettingsScreen(onBack = onBack, viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()
        return repository
    }

    @Test
    fun settings_rendersAllGroups() {
        setSettings()

        composeTestRule.onNodeWithText("设置").assertIsDisplayed()
        composeTestRule.onNodeWithText("地址栏布局").assertIsDisplayed()
        composeTestRule.onNodeWithText("搜索引擎").assertIsDisplayed()
        composeTestRule.onNodeWithText("外观").assertIsDisplayed()
        composeTestRule.onNodeWithText("后端与同步").assertIsDisplayed()
        composeTestRule.onNodeWithText("本地模式").assertIsDisplayed()
    }

    @Test
    fun settings_rendersLayoutOptions() {
        setSettings()

        composeTestRule.onNodeWithText("悬浮").assertIsDisplayed()
        composeTestRule.onNodeWithText("顶部").assertIsDisplayed()
        composeTestRule.onNodeWithText("底部").assertIsDisplayed()
    }

    @Test
    fun settings_rendersSearchEngineOptions() {
        setSettings()

        composeTestRule.onNodeWithText("Google").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bing").assertIsDisplayed()
        composeTestRule.onNodeWithText("DuckDuckGo").assertIsDisplayed()
        composeTestRule.onNodeWithText("百度").assertIsDisplayed()
    }

    @Test
    fun settings_switchLayoutToTop_updatesRepository() {
        val repository = setSettings()
        assert(repository.flow.value.addressBarLayout == "compact")

        composeTestRule.onNodeWithText("顶部").performClick()
        composeTestRule.waitForIdle()

        assert(repository.flow.value.addressBarLayout == "top") {
            "点击顶部后地址栏布局应为 top，实际=${repository.flow.value.addressBarLayout}"
        }
    }

    @Test
    fun settings_switchLayoutToBottom_updatesRepository() {
        val repository = setSettings()

        composeTestRule.onNodeWithText("底部").performClick()
        composeTestRule.waitForIdle()

        assert(repository.flow.value.addressBarLayout == "bottom")
    }

    @Test
    fun settings_switchSearchEngineToBaidu_updatesRepository() {
        val repository = setSettings()

        composeTestRule.onNodeWithText("百度").performClick()
        composeTestRule.waitForIdle()

        assert(repository.flow.value.searchEngine == "baidu")
    }

    @Test
    fun settings_switchThemeToDark_updatesRepository() {
        val repository = setSettings()

        composeTestRule.onNodeWithText("深色").performClick()
        composeTestRule.waitForIdle()

        assert(repository.flow.value.theme == "dark")
    }

    @Test
    fun settings_toggleLocalMode_updatesRepository() {
        val repository = setSettings()
        assert(repository.flow.value.localOnly)

        composeTestRule.onNodeWithText("本地模式").performClick()
        composeTestRule.waitForIdle()

        assert(!repository.flow.value.localOnly) { "点击本地模式行应关闭 localOnly" }
    }

    @Test
    fun settings_backButton_invokesCallback() {
        var backPressed = false
        setSettings(onBack = { backPressed = true })

        // PageTopBar 的返回按钮是 Icon，contentDescription = "返回"
        composeTestRule.onNodeWithContentDescription("返回").performClick()

        assert(backPressed) { "返回按钮应触发 onBack" }
    }
}
