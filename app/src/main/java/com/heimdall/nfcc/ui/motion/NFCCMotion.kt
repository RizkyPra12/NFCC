/**
 * Material 3 Expressive spring physics, screen transitions, and press-bounce modifiers for NFCC.
 * Spatial springs govern movement/scale; critically damped effects springs govern opacity/color.
 */
package com.heimdall.nfcc.ui.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset

val FastSpatialSpring: SpringSpec<Float> = spring(
    dampingRatio = 0.6f,
    stiffness = 800f
)

val DefaultSpatialSpring: SpringSpec<Float> = spring(
    dampingRatio = 0.8f,
    stiffness = 380f
)

val DefaultEffectsSpring: SpringSpec<Float> = spring(
    dampingRatio = 1.0f,
    stiffness = 1600f
)

val SpatialSpringSpec: SpringSpec<Float> = DefaultSpatialSpring

val SpatialIntOffsetSpring: SpringSpec<IntOffset> = spring(
    dampingRatio = 0.80f,
    stiffness = 380f
)

val EffectsSpringSpec: SpringSpec<Float> = DefaultEffectsSpring

/**
 * Expressive forward navigation transition: horizontal spatial glide + subtle scale & fade.
 */
fun pushScreenTransition(): ContentTransform {
    val enter = slideInHorizontally(animationSpec = SpatialIntOffsetSpring) { fullWidth ->
        (fullWidth * 0.25f).toInt()
    } + fadeIn(animationSpec = EffectsSpringSpec)

    val exit = slideOutHorizontally(animationSpec = SpatialIntOffsetSpring) { fullWidth ->
        -(fullWidth * 0.14f).toInt()
    } + fadeOut(animationSpec = EffectsSpringSpec)

    return enter togetherWith exit
}

/**
 * Expressive backward navigation transition: reverses the spatial glide smoothly.
 */
fun popScreenTransition(): ContentTransform {
    val enter = slideInHorizontally(animationSpec = SpatialIntOffsetSpring) { fullWidth ->
        -(fullWidth * 0.14f).toInt()
    } + fadeIn(animationSpec = EffectsSpringSpec)

    val exit = slideOutHorizontally(animationSpec = SpatialIntOffsetSpring) { fullWidth ->
        (fullWidth * 0.25f).toInt()
    } + fadeOut(animationSpec = EffectsSpringSpec)

    return enter togetherWith exit
}

/**
 * Expressive top-level route switch (Ban / AppLock / Auth / Main shell).
 */
fun topLevelRouteTransition(): ContentTransform {
    val enter = fadeIn(animationSpec = EffectsSpringSpec) + scaleIn(
        initialScale = 0.97f,
        animationSpec = SpatialSpringSpec
    )
    val exit = fadeOut(animationSpec = EffectsSpringSpec) + scaleOut(
        targetScale = 1.02f,
        animationSpec = SpatialSpringSpec
    )
    return enter togetherWith exit
}

/**
 * Tactile spring scale bounce on press without consuming pointer events,
 * so it composes safely alongside `clickable` or `combinedClickable`.
 */
fun Modifier.expressivePressBounce(pressedScale: Float = 0.96f): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = FastSpatialSpring,
        label = "expressive_press_bounce"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                try {
                    waitForUpOrCancellation()
                } finally {
                    isPressed = false
                }
            }
        }
}

/**
 * Overload driven by an existing [InteractionSource] (e.g. shared with `clickable` or M3 buttons).
 */
fun Modifier.expressivePressBounce(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = FastSpatialSpring,
        label = "expressive_press_bounce_source"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
