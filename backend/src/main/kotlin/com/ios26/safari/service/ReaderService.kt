package com.ios26.safari.service

import com.ios26.safari.config.ReaderConfig
import com.ios26.safari.data.remote.dto.ReaderBlock
import com.ios26.safari.data.remote.dto.ReaderExtractRequest
import com.ios26.safari.data.remote.dto.ReaderExtractResponse
import com.ios26.safari.plugins.ApiException
import com.ios26.safari.plugins.unprocessable
import com.ios26.safari.plugins.upstreamFailed
import com.ios26.safari.plugins.validation
import com.ios26.safari.util.nowIso
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.safety.Cleaner
import org.jsoup.safety.Safelist
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * 阅读器内容提取（契约 §6.3）。
 * 基于 OkHttp（安全抓取）+ Jsoup（简化 Readability）实现，不依赖第三方 Readability 服务。
 *
 * 生产替换点：
 *  - 内存 cache → Redis（key = URL 规范化哈希，TTL = config.reader.cacheTtlSeconds）
 *  - 简化正文打分 → jsoup-readability 或 Mozilla Readability 的 Kotlin 移植
 */
class ReaderService(private val config: ReaderConfig) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .dns(SafeDns())
        .connectTimeout(config.connectTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
        .readTimeout(config.readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
        .callTimeout(config.callTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
        .followRedirects(false)       // 重定向逐跳手动校验
        .followSslRedirects(false)
        .build()

    private val fetchPermits = Semaphore(config.maxConcurrentFetches.coerceAtLeast(1))
    private val cache = ConcurrentHashMap<String, CacheEntry>()

    fun extract(request: ReaderExtractRequest): ReaderExtractResponse {
        val normalized = normalizeUrl(request.url)
        SsrfGuard.validateUrl(normalized)

        val cacheKey = sha256(normalized)
        val cached = cache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.atMillis <= config.cacheTtlSeconds * 1000) {
            return cached.value.copy(cached = true)
        }

        fetchPermits.acquire()
        try {
            var currentUrl = normalized
            var finalUrl = normalized
            var fetchedHtml: String? = null

            for (hop in 0..config.maxRedirects) {
                SsrfGuard.validateUrl(currentUrl)   // 每一跳都重新校验（含 DNS）

                val httpRequest = Request.Builder()
                    .url(currentUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Language", request.preferredLanguage?.ifBlank { DEFAULT_LANGUAGE } ?: DEFAULT_LANGUAGE)
                    .build()

                val response = client.newCall(httpRequest).execute()
                response.use { resp ->
                    when (val code = resp.code) {
                        in 200..299 -> {
                            val body = resp.body ?: throw upstreamFailed("源站响应体为空")
                            if (body.contentLength() > config.maxResponseBytes) {
                                throw upstreamFailed("源站响应体超过 ${config.maxResponseBytes} 字节上限")
                            }
                            val bytes = body.bytes()
                            if (bytes.size > config.maxResponseBytes) {
                                throw upstreamFailed("源站响应体超过 ${config.maxResponseBytes} 字节上限")
                            }
                            val charset = body.contentType()?.charset() ?: StandardCharsets.UTF_8
                            fetchedHtml = String(bytes, charset)
                            finalUrl = resp.request.url.toString()
                        }
                        in 300..399 -> {
                            if (hop == config.maxRedirects) {
                                throw validation("重定向次数超过上限", mapOf("reason" to "too_many_redirects"))
                            }
                            val location = resp.header("Location")
                                ?: throw upstreamFailed("重定向响应缺少 Location")
                            currentUrl = resolveUrl(currentUrl, location)
                        }
                        else -> throw upstreamFailed("源站返回 HTTP $code")
                    }
                }
                if (fetchedHtml != null) break
            }

            val html = fetchedHtml ?: throw upstreamFailed("未能获取源站正文")
            val result = buildResponse(request, html, finalUrl)
            cache[cacheKey] = CacheEntry(result, System.currentTimeMillis())
            return result
        } catch (e: ApiException) {
            throw e
        } catch (e: SsrfBlockedException) {
            throw validation("目标地址不被允许", mapOf("reason" to "forbidden_ip"))
        } catch (e: IOException) {
            throw upstreamFailed("抓取源站失败：${e.message}", e)
        } finally {
            fetchPermits.release()
        }
    }

    /** 规范化 URL：小写 scheme/host、去 fragment、去默认端口，作为缓存与校验基准 */
    private fun normalizeUrl(raw: String): String {
        val uri = try {
            URI(raw.trim())
        } catch (_: URISyntaxException) {
            throw validation("url 格式非法", mapOf("reason" to "malformed_url"))
        }
        val scheme = (uri.scheme ?: throw validation("url 缺少协议", mapOf("reason" to "missing_scheme"))).lowercase()
        if (scheme != "http" && scheme != "https") {
            throw validation("仅允许 http/https 协议", mapOf("reason" to "invalid_scheme"))
        }
        val host = (uri.host ?: throw validation("url 缺少主机名", mapOf("reason" to "missing_host"))).lowercase()
        val authority = if (uri.port == -1) host else "$host:${uri.port}"
        val path = uri.rawPath.ifBlank { "/" }
        val query = uri.rawQuery?.let { "?$it" } ?: ""
        return "$scheme://$authority$path$query"
    }

    private fun resolveUrl(base: String, location: String): String =
        try {
            URI(base).resolve(location).toString()
        } catch (_: URISyntaxException) {
            throw validation("重定向地址非法", mapOf("reason" to "invalid_redirect"))
        }

    private fun buildResponse(request: ReaderExtractRequest, html: String, finalUrl: String): ReaderExtractResponse {
        val doc = Jsoup.parse(html, finalUrl)

        val title = metaContent(doc, "meta[property=og:title]", "meta[name=twitter:title]")
            ?: doc.selectFirst("title")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: "无标题"
        val byline = metaContent(doc, "meta[name=author]", "meta[property=article:author]", ".author", "[rel=author]")
        val excerpt = metaContent(doc, "meta[property=og:description]", "meta[name=description]")
        val siteName = metaContent(doc, "meta[property=og:site_name]")
        val publishedAt = metaContent(doc, "meta[property=article:published_time]", "meta[name=date]", "time[datetime]")
        val language = doc.selectFirst("html")?.attr("lang")?.takeIf { it.isNotBlank() }
            ?: metaContent(doc, "meta[http-equiv=content-language]")

        val root = selectContentRoot(doc)
            ?: throw unprocessable("页面无可提取正文", mapOf("reason" to "no_readable_content"))

        val blocks = buildBlocks(root, request.includeImages)
        val cleanHtml = sanitizeHtml(root.html(), finalUrl)
        val excerptValue = excerpt ?: blocks.firstOrNull { it.type == "paragraph" }?.text?.take(160)
        val charCount = blocks.sumOf { it.text?.length ?: 0 }
        val readingTime = maxOf(1, ceil(charCount / 400.0).toInt())

        return ReaderExtractResponse(
            url = request.url,
            finalUrl = finalUrl,
            title = title,
            byline = byline,
            excerpt = excerptValue,
            siteName = siteName,
            language = language,
            publishedAt = publishedAt,
            readingTimeMinutes = readingTime,
            contentHtml = cleanHtml,
            blocks = blocks,
            extractedAt = nowIso(),
            cached = false,
        )
    }

    private fun metaContent(doc: Document, vararg selectors: String): String? {
        for (selector in selectors) {
            val element = doc.selectFirst(selector) ?: continue
            val value = if (element.tagName() == "meta") element.attr("content") else element.text()
            if (value.isNotBlank()) return value.trim()
        }
        return null
    }

    /** 简化 Readability：按候选选择器取正文，文本最长者胜出；再退回 body */
    private fun selectContentRoot(doc: Document): Element? {
        val selectors = listOf(
            "article", "[role=main]", "main", ".post-content", ".article-content",
            ".article-body", ".entry-content", "#content", ".content",
        )
        val candidates = selectors.mapNotNull { doc.selectFirst(it) }
            .filter { it.text().length >= MIN_TEXT_LENGTH }
        val best = candidates.maxByOrNull { it.text().length }
        if (best != null) {
            best.removeNoise()
            if (best.text().length >= MIN_TEXT_LENGTH) return best
        }
        val body = doc.body()
        body.removeNoise()
        return if (body.text().length >= MIN_TEXT_LENGTH) body else null
    }

    private fun Element.removeNoise() {
        select("script, style, noscript, iframe, object, embed, form, button, nav, footer, header, aside, svg, [aria-hidden=true]")
            .remove()
        select("div, section, span").filter { element ->
            val marker = "${element.className()} ${element.id()}".lowercase()
            NOISE_MARKERS.any { marker.contains(it) }
        }.forEach { it.remove() }
    }

    /** 按契约 §6.3 的 type/字段约定产出结构化块 */
    private fun buildBlocks(root: Element, includeImages: Boolean): List<ReaderBlock> {
        val blocks = mutableListOf<ReaderBlock>()

        fun addText(text: String?, type: String = "paragraph", level: Int? = null) {
            val value = text?.trim()?.takeIf { it.isNotBlank() } ?: return
            if (blocks.size < MAX_BLOCKS) blocks.add(ReaderBlock(type = type, text = value, level = level))
        }

        fun walk(element: Element) {
            for (child in element.children()) {
                if (blocks.size >= MAX_BLOCKS) break
                when (child.tagName().lowercase()) {
                    "p" -> addText(child.text())
                    "h1", "h2", "h3", "h4", "h5", "h6" ->
                        addText(child.text(), "heading", child.tagName().lastOrNull()?.digitToIntOrNull())
                    "blockquote" -> addText(child.text(), "quote")
                    "pre", "code" -> addText(child.text(), "code")
                    "ul", "ol" -> {
                        val items = child.children()
                            .filter { it.tagName() == "li" }
                            .map { it.text().trim() }
                            .filter { it.isNotBlank() }
                            .take(MAX_LIST_ITEMS)
                        if (items.isNotEmpty()) {
                            blocks.add(ReaderBlock(type = "list", ordered = child.tagName() == "ol", items = items))
                        }
                    }
                    "img" -> if (includeImages) {
                        val src = child.absUrl("src").ifBlank { child.attr("src") }
                        if (src.isNotBlank()) {
                            blocks.add(ReaderBlock(type = "image", src = src, alt = child.attr("alt").ifBlank { null }))
                        }
                    }
                    "hr" -> blocks.add(ReaderBlock(type = "divider"))
                    "figure", "div", "section", "article" -> walk(child)
                }
            }
        }

        walk(root)
        if (blocks.isEmpty()) addText(root.text())
        return blocks
    }

    /** 契约 §8.2：白名单清洗 + 相对 URL 绝对化 */
    private fun sanitizeHtml(dirty: String, baseUrl: String): String {
        val safelist = Safelist.basic()
            .addTags("h1", "h2", "h3", "h4", "h5", "h6", "hr", "article", "section", "figure", "figcaption", "pre", "img")
            .addAttributes("a", "target", "rel")
            .addAttributes("img", "src", "alt", "title", "loading")
            .addProtocols("a", "href", "http", "https", "mailto")
            .addProtocols("img", "src", "http", "https")

        val dirtyDoc = Jsoup.parseBodyFragment(dirty, baseUrl)
        val cleanDoc = Cleaner(safelist).clean(dirtyDoc)
        cleanDoc.select("[src], [href]").forEach { element ->
            val attribute = if (element.hasAttr("src")) "src" else "href"
            val absolute = element.absUrl(attribute)
            if (absolute.isNotBlank()) element.attr(attribute, absolute)
        }
        return cleanDoc.body().html()
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private data class CacheEntry(val value: ReaderExtractResponse, val atMillis: Long)

    private companion object {
        const val USER_AGENT = "iOS26SafariReader/1.0 (+Android; self-hosted)"
        const val DEFAULT_LANGUAGE = "zh-CN,zh;q=0.9,en;q=0.8"
        const val MIN_TEXT_LENGTH = 80
        const val MAX_BLOCKS = 500
        const val MAX_LIST_ITEMS = 100

        val NOISE_MARKERS = listOf(
            "advert", "adsense", "adslot", "advertisement", "banner", "sidebar",
            "comment", "related", "recommend", "newsletter", "popup", "modal",
            "cookie", "share", "social", "breadcrumb", "promo", "sponsored",
            "hidden", "sr-only",
        )
    }
}
