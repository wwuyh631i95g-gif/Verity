package com.verity.infinitecraft;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String STATE_PREFS = "infinite_craft_state";
    private static final String SETTINGS_PREFS = "infinite_craft_settings";

    final ArrayList<CraftNode> nodes = new ArrayList<>();
    final LinkedHashMap<String, CraftItem> inventory = new LinkedHashMap<>();
    private long nextId = 1;
    private String pendingPlacement = null;
    private long pendingCombineId = -1;
    private boolean busy = false;

    private LinearLayout root;
    private LinearLayout shelf;
    private TextView statusView;
    private TextView craftTab;
    private TextView worldTab;
    private BoardView board;
    private boolean worldMode = false;
    private final Handler animationHandler = new Handler();
    private final Runnable animationTick = new Runnable() {
        @Override public void run() {
            if (BuildConfig.MOTION_ENABLED && board != null && !isFinishing()) {
                board.invalidate();
                animationHandler.postDelayed(this, 240);
            }
        }
    };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(13, 19, 29));
        window.setNavigationBarColor(Color.rgb(13, 19, 29));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        restoreState();
        ensureStarterItems();
        buildInterface();
        refreshShelf();
        refreshBoard();
        updateStatus("Выбери слово внизу, затем коснись карты. Перетащи два слова друг на друга, чтобы смешать их.");
    }

    @Override protected void onResume() {
        super.onResume();
        if (BuildConfig.MOTION_ENABLED) animationHandler.postDelayed(animationTick, 240);
    }

    @Override protected void onPause() {
        super.onPause();
        animationHandler.removeCallbacks(animationTick);
        saveState();
    }

    private void buildInterface() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(13, 19, 29));
        root.setPadding(dp(12), dp(8), dp(12), dp(8));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = label("VERITY · ALchemy", 17, Color.WHITE, true);
        TextView subtitle = label(variantName(), 10, Color.rgb(132, 166, 194), false);
        titleBox.addView(title);
        titleBox.addView(subtitle);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1f));
        header.addView(actionButton("МИРЫ", Color.rgb(34, 57, 75), v -> showWorldMenu()));
        header.addView(space(dp(6), 1));
        header.addView(actionButton("ИИ ⚙", Color.rgb(48, 65, 91), v -> showAiSettings()));
        root.addView(header);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(0, dp(10), 0, dp(5));
        craftTab = tab("🧪  КРАФТ", false);
        worldTab = tab("🌍  МИР", true);
        tabs.addView(craftTab, new LinearLayout.LayoutParams(0, dp(40), 1f));
        tabs.addView(space(dp(7), 1));
        tabs.addView(worldTab, new LinearLayout.LayoutParams(0, dp(40), 1f));
        root.addView(tabs);

        statusView = label("", 11, Color.rgb(185, 204, 221), false);
        statusView.setMinHeight(dp(34));
        statusView.setGravity(Gravity.CENTER_VERTICAL);
        statusView.setPadding(dp(5), 0, dp(5), 0);
        root.addView(statusView);

        board = new BoardView(this, this);
        board.setWorldMode(false);
        LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        boardParams.topMargin = dp(2);
        boardParams.bottomMargin = dp(8);
        root.addView(board, boardParams);

        TextView shelfTitle = label("ОТКРЫТЫЕ СЛОВА · КОСНИСЬ, ЧТОБЫ ВЫБРАТЬ", 10,
                Color.rgb(132, 166, 194), true);
        shelfTitle.setPadding(dp(4), dp(4), 0, dp(5));
        root.addView(shelfTitle);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        shelf = new LinearLayout(this);
        shelf.setOrientation(LinearLayout.HORIZONTAL);
        scroll.addView(shelf);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, dp(48)));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(8), 0, 0);
        actions.addView(actionButton("＋ НОВОЕ СЛОВО", Color.rgb(34, 72, 81), v -> showCustomWordDialog()),
                new LinearLayout.LayoutParams(0, dp(39), 1f));
        actions.addView(space(dp(7), 1));
        actions.addView(actionButton("СБРОСИТЬ", Color.rgb(66, 49, 58), v -> confirmReset()),
                new LinearLayout.LayoutParams(dp(112), dp(39)));
        root.addView(actions);
    }

    private String variantName() {
        String f = BuildConfig.FLAVOR;
        if ("glyph".equals(f)) return "1 · СИМВОЛЫ / СТАТИЧНО";
        if ("vector".equals(f)) return "2 · ВЕКТОРНЫЙ КОД / ТЕСТ";
        if ("glyphMotion".equals(f)) return "3 · СИМВОЛЫ / АНИМАЦИЯ";
        if ("vectorMotion".equals(f)) return "4 · ВЕКТОРНЫЙ КОД / АНИМАЦИЯ";
        return "ALCHEMY WORLDS";
    }

    private TextView tab(String text, boolean world) {
        TextView view = actionButton(text, Color.rgb(28, 42, 57), v -> setWorldMode(world));
        return view;
    }

    private void setWorldMode(boolean enabled) {
        worldMode = enabled;
        craftTab.setBackground(makeBackground(enabled ? Color.rgb(28, 42, 57) : Color.rgb(45, 98, 117)));
        worldTab.setBackground(makeBackground(enabled ? Color.rgb(45, 98, 117) : Color.rgb(28, 42, 57)));
        board.setWorldMode(enabled);
        board.setSelected(pendingCombineId);
        updateStatus(enabled
                ? "Те же координаты, но вместо слов показаны 2D-объекты. Перетаскивай их по миру."
                : "Перемещай слова по полю и соединяй два элемента касанием или перетаскиванием.");
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private TextView actionButton(String text, int color, View.OnClickListener listener) {
        TextView button = label(text, 11, Color.WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setBackground(makeBackground(color));
        button.setOnClickListener(listener);
        return button;
    }

    private GradientDrawable makeBackground(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(13));
        drawable.setStroke(dp(1), Color.argb(55, 190, 218, 241));
        return drawable;
    }

    private View space(int width, int height) {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(width, height));
        return view;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void ensureStarterItems() {
        addItemIfMissing("Вода", "Чистая вода.");
        addItemIfMissing("Огонь", "Источник тепла и света.");
        addItemIfMissing("Земля", "Основа твёрдого мира.");
        addItemIfMissing("Воздух", "Невидимая стихия.");
        if (nodes.isEmpty()) {
            nodes.add(new CraftNode(nextId++, "Вода", 0.25f, 0.30f));
            nodes.add(new CraftNode(nextId++, "Огонь", 0.75f, 0.30f));
            nodes.add(new CraftNode(nextId++, "Земля", 0.25f, 0.68f));
            nodes.add(new CraftNode(nextId++, "Воздух", 0.75f, 0.68f));
        }
    }

    private void addItemIfMissing(String name, String description) {
        if (!inventory.containsKey(name)) inventory.put(name, new CraftItem(name, description));
    }

    private void refreshShelf() {
        if (shelf == null) return;
        shelf.removeAllViews();
        for (String name : inventory.keySet()) {
            CraftItem item = inventory.get(name);
            TextView chip = label(name, 12, Color.WHITE, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(13), 0, dp(13), 0);
            GradientDrawable bg = makeBackground(Color.rgb(31, 45, 60));
            bg.setStroke(dp(1), item == null ? Color.GRAY : item.color);
            chip.setBackground(bg);
            chip.setOnClickListener(v -> {
                pendingPlacement = name;
                pendingCombineId = -1;
                board.setSelected(-1);
                updateStatus("Выбрано: " + name + ". Теперь коснись нужного места на карте.");
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(38));
            lp.rightMargin = dp(7);
            shelf.addView(chip, lp);
        }
    }

    void onEmptyBoardTap(float x, float y) {
        if (pendingPlacement != null) {
            addNode(pendingPlacement, x, y);
            updateStatus("Размещено: " + pendingPlacement + ". Выбери ещё слово или соедини два элемента.");
            pendingPlacement = null;
            return;
        }
        pendingCombineId = -1;
        board.setSelected(-1);
        updateStatus("Коснись слова, чтобы выбрать его, или выбери новое слово внизу.");
    }

    void onNodeTapped(CraftNode node) {
        if (busy) return;
        pendingPlacement = null;
        if (pendingCombineId == -1) {
            pendingCombineId = node.id;
            board.setSelected(node.id);
            updateStatus("Выбрано «" + node.itemName + "». Теперь коснись второго слова для объединения.");
            return;
        }
        if (pendingCombineId == node.id) {
            pendingCombineId = -1;
            board.setSelected(-1);
            updateStatus("Выбор отменён.");
            return;
        }
        CraftNode first = findNode(pendingCombineId);
        pendingCombineId = -1;
        board.setSelected(-1);
        if (first != null) combineNodes(first, node);
    }

    void onNodeMoved() {
        pendingCombineId = -1;
        board.setSelected(-1);
        saveState();
        updateStatus("Объект перемещён. Его положение одинаково в режимах «Крафт» и «Мир».");
    }

    void combineNodes(CraftNode first, CraftNode second) {
        if (first == null || second == null || first.id == second.id || busy) return;
        CraftItem a = inventory.get(first.itemName);
        CraftItem b = inventory.get(second.itemName);
        if (a == null || b == null) return;
        busy = true;
        pendingCombineId = -1;
        pendingPlacement = null;
        board.setSelected(-1);
        updateStatus("Соединяю «" + a.name + "» + «" + b.name + "»…");
        AiEngine.combine(this, a, b, (item, fromAi, message) -> runOnUiThread(() -> {
            busy = false;
            if (item == null) {
                updateStatus("Не удалось создать результат. Попробуй ещё раз.");
                return;
            }
            inventory.put(item.name, item);
            float nx = (first.x + second.x) / 2f;
            float ny = (first.y + second.y) / 2f + 0.13f;
            if (ny > 0.88f) ny = Math.max(0.13f, (first.y + second.y) / 2f - 0.13f);
            nodes.add(new CraftNode(nextId++, item.name, nx, ny));
            refreshShelf();
            refreshBoard();
            saveState();
            String mode = fromAi ? "ИИ" : "локальный рецепт";
            updateStatus("ОТКРЫТИЕ: " + item.name + " · " + mode + ". " + item.description);
        }));
    }

    private CraftNode findNode(long id) {
        for (CraftNode node : nodes) if (node.id == id) return node;
        return null;
    }

    private void addNode(String name, float x, float y) {
        if (!inventory.containsKey(name)) addItemIfMissing(name, "");
        nodes.add(new CraftNode(nextId++, name, x, y));
        refreshBoard();
        saveState();
    }

    int itemColor(String name) {
        CraftItem item = inventory.get(name);
        return item == null ? Color.rgb(128, 170, 192) : item.color;
    }

    private void refreshBoard() {
        if (board != null) board.invalidate();
    }

    private void updateStatus(String message) {
        if (statusView != null) statusView.setText(message);
    }

    private void showCustomWordDialog() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Например: Камень");
        new AlertDialog.Builder(this)
                .setTitle("Добавить своё слово")
                .setMessage("Слово появится в коллекции. Затем его можно разместить на карте.")
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    addItemIfMissing(name, "Пользовательский элемент.");
                    refreshShelf();
                    pendingPlacement = name;
                    updateStatus("Добавлено «" + name + "». Коснись карты, чтобы разместить.");
                }).show();
    }

    private void showAiSettings() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(10), dp(18), dp(4));
        EditText endpoint = field("Адрес API", "https://openrouter.ai/api/v1/chat/completions");
        EditText model = field("Модель", "openai/gpt-4o-mini");
        EditText key = field("API-ключ", "");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setSingleLine(true);

        android.content.SharedPreferences prefs = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE);
        endpoint.setText(prefs.getString("endpoint", "https://openrouter.ai/api/v1/chat/completions"));
        model.setText(prefs.getString("model", "openai/gpt-4o-mini"));
        key.setText(prefs.getString("api_key", ""));

        form.addView(label("Поддерживается API с форматом OpenAI Chat Completions.", 12,
                Color.rgb(188, 206, 220), false));
        form.addView(endpoint);
        form.addView(model);
        form.addView(key);
        TextView note = label("Без ключа игра работает офлайн с набором быстрых рецептов. " +
                "Ключ хранится в настройках приложения и отправляется только на указанный тобой адрес. " +
                "Не вставляй сюда чужой ключ.", 11, Color.rgb(139, 165, 187), false);
        note.setPadding(0, dp(8), 0, 0);
        form.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        new AlertDialog.Builder(this)
                .setTitle("Подключение нейросети")
                .setView(scroll)
                .setNegativeButton("Отмена", null)
                .setNeutralButton("Очистить ключ", (d, w) -> {
                    prefs.edit().remove("api_key").apply();
                    Toast.makeText(this, "Ключ удалён из приложения", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Сохранить", (d, w) -> {
                    prefs.edit()
                            .putString("endpoint", endpoint.getText().toString().trim())
                            .putString("model", model.getText().toString().trim())
                            .putString("api_key", key.getText().toString().trim())
                            .apply();
                    Toast.makeText(this, "Настройки ИИ сохранены", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private EditText field(String hint, String fallback) {
        EditText edit = new EditText(this);
        edit.setTextColor(Color.WHITE);
        edit.setHintTextColor(Color.rgb(129, 151, 169));
        edit.setHint(hint);
        edit.setSingleLine(true);
        edit.setText(fallback);
        edit.setTextSize(13);
        return edit;
    }

    private void showWorldMenu() {
        String[] actions = {"Сохранить текущий мир", "Открыть сохранённый мир", "Создать новый мир"};
        new AlertDialog.Builder(this)
                .setTitle("Мои миры")
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) saveCurrentWorld();
                    else if (which == 1) openSavedWorld();
                    else confirmNewWorld();
                }).show();
    }

    private void saveCurrentWorld() {
        EditText name = field("Название мира", "Мой мир");
        name.setText("Мой мир");
        new AlertDialog.Builder(this)
                .setTitle("Сохранить карту")
                .setView(name)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String title = name.getText().toString().trim();
                    if (title.isEmpty()) title = "Мой мир";
                    try {
                        JSONObject worlds = new JSONObject(getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
                                .getString("worlds", "{}"));
                        worlds.put(title, serializeState());
                        getSharedPreferences(STATE_PREFS, MODE_PRIVATE).edit()
                                .putString("worlds", worlds.toString()).apply();
                        Toast.makeText(this, "Мир «" + title + "» сохранён", Toast.LENGTH_SHORT).show();
                    } catch (Exception ex) {
                        Toast.makeText(this, "Не удалось сохранить мир", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void openSavedWorld() {
        try {
            JSONObject worlds = new JSONObject(getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
                    .getString("worlds", "{}"));
            if (worlds.length() == 0) {
                Toast.makeText(this, "Пока нет сохранённых миров", Toast.LENGTH_SHORT).show();
                return;
            }
            ArrayList<String> names = new ArrayList<>();
            Iterator<String> it = worlds.keys();
            while (it.hasNext()) names.add(it.next());
            String[] options = names.toArray(new String[0]);
            new AlertDialog.Builder(this).setTitle("Открыть мир")
                    .setItems(options, (d, which) -> {
                        try {
                            loadState(worlds.getString(options[which]));
                            Toast.makeText(this, "Открыт мир: " + options[which], Toast.LENGTH_SHORT).show();
                        } catch (Exception ex) {
                            Toast.makeText(this, "Не удалось открыть карту", Toast.LENGTH_SHORT).show();
                        }
                    }).show();
        } catch (Exception ex) {
            Toast.makeText(this, "Список миров пока пуст", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmNewWorld() {
        new AlertDialog.Builder(this).setTitle("Создать новый мир?")
                .setMessage("Текущая карта останется в автосохранении. Новый мир начнётся с четырёх стихий.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Создать", (d, w) -> {
                    nodes.clear();
                    inventory.clear();
                    nextId = 1;
                    pendingPlacement = null;
                    pendingCombineId = -1;
                    ensureStarterItems();
                    refreshShelf();
                    refreshBoard();
                    saveState();
                    updateStatus("Новый мир создан. Расставляй стихии и открывай новые слова.");
                }).show();
    }

    private void confirmReset() {
        new AlertDialog.Builder(this).setTitle("Сбросить текущий мир?")
                .setMessage("Все элементы на текущей карте вернутся к начальным четырём стихиям.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сбросить", (d, w) -> {
                    nodes.clear();
                    inventory.clear();
                    nextId = 1;
                    pendingPlacement = null;
                    pendingCombineId = -1;
                    ensureStarterItems();
                    refreshShelf();
                    refreshBoard();
                    saveState();
                    updateStatus("Поле сброшено. Начни новое сочетание.");
                }).show();
    }

    private String serializeState() throws JSONException {
        JSONObject root = new JSONObject();
        JSONArray items = new JSONArray();
        for (CraftItem item : inventory.values()) items.put(item.toJson());
        JSONArray placed = new JSONArray();
        for (CraftNode node : nodes) placed.put(node.toJson());
        root.put("items", items);
        root.put("nodes", placed);
        root.put("nextId", nextId);
        return root.toString();
    }

    private void saveState() {
        try {
            getSharedPreferences(STATE_PREFS, MODE_PRIVATE).edit()
                    .putString("current", serializeState()).apply();
        } catch (Exception ignored) { }
    }

    private void restoreState() {
        String saved = getSharedPreferences(STATE_PREFS, MODE_PRIVATE).getString("current", "");
        if (!saved.isEmpty()) {
            try { loadState(saved); } catch (Exception ignored) { }
        }
    }

    private void loadState(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        inventory.clear();
        nodes.clear();
        JSONArray items = root.optJSONArray("items");
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject object = items.optJSONObject(i);
                if (object == null) continue;
                CraftItem item = CraftItem.fromJson(object);
                inventory.put(item.name, item);
            }
        }
        JSONArray placed = root.optJSONArray("nodes");
        if (placed != null) {
            for (int i = 0; i < placed.length(); i++) {
                JSONObject object = placed.optJSONObject(i);
                if (object == null) continue;
                CraftNode node = CraftNode.fromJson(object);
                if (inventory.containsKey(node.itemName)) nodes.add(node);
            }
        }
        nextId = Math.max(1, root.optLong("nextId", nodes.size() + 1));
        pendingPlacement = null;
        pendingCombineId = -1;
        ensureStarterItems();
        refreshShelf();
        refreshBoard();
        saveState();
    }
}