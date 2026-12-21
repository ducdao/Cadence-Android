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

    private fun synthesizeBeatFlux(bpm: Double, frameRate: Double, durationSeconds: Double): DoubleArray {
        val count = (frameRate * durationSeconds).toInt()
        val beatIntervalFrames = frameRate * 60.0 / bpm
        val flux = DoubleArray(count)
        var pos = 2.0
        var beatIdx = 0
        while (pos < count - 2) {
            val center = pos.toInt()
            val accent = if (beatIdx % 4 == 0) 1.35 else 1.0
            flux[center] += 4.5 * accent
            if (center + 1 < count) flux[center + 1] += 1.6 * accent
            pos += beatIntervalFrames
            beatIdx++
        }
        return flux
    }

    @Test
    fun estimateBpmFromOnsetFlux_detects128And145BpmAt50HzWebAudioRate() {
        val flux128 = synthesizeBeatFlux(bpm = 128.0, frameRate = 50.0, durationSeconds = 8.0)
        val est128 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux128, 50.0)
        assertNotNull("Expected 128 BPM estimate at 50 Hz", est128)
        assertTrue("Expected ~128 BPM at 50 Hz, got $est128", est128!! in 126.5..129.5)

        val flux145 = synthesizeBeatFlux(bpm = 145.0, frameRate = 50.0, durationSeconds = 8.0)
        val est145 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux145, 50.0)
        assertNotNull("Expected 145 BPM estimate at 50 Hz", est145)
        assertTrue("Expected ~145 BPM at 50 Hz, got $est145", est145!! in 143.5..146.5)
    }

    @Test
    fun estimateBpmFromOnsetFlux_detects128And152BpmAt20HzVisualizerRate() {
        val flux128 = synthesizeBeatFlux(bpm = 128.0, frameRate = 20.0, durationSeconds = 8.0)
        val est128 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux128, 20.0)
        assertNotNull("Expected 128 BPM estimate at 20 Hz", est128)
        assertTrue("Expected ~128 BPM at 20 Hz, got $est128", est128!! in 126.0..130.0)

        val flux152 = synthesizeBeatFlux(bpm = 152.0, frameRate = 20.0, durationSeconds = 8.0)
        val est152 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux152, 20.0)
        assertNotNull("Expected 152 BPM estimate at 20 Hz", est152)
        assertTrue("Expected ~152 BPM at 20 Hz, got $est152", est152!! in 150.0..154.0)
    }

    @Test
    fun normalizeMeasuredBpmForPlaybackRate_recoversOriginalTempo() {
        val origAt1x = AudioBpmAnalyzer.normalizeMeasuredBpmForPlaybackRate(132.0, 1.0f)
        assertTrue("Expected 132.0, got $origAt1x", origAt1x in 131.9..132.1)

        val origAt125x = AudioBpmAnalyzer.normalizeMeasuredBpmForPlaybackRate(150.0, 1.25f)
        assertTrue("Expected 120.0, got $origAt125x", origAt125x in 119.9..120.1)
    }

    @Test
    fun reference170BpmTrack_detects170BpmInPcmAndLive50HzAnd20HzStreams() {
        // Ground-truth benchmark modeled on YOASOBI - Monster (dy90tA3TT1c, exactly 170 BPM)
        val sampleRate = 22050
        val pcm170 = CalibrationWavGenerator.generateDrumLoopPcm(
            bpm = 170.0,
            durationSeconds = 12,
            sampleRate = sampleRate
        )
        val estPcm = AudioBpmAnalyzer.estimateBpmFromPcm(pcm170, sampleRate)
        assertNotNull("Expected PCM BPM estimate for 170 BPM", estPcm)
        assertTrue("Expected ~170 BPM from PCM, got $estPcm", estPcm!! in 168.5..171.5)

        // Live 50 Hz Web Audio stream (9s) with strong downbeats + syncopated dotted-quarter (3:2) accents
        val frameRate50 = 50.0
        val count50 = (frameRate50 * 9.0).toInt()
        val beatLag50 = frameRate50 * 60.0 / 170.0
        val flux50 = DoubleArray(count50)
        var pos = 2.0
        var beatIdx = 0
        while (pos < count50 - 2) {
            val c = pos.toInt()
            val accent = when {
                beatIdx % 4 == 0 -> 1.45
                beatIdx % 2 == 0 -> 1.15
                else -> 0.85
            }
            flux50[c] += 4.8 * accent
            if (c + 1 < count50) flux50[c + 1] += 1.4 * accent
            pos += beatLag50
            beatIdx++
        }
        val est50 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux50, frameRate50)
        assertNotNull("Expected 170 BPM estimate at 50 Hz", est50)
        assertTrue("Expected ~170 BPM at 50 Hz (never 113.3 subharmonic), got $est50", est50!! in 168.5..171.5)

        // Live 20 Hz Visualizer stream (9s)
        val flux20 = synthesizeBeatFlux(bpm = 170.0, frameRate = 20.0, durationSeconds = 9.0)
        val est20 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux20, 20.0)
        assertNotNull("Expected 170 BPM estimate at 20 Hz", est20)
        assertTrue("Expected ~170 BPM at 20 Hz, got $est20", est20!! in 168.0..172.0)
    }

    @Test
    fun reference140BpmVinahouseTrack_detects140BpmInPcmAndLive15s50HzAnd20HzStreams() {
        // Ground-truth benchmark modeled on Thương Nhau Đến Thế Remix (sSO-0fvKCQQ, 140 BPM)
        val sampleRate = 22050
        val pcm140 = CalibrationWavGenerator.generateDrumLoopPcm(
            bpm = 140.0,
            durationSeconds = 15,
            sampleRate = sampleRate
        )
        val estPcm = AudioBpmAnalyzer.estimateBpmFromPcm(pcm140, sampleRate)
        assertNotNull("Expected PCM BPM estimate for 140 BPM", estPcm)
        assertTrue("Expected ~140 BPM from PCM, got $estPcm", estPcm!! in 138.5..141.5)

        // Live 15s 50 Hz Web Audio stream with 4-on-the-floor kick + offbeat Vinahouse bass accents
        val frameRate50 = 50.0
        val count50 = (frameRate50 * 15.0).toInt()
        val beatLag50 = frameRate50 * 60.0 / 140.0
        val flux50 = DoubleArray(count50)
        var pos = 2.0
        var beatIdx = 0
        while (pos < count50 - 3) {
            val c = pos.toInt()
            val kickWeight = if (beatIdx % 4 == 0) 6.0 else 5.2
            flux50[c] += kickWeight
            if (c + 1 < count50) flux50[c + 1] += 1.5
            // Offbeat bass/hi-hat transient halfway between kicks
            val offbeat = (pos + beatLag50 * 0.5).toInt()
            if (offbeat < count50) flux50[offbeat] += 1.9
            pos += beatLag50
            beatIdx++
        }
        val est50 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux50, frameRate50)
        assertNotNull("Expected 140 BPM estimate at 50 Hz", est50)
        assertTrue("Expected ~140 BPM at 50 Hz, got $est50", est50!! in 138.5..141.5)

        // Live 15s 20 Hz Visualizer stream
        val flux20 = synthesizeBeatFlux(bpm = 140.0, frameRate = 20.0, durationSeconds = 15.0)
        val est20 = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(flux20, 20.0)
        assertNotNull("Expected 140 BPM estimate at 20 Hz", est20)
        assertTrue("Expected ~140 BPM at 20 Hz, got $est20", est20!! in 138.0..142.0)
    }
}
