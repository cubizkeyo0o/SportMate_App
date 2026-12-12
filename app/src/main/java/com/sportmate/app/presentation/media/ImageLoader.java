package com.sportmate.app.presentation.media;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.sportmate.app.R;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Loads photos into ImageViews: downloads on a small thread pool (through a client that never sends the
 * access token and caches on disk), scales each photo down to the width it is shown at, and keeps recent
 * ones in memory. A view in a recycled list row shows only the photo it was last asked for.
 */
@Singleton
public final class ImageLoader {
    /** Larger downloads are not decoded; uploads are at most 5 MB. */
    private static final long MAX_DOWNLOAD_BYTES = 12L * 1024 * 1024;

    private final OkHttpClient client;
    private final HttpUrl apiBaseUrl;
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final Handler mainThread = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> memory;

    @Inject
    public ImageLoader(@Named("images") OkHttpClient client, @Named("apiBaseUrl") HttpUrl apiBaseUrl) {
        this.client = client;
        this.apiBaseUrl = apiBaseUrl;
        int cacheBytes = (int) Math.min(Runtime.getRuntime().maxMemory() / 8, 64L * 1024 * 1024);
        this.memory = new LruCache<String, Bitmap>(cacheBytes) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    /**
     * Shows the photo at {@code url} (absolute, or relative to the API base URL) in {@code view}, scaled
     * for a view about {@code widthPx} wide. The view is cleared until the photo arrives, and stays
     * empty when there is none or it cannot be loaded.
     */
    public void load(@NonNull ImageView view, @Nullable String url, int widthPx) {
        HttpUrl resolved = resolve(apiBaseUrl, url);
        if (resolved == null) {
            view.setTag(R.id.image_loader_key, null);
            view.setImageDrawable(null);
            return;
        }
        String key = resolved + "#" + widthPx;
        view.setTag(R.id.image_loader_key, key);
        Bitmap cached = memory.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);
        executor.execute(() -> {
            if (!key.equals(tagOf(view))) {
                return; // the row was reused for another photo before the download started
            }
            Bitmap bitmap = download(resolved, widthPx);
            if (bitmap == null) {
                return;
            }
            memory.put(key, bitmap);
            mainThread.post(() -> {
                if (key.equals(tagOf(view))) {
                    view.setImageBitmap(bitmap);
                }
            });
        });
    }

    /** Like {@link #load(ImageView, String, int)}, then runs {@code done} on the main thread either way. */
    public void load(@NonNull ImageView view, @Nullable String url, int widthPx, @NonNull Runnable done) {
        HttpUrl resolved = resolve(apiBaseUrl, url);
        String key = resolved == null ? null : resolved + "#" + widthPx;
        if (key == null || memory.get(key) != null) {
            load(view, url, widthPx);
            done.run();
            return;
        }
        view.setTag(R.id.image_loader_key, key);
        view.setImageDrawable(null);
        executor.execute(() -> {
            Bitmap bitmap = download(resolved, widthPx);
            if (bitmap != null) {
                memory.put(key, bitmap);
            }
            mainThread.post(() -> {
                if (key.equals(tagOf(view)) && bitmap != null) {
                    view.setImageBitmap(bitmap);
                }
                done.run();
            });
        });
    }

    @Nullable
    private Bitmap download(HttpUrl url, int widthPx) {
        Request request = new Request.Builder().url(url).build();
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null || body.contentLength() > MAX_DOWNLOAD_BYTES) {
                return null;
            }
            byte[] bytes = body.bytes();
            if (bytes.length > MAX_DOWNLOAD_BYTES) {
                return null;
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sampleSize(bounds.outWidth, widthPx);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    @Nullable
    private static Object tagOf(ImageView view) {
        return view.getTag(R.id.image_loader_key);
    }

    /** The URL to download: absolute as is, or resolved against the API base URL; null when unusable. */
    @VisibleForTesting
    @Nullable
    static HttpUrl resolve(@NonNull HttpUrl apiBaseUrl, @Nullable String url) {
        if (url == null || url.trim().isEmpty()) {
            return null;
        }
        return apiBaseUrl.resolve(url.trim());
    }

    /** The largest power of two that keeps the decoded photo at least {@code targetWidth} wide. */
    @VisibleForTesting
    static int sampleSize(int width, int targetWidth) {
        int sample = 1;
        if (targetWidth <= 0) {
            return sample;
        }
        while (width / (sample * 2) >= targetWidth) {
            sample *= 2;
        }
        return sample;
    }
}
