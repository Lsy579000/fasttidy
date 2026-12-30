package com.fasttidy.gallery;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Shared gesture logic for video playback surfaces:
 *  - tap: play / pause
 *  - long press while playing: 2x speed, release restores 1x
 *  - horizontal drag while playing: scrub position (left = back, right = forward)
 */
public class VideoGestures {
    public interface Host {
        void onVideoTap();
        void onSpeedChanged(float speed, boolean boosting);
        void onSeeking(boolean active, long positionMs, long durationMs);
    }

    private static final long LONG_PRESS_MS = 360;

    private final VideoPane pane;
    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int slop;

    private boolean down;
    private boolean moved;
    private boolean longFired;
    private boolean boosting;
    private boolean seeking;
    private float downX;
    private float downY;
    private float seekDownX;
    private float msPerPx;
    private long seekStartPos;
    private long seekDur;
    private long lastSeekIssue;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!down || moved || boosting) return;
            longFired = true;
            if (pane.isPlaying() && pane.isPrepared()) {
                boosting = true;
                pane.setSpeed(2f);
                host.onSpeedChanged(2f, true);
            }
        }
    };

    public VideoGestures(Context context, VideoPane pane, Host host) {
        this.pane = pane;
        this.host = host;
        this.slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    /** True while actively controlling playback (not merely when a finger is down). */
    public boolean isBusy() {
        return boosting || seeking || longFired;
    }

    public void cancel() {
        handler.removeCallbacks(longPressRunnable);
        if (boosting) {
            boosting = false;
            pane.setSpeed(1f);
            host.onSpeedChanged(1f, false);
        }
        if (seeking) {
            seeking = false;
            host.onSeeking(false, pane.getPosition(), pane.getDuration());
        }
        down = false;
        moved = false;
        longFired = false;
    }

    public boolean onTouchEvent(View view, MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                handler.removeCallbacks(longPressRunnable);
                down = true;
                moved = false;
                longFired = false;
                boosting = false;
                seeking = false;
                downX = ev.getX();
                downY = ev.getY();
                lastSeekIssue = 0;
                if (pane.isPlaying()) {
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS);
                }
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                // Second finger: give up on single-finger gestures.
                handler.removeCallbacks(longPressRunnable);
                if (boosting) {
                    boosting = false;
                    pane.setSpeed(1f);
                    host.onSpeedChanged(1f, false);
                }
                if (seeking) {
                    seeking = false;
                    host.onSeeking(false, pane.getPosition(), pane.getDuration());
                }
                longFired = true;
                moved = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!down) return true;
                float x = ev.getX();
                float dx = x - downX;
                float dy = ev.getY() - downY;
                if (boosting) {
                    // Holding still keeps 2x; sliding far away cancels the boost.
                    if (Math.abs(dx) > slop * 2.5f || Math.abs(dy) > slop * 2.5f) {
                        boosting = false;
                        pane.setSpeed(1f);
                        host.onSpeedChanged(1f, false);
                        longFired = true;
                    }
                    return true;
                }
                if (!longFired && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                    moved = true;
                    handler.removeCallbacks(longPressRunnable);
                }
                if (seeking) {
                    applySeek(x, false);
                } else if (moved && pane.isPlaying() && pane.isPrepared()
                        && Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > slop) {
                    beginSeek(view, x);
                }
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(longPressRunnable);
                if (boosting) {
                    boosting = false;
                    pane.setSpeed(1f);
                    host.onSpeedChanged(1f, false);
                } else if (seeking) {
                    applySeek(ev.getX(), true);
                    seeking = false;
                    host.onSeeking(false, pane.getPosition(), pane.getDuration());
                } else if (!moved && !longFired) {
                    host.onVideoTap();
                }
                reset();
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancel();
                return true;
            default:
                return true;
        }
    }

    private void reset() {
        down = false;
        moved = false;
        longFired = false;
        boosting = false;
        seeking = false;
    }

    private void beginSeek(View view, float x) {
        seekDur = pane.getDuration();
        if (seekDur <= 0) return;
        seeking = true;
        seekDownX = x;
        seekStartPos = pane.getPosition();
        int w = Math.max(1, view.getWidth() > 0 ? view.getWidth() : pane.getWidth());
        long rangeMs = Math.max(30000L, Math.min(120000L, Math.round(seekDur * 0.5f)));
        msPerPx = rangeMs / (float) w;
        applySeek(x, true);
    }

    private void applySeek(float x, boolean force) {
        if (!seeking || seekDur <= 0) return;
        long target = Math.round(seekStartPos + (x - seekDownX) * msPerPx);
        target = Math.max(0, Math.min(seekDur, target));
        host.onSeeking(true, target, seekDur);
        long now = System.currentTimeMillis();
        if (force || now - lastSeekIssue > 60) {
            lastSeekIssue = now;
            pane.seekTo(target);
        }
    }
}
