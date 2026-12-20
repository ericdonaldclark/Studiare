package net.ericclark.studiare.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp

// Not staticCompositionLocalOf: this can change live (system setting toggled while the app is
// open, or the in-app preference flipped), and everything reading it needs to recompose.
val LocalReducedMotion = compositionLocalOf { false }

/** False when the user has turned off card flip animations: flips snap to the other face instead. */
val LocalCardFlipAnimated = compositionLocalOf { true }

/**
 * Global multiplier on every press-squish's depth (see [rememberPressSquishScale]), on top of
 * whatever [pressedScale] each call site passes — one knob to make every button's squish
 * uniformly more or less pronounced without touching every call site. 1f leaves call sites
 * exactly as specified; 1.2f makes every squish 20% deeper, 0.8f makes every squish 20%
 * shallower. It scales the dip below 1f (`1f - pressedScale`), not `pressedScale` itself, so it
 * adjusts intensity rather than inverting or clamping it.
 */
const val PRESS_SQUISH_INTENSITY = 1.2f

/**
 * The scale to apply for the app-wide "press-squish" feedback idiom: [pressedScale] (adjusted by
 * [PRESS_SQUISH_INTENSITY]) while pressed, springing back to 1f on release. This bypasses
 * [MaterialTheme.motionScheme] entirely (it's an interaction-driven scale, not an
 * enter/exit/content-size spec), so it checks [LocalReducedMotion] itself and snaps instead of
 * animating when reduced motion is active — [ReducedMotionScheme] alone would NOT cover this.
 */
@Composable
fun rememberPressSquishScale(interactionSource: InteractionSource, pressedScale: Float = 0.95f): State<Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val effectivePressedScale = 1f - (1f - pressedScale) * PRESS_SQUISH_INTENSITY
    return animateFloatAsState(
        targetValue = if (isPressed) effectivePressedScale else 1f,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressSquish"
    )
}

/** Applies the app-wide press-squish feedback (see [rememberPressSquishScale]) via [Modifier.scale]. */
fun Modifier.pressSquish(interactionSource: InteractionSource, pressedScale: Float = 0.95f): Modifier = composed {
    val scale by rememberPressSquishScale(interactionSource, pressedScale)
    this.scale(scale)
}

/**
 * A [MotionScheme] used in place of [MotionScheme.expressive] when [LocalReducedMotion] is true,
 * so every existing `MaterialTheme.motionScheme` call site in the app (pane resizing, dialog
 * entrances, nav transitions, the tree's column widths, etc.) automatically gets the right
 * reduced-motion behavior with no per-call-site changes.
 *
 * Spatial specs (position/size — slides, scales, resizes) stay instant: M3's reduced-motion
 * guidance says to disable "intense sliding or scaling animations." Effects specs (fades) are
 * NOT snapped to instant, though — M3 explicitly says reduced motion should "use subtle fades
 * instead of intense sliding or scaling," not eliminate transitions outright. A fully instant
 * fade is exactly the "jarring, disorienting" jump cut M3 separately warns against.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object ReducedMotionScheme : MotionScheme {
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 100)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 100)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 100)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
}

/**
 * Upper bound on horizontal screen/pane slide offsets. Using `fullWidth / 4` directly works well
 * on compact phones (~100dp), but on wide desktop windows (1200-1600dp) it slides 300-400dp in
 * the same 200-300ms — ~3-4x faster travel across a much larger pixel area. Capping at 112.dp
 * keeps phone transitions unchanged while keeping desktop slides at a consistent, smooth cadence.
 */
val MaxHorizontalSlideOffset = 112.dp

fun cappedSlideOffsetPx(fullWidth: Int, maxOffsetPx: Int): Int =
    minOf(fullWidth / 4, maxOffsetPx)
