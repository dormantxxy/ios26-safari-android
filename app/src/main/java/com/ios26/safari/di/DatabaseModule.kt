package com.ios26.safari.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.ios26.safari.data.local.BookmarkDao
import com.ios26.safari.data.local.HistoryDao
import com.ios26.safari.data.local.ReadingListDao
import com.ios26.safari.data.local.SafariDatabase
import com.ios26.safari.data.local.TabDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 设置与令牌共用同一个 DataStore 文件，key 各自独立（详见 TokenStore / SettingsRepositoryImpl）。 */
private val Context.safariDataStore: DataStore<Preferences> by preferencesDataStore(name = "safari_settings")

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSafariDatabase(@ApplicationContext context: Context): SafariDatabase =
        Room.databaseBuilder(
            context,
            SafariDatabase::class.java,
            "safari.db",
        ).build()

    @Provides
    @Singleton
    fun provideBookmarkDao(database: SafariDatabase): BookmarkDao = database.bookmarkDao()

    @Provides
    @Singleton
    fun provideHistoryDao(database: SafariDatabase): HistoryDao = database.historyDao()

    @Provides
    @Singleton
    fun provideTabDao(database: SafariDatabase): TabDao = database.tabDao()

    @Provides
    @Singleton
    fun provideReadingListDao(database: SafariDatabase): ReadingListDao = database.readingListDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.safariDataStore
}
