package com.ios26.safari.ui.privacy

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ios26.safari.ui.components.GlassSurface
import com.ios26.safari.ui.components.PageTopBar
import com.ios26.safari.ui.theme.PrivacyBlue
import com.ios26.safari.ui.theme.PrivacyGreen

data class TrackerEntry(val domain: String, val blockedCount: Int, val category: String)

/**
 * 隐私报告详情：本地统计展示。数据为静态/模拟，绝不上传（符合 API_CONTRACT §4 隐私设计）。
 */
@Composable
fun PrivacyReportScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackers = trackerEntries()
    Column(modifier = modifier.fillMaxSize()) {
        PageTopBar(title = "隐私报告", onBack = onBack)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    cornerRadius = 20.dp,
                    alpha = 0.14f,
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Shield,
                                contentDescription = null,
                                tint = PrivacyGreen,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("过去 7 天", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Safari 已阻止跟踪器在网站间跟踪你的浏览活动。所有统计仅保存在本机。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row {
                            SummaryStat("128", "已拦截跟踪器", PrivacyBlue)
                            Spacer(Modifier.width(24.dp))
                            SummaryStat("37", "隐藏请求", PrivacyGreen)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "已拦截的跟踪器",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            items(trackers, key = { it.domain }) { tracker ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(10.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tracker.domain.take(1).uppercase(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tracker.domain,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            tracker.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "${tracker.blockedCount} 次",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrivacyBlue,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(value: String, label: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun trackerEntries() = listOf(
    TrackerEntry("adservice.google.com", 42, "广告"),
    TrackerEntry("facebook.net", 27, "社交"),
    TrackerEntry("doubleclick.net", 19, "广告"),
    TrackerEntry("analytics.tiktok.com", 15, "分析"),
    TrackerEntry("scorecardresearch.com", 11, "分析"),
    TrackerEntry("amazon-adsystem.com", 8, "广告"),
    TrackerEntry("criteo.com", 6, "广告"),
)
