package com.droid.cadence.player

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

interface MetronomeController {
    fun start(bpm: Int)
    fun updateBpm(bpm: Int)
    fun stop()
}

class AndroidMetronomeController : MetronomeController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    @Volatile
    private var currentBpm: Int = 170

    override fun start(bpm: Int) {
        currentBpm = bpm.coerceIn(60, 220)
        if (job?.isActive == true) return
        job = scope.launch {
            val sampleRate = 22050
            val clickSamples = synthesizeRimClick(sampleRate)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(clickSamples.size * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.play()
                while (isActive) {
                    val intervalMs = (60_000L / currentBpm.coerceIn(60, 220))
                    val startNs = System.nanoTime()
                    track.write(clickSamples, 0, clickSamples.size)
                    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                    val remaining = (intervalMs - elapsedMs).coerceAtLeast(20L)
                    delay(remaining)
                }
            } catch (_: Exception) {
                // Gracefully exit if AudioTrack is unavailable
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    override fun updateBpm(bpm: Int) {
        currentBpm = bpm.coerceIn(60, 220)
    }

    override fun stop() {
        job?.cancel()
        job = null
    }

    private fun synthesizeRimClick(sampleRate: Int): ShortArray {
        val len = (sampleRate * 0.035).toInt()
        return ShortArray(len) { i ->
            val t = i.toDouble() / sampleRate.toDouble()
            val env = exp(-t * 140.0)
            val s = (sin(2.0 * PI * 1450.0 * t) + 0.5 * sin(2.0 * PI * 2900.0 * t)) * env
            (s * 14000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
