package com.verity.pixelbearflight;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public final class VirtualJoystickView extends View {
    private final BearRenderer renderer;
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float centerX;
    private float centerY;
    private float radius;
    private float knobX;
    private float knobY;
    private int activePointer = -1;

    public VirtualJoystickView(Context context, BearRenderer renderer) {
        super(context);
        this.renderer = renderer;
        basePaint.setColor(0x33263846);
        ringPaint.setColor(0x66425768);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dp(2));
        knobPaint.setColor(0xff83c844);
        knobPaint.setStyle(Paint.Style.FILL);
        highlightPaint.setColor(0x99ffffff);
        highlightPaint.setStyle(Paint.Style.STROKE);
        highlightPaint.setStrokeWidth(dp(2));
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        centerX = w * 0.5f;
        centerY = h * 0.5f;
        radius = Math.min(w, h) * 0.46f;
        knobX = centerX;
        knobY = centerY;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawCircle(centerX, centerY, radius, basePaint);
        canvas.drawCircle(centerX, centerY, radius, ringPaint);
        float knobRadius = radius * 0.34f;
        canvas.drawCircle(knobX, knobY, knobRadius, knobPaint);
        canvas.drawCircle(knobX, knobY, knobRadius, highlightPaint);
        canvas.drawCircle(centerX, centerY, dp(3), highlightPaint);
    }

    private void moveTo(float x, float y) {
        float dx = x - centerX;
        float dy = y - centerY;
        float limit = radius * 0.62f;
        float length = (float) Math.hypot(dx, dy);
        if (length > limit) {
            dx = dx / length * limit;
            dy = dy / length * limit;
        }
        knobX = centerX + dx;
        knobY = centerY + dy;
        renderer.setMovement(dx / limit, -dy / limit);
        invalidate();
    }

    private void release() {
        activePointer = -1;
        knobX = centerX;
        knobY = centerY;
        renderer.setMovement(0f, 0f);
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (activePointer == -1) {
                    activePointer = event.getPointerId(index);
                    moveTo(event.getX(index), event.getY(index));
                    return true;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (activePointer != -1) {
                    int p = event.findPointerIndex(activePointer);
                    if (p >= 0) moveTo(event.getX(p), event.getY(p));
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(index) == activePointer) release();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                release();
                return true;
            default:
                return true;
        }
    }
}
