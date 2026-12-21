package com.droid.cadence.ui.screen

import android.content.ClipData
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.TempoMatchMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.domain.tempo.TempoEngine
import com.droid.cadence.ui.components.CadenceTooltipIconButton
import com.droid.cadence.ui.components.DraggableVerticalScrollbar
import com.droid.cadence.ui.icons.CadenceIcons
import com.droid.cadence.ui.state.CadenceUiState
import kotlin.math.roundToInt

private val CADENCE_PRESETS = listOf(150, 160, 170, 180, 190)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CadenceTrackQueuePane(
    state: CadenceUiState,
    listState: LazyListState,
    showPlaylistSwitcher: Boolean,
    isCompactViewport: Boolean,
    showBottomImportButton: Boolean = true,
    onOpenImportDialog: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onGenerateCalibration: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onUpdateTargetBpm: (Int) -> Unit,
    onTrackClick: (trackId: String, ctrl: Boolean, shift: Boolean) -> Unit,
    onOpenBpmEditor: (Track) -> Unit,
    onScanTrackBpm: (Track) -> Unit,
    onMoveTrack: (trackId: String, delta: Int) -> Unit,
    onDropReorderTrack: (trackId: String, targetIndex: Int) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onDeleteSelectedTracks: () -> Unit,
    onClearSelection: () -> Unit,
    onResolveBpms: (String) -> Unit,
    onPrintPaceSheet: () -> Unit,
    onOpenShortcuts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePlaylist = state.activePlaylist
    var playlistMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }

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
                            Text(
                                text = activePlaylist?.name ?: "Cadence",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                        }
                        FocusableDropdownMenu(
                            expanded = playlistMenuExpanded,
                            onDismissRequest = { playlistMenuExpanded = false }
                        ) {
                            state.playlists.forEach { pl ->
                                DropdownMenuItem(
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
                    Text(
                        text = activePlaylist?.name ?: "Cadence",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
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
                            text = { Text("Add Local Audio Files") },
                            onClick = {
                                overflowExpanded = false
                                onPickLocalAudio()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Generate Calibration Loops") },
                            onClick = {
                                overflowExpanded = false
                                onGenerateCalibration()
                            }
                        )
                        if (activePlaylist != null) {
                            DropdownMenuItem(
                                text = { Text("Re-scan All BPMs") },
                                onClick = {
                                    overflowExpanded = false
                                    onResolveBpms(activePlaylist.id)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Print Pace Sheet") },
                                onClick = {
                                    overflowExpanded = false
                                    onPrintPaceSheet()
                                }
                            )
                        }
                        DropdownMenuItem(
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
            if (state.selectedTrackIds.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                Text(
                                    text = "${state.settings.targetBpm} BPM",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                    items(CADENCE_PRESETS, key = { it }) { preset ->
                        val selected = state.settings.targetBpm == preset
                        Surface(
                            onClick = { onUpdateTargetBpm(preset) },
                            shape = CircleShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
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
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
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
                                Text(
                                    text = "Run ${TempoEngine.formatDuration(state.totalAdjustedSeconds)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (state.isImporting || state.isResolvingBpms) {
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
                            .padding(end = 12.dp),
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
                            val calc = state.tempoFor(track)
                            TrackQueueRow(
                                index = index,
                                track = track,
                                calc = calc,
                                targetBpm = state.settings.targetBpm,
                                isActive = isActive,
                                isSelected = isSelected,
                                isScanning = isScanning,
                                onClick = { ctrl, shift -> onTrackClick(track.id, ctrl, shift) },
                                onEditBpm = { onOpenBpmEditor(track) },
                                onScanBpm = { onScanTrackBpm(track) },
                                onMoveUp = { onMoveTrack(track.id, -1) },
                                onMoveDown = { onMoveTrack(track.id, 1) },
                                onDropTrackHere = { draggedId -> onDropReorderTrack(draggedId, index) },
                                onDelete = { onDeleteTrack(track.id) }
                            )
                        }
                    }
                    DraggableVerticalScrollbar(
                        listState = listState,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }

            if (showBottomImportButton) {
                // Full-width thumb-friendly Import button docked at the bottom of the Queue pane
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
    targetBpm: Int,
    isActive: Boolean,
    isSelected: Boolean,
    isScanning: Boolean,
    onClick: (ctrl: Boolean, shift: Boolean) -> Unit,
    onEditBpm: () -> Unit,
    onScanBpm: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDropTrackHere: (String) -> Unit,
    onDelete: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var contextMenuOpen by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(IntOffset.Zero) }
    var lastCtrlPressed by remember { mutableStateOf(false) }
    var lastShiftPressed by remember { mutableStateOf(false) }
    val latestTrackId by rememberUpdatedState(track.id)
    val latestOnDropHere by rememberUpdatedState(onDropTrackHere)

    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.tertiaryContainer
        isActive -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val reorderTarget = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val clip = event.toAndroidDragEvent().clipData ?: return false
                if (clip.itemCount == 0) return false
                val text = clip.getItemAt(0).text?.toString() ?: return false
                if (text.startsWith("cadence-track:")) {
                    val draggedId = text.removePrefix("cadence-track:")
                    if (draggedId != latestTrackId) {
                        latestOnDropHere(draggedId)
                    }
                    return true
                }
                return false
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        tonalElevation = if (isActive || focused) 3.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("track_row_${track.id}")
            .dragAndDropTarget(
                shouldStartDragAndDrop = { ev ->
                    val desc = ev.toAndroidDragEvent().clipDescription
                    desc?.hasMimeType("text/plain") == true
                },
                target = reorderTarget
            )
    ) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Drag grip is a sibling OUTSIDE combinedClickable and NEVER wrapped in TooltipBox (Tier 1 DnD contract)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("drag_grip_${track.id}")
                        .dragAndDropSource(
                            transferData = {
                                DragAndDropTransferData(
                                    clipData = ClipData.newPlainText(
                                        "CadenceTrack",
                                        "cadence-track:$latestTrackId"
                                    )
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CadenceIcons.DragHandle,
                        contentDescription = "Reorder ${track.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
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
                        Text(
                            text = "${index + 1}. ${track.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val bpmText = when {
                            track.originalBpm != null -> "${track.originalBpm.roundToInt()} BPM"
                            else -> "Tap to set BPM"
                        }
                        val sourceLabel = if (track.source == TrackSource.YOUTUBE_MUSIC) "YT Music" else "Local"
                        val timeText = if (track.durationSeconds > 0) {
                            " · ${TempoEngine.formatDuration(track.durationSeconds)} → ${TempoEngine.formatDuration(calc.adjustedDurationSeconds)}"
                        } else {
                            ""
                        }
                        Text(
                            text = "${track.artist} · $sourceLabel · $bpmText$timeText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Expressive speed multiplier pill button (tapping opens BPM editor directly!)
                    Surface(
                        onClick = onEditBpm,
                        shape = CircleShape,
                        color = when {
                            calc.matchMode == TempoMatchMode.UNSET -> MaterialTheme.colorScheme.surfaceContainerHighest
                            calc.matchMode == TempoMatchMode.HALF_TIME -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("speed_pill_${track.id}")
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (calc.matchMode == TempoMatchMode.UNSET) "Set BPM" else TempoEngine.formatRate(calc.playbackRate),
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    calc.matchMode == TempoMatchMode.UNSET -> MaterialTheme.colorScheme.onSurfaceVariant
                                    calc.matchMode == TempoMatchMode.HALF_TIME -> MaterialTheme.colorScheme.onTertiaryContainer
                                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                            val subTag = when {
                                isScanning -> "Scanning…"
                                calc.matchMode == TempoMatchMode.HALF_TIME -> "½× · $targetBpm"
                                calc.matchMode == TempoMatchMode.DOUBLE_TIME -> "2× · $targetBpm"
                                calc.matchMode == TempoMatchMode.DIRECT -> if (calc.wasClamped) "Clamped" else "${calc.effectiveBpm.roundToInt()} BPM"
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
                        text = { Text("Play Now") },
                        onClick = {
                            contextMenuOpen = false
                            onClick(false, false)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Scan BPM") },
                        onClick = {
                            contextMenuOpen = false
                            onScanBpm()
                        },
                        modifier = Modifier.testTag("menu_scan_bpm")
                    )
                    DropdownMenuItem(
                        text = { Text("Edit / Tap BPM") },
                        onClick = {
                            contextMenuOpen = false
                            onEditBpm()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Move Up") },
                        onClick = {
                            contextMenuOpen = false
                            onMoveUp()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Move Down") },
                        onClick = {
                            contextMenuOpen = false
                            onMoveDown()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Remove Track") },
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
