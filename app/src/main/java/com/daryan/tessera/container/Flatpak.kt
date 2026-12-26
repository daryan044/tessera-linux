// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import com.daryan.tessera.AppStrings
import com.daryan.tessera.R
import kotlinx.serialization.Serializable

/**
 * Where an installed Flathub app's files are, in the container, and how to start it. Flatpak
 * itself installs them (`flatpak install`, as root), but can't run them: `flatpak run` needs
 * bubblewrap, and bubblewrap needs user namespaces, which Android kernels don't have. So Tessera
 * runs them itself, in a root of their own: the runtime at /usr, the app at /app, the runtime's
 * GL extension where the runtime expects it (see the backends' buildFlatpakLaunch).
 */
@Serializable
data class FlatpakRef(
    /** Flathub's app id, e.g. io.mpv.Mpv. */
    val app: String,
    /** The app's files (its /app), as a path in the container. */
    val appDir: String,
    /** The runtime's files (its /usr). */
    val runtimeDir: String,
    /** The runtime's default GL extension (Mesa), when installed, and where it goes under /usr. */
    val glDir: String? = null,
    val glMount: String? = null,
    /** What the app's metadata says to run, from /app/bin. */
    val command: String,
    /** The runtime's and then the app's [Environment] sections. */
    val env: Map<String, String> = emptyMap(),
)

object Flatpak {
    const val ROOT = "/var/lib/flatpak"
    const val REMOTE = "flathub"
    private const val REMOTE_URL = "https://dl.flathub.org/repo/flathub.flatpakrepo"
    private val ID = Regex("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+){2,}")

    /** Whether [id] looks like a Flathub app id, safe on a command line. */
    fun validId(id: String) = ID.matches(id) && id.length <= 255

    /**
     * One-time setup, run as root in the container: flatpak itself, the Flathub remote, and the
     * GUI helpers every windowed app's session uses.
     */
    fun setupScript(helpers: List<String>): String {
        val ready = shellQuote(AppStrings.get(R.string.flatpak_ready))
        return "export DEBIAN_FRONTEND=noninteractive; apt-get update && " +
            // ca-certificates: flatpak only recommends it, and without it a fresh system can't
            // reach Flathub over HTTPS ("Problem with the SSL CA cert").
            "apt-get install -y --no-install-recommends flatpak ca-certificates ${helpers.joinToString(" ")} && " +
            "flatpak remote-add --if-not-exists $REMOTE $REMOTE_URL && echo $ready"
    }

    /**
     * Installs [id] for aarch64. Flatpak's post-install steps (icon caches) need bubblewrap and
     * fail; the app is there all the same, so success is its deployed files, not the exit code.
     * Not --noninteractive: that prints no progress, and [FlatpakProgress] reads the bar it draws.
     * [bwrap] is Tessera's stand-in for bubblewrap (assets/flatpak/bwrap.sh), which apps whose
     * maker ships them separately (VS Code) need to unpack them, and the triggers to run.
     */
    fun installScript(id: String, fsync: Boolean = true, bwrap: String? = null, languages: String = languages()): String {
        require(validId(id)) { AppStrings.get(R.string.flatpak_not_flathub_id, id) }
        return fsyncScript(fsync) + bwrap?.let(::bwrapScript).orEmpty() + languagesScript(languages) +
            "flatpak install -y --arch=aarch64 $REMOTE $id; " +
            "test -e $ROOT/app/$id/current/active/metadata"
    }

    /**
     * Installs the app [id] from the .flatpak file at [path] (a bundle, as developers hand out
     * builds that aren't on Flathub, #24), then deletes the file. Its runtime comes from Flathub,
     * which must be set up. As with [installScript], success is the app's deployed files.
     */
    fun bundleInstallScript(path: String, id: String, fsync: Boolean = true, bwrap: String? = null, languages: String = languages()): String {
        require(validId(id)) { AppStrings.get(R.string.flatpak_not_bundle_id, id) }
        return fsyncScript(fsync) + bwrap?.let(::bwrapScript).orEmpty() + languagesScript(languages) +
            "flatpak install -y --or-update --bundle ${shellQuote(path)}; rm -f -- ${shellQuote(path)}; " +
            "test -e $ROOT/app/$id/current/active/metadata"
    }

    /** Where an installed app's own desktop file and icons are, for its launcher entry. */
    fun desktopFile(id: String) = "$ROOT/app/$id/current/active/files/share/applications/$id.desktop"

    fun iconCandidates(id: String): List<String> =
        listOf("128x128", "256x256", "96x96", "64x64", "512x512", "48x48").map {
            "$ROOT/app/$id/current/active/files/share/icons/hicolor/$it/apps/$id.png"
        }

    /** Where the install's own /tmp gets the bubblewrap stand-in. */
    const val BWRAP = "/tmp/.tessera-bwrap"

    /** Writes [script] to [BWRAP] and tells flatpak to run it in bubblewrap's place. */
    internal fun bwrapScript(script: String): String {
        require("\nTESSERA_BWRAP\n" !in "\n$script\n") { AppStrings.get(R.string.flatpak_bwrap_heredoc) }
        return "cat > $BWRAP <<'TESSERA_BWRAP'\n${script.trimEnd('\n')}\nTESSERA_BWRAP\n" +
            "chmod 755 $BWRAP; export FLATPAK_BWRAP=$BWRAP; "
    }

    /** Lists the installed apps Flathub has a newer build of, one id per line (#52). */
    const val UPDATES_SCRIPT = "flatpak remote-ls --updates --app --columns=application $REMOTE"

    /**
     * Updates every installed app and runtime, or only [id] and the runtimes it needs. As with
     * [installScript], flatpak's own exit code counts for little (its post-install steps fail
     * without bubblewrap): it worked when Flathub no longer lists the app(s) as out of date.
     */
    fun updateScript(fsync: Boolean = true, bwrap: String? = null, id: String? = null, languages: String = languages()): String {
        require(id == null || validId(id)) { AppStrings.get(R.string.flatpak_not_flathub_id, id.orEmpty()) }
        val left = "left=\$(flatpak remote-ls --updates --app --columns=application $REMOTE 2>/dev/null); "
        val notUpdatedAll = AppStrings.get(R.string.flatpak_not_updated_all, "${'$'}(echo ${'$'}left)")
        return fsyncScript(fsync) + bwrap?.let(::bwrapScript).orEmpty() + languagesScript(languages) +
            "flatpak update -y --arch=aarch64${id?.let { " $it" }.orEmpty()}; " + left +
            if (id == null) "if [ -n \"\$left\" ]; then echo \"error: $notUpdatedAll\"; exit 1; fi"
            else {
                val notUpdatedOne = AppStrings.get(R.string.flatpak_not_updated_one, id)
                "if echo \"\$left\" | grep -qx '$id'; then echo \"error: $notUpdatedOne\"; exit 1; fi"
            }
    }

    /** The app ids in [UPDATES_SCRIPT]'s output. */
    fun parseUpdates(output: String): List<String> =
        output.lines().map { it.trim() }.filter { it.isNotEmpty() && validId(it) }.distinct()

    /** Removes [id] and any runtime no app uses any more. */
    fun uninstallScript(id: String, fsync: Boolean = true): String {
        require(validId(id)) { AppStrings.get(R.string.flatpak_not_flathub_id, id) }
        return fsyncScript(fsync) + "flatpak uninstall -y --noninteractive $id; flatpak uninstall -y --noninteractive --unused; " +
            "test ! -e $ROOT/app/$id/current"
    }

    /**
     * Sets whether OSTree flushes each file it writes to storage ([core] fsync in the repo's
     * config). Off is much faster, in PRoot above all, where every call goes through ptrace, but a
     * power cut mid-install can leave that install broken, to be installed again.
     */
    internal fun fsyncScript(fsync: Boolean): String =
        "sed -i '/^fsync=/d' $REPO_CONFIG; " +
            (if (fsync) "" else "sed -i 's/^\\[core\\]\$/[core]\\nfsync=false/' $REPO_CONFIG; ")

    /**
     * The languages Flatpak fetches translations for (#34), from the phone's: "de;en". Flatpak
     * would ask the system, which in the container is C, so only English came: an app's own
     * translations and its runtime's (the runtime's carry glibc's locale data too) are .Locale
     * extensions it downloads in parts, one per language.
     */
    fun languages(locale: java.util.Locale = java.util.Locale.getDefault()): String {
        val lang = locale.language.lowercase().takeIf { LANGUAGE.matches(it) && it != "en" } ?: return "en"
        return "$lang;en"
    }

    /**
     * Sets [languages] for the system's flatpak before an install or update; when they changed,
     * the translations already installed are updated to them, which fetches the new ones.
     */
    internal fun languagesScript(languages: String): String {
        require(languages.split(';').all { LANGUAGE.matches(it) }) { "not a language list: $languages" }
        return "if [ \"\$(flatpak config --get languages 2>/dev/null)\" != '$languages' ]; then " +
            "flatpak config --set languages '$languages' >/dev/null 2>&1 && " +
            "locales=\$(flatpak list --runtime --columns=ref 2>/dev/null | grep '\\.Locale/'); " +
            "[ -z \"\$locales\" ] || flatpak update -y --noninteractive \$locales; fi; "
    }

    private val LANGUAGE = Regex("[a-z]{2,3}")

    /**
     * Where a runtime's and an app's translations go, as `flatpak run` mounts them: their .Locale
     * extensions at share/runtime/locale, where the app's and runtime's share/locale/<lang>
     * (and the runtime's lib/locale) link to. As (extension's files, mount point) candidates;
     * each mount point takes the first that's installed. The app's branch isn't in its path
     * ("current"), so the usual ones are tried.
     */
    fun localeMounts(ref: FlatpakRef): List<Pair<String, String>> {
        val (name, arch, branch) = ref.runtimeDir.removePrefix("$ROOT/runtime/").removeSuffix("/active/files").split('/')
            .takeIf { it.size == 3 && it.all { part -> PART.matches(part) } } ?: return emptyList()
        if (!validId(ref.app)) return emptyList()
        return listOf("$ROOT/runtime/$name.Locale/$arch/$branch/active/files" to "/usr/$LOCALE_DIR") +
            APP_BRANCHES.map { "$ROOT/runtime/${ref.app}.Locale/$arch/$it/active/files" to "/app/$LOCALE_DIR" }
    }

    /** Of [localeMounts], the installed ones ([exists]), one per mount point. */
    fun installedLocales(ref: FlatpakRef, exists: (String) -> Boolean): List<Pair<String, String>> =
        localeMounts(ref).filter { exists(it.first) }.distinctBy { it.second }

    private const val LOCALE_DIR = "share/runtime/locale"
    private val APP_BRANCHES = listOf("stable", "master", "beta")
    private val PART = Regex("[A-Za-z0-9_.-]+")

    /** Whether Flathub is set up in a container, from its repo config. */
    fun isSetUp(repoConfig: String?): Boolean = repoConfig?.contains("[remote \"$REMOTE\"]") == true

    const val REPO_CONFIG = "$ROOT/repo/config"

    /** The XDG base folders [env] sets, under the home. */
    private val XDG_DIRS = listOf(
        "XDG_CONFIG_HOME" to ".config",
        "XDG_DATA_HOME" to ".local/share",
        "XDG_CACHE_HOME" to ".cache",
        "XDG_STATE_HOME" to ".local/state",
    )

    /** An app's metadata file, which names its runtime and command. */
    fun appMetadata(id: String) = "$ROOT/app/$id/current/active/metadata"

    /** A runtime's metadata, for "org.freedesktop.Platform/aarch64/25.08". */
    fun runtimeMetadata(runtime: String) = "$ROOT/runtime/$runtime/active/metadata"

    /**
     * [id]'s [FlatpakRef] from its metadata and its runtime's, read by [read] (a path in the
     * container to its text, or null). Null when the app or its runtime isn't installed.
     */
    suspend fun resolve(id: String, read: suspend (String) -> String?): FlatpakRef? {
        val app = Ini.parse(read(appMetadata(id)) ?: return null)
        val section = app["Application"] ?: return null
        val runtime = section["runtime"] ?: return null
        val command = section["command"] ?: return null
        val rt = Ini.parse(read(runtimeMetadata(runtime)) ?: return null)
        val (arch, _) = runtime.split('/').let { it.getOrNull(1) to it.getOrNull(2) }
        // The runtime's GL extension point names the folder; its "default" Mesa build is a
        // runtime of its own, in one of the versions the point accepts.
        val gl = rt.entries.firstOrNull { (name, _) -> name == "Extension org.freedesktop.Platform.GL" }?.value
        val glDir = gl?.let { ext ->
            val versions = (ext["versions"] ?: ext["version"]).orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }
            versions.firstNotNullOfOrNull { v ->
                "$ROOT/runtime/org.freedesktop.Platform.GL.default/$arch/$v/active/files".takeIf { read("$it/.ref") != null }
            }
        }
        val glMount = gl?.get("directory")?.let { "/usr/${it.trim('/')}/default" }
        val env = rt["Environment"].orEmpty() + app["Environment"].orEmpty()
        return FlatpakRef(
            app = id,
            appDir = "$ROOT/app/$id/current/active/files",
            runtimeDir = "$ROOT/runtime/$runtime/active/files",
            glDir = glDir?.takeIf { glMount != null },
            glMount = glMount?.takeIf { glDir != null },
            command = command,
            env = env,
        )
    }

    /**
     * What `flatpak run` puts at /.flatpak-info, for apps that read it: cobalt, which starts
     * Flathub's Chromium browsers, takes the app's id from it and stopped without one ("Failed
     * to find app ID", #25). Only for those: GLib and GTK take the file to mean "in Flatpak" and
     * then open links and file pickers through portals, which only exist here for settings.
     * The version is one cobalt counts as sharing /tmp, which these roots do.
     */
    fun info(ref: FlatpakRef): String {
        val runtime = ref.runtimeDir.removePrefix("$ROOT/runtime/").removeSuffix("/active/files")
        return "[Application]\nname=${ref.app}\nruntime=runtime/$runtime\n\n[Instance]\nflatpak-version=$INFO_VERSION\n"
    }

    private const val INFO_VERSION = "1.16.0"

    /** Says what to do about [ref]'s runtime having lost its files, following "Couldn't start the app:". */
    fun damagedRuntime(ref: FlatpakRef): String {
        val (name, _, branch) = ref.runtimeDir.removePrefix("$ROOT/runtime/").split('/') + listOf("", "", "")
        return AppStrings.get(R.string.flatpak_damaged_runtime, name, branch)
    }

    /**
     * The environment a Flatpak app needs on top of the session's: its own folders first, and
     * GL from the runtime's Mesa unless the session uses our GPU driver (whose own settings come
     * from [GpuDriver.env]).
     */
    fun env(ref: FlatpakRef, gpu: Boolean, sessionEnv: Map<String, String>): Map<String, String> = buildMap {
        // What the runtime and app ask for, under what Tessera sets (the cursor, the theme).
        putAll(ref.env.filterKeys { it !in sessionEnv })
        // The app's own PATH when it sets one (AAT puts its Java there: /app/jre/bin), with the
        // usual two in it all the same.
        val path = ref.env["PATH"]?.split(':')?.filter { it.isNotEmpty() }.orEmpty()
        put("PATH", (path + listOf("/app/bin", "/usr/bin")).distinct().joinToString(":"))
        // flatpak run always sets these, and launchers build paths on them: VS Code's put its
        // settings and extensions under / without. The usual places in the home, where these
        // apps' data has been all along.
        val home = sessionEnv["HOME"] ?: "/home/user"
        XDG_DIRS.forEach { (k, dir) -> if (k !in sessionEnv) put(k, "$home/$dir") }
        // ld.so.cache in the runtime doesn't know /app/lib (flatpak run regenerates it).
        val gl = ref.glMount
        put(
            "LD_LIBRARY_PATH",
            listOfNotNull(
                GpuDriver.GUEST_DIR.takeIf { gpu }?.let { "$it/lib" },
                "/app/lib",
                gl?.takeIf { !gpu }?.let { "$it/lib" },
            ).joinToString(":"),
        )
        if (!gpu && gl != null) {
            put("__EGL_VENDOR_LIBRARY_DIRS", "$gl/share/glvnd/egl_vendor.d")
            put("LIBGL_DRIVERS_PATH", "$gl/lib/dri")
            put("VK_ICD_FILENAMES", "")
        }
        // The session's own data dirs (the theme's) ahead of the app's and the runtime's.
        val theme = sessionEnv["XDG_DATA_DIRS"]?.split(':')?.filter { it.startsWith("/tmp/") }.orEmpty()
        val own = (ref.env["XDG_DATA_DIRS"] ?: "/app/share:/usr/share").split(':').filterNot { it.startsWith("/run/host") }
        put("XDG_DATA_DIRS", (theme + own).distinct().joinToString(":"))
        put("FLATPAK_ID", ref.app)
        put("container", "flatpak")
    }
}

/** Flatpak's metadata format: INI sections of key=value lines. */
internal object Ini {
    fun parse(text: String): Map<String, Map<String, String>> {
        val out = linkedMapOf<String, MutableMap<String, String>>()
        var section: MutableMap<String, String>? = null
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith('#') }.forEach { line ->
            if (line.startsWith('[') && line.endsWith(']')) {
                section = out.getOrPut(line.substring(1, line.length - 1)) { linkedMapOf() }
            } else {
                val eq = line.indexOf('=')
                if (eq > 0) section?.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim())
            }
        }
        return out
    }
}
