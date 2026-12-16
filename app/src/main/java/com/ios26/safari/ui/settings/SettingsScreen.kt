package com.ios26.safari.ui.settings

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ios26.safari.ui.browser.BrowserViewModel
import com.ios26.safari.ui.components.GlassSurface
import com.ios26.safari.ui.components.PageTopBar
import com.ios26.safari.ui.components.SectionTitle
import com.ios26.safari.ui.theme.SafariBlue

/** 设置页：地址栏布局 / 搜索引擎 / 主题 / 后端地址 / 本地模式。 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    browserViewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    val browserState by browserViewModel.uiState.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        PageTopBar(title = "设置", onBack = onBack)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                SectionTitle("地址栏布局")
                ChoiceRow(
                    options = listOf("compact" to "悬浮", "top" to "顶部", "bottom" to "底部"),
                    selected = settings.addressBarLayout,
                    onSelect = viewModel::setAddressBarLayout,
                )
                HintText("悬浮：底部三按钮，滚动收缩为药丸；顶部 / 底部：窄玻璃栏。")
                Spacer(Modifier.height(12.dp))
            }

            item {
                SectionTitle("iPad 风格")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { browserViewModel.setShowFavoritesBar(!browserState.showFavoritesBar) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("显示收藏夹栏", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "在起始页顶部显示常用站点（iPad 风格）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = browserState.showFavoritesBar,
                        onCheckedChange = browserViewModel::setShowFavoritesBar,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            item {
                SectionTitle("搜索引擎")
                ChoiceRow(
                    options = listOf(
                        "google" to "Google",
                        "bing" to "Bing",
                        "duckduckgo" to "DuckDuckGo",
                        "baidu" to "百度",
                    ),
                    selected = settings.searchEngine,
                    onSelect = viewModel::setSearchEngine,
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                SectionTitle("外观")
                ChoiceRow(
                    options = listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色"),
                    selected = settings.theme,
                    onSelect = viewModel::setTheme,
                )
                Spacer(Modifier.height(12.dp))
            }

            item {
                SectionTitle("后端与同步")
                OutlinedTextField(
                    value = settings.backendUrl,
                    onValueChange = viewModel::setBackendUrl,
                    label = { Text("后端地址（Base URL）") },
                    placeholder = { Text("https://safari-api.example.com/v1") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setLocalOnly(!settings.localOnly) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("本地模式", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "开启后不访问后端，仅使用本机数据",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.localOnly, onCheckedChange = viewModel::setLocalOnly)
                }
                HintText("隐私报告仅本机统计，数据不会上传。")
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            GlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clickable { onSelect(value) },
                shape = RoundedCornerShape(14.dp),
                cornerRadius = 14.dp,
                alpha = if (isSelected) 0.30f else 0.12f,
                borderColor = if (isSelected) SafariBlue else androidx.compose.ui.graphics.Color.White,
                borderAlpha = if (isSelected) 0.9f else 0.2f,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) SafariBlue else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    )
}
