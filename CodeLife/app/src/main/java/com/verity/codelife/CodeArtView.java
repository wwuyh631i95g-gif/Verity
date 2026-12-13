package com.verity.codelife;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

public class CodeArtView extends View {
    private final CodeArtRenderer renderer = new CodeArtRenderer();
    private boolean running = true;

    public CodeArtView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setFocusable(true);
    }

    public void setMode(int mode) {
        renderer.setMode(mode);
        invalidate();
    }

    public void pauseAnimation() {
        running = false;
        invalidate();
    }

    public void resumeAnimation() {
        if (!running) {
            running = true;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        renderer.draw(canvas, getWidth(), getHeight(), android.os.SystemClock.uptimeMillis());
        if (running) postInvalidateDelayed(33);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = getWidth() == 0 ? 0.5f : event.getX() / getWidth();
        float y = getHeight() == 0 ? 0.5f : event.getY() / getHeight();
        if (event.getAction() == MotionEvent.ACTION_DOWN
                || event.getAction() == MotionEvent.ACTION_MOVE
                || event.getAction() == MotionEvent.ACTION_UP) {
            renderer.setTouch(x, y, true);
            invalidate();
            return true;
        }
        return true;
    }
}
