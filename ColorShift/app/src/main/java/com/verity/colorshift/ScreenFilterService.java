package com.verity.colorshift;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;

import java.io.File;
import java.nio.ByteBuffer;

public final class ScreenFilterService extends Service {
    public static final String ACTION_STOP = "com.verity.colorshift.STOP_FILTER";
    public static final String EXTRA_RESULT_CODE = "projection_result_code";
    public static final String EXTRA_RESULT_DATA = "projection_result_data";

    private static final String CHANNEL_ID = "colorshift_live_filter";
    private static final int NOTIFICATION_ID = 541;
    private static final String PREFS = "colorshift_settings";
    private static final long FRAME_INTERVAL_MS = 140L;
    private static final int MAX_CAPTURE_EDGE = 600;

    private final Handler mainHandler = new Handler();
    private WindowManager windowManager;
    private ImageView overlayView;
    private WindowManager.LayoutParams overlayParams;
    private HandlerThread captureThread;
    private Handler captureHandler;
    private ImageReader imageReader;
    private VirtualDisplay virtualDisplay;
    private MediaProjection projection;
    private MediaProjection.Callback projectionCallback;
    private Bitmap textureBitmap;
    private Bitmap displayedBitmap;
    private long lastFrameAt;
    private boolean started;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (started || intent == null) return START_NOT_STICKY;

        try {
            startForegroundNow();
            if (Build.VERSION.SDK_INT >= 33) {
                Intent data = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
                startProjection(intent.getIntExtra(EXTRA_RESULT_CODE, 0), data);
            } else {
                Intent data = (Intent) intent.getParcelableExtra(EXTRA_RESULT_DATA);
                startProjection(intent.getIntExtra(EXTRA_RESULT_CODE, 0), data);
            }
            started = true;
        } catch (Exception e) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void startForegroundNow() {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPending = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stop = new Intent(this, ScreenFilterService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(this, 2, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_menu_gallery)
                .setContentTitle("ColorShift активен")
                .setContentText("Цветовой фильтр работает поверх приложений")
                .setContentIntent(openPending)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_media_pause, "Остановить", stopPending)
                .build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "ColorShift — экранный фильтр", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Показывает состояние цветового фильтра экрана");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private void startProjection(int resultCode, Intent resultData) {
        if (resultData == null || resultCode == 0) throw new IllegalArgumentException("Screen capture was not approved");
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            throw new SecurityException("Overlay permission is missing");
        }

        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        projection = manager.getMediaProjection(resultCode, resultData);
        if (projection == null) throw new IllegalStateException("MediaProjection is unavailable");

        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getRealMetrics(metrics);
        int displayWidth = Math.max(1, metrics.widthPixels);
        int displayHeight = Math.max(1, metrics.heightPixels);
        float scale = Math.min(1f, MAX_CAPTURE_EDGE / (float) Math.max(displayWidth, displayHeight));
        int captureWidth = Math.max(1, Math.round(displayWidth * scale));
        int captureHeight = Math.max(1, Math.round(displayHeight * scale));
        int densityDpi = Math.max(1, metrics.densityDpi);

        showOverlay(displayWidth, displayHeight);
        textureBitmap = loadTexture();

        captureThread = new HandlerThread("ColorShiftCapture");
        captureThread.start();
        captureHandler = new Handler(captureThread.getLooper());

        imageReader = ImageReader.newInstance(captureWidth, captureHeight, PixelFormat.RGBA_8888, 3);
        imageReader.setOnImageAvailableListener(this::onImageAvailable, captureHandler);

        projectionCallback = new MediaProjection.Callback() {
            @Override public void onStop() {
                stopSelf();
            }
        };
        projection.registerCallback(projectionCallback, mainHandler);

        virtualDisplay = projection.createVirtualDisplay(
                "ColorShift-Live",
                captureWidth,
                captureHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(),
                null,
                captureHandler);
        if (virtualDisplay == null) throw new IllegalStateException("Unable to create the capture display");
    }

    private void showOverlay(int width, int height) {
        overlayView = new ImageView(this);
        overlayView.setScaleType(ImageView.ScaleType.FIT_XY);
        overlayView.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        overlayView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        overlayParams = new WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        overlayParams.gravity = Gravity.TOP | Gravity.START;
        // Android 12+ permits pass-through touches for a single app overlay up to 0.8 opacity.
        // Leave a small margin below the platform threshold.
        overlayParams.alpha = 0.78f;
        if (Build.VERSION.SDK_INT >= 28) {
            overlayParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        windowManager.addView(overlayView, overlayParams);
    }

    private Bitmap loadTexture() {
        File file = new File(getFilesDir(), "colorshift_texture.png");
        if (!file.isFile()) return null;
        try {
            return BitmapFactory.decodeFile(file.getAbsolutePath());
        } catch (Exception ignored) {
            return null;
        }
    }

    private void onImageAvailable(ImageReader reader) {
        Image image = null;
        Bitmap raw = null;
        try {
            image = reader.acquireLatestImage();
            if (image == null) return;
            long now = System.currentTimeMillis();
            if (now - lastFrameAt < FRAME_INTERVAL_MS) return;
            lastFrameAt = now;
            raw = imageToBitmap(image);
        } catch (Exception ignored) {
            return;
        } finally {
            if (image != null) image.close();
        }

        if (raw == null) return;
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        float sourceHue = prefs.getFloat("source_hue", 0f);
        float targetHue = prefs.getFloat("target_hue", 220f);
        float tolerance = prefs.getFloat("tolerance", 35f);
        boolean useTexture = prefs.getBoolean("texture_enabled", true);
        float textureStrength = prefs.getFloat("texture_strength", 0.7f);
        Bitmap currentTexture = useTexture ? textureBitmap : null;

        Bitmap transformed = ColorMapEngine.transform(
                raw, sourceHue, targetHue, tolerance, currentTexture, textureStrength);
        raw.recycle();
        if (transformed == null) return;

        mainHandler.post(() -> {
            if (overlayView == null) {
                transformed.recycle();
                return;
            }
            Bitmap previous = displayedBitmap;
            overlayView.setImageBitmap(transformed);
            displayedBitmap = transformed;
            if (previous != null && !previous.isRecycled()) previous.recycle();
        });
    }

    private Bitmap imageToBitmap(Image image) {
        int width = image.getWidth();
        int height = image.getHeight();
        Image.Plane[] planes = image.getPlanes();
        if (planes == null || planes.length == 0) return null;
        Image.Plane plane = planes[0];
        ByteBuffer buffer = plane.getBuffer();
        int pixelStride = plane.getPixelStride();
        int rowStride = plane.getRowStride();
        int rowPadding = Math.max(0, rowStride - pixelStride * width);
        int paddedWidth = width + rowPadding / Math.max(1, pixelStride);

        Bitmap padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888);
        buffer.rewind();
        padded.copyPixelsFromBuffer(buffer);
        if (paddedWidth == width) return padded;

        Bitmap cropped = Bitmap.createBitmap(padded, 0, 0, width, height);
        padded.recycle();
        return cropped;
    }

    @Override public void onDestroy() {
        if (imageReader != null) {
            imageReader.setOnImageAvailableListener(null, null);
        }
        if (virtualDisplay != null) {
            try { virtualDisplay.release(); } catch (Exception ignored) { }
            virtualDisplay = null;
        }
        if (projection != null) {
            if (projectionCallback != null) {
                try { projection.unregisterCallback(projectionCallback); } catch (Exception ignored) { }
                projectionCallback = null;
            }
            try { projection.stop(); } catch (Exception ignored) { }
            projection = null;
        }
        if (imageReader != null) {
            try { imageReader.close(); } catch (Exception ignored) { }
            imageReader = null;
        }
        if (captureThread != null) {
            captureThread.quitSafely();
            captureThread = null;
        }
        if (overlayView != null && windowManager != null) {
            try { windowManager.removeView(overlayView); } catch (Exception ignored) { }
            overlayView = null;
        }
        if (displayedBitmap != null && !displayedBitmap.isRecycled()) {
            displayedBitmap.recycle();
            displayedBitmap = null;
        }
        if (textureBitmap != null && !textureBitmap.isRecycled()) {
            textureBitmap.recycle();
            textureBitmap = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
