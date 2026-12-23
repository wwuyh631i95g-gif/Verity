package com.verity.aethernet;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.database.Cursor;
import android.net.Uri;
import android.net.VpnService;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

public final class MainActivity extends Activity {
    private static final int PICK_UPLOAD = 2101;
    private static final int PICK_SHARE = 2102;
    private static final int PERM_WIFI = 2201;
    private static final int PERM_BT = 2202;
    private static final int PERM_MESH = 2203;
    private static final int C_BG = Color.rgb(7, 19, 33);
    private static final int C_PANEL = Color.argb(150, 25, 48, 67);
    private static final int C_TEAL = Color.rgb(87, 225, 210);
    private static final int C_TEXT = Color.rgb(239, 247, 250);
    private static final int C_MUTED = Color.rgb(161, 185, 198);

    private LinearLayout root;
    private LinearLayout body;
    private ScrollView scroll;
    private int currentTab = 0;
    private ConnectivityManager connectivity;
    private WifiManager wifi;
    private NetworkCallbackHolder wifiCallback;
    private final List<ScanResult> openNetworks = new ArrayList<>();
    private AetherNodeServer node;
    private WebView browser;
    private EditText browserAddress;
    private TextView nodeState;
    private SharedPreferences prefs;
    private AetherMeshManager mesh;
    private LinearLayout meshPeersList;
    private LinearLayout meshRemoteList;
    private TextView meshStatus;
    private final Map<String, JSONArray> remoteIndexes = new HashMap<>();
    private final Map<String, String> remotePeerNames = new HashMap<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        connectivity = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        wifi = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        prefs = getSharedPreferences("aether_settings", MODE_PRIVATE);
        node = new AetherNodeServer(new File(getFilesDir(), "aethernet"));
        mesh = new AetherMeshManager(this, node.getStorageDir(), new AetherMeshManager.Listener() {
            @Override public void onStatus(String message) {
                runOnUiThread(() -> { if (meshStatus != null) meshStatus.setText(message); });
            }
            @Override public void onPeerFound(String endpointId, String name) {
                runOnUiThread(() -> refreshMeshPeers());
            }
            @Override public void onPeerLost(String endpointId) {
                runOnUiThread(() -> {
                    remoteIndexes.remove(endpointId);
                    remotePeerNames.remove(endpointId);
                    refreshMeshPeers();
                    refreshRemoteLibrary();
                });
            }
            @Override public void onConnectionRequest(String endpointId, String name, String authenticationDigits) {
                runOnUiThread(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Запрос AetherNet")
                        .setMessage("Устройство: " + name + "\\nПроверь, что код на обоих устройствах совпадает:\\n\\n" + authenticationDigits + "\\n\\nПринимай запрос только от человека, которому доверяешь.")
                        .setPositiveButton("ПОДТВЕРДИТЬ", (dialog, which) -> mesh.acceptConnection(endpointId))
                        .setNegativeButton("ОТКЛОНИТЬ", (dialog, which) -> mesh.rejectConnection(endpointId))
                        .show());
            }
            @Override public void onConnected(String endpointId, String name) {
                runOnUiThread(() -> {
                    if (meshStatus != null) meshStatus.setText("Соединено с " + name + ". Обмениваемся каталогами.");
                    sendMeshIndex(endpointId);
                    refreshMeshPeers();
                });
            }
            @Override public void onDisconnected(String endpointId) {
                runOnUiThread(() -> {
                    remoteIndexes.remove(endpointId);
                    remotePeerNames.remove(endpointId);
                    refreshMeshPeers();
                    refreshRemoteLibrary();
                });
            }
            @Override public void onMessage(String endpointId, String message) {
                handleMeshMessage(endpointId, message);
            }
            @Override public void onFileReceived(File file) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Получено в AetherNet: " + file.getName(), Toast.LENGTH_LONG).show();
                    if (currentTab == 1) showTab(1);
                });
            }
        });
        buildShell();
        showTab(0);
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff071321, 0xff10263a, 0xff111a33});
        root.setBackground(bg);
        root.setPadding(dp(16), dp(12), dp(16), dp(9));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        TextView logo = new TextView(this);
        logo.setText("A");
        logo.setTextColor(C_TEAL);
        logo.setTextSize(27);
        logo.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable logoBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff1a5362, 0xff202f59});
        logoBg.setCornerRadius(dp(15));
        logoBg.setStroke(dp(1), 0x9957e1d2);
        logo.setBackground(logoBg);
        header.addView(logo, new LinearLayout.LayoutParams(dp(48), dp(48)));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(12), 0, 0, 0);
        TextView name = text("VERITY AETHERNET", 15, C_TEXT, true);
        TextView sub = text("DISTRIBUTED NETWORK PLATFORM", 9, C_MUTED, true);
        brand.addView(name);
        brand.addView(sub);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView version = text("Ω  1.1", 11, C_TEAL, true);
        header.addView(version);
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(54)));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(12), 0, dp(18));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(4), dp(8), dp(4), dp(2));
        String[] labels = {"Главная", "AetherNet", "Сети", "VPN / Web"};
        for (int i = 0; i < labels.length; i++) {
            final int tab = i;
            TextView item = new TextView(this);
            item.setText(labels[i]);
            item.setTextSize(10);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(3), dp(12), dp(3), dp(12));
            item.setTextColor(C_MUTED);
            item.setOnClickListener(v -> showTab(tab));
            nav.addView(item, new LinearLayout.LayoutParams(0, dp(44), 1));
        }
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(50)));
        setContentView(root);
    }

    private void showTab(int tab) {
        currentTab = tab;
        body.removeAllViews();
        browser = null;
        switch (tab) {
            case 1: renderAetherNet(); break;
            case 2: renderConnections(); break;
            case 3: renderVpnAndWeb(); break;
            default: renderHome(); break;
        }
    }

    private void renderHome() {
        addEyebrow(body, "YOUR NETWORK. YOUR SPACE.");
        addText(body, "Интернет без лишних действий", 25, C_TEXT, true);
        addText(body, "Одна панель для подключения, локальной сети AetherNet, обмена файлами и защищённого веб-доступа.", 13, C_MUTED, false);
        LinearLayout hero = card();
        addText(hero, "AETHER ACCESS", 11, C_TEAL, true);
        TextView state = text(connectionSummary(), 19, C_TEXT, true);
        hero.addView(state);
        TextView detail = text(connectionDetail(), 12, C_MUTED, false);
        detail.setPadding(0, dp(5), 0, dp(10));
        hero.addView(detail);
        addButton(hero, "ПРОВЕРИТЬ ПОДКЛЮЧЕНИЕ", true, () -> {
            state.setText(connectionSummary());
            detail.setText(connectionDetail());
            if (!hasValidatedInternet()) {
                Toast.makeText(this, "Глобальный интернет не найден. Ищем доступные открытые Wi-Fi сети.", Toast.LENGTH_LONG).show();
                showTab(2);
                requestWifiScan();
            }
        });
        body.addView(hero, cardParams());

        LinearLayout own = card();
        addText(own, "AETHERNET Ω", 11, C_TEAL, true);
        addText(own, "Собственное пространство контента", 18, C_TEXT, true);
        addText(own, "Загружай файлы, создавай страницы и открывай локальный узел AetherNet даже без внешнего интернета.", 12, C_MUTED, false);
        addButton(own, node.isRunning() ? "ОТКРЫТЬ МОЙ УЗЕЛ" : "ЗАПУСТИТЬ МОЙ УЗЕЛ", true, () -> {
            if (!node.isRunning()) {
                boolean ok = node.start();
                Toast.makeText(this, ok ? "Узел запускается" : "Не удалось запустить узел", Toast.LENGTH_SHORT).show();
            }
            showTab(1);
        });
        body.addView(own, cardParams());

        LinearLayout quick = card();
        addText(quick, "БЫСТРЫЕ ИНСТРУМЕНТЫ", 11, C_TEAL, true);
        addButton(quick, "Найти открытые Wi-Fi сети", false, () -> { showTab(2); requestWifiScan(); });
        addButton(quick, "Открыть браузер и поиск", false, () -> showTab(3));
        addButton(quick, "Передать файл через Bluetooth / другое приложение", false, this::pickShareFile);
        body.addView(quick, cardParams());

        LinearLayout note = card();
        addText(note, "ЧЕСТНЫЙ СТАТУС", 11, 0xffffd18a, true);
        addText(note, "Приложение использует реально доступные каналы. Оно не создаёт мобильный сигнал из пустоты и не подключается к чужому интернету без разрешения. AetherNet в этой версии — автономное хранилище и локальный веб-узел, доступный другим устройствам в той же локальной сети.", 12, C_MUTED, false);
        body.addView(note, cardParams());
    }

    private void renderAetherNet() {
        addEyebrow(body, "THE PRIVATE WEB");
        addText(body, "Твой собственный интернет", 25, C_TEXT, true);
        addText(body, "AetherNet хранит страницы и файлы на устройстве. Узел публикует их в локальной сети, а браузеры других устройств могут открывать и скачивать контент по ссылке.", 13, C_MUTED, false);

        LinearLayout meshCard = card();
        addText(meshCard, "AETHERNET MESH · OFFLINE PEER WEB", 11, C_TEAL, true);
        addText(meshCard, "Собственная сеть между устройствами", 18, C_TEXT, true);
        addText(meshCard, "Телефоны с AetherNet могут находить друг друга поблизости и передавать опубликованные страницы и файлы напрямую через Bluetooth / Wi-Fi Direct. SIM и внешний интернет для такого локального обмена не нужны. На обоих телефонах должно быть запущено обнаружение, а каждое соединение подтверждается пользователями.", 12, C_MUTED, false);
        meshStatus = text("Поиск не запущен", 12, C_TEAL, true);
        meshStatus.setPadding(0, dp(7), 0, dp(8));
        meshCard.addView(meshStatus);
        addButton(meshCard, "НАЙТИ УЗЛЫ И ОПУБЛИКОВАТЬ МОЙ УЗЕЛ", true, this::requestMeshPermissions);
        addButton(meshCard, "ОСТАНОВИТЬ ОБНАРУЖЕНИЕ", false, () -> {
            mesh.stopDiscoveryAndAdvertising();
            if (meshStatus != null) meshStatus.setText("Обнаружение остановлено");
        });
        addButton(meshCard, "ОТКЛЮЧИТЬ ВСЕ УЗЛЫ", false, () -> mesh.disconnectAll());
        addText(meshCard, "НАЙДЕННЫЕ УЗЛЫ", 11, C_TEAL, true);
        meshPeersList = new LinearLayout(this);
        meshPeersList.setOrientation(LinearLayout.VERTICAL);
        meshCard.addView(meshPeersList);
        addText(meshCard, "КАТАЛОГ СОСЕДНИХ УЗЛОВ", 11, C_TEAL, true);
        meshRemoteList = new LinearLayout(this);
        meshRemoteList.setOrientation(LinearLayout.VERTICAL);
        meshCard.addView(meshRemoteList);
        body.addView(meshCard, cardParams());
        refreshMeshPeers();
        refreshRemoteLibrary();

        LinearLayout nodeCard = card();
        addText(nodeCard, "LOCAL NODE", 11, C_TEAL, true);
        nodeState = text(node.isRunning() ? "Узел активен" : "Узел остановлен", 19, C_TEXT, true);
        nodeCard.addView(nodeState);
        TextView address = text(node.isRunning() ? nodeAddress() : "Адрес появится после запуска узла", 12, C_MUTED, false);
        address.setPadding(0, dp(7), 0, dp(9));
        nodeCard.addView(address);
        addButton(nodeCard, node.isRunning() ? "ОСТАНОВИТЬ УЗЕЛ" : "ЗАПУСТИТЬ AETHERNET", true, () -> {
            if (node.isRunning()) {
                node.stop();
                nodeState.setText("Узел остановлен");
                address.setText("Остановлено");
            } else {
                boolean started = node.start();
                nodeState.setText(started ? "Запуск узла…" : "Не удалось запустить");
                new android.os.Handler(getMainLooper()).postDelayed(() -> {
                    nodeState.setText(node.isRunning() ? "Узел активен" : "Узел остановлен");
                    address.setText(node.isRunning() ? nodeAddress() : "Проверь, не занят ли порт 8787.");
                }, 700);
            }
        });
        addButton(nodeCard, "СКОПИРОВАТЬ АДРЕС УЗЛА", false, () -> {
            String url = node.getLanUrl();
            if (url == null) Toast.makeText(this, "Сначала запусти узел", Toast.LENGTH_SHORT).show();
            else {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("AetherNet node", url));
                Toast.makeText(this, "Адрес скопирован", Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(nodeCard, cardParams());

        LinearLayout actions = card();
        addText(actions, "PUBLISH", 11, C_TEAL, true);
        addText(actions, "Добавляй материалы в локальную сеть", 17, C_TEXT, true);
        addButton(actions, "ЗАГРУЗИТЬ ФАЙЛ В AETHERNET", true, this::pickUploadFile);
        addButton(actions, "СОЗДАТЬ СТРАНИЦУ / ПОСТ", false, this::createPage);
        addButton(actions, "ПЕРЕДАТЬ ФАЙЛ ЧЕРЕЗ BLUETOOTH", false, this::pickShareFile);
        body.addView(actions, cardParams());

        LinearLayout library = card();
        addText(library, "AETHER LIBRARY", 11, C_TEAL, true);
        addText(library, "Материалы на этом устройстве", 17, C_TEXT, true);
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Поиск по названию файла");
        styleInput(search);
        library.addView(search, new LinearLayout.LayoutParams(-1, dp(48)));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        library.addView(list);
        Runnable refresh = () -> populateFiles(list, search.getText().toString());
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(android.text.Editable e) {}
        });
        refresh.run();
        body.addView(library, cardParams());

        LinearLayout limit = card();
        addText(limit, "КАК РАБОТАЕТ AETHERNET СЕЙЧАС", 11, 0xffffd18a, true);
        addText(limit, "Узел доступен в пределах одной локальной сети или точки доступа, пока приложение запущено. Передаваемые данные идут по локальному HTTP без TLS: используй узел только в доверенной сети и не публикуй конфиденциальные файлы. Для доступа из любой точки мира потребуется публичный узел/сервер либо P2P-инфраструктура. Эта версия не выдаёт локальную сеть за глобальный интернет.", 12, C_MUTED, false);
        body.addView(limit, cardParams());
    }


    private void requestMeshPermissions() {
        List<String> needed = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED)
                needed.add(Manifest.permission.BLUETOOTH_ADVERTISE);
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                needed.add(Manifest.permission.BLUETOOTH_CONNECT);
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)
                needed.add(Manifest.permission.BLUETOOTH_SCAN);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED)
                needed.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        } else {
            String locationPermission = Build.VERSION.SDK_INT >= 29
                    ? Manifest.permission.ACCESS_FINE_LOCATION : Manifest.permission.ACCESS_COARSE_LOCATION;
            if (checkSelfPermission(locationPermission) != PackageManager.PERMISSION_GRANTED)
                needed.add(locationPermission);
        }
        if (!needed.isEmpty()) {
            requestPermissions(needed.toArray(new String[0]), PERM_MESH);
        } else {
            mesh.start();
            if (meshStatus != null) meshStatus.setText("Поиск и публикация запущены.");
        }
    }

    private void refreshMeshPeers() {
        if (meshPeersList == null || mesh == null) return;
        meshPeersList.removeAllViews();
        List<Map.Entry<String, String>> peers = mesh.getDiscoveredPeers();
        if (peers.isEmpty()) {
            meshPeersList.addView(text("Пока не найдено устройств. Запусти поиск на двух телефонах.", 11, C_MUTED, false));
            return;
        }
        for (Map.Entry<String, String> peer : peers) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout details = new LinearLayout(this);
            details.setOrientation(LinearLayout.VERTICAL);
            details.addView(text(peer.getValue(), 13, C_TEXT, true));
            boolean connected = false;
            for (Map.Entry<String, String> active : mesh.getConnectedPeers()) {
                if (active.getKey().equals(peer.getKey())) connected = true;
            }
            details.addView(text(connected ? "Соединение подтверждено" : "Рядом · ждёт подключения", 10, C_MUTED, false));
            row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
            if (!connected) {
                TextView connect = smallButton("ПОДКЛЮЧИТЬ", true, () -> mesh.requestConnection(peer.getKey()));
                row.addView(connect, new LinearLayout.LayoutParams(dp(112), dp(40)));
            }
            meshPeersList.addView(row);
            View divider = new View(this);
            divider.setBackgroundColor(0x3357e1d2);
            meshPeersList.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }
    }

    private void refreshRemoteLibrary() {
        if (meshRemoteList == null) return;
        meshRemoteList.removeAllViews();
        if (remoteIndexes.isEmpty()) {
            meshRemoteList.addView(text("После подтверждения соединения здесь появятся опубликованные файлы ближайших узлов.", 11, C_MUTED, false));
            return;
        }
        for (Map.Entry<String, JSONArray> peer : remoteIndexes.entrySet()) {
            String peerName = remotePeerNames.get(peer.getKey());
            meshRemoteList.addView(text(peerName == null ? "Соседний узел" : peerName, 13, C_TEAL, true));
            JSONArray files = peer.getValue();
            if (files == null || files.length() == 0) {
                meshRemoteList.addView(text("Узел пока ничего не опубликовал.", 11, C_MUTED, false));
                continue;
            }
            for (int i = 0; i < files.length(); i++) {
                JSONObject item = files.optJSONObject(i);
                if (item == null) continue;
                String name = item.optString("name", "file");
                long bytes = item.optLong("size", 0);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout label = new LinearLayout(this);
                label.setOrientation(LinearLayout.VERTICAL);
                label.addView(text(name, 12, C_TEXT, true));
                label.addView(text(formatBytes(bytes), 10, C_MUTED, false));
                row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
                TextView download = smallButton("ПОЛУЧИТЬ", false, () -> {
                    try {
                        JSONObject request = new JSONObject();
                        request.put("type", "GET");
                        request.put("name", name);
                        mesh.sendMessage(peer.getKey(), request.toString());
                        Toast.makeText(this, "Запрошен файл: " + name, Toast.LENGTH_SHORT).show();
                    } catch (Exception ignored) {}
                });
                row.addView(download, new LinearLayout.LayoutParams(dp(92), dp(38)));
                meshRemoteList.addView(row);
            }
        }
    }

    private void sendMeshIndex(String endpointId) {
        try {
            JSONObject index = new JSONObject();
            index.put("type", "INDEX");
            index.put("node", android.os.Build.MODEL == null ? "AetherNet node" : android.os.Build.MODEL);
            JSONArray files = new JSONArray();
            File[] local = node.getStorageDir().listFiles();
            if (local != null) {
                int count = 0;
                for (File file : local) {
                    if (!file.isFile() || file.getName().startsWith(".")) continue;
                    JSONObject item = new JSONObject();
                    item.put("name", file.getName());
                    item.put("size", file.length());
                    files.put(item);
                    if (++count >= 40) break;
                }
            }
            index.put("files", files);
            mesh.sendMessage(endpointId, index.toString());
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось отправить каталог AetherNet", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleMeshMessage(String endpointId, String raw) {
        runOnUiThread(() -> {
            try {
                JSONObject message = new JSONObject(raw);
                String type = message.optString("type", "");
                String name = safeFileName(message.optString("name", ""));
                if ("INDEX".equals(type)) {
                    remoteIndexes.put(endpointId, message.optJSONArray("files") == null
                            ? new JSONArray() : message.optJSONArray("files"));
                    remotePeerNames.put(endpointId, message.optString("node", "AetherNet node"));
                    refreshRemoteLibrary();
                } else if ("GET".equals(type)) {
                    File file = new File(node.getStorageDir(), name);
                    if (file.isFile()) {
                        JSONObject meta = new JSONObject();
                        meta.put("type", "FILE_META");
                        meta.put("name", file.getName());
                        mesh.sendMessage(endpointId, meta.toString());
                    }
                } else if ("FILE_META".equals(type)) {
                    mesh.expectIncomingFile(endpointId, name);
                    JSONObject ready = new JSONObject();
                    ready.put("type", "READY");
                    ready.put("name", name);
                    mesh.sendMessage(endpointId, ready.toString());
                } else if ("READY".equals(type)) {
                    File file = new File(node.getStorageDir(), name);
                    if (file.isFile()) mesh.sendFile(endpointId, file);
                }
            } catch (Exception ignored) {
                if (meshStatus != null) meshStatus.setText("Получено неизвестное сообщение узла.");
            }
        });
    }

    private void populateFiles(LinearLayout target, String query) {
        target.removeAllViews();
        File dir = node.getStorageDir();
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) {
            target.addView(text("Пока пусто. Загрузи файл или создай первую страницу.", 12, C_MUTED, false));
            return;
        }
        List<File> sorted = new ArrayList<>();
        Collections.addAll(sorted, files);
        Collections.sort(sorted, Comparator.comparingLong(File::lastModified).reversed());
        int shown = 0;
        for (File file : sorted) {
            if (!file.isFile()) continue;
            if (query != null && !query.trim().isEmpty() && !file.getName().toLowerCase().contains(query.toLowerCase())) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(10), 0, dp(9));
            TextView title = text(file.getName(), 13, C_TEXT, true);
            row.addView(title);
            row.addView(text(formatBytes(file.length()), 10, C_MUTED, false));
            LinearLayout buttons = new LinearLayout(this);
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            addSmallButton(buttons, "ОТКРЫТЬ", () -> openLocalFile(file));
            addSmallButton(buttons, "ПОДЕЛИТЬСЯ", () -> shareLocalFile(file));
            row.addView(buttons);
            target.addView(row);
            View line = new View(this);
            line.setBackgroundColor(0x3357e1d2);
            target.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
            if (++shown >= 60) break;
        }
        if (shown == 0) target.addView(text("Ничего не найдено.", 12, C_MUTED, false));
    }

    private void renderConnections() {
        addEyebrow(body, "ACCESS LAYER");
        addText(body, "Источники подключения", 25, C_TEXT, true);
        addText(body, "Ищем все доступные на устройстве каналы. Android всё равно оставляет пользователю контроль над подключением к новым сетям.", 13, C_MUTED, false);

        LinearLayout active = card();
        addText(active, "CURRENT NETWORK", 11, C_TEAL, true);
        addText(active, connectionSummary(), 19, C_TEXT, true);
        addText(active, connectionDetail(), 12, C_MUTED, false);
        addButton(active, "ОБНОВИТЬ СТАТУС", false, () -> showTab(2));
        body.addView(active, cardParams());

        LinearLayout wifiCard = card();
        addText(wifiCard, "WI-FI RADAR", 11, C_TEAL, true);
        addText(wifiCard, "Открытые сети поблизости", 17, C_TEXT, true);
        addText(wifiCard, "Поиск доступных точек. Подключение к новой сети требует разрешения Android; скрыто подключаться к чужим сетям приложение не пытается.", 12, C_MUTED, false);
        addButton(wifiCard, "СКАНИРОВАТЬ WI-FI", true, this::requestWifiScan);
        addButton(wifiCard, "ПРЕДЛОЖИТЬ ОТКРЫТЫЕ СЕТИ ANDROID", false, this::suggestOpenNetworks);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        wifiCard.addView(list);
        populateWifi(list);
        body.addView(wifiCard, cardParams());

        LinearLayout bt = card();
        addText(bt, "BLUETOOTH + FILE TRANSFER", 11, C_TEAL, true);
        addText(bt, "Передача файлов между устройствами", 17, C_TEXT, true);
        addText(bt, "Открой системный выбор Bluetooth / Nearby Share / другие доступные способы. Передача происходит только после выбора получателя.", 12, C_MUTED, false);
        addButton(bt, "ВКЛЮЧИТЬ / ОТКРЫТЬ BLUETOOTH", false, this::enableBluetooth);
        addButton(bt, "ВЫБРАТЬ ФАЙЛ ДЛЯ ПЕРЕДАЧИ", true, this::pickShareFile);
        body.addView(bt, cardParams());

        LinearLayout other = card();
        addText(other, "OTHER RADIO LINKS", 11, C_TEAL, true);
        addText(other, "Wi-Fi Direct, hotspot и спутниковые функции", 17, C_TEXT, true);
        addText(other, "Они зависят от аппаратной поддержки и системных разрешений. В этой версии можно открыть системные настройки точки доступа и Wi-Fi; скрыто создавать соединение с чужим устройством нельзя.", 12, C_MUTED, false);
        addButton(other, "НАСТРОЙКИ WI-FI / ТОЧКИ ДОСТУПА", false, () -> openSettings(Settings.ACTION_WIFI_SETTINGS));
        body.addView(other, cardParams());
    }

    private void populateWifi(LinearLayout target) {
        target.removeAllViews();
        if (openNetworks.isEmpty()) {
            target.addView(text("Нажми «Сканировать Wi-Fi», чтобы проверить доступные открытые сети.", 11, C_MUTED, false));
            return;
        }
        int count = 0;
        for (ScanResult scan : openNetworks) {
            String ssid = scan.SSID == null || scan.SSID.trim().isEmpty() ? "(без имени)" : scan.SSID;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.addView(text(ssid, 13, C_TEXT, true));
            labels.addView(text("Сигнал " + scan.level + " dBm · " + scan.frequency + " MHz", 10, C_MUTED, false));
            row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
            TextView connect = text("ПОДКЛЮЧИТЬ", 9, C_TEAL, true);
            connect.setPadding(dp(8), dp(9), dp(8), dp(9));
            connect.setOnClickListener(v -> connectOpenWifi(ssid));
            row.addView(connect);
            target.addView(row);
            if (++count >= 15) break;
        }
    }

    private void renderVpnAndWeb() {
        addEyebrow(body, "SECURE ROUTING + LIVE WEB");
        addText(body, "VPN и браузер", 25, C_TEXT, true);
        addText(body, "Встроенный поиск, просмотр сайтов и панель правил маршрутизации.", 13, C_MUTED, false);

        LinearLayout browserCard = card();
        addText(browserCard, "AETHER BROWSER", 11, C_TEAL, true);
        browserAddress = new EditText(this);
        browserAddress.setSingleLine(true);
        browserAddress.setHint("Адрес сайта или поисковый запрос");
        styleInput(browserAddress);
        browserCard.addView(browserAddress, new LinearLayout.LayoutParams(-1, dp(48)));
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView search = smallButton("ПОИСК", true, () -> navigateBrowser(true));
        TextView open = smallButton("ОТКРЫТЬ", false, () -> navigateBrowser(false));
        actions.addView(search, new LinearLayout.LayoutParams(0, dp(43), 1));
        actions.addView(open, new LinearLayout.LayoutParams(0, dp(43), 1));
        browserCard.addView(actions);
        browser = new WebView(this);
        browser.setBackgroundColor(0xfff6f8fa);
        browser.getSettings().setJavaScriptEnabled(true);
        browser.getSettings().setDomStorageEnabled(true);
        browser.getSettings().setAllowFileAccess(true);
        browser.setWebChromeClient(new WebChromeClient());
        browser.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                if (browserAddress != null && url != null && (url.startsWith("http://") || url.startsWith("https://"))) browserAddress.setText(url);
            }
        });
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, dp(340));
        wp.topMargin = dp(12);
        browserCard.addView(browser, wp);
        addButton(browserCard, "СОХРАНИТЬ СТРАНИЦУ ДЛЯ OFFLINE", false, this::saveCurrentPage);
        body.addView(browserCard, cardParams());

        LinearLayout vpn = card();
        addText(vpn, "VPN SECURITY", 11, C_TEAL, true);
        addText(vpn, "Защищённое подключение к своей сети", 18, C_TEXT, true);
        addText(vpn, "Здесь можно открыть системные настройки VPN Android для подключения к личной домашней или школьной сети, которой ты владеешь или пользуешься с разрешения администратора. Встроенный каталог публичных серверов и автоматическое перенаправление сайтов в другие страны не добавлены.", 12, C_MUTED, false);
        addButton(vpn, "ОТКРЫТЬ СИСТЕМНЫЕ VPN НАСТРОЙКИ", true, () -> openSettings(Settings.ACTION_VPN_SETTINGS));
        addText(vpn, "Статус VPN управляется Android. AetherNet не выдаёт соединение за активное, если туннель не запущен.", 11, 0xffffd18a, false);
        body.addView(vpn, cardParams());

        LinearLayout offline = card();
        addText(offline, "DATA VAULT", 11, C_TEAL, true);
        addText(offline, "Память веб-страниц", 17, C_TEXT, true);
        addText(offline, "Сохраняй страницы в Aether Library. Они останутся на телефоне после потери связи; актуальные данные сайтов без сети обновить нельзя.", 12, C_MUTED, false);
        addButton(offline, "ОТКРЫТЬ AETHER LIBRARY", false, () -> showTab(1));
        body.addView(offline, cardParams());
        browser.loadUrl("about:blank");
    }

    private void navigateBrowser(boolean search) {
        if (browser == null || browserAddress == null) return;
        String raw = browserAddress.getText().toString().trim();
        if (raw.isEmpty()) return;
        String url;
        if (search || !raw.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
            try { url = "https://www.google.com/search?q=" + URLEncoder.encode(raw, "UTF-8"); }
            catch (Exception e) { url = "https://www.google.com"; }
        } else {
            url = raw;
        }
        browser.loadUrl(url);
    }

    private void saveCurrentPage() {
        if (browser == null) return;
        String url = browser.getUrl();
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) {
            Toast.makeText(this, "Сначала открой веб-страницу", Toast.LENGTH_SHORT).show();
            return;
        }
        File dir = node.getStorageDir();
        if (!dir.exists()) dir.mkdirs();
        String name = "page_" + System.currentTimeMillis() + ".mht";
        File target = new File(dir, name);
        browser.saveWebArchive(target.getAbsolutePath(), false, path -> runOnUiThread(() ->
                Toast.makeText(this, path == null ? "Не удалось сохранить страницу" : "Страница сохранена в Aether Library", Toast.LENGTH_LONG).show()));
    }

    private void requestWifiScan() {
        if (wifi == null) {
            Toast.makeText(this, "Wi-Fi недоступен на устройстве", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> needed = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        if (!needed.isEmpty()) {
            requestPermissions(needed.toArray(new String[0]), PERM_WIFI);
            return;
        }
        try {
            wifi.startScan();
            openNetworks.clear();
            List<ScanResult> results = wifi.getScanResults();
            for (ScanResult result : results) {
                if (result.SSID != null && !result.SSID.isEmpty() && isOpenNetwork(result)) openNetworks.add(result);
            }
            Collections.sort(openNetworks, (a, b) -> Integer.compare(b.level, a.level));
            if (currentTab == 2) {
                showTab(2);
            }
            Toast.makeText(this, "Найдено открытых сетей: " + openNetworks.size() + " (результаты Android могут обновляться с задержкой)", Toast.LENGTH_LONG).show();
        } catch (SecurityException e) {
            Toast.makeText(this, "Android не разрешил сканирование Wi-Fi", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось выполнить сканирование Wi-Fi", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isOpenNetwork(ScanResult scan) {
        String caps = scan.capabilities == null ? "" : scan.capabilities.toUpperCase();
        return !(caps.contains("WEP") || caps.contains("PSK") || caps.contains("SAE")
                || caps.contains("EAP") || caps.contains("OWE"));
    }

    private void suggestOpenNetworks() {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "Автопредложения Wi-Fi поддерживаются на Android 10 и новее", Toast.LENGTH_LONG).show();
            return;
        }
        if (openNetworks.isEmpty()) {
            Toast.makeText(this, "Сначала выполни сканирование Wi-Fi", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            List<WifiNetworkSuggestion> suggestions = new ArrayList<>();
            for (ScanResult scan : openNetworks) {
                WifiNetworkSuggestion suggestion = new WifiNetworkSuggestion.Builder()
                        .setSsid(scan.SSID)
                        .setIsAppInteractionRequired(false)
                        .build();
                suggestions.add(suggestion);
            }
            int result = wifi.addNetworkSuggestions(suggestions);
            if (result == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
                new AlertDialog.Builder(this)
                        .setTitle("Предложения отправлены Android")
                        .setMessage("Система сама решает, когда подключиться к предложенным открытым сетям. В зависимости от версии Android может потребоваться подтверждение. Это не гарантирует бесплатный или рабочий интернет: точка доступа может требовать вход.")
                        .setPositiveButton("Понятно", null)
                        .setNeutralButton("Настройки Wi-Fi", (d, w) -> openSettings(Settings.ACTION_WIFI_SETTINGS))
                        .show();
            } else {
                Toast.makeText(this, "Android отклонил предложения Wi-Fi: код " + result, Toast.LENGTH_LONG).show();
            }
        } catch (SecurityException e) {
            Toast.makeText(this, "Нет разрешения на предложение Wi-Fi сетей", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось предложить сети Android", Toast.LENGTH_LONG).show();
        }
    }

    private void connectOpenWifi(String ssid) {
        if (Build.VERSION.SDK_INT < 29) {
            openSettings(Settings.ACTION_WIFI_SETTINGS);
            return;
        }
        try {
            WifiNetworkSpecifier specifier = new WifiNetworkSpecifier.Builder().setSsid(ssid).build();
            NetworkRequest request = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .setNetworkSpecifier(specifier)
                    .build();
            if (wifiCallback != null) {
                try { connectivity.unregisterNetworkCallback(wifiCallback.callback); } catch (Exception ignored) {}
                wifiCallback = null;
            }
            ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) {
                    connectivity.bindProcessToNetwork(network);
                    runOnUiThread(() -> Toast.makeText(MainActivity.this,
                            "Подключено для AetherNet и встроенного браузера. Остальные приложения остаются под управлением Android.",
                            Toast.LENGTH_LONG).show());
                }
                @Override public void onLost(Network network) {
                    connectivity.bindProcessToNetwork(null);
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Wi-Fi соединение потеряно", Toast.LENGTH_SHORT).show());
                }
                @Override public void onUnavailable() {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Android не смог подключиться к этой сети", Toast.LENGTH_LONG).show());
                }
            };
            wifiCallback = new NetworkCallbackHolder(callback);
            connectivity.requestNetwork(request, callback, 30000);
        } catch (SecurityException e) {
            Toast.makeText(this, "Android не разрешил подключение", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось запросить эту сеть", Toast.LENGTH_SHORT).show();
        }
    }

    private void enableBluetooth() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, PERM_BT);
            return;
        }
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                Toast.makeText(this, "Bluetooth не поддерживается", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!adapter.isEnabled()) {
                startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), 2301);
            } else {
                openSettings(Settings.ACTION_BLUETOOTH_SETTINGS);
            }
        } catch (SecurityException e) {
            openSettings(Settings.ACTION_BLUETOOTH_SETTINGS);
        }
    }

    private void pickUploadFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_UPLOAD);
    }

    private void pickShareFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_SHARE);
    }

    private void handlePickedFile(Uri uri, boolean upload) {
        if (uri == null) return;
        if (!upload) {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(getContentResolver().getType(uri) == null ? "*/*" : getContentResolver().getType(uri));
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Передать файл через Bluetooth или другое приложение"));
            return;
        }
        try {
            String name = queryDisplayName(uri);
            name = safeFileName(name);
            File dir = node.getStorageDir();
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Нет хранилища");
            File destination = uniqueFile(dir, name);
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(destination)) {
                if (in == null) throw new IllegalStateException("Файл недоступен");
                byte[] buffer = new byte[8192];
                int n;
                long total = 0;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > 50L * 1024L * 1024L) throw new IllegalArgumentException("Максимум 50 МБ");
                    out.write(buffer, 0, n);
                }
            }
            Toast.makeText(this, "Добавлено в AetherNet: " + destination.getName(), Toast.LENGTH_LONG).show();
            showTab(1);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось добавить файл: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void createPage() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(4), dp(4), dp(4), dp(4));
        EditText title = new EditText(this);
        title.setSingleLine(true);
        title.setHint("Название страницы");
        EditText content = new EditText(this);
        content.setHint("Текст страницы");
        content.setMinLines(4);
        content.setGravity(Gravity.TOP);
        form.addView(title);
        form.addView(content);
        new AlertDialog.Builder(this)
                .setTitle("Создать страницу AetherNet")
                .setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("СОЗДАТЬ", (d, which) -> {
                    String heading = title.getText().toString().trim();
                    String bodyText = content.getText().toString().trim();
                    if (heading.isEmpty()) heading = "Моя страница";
                    if (bodyText.isEmpty()) bodyText = "Страница создана в Verity AetherNet.";
                    String html = "<!doctype html><html lang='ru'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>"
                            + htmlEscape(heading) + "</title><body style='font:16px sans-serif;max-width:760px;margin:40px auto;padding:20px;background:#0b1928;color:#eff7fa'><h1>"
                            + htmlEscape(heading) + "</h1><p style='white-space:pre-wrap;line-height:1.6'>"
                            + htmlEscape(bodyText) + "</p><hr><small>Published in Verity AetherNet</small></body></html>";
                    try {
                        File dir = node.getStorageDir();
                        if (!dir.exists()) dir.mkdirs();
                        File file = uniqueFile(dir, safeFileName(heading) + ".html");
                        try (FileOutputStream out = new FileOutputStream(file)) {
                            out.write(html.getBytes(StandardCharsets.UTF_8));
                        }
                        Toast.makeText(this, "Страница создана", Toast.LENGTH_SHORT).show();
                        showTab(1);
                    } catch (Exception e) {
                        Toast.makeText(this, "Не удалось создать страницу", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void openLocalFile(File file) {
        if (node.isRunning()) {
            showTab(3);
            new android.os.Handler(getMainLooper()).postDelayed(() -> {
                if (browser != null) browser.loadUrl(node.getLoopbackUrl() + "files/" + urlEncode(file.getName()));
            }, 200);
            return;
        }
        if (file.getName().endsWith(".html")) {
            Intent view = new Intent(Intent.ACTION_VIEW);
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            view.setDataAndType(uri, "text/html");
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try { startActivity(view); } catch (Exception e) { shareLocalFile(file); }
        } else {
            shareLocalFile(file);
        }
    }

    private void shareLocalFile(File file) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("*/*");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Поделиться файлом"));
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть меню отправки", Toast.LENGTH_SHORT).show();
        }
    }

    private String connectionSummary() {
        if (connectivity == null) return "Состояние неизвестно";
        Network network = connectivity.getActiveNetwork();
        if (network == null) return "Нет активного подключения";
        NetworkCapabilities caps = connectivity.getNetworkCapabilities(network);
        if (caps == null) return "Проверка соединения…";
        String type = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "Мобильная сеть"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet"
                : caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) ? "Bluetooth"
                : "Другое подключение";
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                ? "GLOBAL ONLINE · " + type : "Сеть найдена · интернет не подтверждён";
    }

    private String connectionDetail() {
        if (connectivity == null) return "Системная информация недоступна.";
        Network network = connectivity.getActiveNetwork();
        if (network == null) return "Нет канала к глобальному интернету. Проверь мобильную связь или доступные Wi-Fi сети.";
        NetworkCapabilities caps = connectivity.getNetworkCapabilities(network);
        if (caps == null) return "Ожидаем данные от Android.";
        boolean validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        boolean captive = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        if (validated) return "Android подтвердил доступ к интернету. AetherNet может использовать системное подключение.";
        if (captive) return "Обнаружена сеть с порталом авторизации. Открой браузер и выполни вход, если сеть принадлежит тебе или предоставлена для общего доступа.";
        return "Подключение есть, но доступ к интернету пока не подтверждён.";
    }

    private boolean hasValidatedInternet() {
        if (connectivity == null) return false;
        Network n = connectivity.getActiveNetwork();
        NetworkCapabilities c = n == null ? null : connectivity.getNetworkCapabilities(n);
        return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private void openSettings(String action) {
        try { startActivity(new Intent(action)); }
        catch (Exception e) { Toast.makeText(this, "Настройки недоступны на этом устройстве", Toast.LENGTH_SHORT).show(); }
    }

    private String nodeAddress() {
        String url = node.getLanUrl();
        return url == null
                ? "Нет Wi-Fi адреса. Подключи телефон к своей Wi-Fi сети или включи точку доступа."
                : url;
    }

    private String queryDisplayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return "aether_file_" + System.currentTimeMillis();
    }

    private File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        if (!f.exists()) return f;
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
        int i = 2;
        while (f.exists()) f = new File(dir, base + "_" + i++ + ext);
        return f;
    }

    private String safeFileName(String name) {
        String safe = name == null ? "aether_file" : name.replaceAll("[^a-zA-Z0-9а-яА-Я._ -]", "_").trim();
        safe = safe.replace("..", "_").replace("/", "_").replace("\\", "_");
        if (safe.isEmpty()) safe = "aether_file";
        if (safe.length() > 90) safe = safe.substring(0, 90);
        return safe;
    }

    private String htmlEscape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String urlEncode(String s) {
        try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); }
        catch (Exception e) { return s; }
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return new DecimalFormat("0.0").format(bytes / 1024.0) + " KB";
        return new DecimalFormat("0.0").format(bytes / (1024.0 * 1024.0)) + " MB";
    }

    private void addEyebrow(LinearLayout parent, String value) {
        TextView v = text(value, 10, C_TEAL, true);
        v.setLetterSpacing(0.13f);
        v.setPadding(0, dp(5), 0, dp(8));
        parent.addView(v);
    }

    private void addText(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView v = text(value, size, color, bold);
        v.setPadding(0, dp(3), 0, dp(5));
        parent.addView(v);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setIncludeFontPadding(true);
        return v;
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xcc1a3549, 0x9915253a});
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(1), 0x6657e1d2);
        box.setBackground(shape);
        box.setElevation(dp(4));
        return box;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        return p;
    }

    private void addButton(LinearLayout parent, String title, boolean primary, Runnable action) {
        TextView b = smallButton(title, primary, action);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.topMargin = dp(7);
        parent.addView(b, p);
    }

    private TextView smallButton(String title, boolean primary, Runnable action) {
        TextView b = text(title, 11, primary ? 0xff071b27 : C_TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(7), dp(8), dp(7));
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                primary ? new int[]{0xff65e3d3, 0xff7bb7f7} : new int[]{0x99426379, 0x99506a86});
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(1), primary ? 0x99d5fff9 : 0x667ca7ba);
        b.setBackground(shape);
        b.setOnClickListener(v -> { if (action != null) action.run(); });
        return b;
    }

    private void addSmallButton(LinearLayout parent, String title, Runnable action) {
        TextView b = text(title, 9, C_TEAL, true);
        b.setPadding(dp(8), dp(8), dp(10), dp(5));
        b.setOnClickListener(v -> action.run());
        parent.addView(b);
    }

    private void styleInput(EditText edit) {
        edit.setTextColor(C_TEXT);
        edit.setHintTextColor(0xff8199a7);
        edit.setTextSize(13);
        edit.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x664a6377);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x6657e1d2);
        edit.setBackground(bg);
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == PERM_WIFI) {
            boolean ok = true;
            for (int r : results) if (r != PackageManager.PERMISSION_GRANTED) ok = false;
            if (ok) requestWifiScan();
            else Toast.makeText(this, "Без разрешения Android не показывает список Wi-Fi сетей.", Toast.LENGTH_LONG).show();
        } else if (requestCode == PERM_BT) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) enableBluetooth();
            else Toast.makeText(this, "Разрешение Bluetooth не выдано.", Toast.LENGTH_SHORT).show();
        } else if (requestCode == PERM_MESH) {
            boolean ok = results.length > 0;
            for (int result : results) if (result != PackageManager.PERMISSION_GRANTED) ok = false;
            if (ok) {
                mesh.start();
                if (meshStatus != null) meshStatus.setText("Поиск и публикация узла запущены.");
            } else {
                Toast.makeText(this, "Для поиска узлов AetherNet нужно разрешить Bluetooth и устройства поблизости.", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if ((requestCode == PICK_UPLOAD || requestCode == PICK_SHARE) && data.getData() != null) {
            handlePickedFile(data.getData(), requestCode == PICK_UPLOAD);
        }
    }

    @Override protected void onDestroy() {
        if (wifiCallback != null && connectivity != null) {
            try { connectivity.unregisterNetworkCallback(wifiCallback.callback); } catch (Exception ignored) {}
            try { connectivity.bindProcessToNetwork(null); } catch (Exception ignored) {}
        }
        if (mesh != null) {
            mesh.stopDiscoveryAndAdvertising();
            mesh.disconnectAll();
        }
        if (node != null) node.stop();
        if (browser != null) browser.destroy();
        super.onDestroy();
    }

    private static final class NetworkCallbackHolder {
        final ConnectivityManager.NetworkCallback callback;
        NetworkCallbackHolder(ConnectivityManager.NetworkCallback callback) { this.callback = callback; }
    }
}
