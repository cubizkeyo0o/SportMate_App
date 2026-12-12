package com.sportmate.app.domain.model;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.io.OutputStream;

/** A photo to upload, read only while it is being sent (e.g. a photo the user picked). */
public interface PhotoSource {
    /** MIME type such as {@code "image/jpeg"}; the backend checks the content itself. */
    @NonNull
    String getContentType();

    /** Writes the photo's bytes; may be called again if the upload is retried. */
    void writeTo(@NonNull OutputStream out) throws IOException;
}
