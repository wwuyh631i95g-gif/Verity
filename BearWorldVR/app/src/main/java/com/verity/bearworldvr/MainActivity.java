package com.verity.bearworldvr;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.view.WindowManager;

public final class MainActivity extends Activity {
    private WebView gameView;
    private HeadTracker headTracker;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        immersive();

        headTracker = new HeadTracker();
        gameView = new WebView(this);
        gameView.setBackgroundColor(Color.BLACK);
        gameView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        WebSettings settings = gameView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);

        gameView.addJavascriptInterface(headTracker, "BearHead");
        gameView.setWebViewClient(new WebViewClient());

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(gameView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        gameView.loadUrl("file:///android_asset/index.html");
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.onResume();
        if (headTracker != null) headTracker.start();
        immersive();
    }

    @Override
    protected void onPause() {
        if (headTracker != null) headTracker.stop();
        if (gameView != null) gameView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (headTracker != null) headTracker.stop();
        if (gameView != null) {
            gameView.stopLoading();
            gameView.loadUrl("about:blank");
            gameView.destroy();
            gameView = null;
        }
        super.onDestroy();
    }

    private boolean sendGameKey(String key, boolean down) {
        if (gameView == null) return false;
        String js = "window.handleVrInput && window.handleVrInput('" + key + "'," + (down ? "true" : "false") + ");";
        gameView.post(() -> gameView.evaluateJavascript(js, null));
        return true;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        String key = null;

        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_W) key = "forward";
        else if (code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_S) key = "back";
        else if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_A) key = "left";
        else if (code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_D) key = "right";
        else if (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_VOLUME_DOWN) key = "attack";
        else if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_VOLUME_UP) key = "action";
        else if (code == KeyEvent.KEYCODE_SPACE || code == KeyEvent.KEYCODE_BUTTON_X) key = "jump";

        if (key != null) {
            if (down && event.getRepeatCount() > 0) return true;
            return sendGameKey(key, down);
        }
        return super.dispatchKeyEvent(event);
    }

    public final class HeadTracker implements SensorEventListener {
        private final SensorManager sensorManager =
                (SensorManager) getSystemService(SENSOR_SERVICE);
        private final Sensor rotationSensor = sensorManager == null ? null
                : sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        private volatile float yaw;
        private volatile float pitch;
        private volatile float roll;
        private volatile float centerYaw;
        private volatile float centerPitch;
        private volatile boolean centered;
        private volatile boolean available;

        void start() {
            if (sensorManager != null && rotationSensor != null) {
                available = sensorManager.registerListener(this, rotationSensor,
                        SensorManager.SENSOR_DELAY_GAME);
            }
        }

        void stop() {
            if (sensorManager != null) sensorManager.unregisterListener(this);
        }

        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) return;
            float[] matrix = new float[9];
            float[] remapped = new float[9];
            float[] angles = new float[3];
            SensorManager.getRotationMatrixFromVector(matrix, event.values);

            int axisX = SensorManager.AXIS_X;
            int axisY = SensorManager.AXIS_Y;
            int rotation = getWindowManager().getDefaultDisplay().getRotation();
            if (rotation == android.view.Surface.ROTATION_90) {
                axisX = SensorManager.AXIS_Y;
                axisY = SensorManager.AXIS_MINUS_X;
            } else if (rotation == android.view.Surface.ROTATION_180) {
                axisX = SensorManager.AXIS_MINUS_X;
                axisY = SensorManager.AXIS_MINUS_Y;
            } else if (rotation == android.view.Surface.ROTATION_270) {
                axisX = SensorManager.AXIS_MINUS_Y;
                axisY = SensorManager.AXIS_X;
            }
            SensorManager.remapCoordinateSystem(matrix, axisX, axisY, remapped);
            SensorManager.getOrientation(remapped, angles);
            yaw = (float) Math.toDegrees(angles[0]);
            pitch = (float) Math.toDegrees(angles[1]);
            roll = (float) Math.toDegrees(angles[2]);
            if (!centered) {
                centerYaw = yaw;
                centerPitch = pitch;
                centered = true;
            }
        }

        @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

        @JavascriptInterface
        public float yaw() { return wrap(yaw - centerYaw); }

        @JavascriptInterface
        public float pitch() { return pitch - centerPitch; }

        @JavascriptInterface
        public float roll() { return roll; }

        @JavascriptInterface
        public boolean available() { return available; }

        @JavascriptInterface
        public void recenter() {
            centerYaw = yaw;
            centerPitch = pitch;
            centered = true;
        }

        private float wrap(float angle) {
            while (angle > 180f) angle -= 360f;
            while (angle < -180f) angle += 360f;
            return angle;
        }
    }
}
