// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.daryan.tessera.container.ChrootBackend
import com.daryan.tessera.container.DroidspacesBackend
import com.daryan.tessera.container.HostDevices
import com.daryan.tessera.container.UsbBridge
import com.daryan.tessera.container.X11Server
import com.daryan.tessera.container.XWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.container.DesktopItem
import com.daryan.tessera.container.DesktopEvent
import android.net.Uri
import android.provider.OpenableColumns
import com.daryan.tessera.container.RunningSession
import com.daryan.tessera.ui.DesktopActions
import com.daryan.tessera.ui.DesktopShell
import com.daryan.tessera.ui.DesktopShortcut
import com.daryan.tessera.container.LinuxNotifier
import com.daryan.tessera.ui.GameControlsPrefs
import kotlinx.coroutines.launch
import com.daryan.tessera.ui.X11Overlay
import com.daryan.tessera.ui.theme.LauncherTheme
import com.termux.x11.MainActivity
import com.termux.x11.input.InputStub

/**
 * A GUI app's window: Termux:X11's tagged window (X server connection, touch and keyboard
 * handling) with our Material 3 controls laid over it instead of its own toolbar.
 *
 * An app's first main window is shown by the session's own window. Each further one (Firefox's
 * Library, a second browser window) gets an X11Window of its own, in its own task, named by
 * [windowId] in the intent data; all of them share the session's X server, and whichever is in
 * front brings its X window forward.
 */
class X11Window : MainActivity.MainActivityTagged() {
    private var lastTouch = 0L
    /** A desktop's title bars waiting to be redrawn for a new scale; see setScale. */
    private var rescale: kotlinx.coroutines.Job? = null
    /** The cast to another display, while there is one; the phone is its trackpad meanwhile. */
    private var cast: CastPresentation? = null
    private val castState = MutableStateFlow<CastState?>(null)
    private val castTargets = MutableStateFlow<List<CastTarget>>(emptyList())
    private val usbDevices = MutableStateFlow<List<UsbEntry>>(emptyList())
    /** Where the phone's keyboard types while casting; see [KeyboardProxy]. */
    private val keyboardProxy by lazy { KeyboardProxy(this) { cast?.view } }
    private var proxyKeyboardShown = false
    /** Where input goes: the cast picture's view while casting, else this window's own. */
    private val input get() = cast?.view ?: lorieView
    private val displays get() = getSystemService(DisplayManager::class.java)
    private val container get() = (application as LauncherApplication).container
    private val windowId get() = X11Server.windowId(intent?.data)
    private val sessionTag get() = intent?.data?.let { it.host ?: it.toString() }
    /** The app this window shows, for its own settings such as [X11Scale]. */
    private val appId get() = sessionTag?.let { container.sessions.forWindowTag(it) }?.app?.id

    /**
     * Sizes the app's X screen at its own scale, if it has one. Its windows share that screen,
     * so each applies the app's scale when it comes to the front.
     */
    private fun applyScale() {
        // At full resolution the app enlarges itself (it started that way), and the screen is the
        // window's own size until the slider stretches it for now.
        val session = sessionTag?.let { container.sessions.forWindowTag(it) }
        session?.session?.uiScale?.let { uiScale ->
            val live = container.sessions.liveScale(session.session.id) ?: uiScale
            return lorieView.setScaleOverride(X11Scale.screenOverride(live, uiScale))
        }
        lorieView.setScaleOverride(appId?.let { X11Scale.forApp(this, it) } ?: 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Our floating button replaces Termux:X11's extra-keys bar.
        toggleExtraKeys(false, false)
        val container = (application as LauncherApplication).container
        // Behind everything, a pixel wide: only there to take the keyboard while casting.
        addContentView(keyboardProxy, ViewGroup.LayoutParams(1, 1))
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LauncherTheme {
                    val session = intent?.data?.let { container.sessions.forWindowTag(it.host ?: it.toString()) }
                    Box(Modifier.fillMaxSize()) {
                        // A desktop has its own taskbar under the window panel.
                        if (session?.app?.desktop == true) DesktopShell(desktopActions)
                        X11Overlay(session = session, actions = actions)
                    }
                }
            }
        }
        addContentView(
            ShellFrame(this).also { shell = it }.apply {
                addView(compose, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            },
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        showCursorOnTop()
        applyScale()
        followSession()
        followFocus()
        followDisplays()
        followUsb()
        followDesktopIcons()
        applyFullscreen()
        takeNotificationAction(intent)
        customWallpaper.value = wallpaperFile.isFile
    }

    /** A desktop's icon taps and menus, as its helper hears them on the desktop window. */
    private fun followDesktopIcons() {
        if (!isDesktop) return
        val actions = desktopActions
        lifecycleScope.launch {
            container.sessions.desktopEvents.collect { (sessionId, event) ->
                if (sessionId == actions.session.value?.session?.id) actions.onIconEvent(event)
            }
        }
    }

    private val isDesktop get() = sessionTag?.let { container.sessions.forWindowTag(it) }?.app?.desktop == true

    /** Whether the X window shown here asked to be full screen (#48), as the window watcher last said. */
    private var xFullscreen = false
    /** Whether [applyFullscreen] hid the phone's bars, so it knows to bring them back. */
    private var ownFullscreen = false

    /**
     * Whether this window takes the whole screen: a desktop always (its dock has the clock and
     * battery); an app while its window is full screen, as a video or slide show asks, or always
     * when the user chose that for it ([X11Fullscreen]).
     */
    private val wantsFullscreen get() =
        isDesktop || xFullscreen || appId?.let { X11Fullscreen.always(this, it) } == true

    /**
     * Takes the whole screen, under the camera cutout too, whatever the display setting says,
     * while [wantsFullscreen]; a swipe from an edge brings the phone's bars back for a moment.
     * Termux:X11 applies its own setting on resume and on every focus change, so this follows it
     * each time. When it no longer wants to, the bars come back, unless Termux:X11's own
     * setting has them hidden.
     */
    private fun applyFullscreen() {
        if (!wantsFullscreen) return leaveFullscreen()
        ownFullscreen = true
        WindowCompat.setDecorFitsSystemWindows(window, false)
        findViewById<android.widget.FrameLayout>(android.R.id.content).getChildAt(0)?.let { content ->
            if (content.fitsSystemWindows) {
                content.fitsSystemWindows = false
                ViewCompat.requestApplyInsets(content)
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val cutout = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            if (window.attributes.layoutInDisplayCutoutMode != cutout) {
                window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = cutout }
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    /** Undoes [applyFullscreen], back to what Termux:X11's display settings ask for. */
    private fun leaveFullscreen() {
        if (!ownFullscreen) return
        ownFullscreen = false
        // Termux:X11's display settings, where it keeps them.
        val display = getSharedPreferences("${packageName}_preferences", MODE_PRIVATE)
        if (display.getBoolean("fullscreen", false)) return
        WindowCompat.setDecorFitsSystemWindows(window, true)
        findViewById<android.widget.FrameLayout>(android.R.id.content).getChildAt(0)?.let { content ->
            if (!content.fitsSystemWindows) {
                content.fitsSystemWindows = true
                ViewCompat.requestApplyInsets(content)
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P && !display.getBoolean("hideCutout", false)) {
            val never = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            if (window.attributes.layoutInDisplayCutoutMode != never) {
                window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = never }
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyFullscreen()
    }

    override fun onDestroy() {
        endCast()
        runCatching { displays.unregisterDisplayListener(displayListener) }
        runCatching { unregisterReceiver(usbReceiver) }
        super.onDestroy()
    }

    /** Keeps [castTargets] to the displays there are to cast to; a cast ends with its display. */
    private fun followDisplays() {
        castTargets.value = currentTargets()
        displays.registerDisplayListener(displayListener, null)
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) { castTargets.value = currentTargets() }
        override fun onDisplayRemoved(displayId: Int) { castTargets.value = currentTargets() }
        override fun onDisplayChanged(displayId: Int) { castTargets.value = currentTargets() }
    }

    private fun currentTargets(): List<CastTarget> =
        displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .filter { it.displayId != Display.DEFAULT_DISPLAY }
            .map { d ->
                val mode = d.mode
                CastTarget(d.displayId, d.name, "${mode.physicalWidth}×${mode.physicalHeight}")
            }

    /** Keeps [usbDevices] to what's plugged in, and what this app may use of it. */
    private fun followUsb() {
        usbDevices.value = currentUsb()
        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { usbDevices.value = currentUsb() }
    }

    private fun currentUsb(): List<UsbEntry> {
        val running = sessionTag?.let { container.sessions.forWindowTag(it) }
        val granted = running?.app?.permissions?.devices.orEmpty()
        return HostDevices.list(this).filter { it.path.startsWith(UsbBridge.USB_PATH) }.map { d ->
            val state = when {
                running == null || d.path !in granted -> UsbState.NOT_SHARED
                // PRoot apps get what was opened for them at launch; chroot apps the device itself.
                d.path in running.session.usbFds || running.backend == ChrootBackend.NAME || running.backend == DroidspacesBackend.NAME -> UsbState.IN_USE
                else -> UsbState.NEXT_LAUNCH
            }
            UsbEntry(d.path, d.label, d.detail, state)
        }
    }

    private fun startCast(displayId: Int) {
        if (cast != null) return
        val display = displays.getDisplay(displayId) ?: return
        val connection = takeDisplayConnection() ?: run {
            Toast.makeText(this, AppStrings.get(R.string.x11win_display_not_ready), Toast.LENGTH_SHORT).show()
            return
        }
        val presentation = CastPresentation(this, display, connection)
        presentation.setOnDismissListener { if (cast === presentation) endCast() }
        try {
            presentation.show()
        } catch (e: Exception) {
            Log.w("X11Window", "couldn't cast to ${display.name}", e)
            runCatching { connection.close() }
            reclaimDisplayConnection()
            Toast.makeText(this, AppStrings.get(R.string.x11win_cast_failed, display.name), Toast.LENGTH_SHORT).show()
            return
        }
        cast = presentation
        lorieView.setKeyboardVisible(false)
        castState.value = CastState(display.name)
    }

    /** Ends the cast, if there is one, and shows the app on the phone again. */
    private fun endCast() {
        val presentation = cast ?: return
        cast = null
        setProxyKeyboard(false)
        runCatching { presentation.dismiss() }
        reclaimDisplayConnection()
        castState.value = null
    }

    private fun setProxyKeyboard(visible: Boolean) {
        val imm = getSystemService(InputMethodManager::class.java)
        proxyKeyboardShown = visible
        if (visible) {
            keyboardProxy.requestFocus()
            imm.restartInput(keyboardProxy)
            imm.showSoftInput(keyboardProxy, 0)
        } else {
            imm.hideSoftInputFromWindow(keyboardProxy.windowToken, 0)
        }
    }

    /** While in front, opens and closes the keyboard as the app's focus enters and leaves text fields. */
    private fun followFocus() {
        val tag = sessionTag ?: return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                container.sessions.focusChanges.collect { (sessionId, text) ->
                    if (container.sessions.byId(sessionId)?.let { X11Server.windowTag(it.session) } == tag) onFocusChanged(text)
                }
            }
        }
    }

    /** True once this window ended because its X window was already gone: nothing is left to close. */
    var endedWithItsWindow = false
        private set

    /** Ends with what it shows: the session, or for a window of its own, that X window. */
    private fun followSession() {
        val tag = sessionTag ?: return
        val id = windowId
        lifecycleScope.launch {
            container.sessions.sessions
                .map { list -> list.firstOrNull { X11Server.windowTag(it.session) == tag } }
                .distinctUntilChanged()
                .collect { s ->
                    val gone = s == null || !s.running || (id != null && s.windows.main.none { it.id == id })
                    // Every window of the session, not just the one Termux:X11's stop finds by tag.
                    if (gone) {
                        endedWithItsWindow = true
                        return@collect finishAndRemoveTask()
                    }
                    val title = s?.windows?.windows?.firstOrNull { it.id == id }?.title
                    // This window's X window, or for the app's first window whichever is in front.
                    val shown = s?.windows?.let { w -> w.windows.firstOrNull { it.id == (id ?: w.active) } }
                    if ((shown?.fullscreen == true) != xFullscreen) {
                        xFullscreen = shown?.fullscreen == true
                        applyFullscreen()
                    }
                    if (id != null && s != null && !title.isNullOrBlank()) brandForRecents(this@X11Window, s, container, title)
                }
        }
    }

    /**
     * Split screen and floating windows keep several windows resumed, so turning to another of
     * them resumes nothing; it still has to show its X window, as [onResume] does.
     */
    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        if (isTopResumedActivity) showOwnXWindow()
    }

    /** In front now: show our X window on the shared screen, at the app's scale. */
    private fun showOwnXWindow() {
        val session = sessionTag?.let { container.sessions.forWindowTag(it) } ?: return
        container.sessions.windowFor(session.session.id, windowId)?.let { container.sessions.activateWindow(session.session.id, it) }
        applyScale()
    }

    override fun onResume() {
        super.onResume()
        sessionTag?.let { container.sessions.forWindowTag(it) } ?: return
        showOwnXWindow()
        X11Input.apply(this, appId)
        // Termux:X11 focuses its own view on resume; while casting, typing goes to the cast.
        if (cast != null) keyboardProxy.requestFocus()
        usbDevices.value = currentUsb()
        applyFullscreen()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_UP) lastTouch = SystemClock.uptimeMillis()
        // The desktop's Start menu or overview over the whole screen, in Touchpad mode: the finger
        // stays a touchpad there too, and its taps reach them as the X pointer's clicks (through
        // the desktop helper's shield, as a mouse's do), rather than being touches of their own.
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            fingerIsTouchpad = !ev.isFromSource(InputDevice.SOURCE_MOUSE) && shellMouse && mouseEverywhere &&
                cast == null && X11Input.mode(this) == TouchMode.TOUCHPAD
        }
        if (fingerIsTouchpad) {
            val pad = lorieView.parent as? android.view.View
            if (pad != null) {
                pad.getLocationInWindow(shellAt)
                val e = MotionEvent.obtain(ev)
                e.offsetLocation(-shellAt[0].toFloat(), -shellAt[1].toFloat())
                pad.dispatchTouchEvent(e)
                e.recycle()
                if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) fingerIsTouchpad = false
                return true
            }
        }
        if (ev.isFromSource(InputDevice.SOURCE_MOUSE)) {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) mouseOnShell = shellHas(ev)
            if (mouseOnShell) {
                toShell(ev) { s, e -> s.dispatchTouchEvent(e) }
                pointerFollows(ev)
                if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) mouseOnShell = false
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    /**
     * A mouse over the desktop's dock (or over the Start menu or the overview) is the dock's
     * alone. Android hands the X view the same mouse as well, and its button press, which comes
     * apart from the touch, clicked what lay under the dock, or the dock a second time through
     * the desktop helper's taps in the dock's room (#22). The X screen only hears where the
     * pointer is, so its cursor, drawn above the dock ([CursorLayer]), goes on following.
     */
    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.isFromSource(InputDevice.SOURCE_MOUSE) && shellMouse) {
            if (mouseOnShell || shellHas(ev)) {
                hoverOnShell = true
                toShell(ev) { s, e -> s.dispatchGenericMotionEvent(e) }
                pointerFollows(ev)
                return true
            }
            if (hoverOnShell) {
                // Out of the dock: let it know, so nothing there stays hovered.
                hoverOnShell = false
                toShell(ev) { s, e ->
                    e.action = MotionEvent.ACTION_HOVER_EXIT
                    s.dispatchGenericMotionEvent(e)
                }
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    /** The desktop shell's part of a mouse, from [DesktopActions.mouseArea], in [shell]'s pixels. */
    @Volatile private var shellMouse = false
    @Volatile private var mouseDock = androidx.compose.ui.geometry.Rect.Zero
    @Volatile private var mouseEverywhere = false
    /** A mouse press began over the shell, which gets the rest of it. */
    private var mouseOnShell = false
    /** A finger began on the Start menu or overview in Touchpad mode: the touchpad gets all of it. */
    private var fingerIsTouchpad = false
    private var hoverOnShell = false
    private val shellAt = IntArray(2)

    private fun shellHasAt(x: Float, y: Float) =
        shellMouse && (mouseEverywhere || mouseDock.contains(androidx.compose.ui.geometry.Offset(x, y)))

    /** Whether [ev] (in the window's pixels) is over the shell's part. */
    private fun shellHas(ev: MotionEvent): Boolean {
        val view = shell ?: return false
        view.getLocationInWindow(shellAt)
        return shellHasAt(ev.x - shellAt[0], ev.y - shellAt[1])
    }

    /** Moves the X pointer to where [ev] (in the window's pixels) is, and nothing else. */
    private fun pointerFollows(ev: MotionEvent) {
        if (cast != null) return
        lorieView.getLocationInWindow(shellAt)
        lorieView.movePointerToView(ev.x - shellAt[0], ev.y - shellAt[1])
    }

    /** Hands [send] a copy of [ev] in [shell]'s pixels. */
    private inline fun toShell(ev: MotionEvent, send: (android.view.View, MotionEvent) -> Unit) {
        val view = shell ?: return
        view.getLocationInWindow(shellAt)
        val e = MotionEvent.obtain(ev)
        e.offsetLocation(-shellAt[0].toFloat(), -shellAt[1].toFloat())
        send(view, e)
        e.recycle()
    }

    /**
     * Holds the shell's views. In a desktop it asks for no pointer icon anywhere: the X screen's
     * own cursor is the one pointer, over the windows and over the dock alike ([CursorLayer]),
     * and Android's arrow beside it made two (#22).
     */
    private inner class ShellFrame(context: Context) : android.widget.FrameLayout(context) {
        override fun onResolvePointerIcon(event: MotionEvent, pointerIndex: Int): android.view.PointerIcon? =
            if (cursorLayer != null) android.view.PointerIcon.getSystemIcon(context, android.view.PointerIcon.TYPE_NULL)
            else super.onResolvePointerIcon(event, pointerIndex)
    }

    /** The X cursor of a desktop, above everything in the window; null for a single app, whose X screen draws its own. */
    private var cursorLayer: CursorLayer? = null

    /**
     * A desktop's X cursor is drawn here, in a layer over the whole window, instead of into the
     * X screen under the dock, the Start menu and the overview: it stays in sight wherever it
     * goes, in its real shape, without anything having to tell where it is.
     */
    private fun showCursorOnTop() {
        if (cursorLayer != null || !isDesktop) return
        val layer = CursorLayer(this).also { cursorLayer = it }
        addContentView(layer, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        lorieView.setCursorOverlay(object : com.termux.x11.LorieView.CursorListener {
            private val at = IntArray(2)
            private val own = IntArray(2)

            override fun onCursorMoved(x: Float, y: Float, scale: Float, visible: Boolean) {
                lorieView.getLocationInWindow(at)
                layer.getLocationInWindow(own)
                // Hidden while the app is cast: the X screen is on the other display then.
                layer.place(x + at[0] - own[0], y + at[1] - own[1], scale, visible && cast == null)
            }

            override fun onCursorImage(image: android.graphics.Bitmap?, hotX: Int, hotY: Int) = layer.image(image, hotX, hotY)
        })
    }

    /** Draws one picture, the X cursor, where it was last put. Takes no input: touches go through to what's under it. */
    private class CursorLayer(context: Context) : android.view.View(context) {
        private var image: android.graphics.Bitmap? = null
        private var hotX = 0
        private var hotY = 0
        private var x = 0f
        private var y = 0f
        private var scale = 1f
        private var shown = false
        private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        private val to = android.graphics.RectF()

        init {
            isClickable = false
            isFocusable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun image(bitmap: android.graphics.Bitmap?, hotX: Int, hotY: Int) {
            image = bitmap
            this.hotX = hotX
            this.hotY = hotY
            invalidate()
        }

        fun place(x: Float, y: Float, scale: Float, visible: Boolean) {
            if (x == this.x && y == this.y && scale == this.scale && visible == shown) return
            this.x = x
            this.y = y
            this.scale = scale
            shown = visible
            invalidate()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean = false

        override fun onDraw(canvas: android.graphics.Canvas) {
            val bitmap = image?.takeIf { shown } ?: return
            val left = x - hotX * scale
            val top = y - hotY * scale
            to.set(left, top, left + bitmap.width * scale, top + bitmap.height * scale)
            canvas.drawBitmap(bitmap, null, to, paint)
        }
    }

    /**
     * The app's focus moved into ([text]) or out of a text field: show or hide the keyboard,
     * as a native app would. Only right after a tap, so an app focusing a field by itself (a
     * browser's address bar at startup) doesn't throw the keyboard up unasked. Not at all in
     * an app where the user turned it off ([X11AutoKeyboard]); there Back opens it.
     */
    private fun onFocusChanged(text: Boolean) {
        if (SystemClock.uptimeMillis() - lastTouch > TAP_WINDOW_MS) return
        if (appId?.let { X11AutoKeyboard.on(this, it) } == false) return
        val hardKeyboard = resources.configuration.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
        if (text && hardKeyboard) return
        if (cast != null) setProxyKeyboard(text) else lorieView.setKeyboardVisible(text)
    }

    /** What a desktop session's taskbar and Start menu do, through its session. */
    private val desktopActions by lazy {
        object : DesktopActions {
            override val session: StateFlow<RunningSession?> = container.sessions.sessions
                .map { list -> list.firstOrNull { X11Server.windowTag(it.session) == sessionTag } }
                .stateIn(lifecycleScope, SharingStarted.Eagerly, sessionTag?.let { container.sessions.forWindowTag(it) })
            override val apps: StateFlow<List<PermissionManifest>> get() = container.launcherApps
            private val id get() = session.value?.session?.id
            private val desktop get() = id?.let { container.sessions.desktop(it) }
            private val prefs = getSharedPreferences(DESKTOP_PREFS, MODE_PRIVATE)
            private fun list(key: String) = prefs.getString(key, null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
            private fun keep(key: String, ids: List<String>) = prefs.edit().putString(key, ids.joinToString("\n")).apply()

            // A new desktop's dock starts empty: apps join it as they open, and stay when pinned.
            override val pins = MutableStateFlow(list(KEY_PINS))

            override fun setPinned(appId: String, pinned: Boolean) {
                pins.value = if (pinned) (pins.value - appId) + appId else pins.value - appId
                keep(KEY_PINS, pins.value)
            }

            override val recent = MutableStateFlow(list(KEY_RECENT))
            override val lastOpen: List<String> = list(KEY_LAST_OPEN)

            override val autoHideDock = MutableStateFlow(prefs.getBoolean(KEY_AUTO_HIDE, false))

            override fun setAutoHideDock(on: Boolean) {
                autoHideDock.value = on
                prefs.edit().putBoolean(KEY_AUTO_HIDE, on).apply()
            }

            override val startMenuScale = MutableStateFlow(uiScale(KEY_START_SCALE))
            override fun setStartMenuScale(percent: Int) = setUiScale(startMenuScale, KEY_START_SCALE, percent)
            override val dockScale = MutableStateFlow(uiScale(KEY_DOCK_SCALE))
            override fun setDockScale(percent: Int) = setUiScale(dockScale, KEY_DOCK_SCALE, percent)

            override val quickHint = MutableStateFlow(!prefs.getBoolean(KEY_QUICK_HINT, false))
            override fun quickHintSeen() {
                if (!quickHint.value) return
                quickHint.value = false
                prefs.edit().putBoolean(KEY_QUICK_HINT, true).apply()
            }

            private fun uiScale(key: String) =
                prefs.getInt(key, 100).coerceIn(com.daryan.tessera.ui.UI_SCALE_MIN, com.daryan.tessera.ui.UI_SCALE_MAX)

            private fun setUiScale(flow: MutableStateFlow<Int>, key: String, percent: Int) {
                val p = percent.coerceIn(com.daryan.tessera.ui.UI_SCALE_MIN, com.daryan.tessera.ui.UI_SCALE_MAX)
                flow.value = p
                prefs.edit().putInt(key, p).apply()
            }

            override fun rememberOpen(appIds: List<String>) {
                if (appIds.isNotEmpty()) keep(KEY_LAST_OPEN, appIds)
            }

            /** Command-line apps get a terminal of their own in the desktop. */
            private fun argv(app: PermissionManifest) = if (app.gui) app.exec else listOf("x-terminal-emulator", "-e") + app.exec

            override fun launch(app: PermissionManifest): Boolean = when {
                app.flatpak != null -> id?.let { container.sessions.launchFlatpakInDesktop(it, app) } ?: false
                else -> desktop?.launch(argv(app)) ?: false
            }.also { ok ->
                if (ok) {
                    recent.value = (listOf(app.id) + (recent.value - app.id)).take(RECENT_COUNT)
                    keep(KEY_RECENT, recent.value)
                }
            }

            override fun openTerminal(): Boolean = desktop?.launch(listOf("x-terminal-emulator")) ?: false

            // The file manager the desktop has, at home; xdg-open finds it.
            // Thunar, the desktop's file manager; whatever opens folders where it isn't installed.
            override fun openFiles(): Boolean = desktop?.launch(
                listOf("sh", "-c", "command -v thunar >/dev/null && exec thunar \"\$HOME\"; exec xdg-open \"\$HOME\""),
            ) ?: false

            override fun makeFolder(): Boolean = desktop?.makeFolder(AppStrings.get(R.string.x11win_new_folder)) ?: false

            private fun items(): List<DesktopItem> = session.value?.desktopItems.orEmpty()

            override fun open(item: DesktopItem) { desktop?.open(item.path) }

            // A Flathub app's shortcut opens through Tessera (by its id), which gives it its root;
            // run from inside Linux, it says so.
            override fun addToDesktop(app: PermissionManifest): Boolean = desktop?.addShortcut(
                app.id, app.name,
                if (app.flatpak != null) listOf("echo", "${app.name} opens from Tessera's desktop") else argv(app),
            ) ?: false

            override fun removeFromDesktop(item: DesktopItem) { desktop?.remove(item.path) }

            override suspend fun importDropped(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
                val desktop = desktop ?: return@withContext 0
                uris.count { uri ->
                    runCatching {
                        val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: uri.lastPathSegment ?: AppStrings.get(R.string.x11win_dropped_file)
                        contentResolver.openInputStream(uri)!!.use { desktop.import(name, it) }
                    }.getOrDefault(false)
                }
            }

            override fun activate(windowId: Long) { id?.let { container.sessions.activateWindow(it, windowId) } }
            override fun minimize(windowId: Long) { id?.let { container.sessions.minimizeWindow(it, windowId) } }
            override fun toggleMaximize(windowId: Long) { id?.let { container.sessions.toggleMaximizeWindow(it, windowId) } }
            override fun snap(windowId: Long, left: Boolean) { id?.let { container.sessions.snapWindow(it, windowId, left) } }
            override fun close(windowId: Long) { id?.let { container.sessions.closeWindow(it, windowId) } }
            override fun showWorkspace(n: Int) { id?.let { container.sessions.showWorkspace(it, n) } }
            override fun moveToWorkspace(windowId: Long, n: Int) { id?.let { container.sessions.moveToWorkspace(it, windowId, n) } }
            override fun reserve(left: Boolean, px: Int): Boolean = desktop?.reserve(left, px) ?: false

            override fun mouseArea(dock: androidx.compose.ui.geometry.Rect, everything: Boolean) {
                mouseDock = dock
                if (everything != mouseEverywhere || !shellMouse) desktop?.cover(everything)
                mouseEverywhere = everything
                shellMouse = true
            }

            override val customWallpaper: StateFlow<Boolean> get() = this@X11Window.customWallpaper
            override val wallpaperVersion: StateFlow<Int> get() = this@X11Window.wallpaperVersion

            override fun pickWallpaper() {
                runCatching { pickWallpaper.launch("image/*") }
            }

            override fun usePhoneWallpaper() {
                wallpaperFile.delete()
                wallpaperChanged()
            }

            /** The background as last read (the user's picture or the phone's wallpaper), and why. */
            private var background: Pair<String, Bitmap?>? = null
            /** The background as the desktop's helper has it, for the icons to be laid over; and for which screen. */
            private var sent: Pair<String, Bitmap>? = null

            override suspend fun wallpaper(
                width: Int,
                height: Int,
                top: Int,
                bottom: Int,
                icons: Bitmap?,
                places: Map<String, Rect>,
                viewWidth: Int,
                viewHeight: Int,
            ): Boolean = withContext(Dispatchers.IO) {
                val desktop = desktop ?: return@withContext false
                // The user's own picture, else the phone's wallpaper (reading it takes the storage
                // permission), else a gradient in the theme's colors.
                val key = "${id}:${wallpaperVersion.value}:${width}x$height:$top:$bottom"
                val picture = background?.takeIf { it.first == key }?.second ?: run {
                    val read = loadWallpaper(width, height) ?: runCatching {
                        @Suppress("MissingPermission")
                        WallpaperManager.getInstance(this@X11Window).drawable?.toBitmap()
                    }.getOrNull()
                    background = key to read
                    read
                }
                // The whole screen only when the background changed; the icons are a strip of it.
                val paper = sent?.takeIf { it.first == key }?.second
                    ?: desktop.paper(picture ?: gradientWallpaper(top, bottom), width, height)?.also { fresh ->
                        sent?.second?.recycle()
                        sent = key to fresh
                    }
                    ?: return@withContext false
                // A picture of the view may come as a hardware bitmap, which a canvas can't draw.
                val overlay = icons?.copy(Bitmap.Config.ARGB_8888, false)
                val sx = width.toFloat() / viewWidth.coerceAtLeast(1)
                val sy = height.toFloat() / viewHeight.coerceAtLeast(1)
                val spots = places.mapValues { (_, r) ->
                    Rect((r.left * sx).toInt(), (r.top * sy).toInt(), (r.right * sx).toInt(), (r.bottom * sy).toInt())
                }
                // Where the icons are, and a little more for their labels' shadows.
                val area = spots.values.fold(null as Rect?) { acc, r -> acc?.apply { union(r) } ?: Rect(r) }
                    ?.apply { inset(-(8 * sx).toInt(), -(8 * sy).toInt()) }
                desktop.icons(paper, overlay, area, spots).also { overlay?.recycle() }
            }

            override val iconMenu = MutableStateFlow<DesktopEvent?>(null)

            override fun dismissIconMenu() { iconMenu.value = null }

            /**
             * A tap on a desktop icon (opened here, so Flathub apps get their root), a menu
             * request, or a tap the X screen's own pointer made in the dock's room: the dock
             * gets it as a touch where it was.
             */
            fun onIconEvent(event: DesktopEvent) {
                if (event.dock && event.scroll != 0) return scrollDock(event.x, event.y, event.scroll)
                if (event.dock) return tapDock(event.x, event.y)
                if (event.menu) {
                    iconMenu.value = event
                    return
                }
                val item = items().firstOrNull { it.path == event.path } ?: return
                val app = container.launcherApps.value.firstOrNull { it.id == item.app }.takeIf { item.isShortcut }
                if (app != null) launch(app) else open(item)
            }

            /** A wheel turn the X pointer made over the shell: the list under it scrolls. */
            private fun scrollDock(x: Int, y: Int, dy: Int) {
                val view = shell ?: return
                val screen = session.value?.windows?.screen?.takeIf { it.size == 2 && it[0] > 0 } ?: return
                val ratio = view.width.toFloat() / screen[0]
                val props = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
                val coords = MotionEvent.PointerCoords().apply {
                    this.x = x * ratio
                    this.y = y * ratio
                    setAxisValue(MotionEvent.AXIS_VSCROLL, -dy.toFloat())
                }
                val at = SystemClock.uptimeMillis()
                val e = MotionEvent.obtain(at, at, MotionEvent.ACTION_SCROLL, 1, arrayOf(props), arrayOf(coords), 0, 0, 1f, 1f, 0, 0,
                    InputDevice.SOURCE_MOUSE, 0)
                view.dispatchGenericMotionEvent(e)
                e.recycle()
            }

            private fun tapDock(x: Int, y: Int) {
                val view = shell ?: return
                val screen = session.value?.windows?.screen?.takeIf { it.size == 2 && it[0] > 0 } ?: return
                val ratio = view.width.toFloat() / screen[0]
                val at = SystemClock.uptimeMillis()
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val e = MotionEvent.obtain(at, SystemClock.uptimeMillis(), action, x * ratio, y * ratio, 0)
                    e.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                    view.dispatchTouchEvent(e)
                    e.recycle()
                }
            }

            override val shortcuts = kotlinx.coroutines.flow.MutableSharedFlow<DesktopShortcut>(extraBufferCapacity = 4)

            override fun toggleKeyboard() = actions.toggleKeyboard()
            override fun keepFullscreen() = applyFullscreen()
            override fun returnFocus() {
                if (cast == null) lorieView.requestFocus()
            }
            override fun scale(): Int = actions.scale()
            override fun setScale(percent: Int?) = actions.setScale(percent)
            override fun openSettings() { appId?.let(actions::openPermissions) }
            override fun end() = actions.close(id)
        }
    }

    /** The user's own desktop picture, if they chose one ([DesktopActions.pickWallpaper]). */
    private val wallpaperFile get() = java.io.File(filesDir, "desktop-wallpaper")
    private val customWallpaper = MutableStateFlow(false)
    /** Bumped when the background changes; the desktop's shell sends it again. */
    private val wallpaperVersion = MutableStateFlow(0)

    private fun wallpaperChanged() {
        customWallpaper.value = wallpaperFile.isFile
        wallpaperVersion.value++
    }

    private val pickWallpaper = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@registerForActivityResult
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = java.io.File(filesDir, "desktop-wallpaper.tmp")
                    contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                    // Only a picture Android can read takes the old one's place.
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(tmp.path, bounds)
                    bounds.outWidth > 0 && tmp.renameTo(wallpaperFile)
                }.getOrDefault(false)
            }
            if (ok) wallpaperChanged()
            else Toast.makeText(this@X11Window, AppStrings.get(R.string.x11win_picture_failed), Toast.LENGTH_SHORT).show()
        }
    }

    /** The user's picture, read at about the size it's shown at; null when there's none. */
    private fun loadWallpaper(width: Int, height: Int): Bitmap? {
        val file = wallpaperFile.takeIf { it.isFile } ?: return null
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
        return runCatching {
            android.graphics.BitmapFactory.decodeFile(file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    /** The desktop's shell over the X view, for taps from the X screen's pointer to reach its dock. */
    private var shell: android.view.View? = null

    /**
     * A hardware keyboard's Super key, as on a desktop: alone, the Start menu; with the arrows,
     * snapping (left, right), maximizing (up) and minimizing (down) the focused window; with D,
     * the desktop; with Tab, every window. It stays out of Linux's way otherwise.
     */
    private var superAlone = false

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isDesktop && desktopKey(event)) return true
        if (backKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    /** What the press of Back now held was sent as, so its release goes the same way. */
    private var backSent: BackAction? = null

    /**
     * The phone's Back as a key for the app, when the app has asked for one (#40). A keyboard
     * that's up takes Back before this sees it, and closes; so does a panel or menu over the app
     * (a BackHandler). A mouse's Back stays the right-click Termux:X11 makes it.
     */
    private fun backKey(e: KeyEvent): Boolean {
        if (e.keyCode != KeyEvent.KEYCODE_BACK) return false
        if (e.action == KeyEvent.ACTION_UP) {
            val sent = backSent ?: return false
            backSent = null
            sendBack(sent, false)
            return true
        }
        if (e.action != KeyEvent.ACTION_DOWN) return false
        if (e.repeatCount > 0) return backSent != null
        if (e.isFromSource(InputDevice.SOURCE_MOUSE) || cast != null || !lorieView.connected()) return false
        if (onBackPressedDispatcher.hasEnabledCallbacks()) return false
        val action = appId?.let { X11Back.forApp(this, it) } ?: return false
        if (action == BackAction.KEYBOARD) return false
        backSent = action
        sendBack(action, true)
        return true
    }

    private fun sendBack(action: BackAction, down: Boolean) {
        when (action) {
            BackAction.ESCAPE -> lorieView.sendKeyEvent(0, KeyEvent.KEYCODE_ESCAPE, down)
            // Linux's KEY_BACK (158), which X knows as XF86Back.
            BackAction.BROWSER_BACK -> lorieView.sendKeyEvent(158, 0, down)
            // A mouse's Back button, X's button 8 (#80): what Steam and some others go back on.
            BackAction.MOUSE_BACK -> lorieView.sendMouseEvent(0f, 0f, MOUSE_BACK_BUTTON, down, true)
            BackAction.KEYBOARD -> Unit
        }
    }

    private fun desktopKey(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_META_LEFT || e.keyCode == KeyEvent.KEYCODE_META_RIGHT) {
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) superAlone = true
            else if (e.action == KeyEvent.ACTION_UP && superAlone) {
                superAlone = false
                desktopActions.shortcuts.tryEmit(DesktopShortcut.START)
            }
            return true
        }
        if (!e.isMetaPressed) return false
        superAlone = false
        if (e.action != KeyEvent.ACTION_DOWN) return true
        val windows = desktopActions.session.value?.windows ?: return true
        val active = windows.active.takeIf { a -> windows.main.any { it.id == a } }
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> active?.let { desktopActions.snap(it, left = true) }
            KeyEvent.KEYCODE_DPAD_RIGHT -> active?.let { desktopActions.snap(it, left = false) }
            KeyEvent.KEYCODE_DPAD_UP -> active?.let(desktopActions::toggleMaximize)
            KeyEvent.KEYCODE_DPAD_DOWN -> active?.let(desktopActions::minimize)
            KeyEvent.KEYCODE_D -> desktopActions.shortcuts.tryEmit(DesktopShortcut.SHOW_DESKTOP)
            KeyEvent.KEYCODE_TAB -> desktopActions.shortcuts.tryEmit(DesktopShortcut.OVERVIEW)
            else -> return false
        }
        return true
    }

    /** A tap on a Linux notification, or one of its buttons: the app hears which. */
    private fun takeNotificationAction(intent: Intent?) {
        val action = intent?.getStringExtra(LinuxNotifier.ACTION_EXTRA) ?: return
        val id = intent.getIntExtra(LinuxNotifier.ID_EXTRA, -1)
        intent.removeExtra(LinuxNotifier.ACTION_EXTRA)
        val session = sessionTag?.let { container.sessions.forWindowTag(it) } ?: return
        if (id >= 0) container.sessions.notificationAction(session.session.id, id, action)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeNotificationAction(intent)
    }

    /** What the floating button can do to this window and its app. */
    private val actions = object : X11Actions {
        override fun toggleKeyboard() {
            if (cast != null) setProxyKeyboard(!proxyKeyboardShown) else toggleKeyboardVisibility()
        }

        override fun click(button: MouseButton) {
            // Relative (0, 0): click where the pointer already is, i.e. where you last touched.
            input.sendMouseEvent(0f, 0f, button.stub, true, true)
            input.sendMouseEvent(0f, 0f, button.stub, false, true)
        }

        override fun press(button: MouseButton, down: Boolean) = input.sendMouseEvent(0f, 0f, button.stub, down, true)

        override fun move(dx: Float, dy: Float) = input.sendMouseEvent(dx, dy, InputStub.BUTTON_UNDEFINED, false, true)

        override fun scroll(dx: Float, dy: Float) = input.sendMouseWheelEvent(dx, dy)

        override fun keys(vararg keyCodes: Int) {
            // Press in order, release in reverse: Ctrl+C is Ctrl down, C down, C up, Ctrl up.
            keyCodes.forEach { input.sendKeyEvent(0, it, true) }
            keyCodes.reversed().forEach { input.sendKeyEvent(0, it, false) }
        }

        override fun key(keyCode: Int, down: Boolean) {
            input.sendKeyEvent(0, keyCode, down)
        }

        override fun backAction(): BackAction = appId?.let { X11Back.forApp(this@X11Window, it) } ?: BackAction.KEYBOARD

        override fun setBackAction(action: BackAction) {
            appId?.let { X11Back.set(this@X11Window, it, action) }
        }

        override fun autoKeyboard(): Boolean = appId?.let { X11AutoKeyboard.on(this@X11Window, it) } ?: true

        override fun setAutoKeyboard(on: Boolean) {
            appId?.let { X11AutoKeyboard.set(this@X11Window, it, on) }
        }

        override fun gameControls(): Boolean = appId?.let { GameControlsPrefs.on(this@X11Window, it) } ?: false

        override fun setGameControls(on: Boolean) {
            appId?.let { GameControlsPrefs.set(this@X11Window, it, on) }
        }

        override val cast: StateFlow<CastState?> get() = castState
        override val castTargets: StateFlow<List<CastTarget>> get() = this@X11Window.castTargets
        override fun startCast(displayId: Int) = this@X11Window.startCast(displayId)
        override fun stopCast() = endCast()

        override fun wirelessDisplays() {
            // Android's own cast screen connects wireless displays; once connected, they're listed.
            val tries = listOf(Intent("android.settings.CAST_SETTINGS"), Intent(Settings.ACTION_WIRELESS_SETTINGS))
            tries.firstOrNull { runCatching { startActivity(it) }.isSuccess }
        }

        override fun windows(): List<XWindow> =
            sessionTag?.let { container.sessions.forWindowTag(it) }?.windows?.main.orEmpty()

        override fun showWindow(id: Long) {
            val session = sessionTag?.let { container.sessions.forWindowTag(it) } ?: return
            container.sessions.activateWindow(session.session.id, id)
        }

        override val usbDevices: StateFlow<List<UsbEntry>> get() = this@X11Window.usbDevices

        override fun setTouchMode(mode: TouchMode) {
            appId?.let { X11Input.setForApp(this@X11Window, it, mode) } ?: X11Input.setMode(this@X11Window, mode)
        }

        override fun ownTouchMode(): Boolean = appId?.let { X11Input.forApp(this@X11Window, it) } != null

        override fun resetTouchMode() {
            appId?.let { X11Input.setForApp(this@X11Window, it, null) }
        }

        override fun touchMode(): TouchMode = X11Input.mode(this@X11Window)

        override fun setLongPressRightClick(on: Boolean) = X11Input.setLongPressRightClick(this@X11Window, on)

        override fun longPressRightClick(): Boolean = X11Input.longPressRightClick(this@X11Window)

        override fun scale(): Int {
            val session = sessionTag?.let { container.sessions.forWindowTag(it) }
            session?.session?.uiScale?.let { return container.sessions.liveScale(session.session.id) ?: it }
            return appId?.let { X11Scale.forApp(this@X11Window, it) } ?: X11Scale.default(this@X11Window)
        }

        override fun defaultScale(): Int = X11Scale.default(this@X11Window)

        override fun setScale(percent: Int?) {
            val id = appId ?: return
            val session = sessionTag?.let { container.sessions.forWindowTag(it) }
            // At full resolution the slider is only for now: keeping a size is applying it.
            if (session?.session?.uiScale != null) {
                container.sessions.setLiveScale(session.session.id, percent)
                applyScale()
                return
            }
            X11Scale.set(this@X11Window, id, percent)
            applyScale()
            // A desktop's title bars are drawn in X pixels: redrawn for the new scale once the
            // slider rests, they keep their size on the phone.
            if (session?.app?.desktop == true) {
                rescale?.cancel()
                rescale = lifecycleScope.launch {
                    kotlinx.coroutines.delay(400)
                    container.sessions.rescaleDesktop(session.session.id)
                }
            }
        }

        override fun alwaysFullscreen(): Boolean = appId?.let { X11Fullscreen.always(this@X11Window, it) } ?: false

        override fun setAlwaysFullscreen(on: Boolean) {
            appId?.let { X11Fullscreen.set(this@X11Window, it, on) }
            applyFullscreen()
        }

        override fun titleBars(): TitleBars = appId?.let { DesktopTitleBars.forApp(this@X11Window, it) } ?: TitleBars.LARGE

        override fun setTitleBars(bars: TitleBars) {
            val id = appId ?: return
            DesktopTitleBars.set(this@X11Window, id, bars)
            sessionTag?.let { container.sessions.forWindowTag(it) }?.let { container.sessions.rescaleDesktop(it.session.id) }
        }

        override fun runningUiScale(): Int? = sessionTag?.let { container.sessions.forWindowTag(it) }?.session?.uiScale

        override fun restartAtScale(percent: Int, how: ScaleRestart) {
            val running = sessionTag?.let { container.sessions.forWindowTag(it) } ?: return
            val id = running.app.id
            if (how != ScaleRestart.THIS_SESSION) {
                X11Scale.set(this@X11Window, id, percent)
                X11Scale.setFullResolution(this@X11Window, id, how == ScaleRestart.ALWAYS)
            }
            // The application's context: this window closes with its session.
            val app = application
            container.sessions.restart(running.session.id, percent.takeIf { how == ScaleRestart.THIS_SESSION }) {
                app.startActivity(
                    Intent(app, com.daryan.tessera.MainActivity::class.java)
                        .setAction(com.daryan.tessera.MainActivity.ACTION_LAUNCH_APP)
                        .putExtra(com.daryan.tessera.MainActivity.EXTRA_APP_ID, id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }

        override fun openPermissions(appId: String) {
            (application as LauncherApplication).container.showAppRequests.value = appId
            startActivity(Intent(this@X11Window, com.daryan.tessera.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        override fun brightnessBehind(area: Rect, result: (Float) -> Unit) {
            val view = lorieView
            // Only for what's on the phone, while it's in front and drawing.
            if (cast != null || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
            if (view.width == 0 || !view.holder.surface.isValid) return
            val at = IntArray(2).also(view::getLocationInWindow)
            val src = Rect(area).apply { offset(-at[0], -at[1]) }
            if (!src.intersect(0, 0, view.width, view.height)) return
            // A few pixels are enough: the copy is scaled down to fit.
            val sample = Bitmap.createBitmap(4, 12, Bitmap.Config.ARGB_8888)
            PixelCopy.request(view, src, sample, { status ->
                val brightness = if (status == PixelCopy.SUCCESS) luminance(sample) else null
                brightness?.let(result)
                sample.recycle()
            }, Handler(Looper.getMainLooper()))
        }

        override fun displaySettings() {
            startActivity(Intent().setClassName(this@X11Window, "com.termux.x11.LoriePreferences"))
        }

        override fun close(sessionId: String?) {
            val id = windowId
            if (id != null && sessionId != null) {
                // Just this window, the way its own close button would; the task follows.
                container.sessions.closeWindow(sessionId, id)
                return
            }
            sessionId?.let { container.sessions.stop(it) }
            finishAndRemoveTask()
        }
    }
}

private const val TAP_WINDOW_MS = 1500L
/** X's button for a mouse's Back (BTN_SIDE). */
private const val MOUSE_BACK_BUTTON = 8
private const val DESKTOP_PREFS = "desktop"
private const val KEY_PINS = "dock_pins"
private const val KEY_AUTO_HIDE = "dock_auto_hide"
private const val KEY_START_SCALE = "start_menu_scale"
private const val KEY_DOCK_SCALE = "dock_scale"
private const val KEY_QUICK_HINT = "quick_settings_seen"
private const val KEY_RECENT = "recent_apps"
private const val KEY_LAST_OPEN = "last_open"
private const val RECENT_COUNT = 6

/** A soft gradient for a desktop's background, where the phone's wallpaper can't be read. */
private fun gradientWallpaper(top: Int, bottom: Int): Bitmap =
    Bitmap.createBitmap(270, 540, Bitmap.Config.ARGB_8888).also { b ->
        Canvas(b).drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, 540f, top, bottom, Shader.TileMode.CLAMP) })
    }

/**
 * Average perceived brightness of [bitmap], 0 (black) to 1 (white); null when it holds nothing
 * to go by. A copy of a surface whose pixels carry no alpha comes back fully transparent, with
 * its colors gone, which would read as black.
 */
private fun luminance(bitmap: Bitmap): Float? {
    val pixels = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
    if (pixels.all { it ushr 24 == 0 }) return null
    return pixels.map { c ->
        (0.2126f * (c shr 16 and 0xff) + 0.7152f * (c shr 8 and 0xff) + 0.0722f * (c and 0xff)) / 255f
    }.average().toFloat()
}

enum class MouseButton(val stub: Int) {
    LEFT(InputStub.BUTTON_LEFT),
    RIGHT(InputStub.BUTTON_RIGHT),
    MIDDLE(InputStub.BUTTON_MIDDLE),
}

/** A cast in progress, to the display named [display]. */
data class CastState(val display: String)

enum class UsbState(private val labelRes: Int) {
    IN_USE(R.string.x11win_usb_in_use),
    NEXT_LAUNCH(R.string.x11win_usb_next_launch),
    NOT_SHARED(R.string.x11win_usb_not_shared);

    val label: String get() = AppStrings.get(labelRes)
}

/** A plugged-in USB device, as the window's side menu lists it. */
data class UsbEntry(val path: String, val label: String, val detail: String, val state: UsbState)

/** Termux:X11's touchMode preference values. */
enum class TouchMode(
    val pref: String,
    private val labelRes: Int,
    private val detailRes: Int,
) {
    DIRECT("3", R.string.x11win_touch_direct, R.string.x11win_touch_direct_detail),
    TOUCHPAD("1", R.string.x11win_touch_touchpad, R.string.x11win_touch_touchpad_detail),
    SIMULATED("2", R.string.x11win_touch_simulated, R.string.x11win_touch_simulated_detail);

    val label: String get() = AppStrings.get(labelRes)
    val detail: String get() = AppStrings.get(detailRes)
}

/**
 * How fingers drive every Linux window: Termux:X11's settings, which each window reads (and
 * follows live). Set from the launcher's side menu or a window's own panel.
 */
object X11Input {
    private fun prefs(c: android.content.Context) =
        c.getSharedPreferences("${c.packageName}_preferences", android.content.Context.MODE_PRIVATE)

    fun mode(c: android.content.Context): TouchMode {
        val v = prefs(c).getString("touchMode", TouchMode.DIRECT.pref)
        return TouchMode.entries.firstOrNull { it.pref == v } ?: TouchMode.DIRECT
    }

    fun setMode(c: android.content.Context, mode: TouchMode) = prefs(c).edit().putString("touchMode", mode.pref).apply()

    // Termux:X11 has one mode for every window. Apps differ (GTK 4 apps take touch, an old game
    // only clicks), so each may keep its own, put in force as its window comes to the front (#22).
    private fun own(c: android.content.Context) = c.getSharedPreferences("x11_input", android.content.Context.MODE_PRIVATE)

    private fun named(name: String?) = TouchMode.entries.firstOrNull { it.name == name }

    /** The mode of apps without their own: the side menu's choice. */
    fun defaultMode(c: android.content.Context): TouchMode = named(own(c).getString(DEFAULT, null)) ?: mode(c)

    fun setDefaultMode(c: android.content.Context, mode: TouchMode) {
        own(c).edit().putString(DEFAULT, mode.name).apply()
        setMode(c, mode)
    }

    /** [appId]'s own mode, or null when it follows the default. */
    fun forApp(c: android.content.Context, appId: String): TouchMode? = named(own(c).getString(APP + appId, null))

    /** Gives [appId] its own mode, in force at once; null goes back to the default. */
    fun setForApp(c: android.content.Context, appId: String, mode: TouchMode?) {
        val edit = own(c).edit()
        // What's in force now is the default, until an app's own replaces it there.
        if (!own(c).contains(DEFAULT)) edit.putString(DEFAULT, mode(c).name)
        if (mode == null) edit.remove(APP + appId) else edit.putString(APP + appId, mode.name)
        edit.apply()
        apply(c, appId)
    }

    /** Puts [appId]'s mode in force, as its window comes to the front. */
    fun apply(c: android.content.Context, appId: String?) {
        val wanted = appId?.let { forApp(c, it) } ?: defaultMode(c)
        if (wanted != mode(c)) setMode(c, wanted)
    }

    private const val DEFAULT = "default"
    private const val APP = "app/"

    /** Touch and hold right-clicks in the pointer modes (Termux:X11's longPressRightClick). */
    fun longPressRightClick(c: android.content.Context) = prefs(c).getBoolean("longPressRightClick", true)

    fun setLongPressRightClick(c: android.content.Context, on: Boolean) =
        prefs(c).edit().putBoolean("longPressRightClick", on).apply()
}

/** What the phone's Back button does in an app's window (#40). */
enum class BackAction(private val labelRes: Int, private val detailRes: Int) {
    KEYBOARD(R.string.x11win_back_keyboard, R.string.x11win_back_keyboard_detail),
    ESCAPE(R.string.x11win_back_escape, R.string.x11win_back_escape_detail),
    BROWSER_BACK(R.string.x11win_back_browser, R.string.x11win_back_browser_detail),
    MOUSE_BACK(R.string.x11win_back_mouse, R.string.x11win_back_mouse_detail);

    val label: String get() = AppStrings.get(labelRes)
    val detail: String get() = AppStrings.get(detailRes)
}

/** Each app's [BackAction]; the keyboard unless it has its own. */
object X11Back {
    private const val PREFS = "x11_back"

    private fun prefs(c: android.content.Context) = c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    fun forApp(c: android.content.Context, appId: String): BackAction =
        BackAction.entries.firstOrNull { it.name == prefs(c).getString(appId, null) } ?: BackAction.KEYBOARD

    fun set(c: android.content.Context, appId: String, action: BackAction) = prefs(c).edit().apply {
        if (action == BackAction.KEYBOARD) remove(appId) else putString(appId, action.name)
    }.apply()
}

/**
 * How tall a desktop's window title bars are on the phone, whatever its scale (#57); or none of
 * Tessera's, leaving xfwm4 on whatever theme the user sets in its own settings.
 */
enum class TitleBars(private val labelRes: Int, val dp: Int?) {
    SMALL(R.string.x11win_title_bars_small, 28),
    MEDIUM(R.string.x11win_title_bars_medium, 34),
    LARGE(R.string.x11win_title_bars_large, 40),
    OWN(R.string.x11win_title_bars_own, null);

    val label: String get() = AppStrings.get(labelRes)
}

/** Each desktop's [TitleBars]; large unless it has its own. */
object DesktopTitleBars {
    private const val PREFS = "desktop_title_bars"

    private fun prefs(c: android.content.Context) = c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    fun forApp(c: android.content.Context, appId: String): TitleBars =
        TitleBars.entries.firstOrNull { it.name == prefs(c).getString(appId, null) } ?: TitleBars.LARGE

    fun set(c: android.content.Context, appId: String, bars: TitleBars) = prefs(c).edit().apply {
        if (bars == TitleBars.LARGE) remove(appId) else putString(appId, bars.name)
    }.apply()
}

/**
 * Apps that take the whole screen even when their window doesn't ask to be full screen (#48);
 * the phone's bars come back with a swipe from an edge.
 */
object X11Fullscreen {
    private const val PREFS = "x11_fullscreen"

    private fun prefs(c: android.content.Context) = c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    fun always(c: android.content.Context, appId: String): Boolean = prefs(c).getBoolean(appId, false)

    fun set(c: android.content.Context, appId: String, on: Boolean) = prefs(c).edit().apply {
        if (on) putBoolean(appId, true) else remove(appId)
    }.apply()
}

/**
 * Whether the keyboard opens and closes by itself as an app's focus enters and leaves text
 * fields; on unless turned off for the app (#56), which leaves it to Back and the panel.
 */
object X11AutoKeyboard {
    private const val PREFS = "x11_auto_keyboard"

    private fun prefs(c: android.content.Context) = c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    fun on(c: android.content.Context, appId: String): Boolean = prefs(c).getBoolean(appId, true)

    fun set(c: android.content.Context, appId: String, on: Boolean) = prefs(c).edit().apply {
        if (on) remove(appId) else putBoolean(appId, false)
    }.apply()
}

/**
 * How big each app draws: the X screen is the window's size divided by a scale, in percent (250
 * makes a 1440-pixel-wide window a 576-pixel screen, so everything is 2.5 times as big). Each
 * app keeps its own, set from its window's panel; without one it follows Termux:X11's display
 * setting, which the launcher sets from the phone's density.
 */
object X11Scale {
    const val MIN = 100
    const val MAX = 400
    private const val PREFS = "x11_scale"

    /** The display setting's scale, which apps without their own use. */
    fun default(c: android.content.Context): Int =
        c.getSharedPreferences("${c.packageName}_preferences", android.content.Context.MODE_PRIVATE).getInt("displayScale", 100)

    /** [appId]'s own scale, or null when it follows the default. */
    fun forApp(c: android.content.Context, appId: String): Int? =
        c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getInt(appId, 0).takeIf { it > 0 }

    /** Sets [appId]'s scale; null goes back to the default. */
    fun set(c: android.content.Context, appId: String, percent: Int?) =
        c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().apply {
            if (percent == null) remove(appId) else putInt(appId, percent.coerceIn(MIN, MAX))
        }.apply()

    /**
     * Whether [appId] draws at the window's full resolution, its interface enlarged by its scale
     * ([com.daryan.tessera.container.Session.uiScale]), rather than on a smaller screen that is
     * stretched. Sharper, but the app must start again for it, and not every app enlarges all
     * of itself.
     */
    fun fullResolution(c: android.content.Context, appId: String): Boolean =
        c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getBoolean(FULL + appId, false)

    fun setFullResolution(c: android.content.Context, appId: String, on: Boolean) =
        c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putBoolean(FULL + appId, on).apply()

    /** The interface scale a session of [appId] starts with: its scale at full resolution, else null. */
    fun uiScaleFor(c: android.content.Context, appId: String): Int? =
        if (fullResolution(c, appId)) forApp(c, appId) ?: default(c) else null

    /**
     * The X screen's scale for an app that enlarges itself by [uiScale] and should look [live]
     * percent large: only what's left over is stretched, so at [uiScale] its pixels are the
     * window's. Below 100 the screen is larger than the window and shrunk to fit it.
     */
    fun screenOverride(live: Int, uiScale: Int): Int =
        (live * 100 / uiScale.coerceAtLeast(1)).coerceAtLeast(MIN_OVERRIDE)

    /** The lowest the slider goes: at full resolution, no X screen over twice the window's size. */
    fun minLive(uiScale: Int?): Int = uiScale?.let { maxOf(MIN, (it * MIN_OVERRIDE + 99) / 100) } ?: MIN

    private const val MIN_OVERRIDE = 50

    /** Key prefix of the full-resolution switches, apart from the apps' scales (ints). */
    private const val FULL = "full/"
}

/** How [X11Actions.restartAtScale] applies a size. */
enum class ScaleRestart {
    /** At full resolution, at this size, from now on. */
    ALWAYS,
    /** At full resolution, at this size, until the app closes; then as it was saved. */
    THIS_SESSION,
    /** Back to a stretched screen, the slider live and kept, at this size from now on. */
    STRETCHED,
}

/**
 * What an X11 window's side menu and the trackpad can ask of the session. The pointer and
 * keyboard half is [InputSink], shared with the sinks that drive a PC over USB or Bluetooth, so
 * the trackpad works the same against any of them.
 */
interface X11Actions : com.daryan.tessera.input.InputSink {
    fun toggleKeyboard()
    /** The cast in progress, or null; while there is one, the phone is a trackpad. */
    val cast: StateFlow<CastState?>
    /** Displays there are to cast to, as they come and go. */
    val castTargets: StateFlow<List<CastTarget>>
    fun startCast(displayId: Int)
    fun stopCast()
    /** Opens Android's screen for connecting a wireless display. */
    fun wirelessDisplays()
    /** The app's own windows, to pick which one the cast shows. */
    fun windows(): List<XWindow>
    fun showWindow(id: Long)
    val usbDevices: StateFlow<List<UsbEntry>>
    /** Sets how fingers drive this app, which keeps it as its own ([X11Input.forApp]). */
    fun setTouchMode(mode: TouchMode)
    fun touchMode(): TouchMode
    /** Whether this app has a mode of its own, rather than the one every app starts with. */
    fun ownTouchMode(): Boolean
    /** Back to the mode of apps without their own. */
    fun resetTouchMode()
    fun setLongPressRightClick(on: Boolean)
    fun longPressRightClick(): Boolean
    /** What the phone's Back button does in this app ([X11Back]); kept per app. */
    fun backAction(): BackAction
    fun setBackAction(action: BackAction)
    /** Whether the keyboard follows the app's text fields ([X11AutoKeyboard]); kept per app. */
    fun autoKeyboard(): Boolean
    fun setAutoKeyboard(on: Boolean)
    /** Whether the app shows [com.daryan.tessera.ui.GameControls]; kept per app. */
    fun gameControls(): Boolean
    fun setGameControls(on: Boolean)
    /** The app's scale in percent ([X11Scale]), and the one it would have without its own. */
    fun scale(): Int
    fun defaultScale(): Int
    /** Whether the app always takes the whole screen ([X11Fullscreen]); applies at once. */
    fun alwaysFullscreen(): Boolean
    fun setAlwaysFullscreen(on: Boolean)
    /** A desktop's title bars ([DesktopTitleBars]); setting them redraws them at once. */
    fun titleBars(): TitleBars
    fun setTitleBars(bars: TitleBars)
    /**
     * Resizes the app's screen to [percent] at once; null resets it. It keeps the size for the
     * app, except at full resolution, where it lasts until the app closes unless [restartAtScale]
     * applies it.
     */
    fun setScale(percent: Int?)
    /** The interface scale the running app started with at full resolution, or null when stretched. */
    fun runningUiScale(): Int?
    /** Closes the app and starts it again at [percent], the way [how] says. */
    fun restartAtScale(percent: Int, how: ScaleRestart)
    fun openPermissions(appId: String)
    fun displaySettings()
    fun close(sessionId: String?)
    /**
     * How bright the app's picture is in [area] (window pixels), 0 to 1, given to [result] when
     * it's known; nothing comes back while the picture isn't on the phone.
     */
    fun brightnessBehind(area: Rect, result: (Float) -> Unit)

    companion object {
        /** Key combinations the button offers, in Android key codes. */
        val SHORTCUTS = listOf(
            "Esc" to intArrayOf(KeyEvent.KEYCODE_ESCAPE),
            "Enter" to intArrayOf(KeyEvent.KEYCODE_ENTER),
            "Tab" to intArrayOf(KeyEvent.KEYCODE_TAB),
            "Ctrl+C" to intArrayOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_C),
            "Ctrl+V" to intArrayOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_V),
            "Ctrl+Z" to intArrayOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_Z),
            "Ctrl+A" to intArrayOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_A),
            "Alt+Tab" to intArrayOf(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_TAB),
            "Alt+F4" to intArrayOf(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_F4),
            "F11" to intArrayOf(KeyEvent.KEYCODE_F11),
            "←" to intArrayOf(KeyEvent.KEYCODE_DPAD_LEFT),
            "→" to intArrayOf(KeyEvent.KEYCODE_DPAD_RIGHT),
            "↑" to intArrayOf(KeyEvent.KEYCODE_DPAD_UP),
            "↓" to intArrayOf(KeyEvent.KEYCODE_DPAD_DOWN),
        )
    }
}
