// SPDX-License-Identifier: Apache-2.0
package com.meridian.core.elevation.server;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import com.meridian.core.elevation.net.Protocol;
import com.meridian.core.elevation.pair.AdbConnectionManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

import io.github.muntashirakon.adb.AdbStream;

/**
 * Pushes a small starter script and launches {@link ElevationServer} as the shell
 * uid via {@code app_process}, the same technique Shizuku uses. The helper's DEX
 * is our own APK (which already contains ElevationServer).
 */
@RequiresApi(Build.VERSION_CODES.R)
public final class HelperStarter {
    private static final String REMOTE_DIR = "/data/local/tmp/meridian-core";

    public static final class Started {
        public final String socketName;
        public final String token;
        public Started(String socketName, String token) {
            this.socketName = socketName;
            this.token = token;
        }
    }

    private final Context app;
    private final AdbConnectionManager manager;

    public HelperStarter(@NonNull Context context, @NonNull AdbConnectionManager manager) {
        this.app = context.getApplicationContext();
        this.manager = manager;
    }

    @NonNull
    public Started start() throws Exception {
        ApplicationInfo ai = app.getApplicationInfo();
        String apkPath = ai.sourceDir;
        String libPath = ai.nativeLibraryDir;
        String socketName = Protocol.SOCKET_BASE + "." + Integer.toHexString(android.os.Process.myUid());
        String token = randomToken();

        // Ensure remote dir exists and is only writable by shell.
        shell("mkdir -p " + REMOTE_DIR + " && chmod 700 " + REMOTE_DIR);

        // Write a tiny shell starter that exec's app_process with our classpath.
        // Using a file (instead of a huge one-liner) keeps quoting sane across OEMs.
        String starter = ""
                + "#!/system/bin/sh\n"
                + "export CLASSPATH='" + apkPath + "'\n"
                + "exec /system/bin/app_process"
                + " -Djava.class.path='" + apkPath + "'"
                + (libPath != null ? " -Djava.library.path='" + libPath + "'" : "")
                + " /system/bin"
                + " com.meridian.core.elevation.server.ElevationServer"
                + " '" + socketName + "'"
                + " '" + token + "'"
                + "\n";
        File local = new File(app.getCacheDir(), "meridian-elev-starter.sh");
        try (FileOutputStream fos = new FileOutputStream(local)) {
            fos.write(starter.getBytes(StandardCharsets.UTF_8));
        }
        String remote = REMOTE_DIR + "/starter.sh";
        pushFile(local, remote);
        shell("chmod 700 " + remote);

        // Detach, then print a marker so the adb shell exits. A bare `cmd &`
        // can keep the stream open, and an empty shell used to look like a drop.
        shell("(nohup " + remote + " >/data/local/tmp/meridian-core/helper.log 2>&1 </dev/null &) ; echo meridian-helper-started");
        // Give the helper a moment to bind the LocalSocket.
        Thread.sleep(400);
        return new Started(socketName, token);
    }

    private void shell(@NonNull String cmd) throws Exception {
        try (AdbStream stream = manager.openStream("shell:" + cmd)) {
            drain(stream.openInputStream());
        }
    }

    private void pushFile(@NonNull File local, @NonNull String remote) throws Exception {
        // Prefer sync: if available via openStream; fall back to shell+base64 for tiny files.
        byte[] data;
        try (InputStream in = new java.io.FileInputStream(local);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            data = bos.toByteArray();
        }
        String b64 = android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
        // Split if needed; our starter is tiny (<2 KB).
        shell("echo " + b64 + " | base64 -d > " + remote);
    }

    private static void drain(InputStream in) throws Exception {
        byte[] buf = new byte[4096];
        try {
            while (in.read(buf) >= 0) { /* discard */ }
        } catch (java.io.IOException e) {
            // A finished shell with no unread bytes closes the stream. That is
            // not the wireless-debugging socket dying.
            if (!ShellStreams.commandFinished(e)) throw e;
        }
    }

    private static String randomToken() {
        byte[] b = new byte[24];
        new SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte v : b) sb.append(String.format(Locale.US, "%02x", v));
        return sb.toString();
    }
}
