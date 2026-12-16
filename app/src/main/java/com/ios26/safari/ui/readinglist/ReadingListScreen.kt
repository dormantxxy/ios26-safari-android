package com.ios26.safari.ui.readinglist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReadMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ios26.safari.ui.components.EmptyState
import com.ios26.safari.ui.components.PageTopBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 阅读列表（稍后阅读）：玻璃卡片列表，可打开与删除。 */
@Composable
fun ReadingListScreen(
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReadingListViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsState()
    val dateFormat = SimpleDateFormat("MM月dd日 HH:mm", Locale.getDefault())

    Column(modifier = modifier.fillMaxSize()) {
        PageTopBar(title = "阅读列表", onBack = onBack)

        if (items.isEmpty()) {
            EmptyState(
                text = "阅读列表为空",
                subtext = "在菜单中选择「添加到阅读列表」稍后阅读",
                icon = Icons.Default.ReadMore,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items.sortedByDescending { it.addedAt }, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(item.url) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    RoundedCornerShape(12.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.title.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${item.url}  ·  ${dateFormat.format(Date(item.addedAt))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { viewModel.delete(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "移除")
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
