// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.store

import com.daryan.tessera.container.ConfigStore
import com.daryan.tessera.container.FsGrant
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.container.Permissions
import com.daryan.tessera.container.PhoneStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Apps installed from the store: their launcher entries (manifests saved under [appsDir]),
 * and which packages the container has. Installs themselves run in [InstallQueue].
 */
class StoreRegistry(private val appsDir: File, private val catalog: StoreCatalog) {
    private val _userApps = MutableStateFlow(loadManifests())
    /** Launcher entries for store-installed apps, next to the bundled ones. */
    val userApps: StateFlow<List<PermissionManifest>> = _userApps

    private val _installed = MutableStateFlow<Set<String>?>(null)
    /** Installed package names in the active container; null until read. */
    val installed: StateFlow<Set<String>?> = _installed

    private val _flatpaks = MutableStateFlow<Set<String>?>(null)
    /**
     * The launcher's Flathub apps whose files are in the active container, by Flathub id; null
     * until read. Launcher entries are shared by both engines, but each has its own system.
     */
    val flatpaks: StateFlow<Set<String>?> = _flatpaks

    suspend fun refreshInstalled(store: ConfigStore?) {
        _flatpaks.value = store?.let { s ->
            flatpakApps().filterTo(mutableSetOf()) { id ->
                runCatching { s.read(com.daryan.tessera.container.Flatpak.appMetadata(id)) }.getOrNull() != null
            }
        }
        _installed.value = store?.let { s ->
            runCatching { s.read("/var/lib/dpkg/status")?.let(::installedPackages) }.getOrNull()
        }
    }

    /** Adds the launcher entry for a freshly installed [app], reading its .desktop file. */
    suspend fun register(app: StoreApp, store: ConfigStore) = withContext(Dispatchers.IO) {
        val desktop = app.desktopId
            ?.let { runCatching { store.read("/usr/share/applications/$it") }.getOrNull() }
            ?.let(DesktopEntry::parse)
        val icon = catalog.iconFile(app)?.let { src ->
            File(appsDir, "icons/${app.pkg}.png").also { dst -> dst.parentFile?.mkdirs(); src.copyTo(dst, overwrite = true) }
        }
        val manifest = manifestFor(app, desktop, icon?.path)
        File(appsDir, "${manifest.id}.json").apply { parentFile?.mkdirs() }
            .writeText(json.encodeToString(PermissionManifest.serializer(), manifest))
        _userApps.update { list -> list.filterNot { it.id == manifest.id } + manifest }
        refreshInstalled(store)
    }

    /**
     * Adds the launcher entry for a Flathub app flatpak just installed: where its files are and
     * what it runs come from its metadata, read through [store]; [icon] is its downloaded icon.
     * False when the app's files aren't there.
     */
    suspend fun registerFlatpak(app: StoreApp, store: ConfigStore, icon: File?): Boolean = withContext(Dispatchers.IO) {
        val ref = com.daryan.tessera.container.Flatpak.resolve(app.id) { runCatching { store.read(it) }.getOrNull() }
            ?: return@withContext false
        val iconFile = icon?.let { src ->
            File(appsDir, "icons/${idFor(app)}.png").also { dst -> dst.parentFile?.mkdirs(); src.copyTo(dst, overwrite = true) }
        }
        // Its own desktop file says how to start it from a menu (mpv opens its window only with
        // --player-operation-mode=pseudo-gui); the metadata's command is the bare program.
        val desktop = app.desktopId
            ?.let { runCatching { store.read("${ref.appDir}/share/applications/$it") }.getOrNull() }
            ?.let(DesktopEntry::parse)
        val manifest = manifestFor(app, desktop, iconFile?.path)
            .copy(exec = desktop?.exec ?: listOf(ref.command), packages = emptyList(), flatpak = ref)
        File(appsDir, "${manifest.id}.json").apply { parentFile?.mkdirs() }
            .writeText(json.encodeToString(PermissionManifest.serializer(), manifest))
        _userApps.update { list -> list.filterNot { it.id == manifest.id } + manifest }
        refreshInstalled(store)
        true
    }

    /**
     * Adds the launcher entry for an app installed from a .flatpak file, which no catalog
     * describes: its name and categories come from its own desktop file ([desktopText]), its
     * icon from [icon] (a PNG). False when the app's files aren't there.
     */
    suspend fun registerFlatpakBundle(id: String, store: ConfigStore, desktopText: String?, icon: ByteArray?): Boolean =
        withContext(Dispatchers.IO) {
            val entry = desktopText?.let { runCatching { DesktopEntry.parse(it) }.getOrNull() }
            val app = StoreApp(
                id = id, pkg = id, name = entry?.name?.takeIf { it.isNotBlank() } ?: id.substringAfterLast('.'),
                summary = entry?.comment.orEmpty(), description = "", categories = entry?.categories.orEmpty(),
                component = "flatpak-file", desktopId = "$id.desktop", source = StoreSource.FLATHUB,
            )
            val file = icon?.let { bytes ->
                File(appsDir, "icons/bundle-${idFor(app)}.png").also { it.parentFile?.mkdirs(); it.writeBytes(bytes) }
            }
            val ok = registerFlatpak(app, store, file)
            // The store's own read of the desktop file can miss (PRoot's stand-ins for hard links
            // point into the container); what the caller read through Linux is the one to trust.
            if (ok && entry != null) {
                val saved = _userApps.value.firstOrNull { it.id == idFor(app) }
                if (saved != null && saved.exec != entry.exec) save(saved.copy(exec = entry.exec, gui = !entry.terminal))
            }
            file?.delete()
            ok
        }

    /**
     * Adds the launcher entry for the AppImage unpacked under [slug]
     * ([com.daryan.tessera.container.AppImages]): its name, categories and icon from what
     * install.sh left in its folder, [title] when it has no desktop file.
     */
    suspend fun registerAppImage(slug: String, title: String, store: ConfigStore): PermissionManifest = withContext(Dispatchers.IO) {
        val images = com.daryan.tessera.container.AppImages
        val dir = images.dir(slug)
        val entry = runCatching { store.read("$dir/${images.DESKTOP}") }.getOrNull()?.let { runCatching { DesktopEntry.parse(it) }.getOrNull() }
        val id = images.ID_PREFIX + slug
        val icon = runCatching { store.read("$dir/${images.ICON}") }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { b64 ->
            runCatching {
                @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
                val bytes = kotlin.io.encoding.Base64.decode(b64)
                File(appsDir, "icons/$id.png").also { it.parentFile?.mkdirs(); it.writeBytes(bytes) }
            }.getOrNull()
        }
        val app = StoreApp(
            id = slug, pkg = slug, name = entry?.name?.takeIf { it.isNotBlank() } ?: title,
            summary = entry?.comment.orEmpty(), description = "", categories = entry?.categories.orEmpty(), component = "appimage",
        )
        // Its AppRun, whatever its desktop file's Exec names: that is a program inside the AppImage.
        val manifest = manifestFor(app, entry, icon?.path).copy(id = id, exec = images.exec(slug), packages = emptyList())
        save(manifest)
        manifest
    }

    /**
     * Adds the app unpacked from a tar archive (#73) under [slug], once install.sh has: the program
     * it found, its desktop file and icon when it has them. Null when it left no program to start.
     */
    suspend fun registerTarball(slug: String, title: String, store: ConfigStore): PermissionManifest? = withContext(Dispatchers.IO) {
        val tarballs = com.daryan.tessera.container.Tarballs
        val dir = tarballs.dir(slug)
        val exec = tarballs.exec(slug, runCatching { store.read("$dir/${tarballs.EXEC}") }.getOrNull()) ?: return@withContext null
        val images = com.daryan.tessera.container.AppImages
        val entry = runCatching { store.read("$dir/${images.DESKTOP}") }.getOrNull()?.let { runCatching { DesktopEntry.parse(it) }.getOrNull() }
        val id = tarballs.ID_PREFIX + slug
        val icon = runCatching { store.read("$dir/${images.ICON}") }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { b64 ->
            runCatching {
                @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
                val bytes = kotlin.io.encoding.Base64.decode(b64)
                File(appsDir, "icons/$id.png").also { it.parentFile?.mkdirs(); it.writeBytes(bytes) }
            }.getOrNull()
        }
        val app = StoreApp(
            id = slug, pkg = slug, name = entry?.name?.takeIf { it.isNotBlank() } ?: title,
            summary = entry?.comment.orEmpty(), description = "", categories = entry?.categories.orEmpty(), component = "tarball",
        )
        val base = manifestFor(app, entry, icon?.path)
        // Without a desktop file there's nothing to say what it needs; a program downloaded on
        // its own is as likely as not to want the network.
        val permissions = if (entry == null) base.permissions.copy(network = true) else base.permissions
        val manifest = base.copy(id = id, exec = listOf(exec), packages = emptyList(), permissions = permissions)
        save(manifest)
        manifest
    }

    private fun save(manifest: PermissionManifest) {
        File(appsDir, "${manifest.id}.json").apply { parentFile?.mkdirs() }
            .writeText(json.encodeToString(PermissionManifest.serializer(), manifest))
        _userApps.update { list -> list.filterNot { it.id == manifest.id } + manifest }
    }

    /**
     * Updates a Flathub launcher entry after its app was installed again (in the other engine's
     * system, whose runtime may differ). False when its files aren't there.
     */
    suspend fun reresolveFlatpak(entry: PermissionManifest, store: ConfigStore): Boolean = withContext(Dispatchers.IO) {
        val old = entry.flatpak ?: return@withContext false
        val ref = com.daryan.tessera.container.Flatpak.resolve(old.app) { runCatching { store.read(it) }.getOrNull() }
        if (ref != null && ref != old) {
            val manifest = entry.copy(flatpak = ref)
            File(appsDir, "${manifest.id}.json").writeText(json.encodeToString(PermissionManifest.serializer(), manifest))
            _userApps.update { list -> list.map { if (it.id == manifest.id) manifest else it } }
        }
        refreshInstalled(store)
        ref != null
    }

    /** The Flathub apps the launcher has entries for, by Flathub id. */
    fun flatpakApps(): Set<String> = _userApps.value.mapNotNull { it.flatpak?.app }.toSet()

    /** Whether [id] is a launcher entry the store added (as opposed to a bundled one). */
    fun isStoreApp(id: String) = _userApps.value.any { it.id == id }

    /** Removes a store app's launcher entry by its id. */
    suspend fun unregister(id: String, store: ConfigStore?) = withContext(Dispatchers.IO) {
        val m = _userApps.value.firstOrNull { it.id == id }
        File(appsDir, "$id.json").delete()
        m?.iconFile?.let { File(it).delete() }
        _userApps.update { list -> list.filterNot { it.id == id } }
        refreshInstalled(store)
    }

    suspend fun unregister(app: StoreApp, store: ConfigStore?) = withContext(Dispatchers.IO) {
        val id = idFor(app)
        File(appsDir, "$id.json").delete()
        File(appsDir, "icons/${app.pkg}.png").delete()
        File(appsDir, "icons/$id.png").delete()
        _userApps.update { list -> list.filterNot { it.id == id } }
        refreshInstalled(store)
    }

    private fun loadManifests(): List<PermissionManifest> =
        appsDir.listFiles { f -> f.extension == "json" }.orEmpty().mapNotNull { f ->
            runCatching { PermissionManifest.parse(f.readText()) }.getOrNull()?.takeIf { it.validate().isEmpty() }
        }

    companion object {
        private val json = Json { prettyPrint = true; encodeDefaults = false }

        /** The launcher id for a store app; Flathub's apart from Debian's packages. */
        fun idFor(app: StoreApp): String {
            val name = app.pkg.lowercase().replace(Regex("[^a-z0-9._-]"), "-")
            return (if (app.source == StoreSource.FLATHUB) "flathub-$name" else name).take(64)
        }

        /** Packages dpkg reports as installed, from /var/lib/dpkg/status. */
        fun installedPackages(status: String): Set<String> = status.split("\n\n").mapNotNull { block ->
            val pkg = block.lineSequence().firstOrNull { it.startsWith("Package: ") }?.removePrefix("Package: ")?.trim()
            val ok = block.lineSequence().any { it.trim() == "Status: install ok installed" }
            pkg?.takeIf { ok }
        }.toSet()

        /**
         * Launcher entry for a store app. Permissions start from what its category suggests and
         * nothing more: browsers and mail get the network, image editors get Pictures, and so on.
         */
        fun manifestFor(app: StoreApp, desktop: DesktopEntry?, iconFile: String?): PermissionManifest {
            val cats = app.categories.toSet()
            val terminal = desktop?.terminal == true
            val network = cats.any { it in NETWORK_CATEGORIES }
            val folders = buildList {
                if ("Network" in cats) add("Download")
                if ("Graphics" in cats || "Photography" in cats) add("Pictures")
                if ("AudioVideo" in cats || "Audio" in cats || "Music" in cats) add("Music")
                if ("AudioVideo" in cats || "Video" in cats) add("Movies")
                if ("Office" in cats || "Development" in cats || "Education" in cats) add("Documents")
            }.distinct()
            return PermissionManifest(
                id = idFor(app),
                name = app.name,
                description = app.summary,
                category = launcherCategory(app.categories),
                icon = "terminal",
                iconFile = iconFile,
                exec = desktop?.exec ?: listOf("/usr/bin/${app.pkg}"),
                gui = !terminal,
                packages = listOf(app.pkg),
                permissions = Permissions(
                    network = network,
                    display = !terminal,
                    audio = !terminal,
                    filesystem = folders.map {
                        FsGrant("${PhoneStorage.root}/$it", "/home/user/${if (it == "Download") "Downloads" else it}")
                    },
                    // File managers are for drives as much as folders.
                    drives = "FileManager" in cats,
                ),
            )
        }

        /** AppStream main categories as the launcher's tab names. */
        fun launcherCategory(categories: List<String>): String = categories.firstNotNullOfOrNull { CATEGORY_LABELS[it] } ?: "Apps"

        val CATEGORY_LABELS = linkedMapOf(
            "Network" to "Internet", "Office" to "Office", "Graphics" to "Graphics", "AudioVideo" to "Media",
            "Development" to "Development", "Game" to "Games", "Education" to "Education", "Science" to "Science",
            "Utility" to "Utilities", "System" to "System", "Settings" to "System",
        )

        private val NETWORK_CATEGORIES = setOf(
            "Network", "WebBrowser", "Email", "Chat", "InstantMessaging", "IRCClient", "FileTransfer", "P2P", "News", "Feed",
        )
    }
}
