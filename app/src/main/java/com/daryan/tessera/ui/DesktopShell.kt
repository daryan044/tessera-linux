@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowColumn
import androidx.compose.foundation.layout.areSystemBarsVisible
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.runtime.mutableStateMapOf
import com.daryan.tessera.container.DesktopEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daryan.tessera.R
import com.daryan.tessera.container.DesktopItem
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.container.RunningSession
import com.daryan.tessera.container.XWindow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.Switch
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** What a desktop's dock, Start menu and icons ask of its session; see X11Window. */
interface DesktopActions {
    /** The desktop's session, with its windows as they are now. */
    val session: StateFlow<RunningSession?>
    /** The launcher's apps; the Start menu offers those that can run in a desktop. */
    val apps: StateFlow<List<PermissionManifest>>
    /** Launcher app ids pinned to the dock, in order. */
    val pins: StateFlow<List<String>>
    fun setPinned(appId: String, pinned: Boolean)
    /** Whether the dock hides while windows are open, coming back from its edge (#58). */
    val autoHideDock: StateFlow<Boolean>
    fun setAutoHideDock(on: Boolean)
    /** How big the Start menu and the dock are drawn, in percent of their own size. */
    val startMenuScale: StateFlow<Int>
    fun setStartMenuScale(percent: Int)
    val dockScale: StateFlow<Int>
    fun setDockScale(percent: Int)
    /** Whether to point out the quick settings, until they've been opened once. */
    val quickHint: StateFlow<Boolean>
    fun quickHintSeen()
    /** Launcher app ids opened from the desktop lately, the latest first. */
    val recent: StateFlow<List<String>>
    /** The apps that had windows open when a desktop was last used, to offer them again. */
    val lastOpen: List<String>
    fun rememberOpen(appIds: List<String>)
    /** Opens [app] in the desktop; false when the desktop isn't listening yet. */
    fun launch(app: PermissionManifest): Boolean
    fun openTerminal(): Boolean
    /** The desktop's file manager, at home. */
    fun openFiles(): Boolean
    /** A new folder on the desktop. */
    fun makeFolder(): Boolean
    fun activate(windowId: Long)
    fun minimize(windowId: Long)
    fun toggleMaximize(windowId: Long)
    fun snap(windowId: Long, left: Boolean)
    fun close(windowId: Long)
    fun showWorkspace(n: Int)
    fun moveToWorkspace(windowId: Long, n: Int)
    /** Keeps [px] X pixels along the [left] or bottom edge for the dock. */
    fun reserve(left: Boolean, px: Int): Boolean
    /**
     * Where a mouse is the shell's alone, in this view's pixels: the [dock], or the whole view
     * while a panel covers it ([everything]). Elsewhere it's the X screen's (#22).
     */
    fun mouseArea(dock: Rect, everything: Boolean)
    /** Whether the desktop shows a picture the user chose rather than the phone's wallpaper. */
    val customWallpaper: StateFlow<Boolean>
    /** Bumped when the background changes, to send it again. */
    val wallpaperVersion: StateFlow<Int>
    /** Asks for a picture to put behind the windows. */
    fun pickWallpaper()
    fun usePhoneWallpaper()
    /**
     * Puts the background behind the windows (the user's picture, else the phone's wallpaper),
     * fitted to a [width] × [height] X screen (where neither can be read, a gradient from [top]
     * to [bottom], ARGB), with [icons] painted over it: a picture of this view's [viewWidth] ×
     * [viewHeight], each icon at [places] in it.
     */
    suspend fun wallpaper(
        width: Int,
        height: Int,
        top: Int,
        bottom: Int,
        icons: android.graphics.Bitmap?,
        places: Map<String, android.graphics.Rect>,
        viewWidth: Int,
        viewHeight: Int,
    ): Boolean
    /** A long press or right click on a desktop icon, until the menu it asks for closes. */
    val iconMenu: StateFlow<DesktopEvent?>
    fun dismissIconMenu()
    fun open(item: DesktopItem)
    fun addToDesktop(app: PermissionManifest): Boolean
    /** A shortcut comes off the desktop; a file or folder goes to the trash. */
    fun removeFromDesktop(item: DesktopItem)
    /** Copies files dropped from another Android app onto the desktop; how many made it. */
    suspend fun importDropped(uris: List<Uri>): Int
    fun toggleKeyboard()
    /** A hardware keyboard's desktop shortcuts (the Super key's). */
    val shortcuts: SharedFlow<DesktopShortcut>
    /** The desktop's scale in percent, as a window's panel sets it. */
    fun scale(): Int
    fun setScale(percent: Int?)
    /** The desktop's permissions and settings, in the launcher. */
    fun openSettings()
    /** Hides the phone's bars again, after something brought them back. */
    fun keepFullscreen()
    /**
     * Gives the keyboard and touch back to Linux's view: the Start menu's search field keeps
     * Android's focus after the menu closes, and the X view then stops taking input.
     */
    fun returnFocus()
    /** Ends the desktop and everything open in it. */
    fun end()
}

/** What the Super key asks for: the Start menu, the desktop, every window. */
enum class DesktopShortcut { START, SHOW_DESKTOP, OVERVIEW }

/**
 * Apps the Start menu can open in a desktop: not another desktop, or one that wants root (it
 * would run as the desktop's user). Flathub apps come too, in their own root as always.
 */
fun desktopApps(apps: List<PermissionManifest>): List<PermissionManifest> =
    apps.filter { !it.desktop && !it.permissions.root }

/**
 * The launcher app [window] belongs to, by its WM_CLASS against each app's program ("XTerm"
 * is xterm's, "Gimp-2.10" GIMP's); a stand-in named after the window when none matches.
 */
fun appForWindow(window: XWindow, apps: List<PermissionManifest>, fallbackName: String = "Window"): PermissionManifest {
    val cls = window.windowClass.lowercase()
    val match = if (cls.isEmpty()) null else apps.firstOrNull { a ->
        val program = a.exec.firstOrNull()?.substringAfterLast('/')?.lowercase().orEmpty()
        a.id.lowercase() == cls || program == cls || (program.length > 2 && cls.startsWith(program)) || a.name.lowercase() == cls
    }
    return match ?: PermissionManifest(
        id = cls.ifEmpty { "window-${window.id}" },
        name = window.title.ifBlank { window.windowClass.ifBlank { fallbackName } },
        exec = listOf("?"),
    )
}

/** An app on the dock: pinned there, or running, with its open windows. */
data class DockEntry(val app: PermissionManifest, val windows: List<XWindow>, val pinned: Boolean)

/**
 * The dock's apps, as Android's taskbar has them: the pinned ones in their order (with their
 * windows, when open), then each other app with windows open, in the order they opened. An
 * app's windows share one button.
 */
fun dockEntries(pins: List<String>, windows: List<XWindow>, apps: List<PermissionManifest>, fallbackName: String = "Window"): List<DockEntry> {
    val byId = apps.associateBy { it.id }
    val groups = linkedMapOf<String, Pair<PermissionManifest, MutableList<XWindow>>>()
    windows.forEach { w ->
        val app = appForWindow(w, apps, fallbackName)
        groups.getOrPut(app.id) { app to mutableListOf() }.second += w
    }
    val pinned = pins.mapNotNull { id -> byId[id] ?: groups[id]?.first }
        .map { app -> DockEntry(app, groups[app.id]?.second.orEmpty(), pinned = true) }
    val running = groups.values.filter { (app, _) -> app.id !in pins }.map { (app, ws) -> DockEntry(app, ws, pinned = false) }
    return pinned + running
}

/**
 * A desktop's own shell over its full-screen X screen (the phone's bars hidden; only the camera
 * cutout is kept clear), in the phone's Material look: a floating dock (a
 * bar along the bottom in portrait, a rail down the left in landscape, as Circela's) with the
 * Start button, pinned and running apps and a status corner; the Start menu; and, while no
 * window covers it, what is on the desktop (~/Desktop), as a home screen shows its icons. The
 * X screen keeps the dock's room free of maximized windows, and shows the phone's wallpaper.
 */
@Composable
fun DesktopShell(actions: DesktopActions) {
    val session by actions.session.collectAsStateWithLifecycle()
    val allApps by actions.apps.collectAsStateWithLifecycle()
    val pins by actions.pins.collectAsStateWithLifecycle()
    val apps = remember(allApps) { desktopApps(allApps) }
    val windows = session?.windows
    val workspace = windows?.workspace ?: 0
    val workspaces = windows?.workspaces ?: 1
    val all = windows?.main.orEmpty()
    // The dock has the workspace in view; the overview has them all.
    val main = all.filter { it.on(workspace) }
    val screen = windows?.screen.orEmpty()
    val config = LocalConfiguration.current
    val vertical = config.screenWidthDp > config.screenHeightDp
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    var startOpen by rememberSaveable { mutableStateOf(false) }
    var overview by rememberSaveable { mutableStateOf(false) }
    BackHandler(startOpen || overview) {
        startOpen = false
        overview = false
    }
    val focus = LocalFocusManager.current
    LaunchedEffect(startOpen) {
        if (!startOpen) {
            focus.clearFocus(force = true)
            actions.returnFocus()
        }
    }
    // How far the dock reaches in from its edge, in this view's pixels, and where it is.
    var dockReach by remember { mutableIntStateOf(0) }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }
    // A hiding dock (#58): out of sight while a window is up, until a swipe or tap on its edge
    // brings it back for a while; each touch on it keeps it out longer.
    val autoHide by actions.autoHideDock.collectAsStateWithLifecycle()
    val dockScale by actions.dockScale.collectAsStateWithLifecycle()
    val startSize = actions.startMenuScale.collectAsStateWithLifecycle().value / 100f
    var revealed by remember { mutableStateOf(false) }
    var dockTouched by remember { mutableIntStateOf(0) }
    var edgeBounds by remember { mutableStateOf(Rect.Zero) }
    // An app being dragged out of the Start menu, and where the finger has it, in root pixels:
    // read only where the app is drawn, so following the finger redraws it without recomposing
    // the whole shell.
    var dragApp by remember { mutableStateOf<PermissionManifest?>(null) }
    val dragAt = remember { mutableStateOf(Offset.Zero) }
    val dropHere by remember { derivedStateOf { dragApp != null && dockBounds.contains(dragAt.value) } }
    val dockHidden = autoHide && !revealed && !startOpen && !overview && dragApp == null && main.any { !it.hidden }
    LaunchedEffect(revealed, dockTouched, startOpen, overview) {
        if (revealed && !startOpen && !overview) {
            delay(DOCK_SHOWN_MS)
            revealed = false
        }
    }
    // The Start menu and the overview lie over a scrim that closes them: the whole screen is theirs.
    // A hidden dock leaves the mouse only its edge.
    LaunchedEffect(dockBounds, edgeBounds, dockHidden, startOpen, overview) {
        actions.mouseArea(if (dockHidden) edgeBounds else dockBounds, startOpen || overview)
    }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        if (message != null) {
            delay(2500)
            message = null
        }
    }
    // The windows "Show desktop" put away, to bring back with a second tap.
    var putAway by remember { mutableStateOf(emptyList<Long>()) }
    val showDesktop = {
        val visible = main.filterNot { it.hidden }
        if (visible.isNotEmpty()) {
            putAway = visible.map { it.id }
            visible.forEach { actions.minimize(it.id) }
        } else {
            putAway.filter { id -> main.any { it.id == id } }.forEach(actions::activate)
            putAway = emptyList()
        }
    }
    val items = session?.desktopItems.orEmpty()
    val windowFallback = stringResource(R.string.desktop_window)
    val entries = remember(pins, main, allApps, windowFallback) { dockEntries(pins, main, allApps, windowFallback) }
    // What's open, for next time; offered in the Start menu until something opens.
    LaunchedEffect(all, allApps) {
        val open = dockEntries(emptyList(), all, allApps, windowFallback).map { it.app.id }.filter { id -> apps.any { it.id == id } }
        actions.rememberOpen(open)
    }
    var hadWindows by remember { mutableStateOf(false) }
    LaunchedEffect(all.isNotEmpty()) { if (all.isNotEmpty()) hadWindows = true }
    val reopen = if (hadWindows) emptyList() else actions.lastOpen.mapNotNull { id -> apps.firstOrNull { it.id == id } }
    val recent by actions.recent.collectAsStateWithLifecycle()
    val recentApps = remember(recent, apps) { recent.mapNotNull { id -> apps.firstOrNull { it.id == id } } }
    val onShortcut by rememberUpdatedState { s: DesktopShortcut ->
        when (s) {
            DesktopShortcut.START -> startOpen = !startOpen
            DesktopShortcut.SHOW_DESKTOP -> showDesktop()
            DesktopShortcut.OVERVIEW -> overview = !overview
        }
    }
    LaunchedEffect(actions) { actions.shortcuts.collect { onShortcut(it) } }
    val stillStarting = stringResource(R.string.desktop_still_starting)
    // Termux:X11 shows the phone's bars again on its own (turning, settings, reconnecting);
    // a swipe's brief look at them doesn't count as showing, so this only undoes those.
    val barsShown = WindowInsets.areSystemBarsVisible
    LaunchedEffect(barsShown) {
        if (barsShown) {
            delay(300)
            actions.keepFullscreen()
        }
    }

    val context = LocalContext.current
    val activity = context as? Activity
    val dropTarget = remember(actions, context) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val drag = event.toAndroidDragEvent()
                val clip = drag.clipData ?: return false
                val uris = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                if (uris.isEmpty()) return false
                // Reading another app's files takes its say-so for this drop.
                activity?.requestDragAndDropPermissions(drag)
                scope.launch {
                    message = when (val n = actions.importDropped(uris)) {
                        0 -> context.getString(R.string.desktop_drop_failed)
                        1 -> context.getString(R.string.desktop_added_to_desktop)
                        else -> context.resources.getQuantityString(R.plurals.desktop_files_added, n, n)
                    }
                }
                return true
            }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().dragAndDropTarget(
            shouldStartDragAndDrop = { e -> e.mimeTypes().isNotEmpty() },
            target = dropTarget,
        ),
    ) {
        val viewWidth = constraints.maxWidth
        val viewHeight = constraints.maxHeight
        // X pixels per pixel of this view (the X screen is the view at the app's scale).
        val ratio = if (screen.size == 2 && viewWidth > 0) screen[0].toFloat() / viewWidth else 0f
        val gap = with(density) { 8.dp.roundToPx() }
        LaunchedEffect(ratio, dockReach, vertical, autoHide) {
            if (ratio <= 0f || dockReach <= 0) return@LaunchedEffect
            // A hiding dock keeps no room: maximized windows take the whole screen.
            retrying { actions.reserve(vertical, if (autoHide) 0 else ceil((dockReach + gap) * ratio).toInt()) }
        }
        val top = colors.primaryContainer.toArgb()
        val bottom = colors.surface.toArgb()
        val reach = with(density) { dockReach.toDp() }
        val imeBottom = with(density) { WindowInsets.ime.getBottom(this).toDp() }

        // The desktop's icons live in its wallpaper, under every window, as on any desktop: laid
        // out and painted here off screen, then drawn into the picture the desktop's window shows.
        // The desktop's helper hears the taps on them (see DesktopActions.iconMenu).
        val picture = rememberGraphicsLayer()
        val places = remember { mutableStateMapOf<String, Rect>() }
        Box(
            Modifier.fillMaxSize()
                .drawWithContent { picture.record { this@drawWithContent.drawContent() } }
                .windowInsetsPadding(WindowInsets.displayCutout)
                // Left, not start: the dock is on the left in every language (see the Dock below).
                .absolutePadding(left = if (vertical) reach + 8.dp else 8.dp, bottom = if (vertical) 0.dp else reach + 8.dp, top = 8.dp, right = 8.dp),
        ) {
            DesktopIcons(items, allApps, onPlaced = { path, r -> places[path] = r })
        }
        val paperVersion by actions.wallpaperVersion.collectAsStateWithLifecycle()
        LaunchedEffect(screen, items, allApps, reach, vertical, top, bottom, paperVersion) {
            if (screen.size != 2) return@LaunchedEffect
            // As soon as the icons are laid out, and once more when their own pictures have
            // loaded. Only the icons' strip travels; the background goes when it changes.
            for (wait in listOf(120L, 800L)) {
                delay(wait)
                val image = runCatching { picture.toImageBitmap().asAndroidBitmap() }.getOrNull()
                val spots = items.mapNotNull { i ->
                    places[i.path]?.let { r -> i.path to android.graphics.Rect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt()) }
                }.toMap()
                retrying { actions.wallpaper(screen[0], screen[1], top, bottom, image, spots, viewWidth, viewHeight) }
            }
        }
        val openItem: (DesktopItem) -> Unit = { item ->
            val app = allApps.firstOrNull { it.id == item.app }.takeIf { item.isShortcut }
            if (app != null) actions.launch(app) else actions.open(item)
        }
        val iconMenu by actions.iconMenu.collectAsStateWithLifecycle()
        val customPaper by actions.customWallpaper.collectAsStateWithLifecycle()
        iconMenu?.let { event ->
            val item = items.firstOrNull { it.path == event.path }
            if ((item != null || event.path.isEmpty()) && ratio > 0f) {
                // Absolute: X's coordinates aren't mirrored in a right-to-left language (#49).
                // From the left edge too: a Box starts its children on the right in RTL.
                Box(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset { IntOffset((event.x / ratio).roundToInt(), (event.y / ratio).roundToInt()) }) {
                    val close = { actions.dismissIconMenu(); actions.returnFocus() }
                    fun said(ok: Boolean) { if (!ok) message = stillStarting }
                    DropdownMenu(expanded = true, onDismissRequest = close, shape = RoundedCornerShape(16.dp)) {
                        if (item != null) {
                            MenuTitle(item.name)
                            DropdownMenuItem(text = { Text(stringResource(R.string.action_open)) }, onClick = { close(); openItem(item) })
                            DropdownMenuItem(
                                text = { Text(stringResource(if (item.isShortcut || item.isLink) R.string.desktop_remove_from_desktop else R.string.desktop_move_to_trash), color = colors.error) },
                                onClick = { close(); actions.removeFromDesktop(item) },
                            )
                        } else {
                            // The empty desktop's own menu.
                            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_open_terminal)) }, leadingIcon = { Icon(LauncherIcons.Terminal, null) }, onClick = { close(); said(actions.openTerminal()) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_files)) }, leadingIcon = { Icon(LauncherIcons.Folder, null) }, onClick = { close(); said(actions.openFiles()) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_new_folder)) }, leadingIcon = { Icon(LauncherIcons.NewFolder, null) }, onClick = { close(); said(actions.makeFolder()) })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_change_wallpaper)) }, leadingIcon = { Icon(LauncherIcons.Image, null) }, onClick = { close(); actions.pickWallpaper() })
                            if (customPaper) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.desktop_use_phone_wallpaper)) }, leadingIcon = { Icon(LauncherIcons.Phone, null) }, onClick = { close(); actions.usePhoneWallpaper() })
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_settings)) }, leadingIcon = { Icon(Icons.Rounded.Settings, null) }, onClick = { close(); actions.openSettings() })
                        }
                    }
                }
            }
        }

        Starting(session, screen.isEmpty(), Modifier.align(Alignment.Center))

        if (startOpen && dragApp == null) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.2f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { startOpen = false },
            )
        }

        val hide by animateFloatAsState(if (dockHidden) 1f else 0f, motion.defaultSpatialSpec(), label = "dockHide")
        val dockSize = dockScale / 100f
        Scaled(dockSize) { Dock(
            vertical = vertical,
            entries = entries,
            active = windows?.active ?: 0,
            startOpen = startOpen,
            onStart = { startOpen = it },
            launchable = { app -> apps.any { it.id == app.id } },
            onLaunch = { app -> if (!actions.launch(app)) message = stillStarting },
            onAddToDesktop = { app -> message = if (actions.addToDesktop(app)) context.getString(R.string.desktop_app_on_desktop, app.name) else stillStarting },
            showingDesktop = main.isNotEmpty() && main.all { it.hidden },
            onShowDesktop = showDesktop,
            workspace = workspace,
            workspaces = workspaces,
            onOverview = { overview = true },
            dropHere = dropHere,
            actions = actions,
            hint = !startOpen && !overview && !dockHidden && dragApp == null,
            // In the dock's own (scaled) units, so it still fits the screen.
            maxLength = (with(density) { (if (vertical) viewHeight else viewWidth).toDp() } - 32.dp) / dockSize,
            modifier = Modifier
                // On the left in a right-to-left language too (#75): the space the desktop keeps
                // free for it (reserve), its hidden edge and its slide away are all on the left,
                // and its reach is measured from there. At the start, it was on the right with a
                // reach of nearly the whole screen, which pushed the Start menu off it.
                .align(if (vertical) AbsoluteAlignment.CenterLeft else Alignment.BottomCenter)
                .then(if (vertical) Modifier.windowInsetsPadding(WindowInsets.displayCutout).absolutePadding(left = 12.dp) else Modifier.windowInsetsPadding(WindowInsets.displayCutout).padding(bottom = 12.dp))
                .onGloballyPositioned { c ->
                    val b = c.boundsInRoot()
                    dockBounds = b
                    dockReach = if (vertical) b.right.toInt() else (viewHeight - b.top).toInt()
                }
                // Hiding slides it past its edge; where it was measured stays its place.
                .graphicsLayer {
                    alpha = 1f - hide * 0.6f
                    if (vertical) translationX = -hide * (dockReach + gap) else translationY = hide * (dockReach + gap)
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            dockTouched++
                        }
                    }
                },
        ) }
        // The hidden dock's edge: a swipe in from it, or a tap, brings the dock back.
        if (dockHidden) {
            val showDockLabel = stringResource(R.string.desktop_show_dock)
            Box(
                Modifier
                    .align(if (vertical) AbsoluteAlignment.CenterLeft else Alignment.BottomCenter)
                    .then(if (vertical) Modifier.fillMaxHeight().width(DOCK_EDGE) else Modifier.fillMaxWidth().height(DOCK_EDGE))
                    .pointerHoverIcon(PointerIcon.Default)
                    .onGloballyPositioned { edgeBounds = it.boundsInRoot() }
                    .pointerInput(vertical) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                            revealed = true
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .semantics { contentDescription = showDockLabel },
            )
        }

        AnimatedVisibility(
            visible = startOpen,
            enter = scaleIn(motion.defaultSpatialSpec(), initialScale = 0.9f, transformOrigin = startOrigin(vertical)) + fadeIn(motion.defaultEffectsSpec()),
            exit = scaleOut(motion.fastSpatialSpec(), targetScale = 0.9f, transformOrigin = startOrigin(vertical)) + fadeOut(motion.fastEffectsSpec()),
            modifier = Modifier
                .align(if (vertical) AbsoluteAlignment.TopLeft else Alignment.BottomCenter)
                .then(
                    if (vertical) Modifier.windowInsetsPadding(WindowInsets.displayCutout).absolutePadding(left = reach + 12.dp, top = 12.dp)
                    // Above the dock, or above the keyboard while typing in its search.
                    else Modifier.padding(bottom = maxOf(reach + 12.dp, imeBottom + 8.dp), start = 16.dp, end = 16.dp),
                )
                // Out of sight while an app is dragged out of it, but still there to carry the drag.
                .graphicsLayer { alpha = if (dragApp != null) 0f else 1f },
        ) {
            Scaled(startSize) { StartMenu(
                apps = apps,
                pins = pins,
                recent = recentApps,
                reopen = reopen,
                onReopen = {
                    reopen.forEach(actions::launch)
                    hadWindows = true
                    startOpen = false
                },
                onFiles = { if (actions.openFiles()) startOpen = false else message = stillStarting },
                onSettings = { startOpen = false; actions.openSettings() },
                windows = all.size,
                wide = vertical,
                onLaunch = { app -> if (actions.launch(app)) startOpen = false else message = stillStarting },
                onAddToDesktop = { app -> message = if (actions.addToDesktop(app)) context.getString(R.string.desktop_app_on_desktop, app.name) else stillStarting },
                onPin = { app, on -> actions.setPinned(app.id, on) },
                onDragStart = { app, at ->
                    dragAt.value = at
                    dragApp = app
                },
                onDrag = { delta -> dragAt.value += delta },
                onDragEnd = {
                    dragApp?.let { app ->
                        message = if (dockBounds.contains(dragAt.value)) {
                            actions.setPinned(app.id, true)
                            context.getString(R.string.desktop_app_on_dock, app.name)
                        } else if (actions.addToDesktop(app)) context.getString(R.string.desktop_app_on_desktop, app.name) else stillStarting
                    }
                    dragApp = null
                    startOpen = false
                },
                onDragCancel = { dragApp = null },
                onEnd = actions::end,
                maxHeight = with(density) { viewHeight.toDp() } * (if (vertical) 0.94f else 0.7f) / startSize,
            ) }
        }

        // The app being dragged, just above the finger.
        dragApp?.let { app ->
            val size = 60.dp
            val half = with(density) { (size / 2).roundToPx() }
            val (container, onContainer) = appColors(app)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset { dragAt.value.let { at -> IntOffset(at.x.roundToInt() - half, at.y.roundToInt() - half * 2) } }
                    .size(size)
                    .graphicsLayer {
                        scaleX = 1.1f
                        scaleY = 1.1f
                    }
                    .clip(appShape(app))
                    .background(container),
            ) { AppGlyph(app, 28.dp, onContainer) }
        }

        AnimatedVisibility(
            visible = overview,
            enter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 1.04f),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 1.04f),
        ) {
            Overview(
                windows = all,
                active = windows?.active ?: 0,
                workspace = workspace,
                workspaces = workspaces,
                apps = allApps,
                actions = actions,
                onDone = { overview = false; actions.returnFocus() },
            )
        }

        AnimatedVisibility(
            visible = message != null,
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
            modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(top = 16.dp),
        ) {
            Surface(
                shape = CircleShape, color = colors.inverseSurface, contentColor = colors.inverseOnSurface, shadowElevation = 6.dp,
                modifier = Modifier.pointerHoverIcon(PointerIcon.Default),
            ) {
                Text(message.orEmpty(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
        }
    }
}

private fun startOrigin(vertical: Boolean) = if (vertical) TransformOrigin(0f, 0f) else TransformOrigin(0.5f, 1f)

/** Tries [send] until it gets through (the desktop's helper starts with it), for half a minute. */
private suspend fun retrying(send: suspend () -> Boolean) {
    repeat(15) {
        if (send()) return
        delay(2000)
    }
}

/**
 * While the desktop starts (its window manager not reporting yet), what would otherwise be a
 * black screen says so; for a while at most, in case it never reports.
 */
@Composable
private fun Starting(session: RunningSession?, waiting: Boolean, modifier: Modifier) {
    val patient by produceState(true) {
        delay(25_000)
        value = false
    }
    AnimatedVisibility(visible = waiting && patient && session?.running == true, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LoadingIndicator()
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.desktop_starting), style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
    }
}

@Composable
private fun DesktopIcons(
    items: List<DesktopItem>,
    allApps: List<PermissionManifest>,
    /** Where each icon is, by its path, in this view's pixels. */
    onPlaced: (String, Rect) -> Unit,
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)) {
                Text(
                    stringResource(R.string.desktop_desktop_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
            }
        }
        return
    }
    val byId = remember(allApps) { allApps.associateBy { it.id } }
    // Down the side and then across, as a Linux desktop lays them out.
    FlowColumn(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxHeight()) {
        items.forEach { item ->
            key(item.path) {
                Box(Modifier.width(84.dp)) {
                    DesktopIcon(item, byId[item.app]?.takeIf { item.isShortcut }, onPlaced)
                }
            }
        }
    }
}

@Composable
private fun DesktopIcon(item: DesktopItem, app: PermissionManifest?, onPlaced: (String, Rect) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .onGloballyPositioned { onPlaced(item.path, it.boundsInRoot()) }
                .padding(vertical = 6.dp, horizontal = 4.dp)
                .fillMaxWidth(),
        ) {
            if (app != null) {
                val (container, onContainer) = appColors(app)
                Box(Modifier.size(52.dp).clip(appShape(app)).background(container), contentAlignment = Alignment.Center) {
                    AppGlyph(app, 24.dp, onContainer)
                }
            } else {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (item.isFolder) colors.primaryContainer else colors.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        when {
                            item.isShortcut -> LauncherIcons.Terminal
                            item.isLink -> LauncherIcons.Link
                            else -> fileIcon(item)
                        },
                        null,
                        tint = if (item.isFolder) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            // White with a shadow, as on a home screen: readable on any wallpaper.
            Text(
                item.name,
                style = MaterialTheme.typography.labelMedium.copy(shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), 4f)),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A file's icon by what its name says it is. */
private fun fileIcon(item: DesktopItem): ImageVector {
    if (item.isFolder) return LauncherIcons.Folder
    return when (item.name.substringAfterLast('.', "").lowercase()) {
        "png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "xcf" -> LauncherIcons.Image
        "mp3", "ogg", "flac", "wav", "m4a", "opus" -> LauncherIcons.Music
        "mp4", "mkv", "webm", "avi", "mov" -> LauncherIcons.Video
        "zip", "tar", "gz", "xz", "bz2", "7z", "deb", "zst" -> LauncherIcons.Archive
        "txt", "md", "sh", "py", "json", "conf", "log", "csv", "odt", "doc", "docx", "pdf" -> LauncherIcons.TextFile
        else -> LauncherIcons.File
    }
}

@Composable
private fun Dock(
    vertical: Boolean,
    entries: List<DockEntry>,
    active: Long,
    startOpen: Boolean,
    onStart: (Boolean) -> Unit,
    launchable: (PermissionManifest) -> Boolean,
    onLaunch: (PermissionManifest) -> Unit,
    onAddToDesktop: (PermissionManifest) -> Unit,
    showingDesktop: Boolean,
    onShowDesktop: () -> Unit,
    workspace: Int,
    workspaces: Int,
    onOverview: () -> Unit,
    dropHere: Boolean,
    actions: DesktopActions,
    /** Whether the quick settings' first-time tip may show. */
    hint: Boolean,
    maxLength: Dp,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val shape = RoundedCornerShape(28.dp)
    val grow by animateFloatAsState(if (dropHere) 1.06f else 1f, motion.fastSpatialSpec(), label = "dockDrop")
    val threshold = with(LocalDensity.current) { 32.dp.toPx() }
    Surface(
        shape = shape,
        color = if (dropHere) colors.primaryContainer.copy(alpha = 0.96f) else colors.surfaceContainer.copy(alpha = 0.94f),
        contentColor = colors.onSurface,
        shadowElevation = 12.dp,
        modifier = modifier
            // Termux:X11 hides Android's pointer over its view, and a view without a pointer of
            // its own shows the one under it: without this a mouse over the dock was invisible.
            .pointerHoverIcon(PointerIcon.Default)
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
            }
            .then(if (vertical) Modifier.heightIn(max = maxLength) else Modifier.widthIn(max = maxLength))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), shape)
            // Swipe in from the dock, as from a phone's taskbar, for the Start menu.
            .pointerInput(vertical) {
                var travel = 0f
                if (vertical) {
                    detectHorizontalDragGestures(onDragStart = { travel = 0f }) { _, dx ->
                        travel += dx
                        if (travel > threshold) onStart(true)
                    }
                } else {
                    detectVerticalDragGestures(onDragStart = { travel = 0f }) { _, dy ->
                        travel += dy
                        if (travel < -threshold) onStart(true)
                    }
                }
            },
    ) {
        val content = @Composable {
            StartButton(startOpen, compact = vertical) { onStart(!startOpen) }
            if (entries.isNotEmpty()) Separator(vertical)
            entries.forEach { e ->
                key(e.app.id) { DockApp(e, active, launchable(e.app), onLaunch, onAddToDesktop, actions, compact = vertical) }
            }
            Separator(vertical)
            if (workspaces > 1) {
                Workspaces(vertical, workspace, workspaces, actions::showWorkspace)
                Separator(vertical)
            }
            Status(vertical, showingDesktop, onShowDesktop, onOverview, actions, hint)
        }
        if (vertical) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 8.dp),
            ) { content() }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(8.dp),
            ) { content() }
        }
    }
}

@Composable
private fun StartButton(open: Boolean, compact: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val startLabel = stringResource(R.string.desktop_start)
    val corner by animateDpAsState(if (open) 16.dp else 24.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "start")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(if (compact) 44.dp else 48.dp)
            .clip(RoundedCornerShape(corner))
            .background(if (open) colors.primary else colors.primaryContainer)
            .clickable(onClickLabel = startLabel, onClick = onClick),
    ) {
        Icon(LauncherIcons.Apps, startLabel, tint = if (open) colors.onPrimary else colors.onPrimaryContainer)
    }
}

@Composable
private fun Separator(vertical: Boolean) {
    Box(
        Modifier.padding(4.dp)
            .then(if (vertical) Modifier.width(24.dp).height(1.dp) else Modifier.width(1.dp).height(24.dp))
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

/**
 * An app on the dock: its icon, with Android's taskbar dash under it while it has windows
 * (longer while one is focused, and a dot more for each further window). Tap to open it, bring
 * its window up or put it away; with several windows, to pick one. Hold for the app's menu.
 */
@Composable
private fun DockApp(
    entry: DockEntry,
    active: Long,
    launchable: Boolean,
    onLaunch: (PermissionManifest) -> Unit,
    onAddToDesktop: (PermissionManifest) -> Unit,
    actions: DesktopActions,
    /** In landscape's rail: a little smaller, the height is short. */
    compact: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val app = entry.app
    val windows = entry.windows
    var menu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val focused = windows.any { it.id == active && !it.hidden }
    val (container, onContainer) = appColors(app)
    val dash by animateDpAsState(if (focused) 16.dp else 6.dp, motion.defaultSpatialSpec(), label = "dash")
    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClickLabel = app.name,
                    onClick = {
                        when {
                            windows.isEmpty() -> if (launchable) onLaunch(app)
                            windows.size > 1 -> picker = true
                            focused -> actions.minimize(windows[0].id)
                            else -> actions.activate(windows[0].id)
                        }
                    },
                    onLongClick = { menu = true },
                )
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(if (compact) 38.dp else 44.dp)
                    .alpha(if (windows.isNotEmpty() && windows.all { it.hidden }) 0.55f else 1f)
                    .clip(appShape(app)).background(container),
            ) {
                AppGlyph(app, if (compact) 19.dp else 22.dp, onContainer)
            }
            Spacer(Modifier.height(if (compact) 3.dp else 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(3.dp)) {
                if (windows.isNotEmpty()) {
                    Box(
                        Modifier.width(dash).fillMaxHeight().clip(CircleShape)
                            .background(if (focused) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.6f)),
                    )
                    repeat((windows.size - 1).coerceAtMost(2)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().clip(CircleShape).background(colors.onSurfaceVariant.copy(alpha = 0.6f)))
                    }
                }
            }
        }
        // Several windows: which one.
        DropdownMenu(expanded = picker, onDismissRequest = { picker = false; actions.returnFocus() }, shape = RoundedCornerShape(16.dp)) {
            MenuTitle(app.name)
            windows.forEach { w ->
                DropdownMenuItem(
                    text = {
                        Text(
                            w.title.ifBlank { app.name },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (w.id == active) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.widthIn(max = 260.dp),
                        )
                    },
                    onClick = { picker = false; actions.activate(w.id); actions.returnFocus() },
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false; actions.returnFocus() }, shape = RoundedCornerShape(16.dp)) {
            val only = windows.singleOrNull()
            MenuTitle(only?.title?.ifBlank { null } ?: app.name)
            val choices = buildList<Pair<Int, () -> Unit>> {
                if (only != null) {
                    add((if (only.maximized) R.string.desktop_restore else R.string.desktop_maximize) to { actions.toggleMaximize(only.id) })
                    add(R.string.desktop_left_half to { actions.snap(only.id, left = true) })
                    add(R.string.desktop_right_half to { actions.snap(only.id, left = false) })
                    if (!only.hidden) add(R.string.desktop_minimize to { actions.minimize(only.id) })
                }
                if (launchable) {
                    add((if (windows.isEmpty()) R.string.action_open else R.string.desktop_new_window) to { onLaunch(app) })
                    add(R.string.desktop_add_to_desktop to { onAddToDesktop(app) })
                    add((if (entry.pinned) R.string.desktop_unpin_from_dock else R.string.desktop_pin_to_dock) to { actions.setPinned(app.id, !entry.pinned) })
                }
            }
            choices.forEach { (label, action) ->
                DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { menu = false; action(); actions.returnFocus() })
            }
            if (windows.isNotEmpty()) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = {
                        Text(
                            if (windows.size == 1) stringResource(R.string.action_close)
                            else pluralStringResource(R.plurals.desktop_close_all_windows, windows.size, windows.size),
                            color = colors.error,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Close, null, tint = colors.error) },
                    onClick = { menu = false; windows.forEach { actions.close(it.id) } },
                )
            }
        }
    }
}

@Composable
private fun MenuTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 260.dp).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** The workspaces, one dot-like button each, the one in view filled; as Android's page dots. */
@Composable
private fun Workspaces(vertical: Boolean, current: Int, count: Int, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = @Composable {
        repeat(count) { n ->
            val on = n == current
            val desktopLabel = stringResource(R.string.desktop_desktop_label, n + 1)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(28.dp).clip(CircleShape)
                    .background(if (on) colors.secondaryContainer else Color.Transparent)
                    .clickable(onClickLabel = desktopLabel) { onPick(n) },
            ) {
                Text("${n + 1}", style = MaterialTheme.typography.labelMedium, color = if (on) colors.onSecondaryContainer else colors.onSurfaceVariant)
            }
        }
    }
    if (vertical) Column(horizontalAlignment = Alignment.CenterHorizontally) { content() } else Row { content() }
}

/**
 * The dock's corner of what a phone's status bar has: every window, show desktop, the
 * keyboard, battery and time; a tap on those last two opens the quick settings.
 */
@Composable
private fun Status(vertical: Boolean, showingDesktop: Boolean, onShowDesktop: () -> Unit, onOverview: () -> Unit, actions: DesktopActions, hint: Boolean) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onOverview) { Icon(LauncherIcons.Grid, stringResource(R.string.desktop_every_window), tint = colors.onSurfaceVariant) }
    IconButton(onClick = onShowDesktop) {
        Icon(
            LauncherIcons.Desktop,
            stringResource(if (showingDesktop) R.string.desktop_bring_windows_back else R.string.desktop_show_desktop),
            tint = if (showingDesktop) colors.primary else colors.onSurfaceVariant,
        )
    }
    IconButton(onClick = actions::toggleKeyboard) { Icon(LauncherIcons.Keyboard, stringResource(R.string.desktop_keyboard), tint = colors.onSurfaceVariant) }
    // Battery over the time, as on the rail, so the bar keeps its width for apps.
    var quick by remember { mutableStateOf(false) }
    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = stringResource(R.string.desktop_quick_settings)) {
                    quick = true
                    actions.quickHintSeen()
                }
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Battery()
            Spacer(Modifier.height(4.dp))
            Clock(vertical)
        }
        DropdownMenu(expanded = quick, onDismissRequest = { quick = false; actions.returnFocus() }, shape = RoundedCornerShape(24.dp)) {
            QuickSettings(actions) { quick = false }
        }
        val unseen by actions.quickHint.collectAsStateWithLifecycle()
        var openSoon by remember { mutableStateOf(false) }
        // Once the tip's own window has gone: a menu opened as it closes is dismissed straight away.
        LaunchedEffect(openSoon) {
            if (openSoon) {
                delay(QUICK_HINT_HANDOFF_MS)
                quick = true
                openSoon = false
            }
        }
        if (unseen && hint && !quick) QuickHint(vertical, onOpen = { openSoon = true; actions.quickHintSeen() }, onDismiss = actions::quickHintSeen)
    }
}

/**
 * Once, until they're opened: where the sizes are. A bubble beside the battery and clock, above
 * the dock or beside the rail; a tap on it opens the quick settings, its cross only hides it.
 */
@Composable
private fun QuickHint(vertical: Boolean, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val gap = with(LocalDensity.current) { 20.dp.roundToPx() }
    val place = remember(vertical, gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val w = popupContentSize.width
                val h = popupContentSize.height
                return if (vertical) {
                    IntOffset(anchorBounds.right + gap, (anchorBounds.bottom - h).coerceIn(0, maxOf(0, windowSize.height - h)))
                } else {
                    IntOffset((anchorBounds.right - w).coerceIn(0, maxOf(0, windowSize.width - w)), anchorBounds.top - h - gap)
                }
            }
        }
    }
    Popup(popupPositionProvider = place, properties = PopupProperties(focusable = false)) {
        Surface(
            onClick = onOpen,
            shape = RoundedCornerShape(20.dp),
            color = colors.inverseSurface,
            contentColor = colors.inverseOnSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp)) {
                Text(
                    stringResource(R.string.desktop_quick_hint),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp),
                )
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, stringResource(R.string.desktop_hide_tip), tint = colors.inverseOnSurface) }
            }
        }
    }
}

/** Sound, brightness and the desktop's size, as a phone's quick settings have them; and the wallpaper. */
@Composable
private fun QuickSettings(actions: DesktopActions, onDone: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    val window = (context as? Activity)?.window
    var brightness by remember {
        val own = window?.attributes?.screenBrightness ?: -1f
        mutableStateOf(
            if (own >= 0f) own
            else runCatching { android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f),
        )
    }
    var scale by remember { mutableStateOf(actions.scale().toFloat()) }
    Column(Modifier.width(300.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
        @Composable
        fun Labeled(icon: ImageVector, label: String, value: String, slider: @Composable () -> Unit) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(value, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            slider()
        }
        Labeled(LauncherIcons.Music, stringResource(R.string.desktop_volume), "${(volume * 100 / maxVolume).roundToInt()}%") {
            Slider(
                value = volume,
                onValueChange = {
                    volume = it
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, it.roundToInt(), 0)
                },
                valueRange = 0f..maxVolume.toFloat(),
            )
        }
        Labeled(LauncherIcons.Spark, stringResource(R.string.desktop_brightness), "${(brightness * 100).roundToInt()}%") {
            Slider(
                value = brightness,
                onValueChange = {
                    brightness = it
                    // This window's own brightness, as a video app sets it; the phone's setting stays.
                    window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = it.coerceAtLeast(0.02f) } }
                },
            )
        }
        Labeled(LauncherIcons.Scale, stringResource(R.string.desktop_size), "${scale.roundToInt()}%") {
            Slider(
                value = scale,
                onValueChange = { scale = it },
                // The screen changes size once the slider rests, not on every step.
                onValueChangeFinished = { actions.setScale(scale.roundToInt()) },
                valueRange = com.daryan.tessera.X11Scale.MIN.toFloat()..com.daryan.tessera.X11Scale.MAX.toFloat(),
                steps = (com.daryan.tessera.X11Scale.MAX - com.daryan.tessera.X11Scale.MIN) / 25 - 1,
            )
        }
        // The Start menu's and the dock's own sizes, apart from the Linux apps' above.
        val startScale by actions.startMenuScale.collectAsStateWithLifecycle()
        var startShown by remember(startScale) { mutableStateOf(startScale.toFloat()) }
        Labeled(LauncherIcons.Scale, stringResource(R.string.desktop_start_menu_size), "${startShown.roundToInt()}%") {
            Slider(
                value = startShown,
                onValueChange = { startShown = it },
                onValueChangeFinished = { actions.setStartMenuScale(startShown.roundToInt()) },
                valueRange = UI_SCALE_MIN.toFloat()..UI_SCALE_MAX.toFloat(),
                steps = (UI_SCALE_MAX - UI_SCALE_MIN) / 10 - 1,
            )
        }
        val barScale by actions.dockScale.collectAsStateWithLifecycle()
        var barShown by remember(barScale) { mutableStateOf(barScale.toFloat()) }
        Labeled(LauncherIcons.Scale, stringResource(R.string.desktop_dock_size), "${barShown.roundToInt()}%") {
            Slider(
                value = barShown,
                onValueChange = { barShown = it },
                onValueChangeFinished = { actions.setDockScale(barShown.roundToInt()) },
                valueRange = UI_SCALE_MIN.toFloat()..UI_SCALE_MAX.toFloat(),
                steps = (UI_SCALE_MAX - UI_SCALE_MIN) / 10 - 1,
            )
        }
        val autoHide by actions.autoHideDock.collectAsStateWithLifecycle()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .clickable { actions.setAutoHideDock(!autoHide) }.padding(vertical = 4.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.desktop_hide_dock), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.desktop_hide_dock_detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = autoHide, onCheckedChange = actions::setAutoHideDock)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = { onDone(); actions.pickWallpaper() }) { Text(stringResource(R.string.desktop_wallpaper)) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onDone(); actions.openSettings() }) { Text(stringResource(R.string.desktop_settings_button)) }
        }
    }
}

@Composable
private fun Clock(vertical: Boolean) {
    val time by produceState("") {
        val format = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
        while (true) {
            value = format.format(java.util.Date())
            // On the minute, as the status bar's turns.
            delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    Text(
        time,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(end = if (vertical) 0.dp else 4.dp),
    )
}

/** The phone's battery, as its status bar draws it: a small cell filled to the charge. */
@Composable
private fun Battery() {
    val context = LocalContext.current
    val state by produceState<Pair<Int, Boolean>?>(null) {
        fun read(i: Intent?): Pair<Int, Boolean>? {
            i ?: return null
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            return if (level >= 0) level * 100 / scale to charging else null
        }
        // Told when it changes, rather than asking every so often.
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { read(i)?.let { value = it } }
        }
        read(ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED))
            ?.let { value = it }
        awaitDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    val (percent, charging) = state ?: return
    val colors = MaterialTheme.colorScheme
    val fill = when {
        charging -> colors.primary
        percent <= 15 -> colors.error
        else -> colors.onSurface
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(22.dp).height(11.dp).border(1.5.dp, colors.onSurfaceVariant, RoundedCornerShape(3.dp)).padding(2.dp)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(percent / 100f).clip(RoundedCornerShape(1.dp)).background(fill))
        }
        Box(Modifier.width(2.dp).height(5.dp).clip(RoundedCornerShape(topEnd = 1.dp, bottomEnd = 1.dp)).background(colors.onSurfaceVariant))
        Spacer(Modifier.width(4.dp))
        Text("$percent%", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun StartMenu(
    apps: List<PermissionManifest>,
    pins: List<String>,
    /** Opened lately, the latest first. */
    recent: List<PermissionManifest>,
    /** Open when the desktop was last used, while nothing's open yet. */
    reopen: List<PermissionManifest>,
    onReopen: () -> Unit,
    onFiles: () -> Unit,
    onSettings: () -> Unit,
    windows: Int,
    /** Landscape: wider, as tall as the screen allows, more apps to a row. */
    wide: Boolean,
    onLaunch: (PermissionManifest) -> Unit,
    onAddToDesktop: (PermissionManifest) -> Unit,
    onPin: (PermissionManifest, Boolean) -> Unit,
    onDragStart: (PermissionManifest, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onEnd: () -> Unit,
    maxHeight: Dp,
) {
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val categories = remember(apps) { apps.map { it.category }.distinct().sorted() }
    val shown = remember(apps, query, category) {
        searchApps(if (query.isBlank() && category != null) apps.filter { it.category == category } else apps, query)
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        shadowElevation = 16.dp,
        modifier = Modifier.pointerHoverIcon(PointerIcon.Default)
            .widthIn(max = if (wide) 620.dp else 440.dp).fillMaxWidth().heightIn(max = maxHeight)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(28.dp)),
    ) {
        Column(Modifier.padding(if (wide) 12.dp else 16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(if (wide) 44.dp else 52.dp).clip(CircleShape)
                    .background(colors.surfaceContainerHighest).padding(horizontal = 16.dp),
            ) {
                Icon(LauncherIcons.Search, null, tint = colors.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.desktop_search_apps), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { shown.firstOrNull()?.let(onLaunch) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.desktop_clear)) }
                }
            }
            if (query.isBlank() && categories.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    item { FilterChip(selected = category == null, onClick = { category = null }, label = { Text(stringResource(R.string.desktop_all)) }) }
                    items(categories) { c ->
                        FilterChip(selected = category == c, onClick = { category = if (category == c) null else c }, label = { Text(c) })
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }
            if (query.isBlank() && category == null && reopen.isNotEmpty()) {
                Surface(
                    onClick = onReopen,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Icon(LauncherIcons.History, null)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (reopen.size == 1) stringResource(R.string.desktop_reopen_one, reopen[0].name)
                            else pluralStringResource(R.plurals.desktop_reopen_many, reopen.size, reopen.size),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            if (query.isBlank() && category == null && recent.isNotEmpty()) {
                Text(stringResource(R.string.desktop_recent), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                    items(recent, key = { "recent-" + it.id }) { app ->
                        Box(Modifier.width(if (wide) 80.dp else 84.dp)) { CompactAppTile(app) { onLaunch(app) } }
                    }
                }
                Text(stringResource(R.string.desktop_all_apps), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp))
            }
            if (shown.isEmpty()) {
                Text(
                    stringResource(if (apps.isEmpty()) R.string.desktop_no_apps else R.string.desktop_no_match),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (wide) 80.dp else 84.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                items(shown, key = { it.id }) { app ->
                    StartTile(app, pinned = app.id in pins, onLaunch, onAddToDesktop, onPin, onDragStart, onDrag, onDragEnd, onDragCancel)
                }
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(stringResource(R.string.desktop_linux_desktop), style = MaterialTheme.typography.titleSmall)
                    Text(
                        when (windows) {
                            0 -> stringResource(R.string.desktop_nothing_open)
                            else -> pluralStringResource(R.plurals.desktop_windows_open, windows, windows)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onFiles) { Icon(LauncherIcons.Folder, stringResource(R.string.desktop_files)) }
                IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, stringResource(R.string.desktop_settings)) }
                // Two taps, like the window panel's Close: the first asks.
                var armed by rememberArmed()
                TextButton(onClick = { if (armed) onEnd() else armed = true }) {
                    Icon(Icons.Rounded.Close, null, tint = colors.error)
                    Spacer(Modifier.width(6.dp))
                    Text(if (armed) stringResource(R.string.desktop_end_desktop_question) else stringResource(R.string.desktop_end), color = colors.error)
                }
            }
        }
    }
}

/**
 * An app in the Start menu. Hold it for its menu; hold and drag it out, as from a phone's app
 * drawer, onto the desktop for a shortcut or onto the dock to pin it.
 */
@Composable
private fun StartTile(
    app: PermissionManifest,
    pinned: Boolean,
    onLaunch: (PermissionManifest) -> Unit,
    onAddToDesktop: (PermissionManifest) -> Unit,
    onPin: (PermissionManifest, Boolean) -> Unit,
    onDragStart: (PermissionManifest, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val far = with(LocalDensity.current) { 16.dp.toPx() }
    Box(
        Modifier
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .pointerInput(app.id) {
                // Held still, the menu; moved far enough while held, a drag instead.
                var start = Offset.Zero
                var travel = Offset.Zero
                var dragging = false
                detectDragGesturesAfterLongPress(
                    onDragStart = { at ->
                        start = at
                        travel = Offset.Zero
                        dragging = false
                        menu = true
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        if (dragging) {
                            onDrag(amount)
                        } else {
                            travel += amount
                            if (travel.getDistance() > far) {
                                dragging = true
                                menu = false
                                onDragStart(app, origin + start + travel)
                            }
                        }
                    },
                    onDragEnd = { if (dragging) onDragEnd() },
                    onDragCancel = { if (dragging) onDragCancel() },
                )
            },
    ) {
        CompactAppTile(app) { onLaunch(app) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(16.dp)) {
            MenuTitle(app.name)
            DropdownMenuItem(text = { Text(stringResource(R.string.action_open)) }, onClick = { menu = false; onLaunch(app) })
            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_add_to_desktop)) }, onClick = { menu = false; onAddToDesktop(app) })
            DropdownMenuItem(text = { Text(stringResource(if (pinned) R.string.desktop_unpin_from_dock else R.string.desktop_pin_to_dock)) }, onClick = { menu = false; onPin(app, !pinned) })
        }
    }
}

/**
 * Every window, on every workspace, as cards over a dimmed desktop (Android's Recents, for the
 * desktop): tap one to bring it up, close it from its card, hold it to send it to another
 * workspace or snap it.
 */
@Composable
private fun Overview(
    windows: List<XWindow>,
    active: Long,
    workspace: Int,
    workspaces: Int,
    apps: List<PermissionManifest>,
    actions: DesktopActions,
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val windowFallback = stringResource(R.string.desktop_window)
    Box(
        Modifier.fillMaxSize()
            .pointerHoverIcon(PointerIcon.Default)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(24.dp),
    ) {
        if (windows.isEmpty()) {
            Text(stringResource(R.string.desktop_no_windows), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.align(Alignment.Center))
            return@Box
        }
        val groups = (0 until maxOf(1, workspaces)).map { n -> n to windows.filter { it.desktop == n || (n == 0 && it.desktop == -1) } }
            .filter { it.second.isNotEmpty() }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 220.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            groups.forEach { (n, list) ->
                if (workspaces > 1) {
                    item(key = "ws-$n", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Text(
                            if (n == workspace) stringResource(R.string.desktop_desktop_label_current, n + 1)
                            else stringResource(R.string.desktop_desktop_label, n + 1),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                        )
                    }
                }
                items(list, key = { it.id }) { w ->
                    WindowCard(w, appForWindow(w, apps, windowFallback), focused = w.id == active && !w.hidden, workspaces, actions) {
                        if (w.desktop >= 0 && w.desktop != workspace) actions.showWorkspace(w.desktop)
                        actions.activate(w.id)
                        onDone()
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowCard(
    window: XWindow,
    app: PermissionManifest,
    focused: Boolean,
    workspaces: Int,
    actions: DesktopActions,
    onOpen: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val (container, onContainer) = appColors(app)
    Box {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (focused) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = if (focused) colors.onPrimaryContainer else colors.onSurface,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .combinedClickable(onClickLabel = window.title.ifBlank { app.name }, onClick = onOpen, onLongClick = { menu = true }),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(appShape(app)).background(container), contentAlignment = Alignment.Center) {
                        AppGlyph(app, 20.dp, onContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(app.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { actions.close(window.id) }) { Icon(Icons.Rounded.Close, stringResource(R.string.action_close)) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    window.title.ifBlank { app.name },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.heightIn(min = 40.dp),
                )
                if (window.hidden) {
                    Text(stringResource(R.string.desktop_minimized), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(16.dp)) {
            MenuTitle(window.title.ifBlank { app.name })
            DropdownMenuItem(text = { Text(stringResource(if (window.maximized) R.string.desktop_restore else R.string.desktop_maximize)) }, onClick = { menu = false; actions.toggleMaximize(window.id) })
            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_left_half)) }, onClick = { menu = false; actions.snap(window.id, left = true) })
            DropdownMenuItem(text = { Text(stringResource(R.string.desktop_right_half)) }, onClick = { menu = false; actions.snap(window.id, left = false) })
            if (workspaces > 1) {
                HorizontalDivider()
                (0 until workspaces).filter { it != window.desktop }.forEach { n ->
                    DropdownMenuItem(text = { Text(stringResource(R.string.desktop_move_to_desktop, n + 1)) }, onClick = { menu = false; actions.moveToWorkspace(window.id, n) })
                }
            }
        }
    }
}

/** How long a hiding dock stays out after it was brought back or last touched. */
private const val DOCK_SHOWN_MS = 4_000L

/** The Start menu's and the dock's sizes run from 70 to 150 percent, in tens. */
const val UI_SCALE_MIN = 70
private const val QUICK_HINT_HANDOFF_MS = 200L
const val UI_SCALE_MAX = 150

/** Draws [content] [factor] times its size: text, spacing and touch targets alike. */
@Composable
private fun Scaled(factor: Float, content: @Composable () -> Unit) {
    // Always through the provider: dropping it at 100% would rebuild what's inside, open menus too.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * factor, density.fontScale), content = content)
}
/** How wide the strip along a hidden dock's edge is, to bring it back from. */
private val DOCK_EDGE = 12.dp
