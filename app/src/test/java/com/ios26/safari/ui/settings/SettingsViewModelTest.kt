package com.ios26.safari.ui.settings

import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * SettingsViewModel 单元测试。
 *
 * mock 策略：用一个 MutableStateFlow 作为 SettingsRepository.settings() 的真实数据源，
 * 用 slot 捕获 update(transform) 的变换闭包并就地应用，验证 ViewModel 的 setter 是否正确转发。
 *
 * 使用 kotlinx-coroutines-test 的 StandardTestDispatcher 替换 Main，避免真机时序依赖。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val settingsFlow = MutableStateFlow(AppSettings())
    private val repository = mockk<SettingsRepository>(relaxed = true)
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { repository.settings() } returns settingsFlow
        coEvery { repository.update(any()) } answers { invocation ->
            // 从实参取闭包并就地应用，模拟 DataStore 的原子读-改-写。
            @Suppress("UNCHECKED_CAST")
            val fn = invocation.args[0] as (AppSettings) -> AppSettings
            settingsFlow.value = fn(settingsFlow.value)
            Unit
        }
        viewModel = SettingsViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state comes from repository`() = runTest {
        // stateIn 在订阅前先发 DEFAULT（小写枚举），与 AppSettings() 默认值（大写）不同。
        assertEquals(SettingsViewModel.DEFAULT, viewModel.settings.value)
    }

    @Test
    fun `setAddressBarLayout forwards transform to repository`() = runTest {
        viewModel.setAddressBarLayout("TOP")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("TOP", settingsFlow.first().addressBarLayout)
    }

    @Test
    fun `setSearchEngine and setTheme persist independently`() = runTest {
        viewModel.setSearchEngine("bing")
        viewModel.setTheme("DARK")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("bing", settingsFlow.first().searchEngine)
        assertEquals("DARK", settingsFlow.first().theme)
        assertEquals("COMPACT", settingsFlow.first().addressBarLayout) // 未改字段保持默认
    }

    @Test
    fun `setLocalOnly false disables local mode`() = runTest {
        viewModel.setLocalOnly(false)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(false, settingsFlow.first().localOnly)
    }

    @Test
    fun `setter does not mutate other fields`() = runTest {
        viewModel.setBackendUrl("http://10.0.2.2:8080/v1")
        testDispatcher.scheduler.advanceUntilIdle()

        val s = settingsFlow.first()
        assertEquals("http://10.0.2.2:8080/v1", s.backendUrl)
        assertEquals(true, s.localOnly)
        assertEquals("GOOGLE", s.searchEngine)
        coVerify { repository.update(any()) }
    }
}
