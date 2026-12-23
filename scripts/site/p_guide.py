from common import *

SECTIONS = [
    ("before-you-start", "Before you start"),
    ("install-the-app", "Install Tessera"),
    ("install-linux", "Install Linux"),
    ("background", "Keep apps running"),
    ("first-app", "Your first app"),
    ("using-apps", "Using a Linux app"),
    ("install-from-a-file", "Install from a file"),
    ("desktop", "Desktop mode"),
    ("files", "Files between Android and Linux"),
    ("home", "Make it yours"),
    ("terminal", "The terminal"),
    ("permissions", "Permissions"),
    ("backup", "Back up and restore"),
    ("updating", "Keep everything updated"),
    ("root", "With root: chroot mode"),
    ("troubleshooting", "When something goes wrong"),
]

def h(i, sid, title):
    return f'<h2 id="{sid}"><span class="step-num">{i}</span>{title}</h2>'

def build(out):
    toc = "".join(f'<li><a href="#{sid}">{t}</a></li>' for sid, t in SECTIONS)
    cmd = 'adb shell "settings put global settings_enable_monitor_phantom_procs false; /system/bin/device_config set_sync_disabled_for_tests persistent; /system/bin/device_config put activity_manager max_phantom_processes 2147483647"'
    n = iter(range(1, 99))
    body = f"""
<div class="wrap page-hero">
  <span class="eyebrow">Guide</span>
  <h1>From download to desktop.</h1>
  <p class="lead">A step-by-step tutorial. The first five steps take about ten minutes, most of it waiting for Debian to download. The rest you can read when you need it.</p>
</div>
<div class="wrap docs">
  <aside class="toc" aria-label="Steps"><h2>Steps</h2><ol>{toc}</ol></aside>
  <article class="doc">
    <details class="qa toc-mobile"><summary>Jump to a step</summary><div class="a"><ol>{toc}</ol></div></details>

    {h(next(n), "before-you-start", "Before you start")}
    <p>Check that your phone can run Tessera:</p>
    <ul>
      <li><strong>Android 7 or newer</strong> on a <strong>64-bit (arm64) phone</strong>. Almost every phone from the last several years is arm64.</li>
      <li><strong>A few GB of free storage</strong> for Debian, plus room for the apps you install.</li>
      <li><strong>A Snapdragon (Adreno) GPU</strong> for GPU acceleration. Other phones work, but apps draw without the GPU.</li>
      <li><strong>Root is optional.</strong> Without it you use PRoot mode, which works on any phone. With it you can also use chroot mode (<a href="#root">step {len(SECTIONS) - 1}</a>).</li>
    </ul>
    <div class="callout info"><strong>Tessera is in alpha.</strong><p>Most things work well, and new features arrive every few weeks. If something breaks, <a href="#troubleshooting">the last step</a> shows how to report it.</p></div>

    {h(next(n), "install-the-app", "Install Tessera")}
    <ol class="steps">
      <li>Open the <a href="download.html">download page</a> on your phone and tap <strong>Download APK</strong>. Get the file named <code>tessera-v….apk</code>; the "Source code" files are not the app.</li>
      <li>Open the downloaded file. Android asks to allow installs from your browser or file manager: <strong>allow it</strong>, then go back and tap <strong>Install</strong>.</li>
      <li>Play Protect may warn that the app isn't from Google Play. That's expected: Tessera can't be on Play by design (<a href="faq.html#google-play">why</a>). Tap <strong>Install anyway</strong>.</li>
    </ol>
    <div class="callout"><strong>Tip: get updates automatically with Obtainium.</strong><p><a href="{OBTAINIUM}">Add Tessera to Obtainium</a> and it installs each new release from GitHub for you.</p></div>

    {h(next(n), "install-linux", "Install Linux")}
    <p>Tessera's first screen introduces the app. After that, open <strong>Setup</strong>.</p>
    <ol class="steps">
      <li><strong>Pick an engine.</strong> Without root, PRoot is already chosen; that's what most people use. With root you can pick chroot instead (<a href="#root">more on that</a>).</li>
      <li>Tap <strong>Install</strong>. Tessera downloads Debian 13, checks it against its published digest, and sets it up. This takes a few minutes depending on your connection.</li>
      <li>When it's done, Setup shows Linux as installed.</li>
    </ol>
    <figure class="inline">{phone("screenshots/setup.png", "Tessera's Setup page with the engine choice")}<figcaption>Setup: choose an engine and install Debian.</figcaption></figure>

    {h(next(n), "background", "Keep apps running in the background")}
    <p>Android 12 and newer stop apps that start many background processes, and a Linux app counts as many processes. Setup shows whether this limit is on.</p>
    <ul>
      <li><strong>With root:</strong> allow Tessera to lift the limit when Setup asks. It's one tap.</li>
      <li><strong>Without root:</strong> Setup shows an adb command. Run it once from a computer with the phone connected over USB debugging:</li>
    </ul>
    <pre><code>{cmd}</code></pre>
    <p class="small muted">On Android 12 and 13 the first part isn't needed, and Setup leaves it out. Setup shows whether the limit is still lifted, and the exact command for your Android version: copying it from there is the safest option.</p>

    {h(next(n), "first-app", "Install your first app")}
    <ol class="steps">
      <li>Open the <strong>Store</strong> from the bar at the bottom.</li>
      <li>Browse by category or search. The switch at the top flips between <strong>Debian</strong> (nearly 2,000 desktop apps) and <strong>Flathub</strong> (2,800+). The first time you open Flathub, one button installs Flatpak and adds Flathub.</li>
      <li>Open an app's page and tap <strong>Install</strong>. Installs run in the background; you can follow them on the Installs page.</li>
      <li>Go back to <strong>Apps</strong> and tap the new icon. It opens in its own window, like any Android app.</li>
    </ol>
    <figure class="inline">{phone("screenshots/store-flathub.png", "The Store set to Flathub")}{phone("screenshots/store-app.png", "A Flathub app's page with an Install button")}<figcaption>Switch between Debian and Flathub, then install with one tap.</figcaption></figure>
    <div class="callout"><strong>Good first apps to try:</strong><p>Firefox, GIMP, LibreOffice, VS Code (from Flathub) or mpv. Each shows off a different part of Tessera.</p></div>

    {h(next(n), "using-apps", "Using a Linux app")}
    <p>Each Linux app gets its own window and its own card in Recents. Swipe the card away to close the app. If an app opens a second window, that window gets a card too.</p>
    <h3>The side panel</h3>
    <p>Swipe in from the edge of the screen to open the window's side panel. It has what a phone keyboard lacks: <strong>right click, Esc, Enter, Tab, Ctrl+C, Alt+Tab and F11</strong>, the input mode, and the <strong>Scale</strong> slider.</p>
    <figure class="inline">{phone("screenshots/panel.png", "The side panel over LibreOffice")}{phone("screenshots/scale.png", "Dragging the Scale slider")}<figcaption>The side panel, and live scaling.</figcaption></figure>
    <h3>Make it the right size</h3>
    <p>Drag <strong>Scale</strong> and the app lays itself out again while you drag. Tessera remembers the size for that app. If text looks blurry, the same page offers to fix it: pick the size you like and restart the app, and it then draws at your screen's full resolution.</p>
    <h3>Touch, touchpad or mouse</h3>
    <p>By default touch is touch: tap, scroll and pinch with your fingers. For apps built around a mouse, switch to <strong>touchpad</strong> or <strong>mouse</strong> mode in the side panel; touch and hold then right-clicks. Each app keeps its own mode, and a double tap counts as a double click.</p>
    <h3>Keyboard and Back</h3>
    <p>Android's keyboard opens by itself when you tap a text field. Per app, you can turn that off and choose what <strong>Back</strong> does: open the keyboard, send Esc, or act as Android's Back.</p>
    <h3>Full screen and games</h3>
    <p>An app that goes full screen hides the phone's bars, and you can set any app to always open full screen. For games, turn on <strong>game controls</strong> from the side panel: a thumb stick for WASD, a look area for mouse-look, and buttons for Fire, Run, Jump and Reload.</p>
    <h3>If it draws wrong</h3>
    <p>Hold the app's icon and open <strong>Look and graphics</strong>. Pick the fix that matches what you see ("Fix black blocks", "Fix flicker"), turn on compositing for GTK 4 apps, or switch the app's GPU off.</p>

    {h(next(n), "install-from-a-file", "Install from a file")}
    <p>For an app that's in neither store, download its file, then use <strong>Install from a file</strong> (in the Store, the Installs page and the menu) or tap the file in the <strong>Files</strong> tab.</p>
    <div class="table-wrap"><table>
      <thead><tr><th>File</th><th>What happens</th></tr></thead>
      <tbody>
        <tr><td><code>.deb</code></td><td>apt installs it, with everything it needs. Get the arm64 build.</td></tr>
        <tr><td><code>.flatpak</code></td><td>Flatpak installs it, its runtime comes from Flathub, and it opens from your apps like any Flathub app.</td></tr>
        <tr><td>AppImage</td><td>Tessera unpacks it once and adds it to your apps with its own icon and permissions. Get the <strong>arm64 / aarch64</strong> download; Tessera says so when a file is for another processor.</td></tr>
      </tbody>
    </table></div>

    {h(next(n), "desktop", "Desktop mode")}
    <p>Want several windows at once? Tap the <strong>desktop button</strong> next to the search bar. The first time, Tessera installs the window manager (xfwm4); after that the desktop opens like any app.</p>
    <ul>
      <li><strong>Move and snap</strong> windows by their title bars; drag to an edge to fill half the screen.</li>
      <li><strong>The dock</strong> has the Start menu, search, a button per open window (hold it to maximize, snap or close) and the clock. <strong>Tap the clock</strong> to set the sizes of the Start menu, dock and apps.</li>
      <li>Choose the <strong>title bar size</strong> (Small, Medium, Large) and whether the <strong>dock hides</strong> while windows are open. Swipe in from its edge to bring it back.</li>
      <li>Apps opened from the Start menu run inside the desktop, under the desktop's permissions.</li>
    </ul>
    <figure class="inline">{phone("screenshots/desktop.png", "Two windows side by side on the desktop")}{phone("screenshots/desktop-start.png", "The Start menu")}<figcaption>Windows side by side, and the Start menu.</figcaption></figure>

    {h(next(n), "files", "Files between Android and Linux")}
    <ul>
      <li><strong>Android → Linux:</strong> in any Android app, use <strong>Share</strong> or <strong>Open with</strong> and pick Tessera, then choose a Linux app. A copy goes into <code>From-Android</code> in your Linux home folder.</li>
      <li><strong>Linux → Android:</strong> links tapped in Linux apps open Android's Open with; files can be opened with <strong>Open in Android</strong>. Prefer links to stay in Linux? Turn off <em>Open links on the phone</em> in Settings.</li>
      <li><strong>The Files tab</strong> shows phone storage and the Linux system side by side: copy, move, compress, extract, edit text and change permissions.</li>
      <li><strong>Folders for an app:</strong> grant an app access to a phone folder (for example Pictures) in its permissions, and it appears inside the app's Linux home.</li>
    </ul>

    {h(next(n), "home", "Make it yours")}
    <p>Hold an empty spot on Tessera's home screen, or choose <strong>Customize home</strong> in any app's menu:</p>
    <ul>
      <li><strong>Edit layout:</strong> drag icons into your own order, kept per tab.</li>
      <li><strong>Home settings:</strong> icons per row, icon size, names on or off, sorting, hidden apps.</li>
      <li><strong>Icon shape and color:</strong> for every app or just one.</li>
      <li><strong>Widgets:</strong> App, Running apps, This phone and Quick command, on Tessera's home screen or your phone's.</li>
      <li><strong>Pin</strong> any Linux app to your phone's home screen from its menu.</li>
    </ul>

    {h(next(n), "terminal", "The terminal")}
    <p>Open <strong>Terminal</strong> from the bar at the bottom for a full Debian shell, with extra keys and pinch to zoom. <strong>Root shell</strong> is the same, as root inside Linux. For example:</p>
    <pre><code># in Root shell
apt update && apt install htop
htop</code></pre>
    <p>Anything you install with apt that has a desktop entry shows up in your apps automatically. Use <strong>Shortcuts</strong> to turn commands you use often into icons, and the <strong>config editor</strong> to edit .bashrc, apt sources or hosts without a terminal.</p>

    {h(next(n), "permissions", "Permissions")}
    <p>Every app runs in its own container and only gets what you grant it. Hold an app's icon to see and change its permissions: <strong>folders</strong> (read-only or not), <strong>network</strong>, <strong>sound</strong>, <strong>microphone</strong>, <strong>display</strong>, <strong>devices</strong> and <strong>root</strong>. Apps from the Store come with permissions that suit their category.</p>
    <div class="callout warn"><strong>How strict is it?</strong><p>In PRoot mode the limits are best-effort; a determined program can get around them. In chroot mode the kernel enforces them. Tessera tells you in the app which permissions each engine can enforce.</p></div>

    {h(next(n), "backup", "Back up and restore")}
    <p>In <strong>Setup</strong>, back up the whole Linux system (apps, Flatpak apps and your home folder) as one file, saved wherever Android's file picker reaches. After a reinstall or on a new phone, restore it from the same place instead of downloading everything again. PRoot and chroot each back up their own system.</p>

    {h(next(n), "updating", "Keep everything updated")}
    <ul>
      <li><strong>Tessera:</strong> once a day it checks for a new release and tells you what's new. Download the new APK and install it over the old one; your apps and Linux stay. Obtainium does this for you.</li>
      <li><strong>Flathub apps:</strong> the Installs page shows which have updates, with <strong>Update all</strong>.</li>
      <li><strong>Debian's programs:</strong> tap <strong>Update Linux</strong> on the Installs page, or run <code>apt update &amp;&amp; apt upgrade</code> in Root shell.</li>
    </ul>

    {h(next(n), "root", "With root: chroot mode")}
    <p>If your phone is rooted with <strong>Magisk</strong>, <strong>KernelSU</strong> (or a fork such as SukiSU) or <strong>APatch</strong>, pick <strong>chroot</strong> in Setup. Chroot mode is faster and enforces every permission with kernel namespaces and an unprivileged user. Grant Tessera root when your root manager asks; Setup explains what to do in each one.</p>
    <p>If you already use <a href="https://github.com/ravindu644/Droidspaces-OSS">Droidspaces</a>, you can pick one of its containers instead (Debian, Ubuntu, Kali, Mint and their family). It's experimental and less isolated than chroot mode.</p>
    <div class="callout info"><strong>Removing chroot mode completely</strong><p>Uninstalling Tessera leaves the chroot system behind. See <a href="faq.html#uninstall-chroot">how to remove everything</a>.</p></div>

    {h(next(n), "troubleshooting", "When something goes wrong")}
    <ol class="steps">
      <li><strong>Check the FAQ.</strong> The <a href="faq.html">FAQ</a> covers the common problems: apps stopping in the background, drawing glitches, installs failing.</li>
      <li><strong>Copy diagnostics.</strong> In Setup, tap <strong>Copy diagnostics</strong>. It puts what Tessera knows (the output of apps that just closed, your engine and phone) on your clipboard. Paste it into any AI assistant, or into a bug report. It never leaves your phone on its own.</li>
      <li><strong>Report it.</strong> <a href="{REPO}/issues/new">Open an issue on GitHub</a> with what you did, what happened, your phone and Android version, and the diagnostics.</li>
    </ol>
    <div class="cta" style="margin-top:48px">
      <h2>You're all set.</h2>
      <p>Questions this guide didn't answer are probably in the FAQ.</p>
      <div class="btn-row stack"><a class="btn primary" href="faq.html">{icon("help")}Read the FAQ</a><a class="btn" href="features.html">{icon("sparkles")}See all features</a></div>
    </div>
  </article>
</div>
"""
    jsonld = {
        "@context": "https://schema.org",
        "@type": "HowTo",
        "name": "How to run Linux desktop apps on Android with Tessera",
        "description": "Install Tessera, install Debian, and open your first Linux app on an Android phone.",
        "tool": [{"@type": "HowToTool", "name": "An arm64 Android phone with Android 7 or newer"}],
        "step": [
            {"@type": "HowToStep", "name": "Install Tessera", "text": "Download the Tessera APK from the latest GitHub release and install it, allowing installs from your browser.", "url": SITE + "guide.html#install-the-app"},
            {"@type": "HowToStep", "name": "Install Linux", "text": "Open Setup, pick an engine (PRoot without root) and tap Install to download Debian 13.", "url": SITE + "guide.html#install-linux"},
            {"@type": "HowToStep", "name": "Keep apps running", "text": "Let Setup lift Android's background process limit with root, or run the adb command it shows.", "url": SITE + "guide.html#background"},
            {"@type": "HowToStep", "name": "Install your first app", "text": "Open the Store, choose Debian or Flathub, install an app and tap its icon.", "url": SITE + "guide.html#first-app"},
        ],
    }
    page(file=out + "/guide.html", active="guide.html",
         title="Guide: getting started with Tessera",
         description="Step-by-step guide to Tessera: install the app and Debian, keep apps running, install apps from the Store or a file, use desktop mode, share files, permissions, backups, root and troubleshooting.",
         path="guide.html", body=body, jsonld=jsonld)
