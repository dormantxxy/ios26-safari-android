package com.ios26.safari.data.repository

import android.content.Context
import android.provider.Settings as AndroidSettings
import com.ios26.safari.data.remote.ApiClientFactory
import com.ios26.safari.data.remote.dto.SyncPullRequestDto
import com.ios26.safari.data.remote.dto.SyncPullResponseDto
import com.ios26.safari.data.remote.dto.SyncPushRequestDto
import com.ios26.safari.data.remote.dto.SyncPushResponseDto
import com.ios26.safari.domain.repository.SettingsRepository
import com.ios26.safari.domain.repository.SyncRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 云同步仓库（书签 / 历史）。
 *
 * 降级策略（API_CONTRACT.md §4 / §6.2）：
 * - localOnly=true 或 backendUrl 为空：不发任何网络请求，返回空增量/空结果，UI 显示"云同步未启用"；
 * - 真实网络异常：返回 Result.failure，UI 可据此提示重试（与"用户主动关闭同步"区分）；
 * - 所有响应体均为 JSON 对象，不存在空 body（契约 §1.2），因此可安全构造空 DTO。
 *
 * 注意：UI 契约的 pull(cursor) 只有一个游标参数，而服务端 cursors 是按 resource 的 map；
 * 这里将同一游标应用到 bookmark 与 history 两个资源，是最贴合当前签名的实现。
 */
@Singleton
class SyncRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val apiClientFactory: ApiClientFactory,
) : SyncRepository {

    override suspend fun pull(cursor: String?): Result<SyncPullResponseDto> = try {
        val settings = settingsRepository.settings().first()
        if (settings.localOnly || settings.backendUrl.isBlank()) {
            Result.success(SyncPullResponseDto(changes = emptyMap(), serverTime = nowIso()))
        } else {
            val request = SyncPullRequestDto(
                deviceId = deviceId(),
                resources = listOf(RESOURCE_BOOKMARK, RESOURCE_HISTORY),
                cursors = mapOf(
                    RESOURCE_BOOKMARK to (cursor ?: ""),
                    RESOURCE_HISTORY to (cursor ?: ""),
                ),
                limit = 500,
            )
            Result.success(apiClientFactory.create(settings.backendUrl).syncPull(request))
        }
    } catch (t: Throwable) {
        Result.failure(t)
    }

    override suspend fun push(request: SyncPushRequestDto): Result<SyncPushResponseDto> = try {
        val settings = settingsRepository.settings().first()
        if (settings.localOnly || settings.backendUrl.isBlank()) {
            Result.success(SyncPushResponseDto(results = emptyList(), serverTime = nowIso()))
        } else {
            // 主键由客户端生成，服务端不重新分配（契约 §1.2），因此原样透传 request。
            Result.success(apiClientFactory.create(settings.backendUrl).syncPush(request))
        }
    } catch (t: Throwable) {
        Result.failure(t)
    }

    /** 稳定设备标识：ANDROID_ID 用于同步统计与冲突追溯。 */
    private fun deviceId(): String =
        AndroidSettings.Secure.getString(context.contentResolver, AndroidSettings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() } ?: "unknown-device"

    private fun nowIso(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())

    companion object {
        private const val RESOURCE_BOOKMARK = "bookmark"
        private const val RESOURCE_HISTORY = "history"
    }
}
