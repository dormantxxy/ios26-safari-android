package com.ios26.safari.data.remote

import com.ios26.safari.data.remote.dto.RecommendedSiteDto

/**
 * 内置推荐站点兜底集（随包发布）。
 *
 * 触发条件：AppSettings.localOnly=true / backendUrl 为空 / 任意网络或解析异常。
 * 图标以轻量内联 SVG（emoji + 圆角底色）呈现，符合契约 §6.1 "含内置 SVG 图标" 的降级要求。
 * 注意：客户端禁止将 SVG 以 HTML 注入 WebView，应由 Coil + SVG 解码器按图片渲染。
 */
object BuiltInSites {

    /** 静态 ISO 8601 时间戳，避免为占位元数据引入 java.time 脱糖依赖。 */
    private const val FETCHED_AT = "2024-12-17T08:30:00Z"

    fun all(): List<RecommendedSiteDto> = listOf(
        site("site_apple", "Apple", "https://www.apple.com", "tech", "🍎", "#1D1D1F", "Apple 官方网站"),
        site("site_wikipedia", "Wikipedia", "https://www.wikipedia.org", "reading", "📖", "#4A4A4A", "自由百科全书"),
        site("site_github", "GitHub", "https://github.com", "dev", "🐙", "#24292F", "代码托管与协作"),
        site("site_mdn", "MDN Web Docs", "https://developer.mozilla.org", "dev", "📚", "#000000", "Web 技术文档"),
        site("site_stackoverflow", "Stack Overflow", "https://stackoverflow.com", "dev", "📋", "#F48024", "开发者问答社区"),
        site("site_youtube", "YouTube", "https://www.youtube.com", "news", "▶️", "#FF0033", "视频平台"),
        site("site_reddit", "Reddit", "https://www.reddit.com", "news", "👽", "#FF4500", "社区资讯"),
        site("site_apple_news", "Apple News", "https://news.apple.com", "news", "📰", "#1D1D1F", "新闻聚合"),
        site("site_figma", "Figma", "https://www.figma.com", "design", "🎨", "#A259FF", "界面设计协作"),
        site("site_nasa", "NASA", "https://www.nasa.gov", "science", "🚀", "#0B3D91", "航天与科学"),
    )

    private fun site(
        id: String,
        title: String,
        url: String,
        category: String,
        emoji: String,
        color: String,
        description: String,
    ): RecommendedSiteDto = RecommendedSiteDto(
        id = id,
        title = title,
        url = url,
        category = category,
        iconSvg = buildSvg(emoji, color),
        iconUrl = null,
        description = description,
    )

    private fun buildSvg(emoji: String, color: String): String =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="14" fill="$color"/><text x="32" y="43" font-size="30" text-anchor="middle">$emoji</text></svg>"""
}
