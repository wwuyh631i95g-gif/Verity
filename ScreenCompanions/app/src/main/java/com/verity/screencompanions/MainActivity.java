package com.verity.screencompanions;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQUEST_VOICE = 410;
    private static final int REQUEST_AUDIO_PERMISSION = 411;
    private static final int COLOR_BG = Color.rgb(10, 12, 22);
    private static final int COLOR_PANEL = Color.rgb(24, 28, 44);
    private static final int COLOR_TEXT = Color.rgb(244, 246, 255);
    private static final int COLOR_MUTED = Color.rgb(166, 174, 197);

    private SharedPreferences prefs;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private Character selectedCharacter;
    private ArrayList<ChatMessage> chatHistory = new ArrayList<>();
    private LinearLayout messageColumn;
    private ScrollView messageScroll;
    private EditText messageInput;
    private Button sendButton;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("screen_companions", MODE_PRIVATE);
        Window window = getWindow();
        window.setStatusBarColor(COLOR_BG);
        window.setNavigationBarColor(COLOR_BG);
        window.getDecorView().setSystemUiVisibility(0);
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(new Locale("ru", "RU"));
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
        showHome();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    private Button button(String value, int color) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setBackground(shape(color, 16));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        return b;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void showHome() {
        LinearLayout page = column();
        page.setBackgroundColor(COLOR_BG);

        LinearLayout top = row();
        top.setPadding(dp(20), dp(18), dp(16), dp(8));
        TextView brand = label("SCREEN\nCOMPANIONS", 19, COLOR_TEXT, true);
        top.addView(brand, new LinearLayout.LayoutParams(0, dp(54), 1));
        Button settings = button("⚙", Color.rgb(47, 55, 82));
        settings.setMinWidth(dp(48));
        settings.setOnClickListener(v -> showEngineSettings());
        top.addView(settings, new LinearLayout.LayoutParams(dp(54), dp(48)));
        page.addView(top);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = column();
        content.setPadding(dp(18), dp(8), dp(18), dp(24));

        TextView title = label("Выбери, с кем поговорить", 25, COLOR_TEXT, true);
        content.addView(title);
        TextView sub = label("Персонажи с характером, голосом и собственной манерой общения.", 14, COLOR_MUTED, false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.topMargin = dp(7);
        subLp.bottomMargin = dp(18);
        content.addView(sub, subLp);

        TextView localBadge = label("●  Локальный режим включён", 12, Color.rgb(125, 232, 185), true);
        localBadge.setPadding(dp(12), dp(7), dp(12), dp(7));
        localBadge.setBackground(shape(Color.rgb(24, 57, 55), 30));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(-2, -2);
        badgeLp.bottomMargin = dp(16);
        content.addView(localBadge, badgeLp);

        for (Character c : getCharacters()) {
            content.addView(characterCard(c));
        }

        Button add = button("＋  Добавить своего экранного персонажа", Color.rgb(63, 72, 111));
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(-1, dp(56));
        addLp.topMargin = dp(8);
        content.addView(add, addLp);
        add.setOnClickListener(v -> showAddCharacterDialog());

        TextView note = label("Голосовой ввод использует службу распознавания речи Android. Ответы можно озвучивать кнопкой «Слушать». Интернет для локального режима не нужен.", 12, COLOR_MUTED, false);
        note.setPadding(dp(3), dp(18), dp(3), dp(8));
        content.addView(note);

        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
    }

    private View characterCard(Character c) {
        LinearLayout card = row();
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(shape(COLOR_PANEL, 22));
        LinearLayout.LayoutParams outer = new LinearLayout.LayoutParams(-1, dp(112));
        outer.bottomMargin = dp(12);
        card.setLayoutParams(outer);

        CharacterAvatar avatar = new CharacterAvatar(this, c.style, c.accent);
        card.addView(avatar, new LinearLayout.LayoutParams(dp(78), dp(78)));

        LinearLayout words = column();
        words.setPadding(dp(13), 0, dp(5), 0);
        TextView name = label(c.name, 17, COLOR_TEXT, true);
        words.addView(name);
        TextView desc = label(c.subtitle, 12, COLOR_MUTED, false);
        desc.setMaxLines(2);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(-1, -2);
        descLp.topMargin = dp(5);
        words.addView(desc, descLp);
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = label("›", 30, c.accent, true);
        card.addView(arrow);
        card.setOnClickListener(v -> openChat(c));
        return card;
    }

    private ArrayList<Character> getCharacters() {
        ArrayList<Character> all = new ArrayList<>();
        all.add(new Character("puzzle", "Мистер Паззл", "Загадки, шоу и хитрые вопросы", "Умный, театральный ведущий загадочного шоу. Любит головоломки, неожиданные повороты и эффектные объявления. Может изображать мультяшного антагониста, но остаётся безопасным собеседником.", Color.rgb(219, 92, 178), 0));
        all.add(new Character("vox", "Вокс", "Неоновый ТВ-ведущий", "Харизматичный телевизионный демон и самоуверенный медиаведущий. Энергичный, технологичный, любит эффектные презентации, шутки и соревнование за внимание. Пиши оригинальные реплики, не цитируй сериал.", Color.rgb(255, 67, 91), 1));
        all.add(new Character("signal", "Сигнал-404", "Глючный экран из будущего", "Оригинальный персонаж: загадочный экранный ИИ с цифровыми помехами. Спокойный, любознательный, любит научную фантастику, гаджеты и тайны.", Color.rgb(106, 180, 255), 2));
        all.add(new Character("retro", "Ретро-экран", "Добрый телевизор-помощник", "Оригинальный персонаж: дружелюбный старый телевизор с тёплым юмором. Объясняет сложное простыми словами, поддерживает разговор об играх, мультфильмах и идеях.", Color.rgb(111, 226, 161), 3));

        try {
            JSONArray custom = new JSONArray(prefs.getString("custom_characters", "[]"));
            for (int i = 0; i < custom.length(); i++) {
                JSONObject o = custom.getJSONObject(i);
                all.add(new Character(o.optString("id"), o.optString("name"), "Твой собственный персонаж", o.optString("description"), Color.rgb(191, 142, 255), 4));
            }
        } catch (Exception ignored) { }
        return all;
    }

    private void showAddCharacterDialog() {
        LinearLayout form = column();
        form.setPadding(dp(8), dp(8), dp(8), dp(4));
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("Имя персонажа");
        name.setTextColor(COLOR_TEXT);
        name.setHintTextColor(COLOR_MUTED);
        name.setBackground(shape(Color.rgb(40, 45, 65), 12));
        name.setPadding(dp(12), dp(8), dp(12), dp(8));
        form.addView(name);
        EditText description = new EditText(this);
        description.setHint("Характер и манера общения");
        description.setTextColor(COLOR_TEXT);
        description.setHintTextColor(COLOR_MUTED);
        description.setMinLines(3);
        description.setGravity(Gravity.TOP);
        description.setBackground(shape(Color.rgb(40, 45, 65), 12));
        description.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, dp(112));
        dlp.topMargin = dp(10);
        form.addView(description, dlp);

        new AlertDialog.Builder(this)
                .setTitle("Новый персонаж")
                .setMessage("Придумай имя и характер. Персонаж появится в общем списке.")
                .setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (dialog, which) -> {
                    String n = name.getText().toString().trim();
                    String d = description.getText().toString().trim();
                    if (n.isEmpty()) n = "Новый экран";
                    if (d.isEmpty()) d = "Любознательный экранный персонаж, который любит беседовать и задавать интересные вопросы.";
                    try {
                        JSONArray list = new JSONArray(prefs.getString("custom_characters", "[]"));
                        JSONObject o = new JSONObject();
                        o.put("id", "custom_" + System.currentTimeMillis());
                        o.put("name", n);
                        o.put("description", d);
                        list.put(o);
                        prefs.edit().putString("custom_characters", list.toString()).apply();
                        showHome();
                        Toast.makeText(this, "Персонаж добавлен", Toast.LENGTH_SHORT).show();
                    } catch (JSONException e) {
                        Toast.makeText(this, "Не удалось сохранить персонажа", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void showEngineSettings() {
        LinearLayout form = column();
        form.setPadding(dp(8), dp(8), dp(8), dp(4));
        TextView info = label("По умолчанию всё работает локально. Облачный совместимый сервер — необязательная настройка: переписка будет отправляться на указанный адрес. Не вводи платные ключи и не подключай платные сервисы без взрослого.", 13, COLOR_MUTED, false);
        form.addView(info);

        EditText endpoint = new EditText(this);
        endpoint.setSingleLine(true);
        endpoint.setHint("HTTPS-адрес API (необязательно)");
        endpoint.setTextColor(COLOR_TEXT);
        endpoint.setHintTextColor(COLOR_MUTED);
        endpoint.setText(prefs.getString("api_url", ""));
        endpoint.setBackground(shape(Color.rgb(40, 45, 65), 12));
        endpoint.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(-1, -2);
        p1.topMargin = dp(12);
        form.addView(endpoint, p1);

        EditText model = new EditText(this);
        model.setSingleLine(true);
        model.setHint("Название модели");
        model.setTextColor(COLOR_TEXT);
        model.setHintTextColor(COLOR_MUTED);
        model.setText(prefs.getString("api_model", ""));
        model.setBackground(shape(Color.rgb(40, 45, 65), 12));
        model.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-1, -2);
        p2.topMargin = dp(8);
        form.addView(model, p2);

        EditText key = new EditText(this);
        key.setSingleLine(true);
        key.setHint("Ключ (необязательно для локального сервера)");
        key.setTextColor(COLOR_TEXT);
        key.setHintTextColor(COLOR_MUTED);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setTransformationMethod(PasswordTransformationMethod.getInstance());
        key.setText(prefs.getString("api_key", ""));
        key.setBackground(shape(Color.rgb(40, 45, 65), 12));
        key.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(-1, -2);
        p3.topMargin = dp(8);
        form.addView(key, p3);

        new AlertDialog.Builder(this)
                .setTitle("Настройка ИИ")
                .setView(form)
                .setNegativeButton("Закрыть", null)
                .setNeutralButton("Отключить", (dialog, which) -> {
                    prefs.edit().remove("api_url").remove("api_model").remove("api_key").apply();
                    Toast.makeText(this, "Облачный режим отключён", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String url = endpoint.getText().toString().trim();
                    if (!url.isEmpty() && !url.startsWith("https://")) {
                        Toast.makeText(this, "Нужен защищённый адрес HTTPS", Toast.LENGTH_LONG).show();
                        return;
                    }
                    prefs.edit()
                            .putString("api_url", url)
                            .putString("api_model", model.getText().toString().trim())
                            .putString("api_key", key.getText().toString().trim())
                            .apply();
                    Toast.makeText(this, url.isEmpty() ? "Оставлен локальный режим" : "Адрес сохранён", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void openChat(Character c) {
        selectedCharacter = c;
        chatHistory = loadHistory(c.id);
        if (chatHistory.isEmpty()) {
            chatHistory.add(new ChatMessage(false, greeting(c)));
            saveHistory();
        }
        showChat();
    }

    private String greeting(Character c) {
        if (c.id.equals("puzzle")) return "Добро пожаловать на моё маленькое шоу загадок! Я Мистер Паззл. Что сегодня будем разгадывать?";
        if (c.id.equals("vox")) return "Эфир запущен! Вокс на связи. О чём сегодня поговорим?";
        if (c.id.equals("signal")) return "Сигнал найден. Привет! Какую тему исследуем?";
        if (c.id.equals("retro")) return "Привет-привет! Старый экран включён. Что интересного расскажешь?";
        return "Привет! Я " + c.name + ". Давай знакомиться — о чём побеседуем?";
    }

    private ArrayList<ChatMessage> loadHistory(String id) {
        ArrayList<ChatMessage> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("history_" + id, "[]"));
            int start = Math.max(0, a.length() - 40);
            for (int i = start; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                list.add(new ChatMessage(o.optBoolean("user"), o.optString("text")));
            }
        } catch (Exception ignored) { }
        return list;
    }

    private void saveHistory() {
        if (selectedCharacter == null) return;
        try {
            JSONArray a = new JSONArray();
            int start = Math.max(0, chatHistory.size() - 40);
            for (int i = start; i < chatHistory.size(); i++) {
                ChatMessage m = chatHistory.get(i);
                JSONObject o = new JSONObject();
                o.put("user", m.user);
                o.put("text", m.text);
                a.put(o);
            }
            prefs.edit().putString("history_" + selectedCharacter.id, a.toString()).apply();
        } catch (JSONException ignored) { }
    }

    private void showChat() {
        LinearLayout page = column();
        page.setBackgroundColor(COLOR_BG);

        LinearLayout header = row();
        header.setPadding(dp(12), dp(12), dp(16), dp(12));
        Button back = button("‹", Color.rgb(47, 55, 82));
        back.setMinWidth(dp(45));
        header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(46)));
        back.setOnClickListener(v -> showHome());

        CharacterAvatar avatar = new CharacterAvatar(this, selectedCharacter.style, selectedCharacter.accent);
        LinearLayout.LayoutParams av = new LinearLayout.LayoutParams(dp(48), dp(48));
        av.leftMargin = dp(10);
        header.addView(avatar, av);
        LinearLayout titleBox = column();
        titleBox.setPadding(dp(10), 0, 0, 0);
        titleBox.addView(label(selectedCharacter.name, 16, COLOR_TEXT, true));
        titleBox.addView(label("голосовой чат • локальный ИИ", 11, COLOR_MUTED, false));
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        Button clear = button("↺", Color.rgb(47, 55, 82));
        clear.setMinWidth(dp(45));
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Очистить диалог?")
                .setMessage("История этого персонажа будет удалена.")
                .setNegativeButton("Нет", null)
                .setPositiveButton("Очистить", (d, w) -> {
                    chatHistory.clear();
                    chatHistory.add(new ChatMessage(false, greeting(selectedCharacter)));
                    saveHistory();
                    showChat();
                }).show());
        header.addView(clear, new LinearLayout.LayoutParams(dp(48), dp(46)));
        page.addView(header);

        messageScroll = new ScrollView(this);
        messageScroll.setFillViewport(true);
        messageColumn = column();
        messageColumn.setPadding(dp(14), dp(12), dp(14), dp(16));
        messageScroll.addView(messageColumn);
        page.addView(messageScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        renderHistory();

        LinearLayout composer = row();
        composer.setPadding(dp(10), dp(8), dp(10), dp(10));
        composer.setBackgroundColor(Color.rgb(17, 20, 33));
        messageInput = new EditText(this);
        messageInput.setSingleLine(true);
        messageInput.setTextColor(COLOR_TEXT);
        messageInput.setHintTextColor(COLOR_MUTED);
        messageInput.setHint("Напиши сообщение…");
        messageInput.setTextSize(15);
        messageInput.setPadding(dp(14), dp(8), dp(14), dp(8));
        messageInput.setBackground(shape(Color.rgb(35, 40, 59), 22));
        composer.addView(messageInput, new LinearLayout.LayoutParams(0, dp(50), 1));

        Button mic = button("🎙", Color.rgb(66, 75, 110));
        LinearLayout.LayoutParams micLp = new LinearLayout.LayoutParams(dp(48), dp(48));
        micLp.leftMargin = dp(6);
        composer.addView(mic, micLp);
        mic.setOnClickListener(v -> startVoiceInput());

        sendButton = button("➤", Color.rgb(141, 70, 185));
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(dp(52), dp(48));
        sendLp.leftMargin = dp(6);
        composer.addView(sendButton, sendLp);
        sendButton.setOnClickListener(v -> sendCurrentMessage());
        page.addView(composer);
        setContentView(page);
    }

    private void renderHistory() {
        messageColumn.removeAllViews();
        for (ChatMessage m : chatHistory) addBubble(m);
        messageScroll.post(() -> messageScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void addBubble(ChatMessage m) {
        LinearLayout row = row();
        row.setGravity(m.user ? Gravity.END : Gravity.START);
        LinearLayout bubble = column();
        bubble.setPadding(dp(13), dp(10), dp(13), dp(8));
        bubble.setBackground(shape(m.user ? Color.rgb(83, 55, 126) : Color.rgb(31, 37, 55), 18));
        TextView text = label(m.text, 15, COLOR_TEXT, false);
        text.setGravity(Gravity.TOP | Gravity.START);
        text.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.78f));
        bubble.addView(text);
        if (!m.user) {
            TextView speak = label("▶  Слушать", 12, Color.rgb(165, 190, 255), true);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, dp(28));
            slp.topMargin = dp(4);
            bubble.addView(speak, slp);
            speak.setOnClickListener(v -> speakText(m.text));
        }
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
        bp.bottomMargin = dp(9);
        row.addView(bubble, bp);
        messageColumn.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void sendCurrentMessage() {
        String text = messageInput.getText().toString().trim();
        if (text.isEmpty() || selectedCharacter == null) return;
        messageInput.setText("");
        chatHistory.add(new ChatMessage(true, text));
        saveHistory();
        addBubble(new ChatMessage(true, text));
        messageScroll.post(() -> messageScroll.fullScroll(View.FOCUS_DOWN));
        sendButton.setEnabled(false);
        sendButton.setAlpha(0.55f);

        worker.execute(() -> {
            String answer = null;
            String endpoint = prefs.getString("api_url", "");
            if (!endpoint.isEmpty()) {
                answer = askCloud(endpoint, prefs.getString("api_model", ""), prefs.getString("api_key", ""), selectedCharacter, chatHistory);
            }
            if (answer == null || answer.trim().isEmpty()) answer = localReply(selectedCharacter, text);
            final String result = answer;
            runOnUiThread(() -> {
                if (selectedCharacter == null) return;
                chatHistory.add(new ChatMessage(false, result));
                saveHistory();
                addBubble(new ChatMessage(false, result));
                messageScroll.post(() -> messageScroll.fullScroll(View.FOCUS_DOWN));
                sendButton.setEnabled(true);
                sendButton.setAlpha(1f);
            });
        });
    }

    private String localReply(Character c, String userText) {
        String s = userText.toLowerCase(Locale.ROOT);
        Random random = new Random();
        String[] jokes = {
                "Почему телевизор не спорит? У него всегда есть своя точка вещания.",
                "Я хотел рассказать шутку про Wi-Fi, но связь с юмором пропала.",
                "У загадки был брат — ребус. Они часто не могли договориться, кто из них сложнее."
        };
        String core;
        if (has(s, "привет", "здравств", "хай", "ку")) {
            core = "Привет! Рад снова видеть тебя в эфире. Что интересного произошло?";
        } else if (has(s, "кто ты", "расскажи о себе", "как тебя зовут")) {
            core = "Я " + c.name + ". " + c.description + " Можем поговорить, придумать историю или устроить мини-викторину.";
        } else if (has(s, "загад", "головолом", "ребус")) {
            core = "Лови загадку: «Чем больше из неё берёшь, тем больше она становится». Что это? Напиши свой вариант!";
        } else if (has(s, "шут", "смешн", "анекдот")) {
            core = jokes[random.nextInt(jokes.length)];
        } else if (has(s, "помоги", "объясни", "урок", "школ", "задач")) {
            core = "Давай разберёмся вместе. Напиши условие или тему, а я разделю её на понятные шаги и объясню без спешки.";
        } else if (has(s, "игр", "майнкрафт", "андроид", "телефон", "приложен")) {
            core = "О, техническая тема! Расскажи, что именно хочешь получить. Я помогу продумать идею, функции и возможные способы реализации.";
        } else if (has(s, "груст", "плохо", "пережива", "тревож")) {
            core = "Понимаю, что тема непростая. Можешь рассказать, что случилось. Я постараюсь спокойно выслушать и помочь разложить мысли по полочкам.";
        } else if (has(s, "что умеешь", "что можешь", "возможност")) {
            core = "Могу поддержать беседу, придумывать идеи, задавать загадки, объяснять темы, сочинять короткие истории и обсуждать игры и технологии.";
        } else if (s.endsWith("?")) {
            core = "Интересный вопрос! Давай уточним детали: что для тебя здесь самое важное? Я могу рассмотреть тему с нескольких сторон.";
        } else {
            String[] replies = {
                    "Я уловил твою мысль. Расскажешь об этом чуть подробнее?",
                    "Хм, это можно интересно развить. Что ты хотел бы узнать или придумать в первую очередь?",
                    "Принято! Давай продолжим: какой результат ты представляешь?",
                    "Любопытная тема. Я могу предложить идею, задать встречный вопрос или помочь составить план."
            };
            core = replies[random.nextInt(replies.length)];
        }

        if (c.id.equals("puzzle")) return "Ха! " + core + " В моём шоу ни одна деталь не случайна.";
        if (c.id.equals("vox")) return "Вот это уже звучит как отличный эфир! " + core + " Держим сигнал на максимуме!";
        if (c.id.equals("signal")) return "〔Сигнал стабилен〕 " + core;
        if (c.id.equals("retro")) return "Тёплый приём! " + core;
        return c.name + ": " + core;
    }

    private boolean has(String text, String... words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }

    private String askCloud(String endpoint, String model, String apiKey, Character c, ArrayList<ChatMessage> history) {
        HttpURLConnection connection = null;
        try {
            String urlText = endpoint.endsWith("/chat/completions") ? endpoint :
                    endpoint.replaceAll("/+$", "") + "/v1/chat/completions";
            URL url = new URL(urlText);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(18000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (!apiKey.isEmpty()) connection.setRequestProperty("Authorization", "Bearer " + apiKey);

            JSONObject body = new JSONObject();
            body.put("model", model.isEmpty() ? "default" : model);
            JSONArray messages = new JSONArray();
            JSONObject system = new JSONObject();
            system.put("role", "system");
            system.put("content", "Ты — " + c.name + ". " + c.description +
                    " Отвечай естественно и дружелюбно по-русски. Не копируй готовые реплики из сериалов. Не утверждай, что являешься реальным человеком.");
            messages.put(system);
            int start = Math.max(0, history.size() - 12);
            for (int i = start; i < history.size(); i++) {
                ChatMessage m = history.get(i);
                JSONObject item = new JSONObject();
                item.put("role", m.user ? "user" : "assistant");
                item.put("content", m.text);
                messages.put(item);
            }
            body.put("messages", messages);

            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(data);
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) return null;
            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
            }
            if (code < 200 || code >= 300) return null;
            JSONObject json = new JSONObject(response.toString());
            return json.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content").trim();
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void startVoiceInput() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_AUDIO_PERMISSION);
            return;
        }
        launchVoiceRecognizer();
    }

    private void launchVoiceRecognizer() {
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU");
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Говори — персонаж слушает");
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            startActivityForResult(intent, REQUEST_VOICE);
        } catch (Exception e) {
            Toast.makeText(this, "На устройстве не найдено приложение распознавания речи", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQUEST_AUDIO_PERMISSION) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) launchVoiceRecognizer();
            else Toast.makeText(this, "Для голосового ввода нужен доступ к микрофону", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_VOICE && resultCode == RESULT_OK && data != null && messageInput != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                messageInput.setText(results.get(0));
                sendCurrentMessage();
            }
        }
    }

    private void speakText(String text) {
        if (!ttsReady || tts == null) {
            Toast.makeText(this, "Русский голосовой пакет пока недоступен", Toast.LENGTH_SHORT).show();
            return;
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "screen_companions_voice");
    }

    @Override
    public void onBackPressed() {
        if (selectedCharacter != null) {
            selectedCharacter = null;
            showHome();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        worker.shutdownNow();
        super.onDestroy();
    }

    private static class Character {
        final String id;
        final String name;
        final String subtitle;
        final String description;
        final int accent;
        final int style;

        Character(String id, String name, String subtitle, String description, int accent, int style) {
            this.id = id;
            this.name = name;
            this.subtitle = subtitle;
            this.description = description;
            this.accent = accent;
            this.style = style;
        }
    }

    private static class ChatMessage {
        final boolean user;
        final String text;
        ChatMessage(boolean user, String text) {
            this.user = user;
            this.text = text;
        }
    }

    private static class CharacterAvatar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int style;
        private final int accent;

        CharacterAvatar(Activity context, int style, int accent) {
            super(context);
            this.style = style;
            this.accent = accent;
        }

        private void fill(Canvas c, int color) {
            p.setColor(color);
            p.setStyle(Paint.Style.FILL);
        }

        private void stroke(Canvas c, int color, float width) {
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float s = Math.min(w, h);
            canvas.save();
            canvas.scale(s / 100f, s / 100f);
            fill(canvas, Color.rgb(13, 17, 30));
            canvas.drawRoundRect(0, 0, 100, 100, 20, 20, p);

            if (style == 0) {
                int[] stripes = {Color.rgb(255, 211, 75), Color.rgb(62, 224, 222), Color.rgb(73, 223, 87),
                        Color.rgb(222, 75, 174), Color.rgb(239, 51, 79), Color.rgb(83, 75, 235)};
                for (int i = 0; i < stripes.length; i++) {
                    fill(canvas, stripes[i]);
                    canvas.drawRect(i * 17f, 64, (i + 1) * 17f + 1, 100, p);
                }
                fill(canvas, Color.rgb(249, 246, 229));
                canvas.drawOval(8, 8, 92, 82, p);
                fill(canvas, Color.rgb(179, 148, 193));
                canvas.drawOval(23, 26, 44, 52, p);
                canvas.drawOval(58, 25, 78, 51, p);
                fill(canvas, Color.BLACK);
                canvas.drawOval(30, 39, 38, 48, p);
                canvas.drawOval(64, 38, 72, 47, p);
                stroke(canvas, Color.BLACK, 4);
                canvas.drawArc(28, 43, 48, 62, 10, 145, false, p);
                canvas.drawArc(56, 42, 77, 60, 20, 140, false, p);
            } else {
                fill(canvas, Color.rgb(31, 36, 55));
                canvas.drawRoundRect(8, 8, 92, 88, 14, 14, p);
                stroke(canvas, accent, 4);
                canvas.drawRoundRect(8, 8, 92, 88, 14, 14, p);
                fill(canvas, style == 1 ? Color.rgb(211, 42, 72) : style == 2 ? Color.rgb(37, 87, 139) : Color.rgb(39, 112, 88));
                canvas.drawRoundRect(15, 17, 85, 77, 10, 10, p);
                fill(canvas, style == 1 ? Color.rgb(255, 205, 217) : Color.rgb(218, 249, 244));
                canvas.drawOval(29, 34, 43, 51, p);
                canvas.drawOval(57, 34, 71, 51, p);
                fill(canvas, Color.rgb(15, 18, 30));
                canvas.drawOval(34, 39, 40, 47, p);
                canvas.drawOval(62, 39, 68, 47, p);
                stroke(canvas, Color.rgb(15, 18, 30), 3);
                canvas.drawArc(36, 46, 66, 66, 10, 160, false, p);
                stroke(canvas, accent, 3);
                canvas.drawLine(50, 8, 50, 0, p);
                canvas.drawCircle(50, 0, 4, p);
                fill(canvas, accent);
                canvas.drawRoundRect(31, 88, 69, 94, 3, 3, p);
            }
            canvas.restore();
        }
    }
}
