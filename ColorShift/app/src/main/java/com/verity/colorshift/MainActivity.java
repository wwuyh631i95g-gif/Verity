package com.verity.colorshift;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 8101;
    private static final int REQUEST_CAPTURE = 8102;
    private static final int REQUEST_IMAGE = 8103;
    private static final String PREFS = "colorshift_settings";

    private static final ColorPreset[] PRESETS = new ColorPreset[]{
            new ColorPreset("Красный", 0f, 0xFFE53935),
            new ColorPreset("Оранж.", 30f, 0xFFFF8A32),
            new ColorPreset("Жёлтый", 55f, 0xFFFFD740),
            new ColorPreset("Зелёный", 125f, 0xFF43B96B),
            new ColorPreset("Бирюза", 180f, 0xFF22C8C8),
            new ColorPreset("Синий", 220f, 0xFF3478F6),
            new ColorPreset("Фиолет.", 275f, 0xFF9A63E8),
            new ColorPreset("Розовый", 330f, 0xFFEF62B5)
    };

    private SharedPreferences prefs;
    private LinearLayout rootLayout;
    private float sourceHue = 0f;
    private float targetHue = 220f;
    private float tolerance = 35f;
    private float textureStrength = 0.7f;
    private boolean textureEnabled = true;

    private final List<TextView> sourceSwatches = new ArrayList<>();
    private final List<TextView> targetSwatches = new ArrayList<>();
    private TextureCanvasView textureCanvas;
    private SeekBar toleranceSeek;
    private SeekBar brushSeek;
    private SeekBar strengthSeek;
    private TextView toleranceLabel;
    private TextView brushLabel;
    private TextView strengthLabel;
    private CheckBox textureCheck;
    private ImageView imagePreview;
    private TextView imageStatus;
    private Bitmap originalBitmap;
    private Bitmap processedBitmap;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF080D19);
        getWindow().setNavigationBarColor(0xFF080D19);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        sourceHue = prefs.getFloat("source_hue", 0f);
        targetHue = prefs.getFloat("target_hue", 220f);
        tolerance = prefs.getFloat("tolerance", 35f);
        textureStrength = prefs.getFloat("texture_strength", 0.7f);
        textureEnabled = prefs.getBoolean("texture_enabled", true);

        buildScreen();
        refreshSwatches();
        syncPreferences();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF080D19);

        LinearLayout root = new LinearLayout(this);
        rootLayout = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(30));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("VERITY LAB  /  ANDROID 14", 10, 0xFF81CFFF, true);
        eyebrow.setLetterSpacing(0.16f);
        root.addView(eyebrow);

        TextView title = text("ColorShift", 34, Color.WHITE, true);
        title.setPadding(0, dp(4), 0, dp(3));
        root.addView(title);
        root.addView(text("Меняй оттенки на экране и рисуй собственные текстуры для выбранного цвета.", 14, 0xFFB8C6E2, false));

        LinearLayout colorCard = card("01  /  ПЕРЕКРАСКА", "Какой цвет заменить?");
        addText(colorCard, "Выбери исходный оттенок, который нужно найти в изображении или на экране.", 12, 0xFFACBAD7, false);
        addSwatchRow(colorCard, true);
        addText(colorCard, "На какой цвет заменить?", 14, Color.WHITE, true);
        addSwatchRow(colorCard, false);

        toleranceLabel = text("Точность поиска: " + Math.round(tolerance) + "°", 12, 0xFFD0DAEF, true);
        toleranceLabel.setPadding(0, dp(14), 0, dp(3));
        colorCard.addView(toleranceLabel);
        toleranceSeek = new SeekBar(this);
        toleranceSeek.setMax(90);
        toleranceSeek.setProgress(Math.round(tolerance));
        toleranceSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tolerance = Math.max(1, progress);
                toleranceLabel.setText("Точность поиска: " + Math.round(tolerance) + "°");
                syncPreferences();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        colorCard.addView(toleranceSeek);
        addText(colorCard, "Малое значение меняет только близкие оттенки. Большое значение захватывает больше похожих цветов.", 11, 0xFF8999BA, false);

        LinearLayout textureCard = card("02  /  СВОЯ ТЕКСТУРА", "Нарисуй узор");
        addText(textureCard, "Рисунок будет повторяться внутри участков, где найден исходный цвет. Прозрачный фон оставляет остальной цвет нетронутым.", 12, 0xFFACBAD7, false);
        textureCanvas = new TextureCanvasView(this);
        LinearLayout.LayoutParams canvasParams = new LinearLayout.LayoutParams(-1, dp(190));
        canvasParams.topMargin = dp(12);
        textureCard.addView(textureCanvas, canvasParams);
        loadSavedTexture();

        addText(textureCard, "Цвет кисти", 12, 0xFFD0DAEF, true);
        addBrushPalette(textureCard);

        brushLabel = text("Размер кисти: 12", 12, 0xFFD0DAEF, true);
        brushLabel.setPadding(0, dp(10), 0, 0);
        textureCard.addView(brushLabel);
        brushSeek = new SeekBar(this);
        brushSeek.setMax(30);
        brushSeek.setProgress(10);
        brushSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int size = progress + 2;
                textureCanvas.setBrushSize(size);
                brushLabel.setText("Размер кисти: " + size);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        textureCard.addView(brushSeek);

        LinearLayout textureActions = new LinearLayout(this);
        textureActions.setOrientation(LinearLayout.HORIZONTAL);
        TextView clearTexture = smallButton("Очистить");
        clearTexture.setOnClickListener(v -> textureCanvas.clearTexture());
        TextView saveTexture = smallButton("Сохранить текстуру");
        saveTexture.setOnClickListener(v -> saveTexture());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(46), 1f);
        half.rightMargin = dp(6);
        textureActions.addView(clearTexture, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        half2.leftMargin = dp(6);
        textureActions.addView(saveTexture, half2);
        textureCard.addView(textureActions, topSpace(8));

        textureCheck = new CheckBox(this);
        textureCheck.setText("Накладывать мой рисунок на заменяемый цвет");
        textureCheck.setTextColor(Color.WHITE);
        textureCheck.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF65C8FF));
        textureCheck.setChecked(textureEnabled);
        textureCheck.setOnCheckedChangeListener((buttonView, isChecked) -> {
            textureEnabled = isChecked;
            syncPreferences();
        });
        textureCard.addView(textureCheck, topSpace(8));

        strengthLabel = text("Сила текстуры: " + Math.round(textureStrength * 100f) + "%", 12, 0xFFD0DAEF, true);
        strengthLabel.setPadding(0, dp(8), 0, 0);
        textureCard.addView(strengthLabel);
        strengthSeek = new SeekBar(this);
        strengthSeek.setMax(100);
        strengthSeek.setProgress(Math.round(textureStrength * 100f));
        strengthSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                textureStrength = progress / 100f;
                strengthLabel.setText("Сила текстуры: " + progress + "%");
                syncPreferences();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        textureCard.addView(strengthSeek);

        LinearLayout liveCard = card("03  /  ПОВЕРХ ПРИЛОЖЕНИЙ", "Живой экран");
        addText(liveCard, "Фильтр захватывает изображение экрана Android, перекрашивает выбранный оттенок и показывает результат поверх игры или приложения. Касания проходят к приложению под фильтром.", 12, 0xFFACBAD7, false);
        TextView startFilter = primaryButton("Включить фильтр поверх приложений");
        startFilter.setOnClickListener(v -> requestLiveFilter());
        liveCard.addView(startFilter, topSpace(12));
        TextView stopFilter = smallButton("Выключить фильтр");
        stopFilter.setOnClickListener(v -> stopLiveFilter());
        liveCard.addView(stopFilter, topSpace(7));
        addText(liveCard, "Нужны два системных разрешения: показ поверх окон и захват экрана. Android показывает запрос на захват каждый раз. В этом режиме возможна небольшая задержка; защищённое видео и некоторые системные элементы могут не перекрашиваться.", 11, 0xFF8999BA, false);

        LinearLayout photoCard = card("04  /  ПРОВЕРКА НА КАРТИНКЕ", "Студия изображений");
        addText(photoCard, "Импортируй фото или скриншот, посмотри результат без задержки живого режима и сохрани готовую картинку.", 12, 0xFFACBAD7, false);
        TextView chooseImage = primaryButton("Выбрать фото или скриншот");
        chooseImage.setOnClickListener(v -> chooseImage());
        photoCard.addView(chooseImage, topSpace(10));

        imagePreview = new ImageView(this);
        imagePreview.setAdjustViewBounds(true);
        imagePreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imagePreview.setBackground(round(0xFF111B2E, 0xFF354767, 14));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(230));
        previewParams.topMargin = dp(10);
        photoCard.addView(imagePreview, previewParams);

        imageStatus = text("Изображение ещё не выбрано", 11, 0xFF8999BA, false);
        imageStatus.setPadding(0, dp(7), 0, 0);
        photoCard.addView(imageStatus);

        TextView processImage = smallButton("Применить замену цвета");
        processImage.setOnClickListener(v -> processPhoto());
        photoCard.addView(processImage, topSpace(8));
        TextView saveImage = smallButton("Сохранить результат в галерею");
        saveImage.setOnClickListener(v -> saveProcessedImage());
        photoCard.addView(saveImage, topSpace(7));

        TextView footer = text("COLORSHIFT 1.0  •  Honor X8b / Android 14\nРаботает локально. Интернет и регистрация не нужны.", 10, 0xFF66769A, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(22), 0, dp(4));
        root.addView(footer);
    }

    private LinearLayout card(String kicker, String title) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(15), dp(15), dp(15), dp(15));
        panel.setBackground(round(0xFF111B2E, 0xFF273957, 18));
        addText(panel, kicker, 10, 0xFF81CFFF, true);
        addText(panel, title, 19, Color.WHITE, true);
        rootAdd(panel);
        return panel;
    }

    private void rootAdd(View view) {
        if (rootLayout == null) return;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        rootLayout.addView(view, params);
    }

    private void addSwatchRow(LinearLayout parent, boolean source) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        List<TextView> list = source ? sourceSwatches : targetSwatches;
        for (int i = 0; i < PRESETS.length; i++) {
            final int index = i;
            ColorPreset preset = PRESETS[i];
            TextView chip = new TextView(this);
            chip.setText(preset.label);
            chip.setTextSize(11);
            chip.setTextColor(Color.WHITE);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(13), dp(10), dp(13), dp(10));
            chip.setBackground(swatchBackground(preset.color, false));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(42));
            params.rightMargin = dp(7);
            row.addView(chip, params);
            list.add(chip);
            chip.setOnClickListener(v -> {
                if (source) {
                    sourceHue = PRESETS[index].hue;
                    prefs.edit().putFloat("source_hue", sourceHue).apply();
                } else {
                    targetHue = PRESETS[index].hue;
                    prefs.edit().putFloat("target_hue", targetHue).apply();
                }
                refreshSwatches();
                syncPreferences();
            });
        }
        scroll.addView(row);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.topMargin = dp(7);
        parent.addView(scroll, params);
    }

    private void refreshSwatches() {
        int selectedSource = closestPreset(sourceHue);
        int selectedTarget = closestPreset(targetHue);
        for (int i = 0; i < PRESETS.length; i++) {
            if (i < sourceSwatches.size()) sourceSwatches.get(i).setBackground(swatchBackground(PRESETS[i].color, i == selectedSource));
            if (i < targetSwatches.size()) targetSwatches.get(i).setBackground(swatchBackground(PRESETS[i].color, i == selectedTarget));
        }
    }

    private int closestPreset(float hue) {
        int best = 0;
        float bestDistance = Float.MAX_VALUE;
        for (int i = 0; i < PRESETS.length; i++) {
            float distance = Math.abs(PRESETS[i].hue - hue);
            distance = Math.min(distance, 360f - distance);
            if (distance < bestDistance) {
                best = i;
                bestDistance = distance;
            }
        }
        return best;
    }

    private GradientDrawable swatchBackground(int color, boolean selected) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(15));
        drawable.setStroke(dp(selected ? 3 : 1), selected ? Color.WHITE : 0xFF53627D);
        return drawable;
    }

    private void addBrushPalette(LinearLayout parent) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int[] colors = new int[]{
                Color.WHITE, 0xFF65D7FF, 0xFFFF6B9E, 0xFFFFD45E,
                0xFF7CFFAA, 0xFFB58AFF, 0xFF202633
        };
        for (int color : colors) {
            TextView dot = new TextView(this);
            dot.setText("●");
            dot.setTextSize(23);
            dot.setTextColor(color);
            dot.setGravity(Gravity.CENTER);
            dot.setBackground(round(0xFF1A2740, 0xFF354767, 14));
            dot.setOnClickListener(v -> textureCanvas.setBrushColor(color));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(42), dp(42));
            p.rightMargin = dp(7);
            row.addView(dot, p);
        }
        scroll.addView(row);
        parent.addView(scroll, topSpace(6));
    }

    private void loadSavedTexture() {
        File file = new File(getFilesDir(), "colorshift_texture.png");
        if (!file.isFile()) return;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (bitmap != null) {
            textureCanvas.loadTexture(bitmap);
            bitmap.recycle();
        }
    }

    private void saveTexture() {
        Bitmap bitmap = textureCanvas.exportTexture();
        File file = new File(getFilesDir(), "colorshift_texture.png");
        try (FileOutputStream out = new FileOutputStream(file)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw new IOException("Unable to encode texture");
            }
            prefs.edit().putBoolean("texture_enabled", true).apply();
            if (textureCheck != null) textureCheck.setChecked(true);
            Toast.makeText(this, "Текстура сохранена и готова к применению", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось сохранить текстуру", Toast.LENGTH_LONG).show();
        } finally {
            bitmap.recycle();
        }
    }

    private void syncPreferences() {
        if (prefs == null) return;
        prefs.edit()
                .putFloat("source_hue", sourceHue)
                .putFloat("target_hue", targetHue)
                .putFloat("tolerance", tolerance)
                .putBoolean("texture_enabled", textureEnabled)
                .putFloat("texture_strength", textureStrength)
                .apply();
    }

    private void requestLiveFilter() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Intent overlayIntent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(overlayIntent, REQUEST_OVERLAY);
            return;
        }
        requestScreenCapture();
    }

    private void requestScreenCapture() {
        try {
            MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            Intent captureIntent;
            if (Build.VERSION.SDK_INT >= 34) {
                captureIntent = manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay());
            } else {
                captureIntent = manager.createScreenCaptureIntent();
            }
            startActivityForResult(captureIntent, REQUEST_CAPTURE);
        } catch (Exception e) {
            Toast.makeText(this, "Этот режим захвата экрана недоступен на прошивке", Toast.LENGTH_LONG).show();
        }
    }

    private void stopLiveFilter() {
        stopService(new Intent(this, ScreenFilterService.class));
        Toast.makeText(this, "Экранный фильтр остановлен", Toast.LENGTH_SHORT).show();
    }

    private void chooseImage() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.setType("image/*");
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(pick, REQUEST_IMAGE);
    }

    private Bitmap decodeScaled(Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
        }
        int sample = 1;
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
            if (bitmap == null) throw new IOException("Unsupported image");
            return bitmap;
        }
    }

    private void processPhoto() {
        if (originalBitmap == null) {
            Toast.makeText(this, "Сначала выбери картинку", Toast.LENGTH_SHORT).show();
            return;
        }
        Bitmap texture = null;
        File file = new File(getFilesDir(), "colorshift_texture.png");
        if (textureEnabled && file.isFile()) texture = BitmapFactory.decodeFile(file.getAbsolutePath());
        Bitmap result = ColorMapEngine.transform(originalBitmap, sourceHue, targetHue, tolerance,
                textureEnabled ? texture : null, textureStrength);
        if (texture != null) texture.recycle();
        if (processedBitmap != null && !processedBitmap.isRecycled()) processedBitmap.recycle();
        processedBitmap = result;
        imagePreview.setImageBitmap(processedBitmap);
        imageStatus.setText("Готово: " + originalBitmap.getWidth() + " × " + originalBitmap.getHeight() + " px");
    }

    private void saveProcessedImage() {
        if (processedBitmap == null || processedBitmap.isRecycled()) {
            Toast.makeText(this, "Сначала обработай изображение", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri savedUri = null;
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "ColorShift_" + System.currentTimeMillis() + ".png");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ColorShift");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }
            savedUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (savedUri == null) throw new IOException("MediaStore did not create an image");
            try (OutputStream output = getContentResolver().openOutputStream(savedUri)) {
                if (output == null || !processedBitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw new IOException("Unable to write the image");
                }
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues ready = new ContentValues();
                ready.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(savedUri, ready, null, null);
            }
            Toast.makeText(this, "Сохранено в Pictures/ColorShift", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            if (savedUri != null) getContentResolver().delete(savedUri, null, null);
            Toast.makeText(this, "Не удалось сохранить изображение", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY) {
            if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) {
                requestScreenCapture();
            } else {
                Toast.makeText(this, "Разрешение показа поверх окон не выдано", Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode == REQUEST_CAPTURE) {
            if (resultCode != RESULT_OK || data == null) {
                Toast.makeText(this, "Захват экрана отменён", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent service = new Intent(this, ScreenFilterService.class);
            service.putExtra(ScreenFilterService.EXTRA_RESULT_CODE, resultCode);
            service.putExtra(ScreenFilterService.EXTRA_RESULT_DATA, data);
            try {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
                else startService(service);
                Toast.makeText(this, "ColorShift включён. Открой игру или приложение.", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Не удалось запустить фильтр на этом устройстве", Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode == REQUEST_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                if (originalBitmap != null && !originalBitmap.isRecycled()) originalBitmap.recycle();
                if (processedBitmap != null && !processedBitmap.isRecycled()) processedBitmap.recycle();
                originalBitmap = decodeScaled(data.getData());
                processedBitmap = null;
                imagePreview.setImageBitmap(originalBitmap);
                imageStatus.setText("Загружено: " + originalBitmap.getWidth() + " × " + originalBitmap.getHeight() + " px");
            } catch (Exception e) {
                Toast.makeText(this, "Не удалось открыть выбранное изображение", Toast.LENGTH_LONG).show();
            }
        }
    }

    private LinearLayout.LayoutParams topSpace(int dp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(dp);
        return params;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }

    private void addText(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView view = text(value, size, color, bold);
        view.setPadding(0, dp(7), 0, dp(3));
        parent.addView(view);
    }

    private TextView primaryButton(String value) {
        TextView button = actionButton(value, 0xFF176B9E, 0xFF65C8FF);
        return button;
    }

    private TextView smallButton(String value) {
        return actionButton(value, 0xFF1B2942, 0xFF405879);
    }

    private TextView actionButton(String value, int background, int stroke) {
        TextView button = text(value, 13, Color.WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setMinHeight(dp(44));
        button.setBackground(round(background, stroke, 13));
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    private GradientDrawable round(int fill, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onDestroy() {
        if (originalBitmap != null && !originalBitmap.isRecycled()) originalBitmap.recycle();
        if (processedBitmap != null && !processedBitmap.isRecycled()) processedBitmap.recycle();
        super.onDestroy();
    }

    private static final class ColorPreset {
        final String label;
        final float hue;
        final int color;

        ColorPreset(String label, float hue, int color) {
            this.label = label;
            this.hue = hue;
            this.color = color;
        }
    }
}
