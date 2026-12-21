package com.droid.cadence.domain.tempo

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioBpmAnalyzerTest {

    @Test
    fun estimateBpmFromPcm_detects128BpmPulseWithin2Bpm() {
        val sampleRate = 22050
        val pcm = CalibrationWavGenerator.generateDrumLoopPcm(
            bpm = 128.0,
            durationSeconds = 12,
            sampleRate = sampleRate
        )
        val estimated = AudioBpmAnalyzer.estimateBpmFromPcm(pcm, sampleRate)
        assertNotNull("Expected non-null BPM estimate", estimated)
        assertTrue("Expected ~128 BPM, got $estimated", estimated!! in 126.0..130.0)
    }

    @Test
    fun estimateBpmFromPcm_detects145BpmPulseWithin2Bpm() {
        val sampleRate = 22050
        val pcm = CalibrationWavGenerator.generateDrumLoopPcm(
            bpm = 145.0,
            durationSeconds = 12,
            sampleRate = sampleRate
        )
        val estimated = AudioBpmAnalyzer.estimateBpmFromPcm(pcm, sampleRate)
        assertNotNull("Expected non-null BPM estimate", estimated)
        assertTrue("Expected ~145 BPM, got $estimated", estimated!! in 143.0..147.0)
    }

    @Test
    fun estimateBpmFromPcm_detects85BpmPulseWithin2Bpm() {
        val sampleRate = 22050
        val pcm = CalibrationWavGenerator.generateDrumLoopPcm(
            bpm = 85.0,
            durationSeconds = 14,
            sampleRate = sampleRate
        )
        val estimated = AudioBpmAnalyzer.estimateBpmFromPcm(pcm, sampleRate)
        assertNotNull("Expected non-null BPM estimate", estimated)
        // 85 BPM or its octave harmonic 170 BPM are musically equivalent
        assertTrue(
            "Expected ~85 BPM (or 170 harmonic), got $estimated",
            estimated!! in 83.0..87.0 || estimated in 168.0..172.0
        )
    }

    @Test
    fun estimateBpmFromPcm_detects110And171BpmAccurately() {
        val sampleRate = 22050
        val pcm110 = CalibrationWavGenerator.generateDrumLoopPcm(bpm = 110.0, durationSeconds = 14, sampleRate = sampleRate)
        val est110 = AudioBpmAnalyzer.estimateBpmFromPcm(pcm110, sampleRate)
        assertNotNull(est110)
        assertTrue("Expected ~110 BPM, got $est110", est110!! in 108.5..111.5)

        val pcm171 = CalibrationWavGenerator.generateDrumLoopPcm(bpm = 171.0, durationSeconds = 14, sampleRate = sampleRate)
        val est171 = AudioBpmAnalyzer.estimateBpmFromPcm(pcm171, sampleRate)
        assertNotNull(est171)
        assertTrue(
            "Expected ~171 BPM (or 85.5 harmonic), got $est171",
            est171!! in 169.0..173.0 || est171 in 84.5..86.5
        )
    }
}
