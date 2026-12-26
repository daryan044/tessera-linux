// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlathubLinksTest {
    @Test fun `an app's page, with or without a language`() {
        assertEquals("org.gimp.GIMP", FlathubLinks.appId("https://flathub.org/apps/org.gimp.GIMP"))
        assertEquals("org.gimp.GIMP", FlathubLinks.appId("https://flathub.org/en/apps/org.gimp.GIMP"))
        assertEquals("org.gimp.GIMP", FlathubLinks.appId("https://www.flathub.org/de/apps/org.gimp.GIMP/"))
        assertEquals("org.gimp.GIMP", FlathubLinks.appId("https://flathub.org/apps/details/org.gimp.GIMP"))
        assertEquals("io.github.Micro856.KittiesGtk", FlathubLinks.appId("https://flathub.org/en/apps/io.github.Micro856.KittiesGtk?x=1#top"))
        assertEquals("org.gimp.GIMP", FlathubLinks.appId("  http://flathub.org/apps/org.gimp.GIMP "))
    }

    @Test fun `a flatpakref link, in either scheme`() {
        val ref = "dl.flathub.org/repo/appstream/com.vscodium.codium.flatpakref"
        assertEquals("com.vscodium.codium", FlathubLinks.appId("https://$ref"))
        assertEquals("com.vscodium.codium", FlathubLinks.appId("flatpak+https://$ref"))
        assertEquals("com.vscodium.codium", FlathubLinks.appId("appstream://com.vscodium.codium"))
        assertEquals("com.vscodium.codium", FlathubLinks.appId("appstream:com.vscodium.codium"))
    }

    @Test fun `not an app of Flathub's`() {
        assertNull(FlathubLinks.appId("https://flathub.org/"))
        assertNull(FlathubLinks.appId("https://flathub.org/apps/search?q=gimp"))
        assertNull(FlathubLinks.appId("https://flathub.org/apps/collection/popular"))
        assertNull(FlathubLinks.appId("https://flathub.org/en/apps/org.gimp.GIMP/reviews"))
        assertNull(FlathubLinks.appId("https://flathub.org/apps/gimp"))
        assertNull(FlathubLinks.appId("https://example.org/apps/org.gimp.GIMP"))
        assertNull(FlathubLinks.appId("https://flathub.org.evil.example/apps/org.gimp.GIMP"))
        assertNull(FlathubLinks.appId("https://example.org/repo/appstream/org.gimp.GIMP.flatpakref"))
        assertNull(FlathubLinks.appId("javascript://flathub.org/apps/org.gimp.GIMP"))
        assertNull(FlathubLinks.appId("https://flathub.org/apps/org.gimp.GIMP;rm -rf"))
    }

    @Test fun `a flatpakref file`() {
        val ref = """
            [Flatpak Ref]
            Name=org.gimp.GIMP
            Branch=stable
            Title=GNU Image Manipulation Program
            IsRuntime=false
            Url=https://dl.flathub.org/repo/
            GPGKey=mQINBFlD2sABEADsiUZUO...
        """.trimIndent()
        assertEquals("org.gimp.GIMP", FlathubLinks.fromRef(ref))
    }

    @Test fun `a flatpakref from elsewhere, or of a runtime`() {
        assertNull(FlathubLinks.fromRef("[Flatpak Ref]\nName=org.gimp.GIMP\nUrl=https://example.org/repo/"))
        assertNull(FlathubLinks.fromRef("[Flatpak Ref]\nName=org.freedesktop.Platform\nIsRuntime=true\nUrl=https://dl.flathub.org/repo/"))
        assertNull(FlathubLinks.fromRef("[Other]\nName=org.gimp.GIMP\nUrl=https://dl.flathub.org/repo/"))
        assertNull(FlathubLinks.fromRef("not a keyfile at all"))
    }
}
