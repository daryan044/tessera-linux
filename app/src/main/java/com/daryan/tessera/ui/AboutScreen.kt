// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.daryan.tessera.ui
import com.daryan.tessera.zh

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daryan.tessera.R

private const val REPO = "https://github.com/daryan044/tessera-linux"

/** What the app is built on, and under which license. Mirrors the README's table. */
private val CREDITS = listOf(
    Triple("PRoot (Termux fork)", "GPL-2.0-or-later", zh("Runs Linux without root")),
    Triple("talloc", "LGPL-3.0-or-later", zh("Memory library used by PRoot")),
    Triple("Termux:X11", "GPL-3.0", zh("X server and app windows")),
    Triple("Termux terminal-view", "Apache-2.0", zh("The terminal")),
    Triple("Debian", zh("Various free licenses"), zh("The Linux system, its packages and app catalog")),
    Triple("adw-gtk3", "LGPL-2.1", zh("The modern look of GTK 3 apps")),
    Triple("Haze", "Apache-2.0", zh("Background blur")),
    Triple("AndroidX, Jetpack Compose, Material 3", "Apache-2.0", zh("User interface")),
    Triple("kotlinx.serialization", "Apache-2.0", zh("Reading app manifests")),
    Triple("XZ for Java", "0BSD", zh("Reading Linux theme archives")),
)

@Composable
fun AboutScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    fun open(url: String) = context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    val back = rememberBackSwipe(onBack = onClose)

    Scaffold(
        modifier = Modifier.backSwipePage(back),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(zh("About")) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, zh("Back")) } },
            )
        },
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 40.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(120.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Image(painterResource(R.drawable.ic_tessera), contentDescription = null, modifier = Modifier.size(96.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("Tessera", style = MaterialTheme.typography.headlineMedium)
            if (version.isNotEmpty()) {
                Text("版本 $version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                zh("Linux apps on Android, each in its own container and window, with the permissions you give it."),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(52.dp).clip(MaterialShapes.Sunny.toShape()).background(MaterialTheme.colorScheme.secondary),
                    ) {
                        Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.onSecondary)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(zh("Created by"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("Daryan Kamaran Karim", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = { open(REPO) }, modifier = Modifier.weight(1f)) { Text(zh("Source code")) }
                OutlinedButton(onClick = { open("$REPO/issues") }, modifier = Modifier.weight(1f)) { Text(zh("Report a problem")) }
            }

            Spacer(Modifier.height(28.dp))
            SectionTitle(zh("License"))
            Text(
                zh("Copyright © 2026 Daryan Kamaran Karim. Free software under the GNU General Public License, ") +
                    zh("version 3 or later: you can use, study, share and change it. It comes with no warranty."),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { open("$REPO/blob/main/LICENSE") }) { Text(zh("Read the license")) }

            Spacer(Modifier.height(28.dp))
            SectionTitle(zh("Built on"))
            CREDITS.forEach { (name, license, what) ->
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text("$what · $license", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
}
