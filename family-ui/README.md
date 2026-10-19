# Family UI patches

`apply.py` reads each sibling app’s `assets/www/index.html` and writes a patched copy under `patched/`. The shared script is `family-install.js`.

`window.MeridianFamilyUi.plate(selfPackage)` renders the family rows: Download, Downloading, Verifying, Installing, Open. A tap calls `MeridianInstall.downloadPackage` when that JavaScript interface exists. Progress comes back through `meridianInstallProgress(pkg, phase, progress, detail)`.

`bridge/InstallBridge.java` is the contract to register as `MeridianInstall` when the sibling APKs are rebuilt. The signed APKs in this repo cannot be edited without the family keystore, so the installed builds still contain the previous HTML until that rebuild.

Core does not need this bridge. Its family section is `FamilyCenter` and uses the system package installer directly.
