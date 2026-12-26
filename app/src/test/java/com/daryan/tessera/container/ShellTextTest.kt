// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import org.junit.Assert.assertEquals
import org.junit.Test

class ShellTextTest {
    private fun mark(i: Int) = "\u0001$i\u0001"

    @Test fun `a translation is quoted and its placeholders still expand`() {
        assertEquals("'Installed at '\"\$R\"", shellSplice("Installed at ${mark(0)}", arrayOf("\$R")))
        assertEquals("\"\$pkg\"' устанавливается'", shellSplice("${mark(0)} устанавливается", arrayOf("\$pkg")))
        assertEquals("'a '\"\$(echo \$left)\"' b'", shellSplice("a ${mark(0)} b", arrayOf("\$(echo \$left)")))
    }

    @Test fun `quotes, dollars and backticks in a translation stay text`() {
        assertEquals("'it'\\''s \$HOME `id` \"x\"'", shellSplice("it's \$HOME `id` \"x\"", emptyArray()))
    }

    @Test fun `an empty translation is still one word`() {
        assertEquals("''", shellSplice("", emptyArray()))
    }
}
