// SPDX-License-Identifier: Apache-2.0
package com.meridian.core.bridge;

import android.content.Context;

import androidx.annotation.NonNull;

import com.meridian.core.model.ModelLibrary;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Downloads a recommended GGUF only after the user confirms in the UI.
 * Never starts by itself.
 */
public final class ModelDownloader {
    public interface Callback {
        void onProgress(long downloaded, long total);
        void onDone(@NonNull ModelLibrary.ModelInfo info);
        void onError(@NonNull String message);
    }

    private final ModelLibrary library;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean(false);

    public ModelDownloader(@NonNull Context context, @NonNull ModelLibrary library) {
        this.library = library;
    }

    public boolean isBusy() { return busy.get(); }

    public void download(@NonNull String url, @NonNull String fileName, @NonNull Callback cb) {
        if (!busy.compareAndSet(false, true)) {
            cb.onError("download already running");
            return;
        }
        io.execute(() -> {
            File tmp = new File(library.root(), fileName + ".partial");
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(30_000);
                conn.setReadTimeout(60_000);
                conn.setInstanceFollowRedirects(true);
                conn.connect();
                int code = conn.getResponseCode();
                if (code >= 400) throw new java.io.IOException("HTTP " + code);
                long total = conn.getContentLengthLong();
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[64 * 1024];
                    long got = 0;
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        got += n;
                        cb.onProgress(got, total);
                    }
                    out.getFD().sync();
                }
                try (InputStream in = new FileInputStream(tmp)) {
                    ModelLibrary.ModelInfo info = library.importStream(in, fileName);
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                    cb.onDone(info);
                }
            } catch (Exception e) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                cb.onError(String.valueOf(e.getMessage()));
            } finally {
                if (conn != null) conn.disconnect();
                busy.set(false);
            }
        });
    }
}
