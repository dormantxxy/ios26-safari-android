package com.ios26.safari.ui.browser

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ios26.safari.ui.components.GlassCircleButton
import com.ios26.safari.ui.components.GlassSurface
import com.ios26.safari.ui.find.FindInPageBar
import com.ios26.safari.ui.find.FindInPageUtils
import com.ios26.safari.ui.menu.MenuPanel
import com.ios26.safari.ui.startpage.StartPageScreen
import com.ios26.safari.ui.theme.IncognitoPurple
import com.ios26.safari.ui.theme.SafariBlue

private val ZOOM_STEPS = listOf(50, 75, 100, 125, 150, 175, 200)

/**
 * 主浏览界面：系统 WebView + 悬浮工具栏 + 滚动收缩交互 + 三种地址栏布局 + 玻璃菜单。
 * v2 补齐：边缘手势前进/后退、下拉刷新、桌面模式、文本缩放、翻译降级、保存 PDF、阅读列表等。
 */
@Composable
fun BrowserScreen(
    onNavigate: (String) -> Unit,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    val loadTarget by viewModel.loadTarget.collectAsState()
    val context = LocalContext.current

    var webViewRef by remember { mutableStateOf<SafariWebView?>(null) }
    var showAddressInput by remember { mutableStateOf(false) }
    var addressInputText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var matchCount by remember { mutableIntStateOf(0) }
    var findIndex by remember { mutableIntStateOf(0) }
    var toolbarExpanded by remember { mutableStateOf(true) }
    var pullProgress by remember { mutableFloatStateOf(0f) }

    // 用户导航 / 切换标签时，驱动 WebView 加载
    LaunchedEffect(loadTarget) {
        webViewRef?.loadUrl(loadTarget)
    }

    // 接收 ViewModel 发来的 WebView 命令
    LaunchedEffect(Unit) {
        viewModel.commands.collect { command ->
            val webView = webViewRef ?: return@collect
            when (command) {
                BrowserCommand.GoBack -> if (webView.canGoBack()) webView.goBack()
                BrowserCommand.GoForward -> if (webView.canGoForward()) webView.goForward()
                BrowserCommand.Reload -> webView.reload()
                is BrowserCommand.SetTextZoom -> webView.setTextZoom(command.percent)
                is BrowserCommand.ClearFind -> webView.evaluateJs(FindInPageUtils.clearScript()) {}
                is BrowserCommand.FindInPage -> { /* 查找在 UI 层直接驱动 */ }
            }
        }
    }

    val layout = state.settings.addressBarLayout.lowercase()
    val isTop = layout == "top"
    val isBottom = layout == "bottom"
    val isCompact = !isTop && !isBottom
    val toolbarAlignment = if (isTop) Alignment.TopCenter else Alignment.BottomCenter
    val displayText = if (state.title.isBlank()) UrlUtils.displayHost(state.url) else state.title

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // ---- WebView ----
        AndroidView(
            factory = { ctx ->
                SafariWebView(ctx).apply {
                    onPageStartedCallback = { url -> viewModel.onPageStarted(url) }
                    onPageFinishedCallback = { url, title -> viewModel.onPageFinished(url, title) }
                    onProgressCallback = { progress -> viewModel.onProgressChanged(progress) }
                    onTitleCallback = { title -> viewModel.onTitleChanged(title) }
                    onNavStateCallback = { back, forward -> viewModel.updateNavState(back, forward) }
                    onScrollCallback = { y, oldY ->
                        val delta = y - oldY
                        if (y < 80) toolbarExpanded = true
                        else if (delta > 8) toolbarExpanded = false
                        else if (delta < -8) toolbarExpanded = true
                    }
                    // 边缘手势：右缘左滑后退，左缘右滑前进
                    onGoBackGesture = { if (canGoBack()) goBack() }
                    onGoForwardGesture = { if (canGoForward()) goForward() }
                    // 下拉刷新
                    onPullProgress = { pullProgress = it }
                    onPullToRefresh = { reload() }
                }.also { webViewRef = it }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // ---- 起始页（新标签 / about:blank）----
        if (state.url == UrlUtils.HOME_URL && !state.isLoading) {
            StartPageScreen(
                onOpenUrl = { url -> viewModel.navigateTo(url) },
                onSearchFocus = {
                    addressInputText = ""
                    showAddressInput = true
                },
                onOpenBookmarks = { onNavigate("bookmarks") },
                onOpenHistory = { onNavigate("history") },
                onOpenPrivacy = { onNavigate("privacy") },
                showFavoritesBar = state.showFavoritesBar,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // ---- 加载进度条 ----
        if (state.progress in 1..99) {
            LinearProgressIndicator(
                progress = { state.progress / 100f },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(3.dp),
                color = SafariBlue,
                trackColor = Color.Transparent,
            )
        }

        // ---- 下拉刷新指示 ----
        if (pullProgress > 0f) {
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(20.dp),
                cornerRadius = 20.dp,
                alpha = 0.3f,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LinearProgressIndicator(
                        progress = { pullProgress },
                        modifier = Modifier.width(120.dp).height(4.dp),
                        color = SafariBlue,
                        trackColor = Color.Transparent,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (pullProgress >= 1f) "松开刷新" else "下拉刷新",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // ---- 无痕模式标识 ----
        if (state.incognito) {
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isTop) 4.dp else 12.dp),
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp,
                alpha = 0.24f,
                tint = IncognitoPurple,
            ) {
                Text(
                    text = "无痕浏览",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        // ---- 工具栏：展开态与收缩药丸平滑切换 ----
        AnimatedVisibility(
            visible = toolbarExpanded,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(toolbarAlignment),
        ) {
            BrowserToolbar(
                state = state,
                compact = isCompact,
                displayText = displayText,
                modifier = Modifier
                    .fillMaxWidth(if (isCompact) 0.92f else 0.98f)
                    .padding(
                        horizontal = if (isCompact) 12.dp else 8.dp,
                        vertical = if (isTop) 52.dp else if (isBottom) 16.dp else 20.dp,
                    ),
                onBack = { viewModel.send(BrowserCommand.GoBack) },
                onForward = { viewModel.send(BrowserCommand.GoForward) },
                onReload = { viewModel.send(BrowserCommand.Reload) },
                onMenu = { showMenu = true },
                onAddressClick = {
                    addressInputText = if (state.url == UrlUtils.HOME_URL) "" else state.url
                    showAddressInput = true
                },
            )
        }

        AnimatedVisibility(
            visible = !toolbarExpanded,
            enter = scaleIn(animationSpec = spring(dampingRatio = 0.6f, stiffness = 380f)) + fadeIn(),
            exit = scaleOut(animationSpec = spring(dampingRatio = 0.6f, stiffness = 380f)) + fadeOut(),
            modifier = Modifier.align(toolbarAlignment),
        ) {
            Box(modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = if (isTop) 52.dp else 22.dp,
            )) {
                AddressBarPill(
                    displayText = UrlUtils.displayHost(state.url),
                    isSecure = state.url.startsWith("https", ignoreCase = true),
                    isIncognito = state.incognito,
                    onClick = { toolbarExpanded = true },
                    modifier = Modifier.widthIn(min = 150.dp, max = 240.dp),
                    compact = true,
                )
            }
        }

        // ---- 地址栏输入覆盖层 ----
        if (showAddressInput) {
            AddressBarInputOverlay(
                initialText = addressInputText,
                suggestions = if (addressInputText.isBlank()) emptyList() else viewModel.suggestions(addressInputText),
                searchEngine = state.settings.searchEngine,
                onTextChange = { addressInputText = it },
                onSubmit = { text ->
                    showAddressInput = false
                    toolbarExpanded = true
                    viewModel.submitInput(text)
                },
                onDismiss = { showAddressInput = false },
            )
        }

        // ---- 页面查找 ----
        if (showFind) {
            Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                Spacer(Modifier.height(if (isTop) 52.dp else 8.dp))
                FindInPageBar(
                    query = findQuery,
                    matchCount = matchCount,
                    currentIndex = findIndex,
                    onQueryChange = { q ->
                        findQuery = q
                        val webView = webViewRef
                        if (webView == null || q.isBlank()) {
                            matchCount = 0
                        } else {
                            webView.evaluateJs(FindInPageUtils.highlightScript(q)) { result ->
                                matchCount = result.trim().trim('"').toIntOrNull() ?: 0
                                findIndex = 0
                            }
                        }
                    },
                    onNext = {
                        if (matchCount > 0) {
                            findIndex = (findIndex + 1) % matchCount
                            webViewRef?.evaluateJs(FindInPageUtils.scrollToScript(findIndex)) {}
                        }
                    },
                    onPrev = {
                        if (matchCount > 0) {
                            findIndex = (findIndex - 1 + matchCount) % matchCount
                            webViewRef?.evaluateJs(FindInPageUtils.scrollToScript(findIndex)) {}
                        }
                    },
                    onClose = {
                        showFind = false
                        webViewRef?.evaluateJs(FindInPageUtils.clearScript()) {}
                    },
                )
            }
        }

        // ---- 玻璃菜单 ----
        if (showMenu) {
            MenuPanel(
                onDismiss = { showMenu = false },
                onNewTab = { showMenu = false; viewModel.newTab() },
                onForward = { showMenu = false; viewModel.send(BrowserCommand.GoForward) },
                onReload = { showMenu = false; viewModel.send(BrowserCommand.Reload) },
                onShare = {
                    showMenu = false
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "${state.title}\n${state.url}")
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, "分享页面")) }
                },
                onAddBookmark = { showMenu = false; viewModel.addBookmark(); toast(context, "已添加书签") },
                onBookmarks = { showMenu = false; onNavigate("bookmarks") },
                onHistory = { showMenu = false; onNavigate("history") },
                onDownloads = { showMenu = false; onNavigate("downloads") },
                onReader = {
                    showMenu = false
                    if (UrlUtils.isHttpUrl(state.url)) onNavigate("reader?url=${Uri.encode(state.url)}")
                    else toast(context, "当前页面不支持阅读器")
                },
                onFindInPage = { showMenu = false; showFind = true },
                onDesktopMode = {
                    showMenu = false
                    viewModel.setDesktopMode(!state.desktopMode)
                    webViewRef?.setDesktopMode(!state.desktopMode)
                },
                onTextZoom = {
                    showMenu = false
                    val idx = ZOOM_STEPS.indexOf(state.textZoom)
                    val next = ZOOM_STEPS[(if (idx < 0) 2 else idx + 1) % ZOOM_STEPS.size]
                    viewModel.setTextZoom(next)
                    toast(context, "文本大小：$next%")
                },
                onTranslate = {
                    showMenu = false
                    webViewRef?.showTranslateHint()
                    toast(context, "网页翻译（在线降级）")
                },
                onSavePdf = {
                    showMenu = false
                    val adapter = webViewRef?.createPrintAdapter()
                    val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (adapter != null && manager != null) {
                        runCatching { manager.print("Safari-${state.title}", adapter, null) }
                    } else {
                        toast(context, "打印服务不可用")
                    }
                },
                onAddToHomeScreen = {
                    showMenu = false
                    toast(context, "已创建添加入口（长按桌面添加快捷方式）")
                },
                onReadingList = { showMenu = false; onNavigate("readinglist") },
                onAddToReadingList = {
                    showMenu = false
                    viewModel.addToReadingList()
                    toast(context, "已添加到阅读列表")
                },
                onToggleIncognito = { showMenu = false; viewModel.newTab(incognito = !state.incognito) },
                onSettings = { showMenu = false; onNavigate("settings") },
                isIncognito = state.incognito,
                cloudSyncEnabled = !state.settings.localOnly,
                desktopMode = state.desktopMode,
                textZoom = state.textZoom,
            )
        }
    }
}

private fun toast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

/**
 * 工具栏行：Compact 只保留「后退 / 地址栏 / 菜单」三按钮；Top/Bottom 增加前进与刷新。
 */
@Composable
private fun BrowserToolbar(
    state: BrowserUiState,
    compact: Boolean,
    displayText: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onMenu: () -> Unit,
    onAddressClick: () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        GlassCircleButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "后退",
            onClick = onBack,
            enabled = state.canGoBack,
        )
        Spacer(Modifier.width(if (compact) 10.dp else 6.dp))
        AddressBarPill(
            displayText = displayText,
            isSecure = state.url.startsWith("https", ignoreCase = true),
            isIncognito = state.incognito,
            onClick = onAddressClick,
            modifier = if (compact) Modifier.widthIn(min = 140.dp, max = 230.dp) else Modifier.weight(1f),
            compact = compact,
        )
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            GlassCircleButton(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "前进",
                onClick = onForward,
                enabled = state.canGoForward,
                size = 46.dp,
            )
            Spacer(Modifier.width(6.dp))
            GlassCircleButton(
                icon = Icons.Default.Refresh,
                contentDescription = "刷新",
                onClick = onReload,
                size = 46.dp,
            )
        }
        Spacer(Modifier.width(if (compact) 10.dp else 6.dp))
        GlassCircleButton(
            icon = Icons.Default.Menu,
            contentDescription = "菜单",
            onClick = onMenu,
        )
    }
}
