package com.droid.cadence.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.TempoMatchMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.domain.tempo.TempoEngine
import com.droid.cadence.ui.components.CadenceTooltipIconButton
import com.droid.cadence.ui.components.DraggableVerticalScrollbar
import com.droid.cadence.ui.icons.CadenceIcons
import com.droid.cadence.ui.state.CadenceUiState
import com.droid.cadence.ui.state.LiveBpmScanState
import com.droid.cadence.ui.theme.CadenceMotion
import com.droid.cadence.ui.theme.CadenceMotion.directionalNumberTransform
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CadenceTrackQueuePane(
    state: CadenceUiState,
    listState: LazyListState,
    showPlaylistSwitcher: Boolean,
    isCompactViewport: Boolean,
    onOpenImportDialog: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onGenerateCalibration: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onUpdateTargetBpm: (Int) -> Unit,
    onTrackClick: (trackId: String, ctrl: Boolean, shift: Boolean) -> Unit,
    onOpenBpmEditor: (Track) -> Unit,
    onScanTrackBpm: (Track) -> Unit,
    onCancelLiveBpmScan: () -> Unit = {},
    onChangeScanDuration: (Int) -> Unit = {},
    onMoveTrack: (trackId: String, delta: Int) -> Unit,
    onDropReorderTrack: (trackId: String, targetIndex: Int) -> Unit,
    onLiveReorderTrack: (trackId: String, targetIndex: Int) -> Unit = onDropReorderTrack,
    onCommitTrackOrder: () -> Unit = {},
    onDeleteTrack: (String) -> Unit,
    onDeleteSelectedTracks: () -> Unit,
    onRenamePlaylist: (Playlist) -> Unit = {},
    onDeletePlaylist: (String) -> Unit,
    onClearSelection: () -> Unit,
    onResolveBpms: (String) -> Unit,
    onPrintPaceSheet: () -> Unit,
    onOpenShortcuts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePlaylist = state.activePlaylist
    var playlistMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var confirmDeletePlaylist by remember { mutableStateOf(false) }
    var confirmRescanAll by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var draggingTrackId by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }
    val latestOnLiveReorder by rememberUpdatedState(onLiveReorderTrack)
    val latestOnCommitOrder by rememberUpdatedState(onCommitTrackOrder)

    fun handleTrackDragDelta(trackId: String, deltaY: Float) {
        if (draggingTrackId != trackId) return
        draggingOffsetY += deltaY
        val layoutInfo = listState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        val currentItem = visibleItems.firstOrNull { it.key == trackId } ?: return
        val currentCenter = currentItem.offset + currentItem.size / 2f + draggingOffsetY

        if (draggingOffsetY > 0f) {
            val nextItem = visibleItems.firstOrNull { it.index == currentItem.index + 1 }
            if (nextItem != null && currentCenter > nextItem.offset + nextItem.size / 2f) {
                latestOnLiveReorder(trackId, nextItem.index)
                draggingOffsetY -= (nextItem.offset - currentItem.offset).toFloat()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else if (draggingOffsetY < 0f) {
            val prevItem = visibleItems.firstOrNull { it.index == currentItem.index - 1 }
            if (prevItem != null && currentCenter < prevItem.offset + prevItem.size / 2f) {
                latestOnLiveReorder(trackId, prevItem.index)
                draggingOffsetY += (currentItem.offset - prevItem.offset).toFloat()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        val edgeThreshold = 64f
        if (currentCenter < layoutInfo.viewportStartOffset + edgeThreshold && listState.canScrollBackward) {
            scope.launch { listState.scrollBy(-14f) }
        } else if (currentCenter > layoutInfo.viewportEndOffset - edgeThreshold && listState.canScrollForward) {
            scope.launch { listState.scrollBy(14f) }
        }
    }

    fun finishTrackDrag() {
        if (draggingTrackId != null) {
            draggingTrackId = null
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Compact pane header (max 2 rows above list)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showPlaylistSwitcher && state.playlists.size > 1) {
                    Box(modifier = Modifier.weight(1f)) {
                        FilledTonalButton(
                            onClick = { playlistMenuExpanded = true },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(
                                imageVector = CadenceIcons.PlaylistPlay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = activePlaylist?.name ?: "Cadence",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = CadenceIcons.ArrowDropDown,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        FocusableDropdownMenu(
                            expanded = playlistMenuExpanded,
                            onDismissRequest = { playlistMenuExpanded = false }
                        ) {
                            state.playlists.forEach { pl ->
                                val isCurrent = pl.id == activePlaylist?.id
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when {
                                                isCurrent -> CadenceIcons.Check
                                                pl.source == TrackSource.LOCAL_AUDIO -> CadenceIcons.AudioFile
                                                else -> CadenceIcons.QueueMusic
                                            },
                                            contentDescription = null,
                                            tint = if (isCurrent) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "${pl.name} (${pl.tracks.size})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        playlistMenuExpanded = false
                                        onSelectPlaylist(pl.id)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CadenceIcons.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = activePlaylist?.name ?: "Cadence",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Overflow menu for secondary actions
                Box {
                    CadenceTooltipIconButton(
                        icon = CadenceIcons.MoreVert,
                        contentDescription = "More playlist actions",
                        tooltipText = "Playlist actions",
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.testTag("queue_overflow_button")
                    )
                    FocusableDropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(CadenceIcons.AudioFile, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            text = { Text("Add Local Audio Files") },
                            onClick = {
                                overflowExpanded = false
                                onPickLocalAudio()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(CadenceIcons.Tune, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            text = { Text("Generate Calibration Loops") },
                            onClick = {
                                overflowExpanded = false
                                onGenerateCalibration()
                            }
                        )
                        if (activePlaylist != null) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(CadenceIcons.Sensors, contentDescription = null, modifier = Modifier.size(20.dp))
                                },
                                text = { Text("Rescan All BPMs") },
                                onClick = {
                                    overflowExpanded = false
                                    confirmRescanAll = true
                                },
                                modifier = Modifier.testTag("menu_rescan_all_bpms")
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(CadenceIcons.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                                },
                                text = { Text("Pace Sheet") },
                                onClick = {
                                    overflowExpanded = false
                                    onPrintPaceSheet()
                                },
                                modifier = Modifier.testTag("menu_pace_sheet")
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(CadenceIcons.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                                },
                                text = { Text("Rename Playlist") },
                                onClick = {
                                    overflowExpanded = false
                                    onRenamePlaylist(activePlaylist)
                                },
                                modifier = Modifier.testTag("menu_rename_playlist")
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
                                    overflowExpanded = false
                                    confirmDeletePlaylist = true
                                },
                                modifier = Modifier.testTag("menu_delete_playlist")
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(CadenceIcons.Keyboard, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            text = { Text("Keyboard Shortcuts (F1)") },
                            onClick = {
                                overflowExpanded = false
                                onOpenShortcuts()
                            }
                        )
                    }
                }
            }

            // Row 2: Single horizontal LazyRow of quick cadence presets (keeps >= 50% list height on compact phones)
            AnimatedContent(
                targetState = state.selectedTrackIds.isNotEmpty(),
                transitionSpec = {
                    fadeIn(CadenceMotion.fastEffects()) togetherWith fadeOut(CadenceMotion.fastEffects())
                },
                label = "selectionOrPresetsBar"
            ) { hasSelection ->
                if (hasSelection) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CadenceIcons.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${state.selectedTrackIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onDeleteSelectedTracks,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(CadenceIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Remove", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onClearSelection,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(CadenceIcons.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear", maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCompactViewport) {
                            item(key = "target_pill") {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = CadenceIcons.DirectionsRun,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        AnimatedContent(
                                            targetState = state.settings.targetBpm,
                                            transitionSpec = { directionalNumberTransform() },
                                            label = "compactTargetBpm"
                                        ) { bpm ->
                                            Text(
                                                text = "$bpm BPM",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        items(state.settings.cadencePresets, key = { it }) { preset ->
                            val selected = state.settings.targetBpm == preset
                            val chipInteraction = remember { MutableInteractionSource() }
                            val chipPressed by chipInteraction.collectIsPressedAsState()
                            val chipColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = CadenceMotion.colorSpec,
                                label = "presetChipColor"
                            )
                            val chipTextColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = CadenceMotion.colorSpec,
                                label = "presetChipText"
                            )
                            val chipCorner by animateDpAsState(
                                targetValue = if (selected) 14.dp else 24.dp,
                                animationSpec = CadenceMotion.fastSpatial(),
                                label = "presetChipCorner"
                            )
                            val chipScale by animateFloatAsState(
                                targetValue = when {
                                    chipPressed -> 0.92f
                                    selected -> 1.03f
                                    else -> 1f
                                },
                                animationSpec = CadenceMotion.quickSpatial(),
                                label = "presetChipScale"
                            )
                            Surface(
                                onClick = { onUpdateTargetBpm(preset) },
                                interactionSource = chipInteraction,
                                shape = RoundedCornerShape(chipCorner),
                                color = chipColor,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                                    .graphicsLayer {
                                        scaleX = chipScale
                                        scaleY = chipScale
                                    }
                                    .testTag("preset_$preset")
                                    .pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "$preset",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = chipTextColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        if (activePlaylist != null && state.totalAdjustedSeconds > 0) {
                            item(key = "run_time") {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = CadenceIcons.Timer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Run ${TempoEngine.formatDuration(state.totalAdjustedSeconds)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = state.liveBpmScan != null,
                enter = CadenceMotion.bannerEnter,
                exit = CadenceMotion.bannerExit
            ) {
                state.liveBpmScan?.let { scan ->
                    LiveBpmListeningBanner(
                        scan = scan,
                        onCancel = onCancelLiveBpmScan,
                        onChangeDuration = onChangeScanDuration
                    )
                }
            }
            AnimatedVisibility(
                visible = state.liveBpmScan == null && (state.isImporting || state.isResolvingBpms),
                enter = CadenceMotion.bannerEnter,
                exit = CadenceMotion.bannerExit
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                    )
                    if (state.isResolvingBpms && state.bpmTotalCount > 0) {
                        Text(
                            text = "Detecting song BPMs: ${state.bpmResolvedCount}/${state.bpmTotalCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Track List (or authentic empty state)
            if (activePlaylist == null || activePlaylist.tracks.isEmpty()) {
                EmptyPlaylistOnboardingCard(
                    onPickLocalAudio = onPickLocalAudio,
                    onGenerateCalibration = onGenerateCalibration,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("primary_track_list")
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("primary_track_list")
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!isCompactViewport) Modifier.padding(end = 12.dp) else Modifier),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        itemsIndexed(
                            items = activePlaylist.tracks,
                            key = { _, t -> t.id }
                        ) { index, track ->
                            val isActive = track.id == state.activeTrack?.id
                            val isSelected = track.id in state.selectedTrackIds
                            val isScanning = track.id == state.scanningTrackId
                            val isDragging = draggingTrackId == track.id
                            val activeScanForRow = state.liveBpmScan?.takeIf { it.trackId == track.id }
                            val calc = state.tempoFor(track)
                            TrackQueueRow(
                                index = index,
                                track = track,
                                calc = calc,
                                isActive = isActive,
                                isSelected = isSelected,
                                isScanning = isScanning,
                                isDragging = isDragging,
                                draggingOffsetY = if (isDragging) draggingOffsetY else 0f,
                                listeningElapsedSec = activeScanForRow?.elapsedSeconds,
                                onClick = { ctrl, shift ->
                                    if (draggingTrackId == null) onTrackClick(track.id, ctrl, shift)
                                },
                                onEditBpm = { onOpenBpmEditor(track) },
                                onScanBpm = { onScanTrackBpm(track) },
                                onMoveUp = { onMoveTrack(track.id, -1) },
                                onMoveDown = { onMoveTrack(track.id, 1) },
                                onDragStart = {
                                    draggingTrackId = track.id
                                    draggingOffsetY = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragDelta = { deltaY -> handleTrackDragDelta(track.id, deltaY) },
                                onDragFinish = { finishTrackDrag() },
                                onDelete = { onDeleteTrack(track.id) },
                                modifier = Modifier
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .animateItem(
                                        placementSpec = if (isDragging) null else CadenceMotion.itemPlacementSpec
                                    )
                            )
                        }
                    }
                    if (!isCompactViewport) {
                        DraggableVerticalScrollbar(
                            listState = listState,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }

    if (confirmRescanAll && activePlaylist != null) {
        val trackCount = activePlaylist.tracks.size
        val listenSec = state.settings.bpmScanDurationSeconds
        val estTotalSec = trackCount * listenSec
        val estText = if (estTotalSec >= 60) {
            val mins = estTotalSec / 60
            val secs = estTotalSec % 60
            if (secs > 0) "${mins}m ${secs}s" else "${mins}m"
        } else {
            "${estTotalSec}s"
        }
        AlertDialog(
            onDismissRequest = { confirmRescanAll = false },
            icon = {
                Icon(
                    imageVector = CadenceIcons.Sensors,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Rescan all BPMs by listening?") },
            text = {
                Text(
                    if (activePlaylist.source == TrackSource.YOUTUBE_MUSIC) {
                        "Cadence will play and listen to each song one at a time going down \"${activePlaylist.name}\" " +
                            "($trackCount ${if (trackCount == 1) "song" else "songs"} × ${listenSec}s ≈ $estText). " +
                            "This may take a while — you can cancel anytime."
                    } else {
                        "Re-analyze all $trackCount local ${if (trackCount == 1) "song" else "songs"} in \"${activePlaylist.name}\" on-device to detect BPM?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRescanAll = false
                        onResolveBpms(activePlaylist.id)
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("confirm_rescan_all_button")
                ) {
                    Text(
                        text = if (activePlaylist.source == TrackSource.YOUTUBE_MUSIC) "Start Listening" else "Rescan",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmRescanAll = false },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            },
            modifier = Modifier.testTag("confirm_rescan_all_dialog")
        )
    }

    if (confirmDeletePlaylist && activePlaylist != null) {
        AlertDialog(
            onDismissRequest = { confirmDeletePlaylist = false },
            icon = {
                Icon(
                    imageVector = CadenceIcons.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete playlist?") },
            text = {
                Text(
                    "Remove \"${activePlaylist.name}\" (${activePlaylist.tracks.size} " +
                        "${if (activePlaylist.tracks.size == 1) "track" else "tracks"}) from Cadence?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeletePlaylist = false
                        onDeletePlaylist(activePlaylist.id)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("confirm_delete_playlist_button")
                ) {
                    Text("Delete", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeletePlaylist = false },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        )
    }
}

@Composable
fun LiveBpmListeningBanner(
    scan: LiveBpmScanState,
    onCancel: () -> Unit,
    onChangeDuration: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_bpm_listening_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = CadenceIcons.Sensors,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    val headerText = if (scan.batchIndex != null && scan.batchTotal != null) {
                        "Listening (${scan.batchIndex}/${scan.batchTotal}): ${scan.trackTitle}"
                    } else {
                        "Listening: ${scan.trackTitle}"
                    }
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${scan.phaseLabel} · ${scan.elapsedSeconds}s / ${scan.targetSeconds}s (1.0×)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("cancel_live_scan_button")
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Icon(
                        imageVector = CadenceIcons.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (scan.progress > 0f) {
                val animatedProgress by animateFloatAsState(
                    targetValue = scan.progress.coerceIn(0f, 1f),
                    animationSpec = CadenceMotion.fastEffects(),
                    label = "liveScanProgress"
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "dur_label") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = CadenceIcons.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Listen:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                items(CadenceSettings.BPM_SCAN_DURATION_OPTIONS, key = { it }) { sec ->
                    val selected = scan.targetSeconds == sec
                    Surface(
                        onClick = { onChangeDuration(sec) },
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("listen_duration_chip_$sec")
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "${sec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onTertiary
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackQueueRow(
    index: Int,
    track: Track,
    calc: com.droid.cadence.domain.model.TempoCalculation,
    isActive: Boolean,
    isSelected: Boolean,
    isScanning: Boolean,
    isDragging: Boolean,
    draggingOffsetY: Float,
    listeningElapsedSec: Int?,
    onClick: (ctrl: Boolean, shift: Boolean) -> Unit,
    onEditBpm: () -> Unit,
    onScanBpm: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragFinish: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var contextMenuOpen by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(IntOffset.Zero) }
    var lastCtrlPressed by remember { mutableStateOf(false) }
    var lastShiftPressed by remember { mutableStateOf(false) }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragFinish by rememberUpdatedState(onDragFinish)

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1.0f,
        animationSpec = CadenceMotion.fastSpatial(),
        label = "trackDragScale"
    )
    val dragElevation by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 0.dp,
        animationSpec = CadenceMotion.quickSpatial(),
        label = "trackDragElevation"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isDragging -> MaterialTheme.colorScheme.primaryContainer
            isSelected -> MaterialTheme.colorScheme.tertiaryContainer
            isActive -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = CadenceMotion.colorSpec,
        label = "trackRowContainer"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        tonalElevation = when {
            isDragging -> 6.dp
            isActive || focused -> 3.dp
            else -> 0.dp
        },
        shadowElevation = dragElevation,
        border = if (isDragging) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = if (isDragging) draggingOffsetY else 0f
                scaleX = dragScale
                scaleY = dragScale
            }
            .testTag("track_row_${track.id}")
    ) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Direct drag grip (sibling OUTSIDE combinedClickable; drags immediately up/down with live reordering)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("drag_grip_${track.id}")
                        .pointerHoverIcon(PointerIcon.Hand)
                        .pointerInput(track.id) {
                            detectDragGestures(
                                onDragStart = { latestOnDragStart() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    latestOnDragDelta(dragAmount.y)
                                },
                                onDragEnd = { latestOnDragFinish() },
                                onDragCancel = { latestOnDragFinish() }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CadenceIcons.DragHandle,
                        contentDescription = "Drag to reorder ${track.title}",
                        tint = if (isDragging) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
                    )
                }

                // Main clickable track info area
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .hoverable(interactionSource)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    lastCtrlPressed = event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed
                                    lastShiftPressed = event.keyboardModifiers.isShiftPressed
                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                        val pos = event.changes.firstOrNull()?.position
                                        if (pos != null) {
                                            menuOffset = IntOffset(pos.x.roundToInt(), pos.y.roundToInt())
                                        }
                                        contextMenuOpen = true
                                    }
                                }
                            }
                        }
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onClick(lastCtrlPressed, lastShiftPressed) },
                            onLongClick = { contextMenuOpen = true }
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedVisibility(
                                visible = isActive,
                                enter = scaleIn(
                                    initialScale = 0.6f,
                                    animationSpec = CadenceMotion.quickSpatial()
                                ) + fadeIn(CadenceMotion.fastEffects()),
                                exit = scaleOut(
                                    targetScale = 0.6f,
                                    animationSpec = CadenceMotion.fastEffects()
                                ) + fadeOut(CadenceMotion.fastEffects())
                            ) {
                                Icon(
                                    imageVector = CadenceIcons.GraphicEq,
                                    contentDescription = "Active track",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "${index + 1}. ${track.title}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val timeText = if (track.durationSeconds > 0) {
                            " · ${TempoEngine.formatDuration(track.durationSeconds)} → ${TempoEngine.formatDuration(calc.adjustedDurationSeconds)}"
                        } else {
                            ""
                        }
                        val subtitleText = if (track.source == TrackSource.LOCAL_AUDIO) {
                            "${track.artist} · Local$timeText"
                        } else {
                            "${track.artist}$timeText"
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Expressive speed multiplier pill button (tapping opens BPM editor directly!)
                    val pillInteraction = remember { MutableInteractionSource() }
                    val pillPressed by pillInteraction.collectIsPressedAsState()
                    val pillScale by animateFloatAsState(
                        targetValue = if (pillPressed) 0.93f else 1f,
                        animationSpec = CadenceMotion.quickSpatial(),
                        label = "speedPillScale"
                    )
                    val pillColor by animateColorAsState(
                        targetValue = when {
                            calc.matchMode == TempoMatchMode.UNSET -> MaterialTheme.colorScheme.surfaceContainerHighest
                            calc.matchMode == TempoMatchMode.HALF_TIME -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        },
                        animationSpec = CadenceMotion.colorSpec,
                        label = "speedPillColor"
                    )
                    val pillTextColor by animateColorAsState(
                        targetValue = when {
                            calc.matchMode == TempoMatchMode.UNSET -> MaterialTheme.colorScheme.onSurfaceVariant
                            calc.matchMode == TempoMatchMode.HALF_TIME -> MaterialTheme.colorScheme.onTertiaryContainer
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        animationSpec = CadenceMotion.colorSpec,
                        label = "speedPillTextColor"
                    )
                    val rateLabel = if (calc.matchMode == TempoMatchMode.UNSET) {
                        "Set BPM"
                    } else {
                        TempoEngine.formatRate(calc.playbackRate)
                    }
                    Surface(
                        onClick = onEditBpm,
                        interactionSource = pillInteraction,
                        shape = CircleShape,
                        color = pillColor,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .graphicsLayer {
                                scaleX = pillScale
                                scaleY = pillScale
                            }
                            .testTag("speed_pill_${track.id}")
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AnimatedContent(
                                targetState = rateLabel,
                                transitionSpec = { CadenceMotion.compactLabelTransform },
                                label = "speedPillRate"
                            ) { labelText ->
                                Text(
                                    text = labelText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = pillTextColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            val origBpmLabel = track.originalBpm?.let { "${it.roundToInt()} BPM" }
                            val subTag = when {
                                isScanning && listeningElapsedSec != null && listeningElapsedSec > 0 -> "Listen ${listeningElapsedSec}s"
                                isScanning && listeningElapsedSec != null -> "Listening…"
                                isScanning -> "Scanning…"
                                origBpmLabel != null && calc.matchMode == TempoMatchMode.HALF_TIME -> "½× · $origBpmLabel"
                                origBpmLabel != null && calc.matchMode == TempoMatchMode.DOUBLE_TIME -> "2× · $origBpmLabel"
                                origBpmLabel != null -> origBpmLabel
                                else -> if (track.bpmSource == BpmSource.UNRESOLVED) "Edit" else "Auto"
                            }
                            Text(
                                text = subTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Pointer-anchored context menu
            Box(modifier = Modifier.offset { menuOffset }.size(0.dp)) {
                FocusableDropdownMenu(
                    expanded = contextMenuOpen,
                    onDismissRequest = { contextMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(CadenceIcons.Play, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        text = { Text("Play Now") },
                        onClick = {
                            contextMenuOpen = false
                            onClick(false, false)
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(CadenceIcons.Sensors, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        text = { Text("Scan BPM (Listen)") },
                        onClick = {
                            contextMenuOpen = false
                            onScanBpm()
                        },
                        modifier = Modifier.testTag("menu_scan_bpm")
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(CadenceIcons.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        text = { Text("Edit / Tap BPM") },
                        onClick = {
                            contextMenuOpen = false
                            onEditBpm()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(CadenceIcons.ArrowUp, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        text = { Text("Move Up") },
                        onClick = {
                            contextMenuOpen = false
                            onMoveUp()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(CadenceIcons.ArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        text = { Text("Move Down") },
                        onClick = {
                            contextMenuOpen = false
                            onMoveDown()
                        }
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
                                text = "Remove Track",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            contextMenuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPlaylistOnboardingCard(
    onPickLocalAudio: () -> Unit,
    onGenerateCalibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CadenceIcons.PulseWave,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Text(
                    text = "Lock Every Song to Your Cadence",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Import any YouTube song, video, or playlist link below, drop local audio files, or generate real on-device calibration loops to feel 170 BPM pitch-locked playback.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPickLocalAudio,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("empty_local_audio_button")
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(CadenceIcons.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Local Audio", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onGenerateCalibration,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("empty_calibration_button")
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(CadenceIcons.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Calibration", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun FocusableDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest
    ) {
        val menuFocus = remember { FocusRequester() }
        LaunchedEffect(expanded) {
            if (expanded) {
                runCatching { menuFocus.requestFocus() }
            }
        }
        Column(
            modifier = Modifier
                .focusRequester(menuFocus)
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                        onDismissRequest()
                        true
                    } else {
                        false
                    }
                }
        ) {
            content()
        }
    }
}
