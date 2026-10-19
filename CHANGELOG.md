# Changelog

## Gaming, Chat, and Parallel open again

Those three shells allocated a `WebViewClient` subclass and then called `WebViewClient`’s constructor directly. Android rejects that, so the activity died in `onCreate` before the page existed. Each client now has its own constructor. The asset page is allowed to load, file access for that page is on, and a renderer death reloads `file:///android_asset/www/index.html` at most twice instead of leaving a dead view or taking the process down.

The debug family is signed with one certificate again, so the shared signature permissions can be installed together. Uninstall the older debug builds first. Meridian Core 1.4.0 at `src/meridian-elevation/core/build/outputs/apk/debug/core-debug.apk` is the existing build `f02e9c321e12a0d5fb17011654910893c07454209998487cc5c355fe397d836d`. The copy under `dist/debug` and `site/apk` is that same app, re-signed with the shells.

## Core 1.4.0

Wireless debugging that is already paired is treated as connected. The home screen shows ADB Active, the host and port, and Disconnect. Start Core opens the pairing guide only when this phone has never been paired. A drop returns to Disconnected with Reconnect, and the saved pairing is kept.

Meridian family on the Core home lists Gaming, Parallel, Chat, and NullCloud. Each row is Download, Downloading, Verifying, Installing, or Open. The file is checked with SHA-256, then the system installer opens. Check for updates, in the header and in Settings, is manual. A newer release shows the changelog, size, and hash before anything is downloaded.

The dark theme is OLED black with ivory type (`#E4E2DC`), not pure white. Cards keep a 16dp inset so labels do not clip.

## Sibling apps

Parallel, Gaming, Chat, and NullCloud family rows no longer say “Coming soon” in the patched WebView UI (`family-ui/`). Download progress and the manual update sheet use the same states. Gaming’s local “Elevation (prototype)” card hands the connection back to Core. The Tools page for Parallel offers a download row instead of “Coming soon”.

The debug APKs include that HTML. A shell still tells you to install from Core when `MeridianInstall` is not registered. Core performs the download, hash check, and installer handoff.

## Separate apps

Core, Parallel, Gaming, Chat, and NullCloud stay separate installable apps. The family row downloads another package, checks SHA-256, and hands it to the system installer. Install does not connect them. Connect writes a link and turns shared settings on. Disconnect drops the link and leaves the other app installed. Connected apps on the Core home are only the ones that are linked.

## Still open

- No emulator was available here, so the shell fix was checked from the bytecode and the packaged APKs, not by launching them on a phone.
- Catalog URLs point at `main`. They 404 until this branch is merged.
- Parallel’s planned extension cards (Watchers, Daily brief, Remote helper) still say coming soon. They are not separate apps, so they were left as they are.
- Gaming still has an unused `parallelSoon` translation string. The screen that used it now shows the download row.
