package com.verity.fishfriend;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

final class FishArt {
    private FishArt() {}

    static void drawTankBackground(Canvas c, Paint p, float w, float h, long time, boolean compact) {
        float r = compact ? 17f : 24f;
        p.clearShadowLayer();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xE9091D2D);
        c.drawRoundRect(0, 0, w, h, r, r, p);

        p.setColor(0x2435CFE0);
        c.drawRoundRect(4, 4, w - 4, h - 4, r - 3, r - 3, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(compact ? 1f : 1.5f);
        p.setColor(0xAA4BD9E7);
        c.drawRoundRect(1, 1, w - 1, h - 1, r, r, p);
        p.setColor(0x445CDBE8);
        c.drawRoundRect(6, 6, w - 6, h - 6, r - 5, r - 5, p);
        p.setStyle(Paint.Style.FILL);

        float waterY = h * 0.23f;
        p.setColor(0x1833B9D2);
        c.drawRect(5, waterY, w - 5, h - 5, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        p.setColor(0x4A7DEBF0);
        Path wave = new Path();
        wave.moveTo(10, waterY);
        for (int i = 0; i < 6; i++) {
            float x = 10 + (w - 20) * (i + 1) / 6f;
            float y = waterY + (float) Math.sin(time * 0.0014 + i * 1.3) * (compact ? 1.5f : 2.6f);
            wave.quadTo((x + waveX(i, w)) * 0.5f, y - 2f, x, waterY);
        }
        c.drawPath(wave, p);
        p.setStyle(Paint.Style.FILL);

        drawPlants(c, p, w, h, time, compact);

        p.setColor(0xFF143D47);
        c.drawRoundRect(7, h - 13, w - 7, h - 5, 5, 5, p);
        p.setColor(0xFF26706D);
        for (int i = 0; i < (compact ? 10 : 18); i++) {
            float x = 10 + (w - 20) * (i + 0.5f) / (compact ? 10f : 18f);
            float y = h - 10 + (float) Math.sin(i * 3.2) * 1.5f;
            c.drawCircle(x, y, compact ? 1.1f : 1.7f, p);
        }
    }

    private static float waveX(int i, float w) {
        return (i % 2 == 0 ? 5f : -5f) + w * 0.01f;
    }

    private static void drawPlants(Canvas c, Paint p, float w, float h, long time, boolean compact) {
        int count = compact ? 3 : 5;
        float base = h - (compact ? 13 : 17);
        for (int i = 0; i < count; i++) {
            float x = 14 + (w - 28) * (i + 0.5f) / count;
            float height = (compact ? 17f : 30f) + (i % 3) * (compact ? 3f : 6f);
            float sway = (float) Math.sin(time * 0.0017 + i * 1.6) * (compact ? 2.1f : 4.0f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(compact ? 2f : 3f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(i % 2 == 0 ? 0xFF35D99A : 0xFF51E6A3);
            Path stem = new Path();
            stem.moveTo(x, base);
            stem.cubicTo(x - sway, base - height * 0.38f, x + sway, base - height * 0.7f, x + sway * 0.6f, base - height);
            c.drawPath(stem, p);

            p.setStrokeWidth(compact ? 1.5f : 2.3f);
            Path leaf = new Path();
            leaf.moveTo(x + sway * 0.3f, base - height * 0.55f);
            leaf.quadTo(x + (i % 2 == 0 ? 7 : -7), base - height * 0.7f, x + (i % 2 == 0 ? 10 : -10), base - height * 0.48f);
            c.drawPath(leaf, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    static void drawFish(Canvas c, Paint p, float x, float y, float scale, int neon,
                         int mood, float phase, boolean faceRight) {
        c.save();
        c.translate(x, y);
        c.scale((faceRight ? -1f : 1f) * scale, scale);

        float wag = (float) Math.sin(phase * 2.5f) * 5.2f;
        int line = neon;
        int body = (neon == 0xFFFF914B) ? 0xCC48200E : 0xCC07323D;

        Path tail = new Path();
        tail.moveTo(23, 0);
        tail.lineTo(48 + wag, -17);
        tail.quadTo(43 + wag, 0, 48 + wag, 17);
        tail.close();

        p.setStyle(Paint.Style.FILL);
        p.setColor(body);
        p.setShadowLayer(11f, 0, 0, line);
        c.drawPath(tail, p);
        p.clearShadowLayer();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.8f);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(line);
        c.drawPath(tail, p);

        Path bodyPath = new Path();
        bodyPath.moveTo(-39, 0);
        bodyPath.quadTo(-24, -18, 5, -15);
        bodyPath.quadTo(29, -14, 36, 0);
        bodyPath.quadTo(24, 15, 3, 14);
        bodyPath.quadTo(-24, 16, -39, 0);
        bodyPath.close();

        p.setStyle(Paint.Style.FILL);
        p.setColor(body);
        p.setShadowLayer(12f, 0, 0, line);
        c.drawPath(bodyPath, p);
        p.clearShadowLayer();

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.1f);
        p.setColor(line);
        c.drawPath(bodyPath, p);

        Path dorsal = new Path();
        dorsal.moveTo(-2, -13);
        dorsal.quadTo(8, -29, 21, -16);
        p.setStrokeWidth(2.1f);
        c.drawPath(dorsal, p);

        Path lowerFin = new Path();
        lowerFin.moveTo(0, 13);
        lowerFin.quadTo(11, 28, 20, 13);
        c.drawPath(lowerFin, p);

        p.setStrokeWidth(1.7f);
        p.setColor((neon == 0xFFFF914B) ? 0xFFFFB27F : 0xFF91F8FF);
        for (int i = 0; i < 3; i++) {
            float gx = 4 + i * 7;
            Path gill = new Path();
            gill.moveTo(gx, -7);
            gill.quadTo(gx + 5, 0, gx, 7);
            c.drawPath(gill, p);
        }

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(-26, -3, 3.1f, p);
        p.setColor(0xFF08222C);
        c.drawCircle(-26.5f, -3, 1.45f, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(-27.2f, -4.1f, 0.7f, p);

        if (mood == 4) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.7f);
            p.setColor(line);
            c.drawArc(-31, 2, -19, 11, 20, 140, false, p);
        } else if (mood == 2) {
            p.setColor(0xFFFF86B6);
            c.drawCircle(-19, 7, 2.4f, p);
        }

        p.setStyle(Paint.Style.FILL);
        drawMood(c, p, mood, line, phase);
        c.restore();
        p.clearShadowLayer();
        p.setStyle(Paint.Style.FILL);
    }

    private static void drawMood(Canvas c, Paint p, int mood, int line, float phase) {
        float bob = (float) Math.sin(phase * 3f) * 2f;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(13f);
        p.setFakeBoldText(true);
        switch (mood) {
            case 1:
                p.setColor(0xFFFFE6A6);
                c.drawCircle(0, -26 + bob, 2.1f, p);
                c.drawCircle(8, -31 + bob, 1.5f, p);
                c.drawCircle(15, -26 + bob, 1.2f, p);
                break;
            case 2:
                p.setColor(0xFFFF6B9E);
                c.drawText("♥", 4, -26 + bob, p);
                break;
            case 3:
                p.setColor(0xFFA6E8FF);
                c.drawText("z", 4, -25 + bob, p);
                c.drawText("Z", 13, -33 + bob, p);
                break;
            case 4:
                p.setColor(0xFF75DFFF);
                c.drawCircle(-7, -25 + bob, 2.2f, p);
                c.drawCircle(1, -30 + bob, 1.5f, p);
                break;
            case 5:
                p.setColor(0xFFFFE78F);
                c.drawText("!", 6, -26 + bob, p);
                break;
            case 6:
                p.setColor(0xFFB4EFFF);
                c.drawText("?", 7, -25 + bob, p);
                break;
            default:
                p.setColor(line);
                c.drawCircle(3, -25 + bob, 1.3f, p);
                break;
        }
        p.setFakeBoldText(false);
    }

    static void drawBubbles(Canvas c, Paint p, float w, float h, long time, boolean compact) {
        int count = compact ? 4 : 7;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(compact ? 1f : 1.5f);
        for (int i = 0; i < count; i++) {
            float cycle = (time * 0.026f + i * 24f) % (h * 0.65f);
            float x = 12 + (i * 37f) % Math.max(25f, w - 24);
            float y = h - 18 - cycle;
            float radius = (compact ? 1.4f : 2f) + (i % 3) * (compact ? 0.6f : 1f);
            p.setColor(0x884DEAF2);
            c.drawCircle(x, y, radius, p);
        }
        p.setStyle(Paint.Style.FILL);
    }
}
