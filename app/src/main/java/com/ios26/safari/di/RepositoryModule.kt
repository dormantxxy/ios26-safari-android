package com.ios26.safari.di

import com.ios26.safari.data.repository.BookmarkRepositoryImpl
import com.ios26.safari.data.repository.DiscoverRepositoryImpl
import com.ios26.safari.data.repository.HistoryRepositoryImpl
import com.ios26.safari.data.repository.ReadingListRepositoryImpl
import com.ios26.safari.data.repository.SettingsRepositoryImpl
import com.ios26.safari.data.repository.SyncRepositoryImpl
import com.ios26.safari.data.repository.TabRepositoryImpl
import com.ios26.safari.domain.repository.BookmarkRepository
import com.ios26.safari.domain.repository.DiscoverRepository
import com.ios26.safari.domain.repository.HistoryRepository
import com.ios26.safari.domain.repository.ReadingListRepository
import com.ios26.safari.domain.repository.SettingsRepository
import com.ios26.safari.domain.repository.SyncRepository
import com.ios26.safari.domain.repository.TabRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 所有 Repository 接口 → 实现类的绑定，UI 层只依赖 domain.repository 接口。 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindBookmarkRepository(impl: BookmarkRepositoryImpl): BookmarkRepository

    @Binds
    @Singleton
    abstract fun bindHistoryRepository(impl: HistoryRepositoryImpl): HistoryRepository

    @Binds
    @Singleton
    abstract fun bindTabRepository(impl: TabRepositoryImpl): TabRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindSyncRepository(impl: SyncRepositoryImpl): SyncRepository

    @Binds
    @Singleton
    abstract fun bindDiscoverRepository(impl: DiscoverRepositoryImpl): DiscoverRepository

    @Binds
    @Singleton
    abstract fun bindReadingListRepository(impl: ReadingListRepositoryImpl): ReadingListRepository
}
