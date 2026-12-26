// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.daryan.tessera.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.daryan.tessera.BackendMode
import com.daryan.tessera.CustomTab
import com.daryan.tessera.R
import com.daryan.tessera.UpdateState
import com.daryan.tessera.X11Input
import com.daryan.tessera.container.Appearance
import com.daryan.tessera.container.ColorMode
import com.daryan.tessera.container.ConfigCatalog
import com.daryan.tessera.container.LinuxTheme
import com.daryan.tessera.container.ConfigFile
import com.daryan.tessera.container.HostStatus
import com.daryan.tessera.container.InstallState
import com.daryan.tessera.store.CatalogState

/**
 * Everything that is set once, in one place, from what people change most to what they rarely
 * touch: how Linux apps look, how they're shown and touched, Tessera's own screens, the store,
 * the Linux system's files, and Tessera itself. Each row hands off to its owner.
 */
@Composable
fun SettingsScreen(
    /** Why the system files can't be edited, or null when they can. */
    filesUnavailable: String?,
    onOpenFile: (ConfigFile) -> Unit,
    customTabs: List<CustomTab>,
    onAddTab: () -> Unit,
    onRemoveTab: (String) -> Unit,
    catalog: CatalogState,
    onRefreshCatalog: () -> Unit,
    /** Whether Flathub installs flush each file to storage as they write it. */
    flathubFsync: Boolean,
    onFlathubFsync: (Boolean) -> Unit,
    activeInstalls: Int,
    onOpenQueue: () -> Unit,
    onDisplaySettings: () -> Unit,
    /** Null when this phone or build can't use hardware graphics. */
    gpuEnabled: Boolean?,
    onGpuEnabled: (Boolean) -> Unit,
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    /** Imported Linux themes, and importing or removing one. */
    linuxThemes: List<LinuxTheme>,
    onImportTheme: () -> Unit,
    onDeleteTheme: (String) -> Unit,
    runningSessions: Int,
    onStopAll: () -> Unit,
    /** Whether web links Linux apps open go to Android's apps (#17). */
    androidLinks: Boolean,
    onAndroidLinks: (Boolean) -> Unit,
    /** Low power mode: Tessera's own screens without blur (#21). */
    lowPower: Boolean,
    onLowPower: (Boolean) -> Unit,
    /** What the update check found, this build's version, and the check's switch and button. */
    updates: UpdateState,
    currentVersion: String,
    onUpdateChecks: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenUpdate: () -> Unit,
    onIntro: () -> Unit,
    onAbout: () -> Unit,
    onClose: () -> Unit,
) {
    val back = rememberBackSwipe(onBack = onClose)
    val context = LocalContext.current
    Scaffold(
        modifier = Modifier.backSwipePage(back),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
            Group(stringResource(R.string.settings_group_look)) {
                Row(
                    LauncherIcons.Palette, stringResource(R.string.settings_match_theme),
                    if (appearance.enabled) stringResource(R.string.settings_match_theme_on)
                    else stringResource(R.string.settings_match_theme_off),
                    action = { androidx.compose.material3.Switch(checked = appearance.enabled, onCheckedChange = { onAppearance(appearance.copy(enabled = it)) }) },
                )
                if (appearance.enabled) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        ColorMode.entries.forEachIndexed { i, mode ->
                            SegmentedButton(
                                selected = appearance.colorMode == mode,
                                onClick = { onAppearance(appearance.copy(colorMode = mode)) },
                                shape = SegmentedButtonDefaults.itemShape(i, ColorMode.entries.size),
                                // One line whatever the width: with its check mark, a long label
                                // wrapped and pushed the row out of shape.
                            ) { Text(mode.label, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        }
                    }
                    ThemePicker(appearance, linuxThemes, onAppearance, onImportTheme, onDeleteTheme)
                    if (Build.VERSION.SDK_INT >= 31 && appearance.linuxTheme == null) {
                        Row(
                            LauncherIcons.Palette, stringResource(R.string.settings_wallpaper_colors),
                            if (appearance.dynamicColor) stringResource(R.string.settings_wallpaper_colors_on) else stringResource(R.string.settings_wallpaper_colors_off),
                            action = { androidx.compose.material3.Switch(checked = appearance.dynamicColor, onCheckedChange = { onAppearance(appearance.copy(dynamicColor = it)) }) },
                        )
                    }
                }
            }

            Group(stringResource(R.string.settings_group_display)) {
                Row(
                    LauncherIcons.Monitor, stringResource(R.string.settings_gpu_acceleration),
                    when (gpuEnabled) {
                        null -> stringResource(R.string.settings_gpu_unavailable)
                        true -> stringResource(R.string.settings_gpu_on)
                        false -> stringResource(R.string.settings_gpu_off)
                    },
                    action = gpuEnabled?.let { on -> { androidx.compose.material3.Switch(checked = on, onCheckedChange = onGpuEnabled) } },
                )
                Row(Icons.Rounded.Settings, stringResource(R.string.settings_size_resolution), stringResource(R.string.settings_size_resolution_detail), onClick = onDisplaySettings)
            }

            Group(stringResource(R.string.settings_group_touch)) {
                Note(stringResource(R.string.settings_touch_note))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    InputChoices(
                        mode = X11Input.defaultMode(context),
                        onMode = { X11Input.setDefaultMode(context, it) },
                        longPress = X11Input.longPressRightClick(context),
                        onLongPress = { X11Input.setLongPressRightClick(context, it) },
                    )
                }
            }

            Group(stringResource(R.string.settings_group_linux_android)) {
                Row(
                    LauncherIcons.Apps, stringResource(R.string.settings_open_links),
                    if (androidLinks) stringResource(R.string.settings_open_links_on)
                    else stringResource(R.string.settings_open_links_off),
                    action = { androidx.compose.material3.Switch(checked = androidLinks, onCheckedChange = onAndroidLinks) },
                )
                Note(stringResource(R.string.settings_linux_android_note))
            }

            Group(stringResource(R.string.settings_group_screens)) {
                Row(
                    LauncherIcons.Monitor, stringResource(R.string.settings_low_power),
                    if (lowPower) stringResource(R.string.settings_low_power_on)
                    else stringResource(R.string.settings_low_power_off),
                    action = { androidx.compose.material3.Switch(checked = lowPower, onCheckedChange = onLowPower) },
                )
                customTabs.forEach { tab ->
                    val count = tab.appIds.size
                    Row(LauncherIcons.Apps, stringResource(R.string.settings_tab_title, tab.name), pluralStringResource(R.plurals.settings_tab_apps_count, count, count), action = {
                        IconButton(onClick = { onRemoveTab(tab.name) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.settings_remove_tab)) }
                    })
                }
                Row(Icons.Rounded.Add, stringResource(R.string.settings_new_tab), stringResource(R.string.settings_new_tab_detail), onClick = onAddTab)
            }

            Group(stringResource(R.string.settings_group_store)) {
                Row(LauncherIcons.Store, stringResource(R.string.settings_installs), if (activeInstalls == 0) stringResource(R.string.settings_installs_none) else pluralStringResource(R.plurals.settings_installs_active, activeInstalls, activeInstalls), onClick = onOpenQueue)
                Row(
                    LauncherIcons.Store, stringResource(R.string.settings_debian_app_list),
                    when (catalog) {
                        is CatalogState.Ready -> pluralStringResource(R.plurals.settings_catalog_ready, catalog.apps.size, catalog.apps.size, DateUtils.getRelativeTimeSpanString(catalog.updated))
                        is CatalogState.Loading -> catalog.step
                        is CatalogState.Failed -> stringResource(R.string.settings_catalog_failed, catalog.message)
                        CatalogState.Empty -> stringResource(R.string.settings_catalog_empty)
                    },
                    action = { IconButton(onClick = onRefreshCatalog) { Icon(Icons.Rounded.Refresh, stringResource(R.string.settings_refresh_list)) } },
                )
                Row(
                    LauncherIcons.Store, stringResource(R.string.settings_flathub_fsync_title),
                    if (flathubFsync) stringResource(R.string.settings_flathub_fsync_off)
                    else stringResource(R.string.settings_flathub_fsync_on),
                    action = { androidx.compose.material3.Switch(checked = !flathubFsync, onCheckedChange = { onFlathubFsync(!it) }) },
                )
            }

            Group(stringResource(R.string.settings_group_linux_system)) {
                Row(
                    LauncherIcons.Terminal, stringResource(R.string.settings_running_apps), if (runningSessions == 0) stringResource(R.string.settings_running_none) else pluralStringResource(R.plurals.settings_running_count, runningSessions, runningSessions),
                    action = if (runningSessions > 0) ({ TextButton(onClick = onStopAll) { Text(stringResource(R.string.settings_stop_all)) } }) else null,
                )
                // Eight rows few people need: folded away until asked for.
                var showFiles by rememberSaveable { mutableStateOf(false) }
                Row(
                    LauncherIcons.Code, stringResource(R.string.settings_system_files),
                    filesUnavailable ?: if (showFiles) stringResource(R.string.settings_system_files_open) else stringResource(R.string.settings_system_files_closed),
                    onClick = if (filesUnavailable == null) ({ showFiles = !showFiles }) else null,
                )
                if (showFiles && filesUnavailable == null) {
                    ConfigCatalog.files.forEach { f -> Row(LauncherIcons.Folder, f.title, f.path, onClick = { onOpenFile(f) }) }
                }
            }

            Group(stringResource(R.string.settings_group_tessera)) {
                val release = updates.available
                Row(
                    Icons.Rounded.Refresh,
                    if (release != null) stringResource(R.string.update_title, release.version) else stringResource(R.string.settings_updates),
                    when {
                        updates.checking -> stringResource(R.string.settings_update_checking)
                        release != null -> stringResource(R.string.settings_update_release_detail, currentVersion)
                        updates.error != null -> stringResource(R.string.settings_update_error, updates.error.orEmpty())
                        updates.checkedAt > 0 -> stringResource(R.string.settings_update_latest, currentVersion, DateUtils.getRelativeTimeSpanString(updates.checkedAt))
                        else -> stringResource(R.string.settings_update_idle, currentVersion)
                    },
                    onClick = if (release != null) onOpenUpdate else onCheckUpdates,
                )
                Row(
                    Icons.Rounded.Refresh, stringResource(R.string.settings_update_notify_title),
                    if (updates.enabled) stringResource(R.string.settings_update_notify_on)
                    else stringResource(R.string.settings_update_notify_off),
                    action = { androidx.compose.material3.Switch(checked = updates.enabled, onCheckedChange = onUpdateChecks) },
                )
                Row(Icons.Rounded.PlayArrow, stringResource(R.string.settings_intro), stringResource(R.string.settings_intro_detail), onClick = onIntro)
                Row(Icons.Rounded.Info, stringResource(R.string.about_title), stringResource(R.string.settings_about_detail), onClick = onAbout)
            }
        }
    }
}

/**
 * Which theme Linux apps (and Tessera) wear: the phone's own colors, or an imported Linux theme,
 * each shown with its colors. Import adds themes from an archive; a theme's light and dark
 * variants count as one, and System, Light or Dark above picks between them.
 */
@Composable
private fun ThemePicker(
    appearance: Appearance,
    themes: List<LinuxTheme>,
    onAppearance: (Appearance) -> Unit,
    onImport: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val families = themes.groupBy { it.family }
    Text(
        stringResource(R.string.settings_theme),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
    )
    // The phone's own palette, whatever Tessera wears at the moment (it may be a Linux theme's).
    val context = LocalContext.current
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val phone = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) androidx.compose.material3.dynamicDarkColorScheme(context) else androidx.compose.material3.dynamicLightColorScheme(context)
    } else MaterialTheme.colorScheme
    ThemeChoice(
        title = stringResource(R.string.settings_theme_phone),
        detail = stringResource(R.string.settings_theme_phone_detail),
        selected = appearance.linuxTheme == null,
        swatches = listOf(phone.surface, phone.primary, phone.onSurface),
        onClick = { onAppearance(appearance.copy(linuxTheme = null)) },
    )
    families.forEach { (family, variants) ->
        val shown = variants.first()
        val modeLabel = when {
            variants.any { it.dark } && variants.any { !it.dark } -> stringResource(R.string.settings_theme_light_dark)
            shown.dark -> stringResource(R.string.settings_theme_dark)
            else -> stringResource(R.string.settings_theme_light)
        }
        val radius = shown.radius
        val corners = if (radius != null) {
            " · " + if (radius == 0) stringResource(R.string.settings_theme_corners_square)
            else stringResource(R.string.settings_theme_corners_px, radius)
        } else ""
        ThemeChoice(
            title = family,
            detail = modeLabel + corners,
            selected = appearance.linuxTheme == family,
            swatches = listOf(shown.colors.background, shown.colors.accent, shown.colors.foreground).map { Color(0xFF000000.toInt() or it) },
            onClick = { onAppearance(appearance.copy(enabled = true, linuxTheme = family)) },
            onDelete = { onDelete(family) },
        )
    }
    Row(
        Icons.Rounded.Add, stringResource(R.string.settings_import_theme),
        stringResource(R.string.settings_import_theme_detail),
        onClick = onImport,
    )
}

@Composable
private fun ThemeChoice(
    title: String,
    detail: String,
    selected: Boolean,
    swatches: List<Color>,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    ListItem(
        onClick = onClick,
        leadingContent = { androidx.compose.material3.RadioButton(selected = selected, onClick = null) },
        supportingContent = { Text(detail) },
        trailingContent = {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                swatches.forEach { c ->
                    androidx.compose.foundation.layout.Box(
                        Modifier.padding(start = 4.dp).size(18.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, androidx.compose.foundation.shape.CircleShape),
                    )
                }
                if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.settings_remove_theme)) }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(title) }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) { content() }
    }
}

@Composable
private fun Row(icon: ImageVector, title: String, detail: String, onClick: (() -> Unit)? = null, action: (@Composable () -> Unit)? = null) {
    val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    if (onClick != null) {
        ListItem(
            onClick = onClick,
            leadingContent = { Icon(icon, null) },
            trailingContent = action,
            supportingContent = { Text(detail) },
            colors = colors,
        ) { Text(title) }
    } else {
        ListItem(
            leadingContent = { Icon(icon, null) },
            trailingContent = action,
            supportingContent = { Text(detail) },
            colors = colors,
        ) { Text(title) }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}
