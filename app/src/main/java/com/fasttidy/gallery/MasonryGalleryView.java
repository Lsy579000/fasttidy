package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.OverScroller;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * Self-drawn, time-grouped masonry grid (3 columns) with recycled bitmap drawing,
 * asynchronous thumbnail requests, fling scrolling and tap detection.
 */
public class MasonryGalleryView extends View {
    public interface Listener {
        void onItemClick(MediaItem item, int index);

        /** Called whenever the multi-select set changes; 0 means selection mode ended. */
        void onSelectionChanged(int count);
    }

    private final MediaRepository repo;
    private List<MediaItem> items = new ArrayList<>();
    private Listener listener;
    /** When true, sections are grouped by album folder instead of by date. */
    private boolean albumMode = false;

    // Layout results (indexed like items[]; item tops are non-decreasing in masonry order).
    private int[] top;
    private int[] bottom;
    private int[] left;
    private int[] right;
    private int totalHeight = 0;
    private final List<String> headerLabels = new ArrayList<>();
    private final List<Integer> headerTops = new ArrayList<>();
    private final List<Integer> headerCounts = new ArrayList<>();
    private int cellW;
    private int maxCellH;
    private int thumbPx = 300;
    private int contentW = 0;

    private final float density;
    private final int pad;
    private final int gap;
    private final int headerH;
    private final int radius;
    private final int touchSlop;

    private int scrollY = 0;
    private final OverScroller scroller;
    private VelocityTracker vt;
    private float downX, downY, lastY;
    private boolean moved;
    private int activePointer = -1;

    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headerCountPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyTitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptySubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF rectF = new RectF();
    private final Rect srcRect = new Rect();
    private final Rect dstRect = new Rect();
    private Drawable placeholder;
    private Drawable selectCheck;
    private final Paint selectFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectEmptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final HashSet<String> inFlight = new HashSet<>();

    // Multi-select (long press to enter, tap to toggle)
    private boolean selecting = false;
    private final LinkedHashSet<MediaItem> selected = new LinkedHashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean longPressFired = false;
    private boolean gestureConsumed = false;
    private int scrollAtDown = 0;
    private static final long LONG_PRESS_MS = 420;

    private String emptyTitle = "还没有照片和视频";
    private String emptySub = "授权并保存一些图片或视频后，会按时间出现在这里";

    public MasonryGalleryView(Context context, MediaRepository repo) {
        super(context);
        this.repo = repo;
        density = context.getResources().getDisplayMetrics().density;
        pad = dp(10);
        gap = dp(4);
        headerH = dp(46);
        radius = dp(13);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        scroller = new OverScroller(context);
        setFocusable(true);

        bgPaint.setColor(Ui.TRACK);
        headerPaint.setColor(Ui.TEXT);
        headerPaint.setTextSize(sp(16.5f));
        headerPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        headerCountPaint.setColor(Ui.TEXT3);
        headerCountPaint.setTextSize(sp(11f));
        badgeBgPaint.setColor(0xA6000000);
        badgeTextPaint.setColor(0xFFFFFFFF);
        badgeTextPaint.setTextSize(sp(10f));
        badgeTextPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        emptyTitlePaint.setColor(Ui.TEXT2);
        emptyTitlePaint.setTextSize(sp(15f));
        emptyTitlePaint.setTextAlign(Paint.Align.CENTER);
        emptyTitlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        emptySubPaint.setColor(Ui.TEXT3);
        emptySubPaint.setTextSize(sp(12f));
        emptySubPaint.setTextAlign(Paint.Align.CENTER);
        Drawable d = context.getDrawable(R.drawable.ic_photo);
        if (d != null) {
            placeholder = d.mutate();
            placeholder.setTint(Ui.TEXT3);
        }
        Drawable ck = context.getDrawable(R.drawable.ic_check);
        if (ck != null) {
            selectCheck = ck.mutate();
            selectCheck.setTint(0xFFFFFFFF);
        }
        selectFillPaint.setColor(Ui.PRIMARY);
        selectRingPaint.setStyle(Paint.Style.STROKE);
        selectRingPaint.setStrokeWidth(dp(1.8f));
        selectRingPaint.setColor(0xFFFFFFFF);
        selectEmptyPaint.setColor(0x59000000);
    }

    // ------------------------------------------------------------------
    // Multi-select API
    // ------------------------------------------------------------------

    public boolean isSelecting() {
        return selecting;
    }

    public int getSelectedCount() {
        return selected.size();
    }

    public List<MediaItem> getSelectedItems() {
        return new ArrayList<>(selected);
    }

    public void selectAll() {
        if (items.isEmpty()) return;
        selecting = true;
        selected.clear();
        selected.addAll(items);
        invalidate();
        if (listener != null) listener.onSelectionChanged(selected.size());
    }

    /** Leaves selection mode and clears the selected set. */
    public void exitSelection() {
        boolean was = selecting || !selected.isEmpty();
        selecting = false;
        selected.clear();
        invalidate();
        if (was && listener != null) listener.onSelectionChanged(0);
    }

    private void toggleSelection(MediaItem it) {
        if (selected.contains(it)) selected.remove(it);
        else selected.add(it);
        if (selected.isEmpty()) {
            selecting = false;
            invalidate();
            if (listener != null) listener.onSelectionChanged(0);
        } else {
            invalidate();
            if (listener != null) listener.onSelectionChanged(selected.size());
        }
    }

    private void enterSelection(int index) {
        selecting = true;
        selected.clear();
        selected.add(items.get(index));
        invalidate();
        if (listener != null) listener.onSelectionChanged(selected.size());
    }

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (moved || items.isEmpty()) return;
            int hit = hitTest(downX, downY + scrollAtDown);
            if (hit < 0 || hit >= items.size()) return;
            longPressFired = true;
            gestureConsumed = true;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (selecting) toggleSelection(items.get(hit));
            else enterSelection(hit);
        }
    };

    private int dp(float v) {
        return Math.round(v * density);
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setEmptyState(String title, String sub) {
        emptyTitle = title;
        emptySub = sub;
        invalidate();
    }

    public void setData(List<MediaItem> list, boolean keepScroll) {
        setData(list, keepScroll, false);
    }

    /**
     * @param albumGrouping true → group sections by album folder (DCIM/极速整理/&lt;album&gt;);
     *                      false → group sections by date (today / yesterday / ...).
     */
    public void setData(List<MediaItem> list, boolean keepScroll, boolean albumGrouping) {
        items = list == null ? new ArrayList<>() : list;
        albumMode = albumGrouping;
        if (!selected.isEmpty()) {
            selected.retainAll(new HashSet<>(items));
            if (selecting && selected.isEmpty()) selecting = false;
        }
        if (contentW > 0) layoutItems();
        if (!keepScroll) scrollY = 0;
        scrollY = Math.max(0, Math.min(scrollY, maxScroll()));
        invalidate();
    }

    public List<MediaItem> getData() {
        return items;
    }

    public int getScrollOffset() {
        return scrollY;
    }

    private int maxScroll() {
        return Math.max(0, totalHeight - getHeight());
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        contentW = w;
        if (w > 0) layoutItems();
    }

    private static long startOfDay(Calendar c) {
        Calendar k = (Calendar) c.clone();
        k.set(Calendar.HOUR_OF_DAY, 0);
        k.set(Calendar.MINUTE, 0);
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        return k.getTimeInMillis();
    }

    private void layoutItems() {
        int n = items.size();
        int w = getWidth();
        top = new int[n];
        bottom = new int[n];
        left = new int[n];
        right = new int[n];
        headerLabels.clear();
        headerTops.clear();
        headerCounts.clear();
        totalHeight = 0;
        if (w <= 0) return;
        if (n == 0) {
            return;
        }
        // Adaptive grid: 3 columns on phones, more on tablets / wide freeform windows.
        int calcCols;
        if (w < dp(300)) calcCols = 2;
        else calcCols = Math.max(3, Math.min(6, Math.round(w / (float) dp(104))));
        final int cols = calcCols;
        cellW = (w - pad * 2 - gap * (cols - 1)) / cols;
        maxCellH = Math.round(cellW * 1.85f);
        thumbPx = Math.max(180, Math.min(480, cellW));
        int[] colBottom = new int[cols];
        int y = dp(6);
        Calendar now = Calendar.getInstance();
        long todayStart = startOfDay(now);
        String curKey = null;
        int curHeader = -1;
        int sectionStart = 0;

        for (int i = 0; i < n; i++) {
            MediaItem it = items.get(i);
            String gKey;
            String gLabel;
            if (albumMode) {
                String album = StorageLayout.albumOf(it);
                if (album == null || album.isEmpty()) album = StorageLayout.ROOT_NAME;
                gKey = "a:" + album;
                gLabel = album;
            } else {
                String[] g = groupOf(it.dateMs, todayStart);
                gKey = g[0];
                gLabel = g[1];
            }
            if (!gKey.equals(curKey)) {
                if (curHeader >= 0) {
                    headerCounts.add(i - sectionStart);
                    int maxB = colBottom[0];
                    for (int c = 1; c < cols; c++) if (colBottom[c] > maxB) maxB = colBottom[c];
                    y = maxB + dp(12);
                }
                curKey = gKey;
                curHeader = headerLabels.size();
                sectionStart = i;
                headerLabels.add(gLabel);
                headerTops.add(y);
                y += headerH;
                for (int c = 0; c < cols; c++) colBottom[c] = y;
            }
            int col = 0;
            for (int c = 1; c < cols; c++) {
                if (colBottom[c] < colBottom[col]) col = c;
            }
            float ratio;
            if (it.width > 0 && it.height > 0) {
                ratio = it.height / (float) it.width;
            } else {
                ratio = it.isVideo ? 1.3f : 1.0f;
            }
            ratio = Math.max(0.64f, Math.min(1.85f, ratio));
            int cellH = Math.round(cellW * ratio);
            left[i] = pad + col * (cellW + gap);
            right[i] = left[i] + cellW;
            top[i] = colBottom[col];
            bottom[i] = top[i] + cellH;
            colBottom[col] = bottom[i] + gap;
        }
        if (curHeader >= 0) headerCounts.add(n - sectionStart);
        int maxB = colBottom[0];
        for (int c = 1; c < cols; c++) if (colBottom[c] > maxB) maxB = colBottom[c];
        totalHeight = maxB - gap + dp(24);
    }

    private static String[] groupOf(long ms, long todayStart) {
        if (ms <= 0) return new String[]{"x", "未知时间"};
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        long dayStart = startOfDay(c);
        long diff = Math.round((todayStart - dayStart) / 86400000.0);
        if (diff <= 0) return new String[]{"d" + dayStart, "今天"};
        if (diff == 1) return new String[]{"d" + dayStart, "昨天"};
        if (diff < 7) return new String[]{"d" + dayStart, String.format(Locale.CHINA, "%d月%d日", c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))};
        return new String[]{"m" + c.get(Calendar.YEAR) + "-" + c.get(Calendar.MONTH),
                String.format(Locale.CHINA, "%d年%d月", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)};
    }

    private int lowerBound(int[] arr, int value) {
        int lo = 0, hi = arr.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (arr[mid] < value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawColor(Ui.BG);
        int n = items.size();
        if (n == 0) {
            drawEmpty(canvas, w, h);
            return;
        }
        if (top == null || top.length != n) layoutItems();
        int sy = scrollY;

        // Cells
        int start = lowerBound(top, sy - maxCellH);
        int endY = sy + h;
        for (int i = start; i < n; i++) {
            if (top[i] >= endY) break;
            if (bottom[i] <= sy) continue;
            drawCell(canvas, i, sy);
        }

        // Section headers (drawn after cells so they always sit on top)
        for (int k = 0; k < headerLabels.size(); k++) {
            int ht = headerTops.get(k);
            if (ht + headerH < sy) continue;
            if (ht > endY) break;
            float baseX = pad;
            float baseline = ht + dp(27) - sy;
            canvas.drawText(headerLabels.get(k), baseX, baseline, headerPaint);
            String count = headerCounts.get(k) + " 项";
            float tw = headerCountPaint.measureText(count);
            canvas.drawText(count, w - pad - tw, baseline - dp(1), headerCountPaint);
        }
    }

    private void drawEmpty(Canvas canvas, int w, int h) {
        float cy = h * 0.36f;
        if (placeholder != null) {
            int s = dp(54);
            placeholder.setAlpha(180);
            placeholder.setBounds(w / 2 - s / 2, (int) cy - s * 2, w / 2 + s / 2, (int) cy - s);
            placeholder.draw(canvas);
        }
        canvas.drawText(emptyTitle, w / 2f, cy + dp(16), emptyTitlePaint);
        canvas.drawText(emptySub, w / 2f, cy + dp(40), emptySubPaint);
    }

    private void drawCell(Canvas canvas, int i, int sy) {
        MediaItem it = items.get(i);
        rectF.set(left[i], top[i] - sy, right[i], bottom[i] - sy);
        float r = radius;
        canvas.drawRoundRect(rectF, r, r, bgPaint);
        Bitmap bmp = repo.peek(it, thumbPx);
        if (bmp != null && !bmp.isRecycled()) {
            int bw = bmp.getWidth();
            int bh = bmp.getHeight();
            int cw = right[i] - left[i];
            int ch = bottom[i] - top[i];
            if (bw > 0 && bh > 0 && cw > 0 && ch > 0) {
                float scale = Math.max(cw / (float) bw, ch / (float) bh);
                float srcW = cw / scale;
                float srcH = ch / scale;
                float sl = (bw - srcW) / 2f;
                float st = (bh - srcH) / 2f;
                srcRect.set(Math.round(sl), Math.round(st), Math.round(sl + srcW), Math.round(st + srcH));
                dstRect.set(left[i], top[i] - sy, right[i], bottom[i] - sy);
                clipPath.reset();
                clipPath.addRoundRect(rectF, r, r, Path.Direction.CW);
                int save = canvas.save();
                canvas.clipPath(clipPath);
                canvas.drawBitmap(bmp, srcRect, dstRect, bmpPaint);
                canvas.restoreToCount(save);
            }
        } else {
            requestThumb(it);
            if (placeholder != null) {
                int s = dp(26);
                int cx = (left[i] + right[i]) / 2;
                int cyc = (top[i] + bottom[i]) / 2 - sy;
                placeholder.setAlpha(140);
                placeholder.setBounds(cx - s / 2, cyc - s / 2, cx + s / 2, cyc + s / 2);
                placeholder.draw(canvas);
            }
        }
        if (it.isVideo) {
            String text = Ui.formatDuration(it.durationMs);
            float tw = badgeTextPaint.measureText(text);
            float pillH = dp(18);
            float pillW = tw + dp(14);
            float pl = left[i] + dp(6);
            float pb = bottom[i] - sy - dp(6);
            rectF.set(pl, pb - pillH, pl + pillW, pb);
            canvas.drawRoundRect(rectF, pillH / 2f, pillH / 2f, badgeBgPaint);
            canvas.drawText(text, pl + dp(7), pb - dp(4.5f), badgeTextPaint);
        }
        if (selecting) drawSelectionBadge(canvas, i, sy, selected.contains(it));
    }

    private void drawSelectionBadge(Canvas canvas, int i, int sy, boolean checked) {
        float r = dp(10);
        float cx = right[i] - dp(9) - r;
        float cy = top[i] - sy + dp(9) + r;
        if (checked) {
            canvas.drawCircle(cx, cy, r, selectFillPaint);
            canvas.drawCircle(cx, cy, r, selectRingPaint);
            if (selectCheck != null) {
                int s = dp(13);
                selectCheck.setBounds(Math.round(cx - s / 2f), Math.round(cy - s / 2f),
                        Math.round(cx + s / 2f), Math.round(cy + s / 2f));
                selectCheck.draw(canvas);
            }
        } else {
            canvas.drawCircle(cx, cy, r, selectEmptyPaint);
            canvas.drawCircle(cx, cy, r, selectRingPaint);
        }
    }

    private void requestThumb(final MediaItem it) {
        final String key = it.cacheKey() + "@" + thumbPx;
        if (inFlight.contains(key)) return;
        if (repo.peek(it, thumbPx) != null) return;
        inFlight.add(key);
        repo.loadThumb(it, thumbPx, new MediaRepository.Callback<Bitmap>() {
            @Override
            public void onResult(Bitmap value) {
                inFlight.remove(key);
                if (value != null) postInvalidateOnAnimation();
            }
        });
    }

    // ------------------------------------------------------------------
    // Touch / scrolling
    // ------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (items.isEmpty()) return false;
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                scroller.forceFinished(true);
                downX = ev.getX();
                downY = ev.getY();
                lastY = downY;
                moved = false;
                scrollAtDown = scrollY;
                longPressFired = false;
                gestureConsumed = false;
                activePointer = ev.getPointerId(0);
                if (vt == null) vt = VelocityTracker.obtain();
                else vt.clear();
                vt.addMovement(ev);
                handler.removeCallbacks(longPressRunnable);
                handler.postDelayed(longPressRunnable, LONG_PRESS_MS);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                return true;
            case MotionEvent.ACTION_POINTER_UP: {
                int pIdx = ev.getActionIndex();
                int pId = ev.getPointerId(pIdx);
                if (pId == activePointer) {
                    int newIdx = pIdx == 0 ? 1 : 0;
                    if (newIdx < ev.getPointerCount()) {
                        activePointer = ev.getPointerId(newIdx);
                        lastY = ev.getY(newIdx);
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (vt != null) vt.addMovement(ev);
                int idx = ev.findPointerIndex(activePointer);
                if (idx < 0) return true;
                float y = ev.getY(idx);
                float x = ev.getX(idx);
                if (gestureConsumed) {
                    lastY = y;
                    return true;
                }
                if (!moved && (Math.abs(y - downY) > touchSlop || Math.abs(x - downX) > touchSlop)) {
                    moved = true;
                    handler.removeCallbacks(longPressRunnable);
                }
                if (moved) {
                    float dy = lastY - y;
                    int max = maxScroll();
                    scrollY = Math.max(0, Math.min(max, scrollY + Math.round(dy)));
                    if (Math.abs(dy) > 0.5f) postInvalidateOnAnimation();
                }
                lastY = y;
                return true;
            }
            case MotionEvent.ACTION_UP: {
                handler.removeCallbacks(longPressRunnable);
                if (vt != null) {
                    vt.addMovement(ev);
                }
                if (!moved && !longPressFired && !gestureConsumed) {
                    float x = ev.getX();
                    float y = ev.getY() + scrollAtDown;
                    int hit = hitTest(x, y);
                    if (hit >= 0 && hit < items.size()) {
                        MediaItem hitItem = items.get(hit);
                        if (selecting) {
                            toggleSelection(hitItem);
                        } else if (listener != null) {
                            listener.onItemClick(hitItem, hit);
                        }
                    }
                } else if (moved && !gestureConsumed && vt != null && activePointer >= 0) {
                    vt.computeCurrentVelocity(1000);
                    float vy = vt.getYVelocity(activePointer);
                    if (Math.abs(vy) > dp(110)) {
                        scroller.fling(0, scrollY, 0, Math.round(-vy), 0, 0, 0, maxScroll());
                        postInvalidateOnAnimation();
                    }
                }
                clearVelocity();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPressRunnable);
                clearVelocity();
                return true;
            default:
                return true;
        }
    }

    private void clearVelocity() {
        if (vt != null) {
            vt.recycle();
            vt = null;
        }
        activePointer = -1;
        moved = false;
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            int cy = Math.max(0, Math.min(maxScroll(), scroller.getCurrY()));
            if (cy != scrollY) {
                scrollY = cy;
                postInvalidateOnAnimation();
            }
            if (!scroller.isFinished()) postInvalidateOnAnimation();
        }
    }

    private int hitTest(float x, float contentY) {
        int n = items.size();
        if (top == null || top.length != n) return -1;
        int start = lowerBound(top, (int) contentY - maxCellH);
        for (int i = start; i < n; i++) {
            if (top[i] > contentY) break;
            if (x >= left[i] && x <= right[i] && contentY >= top[i] && contentY <= bottom[i]) return i;
        }
        return -1;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        scroller.abortAnimation();
        handler.removeCallbacks(longPressRunnable);
        clearVelocity();
    }
}
