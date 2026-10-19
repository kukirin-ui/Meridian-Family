/* MERIDIAN_FAMILY_UI
   Shared family row: Download → Downloading → Verifying → Installing → Open.
   Calls window.MeridianInstall when the native bridge is present (PackageInstaller + SHA-256).
   Manual update check lives on the same card. Nothing runs until a tap. */
(function () {
  var APPS = [
    { name: "Meridian Core", pkg: "com.meridian.core", accent: "#C5CAD3" },
    { name: "Meridian Gaming", pkg: "com.meridian.shell.gaming", accent: "#FF5A1F" },
    { name: "Parallel", pkg: "com.meridian.parallel", accent: "#3B9EFF" },
    { name: "Meridian Chat", pkg: "com.meridian.chat", accent: "#8B6CFF" },
    { name: "NullCloud", pkg: "com.meridian.nullcloud", accent: "#22D3A6" }
  ];
  var COPY = {
    en: {
      section: "Meridian family",
      download: "Download", downloading: "Downloading", verifying: "Verifying", installing: "Installing",
      open: "Open", retry: "Retry",
      installed: "Installed — tap to open", missing: "Not installed",
      hash: "Checking SHA-256", installer: "Opening the system installer", failed: "Download failed",
      update: "Check for updates", upTitle: "Update", upToDate: "You're up to date.",
      available: "A newer version is published.", size: "Size", hashLabel: "SHA-256",
      close: "Close", go: "Update", checking: "Checking…",
      noBridge: "This installed build has no download bridge yet. Open Meridian Core and use Meridian family there — Core downloads, checks SHA-256, and opens the system installer.",
      pct: "Downloading {n}%"
    },
    hr: {
      section: "Meridian obitelj",
      download: "Preuzmi", downloading: "Preuzimanje", verifying: "Provjera", installing: "Instaliranje",
      open: "Otvori", retry: "Pokušaj ponovno",
      installed: "Instalirano — dodirni za otvaranje", missing: "Nije instalirano",
      hash: "Provjera SHA-256", installer: "Otvaranje sistemskog instalacijskog programa", failed: "Preuzimanje nije uspjelo",
      update: "Provjeri nadogradnje", upTitle: "Nadogradnja", upToDate: "Nema novije verzije.",
      available: "Objavljena je novija verzija.", size: "Veličina", hashLabel: "SHA-256",
      close: "Zatvori", go: "Nadogradi", checking: "Provjeravam…",
      noBridge: "Ova instalirana verzija još nema most za preuzimanje. Otvori Meridian Core i koristi Meridian obitelj — Core preuzima, provjerava SHA-256 i otvara sistemski instalacijski program.",
      pct: "Preuzimanje {n}%"
    }
  };
  var jobs = {};

  function tr() {
    var lang = "en";
    try {
      if (window.prefs && prefs.lang) lang = String(prefs.lang).slice(0, 2);
      else lang = (document.documentElement.getAttribute("lang") || "en").slice(0, 2);
    } catch (e) {}
    return COPY[lang] || COPY.en;
  }
  function esc(s) {
    return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) {
      return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
    });
  }
  function css() {
    if (document.getElementById("mfam-style")) return;
    var st = document.createElement("style");
    st.id = "mfam-style";
    st.textContent = [
      ".famrow{display:flex;align-items:center;justify-content:space-between;gap:12px;width:100%;min-height:56px;padding:10px 0;margin:0;background:transparent;border:0;border-radius:0;color:inherit;font:inherit;text-align:left;cursor:pointer}",
      ".famrow .fammeta{min-width:0;flex:1 1 auto}",
      ".famrow .fammeta b{display:block;font-weight:650}",
      ".famrow .fammeta .muted{display:block;margin-top:2px;overflow-wrap:anywhere}",
      ".famrow .pill{flex:none;white-space:nowrap}",
      ".fambar{height:3px;border-radius:99px;background:rgba(255,255,255,.14);margin-top:8px;overflow:hidden}",
      ".fambar i{display:block;height:100%;background:var(--accent);width:0}",
      ".famupdate{width:100%;margin-top:8px}",
      ".mfam-veil{position:fixed;inset:0;background:rgba(0,0,0,.62);z-index:10000;display:flex;align-items:flex-end;justify-content:center}",
      ".mfam-sheet{width:100%;max-width:520px;box-sizing:border-box;margin:12px;padding:18px;border-radius:18px;background:#141416;color:#E4E2DC;border:1px solid #2C2C30;display:flex;flex-direction:column;gap:10px}",
      ".mfam-sheet p{margin:0;line-height:1.4}",
      ".mfam-sheet .muted{color:#9A9A96}",
      ".mfam-actions{display:flex;gap:8px;flex-wrap:wrap}",
      ".mfam-actions button{min-height:44px;padding:0 14px;border-radius:12px;border:1px solid #3a3a40;background:transparent;color:inherit;font:inherit}"
    ].join("");
    document.head.appendChild(st);
  }
  function installed(pkg) {
    try { return !!(window.MeridianPhone && MeridianPhone.appInstalled && MeridianPhone.appInstalled(pkg)); }
    catch (e) { return false; }
  }
  function phaseOf(pkg) {
    var j = jobs[pkg];
    if (j && j.phase && j.phase !== "idle") return j.phase;
    return installed(pkg) ? "open" : "download";
  }
  function pill(phase) {
    var t = tr();
    if (phase === "open") return t.open;
    if (phase === "downloading") return t.downloading;
    if (phase === "verifying") return t.verifying;
    if (phase === "installing") return t.installing;
    if (phase === "error") return t.retry;
    return t.download;
  }
  function sub(pkg, phase) {
    var t = tr();
    var j = jobs[pkg] || {};
    if (phase === "open") return t.installed;
    if (phase === "downloading") return t.pct.replace("{n}", String(Math.round((j.progress || 0) * 100)));
    if (phase === "verifying") return t.hash;
    if (phase === "installing") return t.installer;
    if (phase === "error") return j.detail || t.failed;
    return t.missing;
  }
  function rowHtml(pkg) {
    css();
    var f = null;
    for (var i = 0; i < APPS.length; i++) if (APPS[i].pkg === pkg) f = APPS[i];
    if (!f) return "";
    var phase = phaseOf(pkg);
    var pct = Math.round(((jobs[pkg] || {}).progress || 0) * 100);
    var bar = phase === "downloading" ? '<div class="fambar" aria-hidden="true"><i style="width:' + pct + '%"></i></div>' : "";
    return '<button class="row famrow" type="button" data-fam-pkg="' + esc(pkg) + '"><span class="fammeta"><b style="color:' + f.accent + '">' + esc(f.name) + '</b><span class="muted">' + esc(sub(pkg, phase)) + '</span>' + bar + '</span><span class="pill">' + esc(pill(phase)) + '</span></button>';
  }
  function plate(selfPkg) {
    css();
    var t = tr();
    var rows = APPS.filter(function (f) { return f.pkg !== selfPkg; }).map(function (f) { return rowHtml(f.pkg); }).join("");
    return '<article class="plate stack" id="familyplate"><p class="sec">' + esc(t.section) + '</p><div class="list">' + rows + '</div><button class="ghost famupdate" type="button" data-fam-update="1">' + esc(t.update) + '</button></article>';
  }
  function rerender() {
    try { if (typeof render === "function") { render(); return; } } catch (e) {}
    try { if (typeof paint === "function") { paint(); return; } } catch (e) {}
  }
  function act(pkg) {
    var phase = phaseOf(pkg);
    if (phase === "downloading" || phase === "verifying" || phase === "installing") return;
    try { if (window.MeridianPhone && MeridianPhone.haptic && window.prefs && prefs.haptics !== false) MeridianPhone.haptic(); } catch (e) {}
    if (phase === "open") {
      try { if (window.MeridianPhone && MeridianPhone.openApp) MeridianPhone.openApp(pkg); } catch (e) {}
      return;
    }
    if (!(window.MeridianInstall && MeridianInstall.downloadPackage)) {
      jobs[pkg] = { phase: "error", detail: tr().noBridge };
      rerender();
      return;
    }
    jobs[pkg] = { phase: "downloading", progress: 0, detail: "" };
    rerender();
    try { MeridianInstall.downloadPackage(pkg); }
    catch (e) { jobs[pkg] = { phase: "error", detail: String(e && e.message || e) }; rerender(); }
  }
  function showSheet(html, onClick) {
    var old = document.getElementById("mfam-veil");
    if (old) old.remove();
    var v = document.createElement("div");
    v.id = "mfam-veil";
    v.className = "mfam-veil";
    v.innerHTML = '<div class="mfam-sheet" role="dialog">' + html + '</div>';
    v.addEventListener("click", function (ev) {
      var a = ev.target && ev.target.getAttribute && ev.target.getAttribute("data-mfam");
      if (ev.target === v || a === "close") { v.remove(); return; }
      if (onClick) onClick(a, v);
    });
    document.body.appendChild(v);
  }
  function checkUpdate() {
    var t = tr();
    if (!(window.MeridianInstall && MeridianInstall.checkUpdate)) {
      showSheet('<b>' + esc(t.upTitle) + '</b><p>' + esc(t.noBridge) + '</p><div class="mfam-actions"><button type="button" data-mfam="close">' + esc(t.close) + '</button></div>');
      return;
    }
    showSheet('<b>' + esc(t.upTitle) + '</b><p>' + esc(t.checking) + '</p>');
    try { MeridianInstall.checkUpdate(); }
    catch (e) { showSheet('<b>' + esc(t.upTitle) + '</b><p>' + esc(e && e.message || e) + '</p><div class="mfam-actions"><button type="button" data-mfam="close">' + esc(t.close) + '</button></div>'); }
  }
  window.meridianInstallProgress = function (pkg, phase, progress, detail) {
    if (phase === "installed" || phase === "done") { delete jobs[pkg]; }
    else jobs[pkg] = { phase: phase, progress: Number(progress) || 0, detail: detail || "" };
    rerender();
  };
  window.meridianUpdateResult = function (raw) {
    var t = tr();
    var info = {};
    try { info = typeof raw === "string" ? JSON.parse(raw) : (raw || {}); }
    catch (e) { info = { status: "error", message: String(raw) }; }
    if (info.status === "current") {
      showSheet('<b>' + esc(t.upTitle) + '</b><p>' + esc(info.message || t.upToDate) + '</p><div class="mfam-actions"><button type="button" data-mfam="close">' + esc(t.close) + '</button></div>');
      return;
    }
    if (info.status === "available") {
      var meta = t.size + " " + (info.sizeLabel || "") + " · " + t.hashLabel + " " + String(info.sha256 || "").slice(0, 16) + "…";
      showSheet('<b>' + esc(t.upTitle) + '</b><p>' + esc(info.versionName || t.available) + '</p><p>' + esc(info.changelog || "") + '</p><p class="muted">' + esc(meta) + '</p><div class="mfam-actions"><button type="button" data-mfam="go">' + esc(t.go) + '</button><button type="button" data-mfam="close">' + esc(t.close) + '</button></div>', function (a) {
        if (a === "go") {
          try { MeridianInstall.downloadUpdate(); } catch (e) {}
        }
      });
      return;
    }
    showSheet('<b>' + esc(t.upTitle) + '</b><p>' + esc(info.message || t.failed) + '</p><div class="mfam-actions"><button type="button" data-mfam="close">' + esc(t.close) + '</button></div>');
  };
  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest && ev.target.closest("[data-fam-pkg]");
    if (el) {
      ev.preventDefault();
      ev.stopPropagation();
      act(el.getAttribute("data-fam-pkg"));
      return;
    }
    var up = ev.target && ev.target.closest && ev.target.closest("[data-fam-update]");
    if (!up) return;
    ev.preventDefault();
    ev.stopPropagation();
    checkUpdate();
  }, true);

  window.MeridianFamilyUi = { plate: plate, rowHtml: rowHtml, apps: APPS };
})();
