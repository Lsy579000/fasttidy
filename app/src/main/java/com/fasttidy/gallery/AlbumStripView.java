package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Horizontal strip of album folders. Tap to archive the current card into an album,
 * long-press and drag sideways to reorder albums, or long-press without moving to delete.
 */
public class AlbumStripView extends HorizontalScrollView {
    public interface Listener {
        void onAlbumClick(AlbumInfo album);

        /** Long press without dragging — opens the delete confirmation. */
        void onAlbumLongClick(AlbumInfo album);

        /** Called after a drag reorder with the new left-to-right album names. */
        void onAlbumReordered(List<String> names);
    }

    private static class Holder {
        AlbumInfo album;
        LinearLayout item;
        FrameLayout coverArea;
        FrameLayout coverBox;
        TextView name;
        TextView badge;
    }

    private final LinearLayout strip;
    private final int density;
    private final int itemW;
    private final int touchSlop;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Holder> holders = new ArrayList<>();
    private Listener listener;
    private String currentBucket;

    // Gesture state
    private float downX, downY;
    private float downContentX;
    private float grabDx;
    private int scrollAtDown;
    private Holder downHolder;
    private boolean moved;
    private boolean scrolling;
    private boolean dragging;
    private boolean dragMoved;
    private boolean longPressDone;
    private Holder dragHolder;
    private int dragIndex;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (downHolder == null || moved || dragging) return;
            startDrag();
        }
    };

    public AlbumStripView(Context context) {
        super(context);
        density = Math.round(context.getResources().getDisplayMetrics().density);
        itemW = dp(76) + dp(10);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setClipToPadding(false);
        setClipChildren(false);
        strip = new LinearLayout(context);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(16), 0, dp(10), 0);
        strip.setClipChildren(false);
        strip.setClipToPadding(false);
        addView(strip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private int dp(int v) {
        return v * density;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setData(List<AlbumInfo> albums, String currentBucket, MediaRepository repository) {
        final int savedScroll = getScrollX();
        cancelDragState(false);
        this.currentBucket = currentBucket;
        holders.clear();
        strip.removeAllViews();
        if (albums == null || albums.isEmpty()) {
            TextView hint = Ui.text(getContext(), "还没有相册，点右上角「新建相册」创建", 12.5f, Ui.TEXT3, Ui.REGULAR);
            hint.setGravity(Gravity.CENTER_VERTICAL);
            hint.setPadding(dp(8), 0, dp(8), 0);
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
            hl.leftMargin = dp(8);
            strip.addView(hint, hl);
        } else {
            for (AlbumInfo album : albums) {
                strip.addView(buildItem(album, repository));
            }
        }
        applyCurrentState();
        post(() -> {
            int max = maxScrollX();
            scrollTo(Math.min(savedScroll, max), 0);
        });
    }

    public void setCurrentBucket(String bucket) {
        if (bucket == null ? currentBucket == null : bucket.equals(currentBucket)) return;
        currentBucket = bucket;
        applyCurrentState();
    }

    private int maxScrollX() {
        return Math.max(0, strip.getWidth() - getWidth());
    }

    private int itemLeft(int index) {
        return strip.getPaddingLeft() + index * itemW;
    }

    private void applyCurrentState() {
        for (Holder h : holders) {
            boolean current = currentBucket != null && currentBucket.equals(h.album.name);
            h.coverBox.setBackground(Ui.roundStroke(current ? Ui.PRIMARY_SOFT : Ui.PILL_BG, 18,
                    current ? Ui.PRIMARY : 0x00000000, current ? 2f : 0f, getContext()));
            h.badge.setVisibility(current ? VISIBLE : GONE);
            h.name.setTextColor(current ? Ui.PRIMARY : Ui.TEXT);
            h.name.setTypeface(current ? Ui.MEDIUM : Ui.REGULAR);
        }
    }

    private View buildItem(AlbumInfo album, MediaRepository repository) {
        final Holder holder = new Holder();
        holder.album = album;

        LinearLayout item = new LinearLayout(getContext());
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT);
        itemLp.rightMargin = dp(10);
        item.setLayoutParams(itemLp);
        item.setClickable(false);
        item.setFocusable(false);
        holder.item = item;

        // Poker-style stack: up to three cards (two tinted backs peeking out behind the front cover).
        FrameLayout coverArea = new FrameLayout(getContext());
        coverArea.setClipChildren(false);
        item.addView(coverArea, new LinearLayout.LayoutParams(dp(74), dp(64)));
        holder.coverArea = coverArea;

        int cardCount = album.covers.isEmpty() ? 1 : Math.min(3, album.covers.size());
        int backSize = dp(56);
        if (cardCount >= 3) {
            FrameLayout back2 = new FrameLayout(getContext());
            back2.setBackground(Ui.roundStroke(Ui.ACCENT_SOFT, 18, Ui.ACCENT, 1.0f, getContext()));
            back2.setRotation(9f);
            back2.setTranslationX(dp(3));
            back2.setTranslationY(dp(1));
            coverArea.addView(back2, new FrameLayout.LayoutParams(backSize, backSize, Gravity.CENTER));
        }
        if (cardCount >= 2) {
            FrameLayout back1 = new FrameLayout(getContext());
            back1.setBackground(Ui.roundStroke(Ui.PRIMARY_SOFT, 18, Ui.PRIMARY, 1.0f, getContext()));
            back1.setRotation(-8f);
            back1.setTranslationX(-dp(3));
            back1.setTranslationY(dp(1));
            coverArea.addView(back1, new FrameLayout.LayoutParams(backSize, backSize, Gravity.CENTER));
        }

        FrameLayout coverBox = new FrameLayout(getContext());
        coverBox.setClipToOutline(true);
        coverBox.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        coverBox.setElevation(Math.round(1.5f * density));
        coverArea.addView(coverBox, new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER));
        holder.coverBox = coverBox;

        ImageView placeholder = Ui.icon(getContext(), R.drawable.ic_folder, Ui.PRIMARY, 24);
        placeholder.setAlpha(0.65f);
        coverBox.addView(placeholder, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));

        ImageView cover = new ImageView(getContext());
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setAlpha(0f);
        coverBox.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (album.cover != null && repository != null) {
            final String key = album.cover.cacheKey() + "@" + album.name;
            cover.setTag(key);
            repository.loadThumb(album.cover, 220, new MediaRepository.Callback<Bitmap>() {
                @Override
                public void onResult(Bitmap bmp) {
                    if (bmp == null || bmp.isRecycled()) return;
                    if (!key.equals(cover.getTag())) return;
                    cover.setImageBitmap(bmp);
                    cover.animate().alpha(1f).setDuration(200).start();
                }
            });
        }

        TextView badge = Ui.text(getContext(), "当前", 9.5f, 0xFFFFFFFF, Ui.MEDIUM);
        badge.setBackground(Ui.round(Ui.PRIMARY, 100, getContext()));
        badge.setPadding(dp(6), dp(2), dp(6), dp(3));
        badge.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        blp.bottomMargin = dp(3);
        coverBox.addView(badge, blp);
        holder.badge = badge;

        TextView name = Ui.text(getContext(), album.name, 12f, Ui.TEXT, Ui.REGULAR);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = dp(3);
        item.addView(name, nameLp);
        holder.name = name;

        String countText = album.count > 0 ? Ui.formatCount(album.count) + " 项" : "空相册";
        TextView count = Ui.text(getContext(), countText, 10.5f, Ui.TEXT3, Ui.REGULAR);
        count.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countLp.topMargin = dp(1);
        item.addView(count, countLp);

        holders.add(holder);
        return item;
    }

    // ------------------------------------------------------------------
    // Touch: scroll, tap, long-press drag reorder, long-press delete
    // ------------------------------------------------------------------

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        // All gestures are handled in onTouchEvent so scrolling and dragging stay in sync.
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                downX = ev.getX();
                downY = ev.getY();
                scrollAtDown = getScrollX();
                downContentX = downX + scrollAtDown;
                downHolder = hitHolder(downContentX);
                moved = false;
                scrolling = false;
                dragging = false;
                dragMoved = false;
                longPressDone = false;
                handler.removeCallbacks(longPressRunnable);
                if (downHolder != null) handler.postDelayed(longPressRunnable, 360);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float x = ev.getX();
                float y = ev.getY();
                float dx = x - downX;
                float dy = y - downY;
                if (dragging) {
                    dragTo(x);
                    return true;
                }
                if (!moved && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
                    moved = true;
                    handler.removeCallbacks(longPressRunnable);
                    if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > touchSlop) scrolling = true;
                }
                if (scrolling) {
                    int max = maxScrollX();
                    int target = Math.max(0, Math.min(max, scrollAtDown - Math.round(dx)));
                    scrollTo(target, 0);
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                handler.removeCallbacks(longPressRunnable);
                if (dragging) {
                    finishDrag();
                    downHolder = null;
                    return true;
                }
                if (!moved && !longPressDone && downHolder != null && listener != null) {
                    listener.onAlbumClick(downHolder.album);
                }
                downHolder = null;
                moved = false;
                scrolling = false;
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                handler.removeCallbacks(longPressRunnable);
                if (dragging) {
                    boolean changed = dragMoved;
                    cancelDragState(true);
                    if (changed && listener != null) {
                        List<String> names = new ArrayList<>();
                        for (Holder h : holders) names.add(h.album.name);
                        listener.onAlbumReordered(names);
                    }
                }
                downHolder = null;
                moved = false;
                scrolling = false;
                return true;
            }
            default:
                return true;
        }
    }

    private Holder hitHolder(float contentX) {
        if (contentX < strip.getPaddingLeft()) return null;
        int idx = (int) ((contentX - strip.getPaddingLeft()) / itemW);
        if (idx < 0 || idx >= holders.size()) return null;
        float inItem = contentX - itemLeft(idx);
        if (inItem > dp(76)) return null;
        return holders.get(idx);
    }

    private void startDrag() {
        if (downHolder == null || dragging) return;
        dragging = true;
        dragMoved = false;
        longPressDone = true;
        dragHolder = downHolder;
        dragIndex = holders.indexOf(dragHolder);
        if (dragIndex < 0) {
            dragging = false;
            dragHolder = null;
            return;
        }
        grabDx = downContentX - itemLeft(dragIndex);
        dragHolder.item.animate().cancel();
        dragHolder.item.setScaleX(1.08f);
        dragHolder.item.setScaleY(1.08f);
        dragHolder.item.setElevation(dp(10));
        dragHolder.item.setAlpha(0.96f);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    private void dragTo(float viewX) {
        if (dragHolder == null) return;
        autoScrollForDrag(viewX);
        float contentX = viewX + getScrollX();
        float desiredLeft = contentX - grabDx;
        int slot = Math.round((desiredLeft - strip.getPaddingLeft()) / (float) itemW);
        slot = Math.max(0, Math.min(holders.size() - 1, slot));
        if (slot != dragIndex) {
            holders.remove(dragHolder);
            holders.add(slot, dragHolder);
            strip.removeView(dragHolder.item);
            strip.addView(dragHolder.item, slot);
            dragIndex = slot;
            dragMoved = true;
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        dragHolder.item.setTranslationX(desiredLeft - itemLeft(dragIndex));
    }

    private void autoScrollForDrag(float viewX) {
        int max = maxScrollX();
        if (max <= 0) return;
        int edge = dp(46);
        if (viewX < edge) {
            int step = Math.min(dp(14), Math.max(2, Math.round((edge - viewX) / 3f)));
            scrollBy(-step, 0);
        } else if (viewX > getWidth() - edge) {
            int step = Math.min(dp(14), Math.max(2, Math.round((viewX - (getWidth() - edge)) / 3f)));
            scrollBy(step, 0);
        }
    }

    private void finishDrag() {
        Holder h = dragHolder;
        boolean reordered = dragMoved;
        releaseHolderVisual(h);
        dragHolder = null;
        dragging = false;
        if (reordered) {
            List<String> names = new ArrayList<>();
            for (Holder x : holders) names.add(x.album.name);
            if (listener != null) listener.onAlbumReordered(names);
        } else if (h != null && h.album != null && listener != null) {
            listener.onAlbumLongClick(h.album);
        }
    }

    private void cancelDragState(boolean keepOrder) {
        handler.removeCallbacks(longPressRunnable);
        if (dragHolder != null) releaseHolderVisual(dragHolder);
        dragHolder = null;
        dragging = false;
        dragMoved = false;
        moved = false;
        scrolling = false;
    }

    /** The front cover view of an album (used as the target of the archive animation). */
    public View getAlbumCoverView(String albumName) {
        for (Holder h : holders) {
            if (h.album != null && albumName != null && albumName.equals(h.album.name)) return h.coverBox;
        }
        return null;
    }

    /** Scrolls the strip so the named album sits comfortably inside the visible area. */
    public void scrollAlbumIntoView(String albumName) {
        if (albumName == null) return;
        for (int i = 0; i < holders.size(); i++) {
            Holder h = holders.get(i);
            if (h.album != null && albumName.equals(h.album.name)) {
                int left = itemLeft(i);
                int right = left + dp(76);
                int cur = getScrollX();
                int target = cur;
                if (left - dp(10) < cur) target = left - dp(10);
                else if (right + dp(10) > cur + getWidth()) target = right + dp(10) - getWidth();
                int max = maxScrollX();
                scrollTo(Math.max(0, Math.min(max, target)), 0);
                return;
            }
        }
    }

    /** Small "card landed in the album" bounce for the archive animation. */
    public void playArchiveBounce(String albumName) {
        for (Holder h : holders) {
            if (h.album == null || albumName == null || !albumName.equals(h.album.name)) continue;
            final View v = h.coverArea;
            v.animate().cancel();
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.animate().scaleX(1.16f).scaleY(1.16f).setDuration(110)
                    .setInterpolator(Ui.EASE_OUT)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                    .setInterpolator(new OvershootInterpolator(2.6f)).start();
                        }
                    }).start();
            return;
        }
    }

    private void releaseHolderVisual(Holder h) {
        if (h == null) return;
        h.item.animate().cancel();
        h.item.setScaleX(1f);
        h.item.setScaleY(1f);
        h.item.setElevation(0f);
        h.item.setAlpha(1f);
        h.item.setTranslationX(0f);
    }
}
