package com.group3.fesnews.controller;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageLoader {
    private static final String TAG = "FesnewsImageLoader";
    private static final ExecutorService executor = Executors.newFixedThreadPool(4);
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> memoryCache = new LruCache<>(30);

    public static void load(String urlString, ImageView imageView, int placeholderRes) {
        imageView.setImageResource(placeholderRes);
        if (urlString == null || urlString.trim().isEmpty()) {
            Log.w(TAG, "Image URL is empty for ImageView id=" + imageView.getId());
            return;
        }

        imageView.setTag(urlString);
        Bitmap cached = memoryCache.get(urlString);
        if (cached != null) {
            imageView.setImageBitmap(cached);
            return;
        }

        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(urlString);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)");
                conn.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8,*/*;q=0.5");
                conn.setInstanceFollowRedirects(true);
                conn.setDoInput(true);
                conn.connect();
                int responseCode = conn.getResponseCode();
                String contentType = conn.getContentType();
                if (responseCode < 200 || responseCode >= 300) {
                    throw new IllegalStateException("HTTP " + responseCode + " from " + url.getHost());
                }
                try (InputStream input = conn.getInputStream()) {
                    Bitmap bitmap = BitmapFactory.decodeStream(input);
                    if (bitmap != null) {
                        memoryCache.put(urlString, bitmap);
                        mainHandler.post(() -> {
                            if (urlString.equals(imageView.getTag())) {
                                imageView.setImageBitmap(bitmap);
                            }
                        });
                    } else {
                        Log.w(TAG, "Response was not a decodable bitmap: host=" + url.getHost()
                                + ", contentType=" + contentType);
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Image request failed: " + describeUrl(urlString)
                        + " (" + e.getClass().getSimpleName() + ": " + e.getMessage() + ")");
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }
    public interface BitmapCallback {
        void onLoaded(Bitmap bitmap);
    }

    public static void loadBitmap(String urlString, BitmapCallback callback) {
        if (urlString == null || urlString.trim().isEmpty()) return;
        Bitmap cached = memoryCache.get(urlString);
        if (cached != null) {
            callback.onLoaded(cached);
            return;
        }
        executor.execute(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)");
                try (InputStream in = conn.getInputStream()) {
                    Bitmap b = BitmapFactory.decodeStream(in);
                    if (b != null) {
                        memoryCache.put(urlString, b);
                        mainHandler.post(() -> callback.onLoaded(b));
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Bitmap request failed: " + describeUrl(urlString)
                        + " (" + e.getClass().getSimpleName() + ": " + e.getMessage() + ")");
            }
        });
    }

    private static String describeUrl(String rawUrl) {
        try {
            URL url = new URL(rawUrl);
            return url.getProtocol() + "://" + url.getHost() + url.getPath();
        } catch (Exception ignored) {
            return "invalid URL";
        }
    }
}
