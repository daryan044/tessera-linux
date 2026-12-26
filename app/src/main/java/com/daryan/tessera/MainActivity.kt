// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.daryan.tessera.files.SharedIn
import com.daryan.tessera.store.FlathubLinks
import com.daryan.tessera.ui.LauncherApp
import com.daryan.tessera.ui.theme.LauncherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Not again when the activity is recreated with the intent that already started the app.
        if (savedInstanceState == null) handleLaunch(intent)
        setContent {
            LauncherTheme(systemBars = true) {
                LauncherApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunch(intent)
    }

    private fun handleLaunch(intent: Intent?) {
        val container = (application as LauncherApplication).container
        if (intent?.action == ACTION_LAUNCH_APP) {
            container.launchRequests.value = intent.getStringExtra(EXTRA_APP_ID) ?: return
            return
        }
        if (intent?.action == ACTION_SHOW_SESSION) {
            // Tapped on a widget; one that has since closed just leaves Tessera open.
            val session = intent.getStringExtra(EXTRA_SESSION_ID)?.let(container.sessions::byId)?.takeIf { it.running } ?: return
            if (session.terminal != null) TerminalActivity.open(this, session.session.id) else container.sessions.showWindow(session.session.id)
            return
        }
        if (intent?.component?.className == OPEN_IN_STORE) {
            val data = intent.data ?: return
            if (data.scheme.equals("content", ignoreCase = true)) {
                lifecycleScope.launch {
                    val text = withContext(Dispatchers.IO) { readSmall(data) }
                    container.storeRequests.value = text?.let(FlathubLinks::fromRef).orEmpty()
                }
            } else {
                container.storeRequests.value = FlathubLinks.appId(data.toString()).orEmpty()
            }
            return
        }
        // Only through "Open in Linux": a plain start of Tessera is never about a file.
        if (intent?.component?.className != OPEN_IN_LINUX) return
        val shared = SharedIn.of(intent.action, intent.dataString, streams(intent), intent.getStringExtra(Intent.EXTRA_TEXT), packageName)
        // A Flathub app's page, shared from the browser: its sheet in the Store (#68). Android
        // gives web links to the browser itself, so Share is how most of them arrive.
        val flathub = (shared as? SharedIn.Link)?.url?.let(FlathubLinks::appId)
        if (flathub != null) container.storeRequests.value = flathub else container.sharedRequests.value = shared
    }

    /** The text of a small file another app handed us; null when it's unreadable or too big to be a .flatpakref. */
    private fun readSmall(uri: Uri): String? = runCatching {
        contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (out.size() <= MAX_REF) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
            }
            if (out.size() > MAX_REF) null else out.toString(Charsets.UTF_8.name())
        }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun streams(intent: Intent): List<String> = runCatching {
        intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.map { it.toString() }
    }.getOrNull() ?: runCatching {
        listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.toString())
    }.getOrDefault(emptyList())

    companion object {
        /** The manifest's alias that puts Tessera in Android's "Open with" and "Share" menus. */
        const val OPEN_IN_LINUX = "com.daryan.tessera.OpenInLinux"

        /** The alias for Flathub's links and .flatpakref files, which show the app in the Store. */
        const val OPEN_IN_STORE = "com.daryan.tessera.OpenInStore"
        private const val MAX_REF = 64 * 1024

        /** Starts the app named by [EXTRA_APP_ID]; what home screen icons ([HomeShortcuts]) send. */
        const val ACTION_LAUNCH_APP = "com.daryan.tessera.LAUNCH_APP"
        const val EXTRA_APP_ID = "app_id"

        /** Brings the running session named by [EXTRA_SESSION_ID] to the front. */
        const val ACTION_SHOW_SESSION = "com.daryan.tessera.SHOW_SESSION"
        const val EXTRA_SESSION_ID = "session_id"
    }
}
