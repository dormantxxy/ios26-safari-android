package com.ios26.safari.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReadMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ios26.safari.ui.components.GlassSurface
import com.ios26.safari.ui.theme.IncognitoPurple
import com.ios26.safari.ui.theme.SafariBlue

/**
 * Safari 菜单面板（iOS 26 全功能版）：从右上角弹出的液态玻璃卡片。
 * scrim 点击关闭；网格为主操作，可滚动列表为次级操作（含开关状态与档位）。
 */
@Composable
fun MenuPanel(
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onShare: () -> Unit,
    onAddBookmark: () -> Unit,
    onBookmarks: () -> Unit,
    onHistory: () -> Unit,
    onDownloads: () -> Unit,
    onReader: () -> Unit,
    onFindInPage: () -> Unit,
    onDesktopMode: () -> Unit,
    onTextZoom: () -> Unit,
    onTranslate: () -> Unit,
    onSavePdf: () -> Unit,
    onAddToHomeScreen: () -> Unit,
    onReadingList: () -> Unit,
    onAddToReadingList: () -> Unit,
    onToggleIncognito: () -> Unit,
    onSettings: () -> Unit,
    isIncognito: Boolean,
    cloudSyncEnabled: Boolean,
    desktopMode: Boolean,
    textZoom: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(onClick = onDismiss),
    ) {
        GlassSurface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 56.dp, end = 12.dp, start = 12.dp)
                .width(330.dp),
            shape = RoundedCornerShape(22.dp),
            cornerRadius = 22.dp,
            blurRadius = 24f,
            alpha = 0.38f,
            clipContent = false,
        ) {
            Column(modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState())) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    userScrollEnabled = false,
                ) {
                    item { MenuGridAction(Icons.Default.Add, "新建标签", onNewTab) }
                    item { MenuGridAction(Icons.AutoMirrored.Filled.ArrowForward, "前进", onForward) }
                    item { MenuGridAction(Icons.Default.Refresh, "刷新", onReload) }
                    item { MenuGridAction(Icons.Default.Share, "分享", onShare) }
                    item { MenuGridAction(Icons.Default.Bookmark, "添加书签", onAddBookmark) }
                    item { MenuGridAction(Icons.Default.StarBorder, "书签", onBookmarks) }
                    item { MenuGridAction(Icons.Default.History, "历史", onHistory) }
                    item { MenuGridAction(Icons.Default.Download, "下载", onDownloads) }
                    item { MenuGridAction(Icons.Default.Article, "阅读器", onReader) }
                    item { MenuGridAction(Icons.Default.Search, "查找", onFindInPage) }
                    item { MenuGridAction(Icons.Default.ReadMore, "阅读列表", onReadingList) }
                    item { MenuGridAction(Icons.Default.Translate, "翻译", onTranslate) }
                }

                Spacer(Modifier.height(8.dp))
                Divider()
                Spacer(Modifier.height(4.dp))

                MenuListAction(
                    icon = Icons.Default.Web,
                    label = "请求桌面网站",
                    onClick = onDesktopMode,
                    value = if (desktopMode) "开" else "关",
                    valueTint = if (desktopMode) SafariBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MenuListAction(
                    icon = Icons.Default.TextIncrease,
                    label = "文本大小",
                    onClick = onTextZoom,
                    value = "$textZoom%",
                )
                MenuListAction(Icons.Default.Description, "保存为 PDF / 打印", onSavePdf)
                MenuListAction(Icons.Default.Home, "添加到主屏幕", onAddToHomeScreen)
                MenuListAction(Icons.Default.Bookmark, "添加到阅读列表", onAddToReadingList)
                MenuListAction(
                    icon = Icons.Default.VisibilityOff,
                    label = if (isIncognito) "关闭无痕（新建普通标签）" else "新建无痕标签",
                    onClick = onToggleIncognito,
                    tint = if (isIncognito) IncognitoPurple else MaterialTheme.colorScheme.onSurface,
                )
                MenuListAction(Icons.Default.Settings, "设置", onSettings)

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (cloudSyncEnabled) "云同步已启用" else "云同步未启用（本地模式）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
}

@Composable
private fun MenuGridAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MenuListAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    value: String? = null,
    valueTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = tint, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = MaterialTheme.typography.labelMedium, color = valueTint)
        }
    }
}
