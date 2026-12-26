// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.input

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.daryan.tessera.AppStrings
import com.daryan.tessera.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How the phone is reaching the PC, or why it isn't. */
enum class PcLink { OFF, USB, BLUETOOTH }

/**
 * The phone as a mouse and keyboard for a PC: owns whichever transport is in use and gives the
 * trackpad an [InputSink] to drive.
 *
 * The two are deliberately exclusive. Being a USB mouse and a Bluetooth mouse at once would have
 * the host see two pointers fighting over the same gestures.
 */
class PcInput(private val context: Context, private val su: String?) {

    var link by mutableStateOf(PcLink.OFF)
        private set

    /** What to tell the user: progress, or why a transport would not start. */
    var status by mutableStateOf("")
        private set

    var sink by mutableStateOf<InputSink?>(null)
        private set

    /** The PC's name over Bluetooth, once it connects. */
    var host by mutableStateOf<String?>(null)
        private set

    /** Computers this phone is paired with, to connect to from here; see [BtHidSink.paired]. */
    var pairedPcs by mutableStateOf<List<BluetoothDevice>>(emptyList())
        private set

    /**
     * Set when the phone should become discoverable, so a PC that never paired with it can find
     * it; the screen asks Android (that takes an activity) and clears it.
     */
    var wantsDiscoverable by mutableStateOf(false)

    private val main = Handler(Looper.getMainLooper())

    /** Listens for the cable while the phone is a USB mouse; see [watchCable]. */
    private var cableWatch: BroadcastReceiver? = null

    /** Set while the Bluetooth profile is still being registered; see [startBluetooth]. */
    private var registering = false

    private val cableGone = Runnable {
        if (link != PcLink.USB) return@Runnable
        stop()
        status = AppStrings.get(R.string.pcinput_cable_out)
    }

    /**
     * Ends USB mode when the cable comes out of the PC. Left on, the phone would be a mouse to
     * the next thing it's plugged into, a charger included, and Android rebuilding its USB setup
     * for charging around a mouse still being written to can hang the whole phone.
     */
    private fun watchCable() {
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                // Setting the gadget up drops the link for a moment itself; a real unplug lasts.
                if (android.os.SystemClock.elapsedRealtime() - startedAt < 3000) return
                if (intent.getBooleanExtra("connected", true)) main.removeCallbacks(cableGone)
                else main.postDelayed(cableGone, 800)
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(USB_STATE), ContextCompat.RECEIVER_EXPORTED)
        cableWatch = receiver
    }

    /** Takes off HID functions an earlier run left on, if any; see [UsbHidSink.cleanUp]. */
    fun cleanUp(scope: CoroutineScope) {
        val root = su ?: return
        scope.launch(Dispatchers.IO) { UsbHidSink.cleanUp(context, root) }
    }

    val usbSupported get() = UsbHidSink.supported(su)
    val bluetoothSupported get() = BtHidSink.supported(context)

    /** True once reports are actually going somewhere. */
    val ready get() = sink?.connected == true

    /**
     * Becomes a USB mouse and keyboard. Takes a moment and touches the USB gadget, so it runs off
     * the main thread and reports back through [status].
     */
    fun startUsb(scope: CoroutineScope) {
        val root = su ?: run {
            status = AppStrings.get(R.string.pcinput_usb_needs_root)
            return
        }
        stop()
        status = AppStrings.get(R.string.pcinput_usb_setting_up)
        scope.launch {
            val result = withContext(Dispatchers.IO) { UsbHidSink.open(context, root) }
            result.fold(
                onSuccess = {
                    sink = it
                    link = PcLink.USB
                    status = AppStrings.get(R.string.pcinput_usb_ready)
                    watchCable()
                },
                onFailure = {
                    Log.w("PcInput", "usb: ${it.message}", it)
                    link = PcLink.OFF
                    status = it.message ?: AppStrings.get(R.string.pcinput_usb_gadget_failed)
                },
            )
        }
    }

    /** Offers the phone as a Bluetooth mouse and keyboard; the PC still has to pair with it. */
    fun startBluetooth() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            status = AppStrings.get(R.string.pcinput_bt_needs_android9)
            return
        }
        stop()
        status = AppStrings.get(R.string.pcinput_registering)
        registering = true
        // Android's callbacks come on its own threads; the state they change is the screen's.
        BtHidSink.open(
            context,
            onReady = { bt ->
                main.post {
                    registering = false
                    sink = bt
                    link = PcLink.BLUETOOTH
                    pairedPcs = bt.paired()
                    // A phone answers only devices it knows; to be found and paired it has to be
                    // made discoverable, which only the user can allow.
                    wantsDiscoverable = true
                    status = AppStrings.get(R.string.pcinput_pair_prompt, bt.phoneName)
                }
            },
            onHostChanged = { device ->
                main.post {
                    registering = false
                    host = device?.name
                    status = if (device == null) {
                        AppStrings.get(R.string.pcinput_waiting_for_pc)
                    } else {
                        device.name?.let { AppStrings.get(R.string.pcinput_connected_to, it) }
                            ?: AppStrings.get(R.string.pcinput_connected_to_pc)
                    }
                }
            },
            onFailed = {
                Log.w("PcInput", "bluetooth: $it")
                main.post {
                    registering = false
                    link = PcLink.OFF
                    status = it
                }
            },
        )
        // Some phones accept the request and then never answer it.
        main.postDelayed({
            if (link == PcLink.OFF && registering) {
                registering = false
                status = AppStrings.get(R.string.pcinput_no_answer)
            }
        }, 8000)
    }

    /** Asks a PC this phone is paired with to take it as its mouse and keyboard. */
    fun connect(device: BluetoothDevice) {
        val bt = sink as? BtHidSink ?: return
        val name = runCatching { device.name }.getOrNull()
        status = if (name != null) AppStrings.get(R.string.pcinput_connecting_to, name)
        else AppStrings.get(R.string.pcinput_connecting_to_pc)
        bt.connectTo(device)
    }

    /** Says the phone stayed hidden, after the user declined to make it discoverable. */
    fun stayedHidden() {
        status = AppStrings.get(R.string.pcinput_stays_hidden)
    }

    /** Says something in the status line without changing what is connected. */
    fun note(text: String) {
        status = text
    }

    /** Puts everything back: the gadget as Android had it, the profile unregistered. */
    fun stop() {
        registering = false
        cableWatch?.let { runCatching { context.unregisterReceiver(it) } }
        cableWatch = null
        main.removeCallbacks(cableGone)
        when (val old = sink) {
            // Root work that can take seconds; never on the main thread.
            is UsbHidSink -> Thread({ runCatching { old.close() } }, "hid-teardown").start()
            is AutoCloseable -> runCatching { old.close() }
        }
        sink = null
        host = null
        pairedPcs = emptyList()
        wantsDiscoverable = false
        link = PcLink.OFF
        status = ""
    }
}

/** Android's broadcast of the USB cable's state (hidden in the SDK, sticky, sent to everyone). */
private const val USB_STATE = "android.hardware.usb.action.USB_STATE"
