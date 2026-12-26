// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.daryan.tessera.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daryan.tessera.R
import com.daryan.tessera.MouseButton
import com.daryan.tessera.ScaleRestart
import com.daryan.tessera.BackAction
import com.daryan.tessera.TitleBars
import com.daryan.tessera.TouchMode
import com.daryan.tessera.UsbState
import com.daryan.tessera.X11Actions
import com.daryan.tessera.X11Scale
import com.daryan.tessera.container.RunningSession
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class Page { MAIN, KEYS, INPUT, SCALE, CAST, USB }

private val PANEL_WIDTH = 272.dp
/** In landscape the screen is short: a wider panel, so the tiles fit in fewer rows. */
private val PANEL_WIDTH_LANDSCAPE = 520.dp
private val HANDLE_WIDTH = 28.dp
private val HANDLE_HEIGHT = 120.dp
private const val HANDLE_PREFS = "x11_overlay"
private const val KEY_LEFT = "handle_left"
private const val KEY_ALONG = "handle_along"

/**
 * Game-mode style controls over a GUI app's window: swipe in from the handle on the screen's
 * edge to pull out a panel of what a phone lacks (right click, keys, a keyboard key) and the
 * app's settings. Hold the handle to move it up or down either edge; it stays where it's put.
 * Closed, only the handle strip takes touches; the rest go to the app.
 */
@Composable
fun X11Overlay(session: RunningSession?, actions: X11Actions) {
    // While the window is cast to another display, the phone is its trackpad.
    val cast by actions.cast.collectAsStateWithLifecycle()
    cast?.let { return TrackpadScreen(it, actions) }
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val prefs = LocalContext.current.getSharedPreferences(HANDLE_PREFS, Context.MODE_PRIVATE)
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val panelWidth = if (landscape) PANEL_WIDTH_LANDSCAPE else PANEL_WIDTH
    val widthPx = with(density) { panelWidth.toPx() }
    // 0 = closed (off screen past the edge), 1 = fully open.
    val open = remember { Animatable(0f) }
    var page by remember { mutableStateOf(Page.MAIN) }
    var controls by remember { mutableStateOf(actions.gameControls()) }
    // Where the handle sits: which edge, and how far down it (0 = top, 1 = bottom).
    var onLeft by remember { mutableStateOf(prefs.getBoolean(KEY_LEFT, false)) }
    var along by remember { mutableFloatStateOf(prefs.getFloat(KEY_ALONG, 0.4f)) }
    // While it's being moved: where the finger has taken it, in px from the top left.
    var moving by remember { mutableStateOf<Offset?>(null) }
    // The handle stands out from what's behind it: dark over a bright app, light over a dark one.
    var handleArea by remember { mutableStateOf<android.graphics.Rect?>(null) }
    var overBright by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            handleArea?.let { area ->
                actions.brightnessBehind(area) { b ->
                    // Some leeway either way, so a mid-grey background doesn't make it flicker.
                    if (b > 0.62f) overBright = true else if (b < 0.48f) overBright = false
                }
            }
            kotlinx.coroutines.delay(500)
        }
    }
    val pillColor by animateColorAsState(if (overBright) Color.Black else Color.White, motion.defaultEffectsSpec(), label = "pill")
    // A thin edge in the other color keeps it visible even where the sample is wrong or missing.
    val pillEdge by animateColorAsState(if (overBright) Color.White else Color.Black, motion.defaultEffectsSpec(), label = "pillEdge")

    fun settle(toOpen: Boolean) = scope.launch {
        open.animateTo(if (toOpen) 1f else 0f, motion.defaultSpatialSpec())
        if (!toOpen) page = Page.MAIN
    }
    fun run(action: () -> Unit) {
        settle(false)
        action()
    }
    // One drag handler for the handle and the panel: follow the finger, then spring. Pulling
    // away from the handle's edge opens.
    val dragToOpen = Modifier.pointerInput(onLeft, widthPx) {
        detectHorizontalDragGestures(
            onDragEnd = { settle(open.value > 0.4f) },
            onDragCancel = { settle(open.value > 0.4f) },
        ) { change, dx ->
            change.consume()
            val away = if (onLeft) dx else -dx
            scope.launch { open.snapTo((open.value + away / widthPx).coerceIn(0f, 1f)) }
        }
    }
    BackHandler(enabled = open.value > 0f) { settle(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Under the handle and the panel, so both stay in reach.
        if (controls) GameControls(actions)
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val handleW = with(density) { HANDLE_WIDTH.toPx() }
        val handleH = with(density) { HANDLE_HEIGHT.toPx() }

        // Tap outside to close; only present while the panel is out.
        if (open.value > 0f) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = open.value }
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { settle(false) },
            )
        }

        // The handle: a slim pill on the edge, with a wider invisible strip to grab. Hold it to
        // move it; let go and it snaps to the nearer edge. Its edge is the screen's left or
        // right, as fingers move, so it and the panel are placed with absolute (never mirrored)
        // offsets and alignments, in a right-to-left language too (#49).
        val drag = moving
        val x = drag?.x ?: if (onLeft) 0f else w - handleW
        val y = drag?.y ?: (along * (h - handleH))
        Box(
            contentAlignment = if (onLeft) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight,
            modifier = Modifier
                // From the screen's left: a Box starts its children on the right in RTL.
                .align(AbsoluteAlignment.TopLeft)
                .absoluteOffset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .width(HANDLE_WIDTH)
                .height(HANDLE_HEIGHT)
                .onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    handleArea = android.graphics.Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                }
                .graphicsLayer {
                    alpha = 1f - open.value
                    val grow = if (drag != null) 1.25f else 1f
                    scaleX = grow
                    scaleY = grow
                }
                .then(dragToOpen)
                .pointerInput(onLeft, w, h) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            moving = Offset(if (onLeft) 0f else w - handleW, along * (h - handleH))
                        },
                        onDragEnd = {
                            moving?.let { m ->
                                onLeft = m.x + handleW / 2 < w / 2
                                along = (m.y / (h - handleH)).coerceIn(0f, 1f)
                                prefs.edit().putBoolean(KEY_LEFT, onLeft).putFloat(KEY_ALONG, along).apply()
                            }
                            moving = null
                        },
                        onDragCancel = { moving = null },
                    ) { change, amount ->
                        change.consume()
                        moving = moving?.let {
                            Offset((it.x + amount.x).coerceIn(0f, w - handleW), (it.y + amount.y).coerceIn(0f, h - handleH))
                        }
                    }
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { settle(true) },
        ) {
            Box(
                Modifier.padding(horizontal = 4.dp).width(if (drag != null) 7.dp else 5.dp).height(56.dp).clip(CircleShape)
                    .background(pillColor.copy(alpha = if (drag != null) 0.9f else 0.7f))
                    .border(1.dp, pillEdge.copy(alpha = 0.45f), CircleShape),
            )
        }

        // The panel, sliding in from the handle's edge with the drag.
        if (open.value > 0f) {
            val corner = 32.dp
            Surface(
                shape = if (onLeft) AbsoluteRoundedCornerShape(topRight = corner, bottomRight = corner)
                else AbsoluteRoundedCornerShape(topLeft = corner, bottomLeft = corner),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                // Not derived from the color: it's a translucent copy, which matches no role.
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(if (onLeft) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .width(panelWidth)
                    .fillMaxHeight(if (landscape) 0.94f else 0.82f)
                    .absoluteOffset {
                        val hidden = ((1f - open.value) * widthPx).roundToInt()
                        IntOffset(if (onLeft) -hidden else hidden, 0)
                    }
                    .then(dragToOpen)
                    .pointerHoverIcon(PointerIcon.Default),
            ) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val forward = targetState != Page.MAIN
                        (slideInHorizontally(motion.defaultSpatialSpec()) { if (forward) it else -it } + fadeIn(motion.defaultEffectsSpec()))
                            .togetherWith(slideOutHorizontally(motion.fastSpatialSpec()) { if (forward) -it else it } + fadeOut(motion.fastEffectsSpec()))
                    },
                    label = "page",
                ) { p ->
                    // Scrolls when it doesn't fit, as in landscape.
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        when (p) {
                            Page.MAIN -> MainPage(
                                session, actions, perRow = if (landscape) 6 else 3, onPage = { page = it }, run = ::run,
                                controls = controls,
                                onControls = { on ->
                                    actions.setGameControls(on)
                                    controls = on
                                },
                            )
                            Page.SCALE -> SubPage(stringResource(R.string.x11overlay_scale), onBack = { page = Page.MAIN }) { ScalePage(actions, desktop = session?.app?.desktop == true) }
                            Page.KEYS -> SubPage(stringResource(R.string.x11overlay_keys), onBack = { page = Page.MAIN }) { KeysPage(actions) }
                            Page.INPUT -> SubPage(stringResource(R.string.x11overlay_input_mode), onBack = { page = Page.MAIN }) { InputPage(actions) }
                            Page.CAST -> SubPage(stringResource(R.string.x11overlay_cast), onBack = { page = Page.MAIN }) { CastPage(actions, ::run) }
                            Page.USB -> SubPage(stringResource(R.string.x11overlay_usb_devices), onBack = { page = Page.MAIN }) { UsbPage(session, actions, ::run) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainPage(
    session: RunningSession?,
    actions: X11Actions,
    perRow: Int,
    onPage: (Page) -> Unit,
    run: (() -> Unit) -> Unit,
    controls: Boolean,
    onControls: (Boolean) -> Unit,
) {
    Text(session?.app?.name ?: stringResource(R.string.linux_window_label), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(stringResource(R.string.x11overlay_subtitle, session?.backend ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(20.dp))
    FlowRow(
        maxItemsInEachRow = perRow,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Tile(LauncherIcons.Keyboard, stringResource(R.string.x11overlay_keyboard)) { run(actions::toggleKeyboard) }
        Tile(LauncherIcons.Mouse, stringResource(R.string.x11overlay_right_click)) { run { actions.click(MouseButton.RIGHT) } }
        Tile(LauncherIcons.Mouse, stringResource(R.string.x11overlay_middle_click)) { run { actions.click(MouseButton.MIDDLE) } }
        Tile(LauncherIcons.Keyboard, stringResource(R.string.x11overlay_keys)) { onPage(Page.KEYS) }
        Tile(LauncherIcons.Gamepad, stringResource(if (controls) R.string.x11overlay_hide_game_controls else R.string.x11overlay_game_controls)) { run { onControls(!controls) } }
        Tile(LauncherIcons.Mouse, stringResource(R.string.x11overlay_input_mode)) { onPage(Page.INPUT) }
        Tile(LauncherIcons.Scale, stringResource(R.string.x11overlay_scale)) { onPage(Page.SCALE) }
        Tile(LauncherIcons.Cast, stringResource(R.string.x11overlay_cast)) { onPage(Page.CAST) }
        Tile(LauncherIcons.Usb, stringResource(R.string.x11overlay_usb)) { onPage(Page.USB) }
        if (session != null) Tile(Icons.Rounded.Lock, stringResource(R.string.x11overlay_permissions)) { run { actions.openPermissions(session.app.id) } }
        Tile(Icons.Rounded.Settings, stringResource(R.string.x11overlay_display)) { run(actions::displaySettings) }
        // Two taps, like End task: the first turns the label into "Sure?".
        var closeArmed by rememberArmed()
        Tile(Icons.Rounded.Close, stringResource(R.string.action_close), danger = true, armed = closeArmed) {
            if (closeArmed) run { actions.close(session?.session?.id) } else closeArmed = true
        }
    }
}

@Composable
private fun Tile(icon: ImageVector, label: String, danger: Boolean = false, armed: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<androidx.compose.ui.graphics.Color>()
    // Armed (one tap from going ahead), a danger tile deepens to the full error color.
    val circle by animateColorAsState(
        when { armed -> c.error; danger -> c.errorContainer; else -> c.secondaryContainer }, effects, label = "tileCircle",
    )
    val glyph by animateColorAsState(
        when { armed -> c.onError; danger -> c.onErrorContainer; else -> c.onSecondaryContainer }, effects, label = "tileGlyph",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).clip(CircleShape).background(circle),
        ) {
            Icon(icon, null, tint = glyph)
        }
        Spacer(Modifier.height(6.dp))
        if (danger) ConfirmLabel(armed, label, MaterialTheme.typography.labelMedium)
        else Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/**
 * The app's scale: bigger draws everything larger on a smaller X screen. The app resizes while
 * the slider moves (a little behind it, so it isn't resized on every step), and keeps the value.
 * That stretching is what makes it soft, so the page asks; the answer is to restart the app at
 * full resolution, where it draws at the window's size and enlarges itself. The slider still
 * works live then, stretching what it draws, but only until the app closes unless it's applied
 * by restarting at the new size. A desktop always stretches (it scales its own title bars and dock).
 */
@Composable
private fun ScalePage(actions: X11Actions, desktop: Boolean) {
    val default = remember { actions.defaultScale() }
    // The size the running app enlarges itself to, when it's at full resolution.
    val applied = remember { actions.runningUiScale() }
    val reset = applied ?: default
    var value by remember { mutableFloatStateOf(actions.scale().toFloat()) }
    val percent = (value / 10).roundToInt() * 10
    LaunchedEffect(percent) {
        kotlinx.coroutines.delay(120)
        if (percent != actions.scale()) actions.setScale(percent)
    }
    Text(
        stringResource(
            if (applied == null) R.string.x11overlay_scale_note
            else R.string.x11overlay_scale_note_applied
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(16.dp))
    Text("$percent%", style = MaterialTheme.typography.headlineSmall)
    androidx.compose.material3.Slider(
        value = value,
        onValueChange = { value = it },
        valueRange = X11Scale.minLive(applied).toFloat()..X11Scale.MAX.toFloat(),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.x11overlay_smaller), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.x11overlay_bigger), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(12.dp))
    FilledTonalButton(
        onClick = {
            value = reset.toFloat()
            actions.setScale(null)
        },
        enabled = percent != reset,
    ) { Text(if (applied == null) stringResource(R.string.x11overlay_default_percent, default) else stringResource(R.string.x11overlay_applied_percent, applied)) }
    if (desktop) return TitleBarChoices(actions)
    Spacer(Modifier.height(16.dp))
    FullscreenSwitch(actions)
    Spacer(Modifier.height(16.dp))
    if (applied == null) {
        BlurryHint(percent, actions)
    } else {
        if (percent != applied) {
            Text(
                stringResource(R.string.x11overlay_blurry_note),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            ApplyScale(percent, actions)
        }
        TextButton(onClick = { actions.restartAtScale(percent, ScaleRestart.STRETCHED) }) {
            Text(stringResource(R.string.x11overlay_restart_live_only))
        }
    }
}

/** Whether the app always takes the whole screen; a window that asks for it gets it anyway (#48). */
@Composable
private fun FullscreenSwitch(actions: X11Actions) {
    var on by remember { mutableStateOf(actions.alwaysFullscreen()) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable { on = !on; actions.setAlwaysFullscreen(on) }.padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.x11overlay_always_fullscreen), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.x11overlay_always_fullscreen_detail),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Switch(checked = on, onCheckedChange = { on = it; actions.setAlwaysFullscreen(it) })
    }
}

/** How tall a desktop's window title bars are, whatever its scale (#57). */
@Composable
private fun TitleBarChoices(actions: X11Actions) {
    var current by remember { mutableStateOf(actions.titleBars()) }
    Spacer(Modifier.height(20.dp))
    Text(stringResource(R.string.x11overlay_title_bars), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(
        stringResource(R.string.x11overlay_title_bars_detail),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
    TitleBars.entries.forEach { bars ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .clickable { current = bars; actions.setTitleBars(bars) }.padding(vertical = 6.dp),
        ) {
            RadioButton(selected = current == bars, onClick = null, modifier = Modifier.padding(end = 8.dp))
            Column {
                Text(titleBarsLabel(bars), style = MaterialTheme.typography.titleSmall)
                if (bars.dp == null) Text(
                    stringResource(R.string.x11overlay_title_bars_own_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Asks about the blur a stretched screen has, and offers the way out. At 100% nothing is
 * stretched; "No" lasts until the page opens again, so the way out can always be found.
 */
@Composable
private fun BlurryHint(percent: Int, actions: X11Actions) {
    var blurry by remember { mutableStateOf<Boolean?>(null) }
    if (percent == 100 || blurry == false) return
    Text(stringResource(R.string.x11overlay_blurry_question), style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(4.dp))
    if (blurry == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { blurry = true }) { Text(stringResource(R.string.x11overlay_yes)) }
            TextButton(onClick = { blurry = false }) { Text(stringResource(R.string.x11overlay_no)) }
        }
        return
    }
    Text(
        stringResource(R.string.x11overlay_blurry_detail),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    ApplyScale(percent, actions)
}

/** Applies [percent] by restarting the app, which it can't do running: for good or for this session. */
@Composable
private fun ApplyScale(percent: Int, actions: X11Actions) {
    Text(
        stringResource(R.string.x11overlay_apply_warning),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    FilledTonalButton(
        onClick = { actions.restartAtScale(percent, ScaleRestart.ALWAYS) },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.x11overlay_restart_keep, percent)) }
    TextButton(
        onClick = { actions.restartAtScale(percent, ScaleRestart.THIS_SESSION) },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.x11overlay_restart_session, percent)) }
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
    Spacer(Modifier.height(8.dp))
    content()
}

@Composable
private fun KeysPage(actions: X11Actions) {
    Text(
        stringResource(R.string.x11overlay_keys_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        X11Actions.SHORTCUTS.forEach { (label, codes) ->
            FilledTonalButton(onClick = { actions.keys(*codes) }) { Text(label) }
        }
    }
}

@Composable
private fun InputPage(actions: X11Actions) {
    // Each app keeps the mode picked here; the launcher's menu sets the one the others use.
    var own by remember { mutableStateOf(actions.ownTouchMode()) }
    key(own) {
        InputChoices(
            mode = actions.touchMode(),
            onMode = { actions.setTouchMode(it); own = true },
            longPress = actions.longPressRightClick(),
            onLongPress = actions::setLongPressRightClick,
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(
            stringResource(if (own) R.string.x11overlay_own_mode else R.string.x11overlay_own_mode_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (own) TextButton(onClick = { actions.resetTouchMode(); own = false }) { Text(stringResource(R.string.x11overlay_same_as_other_apps)) }
    }
    Spacer(Modifier.height(16.dp))
    AutoKeyboardSwitch(actions)
    Spacer(Modifier.height(16.dp))
    BackChoices(actions)
}

/** Whether the keyboard opens by itself in this app's text fields (#56). */
@Composable
private fun AutoKeyboardSwitch(actions: X11Actions) {
    var on by remember { mutableStateOf(actions.autoKeyboard()) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable { on = !on; actions.setAutoKeyboard(on) }.padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.x11overlay_auto_keyboard), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(if (on) R.string.x11overlay_auto_keyboard_on else R.string.x11overlay_auto_keyboard_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Switch(checked = on, onCheckedChange = { on = it; actions.setAutoKeyboard(it) })
    }
}

/** What the phone's Back button does in this app (#40). A keyboard that's up still closes first. */
@Composable
private fun BackChoices(actions: X11Actions) {
    var current by remember { mutableStateOf(actions.backAction()) }
    Text(stringResource(R.string.x11overlay_back_button), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(
        stringResource(R.string.x11overlay_back_button_detail),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
    BackAction.entries.forEach { a ->
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .clickable { current = a; actions.setBackAction(a) }.padding(vertical = 8.dp),
        ) {
            RadioButton(selected = current == a, onClick = null, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
            Column {
                Text(backActionLabel(a), style = MaterialTheme.typography.titleSmall)
                Text(backActionDetail(a), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * The input modes and the long-press switch; in a window's panel and the launcher's side
 * menu alike. Holds its own copy so a tap shows at once; the settings apply live.
 */
@Composable
fun InputChoices(mode: TouchMode, onMode: (TouchMode) -> Unit, longPress: Boolean, onLongPress: (Boolean) -> Unit) {
    var current by remember { mutableStateOf(mode) }
    var hold by remember { mutableStateOf(longPress) }
    TouchMode.entries.forEach { m ->
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .clickable { current = m; onMode(m) }.padding(vertical = 8.dp),
        ) {
            RadioButton(selected = current == m, onClick = null, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
            Column {
                Text(touchModeLabel(m), style = MaterialTheme.typography.titleSmall)
                Text(touchModeDetail(m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable { hold = !hold; onLongPress(hold) }.padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.x11overlay_touch_hold_right_click), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(
                    if (current == TouchMode.DIRECT) R.string.x11overlay_touch_hold_detail_direct
                    else R.string.x11overlay_touch_hold_detail_other
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Switch(checked = hold, onCheckedChange = { hold = it; onLongPress(it) })
    }
}

/**
 * Casting the app to another display: the ones connected now (a TV or monitor on a cable, a
 * wireless display once Android has connected it), and the way to connect a wireless one.
 */
@Composable
private fun CastPage(actions: X11Actions, run: (() -> Unit) -> Unit) {
    val targets by actions.castTargets.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.x11overlay_cast_detail),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    if (targets.isEmpty()) {
        Text(
            stringResource(R.string.x11overlay_no_displays),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    targets.forEach { t ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(colors.secondaryContainer)
                .clickable { run { actions.startCast(t.displayId) } }
                .padding(12.dp),
        ) {
            Icon(LauncherIcons.Monitor, null, tint = colors.onSecondaryContainer)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(t.name, style = MaterialTheme.typography.titleSmall, color = colors.onSecondaryContainer)
                Text(t.detail, style = MaterialTheme.typography.bodySmall, color = colors.onSecondaryContainer.copy(alpha = 0.8f))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    Spacer(Modifier.height(8.dp))
    FilledTonalButton(onClick = actions::wirelessDisplays, modifier = Modifier.fillMaxWidth()) {
        Icon(LauncherIcons.Cast, null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.x11overlay_connect_wireless))
    }
}

/** The USB devices plugged into the phone, and whether this app may use each one. */
@Composable
private fun UsbPage(session: RunningSession?, actions: X11Actions, run: (() -> Unit) -> Unit) {
    val devices by actions.usbDevices.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    if (devices.isEmpty()) {
        Text(
            stringResource(R.string.x11overlay_usb_empty),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    devices.forEach { d ->
        val shared = d.state != UsbState.NOT_SHARED
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .background(if (d.state == UsbState.IN_USE) colors.primaryContainer else colors.surfaceContainerHighest),
            ) {
                Icon(LauncherIcons.Usb, null, tint = if (d.state == UsbState.IN_USE) colors.onPrimaryContainer else colors.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(d.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(usbStateLabel(d.state), style = MaterialTheme.typography.bodySmall, color = if (shared) colors.primary else colors.onSurfaceVariant)
                Text(d.detail, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (session != null) {
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(onClick = { run { actions.openPermissions(session.app.id) } }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.x11overlay_share_devices))
        }
    }
}

@Composable
private fun titleBarsLabel(bars: TitleBars): String = stringResource(
    when (bars) {
        TitleBars.SMALL -> R.string.x11overlay_title_bars_small
        TitleBars.MEDIUM -> R.string.x11overlay_title_bars_medium
        TitleBars.LARGE -> R.string.x11overlay_title_bars_large
        TitleBars.OWN -> R.string.x11overlay_title_bars_own
    }
)

@Composable
private fun backActionLabel(action: BackAction): String = stringResource(
    when (action) {
        BackAction.KEYBOARD -> R.string.x11overlay_back_keyboard
        BackAction.ESCAPE -> R.string.x11overlay_back_escape
        BackAction.BROWSER_BACK -> R.string.x11overlay_back_browser_back
        BackAction.MOUSE_BACK -> R.string.x11win_back_mouse
    }
)

@Composable
private fun backActionDetail(action: BackAction): String = stringResource(
    when (action) {
        BackAction.KEYBOARD -> R.string.x11overlay_back_keyboard_detail
        BackAction.ESCAPE -> R.string.x11overlay_back_escape_detail
        BackAction.BROWSER_BACK -> R.string.x11overlay_back_browser_back_detail
        BackAction.MOUSE_BACK -> R.string.x11win_back_mouse_detail
    }
)

@Composable
private fun touchModeLabel(mode: TouchMode): String = stringResource(
    when (mode) {
        TouchMode.DIRECT -> R.string.x11overlay_touch_direct
        TouchMode.TOUCHPAD -> R.string.x11overlay_touch_touchpad
        TouchMode.SIMULATED -> R.string.x11overlay_touch_simulated
    }
)

@Composable
private fun touchModeDetail(mode: TouchMode): String = stringResource(
    when (mode) {
        TouchMode.DIRECT -> R.string.x11overlay_touch_direct_detail
        TouchMode.TOUCHPAD -> R.string.x11overlay_touch_touchpad_detail
        TouchMode.SIMULATED -> R.string.x11overlay_touch_simulated_detail
    }
)

@Composable
private fun usbStateLabel(state: UsbState): String = stringResource(
    when (state) {
        UsbState.IN_USE -> R.string.x11overlay_usb_shared
        UsbState.NEXT_LAUNCH -> R.string.x11overlay_usb_next_launch
        UsbState.NOT_SHARED -> R.string.x11overlay_usb_not_shared
    }
)
