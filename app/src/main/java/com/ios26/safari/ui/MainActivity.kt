package com.ios26.safari.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.ios26.safari.domain.model.AppSettings
import com.ios26.safari.domain.repository.SettingsRepository
import com.ios26.safari.ui.browser.BrowserViewModel
import com.ios26.safari.ui.navigation.SafariNavHost
import com.ios26.safari.ui.theme.SafariTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * App 入口。主题跟随设置项（system / light / dark），并作为 BrowserViewModel 的共享作用域。
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val browserViewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by settingsRepository.settings().collectAsState(
                initial = AppSettings(
                    addressBarLayout = "compact",
                    searchEngine = "google",
                    theme = "system",
                    backendUrl = "",
                    localOnly = true,
                ),
            )
            val darkTheme = when (settings.theme.trim().lowercase()) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            SafariTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SafariNavHost(browserViewModel = browserViewModel)
                }
            }
        }
    }
}
