package com.ios26.safari.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ios26.safari.ui.browser.BrowserViewModel
import com.ios26.safari.ui.browser.UrlUtils
import com.ios26.safari.ui.components.EmptyState
import com.ios26.safari.ui.components.GlassSurface
import com.ios26.safari.ui.components.PageTopBar
import com.ios26.safari.ui.theme.IncognitoPurple
import com.ios26.safari.ui.theme.SafariBlue

/**
 * 卡片式多标签管理：层叠玻璃卡片网格，可新建 / 关闭 / 切换 / 新建无痕标签。
 * 当前标签以蓝色描边高亮，无痕标签带紫色角标。
 */
@Composable
fun TabManagerScreen(
    browserViewModel: BrowserViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TabManagerViewModel = hiltViewModel(),
) {
    val tabs by viewModel.tabs.collectAsState()
    val browserState by browserViewModel.uiState.collectAsState()
    val currentId = browserState.currentTabId

    Column(modifier = modifier.fillMaxSize()) {
        PageTopBar(
            title = "标签页（${tabs.size}）",
            onBack = onBack,
            actions = {
                IconButton(onClick = { viewModel.newTab(incognito = false) }) {
                    Icon(Icons.Default.Add, contentDescription = "新建标签")
                }
            },
        )

        if (tabs.isEmpty()) {
            EmptyState(text = "暂无标签页，点击右上角新建")
            return@Column
        }

        val groups = viewModel.groupTabs(tabs)
        LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(groups, key = { it.name }) { group ->
                // 组标题
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = if (group.isIncognito) IncognitoPurple else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${group.tabs.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // 组内卡片横向层叠
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(group.tabs, key = { it.id }) { tab ->
                        Box(modifier = Modifier.width(160.dp)) {
                            TabCard(
                                title = tab.title.ifBlank { "新标签页" },
                                url = UrlUtils.displayHost(tab.url),
                                isCurrent = tab.id == currentId,
                                isIncognito = tab.isIncognito,
                                onClick = {
                                    browserViewModel.selectTab(tab.id)
                                    onBack()
                                },
                                onClose = { browserViewModel.closeTab(tab.id) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            item(key = "__new_tab__") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.newTab(incognito = false) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("新建标签", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun TabCard(
    title: String,
    url: String,
    isCurrent: Boolean,
    isIncognito: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        cornerRadius = 20.dp,
        alpha = if (isCurrent) 0.24f else 0.14f,
        borderColor = if (isCurrent) SafariBlue else Color.White,
        borderAlpha = if (isCurrent) 0.9f else 0.25f,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isIncognito) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(IncognitoPurple),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "关闭标签", modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }
}
