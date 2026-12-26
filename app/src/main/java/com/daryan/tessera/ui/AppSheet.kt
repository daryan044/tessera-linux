@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui

import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.daryan.tessera.CustomTab
import com.daryan.tessera.R
import com.daryan.tessera.container.Capability
import com.daryan.tessera.container.ContainerBackend
import com.daryan.tessera.container.Enforcement
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.container.Permissions

/** A quiet line under the app's name about its update. */
@Composable
private fun UpdateNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppSheet(
    app: PermissionManifest,
    backend: ContainerBackend,
    blocker: String?,
    /** False when the app's packages need installing first; null when unknown. */
    installed: Boolean?,
    customTabs: List<CustomTab>,
    onToggleTab: (String) -> Unit,
    onLaunch: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    /** Whether the user changed this app's permissions. */
    permissionsChanged: Boolean,
    onPermissions: (Permissions) -> List<String>,
    onResetPermissions: () -> Unit,
    /** This app's GPU acceleration; null when it can't have any (no window, or no Adreno GPU). */
    gpu: Boolean?,
    onGpu: (Boolean) -> Unit,
    /** What only this kind of app has to say, under its launch button (a desktop's way of working). */
    extras: (@Composable ColumnScope.() -> Unit)? = null,
    /** Whether Flathub has a newer version of this app; null while it's being asked, or for other apps. */
    updateAvailable: Boolean? = false,
    /** Its update is in the install queue. */
    updating: Boolean = false,
    onUpdate: () -> Unit = {},
) {
    // Follows the finger: opens to the Permissions heading, drags up for the rest, down to close.
    DraggableSheet(onDismissRequest = onDismiss) { peek ->
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (container, onContainer) = appColors(app)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(72.dp).clip(appShape(app)).background(container),
                ) {
                    AppGlyph(app, 32.dp, onContainer)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(app.name, style = MaterialTheme.typography.headlineSmall)
                    if (app.description.isNotEmpty()) {
                        Text(
                            app.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when {
                        updating -> UpdateNote(stringResource(R.string.appsheet_updating))
                        updateAvailable == null -> UpdateNote(stringResource(R.string.appsheet_checking_updates))
                        updateAvailable && installed != false -> FilledTonalButton(
                            onClick = onUpdate,
                            enabled = blocker == null,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier.padding(top = 8.dp).height(36.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.appsheet_update_available))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            val needsInstall = installed == false
            Button(
                onClick = if (needsInstall) onInstall else onLaunch,
                enabled = blocker == null,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                if (blocker == null) {
                    Icon(if (needsInstall) Icons.Rounded.Add else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    blocker ?: if (needsInstall) stringResource(R.string.appsheet_install_app, app.name)
                    else stringResource(R.string.appsheet_open_app, app.name),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            if (needsInstall && blocker == null) {
                Text(
                    if (app.flatpak != null) stringResource(R.string.appsheet_install_flatpak, app.flatpak.app)
                    else stringResource(R.string.appsheet_install_packages, app.packages.joinToString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (extras != null) {
                Spacer(Modifier.height(16.dp))
                extras()
            }
            if (gpu != null) {
                Spacer(Modifier.height(16.dp))
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.appsheet_gpu_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (gpu) stringResource(R.string.appsheet_gpu_on)
                                else stringResource(R.string.appsheet_gpu_off),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = gpu, onCheckedChange = onGpu)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Column(peek) {
                Text(stringResource(R.string.appsheet_permissions), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.appsheet_permissions_summary, backend.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            PermissionEditor(app, backend, permissionsChanged, onPermissions, onResetPermissions)

            if (customTabs.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.appsheet_show_in_tabs), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    customTabs.forEach { tab ->
                        val on = app.id in tab.appIds
                        FilterChip(
                            selected = on,
                            onClick = { onToggleTab(tab.name) },
                            label = { Text(tab.name) },
                            leadingIcon = if (on) {
                                { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }
                            } else null,
                        )
                    }
                }
            }

        }
    }
}

@Composable
internal fun EnforcementPill(e: Enforcement) {
    val c = MaterialTheme.colorScheme
    val (label, bg: Color, fg: Color) = when (e) {
        Enforcement.ENFORCED -> Triple(stringResource(R.string.appsheet_enforced), c.tertiaryContainer, c.onTertiaryContainer)
        Enforcement.ADVISORY -> Triple(stringResource(R.string.appsheet_best_effort), c.secondaryContainer, c.onSecondaryContainer)
        Enforcement.UNAVAILABLE -> Triple(stringResource(R.string.appsheet_not_enforced), c.errorContainer, c.onErrorContainer)
    }
    Surface(shape = CircleShape, color = bg, contentColor = fg) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

/** A desktop's part of its sheet: how its windows and apps work, before its permissions. */
@Composable
fun DesktopSheetNotes(running: Boolean) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                stringResource(if (running) R.string.appsheet_desktop_running_title else R.string.appsheet_desktop_movable_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                stringResource(if (running) R.string.appsheet_desktop_running_body else R.string.appsheet_desktop_movable_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
