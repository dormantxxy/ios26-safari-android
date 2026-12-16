package com.ios26.safari.ui.find

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FindInPageUtils 单元测试（纯 JVM）。
 *
 * 该类产出的是注入 WebView 的 JS 片段，无法在 JVM 中执行 JS，故测试聚焦「字符串生成」正确性：
 * - JS 字符串转义（反斜杠 / 双引号 / 单引号 / 换行 / 回车）—— 防注入断裂
 * - 关键字参与匹配的方式（小写 needle）
 * - 索引占位符 __INDEX__ 的替换（含负数/大数）
 * - clearScript 是否包含还原逻辑
 *
 * 安全断言：查询词中的引号/反斜杠必须被转义，否则会破坏 `var q = "..."`，属于注入风险。
 */
class FindInPageUtilsTest {

    @Test
    fun `highlightScript embeds escaped query into var q`() {
        val script = FindInPageUtils.highlightScript("hello")
        assertTrue(script.contains("var q = \"hello\";"))
    }

    @Test
    fun `highlightScript escapes double quote`() {
        val script = FindInPageUtils.highlightScript("a\"b")
        assertTrue("双引号必须转义", script.contains("var q = \"a\\\"b\";"))
        assertFalse("未转义的双引号会破坏 JS 字符串", script.contains("var q = \"a\"b\";"))
    }

    @Test
    fun `highlightScript escapes backslash`() {
        val script = FindInPageUtils.highlightScript("a\\b")
        assertTrue("反斜杠必须转义", script.contains("var q = \"a\\\\b\";"))
    }

    @Test
    fun `highlightScript escapes single quote`() {
        // 单引号在双引号字符串中非必需，但实现做了转义，验证其存在。
        val script = FindInPageUtils.highlightScript("it's")
        assertTrue(script.contains("it\\'s"))
    }

    @Test
    fun `highlightScript escapes newline and carriage return`() {
        val script = FindInPageUtils.highlightScript("a\nb\rc")
        assertTrue("换行必须转义", script.contains("a\\nb"))
        assertTrue("回车必须转义", script.contains("b\\rc"))
        assertFalse(script.contains("a\nb"))
    }

    @Test
    fun `highlightScript uses lowercased needle for case-insensitive match`() {
        val script = FindInPageUtils.highlightScript("Hello")
        assertTrue(script.contains("var needle = q.toLowerCase();"))
        assertTrue(script.contains("var lower = text.toLowerCase();"))
    }

    @Test
    fun `highlightScript contains mark and restore infrastructure`() {
        val script = FindInPageUtils.highlightScript("x")
        assertTrue(script.contains("__safariFind"))
        assertTrue(script.contains("createTreeWalker"))
        assertTrue(script.contains("createElement('mark')"))
        assertTrue(script.contains("scrollIntoView"))
        assertTrue(script.contains("return String(window.__safariFind.marks.length);"))
    }

    @Test
    fun `empty query still produces valid script returning zero`() {
        val script = FindInPageUtils.highlightScript("")
        assertTrue(script.contains("if (!q) return \"0\";"))
    }

    @Test
    fun `clearScript restores text nodes and returns zero`() {
        val script = FindInPageUtils.clearScript()
        assertTrue(script.contains("replaceChild(document.createTextNode(m.textContent), m)"))
        assertTrue(script.contains("window.__safariFind.marks = [];"))
        assertTrue(script.contains("return '0';"))
    }

    @Test
    fun `scrollToScript replaces index placeholder with given index`() {
        val script = FindInPageUtils.scrollToScript(7)
        assertFalse("占位符必须被替换", script.contains("__INDEX__"))
        assertTrue(script.contains("((7) % marks.length + marks.length) % marks.length"))
    }

    @Test
    fun `scrollToScript handles negative index with modulo normalization`() {
        val script = FindInPageUtils.scrollToScript(-1)
        assertTrue(script.contains("((-1) % marks.length + marks.length) % marks.length"))
    }

    @Test
    fun `scrollToScript is no-op when no marks`() {
        val script = FindInPageUtils.scrollToScript(0)
        assertTrue(script.contains("if (!window.__safariFind || !window.__safariFind.marks.length) return;"))
    }

    @Test
    fun `injected query cannot break out of double quoted string`() {
        // 组合攻击载荷：引号 + 分号 + 脚本片段，转义后不应出现可执行语句。
        val payload = "\";alert(1);//"
        val script = FindInPageUtils.highlightScript(payload)
        // payload 的首个双引号被转义为 \"，整体仍完整包在 var q = "..." 内。
        assertTrue("引号须转义且完整包在字符串内", script.contains("var q = \"\\\";alert(1);//\";"))
        assertFalse("不得出现未转义的 payload 原文", script.contains("var q = \"\";alert(1);//"))
        assertTrue("alert 部分应作为字符串内容被转义保留", script.contains("alert(1);"))
    }
}
