#!/usr/bin/env python3
"""Patch sibling WebView UIs so the Meridian family row downloads instead of saying Coming soon.

Reads assets from the sale APKs (or an already-extracted tree) and writes patched HTML
under family-ui/patched/<app>/. The native PackageInstaller bridge has to be registered
when those APKs are rebuilt with the family keystore. See bridge/InstallBridge.java.
"""
from __future__ import annotations

import pathlib
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent
JS = (ROOT / "family-install.js").read_text(encoding="utf-8")
SCRIPT = "<script>\n" + JS + "\n</script>\n"
MARKER = "MERIDIAN_FAMILY_UI"

FAMILY_FN = (
    "function familyPlate(selfPkg){const rows=familyApps().filter(function(f){return f.pkg!==selfPkg;}).map(function(f){const ok=familyInstalled(f.pkg);return'<button class=\"row famrow\" type=\"button\" data-fam-pkg=\"'+f.pkg+'\"><span><b style=\"color:'+f.accent+'\">'+esc(f.label)+'</b><br><span class=\"muted\">'+(ok?\"Installed — tap to open\":\"Coming soon / get it\")+'</span></span><span class=\"pill\">'+(ok?\"Open\":\"Soon\")+'</span></button>';}).join(\"\");return'<article class=\"plate stack\" id=\"familyplate\"><p class=\"sec\">Meridian family</p><div class=\"list\">'+rows+'</div></article>';}\n"
    "document.addEventListener(\"click\",function(ev){var el=ev.target&&ev.target.closest&&ev.target.closest(\"[data-fam-pkg]\");if(!el)return;var pkg=el.getAttribute(\"data-fam-pkg\");if(familyInstalled(pkg))familyOpen(pkg);else toast(\"Coming soon / get it\");},true);"
)
FAMILY_FN_NEW = "function familyPlate(selfPkg){return window.MeridianFamilyUi.plate(selfPkg);}"

CHAT_RENDER_OLD = (
    "function renderFamily(){\n"
    "  return '<div class=\"plate\"><p class=\"sec\">Meridian family</p><div class=\"list\">'+\n"
    "    FAMILY.filter(f=>f.pkg!==BUILD.pkg).map(f=>{\n"
    "      const ok = installed(f.pkg);\n"
    "      return '<button class=\"row\" type=\"button\" data-fam=\"'+f.pkg+'\"><span><b style=\"color:'+f.accent+'\">'+f.label+'</b><br><span class=\"muted\">'+(ok?\"Installed — tap to open\":\"Coming soon / get it\")+'</span></span><span class=\"pill\">'+(ok?\"Open\":\"Soon\")+'</span></button>';\n"
    "    }).join(\"\")+'</div></div>';\n"
    "}"
)
CHAT_RENDER_NEW = "function renderFamily(){ return window.MeridianFamilyUi.plate(BUILD.pkg); }"
CHAT_CLICK_OLD = 'document.querySelectorAll("[data-fam]").forEach(b=> b.onclick=()=>{ const pkg=b.getAttribute("data-fam"); if(installed(pkg)) openPkg(pkg); else toast("Coming soon / get it"); });'
CHAT_CLICK_NEW = "/* family rows are handled by MeridianFamilyUi */"

INSTALL_OLD = 'if (a === "install") sheet(lang);'
INSTALL_NEW = (
    'if (a === "install") { if (window.MeridianInstall && MeridianInstall.downloadPackage) { try { MeridianInstall.downloadPackage("com.meridian.core"); } catch (e) { sheet(lang); } } else sheet(lang); }'
)

ELEV_OLD_START = "<article class=\"plate stack\" id=\"elevcard\">"
ELEV_NEW = (
    "<article class=\"plate stack\" id=\"elevcard\"><p class=\"sec\">Wireless debugging</p>"
    "<p class=\"muted\">Meridian Core keeps the wireless debugging connection. When Core is connected, "
    "system Wireless debugging shows Meridian as connected, with the address on Core's home screen. "
    "Pair and reconnect there. This screen does not ask for the code again.</p>"
    "<button class=\"ghost\" type=\"button\" data-fam-pkg=\"com.meridian.core\">Meridian Core</button></article>"
)

PARALLEL_PAGE_OLD = '''function parallelPage() {
  return '<article class="plate stack" id="parallelcard"><b>Parallel</b><p class="muted">' + esc(t("parallelBody")) + '</p>'
    + '<div class="kv"><span>' + esc(t("parallelStatus")) + '</span><b>' + esc(t("parallelSoon")) + '</b></div></article>';
}'''
PARALLEL_PAGE_NEW = '''function parallelPage() {
  return '<article class="plate stack" id="parallelcard"><b>Parallel</b><p class="muted">' + esc(t("parallelBody")) + '</p>'
    + window.MeridianFamilyUi.rowHtml("com.meridian.parallel") + '</article>';
}'''

NC_PLATE_OLD = '''function familyPlate() {
  const rows = FAMILY.filter(function (f) { return f.pkg !== SELF_PKG; }).map(function (f) {
    const ok = !!(Phone && Phone.appInstalled(f.pkg));
    return '<button class="row" type="button" data-fam-pkg="' + f.pkg + '"' + (ok ? "" : " disabled") + '><span><b style="color:' + f.accent + '">' + esc(f.label) + '</b><br><span class="muted">' + esc(ok ? t("famOpen") : t("famGet")) + '</span></span><span class="pill">' + esc(ok ? t("open") : t("soon")) + '</span></button>';
  }).join("");
  return '<article class="plate" id="familyplate"><p class="sec">' + esc(t("family")) + '</p><div class="list">' + rows + '</div></article>';
}'''
NC_PLATE_NEW = "function familyPlate() { return window.MeridianFamilyUi.plate(SELF_PKG); }"


def insert_script(html: str) -> str:
    if MARKER in html:
        return html
    needle = "</head>"
    at = html.find(needle)
    if at < 0:
        raise SystemExit("no </head>")
    return html[:at] + SCRIPT + html[at:]


def soften_oled(html: str) -> str:
    # OLED text was #F5F5F5, which reads as harsh white on pure black.
    return html.replace("#F5F5F5", "#E4E2DC").replace("#f5f5f5", "#E4E2DC")


def must_replace(html: str, old: str, new: str, label: str) -> str:
    if old not in html:
        if new in html:
            return html
        raise SystemExit(f"pattern missing: {label}")
    return html.replace(old, new, 1)


def patch_parallel(html: str) -> str:
    html = insert_script(html)
    html = soften_oled(html)
    html = must_replace(html, FAMILY_FN, FAMILY_FN_NEW, "parallel familyPlate")
    return html


def patch_gaming(html: str) -> str:
    html = insert_script(html)
    html = soften_oled(html)
    html = must_replace(html, FAMILY_FN, FAMILY_FN_NEW, "gaming familyPlate")
    html = must_replace(html, PARALLEL_PAGE_OLD, PARALLEL_PAGE_NEW, "gaming parallel page")
    start = html.find(ELEV_OLD_START)
    if start < 0:
        raise SystemExit("elev card missing")
    end = html.find("</article>", start)
    if end < 0:
        raise SystemExit("elev card end missing")
    html = html[:start] + ELEV_NEW + html[end + len("</article>"):]
    return html


def patch_chat(html: str) -> str:
    html = insert_script(html)
    html = must_replace(html, CHAT_RENDER_OLD, CHAT_RENDER_NEW, "chat renderFamily")
    html = must_replace(html, CHAT_CLICK_OLD, CHAT_CLICK_NEW, "chat family click")
    return html


def patch_nullcloud(html: str) -> str:
    html = insert_script(html)
    html = soften_oled(html)
    html = must_replace(html, NC_PLATE_OLD, NC_PLATE_NEW, "nullcloud familyPlate")
    html = must_replace(html, INSTALL_OLD, INSTALL_NEW, "nullcloud core install")
    return html


def load_index(name: str) -> str:
    extracted = pathlib.Path(f"/tmp/apkui/{name}/assets/www/index.html")
    if extracted.exists():
        return extracted.read_text(encoding="utf-8")
    apk = pathlib.Path(f"/workspace/apps/{name}/{name}.apk")
    with zipfile.ZipFile(apk) as z:
        return z.read("assets/www/index.html").decode("utf-8")


def main() -> None:
    jobs = {
        "Parallel": patch_parallel,
        "MeridianGaming": patch_gaming,
        "MeridianChat": patch_chat,
        "NullCloud": patch_nullcloud,
    }
    for name, fn in jobs.items():
        html = fn(load_index(name))
        if name != "MeridianGaming" and "Coming soon / get it" in html:
            raise SystemExit(f"{name} still has family coming-soon copy")
        out = ROOT / "patched" / name / "assets" / "www"
        out.mkdir(parents=True, exist_ok=True)
        (out / "index.html").write_text(html, encoding="utf-8")
        print(f"patched {name} -> {out / 'index.html'} ({len(html)} bytes)")
    # core-link.js is inside Parallel/Gaming/Chat APKs; NullCloud inlines the same card.
    for name in ("Parallel", "MeridianGaming", "MeridianChat"):
        src = pathlib.Path(f"/tmp/apkui/{name}/assets/www/core-link.js")
        if not src.exists():
            continue
        text = src.read_text(encoding="utf-8").replace(INSTALL_OLD, INSTALL_NEW)
        if "MeridianInstall.downloadPackage" not in text:
            raise SystemExit(f"core-link install hook missing in {name}")
        dest = ROOT / "patched" / name / "assets" / "www" / "core-link.js"
        dest.write_text(text, encoding="utf-8")
        print(f"core-link {name}")


if __name__ == "__main__":
    main()
