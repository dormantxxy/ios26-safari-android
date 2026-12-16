package com.ios26.safari.data.repository

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import com.ios26.safari.data.remote.ApiClientFactory
import com.ios26.safari.data.remote.ApiService
import com.ios26.safari.data.remote.dto.SyncPullRequestDto
import com.ios26.safari.data.remote.dto.SyncPullResponseDto
import com.ios26.safari.data.remote.dto.SyncPushRequestDto
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.repository.SettingsRepository
import io.mockk.capture
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * SyncRepositoryImpl 降级路径单元测试（契约 §4 / §6.2）。
 *
 * mock 策略：
 * - Context：relaxed mock；
 * - Settings.Secure.getString 静态方法：mockkStatic，避免 android.jar stub 抛
 *   "Method not mocked"（deviceId() 在在线分支被调用）；
 * - SettingsRepository：flowOf 返回不同 AppSettings 驱动分支；
 * - ApiClientFactory.create 非 suspend 用 every；ApiService.syncPull suspend 用 coEvery。
 *
 * 关键断言（与 DiscoverRepositoryImpl 的差异）：
 * - localOnly 时 pull/push 返回 **Result.success(空增量)**；
 * - 真实网络异常时返回 **Result.failure**（区分「用户主动关闭」与「网络故障」）。
 */
class SyncRepositoryImplTest {

    private val context = mockk<Context>(relaxed = true)
    private val apiService = mockk<ApiService>()
    private val factory = mockk<ApiClientFactory>()

    @Before
    fun setUp() {
        mockkStatic(Settings.Secure::class)
        every { Settings.Secure.getString(any<ContentResolver>(), any<String>()) } returns "device-A"
    }

    @After
    fun tearDown() {
        unmockkStatic(Settings.Secure::class)
    }

    private fun repoWith(settings: AppSettings): SyncRepositoryImpl {
        val settingsRepo = mockk<SettingsRepository>()
        every { settingsRepo.settings() } returns flowOf(settings)
        return SyncRepositoryImpl(context, settingsRepo, factory)
    }

    private fun pushRequest() = SyncPushRequestDto(
        deviceId = "device-A",
        changes = emptyList(),
    )

    @Test
    fun `localOnly pull returns empty success and never calls network`() = runTest {
        val repo = repoWith(AppSettings(localOnly = true, backendUrl = "https://any/v1"))

        val result = repo.pull(cursor = null)

        assertTrue(result.isSuccess)
        val body = result.getOrNull()!!
        assertTrue(body.changes.isEmpty())
        assertNotNull(body.serverTime)
        verify(exactly = 0) { factory.create(any()) }
    }

    @Test
    fun `blank backendUrl pull returns empty success`() = runTest {
        val repo = repoWith(AppSettings(localOnly = false, backendUrl = ""))

        val result = repo.pull(cursor = "some-cursor")

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.changes.isEmpty())
        verify(exactly = 0) { factory.create(any()) }
    }

    @Test
    fun `localOnly push returns empty success and never calls network`() = runTest {
        val repo = repoWith(AppSettings(localOnly = true, backendUrl = "https://any/v1"))

        val result = repo.push(pushRequest())

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.results.isEmpty())
        verify(exactly = 0) { factory.create(any()) }
    }

    @Test
    fun `online pull forwards same cursor to both resources`() = runTest {
        val captured = mutableListOf<SyncPullRequestDto>()
        val response = SyncPullResponseDto(changes = emptyMap(), serverTime = "2024-12-17T08:30:00Z")
        every { factory.create(any()) } returns apiService
        coEvery { apiService.syncPull(capture(captured)) } returns response
        val repo = repoWith(AppSettings(localOnly = false, backendUrl = "https://safari-api.example.com/v1"))

        val result = repo.pull(cursor = "cur-1")

        assertTrue(result.isSuccess)
        assertEquals(1, captured.size)
        assertEquals("cur-1", captured[0].cursors["bookmark"])
        assertEquals("cur-1", captured[0].cursors["history"])
        assertEquals(listOf("bookmark", "history"), captured[0].resources)
    }

    @Test
    fun `network exception yields Result failure`() = runTest {
        every { factory.create(any()) } throws RuntimeException("network down")
        val repo = repoWith(AppSettings(localOnly = false, backendUrl = "https://safari-api.example.com/v1"))

        val pull = repo.pull(null)
        assertTrue("网络异常 pull 必须为 failure", pull.isFailure)

        val push = repo.push(pushRequest())
        assertTrue("网络异常 push 必须为 failure", push.isFailure)
    }
}
