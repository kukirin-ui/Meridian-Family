package com.meridian.family;

import android.content.Context;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONObject;

/**
 * Native half of the family download row for the WebView apps
 * (Parallel, Gaming, Chat, NullCloud).
 *
 * Register once, next to the existing MeridianPhone bridge:
 * {@code webView.addJavascriptInterface(new InstallBridge(activity, webView, catalogUrl), "MeridianInstall");}
 *
 * The WebView UI in {@code family-install.js} calls {@link #downloadPackage(String)} and
 * {@link #checkUpdate()}. Progress returns through {@code meridianInstallProgress} /
 * {@code meridianUpdateResult}. The download itself must stream to a file, check SHA-256,
 * then commit a {@link android.content.pm.PackageInstaller} session — the same path
 * {@code app.meridian.core.bridge.FamilyCenter} uses inside Meridian Core.
 *
 * This class is the contract. The current signed APKs cannot be rebuilt here because the
 * family keystore (CN=Meridian, O=termuxSolutions) is not in the repository. Re-signing
 * with another key would break the signature permissions shared by the family.
 */
public final class InstallBridge {
    private final Context context;
    private final WebView web;
    private final String catalogUrl;

    public InstallBridge(Context context, WebView web, String catalogUrl) {
        this.context = context.getApplicationContext();
        this.web = web;
        this.catalogUrl = catalogUrl;
    }

    @JavascriptInterface
    public String catalogUrl() {
        return catalogUrl;
    }

    @JavascriptInterface
    public void downloadPackage(String packageName) {
        // Implemented by the app shell that owns the WebView. See class note.
        post("meridianInstallProgress(" + quote(packageName) + ",'error',0,"
                + quote("Download bridge is not linked in this build.") + ")");
    }

    @JavascriptInterface
    public void checkUpdate() {
        post("meridianUpdateResult(" + quote("{\"status\":\"error\",\"message\":\"Update bridge is not linked in this build.\"}") + ")");
    }

    @JavascriptInterface
    public void downloadUpdate() {
        downloadPackage(context.getPackageName());
    }

    private void post(String script) {
        web.post(() -> web.evaluateJavascript(script, null));
    }

    private static String json(String pkg, String phase, double progress, String detail) {
        try {
            return quote(new JSONObject()
                    .put("pkg", pkg)
                    .put("phase", phase)
                    .put("progress", progress)
                    .put("detail", detail)
                    .toString());
        } catch (Exception e) {
            return quote("{}");
        }
    }

    private static String quote(String raw) {
        return JSONObject.quote(raw);
    }
}
