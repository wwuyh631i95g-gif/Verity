package com.verity.memefusion;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

public class MainActivity extends Activity implements GameView.HostActions {
    private static final int REQUEST_TEXTURE_PACK = 740;
    private GameView gameView;
    private LanLink lanLink;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().requestFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        gameView = new GameView(this, this);
        gameView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        setContentView(gameView);
        loadSavedTexturePack();
    }

    @Override public void showMultiplayerDialog() {
        String[] choices = {"Создать комнату", "Ввести код друга"};
        new AlertDialog.Builder(this).setTitle("Мультиплеер по Wi-Fi").setItems(choices, (d, which) -> {
            if (which == 0) createRoom(); else joinRoom();
        }).setNegativeButton("Отмена", null).show();
    }

    @Override public void requestTextureImport() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("*/*");
        pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed"});
        try {
            startActivityForResult(pick, REQUEST_TEXTURE_PACK);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть выбор файлов.", Toast.LENGTH_LONG).show();
        }
    }

    private void createRoom() {
        closeLan(); lanLink = new LanLink();
        try {
            String code = lanLink.startHost();
            gameView.setLanLink(lanLink);
            TextView info = new TextView(this);
            info.setText("Код комнаты (одна Wi-Fi сеть):\n\n" + code + "\n\nОтправь его другу. Когда он подключится, нажми «Начать игру».\nОба игрока управляют своими Фредди на общей арене.");
            info.setTextSize(18); info.setPadding(35, 25, 35, 25);
            new AlertDialog.Builder(this).setTitle("Комната создана").setView(info)
                    .setPositiveButton("Начать игру", (d, w) -> gameView.beginMultiplayer())
                    .setNeutralButton("Копировать код", (d, w) -> {
                        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText("MemeFusion room", code));
                        Toast.makeText(this, "Код скопирован", Toast.LENGTH_SHORT).show();
                    }).setNegativeButton("Закрыть", null).show();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть комнату: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void joinRoom() {
        EditText input = new EditText(this);
        input.setSingleLine(true); input.setHint("например, 192.168.1.12:43777");
        input.setTextSize(18);
        new AlertDialog.Builder(this).setTitle("Код комнаты друга").setMessage("Оба телефона должны быть подключены к одной Wi-Fi сети.")
                .setView(input).setPositiveButton("Подключиться", (d, w) -> {
                    String code = input.getText().toString().trim();
                    closeLan(); lanLink = new LanLink();
                    Toast.makeText(this, "Подключение…", Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        try {
                            lanLink.join(code);
                            runOnUiThread(() -> {
                                gameView.setLanLink(lanLink);
                                gameView.beginMultiplayer();
                                Toast.makeText(this, "Подключено к комнате!", Toast.LENGTH_LONG).show();
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> Toast.makeText(this, "Не удалось подключиться: проверь код и Wi-Fi.", Toast.LENGTH_LONG).show());
                        }
                    }, "meme-lan-connect").start();
                }).setNegativeButton("Отмена", null).show();
    }

    private void closeLan() { if (lanLink != null) { lanLink.close(); lanLink = null; } }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_TEXTURE_PACK && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) return;
            File destination = new File(getFilesDir(), "assets_bundle.zip");
            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(destination)) {
                if (input == null) throw new IllegalStateException("File stream unavailable");
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            } catch (Exception e) {
                Toast.makeText(this, "Не удалось сохранить ZIP с текстурами.", Toast.LENGTH_LONG).show();
                return;
            }
            loadSavedTexturePack();
        }
    }

    private void loadSavedTexturePack() {
        File saved = new File(getFilesDir(), "assets_bundle.zip");
        if (!saved.isFile() || saved.length() == 0) return;
        try (InputStream input = new FileInputStream(saved)) {
            gameView.importTexturePack(input);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось загрузить сохранённые текстуры.", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onDestroy() { closeLan(); super.onDestroy(); }
}
