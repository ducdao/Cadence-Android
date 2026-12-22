package com.droid.cadence.ui.screen

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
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
import com.droid.cadence.ui.theme.CadenceMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    var renamingPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var renamePlaylistDraft by rememberSaveable { mutableStateOf("") }
    var shortcutsDialogOpen by rememberSaveable { mutableStateOf(false) }
    var audioDeviceDialogOpen by rememberSaveable { mutableStateOf(false) }
    var paceSheetDialogOpen by rememberSaveable { mutableStateOf(false) }
    var primaryPaneDp by rememberSaveable { mutableFloatStateOf(460f) }
    var hasActivatedYouTubeStage by rememberSaveable { mutableStateOf(false) }
    var isTextInputFocused by remember { mutableStateOf(false) }
    val trackListState = rememberLazyListState()

    val latestActivity by rememberUpdatedState(activity)
    val latestOnCopyDroppedUri by rememberUpdatedState(onCopyDroppedUri)

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onRecordAudioPermissionResult(granted)
    }

    LaunchedEffect(state.liveBpmScan?.needsAudioPermission) {
        if (state.liveBpmScan?.needsAudioPermission == true) {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Keep retained YouTube WebView synced once playback, live BPM scan, or Player tab is activated
    val activeTrackForWeb = state.activeTrack
    val activeCalcForWeb = activeTrackForWeb?.let { state.tempoFor(it) }
    val effectiveWebRate = state.effectivePlaybackRateOverride ?: activeCalcForWeb?.playbackRate ?: 1.0f
    val isYouTubeTrackSelected = activeTrackForWeb != null &&
        activeTrackForWeb.source == TrackSource.YOUTUBE_MUSIC &&
        !activeTrackForWeb.videoId.isNullOrBlank()
    if (isYouTubeTrackSelected && (state.isPlaying || activeDest == CadenceDestination.PLAYER || state.liveBpmScan != null)) {
        hasActivatedYouTubeStage = true
    } else if (!isYouTubeTrackSelected) {
        hasActivatedYouTubeStage = false
    }
    LaunchedEffect(
        webViewController,
        hasActivatedYouTubeStage,
        activeTrackForWeb?.id,
        activeTrackForWeb?.videoId,
        activeTrackForWeb?.source,
        state.activePlaylist?.youtubePlaylistId,
        effectiveWebRate,
        state.settings.preservePitch,
        state.settings.repeatMode,
        state.settings.audioSaverMode,
        state.isPlaying
    ) {
        val controller = webViewController ?: return@LaunchedEffect
        controller.bindCallbacks(
            onTelemetry = viewModel::onYouTubeTelemetry,
            onEnded = viewModel::onYouTubeTrackEnded,
            onListenProgress = viewModel::onWebAudioListenProgress,
            onListenResult = viewModel::onWebAudioListenResult,
            onListenFallback = viewModel::onWebAudioListenFallback
        )
        if (isYouTubeTrackSelected && hasActivatedYouTubeStage && activeTrackForWeb != null) {
            controller.syncState(
                videoId = activeTrackForWeb.videoId,
                playlistId = state.activePlaylist?.youtubePlaylistId,
                rate = effectiveWebRate,
                preservePitch = state.settings.preservePitch,
                isPlaying = state.isPlaying,
                repeatOne = state.settings.repeatMode == RepeatMode.REPEAT_ONE,
                audioSaverMode = state.settings.audioSaverMode
            )
        } else if (!isYouTubeTrackSelected) {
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

    LaunchedEffect(state.liveBpmScan?.scanId, webViewController) {
        val controller = webViewController ?: return@LaunchedEffect
        val scan = state.liveBpmScan
        if (scan != null) {
            controller.startLiveBpmListen(scan.scanId, scan.targetSeconds * 1000)
        } else {
            controller.stopLiveBpmListen()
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
                Icon(CadenceIcons.FullscreenExit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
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
                val started = CadencePrintHelper.printPaceSheet(act, pl, state.settings)
                if (!started) {
                    viewModel.showErrorMessage("Printing is not available on this device.")
                }
            }
        } else {
            viewModel.showTransientMessage("Import or create a playlist before viewing the Pace Sheet.")
        }
    }

    val openPaceSheetAction: () -> Unit = {
        if (state.activePlaylist != null) {
            paceSheetDialogOpen = true
        } else {
            viewModel.showTransientMessage("Import or create a playlist before viewing the Pace Sheet.")
        }
    }

    // Strict 4-point foreign Drag-and-Drop target on the workspace
    val rootDropTarget = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val androidEvent = event.toAndroidDragEvent()
                val clip = androidEvent.clipData ?: return false
                if (clip.itemCount == 0) return false

                // 1. Check if this is an internal reorder text drop (handled by TrackQueueRow / Library row)
                val firstText = clip.getItemAt(0).text?.toString()
                if (firstText != null && (firstText.startsWith("cadence-track:") || firstText.startsWith("cadence-playlist:"))) {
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

            val openRenamePlaylist: (Playlist) -> Unit = { playlist ->
                renamingPlaylistId = playlist.id
                renamePlaylistDraft = playlist.name
            }

            if (isCompact) {
                // COMPACT PHONE LAYOUT (< 600.dp): Bottom NavigationBar + SINGLE persistent YouTube stage across ALL 4 tabs
                // Keeping the WebView in one permanent keyed slot guarantees zero removeView/addView reparenting or audio cutouts on tab switches.
                // Defer mounting until playback, Player tab, or BPM scan activates so cold launch renders pure Compose with zero black WebView flash.
                val showCompactYouTubeDock = isYouTubeTrackSelected &&
                    hasActivatedYouTubeStage &&
                    webViewController != null

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (showCompactYouTubeDock && activeTrackForWeb != null && webViewController != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                ) {
                                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (!playerDeckVisible && activeCalcForWeb != null) {
                                                CompactNowPlayingHeaderRow(
                                                    track = activeTrackForWeb,
                                                    playbackRate = effectiveWebRate,
                                                    targetBpm = state.settings.targetBpm,
                                                    isPlaying = state.isPlaying,
                                                    onOpenPlayer = { activeDestName = CadenceDestination.PLAYER.name },
                                                    onTogglePlayPause = viewModel::togglePlayPause,
                                                    onPlayNext = viewModel::playNextTrack,
                                                    modifier = Modifier.testTag("compact_mini_player")
                                                )
                                            }
                                            key("persistent_compact_youtube_stage") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(RetainedYouTubeWebViewController.MINI_PLAYER_MIN_HEIGHT_DP.dp)
                                                ) {
                                                    YouTubeMiniPlayerStage(controller = webViewController)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (showMiniPlayer && activeCalcForWeb != null) {
                                CompactNowPlayingMiniBar(
                                    track = activeTrackForWeb,
                                    playbackRate = effectiveWebRate,
                                    targetBpm = state.settings.targetBpm,
                                    isPlaying = state.isPlaying,
                                    webViewController = null,
                                    onOpenPlayer = { activeDestName = CadenceDestination.PLAYER.name },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onPlayNext = viewModel::playNextTrack,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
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
                        AnimatedVisibility(
                            visible = state.isOffline,
                            enter = CadenceMotion.bannerEnter,
                            exit = CadenceMotion.bannerExit
                        ) {
                            OfflineStatusBanner()
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (activeDest) {
                                CadenceDestination.QUEUE -> CadenceTrackQueuePane(
                                    state = state,
                                    listState = trackListState,
                                    showPlaylistSwitcher = true,
                                    isCompactViewport = true,
                                    onOpenImportDialog = { importDialogOpen = true },
                                    onPickLocalAudio = onPickLocalAudio,
                                    onGenerateCalibration = viewModel::generateCalibrationTracks,
                                    onSelectPlaylist = viewModel::selectPlaylist,
                                    onUpdateTargetBpm = viewModel::updateTargetBpm,
                                    onTrackClick = viewModel::handleTrackSelectionClick,
                                    onOpenBpmEditor = openBpmEditor,
                                    onMoveTrack = viewModel::moveTrack,
                                    onDropReorderTrack = viewModel::moveTrackToPosition,
                                    onLiveReorderTrack = viewModel::moveTrackLive,
                                    onCommitTrackOrder = viewModel::commitTrackOrder,
                                    onDeleteTrack = viewModel::deleteTrack,
                                    onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onRenamePlaylist = openRenamePlaylist,
                                    onClearSelection = viewModel::clearSelection,
                                    onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                    onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
                                    onResolveBpms = viewModel::rescanAllPlaylistBpmsByListening,
                                    onPrintPaceSheet = openPaceSheetAction,
                                    onOpenShortcuts = { shortcutsDialogOpen = true }
                                )
                                CadenceDestination.PLAYER -> CadencePlayerDeckPane(
                                    state = state,
                                    webViewController = webViewController,
                                    isFullscreen = isFullscreen,
                                    embedYouTubeStage = false,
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
                                    onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                    onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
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
                                    onRenamePlaylist = openRenamePlaylist,
                                    onMovePlaylist = viewModel::movePlaylist,
                                    onLiveReorderPlaylist = viewModel::movePlaylistLive,
                                    onCommitPlaylistOrder = viewModel::commitPlaylistOrder,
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
                                    onUpdateBpmScanDuration = viewModel::updateBpmScanDurationSeconds,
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
                            AnimatedVisibility(
                                visible = state.isOffline,
                                enter = CadenceMotion.bannerEnter,
                                exit = CadenceMotion.bannerExit
                            ) {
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
                                        onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                        onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                        onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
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
                                    onLiveReorderTrack = viewModel::moveTrackLive,
                                    onCommitTrackOrder = viewModel::commitTrackOrder,
                                        onDeleteTrack = viewModel::deleteTrack,
                                        onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                    onRenamePlaylist = openRenamePlaylist,
                                        onClearSelection = viewModel::clearSelection,
                                        onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                    onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
                                    onResolveBpms = viewModel::rescanAllPlaylistBpmsByListening,
                                        onPrintPaceSheet = openPaceSheetAction,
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
                                    onRenamePlaylist = openRenamePlaylist,
                                        onMovePlaylist = viewModel::movePlaylist,
                                        onLiveReorderPlaylist = viewModel::movePlaylistLive,
                                        onCommitPlaylistOrder = viewModel::commitPlaylistOrder,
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
                                    onLiveReorderTrack = viewModel::moveTrackLive,
                                    onCommitTrackOrder = viewModel::commitTrackOrder,
                                        onDeleteTrack = viewModel::deleteTrack,
                                        onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                    onRenamePlaylist = openRenamePlaylist,
                                        onClearSelection = viewModel::clearSelection,
                                        onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                    onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
                                    onResolveBpms = viewModel::rescanAllPlaylistBpmsByListening,
                                        onPrintPaceSheet = openPaceSheetAction,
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
                                    onUpdateBpmScanDuration = viewModel::updateBpmScanDurationSeconds,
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
                                                onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                                onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                                onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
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
                                    onRenamePlaylist = openRenamePlaylist,
                                                    onMovePlaylist = viewModel::movePlaylist,
                                                    onLiveReorderPlaylist = viewModel::movePlaylistLive,
                                                    onCommitPlaylistOrder = viewModel::commitPlaylistOrder,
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
                                    onLiveReorderTrack = viewModel::moveTrackLive,
                                    onCommitTrackOrder = viewModel::commitTrackOrder,
                                                    onDeleteTrack = viewModel::deleteTrack,
                                                    onDeleteSelectedTracks = viewModel::deleteSelectedTracks,
                                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onRenamePlaylist = openRenamePlaylist,
                                                    onClearSelection = viewModel::clearSelection,
                                                    onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                    onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                    onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
                                    onResolveBpms = viewModel::rescanAllPlaylistBpmsByListening,
                                                    onPrintPaceSheet = openPaceSheetAction,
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
                                    onUpdateBpmScanDuration = viewModel::updateBpmScanDurationSeconds,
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
                                                    onScanTrackBpm = { track -> viewModel.scanTrackBpm(track.id) },
                                                    onCancelLiveBpmScan = { viewModel.cancelLiveBpmScan() },
                                                    onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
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
                onListenScanBpm = {
                    editingTrackId = null
                    isTextInputFocused = false
                    viewModel.scanTrackBpm(trackBeingEdited.id)
                },
                onChangeScanDuration = viewModel::updateBpmScanDurationSeconds,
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

        val paceSheetPlaylist = state.activePlaylist
        if (paceSheetDialogOpen && paceSheetPlaylist != null) {
            PaceSheetPreviewDialog(
                playlist = paceSheetPlaylist,
                settings = state.settings,
                onPrintPdf = {
                    paceSheetDialogOpen = false
                    printAction()
                },
                onDismiss = { paceSheetDialogOpen = false }
            )
        }

        val playlistBeingRenamed = state.playlists.firstOrNull { it.id == renamingPlaylistId }
        if (playlistBeingRenamed != null) {
            RenamePlaylistDialog(
                nameDraft = renamePlaylistDraft,
                onNameDraftChange = { renamePlaylistDraft = it },
                onDismiss = {
                    renamingPlaylistId = null
                    isTextInputFocused = false
                },
                onSave = { newName ->
                    viewModel.renamePlaylist(playlistBeingRenamed.id, newName)
                    renamingPlaylistId = null
                    isTextInputFocused = false
                },
                onTextFocusChanged = { isTextInputFocused = it }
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
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = CadenceIcons.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Offline mode — Local audio & cached BPMs ready; YouTube Music streaming needs connectivity.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CadenceLibraryPane(
    state: CadenceUiState,
    onSelectPlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRenamePlaylist: (Playlist) -> Unit = {},
    onMovePlaylist: (playlistId: String, delta: Int) -> Unit,
    onLiveReorderPlaylist: (playlistId: String, targetIndex: Int) -> Unit,
    onCommitPlaylistOrder: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onGenerateCalibration: () -> Unit,
    onExportSnapshot: () -> Unit,
    onImportSnapshot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var draggingPlaylistId by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }
    val latestOnLiveReorder by rememberUpdatedState(onLiveReorderPlaylist)
    val latestOnCommitOrder by rememberUpdatedState(onCommitPlaylistOrder)

    fun handleDragDelta(playlistId: String, deltaY: Float) {
        if (draggingPlaylistId != playlistId) return
        draggingOffsetY += deltaY
        val layoutInfo = listState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        val currentItem = visibleItems.firstOrNull { it.key == playlistId } ?: return
        val currentCenter = currentItem.offset + currentItem.size / 2f + draggingOffsetY

        // Live swap with neighbor above/below as soon as midpoint is crossed, adjusting offset seamlessly
        if (draggingOffsetY > 0f) {
            val nextItem = visibleItems.firstOrNull { it.index == currentItem.index + 1 }
            if (nextItem != null && currentCenter > nextItem.offset + nextItem.size / 2f) {
                latestOnLiveReorder(playlistId, nextItem.index)
                draggingOffsetY -= (nextItem.offset - currentItem.offset).toFloat()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else if (draggingOffsetY < 0f) {
            val prevItem = visibleItems.firstOrNull { it.index == currentItem.index - 1 }
            if (prevItem != null && currentCenter < prevItem.offset + prevItem.size / 2f) {
                latestOnLiveReorder(playlistId, prevItem.index)
                draggingOffsetY += (currentItem.offset - prevItem.offset).toFloat()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        // Gentle edge auto-scroll when dragging near top/bottom of a long playlist list
        val edgeThreshold = 64f
        if (currentCenter < layoutInfo.viewportStartOffset + edgeThreshold && listState.canScrollBackward) {
            scope.launch { listState.scrollBy(-14f) }
        } else if (currentCenter > layoutInfo.viewportEndOffset - edgeThreshold && listState.canScrollForward) {
            scope.launch { listState.scrollBy(14f) }
        }
    }

    fun finishPlaylistDrag() {
        if (draggingPlaylistId != null) {
            draggingPlaylistId = null
            draggingOffsetY = 0f
            latestOnCommitOrder()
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = CadenceIcons.LibraryMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Playlists",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                    Icon(CadenceIcons.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
                    Icon(CadenceIcons.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Calibrate", maxLines = 1, softWrap = false)
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.playlists.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CadenceIcons.LibraryMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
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
                        itemsIndexed(state.playlists, key = { _, pl -> pl.id }) { index, pl ->
                            val isActive = pl.id == state.activePlaylist?.id
                            val isDragging = draggingPlaylistId == pl.id
                            val canMoveUp = index > 0
                            val canMoveDown = index < state.playlists.lastIndex
                            var menuExpanded by remember { mutableStateOf(false) }

                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging) 1.025f else 1.0f,
                                animationSpec = CadenceMotion.fastSpatial(),
                                label = "playlistDragScale"
                            )
                            val dragElevation by animateDpAsState(
                                targetValue = if (isDragging) 10.dp else 0.dp,
                                animationSpec = CadenceMotion.quickSpatial(),
                                label = "playlistDragElevation"
                            )
                            val rowColor by animateColorAsState(
                                targetValue = when {
                                    isDragging -> MaterialTheme.colorScheme.primaryContainer
                                    isActive -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = CadenceMotion.colorSpec,
                                label = "playlistRowColor"
                            )
                            val badgeColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                animationSpec = CadenceMotion.colorSpec,
                                label = "playlistBadgeColor"
                            )
                            val badgeIconColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = CadenceMotion.colorSpec,
                                label = "playlistBadgeIconColor"
                            )

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = rowColor,
                                tonalElevation = if (isDragging) 6.dp else 0.dp,
                                shadowElevation = dragElevation,
                                border = if (isDragging) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .animateItem(
                                        fadeInSpec = null,
                                        placementSpec = if (isDragging) null else CadenceMotion.itemPlacementSpec,
                                        fadeOutSpec = null
                                    )
                                    .graphicsLayer {
                                        translationY = if (isDragging) draggingOffsetY else 0f
                                        scaleX = dragScale
                                        scaleY = dragScale
                                    }
                                    .testTag("library_playlist_row_${pl.id}")
                                    .pointerInput(pl.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggingPlaylistId = pl.id
                                                draggingOffsetY = 0f
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                handleDragDelta(pl.id, dragAmount.y)
                                            },
                                            onDragEnd = { finishPlaylistDrag() },
                                            onDragCancel = { finishPlaylistDrag() }
                                        )
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Direct drag grip (starts dragging immediately without waiting for long press)
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("playlist_drag_grip_${pl.id}")
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .pointerInput(pl.id) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggingPlaylistId = pl.id
                                                        draggingOffsetY = 0f
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        handleDragDelta(pl.id, dragAmount.y)
                                                    },
                                                    onDragEnd = { finishPlaylistDrag() },
                                                    onDragCancel = { finishPlaylistDrag() }
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = CadenceIcons.DragHandle,
                                            contentDescription = "Drag to reorder ${pl.name}",
                                            tint = if (isDragging) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            }
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = badgeColor,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (pl.source == TrackSource.YOUTUBE_MUSIC) {
                                                    CadenceIcons.PlaylistPlay
                                                } else {
                                                    CadenceIcons.AudioFile
                                                },
                                                contentDescription = null,
                                                tint = badgeIconColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clickable {
                                                if (draggingPlaylistId == null) {
                                                    onSelectPlaylist(pl.id)
                                                }
                                            }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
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

                                    Box {
                                        CadenceTooltipIconButton(
                                            icon = CadenceIcons.MoreVert,
                                            contentDescription = "Reorder or delete ${pl.name}",
                                            tooltipText = "Playlist options",
                                            onClick = { menuExpanded = true },
                                            modifier = Modifier.testTag("playlist_menu_${pl.id}")
                                        )
                                        FocusableDropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(CadenceIcons.ArrowUp, contentDescription = null, modifier = Modifier.size(20.dp))
                                                },
                                                text = { Text("Move Up") },
                                                enabled = canMoveUp,
                                                onClick = {
                                                    menuExpanded = false
                                                    onMovePlaylist(pl.id, -1)
                                                },
                                                modifier = Modifier.testTag("playlist_move_up_${pl.id}")
                                            )
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(CadenceIcons.ArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
                                                },
                                                text = { Text("Move Down") },
                                                enabled = canMoveDown,
                                                onClick = {
                                                    menuExpanded = false
                                                    onMovePlaylist(pl.id, 1)
                                                },
                                                modifier = Modifier.testTag("playlist_move_down_${pl.id}")
                                            )
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(CadenceIcons.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                                                },
                                                text = { Text("Rename Playlist") },
                                                onClick = {
                                                    menuExpanded = false
                                                    onRenamePlaylist(pl)
                                                },
                                                modifier = Modifier.testTag("playlist_rename_${pl.id}")
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = CadenceIcons.Delete,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                },
                                                text = {
                                                    Text(
                                                        text = "Delete Playlist",
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    onDeletePlaylist(pl.id)
                                                },
                                                modifier = Modifier.testTag("playlist_delete_${pl.id}")
                                            )
                                        }
                                    }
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
            Button(
                onClick = onOpenImportDialog,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                    .testTag("import_playlist_button")
                    .pointerHoverIcon(PointerIcon.Hand)
            ) {
                Icon(CadenceIcons.AddLink, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import YouTube Link", maxLines = 1, softWrap = false)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_export_restore_row"),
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
                    Icon(CadenceIcons.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
                    Icon(CadenceIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
    onUpdateBpmScanDuration: (Int) -> Unit,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = CadenceIcons.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(text = "Cadence Settings", style = MaterialTheme.typography.titleLarge)
            }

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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingsLeadingIconBadge(icon = CadenceIcons.DirectionsRun)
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
                            Icon(CadenceIcons.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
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
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$preset",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (canRemove) {
                                        Icon(
                                            imageVector = CadenceIcons.Close,
                                            contentDescription = "Remove $preset BPM preset",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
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
                            Icon(CadenceIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            SettingsToggleRow(
                icon = CadenceIcons.Tune,
                title = "Smart Half/Double-Time Match",
                subtitle = "Matches 85 BPM tracks to 170 BPM at 1.00× (2 steps per beat) instead of 2.00×.",
                checked = state.settings.smartHarmonicMatch,
                onCheckedChange = onToggleSmartHarmonic
            )

            SettingsToggleRow(
                icon = CadenceIcons.GraphicEq,
                title = "Preserve Vocal Pitch",
                subtitle = "Time-stretch tempo without chipmunk vocals on YouTube Music and local audio.",
                checked = state.settings.preservePitch,
                onCheckedChange = onTogglePitchLock
            )

            SettingsToggleRow(
                icon = CadenceIcons.BatterySaver,
                title = "Audio-Saver Video Quality (240p)",
                subtitle = "Lowers YouTube video resolution to 240p while keeping smooth audio quality to save battery and data.",
                checked = state.settings.audioSaverMode,
                onCheckedChange = onToggleAudioSaver
            )

            SettingsToggleRow(
                icon = CadenceIcons.RepeatOne,
                title = "Repeat Current Song",
                subtitle = "Loop the active song continuously at ${state.settings.targetBpm} BPM.",
                checked = state.settings.repeatMode == RepeatMode.REPEAT_ONE,
                onCheckedChange = { onToggleRepeatSong() }
            )

            SettingsToggleRow(
                icon = CadenceIcons.Metronome,
                title = "Cadence Metronome Click",
                subtitle = "Plays a subtle beat click at ${state.settings.targetBpm} BPM during playback.",
                checked = state.settings.metronomeEnabled,
                onCheckedChange = onToggleMetronome
            )

            // Configurable Live BPM Scan Listen Duration card (5s–30s, default 15s)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsLeadingIconBadge(icon = CadenceIcons.Timer)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BPM Scan Listen Duration: ${state.settings.bpmScanDurationSeconds}s",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.testTag("settings_scan_duration_label")
                            )
                            Text(
                                text = "How long Cadence listens to a playing song at 1.0× speed before locking in its BPM (default 15s).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Slider(
                        value = state.settings.bpmScanDurationSeconds.toFloat(),
                        onValueChange = { onUpdateBpmScanDuration(it.roundToInt()) },
                        valueRange = CadenceSettings.MIN_BPM_SCAN_DURATION_SECONDS.toFloat()..CadenceSettings.MAX_BPM_SCAN_DURATION_SECONDS.toFloat(),
                        steps = (CadenceSettings.MAX_BPM_SCAN_DURATION_SECONDS - CadenceSettings.MIN_BPM_SCAN_DURATION_SECONDS) - 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_scan_duration_slider")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CadenceSettings.BPM_SCAN_DURATION_OPTIONS.forEach { sec ->
                            val selected = state.settings.bpmScanDurationSeconds == sec
                            val durColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                animationSpec = CadenceMotion.colorSpec,
                                label = "settingsDurColor"
                            )
                            val durText by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = CadenceMotion.colorSpec,
                                label = "settingsDurText"
                            )
                            val durCorner by animateDpAsState(
                                targetValue = if (selected) 14.dp else 24.dp,
                                animationSpec = CadenceMotion.fastSpatial(),
                                label = "settingsDurCorner"
                            )
                            Surface(
                                onClick = { onUpdateBpmScanDuration(sec) },
                                shape = RoundedCornerShape(durCorner),
                                color = durColor,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                                    .testTag("settings_scan_duration_$sec")
                                    .pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "${sec}s",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = durText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsLeadingIconBadge(icon = CadenceIcons.Speed)
                        Text(
                            text = "Max Speed Multiplier: ${"%.2f×".format(state.settings.maxSpeed)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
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
                Icon(CadenceIcons.Speaker, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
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
                Icon(CadenceIcons.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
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
                    Icon(CadenceIcons.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
                    Icon(CadenceIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
                    Icon(CadenceIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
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
                    Icon(CadenceIcons.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shortcuts", maxLines = 1, softWrap = false)
                }
            }

            Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
private fun SettingsLeadingIconBadge(
    icon: ImageVector,
    active: Boolean = false,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = CadenceMotion.colorSpec,
        label = "settingsBadgeContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = CadenceMotion.colorSpec,
        label = "settingsBadgeContent"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (active) 1.06f else 1f,
        animationSpec = CadenceMotion.quickSpatial(),
        label = "settingsBadgeScale"
    )
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier
            .size(36.dp)
            .graphicsLayer {
                scaleX = badgeScale
                scaleY = badgeScale
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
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
            SettingsLeadingIconBadge(icon = icon, active = checked)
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
private fun CompactNowPlayingHeaderRow(
    track: Track,
    playbackRate: Float,
    targetBpm: Int,
    isPlaying: Boolean,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val miniBarInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(
                interactionSource = miniBarInteraction,
                indication = null,
                onClick = onOpenPlayer
            )
            .pointerHoverIcon(PointerIcon.Hand),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = CadenceIcons.PulseWave,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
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

        val miniPlayCorner by animateDpAsState(
            targetValue = if (isPlaying) 14.dp else 24.dp,
            animationSpec = CadenceMotion.fastSpatial(),
            label = "miniPlayCorner"
        )
        FilledIconButton(
            onClick = onTogglePlayPause,
            shape = RoundedCornerShape(miniPlayCorner),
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
    // Use unclipped background(RoundedCornerShape) instead of Surface(shape=...) so the nested
    // YouTubeMiniPlayerStage WebView has ZERO ancestor graphicsLayer/clipping (prevents GPU stalls & audio dropouts).
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(20.dp)
            )
            .testTag("compact_mini_player")
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactNowPlayingHeaderRow(
                    track = track,
                    playbackRate = playbackRate,
                    targetBpm = targetBpm,
                    isPlaying = isPlaying,
                    onOpenPlayer = onOpenPlayer,
                    onTogglePlayPause = onTogglePlayPause,
                    onPlayNext = onPlayNext
                )

                if (track.source == TrackSource.YOUTUBE_MUSIC && webViewController != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(RetainedYouTubeWebViewController.MINI_PLAYER_MIN_HEIGHT_DP.dp)
                    ) {
                        YouTubeMiniPlayerStage(controller = webViewController)
                    }
                }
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
