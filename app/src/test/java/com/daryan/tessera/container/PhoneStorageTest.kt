// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneStorageTest {
    @Test fun `each Android user has their own storage number`() {
        assertEquals(0, PhoneStorage.userOf(10_517))
        assertEquals(11, PhoneStorage.userOf(1_110_517))
        assertEquals(10, PhoneStorage.userOf(1_010_123))
    }

    @Test fun `the owner's storage paths become this user's`() {
        val mine = "/storage/emulated/11"
        assertEquals("/storage/emulated/11/Download", PhoneStorage.local("/storage/emulated/0/Download", mine))
        assertEquals(mine, PhoneStorage.local("/storage/emulated/0", mine))
        // Only the owner's: not another number that starts with 0, not other places.
        assertEquals("/storage/emulated/01/x", PhoneStorage.local("/storage/emulated/01/x", mine))
        assertEquals("/storage/ABCD-1234/Music", PhoneStorage.local("/storage/ABCD-1234/Music", mine))
        assertEquals("/home/user", PhoneStorage.local("/home/user", mine))
    }

    @Test fun `manifests read the shared folders as this user's`() {
        val m = PermissionManifest.parse(
            """{"id":"a","name":"A","exec":["a"],"permissions":{"filesystem":[{"path":"/storage/emulated/0/Download","mountAt":"/home/user/Downloads"}]}}""",
        )
        // Unit tests run as user 0, so the path stays; on a phone it's PhoneStorage.root's.
        assertEquals("${PhoneStorage.root}/Download", m.permissions.filesystem.single().path)
        assertEquals("/home/user/Downloads", m.permissions.filesystem.single().mountAt)
    }
}
