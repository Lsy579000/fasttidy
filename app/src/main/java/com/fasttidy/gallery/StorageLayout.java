package com.fasttidy.gallery;

import android.os.Environment;

import java.io.File;

/**
 * Folder contract for organized media:
 * /storage/emulated/0/DCIM/极速整理/&lt;album&gt;/...
 * Anything inside that folder is considered already organized.
 */
public final class StorageLayout {
    public static final String ROOT_NAME = "极速整理";
    public static final String ROOT_REL = "DCIM/" + ROOT_NAME + "/";
    /** Shared landing folder for media that is kicked out when an album is deleted. */
    public static final String UNSORTED_NAME = "极速整理未整理";
    public static final String UNSORTED_REL = "DCIM/" + UNSORTED_NAME + "/";

    private StorageLayout() {}

    public static File rootDir() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), ROOT_NAME);
    }

    public static File unsortedDir() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), UNSORTED_NAME);
    }

    public static String rootAbsolutePath() {
        return rootDir().getAbsolutePath();
    }

    public static String albumRel(String album) {
        return ROOT_REL + album + "/";
    }

    public static File albumDir(String album) {
        return new File(rootDir(), album);
    }

    public static String albumAbsolutePath(String album) {
        return albumDir(album).getAbsolutePath();
    }

    private static String lower(String s) {
        return s == null ? "" : s.replace('\\', '/').toLowerCase(java.util.Locale.ROOT);
    }

    public static boolean isOrganized(MediaItem item) {
        if (item == null) return false;
        String rel = MediaRepository.normalizeDir(item.relativePath);
        if (lower(rel).startsWith(lower(ROOT_REL))) return true;
        String abs = item.absolutePath == null ? "" : item.absolutePath.replace('\\', '/');
        if (!abs.isEmpty()) {
            String rootAbs = rootDir().getAbsolutePath().replace('\\', '/');
            if (abs.startsWith(rootAbs + "/") || abs.equalsIgnoreCase(rootAbs)) return true;
        }
        return false;
    }

    /** Album (sub folder) name if the item lives under DCIM/极速整理, otherwise null. */
    public static String albumOf(MediaItem item) {
        if (!isOrganized(item)) return null;
        String rel = MediaRepository.normalizeDir(item.relativePath);
        if (lower(rel).startsWith(lower(ROOT_REL))) {
            String rest = rel.substring(ROOT_REL.length());
            int cut = rest.indexOf('/');
            String name = cut >= 0 ? rest.substring(0, cut) : rest;
            if (!name.isEmpty()) return name;
        }
        String abs = item.absolutePath == null ? "" : item.absolutePath.replace('\\', '/');
        String rootAbs = rootDir().getAbsolutePath().replace('\\', '/') + "/";
        if (abs.startsWith(rootAbs)) {
            String rest = abs.substring(rootAbs.length());
            int cut = rest.indexOf('/');
            if (cut > 0) return rest.substring(0, cut);
        }
        return null;
    }

    /** Absolute file path for a MediaStore-style relative directory such as "DCIM/Camera/". */
    public static String absoluteIn(String relDir, String displayName) {
        String dir = MediaRepository.normalizeDir(relDir);
        File f = new File(Environment.getExternalStorageDirectory(), dir + (displayName == null ? "" : displayName));
        return f.getAbsolutePath();
    }
}
