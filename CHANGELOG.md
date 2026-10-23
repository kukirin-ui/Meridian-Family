# Changelog

## Chat 1.5.5 opens a new chat from the room

New, in the room header, opens an empty chat and leaves the cursor in the message box. The box sits on the bottom bar. The header title is that chat. A second tap while the room is still empty does not create another empty chat. Desk → Saved still has New chat.

Chat 1.5.5 (13) installs over the copy already on the phone. Core stays 1.4.5, Gaming 1.4.3, Parallel 1.1.9, and NullCloud 1.0.7. Same debug certificate. The five APKs are in `site/Meridian-Family.zip`.

## Short sideways screens, and a local invoice

Chat 1.5.4, Gaming 1.4.3, Parallel 1.1.9, and NullCloud 1.0.7 shrink the top bar and the bottom bar when the phone is sideways and short. The bar stays under the window. Text, messages, file notes, and results scroll in the height that is left. Gaming keeps the four gauges in one row. The orange pulse stays. Parallel's console layout is the one it already had.

NullCloud Read can shape pasted lines into an invoice on the phone. A line counts toward the total only when it has an amount with cents. The page says nothing was sent and nothing was paid.

Chat 1.5.4 (12), Gaming 1.4.3 (12), Parallel 1.1.9 (11), and NullCloud 1.0.7 (9) install over the copies already on the phone. Core stays 1.4.5 (11). Same debug certificate. The five APKs are in `site/Meridian-Family.zip`.

## Parallel 1.1.8 will not pile a hot build

Plan suggests a build from the RAM this phone reports. A small phone gets Python, Git, SQLite, Fastfetch, and Repair. A larger phone can also be offered Node, Scout, a compiler, or Debian. Nothing in that list runs until Run is pressed. One command still runs at a time. A plan keeps at most 8 steps and stops on the first failure. A battery sensor at the heat stop, or a chip sensor at the pause temperature, refuses a new install, compile, distro install, model download, or llama start. If a package install stops on a lock or a half-finished configure, Parallel runs that finish once and does not loop. A missing tool, a mirror change, and Vulkan repair stay on a button. Any other error is left as it is.

Chat 1.5.3, Gaming 1.4.2, NullCloud 1.0.6, and Core 1.4.5 open copyright and support at kalyx.solutions@proton.me. Gaming already showed that address. The button now opens it. Core's pairing help opens the same address.

Parallel 1.1.8 (10), Chat 1.5.3 (11), Gaming 1.4.2 (11), NullCloud 1.0.6 (8), and Core 1.4.5 (11) install over the copies already on the phone. Same debug certificate. The five APKs are in `site/Meridian-Family.zip`.

## Chat 1.5.2 calls each seat on its own

The seat you tap runs first. Every seat marked In runs after it, one call after another. An online seat sends its own provider and model id. A local seat uses the one GGUF already loaded on the phone, the same file as every other local seat. The desk Termux tab lists and reads the Termux home. It does not install packages. Family settings can write a VPN config you paste into that home as meridian-vpn.conf. Chat does not start a tunnel. Online still waits until Android already reports a VPN.

Chat 1.5.2 (10) installs over the copy already on the phone. Same debug certificate.

## Chat room, dark Core grid, window clearance

Core 1.4.4 uses dark cards, white type, and a still geometric grid. Gaming 1.4.1, Parallel 1.1.7, and NullCloud 1.0.5 keep the bottom bar below the window so it no longer crosses the frame, and OLED secondary text is lighter. Chat 1.5.1 opens on a wide room. Family sits at the top right. The desk holds saved chats, imported text and zip names, projects, and a with-bridge / without-bridge line for each app. Model downloads stay out of that screen. Seats are roles in the one reply. ICM, when on, asks for Inputs, Process, and Outputs. NullCloud can shape pasted text into a school note or a lecture and keep it on the phone.

The five APKs are in `site/Meridian-Family.zip`. Same debug certificate. Install over the copies already on the phone.

## Core 1.4.3 bright cards

The black background stays. The cards are a bright white light, and the words on them are dark, so dark mode can be read. The models switch still does not start a VPN. It only waits until a VPN is already running.

Core 1.4.3 (9) installs over the copy already on the phone. Same debug certificate.

## Core 1.4.2 keeps the helper when Wi-Fi is off

Wireless debugging is only needed to start the helper. After the card says the helper is on this phone, Wi-Fi can be off and mobile data can be on. The helper is a process on the phone. It is not a remote server. A reboot still needs Wireless debugging once, then Reconnect.

High priority, on Core and on each installed family app, runs the shell commands the phone actually accepts: standby bucket, Doze whitelist, game mode, and background app ops. The lines under the button are that phone's output. Clock speeds are not changed.

Gaming reads helper-up as 1. A running helper used to be reported as 2, so Gaming treated Core as not started.

Core 1.4.2 (8) installs over the copy already on the phone. Same debug certificate.

## Core 1.4.1 stays connected

Wireless debugging was on, and Core still said “Stream closed” and told you to turn it on. The debugging socket was stalling while a shell command finished, then the whole session dropped. Core now answers the phone without stalling, starts the helper in its own session, and tries the link once more before showing a failure. If the socket drops, the card says to leave Wireless debugging on and tap Reconnect.

Core 1.4.1 (7) installs over the copy already on the phone. Same debug certificate.

## Core and the family agree on the wireless-debugging session

A finished shell command closed its own stream, and Core treated that as the wireless-debugging session dying. The header then said Disconnected and told you to turn Wireless debugging on, while Android still listed Meridian as currently connected. Gaming read that dropped state and said Core was installed but not started. The family list kept showing the linked apps, which is a separate switch.

A finished shell is now the end of that command. If Android already has the Meridian session, Core reuses it and starts elevated access on the phone. That session does not use the internet. Gaming reads the same state, so the “not started” card goes away once Core is up.

Core 1.4.0 (6) installs over the copy already on the phone. Same debug certificate.

## Gaming, Chat, and NullCloud stay open

The builds that showed “keeps stopping” died before the screen existed.

Gaming and Chat asked for the application context inside the activity constructor, before Android had attached one. That lookup now keeps the activity context until the application context exists. Gaming also built two helper objects by calling `Object`’s constructor; those helpers now have their own constructors.

NullCloud mixed a text value and a number in one register on the launch path. Android rejected the whole activity. The notification flags now use their own register.

Checked on an Android 14 emulator: Gaming, NullCloud, and Chat each reach the resumed activity and the process stays up. Chat’s model libraries are arm64-only, so that emulator check used a copy without them. The downloadable Chat package still includes the libraries.

These builds use the same debug certificate as the shells already on the phone, with a higher version code: Gaming 9, Chat 8, NullCloud 6. Install each one over the copy that stops. Core and Parallel are unchanged.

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

- Catalog URLs point at `main`. They 404 until this branch is merged. The installed Core package still embeds the previous catalog; this branch’s `family.json` lists the new Gaming, Chat, and NullCloud hashes.
- Parallel’s planned extension cards (Watchers, Daily brief, Remote helper) still say coming soon. They are not separate apps, so they were left as they are.
- Gaming still has an unused `parallelSoon` translation string. The screen that used it now shows the download row.
