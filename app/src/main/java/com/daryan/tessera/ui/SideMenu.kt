// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.daryan.tessera.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.daryan.tessera.BackendMode
import com.daryan.tessera.R

/** What the side menu's header and badges show. */
data class MenuStatus(
    val mode: BackendMode,
    /** Why Linux can't run apps yet, or null when it can. */
    val blocker: String?,
    val running: Int,
    val activeInstalls: Int,
    /** A newer Tessera's version, when one is out. */
    val update: String? = null,
)

/** Everything the side menu can do; each closes the menu first. */
class MenuActions(
    val terminal: () -> Unit,
    val rootShell: () -> Unit,
    val installFile: () -> Unit,
    val installs: () -> Unit,
    val trackpad: () -> Unit,
    val copyDiagnostics: () -> Unit,
    val settings: () -> Unit,
    val about: () -> Unit,
    /** Opens the newer version's page; only shown with [MenuStatus.update]. */
    val update: () -> Unit,
)

/**
 * The hamburger menu, kept to what isn't a tap away already: how Linux is doing, a shell, the
 * things that have no tab of their own, and the way to Settings, where everything that is set
 * once lives (the engine is Setup's, the tabs are the dock's).
 */
@Composable
fun SideMenu(status: MenuStatus, actions: MenuActions) {
    ModalDrawerSheet {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Header(status)

            status.update?.let { version ->
                Item(
                    stringResource(R.string.sidemenu_update_title, version),
                    stringResource(R.string.sidemenu_update_detail),
                    LauncherIcons.History,
                    onClick = actions.update,
                )
            }

            Heading(stringResource(R.string.sidemenu_open))
            Item(stringResource(R.string.sidemenu_terminal), stringResource(R.string.sidemenu_terminal_detail), LauncherIcons.Terminal, enabled = status.blocker == null, onClick = actions.terminal)
            Item(stringResource(R.string.sidemenu_root_shell), stringResource(R.string.sidemenu_root_shell_detail), LauncherIcons.Shield, enabled = status.blocker == null, onClick = actions.rootShell)
            Item(stringResource(R.string.sidemenu_trackpad), stringResource(R.string.sidemenu_trackpad_detail), LauncherIcons.Mouse, onClick = actions.trackpad)

            Divider()
            Heading(stringResource(R.string.sidemenu_install))
            Item(stringResource(R.string.sidemenu_install_file), stringResource(R.string.sidemenu_install_file_detail), Icons.Rounded.Add, enabled = status.blocker == null, onClick = actions.installFile)
            Item(
                stringResource(R.string.sidemenu_installs),
                if (status.activeInstalls > 0) pluralStringResource(R.plurals.sidemenu_installs_active, status.activeInstalls, status.activeInstalls)
                else stringResource(R.string.sidemenu_installs_detail),
                LauncherIcons.History,
                badge = status.activeInstalls.takeIf { it > 0 },
                onClick = actions.installs,
            )

            Divider()
            Item(stringResource(R.string.sidemenu_settings), stringResource(R.string.sidemenu_settings_detail), Icons.Rounded.Settings, onClick = actions.settings)
            Item(stringResource(R.string.sidemenu_copy_diagnostics), stringResource(R.string.sidemenu_copy_diagnostics_detail), LauncherIcons.TextFile, onClick = actions.copyDiagnostics)
            Item(stringResource(R.string.sidemenu_about), stringResource(R.string.sidemenu_about_detail), Icons.Rounded.Info, onClick = actions.about)
        }
    }
}

/** The app's name over how Linux is doing right now. */
@Composable
private fun Header(status: MenuStatus) {
    val colors = MaterialTheme.colorScheme
    val ready = status.blocker == null
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = if (ready) colors.primaryContainer else colors.errorContainer,
        contentColor = if (ready) colors.onPrimaryContainer else colors.onErrorContainer,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Tessera", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(status.blocker ?: stringResource(R.string.sidemenu_linux_ready), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Fact(status.mode.label)
                Spacer(Modifier.width(16.dp))
                Fact(
                    if (status.running == 0) stringResource(R.string.sidemenu_nothing_running)
                    else pluralStringResource(R.plurals.sidemenu_running_count, status.running, status.running),
                )
            }
        }
    }
}

@Composable
private fun Fact(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))

@Composable
private fun Item(
    title: String,
    detail: String,
    icon: ImageVector,
    enabled: Boolean = true,
    badge: Int? = null,
    onClick: () -> Unit,
) {
    NavigationDrawerItem(
        label = {
            Column {
                Text(title, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        icon = { Icon(icon, null, Modifier.size(24.dp)) },
        badge = badge?.let { { Badge { Text("$it") } } },
        selected = false,
        onClick = { if (enabled) onClick() },
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}
