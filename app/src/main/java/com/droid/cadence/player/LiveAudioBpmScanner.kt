package com.droid.cadence.player

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import android.os.Process
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.droid.cadence.domain.tempo.AudioBpmAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

data class LiveAudioCaptureResult(
    val detectedBpm: Double?,
    val captureMethod: String
)

interface LiveAudioScanner {
    fun hasRecordAudioPermission(): Boolean
    suspend fun captureAndEstimateBpm(
        targetDurationMs: Int = 8_000,
        onProgress: (progress: Float, elapsedMs: Int, audioLevel: Float, statusLabel: String) -> Unit
    ): LiveAudioCaptureResult
}

/**
 * Two-stage native Android live BPM listener used whenever WebView Web Audio captureStream()
 * is unavailable or CORS-silenced:
 * 1. Digital Output Mix via [Visualizer] (session 0): works cleanly even through wired headphones
 *    and speakers without ambient room noise.
 * 2. Microphone PCM via [AudioRecord] (22.05 kHz): automatic fallback when Bluetooth hardware
 *    offload or OS audio policy silences Visualizer session 0.
 */
class AndroidLiveAudioBpmScanner(
    private val context: Context
) : LiveAudioScanner {

    override fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun captureAndEstimateBpm(
        targetDurationMs: Int,
        onProgress: (progress: Float, elapsedMs: Int, audioLevel: Float, statusLabel: String) -> Unit
    ): LiveAudioCaptureResult = withContext(Dispatchers.Default) {
        if (!hasRecordAudioPermission()) {
            return@withContext LiveAudioCaptureResult(null, "permission_denied")
        }

        val prevPriority = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrNull()
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
        try {
            // Tier 2a: Try digital output-mix Visualizer(0) first (noise-free, headphone-friendly)
            val visBpm = captureViaOutputMixVisualizer(targetDurationMs, onProgress)
            if (visBpm != null) {
                return@withContext LiveAudioCaptureResult(visBpm, "output_mix_visualizer")
            }
            if (!coroutineContext.isActive) {
                return@withContext LiveAudioCaptureResult(null, "cancelled")
            }

            // Tier 2b: Fall back to Microphone AudioRecord PCM listening (22.05 kHz -> full DSP)
            val micBpm = captureViaMicrophoneAudioRecord(targetDurationMs, onProgress)
            LiveAudioCaptureResult(micBpm, if (micBpm != null) "microphone_pcm" else "no_beat_detected")
        } finally {
            if (prevPriority != null) {
                runCatching { Process.setThreadPriority(prevPriority) }
            }
        }
    }

    private suspend fun captureViaOutputMixVisualizer(
        targetDurationMs: Int,
        onProgress: (progress: Float, elapsedMs: Int, audioLevel: Float, statusLabel: String) -> Unit
    ): Double? {
        val visualizer = runCatching { Visualizer(0) }.getOrNull() ?: return null
        return try {
            val sizeRange = Visualizer.getCaptureSizeRange()
            val captureSize = 1024.coerceIn(sizeRange[0], sizeRange[1])
            visualizer.captureSize = captureSize
            val halfSize = captureSize / 2
            val magnitudes = DoubleArray(halfSize)
            val prevLogMag = DoubleArray(halfSize)
            val lock = Any()
            val fluxSamples = ArrayList<Double>(400)

            val startWall = SystemClock.elapsedRealtime()
            var captureStartWall = 0L
            val audioStarted = AtomicBoolean(false)
            val nonSilentFrames = AtomicInteger(0)
            var lastProgressWall = 0L
            val completed = AtomicBoolean(false)
            val failedSilent = AtomicBoolean(false)
            var completedDurationSec = 0.0

            // Callback-driven FFT capture: only fires when AudioFlinger delivers a fresh FFT frame,
            // preventing duplicate-frame polling aliasing.
            val listener = object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) = Unit

                override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    if (fft == null || fft.size < captureSize || completed.get() || failedSilent.get()) return
                    val now = SystemClock.elapsedRealtime()
                    val srHz = (samplingRate / 1000).coerceIn(8000, 96000)

                    synchronized(lock) {
                        if (completed.get() || failedSilent.get()) return
                        magnitudes[0] = abs(fft[0].toDouble()) / 128.0
                        var energySum = magnitudes[0]
                        for (k in 1 until halfSize) {
                            val re = fft[2 * k].toDouble()
                            val im = fft[2 * k + 1].toDouble()
                            val mag = hypot(re, im) / 128.0
                            magnitudes[k] = mag
                            energySum += mag
                        }
                        val avgEnergy = energySum / halfSize.toDouble()
                        val flux = AudioBpmAnalyzer.computeFftSpectralFlux(
                            magnitudes = magnitudes,
                            prevLogMag = prevLogMag,
                            sampleRate = srHz,
                            fftSize = captureSize
                        )

                        if (avgEnergy > 0.006) {
                            nonSilentFrames.incrementAndGet()
                        }

                        if (!audioStarted.get() && (now - startWall) >= 1800L && nonSilentFrames.get() < 4) {
                            failedSilent.set(true)
                            return
                        }

                        if (!audioStarted.get() && (avgEnergy > 0.014 || nonSilentFrames.get() >= 5)) {
                            audioStarted.set(true)
                            captureStartWall = now
                        }

                        if (audioStarted.get()) {
                            fluxSamples.add(flux)
                            val elapsedMs = (now - captureStartWall).toInt().coerceAtLeast(0)
                            val progress = (elapsedMs.toFloat() / targetDurationMs.toFloat()).coerceIn(0f, 1f)
                            val level = (avgEnergy * 6.0).toFloat().coerceIn(0f, 1f)
                            if (now - lastProgressWall >= 220L) {
                                lastProgressWall = now
                                onProgress(progress, elapsedMs, level, "Listening to song audio…")
                            }
                            if (elapsedMs >= targetDurationMs && fluxSamples.size >= 60) {
                                completedDurationSec = ((now - captureStartWall) / 1000.0).coerceAtLeast(3.0)
                                completed.set(true)
                            }
                        }
                    }
                }
            }

            val rate = Visualizer.getMaxCaptureRate().coerceAtLeast(10_000)
            if (visualizer.setDataCaptureListener(listener, rate, false, true) != Visualizer.SUCCESS) {
                return null
            }
            if (visualizer.setEnabled(true) != Visualizer.SUCCESS) {
                return null
            }

            // Wait for callback-driven capture to complete, fail silent, or time out
            val maxWaitWall = startWall + targetDurationMs.toLong() + 6_000L
            while (coroutineContext.isActive && !completed.get() && !failedSilent.get()) {
                val now = SystemClock.elapsedRealtime()
                if (!audioStarted.get() && (now - startWall) >= 2_200L && nonSilentFrames.get() < 4) {
                    failedSilent.set(true)
                    break
                }
                if (now >= maxWaitWall) break
                delay(50L)
            }

            val (snapshot, durationSec) = synchronized(lock) {
                fluxSamples.toDoubleArray() to completedDurationSec
            }
            if (!completed.get() || snapshot.size < 60) return null
            val measuredFrameRate = snapshot.size.toDouble() / durationSec.coerceAtLeast(3.0)
            AudioBpmAnalyzer.estimateBpmFromOnsetFlux(
                rawFlux = snapshot,
                frameRate = measuredFrameRate
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { visualizer.setDataCaptureListener(null, 0, false, false) }
            runCatching { visualizer.enabled = false }
            runCatching { visualizer.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun captureViaMicrophoneAudioRecord(
        targetDurationMs: Int,
        onProgress: (progress: Float, elapsedMs: Int, audioLevel: Float, statusLabel: String) -> Unit
    ): Double? {
        val sampleRate = 22050
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return null

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, sampleRate / 2)
            )
        }.getOrNull() ?: return null

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            return null
        }

        return try {
            val targetSamples = (sampleRate * (targetDurationMs / 1000.0)).toInt().coerceAtLeast(sampleRate * 4)
            val collected = ShortArray(targetSamples)
            var collectedCount = 0
            val chunk = ShortArray(1024)

            record.startRecording()
            val startWall = SystemClock.elapsedRealtime()
            var audioStarted = false
            var lastProgressWall = 0L

            while (coroutineContext.isActive && collectedCount < targetSamples) {
                val read = record.read(chunk, 0, chunk.size)
                if (read <= 0) {
                    delay(15L)
                    continue
                }
                var sqSum = 0.0
                for (i in 0 until read) {
                    val v = chunk[i].toDouble() / 32768.0
                    sqSum += v * v
                }
                val rms = sqrt(sqSum / read.toDouble())
                val now = SystemClock.elapsedRealtime()

                if (!audioStarted) {
                    if (rms > 0.012 || (now - startWall) >= 2200L) {
                        audioStarted = true
                    } else {
                        if (now - lastProgressWall >= 250L) {
                            lastProgressWall = now
                            onProgress(0f, 0, (rms * 10.0).toFloat().coerceIn(0f, 1f), "Listening via microphone…")
                        }
                        continue
                    }
                }

                val toCopy = minOf(read, targetSamples - collectedCount)
                System.arraycopy(chunk, 0, collected, collectedCount, toCopy)
                collectedCount += toCopy

                val elapsedMs = ((collectedCount.toDouble() / sampleRate.toDouble()) * 1000.0).toInt()
                val progress = (collectedCount.toFloat() / targetSamples.toFloat()).coerceIn(0f, 1f)
                val level = (rms * 8.0).toFloat().coerceIn(0f, 1f)
                if (now - lastProgressWall >= 220L) {
                    lastProgressWall = now
                    onProgress(progress, elapsedMs, level, "Listening via microphone…")
                }
            }

            if (collectedCount < sampleRate * 4) return null
            val pcm = if (collectedCount == collected.size) collected else collected.copyOf(collectedCount)
            AudioBpmAnalyzer.estimateBpmFromPcm(pcm, sampleRate)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
        }
    }
}
