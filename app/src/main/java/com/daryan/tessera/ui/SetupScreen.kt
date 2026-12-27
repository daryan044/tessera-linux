@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui

import com.daryan.tessera.container.PhantomLimit
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.daryan.tessera.BackendMode
import com.daryan.tessera.R
import com.daryan.tessera.container.Distro
import com.daryan.tessera.container.HostStatus
import com.daryan.tessera.container.InstallState

private enum class ItemState { Done, Todo, Warn }

@Composable
fun SetupScreen(
    status: HostStatus?,
    mode: BackendMode,
    install: InstallState,
    padding: PaddingValues,
    onMode: (BackendMode) -> Unit,
    onRefresh: () -> Unit,
    onInstall: () -> Unit,
    onCancelInstall: () -> Unit,
    onLiftPhantomLimit: () -> Unit,
    /** Whether chroot mode's Linux system is being deleted, and what deletes it. */
    removingLinux: Boolean,
    onRemoveLinux: (restoreLimit: Boolean) -> Unit,
    diagnosticsEnabled: Boolean,
    onDiagnostics: (Boolean) -> Unit,
    /** Puts the notes and recent session logs on the clipboard, for any assistant. */
    onCopyDiagnostics: () -> Unit,
    onShowIntro: () -> Unit,
    /** A backup or restore under way, and what starts one (#19). */
    backup: com.daryan.tessera.LauncherViewModel.BackupProgress? = null,
    onBackup: () -> Unit = {},
    onRestore: () -> Unit = {},
    /** What Droidspaces mode can do with its containers; null where there's no such mode. */
    droidspaces: DroidspacesActions? = null,
    /** What the picked Droidspaces container is being made to do ("Starting web"), while it does it. */
    containerBusy: String? = null,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text(stringResource(R.string.setup_engine_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                BackendMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = mode == m,
                        onClick = { onMode(m) },
                        enabled = m == BackendMode.PROOT || status?.su != null,
                        shape = SegmentedButtonDefaults.itemShape(i, BackendMode.entries.size),
                    ) { Text(m.short, maxLines = 1) }
                }
            }
        }

        if (status == null) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                ) {
                    ContainedLoadingIndicator(Modifier.size(72.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.setup_checking_device), style = MaterialTheme.typography.bodyLarge)
                }
            }
            return@LazyColumn
        }

        item {
            SetupItem(
                state = if (status.prootBinary) ItemState.Done else ItemState.Todo,
                title = stringResource(R.string.setup_proot_title),
                body = if (status.prootBinary) stringResource(R.string.setup_proot_ready)
                else stringResource(R.string.setup_proot_missing),
            )
        }
        if (mode == BackendMode.DROIDSPACES) {
            item { DroidspacesEngineItem(status) }
            item { DroidspacesContainerItem(status, droidspaces, containerBusy) }
        } else item {
            val distro = Distro.DEBIAN
            // Each mode has its own system: in app storage for PRoot, under /data/local for chroot.
            val chroot = mode == BackendMode.CHROOT
            val installed = if (chroot) status.chrootRootfs == true else status.prootRootfs
            SetupItem(
                state = if (installed) ItemState.Done else ItemState.Todo,
                title = if (chroot) stringResource(R.string.setup_system_title_chroot) else stringResource(R.string.setup_system_title),
                body = when {
                    installed && chroot -> stringResource(R.string.setup_system_chroot_installed, distro.label)
                    installed -> stringResource(R.string.setup_system_installed, distro.label)
                    // A reinstalled Tessera is a new app to Magisk, and a frozen Magisk app (HyperOS
                    // freezes it in the background) shows no prompt: the request just times out.
                    // KernelSU and its forks never prompt: an app not in their list is refused.
                    chroot && status.chrootRootfs == null ->
                        stringResource(R.string.setup_system_root_missing)
                    install is InstallState.Failed -> stringResource(R.string.setup_install_failed, install.message)
                    install.running -> stringResource(R.string.setup_system_installing, distro.label)
                    chroot -> stringResource(R.string.setup_system_chroot_not_installed, distro.label, distro.downloadMb)
                    else -> stringResource(R.string.setup_system_not_installed, distro.label, distro.downloadMb)
                },
            ) {
                if (chroot && status.chrootRootfs == null) {
                    FilledTonalButton(onClick = onRefresh, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.setup_ask_root_again))
                    }
                } else if (!installed) {
                    InstallControls(install, if (chroot) status.su != null else status.prootBinary, onInstall, onCancelInstall)
                } else if (chroot) {
                    RemoveLinux(removingLinux, onRemoveLinux)
                }
            }
        }
        if (mode != BackendMode.DROIDSPACES) item {
            val chroot = mode == BackendMode.CHROOT
            val installed = if (chroot) status.chrootRootfs == true else status.prootRootfs
            BackupItem(chroot, installed, install.running, backup, onBackup, onRestore)
        }
        item {
            SetupItem(
                state = if (status.su != null) ItemState.Done else ItemState.Warn,
                title = stringResource(R.string.setup_root_title),
                body = if (status.su != null) stringResource(R.string.setup_root_found, status.su)
                else stringResource(R.string.setup_root_not_found),
            )
        }
        if (status.phantomProcessLimit) {
            item {
                PhantomProcessItem(rooted = status.su != null, onLift = onLiftPhantomLimit)
            }
        }
        item {
            SetupItem(
                state = if (diagnosticsEnabled) ItemState.Done else ItemState.Warn,
                title = stringResource(R.string.setup_help_title),
                body = if (diagnosticsEnabled) {
                    stringResource(R.string.setup_help_body_on)
                } else {
                    stringResource(R.string.setup_help_body_off)
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.setup_keep_output),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = diagnosticsEnabled, onCheckedChange = onDiagnostics)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(onClick = onCopyDiagnostics) { Text(stringResource(R.string.setup_copy_diagnostics)) }
                        TextButton(onClick = onShowIntro) { Text(stringResource(R.string.setup_show_intro)) }
                    }
                    Text(
                        stringResource(R.string.setup_diagnostics_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                FilledTonalButton(onClick = onRefresh, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.setup_check_again))
                }
            }
        }
    }
}

/**
 * The Linux system as one file to keep (#19): saved wherever Android's picker reaches, and put
 * back after a reinstall or a reset without downloading Debian and the apps again.
 */
@Composable
private fun BackupItem(
    chroot: Boolean,
    installed: Boolean,
    installing: Boolean,
    progress: com.daryan.tessera.LauncherViewModel.BackupProgress?,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    var confirmRestore by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    SetupItem(
        state = ItemState.Done.takeIf { installed } ?: ItemState.Todo,
        title = stringResource(R.string.setup_backup_title),
        body = when {
            progress != null -> stringResource(
                if (progress.restoring) R.string.setup_backup_restoring_progress else R.string.setup_backup_backing_progress,
                android.text.format.Formatter.formatShortFileSize(context, progress.bytes),
            )
            chroot -> stringResource(R.string.setup_backup_body_chroot)
            else -> stringResource(R.string.setup_backup_body_proot)
        },
    ) {
        if (progress != null) {
            LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                FilledTonalButton(onClick = onBackup, enabled = installed && !installing) { Text(stringResource(R.string.setup_backup_create)) }
                // Chroot's restore never replaces a system; PRoot's does, so it asks.
                TextButton(onClick = { if (installed && !chroot) confirmRestore = true else onRestore() }, enabled = !installing && !(chroot && installed)) {
                    Text(stringResource(R.string.setup_backup_restore))
                }
            }
        }
    }
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text(stringResource(R.string.setup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.setup_restore_confirm_body)) },
            confirmButton = { TextButton(onClick = { confirmRestore = false; onRestore() }) { Text(stringResource(R.string.setup_restore_choose)) } },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/**
 * Deletes chroot mode's system, which uninstalling Tessera leaves behind: it's outside the app's
 * storage, where Android doesn't look. Says what goes, as there's no getting it back.
 */
@Composable
private fun RemoveLinux(removing: Boolean, onRemove: (restoreLimit: Boolean) -> Unit) {
    var asking by remember { mutableStateOf(false) }
    var restoreLimit by remember { mutableStateOf(false) }
    val danger = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
    TextButton(
        onClick = { asking = true },
        enabled = !removing,
        colors = danger,
        modifier = Modifier.padding(top = 4.dp),
    ) { Text(if (removing) stringResource(R.string.setup_remove_linux_removing) else stringResource(R.string.setup_remove_linux)) }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.setup_remove_linux_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.setup_remove_linux_body),
                )
                Text(
                    stringResource(R.string.setup_remove_linux_uninstall_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.setup_remove_linux_restore_limit),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Switch(checked = restoreLimit, onCheckedChange = { restoreLimit = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    asking = false
                    onRemove(restoreLimit)
                },
                colors = danger,
            ) { Text(stringResource(R.string.action_remove)) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.setup_remove_linux_keep)) } },
    )
}

/** What Setup can do with Droidspaces containers; the view model's. */
class DroidspacesActions(
    val select: (String) -> Unit,
    val start: () -> Unit,
    val stop: () -> Unit,
    val prepare: () -> Unit,
    /** Installs what Tessera's launch script needs (util-linux) in the running container. */
    val installTools: () -> Unit,
)

@Composable
private fun DroidspacesEngineItem(status: HostStatus) {
    val found = status.droidspacesBinary
    SetupItem(
        state = when {
            found != null -> ItemState.Done
            status.droidspacesContainers == null -> ItemState.Todo
            else -> ItemState.Warn
        },
        title = stringResource(R.string.setup_droidspaces_title),
        body = when {
            status.su == null -> stringResource(R.string.setup_droidspaces_needs_root)
            status.droidspacesContainers == null -> stringResource(R.string.setup_droidspaces_looking)
            found == null -> stringResource(R.string.setup_droidspaces_missing)
            else -> stringResource(
                R.string.setup_droidspaces_found,
                found,
                stringResource(R.string.setup_droidspaces_warning),
            )
        },
    )
}

@Composable
private fun DroidspacesContainerItem(status: HostStatus, actions: DroidspacesActions?, busy: String?) {
    var confirm by remember { mutableStateOf(false) }
    if (status.droidspacesBinary == null || actions == null) return
    val containers = status.droidspacesContainers.orEmpty()
    val picked = status.droidspacesSelected
    SetupItem(
        state = when {
            picked != null && picked.supported && picked.bridged && picked.running && picked.missingTools.isNullOrEmpty() -> ItemState.Done
            picked != null -> ItemState.Warn
            else -> ItemState.Todo
        },
        title = stringResource(R.string.setup_container_title),
        body = when {
            containers.isEmpty() -> stringResource(R.string.setup_container_no_containers)
            picked == null -> stringResource(R.string.setup_container_pick)
            !picked.supported -> stringResource(R.string.setup_container_unsupported, picked.name, picked.release?.label.orEmpty())
            !picked.bridged -> stringResource(R.string.setup_container_needs_setup, picked.name)
            !picked.running -> stringResource(R.string.setup_container_stopped, picked.name)
            !picked.missingTools.isNullOrEmpty() -> stringResource(R.string.setup_container_missing_tools, picked.name, picked.missingTools.joinToString())
            else -> stringResource(R.string.setup_container_running, picked.name)
        },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(8.dp))
            containers.forEach { c ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = busy == null) { actions.select(c.name) }
                        .padding(vertical = 4.dp),
                ) {
                    RadioButton(selected = c.name == status.droidspacesName, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            listOfNotNull(
                                c.release?.label,
                                if (c.running) stringResource(R.string.setup_container_state_running) else stringResource(R.string.setup_container_state_stopped),
                                if (!c.supported) stringResource(R.string.setup_container_state_not_supported) else if (c.bridged) stringResource(R.string.setup_container_state_set_up) else stringResource(R.string.setup_container_state_needs_setup),
                                c.config.netMode,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (busy != null) {
                Spacer(Modifier.height(8.dp))
                Text("$busy…", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (picked != null) {
                Spacer(Modifier.height(8.dp))
                when {
                    // Nothing to set up in a system Tessera can't install into.
                    !picked.supported -> {}
                    !picked.bridged -> Button(onClick = { confirm = true }) { Text(stringResource(R.string.setup_container_prepare_for_tessera)) }
                    !picked.running -> Button(onClick = actions.start) { Text(stringResource(R.string.setup_container_start)) }
                    !picked.missingTools.isNullOrEmpty() -> FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = actions.installTools) { Text(stringResource(R.string.setup_container_install_tools)) }
                        TextButton(onClick = actions.stop) { Text(stringResource(R.string.action_stop)) }
                    }
                    else -> FilledTonalButton(onClick = actions.stop) { Text(stringResource(R.string.action_stop)) }
                }
                val hints = listOfNotNull(
                    R.string.setup_container_hint_storage.takeIf { !picked.config.androidStorage },
                    R.string.setup_container_hint_network.takeIf { picked.config.netMode == "none" },
                    R.string.setup_container_hint_apt.takeIf { picked.release == null },
                )
                hints.forEach {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (confirm && picked != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.setup_container_confirm_title, picked.name)) },
            text = {
                Text(
                    stringResource(
                        R.string.setup_container_confirm_body,
                        if (picked.running) stringResource(R.string.setup_container_confirm_restart_sentence) else "",
                        stringResource(R.string.setup_droidspaces_warning),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { confirm = false; actions.prepare() }) { Text(stringResource(if (picked.running) R.string.setup_container_prepare_and_restart else R.string.setup_container_prepare)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun SetupItem(
    state: ItemState,
    title: String,
    body: String,
    extra: @Composable (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp)) {
            val (shape, bg, fg) = when (state) {
                ItemState.Done -> Triple(MaterialShapes.Cookie9Sided, c.tertiaryContainer, c.onTertiaryContainer)
                ItemState.Warn -> Triple(MaterialShapes.Sunny, c.secondaryContainer, c.onSecondaryContainer)
                ItemState.Todo -> Triple(MaterialShapes.Circle, c.surfaceContainerHighest, c.onSurfaceVariant)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).clip(shape.toShape()).background(bg),
            ) {
                when (state) {
                    ItemState.Done -> Icon(Icons.Rounded.Check, null, tint = fg)
                    ItemState.Warn -> Icon(Icons.Rounded.Warning, null, Modifier.size(20.dp), tint = fg)
                    ItemState.Todo -> Box(Modifier.size(10.dp).clip(MaterialShapes.Circle.toShape()).background(fg))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                extra?.invoke()
            }
        }
    }
}

@Composable
private fun InstallControls(
    install: InstallState,
    canInstall: Boolean,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
) {
    Spacer(Modifier.height(12.dp))
    if (install.running) {
        val label = when (install) {
            InstallState.Resolving -> stringResource(R.string.setup_install_finding_image)
            is InstallState.Downloading ->
                stringResource(R.string.setup_install_downloading, install.done / 1_000_000, install.total / 1_000_000)
            InstallState.Extracting -> stringResource(R.string.setup_install_unpacking)
            InstallState.Configuring -> stringResource(R.string.setup_install_setting_up)
            else -> ""
        }
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        if (install is InstallState.Downloading && install.total > 0) {
            val progress by animateFloatAsState(
                install.done.toFloat() / install.total, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "dl",
            )
            LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        } else {
            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
    } else {
        Button(onClick = onInstall, enabled = canInstall) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (install is InstallState.Failed) stringResource(R.string.setup_install_try_again) else stringResource(R.string.action_install))
        }
    }
}

@Composable
private fun PhantomProcessItem(rooted: Boolean, onLift: () -> Unit) {
    val context = LocalContext.current
    val clipLabel = stringResource(R.string.setup_phantom_clip_label)
    val command = "adb shell \"" + PhantomLimit.COMMANDS.joinToString("; ") + "\""
    SetupItem(
        state = ItemState.Warn,
        title = stringResource(R.string.setup_phantom_title),
        body = if (rooted) stringResource(R.string.setup_phantom_body_root)
        else stringResource(R.string.setup_phantom_body_no_root),
    ) {
        if (rooted) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onLift) { Text(stringResource(R.string.setup_phantom_lift)) }
            return@SetupItem
        }
        Spacer(Modifier.height(10.dp))
        Text(
            command,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(12.dp),
        )
        TextButton(onClick = {
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText(clipLabel, command))
        }) { Text(stringResource(R.string.setup_phantom_copy_command)) }
    }
}
