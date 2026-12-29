package com.verity.brawlcoach;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 741;
    private static final String DEFAULT_MODEL = "nvidia/nemotron-3.5-super-vl:free";

    private EditText apiKeyInput;
    private EditText modelInput;
    private EditText contextInput;
    private TextView statusText;
    private TextView imageLabel;
    private TextView resultText;
    private ImageView preview;
    private Button analyzeButton;
    private Bitmap selectedBitmap;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final int background = Color.rgb(13, 17, 27);
    private final int panel = Color.rgb(25, 33, 48);
    private final int accent = Color.rgb(255, 195, 66);
    private final int textColor = Color.rgb(242, 245, 250);
    private final int muted = Color.rgb(169, 180, 197);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        getWindow().getDecorView().setSystemUiVisibility(0);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(background);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(18), dp(18), dp(28));
        scroll.addView(page);
        setContentView(scroll);

        TextView title = new TextView(this);
        title.setText("BRAWL COACH");
        title.setTextColor(accent);
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("ИИ-разборщик скриншотов Brawl Stars");
        subtitle.setTextColor(textColor);
        subtitle.setTextSize(16);
        subtitle.setPadding(0, dp(4), 0, dp(14));
        page.addView(subtitle);

        TextView notice = new TextView(this);
        notice.setText("Это тренер, а не игровой бот: он разбирает снимок экрана и даёт советы, но не нажимает кнопки и не управляет матчем.");
        notice.setTextColor(muted);
        notice.setTextSize(13);
        notice.setPadding(dp(13), dp(12), dp(13), dp(12));
        notice.setBackground(roundRect(panel, 15));
        page.addView(notice, fullWidth());

        addSectionTitle(page, "1. Подключение ИИ");
        apiKeyInput = makeField("Ключ OpenRouter (вводится заново при запуске)", false);
        apiKeyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        page.addView(apiKeyInput, fullWidth());

        modelInput = makeField("Модель", false);
        modelInput.setText(DEFAULT_MODEL);
        page.addView(modelInput, fullWidth());

        TextView keyNote = new TextView(this);
        keyNote.setText("Ключ хранится только в памяти приложения и не записывается в файлы. Не отправляй его никому. Модель по умолчанию бесплатная, но её доступность и лимиты задаёт OpenRouter.");
        keyNote.setTextColor(muted);
        keyNote.setTextSize(12);
        keyNote.setPadding(dp(2), dp(5), dp(2), 0);
        page.addView(keyNote);

        addSectionTitle(page, "2. Скриншот матча");
        Button chooseButton = makeButton("Выбрать скриншот", accent, Color.rgb(28, 28, 28));
        page.addView(chooseButton, fullWidth());
        chooseButton.setOnClickListener(v -> chooseScreenshot());

        imageLabel = new TextView(this);
        imageLabel.setText("Скриншот ещё не выбран");
        imageLabel.setTextColor(muted);
        imageLabel.setTextSize(13);
        imageLabel.setPadding(0, dp(9), 0, dp(7));
        page.addView(imageLabel);

        preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setVisibility(View.GONE);
        preview.setBackground(roundRect(panel, 14));
        LinearLayout.LayoutParams imageParams = fullWidth();
        imageParams.height = dp(250);
        imageParams.bottomMargin = dp(8);
        page.addView(preview, imageParams);

        contextInput = makeField("Режим, боец или дополнительный контекст (необязательно)", true);
        contextInput.setMinLines(2);
        contextInput.setMaxLines(4);
        contextInput.setGravity(Gravity.TOP | Gravity.START);
        page.addView(contextInput, fullWidth());

        analyzeButton = makeButton("РАЗОБРАТЬ СКРИНШОТ", accent, Color.rgb(28, 28, 28));
        LinearLayout.LayoutParams analyzeParams = fullWidth();
        analyzeParams.topMargin = dp(12);
        page.addView(analyzeButton, analyzeParams);
        analyzeButton.setOnClickListener(v -> analyze());

        statusText = new TextView(this);
        statusText.setText("Готово. Выбери скриншот, укажи ключ и нажми «Разобрать».");
        statusText.setTextColor(muted);
        statusText.setTextSize(13);
        statusText.setPadding(dp(2), dp(12), dp(2), dp(8));
        page.addView(statusText);

        addSectionTitle(page, "3. Тактический разбор");
        resultText = new TextView(this);
        resultText.setText("Здесь появится анализ позиции, укрытий, угроз, боеприпасов и возможного следующего хода.");
        resultText.setTextColor(textColor);
        resultText.setTextSize(15);
        resultText.setTextIsSelectable(true);
        resultText.setPadding(dp(14), dp(14), dp(14), dp(14));
        resultText.setBackground(roundRect(panel, 15));
        page.addView(resultText, fullWidth());

        TextView footer = new TextView(this);
        footer.setText("Подсказки могут ошибаться: ИИ видит только выбранный кадр. Решения в матче всегда принимай сам.");
        footer.setTextColor(muted);
        footer.setTextSize(12);
        footer.setPadding(dp(2), dp(14), dp(2), 0);
        page.addView(footer);
    }

    private void addSectionTitle(LinearLayout parent, String text) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTextColor(textColor);
        heading.setTextSize(17);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setPadding(0, dp(22), 0, dp(9));
        parent.addView(heading);
    }

    private EditText makeField(String hint, boolean multiline) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setHintTextColor(muted);
        field.setTextColor(textColor);
        field.setTextSize(14);
        field.setPadding(dp(13), dp(11), dp(13), dp(11));
        field.setBackground(roundRect(panel, 13));
        if (!multiline) field.setSingleLine(true);
        return field;
    }

    private Button makeButton(String label, int fill, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(foreground);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setPadding(dp(14), dp(10), dp(14), dp(10));
        button.setBackground(roundRect(fill, 16));
        return button;
    }

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void chooseScreenshot() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_IMAGE || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }

        try {
            Bitmap bitmap = loadScaledBitmap(data.getData());
            if (bitmap == null) throw new IllegalStateException("Не удалось прочитать изображение.");
            selectedBitmap = bitmap;
            preview.setImageBitmap(bitmap);
            preview.setVisibility(View.VISIBLE);
            imageLabel.setText("Скриншот готов к анализу");
            statusText.setText("Изображение выбрано.");
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть изображение: " + safeMessage(e), Toast.LENGTH_LONG).show();
        }
    }

    private Bitmap loadScaledBitmap(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            if (stream == null) return null;
            BitmapFactory.decodeStream(stream, null, bounds);
        }

        int sample = 1;
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) {
            sample *= 2;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap bitmap;
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            if (stream == null) return null;
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        }

        if (bitmap == null) return null;
        int maxSide = 1280;
        int side = Math.max(bitmap.getWidth(), bitmap.getHeight());
        if (side > maxSide) {
            float scale = (float) maxSide / side;
            Bitmap scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    Math.max(1, Math.round(bitmap.getWidth() * scale)),
                    Math.max(1, Math.round(bitmap.getHeight() * scale)),
                    true
            );
            if (scaled != bitmap) bitmap.recycle();
            bitmap = scaled;
        }
        return bitmap;
    }

    private void analyze() {
        if (selectedBitmap == null) {
            Toast.makeText(this, "Сначала выбери скриншот матча.", Toast.LENGTH_SHORT).show();
            return;
        }
        String key = apiKeyInput.getText().toString().trim();
        if (key.isEmpty()) {
            Toast.makeText(this, "Введи свой ключ OpenRouter.", Toast.LENGTH_SHORT).show();
            return;
        }
        String model = modelInput.getText().toString().trim();
        if (model.isEmpty()) model = DEFAULT_MODEL;

        final String chosenModel = model;
        final String extraContext = contextInput.getText().toString().trim();
        final Bitmap frame = selectedBitmap;

        analyzeButton.setEnabled(false);
        analyzeButton.setText("АНАЛИЗИРУЮ…");
        statusText.setText("Отправляю выбранный кадр модели. Это может занять некоторое время.");
        resultText.setText("ИИ анализирует изображение…");

        executor.execute(() -> {
            try {
                String answer = requestAdvice(key, chosenModel, extraContext, frame);
                runOnUiThread(() -> {
                    resultText.setText(answer);
                    statusText.setText("Разбор завершён.");
                    analyzeButton.setEnabled(true);
                    analyzeButton.setText("РАЗОБРАТЬ СКРИНШОТ");
                });
            } catch (Exception e) {
                String message = safeMessage(e);
                runOnUiThread(() -> {
                    statusText.setText("Не удалось получить ответ.");
                    resultText.setText("Ошибка запроса:\n" + message + "\n\nПроверь ключ, название модели и подключение к интернету.");
                    analyzeButton.setEnabled(true);
                    analyzeButton.setText("ПОВТОРИТЬ АНАЛИЗ");
                });
            }
        });
    }

    private String requestAdvice(String key, String model, String extraContext, Bitmap frame) throws Exception {
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        frame.compress(Bitmap.CompressFormat.JPEG, 82, imageBytes);
        String encodedImage = android.util.Base64.encodeToString(imageBytes.toByteArray(), android.util.Base64.NO_WRAP);
        String dataUrl = "data:image/jpeg;base64," + encodedImage;

        String instructions =
                "Ты — внимательный тактический тренер по Brawl Stars. Твоя задача — помочь человеку лучше понять один предоставленный скриншот матча. " +
                "Отвечай только по-русски. Не выдумывай персонажей, здоровье, число боеприпасов, направление атаки или объекты, которых нельзя уверенно различить. " +
                "Отделяй наблюдения от предположений. Если кадр не позволяет определить режим, бравлера или детали, прямо скажи об этом. " +
                "Не выполняй никаких действий в игре и не предлагай автоматизацию управления. Давай человеку понятные советы, которые он сам решает применять. " +
                "Структура ответа: 1) Что удалось увидеть; 2) Главная угроза или ошибка позиции; 3) Один лучший следующий шаг; " +
                "4) На что смотреть дальше — укрытия, кусты, дистанция, боеприпасы, супер, союзники и враги; " +
                "5) Уверенность анализа и что стоит уточнить. " +
                "Если виден режим «Столкновение», учитывай кубики усиления и сужающуюся опасную зону, но не утверждай, что они видны, если это не так. " +
                "Если вопрос касается выбора бойца, гаджета или звёздной силы, учитывай указанные пользователем режим и карту и обозначай ограничения совета.";

        String userPrompt = "Разбери этот кадр Brawl Stars и подскажи, как человеку лучше сыграть следующий момент. " +
                "Не указывай вымышленные точные координаты. Дополнительный контекст от пользователя: " +
                (extraContext.isEmpty() ? "не указан" : extraContext);

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject()
                .put("role", "system")
                .put("content", instructions));

        JSONArray contentParts = new JSONArray();
        contentParts.put(new JSONObject()
                .put("type", "text")
                .put("text", userPrompt));
        contentParts.put(new JSONObject()
                .put("type", "image_url")
                .put("image_url", new JSONObject()
                        .put("url", dataUrl)
                        .put("detail", "high")));

        messages.put(new JSONObject()
                .put("role", "user")
                .put("content", contentParts));

        JSONObject payload = new JSONObject();
        payload.put("model", model);
        payload.put("messages", messages);
        payload.put("max_tokens", 850);
        payload.put("temperature", 0.25);

        HttpURLConnection connection = null;
        try {
            URL url = new URL("https://openrouter.ai/api/v1/chat/completions");
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(25000);
            connection.setReadTimeout(70000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Authorization", "Bearer " + key);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("HTTP-Referer", "https://github.com/wwuyh631i95g-gif/Verity");
            connection.setRequestProperty("X-Title", "Brawl Coach");

            byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }

            int status = connection.getResponseCode();
            InputStream responseStream = status >= 200 && status < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            String response = readFully(responseStream);
            if (status < 200 || status >= 300) {
                String detail = response;
                try {
                    JSONObject errorJson = new JSONObject(response);
                    detail = errorJson.optJSONObject("error") != null
                            ? errorJson.optJSONObject("error").optString("message", response)
                            : response;
                } catch (Exception ignored) {
                }
                throw new IllegalStateException("HTTP " + status + ": " + detail);
            }

            JSONObject parsed = new JSONObject(response);
            JSONArray choices = parsed.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                throw new IllegalStateException("Модель вернула пустой ответ.");
            }
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            if (message == null) throw new IllegalStateException("В ответе нет текста сообщения.");
            Object content = message.opt("content");
            if (content instanceof String) return ((String) content).trim();
            if (content instanceof JSONArray) {
                JSONArray parts = (JSONArray) content;
                StringBuilder combined = new StringBuilder();
                for (int i = 0; i < parts.length(); i++) {
                    JSONObject part = parts.optJSONObject(i);
                    if (part != null) {
                        String text = part.optString("text", "");
                        if (!text.isEmpty()) {
                            if (combined.length() > 0) combined.append("\n");
                            combined.append(text);
                        }
                    }
                }
                if (combined.length() > 0) return combined.toString().trim();
            }
            throw new IllegalStateException("Не удалось прочитать текст ответа модели.");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String readFully(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
        }
        return builder.toString();
    }

    private String safeMessage(Exception error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return error.getClass().getSimpleName();
        return message;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
        if (selectedBitmap != null && !selectedBitmap.isRecycled()) {
            selectedBitmap.recycle();
            selectedBitmap = null;
        }
    }
}
