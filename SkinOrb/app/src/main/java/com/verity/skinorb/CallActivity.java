package com.verity.skinorb;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.VideoProfile;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Random;

public class CallActivity extends Activity {
    static final String EXTRA_DEMO = "skinorb.demo";
    static final String EXTRA_DEMO_NAME = "skinorb.demo_name";

    private static final String[] ORB_LINES = {
            "Сигнал пойман через картошку. Связь стабильна!",
            "Совет телефонных тараканов одобрил этот разговор.",
            "Загрузка мемов: 103%. Можно продолжать.",
            "Абонент найден в параллельной вселенной.",
            "Орбита стабильна. Кота не трогать.",
            "Проверка легендарности… результат: слишком легендарно.",
            "Внимание: звонок получил +200 к эпичности.",
            "Оператор сообщает: сегодня вы звучите как босс.",
            "Синхронизация завершена. Реальность слегка перекошена.",
            "SkinOrb активировал режим фиолетовой вселенной.",
            "Связь установлена с измерением номер 404.",
            "Мама призвала древний Wi-Fi. Отменить невозможно."
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private TextView callerName;
    private TextView callStatus;
    private TextView jokeText;
    private LinearLayout controls;
    private OrbView orbView;
    private boolean demo;
    private boolean demoActive;
    private boolean muted;
    private boolean speaker;
    private boolean leaving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        demo = getIntent().getBooleanExtra(EXTRA_DEMO, false);
        buildUi();
        if (demo) {
            callerName.setText(getIntent().getStringExtra(EXTRA_DEMO_NAME) == null
                    ? "Тестовый абонент"
                    : getIntent().getStringExtra(EXTRA_DEMO_NAME));
        }
        refreshFromCall();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!demo) CallController.setActivity(this);
        refreshFromCall();
    }

    @Override
    protected void onPause() {
        if (!demo) CallController.clearActivity(this);
        super.onPause();
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        demo = intent.getBooleanExtra(EXTRA_DEMO, false);
        refreshFromCall();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(26), dp(22), dp(22));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF102C46, 0xFF17112E, 0xFF080610}));
        setContentView(root);

        TextView brand = new TextView(this);
        brand.setText("SKIN ORB  •  CALL MODE");
        brand.setTextColor(0xFFD8CCF5);
        brand.setTextSize(12);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, new LinearLayout.LayoutParams(-1, dp(34)));

        callerName = new TextView(this);
        callerName.setText("Вызов");
        callerName.setTextColor(Color.WHITE);
        callerName.setTextSize(31);
        callerName.setGravity(Gravity.CENTER);
        callerName.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-1, dp(56));
        nameParams.topMargin = dp(8);
        root.addView(callerName, nameParams);

        callStatus = new TextView(this);
        callStatus.setTextColor(0xFFD8CCF5);
        callStatus.setTextSize(15);
        callStatus.setGravity(Gravity.CENTER);
        root.addView(callStatus, new LinearLayout.LayoutParams(-1, dp(30)));

        orbView = new OrbView(this);
        LinearLayout.LayoutParams orbParams = new LinearLayout.LayoutParams(dp(220), dp(220));
        orbParams.topMargin = dp(18);
        root.addView(orbView, orbParams);

        jokeText = new TextView(this);
        jokeText.setText("Фиолетовая кнопка запускает визуальный мем-эффект.");
        jokeText.setTextColor(0xFFE9D5FF);
        jokeText.setTextSize(14);
        jokeText.setGravity(Gravity.CENTER);
        jokeText.setPadding(dp(14), dp(10), dp(14), dp(10));
        jokeText.setBackground(roundRect(0x553C2461, 0x667C3AED, dp(16)));
        LinearLayout.LayoutParams jokeParams = new LinearLayout.LayoutParams(-1, dp(66));
        jokeParams.topMargin = dp(8);
        root.addView(jokeText, jokeParams);

        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams controlsParams = new LinearLayout.LayoutParams(-1, dp(66));
        controlsParams.topMargin = dp(22);
        root.addView(controls, controlsParams);

        Button orbButton = button("🟣  СИНХРОПНУТЬ", 0xFF6D28D9);
        LinearLayout.LayoutParams orbButtonParams = new LinearLayout.LayoutParams(-1, dp(58));
        orbButtonParams.topMargin = dp(14);
        root.addView(orbButton, orbButtonParams);
        orbButton.setOnClickListener(v -> triggerSkinOrb());

        TextView note = new TextView(this);
        note.setText("Эффект меняет только картинку и подпись на этом экране. Разговор, микрофон и звук не затрагиваются.");
        note.setTextColor(0xFF9E93B6);
        note.setTextSize(11);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(8), dp(12), dp(8), 0);
        root.addView(note, new LinearLayout.LayoutParams(-1, -2));
    }

    void refreshFromCall() {
        if (isFinishing()) return;
        Call call = demo ? null : CallController.getCall();
        if (demo) {
            callerName.setText("Тестовый абонент");
            callStatus.setText(demoActive ? "Демонстрация соединена" : "Демонстрационный входящий");
            showControls(demoActive);
            return;
        }
        if (call == null) {
            if (!leaving) {
                leaving = true;
                callStatus.setText("Звонок завершён");
                jokeText.setText("SkinOrb отправляет фиолетовый привет ✨");
                handler.postDelayed(this::finish, 1200);
            }
            return;
        }

        String display = "Неизвестный абонент";
        try {
            Uri handle = call.getDetails() == null ? null : call.getDetails().getHandle();
            if (handle != null && handle.getSchemeSpecificPart() != null
                    && !handle.getSchemeSpecificPart().isEmpty()) {
                display = handle.getSchemeSpecificPart();
            }
        } catch (RuntimeException ignored) { }
        callerName.setText(display);
        int state = call.getState();
        String status;
        if (state == Call.STATE_RINGING) status = "Входящий вызов";
        else if (state == Call.STATE_DIALING) status = "Вызов…";
        else if (state == Call.STATE_CONNECTING) status = "Соединение…";
        else if (state == Call.STATE_ACTIVE) status = "На связи";
        else if (state == Call.STATE_HOLDING) status = "На удержании";
        else if (state == Call.STATE_DISCONNECTING) status = "Завершение…";
        else status = "Звонок";
        callStatus.setText(status);
        showControls(state == Call.STATE_ACTIVE || state == Call.STATE_HOLDING);
        if (state == Call.STATE_DISCONNECTED && !leaving) {
            leaving = true;
            handler.postDelayed(this::finish, 950);
        }
    }

    private void showControls(boolean active) {
        controls.removeAllViews();
        if (!active && !demo) {
            Call call = CallController.getCall();
            if (call != null && call.getState() == Call.STATE_RINGING) {
                Button reject = button("Сбросить", 0xFFDC3748);
                Button answer = button("Принять", 0xFF18B96D);
                addControl(reject);
                addControl(answer);
                reject.setOnClickListener(v -> endCall());
                answer.setOnClickListener(v -> answerCall());
                return;
            }
        }
        if (!active && demo && !demoActive) {
            Button reject = button("Сбросить", 0xFFDC3748);
            Button answer = button("Принять", 0xFF18B96D);
            addControl(reject);
            addControl(answer);
            reject.setOnClickListener(v -> endDemo());
            answer.setOnClickListener(v -> {
                demoActive = true;
                refreshFromCall();
                Toast.makeText(this, "Это тестовый звонок — настоящий вызов не выполняется", Toast.LENGTH_SHORT).show();
            });
            return;
        }
        Button muteButton = button(muted ? "Микрофон выкл." : "Микрофон", 0xFF44345F);
        Button endButton = button("Завершить", 0xFFDC3748);
        addControl(muteButton);
        addControl(endButton);
        muteButton.setOnClickListener(v -> toggleMute());
        endButton.setOnClickListener(v -> {
            if (demo) endDemo(); else endCall();
        });
    }

    private void addControl(Button b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(54), 1f);
        p.setMargins(dp(4), 0, dp(4), 0);
        controls.addView(b, p);
    }

    private void answerCall() {
        Call call = CallController.getCall();
        if (call != null && call.getState() == Call.STATE_RINGING) {
            try { call.answer(VideoProfile.STATE_AUDIO_ONLY); }
            catch (RuntimeException error) {
                Toast.makeText(this, "Не получилось принять вызов", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void endCall() {
        Call call = CallController.getCall();
        if (call == null) return;
        try {
            if (call.getState() == Call.STATE_RINGING) call.reject(false, null);
            else call.disconnect();
        } catch (RuntimeException error) {
            Toast.makeText(this, "Не получилось завершить вызов", Toast.LENGTH_SHORT).show();
        }
    }

    private void endDemo() {
        leaving = true;
        callStatus.setText("Демо завершено");
        jokeText.setText("Настоящий звонок не выполнялся.");
        handler.postDelayed(this::finish, 550);
    }

    private void toggleMute() {
        muted = !muted;
        SkinOrbInCallService service = CallController.getService();
        if (!demo && service != null) {
            try { service.setMuted(muted); }
            catch (RuntimeException ignored) { }
        }
        refreshFromCall();
    }

    private void triggerSkinOrb() {
        String line = ORB_LINES[random.nextInt(ORB_LINES.length)];
        jokeText.setText(line);
        orbView.triggerBurst();
    }

    private Button button(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setBackground(roundRect(color, 0x00000000, dp(16)));
        return b;
    }

    private GradientDrawable roundRect(int color, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        if (stroke != 0) shape.setStroke(dp(1), stroke);
        return shape;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (!demo) CallController.clearActivity(this);
        super.onDestroy();
    }
}
