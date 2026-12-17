// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.daryan.tessera.ui
import com.daryan.tessera.zh

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daryan.tessera.store.JobState
import com.daryan.tessera.store.QueueAction
import com.daryan.tessera.store.QueueJob

/**
 * Every install and removal: the one running, those waiting their turn, and what's finished,
 * each with apt's full output a tap away. Installs live here rather than in Sessions.
 */
@Composable
fun InstallsScreen(
    jobs: List<QueueJob>,
    onCancel: (Int) -> Unit,
    onRetry: (Int) -> Unit,
    onClearFinished: () -> Unit,
    /** To the Files tab, to install a .deb, a .flatpak or an AppImage that was downloaded. */
    onInstallFile: () -> Unit = {},
    /** Updates for what's installed (#52); none of it shown while [updates] is null, as when Linux isn't ready. */
    updates: com.daryan.tessera.AppUpdates? = null,
    /** Whether Flathub is set up, so its apps can be checked; without it, only Linux's own updates. */
    flathub: Boolean = false,
    /** The name an installed Flathub app has in the launcher, by its Flatpak id. */
    appName: (String) -> String = { it },
    onCheckUpdates: (force: Boolean) -> Unit = {},
    onUpdateFlathub: () -> Unit = {},
    onUpgradeLinux: () -> Unit = {},
    onClose: () -> Unit,
) {
    val back = rememberBackSwipe(onBack = onClose)
    var logFor by remember { mutableStateOf<Int?>(null) }
    val running = jobs.filter { it.state is JobState.Running }
    val waiting = jobs.filter { it.state == JobState.Queued }
    val finished = jobs.filter { !it.active }.sortedByDescending { it.finishedAt ?: it.queuedAt }
    // Asks Flathub on the way in, when the last answer is old.
    LaunchedEffect(updates != null, flathub) { if (updates != null && flathub) onCheckUpdates(false) }
    val updating = jobs.any { it.active && (com.daryan.tessera.FLATHUB_UPDATE in it.packages || com.daryan.tessera.LINUX_UPGRADE in it.packages) }

    Scaffold(
        modifier = Modifier.backSwipePage(back),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(zh("Installs")) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, zh("Back")) } },
                actions = {
                    if (finished.isNotEmpty()) TextButton(onClick = onClearFinished) { Text(zh("Clear finished")) }
                    TextButton(onClick = onInstallFile) { Text(zh("Install a file")) }
                },
            )
        },
    ) { padding ->
        if (jobs.isEmpty() && updates == null) {
            EmptyState(
                title = zh("No installs"),
                body = zh("Apps you install or remove wait here, one after another, and stay listed until you clear them. ") +
                    zh("Install a file (top right) takes you to your downloads, for a .deb, a .flatpak or an AppImage."),
                padding = padding,
            )
            return@Scaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (updates != null) item(key = "updates") {
                UpdatesCard(updates, flathub, appName, updating, onCheckUpdates, onUpdateFlathub, onUpgradeLinux, Modifier.animateItem())
            }
            if (jobs.isEmpty()) item(key = "empty") {
                Text(
                    zh("Apps you install or remove wait here, one after another, and stay listed until you clear them. ") +
                        zh("Install a file (top right) takes you to your downloads, for a .deb, a .flatpak or an AppImage."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
            section(zh("Now"), running, onCancel, onRetry) { logFor = it }
            section(zh("Waiting"), waiting, onCancel, onRetry) { logFor = it }
            section(zh("Finished"), finished, onCancel, onRetry) { logFor = it }
        }
    }

    jobs.firstOrNull { it.id == logFor }?.let { job -> JobLogSheet(job, onDismiss = { logFor = null }) }
}

/**
 * What's out of date: the Flathub apps with newer builds, and a way to update them all; and the
 * Linux system's own packages, which only apt can say, so that's a button to run it (#52).
 */
@Composable
private fun UpdatesCard(
    updates: com.daryan.tessera.AppUpdates,
    flathub: Boolean,
    appName: (String) -> String,
    updating: Boolean,
    onCheck: (force: Boolean) -> Unit,
    onUpdateFlathub: () -> Unit,
    onUpgradeLinux: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val waiting = flathub && updates.flathub.isNotEmpty()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (waiting) colors.primaryContainer else colors.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(zh("Updates"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            val names = updates.flathub.map(appName)
            Text(
                when {
                    !flathub -> zh("Linux's own programs are updated with apt, which says what it changed when it's done.")
                    updates.checking -> zh("Asking Flathub…")
                    waiting -> "Flathub 上有新版本：${names.take(4).joinToString(", ")}" +
                        (if (names.size > 4) " 以及另外 ${names.size - 4} 个" else "")
                    updates.failed -> zh("Couldn't reach Flathub. Check again when you're online.")
                    updates.checkedAt == 0L -> zh("Flathub apps are checked for newer versions when you come here.")
                    else -> zh("Flathub apps are up to date, as of ") +
                        DateUtils.getRelativeTimeSpanString(updates.checkedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS) + "."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (waiting) colors.onPrimaryContainer else colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (waiting) FilledTonalButton(onClick = onUpdateFlathub, enabled = !updating) { Text(zh("Update all")) }
                if (flathub) TextButton(onClick = { onCheck(true) }, enabled = !updates.checking && !updating) { Text(zh("Check now")) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onUpgradeLinux, enabled = !updating) { Text(zh("Update Linux")) }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    jobs: List<QueueJob>,
    onCancel: (Int) -> Unit,
    onRetry: (Int) -> Unit,
    onOpen: (Int) -> Unit,
) {
    if (jobs.isEmpty()) return
    item(key = "header-$title") {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp).animateItem(),
        )
    }
    items(jobs, key = { it.id }) { job -> JobCard(job, onCancel, onRetry, onOpen, Modifier.animateItem()) }
}

@Composable
private fun JobCard(job: QueueJob, onCancel: (Int) -> Unit, onRetry: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier) {
    val failed = job.state is JobState.Failed
    Surface(
        onClick = { onOpen(job.id) },
        shape = MaterialTheme.shapes.large,
        color = if (failed) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JobIcon(job, 44)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (job.action == QueueAction.INSTALL) job.title else "移除 ${job.title}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        job.statusText(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    job.active -> IconButton(onClick = { onCancel(job.id) }) { Icon(Icons.Rounded.Close, zh("Cancel")) }
                    failed -> IconButton(onClick = { onRetry(job.id) }) { Icon(Icons.Rounded.Refresh, zh("Retry")) }
                    else -> Icon(Icons.Rounded.Check, null, Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (job.active) {
                Spacer(Modifier.height(8.dp))
                JobProgress(job)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                buildString {
                    append(job.packages.joinToString(", "))
                    job.finishedAt?.let { append(" · ").append(DateUtils.getRelativeTimeSpanString(it)) }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** apt's output for one job: selectable, with Copy. */
@Composable
private fun JobLogSheet(job: QueueJob, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = job.log.trim().ifEmpty { if (job.state == JobState.Queued) zh("Not started yet.") else zh("No output yet.") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(job.title, style = MaterialTheme.typography.headlineSmall)
                    Text(job.statusText(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(onClick = {
                    context.getSystemService(android.content.ClipboardManager::class.java)
                        .setPrimaryClip(android.content.ClipData.newPlainText("${job.title} 日志", "${job.title}: ${job.statusText()}\n$text"))
                }) { Text(zh("Copy")) }
            }
            if (job.state is JobState.Failed) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(zh("The last lines usually say why."), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(12.dp))
            val scroll = rememberScrollState(Int.MAX_VALUE)
            // While it runs, follow the output like a terminal does.
            LaunchedEffect(text) { if (job.active) scroll.animateScrollTo(scroll.maxValue) }
            SelectionContainer {
                Text(
                    text,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .verticalScroll(scroll)
                        .padding(12.dp),
                )
            }
        }
    }
}
