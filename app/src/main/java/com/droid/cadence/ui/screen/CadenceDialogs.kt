package com.droid.cadence.ui.screen

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.droid.cadence.domain.model.AudioOutputDevice
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.tempo.TempoEngine
import com.droid.cadence.ui.icons.CadenceIcons
import kotlin.math.roundToInt

@Composable
fun ImportYouTubePlaylistDialog(
    urlDraft: String,
    onUrlDraftChange: (String) -> Unit,
    canAppendToCurrent: Boolean,
    appendToCurrent: Boolean,
    onAppendToCurrentChange: (Boolean) -> Unit,
    isImporting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, Boolean) -> Unit,
    onTextFocusChanged: (Boolean) -> Unit
) {
    val inputFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        runCatching { inputFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .testTag("import_playlist_dialog")
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = CadenceIcons.AddLink,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Import Any YouTube Link",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "Paste any YouTube or YouTube Music link — a single song, video, Shorts, youtu.be link, or full playlist. Cadence detects each song's BPM and locks it to your target pace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = onUrlDraftChange,
                    label = { Text("YouTube Song, Video, or Playlist URL") },
                    placeholder = { Text("https://youtu.be/... or youtube.com/watch?v=... or playlist") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (urlDraft.isNotBlank() && !isImporting) onSubmit(urlDraft, appendToCurrent)
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                        .testTag("import_url_field")
                        .focusRequester(inputFocus)
                        .onFocusChanged { onTextFocusChanged(it.isFocused) }
                        .pointerHoverIcon(PointerIcon.Text)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.Tab) {
                                focusManager.moveFocus(
                                    if (ev.isShiftPressed) FocusDirection.Previous else FocusDirection.Next
                                )
                                true
                            } else if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                                onDismiss()
                                true
                            } else {
                                false
                            }
                        }
                )

                if (canAppendToCurrent) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .toggleable(
                                value = appendToCurrent,
                                onValueChange = onAppendToCurrentChange
                            )
                            .pointerHoverIcon(PointerIcon.Hand),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = appendToCurrent,
                            onCheckedChange = null
                        )
                        Text(
                            text = "Add into current playlist instead of opening separately",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = { onSubmit(urlDraft, appendToCurrent) },
                        enabled = urlDraft.isNotBlank() && !isImporting,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("import_submit_button")
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text(
                            text = if (isImporting) "Importing…" else "Import",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrackBpmEditorDialog(
    track: Track,
    settings: CadenceSettings,
    bpmDraft: String,
    onBpmDraftChange: (String) -> Unit,
    tapTempoBpm: Double?,
    onTapBeat: () -> Unit,
    onResetTap: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Double, Boolean) -> Unit,
    onTextFocusChanged: (Boolean) -> Unit
) {
    val inputFocus = remember { FocusRequester() }
    var tapPulseCount by remember { mutableIntStateOf(0) }
    val tapScale by animateFloatAsState(
        targetValue = if (tapPulseCount % 2 == 1) 1.04f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tapScale"
    )

    val parsedBpm = bpmDraft.toDoubleOrNull() ?: tapTempoBpm ?: track.originalBpm
    val previewCalc = TempoEngine.calculate(parsedBpm, track.durationSeconds, settings)

    LaunchedEffect(Unit) {
        runCatching { inputFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("bpm_editor_dialog")
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Set Song BPM",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.title} · ${track.artist}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                OutlinedTextField(
                    value = bpmDraft,
                    onValueChange = onBpmDraftChange,
                    label = { Text("Original Track BPM (40–240)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bpm_input_field")
                        .focusRequester(inputFocus)
                        .onFocusChanged { onTextFocusChanged(it.isFocused) }
                        .pointerHoverIcon(PointerIcon.Text)
                )

                // Live preview of calculated playback rate at user's Target BPM
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "At ${settings.targetBpm} BPM Target",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (parsedBpm != null) {
                                    "${parsedBpm.roundToInt()} BPM → ${previewCalc.effectiveBpm.roundToInt()} BPM"
                                } else {
                                    "Enter or tap song BPM"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = TempoEngine.formatRate(previewCalc.playbackRate),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Expressive Tap Tempo section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            tapPulseCount++
                            onTapBeat()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .scale(tapScale)
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                            .testTag("tap_tempo_button")
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text(
                            text = tapTempoBpm?.let { "Tap Beat (${it.roundToInt()} BPM)" } ?: "Tap Along to Beat",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = onResetTap,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text("Reset", maxLines = 1, softWrap = false)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            val finalBpm = bpmDraft.toDoubleOrNull() ?: tapTempoBpm ?: return@Button
                            onSave(finalBpm, bpmDraft.toDoubleOrNull() == null)
                        },
                        enabled = (bpmDraft.toDoubleOrNull() ?: tapTempoBpm)?.let { it in 40.0..240.0 } == true,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text("Save BPM", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun KeyboardShortcutsDialog(
    onDismiss: () -> Unit
) {
    val popupFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { popupFocus.requestFocus() }
    }

    val shortcuts = listOf(
        "Space / K" to "Play or pause active track",
        "J / L" to "Seek backward / forward 10 seconds",
        "R" to "Cycle repeat mode (Off / Repeat Song / Repeat All)",
        "Ctrl + Up / Down" to "Adjust target cadence by ±5 BPM",
        "Ctrl + I" to "Import any YouTube link (song or playlist)",
        "Ctrl + O" to "Add local audio files",
        "Ctrl + Click" to "Toggle track selection",
        "Shift + Click" to "Select track range",
        "Esc" to "Close active dialog or menu",
        "F1" to "Open keyboard shortcuts"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("shortcuts_dialog")
                .focusRequester(popupFocus)
                .focusable()
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = CadenceIcons.Keyboard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Keyboard Shortcuts",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                shortcuts.forEach { (keys, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            Text(
                                text = keys,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text("Done", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun AudioOutputPickerDialog(
    devices: List<AudioOutputDevice>,
    selectedDeviceId: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val popupFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { popupFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .testTag("audio_output_dialog")
                .focusRequester(popupFocus)
                .focusable()
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Audio Output Device",
                    style = MaterialTheme.typography.headlineSmall
                )
                FilledTonalButton(
                    onClick = {
                        onSelect(null)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text(
                        text = if (selectedDeviceId == null) "System Default (Active)" else "System Default",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                devices.forEach { dev ->
                    val isSelected = dev.id == selectedDeviceId
                    OutlinedButton(
                        onClick = {
                            onSelect(dev.id)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text(
                            text = "${dev.name} (${dev.typeLabel})${if (isSelected) " · Active" else ""}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Text("Close", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
