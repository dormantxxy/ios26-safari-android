package com.ios26.safari.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 设置仓库：PreferencesDataStore 持久化。
 *
 * - settings() 将 DataStore 的原语 Preferences 映射为不可变 AppSettings，默认值与领域模型一致；
 * - update(transform) 在 edit 事务内读出当前值 → 应用变换 → 整体写回，保证原子性；
 * - 令牌使用独立 key（TokenStore），不混入 AppSettings，避免泄漏到 UI 层。
 */
@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override fun settings(): Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            addressBarLayout = prefs[KEY_LAYOUT] ?: AppSettings.LAYOUT_COMPACT,
            searchEngine = prefs[KEY_SEARCH_ENGINE] ?: AppSettings.SEARCH_GOOGLE,
            theme = prefs[KEY_THEME] ?: AppSettings.THEME_SYSTEM,
            backendUrl = prefs[KEY_BACKEND_URL] ?: "",
            localOnly = prefs[KEY_LOCAL_ONLY] ?: true,
        )
    }

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val current = AppSettings(
                addressBarLayout = prefs[KEY_LAYOUT] ?: AppSettings.LAYOUT_COMPACT,
                searchEngine = prefs[KEY_SEARCH_ENGINE] ?: AppSettings.SEARCH_GOOGLE,
                theme = prefs[KEY_THEME] ?: AppSettings.THEME_SYSTEM,
                backendUrl = prefs[KEY_BACKEND_URL] ?: "",
                localOnly = prefs[KEY_LOCAL_ONLY] ?: true,
            )
            val next = transform(current)
            prefs[KEY_LAYOUT] = next.addressBarLayout
            prefs[KEY_SEARCH_ENGINE] = next.searchEngine
            prefs[KEY_THEME] = next.theme
            prefs[KEY_BACKEND_URL] = next.backendUrl
            prefs[KEY_LOCAL_ONLY] = next.localOnly
        }
    }

    companion object {
        private val KEY_LAYOUT = stringPreferencesKey("address_bar_layout")
        private val KEY_SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val KEY_THEME = stringPreferencesKey("theme")
        private val KEY_BACKEND_URL = stringPreferencesKey("backend_url")
        private val KEY_LOCAL_ONLY = booleanPreferencesKey("local_only")
    }
}
