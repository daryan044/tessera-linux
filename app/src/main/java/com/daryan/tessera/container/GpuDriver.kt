// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import com.daryan.tessera.AppStrings
import com.daryan.tessera.R
import java.io.File

/**
 * Hardware graphics for GUI apps: our own Mesa build (scripts/gpu/build-mesa.sh) with Zink
 * giving OpenGL over Vulkan, using Turnip on Adreno (/dev/kgsl-3d0) or PanVK (built from source
 * by scripts/gpu/build-panvk.sh) on Mali (/dev/mali0). It lives apart from the distro's Mesa,
 * in [GUEST_DIR], and apps are pointed at it through their environment ([ENV]), so turning it
 * off is just not doing that.
 */
object GpuDriver {
    const val GUEST_DIR = "/opt/tessera-gpu"
    /** Adreno's GPU device; world-readable and writable, so apps need no group for it. */
    const val KGSL = "/dev/kgsl-3d0"
    /** ARM Mali's kbase GPU device; world-readable and writable on stock Android BSPs. */
    const val MALI = "/dev/mali0"
    private const val TAG = "GpuDriver"

    /** Whether the phone has an Adreno GPU node the app can open. */
    fun isAdreno(): Boolean = File(KGSL).canRead()

    /** Whether the phone has a Mali GPU node the app can open. */
    fun isMali(): Boolean = File(MALI).canRead()

    /** Whether the GPU is a Mali, driven by PanVK; an Adreno wins if a phone somehow has both. */
    fun onMali(): Boolean = !isAdreno() && isMali()

    /** The GPU device node to hand to containers. */
    fun deviceNode(): String = if (onMali()) MALI else KGSL

    /**
     * What makes apps use it. Frames reach the X server as plain images: Termux:X11's DRI3
     * hangs Mesa (see LIBGL_DRI3_DISABLE), so GLX goes through Zink's Kopper "DRI2" path and
     * Vulkan presents in software ("sw"), without SysV shared memory, which Android doesn't
     * have ("noshm": with it, presenting dies of SIGBUS). Checked on an Adreno 740: glxgears
     * at ~240 fps, Firefox and HandBrake (GTK 4, EGL) drawing. Turnip's own options come from
     * the app's [GpuFix]es; see [env].
     */
    private val ENV = mapOf(
        "LD_LIBRARY_PATH" to "$GUEST_DIR/lib",
        "__GLX_VENDOR_LIBRARY_NAME" to "mesa",
        "__EGL_VENDOR_LIBRARY_FILENAMES" to "$GUEST_DIR/share/glvnd/egl_vendor.d/50_mesa.json",
        "VK_ICD_FILENAMES" to "$GUEST_DIR/share/vulkan/icd.d/freedreno_icd.aarch64.json",
        "LIBGL_DRIVERS_PATH" to "$GUEST_DIR/lib/dri",
        "MESA_LOADER_DRIVER_OVERRIDE" to "zink",
        "GALLIUM_DRIVER" to "zink",
        "MESA_VK_WSI_DEBUG" to "sw,noshm",
        "LIBGL_KOPPER_DRI2" to "1",
    )

    /** What makes an app use the driver, with [fixes] for its drawing bugs. */
    fun env(fixes: Set<GpuFix>, mali: Boolean = onMali()): Map<String, String> =
        if (mali) {
            buildMap {
                putAll(ENV)
                put("VK_ICD_FILENAMES", "$GUEST_DIR/share/vulkan/icd.d/panfrost_icd.aarch64.json")
                // Required by PanVK for experimental Valhall v9 (JM) kbase support.
                put("PAN_I_WANT_A_BROKEN_VULKAN_DRIVER", "1")
                if (GpuFix.SYNC_DRAWS in fixes) put("PAN_MESA_DEBUG", "sync")
            }
        } else {
            ENV + ("TU_DEBUG" to (listOf("noconform") + fixes.map { it.tuDebug }).joinToString(","))
        }

    private val turnipBundle = OptBundle(GUEST_DIR, "gpu/mesa-turnip.tgz", "gpu/VERSION", TAG)
    // Overlay containing only libvulkan_panfrost.so and its ICD manifest, unpacked next to Zink/EGL/GLX.
    private val panvkBundle = OptBundle(
        GUEST_DIR,
        "gpu/mesa-panvk.tgz",
        "gpu/VERSION-panvk",
        TAG,
        markerName = ".version-panvk",
        wipeBeforeExtract = false,
    )

    /**
     * Whether this build carries the driver and the phone has a GPU the app can open, of a model
     * it drives: an Adreno Turnip knows, or a Mali on [TESTED_MALI]. Any other gets no Vulkan
     * device, so Zink has nothing to draw with and every GL app shows a black window, as an
     * Adreno 710 did (#20); software drawing works.
     */
    fun available(context: Context): Boolean = when {
        isAdreno() -> turnipBundle.available(context) && supports(renderer(context))
        isMali() -> turnipBundle.available(context) && panvkBundle.available(context) && supportsMali(renderer(context))
        else -> false
    }

    /**
     * The Mali models PanVK has been seen drawing on, through Android's kbase driver (#71). It's
     * off elsewhere: PanVK has no Midgard (Mali-T) support at all, and the CSF ones (G710 and
     * later, Immortalis) are untried. Add a model once someone confirms it in #37.
     */
    internal val TESTED_MALI = listOf("G52", "G57")

    /** Whether [renderer] ("Mali-G57 MC2") is a Mali on [TESTED_MALI]; false when unknown. */
    internal fun supportsMali(renderer: String?): Boolean {
        val model = renderer?.let { Regex("""Mali-(G\d+)(?!\d)""").find(it) }?.groupValues?.get(1) ?: return false
        return model in TESTED_MALI
    }

    /**
     * The Adreno models with 700 and 800 numbers that the bundled Mesa's Turnip has (Mesa 26.2:
     * src/freedreno/common/freedreno_devices.py); others in those series are newer than it.
     * Older series are left alone: Turnip has nearly all of them, under names that don't always
     * match Android's (Android's 662 is Mesa's 644).
     */
    private val TURNIP_7XX_8XX = setOf(702, 704, 725, 730, 735, 740, 750, 810, 829, 830, 840)

    /** Whether Turnip drives the GPU Android names [renderer] ("Adreno (TM) 740"); true when unknown. */
    internal fun supports(renderer: String?): Boolean {
        val model = renderer?.let { Regex("""Adreno\D{0,8}?(\d{3})(?!\d)""").find(it) }?.groupValues?.get(1)?.toInt() ?: return true
        return model !in 700..899 || model in TURNIP_7XX_8XX
    }

    /** What the diagnostics say about the GPU. */
    fun describe(context: Context): String {
if (isAdreno()) {
            val name = renderer(context) ?: return AppStrings.get(R.string.gpudriver_adreno_unknown)
            return if (supports(name)) name else AppStrings.get(R.string.gpudriver_unsupported_renderer, name)
        }
        if (isMali()) {
            val name = renderer(context) ?: return AppStrings.get(R.string.gpudriver_mali_unknown)
            return if (supportsMali(name)) AppStrings.get(R.string.gpudriver_mali_tested, name)
            else AppStrings.get(R.string.gpudriver_mali_untested, name, TESTED_MALI.joinToString())
        }
        return AppStrings.get(R.string.gpudriver_none, KGSL.substringAfterLast('/'), MALI.substringAfterLast('/'))
    }

    @Volatile private var cachedRenderer: String? = null

    /**
     * The GPU's name, from Android's OpenGL ES ("Adreno (TM) 710"), or null if it can't be read.
     * Asked once per system build: it takes an EGL context.
     */
    fun renderer(context: Context): String? {
        cachedRenderer?.let { return it.ifEmpty { null } }
        val prefs = context.getSharedPreferences(TAG, Context.MODE_PRIVATE)
        val key = "renderer:${android.os.Build.FINGERPRINT}"
        val name = prefs.getString(key, null) ?: (probeRenderer() ?: "").also { prefs.edit().putString(key, it).apply() }
        cachedRenderer = name
        return name.ifEmpty { null }
    }

    /** On a thread of its own, so no context current on the caller's (Termux:X11's) is touched. */
    private fun probeRenderer(): String? {
        var name: String? = null
        val t = Thread({ name = runCatching(::eglRenderer).onFailure { android.util.Log.w(TAG, "reading the GPU's name", it) }.getOrNull() }, "gpu-probe")
        t.start()
        t.join(5000)
        return name
    }

    private fun eglRenderer(): String? {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, version, 0, version, 1)) return null
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val attrs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE,
        )
        if (!EGL14.eglChooseConfig(display, attrs, 0, configs, 0, 1, count, 0) || count[0] == 0) return null
        val config = configs[0] ?: return null
        val context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        if (context == EGL14.EGL_NO_CONTEXT) return null
        val surface = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        try {
            if (surface == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(display, surface, surface, context)) return null
            return GLES20.glGetString(GLES20.GL_RENDERER)
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, context)
            // Not eglTerminate: the display is the whole process's, and Termux:X11 draws with it.
        }
    }

    /** Whether this build's driver is unpacked in [rootfs], ready to use. */
    fun installed(context: Context, rootfs: File): Boolean =
        available(context) &&
            turnipBundle.installed(context, rootfs) &&
            (isAdreno() || panvkBundle.installed(context, rootfs))

    /** Unpacks the driver into [rootfs]; see [OptBundle.install]. */
    fun install(context: Context, rootfs: File): Boolean =
        turnipBundle.install(context, rootfs) &&
            (isAdreno() || !isMali() || panvkBundle.install(context, rootfs))

    /** Whether this build's driver is in the chroot system; known once [installAsRoot] ran. */
    fun installedAsRoot(context: Context): Boolean =
        available(context) &&
            turnipBundle.installedAsRoot(context) &&
            (isAdreno() || panvkBundle.installedAsRoot(context))

    /** Unpacks the driver into the chroot system; see [OptBundle.installAsRoot]. */
    fun installAsRoot(context: Context, rootfs: File, su: String): Boolean =
        turnipBundle.installAsRoot(context, rootfs, su) &&
            (isAdreno() || !isMali() || panvkBundle.installAsRoot(context, rootfs, su))
}

/**
 * Workarounds for drawing bugs in the driver, chosen per app from its Graphics fixes menu. Each
 * is a Turnip option (TU_DEBUG); [default] ones are on until the user turns them off. Those that
 * PanVK has too ([onMali]) are the only ones offered on a Mali; see [GpuDriver.env].
 */
enum class GpuFix(val tuDebug: String, val default: Boolean, val onMali: Boolean = false) {
    /**
     * UBWC, Adreno's framebuffer compression, off. With it, some frames of Chromium-based apps
     * (VS Code) reach the window with only every sixth 16x16 block drawn, the rest black, until
     * the next frame. Costs memory bandwidth.
     */
    NO_COMPRESSION("noubwc", true),

    /** Draws straight to memory instead of in tiles (GMEM), for parts drawn wrong or missing. */
    DIRECT_RENDERING("sysmem", false),

    /** Flushes caches and waits after every draw, for flicker and half-drawn frames. Slow. */
    SYNC_DRAWS("flushall,syncdraw", false, onMali = true),
}
