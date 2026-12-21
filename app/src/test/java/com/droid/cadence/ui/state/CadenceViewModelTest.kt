package com.droid.cadence.ui.state

import android.net.Uri
import com.droid.cadence.data.local.CadenceRepository
import com.droid.cadence.domain.model.AudioOutputDevice
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.TempoMatchMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.player.LocalAudioEngine
import com.droid.cadence.player.MetronomeController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class CadenceViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepo: FakeCadenceRepository
    private lateinit var fakeAudio: FakeLocalAudioEngine
    private lateinit var fakeMetronome: FakeMetronomeController

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepo = FakeCadenceRepository()
        fakeAudio = FakeLocalAudioEngine()
        fakeMetronome = FakeMetronomeController()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun updateTargetBpm_andToggleHarmonicMatch_recalculatesAllTrackRates() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome)
        advanceUntilIdle()

        vm.importYouTubePlaylist("https://music.youtube.com/playlist?list=PL1234567890")
        advanceUntilIdle()

        val state170 = vm.uiState.value
        assertEquals(170, state170.settings.targetBpm)
        val halfTimeTrack = state170.activePlaylist!!.tracks[1] // 85 BPM
        val calcSmart = state170.tempoFor(halfTimeTrack)
        assertEquals(TempoMatchMode.HALF_TIME, calcSmart.matchMode)
        assertEquals(1.0f, calcSmart.playbackRate, 0.01f)

        // Switch to strict direct mode -> 85 BPM scales directly to 2.00x
        vm.toggleSmartHarmonicMatch(false)
        advanceUntilIdle()
        val calcDirect = vm.uiState.value.tempoFor(halfTimeTrack)
        assertEquals(TempoMatchMode.DIRECT, calcDirect.matchMode)
        assertEquals(2.0f, calcDirect.playbackRate, 0.01f)

        // Step BPM to 180
        vm.updateTargetBpm(180)
        advanceUntilIdle()
        assertEquals(180, vm.uiState.value.settings.targetBpm)
        val track140 = vm.uiState.value.activePlaylist!!.tracks[0] // 140 BPM
        assertEquals(180f / 140f, vm.uiState.value.tempoFor(track140).playbackRate, 0.01f)
    }

    @Test
    fun updateTrackBpm_persistsAndUpdatesActiveAudioEngine() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome, enablePositionTicker = false)
        advanceUntilIdle()

        vm.generateCalibrationTracks()
        advanceUntilIdle()
        val track = vm.uiState.value.activeTrack!!
        vm.togglePlayPause()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isPlaying)

        vm.updateTrackBpm(track.id, 136.0, BpmSource.USER_MANUAL)
        advanceUntilIdle()

        val updated = vm.uiState.value.activeTrack!!
        assertEquals(136.0, updated.originalBpm!!, 0.01)
        assertEquals(170f / 136f, fakeAudio.lastSpeed, 0.01f)
    }

    @Test
    fun scanTrackBpm_resolvesOnlyTargetedTrackAndUpdatesActiveSpeed() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome, enablePositionTicker = false)
        advanceUntilIdle()

        vm.generateCalibrationTracks()
        advanceUntilIdle()
        val firstTrack = vm.uiState.value.activePlaylist!!.tracks[0]
        val secondTrack = vm.uiState.value.activePlaylist!!.tracks[1]
        vm.togglePlayPause()
        advanceUntilIdle()

        // Scan only the first track — FakeCadenceRepository returns 142.0 BPM for single-track scan
        vm.scanTrackBpm(firstTrack.id)
        advanceUntilIdle()

        val tracksAfter = vm.uiState.value.activePlaylist!!.tracks
        assertEquals(142.0, tracksAfter[0].originalBpm!!, 0.01)
        assertEquals(secondTrack.originalBpm!!, tracksAfter[1].originalBpm!!, 0.01)
        assertEquals(170f / 142f, fakeAudio.lastSpeed, 0.01f)
        assertEquals(listOf(firstTrack.id), fakeRepo.singleScannedTrackIds)
    }

    @Test
    fun customizeCadencePresets_addsRemovesSortsAndResets() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome, enablePositionTicker = false)
        advanceUntilIdle()

        assertEquals(listOf(150, 160, 170, 180, 190), vm.uiState.value.settings.cadencePresets)

        vm.addCadencePreset(175)
        advanceUntilIdle()
        assertEquals(listOf(150, 160, 170, 175, 180, 190), vm.uiState.value.settings.cadencePresets)

        vm.removeCadencePreset(150)
        advanceUntilIdle()
        assertEquals(listOf(160, 170, 175, 180, 190), vm.uiState.value.settings.cadencePresets)

        // Cannot remove the very last preset
        listOf(160, 170, 180, 190).forEach { vm.removeCadencePreset(it) }
        vm.removeCadencePreset(175)
        advanceUntilIdle()
        assertEquals(listOf(175), vm.uiState.value.settings.cadencePresets)

        vm.resetCadencePresets()
        advanceUntilIdle()
        assertEquals(CadenceSettings.DEFAULT_CADENCE_PRESETS, vm.uiState.value.settings.cadencePresets)
    }

    @Test
    fun isAudioActivelyPlaying_onlyTrueWhenYouTubeAudioActuallyPlaying() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome, enablePositionTicker = false)
        advanceUntilIdle()

        vm.importYouTubePlaylist("PL1234567890")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isAudioActivelyPlaying)

        // User starts YouTube playback — while loading/buffering, wave stays still
        vm.togglePlayPause()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isPlaying)
        assertFalse(vm.uiState.value.isAudioActivelyPlaying)

        // YouTube reports active audio playing -> soundwave animates
        vm.onYouTubeTelemetry(positionSec = 5, durationSec = 200, playing = true, appliedRate = 1.21f)
        assertTrue(vm.uiState.value.isAudioActivelyPlaying)

        // YouTube pauses or buffers -> soundwave stops immediately
        vm.onYouTubeTelemetry(positionSec = 6, durationSec = 200, playing = false, appliedRate = 1.21f)
        assertFalse(vm.uiState.value.isAudioActivelyPlaying)

        // Resumes playing -> animates again, then Cadence Pause stops it
        vm.onYouTubeTelemetry(positionSec = 8, durationSec = 200, playing = true, appliedRate = 1.21f)
        assertTrue(vm.uiState.value.isAudioActivelyPlaying)
        vm.pausePlayback()
        assertFalse(vm.uiState.value.isAudioActivelyPlaying)
    }

    @Test
    fun multiSelectAndReorderTracks_updatesPlaylistOrderAndDeletion() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome)
        advanceUntilIdle()

        vm.importYouTubePlaylist("PL1234567890")
        advanceUntilIdle()

        val initialTracks = vm.uiState.value.activePlaylist!!.tracks
        assertEquals(3, initialTracks.size)

        // Reorder track 2 to position 0
        vm.moveTrackToPosition(initialTracks[2].id, 0)
        advanceUntilIdle()
        assertEquals(initialTracks[2].id, vm.uiState.value.activePlaylist!!.tracks[0].id)

        // Ctrl-select two tracks and batch delete
        val current = vm.uiState.value.activePlaylist!!.tracks
        vm.handleTrackSelectionClick(current[0].id, ctrlPressed = true, shiftPressed = false)
        vm.handleTrackSelectionClick(current[1].id, ctrlPressed = true, shiftPressed = false)
        assertEquals(2, vm.uiState.value.selectedTrackIds.size)

        vm.deleteSelectedTracks()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.activePlaylist!!.tracks.size)
        assertTrue(vm.uiState.value.selectedTrackIds.isEmpty())
    }

    @Test
    fun tapTempo_updatesPreviewBpm() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome)
        advanceUntilIdle()

        vm.recordTapTempo(1000L)
        val preview = vm.recordTapTempo(1400L) // 150 BPM
        assertNotNull(preview)
        assertEquals(150.0, preview!!, 0.5)
        assertEquals(150.0, vm.uiState.value.tapTempoPreviewBpm!!, 0.5)

        vm.resetTapTempo()
        assertFalse(vm.uiState.value.tapTempoPreviewBpm != null)
    }

    @Test
    fun repeatModes_repeatOneLoopsSameSong_repeatAllWraps_offStopsAtEnd() = runTest {
        val vm = CadenceViewModel(fakeRepo, fakeAudio, fakeMetronome, enablePositionTicker = false)
        advanceUntilIdle()

        vm.generateCalibrationTracks()
        advanceUntilIdle()
        val tracks = vm.uiState.value.activePlaylist!!.tracks
        assertEquals(2, tracks.size)

        // Repeat One: completing track 0 replays track 0
        vm.setRepeatMode(RepeatMode.REPEAT_ONE)
        vm.selectTrack(tracks[0].id, autoPlay = true)
        advanceUntilIdle()
        vm.onTrackCompleted()
        advanceUntilIdle()
        assertEquals(tracks[0].id, vm.uiState.value.activeTrackId)
        assertTrue(vm.uiState.value.isPlaying)

        // Repeat All: completing last track wraps back to track 0
        vm.setRepeatMode(RepeatMode.REPEAT_ALL)
        vm.selectTrack(tracks[1].id, autoPlay = true)
        advanceUntilIdle()
        vm.onTrackCompleted()
        advanceUntilIdle()
        assertEquals(tracks[0].id, vm.uiState.value.activeTrackId)
        assertTrue(vm.uiState.value.isPlaying)

        // Repeat Off: completing last track pauses playback
        vm.setRepeatMode(RepeatMode.OFF)
        vm.selectTrack(tracks[1].id, autoPlay = true)
        advanceUntilIdle()
        vm.onTrackCompleted()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isPlaying)
    }

    @Test
    fun youtubePlayback_keepsMediaPlaybackForegroundServiceActive() = runTest {
        var serviceUpdateCount = 0
        var lastServicePlaying = false
        var lastManageAudioFocus = true
        var serviceStopped = false
        val vm = CadenceViewModel(
            repository = fakeRepo,
            localAudioEngine = fakeAudio,
            metronome = fakeMetronome,
            enablePositionTicker = false,
            onForegroundServiceUpdate = { _, _, _, _, playing, _, _, manageFocus ->
                serviceUpdateCount++
                lastServicePlaying = playing
                lastManageAudioFocus = manageFocus
            },
            onForegroundServiceStop = {
                serviceStopped = true
            }
        )
        advanceUntilIdle()

        vm.importYouTubePlaylist("PL1234567890")
        advanceUntilIdle()
        vm.togglePlayPause()
        advanceUntilIdle()

        assertTrue("Foreground service must start for YouTube playback", serviceUpdateCount >= 1)
        assertTrue(lastServicePlaying)
        assertFalse("Service must NOT request AudioFocus for YouTube WebView (prevents focus ping-pong stutter)", lastManageAudioFocus)
        assertFalse("Foreground service must NOT be stopped during YouTube playback", serviceStopped)

        vm.pausePlayback()
        advanceUntilIdle()
        assertFalse(lastServicePlaying)
    }
}

class FakeCadenceRepository : CadenceRepository {
    var settings = CadenceSettings()
    val playlists = mutableListOf<Playlist>()

    override suspend fun loadSettings(): CadenceSettings = settings
    override suspend fun saveSettings(settings: CadenceSettings) {
        this.settings = settings
    }

    override suspend fun loadPlaylists(): List<Playlist> = playlists.toList()

    override suspend fun importYouTubePlaylist(urlOrId: String, appendToPlaylistId: String?): Playlist {
        val plId = "yt_fake_${playlists.size + 1}"
        val pl = Playlist(
            id = plId,
            name = "Morning 10K Tempo",
            sourceUrl = urlOrId,
            youtubePlaylistId = "PL1234567890",
            source = TrackSource.YOUTUBE_MUSIC,
            tracks = listOf(
                Track("${plId}_1", plId, 0, "Electric Stride", "Runner Synth", TrackSource.YOUTUBE_MUSIC, "vid1", null, 210, null, BpmSource.UNRESOLVED),
                Track("${plId}_2", plId, 1, "Half-Time Groove", "Bass Collective", TrackSource.YOUTUBE_MUSIC, "vid2", null, 190, null, BpmSource.UNRESOLVED),
                Track("${plId}_3", plId, 2, "Finish Line Kick", "Pulse Crew", TrackSource.YOUTUBE_MUSIC, "vid3", null, 200, 155.0, BpmSource.REMOTE_API)
            )
        )
        playlists.add(0, pl)
        return pl
    }

    val singleScannedTrackIds = mutableListOf<String>()

    override suspend fun resolveMissingBpms(
        playlistId: String,
        forceRescan: Boolean,
        onTrackUpdated: (Track) -> Unit
    ): Playlist? {
        val idx = playlists.indexOfFirst { it.id == playlistId }
        if (idx < 0) return null
        val pl = playlists[idx]
        val bpms = listOf(140.0, 85.0, 155.0)
        val updated = pl.tracks.mapIndexed { i, t ->
            if (t.originalBpm == null) {
                val u = t.copy(originalBpm = bpms.getOrElse(i) { 130.0 }, bpmSource = BpmSource.REMOTE_API)
                onTrackUpdated(u)
                u
            } else {
                t
            }
        }
        val next = pl.copy(tracks = updated)
        playlists[idx] = next
        return next
    }

    override suspend fun resolveTrackBpm(trackId: String, forceRescan: Boolean): Track? {
        singleScannedTrackIds += trackId
        var resolvedTrack: Track? = null
        playlists.replaceAll { pl ->
            pl.copy(
                tracks = pl.tracks.map { t ->
                    if (t.id == trackId) {
                        val updated = t.copy(originalBpm = 142.0, bpmSource = BpmSource.ON_DEVICE_DSP)
                        resolvedTrack = updated
                        updated
                    } else {
                        t
                    }
                }
            )
        }
        return resolvedTrack
    }

    override suspend fun importLocalAudioFile(localFile: File, displayName: String, targetPlaylistId: String?): Pair<Playlist, Track> {
        val plId = targetPlaylistId ?: "local_1"
        val existing = playlists.firstOrNull { it.id == plId }
        val trk = Track(
            id = "local_t_${System.nanoTime()}",
            playlistId = plId,
            position = existing?.tracks?.size ?: 0,
            title = displayName.substringBeforeLast('.'),
            artist = "Local Audio",
            source = TrackSource.LOCAL_AUDIO,
            localFilePath = localFile.absolutePath,
            durationSeconds = 180,
            originalBpm = 132.0,
            bpmSource = BpmSource.ON_DEVICE_DSP
        )
        val next = existing?.copy(tracks = existing.tracks + trk)
            ?: Playlist(plId, "Local Running Tracks", source = TrackSource.LOCAL_AUDIO, tracks = listOf(trk))
        playlists.removeAll { it.id == plId }
        playlists.add(0, next)
        return next to trk
    }

    override suspend fun copyUriToAppStorageAndImport(uri: Uri, targetPlaylistId: String?): Pair<Playlist, Track> {
        return importLocalAudioFile(File("/tmp/fake.wav"), uri.lastPathSegment ?: "dropped.wav", targetPlaylistId)
    }

    override suspend fun generateCalibrationPlaylist(): Playlist {
        val plId = "cal_1"
        val pl = Playlist(
            id = plId,
            name = "Cadence Calibration Loops",
            source = TrackSource.LOCAL_AUDIO,
            tracks = listOf(
                Track("cal_t1", plId, 0, "Calibration 128", "On-Device Pulse", TrackSource.LOCAL_AUDIO, null, "/tmp/c128.wav", 18, 128.0, BpmSource.ON_DEVICE_DSP),
                Track("cal_t2", plId, 1, "Calibration 85", "On-Device Pulse", TrackSource.LOCAL_AUDIO, null, "/tmp/c85.wav", 18, 85.0, BpmSource.ON_DEVICE_DSP)
            )
        )
        playlists.add(0, pl)
        return pl
    }

    override suspend fun updateTrackBpm(trackId: String, bpm: Double, source: BpmSource) {
        playlists.replaceAll { pl ->
            pl.copy(tracks = pl.tracks.map { t -> if (t.id == trackId) t.copy(originalBpm = bpm, bpmSource = source) else t })
        }
    }

    override suspend fun reorderTracks(playlistId: String, orderedTrackIds: List<String>) {
        playlists.replaceAll { pl ->
            if (pl.id != playlistId) pl else {
                val map = pl.tracks.associateBy { it.id }
                pl.copy(tracks = orderedTrackIds.mapIndexedNotNull { i, id -> map[id]?.copy(position = i) })
            }
        }
    }

    override suspend fun deleteTrack(trackId: String) {
        playlists.replaceAll { pl -> pl.copy(tracks = pl.tracks.filterNot { it.id == trackId }) }
    }

    override suspend fun deletePlaylist(playlistId: String) {
        playlists.removeAll { it.id == playlistId }
    }

    override suspend fun exportSnapshotJson(): String = "{}"
    override suspend fun importSnapshotJson(json: String): Int = 0
}

class FakeLocalAudioEngine : LocalAudioEngine {
    var playing = false
    var lastSpeed = 1.0f
    var lastPreservePitch = true
    var positionMs = 0
    var durMs = 180_000

    override fun playFile(
        filePath: String,
        speed: Float,
        preservePitch: Boolean,
        onPrepared: (durationMs: Int) -> Unit,
        onCompletion: () -> Unit,
        onError: (String) -> Unit
    ) {
        playing = true
        lastSpeed = speed
        lastPreservePitch = preservePitch
        onPrepared(durMs)
    }

    override fun pause() { playing = false }
    override fun resume() { playing = true }
    override fun stop() { playing = false; positionMs = 0 }
    override fun seekTo(positionMs: Int) { this.positionMs = positionMs }
    override fun updateTempo(speed: Float, preservePitch: Boolean) {
        lastSpeed = speed
        lastPreservePitch = preservePitch
    }
    override fun currentPositionMs(): Int = positionMs
    override fun durationMs(): Int = durMs
    override fun isPlaying(): Boolean = playing
    override fun listOutputDevices(): List<AudioOutputDevice> = listOf(
        AudioOutputDevice(1, "Built-in Speaker", "Speaker"),
        AudioOutputDevice(2, "Running Earbuds", "Bluetooth Audio")
    )
    override fun selectOutputDevice(deviceId: Int?): Boolean = true
    override fun release() { playing = false }
}

class FakeMetronomeController : MetronomeController {
    var startedBpm: Int? = null
    override fun start(bpm: Int) { startedBpm = bpm }
    override fun updateBpm(bpm: Int) { if (startedBpm != null) startedBpm = bpm }
    override fun stop() { startedBpm = null }
}
