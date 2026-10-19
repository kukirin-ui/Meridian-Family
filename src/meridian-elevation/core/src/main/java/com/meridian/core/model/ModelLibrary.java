// SPDX-License-Identifier: Apache-2.0
package com.meridian.core.model;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** On-device GGUF library under {@code filesDir/models}. Core is the only writer. */
public final class ModelLibrary {
    public static final String AUTHORITY = "com.meridian.core.models";
    public static final String PERMISSION = "com.meridian.permission.CORE";

    private static final Pattern QUANT = Pattern.compile(
            "(Q[2-8]_[A-Z0-9_]+|IQ[1-4]_[A-Z0-9_]+|F16|F32|BF16)", Pattern.CASE_INSENSITIVE);

    private final File root;

    public ModelLibrary(@NonNull Context context) {
        root = new File(context.getFilesDir(), "models");
        //noinspection ResultOfMethodCallIgnored
        root.mkdirs();
    }

    @NonNull public File root() { return root; }

    @NonNull
    public synchronized List<ModelInfo> list() {
        File[] files = root.listFiles((d, n) -> n.toLowerCase(Locale.US).endsWith(".gguf"));
        if (files == null || files.length == 0) return Collections.emptyList();
        List<ModelInfo> out = new ArrayList<>(files.length);
        for (File f : files) {
            String name = f.getName();
            if (HfHub.isLaterPart(name)) continue;   // parts 2..N belong to part 1
            String id = name.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "-");
            List<String> sib = HfHub.siblingNames(name);
            long size = 0; int present = 0;
            for (String sn : sib) { File sf = new File(root, sn); if (sf.isFile()) { size += sf.length(); present++; } }
            out.add(new ModelInfo(id, stripExt(name), size, detectQuant(name), name, sib.size(), present));
        }
        return out;
    }

    @Nullable
    public synchronized File resolveById(@NonNull String id) {
        for (ModelInfo m : list()) {
            if (m.id.equals(id)) return new File(root, m.fileName);
        }
        return null;
    }

    @Nullable
    public synchronized File resolveFileName(@NonNull String fileName) {
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) return null;
        File f = new File(root, fileName);
        return f.isFile() ? f : null;
    }

    /** Copy an InputStream into the library as {@code fileName}. Returns the new info. */
    @NonNull
    public synchronized ModelInfo importStream(@NonNull InputStream in, @NonNull String fileName)
            throws IOException {
        String safe = new File(fileName).getName();
        if (!safe.toLowerCase(Locale.US).endsWith(".gguf")) {
            throw new IOException("only .gguf files are accepted");
        }
        File dest = new File(root, safe);
        File tmp = new File(root, safe + ".partial");
        try (OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
        if (dest.exists() && !dest.delete()) throw new IOException("cannot replace " + safe);
        if (!tmp.renameTo(dest)) throw new IOException("rename failed");
        String id = safe.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "-");
        return new ModelInfo(id, stripExt(safe), dest.length(), detectQuant(safe), safe, 1, 1);
    }

    public synchronized boolean deleteById(@NonNull String id) {
        File f = resolveById(id);
        if (f == null) return false;
        boolean ok = f.delete();
        for (String sn : HfHub.siblingNames(f.getName())) {   // a multi-part model goes away whole
            File sf = new File(root, sn);
            if (!sn.equals(f.getName()) && sf.isFile()) ok &= sf.delete();
            //noinspection ResultOfMethodCallIgnored
            new File(root, sn + ".part").delete();
        }
        return ok;
    }

    @NonNull
    public Uri contentUriFor(@NonNull String id) {
        return Uri.parse("content://" + AUTHORITY + "/file/" + Uri.encode(id));
    }

    @NonNull
    static String detectQuant(@NonNull String name) {
        Matcher m = QUANT.matcher(name);
        return m.find() ? m.group(1).toUpperCase(Locale.US) : "unknown";
    }

    @NonNull
    private static String stripExt(@NonNull String name) {
        int i = name.toLowerCase(Locale.US).lastIndexOf(".gguf");
        return i > 0 ? name.substring(0, i) : name;
    }

    public static final class ModelInfo {
        public final String id;
        public final String name;
        public final long size;
        public final String quant;
        public final String fileName;
        /** 1 for a normal file; N for a multi-part GGUF (size is then the total of the parts on disk). */
        public final int parts;
        public final int partsPresent;
        public ModelInfo(String id, String name, long size, String quant, String fileName, int parts, int partsPresent) {
            this.id = id; this.name = name; this.size = size; this.quant = quant; this.fileName = fileName;
            this.parts = parts; this.partsPresent = partsPresent;
        }
    }
}
