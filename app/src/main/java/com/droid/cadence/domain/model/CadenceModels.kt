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
    val maxSpeed: Float = 1.60f,
    val metronomeEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.REPEAT_ALL,
    val audioSaverMode: Boolean = true
)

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
    val tracks: List<Track> = emptyList()
)

data class AudioOutputDevice(
    val id: Int,
    val name: String,
    val typeLabel: String
)
