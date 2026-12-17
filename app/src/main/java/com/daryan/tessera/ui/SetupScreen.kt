@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui
import com.daryan.tessera.zh

import com.daryan.tessera.container.PhantomLimit
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.daryan.tessera.BackendMode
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
            Text(zh("Container engine"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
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
                    Text(zh("Checking your device"), style = MaterialTheme.typography.bodyLarge)
                }
            }
            return@LazyColumn
        }

        item {
            SetupItem(
                state = if (status.prootBinary) ItemState.Done else ItemState.Todo,
                title = zh("PRoot engine"),
                body = if (status.prootBinary) zh("Bundled and ready.")
                else zh("This build doesn't include libproot.so yet. See docs/native-binaries.md."),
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
                title = if (chroot) zh("Linux system (chroot)") else zh("Linux system"),
                body = when {
                    installed && chroot -> "${distro.label} 已就位：/data/local/linux/debian。"
                    installed -> "${distro.label} 已安装。"
                    // A reinstalled Tessera is a new app to Magisk, and a frozen Magisk app (HyperOS
                    // freezes it in the background) shows no prompt: the request just times out.
                    // KernelSU and its forks never prompt: an app not in their list is refused.
                    chroot && status.chrootRootfs == null ->
                        zh("Root access wasn't granted, so /data/local/linux/debian couldn't be checked. ") +
                            zh("Magisk: allow Tessera when it asks; no prompt? Open Magisk first. ") +
                            zh("KernelSU, SukiSU or APatch: turn Tessera on in its Superuser list. Then ask again.")
                    install is InstallState.Failed -> "安装失败：${install.message}"
                    install.running -> "正在安装 ${distro.label}。你可以离开应用，它会继续进行。"
                    chroot -> "chroot 模式还没有 ${distro.label}。它会以 root 身份安装到 /data/local/linux/debian，约需下载 ${distro.downloadMb} MB。"
                    else -> "${distro.label} 尚未安装。约需下载 ${distro.downloadMb} MB。"
                },
            ) {
                if (chroot && status.chrootRootfs == null) {
                    FilledTonalButton(onClick = onRefresh, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(zh("Ask for root again"))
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
                title = zh("Root access (optional)"),
                body = if (status.su != null) "找到 ${status.su}。chroot 和 Droidspaces 模式可以用内核强制执行每个权限。"
                else zh("Not rooted. PRoot mode still works, but its permissions are best-effort."),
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
                title = zh("Help and diagnostics"),
                body = if (diagnosticsEnabled) {
                    zh("Tessera keeps notes on how it works, and what the last few apps printed as ") +
                        zh("they closed. The Claude Code shortcut reads both, so it can tell you why ") +
                        zh("an app won't start.")
                } else {
                    zh("Off. Nothing is kept, so anyone helping you has only what you can describe.")
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            zh("Keep what apps print"),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = diagnosticsEnabled, onCheckedChange = onDiagnostics)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onCopyDiagnostics) { Text(zh("Copy diagnostics")) }
                        TextButton(onClick = onShowIntro) { Text(zh("Show intro")) }
                    }
                    Text(
                        zh("Copy puts those notes and the recent logs on your clipboard, to paste ") +
                            zh("into any AI you like. It names your apps and folders, so read it ") +
                            zh("before sending it anywhere."),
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
                    Text(zh("Check again"))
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
        title = zh("Back up and restore"),
        body = when {
            progress != null -> (if (progress.restoring) zh("Restoring") else zh("Backing up")) +
                " · 已下载 ${android.text.format.Formatter.formatShortFileSize(context, progress.bytes)}。请保持 Tessera 打开。"
            chroot -> zh("Saves chroot mode's whole Linux system, apps and home folder included, as one file. ") +
                zh("Restoring needs the system removed first, and as much free space again as the backup.")
            else -> zh("Saves the whole Linux system, apps and home folder included, as one file to keep off the phone. ") +
                zh("Restore it after reinstalling Tessera, instead of downloading everything again.")
        },
    ) {
        if (progress != null) {
            LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                FilledTonalButton(onClick = onBackup, enabled = installed && !installing) { Text(zh("Back up")) }
                // Chroot's restore never replaces a system; PRoot's does, so it asks.
                TextButton(onClick = { if (installed && !chroot) confirmRestore = true else onRestore() }, enabled = !installing && !(chroot && installed)) {
                    Text(zh("Restore"))
                }
            }
        }
    }
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text(zh("Replace this Linux system?")) },
            text = { Text(zh("Restoring a backup deletes the Linux system that's installed now, its apps and everything in its home folder, and puts the backup's in its place. Files on the phone's own storage aren't touched.")) },
            confirmButton = { TextButton(onClick = { confirmRestore = false; onRestore() }) { Text(zh("Choose a backup")) } },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text(zh("Cancel")) } },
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
    ) { Text(if (removing) zh("Removing Linux…") else zh("Remove Linux")) }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(zh("Remove Linux from this phone?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    zh("This deletes /data/local/linux/debian: every Linux app installed in chroot mode, ") +
                        zh("their settings, and all files in the Linux home folder. It can't be undone. ") +
                        zh("Linux apps open in chroot mode will close. Your phone's own storage isn't touched."),
                )
                Text(
                    zh("To remove Tessera completely, uninstall it as usual afterwards."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        zh("Also put back Android's limit on background processes. Leave this off if another app, like Termux, needs it lifted."),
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
            ) { Text(zh("Remove")) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(zh("Keep it")) } },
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
        title = "Droidspaces",
        body = when {
            status.su == null -> zh("Droidspaces needs root, and none was found.")
            status.droidspacesContainers == null -> zh("Looking for Droidspaces.")
            found == null -> zh("Couldn't find Droidspaces. Install it (github.com/ravindu644/Droidspaces-OSS), ") +
                zh("make a Debian or Ubuntu container in it, then check again.")
            else -> "找到于 $found。\n\n$DROIDSPACES_WARNING"
        },
    )
}

/** Why Droidspaces mode is less safe than chroot; shown where the engine and its container are picked. */
internal val DROIDSPACES_WARNING =
    "Less secure than chroot mode. Everything else running in the container (its services, your logins " +
        "into it) can reach every app's windows and keystrokes, and apps see all of the container's devices. " +
        zh("Use chroot mode for apps you don't trust.")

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
        title = zh("Container"),
        body = when {
            containers.isEmpty() -> zh("Droidspaces has no containers yet. Make a Debian or Ubuntu one in the Droidspaces app, then check again.")
            picked == null -> zh("Pick the container Tessera runs apps in.")
            !picked.supported -> "${picked.name} 是 ${picked.release?.label}。Tessera 使用 apt 安装和运行应用，并" +
                zh("Debian's packages, so it can only use Debian and Ubuntu containers (and their derivatives) for now.")
            !picked.bridged -> "${picked.name} 需要先进行一次设置，Tessera 才能使用它。"
            !picked.running -> "${picked.name} 已停止。"
            !picked.missingTools.isNullOrEmpty() -> "${picked.name} 缺少 ${picked.missingTools.joinToString()}，而 Tessera " +
                zh("needs to start apps in their own namespaces and as their own user.")
            else -> "${picked.name} 正在运行。应用在其中打开，“应用”标签页会列出它拥有的应用。"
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
                                if (c.running) "running" else "stopped",
                                if (!c.supported) zh("not supported") else if (c.bridged) zh("set up") else zh("needs setup"),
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
                    !picked.bridged -> Button(onClick = { confirm = true }) { Text(zh("Set up for Tessera")) }
                    !picked.running -> Button(onClick = actions.start) { Text(zh("Start")) }
                    !picked.missingTools.isNullOrEmpty() -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = actions.installTools) { Text(zh("Install util-linux")) }
                        TextButton(onClick = actions.stop) { Text(zh("Stop")) }
                    }
                    else -> FilledTonalButton(onClick = actions.stop) { Text(zh("Stop")) }
                }
                val hints = listOfNotNull(
                    zh("Phone storage isn't in this container, so apps won't see Android folders. Turn on Android storage for it in Droidspaces.")
                        .takeIf { !picked.config.androidStorage },
                    zh("This container has no network, so apps in it won't either.").takeIf { picked.config.netMode == "none" },
                    zh("Tessera installs apps with apt: use a Debian or Ubuntu container.")
                        .takeIf { picked.release == null },
                )
                hints.forEach {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (confirm && picked != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("设置 ${picked.name}？") },
            text = {
                Text(
                    zh("Tessera adds two folders to this container's settings in Droidspaces, so it can start apps inside it; ") +
                        zh("a copy of the original settings is kept. ") +
                        (if (picked.running) zh("The container restarts now, which ends everything running in it. ") else "") +
                        zh("Tessera then installs graphics and app libraries in it with apt, and its GPU driver and theme files ") +
                        zh("in /opt/tessera-gpu and /opt/tessera-theme.\n\n") +
                        zh("Apps run as Tessera's own user, so the container's \"user\" account takes Tessera's uid and ") +
                        "/home/user is handed over to it. Best on a container made for Tessera, not one you work in.\n\n" +
                        DROIDSPACES_WARNING,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirm = false; actions.prepare() }) { Text(if (picked.running) zh("Set up and restart") else zh("Set up")) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(zh("Cancel")) } },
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
            InstallState.Resolving -> zh("Finding the image")
            is InstallState.Downloading ->
                "正在下载 ${install.done / 1_000_000} / ${install.total / 1_000_000} MB"
            InstallState.Extracting -> zh("Unpacking files")
            InstallState.Configuring -> zh("Setting up")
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
        TextButton(onClick = onCancel) { Text(zh("Cancel")) }
    } else {
        Button(onClick = onInstall, enabled = canInstall) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (install is InstallState.Failed) zh("Try again") else zh("Install"))
        }
    }
}

@Composable
private fun PhantomProcessItem(rooted: Boolean, onLift: () -> Unit) {
    val context = LocalContext.current
    val command = "adb shell \"" + PhantomLimit.COMMANDS.joinToString("; ") + "\""
    SetupItem(
        state = ItemState.Warn,
        title = zh("Background process limit"),
        body = if (rooted) zh("Android 12+ kills apps that run more than 32 processes, which a busy Linux system does. With root, this can be lifted here.")
        else zh("Android 12+ kills apps that run more than 32 processes, which a busy Linux system does. Run this once from a computer:"),
    ) {
        if (rooted) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onLift) { Text(zh("Lift it")) }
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
                .setPrimaryClip(ClipData.newPlainText(zh("adb command"), command))
        }) { Text(zh("Copy command")) }
    }
}
