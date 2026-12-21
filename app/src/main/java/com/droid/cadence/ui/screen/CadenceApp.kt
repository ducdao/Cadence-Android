package com.droid.cadence.ui.screen

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.domain.tempo.TempoEngine
import com.droid.cadence.player.BackgroundYouTubeHost
import com.droid.cadence.player.RetainedYouTubeWebViewController
import com.droid.cadence.player.YouTubeMiniPlayerStage
import com.droid.cadence.player.YouTubeMusicWebPlayerStage
import com.droid.cadence.ui.components.CadencePrintHelper
import com.droid.cadence.ui.components.CadenceTooltipIconButton
import com.droid.cadence.ui.components.DraggableSplitDivider
import com.droid.cadence.ui.components.DraggableVerticalScrollbar
import com.droid.cadence.ui.icons.CadenceIcons
import com.droid.cadence.ui.state.CadenceUiState
import com.droid.cadence.ui.state.CadenceViewModel
import kotlinx.coroutines.launch

enum class CadenceDestination(val label: String) {
    QUEUE("Queue"),
    PLAYER("Player"),
    LIBRARY("Library"),
    SETTINGS("Settings")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CadenceApp(
    viewModel: CadenceViewModel,
    windowLayoutInfo: WindowLayoutInfo?,
    isInPictureInPicture: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onExportSnapshot: () -> Unit,
    onImportSnapshot: () -> Unit,
    onOpenNewWindow: () -> Unit,
    onOpenExternalYouTube: (Track) -> Unit,
    onPrintRequested: ((Activity) -> Unit)? = null,
    webViewController: RetainedYouTubeWebViewController? = null,
    onCopyDroppedUri: suspend (Uri) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val rootWorkspaceFocus = remember { FocusRequester() }

    // Transient UI state persisted across configuration changes & Activity.recreate()
    var activeDestName by rememberSaveable { mutableStateOf(CadenceDestination.QUEUE.name) }
    val activeDest = remember(activeDestName) {
        runCatching { CadenceDestination.valueOf(activeDestName) }.getOrDefault(CadenceDestination.QUEUE)
    }
    var importDialogOpen by rememberSaveable { mutableStateOf(false) }
    var importUrlDraft by rememberSaveable { mutableStateOf("") }
    var appendToCurrentDraft by rememberSaveable { mutableStateOf(false) }
    var editingTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var bpmDraft by rememberSaveable { mutableStateOf("") }
    var shortcutsDialogOpen by rememberSaveable { mutableStateOf(false) }
    var audioDeviceDialogOpen by rememberSaveable { mutableStateOf(false) }
    var primaryPaneDp by rememberSaveable { mutableFloatStateOf(460f) }
    var isTextInputFocused by remember { mutableStateOf(false) }
    val trackListState = rememberLazyListState()

    val latestActivity by rememberUpdatedState(activity)
    val latestOnCopyDroppedUri by rememberUpdatedState(onCopyDroppedUri)

    // Keep retained YouTube WebView synced even when user switches tabs, enters PiP, or backgrounds the app
    val activeTrackForWeb = state.activeTrack
    val activeCalcForWeb = activeTrackForWeb?.let { state.tempoFor(it) }
    LaunchedEffect(
        webViewController,
        activeTrackForWeb?.id,
        activeTrackForWeb?.videoId,
        activeTrackForWeb?.source,
        state.activePlaylist?.youtubePlaylistId,
        activeCalcForWeb?.playbackRate,
        state.settings.preservePitch,
        state.settings.repeatMode,
        state.settings.audioSaverMode,
        state.isPlaying
    ) {
        val controller = webViewController ?: return@LaunchedEffect
        controller.bindCallbacks(
            onTelemetry = viewModel::onYouTubeTelemetry,
            onEnded = viewModel::onYouTubeTrackEnded
        )
        if (activeTrackForWeb != null && activeTrackForWeb.source == TrackSource.YOUTUBE_MUSIC && !activeTrackForWeb.videoId.isNullOrBlank()) {
            controller.syncState(
                videoId = activeTrackForWeb.videoId,
                playlistId = state.activePlaylist?.youtubePlaylistId,
                rate = activeCalcForWeb?.playbackRate ?: 1.0f,
                preservePitch = state.settings.preservePitch,
                isPlaying = state.isPlaying,
                repeatOne = state.settings.repeatMode == RepeatMode.REPEAT_ONE,
                audioSaverMode = state.settings.audioSaverMode
            )
        } else {
            controller.syncState(
                videoId = null,
                playlistId = null,
                rate = 1.0f,
                preservePitch = true,
                isPlaying = false,
                repeatOne = false,
                audioSaverMode = state.settings.audioSaverMode
            )
        }
    }

    LaunchedEffect(state.seekSignal, webViewController) {
        val sig = state.seekSignal ?: return@LaunchedEffect
        webViewController?.seekBy(sig.second)
    }

    if (isInPictureInPicture) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (webViewController != null && activeTrackForWeb?.source == TrackSource.YOUTUBE_MUSIC) {
                BackgroundYouTubeHost(controller = webViewController)
            }
            PictureInPictureDeck(
                state = state,
                onTogglePlayPause = viewModel::togglePlayPause
            )
        }
        return
    }

    // Expanded YouTube player stage — keeps status bar at top and gesture nav at bottom clearly visible
    if (isFullscreen && webViewController != null && activeTrackForWeb?.source == TrackSource.YOUTUBE_MUSIC) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black)
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            YouTubeMusicWebPlayerStage(
                controller = webViewController,
                isFullscreen = true,
                modifier = Modifier.fillMaxSize()
            )
            FilledTonalButton(
                onClick = onToggleFullscreen,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("exit_fullscreen_button")
                    .pointerHoverIcon(PointerIcon.Hand)
            ) {
                Text("Exit Fullscreen", maxLines = 1, softWrap = false)
            }
        }
        return
    }

    LaunchedEffect(Unit) {
        runCatching { rootWorkspaceFocus.requestFocus() }
    }

    LaunchedEffect(state.importSuccessVersion) {
        if (state.importSuccessVersion > 0) {
            importUrlDraft = ""
        }
    }

    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessages()
        }
    }

    val printAction: () -> Unit = {
        val act = activity
        val pl = state.activePlaylist
        if (act != null && pl != null) {
            if (onPrintRequested != null) {
                onPrintRequested(act)
            } else {
                CadencePrintHelper.printPaceSheet(act, pl, state.settings)
            }
        } else {
            viewModel.showTransientMessage("Import or create a playlist before printing.")
        }
    }

    // Strict 4-point foreign Drag-and-Drop target on the workspace
    val rootDropTarget = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val androidEvent = event.toAndroidDragEvent()
                val clip = androidEvent.clipData ?: return false
                if (clip.itemCount == 0) return false

                // 1. Check if this is an internal reorder text drop (handled by TrackQueueRow)
                val firstText = clip.getItemAt(0).text?.toString()
                if (firstText != null && firstText.startsWith("cadence-track:")) {
                    return false
                }

                // 2. Plain text YouTube Music playlist URL dropped onto window
                if (firstText != null && (firstText.contains("youtube.com") || firstText.contains("youtu.be") || firstText.startsWith("PL"))) {
                    viewModel.importYouTubePlaylist(firstText)
                    return true
                }

                // 3. Foreign content:// URI drop — MUST request permissions synchronously on Main thread BEFORE coroutine!
                val uris = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                if (uris.isEmpty()) return false

                val dropPermissions = latestActivity?.requestDragAndDropPermissions(androidEvent)
                coroutineScope.launch {
                    try {
                        for (uri in uris) {
                            latestOnCopyDroppedUri(uri)
                        }
                    } catch (e: Exception) {
                        viewModel.showErrorMessage(e.message ?: "Failed to import dropped file.")
                    } finally {
                        dropPermissions?.release()
                    }
                }
                return true
            }
        }
    }

    val foldingFeature = windowLayoutInfo?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .focusRequester(rootWorkspaceFocus)
            .focusable()
            .testTag("cadence_root_workspace")
            .dragAndDropTarget(
                shouldStartDragAndDrop = { ev ->
                    val desc = ev.toAndroidDragEvent().clipDescription
                    desc == null ||
                        desc.hasMimeType("audio/*") ||
                        desc.hasMimeType("text/*") ||
                        desc.hasMimeType("*/*")
                },
                target = rootDropTarget
            )
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val mod = ev.isCtrlPressed || ev.isMetaPressed
                when {
                    ev.key == Key.F1 -> {
                        shortcutsDialogOpen = true
                        true
                    }
                    isTextInputFocused -> {
                        // Yield all typing/editing shortcuts to Compose TextField
                        false
                    }
                    mod && ev.key == Key.I -> {
                        importDialogOpen = true
                        true
                    }
                    mod && ev.key == Key.O -> {
                        onPickLocalAudio()
                        true
                    }
                    mod && ev.key == Key.DirectionUp -> {
                        viewModel.stepTargetBpm(5)
                        true
                    }
                    mod && ev.key == Key.DirectionDown -> {
                        viewModel.stepTargetBpm(-5)
                        true
                    }
                    else -> false
                }
            }
            .onKeyEvent { ev ->
                // Root fallback ONLY when no TextField AND no focused Button/Chip consumed Space/Enter
                if (ev.type != KeyEventType.KeyDown || isTextInputFocused) return@onKeyEvent false
                when (ev.key) {
                    Key.Spacebar, Key.K -> {
                        viewModel.togglePlayPause()
                        true
                    }
                    Key.J -> {
                        viewModel.seekBySeconds(-10)
                        true
                    }
                    Key.L -> {
                        viewModel.seekBySeconds(10)
                        true
                    }
                    Key.R -> {
                        viewModel.cycleRepeatMode()
                        true
                    }
                    else -> false
                }
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            val widthDp = maxWidth
            val isCompact = widthDp < 600.dp
            val isWide3Pane = widthDp >= 1360.dp
            val isTabletop = foldingFeature != null &&
                foldingFeature.state == FoldingFeature.State.HALF_OPENED &&
                foldingFeature.orientation == FoldingFeature.Orientation.HORIZONTAL
            val playerDeckVisible = if (isCompact) {
                activeDest == CadenceDestination.PLAYER
            } else {
                isTabletop || activeDest != CadenceDestination.SETTINGS
            }
            val showMiniPlayer = !playerDeckVisible &&
                activeTrackForWeb != null &&
                (state.isPlaying || activeTrackForWeb.source == TrackSource.YOUTUBE_MUSIC)

            LaunchedEffect(webViewController, playerDeckVisible) {
                webViewController?.setTelemetryEnabled(playerDeckVisible)
            }

            val openBpmEditor: (Track) -> Unit = { track ->
                editingTrackId = track.id
                bpmDraft = track.originalBpm?.let { "%.1f".format(it) } ?: ""
                viewModel.resetTapTempo()
            }

            if (isCompact) {
                // COMPACT PHONE LAYOUT (< 600.dp): Bottom NavigationBar + visible Mini-Player + 1 pane
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (showMiniPlayer && activeCalcForWeb != null) {
                                CompactNowPlayingMiniBar(
                                    track = activeTrackForWeb,
                                    playbackRate = activeCalcForWeb.playbackRate,
                                    targetBpm = state.settings.targetBpm,
                                    isPlaying = state.isPlaying,
                                    webViewController = webViewController,
                                    onOpenPlayer = { activeDestName = CadenceDestination.PLAYER.name },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onPlayNext = viewModel::playNextTrack,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (activeDest == CadenceDestination.QUEUE) {
                                Button(
                                    onClick = { importDialogOpen = true },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .minimumInteractiveComponentSize()
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                                        .testTag("import_playlist_button")
                                        .pointerHoverIcon(PointerIcon.Hand)
                                ) {
                                    Icon(CadenceIcons.AddLink, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Import YouTube Link", maxLines = 1, softWrap = false)
                                }
                            }
                            val bottomBarInsets = WindowInsets.navigationBars
                                .union(WindowInsets.mandatorySystemGestures)
                                .union(WindowInsets.systemGestures)
                                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                                .add(WindowInsets(bottom = 8.dp))
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                windowInsets = bottomBarInsets,
                                modifier = Modifier.testTag("compact_bottom_nav")
                            ) {
                                CadenceDestination.entries.forEach { dest ->
                                    NavigationBarItem(
                                        selected = activeDest == dest,
                                        onClick = { activeDestName = dest.name },
                                        icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                                        label = { Text(dest.label, maxLines = 1, softWrap = false) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("nav_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.isOffline) {
                            OfflineStatusBanner()
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (activeDest) {
                                CadenceDestination.QUEUE -> CadenceTrackQueuePane(
                                    state = state,
                                    listState = trackListState,
                                    showPlaylistSwitcher = true,
                                    isCompactViewport = true,
                                    showBottomImportButton = false,
                                    onOpenImportDialog = { importDialogOpen = true },
                                    onPickLocalAudio = onPickLocalAudio,
                                    onGenerateCalibration = viewModel::generateCalibrationTracks,
                                    onSelectPlaylist = viewModel::selectPlaylist,
                                    onUpdateTargetBpm = viewModel::updateTargetBpm,
                                    onTrackClick = viewModel::handleTrackSelectionClick,
                                    onOpenBpmEditor = openBpmEditor,
                                    onMoveTrack = viewModel::moveTrack,
                                    onDropReorderTrack = viewModel::moveTrackToPosition,
                                    onDeleteTrack = viewModel::deleteTrack,
                                    onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                    onClearSelection = viewModel::clearSelection,
                                    onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onResolveBpms = { id -> viewModel.resolvePlaylistBpms(id, forceRescan = true) },
                                    onPrintPaceSheet = printAction,
                                    onOpenShortcuts = { shortcutsDialogOpen = true }
                                )
                                CadenceDestination.PLAYER -> CadencePlayerDeckPane(
                                    state = state,
                                    webViewController = webViewController,
                                    isFullscreen = isFullscreen,
                                    onUpdateTargetBpm = viewModel::updateTargetBpm,
                                    onStepTargetBpm = viewModel::stepTargetBpm,
                                    onToggleSmartHarmonic = viewModel::toggleSmartHarmonicMatch,
                                    onTogglePitchLock = viewModel::togglePreservePitch,
                                    onToggleMetronome = viewModel::toggleMetronome,
                                    onToggleRepeatSong = viewModel::toggleRepeatSong,
                                    onCycleRepeatMode = viewModel::cycleRepeatMode,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onPlayNext = viewModel::playNextTrack,
                                    onPlayPrevious = viewModel::playPreviousTrack,
                                    onSeekBySeconds = viewModel::seekBySeconds,
                                    onYouTubeTelemetry = viewModel::onYouTubeTelemetry,
                                    onYouTubeTrackEnded = viewModel::onYouTubeTrackEnded,
                                    onOpenBpmEditor = openBpmEditor,
                                    onOpenAudioDevicePicker = {
                                        viewModel.refreshAudioDevices()
                                        audioDeviceDialogOpen = true
                                    },
                                    onToggleFullscreen = onToggleFullscreen,
                                    onOpenExternalYouTube = onOpenExternalYouTube
                                )
                                CadenceDestination.LIBRARY -> CadenceLibraryPane(
                                    state = state,
                                    onSelectPlaylist = { id ->
                                        viewModel.selectPlaylist(id)
                                        activeDestName = CadenceDestination.QUEUE.name
                                    },
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onOpenImportDialog = { importDialogOpen = true },
                                    onPickLocalAudio = onPickLocalAudio,
                                    onGenerateCalibration = viewModel::generateCalibrationTracks,
                                    onExportSnapshot = onExportSnapshot,
                                    onImportSnapshot = onImportSnapshot
                                )
                                CadenceDestination.SETTINGS -> CadenceSettingsPane(
                                    state = state,
                                    onToggleSmartHarmonic = viewModel::toggleSmartHarmonicMatch,
                                    onTogglePitchLock = viewModel::togglePreservePitch,
                                    onUpdateSpeedBounds = viewModel::updateSpeedBounds,
                                    onToggleMetronome = viewModel::toggleMetronome,
                                    onToggleRepeatSong = viewModel::toggleRepeatSong,
                                    onToggleAudioSaver = viewModel::toggleAudioSaverMode,
                                    onAddCadencePreset = viewModel::addCadencePreset,
                                    onRemoveCadencePreset = viewModel::removeCadencePreset,
                                    onResetCadencePresets = viewModel::resetCadencePresets,
                                    onSettingsTextFocusChanged = { isTextInputFocused = it },
                                    onOpenAudioDevicePicker = {
                                        viewModel.refreshAudioDevices()
                                        audioDeviceDialogOpen = true
                                    },
                                    onPrintPaceSheet = printAction,
                                    onExportSnapshot = onExportSnapshot,
                                    onImportSnapshot = onImportSnapshot,
                                    onOpenNewWindow = onOpenNewWindow,
                                    onOpenShortcuts = { shortcutsDialogOpen = true }
                                )
                            }
                        }
                    }
                }
            } else {
                // TABLET / FOLDABLE / GOOGLEBOOK DESKTOP LAYOUT (>= 600.dp):
                // NavigationRail (widthIn min 88.dp) + 2 panes (600..1359.dp) or 3 panes (>= 1360.dp)
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showMiniPlayer && activeCalcForWeb != null) {
                            CompactNowPlayingMiniBar(
                                track = activeTrackForWeb,
                                playbackRate = activeCalcForWeb.playbackRate,
                                targetBpm = state.settings.targetBpm,
                                isPlaying = state.isPlaying,
                                webViewController = webViewController,
                                onOpenPlayer = { activeDestName = CadenceDestination.PLAYER.name },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onPlayNext = viewModel::playNextTrack,
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(end = 12.dp, top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .widthIn(min = 88.dp)
                                .fillMaxHeight()
                                .testTag("adaptive_nav_rail")
                        ) {
                            Spacer(Modifier.height(8.dp))
                            CadenceDestination.entries.forEach { dest ->
                                NavigationRailItem(
                                    selected = activeDest == dest,
                                    onClick = { activeDestName = dest.name },
                                    icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("rail_${dest.name.lowercase()}")
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            CadenceTooltipIconButton(
                                icon = CadenceIcons.Keyboard,
                                contentDescription = "Keyboard shortcuts",
                                tooltipText = "Shortcuts (F1)",
                                onClick = { shortcutsDialogOpen = true }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.isOffline) {
                                OfflineStatusBanner()
                            }

                            if (isTabletop) {
                                // Foldable tabletop posture: Player + Cadence Hero on top half, Queue below hinge
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("tabletop_posture_container"),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CadencePlayerDeckPane(
                                        state = state,
                                        webViewController = webViewController,
                                        isFullscreen = isFullscreen,
                                        onUpdateTargetBpm = viewModel::updateTargetBpm,
                                        onStepTargetBpm = viewModel::stepTargetBpm,
                                        onToggleSmartHarmonic = viewModel::toggleSmartHarmonicMatch,
                                        onTogglePitchLock = viewModel::togglePreservePitch,
                                        onToggleMetronome = viewModel::toggleMetronome,
                                        onToggleRepeatSong = viewModel::toggleRepeatSong,
                                        onCycleRepeatMode = viewModel::cycleRepeatMode,
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onPlayNext = viewModel::playNextTrack,
                                        onPlayPrevious = viewModel::playPreviousTrack,
                                        onSeekBySeconds = viewModel::seekBySeconds,
                                        onYouTubeTelemetry = viewModel::onYouTubeTelemetry,
                                        onYouTubeTrackEnded = viewModel::onYouTubeTrackEnded,
                                        onOpenBpmEditor = openBpmEditor,
                                        onOpenAudioDevicePicker = {
                                            viewModel.refreshAudioDevices()
                                            audioDeviceDialogOpen = true
                                        },
                                        onToggleFullscreen = onToggleFullscreen,
                                        onOpenExternalYouTube = onOpenExternalYouTube,
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                    CadenceTrackQueuePane(
                                        state = state,
                                        listState = trackListState,
                                        showPlaylistSwitcher = true,
                                        isCompactViewport = false,
                                        onOpenImportDialog = { importDialogOpen = true },
                                        onPickLocalAudio = onPickLocalAudio,
                                        onGenerateCalibration = viewModel::generateCalibrationTracks,
                                        onSelectPlaylist = viewModel::selectPlaylist,
                                        onUpdateTargetBpm = viewModel::updateTargetBpm,
                                        onTrackClick = viewModel::handleTrackSelectionClick,
                                        onOpenBpmEditor = openBpmEditor,
                                        onMoveTrack = viewModel::moveTrack,
                                        onDropReorderTrack = viewModel::moveTrackToPosition,
                                        onDeleteTrack = viewModel::deleteTrack,
                                        onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                        onClearSelection = viewModel::clearSelection,
                                        onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onResolveBpms = { id -> viewModel.resolvePlaylistBpms(id, forceRescan = true) },
                                        onPrintPaceSheet = printAction,
                                        onOpenShortcuts = { shortcutsDialogOpen = true },
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                }
                            } else if (isWide3Pane) {
                                // WIDE GOOGLEBOOK DESKTOP (>= 1360.dp): 3 content panes (Library + Queue + Player/Settings)
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("three_pane_workspace"),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CadenceLibraryPane(
                                        state = state,
                                        onSelectPlaylist = viewModel::selectPlaylist,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                        onOpenImportDialog = { importDialogOpen = true },
                                        onPickLocalAudio = onPickLocalAudio,
                                        onGenerateCalibration = viewModel::generateCalibrationTracks,
                                        onExportSnapshot = onExportSnapshot,
                                        onImportSnapshot = onImportSnapshot,
                                        modifier = Modifier.width(280.dp).fillMaxHeight()
                                    )
                                    CadenceTrackQueuePane(
                                        state = state,
                                        listState = trackListState,
                                        showPlaylistSwitcher = false,
                                        isCompactViewport = false,
                                        onOpenImportDialog = { importDialogOpen = true },
                                        onPickLocalAudio = onPickLocalAudio,
                                        onGenerateCalibration = viewModel::generateCalibrationTracks,
                                        onSelectPlaylist = viewModel::selectPlaylist,
                                        onUpdateTargetBpm = viewModel::updateTargetBpm,
                                        onTrackClick = viewModel::handleTrackSelectionClick,
                                        onOpenBpmEditor = openBpmEditor,
                                        onMoveTrack = viewModel::moveTrack,
                                        onDropReorderTrack = viewModel::moveTrackToPosition,
                                        onDeleteTrack = viewModel::deleteTrack,
                                        onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                        onClearSelection = viewModel::clearSelection,
                                        onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onResolveBpms = { id -> viewModel.resolvePlaylistBpms(id, forceRescan = true) },
                                        onPrintPaceSheet = printAction,
                                        onOpenShortcuts = { shortcutsDialogOpen = true },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                    Box(modifier = Modifier.width(440.dp).fillMaxHeight()) {
                                        if (activeDest == CadenceDestination.SETTINGS) {
                                            CadenceSettingsPane(
                                                state = state,
                                                onToggleSmartHarmonic = viewModel::toggleSmartHarmonicMatch,
                                                onTogglePitchLock = viewModel::togglePreservePitch,
                                                onUpdateSpeedBounds = viewModel::updateSpeedBounds,
                                                onToggleMetronome = viewModel::toggleMetronome,
                                                onToggleRepeatSong = viewModel::toggleRepeatSong,
                                                onToggleAudioSaver = viewModel::toggleAudioSaverMode,
                                    onAddCadencePreset = viewModel::addCadencePreset,
                                    onRemoveCadencePreset = viewModel::removeCadencePreset,
                                    onResetCadencePresets = viewModel::resetCadencePresets,
                                    onSettingsTextFocusChanged = { isTextInputFocused = it },
                                                onOpenAudioDevicePicker = {
                                                    viewModel.refreshAudioDevices()
                                                    audioDeviceDialogOpen = true
                                                },
                                                onPrintPaceSheet = printAction,
                                                onExportSnapshot = onExportSnapshot,
                                                onImportSnapshot = onImportSnapshot,
                                                onOpenNewWindow = onOpenNewWindow,
                                                onOpenShortcuts = { shortcutsDialogOpen = true }
                                            )
                                        } else {
                                            CadencePlayerDeckPane(
                                                state = state,
                                                webViewController = webViewController,
                                                isFullscreen = isFullscreen,
                                                onUpdateTargetBpm = viewModel::updateTargetBpm,
                                                onStepTargetBpm = viewModel::stepTargetBpm,
                                                onToggleSmartHarmonic = viewModel::toggleSmartHarmonicMatch,
                                                onTogglePitchLock = viewModel::togglePreservePitch,
                                                onToggleMetronome = viewModel::toggleMetronome,
                                                onToggleRepeatSong = viewModel::toggleRepeatSong,
                                                onCycleRepeatMode = viewModel::cycleRepeatMode,
                                                onTogglePlayPause = viewModel::togglePlayPause,
                                                onPlayNext = viewModel::playNextTrack,
                                                onPlayPrevious = viewModel::playPreviousTrack,
                                                onSeekBySeconds = viewModel::seekBySeconds,
                                                onYouTubeTelemetry = viewModel::onYouTubeTelemetry,
                                                onYouTubeTrackEnded = viewModel::onYouTubeTrackEnded,
                                                onOpenBpmEditor = openBpmEditor,
                                                onOpenAudioDevicePicker = {
                                                    viewModel.refreshAudioDevices()
                                                    audioDeviceDialogOpen = true
                                                },
                                                onToggleFullscreen = onToggleFullscreen,
                                                onOpenExternalYouTube = onOpenExternalYouTube
                                            )
                                        }
                                    }
                                }
                            } else {
                                // MEDIUM / SNAP-HALF GOOGLEBOOK (600..1359.dp): At most 2 content panes with draggable divider
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("two_pane_workspace")
                                ) {
                                    val available = maxWidth
                                    val minPrimary = if (available >= 700.dp) 420.dp else 260.dp
                                    val maxPrimary = (available - 272.dp).coerceAtLeast(minPrimary)
                                    val clampedPrimary = primaryPaneDp.dp.coerceIn(minPrimary, maxPrimary)

                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .width(clampedPrimary)
                                                .fillMaxHeight()
                                                .testTag("primary_pane_container")
                                        ) {
                                            when (activeDest) {
                                                CadenceDestination.LIBRARY -> CadenceLibraryPane(
                                                    state = state,
                                                    onSelectPlaylist = { id ->
                                                        viewModel.selectPlaylist(id)
                                                        activeDestName = CadenceDestination.QUEUE.name
                                                    },
                                                    onDeletePlaylist = viewModel::deletePlaylist,
                                                    onOpenImportDialog = { importDialogOpen = true },
                                                    onPickLocalAudio = onPickLocalAudio,
                                                    onGenerateCalibration = viewModel::generateCalibrationTracks,
                                                    onExportSnapshot = onExportSnapshot,
                                                    onImportSnapshot = onImportSnapshot
                                                )
                                                else -> CadenceTrackQueuePane(
                                                    state = state,
                                                    listState = trackListState,
                                                    showPlaylistSwitcher = true,
                                                    isCompactViewport = false,
                                                    onOpenImportDialog = { importDialogOpen = true },
                                                    onPickLocalAudio = onPickLocalAudio,
                                                    onGenerateCalibration = viewModel::generateCalibrationTracks,
                                                    onSelectPlaylist = viewModel::selectPlaylist,
                                                    onUpdateTargetBpm = viewModel::updateTargetBpm,
                                                    onTrackClick = viewModel::handleTrackSelectionClick,
                                                    onOpenBpmEditor = openBpmEditor,
                                                    onMoveTrack = viewModel::moveTrack,
                                                    onDropReorderTrack = viewModel::moveTrackToPosition,
                                                    onDeleteTrack = viewModel::deleteTrack,
                                                    onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                                    onClearSelection = viewModel::clearSelection,
                                                    onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onResolveBpms = { id -> viewModel.resolvePlaylistBpms(id, forceRescan = true) },
                                                    onPrintPaceSheet = printAction,
                                                    onOpenShortcuts = { shortcutsDialogOpen = true }
                                                )
                                            }
                                        }

                                        DraggableSplitDivider(
                                            onDragDeltaDp = { delta ->
                                                primaryPaneDp = (primaryPaneDp + delta.value)
                                                    .coerceIn(minPrimary.value, maxPrimary.value)
                                            },
                                            modifier = Modifier.testTag("pane_split_divider")
                                        )

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("secondary_pane_container")
                                        ) {
                                            if (activeDest == CadenceDestination.SETTINGS) {
                                                CadenceSettingsPane(
                                                    state = state,
                                                    onToggleSmartHarmonic = viewModel::toggleSmartHarmonicMatch,
                                                    onTogglePitchLock = viewModel::togglePreservePitch,
                                                    onUpdateSpeedBounds = viewModel::updateSpeedBounds,
                                                    onToggleMetronome = viewModel::toggleMetronome,
                                                    onToggleRepeatSong = viewModel::toggleRepeatSong,
                                                    onToggleAudioSaver = viewModel::toggleAudioSaverMode,
                                    onAddCadencePreset = viewModel::addCadencePreset,
                                    onRemoveCadencePreset = viewModel::removeCadencePreset,
                                    onResetCadencePresets = viewModel::resetCadencePresets,
                                    onSettingsTextFocusChanged = { isTextInputFocused = it },
                                                    onOpenAudioDevicePicker = {
                                                        viewModel.refreshAudioDevices()
                                                        audioDeviceDialogOpen = true
                                                    },
                                                    onPrintPaceSheet = printAction,
                                                    onExportSnapshot = onExportSnapshot,
                                                    onImportSnapshot = onImportSnapshot,
                                                    onOpenNewWindow = onOpenNewWindow,
                                                    onOpenShortcuts = { shortcutsDialogOpen = true }
                                                )
                                            } else {
                                                CadencePlayerDeckPane(
                                                    state = state,
                                                    webViewController = webViewController,
                                                    isFullscreen = isFullscreen,
                                                    onUpdateTargetBpm = viewModel::updateTargetBpm,
                                                    onStepTargetBpm = viewModel::stepTargetBpm,
                                                    onToggleSmartHarmonic = viewModel::toggleSmartHarmonicMatch,
                                                    onTogglePitchLock = viewModel::togglePreservePitch,
                                                    onToggleMetronome = viewModel::toggleMetronome,
                                                    onToggleRepeatSong = viewModel::toggleRepeatSong,
                                                    onCycleRepeatMode = viewModel::cycleRepeatMode,
                                                    onTogglePlayPause = viewModel::togglePlayPause,
                                                    onPlayNext = viewModel::playNextTrack,
                                                    onPlayPrevious = viewModel::playPreviousTrack,
                                                    onSeekBySeconds = viewModel::seekBySeconds,
                                                    onYouTubeTelemetry = viewModel::onYouTubeTelemetry,
                                                    onYouTubeTrackEnded = viewModel::onYouTubeTrackEnded,
                                                    onOpenBpmEditor = openBpmEditor,
                                                    onOpenAudioDevicePicker = {
                                                        viewModel.refreshAudioDevices()
                                                        audioDeviceDialogOpen = true
                                                    },
                                                    onToggleFullscreen = onToggleFullscreen,
                                                    onOpenExternalYouTube = onOpenExternalYouTube
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dialogs (all preserve draft state across recreate() and dismiss on Esc)
        if (importDialogOpen) {
            ImportYouTubePlaylistDialog(
                urlDraft = importUrlDraft,
                onUrlDraftChange = { importUrlDraft = it },
                canAppendToCurrent = state.activePlaylist?.source == TrackSource.YOUTUBE_MUSIC,
                appendToCurrent = appendToCurrentDraft,
                onAppendToCurrentChange = { appendToCurrentDraft = it },
                isImporting = state.isImporting,
                onDismiss = {
                    importDialogOpen = false
                    isTextInputFocused = false
                },
                onSubmit = { url, append ->
                    importDialogOpen = false
                    isTextInputFocused = false
                    viewModel.importYouTubePlaylist(url, appendToCurrent = append)
                },
                onTextFocusChanged = { isTextInputFocused = it }
            )
        }

        val trackBeingEdited = state.activePlaylist?.tracks?.firstOrNull { it.id == editingTrackId }
        if (trackBeingEdited != null) {
            TrackBpmEditorDialog(
                track = trackBeingEdited,
                settings = state.settings,
                bpmDraft = bpmDraft,
                onBpmDraftChange = { bpmDraft = it },
                tapTempoBpm = state.tapTempoPreviewBpm,
                onTapBeat = {
                    val bpm = viewModel.recordTapTempo()
                    if (bpm != null) {
                        bpmDraft = "%.1f".format(bpm)
                    }
                },
                onResetTap = {
                    viewModel.resetTapTempo()
                    bpmDraft = ""
                },
                onDismiss = {
                    editingTrackId = null
                    isTextInputFocused = false
                },
                onSave = { bpm, fromTap ->
                    viewModel.updateTrackBpm(
                        trackBeingEdited.id,
                        bpm,
                        if (fromTap) BpmSource.USER_TAP else BpmSource.USER_MANUAL
                    )
                    editingTrackId = null
                    isTextInputFocused = false
                },
                onTextFocusChanged = { isTextInputFocused = it }
            )
        }

        if (shortcutsDialogOpen) {
            KeyboardShortcutsDialog(onDismiss = { shortcutsDialogOpen = false })
        }

        if (audioDeviceDialogOpen) {
            AudioOutputPickerDialog(
                devices = state.audioOutputDevices,
                selectedDeviceId = state.selectedAudioDeviceId,
                onSelect = viewModel::selectAudioOutputDevice,
                onDismiss = { audioDeviceDialogOpen = false }
            )
        }
    }
}

@Composable
private fun OfflineStatusBanner() {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_status_badge")
    ) {
        Text(
            text = "Offline mode — Local audio & cached BPMs ready; YouTube Music streaming needs connectivity.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun CadenceLibraryPane(
    state: CadenceUiState,
    onSelectPlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onGenerateCalibration: () -> Unit,
    onExportSnapshot: () -> Unit,
    onImportSnapshot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Playlists",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onOpenImportDialog,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("YouTube", maxLines = 1, softWrap = false)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onPickLocalAudio,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("Local", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onGenerateCalibration,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("Calibrate", maxLines = 1, softWrap = false)
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.playlists.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No playlists imported yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize().padding(end = 12.dp)
                    ) {
                        items(state.playlists, key = { it.id }) { pl ->
                            val isActive = pl.id == state.activePlaylist?.id
                            Surface(
                                onClick = { onSelectPlaylist(pl.id) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pl.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${pl.tracks.size} tracks · ${if (pl.source == TrackSource.YOUTUBE_MUSIC) "YouTube Music" else "Local Audio"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    CadenceTooltipIconButton(
                                        icon = CadenceIcons.Delete,
                                        contentDescription = "Delete ${pl.name}",
                                        tooltipText = "Delete playlist",
                                        onClick = { onDeletePlaylist(pl.id) }
                                    )
                                }
                            }
                        }
                    }
                    DraggableVerticalScrollbar(
                        listState = listState,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportSnapshot,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("Export", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onImportSnapshot,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("Restore", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CadenceSettingsPane(
    state: CadenceUiState,
    onToggleSmartHarmonic: (Boolean) -> Unit,
    onTogglePitchLock: (Boolean) -> Unit,
    onUpdateSpeedBounds: (Float, Float) -> Unit,
    onToggleMetronome: (Boolean) -> Unit,
    onToggleRepeatSong: () -> Unit,
    onToggleAudioSaver: (Boolean) -> Unit,
    onAddCadencePreset: (Int) -> Unit,
    onRemoveCadencePreset: (Int) -> Unit,
    onResetCadencePresets: () -> Unit,
    onSettingsTextFocusChanged: (Boolean) -> Unit,
    onOpenAudioDevicePicker: () -> Unit,
    onPrintPaceSheet: () -> Unit,
    onExportSnapshot: () -> Unit,
    onImportSnapshot: () -> Unit,
    onOpenNewWindow: () -> Unit,
    onOpenShortcuts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    var presetBpmDraft by rememberSaveable { mutableStateOf("") }
    val submitPreset: () -> Unit = {
        val parsed = presetBpmDraft.trim().toIntOrNull()
        if (parsed != null) {
            onAddCadencePreset(parsed)
            if (parsed in 120..210) {
                presetBpmDraft = ""
            }
        }
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(text = "Cadence Settings", style = MaterialTheme.typography.titleLarge)

            // Customizable Queue BPM Presets card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Queue BPM Presets",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tap a preset to remove it, or add custom BPMs (120–210) shown at the top of the Queue tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onResetCadencePresets,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("reset_presets_button")
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text("Reset", maxLines = 1, softWrap = false)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        state.settings.cadencePresets.forEach { preset ->
                            val canRemove = state.settings.cadencePresets.size > 1
                            Surface(
                                onClick = { if (canRemove) onRemoveCadencePreset(preset) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                                    .testTag("settings_preset_$preset")
                                    .pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (canRemove) "$preset ×" else "$preset",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = presetBpmDraft,
                            onValueChange = { input ->
                                presetBpmDraft = input.filter { it.isDigit() }.take(3)
                            },
                            placeholder = { Text("Add BPM (120–210)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitPreset() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_preset_bpm_field")
                                .onFocusChanged { onSettingsTextFocusChanged(it.isFocused) }
                        )
                        Button(
                            onClick = submitPreset,
                            enabled = presetBpmDraft.toIntOrNull() in 120..210,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minWidth = 64.dp, minHeight = 52.dp)
                                .testTag("add_preset_bpm_button")
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text("Add", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            SettingsToggleRow(
                title = "Smart Half/Double-Time Match",
                subtitle = "Matches 85 BPM tracks to 170 BPM at 1.00× (2 steps per beat) instead of 2.00×.",
                checked = state.settings.smartHarmonicMatch,
                onCheckedChange = onToggleSmartHarmonic
            )

            SettingsToggleRow(
                title = "Preserve Vocal Pitch",
                subtitle = "Time-stretch tempo without chipmunk vocals on YouTube Music and local audio.",
                checked = state.settings.preservePitch,
                onCheckedChange = onTogglePitchLock
            )

            SettingsToggleRow(
                title = "Audio-Saver Video Quality (240p)",
                subtitle = "Lowers YouTube video resolution to 240p while keeping smooth audio quality to save battery and data.",
                checked = state.settings.audioSaverMode,
                onCheckedChange = onToggleAudioSaver
            )

            SettingsToggleRow(
                title = "Repeat Current Song",
                subtitle = "Loop the active song continuously at ${state.settings.targetBpm} BPM.",
                checked = state.settings.repeatMode == RepeatMode.REPEAT_ONE,
                onCheckedChange = { onToggleRepeatSong() }
            )

            SettingsToggleRow(
                title = "Cadence Metronome Click",
                subtitle = "Plays a subtle beat click at ${state.settings.targetBpm} BPM during playback.",
                checked = state.settings.metronomeEnabled,
                onCheckedChange = onToggleMetronome
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Max Speed Multiplier: ${"%.2f×".format(state.settings.maxSpeed)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = state.settings.maxSpeed,
                        onValueChange = { onUpdateSpeedBounds(state.settings.minSpeed, it) },
                        valueRange = 1.15f..2.00f
                    )
                    Text(
                        text = "Min Speed Multiplier: ${"%.2f×".format(state.settings.minSpeed)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = state.settings.minSpeed,
                        onValueChange = { onUpdateSpeedBounds(it, state.settings.maxSpeed) },
                        valueRange = 0.50f..0.95f
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(text = "Tools & Workspace", style = MaterialTheme.typography.titleMedium)

            FilledTonalButton(
                onClick = onOpenAudioDevicePicker,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .pointerHoverIcon(PointerIcon.Hand)
            ) {
                Text("Select Audio Output Device", maxLines = 1, softWrap = false)
            }

            OutlinedButton(
                onClick = onPrintPaceSheet,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("print_pace_sheet_button")
                    .pointerHoverIcon(PointerIcon.Hand)
            ) {
                Text("Print Run Pace Sheet (PDF)", maxLines = 1, softWrap = false)
            }

            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportSnapshot,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("Export JSON", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onImportSnapshot,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("Import JSON", maxLines = 1, softWrap = false)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenNewWindow,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("New Window", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenShortcuts,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text("Shortcuts", maxLines = 1, softWrap = false)
                }
            }

            Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .pointerHoverIcon(PointerIcon.Hand)
            )
        }
    }
}

@Composable
private fun CompactNowPlayingMiniBar(
    track: Track,
    playbackRate: Float,
    targetBpm: Int,
    isPlaying: Boolean,
    webViewController: RetainedYouTubeWebViewController?,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("compact_mini_player")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .clickable(onClick = onOpenPlayer)
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (track.source == TrackSource.YOUTUBE_MUSIC && webViewController != null) {
                YouTubeMiniPlayerStage(controller = webViewController)
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CadenceIcons.PulseWave,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${TempoEngine.formatRate(playbackRate)} · $targetBpm BPM",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledIconButton(
                onClick = onTogglePlayPause,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("mini_play_pause_button")
                    .pointerHoverIcon(PointerIcon.Hand)
            ) {
                Icon(
                    imageVector = if (isPlaying) CadenceIcons.Pause else CadenceIcons.Play,
                    contentDescription = if (isPlaying) "Pause" else "Play"
                )
            }

            IconButton(
                onClick = onPlayNext,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("mini_next_button")
                    .pointerHoverIcon(PointerIcon.Hand)
            ) {
                Icon(
                    imageVector = CadenceIcons.SkipNext,
                    contentDescription = "Next track",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

private fun iconForDestination(dest: CadenceDestination) = when (dest) {
    CadenceDestination.QUEUE -> CadenceIcons.QueueMusic
    CadenceDestination.PLAYER -> CadenceIcons.Speed
    CadenceDestination.LIBRARY -> CadenceIcons.LibraryMusic
    CadenceDestination.SETTINGS -> CadenceIcons.Settings
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
