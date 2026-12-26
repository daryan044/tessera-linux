// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalLayoutApi::class)

package com.daryan.tessera.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.daryan.tessera.R
import com.daryan.tessera.Shortcut

private val ICON_CHOICES = listOf(
    "terminal" to R.string.shortcut_icon_terminal, "code" to R.string.shortcut_icon_code, "globe" to R.string.shortcut_icon_web,
    "monitor" to R.string.shortcut_icon_desktop, "folder" to R.string.shortcut_icon_files, "spark" to R.string.shortcut_icon_ai,
)

/** Makes a new shortcut ([shortcut] with an empty id) or edits one. */
@Composable
fun ShortcutDialog(shortcut: Shortcut, onDismiss: () -> Unit, onSave: (Shortcut) -> Unit) {
    var name by remember { mutableStateOf(shortcut.name) }
    var command by remember { mutableStateOf(shortcut.command) }
    var window by remember { mutableStateOf(shortcut.window) }
    var root by remember { mutableStateOf(shortcut.root) }
    var icon by remember { mutableStateOf(shortcut.icon) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (shortcut.id.isEmpty()) R.string.shortcut_new_title else R.string.shortcut_edit_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.shortcut_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    command, { command = it },
                    label = { Text(stringResource(R.string.shortcut_command)) },
                    placeholder = { Text(stringResource(R.string.shortcut_command_placeholder)) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                )
                Text(
                    stringResource(R.string.shortcut_command_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.shortcut_type), style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(false to R.string.shortcut_type_terminal, true to R.string.shortcut_type_window).forEachIndexed { i, (value, label) ->
                        SegmentedButton(
                            selected = window == value,
                            onClick = { window = value },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                        ) { Text(stringResource(label)) }
                    }
                }
                Text(
                    if (window) {
                        stringResource(R.string.shortcut_window_hint)
                    } else {
                        stringResource(R.string.shortcut_terminal_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.shortcut_icon), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ICON_CHOICES.forEach { (key, label) ->
                        FilterChip(
                            selected = icon == key,
                            onClick = { icon = key },
                            leadingIcon = { Icon(appIcon(key), null, Modifier.size(18.dp)) },
                            label = { Text(stringResource(label)) },
                        )
                    }
                }
                SwitchLine(
                    stringResource(R.string.shortcut_run_as_root),
                    stringResource(R.string.shortcut_run_as_root_detail),
                    root,
                ) { root = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(shortcut.copy(name = name.trim(), command = command.trim(), window = window, root = root, icon = icon)) },
                enabled = name.isNotBlank() && command.isNotBlank(),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun SwitchLine(title: String, detail: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
