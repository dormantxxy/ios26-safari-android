package com.ios26.safari.di

import com.ios26.safari.data.remote.ApiClientFactory
import com.ios26.safari.data.remote.ApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

/**
 * 网络依赖。
 *
 * - Json / ApiClientFactory / TokenStore / AuthInterceptor 由构造函数 @Inject 自动提供，
 *   此处只需为接口 ApiService 提供默认实例（占位 baseUrl）。
 * - 运行时按 AppSettings.backendUrl 创建/复用客户端由 ApiClientFactory 负责，
 *   使"可配置 baseUrl"与 Hilt 单例图解耦。
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideApiService(factory: ApiClientFactory): ApiService = factory.default()
}
