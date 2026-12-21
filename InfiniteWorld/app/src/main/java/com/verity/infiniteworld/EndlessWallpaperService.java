package com.verity.infiniteworld;

import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import android.content.SharedPreferences;

public final class EndlessWallpaperService extends WallpaperService {
    @Override public Engine onCreateEngine() { return new WorldEngine(); }

    private final class WorldEngine extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final Handler handler=new Handler(Looper.getMainLooper());
        private final SharedPreferences prefs=getSharedPreferences("world_settings",MODE_PRIVATE);
        private final Runnable runner=this::drawFrame;
        private WorldRenderer renderer;
        private boolean visible=false, ready=false, destroyed=false;
        private int width,height;
        WorldEngine() {
            renderer=new WorldRenderer(EndlessWallpaperService.this);
            prefs.registerOnSharedPreferenceChangeListener(this);
            setTouchEventsEnabled(false);
            WeatherClient.refreshIfDue(EndlessWallpaperService.this);
        }
        @Override public void onVisibilityChanged(boolean v) {
            visible=v;
            if(v) { WeatherClient.refreshIfDue(EndlessWallpaperService.this); drawFrame(); }
            else handler.removeCallbacks(runner);
        }
        @Override public void onSurfaceChanged(SurfaceHolder h,int f,int w,int he) {
            super.onSurfaceChanged(h,f,w,he); width=w; height=he; ready=true;
            if(visible) drawFrame();
        }
        @Override public void onSurfaceDestroyed(SurfaceHolder h) {
            ready=false; handler.removeCallbacks(runner); super.onSurfaceDestroyed(h);
        }
        @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {
            renderer.reloadSettings(); if(visible) drawFrame();
        }
        private void drawFrame() {
            handler.removeCallbacks(runner);
            if(!visible||!ready||destroyed) return;
            SurfaceHolder holder=getSurfaceHolder();
            Canvas canvas=null;
            try {
                canvas=holder.lockCanvas();
                if(canvas!=null) renderer.draw(canvas,width>0?width:canvas.getWidth(),
                        height>0?height:canvas.getHeight(),System.currentTimeMillis());
            } catch(RuntimeException ignored) {
            } finally {
                if(canvas!=null) try { holder.unlockCanvasAndPost(canvas); } catch(RuntimeException ignored) {}
            }
            if(visible&&!destroyed) handler.postDelayed(runner,renderer.frameDelayMs());
        }
        @Override public void onDestroy() {
            destroyed=true; visible=false; handler.removeCallbacks(runner);
            prefs.unregisterOnSharedPreferenceChangeListener(this); super.onDestroy();
        }
    }
}
