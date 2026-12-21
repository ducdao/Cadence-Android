package com.droid.cadence.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.droid.cadence.data.local.CadenceRepository
import com.droid.cadence.data.youtube.YouTubePlaylistParser
import com.droid.cadence.domain.model.AudioOutputDevice
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.TempoCalculation
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.domain.tempo.TapTempoCalculator
import com.droid.cadence.domain.tempo.TempoEngine
import com.droid.cadence.player.LocalAudioEngine
import com.droid.cadence.player.MetronomeController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class CadenceUiState(
    val settings: CadenceSettings = CadenceSettings(),
    val playlists: List<Playlist> = emptyList(),
    val activePlaylistId: String? = null,
    val activeTrackId: String? = null,
    val isPlaying: Boolean = false,
    val isYouTubeActivelyPlaying: Boolean = false,
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val appliedWebRate: Float? = null,
    val seekSignal: Pair<Long, Int>? = null,
    val isImporting: Boolean = false,
    val importSuccessVersion: Int = 0,
    val isResolvingBpms: Boolean = false,
    val scanningTrackId: String? = null,
    val bpmResolvedCount: Int = 0,
    val bpmTotalCount: Int = 0,
    val isOffline: Boolean = false,
    val selectedTrackIds: Set<String> = emptySet(),
    val audioOutputDevices: List<AudioOutputDevice> = emptyList(),
    val selectedAudioDeviceId: Int? = null,
    val tapTempoPreviewBpm: Double? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val activePlaylist: Playlist?
        get() = playlists.firstOrNull { it.id == activePlaylistId } ?: playlists.firstOrNull()

    val activeTrack: Track?
        get() = activePlaylist?.tracks?.firstOrNull { it.id == activeTrackId }
            ?: activePlaylist?.tracks?.firstOrNull()

    val isAudioActivelyPlaying: Boolean
        get() = when (activeTrack?.source) {
            TrackSource.YOUTUBE_MUSIC -> isPlaying && isYouTubeActivelyPlaying
            TrackSource.LOCAL_AUDIO -> isPlaying
            null -> false
        }

    fun tempoFor(track: Track): TempoCalculation =
        TempoEngine.calculate(track.originalBpm, track.durationSeconds, settings)

    val totalOriginalSeconds: Int
        get() = activePlaylist?.tracks?.sumOf { it.durationSeconds } ?: 0

    val totalAdjustedSeconds: Int
        get() = activePlaylist?.tracks?.sumOf { tempoFor(it).adjustedDurationSeconds } ?: 0
}

class CadenceViewModel(
    private val repository: CadenceRepository,
    private val localAudioEngine: LocalAudioEngine,
    private val metronome: MetronomeController,
    private val enablePositionTicker: Boolean = true,
    private val onForegroundServiceUpdate: (
        title: String,
        artist: String,
        targetBpm: Int,
        speed: Float,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        manageAudioFocus: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    private val onForegroundServiceStop: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(CadenceUiState())
    val uiState: StateFlow<CadenceUiState> = _uiState.asStateFlow()

    private val tapTempoCalculator = TapTempoCalculator()
    private var positionTickerJob: Job? = null
    private var settingsPersistJob: Job? = null
    private var bpmResolveJob: Job? = null
    private var isAppInForeground: Boolean = true
    private var lastAnchorTrackId: String? = null

    init {
        viewModelScope.launch {
            val savedSettings = repository.loadSettings()
            val savedPlaylists = repository.loadPlaylists()
            val firstPlaylist = savedPlaylists.firstOrNull()
            val devices = runCatching { localAudioEngine.listOutputDevices() }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    settings = savedSettings,
                    playlists = savedPlaylists,
                    activePlaylistId = firstPlaylist?.id,
                    activeTrackId = firstPlaylist?.tracks?.firstOrNull()?.id,
                    audioOutputDevices = devices
                )
            }
        }
    }

    fun setOfflineState(offline: Boolean) {
        _uiState.update { it.copy(isOffline = offline) }
    }

    fun setAppForegroundState(inForeground: Boolean) {
        isAppInForeground = inForeground
        if (!inForeground) {
            // Stop local audio UI progress ticker while app is backgrounded to avoid CPU wakeups
            positionTickerJob?.cancel()
            positionTickerJob = null
        } else {
            val state = _uiState.value
            if (state.isPlaying && state.activeTrack?.source == TrackSource.LOCAL_AUDIO) {
                startLocalPositionTicker()
            }
        }
    }

    fun toggleAudioSaverMode(enabled: Boolean) {
        applySettingsUpdate(_uiState.value.settings.copy(audioSaverMode = enabled))
    }

    fun refreshAudioDevices() {
        val devices = runCatching { localAudioEngine.listOutputDevices() }.getOrDefault(emptyList())
        _uiState.update { it.copy(audioOutputDevices = devices) }
    }

    fun selectAudioOutputDevice(deviceId: Int?) {
        localAudioEngine.selectOutputDevice(deviceId)
        _uiState.update {
            it.copy(
                selectedAudioDeviceId = deviceId,
                statusMessage = if (deviceId == null) "Using default audio output" else "Audio output updated"
            )
        }
    }

    fun updateTargetBpm(bpm: Int) {
        val clamped = bpm.coerceIn(TempoEngine.MIN_TARGET_BPM, TempoEngine.MAX_TARGET_BPM)
        val updatedSettings = _uiState.value.settings.copy(targetBpm = clamped)
        applySettingsUpdate(updatedSettings)
    }

    fun stepTargetBpm(delta: Int) {
        updateTargetBpm(_uiState.value.settings.targetBpm + delta)
    }

    fun toggleSmartHarmonicMatch(enabled: Boolean) {
        val current = _uiState.value.settings
        val updated = current.copy(
            smartHarmonicMatch = enabled,
            minSpeed = if (enabled) 0.70f else 0.50f,
            maxSpeed = if (enabled) 1.60f else 2.00f
        )
        applySettingsUpdate(updated)
    }

    fun togglePreservePitch(enabled: Boolean) {
        applySettingsUpdate(_uiState.value.settings.copy(preservePitch = enabled))
    }

    fun updateSpeedBounds(minSpeed: Float, maxSpeed: Float) {
        val safeMin = minSpeed.coerceIn(0.50f, 0.95f)
        val safeMax = maxSpeed.coerceIn(1.10f, 2.00f)
        applySettingsUpdate(_uiState.value.settings.copy(minSpeed = safeMin, maxSpeed = safeMax))
    }

    fun toggleMetronome(enabled: Boolean) {
        val updated = _uiState.value.settings.copy(metronomeEnabled = enabled)
        applySettingsUpdate(updated)
        if (enabled && _uiState.value.isPlaying) {
            metronome.start(updated.targetBpm)
        } else {
            metronome.stop()
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        applySettingsUpdate(_uiState.value.settings.copy(repeatMode = mode))
        val label = when (mode) {
            RepeatMode.OFF -> "Repeat off"
            RepeatMode.REPEAT_ONE -> "Repeating current song"
            RepeatMode.REPEAT_ALL -> "Repeating playlist"
        }
        _uiState.update { it.copy(statusMessage = label) }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.settings.repeatMode) {
            RepeatMode.OFF -> RepeatMode.REPEAT_ONE
            RepeatMode.REPEAT_ONE -> RepeatMode.REPEAT_ALL
            RepeatMode.REPEAT_ALL -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun toggleRepeatSong() {
        val current = _uiState.value.settings.repeatMode
        val next = if (current == RepeatMode.REPEAT_ONE) RepeatMode.REPEAT_ALL else RepeatMode.REPEAT_ONE
        setRepeatMode(next)
    }

    fun addCadencePreset(bpm: Int) {
        if (bpm !in CadenceSettings.MIN_PRESET_BPM..CadenceSettings.MAX_PRESET_BPM) {
            _uiState.update {
                it.copy(errorMessage = "Enter a BPM between ${CadenceSettings.MIN_PRESET_BPM} and ${CadenceSettings.MAX_PRESET_BPM}.")
            }
            return
        }
        val current = _uiState.value.settings
        if (bpm in current.cadencePresets) {
            _uiState.update { it.copy(statusMessage = "$bpm BPM is already in your Queue presets.") }
            return
        }
        if (current.cadencePresets.size >= CadenceSettings.MAX_PRESET_COUNT) {
            _uiState.update {
                it.copy(statusMessage = "Maximum ${CadenceSettings.MAX_PRESET_COUNT} Queue presets reached — tap one to remove it first.")
            }
            return
        }
        val next = CadenceSettings.sanitizePresets(current.cadencePresets + bpm)
        applySettingsUpdate(current.copy(cadencePresets = next))
        _uiState.update { it.copy(statusMessage = "Added $bpm BPM to Queue presets.") }
    }

    fun removeCadencePreset(bpm: Int) {
        val current = _uiState.value.settings
        if (current.cadencePresets.size <= 1) {
            _uiState.update { it.copy(statusMessage = "Keep at least one BPM preset on the Queue tab.") }
            return
        }
        val next = current.cadencePresets.filterNot { it == bpm }
        if (next.size == current.cadencePresets.size) return
        applySettingsUpdate(current.copy(cadencePresets = next))
        _uiState.update { it.copy(statusMessage = "Removed $bpm BPM preset.") }
    }

    fun resetCadencePresets() {
        val current = _uiState.value.settings
        applySettingsUpdate(current.copy(cadencePresets = CadenceSettings.DEFAULT_CADENCE_PRESETS))
        _uiState.update { it.copy(statusMessage = "Reset Queue BPM presets to defaults.") }
    }

    private fun applySettingsUpdate(newSettings: CadenceSettings) {
        _uiState.update { it.copy(settings = newSettings) }
        metronome.updateBpm(newSettings.targetBpm)
        val state = _uiState.value
        val active = state.activeTrack
        if (active != null && state.isPlaying && active.source == TrackSource.LOCAL_AUDIO) {
            val calc = TempoEngine.calculate(active.originalBpm, active.durationSeconds, newSettings)
            localAudioEngine.updateTempo(calc.playbackRate, newSettings.preservePitch)
        }
        // Debounce SQLite disk writes & foreground notification IPC during rapid slider drags
        settingsPersistJob?.cancel()
        settingsPersistJob = viewModelScope.launch {
            delay(250L)
            repository.saveSettings(newSettings)
            val latest = _uiState.value
            val latestTrack = latest.activeTrack
            if (latestTrack != null && latest.isPlaying) {
                val calc = TempoEngine.calculate(latestTrack.originalBpm, latestTrack.durationSeconds, newSettings)
                notifyService(latestTrack, newSettings, calc.playbackRate, true)
            }
        }
    }

    fun importYouTubePlaylist(rawUrlOrId: String, appendToCurrent: Boolean = false) {
        val trimmed = rawUrlOrId.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Paste any YouTube or YouTube Music link.") }
            return
        }
        val targetAppendId = if (appendToCurrent) _uiState.value.activePlaylist?.id else null
        val requestedVideoId = YouTubePlaylistParser.extractVideoId(trimmed)
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, errorMessage = null, statusMessage = "Fetching YouTube tracks…") }
            try {
                val imported = repository.importYouTubePlaylist(trimmed, targetAppendId)
                val all = repository.loadPlaylists()
                val preferredTrack = if (targetAppendId != null) {
                    imported.tracks.lastOrNull()
                } else {
                    requestedVideoId?.let { vid -> imported.tracks.firstOrNull { it.videoId == vid } }
                        ?: imported.tracks.firstOrNull()
                }
                val summary = if (targetAppendId != null) {
                    "Added to \"${imported.name}\" (${imported.tracks.size} tracks). Detecting BPM…"
                } else {
                    "Imported \"${imported.name}\" (${imported.tracks.size} ${if (imported.tracks.size == 1) "song" else "tracks"}). Detecting BPM…"
                }
                _uiState.update {
                    it.copy(
                        playlists = all,
                        activePlaylistId = imported.id,
                        activeTrackId = preferredTrack?.id,
                        selectedTrackIds = emptySet(),
                        isImporting = false,
                        importSuccessVersion = it.importSuccessVersion + 1,
                        statusMessage = summary
                    )
                }
                resolvePlaylistBpms(imported.id)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        errorMessage = e.message ?: "Could not import YouTube link."
                    )
                }
            }
        }
    }

    fun resolvePlaylistBpms(playlistId: String, forceRescan: Boolean = false) {
        val targetPlaylist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val toAnalyzeCount = if (forceRescan) {
            targetPlaylist.tracks.count { it.bpmSource != BpmSource.USER_MANUAL && it.bpmSource != BpmSource.USER_TAP }
        } else {
            targetPlaylist.tracks.count { it.originalBpm == null }
        }
        if (toAnalyzeCount == 0) {
            _uiState.update { it.copy(statusMessage = "All tracks already have BPM values.") }
            return
        }
        bpmResolveJob?.cancel()
        bpmResolveJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResolvingBpms = true,
                    bpmResolvedCount = 0,
                    bpmTotalCount = toAnalyzeCount
                )
            }
            var resolved = 0
            repository.resolveMissingBpms(playlistId, forceRescan = forceRescan) { updatedTrack ->
                resolved++
                _uiState.update { state ->
                    val updatedPlaylists = state.playlists.map { pl ->
                        if (pl.id != playlistId) pl else pl.copy(
                            tracks = pl.tracks.map { t -> if (t.id == updatedTrack.id) updatedTrack else t }
                        )
                    }
                    state.copy(
                        playlists = updatedPlaylists,
                        bpmResolvedCount = resolved
                    )
                }
            }
            val refreshed = repository.loadPlaylists()
            _uiState.update {
                it.copy(
                    playlists = refreshed,
                    isResolvingBpms = false,
                    statusMessage = "Detected BPM for $resolved of $toAnalyzeCount tracks."
                )
            }
        }
    }

    fun scanTrackBpm(trackId: String) {
        val stateBefore = _uiState.value
        val track = stateBefore.playlists
            .asSequence()
            .flatMap { it.tracks.asSequence() }
            .firstOrNull { it.id == trackId }
            ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scanningTrackId = trackId,
                    errorMessage = null,
                    statusMessage = "Scanning BPM for \"${track.title}\"…"
                )
            }
            try {
                val updatedTrack = repository.resolveTrackBpm(trackId, forceRescan = true)
                if (updatedTrack != null && updatedTrack.originalBpm != null) {
                    val refreshed = repository.loadPlaylists()
                    val latestSettings = _uiState.value.settings
                    val calc = TempoEngine.calculate(updatedTrack.originalBpm, updatedTrack.durationSeconds, latestSettings)
                    _uiState.update { current ->
                        current.copy(
                            playlists = refreshed,
                            scanningTrackId = if (current.scanningTrackId == trackId) null else current.scanningTrackId,
                            statusMessage = "Detected ${updatedTrack.originalBpm.toInt()} BPM for \"${updatedTrack.title}\" (${TempoEngine.formatRate(calc.playbackRate)})."
                        )
                    }
                    val currentState = _uiState.value
                    if (currentState.activeTrack?.id == trackId && currentState.isPlaying) {
                        if (updatedTrack.source == TrackSource.LOCAL_AUDIO) {
                            localAudioEngine.updateTempo(calc.playbackRate, currentState.settings.preservePitch)
                        }
                        notifyService(updatedTrack, currentState.settings, calc.playbackRate, true)
                    }
                } else {
                    _uiState.update { current ->
                        current.copy(
                            scanningTrackId = if (current.scanningTrackId == trackId) null else current.scanningTrackId,
                            statusMessage = "Could not detect BPM for \"${track.title}\" — tap to set manually."
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { current ->
                    current.copy(
                        scanningTrackId = if (current.scanningTrackId == trackId) null else current.scanningTrackId,
                        errorMessage = e.message ?: "BPM scan failed for \"${track.title}\"."
                    )
                }
            }
        }
    }

    fun importLocalAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, errorMessage = null, statusMessage = "Analyzing local audio BPM…") }
            var lastPlaylistId = _uiState.value.activePlaylist?.takeIf { it.source == TrackSource.LOCAL_AUDIO }?.id
            var importedCount = 0
            var lastTrackId: String? = null
            var lastError: String? = null
            for (uri in uris) {
                try {
                    val (playlist, track) = repository.copyUriToAppStorageAndImport(uri, lastPlaylistId)
                    lastPlaylistId = playlist.id
                    lastTrackId = track.id
                    importedCount++
                } catch (e: Exception) {
                    lastError = e.message ?: "Failed to import audio file."
                }
            }
            val all = repository.loadPlaylists()
            _uiState.update {
                it.copy(
                    playlists = all,
                    activePlaylistId = lastPlaylistId ?: it.activePlaylistId,
                    activeTrackId = lastTrackId ?: it.activeTrackId,
                    isImporting = false,
                    statusMessage = if (importedCount > 0) "Added $importedCount local audio track(s) with DSP BPM scan." else null,
                    errorMessage = if (importedCount == 0) lastError else null
                )
            }
        }
    }

    fun importLocalAudioFile(localFile: File, displayName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, errorMessage = null) }
            try {
                val targetId = _uiState.value.activePlaylist?.takeIf { it.source == TrackSource.LOCAL_AUDIO }?.id
                val (playlist, track) = repository.importLocalAudioFile(localFile, displayName, targetId)
                val all = repository.loadPlaylists()
                _uiState.update {
                    it.copy(
                        playlists = all,
                        activePlaylistId = playlist.id,
                        activeTrackId = track.id,
                        isImporting = false,
                        statusMessage = "Added \"${track.title}\" (${track.originalBpm?.let { "${it.toInt()} BPM" } ?: "tap BPM to set"})."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isImporting = false, errorMessage = e.message ?: "Failed to import audio file.")
                }
            }
        }
    }

    fun generateCalibrationTracks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, errorMessage = null, statusMessage = "Synthesizing calibration pulse loops…") }
            try {
                val playlist = repository.generateCalibrationPlaylist()
                val all = repository.loadPlaylists()
                _uiState.update {
                    it.copy(
                        playlists = all,
                        activePlaylistId = playlist.id,
                        activeTrackId = playlist.tracks.firstOrNull()?.id,
                        isImporting = false,
                        statusMessage = "Calibration loops ready (128, 145, 85, 162 BPM) — analyzed on-device."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isImporting = false, errorMessage = e.message ?: "Failed to build calibration tracks.")
                }
            }
        }
    }

    fun selectPlaylist(playlistId: String) {
        val pl = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        bpmResolveJob?.cancel()
        stopPlaybackInternal()
        _uiState.update {
            it.copy(
                activePlaylistId = pl.id,
                activeTrackId = pl.tracks.firstOrNull()?.id,
                selectedTrackIds = emptySet(),
                positionSeconds = 0,
                durationSeconds = pl.tracks.firstOrNull()?.durationSeconds ?: 0
            )
        }
    }

    fun selectTrack(trackId: String, autoPlay: Boolean = false) {
        val pl = _uiState.value.activePlaylist ?: return
        val track = pl.tracks.firstOrNull { it.id == trackId } ?: return
        _uiState.update {
            it.copy(
                activeTrackId = track.id,
                isYouTubeActivelyPlaying = false,
                positionSeconds = 0,
                durationSeconds = track.durationSeconds,
                appliedWebRate = null
            )
        }
        if (autoPlay) {
            playTrack(track)
        } else if (_uiState.value.isPlaying) {
            playTrack(track)
        }
    }

    fun handleTrackSelectionClick(trackId: String, ctrlPressed: Boolean, shiftPressed: Boolean) {
        val tracks = _uiState.value.activePlaylist?.tracks ?: return
        when {
            shiftPressed && lastAnchorTrackId != null -> {
                val a = tracks.indexOfFirst { it.id == lastAnchorTrackId }
                val b = tracks.indexOfFirst { it.id == trackId }
                if (a >= 0 && b >= 0) {
                    val range = tracks.subList(minOf(a, b), maxOf(a, b) + 1).map { it.id }.toSet()
                    _uiState.update { it.copy(selectedTrackIds = it.selectedTrackIds + range) }
                }
            }
            ctrlPressed -> {
                lastAnchorTrackId = trackId
                _uiState.update { state ->
                    val next = if (trackId in state.selectedTrackIds) {
                        state.selectedTrackIds - trackId
                    } else {
                        state.selectedTrackIds + trackId
                    }
                    state.copy(selectedTrackIds = next)
                }
            }
            else -> {
                lastAnchorTrackId = trackId
                _uiState.update { it.copy(selectedTrackIds = emptySet()) }
                selectTrack(trackId, autoPlay = true)
            }
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedTrackIds = emptySet()) }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        val track = state.activeTrack ?: return
        if (state.isPlaying) {
            pausePlayback()
        } else {
            if (track.source == TrackSource.LOCAL_AUDIO && localAudioEngine.durationMs() > 0 && state.positionSeconds > 0) {
                localAudioEngine.resume()
                _uiState.update { it.copy(isPlaying = true) }
                startLocalPositionTicker()
                val calc = state.tempoFor(track)
                notifyService(track, state.settings, calc.playbackRate, true)
                if (state.settings.metronomeEnabled) metronome.start(state.settings.targetBpm)
            } else {
                playTrack(track)
            }
        }
    }

    fun pausePlayback() {
        localAudioEngine.pause()
        metronome.stop()
        positionTickerJob?.cancel()
        positionTickerJob = null
        val state = _uiState.value
        _uiState.update { it.copy(isPlaying = false, isYouTubeActivelyPlaying = false) }
        val track = state.activeTrack
        if (track != null) {
            val calc = state.tempoFor(track)
            notifyService(track, state.settings, calc.playbackRate, false)
        }
    }

    fun playNextTrack() {
        val tracks = _uiState.value.activePlaylist?.tracks ?: return
        if (tracks.isEmpty()) return
        val currentIdx = tracks.indexOfFirst { it.id == _uiState.value.activeTrack?.id }
        val nextIdx = if (currentIdx < 0 || currentIdx >= tracks.lastIndex) 0 else currentIdx + 1
        playTrack(tracks[nextIdx])
    }

    fun playPreviousTrack() {
        val tracks = _uiState.value.activePlaylist?.tracks ?: return
        if (tracks.isEmpty()) return
        val currentIdx = tracks.indexOfFirst { it.id == _uiState.value.activeTrack?.id }
        val prevIdx = if (currentIdx <= 0) tracks.lastIndex else currentIdx - 1
        playTrack(tracks[prevIdx])
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val state = _uiState.value
        val track = state.activeTrack ?: return
        if (track.source == TrackSource.LOCAL_AUDIO) {
            val targetMs = (localAudioEngine.currentPositionMs() + deltaSeconds * 1000)
                .coerceIn(0, localAudioEngine.durationMs().coerceAtLeast(0))
            localAudioEngine.seekTo(targetMs)
            _uiState.update { it.copy(positionSeconds = targetMs / 1000) }
        } else {
            _uiState.update { it.copy(seekSignal = System.nanoTime() to deltaSeconds) }
        }
    }

    fun onYouTubeTelemetry(positionSec: Int, durationSec: Int, playing: Boolean, appliedRate: Float) {
        _uiState.update {
            it.copy(
                positionSeconds = positionSec,
                durationSeconds = if (durationSec > 0) durationSec else it.durationSeconds,
                // Do not flip isPlaying to false on transient WebView buffering stalls,
                // but track live video audio state accurately for the waveform visualizer.
                isPlaying = it.isPlaying || playing,
                isYouTubeActivelyPlaying = playing,
                appliedWebRate = appliedRate
            )
        }
    }

    fun onYouTubeTrackEnded() {
        onTrackCompleted()
    }

    fun onTrackCompleted() {
        val state = _uiState.value
        val active = state.activeTrack ?: return
        val tracks = state.activePlaylist?.tracks.orEmpty()
        when (state.settings.repeatMode) {
            RepeatMode.REPEAT_ONE -> {
                playTrack(active)
            }
            RepeatMode.REPEAT_ALL -> {
                playNextTrack()
            }
            RepeatMode.OFF -> {
                val idx = tracks.indexOfFirst { it.id == active.id }
                if (idx >= 0 && idx < tracks.lastIndex) {
                    playTrack(tracks[idx + 1])
                } else {
                    pausePlayback()
                    _uiState.update { it.copy(positionSeconds = 0) }
                }
            }
        }
    }

    private fun playTrack(track: Track) {
        val state = _uiState.value
        val calc = TempoEngine.calculate(track.originalBpm, track.durationSeconds, state.settings)
        _uiState.update {
            it.copy(
                activeTrackId = track.id,
                isPlaying = true,
                isYouTubeActivelyPlaying = false,
                positionSeconds = 0,
                durationSeconds = track.durationSeconds,
                errorMessage = null
            )
        }
        if (state.settings.metronomeEnabled) {
            metronome.start(state.settings.targetBpm)
        }
        when (track.source) {
            TrackSource.LOCAL_AUDIO -> {
                val path = track.localFilePath
                if (path.isNullOrBlank()) {
                    _uiState.update { it.copy(isPlaying = false, errorMessage = "Local audio file is missing.") }
                    return
                }
                localAudioEngine.playFile(
                    filePath = path,
                    speed = calc.playbackRate,
                    preservePitch = state.settings.preservePitch,
                    onPrepared = { durMs ->
                        _uiState.update { it.copy(durationSeconds = (durMs / 1000).coerceAtLeast(track.durationSeconds)) }
                        startLocalPositionTicker()
                        notifyService(track, state.settings, calc.playbackRate, true)
                    },
                    onCompletion = {
                        onTrackCompleted()
                    },
                    onError = { err ->
                        _uiState.update { it.copy(isPlaying = false, errorMessage = err) }
                    }
                )
            }
            TrackSource.YOUTUBE_MUSIC -> {
                localAudioEngine.stop()
                positionTickerJob?.cancel()
                // Keep mediaPlayback Foreground Service & MediaSession active so YouTube audio continues in background / screen-off
                notifyService(track, state.settings, calc.playbackRate, true)
            }
        }
    }

    private fun startLocalPositionTicker() {
        positionTickerJob?.cancel()
        if (!enablePositionTicker || !isAppInForeground) return
        positionTickerJob = viewModelScope.launch {
            while (isActive && _uiState.value.isPlaying && isAppInForeground) {
                val posSec = localAudioEngine.currentPositionMs() / 1000
                _uiState.update { it.copy(positionSeconds = posSec) }
                delay(1000L)
            }
        }
    }

    private fun stopPlaybackInternal() {
        localAudioEngine.stop()
        metronome.stop()
        positionTickerJob?.cancel()
        positionTickerJob = null
        onForegroundServiceStop()
        _uiState.update { it.copy(isPlaying = false, isYouTubeActivelyPlaying = false, positionSeconds = 0) }
    }

    private fun notifyService(track: Track, settings: CadenceSettings, speed: Float, playing: Boolean) {
        val state = _uiState.value
        val posMs = if (track.source == TrackSource.LOCAL_AUDIO) {
            localAudioEngine.currentPositionMs().toLong()
        } else {
            state.positionSeconds * 1000L
        }
        val durMs = if (track.source == TrackSource.LOCAL_AUDIO) {
            localAudioEngine.durationMs().toLong()
        } else {
            (state.durationSeconds.takeIf { it > 0 } ?: track.durationSeconds) * 1000L
        }
        onForegroundServiceUpdate(
            track.title,
            track.artist,
            settings.targetBpm,
            speed,
            playing,
            posMs,
            durMs,
            track.source == TrackSource.LOCAL_AUDIO
        )
    }

    fun updateTrackBpm(trackId: String, bpm: Double, source: BpmSource) {
        val safeBpm = bpm.coerceIn(40.0, 240.0)
        viewModelScope.launch {
            repository.updateTrackBpm(trackId, safeBpm, source)
            val playlists = repository.loadPlaylists()
            _uiState.update { state ->
                state.copy(
                    playlists = playlists,
                    statusMessage = "Updated track tempo to ${"%.1f".format(safeBpm)} BPM."
                )
            }
            val current = _uiState.value
            val active = current.activeTrack
            if (active != null && active.id == trackId && active.source == TrackSource.LOCAL_AUDIO && current.isPlaying) {
                val calc = current.tempoFor(active)
                localAudioEngine.updateTempo(calc.playbackRate, current.settings.preservePitch)
            }
        }
    }

    fun recordTapTempo(nowMillis: Long = System.currentTimeMillis()): Double? {
        val bpm = tapTempoCalculator.recordTap(nowMillis)
        _uiState.update { it.copy(tapTempoPreviewBpm = bpm) }
        return bpm
    }

    fun resetTapTempo() {
        tapTempoCalculator.reset()
        _uiState.update { it.copy(tapTempoPreviewBpm = null) }
    }

    fun moveTrack(trackId: String, delta: Int) {
        val playlist = _uiState.value.activePlaylist ?: return
        val list = playlist.tracks.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == trackId }
        if (fromIdx < 0) return
        val toIdx = (fromIdx + delta).coerceIn(0, list.lastIndex)
        if (fromIdx == toIdx) return
        val moved = list.removeAt(fromIdx)
        list.add(toIdx, moved)
        persistReorder(playlist.id, list)
    }

    fun moveTrackToPosition(trackId: String, targetIndex: Int) {
        val playlist = _uiState.value.activePlaylist ?: return
        val list = playlist.tracks.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == trackId }
        if (fromIdx < 0) return
        val clamped = targetIndex.coerceIn(0, list.lastIndex)
        if (fromIdx == clamped) return
        val moved = list.removeAt(fromIdx)
        list.add(clamped, moved)
        persistReorder(playlist.id, list)
    }

    private fun persistReorder(playlistId: String, reordered: List<Track>) {
        val updatedTracks = reordered.mapIndexed { idx, t -> t.copy(position = idx) }
        _uiState.update { state ->
            state.copy(
                playlists = state.playlists.map { pl ->
                    if (pl.id == playlistId) pl.copy(tracks = updatedTracks) else pl
                }
            )
        }
        viewModelScope.launch {
            repository.reorderTracks(playlistId, updatedTracks.map { it.id })
        }
    }

    fun deleteTrack(trackId: String) {
        viewModelScope.launch {
            if (_uiState.value.activeTrackId == trackId) {
                stopPlaybackInternal()
            }
            repository.deleteTrack(trackId)
            val playlists = repository.loadPlaylists()
            _uiState.update { state ->
                val activePl = playlists.firstOrNull { it.id == state.activePlaylistId } ?: playlists.firstOrNull()
                state.copy(
                    playlists = playlists,
                    activePlaylistId = activePl?.id,
                    activeTrackId = activePl?.tracks?.firstOrNull()?.id,
                    selectedTrackIds = state.selectedTrackIds - trackId,
                    statusMessage = "Track removed from playlist."
                )
            }
        }
    }

    fun deleteSelectedTracks() {
        val ids = _uiState.value.selectedTrackIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            if (_uiState.value.activeTrackId in ids) {
                stopPlaybackInternal()
            }
            ids.forEach { repository.deleteTrack(it) }
            val playlists = repository.loadPlaylists()
            _uiState.update { state ->
                val activePl = playlists.firstOrNull { it.id == state.activePlaylistId } ?: playlists.firstOrNull()
                state.copy(
                    playlists = playlists,
                    activePlaylistId = activePl?.id,
                    activeTrackId = activePl?.tracks?.firstOrNull()?.id,
                    selectedTrackIds = emptySet(),
                    statusMessage = "Removed ${ids.size} tracks."
                )
            }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            if (_uiState.value.activePlaylistId == playlistId) {
                bpmResolveJob?.cancel()
                stopPlaybackInternal()
            }
            repository.deletePlaylist(playlistId)
            val playlists = repository.loadPlaylists()
            val next = playlists.firstOrNull()
            _uiState.update {
                it.copy(
                    playlists = playlists,
                    activePlaylistId = next?.id,
                    activeTrackId = next?.tracks?.firstOrNull()?.id,
                    selectedTrackIds = emptySet(),
                    statusMessage = "Playlist deleted."
                )
            }
        }
    }

    suspend fun exportSnapshotJson(): String = repository.exportSnapshotJson()

    fun importSnapshotJson(json: String) {
        viewModelScope.launch {
            try {
                val count = repository.importSnapshotJson(json)
                val playlists = repository.loadPlaylists()
                val settings = repository.loadSettings()
                _uiState.update {
                    it.copy(
                        settings = settings,
                        playlists = playlists,
                        activePlaylistId = playlists.firstOrNull()?.id,
                        activeTrackId = playlists.firstOrNull()?.tracks?.firstOrNull()?.id,
                        statusMessage = "Imported $count playlist(s) from snapshot."
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message ?: "Invalid snapshot file.") }
            }
        }
    }

    fun clearBannerMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun showTransientMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun showErrorMessage(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    override fun onCleared() {
        stopPlaybackInternal()
        localAudioEngine.release()
        super.onCleared()
    }

    class Factory(
        private val repository: CadenceRepository,
        private val localAudioEngine: LocalAudioEngine,
        private val metronome: MetronomeController,
        private val onForegroundServiceUpdate: (
            title: String,
            artist: String,
            targetBpm: Int,
            speed: Float,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long,
            manageAudioFocus: Boolean
        ) -> Unit,
        private val onForegroundServiceStop: () -> Unit
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CadenceViewModel(
                repository = repository,
                localAudioEngine = localAudioEngine,
                metronome = metronome,
                onForegroundServiceUpdate = onForegroundServiceUpdate,
                onForegroundServiceStop = onForegroundServiceStop
            ) as T
        }
    }
}
