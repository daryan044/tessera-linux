// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.store

import com.daryan.tessera.container.Flatpak

/**
 * The Flathub app a link or a .flatpakref names (#68), so Tessera's Store can show it. Only
 * Flathub's own: it's the one remote Tessera sets up, so an app from anywhere else couldn't be
 * installed from the Store anyway.
 */
object FlathubLinks {
    private val HOSTS = setOf("flathub.org", "www.flathub.org", "beta.flathub.org")
    private val REF_HOSTS = setOf("dl.flathub.org", "flathub.org")

    /**
     * The app id in [link], or null when it isn't one of Flathub's app links:
     * - an app's page, `https://flathub.org/apps/<id>`, with or without a language
     *   (`/en/apps/<id>`) and in its older form (`/apps/details/<id>`)
     * - its .flatpakref, `https://dl.flathub.org/repo/appstream/<id>.flatpakref`, also with
     *   the `flatpak+https` scheme that Flathub's Install button uses
     * - `appstream:<id>`, which app stores on Linux open
     */
    fun appId(link: String): String? {
        val text = link.trim()
        if (text.startsWith("appstream:", ignoreCase = true)) {
            return text.substringAfter(':').trimStart('/').substringBefore('?').let(::valid)
        }
        val match = URL.matchEntire(text) ?: return null
        val (scheme, host, path) = match.destructured
        if (scheme.lowercase() !in setOf("https", "http", "flatpak+https")) return null
        val segments = path.substringBefore('?').substringBefore('#').split('/').filter { it.isNotEmpty() }
        return when (host.lowercase()) {
            in HOSTS -> {
                // [lang]/apps/[details]/<id>, and nothing after it.
                val at = segments.indexOf("apps").takeIf { it in 0..1 } ?: return null
                val rest = segments.drop(at + 1).let { if (it.firstOrNull() == "details") it.drop(1) else it }
                rest.singleOrNull()?.let(::valid)
            }
            in REF_HOSTS -> segments.lastOrNull()
                ?.takeIf { it.endsWith(FLATPAKREF, ignoreCase = true) }
                ?.dropLast(FLATPAKREF.length)
                ?.let(::valid)
            else -> null
        }
    }

    /**
     * The app a .flatpakref file's text names, or null when it isn't an app from Flathub's
     * repository (or isn't a .flatpakref at all).
     */
    fun fromRef(text: String): String? {
        var section: String? = null
        val keys = mutableMapOf<String, String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length - 1)
                continue
            }
            if (section != "Flatpak Ref") continue
            val eq = line.indexOf('=').takeIf { it > 0 } ?: continue
            keys.putIfAbsent(line.substring(0, eq).trim(), line.substring(eq + 1).trim())
        }
        if (keys["IsRuntime"].equals("true", ignoreCase = true)) return null
        val url = keys["Url"] ?: return null
        val host = URL.matchEntire(url)?.groupValues?.get(2)?.lowercase() ?: return null
        if (host !in REF_HOSTS) return null
        return keys["Name"]?.let(::valid)
    }

    private fun valid(id: String): String? = id.takeIf { Flatpak.validId(it) }

    private const val FLATPAKREF = ".flatpakref"
    private val URL = Regex("""([A-Za-z][A-Za-z0-9+.-]*)://([^/?#:]+)(?::\d+)?(.*)""")
}
