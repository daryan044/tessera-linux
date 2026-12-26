// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import com.daryan.tessera.AppStrings
import com.daryan.tessera.R

/**
 * Apps that come as a tar archive, ready to run (#73): Firefox, VS Code, Telegram and others are
 * published this way. Tessera unpacks one into [ROOT] and finds the program that starts it
 * (assets/tarball/install.sh, in the install queue), much as it does an AppImage ([AppImages]).
 */
object Tarballs {
    /** Where they're unpacked, each in a folder named by its [slug]. */
    const val ROOT = "/opt/apps"

    /** What their launcher ids begin with. */
    const val ID_PREFIX = "tarball-"

    /** The file install.sh leaves with the full path of the program that starts the app. */
    const val EXEC = ".tessera-exec"

    private val EXTENSIONS = listOf(".tar.gz", ".tgz", ".tar.xz", ".txz", ".tar.bz2", ".tbz2", ".tar.zst", ".tar")

    /** Whether the file named [fileName] is a tar archive, by its name. */
    fun isArchive(fileName: String): Boolean = EXTENSIONS.any { fileName.endsWith(it, ignoreCase = true) }

    fun isTarball(app: PermissionManifest) = app.id.startsWith(ID_PREFIX)

    /** The folder of the app behind [app], or null when it isn't one of these. */
    fun dirOf(app: PermissionManifest): String? =
        app.id.takeIf { isTarball(app) }?.removePrefix(ID_PREFIX)?.takeIf(SLUG::matches)?.let(::dir)

    fun dir(slug: String) = "$ROOT/$slug"

    private fun base(fileName: String): String {
        val name = fileName.substringAfterLast('/')
        val ext = EXTENSIONS.firstOrNull { name.endsWith(it, ignoreCase = true) }
        // "tsetup.5.9.0": a version can follow a dot too.
        return (if (ext == null) name else name.dropLast(ext.length)).replace(Regex("\\.(?=v?\\d)"), "-")
    }

    /** A folder name for the app in [fileName], without its version or processor, as for an AppImage. */
    fun slug(fileName: String): String = AppImages.slug(base(fileName))

    /** A name to show until its own desktop file is read. */
    fun title(fileName: String): String = AppImages.title(base(fileName))

    /** install.sh ([script]) for the archive at [staged], unpacked under [slug]. */
    fun installScript(script: String, staged: String, slug: String): String {
        require(SLUG.matches(slug)) { AppStrings.get(R.string.appimages_invalid_slug, slug) }
        return "STAGED=${shellQuote(staged)}; SLUG=$slug\n$script"
    }

    /** Deletes the unpacked app [slug]. */
    fun removeScript(slug: String): String {
        require(SLUG.matches(slug)) { AppStrings.get(R.string.appimages_invalid_slug, slug) }
        return "rm -rf ${dir(slug)} && echo Removed; test ! -e ${dir(slug)}"
    }

    /**
     * The program install.sh found, from what it left in [EXEC]: only one inside the app's own
     * folder, so a crafted archive can't name anything else to start.
     */
    fun exec(slug: String, written: String?): String? {
        val path = written?.lineSequence()?.firstOrNull()?.trim() ?: return null
        val dir = dir(slug) + "/"
        if (!path.startsWith(dir) || path.length == dir.length) return null
        if (path.split('/').any { it == ".." || it == "." } || path.any { it.isISOControl() }) return null
        return path
    }

    private val SLUG = Regex("[a-z0-9][a-z0-9.-]{0,39}")
}
