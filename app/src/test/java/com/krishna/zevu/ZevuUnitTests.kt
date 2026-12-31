package com.krishna.zevu

import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandThemePreset
import com.krishna.zevu.core.LockscreenPrivacyMode
import com.krishna.zevu.core.PerformanceProfile
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.integrations.SpecialDaysEngine
import com.krishna.zevu.integrations.SpecialDayKind
import com.krishna.zevu.motion.SpringValue
import com.krishna.zevu.payments.UpiPayment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZevuUnitTests {

    @Test
    fun upiUri_matchesExactSpecification_forAllPresets() {
        for (amt in UpiPayment.PRESET_AMOUNTS) {
            val res = UpiPayment.buildUri(amt.toString())
            assertTrue("Expected success for ₹$amt", res is RustBridge.UpiResult.Success)
            val uri = (res as RustBridge.UpiResult.Success).value
            assertEquals("upi://pay?pa=9389091301@fam&pn=Krishna&am=$amt&cu=INR&tn=Support%20ZEVU", uri)
        }
    }

    @Test
    fun upiValidation_rejectsInvalidCustomAmounts() {
        val invalid = listOf("", "0", "-50", "abc", "12.345", "100001", "50..2", "+25")
        for (raw in invalid) {
            assertTrue("Expected rejection for '$raw'", UpiPayment.validateAmount(raw) is RustBridge.UpiResult.Error)
        }
    }

    @Test
    fun upiValidation_acceptsValidDecimalAndRupeePrefix() {
        assertEquals(RustBridge.UpiResult.Success("75.50"), UpiPayment.validateAmount("75.5"))
        assertEquals(RustBridge.UpiResult.Success("100"), UpiPayment.validateAmount("₹100"))
    }

    @Test
    fun springValue_convergesAndSettlesWithoutNaN() {
        val s = SpringValue(0f)
        s.retarget(100f)
        val profile = SpringValue.profileFor(EventType.MEDIA, expanding = true, IslandConfig())
        repeat(180) {
            s.step(profile.stiffness, profile.dampingRatio, 1f / 90f, 0.05f)
        }
        assertTrue(s.value.isFinite())
        assertEquals(100f, s.value, 0.5f)
        assertTrue(s.isSettled)
    }

    @Test
    fun durationFormatting_matchesTabularSpec() {
        assertEquals("00:00", RustBridge.formatDuration(0))
        assertEquals("01:05", RustBridge.formatDuration(65_000))
        assertEquals("01:01:01", RustBridge.formatDuration(3_661_000))
        assertEquals("00:00", RustBridge.formatDuration(-100))
    }

    @Test
    fun specialDays_identifiesIndianHolidaysAndReturnsNullOnOrdinaryDay() {
        val republic = SpecialDaysEngine.forDate(2026, 1, 26)
        assertNotNull(republic)
        assertEquals(SpecialDayKind.PUBLIC_HOLIDAY, republic!!.kind)

        val diwali2026 = SpecialDaysEngine.forDate(2026, 11, 8)
        assertNotNull(diwali2026)
        assertEquals("Happy Diwali", diwali2026!!.title)

        val xmas = SpecialDaysEngine.forDate(2026, 12, 25)
        assertNotNull(xmas)
        assertEquals("Christmas Day", xmas!!.title)

        assertNull(SpecialDaysEngine.forDate(2026, 7, 17))
    }

    @Test
    fun configDefaults_respectTargetSpecifications() {
        val cfg = IslandConfig()
        assertTrue(cfg.expandedHeightRatio in 0.25f..0.35f)
        assertEquals(PerformanceProfile.ULTRA_SMOOTH, cfg.performanceProfile)
        assertEquals(IslandThemePreset.ORIGINAL_ZEVU.id, cfg.themePresetId)
        assertEquals(LockscreenPrivacyMode.SENDER_ONLY, cfg.lockscreenPrivacyMode)
        assertTrue(cfg.lockscreenEnabled)
        assertTrue(cfg.showSecondsInClock)
        assertTrue(cfg.specialDaysEnabled)
        assertFalse(cfg.weatherEnabled) // opt-in privacy by default
        assertFalse(cfg.privacyMode)
        assertFalse(cfg.hideSensitiveContent) // never redact authorized WhatsApp/IG/Telegram/SMS previews by default
        assertFalse(cfg.hideSenders)
    }
}
