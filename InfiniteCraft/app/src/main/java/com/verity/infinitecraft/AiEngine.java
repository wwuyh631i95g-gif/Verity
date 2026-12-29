package com.verity.infinitecraft;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AiEngine {
    public interface Callback {
        void onResult(CraftItem item, boolean fromAi, String message);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Map<String, String> RECIPES = new HashMap<>();

    static {
        recipe("вода", "огонь", "Пар");
        recipe("вода", "земля", "Грязь");
        recipe("вода", "воздух", "Туман");
        recipe("огонь", "земля", "Лава");
        recipe("огонь", "воздух", "Дым");
        recipe("земля", "воздух", "Пыль");
        recipe("камень", "лава", "Вулкан");
        recipe("вода", "песок", "Пляж");
        recipe("огонь", "дерево", "Уголь");
        recipe("вода", "пар", "Облако");
        recipe("облако", "вода", "Дождь");
        recipe("земля", "дождь", "Растение");
        recipe("растение", "земля", "Дерево");
        recipe("вода", "жизнь", "Рыба");
        recipe("вода", "рыба", "Водоросли");
        recipe("вода", "гора", "Водопад");
        recipe("камень", "вода", "Галька");
        recipe("камень", "огонь", "Метеорит");
        recipe("песок", "огонь", "Стекло");
        recipe("пыль", "вода", "Грязь");
        recipe("воздух", "вода", "Облако");
        recipe("растение", "огонь", "Пепел");
        recipe("растение", "вода", "Водоросли");
        recipe("дерево", "вода", "Плот");
        recipe("облако", "воздух", "Небо");
        recipe("огонь", "пар", "Энергия");
        recipe("земля", "вода", "Почва");
        recipe("камень", "воздух", "Песок");
        recipe("снег", "солнце", "Вода");
        recipe("вода", "холод", "Лёд");
        recipe("вода", "молния", "Энергия");
        recipe("рыба", "земля", "Амфибия");
        recipe("рыба", "воздух", "Летучая рыба");
        recipe("дерево", "воздух", "Листья");
        recipe("лава", "вода", "Камень");
        recipe("дым", "вода", "Туман");
        recipe("пар", "земля", "Гейзер");
        recipe("огонь", "песок", "Стекло");
    }

    private AiEngine() { }

    private static void recipe(String a, String b, String result) {
        RECIPES.put(pairKey(a, b), result);
    }

    private static String pairKey(String a, String b) {
        String x = normalize(a);
        String y = normalize(b);
        return x.compareTo(y) <= 0 ? x + "|" + y : y + "|" + x;
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    public static void combine(Context context, CraftItem a, CraftItem b, Callback callback) {
        SharedPreferences prefs = context.getSharedPreferences("infinite_craft_settings", Context.MODE_PRIVATE);
        String key = prefs.getString("api_key", "").trim();
        if (key.isEmpty()) {
            CraftItem item = localResult(a, b);
            callback.onResult(item, false, "Мгновенный офлайн-рецепт");
            return;
        }
        final String endpoint = prefs.getString("endpoint", "https://openrouter.ai/api/v1/chat/completions").trim();
        final String model = prefs.getString("model", "openai/gpt-4o-mini").trim();
        EXECUTOR.execute(() -> {
            try {
                CraftItem generated = request(endpoint, model, key, a, b);
                callback.onResult(generated, true, "Создано нейросетью");
            } catch (Exception ex) {
                CraftItem fallback = localResult(a, b);
                String reason = ex.getMessage() == null ? "ошибка запроса" : ex.getMessage();
                if (reason.length() > 90) reason = reason.substring(0, 90);
                callback.onResult(fallback, false, "ИИ недоступен (" + reason + "), использован офлайн-рецепт");
            }
        });
    }

    private static CraftItem localResult(CraftItem a, CraftItem b) {
        String name = RECIPES.get(pairKey(a.name, b.name));
        if (name == null) {
            String one = a.name.length() > 18 ? a.name.substring(0, 18) : a.name;
            String two = b.name.length() > 18 ? b.name.substring(0, 18) : b.name;
            name = "Микс: " + one + " + " + two;
        }
        CraftItem item = new CraftItem(name, "Открытие из сочетания «" + a.name + "» и «" + b.name + "».");
        if (normalize(name).contains("водопад")) {
            item.glyphFrames.clear();
            item.glyphFrames.addAll(java.util.Arrays.asList(CraftItem.defaultGlyphFrames("водопад")));
        }
        return item;
    }

    private static CraftItem request(String endpoint, String model, String apiKey,
                                     CraftItem a, CraftItem b) throws Exception {
        if (endpoint.isEmpty() || model.isEmpty()) throw new Exception("укажи адрес и модель ИИ");
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("temperature", 0.35);
        JSONArray messages = new JSONArray();
        JSONObject system = new JSONObject();
        system.put("role", "system");
        system.put("content",
                "Ты — движок игры алхимии. Объединяй два понятия в одно короткое открытие. " +
                "Верни только один JSON-объект без Markdown. Схема: " +
                "{\"word\":\"название\",\"description\":\"одно короткое предложение\"," +
                "\"glyph_frames\":[\"ASCII рисунок строками\"]," +
                "\"vector_frames\":[[{\"type\":\"circle\",\"x\":50,\"y\":50,\"r\":20,\"color\":\"#55aadd\"}]]}. " +
                "Сделай 1-3 glyph_frames, каждый до 9 строк и 14 символов в строке. " +
                "Сделай 1-3 vector_frames; каждый кадр — массив безопасных примитивов для рисования. " +
                "Допустимые type: circle (x,y,r), ellipse (x,y,w,h), rect (x,y,w,h), " +
                "line (x1,y1,x2,y2), polygon (points:[[x,y],...]); координаты от 0 до 100, " +
                "цвет в формате #RRGGBB. Не возвращай исполняемый код, HTML, скрипты или ссылки. " +
                "Рисунок должен узнаваемо изображать получившийся объект. Для анимации используй " +
                "несколько похожих кадров, слегка меняя положение деталей.");
        messages.put(system);
        JSONObject user = new JSONObject();
        user.put("role", "user");
        user.put("content", "Соедини «" + a.name + "» и «" + b.name +
                "». Придумай логичный результат; верни JSON по схеме.");
        messages.put(user);
        body.put("messages", messages);

        HttpURLConnection connection = null;
        try {
            URL url = new URL(endpoint);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(18000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(data);
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String response = readAll(stream);
            if (code < 200 || code >= 300) throw new Exception("сервер ответил " + code);
            JSONObject root = new JSONObject(response);
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) throw new Exception("пустой ответ ИИ");
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            if (message == null) throw new Exception("нет текста ответа");
            String text = message.optString("content", "");
            JSONObject result = extractJson(text);
            String word = result.optString("word", "").trim();
            if (word.isEmpty()) throw new Exception("ИИ не вернул название");
            String description = result.optString("description", "Новое открытие!");
            CraftItem item = new CraftItem(word, description);
            item.glyphFrames.clear();
            JSONArray glyphs = result.optJSONArray("glyph_frames");
            if (glyphs == null) glyphs = result.optJSONArray("glyphFrames");
            if (glyphs != null) {
                for (int i = 0; i < glyphs.length() && i < 6; i++) {
                    String frame = glyphs.optString(i, "");
                    if (!frame.isEmpty()) item.glyphFrames.add(frame);
                }
            }
            if (item.glyphFrames.isEmpty()) {
                for (String frame : CraftItem.defaultGlyphFrames(word)) item.glyphFrames.add(frame);
            }
            JSONArray vectors = result.optJSONArray("vector_frames");
            if (vectors == null) vectors = result.optJSONArray("vectorFrames");
            if (vectors != null) {
                for (int i = 0; i < vectors.length() && i < 6; i++) {
                    JSONArray frame = vectors.optJSONArray(i);
                    if (frame != null) item.vectorFrames.add(frame);
                }
            }
            return item;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static JSONObject extractJson(String text) throws Exception {
        if (text == null) throw new Exception("пустой текст");
        String cleaned = text.trim();
        String fence = "" + (char) 96 + (char) 96 + (char) 96;
        if (cleaned.startsWith(fence)) {
            cleaned = cleaned.substring(fence.length()).trim();
            if (cleaned.endsWith(fence)) cleaned = cleaned.substring(0, cleaned.length() - fence.length()).trim();
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) throw new Exception("ответ не похож на JSON");
        return new JSONObject(cleaned.substring(start, end + 1));
    }

    private static String readAll(InputStream input) throws Exception {
        if (input == null) return "";
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
        }
        return builder.toString();
    }
}