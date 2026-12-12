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

public final class FishOverlayService extends Service implements LanFishTransfer.Listener {
    public static final String ACTION_SHOW = "com.verity.fishfriend.SHOW";
    public static final String ACTION_STOP = "com.verity.fishfriend.STOP";
    public static final String ACTION_FEED_MODE = "com.verity.fishfriend.FEED_MODE";
    public static final String ACTION_FEED = "com.verity.fishfriend.FEED";
    public static final String ACTION_STATUS = "com.verity.fishfriend.STATUS";
    public static final String EXTRA_STATUS = "status";

    private static final String PREFS = "fishfriend";
    private static final String CHANNEL = "fish_friend_overlay";
    private static final int NOTIFICATION_ID = 73;

    private WindowManager windowManager;
    private WindowManager.LayoutParams fishParams;
    private WindowManager.LayoutParams controlParams;
    private WindowManager.LayoutParams captureParams;
    private WindowManager.LayoutParams offerParams;

    private FishOverlayView fishView;
    private ControlPillView controlView;
    private FoodTouchView foodTouchView;
    private OfferPillView offerView;

    private LanFishTransfer lanTransfer;
    private LanFishTransfer.Offer pendingOffer;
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

        startAsForeground();
        if (ACTION_SHOW.equals(action) || !started) {
            started = true;
            addFishOverlay();
            addControlPill();
            startLanDiscovery();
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

    private void addOfferPill() {
        if (offerView != null || pendingOffer == null || !canDraw()) return;
        offerView = new OfferPillView();
        offerParams = new WindowManager.LayoutParams(
                dp(164), dp(48),
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        offerParams.gravity = Gravity.BOTTOM | Gravity.START;
        offerParams.x = dp(15);
        offerParams.y = dp(30);
        addViewSafe(offerView, offerParams);
        bringControlsToFront();
    }

    private void removeOfferPill() {
        removeViewSafe(offerView);
        offerView = null;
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
        if (offerView != null && offerParams != null) {
            removeViewSafe(offerView);
            addViewSafe(offerView, offerParams);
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

    private void startLanDiscovery() {
        if (lanTransfer != null) return;
        lanTransfer = new LanFishTransfer(this, this);
        lanTransfer.start();
    }

    @Override public int getOwnedFishToken() {
        if (prefs().getBoolean("fish_alive", true)) return prefs().getInt("fish_token", 0);
        return prefs().getInt("extra_token", 0);
    }

    @Override public int getFishSpecies() {
        return prefs().getInt("fish_species", 0);
    }

    @Override public void onOffer(LanFishTransfer.Offer offer) {
        if (offer == null) return;
        int primary = prefs().getInt("fish_token", 0);
        int extra = prefs().getInt("extra_token", 0);
        if (offer.token == primary || offer.token == extra || offer.token == 0) return;
        if (pendingOffer != null && pendingOffer.token == offer.token) return;
        pendingOffer = offer;
        addOfferPill();
        broadcastStatus("В этой Wi-Fi-сети найдены рыбки соседа. Нажми «Забрать» на экране, чтобы принять.");
    }

    @Override public void onFishSent(int token) {
        SharedPreferences.Editor edit = prefs().edit();
        if (prefs().getBoolean("fish_alive", true) && prefs().getInt("fish_token", 0) == token) {
            edit.putBoolean("fish_alive", false);
        } else if (prefs().getInt("extra_token", 0) == token) {
            edit.putInt("extra_token", 0);
        }
        edit.apply();
        if (fishView != null) fishView.invalidate();
        broadcastStatus("Рыбки переплыли на соседний телефон по Wi-Fi.");
    }

    @Override public void onStatus(String message) {
        broadcastStatus(message);
    }

    private void acceptPendingOffer() {
        if (pendingOffer == null || lanTransfer == null) return;
        LanFishTransfer.Offer offer = pendingOffer;
        if (offerView != null) offerView.setBusy(true);
        lanTransfer.accept(offer, success -> {
            if (success) {
                if (prefs().getBoolean("fish_alive", true)) {
                    prefs().edit().putInt("extra_token", offer.token)
                            .putInt("fish_species", offer.species).apply();
                } else {
                    prefs().edit().putBoolean("fish_alive", true)
                            .putInt("fish_token", offer.token)
                            .putInt("fish_species", offer.species).apply();
                }
                pendingOffer = null;
                removeOfferPill();
                if (fishView != null) fishView.addTransferredFish();
                broadcastStatus("Новые рыбки приплыли в твой аквариум!");
            } else {
                if (offerView != null) offerView.setBusy(false);
                broadcastStatus("Передача не завершилась. Телефоны должны быть в одной Wi-Fi-сети.");
            }
        });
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
        removeOfferPill();
        removeViewSafe(controlView);
        controlView = null;
        removeViewSafe(fishView);
        fishView = null;
        prefs().edit().putBoolean("overlay_active", false).apply();
        if (lanTransfer != null) {
            lanTransfer.stop();
            lanTransfer = null;
        }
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

    private final class OfferPillView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean busy = false;
        OfferPillView() { super(FishOverlayService.this); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
        void setBusy(boolean value) { busy = value; invalidate(); }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xF0237D63);
            p.setShadowLayer(dp(9), 0, dp(3), 0x99000000);
            canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), h / 2f, h / 2f, p);
            p.clearShadowLayer();
            p.setColor(0xFFBDFBE1);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), h / 2f, h / 2f, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            p.setTextSize(dp(13));
            p.setColor(Color.WHITE);
            canvas.drawText(busy ? "Переплывают…" : "Забрать рыбок", w / 2f, h * 0.62f, p);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP && !busy) {
                acceptPendingOffer();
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
