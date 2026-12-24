// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import com.daryan.tessera.AppStrings
import com.daryan.tessera.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Which form edits a file; [TEXT] files only have the text view. */
enum class ConfigKind { SHELL, ENVIRONMENT, SOURCES, RESOLV, HOSTS, TEXT }

/** A config file inside the container, as listed in the side menu. Paths are guest paths. */
data class ConfigFile(val group: String, val title: String, val path: String, val hint: String, val kind: ConfigKind)

object ConfigCatalog {
    val files: List<ConfigFile> get() = listOf(
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_shell),
            AppStrings.get(R.string.configfiles_title_root_bashrc),
            "/root/.bashrc",
            AppStrings.get(R.string.configfiles_hint_root_bashrc),
            ConfigKind.SHELL,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_shell),
            AppStrings.get(R.string.configfiles_title_user_bashrc),
            "/home/user/.bashrc",
            AppStrings.get(R.string.configfiles_hint_user_bashrc),
            ConfigKind.SHELL,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_shell),
            AppStrings.get(R.string.configfiles_title_system_bashrc),
            "/etc/bash.bashrc",
            AppStrings.get(R.string.configfiles_hint_system_bashrc),
            ConfigKind.SHELL,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_shell),
            AppStrings.get(R.string.configfiles_title_profile),
            "/etc/profile",
            AppStrings.get(R.string.configfiles_hint_profile),
            ConfigKind.SHELL,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_shell),
            AppStrings.get(R.string.configfiles_title_environment),
            "/etc/environment",
            AppStrings.get(R.string.configfiles_hint_environment),
            ConfigKind.ENVIRONMENT,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_packages),
            AppStrings.get(R.string.configfiles_title_sources),
            "/etc/apt/sources.list.d/debian.sources",
            AppStrings.get(R.string.configfiles_hint_sources),
            ConfigKind.SOURCES,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_packages),
            AppStrings.get(R.string.configfiles_title_apt),
            "/etc/apt/apt.conf.d/99launcher",
            AppStrings.get(R.string.configfiles_hint_apt),
            ConfigKind.TEXT,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_network),
            AppStrings.get(R.string.configfiles_title_dns),
            "/etc/resolv.conf",
            AppStrings.get(R.string.configfiles_hint_dns),
            ConfigKind.RESOLV,
        ),
        ConfigFile(
            AppStrings.get(R.string.configfiles_group_network),
            AppStrings.get(R.string.configfiles_title_hosts),
            "/etc/hosts",
            AppStrings.get(R.string.configfiles_hint_hosts),
            ConfigKind.HOSTS,
        ),
    )
}

/** Reads and writes container files. Writes keep a one-time `.bak-launcher` of the original. */
interface ConfigStore {
    /** The file's text, or null when it doesn't exist. */
    suspend fun read(path: String): String?
    suspend fun write(path: String, text: String)
}

/** PRoot mode: the rootfs lives in app storage. */
class DirectConfigStore(private val root: File) : ConfigStore {
    override suspend fun read(path: String): String? = withContext(Dispatchers.IO) {
        guest(path).takeIf { it.isFile }?.readText()
    }

    override suspend fun write(path: String, text: String) = withContext(Dispatchers.IO) {
        val f = guest(path)
        val backup = File(f.path + BACKUP)
        if (f.isFile && !backup.exists()) f.copyTo(backup)
        f.parentFile?.mkdirs()
        f.writeText(text)
    }

    private fun guest(path: String): File {
        require(path.startsWith("/") && ".." !in path.split('/')) { AppStrings.get(R.string.configfiles_bad_path, path) }
        return File(root, path.removePrefix("/"))
    }
}

/** Chroot mode: the rootfs is root-owned, so every access goes through su. */
class SuConfigStore(
    private val su: String,
    private val root: String,
    /** The normal user's uid inside: 1000 in a chroot system, the app's own in a Droidspaces container. */
    private val userUid: Int = 1000,
) : ConfigStore {
    override suspend fun read(path: String): String? = withContext(Dispatchers.IO) {
        val p = shellQuote(guest(path))
        val proc = ProcessBuilder(su, "-c", "if [ -f $p ]; then cat $p; else exit $MISSING; fi").start()
        val text = proc.inputStream.bufferedReader().readText()
        val err = proc.errorStream.bufferedReader().readText()
        when (proc.waitFor()) {
            0 -> text
            MISSING -> null
            else -> throw IOException("su: ${err.ifBlank { AppStrings.get(R.string.configfiles_permission_denied) }.trim()}")
        }
    }

    override suspend fun write(path: String, text: String) = withContext(Dispatchers.IO) {
        val full = guest(path)
        val p = shellQuote(full)
        val dir = shellQuote(full.substringBeforeLast('/'))
        val script = "if [ -f $p ] && [ ! -f $p$BACKUP ]; then cp -p $p $p$BACKUP; fi; " +
            "mkdir -p $dir && cat > $p && " +
            // Files in the normal user's home must stay theirs.
            "case $p in */home/user/*) chown $userUid:$userUid $p;; esac"
        val proc = ProcessBuilder(su, "-c", script).start()
        proc.outputStream.use { it.write(text.toByteArray()) }
        val err = proc.errorStream.bufferedReader().readText()
        if (proc.waitFor() != 0) throw IOException("su: ${err.ifBlank { AppStrings.get(R.string.configfiles_write_failed) }.trim()}")
    }

    private fun guest(path: String): String {
        require(path.startsWith("/") && ".." !in path.split('/')) { AppStrings.get(R.string.configfiles_bad_path, path) }
        return root.trimEnd('/') + path
    }

    private companion object {
        const val MISSING = 3
    }
}

private const val BACKUP = ".bak-launcher"
