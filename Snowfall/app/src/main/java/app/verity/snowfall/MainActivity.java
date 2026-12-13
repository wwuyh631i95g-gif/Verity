package app.verity.snowfall;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.provider.Settings.Secure;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    public static final String PREFS = "snowfall_settings";
    private SharedPreferences preferences;
    private Switch masterSwitch;
    private TextView overlayStatus;
    private TextView accessibilityStatus;
    private TextView intensityStatus;
    private int selectedIntensity = 1;

    private final int white = 0xfff6f7ff;
    private final int muted = 0xffb7bacb;
    private final int accent = 0xff83c7ff;
    private final int cardColor = 0xe91a1c2a;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        selectedIntensity = preferences.getInt("intensity", 1);
        buildScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionStatus();
        if (masterSwitch != null) {
            masterSwitch.setOnCheckedChangeListener(null);
            boolean shouldRun = preferences.getBoolean("enabled", false);
            masterSwitch.setChecked(shouldRun);
            masterSwitch.setOnCheckedChangeListener(masterListener);
            if (shouldRun && Settings.canDrawOverlays(this)) {
                startForegroundServiceCompat(new Intent(this, SnowOverlayService.class));
            }
        }
    }

    private void buildScreen() {
        getWindow().setStatusBarColor(0xff100f20);
        getWindow().setNavigationBarColor(0xff080914);
        getWindow().getDecorView().setSystemUiVisibility(0);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(30));
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] { 0xff21183b, 0xff111323, 0xff070811 }));
        scroll.addView(page);
        setContentView(scroll);

        TextView title = text("❄  Снег", 32, white, true);
        page.addView(title);
        TextView subtitle = text("Зимняя физика поверх Android", 14, muted, false);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
        subParams.bottomMargin = dp(18);
        page.addView(subtitle, subParams);

        LinearLayout intro = card();
        intro.addView(text("СНЕГОПАД ПОВЕРХ ВСЕГО ЭКРАНА", 12, accent, true));
        TextView introText = text(
                "Снежинки падают поверх приложений. Когда они касаются значков, виджетов и картинок файлов, на них постепенно нарастает мягкая снежная шапка. Снег остаётся на месте, пока ты пользуешься телефоном.",
                15, white, false);
        introText.setLineSpacing(dp(3), 1f);
        addTop(intro, introText, 8);
        page.addView(intro, cardParams());

        LinearLayout masterCard = card();
        masterCard.addView(text("СНЕГОПАД", 12, accent, true));
        masterSwitch = new Switch(this);
        masterSwitch.setText("Включить снег на экране");
        masterSwitch.setTextColor(white);
        masterSwitch.setTextSize(17);
        masterSwitch.setPadding(0, dp(8), 0, dp(5));
        masterSwitch.setChecked(preferences.getBoolean("enabled", false));
        masterSwitch.setOnCheckedChangeListener(masterListener);
        addTop(masterCard, masterSwitch, 4);
        overlayStatus = text("", 12, muted, false);
        addTop(masterCard, overlayStatus, 3);
        page.addView(masterCard, cardParams());

        LinearLayout intensityCard = card();
        intensityCard.addView(text("СИЛА СНЕГОПАДА", 12, accent, true));
        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = { "Лёгкий", "Обычный", "Метель" };
        for (int i = 0; i < labels.length; i++) {
            final int value = i;
            Button choice = button(labels[i], i == selectedIntensity);
            LinearLayout.LayoutParams choiceParams = new LinearLayout.LayoutParams(0, dp(46), 1f);
            choiceParams.topMargin = dp(10);
            choiceParams.rightMargin = i == 2 ? 0 : dp(6);
            choices.addView(choice, choiceParams);
            choice.setOnClickListener(v -> {
                selectedIntensity = value;
                preferences.edit().putInt("intensity", value).apply();
                updateIntensityButtons(choices, labels);
                refreshOverlay();
            });
        }
        intensityCard.addView(choices);
        intensityStatus = text("Сейчас: " + labels[selectedIntensity], 12, muted, false);
        addTop(intensityCard, intensityStatus, 8);
        page.addView(intensityCard, cardParams());

        LinearLayout effects = card();
        effects.addView(text("ЭФФЕКТЫ", 12, accent, true));
        addEffectSwitch(effects, "Сугробы на значках", "drifts", true,
                "Снег собирается на верхних краях иконок и файлов.");
        addEffectSwitch(effects, "Мерцающая гирлянда", "garland", true,
                "Цветные огоньки мягко пульсируют сверху экрана.");
        addEffectSwitch(effects, "Снегоуборщик", "plow", false,
                "Маленькая машинка иногда очищает нижний ряд от снега.");
        addEffectSwitch(effects, "Снеговик", "snowman", true,
                "Появляется маленький снеговик у нижнего края.");
        page.addView(effects, cardParams());

        LinearLayout permissions = card();
        permissions.addView(text("ЧТО НУЖНО РАЗРЕШИТЬ", 12, accent, true));
        Button overlayButton = button("Разрешить показ поверх приложений", true);
        addTop(permissions, overlayButton, 10);
        overlayButton.setOnClickListener(v -> requestOverlayPermission());
        Button accessibilityButton = button("Закрепить снег на иконках и файлах", false);
        addTop(permissions, accessibilityButton, 8);
        accessibilityButton.setOnClickListener(v -> {
            Toast.makeText(this,
                    "В настройках специальных возможностей включи «Снег — закрепление на значках».",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });
        accessibilityStatus = text("", 12, muted, false);
        addTop(permissions, accessibilityStatus, 8);
        TextView privacy = text(
                "Закрепление использует специальную возможность Android: приложение получает только положение и тип изображения на экране. Текст, названия файлов и содержимое полей не читаются; нажатия не выполняются; интернет-доступа у приложения нет.",
                12, muted, false);
        privacy.setLineSpacing(dp(2), 1f);
        addTop(permissions, privacy, 7);
        page.addView(permissions, cardParams());

        Button clearButton = button("Очистить весь накопившийся снег", false);
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(-1, dp(48));
        clearParams.topMargin = dp(2);
        page.addView(clearButton, clearParams);
        clearButton.setOnClickListener(v -> {
            preferences.edit().putString("caps_state", "[]").apply();
            Intent clear = new Intent(this, SnowOverlayService.class);
            clear.setAction(SnowOverlayService.ACTION_CLEAR);
            if (preferences.getBoolean("enabled", false) && Settings.canDrawOverlays(this)) {
                startForegroundServiceCompat(clear);
            }
            Toast.makeText(this, "Снег очищен", Toast.LENGTH_SHORT).show();
        });

        TextView note = text(
                "Важно: для настоящего оседания на значках нужно один раз включить службу закрепления в специальных возможностях. Без неё остаётся обычный снегопад поверх экрана. Защищённые системные окна и экран блокировки Android может не разрешить перекрывать.",
                12, muted, false);
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(14);
        page.addView(note, noteParams);

        updatePermissionStatus();
    }

    private final CompoundButton.OnCheckedChangeListener masterListener =
            this::handleMasterChanged;

    private void handleMasterChanged(CompoundButton button, boolean checked) {
        if (checked && !Settings.canDrawOverlays(this)) {
            button.setOnCheckedChangeListener(null);
            button.setChecked(false);
            button.setOnCheckedChangeListener(masterListener);
            requestOverlayPermission();
            return;
        }
        preferences.edit().putBoolean("enabled", checked).apply();
        if (checked) {
            startForegroundServiceCompat(new Intent(this, SnowOverlayService.class));
            Toast.makeText(this, "Снегопад включён ❄", Toast.LENGTH_SHORT).show();
        } else {
            stopService(new Intent(this, SnowOverlayService.class));
        }
        updatePermissionStatus();
    }

    private void addEffectSwitch(LinearLayout parent, String title, String key,
                                 boolean defaultValue, String explanation) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = text(title, 15, white, false);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch toggle = new Switch(this);
        toggle.setChecked(preferences.getBoolean(key, defaultValue));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(key, checked).apply();
            refreshOverlay();
        });
        row.addView(toggle);
        addTop(parent, row, 12);
        TextView hint = text(explanation, 11, muted, false);
        addTop(parent, hint, 2);
    }

    private void updateIntensityButtons(LinearLayout choices, String[] labels) {
        for (int i = 0; i < choices.getChildCount(); i++) {
            View view = choices.getChildAt(i);
            if (view instanceof Button) {
                Button b = (Button) view;
                b.setBackground(round(selectedIntensity == i ? 0xff3d6c93 : 0xff303141,
                        dp(14), 0x665c7794));
                b.setTextColor(white);
            }
        }
        if (intensityStatus != null) intensityStatus.setText("Сейчас: " + labels[selectedIntensity]);
    }

    private void updatePermissionStatus() {
        if (overlayStatus != null) {
            boolean allowed = Settings.canDrawOverlays(this);
            overlayStatus.setText(allowed
                    ? "✓ Показ поверх приложений разрешён"
                    : "Нужно разрешить отображение поверх других приложений.");
        }
        if (accessibilityStatus != null) {
            accessibilityStatus.setText(isSnowAccessibilityEnabled()
                    ? "✓ Закрепление на значках включено"
                    : "Не включено — без этой службы снег не сможет узнавать расположение иконок.");
        }
    }

    private boolean isSnowAccessibilityEnabled() {
        String enabled = Secure.getString(getContentResolver(), Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        String ours = new ComponentName(this, SnowAccessibilityService.class)
                .flattenToString();
        return enabled.toLowerCase(java.util.Locale.ROOT)
                .contains(ours.toLowerCase(java.util.Locale.ROOT));
    }

    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Throwable ignored) {
                Toast.makeText(this, "Открой настройки приложений и разреши «Поверх других окон».",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void refreshOverlay() {
        if (!preferences.getBoolean("enabled", false) || !Settings.canDrawOverlays(this)) return;
        Intent intent = new Intent(this, SnowOverlayService.class);
        intent.setAction(SnowOverlayService.ACTION_REFRESH);
        startForegroundServiceCompat(intent);
    }

    private void startForegroundServiceCompat(Intent intent) {
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
        else startService(intent);
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16), dp(16), dp(16), dp(16));
        layout.setBackground(round(cardColor, dp(20), 0x334f536c));
        return layout;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(14);
        return params;
    }

    private void addTop(LinearLayout parent, View child, int marginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(marginDp);
        parent.addView(child, params);
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String value, boolean primary) {
        Button b = new Button(this);
        b.setText(value);
        b.setTransformationMethod(null);
        b.setTextSize(14);
        b.setTextColor(white);
        b.setBackground(round(primary ? 0xff315c83 : 0xff303141,
                dp(14), 0x665c7794));
        return b;
    }

    private GradientDrawable round(int color, float radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
