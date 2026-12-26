// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.daryan.tessera.R
import com.daryan.tessera.container.GpuDriver
import com.daryan.tessera.container.GpuFix

@StringRes
private fun GpuFix.title(): Int = when (this) {
    GpuFix.NO_COMPRESSION -> R.string.gfx_fix_black_blocks_title
    GpuFix.DIRECT_RENDERING -> R.string.gfx_fix_missing_parts_title
    GpuFix.SYNC_DRAWS -> R.string.gfx_fix_flicker_title
}

@StringRes
private fun GpuFix.detail(): Int = when (this) {
    GpuFix.NO_COMPRESSION -> R.string.gfx_fix_black_blocks_detail
    GpuFix.DIRECT_RENDERING -> R.string.gfx_fix_missing_parts_detail
    GpuFix.SYNC_DRAWS -> R.string.gfx_fix_flicker_detail
}

/**
 * A windowed app's look and graphics settings, from its long-press menu: whether it takes the
 * phone's theme, GPU acceleration, and workarounds for the driver's drawing bugs. They apply
 * from the app's next launch.
 */
@Composable
fun GraphicsFixesDialog(
    appName: String,
    /** Whether the app is themed; null when theming is off for every app. */
    themed: Boolean?,
    onThemed: (Boolean) -> Unit,
    /** Null when the phone or build has no GPU driver. */
    gpu: Boolean?,
    onGpu: (Boolean) -> Unit,
    fixes: Set<GpuFix>,
    onFix: (GpuFix, Boolean) -> Unit,
    /** Whether the app runs with a compositor; null where there's none to run (a desktop has its own). */
    compositing: Boolean? = null,
    onCompositing: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gfx_title, appName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (themed != null) {
                    FixLine(stringResource(R.string.gfx_phone_theme), stringResource(R.string.gfx_phone_theme_detail), themed, enabled = true, onThemed)
                }
                if (themed != null && gpu != null) HorizontalDivider()
                if (gpu != null) {
                    FixLine(stringResource(R.string.gfx_gpu_acceleration), stringResource(R.string.gfx_gpu_off_detail), gpu, enabled = true, onGpu)
                    HorizontalDivider()
                    val mali = remember { GpuDriver.onMali() }
                    GpuFix.entries.filter { !mali || it.onMali }.forEach { fix ->
                        FixLine(stringResource(fix.title()), stringResource(fix.detail()), fix in fixes, enabled = gpu) { onFix(fix, it) }
                    }
                }
                if (compositing != null) {
                    if (themed != null || gpu != null) HorizontalDivider()
                    FixLine(
                        stringResource(R.string.gfx_compositing),
                        stringResource(R.string.gfx_compositing_detail),
                        compositing, enabled = true, onCompositing,
                    )
                }
                Text(
                    stringResource(R.string.gfx_changes_next_launch),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
}

@Composable
private fun FixLine(title: String, detail: String, checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    val alpha = if (enabled) 1f else 0.38f
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
        }
        Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled)
    }
}
