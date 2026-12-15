package com.group3.fesnews.controller;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import com.group3.fesnews.util.TextHelper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageLoader {
    private static final String TAG = "FesnewsImageLoader";
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 13)";
    private static final String DATA_IMAGE_PREFIX = "data:image/";
    private static final int AVATAR_MAX_SIZE_PX = 256;
    private static final int AVATAR_JPEG_QUALITY = 80;
    public static final int DEFAULT_PLACEHOLDER = android.R.drawable.ic_menu_gallery;

    private static final ExecutorService executor = Executors.newFixedThreadPool(4);
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> memoryCache = new LruCache<>(30);

    public interface BitmapCallback {
        void onLoaded(Bitmap bitmap);
    }

    public static void load(String urlString, ImageView imageView) {
        load(urlString, imageView, DEFAULT_PLACEHOLDER);
    }

    public static void load(String urlString, ImageView imageView, int placeholderRes) {
        imageView.setImageResource(placeholderRes);
        if (TextHelper.isBlank(urlString)) {
            return;
        }

        imageView.setTag(urlString);
        Bitmap cached = memoryCache.get(urlString);
        if (cached != null) {
            imageView.setImageBitmap(cached);
            return;
        }

        executor.execute(() -> {
            Bitmap bitmap = fetchAndCache(urlString, 10000, 15000);
            if (bitmap != null) {
                mainHandler.post(() -> {
                    if (urlString.equals(imageView.getTag())) {
                        imageView.setImageBitmap(bitmap);
                    }
                });
            }
        });
    }

    public static void loadBitmap(String urlString, BitmapCallback callback) {
        if (TextHelper.isBlank(urlString) || callback == null) return;
        Bitmap cached = memoryCache.get(urlString);
        if (cached != null) {
            callback.onLoaded(cached);
            return;
        }
        executor.execute(() -> {
            Bitmap bitmap = fetchAndCache(urlString, 5000, 5000);
            if (bitmap != null) {
                mainHandler.post(() -> callback.onLoaded(bitmap));
            }
        });
    }

    /**
     * Reads a device image URI, fixes orientation, center-crops & scales to 256x256 JPEG,
     * and returns a data URI ready to store in Account.avatarUrl.
     */
    public static String encodeAvatarFromUri(Context context, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Không thể đọc tệp ảnh đã chọn.");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Tệp đã chọn không phải hình ảnh hợp lệ.");
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, AVATAR_MAX_SIZE_PX * 2);
        Bitmap decoded;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Không thể đọc tệp ảnh đã chọn.");
            decoded = BitmapFactory.decodeStream(in, null, opts);
        }
        if (decoded == null) {
            throw new IOException("Không thể giải mã hình ảnh.");
        }

        Bitmap oriented = applyExifRotation(context, uri, decoded);
        Bitmap square = centerCropAndScale(oriented, AVATAR_MAX_SIZE_PX);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        square.compress(Bitmap.CompressFormat.JPEG, AVATAR_JPEG_QUALITY, out);
        String dataUri = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        memoryCache.put(dataUri, square);
        if (oriented != decoded) decoded.recycle();
        if (square != oriented) oriented.recycle();
        return dataUri;
    }

    private static int calculateInSampleSize(int width, int height, int reqSize) {
        int sampleSize = 1;
        while ((width / sampleSize) > reqSize * 2 && (height / sampleSize) > reqSize * 2) {
            sampleSize *= 2;
        }
        return sampleSize;
    }

    private static Bitmap applyExifRotation(Context context, Uri uri, Bitmap bitmap) {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) return bitmap;
            int orientation = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            int degrees = 0;
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) degrees = 90;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) degrees = 180;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) degrees = 270;
            if (degrees == 0) return bitmap;
            Matrix matrix = new Matrix();
            matrix.postRotate(degrees);
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (Exception ignored) {
            return bitmap;
        }
    }

    private static Bitmap centerCropAndScale(Bitmap bitmap, int targetSize) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int side = Math.min(w, h);
        Bitmap square = Bitmap.createBitmap(bitmap, (w - side) / 2, (h - side) / 2, side, side);
        if (side <= targetSize) return square;
        Bitmap scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true);
        if (scaled != square) square.recycle();
        return scaled;
    }

    private static Bitmap fetchAndCache(String urlString, int connectTimeoutMs, int readTimeoutMs) {
        if (urlString.startsWith(DATA_IMAGE_PREFIX)) {
            Bitmap decoded = decodeDataUri(urlString);
            if (decoded != null) memoryCache.put(urlString, decoded);
            return decoded;
        }

        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(readTimeoutMs);
            conn.setRequestProperty("User-Agent", USER_AGENT);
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
                    return bitmap;
                }
                Log.w(TAG, "Response was not a decodable bitmap: host=" + url.getHost()
                        + ", contentType=" + contentType);
            }
        } catch (Exception e) {
            Log.w(TAG, "Image request failed: " + describeUrl(urlString)
                    + " (" + e.getClass().getSimpleName() + ": " + e.getMessage() + ")");
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private static Bitmap decodeDataUri(String dataUri) {
        int commaIndex = dataUri.indexOf("base64,");
        if (commaIndex < 0) return null;
        try {
            byte[] bytes = Base64.decode(dataUri.substring(commaIndex + "base64,".length()), Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            Log.w(TAG, "Failed to decode data URI bitmap: " + e.getMessage());
            return null;
        }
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
