package com.droid.cadence.ui.screen

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.TempoMatchMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.domain.tempo.TempoEngine
import com.droid.cadence.player.RetainedYouTubeWebViewController
import com.droid.cadence.player.YouTubeMusicWebPlayerStage
import com.droid.cadence.ui.components.CadenceTooltipIconButton
import com.droid.cadence.ui.components.ExpressiveCadencePulseBar
import com.droid.cadence.ui.icons.CadenceIcons
import com.droid.cadence.ui.state.CadenceUiState
import kotlin.math.roundToInt

@Composable
fun CadencePlayerDeckPane(
    state: CadenceUiState,
    webViewController: RetainedYouTubeWebViewController?,
    isFullscreen: Boolean,
    onUpdateTargetBpm: (Int) -> Unit,
    onStepTargetBpm: (Int) -> Unit,
    onToggleSmartHarmonic: (Boolean) -> Unit,
    onTogglePitchLock: (Boolean) -> Unit,
    onToggleMetronome: (Boolean) -> Unit,
    onToggleRepeatSong: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    onSeekBySeconds: (Int) -> Unit,
    onYouTubeTelemetry: (Int, Int, Boolean, Float) -> Unit,
    onYouTubeTrackEnded: () -> Unit,
    onOpenBpmEditor: (Track) -> Unit,
    onScanTrackBpm: (Track) -> Unit = {},
    onCancelLiveBpmScan: () -> Unit = {},
    onChangeScanDuration: (Int) -> Unit = {},
    onOpenAudioDevicePicker: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenExternalYouTube: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTrack = state.activeTrack
    val calc = activeTrack?.let { state.tempoFor(it) }
    val scrollState = rememberScrollState()

    val heroScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.015f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "heroScale"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Expressive Material 3 Cadence Target Hero Card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(heroScale)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "TARGET CADENCE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${state.settings.targetBpm}",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("hero_bpm_readout")
                                )
                                Text(
                                    text = "BPM",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CadenceTooltipIconButton(
                                icon = CadenceIcons.Remove,
                                contentDescription = "Decrease target BPM",
                                tooltipText = "Decrease target BPM (-1)",
                                onClick = { onStepTargetBpm(-1) },
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f),
                                modifier = Modifier.testTag("bpm_minus_button")
                            )
                            CadenceTooltipIconButton(
                                icon = CadenceIcons.Add,
                                contentDescription = "Increase target BPM",
                                tooltipText = "Increase target BPM (+1)",
                                onClick = { onStepTargetBpm(1) },
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f),
                                modifier = Modifier.testTag("bpm_plus_button")
                            )
                        }
                    }

                    Slider(
                        value = state.settings.targetBpm.toFloat(),
                        onValueChange = { onUpdateTargetBpm(it.roundToInt()) },
                        valueRange = TempoEngine.MIN_TARGET_BPM.toFloat()..TempoEngine.MAX_TARGET_BPM.toFloat(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("target_bpm_slider")
                    )

                    ExpressiveCadencePulseBar(
                        targetBpm = state.settings.targetBpm,
                        isPlaying = state.isAudioActivelyPlaying
                    )

                    // Quick expressive toggle pills (>= 48dp both visually and in touch bounds)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveTogglePill(
                            label = "Smart ½×",
                            selected = state.settings.smartHarmonicMatch,
                            onClick = { onToggleSmartHarmonic(!state.settings.smartHarmonicMatch) },
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveTogglePill(
                            label = "Pitch",
                            selected = state.settings.preservePitch,
                            onClick = { onTogglePitchLock(!state.settings.preservePitch) },
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveTogglePill(
                            label = "Repeat 1",
                            selected = state.settings.repeatMode == RepeatMode.REPEAT_ONE,
                            onClick = onToggleRepeatSong,
                            modifier = Modifier.weight(1f).testTag("hero_repeat_song_pill")
                        )
                        ExpressiveTogglePill(
                            label = "Click",
                            selected = state.settings.metronomeEnabled,
                            onClick = { onToggleMetronome(!state.settings.metronomeEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. Active Track Stage (YouTube Music WebView OR Local Audio Engine Deck)
            if (activeTrack != null && calc != null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeTrack.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val origLabel = activeTrack.originalBpm?.let { "${it.roundToInt()} BPM" } ?: "BPM Unset"
                                val modeLabel = when (calc.matchMode) {
                                    TempoMatchMode.HALF_TIME -> "Half-time lock"
                                    TempoMatchMode.DOUBLE_TIME -> "Double-time lock"
                                    TempoMatchMode.DIRECT -> "Direct lock"
                                    TempoMatchMode.UNSET -> "Neutral 1.00×"
                                }
                                Text(
                                    text = "${activeTrack.artist} · $origLabel → ${TempoEngine.formatRate(calc.playbackRate)} ($modeLabel)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            CadenceTooltipIconButton(
                                icon = CadenceIcons.PulseWave,
                                contentDescription = "Listen and scan song BPM",
                                tooltipText = "Listen & Scan BPM",
                                onClick = { onScanTrackBpm(activeTrack) },
                                modifier = Modifier.testTag("player_scan_bpm_button")
                            )

                            CadenceTooltipIconButton(
                                icon = CadenceIcons.Edit,
                                contentDescription = "Edit song BPM",
                                tooltipText = "Edit / Tap BPM",
                                onClick = { onOpenBpmEditor(activeTrack) }
                            )

                            if (activeTrack.source == TrackSource.YOUTUBE_MUSIC) {
                                CadenceTooltipIconButton(
                                    icon = CadenceIcons.Fullscreen,
                                    contentDescription = "Toggle fullscreen player",
                                    tooltipText = "Fullscreen player",
                                    onClick = onToggleFullscreen
                                )
                                CadenceTooltipIconButton(
                                    icon = CadenceIcons.OpenInNew,
                                    contentDescription = "Open in YouTube Music",
                                    tooltipText = "Open in YouTube Music",
                                    onClick = { onOpenExternalYouTube(activeTrack) }
                                )
                            } else {
                                CadenceTooltipIconButton(
                                    icon = CadenceIcons.Speaker,
                                    contentDescription = "Choose audio output",
                                    tooltipText = "Audio output device",
                                    onClick = onOpenAudioDevicePicker
                                )
                            }
                        }

                        if (state.liveBpmScan != null) {
                            LiveBpmListeningBanner(
                                scan = state.liveBpmScan,
                                onCancel = onCancelLiveBpmScan,
                                onChangeDuration = onChangeScanDuration
                            )
                        }

                        if (activeTrack.source == TrackSource.YOUTUBE_MUSIC && !activeTrack.videoId.isNullOrBlank()) {
                            if (webViewController != null) {
                                YouTubeMusicWebPlayerStage(
                                    controller = webViewController,
                                    isFullscreen = isFullscreen,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            val repeatBadge = when (state.settings.repeatMode) {
                                RepeatMode.REPEAT_ONE -> " · Repeat Song"
                                RepeatMode.REPEAT_ALL -> " · Repeat Playlist"
                                RepeatMode.OFF -> ""
                            }
                            Text(
                                text = state.appliedWebRate?.let { applied ->
                                    "Background audio ready · ${TempoEngine.formatRate(applied)} · Pitch ${if (state.settings.preservePitch) "locked" else "scaled"}$repeatBadge"
                                } ?: "Background audio ready · Target ${TempoEngine.formatRate(calc.playbackRate)}$repeatBadge",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        } else {
                            // Local audio progress bar & background-ready status
                            val progress = if (state.durationSeconds > 0) {
                                (state.positionSeconds.toFloat() / state.durationSeconds.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = TempoEngine.formatDuration(state.positionSeconds),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Screen-off background ready · ${TempoEngine.formatRate(calc.playbackRate)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = TempoEngine.formatDuration(state.durationSeconds),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // 3. Expressive Transport Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CadenceTooltipIconButton(
                                icon = CadenceIcons.SkipPrevious,
                                contentDescription = "Previous track",
                                tooltipText = "Previous track",
                                onClick = onPlayPrevious
                            )
                            FilledTonalButton(
                                onClick = { onSeekBySeconds(-10) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Text("-10s", maxLines = 1, softWrap = false)
                            }
                            FilledIconButton(
                                onClick = onTogglePlayPause,
                                shape = RoundedCornerShape(22.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("play_pause_button")
                                    .pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) CadenceIcons.Pause else CadenceIcons.Play,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            FilledTonalButton(
                                onClick = { onSeekBySeconds(10) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Text("+10s", maxLines = 1, softWrap = false)
                            }
                            CadenceTooltipIconButton(
                                icon = CadenceIcons.SkipNext,
                                contentDescription = "Next track",
                                tooltipText = "Next track",
                                onClick = onPlayNext
                            )
                            val repeatIcon = if (state.settings.repeatMode == RepeatMode.REPEAT_ONE) {
                                CadenceIcons.RepeatOne
                            } else {
                                CadenceIcons.Repeat
                            }
                            val repeatLabel = when (state.settings.repeatMode) {
                                RepeatMode.OFF -> "Repeat: Off"
                                RepeatMode.REPEAT_ONE -> "Repeat: Current Song"
                                RepeatMode.REPEAT_ALL -> "Repeat: Playlist"
                            }
                            CadenceTooltipIconButton(
                                icon = repeatIcon,
                                contentDescription = repeatLabel,
                                tooltipText = repeatLabel,
                                onClick = onCycleRepeatMode,
                                tint = if (state.settings.repeatMode != RepeatMode.OFF) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                containerColor = if (state.settings.repeatMode == RepeatMode.REPEAT_ONE) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                                },
                                modifier = Modifier.testTag("repeat_mode_button")
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Ready to Run at ${state.settings.targetBpm} BPM",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Select or import a YouTube Music playlist or local running tracks to start pitch-preserved cadence playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .pointerHoverIcon(PointerIcon.Hand)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PictureInPictureDeck(
    state: CadenceUiState,
    onTogglePlayPause: () -> Unit
) {
    val activeTrack = state.activeTrack
    val calc = activeTrack?.let { state.tempoFor(it) }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${state.settings.targetBpm} BPM",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = activeTrack?.title ?: "Cadence",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Button(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(
                    text = if (state.isPlaying) {
                        "Pause · ${calc?.let { TempoEngine.formatRate(it.playbackRate) } ?: "1.00×"}"
                    } else {
                        "Play"
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
