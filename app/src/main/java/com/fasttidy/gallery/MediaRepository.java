package com.fasttidy.gallery;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.ImageDecoder;
import android.media.ExifInterface;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Reads local images/videos and decodes bitmaps off the UI thread. */
public class MediaRepository {
    public interface Callback<T> {
        void onResult(T value);
    }

    private static final int MAX_ITEMS = 20000;

    private final Context appContext;
    private final ContentResolver resolver;
    private final ExecutorService imageExecutor = Executors.newFixedThreadPool(2);
    private final ExecutorService queryExecutor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache;
    private final LruCache<String, Bitmap> thumbCache;

    public MediaRepository(Context context) {
        appContext = context.getApplicationContext();
        resolver = appContext.getContentResolver();
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024L / 5L);
        cache = new LruCache<String, Bitmap>(Math.min(maxKb, 96 * 1024)) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return Math.max(1, value.getByteCount() / 1024);
            }
        };
        thumbCache = new LruCache<String, Bitmap>(Math.min(maxKb, 22 * 1024)) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return Math.max(1, value.getByteCount() / 1024);
            }
        };
    }

    public void shutdown() {
        imageExecutor.shutdownNow();
        queryExecutor.shutdownNow();
        cache.evictAll();
        thumbCache.evictAll();
    }

    /** Clears both preview and thumbnail memory caches; returns freed KB approximation. */
    public void clearCaches() {
        cache.evictAll();
        thumbCache.evictAll();
    }

    private LruCache<String, Bitmap> cacheFor(int targetPx) {
        return targetPx <= 512 ? thumbCache : cache;
    }

    /** Returns a cached bitmap (if any) without triggering a decode. */
    public Bitmap peek(MediaItem item, int targetPx) {
        if (item == null) return null;
        String key = "p:" + item.cacheKey() + "@" + targetPx;
        Bitmap hit = cacheFor(targetPx).get(key);
        return hit != null && !hit.isRecycled() ? hit : null;
    }

    public void queryMedia(final Callback<List<MediaItem>> callback) {
        queryExecutor.execute(() -> {
            List<MediaItem> result;
            try {
                result = queryInternal();
            } catch (Throwable t) {
                result = new ArrayList<>();
            }
            final List<MediaItem> out = result;
            main.post(() -> callback.onResult(out));
        });
    }

    private List<MediaItem> queryInternal() {
        List<MediaItem> out = new ArrayList<>();
        queryCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, out);
        queryCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, out);
        Collections.sort(out, (a, b) -> {
            int c = Long.compare(b.dateMs, a.dateMs);
            if (c != 0) return c;
            return Long.compare(b.id, a.id);
        });
        if (out.size() > MAX_ITEMS) {
            out = new ArrayList<>(out.subList(0, MAX_ITEMS));
        }
        return out;
    }

    private void queryCollection(Uri collection, boolean video, List<MediaItem> out) {
        List<String> cols = new ArrayList<>();
        cols.add(MediaStore.MediaColumns._ID);
        cols.add(MediaStore.MediaColumns.DISPLAY_NAME);
        cols.add(MediaStore.MediaColumns.MIME_TYPE);
        cols.add(MediaStore.MediaColumns.SIZE);
        cols.add(MediaStore.MediaColumns.DATE_ADDED);
        cols.add(MediaStore.MediaColumns.DATE_MODIFIED);
        cols.add(MediaStore.MediaColumns.WIDTH);
        cols.add(MediaStore.MediaColumns.HEIGHT);
        cols.add(MediaStore.MediaColumns.BUCKET_ID);
        cols.add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME);
        cols.add(MediaStore.MediaColumns.DATA);
        if (Build.VERSION.SDK_INT >= 29) {
            cols.add(MediaStore.MediaColumns.RELATIVE_PATH);
        }
        if (video) {
            cols.add(MediaStore.Video.Media.DURATION);
        }
        String selection = null;
        if (Build.VERSION.SDK_INT >= 30) {
            selection = MediaStore.MediaColumns.IS_TRASHED + " = 0";
        }
        String[] projection = cols.toArray(new String[0]);
        Cursor cursor = null;
        try {
            cursor = resolver.query(collection, projection, selection, null, null);
            if (cursor == null) return;
            final int iId = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
            final int iName = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
            final int iMime = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE);
            final int iSize = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
            final int iAdded = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED);
            final int iMod = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED);
            final int iW = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH);
            final int iH = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT);
            final int iBucket = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME);
            final int iRel = cursor.getColumnIndex(Build.VERSION.SDK_INT >= 29
                    ? MediaStore.MediaColumns.RELATIVE_PATH : MediaStore.MediaColumns.DATA);
            final int iData = cursor.getColumnIndex(MediaStore.MediaColumns.DATA);
            final int iDur = video ? cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION) : -1;

            while (cursor.moveToNext()) {
                try {
                    MediaItem item = new MediaItem();
                    item.id = cursor.getLong(iId);
                    item.uri = ContentUris.withAppendedId(collection, item.id);
                    item.isVideo = video;
                    String name = cursor.getString(iName);
                    item.displayName = name == null ? "" : name;
                    String mime = cursor.getString(iMime);
                    item.mimeType = mime == null ? "" : mime;
                    item.size = cursor.isNull(iSize) ? 0 : cursor.getLong(iSize);
                    long added = cursor.isNull(iAdded) ? 0 : cursor.getLong(iAdded);
                    long modified = cursor.isNull(iMod) ? 0 : cursor.getLong(iMod);
                    item.dateMs = added > 0 ? added * 1000L : modified * 1000L;
                    item.width = cursor.isNull(iW) ? 0 : cursor.getInt(iW);
                    item.height = cursor.isNull(iH) ? 0 : cursor.getInt(iH);
                    String bucket = cursor.isNull(iBucket) ? null : cursor.getString(iBucket);
                    item.bucketName = bucket == null ? "" : bucket.trim();

                    String raw = iRel >= 0 && !cursor.isNull(iRel) ? cursor.getString(iRel) : null;
                    String abs = iData >= 0 && !cursor.isNull(iData) ? cursor.getString(iData) : null;
                    if (Build.VERSION.SDK_INT >= 29) {
                        item.relativePath = normalizeDir(raw);
                    } else {
                        item.absolutePath = raw == null ? "" : raw;
                        item.relativePath = relativeFromAbsolute(item.absolutePath);
                    }
                    if (abs != null && !abs.isEmpty()) {
                        item.absolutePath = abs;
                    }
                    if ((item.absolutePath == null || item.absolutePath.isEmpty()) && !item.relativePath.isEmpty()) {
                        item.absolutePath = new java.io.File(Environment.getExternalStorageDirectory(),
                                item.relativePath + item.displayName).getAbsolutePath();
                    }
                    if (item.bucketName.isEmpty()) {
                        item.bucketName = bucketFromRelative(item.relativePath);
                    }
                    if (item.bucketName.isEmpty()) item.bucketName = "其他";
                    if (iDur >= 0 && !cursor.isNull(iDur)) {
                        item.durationMs = cursor.getLong(iDur);
                    }
                    if (item.mimeType.isEmpty()) {
                        item.mimeType = guessMime(item.displayName, video);
                    }
                    out.add(item);
                } catch (Exception ignored) {
                    // Skip a malformed row rather than failing the whole library.
                }
            }
        } catch (Throwable ignored) {
            // SecurityException / provider problems are handled by the empty result path.
        } finally {
            if (cursor != null) {
                try { cursor.close(); } catch (Exception ignored) {}
            }
        }
    }

    public static String normalizeDir(String raw) {
        if (raw == null) return "";
        String s = raw.trim().replace('\\', '/');
        while (s.startsWith("/")) s = s.substring(1);
        if (!s.isEmpty() && !s.endsWith("/")) s = s + "/";
        return s;
    }

    public static String relativeFromAbsolute(String absolute) {
        if (absolute == null || absolute.isEmpty()) return "";
        String root = Environment.getExternalStorageDirectory().getAbsolutePath();
        String s = absolute.replace('\\', '/');
        if (!s.startsWith(root)) return "";
        String rel = s.substring(root.length());
        int cut = rel.lastIndexOf('/');
        if (cut < 0) return "";
        return normalizeDir(rel.substring(0, cut));
    }

    public static String bucketFromRelative(String relative) {
        String dir = normalizeDir(relative);
        String[] parts = dir.split("/");
        if (parts.length >= 2) return parts[1];
        if (parts.length == 1 && !parts[0].isEmpty()) return parts[0];
        return "";
    }

    public static String guessMime(String name, boolean video) {
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".heic") || lower.endsWith(".heif")) return "image/heif";
        if (video) {
            if (lower.endsWith(".webm")) return "video/webm";
            if (lower.endsWith(".mkv")) return "video/x-matroska";
            if (lower.endsWith(".mov")) return "video/quicktime";
            if (lower.endsWith(".3gp")) return "video/3gpp";
            return "video/mp4";
        }
        return "image/jpeg";
    }

    /** Loads a screen-sized preview (full image for photos, cover frame for videos). */
    public void loadPreview(final MediaItem item, final int targetPx, final Callback<Bitmap> callback) {
        final String key = "p:" + item.cacheKey() + "@" + targetPx;
        final LruCache<String, Bitmap> bucket = cacheFor(targetPx);
        Bitmap hit = bucket.get(key);
        if (hit != null && !hit.isRecycled()) {
            callback.onResult(hit);
            return;
        }
        imageExecutor.execute(() -> {
            Bitmap bmp = null;
            try {
                if (item.isVideo) {
                    bmp = decodeVideoFrame(item, targetPx);
                } else {
                    bmp = decodeImage(item, targetPx);
                    if (bmp == null) bmp = decodeWithThumbnailApi(item, targetPx);
                }
            } catch (Throwable ignored) {
                try {
                    bmp = decodeWithThumbnailApi(item, targetPx);
                } catch (Throwable ignored2) {
                    bmp = null;
                }
            }
            if (bmp != null) {
                synchronized (bucket) {
                    bucket.put(key, bmp);
                }
            }
            final Bitmap out = bmp;
            main.post(() -> callback.onResult(out));
        });
    }

    /** Loads a small thumbnail suitable for album covers and the pending tray. */
    public void loadThumb(final MediaItem item, final int sizePx, final Callback<Bitmap> callback) {
        loadPreview(item, sizePx, callback);
    }

    private Bitmap decodeImage(MediaItem item, int targetPx) throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            ImageDecoder.Source source = ImageDecoder.createSource(resolver, item.uri);
            return ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
                int w = info.getSize().getWidth();
                int h = info.getSize().getHeight();
                int max = Math.max(w, h);
                if (max > targetPx && max > 0) {
                    float scale = targetPx / (float) max;
                    decoder.setTargetSize(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)));
                }
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(item.uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int max = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (max / (sample * 2) >= targetPx) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bmp;
        try (InputStream in = resolver.openInputStream(item.uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) return null;
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream in = resolver.openInputStream(item.uri)) {
            ExifInterface exif = new ExifInterface(in);
            orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (Exception ignored) {}
        Matrix m = new Matrix();
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90) m.postRotate(90);
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) m.postRotate(180);
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) m.postRotate(270);
        else if (orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) m.postScale(-1, 1);
        else if (orientation == ExifInterface.ORIENTATION_FLIP_VERTICAL) m.postScale(1, -1);
        if (!m.isIdentity()) {
            Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (rotated != bmp) bmp.recycle();
            bmp = rotated;
        }
        return bmp;
    }

    private Bitmap decodeWithThumbnailApi(MediaItem item, int targetPx) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                return resolver.loadThumbnail(item.uri, new Size(targetPx, targetPx), null);
            } catch (Throwable ignored) {
                return null;
            }
        }
        try {
            long id = item.id;
            Bitmap bmp = item.isVideo
                    ? MediaStore.Video.Thumbnails.getThumbnail(resolver, id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                    : MediaStore.Images.Thumbnails.getThumbnail(resolver, id, MediaStore.Images.Thumbnails.MINI_KIND, null);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Bitmap decodeVideoFrame(MediaItem item, int targetPx) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Bitmap b = resolver.loadThumbnail(item.uri, new Size(targetPx, targetPx), null);
                if (b != null) return b;
            } catch (Throwable ignored) {}
        }
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(appContext, item.uri);
            Bitmap frame = retriever.getFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (frame != null) return frame;
        } catch (Throwable ignored) {
        } finally {
            try { retriever.release(); } catch (Throwable ignored) {}
        }
        return decodeWithThumbnailApi(item, targetPx);
    }
}
