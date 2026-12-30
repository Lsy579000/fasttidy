package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.VelocityTracker;
import android.view.View;

/**
 * Image view with pinch / double-tap zoom and pan. When it is not zoomed it
 * reports horizontal drags and single taps to a host (used for paging / closing).
 */
public class ZoomImageView extends View implements GestureDetector.OnGestureListener,
        GestureDetector.OnDoubleTapListener {
    public interface Host {
        void onSingleTap();
        void onHostDrag(float fingerDx);
        void onHostDragEnd(float velocityX);
        void onHostDragCancel();
    }

    private static final float MAX_SCALE = 6f;

    private Bitmap bitmap;
    private final Matrix matrix = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private float scale = 1f;
    private float baseScale = 1f;
    private float tx = 0f;
    private float ty = 0f;
    private Host host;
    private boolean interactive = true;
    private boolean hostDragging;
    private boolean scaling;
    private int activePointer = -1;
    private VelocityTracker vt;
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;

    public ZoomImageView(Context context) {
        super(context);
        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                if (bitmap == null) return false;
                scaling = true;
                if (hostDragging) {
                    hostDragging = false;
                    if (host != null) host.onHostDragCancel();
                }
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                if (bitmap == null) return false;
                float old = scale;
                float ns = clamp(old * detector.getScaleFactor(), 1f, MAX_SCALE);
                if (ns == old) return true;
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                float fx = detector.getFocusX();
                float fy = detector.getFocusY();
                float ratio = ns / old;
                tx = fx - cx - (fx - cx - tx) * ratio;
                ty = fy - cy - (fy - cy - ty) * ratio;
                scale = ns;
                clampPan();
                invalidate();
                return true;
            }

            @Override
            public void onScaleEnd(ScaleGestureDetector detector) {
                scaling = false;
                if (scale < 1.02f) resetZoom();
                invalidate();
            }
        });
        gestureDetector = new GestureDetector(context, this);
        gestureDetector.setOnDoubleTapListener(this);
        setClickable(true);
    }

    public void setHost(Host host) {
        this.host = host;
    }

    /** When false the view ignores touch (used for the non-interactive peek layer). */
    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        setClickable(interactive);
    }

    public void setBitmap(Bitmap bmp) {
        cancelDrag();
        this.bitmap = bmp;
        scale = 1f;
        tx = 0f;
        ty = 0f;
        invalidate();
    }

    public void clearBitmap() {
        cancelDrag();
        this.bitmap = null;
        scale = 1f;
        tx = 0f;
        ty = 0f;
        invalidate();
    }

    public boolean isZoomed() {
        return scale > 1.02f;
    }

    public void resetZoom() {
        scale = 1f;
        tx = 0f;
        ty = 0f;
        invalidate();
    }

    public int getBitmapWidth() {
        return bitmap == null ? 0 : bitmap.getWidth();
    }

    public int getBitmapHeight() {
        return bitmap == null ? 0 : bitmap.getHeight();
    }

    private void cancelDrag() {
        hostDragging = false;
        scaling = false;
        activePointer = -1;
        if (vt != null) {
            vt.recycle();
            vt = null;
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private void clampPan() {
        if (bitmap == null) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float ds = baseScale * scale;
        float dispW = bitmap.getWidth() * ds;
        float dispH = bitmap.getHeight() * ds;
        float maxTx = Math.max(0f, (dispW - w) / 2f);
        float maxTy = Math.max(0f, (dispH - h) / 2f);
        tx = clamp(tx, -maxTx, maxTx);
        ty = clamp(ty, -maxTy, maxTy);
    }

    private void toggleZoom(float fx, float fy) {
        if (bitmap == null) return;
        if (isZoomed()) {
            resetZoom();
            return;
        }
        float target = 2.4f;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float ratio = target / scale;
        tx = fx - cx - (fx - cx - tx) * ratio;
        ty = fy - cy - (fy - cy - ty) * ratio;
        scale = target;
        clampPan();
        invalidate();
    }

    private void updateBaseScale() {
        if (bitmap == null) {
            baseScale = 1f;
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || bitmap.getWidth() <= 0 || bitmap.getHeight() <= 0) {
            baseScale = 1f;
            return;
        }
        baseScale = Math.min(w / (float) bitmap.getWidth(), h / (float) bitmap.getHeight());
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateBaseScale();
        clampPan();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null || bitmap.isRecycled()) return;
        updateBaseScale();
        int w = getWidth();
        int h = getHeight();
        float ds = baseScale * scale;
        matrix.reset();
        matrix.postScale(ds, ds);
        matrix.postTranslate(w / 2f + tx - bitmap.getWidth() * ds / 2f,
                h / 2f + ty - bitmap.getHeight() * ds / 2f);
        canvas.drawBitmap(bitmap, matrix, paint);
    }

    private void panBy(float dx, float dy) {
        tx += dx;
        ty += dy;
        clampPan();
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!interactive) return false;
        if (bitmap == null) return true;
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            activePointer = ev.getPointerId(0);
            if (vt == null) vt = VelocityTracker.obtain();
            else vt.clear();
            vt.addMovement(ev);
            hostDragging = false;
        } else if (vt != null) {
            vt.addMovement(ev);
        }

        scaleDetector.onTouchEvent(ev);
        gestureDetector.onTouchEvent(ev);

        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            if (hostDragging) {
                hostDragging = false;
                if (host != null) host.onHostDragCancel();
            }
        } else if (action == MotionEvent.ACTION_UP) {
            if (hostDragging) {
                hostDragging = false;
                float vx = 0f;
                if (vt != null) {
                    try {
                        vt.computeCurrentVelocity(1000);
                        vx = vt.getXVelocity(activePointer);
                    } catch (Throwable ignored) {}
                }
                if (host != null) host.onHostDragEnd(vx);
            }
            if (vt != null) {
                vt.recycle();
                vt = null;
            }
            activePointer = -1;
        } else if (action == MotionEvent.ACTION_CANCEL) {
            if (hostDragging) {
                hostDragging = false;
                if (host != null) host.onHostDragCancel();
            }
            if (vt != null) {
                vt.recycle();
                vt = null;
            }
            activePointer = -1;
        }
        return true;
    }

    // ---- GestureDetector callbacks ----

    @Override
    public boolean onDown(MotionEvent e) {
        return true;
    }

    @Override
    public void onShowPress(MotionEvent e) {}

    @Override
    public boolean onSingleTapUp(MotionEvent e) {
        return false;
    }

    @Override
    public boolean onSingleTapConfirmed(MotionEvent e) {
        if (host != null) host.onSingleTap();
        return true;
    }

    @Override
    public boolean onDoubleTap(MotionEvent e) {
        toggleZoom(e.getX(), e.getY());
        return true;
    }

    @Override
    public boolean onDoubleTapEvent(MotionEvent e) {
        return true;
    }

    @Override
    public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
        if (bitmap == null || scaling || e2.getPointerCount() > 1) return false;
        if (isZoomed()) {
            // distanceX/Y are negative finger movement; content follows the finger.
            panBy(-distanceX, -distanceY);
            return true;
        }
        if (host == null) return false;
        // Finger dx = -distanceX
        hostDragging = true;
        host.onHostDrag(-distanceX);
        return true;
    }

    @Override
    public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
        return false;
    }

    @Override
    public void onLongPress(MotionEvent e) {}
}
