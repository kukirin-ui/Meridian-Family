/* MERIDIAN_FAMILY_UI
   Five separate apps. Download installs another package. Connect turns on shared
   settings with that app. Nothing is merged into the app that shows this row. */
(function () {
  var APPS = [
    { name: "Meridian Core", pkg: "com.meridian.core", accent: "#C5CAD3", link: "linkCore", purpose: "Wireless debugging and shared family settings" },
    { name: "Meridian Gaming", pkg: "com.meridian.shell.gaming", accent: "#FF5A1F", link: "linkGaming", purpose: "Phone monitoring and game tuning" },
    { name: "Parallel", pkg: "com.meridian.parallel", accent: "#3B9EFF", link: "linkParallel", purpose: "Builds, files, and scheduled work" },
    { name: "Meridian Chat", pkg: "com.meridian.chat", accent: "#8B6CFF", link: "linkChat", purpose: "Local and online chat" },
    { name: "NullCloud", pkg: "com.meridian.nullcloud", accent: "#22D3A6", link: "linkNull", purpose: "On-device reading" }
  ];
  var COPY = {
    en: {
      section: "Meridian family",
      hint: "Each app installs on its own. Connect it to share settings.",
      download: "Download", downloading: "Downloading", verifying: "Verifying", installing: "Installing",
      open: "Open", connect: "Connect", disconnect: "Disconnect", retry: "Retry",
      separate: "Installed separately. Shared settings are off.",
      linked: "Connected. Shared settings are on.",
      missing: "Not installed",
      hash: "Checking SHA-256", installer: "Opening the system installer", failed: "Download failed",
      update: "Check for updates", upTitle: "Update", upToDate: "You're up to date.",
      available: "A newer version is published.", size: "Size", hashLabel: "SHA-256",
      close: "Close", go: "Update", checking: "Checking…",
      noBridge: "This screen cannot download another app. Install that app on its own — it stays a separate app — then tap Connect.",
      pct: "Downloading {n}%"
    },
    hr: {
      section: "Meridian obitelj",
      hint: "Svaka aplikacija se instalira zasebno. Poveži je da dijeli postavke.",
      download: "Preuzmi", downloading: "Preuzimanje", verifying: "Provjera", installing: "Instaliranje",
      open: "Otvori", connect: "Poveži", disconnect: "Prekini vezu", retry: "Pokušaj ponovno",
      separate: "Instalirano zasebno. Dijeljene postavke su isključene.",
      linked: "Povezano. Dijeljene postavke su uključene.",
      missing: "Nije instalirano",
      hash: "Provjera SHA-256", installer: "Otvaranje sistemskog instalacijskog programa", failed: "Preuzimanje nije uspjelo",
      update: "Provjeri nadogradnje", upTitle: "Nadogradnja", upToDate: "Nema novije verzije.",
      available: "Objavljena je novija verzija.", size: "Veličina", hashLabel: "SHA-256",
      close: "Zatvori", go: "Nadogradi", checking: "Provjeravam…",
      noBridge: "Ovaj zaslon ne može preuzeti drugu aplikaciju. Instaliraj je zasebno — ostaje zasebna aplikacija — zatim dodirni Poveži.",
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
      ".famrow{display:flex;align-items:flex-start;justify-content:space-between;gap:12px;width:100%;padding:10px 0;color:inherit}",
      ".famrow .fammeta{min-width:0;flex:1 1 auto}",
      ".famrow .fammeta b{display:block;font-weight:650}",
      ".famrow .fammeta .muted{display:block;margin-top:2px;overflow-wrap:anywhere}",
      ".famacts{display:flex;flex-direction:column;align-items:flex-end;flex:none}",
      ".famacts button{background:transparent;border:0;color:inherit;font:inherit;min-height:36px;padding:0 0 0 8px;white-space:nowrap;cursor:pointer}",
      ".fambar{height:3px;border-radius:99px;background:rgba(255,255,255,.14);margin-top:8px;overflow:hidden}",
      ".fambar i{display:block;height:100%;background:var(--accent);width:0}",
      ".famupdate{width:100%;margin-top:8px}",
      ".mfam-veil{position:fixed;inset:0;background:rgba(0,0,0,.62);z-index:10000;display:flex;align-items:flex-end;justify-content:center}",
      ".mfam-sheet{width:100%;max-width:520px;box-sizing:border-box;margin:12px;padding:18px;border-radius:18px;background:#141416;color:#E4E2DC;border:1px solid #2C2C30;display:flex;flex-direction:column;gap:10px}",
      ".mfam-sheet p{margin:0;line-height:1.4}",
      ".mfam-sheet .muted{color:#D0D4DC}",
      ".mfam-actions{display:flex;gap:8px;flex-wrap:wrap}",
      ".mfam-actions button{min-height:44px;padding:0 14px;border-radius:12px;border:1px solid #3a3a40;background:transparent;color:inherit;font:inherit}",
      "html[data-family] nav{left:16px!important;right:16px!important;bottom:calc(16px + env(safe-area-inset-bottom))!important}",
      "html[data-family] #dock{left:16px!important;right:16px!important}",
      "html[data-family] #main,html[data-family] #app{padding-left:12px;padding-right:12px}",
      "html[data-family] .plate,html[data-family] .studio-card,html[data-family] article.plate{padding:16px}",
      "html[data-family] .swatch,html[data-family] .seg button,html[data-family] .tools button{margin:4px}"
    ].join("");
    document.head.appendChild(st);
  }
  var LINK_STORE = "meridian-family-links";

  function appByPkg(pkg) {
    for (var i = 0; i < APPS.length; i++) if (APPS[i].pkg === pkg) return APPS[i];
    return null;
  }
  function readFlags() {
    var raw = {};
    try { raw = JSON.parse(localStorage.getItem(LINK_STORE) || "{}") || {}; } catch (e) {}
    try {
      var bridge = window.MeridianFamily;
      var get = bridge && (bridge.__rawGet || bridge.get);
      if (get) {
        var remote = JSON.parse(get.call(bridge) || "{}") || {};
        APPS.forEach(function (f) {
          if (typeof remote[f.link] === "boolean") raw[f.link] = !!(raw[f.link] || remote[f.link]);
        });
      }
    } catch (e) {}
    return raw;
  }
  function writeFlag(pkg, on) {
    var f = appByPkg(pkg);
    if (!f) return;
    var raw = readFlags();
    raw[f.link] = !!on;
    try { localStorage.setItem(LINK_STORE, JSON.stringify(raw)); } catch (e) {}
    try {
      var bridge = window.MeridianFamily;
      var put = bridge && (bridge.__rawPut || bridge.put);
      var get = bridge && (bridge.__rawGet || bridge.get);
      if (put) {
        var base = {};
        try { base = JSON.parse((get ? get.call(bridge) : "{}") || "{}") || {}; } catch (e2) {}
        base[f.link] = !!on;
        put.call(bridge, JSON.stringify(base));
      }
    } catch (e) {}
  }
  function isLinked(pkg) {
    var f = appByPkg(pkg);
    return !!(f && readFlags()[f.link]);
  }
  /** Shared settings move only after this app has a family link, or another app has linked it. */
  function shareUnlocked() {
    var raw = readFlags();
    for (var i = 0; i < APPS.length; i++) if (raw[APPS[i].link]) return true;
    return false;
  }
  function installed(pkg) {
    try { return !!(window.MeridianPhone && MeridianPhone.appInstalled && MeridianPhone.appInstalled(pkg)); }
    catch (e) { return false; }
  }
  function phaseOf(pkg) {
    var j = jobs[pkg];
    if (j && j.phase && j.phase !== "idle") return j.phase;
    if (!installed(pkg)) return "download";
    return isLinked(pkg) ? "connected" : "installed";
  }
  function pill(phase) {
    var t = tr();
    if (phase === "connected") return t.disconnect;
    if (phase === "installed") return t.connect;
    if (phase === "downloading") return t.downloading;
    if (phase === "verifying") return t.verifying;
    if (phase === "installing") return t.installing;
    if (phase === "error") return t.retry;
    return t.download;
  }
  function sub(pkg, phase) {
    var t = tr();
    var j = jobs[pkg] || {};
    if (phase === "connected") return t.linked;
    if (phase === "installed") return t.separate;
    if (phase === "downloading") return t.pct.replace("{n}", String(Math.round((j.progress || 0) * 100)));
    if (phase === "verifying") return t.hash;
    if (phase === "installing") return t.installer;
    if (phase === "error") return j.detail || t.failed;
    return t.missing;
  }
  function rowHtml(pkg) {
    css();
    var f = appByPkg(pkg);
    if (!f) return "";
    var phase = phaseOf(pkg);
    var pct = Math.round(((jobs[pkg] || {}).progress || 0) * 100);
    var bar = phase === "downloading" ? '<div class="fambar" aria-hidden="true"><i style="width:' + pct + '%"></i></div>' : "";
    var primary = phase === "connected" ? "disconnect" : phase === "installed" ? "connect" : phase === "error" ? "download" : "download";
    if (phase === "downloading" || phase === "verifying" || phase === "installing") primary = "";
    var openBtn = (phase === "installed" || phase === "connected")
      ? '<button type="button" data-fam-pkg="' + esc(pkg) + '" data-fam-act="open">' + esc(tr().open) + '</button>' : "";
    var primaryBtn = primary
      ? '<button type="button" data-fam-pkg="' + esc(pkg) + '" data-fam-act="' + primary + '">' + esc(pill(phase)) + '</button>' : '<span class="muted">' + esc(pill(phase)) + '</span>';
    return '<div class="famrow"><span class="fammeta"><b style="color:' + f.accent + '">' + esc(f.name) + '</b><span class="muted">' + esc(f.purpose) + '</span><span class="muted">' + esc(sub(pkg, phase)) + '</span>' + bar + '</span><span class="famacts">' + primaryBtn + openBtn + '</span></div>';
  }
  function plate(selfPkg) {
    css();
    var t = tr();
    var rows = APPS.filter(function (f) { return f.pkg !== selfPkg; }).map(function (f) { return rowHtml(f.pkg); }).join("");
    return '<article class="plate stack" id="familyplate"><p class="sec">' + esc(t.section) + '</p><p class="muted">' + esc(t.hint) + '</p><div class="list">' + rows + '</div><button class="ghost famupdate" type="button" data-fam-update="1">' + esc(t.update) + '</button></article>';
  }
  function rerender() {
    try { if (typeof render === "function") { render(); return; } } catch (e) {}
    try { if (typeof paint === "function") { paint(); return; } } catch (e) {}
  }
  function act(pkg, action) {
    var phase = phaseOf(pkg);
    if (phase === "downloading" || phase === "verifying" || phase === "installing") return;
    try { if (window.MeridianPhone && MeridianPhone.haptic && window.prefs && prefs.haptics !== false) MeridianPhone.haptic(); } catch (e) {}
    if (action === "open") {
      if (!installed(pkg)) { act(pkg, "download"); return; }
      try { if (window.MeridianPhone && MeridianPhone.openApp) MeridianPhone.openApp(pkg); } catch (e) {}
      return;
    }
    if (action === "connect") {
      if (!installed(pkg)) return;
      writeFlag(pkg, true);
      rerender();
      try { if (shareUnlocked() && window.mFamilyPrefsPull) window.mFamilyPrefsPull(); } catch (e) {}
      return;
    }
    if (action === "disconnect") {
      writeFlag(pkg, false);
      rerender();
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
  function guardSharedState() {
    var bridge = window.MeridianFamily;
    if (bridge && bridge.put && !bridge.__meridianSeparate) {
      bridge.__rawPut = bridge.put.bind(bridge);
      bridge.__rawGet = bridge.get ? bridge.get.bind(bridge) : function () { return "{}"; };
      bridge.__meridianSeparate = true;
      bridge.put = function (json) {
        var incoming = {};
        try { incoming = JSON.parse(json || "{}") || {}; } catch (e) {}
        var out = {};
        if (shareUnlocked()) out = incoming;
        else APPS.forEach(function (f) { if (typeof incoming[f.link] === "boolean") out[f.link] = incoming[f.link]; });
        if (!Object.keys(out).length) return;
        var base = {};
        try { base = JSON.parse(bridge.__rawGet() || "{}") || {}; } catch (e) {}
        Object.keys(out).forEach(function (k) { base[k] = out[k]; });
        bridge.__rawPut(JSON.stringify(base));
      };
    }
    if (window.__mfamPullGuard) return;
    var realPull = null;
    try {
      Object.defineProperty(window, "mFamilyPrefsPull", {
        configurable: true,
        set: function (fn) { realPull = fn; },
        get: function () {
          return function () {
            if (!shareUnlocked() || !realPull) return;
            realPull();
          };
        }
      });
      window.__mfamPullGuard = true;
    } catch (e) {}
  }
  guardSharedState();
  document.addEventListener("DOMContentLoaded", guardSharedState);

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest && ev.target.closest("[data-fam-act]");
    if (el) {
      ev.preventDefault();
      ev.stopPropagation();
      act(el.getAttribute("data-fam-pkg"), el.getAttribute("data-fam-act"));
      return;
    }
    var up = ev.target && ev.target.closest && ev.target.closest("[data-fam-update]");
    if (!up) return;
    ev.preventDefault();
    ev.stopPropagation();
    checkUpdate();
  }, true);

  function armTermux() {
    var phone = window.MeridianPhone;
    if (!phone || phone.__meridianAuto || !phone.startJob) return;
    phone.__meridianAuto = true;
    var start = phone.startJob.bind(phone);
    var mark = phone.markLinked ? phone.markLinked.bind(phone) : function () {};
    var ask = phone.askTermuxPermission ? phone.askTermuxPermission.bind(phone) : function () { return ""; };
    var first = phone.firstConnect ? phone.firstConnect.bind(phone) : null;
    var status = phone.jobStatus ? phone.jobStatus.bind(phone) : function () { return "{\"done\":true,\"out\":\"\",\"code\":1}"; };
    phone.startJob = function (cmd) {
      try { mark(); } catch (e) {}
      var r = "";
      try { r = String(start(cmd)); } catch (e) { return "error"; }
      if (r === "setup") {
        try { mark(); } catch (e2) {}
        try { r = String(start(cmd)); } catch (e3) { r = "setup"; }
      }
      return r;
    };
    if (!first) return;
    phone.firstConnect = function (line, msg) {
      try { mark(); } catch (e) {}
      try { ask(); } catch (e) {}
      var r = "";
      try { r = String(phone.startJob(line)); } catch (e) { r = ""; }
      if (r === "ok") {
        var n = 0;
        var timer = setInterval(function () {
          n += 1;
          var s = null;
          try { s = JSON.parse(status()); } catch (e) { s = null; }
          if (!s || !s.done) {
            if (n > 40) clearInterval(timer);
            return;
          }
          clearInterval(timer);
          var out = String(s.out || "");
          if (/allow-external-apps|external apps|permission is off|was asleep/i.test(out)) {
            try { first(line, msg); } catch (e) {}
          }
        }, 500);
        return "open";
      }
      try { return first(line, msg); } catch (e) { return r || "asked"; }
    };
  }
  armTermux();
  document.addEventListener("DOMContentLoaded", armTermux);
  setTimeout(armTermux, 0);

  window.MeridianFamilyUi = { plate: plate, rowHtml: rowHtml, apps: APPS };
})();
