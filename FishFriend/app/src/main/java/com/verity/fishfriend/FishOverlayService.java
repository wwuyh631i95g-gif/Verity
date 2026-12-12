package com.verity.fishfriend;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelUuid;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class FishOverlayService extends Service {
    public static final String ACTION_SHOW = "com.verity.fishfriend.SHOW";
    public static final String ACTION_NEARBY = "com.verity.fishfriend.NEARBY";
    public static final String ACTION_ACCEPT = "com.verity.fishfriend.ACCEPT";
    public static final String ACTION_RELEASE = "com.verity.fishfriend.RELEASE";
    public static final String ACTION_FEED = "com.verity.fishfriend.FEED";
    public static final String ACTION_STOP = "com.verity.fishfriend.STOP";
    public static final String ACTION_OFFER_FOUND = "com.verity.fishfriend.OFFER_FOUND";
    public static final String ACTION_STATUS = "com.verity.fishfriend.STATUS";
    public static final String EXTRA_TOKEN = "token";
    public static final String EXTRA_SPECIES = "species";
    public static final String EXTRA_STATUS = "status";

    private static final String PREFS = "fishfriend";
    private static final String CHANNEL = "fish_friend_overlay";
    private static final int NOTIFICATION_ID = 73;
    private static final ParcelUuid SERVICE_UUID = new ParcelUuid(
            UUID.fromString("0000fdfa-0000-1000-8000-00805f9b34fb"));

    private WindowManager windowManager;
    private MiniTankView tankView;
    private WindowManager.LayoutParams tankParams;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner scanner;
    private BluetoothLeAdvertiser advertiser;
    private ScanCallback scanCallback;
    private AdvertiseCallback advertiseCallback;
    private boolean nearbyEnabled = false;
    private boolean ackMode = false;
    private int ackToken = 0;
    private long ackExpiresAt = 0L;
    private int lastOfferToken = 0;
    private int offerHits = 0;
    private long lastOfferAt = 0L;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_SHOW : intent.getAction();
        boolean nearby = ACTION_NEARBY.equals(action) || nearbyEnabled;
        startAsForeground(nearby);

        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_RELEASE.equals(action)) {
            getPrefs().edit().putBoolean("fish_alive", false).putInt("extra_token", 0).apply();
            ackMode = false;
            stopAdvertising();
            refreshTank();
            broadcastStatus("Рыбки отпущены из этого аквариума.");
            return START_STICKY;
        }
        if (ACTION_FEED.equals(action)) {
            feedFish();
            return START_STICKY;
        }
        if (ACTION_ACCEPT.equals(action) && intent != null) {
            acceptFish(intent.getIntExtra(EXTRA_TOKEN, 0), intent.getIntExtra(EXTRA_SPECIES, 0));
        }
        if (ACTION_NEARBY.equals(action)) {
            nearbyEnabled = true;
            getPrefs().edit().putBoolean("nearby_active", true).apply();
            startAsForeground(true);
            startNearbyTransfer();
        }

        if (ACTION_SHOW.equals(action) || ACTION_NEARBY.equals(action) || ACTION_ACCEPT.equals(action)) {
            addTankOverlay();
        }
        return START_STICKY;
    }

    private android.content.SharedPreferences getPrefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "Fish Friend", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Плавающий аквариум и передача рыбок рядом");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private void startAsForeground(boolean nearby) {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 73, open,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle("Fish Friend — аквариум жив")
                .setContentText(nearby ? "Поиск соседнего аквариума через Bluetooth" : "Рыбки плавают поверх приложений")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            int types = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
            if (nearby) types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
            startForeground(NOTIFICATION_ID, notification, types);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void addTankOverlay() {
        if (tankView != null || Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                broadcastStatus("Разреши Fish Friend показывать окно поверх приложений.");
            }
            return;
        }
        getPrefs().edit().putBoolean("overlay_active", true).apply();
        tankView = new MiniTankView(this);
        tankParams = new WindowManager.LayoutParams(
                dp(202), dp(128),
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        tankParams.gravity = Gravity.TOP | Gravity.START;
        tankParams.x = dp(14);
        tankParams.y = dp(145);
        try {
            windowManager.addView(tankView, tankParams);
        } catch (Exception e) {
            tankView = null;
            broadcastStatus("Не удалось открыть плавающий аквариум. Проверь разрешение поверх окон.");
        }
    }

    private void removeTankOverlay() {
        if (tankView != null) {
            try { windowManager.removeView(tankView); } catch (Exception ignored) { }
            tankView = null;
            getPrefs().edit().putBoolean("overlay_active", false).apply();
        }
    }

    private void refreshTank() {
        if (tankView != null) tankView.invalidate();
    }

    private void feedFish() {
        int count = getPrefs().getInt("feed_count", 0) + 1;
        getPrefs().edit()
                .putInt("feed_count", count)
                .putInt("hunger", 0)
                .putLong("last_fed", System.currentTimeMillis())
                .apply();
        if (tankView != null) tankView.setHappy();
        broadcastStatus("Ням! Рыбки поели.");
    }

    private void acceptFish(int token, int species) {
        if (token == 0) return;
        boolean alreadyHasFish = getPrefs().getBoolean("fish_alive", true);
        int ownToken = getPrefs().getInt("fish_token", 0);
        android.content.SharedPreferences.Editor edit = getPrefs().edit();
        if (alreadyHasFish && ownToken != token) {
            edit.putInt("extra_token", token);
        } else {
            edit.putBoolean("fish_alive", true).putInt("fish_token", token)
                    .putInt("fish_species", Math.max(0, species));
        }
        edit.putInt("hunger", 8).putLong("last_received", System.currentTimeMillis()).apply();

        ackToken = token;
        ackMode = true;
        ackExpiresAt = System.currentTimeMillis() + 26000L;
        startAdvertising();
        scheduleAckEnd();
        refreshTank();
        broadcastStatus("Рыбки переплывают в новый аквариум. Отправитель уберёт их после подтверждения.");
        addTankOverlay();
    }

    private void scheduleAckEnd() {
        handler.postDelayed(() -> {
            if (!ackMode) return;
            if (System.currentTimeMillis() >= ackExpiresAt) {
                ackMode = false;
                startAdvertising();
            } else {
                startAdvertising();
                scheduleAckEnd();
            }
        }, 4000L);
    }

    private void startNearbyTransfer() {
        if (Build.VERSION.SDK_INT >= 31 && !hasBluetoothPermissions()) {
            broadcastStatus("Для передачи нужны разрешения Bluetooth: поиск, подключение и отправка.");
            return;
        }
        try {
            BluetoothManager manager = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
            bluetoothAdapter = manager == null ? null : manager.getAdapter();
            if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
                broadcastStatus("Включи Bluetooth, чтобы рыбки могли переплывать на соседний телефон.");
                return;
            }
            scanner = bluetoothAdapter.getBluetoothLeScanner();
            advertiser = bluetoothAdapter.getBluetoothLeAdvertiser();
            if (scanner == null || advertiser == null) {
                broadcastStatus("На этом устройстве Bluetooth LE не поддерживает передачу.");
                return;
            }
            nearbyEnabled = true;
            getPrefs().edit().putBoolean("nearby_active", true).apply();
            startScanning();
            startAdvertising();
            broadcastStatus("Поиск соседнего аквариума включён. Поднеси телефоны близко друг к другу.");
        } catch (SecurityException e) {
            broadcastStatus("Android не разрешил Bluetooth. Проверь разрешения приложения.");
        } catch (Exception e) {
            broadcastStatus("Bluetooth не удалось запустить: " + e.getMessage());
        }
    }

    private boolean hasBluetoothPermissions() {
        if (Build.VERSION.SDK_INT < 31) return true;
        return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private void startScanning() {
        if (scanner == null || scanCallback != null) return;
        List<ScanFilter> filters = new ArrayList<>();
        filters.add(new ScanFilter.Builder().setServiceUuid(SERVICE_UUID).build());
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
                .build();

        scanCallback = new ScanCallback() {
            @Override public void onScanResult(int callbackType, ScanResult result) {
                handleScanResult(result);
            }
            @Override public void onBatchScanResults(List<ScanResult> results) {
                for (ScanResult result : results) handleScanResult(result);
            }
            @Override public void onScanFailed(int errorCode) {
                broadcastStatus("Bluetooth-поиск остановился (код " + errorCode + ").");
            }
        };
        try {
            scanner.startScan(filters, settings, scanCallback);
        } catch (SecurityException e) {
            scanCallback = null;
            broadcastStatus("Нет разрешения на поиск Bluetooth-устройств.");
        }
    }

    private void handleScanResult(ScanResult result) {
        if (result == null || result.getRssi() < -72) return;
        ScanRecord record = result.getScanRecord();
        if (record == null) return;
        byte[] packet = record.getServiceData(SERVICE_UUID);
        if (packet == null || packet.length < 5) return;

        int mode = packet[0] & 0xFF;
        int token = ByteBuffer.wrap(packet, 1, 4).getInt();
        if (token == 0) return;

        if (mode == 2) {
            boolean removed = false;
            boolean mine = getPrefs().getBoolean("fish_alive", true);
            int myToken = getPrefs().getInt("fish_token", 0);
            int extraToken = getPrefs().getInt("extra_token", 0);
            android.content.SharedPreferences.Editor edit = getPrefs().edit();
            if (mine && myToken == token) {
                edit.putBoolean("fish_alive", false);
                removed = true;
            } else if (extraToken != 0 && extraToken == token) {
                edit.putInt("extra_token", 0);
                removed = true;
            }
            if (removed) {
                edit.apply();
                ackMode = false;
                stopAdvertising();
                refreshTank();
                broadcastStatus("Передача завершена: соседний телефон подтвердил приём рыбок.");
            }
            return;
        }

        if (mode != 1) return;
        int localToken = getPrefs().getInt("fish_token", 0);
        int extraToken = getPrefs().getInt("extra_token", 0);
        if ((getPrefs().getBoolean("fish_alive", true) && localToken == token) || extraToken == token) return;
        long now = System.currentTimeMillis();
        if (lastOfferToken != token || now - lastOfferAt > 3200L) {
            lastOfferToken = token;
            offerHits = 0;
        }
        offerHits++;
        lastOfferAt = now;
        if (offerHits >= 3) {
            offerHits = 0;
            int species = packet.length > 5 ? packet[5] & 0xFF : 0;
            Intent offer = new Intent(ACTION_OFFER_FOUND);
            offer.setPackage(getPackageName());
            offer.putExtra(EXTRA_TOKEN, token);
            offer.putExtra(EXTRA_SPECIES, species);
            sendBroadcast(offer);
        }
    }

    private void startAdvertising() {
        if (advertiser == null) return;
        if (Build.VERSION.SDK_INT >= 31 && !hasBluetoothPermissions()) return;

        byte[] packet = null;
        if (ackMode && System.currentTimeMillis() < ackExpiresAt) {
            packet = ByteBuffer.allocate(5).put((byte) 2)
                    .putInt(ackToken).array();
        } else {
            int token = getPrefs().getBoolean("fish_alive", true)
                    ? getPrefs().getInt("fish_token", 0)
                    : getPrefs().getInt("extra_token", 0);
            if (token != 0) {
                packet = ByteBuffer.allocate(7).put((byte) 1).putInt(token)
                        .put((byte) getPrefs().getInt("fish_species", 0))
                        .put((byte) 0).array();
            }
        }
        if (packet == null) {
            stopAdvertising();
            return;
        }

        try {
            if (advertiseCallback != null) {
                try { advertiser.stopAdvertising(advertiseCallback); } catch (Exception ignored) { }
                advertiseCallback = null;
            }
            AdvertiseSettings settings = new AdvertiseSettings.Builder()
                    .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                    .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                    .setConnectable(false)
                    .build();
            AdvertiseData data = new AdvertiseData.Builder()
                    .addServiceUuid(SERVICE_UUID)
                    .addServiceData(SERVICE_UUID, packet)
                    .setIncludeDeviceName(false)
                    .build();
            advertiseCallback = new AdvertiseCallback() {
                @Override public void onStartSuccess(AdvertiseSettings settingsInEffect) { }
                @Override public void onStartFailure(int errorCode) {
                    broadcastStatus("Не удалось передать сигнал Bluetooth (код " + errorCode + ").");
                }
            };
            advertiser.startAdvertising(settings, data, advertiseCallback);
        } catch (SecurityException e) {
            advertiseCallback = null;
            broadcastStatus("Нет разрешения на отправку Bluetooth-сигнала.");
        } catch (Exception e) {
            advertiseCallback = null;
        }
    }

    private void stopAdvertising() {
        if (advertiser != null && advertiseCallback != null) {
            try { advertiser.stopAdvertising(advertiseCallback); } catch (Exception ignored) { }
        }
        advertiseCallback = null;
    }

    private void stopScanning() {
        if (scanner != null && scanCallback != null) {
            try { scanner.stopScan(scanCallback); } catch (Exception ignored) { }
        }
        scanCallback = null;
    }

    private void broadcastStatus(String message) {
        Intent status = new Intent(ACTION_STATUS);
        status.setPackage(getPackageName());
        status.putExtra(EXTRA_STATUS, message);
        sendBroadcast(status);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        removeTankOverlay();
        stopScanning();
        stopAdvertising();
        nearbyEnabled = false;
        getPrefs().edit().putBoolean("nearby_active", false).putBoolean("overlay_active", false).apply();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    private final class MiniTankView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long started = System.currentTimeMillis();
        private float downX, downY;
        private int startX, startY;
        private boolean moved;
        private boolean closePressed;
        private long happyUntil = 0L;

        MiniTankView(android.content.Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        void setHappy() {
            happyUntil = System.currentTimeMillis() + 3800L;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            long time = System.currentTimeMillis() - started;
            FishArt.drawTankBackground(canvas, p, w, h, time, true);
            FishArt.drawBubbles(canvas, p, w, h, time, true);

            if (getPrefs().getBoolean("fish_alive", true)) {
                int mood = System.currentTimeMillis() < happyUntil ? 2 : (int) ((time / 9000L) % 7L);
                float y = h * 0.53f + (float) Math.sin(time * 0.0024) * 4f;
                int extra = getPrefs().getInt("extra_token", 0);
                float pairScale = extra == 0 ? 1f : 0.74f;
                FishArt.drawFish(canvas, p, w * (extra == 0 ? 0.46f : 0.34f), y - (extra == 0 ? 0 : 7f), 0.58f * pairScale, 0xFF25DDF1, mood, time * 0.0016f, false);
                FishArt.drawFish(canvas, p, w * (extra == 0 ? 0.72f : 0.49f), y + 19f, 0.43f * pairScale, 0xFFFF914B, (mood + 2) % 7, time * 0.0019f, true);
                if (extra != 0) {
                    FishArt.drawFish(canvas, p, w * 0.73f, y - 2f, 0.34f, 0xFF25DDF1, (mood + 2) % 7, time * 0.0012f, true);
                    FishArt.drawFish(canvas, p, w * 0.88f, y + 23f, 0.25f, 0xFFFF914B, mood, time * 0.0018f, false);
                }
            } else {
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(10f);
                p.setColor(0xFFD8F7FA);
                canvas.drawText("Аквариум пуст", w * 0.5f, h * 0.58f, p);
            }

            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(8f);
            p.setFakeBoldText(true);
            p.setColor(0xFFB7F7FF);
            canvas.drawText("FISH FRIEND", 11, 14, p);
            p.setFakeBoldText(false);

            p.setColor(0xAA092533);
            canvas.drawCircle(w - 14, 14, 9, p);
            p.setColor(0xFFE7FBFF);
            p.setStrokeWidth(1.7f);
            p.setStyle(Paint.Style.STROKE);
            canvas.drawLine(w - 17, 11, w - 11, 17, p);
            canvas.drawLine(w - 11, 11, w - 17, 17, p);
            p.setStyle(Paint.Style.FILL);
            postInvalidateDelayed(36L);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX();
                    downY = event.getRawY();
                    startX = tankParams == null ? dp(14) : tankParams.x;
                    startY = tankParams == null ? dp(145) : tankParams.y;
                    moved = false;
                    closePressed = x > getWidth() - dp(34) && y < dp(32);
                    return true;

                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downX;
                    float dy = event.getRawY() - downY;
                    if (Math.abs(dx) + Math.abs(dy) > dp(7)) moved = true;
                    if (moved && !closePressed && tankParams != null) {
                        tankParams.x = Math.max(0, startX + (int) dx);
                        tankParams.y = Math.max(0, startY + (int) dy);
                        try { windowManager.updateViewLayout(this, tankParams); } catch (Exception ignored) { }
                    }
                    return true;

                case MotionEvent.ACTION_UP:
                    if (closePressed && !moved) {
                        removeTankOverlay();
                        return true;
                    }
                    if (!moved && getPrefs().getBoolean("fish_alive", true)) {
                        feedFish();
                        setHappy();
                        performClick();
                    }
                    return true;
            }
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
