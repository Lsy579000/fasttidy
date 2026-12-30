package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Small hand-drawn style illustrations used on onboarding and empty states. */
public class IllustrationView extends View {
    public static final int STYLE_GUIDE = 0;
    public static final int STYLE_PERMISSION = 1;
    public static final int STYLE_EMPTY = 2;
    public static final int STYLE_DONE = 3;
    public static final int STYLE_TRASH = 4;

    private final int style;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public IllustrationView(Context context, int style) {
        super(context);
        this.style = style;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float baseW;
        float baseH;
        switch (style) {
            case STYLE_GUIDE: baseW = 300f; baseH = 132f; break;
            case STYLE_PERMISSION: baseW = 240f; baseH = 160f; break;
            case STYLE_TRASH: baseW = 160f; baseH = 120f; break;
            case STYLE_EMPTY:
            case STYLE_DONE:
            default: baseW = 220f; baseH = 150f; break;
        }
        float s = Math.min(getWidth() / baseW, getHeight() / baseH);
        if (s <= 0f) return;
        canvas.save();
        canvas.translate((getWidth() - baseW * s) / 2f, (getHeight() - baseH * s) / 2f);
        canvas.scale(s, s);
        if (style == STYLE_GUIDE) drawGuide(canvas);
        else if (style == STYLE_PERMISSION) drawPermission(canvas);
        else if (style == STYLE_TRASH) drawTrash(canvas);
        else drawEmpty(canvas, style == STYLE_DONE);
        canvas.restore();
    }

    private void fillRound(Canvas c, float l, float t, float r, float b, float rad, int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, rad, rad, p);
    }

    private void shadowOn(float radius, float dy, int color) {
        p.setShadowLayer(radius, 0, dy, color);
    }

    private void shadowOff() {
        p.clearShadowLayer();
    }

    private void card(Canvas c, float cx, float cy, float w, float h, float angle, int top, int bottom, int seed, boolean withLines) {
        c.save();
        c.rotate(angle, cx, cy);
        fillRound(c, cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f, 12f, 0xFFFFFFFF);
        float l = cx - w / 2f + 5f;
        float t = cy - h / 2f + 5f;
        float r = cx + w / 2f - 5f;
        float b = cy + h / 2f - (withLines ? 20f : 5f);
        p.setShader(new LinearGradient(l, t, r, b, top, bottom, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, 8f, 8f, p);
        // little sun / moon
        p.setShader(null);
        p.setColor(0xFFFFD166);
        c.drawCircle(r - 11f, t + 12f, 5.5f, p);
        // hills
        Path hills = new Path();
        if (seed % 2 == 0) {
            hills.moveTo(l, b);
            hills.lineTo(l + (r - l) * 0.28f, t + (b - t) * 0.42f);
            hills.lineTo(l + (r - l) * 0.52f, t + (b - t) * 0.72f);
            hills.lineTo(l + (r - l) * 0.72f, t + (b - t) * 0.50f);
            hills.lineTo(r, b);
        } else {
            hills.moveTo(l, b);
            hills.lineTo(l + (r - l) * 0.36f, t + (b - t) * 0.55f);
            hills.lineTo(l + (r - l) * 0.60f, t + (b - t) * 0.32f);
            hills.lineTo(r, t + (b - t) * 0.72f);
            hills.lineTo(r, b);
        }
        hills.close();
        p.setColor(seed % 2 == 0 ? 0xFF0F9E84 : Ui.PRIMARY_DARK);
        p.setAlpha(205);
        c.drawPath(hills, p);
        p.setAlpha(255);
        c.save();
        rect.set(l, t, r, b);
        c.clipRect(rect);
        Path wave = new Path();
        wave.moveTo(l, b);
        wave.lineTo(l + (r - l) * 0.45f, b - (b - t) * 0.20f);
        wave.lineTo(r, b - (b - t) * 0.38f);
        wave.lineTo(r, b);
        wave.close();
        p.setColor(0x33FFFFFF);
        c.drawPath(wave, p);
        c.restore();

        if (withLines) {
            fillRound(c, l + 1f, cy + h / 2f - 15f, l + 1f + (w - 12f) * 0.58f, cy + h / 2f - 11f, 2f, 0xFFD8E1EE);
            fillRound(c, l + 1f, cy + h / 2f - 8f, l + 1f + (w - 12f) * 0.34f, cy + h / 2f - 4.5f, 2f, 0xFFE8EDF5);
        }
        shadowOff();
        c.restore();
    }

    private void drawGuide(Canvas c) {
        RectF bg = new RectF(4, 4, 296, 128);
        Path clip = new Path();
        clip.addRoundRect(bg, 26, 26, Path.Direction.CW);
        p.setShader(new LinearGradient(4, 4, 296, 128, 0xFFEAF2FF, 0xFFEFFBF7, Shader.TileMode.CLAMP));
        c.drawPath(clip, p);
        p.setShader(null);
        c.save();
        c.clipPath(clip);
        p.setColor(0x55FFFFFF);
        c.drawCircle(36, 6, 44, p);
        p.setColor(0x182E6BFF);
        c.drawCircle(272, 122, 54, p);
        p.setColor(0x22FFB020);
        c.drawCircle(258, 14, 12, p);
        p.setColor(0x1A16C79A);
        c.drawCircle(22, 112, 16, p);
        c.restore();

        // back cards
        shadowOn(8f, 4f, 0x260B1220);
        card(c, 150, 66, 66, 86, -11f, 0xFFFFC48A, 0xFFF9739B, 0, false);
        card(c, 150, 66, 66, 86, 9f, 0xFF8AD9FF, Ui.GRAD_START, 1, false);
        shadowOff();
        // front photo card
        shadowOn(12f, 6f, 0x330B1220);
        card(c, 150, 65, 72, 92, -3f, 0xFF57B7FF, 0xFF6C5CE7, 0, true);
        shadowOff();

        // left / right arrow buttons
        shadowOn(6f, 3f, 0x260B1220);
        fillRound(c, 14, 52, 44, 82, 15, 0xFFFFFFFF);
        fillRound(c, 256, 52, 286, 82, 15, 0xFFFFFFFF);
        shadowOff();
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Ui.PRIMARY);
        path.reset();
        path.moveTo(32, 61);
        path.lineTo(26, 67);
        path.lineTo(32, 73);
        c.drawPath(path, p);
        path.reset();
        path.moveTo(268, 61);
        path.lineTo(274, 67);
        path.lineTo(268, 73);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);

        // red swipe-up chip
        c.save();
        c.rotate(8f, 240, 28);
        shadowOn(7f, 4f, 0x40EF4444);
        fillRound(c, 224, 12, 256, 44, 10, 0xFFF2555F);
        shadowOff();
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f);
        path.reset();
        path.moveTo(240, 35);
        path.lineTo(240, 23);
        path.moveTo(234, 28.5f);
        path.lineTo(240, 22);
        path.lineTo(246, 28.5f);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();

        // sparkles
        drawSparkle(c, 66, 27, 6.5f, 0xFFFFB020);
        drawSparkle(c, 92, 112, 4f, Ui.PRIMARY);
        p.setColor(0xFF16C79A);
        c.drawCircle(206, 112, 3f, p);
    }

    private void drawSparkle(Canvas c, float cx, float cy, float r, int color) {
        p.setColor(color);
        Path sp = new Path();
        sp.moveTo(cx, cy - r);
        sp.quadTo(cx + r * 0.22f, cy - r * 0.22f, cx + r, cy);
        sp.quadTo(cx + r * 0.22f, cy + r * 0.22f, cx, cy + r);
        sp.quadTo(cx - r * 0.22f, cy + r * 0.22f, cx - r, cy);
        sp.quadTo(cx - r * 0.22f, cy - r * 0.22f, cx, cy - r);
        sp.close();
        c.drawPath(sp, p);
    }

    private void drawPermission(Canvas c) {
        p.setShader(new RadialGradient(120, 80, 72, new int[]{0xFFE3EDFF, 0xFFF0FBF7}, null, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(120, 80, 72, p);
        p.setShader(null);
        p.setColor(0x33FFFFFF);
        c.drawCircle(70, 44, 20, p);
        p.setColor(0x26FFB020);
        c.drawCircle(198, 34, 12, p);
        p.setColor(0x2216C79A);
        c.drawCircle(42, 120, 10, p);

        shadowOn(10f, 5f, 0x260B1220);
        card(c, 110, 82, 76, 94, -11f, 0xFFFFB86B, 0xFFF9739B, 0, true);
        card(c, 132, 80, 76, 94, 8f, 0xFF8AD9FF, Ui.GRAD_START, 1, true);
        shadowOff();
        shadowOn(12f, 6f, 0x300B1220);
        card(c, 118, 80, 80, 98, -2f, 0xFF5CC8FF, 0xFF6C5CE7, 0, true);
        shadowOff();

        // shield badge
        shadowOn(8f, 4f, 0x332E6BFF);
        p.setShader(new LinearGradient(172, 104, 204, 138, Ui.GRAD_START, Ui.PRIMARY, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(186, 120, 21, p);
        p.setColor(Ui.PRIMARY);
        c.drawCircle(186, 120, 17, p);
        shadowOff();
        p.setShader(null);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        path.reset();
        path.moveTo(178, 120.5f);
        path.lineTo(184, 126.5f);
        path.lineTo(195, 114f);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);

        drawSparkle(c, 60, 34, 6f, 0xFFFFB020);
        drawSparkle(c, 200, 84, 4.5f, 0xFF16C79A);
    }

    private void drawEmpty(Canvas c, boolean done) {
        p.setShader(new RadialGradient(110, 78, 70, new int[]{0xFFE6EEFF, 0xFFF1FBF8}, null, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(110, 78, 68, p);
        p.setShader(null);
        p.setColor(0x33FFFFFF);
        c.drawCircle(56, 40, 18, p);
        p.setColor(0x26FFB020);
        c.drawCircle(184, 38, 10, p);

        shadowOn(9f, 5f, 0x260B1220);
        if (done) {
            card(c, 98, 80, 68, 84, -13f, 0xFFFFC48A, 0xFFF9739B, 0, true);
            card(c, 124, 80, 68, 84, 10f, 0xFF8AD9FF, Ui.GRAD_START, 1, true);
            shadowOff();
            shadowOn(12f, 6f, 0x300B1220);
            card(c, 110, 78, 72, 90, -2f, 0xFF5CC8FF, 0xFF6C5CE7, 0, true);
            shadowOff();
            shadowOn(8f, 4f, 0x3316C79A);
            fillRound(c, 142, 102, 184, 144, 21, 0xFF16C79A);
            shadowOff();
            p.setColor(0xFFFFFFFF);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.6f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            path.reset();
            path.moveTo(153, 123);
            path.lineTo(160.5f, 130.5f);
            path.lineTo(173, 116f);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            drawSparkle(c, 60, 36, 7f, 0xFFFFB020);
            drawSparkle(c, 190, 60, 4.5f, Ui.PRIMARY);
        } else {
            card(c, 92, 82, 64, 80, -12f, 0xFFFFD08A, 0xFFF9739B, 0, false);
            shadowOff();
            shadowOn(12f, 6f, 0x300B1220);
            // placeholder card with soft dashed-looking frame
            c.save();
            c.rotate(5f, 118, 80);
            fillRound(c, 84, 36, 156, 122, 13, 0xFFFFFFFF);
            p.setColor(0xFFF1F5FB);
            p.setStyle(Paint.Style.FILL);
            rect.set(90, 42, 150, 100);
            c.drawRoundRect(rect, 9, 9, p);
            p.setColor(0xFFB8C6DC);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.6f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            path.reset();
            path.moveTo(98, 92);
            path.lineTo(112, 74);
            path.lineTo(123, 85);
            path.lineTo(132, 78);
            path.lineTo(143, 92);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFCBD6E6);
            c.drawCircle(136, 57, 4.5f, p);
            fillRound(c, 95, 107, 125, 112, 3, 0xFFDDE6F2);
            c.restore();
            shadowOff();
            shadowOn(8f, 4f, 0x332E6BFF);
            fillRound(c, 144, 94, 182, 132, 19, Ui.PRIMARY);
            shadowOff();
            p.setColor(0xFFFFFFFF);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.4f);
            p.setStrokeCap(Paint.Cap.ROUND);
            path.reset();
            path.moveTo(163, 113);
            path.lineTo(163, 101);
            path.moveTo(157, 107);
            path.lineTo(163, 101);
            path.lineTo(169, 107);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            drawSparkle(c, 64, 36, 6.5f, 0xFFFFB020);
            drawSparkle(c, 192, 52, 4f, 0xFF16C79A);
        }
    }

    private void drawTrash(Canvas c) {
        p.setShader(new RadialGradient(80, 62, 52, new int[]{0xFFFFE7EA, 0xFFFFF5F6}, null, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(80, 62, 48, p);
        p.setShader(null);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(80, 62, 31, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.8f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Ui.DANGER);
        // lid
        path.reset();
        path.moveTo(64, 48);
        path.lineTo(96, 48);
        path.moveTo(71, 48);
        path.lineTo(73, 41);
        path.lineTo(87, 41);
        path.lineTo(89, 48);
        c.drawPath(path, p);
        // can
        rect.set(67, 53, 93, 86);
        c.drawRoundRect(rect, 7, 7, p);
        // slats
        p.setStrokeWidth(2.2f);
        path.reset();
        path.moveTo(75, 60);
        path.lineTo(75, 78);
        path.moveTo(80, 60);
        path.lineTo(80, 80);
        path.moveTo(85, 60);
        path.lineTo(85, 78);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        drawSparkle(c, 42, 34, 6f, 0xFFFFB020);
        drawSparkle(c, 122, 40, 4.5f, Ui.PRIMARY);
        p.setColor(0xFF16C79A);
        c.drawCircle(124, 96, 3.5f, p);
    }
}
