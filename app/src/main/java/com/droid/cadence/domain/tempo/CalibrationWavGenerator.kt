package com.droid.cadence.domain.tempo

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object CalibrationWavGenerator {

    /**
     * Synthesizes a clean, authentic rhythmic percussion + bass pulse loop as 16-bit mono PCM
     * at the exact target BPM. Used both for on-device cadence calibration and DSP verification.
     */
    fun generateDrumLoopPcm(
        bpm: Double,
        durationSeconds: Int = 16,
        sampleRate: Int = 22050
    ): ShortArray {
        val totalSamples = sampleRate * durationSeconds
        val samples = ShortArray(totalSamples)
        val beatIntervalSamples = (sampleRate * 60.0) / bpm

        var beatIndex = 0
        while (true) {
            val beatStart = (beatIndex * beatIntervalSamples).toInt()
            if (beatStart >= totalSamples) break
            val isDownbeat = beatIndex % 4 == 0
            val hitLength = (sampleRate * 0.14).toInt()
            for (i in 0 until hitLength) {
                val idx = beatStart + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / sampleRate.toDouble()
                // Synthesized kick/click transient with sharp attack and clean decay
                val envelope = exp(-t * 26.0)
                val baseFreq = if (isDownbeat) 110.0 else 155.0
                val sweepFreq = baseFreq + 220.0 * exp(-t * 48.0)
                val tone = sin(2.0 * PI * sweepFreq * t)
                val click = sin(2.0 * PI * 980.0 * t) * exp(-t * 95.0) * 0.45
                val amp = if (isDownbeat) 0.88 else 0.72
                val value = ((tone * envelope + click) * amp * 28000.0).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                val mixed = (samples[idx].toInt() + value)
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                samples[idx] = mixed.toShort()
            }
            beatIndex++
        }
        return samples
    }

    fun writeMonoPcmWav(file: File, pcm: ShortArray, sampleRate: Int = 22050) {
        file.parentFile?.mkdirs()
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcm) {
            body.putShort(sample)
        }
        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(body.array())
        }
    }
}
