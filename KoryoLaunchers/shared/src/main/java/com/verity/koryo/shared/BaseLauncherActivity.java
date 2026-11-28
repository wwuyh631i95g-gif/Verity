package com.verity.koryo.shared;

import android.app.Activity;
import android.app.Dialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public abstract class BaseLauncherActivity extends Activity {
    private static final String PREFS = "koryo_launcher_prefs";
    private static final String KEY_KOREAN = "korean";
    private static final int COLUMNS = 4;
    private static final int REQUEST_IMAGES = 501;
    private static final int REQUEST_DELETE = 502;

    private final ArrayList<LauncherActivityInfo> installedApps = new ArrayList<>();
    private LinearLayout appGrid;
    private EditText searchBox;
    private TextView clockText, dateText, batteryText;
    private boolean korean;
    private int wallpaperMode = 0;
    private boolean initialized = false;
    private boolean pendingGalleryOpen = false;
    private Dialog quickDialog;
    private int nextSlot = 0;
    private LinearLayout currentRow;

    protected abstract boolean isClassic();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        korean = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_KOREAN, false);
        getWindow().setStatusBarColor(isClassic() ? 0xFF07152B : 0xFF003B62);
        getWindow().setNavigationBarColor(isClassic() ? 0xFF061226 : 0xFF002E50);
        loadApps();
        buildLauncher();
        initialized = true;
        updateClock();
    }

    @Override protected void onResume() {
        super.onResume();
        if (initialized && appGrid != null) {
            loadApps();
            renderApps(searchBox == null ? "" : searchBox.getText().toString());
        }
    }

    @Override public void onBackPressed() {
        if (quickDialog != null && quickDialog.isShowing()) {
            quickDialog.dismiss();
            return;
        }
        buildLauncher();
    }

    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return t;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView pill(String value, float size) {
        TextView t = text(value, size, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(0x553F72A4, 13));
        return t;
    }

    private void buildLauncher() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new WallpaperView(), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(8), dp(16), dp(8));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text(isClassic() ? "KORYO  ·  701" : "KORYO  ·  BLUE", 15, Color.WHITE, true),
                new LinearLayout.LayoutParams(0, dp(36), 1));

        TextView language = pill(korean ? "한" : "РУ", 12);
        top.addView(language, new LinearLayout.LayoutParams(dp(42), dp(34)));
        language.setOnClickListener(v -> {
            korean = !korean;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_KOREAN, korean).apply();
            buildLauncher();
        });

        TextView quick = pill("☷", 20);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(42), dp(34));
        qp.leftMargin = dp(7);
        top.addView(quick, qp);
        quick.setOnClickListener(v -> showQuickPanel());

        TextView menu = pill("⋮", 22);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(36), dp(34));
        mp.leftMargin = dp(7);
        top.addView(menu, mp);
        menu.setOnClickListener(v -> showMenu());
        page.addView(top);

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setPadding(dp(3), dp(7), dp(3), dp(7));
        clockText = text("--:--", isClassic() ? 46 : 43, Color.WHITE, false);
        clockText.setLetterSpacing(0.025f);
        dateText = text("", 12, 0xFFE0EEFF, false);
        LinearLayout dateLine = new LinearLayout(this);
        dateLine.setGravity(Gravity.CENTER_VERTICAL);
        dateLine.addView(dateText, new LinearLayout.LayoutParams(0, dp(25), 1));
        batteryText = text(batteryPercent() + "%  ▰", 11, 0xFFEAF4FF, true);
        dateLine.addView(batteryText);
        clockBox.addView(clockText);
        clockBox.addView(dateLine);
        page.addView(clockBox);

        LinearLayout hero = new LinearLayout(this);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(12), dp(9), dp(12), dp(9));
        hero.setBackground(rounded(isClassic() ? 0xCC0A2850 : 0xCC07517E, 18));
        hero.addView(new FlagView(), new LinearLayout.LayoutParams(dp(56), dp(37)));
        LinearLayout heroWords = new LinearLayout(this);
        heroWords.setOrientation(LinearLayout.VERTICAL);
        heroWords.setPadding(dp(11), 0, 0, 0);
        heroWords.addView(text(isClassic()
                ? (korean ? "환영합니다" : "Добро пожаловать")
                : (korean ? "푸른 화면" : "Синий экран"), 14, Color.WHITE, true));
        heroWords.addView(text(isClassic()
                ? (korean ? "응용 프로그램" : "Приложения · Koryo 701")
                : (korean ? "빠른 연결" : "Связь · быстрый доступ"), 10, 0xFFD8EAFF, false));
        hero.addView(heroWords, new LinearLayout.LayoutParams(0, -2, 1));
        TextView changeWallpaper = pill("◈", 19);
        hero.addView(changeWallpaper, new LinearLayout.LayoutParams(dp(40), dp(40)));
        changeWallpaper.setOnClickListener(v -> {
            wallpaperMode = (wallpaperMode + 1) % 3;
            buildLauncher();
        });
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, dp(60));
        hp.topMargin = dp(4);
        page.addView(hero, hp);

        searchBox = new EditText(this);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(13);
        searchBox.setTextColor(Color.WHITE);
        searchBox.setHintTextColor(0xBBD8E9FF);
        searchBox.setHint(korean ? "앱 검색" : "Поиск приложений");
        searchBox.setPadding(dp(14), 0, dp(14), 0);
        searchBox.setBackground(rounded(isClassic() ? 0x77315A87 : 0x66418EAF, 14));
        LinearLayout.LayoutParams searchp = new LinearLayout.LayoutParams(-1, dp(42));
        searchp.topMargin = dp(10);
        page.addView(searchBox, searchp);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) { renderApps(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        LinearLayout appsHeader = new LinearLayout(this);
        appsHeader.setGravity(Gravity.CENTER_VERTICAL);
        appsHeader.addView(text(korean ? "앱 목록" : "Приложения", 14, Color.WHITE, true),
                new LinearLayout.LayoutParams(0, dp(32), 1));
        appsHeader.addView(text(korean ? "전체 앱" : "ВСЕ ПРИЛОЖЕНИЯ", 9, 0xFFDCEBFA, true));
        LinearLayout.LayoutParams ah = new LinearLayout.LayoutParams(-1, dp(32));
        ah.topMargin = dp(2);
        page.addView(appsHeader, ah);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        appGrid = new LinearLayout(this);
        appGrid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(appGrid, new ScrollView.LayoutParams(-1, -2));
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(dp(5), dp(5), dp(5), dp(5));
        dock.setBackground(rounded(isClassic() ? 0xCC061A36 : 0xCC03466E, 20));
        addDock(dock, "☎", korean ? "전화" : "Телефон", () -> launchAction(new Intent(Intent.ACTION_DIAL)));
        addDock(dock, "▣", korean ? "카메라" : "Камера", () -> launchAction(new Intent("android.media.action.IMAGE_CAPTURE")));
        addDock(dock, "▤", korean ? "사진" : "Снимки", this::openScreenshotGallery);
        addDock(dock, "⚙", korean ? "설정" : "Настройки", () -> launchAction(new Intent(Settings.ACTION_SETTINGS)));
        LinearLayout.LayoutParams dockp = new LinearLayout.LayoutParams(-1, dp(59));
        dockp.topMargin = dp(7);
        page.addView(dock, dockp);

        TextView footer = text(korean ? "홈 화면  ·  안드로이드" : "Главный экран  ·  Android", 9, 0xAAFFFFFF, false);
        footer.setGravity(Gravity.CENTER);
        page.addView(footer, new LinearLayout.LayoutParams(-1, dp(17)));
        setContentView(root);
        renderApps("");
    }

    private void addDock(LinearLayout dock, String icon, String title, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setGravity(Gravity.CENTER);
        item.setOrientation(LinearLayout.VERTICAL);
        TextView symbol = text(icon, 21, Color.WHITE, true);
        symbol.setGravity(Gravity.CENTER);
        TextView caption = text(title, 9, 0xFFEAF4FF, false);
        caption.setGravity(Gravity.CENTER);
        item.addView(symbol, new LinearLayout.LayoutParams(-1, dp(29)));
        item.addView(caption, new LinearLayout.LayoutParams(-1, dp(17)));
        item.setOnClickListener(v -> action.run());
        dock.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void updateClock() {
        if (clockText == null) return;
        Date now = new Date();
        clockText.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        dateText.setText(new SimpleDateFormat("EEEE, d MMMM",
                korean ? Locale.KOREAN : new Locale("ru", "RU")).format(now));
        batteryText.setText(batteryPercent() + "%  ▰");
        clockText.postDelayed(this::updateClock, 30000);
    }

    private int batteryPercent() {
        try {
            android.content.Intent state = registerReceiver(null,
                    new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (state != null) {
                int level = state.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                int scale = state.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) return Math.round(level * 100f / scale);
            }
        } catch (Exception ignored) {}
        return 100;
    }

    private void loadApps() {
        installedApps.clear();
        try {
            LauncherApps launcherApps = (LauncherApps)getSystemService(LAUNCHER_APPS_SERVICE);
            if (launcherApps != null) {
                List<LauncherActivityInfo> entries = launcherApps.getActivityList(null, Process.myUserHandle());
                if (entries != null) {
                    for (LauncherActivityInfo info : entries) {
                        if (info == null || info.getApplicationInfo() == null) continue;
                        if (getPackageName().equals(info.getApplicationInfo().packageName)) continue;
                        installedApps.add(info);
                    }
                }
            }
        } catch (Exception ignored) {}
        Collections.sort(installedApps, (a, b) ->
                String.valueOf(a.getLabel()).compareToIgnoreCase(String.valueOf(b.getLabel())));
    }

    private void resetRows() {
        nextSlot = 0;
        currentRow = null;
    }

    private void ensureGridRow() {
        if (nextSlot == 0 || currentRow == null) {
            currentRow = new LinearLayout(this);
            currentRow.setGravity(Gravity.TOP);
            appGrid.addView(currentRow, new LinearLayout.LayoutParams(-1, dp(88)));
        }
    }

    private void attachTile(View tile) {
        currentRow.addView(tile, new LinearLayout.LayoutParams(0, dp(86), 1));
        nextSlot = (nextSlot + 1) % COLUMNS;
        if (nextSlot == 0) currentRow = null;
    }

    private void renderApps(String filter) {
        if (appGrid == null) return;
        appGrid.removeAllViews();
        resetRows();
        String needle = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        AppTile[] builtins = new AppTile[]{
                new AppTile(korean ? "인터넷" : "Интернет", "◉", "network", 0xFF1399D1),
                new AppTile(korean ? "스크린샷" : "Снимки", "▧", "screens", 0xFFE1A33B),
                new AppTile(korean ? "파일" : "Файлы", "▣", "files", 0xFFCE5D9A),
                new AppTile(korean ? "설정" : "Настройки", "⚙", "settings", 0xFF5C9BCE)
        };
        int shown = 0;
        for (AppTile entry : builtins) {
            if (needle.isEmpty() || entry.label.toLowerCase(Locale.ROOT).contains(needle)
                    || entry.kind.contains(needle)) {
                addBuiltinTile(entry);
                shown++;
            }
        }
        for (LauncherActivityInfo info : installedApps) {
            String name = info.getLabel() == null ? info.getComponentName().getPackageName() : info.getLabel().toString();
            String pkg = info.getComponentName().getPackageName();
            if (!needle.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(needle)
                    && !pkg.toLowerCase(Locale.ROOT).contains(needle)) continue;
            addInstalledTile(info, shown++);
        }
        if (shown == 0) {
            TextView empty = text(korean ? "앱을 찾을 수 없습니다" : "Приложения не найдены", 13, Color.WHITE, false);
            empty.setGravity(Gravity.CENTER);
            appGrid.addView(empty, new LinearLayout.LayoutParams(-1, dp(86)));
        }
    }

    private static class AppTile {
        final String label, icon, kind;
        final int color;
        AppTile(String l, String i, String k, int c) { label=l; icon=i; kind=k; color=c; }
    }

    private void addBuiltinTile(AppTile entry) {
        ensureGridRow();
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(2), dp(4), dp(2), dp(3));
        TextView icon = text(entry.icon, 24, Color.WHITE, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(rounded(entry.color, isClassic() ? 8 : 13));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(49), dp(49)));
        TextView title = text(entry.label, 9, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(30));
        tp.topMargin = dp(2);
        tile.addView(title, tp);
        tile.setOnClickListener(v -> {
            if ("network".equals(entry.kind)) showNetworkScreen();
            else if ("screens".equals(entry.kind)) openScreenshotGallery();
            else if ("files".equals(entry.kind)) openFiles();
            else launchAction(new Intent(Settings.ACTION_SETTINGS));
        });
        attachTile(tile);
    }

    private void addInstalledTile(LauncherActivityInfo info, int index) {
        ensureGridRow();
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(2), dp(4), dp(2), dp(3));

        ImageView icon = new ImageView(this);
        try { icon.setImageDrawable(info.getBadgedIcon(0)); } catch (Exception ignored) {}
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int[] classic = {0xFFDBB641, 0xFFCF5A9B, 0xFF62B987, 0xFF4F9ED4, 0xFF8A76CE, 0xFFDF824A};
        int[] blue = {0xFF1F98C9, 0xFF36A9C6, 0xFF297CC1, 0xFF4C9CA9, 0xFF2572A9, 0xFF58B2C7};
        icon.setBackground(rounded((isClassic() ? classic : blue)[Math.abs(index) % 6], isClassic() ? 8 : 13));
        icon.setPadding(dp(5), dp(5), dp(5), dp(5));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(49), dp(49)));

        String name = info.getLabel() == null ? info.getComponentName().getPackageName() : info.getLabel().toString();
        TextView title = text(name, 9, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(30));
        tp.topMargin = dp(2);
        tile.addView(title, tp);

        tile.setOnClickListener(v -> {
            try {
                LauncherApps launcherApps = (LauncherApps)getSystemService(LAUNCHER_APPS_SERVICE);
                if (launcherApps != null) launcherApps.startMainActivity(info.getComponentName(), info.getUser(), null, null);
                else {
                    Intent launch = new Intent(Intent.ACTION_MAIN);
                    launch.addCategory(Intent.CATEGORY_LAUNCHER);
                    launch.setComponent(info.getComponentName());
                    startActivity(launch);
                }
            } catch (Exception e) {
                Toast.makeText(this, korean ? "앱을 열 수 없습니다" : "Не удалось открыть приложение", Toast.LENGTH_SHORT).show();
            }
        });
        tile.setOnLongClickListener(v -> {
            try {
                Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                details.setData(Uri.parse("package:" + info.getComponentName().getPackageName()));
                startActivity(details);
            } catch (Exception ignored) {}
            return true;
        });
        attachTile(tile);
    }

    private FrameLayout screenRoot() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new WallpaperView(), new FrameLayout.LayoutParams(-1, -1));
        return root;
    }

    private LinearLayout screenPage(FrameLayout root, String title, String subtitle) {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(22), dp(18), dp(16));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        TextView top = text("‹   " + title, 23, Color.WHITE, true);
        page.addView(top, new LinearLayout.LayoutParams(-1, dp(43)));
        top.setOnClickListener(v -> buildLauncher());
        TextView sub = text(subtitle, 10, 0xFFD9EDFF, true);
        sub.setLetterSpacing(0.08f);
        page.addView(sub, new LinearLayout.LayoutParams(-1, dp(28)));
        return page;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(17), dp(18), dp(17), dp(16));
        c.setBackground(rounded(isClassic() ? 0xCC092344 : 0xCC03436B, 20));
        return c;
    }

    private TextView actionButton(String caption) {
        TextView b = text(caption, 12, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(rounded(isClassic() ? 0xFF176BAA : 0xFF0788BA, 13));
        return b;
    }

    private void showNetworkScreen() {
        FrameLayout root = screenRoot();
        LinearLayout page = screenPage(root, korean ? "인터넷 연결" : "Интернет и подключение",
                korean ? "네트워크 상태" : "СЕТЬ И ПОДКЛЮЧЕНИЕ");
        LinearLayout c = card();

        TextView wifi = text("◉", 42, Color.WHITE, true);
        wifi.setGravity(Gravity.CENTER);
        wifi.setBackground(rounded(0xFF168FD0, 30));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(dp(82), dp(82));
        wp.gravity = Gravity.CENTER_HORIZONTAL;
        c.addView(wifi, wp);
        TextView wifiTitle = text("Wi‑Fi", 23, Color.WHITE, true);
        wifiTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wtp = new LinearLayout.LayoutParams(-1, dp(38));
        wtp.topMargin = dp(10);
        c.addView(wifiTitle, wtp);
        TextView status = text(networkStatus(), 13, 0xFFE2F1FF, false);
        status.setGravity(Gravity.CENTER);
        c.addView(status, new LinearLayout.LayoutParams(-1, dp(35)));

        TextView open = actionButton(korean ? "Wi‑Fi 설정 열기" : "Открыть настройки Wi‑Fi");
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, dp(48));
        op.topMargin = dp(12);
        c.addView(open, op);
        open.setOnClickListener(v -> openInternetSettings());

        TextView more = actionButton(korean ? "연결 설정" : "Другие настройки подключения");
        LinearLayout.LayoutParams morep = new LinearLayout.LayoutParams(-1, dp(46));
        morep.topMargin = dp(8);
        c.addView(more, morep);
        more.setOnClickListener(v -> launchAction(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));

        TextView note = text(korean
                ? "연결과 암호는 Android 시스템에서 관리됩니다."
                : "Вид экрана стилизован под ролик. Реальное подключение и пароли управляются Android.", 11, 0xFFBFD8ED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(4), dp(12), dp(4), dp(5));
        c.addView(note);
        page.addView(c, new LinearLayout.LayoutParams(-1, -2));

        TextView bluetooth = actionButton(korean ? "Bluetooth 설정" : "Настройки Bluetooth");
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(46));
        bp.topMargin = dp(12);
        page.addView(bluetooth, bp);
        bluetooth.setOnClickListener(v -> launchAction(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));

        TextView back = actionButton(korean ? "홈 화면으로" : "На главный экран");
        LinearLayout.LayoutParams backp = new LinearLayout.LayoutParams(-1, dp(46));
        backp.topMargin = dp(8);
        page.addView(back, backp);
        back.setOnClickListener(v -> buildLauncher());
        setContentView(root);
    }

    private String networkStatus() {
        try {
            ConnectivityManager cm = (ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            Network active = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities caps = active == null ? null : cm.getNetworkCapabilities(active);
            if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return korean ? "Wi‑Fi 연결됨" : "Wi‑Fi подключён";
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return korean ? "모바일 네트워크 연결됨" : "Подключена мобильная сеть";
                return korean ? "인터넷 연결됨" : "Интернет подключён";
            }
        } catch (Exception ignored) {}
        return korean ? "네트워크 연결 없음" : "Сеть не подключена";
    }

    private void openInternetSettings() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startActivity(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
                return;
            }
        } catch (Exception ignored) {}
        launchAction(new Intent(Settings.ACTION_WIFI_SETTINGS));
    }

    private void showQuickPanel() {
        if (quickDialog != null && quickDialog.isShowing()) return;
        Dialog dialog = new Dialog(this);
        quickDialog = dialog;
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(20), dp(18), dp(17));
        panel.setBackground(rounded(isClassic() ? 0xFF07182F : 0xFF032D50, 0));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text(korean ? "빠른 설정" : "Быстрые настройки", 21, Color.WHITE, true),
                new LinearLayout.LayoutParams(0, dp(38), 1));
        heading.addView(text(batteryPercent() + "%  ▰", 11, 0xFFD5E9FF, true));
        panel.addView(heading);
        panel.addView(text(korean ? "연결 및 장치 설정" : "Подключение и устройство", 11, 0xFFBDD7ED, false),
                new LinearLayout.LayoutParams(-1, dp(25)));

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        addQuickTile(grid, "◉", "Wi‑Fi", this::openInternetSettings, true);
        addQuickTile(grid, "ᛒ", "Bluetooth", () -> launchAction(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)), true);
        addQuickTile(grid, "▣", korean ? "화면" : "Экран", () -> launchAction(new Intent(Settings.ACTION_DISPLAY_SETTINGS)), false);
        addQuickTile(grid, "✈", korean ? "비행기 모드" : "Авиарежим", () -> launchAction(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)), false);
        addQuickTile(grid, "⌖", korean ? "위치" : "Геоданные", () -> launchAction(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)), false);
        addQuickTile(grid, "♫", korean ? "소리" : "Звук", () -> launchAction(new Intent(Settings.ACTION_SOUND_SETTINGS)), false);
        addQuickTile(grid, "▤", korean ? "저장 공간" : "Память", () -> launchAction(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)), false);
        addQuickTile(grid, "☼", korean ? "밝기" : "Яркость", () -> launchAction(new Intent(Settings.ACTION_DISPLAY_SETTINGS)), false);
        addQuickTile(grid, "⚙", korean ? "설정" : "Настройки", () -> launchAction(new Intent(Settings.ACTION_SETTINGS)), false);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, -2);
        gp.topMargin = dp(8);
        panel.addView(grid, gp);

        TextView disclaimer = text(korean
                ? "실제 기능은 Android 설정에서 관리됩니다."
                : "Кнопки ведут в настоящие настройки Android; защищённые переключатели меняет сама система.", 9, 0xFFBBD3E8, false);
        disclaimer.setPadding(0, dp(9), 0, dp(10));
        panel.addView(disclaimer);
        TextView close = actionButton(korean ? "닫기" : "Закрыть");
        panel.addView(close, new LinearLayout.LayoutParams(-1, dp(42)));
        close.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(panel);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.TOP);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.32f;
            w.setAttributes(lp);
        }
        dialog.setCancelable(true);
        dialog.show();
        if (w != null) w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private void addQuickTile(GridLayout grid, String icon, String title, Runnable action, boolean accent) {
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(3), dp(8), dp(3), dp(7));
        tile.setBackground(rounded(isClassic() ? 0xFF152C4C : 0xFF0B4B70, 15));
        TextView symbol = text(icon, 22, Color.WHITE, true);
        symbol.setGravity(Gravity.CENTER);
        symbol.setBackground(rounded(accent ? 0xFF168CD0 : 0xFF344E6D, 28));
        tile.addView(symbol, new LinearLayout.LayoutParams(dp(43), dp(43)));
        TextView caption = text(title, 9, Color.WHITE, true);
        caption.setGravity(Gravity.CENTER);
        tile.addView(caption, new LinearLayout.LayoutParams(-1, dp(25)));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0;
        lp.height = dp(83);
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        grid.addView(tile, lp);
        tile.setOnClickListener(v -> {
            if (quickDialog != null) quickDialog.dismiss();
            action.run();
        });
    }

    private void openScreenshotGallery() {
        if (!hasImagePermission()) {
            pendingGalleryOpen = true;
            String[] permissions;
            if (Build.VERSION.SDK_INT >= 34) {
                permissions = new String[]{
                        android.Manifest.permission.READ_MEDIA_IMAGES,
                        android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                };
            } else if (Build.VERSION.SDK_INT >= 33) {
                permissions = new String[]{android.Manifest.permission.READ_MEDIA_IMAGES};
            } else {
                permissions = new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE};
            }
            requestPermissions(permissions, REQUEST_IMAGES);
        } else {
            showScreenshotGallery();
        }
    }

    private boolean hasImagePermission() {
        if (Build.VERSION.SDK_INT >= 34) {
            return checkSelfPermission(android.Manifest.permission.READ_MEDIA_IMAGES)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED
                    || checkSelfPermission(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        if (Build.VERSION.SDK_INT >= 33) {
            return checkSelfPermission(android.Manifest.permission.READ_MEDIA_IMAGES)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        if (Build.VERSION.SDK_INT >= 23) {
            return checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_IMAGES && pendingGalleryOpen) {
            pendingGalleryOpen = false;
            if (hasImagePermission()) {
                showScreenshotGallery();
            } else {
                Toast.makeText(this, korean ? "사진 접근 권한이 필요합니다" : "Для просмотра снимков нужно разрешение на фото", Toast.LENGTH_LONG).show();
            }
        }
    }

    private static class ScreenshotItem {
        final Uri uri;
        final String name;
        final long date;
        ScreenshotItem(Uri u, String n, long d) { uri=u; name=n; date=d; }
    }

    private ArrayList<ScreenshotItem> queryScreenshots() {
        ArrayList<ScreenshotItem> result = new ArrayList<>();
        Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] columns = Build.VERSION.SDK_INT >= 29
                ? new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.DATE_ADDED, MediaStore.Images.Media.RELATIVE_PATH}
                : new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.DATE_ADDED, MediaStore.Images.Media.DATA};
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(collection, columns, null, null,
                    MediaStore.Images.Media.DATE_ADDED + " DESC");
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME);
                int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED);
                int pathCol = cursor.getColumnIndex(Build.VERSION.SDK_INT >= 29
                        ? MediaStore.Images.Media.RELATIVE_PATH : MediaStore.Images.Media.DATA);
                while (cursor.moveToNext()) {
                    String name = cursor.getString(nameCol);
                    String path = pathCol >= 0 ? cursor.getString(pathCol) : "";
                    String combined = ((path == null ? "" : path) + " " + (name == null ? "" : name)).toLowerCase(Locale.ROOT);
                    if (combined.contains("screenshot") || combined.contains("скриншот") || combined.contains("screen_shot")) {
                        long id = cursor.getLong(idCol);
                        Uri uri = Uri.withAppendedPath(collection, String.valueOf(id));
                        result.add(new ScreenshotItem(uri, name == null ? "Screenshot" : name, cursor.getLong(dateCol)));
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return result;
    }

    private void showScreenshotGallery() {
        FrameLayout root = screenRoot();
        LinearLayout page = screenPage(root, korean ? "스크린샷" : "Снимки экрана",
                korean ? "저장된 화면 캡처" : "ПАПКА SCREENSHOTS");

        LinearLayout topButtons = new LinearLayout(this);
        topButtons.setGravity(Gravity.CENTER_VERTICAL);
        TextView refresh = actionButton(korean ? "새로고침" : "Обновить");
        TextView files = actionButton(korean ? "파일로 열기" : "Открыть в файлах");
        topButtons.addView(refresh, new LinearLayout.LayoutParams(0, dp(43), 1));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, dp(43), 1);
        fp.leftMargin = dp(8);
        topButtons.addView(files, fp);
        page.addView(topButtons);
        refresh.setOnClickListener(v -> showScreenshotGallery());
        files.setOnClickListener(v -> openFiles());

        TextView hint = text(korean
                ? "휴대폰의 표준 스크린샷 폴더에 저장된 이미지가 표시됩니다."
                : "Здесь отображаются снимки из папок Screenshots. Нажми «Удалить» и подтверди действие в окне Android.", 11, 0xFFDCEBFA, false);
        hint.setPadding(dp(3), dp(9), dp(3), dp(9));
        page.addView(hint);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        ArrayList<ScreenshotItem> shots = queryScreenshots();
        if (shots.isEmpty()) {
            TextView empty = text(korean
                    ? "스크린샷이 없습니다. 휴대폰의 전원 + 볼륨 버튼으로 캡처하세요."
                    : "Скриншотов пока нет.\nСделай снимок обычной комбинацией кнопок телефона — он появится здесь.", 13, Color.WHITE, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(22), dp(20), dp(22), dp(20));
            list.addView(empty, new LinearLayout.LayoutParams(-1, dp(180)));
        } else {
            for (ScreenshotItem item : shots) list.addView(screenshotCard(item));
        }

        TextView back = actionButton(korean ? "홈 화면으로" : "На главный экран");
        LinearLayout.LayoutParams backp = new LinearLayout.LayoutParams(-1, dp(45));
        backp.topMargin = dp(8);
        page.addView(back, backp);
        back.setOnClickListener(v -> buildLauncher());
        setContentView(root);
    }

    private View screenshotCard(ScreenshotItem item) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(9), dp(8), dp(8), dp(8));
        row.setBackground(rounded(isClassic() ? 0xCC102B4C : 0xCC07517E, 14));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(76));
        rp.bottomMargin = dp(7);
        row.setLayoutParams(rp);

        ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackground(rounded(0xFF234A6C, 7));
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                thumb.setImageBitmap(getContentResolver().loadThumbnail(item.uri,
                        new android.util.Size(dp(56), dp(56)), null));
            } else {
                thumb.setImageURI(item.uri);
            }
        } catch (Exception ignored) {}
        row.addView(thumb, new LinearLayout.LayoutParams(dp(56), dp(56)));

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(9), 0, dp(5), 0);
        TextView name = text(item.name, 10, Color.WHITE, true);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(name, new LinearLayout.LayoutParams(-1, dp(34)));
        String date = new SimpleDateFormat("dd.MM.yyyy  HH:mm", Locale.getDefault()).format(new Date(item.date * 1000L));
        words.addView(text(date, 9, 0xFFBFD8ED, false), new LinearLayout.LayoutParams(-1, dp(22)));
        row.addView(words, new LinearLayout.LayoutParams(0, -1, 1));

        TextView delete = text(korean ? "삭제" : "Удалить", 10, Color.WHITE, true);
        delete.setGravity(Gravity.CENTER);
        delete.setBackground(rounded(0xFFB33D4B, 9));
        row.addView(delete, new LinearLayout.LayoutParams(dp(58), dp(38)));
        delete.setOnClickListener(v -> deleteScreenshot(item.uri));
        row.setOnClickListener(v -> {
            try {
                Intent view = new Intent(Intent.ACTION_VIEW);
                view.setDataAndType(item.uri, "image/*");
                view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(view);
            } catch (Exception e) {
                Toast.makeText(this, korean ? "이미지를 열 수 없습니다" : "Не удалось открыть изображение", Toast.LENGTH_SHORT).show();
            }
        });
        row.setOnLongClickListener(v -> { deleteScreenshot(item.uri); return true; });
        return row;
    }

    private void deleteScreenshot(Uri uri) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                PendingIntent confirmation = MediaStore.createDeleteRequest(getContentResolver(),
                        Collections.singletonList(uri));
                startIntentSenderForResult(confirmation.getIntentSender(), REQUEST_DELETE, null, 0, 0, 0);
            } else {
                int deleted = getContentResolver().delete(uri, null, null);
                Toast.makeText(this, deleted > 0 ? "Удалено" : "Android не разрешил удалить файл", Toast.LENGTH_SHORT).show();
                showScreenshotGallery();
            }
        } catch (IntentSender.SendIntentException e) {
            Toast.makeText(this, "Не удалось запросить удаление", Toast.LENGTH_SHORT).show();
        } catch (SecurityException e) {
            Toast.makeText(this, "Для удаления требуется подтверждение Android", Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_DELETE) showScreenshotGallery();
    }

    private void openFiles() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivity(i);
        } catch (Exception e) {
            launchAction(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void showMenu() {
        String[] options = korean
                ? new String[]{"기본 홈 앱 선택", "Android 설정", "배경 변경", "정보"}
                : new String[]{"Выбрать главный экран", "Настройки Android", "Сменить обои", "О приложении"};
        new android.app.AlertDialog.Builder(this).setItems(options, (d, which) -> {
            if (which == 0) {
                try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
                catch (Exception e) { launchAction(new Intent(Settings.ACTION_SETTINGS)); }
            } else if (which == 1) {
                launchAction(new Intent(Settings.ACTION_SETTINGS));
            } else if (which == 2) {
                wallpaperMode = (wallpaperMode + 1) % 3;
                buildLauncher();
            } else {
                new android.app.AlertDialog.Builder(this)
                        .setTitle(isClassic() ? "Koryo Classic" : "Koryo Blue")
                        .setMessage(korean
                                ? "안드로이드용 홈 화면 테마입니다. 시스템 기능은 Android가 관리합니다."
                                : "Тематический Android-лаунчер по мотивам экранов из двух роликов. Он сохраняет доступ к установленным приложениям, а сетевые параметры и защищённые функции оставляет под управлением Android.")
                        .setPositiveButton("OK", null).show();
            }
        }).show();
    }

    private void launchAction(Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, korean ? "사용할 수 없습니다" : "Этот раздел недоступен на устройстве", Toast.LENGTH_SHORT).show();
        }
    }

    private class WallpaperView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        WallpaperView() { super(BaseLauncherActivity.this); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            int[] colors;
            if (isClassic()) {
                colors = wallpaperMode == 0
                        ? new int[]{0xFF07162F, 0xFF103B70, 0xFF10275A}
                        : wallpaperMode == 1
                        ? new int[]{0xFF0A2145, 0xFF175A91, 0xFF08152F}
                        : new int[]{0xFF221B4C, 0xFF174C82, 0xFF07152C};
            } else {
                colors = wallpaperMode == 0
                        ? new int[]{0xFF006B99, 0xFF0E9CBD, 0xFF063E72}
                        : wallpaperMode == 1
                        ? new int[]{0xFF007B9D, 0xFF36B7C7, 0xFF07547F}
                        : new int[]{0xFF0C4F91, 0xFF2688C4, 0xFF022D5C};
            }
            paint.setShader(new LinearGradient(0, 0, w, h, colors, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            int[] glow = isClassic()
                    ? new int[]{0x284C78FF, 0x22F24FBC, 0x2234D7FF, 0x2297FF71}
                    : new int[]{0x2237E7FF, 0x2263D8FF, 0x2236FFE3, 0x222D81FF};
            for (int i = 0; i < glow.length; i++) {
                paint.setColor(glow[i]);
                canvas.drawCircle(w * (0.08f + i * 0.29f), h * (0.26f + (i % 2) * 0.45f), w * 0.33f, paint);
            }
            paint.setColor(0x16FFFFFF);
            for (int i = 0; i < 7; i++) {
                float y = h * 0.24f + i * dp(34);
                canvas.drawLine(0, y, w, y + dp(18), paint);
            }
        }
    }

    private class FlagView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        FlagView() { super(BaseLauncherActivity.this); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setColor(Color.WHITE);
            c.drawRoundRect(0, 0, w, h, dp(4), dp(4), p);
            p.setColor(0xFF024B9B);
            c.drawRect(1, h * 0.08f, w - 1, h * 0.26f, p);
            c.drawRect(1, h * 0.74f, w - 1, h * 0.92f, p);
            p.setColor(0xFFED1C24);
            c.drawRect(1, h * 0.29f, w - 1, h * 0.71f, p);
            p.setColor(Color.WHITE);
            c.drawCircle(w * 0.27f, h * 0.5f, h * 0.14f, p);
            p.setColor(0xFFED1C24);
            Path star = new Path();
            float cx = w * 0.27f, cy = h * 0.5f, outer = h * 0.12f, inner = outer * 0.43f;
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + i * Math.PI / 5;
                float rr = (i % 2 == 0) ? outer : inner;
                float x = cx + (float)Math.cos(a) * rr;
                float y = cy + (float)Math.sin(a) * rr;
                if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
            }
            star.close();
            c.drawPath(star, p);
        }
    }
}