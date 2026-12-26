from common import *

def item(title, text, badge=None):
    b = f'<span class="badge{" new" if badge == "new" else ""}">{"new in 0.9" if badge == "new" else badge}</span>' if badge else ""
    return f'<div class="feature-item"><h4>{title}{b}</h4><p>{text}</p></div>'

GROUPS = [
    ("apps", "Apps and stores", "box", "Debian's catalog, Flathub and any file you download, all in one launcher.", [
        ("Two stores, one switch", "The Store flips between Debian's nearly 2,000 desktop apps and Flathub's 2,800+ arm64 apps, with icons, screenshots, categories and search. The first time, one button installs Flatpak and adds Flathub."),
        ("Flathub without bubblewrap", "Flatpak downloads apps and runtimes as usual; Tessera builds each app's world itself (the runtime at <code>/usr</code>, the app at <code>/app</code>). In PRoot mode that needs no root at all."),
        ("VS Code and Electron apps", "Apps whose makers ship them separately, like VS Code and 1Password, install and start: Tessera stands in for the bubblewrap and zypak steps they expect."),
        ("Updates without the terminal", "Installs shows which Flathub apps have a newer version, with <strong>Update all</strong>, and <strong>Update Linux</strong> for Debian's own programs. An app's sheet checks for its own update when it opens.", "new"),
        (".deb files", "Tap a downloaded .deb and apt installs it with whatever it needs."),
        (".flatpak files", "A build its maker hands out, not on Flathub, installs with a tap. Its runtime comes from Flathub."),
        ("AppImages", "Tessera unpacks an AppImage into Linux once and adds it to your apps with its own icon and permissions. No FUSE needed. Use the arm64 (aarch64) download; Tessera tells you when a file is for another processor."),
        ("Apps installed any way show up", "Apps installed with apt in a terminal, or from a downloaded .deb, are listed next to the Store's."),
        ("Install progress you can follow", "Installs show Flatpak's own progress, each runtime it brings and the download speed. Flathub apps uninstall from the home screen like any other."),
        ("Missing a library?", "When an app stops for a missing library, program, Python module or GObject typelib, Tessera names what it needs, finds the Debian package, installs it and opens the app again."),
    ]),
    ("look", "Look and feel", "palette", "Linux apps that look at home on a modern phone.", [
        ("Material You for Linux", "GTK 3 (a recolored adw-gtk3), GTK 4 and libadwaita (through a settings portal Tessera serves itself), Qt, LibreOffice, Firefox and Chromium apps take your wallpaper's colors."),
        ("Live dark mode", "Switch Android to dark and every open Linux app turns dark within seconds, without restarting."),
        ("A friendlier pointer", "A white, rounded pointer (Bibata) instead of X's sharp black arrow, in every app."),
        ("Live scaling, per app", "Drag <strong>Scale</strong> in the window panel: the app lays itself out again while you drag, and Tessera remembers the size."),
        ("Sharp text on high-res screens", "Pick a size and restart the app: it then draws at the phone's own resolution and scales its interface itself (GTK, Qt and Firefox), for sharp text without blur."),
        ("Your time zone and language", "Linux apps get the phone's time zone, and its language where Debian has it.", "new"),
        ("Right-to-left languages", "The window handle, the game stick and the touch menus follow your finger in right-to-left languages.", "new"),
        ("Per-app opt-out", "Leave any app out of theming from its <em>Look and graphics</em> menu."),
    ]),
    ("windows", "Windows and input", "window", "Touch, keyboard, mouse and controllers, all handled.", [
        ("A Recents card per window", "Each app, and each of its windows (a browser's second window, a settings dialog), gets its own Android task, named and with its icon."),
        ("The keyboard opens by itself", "Tap a text field in a Linux app and Android's keyboard opens; leave it and the keyboard hides. You can turn that off per app.", None),
        ("Back, your way", "Choose per app what Back does: open the keyboard, send Esc, or act as Android's Back.", "new"),
        ("True full screen", "An app that goes full screen hides the phone's bars, and an app can be set to always be full screen.", "new"),
        ("Touch, touchpad or mouse", "Scroll and pinch with your fingers, or switch an app to touchpad or mouse mode, where touch and hold right-clicks. Each app keeps its mode. A double tap counts as a double click."),
        ("The side panel", "Swipe in from the edge for what a phone lacks: right click, Esc, Enter, Tab, Ctrl+C, Alt+Tab, F11 and the Scale slider."),
        ("Game controls", "A thumb stick that holds WASD, a look area for mouse-look, and buttons for Fire, Run, Jump and Reload, so first-person games play by touch."),
        ("Clipboard both ways", "Copy in a Linux app, paste in an Android one, and back."),
    ]),
    ("desktop", "Desktop mode", "desktop", "A whole Linux desktop, from the button next to search.", [
        ("Windows you arrange", "Windows move, snap to half the screen and minimize, with title bars in your phone's colors and buttons sized for fingers."),
        ("Title bar sizes", "Small, Medium or Large, or keep your own xfwm4 theme.", "new"),
        ("A dock that hides", "A floating Material dock (a rail on the left in landscape) with the Start menu, search, a button per window and the clock. It can hide while windows are open; swipe in from its edge to bring it back.", "new"),
        ("Sizes for everything", "Tap the dock's clock for the sizes of the Start menu, the dock and the apps.", "new"),
        ("A full file manager", "The Files button and folder icons open Thunar, and apps' \"open folder\" lands there too."),
        ("Mouse friendly", "With a mouse in Touchpad mode, the pointer works the Start menu and the overview."),
    ]),
    ("home", "Home screen and widgets", "grid", "Make Tessera's launcher, and your phone's, your own.", [
        ("Edit layout", "Drag icons into your own order on each tab; choose how many fit across, their size, and sort by name, recent use or category."),
        ("Icon shapes and colors", "Pick the icons' shape for every app or just one, and give any icon its own color.", "new"),
        ("Hide apps", "Hide an app from its menu, with Undo. Search still finds it."),
        ("Four widgets", "<strong>App</strong>, <strong>Running apps</strong>, <strong>This phone</strong> (memory and storage) and <strong>Quick command</strong>, on Tessera's home screen and the phone's, in your wallpaper's colors on Android 12+."),
        ("Pin to the phone's home screen", "Linux apps sit next to your Android apps, with their own icons."),
        ("Find any app", "Android's search pill on top of your Linux apps, with results as you type."),
    ]),
    ("android", "Android integration", "android", "Linux and Android apps working together.", [
        ("Open in Linux", "Tessera is in Android's <strong>Open with</strong> and <strong>Share</strong> menus: send a photo, document or link from any app to a Linux app. Files land in <code>From-Android</code> in your Linux home."),
        ("Open in Android", "A link tapped in a Linux app opens Android's <strong>Open with</strong>. Phone numbers, mail addresses and map links go to the phone, and Linux apps list <strong>Open in Android</strong> for files."),
        ("Media controls", "Linux players that speak MPRIS (VLC, mpv and most others) show in the notification shade and on the lock screen. Play, pause, skip and headset buttons work."),
        ("Microphone", "A per-app permission: the app records what the phone hears through PulseAudio, a USB audio interface included while plugged in. The microphone is only open while an app records."),
        ("Sound per app", "Each app's sound plays through Android, through PulseAudio or PipeWire."),
        ("A key for an app", "Home screen icons start apps through an intent that key remappers like Key Mapper can send too. <a href=\"faq.html#key-mapper\">How to set it up</a>."),
    ]),
    ("gpu", "Graphics", "zap", "Desktop-class GPU acceleration on Snapdragon phones.", [
        ("Turnip + Zink, built in", "Tessera ships its own Mesa: Turnip (Vulkan for Adreno, through Android's own GPU driver interface) and Zink (OpenGL on top). OpenGL 4.6 and Vulkan with no setup."),
        ("Fast at full resolution", "Frames reach the screen through shared memory, in one piece, without tearing. At 1440×2994, glxgears went from 70 to 166 fps and glmark2 from 71 to 159."),
        ("Firefox on the GPU", "Smooth scrolling, and video at a steady pace in sync with its sound."),
        ("Flathub apps too", "The same driver loads inside Flathub's runtimes."),
        ("Graphics fixes per app", "If an app draws wrong, <em>Look and graphics</em> has fixes named after what you see (\"Fix black blocks\", \"Fix flicker\"), compositing for GTK 4 apps, or a switch to turn its GPU off."),
        ("Low power mode", "For slow phones and tablets: no blur behind Tessera's bars."),
    ]),
    ("tools", "Terminal and tools", "terminal", "Everything you'd do in Termux, and more.", [
        ("A full Linux shell", "Debian's ~60,000 packages: apt, ssh, git, python, node, gcc, rust, vim, tmux, htop. Run servers and scripts, compile code. Extra keys and pinch to zoom."),
        ("Root shell", "The same shell, as root inside Linux."),
        ("Shortcuts", "Your own commands as icons, in a terminal or a window, optionally as root."),
        ("Files", "Phone storage and the whole Linux system side by side: copy, move, compress, extract, edit text, change permissions, open in Android or Linux apps, browse as root."),
        ("Task manager and Sessions", "Every Linux process with live CPU and memory per app, End task with a confirmation, GPU badges and meters, and each app's output under Logs."),
        ("Config editor", ".bashrc, apt sources, hosts and more, without a terminal."),
        ("Your network's DNS", "Linux uses Android's DNS servers, so VPNs and networks that allow only their own resolver work."),
    ]),
    ("engines", "Engines and privacy", "lock", "Three ways to run Linux, each honest about what it can enforce.", [
        ("PRoot", "Works on any phone, no root. Permissions are best-effort."),
        ("Chroot", "With Magisk, KernelSU (and forks such as SukiSU) or APatch: every permission enforced with kernel namespaces and an unprivileged user, and faster."),
        ("Droidspaces", "Run apps from your own Droidspaces containers: Debian, Ubuntu, Kali, Mint and their family, each with its own apps and the right store. Less isolated than chroot.", "experimental"),
        ("Permissions per app", "Folders (read-only or not), network, sound, microphone, a display, devices and root, granted one by one from the app's page."),
    ]),
    ("hardware", "Hardware and casting", "usb", "USB, TVs and computers.", [
        ("Cast to a TV", "Send an app to a TV or monitor by cable or wireless display, at a resolution that suits it."),
        ("The phone as a trackpad", "While casting, the phone becomes a Material 3 trackpad: tap to click, hold to drag, two fingers to scroll or right-click."),
        ("A trackpad for your PC", "Pair the phone with a computer over Bluetooth, or USB with root, and it's a trackpad and keyboard. No app needed on the computer."),
        ("USB devices", "Give an app a USB device, even in PRoot mode, where Android normally keeps apps away from USB.", "experimental"),
        ("Flashing tools", "All USB for fastboot, adb, heimdall and EDL in chroot mode, shared live so a phone that reboots into fastboot is still there.", "experimental"),
        ("Drives and adb to this phone", "USB drives and SD cards appear where Linux file managers look. With root, Linux apps can run adb against the phone itself (off by default)."),
    ]),
    ("care", "Reliability", "shield", "Built to keep running, and to tell you what went wrong.", [
        ("Keeps running in the background", "A foreground service holds sessions, and Setup lifts Android's background process limit in one tap with root, or shows the adb command."),
        ("Back up and restore", "Save the whole Linux system, apps and home folder included, as one file, and put it back after a reinstall. Backups include Flatpak apps."),
        ("Update notices", "Once a day Tessera checks its releases and tells you about a new version. Nothing downloads by itself, and you can turn it off."),
        ("Diagnostics in one tap", "Setup → <strong>Copy diagnostics</strong> gathers the output of apps that just closed and how Tessera works, ready for a bug report or any AI assistant. It never leaves the phone on its own."),
    ]),
]

STATUS = [
    ("Debian install, terminal, background service", "Works"),
    ("GUI apps in their own windows, a Recents card per window", "Works"),
    ("Sound, clipboard both ways, automatic keyboard", "Works"),
    ("Firefox, VS Code, HandBrake", "Works, with GPU acceleration"),
    ("Store, installs, apps installed with apt or .deb", "Works"),
    ("GPU acceleration (Turnip + Zink)", "Works on Adreno 740"),
    ("Chroot mode with root", "Works with Magisk and SukiSU, GPU included"),
    ("Flathub apps (install, launch, GPU)", "Works in PRoot and chroot"),
    ("Desktop, theming, live dark mode, scaling", "Works"),
    ("Files, task manager, game controls, casting, PC trackpad", "Works"),
    (".flatpak files, AppImages, backup, Open in Android, media controls, microphone", "New: built and unit-tested"),
    ("Droidspaces containers", "Experimental: confirmed in a Kali container"),
    ("USB devices in PRoot, all-USB for flashing tools", "Experimental"),
]

def build(out):
    toc = "".join(f'<li><a href="#{gid}">{title}</a></li>' for gid, title, *_ in GROUPS) + '<li><a href="#status">What works today</a></li>'
    groups = ""
    for gid, title, ic, lead, items in GROUPS:
        cards = "".join(item(*it) for it in items)
        groups += f"""<div class="feature-group" id="{gid}">
  <h2><span class="step-num" style="background:var(--surface-2);color:var(--accent)">{icon(ic).replace('<svg ', '<svg width="20" height="20" ')}</span>{title}</h2>
  <p class="muted">{lead}</p>
  <div class="feature-list">{cards}</div>
</div>
"""
    status = "".join(f"<tr><td>{a}</td><td>{b}</td></tr>" for a, b in STATUS)
    body = f"""
<div class="wrap page-hero">
  <span class="eyebrow">Features</span>
  <h1>Everything Tessera does.</h1>
  <p class="lead">A full Linux system and its apps, made to feel like they belong on your phone. Items marked <span class="badge new">new in 0.9</span> arrived in the latest release.</p>
</div>
<div class="wrap docs">
  <aside class="toc" aria-label="On this page"><h2>On this page</h2><ol>{toc}</ol></aside>
  <div class="doc">
    <details class="qa toc-mobile"><summary>Jump to a section</summary><div class="a"><ol>{toc}</ol></div></details>
    {groups}
    <div id="status">
      <h2>What works today</h2>
      <p class="muted">Tessera is in alpha. It's tested on a Xiaomi 13 Ultra and a Samsung Galaxy S26 Ultra, both on Android 16. The full item-by-item list is in the <a href="{REPO}/blob/main/docs/ROADMAP.md">roadmap</a>.</p>
      <div class="table-wrap"><table><thead><tr><th>Area</th><th>State</th></tr></thead><tbody>{status}</tbody></table></div>
    </div>
    <div class="cta" style="margin-top:56px">
      <h2>Ready to try it?</h2>
      <p>The guide walks you from the first install to your first app in a few minutes.</p>
      <div class="btn-row stack"><a class="btn primary" href="download.html">{icon("download")}Download</a><a class="btn" href="guide.html">{icon("book")}Open the guide</a></div>
    </div>
  </div>
</div>
"""
    page(file=out + "/features.html", active="features.html",
         title="Features · Tessera",
         description="Everything Tessera does: Debian and Flathub apps on Android, .deb, .flatpak and AppImage installs, Material You theming, a desktop mode, GPU acceleration, per-app sandboxes, casting and more.",
         path="features.html", body=body)
