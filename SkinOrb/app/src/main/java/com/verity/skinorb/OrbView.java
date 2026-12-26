package com.verity.skinorb;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

public class OrbView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long startedAt = System.currentTimeMillis();
    private boolean burst;

    public OrbView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void triggerBurst() {
        burst = true;
        startedAt = System.currentTimeMillis();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float base = Math.min(w, h) * 0.34f;
        float t = (System.currentTimeMillis() - startedAt) / 1000f;
        float pulse = 1f + (float) Math.sin(t * 2.4f) * 0.045f;
        if (burst) {
            float age = t;
            if (age > 2.5f) burst = false;
            else pulse += (float) Math.sin(age * 19f) * (1f - age / 2.5f) * 0.15f;
        }
        float radius = base * pulse;

        paint.setShader(new RadialGradient(cx, cy, radius * 2.05f,
                new int[]{0x99C4B5FD, 0x335B21B6, 0x005B21B6},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 2.05f, paint);
        paint.setShader(null);

        paint.setColor(0xFF6D28D9);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(new RadialGradient(cx - radius * 0.3f, cy - radius * 0.34f,
                radius * 1.35f, new int[]{0xFFF5EFFF, 0xFFB794F4, 0xFF5B21B6},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 0.88f, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, radius * 0.035f));
        paint.setColor(0xDDE9D5FF);
        canvas.save();
        canvas.rotate(t * 34f, cx, cy);
        RectF orbit = new RectF(cx - radius * 1.42f, cy - radius * 0.48f,
                cx + radius * 1.42f, cy + radius * 0.48f);
        canvas.drawOval(orbit, paint);
        canvas.restore();

        canvas.save();
        canvas.rotate(-t * 51f, cx, cy);
        paint.setColor(0x99FFFFFF);
        RectF secondOrbit = new RectF(cx - radius * 1.12f, cy - radius * 0.72f,
                cx + radius * 1.12f, cy + radius * 0.72f);
        canvas.drawOval(secondOrbit, paint);
        canvas.restore();
        paint.setStyle(Paint.Style.FILL);

        float dot = radius * 0.105f;
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.03f, dot, paint);
        canvas.drawCircle(cx + radius * 0.28f, cy - radius * 0.03f, dot, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, radius * 0.045f));
        canvas.drawArc(new RectF(cx - radius * 0.25f, cy + radius * 0.04f,
                cx + radius * 0.25f, cy + radius * 0.48f), 15f, 150f, false, paint);
        paint.setStyle(Paint.Style.FILL);

        if (burst && t < 2.5f) {
            for (int i = 0; i < 10; i++) {
                double a = (Math.PI * 2 * i / 10.0) + t * 1.8;
                float distance = radius * (1.35f + (t % 1f) * 0.6f);
                float x = cx + (float) Math.cos(a) * distance;
                float y = cy + (float) Math.sin(a) * distance;
                paint.setColor(0xFFE9D5FF);
                canvas.drawCircle(x, y, Math.max(2f, radius * 0.035f), paint);
            }
        }

        if (burst || t < 100000f) postInvalidateDelayed(24);
    }
}
