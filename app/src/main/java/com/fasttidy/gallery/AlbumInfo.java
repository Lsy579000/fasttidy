package com.fasttidy.gallery;

import java.util.ArrayList;
import java.util.List;

/** An album folder under DCIM/极速整理 shown as a stacked card at the bottom of the organizer. */
public class AlbumInfo {
    public String name;
    public int count;
    public MediaItem cover;
    /** Up to three most recent items used for the poker-style stacked cover. */
    public final List<MediaItem> covers = new ArrayList<>();
    public String primaryPath;
    public boolean custom;
    public int customOrder;

    public AlbumInfo(String name) {
        this.name = name;
    }
}
