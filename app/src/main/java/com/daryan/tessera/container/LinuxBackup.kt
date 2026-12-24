// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import com.daryan.tessera.AppStrings
import com.daryan.tessera.R
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * A whole Linux system as one .tar.gz, to keep and put back (#19): after a reinstall of Tessera,
 * or on a phone reset, without downloading Debian and every app again.
 *
 * Each engine has its own system and its own kind of backup. PRoot's is the folder in app
 * storage as it is, PRoot's stand-ins for hard links included; those name absolute paths, so it
 * only goes back to the same place ([header] says which, and restoring checks it before anything
 * is deleted). Chroot's is root's tree under /data/local, read and written as root with owners
 * kept by number. Restoring never runs anything from the backup.
 */
object LinuxBackup {
    /** The first file of a PRoot backup, in the system's top folder: what the backup is of. */
    const val MARKER = ".tessera-backup"
    /**
     * In a PRoot backup's top folder: the real modes of what [readable] opened up for tar, for
     * restoring to put back, as "<octal mode>\t<path in the system>" lines.
     */
    private const val MODES = ".tessera-backup-modes"
    private const val TAR = "/system/bin/tar"
    private const val BLOCK = 512

    /** What a PRoot backup says about itself. */
    internal fun header(rootfs: String, abi: String): String =
        "tessera-backup 1\nengine=proot\npath=$rootfs\nabi=$abi\n"

    /**
     * Why the backup that starts with [first] (its first two tar blocks) can't be put back at
     * [rootfs] on a phone of [abi], or null when it can.
     */
    internal fun refusal(first: ByteArray, rootfs: String, abi: String): String? {
        val name = String(first, 0, minOf(100, first.size), Charsets.ISO_8859_1).substringBefore('\u0000')
        if (first.size < 2 * BLOCK || name != "${rootfs.substringAfterLast('/')}/$MARKER") {
            return AppStrings.get(R.string.linuxbackup_refusal_not_backup)
        }
        val size = String(first, 124, 12, Charsets.ISO_8859_1).trim('\u0000', ' ').toIntOrNull(8) ?: 0
        val fields = String(first, BLOCK, size.coerceIn(0, BLOCK), Charsets.UTF_8).lines()
            .mapNotNull { l -> l.indexOf('=').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1) } }.toMap()
        return when {
            fields["engine"] != "proot" -> AppStrings.get(R.string.linuxbackup_refusal_wrong_engine)
            fields["abi"] != abi -> AppStrings.get(R.string.linuxbackup_refusal_abi, fields["abi"].orEmpty())
            // Another user profile, or another build of the app: the links inside would point nowhere.
            fields["path"] != rootfs -> AppStrings.get(
                R.string.linuxbackup_refusal_wrong_path, fields["path"].orEmpty(), rootfs,
            )
            else -> null
        }
    }

    /**
     * Writes PRoot mode's system at [rootfs] to [out] as a .tar.gz, calling [progress] with the
     * bytes written so far. Nothing may be running in it meanwhile.
     */
    fun backupProot(rootfs: File, abi: String, out: OutputStream, progress: (Long) -> Unit) {
        val parent = requireNotNull(rootfs.parentFile)
        val marker = File(rootfs, MARKER)
        val exclude = File(parent, "$MARKER-exclude")
        val modes = File(rootfs, MODES)
        marker.writeText(header(rootfs.path, abi))
        val opened = mutableListOf<Pair<String, Int>>()
        try {
            // What tar can't read would fail the whole backup ("tar: had errors", #51): sockets
            // left behind are skipped, and what its owner can't read is opened for now.
            exclude.writeText(readable(rootfs, opened).joinToString("") { "$it\n" })
            val inside = rootfs.path.length + 1
            modes.writeText(opened.joinToString("") { (path, mode) -> "${Integer.toOctalString(mode)}\t${path.substring(inside)}\n" })
            // The marker first, so restoring can read it before it touches anything; tar then
            // meets it again inside the folder, which does no harm.
            val tar = ProcessBuilder(TAR, "-cf", "-", "-X", exclude.path, "-C", parent.path, "${rootfs.name}/$MARKER", rootfs.name).start()
            pump(tar, out, progress, AppStrings.get(R.string.linuxbackup_backing_up))
        } finally {
            // Deepest first, so each folder is still open while what's in it is closed again.
            opened.asReversed().forEach { (path, mode) -> runCatching { Os.chmod(path, mode) } }
            modes.delete()
            exclude.delete()
            marker.delete()
        }
    }

    /**
     * Readies [rootfs] for tar, which runs as the app: every file and folder in it is the app's,
     * but one whose mode denies its owner reading (a folder: reading or entering) stops tar.
     * A folder its owner can't write is archived fine, but toybox unpacks it with that mode
     * before what's in it, which is then silently left out. So those get the owner's bits for
     * now, each noted in [opened] with its mode, to put back here and after a restore.
     * Returns the sockets in it, as tar names them, to leave out: they can't be archived, and
     * one is only ever left over from a program that ran. Links aren't followed.
     */
    private fun readable(rootfs: File, opened: MutableList<Pair<String, Int>>): List<String> {
        val sockets = mutableListOf<String>()
        val prefix = rootfs.parentFile!!.path.length + 1
        val folders = ArrayDeque(listOf(rootfs.path))
        while (folders.isNotEmpty()) {
            val dir = folders.removeLast()
            val names = File(dir).list() ?: continue
            for (name in names) {
                val path = "$dir/$name"
                val mode = try { Os.lstat(path).st_mode } catch (_: ErrnoException) { continue }
                val type = mode and OsConstants.S_IFMT
                val need = when (type) {
                    OsConstants.S_IFDIR -> OsConstants.S_IRWXU
                    OsConstants.S_IFREG -> OsConstants.S_IRUSR
                    OsConstants.S_IFSOCK -> { sockets += path.substring(prefix); continue }
                    else -> 0
                }
                if (mode and need != need) {
                    val perms = mode and 0xFFF
                    runCatching { Os.chmod(path, perms or need) }.onSuccess { opened += path to perms }
                }
                if (type == OsConstants.S_IFDIR) folders.addLast(path)
            }
        }
        return sockets
    }

    /**
     * Replaces PRoot mode's system at [rootfs] with the backup in [input]. The backup is checked
     * first ([refusal]); only then is the system there deleted. On a failure midway what's left
     * is deleted too, as half a system starts nothing: Setup then offers a fresh install.
     */
    fun restoreProot(rootfs: File, abi: String, input: InputStream, progress: (Long) -> Unit) {
        val parent = requireNotNull(rootfs.parentFile)
        // On a fresh install the folder the system goes in isn't there yet; tar would stop at
        // once and the backup's first write fail with EPIPE (#51).
        parent.mkdirs()
        val counted = Counted(input, progress)
        GZIPInputStream(counted.buffered(1 shl 16)).use { tarStream ->
            val first = ByteArray(2 * BLOCK)
            var n = 0
            while (n < first.size) {
                val r = tarStream.read(first, n, first.size - n)
                if (r < 0) break
                n += r
            }
            refusal(first.copyOf(n), rootfs.path, abi)?.let { throw IOException(it) }
            remove(rootfs)
            val tar = ProcessBuilder(TAR, "-xf", "-", "-C", parent.path).redirectErrorStream(true).start()
            val errors = StringBuilder()
            val drain = Thread { runCatching { tar.inputStream.bufferedReader().forEachLine { if (errors.length < 4000) errors.appendLine(it) } } }.apply { start() }
            var unpackFailed = false
            try {
                tar.outputStream.use { to ->
                    to.write(first, 0, n)
                    tarStream.copyTo(to, 1 shl 16)
                }
                val code = tar.waitFor()
                drain.join()
                if (code != 0 || !File(rootfs, ContainerPaths.INSTALLED_MARKER).isFile) {
                    unpackFailed = true
                    throw IOException(AppStrings.get(R.string.linuxbackup_unpack_failed, tarError(errors, code)))
                }
                File(rootfs, MARKER).delete()
                putModesBack(rootfs)
            } catch (e: Exception) {
                // A tar that stopped makes the next write fail (EPIPE): what tar said is the reason.
                val said = if (tar.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                    drain.join(1000)
                    errors.takeIf { it.isNotBlank() }?.let { tarError(it, tar.exitValue()) }
                } else null
                tar.destroy()
                remove(rootfs)
                throw when {
                    said != null && !unpackFailed ->
                        IOException(AppStrings.get(R.string.linuxbackup_unpack_failed, said), e)
                    e is IOException -> e
                    else -> IOException(e.message ?: AppStrings.get(R.string.linuxbackup_restore_failed), e)
                }
            }
        }
    }

    /**
     * Gives what [backupProot] opened up for tar its own mode again, from the list in the
     * restored system; deepest first, so a folder is still open while what's in it is done.
     * Only plain paths inside [rootfs], through no link: the list came from a file.
     */
    private fun putModesBack(rootfs: File) {
        val list = File(rootfs, MODES)
        val lines = runCatching { list.readLines() }.getOrDefault(emptyList())
        for (line in lines.asReversed()) {
            val mode = line.substringBefore('\t').toIntOrNull(8)?.takeIf { it in 0..0xFFF } ?: continue
            val rel = line.substringAfter('\t', "")
            val parts = rel.split('/')
            if (rel.isEmpty() || rel.startsWith("/") || parts.any { it.isEmpty() || it == "." || it == ".." }) continue
            var path = rootfs.path
            val plain = parts.all { part ->
                path += "/$part"
                runCatching { Os.lstat(path).st_mode and OsConstants.S_IFMT != OsConstants.S_IFLNK }.getOrDefault(false)
            }
            if (plain) runCatching { Os.chmod(path, mode) }
        }
        list.delete()
    }

    /**
     * Writes chroot mode's system at [root] to [out] as a .tar.gz, read as root through [su],
     * with owners by number: Android and Debian give the same names different numbers.
     */
    fun backupChroot(su: String, root: String, out: OutputStream, progress: (Long) -> Unit) {
        val script = "cd ${shellQuote(root)} && [ -e usr/bin/env ] && exec $TAR --numeric-owner -cf - ."
        pump(ProcessBuilder(su, "-c", script).start(), out, progress, AppStrings.get(R.string.linuxbackup_backing_up))
    }

    /**
     * Puts the chroot backup [archive] (a .tar.gz the app copied into its cache, where root can
     * read it) at [root], as root. Like installing, it never replaces a system that's there:
     * it's unpacked beside, checked, and only then moved into place.
     */
    fun restoreChrootScript(root: String, archive: String): String {
        val r = shellQuote(root)
        val env = "\$T/usr/bin/env"
        val marker = "\$T/${ContainerPaths.INSTALLED_MARKER}"
        val stillThere = shellQuote(AppStrings.get(R.string.linuxbackup_restore_still_there))
        val unpackFailed = shellQuote(AppStrings.get(R.string.linuxbackup_restore_unpack_failed))
        val wrongEngine = shellQuote(AppStrings.get(R.string.linuxbackup_restore_wrong_engine))
        val restored = shellQuote(AppStrings.get(R.string.linuxbackup_restored))
        return "set -e; R=$r; T=\"\$R.partial\"; " +
            "if [ -e \"\$R/usr/bin/env\" ]; then echo $stillThere; exit 4; fi; " +
            "rm -rf \"\$T\"; mkdir -p \"\$T\"; " +
            "$TAR --numeric-owner -xpzf ${shellQuote(archive)} -C \"\$T\" || { rm -rf \"\$T\"; echo $unpackFailed; exit 5; }; " +
            "if [ ! -e \"$env\" ] || [ ! -e \"$marker\" ]; then rm -rf \"\$T\"; " +
            "echo $wrongEngine; exit 6; fi; " +
            "if [ -e \"\$R\" ]; then mv \"\$R\" \"\$R.old-\$(date +%s)\"; fi; mv \"\$T\" \"\$R\"; echo $restored"
    }

    /** Runs [restoreChrootScript] through [su]; null when the system is in place, else why not. */
    fun restoreChroot(su: String, root: String, archive: File): String? = runCatching {
        val p = ProcessBuilder(su, "-c", restoreChrootScript(root, archive.path)).redirectErrorStream(true).start()
        val output = p.inputStream.bufferedReader().readLines()
        if (p.waitFor() == 0) null
        else output.lastOrNull { it.isNotBlank() } ?: AppStrings.get(R.string.linuxbackup_root_refused)
    }.getOrElse { it.message ?: AppStrings.get(R.string.linuxbackup_restore_start_failed) }

    /** [tar]'s output gzipped into [out]; throws with tar's own last words when it fails. */
    private fun pump(tar: Process, out: OutputStream, progress: (Long) -> Unit, what: String) {
        val errors = StringBuilder()
        val drain = Thread { runCatching { tar.errorStream.bufferedReader().forEachLine { if (errors.length < 4000) errors.appendLine(it) } } }.apply { start() }
        try {
            var read = 0L
            // Quick rather than small: a system is gigabytes, and most of it is already compressed.
            val gzip = object : GZIPOutputStream(out, 1 shl 16) { init { def.setLevel(Deflater.BEST_SPEED) } }
            gzip.use { to ->
                val buf = ByteArray(1 shl 16)
                tar.inputStream.use { from ->
                    while (true) {
                        val r = from.read(buf)
                        if (r < 0) break
                        to.write(buf, 0, r)
                        read += r
                        progress(read)
                    }
                }
            }
            val code = tar.waitFor()
            drain.join()
            // Two empty blocks end an archive: fewer bytes than that is no archive at all.
            if (code != 0 || read < 2 * BLOCK) {
                throw IOException(AppStrings.get(R.string.linuxbackup_step_failed, what, tarError(errors, code)))
            }
        } catch (e: Exception) {
            tar.destroy()
            throw e
        }
    }

    /**
     * What went wrong, from tar's own [output]: its first complaint, which names the file, and
     * how many more there were. Toybox's last line ("had errors") says only that there were some.
     */
    internal fun tarError(output: CharSequence, code: Int): String {
        val lines = output.lines().map { it.trim() }.filter { it.isNotEmpty() && it != "tar: had errors" }
        return when {
            lines.isEmpty() -> if (output.isNotBlank()) output.trim().lines().last()
                else AppStrings.get(R.string.linuxbackup_tar_ended_with, code)
            lines.size == 1 -> lines[0]
            else -> "${lines[0]} " +
                AppStrings.plural(R.plurals.linuxbackup_and_more, lines.size - 1, lines.size - 1)
        }
    }

    /** Deletes [dir] without following the links in it: a link to phone storage must not take the storage with it. */
    private fun remove(dir: File) {
        if (!dir.exists()) return
        val code = ProcessBuilder("/system/bin/rm", "-rf", "--", dir.path).redirectErrorStream(true).start().let { p ->
            p.inputStream.readBytes()
            p.waitFor()
        }
        if (code != 0 || dir.exists()) throw IOException(AppStrings.get(R.string.linuxbackup_couldnt_clear, dir.path))
    }

    /** Reports how much of [input] has been read. */
    private class Counted(private val input: InputStream, private val progress: (Long) -> Unit) : InputStream() {
        private var count = 0L
        override fun read(): Int = input.read().also { if (it >= 0) progress(++count) }
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            input.read(b, off, len).also { if (it > 0) { count += it; progress(count) } }
        override fun close() = input.close()
    }
}
