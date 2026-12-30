package com.fasttidy.gallery;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Soft pastel light-leaks behind the whole app. */
public class BackdropView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();

    public BackdropView(Context context) {
        super(context);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        canvas.drawColor(Ui.BG);

        paint.setShader(new RadialGradient(w * 0.96f, h * 0.03f, w * 0.82f,
                new int[]{Ui.withAlpha(Ui.PRIMARY, 0x26), Ui.withAlpha(Ui.PRIMARY, 0x0F), Ui.withAlpha(Ui.PRIMARY, 0x00)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        paint.setShader(new RadialGradient(w * 0.02f, h * 0.70f, w * 0.76f,
                new int[]{Ui.withAlpha(Ui.ACCENT, 0x24), Ui.withAlpha(Ui.ACCENT, 0x0D), Ui.withAlpha(Ui.ACCENT, 0x00)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        paint.setShader(new RadialGradient(w * 0.92f, h * 0.93f, w * 0.62f,
                new int[]{Ui.withAlpha(Ui.GRAD_START, 0x16), Ui.withAlpha(Ui.GRAD_START, 0x08), Ui.withAlpha(Ui.GRAD_START, 0x00)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        clip.reset();
    }
}
