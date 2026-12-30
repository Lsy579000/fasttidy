package com.fasttidy.gallery;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Thin rounded progress track with a gradient fill and a small knob. */
public class ThinProgressView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();
    private final RectF fill = new RectF();
    private final float density;
    private final int trackHeight;
    private final float knobRadius;
    private float progress = 0f;
    private float shown = 0f;
    private ValueAnimator animator;
    private LinearGradient gradient;
    private int gradientWidth;

    public ThinProgressView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        trackHeight = Math.max(1, Math.round(5f * density));
        knobRadius = 4.5f * density;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setProgress(float value, boolean animate) {
        float target = Ui.clamp(value, 0f, 1f);
        if (animator != null) animator.cancel();
        if (!animate) {
            progress = target;
            shown = target;
            invalidate();
            return;
        }
        if (Math.abs(progress - target) < 0.0005f) {
            progress = target;
            shown = target;
            invalidate();
            return;
        }
        float start = shown;
        progress = target;
        animator = ValueAnimator.ofFloat(start, target);
        animator.setDuration(520);
        animator.setInterpolator(new DecelerateInterpolator(2f));
        animator.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cy = h / 2f;
        float top = cy - trackHeight / 2f;
        float bottom = cy + trackHeight / 2f;
        float r = trackHeight / 2f;

        paint.setShader(null);
        paint.setColor(Ui.TRACK);
        track.set(0, top, w, bottom);
        canvas.drawRoundRect(track, r, r, paint);

        float end = shown * w;
        if (end > 0.5f) {
            float fillEnd = Math.max(end, trackHeight);
            fill.set(0, top, fillEnd, bottom);
            if (gradient == null || gradientWidth != w) {
                gradientWidth = w;
                gradient = new LinearGradient(0, 0, w, 0,
                        new int[]{Ui.GRAD_START, Ui.ACCENT, Ui.PRIMARY},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            }
            paint.setShader(gradient);
            canvas.drawRoundRect(fill, r, r, paint);
            paint.setShader(null);

            float kx = Ui.clamp(end, knobRadius, w - knobRadius);
            paint.setColor(Ui.withAlpha(Ui.PRIMARY, 0x26));
            canvas.drawCircle(kx, cy, knobRadius + 3.5f * density, paint);
            paint.setColor(Ui.SURFACE);
            canvas.drawCircle(kx, cy, knobRadius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f * density);
            paint.setColor(Ui.PRIMARY);
            canvas.drawCircle(kx, cy, knobRadius, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) animator.cancel();
    }
}
