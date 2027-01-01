package net.ericclark.studiare.screens.Dialogs

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import net.ericclark.studiare.AnimatedDialog
import net.ericclark.studiare.StudiareSwitch
import net.ericclark.studiare.rememberDesktopSafeDialogTopPadding
import net.ericclark.studiare.withCtrlShortcut
import net.ericclark.studiare.withShortcut
import net.ericclark.studiare.screens.UI_Components.dialogKeyboardNav
import net.ericclark.studiare.screens.UI_Components.singleLineKeyboardField
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import net.ericclark.studiare.FlashcardViewModel
import net.ericclark.studiare.LocalShowSizeOverlay
import net.ericclark.studiare.PreferenceEntry
import net.ericclark.studiare.R
import net.ericclark.studiare.components.WindowSizeOverlay
import net.ericclark.studiare.components.getText

/** Whether [text] can be saved as [type]. Only number and boolean types are checked; text is always accepted. */
internal fun isValidPreferenceText(type: String, text: String): Boolean = when (type) {
    "Boolean" -> text == "true" || text == "false"
    "Int" -> text.trim().toIntOrNull() != null
    "Long" -> text.trim().toLongOrNull() != null
    "Float" -> text.trim().toFloatOrNull() != null
    "Double" -> text.trim().toDoubleOrNull() != null
    else -> true
}

/** The value shown in the table: the stored value, or the default with "(default)" after it. */
@Composable
private fun displayValue(entry: PreferenceEntry): String {
    val shown = entry.value ?: entry.defaultValue ?: return getText(R.string.pref_not_set)
    return if (entry.value == null || entry.value == entry.defaultValue) {
        getText(R.string.pref_default_value).format(shown)
    } else {
        shown
    }
}

/** Full-screen table of every saved preference. Booleans flip inline; other types open a small edit dialog. */
@Composable
fun SavedPreferencesDialog(viewModel: FlashcardViewModel, onDismiss: () -> Unit, onBackupData: (() -> Unit)? = null) {
    val allEntries by viewModel.savedPreferences.collectAsState()
    var editing by remember { mutableStateOf<PreferenceEntry?>(null) }
    var confirmResetAll by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val entries = remember(allEntries, searchQuery) {
        if (searchQuery.isBlank()) allEntries
        else allEntries.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }
    val rowShade = MaterialTheme.colorScheme.surfaceContainerHigh
    val searchFocusRequester = remember { FocusRequester() }
    val firstEditableRowFocusRequester = remember { FocusRequester() }
    val firstEditableIndex = remember(entries) { entries.indexOfFirst { it.editable } }
    val focusManager = LocalFocusManager.current

    AnimatedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        dismissOnScrimClick = false
    ) {
        Box(modifier = Modifier.fillMaxSize().dialogKeyboardNav(onDismiss = onDismiss)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = rememberDesktopSafeDialogTopPadding())
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = getText(R.string.pref_close))
                        }
                        Text(
                            getText(R.string.saved_preferences_title),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { confirmResetAll = true },
                            modifier = Modifier.withShortcut(Key.R, "R") { confirmResetAll = true }
                        ) {
                            Text(getText(R.string.pref_reset_all))
                        }
                    }
                    Text(
                        getText(R.string.saved_preferences_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(getText(R.string.pref_search_placeholder)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = getText(R.string.pref_search_clear))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .focusRequester(searchFocusRequester)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    event.key == Key.DirectionDown &&
                                    !event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed
                                ) {
                                    val movedToFirstRow = firstEditableIndex >= 0 &&
                                        runCatching { firstEditableRowFocusRequester.requestFocus() }.isSuccess
                                    if (!movedToFirstRow) {
                                        if (!focusManager.moveFocus(FocusDirection.Down)) {
                                            focusManager.moveFocus(FocusDirection.Next)
                                        }
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            .singleLineKeyboardField(OutlinedTextFieldDefaults.shape)
                            .withShortcut(Key.F, "F") { runCatching { searchFocusRequester.requestFocus() } }
                    )

                    // Table header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(getText(R.string.pref_col_name), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.42f))
                        Text(getText(R.string.pref_col_type), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.2f))
                        Text(getText(R.string.pref_col_value), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.38f))
                    }

                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(entries) { index, entry ->
                            // Zebra striping: every other row takes the shaded colour
                            val rowBackground = if (index % 2 == 1) rowShade else MaterialTheme.colorScheme.surface
                            val isFirstEditable = index == firstEditableIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBackground)
                                    .then(if (isFirstEditable) Modifier.focusRequester(firstEditableRowFocusRequester) else Modifier)
                                    .then(
                                        when {
                                            entry.editable && entry.type == "Boolean" -> Modifier.clickable {
                                                viewModel.savePreference(entry.name, "Boolean", (entry.value != "true").toString())
                                            }
                                            entry.editable -> Modifier.clickable { editing = entry }
                                            else -> Modifier
                                        }
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(0.42f)) {
                                    Text(entry.name, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (!entry.editable) {
                                        Text(getText(R.string.pref_read_only), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(entry.type, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.2f))
                                Row(modifier = Modifier.weight(0.38f), verticalAlignment = Alignment.CenterVertically) {
                                    if (entry.type == "Boolean" && entry.editable) {
                                        StudiareSwitch(
                                            checked = entry.value == "true",
                                            onCheckedChange = { viewModel.savePreference(entry.name, "Boolean", it.toString()) },
                                            modifier = Modifier.focusProperties { canFocus = false }
                                        )
                                        if (entry.value == null) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(getText(R.string.pref_default_suffix), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    } else {
                                        val usingDefault = entry.value == null || entry.value == entry.defaultValue
                                        Text(
                                            displayValue(entry),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (usingDefault) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (LocalShowSizeOverlay.current) {
                WindowSizeOverlay(Modifier.align(Alignment.TopEnd))
            }
        }
    }

    if (confirmResetAll) {
        net.ericclark.studiare.ConfirmationDialog(
            title = getText(R.string.pref_reset_all),
            text = getText(R.string.pref_reset_all_confirm),
            confirmButtonText = getText(R.string.pref_reset_all),
            confirmButtonColors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            onConfirm = {
                viewModel.resetAllPreferences()
                confirmResetAll = false
            },
            onDismiss = { confirmResetAll = false },
            onBackupData = onBackupData
        )
    }

    editing?.let { entry ->
        PreferenceEditDialog(
            entry = entry,
            onSave = { text ->
                viewModel.savePreference(entry.name, entry.type, text)
                editing = null
            },
            onReset = {
                viewModel.clearPreference(entry.name, entry.type)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun PreferenceEditDialog(
    entry: PreferenceEntry,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(entry.value ?: "") }
    val valid = isValidPreferenceText(entry.type, text)
    val isNumber = entry.type in setOf("Int", "Long", "Float", "Double")
    val dimensions = net.ericclark.studiare.ui.theme.LocalStudiareDimensions.current

    net.ericclark.studiare.AnimatedDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(dimensions.cornerRadiusMedium),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 6.dp,
            modifier = Modifier.dialogKeyboardNav(onDismiss = onDismiss)
        ) {
            Column(modifier = Modifier.padding(dimensions.paddingLarge).widthIn(min = 280.dp, max = 560.dp)) {
                Text(entry.name, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(dimensions.spacingMedium))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(entry.type) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { m ->
                            if (!entry.type.startsWith("Set")) m.singleLineKeyboardField(OutlinedTextFieldDefaults.shape) else m
                        },
                    singleLine = !entry.type.startsWith("Set"),
                    isError = !valid,
                    supportingText = if (!valid) {
                        { Text(getText(R.string.pref_invalid_number).format(entry.type)) }
                    } else if (entry.type.startsWith("Set")) {
                        { Text(getText(R.string.pref_comma_separated)) }
                    } else null,
                    placeholder = entry.defaultValue?.let { default -> { Text(getText(R.string.pref_default_value).format(default)) } }
                )
                Spacer(Modifier.height(dimensions.spacingLarge))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.withShortcut(Key.R, "R") { onReset() }
                    ) { Text(getText(R.string.pref_reset_default)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.withShortcut(Key.Escape, "Esc") { onDismiss() }
                    ) { Text(getText(R.string.cancel)) }
                    Spacer(Modifier.width(dimensions.spacingSmall))
                    TextButton(
                        onClick = { onSave(text) },
                        enabled = valid,
                        modifier = if (valid) Modifier.withCtrlShortcut(Key.S, "Ctrl+S", aliasKeys = listOf(Key.Enter, Key.NumPadEnter)) { onSave(text) } else Modifier
                    ) { Text(getText(R.string.save)) }
                }
            }
        }
    }
}
