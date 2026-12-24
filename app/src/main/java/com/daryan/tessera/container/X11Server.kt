// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.daryan.tessera.AppStrings
import com.daryan.tessera.R
import com.termux.x11.CmdEntryPoint
import com.termux.x11.LorieApp
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException

/**
 * One Termux:X11 server per GUI session: its own display number, its own socket in the
 * session's private /tmp, and its own Android window (a tagged MainActivity document).
 */
class X11Server(private val context: Context, private val paths: ContainerPaths) {

    /** Starts the server for [session]. Returns once its socket accepts connections. */
    suspend fun start(session: Session): Process {
        val display = session.display ?: throw IllegalArgumentException(AppStrings.get(R.string.x11srv_no_display))
        val xkb = installXkb()
        // In chroot mode clients run as uid 1000, not as the app; let them reach the socket.
        paths.x11SocketDir(session).apply {
            mkdirs()
            setReadable(true, false)
            setWritable(true, false)
            setExecutable(true, false)
        }

        // Drain stdout/stderr from the start. Leaving ProcessBuilder's pipe unread after the
        // server becomes ready can fill the pipe and stall Xorg later, freezing every X client.
        // Keep only a bounded tail for diagnostics so a noisy server cannot grow memory forever.
        val log = StringBuilder()
        val logLock = Any()
        val proc = ProcessBuilder(
            "/system/bin/app_process", "/", CmdEntryPoint::class.java.name,
            ":$display", "-tag", windowTag(session),
        ).redirectErrorStream(true).apply {
            environment()["CLASSPATH"] = context.applicationInfo.sourceDir
            // We extract native libs (PRoot needs that), so lorie can't dlopen from the APK.
            environment()["XLORIE_LIBRARY"] = File(paths.nativeLibDir, "libXlorie.so").path
            environment()["TMPDIR"] = paths.sessionTmp(session).path
            environment()["XKB_CONFIG_ROOT"] = xkb.path
        }.start()
        val logReader = Thread({
            proc.inputStream.use { input ->
                val bytes = ByteArray(1024)
                while (true) {
                    val count = try { input.read(bytes) } catch (_: IOException) { break }
                    if (count < 0) break
                    synchronized(logLock) {
                        log.append(String(bytes, 0, count, Charsets.UTF_8))
                        if (log.length > MAX_LOG_CHARS) log.delete(0, log.length - MAX_LOG_CHARS)
                    }
                }
            }
        }, "tessera-x11-log-${session.id}").apply { isDaemon = true; start() }
        fun logTail(): String = synchronized(logLock) { log.toString().trim().lines().takeLast(3).joinToString(" / ") }

        val socket = File(paths.x11SocketDir(session), "X$display")
        repeat(100) {
            // Accepting, not just there: the socket file exists a moment before the server
            // listens, and a client connecting in between is refused. PRoot's slow start hid
            // that; chroot clients are quick enough to hit it ("Can't open display").
            if (socket.exists() && accepts(socket)) return proc
            if (!proc.isAlive) {
                logReader.join(250)
                throw IOException(AppStrings.get(R.string.x11srv_exited, proc.exitValue(), logTail()))
            }
            delay(50)
        }
        proc.destroy()
        logReader.join(250)
        throw IOException(AppStrings.get(R.string.x11srv_no_socket, socket.path, logTail()))
    }

    private fun accepts(socket: File): Boolean = runCatching {
        android.net.LocalSocket().use { it.connect(android.net.LocalSocketAddress(socket.path, android.net.LocalSocketAddress.Namespace.FILESYSTEM)) }
    }.isSuccess

    /**
     * Opens (or brings back) the session's window, or with [windowId] the window of one of
     * its app's X windows: a task of its own, sharing the session's server.
     */
    fun showWindow(session: Session, windowId: Long? = null) {
        val path = windowId?.let { "/$it" } ?: ""
        context.startActivity(
            Intent().setClassName(context, TAGGED_WINDOW)
                .setData(Uri.parse("termux-x11-window://${windowTag(session)}$path"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Closes the session's window; the server itself is stopped by destroying its process. */
    fun closeWindow(session: Session) {
        (context.applicationContext as? LorieApp)?.onBroadcastReceive(
            Intent(ACTION_STOP).putExtra(CmdEntryPoint.EXTRA_DOCUMENT_TAG, windowTag(session)),
        )
    }

    /** Copies the bundled xkb data out of the APK once per version; the server reads it as files. */
    private fun installXkb(): File {
        val dir = File(paths.filesDir, "xkb")
        val bundled = runCatching {
            context.assets.open("xkb/VERSION").bufferedReader().use { it.readText().trim() }
        }.getOrNull() ?: throw IOException(AppStrings.get(R.string.x11srv_no_xkb))
        val marker = File(dir, "VERSION")
        if (marker.takeIf { it.exists() }?.readText()?.trim() == bundled) return dir

        dir.deleteRecursively()
        copyAssetDir("xkb", dir)
        return dir
    }

    private fun copyAssetDir(asset: String, dest: File) {
        val children = context.assets.list(asset).orEmpty()
        if (children.isEmpty()) {
            dest.parentFile?.mkdirs()
            context.assets.open(asset).use { input -> dest.outputStream().use { input.copyTo(it) } }
            return
        }
        dest.mkdirs()
        children.forEach { copyAssetDir("$asset/$it", File(dest, it)) }
    }

    companion object {
        /** Our window class (a Termux:X11 tagged window with Material 3 controls on top). */
        const val TAGGED_WINDOW = "com.daryan.tessera.X11Window"
        private const val ACTION_STOP = "com.termux.x11.ACTION_STOP"
        private const val MAX_LOG_CHARS = 8192

        /** Identifies a session's Termux:X11 window (its `-tag` and document data). */
        fun windowTag(session: Session) = "linux-${session.id}"

        /** The X window an Android window's data names, or null for the session's own window. */
        fun windowId(data: Uri?): Long? = data?.path?.trim('/')?.toLongOrNull()
    }
}
