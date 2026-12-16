package com.ios26.safari.data.repository

import com.ios26.safari.data.remote.ApiClientFactory
import com.ios26.safari.data.remote.BuiltInSites
import com.ios26.safari.data.remote.dto.RecommendedSiteDto
import com.ios26.safari.domain.repository.DiscoverRepository
import com.ios26.safari.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 推荐站点仓库：后端是增强项，不是依赖项。
 *
 * - localOnly / 空 backendUrl / 网络异常 / 服务端返回空列表 → 一律返回内置站点集（BuiltInSites）；
 * - 永不向 UI 抛出网络异常（契约 §4：网络不可用是正常分支），Result 恒为 success；
 * - 服务端 iconSvg 为已清洗的可信 SVG，UI 必须按图片渲染，禁止 HTML 注入 WebView。
 */
@Singleton
class DiscoverRepositoryImpl @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val apiClientFactory: ApiClientFactory,
) : DiscoverRepository {

    override suspend fun sites(): Result<List<RecommendedSiteDto>> = try {
        val settings = settingsRepository.settings().first()
        if (settings.localOnly || settings.backendUrl.isBlank()) {
            Result.success(BuiltInSites.all())
        } else {
            val response = apiClientFactory.create(settings.backendUrl).discoverSites(limit = 20, offset = 0)
            Result.success(response.items.ifEmpty { BuiltInSites.all() })
        }
    } catch (t: Throwable) {
        Result.success(BuiltInSites.all())
    }
}
