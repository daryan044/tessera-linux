// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

/**
 * The phone's shared storage as this Android user sees it: /storage/emulated/0 for the phone's
 * owner, /storage/emulated/11 for user 11 (#79). Every user has their own, and one user's app
 * can't reach another's, so a path with the owner's number in it is "not found" for anyone else.
 */
object PhoneStorage {
    /** The owner's; how the bundled apps, and those saved before #79, name shared storage. */
    const val OWNER = "/storage/emulated/0"

    /** This user's, from the app's uid: Android gives each user a block of 100000 uids. */
    val root: String = "/storage/emulated/${userOf(runCatching { android.os.Process.myUid() }.getOrDefault(0))}"

    internal fun userOf(uid: Int): Int = uid / 100_000

    /** [path] with the owner's shared storage changed to this user's; [user] for tests. */
    fun local(path: String, user: String = root): String = when {
        path == OWNER -> user
        path.startsWith("$OWNER/") -> user + path.removePrefix(OWNER)
        else -> path
    }
}
