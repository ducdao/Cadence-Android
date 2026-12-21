package com.droid.cadence.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.droid.cadence.ui.theme.CadenceMotion
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceTooltipIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tooltipText: String = contentDescription,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = Color.Transparent
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = CadenceMotion.quickSpatial(),
        label = "iconButtonPressScale"
    )
    val animatedContainer by animateColorAsState(
        targetValue = containerColor,
        animationSpec = CadenceMotion.colorSpec,
        label = "iconButtonContainer"
    )
    val animatedTint by animateColorAsState(
        targetValue = tint,
        animationSpec = CadenceMotion.colorSpec,
        label = "iconButtonTint"
    )
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip {
                Text(text = tooltipText, maxLines = 1)
            }
        },
        state = rememberTooltipState()
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = animatedContainer,
                contentColor = animatedTint
            ),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .hoverable(interactionSource)
                .pointerHoverIcon(PointerIcon.Hand)
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription)
        }
    }
}

@Composable
fun DraggableVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val scrollMetrics by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            Triple(info.totalItemsCount, info.visibleItemsInfo.size, listState.firstVisibleItemIndex)
        }
    }
    val (totalItems, visibleCount, firstIndex) = scrollMetrics
    if (totalItems <= visibleCount || totalItems <= 0) return

    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    val latestTotal by rememberUpdatedState(totalItems)

    Box(
        modifier = modifier
            .width(12.dp)
            .fillMaxHeight()
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(listState) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val fraction = (change.position.y / h).coerceIn(0f, 1f)
                    val targetIdx = (fraction * (latestTotal - 1)).roundToInt().coerceIn(0, latestTotal - 1)
                    scope.launch { listState.scrollToItem(targetIdx) }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxHeight().width(8.dp)) {
            if (size.minDimension <= 0f) return@Canvas
            drawRoundRect(
                color = trackColor,
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            val thumbFraction = (visibleCount.toFloat() / totalItems.toFloat()).coerceIn(0.14f, 0.85f)
            val thumbHeight = (size.height * thumbFraction).coerceAtLeast(28.dp.toPx())
            val maxOffset = (size.height - thumbHeight).coerceAtLeast(0f)
            val progress = (firstIndex.toFloat() / (totalItems - visibleCount).coerceAtLeast(1).toFloat())
                .coerceIn(0f, 1f)
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(0f, maxOffset * progress),
                size = Size(size.width, thumbHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }
}

@Composable
fun DraggableSplitDivider(
    onDragDeltaDp: (Dp) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val density = LocalDensity.current
    val latestOnDrag by rememberUpdatedState(onDragDeltaDp)
    val handleColor by animateColorAsState(
        targetValue = if (hovered) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = CadenceMotion.colorSpec,
        label = "splitDividerColor"
    )
    val handleWidth by animateDpAsState(
        targetValue = if (hovered) 5.dp else 3.dp,
        animationSpec = CadenceMotion.quickSpatial(),
        label = "splitDividerWidth"
    )
    val handleHeight by animateDpAsState(
        targetValue = if (hovered) 60.dp else 48.dp,
        animationSpec = CadenceMotion.quickSpatial(),
        label = "splitDividerHeight"
    )

    Box(
        modifier = modifier
            .width(12.dp)
            .fillMaxHeight()
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val deltaDp = with(density) { dragAmount.x.toDp() }
                    latestOnDrag(deltaDp)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(handleWidth)
                .height(handleHeight)
                .clip(CircleShape)
                .background(handleColor)
        )
    }
}

@Composable
fun ExpressiveCadencePulseBar(
    targetBpm: Int,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    // Freeze 60fps Canvas animation whenever the app is not actively RESUMED or device is in Battery Saver mode
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val context = LocalContext.current
    val isPowerSave = remember(context, lifecycleState) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }
    val shouldAnimate = isPlaying && lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && !isPowerSave

    val beatDurationMs = (60_000 / targetBpm.coerceIn(100, 220)).coerceIn(240, 700)
    var phase by remember { mutableFloatStateOf(0.25f) }
    LaunchedEffect(shouldAnimate, beatDurationMs) {
        if (!shouldAnimate) {
            phase = 0.25f
            return@LaunchedEffect
        }
        val frameMs = 50L // Smooth lightweight ~20fps so Compose never fights WebView audio/video compositing
        val step = frameMs.toFloat() / beatDurationMs.toFloat()
        while (isActive) {
            phase = (phase + step) % 1f
            delay(frameMs)
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val muted = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        if (size.minDimension <= 0f) return@Canvas
        val barCount = 24
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        val center = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val normDist = abs(i - center) / center.coerceAtLeast(1f)
            val wave = if (isPlaying) {
                val waveVal = sin((phase * 2.0 * PI) + (i * 0.45)).toFloat()
                (0.35f + 0.65f * ((waveVal + 1f) / 2f)) * (1f - 0.45f * normDist)
            } else {
                0.28f + 0.42f * (1f - normDist)
            }
            val barH = (size.height * wave.coerceIn(0.18f, 1f))
            val x = i * (barWidth + gap)
            val y = (size.height - barH) / 2f
            val color = when {
                !isPlaying -> muted
                i % 4 == 0 -> primary
                i % 2 == 0 -> tertiary
                else -> primary.copy(alpha = 0.55f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
