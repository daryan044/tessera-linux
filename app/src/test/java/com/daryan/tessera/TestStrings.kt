// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera

import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Unit tests run on the JVM without an Android context, so [AppStrings] would return "".
 * This reads the English `values/strings*.xml` resources and formats them the same way, so tests
 * keep checking the original English wording.
 */
object TestStrings {
    private var installed = false

    private val strings: Map<Int, String> by lazy {
        val values = resources()
        val ids = fieldIds("com.daryan.tessera.R\$string")
        values.strings.mapNotNull { (name, value) -> ids[name]?.let { it to value } }.toMap()
    }

    private val plurals: Map<Int, Map<String, String>> by lazy {
        val values = resources()
        val ids = fieldIds("com.daryan.tessera.R\$plurals")
        values.plurals.mapNotNull { (name, forms) -> ids[name]?.let { it to forms } }.toMap()
    }

    fun install() {
        if (installed) return
        installed = true
        AppStrings.setTestResolver(
            getter = { id, args -> strings[id]?.let { format(it, args) } },
            plural = { id, count, args -> plurals[id]?.let { forms -> format(forms[if (count == 1) "one" else "other"] ?: forms["other"]!!, args) } },
        )
    }

    private fun format(template: String, args: Array<out Any>): String =
        if (args.isEmpty()) template else String.format(Locale.ROOT, template, *args)

    private fun fieldIds(className: String): Map<String, Int> =
        Class.forName(className).fields.filter { it.type == Int::class.javaPrimitiveType }.associate { it.name to it.getInt(null) }

    private class Values(val strings: Map<String, String>, val plurals: Map<String, Map<String, String>>)

    private fun resources(): Values {
        val dir = listOf(File("src/main/res/values"), File("app/src/main/res/values"))
            .firstOrNull { it.isDirectory }
            ?: error("English resources not found (run from the app module or the repository root)")
        val strings = mutableMapOf<String, String>()
        val plurals = mutableMapOf<String, Map<String, String>>()
        val xml = DocumentBuilderFactory.newInstance()
        dir.listFiles { f -> f.name.startsWith("strings") && f.name.endsWith(".xml") }.orEmpty().sortedBy { it.name }.forEach { file ->
            val root = xml.newDocumentBuilder().parse(file).documentElement
            val nodes = root.childNodes
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val name = el.getAttribute("name")
                when (el.tagName) {
                    "string" -> strings[name] = unescape(el.textContent)
                    "plurals" -> {
                        val forms = mutableMapOf<String, String>()
                        val items = el.getElementsByTagName("item")
                        for (j in 0 until items.length) {
                            val item = items.item(j) as? Element ?: continue
                            forms[item.getAttribute("quantity")] = unescape(item.textContent)
                        }
                        plurals[name] = forms
                    }
                }
            }
        }
        return Values(strings, plurals)
    }

    /** Android string XML escapes apostrophes, quotes, newlines and tabs with backslashes. */
    private fun unescape(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (val n = text[i + 1]) {
                    'n' -> { out.append('\n'); i += 2 }
                    't' -> { out.append('\t'); i += 2 }
                    'r' -> { out.append('\r'); i += 2 }
                    '\'', '"', '\\' -> { out.append(n); i += 2 }
                    else -> { out.append(c); i++ }
                }
            } else {
                out.append(c); i++
            }
        }
        return out.toString()
    }
}
