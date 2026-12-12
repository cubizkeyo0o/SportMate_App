package com.sportmate.app.presentation.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import okhttp3.HttpUrl;

public class ImageLoaderTest {
    private static final HttpUrl BASE = HttpUrl.get("http://10.0.2.2:5000/");

    @Test
    public void uploadedPhotosResolveAgainstTheApiBaseUrl() {
        assertEquals("http://10.0.2.2:5000/api/v1/media/0123456789abcdef0123456789abcdef.jpg",
                ImageLoader.resolve(BASE, "/api/v1/media/0123456789abcdef0123456789abcdef.jpg").toString());
    }

    @Test
    public void absoluteUrlsAreKept() {
        String pexels = "https://images.pexels.com/photos/1378425/pexels-photo-1378425.jpeg?auto=compress&w=1280";
        assertEquals(pexels, ImageLoader.resolve(BASE, pexels).toString());
    }

    @Test
    public void missingUrlsAreNotLoaded() {
        assertNull(ImageLoader.resolve(BASE, null));
        assertNull(ImageLoader.resolve(BASE, "  "));
    }

    @Test
    public void photosAreScaledDownByPowersOfTwoButNeverBelowTheTargetWidth() {
        assertEquals(1, ImageLoader.sampleSize(1000, 800));
        assertEquals(2, ImageLoader.sampleSize(1280, 640));
        assertEquals(4, ImageLoader.sampleSize(4000, 900));
        assertEquals(1, ImageLoader.sampleSize(300, 800));
        assertEquals(1, ImageLoader.sampleSize(4000, 0));
    }
}
