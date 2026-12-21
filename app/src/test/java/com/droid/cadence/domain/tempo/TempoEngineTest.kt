package com.droid.cadence.domain.tempo

import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.TempoMatchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TempoEngineTest {

    @Test
    fun calculate_directSpeedUp_scalesTo170Bpm() {
        val settings = CadenceSettings(targetBpm = 170, smartHarmonicMatch = true)
        val result = TempoEngine.calculate(
            originalBpm = 140.0,
            durationSeconds = 210,
            settings = settings
        )

        assertEquals(TempoMatchMode.DIRECT, result.matchMode)
        assertEquals(170f / 140f, result.playbackRate, 0.002f)
        assertEquals(170.0, result.effectiveBpm, 0.5)
        assertFalse(result.wasClamped)
        assertEquals(21, result.percentDelta)
        assertEquals(173, result.adjustedDurationSeconds)
    }

    @Test
    fun calculate_smartHalfTime_matches85BpmAt1xFor170Target() {
        val settings = CadenceSettings(targetBpm = 170, smartHarmonicMatch = true)
        val result = TempoEngine.calculate(
            originalBpm = 85.0,
            durationSeconds = 200,
            settings = settings
        )

        assertEquals(TempoMatchMode.HALF_TIME, result.matchMode)
        assertEquals(1.0f, result.playbackRate, 0.002f)
        assertEquals(170.0, result.effectiveBpm, 0.5)
        assertFalse(result.wasClamped)
        assertEquals(0, result.percentDelta)
        assertEquals(200, result.adjustedDurationSeconds)
    }

    @Test
    fun calculate_smartHalfTime_speedsUp78BpmTo85EffectiveFor170Target() {
        val settings = CadenceSettings(targetBpm = 170, smartHarmonicMatch = true)
        val result = TempoEngine.calculate(
            originalBpm = 78.0,
            durationSeconds = 180,
            settings = settings
        )

        assertEquals(TempoMatchMode.HALF_TIME, result.matchMode)
        assertEquals(85f / 78f, result.playbackRate, 0.003f)
        assertEquals(170.0, result.effectiveBpm, 0.5)
        assertFalse(result.wasClamped)
    }

    @Test
    fun calculate_strictDirectMode_scales85BpmDirectlyAndClamps() {
        val settings = CadenceSettings(
            targetBpm = 170,
            smartHarmonicMatch = false,
            minSpeed = 0.50f,
            maxSpeed = 2.00f
        )
        val result = TempoEngine.calculate(
            originalBpm = 85.0,
            durationSeconds = 200,
            settings = settings
        )

        assertEquals(TempoMatchMode.DIRECT, result.matchMode)
        assertEquals(2.0f, result.playbackRate, 0.002f)
        assertEquals(170.0, result.effectiveBpm, 0.5)
        assertFalse(result.wasClamped)
        assertEquals(100, result.adjustedDurationSeconds)
    }

    @Test
    fun calculate_clampsExtremeSpeedUp() {
        val settings = CadenceSettings(
            targetBpm = 200,
            smartHarmonicMatch = false,
            minSpeed = 0.70f,
            maxSpeed = 1.60f
        )
        val result = TempoEngine.calculate(
            originalBpm = 100.0,
            durationSeconds = 160,
            settings = settings
        )

        assertEquals(1.60f, result.playbackRate, 0.001f)
        assertTrue(result.wasClamped)
        assertEquals(160.0, result.effectiveBpm, 0.5)
    }

    @Test
    fun defaultSettings_maxSpeedIs175() {
        assertEquals(1.75f, CadenceSettings().maxSpeed, 0.001f)
    }

    @Test
    fun calculate_unknownBpm_returnsUnsetNeutralRate() {
        val settings = CadenceSettings(targetBpm = 170)
        val result = TempoEngine.calculate(
            originalBpm = null,
            durationSeconds = 240,
            settings = settings
        )

        assertEquals(TempoMatchMode.UNSET, result.matchMode)
        assertEquals(1.0f, result.playbackRate, 0.001f)
        assertEquals(240, result.adjustedDurationSeconds)
    }

    @Test
    fun tapTempoCalculator_computesAccurateBpmAndResetsOnLongPause() {
        val calc = TapTempoCalculator()
        assertNull(calc.recordTap(1000L))
        // 500ms interval = 120 BPM
        assertEquals(120.0, calc.recordTap(1500L)!!, 0.5)
        assertEquals(120.0, calc.recordTap(2000L)!!, 0.5)
        // 4 second gap resets sequence
        assertNull(calc.recordTap(6000L))
        // 353ms interval ~= 170 BPM
        assertEquals(170.0, calc.recordTap(6353L)!!, 1.0)
    }
}
