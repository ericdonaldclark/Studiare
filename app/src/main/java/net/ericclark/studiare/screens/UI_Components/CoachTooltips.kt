package net.ericclark.studiare.screens.UI_Components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.sp
import net.ericclark.studiare.ActiveCoachTipKeyBridge
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.EscapeKeyGuard
import net.ericclark.studiare.LocalHintMode
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.R
import net.ericclark.studiare.components.getText
import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/** One anchored tip inside an in-app tooltip group. */
@Immutable
data class CoachTipStep(
    val id: String,
    val title: String,
    val body: String
)

/**
 * Coordinates a persistent rich-tooltip sequence (1 step or N steps with Previous/Next + counter
 * + Dismiss all). Passing `null` or an inactive controller to [CoachTooltipAnchor] is a zero-UI
 * pass-through so anchors stay cheap when tips are already seen or turned off.
 */
@Stable
class CoachTipController(
    val steps: List<CoachTipStep>,
    val activeStepIndex: Int?,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onDismissAll: () -> Unit,
    val onDismissOutside: () -> Unit
) {
    val activeStep: CoachTipStep?
        get() = activeStepIndex?.let { steps.getOrNull(it) }

    fun isStepActive(stepId: String): Boolean = activeStep?.id == stepId
}

/**
 * Anchors a persistent Material 3 [RichTooltip] to [content] whenever [controller] has [stepId]
 * active. Shows a `1 of N` counter and `Previous` / `Next` (`Done` on last step) for multi-step
 * groups, or `Got it` for single-step groups, always paired with `Dismiss all`.
 *
 * When [highlightShape] is non-null and the tooltip is visible, wraps [content] in a subtle
 * primary outline so it is unmistakable which control the caret points to.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachTooltipAnchor(
    stepId: String,
    controller: CoachTipController?,
    positioning: TooltipAnchorPosition = TooltipAnchorPosition.Below,
    highlightShape: Shape? = null,
    highlightContainerAlpha: Float = 0f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isActive = controller?.isStepActive(stepId) == true
    val step = if (isActive) controller?.activeStep else null
    val stepIndex = controller?.activeStepIndex ?: 0
    val totalSteps = controller?.steps?.size ?: 0

    // Fast path when no tooltip is active for this anchor — avoids extra TooltipBox overhead on
    // every deck tile or chrome button in normal use.
    if (!isActive || step == null || controller == null) {
        content()
        return
    }

    val tooltipState = rememberTooltipState(initialIsVisible = false, isPersistent = true)
    var hasShown by remember(stepId) { mutableStateOf(false) }

    LaunchedEffect(stepId, isActive) {
        if (isActive) {
            hasShown = false
            tooltipState.show()
        } else {
            tooltipState.dismiss()
        }
    }

    LaunchedEffect(tooltipState.isVisible) {
        if (tooltipState.isVisible) {
            hasShown = true
        } else if (hasShown && isActive) {
            // User dismissed the persistent tooltip by tapping outside / pressing Back.
            controller.onDismissOutside()
        }
    }

    val latestController by rememberUpdatedState(controller)
    val latestStepIndex by rememberUpdatedState(stepIndex)
    val latestTotalSteps by rememberUpdatedState(totalSteps)
    val bridgeOwner = remember { Any() }
    DisposableEffect(bridgeOwner, stepId, isActive, tooltipState.isVisible) {
        if (isActive && tooltipState.isVisible) {
            ActiveCoachTipKeyBridge.register(bridgeOwner) { event, isHintMode ->
                if (isHintMode && event.type == KeyEventType.KeyDown && event.key == Key.D) {
                    hasShown = false
                    tooltipState.dismiss()
                    latestController.onDismissAll()
                    return@register true
                }
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) {
                    return@register false
                }
                val isHandledNavKey = event.key in listOf(
                    Key.Escape, Key.Enter, Key.NumPadEnter, Key.Spacebar,
                    Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown, Key.Tab
                )
                if (!isHandledNavKey) return@register false
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.Escape -> {
                            EscapeKeyGuard.suppressNextKeyUp = true
                            hasShown = false
                            tooltipState.dismiss()
                            latestController.onDismissOutside()
                        }
                        Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.DirectionRight -> {
                            hasShown = false
                            if (latestStepIndex >= latestTotalSteps - 1) tooltipState.dismiss()
                            latestController.onNext()
                        }
                        Key.DirectionLeft -> {
                            if (latestTotalSteps > 1 && latestStepIndex > 0) {
                                hasShown = false
                                latestController.onPrevious()
                            }
                        }
                        // Consume Up/Down/Tab so keyboard focus never leaks behind the tooltip.
                        Key.DirectionUp, Key.DirectionDown, Key.Tab -> Unit
                    }
                }
                true
            }
        }
        onDispose { ActiveCoachTipKeyBridge.unregister(bridgeOwner) }
    }

    val hintMode = LocalHintMode.current
    val tooltipShape = TooltipDefaults.richTooltipContainerShape
    val tooltipColors = TooltipDefaults.richTooltipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        actionContentColor = MaterialTheme.colorScheme.primary
    )

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            positioning = positioning,
            spacingBetweenTooltipAndAnchor = 8.dp
        ),
        tooltip = {
            RichTooltip(
                modifier = Modifier.border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    shape = tooltipShape
                ),
                caretShape = TooltipDefaults.caretShape(),
                shape = tooltipShape,
                colors = tooltipColors,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (totalSteps > 1) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.tip_step_counter, stepIndex + 1, totalSteps),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hintMode) {
                            Spacer(Modifier.width(8.dp))
                            InlineCoachHintPill("Esc")
                        }
                    }
                },
                action = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                hasShown = false
                                tooltipState.dismiss()
                                controller.onDismissAll()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(getText(R.string.tip_dismiss_all))
                            if (hintMode) {
                                Spacer(Modifier.width(4.dp))
                                InlineCoachHintPill("D")
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (totalSteps > 1) {
                            TextButton(
                                onClick = {
                                    hasShown = false
                                    controller.onPrevious()
                                },
                                enabled = stepIndex > 0,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(getText(R.string.tip_previous))
                                if (hintMode && stepIndex > 0) {
                                    Spacer(Modifier.width(4.dp))
                                    InlineCoachHintPill("←")
                                }
                            }
                            TextButton(
                                onClick = {
                                    hasShown = false
                                    if (stepIndex == totalSteps - 1) tooltipState.dismiss()
                                    controller.onNext()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    getText(if (stepIndex == totalSteps - 1) R.string.done else R.string.next)
                                )
                                if (hintMode) {
                                    Spacer(Modifier.width(4.dp))
                                    InlineCoachHintPill("↵")
                                }
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    hasShown = false
                                    tooltipState.dismiss()
                                    controller.onNext()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(getText(R.string.tip_got_it))
                                if (hintMode) {
                                    Spacer(Modifier.width(4.dp))
                                    InlineCoachHintPill("↵")
                                }
                            }
                        }
                    }
                }
            ) {
                Text(text = step.body, style = MaterialTheme.typography.bodyMedium)
            }
        },
        state = tooltipState,
        enableUserInput = false,
        modifier = modifier
    ) {
        if (highlightShape != null && tooltipState.isVisible) {
            Surface(
                shape = highlightShape,
                color = if (highlightContainerAlpha > 0f) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = highlightContainerAlpha)
                } else {
                    Color.Transparent
                },
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            ) {
                content()
            }
        } else {
            content()
        }
    }
}

@Composable
private fun InlineCoachHintPill(label: String) {
    Box(
        modifier = Modifier
            .background(Color.Black, RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Centered, unanchored rich-tooltip card for app-wide or screen-level hints (such as the hardware
 * keyboard `Alt` shortcut overlay hint) that do not belong to a single button. Uses the same
 * high-contrast surface, border, and elevation styling as [CoachTooltipAnchor].
 */
@Composable
fun CoachCenteredTipDialog(
    title: String,
    body: String,
    icon: ImageVector? = null,
    onGotIt: () -> Unit,
    onDismissAll: () -> Unit,
    onDismissRequest: () -> Unit = onGotIt
) {
    val dimensions = LocalStudiareDimensions.current
    AnimatedDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        ),
        scrimColor = Color.Black.copy(alpha = 0.35f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = rememberDesktopSafeDialogTopPadding())
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .widthIn(min = 260.dp, max = 380.dp)
                    .fillMaxWidth()
                    .dialogKeyboardNav(onDismiss = onDismissRequest)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismissAll,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.withShortcut(Key.D, "D") { onDismissAll() }
                        ) {
                            Text(getText(R.string.tip_dismiss_all))
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = onGotIt,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.withShortcut(Key.Escape, "Esc") { onGotIt() }
                        ) {
                            Text(getText(R.string.tip_got_it))
                        }
                    }
                }
            }
        }
    }
}
