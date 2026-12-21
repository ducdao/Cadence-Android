package com.droid.cadence.domain.model

enum class TrackSource {
    YOUTUBE_MUSIC,
    LOCAL_AUDIO
}

enum class BpmSource {
    REMOTE_API,
    ON_DEVICE_DSP,
    USER_TAP,
    USER_MANUAL,
    UNRESOLVED
}

enum class TempoMatchMode {
    DIRECT,
    HALF_TIME,
    DOUBLE_TIME,
    UNSET
}

enum class RepeatMode {
    OFF,
    REPEAT_ONE,
    REPEAT_ALL
}

data class CadenceSettings(
    val targetBpm: Int = 170,
    val smartHarmonicMatch: Boolean = true,
    val preservePitch: Boolean = true,
    val minSpeed: Float = 0.70f,
    val maxSpeed: Float = DEFAULT_MAX_SPEED,
    val metronomeEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.REPEAT_ALL,
    val audioSaverMode: Boolean = true,
    val cadencePresets: List<Int> = DEFAULT_CADENCE_PRESETS,
    val bpmScanDurationSeconds: Int = DEFAULT_BPM_SCAN_DURATION_SECONDS
) {
    companion object {
        const val DEFAULT_MAX_SPEED = 1.75f
        const val MIN_PRESET_BPM = 120
        const val MAX_PRESET_BPM = 210
        const val MAX_PRESET_COUNT = 10
        const val MIN_BPM_SCAN_DURATION_SECONDS = 5
        const val MAX_BPM_SCAN_DURATION_SECONDS = 30
        const val DEFAULT_BPM_SCAN_DURATION_SECONDS = 15
        val BPM_SCAN_DURATION_OPTIONS = listOf(5, 10, 15, 20, 30)
        val DEFAULT_CADENCE_PRESETS = listOf(150, 160, 170, 180, 190)
        const val DEFAULT_PRESETS_CSV = "150,160,170,180,190"

        fun sanitizePresets(raw: List<Int>): List<Int> {
            val cleaned = raw
                .asSequence()
                .filter { it in MIN_PRESET_BPM..MAX_PRESET_BPM }
                .distinct()
                .sorted()
                .take(MAX_PRESET_COUNT)
                .toList()
            return cleaned.ifEmpty { DEFAULT_CADENCE_PRESETS }
        }

        fun parsePresetsCsv(csv: String?): List<Int> {
            if (csv.isNullOrBlank()) return DEFAULT_CADENCE_PRESETS
            val parsed = csv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
            return sanitizePresets(parsed)
        }

        fun formatPresetsCsv(presets: List<Int>): String =
            sanitizePresets(presets).joinToString(",")
    }
}

data class TempoCalculation(
    val playbackRate: Float,
    val effectiveBpm: Double,
    val matchMode: TempoMatchMode,
    val wasClamped: Boolean,
    val adjustedDurationSeconds: Int,
    val percentDelta: Int
)

data class Track(
    val id: String,
    val playlistId: String,
    val position: Int,
    val title: String,
    val artist: String,
    val source: TrackSource,
    val videoId: String? = null,
    val localFilePath: String? = null,
    val durationSeconds: Int = 0,
    val originalBpm: Double? = null,
    val bpmSource: BpmSource = BpmSource.UNRESOLVED,
    val thumbnailUrl: String? = null
)

data class Playlist(
    val id: String,
    val name: String,
    val sourceUrl: String? = null,
    val youtubePlaylistId: String? = null,
    val source: TrackSource,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
    val tracks: List<Track> = emptyList()
)

data class AudioOutputDevice(
    val id: Int,
    val name: String,
    val typeLabel: String
)
