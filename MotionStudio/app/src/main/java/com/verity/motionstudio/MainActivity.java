package com.verity.motionstudio;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "motion_studio_settings";
    private static final int BG = Color.rgb(11, 16, 32);
    private static final int CARD = Color.rgb(19, 28, 46);
    private static final int CARD_LIGHT = Color.rgb(26, 37, 59);
    private static final int TEXT = Color.rgb(242, 246, 252);
    private static final int MUTED = Color.rgb(156, 170, 192);
    private static final int ACCENT = Color.rgb(120, 230, 207);
    private static final int BLUE = Color.rgb(143, 164, 255);

    private SharedPreferences prefs;
    private LinearLayout root;
    private FrameLayout content;
    private int tab = 0;
    private String selectedPreset = "classic";
    private int previewSpeed = 260;
    private int previewSpring = 24;
    private LinearLayout previewCard;
    private TextView speedValue;
    private TextView springValue;

    private static final String[][] PRESETS = {
            {"classic", "Классика", "Сбалансированное открытие"},
            {"quick", "Быстрая", "Короткий и лёгкий переход"},
            {"elegant", "Элегантная", "Мягкое плавное появление"},
            {"bouncy", "Пружинная", "Заметный упругий отскок"},
            {"jelly", "Желейная", "Более выраженная мягкая отдача"},
            {"snappy", "Резкая", "Очень коротко и чётко"},
            {"smooth", "Плавная", "Ровное движение без отскока"},
            {"instant", "Мгновенная", "Почти без анимации"},
            {"custom", "Своя настройка", "Настрой скорость и упругость сам"}
    };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        selectedPreset = prefs.getString("preset", "classic");
        previewSpeed = prefs.getInt("speed", 260);
        previewSpring = prefs.getInt("spring", 24);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);

        buildShell();
        showContent();
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(10), dp(16), dp(8));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        TextView mark = new TextView(this);
        mark.setText("M");
        mark.setTextColor(BG);
        mark.setTextSize(21);
        mark.setTypeface(Typeface.DEFAULT_BOLD);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(background(ACCENT, 16));
        header.addView(mark, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(11), 0, 0, 0);
        TextView title = text("Motion Studio", 20, TEXT, true);
        TextView subtitle = text("АНИМАЦИИ ДЛЯ HONOR X8b", 9, MUTED, true);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView version = text("v1.0", 11, ACCENT, true);
        version.setPadding(dp(10), dp(7), dp(10), dp(7));
        version.setBackground(background(CARD, 20));
        header.addView(version);
        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));

        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(35, 47, 69));
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dividerLp.topMargin = dp(8);
        dividerLp.bottomMargin = dp(8);
        root.addView(divider, dividerLp);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout navigation = new LinearLayout(this);
        navigation.setOrientation(LinearLayout.HORIZONTAL);
        navigation.setGravity(Gravity.CENTER);
        navigation.setPadding(0, dp(8), 0, 0);
        String[] tabs = {"Приложения", "Анимации", "Настройки"};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            TextView item = text(tabs[i], 11, i == tab ? BG : MUTED, true);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(5), dp(12), dp(5), dp(12));
            item.setBackground(background(i == tab ? ACCENT : CARD, 15));
            LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            itemLp.setMargins(dp(3), 0, dp(3), 0);
            navigation.addView(item, itemLp);
            item.setOnClickListener(v -> {
                tab = index;
                buildShell();
                showContent();
            });
        }
        root.addView(navigation, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
    }

    private void showContent() {
        content.removeAllViews();
        View page;
        if (tab == 1) page = buildAnimationsPage();
        else if (tab == 2) page = buildSettingsPage();
        else page = buildAppsPage();
        content.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View buildAppsPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = pageColumn();
        scroll.addView(page);

        page.addView(text("Твои приложения", 22, TEXT, true));
        addSpace(page, 5);
        page.addView(text("Открывай программы отсюда — Motion Studio добавит выбранный переход.", 13, MUTED, false));
        addSpace(page, 14);

        LinearLayout current = card();
        current.setOrientation(LinearLayout.HORIZONTAL);
        current.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout currentText = new LinearLayout(this);
        currentText.setOrientation(LinearLayout.VERTICAL);
        currentText.addView(text("Сейчас выбран эффект", 11, MUTED, false));
        currentText.addView(text(presetName(selectedPreset), 16, ACCENT, true));
        current.addView(currentText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView edit = text("Изменить  ›", 12, BLUE, true);
        current.addView(edit);
        current.setOnClickListener(v -> {
            tab = 1;
            buildShell();
            showContent();
        });
        page.addView(current);
        addSpace(page, 17);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text("Установленные приложения", 16, TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = text("Обновить", 11, BLUE, true);
        row.addView(refresh);
        page.addView(row);
        refresh.setOnClickListener(v -> {
            tab = 0;
            buildShell();
            showContent();
            Toast.makeText(this, "Список обновлён", Toast.LENGTH_SHORT).show();
        });
        addSpace(page, 8);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        grid.setUseDefaultMargins(false);
        List<ResolveInfo> apps = getLaunchableApps();
        PackageManager pm = getPackageManager();
        int visible = 0;
        for (ResolveInfo info : apps) {
            if (info.activityInfo == null || !info.activityInfo.enabled) continue;
            if (getPackageName().equals(info.activityInfo.packageName)) continue;
            LinearLayout appCard = new LinearLayout(this);
            appCard.setOrientation(LinearLayout.VERTICAL);
            appCard.setGravity(Gravity.CENTER);
            appCard.setPadding(dp(3), dp(8), dp(3), dp(7));
            appCard.setBackground(background(CARD, 18));

            ImageView icon = new ImageView(this);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            try {
                Drawable drawable = info.loadIcon(pm);
                icon.setImageDrawable(drawable);
            } catch (Exception ignored) { }
            appCard.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

            String label;
            try { label = info.loadLabel(pm).toString(); }
            catch (Exception e) { label = info.activityInfo.packageName; }
            TextView name = text(label, 10, TEXT, false);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(30));
            nameLp.topMargin = dp(5);
            appCard.addView(name, nameLp);

            final ResolveInfo selected = info;
            appCard.setOnClickListener(v -> launchApp(selected, appCard));
            GridLayout.LayoutParams cell = new GridLayout.LayoutParams(
                    GridLayout.spec(visible / 4), GridLayout.spec(visible % 4, 1f));
            cell.width = 0;
            cell.height = dp(102);
            cell.setMargins(dp(3), dp(3), dp(3), dp(3));
            grid.addView(appCard, cell);
            visible++;
        }
        if (visible == 0) {
            page.addView(text("Не удалось получить список приложений. Открой настройки и проверь, что Motion Studio назначена главным экраном.", 13, MUTED, false));
        } else {
            page.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        addSpace(page, 12);
        page.addView(text("Подсказка: назначь Motion Studio главным экраном в разделе «Настройки», чтобы эта сетка открывалась при нажатии кнопки «Домой».", 11, MUTED, false));
        return scroll;
    }

    private List<ResolveInfo> getLaunchableApps() {
        Intent query = new Intent(Intent.ACTION_MAIN);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> result = getPackageManager().queryIntentActivities(query, 0);
        Collections.sort(result, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo a, ResolveInfo b) {
                String first = a.loadLabel(getPackageManager()).toString();
                String second = b.loadLabel(getPackageManager()).toString();
                return first.compareToIgnoreCase(second);
            }
        });
        return result;
    }

    private void launchApp(ResolveInfo info, View tile) {
        tile.animate().cancel();
        tile.animate().scaleX(0.94f).scaleY(0.94f).setDuration(85)
                .setInterpolator(new DecelerateInterpolator()).withEndAction(() -> {
                    tile.animate().scaleX(1f).scaleY(1f).setDuration(90).start();
                    try {
                        Intent launch = new Intent(Intent.ACTION_MAIN);
                        launch.addCategory(Intent.CATEGORY_LAUNCHER);
                        launch.setComponent(new ComponentName(
                                info.activityInfo.packageName, info.activityInfo.name));
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ActivityOptions options = ActivityOptions.makeCustomAnimation(
                                this, enterAnimation(), R.anim.motion_exit);
                        startActivity(launch, options.toBundle());
                    } catch (Exception e) {
                        Toast.makeText(this, "Не получилось открыть приложение", Toast.LENGTH_SHORT).show();
                    }
                }).start();
    }

    private View buildAnimationsPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = pageColumn();
        scroll.addView(page);

        page.addView(text("Настройка анимаций", 22, TEXT, true));
        addSpace(page, 5);
        page.addView(text("Выбери, как приложения будут появляться при запуске из Motion Studio.", 13, MUTED, false));
        addSpace(page, 14);

        for (String[] preset : PRESETS) {
            LinearLayout item = card();
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(text(preset[1], 15, TEXT, true));
            info.addView(text(preset[2], 11, MUTED, false));
            item.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            boolean active = selectedPreset.equals(preset[0]);
            TextView state = text(active ? "✓ ВЫБРАНО" : "Выбрать", 10, active ? ACCENT : BLUE, true);
            item.addView(state);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(65));
            lp.bottomMargin = dp(7);
            page.addView(item, lp);
            item.setOnClickListener(v -> {
                selectedPreset = preset[0];
                prefs.edit().putString("preset", selectedPreset).apply();
                showContent();
            });
        }

        addSpace(page, 8);
        LinearLayout custom = card();
        custom.setOrientation(LinearLayout.VERTICAL);
        custom.addView(text("Своя настройка", 17, TEXT, true));
        addSpace(custom, 4);
        custom.addView(text("Выбери «Своя настройка», чтобы применить свои скорость и упругость при запуске приложений из этой сетки. Для запуска используется ближайшая ступень, а предпросмотр показывает точное значение.", 11, MUTED, false));
        addSpace(custom, 13);

        LinearLayout speedHeader = new LinearLayout(this);
        speedHeader.setGravity(Gravity.CENTER_VERTICAL);
        speedHeader.addView(text("Длительность", 13, TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        speedValue = text(previewSpeed + " мс", 12, ACCENT, true);
        speedHeader.addView(speedValue);
        custom.addView(speedHeader);

        SeekBar speedBar = new SeekBar(this);
        speedBar.setMax(470);
        speedBar.setProgress(Math.max(0, Math.min(470, previewSpeed - 80)));
        speedBar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        speedBar.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        custom.addView(speedBar);
        speedBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                previewSpeed = value + 80;
                speedValue.setText(previewSpeed + " мс");
                prefs.edit().putInt("speed", previewSpeed).apply();
                if (fromUser) {
                    selectedPreset = "custom";
                    prefs.edit().putString("preset", selectedPreset).apply();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });

        addSpace(custom, 10);
        LinearLayout springHeader = new LinearLayout(this);
        springHeader.setGravity(Gravity.CENTER_VERTICAL);
        springHeader.addView(text("Упругость", 13, TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        springValue = text(previewSpring + "%", 12, ACCENT, true);
        springHeader.addView(springValue);
        custom.addView(springHeader);

        SeekBar springBar = new SeekBar(this);
        springBar.setMax(100);
        springBar.setProgress(previewSpring);
        springBar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        springBar.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        custom.addView(springBar);
        custom.addView(text("0–19: без отскока  •  20–59: мягко  •  60–100: пружинно", 10, MUTED, false));
        springBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                previewSpring = value;
                springValue.setText(previewSpring + "%");
                prefs.edit().putInt("spring", previewSpring).apply();
                if (fromUser) {
                    selectedPreset = "custom";
                    prefs.edit().putString("preset", selectedPreset).apply();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });

        addSpace(custom, 10);
        previewCard = new LinearLayout(this);
        previewCard.setGravity(Gravity.CENTER);
        previewCard.setOrientation(LinearLayout.VERTICAL);
        previewCard.setPadding(dp(12), dp(16), dp(12), dp(16));
        previewCard.setBackground(background(CARD_LIGHT, 18));
        TextView demoMark = text("M", 28, ACCENT, true);
        demoMark.setGravity(Gravity.CENTER);
        demoMark.setBackground(background(BG, 18));
        previewCard.addView(demoMark, new LinearLayout.LayoutParams(dp(58), dp(58)));
        TextView demoLabel = text("ПРЕДПРОСМОТР", 10, MUTED, true);
        LinearLayout.LayoutParams demoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        demoLp.topMargin = dp(8);
        previewCard.addView(demoLabel, demoLp);
        custom.addView(previewCard, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(112)));

        Button previewButton = button("Проверить анимацию");
        LinearLayout.LayoutParams buttonLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        buttonLp.topMargin = dp(12);
        custom.addView(previewButton, buttonLp);
        previewButton.setOnClickListener(v -> playPreview());

        page.addView(custom);
        addSpace(page, 12);
        page.addView(text("Готовые профили и режим «Своя настройка» применяются при запуске приложений из вкладки «Приложения».", 11, MUTED, false));
        return scroll;
    }

    private void playPreview() {
        if (previewCard == null) return;
        previewCard.animate().cancel();
        float overshoot = 1.0f + (previewSpring / 500.0f);
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(previewSpeed);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(value -> {
            float t = (float) value.getAnimatedValue();
            float scale;
            if (t < 0.68f) {
                float p = t / 0.68f;
                scale = 0.86f + (overshoot - 0.86f) * p;
            } else {
                float p = (t - 0.68f) / 0.32f;
                scale = overshoot + (1f - overshoot) * p;
            }
            previewCard.setScaleX(scale);
            previewCard.setScaleY(scale);
            previewCard.setAlpha(0.72f + 0.28f * Math.min(1f, t * 1.8f));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (previewCard != null) {
                    previewCard.setScaleX(1f);
                    previewCard.setScaleY(1f);
                    previewCard.setAlpha(1f);
                }
            }
        });
        animator.start();
    }

    private View buildSettingsPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = pageColumn();
        scroll.addView(page);

        page.addView(text("Настройки", 22, TEXT, true));
        addSpace(page, 6);
        page.addView(text("Подключи Motion Studio как домашний экран, чтобы открывать приложения через выбранные эффекты.", 13, MUTED, false));
        addSpace(page, 15);

        LinearLayout launcherCard = card();
        launcherCard.setOrientation(LinearLayout.VERTICAL);
        launcherCard.addView(text("Главный экран телефона", 17, TEXT, true));
        addSpace(launcherCard, 6);
        launcherCard.addView(text("Android попросит выбрать приложение для кнопки «Домой». Выбери Motion Studio и подтверди действие.", 12, MUTED, false));
        Button homeButton = button("Выбрать Motion Studio");
        LinearLayout.LayoutParams homeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        homeLp.topMargin = dp(13);
        launcherCard.addView(homeButton, homeLp);
        homeButton.setOnClickListener(v -> openHomeSettings());
        page.addView(launcherCard);

        addSpace(page, 12);
        LinearLayout about = card();
        about.setOrientation(LinearLayout.VERTICAL);
        about.addView(text("Что приложение может менять", 16, TEXT, true));
        addSpace(about, 7);
        about.addView(text("• Переход открытия для приложений, которые запускаются из собственной сетки Motion Studio.\n• Стиль открытия можно выбрать из восьми готовых профилей.\n• Есть настройка и проверка скорости/упругости в предпросмотре.", 12, MUTED, false));
        addSpace(about, 12);
        about.addView(text("Важное ограничение Android", 14, ACCENT, true));
        addSpace(about, 5);
        about.addView(text("Обычное приложение без root-доступа не может заменить анимации всей оболочки Honor или изменить запуск приложений из другого лаунчера. Поэтому Motion Studio работает как дополнительный главный экран: эффекты применяются к запускам из его сетки. Системные окна и уведомления не затрагиваются.", 12, MUTED, false));
        page.addView(about);

        addSpace(page, 12);
        Button reset = button("Сбросить настройки");
        reset.setBackground(background(CARD_LIGHT, 15));
        reset.setTextColor(TEXT);
        page.addView(reset, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        reset.setOnClickListener(v -> {
            prefs.edit().clear().apply();
            selectedPreset = "classic";
            previewSpeed = 260;
            previewSpring = 24;
            showContent();
            Toast.makeText(this, "Настройки сброшены", Toast.LENGTH_SHORT).show();
        });
        addSpace(page, 16);
        page.addView(text("Motion Studio • Verity • Android 14+", 10, MUTED, false));
        return scroll;
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
                Toast.makeText(this, "Открой системные настройки Android", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private int enterAnimation() {
        switch (selectedPreset) {
            case "quick": return R.anim.motion_quick_enter;
            case "elegant": return R.anim.motion_elegant_enter;
            case "bouncy": return R.anim.motion_bouncy_enter;
            case "jelly": return R.anim.motion_jelly_enter;
            case "snappy": return R.anim.motion_snappy_enter;
            case "smooth": return R.anim.motion_smooth_enter;
            case "instant": return R.anim.motion_instant_enter;
            case "custom": return customEnterAnimation();
            default: return R.anim.motion_classic_enter;
        }
    }

    private int customEnterAnimation() {
        int durationIndex = Math.round(((previewSpeed - 80) / 470.0f) * 6.0f);
        durationIndex = Math.max(0, Math.min(6, durationIndex));
        int springIndex = previewSpring < 20 ? 0 : (previewSpring < 60 ? 1 : 2);
        String resourceName = "motion_custom_speed" + durationIndex + "_spring" + springIndex;
        int animationId = getResources().getIdentifier(resourceName, "anim", getPackageName());
        return animationId != 0 ? animationId : R.anim.motion_classic_enter;
    }

    private String presetName(String id) {
        for (String[] preset : PRESETS) if (preset[0].equals(id)) return preset[1];
        if ("custom".equals(id)) return "Своя настройка";
        return "Классика";
    }

    private LinearLayout pageColumn() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(1), dp(7), dp(1), dp(18));
        return column;
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(13), dp(14), dp(13));
        box.setBackground(background(CARD, 18));
        return box;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(BG);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(background(ACCENT, 15));
        b.setPadding(dp(10), 0, dp(10), 0);
        return b;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setIncludeFontPadding(true);
        return t;
    }

    private GradientDrawable background(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private void addSpace(LinearLayout parent, int heightDp) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onBackPressed() {
        if (tab != 0) {
            tab = 0;
            buildShell();
            showContent();
        } else {
            super.onBackPressed();
        }
    }
}
