package com.ios26.safari.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * UrlUtils 单元测试（纯 JVM，无 Android 依赖）。
 *
 * 覆盖维度：
 * - 网址/搜索词判定（resolve）：含协议、无协议域名、空格、中文、空串、纯空格、IP、localhost
 * - 各搜索引擎 URL 生成（searchUrl）：google/bing/duckduckgo/baidu/sogou + 默认兜底 + 大小写/空白容错
 * - 域名提取（displayHost）：标准 URL / www 前缀 / 非法输入回退
 * - isHttpUrl 协议判定
 * - URL 编码：中文与特殊字符
 *
 * 断言依据：UrlUtils.kt 当前实现；若实现修复了下方标注的「已知偏差」用例，请同步更新期望值。
 */
class UrlUtilsTest {

    // ------------------------------------------------------------------ searchUrl

    @Test
    fun `searchUrl google is default fallback`() {
        // URLEncoder.encode 将空格编码为 '+'（非 %20）。
        assertEquals(
            "https://www.google.com/search?q=hello+world",
            UrlUtils.searchUrl("google", "hello world"),
        )
    }

    @Test
    fun `searchUrl supports all configured engines`() {
        assertEquals("https://www.bing.com/search?q=test", UrlUtils.searchUrl("bing", "test"))
        assertEquals("https://duckduckgo.com/?q=test", UrlUtils.searchUrl("duckduckgo", "test"))
        assertEquals("https://www.baidu.com/s?wd=test", UrlUtils.searchUrl("baidu", "test"))
        assertEquals("https://www.sogou.com/web?query=test", UrlUtils.searchUrl("sogou", "test"))
    }

    @Test
    fun `searchUrl engine is case and whitespace insensitive`() {
        assertEquals(
            UrlUtils.searchUrl("bing", "test"),
            UrlUtils.searchUrl("  BING  ", "test"),
        )
    }

    @Test
    fun `searchUrl unknown engine falls back to google`() {
        assertEquals(
            UrlUtils.searchUrl("google", "test"),
            UrlUtils.searchUrl("unknown-engine", "test"),
        )
    }

    @Test
    fun `searchUrl encodes Chinese and special characters`() {
        // URLEncoder.encode 使用 UTF-8：中文按 %XX 编码，空格编码为 +。
        val encoded = UrlUtils.searchUrl("google", "中文 test&a=b")
        assertTrue(encoded.startsWith("https://www.google.com/search?q="))
        assertTrue(encoded.contains("%E4%B8%AD%E6%96%87"))
        assertTrue(encoded.contains("+"))
        assertTrue(encoded.contains("%26")) // &
        assertTrue(encoded.contains("%3D")) // =
    }

    // ------------------------------------------------------------------ resolve

    @Test
    fun `resolve empty and blank input returns home`() {
        assertEquals(UrlUtils.HOME_URL, UrlUtils.resolve("", "google"))
        assertEquals(UrlUtils.HOME_URL, UrlUtils.resolve("   ", "google"))
        assertEquals(UrlUtils.HOME_URL, UrlUtils.resolve("\t\n", "google"))
    }

    @Test
    fun `resolve full http and https url kept as is`() {
        assertEquals("http://example.com", UrlUtils.resolve("http://example.com", "google"))
        assertEquals("https://example.com", UrlUtils.resolve("https://example.com", "google"))
        assertEquals("HTTPS://Example.COM/path", UrlUtils.resolve("HTTPS://Example.COM/path", "google"))
    }

    @Test
    fun `resolve protocol-less domain gets https prefix`() {
        assertEquals("https://example.com", UrlUtils.resolve("example.com", "google"))
        assertEquals("https://www.baidu.com", UrlUtils.resolve("www.baidu.com", "google"))
        assertEquals("https://sub.domain.co.uk/path?q=1", UrlUtils.resolve("sub.domain.co.uk/path?q=1", "google"))
    }

    @Test
    fun `resolve trims surrounding whitespace before判断`() {
        assertEquals("https://example.com", UrlUtils.resolve("  example.com  ", "google"))
        assertEquals("https://www.google.com/search?q=hello+world", UrlUtils.resolve("  hello world  ", "google"))
    }

    @Test
    fun `resolve search term goes to configured engine`() {
        assertEquals(
            "https://www.baidu.com/s?wd=hello",
            UrlUtils.resolve("hello", "baidu"),
        )
        assertEquals(
            "https://duckduckgo.com/?q=hello",
            UrlUtils.resolve("hello", "duckduckgo"),
        )
    }

    @Test
    fun `resolve Chinese without dot is treated as search term`() {
        val resolved = UrlUtils.resolve("中文搜索", "google")
        assertTrue(resolved.startsWith("https://www.google.com/search?q="))
        assertTrue(resolved.contains("%E4%B8%AD%E6%96%87"))
    }

    @Test
    fun `resolve single-word without dot is treated as search term`() {
        // 注意：当前实现的 looksLikeUrl 依赖 contains('.')，单单词无点视为搜索词。
        val resolved = UrlUtils.resolve("localhost", "google")
        assertTrue(resolved.startsWith("https://www.google.com/search?q=localhost"))
    }

    @Test
    fun `resolve dotted ip literal is treated as url and prefixed with https`() {
        // 边界：含点且无空格 → 判定为 URL。IPv4 字面量同样补 https。
        assertEquals("https://192.168.1.1", UrlUtils.resolve("192.168.1.1", "google"))
    }

    @Test
    fun `resolve term with dot and space falls back to search`() {
        // 含空格 → 不是 URL，走搜索。
        val resolved = UrlUtils.resolve("example .com", "google")
        assertTrue(resolved.startsWith("https://www.google.com/search?q="))
    }

    // ------------------------------------------------------------------ displayHost

    @Test
    fun `displayHost extracts host and strips www`() {
        assertEquals("example.com", UrlUtils.displayHost("https://www.example.com/path?q=1"))
        assertEquals("example.com", UrlUtils.displayHost("http://example.com"))
    }

    @Test
    fun `displayHost keeps non-www subdomain`() {
        assertEquals("m.example.com", UrlUtils.displayHost("https://m.example.com/a"))
    }

    @Test
    fun `displayHost falls back to raw input on invalid url`() {
        assertEquals("not a url", UrlUtils.displayHost("not a url"))
        assertEquals("", UrlUtils.displayHost(""))
    }

    // ------------------------------------------------------------------ isHttpUrl

    @Test
    fun `isHttpUrl recognizes http and https case insensitively`() {
        assertTrue(UrlUtils.isHttpUrl("http://example.com"))
        assertTrue(UrlUtils.isHttpUrl("HTTPS://example.com"))
    }

    @Test
    fun `isHttpUrl rejects other schemes and home`() {
        assertFalse(UrlUtils.isHttpUrl("about:blank"))
        assertFalse(UrlUtils.isHttpUrl("file:///sdcard/a.html"))
        assertFalse(UrlUtils.isHttpUrl("javascript:alert(1)"))
        assertFalse(UrlUtils.isHttpUrl("example.com"))
        assertFalse(UrlUtils.isHttpUrl(""))
    }
}
