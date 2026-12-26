@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.daryan.tessera.BackendMode
import com.daryan.tessera.LauncherViewModel
import com.daryan.tessera.R
import com.daryan.tessera.TerminalActivity
import com.daryan.tessera.container.ConfigFile
import com.daryan.tessera.store.CatalogState
import com.daryan.tessera.store.StoreApp
import com.daryan.tessera.store.StoreSource
import com.daryan.tessera.container.PermissionManifest
import com.daryan.tessera.Shortcut
import com.daryan.tessera.store.SystemApps
import kotlinx.coroutines.launch

/** What's waiting on the user: [app] should open [args], and session [sessionId] already runs it. */
private class AlreadyOpen(val app: PermissionManifest, val args: List<String>, val sessionId: String)

enum class Destination(@StringRes val labelRes: Int, @StringRes val titleRes: Int, val icon: ImageVector) {
    Apps(R.string.launcher_dest_apps, R.string.launcher_dest_linux, LauncherIcons.Apps),
    Files(R.string.launcher_dest_files, R.string.launcher_dest_files, LauncherIcons.Folder),
    Store(R.string.launcher_dest_store, R.string.launcher_dest_store, LauncherIcons.Store),
    Sessions(R.string.launcher_dest_sessions, R.string.launcher_dest_sessions, LauncherIcons.Terminal),
    Setup(R.string.launcher_dest_setup, R.string.launcher_dest_setup, Icons.Rounded.Settings),
}

val Destination.label: String
    @Composable get() = stringResource(labelRes)

val Destination.title: String
    @Composable get() = stringResource(titleRes)

@Composable
fun LauncherApp(vm: LauncherViewModel = viewModel()) {
    val introSeen by vm.introSeen.collectAsStateWithLifecycle()
    // Before anything else on a first run: the launcher behind it has nothing in it yet.
    if (!introSeen) {
        IntroScreen(onDone = { vm.setIntroSeen(true) })
        return
    }
    val status by vm.status.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val customTabs by vm.tabStore.tabs.collectAsStateWithLifecycle()
    val sessions by vm.sessions.sessions.collectAsStateWithLifecycle()
    val install by vm.installState.collectAsStateWithLifecycle()
    val removingLinux by vm.removingLinux.collectAsStateWithLifecycle()
    val containerBusy by vm.containerBusy.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    // Apps installed from a terminal while the launcher was away show up when it's back.
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        vm.scanSystemApps()
        // At most once a day, however often the launcher comes back.
        vm.updates.check()
    }
    val context = LocalContext.current
    val updates by vm.updates.state.collectAsStateWithLifecycle()
    /** The update notice, put off until the launcher is opened again. */
    var updateLater by remember { mutableStateOf(false) }
    val openLink: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val pinned by vm.tabStore.pinned.collectAsStateWithLifecycle()
    val permissionOverrides by vm.permissionOverrides.collectAsStateWithLifecycle()
    val gpuEnabled by vm.gpuEnabled.collectAsStateWithLifecycle()
    val appearance by vm.appearance.collectAsStateWithLifecycle()
    val diagnosticsEnabled by vm.diagnosticsEnabled.collectAsStateWithLifecycle()
    val gpuApps by vm.gpuApps.collectAsStateWithLifecycle()
    // Phones that have the GPU driver (see LauncherViewModel.gpuFor).
    val gpuGraphics = remember { vm.gpuAvailable() }
    val favorites by vm.tabStore.favorites.collectAsStateWithLifecycle()
    val homeLayout by vm.homeLayout.layout.collectAsStateWithLifecycle()
    val tabs = remember(apps, customTabs, pinned, favorites, homeLayout) { vm.tabs(apps, customTabs, pinned, favorites, homeLayout) }
    // Customizing the home screen: dragging icons, its settings, and one app's icon color.
    var editingHome by remember { mutableStateOf(false) }
    var homeSettings by remember { mutableStateOf(false) }
    var iconColorApp by remember { mutableStateOf<PermissionManifest?>(null) }
    var addingWidget by remember { mutableStateOf(false) }

    var destination by rememberSaveable { mutableStateOf(Destination.Apps) }
    var openApp by remember { mutableStateOf<PermissionManifest?>(null) }
    var addingTab by remember { mutableStateOf(false) }
    var removingTab by remember { mutableStateOf<String?>(null) }

    var openConfig by remember { mutableStateOf<ConfigFile?>(null) }
    var openStoreApp by remember { mutableStateOf<StoreApp?>(null) }
    var showQueue by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var logSession by remember { mutableStateOf<String?>(null) }
    /** The Sessions title bar's Logs, opened on the newest session. */
    var showLogs by remember { mutableStateOf(false) }
    var uninstallApp by remember { mutableStateOf<PermissionManifest?>(null) }
    var editingShortcut by remember { mutableStateOf<Shortcut?>(null) }
    var graphicsApp by remember { mutableStateOf<PermissionManifest?>(null) }
    var execApp by remember { mutableStateOf<PermissionManifest?>(null) }
    var showTrackpad by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val filesUi = remember { FilesUi() }
    /** The Apps tab's search: a pill in its bar, opening to full-screen results. */
    val appSearch = rememberSearchBarState()
    val appQuery = rememberTextFieldState()
    val queue by vm.queue.collectAsStateWithLifecycle()
    val appUpdates by vm.appUpdates.collectAsStateWithLifecycle()
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val flathubCatalog by vm.flathubCatalog.collectAsStateWithLifecycle()
    val storeSource by vm.storeSource.collectAsStateWithLifecycle()
    val flathubReady by vm.flathubReady.collectAsStateWithLifecycle()
    val flathubInstalled by vm.flathubInstalled.collectAsStateWithLifecycle()
    val flathubFsync by vm.flathubFsync.collectAsStateWithLifecycle()
    val installedPackages by vm.installedPackages.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    // A mouse's press that moves at all is a drag, where a finger's has to travel first: the
    // menu's drag then took every click that wasn't perfectly still, anywhere in the launcher.
    // The drag is a finger's; a mouse opens the menu by its button.
    var mousePointer by remember { mutableStateOf(false) }
    var drawerBox by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var menuBox by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val launchApp: (PermissionManifest) -> Unit = { app ->
        vm.launch(app) { started ->
            openApp = null
            destination = Destination.Sessions
            if (started.terminal != null) TerminalActivity.open(context, started.session.id)
        }
    }
    // Apps granted shared-storage folders need Android's storage permission first. Launch
    // either way: if it's denied, the folder is simply empty inside the container.
    var pendingLaunch by remember { mutableStateOf<PermissionManifest?>(null) }
    val linuxThemes by vm.linuxThemes.collectAsStateWithLifecycle()
    // Any file: theme archives come as .tar.xz, .tar.gz or .zip, with types phones rarely know.
    val themePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importTheme)
    }
    // The Linux system's backup: saved and picked through Android's own file screens.
    val backupProgress by vm.backup.collectAsStateWithLifecycle()
    val backupSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gzip")) { uri ->
        uri?.let(vm::backupLinux)
    }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::restoreLinux)
    }
    val storageRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        pendingLaunch?.let(launchApp)
        pendingLaunch = null
    }
    val startApp: (PermissionManifest) -> Unit = { app ->
        val storage = app.permissions.drives ||
            app.permissions.filesystem.any { it.path.startsWith("/storage") || it.path.startsWith("/sdcard") }
        fun has(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        // Android's own permissions the app's need, asked together: storage for shared folders,
        // the microphone for apps that may record.
        val wanted = buildList {
            if (storage && !has(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
            if (app.permissions.microphone && app.permissions.audio && !has(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
        }
        if (wanted.isNotEmpty()) {
            pendingLaunch = app
            storageRequest.launch(wanted.toTypedArray())
        } else {
            launchApp(app)
        }
    }


    // An X11 window's Permissions tile asks for an app's sheet.
    val requestedApp by vm.showAppRequests.collectAsStateWithLifecycle()
    LaunchedEffect(requestedApp, apps) {
        val id = requestedApp ?: return@LaunchedEffect
        apps.firstOrNull { it.id == id }?.let { openApp = it; destination = Destination.Apps }
        vm.showAppRequests.value = null
    }

    // The store loads (or refreshes its week-old cache) when first opened.
    LaunchedEffect(destination, status) {
        if (destination == Destination.Store && status != null) vm.openStore()
    }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // Once what an app was missing is installed: open it again from here.
    LaunchedEffect(Unit) {
        vm.reopen.collect { app ->
            val r = snackbar.showSnackbar(
                context.getString(R.string.launcher_reopen_ready, app.name),
                actionLabel = context.getString(R.string.action_open),
                duration = SnackbarDuration.Long,
            )
            if (r == SnackbarResult.ActionPerformed) startApp(app)
        }
    }
    val missingPrompt by vm.missingPrompt.collectAsStateWithLifecycle()
    // The Files tab follows the engine: PRoot's system or chroot's, once it's usable.
    LaunchedEffect(status, mode) { vm.files.useEngine(vm.filesEngine(status, mode)) }
    // Search belongs to the Apps tab; leaving it closes the search.
    LaunchedEffect(destination) { if (destination != Destination.Apps) appSearch.snapTo(0f) }
    val appResults = remember(apps, appQuery.text) { searchApps(apps, appQuery.text.toString()) }
    // The task manager samples only while Sessions is on screen. It reads as root wherever root
    // has been granted, to see what runs as root (chroot apps, and Tessera's own root helpers,
    // which outlive a switch to PRoot mode).
    val monitorSu = if (mode != BackendMode.PROOT || vm.rootGranted) status?.su else null
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val processes by androidx.compose.runtime.produceState<List<com.daryan.tessera.container.GuestProcess>?>(null, destination, monitorSu, lifecycle) {
        value = null
        if (destination != Destination.Sessions) return@produceState
        // Only while it's on screen: a launcher left in the background kept sampling, as root.
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            com.daryan.tessera.container.ProcessMonitor(monitorSu).watch().collect { value = it }
        }
    }
    val messageScope = rememberCoroutineScope()
    val filesMessage: (String) -> Unit = { m -> messageScope.launch { snackbar.showSnackbar(m) } }
    val terminalHere: (String) -> Unit = { dir ->
        vm.terminalIn(dir, vm.files.root) { started ->
            if (started.terminal != null) TerminalActivity.open(context, started.session.id)
        }
    }

    // A Flathub link or .flatpakref (#68): to Flathub in the Store, then the app's sheet once
    // the catalog is in (after Flathub is set up, if it isn't yet).
    val storeRequest by vm.storeRequests.collectAsStateWithLifecycle()
    LaunchedEffect(storeRequest, status) {
        val id = storeRequest ?: return@LaunchedEffect
        if (status == null) return@LaunchedEffect
        if (id.isEmpty()) {
            vm.storeRequests.value = null
            snackbar.showSnackbar(context.getString(R.string.launcher_not_flathub_app))
            return@LaunchedEffect
        }
        openApp = null
        showQueue = false
        showSettings = false
        destination = Destination.Store
        if (storeSource != StoreSource.FLATHUB) vm.setStoreSource(StoreSource.FLATHUB)
    }
    LaunchedEffect(storeRequest, flathubCatalog, destination) {
        val id = storeRequest?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
        val ready = flathubCatalog as? CatalogState.Ready ?: return@LaunchedEffect
        if (destination != Destination.Store) return@LaunchedEffect
        vm.storeRequests.value = null
        val app = ready.apps.firstOrNull { it.id.equals(id, ignoreCase = true) }
        if (app != null) openStoreApp = app
        else snackbar.showSnackbar(context.getString(R.string.launcher_flathub_app_not_found, id))
    }

    // An app's icon on the phone's home screen asks for it to start, once Linux is checked.
    val launchRequest by vm.launchRequests.collectAsStateWithLifecycle()
    LaunchedEffect(launchRequest, apps, status) {
        val id = launchRequest ?: return@LaunchedEffect
        if (status == null || apps.isEmpty()) return@LaunchedEffect
        vm.launchRequests.value = null
        val app = apps.firstOrNull { it.id == id }
        if (app != null) startApp(app) else snackbar.showSnackbar(context.getString(R.string.launcher_app_gone))
    }

    // A screen of its own, like the trackpad a cast gets: it drives a PC, not anything in here.
    if (showTrackpad) {
        PcTrackpadScreen(su = status?.su, onClose = { showTrackpad = false })
        return
    }

    val hazeState = rememberHazeState()
    val lowPower by vm.lowPower.collectAsStateWithLifecycle()
    val androidLinks by vm.androidLinks.collectAsStateWithLifecycle()
    val glass = HazeMaterials.thin(MaterialTheme.colorScheme.surfaceContainer)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val pagerState = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme
    val blocker = vm.blocker(status, mode)
    val installMissing: (PermissionManifest, com.daryan.tessera.store.Missing) -> Unit = { app, missing ->
        val ok = vm.installMissing(app, missing)
        scope.launch { snackbar.showSnackbar(if (ok) context.getString(R.string.launcher_looking_missing, missing.label) else blocker ?: context.getString(R.string.launcher_linux_not_ready)) }
    }
    val running = sessions.count { it.exitCode == null }
    val config = LocalConfiguration.current
    val shortScreen = config.screenHeightDp < 480

    val store = vm.configStore(status, mode)
    // "Install from a file": to the Files tab's Downloads, where tapping a .deb, a .flatpak or
    // an AppImage offers to install it.
    val installFromFile: () -> Unit = {
        showQueue = false
        showSettings = false
        destination = Destination.Files
        filesUi.goTo = com.daryan.tessera.files.FileBrowser.DOWNLOADS
        scope.launch { snackbar.showSnackbar(context.getString(R.string.launcher_install_file_hint), duration = SnackbarDuration.Long) }
    }
    ModalNavigationDrawer(
        modifier = Modifier
            .onGloballyPositioned { drawerBox = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val mouse = event.changes.any { it.type == PointerType.Mouse }
                        if (mouse != mousePointer) mousePointer = mouse
                        // Without its drag the menu no longer closes for a click beside it.
                        if (mouse && drawerState.isOpen) {
                            val down = event.changes.firstOrNull { it.changedToDown() } ?: continue
                            val box = drawerBox?.takeIf { it.isAttached } ?: continue
                            val menu = menuBox?.takeIf { it.isAttached } ?: continue
                            if (!box.localBoundingBoxOf(menu).contains(down.position)) {
                                down.consume()
                                scope.launch { drawerState.close() }
                            }
                        }
                    }
                }
            },
        gesturesEnabled = !mousePointer,
        drawerState = drawerState,
        drawerContent = {
            // Every action closes the menu first, then does its thing.
            fun closing(action: () -> Unit): () -> Unit = { scope.launch { drawerState.close() }; action() }
            fun launchById(id: String) {
                val app = apps.firstOrNull { it.id == id }
                if (app != null) startApp(app) else scope.launch { snackbar.showSnackbar(context.getString(R.string.launcher_app_not_installed)) }
            }
            Box(Modifier.onGloballyPositioned { menuBox = it }) {
                SideMenu(
                    status = MenuStatus(
                        mode = mode,
                        blocker = blocker.takeIf { status != null },
                        running = running,
                        activeInstalls = queue.count { it.active },
                        update = updates.available?.version,
                    ),
                    actions = MenuActions(
                        terminal = closing { launchById("bash") },
                        rootShell = closing { launchById("root-shell") },
                        installFile = closing { installFromFile() },
                        trackpad = closing { showTrackpad = true },
                        installs = closing { showQueue = true },
                        update = closing { updates.available?.let { openLink(it.url) } },
                        copyDiagnostics = closing {
                            scope.launch {
                                val report = vm.diagnosticsReport()
                                context.getSystemService(android.content.ClipboardManager::class.java)
                                    .setPrimaryClip(android.content.ClipData.newPlainText(context.getString(R.string.launcher_diagnostics_clip_label), report))
                                snackbar.showSnackbar(context.getString(R.string.launcher_diagnostics_copied))
                            }
                        },
                        settings = closing { showSettings = true },
                        about = closing { showAbout = true },
                    ),
                )
            }
        },
    ) {
    // Only where the large title bar is there to collapse: without it the scroll behavior never
    // learns how far it may go, and takes every scroll up for itself (the Apps tab's grid froze).
    val collapsingBar = destination != Destination.Apps && destination != Destination.Files && !shortScreen
    Scaffold(
        modifier = if (collapsingBar) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = topBar@{
            if (destination == Destination.Files) {
                Column(Modifier.frosted(lowPower, hazeState, glass, MaterialTheme.colorScheme.surface)) {
                    FilesTopBar(
                        b = vm.files,
                        ui = filesUi,
                        onMenu = { scope.launch { drawerState.open() } },
                        onMessage = filesMessage,
                        onTerminalHere = terminalHere,
                        realRoot = mode != BackendMode.PROOT,
                    )
                    AnimatedVisibility(
                        visible = queue.any { it.active },
                        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                        exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                    ) {
                        QueueStrip(queue, onOpenQueue = { showQueue = true })
                    }
                }
                return@topBar
            }
            Column(Modifier.frosted(lowPower, hazeState, glass, MaterialTheme.colorScheme.surface)) {
                val title = @Composable { Text(destination.title) }
                val subtitle = @Composable {
                    Text(
                        when (destination) {
                            Destination.Apps -> pluralStringResource(R.plurals.launcher_apps_subtitle, apps.size, mode.label, apps.size)
                            Destination.Files -> ""
                            Destination.Store -> {
                                val ready = (if (storeSource == StoreSource.FLATHUB) flathubCatalog else catalog) as? CatalogState.Ready
                                if (ready != null) pluralStringResource(R.plurals.launcher_store_apps_from, ready.apps.size, ready.apps.size, storeSource.label)
                                else stringResource(R.string.launcher_store_apps_from_source, storeSource.label)
                            }
                            Destination.Sessions -> if (running == 0) stringResource(R.string.launcher_nothing_running)
                                else pluralStringResource(R.plurals.launcher_running_count, running, running)
                            Destination.Setup -> blocker ?: stringResource(R.string.launcher_ready_to_launch)
                        },
                    )
                }
                val menuButton = @Composable {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Rounded.Menu, stringResource(R.string.launcher_menu))
                    }
                }
                val barColors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                )
                // The Store's history: every install and removal, with apt's output.
                val actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                    // Where search used to be: the desktop, which opens its sheet like any app.
                    if (destination == Destination.Apps) {
                        apps.firstOrNull { it.desktop }?.let { desktop ->
                            IconButton(onClick = { openApp = desktop }) { Icon(LauncherIcons.Desktop, desktop.name) }
                        }
                    }
                    // What sessions printed, moved off their cards.
                    if (destination == Destination.Sessions) {
                        IconButton(onClick = { showLogs = true }) { Icon(LauncherIcons.Terminal, stringResource(R.string.launcher_logs)) }
                    }
                    if (destination == Destination.Store) {
                        val active = queue.count { it.active }
                        IconButton(onClick = { showQueue = true }) {
                            BadgedBox(badge = { if (active > 0) Badge { Text("$active") } }) {
                                Icon(LauncherIcons.History, stringResource(R.string.launcher_recent_installs))
                            }
                        }
                    }
                }
                if (destination == Destination.Apps) {
                    AppsSearchBar(
                        state = appSearch,
                        query = appQuery,
                        count = apps.size,
                        results = appResults,
                        onOpen = { openApp = it },
                        navigationIcon = menuButton,
                        actions = actions,
                    )
                } else if (shortScreen) {
                    // The large flexible bar would eat half a landscape screen; go compact there.
                    TopAppBar(title = title, subtitle = subtitle, navigationIcon = menuButton, actions = actions, colors = barColors)
                } else {
                    LargeFlexibleTopAppBar(
                        title = title,
                        subtitle = subtitle,
                        navigationIcon = menuButton,
                        actions = actions,
                        colors = barColors,
                        scrollBehavior = scrollBehavior,
                    )
                }
                AnimatedVisibility(
                    visible = queue.any { it.active },
                    enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                    exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    QueueStrip(queue, onOpenQueue = { showQueue = true })
                }
                AnimatedVisibility(
                    visible = destination == Destination.Apps,
                    enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                    exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    TabPills(
                        tabs = tabs,
                        selected = pagerState.targetPage,
                        onSelect = { i -> scope.launch { pagerState.animateScrollToPage(i, animationSpec = motion.defaultSpatialSpec()) } },
                        onAdd = { addingTab = true },
                        onRemove = { removingTab = it },
                    )
                }
            }
        },
        bottomBar = {
            FloatingDock(
                selected = destination,
                onSelect = { destination = it },
                hazeState = hazeState,
                glass = HazeMaterials.regular(MaterialTheme.colorScheme.surfaceContainerHigh),
                lowPower = lowPower,
                badge = { d ->
                    if (d == Destination.Sessions && running > 0) Badge { Text("$running") }
                    if (d == Destination.Setup && blocker != null && status != null) Badge()
                },
            )
        },
    ) { padding ->
        AnimatedContent(
            targetState = destination,
            // Nothing blurs in low power mode, so nothing needs recording to blur from.
            modifier = if (lowPower) Modifier.fillMaxSize() else Modifier.fillMaxSize().hazeSource(hazeState),
            transitionSpec = {
                if (lowPower) fadeIn(motion.fastEffectsSpec()).togetherWith(fadeOut(motion.fastEffectsSpec()))
                else (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.94f))
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            label = "destination",
        ) { d ->
            when (d) {
                Destination.Apps -> AppsPager(
                    tabs, pagerState, padding,
                    onOpen = { openApp = it },
                    pinned = pinned,
                    favorites = favorites,
                    onTogglePin = { vm.tabStore.togglePinned(it.id) },
                    onToggleFavorite = { vm.tabStore.toggleFavorite(it.id) },
                    onEditShortcut = { app -> vm.shortcuts.value.firstOrNull { it.id == Shortcut.idOf(app) }?.let { editingShortcut = it } },
                    onNewShortcut = { editingShortcut = Shortcut(id = "", name = "", command = "") },
                    onTrackpad = { showTrackpad = true },
                    onUninstall = { app ->
                        val shortcut = vm.shortcuts.value.firstOrNull { Shortcut.isShortcut(app) && it.id == Shortcut.idOf(app) }
                        if (shortcut != null) {
                            // Just the icon: the packages it needed may serve other things.
                            vm.deleteShortcut(app)
                            scope.launch {
                                val undo = snackbar.showSnackbar(context.getString(R.string.launcher_shortcut_deleted, app.name), actionLabel = context.getString(R.string.launcher_undo), duration = SnackbarDuration.Short)
                                if (undo == SnackbarResult.ActionPerformed) vm.saveShortcut(shortcut)
                            }
                        // Flathub apps have no Debian packages, and were turned away here as part of the system.
                        } else if (app.packages.isEmpty() && app.flatpak == null && !SystemApps.isSystemApp(app) &&
                            !com.daryan.tessera.container.AppImages.isAppImage(app) &&
                            !com.daryan.tessera.container.Tarballs.isTarball(app)
                        ) {
                            scope.launch { snackbar.showSnackbar(context.getString(R.string.launcher_system_app_cant_uninstall, app.name)) }
                        } else {
                            uninstallApp = app
                        }
                    },
                    onEditExec = { execApp = it },
                    // Every windowed app has something there: compositing at the least.
                    graphics = true,
                    onGraphics = { graphicsApp = it },
                    layout = homeLayout,
                    editing = editingHome,
                    onEditing = { editingHome = it },
                    onReorder = vm.homeLayout::setOrder,
                    onHomeSettings = { homeSettings = true },
                    onIconColor = { iconColorApp = it },
                    onHide = { app ->
                        vm.homeLayout.setHidden(app.id, true)
                        scope.launch {
                            val undo = snackbar.showSnackbar(context.getString(R.string.launcher_app_hidden, app.name), actionLabel = context.getString(R.string.launcher_undo), duration = SnackbarDuration.Short)
                            if (undo == SnackbarResult.ActionPerformed) vm.homeLayout.setHidden(app.id, false)
                        }
                    },
                    onWidgets = { addingWidget = true },
                    widget = { widget, modifier ->
                        HomeWidgetCard(
                            widget = widget,
                            running = sessions,
                            target = widget.target?.let { t -> apps.firstOrNull { it.id == t.appId } },
                            editing = editingHome,
                            onStart = startApp,
                            onShowSession = { s ->
                                if (s.terminal != null) TerminalActivity.open(context, s.session.id) else vm.sessions.showWindow(s.session.id)
                            },
                            onResize = { vm.homeLayout.setWidgetWide(widget.id, !widget.wide) },
                            onRemove = { vm.homeLayout.removeWidget(widget.id) },
                            modifier = modifier,
                        )
                    },
                )
                Destination.Files -> FilesScreen(vm.files, filesUi, padding, onMessage = filesMessage)
                Destination.Store -> StoreScreen(
                    source = storeSource,
                    onSource = vm::setStoreSource,
                    catalog = if (storeSource == StoreSource.FLATHUB) flathubCatalog else catalog,
                    installed = { app ->
                        if (app.source == StoreSource.FLATHUB) app.id in flathubInstalled else installedPackages?.contains(app.pkg)
                    },
                    flathubReady = flathubReady,
                    flathubSetup = vm.flathubSetupJob(queue),
                    onSetUpFlathub = {
                        if (!vm.setupFlathub()) scope.launch { snackbar.showSnackbar(blocker ?: context.getString(R.string.launcher_linux_not_ready)) }
                    },
                    padding = padding,
                    loadIcon = vm::loadStoreIcon,
                    onRetry = { vm.openStore(refresh = true) },
                    onOpenApp = { openStoreApp = it },
                    onInstallFile = installFromFile,
                )
                Destination.Sessions -> SessionsScreen(
                    sessions,
                    padding,
                    onOpen = { id ->
                        // Terminal apps open in-app; GUI apps live in their own X11 window.
                        val s = sessions.firstOrNull { it.session.id == id }
                        when {
                            s?.terminal != null -> TerminalActivity.open(context, id)
                            s?.running == true -> vm.sessions.showWindow(id)
                            // A GUI app that stopped: show what it printed.
                            else -> logSession = id
                        }
                    },
                    onStop = vm.sessions::stop,
                    onDismiss = vm.sessions::dismiss,
                    processes = processes,
                    onCloseAll = vm.sessions::stopAll,
                    onEndProcess = { p -> scope.launch { com.daryan.tessera.container.ProcessMonitor.end(p.pid, p.uid, monitorSu) } },
                    missingFor = vm::missingFor,
                    onInstallMissing = installMissing,
                )
                Destination.Setup -> SetupScreen(
                    status = status,
                    mode = mode,
                    install = install,
                    padding = padding,
                    onMode = vm::setMode,
                    onRefresh = vm::refresh,
                    onInstall = { vm.install() },
                    onCancelInstall = vm::cancelInstall,
                    onLiftPhantomLimit = vm::liftPhantomLimit,
                    removingLinux = removingLinux,
                    onRemoveLinux = vm::removeChrootLinux,
                    diagnosticsEnabled = diagnosticsEnabled,
                    onDiagnostics = vm::setDiagnosticsEnabled,
                    onCopyDiagnostics = {
                        scope.launch {
                            val report = vm.diagnosticsReport()
                            context.getSystemService(android.content.ClipboardManager::class.java)
                                .setPrimaryClip(android.content.ClipData.newPlainText(context.getString(R.string.launcher_diagnostics_clip_label), report))
                            snackbar.showSnackbar(context.getString(R.string.launcher_diagnostics_copied))
                        }
                    },
                    onShowIntro = { vm.setIntroSeen(false) },
                    backup = backupProgress,
                    onBackup = {
                        val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())
                        backupSaver.launch("tessera-linux-${mode.short.lowercase()}-$day.tar.gz")
                    },
                    onRestore = { backupPicker.launch(arrayOf("*/*")) },
                    droidspaces = DroidspacesActions(
                        select = vm::selectContainer,
                        start = vm::startContainer,
                        stop = vm::stopContainer,
                        prepare = vm::prepareContainer,
                        installTools = vm::installContainerTools,
                    ),
                    containerBusy = containerBusy,
                )
            }
        }
    }
    }

    AnimatedVisibility(
        visible = showSettings,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
    ) { PageShown {
        SettingsScreen(
            filesUnavailable = when {
                store != null -> null
                mode == BackendMode.CHROOT -> stringResource(R.string.launcher_files_unavailable_chroot)
                mode == BackendMode.DROIDSPACES -> stringResource(R.string.launcher_files_unavailable_droidspaces)
                else -> stringResource(R.string.launcher_files_unavailable_install)
            },
            onOpenFile = { openConfig = it },
            customTabs = customTabs,
            onAddTab = { addingTab = true },
            onRemoveTab = { removingTab = it },
            catalog = catalog,
            onRefreshCatalog = { vm.openStore(refresh = true) },
            flathubFsync = flathubFsync,
            onFlathubFsync = vm::setFlathubFsync,
            activeInstalls = queue.count { it.active },
            onOpenQueue = { showQueue = true },
            onDisplaySettings = { context.startActivity(Intent().setClassName(context, "com.termux.x11.LoriePreferences")) },
            gpuEnabled = gpuEnabled.takeIf { vm.gpuAvailable() },
            onGpuEnabled = vm::setGpuEnabled,
            appearance = appearance,
            onAppearance = vm::setAppearance,
            linuxThemes = linuxThemes,
            onImportTheme = { themePicker.launch(arrayOf("*/*")) },
            onDeleteTheme = vm::deleteTheme,
            runningSessions = running,
            onStopAll = vm.sessions::stopAll,
            androidLinks = androidLinks,
            onAndroidLinks = vm::setAndroidLinks,
            lowPower = lowPower,
            onLowPower = vm::setLowPower,
            updates = updates,
            currentVersion = vm.updates.current,
            onUpdateChecks = vm.updates::setEnabled,
            onCheckUpdates = { vm.updates.check(force = true) },
            onOpenUpdate = { updates.available?.let { openLink(it.url) } },
            onIntro = { showSettings = false; vm.setIntroSeen(false) },
            onAbout = { showAbout = true },
            onClose = { showSettings = false },
        )
    } }

    openStoreApp?.let { app ->
        // The launcher entry for this package (or Flathub app), once it's been installed from here or bundled.
        val flathub = app.source == StoreSource.FLATHUB
        val entry = apps.firstOrNull { if (flathub) it.flatpak?.app == app.id else app.pkg in it.packages }
        val key = vm.storeJobKey(app)
        StoreAppSheet(
            app = app,
            icon = vm.storeIcon(app),
            screenshots = { vm.storeScreenshots(app) },
            installed = if (flathub) app.id in flathubInstalled else installedPackages?.contains(app.pkg),
            blocker = blocker,
            job = queue.lastOrNull { key in it.packages && it.active },
            firstFlathub = flathub && flathubInstalled.isEmpty(),
            onInstall = {
                val first = flathub && flathubInstalled.isEmpty()
                if (vm.storeInstall(app)) {
                    openStoreApp = null
                    scope.launch {
                        snackbar.showSnackbar(
                            if (first) context.getString(R.string.launcher_added_to_installs_first_flathub, app.name)
                            else context.getString(R.string.launcher_added_to_installs, app.name),
                        )
                    }
                }
            },
            onOpen = entry?.let { e -> { openStoreApp = null; launchApp(e) } },
            onUninstall = {
                if (vm.storeUninstall(app)) {
                    openStoreApp = null
                    scope.launch { snackbar.showSnackbar(context.getString(R.string.launcher_removing_app, app.name)) }
                }
            },
            onDismiss = { openStoreApp = null },
        )
    }

    updates.available?.takeIf { updates.announce && !updateLater }?.let { release ->
        UpdateDialog(
            release = release,
            current = vm.updates.current,
            onGet = { updateLater = true; openLink(release.url) },
            onLater = { updateLater = true },
            onSkip = { vm.updates.skip(release.version) },
        )
    }

    graphicsApp?.let { app ->
        // Read again whenever a switch changes (gpuApps), so the dialog follows them.
        val gpu = remember(app.id, gpuApps, gpuEnabled, mode) { vm.gpuFor(app) }
        val fixes = remember(app.id, gpuApps) { vm.gpuFixesFor(app) }
        val unthemed by vm.unthemed.collectAsStateWithLifecycle()
        val themed = (app.id !in unthemed).takeIf { appearance.enabled }
        val compositing = remember(app.id, gpuApps) { vm.compositingFor(app) }
        if (gpu == null && themed == null && compositing == null) graphicsApp = null
        else GraphicsFixesDialog(
            appName = app.name,
            themed = themed,
            onThemed = { vm.setThemed(app, it) },
            gpu = gpu,
            onGpu = { vm.setGpuFor(app, it) },
            fixes = fixes,
            onFix = { fix, on -> vm.setGpuFix(app, fix, on) },
            compositing = compositing,
            onCompositing = { vm.setCompositing(app, it) },
            onDismiss = { graphicsApp = null },
        )
    }

    execApp?.let { app ->
        ExecDialog(
            appName = app.name,
            // From the apps list, so it is already the user's command where they changed it.
            exec = app.exec,
            default = vm.defaultExec(app.id) ?: app.exec,
            onSave = { vm.setExec(app, it) },
            onReset = { vm.resetExec(app.id) },
            onDismiss = { execApp = null },
        )
    }

    editingShortcut?.let { s ->
        ShortcutDialog(s, onDismiss = { editingShortcut = null }, onSave = { vm.saveShortcut(it); editingShortcut = null })
    }

    missingPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = vm::dismissMissingPrompt,
            icon = { AppGlyph(prompt.app, 28.dp, MaterialTheme.colorScheme.onSurface) },
            title = { Text(stringResource(R.string.launcher_needs_missing, prompt.app.name, prompt.missing.label)) },
            text = {
                Text(stringResource(R.string.launcher_missing_prompt_body, prompt.missing.label))
            },
            confirmButton = { TextButton(onClick = { installMissing(prompt.app, prompt.missing) }) { Text(stringResource(R.string.launcher_find_and_install)) } },
            dismissButton = {
                TextButton(onClick = { vm.dismissMissingPrompt(); logSession = prompt.sessionId }) { Text(stringResource(R.string.launcher_show_log)) }
            },
        )
    }

    uninstallApp?.let { app ->
        AlertDialog(
            onDismissRequest = { uninstallApp = null },
            icon = { AppGlyph(app, 28.dp, MaterialTheme.colorScheme.onSurface) },
            title = { Text(stringResource(R.string.launcher_uninstall_title, app.name)) },
            text = {
                val flatpak = app.flatpak
                val appImage = com.daryan.tessera.container.AppImages.dirOf(app)
                val tarball = com.daryan.tessera.container.Tarballs.dirOf(app)
                val what = if (flatpak != null) stringResource(R.string.launcher_uninstall_flatpak_part, flatpak.app)
                    else if (appImage != null) stringResource(R.string.launcher_uninstall_appimage_part, appImage)
                    else if (tarball != null) stringResource(R.string.launcher_uninstall_tarball_part, tarball)
                    else app.packages.joinToString()
                Text(stringResource(R.string.launcher_uninstall_body, what))
            },
            confirmButton = {
                TextButton(onClick = {
                    val ok = if (SystemApps.isSystemApp(app)) {
                        // Its package is looked up from dpkg first.
                        scope.launch {
                            val queued = vm.uninstallSystemApp(app)
                            snackbar.showSnackbar(if (queued) context.getString(R.string.launcher_removing_app, app.name) else context.getString(R.string.launcher_uninstall_unknown_package, app.name))
                        }
                        uninstallApp = null
                        return@TextButton
                    } else vm.uninstall(app)
                    uninstallApp = null
                    scope.launch { snackbar.showSnackbar(if (ok) context.getString(R.string.launcher_removing_app, app.name) else context.getString(R.string.launcher_install_linux_first)) }
                }) { Text(stringResource(R.string.launcher_uninstall)) }
            },
            dismissButton = { TextButton(onClick = { uninstallApp = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    if (showLogs || logSession != null) {
        SessionLogSheet(sessions, initial = logSession, onDismiss = { logSession = null; showLogs = false })
    }

    // Flathub may have been set up without the Store being opened since: asked again here.
    LaunchedEffect(showQueue) { if (showQueue) vm.checkFlathubSetup() }
    AnimatedVisibility(
        visible = showQueue,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
    ) { PageShown {
        InstallsScreen(
            jobs = queue,
            onCancel = vm::cancelJob,
            onRetry = vm::retryJob,
            onClearFinished = vm::clearFinishedJobs,
            onInstallFile = installFromFile,
            updates = appUpdates.takeIf { blocker == null && status != null },
            flathub = flathubReady == true,
            appName = { id -> apps.firstOrNull { it.flatpak?.app == id }?.name ?: id },
            onCheckUpdates = vm::checkUpdates,
            onUpdateFlathub = { vm.updateFlathubApps() },
            onUpgradeLinux = { vm.upgradeLinux() },
            onClose = { showQueue = false },
        )
    } }

    AnimatedVisibility(
        visible = showAbout,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
    ) { PageShown {
        AboutScreen(onClose = { showAbout = false })
    } }

    // Config editor slides up over the launcher, like a full-screen sheet.
    val editing = openConfig
    AnimatedVisibility(
        visible = editing != null && store != null,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
    ) { PageShown {
        val shown = remember { mutableStateOf(editing) }
        if (editing != null) shown.value = editing
        val file = shown.value
        if (file != null && store != null) {
            ConfigEditor(file, store, engine = mode.label, onClose = { openConfig = null })
        }
    } }

    FilesDialogs(vm.files, filesUi, onMessage = filesMessage)

    // Arranging ends with the Back button, or on leaving the home screen.
    androidx.activity.compose.BackHandler(enabled = editingHome) { editingHome = false }
    LaunchedEffect(destination) { if (destination != Destination.Apps) editingHome = false }
    if (homeSettings) {
        HomeSettingsSheet(
            layout = homeLayout,
            store = vm.homeLayout,
            apps = apps,
            onEditLayout = { editingHome = true },
            onWidgets = { addingWidget = true },
            onDismiss = { homeSettings = false },
        )
    }
    if (addingWidget) {
        // To the tab that's showing, which is where the sheet was opened from.
        val tabTitle = tabs.getOrNull(pagerState.currentPage)?.title ?: tabs.first().title
        WidgetsSheet(
            tab = tabTitle,
            targets = vm::widgetTargets,
            onAddHere = { kind, target -> vm.homeLayout.addWidget(kind, tabTitle, target) },
            onDismiss = { addingWidget = false },
        )
    }
    iconColorApp?.let { app -> key(app.id) {
        IconColorSheet(
            app = app,
            current = homeLayout.iconColors[app.id],
            onPick = { vm.homeLayout.setIconColor(app.id, it) },
            currentShape = homeLayout.iconShapes[app.id],
            onPickShape = { vm.homeLayout.setAppIconShape(app.id, it) },
            onDismiss = { iconColorApp = null },
        )
    } }

    // Opening something in an app: one that's already open is asked about first, as a second copy
    // may refuse to start (Firefox's profile is taken) and only the user can say to close the first.
    var alreadyOpen by remember { mutableStateOf<AlreadyOpen?>(null) }
    val startWith: (PermissionManifest, List<String>) -> Unit = { app, args ->
        vm.openInLinux(app, args) { started ->
            if (started.terminal != null) TerminalActivity.open(context, started.session.id)
        }
    }
    val openWith: (PermissionManifest, List<String>) -> Unit = { app, args ->
        val running = vm.runningCopy(app)
        if (running != null) alreadyOpen = AlreadyOpen(app, args, running.session.id) else startWith(app, args)
    }
    alreadyOpen?.let { open ->
        AlertDialog(
            onDismissRequest = { alreadyOpen = null },
            title = { Text(stringResource(R.string.launcher_already_open_title, open.app.name)) },
            text = { Text(stringResource(R.string.launcher_already_open_body)) },
            confirmButton = {
                TextButton(onClick = {
                    alreadyOpen = null
                    vm.sessions.restart(open.sessionId, null) { startWith(open.app, open.args) }
                }) { Text(stringResource(R.string.launcher_close_and_open)) }
            },
            dismissButton = {
                TextButton(onClick = { alreadyOpen = null }) { Text(stringResource(R.string.action_cancel)) }
                TextButton(onClick = {
                    alreadyOpen = null
                    startWith(open.app, open.args)
                }) { Text(stringResource(R.string.launcher_open_another_copy)) }
            },
        )
    }

    // Something another app sent through "Open with" or "Share", once Linux is checked.
    val sharedIn by vm.sharedRequests.collectAsStateWithLifecycle()
    sharedIn?.takeIf { status != null }?.let { shared -> key(shared) {
        SharedInSheet(
            shared = shared,
            prepare = vm::prepareShared,
            allApps = vm::openableApps,
            onDismiss = { vm.sharedRequests.value = null },
            onOpen = { opener, args ->
                vm.sharedRequests.value = null
                openWith(vm.appFor(opener), args)
            },
            onOpenApp = { app, args ->
                vm.sharedRequests.value = null
                openWith(app, args)
            },
        )
    } }

    filesUi.opening?.let { entry -> key(entry.path) {
        val done = { if (filesUi.opening?.path == entry.path) filesUi.opening = null }
        OpenWithSheet(
            b = vm.files,
            entry = entry,
            launcherApp = vm::linuxAppFor,
            allApps = vm::openableApps,
            onDismiss = done,
            onEdit = { done(); filesUi.editing = entry },
            onExtract = { done(); filesUi.dialog = FilesDialog.Extract(entry) },
            onInstallDeb = { info -> done(); vm.installDeb(entry, info) },
            onInstallFlatpak = { info -> done(); vm.installFlatpakBundle(entry, info) },
            onInstallAppImage = { done(); vm.installAppImage(entry) },
            onShowInStore = { id -> done(); vm.storeRequests.value = id },
            onInstallTarball = { done(); vm.installTarball(entry) },
            onOpenLinux = { opener ->
                done()
                openWith(vm.appFor(opener), listOf(entry.path))
            },
            onOpenApp = { app ->
                done()
                openWith(app, listOf(entry.path))
            },
            onMessage = filesMessage,
        )
    } }

    // A text file from the Files tab, in the same editor as the system files.
    val editingFile = filesUi.editing
    AnimatedVisibility(
        visible = editingFile != null,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
    ) { PageShown {
        val shown = remember { mutableStateOf(editingFile) }
        if (editingFile != null) shown.value = editingFile
        shown.value?.let { e ->
            val store = remember(e.path) { vm.files.textStore() }
            ConfigEditor(
                editorFile(e), store, engine = mode.label,
                onClose = { filesUi.editing = null; vm.files.reload() },
                savedMessage = stringResource(R.string.launcher_saved),
            )
        }
    } }

    // Looked up by id so the sheet follows permission changes made in it.
    // Keyed by app: opening another app while one sheet is still sliding away gets a sheet of
    // its own, rather than taking over the closing one (whose end would then close it too).
    apps.firstOrNull { it.id == openApp?.id }?.let { app -> key(app.id) {
        // A Flathub app's sheet asks Flathub again each time it opens, for a newer version.
        val flatpakId = app.flatpak?.app?.takeIf { flathubReady == true }
        LaunchedEffect(Unit) { if (app.flatpak != null) vm.checkFlathubSetup(thenUpdates = true) }
        AppSheet(
            app = app,
            backend = vm.backend(mode) ?: vm.backend(BackendMode.PROOT)!!,
            blocker = blocker,
            installed = vm.installed(app, status, mode),
            customTabs = customTabs,
            onToggleTab = { vm.tabStore.toggle(it, app.id) },
            // One desktop at a time: opening it again goes back to the one running.
            onLaunch = {
                val runningDesktop = if (app.desktop) sessions.firstOrNull { it.app.id == app.id && it.running } else null
                if (runningDesktop != null) {
                    openApp = null
                    vm.sessions.showWindow(runningDesktop.session.id)
                } else startApp(app)
            },
            onInstall = {
                if (vm.install(app)) {
                    openApp = null
                    scope.launch { snackbar.showSnackbar(context.getString(R.string.launcher_added_to_installs, app.name)) }
                }
            },
            // Only if it's still this app's sheet that's open.
            onDismiss = { if (openApp?.id == app.id) openApp = null },
            permissionsChanged = app.id in permissionOverrides,
            onPermissions = { vm.setPermissions(app, it) },
            onResetPermissions = { vm.resetPermissions(app.id) },
            gpu = remember(app.id, gpuApps, gpuEnabled, mode) { vm.gpuFor(app) },
            onGpu = { vm.setGpuFor(app, it) },
            extras = if (app.desktop) ({ DesktopSheetNotes(running = sessions.any { it.app.id == app.id && it.running }) }) else null,
            updateAvailable = flatpakId?.let { id -> if (appUpdates.checking) null else id in appUpdates.flathub } ?: false,
            updating = flatpakId != null && queue.any { it.active && vm.flathubJobKey(flatpakId) in it.packages },
            onUpdate = { if (vm.updateFlathubApp(app)) scope.launch { snackbar.showSnackbar(context.getString(R.string.launcher_update_added_to_installs, app.name)) } },
        )
    } }

    if (addingTab) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingTab = false },
            title = { Text(stringResource(R.string.launcher_new_tab)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.launcher_tab_name)) },
                )
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    vm.tabStore.add(name)
                    addingTab = false
                    scope.launch { pagerState.animateScrollToPage(tabs.size) }
                }) { Text(stringResource(R.string.launcher_create)) }
            },
            dismissButton = { TextButton(onClick = { addingTab = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    removingTab?.let { tab ->
        AlertDialog(
            onDismissRequest = { removingTab = null },
            title = { Text(stringResource(R.string.launcher_remove_tab_title, tab)) },
            text = { Text(stringResource(R.string.launcher_remove_tab_body)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.tabStore.remove(tab)
                    removingTab = null
                }) { Text(stringResource(R.string.action_remove)) }
            },
            dismissButton = { TextButton(onClick = { removingTab = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
