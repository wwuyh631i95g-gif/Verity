package com.verity.codelife;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

public final class CodeArtRenderer {
    public static final int MODE_EYE = 0;
    public static final int MODE_WEB = 1;
    public static final int MODE_CODE = 2;
    public static final int MODE_IRIS = 3;
    public static final int MODE_CORE = 4;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private int mode = MODE_EYE;
    private float touchX = 0.5f;
    private float touchY = 0.48f;
    private boolean touched;
    private float spiderX = -1;
    private float spiderY = -1;

    public void setMode(int value) {
        mode = Math.max(MODE_EYE, Math.min(MODE_CORE, value));
    }

    public void setTouch(float x, float y, boolean active) {
        touchX = clamp(x, 0f, 1f);
        touchY = clamp(y, 0f, 1f);
        touched = active;
    }

    public void draw(Canvas canvas, float width, float height, long clockMs) {
        if (width <= 0 || height <= 0) return;
        float t = clockMs / 1000f;
        canvas.drawColor(Color.rgb(2, 5, 10));
        drawAtmosphere(canvas, width, height, t);

        switch (mode) {
            case MODE_WEB:
                drawWebScene(canvas, width, height, t);
                break;
            case MODE_CODE:
                drawCodeScene(canvas, width, height, t);
                break;
            case MODE_IRIS:
                drawEyeScene(canvas, width, height, t, true);
                break;
            case MODE_CORE:
                drawCoreScene(canvas, width, height, t);
                break;
            case MODE_EYE:
            default:
                drawEyeScene(canvas, width, height, t, false);
                break;
        }

        drawInterface(canvas, width, height, t);
    }

    private void drawAtmosphere(Canvas c, float w, float h, float t) {
        p.setShader(new RadialGradient(w * 0.5f, h * 0.48f, Math.max(w, h) * 0.72f,
                new int[]{Color.rgb(11, 25, 38), Color.rgb(4, 9, 17), Color.rgb(2, 5, 10)},
                new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        for (int i = 0; i < 72; i++) {
            float x = fract((float) Math.sin(i * 91.73f) * 43758.54f) * w;
            float y = fract((float) Math.sin(i * 17.31f + 4.7f) * 17321.91f) * h;
            float pulse = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 1.2f + i));
            int alpha = (int) (18 + pulse * 55);
            p.setColor(Color.argb(alpha, 85, 204, 218));
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, 0.7f + pulse * 1.1f, p);
        }

        p.setColor(Color.argb(18, 63, 135, 159));
        p.setStrokeWidth(0.65f);
        for (int y = 0; y < h; y += 26) c.drawLine(0, y, w, y, p);
        for (int x = 0; x < w; x += 26) c.drawLine(x, 0, x, h, p);
    }

    private void drawEyeScene(Canvas c, float w, float h, float t, boolean dramatic) {
        float cx = w * 0.5f;
        float cy = h * 0.49f;
        float rx = Math.min(w * 0.43f, h * 0.63f);
        float ry = Math.min(h * (dramatic ? 0.245f : 0.205f), rx * 0.68f);
        int hot = dramatic ? Color.rgb(255, 55, 48) : Color.rgb(255, 74, 91);
        int cold = dramatic ? Color.rgb(255, 134, 83) : Color.rgb(87, 220, 219);

        glow(c, cx, cy, rx * 1.55f, Color.argb(dramatic ? 72 : 40, 211, 38, 55));

        Path eye = new Path();
        eye.moveTo(cx - rx, cy);
        eye.quadTo(cx - rx * 0.10f, cy - ry * 1.52f, cx + rx, cy);
        eye.quadTo(cx + rx * 0.10f, cy + ry * 1.52f, cx - rx, cy);
        eye.close();

        p.setShader(new LinearGradient(cx, cy - ry, cx, cy + ry,
                new int[]{Color.rgb(198, 208, 212), Color.rgb(246, 232, 224), Color.rgb(120, 139, 151)},
                null, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawPath(eye, p);
        p.setShader(null);

        c.save();
        c.clipPath(eye);
        for (int i = 0; i < 34; i++) {
            float vx = cx + (float) Math.sin(i * 8.1f) * rx * 0.86f;
            float vy = cy + (float) Math.cos(i * 3.7f) * ry * 0.75f;
            float ex = cx + (float) Math.sin(i * 5.2f + 2) * rx * 0.93f;
            float ey = cy + (float) Math.cos(i * 7.3f) * ry * 0.91f;
            p.setColor(Color.argb(20 + (i % 5) * 5, 126, 40, 55));
            p.setStrokeWidth(0.45f + (i % 3) * 0.25f);
            c.drawLine(vx, vy, ex, ey, p);
        }
        float ix = cx + (touchX - 0.5f) * rx * 0.34f;
        float iy = cy + (touchY - 0.5f) * ry * 0.30f;
        drawIris(c, ix, iy, Math.min(rx * 0.58f, ry * 1.02f), t, hot, cold, dramatic);
        c.restore();

        Path upper = new Path();
        upper.moveTo(cx - rx * 1.02f, cy);
        upper.quadTo(cx - rx * 0.12f, cy - ry * 1.45f, cx + rx * 1.02f, cy);
        Path lower = new Path();
        lower.moveTo(cx - rx * 1.02f, cy);
        lower.quadTo(cx, cy + ry * 1.48f, cx + rx * 1.02f, cy);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dramatic ? 4.1f : 2.5f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Color.argb(235, 91, 24, 39));
        c.drawPath(upper, p);
        p.setColor(Color.argb(210, 74, 39, 49));
        p.setStrokeWidth(1.7f);
        c.drawPath(lower, p);

        if (dramatic) {
            for (int i = 0; i < 24; i++) {
                float a = i * 0.27f + t * 0.12f;
                float r1 = rx * 0.93f;
                float r2 = rx * (1.02f + 0.06f * (float) Math.sin(i * 2.1f + t));
                p.setColor(Color.argb(72, 255, 38, 42));
                p.setStrokeWidth(0.8f);
                c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1 * 0.6f,
                        cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2 * 0.6f, p);
            }
        }

        for (int i = 0; i < 8; i++) {
            float yy = cy - ry + (i * 2.5f + t * 21f) % (ry * 2f);
            p.setColor(Color.argb(dramatic ? 25 : 17, hot == 0 ? 255 : 255, 32, 45));
            p.setStrokeWidth(0.7f);
            c.drawLine(cx - rx * 1.05f, yy, cx + rx * 1.05f, yy, p);
        }
        drawGlitchBands(c, w, h, t, dramatic ? 0.17f : 0.09f, hot);
    }

    private void drawIris(Canvas c, float cx, float cy, float r, float t,
                          int hot, int cold, boolean dramatic) {
        glow(c, cx, cy, r * 1.65f, Color.argb(88, Color.red(hot), Color.green(hot), Color.blue(hot)));
        p.setShader(new RadialGradient(cx - r * 0.24f, cy - r * 0.28f, r * 1.35f,
                new int[]{Color.rgb(245, 180, 119), hot,
                        dramatic ? Color.rgb(116, 10, 20) : Color.rgb(12, 72, 83),
                        Color.rgb(4, 8, 14)},
                new float[]{0f, 0.35f, 0.76f, 1f}, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        for (int ring = 0; ring < 4; ring++) {
            p.setColor(Color.argb(110 - ring * 16, ring % 2 == 0 ? 255 : 50, 93, 92));
            p.setStrokeWidth(1f + ring * 0.45f);
            c.drawCircle(cx, cy, r * (0.38f + ring * 0.16f), p);
        }

        int rays = dramatic ? 112 : 78;
        for (int i = 0; i < rays; i++) {
            float a = (float) (i * Math.PI * 2 / rays) + (float) Math.sin(t * 0.24f) * 0.08f;
            float inner = r * (0.32f + 0.11f * (0.5f + 0.5f * (float) Math.sin(i * 4.2f)));
            float outer = r * (0.79f + 0.18f * (0.5f + 0.5f * (float) Math.cos(i * 2.7f + t)));
            p.setColor(Color.argb(90 + (i % 5) * 22,
                    dramatic ? 255 : 40 + (i % 4) * 25,
                    dramatic ? 72 : 192,
                    dramatic ? 43 : 207));
            p.setStrokeWidth(i % 7 == 0 ? 1.8f : 0.75f);
            c.drawLine(cx + (float) Math.cos(a) * inner, cy + (float) Math.sin(a) * inner,
                    cx + (float) Math.cos(a) * outer, cy + (float) Math.sin(a) * outer, p);
        }

        p.setShader(new RadialGradient(cx - r * 0.18f, cy - r * 0.22f, r * 0.49f,
                new int[]{Color.rgb(35, 18, 20), Color.rgb(2, 3, 7), Color.BLACK},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, r * 0.34f, p);
        p.setShader(null);

        p.setColor(Color.argb(235, 255, 245, 224));
        c.drawCircle(cx - r * 0.22f, cy - r * 0.25f, r * 0.085f, p);
        p.setColor(Color.argb(120, 255, 255, 255));
        c.drawCircle(cx + r * 0.15f, cy + r * 0.12f, r * 0.035f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(Color.argb(190, cold == 0 ? 255 : Color.red(cold), Color.green(cold), Color.blue(cold)));
        p.setStrokeWidth(1.35f);
        c.drawCircle(cx, cy, r * 0.97f, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawWebScene(Canvas c, float w, float h, float t) {
        float cx = w * 0.5f;
        float cy = h * 0.49f;
        float radius = Math.min(w * 0.47f, h * 0.37f);

        glow(c, cx, cy, radius * 1.25f, Color.argb(60, 0, 166, 255));
        for (int ray = 0; ray < 18; ray++) {
            float a = (float) (ray * Math.PI * 2 / 18) + 0.04f * (float) Math.sin(t * 0.3f);
            p.setColor(Color.argb(100, 38, 179, 220));
            p.setStrokeWidth(ray % 3 == 0 ? 1.15f : 0.65f);
            c.drawLine(cx, cy, cx + (float) Math.cos(a) * radius,
                    cy + (float) Math.sin(a) * radius, p);
        }

        for (int ring = 1; ring <= 9; ring++) {
            float rr = radius * ring / 9f;
            Path web = new Path();
            for (int i = 0; i <= 144; i++) {
                float a = (float) (i * Math.PI * 2 / 144);
                float wobble = 1f + 0.018f * (float) Math.sin(a * 7 + ring * 0.8f + t * 0.28f);
                float x = cx + (float) Math.cos(a) * rr * wobble;
                float y = cy + (float) Math.sin(a) * rr * wobble;
                if (i == 0) web.moveTo(x, y); else web.lineTo(x, y);
            }
            p.setColor(Color.argb(72 + ring * 7, 27, 150 + ring * 7, 202));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(ring == 9 ? 1.25f : 0.65f);
            c.drawPath(web, p);
        }

        for (int i = 0; i < 18; i++) {
            float a = (float) (i * Math.PI * 2 / 18);
            float nx = cx + (float) Math.cos(a) * radius * (0.52f + 0.13f * (float) Math.sin(t + i));
            float ny = cy + (float) Math.sin(a) * radius * (0.52f + 0.13f * (float) Math.sin(t + i));
            glow(c, nx, ny, 9f, Color.argb(110, 0, 212, 255));
            p.setColor(Color.argb(180, 115, 239, 248));
            c.drawCircle(nx, ny, 1.5f, p);
        }

        float targetX = touched ? touchX * w : cx + (float) Math.cos(t * 0.56f) * radius * 0.48f;
        float targetY = touched ? touchY * h : cy + (float) Math.sin(t * 0.71f) * radius * 0.38f;
        if (spiderX < 0) {
            spiderX = targetX;
            spiderY = targetY;
        }
        spiderX += (targetX - spiderX) * 0.035f;
        spiderY += (targetY - spiderY) * 0.035f;
        drawSpider(c, spiderX, spiderY, t);

        p.setTypeface(Typeface.MONOSPACE);
        p.setTextSize(Math.max(8, w * 0.022f));
        p.setColor(Color.argb(90, 83, 202, 219));
        c.drawText("NODE LINK / 0x7F", w * 0.07f, h * 0.18f, p);
        c.drawText("SIGNAL: ACTIVE", w * 0.07f, h * 0.22f, p);
        drawGlitchBands(c, w, h, t, 0.055f, Color.rgb(31, 205, 235));
    }

    private void drawSpider(Canvas c, float x, float y, float t) {
        glow(c, x, y, 40f, Color.argb(120, 35, 255, 88));
        for (int leg = 0; leg < 8; leg++) {
            float a = (float) (leg * Math.PI / 4) + (leg < 4 ? 0.1f : (float) Math.PI);
            float wave = (float) Math.sin(t * 8.5f + leg * 1.6f) * 5.5f;
            float side = leg < 4 ? 1f : -1f;
            float mx = x + (float) Math.cos(a) * (15f + wave * 0.25f) + side * 4f;
            float my = y + (float) Math.sin(a) * (14f + wave * 0.35f);
            float fx = x + (float) Math.cos(a) * (30f + wave) + side * 10f;
            float fy = y + (float) Math.sin(a) * (27f + wave);
            p.setColor(Color.argb(230, 107, 255, 69));
            p.setStrokeWidth(2.2f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(x, y, mx, my, p);
            p.setStrokeWidth(1.55f);
            c.drawLine(mx, my, fx, fy, p);
            p.setColor(Color.argb(155, 44, 197, 96));
            c.drawLine(fx, fy, fx + (float) Math.cos(a) * 5f, fy + (float) Math.sin(a) * 5f, p);
        }
        p.setShader(new RadialGradient(x - 4, y - 5, 22,
                new int[]{Color.rgb(207, 255, 108), Color.rgb(41, 207, 71), Color.rgb(4, 57, 36)},
                null, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawOval(x - 12, y - 17, x + 12, y + 17, p);
        p.setShader(null);
        p.setColor(Color.rgb(153, 255, 90));
        c.drawCircle(x, y - 16, 8.5f, p);
        p.setColor(Color.rgb(4, 20, 13));
        c.drawCircle(x - 3, y - 17, 2.1f, p);
        c.drawCircle(x + 3, y - 17, 2.1f, p);
    }

    private void drawCodeScene(Canvas c, float w, float h, float t) {
        String alphabet = "01アイ<>[]{}#/+-";
        int columns = Math.max(12, (int) (w / 15f));
        p.setTypeface(Typeface.MONOSPACE);
        p.setTextSize(Math.max(10, Math.min(15, w * 0.034f)));
        for (int col = 0; col < columns; col++) {
            float x = col * (w / columns);
            float speed = 26f + (col % 5) * 13f;
            float offset = (col * 47.3f + t * speed) % (h + 140f);
            for (int row = 0; row < 13; row++) {
                float y = offset - row * 19f;
                if (y < -20 || y > h + 18) continue;
                int index = Math.abs((int) (col * 19 + row * 7 + t * 2)) % alphabet.length();
                int alpha = Math.max(22, 170 - row * 12);
                p.setColor(Color.argb(alpha, 45 + row * 4, 197 + row * 3, 159 + row * 6));
                c.drawText(String.valueOf(alphabet.charAt(index)), x, y, p);
            }
        }

        float cx = w * 0.5f;
        float cy = h * 0.49f;
        float r = Math.min(w * 0.35f, h * 0.25f);
        glow(c, cx, cy, r * 1.8f, Color.argb(90, 37, 145, 255));
        for (int ring = 0; ring < 7; ring++) {
            Path orbit = new Path();
            for (int i = 0; i <= 180; i++) {
                float a = (float) (i * Math.PI * 2 / 180);
                float twist = a * (ring % 2 == 0 ? 1f : -1f) + t * (0.18f + ring * 0.025f);
                float rr = r * (0.28f + ring * 0.12f) * (1f + 0.08f * (float) Math.sin(a * 5 + t));
                float x = cx + (float) Math.cos(twist) * rr;
                float y = cy + (float) Math.sin(twist) * rr * 0.82f;
                if (i == 0) orbit.moveTo(x, y); else orbit.lineTo(x, y);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f);
            p.setColor(Color.argb(100 + ring * 12,
                    ring % 2 == 0 ? 54 : 214, 143 + ring * 9, 255));
            c.drawPath(orbit, p);
        }
        for (int i = 0; i < 44; i++) {
            float a = i * 2.399f + t * 0.23f;
            float rr = r * (0.25f + 0.76f * fract(i * 0.618f));
            float px = cx + (float) Math.cos(a) * rr;
            float py = cy + (float) Math.sin(a) * rr * 0.82f;
            p.setColor(Color.argb(190, 100 + i % 80, 175, 255));
            c.drawCircle(px, py, i % 4 == 0 ? 2f : 1f, p);
        }
        p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(11, w * 0.04f));
        p.setColor(Color.argb(210, 225, 238, 255));
        c.drawText("ART MADE WITH CODE", cx, cy + r * 1.48f, p);
        p.setTextAlign(Paint.Align.LEFT);
        drawGlitchBands(c, w, h, t, 0.13f, Color.rgb(72, 141, 255));
    }

    private void drawCoreScene(Canvas c, float w, float h, float t) {
        float cx = w * 0.5f;
        float cy = h * 0.49f;
        float r = Math.min(w * 0.35f, h * 0.26f);
        glow(c, cx, cy, r * 2.15f, Color.argb(82, 80, 53, 255));

        for (int orbit = 0; orbit < 11; orbit++) {
            float base = r * (0.36f + orbit * 0.085f);
            Path path = new Path();
            for (int i = 0; i <= 220; i++) {
                float a = (float) (i * Math.PI * 2 / 220);
                float twist = a + t * (orbit % 2 == 0 ? 0.16f : -0.21f) + orbit * 0.41f;
                float warp = 1f + 0.12f * (float) Math.sin(a * (3 + orbit % 5) + t * 0.8f);
                float x = cx + (float) Math.cos(twist) * base * warp;
                float y = cy + (float) Math.sin(twist) * base * warp * (0.62f + orbit * 0.025f);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(orbit % 3 == 0 ? 1.6f : 0.7f);
            p.setColor(Color.argb(70 + orbit * 12,
                    110 + orbit * 9, 72 + orbit * 7, 255));
            c.drawPath(path, p);
        }

        for (int i = 0; i < 150; i++) {
            float a = i * 2.399f + t * (0.15f + (i % 7) * 0.012f);
            float rr = r * (0.15f + 1.05f * fract(i * 0.754877f));
            float x = cx + (float) Math.cos(a) * rr;
            float y = cy + (float) Math.sin(a * 1.02f) * rr * 0.67f;
            int color = i % 3 == 0 ? Color.rgb(255, 83, 185) : Color.rgb(101, 194, 255);
            p.setColor(Color.argb(90 + (i % 7) * 22, Color.red(color), Color.green(color), Color.blue(color)));
            c.drawCircle(x, y, i % 9 == 0 ? 2.4f : 1.1f, p);
        }

        p.setShader(new RadialGradient(cx - r * 0.13f, cy - r * 0.18f, r * 0.68f,
                new int[]{Color.rgb(255, 205, 255), Color.rgb(143, 71, 255),
                        Color.rgb(43, 26, 126), Color.argb(0, 10, 6, 40)},
                new float[]{0f, 0.32f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, r * 0.62f, p);
        p.setShader(null);

        Path crystal = new Path();
        crystal.moveTo(cx, cy - r * 0.56f);
        crystal.cubicTo(cx + r * 0.52f, cy - r * 0.18f, cx + r * 0.37f, cy + r * 0.4f, cx, cy + r * 0.53f);
        crystal.cubicTo(cx - r * 0.41f, cy + r * 0.27f, cx - r * 0.53f, cy - r * 0.22f, cx, cy - r * 0.56f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setColor(Color.argb(215, 227, 188, 255));
        c.drawPath(crystal, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(220, 232, 196, 255));
        c.drawCircle(cx, cy, 3.2f, p);
        drawGlitchBands(c, w, h, t, 0.075f, Color.rgb(164, 83, 255));
    }

    private void drawInterface(Canvas c, float w, float h, float t) {
        String[] names = {"BIOLOGICAL SENSOR", "NETWORK ORGANISM", "GENERATIVE SIGNAL", "RED SPECTRUM", "EVENT HORIZON"};
        p.setTypeface(Typeface.MONOSPACE);
        p.setTextSize(Math.max(8, Math.min(11, w * 0.025f)));
        p.setColor(Color.argb(190, 100, 194, 207));
        c.drawText("CODELIFE  /  " + names[mode], w * 0.055f, h * 0.055f, p);
        p.setColor(Color.argb(100, 96, 165, 181));
        c.drawLine(w * 0.055f, h * 0.073f, w * 0.945f, h * 0.073f, p);
        c.drawText("LIVE RENDER  •  FRAME " + ((int) (t * 30) % 9999), w * 0.055f, h * 0.945f, p);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText("VERITY / 01", w * 0.945f, h * 0.945f, p);
        p.setTextAlign(Paint.Align.LEFT);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        p.setColor(Color.argb(115, 47, 105, 123));
        float corner = Math.min(w, h) * 0.035f;
        c.drawLine(w * 0.04f, h * 0.11f, w * 0.04f + corner, h * 0.11f, p);
        c.drawLine(w * 0.04f, h * 0.11f, w * 0.04f, h * 0.11f + corner, p);
        c.drawLine(w * 0.96f, h * 0.11f, w * 0.96f - corner, h * 0.11f, p);
        c.drawLine(w * 0.96f, h * 0.11f, w * 0.96f, h * 0.11f + corner, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawGlitchBands(Canvas c, float w, float h, float t, float strength, int color) {
        int count = Math.max(2, (int) (strength * 65));
        for (int i = 0; i < count; i++) {
            float phase = t * (1.7f + i * 0.09f) + i * 4.37f;
            if (Math.sin(phase) < 0.48f) continue;
            float y = fract(i * 0.618f + t * (0.03f + i * 0.002f)) * h;
            float x = (float) Math.sin(phase * 2.1f) * w * 0.035f;
            float len = w * (0.12f + fract(i * 0.283f) * 0.76f);
            p.setColor(Color.argb(28 + (i % 4) * 10, Color.red(color), Color.green(color), Color.blue(color)));
            p.setStrokeWidth(i % 5 == 0 ? 2.3f : 0.7f);
            c.drawLine(Math.max(0, x), y, Math.min(w, x + len), y, p);
        }
    }

    private void glow(Canvas c, float x, float y, float radius, int color) {
        if (radius <= 0) return;
        int transparent = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color));
        p.setShader(new RadialGradient(x, y, radius,
                new int[]{color, Color.argb(Color.alpha(color) / 3, Color.red(color), Color.green(color), Color.blue(color)), transparent},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, radius, p);
        p.setShader(null);
    }

    private float fract(float value) {
        return value - (float) Math.floor(value);
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
