package com.verity.codelife;

import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.graphics.Canvas;

public class CodeLifeWallpaperService extends WallpaperService {
    @Override
    public Engine onCreateEngine() {
        return new ArtEngine();
    }

    private final class ArtEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final CodeArtRenderer renderer = new CodeArtRenderer();
        private boolean visible;
        private final Runnable drawTask = new Runnable() {
            @Override
            public void run() {
                drawFrame();
            }
        };

        ArtEngine() {
            setTouchEventsEnabled(true);
            renderer.setMode(getSharedPreferences("CodeLifeSettings", MODE_PRIVATE)
                    .getInt("mode", CodeArtRenderer.MODE_EYE));
        }

        @Override
        public void onVisibilityChanged(boolean isVisible) {
            visible = isVisible;
            if (visible) scheduleDraw();
            else handler.removeCallbacks(drawTask);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            drawFrame();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            handler.removeCallbacks(drawTask);
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN
                    || event.getAction() == MotionEvent.ACTION_MOVE) {
                SurfaceHolder holder = getSurfaceHolder();
                Canvas canvas = null;
                try {
                    canvas = holder.lockCanvas();
                    if (canvas != null) {
                        renderer.setTouch(event.getX() / Math.max(1f, canvas.getWidth()),
                                event.getY() / Math.max(1f, canvas.getHeight()), true);
                    }
                } catch (RuntimeException ignored) {
                } finally {
                    if (canvas != null) {
                        try { holder.unlockCanvasAndPost(canvas); } catch (RuntimeException ignored) { }
                    }
                }
            }
            super.onTouchEvent(event);
        }

        private void scheduleDraw() {
            handler.removeCallbacks(drawTask);
            if (visible) handler.postDelayed(drawTask, 33);
        }

        private void drawFrame() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas != null) {
                    renderer.draw(canvas, canvas.getWidth(), canvas.getHeight(), SystemClock.uptimeMillis());
                }
            } catch (RuntimeException ignored) {
            } finally {
                if (canvas != null) {
                    try { holder.unlockCanvasAndPost(canvas); } catch (RuntimeException ignored) { }
                }
            }
            handler.removeCallbacks(drawTask);
            if (visible) handler.postDelayed(drawTask, 33);
        }

        @Override
        public void onDestroy() {
            visible = false;
            handler.removeCallbacks(drawTask);
            super.onDestroy();
        }
    }
}
