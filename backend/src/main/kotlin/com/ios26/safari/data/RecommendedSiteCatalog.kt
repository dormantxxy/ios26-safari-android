package com.ios26.safari.data

import com.ios26.safari.data.remote.dto.RecommendedSite

/**
 * 起始页推荐站点内容源（契约 §6.1）。
 * 当前为内置可信数据集；生产接 PostgreSQL 时只需替换本类的数据来源，
 * 保持 query() 签名不变即可。SVG 在构造时一次性预清洗。
 */
class RecommendedSiteCatalog(cacheSeconds: Long) {

    private val all: List<RecommendedSite> = DEFAULT_SITES.map { site ->
        site.copy(iconSvg = sanitizeIconSvg(site.iconSvg))
    }

    init {
        require(cacheSeconds >= 0) { "discovery.cacheSeconds 不能为负" }
    }

    /** @return Pair(分页数据, 过滤后总数) */
    fun query(category: String?, limit: Int, offset: Int): Pair<List<RecommendedSite>, Int> {
        val filtered = if (category.isNullOrBlank()) all else all.filter { it.category == category }
        val safeOffset = offset.coerceIn(0, filtered.size)
        return filtered.drop(safeOffset).take(limit) to filtered.size
    }

    companion object {
        private val VALID_CATEGORIES = setOf("news", "tech", "dev", "design", "reading", "product", "science")

        fun isKnownCategory(value: String): Boolean = value in VALID_CATEGORIES

        /**
         * 对可信内置 SVG 做防御性清洗（契约 §8.3）。
         * 使用正则而非 HTML parser，避免 Jsoup 把 viewBox 等驼峰属性小写化而破坏 SVG。
         * 若未来接入外部 SVG 源，应改用 XML parser + 标签/属性白名单。
         */
        internal fun sanitizeIconSvg(raw: String): String {
            var result = raw
            result = Regex("""<script\b[^>]*>[\\s\\S]*?</script\s*>""", setOf(RegexOption.IGNORE_CASE))
                .replace(result, "")
            result = Regex("""<foreignObject\b[^>]*>[\\s\\S]*?</foreignObject\s*>""", setOf(RegexOption.IGNORE_CASE))
                .replace(result, "")
            result = Regex("""<style\b[^>]*>[\\s\\S]*?</style\s*>""", setOf(RegexOption.IGNORE_CASE))
                .replace(result, "")
            result = Regex("""\son[a-z]+\s*=\s*("[^"]*"|'[^']*'|[^\s>]+)""", RegexOption.IGNORE_CASE)
                .replace(result, "")
            result = Regex("""javascript\s*:""", RegexOption.IGNORE_CASE).replace(result, "")
            return result.trim()
        }

        private fun icon(letter: String, color: String): String =
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" width="64" height="64">""" +
                """<rect width="64" height="64" rx="14" fill="$color"/>""" +
                """<text x="32" y="43" font-family="system-ui,-apple-system,sans-serif" font-size="34" """ +
                """font-weight="700" text-anchor="middle" fill="#FFFFFF">$letter</text></svg>"""

        private val DEFAULT_SITES: List<RecommendedSite> = listOf(
            RecommendedSite("site_apple", "Apple", "https://www.apple.com", "tech", icon("A", "#1D1D1F"), null, "官方网站"),
            RecommendedSite("site_github", "GitHub", "https://github.com", "dev", icon("G", "#24292F"), null, "代码托管"),
            RecommendedSite("site_mdn", "MDN Web Docs", "https://developer.mozilla.org", "dev", icon("M", "#000000"), null, "Web 技术文档"),
            RecommendedSite("site_kotlin", "Kotlin", "https://kotlinlang.org", "dev", icon("K", "#7F52FF"), null, "Kotlin 官网"),
            RecommendedSite("site_stackoverflow", "Stack Overflow", "https://stackoverflow.com", "dev", icon("S", "#F48024"), null, "开发者问答"),
            RecommendedSite("site_theverge", "The Verge", "https://www.theverge.com", "news", icon("V", "#5B31C5"), null, "科技资讯"),
            RecommendedSite("site_bbc", "BBC News", "https://www.bbc.com/news", "news", icon("B", "#BB1919"), null, "国际新闻"),
            RecommendedSite("site_hackernews", "Hacker News", "https://news.ycombinator.com", "news", icon("H", "#FF6600"), null, "技术社区"),
            RecommendedSite("site_figma", "Figma", "https://www.figma.com", "design", icon("F", "#F24E1E"), null, "设计协作"),
            RecommendedSite("site_dribbble", "Dribbble", "https://dribbble.com", "design", icon("D", "#EA4C89"), null, "设计灵感"),
            RecommendedSite("site_wikipedia", "Wikipedia", "https://www.wikipedia.org", "reading", icon("W", "#3366CC"), null, "百科全书"),
            RecommendedSite("site_nasa", "NASA", "https://www.nasa.gov", "science", icon("N", "#0B3D91"), null, "航天与科学"),
            RecommendedSite("site_producthunt", "Product Hunt", "https://www.producthunt.com", "product", icon("P", "#DA552F"), null, "新产品发现"),
        )
    }
}
