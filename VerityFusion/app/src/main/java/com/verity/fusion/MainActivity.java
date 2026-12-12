package com.verity.fusion;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

public final class MainActivity extends Activity {
    private static final int PICK_IPA = 7101;
    private static final int PICK_IPSW = 7102;
    private static final int VOICE_INPUT = 7103;
    private static final String IOS_ENGINE_PACKAGE = "app.verity.iosgamehub";
    private static final String IOS18_SIMULATOR_PACKAGE = "com.virtual.ios18.simulator";
    private static final String KEY_ALIAS = "verity_fusion_openrouter_key_v1";
    private static final int BG_A = Color.rgb(9, 17, 39);
    private static final int BG_B = Color.rgb(34, 48, 91);
    private static final int TEXT = Color.WHITE;
    private static final int MUTED = 0xFFD4DDF2;
    private static final int CARD = 0x553F5F86;

    private SharedPreferences prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ArrayList<AppEntry> appEntries = new ArrayList<>();
    private EditText assistantInput;
    private TextView assistantConversation;
    private String pendingVoiceTarget = "assistant";
    private boolean homeVisible;

    private static final class AppEntry {
        final String label;
        final String packageName;
        final Drawable icon;
        final LauncherActivityInfo launcherInfo;

        AppEntry(String label, String packageName, Drawable icon, LauncherActivityInfo info) {
            this.label = label;
            this.packageName = packageName;
            this.icon = icon;
            this.launcherInfo = info;
        }
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("verity_fusion", MODE_PRIVATE);
        styleSystemBars();
        loadApps();
        showHome();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs != null) {
            loadApps();
            if (homeVisible) showHome();
        }
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!homeVisible) showHome();
        else super.onBackPressed();
    }

    private void styleSystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(Color.rgb(13, 22, 47));
        w.setNavigationBarColor(Color.rgb(12, 20, 43));
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        if (Build.VERSION.SDK_INT >= 29) {
            w.setNavigationBarContrastEnforced(false);
            w.setStatusBarContrastEnforced(false);
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable backgroundDrawable() {
        int mode = prefs.getInt("wallpaper", 0);
        int[] colors;
        if (mode == 1) colors = new int[]{0xFF071C32, 0xFF145A78, 0xFF25285A};
        else if (mode == 2) colors = new int[]{0xFF281A38, 0xFF75415A, 0xFF252E57};
        else if (mode == 3) colors = new int[]{0xFF0A111D, 0xFF27354C, 0xFF111827};
        else colors = new int[]{BG_A, BG_B, 0xFF0F6677};
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
    }

    private GradientDrawable glass(int radius, int alpha) {
        GradientDrawable d = new GradientDrawable();
        d.setColor((alpha << 24) | 0x263B66);
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), 0x66D9ECFF);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return t;
    }

    private void addLabel(LinearLayout parent, String value, int size, boolean bold) {
        TextView t = text(value, size, bold ? TEXT : MUTED, bold);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(7);
        parent.addView(t, p);
    }

    private FrameLayout newRoot() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(backgroundDrawable());
        return root;
    }

    private LinearLayout newPage(FrameLayout root, String title, String subtitle) {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(17), dp(12), dp(17), dp(10));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = text("V", 23, 0xFFBFE7FF, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(glass(14, 110));
        top.addView(logo, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(11), 0, 0, 0);
        titleBox.addView(text(title, 19, TEXT, true));
        titleBox.addView(text(subtitle, 10, MUTED, false));
        top.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        TextView home = text("⌂", 24, TEXT, true);
        home.setGravity(Gravity.CENTER);
        home.setBackground(glass(14, 105));
        home.setOnClickListener(v -> showHome());
        top.addView(home, new LinearLayout.LayoutParams(dp(42), dp(42)));
        page.addView(top);
        return page;
    }

    private ScrollView addScroll(LinearLayout page) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, 1);
        p.topMargin = dp(10);
        page.addView(scroll, p);
        return scroll;
    }

    private LinearLayout verticalBody(ScrollView scroll) {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(2), 0, dp(22));
        scroll.addView(body);
        return body;
    }

    private void addCard(LinearLayout parent, String icon, String title, String detail, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(13), dp(10), dp(11), dp(10));
        card.setBackground(glass(22, 145));
        TextView glyph = text(icon, 24, 0xFFE7F5FF, true);
        card.addView(glyph);
        card.addView(text(title, 13, TEXT, true));
        card.addView(text(detail, 10, MUTED, false));
        card.setOnClickListener(v -> action.run());
        card.setClickable(true);
        card.setForeground(getDrawable(android.R.drawable.list_selector_background));
        LinearLayout.LayoutParams p = parent.getOrientation() == LinearLayout.HORIZONTAL
                ? new LinearLayout.LayoutParams(0, dp(103), 1)
                : new LinearLayout.LayoutParams(-1, dp(103));
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
        parent.addView(card, p);
    }

    private void addCardRow(LinearLayout body,
                            String i1, String t1, String d1, Runnable a1,
                            String i2, String t2, String d2, Runnable a2) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        addCard(row, i1, t1, d1, a1);
        addCard(row, i2, t2, d2, a2);
        body.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private String batteryStatus() {
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        int level = bm == null ? -1 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return level >= 0 && level <= 100 ? "Батарея " + level + "%" : "Статус батареи недоступен";
    }

    private void showHome() {
        homeVisible = true;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "Verity Fusion", "Единый рабочий стол Android + iOS-совместимые приложения");
        ScrollView scroll = addScroll(page);
        LinearLayout body = verticalBody(scroll);

        LinearLayout islandRow = new LinearLayout(this);
        islandRow.setGravity(Gravity.CENTER);
        TextView island = text("●  " + new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date())
                + "     " + batteryStatus() + "   ▰", 11, TEXT, true);
        island.setGravity(Gravity.CENTER);
        island.setPadding(dp(18), dp(10), dp(18), dp(10));
        island.setBackground(glass(30, 185));
        island.setOnClickListener(v -> showControlCenter());
        body.addView(island, new LinearLayout.LayoutParams(-1, -2));

        addLabel(body, "Ваш телефон. Один стиль. Две библиотеки приложений.", 15, true);
        addLabel(body, "Android-приложения запускаются Android. Поддерживаемые старые IPA передаются в iOS Game Hub.", 11, false);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(0xBBD8E6FF);
        search.setHint("⌕  Поиск приложений и функций");
        search.setTextSize(13);
        search.setPadding(dp(15), 0, dp(15), 0);
        search.setBackground(glass(18, 150));
        LinearLayout.LayoutParams searchP = new LinearLayout.LayoutParams(-1, dp(45));
        searchP.topMargin = dp(7);
        body.addView(search, searchP);
        search.setOnEditorActionListener((v, actionId, event) -> {
            showAppDrawer(search.getText().toString());
            return true;
        });

        addLabel(body, "Быстрый доступ", 13, true);
        addCardRow(body, "▦", "Приложения", "Все Android-приложения", () -> showAppDrawer(""),
                "◉", "iOS-библиотека", "Импорт IPA и поддерживаемые игры", this::showIosLibrary);
        addCardRow(body, "", "App Store", "Каталог мини-приложений виртуального iPhone", () -> openIOS18App("appstore"),
                "⌘", "Verity Assistant", "Голос, команды и AI API", this::showAssistant);
        addCard(body, "▣", "Открыть виртуальный iPhone", "Рабочий стол iOS 18 и встроенные приложения", this::openIOS18Simulator);
        addLabel(body, "Приложения iPhone · виртуальная среда", 13, true);
        addIOSAppsGrid(body);
        addCardRow(body, "◌", "Пункт управления", "Сеть, звук, экран", this::showControlCenter,
                "⚙", "Настройки Fusion", "Стиль, главный экран, ключ AI", this::showSettings);
        addCardRow(body, "▤", "Папки", "Группы приложений", this::showFolders,
                "⬇", "Файл iOS / IPSW", "Выбрать файл прошивки", this::showFirmwarePage);

        addLabel(body, "Избранные приложения", 13, true);
        List<AppEntry> favorites = getFavoriteApps();
        if (favorites.isEmpty()) addLabel(body, "Удерживай значок приложения в списке, чтобы добавить его в избранное или папку.", 10, false);
        else addAppsGrid(body, favorites, 4);

        addLabel(body, "Недавно доступные приложения Android", 13, true);
        addAppsGrid(body, visibleApps(), 4, 12);

        LinearLayout dock = buildDock();
        page.addView(dock, new LinearLayout.LayoutParams(-1, dp(66)));
        setContentViewAnimated(root);
    }

    private LinearLayout buildDock() {
        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(dp(6), dp(6), dp(6), dp(6));
        dock.setBackground(glass(24, 175));
        addDockItem(dock, "▦", "Apps", () -> showAppDrawer(""));
        addDockItem(dock, "⌕", "Search", () -> showAppDrawer(""));
        addDockItem(dock, "◉", "iOS", this::showIosLibrary);
        addDockItem(dock, "⚙", "Settings", this::showSettings);
        return dock;
    }

    private void addDockItem(LinearLayout dock, String icon, String title, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setGravity(Gravity.CENTER);
        item.setOrientation(LinearLayout.VERTICAL);
        item.addView(text(icon, 21, TEXT, true));
        TextView caption = text(title, 9, MUTED, false);
        caption.setGravity(Gravity.CENTER);
        item.addView(caption);
        item.setOnClickListener(v -> action.run());
        dock.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void setContentViewAnimated(View view) {
        setContentView(view);
        view.setAlpha(0f);
        view.setScaleX(0.985f);
        view.setScaleY(0.985f);
        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(230)
                .setInterpolator(new AccelerateDecelerateInterpolator()).start();
    }

    private void loadApps() {
        appEntries.clear();
        try {
            LauncherApps launcherApps = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
            if (launcherApps != null) {
                List<LauncherActivityInfo> list = launcherApps.getActivityList(null, Process.myUserHandle());
                if (list != null) {
                    for (LauncherActivityInfo info : list) {
                        if (info == null || info.getApplicationInfo() == null) continue;
                        String pkg = info.getApplicationInfo().packageName;
                        if (getPackageName().equals(pkg)) continue;
                        String label = String.valueOf(info.getLabel());
                        Drawable icon = info.getBadgedIcon(0);
                        boolean duplicate = false;
                        for (AppEntry entry : appEntries) {
                            if (entry.packageName.equals(pkg)) { duplicate = true; break; }
                        }
                        if (!duplicate) appEntries.add(new AppEntry(label, pkg, icon, info));
                    }
                }
            }
        } catch (Exception ignored) { }
        Collections.sort(appEntries, (a, b) -> a.label.compareToIgnoreCase(b.label));
    }

    private List<AppEntry> visibleApps() {
        Set<String> hidden = prefs.getStringSet("hidden_apps", new HashSet<>());
        ArrayList<AppEntry> out = new ArrayList<>();
        for (AppEntry e : appEntries) if (!hidden.contains(e.packageName)) out.add(e);
        return out;
    }

    private List<AppEntry> getFavoriteApps() {
        Set<String> favorites = prefs.getStringSet("favorites", new HashSet<>());
        ArrayList<AppEntry> out = new ArrayList<>();
        for (AppEntry e : visibleApps()) if (favorites.contains(e.packageName)) out.add(e);
        return out;
    }

    private void addAppsGrid(LinearLayout parent, List<AppEntry> entries, int columns) {
        addAppsGrid(parent, entries, columns, entries.size());
    }

    private void addAppsGrid(LinearLayout parent, List<AppEntry> entries, int columns, int limit) {
        int added = 0;
        LinearLayout row = null;
        for (AppEntry entry : entries) {
            if (added >= limit) break;
            if (added % columns == 0) {
                row = new LinearLayout(this);
                row.setGravity(Gravity.TOP);
                parent.addView(row, new LinearLayout.LayoutParams(-1, dp(100)));
            }
            row.addView(appTile(entry), new LinearLayout.LayoutParams(0, dp(96), 1));
            added++;
        }
    }

    private View appTile(AppEntry entry) {
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(2), dp(5), dp(2), dp(4));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(entry.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setBackground(glass(18, 140));
        icon.setPadding(dp(7), dp(7), dp(7), dp(7));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView label = text(entry.label, 9, TEXT, true);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(34));
        lp.topMargin = dp(3);
        tile.addView(label, lp);
        tile.setOnClickListener(v -> launchApp(entry));
        tile.setOnLongClickListener(v -> { showAppOptions(entry); return true; });
        tile.setForeground(getDrawable(android.R.drawable.list_selector_background));
        return tile;
    }

    private void launchApp(AppEntry entry) {
        try {
            LauncherApps launcherApps = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
            if (launcherApps != null && entry.launcherInfo != null) {
                launcherApps.startMainActivity(entry.launcherInfo.getComponentName(),
                        entry.launcherInfo.getUser(), null, null);
            } else {
                Intent intent = getPackageManager().getLaunchIntentForPackage(entry.packageName);
                if (intent != null) startActivity(intent);
                else toast("У приложения нет доступного значка запуска.");
            }
        } catch (Exception e) {
            toast("Android не разрешил запуск этого приложения.");
        }
    }

    private void showAppOptions(AppEntry entry) {
        String[] options = {"Добавить / убрать из избранного", "Создать папку", "Информация о приложении", "Скрыть из Fusion"};
        new AlertDialog.Builder(this).setTitle(entry.label).setItems(options, (d, which) -> {
            if (which == 0) {
                Set<String> set = new HashSet<>(prefs.getStringSet("favorites", new HashSet<>()));
                if (!set.add(entry.packageName)) set.remove(entry.packageName);
                prefs.edit().putStringSet("favorites", set).apply();
                toast("Избранное обновлено");
                showHome();
            } else if (which == 1) {
                createFolderFor(entry);
            } else if (which == 2) {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + entry.packageName));
                startActivity(i);
            } else {
                Set<String> set = new HashSet<>(prefs.getStringSet("hidden_apps", new HashSet<>()));
                set.add(entry.packageName);
                prefs.edit().putStringSet("hidden_apps", set).apply();
                showAppDrawer("");
            }
        }).show();
    }

    private void createFolderFor(AppEntry entry) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Например: Игры");
        new AlertDialog.Builder(this).setTitle("Новая папка")
                .setMessage("Приложение " + entry.label + " будет добавлено в эту папку.")
                .setView(input)
                .setPositiveButton("Создать", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) name = "Моя папка";
                    Set<String> names = new HashSet<>(prefs.getStringSet("folder_names", new HashSet<>()));
                    names.add(name);
                    Set<String> packages = new HashSet<>(prefs.getStringSet("folder_" + name, new HashSet<>()));
                    packages.add(entry.packageName);
                    prefs.edit().putStringSet("folder_names", names)
                            .putStringSet("folder_" + name, packages).apply();
                    toast("Приложение добавлено в папку " + name);
                }).setNegativeButton("Отмена", null).show();
    }

    private void showFolders() {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "Папки", "Группировка приложений на одном рабочем столе");
        LinearLayout body = verticalBody(addScroll(page));
        Set<String> names = prefs.getStringSet("folder_names", new HashSet<>());
        if (names.isEmpty()) {
            addLabel(body, "Папок пока нет. Удерживай значок приложения → «Создать папку».", 13, false);
        } else {
            for (String name : names) {
                addCard(body, "▣", name, "Открыть эту группу приложений", () -> showFolder(name));
            }
        }
        setContentViewAnimated(root);
    }

    private void showFolder(String name) {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, name, "Приложения в папке");
        LinearLayout body = verticalBody(addScroll(page));
        Set<String> packages = prefs.getStringSet("folder_" + name, new HashSet<>());
        ArrayList<AppEntry> chosen = new ArrayList<>();
        for (AppEntry entry : appEntries) if (packages.contains(entry.packageName)) chosen.add(entry);
        addAppsGrid(body, chosen, 4);
        TextView close = text("Удалить папку", 12, TEXT, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(0, dp(14), 0, dp(14));
        close.setOnClickListener(v -> {
            Set<String> all = new HashSet<>(prefs.getStringSet("folder_names", new HashSet<>()));
            all.remove(name);
            prefs.edit().putStringSet("folder_names", all).remove("folder_" + name).apply();
            showFolders();
        });
        body.addView(close);
        setContentViewAnimated(root);
    }

    private void showAppDrawer(String query) {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "Приложения", "Оригинальные значки установленных Android-приложений");
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setHint("Поиск по названию");
        search.setText(query == null ? "" : query);
        search.setBackground(glass(16, 150));
        search.setPadding(dp(13), 0, dp(13), 0);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(44));
        sp.topMargin = dp(10);
        page.addView(search, sp);
        ScrollView scroll = addScroll(page);
        LinearLayout body = verticalBody(scroll);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        body.addView(grid);
        Runnable render = () -> {
            grid.removeAllViews();
            String needle = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            ArrayList<AppEntry> filtered = new ArrayList<>();
            for (AppEntry e : visibleApps()) {
                if (needle.isEmpty() || e.label.toLowerCase(Locale.ROOT).contains(needle)
                        || e.packageName.toLowerCase(Locale.ROOT).contains(needle)) filtered.add(e);
            }
            addAppsGrid(grid, filtered, 4);
            if (filtered.isEmpty()) addLabel(grid, "Ничего не найдено.", 12, false);
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        render.run();
        setContentViewAnimated(root);
    }

    private void showIosLibrary() {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "iOS-библиотека", "Каталог IPA для совместимого движка touchHLE");
        LinearLayout body = verticalBody(addScroll(page));

        addCard(body, "＋", "Добавить IPA", "Выбрать файл .ipa через системный проводник", this::pickIpa);
        addCard(body, "", "App Store · виртуальный", "Каталог мини-приложений внутри симулятора", () -> openIOS18App("appstore"));
        addCard(body, "▣", "Виртуальный iPhone", "Открыть рабочий стол iOS 18", this::openIOS18Simulator);
        addCard(body, "▧", "iOS Game Hub", "Запустить совместимый движок touchHLE для старых IPA", this::openIosEngine);
        addLabel(body, "Мои IPA-файлы", 13, true);
        JSONArray items = getIpaItems();
        if (items.length() == 0) addLabel(body, "Пока нет IPA. Добавь файл, которым ты имеешь право пользоваться.", 11, false);
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            final String name = item.optString("name", "iOS app");
            final String uri = item.optString("uri", "");
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(13), dp(12), dp(13), dp(12));
            card.setBackground(glass(18, 150));
            card.addView(text("   " + name, 13, TEXT, true));
            card.addView(text("IPA • передача в iOS Game Hub", 10, MUTED, false));
            TextView launch = text("ПЕРЕДАТЬ В ДВИЖОК  →", 11, 0xFFBFE7FF, true);
            launch.setPadding(0, dp(10), 0, dp(2));
            launch.setOnClickListener(v -> openIpaInEngine(uri));
            card.addView(launch);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.bottomMargin = dp(8);
            body.addView(card, cp);
        }

        LinearLayout warning = new LinearLayout(this);
        warning.setOrientation(LinearLayout.VERTICAL);
        warning.setPadding(dp(13), dp(12), dp(13), dp(12));
        warning.setBackground(glass(18, 130));
        warning.addView(text("Ограничение iOS-движка", 13, 0xFFFFDB9D, true));
        warning.addView(text("Интеграция Verity в репозитории использует touchHLE. Он поддерживает только часть расшифрованных 32-битных приложений эпохи iPhone OS 2.x–4.0.x. Современные IPA, 64-битные приложения и настоящий App Store не поддерживаются.", 11, MUTED, false));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, -2);
        wp.topMargin = dp(8);
        body.addView(warning, wp);
        setContentViewAnimated(root);
    }

    private JSONArray getIpaItems() {
        try { return new JSONArray(prefs.getString("ipa_items", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void pickIpa() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, PICK_IPA);
    }

    private void openIpaInEngine(String uriText) {
        try {
            Uri uri = Uri.parse(uriText);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/octet-stream");
            i.setPackage(IOS_ENGINE_PACKAGE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            showEngineInstallInfo();
        } catch (Exception e) {
            showEngineInstallInfo();
        }
    }

    private void openIOS18Simulator() {
        openIOS18App("home");
    }

    private void openIOS18App(String appId) {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(IOS18_SIMULATOR_PACKAGE);
            if (launch == null) throw new ActivityNotFoundException();
            launch.putExtra("verity_ios_app_id", appId);
            startActivity(launch);
        } catch (Exception e) {
            new AlertDialog.Builder(this)
                    .setTitle("Нужна виртуальная среда iOS 18")
                    .setMessage("Установи отдельный APK «iOS 18 Simulator» из сборки Verity. После установки значки App Store, Safari, Фото, Заметки и другие будут открывать соответствующие экраны виртуального iPhone. Это симулятор интерфейса: настоящий Apple App Store и современные IPA на Android не запускаются.")
                    .setPositiveButton("Открыть APK-сборку", (d, w) -> openUrl("https://github.com/wwuyh631i95g-gif/Verity/actions/workflows/build-ios18-android14.yml"))
                    .setNegativeButton("Закрыть", null)
                    .show();
        }
    }

    private void addIOSAppsGrid(LinearLayout parent) {
        String[][] apps = {
                {"A", "App Store", "appstore"},
                {"🧭", "Safari", "safari"},
                {"🌈", "Фото", "photos"},
                {"📝", "Заметки", "notes"},
                {"🗺️", "Карты", "maps"},
                {"☀️", "Погода", "weather"},
                {"⏱️", "Часы", "clock"},
                {"⚙️", "Настройки", "settings"},
                {"💬", "Сообщения", "messages"},
                {"📅", "Календарь", "calendar"},
                {"🧮", "Калькулятор", "calculator"},
                {"🎮", "Game Center", "gamecenter"}
        };
        for (int start = 0; start < apps.length; start += 4) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.TOP);
            for (int i = start; i < Math.min(start + 4, apps.length); i++) {
                final String appId = apps[i][2];
                LinearLayout tile = new LinearLayout(this);
                tile.setGravity(Gravity.CENTER);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setPadding(dp(2), dp(6), dp(2), dp(5));
                TextView glyph = text(apps[i][0], 24, TEXT, true);
                glyph.setGravity(Gravity.CENTER);
                glyph.setBackground(glass(17, 160));
                tile.addView(glyph, new LinearLayout.LayoutParams(dp(54), dp(54)));
                TextView caption = text(apps[i][1], 9, TEXT, true);
                caption.setGravity(Gravity.CENTER);
                caption.setMaxLines(1);
                caption.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(23));
                cp.topMargin = dp(3);
                tile.addView(caption, cp);
                tile.setOnClickListener(v -> openIOS18App(appId));
                row.addView(tile, new LinearLayout.LayoutParams(0, dp(89), 1f));
            }
            int blanks = 4 - Math.min(4, apps.length - start);
            for (int i = 0; i < blanks; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, dp(89), 1f));
            parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void openIosEngine() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(IOS_ENGINE_PACKAGE);
            if (i == null) throw new ActivityNotFoundException();
            startActivity(i);
        } catch (Exception e) {
            showEngineInstallInfo();
        }
    }

    private void showEngineInstallInfo() {
        new AlertDialog.Builder(this).setTitle("Нужен iOS Game Hub")
                .setMessage("Движок touchHLE в Verity собирается отдельным APK через GitHub Actions: открой workflow «Build iOS Game Hub APK», скачай артефакт и установи iOS Game Hub. После этого совместимые IPA можно передавать из этой библиотеки. Это не полноценная iOS и не запуск App Store.")
                .setPositiveButton("Открыть сборку на GitHub", (d, w) -> openUrl("https://github.com/wwuyh631i95g-gif/Verity/actions/workflows/build-ios-game-hub.yml"))
                .setNegativeButton("Закрыть", null).show();
    }

    private void openAppleStorePage() {
        openIOS18App("appstore");
    }

    private void showFirmwarePage() {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "iOS / прошивка", "Импорт IPSW-файла и справочная информация");
        LinearLayout body = verticalBody(addScroll(page));
        addCard(body, "⬇", "Скачать инструкции Apple", "Открыть официальную справку по обновлению iPhone", () ->
                openUrl("https://support.apple.com/guide/iphone/update-ios-iph3e504502/ios"));
        addCard(body, "＋", "Выбрать IPSW", "Добавить файл прошивки в список", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, PICK_IPSW);
        });
        String firmware = prefs.getString("ipsw_name", "");
        addLabel(body, firmware.isEmpty() ? "Файл прошивки пока не выбран." : "Последний выбранный файл: " + firmware, 11, false);
        addLabel(body, "Важно: IPSW — это прошивка для устройств Apple. Обычный Android-лаунчер может выбрать и хранить ссылку на файл, но не может загрузить из него iOS, запустить ядро iOS или открыть настоящий App Store на Honor. Эта страница не выдаёт выбранный файл за установленную систему.", 11, false);
        setContentViewAnimated(root);
    }

    private void openUrl(String address) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address))); }
        catch (Exception e) { toast("Не удалось открыть ссылку."); }
    }

    private void showControlCenter() {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "Пункт управления", "Панель быстрого доступа к настоящим настройкам Android");
        LinearLayout body = verticalBody(addScroll(page));
        addCardRow(body, "◉", "Интернет", "Wi-Fi и мобильная сеть", () -> openSettingsPanel("android.settings.panel.action.INTERNET_CONNECTIVITY", Settings.ACTION_WIFI_SETTINGS),
                "ᛒ", "Bluetooth", "Открыть системные настройки", () -> openSystem(Settings.ACTION_BLUETOOTH_SETTINGS));
        addCardRow(body, "☾", "Звук", "Звук и режимы", () -> openSystem(Settings.ACTION_SOUND_SETTINGS),
                "☼", "Экран", "Яркость и дисплей", () -> openSystem(Settings.ACTION_DISPLAY_SETTINGS));
        addCardRow(body, "✈", "Режим полёта", "Системные настройки сети", () -> openSystem(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
                "⌑", "Уведомления", "Настройки уведомлений", () -> openSystem("android.settings.APP_NOTIFICATION_SETTINGS"));
        addLabel(body, "Громкость мультимедиа", 12, true);
        AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        SeekBar volume = new SeekBar(this);
        if (audio != null) {
            volume.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            volume.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
            volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean u) { if (u) audio.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0); }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
        }
        body.addView(volume, new LinearLayout.LayoutParams(-1, dp(42)));
        addLabel(body, "Системные переключатели остаются под управлением Android. Приложение не меняет защищённые параметры молча.", 10, false);
        setContentViewAnimated(root);
    }

    private void openSettingsPanel(String action, String fallback) {
        try {
            Intent i = new Intent(action);
            startActivity(i);
        } catch (Exception e) { openSystem(fallback); }
    }

    private void openSystem(String action) {
        try { startActivity(new Intent(action)); }
        catch (Exception e) { toast("Этот экран настроек недоступен на данной версии Android."); }
    }

    private void showSettings() {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "Настройки Fusion", "Настройка внешнего вида и подключений");
        LinearLayout body = verticalBody(addScroll(page));
        addCard(body, "⌂", "Установить как главный экран", "Открыть выбор приложения HOME", () -> openSystem("android.settings.HOME_SETTINGS"));
        addCard(body, "◈", "Сменить обои", "Переключить градиент оформления", () -> {
            prefs.edit().putInt("wallpaper", (prefs.getInt("wallpaper", 0) + 1) % 4).apply();
            showSettings();
        });
        addCard(body, "✧", "Подключить Verity AI", "Сохранить личный OpenRouter API-ключ", this::editApiKey);
        addCard(body, "▦", "Показать скрытые приложения", "Вернуть скрытые значки в библиотеку", () -> {
            prefs.edit().remove("hidden_apps").apply();
            loadApps();
            showAppDrawer("");
        });
        addCard(body, "ℹ", "О проекте и совместимости", "Что реально работает в версии 1.0", this::showAbout);
        setContentViewAnimated(root);
    }

    private void showAbout() {
        new AlertDialog.Builder(this).setTitle("Verity Fusion 1.0")
                .setMessage("Это Android-приложение и альтернативный главный экран. Android-приложения запускаются настоящим Android. iOS-файлы можно импортировать и передавать в отдельный touchHLE-компаньон для ограниченного набора старых расшифрованных IPA. IPSW не запускает iOS на Android. App Store здесь представлен только веб-ссылкой. Физические кнопки громкости нельзя переназначить обычным лаунчером.")
                .setPositiveButton("Понятно", null).show();
    }

    private void editApiKey() {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setHint("sk-or-...");
        new AlertDialog.Builder(this).setTitle("Ключ OpenRouter")
                .setMessage("Ключ сохраняется локально в зашифрованном виде Android Keystore. Он отправляется только на OpenRouter при запросе к AI.")
                .setView(field)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String value = field.getText().toString().trim();
                    if (value.isEmpty()) {
                        prefs.edit().remove("ai_key").apply();
                        toast("Ключ удалён.");
                    } else {
                        try {
                            prefs.edit().putString("ai_key", encryptKey(value)).apply();
                            toast("Ключ сохранён.");
                        } catch (Exception e) { toast("Не удалось сохранить ключ в защищённом хранилище."); }
                    }
                }).setNegativeButton("Отмена", null).show();
    }

    private SecretKey getKeystoreKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build());
        return generator.generateKey();
    }

    private String encryptKey(String value) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKeystoreKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        ByteBuffer data = ByteBuffer.allocate(iv.length + encrypted.length);
        data.put(iv);
        data.put(encrypted);
        return Base64.encodeToString(data.array(), Base64.NO_WRAP);
    }

    private String decryptKey() {
        try {
            String encoded = prefs.getString("ai_key", "");
            if (encoded.isEmpty()) return "";
            byte[] data = Base64.decode(encoded, Base64.NO_WRAP);
            ByteBuffer buffer = ByteBuffer.wrap(data);
            byte[] iv = new byte[12];
            buffer.get(iv);
            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getKeystoreKey(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }

    private void showAssistant() {
        homeVisible = false;
        FrameLayout root = newRoot();
        LinearLayout page = newPage(root, "Verity Assistant", "Голосовой помощник и AI-чат");
        LinearLayout body = verticalBody(addScroll(page));
        addLabel(body, "Я могу открыть приложения и настройки Android, показать библиотеки или ответить через подключённый OpenRouter API.", 11, false);
        assistantConversation = text(prefs.getString("assistant_log", "Verity: Привет! Скажи, что открыть, или напиши вопрос."), 12, TEXT, false);
        assistantConversation.setGravity(Gravity.TOP);
        assistantConversation.setPadding(dp(13), dp(12), dp(13), dp(12));
        assistantConversation.setBackground(glass(18, 150));
        body.addView(assistantConversation, new LinearLayout.LayoutParams(-1, dp(220)));

        assistantInput = new EditText(this);
        assistantInput.setSingleLine(false);
        assistantInput.setMinLines(2);
        assistantInput.setTextColor(TEXT);
        assistantInput.setHintTextColor(MUTED);
        assistantInput.setHint("Напиши команду или вопрос Verity…");
        assistantInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        assistantInput.setBackground(glass(16, 155));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(10);
        body.addView(assistantInput, ip);

        addCardRow(body, "➤", "Отправить", "Выполнить команду или спросить AI", this::sendAssistantMessage,
                "🎙", "Голосовой ввод", "Распознать речь системным сервисом", this::startVoiceInput);
        addCard(body, "⌘", "Ключ AI", "Настроить или удалить OpenRouter-ключ", this::editApiKey);
        addCard(body, "⌫", "Очистить историю", "Удалить локальную переписку", () -> {
            prefs.edit().remove("assistant_log").apply();
            showAssistant();
        });
        setContentViewAnimated(root);
    }

    private void sendAssistantMessage() {
        if (assistantInput == null || assistantConversation == null) return;
        String prompt = assistantInput.getText().toString().trim();
        if (prompt.isEmpty()) return;
        assistantInput.setText("");
        appendAssistant("Вы: " + prompt);
        String local = runLocalCommand(prompt);
        if (local != null) {
            appendAssistant("Verity: " + local);
            return;
        }
        String key = decryptKey();
        if (key.isEmpty()) {
            appendAssistant("Verity: Для ответа на свободный вопрос добавь OpenRouter API-ключ в настройках помощника. Локальные команды работают без ключа.");
            return;
        }
        appendAssistant("Verity: Думаю…");
        io.execute(() -> {
            String answer = askOpenRouter(key, prompt);
            runOnUiThread(() -> {
                String current = prefs.getString("assistant_log", "");
                current = current.replace("Verity: Думаю…", "");
                prefs.edit().putString("assistant_log", current).apply();
                assistantConversation.setText(current);
                appendAssistant("Verity: " + answer);
            });
        });
    }

    private void appendAssistant(String line) {
        String old = prefs.getString("assistant_log", "");
        String next = (old + (old.isEmpty() ? "" : "\n\n") + line);
        if (next.length() > 6000) next = next.substring(next.length() - 6000);
        prefs.edit().putString("assistant_log", next).apply();
        if (assistantConversation != null) assistantConversation.setText(next);
    }

    private String runLocalCommand(String prompt) {
        String q = prompt.toLowerCase(Locale.ROOT).trim();
        if (q.contains("батар") || q.contains("battery")) return batteryStatus();
        if (q.contains("приложен") && (q.contains("покажи") || q.contains("открой"))) {
            showAppDrawer("");
            return "Открываю список Android-приложений.";
        }
        if (q.contains("ios") || q.contains("айфон") || q.contains("ipa")) {
            showIosLibrary();
            return "Открываю iOS-библиотеку.";
        }
        if (q.contains("пункт управ") || q.contains("быстр")) {
            showControlCenter();
            return "Открываю пункт управления.";
        }
        if (q.contains("настрой")) {
            showSettings();
            return "Открываю настройки Verity Fusion.";
        }
        if (q.startsWith("открой ") || q.startsWith("open ")) {
            String needle = q.startsWith("открой ") ? q.substring(7).trim() : q.substring(5).trim();
            for (AppEntry entry : visibleApps()) {
                if (entry.label.toLowerCase(Locale.ROOT).contains(needle)
                        || entry.packageName.toLowerCase(Locale.ROOT).contains(needle)) {
                    launchApp(entry);
                    return "Открываю " + entry.label + ".";
                }
            }
            return null;
        }
        if (q.equals("помощь") || q.equals("help")) {
            return "Команды: «открой YouTube», «покажи приложения», «открой iOS», «пункт управления», «настройки», «батарея». Для свободного диалога подключи OpenRouter.";
        }
        return null;
    }

    private String askOpenRouter(String apiKey, String prompt) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL("https://openrouter.ai/api/v1/chat/completions").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("HTTP-Referer", "https://github.com/wwuyh631i95g-gif/Verity");
            connection.setRequestProperty("X-Title", "Verity Fusion");
            JSONObject body = new JSONObject();
            body.put("model", "openai/gpt-4o-mini");
            JSONArray messages = new JSONArray();
            messages.put(new JSONObject().put("role", "system")
                    .put("content", "Ты Verity, помощник внутри Android-лаунчера. Отвечай по-русски, кратко и понятно. Не утверждай, что можешь управлять защищёнными настройками Android или запускать неподдерживаемые iOS-приложения."));
            messages.put(new JSONObject().put("role", "user").put("content", prompt));
            body.put("messages", messages);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            StringBuilder result = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) result.append(line);
            }
            JSONObject json = new JSONObject(result.toString());
            if (code < 200 || code >= 300) return "Ошибка OpenRouter (" + code + "): " + json.optString("error", "проверь ключ и подключение.");
            JSONArray choices = json.optJSONArray("choices");
            if (choices == null || choices.length() == 0) return "AI не вернул ответ.";
            return choices.getJSONObject(0).getJSONObject("message").optString("content", "Пустой ответ.");
        } catch (Exception e) {
            return "Не удалось связаться с OpenRouter. Проверь интернет, ключ и доступность модели.";
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void startVoiceInput() {
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU");
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажи команду для Verity");
            startActivityForResult(intent, VOICE_INPUT);
        } catch (Exception e) {
            toast("На телефоне нет доступного сервиса распознавания речи.");
        }
    }

    private void pickIpsw() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, PICK_IPSW);
    }

    private void pickIpaResult(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { }
        String name = displayName(uri);
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".ipa")) {
            toast("Выбери файл с расширением .ipa.");
            return;
        }
        try {
            JSONArray list = getIpaItems();
            JSONObject item = new JSONObject();
            item.put("name", name);
            item.put("uri", uri.toString());
            list.put(item);
            prefs.edit().putString("ipa_items", list.toString()).apply();
            toast("IPA добавлен в iOS-библиотеку.");
            showIosLibrary();
        } catch (Exception e) {
            toast("Не удалось добавить IPA в библиотеку.");
        }
    }

    private void pickIpswResult(Uri uri) {
        String name = displayName(uri);
        if (name == null) name = "Выбранный файл";
        prefs.edit().putString("ipsw_name", name).putString("ipsw_uri", uri.toString()).apply();
        toast("Файл записан в библиотеку. Он не запускает iOS на Android.");
        showFirmwarePage();
    }

    private String displayName(Uri uri) {
        android.database.Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (col >= 0) return cursor.getString(col);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        String last = uri.getLastPathSegment();
        return last == null ? "" : last;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == PICK_IPA && data.getData() != null) pickIpaResult(data.getData());
        else if (requestCode == PICK_IPSW && data.getData() != null) pickIpswResult(data.getData());
        else if (requestCode == VOICE_INPUT) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty() && assistantInput != null) {
                assistantInput.setText(results.get(0));
                assistantInput.setSelection(assistantInput.length());
            }
        }
    }
}
