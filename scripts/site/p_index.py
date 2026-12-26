from common import *

def build(out):
    I = icon
    body = f"""
<section class="hero">
  <div class="wrap hero-grid">
    <div>
      <span class="chip"><span class="dot"></span>New in <span data-latest-version>{FALLBACK_VERSION}</span>: updates without the terminal</span>
      <h1 style="margin-top:18px">Linux desktop apps, as <span class="tile">real Android apps.</span></h1>
      <p class="lead">Firefox, GIMP, VS Code, LibreOffice: all of Debian and 2,800+ Flathub apps on your phone. Each gets its own icon, window and Recents card, runs on the GPU and takes on your phone's colors. No terminal setup, no VNC, and no root needed.</p>
      <div class="btn-row stack">
        <a class="btn primary" href="download.html">{I("download")}Download for Android</a>
        <a class="btn" href="guide.html">{I("book")}Read the guide</a>
      </div>
      <div class="meta">
        <span>{I("check")}Free &amp; open source</span>
        <span>{I("check")}Android 7+ · arm64</span>
        <span>{I("check")}Root optional</span>
      </div>
    </div>
    <div class="hero-visual" aria-hidden="false">
      <div class="deco-tiles" aria-hidden="true"><i class="t1"></i><i class="t2"></i><i class="t3"></i><i class="ring"></i></div>
      {phone("screenshots/apps.png", "Tessera's home screen listing Linux apps such as Firefox, GIMP and LibreOffice")}
      {phone("screenshots/desktop.png", "Tessera's desktop mode with two Linux windows side by side")}
      {phone("screenshots/store-flathub.png", "The Store showing Flathub apps")}
    </div>
  </div>
</section>

<section style="padding-top:8px">
  <div class="wrap">
    <div class="stats">
      <div class="stat"><b data-downloads>12,000+</b><span>downloads</span></div>
      <div class="stat"><b>2,800+</b><span>Flathub apps (arm64)</span></div>
      <div class="stat"><b>~2,000</b><span>Debian desktop apps</span></div>
      <div class="stat"><b>OpenGL 4.6</b><span>and Vulkan on Snapdragon</span></div>
    </div>
  </div>
</section>

<section class="band">
  <div class="wrap">
    <div class="section-head center center-text reveal" style="text-align:center">
      <span class="eyebrow">Why Tessera</span>
      <h2>Linux on a phone used to mean a terminal and a VNC viewer.</h2>
      <p>Commands copied from a forum post, a whole desktop shrunk into a phone screen, starting over when something broke. Tessera turns all of that into an app launcher.</p>
    </div>
    <div class="bento">
      <div class="tile-card feature-big span-2 row-2 reveal">
        <div class="ic">{I("box")}</div>
        <h3>Flathub on a phone, no root</h3>
        <p>Flatpak normally needs bubblewrap, which needs user namespaces that Android kernels don't have, so <code style="background:#0b1612;color:#d5e6dc">flatpak run</code> can't work on a phone. Tessera runs Flathub apps anyway: Flatpak downloads them and Tessera builds each app's world itself. They get the same windows, theme, sound and GPU as every other app.</p>
        <p style="margin-top:12px">2,800+ arm64 apps, with screenshots, categories and one-tap installs, including VS Code and other Electron apps.</p>
        <a class="more" href="features.html#apps">Everything about apps</a>
      </div>
      <div class="tile-card gold reveal">
        <div class="ic">{I("palette")}</div>
        <h3>Your phone's colors</h3>
        <p>GTK, libadwaita, Qt, LibreOffice and Firefox take your wallpaper's Material You colors, and follow dark mode live.</p>
      </div>
      <div class="tile-card sky reveal">
        <div class="ic">{I("zap")}</div>
        <h3>On the GPU</h3>
        <p>Tessera's own Turnip + Zink build: OpenGL 4.6 and Vulkan on Adreno, with nothing to set up.</p>
      </div>
      <div class="tile-card reveal">
        <div class="ic">{I("window")}</div>
        <h3>One app, one window</h3>
        <p>Every Linux app, and every one of its windows, gets its own Recents card. Pin them to your home screen.</p>
      </div>
      <div class="tile-card ring reveal">
        <div class="ic">{I("lock")}</div>
        <h3>A sandbox per app</h3>
        <p>Folders, network, sound, USB and root are each granted per app. In chroot mode the kernel enforces them.</p>
      </div>
      <div class="tile-card sky reveal">
        <div class="ic">{I("desktop")}</div>
        <h3>A desktop, too</h3>
        <p>One tap for a whole Linux desktop: windows you move and snap, a dock and Start menu.</p>
      </div>
      <div class="tile-card gold reveal">
        <div class="ic">{I("terminal")}</div>
        <h3>A real shell</h3>
        <p>A full Debian terminal: apt, ssh, git, compilers, servers. Everything you'd use Termux for.</p>
      </div>
      <div class="tile-card reveal">
        <div class="ic">{I("cast")}</div>
        <h3>Cast to a TV</h3>
        <p>Send an app to a TV or monitor and use the phone as its trackpad.</p>
      </div>
      <div class="tile-card ring reveal">
        <div class="ic">{I("music")}</div>
        <h3>Media and microphone</h3>
        <p>Linux players on the lock screen and headset buttons; apps can record, USB interfaces included.</p>
      </div>
      <div class="tile-card span-2 reveal">
        <div class="ic">{I("file")}</div>
        <h3>Install anything: .deb, .flatpak, AppImage</h3>
        <p>For an app that's in neither store, tap its file. Tessera installs it, gives it an icon and permissions, and lists it with your other apps.</p>
        <a class="more" href="guide.html#install-from-a-file">How to install from a file</a>
      </div>
      <div class="tile-card gold reveal">
        <div class="ic">{I("archive")}</div>
        <h3>Back up and restore</h3>
        <p>The whole Linux system, apps and home folder in one file.</p>
      </div>
      <div class="tile-card sky reveal">
        <div class="ic">{I("link")}</div>
        <h3>Open with, both ways</h3>
        <p>Share from Android to a Linux app, and open links from Linux on the phone.</p>
      </div>
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="section-head reveal">
      <span class="eyebrow">What's new in <span data-latest-version>{FALLBACK_VERSION}</span></span>
      <h2>Shaped by the people who use it.</h2>
      <p>Most of this release came from community reports and requests. <a href="changelog.html">Read the full changelog</a>.</p>
    </div>
    <div class="news">
      <div class="news-card reveal"><span class="chip"><span class="dot"></span>Updates</span><h3 style="margin-top:12px">Update without the terminal</h3><p>Installs shows which Flathub apps have a newer version, with <strong>Update all</strong>, and <strong>Update Linux</strong> for Debian's own programs.</p></div>
      <div class="news-card reveal"><span class="chip gold"><span class="dot"></span>Home screen</span><h3 style="margin-top:12px">Your icons, your shapes</h3><p>Pick the icons' shape for every app or just one, alongside layouts, colors and widgets.</p></div>
      <div class="news-card reveal"><span class="chip sky"><span class="dot"></span>Desktop</span><h3 style="margin-top:12px">A desktop that fits you</h3><p>Title bars in three sizes, a dock that hides while windows are open, and sizes for the Start menu and dock.</p></div>
      <div class="news-card reveal"><span class="chip sky"><span class="dot"></span>Display</span><h3 style="margin-top:12px">True full screen</h3><p>An app that goes full screen hides the phone's bars, and any app can be set to always open full screen.</p></div>
      <div class="news-card reveal"><span class="chip"><span class="dot"></span>Input</span><h3 style="margin-top:12px">Back and keyboard, per app</h3><p>Choose what Back does (the keyboard, Esc, or Android's Back) and whether the keyboard opens by itself.</p></div>
      <div class="news-card reveal"><span class="chip gold"><span class="dot"></span>Language</span><h3 style="margin-top:12px">Your time zone and language</h3><p>Linux apps get the phone's time zone and language, and right-to-left languages are supported throughout.</p></div>
    </div>
  </div>
</section>

<section class="band">
  <div class="wrap">
    <div class="showcase reveal">
      <div class="copy">
        <span class="chip"><span class="dot"></span>Android integration</span>
        <h2 style="margin-top:14px">Every Linux app is a real Android app.</h2>
        <ul>
          <li><strong>Its own window and Recents card</strong>, named and with its icon. Swipe the card away to close the app.</li>
          <li><strong>A card per window</strong>: a browser's second window or a settings dialog gets its own, so switching works like Android.</li>
          <li><strong>The keyboard opens by itself</strong> in text fields, the clipboard works both ways, and sound plays through Android.</li>
          <li><strong>Open with and Share</strong> in both directions: send a photo to a Linux app, or open a link from Linux in an Android app.</li>
          <li><strong>Media controls</strong>: Linux players show on the lock screen and respond to headset buttons.</li>
        </ul>
      </div>
      <div class="pics">
        <figure>{phone("screenshots/panel.png", "The window panel open over LibreOffice")}<figcaption>The side panel: right click, Esc, Tab, scale</figcaption></figure>
        <figure>{phone("screenshots/scale.png", "Dragging the Scale slider to resize an app live")}<figcaption>Live scaling, kept per app</figcaption></figure>
      </div>
    </div>

    <div class="showcase flip gold reveal">
      <div class="copy">
        <span class="chip gold"><span class="dot"></span>Theming</span>
        <h2 style="margin-top:14px">Linux apps in your phone's colors.</h2>
        <p class="muted">Linux apps usually look like a 2010 desktop on a phone. Tessera themes them with your wallpaper's Material You colors and follows dark mode live: switch Android to dark and every open Linux app turns dark within seconds.</p>
        <ul>
          <li><strong>GTK 3, GTK 4 / libadwaita, Qt, LibreOffice, Firefox</strong> and Chromium apps.</li>
          <li><strong>A white, rounded pointer</strong> (Bibata) instead of X's sharp black arrow.</li>
          <li><strong>Per app</strong>: leave any app out from its <em>Look and graphics</em> menu.</li>
        </ul>
        <p class="small muted">Drag the slider to compare before and after.</p>
      </div>
      <div class="pics">
        <figure>
          <div class="ba" style="--split:50%">
            <img src="look/before/nemo-dark.png" alt="The Nemo file manager without Tessera's theme" loading="lazy">
            <img class="after" src="look/after/nemo-dark.png" alt="The Nemo file manager with Tessera's Material You theme" loading="lazy">
            <span class="lbl l">Before</span><span class="lbl r">Tessera</span>
            <div class="handle"></div>
            <input type="range" min="0" max="100" value="50" aria-label="Compare before and after theming">
          </div>
          <figcaption>Nemo, in dark mode</figcaption>
        </figure>
        <figure>
          <div class="ba" style="--split:50%">
            <img src="look/before/libreoffice-impress-dark.png" alt="LibreOffice Impress without Tessera's theme" loading="lazy">
            <img class="after" src="look/after/libreoffice-impress-dark.png" alt="LibreOffice Impress with Tessera's theme" loading="lazy">
            <span class="lbl l">Before</span><span class="lbl r">Tessera</span>
            <div class="handle"></div>
            <input type="range" min="0" max="100" value="50" aria-label="Compare before and after theming">
          </div>
          <figcaption>LibreOffice Impress</figcaption>
        </figure>
      </div>
    </div>

    <div class="showcase sky reveal">
      <div class="copy">
        <span class="chip sky"><span class="dot"></span>Desktop mode</span>
        <h2 style="margin-top:14px">A whole desktop, when you want one.</h2>
        <ul>
          <li>Windows that move, snap to half the screen and minimize, with title bars in your colors and buttons sized for fingers.</li>
          <li>A floating dock with a Start menu, search, a button per open window and the clock. It can hide itself while you work.</li>
          <li>Shortcuts and files on the desktop, a full file manager, and Flathub apps inside too.</li>
          <li>Works with a mouse: in Touchpad mode the pointer drives the Start menu and overview.</li>
        </ul>
        <a class="btn small" href="guide.html#desktop">Try desktop mode</a>
      </div>
      <div class="pics">
        <figure>{phone("screenshots/desktop.png", "Two windows side by side on Tessera's desktop")}<figcaption>Windows side by side</figcaption></figure>
        <figure>{phone("screenshots/desktop-start.png", "The desktop's Start menu")}<figcaption>The Start menu</figcaption></figure>
      </div>
    </div>

    <div class="showcase flip reveal">
      <div class="copy">
        <span class="chip"><span class="dot"></span>Privacy &amp; control</span>
        <h2 style="margin-top:14px">Every app in its own sandbox.</h2>
        <p class="muted">Each app runs in a container that gets only what you grant it: specific folders (read-only or not), network, sound, microphone, a display and devices. You change them from the app's page, like Android permissions.</p>
        <ul>
          <li><strong>PRoot</strong> works on any phone, without root. Its limits are best-effort.</li>
          <li><strong>Chroot</strong> (Magisk, KernelSU, SukiSU, APatch) enforces every permission with kernel namespaces, and runs faster.</li>
          <li><strong>Droidspaces</strong> <span class="badge">experimental</span> runs apps in Linux containers you already have.</li>
        </ul>
      </div>
      <div class="pics">
        <figure>{phone("screenshots/setup.png", "Setup, choosing between PRoot and chroot")}<figcaption>Pick an engine</figcaption></figure>
        <figure>{phone("screenshots/desktop-sheet.png", "An app's sheet with its permissions")}<figcaption>Permissions per app</figcaption></figure>
      </div>
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="section-head reveal">
      <span class="eyebrow">Gallery</span>
      <h2>See it on a phone.</h2>
      <p>Real screenshots, taken on a phone. <a href="https://github.com/daryan044/tessera-linux/releases/download/v0.4.0/tessera-demo.mp4">Watch the 1-minute demo video</a>.</p>
    </div>
    <div class="gallery" tabindex="0" aria-label="Screenshots, scroll sideways">
      <figure>{phone("screenshots/apps.png", "Your Linux apps, with search and the desktop button")}<figcaption>Your Linux apps</figcaption></figure>
      <figure>{phone("screenshots/store-flathub.png", "The Store switched to Flathub")}<figcaption>Debian or Flathub, one switch</figcaption></figure>
      <figure>{phone("screenshots/store-app.png", "A Flathub app's page with an install button")}<figcaption>One tap to install</figcaption></figure>
      <figure>{phone("screenshots/desktop.png", "Windows side by side on the desktop")}<figcaption>Desktop mode</figcaption></figure>
      <figure>{phone("screenshots/desktop-files.png", "A file manager maximized on the desktop")}<figcaption>Too big for the phone? Maximized</figcaption></figure>
      <figure>{phone("screenshots/files.png", "Tessera's file manager")}<figcaption>Files: Android and Linux</figcaption></figure>
      <figure>{phone("screenshots/tasks.png", "The task manager with CPU and memory per app")}<figcaption>Task manager</figcaption></figure>
      <figure>{phone("look/after/gimp-dark.png", "GIMP running on the phone, themed")}<figcaption>GIMP</figcaption></figure>
      <figure>{phone("look/after/firefox-esr-dark.png", "Firefox running on the phone")}<figcaption>Firefox</figcaption></figure>
    </div>
  </div>
</section>

<section class="band">
  <div class="wrap">
    <div class="section-head reveal">
      <span class="eyebrow">Compared</span>
      <h2>Termux, AnLinux and Andronix in one app.</h2>
      <p>Anything you'd do in a Termux session or an Andronix distro, you can do in Tessera's terminal, with the same Linux underneath. What it doesn't copy is Termux's own add-ons, such as Termux:API.</p>
    </div>
    <div class="table-wrap reveal">
      <table>
        <thead><tr><th></th><th>Termux</th><th>AnLinux / Andronix</th><th class="us">Tessera</th></tr></thead>
        <tbody>
          <tr><td>Terminal with a real shell</td><td class="yes">Yes</td><td>Through Termux</td><td class="us yes">Built in, with extra keys</td></tr>
          <tr><td>Full Linux distro (Debian, glibc)</td><td class="no">Its own packages</td><td>By script, in PRoot</td><td class="us yes">One tap: PRoot, chroot or Droidspaces</td></tr>
          <tr><td>No root needed</td><td class="yes">Yes</td><td class="yes">Yes</td><td class="us yes">Yes</td></tr>
          <tr><td>Real chroot, kernel-enforced sandboxes</td><td class="no">No</td><td>Partly</td><td class="us yes">Yes</td></tr>
          <tr><td>GUI apps</td><td>X11 add-on</td><td>A whole desktop over VNC</td><td class="us yes">Each app in its own Android window</td></tr>
          <tr><td>GPU acceleration</td><td>Manual setup</td><td class="no">No</td><td class="us yes">OpenGL 4.6 + Vulkan, built in</td></tr>
          <tr><td>Flathub apps</td><td class="no">No</td><td class="no">No</td><td class="us yes">Yes</td></tr>
          <tr><td>App store, permissions per app</td><td class="no">No</td><td class="no">No</td><td class="us yes">Yes</td></tr>
        </tbody>
      </table>
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="section-head center reveal" style="text-align:center">
      <span class="eyebrow">Get started</span>
      <h2>Up and running in three steps.</h2>
    </div>
    <div class="bento" style="margin-bottom:28px">
      <div class="tile-card span-2 reveal"><div class="ic" style="font-family:var(--font-display);font-weight:800">1</div><h3>Install the app</h3><p>Download the APK and open it. Android asks to allow installs from your browser: allow it. Or add Tessera to Obtainium for automatic updates.</p></div>
      <div class="tile-card gold reveal"><div class="ic" style="font-family:var(--font-display);font-weight:800">2</div><h3>Install Debian</h3><p>Open <strong>Setup</strong> and tap Install. It takes a few GB of space.</p></div>
      <div class="tile-card sky reveal"><div class="ic" style="font-family:var(--font-display);font-weight:800">3</div><h3>Pick apps</h3><p>Open the <strong>Store</strong>, install an app and tap it. That's it.</p></div>
    </div>
    <div class="cta reveal">
      <h2>Put a Linux desktop in your pocket.</h2>
      <p>Free, open source and in active development. Version <span data-latest-version>{FALLBACK_VERSION}</span> (alpha), for Android 7 and newer.</p>
      <div class="btn-row stack">
        <a class="btn primary" href="download.html">{I("download")}Download Tessera</a>
        <a class="btn" href="{OBTAINIUM}">{I("refresh")}Get it on Obtainium</a>
        <a class="btn" href="{REPO}">{I("github")}Star on GitHub</a>
      </div>
    </div>
  </div>
</section>
"""
    jsonld = {
        "@context": "https://schema.org",
        "@type": "SoftwareApplication",
        "name": "Tessera",
        "alternateName": "tessera-linux",
        "operatingSystem": "Android 7+",
        "applicationCategory": "UtilitiesApplication",
        "description": "Runs Linux desktop apps (Debian and Flathub) on Android as real Android apps, with GPU acceleration, a desktop mode and Material You theming.",
        "url": SITE,
        "downloadUrl": RELEASES,
        "softwareVersion": FALLBACK_VERSION,
        "license": "https://www.gnu.org/licenses/gpl-3.0.html",
        "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"},
        "author": {"@type": "Person", "name": "Daryan Kamaran Karim", "url": "https://daryandev.me/"},
        "codeRepository": REPO,
        "screenshot": [SITE + "screenshots/apps.png", SITE + "screenshots/desktop.png", SITE + "screenshots/store-flathub.png"],
    }
    page(file=out + "/index.html", active="index.html",
         title="Tessera: run Linux desktop apps on Android",
         description="Tessera runs Linux desktop apps on Android as real Android apps: Debian and 2,800+ Flathub apps without root, GPU acceleration (OpenGL 4.6, Vulkan), Material You theming and a full desktop mode. Free and open source.",
         path="", body=body, jsonld=jsonld)
