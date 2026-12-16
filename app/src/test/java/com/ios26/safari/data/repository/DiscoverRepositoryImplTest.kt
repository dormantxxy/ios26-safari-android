package com.ios26.safari.data.repository

import com.ios26.safari.data.remote.ApiClientFactory
import com.ios26.safari.data.remote.ApiService
import com.ios26.safari.data.remote.BuiltInSites
import com.ios26.safari.data.remote.dto.RecommendedSiteDto
import com.ios26.safari.data.remote.dto.RecommendedSitesResponseDto
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.verify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DiscoverRepositoryImpl 降级路径单元测试（契约 §4 / §6.1）。
 *
 * mock 策略：
 * - SettingsRepository：用 flowOf 返回不同 AppSettings，驱动 localOnly / 空 URL 分支；
 * - ApiClientFactory + ApiService：mock，验证「降级分支不触网」与「网络异常仍返回内置站点」。
 *
 * 关键断言：Result 恒为 success（网络不可用是正常分支，不向 UI 抛异常）。
 */
class DiscoverRepositoryImplTest {

    private val apiService = mockk<ApiService>()
    private val factory = mockk<ApiClientFactory>()

    private fun repoWith(settings: AppSettings): DiscoverRepositoryImpl {
        val settingsRepo = mockk<SettingsRepository>()
        every { settingsRepo.settings() } returns flowOf(settings)
        return DiscoverRepositoryImpl(settingsRepo, factory)
    }

    @Test
    fun `localOnly true returns built-in sites and never calls network`() = runTest {
        val repo = repoWith(AppSettings(localOnly = true, backendUrl = "https://any/v1"))

        val result = repo.sites()

        assertTrue(result.isSuccess)
        assertEquals(BuiltInSites.all(), result.getOrNull())
        verify(exactly = 0) { factory.create(any()) }
    }

    @Test
    fun `blank backendUrl returns built-in sites and never calls network`() = runTest {
        val repo = repoWith(AppSettings(localOnly = false, backendUrl = ""))

        val result = repo.sites()

        assertTrue(result.isSuccess)
        assertEquals(BuiltInSites.all(), result.getOrNull())
        verify(exactly = 0) { factory.create(any()) }
    }

    @Test
    fun `online with non-empty response returns server items`() = runTest {
        val remoteItems = listOf(
            RecommendedSiteDto("s1", "Server", "https://server.com", "tech", "<svg/>"),
        )
        every { factory.create(any()) } returns apiService
        coEvery { apiService.discoverSites(limit = 20, offset = 0) } returns
            RecommendedSitesResponseDto(items = remoteItems, total = 1, fetchedAt = "2024-12-17T08:30:00Z")
        val repo = repoWith(AppSettings(localOnly = false, backendUrl = "https://safari-api.example.com/v1"))

        val result = repo.sites()

        assertTrue(result.isSuccess)
        assertEquals(remoteItems, result.getOrNull())
    }

    @Test
    fun `online with empty server list falls back to built-in sites`() = runTest {
        every { factory.create(any()) } returns apiService
        coEvery { apiService.discoverSites(limit = 20, offset = 0) } returns
            RecommendedSitesResponseDto(items = emptyList(), total = 0, fetchedAt = "2024-12-17T08:30:00Z")
        val repo = repoWith(AppSettings(localOnly = false, backendUrl = "https://safari-api.example.com/v1"))

        val result = repo.sites()

        assertTrue(result.isSuccess)
        assertEquals(BuiltInSites.all(), result.getOrNull())
    }

    @Test
    fun `network exception falls back to built-in sites as success`() = runTest {
        every { factory.create(any()) } throws RuntimeException("network unavailable")
        val repo = repoWith(AppSettings(localOnly = false, backendUrl = "https://safari-api.example.com/v1"))

        val result = repo.sites()

        assertTrue("网络异常必须降级为 success，不得抛给 UI", result.isSuccess)
        assertEquals(BuiltInSites.all(), result.getOrNull())
    }
}
