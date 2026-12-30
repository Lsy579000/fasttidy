package com.fasttidy.gallery;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Looping animated example for the first-run guide: swipe sideways, tap an album to archive
 * and swipe up to the delete tray — a tiny moving finger traces each gesture.
 */
public class GuideDemoView extends View {
    private static final long LOOP_MS = 5400L;
    private final float density;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Drawable trashIcon;
    private ValueAnimator animator;
    private float progress = 0f;

    public GuideDemoView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        Drawable d = context.getDrawable(R.drawable.ic_trash);
        if (d != null) {
            trashIcon = d.mutate();
            trashIcon.setTint(Ui.DANGER);
        } else {
            trashIcon = null;
        }
    }

    private float dp(float v) {
        return v * density;
    }

    private float easeOut(float t) {
        float x = 1f - Math.max(0f, Math.min(1f, t));
        return 1f - x * x * x;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(LOOP_MS);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                postInvalidateOnAnimation();
            });
        }
        if (!animator.isStarted()) animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) animator.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Soft panel backdrop
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.SOFT_BTN);
        r.set(dp(2), dp(2), w - dp(2), h - dp(2));
        canvas.drawRoundRect(r, dp(20), dp(20), p);

        float cx = w / 2f;
        float cy = h * 0.53f;
        float cw = dp(58);
        float ch = dp(78);
        float cardTop = cy - ch / 2f;

        float captionSize = dp(11.5f);
        p.setTextSize(captionSize);
        p.setTypeface(Ui.MEDIUM);
        p.setColor(Ui.TEXT2);
        p.setTextAlign(Paint.Align.LEFT);

        float t = progress;
        if (t < 0.36f) {
            float ph = t / 0.36f;
            canvas.drawText("左右滑动 · 切换图片", dp(16), dp(24), p);
            float slide = 0f;
            float alpha = 1f;
            float finger = 0f;
            if (ph < 0.28f) {
                finger = easeOut(ph / 0.28f);
                slide = -finger * dp(10);
            } else if (ph < 0.80f) {
                float q = (ph - 0.28f) / 0.52f;
                float e = easeOut(q);
                slide = -dp(10) - e * dp(92);
                alpha = 1f - Math.max(0f, (q - 0.72f) / 0.28f);
                finger = 1f + e * 0.9f;
            } else {
                float q = (ph - 0.80f) / 0.20f;
                slide = dp(26) * (1f - easeOut(q));
                alpha = easeOut(q);
                finger = 1.9f - 0.9f * easeOut(q);
            }
            // ghost of next card on the right
            if (ph >= 0.28f) {
                float q = Math.min(1f, (ph - 0.28f) / 0.52f);
                drawMiniCard(canvas, cx + dp(34) + (1f - easeOut(q)) * dp(40), cy, cw * 0.92f, ch * 0.92f, 0.55f + 0.45f * easeOut(q), false);
            }
            drawMiniCard(canvas, cx + slide, cy, cw, ch, alpha, false);
            // arrow hint
            drawArrow(canvas, cx - dp(74), cy, true, 0.85f);
            float fx = cx + slide;
            float fy = cardTop + ch + dp(18) + dp(6) * (float) Math.sin(ph * Math.PI * 2);
            drawFinger(canvas, fx, fy, 0.85f);
        } else if (t < 0.68f) {
            float ph = (t - 0.36f) / 0.32f;
            canvas.drawText("点一下相册 · 卡片归档", dp(16), dp(24), p);
            float albumY = h - dp(34);
            float[] ax = {cx - dp(62), cx, cx + dp(62)};
            float cardAlpha = 1f;
            float cardCx = cx;
            float cardCy = cy - dp(8);
            float cardScale = 1f;
            int tapped = 0;
            if (ph > 0.55f) {
                float q = (ph - 0.55f) / 0.45f;
                float e = easeOut(q);
                cardCx = cx + (ax[0] - cx) * e;
                cardCy = cardCy + (albumY - cardCy) * e;
                cardScale = 1f - 0.62f * e;
                cardAlpha = 1f - Math.max(0f, (q - 0.78f) / 0.22f);
            }
            // albums row (three mini stacked squares)
            for (int i = 0; i < 3; i++) {
                float pulse = 1f;
                if (i == tapped && ph > 0.68f) {
                    float q = (ph - 0.68f) / 0.32f;
                    pulse = 1f + 0.22f * (float) Math.sin(Math.min(1f, q) * Math.PI);
                }
                drawAlbum(canvas, ax[i], albumY, dp(23) * pulse, i == tapped && ph > 0.68f);
            }
            if (cardAlpha > 0.01f) {
                drawMiniCard(canvas, cardCx, cardCy, cw * cardScale, ch * cardScale, cardAlpha, false);
            }
            // finger travels from card down to the first album, then taps
            float fx;
            float fy;
            if (ph < 0.30f) {
                fx = cx;
                fy = cardCy + ch * 0.36f;
            } else if (ph < 0.66f) {
                float e = easeOut((ph - 0.30f) / 0.36f);
                fx = cx + (ax[0] - cx) * e;
                fy = cardCy + ch * 0.36f + (albumY - (cardCy + ch * 0.36f)) * e;
            } else {
                fx = ax[0];
                fy = albumY;
            }
            drawFinger(canvas, fx, fy, ph > 0.66f && ph < 0.84f ? 0.72f : 0.85f);
            if (ph > 0.66f && ph < 0.90f) {
                float q = (ph - 0.66f) / 0.24f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2));
                p.setColor(Ui.withAlpha(Ui.PRIMARY, Math.round((1f - q) * 150)));
                canvas.drawCircle(ax[0], albumY, dp(16) + q * dp(28), p);
                p.setStyle(Paint.Style.FILL);
            }
        } else {
            float ph = (t - 0.68f) / 0.32f;
            canvas.drawText("向上滑 · 移入待删除", dp(16), dp(24), p);
            float up = 0f;
            if (ph > 0.25f) up = easeOut((ph - 0.25f) / 0.6f);
            float cardCy = cy - up * dp(56);
            float alpha = 1f - Math.max(0f, (ph - 0.78f) / 0.22f);
            drawMiniCard(canvas, cx, cardCy, cw, ch, alpha, ph > 0.38f);
            // trash target pill
            int ta = Math.round(255 * Math.min(1f, ph / 0.25f));
            p.setColor(Ui.withAlpha(Ui.DANGER_SOFT, Math.min(255, Math.round(ta * 0.95f))));
            r.set(cx - dp(26), dp(34), cx + dp(26), dp(34) + dp(34));
            canvas.drawRoundRect(r, dp(12), dp(12), p);
            if (trashIcon != null) {
                int s = (int) dp(20);
                int ix = (int) (cx - s / 2f);
                int iy = (int) (dp(34) + dp(17) - s / 2f);
                trashIcon.setBounds(ix, iy, ix + s, iy + s);
                trashIcon.setAlpha(Math.min(255, ta));
                trashIcon.draw(canvas);
            }
            float fy = ph < 0.25f ? cardTop + ch + dp(16) : cardTop + ch * 0.75f - up * dp(60) + dp(10);
            drawFinger(canvas, cx, fy, 0.85f);
        }

        // small progress dots at the bottom
        float dotY = h - dp(10);
        for (int i = 0; i < 3; i++) {
            boolean active = (i == 0 && t < 0.36f) || (i == 1 && t >= 0.36f && t < 0.68f) || (i == 2 && t >= 0.68f);
            p.setColor(active ? Ui.PRIMARY : Ui.withAlpha(Ui.TEXT3, 90));
            canvas.drawCircle(cx + (i - 1) * dp(11), dotY, dp(active ? 3.2f : 2.2f), p);
        }
    }

    private void drawMiniCard(Canvas canvas, float cx, float cy, float cw, float ch, float alpha, boolean deleteTint) {
        if (alpha <= 0.01f || cw <= 0 || ch <= 0) return;
        int a = Math.min(255, Math.max(0, Math.round(alpha * 255)));
        r.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f);
        float rad = dp(9);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.SURFACE);
        canvas.drawRoundRect(r, rad, rad, p);
        // inner photo block
        float inset = dp(4);
        RectF inner = new RectF(r.left + inset, r.top + inset, r.right - inset, r.bottom - inset);
        p.setColor(deleteTint ? Ui.withAlpha(Ui.DANGER, Math.min(255, a)) : Ui.withAlpha(Ui.PRIMARY_SOFT, a));
        canvas.drawRoundRect(inner, dp(6), dp(6), p);
        // tiny landscape glyph
        p.setColor(deleteTint ? Ui.withAlpha(0xFFFFFFFF, Math.round(a * 0.85f)) : Ui.withAlpha(Ui.PRIMARY, Math.round(a * 0.75f)));
        float gcx = cx;
        float gcy = cy;
        canvas.drawCircle(gcx + inner.width() * 0.16f, gcy - inner.height() * 0.14f, dp(3.4f), p);
        path.reset();
        path.moveTo(gcx - inner.width() * 0.30f, gcy + inner.height() * 0.22f);
        path.lineTo(gcx - inner.width() * 0.06f, gcy - inner.height() * 0.06f);
        path.lineTo(gcx + inner.width() * 0.10f, gcy + inner.height() * 0.10f);
        path.lineTo(gcx + inner.width() * 0.22f, gcy - inner.height() * 0.02f);
        path.lineTo(gcx + inner.width() * 0.32f, gcy + inner.height() * 0.22f);
        path.close();
        canvas.drawPath(path, p);
        // border
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.2f));
        p.setColor(Ui.withAlpha(Ui.STROKE, a));
        r.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f);
        canvas.drawRoundRect(r, rad, rad, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawAlbum(Canvas canvas, float cx, float cy, float half, boolean active) {
        float s = half;
        // stacked card back
        canvas.save();
        canvas.rotate(-8f, cx, cy);
        r.set(cx - s, cy - s, cx + s, cy + s);
        p.setColor(Ui.ACCENT_SOFT);
        canvas.drawRoundRect(r, dp(7), dp(7), p);
        canvas.restore();
        canvas.save();
        canvas.rotate(7f, cx, cy);
        r.set(cx - s, cy - s, cx + s, cy + s);
        p.setColor(active ? Ui.PRIMARY : Ui.PRIMARY_SOFT);
        canvas.drawRoundRect(r, dp(7), dp(7), p);
        canvas.restore();
        if (active) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2f));
            p.setColor(Ui.withAlpha(Ui.PRIMARY, 110));
            canvas.drawCircle(cx, cy, s + dp(7), p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    private void drawArrow(Canvas canvas, float x, float y, boolean left, float alpha) {
        p.setColor(Ui.withAlpha(Ui.PRIMARY, Math.round(160 * Math.max(0f, Math.min(1f, alpha)))));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2.4f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        float d = dp(9) * (left ? -1 : 1);
        path.reset();
        path.moveTo(x - d * 0.4f, y);
        path.lineTo(x + d, y);
        path.moveTo(x + d * 0.3f, y - dp(6));
        path.lineTo(x + d * 1.3f, y);
        path.lineTo(x + d * 0.3f, y + dp(6));
        canvas.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawFinger(Canvas canvas, float x, float y, float scale) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.withAlpha(Ui.PRIMARY, 40));
        canvas.drawCircle(x, y, dp(16) * scale, p);
        p.setColor(0xF2FFFFFF);
        canvas.drawCircle(x, y, dp(9) * scale, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.8f));
        p.setColor(Ui.PRIMARY);
        canvas.drawCircle(x, y, dp(9) * scale, p);
        p.setStyle(Paint.Style.FILL);
    }
}
