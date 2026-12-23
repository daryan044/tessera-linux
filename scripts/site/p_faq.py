import re, html as H
from common import *

PHANTOM = 'adb shell "settings put global settings_enable_monitor_phantom_procs false; /system/bin/device_config set_sync_disabled_for_tests persistent; /system/bin/device_config put activity_manager max_phantom_processes 2147483647"'

FAQ = [
 ("basics", "The basics", [
  ("what-is-tessera", "What is Tessera?",
   "<p>An Android app that runs Linux desktop apps (Firefox, GIMP, LibreOffice, VS Code and thousands more) on your phone. It installs Debian for you, gives you an app store for Debian and Flathub, and opens each Linux app in its own Android window with its own Recents card. It also has a full terminal and a desktop mode.</p>"),
  ("free", "Is it free?",
   "<p>Yes. Tessera is free and open source under the GPLv3, with no ads and no paid tier. The <a href=\"" + REPO + "\">source code is on GitHub</a>.</p>"),
  ("root", "Do I need root?",
   "<p>No. Everything works in PRoot mode, without root. Root adds chroot mode, which enforces permissions properly and runs faster.</p>"),
  ("which-phones", "Which phones does it run on?",
   "<p>Android 7 or newer on a 64-bit (arm64) phone, with a few GB of free storage. GPU acceleration needs a Snapdragon (Adreno) GPU; on other phones apps still run, just without the GPU. 32-bit ARM and x86_64 builds exist but are untested.</p><p>It's tested on a Xiaomi 13 Ultra and a Samsung Galaxy S26 Ultra, both on Android 16, and chroot mode with Magisk and SukiSU.</p>"),
  ("alpha", "Is it stable?",
   "<p>Tessera is in alpha. The core (installing Debian, apps in their own windows, the Store, Flathub, the GPU, theming, the desktop) works and is used daily. Newer features are marked as new or experimental on the <a href=\"features.html#status\">features page</a>. Expect the odd rough edge, and please <a href=\"" + REPO + "/issues\">report what you find</a>.</p>"),
  ("termux", "Can it replace Termux, AnLinux or Andronix?",
   "<p>For a Linux shell and Linux apps, yes. The Terminal is a full Debian shell (apt, ssh, git, compilers, servers), PRoot needs no root like AnLinux and Andronix, and with root you get a real chroot as well. GUI apps open in their own windows instead of a VNC desktop. What it doesn't have is Termux's own add-ons, such as Termux:API's sensors and SMS commands.</p>"),
 ]),
 ("install", "Installing and updating", [
  ("google-play", "Why isn't it on Google Play?",
   "<p>Play requires apps to target a recent Android API level, and those levels forbid running programs from app storage, which is exactly where Linux lives. Tessera targets Android 9's API level on purpose. Termux makes the same trade-off.</p>"),
  ("fdroid", "Is it on F-Droid?",
   "<p>Not yet. The listing and a build recipe are ready in the repository. F-Droid builds would be signed with F-Droid's key, so they couldn't update over the GitHub build (you'd uninstall one to switch). For now, use the <a href=\"download.html\">download page</a> or Obtainium.</p>"),
  ("play-protect", "Android warns the app isn't from Google Play. Is it safe?",
   "<p>That warning appears for every app installed from outside Play. Tessera's code is public, its releases are built by GitHub Actions from that code, and it contains no ads or analytics. See the <a href=\"privacy.html\">privacy page</a> for what it connects to.</p>"),
  ("update", "How do I update Tessera?",
   "<p>Tessera checks once a day and tells you when there's a new release. Download the new APK and install it over the old one; your apps and Linux stay. With <a href=\"" + OBTAINIUM + "\">Obtainium</a>, updates install for you.</p>"),
  ("update-apps", "How do I update my Linux apps?",
   "<p>On the Installs page: <strong>Update all</strong> updates Flathub apps, and <strong>Update Linux</strong> updates Debian's programs. You can also run <code>apt update &amp;&amp; apt upgrade</code> in Root shell.</p>"),
  ("install-fails-kernelsu", "Chroot mode with KernelSU or SukiSU: installs fail with \"inaccessible or not found\", or stop after downloading.",
   "<p>Both were bugs in 0.5.4 and older. Update to the latest version. The failures could also leave the system with no DNS servers, which newer versions repair on their own the next time anything starts.</p>"),
  ("install-fails", "Installing Debian fails. What now?",
   "<p>Make sure you have a few GB free and a stable connection, then try again from Setup. If it still fails, tap <strong>Copy diagnostics</strong> in Setup and <a href=\"" + REPO + "/issues/new\">open an issue</a> with it, your phone model and Android version. Some phones restrict what PRoot can do; the diagnostics show where.</p>"),
 ]),
 ("apps", "Apps", [
  ("which-apps", "Which apps work?",
   "<p>Desktop apps from Debian's catalog, Flathub's arm64 apps, and anything you install with apt or as an arm64 .deb, .flatpak or AppImage. Electron apps like VS Code work. Apps must be built for arm64 (aarch64); x86 programs won't run.</p>"),
  ("flathub-how", "Flatpak needs bubblewrap. How does Flathub work here?",
   "<p>Flatpak only installs; Tessera runs the apps itself, building each one's file system (the runtime at /usr, the app at /app) with PRoot or a mount namespace instead of bubblewrap. That also means no Flatpak sandbox: Tessera's own per-app permissions apply instead.</p>"),
  ("appimage", "Can I install AppImages?",
   "<p>Yes. Use <strong>Install from a file</strong> or tap the AppImage in Files. Tessera unpacks it once and adds it to your apps with its own icon and permissions. It has to be the arm64 (aarch64) download.</p>"),
  ("apt-apps", "I installed something with apt. Where is it?",
   "<p>Apps with a desktop entry (in <code>/usr/share/applications</code>) appear in your apps automatically, like the Store's. Command-line programs run from the Terminal.</p>"),
  ("missing-library", "An app says it's missing a library.",
   "<p>When an app stops for a missing library, program, Python module or GObject typelib, Tessera says what it needs, finds the Debian package, installs it and opens the app again. Accept when it offers.</p>"),
  ("key-mapper", "Can a key start an app (Key Mapper and the like)?",
   "<p>Yes. Add an action that sends an intent to an <strong>activity</strong>:</p><ul><li>Action: <code>com.daryan.tessera.LAUNCH_APP</code></li><li>Package: <code>com.daryan.tessera</code></li><li>Class: <code>com.daryan.tessera.MainActivity</code></li><li>A string extra <code>app_id</code> with the app's id</li></ul><p>App ids are in Setup → Copy diagnostics, next to each app's name. Flathub apps are <code>flathub-</code> plus the Flathub id in lowercase (<code>flathub-org.kde.konsole</code>), AppImages <code>appimage-</code> plus their name.</p>"),
  ("send-files", "How do I get files from my phone into a Linux app?",
   "<p>Share the file from any Android app and pick Tessera, then a Linux app. A copy goes into <code>From-Android</code> in your Linux home. Or grant the app a phone folder (like Pictures) in its permissions, or use the Files tab.</p>"),
 ]),
 ("display", "Display and input", [
  ("gpu-glitches", "An app draws wrong with the GPU on.",
   "<p>Hold its icon, open <strong>Look and graphics</strong>, and try the fix that matches what you see (\"Fix black blocks\", \"Fix flicker\"), or switch its GPU off. GTK 4 apps that draw black boxes where something should be see-through need <strong>compositing</strong>, in the same menu.</p>"),
  ("blurry", "Text looks blurry.",
   "<p>Open the app's side panel and the Scale page. Pick the size you like and restart the app: it then draws at your screen's own resolution and scales its interface itself, for sharp text.</p>"),
  ("too-small", "The app is too small (or too big) to use.",
   "<p>Swipe in from the edge to open the side panel and drag <strong>Scale</strong>. The app re-lays itself out while you drag, and Tessera remembers the size for that app.</p>"),
  ("right-click", "How do I right-click?",
   "<p>Use <strong>right click</strong> in the side panel, or switch the app to touchpad or mouse mode, where touch and hold right-clicks. With a real mouse, right-click works as usual.</p>"),
  ("keyboard", "The keyboard keeps popping up (or doesn't).",
   "<p>Tessera opens Android's keyboard when a Linux app focuses a text field. You can turn that off per app, and choose what Back does: open the keyboard, send Esc, or act as Android's Back.</p>"),
  ("gpu-other", "Will the GPU work on my Exynos, Tensor or MediaTek phone?",
   "<p>Tessera's GPU driver (Turnip) is for Snapdragon's Adreno GPUs. On other phones apps run, drawn without the GPU.</p>"),
 ]),
 ("sound", "Sound and devices", [
  ("usb-audio", "Can Linux apps record from a USB audio interface?",
   "<p>Through the <strong>Microphone</strong> permission, yes: Android records from the interface while it's plugged in, and the app sees it as PulseAudio's input (two channels). Not as a raw ALSA device: Android keeps those to itself, so an app's ALSA device list stays empty. In a DAW like Reaper, pick PulseAudio.</p>"),
  ("media-controls", "Can I control music from the lock screen?",
   "<p>Yes. Linux players that speak MPRIS (VLC, mpv and most others) show in the notification shade and on the lock screen, and headset buttons work.</p>"),
  ("usb", "Can Linux apps use USB devices?",
   "<p>Experimentally, yes. Give an app a USB device in its permissions; Tessera asks Android and hands it over at launch, even in PRoot mode. For flashing tools (fastboot, adb, heimdall, EDL), chroot mode can share the whole bus.</p>"),
  ("cast", "Can I use it on a TV or monitor?",
   "<p>Yes. Send an app to a TV or monitor by cable or wireless display, and the phone becomes its trackpad, with the keyboard still popping up for text fields.</p>"),
 ]),
 ("root", "Root, engines and security", [
  ("engines", "PRoot, chroot or Droidspaces: which should I pick?",
   "<ul><li><strong>PRoot</strong>: no root needed, works on any phone. Permissions are best-effort.</li><li><strong>Chroot</strong>: needs root (Magisk, KernelSU and forks, APatch). Faster, and the kernel enforces every permission.</li><li><strong>Droidspaces</strong> (experimental, root): runs apps in a Droidspaces container you already have. Less isolated than chroot.</li></ul><p>No root? PRoot. Rooted? Chroot.</p>"),
  ("secure", "Is it secure?",
   "<p>Each app runs in its own container with only the permissions you grant. In chroot mode the kernel enforces them with namespaces and an unprivileged user. In PRoot mode they're best-effort, so run apps you trust. Tessera shows which permissions each engine can enforce.</p>"),
  ("uninstall-chroot", "How do I remove everything after using chroot mode?",
   "<p>Uninstalling Tessera doesn't remove the chroot system. To remove it all:</p><ol><li><strong>Reboot the phone first.</strong> That stops every Linux app and clears anything Tessera mounted.</li><li>In a root shell (for example Termux with <code>su</code>), delete the Linux system and any copies left by reinstalls:<pre><code>rm -rf /data/local/linux/debian /data/local/linux/debian.old-* /data/local/linux/debian.partial\nrmdir /data/local/linux</code></pre></li><li><strong>Optional:</strong> restore Android's background process limit, unless another app like Termux needs it lifted:<pre><code>device_config delete activity_manager max_phantom_processes\ndevice_config set_sync_disabled_for_tests none\nsettings put global settings_enable_monitor_phantom_procs true</code></pre></li><li>Uninstall Tessera as usual.</li></ol>"),
  ("uninstall-proot", "How do I uninstall Tessera without root?",
   "<p>Uninstall it like any app. In PRoot mode Linux lives in Tessera's own storage, so Android removes it all. Back up first in Setup if you might want it back.</p>"),
 ]),
 ("trouble", "Troubleshooting", [
  ("background", "My apps stop in the background.",
   "<p>Android 12 and newer limit background processes. Setup shows whether the limit is on, and lifts it in one tap with root. Without root, Setup shows an adb command to run once from a computer:</p><pre><code>" + H.escape(PHANTOM) + "</code></pre><p>Copy it from Setup: it matches your Android version.</p>"),
  ("wont-start", "An app won't start and I can't tell why.",
   "<p>The error is usually in Android's log, which a container can't read, so Tessera keeps the output of recently closed apps. Use Setup → <strong>Copy diagnostics</strong> and paste it into any AI assistant, or into a bug report. You can turn this off in Setup; the files never leave the phone on their own, and they do name your apps and folders.</p>"),
  ("slow", "It's slow on my phone.",
   "<p>Try <strong>Low power mode</strong> (no blur behind Tessera's bars), and on a Snapdragon phone make sure the app's GPU is on (Look and graphics). With root, chroot mode is faster than PRoot.</p>"),
  ("report", "How do I report a bug or ask for a feature?",
   "<p><a href=\"" + REPO + "/issues/new\">Open an issue on GitHub</a>. For bugs, include your phone, Android version, Tessera version, engine, what you did, and Setup → Copy diagnostics. Most features in recent releases came from requests like these.</p>"),
 ]),
]

CATS = [("all", "All")] + [(c, t) for c, t, _ in FAQ]

def plain(s):
    return re.sub(r"\s+", " ", H.unescape(re.sub(r"<[^>]+>", " ", s))).strip()

def build(out):
    filters = "".join(f'<button type="button" data-cat="{c}" aria-pressed="{"true" if c == "all" else "false"}">{t}</button>' for c, t in CATS)
    groups = ""
    for cat, title, qs in FAQ:
        items = "".join(f'<details class="qa" id="{qid}"><summary>{q}</summary><div class="a">{a}</div></details>' for qid, q, a in qs)
        groups += f'<div class="faq-group" data-cat="{cat}"><h2>{title}</h2>{items}</div>'
    body = f"""
<div class="wrap page-hero" style="max-width:860px">
  <span class="eyebrow">FAQ</span>
  <h1>Questions, answered.</h1>
  <p class="lead">Can't find yours? <a href="guide.html">Read the guide</a> or <a href="{REPO}/issues">ask on GitHub</a>.</p>
</div>
<div class="wrap" style="max-width:860px;padding-bottom:64px">
  <div class="faq-tools">
    <label class="search"><span class="sr-only">Search the FAQ</span>{icon("search")}<input id="faq-search" type="search" placeholder="Search questions, e.g. root, GPU, Flathub" autocomplete="off"></label>
  </div>
  <div class="filters" role="group" aria-label="Filter by topic" style="margin-bottom:28px">{filters}</div>
  {groups}
  <p class="no-results">No questions match. Try other words, or <a href="{REPO}/issues/new">ask on GitHub</a>.</p>
</div>
"""
    jsonld = {
        "@context": "https://schema.org",
        "@type": "FAQPage",
        "mainEntity": [
            {"@type": "Question", "name": plain(q), "acceptedAnswer": {"@type": "Answer", "text": plain(a)}}
            for _, _, qs in FAQ for _, q, a in qs
        ],
    }
    page(file=out + "/faq.html", active="faq.html",
         title="FAQ · Tessera",
         description="Answers about Tessera: root, supported phones, Google Play, Flathub without bubblewrap, GPU, USB audio, Key Mapper, chroot uninstall, background limits and troubleshooting.",
         path="faq.html", body=body, jsonld=jsonld)
