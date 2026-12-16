package com.ios26.safari.ui.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ios26.safari.domain.model.TabEntity
import com.ios26.safari.domain.repository.TabRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** 多标签管理状态：标签列表由 Repository 驱动，新建/重排通过 ViewModel。 */
@HiltViewModel
class TabManagerViewModel @Inject constructor(
    private val tabRepository: TabRepository,
) : ViewModel() {

    val tabs: StateFlow<List<TabEntity>> = tabRepository.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun newTab(incognito: Boolean = false) {
        viewModelScope.launch {
            val maxOrder = tabs.value.maxOfOrNull { it.order } ?: -1
            tabRepository.upsert(
                TabEntity(
                    id = UUID.randomUUID().toString(),
                    title = "新标签页",
                    url = com.ios26.safari.ui.browser.UrlUtils.HOME_URL,
                    isIncognito = incognito,
                    order = maxOrder + 1,
                )
            )
        }
    }

    fun reorder(ids: List<String>) {
        viewModelScope.launch {
            ids.forEachIndexed { index, id ->
                tabs.value.find { it.id == id }?.let { tabRepository.upsert(it.copy(order = index)) }
            }
        }
    }

    /**
     * 标签页组（简化版，纯前端分组，沿用现有 TabRepository，不改数据层）：
     * 无痕标签归入独立组，其余按站点 host 聚合，同组最多折叠展示。
     */
    fun groupTabs(source: List<TabEntity>): List<TabGroup> {
        val groups = linkedMapOf<String, MutableList<TabEntity>>()
        source.sortedBy { it.order }.forEach { tab ->
            val key = if (tab.isIncognito) {
                GROUP_INCOGNITO
            } else {
                runCatching { java.net.URL(tab.url).host.removePrefix("www.") }
                    .getOrDefault("其他")
                    .ifBlank { "新标签页" }
            }
            groups.getOrPut(key) { mutableListOf() }.add(tab)
        }
        return groups.map { (key, list) ->
            TabGroup(
                name = when (key) {
                    GROUP_INCOGNITO -> "无痕浏览"
                    "新标签页" -> "新标签页"
                    else -> key
                },
                isIncognito = key == GROUP_INCOGNITO,
                tabs = list,
            )
        }
    }

    companion object {
        const val GROUP_INCOGNITO = "__incognito__"
    }
}

/** 前端标签分组。 */
data class TabGroup(
    val name: String,
    val isIncognito: Boolean,
    val tabs: List<TabEntity>,
)
