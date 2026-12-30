package com.fasttidy.gallery;

import android.net.Uri;

/** A local image or video discovered through MediaStore. */
public class MediaItem {
    public long id;
    public Uri uri;
    public String displayName = "";
    public String mimeType = "";
    public String bucketName = "";
    public String relativePath = "";
    public String absolutePath = "";
    public boolean isVideo;
    public long size;
    public long durationMs;
    public long dateMs;
    public int width;
    public int height;

    public String cacheKey() {
        return (isVideo ? "v" : "i") + id;
    }

    public String typeLabel() {
        if (!isVideo) return "照片";
        return "视频 · " + Ui.formatDuration(durationMs);
    }
}
