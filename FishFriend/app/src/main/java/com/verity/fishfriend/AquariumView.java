package com.verity.fishfriend;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

final class AquariumView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long started = System.currentTimeMillis();
    private long happyUntil = 0L;
    private int food = 0;

    AquariumView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    void feed() {
        food++;
        happyUntil = System.currentTimeMillis() + 4200L;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        long now = System.currentTimeMillis();
        long elapsed = now - started;
        FishArt.drawTankBackground(canvas, paint, w, h, elapsed, false);
        FishArt.drawBubbles(canvas, paint, w, h, elapsed, false);

        int mood;
        if (now < happyUntil) mood = 2;
        else {
            int cycle = (int) ((elapsed / 11500L) % 7L);
            mood = cycle;
        }

        float range = Math.max(30f, w - 190f);
        float p1 = (float) ((elapsed * 0.20f) % (range * 2f));
        float p2 = (float) ((elapsed * 0.26f + range * 0.73f) % (range * 2f));
        boolean right1 = p1 < range;
        boolean right2 = p2 < range;
        float x1 = 56f + (right1 ? p1 : range * 2f - p1);
        float x2 = 70f + (right2 ? p2 : range * 2f - p2);
        float y1 = h * 0.48f + (float) Math.sin(elapsed * 0.0032) * 8f;
        float y2 = h * 0.67f + (float) Math.sin(elapsed * 0.0028 + 1.6) * 6f;
        int extraToken = getContext().getSharedPreferences("fishfriend", Context.MODE_PRIVATE).getInt("extra_token", 0);
        float pairScale = extraToken == 0 ? 1f : 0.72f;
        FishArt.drawFish(canvas, paint, x1, y1, Math.min(1f, w / 350f) * pairScale, 0xFF25DDF1, mood, elapsed * 0.001f, right1);
        FishArt.drawFish(canvas, paint, x2, y2, Math.min(0.78f, w / 440f) * pairScale, 0xFFFF914B, mood == 2 ? 2 : (mood + 2) % 7, elapsed * 0.0012f, right2);
        if (extraToken != 0) {
            float x3 = w * 0.76f + (float) Math.sin(elapsed * 0.0014f) * 20f;
            float x4 = w * 0.87f + (float) Math.sin(elapsed * 0.0011f + 1.4f) * 14f;
            FishArt.drawFish(canvas, paint, x3, h * 0.39f, 0.42f, 0xFF25DDF1, (mood + 2) % 7, elapsed * 0.0018f, !right1);
            FishArt.drawFish(canvas, paint, x4, h * 0.65f, 0.33f, 0xFFFF914B, mood, elapsed * 0.0014f, right1);
        }

        paint.setColor(0xFFB5F8FF);
        paint.setTextSize(10f);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("FISH FRIEND  •  " + food + " кормлений", 16, 22, paint);
        paint.setFakeBoldText(false);
        paint.setColor(0xBFFFFFFF);
        paint.setTextSize(10f);
        canvas.drawText(now < happyUntil ? "Рыбки довольны! ✦" : "Коснись аквариума, чтобы покормить", 16, h - 20, paint);
        postInvalidateDelayed(34L);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            feed();
            performClick();
            return true;
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
