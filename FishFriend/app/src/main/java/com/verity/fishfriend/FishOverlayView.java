package com.verity.fishfriend;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

final class FishOverlayView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Fish> fish = new ArrayList<>();
    private final List<Food> food = new ArrayList<>();
    private final Random random = new Random();
    private final long started = System.currentTimeMillis();
    private long lastFrame = 0L;
    private final float density;
    private int foodCount = 0;
    private long replenishTransferAt = 0L;
    private boolean pendingTransfer = false;
    private long replenishTransferAt = 0L;
    private boolean pendingTransfer = false;

    FishOverlayView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setBackgroundColor(android.graphics.Color.TRANSPARENT);
    }

    private float dp(float value) {
        return value * density;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fish.clear();
        fish.add(new Fish(-dp(100), h * 0.34f, dp(245), 0.92f, 0xFF25DDF1, 0));
        fish.add(new Fish(w + dp(100), h * 0.58f, dp(305), 0.78f, 0xFFFF914B, 1));
        fish.add(new Fish(-dp(170), h * 0.76f, dp(205), 0.63f, 0xFF25DDF1, 2));
        if (pendingTransfer) {
            pendingTransfer = false;
            beginTransferSwim();
        }
    }

    void beginTransferSwim() {
        if (fish.isEmpty()) {
            pendingTransfer = true;
            return;
        }
        Fish chosen = null;
        for (Fish candidate : fish) {
            if (!candidate.transfering && !candidate.departed) {
                chosen = candidate;
                break;
            }
        }
        if (chosen == null) return;
        food.clear();
        chosen.transfering = true;
        chosen.direction = 1;
        chosen.speed = dp(640);
        chosen.baseY = getHeight() * 0.44f;
        chosen.y = chosen.baseY;
        chosen.phase = 0f;
        invalidate();
    }

    void dropFood(float x, float y) {
        foodCount++;
        for (int i = 0; i < 9; i++) {
            Food bit = new Food();
            bit.x = x + (random.nextFloat() - 0.5f) * dp(34);
            bit.y = y + (random.nextFloat() - 0.5f) * dp(18);
            bit.vx = (random.nextFloat() - 0.5f) * dp(64);
            bit.vy = dp(45 + random.nextFloat() * 85);
            bit.life = 4200L;
            bit.glyph = i % 3 == 0 ? "*" : (i % 3 == 1 ? "·" : "⁕");
            food.add(bit);
        }
        while (food.size() > 45) food.remove(0);
        invalidate();
    }

    void addTransferredFish() {
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = System.currentTimeMillis();
        long elapsed = now - started;
        float dt = lastFrame == 0L ? 0.016f : Math.min(0.05f, Math.max(0.001f, (now - lastFrame) / 1000f));
        lastFrame = now;

        drawAmbient(canvas, w, h, elapsed);
        updateFood(dt, now);
        for (int i = 0; i < fish.size(); i++) {
            Fish f = fish.get(i);
            updateFish(f, dt, w, h, elapsed, now);
            if (f.departed) {
                fish.remove(i--);
                replenishTransferAt = now + 1300L;
                continue;
            }
            if (f.transfering) drawTransferTrail(canvas, f, elapsed);
            int mood = now < f.happyUntil ? 2 : (int) ((elapsed / 7600L + f.moodOffset) % 7L);
            FishArt.drawFish(canvas, paint, f.x, f.y, f.scale, f.color,
                    mood, elapsed * 0.0016f + i, f.direction > 0);
        }
        if (replenishTransferAt > 0L && now >= replenishTransferAt) {
            fish.add(new Fish(-dp(120), h * 0.44f, dp(255), 0.82f, 0xFF25DDF1, 0));
            replenishTransferAt = 0L;
        }
        drawFood(canvas);
        postInvalidateDelayed(16L);
    }

    private void updateFish(Fish f, float dt, float w, float h, long elapsed, long now) {
        if (f.transfering) {
            f.x += dp(640) * dt;
            f.y = f.baseY + (float) Math.sin(elapsed * 0.0040f) * dp(10);
            if (f.x > w + dp(190)) f.departed = true;
            return;
        }
        Food target = nearestFood(f);
        if (target != null) {
            float dx = target.x - f.x;
            float dy = target.y - f.y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance < dp(30)) {
                target.life = 0L;
                f.happyUntil = now + 2400L;
            } else {
                float speed = dp(390);
                f.x += dx / Math.max(1f, distance) * speed * dt;
                f.y += dy / Math.max(1f, distance) * speed * dt;
                f.direction = dx >= 0 ? 1 : -1;
                return;
            }
        }

        f.x += f.direction * f.speed * dt;
        f.y = f.baseY + (float) Math.sin(elapsed * 0.0026f + f.phase) * dp(24);
        if (f.direction > 0 && f.x > w + dp(160)) {
            f.x = -dp(160);
            f.phase += 1.7f;
        } else if (f.direction < 0 && f.x < -dp(160)) {
            f.x = w + dp(160);
            f.phase += 1.2f;
        }
    }

    private void drawTransferTrail(Canvas canvas, Fish f, long elapsed) {
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 4; i++) {
            float drift = (float) Math.sin(elapsed * 0.006f + i) * dp(5);
            paint.setStrokeWidth(dp(1.7f));
            paint.setColor(0xAA6DECF4);
            paint.setShadowLayer(dp(8), 0f, 0f, 0xFF35DCEB);
            canvas.drawCircle(f.x - dp(34 + i * 22), f.y + drift, dp(5 + (i % 2) * 2), paint);
        }
        paint.clearShadowLayer();
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawTransferTrail(Canvas canvas, Fish f, long elapsed) {
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 4; i++) {
            float drift = (float) Math.sin(elapsed * 0.006f + i) * dp(5);
            paint.setStrokeWidth(dp(1.7f));
            paint.setColor(0xAA6DECF4);
            paint.setShadowLayer(dp(8), 0f, 0f, 0xFF35DCEB);
            canvas.drawCircle(f.x - dp(34 + i * 22), f.y + drift, dp(5 + (i % 2) * 2), paint);
        }
        paint.clearShadowLayer();
        paint.setStyle(Paint.Style.FILL);
    }

    private Food nearestFood(Fish f) {
        Food best = null;
        float bestD = Float.MAX_VALUE;
        for (Food bit : food) {
            if (bit.life <= 0L) continue;
            float dx = bit.x - f.x;
            float dy = bit.y - f.y;
            float d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = bit;
            }
        }
        return best;
    }

    private void updateFood(float dt, long now) {
        Iterator<Food> it = food.iterator();
        while (it.hasNext()) {
            Food bit = it.next();
            bit.x += bit.vx * dt;
            bit.y += bit.vy * dt;
            bit.life -= (long) (dt * 1000f);
            if (bit.life <= 0L || bit.y > getHeight() + dp(20)) it.remove();
        }
    }

    private void drawFood(Canvas c) {
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(android.graphics.Typeface.create("monospace", android.graphics.Typeface.BOLD));
        paint.setTextSize(dp(21));
        for (Food bit : food) {
            int alpha = Math.min(255, (int) (bit.life / 4200f * 255f));
            paint.setColor((alpha << 24) | 0x00FFE78F);
            paint.setShadowLayer(dp(9), 0, 0, 0xFFFFD75E);
            c.drawText(bit.glyph, bit.x, bit.y, paint);
        }
        paint.clearShadowLayer();
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
    }

    private void drawAmbient(Canvas canvas, float w, float h, long elapsed) {
        FishArt.drawBubbles(canvas, paint, w, h, elapsed, false);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 4; i++) {
            float x = i < 2 ? dp(18 + i * 18) : w - dp(18 + (i - 2) * 18);
            float base = h - dp(16);
            float height = dp(40 + (i % 2) * 22);
            float sway = (float) Math.sin(elapsed * 0.0015 + i) * dp(6);
            paint.setStrokeWidth(dp(2.4f));
            paint.setColor(i % 2 == 0 ? 0xFF39D99A : 0xFF55EAA6);
            Path stem = new Path();
            stem.moveTo(x, base);
            stem.cubicTo(x - sway, base - height * 0.42f, x + sway, base - height * 0.74f,
                    x + sway * 0.5f, base - height);
            canvas.drawPath(stem, paint);
            paint.setStrokeWidth(dp(1.7f));
            Path leaf = new Path();
            leaf.moveTo(x + sway * 0.2f, base - height * 0.48f);
            leaf.quadTo(x + (i % 2 == 0 ? dp(8) : -dp(8)), base - height * 0.72f,
                    x + (i % 2 == 0 ? dp(11) : -dp(11)), base - height * 0.46f);
            canvas.drawPath(leaf, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private static final class Fish {
        float x, y, baseY, speed, scale, phase;
        int color, direction, moodOffset;
        long happyUntil;
        boolean transfering;
        boolean departed;
        boolean transfering;
        boolean departed;
        Fish(float x, float y, float speed, float scale, int color, int offset) {
            this.x=x; this.y=y; this.baseY=y; this.speed=speed; this.scale=scale;
            this.color=color; this.direction=offset == 1 ? -1 : 1;
            this.phase=offset*1.6f; this.moodOffset=offset*2;
        }
    }

    private static final class Food {
        float x,y,vx,vy;
        long life;
        String glyph;
    }
}
