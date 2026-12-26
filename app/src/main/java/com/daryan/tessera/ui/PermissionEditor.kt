// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalLayoutApi::class)

package com.daryan.tessera.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.daryan.tessera.R
import com.daryan.tessera.container.Capability
import com.daryan.tessera.container.ContainerBackend
import com.daryan.tessera.container.Enforcement
import com.daryan.tessera.container.FsGrant
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.container.Permissions
import com.daryan.tessera.container.PhoneStorage

private data class SharedFolder(@StringRes val label: Int, val name: String, val dir: String)

/** Android folders offered for sharing, and where each appears in the container. */
private val SHARED_FOLDERS = listOf(
    SharedFolder(R.string.permissions_folder_downloads, "Downloads", "Download"),
    SharedFolder(R.string.permissions_folder_documents, "Documents", "Documents"),
    SharedFolder(R.string.permissions_folder_pictures, "Pictures", "Pictures"),
    SharedFolder(R.string.permissions_folder_camera, "Camera", "DCIM"),
    SharedFolder(R.string.permissions_folder_music, "Music", "Music"),
    SharedFolder(R.string.permissions_folder_movies, "Movies", "Movies"),
)
private val STORAGE = PhoneStorage.root

/**
 * An app's permissions, each with how well the current engine can hold the app to it, and
 * changeable: network, sound and root as switches, shared folders and devices as lists.
 * Changes apply from the app's next launch.
 */
@Composable
fun PermissionEditor(
    app: PermissionManifest,
    backend: ContainerBackend,
    /** Whether the user changed this app's permissions from what its manifest asks for. */
    changed: Boolean,
    /** Applies new permissions; returns what's wrong with them, if anything. */
    onChange: (Permissions) -> List<String>,
    onReset: () -> Unit,
) {
    val p = app.permissions
    val context = LocalContext.current
    var problems by remember { mutableStateOf<List<String>>(emptyList()) }
    var addingFolder by remember { mutableStateOf(false) }
    var addingDevice by remember { mutableStateOf(false) }
    fun change(next: Permissions) {
        problems = onChange(next)
    }
    fun pill(cap: Capability, restricts: Boolean) = if (restricts) backend.enforcement(cap, app) else null

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            SwitchRow(
                stringResource(R.string.permissions_network),
                if (p.network) stringResource(R.string.permissions_network_on) else stringResource(R.string.permissions_network_off),
                p.network, pill(Capability.NETWORK, !p.network),
            ) {
                change(p.copy(network = it))
            }
            Divider()
            SwitchRow(
                stringResource(R.string.permissions_sound),
                if (p.audio) stringResource(R.string.permissions_sound_on) else stringResource(R.string.permissions_sound_off),
                p.audio, pill(Capability.AUDIO, !p.audio),
            ) {
                change(p.copy(audio = it))
            }
            Divider()
            SwitchRow(
                stringResource(R.string.permissions_microphone),
                when {
                    !p.microphone -> stringResource(R.string.permissions_mic_off)
                    !p.audio -> stringResource(R.string.permissions_mic_needs_sound)
                    else -> stringResource(R.string.permissions_mic_on)
                },
                p.microphone, pill(Capability.AUDIO, !p.microphone),
            ) { change(p.copy(microphone = it)) }
            Divider()
            SwitchRow(
                stringResource(R.string.permissions_drives),
                if (p.drives) stringResource(R.string.permissions_drives_on) else stringResource(R.string.permissions_drives_off),
                p.drives, null,
            ) { change(p.copy(drives = it)) }
            Divider()
            SwitchRow(
                stringResource(R.string.permissions_usb),
                when {
                    !p.usb -> stringResource(R.string.permissions_usb_off)
                    backend.name == "PRoot" -> stringResource(R.string.permissions_usb_proot)
                    p.root -> stringResource(R.string.permissions_usb_root)
                    else -> stringResource(R.string.permissions_usb_on)
                },
                p.usb, pill(Capability.DEVICES, true).takeIf { p.usb },
            ) { change(p.copy(usb = it)) }
            Divider()
            SwitchRow(
                stringResource(R.string.permissions_adb),
                when {
                    !p.adb -> stringResource(R.string.permissions_adb_off)
                    backend.name == "Chroot" && !p.network -> stringResource(R.string.permissions_adb_needs_network)
                    else -> stringResource(R.string.permissions_adb_on)
                },
                p.adb, null,
            ) { change(if (it) p.copy(adb = true, network = true) else p.copy(adb = false)) }
            Divider()
            SwitchRow(
                stringResource(R.string.permissions_run_as_root),
                if (p.root) stringResource(R.string.permissions_root_on) else stringResource(R.string.permissions_root_off),
                p.root, null,
            ) { change(p.copy(root = it)) }
            Divider()
            InfoRow(
                stringResource(R.string.permissions_display),
                if (p.display) stringResource(R.string.permissions_display_on) else stringResource(R.string.permissions_display_off),
                pill(Capability.DISPLAY, true),
            )
            Divider()

            ListSection(
                title = stringResource(R.string.permissions_files),
                empty = stringResource(R.string.permissions_files_empty),
                items = p.filesystem.map { g ->
                    val path = g.path.removePrefix("$STORAGE/")
                    val name = if (path.isEmpty()) context.getString(R.string.permissions_all_storage) else path
                    val suffix = if (g.readOnly) " " + context.getString(R.string.permissions_read_only_suffix) else ""
                    "$name → ${g.mountAt}$suffix"
                },
                enforcement = pill(Capability.FILESYSTEM, true),
                addLabel = stringResource(R.string.permissions_share_folder),
                onAdd = { addingFolder = true },
                onRemove = { i -> change(p.copy(filesystem = p.filesystem.filterIndexed { j, _ -> j != i })) },
            )
            Divider()
            ListSection(
                title = stringResource(R.string.permissions_devices),
                empty = if (backend.name == "PRoot") stringResource(R.string.permissions_devices_empty_proot)
                else stringResource(R.string.permissions_devices_empty),
                items = p.devices,
                enforcement = pill(Capability.DEVICES, true),
                addLabel = stringResource(R.string.permissions_add_device),
                onAdd = { addingDevice = true },
                onRemove = { i -> change(p.copy(devices = p.devices.filterIndexed { j, _ -> j != i })) },
            )
        }
    }
    problems.forEach {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Text(
            stringResource(R.string.permissions_changes_next_open, app.name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (changed) TextButton(onClick = { problems = emptyList(); onReset() }) { Text(stringResource(R.string.permissions_reset)) }
    }

    if (addingFolder) {
        FolderDialog(
            taken = p.filesystem.map { it.mountAt },
            onDismiss = { addingFolder = false },
            onAdd = { grant -> addingFolder = false; change(p.copy(filesystem = p.filesystem + grant)) },
        )
    }
    if (addingDevice) {
        DeviceDialog(
            taken = p.devices,
            onDismiss = { addingDevice = false },
            onAdd = { path -> addingDevice = false; change(p.copy(devices = p.devices + path)) },
        )
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerLow)

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, enforcement: Enforcement?, onChecked: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                enforcement?.let { Spacer(Modifier.width(8.dp)); EnforcementPill(it) }
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun InfoRow(title: String, detail: String, enforcement: Enforcement?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        enforcement?.let { Spacer(Modifier.width(12.dp)); EnforcementPill(it) }
    }
}

@Composable
private fun ListSection(
    title: String,
    empty: String,
    items: List<String>,
    enforcement: Enforcement?,
    addLabel: String,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            enforcement?.let { EnforcementPill(it); Spacer(Modifier.width(8.dp)) }
        }
        if (items.isEmpty()) {
            Text(empty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { onRemove(i) }) { Icon(Icons.Rounded.Close, stringResource(R.string.action_remove), Modifier.size(18.dp)) }
            }
        }
        AssistChip(
            onClick = onAdd,
            label = { Text(addLabel) },
            leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) },
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Pick an Android folder (or type a path), where it shows up in the container, and read-only. */
@Composable
private fun FolderDialog(taken: List<String>, onDismiss: () -> Unit, onAdd: (FsGrant) -> Unit) {
    var host by remember { mutableStateOf("$STORAGE/Download") }
    var mountAt by remember { mutableStateOf("/home/user/Downloads") }
    var readOnly by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.permissions_share_folder)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SHARED_FOLDERS.forEach { folder ->
                        FilterChip(
                            selected = host == "$STORAGE/${folder.dir}",
                            onClick = { host = "$STORAGE/${folder.dir}"; mountAt = "/home/user/${folder.name}" },
                            label = { Text(stringResource(folder.label)) },
                        )
                    }
                    FilterChip(
                        selected = host == STORAGE,
                        onClick = { host = STORAGE; mountAt = "/mnt/android" },
                        label = { Text(stringResource(R.string.permissions_all_storage)) },
                    )
                }
                OutlinedTextField(host, { host = it }, label = { Text(stringResource(R.string.permissions_android_folder)) }, singleLine = true)
                OutlinedTextField(mountAt, { mountAt = it }, label = { Text(stringResource(R.string.permissions_appears_in_linux_at)) }, singleLine = true)
                if (mountAt.trimEnd('/') in taken) {
                    Text(stringResource(R.string.permissions_already_shared), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.permissions_read_only), Modifier.weight(1f))
                    Switch(checked = readOnly, onCheckedChange = { readOnly = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(FsGrant(host.trimEnd('/').ifEmpty { "/" }, mountAt.trimEnd('/'), readOnly)) },
                enabled = host.isNotBlank() && mountAt.isNotBlank() && mountAt.trimEnd('/') !in taken,
            ) { Text(stringResource(R.string.permissions_share)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Pick a plugged-in USB device or the GPU, or type a device path. */
@Composable
private fun DeviceDialog(taken: List<String>, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val devices = remember { com.daryan.tessera.container.HostDevices.list(context).filterNot { it.path in taken } }
    var path by remember { mutableStateOf("/dev/") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.permissions_add_device)) },
        text = {
            // Scrollable, so the path field stays reachable when many devices are listed.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (devices.isEmpty()) {
                    Text(stringResource(R.string.permissions_no_usb_devices), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                devices.forEach { d ->
                    Surface(onClick = { onAdd(d.path) }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(d.label, style = MaterialTheme.typography.titleSmall)
                            Text(d.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedTextField(path, { path = it }, label = { Text(stringResource(R.string.permissions_or_device_path)) }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(path.trim()) }, enabled = path.trim().length > 5 && path.trim() !in taken) { Text(stringResource(R.string.permissions_add_path)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun TextDialog(title: String, label: String, initial: String, hint: String?, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(text, { text = it }, label = { Text(label) }, singleLine = true)
                hint?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.permissions_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
