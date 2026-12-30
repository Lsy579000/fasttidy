package com.fasttidy.gallery;

/** An item waiting in the delete tray, kept in memory until confirmed. */
public class PendingEntry {
    public final MediaItem item;
    public final int originalIndex;

    public PendingEntry(MediaItem item, int originalIndex) {
        this.item = item;
        this.originalIndex = originalIndex;
    }
}
