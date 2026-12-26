// Tessera website: shared behaviour for every page. No framework, no build step.
(() => {
  const REPO = "daryan044/tessera-linux";
  const API = `https://api.github.com/repos/${REPO}/releases?per_page=100`;
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));
  const store = {
    get(k) { try { return localStorage.getItem(k); } catch { return null; } },
    set(k, v) { try { localStorage.setItem(k, v); } catch { /* private mode */ } },
    sget(k) { try { return sessionStorage.getItem(k); } catch { return null; } },
    sset(k, v) { try { sessionStorage.setItem(k, v); } catch { /* private mode */ } },
  };

  // ---- Theme: follows the system until the visitor picks one ----
  const root = document.documentElement;
  const saved = store.get("theme");
  if (saved === "light" || saved === "dark") root.dataset.theme = saved;
  const themeBtn = $("[data-theme-toggle]");
  const isDark = () => root.dataset.theme ? root.dataset.theme === "dark"
    : matchMedia("(prefers-color-scheme: dark)").matches;
  const paintThemeBtn = () => {
    if (!themeBtn) return;
    themeBtn.setAttribute("aria-label", isDark() ? "Switch to light theme" : "Switch to dark theme");
    themeBtn.innerHTML = isDark()
      ? '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="4.5"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>'
      : '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></svg>';
  };
  paintThemeBtn();
  themeBtn?.addEventListener("click", () => {
    const next = isDark() ? "light" : "dark";
    root.dataset.theme = next;
    store.set("theme", next);
    paintThemeBtn();
  });

  // ---- Mobile menu ----
  const menuBtn = $("[data-menu-toggle]");
  const mobileNav = $(".mobile-nav");
  menuBtn?.addEventListener("click", () => {
    const open = mobileNav.classList.toggle("open");
    menuBtn.setAttribute("aria-expanded", String(open));
  });

  // ---- Reveal on scroll ----
  const reveals = $$(".reveal");
  if ("IntersectionObserver" in window && reveals.length) {
    const io = new IntersectionObserver((entries) => {
      entries.forEach((e) => { if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); } });
    }, { rootMargin: "0px 0px -8% 0px" });
    reveals.forEach((el) => io.observe(el));
  } else reveals.forEach((el) => el.classList.add("in"));

  // ---- Table of contents: highlight the section in view ----
  const tocLinks = $$(".toc a[href^='#']");
  if (tocLinks.length && "IntersectionObserver" in window) {
    const byId = new Map(tocLinks.map((a) => [a.getAttribute("href").slice(1), a]));
    const io = new IntersectionObserver((entries) => {
      entries.forEach((e) => {
        if (!e.isIntersecting) return;
        tocLinks.forEach((a) => a.classList.remove("active"));
        byId.get(e.target.id)?.classList.add("active");
      });
    }, { rootMargin: "-20% 0px -70% 0px" });
    byId.forEach((_, id) => { const el = document.getElementById(id); if (el) io.observe(el); });
  }

  // ---- Before / after sliders ----
  $$(".ba").forEach((ba) => {
    const input = $("input", ba);
    const set = () => ba.style.setProperty("--split", `${input.value}%`);
    input?.addEventListener("input", set);
    set();
  });

  // ---- Latest release: version, date, APK link, total downloads ----
  // Every page shows the newest release without anyone editing the HTML. The text already in
  // the page is the fallback when GitHub can't be reached or its rate limit is hit.
  const fmtDate = (iso) => new Date(iso).toLocaleDateString(undefined, { year: "numeric", month: "long", day: "numeric" });
  async function releases() {
    const cached = store.sget("tessera-releases");
    if (cached) { try { return JSON.parse(cached); } catch { /* refetch */ } }
    const res = await fetch(API, { headers: { Accept: "application/vnd.github+json" } });
    if (!res.ok) throw new Error(`GitHub answered ${res.status}`);
    const all = (await res.json()).filter((r) => !r.draft && !r.prerelease);
    const slim = all.map((r) => ({
      tag: r.tag_name, name: r.name, date: r.published_at, url: r.html_url, body: r.body || "",
      apk: (r.assets || []).find((a) => a.name.endsWith(".apk")) || null,
      downloads: (r.assets || []).filter((a) => a.name.endsWith(".apk")).reduce((n, a) => n + a.download_count, 0),
    }));
    store.sset("tessera-releases", JSON.stringify(slim));
    return slim;
  }
  window.TesseraReleases = releases;

  const needsRelease = $$("[data-latest-version],[data-latest-apk],[data-latest-date],[data-downloads]");
  if (needsRelease.length) {
    releases().then((list) => {
      const latest = list[0];
      if (!latest) return;
      const version = latest.tag.replace(/^v/, "");
      $$("[data-latest-version]").forEach((el) => { el.textContent = version; });
      $$("[data-latest-date]").forEach((el) => { el.textContent = fmtDate(latest.date); });
      if (latest.apk) {
        $$("[data-latest-apk]").forEach((el) => {
          el.href = latest.apk.browser_download_url;
          const size = $("[data-apk-size]", el.parentElement);
          if (size) size.textContent = `${(latest.apk.size / 1048576).toFixed(0)} MB`;
        });
      }
      const total = list.reduce((n, r) => n + r.downloads, 0);
      const rounded = total >= 1000 ? `${(Math.floor(total / 1000)).toLocaleString()},000+` : `${total}`;
      $$("[data-downloads]").forEach((el) => { el.textContent = rounded; });
    }).catch(() => { /* keep the fallback text */ });
  }

  // ---- FAQ: search and filter ----
  const faqSearch = $("#faq-search");
  if (faqSearch) {
    const items = $$("details.qa");
    const groups = $$(".faq-group");
    const filterBtns = $$(".filters button");
    const empty = $(".no-results");
    let cat = "all";
    const norm = (s) => s.toLowerCase().normalize("NFKD");
    const apply = () => {
      const q = norm(faqSearch.value.trim());
      let shown = 0;
      items.forEach((d) => {
        const inCat = cat === "all" || d.closest(".faq-group")?.dataset.cat === cat;
        const hit = !q || norm(d.textContent).includes(q);
        d.hidden = !(inCat && hit);
        if (!d.hidden) shown++;
        if (q && hit && inCat) d.open = true;
      });
      groups.forEach((g) => { g.hidden = !$$("details.qa", g).some((d) => !d.hidden); });
      if (empty) empty.style.display = shown ? "none" : "block";
    };
    faqSearch.addEventListener("input", apply);
    filterBtns.forEach((b) => b.addEventListener("click", () => {
      cat = b.dataset.cat;
      filterBtns.forEach((x) => x.setAttribute("aria-pressed", String(x === b)));
      apply();
    }));
    // Open the question a link points at.
    const openHash = () => {
      const el = location.hash && document.getElementById(location.hash.slice(1));
      if (el && el.matches("details.qa")) { el.open = true; el.scrollIntoView(); }
    };
    window.addEventListener("hashchange", openHash);
    openHash();
  }

  // ---- Year in the footer ----
  $$("[data-year]").forEach((el) => { el.textContent = new Date().getFullYear(); });
})();
