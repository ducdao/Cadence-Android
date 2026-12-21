package com.droid.cadence.domain.tempo

import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.TempoCalculation
import com.droid.cadence.domain.model.TempoMatchMode
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

object TempoEngine {

    const val MIN_TARGET_BPM = 120
    const val MAX_TARGET_BPM = 210
    const val DEFAULT_TARGET_BPM = 170

    fun calculate(
        originalBpm: Double?,
        durationSeconds: Int,
        settings: CadenceSettings
    ): TempoCalculation {
        if (originalBpm == null || originalBpm <= 0.0 || !originalBpm.isFinite()) {
            return TempoCalculation(
                playbackRate = 1.0f,
                effectiveBpm = 0.0,
                matchMode = TempoMatchMode.UNSET,
                wasClamped = false,
                adjustedDurationSeconds = durationSeconds.coerceAtLeast(0),
                percentDelta = 0
            )
        }

        val target = settings.targetBpm.coerceIn(MIN_TARGET_BPM, MAX_TARGET_BPM).toDouble()
        val (rawRate, mode) = if (settings.smartHarmonicMatch) {
            selectBestHarmonicMatch(originalBpm, target)
        } else {
            (target / originalBpm) to TempoMatchMode.DIRECT
        }

        val minBound = settings.minSpeed.coerceIn(0.25f, 1.0f).toDouble()
        val maxBound = settings.maxSpeed.coerceIn(1.0f, 2.5f).toDouble()
        val clampedRate = rawRate.coerceIn(minBound, maxBound)
        val wasClamped = abs(clampedRate - rawRate) > 0.0005

        val harmonicFactor = when (mode) {
            TempoMatchMode.DIRECT -> 1.0
            TempoMatchMode.HALF_TIME -> 2.0
            TempoMatchMode.DOUBLE_TIME -> 0.5
            TempoMatchMode.UNSET -> 1.0
        }
        val effectiveBpm = originalBpm * clampedRate * harmonicFactor
        val adjustedDuration = if (durationSeconds > 0) {
            (durationSeconds / clampedRate).roundToInt().coerceAtLeast(1)
        } else {
            0
        }
        val percentDelta = ((clampedRate - 1.0) * 100.0).roundToInt()

        return TempoCalculation(
            playbackRate = clampedRate.toFloat(),
            effectiveBpm = effectiveBpm,
            matchMode = mode,
            wasClamped = wasClamped,
            adjustedDurationSeconds = adjustedDuration,
            percentDelta = percentDelta
        )
    }

    private fun selectBestHarmonicMatch(
        originalBpm: Double,
        targetBpm: Double
    ): Pair<Double, TempoMatchMode> {
        val candidates = listOf(
            (targetBpm / originalBpm) to TempoMatchMode.DIRECT,
            ((targetBpm / 2.0) / originalBpm) to TempoMatchMode.HALF_TIME,
            ((targetBpm * 2.0) / originalBpm) to TempoMatchMode.DOUBLE_TIME
        )
        // Minimize perceptual pitch/time distortion |ln(rate)| so 1.0x is preferred over extreme scaling.
        return candidates.minBy { (rate, _) -> abs(ln(rate.coerceAtLeast(0.01))) }
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, secs)
        } else {
            "%d:%02d".format(minutes, secs)
        }
    }

    fun formatRate(rate: Float): String = "%.2f×".format(rate)
}

class TapTempoCalculator(
    private val maxTapGapMillis: Long = 2_500L,
    private val windowSize: Int = 6
) {
    private val timestamps = ArrayDeque<Long>()

    fun recordTap(nowMillis: Long): Double? {
        val last = timestamps.lastOrNull()
        if (last != null && (nowMillis - last) > maxTapGapMillis) {
            timestamps.clear()
        }
        timestamps.addLast(nowMillis)
        while (timestamps.size > windowSize + 1) {
            timestamps.removeFirst()
        }
        if (timestamps.size < 2) return null

        var sumIntervals = 0L
        var count = 0
        for (i in 1 until timestamps.size) {
            val delta = timestamps[i] - timestamps[i - 1]
            if (delta in 150L..2_000L) {
                sumIntervals += delta
                count++
            }
        }
        if (count == 0) return null
        val avgMs = sumIntervals.toDouble() / count.toDouble()
        return (60_000.0 / avgMs).coerceIn(40.0, 240.0)
    }

    fun reset() {
        timestamps.clear()
    }
}
