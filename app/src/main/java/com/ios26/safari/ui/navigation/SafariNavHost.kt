package com.ios26.safari.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ios26.safari.ui.bookmarks.BookmarksScreen
import com.ios26.safari.ui.browser.BrowserScreen
import com.ios26.safari.ui.browser.BrowserViewModel
import com.ios26.safari.ui.downloads.DownloadsScreen
import com.ios26.safari.ui.history.HistoryScreen
import com.ios26.safari.ui.privacy.PrivacyReportScreen
import com.ios26.safari.ui.reader.ReaderScreen
import com.ios26.safari.ui.readinglist.ReadingListScreen
import com.ios26.safari.ui.settings.SettingsScreen
import com.ios26.safari.ui.tabs.TabManagerScreen

object SafariRoute {
    const val BROWSER = "browser"
    const val TABS = "tabs"
    const val BOOKMARKS = "bookmarks"
    const val HISTORY = "history"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val READING_LIST = "readinglist"
    const val PRIVACY = "privacy"
    const val READER = "reader?url={url}"
    fun reader(url: String) = "reader?url=${android.net.Uri.encode(url)}"
}

/**
 * 全 App 导航图。BrowserViewModel 由 Activity 作用域持有，跨页面共享当前标签/URL 状态。
 */
@Composable
fun SafariNavHost(
    browserViewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = SafariRoute.BROWSER,
        modifier = modifier,
    ) {
        composable(SafariRoute.BROWSER) {
            BrowserScreen(
                viewModel = browserViewModel,
                onNavigate = { route -> navController.navigate(route) },
            )
        }

        composable(SafariRoute.TABS) {
            TabManagerScreen(
                browserViewModel = browserViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(SafariRoute.BOOKMARKS) {
            BookmarksScreen(
                onBack = { navController.popBackStack() },
                onOpenUrl = { url -> browserViewModel.navigateTo(url); navController.popBackStack(SafariRoute.BROWSER, false) },
            )
        }

        composable(SafariRoute.HISTORY) {
            HistoryScreen(
                onBack = { navController.popBackStack() },
                onOpenUrl = { url -> browserViewModel.navigateTo(url); navController.popBackStack(SafariRoute.BROWSER, false) },
            )
        }

        composable(SafariRoute.DOWNLOADS) {
            DownloadsScreen(onBack = { navController.popBackStack() })
        }

        composable(SafariRoute.READING_LIST) {
            ReadingListScreen(
                onBack = { navController.popBackStack() },
                onOpenUrl = { url ->
                    browserViewModel.navigateTo(url)
                    navController.popBackStack(SafariRoute.BROWSER, false)
                },
            )
        }

        composable(SafariRoute.PRIVACY) {
            PrivacyReportScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = SafariRoute.READER,
            arguments = listOf(navArgument("url") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            val raw = entry.arguments?.getString("url").orEmpty()
            ReaderScreen(
                url = android.net.Uri.decode(raw),
                onBack = { navController.popBackStack() },
            )
        }

        composable(SafariRoute.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                browserViewModel = browserViewModel,
            )
        }
    }
}
