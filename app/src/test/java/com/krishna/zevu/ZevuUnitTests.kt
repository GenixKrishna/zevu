package com.krishna.zevu

import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandThemePreset
import com.krishna.zevu.core.PerformanceProfile
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.motion.SpringValue
import com.krishna.zevu.payments.UpiPayment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZevuUnitTests {

    @Test
    fun upiUri_matchesExactSpecification_forAllPresets() {
        for (amt in UpiPayment.PRESET_AMOUNTS) {
            val res = UpiPayment.buildUri(amt.toString())
            assertTrue("Expected success for ₹$amt", res is RustBridge.UpiResult.Success)
            val uri = (res as RustBridge.UpiResult.Success).value
            assertEquals(
                "upi://pay?pa=9389091301@fam&pn=Krishna&am=$amt&cu=INR&tn=Support%20ZEVU",
                uri
            )
        }
    }

    @Test
    fun upiValidation_rejectsInvalidCustomAmounts() {
        val invalid = listOf("", "0", "-50", "abc", "12.345", "100001", "50..2", "+25")
        for (raw in invalid) {
            val res = UpiPayment.validateAmount(raw)
            assertTrue("Expected rejection for '$raw'", res is RustBridge.UpiResult.Error)
        }
    }

    @Test
    fun upiValidation_acceptsValidDecimalAndRupeePrefix() {
        val dec = UpiPayment.validateAmount("75.5")
        assertEquals(RustBridge.UpiResult.Success("75.50"), dec)
        val prefix = UpiPayment.validateAmount("₹100")
        assertEquals(RustBridge.UpiResult.Success("100"), prefix)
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
    fun configDefaults_respectTargetSpecifications() {
        val cfg = IslandConfig()
        assertTrue(cfg.expandedHeightRatio in 0.25f..0.35f)
        assertEquals(PerformanceProfile.ULTRA_SMOOTH, cfg.performanceProfile)
        assertEquals(IslandThemePreset.ORIGINAL_ZEVU.id, cfg.themePresetId)
        assertFalse(cfg.privacyMode)
    }
}
