/*
 * Hugging Face Hub client for GGUF models (public API, no token needed; an optional user token is
 * sent only to huggingface.co, never to the CDN it redirects to).
 * Search, per-repo GGUF file list with LFS size and SHA-256, fit marking from device RAM,
 * resumable download that starts only on an explicit tap and is verified with SHA-256.
 * Inference stays on the phone: this class only lists and downloads files.
 */
package com.meridian.core.model;

import android.os.StatFs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HfHub {
    public static final String HOST = "huggingface.co";
    public static final String BASE = "https://" + HOST;
    /** Browser page: GGUF models, most downloaded first. */
    public static final String BROWSE_URL = BASE + "/models?library=gguf&sort=downloads";

    public static final String FITS = "fits", TIGHT = "tight", TOO_BIG = "too_big";

    private static final Pattern REPO = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,95}/[A-Za-z0-9][A-Za-z0-9._-]{0,95}$");
    private static final Pattern QUANT = Pattern.compile(
            "(?i)(?:^|[^A-Za-z0-9])(IQ[1-4]_[A-Z0-9_]*?|Q[2-8]_[0-9KSMLX_]*?|Q[2-8]_[0-9]|BF16|F16|F32|FP16)(?=[.-]|$)");
    private static final Pattern SPLIT = Pattern.compile("(?i)-\\d{5}-of-\\d{5}\\.gguf$");
    private static final Pattern SPLIT_NUM = Pattern.compile("(?i)-(\\d{5})-of-(\\d{5})\\.gguf$");
    /** Preferred quantizations for phones, best first. */
    private static final String[] PREFERRED = { "Q4_K_M", "Q4_K_S", "IQ4_XS", "Q4_0", "IQ4_NL", "Q5_K_M", "Q5_K_S", "Q3_K_M", "Q6_K", "Q8_0" };
    private static final long SPACE_MARGIN = 200L * 1024 * 1024;

    public interface Progress { void onProgress(long done, long total, String phase); }

    public static final class Repo {
        public final String id; public final long downloads; public final long likes; public final boolean gated;
        Repo(String id, long downloads, long likes, boolean gated) { this.id = id; this.downloads = downloads; this.likes = likes; this.gated = gated; }
        public String pageUrl() { return BASE + "/" + id; }
        public JSONObject toJson() throws Exception {
            return new JSONObject().put("id", id).put("downloads", downloads).put("likes", likes).put("gated", gated).put("page", pageUrl());
        }
    }

    public static final class GgufFile {
        public final String repo, path, sha256, quant; public final long bytes; public final boolean split;
        /** Number of files: 1, or N for a multi-part GGUF (bytes is then the total of all parts). */
        public int parts = 1;
        /** For a multi-part GGUF: every part in order (part 1 first), each with its own size and SHA-256. */
        public List<GgufFile> partList = new ArrayList<>();
        public String fit = FITS; public boolean recommended;
        public GgufFile(String repo, String path, long bytes, String sha256) {
            this.repo = repo; this.path = path; this.bytes = bytes; this.sha256 = sha256 == null ? "" : sha256;
            this.quant = quantOf(path); this.split = SPLIT.matcher(path).find();
        }
        public String url() { return BASE + "/" + repo + "/resolve/main/" + encodePath(path); }
        public String pageUrl() { return BASE + "/" + repo + "/blob/main/" + encodePath(path); }
        /** Safe local file name (basename only). */
        public String fileName() { return safeName(path); }
        public JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject().put("repo", repo).put("path", path).put("name", fileName()).put("bytes", bytes)
                    .put("sha256", sha256).put("quant", quant).put("split", split).put("parts", parts).put("fit", fit)
                    .put("recommended", recommended).put("page", pageUrl());
            if (!partList.isEmpty()) {
                JSONArray a = new JSONArray();
                for (GgufFile q : partList) a.put(new JSONObject().put("path", q.path).put("bytes", q.bytes).put("sha256", q.sha256));
                o.put("partFiles", a);
            }
            return o;
        }
        public static GgufFile fromJson(JSONObject o) {
            GgufFile f = new GgufFile(o.optString("repo"), o.optString("path"), o.optLong("bytes"), o.optString("sha256"));
            f.fit = o.optString("fit", FITS);
            JSONArray a = o.optJSONArray("partFiles");
            if (a != null) {
                for (int i = 0; i < a.length() && i < 99; i++) {
                    JSONObject q = a.optJSONObject(i);
                    if (q != null) f.partList.add(new GgufFile(f.repo, q.optString("path"), q.optLong("bytes"), q.optString("sha256")));
                }
                f.parts = f.partList.size();
            }
            return f;
        }
        private boolean validOne() {
            return validRepo(repo) && validPath(path) && bytes > 0 && sha256.matches("^[0-9a-f]{64}$");
        }
        public boolean valid() {
            if (!split) return validOne();
            return validRepo(repo) && validParts(this);
        }
    }

    private HfHub() {}

    public static boolean validRepo(String r) { return r != null && REPO.matcher(r).matches(); }

    public static boolean validPath(String p) {
        if (p == null || p.isEmpty() || p.length() > 300 || p.startsWith("/") || p.contains("\\")) return false;
        for (String s : p.split("/")) if (s.isEmpty() || s.equals("..") || s.equals(".")) return false;
        return p.toLowerCase(Locale.US).endsWith(".gguf");
    }

    public static String safeName(String path) {
        String base = path.substring(path.lastIndexOf('/') + 1);
        String s = base.replaceAll("[^A-Za-z0-9._-]", "_");
        if (s.startsWith(".")) s = "_" + s;
        return s;
    }

    static String encodePath(String path) {
        StringBuilder sb = new StringBuilder();
        for (String seg : path.split("/")) {
            if (sb.length() > 0) sb.append('/');
            try { sb.append(URLEncoder.encode(seg, "UTF-8").replace("+", "%20")); } catch (Exception e) { sb.append(seg); }
        }
        return sb.toString();
    }

    public static String quantOf(String name) {
        Matcher m = QUANT.matcher(name);
        String q = null;
        while (m.find()) q = m.group(1);
        return q == null ? "unknown" : q.toUpperCase(Locale.US).replace("FP16", "F16");
    }

    /**
     * Fit on this phone. The model is memory-mapped and needs roughly its file size plus the KV cache
     * and runtime (about 10 % + 350 MB). Android keeps a large share of RAM for itself, so a model
     * "fits" when that need stays under 55 % of total RAM and is "tight" up to 80 %.
     */
    public static String fit(long bytes, long totalRam) {
        if (totalRam <= 0) return TIGHT;
        double need = bytes * 1.10 + 350.0 * 1024 * 1024;
        if (need <= totalRam * 0.55) return FITS;
        if (need <= totalRam * 0.80) return TIGHT;
        return TOO_BIG;
    }

    /** Marks fit on each file and flags the single best pick for this phone. */
    public static void mark(List<GgufFile> files, long totalRam) {
        for (GgufFile f : files) { f.fit = fit(f.bytes, totalRam); f.recommended = false; }
        for (String q : PREFERRED) {
            for (GgufFile f : files) {
                if (!f.split && FITS.equals(f.fit) && q.equals(f.quant)) { f.recommended = true; return; }
            }
        }
    }

    public static List<Repo> search(String query, String token, int limit) throws Exception {
        String q = query == null ? "" : query.trim();
        if (q.length() > 100) q = q.substring(0, 100);
        String url = BASE + "/api/models?filter=gguf&sort=downloads&direction=-1&limit=" + Math.max(1, Math.min(limit, 50))
                + (q.isEmpty() ? "" : "&search=" + URLEncoder.encode(q, "UTF-8"));
        JSONArray a = new JSONArray(getText(url, token));
        List<Repo> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String id = o.optString("id", o.optString("modelId"));
            if (!validRepo(id) || o.optBoolean("private", false)) continue;
            Object g = o.opt("gated");
            boolean gated = g instanceof Boolean ? (Boolean) g : (g instanceof String && !"false".equals(g));
            out.add(new Repo(id, o.optLong("downloads"), o.optLong("likes"), gated));
        }
        return out;
    }

    /** All GGUF files in a repo (main branch, recursive) with LFS size and SHA-256, fit-marked. */
    public static List<GgufFile> files(String repo, String token, long totalRam) throws Exception {
        if (!validRepo(repo)) throw new IllegalArgumentException("Bad repository name");
        JSONArray a = new JSONArray(getText(BASE + "/api/models/" + repo + "/tree/main?recursive=true", token));
        List<GgufFile> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String path = o.optString("path");
            if (!"file".equals(o.optString("type")) || !validPath(path)) continue;
            JSONObject lfs = o.optJSONObject("lfs");
            long size = lfs != null ? lfs.optLong("size", o.optLong("size")) : o.optLong("size");
            String sha = lfs != null ? lfs.optString("oid") : "";
            if (path.toLowerCase(Locale.US).contains("mmproj")) continue; // vision projectors are not chat models
            out.add(new GgufFile(repo, path, size, sha));
        }
        out = groupSplits(out);
        out.sort((x, y) -> Long.compare(x.bytes, y.bytes));
        mark(out, totalRam);
        return out;
    }


    /**
     * A multi-part entry is valid only when it lists parts 00001..N of the same N, all from the same
     * repo and folder with the same base name, each with its own size and SHA-256, and the entry's
     * own path and size are part 1 and the total.
     */
    static boolean validParts(GgufFile f) {
        List<GgufFile> ps = f.partList;
        if (ps == null || ps.size() < 2 || ps.size() > 99 || ps.size() != f.parts) return false;
        String key = SPLIT.matcher(ps.get(0).path).replaceFirst("");
        long total = 0;
        for (int i = 0; i < ps.size(); i++) {
            GgufFile q = ps.get(i);
            if (!q.repo.equals(f.repo) || !q.validOne()) return false;
            Matcher m = SPLIT_NUM.matcher(q.path);
            if (!m.find()) return false;
            if (Integer.parseInt(m.group(1)) != i + 1 || Integer.parseInt(m.group(2)) != ps.size()) return false;
            if (!SPLIT.matcher(q.path).replaceFirst("").equals(key)) return false;
            total += q.bytes;
        }
        return f.path.equals(ps.get(0).path) && f.bytes == total;
    }

    /** Folds the parts of a multi-part GGUF into one entry (first part, total size) so fit marks are honest. */
    static List<GgufFile> groupSplits(List<GgufFile> in) {
        List<GgufFile> out = new ArrayList<>();
        java.util.Map<String, GgufFile> first = new java.util.LinkedHashMap<>();
        java.util.Map<String, long[]> sum = new java.util.HashMap<>();
        java.util.Map<String, List<GgufFile>> all = new java.util.HashMap<>();
        for (GgufFile f : in) {
            if (!f.split) { out.add(f); continue; }
            String key = SPLIT.matcher(f.path).replaceFirst("");
            long[] acc = sum.computeIfAbsent(key, k -> new long[2]);
            acc[0] += f.bytes; acc[1]++;
            all.computeIfAbsent(key, k -> new ArrayList<>()).add(f);
            GgufFile cur = first.get(key);
            if (cur == null || f.path.compareTo(cur.path) < 0) first.put(key, f);
        }
        for (java.util.Map.Entry<String, GgufFile> e : first.entrySet()) {
            GgufFile f = e.getValue();
            long[] acc = sum.get(e.getKey());
            GgufFile g = new GgufFile(f.repo, f.path, acc[0], f.sha256);
            g.parts = (int) acc[1];
            List<GgufFile> ps = all.get(e.getKey());
            ps.sort((x, y) -> x.path.compareTo(y.path));
            g.partList.addAll(ps);
            out.add(g);
        }
        return out;
    }

    /** Size the server reports for the file right now (HEAD on the resolve URL); -1 when unknown. */
    public static long probe(GgufFile f, String token) throws Exception {
        HttpURLConnection c = open(f.url(), token, "HEAD", -1);
        try {
            String linked = c.getHeaderField("X-Linked-Size");
            if (linked != null) return Long.parseLong(linked.trim());
            return c.getContentLengthLong();
        } finally { c.disconnect(); }
    }

    /**
     * Resumable download into dir. A single file lands as dir/fileName(). A multi-part GGUF downloads
     * every part in order, each resumable and SHA-256 verified on its own, and returns part 1, which is
     * the file llama.cpp opens (it finds the other parts next to it).
     */
    public static File download(File dir, GgufFile f, String token, AtomicBoolean cancel, Progress p) throws Exception {
        if (!f.valid()) throw new IllegalArgumentException("Incomplete file info; open the repository again");
        if (!f.split) return downloadOne(dir, f, token, cancel, p, 0, f.bytes);
        long remaining = 0;
        for (GgufFile q : f.partList) {
            File d = new File(dir, q.fileName());
            if (d.exists() && d.length() == q.bytes) continue;
            File part = new File(dir, q.fileName() + ".part");
            remaining += q.bytes - (part.exists() ? Math.min(part.length(), q.bytes) : 0);
        }
        long free = new StatFs(dir.getPath()).getAvailableBytes();
        if (free < remaining + SPACE_MARGIN) {
            throw new IllegalStateException("Not enough free storage for all " + f.parts + " parts: need " + mb(remaining + SPACE_MARGIN) + ", have " + mb(free));
        }
        File first = null;
        long offset = 0;
        for (GgufFile q : f.partList) {
            File d = downloadOne(dir, q, token, cancel, p, offset, f.bytes);
            if (first == null) first = d;
            offset += q.bytes;
        }
        return first;
    }

    /** True when every part of a multi-part entry (or the single file) is on disk at full size. */
    public static boolean complete(File dir, GgufFile f) {
        List<GgufFile> ps = f.split ? f.partList : java.util.Collections.singletonList(f);
        if (ps.isEmpty()) return false;
        for (GgufFile q : ps) {
            File d = new File(dir, q.fileName());
            if (!d.exists() || d.length() != q.bytes) return false;
        }
        return true;
    }

    /** Bytes already on disk for this entry (finished parts plus any .part file); 0 when nothing yet. */
    public static long partialBytes(File dir, GgufFile f) {
        List<GgufFile> ps = f.split ? f.partList : java.util.Collections.singletonList(f);
        long sum = 0;
        for (GgufFile q : ps) {
            File d = new File(dir, q.fileName());
            if (d.exists() && d.length() == q.bytes) { sum += q.bytes; continue; }
            File part = new File(dir, q.fileName() + ".part");
            if (part.exists()) sum += Math.min(part.length(), q.bytes);
        }
        return sum;
    }

    /** Server size check before downloading: every part must match the listing. */
    public static void checkSizes(GgufFile f, String token) throws Exception {
        List<GgufFile> ps = f.split ? f.partList : java.util.Collections.singletonList(f);
        for (GgufFile q : ps) {
            long size = probe(q, token);
            if (size > 0 && size != q.bytes) throw new IllegalStateException("Server size differs from the listed file (" + q.fileName() + "); not downloading.");
        }
    }

    /** True for part 2..N of a multi-part GGUF; those are loaded through part 1 and should not be listed alone. */
    public static boolean isLaterPart(String name) {
        Matcher m = SPLIT_NUM.matcher(name == null ? "" : name);
        return m.find() && Integer.parseInt(m.group(1)) > 1;
    }

    /** All local file names that belong to the same multi-part model as part 1 (including part 1). */
    public static List<String> siblingNames(String firstName) {
        List<String> out = new ArrayList<>();
        Matcher m = SPLIT_NUM.matcher(firstName == null ? "" : firstName);
        if (!m.find()) { out.add(firstName); return out; }
        int n = Integer.parseInt(m.group(2));
        String stem = firstName.substring(0, m.start());
        for (int i = 1; i <= n && i <= 99; i++) out.add(String.format(Locale.US, "%s-%05d-of-%05d.gguf", stem, i, n));
        return out;
    }

    private static File downloadOne(File dir, GgufFile f, String token, AtomicBoolean cancel, Progress p, long offset, long grandTotal) throws Exception {
        File dest = new File(dir, f.fileName());
        if (dest.exists() && dest.length() == f.bytes) return dest;
        File part = new File(dir, f.fileName() + ".part");
        long have = part.exists() ? part.length() : 0;
        if (have > f.bytes) { part.delete(); have = 0; }
        long free = new StatFs(dir.getPath()).getAvailableBytes();
        if (free < (f.bytes - have) + SPACE_MARGIN) {
            throw new IllegalStateException("Not enough free storage: need " + mb(f.bytes - have + SPACE_MARGIN) + ", have " + mb(free));
        }
        if (have < f.bytes) {
            HttpURLConnection c = open(f.url(), token, "GET", have);
            int code = c.getResponseCode();
            if (code == 200) have = 0;
            else if (code != 206) { c.disconnect(); throw new IllegalStateException("HTTP " + code); }
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(part, have > 0)) {
                byte[] buf = new byte[1 << 16];
                long done = have, lastTick = 0;
                int n;
                while ((n = in.read(buf)) >= 0) {
                    if (cancel != null && cancel.get()) throw new InterruptedException("Download paused; tap again to resume");
                    out.write(buf, 0, n);
                    done += n;
                    long now = System.currentTimeMillis();
                    if (now - lastTick > 400) { lastTick = now; p.onProgress(offset + done, grandTotal, "download"); }
                }
            } finally { c.disconnect(); }
        }
        if (part.length() != f.bytes) throw new IllegalStateException("Incomplete download (" + part.length() + " of " + f.bytes + " bytes); tap again to resume");
        p.onProgress(offset + f.bytes, grandTotal, "verify");
        if (!sha256(part).equalsIgnoreCase(f.sha256)) {
            part.delete();
            throw new IllegalStateException("SHA-256 mismatch on " + f.fileName() + "; that part was removed");
        }
        if (dest.exists()) dest.delete();
        if (!part.renameTo(dest)) throw new IOException("Could not finish writing the model file");
        return dest;
    }

    /** Opens a connection, following redirects by hand so the token never leaves huggingface.co. */
    private static HttpURLConnection open(String url, String token, String method, long rangeFrom) throws Exception {
        String cur = url;
        for (int hop = 0; hop < 6; hop++) {
            URL u = new URL(cur);
            if (!"https".equals(u.getProtocol())) throw new IOException("Refusing non-HTTPS redirect");
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod(method);
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            c.setRequestProperty("User-Agent", "Meridian/1 (Android)");
            if (rangeFrom > 0) c.setRequestProperty("Range", "bytes=" + rangeFrom + "-");
            if (token != null && !token.isEmpty() && HOST.equalsIgnoreCase(u.getHost())) {
                c.setRequestProperty("Authorization", "Bearer " + token);
            }
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new IOException("Redirect without location");
                cur = new URL(u, loc).toString();
                continue;
            }
            if (code == 401 || code == 403) {
                c.disconnect();
                throw new IOException("Gated or private model (HTTP " + code + "): accept its licence on huggingface.co and add your token");
            }
            if (code == 416) { c.disconnect(); throw new IOException("Server refused resume; delete the partial file and retry"); }
            if (code >= 400) { c.disconnect(); throw new IOException("HTTP " + code); }
            return c;
        }
        throw new IOException("Too many redirects");
    }

    private static String getText(String url, String token) throws Exception {
        HttpURLConnection c = open(url, token, "GET", -1);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) >= 0) {
                bo.write(buf, 0, n);
                if (bo.size() > 8 * 1024 * 1024) throw new IOException("Response too large");
            }
            return bo.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    public static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) >= 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    static String mb(long bytes) { return String.format(Locale.US, "%.0f MB", bytes / 1_048_576.0); }
}
