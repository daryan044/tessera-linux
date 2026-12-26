from common import *

def download(out):
    I = icon
    body = f"""
<div class="wrap page-hero">
  <span class="eyebrow">Download</span>
  <h1>Get Tessera.</h1>
  <p class="lead">Free and open source. Built by GitHub Actions from the public source code for every release.</p>
</div>
<div class="wrap" style="padding-bottom:24px">
  <div class="dl-card">
    <div>
      <span class="chip"><span class="dot"></span>Latest release · alpha</span>
      <p class="ver">Tessera <span data-latest-version>{FALLBACK_VERSION}</span></p>
      <p class="muted">Released <span data-latest-date>December 13, 2026</span> · <a href="changelog.html">What's new</a></p>
      <div class="btn-row stack" style="margin-top:20px">
        <a class="btn primary" data-latest-apk href="{RELEASES}">{I("download")}Download APK <span class="small" data-apk-size style="opacity:.8"></span></a>
        <a class="btn" href="{OBTAINIUM}">{I("refresh")}Get it on Obtainium</a>
      </div>
      <p class="small muted" style="margin-top:14px">The button downloads the newest release's APK. Everything else, including older versions and the source code, is on <a href="{REPO}/releases">GitHub Releases</a>.</p>
    </div>
    <div>
      <h3>Requirements</h3>
      <ul class="req">
        <li>{I("android")}<span><strong>Android 7 or newer</strong></span></li>
        <li>{I("cpu")}<span><strong>A 64-bit (arm64) phone.</strong> 32-bit ARM and x86_64 builds exist but are untested.</span></li>
        <li>{I("archive")}<span><strong>A few GB of free storage</strong> for Debian and your apps.</span></li>
        <li>{I("zap")}<span><strong>A Snapdragon (Adreno) GPU</strong> for GPU acceleration. Optional.</span></li>
        <li>{I("lock")}<span><strong>Root is optional.</strong> It adds chroot mode.</span></li>
      </ul>
    </div>
  </div>
</div>

<section>
  <div class="wrap">
    <div class="section-head"><h2>Install in three steps.</h2></div>
    <div class="bento">
      <div class="tile-card reveal"><div class="ic" style="font-family:var(--font-display);font-weight:800">1</div><h3>Download</h3><p>Tap <strong>Download APK</strong> on your phone. The file is <code>tessera-v….apk</code>.</p></div>
      <div class="tile-card gold reveal"><div class="ic" style="font-family:var(--font-display);font-weight:800">2</div><h3>Install</h3><p>Open the file. Allow installs from your browser when Android asks, then tap <strong>Install</strong>.</p></div>
      <div class="tile-card sky reveal"><div class="ic" style="font-family:var(--font-display);font-weight:800">3</div><h3>Set up</h3><p>Open Tessera → <strong>Setup</strong> → install Debian, then pick apps in the <strong>Store</strong>.</p></div>
      <div class="tile-card ring reveal"><div class="ic">{I("book")}</div><h3>Need more?</h3><p>The guide covers every step, with screenshots.</p><a class="more" href="guide.html">Open the guide</a></div>
    </div>
  </div>
</section>

<section class="band">
  <div class="wrap">
    <div class="section-head"><h2>Other ways to get it.</h2></div>
    <div class="options">
      <div class="tile-card"><div class="ic">{I("refresh")}</div><h3>Obtainium</h3><p>Installs each new release from GitHub automatically. Add this repository's URL, or use the button.</p><a class="more" href="{OBTAINIUM}">Add to Obtainium</a></div>
      <div class="tile-card gold"><div class="ic">{I("box")}</div><h3>F-Droid</h3><p>In preparation: the listing and build recipe are ready. F-Droid signs with its own key, so its build and this one can't update over each other.</p><a class="more" href="{REPO}/blob/main/docs/fdroid/README.md">Status</a></div>
      <div class="tile-card sky"><div class="ic">{I("terminal")}</div><h3>Build it yourself</h3><p>JDK 17 and the Android SDK with NDK. The native parts need a Linux host (WSL is fine) once.</p><a class="more" href="{REPO}#building">Build instructions</a></div>
    </div>
  </div>
</section>

<section>
  <div class="wrap" style="max-width:860px">
    <div class="section-head"><h2>Good to know.</h2></div>
    <details class="qa"><summary>Why isn't it on Google Play?</summary><div class="a"><p>Play requires a newer target API level, and those forbid running programs from app storage, which is where Linux lives. Termux makes the same trade-off. <a href="faq.html#google-play">More</a></p></div></details>
    <details class="qa"><summary>Updating from an older version</summary><div class="a"><p>Install the new APK over the old one. Your apps and Linux stay. Tessera also tells you when a new release is out.</p></div></details>
    <details class="qa"><summary>"App not installed" when updating</summary><div class="a"><p>The installed copy was signed with a different key (for example a build from a pull request, or a future F-Droid build). Back up in Setup, uninstall it, install this one, and restore.</p></div></details>
    <details class="qa"><summary>Is it safe to install?</summary><div class="a"><p>Its code is public, and releases are built from it by GitHub Actions. It has no ads or analytics. See <a href="privacy.html">privacy</a> for everything it connects to.</p></div></details>
  </div>
</section>
"""
    page(file=out + "/download.html", active="download.html",
         title="Download Tessera for Android",
         description="Download the latest Tessera APK for Android: Linux desktop apps on your phone. Requirements, install steps, Obtainium, F-Droid status and building from source.",
         path="download.html", body=body)


def changelog(out):
    body = f"""
<div class="wrap page-hero" style="max-width:860px">
  <span class="eyebrow">Changelog</span>
  <h1>What's new.</h1>
  <p class="lead">Every release, straight from <a href="{REPO}/releases">GitHub Releases</a>. Most changes come from people's reports and requests, and they're credited next to what they asked for.</p>
</div>
<div class="wrap" style="max-width:860px;padding-bottom:64px">
  <div id="releases" aria-live="polite">
    <div class="skeleton"></div><div class="skeleton"></div><div class="skeleton"></div>
  </div>
  <noscript><p>The changelog needs JavaScript. Read it on <a href="{REPO}/releases">GitHub Releases</a>.</p></noscript>
</div>
"""
    extra = """<script src="https://cdnjs.cloudflare.com/ajax/libs/marked/12.0.2/marked.min.js" defer></script>
<script src="https://cdnjs.cloudflare.com/ajax/libs/dompurify/3.1.6/purify.min.js" defer></script>
<script defer>
window.addEventListener("DOMContentLoaded", () => {
  const box = document.getElementById("releases");
  const esc = (s) => s.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
  const fail = () => { box.innerHTML = '<div class="callout warn"><strong>Couldn\\'t load the releases.</strong><p>GitHub may be busy. Read them on <a href="https://github.com/daryan044/tessera-linux/releases">GitHub Releases</a>.</p></div>'; };
  const render = (md) => {
    // Drop each release's repeated "New here? Install in 3 steps" block; the download page has it.
    md = md.replace(/## New here\\?[\\s\\S]*?(?=\\n---|\\n### |\\n## (?!New here))/i, "").replace(/^\\s*---\\s*$/m, "");
    // Link issue numbers and @mentions.
    md = md.replace(/(^|[\\s(])#(\\d+)\\b/g, '$1[#$2](https://github.com/daryan044/tessera-linux/issues/$2)')
           .replace(/(^|[\\s(])@([A-Za-z0-9-]+)\\b/g, '$1[@$2](https://github.com/$2)');
    const html = window.marked ? marked.parse(md) : "<pre>" + esc(md) + "</pre>";
    return window.DOMPurify ? DOMPurify.sanitize(html) : esc(md);
  };
  (window.TesseraReleases ? window.TesseraReleases() : Promise.reject()).then((list) => {
    if (!list.length) return fail();
    box.innerHTML = "";
    list.forEach((r, i) => {
      const el = document.createElement("article");
      el.className = "release" + (i > 0 ? " collapsed" : "");
      el.id = r.tag;
      const date = new Date(r.date).toLocaleDateString(undefined, { year: "numeric", month: "long", day: "numeric" });
      el.innerHTML = `<header><h2>${esc(r.tag)}</h2>${i === 0 ? '<span class="chip"><span class="dot"></span>Latest</span>' : ""}<span class="date">${date}</span><a class="small" href="${esc(r.url)}">On GitHub</a></header><div class="body">${render(r.body)}</div>`;
      if (i > 0) {
        const b = document.createElement("button");
        b.className = "btn small expand"; b.type = "button"; b.textContent = "Show all";
        b.addEventListener("click", () => { el.classList.remove("collapsed"); b.remove(); });
        el.appendChild(b);
      }
      el.querySelectorAll("a").forEach((a) => { if (a.host !== location.host) a.rel = "noopener"; });
      box.appendChild(el);
    });
    if (location.hash) document.getElementById(location.hash.slice(1))?.scrollIntoView();
  }).catch(fail);
});
</script>
"""
    page(file=out + "/changelog.html", active="changelog.html",
         title="Changelog · Tessera",
         description="Every Tessera release and what changed, from GitHub Releases.",
         path="changelog.html", body=body, extra_tail=extra)


def privacy(out):
    body = f"""
<div class="wrap page-hero">
  <span class="eyebrow">Privacy</span>
  <h1>Privacy.</h1>
  <p class="lead">Tessera has no account, no ads and no analytics. Here's everything it connects to, and why.</p>
</div>
<div class="wrap prose">
  <h2>What the app connects to</h2>
  <p>Only what's needed to do what you ask, plus one optional update check:</p>
  <ul>
    <li><strong>Docker Hub</strong> (registry-1.docker.io, auth.docker.io): to download the Debian system when you install Linux. Tessera checks it against its published digest.</li>
    <li><strong>Debian's mirrors</strong> (deb.debian.org), and <strong>Ubuntu's</strong> for Ubuntu-based Droidspaces containers: the app catalog, and the packages you install.</li>
    <li><strong>Flathub</strong> (flathub.org, dl.flathub.org): the Flathub catalog, screenshots, and the apps you install from it.</li>
    <li><strong>GitHub</strong> (api.github.com): once a day, to check whether there's a newer Tessera release. Nothing is downloaded or installed by itself, and you can turn the check off.</li>
    <li><strong>Claude Code</strong>, only if you open the Claude Code shortcut: it installs itself on first run and works like it does anywhere else, under Anthropic's terms. It's optional.</li>
  </ul>
  <p>The Linux apps you run connect to whatever they normally connect to, if you give them the network permission.</p>

  <h2>What stays on your phone</h2>
  <ul>
    <li><strong>Diagnostics.</strong> Tessera keeps the output of recently closed apps so that it, or an assistant you choose, can explain failures. It never leaves the phone on its own: you copy it yourself with Setup → Copy diagnostics. It names your apps and folders, so check before posting it publicly. You can turn this off in Setup.</li>
    <li><strong>Backups</strong> are saved where you choose, with Android's file picker.</li>
    <li><strong>Your files and Linux system</strong> live on the phone. Tessera has no server.</li>
  </ul>

  <h2>Android permissions</h2>
  <p>Tessera asks Android for: network access (downloads), storage (your files in Linux apps), the microphone (only for Linux apps you grant it to, and only while one records), Bluetooth (the phone as a PC trackpad), and a foreground service with a wake lock (keeping apps running). That's the whole list. USB devices are requested one by one, when you give one to an app.</p>

  <h2>This website</h2>
  <p>This site counts visits with <a href="https://www.goatcounter.com/">GoatCounter</a>, which sets no cookies and doesn't track you across sites. Fonts load from Google Fonts. The download button, version number and changelog are fetched from GitHub's public API in your browser. The site is hosted on GitHub Pages.</p>

  <h2>Questions</h2>
  <p>Tessera is open source, so you can check all of this in <a href="{REPO}">the code</a>. Questions go to <a href="{REPO}/issues">GitHub issues</a>.</p>
  <p class="small muted">Last updated: December 2026.</p>
</div>
"""
    page(file=out + "/privacy.html", active="privacy.html",
         title="Privacy · Tessera",
         description="What Tessera connects to and what stays on your phone: no account, no ads, no analytics.",
         path="privacy.html", body=body)


def notfound(out):
    base = "/tessera-linux/"
    body = f"""
<div class="wrap page-hero center" style="text-align:center;padding-bottom:96px">
  <div class="deco-tiles" aria-hidden="true" style="position:relative;height:120px;max-width:260px;margin:0 auto 12px"><i class="t1" style="left:20px;top:10px"></i><i class="t2" style="right:40px;bottom:0"></i><i class="ring" style="left:120px;top:0;bottom:auto"></i></div>
  <span class="eyebrow">404</span>
  <h1>This tile is missing.</h1>
  <p class="lead" style="margin:0 auto 24px">The page you're looking for isn't here. It may have moved when the site was redesigned.</p>
  <div class="btn-row stack" style="justify-content:center">
    <a class="btn primary" href="{base}">Home</a>
    <a class="btn" href="{base}guide.html">Guide</a>
    <a class="btn" href="{base}faq.html">FAQ</a>
  </div>
</div>
"""
    page(file=out + "/404.html", active="", base=base,
         title="Page not found · Tessera", description="This page doesn't exist.",
         path="404.html", body=body,
         extra_head='<meta name="robots" content="noindex">\n')
