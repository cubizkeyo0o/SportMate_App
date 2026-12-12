package com.sportmate.app.presentation.management;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;

import com.sportmate.app.domain.model.PhotoSource;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** A photo the user picked, read from its content URI only while it is uploaded. */
final class ContentPhotoSource implements PhotoSource {
    /** Returned by {@link #size} when the provider does not say. */
    static final long UNKNOWN_SIZE = -1;

    private final ContentResolver resolver;
    private final Uri uri;

    ContentPhotoSource(@NonNull ContentResolver resolver, @NonNull Uri uri) {
        this.resolver = resolver;
        this.uri = uri;
    }

    @NonNull
    @Override
    public String getContentType() {
        String type = resolver.getType(uri);
        return type == null ? "application/octet-stream" : type;
    }

    @Override
    public void writeTo(@NonNull OutputStream out) throws IOException {
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) {
                throw new FileNotFoundException("The photo cannot be read.");
            }
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
    }

    /** The photo's size in bytes, or {@link #UNKNOWN_SIZE}. */
    long size() {
        try (Cursor cursor = resolver.query(uri, new String[] {OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) {
                return cursor.getLong(0);
            }
        } catch (RuntimeException e) {
            // Some providers do not answer; the backend still checks the size.
        }
        return UNKNOWN_SIZE;
    }
}
