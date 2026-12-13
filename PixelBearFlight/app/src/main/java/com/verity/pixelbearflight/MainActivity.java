package com.verity.pixelbearflight;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private GLSurfaceView glView;
    private BearRenderer renderer;
    private FrameLayout pausePanel;
    private TextView heightLabel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int cameraPointer = -1;
    private float lastCameraX;
    private float lastCameraY;

    private final Runnable heightUpdater = new Runnable() {
        @Override public void run() {
            if (heightLabel != null && renderer != null) {
                heightLabel.setText("ВЫСОТА  " + String.format(java.util.Locale.US, "%.1f", renderer.getPlayerHeight()));
                handler.postDelayed(this, 180);
            }
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        immersive();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(250, 252, 255));

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        glView.setPreserveEGLContextOnPause(true);
        renderer = new BearRenderer();
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        glView.setOnTouchListener(this::handleCameraTouch);
        root.addView(glView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout overlay = new FrameLayout(this);
        overlay.setClickable(false);
        overlay.setFocusable(false);
        root.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        TextView brand = makePill("PIXEL BEAR  ·  СВОБОДНЫЙ ПОЛЁТ", 13);
        FrameLayout.LayoutParams brandLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(38), Gravity.TOP | Gravity.LEFT);
        brandLp.leftMargin = dp(14);
        brandLp.topMargin = dp(12);
        overlay.addView(brand, brandLp);

        TextView hint = makePill("Джойстик — движение   •   ▲/▼ — высота   •   палец справа — камера", 11);
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(34), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hintLp.topMargin = dp(14);
        overlay.addView(hint, hintLp);

        heightLabel = makePill("ВЫСОТА  2.3", 12);
        FrameLayout.LayoutParams heightLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(38), Gravity.TOP | Gravity.RIGHT);
        heightLp.rightMargin = dp(66);
        heightLp.topMargin = dp(12);
        overlay.addView(heightLabel, heightLp);

        TextView pause = makeButton("Ⅱ", 19, 0xffffffff, 0xff263746);
        FrameLayout.LayoutParams pauseLp = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP | Gravity.RIGHT);
        pauseLp.rightMargin = dp(13);
        pauseLp.topMargin = dp(10);
        overlay.addView(pause, pauseLp);
        pause.setOnClickListener(v -> showPause(true));

        VirtualJoystickView joystick = new VirtualJoystickView(this, renderer);
        FrameLayout.LayoutParams joyLp = new FrameLayout.LayoutParams(dp(142), dp(142), Gravity.LEFT | Gravity.BOTTOM);
        joyLp.leftMargin = dp(18);
        joyLp.bottomMargin = dp(16);
        overlay.addView(joystick, joyLp);

        LinearLayout verticalButtons = new LinearLayout(this);
        verticalButtons.setOrientation(LinearLayout.VERTICAL);
        verticalButtons.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams verticalLp = new FrameLayout.LayoutParams(
                dp(78), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.RIGHT | Gravity.BOTTOM);
        verticalLp.rightMargin = dp(19);
        verticalLp.bottomMargin = dp(17);
        overlay.addView(verticalButtons, verticalLp);

        TextView up = makeButton("▲  ВВЕРХ", 12, 0xffe6f5c9, 0xff294014);
        TextView down = makeButton("▼  ВНИЗ", 12, 0xffe9eef4, 0xff33485a);
        verticalButtons.addView(up, new LinearLayout.LayoutParams(dp(78), dp(62)));
        LinearLayout.LayoutParams downLp = new LinearLayout.LayoutParams(dp(78), dp(62));
        downLp.topMargin = dp(9);
        verticalButtons.addView(down, downLp);
        bindVerticalButton(up, 1f);
        bindVerticalButton(down, -1f);

        pausePanel = new FrameLayout(this);
        pausePanel.setVisibility(View.GONE);
        pausePanel.setBackgroundColor(0x880e1a24);
        pausePanel.setClickable(true);
        TextView title = makeText("ПАУЗА", 22, Color.rgb(27, 43, 55));
        TextView description = makeText("Мишка остаётся в белой 3D-комнате.\nДвигайся джойстиком и меняй высоту.", 14, 0xff647584);
        TextView resume = makeButton("ПРОДОЛЖИТЬ", 14, 0xffe7f6ce, 0xff294014);
        TextView reset = makeButton("НАЧАТЬ СНАЧАЛА", 13, 0xfff0f3f6, 0xff33485a);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(24), dp(20), dp(24), dp(20));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(dp(22));
        cardBg.setStroke(dp(1), 0xffdce5ec);
        card.setBackground(cardBg);
        card.addView(title);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(7);
        descLp.bottomMargin = dp(13);
        card.addView(description, descLp);
        card.addView(resume, new LinearLayout.LayoutParams(dp(190), dp(48)));
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(dp(190), dp(44));
        resetLp.topMargin = dp(8);
        card.addView(reset, resetLp);
        pausePanel.addView(card, new FrameLayout.LayoutParams(
                dp(300), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        root.addView(pausePanel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        resume.setOnClickListener(v -> showPause(false));
        reset.setOnClickListener(v -> {
            renderer.resetPlayer();
            showPause(false);
        });

        setContentView(root);
        glView.requestFocus();
    }

    private boolean handleCameraTouch(View view, MotionEvent event) {
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            float x = event.getX(index);
            float y = event.getY(index);
            if (cameraPointer == -1 && x > view.getWidth() * 0.34f && y > dp(54)
                    && pausePanel.getVisibility() != View.VISIBLE) {
                cameraPointer = event.getPointerId(index);
                lastCameraX = x;
                lastCameraY = y;
            }
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE && cameraPointer != -1) {
            int p = event.findPointerIndex(cameraPointer);
            if (p >= 0) {
                float x = event.getX(p);
                float y = event.getY(p);
                renderer.orbit(x - lastCameraX, y - lastCameraY);
                lastCameraX = x;
                lastCameraY = y;
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            if (action == MotionEvent.ACTION_CANCEL
                    || event.getPointerId(index) == cameraPointer) {
                cameraPointer = -1;
            }
            return true;
        }
        return true;
    }

    private void bindVerticalButton(TextView button, float direction) {
        button.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    renderer.setVertical(direction);
                    button.setAlpha(0.78f);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    renderer.setVertical(0f);
                    button.setAlpha(1f);
                    return true;
                default:
                    return true;
            }
        });
    }

    private void showPause(boolean show) {
        if (renderer != null) renderer.setPaused(show);
        if (pausePanel != null) pausePanel.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private TextView makePill(String text, int size) {
        TextView v = makeText(text, size, 0xff304353);
        v.setPadding(dp(12), 0, dp(12), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xeefeffff);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0xffdce5eb);
        v.setBackground(bg);
        return v;
    }

    private TextView makeButton(String text, int size, int background, int foreground) {
        TextView v = makeText(text, size, foreground);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(7), dp(5), dp(7), dp(5));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(background);
        bg.setCornerRadius(dp(17));
        bg.setStroke(dp(1), 0xffd7e0e7);
        v.setBackground(bg);
        v.setElevation(dp(4));
        return v;
    }

    private TextView makeText(String text, int size, int color) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(color);
        v.setTextSize(size);
        v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void immersive() {
        Window w = getWindow();
        w.setStatusBarColor(Color.rgb(250, 252, 255));
        w.setNavigationBarColor(Color.rgb(250, 252, 255));
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override protected void onResume() {
        super.onResume();
        if (glView != null) glView.onResume();
        handler.removeCallbacks(heightUpdater);
        handler.post(heightUpdater);
        immersive();
    }

    @Override protected void onPause() {
        handler.removeCallbacks(heightUpdater);
        if (glView != null) glView.onPause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(heightUpdater);
        super.onDestroy();
    }
}
