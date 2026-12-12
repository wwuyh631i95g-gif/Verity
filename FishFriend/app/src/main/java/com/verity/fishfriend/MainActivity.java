package com.verity.fishfriend;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.util.Random;

public final class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 4101;
    private static final int REQUEST_BLUETOOTH = 4102;
    private static final String PREFS = "fishfriend";
    private static final String WEBSITE = "https://wwuyh631i95g-gif.github.io/Verity/";

    private SharedPreferences prefs;
    private AquariumView aquariumView;
    private TextView statusView;
    private BroadcastReceiver receiver;
    private int pendingOfferToken = 0;
    private int pendingOfferSpecies = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(7, 19, 31));
        getWindow().setNavigationBarColor(Color.rgb(7, 19, 31));
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        ensureInitialFish();
        buildScreen();
        registerFishReceiver();
        handleIncomingIntent(getIntent());
    }

    private void ensureInitialFish() {
        SharedPreferences.Editor e = prefs.edit();
        if (!prefs.contains("fish_alive")) e.putBoolean("fish_alive", true);
        if (prefs.getInt("fish_token", 0) == 0) e.putInt("fish_token", new Random().nextInt());
        if (!prefs.contains("fish_species")) e.putInt("fish_species", 0);
        e.apply();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF07131F);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(17), dp(18), dp(17), dp(32));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("VERITY  /  AQUARIUM PROJECT", 10, 0xFF73DBE8, true);
        eyebrow.setLetterSpacing(0.13f);
        root.addView(eyebrow);

        TextView title = text("Fish Friend", 32, Color.WHITE, true);
        title.setPadding(0, dp(5), 0, dp(2));
        root.addView(title);
        root.addView(text("Маленький аквариум, который плавает рядом с тобой даже поверх других приложений.", 14, 0xFFB8CADB, false));

        LinearLayout previewCard = card();
        addText(previewCard, "ТВОЙ АКВАРИУМ", 10, 0xFF85DCE8, true);
        aquariumView = new AquariumView(this);
        LinearLayout.LayoutParams aquariumLp = new LinearLayout.LayoutParams(-1, dp(218));
        aquariumLp.topMargin = dp(10);
        previewCard.addView(aquariumView, aquariumLp);
        addText(previewCard, "Тапни по аквариуму, чтобы покормить рыбок. Голубая и оранжевая рыбки плавают вместе, пузырьки и водоросли двигаются.", 12, 0xFFB5C9DA, false);
        root.addView(previewCard, top(17));

        LinearLayout overlayCard = card();
        addText(overlayCard, "01  /  ПАНЕЛЬ ПОВЕРХ ПРИЛОЖЕНИЙ", 10, 0xFF85DCE8, true);
        addText(overlayCard, "Небольшое стеклянное окошко с рыбками. Его можно перетаскивать по экрану; касание кормит рыбок, крестик скрывает панель. Остальная часть экрана остаётся свободной.", 13, 0xFFB8CADB, false);
        Button show = actionButton("Показать рыбок поверх приложений", 0xFF19AFC0);
        show.setOnClickListener(v -> showOverlay());
        overlayCard.addView(show, top(12));
        Button hide = actionButton("Скрыть плавающую панель", 0xFF253E50);
        hide.setOnClickListener(v -> { stopService(new Intent(this, FishOverlayService.class)); setStatus("Плавающая панель скрыта."); });
        overlayCard.addView(hide, top(8));
        Button feed = actionButton("Покормить рыбок", 0xFF235E61);
        feed.setOnClickListener(v -> {
            int n = prefs.getInt("feed_count", 0) + 1;
            prefs.edit().putInt("feed_count", n).putInt("hunger", 0)
                    .putLong("last_fed", System.currentTimeMillis()).apply();
            aquariumView.feed();
            if (prefs.getBoolean("overlay_active", false) || prefs.getBoolean("nearby_active", false)) sendServiceAction(FishOverlayService.ACTION_FEED);
            setStatus("Ням! Рыбки поели.");
        });
        overlayCard.addView(feed, top(8));
        root.addView(overlayCard, top(12));

        LinearLayout transferCard = card();
        addText(transferCard, "02  /  ПЕРЕПЛЫТЬ НА СОСЕДНИЙ ТЕЛЕФОН", 10, 0xFF85DCE8, true);
        addText(transferCard, "Включи режим «Рядом» на обоих телефонах и поднеси их близко. Принимающий пользователь увидит запрос и подтвердит приём. Исходный телефон уберёт рыбок только после Bluetooth-подтверждения.", 13, 0xFFB8CADB, false);
        Button nearby = actionButton("Включить поиск рядом по Bluetooth", 0xFF168B73);
        nearby.setOnClickListener(v -> requestNearbyPermissions());
        transferCard.addView(nearby, top(12));
        addText(transferCard, "Нужны два телефона с установленным Fish Friend, включённый Bluetooth и выданные разрешения. Показатель сигнала даёт примерную близость, а не точные сантиметры.", 11, 0xFF8DA8BA, false);
        root.addView(transferCard, top(12));

        LinearLayout webCard = card();
        addText(webCard, "03  /  ВЕБ-АКВАРИУМ", 10, 0xFF85DCE8, true);
        addText(webCard, "Для телефона без приложения можно открыть веб-страницу. Рыбки будут плавать в браузере и сохранятся в его локальном хранилище. Это веб-копия; автоматическое удаление у отправителя доступно только при Bluetooth-передаче между приложениями.", 13, 0xFFB8CADB, false);
        Button share = actionButton("Поделиться ссылкой на рыбок", 0xFF315F9F);
        share.setOnClickListener(v -> shareWebAquarium());
        webCard.addView(share, top(12));
        Button openWeb = actionButton("Открыть веб-аквариум", 0xFF253E50);
        openWeb.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(WEBSITE))); }
            catch (Exception e) { setStatus("Не удалось открыть браузер."); }
        });
        webCard.addView(openWeb, top(8));
        root.addView(webCard, top(12));

        LinearLayout ownershipCard = card();
        addText(ownershipCard, "04  /  УПРАВЛЕНИЕ РЫБКАМИ", 10, 0xFF85DCE8, true);
        addText(ownershipCard, "Кнопка ниже удаляет рыбок только из этого установленного приложения. Она не закрывает аквариум на чужом телефоне.", 13, 0xFFB8CADB, false);
        Button release = actionButton("Убрать рыбок из моего телефона", 0xFF74404B);
        release.setOnClickListener(v -> confirmRelease());
        ownershipCard.addView(release, top(12));
        root.addView(ownershipCard, top(12));

        statusView = text("Рыбки готовы к плаванию.", 12, 0xFF8EDFEA, false);
        statusView.setPadding(dp(5), dp(16), dp(5), dp(5));
        root.addView(statusView);

        TextView footer = text("Fish Friend 1.0  •  Android 8–14+  •  Verity", 10, 0xFF648092, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(14), 0, 0);
        root.addView(footer);
    }

    private void registerFishReceiver() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                if (FishOverlayService.ACTION_STATUS.equals(intent.getAction())) {
                    String message = intent.getStringExtra(FishOverlayService.EXTRA_STATUS);
                    if (message != null) setStatus(message);
                } else if (FishOverlayService.ACTION_OFFER_FOUND.equals(intent.getAction())) {
                    int token = intent.getIntExtra(FishOverlayService.EXTRA_TOKEN, 0);
                    int species = intent.getIntExtra(FishOverlayService.EXTRA_SPECIES, 0);
                    int ownToken = prefs.getInt("fish_token", 0);
                    int extraToken = prefs.getInt("extra_token", 0);
                    if (token != 0 && token != pendingOfferToken && token != ownToken && token != extraToken) {
                        pendingOfferToken = token;
                        pendingOfferSpecies = species;
                        showOfferDialog(token, species);
                    }
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(FishOverlayService.ACTION_STATUS);
        filter.addAction(FishOverlayService.ACTION_OFFER_FOUND);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    private void showOfferDialog(int token, int species) {
        if (isFinishing() || isDestroyed()) return;
        new AlertDialog.Builder(this)
                .setTitle("Рядом новая рыбка!")
                .setMessage("Соседний аквариум предлагает тебе забрать голубую и оранжевую рыбок. Принять их сюда?")
                .setPositiveButton("Принять", (dialog, which) -> {
                    Intent i = new Intent(this, FishOverlayService.class);
                    i.setAction(FishOverlayService.ACTION_ACCEPT);
                    i.putExtra(FishOverlayService.EXTRA_TOKEN, token);
                    i.putExtra(FishOverlayService.EXTRA_SPECIES, species);
                    startForegroundServiceCompat(i);
                    pendingOfferToken = 0;
                    setStatus("Рыбки переплывают к тебе. Подтверждение отправителю уже отправляется.");
                })
                .setNegativeButton("Не сейчас", (dialog, which) -> {
                    pendingOfferToken = 0;
                    setStatus("Запрос на передачу отклонён. Рыбки остались у отправителя.");
                })
                .setCancelable(true)
                .show();
    }

    private void showOverlay() {
        if (Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(this)) {
            Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(i, REQUEST_OVERLAY);
            setStatus("Разреши показ поверх других приложений, затем вернись сюда.");
            return;
        }
        Intent i = new Intent(this, FishOverlayService.class);
        i.setAction(FishOverlayService.ACTION_SHOW);
        startForegroundServiceCompat(i);
        setStatus("Плавающий аквариум включён. Перетащи его за панельку.");
    }

    private void requestNearbyPermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            String[] permissions = new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT
            };
            boolean missing = false;
            for (String permission : permissions) {
                if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) missing = true;
            }
            if (missing) {
                requestPermissions(permissions, REQUEST_BLUETOOTH);
                return;
            }
        }
        enableNearby();
    }

    private void enableNearby() {
        Intent i = new Intent(this, FishOverlayService.class);
        i.setAction(FishOverlayService.ACTION_NEARBY);
        startForegroundServiceCompat(i);
        setStatus("Режим «Рядом» включён. Включи его на втором телефоне и поднеси устройства близко.");
    }

    private void confirmRelease() {
        new AlertDialog.Builder(this)
                .setTitle("Убрать рыбок с этого телефона?")
                .setMessage("Рыбки исчезнут только из твоего Fish Friend. Аквариум на другом телефоне это не выключит.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Убрать", (d, w) -> {
                    boolean serviceActive = prefs.getBoolean("overlay_active", false) || prefs.getBoolean("nearby_active", false);
                    prefs.edit().putBoolean("fish_alive", false).putInt("extra_token", 0).apply();
                    if (serviceActive) sendServiceAction(FishOverlayService.ACTION_RELEASE);
                    aquariumView.invalidate();
                    setStatus("Рыбки убраны с этого телефона.");
                })
                .show();
    }

    private void shareWebAquarium() {
        int token = prefs.getBoolean("fish_alive", true) ? prefs.getInt("fish_token", 0) : prefs.getInt("extra_token", 0);
        int species = prefs.getInt("fish_species", 0);
        String payload = token + "|" + species + "|fish-friend";
        String encoded = Base64.encodeToString(payload.getBytes(StandardCharsets.UTF_8),
                Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
        String link = WEBSITE + "?fish=" + Uri.encode(encoded);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Тебе передали рыбок Fish Friend");
        send.putExtra(Intent.EXTRA_TEXT, "Смотри, мои рыбки приплыли к тебе!\n" + link);
        startActivity(Intent.createChooser(send, "Поделиться рыбками"));
        setStatus("Ссылка создана. Получатель откроет рыбок в браузере.");
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        Uri uri = intent.getData();
        if (!"fishfriend".equals(uri.getScheme()) || !"import".equals(uri.getHost())) return;
        int token = safeInt(uri.getQueryParameter("token"), 0);
        int species = safeInt(uri.getQueryParameter("species"), 0);
        if (token != 0) {
            if (prefs.getBoolean("fish_alive", true) && prefs.getInt("fish_token", 0) != token) {
                prefs.edit().putInt("extra_token", token).putInt("fish_species", species).apply();
            } else {
                prefs.edit().putBoolean("fish_alive", true).putInt("fish_token", token)
                        .putInt("fish_species", species).apply();
            }
            if (aquariumView != null) aquariumView.invalidate();
            setStatus("Рыбки открыты по ссылке и добавлены в приложение.");
        }
    }

    private int safeInt(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (Exception e) { return fallback; }
    }

    private void sendServiceAction(String action) {
        Intent i = new Intent(this, FishOverlayService.class);
        i.setAction(action);
        startForegroundServiceCompat(i);
    }

    private void startForegroundServiceCompat(Intent intent) {
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
        else startService(intent);
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF102333);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0xFF1E5664);
        box.setBackground(bg);
        return box;
    }

    private void addText(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView t = text(value, size, color, bold);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(5);
        parent.addView(t, lp);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return t;
    }

    private Button actionButton(String label, int fill) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x557CE5EC);
        b.setBackground(bg);
        return b;
    }

    private LinearLayout.LayoutParams top(int dpValue) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(dpValue);
        return lp;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void setStatus(String message) {
        if (statusView != null) statusView.setText(message);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY) {
            if (Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(this)) {
                showOverlay();
            } else {
                setStatus("Без разрешения поверх окон рыбки не появятся над другими приложениями.");
            }
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BLUETOOTH) {
            boolean granted = grantResults.length > 0;
            for (int result : grantResults) granted &= result == PackageManager.PERMISSION_GRANTED;
            if (granted) enableNearby();
            else setStatus("Для передачи рядом нужно разрешить Bluetooth-поиск, рекламу и подключение.");
        }
    }

    @Override protected void onDestroy() {
        if (receiver != null) {
            try { unregisterReceiver(receiver); } catch (Exception ignored) { }
        }
        super.onDestroy();
    }
}
