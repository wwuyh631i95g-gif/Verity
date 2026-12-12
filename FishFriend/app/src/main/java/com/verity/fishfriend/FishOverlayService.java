package com.verity.fishfriend;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

public final class FishOverlayService extends Service {
    public static final String ACTION_SHOW = "com.verity.fishfriend.SHOW";
    public static final String ACTION_STOP = "com.verity.fishfriend.STOP";
    public static final String ACTION_FEED_MODE = "com.verity.fishfriend.FEED_MODE";
    public static final String ACTION_FEED = "com.verity.fishfriend.FEED";
    public static final String ACTION_TRANSFER = "com.verity.fishfriend.TRANSFER";
    public static final String ACTION_TRANSFER = "com.verity.fishfriend.TRANSFER";
    public static final String ACTION_STATUS = "com.verity.fishfriend.STATUS";
    public static final String EXTRA_STATUS = "status";

    private static final String PREFS = "fishfriend";
    private static final String CHANNEL = "fish_friend_overlay";
    private static final int NOTIFICATION_ID = 73;

    private WindowManager windowManager;
    private WindowManager.LayoutParams fishParams;
    private WindowManager.LayoutParams controlParams;
    private WindowManager.LayoutParams captureParams;

    private FishOverlayView fishView;
    private ControlPillView controlView;
    private FoodTouchView foodTouchView;

    private boolean feedingMode = false;
    private boolean started = false;
    private int density;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        density = Math.round(getResources().getDisplayMetrics().density);
        createNotificationChannel();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_SHOW : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_FEED_MODE.equals(action)) {
            toggleFeedingMode();
            return START_STICKY;
        }
        if (ACTION_FEED.equals(action)) {
            dropFood(getResources().getDisplayMetrics().widthPixels * 0.5f,
                    getResources().getDisplayMetrics().heightPixels * 0.55f);
            return START_STICKY;
        }
        if (ACTION_TRANSFER.equals(action)) {
            startAsForeground();
            if (!started) {
                started = true;
                addFishOverlay();
                addControlPill();
            }
            if (fishView != null) {
                fishView.beginTransferSwim();
                broadcastStatus("Одна рыбка уплывает к другу. Остальные продолжают плавать.");
            } else {
                broadcastStatus("Не удалось запустить анимацию передачи: проверь разрешение поверх окон.");
            }
            return START_STICKY;
        }

        startAsForeground();
        if (ACTION_SHOW.equals(action) || !started) {
            started = true;
            addFishOverlay();
            addControlPill();
        }
        return START_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "Fish Friend", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Плавающие рыбки Fish Friend");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private void startAsForeground() {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 73, open,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle("Fish Friend — рыбки плавают")
                .setContentText("Кнопка «Кормить» находится поверх приложений")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private boolean canDraw() {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
    }

    private void addFishOverlay() {
        if (fishView != null || !canDraw()) {
            if (!canDraw()) broadcastStatus("Разреши показ поверх других приложений в настройках Android.");
            return;
        }
        fishView = new FishOverlayView(this);
        fishParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        fishParams.gravity = Gravity.TOP | Gravity.START;

        // Android 12+ permits pass-through for a single SAW overlay at or below
        // the system's maximum obscuring opacity (normally 0.8).
        fishParams.alpha = 0.78f;
        try {
            windowManager.addView(fishView, fishParams);
            prefs().edit().putBoolean("overlay_active", true).apply();
        } catch (Exception e) {
            fishView = null;
            broadcastStatus("Не удалось показать рыбок. Проверь разрешение поверх окон.");
        }
    }

    private void addControlPill() {
        if (controlView != null || !canDraw()) return;
        controlView = new ControlPillView();
        controlParams = new WindowManager.LayoutParams(
                dp(158), dp(48),
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        controlParams.gravity = Gravity.BOTTOM | Gravity.END;
        controlParams.x = dp(15);
        controlParams.y = dp(30);
        addViewSafe(controlView, controlParams);
        bringControlsToFront();
    }

    private void addFoodTouchWindow() {
        if (foodTouchView != null || !canDraw()) return;
        foodTouchView = new FoodTouchView();
        captureParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        captureParams.gravity = Gravity.TOP | Gravity.START;
        try {
            windowManager.addView(foodTouchView, captureParams);
        } catch (Exception e) {
            foodTouchView = null;
            feedingMode = false;
            broadcastStatus("Не удалось включить режим кормления.");
        }
    }

    private void removeFoodTouchWindow() {
        removeViewSafe(foodTouchView);
        foodTouchView = null;
    }

    private void toggleFeedingMode() {
        feedingMode = !feedingMode;
        if (feedingMode) {
            addFoodTouchWindow();
            broadcastStatus("Режим кормления включён: нажимай в любом месте, чтобы бросить корм.");
        } else {
            removeFoodTouchWindow();
            broadcastStatus("Режим кормления выключен: касания снова проходят в приложения.");
        }
        if (controlView != null) controlView.invalidate();
        bringControlsToFront();
    }

    private void bringControlsToFront() {
        if (controlView != null && controlParams != null) {
            removeViewSafe(controlView);
            addViewSafe(controlView, controlParams);
        }
    }

    private void dropFood(float x, float y) {
        int count = prefs().getInt("feed_count", 0) + 1;
        prefs().edit().putInt("feed_count", count)
                .putInt("hunger", 0).putLong("last_fed", System.currentTimeMillis()).apply();
        if (fishView != null) fishView.dropFood(x, y);
    }

    private void addViewSafe(View view, WindowManager.LayoutParams params) {
        if (view == null) return;
        try {
            windowManager.addView(view, params);
        } catch (Exception ignored) { }
    }

    private void removeViewSafe(View view) {
        if (view != null) {
            try { windowManager.removeView(view); } catch (Exception ignored) { }
        }
    }

    private void broadcastStatus(String message) {
        Intent status = new Intent(ACTION_STATUS);
        status.setPackage(getPackageName());
        status.putExtra(EXTRA_STATUS, message);
        sendBroadcast(status);
    }

    @Override public void onDestroy() {
        feedingMode = false;
        removeFoodTouchWindow();
        removeViewSafe(controlView);
        controlView = null;
        removeViewSafe(fishView);
        fishView = null;
        prefs().edit().putBoolean("overlay_active", false).apply();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    private final class ControlPillView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean pressed = false;
        ControlPillView() { super(FishOverlayService.this); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(feedingMode ? 0xF0B66A2D : 0xF0148090);
            p.setShadowLayer(dp(9), 0, dp(3), 0x99000000);
            canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), h / 2f, h / 2f, p);
            p.clearShadowLayer();
            p.setColor(0xFFBDFBFF);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), h / 2f, h / 2f, p);
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(dp(14));
            p.setColor(0xFFFFFFFF);
            canvas.drawText(feedingMode ? "Не кормить" : "Кормить", w * 0.43f, h * 0.62f, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(dp(16));
            p.setColor(0xFFE7FBFF);
            canvas.drawText("×", w - dp(21), h * 0.62f, p);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                if (event.getX() > getWidth() - dp(42)) {
                    stopSelf();
                } else {
                    toggleFeedingMode();
                }
                performClick();
                return true;
            }
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }
    }

    private final class FoodTouchView extends View {
        private long lastMoveFeed = 0L;
        FoodTouchView() {
            super(FishOverlayService.this);
            setBackgroundColor(android.graphics.Color.TRANSPARENT);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                dropFood(event.getX(), event.getY());
                performClick();
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                long now = System.currentTimeMillis();
                if (now - lastMoveFeed > 150L) {
                    lastMoveFeed = now;
                    dropFood(event.getX(), event.getY());
                }
                return true;
            }
            return event.getAction() == MotionEvent.ACTION_UP
                    || event.getAction() == MotionEvent.ACTION_CANCEL;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
