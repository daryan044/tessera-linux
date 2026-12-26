// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.os.Build
import com.daryan.tessera.container.ConfigStore
import com.daryan.tessera.container.FsGrant
import com.daryan.tessera.files.FileBrowser
import com.daryan.tessera.files.FilesEngine
import com.daryan.tessera.files.GuestFiles
import com.daryan.tessera.store.CatalogState
import com.daryan.tessera.store.Missing
import com.daryan.tessera.store.MissingPackages
import com.daryan.tessera.store.QueueAction
import com.daryan.tessera.store.QueueJob
import com.daryan.tessera.store.StoreApp
import com.daryan.tessera.store.StoreCatalog
import com.daryan.tessera.store.StoreRegistry
import com.daryan.tessera.store.StoreSource
import com.daryan.tessera.container.Flatpak
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import com.daryan.tessera.container.ChrootBackend
import com.daryan.tessera.container.ChrootSetup
import com.daryan.tessera.container.ContainerMenu
import com.daryan.tessera.container.GuestRelease
import com.daryan.tessera.container.missingPackages
import com.daryan.tessera.store.CatalogSource
import com.daryan.tessera.container.ContainerBackend
import com.daryan.tessera.container.Droidspaces
import com.daryan.tessera.container.DroidspacesBackend
import com.daryan.tessera.container.DroidspacesContainer
import com.daryan.tessera.container.DroidspacesHost
import com.daryan.tessera.container.DirectConfigStore
import com.daryan.tessera.container.BASE_LIBRARIES
import com.daryan.tessera.container.GUI_HELPER_PACKAGES
import com.daryan.tessera.container.THEME_COMPANIONS
import com.daryan.tessera.container.DESKTOP_COMPANIONS
import com.daryan.tessera.container.ThemePack
import com.daryan.tessera.container.SuConfigStore
import com.daryan.tessera.container.Distro
import com.daryan.tessera.container.HostProbe
import com.daryan.tessera.container.HostStatus
import com.daryan.tessera.container.InstallState
import com.daryan.tessera.container.PackageInstall
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.container.ProcessTree
import com.daryan.tessera.container.PhantomLimit
import com.daryan.tessera.container.GpuDriver
import com.daryan.tessera.container.GpuFix
import com.daryan.tessera.container.PhoneAdb
import com.daryan.tessera.container.ProotBackend
import com.daryan.tessera.container.UsbBridge
import com.daryan.tessera.container.Permissions
import com.daryan.tessera.container.RunningSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Where USB drives and SD cards appear in apps allowed to see them. */
private const val DRIVES = "/media/user"

/**
 * The apps a file or link can be opened with, whatever its type: windowed apps that may be
 * installed ([installed] is null when that can't be told), by name. Not a whole desktop, nor
 * shortcuts and terminal apps, whose commands could run what's handed to them as a script.
 */
internal fun openableApps(apps: List<PermissionManifest>, installed: (PermissionManifest) -> Boolean?): List<PermissionManifest> =
    apps.filter { it.gui && !it.desktop && !Shortcut.isShortcut(it) && installed(it) != false }
        .sortedBy { it.name.lowercase() }

/** What a [kind] widget can start: apps for an App widget, shortcuts for a Quick command, by name. */
internal fun widgetTargets(kind: WidgetKind, apps: List<PermissionManifest>, installed: (PermissionManifest) -> Boolean?): List<PermissionManifest> =
    when (kind) {
        WidgetKind.APP -> apps.filter { !it.desktop && !Shortcut.isShortcut(it) && installed(it) != false }
        WidgetKind.COMMAND -> apps.filter { Shortcut.isShortcut(it) && installed(it) != false }
        WidgetKind.RUNNING, WidgetKind.STATS -> emptyList()
    }.sortedBy { it.name.lowercase() }

/** Programs that only start another, so two apps running one are not the same app. */
private val WRAPPERS = setOf("sh", "bash", "dash", "env", "python3", "python", "flatpak", "wine")

/**
 * Whether [a] and [b] are the same windowed program: Linux's own entry for Firefox ("Firefox ESR")
 * and the launcher's ("Firefox") have different ids, and share a profile all the same.
 */
internal fun sameApp(a: PermissionManifest, b: PermissionManifest): Boolean {
    if (!a.gui || !b.gui) return false
    if (a.id == b.id) return true
    val program = a.exec.firstOrNull()?.substringAfterLast('/') ?: return false
    return program !in WRAPPERS && program == b.exec.firstOrNull()?.substringAfterLast('/')
}

enum class BackendMode(val rawLabel: String, val rawShort: String) {
    PROOT("PRoot", "PRoot"),
    CHROOT("Chroot (root)", "Chroot"),
    /** A container the user made with Droidspaces; which one is [LauncherViewModel.selectContainer]'s. */
    DROIDSPACES("Droidspaces (root)", "Droidspaces");

    val label: String
        get() = AppStrings.get(
            when (this) {
                PROOT -> R.string.vm_backend_proot_label
                CHROOT -> R.string.vm_backend_chroot_label
                DROIDSPACES -> R.string.vm_backend_droidspaces_label
            },
        ).ifEmpty { rawLabel }

    val short: String
        get() = AppStrings.get(
            when (this) {
                PROOT -> R.string.vm_backend_proot_short
                CHROOT -> R.string.vm_backend_chroot_short
                DROIDSPACES -> R.string.vm_backend_droidspaces_short
            },
        ).ifEmpty { rawShort }
}

/** The queue's names for updating every Flathub app, and the Linux system's packages (#52). */
const val FLATHUB_UPDATE = "flathub-update"
const val LINUX_UPGRADE = "apt-upgrade"

/**
 * Flathub apps with newer builds than the installed ones, by Flatpak id, as checked at
 * [checkedAt] (0: never); [checking] while a check runs, [failed] when the last one couldn't.
 */
data class AppUpdates(
    val flathub: List<String> = emptyList(),
    val checkedAt: Long = 0L,
    val checking: Boolean = false,
    val failed: Boolean = false,
)

/** A launcher tab: either a category from the manifests or one the user made. */
data class LauncherTab(val title: String, val apps: List<PermissionManifest>, val custom: Boolean)

const val FAVORITES_TAB = "Favorites"

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as LauncherApplication).container
    val paths = container.paths
    private val probe = HostProbe(paths)
    val tabStore = TabStore(app)
    val homeLayout = HomeLayoutStore(app)
    val sessions = container.sessions
    val installState: StateFlow<InstallState> = container.installer.state

    private val prefs = app.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(
        runCatching { BackendMode.valueOf(prefs.getString(KEY_MODE, null)!!) }.getOrDefault(BackendMode.PROOT),
    )
    val mode: StateFlow<BackendMode> = _mode

    /** Apps that ship with the launcher. */
    private val bundled: List<PermissionManifest> = loadApps(app)

    /** Where the diagnostics appear inside a container that is granted them. */
    private fun shortcutManifest(s: Shortcut) = s.toManifest(container.diagnostics.dir)

    /** Bundled apps, those installed from the store and the user's shortcuts, wherever they're installed. */
    private val entries: StateFlow<List<PermissionManifest>> =
        combine(container.registry.userApps, container.shortcuts.shortcuts) { user, shortcuts ->
            bundled + user.filterNot { u -> bundled.any { it.id == u.id } } + shortcuts.map(::shortcutManifest)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, bundled + container.shortcuts.shortcuts.value.map(::shortcutManifest))

    /** Of [entries]' programs, those in the picked Droidspaces container; null outside that mode or until checked. */
    private val _containerPrograms = MutableStateFlow<Set<String>?>(null)

    /** What the picked Droidspaces container has, for its menu; null in the other modes, which list every entry. */
    private val containerMenu: StateFlow<ContainerMenu?> =
        combine(_mode, _containerPrograms, container.registry.installed, container.registry.flatpaks) { mode, programs, installed, flatpaks ->
            if (mode == BackendMode.DROIDSPACES) ContainerMenu(programs, installed, flatpaks) else null
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * The launcher's apps as their manifests describe them: [entries] plus the system's own menu
     * entries. A Droidspaces container lists only what it has, being the user's own system.
     */
    private val manifests: StateFlow<List<PermissionManifest>> =
        combine(entries, container.systemApps.apps, containerMenu) { all, system, menu ->
            val known = if (menu == null) all else all.filter(menu::has)
            known + newSystemApps(system, known)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, if (_mode.value == BackendMode.DROIDSPACES) emptyList() else entries.value)

    /**
     * The container's own menu entries, minus what the launcher lists already: same name, or
     * the same program (Firefox's desktop file next to the bundled Firefox entry).
     */
    private fun newSystemApps(system: List<PermissionManifest>, known: List<PermissionManifest>): List<PermissionManifest> {
        fun program(m: PermissionManifest) = m.exec.firstOrNull()?.substringAfterLast('/')
        val names = known.map { it.name.lowercase() }.toSet()
        val programs = known.mapNotNull(::program).toSet() + known.flatMap { it.packages }
        return system.filterNot { it.name.lowercase() in names || program(it) in programs }
    }

    /** When chroot's menus were last read: that takes su, so coming back doesn't always redo it. */
    private var chrootScannedAt = 0L

    /**
     * Re-reads the container's menu entries; done whenever the launcher comes back, at most once
     * a minute in chroot mode unless [force]d (after installs and removals).
     */
    fun scanSystemApps(force: Boolean = false) {
        val status = _status.value ?: return
        // Each mode lists its own system's apps; chroot's is read through su.
        val su = status.su
        val dsRoot = droidspacesRoot(status)
        when {
            _mode.value == BackendMode.PROOT && status.prootRootfs ->
                viewModelScope.launch { container.systemApps.scan(paths.prootRootfs) }
            _mode.value == BackendMode.DROIDSPACES && su != null && dsRoot != null -> {
                val now = android.os.SystemClock.elapsedRealtime()
                if (!force && now - chrootScannedAt < 60_000) return
                chrootScannedAt = now
                viewModelScope.launch { container.systemApps.scanAsRoot(su, dsRoot, File(getApplication<Application>().cacheDir, "chroot-icons")) }
            }
            _mode.value == BackendMode.CHROOT && su != null && status.chrootRootfs == true -> {
                val now = android.os.SystemClock.elapsedRealtime()
                if (!force && now - chrootScannedAt < 60_000) return
                chrootScannedAt = now
                viewModelScope.launch { container.systemApps.scanAsRoot(su, paths.chrootRootfs.path, File(getApplication<Application>().cacheDir, "chroot-icons")) }
            }
            else -> container.systemApps.clear()
        }
    }

    val shortcuts: StateFlow<List<Shortcut>> = container.shortcuts.shortcuts

    /** Adds [shortcut], or saves changes to it; a new one gets an id from its name. */
    fun saveShortcut(shortcut: Shortcut) {
        val s = if (shortcut.id.isNotEmpty()) shortcut
        else shortcut.copy(id = Shortcut.newId(shortcut.name, container.shortcuts.shortcuts.value.map { it.id }))
        container.shortcuts.save(s)
    }

    fun deleteShortcut(app: PermissionManifest) {
        container.shortcuts.delete(Shortcut.idOf(app))
        container.permissions.reset(app.id)
        container.exec.reset(app.id)
    }

    /** [app] with the permissions and the command the user set, where they changed either. */
    private fun withOverrides(app: PermissionManifest) = container.exec.apply(container.permissions.apply(app))

    /** Every app, with the permissions and commands the user set where they changed any. */
    val apps: StateFlow<List<PermissionManifest>> =
        combine(manifests, container.permissions.overrides, container.exec.overrides) { list, _, _ ->
            list.map(::withOverrides)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, bundled.map(::withOverrides))

    /** The permissions [appId]'s manifest asks for, before any change by the user. */
    fun defaultPermissions(appId: String): Permissions? =
        (manifests.value.firstOrNull { it.id == appId } ?: entries.value.firstOrNull { it.id == appId })?.permissions

    /** Changes [app]'s permissions from its next launch; returns what's wrong with them, if anything. */
    fun setPermissions(app: PermissionManifest, permissions: Permissions): List<String> =
        container.permissions.set(app, permissions, defaultPermissions(app.id) ?: app.permissions)

    fun resetPermissions(appId: String) = container.permissions.reset(appId)

    val permissionOverrides: StateFlow<Map<String, Permissions>> = container.permissions.overrides

    /** The command [appId]'s manifest asks for, before any change by the user. */
    fun defaultExec(appId: String): List<String>? =
        (manifests.value.firstOrNull { it.id == appId } ?: entries.value.firstOrNull { it.id == appId })?.exec

    /** Changes [app]'s command from its next launch; returns what's wrong with it, if anything. */
    fun setExec(app: PermissionManifest, exec: List<String>): List<String> =
        container.exec.set(app, exec, defaultExec(app.id) ?: app.exec)

    fun resetExec(appId: String) = container.exec.reset(appId)

    val catalog: StateFlow<CatalogState> = container.catalog.state
    val flathubCatalog: StateFlow<CatalogState> = container.flathub.state

    private val _storeSource = MutableStateFlow(
        runCatching { StoreSource.valueOf(app.getSharedPreferences("launcher", Context.MODE_PRIVATE).getString(KEY_STORE_SOURCE, null)!!) }
            .getOrDefault(StoreSource.DEBIAN),
    )
    /** Which store the Store tab shows. */
    val storeSource: StateFlow<StoreSource> = _storeSource

    private val _flathubReady = MutableStateFlow<Boolean?>(null)
    /** Whether Flathub is set up in the active container; null until checked. */
    val flathubReady: StateFlow<Boolean?> = _flathubReady

    /**
     * The Flathub apps installed from the store (they have launcher entries) whose files are in
     * the active container, by Flathub id.
     */
    val flathubInstalled: StateFlow<Set<String>> = combine(container.registry.userApps, container.registry.flatpaks) { list, present ->
        list.mapNotNull { it.flatpak?.app }.filter { present == null || it in present }.toSet()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _flathubFsync = MutableStateFlow(
        app.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean(KEY_FLATHUB_FSYNC, true),
    )
    /** Whether Flathub installs flush each file to storage: safe, and slow (PRoot above all). */
    val flathubFsync: StateFlow<Boolean> = _flathubFsync

    /** Tessera's stand-in for bubblewrap, which Flathub installs run in its place. */
    private val bwrapStandIn by lazy { getApplication<Application>().assets.open("flatpak/bwrap.sh").reader().use { it.readText() } }

    /** A Flathub install of [id], as the settings and the stand-in for bubblewrap have it. */
    private fun flathubInstallScript(id: String) = Flatpak.installScript(id, _flathubFsync.value, bwrapStandIn)

    fun setFlathubFsync(on: Boolean) {
        _flathubFsync.value = on
        prefs.edit().putBoolean(KEY_FLATHUB_FSYNC, on).apply()
    }

    fun setStoreSource(source: StoreSource) {
        _storeSource.value = source
        prefs.edit().putString(KEY_STORE_SOURCE, source.name).apply()
        openStore()
    }
    val installedPackages: StateFlow<Set<String>?> = container.registry.installed

    private val _status = MutableStateFlow<HostStatus?>(null)
    val status: StateFlow<HostStatus?> = _status

    /** Whether su has worked here before (in chroot mode), so using it again asks nothing. */
    var rootGranted = prefs.getBoolean(KEY_ROOT_GRANTED, false)
        private set

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** The first-run introduction; also openable again from Setup. */
    private val _introSeen = MutableStateFlow(prefs.getBoolean(LauncherContainer.KEY_INTRO_SEEN, false))
    val introSeen: StateFlow<Boolean> = _introSeen

    fun setIntroSeen(seen: Boolean) {
        prefs.edit().putBoolean(LauncherContainer.KEY_INTRO_SEEN, seen).apply()
        _introSeen.value = seen
    }

    private val _lowPower = MutableStateFlow(prefs.getBoolean(LauncherContainer.KEY_LOW_POWER, false))

    /** Low power mode: Tessera's own screens without blur and other costly effects (#21). */
    val lowPower: StateFlow<Boolean> = _lowPower

    fun setLowPower(on: Boolean) {
        prefs.edit().putBoolean(LauncherContainer.KEY_LOW_POWER, on).apply()
        _lowPower.value = on
    }

    private val _androidLinks = MutableStateFlow(sessions.androidLinks())

    /** Whether web links Linux apps open go to Android's "Open with" (#17). */
    val androidLinks: StateFlow<Boolean> = _androidLinks

    fun setAndroidLinks(on: Boolean) {
        sessions.setAndroidLinks(on)
        _androidLinks.value = on
    }

    /** Whether a newer Tessera is out, and the check for it; see [UpdateChecker]. */
    val updates = container.updates

    private val _diagnosticsEnabled = MutableStateFlow(prefs.getBoolean(LauncherContainer.KEY_DIAGNOSTICS, true))

    /** Whether ended sessions are recorded for the user (and for whoever helps them). */
    val diagnosticsEnabled: StateFlow<Boolean> = _diagnosticsEnabled

    fun setDiagnosticsEnabled(on: Boolean) {
        prefs.edit().putBoolean(LauncherContainer.KEY_DIAGNOSTICS, on).apply()
        _diagnosticsEnabled.value = on
        // Off means gone, not just paused: these name the user's apps and folders.
        if (!on) viewModelScope.launch(Dispatchers.IO) { container.diagnostics.clear() }
    }

    /**
     * Everything an assistant needs to diagnose this phone, as Markdown: how Tessera works, how
     * it is set up here, and the sessions that ended most recently. For the clipboard, and
     * written where a container that was granted it can read the same thing.
     */
    suspend fun diagnosticsReport(): String = withContext(Dispatchers.IO) {
        val state = diagnosticsState()
        container.diagnostics.writeState(state)
        container.diagnostics.report(state)
    }

    /** How this phone is set up, in the user's terms. */
    private fun diagnosticsState(): String {
        val status = _status.value
        val apps = apps.value
        val context = getApplication<Application>()
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unknown"
        return buildString {
            appendLine("## This phone")
            appendLine()
            appendLine("- Tessera $version")
            appendLine("- ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            // Names the ROM (LineageOS, GrapheneOS, a beta), which can matter more than the version (#14).
            appendLine("- Build: ${android.os.Build.DISPLAY} (${android.os.Build.FINGERPRINT})")
            appendLine("- ABI: ${android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
            appendLine("- Engine: ${_mode.value.rawLabel}${if (status?.su != null) " (root available)" else " (no root)"}")
            appendLine("- Debian installed: PRoot ${status?.prootRootfs}, chroot ${status?.chrootRootfs}")
            if (_mode.value == BackendMode.DROIDSPACES) {
                val c = status?.droidspacesSelected
                appendLine("- Droidspaces: ${status?.droidspacesBinary ?: "not found"}, container ${c?.name ?: "none picked"}" +
                    (c?.let { " (${if (it.running) "running" else "stopped"}, Tessera's folders ${if (it.bridged) "bound" else "not bound"}, net ${it.config.netMode}, Android storage ${it.config.androidStorage})" } ?: ""))
                if (c != null) {
                    appendLine("- Container system: ${c.release?.label ?: "unknown"}${if (!c.supported) " (not supported: not Debian or Ubuntu)" else ""}, " +
                        "launch tools missing: ${c.missingTools?.joinToString()?.ifEmpty { "none" } ?: "unknown"}")
                }
            }
            appendLine("- PRoot binary present: ${status?.prootBinary}")
            appendLine("- Background process limit on: ${status?.phantomProcessLimit} (on means Android may kill apps in the background)")
            appendLine("- GPU: ${GpuDriver.describe(getApplication())}")
            appendLine("- GPU driver available: ${gpuAvailable()}, acceleration on: ${_gpuEnabled.value}")
            appendLine()
            appendLine("## Apps in the launcher (${apps.size})")
            appendLine()
            apps.forEach { a ->
                val overridden = if (a.id in container.permissions.overrides.value) " [permissions changed by the user]" else ""
                appendLine("- ${a.name} (`${a.id}`): `${a.exec.joinToString(" ")}`${if (a.gui) ", windowed" else ", terminal"}$overridden")
            }
        }
    }

    init {
        refresh()
        container.updates.check()
        viewModelScope.launch { apps.collect { container.launcherApps.value = it } }
        // Re-probe once an install finishes so Setup and the launch buttons update.
        viewModelScope.launch {
            installState.collect { if (it == InstallState.Done) refresh() }
        }
    }

    /** A Debian app that stopped, and what it said was missing; see [missingFor]. */
    data class MissingPrompt(val sessionId: String, val app: PermissionManifest, val missing: Missing)

    private val _missingPrompt = MutableStateFlow<MissingPrompt?>(null)
    /** The latest app to stop for want of something a package would bring, until dismissed. */
    val missingPrompt: StateFlow<MissingPrompt?> = _missingPrompt

    fun dismissMissingPrompt() { _missingPrompt.value = null }

    /**
     * What [s] said it couldn't find as it stopped, when a Debian package would bring it: windowed
     * apps that ended by themselves with an error, not Flathub's (their runtime brings what they
     * need) nor terminals (where "command not found" is just a typo).
     */
    fun missingFor(s: RunningSession): Missing? =
        if (s.running || s.endedBy != null || s.exitCode == 0 || s.terminal != null || s.app.flatpak != null) null
        else MissingPackages.find(s.output)

    init {
        // Which of the launcher's programs the picked Droidspaces container has, for its menu
        // ([containerMenu]): again when it, its packages or the launcher's entries change.
        viewModelScope.launch {
            var lastRoot: String? = null
            // Not while a check runs (status null): the menu would blink back to dpkg's view.
            combine(_mode, _status.filterNotNull(), entries, container.registry.installed) { mode, s, list, installed ->
                val su = s.su
                val root = s.droidspacesSelected?.hostRoot
                val query = if (mode != BackendMode.DROIDSPACES || su == null || root == null) null
                else Triple(su, root, ContainerMenu.programsOf(list))
                // With the packages, so an install asks again: the same programs in the same
                // container was no change, and an app just installed stayed out of the menu.
                query?.let { it to installed }
            }.distinctUntilChanged().collectLatest { asked ->
                val q = asked?.first
                // Only the programs of this container count; another's would show what isn't here.
                if (q?.second != lastRoot) _containerPrograms.value = null
                lastRoot = q?.second
                if (q == null) return@collectLatest
                val (su, root, programs) = q
                withContext(Dispatchers.IO) { DroidspacesHost(su).existing(root, programs) }?.let { _containerPrograms.value = it }
            }
        }
    }

    private val _reopen = Channel<PermissionManifest>(Channel.BUFFERED)
    /** Apps whose missing package was just installed, to offer opening again. */
    val reopen = _reopen.receiveAsFlow()

    init {
        // An app that stopped on its own, saying what it couldn't find: offer the package once.
        viewModelScope.launch {
            val seen = mutableSetOf<String>()
            sessions.sessions.collect { list ->
                list.filter { !it.running && seen.add(it.session.id) }.firstNotNullOfOrNull { s ->
                    missingFor(s)?.let { MissingPrompt(s.session.id, s.app, it) }
                }?.let { _missingPrompt.value = it }
            }
        }
    }

    /** Finds the package with [missing] and installs it, in the queue; false when no system is ready. */
    fun installMissing(app: PermissionManifest, missing: Missing): Boolean {
        val backend = backend() ?: return false
        if (blocker(_status.value, _mode.value) != null) return false
        val store = configStore(_status.value, _mode.value)
        _missingPrompt.value = null
        container.queue.enqueue(
            AppStrings.get(R.string.vm_job_missing_title, app.name, missing.label),
            listOf("missing:${missing.pattern}"), QueueAction.INSTALL, app.iconFile, backend,
            script = MissingPackages.script(missing),
        ) {
            container.registry.refreshInstalled(store)
            _reopen.send(app)
        }
        return true
    }

    /** Installs Linux for the current mode: into app storage for PRoot, as root for chroot. */
    fun install(distro: Distro = Distro.DEBIAN) {
        val su = _status.value?.su
        if (_mode.value == BackendMode.CHROOT && su != null) container.installer.start(distro, su)
        else container.installer.start(distro)
    }

    fun cancelInstall() = container.installer.cancel()

    /** Whether this phone and build can use hardware graphics at all. */
    fun gpuAvailable() = GpuDriver.available(getApplication())

    private val _gpuEnabled = MutableStateFlow(sessions.gpuEnabled())
    val gpuEnabled: StateFlow<Boolean> = _gpuEnabled

    private val _gpuApps = MutableStateFlow(0)
    /** Bumped when an app's own GPU switch or fixes change, so sheets re-read them. */
    val gpuApps: StateFlow<Int> = _gpuApps

    /** [app]'s GPU acceleration, or null when it can't have any. */
    fun gpuFor(app: PermissionManifest): Boolean? =
        if (app.gui && gpuAvailable()) sessions.gpuFor(app.id) else null

    fun setGpuFor(app: PermissionManifest, on: Boolean) {
        sessions.setGpuFor(app.id, on)
        _gpuApps.value++
    }

    fun gpuFixesFor(app: PermissionManifest): Set<GpuFix> = sessions.gpuFixesFor(app.id)

    fun setGpuFix(app: PermissionManifest, fix: GpuFix, on: Boolean) {
        val fixes = sessions.gpuFixesFor(app.id)
        sessions.setGpuFixesFor(app.id, if (on) fixes + fix else fixes - fix)
        _gpuApps.value++
    }

    /** Whether [app] runs with a compositor, for windows with see-through parts (#23); null when it can't. */
    fun compositingFor(app: PermissionManifest): Boolean? =
        if (app.gui && !app.desktop) sessions.compositeFor(app.id) else null

    /** Turns [app]'s compositor on or off from its next start; the first time, its package is installed. */
    fun setCompositing(app: PermissionManifest, on: Boolean) {
        sessions.setCompositeFor(app.id, on)
        _gpuApps.value++
        if (!on) return
        viewModelScope.launch {
            val store = configStore(_status.value, _mode.value) ?: return@launch
            val backend = backend() ?: return@launch
            if (container.registry.installed.value == null) container.registry.refreshInstalled(store)
            val installed = container.registry.installed.value ?: return@launch
            val pkg = com.daryan.tessera.container.COMPOSITOR_PACKAGE
            if (pkg in installed || container.queue.jobs.value.any { it.active && pkg in it.packages }) return@launch
            container.queue.enqueue(AppStrings.get(R.string.vm_job_compositor, pkg), listOf(pkg), QueueAction.INSTALL, null, backend, fallback = debianFallback()) {
                container.registry.refreshInstalled(store)
            }
            _messages.send(AppStrings.get(R.string.vm_msg_installing_compositor))
        }
    }

    /** How Linux apps look; see docs/LOOK-AND-FEEL.md. */
    val appearance = container.appearance.global

    /** Changes how Linux apps look; running ones follow at once. */
    fun setAppearance(appearance: com.daryan.tessera.container.Appearance) {
        container.appearance.setGlobal(appearance)
        sessions.refreshThemes()
    }

    /** Linux themes the user imported. */
    val linuxThemes = container.linuxThemes.themes

    /**
     * Imports the Linux themes in the archive at [uri] and switches to the first, so Linux apps
     * and Tessera take it at once. Says what happened either way.
     */
    fun importTheme(uri: android.net.Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { container.linuxThemes.import(it) }
                        ?: error(AppStrings.get(R.string.vm_err_open_file))
                }
            }
            result.onSuccess { imported ->
                val families = imported.map { it.family }.distinct()
                setAppearance(container.appearance.global.value.copy(enabled = true, linuxTheme = families.first()))
                val list = families.joinToString()
                _messages.send(
                    if (imported.size > families.size) AppStrings.get(R.string.vm_theme_imported_light_dark, list)
                    else AppStrings.get(R.string.vm_theme_imported, list),
                )
            }.onFailure { failed(AppStrings.get(R.string.vm_err_import_theme, it.message.orEmpty())) }
        }
    }

    /** Removes an imported theme; back to the phone's colors if it was in use. */
    fun deleteTheme(family: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { container.linuxThemes.delete(family) }
            val look = container.appearance.global.value
            if (look.linuxTheme == family) setAppearance(look.copy(linuxTheme = null))
        }
    }

    /** Apps the user left out of theming. */
    val unthemed = container.appearance.unthemed

    fun setThemed(app: PermissionManifest, themed: Boolean) = container.appearance.setThemed(app.id, themed)

    fun setGpuEnabled(on: Boolean) {
        sessions.setGpuEnabled(on)
        _gpuEnabled.value = on
    }

    /** Lifts Android's background process limit through su, then checks again. */
    fun liftPhantomLimit() {
        val su = _status.value?.su ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { PhantomLimit.lift(su) }
            if (!ok) failed(AppStrings.get(R.string.vm_err_phantom_limit))
            refresh()
        }
    }

    private val _removingLinux = MutableStateFlow(false)
    /** Whether [removeChrootLinux] is deleting the system, which can take a while. */
    val removingLinux: StateFlow<Boolean> = _removingLinux

    /**
     * Deletes chroot mode's Linux system, its apps and their files, after closing what runs in it;
     * chroot mode's the one Android's uninstall can't clean up. [restoreLimit] also puts Android's
     * limit on background processes back.
     */
    fun removeChrootLinux(restoreLimit: Boolean) {
        val su = _status.value?.su ?: return
        if (_removingLinux.value) return
        viewModelScope.launch {
            if (container.installer.state.value.running || container.queue.jobs.value.any { it.active }) {
                _messages.send(AppStrings.get(R.string.vm_msg_wait_install_remove))
                return@launch
            }
            _removingLinux.value = true
            try {
                fun inChroot(s: RunningSession) = s.running && s.backend == ChrootBackend.NAME
                sessions.sessions.value.filter(::inChroot).forEach { sessions.stop(it.session.id) }
                kotlinx.coroutines.withTimeoutOrNull(5_000) {
                    sessions.sessions.first { list -> list.none(::inChroot) }
                }
                val problem = withContext(Dispatchers.IO) { ChrootSetup.remove(su, container.paths.chrootRootfs.path) }
                if (problem != null) {
                    failed(problem)
                    return@launch
                }
                val restored = !restoreLimit || withContext(Dispatchers.IO) { PhantomLimit.restore(su) }
                _messages.send(
                    AppStrings.get(if (restored) R.string.vm_msg_linux_removed else R.string.vm_msg_linux_removed_limit_failed),
                )
            } finally {
                _removingLinux.value = false
            }
            refresh()
        }
    }

    /** A backup or a restore of the Linux system under way: which, and how much of the file is through. */
    data class BackupProgress(val restoring: Boolean, val bytes: Long)

    private val _backup = MutableStateFlow<BackupProgress?>(null)
    val backup: StateFlow<BackupProgress?> = _backup

    /** Why the Linux system can't be backed up or restored right now, or null when it can. */
    private fun backupBlocker(): String? = when {
        _backup.value != null -> AppStrings.get(R.string.vm_backup_busy)
        _mode.value == BackendMode.DROIDSPACES -> AppStrings.get(R.string.vm_backup_droidspaces)
        container.installer.state.value.running || container.queue.jobs.value.any { it.active } -> AppStrings.get(R.string.vm_backup_wait_install)
        sessions.sessions.value.any { it.running } -> AppStrings.get(R.string.vm_backup_close_apps)
        _mode.value == BackendMode.CHROOT && _status.value?.su == null -> AppStrings.get(R.string.vm_err_no_root)
        else -> null
    }

    /**
     * Saves the active engine's Linux system, apps and home folder included, as a .tar.gz at
     * [uri] (#19); see [com.daryan.tessera.container.LinuxBackup].
     */
    fun backupLinux(uri: android.net.Uri) {
        val backups = com.daryan.tessera.container.LinuxBackup
        viewModelScope.launch {
            backupBlocker()?.let { return@launch failed(it) }
            val chroot = _mode.value == BackendMode.CHROOT
            val su = _status.value?.su
            _backup.value = BackupProgress(restoring = false, bytes = 0)
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri) ?: error(AppStrings.get(R.string.vm_err_open_file))
                    out.use { o ->
                        val progress: (Long) -> Unit = { _backup.value = BackupProgress(false, it) }
                        if (chroot) backups.backupChroot(su!!, paths.chrootRootfs.path, o, progress)
                        else backups.backupProot(paths.prootRootfs, Build.SUPPORTED_ABIS.first(), o, progress)
                    }
                }
            }
            _backup.value = null
            result.onSuccess { _messages.send(AppStrings.get(R.string.vm_msg_backup_done)) }.onFailure {
                // What was written isn't a backup: not left lying about to be trusted later.
                runCatching { android.provider.DocumentsContract.deleteDocument(getApplication<Application>().contentResolver, uri) }
                failed(it.message ?: AppStrings.get(R.string.vm_err_backup_failed))
            }
        }
    }

    /** Puts the backup at [uri] back as the active engine's Linux system, replacing PRoot mode's. */
    fun restoreLinux(uri: android.net.Uri) {
        val backups = com.daryan.tessera.container.LinuxBackup
        viewModelScope.launch {
            backupBlocker()?.let { return@launch failed(it) }
            val chroot = _mode.value == BackendMode.CHROOT
            val su = _status.value?.su
            _backup.value = BackupProgress(restoring = true, bytes = 0)
            val problem = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val progress: (Long) -> Unit = { _backup.value = BackupProgress(true, it) }
                    val input = resolver.openInputStream(uri) ?: error(AppStrings.get(R.string.vm_err_open_file))
                    if (chroot) {
                        // Root reads it from the app's cache: it can't open what Android's picker hands over.
                        val copy = File(getApplication<Application>().cacheDir, "restore.tar.gz")
                        try {
                            var done = 0L
                            input.use { from ->
                                copy.outputStream().use { to ->
                                    val buf = ByteArray(1 shl 16)
                                    while (true) {
                                        val r = from.read(buf)
                                        if (r < 0) break
                                        to.write(buf, 0, r)
                                        done += r
                                        progress(done)
                                    }
                                }
                            }
                            backups.restoreChroot(su!!, paths.chrootRootfs.path, copy)?.let { error(it) }
                        } finally {
                            copy.delete()
                        }
                    } else {
                        input.use { backups.restoreProot(paths.prootRootfs, Build.SUPPORTED_ABIS.first(), it, progress) }
                    }
                }.exceptionOrNull()
            }
            _backup.value = null
            if (problem != null) failed(problem.message ?: AppStrings.get(R.string.vm_err_restore_failed))
            else _messages.send(AppStrings.get(R.string.vm_msg_restore_done))
            // Whatever happened, the system isn't what it was: look again.
            container.baseLibrariesChecked.clear()
            container.guiHelpersChecked.clear()
            refresh()
        }
    }

    /**
     * All, then Favorites (once there are any), the categories and the user's own tabs. Pinned
     * apps lead every tab, in the order they were pinned.
     */
    fun tabs(
        apps: List<PermissionManifest>,
        custom: List<CustomTab>,
        pinned: List<String> = emptyList(),
        favorites: List<String> = emptyList(),
        layout: HomeLayout = HomeLayout(),
    ): List<LauncherTab> {
        val apps = apps.filterNot { it.desktop }
        val byId = apps.associateBy { it.id }
        fun tab(title: String, list: List<PermissionManifest>, custom: Boolean = false) =
            LauncherTab(title, arrange(list, title, layout, pinned), custom)
        return buildList {
            add(tab(AppStrings.get(R.string.vm_tab_all).ifEmpty { "All" }, apps))
            val favs = favorites.mapNotNull { byId[it] }
            if (favs.isNotEmpty()) add(tab(AppStrings.get(R.string.vm_tab_favorites).ifEmpty { FAVORITES_TAB }, favs))
            // Always there, even empty: it's where new shortcuts are made.
            add(tab(SHORTCUTS_TAB, apps.filter { it.category == SHORTCUTS_TAB }))
            apps.map { it.category }.filter { it != SHORTCUTS_TAB }.distinct().sorted().forEach { cat ->
                add(tab(cat, apps.filter { it.category == cat }))
            }
            custom.forEach { t ->
                add(tab(t.name, apps.filter { it.id in t.appIds }, custom = true))
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _status.value = null
            val s = withContext(Dispatchers.IO) {
                probe.probe().let { s ->
                    s.copy(
                        phantomProcessLimit = PhantomLimit.lifted(getApplication(), s.su) != true,
                        // Only in chroot mode: it takes su, which PRoot users shouldn't be asked for.
                        chrootRootfs = if (_mode.value == BackendMode.CHROOT && s.su != null) probe.chrootInstalled(s.su) else null,
                    ).let { base ->
                        // Likewise Droidspaces: its containers are found through su.
                        if (_mode.value == BackendMode.DROIDSPACES && s.su != null) discoverDroidspaces(base, s.su) else base
                    }
                }
            }
            _status.value = s
            // If Droidspaces is the persisted mode, bring its selected, already-prepared container
            // up automatically. Do this once per selected name per ViewModel lifetime: refresh()
            // runs for many reasons, and a failed start must not create a retry loop.
            maybeAutoStartDroidspaces(s)
            // su answered (chroot mode found or didn't find its system): root was granted, so
            // the task manager may use it in PRoot mode too, without a prompt nobody asked for.
            if ((s.chrootRootfs != null || s.droidspacesContainers != null) && !rootGranted) {
                rootGranted = true
                prefs.edit().putBoolean(KEY_ROOT_GRANTED, true).apply()
            }
            if (s.su == null && _mode.value != BackendMode.PROOT) _mode.value = BackendMode.PROOT
            // Chroot sessions an earlier run of the app left behind (an update, being killed):
            // once a run, before anything starts. Only root can see them.
            if (_mode.value != BackendMode.PROOT && s.su != null && !container.chrootSwept && sessions.sessions.value.none { it.running }) {
                container.chrootSwept = true
                withContext(Dispatchers.IO) { ProcessTree.killSessionAsRoot(s.su, null) }
            }
            // Unpack the GPU driver ahead of launches (after Linux is installed, or an app update).
            if (s.prootRootfs && GpuDriver.available(getApplication())) {
                withContext(Dispatchers.IO) { GpuDriver.install(getApplication(), paths.prootRootfs) }
            }
            if (s.prootRootfs && UsbBridge.available(getApplication())) {
                withContext(Dispatchers.IO) { UsbBridge.install(getApplication(), paths.prootRootfs) }
            }
            if (s.prootRootfs && ThemePack.bundle.available(getApplication())) {
                withContext(Dispatchers.IO) { ThemePack.bundle.install(getApplication(), paths.prootRootfs) }
            }
            if (_mode.value == BackendMode.CHROOT && s.su != null && s.chrootRootfs == true && GpuDriver.available(getApplication())) {
                withContext(Dispatchers.IO) { GpuDriver.installAsRoot(getApplication(), paths.chrootRootfs, s.su) }
            }
            if (_mode.value == BackendMode.CHROOT && s.su != null && s.chrootRootfs == true && ThemePack.bundle.available(getApplication())) {
                withContext(Dispatchers.IO) { ThemePack.bundle.installAsRoot(getApplication(), paths.chrootRootfs, s.su) }
            }
            // A Droidspaces container Tessera was set up in: the same driver and theme files.
            val dsRoot = droidspacesRoot(s)
            if (dsRoot != null && s.su != null && GpuDriver.available(getApplication())) {
                withContext(Dispatchers.IO) { GpuDriver.installAsRoot(getApplication(), File(dsRoot), s.su) }
            }
            if (dsRoot != null && s.su != null && ThemePack.bundle.available(getApplication())) {
                withContext(Dispatchers.IO) { ThemePack.bundle.installAsRoot(getApplication(), File(dsRoot), s.su) }
            }
            addBaseLibraries()
            addMissingGuiHelpers()
            configStore(_status.value, _mode.value)?.let { container.registry.refreshInstalled(it) }
            scanSystemApps(force = true)
        }
    }

    /**
     * Queues the libraries apps expect ([BASE_LIBRARIES]) that the container lacks: right
     * after Linux is installed, and once for systems installed before them.
     */
    private suspend fun addBaseLibraries() {
        if (checkKey() in container.baseLibrariesChecked) return
        val store = configStore(_status.value, _mode.value) ?: return
        val backend = backend() ?: return
        container.registry.refreshInstalled(store)
        // Unread (no Linux yet, or dpkg's status unreadable): check again next time.
        val installed = container.registry.installed.value ?: return
        container.baseLibrariesChecked += checkKey()
        val missing = missingPackages(BASE_LIBRARIES, installed)
        if (missing.isEmpty()) return
        // Names are Debian 13's; what another release or a derivative lacks is skipped.
        container.queue.enqueue(AppStrings.get(R.string.vm_job_graphics_libs), missing, QueueAction.INSTALL, null, backend, optional = missing.toSet(), fallback = debianFallback()) {
            container.registry.refreshInstalled(store)
        }
    }

    /**
     * Containers set up before a GUI helper was added (the focus watcher's AT-SPI packages)
     * get it queued once: only where GUI apps are in use, i.e. the window manager is there.
     * Theme companions ([THEME_COMPANIONS]) of installed toolkits come along.
     */
    private suspend fun addMissingGuiHelpers() {
        if (checkKey() in container.guiHelpersChecked) return
        val store = configStore(_status.value, _mode.value) ?: return
        val backend = backend() ?: return
        container.guiHelpersChecked += checkKey()
        container.registry.refreshInstalled(store)
        val installed = container.registry.installed.value ?: return
        if ("matchbox-window-manager" !in installed) return
        // And what lets Qt and LibreOffice, where installed, follow the theme, and a desktop's
        // file manager.
        val companions = (THEME_COMPANIONS + DESKTOP_COMPANIONS).filterKeys { it in installed }.values.filterNot { it in installed }
        val missing = GUI_HELPER_PACKAGES.filterNot { it in installed } + companions
        if (missing.isEmpty()) return
        container.queue.enqueue(AppStrings.get(R.string.vm_job_gui_helpers), missing, QueueAction.INSTALL, null, backend, optional = missing.toSet(), fallback = debianFallback()) {
            container.registry.refreshInstalled(store)
        }
    }

    // ---------------------------------------------------------------- Droidspaces

    private val _containerBusy = MutableStateFlow<String?>(null)

    // Prevent repeated refreshes from repeatedly trying to start a container that failed to start.
    // This resets with the ViewModel, so the persisted selection is auto-started on the next app launch.
    private val autoStartAttempted = mutableSetOf<String>()

    /** What the Droidspaces container is doing now ("Starting web"), while it does it. */
    val containerBusy: StateFlow<String?> = _containerBusy

    /** Where the running, set-up Droidspaces container's files are, as root sees them; null when there's no such. */
    private fun droidspacesRoot(status: HostStatus): String? =
        if (_mode.value == BackendMode.DROIDSPACES) status.droidspacesSelected?.takeIf { it.running && it.bridged }?.hostRoot else null

    /**
     * Whether installs may take what the system lacks from Debian 13 ([QueueJob.fallback]): a
     * Droidspaces container whose system Debian 13's packages fit ([GuestRelease.takesDebianFallback]).
     */
    private fun debianFallback(): Boolean =
        _mode.value == BackendMode.DROIDSPACES && _status.value?.droidspacesSelected?.release?.takesDebianFallback == true

    /** What the first-run checks of libraries and helpers are remembered under: per container in Droidspaces mode. */
    private fun checkKey(): String =
        if (_mode.value == BackendMode.DROIDSPACES) "DROIDSPACES:${_status.value?.droidspacesName}" else _mode.value.name

    /**
     * [status] with Droidspaces' containers found through [su]. The one the user picked stays
     * picked while it exists; with none picked, a single container is picked for them. Blocks.
     */
    private fun discoverDroidspaces(status: HostStatus, su: String): HostStatus {
        val host = DroidspacesHost(su)
        val binary = host.binary() ?: return status.copy(droidspacesContainers = emptyList(), droidspacesName = null)
        val found = host.containers(binary, Droidspaces.bridgeBinds(paths)) ?: return status.copy(droidspacesBinary = binary, droidspacesContainers = emptyList())
        val chosen = prefs.getString(KEY_DS_CONTAINER, null)
        val name = chosen?.takeIf { c -> found.any { it.name == c } } ?: found.singleOrNull()?.name
        if (name != null && name != chosen) prefs.edit().putString(KEY_DS_CONTAINER, name).apply()
        return status.copy(droidspacesBinary = binary, droidspacesContainers = found, droidspacesName = name)
    }

    private fun maybeAutoStartDroidspaces(status: HostStatus) {
        if (_mode.value != BackendMode.DROIDSPACES || status.su == null || status.droidspacesBinary == null) return
        val target = status.droidspacesSelected ?: return
        // Don't start an unprepared container: without Tessera's bridge binds it cannot launch apps.
        if (target.running || !target.bridged || !target.supported || _containerBusy.value != null) return
        if (!autoStartAttempted.add(target.name)) return
        startContainer()
    }

    /** Uses [name] for Linux apps in Droidspaces mode. Each container is its own system: it's checked, and what's installed in it. */
    fun selectContainer(name: String) {
        prefs.edit().putString(KEY_DS_CONTAINER, name).apply()
        _flathubReady.value = null
        refresh()
    }

    fun startContainer() = controlContainer(AppStrings.get(R.string.vm_ds_starting)) { host, binary, c -> host.start(binary, c.name) }

    /** Installs what Tessera's launch script needs in the picked, running container ([Droidspaces.LAUNCH_TOOLS]). */
    fun installContainerTools() = controlContainer(AppStrings.get(R.string.vm_ds_installing_tools)) { host, binary, c -> host.installLaunchTools(binary, c.name) }

    fun stopContainer() = controlContainer(AppStrings.get(R.string.vm_ds_stopping)) { host, binary, c -> host.stop(binary, c.name) }

    /**
     * Shares Tessera's folders into the picked container (its saved config) and restarts it if it
     * runs: Droidspaces binds folders when a container boots, not into a running one.
     */
    fun prepareContainer() = controlContainer(AppStrings.get(R.string.vm_ds_setting_up)) { host, binary, c ->
        host.prepare(binary, c.name, Droidspaces.bridgeBinds(paths), restart = c.running)
    }

    private fun controlContainer(verb: String, action: (DroidspacesHost, String, DroidspacesContainer) -> DroidspacesHost.Result) {
        val s = _status.value ?: return
        val su = s.su
        val binary = s.droidspacesBinary
        val target = s.droidspacesSelected
        if (su == null || binary == null || target == null || _containerBusy.value != null) return
        viewModelScope.launch {
            _containerBusy.value = "$verb ${target.name}"
            val result = withContext(Dispatchers.IO) { action(DroidspacesHost(su), binary, target) }
            if (!result.ok) {
                val reason = result.output.lineSequence().lastOrNull { it.isNotBlank() }?.trim()
                    ?: AppStrings.get(R.string.vm_ds_no_reason)
                failed(AppStrings.get(R.string.vm_container_failed, verb, target.name, reason))
            }
            _containerBusy.value = null
            refresh()
        }
    }

    fun setMode(mode: BackendMode) {
        _mode.value = mode
        // Each mode's system has its own Flathub setup.
        _flathubReady.value = null
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        // Each mode has its own system: check it, and what's installed in it.
        refresh()
    }

    fun backend(mode: BackendMode = _mode.value): ContainerBackend? = when (mode) {
        BackendMode.PROOT -> container.proot()
        BackendMode.CHROOT -> _status.value?.su?.let { container.chroot(it) }
        BackendMode.DROIDSPACES -> _status.value?.let { s ->
            val target = s.droidspacesSelected
            val binary = s.droidspacesBinary
            // Only a running container that has Tessera's folders: apps start inside it.
            if (s.su != null && binary != null && target != null && target.running && target.bridged) {
                container.droidspaces(s.su, binary, target)
            } else null
        }
    }

    /** Why [mode] cannot launch apps yet, or null when it can. */
    fun blocker(status: HostStatus?, mode: BackendMode): String? = when {
        status == null -> AppStrings.get(R.string.vm_checking_system)
        mode == BackendMode.PROOT && !status.prootBinary -> AppStrings.get(R.string.vm_blocker_no_proot)
        mode == BackendMode.PROOT && !status.prootRootfs -> AppStrings.get(R.string.vm_blocker_no_linux)
        mode == BackendMode.CHROOT && status.su == null -> AppStrings.get(R.string.vm_err_no_root)
        mode == BackendMode.CHROOT && status.chrootRootfs == false -> AppStrings.get(R.string.vm_blocker_no_chroot_linux)
        mode == BackendMode.DROIDSPACES && status.su == null -> AppStrings.get(R.string.vm_err_no_root)
        mode == BackendMode.DROIDSPACES && status.droidspacesContainers == null -> AppStrings.get(R.string.vm_blocker_checking_ds)
        mode == BackendMode.DROIDSPACES && status.droidspacesBinary == null -> AppStrings.get(R.string.vm_blocker_no_ds)
        mode == BackendMode.DROIDSPACES && status.droidspacesContainers?.isEmpty() == true -> AppStrings.get(R.string.vm_blocker_no_ds_containers)
        mode == BackendMode.DROIDSPACES && status.droidspacesSelected == null -> AppStrings.get(R.string.vm_blocker_pick_ds)
        mode == BackendMode.DROIDSPACES && status.droidspacesSelected?.supported == false ->
            AppStrings.get(R.string.vm_blocker_ds_unsupported, status.droidspacesSelected?.release?.label.orEmpty())
        mode == BackendMode.DROIDSPACES && status.droidspacesSelected?.bridged != true -> AppStrings.get(R.string.vm_blocker_ds_not_setup)
        mode == BackendMode.DROIDSPACES && status.droidspacesSelected?.running != true ->
            AppStrings.get(R.string.vm_blocker_ds_stopped, status.droidspacesName.orEmpty())
        mode == BackendMode.DROIDSPACES && !status.droidspacesSelected?.missingTools.isNullOrEmpty() ->
            AppStrings.get(
                R.string.vm_blocker_ds_missing_tools,
                status.droidspacesName.orEmpty(),
                status.droidspacesSelected?.missingTools?.joinToString().orEmpty(),
            )
        else -> null
    }

    /**
     * Whether [app] is installed in the container. Null when that can't be checked: chroot
     * rootfs isn't readable by the app, or the manifest names no packages.
     */
    fun installed(app: PermissionManifest, status: HostStatus?, mode: BackendMode): Boolean? = when {
        // A Flathub app's entry is shared by both engines; its files may be in the other's system.
        app.flatpak != null -> container.registry.flatpaks.value?.let { app.flatpak.app in it }
        // A shortcut's command is bash; what it needs is its packages.
        Shortcut.isShortcut(app) ->
            if (app.packages.isEmpty()) null
            else container.registry.installed.value?.let { have -> app.packages.all { it in have } }
        mode == BackendMode.PROOT && status?.prootRootfs == true -> PackageInstall.isInstalled(app, paths.prootRootfs)
        // Chroot mode has its own system, read through su: its dpkg status says what's there.
        mode != BackendMode.PROOT && app.packages.isNotEmpty() ->
            container.registry.installed.value?.let { have -> app.packages.all { it in have } }
        else -> null
    }

    /**
     * Where the side menu's config files are read and written for [mode], or null when that
     * container isn't available (PRoot rootfs not installed, or no root for chroot).
     */
    fun configStore(status: HostStatus?, mode: BackendMode): ConfigStore? = when {
        status == null -> null
        mode == BackendMode.PROOT && status.prootRootfs -> DirectConfigStore(paths.prootRootfs)
        mode == BackendMode.CHROOT && status.su != null -> SuConfigStore(status.su, paths.chrootRootfs.path)
        // The container's files as root sees them; its normal user is the app's own uid.
        mode == BackendMode.DROIDSPACES && status.su != null ->
            status.droidspacesSelected?.hostRoot?.let { SuConfigStore(status.su, it, android.os.Process.myUid()) }
        else -> null
    }

    /** Loads the store catalog for the active container's release, and what it has installed. */
    fun openStore(refresh: Boolean = false) {
        val store = configStore(_status.value, _mode.value)
        if (_storeSource.value == StoreSource.FLATHUB) {
            viewModelScope.launch {
                val ready = checkFlathub(store)
                if (ready) container.flathub.load(refresh)
            }
            return
        }
        viewModelScope.launch {
            // The catalog of the system apps install into: Debian's, or Ubuntu's for Ubuntu.
            val release = GuestRelease.parse(
                runCatching { store?.read("/etc/os-release") ?: store?.read("/usr/lib/os-release") }.getOrNull(),
            )
            val arch = StoreCatalog.debianArch(Build.SUPPORTED_ABIS.first())
            container.catalog.load(CatalogSource.forRelease(release, arch), arch, refresh)
            container.registry.refreshInstalled(store)
        }
    }

    fun storeIcon(app: StoreApp) =
        if (app.source == StoreSource.FLATHUB) container.flathub.iconFile(app) else container.catalog.iconFile(app)

    /** [app]'s icon, downloading it first for catalogs that don't pack them (Flathub's). */
    suspend fun loadStoreIcon(app: StoreApp): File? =
        if (app.source == StoreSource.FLATHUB) container.flathub.icon(app) else container.catalog.iconFile(app)

    /** What [app]'s jobs are called in the install queue's package lists. */
    fun storeJobKey(app: StoreApp) = if (app.source == StoreSource.FLATHUB) flatpakJob(app.id) else app.pkg

    /** What the install queue calls the job that installs or updates Flathub app [id]. */
    fun flathubJobKey(id: String) = flatpakJob(id)

    /** Flathub's setup job, while it's waiting or running. */
    fun flathubSetupJob(jobs: List<QueueJob>) = jobs.lastOrNull { FLATHUB_SETUP in it.packages }

    /** Whether Flathub is set up in the active container (flatpak and its remote); also updates [flathubReady]. */
    private suspend fun checkFlathub(store: ConfigStore?): Boolean {
        val ready = store != null && Flatpak.isSetUp(runCatching { store.read(Flatpak.REPO_CONFIG) }.getOrNull())
        _flathubReady.value = ready
        return ready
    }

    /**
     * Sets Flathub up in the active container, once: flatpak, the Flathub remote and the GUI
     * helpers, in the install queue. Then its catalog loads. False when no container is ready.
     */
    fun setupFlathub(): Boolean {
        val backend = backend() ?: return false
        if (blocker(_status.value, _mode.value) != null) return false
        val store = configStore(_status.value, _mode.value)
        container.queue.enqueue(
            "Flathub", listOf(FLATHUB_SETUP), QueueAction.INSTALL, null, backend,
            script = Flatpak.setupScript(GUI_HELPER_PACKAGES),
        ) {
            if (checkFlathub(store)) container.flathub.load()
            container.registry.refreshInstalled(store)
        }
        return true
    }

    /** [app]'s screenshots, downloaded; empty when there are none. */
    suspend fun storeScreenshots(app: StoreApp): List<File> = container.screenshots.forApp(app)

    val queue: StateFlow<List<QueueJob>> = container.queue.jobs
    val showAppRequests = container.showAppRequests
    val launchRequests = container.launchRequests

    /**
     * Queues a store app's install; it runs in the background after any before it, and its
     * launcher entry is added when apt succeeds. False when no container is ready.
     */
    fun storeInstall(app: StoreApp): Boolean {
        val backend = backend() ?: return false
        if (blocker(_status.value, _mode.value) != null) return false
        val store = configStore(_status.value, _mode.value)
        if (app.source == StoreSource.FLATHUB) {
            if (!Flatpak.validId(app.id) || store == null) return false
            container.queue.enqueue(
                app.name, listOf(flatpakJob(app.id)), QueueAction.INSTALL, container.flathub.iconFile(app)?.path, backend,
                script = flathubInstallScript(app.id), flatpakApp = app.id,
            ) { container.registry.registerFlatpak(app, store, container.flathub.icon(app)) }
            return true
        }
        // The helpers are a nicety: one the system lacks mustn't stop the app's own install.
        container.queue.enqueue(
            app.name, listOf(app.pkg) + GUI_HELPER_PACKAGES, QueueAction.INSTALL,
            container.catalog.iconFile(app)?.path, backend, optional = GUI_HELPER_PACKAGES.toSet(), fallback = debianFallback(),
        ) { store?.let { container.registry.register(app, it) } }
        return true
    }

    fun storeUninstall(app: StoreApp): Boolean {
        val backend = backend() ?: return false
        val store = configStore(_status.value, _mode.value)
        if (app.source == StoreSource.FLATHUB) {
            if (!Flatpak.validId(app.id)) return false
            container.queue.enqueue(
                app.name, listOf(flatpakJob(app.id)), QueueAction.REMOVE, container.flathub.iconFile(app)?.path, backend,
                script = Flatpak.uninstallScript(app.id, _flathubFsync.value),
            ) { container.registry.unregister(StoreRegistry.idFor(app), store) }
            return true
        }
        container.queue.enqueue(app.name, listOf(app.pkg), QueueAction.REMOVE, container.catalog.iconFile(app)?.path, backend) {
            container.registry.unregister(app, store)
        }
        return true
    }

    /**
     * Queues removing a launcher app's packages. Store apps also leave the launcher; bundled
     * ones stay, offering Install again. False when there's nothing to remove.
     */
    fun uninstall(app: PermissionManifest): Boolean {
        app.flatpak?.let { ref ->
            val backend = backend() ?: return false
            val store = configStore(_status.value, _mode.value)
            if (!Flatpak.validId(ref.app)) return false
            container.queue.enqueue(
                app.name, listOf(flatpakJob(ref.app)), QueueAction.REMOVE, app.iconFile, backend,
                script = Flatpak.uninstallScript(ref.app, _flathubFsync.value),
            ) { container.registry.unregister(app.id, store) }
            return true
        }
        com.daryan.tessera.container.Tarballs.dirOf(app)?.let { dir ->
            val backend = backend() ?: return false
            val store = configStore(_status.value, _mode.value)
            val slug = dir.substringAfterLast('/')
            container.queue.enqueue(
                app.name, listOf(tarballJob(slug)), QueueAction.REMOVE, app.iconFile, backend,
                script = com.daryan.tessera.container.Tarballs.removeScript(slug),
            ) { container.registry.unregister(app.id, store) }
            return true
        }
        com.daryan.tessera.container.AppImages.dirOf(app)?.let { dir ->
            val backend = backend() ?: return false
            val store = configStore(_status.value, _mode.value)
            val slug = dir.substringAfterLast('/')
            container.queue.enqueue(
                app.name, listOf(appImageJob(slug)), QueueAction.REMOVE, app.iconFile, backend,
                script = com.daryan.tessera.container.AppImages.removeScript(slug),
            ) { container.registry.unregister(app.id, store) }
            return true
        }
        if (app.packages.isEmpty()) return false
        val backend = backend() ?: return false
        val store = configStore(_status.value, _mode.value)
        val fromStore = container.registry.isStoreApp(app.id)
        container.queue.enqueue(app.name, app.packages, QueueAction.REMOVE, app.iconFile, backend) {
            if (fromStore) container.registry.unregister(app.id, store) else container.registry.refreshInstalled(store)
            scanSystemApps(force = true)
        }
        return true
    }

    /**
     * Uninstalls an app found in the container's menus: its package is looked up from dpkg's
     * file lists first. False when there's no container or no owning package.
     */
    suspend fun uninstallSystemApp(app: PermissionManifest): Boolean {
        val su = _status.value?.su
        val dsRoot = _status.value?.let(::droidspacesRoot)
        val pkg = (
            when {
                _mode.value == BackendMode.CHROOT && su != null -> container.systemApps.packageOfAsRoot(app, su, paths.chrootRootfs.path)
                _mode.value == BackendMode.DROIDSPACES -> if (su != null && dsRoot != null) container.systemApps.packageOfAsRoot(app, su, dsRoot) else null
                else -> container.systemApps.packageOf(app, paths.prootRootfs)
            }
        ) ?: return false
        return uninstall(app.copy(packages = listOf(pkg)))
    }

    private val _appUpdates = MutableStateFlow(
        AppUpdates(
            flathub = prefs.getString(KEY_UPDATES, null)?.split('\n')?.filter(Flatpak::validId).orEmpty(),
            checkedAt = prefs.getLong(KEY_UPDATES_AT, 0L),
        ),
    )
    /** What Flathub has newer builds of, as last checked (#52). */
    val appUpdates: StateFlow<AppUpdates> = _appUpdates

    /**
     * Whether Flathub is set up, looked at again where the Store may not have been opened: the
     * Installs page, and a Flathub app's sheet, which then [thenUpdates] asks for newer versions.
     */
    fun checkFlathubSetup(thenUpdates: Boolean = false) {
        val store = configStore(_status.value, _mode.value) ?: return
        viewModelScope.launch { if (checkFlathub(store) && thenUpdates) checkUpdates(force = true) }
    }

    /**
     * Asks Flathub which installed apps it has newer builds of, out of sight; unless [force],
     * only when the last answer is older than [UPDATES_MAX_AGE_MS]. Waits for installs to finish.
     */
    fun checkUpdates(force: Boolean = false) {
        val now = System.currentTimeMillis()
        val current = _appUpdates.value
        if (current.checking || (!force && now - current.checkedAt < UPDATES_MAX_AGE_MS)) return
        if (_flathubReady.value != true || blocker(_status.value, _mode.value) != null) return
        val backend = backend() ?: return
        _appUpdates.value = current.copy(checking = true)
        viewModelScope.launch {
            val out = container.queue.capture(backend, Flatpak.UPDATES_SCRIPT)
            if (out == null) {
                _appUpdates.value = _appUpdates.value.copy(checking = false, failed = true)
                return@launch
            }
            val ids = Flatpak.parseUpdates(out)
            _appUpdates.value = AppUpdates(ids, now)
            prefs.edit().putString(KEY_UPDATES, ids.joinToString("\n")).putLong(KEY_UPDATES_AT, now).apply()
        }
    }

    /** Queues updating every Flathub app and runtime; afterwards, checks again. */
    fun updateFlathubApps(): Boolean {
        val backend = backend() ?: return false
        if (blocker(_status.value, _mode.value) != null) return false
        val store = configStore(_status.value, _mode.value)
        container.queue.enqueue(
            AppStrings.get(R.string.vm_job_flathub_updates), listOf(FLATHUB_UPDATE), QueueAction.INSTALL, null, backend,
            script = Flatpak.updateScript(_flathubFsync.value, bwrapStandIn),
            flatpakApp = com.daryan.tessera.store.FlatpakProgress.EVERYTHING,
        ) {
            _appUpdates.value = AppUpdates(emptyList(), System.currentTimeMillis())
            prefs.edit().remove(KEY_UPDATES).putLong(KEY_UPDATES_AT, System.currentTimeMillis()).apply()
            container.registry.refreshInstalled(store)
        }
        return true
    }

    /** Queues updating one Flathub [app], from its sheet; afterwards it's off the list of updates. */
    fun updateFlathubApp(app: PermissionManifest): Boolean {
        val id = app.flatpak?.app?.takeIf(Flatpak::validId) ?: return false
        val backend = backend() ?: return false
        if (blocker(_status.value, _mode.value) != null) return false
        val store = configStore(_status.value, _mode.value)
        container.queue.enqueue(
            AppStrings.get(R.string.vm_job_app_update, app.name), listOf(flatpakJob(id)), QueueAction.INSTALL, app.iconFile, backend,
            script = Flatpak.updateScript(_flathubFsync.value, bwrapStandIn, id), flatpakApp = id,
        ) {
            val left = _appUpdates.value.flathub - id
            _appUpdates.value = _appUpdates.value.copy(flathub = left)
            prefs.edit().putString(KEY_UPDATES, left.joinToString("\n")).apply()
            container.registry.refreshInstalled(store)
        }
        return true
    }

    /** Queues upgrading the Linux system's own packages (Debian's apt), Tessera's helpers with them. */
    fun upgradeLinux(): Boolean {
        val backend = backend() ?: return false
        if (blocker(_status.value, _mode.value) != null) return false
        container.queue.enqueue(
            AppStrings.get(R.string.vm_job_linux_updates), listOf(LINUX_UPGRADE), QueueAction.INSTALL, null, backend,
            // A changed config file keeps the user's copy, as nobody is there to answer dpkg.
            script = "export DEBIAN_FRONTEND=noninteractive; apt-get update && " +
                "apt-get -y -o Dpkg::Options::=--force-confdef -o Dpkg::Options::=--force-confold upgrade",
        ) {}
        return true
    }

    fun cancelJob(id: Int) = container.queue.cancel(id)

    fun clearFinishedJobs() = container.queue.clearFinished()

    fun retryJob(id: Int) = container.queue.retry(id)

    /** Queues the packages behind a launcher app that isn't installed yet. */
    fun install(app: PermissionManifest): Boolean {
        val backend = backend() ?: return false
        val store = configStore(_status.value, _mode.value)
        app.flatpak?.let { ref ->
            if (!Flatpak.validId(ref.app) || store == null) return false
            container.queue.enqueue(
                app.name, listOf(flatpakJob(ref.app)), QueueAction.INSTALL, app.iconFile, backend,
                script = flathubInstallScript(ref.app), flatpakApp = ref.app,
            ) { container.registry.reresolveFlatpak(app, store) }
            return true
        }
        val helpers = if (app.gui) GUI_HELPER_PACKAGES.filterNot { it in app.packages } else emptyList()
        container.queue.enqueue(app.name, app.packages + helpers, QueueAction.INSTALL, app.iconFile, backend, optional = helpers.toSet(), fallback = debianFallback()) {
            container.registry.refreshInstalled(store)
        }
        return true
    }

    /** The Files tab; it lives here so its folder, clipboard and running copies survive the screen. */
    val files = FileBrowser(app, viewModelScope, paths)

    /** Where the Files tab runs for [mode], or why it can't. */
    fun filesEngine(status: HostStatus?, mode: BackendMode): FilesEngine {
        val problem = blocker(status, mode)
        return FilesEngine(mode.name, if (problem == null) backend(mode) else null, problem)
    }

    /**
     * Opens a terminal in [dir]: the Terminal app's, or the root shell's when [root]. A folder
     * of the phone's storage is shared with it for the occasion.
     */
    fun terminalIn(dir: String, root: Boolean, onLaunched: (RunningSession) -> Unit) {
        val base = apps.value.firstOrNull { it.id == if (root) "root-shell" else "bash" } ?: return
        val grants = if (GuestFiles.onAndroid(dir)) base.permissions.filesystem + FsGrant(dir) else base.permissions.filesystem
        val app = base.copy(
            exec = listOf("/bin/bash", "-c", "cd \"\$1\" && exec /bin/bash -l", "bash", dir),
            permissions = base.permissions.copy(filesystem = grants),
        )
        launch(app, onLaunched)
    }

    /** The launcher's entry for a Linux app that opens files, so it runs with its own permissions. */
    fun linuxAppFor(desktopFile: String, entry: com.daryan.tessera.store.DesktopEntry): PermissionManifest? {
        val id = com.daryan.tessera.store.SystemApps.manifestFor(desktopFile, entry, null).id
        val program = entry.exec.firstOrNull()?.substringAfterLast('/')
        return apps.value.firstOrNull { it.id == id }
            ?: apps.value.firstOrNull { program != null && !com.daryan.tessera.Shortcut.isShortcut(it) && it.exec.firstOrNull()?.substringAfterLast('/') == program }
    }

    /** Starts [opener] on [path]; a folder of the phone's storage is shared with it for the occasion. */
    /** The app a Linux handler is: its launcher entry when it has one. */
    fun appFor(opener: com.daryan.tessera.ui.LinuxOpener): PermissionManifest =
        opener.app ?: com.daryan.tessera.store.SystemApps.manifestFor(opener.desktopFile, opener.entry, null)

    /** A running session of [app], which a second copy of it might not start beside. */
    fun runningCopy(app: PermissionManifest): RunningSession? =
        sessions.sessions.value.firstOrNull { it.running && sameApp(it.app, app) }

    /** What a [kind] widget can start, of what's installed. */
    fun widgetTargets(kind: WidgetKind): List<PermissionManifest> =
        widgetTargets(kind, apps.value) { installed(it, _status.value, _mode.value) }

    /** Every app "All apps" offers: what's installed, by name. */
    fun openableApps(): List<PermissionManifest> =
        openableApps(apps.value) { installed(it, _status.value, _mode.value) }

    /** Starts [base] with [args]: files, or an address, which needs no folder shared. */
    fun openInLinux(base: PermissionManifest, args: List<String>, onLaunched: (RunningSession) -> Unit) {
        val dirs = args.filter { it.startsWith("/") }.map { it.substringBeforeLast('/').ifEmpty { "/" } }.distinct()
        val grants = base.permissions.filesystem + dirs.filter { dir ->
            GuestFiles.onAndroid(dir) && base.permissions.filesystem.none { it.mountAt == dir }
        }.map { FsGrant(it) }
        launch(base.copy(exec = base.exec + args, permissions = base.permissions.copy(filesystem = grants)), onLaunched)
    }

    val sharedRequests = container.sharedRequests
    val storeRequests = container.storeRequests

    /**
     * Gets what another app shared ready to open: its files copied into Linux, and the Linux apps
     * that can take it. Throws, with a message for the user, when Linux can't take it.
     */
    suspend fun prepareShared(shared: com.daryan.tessera.files.SharedIn): com.daryan.tessera.ui.SharedReady {
        blocker(_status.value, _mode.value)?.let { throw java.io.IOException(it) }
        val paths = files.bringIn(shared)
        val first = (shared as? com.daryan.tessera.files.SharedIn.Files)?.uris?.first()
        val hint = when (shared) {
            is com.daryan.tessera.files.SharedIn.Link -> "x-scheme-handler/${shared.url.substringBefore(':').lowercase()}"
            is com.daryan.tessera.files.SharedIn.Text -> "text/plain"
            is com.daryan.tessera.files.SharedIn.Files -> first?.let(files::sharedType)
        }
        val openers = files.linuxHandlers(paths.firstOrNull().orEmpty(), hint).map { (file, entry) ->
            com.daryan.tessera.ui.LinuxOpener(file, entry, linuxAppFor(file, entry))
        }
        return when (shared) {
            is com.daryan.tessera.files.SharedIn.Link -> com.daryan.tessera.ui.SharedReady(shared.url, listOf(shared.url), openers, saved = false)
            else -> com.daryan.tessera.ui.SharedReady(
                if (paths.size == 1) paths[0].substringAfterLast('/')
                else AppStrings.plural(R.plurals.vm_files_count, paths.size, paths.size),
                paths, openers, saved = true,
            )
        }
    }

    /** Queues installing a .deb from the Files tab, with whatever it depends on. */
    fun installDeb(entry: com.daryan.tessera.files.FileEntry, info: com.daryan.tessera.files.DebInfo) {
        viewModelScope.launch {
            val backend = backend()
            val problem = blocker(_status.value, _mode.value)
            if (backend == null || problem != null) {
                failed(problem ?: AppStrings.get(R.string.vm_err_linux_not_ready))
                return@launch
            }
            val staged = runCatching { files.stageDeb(entry, info) }.getOrElse {
                failed(it.message ?: AppStrings.get(R.string.vm_err_file_not_ready, entry.name))
                return@launch
            }
            val store = configStore(_status.value, _mode.value)
            container.queue.enqueue(info.pkg, listOf(staged), QueueAction.INSTALL, null, backend) {
                files.removeStaged(staged)
                container.registry.refreshInstalled(store)
                scanSystemApps(force = true)
            }
            _messages.send(AppStrings.get(R.string.vm_msg_installing, info.pkg))
        }
    }

    /** install.sh, which unpacks an AppImage in the install queue. */
    private val tarballInstaller by lazy { getApplication<Application>().assets.open("tarball/install.sh").reader().use { it.readText() } }
    private val appImageInstaller by lazy { getApplication<Application>().assets.open("appimage/install.sh").reader().use { it.readText() } }

    /**
     * Queues installing the app in a .flatpak file from the Files tab (#24): flatpak installs it
     * with its runtime from Flathub, then it gets a launcher entry like a Flathub app.
     */
    fun installFlatpakBundle(entry: com.daryan.tessera.files.FileEntry, info: com.daryan.tessera.files.FlatpakBundleInfo) {
        viewModelScope.launch {
            val backend = backend()
            val problem = blocker(_status.value, _mode.value)
            val store = configStore(_status.value, _mode.value)
            if (backend == null || problem != null || store == null) {
                failed(problem ?: AppStrings.get(R.string.vm_err_linux_not_ready))
                return@launch
            }
            if (!checkFlathub(store)) {
                failed(AppStrings.get(R.string.vm_err_flathub_first))
                return@launch
            }
            val staged = runCatching { files.stage(entry, "${info.id}.flatpak") }.getOrElse {
                failed(it.message ?: AppStrings.get(R.string.vm_err_file_not_ready, entry.name))
                return@launch
            }
            container.queue.enqueue(
                info.id.substringAfterLast('.'), listOf(flatpakJob(info.id)), QueueAction.INSTALL, null, backend,
                script = Flatpak.bundleInstallScript(staged, info.id, _flathubFsync.value, bwrapStandIn), flatpakApp = info.id,
            ) {
                val desktop = files.readSmall(Flatpak.desktopFile(info.id))
                val icon = files.firstPng(Flatpak.iconCandidates(info.id))
                if (!container.registry.registerFlatpakBundle(info.id, store, desktop, icon)) {
                    failed(AppStrings.get(R.string.vm_err_flatpak_launcher, info.id))
                }
            }
            _messages.send(AppStrings.get(R.string.vm_msg_installing, info.id))
        }
    }

    /**
     * Queues adding an AppImage from the Files tab to the launcher (#9): unpacked once into
     * Linux, then an app like any other, with its own icon and permissions.
     */
    fun installAppImage(entry: com.daryan.tessera.files.FileEntry) {
        viewModelScope.launch {
            val backend = backend()
            val problem = blocker(_status.value, _mode.value)
            val store = configStore(_status.value, _mode.value)
            if (backend == null || problem != null || store == null) {
                failed(problem ?: AppStrings.get(R.string.vm_err_linux_not_ready))
                return@launch
            }
            val images = com.daryan.tessera.container.AppImages
            val slug = images.slug(entry.name)
            val title = images.title(entry.name)
            val staged = runCatching { files.stage(entry, "$slug.AppImage") }.getOrElse {
                failed(it.message ?: AppStrings.get(R.string.vm_err_file_not_ready, entry.name))
                return@launch
            }
            container.queue.enqueue(
                title, listOf(appImageJob(slug)), QueueAction.INSTALL, null, backend,
                script = images.installScript(appImageInstaller, staged, slug),
            ) {
                val app = container.registry.registerAppImage(slug, title, store)
                _reopen.send(app)
            }
            _messages.send(AppStrings.get(R.string.vm_msg_adding, title))
        }
    }

    /** Unpacks an app that comes as a tar archive into Linux and adds it to the launcher (#73). */
    fun installTarball(entry: com.daryan.tessera.files.FileEntry) {
        viewModelScope.launch {
            val backend = backend()
            val problem = blocker(_status.value, _mode.value)
            val store = configStore(_status.value, _mode.value)
            if (backend == null || problem != null || store == null) {
                failed(problem ?: AppStrings.get(R.string.vm_err_linux_not_ready))
                return@launch
            }
            val tarballs = com.daryan.tessera.container.Tarballs
            val slug = tarballs.slug(entry.name)
            val title = tarballs.title(entry.name)
            val staged = runCatching { files.stage(entry, "$slug-archive") }.getOrElse {
                failed(it.message ?: AppStrings.get(R.string.vm_err_file_not_ready, entry.name))
                return@launch
            }
            container.queue.enqueue(
                title, listOf(tarballJob(slug)), QueueAction.INSTALL, null, backend,
                script = tarballs.installScript(tarballInstaller, staged, slug),
            ) {
                val app = container.registry.registerTarball(slug, title, store)
                if (app != null) _reopen.send(app) else failed(AppStrings.get(R.string.vm_err_tarball_no_program, title))
            }
            _messages.send(AppStrings.get(R.string.vm_msg_adding, title))
        }
    }

    /**
     * [app] with the drives plugged in right now shared at /media/user/<name>, when it may see
     * drives; Android has already mounted them, so they're folders like any other.
     */
    private fun withDrives(app: PermissionManifest): PermissionManifest {
        if (!app.permissions.drives) return app
        files.refreshVolumes()
        val taken = mutableSetOf<String>()
        val grants = files.storage.filterNot { it.primary }.map { v ->
            var name = v.title.replace('/', '_').filterNot { it.isISOControl() }.trim().ifEmpty { v.path.substringAfterLast('/') }
            if (!taken.add(name)) name = "$name (${v.path.substringAfterLast('/')})".also { taken += it }
            FsGrant(v.path, "$DRIVES/$name", readOnly = v.readOnly)
        }
        val keep = app.permissions.filesystem.filterNot { it.mountAt.startsWith("$DRIVES/") }
        return app.copy(permissions = app.permissions.copy(filesystem = keep + grants))
    }

    /**
     * PRoot's take on all USB devices: those plugged in now, opened through the bridge like any
     * listed device. Chroot shares the whole folder instead (enter.sh).
     */
    private fun withPluggedInUsb(app: PermissionManifest): PermissionManifest {
        if (!app.permissions.usb) return app
        val usb = getApplication<Application>().getSystemService(android.hardware.usb.UsbManager::class.java)
        val plugged = usb?.deviceList?.values?.map { it.deviceName }.orEmpty().filter { it.startsWith(UsbBridge.USB_PATH) }
        return app.copy(permissions = app.permissions.copy(devices = (app.permissions.devices + plugged).distinct()))
    }

    /**
     * Turns on adb to this phone for [app] ([PhoneAdb]); where it listens, or null, said why,
     * when it can't be. The app opens either way.
     */
    private suspend fun phoneAdb(app: PermissionManifest, backend: ContainerBackend): String? {
        val su = _status.value?.su
        val problem = when {
            su == null -> AppStrings.get(R.string.vm_adb_needs_root)
            backend is DroidspacesBackend -> AppStrings.get(R.string.vm_adb_ds_unavailable)
            // A chroot app without network has a network of its own, and the phone isn't in it.
            backend is ChrootBackend && !app.permissions.network -> AppStrings.get(R.string.vm_adb_needs_network)
            else -> null
        }
        if (problem != null || su == null) {
            failed(AppStrings.get(R.string.vm_err_adb_control, app.name, problem ?: AppStrings.get(R.string.vm_adb_needs_root)))
            return null
        }
        val chroot = backend is ChrootBackend
        val result = withContext(Dispatchers.IO) {
            PhoneAdb.enable(su, if (chroot) paths.chrootRootfs else paths.prootRootfs, asRoot = chroot)
        }
        return when (result) {
            is PhoneAdb.Result.Ready -> result.address
            is PhoneAdb.Result.Failed -> null.also { failed(AppStrings.get(R.string.vm_err_adb_control, app.name, result.reason)) }
        }
    }

    /** Queues adb and fastboot when the container lacks them; apps that use them call this. */
    private suspend fun addAdbPackages() {
        val store = configStore(_status.value, _mode.value) ?: return
        val backend = backend() ?: return
        if (container.registry.installed.value == null) container.registry.refreshInstalled(store)
        val installed = container.registry.installed.value ?: return
        val missing = PhoneAdb.PACKAGES.filterNot { it in installed }
        if (missing.isEmpty() || container.queue.jobs.value.any { it.active && it.packages == missing }) return
        container.queue.enqueue(AppStrings.get(R.string.vm_job_adb), missing, QueueAction.INSTALL, null, backend, fallback = debianFallback()) {
            container.registry.refreshInstalled(store)
        }
        _messages.send(AppStrings.get(R.string.vm_msg_installing_adb))
    }

    fun launch(app: PermissionManifest, onLaunched: (RunningSession) -> Unit) {
        val requested = app
        viewModelScope.launch {
            val backend = backend()
            val problem = blocker(_status.value, _mode.value)
            if (backend == null || problem != null) {
                failed(problem ?: AppStrings.get(R.string.vm_err_backend_unavailable))
                return@launch
            }
            val app = withDrives(requested).let { if (backend is ProotBackend) withPluggedInUsb(it) else it }
            // PRoot apps reach their USB devices through the bridge: open them first (this may
            // ask the user for each device's permission).
            val usb = if (backend is ProotBackend && app.permissions.devices.any { it.startsWith(UsbBridge.USB_PATH) }) {
                UsbBridge.open(getApplication(), app.permissions.devices).also { opened ->
                    if (opened.missing.isNotEmpty()) {
                        failed(AppStrings.get(R.string.vm_err_usb_open, app.name, opened.missing.joinToString()))
                    }
                }
            } else null
            if (backend is DroidspacesBackend) {
                val missing = backend.unreachableGrants(app)
                if (missing.isNotEmpty()) {
                    failed(AppStrings.get(R.string.vm_err_ds_grant, app.name, missing.joinToString { it.mountAt }))
                }
            }
            if (app.permissions.adb || app.permissions.usb) addAdbPackages()
            val adb = if (app.permissions.adb) phoneAdb(app, backend) else null
            // Main thread: TerminalSession binds to the caller's Looper. Spawning is a quick fork.
            runCatching { sessions.launch(app, backend, usb, adb) }
                .onSuccess {
                    homeLayout.markUsed(app.id)
                    onLaunched(it)
                }
                .onFailure {
                    usb?.close()
                    failed(AppStrings.get(R.string.vm_err_start_app, app.name, it.message.orEmpty()))
                }
        }
    }

    /** Tells the user [message] and records it for diagnostics, so no failure shown is missing from a report. */
    private suspend fun failed(message: String) {
        withContext(Dispatchers.IO) { container.diagnostics.recordFailure("Shown to the user", message) }
        _messages.send(message)
    }

    private fun loadApps(app: Application): List<PermissionManifest> {
        val assets = app.assets
        return assets.list("apps").orEmpty().filter { it.endsWith(".json") }.mapNotNull { file ->
            val manifest = runCatching {
                PermissionManifest.parse(assets.open("apps/$file").reader().use { it.readText() })
            }.onFailure { Log.w(TAG, "skipping apps/$file", it) }.getOrNull()
            val errors = manifest?.validate().orEmpty()
            if (errors.isNotEmpty()) Log.w(TAG, "skipping apps/$file: $errors")
            manifest?.takeIf { errors.isEmpty() }?.let(::localizedBundledApp)
        }.sortedBy { it.name.lowercase() }
    }

    /** A bundled app's name, description and category in the user's language, when it has them. */
    private fun localizedBundledApp(app: PermissionManifest): PermissionManifest {
        val ids = when (app.id) {
            "bash" -> Triple(R.string.assetapp_bash_name, R.string.assetapp_bash_description, R.string.assetapp_bash_category)
            "desktop" -> Triple(R.string.assetapp_desktop_name, R.string.assetapp_desktop_description, R.string.assetapp_desktop_category)
            "firefox", "firefox-esr" -> Triple(R.string.assetapp_firefox_name, R.string.assetapp_firefox_description, R.string.assetapp_firefox_category)
            "gimp" -> Triple(R.string.assetapp_gimp_name, R.string.assetapp_gimp_description, R.string.assetapp_gimp_category)
            "htop" -> Triple(R.string.assetapp_htop_name, R.string.assetapp_htop_description, R.string.assetapp_htop_category)
            "python" -> Triple(R.string.assetapp_python_name, R.string.assetapp_python_description, R.string.assetapp_python_category)
            "root-shell" -> Triple(R.string.assetapp_root_shell_name, R.string.assetapp_root_shell_description, R.string.assetapp_root_shell_category)
            "xterm" -> Triple(R.string.assetapp_xterm_name, R.string.assetapp_xterm_description, R.string.assetapp_xterm_category)
            else -> return app
        }
        return app.copy(
            name = AppStrings.get(ids.first).ifEmpty { app.name },
            description = AppStrings.get(ids.second).ifEmpty { app.description },
            category = AppStrings.get(ids.third).ifEmpty { app.category },
        )
    }

    private companion object {
        const val TAG = "Launcher"
        const val KEY_MODE = "backend_mode"
        const val KEY_DS_CONTAINER = "droidspaces_container"
        const val KEY_ROOT_GRANTED = "root_granted"
        const val KEY_STORE_SOURCE = "store_source"
        const val KEY_FLATHUB_FSYNC = "flathub_fsync"
        /** What stands for Flathub's setup and its apps in the install queue's package lists. */
        const val FLATHUB_SETUP = "flathub-setup"
        private const val KEY_UPDATES = "flathub_updates"
        private const val KEY_UPDATES_AT = "flathub_updates_at"
        /** How long an update check's answer stands before the Installs page asks again. */
        private const val UPDATES_MAX_AGE_MS = 12L * 3600 * 1000
        fun flatpakJob(id: String) = "flathub:$id"
        fun appImageJob(slug: String) = "appimage:$slug"
        fun tarballJob(slug: String) = "tarball:$slug"
    }
}
