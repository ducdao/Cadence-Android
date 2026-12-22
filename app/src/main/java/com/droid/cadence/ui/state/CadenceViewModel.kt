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
import com.droid.cadence.domain.tempo.AudioBpmAnalyzer
import com.droid.cadence.domain.tempo.TapTempoCalculator
import com.droid.cadence.domain.tempo.TempoEngine
import com.droid.cadence.player.LiveAudioScanner
import com.droid.cadence.player.LocalAudioEngine
import com.droid.cadence.player.MetronomeController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class LiveBpmScanState(
    val scanId: String,
    val trackId: String,
    val trackTitle: String,
    val phaseLabel: String = "Starting playback to listen…",
    val progress: Float = 0f,
    val elapsedSeconds: Int = 0,
    val targetSeconds: Int = CadenceSettings.DEFAULT_BPM_SCAN_DURATION_SECONDS,
    val audioLevel: Float = 0f,
    val needsAudioPermission: Boolean = false,
    val batchIndex: Int? = null,
    val batchTotal: Int? = null
)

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
    val liveBpmScan: LiveBpmScanState? = null,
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

    /**
     * While actively listening to a YouTube track to measure its raw BPM, hold playback at 1.00x
     * so beat transients are clean and unmodified before locking in the target cadence speed.
     */
    val effectivePlaybackRateOverride: Float?
        get() = if (liveBpmScan != null) 1.0f else null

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
    private val liveAudioScanner: LiveAudioScanner? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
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
    private var liveScanJob: Job? = null
    private var liveScanTimeoutJob: Job? = null
    private val batchListenQueue = ArrayDeque<String>()
    private var batchListenTotal: Int = 0
    private var batchListenCompleted: Int = 0
    private var batchListenDetected: Int = 0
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
            maxSpeed = if (enabled) CadenceSettings.DEFAULT_MAX_SPEED else 2.00f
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

    fun updateBpmScanDurationSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(
            CadenceSettings.MIN_BPM_SCAN_DURATION_SECONDS,
            CadenceSettings.MAX_BPM_SCAN_DURATION_SECONDS
        )
        val current = _uiState.value.settings
        if (current.bpmScanDurationSeconds != clamped) {
            applySettingsUpdate(current.copy(bpmScanDurationSeconds = clamped))
        }
        val activeScan = _uiState.value.liveBpmScan
        if (activeScan != null && activeScan.targetSeconds != clamped) {
            val activeTrack = findTrackById(activeScan.trackId)
            if (activeTrack != null) {
                // Restart the current track's live scan immediately with the new duration while preserving any batch queue
                startLiveBpmScanForTrack(
                    track = activeTrack,
                    durationSecondsOverride = clamped,
                    batchIndex = activeScan.batchIndex,
                    batchTotal = activeScan.batchTotal
                )
            }
        }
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

    fun rescanAllPlaylistBpmsByListening(playlistId: String) {
        val targetPlaylist = _uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        if (targetPlaylist.tracks.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "No songs in playlist to scan.") }
            return
        }
        if (targetPlaylist.source == TrackSource.LOCAL_AUDIO) {
            resolvePlaylistBpms(playlistId, forceRescan = true)
            return
        }

        bpmResolveJob?.cancel()
        liveScanJob?.cancel()
        liveScanTimeoutJob?.cancel()
        batchListenQueue.clear()

        val tracks = targetPlaylist.tracks
        batchListenTotal = tracks.size
        batchListenCompleted = 0
        batchListenDetected = 0
        for (i in 1 until tracks.size) {
            batchListenQueue.addLast(tracks[i].id)
        }

        startLiveBpmScanForTrack(
            track = tracks.first(),
            durationSecondsOverride = null,
            batchIndex = 1,
            batchTotal = tracks.size
        )
    }

    fun scanTrackBpm(trackId: String, durationSecondsOverride: Int? = null) {
        val stateBefore = _uiState.value
        val track = stateBefore.playlists
            .asSequence()
            .flatMap { it.tracks.asSequence() }
            .firstOrNull { it.id == trackId }
            ?: return

        if (track.source == TrackSource.LOCAL_AUDIO) {
            cancelLiveBpmScan(silent = true)
            scanLocalTrackBpm(track)
            return
        }

        // Single-track scan clears any pending batch queue
        batchListenQueue.clear()
        batchListenTotal = 0
        batchListenCompleted = 0
        batchListenDetected = 0

        startLiveBpmScanForTrack(
            track = track,
            durationSecondsOverride = durationSecondsOverride,
            batchIndex = null,
            batchTotal = null
        )
    }

    private fun startLiveBpmScanForTrack(
        track: Track,
        durationSecondsOverride: Int?,
        batchIndex: Int?,
        batchTotal: Int?
    ) {
        val stateBefore = _uiState.value
        val listenSeconds = (durationSecondsOverride ?: stateBefore.settings.bpmScanDurationSeconds).coerceIn(
            CadenceSettings.MIN_BPM_SCAN_DURATION_SECONDS,
            CadenceSettings.MAX_BPM_SCAN_DURATION_SECONDS
        )
        liveScanJob?.cancel()
        liveScanTimeoutJob?.cancel()
        val scanId = "scan_${System.nanoTime()}"
        val scanState = LiveBpmScanState(
            scanId = scanId,
            trackId = track.id,
            trackTitle = track.title,
            phaseLabel = "Waiting for song audio…",
            progress = 0f,
            elapsedSeconds = 0,
            targetSeconds = listenSeconds,
            audioLevel = 0f,
            needsAudioPermission = false,
            batchIndex = batchIndex,
            batchTotal = batchTotal
        )

        val alreadyPlayingThisTrack = stateBefore.activeTrack?.id == track.id && stateBefore.isPlaying
        val batchPrefix = if (batchIndex != null && batchTotal != null) "($batchIndex/$batchTotal) " else ""
        _uiState.update { current ->
            current.copy(
                activePlaylistId = track.playlistId,
                scanningTrackId = track.id,
                liveBpmScan = scanState,
                errorMessage = null,
                statusMessage = "${batchPrefix}Listening to \"${track.title}\" for ${listenSeconds}s at 1.0× to detect BPM…"
            )
        }
        if (!alreadyPlayingThisTrack) {
            playTrack(track)
        }

        // Scale safety timeout with chosen listen duration so longer scans (up to 30s) never time out prematurely
        liveScanTimeoutJob = viewModelScope.launch {
            delay(listenSeconds * 1000L + 16_000L)
            val activeScan = _uiState.value.liveBpmScan
            if (activeScan != null && activeScan.scanId == scanId && !activeScan.needsAudioPermission) {
                finishLiveScanWithFallback(
                    scanId = scanId,
                    track = track,
                    reason = "Couldn't hear playback in time"
                )
            }
        }
    }

    private fun scanLocalTrackBpm(track: Track) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scanningTrackId = track.id,
                    errorMessage = null,
                    statusMessage = "Scanning BPM for \"${track.title}\"…"
                )
            }
            try {
                val updatedTrack = repository.resolveTrackBpm(track.id, forceRescan = true)
                if (updatedTrack != null && updatedTrack.originalBpm != null) {
                    val refreshed = repository.loadPlaylists()
                    val latestSettings = _uiState.value.settings
                    val calc = TempoEngine.calculate(updatedTrack.originalBpm, updatedTrack.durationSeconds, latestSettings)
                    _uiState.update { current ->
                        current.copy(
                            playlists = refreshed,
                            scanningTrackId = if (current.scanningTrackId == track.id) null else current.scanningTrackId,
                            statusMessage = "Detected ${updatedTrack.originalBpm.toInt()} BPM for \"${updatedTrack.title}\" (${TempoEngine.formatRate(calc.playbackRate)})."
                        )
                    }
                    val currentState = _uiState.value
                    if (currentState.activeTrack?.id == track.id && currentState.isPlaying) {
                        localAudioEngine.updateTempo(calc.playbackRate, currentState.settings.preservePitch)
                        notifyService(updatedTrack, currentState.settings, calc.playbackRate, true)
                    }
                } else {
                    _uiState.update { current ->
                        current.copy(
                            scanningTrackId = if (current.scanningTrackId == track.id) null else current.scanningTrackId,
                            statusMessage = "Could not detect BPM for \"${track.title}\" — tap to set manually."
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { current ->
                    current.copy(
                        scanningTrackId = if (current.scanningTrackId == track.id) null else current.scanningTrackId,
                        errorMessage = e.message ?: "BPM scan failed for \"${track.title}\"."
                    )
                }
            }
        }
    }

    fun onWebAudioListenProgress(
        scanId: String,
        progress: Float,
        elapsedMs: Int,
        audioLevel: Float,
        playbackRate: Float
    ) {
        val currentScan = _uiState.value.liveBpmScan ?: return
        if (currentScan.scanId != scanId) return
        _uiState.update { state ->
            val scan = state.liveBpmScan
            if (scan == null || scan.scanId != scanId) state else {
                state.copy(
                    liveBpmScan = scan.copy(
                        phaseLabel = "Listening to song audio…",
                        progress = progress.coerceIn(0f, 1f),
                        elapsedSeconds = (elapsedMs / 1000).coerceIn(0, scan.targetSeconds),
                        audioLevel = audioLevel.coerceIn(0f, 1f)
                    )
                )
            }
        }
    }

    fun onWebAudioListenResult(
        scanId: String,
        fluxCsv: String,
        frameRate: Double,
        avgPlaybackRate: Float
    ) {
        val activeScan = _uiState.value.liveBpmScan ?: return
        if (activeScan.scanId != scanId) return
        val track = findTrackById(activeScan.trackId) ?: run {
            cancelLiveBpmScan(silent = true)
            return
        }
        liveScanTimeoutJob?.cancel()
        liveScanJob?.cancel()
        liveScanJob = viewModelScope.launch {
            _uiState.update { state ->
                val scan = state.liveBpmScan
                if (scan?.scanId != scanId) state else state.copy(
                    liveBpmScan = scan.copy(phaseLabel = "Analyzing beat…", progress = 1f)
                )
            }
            val estimated = withContext(computeDispatcher) {
                val values = fluxCsv.split(',')
                    .mapNotNull { it.trim().toDoubleOrNull() }
                    .toDoubleArray()
                val raw = AudioBpmAnalyzer.estimateBpmFromOnsetFlux(values, frameRate)
                raw?.let { AudioBpmAnalyzer.normalizeMeasuredBpmForPlaybackRate(it, avgPlaybackRate) }
            }
            if (_uiState.value.liveBpmScan?.scanId != scanId) return@launch
            if (estimated != null) {
                commitLiveDetectedBpm(scanId, track, estimated)
            } else {
                triggerNativeLiveListenFallback(scanId, track)
            }
        }
    }

    fun onWebAudioListenFallback(scanId: String, reason: String) {
        val activeScan = _uiState.value.liveBpmScan ?: return
        if (activeScan.scanId != scanId) return
        val track = findTrackById(activeScan.trackId) ?: run {
            cancelLiveBpmScan(silent = true)
            return
        }
        triggerNativeLiveListenFallback(scanId, track)
    }

    private fun triggerNativeLiveListenFallback(scanId: String, track: Track) {
        val scanner = liveAudioScanner
        if (scanner == null) {
            liveScanJob?.cancel()
            liveScanJob = viewModelScope.launch {
                finishLiveScanWithFallback(scanId, track, "Live audio capture unavailable")
            }
            return
        }
        if (scanner.hasRecordAudioPermission()) {
            startNativeLiveAudioCapture(scanId, track, scanner)
        } else {
            _uiState.update { state ->
                val scan = state.liveBpmScan
                if (scan?.scanId != scanId) state else {
                    state.copy(
                        liveBpmScan = scan.copy(
                            phaseLabel = "Allow audio permission to listen…",
                            needsAudioPermission = true
                        )
                    )
                }
            }
        }
    }

    fun onRecordAudioPermissionResult(granted: Boolean) {
        val activeScan = _uiState.value.liveBpmScan ?: return
        val track = findTrackById(activeScan.trackId) ?: run {
            cancelLiveBpmScan(silent = true)
            return
        }
        _uiState.update { state ->
            val scan = state.liveBpmScan
            if (scan?.scanId != activeScan.scanId) state else {
                state.copy(liveBpmScan = scan.copy(needsAudioPermission = false))
            }
        }
        val scanner = liveAudioScanner
        if (granted && scanner != null) {
            startNativeLiveAudioCapture(activeScan.scanId, track, scanner)
        } else {
            liveScanJob?.cancel()
            liveScanJob = viewModelScope.launch {
                finishLiveScanWithFallback(
                    scanId = activeScan.scanId,
                    track = track,
                    reason = "Audio permission denied"
                )
            }
        }
    }

    private fun startNativeLiveAudioCapture(scanId: String, track: Track, scanner: LiveAudioScanner) {
        liveScanTimeoutJob?.cancel()
        liveScanJob?.cancel()
        _uiState.update { state ->
            val scan = state.liveBpmScan
            if (scan?.scanId != scanId) state else {
                state.copy(
                    liveBpmScan = scan.copy(
                        phaseLabel = "Listening to song audio…",
                        progress = 0f,
                        elapsedSeconds = 0,
                        needsAudioPermission = false
                    )
                )
            }
        }
        val targetDurationMs = (_uiState.value.liveBpmScan?.targetSeconds ?: _uiState.value.settings.bpmScanDurationSeconds) * 1000
        liveScanJob = viewModelScope.launch {
            val result = scanner.captureAndEstimateBpm(
                targetDurationMs = targetDurationMs
            ) { progress, elapsedMs, level, label ->
                _uiState.update { state ->
                    val scan = state.liveBpmScan
                    if (scan?.scanId != scanId) state else {
                        state.copy(
                            liveBpmScan = scan.copy(
                                phaseLabel = label,
                                progress = progress.coerceIn(0f, 1f),
                                elapsedSeconds = (elapsedMs / 1000).coerceIn(0, scan.targetSeconds),
                                audioLevel = level.coerceIn(0f, 1f)
                            )
                        )
                    }
                }
            }
            if (_uiState.value.liveBpmScan?.scanId != scanId) return@launch
            val rawBpm = result.detectedBpm
            if (rawBpm != null) {
                val activeRate = _uiState.value.appliedWebRate ?: 1.0f
                val normalized = AudioBpmAnalyzer.normalizeMeasuredBpmForPlaybackRate(rawBpm, activeRate)
                commitLiveDetectedBpm(scanId, track, normalized)
            } else {
                finishLiveScanWithFallback(
                    scanId = scanId,
                    track = track,
                    reason = "Couldn't hear a steady beat"
                )
            }
        }
    }

    private suspend fun commitLiveDetectedBpm(scanId: String, track: Track, detectedBpm: Double) {
        if (_uiState.value.liveBpmScan?.scanId != scanId) return
        liveScanTimeoutJob?.cancel()
        repository.updateTrackBpm(track.id, detectedBpm, BpmSource.ON_DEVICE_DSP)
        val refreshed = repository.loadPlaylists()
        val latestSettings = _uiState.value.settings
        val calc = TempoEngine.calculate(detectedBpm, track.durationSeconds, latestSettings)
        _uiState.update { current ->
            current.copy(playlists = refreshed)
        }
        val inBatch = batchListenTotal > 0
        if (inBatch) {
            batchListenCompleted++
            batchListenDetected++
            if (advanceBatchListenOrFinish()) return
        }
        _uiState.update { current ->
            current.copy(
                scanningTrackId = null,
                liveBpmScan = null,
                statusMessage = "Heard ${detectedBpm.roundToInt()} BPM for \"${track.title}\" — set to ${TempoEngine.formatRate(calc.playbackRate)}."
            )
        }
        val updatedTrack = findTrackById(track.id) ?: track.copy(originalBpm = detectedBpm, bpmSource = BpmSource.ON_DEVICE_DSP)
        if (_uiState.value.activeTrack?.id == track.id && _uiState.value.isPlaying) {
            notifyService(updatedTrack, _uiState.value.settings, calc.playbackRate, true)
        }
    }

    private suspend fun finishLiveScanWithFallback(scanId: String, track: Track, reason: String) {
        if (_uiState.value.liveBpmScan?.scanId != scanId) return
        liveScanTimeoutJob?.cancel()
        val fallbackTrack = runCatching { repository.resolveTrackBpm(track.id, forceRescan = true) }.getOrNull()
        if (_uiState.value.liveBpmScan?.scanId != scanId) return
        val detectedFallback = fallbackTrack != null && fallbackTrack.originalBpm != null
        if (detectedFallback) {
            val refreshed = repository.loadPlaylists()
            _uiState.update { current -> current.copy(playlists = refreshed) }
        }
        if (batchListenTotal > 0) {
            batchListenCompleted++
            if (detectedFallback) batchListenDetected++
            if (advanceBatchListenOrFinish()) return
        }
        if (detectedFallback && fallbackTrack != null && fallbackTrack.originalBpm != null) {
            val latestSettings = _uiState.value.settings
            val calc = TempoEngine.calculate(fallbackTrack.originalBpm, fallbackTrack.durationSeconds, latestSettings)
            _uiState.update { current ->
                current.copy(
                    scanningTrackId = null,
                    liveBpmScan = null,
                    statusMessage = "$reason — preview scan found ${fallbackTrack.originalBpm.roundToInt()} BPM (${TempoEngine.formatRate(calc.playbackRate)})."
                )
            }
            if (_uiState.value.activeTrack?.id == track.id && _uiState.value.isPlaying) {
                notifyService(fallbackTrack, _uiState.value.settings, calc.playbackRate, true)
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    scanningTrackId = null,
                    liveBpmScan = null,
                    statusMessage = "$reason for \"${track.title}\" — turn up volume or tap BPM to set manually."
                )
            }
        }
    }

    private fun advanceBatchListenOrFinish(): Boolean {
        while (batchListenQueue.isNotEmpty()) {
            val nextId = batchListenQueue.removeFirst()
            val nextTrack = findTrackById(nextId)
            if (nextTrack != null) {
                startLiveBpmScanForTrack(
                    track = nextTrack,
                    durationSecondsOverride = null,
                    batchIndex = batchListenCompleted + 1,
                    batchTotal = batchListenTotal
                )
                return true
            }
        }
        val detected = batchListenDetected
        val total = batchListenTotal
        batchListenTotal = 0
        batchListenCompleted = 0
        batchListenDetected = 0
        _uiState.update { current ->
            current.copy(
                scanningTrackId = null,
                liveBpmScan = null,
                statusMessage = "Finished listening scan: detected BPM for $detected of $total songs."
            )
        }
        return true
    }

    fun cancelLiveBpmScan(silent: Boolean = false) {
        val hadScan = _uiState.value.liveBpmScan != null
        val wasBatch = batchListenTotal > 0
        val completedBeforeCancel = batchListenCompleted
        val totalBeforeCancel = batchListenTotal
        liveScanJob?.cancel()
        liveScanJob = null
        liveScanTimeoutJob?.cancel()
        liveScanTimeoutJob = null
        batchListenQueue.clear()
        batchListenTotal = 0
        batchListenCompleted = 0
        batchListenDetected = 0
        if (hadScan) {
            _uiState.update { current ->
                current.copy(
                    scanningTrackId = null,
                    liveBpmScan = null,
                    statusMessage = when {
                        silent -> current.statusMessage
                        wasBatch -> "Cancelled playlist BPM scan ($completedBeforeCancel of $totalBeforeCancel done)."
                        else -> "Cancelled BPM listening."
                    }
                )
            }
        }
    }

    private fun findTrackById(trackId: String): Track? =
        _uiState.value.playlists.asSequence().flatMap { it.tracks.asSequence() }.firstOrNull { it.id == trackId }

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
        cancelLiveBpmScan(silent = true)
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
        if (_uiState.value.liveBpmScan?.trackId != trackId) {
            cancelLiveBpmScan(silent = true)
        }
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
        cancelLiveBpmScan(silent = true)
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
        _uiState.update { cur ->
            val nextDuration = if (durationSec > 0) durationSec else cur.durationSeconds
            val nextPlaying = cur.isPlaying || playing
            val rateUnchanged = cur.appliedWebRate != null &&
                kotlin.math.abs(cur.appliedWebRate - appliedRate) < 0.005f
            // For YouTube tracks, Compose does not display positionSeconds (YouTube's native scrubber does).
            // Avoid redundant full-tree recompositions every 2s during steady-state playback.
            if (cur.activeTrack?.source == TrackSource.YOUTUBE_MUSIC &&
                cur.isPlaying == nextPlaying &&
                cur.isYouTubeActivelyPlaying == playing &&
                cur.durationSeconds == nextDuration &&
                rateUnchanged
            ) {
                return@update cur
            }
            cur.copy(
                positionSeconds = positionSec,
                durationSeconds = nextDuration,
                // Do not flip isPlaying to false on transient WebView buffering stalls,
                // but track live video audio state accurately for the waveform visualizer.
                isPlaying = nextPlaying,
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
        cancelLiveBpmScan(silent = true)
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

    /**
     * Reorders tracks in memory during an active drag gesture for smooth 60–120fps feedback;
     * call [commitTrackOrder] when the drag ends to persist once to SQLite.
     */
    fun moveTrackLive(trackId: String, targetIndex: Int) {
        val playlist = _uiState.value.activePlaylist ?: return
        val list = playlist.tracks.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == trackId }
        if (fromIdx < 0) return
        val clamped = targetIndex.coerceIn(0, list.lastIndex)
        if (fromIdx == clamped) return
        val moved = list.removeAt(fromIdx)
        list.add(clamped, moved)
        val updatedTracks = list.mapIndexed { idx, t -> t.copy(position = idx) }
        _uiState.update { state ->
            state.copy(
                playlists = state.playlists.map { pl ->
                    if (pl.id == playlist.id) pl.copy(tracks = updatedTracks) else pl
                }
            )
        }
    }

    fun commitTrackOrder() {
        val playlist = _uiState.value.activePlaylist ?: return
        val orderedIds = playlist.tracks.map { it.id }
        if (orderedIds.isEmpty()) return
        viewModelScope.launch {
            repository.reorderTracks(playlist.id, orderedIds)
        }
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

    fun movePlaylist(playlistId: String, delta: Int) {
        val list = _uiState.value.playlists.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == playlistId }
        if (fromIdx < 0) return
        val toIdx = (fromIdx + delta).coerceIn(0, list.lastIndex)
        if (fromIdx == toIdx) return
        val moved = list.removeAt(fromIdx)
        list.add(toIdx, moved)
        persistPlaylistReorder(list)
    }

    fun movePlaylistToPosition(playlistId: String, targetIndex: Int) {
        val list = _uiState.value.playlists.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == playlistId }
        if (fromIdx < 0) return
        val clamped = targetIndex.coerceIn(0, list.lastIndex)
        if (fromIdx == clamped) return
        val moved = list.removeAt(fromIdx)
        list.add(clamped, moved)
        persistPlaylistReorder(list)
    }

    /**
     * Reorders playlists in memory during an active drag gesture without spamming SQLite writes
     * on every frame; call [commitPlaylistOrder] when the drag completes.
     */
    fun movePlaylistLive(playlistId: String, targetIndex: Int) {
        val list = _uiState.value.playlists.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == playlistId }
        if (fromIdx < 0) return
        val clamped = targetIndex.coerceIn(0, list.lastIndex)
        if (fromIdx == clamped) return
        val moved = list.removeAt(fromIdx)
        list.add(clamped, moved)
        val updated = list.mapIndexed { idx, pl -> pl.copy(sortOrder = idx) }
        _uiState.update { it.copy(playlists = updated) }
    }

    fun commitPlaylistOrder() {
        val orderedIds = _uiState.value.playlists.map { it.id }
        if (orderedIds.isEmpty()) return
        viewModelScope.launch {
            repository.reorderPlaylists(orderedIds)
        }
    }

    private fun persistPlaylistReorder(reordered: List<Playlist>) {
        val updated = reordered.mapIndexed { idx, pl -> pl.copy(sortOrder = idx) }
        _uiState.update { it.copy(playlists = updated) }
        viewModelScope.launch {
            repository.reorderPlaylists(updated.map { it.id })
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

    fun renamePlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Playlist name cannot be empty.") }
            return
        }
        val exists = _uiState.value.playlists.any { it.id == playlistId }
        if (!exists) return
        _uiState.update { state ->
            state.copy(
                playlists = state.playlists.map { pl ->
                    if (pl.id == playlistId) pl.copy(name = trimmed) else pl
                },
                statusMessage = "Renamed playlist to \"$trimmed\"."
            )
        }
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, trimmed)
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
        private val liveAudioScanner: LiveAudioScanner? = null,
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
                liveAudioScanner = liveAudioScanner,
                onForegroundServiceUpdate = onForegroundServiceUpdate,
                onForegroundServiceStop = onForegroundServiceStop
            ) as T
        }
    }

    companion object {
        const val LIVE_LISTEN_SECONDS = CadenceSettings.DEFAULT_BPM_SCAN_DURATION_SECONDS
    }
}
