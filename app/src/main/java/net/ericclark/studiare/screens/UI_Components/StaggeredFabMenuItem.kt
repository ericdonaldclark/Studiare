package net.ericclark.studiare.screens.UI_Components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/** Per-item reveal delay step for [StaggeredFabMenuItem]'s stagger — small enough that a 3-item
 * menu finishes revealing well within a normal FAB-menu open gesture's attention span. */
private const val FabMenuStaggerStepMs = 40

/**
 * One rounded-rectangle item in a hand-rolled FAB menu (Decks' Export/Import/Create Deck and Set
 * Manager's Clone Parent/Pick & Choose/Filter & Sort), approximating the staggered reveal of M3's
 * own [androidx.compose.material3.FloatingActionButtonMenuItem] without being able to reuse it
 * directly — that component's shape is hardcoded to a pill via an internal token with no public
 * override, so it can't be reshaped to this app's rounded-rect button language.
 *
 * @param revealOrder 0 for the item closest to the main toggle button (appears first as the menu
 * opens), increasing by 1 per item moving away from it — each later item's entrance is delayed an
 * extra [FabMenuStaggerStepMs], mirroring M3's own nearest-to-button-first cascade direction. Exit
 * (menu closing) is not staggered — every item collapses together for a snappier dismiss.
 */
@Composable
fun StaggeredFabMenuItem(
    visible: Boolean,
    revealOrder: Int,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val revealDelay = revealOrder * FabMenuStaggerStepMs
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 220, delayMillis = revealDelay)) +
            expandVertically(
                expandFrom = Alignment.Bottom,
                animationSpec = tween(durationMillis = 220, delayMillis = revealDelay)
            ),
        exit = fadeOut(animationSpec = tween(durationMillis = 120)) +
            shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = tween(durationMillis = 120))
    ) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = containerColor,
            contentColor = contentColor,
            icon = icon,
            text = text,
            shape = shape
        )
    }
}
