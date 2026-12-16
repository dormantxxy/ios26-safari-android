package com.ios26.safari.ui.browser

import java.net.URLEncoder

/**
 * URL / 搜索词处理。纯 UI 工具，无外部依赖。
 */
internal object UrlUtils {

    const val HOME_URL = "about:blank"

    fun searchUrl(engine: String, query: String): String {
        val q = URLEncoder.encode(query, "UTF-8")
        return when (engine.trim().lowercase()) {
            "bing" -> "https://www.bing.com/search?q=$q"
            "duckduckgo" -> "https://duckduckgo.com/?q=$q"
            "baidu" -> "https://www.baidu.com/s?wd=$q"
            "sogou" -> "https://www.sogou.com/web?query=$q"
            else -> "https://www.google.com/search?q=$q"
        }
    }

    /** 判断输入是网址还是搜索词；搜索词走默认引擎，网址自动补 https。 */
    fun resolve(input: String, searchEngine: String): String {
        val text = input.trim()
        if (text.isEmpty()) return HOME_URL
        val looksLikeUrl = text.contains('.') && !text.contains(' ') ||
            text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("https://", ignoreCase = true)
        return if (looksLikeUrl) {
            if (text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)) {
                text
            } else {
                "https://$text"
            }
        } else {
            searchUrl(searchEngine, text)
        }
    }

    /** 从 URL 提取用于药丸显示的域名。 */
    fun displayHost(url: String): String = runCatching {
        java.net.URL(url).host.removePrefix("www.")
    }.getOrDefault(url)

    fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
}
