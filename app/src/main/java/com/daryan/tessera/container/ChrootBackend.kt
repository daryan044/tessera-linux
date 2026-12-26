// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.container

import androidx.annotation.StringRes
import com.daryan.tessera.AppStrings
import com.daryan.tessera.R

/**
 * Root backend. Each launch gets its own mount namespace (and network namespace when network is
 * not granted), a minimal /dev, and runs as an unprivileged uid, so the manifest is enforced by
 * the kernel. The heavy lifting is in assets/chroot/enter.sh.
 */
class ChrootBackend(
    private val paths: ContainerPaths,
    /** The su to run as root with; also what ends a session's processes ([ProcessTree.killSessionAsRoot]). */
    internal val su: String,
    /** The uid apps run as inside: the launcher's own (not 1000, which is Android's "system"). */
    private val appUid: Int = android.os.Process.myUid(),
    /** Android's DNS servers now; enter.sh writes them while resolv.conf is automatic ([HostDns]). */
    private val dns: () -> List<String> = { emptyList() },
) : ContainerBackend {
    override val name = NAME

    companion object {
        const val NAME = "Chroot"
    }

    override fun enforcement(capability: Capability, app: PermissionManifest) =
        // Root inside a chroot can mount, load modules and walk out of it.
        if (app.permissions.root) Enforcement.ADVISORY else Enforcement.ENFORCED

    override fun buildLaunch(app: PermissionManifest, session: Session): LaunchSpec {
        val p = app.permissions
        val vars = linkedMapOf(
            "R" to paths.chrootRootfs.invariantSeparatorsPath,
            // One "src:dst:ro|rw" per line; enter.sh splits on newlines.
            "BINDS" to p.filesystem.joinToString("\n") {
                "${it.path}:${it.mountAt}:${if (it.readOnly) "ro" else "rw"}"
            },
            "DEVICES" to p.devices.joinToString("\n"),
            "USB_ALL" to if (p.usb) "1" else "",
            // Bound like a device, but its group (Android's "system") isn't handed over.
            "GPU_DEVICE" to if (session.gpu) GpuDriver.deviceNode() else "",
            "X11_DIR" to if (p.display) paths.x11SocketDir(session).invariantSeparatorsPath else "",
            "RUN_AS_ROOT" to if (p.root) "1" else "0",
            "APP_UID" to appUid.toString(),
            // Android only lets members of AID_INET (3003) open sockets; grant it with network.
            "NET_GROUPS" to if (p.network) "3003,3004" else "",
            "GUEST_ENV" to guestEnv(app, session).map { (k, v) -> "$k=$v" }.joinToString("\n"),
            "CMD" to guestCommand(app).joinToString(" ") { shellQuote(it) },
            "DNS" to HostDns.resolvConf(dns()),
        )
        return suLaunch(su, vars, p.network, paths.chrootScript)
    }

    override fun buildFlatpakLaunch(app: PermissionManifest, session: Session, env: Map<String, String>): LaunchSpec {
        val ref = requireNotNull(app.flatpak) { AppStrings.get(R.string.chroot_not_flatpak, app.id) }
        val p = app.permissions
        val vars = linkedMapOf(
            "R" to paths.chrootRootfs.invariantSeparatorsPath,
            "FP_RUNTIME" to ref.runtimeDir,
            "FP_APP" to ref.appDir,
            "FP_GL" to ref.glDir.orEmpty(),
            "FP_GL_MOUNT" to ref.glMount.orEmpty(),
            "FP_LOCALES" to Flatpak.localeMounts(ref).joinToString("\n") { (dir, at) -> "$dir:$at" },
            // Written at /.flatpak-info only for apps cobalt starts; see Flatpak.info.
            "FP_INFO" to Flatpak.info(ref),
            "BINDS" to p.filesystem.joinToString("\n") { "${it.path}:${it.mountAt}:${if (it.readOnly) "ro" else "rw"}" },
            "GPU_DEVICE" to if (session.gpu) GpuDriver.deviceNode() else "",
            "X11_DIR" to paths.x11SocketDir(session).invariantSeparatorsPath,
            "APP_UID" to appUid.toString(),
            "NET_GROUPS" to if (p.network) "3003,3004" else "",
            "GUEST_ENV" to env.map { (k, v) -> "$k=$v" }.joinToString("\n"),
            "CMD" to app.exec.joinToString(" ") { shellQuote(it) },
            "DNS" to HostDns.resolvConf(dns()),
        )
        return suLaunch(su, vars, p.network, paths.chrootFlatpakScript)
    }
}

/** Starts [vars] in a fresh namespace with [script]; network namespace too unless [network]. */
private fun suLaunch(su: String, vars: Map<String, String>, network: Boolean, script: java.io.File): LaunchSpec {
    val flags = if (network) "-m" else "-m -n"
    val line = buildString {
        append("export PATH=${shellQuote(ANDROID_PATH)}; ")
        vars.forEach { (k, v) -> append("export $k=${shellQuote(v)}; ") }
        append(FIND_UNSHARE)
        append("exec \$UNSHARE $flags /system/bin/sh ${shellQuote(script.invariantSeparatorsPath)}")
    }
    return LaunchSpec(listOf(su, "-c", line), emptyMap(), "/")
}

/**
 * Android's command path, for the root shell. Sessions start su with none of the app's
 * environment, and KernelSU's su then sets PATH to its own bin alone, so printf, unshare and
 * the rest of toybox were "not found" (SukiSU on a Xiaomi 13 Ultra; likely the Fold5 of #5 too).
 * Magisk's su sets a full PATH itself, which hid this.
 */
internal val ANDROID_PATH: String =
    System.getenv("PATH")?.takeIf { "/system/bin" in it.split(':') }
        ?: "/product/bin:/apex/com.android.runtime/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:/vendor/xbin"

/**
 * Sets UNSHARE: the phone's, when it has one that can make a mount namespace, else Debian's from
 * the chroot system at $R, started by Debian's loader with Debian's libc. Some phones have none
 * anywhere (a Galaxy Z Fold5 on One UI 7 with KernelSU, #5); every Debian system has util-linux.
 */
internal const val FIND_UNSHARE =
    "if unshare -m true 2>/dev/null; then UNSHARE=unshare; else " +
        "for ld in \"\$R\"/lib/ld-linux-aarch64.so.1 \"\$R\"/lib/ld-linux-armhf.so.3 \"\$R\"/lib64/ld-linux-x86-64.so.2; do " +
        "[ -e \"\$ld\" ] && break; done; " +
        "[ -e \"\$ld\" ] && [ -x \"\$R/usr/bin/unshare\" ] || " +
        "{ echo \"unshare not found, on the phone or in Linux at \$R (util-linux)\" >&2; exit 127; }; " +
        // The library path with the shell alone: such phones may lack the rest too (tr, on a Fold5).
        "lp=; for d in \"\$R\"/usr/lib/*-linux-gnu*; do lp=\${lp:+\$lp:}\$d; done; " +
        "UNSHARE=\"\$ld --library-path \$lp \$R/usr/bin/unshare\"; fi; "

/** Single-quotes [s] for POSIX sh. */
internal fun shellQuote(s: String): String =
    if (s.isNotEmpty() && s.all { it.isLetterOrDigit() || it in "@%+=:,./_-" }) s
    else "'" + s.replace("'", """'\''""") + "'"

/**
 * A translated message as one shell word, for a script to echo: its text single-quoted, so a
 * translation can hold anything (a quote, a $, a backtick) without changing what the script does,
 * and each of [expansions] ("${'$'}R") put where the translation has its placeholder, in double
 * quotes so the shell still expands it.
 */
internal fun shellText(@StringRes id: Int, vararg expansions: String): String =
    shellSplice(AppStrings.get(id, *Array(expansions.size) { "$SPLICE$it$SPLICE" }), expansions)

/** [text] with [SPLICE]-marked indexes into [expansions], as [shellText] makes it. */
internal fun shellSplice(text: String, expansions: Array<out String>): String {
    val word = text.split(SPLICE).mapIndexedNotNull { i, part ->
        when {
            i % 2 == 1 -> "\"" + expansions[part.toInt()] + "\""
            part.isEmpty() -> null
            else -> "'" + part.replace("'", """'\''""") + "'"
        }
    }.joinToString("")
    return word.ifEmpty { "''" }
}

private const val SPLICE = '\u0001'
