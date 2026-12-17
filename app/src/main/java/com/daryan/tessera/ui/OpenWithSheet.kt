// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.daryan.tessera.ui
import com.daryan.tessera.zh

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.files.DebInfo
import com.daryan.tessera.files.FileBrowser
import com.daryan.tessera.files.FileEntry
import com.daryan.tessera.files.OpenOptions
import com.daryan.tessera.files.SharedIn
import com.daryan.tessera.store.DesktopEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A Linux app that opens a file: its launcher entry when it has one, for the icon. */
data class LinuxOpener(val desktopFile: String, val entry: DesktopEntry, val app: PermissionManifest?)

/** Flatpak's name for this phone's processor. */
private fun flatpakArch(): String = when (Build.SUPPORTED_ABIS.firstOrNull()) {
    "arm64-v8a" -> "aarch64"
    "armeabi-v7a" -> "arm"
    "x86" -> "i386"
    else -> "x86_64"
}

/** A file that installs an app: what it is, and the button that does it (null: why it can't, in [note]). */
@Composable
private fun InstallCard(title: String, detail: String, button: String, note: String, onInstall: (() -> Unit)?) {
    Spacer(Modifier.height(16.dp))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall)
            if (onInstall != null) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text(button)
                }
            }
            Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/**
 * Tapping a file: what it is, then the ways to open it. Quick actions first (edit as text,
 * extract, install a .deb), then the Linux apps for its type, then Android's.
 */
@Composable
fun OpenWithSheet(
    b: FileBrowser,
    entry: FileEntry,
    /** Finds the launcher entry for a Linux handler, for its icon and permissions. */
    launcherApp: (String, DesktopEntry) -> PermissionManifest?,
    /** Every installed app, for opening it with one its type doesn't name. */
    allApps: () -> List<PermissionManifest>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onExtract: () -> Unit,
    onInstallDeb: (DebInfo) -> Unit,
    onInstallFlatpak: (com.daryan.tessera.files.FlatpakBundleInfo) -> Unit,
    onInstallAppImage: () -> Unit,
    onOpenLinux: (LinuxOpener) -> Unit,
    onOpenApp: (PermissionManifest) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var options by remember(entry.path) { mutableStateOf<OpenOptions?>(null) }
    LaunchedEffect(entry.path) { options = b.options(entry) }
    val mime = options?.mimes?.firstOrNull() ?: b.androidMime(entry)
    var android by remember(entry.path) { mutableStateOf<List<AndroidOpener>?>(null) }
    LaunchedEffect(entry.path, mime) { android = androidOpeners(context, mime) }
    var busy by remember { mutableStateOf(false) }

    // Copies the file out, then hands it to [component] (or Android's chooser when null).
    val openInAndroid: (ComponentName?) -> Unit = { component ->
        if (!busy) {
            busy = true
            scope.launch {
                runCatching { b.exportFile(entry) }
                    .onSuccess { file ->
                        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime ?: "*/*")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        try {
                            if (component != null) context.startActivity(intent.setComponent(component))
                            else context.startActivity(chooserWithoutTessera(context, intent, "选择打开 ${entry.name} 的方式"))
                            onDismiss()
                        } catch (_: ActivityNotFoundException) {
                            onMessage(zh("That app can't open it"))
                        } catch (e: SecurityException) {
                            onMessage(zh("That app can't open it"))
                        }
                    }
                    .onFailure { onMessage(it.message ?: "无法打开 ${entry.name}") }
                busy = false
            }
        }
    }

    val motion = MaterialTheme.motionScheme
    DraggableSheet(onDismissRequest = onDismiss) { peek ->
        // Grows smoothly as the Linux and Android lists arrive, rather than jumping.
        Column(Modifier.animateContentSize(motion.defaultSpatialSpec()).padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            // The file itself.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(Formatter.formatShortFileSize(context, entry.size), options?.mimes?.firstOrNull()).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (busy) LoadingIndicator(Modifier.size(36.dp))
            }

            val o = options
            if (o == null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                Spacer(peek)
                return@Column
            }

            o.deb?.let { deb ->
                Spacer(Modifier.height(16.dp))
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("${deb.pkg} ${deb.version}", style = MaterialTheme.typography.titleSmall)
                        if (deb.summary.isNotEmpty()) Text(deb.summary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { onInstallDeb(deb) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text(zh("Install package"))
                        }
                        Text(
                            zh("apt installs it with whatever it needs, in the background; follow it under Installs."),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            o.flatpak?.let { bundle ->
                val here = bundle.arch == flatpakArch()
                InstallCard(
                    title = bundle.id,
                    detail = "Flatpak 应用（${bundle.arch}，${bundle.branch}）",
                    button = zh("Install app"),
                    note = if (here) zh("flatpak installs it, with its runtime from Flathub, in the background; follow it under Installs. It then opens from Tessera's apps.")
                    else "此文件适用于 ${bundle.arch} 处理器；本手机需要 ${flatpakArch()} 版本。",
                    onInstall = if (here) ({ onInstallFlatpak(bundle) }) else null,
                )
            }
            if (entry.extension == "flatpak" && o.flatpak == null) {
                Text(
                    zh("This .flatpak file doesn't name an app, so it can't be installed."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            o.appImage?.let { image ->
                val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
                // A 64-bit ARM phone runs 32-bit ARM programs only where its ABIs say so.
                val runs = image.abi != null && image.abi in Build.SUPPORTED_ABIS
                InstallCard(
                    title = com.daryan.tessera.container.AppImages.title(entry.name),
                    detail = zh("An AppImage"),
                    button = zh("Add to my apps"),
                    note = when {
                        runs -> zh("Tessera unpacks it into Linux once, in the background (follow it under Installs), and adds it to your apps with its own icon. The file isn't needed afterwards.")
                        image.abi == null -> zh("This file isn't a program, so it can't be an AppImage that runs.")
                        else -> "此 AppImage 适用于 ${com.daryan.tessera.container.AppImages.machineName(image.abi)} 处理器。" +
                            "请寻找它的 ${com.daryan.tessera.container.AppImages.machineName(abi)} 版本下载。"
                    },
                    onInstall = if (runs) onInstallAppImage else null,
                )
            }
            if (entry.extension == "deb" && o.deb == null) {
                Text(
                    zh("This .deb couldn't be read, so it can't be installed."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            if (o.text || o.archive) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (o.text) FilledTonalButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(zh("Edit as text"))
                    }
                    if (o.archive) FilledTonalButton(onClick = onExtract) {
                        Icon(LauncherIcons.Archive, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(zh("Extract here"))
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Heading(zh("Open in Linux"), LauncherIcons.Terminal)
            val linux = remember(o) { o.linux.map { (file, e) -> LinuxOpener(file, e, launcherApp(file, e)) } }
            if (linux.isEmpty()) {
                Note(
                    if (o.mimes.isEmpty()) zh("Linux can't tell what kind of file this is.")
                    else "这里没有能打开 ${o.mimes.first()} 的 Linux 应用。相关应用在商店中。",
                )
            } else {
                AppTiles(linux.map { l ->
                    Tile(l.entry.name.orEmpty(), { l.app?.let { AppGlyph(it, 28.dp, MaterialTheme.colorScheme.onSecondaryContainer) } ?: Icon(LauncherIcons.Terminal, null) }) {
                        onOpenLinux(l)
                    }
                })
            }
            Spacer(Modifier.height(8.dp))
            AllApps(allApps, onOpenApp)

            Spacer(Modifier.height(24.dp))
            Heading(zh("Open in Android"), LauncherIcons.Phone)
            val list = android
            when {
                list == null -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(32.dp)) }
                list.isEmpty() -> Note("没有 Android 应用表示可以打开 ${mime ?: "这类文件"}。试试其他应用：")
                else -> AppTiles(list.map { a ->
                    Tile(a.label, { Image(a.icon, null, Modifier.size(36.dp)) }) { openInAndroid(a.component) }
                })
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { openInAndroid(null) }.padding(vertical = 12.dp, horizontal = 4.dp),
            ) {
                Icon(Icons.Rounded.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text(zh("Another Android app…"), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(peek)
        }
    }
}

/** What another app shared, ready to open: what to call it, what to run an app with, and which apps can. */
class SharedReady(val title: String, val args: List<String>, val openers: List<LinuxOpener>, val saved: Boolean)

/**
 * What another app sent through Android's "Open with" or "Share": it's brought into Linux, then
 * the Linux apps for it are offered. Nothing starts until one is picked, as anything can send these.
 */
@Composable
fun SharedInSheet(
    shared: SharedIn,
    prepare: suspend (SharedIn) -> SharedReady,
    /** Every installed app, for opening it with one its type doesn't name. */
    allApps: () -> List<PermissionManifest>,
    onDismiss: () -> Unit,
    onOpen: (LinuxOpener, List<String>) -> Unit,
    onOpenApp: (PermissionManifest, List<String>) -> Unit,
) {
    var ready by remember(shared) { mutableStateOf<SharedReady?>(null) }
    var problem by remember(shared) { mutableStateOf<String?>(null) }
    LaunchedEffect(shared) {
        runCatching { prepare(shared) }
            .onSuccess { ready = it }
            .onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                problem = it.message ?: zh("Couldn't bring that into Linux")
            }
    }
    DraggableSheet(onDismissRequest = onDismiss) { peek ->
        Column(Modifier.animateContentSize().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(zh("Open in Linux"), style = MaterialTheme.typography.titleLarge)
            val r = ready
            val failed = problem
            when {
                failed != null -> {
                    Spacer(Modifier.height(12.dp))
                    Note(failed)
                }
                r == null -> Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                else -> {
                    Text(
                        r.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                    if (r.openers.isEmpty()) {
                        Note(if (r.saved) zh("No Linux app here opens this. Apps for it are in the Store.") else zh("No Linux browser here opens links. You'll find one in the Store."))
                    } else {
                        AppTiles(r.openers.map { l ->
                            Tile(l.entry.name.orEmpty(), { l.app?.let { AppGlyph(it, 28.dp, MaterialTheme.colorScheme.onSecondaryContainer) } ?: Icon(LauncherIcons.Terminal, null) }) {
                                onOpen(l, r.args)
                            }
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    AllApps(allApps) { onOpenApp(it, r.args) }
                    if (r.saved) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            zh("A copy is in From-Android in your Linux home folder, and stays there."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(peek)
        }
    }
}

/** Every installed app, on request: what Linux says opens a type is only a suggestion. */
@Composable
private fun AllApps(apps: () -> List<PermissionManifest>, onOpen: (PermissionManifest) -> Unit) {
    var open by remember { mutableStateOf(false) }
    if (!open) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { open = true }.padding(vertical = 12.dp, horizontal = 4.dp),
        ) {
            Icon(Icons.Rounded.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(zh("All apps"), style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    val list = remember { apps() }
    if (list.isEmpty()) return Note(zh("No apps are installed yet. You'll find them in the Store."))
    Note(zh("Not every app can open everything; one that can't may open empty or show an error."))
    Spacer(Modifier.height(12.dp))
    AppTiles(list.map { app ->
        Tile(app.name, { AppGlyph(app, 28.dp, MaterialTheme.colorScheme.onSecondaryContainer) }) { onOpen(app) }
    })
}

@Composable
private fun Heading(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private class Tile(val label: String, val icon: @Composable () -> Unit, val onClick: () -> Unit)

/** Apps as icon tiles, four or so to a row, like Android's own share sheet. */
@Composable
private fun AppTiles(tiles: List<Tile>) {
    FlowRow(maxItemsInEachRow = 4, modifier = Modifier.fillMaxWidth()) {
        tiles.forEach { t ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = t.onClick)
                    .padding(vertical = 10.dp, horizontal = 4.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                ) { t.icon() }
                Spacer(Modifier.height(6.dp))
                Text(t.label, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        // Keeps a short last row's tiles the same width as the rest.
        repeat((4 - tiles.size % 4) % 4) { Spacer(Modifier.weight(1f)) }
    }
}

/** Android's chooser, for sending a file out of Linux: "Open in Linux" would only bring it back. */
internal fun chooserWithoutTessera(context: Context, intent: Intent, title: String): Intent =
    Intent.createChooser(intent, title).putExtra(
        Intent.EXTRA_EXCLUDE_COMPONENTS,
        arrayOf(ComponentName(context.packageName, com.daryan.tessera.MainActivity.OPEN_IN_LINUX)),
    )

private class AndroidOpener(val label: String, val icon: ImageBitmap, val component: ComponentName)

/** Android's apps for [mime], without Tessera itself. */
private suspend fun androidOpeners(context: Context, mime: String?): List<AndroidOpener> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val probe = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://${context.packageName}.files/transfer/x"), mime ?: "*/*")
    @Suppress("DEPRECATION")
    val found: List<ResolveInfo> = pm.queryIntentActivities(probe, 0)
    val size = (48 * context.resources.displayMetrics.density).toInt()
    found.filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName + "/" + it.activityInfo.name }
        .mapNotNull { r ->
            runCatching {
                AndroidOpener(
                    r.loadLabel(pm).toString(),
                    r.loadIcon(pm).toBitmap(size, size).asImageBitmap(),
                    ComponentName(r.activityInfo.packageName, r.activityInfo.name),
                )
            }.getOrNull()
        }
        .sortedBy { it.label.lowercase() }
}
