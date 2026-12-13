package app.verity.snowfall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Toast;

public final class SnowOverlayService extends Service {
    public static final String ACTION_STOP = "app.verity.snowfall.STOP";
    public static final String ACTION_REFRESH = "app.verity.snowfall.REFRESH";
    public static final String ACTION_CLEAR = "app.verity.snowfall.CLEAR";
    private static final String CHANNEL_ID = "snowfall_overlay";
    private static final int NOTIFICATION_ID = 7314;

    private WindowManager windowManager;
    private SnowOverlayView overlayView;
    private boolean attached;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                    .edit().putBoolean("enabled", false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_CLEAR.equals(action)) {
            if (overlayView != null) overlayView.clearCaps();
            else getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
                    .edit().putString("caps_state", "[]").apply();
            return START_STICKY;
        }
        if (ACTION_REFRESH.equals(action)) {
            if (overlayView != null) overlayView.refreshSettings();
        }
        attachOverlayIfAllowed();
        return START_STICKY;
    }

    private void attachOverlayIfAllowed() {
        if (attached || windowManager == null) return;
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Разреши показ поверх других приложений", Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }

        overlayView = new SnowOverlayView(this);
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.setTitle("Snowfall visual layer");
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try {
            windowManager.addView(overlayView, params);
            attached = true;
        } catch (Throwable error) {
            overlayView = null;
            Toast.makeText(this, "Не удалось показать снежный слой", Toast.LENGTH_LONG).show();
            stopSelf();
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Снегопад поверх экрана",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Показывает анимированный снег поверх приложений");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPending = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stop = new Intent(this, SnowOverlayService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(this, 2, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle("Снегопад включён")
                .setContentText("Снег лежит на значках и падает поверх экрана")
                .setContentIntent(openPending)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(android.R.drawable.ic_media_pause, "Выключить", stopPending);
        return builder.build();
    }

    @Override
    public void onDestroy() {
        if (overlayView != null) {
            try { overlayView.saveCaps(); } catch (Throwable ignored) { }
        }
        if (attached && windowManager != null && overlayView != null) {
            try { windowManager.removeView(overlayView); } catch (Throwable ignored) { }
        }
        attached = false;
        overlayView = null;
        stopForeground(true);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
