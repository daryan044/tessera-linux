"""Shared chrome for the Tessera site. Writes plain static HTML into docs/."""
import json

SITE = "https://daryandev.me/tessera-linux/"
REPO = "https://github.com/daryan044/tessera-linux"
RELEASES = REPO + "/releases/latest"
OBTAINIUM = "https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/daryan044/tessera-linux"
FALLBACK_VERSION = "0.9.0"

_P = 'viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"'
ICONS = {
    "download": '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 21h14"/>',
    "github": '<path d="M9 19c-4.3 1.4-4.3-2.5-6-3m12 5v-3.5c0-1 .1-1.4-.5-2 2.8-.3 5.5-1.4 5.5-6a4.6 4.6 0 0 0-1.3-3.2 4.2 4.2 0 0 0-.1-3.2s-1.1-.3-3.5 1.3a12.3 12.3 0 0 0-6.2 0C6.5 2.8 5.4 3.1 5.4 3.1a4.2 4.2 0 0 0-.1 3.2A4.6 4.6 0 0 0 4 9.5c0 4.6 2.7 5.7 5.5 6-.6.6-.6 1.2-.5 2V21"/>',
    "check": '<path d="M20 6 9 17l-5-5"/>',
    "menu": '<path d="M4 7h16M4 12h16M4 17h16"/>',
    "box": '<path d="M21 8 12 3 3 8v8l9 5 9-5z"/><path d="m3 8 9 5 9-5M12 13v8"/>',
    "palette": '<circle cx="13.5" cy="6.5" r="1"/><circle cx="17.5" cy="10.5" r="1"/><circle cx="8.5" cy="7.5" r="1"/><circle cx="6.5" cy="12.5" r="1"/><path d="M12 2a10 10 0 0 0 0 20c1 0 1.7-.8 1.7-1.7 0-.4-.2-.8-.4-1.1-.3-.3-.4-.7-.4-1.1 0-.9.8-1.7 1.7-1.7H16a6 6 0 0 0 6-6c0-4.9-4.5-8.4-10-8.4z"/>',
    "cpu": '<rect x="5" y="5" width="14" height="14" rx="2"/><rect x="9" y="9" width="6" height="6"/><path d="M9 2v3M15 2v3M9 19v3M15 19v3M2 9h3M2 15h3M19 9h3M19 15h3"/>',
    "window": '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 9h18"/><circle cx="7" cy="6.5" r=".5"/><circle cx="9.5" cy="6.5" r=".5"/>',
    "lock": '<rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>',
    "desktop": '<rect x="2" y="4" width="20" height="13" rx="2"/><path d="M8 21h8M12 17v4"/>',
    "terminal": '<path d="m5 8 4 4-4 4M12 17h7"/><rect x="2" y="3" width="20" height="18" rx="2"/>',
    "file": '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5"/>',
    "music": '<path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/>',
    "usb": '<circle cx="12" cy="19" r="2"/><path d="M12 17V3M8 7l4-4 4 4M7 11v2l5 3M17 9v3l-5 3"/>',
    "cast": '<path d="M2 16a5 5 0 0 1 5 5M2 12a9 9 0 0 1 9 9M2 8V6a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-6"/><path d="M2 20h.01"/>',
    "mouse": '<rect x="6" y="3" width="12" height="18" rx="6"/><path d="M12 7v4"/>',
    "keyboard": '<rect x="2" y="6" width="20" height="12" rx="2"/><path d="M6 10h.01M10 10h.01M14 10h.01M18 10h.01M7 14h10"/>',
    "sparkles": '<path d="M12 3l1.8 4.7L18.5 9.5l-4.7 1.8L12 16l-1.8-4.7L5.5 9.5l4.7-1.8z"/><path d="M19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8z"/>',
    "shield": '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
    "refresh": '<path d="M21 12a9 9 0 0 1-15.5 6.2L3 16M3 12A9 9 0 0 1 18.5 5.8L21 8"/><path d="M21 3v5h-5M3 21v-5h5"/>',
    "search": '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
    "grid": '<rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><circle cx="17.5" cy="17.5" r="3.5"/>',
    "archive": '<rect x="2" y="4" width="20" height="5" rx="1"/><path d="M4 9v10a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9M10 13h4"/>',
    "link": '<path d="M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7"/><path d="M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7"/>',
    "android": '<path d="M5 16V9a7 7 0 0 1 14 0v7z"/><path d="M5 16h14v2a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2zM8 3l1.5 2.5M16 3l-1.5 2.5"/><circle cx="9.5" cy="10" r=".5"/><circle cx="14.5" cy="10" r=".5"/>',
    "game": '<rect x="2" y="7" width="20" height="11" rx="5"/><path d="M7 11v3M5.5 12.5h3"/><circle cx="16" cy="11.5" r=".6"/><circle cx="18" cy="13.5" r=".6"/>',
    "help": '<circle cx="12" cy="12" r="10"/><path d="M9.1 9a3 3 0 0 1 5.8 1c0 2-3 3-3 3M12 17h.01"/>',
    "book": '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20V3H6.5A2.5 2.5 0 0 0 4 5.5z"/><path d="M4 19.5A2.5 2.5 0 0 0 6.5 22H20v-5"/>',
    "globe": '<circle cx="12" cy="12" r="10"/><path d="M2 12h20M12 2a15 15 0 0 1 0 20M12 2a15 15 0 0 0 0 20"/>',
    "mic": '<rect x="9" y="2" width="6" height="12" rx="3"/><path d="M5 10a7 7 0 0 0 14 0M12 17v5"/>',
    "layers": '<path d="m12 2 10 5-10 5L2 7z"/><path d="m2 17 10 5 10-5M2 12l10 5 10-5"/>',
    "zap": '<path d="M13 2 3 14h9l-1 8 10-12h-9z"/>',
    "heart": '<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8z"/>',
    "bug": '<rect x="8" y="6" width="8" height="14" rx="4"/><path d="M19 7l-3 2M5 7l3 2M19 19l-3-2M5 19l3-2M20 13h-4M4 13h4M10 4l1 2M14 4l-1 2"/>',
}

def icon(name):
    return f'<svg {_P}>{ICONS[name]}</svg>'

NAV = [
    ("features.html", "Features"),
    ("guide.html", "Guide"),
    ("faq.html", "FAQ"),
    ("changelog.html", "Changelog"),
]

def head(*, title, description, path, base="", extra_head="", jsonld=None, og_image="screenshots/desktop.png"):
    url = SITE + path
    ld = ""
    if jsonld:
        for block in (jsonld if isinstance(jsonld, list) else [jsonld]):
            ld += '<script type="application/ld+json">\n' + json.dumps(block, indent=1, ensure_ascii=False) + "\n</script>\n"
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
<meta name="description" content="{description}">
<link rel="canonical" href="{url}">
<link rel="icon" href="{base}tessera-icon.png">
<link rel="apple-touch-icon" href="{base}tessera-icon.png">
<meta name="theme-color" content="#12201b">
<meta property="og:type" content="website">
<meta property="og:site_name" content="Tessera">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{description}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{SITE}{og_image}">
<meta name="twitter:card" content="summary_large_image">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,600;12..96,700;12..96,800&family=Figtree:wght@400;500;600;700&family=JetBrains+Mono:wght@400;500&display=swap">
<link rel="stylesheet" href="{base}assets/site.css">
<script>try{{var t=localStorage.getItem("theme");if(t==="light"||t==="dark")document.documentElement.dataset.theme=t}}catch(e){{}}</script>
{ld}{extra_head}</head>
<body>
<a class="skip" href="#main">Skip to content</a>
"""

def header(active, base=""):
    links = "".join(
        f'<a href="{base}{href}"{" aria-current=\"page\"" if href == active else ""}>{label}</a>'
        for href, label in NAV
    )
    home = base or "./"
    items = [(home, "Home", "index.html")] + [(base + h, l, h) for h, l in NAV] + [(base + "download.html", "Download", "download.html")]
    mobile = "".join(
        f'<a href="{href}"{" aria-current=\"page\"" if key == active else ""}>{label}</a>'
        for href, label, key in items
    )
    return f"""<header class="site-header">
  <div class="wrap">
    <a class="brand" href="{home}"><img src="{base}tessera-icon.png" alt="" width="34" height="34">Tessera</a>
    <nav class="nav-links" aria-label="Main">{links}</nav>
    <a class="btn primary small nav-cta" href="{base}download.html">{icon("download")}Download</a>
    <a class="icon-btn" href="{REPO}" aria-label="Tessera on GitHub">{icon("github")}</a>
    <button class="icon-btn" type="button" data-theme-toggle aria-label="Switch theme"></button>
    <button class="icon-btn menu-btn" type="button" data-menu-toggle aria-expanded="false" aria-controls="mobile-nav" aria-label="Menu">{icon("menu")}</button>
  </div>
  <nav class="mobile-nav" id="mobile-nav" aria-label="Main">{mobile}</nav>
</header>
"""

def footer(base=""):
    home = base or "./"
    return f"""<footer class="site-footer">
  <div class="wrap">
    <div class="footer-grid">
      <div class="about">
        <a class="brand" href="{home}"><img src="{base}tessera-icon.png" alt="" width="34" height="34">Tessera</a>
        <p>Linux desktop apps on Android, each in its own window. Free and open source under the GPLv3.</p>
      </div>
      <div>
        <h3>Product</h3>
        <ul>
          <li><a href="{base}features.html">Features</a></li>
          <li><a href="{base}download.html">Download</a></li>
          <li><a href="{base}changelog.html">Changelog</a></li>
          <li><a href="{REPO}/blob/main/docs/ROADMAP.md">Roadmap</a></li>
        </ul>
      </div>
      <div>
        <h3>Help</h3>
        <ul>
          <li><a href="{base}guide.html">Guide</a></li>
          <li><a href="{base}faq.html">FAQ</a></li>
          <li><a href="{REPO}/issues">Report a bug</a></li>
          <li><a href="{base}privacy.html">Privacy</a></li>
        </ul>
      </div>
      <div>
        <h3>Project</h3>
        <ul>
          <li><a href="{REPO}">Source code</a></li>
          <li><a href="{REPO}/blob/main/LICENSE">License (GPLv3)</a></li>
          <li><a href="{REPO}#third-party-components">Credits</a></li>
          <li><a href="https://daryandev.me/">Daryan Kamaran Karim</a></li>
        </ul>
      </div>
    </div>
    <div class="footer-bottom">
      <span>© <span data-year>2026</span> Daryan Kamaran Karim · Tessera is free software under the GPLv3.</span>
      <span>Built on Termux:X11, PRoot, Mesa, Flatpak and Debian.</span>
    </div>
  </div>
</footer>
"""

def tail(base="", extra=""):
    return f"""<script src="{base}assets/site.js" defer></script>
{extra}<script data-goatcounter="https://daryandev.goatcounter.com/count" async src="//gc.zgo.at/count.js"></script>
</body>
</html>
"""

def phone(src, alt, base=""):
    return f'<div class="phone"><img src="{base}{src}" alt="{alt}" loading="lazy" width="480" height="1000"></div>'

def page(*, file, active, title, description, path, body, base="", jsonld=None, extra_head="", extra_tail=""):
    html = head(title=title, description=description, path=path, base=base, jsonld=jsonld, extra_head=extra_head)
    html += header(active, base) + f'<main id="main">\n{body}\n</main>\n' + footer(base) + tail(base, extra_tail)
    with open(file, "w") as f:
        f.write(html)
