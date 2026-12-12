package com.verity.fishfriend;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.ClipData;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.util.Random;

public final class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 4101;
    private static final String PREFS = "fishfriend";

    private SharedPreferences prefs;
    private AquariumView aquariumView;
    private TextView statusView;
    private BroadcastReceiver receiver;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(7, 19, 31));
        getWindow().setNavigationBarColor(Color.rgb(7, 19, 31));
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        ensureInitialFish();
        buildScreen();
        registerFishReceiver();
    }

    private void ensureInitialFish() {
        SharedPreferences.Editor e = prefs.edit();
        if (!prefs.contains("fish_alive")) e.putBoolean("fish_alive", true);
        if (prefs.getInt("fish_token", 0) == 0) {
            int token = new Random().nextInt();
            if (token == 0) token = 1;
            e.putInt("fish_token", token);
        }
        if (!prefs.contains("fish_species")) e.putInt("fish_species", 0);
        e.apply();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF07131F);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(17), dp(18), dp(17), dp(32));
        scroll.addView(root);
        setContentView(scroll);

        TextView eyebrow = text("VERITY  /  AQUARIUM PROJECT", 10, 0xFF73DBE8, true);
        eyebrow.setLetterSpacing(0.13f);
        root.addView(eyebrow);

        TextView title = text("Fish Friend", 32, Color.WHITE, true);
        title.setPadding(0, dp(5), 0, dp(2));
        root.addView(title);
        root.addView(text("Твои светящиеся рыбки теперь плавают прямо поверх телефона.", 14, 0xFFB8CADB, false));

        LinearLayout previewCard = card();
        addText(previewCard, "АКВАРИУМ", 10, 0xFF85DCE8, true);
        aquariumView = new AquariumView(this);
        LinearLayout.LayoutParams aquariumLp = new LinearLayout.LayoutParams(-1, dp(218));
        aquariumLp.topMargin = dp(10);
        previewCard.addView(aquariumView, aquariumLp);
        addText(previewCard, "В окошке предпросмотра рыбки плавают быстрее, меняют направление, реагируют на корм. Их символический неоновый стиль и водоросли сохранены.", 12, 0xFFB5C9DA, false);
        root.addView(previewCard, top(17));

        LinearLayout overlayCard = card();
        addText(overlayCard, "01  /  РЫБКИ ПОВЕРХ ВСЕХ ПРИЛОЖЕНИЙ", 10, 0xFF85DCE8, true);
        addText(overlayCard, "Рыбки свободно проплывают через весь экран. В обычном режиме их окно не забирает нажатия: можно пользоваться любым приложением, нажимать кнопки и печатать.", 13, 0xFFB8CADB, false);
        addText(overlayCard, "В углу появляется маленькая кнопка «Кормить». Только она принимает нажатия.", 12, 0xFF9DB9C8, false);
        Button show = actionButton("Показать рыбок поверх приложений", 0xFF19AFC0);
        show.setOnClickListener(v -> showOverlay());
        overlayCard.addView(show, top(12));
        Button hide = actionButton("Выключить рыбок", 0xFF253E50);
        hide.setOnClickListener(v -> {
            stopService(new Intent(this, FishOverlayService.class));
            setStatus("Плавающие рыбки выключены.");
        });
        overlayCard.addView(hide, top(8));
        root.addView(overlayCard, top(12));

        LinearLayout feedCard = card();
        addText(feedCard, "02  /  РЕЖИМ КОРМЛЕНИЯ", 10, 0xFF85DCE8, true);
        addText(feedCard, "Нажми «Кормить» на плавающей кнопке — режим включится. Теперь каждое касание экрана бросает корм из символов ·  *  ⁕. Рыбки быстро подплывают к нему. Нажатия в приложениях временно не проходят, чтобы корм не нажимал на кнопки под ним.", 13, 0xFFB8CADB, false);
        addText(feedCard, "Нажми ту же кнопку ещё раз — надпись изменится на «Не кормить», режим выключится, и касания снова будут проходить в приложения.", 12, 0xFF9DB9C8, false);
        root.addView(feedCard, top(12));

        LinearLayout transferCard = card();
        addText(transferCard, "03  /  ОТПРАВИТЬ РЫБКУ НА ЛЮБОЙ ТЕЛЕФОН", 10, 0xFF85DCE8, true);
        addText(transferCard, "Создаётся один автономный HTML-файл с анимированными рыбками. Его можно передать через системное меню Android — например, через Quick Share, если этот способ доступен на обоих устройствах. На телефоне получателя приложение Fish Friend не требуется.", 13, 0xFFB8CADB, false);
        Button shareFish = actionButton("Передать рыбок на другой телефон", 0xFF168B73);
        shareFish.setOnClickListener(v -> shareFishCapsule());
        transferCard.addView(shareFish, top(12));
        addText(transferCard, "Получателю нужно принять файл и открыть Fish-Friend.html в браузере. Внутри страницы можно включить плавающее окно PiP, если браузер его поддерживает. Это самое близкое к «рыбка переплыла на обычный телефон» без установки нашего приложения.", 12, 0xFF9DB9C8, false);
        addText(transferCard, "Ограничение: без приложения на втором телефоне нельзя создать настоящий системный оверлей, управлять его касаниями или запретить владельцу закрыть окно. Это контролирует Android и сам пользователь телефона. Передаётся переносимая копия рыбки; исходная рыбка остаётся в Fish Friend на первом телефоне.", 11, 0xFFFFD18B, false);
        root.addView(transferCard, top(12));

        LinearLayout ownerCard = card();
        addText(ownerCard, "04  /  ТВОЙ ТЕЛЕФОН — ТВОИ РЫБКИ", 10, 0xFF85DCE8, true);
        addText(ownerCard, "Выключить плавающих рыбок можно в любой момент кнопкой выше или крестиком рядом с «Кормить». На телефоне друга приложение и его владелец сохраняют собственный контроль.", 12, 0xFFB8CADB, false);
        root.addView(ownerCard, top(12));

        statusView = text("Рыбки готовы к плаванию.", 12, 0xFF8EDFEA, false);
        statusView.setPadding(dp(5), dp(16), dp(5), dp(5));
        root.addView(statusView);

        TextView footer = text("Fish Friend 1.2  •  Android 8+  •  Verity", 10, 0xFF648092, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(14), 0, 0);
        root.addView(footer);
    }

    private void showOverlay() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(i, REQUEST_OVERLAY);
            setStatus("Разреши Fish Friend показывать рыбок поверх других приложений.");
            return;
        }
        Intent i = new Intent(this, FishOverlayService.class);
        i.setAction(FishOverlayService.ACTION_SHOW);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
        else startService(i);
        setStatus("Рыбки плывут поверх приложений. Нажатия проходят сквозь них.");
    }

    private void shareFishCapsule() {
        File dir = new File(getCacheDir(), "shared");
        if (!dir.exists() && !dir.mkdirs()) {
            setStatus("Не удалось подготовить файл рыбки для отправки.");
            return;
        }
        File file = new File(dir, "fish-friend.html");
        try (InputStream input = getAssets().open("fish_capsule.html");
             FileOutputStream output = new FileOutputStream(file, false)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            output.flush();

            Uri uri = Uri.parse("content://" + getPackageName() + ".share/fish-friend.html");
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/html");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, "Тебе передали рыбок Fish Friend");
            send.setClipData(ClipData.newUri(getContentResolver(), "Fish Friend", uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "Передать рыбок на другой телефон"));
            setStatus("Выбери Quick Share или другой способ отправки. Получателю приложение не нужно.");
        } catch (IOException | RuntimeException e) {
            setStatus("Не получилось создать или отправить файл рыбки: " + e.getMessage());
        }
    }

    private void registerFishReceiver() {
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                if (FishOverlayService.ACTION_STATUS.equals(intent.getAction())) {
                    String message = intent.getStringExtra(FishOverlayService.EXTRA_STATUS);
                    if (message != null) setStatus(message);
                }
            }
        };
        IntentFilter filter = new IntentFilter(FishOverlayService.ACTION_STATUS);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
    }

    private void setStatus(String message) {
        if (statusView != null) statusView.setText(message);
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF102333);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0xFF1E5664);
        box.setBackground(bg);
        return box;
    }

    private void addText(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView t = text(value, size, color, bold);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(5);
        parent.addView(t, lp);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return t;
    }

    private Button actionButton(String label, int fill) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setPadding(dp(8), dp(4), dp(8), dp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x557CE5EC);
        b.setBackground(bg);
        return b;
    }

    private LinearLayout.LayoutParams top(int dpValue) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(dpValue);
        return lp;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY) {
            if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) showOverlay();
            else setStatus("Чтобы рыбки плавали над приложениями, разреши показ поверх окон.");
        }
    }

    @Override protected void onDestroy() {
        if (receiver != null) {
            try { unregisterReceiver(receiver); } catch (Exception ignored) { }
        }
        super.onDestroy();
    }
}
