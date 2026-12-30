package com.fasttidy.gallery;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

/**
 * Three recycled cards that support horizontal page swipes and an upward
 * "move to delete tray" swipe with live drag feedback.
 */
public class SwipeDeckView extends ViewGroup {
    public interface Listener {
        void onIndexChanged(int index);
        void onItemSwipedUp(MediaItem item, int oldIndex);
        void onEdgeReached(int direction);
        void onGestureStart();
        void onCardTap(MediaItem item);
        void onVideoError(MediaItem item);
        void onCardInfo(MediaItem item);
    }

    private static final int MODE_NONE = 0;
    private static final int MODE_H = 1;
    private static final int MODE_V = 2;

    private final int touchSlop;
    private final float density;
    private final float baseScale = 0.93f;
    private final float baseTransY;
    private final float zPrev;
    private final float zNext;
    private final float zCur;
    private final float zUnderActive;

    private MediaCardView prevView;
    private MediaCardView nextView;
    private MediaCardView curView;

    private List<MediaItem> items = new ArrayList<>();
    private int index = 0;
    private Listener listener;
    private boolean animating = false;
    private boolean dragging = false;
    private boolean locked = false;
    private int mode = MODE_NONE;

    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private int activePointerId = -1;
    private VelocityTracker velocityTracker;
    private ValueAnimator deleteAnimator;
    private float deleteProgress = 0f;

    public SwipeDeckView(Context context, MediaRepository repository) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        baseTransY = Ui.dpF(context, 6f);
        zPrev = Ui.dpF(context, 0.1f);
        zNext = Ui.dpF(context, 0.05f);
        zCur = Ui.dpF(context, 2.0f);
        zUnderActive = Ui.dpF(context, 1.0f);
        setClipChildren(false);
        setClipToPadding(false);

        prevView = new MediaCardView(context, repository);
        nextView = new MediaCardView(context, repository);
        curView = new MediaCardView(context, repository);
        addView(prevView);
        addView(nextView);
        addView(curView);
        MediaCardView.TapListener tap = new MediaCardView.TapListener() {
            @Override
            public void onCardTapped(MediaItem item) {
                if (listener != null) listener.onCardTap(item);
            }

            @Override
            public void onVideoError(MediaItem item) {
                if (listener != null) listener.onVideoError(item);
            }

            @Override
            public void onCardInfo(MediaItem item) {
                if (listener != null) listener.onCardInfo(item);
            }
        };
        prevView.setTapListener(tap);
        nextView.setTapListener(tap);
        curView.setTapListener(tap);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public int getIndex() {
        return index;
    }

    public List<MediaItem> getItems() {
        return items;
    }

    /** The card currently on top (used to snapshot the archive animation). */
    public MediaCardView getCurrentCardView() {
        return curView;
    }

    /** Mute preference of the card on top; carried into full-screen playback. */
    public boolean getCurrentCardMuted() {
        return curView == null || curView.isMuted();
    }

    /** Rebinds the deck to the (mutable) list owned by the activity. */
    public void setData(List<MediaItem> data, int newIndex) {
        cancelDeleteAnimator();
        this.items = data;
        if (data == null || data.isEmpty()) {
            this.index = 0;
        } else {
            this.index = Math.max(0, Math.min(newIndex, data.size() - 1));
        }
        animating = false;
        dragging = false;
        locked = false;
        mode = MODE_NONE;
        deleteProgress = 0f;
        cleanupVelocity();
        bindAll();
    }

    public void pausePlayback() {
        if (curView != null) curView.pausePlayback();
        if (prevView != null) prevView.pausePlayback();
        if (nextView != null) nextView.pausePlayback();
    }

    private void bindAll() {
        if (items == null || items.isEmpty()) {
            for (MediaCardView v : new MediaCardView[]{prevView, nextView, curView}) {
                v.animate().cancel();
                v.stopPlayback();
                v.setVisibility(GONE);
                v.setClickable(false);
            }
            return;
        }
        curView.setVisibility(VISIBLE);
        curView.setClickable(true);
        curView.bind(items.get(index), true);
        resetCardTransforms(curView);
        applyIdle(curView, 1f, 0f, zCur);

        if (index > 0) {
            prevView.setVisibility(VISIBLE);
            prevView.setClickable(false);
            prevView.bind(items.get(index - 1), false);
            resetCardTransforms(prevView);
            applyIdle(prevView, baseScale, baseTransY, zPrev);
        } else {
            prevView.setClickable(false);
            prevView.animate().cancel();
            prevView.stopPlayback();
            prevView.setVisibility(GONE);
        }
        if (index + 1 < items.size()) {
            nextView.setVisibility(VISIBLE);
            nextView.setClickable(false);
            nextView.bind(items.get(index + 1), false);
            resetCardTransforms(nextView);
            applyIdle(nextView, baseScale, baseTransY, zNext);
        } else {
            nextView.setClickable(false);
            nextView.animate().cancel();
            nextView.stopPlayback();
            nextView.setVisibility(GONE);
        }
    }

    private void applyIdle(MediaCardView v, float scale, float ty, float z) {
        v.setTranslationX(0f);
        v.setTranslationY(ty);
        v.setRotation(0f);
        v.setAlpha(1f);
        v.setScaleX(scale);
        v.setScaleY(scale);
        v.setTranslationZ(z);
    }

    private void resetCardTransforms(MediaCardView v) {
        v.animate().cancel();
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        v.setRotation(0f);
        v.setAlpha(1f);
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setDeleteProgress(0f);
    }

    private void resetUnderCards() {
        if (prevView.getVisibility() == VISIBLE) applyIdle(prevView, baseScale, baseTransY, zPrev);
        if (nextView.getVisibility() == VISIBLE) applyIdle(nextView, baseScale, baseTransY, zNext);
    }

    private void raiseUnder(MediaCardView v, float progress) {
        float p = Ui.clamp(progress, 0f, 1f);
        v.setTranslationX(0f);
        v.setTranslationY(baseTransY * (1f - p));
        v.setRotation(0f);
        v.setAlpha(1f);
        float s = baseScale + (1f - baseScale) * p;
        v.setScaleX(s);
        v.setScaleY(s);
        v.setTranslationZ(zUnderActive);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        int childW = Math.max(0, width - getPaddingLeft() - getPaddingRight());
        int childH = Math.max(0, height - getPaddingTop() - getPaddingBottom());
        int cw = MeasureSpec.makeMeasureSpec(childW, MeasureSpec.EXACTLY);
        int ch = MeasureSpec.makeMeasureSpec(childH, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(cw, ch);
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int left = getPaddingLeft();
        int top = getPaddingTop();
        for (int i = 0; i < getChildCount(); i++) {
            android.view.View child = getChildAt(i);
            child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
        }
    }

    private void beginDrag() {
        dragging = true;
        curView.pausePlayback();
        if (listener != null) listener.onGestureStart();
    }

    private void resolveAxisAllowed(float dx, float dy) {
        if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
            locked = true;
            if (Math.abs(dx) > Math.abs(dy)) {
                mode = MODE_H;
                beginDrag();
            } else if (dy < 0) {
                mode = MODE_V;
                beginDrag();
            } else {
                mode = MODE_NONE;
            }
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (items == null || items.isEmpty() || animating) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                lastX = downX;
                lastY = downY;
                mode = MODE_NONE;
                dragging = false;
                locked = false;
                activePointerId = ev.getPointerId(0);
                if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
                else velocityTracker.clear();
                velocityTracker.addMovement(ev);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (locked) return mode != MODE_NONE;
                // A playing video owns its own gestures (tap / long-press 2x / drag seek).
                if (curView != null && curView.isVideoInteracting()) return false;
                float x = ev.getX();
                float y = ev.getY();
                float dx = x - downX;
                float dy = y - downY;
                if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
                    resolveAxisAllowed(dx, dy);
                    if (mode != MODE_NONE) {
                        lastX = x;
                        lastY = y;
                        return true;
                    }
                }
                return false;
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (items == null || items.isEmpty()) return false;
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (animating) return true;
                downX = ev.getX();
                downY = ev.getY();
                lastX = downX;
                lastY = downY;
                mode = MODE_NONE;
                dragging = false;
                locked = false;
                activePointerId = ev.getPointerId(0);
                if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
                else velocityTracker.clear();
                velocityTracker.addMovement(ev);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (animating) return true;
                if (velocityTracker != null) velocityTracker.addMovement(ev);
                float x = ev.getX();
                float y = ev.getY();
                float dx = x - downX;
                float dy = y - downY;
                if (!locked) {
                    resolveAxisAllowed(dx, dy);
                }
                if (mode == MODE_H) {
                    updateHorizontal(dx);
                } else if (mode == MODE_V) {
                    updateVertical(dx, dy);
                }
                lastX = x;
                lastY = y;
                return true;
            case MotionEvent.ACTION_POINTER_UP: {
                int pointerIndex = ev.getActionIndex();
                int pointerId = ev.getPointerId(pointerIndex);
                if (pointerId == activePointerId) {
                    int newIndex = pointerIndex == 0 ? 1 : 0;
                    if (newIndex < ev.getPointerCount()) {
                        activePointerId = ev.getPointerId(newIndex);
                        downX += ev.getX(newIndex) - ev.getX(pointerIndex);
                        downY += ev.getY(newIndex) - ev.getY(pointerIndex);
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (animating) {
                    cleanupVelocity();
                    return true;
                }
                float vx = 0f;
                float vy = 0f;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000, Ui.dpF(getContext(), 7000f));
                    vx = velocityTracker.getXVelocity(activePointerId);
                    vy = velocityTracker.getYVelocity(activePointerId);
                }
                float ux = ev.getX() - downX;
                float uy = ev.getY() - downY;
                if (mode == MODE_H) {
                    settleHorizontal(ux, vx);
                } else if (mode == MODE_V) {
                    settleVertical(uy, vy);
                } else if (!locked && curView.isClickable()) {
                    curView.performClick();
                }
                locked = false;
                mode = MODE_NONE;
                cleanupVelocity();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (dragging) springBack();
                else {
                    dragging = false;
                    locked = false;
                    mode = MODE_NONE;
                }
                cleanupVelocity();
                return true;
            default:
                return true;
        }
    }

    private void updateHorizontal(float dx) {
        float w = Math.max(1f, curView.getWidth());
        if (dx < 0) {
            // Swipe left: current card follows the finger and slides out to the left,
            // revealing the next card that sits underneath.
            int targetIndex = index + 1;
            boolean hasTarget = targetIndex < items.size();
            float effective = hasTarget ? dx : dx * 0.20f;
            float progress = Ui.clamp(Math.abs(effective) / w, 0f, 1f);

            curView.setTranslationX(effective);
            curView.setTranslationY(0f);
            curView.setRotation(0f);
            curView.setAlpha(1f);
            curView.setScaleX(1f);
            curView.setScaleY(1f);
            curView.setTranslationZ(zCur);

            resetUnderCards();
            if (hasTarget) {
                raiseUnder(nextView, progress);
            }
        } else if (dx > 0) {
            // Swipe right: the previous card slides in from the left on top of the current card,
            // following the finger; the current card stays still underneath.
            int targetIndex = index - 1;
            boolean hasTarget = targetIndex >= 0;
            float effective = hasTarget ? dx : dx * 0.16f;

            curView.setTranslationY(0f);
            curView.setRotation(0f);
            curView.setAlpha(1f);
            curView.setScaleX(1f);
            curView.setScaleY(1f);
            curView.setTranslationZ(zCur);
            if (hasTarget) {
                curView.setTranslationX(0f);
                prevView.setVisibility(VISIBLE);
                prevView.setAlpha(1f);
                prevView.setScaleX(1f);
                prevView.setScaleY(1f);
                prevView.setTranslationY(0f);
                prevView.setRotation(0f);
                if (nextView.getVisibility() == VISIBLE) applyIdle(nextView, baseScale, baseTransY, zNext);
                prevView.setTranslationZ(zCur + Ui.dpF(getContext(), 1f));
                prevView.setTranslationX(-w + effective);
            } else {
                curView.setTranslationX(effective);
                resetUnderCards();
            }
        }
    }

    private void updateVertical(float dx, float dy) {
        float h = Math.max(1f, curView.getHeight());
        float w = Math.max(1f, curView.getWidth());
        float progress = Ui.clamp(-dy / h, 0f, 1f);
        float shownDy = dy < 0 ? dy : dy * 0.16f;
        float tx = dx * 0.16f;

        curView.setTranslationY(shownDy);
        curView.setTranslationX(tx);
        curView.setRotation(tx / w * 3.5f);
        float s = 1f - 0.05f * progress;
        curView.setScaleX(s);
        curView.setScaleY(s);
        curView.setDeleteProgress(progress);
        deleteProgress = progress;

        resetUnderCards();
        MediaCardView under = index + 1 < items.size() ? nextView : (index > 0 ? prevView : null);
        if (under != null && under.getVisibility() == VISIBLE) {
            raiseUnder(under, Ui.clamp(progress * 1.55f, 0f, 1f));
        }
    }

    private void settleHorizontal(float dx, float velocityX) {
        int dir = dx < 0 ? -1 : 1;
        int targetIndex = index + dir;
        boolean hasTarget = targetIndex >= 0 && targetIndex < items.size();
        float w = Math.max(1f, curView.getWidth());
        float effective = hasTarget ? dx : dx * 0.20f;
        boolean fling = Math.abs(velocityX) > Ui.dpF(getContext(), 680f)
                && Math.signum(velocityX) == dir && Math.abs(dx) > Ui.dpF(getContext(), 10f);
        boolean pass = hasTarget && (Math.abs(effective) > w * 0.24f || fling);
        dragging = false;
        if (pass) {
            flingHorizontal(dir);
        } else {
            if (!hasTarget && Math.abs(dx) > w * 0.08f && listener != null) {
                listener.onEdgeReached(dir);
            }
            springBack();
        }
    }

    private void settleVertical(float dy, float velocityY) {
        float h = Math.max(1f, curView.getHeight());
        boolean up = -dy > h * 0.135f
                || (velocityY < -Ui.dpF(getContext(), 720f) && -dy > Ui.dpF(getContext(), 14f));
        dragging = false;
        deleteProgress = 0f;
        if (up) flingUp();
        else springBack();
    }

    private void springBack() {
        if (animating) return;
        animating = true;
        final float startDelete = deleteProgress;
        final float w = Math.max(1f, curView.getWidth());
        boolean incomingPrev = prevView.getVisibility() == VISIBLE
                && prevView.getTranslationZ() > curView.getTranslationZ() + 0.01f
                && prevView.getTranslationX() < 0f;
        curView.setTranslationZ(zCur);
        curView.animate().translationX(0f).translationY(0f).rotation(0f)
                .scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(230).setInterpolator(Ui.EASE_OUT)
                .withEndAction(() -> {
                    animating = false;
                    dragging = false;
                    mode = MODE_NONE;
                    deleteProgress = 0f;
                    bindAll();
                }).start();
        if (startDelete > 0.001f) {
            cancelDeleteAnimator();
            deleteAnimator = ValueAnimator.ofFloat(startDelete, 0f);
            deleteAnimator.setDuration(190);
            deleteAnimator.addUpdateListener(a -> {
                if (!animating) return;
                curView.setDeleteProgress((float) a.getAnimatedValue());
                deleteProgress = (float) a.getAnimatedValue();
            });
            deleteAnimator.start();
        }
        if (incomingPrev) {
            prevView.animate().translationX(-w).setDuration(210)
                    .setInterpolator(Ui.EASE_OUT).start();
        } else {
            animateUnderToIdle(prevView);
        }
        animateUnderToIdle(nextView);
    }

    private void animateUnderToIdle(MediaCardView v) {
        if (v.getVisibility() != VISIBLE) return;
        v.animate().scaleX(baseScale).scaleY(baseScale).translationY(baseTransY)
                .setDuration(230).setInterpolator(Ui.EASE_OUT).start();
        v.setTranslationZ(zPrev);
    }

    private void flingHorizontal(int dir) {
        animating = true;
        deleteProgress = 0f;
        final int newIndex = index + dir;
        final MediaCardView oldCur = curView;
        final MediaCardView oldPrev = prevView;
        final MediaCardView oldNext = nextView;
        float w = Math.max(getWidth(), curView.getWidth());
        float distance = w + Ui.dpF(getContext(), 80f);

        Runnable finish = () -> {
            resetCardTransforms(oldCur);
            resetCardTransforms(oldPrev);
            resetCardTransforms(oldNext);
            if (dir < 0) {
                curView = oldNext;
                prevView = oldCur;
                nextView = oldPrev;
            } else {
                curView = oldPrev;
                prevView = oldNext;
                nextView = oldCur;
            }
            index = newIndex;
            animating = false;
            dragging = false;
            locked = false;
            mode = MODE_NONE;
            bindAll();
            if (listener != null) listener.onIndexChanged(index);
        };

        if (dir < 0) {
            // Current slides fully off to the left; next stays raised underneath and settles.
            oldNext.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
                    .setDuration(200).setInterpolator(Ui.EASE_OUT).start();
            oldCur.animate().translationX(-distance).alpha(1f)
                    .setDuration(230).setInterpolator(Ui.EASE_OUT)
                    .withEndAction(finish).start();
        } else {
            // Previous card (already on top, following the finger) glides to the center.
            oldCur.animate().translationX(0f).setDuration(200).setInterpolator(Ui.EASE_OUT).start();
            oldPrev.animate().translationX(0f)
                    .setDuration(200).setInterpolator(Ui.EASE_OUT)
                    .withEndAction(finish).start();
        }
    }

    private void flingUp() {
        animating = true;
        final MediaCardView oldCur = curView;
        final MediaCardView oldPrev = prevView;
        final MediaCardView oldNext = nextView;
        final int oldIndex = index;
        final boolean hasNext = index + 1 < items.size();
        final MediaCardView under = hasNext ? oldNext : (index > 0 ? oldPrev : null);
        float dy = -(Math.max(getHeight(), curView.getHeight()) + Ui.dpF(getContext(), 70f));

        if (under != null) {
            under.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
                    .setDuration(255).setInterpolator(Ui.EASE_OUT).start();
        }
        oldCur.animate().translationY(dy).translationX(oldCur.getTranslationX() - Ui.dpF(getContext(), 6f))
                .rotation(-5f).alpha(0.12f)
                .setDuration(255).setInterpolator(new AccelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    MediaItem removed = items.get(oldIndex);
                    if (listener != null) listener.onItemSwipedUp(removed, oldIndex);
                    resetCardTransforms(oldCur);
                    resetCardTransforms(oldPrev);
                    resetCardTransforms(oldNext);
                    deleteProgress = 0f;
                    animating = false;
                    dragging = false;
                    locked = false;
                    mode = MODE_NONE;
                    if (items.isEmpty()) {
                        index = 0;
                        bindAll();
                        if (listener != null) listener.onIndexChanged(0);
                        return;
                    }
                    int newIndex = Math.min(oldIndex, items.size() - 1);
                    if (hasNext) {
                        curView = oldNext;
                        prevView = oldCur;
                        nextView = oldPrev;
                    } else {
                        curView = oldPrev;
                        prevView = oldNext;
                        nextView = oldCur;
                    }
                    index = newIndex;
                    bindAll();
                    if (listener != null) listener.onIndexChanged(index);
                }).start();
    }

    private void cancelDeleteAnimator() {
        if (deleteAnimator != null) {
            deleteAnimator.cancel();
            deleteAnimator = null;
        }
    }

    private void cleanupVelocity() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        activePointerId = -1;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelDeleteAnimator();
        cleanupVelocity();
        pausePlayback();
    }
}
