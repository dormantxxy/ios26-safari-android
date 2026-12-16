package com.ios26.safari.domain.model

/**
 * 应用设置（DataStore 持久化，非 Room 实体）。
 *
 * 所有字段均为不可变值，SettingsRepository.update(transform) 接收变换函数后整体覆盖写回。
 * 枚举以 String 承载，全链路统一为**小写**，与 UI 层选项 value 严格相等比较（M-01 修复）：
 * - addressBarLayout: compact / top / bottom
 * - searchEngine: google / bing / baidu / duckduckgo ...（由 UI 层定义展示）
 * - theme: system / light / dark
 * - backendUrl: 形如 https://safari-api.example.com/v1 或 http://10.0.2.2:8080/v1
 * - localOnly: true 时所有云接口短路，直接使用本地数据/内置站点
 */
data class AppSettings(
    val addressBarLayout: String = LAYOUT_COMPACT,
    val searchEngine: String = SEARCH_GOOGLE,
    val theme: String = THEME_SYSTEM,
    val backendUrl: String = "",
    val localOnly: Boolean = true,
) {
    companion object {
        const val LAYOUT_COMPACT = "compact"
        const val LAYOUT_TOP = "top"
        const val LAYOUT_BOTTOM = "bottom"

        const val SEARCH_GOOGLE = "google"

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        /** API_CONTRACT.md §1.1 占位生产域名，本地模式下不使用 */
        const val DEFAULT_BACKEND_URL = "https://safari-api.example.com/v1"
    }
}
