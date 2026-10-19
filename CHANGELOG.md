# Changelog

## Core 1.4.0

Wireless debugging that is already paired is treated as connected. The home screen shows ADB Active, the host and port, and Disconnect. Start Core opens the pairing guide only when this phone has never been paired. A drop returns to Disconnected with Reconnect, and the saved pairing is kept.

Meridian family on the Core home lists Gaming, Parallel, Chat, and NullCloud. Each row is Download, Downloading, Verifying, Installing, or Open. The file is checked with SHA-256, then the system installer opens. Check for updates, in the header and in Settings, is manual. A newer release shows the changelog, size, and hash before anything is downloaded.

The dark theme is OLED black with ivory type (`#E4E2DC`), not pure white. Cards keep a 16dp inset so labels do not clip.

## Sibling apps

Parallel, Gaming, Chat, and NullCloud family rows no longer say “Coming soon” in the patched WebView UI (`family-ui/`). Download progress and the manual update sheet use the same states. Gaming’s local “Elevation (prototype)” card hands the connection back to Core. The Tools page for Parallel offers a download row instead of “Coming soon”.

Those HTML changes are not inside the currently signed APKs. Rebuilding them needs the family keystore, and `InstallBridge` has to be registered as `MeridianInstall`. Until then, a tap in a sibling app tells you to install from Core, which already performs the download, hash check, and installer handoff.

## Separate apps

Core, Parallel, Gaming, Chat, and NullCloud stay separate installable apps. The family row downloads another package, checks SHA-256, and hands it to the system installer. Install does not connect them. Connect writes a link and turns shared settings on. Disconnect drops the link and leaves the other app installed. Connected apps on the Core home are only the ones that are linked.

## Still open

- No Android SDK or emulator was available here, so Core was not Gradle-built and the connection was not exercised against a live Wireless debugging session. The link state machine was tested on the JVM (`LinkMachineTest`).
- The published catalog lists the signed Core 1.3.0 APK. A 1.4.0 build will not be offered as an update until that APK is rebuilt with the family key and the catalog version is raised.
- Catalog URLs point at `main`. They 404 until this branch is merged.
- Parallel’s planned extension cards (Watchers, Daily brief, Remote helper) still say coming soon. They are not separate apps, so they were left as they are.
- Gaming still has an unused `parallelSoon` translation string. The screen that used it now shows the download row.
