package com.verity.nazarstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class StickerCanvasView extends View {
    private static class Sticker {
        int type;
        float x = 0.5f;
        float y = 0.5f;
        float size = 0.19f;
        float rotation = 0f;
        Sticker(int type) { this.type = type; }
    }

    private final List<Sticker> stickers = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF mediaRect = new RectF();
    private float mediaAspect = 1f;
    private int selected = -1;

    private float startSize;
    private float startRotation;
    private float startDistance;
    private float startAngle;

    public StickerCanvasView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setClickable(true);
    }

    public void setMediaAspectRatio(float aspect) {
        if (aspect > 0.05f && aspect < 20f) mediaAspect = aspect;
        invalidate();
    }

    public int getStickerCount() {
        return stickers.size();
    }

    public void clearStickers() {
        stickers.clear();
        selected = -1;
        invalidate();
    }

    public void addSticker(int type) {
        if (stickers.size() >= 40) return;
        Sticker s = new Sticker(type);
        if (!stickers.isEmpty()) {
            s.x = 0.43f + ((stickers.size() % 3) * 0.07f);
            s.y = 0.48f + ((stickers.size() % 4) * 0.045f);
        }
        stickers.add(s);
        selected = stickers.size() - 1;
        invalidate();
    }

    public boolean removeSelected() {
        if (selected < 0 || selected >= stickers.size()) return false;
        stickers.remove(selected);
        selected = stickers.isEmpty() ? -1 : stickers.size() - 1;
        invalidate();
        return true;
    }

    private void calculateMediaRect(float width, float height, RectF out) {
        float viewAspect = width / Math.max(1f, height);
        if (viewAspect > mediaAspect) {
            float contentWidth = height * mediaAspect;
            float left = (width - contentWidth) * 0.5f;
            out.set(left, 0, left + contentWidth, height);
        } else {
            float contentHeight = width / mediaAspect;
            float top = (height - contentHeight) * 0.5f;
            out.set(0, top, width, top + contentHeight);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        calculateMediaRect(getWidth(), getHeight(), mediaRect);
        for (int i = 0; i < stickers.size(); i++) {
            Sticker s = stickers.get(i);
            float cx = mediaRect.left + s.x * mediaRect.width();
            float cy = mediaRect.top + s.y * mediaRect.height();
            float diameter = s.size * mediaRect.width();
            drawSticker(canvas, cx, cy, diameter, s.type, s.rotation);
            if (i == selected) {
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.5f));
                paint.setColor(Color.WHITE);
                canvas.drawCircle(cx, cy, diameter * 0.63f, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }

    public void drawStickersOnCanvas(Canvas canvas, int width, int height) {
        for (Sticker s : stickers) {
            float cx = s.x * width;
            float cy = s.y * height;
            float diameter = s.size * width;
            drawSticker(canvas, cx, cy, diameter, s.type, s.rotation);
        }
    }

    public Bitmap renderOverlayBitmap(int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(Math.max(2, width), Math.max(2, height),
                Bitmap.Config.ARGB_8888);
        drawStickersOnCanvas(new Canvas(bitmap), bitmap.getWidth(), bitmap.getHeight());
        return bitmap;
    }

    public static Bitmap makeStickerPreview(int type, int size) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawStickerArt(canvas, size * 0.5f, size * 0.5f, size * 0.78f, type);
        return bitmap;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        calculateMediaRect(getWidth(), getHeight(), mediaRect);
        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            selected = findSticker(event.getX(), event.getY());
            if (selected < 0) {
                invalidate();
                return false;
            }
            startSize = stickers.get(selected).size;
            startRotation = stickers.get(selected).rotation;
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_DOWN && selected >= 0
                && event.getPointerCount() >= 2) {
            startDistance = distance(event.getX(0), event.getY(0),
                    event.getX(1), event.getY(1));
            startAngle = angle(event.getX(0), event.getY(0),
                    event.getX(1), event.getY(1));
            Sticker s = stickers.get(selected);
            startSize = s.size;
            startRotation = s.rotation;
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE && selected >= 0) {
            Sticker s = stickers.get(selected);
            if (event.getPointerCount() >= 2) {
                float distance = distance(event.getX(0), event.getY(0),
                        event.getX(1), event.getY(1));
                if (startDistance > 0f) {
                    s.size = clamp(startSize * distance / startDistance, 0.055f, 0.72f);
                }
                float currentAngle = angle(event.getX(0), event.getY(0),
                        event.getX(1), event.getY(1));
                s.rotation = startRotation + currentAngle - startAngle;
            } else {
                s.x = clamp((event.getX() - mediaRect.left) / Math.max(1f, mediaRect.width()),
                        0.02f, 0.98f);
                s.y = clamp((event.getY() - mediaRect.top) / Math.max(1f, mediaRect.height()),
                        0.02f, 0.98f);
            }
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_UP) {
            if (selected >= 0) {
                Sticker s = stickers.get(selected);
                startSize = s.size;
                startRotation = s.rotation;
                if (event.getPointerCount() > 1) {
                    int remaining = event.getActionIndex() == 0 ? 1 : 0;
                    startX = event.getX(remaining);
                    startY = event.getY(remaining);
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            performClick();
            return true;
        }
        return true;
    }

    private float startX, startY;

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private int findSticker(float x, float y) {
        for (int i = stickers.size() - 1; i >= 0; i--) {
            Sticker s = stickers.get(i);
            float cx = mediaRect.left + s.x * mediaRect.width();
            float cy = mediaRect.top + s.y * mediaRect.height();
            float radius = s.size * mediaRect.width() * 0.82f;
            if (Math.hypot(x - cx, y - cy) <= radius) return i;
        }
        return -1;
    }

    private float distance(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }

    private float angle(float x1, float y1, float x2, float y2) {
        return (float) Math.toDegrees(Math.atan2(y2 - y1, x2 - x1));
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private void drawSticker(Canvas canvas, float cx, float cy, float diameter,
                             int type, float rotation) {
        canvas.save();
        canvas.rotate(rotation, cx, cy);
        drawStickerArt(canvas, cx, cy, diameter, type);
        canvas.restore();
    }

    private static void drawStickerArt(Canvas canvas, float cx, float cy,
                                       float diameter, int type) {
        float r = diameter * 0.5f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);

        if (type == 3) {
            Path drop = new Path();
            drop.moveTo(cx, cy - r * 1.12f);
            drop.cubicTo(cx - r * 1.03f, cy - r * 0.15f,
                    cx - r * 0.92f, cy + r * 0.93f,
                    cx, cy + r);
            drop.cubicTo(cx + r * 0.95f, cy + r * 0.9f,
                    cx + r * 1.0f, cy - r * 0.18f,
                    cx, cy - r * 1.12f);
            drop.close();
            p.setShader(new RadialGradient(cx - r * 0.28f, cy - r * 0.36f,
                    r * 1.75f, new int[]{Color.rgb(115, 224, 255),
                    Color.rgb(12, 118, 226), Color.rgb(2, 31, 111)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawPath(drop, p);
            p.setShader(null);
        } else {
            int outer = Color.rgb(0, 57, 175);
            int mid = Color.rgb(0, 116, 244);
            if (type == 1) {
                outer = Color.rgb(0, 25, 88);
                mid = Color.rgb(12, 76, 182);
            } else if (type == 2) {
                outer = Color.rgb(0, 126, 202);
                mid = Color.rgb(40, 205, 235);
            } else if (type == 4) {
                outer = Color.rgb(0, 75, 178);
                mid = Color.rgb(0, 144, 250);
            } else if (type == 5) {
                outer = Color.rgb(0, 49, 124);
                mid = Color.rgb(9, 137, 223);
            }
            p.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.38f,
                    r * 1.8f, new int[]{Color.rgb(125, 225, 255), mid, outer},
                    null, Shader.TileMode.CLAMP));
            p.setShadowLayer(r * 0.11f, 0, r * 0.09f, 0x66000000);
            canvas.drawCircle(cx, cy, r, p);
            p.clearShadowLayer();
            p.setShader(null);
        }

        if (type == 4) {
            p.setColor(Color.rgb(246, 202, 92));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.055f);
            canvas.drawCircle(cx, cy, r * 0.84f, p);
            p.setStyle(Paint.Style.FILL);
        } else if (type == 5) {
            p.setColor(Color.rgb(242, 207, 135));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.07f);
            canvas.drawCircle(cx, cy, r * 0.86f, p);
            p.setStyle(Paint.Style.FILL);
        }

        p.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, r * 0.70f, p);

        int iris = type == 2 ? Color.rgb(38, 206, 219) : Color.rgb(35, 183, 219);
        p.setShader(new RadialGradient(cx - r * 0.1f, cy - r * 0.12f, r * 0.56f,
                new int[]{Color.rgb(150, 255, 255), iris, Color.rgb(0, 83, 169)},
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * 0.47f, p);
        p.setShader(null);

        p.setColor(Color.rgb(2, 12, 28));
        canvas.drawCircle(cx, cy, r * 0.235f, p);

        p.setColor(0xEFFFFFFF);
        canvas.drawCircle(cx - r * 0.11f, cy - r * 0.13f, r * 0.075f, p);
        p.setColor(0x88FFFFFF);
        RectF shine = new RectF(cx - r * 0.61f, cy - r * 0.76f,
                cx - r * 0.26f, cy - r * 0.57f);
        canvas.drawOval(shine, p);

        if (type == 4) {
            p.setColor(Color.rgb(255, 235, 176));
            canvas.drawCircle(cx + r * 0.75f, cy - r * 0.72f, r * 0.09f, p);
            canvas.drawCircle(cx - r * 0.75f, cy + r * 0.72f, r * 0.07f, p);
        }
    }
}
