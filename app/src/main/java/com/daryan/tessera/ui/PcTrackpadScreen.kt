@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.draw.clip
import android.content.pm.PackageManager
import android.os.Build
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.daryan.tessera.R
import com.daryan.tessera.X11Actions
import com.daryan.tessera.input.InputSink
import com.daryan.tessera.input.PcInput
import com.daryan.tessera.input.PcLink
import com.daryan.tessera.input.PcSettings

/**
 * The phone as a mouse and keyboard for a PC: the same trackpad the cast screen uses, pointed at
 * a USB or Bluetooth HID sink instead of an app's X server.
 *
 * Almost all of the screen is the pad. The transport is two chips in the top bar, the keys a
 * phone keyboard lacks are one short scrolling row, and typing is a single compact field —
 * Android hands an app the characters its keyboard produced rather than key presses, so there has
 * to be somewhere for them to land.
 */
@Composable
fun PcTrackpadScreen(su: String?, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val pc = remember { PcInput(context, su) }
    val settings = remember { PcSettings.of(context) }
    var showSettings by remember { mutableStateOf(false) }
    val sink = pc.sink
    // Being a Bluetooth keyboard needs Nearby devices, a runtime permission: declaring it in the
    // manifest is not enough, and without it the HID profile throws rather than refusing politely.
    val needsNearby = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        ContextCompat.checkSelfPermission(context, NEARBY) != PackageManager.PERMISSION_GRANTED
    val askNearby = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[NEARBY] == true) pc.startBluetooth()
        else pc.note(context.getString(R.string.pctrackpad_bluetooth_permission_denied))
    }
    // A PC finds the phone only while it's discoverable, which Android asks the user about.
    val askVisible = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_CANCELED) pc.stayedHidden()
    }
    fun makeVisible() = runCatching {
        askVisible.launch(
            Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, DISCOVERABLE_SECONDS),
        )
    }
    LaunchedEffect(pc.wantsDiscoverable) {
        if (pc.wantsDiscoverable) {
            pc.wantsDiscoverable = false
            makeVisible()
        }
    }
    val typing = remember { FocusRequester() }
    // The keyboard was never asked for, so it only appeared if the field was tapped.
    LaunchedEffect(sink, settings.autoKeyboard) {
        if (sink != null && settings.autoKeyboard) runCatching { typing.requestFocus() }
    }
    val back = rememberBackSwipe(onBack = onClose)
    // Leaving the screen gives Android its USB gadget back; nothing is left half-configured.
    DisposableEffect(Unit) { onDispose { pc.stop() } }
    // And opening it takes off what a run that died left on.
    LaunchedEffect(Unit) { pc.cleanUp(scope) }

    Surface(color = colors.surfaceContainerLowest, modifier = Modifier.fillMaxSize().backSwipePage(back)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // One compact bar: what it is, how it's connected, and the way out.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(LauncherIcons.Mouse, null, Modifier.size(20.dp), tint = colors.primary)
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = pc.link == PcLink.USB,
                    onClick = { if (pc.link == PcLink.USB) pc.stop() else pc.startUsb(scope) },
                    enabled = pc.usbSupported || pc.link == PcLink.USB,
                    label = { Text(stringResource(R.string.pctrackpad_usb), style = MaterialTheme.typography.labelMedium) },
                )
                Spacer(Modifier.width(6.dp))
                FilterChip(
                    selected = pc.link == PcLink.BLUETOOTH,
                    onClick = {
                        when {
                            pc.link == PcLink.BLUETOOTH -> pc.stop()
                            needsNearby -> askNearby.launch(arrayOf(NEARBY))
                            else -> pc.startBluetooth()
                        }
                    },
                    enabled = pc.bluetoothSupported || pc.link == PcLink.BLUETOOTH,
                    label = { Text(stringResource(R.string.pctrackpad_bluetooth), style = MaterialTheme.typography.labelMedium) },
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Rounded.Settings, stringResource(R.string.pctrackpad_settings), Modifier.size(20.dp))
                }
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.action_done), Modifier.size(20.dp)) }
            }

            // Whatever there is to say, in one line: progress, a refusal, or the PC's name.
            val defaultNote = when (pc.link) {
                PcLink.USB -> stringResource(R.string.pctrackpad_note_usb)
                PcLink.BLUETOOTH -> stringResource(R.string.pctrackpad_note_bluetooth)
                PcLink.OFF -> stringResource(R.string.pctrackpad_note_off)
            }
            val note = pc.host ?: pc.status.ifBlank { defaultNote }
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 6.dp),
            )

            if (sink == null) {
                // No pad at all rather than one that goes nowhere.
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.pctrackpad_not_connected),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            } else if (pc.link == PcLink.BLUETOOTH && pc.host == null) {
                // Registered, but no PC yet: the ways to get one, rather than a pad going nowhere.
                BluetoothConnect(pc, onMakeVisible = { makeVisible() }, Modifier.weight(1f).fillMaxWidth())
            } else {
                // The pad takes everything that is left.
                TrackpadSurface(
                    sink,
                    Modifier.weight(1f).fillMaxWidth(),
                    scrollScale = PC_SCROLL * settings.scrollSpeed,
                    pointerScale = settings.pointerSpeed,
                    naturalScroll = settings.naturalScroll,
                    pinchZoom = settings.pinchZoom,
                    pinchScale = settings.pinchSpeed,
                )
                Spacer(Modifier.height(8.dp))
                KeyRow(sink)
                Spacer(Modifier.height(8.dp))
                TypeField(sink, typing)
            }
        }
    }

    if (showSettings) PcSettingsDialog(settings) { showSettings = false }
}

/**
 * Getting a PC onto the Bluetooth keyboard: a new PC pairs with the phone while it's visible; a
 * PC paired before is connected to from here, since it rarely reaches out by itself.
 */
@SuppressLint("MissingPermission")
@Composable
private fun BluetoothConnect(pc: PcInput, onMakeVisible: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(color = colors.secondaryContainer, shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(stringResource(R.string.pctrackpad_new_pc), style = MaterialTheme.typography.titleSmall, color = colors.onSecondaryContainer)
                Text(
                    stringResource(R.string.pctrackpad_new_pc_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSecondaryContainer,
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = onMakeVisible) { Text(stringResource(R.string.pctrackpad_make_visible)) }
            }
        }
        if (pc.pairedPcs.isNotEmpty()) {
            Text(stringResource(R.string.pctrackpad_paired_computers), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            pc.pairedPcs.forEach { device ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        runCatching { device.name }.getOrNull() ?: device.address,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { pc.connect(device) }) { Text(stringResource(R.string.pctrackpad_connect)) }
                }
            }
        }
    }
}

/**
 * What the pad does, left to the person using it: speeds, which way scrolling goes, whether two
 * fingers zoom, and whether the keyboard shows itself.
 */
@Composable
private fun PcSettingsDialog(settings: PcSettings, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pctrackpad_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SpeedSlider(stringResource(R.string.pctrackpad_pointer_speed), settings.pointerSpeed) { settings.pointerSpeed = it }
                SpeedSlider(stringResource(R.string.pctrackpad_scroll_speed), settings.scrollSpeed) { settings.scrollSpeed = it }
                SpeedSlider(stringResource(R.string.pctrackpad_zoom_speed), settings.pinchSpeed) { settings.pinchSpeed = it }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                SettingSwitch(
                    stringResource(R.string.pctrackpad_natural_scroll),
                    stringResource(R.string.pctrackpad_natural_scroll_detail),
                    settings.naturalScroll,
                ) { settings.naturalScroll = it }
                SettingSwitch(
                    stringResource(R.string.pctrackpad_pinch_zoom),
                    stringResource(R.string.pctrackpad_pinch_zoom_detail),
                    settings.pinchZoom,
                ) { settings.pinchZoom = it }
                SettingSwitch(
                    stringResource(R.string.pctrackpad_open_keyboard),
                    stringResource(R.string.pctrackpad_open_keyboard_detail),
                    settings.autoKeyboard,
                ) { settings.autoKeyboard = it }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
}

@Composable
private fun SpeedSlider(label: String, value: Float, onValue: (Float) -> Unit) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                // One decimal is as much as anyone needs to see.
                stringResource(R.string.pctrackpad_speed_value, ((value * 10).toInt() / 10f).toString()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value,
            onValueChange = onValue,
            valueRange = PcSettings.MIN_SPEED..PcSettings.MAX_SPEED,
        )
    }
}

@Composable
private fun SettingSwitch(title: String, detail: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

/** The keys a phone keyboard hasn't got, small enough that a row of them is one line. */
@Composable
private fun KeyRow(sink: InputSink) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        items(PC_KEYS, key = { it.first }) { (label, codes) ->
            KeyChip(keyLabel(label)) { sink.keys(*codes) }
        }
    }
}

@Composable
private fun keyLabel(label: String): String = when (label) {
    "Enter" -> stringResource(R.string.pctrackpad_key_enter)
    "Space" -> stringResource(R.string.pctrackpad_key_space)
    else -> label
}

@Composable
private fun KeyChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.height(34.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 11.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/**
 * Where typing lands, and the only way characters can be had: Android gives an app the text its
 * keyboard produced, not key presses.
 *
 * The field is never really empty. It holds one zero-width space, so that backspace always has
 * something to delete and therefore reports a change — on a truly empty field an IME sends
 * nothing at all, which is why Backspace did nothing. Newlines arrive as text too, so Enter is
 * simply a character here; both are turned back into keystrokes and the sentinel is restored.
 */
@Composable
private fun TypeField(sink: InputSink, focus: FocusRequester) {
    val colors = MaterialTheme.colorScheme
    var field by remember { mutableStateOf(blank()) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().height(44.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Icon(LauncherIcons.Keyboard, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (field.text.length <= SENTINEL.length) {
                    Text(
                        stringResource(R.string.pctrackpad_type_to_pc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = field,
                    onValueChange = { next ->
                        val text = next.text
                        when {
                            text.length > SENTINEL.length -> sink.type(text.substring(SENTINEL.length))
                            // Shorter than the sentinel: the IME deleted it, meaning backspace.
                            text.length < SENTINEL.length -> sink.keys(KeyEvent.KEYCODE_DEL)
                        }
                        field = blank()
                    },
                    // Not singleLine: Enter has to produce a newline for us to see it at all.
                    maxLines = 1,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        }
    }
}

/** The field's resting state: the sentinel, with the cursor after it. */
private fun blank() = TextFieldValue(SENTINEL, TextRange(SENTINEL.length))

/** Zero-width: invisible, but something for backspace to bite on. */
private const val SENTINEL = "\u200B"

/**
 * Wheel notches per dp of finger. A PC scrolls three lines a notch, so this is far gentler than
 * an X11 session wants, and the leftovers are carried between frames to keep it smooth.
 */
private const val PC_SCROLL = 0.09f

/** How long the phone stays visible to new PCs once the user allows it. */
private const val DISCOVERABLE_SECONDS = 300

/** Android 12's name for "be a Bluetooth device"; a runtime permission, so it must be asked for. */
private const val NEARBY = "android.permission.BLUETOOTH_CONNECT"

/**
 * Enter, Backspace and Space first: the ones a trackpad user reaches for most. Once each: the
 * shortcuts have their own Enter, and the key row is keyed by label, so a second one crashed it.
 */
private val PC_KEYS: List<Pair<String, IntArray>> = (listOf(
    "Enter" to intArrayOf(KeyEvent.KEYCODE_ENTER),
    "\u232B" to intArrayOf(KeyEvent.KEYCODE_DEL),
    "Space" to intArrayOf(KeyEvent.KEYCODE_SPACE),
) + X11Actions.SHORTCUTS).distinctBy { it.first }
