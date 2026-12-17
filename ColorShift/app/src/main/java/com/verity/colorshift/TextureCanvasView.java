package com.verity.colorshift;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public final class TextureCanvasView extends View {
    private static final int SIZE = 256;
    private final Bitmap textureBitmap;
    private final Canvas textureCanvas;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checker = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float lastX;
    private float lastY;
    private boolean drawing;

    public TextureCanvasView(Context context) {
        super(context);
        textureBitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        textureCanvas = new Canvas(textureBitmap);
        ink.setColor(Color.WHITE);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setStrokeWidth(12f);
        checker.setStyle(Paint.Style.FILL);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(2f);
        border.setColor(0xFF40506F);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setFocusable(true);
    }

    public void setBrushColor(int color) {
        ink.setColor(color);
    }

    public void setBrushSize(float size) {
        ink.setStrokeWidth(Math.max(2f, Math.min(48f, size)));
    }

    public void clearTexture() {
        textureCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
        invalidate();
    }

    public Bitmap exportTexture() {
        return textureBitmap.copy(Bitmap.Config.ARGB_8888, false);
    }

    public void loadTexture(Bitmap bitmap) {
        if (bitmap == null) return;
        textureCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
        RectF target = new RectF(0, 0, SIZE, SIZE);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        textureCanvas.drawBitmap(bitmap, null, target, p);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        int cell = Math.max(10, Math.round(18f * getResources().getDisplayMetrics().density));
        for (int y = 0; y < h; y += cell) {
            for (int x = 0; x < w; x += cell) {
                checker.setColor((((x / cell) + (y / cell)) & 1) == 0 ? 0xFF202B40 : 0xFF293650);
                canvas.drawRect(x, y, Math.min(w, x + cell), Math.min(h, y + cell), checker);
            }
        }
        canvas.drawBitmap(textureBitmap, null, new RectF(0, 0, w, h), bitmapPaint);
        canvas.drawRect(1, 1, w - 1, h - 1, border);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float w = Math.max(1f, getWidth());
        float h = Math.max(1f, getHeight());
        float x = Math.max(0f, Math.min(SIZE, event.getX() * SIZE / w));
        float y = Math.max(0f, Math.min(SIZE, event.getY() * SIZE / h));

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = x;
                lastY = y;
                drawing = true;
                textureCanvas.drawCircle(x, y, ink.getStrokeWidth() / 2f, fillPaint());
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (drawing) {
                    textureCanvas.drawLine(lastX, lastY, x, y, ink);
                    textureCanvas.drawCircle(x, y, ink.getStrokeWidth() / 2f, fillPaint());
                    lastX = x;
                    lastY = y;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                drawing = false;
                performClick();
                return true;
            default:
                return true;
        }
    }

    private Paint fillPaint() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(ink.getColor());
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
