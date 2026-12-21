package com.droid.cadence.data.local

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.droid.cadence.data.youtube.RemoteBpmLookupService
import com.droid.cadence.data.youtube.YouTubePlaylistImporter
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.domain.tempo.AudioBpmAnalyzer
import com.droid.cadence.domain.tempo.CalibrationWavGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

interface CadenceRepository {
    suspend fun loadSettings(): CadenceSettings
    suspend fun saveSettings(settings: CadenceSettings)
    suspend fun loadPlaylists(): List<Playlist>
    suspend fun importYouTubePlaylist(urlOrId: String, appendToPlaylistId: String? = null): Playlist
    suspend fun resolveMissingBpms(
        playlistId: String,
        forceRescan: Boolean = false,
        onTrackUpdated: (Track) -> Unit
    ): Playlist?
    suspend fun resolveTrackBpm(trackId: String, forceRescan: Boolean = true): Track?

    suspend fun importLocalAudioFile(
        localFile: File,
        displayName: String,
        targetPlaylistId: String?
    ): Pair<Playlist, Track>

    suspend fun copyUriToAppStorageAndImport(
        uri: Uri,
        targetPlaylistId: String?
    ): Pair<Playlist, Track>

    suspend fun generateCalibrationPlaylist(): Playlist
    suspend fun updateTrackBpm(trackId: String, bpm: Double, source: BpmSource)
    suspend fun reorderTracks(playlistId: String, orderedTrackIds: List<String>)
    suspend fun reorderPlaylists(orderedPlaylistIds: List<String>)
    suspend fun renamePlaylist(playlistId: String, newName: String)
    suspend fun deleteTrack(trackId: String)
    suspend fun deletePlaylist(playlistId: String)
    suspend fun exportSnapshotJson(): String
    suspend fun importSnapshotJson(json: String): Int
}

class DefaultCadenceRepository(
    private val context: Context,
    private val db: CadenceDatabaseHelper,
    private val playlistImporter: YouTubePlaylistImporter,
    private val bpmLookupService: RemoteBpmLookupService
) : CadenceRepository {

    override suspend fun loadSettings(): CadenceSettings = withContext(Dispatchers.IO) {
        db.loadSettings()
    }

    override suspend fun saveSettings(settings: CadenceSettings) = withContext(Dispatchers.IO) {
        db.saveSettings(settings)
    }

    override suspend fun loadPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        db.loadPlaylists()
    }

    override suspend fun importYouTubePlaylist(
        urlOrId: String,
        appendToPlaylistId: String?
    ): Playlist = withContext(Dispatchers.IO) {
        val parsed = playlistImporter.fetchPlaylist(urlOrId)
        val existingTarget = appendToPlaylistId?.let { targetId ->
            db.loadPlaylists().firstOrNull { it.id == targetId }
        }

        if (existingTarget != null) {
            val startPos = existingTarget.tracks.size
            val appended = parsed.tracks.mapIndexed { idx, item ->
                val cacheKey = cacheKeyFor(item.title, item.artist)
                val cached = db.getCachedBpm(cacheKey)
                Track(
                    id = "${existingTarget.id}_${item.videoId}_${System.currentTimeMillis()}_$idx",
                    playlistId = existingTarget.id,
                    position = startPos + idx,
                    title = item.title,
                    artist = item.artist,
                    source = TrackSource.YOUTUBE_MUSIC,
                    videoId = item.videoId,
                    durationSeconds = item.durationSeconds,
                    originalBpm = cached,
                    bpmSource = if (cached != null) BpmSource.REMOTE_API else BpmSource.UNRESOLVED,
                    thumbnailUrl = item.thumbnailUrl
                )
            }
            appended.forEach { db.addTrackToPlaylist(it) }
            return@withContext db.loadPlaylists().first { it.id == existingTarget.id }
        }

        val playlistId = "yt_${parsed.playlistId}_${System.currentTimeMillis()}"
        val tracks = parsed.tracks.mapIndexed { idx, item ->
            val cacheKey = cacheKeyFor(item.title, item.artist)
            val cached = db.getCachedBpm(cacheKey)
            Track(
                id = "${playlistId}_${item.videoId}_$idx",
                playlistId = playlistId,
                position = idx,
                title = item.title,
                artist = item.artist,
                source = TrackSource.YOUTUBE_MUSIC,
                videoId = item.videoId,
                durationSeconds = item.durationSeconds,
                originalBpm = cached,
                bpmSource = if (cached != null) BpmSource.REMOTE_API else BpmSource.UNRESOLVED,
                thumbnailUrl = item.thumbnailUrl
            )
        }
        val playlist = Playlist(
            id = playlistId,
            name = parsed.title,
            sourceUrl = urlOrId.trim(),
            youtubePlaylistId = parsed.playlistId,
            source = TrackSource.YOUTUBE_MUSIC,
            createdAtMillis = System.currentTimeMillis(),
            tracks = tracks
        )
        db.upsertPlaylist(playlist)
        playlist
    }

    override suspend fun resolveMissingBpms(
        playlistId: String,
        forceRescan: Boolean,
        onTrackUpdated: (Track) -> Unit
    ): Playlist? = withContext(Dispatchers.IO) {
        if (forceRescan) {
            db.clearBpmCache()
            db.clearAutoDetectedBpmsForPlaylist(playlistId)
        }
        val current = db.loadPlaylists().firstOrNull { it.id == playlistId } ?: return@withContext null
        // Limit to 2 concurrent decoders to prevent SoC thermal spikes and high battery drain
        val semaphore = Semaphore(2)
        val previewCacheDir = File(context.cacheDir, "bpm_previews").apply { mkdirs() }

        val updatedTracks = coroutineScope {
            current.tracks.map { track ->
                async(Dispatchers.IO) {
                    if (track.originalBpm != null) {
                        track
                    } else {
                        semaphore.withPermit {
                            val resolved: Pair<Double, BpmSource>? = when (track.source) {
                                TrackSource.YOUTUBE_MUSIC -> {
                                    val key = cacheKeyFor(track.title, track.artist)
                                    val cached = db.getCachedBpm(key)
                                    if (cached != null) {
                                        cached to BpmSource.REMOTE_API
                                    } else {
                                        bpmLookupService.lookupBpm(
                                            title = track.title,
                                            artist = track.artist,
                                            cacheDir = previewCacheDir,
                                            analyzeAudioFile = AudioBpmAnalyzer::analyzeAudioFile
                                        )?.let { result ->
                                            db.putCachedBpm(key, result.bpm)
                                            result.bpm to result.source
                                        }
                                    }
                                }
                                TrackSource.LOCAL_AUDIO -> {
                                    track.localFilePath?.let { path ->
                                        AudioBpmAnalyzer.analyzeAudioFile(path)?.let { it to BpmSource.ON_DEVICE_DSP }
                                    }
                                }
                            }
                            if (resolved != null) {
                                db.updateTrackBpm(track.id, resolved.first, resolved.second)
                                val updated = track.copy(originalBpm = resolved.first, bpmSource = resolved.second)
                                onTrackUpdated(updated)
                                updated
                            } else {
                                track
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        current.copy(tracks = updatedTracks)
    }

    override suspend fun resolveTrackBpm(
        trackId: String,
        forceRescan: Boolean
    ): Track? = withContext(Dispatchers.IO) {
        val track = db.loadPlaylists()
            .asSequence()
            .flatMap { it.tracks.asSequence() }
            .firstOrNull { it.id == trackId }
            ?: return@withContext null

        val previewCacheDir = File(context.cacheDir, "bpm_previews").apply { mkdirs() }
        val resolved: Pair<Double, BpmSource>? = when (track.source) {
            TrackSource.YOUTUBE_MUSIC -> {
                val key = cacheKeyFor(track.title, track.artist)
                val cached = if (forceRescan) null else db.getCachedBpm(key)
                if (cached != null) {
                    cached to BpmSource.REMOTE_API
                } else {
                    bpmLookupService.lookupBpm(
                        title = track.title,
                        artist = track.artist,
                        cacheDir = previewCacheDir,
                        analyzeAudioFile = AudioBpmAnalyzer::analyzeAudioFile
                    )?.let { result ->
                        db.putCachedBpm(key, result.bpm)
                        result.bpm to result.source
                    }
                }
            }
            TrackSource.LOCAL_AUDIO -> {
                track.localFilePath?.let { path ->
                    AudioBpmAnalyzer.analyzeAudioFile(path)?.let { it to BpmSource.ON_DEVICE_DSP }
                }
            }
        }

        if (resolved != null) {
            db.updateTrackBpm(track.id, resolved.first, resolved.second)
            track.copy(originalBpm = resolved.first, bpmSource = resolved.second)
        } else {
            null
        }
    }

    override suspend fun copyUriToAppStorageAndImport(
        uri: Uri,
        targetPlaylistId: String?
    ): Pair<Playlist, Track> = withContext(Dispatchers.IO) {
        val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
        val displayName = resolveDisplayName(uri) ?: "track_${System.currentTimeMillis()}.audio"
        val ext = displayName.substringAfterLast('.', "wav").take(8)
        val safeBase = displayName.substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(40)
            .ifBlank { "audio" }
        val destFile = File(audioDir, "${safeBase}_${UUID.randomUUID().toString().take(8)}.$ext")

        var copiedBytes = 0L
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to read dropped or selected audio file.")
            stream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copiedBytes += read
                    }
                    output.flush()
                }
            }
            if (copiedBytes <= 0L) {
                destFile.delete()
                throw IllegalStateException("Audio file was empty (0 bytes).")
            }
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            throw e
        }

        importLocalAudioFile(destFile, displayName, targetPlaylistId)
    }

    override suspend fun importLocalAudioFile(
        localFile: File,
        displayName: String,
        targetPlaylistId: String?
    ): Pair<Playlist, Track> = withContext(Dispatchers.IO) {
        val playlists = db.loadPlaylists()
        val existingLocal = playlists.firstOrNull { it.id == targetPlaylistId }
            ?: playlists.firstOrNull { it.source == TrackSource.LOCAL_AUDIO }

        val playlist = existingLocal ?: Playlist(
            id = "local_${System.currentTimeMillis()}",
            name = "Local Running Tracks",
            source = TrackSource.LOCAL_AUDIO,
            createdAtMillis = System.currentTimeMillis(),
            tracks = emptyList()
        ).also { db.upsertPlaylist(it) }

        val metadata = extractLocalMetadata(localFile, displayName)
        val detectedBpm = AudioBpmAnalyzer.analyzeAudioFile(localFile.absolutePath)

        val track = Track(
            id = "trk_${UUID.randomUUID()}",
            playlistId = playlist.id,
            position = playlist.tracks.size,
            title = metadata.title,
            artist = metadata.artist,
            source = TrackSource.LOCAL_AUDIO,
            localFilePath = localFile.absolutePath,
            durationSeconds = metadata.durationSeconds,
            originalBpm = detectedBpm,
            bpmSource = if (detectedBpm != null) BpmSource.ON_DEVICE_DSP else BpmSource.UNRESOLVED
        )
        db.addTrackToPlaylist(track)
        val refreshed = db.loadPlaylists().first { it.id == playlist.id }
        refreshed to track
    }

    override suspend fun generateCalibrationPlaylist(): Playlist = withContext(Dispatchers.IO) {
        val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
        val specs = listOf(
            Triple("Cadence Calibration 128", "On-Device Pulse · 128 BPM", 128.0),
            Triple("Tempo Stride Pulse 145", "On-Device Pulse · 145 BPM", 145.0),
            Triple("Half-Time Groove 85", "On-Device Pulse · 85 BPM", 85.0),
            Triple("Race Pace Pulse 162", "On-Device Pulse · 162 BPM", 162.0)
        )
        val playlistId = "calibration_${System.currentTimeMillis()}"
        val tracks = specs.mapIndexed { idx, (title, artist, bpm) ->
            val file = File(audioDir, "calibration_${bpm.toInt()}_bpm.wav")
            val pcm = CalibrationWavGenerator.generateDrumLoopPcm(bpm = bpm, durationSeconds = 18)
            CalibrationWavGenerator.writeMonoPcmWav(file, pcm, sampleRate = 22050)
            val analyzed = AudioBpmAnalyzer.analyzeAudioFile(file.absolutePath) ?: bpm
            Track(
                id = "${playlistId}_t$idx",
                playlistId = playlistId,
                position = idx,
                title = title,
                artist = artist,
                source = TrackSource.LOCAL_AUDIO,
                localFilePath = file.absolutePath,
                durationSeconds = 18,
                originalBpm = analyzed,
                bpmSource = BpmSource.ON_DEVICE_DSP
            )
        }
        val playlist = Playlist(
            id = playlistId,
            name = "Cadence Calibration Loops",
            source = TrackSource.LOCAL_AUDIO,
            createdAtMillis = System.currentTimeMillis(),
            tracks = tracks
        )
        db.upsertPlaylist(playlist)
        playlist
    }

    override suspend fun updateTrackBpm(trackId: String, bpm: Double, source: BpmSource) =
        withContext(Dispatchers.IO) {
            db.updateTrackBpm(trackId, bpm, source)
        }

    override suspend fun reorderTracks(playlistId: String, orderedTrackIds: List<String>) =
        withContext(Dispatchers.IO) {
            db.updateTrackOrder(playlistId, orderedTrackIds)
        }

    override suspend fun reorderPlaylists(orderedPlaylistIds: List<String>) =
        withContext(Dispatchers.IO) {
            db.updatePlaylistOrder(orderedPlaylistIds)
        }

    override suspend fun renamePlaylist(playlistId: String, newName: String) =
        withContext(Dispatchers.IO) {
            db.renamePlaylist(playlistId, newName)
        }

    override suspend fun deleteTrack(trackId: String) = withContext(Dispatchers.IO) {
        db.deleteTrack(trackId)
    }

    override suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        db.deletePlaylist(playlistId)
    }

    override suspend fun exportSnapshotJson(): String = withContext(Dispatchers.IO) {
        db.exportSnapshotJson()
    }

    override suspend fun importSnapshotJson(json: String): Int = withContext(Dispatchers.IO) {
        db.importSnapshotJson(json)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: uri.lastPathSegment
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    private data class AudioMeta(val title: String, val artist: String, val durationSeconds: Int)

    private fun extractLocalMetadata(file: File, fallbackName: String): AudioMeta {
        val cleanFallback = fallbackName.substringBeforeLast('.').ifBlank { file.nameWithoutExtension }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: cleanFallback
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "Local Audio"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val durationSec = if (durationMs > 0) (durationMs / 1000L).toInt() else estimateWavDuration(file)
            AudioMeta(title, artist, durationSec)
        } catch (_: Exception) {
            AudioMeta(cleanFallback, "Local Audio", estimateWavDuration(file))
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun estimateWavDuration(file: File): Int {
        if (!file.name.endsWith(".wav", ignoreCase = true) || file.length() <= 44) return 0
        val wav = AudioBpmAnalyzer.readPcmWav(file) ?: return 0
        return (wav.first.size / wav.second.coerceAtLeast(1)).coerceAtLeast(1)
    }

    private fun cacheKeyFor(title: String, artist: String): String =
        "${artist.lowercase(Locale.US).trim()}::${title.lowercase(Locale.US).trim()}"
}
