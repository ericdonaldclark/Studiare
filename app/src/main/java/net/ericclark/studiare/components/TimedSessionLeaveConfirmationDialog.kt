package net.ericclark.studiare.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.R
import net.ericclark.studiare.ui.theme.LocalStudiareDimensions

/**
 * Shown by [FlashcardViewModel.attemptLeaveStudySession] whenever the user tries to leave a
 * running Timed Session (back arrow or hardware/gesture back - see StudySessionScreenLifecycle in
 * MainActivity.kt) while Pause Outside Session is off. Unlike backgrounding the whole app, there's
 * no genuine reason to navigate to the rest of this app mid-timer, so this interrupts that with an
 * explicit choice instead of silently letting the clock keep running unattended.
 *
 * Three stacked buttons rather than a standard two-button confirm/dismiss layout, since all three
 * choices (remain, leave but keep it, leave and discard it) are equally legitimate - not a single
 * "safe" default next to a single "destructive" alternative.
 */
@Composable
fun TimedSessionLeaveConfirmationDialog(viewModel: FlashcardViewModel) {
    val dimensions = LocalStudiareDimensions.current

    AnimatedDialog(onDismissRequest = { viewModel.dismissLeaveTimedSessionDialog() }, dismissOnScrimClick = false) {
        Surface(
            modifier = Modifier.dialogKeyboardNav(onDismiss = { viewModel.dismissLeaveTimedSessionDialog() }),
            shape = RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(dimensions.paddingLarge)
                    .widthIn(min = 280.dp, max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = dimensions.spacingSmall).size(32.dp)
                )
                Text(
                    getText(R.string.timed_session_leave_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(dimensions.spacingSmall))
                Text(
                    getText(R.string.timed_session_leave_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(dimensions.spacingLarge))

                Button(
                    onClick = { viewModel.dismissLeaveTimedSessionDialog() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .withShortcut(Key.Escape, "Esc", centerOnTarget = true) { viewModel.dismissLeaveTimedSessionDialog() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.timed_session_leave_remain)) }
                Spacer(Modifier.height(dimensions.spacingSmall))

                OutlinedButton(
                    onClick = { viewModel.confirmLeaveTimedSessionRestartAndSave() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .withShortcut(Key.R, "R", centerOnTarget = true) { viewModel.confirmLeaveTimedSessionRestartAndSave() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.timed_session_leave_restart_and_save)) }
                Spacer(Modifier.height(dimensions.spacingSmall))

                OutlinedButton(
                    onClick = { viewModel.confirmLeaveTimedSessionDelete() },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .withShortcut(Key.D, "D", centerOnTarget = true) { viewModel.confirmLeaveTimedSessionDelete() },
                    shape = RoundedCornerShape(dimensions.cornerRadiusButton)
                ) { Text(getText(R.string.timed_session_leave_delete)) }
            }
        }
    }
}
