package com.droid.cadence.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Snappy Material 3 Expressive motion physics for Cadence.
 * Uses high-stiffness springs and fast effects so every transition feels
 * lively and tactile while settling quickly (~130-220ms).
 */
object CadenceMotion {

    /** Expressive fast spatial spring with subtle playful bounce (~180ms settle). */
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.70f,
        stiffness = 850f
    )

    /** Ultra-crisp spatial spring for press feedback, micro-morphs, and swaps (~130ms settle). */
    fun <T> quickSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 1150f
    )

    /** Snappy list item placement spring for drag/reorder animations. */
    val itemPlacementSpec: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.78f,
        stiffness = 680f
    )

    /** Fast non-overshooting effects spec for colors, alphas, and progress (~140ms). */
    fun <T> fastEffects(): FiniteAnimationSpec<T> = tween(
        durationMillis = 140,
        easing = FastOutSlowInEasing
    )

    val colorSpec: FiniteAnimationSpec<Color> = fastEffects()

    /** Expressive banner expand/collapse (Live BPM scanner, Offline banner). */
    val bannerEnter: EnterTransition =
        expandVertically(
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 900f)
        ) + fadeIn(animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing))

    val bannerExit: ExitTransition =
        shrinkVertically(
            animationSpec = spring(dampingRatio = 0.90f, stiffness = 1100f)
        ) + fadeOut(animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing))

    /** Fast icon swap (Play/Pause, Repeat/RepeatOne, Check). */
    val iconSwapTransition: ContentTransform =
        (scaleIn(
            initialScale = 0.76f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 1000f)
        ) + fadeIn(animationSpec = tween(durationMillis = 110))) togetherWith
            (scaleOut(
                targetScale = 0.76f,
                animationSpec = tween(durationMillis = 85)
            ) + fadeOut(animationSpec = tween(durationMillis = 85)))

    /** Directional rolling transition for numeric BPM / rate counters (~140ms). */
    fun AnimatedContentTransitionScope<Int>.directionalNumberTransform(): ContentTransform {
        val increasing = targetState >= initialState
        val slideSpec = spring<IntOffset>(dampingRatio = 0.82f, stiffness = 1050f)
        return if (increasing) {
            (slideInVertically(slideSpec) { it / 2 } + fadeIn(tween(110))) togetherWith
                (slideOutVertically(tween(90)) { -it / 2 } + fadeOut(tween(80)))
        } else {
            (slideInVertically(slideSpec) { -it / 2 } + fadeIn(tween(110))) togetherWith
                (slideOutVertically(tween(90)) { it / 2 } + fadeOut(tween(80)))
        }
    }

    /** Crisp flip transition for short dynamic labels (speed multiplier, mode text). */
    val compactLabelTransform: ContentTransform =
        (slideInVertically(spring(dampingRatio = 0.84f, stiffness = 1100f)) { it / 3 } +
            fadeIn(tween(110))) togetherWith
            (slideOutVertically(tween(80)) { -it / 3 } + fadeOut(tween(75)))

    /** Fast vertical size spring for containers whose height changes cleanly. */
    val sizeSpec: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.84f,
        stiffness = 950f
    )
}

/**
 * Single-mount expressive entrance animation (fast upward glide + crisp fade) for WebView-free
 * containers. Detaches its graphicsLayer completely once settled (~135ms) so zero persistent
 * offscreen RenderNode overhead remains.
 *
 * IMPORTANT: Never apply this to an ancestor of an AndroidView(WebView) — hardware HTML5 video
 * surfaces must stay free of ancestor graphicsLayer / alpha compositing to avoid audio dropouts.
 */
fun Modifier.expressiveEnter(
    key: Any?,
    offsetY: Dp = 12.dp
): Modifier = composed {
    val density = LocalDensity.current
    val initialPx = remember(density, offsetY) { with(density) { offsetY.toPx() } }
    val alpha = remember(key) { Animatable(0.76f) }
    val translation = remember(key) { Animatable(initialPx) }

    LaunchedEffect(key) {
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 135, easing = FastOutSlowInEasing)
            )
        }
        launch {
            translation.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 980f)
            )
        }
    }

    val curAlpha = alpha.value
    val curTranslation = translation.value
    if (curAlpha >= 0.999f && abs(curTranslation) < 0.5f) {
        this
    } else {
        graphicsLayer {
            this.alpha = curAlpha
            this.translationY = curTranslation
        }
    }
}
