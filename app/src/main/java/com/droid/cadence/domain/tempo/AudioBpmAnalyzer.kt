package com.droid.cadence.domain.tempo

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Process
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object AudioBpmAnalyzer {

    private const val MIN_CANDIDATE_BPM = 70
    private const val MAX_CANDIDATE_BPM = 190
    private const val WINDOW_SIZE = 512
    private const val HOP_SIZE = 256

    private val hannWindow = DoubleArray(WINDOW_SIZE) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i.toDouble() / (WINDOW_SIZE - 1).toDouble()))
    }

    fun analyzeAudioFile(filePath: String): Double? {
        val file = File(filePath)
        if (!file.exists() || file.length() < 44) return null

        val prevPriority = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrNull()
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
        return try {
            if (filePath.endsWith(".wav", ignoreCase = true)) {
                val wavData = readPcmWav(file)
                if (wavData != null) {
                    return estimateBpmFromPcm(wavData.first, wavData.second)
                }
            }
            decodeWithMediaCodec(filePath)?.let { (pcm, sampleRate) ->
                estimateBpmFromPcm(pcm, sampleRate)
            }
        } finally {
            if (prevPriority != null) {
                runCatching { Process.setThreadPriority(prevPriority) }
            }
        }
    }

    /**
     * Computes perceptual multi-band log-compressed spectral flux between consecutive FFT magnitude frames.
     * Emphasizes kick/bass punch (40–260 Hz) and snare/clap transients (1.2–5.5 kHz) while
     * de-emphasizing sustained vocal body (260–1200 Hz).
     */
    fun computeFftSpectralFlux(
        magnitudes: DoubleArray,
        prevLogMag: DoubleArray,
        sampleRate: Int,
        fftSize: Int
    ): Double {
        if (magnitudes.isEmpty() || prevLogMag.size < magnitudes.size || sampleRate <= 0 || fftSize <= 0) {
            return 0.0
        }
        val binHz = sampleRate.toDouble() / fftSize.toDouble()
        var flux = 0.0
        for (k in 1 until magnitudes.size) {
            val f = k * binHz
            val weight = when {
                f < 40.0 -> 0.20
                f < 260.0 -> 1.70
                f < 1200.0 -> 0.75
                f < 5500.0 -> 1.25
                else -> 0.70
            }
            val logMag = ln1p(25.0 * max(0.0, magnitudes[k]))
            val diff = logMag - prevLogMag[k]
            if (diff > 0.0) {
                flux += diff * weight
            }
            prevLogMag[k] = logMag
        }
        return flux
    }

    /**
     * Normalizes a BPM measured during live playback back to the song's true original BPM
     * using the actual HTML5/player playback rate active while listening.
     */
    fun normalizeMeasuredBpmForPlaybackRate(measuredBpm: Double, playbackRate: Float): Double {
        val safeRate = playbackRate.toDouble().coerceIn(0.50, 2.00)
        val original = (measuredBpm / safeRate).coerceIn(40.0, 240.0)
        return (original * 10.0).roundToInt() / 10.0
    }

    /**
     * Multi-band log-compressed Spectral Flux + Power-of-2 Harmonic Comb Tempogram
     * + Direct Pulse-Train Beat-Grid Phase Alignment.
     */
    fun estimateBpmFromPcm(samples: ShortArray, sampleRate: Int): Double? {
        if (samples.size < sampleRate * 3 || sampleRate <= 0) return null

        val frameCount = (samples.size - WINDOW_SIZE) / HOP_SIZE
        if (frameCount < 48) return null

        val halfWin = WINDOW_SIZE / 2
        val binHz = sampleRate.toDouble() / WINDOW_SIZE.toDouble()
        val bandWeights = DoubleArray(halfWin) { k ->
            val f = k * binHz
            when {
                f < 40.0 -> 0.20
                f < 260.0 -> 1.70 // Kick / bass fundamental punch
                f < 1200.0 -> 0.75 // De-emphasize sustained vocal body
                f < 5500.0 -> 1.25 // Snare / clap / percussive attack
                else -> 0.70
            }
        }

        // 1. STFT log-compressed perceptual Spectral Flux onset curve
        val prevLogMag = DoubleArray(halfWin)
        val rawFlux = DoubleArray(frameCount)
        val re = DoubleArray(WINDOW_SIZE)
        val im = DoubleArray(WINDOW_SIZE)

        for (fr in 0 until frameCount) {
            val start = fr * HOP_SIZE
            for (i in 0 until WINDOW_SIZE) {
                re[i] = (samples[start + i].toDouble() / 32768.0) * hannWindow[i]
                im[i] = 0.0
            }
            fftInPlace(re, im)
            var flux = 0.0
            for (k in 1 until halfWin) {
                val mag = hypot(re[k], im[k])
                val logMag = ln1p(25.0 * mag)
                val diff = logMag - prevLogMag[k]
                if (diff > 0.0) {
                    flux += diff * bandWeights[k]
                }
                prevLogMag[k] = logMag
            }
            rawFlux[fr] = flux
        }

        val frameRate = sampleRate.toDouble() / HOP_SIZE.toDouble()
        return estimateBpmFromOnsetFlux(rawFlux, frameRate)
    }

    /**
     * Estimates tempo (BPM) directly from a pre-computed onset / spectral-flux envelope sampled at
     * [frameRate] Hz. Shared by offline PCM decoding (~86 Hz), live Web Audio AnalyserNode (~50 Hz),
     * and Android Visualizer output-mix FFT (~20 Hz).
     */
    fun estimateBpmFromOnsetFlux(rawFlux: DoubleArray, frameRate: Double): Double? {
        val frameCount = rawFlux.size
        if (frameRate !in 8.0..250.0 || frameCount < 48) return null
        val durationSec = frameCount.toDouble() / frameRate
        if (durationSec < 3.0) return null

        // 2. Adaptive local-mean subtraction (~0.16s half window)
        val localHalfWin = (frameRate * 0.16).roundToInt().coerceIn(2, 18)
        val onsetPos = DoubleArray(frameCount)
        var mean = 0.0
        for (f in 0 until frameCount) {
            val lo = (f - localHalfWin).coerceAtLeast(0)
            val hi = (f + localHalfWin).coerceAtMost(frameCount - 1)
            var sum = 0.0
            for (k in lo..hi) sum += rawFlux[k]
            val localMean = sum / (hi - lo + 1).toDouble()
            val v = max(0.0, rawFlux[f] - localMean)
            onsetPos[f] = v
            mean += v
        }
        mean /= frameCount.toDouble()

        // 3-tap smoothed positive onset curve for direct beat-grid pulse-train alignment (~12ms tolerance)
        val onsetSm = DoubleArray(frameCount)
        onsetSm[0] = onsetPos[0]
        onsetSm[frameCount - 1] = onsetPos[frameCount - 1]
        for (i in 1 until frameCount - 1) {
            onsetSm[i] = 0.25 * onsetPos[i - 1] + 0.50 * onsetPos[i] + 0.25 * onsetPos[i + 1]
        }

        // Zero-mean, unit-variance onset signal for autocorrelation
        val onsetZm = DoubleArray(frameCount)
        var variance = 0.0
        for (i in 0 until frameCount) {
            val v = onsetPos[i] - mean
            onsetZm[i] = v
            variance += v * v
        }
        if (variance < 1e-10) return null
        val invStd = 1.0 / sqrt(variance / frameCount.toDouble())
        for (i in 0 until frameCount) onsetZm[i] *= invStd

        // 3. Autocorrelation up to 4.2s lag (covers 4-beat bar harmonics down to 60 BPM)
        val maxAcfLag = min(frameCount / 2, (frameRate * 4.2).roundToInt()).coerceAtLeast(16)
        val acf = DoubleArray(maxAcfLag + 1)
        for (lag in 1..maxAcfLag) {
            val limit = frameCount - lag
            var sum = 0.0
            for (i in 0 until limit) {
                sum += onsetZm[i] * onsetZm[i + lag]
            }
            acf[lag] = sum / limit.toDouble()
        }

        fun acfInterp(lagF: Double): Double {
            if (lagF < 1.0 || lagF >= maxAcfLag.toDouble()) return 0.0
            val lo = lagF.toInt()
            val frac = lagF - lo
            return acf[lo] * (1.0 - frac) + acf[lo + 1] * frac
        }

        fun beatGridScore(bpmVal: Double): Double {
            val lag = frameRate * 60.0 / bpmVal
            val steps = lag.roundToInt().coerceIn(12, 48)
            var bestE = 0.0
            for (p in 0 until steps) {
                val phi = p.toDouble() * lag / steps.toDouble()
                var energy = 0.0
                var count = 0
                var pos = phi
                while (pos < frameCount - 1) {
                    val lo = pos.toInt()
                    val frac = pos - lo
                    energy += onsetSm[lo] * (1.0 - frac) + onsetSm[lo + 1] * frac
                    count++
                    pos += lag
                }
                if (count > 0) {
                    val avg = energy / count.toDouble()
                    if (avg > bestE) bestE = avg
                }
            }
            return bestE
        }

        // 4. Stage 1: Power-of-2 harmonic comb filter across 70..190 BPM in 0.25 BPM steps
        val numSteps = (MAX_CANDIDATE_BPM - MIN_CANDIDATE_BPM) * 4 + 1
        val stage1Scores = DoubleArray(numSteps)
        val stage1Bpms = DoubleArray(numSteps)
        for (idx in 0 until numSteps) {
            val bpm = MIN_CANDIDATE_BPM + idx * 0.25
            val lag = frameRate * 60.0 / bpm
            val comb = 1.00 * max(0.0, acfInterp(lag)) +
                0.70 * max(0.0, acfInterp(lag * 2.0)) +
                0.55 * max(0.0, acfInterp(lag * 4.0)) +
                0.25 * max(0.0, acfInterp(lag * 0.5))
            val ld = ln(bpm / 120.0) / 0.55
            val prior = exp(-0.5 * ld * ld)
            stage1Bpms[idx] = bpm
            stage1Scores[idx] = comb * (0.75 + 0.25 * prior)
        }

        // Collect top 6 local peaks in the comb tempogram
        val peaks = mutableListOf<Pair<Double, Double>>()
        for (i in 1 until numSteps - 1) {
            if (stage1Scores[i] > stage1Scores[i - 1] && stage1Scores[i] >= stage1Scores[i + 1]) {
                peaks.add(stage1Scores[i] to stage1Bpms[i])
            }
        }
        peaks.sortByDescending { it.first }
        if (peaks.isEmpty()) return null

        // Expand top peaks with harmonic relatives (1x, 2x, 0.5x, 1.5x, 2/3x) for direct beat-grid tournament
        val evalSet = mutableListOf<Double>()
        val harmonicMults = doubleArrayOf(1.0, 2.0, 0.5, 1.5, 2.0 / 3.0)
        for ((_, peakBpm) in peaks.take(6)) {
            for (mult in harmonicMults) {
                val cand = (peakBpm * mult * 4.0).roundToInt() / 4.0
                if (cand in MIN_CANDIDATE_BPM.toDouble()..MAX_CANDIDATE_BPM.toDouble()) {
                    if (evalSet.none { abs(cand - it) <= 0.6 }) {
                        evalSet.add(cand)
                    }
                }
            }
        }
        if (evalSet.isEmpty()) return null

        // 5. Stage 2: Score every candidate by fundamental-weighted power-of-2 comb * beat-grid alignment * tempo prior
        data class ScoredTempo(val total: Double, val bpm: Double, val a1: Double)
        val scored = evalSet.map { bpm ->
            val lag = frameRate * 60.0 / bpm
            val a1 = max(0.0, acfInterp(lag))
            val a2 = max(0.0, acfInterp(lag * 2.0))
            val a4 = max(0.0, acfInterp(lag * 4.0))
            val comb = 1.45 * a1 + 0.65 * a2 + 0.40 * a4
            val grid = beatGridScore(bpm)
            val ld = ln(bpm / 122.0) / 0.45
            val prior = exp(-0.5 * ld * ld)
            ScoredTempo(
                total = comb * (0.35 + 0.65 * grid) * (0.65 + 0.35 * prior),
                bpm = bpm,
                a1 = a1
            )
        }.sortedByDescending { it.total }

        val best = scored.first()
        if (best.total <= 0.0) return null
        var chosenBpm = best.bpm

        // Octave & 3:2 dotted-quarter subharmonic disambiguation
        if (chosenBpm < 90.0 && chosenBpm * 2.0 <= 185.0) {
            val dbl = scored.firstOrNull { abs(it.bpm - chosenBpm * 2.0) <= 1.2 }
            if (dbl != null && dbl.total >= best.total * 0.55) {
                chosenBpm = dbl.bpm
            } else if (chosenBpm < 85.0) {
                // Guard against 2/3 dotted-quarter subharmonics (e.g., 76 BPM instead of 114 BPM)
                val sesqui = scored.firstOrNull { abs(it.bpm - chosenBpm * 1.5) <= 1.2 }
                if (sesqui != null && sesqui.total >= best.total * 0.88) {
                    chosenBpm = sesqui.bpm
                }
            }
        } else if (chosenBpm in 90.0..126.0 && chosenBpm * 1.5 <= 190.0) {
            // Guard against fast songs (e.g. 170 BPM) getting pulled to a 2/3 dotted-quarter subharmonic (113.3 BPM)
            // where the 1.5x true tempo has a markedly stronger direct beat fundamental (a1).
            val sesqui = scored.firstOrNull { abs(it.bpm - chosenBpm * 1.5) <= 1.5 }
            if (sesqui != null && sesqui.a1 > best.a1 * 1.25 && sesqui.total >= best.total * 0.85) {
                chosenBpm = sesqui.bpm
            }
        }

        // 6. Fine-tune within ±1.0 BPM at 0.1 BPM precision
        var fineBest = chosenBpm
        var fineBestScore = Double.NEGATIVE_INFINITY
        for (step in -10..10) {
            val cand = chosenBpm + step * 0.1
            val lag = frameRate * 60.0 / cand
            val score = 1.45 * max(0.0, acfInterp(lag)) +
                0.65 * max(0.0, acfInterp(lag * 2.0)) +
                0.40 * max(0.0, acfInterp(lag * 4.0))
            if (score > fineBestScore) {
                fineBestScore = score
                fineBest = cand
            }
        }

        return (fineBest * 10.0).roundToInt() / 10.0
    }

    private fun fftInPlace(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var size = 2
        while (size <= n) {
            val half = size shr 1
            val ang = -2.0 * PI / size.toDouble()
            val wRe = cos(ang)
            val wIm = sin(ang)
            var start = 0
            while (start < n) {
                var uRe = 1.0
                var uIm = 0.0
                for (k in 0 until half) {
                    val a = start + k
                    val b = a + half
                    val tRe = uRe * re[b] - uIm * im[b]
                    val tIm = uRe * im[b] + uIm * re[b]
                    re[b] = re[a] - tRe
                    im[b] = im[a] - tIm
                    re[a] += tRe
                    im[a] += tIm
                    val nextURe = uRe * wRe - uIm * wIm
                    uIm = uRe * wIm + uIm * wRe
                    uRe = nextURe
                }
                start += size
            }
            size = size shl 1
        }
    }

    internal fun readPcmWav(file: File): Pair<ShortArray, Int>? {
        return try {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(44)
                if (raf.read(header) < 44) return null
                val riff = String(header, 0, 4, Charsets.US_ASCII)
                val wave = String(header, 8, 4, Charsets.US_ASCII)
                if (riff != "RIFF" || wave != "WAVE") return null

                val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val channels = bb.getShort(22).toInt().coerceAtLeast(1)
                val sampleRate = bb.getInt(24)
                val bitsPerSample = bb.getShort(34).toInt()
                if (bitsPerSample != 16 || sampleRate <= 0) return null

                val maxFrames = sampleRate * 28
                val dataBytesAvailable = (file.length() - 44L).coerceAtMost(maxFrames.toLong() * channels * 2L).toInt()
                if (dataBytesAvailable <= 0) return null

                val raw = ByteArray(dataBytesAvailable)
                raf.readFully(raw)
                val pcmBb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
                val frameCount = dataBytesAvailable / (2 * channels)
                if (sampleRate >= 40000) {
                    val outLen = frameCount / 2
                    val mono = ShortArray(outLen)
                    for (i in 0 until outLen) {
                        var sum0 = 0
                        for (c in 0 until channels) sum0 += pcmBb.short.toInt()
                        var sum1 = 0
                        for (c in 0 until channels) sum1 += pcmBb.short.toInt()
                        mono[i] = ((sum0 + sum1) / (2 * channels)).toShort()
                    }
                    mono to (sampleRate / 2)
                } else {
                    val mono = ShortArray(frameCount)
                    for (i in 0 until frameCount) {
                        var sum = 0
                        for (c in 0 until channels) sum += pcmBb.short.toInt()
                        mono[i] = (sum / channels).toShort()
                    }
                    mono to sampleRate
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeWithMediaCodec(filePath: String): Pair<ShortArray, Int>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(filePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null
            extractor.selectTrack(audioTrackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var actualSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                44100
            }
            var actualChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else {
                2
            }

            // Collect up to 18s of mono PCM (35+ beats — accurate tempo while saving ~35% CPU/battery)
            val maxRawFrames = 48000 * 18
            var rawMono = ShortArray(actualSampleRate.coerceIn(16000, 48000) * 19)
            var rawCount = 0

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var stalledLoops = 0

            while (!outputDone && rawCount < maxRawFrames && stalledLoops < 200) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outBufIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outBufIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            actualSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            actualChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        stalledLoops = 0
                    }
                    outBufIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        stalledLoops++
                    }
                    outBufIndex >= 0 -> {
                        stalledLoops = 0
                        val outBuf = codec.getOutputBuffer(outBufIndex)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val frames = shortBuf.remaining() / actualChannels
                            if (rawCount + frames > rawMono.size) {
                                val newCap = max(rawMono.size * 2, rawCount + frames).coerceAtMost(maxRawFrames)
                                rawMono = rawMono.copyOf(newCap)
                            }
                            for (f in 0 until frames) {
                                var mix = 0
                                for (c in 0 until actualChannels) {
                                    mix += shortBuf.get().toInt()
                                }
                                if (rawCount < rawMono.size) {
                                    rawMono[rawCount++] = (mix / actualChannels).toShort()
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outBufIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (rawCount < actualSampleRate * 3) return null

            // Anti-aliased 2x box-average downsampling for >= 40 kHz audio -> ~22.05 / 24 kHz
            if (actualSampleRate >= 40000) {
                val outLen = rawCount / 2
                val downsampled = ShortArray(outLen) { i ->
                    ((rawMono[i * 2].toInt() + rawMono[i * 2 + 1].toInt()) / 2).toShort()
                }
                downsampled to (actualSampleRate / 2)
            } else {
                rawMono.copyOf(rawCount) to actualSampleRate
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                codec?.stop()
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }
}
