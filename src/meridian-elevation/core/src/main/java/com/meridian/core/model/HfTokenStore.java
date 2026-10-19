// SPDX-License-Identifier: Apache-2.0
package com.meridian.core.model;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Optional Hugging Face token: AES-GCM with a key that never leaves Android Keystore. Never logged. */
public final class HfTokenStore {
    private static final String KS = "AndroidKeyStore";
    private static final String ALIAS = "meridian_core_hf_v1";
    private static final String PREFS = "meridian_core_secrets";
    private static final String SLOT = "hf_token_blob";
    private final Context ctx;

    public HfTokenStore(Context c) { ctx = c.getApplicationContext(); }

    private SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance(KS);
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KS);
            kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build());
            kg.generateKey();
        }
        return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
    }

    public boolean put(String token) {
        try {
            String t = token == null ? "" : token.trim();
            if (t.isEmpty()) { prefs().edit().remove(SLOT).apply(); return true; }
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = c.getIV();
            byte[] ct = c.doFinal(t.getBytes(StandardCharsets.UTF_8));
            ByteBuffer b = ByteBuffer.allocate(4 + iv.length + ct.length);
            b.putInt(iv.length).put(iv).put(ct);
            prefs().edit().putString(SLOT, Base64.encodeToString(b.array(), Base64.NO_WRAP)).apply();
            return true;
        } catch (Exception e) { return false; }
    }

    public String get() {
        try {
            String s = prefs().getString(SLOT, null);
            if (s == null || s.isEmpty()) return "";
            ByteBuffer b = ByteBuffer.wrap(Base64.decode(s, Base64.NO_WRAP));
            byte[] iv = new byte[b.getInt()];
            b.get(iv);
            byte[] ct = new byte[b.remaining()];
            b.get(ct);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            return new String(c.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }

    public boolean has() { return !get().isEmpty(); }

    private SharedPreferences prefs() { return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
}
