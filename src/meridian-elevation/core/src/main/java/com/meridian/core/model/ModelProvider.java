// SPDX-License-Identifier: Apache-2.0
package com.meridian.core.model;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Read-only GGUF access for family apps (signature permission {@link ModelLibrary#PERMISSION}).
 * <ul>
 *   <li>{@code content://com.meridian.core.models/models} → rows:
 *       {@code id, name, size, quant, uri} (uri is a content:// openFile target; no filesystem path)</li>
 *   <li>{@code content://com.meridian.core.models/file/<id>} → openFile("r")</li>
 * </ul>
 */
public final class ModelProvider extends ContentProvider {
    private static final int MATCH_LIST = 1;
    private static final int MATCH_FILE = 2;
    private static final UriMatcher MATCHER = new UriMatcher(UriMatcher.NO_MATCH);
    static {
        MATCHER.addURI(ModelLibrary.AUTHORITY, "models", MATCH_LIST);
        MATCHER.addURI(ModelLibrary.AUTHORITY, "file/*", MATCH_FILE);
    }

    private ModelLibrary library;

    @Override public boolean onCreate() {
        library = new ModelLibrary(getContext());
        return true;
    }

    @Nullable @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection,
                        @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        if (MATCHER.match(uri) != MATCH_LIST) return null;
        MatrixCursor c = new MatrixCursor(new String[]{"id", "name", "size", "quant", "uri"});
        for (ModelLibrary.ModelInfo m : library.list()) {
            // A multi-part GGUF cannot be opened through one file descriptor (llama.cpp finds the
            // other parts by file name), so only single-file models are shared.
            if (m.parts > 1) continue;
            c.addRow(new Object[]{
                    m.id, m.name, m.size, m.quant, library.contentUriFor(m.id).toString()
            });
        }
        return c;
    }

    @Nullable @Override
    public ParcelFileDescriptor openFile(@NonNull Uri uri, @NonNull String mode) throws FileNotFoundException {
        if (MATCHER.match(uri) != MATCH_FILE) throw new FileNotFoundException(uri.toString());
        if (!"r".equals(mode)) throw new SecurityException("models are read-only");
        String id = uri.getLastPathSegment();
        File f = library.resolveById(id == null ? "" : Uri.decode(id));
        if (f != null && HfHub.siblingNames(f.getName()).size() > 1) throw new FileNotFoundException("multi-part model");
        if (f == null) throw new FileNotFoundException(id);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Nullable @Override public String getType(@NonNull Uri uri) {
        switch (MATCHER.match(uri)) {
            case MATCH_LIST: return "vnd.android.cursor.dir/vnd.meridian.model";
            case MATCH_FILE: return "application/octet-stream";
            default: return null;
        }
    }

    @Nullable @Override public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        throw new UnsupportedOperationException();
    }
    @Override public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }
    @Override public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection,
                                @Nullable String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }
}
