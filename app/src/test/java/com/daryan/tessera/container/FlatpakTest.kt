// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import com.daryan.tessera.TestStrings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FlatpakTest {
    @Before fun setUp() = TestStrings.install()
    // As installed on the test phone (trimmed).
    private val files = mapOf(
        "/var/lib/flatpak/app/io.mpv.Mpv/current/active/metadata" to """
            [Application]
            name=io.mpv.Mpv
            runtime=org.freedesktop.Platform/aarch64/25.08
            sdk=org.freedesktop.Sdk/aarch64/25.08
            command=mpv

            [Environment]
            XCURSOR_PATH=/run/host/user-share/icons:/run/host/share/icons
            LC_NUMERIC=C
        """.trimIndent(),
        "/var/lib/flatpak/runtime/org.freedesktop.Platform/aarch64/25.08/active/metadata" to """
            [Runtime]
            name = org.freedesktop.Platform

            [Environment]
            GI_TYPELIB_PATH = /app/lib/girepository-1.0
            XDG_DATA_DIRS = /app/share:/usr/share:/usr/share/runtime/share:/run/host/user-share:/run/host/share

            [Extension org.freedesktop.Platform.GL]
            versions = 25.08;25.08-extra;1.4
            version = 1.4
            directory = lib/aarch64-linux-gnu/GL
        """.trimIndent(),
        "/var/lib/flatpak/runtime/org.freedesktop.Platform.GL.default/aarch64/25.08/active/files/.ref" to "",
    )

    private fun resolve(id: String = "io.mpv.Mpv", have: Map<String, String> = files) = runBlocking { Flatpak.resolve(id) { have[it] } }

    @Test fun `resolves the app, its runtime and the runtime's GL extension`() {
        val ref = resolve()!!
        assertEquals("/var/lib/flatpak/app/io.mpv.Mpv/current/active/files", ref.appDir)
        assertEquals("/var/lib/flatpak/runtime/org.freedesktop.Platform/aarch64/25.08/active/files", ref.runtimeDir)
        assertEquals("/var/lib/flatpak/runtime/org.freedesktop.Platform.GL.default/aarch64/25.08/active/files", ref.glDir)
        assertEquals("/usr/lib/aarch64-linux-gnu/GL/default", ref.glMount)
        assertEquals("mpv", ref.command)
        assertEquals("C", ref.env["LC_NUMERIC"])
        assertEquals("/app/lib/girepository-1.0", ref.env["GI_TYPELIB_PATH"])
    }

    @Test fun `no GL extension installed means none mounted`() {
        val ref = resolve(have = files.filterKeys { !it.endsWith(".ref") })!!
        assertNull(ref.glDir)
        assertNull(ref.glMount)
    }

    @Test fun `missing app or runtime resolves to nothing`() {
        assertNull(resolve("org.example.Missing"))
        assertNull(resolve(have = files.filterKeys { "runtime/org.freedesktop.Platform/" !in it }))
    }

    @Test fun `the app's environment goes under the session's, with the theme's data dir first`() {
        val ref = resolve()!!
        val session = mapOf("XCURSOR_PATH" to "/opt/tessera-theme/share/icons", "XDG_DATA_DIRS" to "/tmp/.X11-unix/tessera-theme/share:/usr/local/share:/usr/share")
        val env = Flatpak.env(ref, gpu = false, sessionEnv = session)
        assertFalse("XCURSOR_PATH" in env)
        assertEquals("/tmp/.X11-unix/tessera-theme/share:/app/share:/usr/share:/usr/share/runtime/share", env["XDG_DATA_DIRS"])
        assertEquals("/app/lib:/usr/lib/aarch64-linux-gnu/GL/default/lib", env["LD_LIBRARY_PATH"])
        assertEquals("/usr/lib/aarch64-linux-gnu/GL/default/share/glvnd/egl_vendor.d", env["__EGL_VENDOR_LIBRARY_DIRS"])
        val gpu = Flatpak.env(ref, gpu = true, sessionEnv = session)
        assertEquals("/opt/tessera-gpu/lib:/app/lib", gpu["LD_LIBRARY_PATH"])
        assertFalse("__EGL_VENDOR_LIBRARY_DIRS" in gpu)
        // The XDG base folders flatpak run sets, under the session's home, unless it set them.
        assertEquals("/home/user/.config", env["XDG_CONFIG_HOME"])
        assertEquals("/home/user/.local/share", env["XDG_DATA_HOME"])
        val root = Flatpak.env(ref, gpu = false, sessionEnv = mapOf("HOME" to "/root", "XDG_CACHE_HOME" to "/tmp/cache"))
        assertEquals("/root/.local/state", root["XDG_STATE_HOME"])
        assertFalse("XDG_CACHE_HOME" in root)
        // The app's own PATH, as AAT sets it for its bundled Java; the usual two otherwise.
        assertEquals("/app/bin:/usr/bin", env["PATH"])
        val java = Flatpak.env(ref.copy(env = mapOf("PATH" to "/app/jre/bin:/app/bin:/usr/bin")), gpu = false, sessionEnv = session)
        assertEquals("/app/jre/bin:/app/bin:/usr/bin", java["PATH"])
        val partial = Flatpak.env(ref.copy(env = mapOf("PATH" to "/app/jre/bin")), gpu = false, sessionEnv = session)
        assertEquals("/app/jre/bin:/app/bin:/usr/bin", partial["PATH"])
    }

    @Test fun `setup and install scripts`() {
        assertTrue(Flatpak.isSetUp("[core]\nrepo_version=1\n\n[remote \"flathub\"]\nurl=https://dl.flathub.org/repo/\n"))
        assertFalse(Flatpak.isSetUp("[core]\n"))
        assertFalse(Flatpak.isSetUp(null))
        assertTrue("flatpak install -y --arch=aarch64 flathub io.mpv.Mpv;" in Flatpak.installScript("io.mpv.Mpv"))
        // Flushing each file: back on unless switched off, then off in the repo's [core].
        assertTrue(Flatpak.installScript("io.mpv.Mpv").startsWith("sed -i '/^fsync=/d' /var/lib/flatpak/repo/config; if [ "))
        assertTrue("""s/^\[core\]$/[core]\nfsync=false/""" in Flatpak.installScript("io.mpv.Mpv", fsync = false))
        assertTrue("fsync=false" in Flatpak.uninstallScript("io.mpv.Mpv", fsync = false))
        // The bubblewrap stand-in, written out and named to flatpak before it runs.
        val withStandIn = Flatpak.installScript("io.mpv.Mpv", bwrap = "#!/bin/sh\necho stand-in\n")
        assertTrue("cat > /tmp/.tessera-bwrap <<'TESSERA_BWRAP'\n#!/bin/sh\necho stand-in\nTESSERA_BWRAP\n" in withStandIn)
        assertTrue(withStandIn.indexOf("export FLATPAK_BWRAP=/tmp/.tessera-bwrap") < withStandIn.indexOf("flatpak install"))
        assertFalse("FLATPAK_BWRAP" in Flatpak.installScript("io.mpv.Mpv"))
        assertFalse(Flatpak.validId("io.mpv.Mpv; rm -rf /"))
        assertFalse(Flatpak.validId("mpv"))
    }

    @Test fun `flatpak-info names the app and a version that shares tmp, for cobalt`() {
        // #25: cobalt reads [Application] name, and [Instance] flatpak-version for TMPDIR.
        val ref = FlatpakRef(
            app = "com.google.Chrome",
            appDir = "/var/lib/flatpak/app/com.google.Chrome/current/active/files",
            runtimeDir = "/var/lib/flatpak/runtime/org.freedesktop.Platform/aarch64/25.08/active/files",
            command = "chrome",
        )
        val info = Ini.parse(Flatpak.info(ref))
        assertEquals("com.google.Chrome", info["Application"]?.get("name"))
        assertEquals("runtime/org.freedesktop.Platform/aarch64/25.08", info["Application"]?.get("runtime"))
        val (major, minor) = info["Instance"]!!["flatpak-version"]!!.split('.').map { it.toInt() }
        assertTrue(major > 1 || minor >= 12)
    }

    @Test fun `the zypak stand-ins pass the program and its arguments on`() {
        // `zypak-helper host - <program> <args>` (VSCodium, #18): the mode and fd list go.
        assertTrue("shift\nwhile [ \$# -gt 0 ] && [ \"\$1\" != - ]; do shift; done" in FlatpakSkeleton.ZYPAK_HELPER_SCRIPT)
        assertTrue(FlatpakSkeleton.ZYPAK_HELPER_SCRIPT.endsWith("exec \"\$@\"\n"))
        // Chrome takes --no-sandbox right after its program, before cobalt's flags.
        assertTrue(FlatpakSkeleton.CHROMIUM_SCRIPT.endsWith("exec \"\$p\" --no-sandbox \"\$@\"\n"))
    }

    @Test fun `the update check reads app ids, not flatpak's other words (#52)`() {
        val out = "org.mozilla.firefox\r\ncom.visualstudio.code\nLooking for updates…\n\norg.mozilla.firefox\n"
        assertEquals(listOf("org.mozilla.firefox", "com.visualstudio.code"), Flatpak.parseUpdates(out))
        assertEquals(emptyList<String>(), Flatpak.parseUpdates(""))
    }

    @Test fun `one app's update names it, and is checked for it alone`() {
        val one = Flatpak.updateScript(id = "org.gimp.GIMP")
        assertTrue(one.contains("flatpak update -y --arch=aarch64 org.gimp.GIMP;"))
        assertTrue(one.contains("grep -qx 'org.gimp.GIMP'"))
        assertTrue(Flatpak.updateScript().contains("flatpak update -y --arch=aarch64;"))
        assertThrows(IllegalArgumentException::class.java) { Flatpak.updateScript(id = "x; rm -rf /") }
    }

    @Test fun `translations come in the phone's language, and English (#34)`() {
        assertEquals("de;en", Flatpak.languages(java.util.Locale.GERMANY))
        assertEquals("pt;en", Flatpak.languages(java.util.Locale("pt", "BR")))
        assertEquals("en", Flatpak.languages(java.util.Locale.US))
        assertEquals("en", Flatpak.languages(java.util.Locale.UK))
        assertEquals("en", Flatpak.languages(java.util.Locale.ROOT))
        val install = Flatpak.installScript("io.mpv.Mpv", languages = "de;en")
        // Set before the install, so the app's translations come in German too.
        assertTrue(install.indexOf("flatpak config --set languages 'de;en'") in 0 until install.indexOf("flatpak install"))
        assertTrue("grep '\\.Locale/'" in install)
        assertTrue("flatpak config --set languages 'de;en'" in Flatpak.updateScript(languages = "de;en"))
        assertTrue("flatpak config --set languages 'fr;en'" in Flatpak.bundleInstallScript("/tmp/x.flatpak", "io.mpv.Mpv", languages = "fr;en"))
        assertThrows(IllegalArgumentException::class.java) { Flatpak.installScript("io.mpv.Mpv", languages = "de'; rm -rf /; '") }
    }

    @Test fun `the runtime's and the app's translations mount where flatpak run puts them (#34)`() {
        val ref = FlatpakRef(
            app = "org.gnome.Calculator",
            appDir = "/var/lib/flatpak/app/org.gnome.Calculator/current/active/files",
            runtimeDir = "/var/lib/flatpak/runtime/org.gnome.Platform/aarch64/49/active/files",
            command = "gnome-calculator",
        )
        val mounts = Flatpak.localeMounts(ref)
        assertEquals("/var/lib/flatpak/runtime/org.gnome.Platform.Locale/aarch64/49/active/files" to "/usr/share/runtime/locale", mounts.first())
        assertTrue("/var/lib/flatpak/runtime/org.gnome.Calculator.Locale/aarch64/stable/active/files" to "/app/share/runtime/locale" in mounts)
        // Only what's installed, once per place: the app's on its "beta" branch here.
        val installed = setOf(
            "/var/lib/flatpak/runtime/org.gnome.Platform.Locale/aarch64/49/active/files",
            "/var/lib/flatpak/runtime/org.gnome.Calculator.Locale/aarch64/beta/active/files",
        )
        assertEquals(
            listOf(
                "/var/lib/flatpak/runtime/org.gnome.Platform.Locale/aarch64/49/active/files" to "/usr/share/runtime/locale",
                "/var/lib/flatpak/runtime/org.gnome.Calculator.Locale/aarch64/beta/active/files" to "/app/share/runtime/locale",
            ),
            Flatpak.installedLocales(ref) { it in installed },
        )
        assertEquals(emptyList<Pair<String, String>>(), Flatpak.localeMounts(ref.copy(runtimeDir = "/elsewhere")))
    }
}
