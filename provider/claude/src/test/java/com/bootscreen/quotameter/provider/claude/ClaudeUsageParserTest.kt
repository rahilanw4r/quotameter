package com.bootscreen.quotameter.provider.claude

import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.WindowKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClaudeUsageParserTest {
    @Test fun parsesSessionWeeklyAndModelScopedLimits() {
        val payload = """
            {"limits":[
              {"kind":"session","percent":12.5,"resets_at":"2026-12-11T15:00:00Z"},
              {"kind":"weekly_all","percent":35,"resets_at":"2026-12-17T00:00:00Z"},
              {"kind":"weekly_scoped","percent":8,"resets_at":"2026-12-17T00:00:00Z","scope":{"model":{"display_name":"Opus"}}}
            ]}
        """.trimIndent()
        val windows = ClaudeUsageParser.parse("account", "snapshot", payload)
        assertEquals(3, windows.size)
        assertEquals(WindowKind.SESSION_5H, windows[0].kind)
        assertEquals(12, windows[0].usedPercent)
        assertEquals(DataState.LIVE, windows[0].dataState)
        assertEquals("Opus", windows[2].modelGroup)
    }

    @Test fun fallsBackToLegacyFieldsWhenLimitsAreAbsent() {
        val payload = """{"five_hour":{"utilization":44.2,"resets_at":"2026-12-11T15:00:00Z"},"seven_day":{"utilization":20}}"""
        val windows = ClaudeUsageParser.parse("a", "s", payload)
        assertEquals(2, windows.size)
        assertEquals(WindowKind.SESSION_5H, windows[0].kind)
        assertNull(windows[1].resetAtEpochSeconds)
    }

    @Test fun rejectsMalformedAndOutOfRangePercentages() {
        assertEquals(0, ClaudeUsageParser.parse("a", "s", """{"limits":[{"kind":"session","percent":140}]}""").size)
        assertEquals(0, ClaudeUsageParser.parse("a", "s", "not-json").size)
    }
}
