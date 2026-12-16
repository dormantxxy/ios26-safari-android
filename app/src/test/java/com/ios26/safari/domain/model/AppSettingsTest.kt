package com.ios26.safari.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * AppSettings 是纯数据模型，测试重点为「默认值契约」——它是全 App 降级的基线。
 * 这些默认值被 SettingsRepositoryImpl、SettingsViewModel、MainActivity 等多处引用，
 * 一旦漂移会导致设置页选中态与启动行为不一致（见 QA_FINDINGS M-01）。
 */
class AppSettingsTest {

    @Test
    fun `default settings use documented values`() {
        val s = AppSettings()
        assertEquals("COMPACT", s.addressBarLayout)
        assertEquals("GOOGLE", s.searchEngine)
        assertEquals("SYSTEM", s.theme)
        assertEquals("", s.backendUrl)
        assertEquals(true, s.localOnly)
    }

    @Test
    fun `companion constants match default values`() {
        assertEquals(AppSettings.LAYOUT_COMPACT, AppSettings().addressBarLayout)
        assertEquals(AppSettings.THEME_SYSTEM, AppSettings().theme)
    }

    @Test
    fun `layout constants are distinct and uppercase`() {
        assertEquals("COMPACT", AppSettings.LAYOUT_COMPACT)
        assertEquals("TOP", AppSettings.LAYOUT_TOP)
        assertEquals("BOTTOM", AppSettings.LAYOUT_BOTTOM)
    }

    @Test
    fun `theme constants are distinct and uppercase`() {
        assertEquals("SYSTEM", AppSettings.THEME_SYSTEM)
        assertEquals("LIGHT", AppSettings.THEME_LIGHT)
        assertEquals("DARK", AppSettings.THEME_DARK)
    }

    @Test
    fun `default backend url points to contract placeholder`() {
        assertEquals("https://safari-api.example.com/v1", AppSettings.DEFAULT_BACKEND_URL)
    }

    @Test
    fun `copy preserves immutability of original`() {
        val original = AppSettings()
        val changed = original.copy(theme = "DARK", localOnly = false)
        assertEquals("SYSTEM", original.theme)
        assertTrueLocalOnly(original)
        assertEquals("DARK", changed.theme)
        assertFalse(changed.localOnly)
    }

    private fun assertTrueLocalOnly(s: AppSettings) {
        org.junit.Assert.assertTrue(s.localOnly)
    }
}
