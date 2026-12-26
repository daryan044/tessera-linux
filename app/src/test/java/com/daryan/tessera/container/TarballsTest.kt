// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Apps that come as tar archives (#73). */
class TarballsTest {
    @Test fun `an archive is told by its name`() {
        listOf("firefox-128.0.tar.bz2", "code-stable-arm64.tar.gz", "Telegram.TGZ", "app.tar.xz", "app.tar.zst", "app.tar").forEach {
            assertTrue(it, Tarballs.isArchive(it))
        }
        listOf("app.zip", "app.gz", "app.deb", "app.AppImage", "tarball").forEach { assertFalse(it, Tarballs.isArchive(it)) }
    }

    @Test fun `its folder is named for the app, without version, processor or extension`() {
        assertEquals("firefox", Tarballs.slug("firefox-128.0.tar.bz2"))
        assertEquals("code-stable", Tarballs.slug("code-stable-arm64-1735000000.tar.gz"))
        assertEquals("tsetup", Tarballs.slug("/storage/emulated/0/Download/tsetup.5.9.0.tar.xz"))
        assertEquals("Firefox", Tarballs.title("firefox-128.0.tar.bz2"))
    }

    @Test fun `only a program inside its own folder starts it`() {
        assertEquals("/opt/apps/firefox/firefox", Tarballs.exec("firefox", "/opt/apps/firefox/firefox\n"))
        assertEquals("/opt/apps/my-app/bin/My App", Tarballs.exec("my-app", "/opt/apps/my-app/bin/My App"))
        assertNull(Tarballs.exec("firefox", "/usr/bin/firefox"))
        assertNull(Tarballs.exec("firefox", "/opt/apps/firefox/../../../bin/sh"))
        assertNull(Tarballs.exec("firefox", "/opt/apps/firefox-evil/x"))
        assertNull(Tarballs.exec("firefox", "/opt/apps/firefox/"))
        assertNull(Tarballs.exec("firefox", ""))
        assertNull(Tarballs.exec("firefox", null))
    }

    @Test fun `an app of these is known by its id, and only its own folder is removed`() {
        val app = PermissionManifest(id = "tarball-firefox", name = "Firefox", exec = listOf("/opt/apps/firefox/firefox"))
        assertTrue(Tarballs.isTarball(app))
        assertEquals("/opt/apps/firefox", Tarballs.dirOf(app))
        assertNull(Tarballs.dirOf(app.copy(id = "firefox-esr")))
        assertEquals("rm -rf /opt/apps/firefox && echo Removed; test ! -e /opt/apps/firefox", Tarballs.removeScript("firefox"))
    }
}
