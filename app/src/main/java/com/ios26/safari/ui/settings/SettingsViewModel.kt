package com.ios26.safari.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 设置页：所有改动经 SettingsRepository 持久化到 DataStore。 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DEFAULT)

    fun setAddressBarLayout(value: String) = update { it.copy(addressBarLayout = value) }
    fun setSearchEngine(value: String) = update { it.copy(searchEngine = value) }
    fun setTheme(value: String) = update { it.copy(theme = value) }
    fun setBackendUrl(value: String) = update { it.copy(backendUrl = value) }
    fun setLocalOnly(value: Boolean) = update { it.copy(localOnly = value) }

    private fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.update(transform) }
    }

    companion object {
        val DEFAULT = AppSettings(
            addressBarLayout = "compact",
            searchEngine = "google",
            theme = "system",
            backendUrl = "",
            localOnly = true,
        )
    }
}
