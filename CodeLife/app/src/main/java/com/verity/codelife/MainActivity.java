package com.verity.codelife;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Random;

public class MainActivity extends Activity {
    private CodeArtView artView;
    private LinearLayout modeRow;
    private Button pauseButton;
    private boolean paused = false;
    private int selectedMode = CodeArtRenderer.MODE_EYE;

    private static final String[] MODES = {
            "ГЛАЗ", "ПАУТИНА", "ПОТОК КОДА", "КРАСНАЯ РАДУЖКА", "СИНГУЛЯРНОСТЬ"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(3, 6, 11));
        window.setNavigationBarColor(Color.rgb(3, 6, 11));
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        selectedMode = getSharedPreferences("CodeLifeSettings", MODE_PRIVATE).getInt("mode", CodeArtRenderer.MODE_EYE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.setBackgroundColor(Color.rgb(3, 6, 11));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout titleStack = new LinearLayout(this);
        titleStack.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("CODELIFE");
        title.setTextColor(Color.rgb(235, 248, 255));
        title.setTextSize(25);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        TextView subtitle = new TextView(this);
        subtitle.setText("ЖИВОЕ ЦИФРОВОЕ ИСКУССТВО");
        subtitle.setTextColor(Color.rgb(83, 177, 190));
        subtitle.setTextSize(9);
        subtitle.setLetterSpacing(0.16f);
        titleStack.addView(title);
        titleStack.addView(subtitle);

        TextView liveBadge = new TextView(this);
        liveBadge.setText("REAL TIME  •  30 FPS");
        liveBadge.setTextColor(Color.rgb(114, 226, 211));
        liveBadge.setTextSize(9);
        liveBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        liveBadge.setGravity(Gravity.CENTER);
        liveBadge.setPadding(dp(9), dp(8), dp(9), dp(8));
        liveBadge.setBackground(background(Color.rgb(8, 28, 34), Color.rgb(27, 105, 112), dp(10)));
        heading.addView(titleStack, new LinearLayout.LayoutParams(0, -2, 1));
        heading.addView(liveBadge, new LinearLayout.LayoutParams(-2, -2));
        root.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(0, dp(12), 0, dp(10));

        Button randomButton = makeButton("СЛУЧАЙНО", Color.rgb(10, 34, 43), Color.rgb(36, 119, 130));
        pauseButton = makeButton("ПАУЗА", Color.rgb(23, 24, 39), Color.rgb(78, 82, 119));
        Button wallpaperButton = makeButton("ЖИВЫЕ ОБОИ", Color.rgb(42, 18, 30), Color.rgb(145, 55, 81));

        controls.addView(randomButton, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams pauseLp = new LinearLayout.LayoutParams(0, dp(42), 0.82f);
        pauseLp.leftMargin = dp(7);
        controls.addView(pauseButton, pauseLp);
        LinearLayout.LayoutParams wallLp = new LinearLayout.LayoutParams(0, dp(42), 1.15f);
        wallLp.leftMargin = dp(7);
        controls.addView(wallpaperButton, wallLp);
        root.addView(controls);

        FrameLayout stage = new FrameLayout(this);
        stage.setBackground(background(Color.rgb(2, 5, 10), Color.rgb(22, 57, 69), dp(17)));
        artView = new CodeArtView(this);
        artView.setMode(selectedMode);
        stage.addView(artView, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(-1, 0, 1);
        stageLp.topMargin = dp(2);
        stageLp.bottomMargin = dp(12);
        root.addView(stage, stageLp);

        TextView modesCaption = new TextView(this);
        modesCaption.setText("ВЫБЕРИ ЦИФРОВУЮ СЦЕНУ");
        modesCaption.setTextColor(Color.rgb(105, 144, 158));
        modesCaption.setTextSize(9);
        modesCaption.setLetterSpacing(0.15f);
        modesCaption.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        root.addView(modesCaption, new LinearLayout.LayoutParams(-1, -2));

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(9), 0, dp(8));
        scroll.addView(modeRow, new HorizontalScrollView.LayoutParams(-2, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        refreshModeButtons();

        TextView hint = new TextView(this);
        hint.setText("КАСАЙСЯ СЦЕНЫ И ВЕДИ ПАЛЬЦЕМ — МИР РЕАГИРУЕТ НА ТЕБЯ");
        hint.setTextColor(Color.rgb(75, 110, 125));
        hint.setTextSize(9);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(3), 0, dp(2));
        hint.setTypeface(Typeface.MONOSPACE);
        root.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);

        randomButton.setOnClickListener(v -> {
            int next = new Random().nextInt(MODES.length);
            setMode(next);
        });
        pauseButton.setOnClickListener(v -> {
            paused = !paused;
            if (artView != null) {
                if (paused) artView.pauseAnimation();
                else artView.resumeAnimation();
            }
            pauseButton.setText(paused ? "ПРОДОЛЖИТЬ" : "ПАУЗА");
        });
        wallpaperButton.setOnClickListener(v -> openLiveWallpaper());
    }

    private void setMode(int mode) {
        selectedMode = Math.max(0, Math.min(MODES.length - 1, mode));
        getSharedPreferences("CodeLifeSettings", MODE_PRIVATE).edit().putInt("mode", selectedMode).apply();
        if (artView != null) artView.setMode(selectedMode);
        refreshModeButtons();
    }

    private void refreshModeButtons() {
        if (modeRow == null) return;
        modeRow.removeAllViews();
        for (int i = 0; i < MODES.length; i++) {
            final int mode = i;
            boolean selected = i == selectedMode;
            TextView chip = new TextView(this);
            chip.setText(MODES[i]);
            chip.setTextColor(selected ? Color.rgb(5, 17, 24) : Color.rgb(137, 173, 185));
            chip.setTextSize(10);
            chip.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(13), dp(11), dp(13), dp(11));
            chip.setBackground(background(
                    selected ? Color.rgb(100, 231, 218) : Color.rgb(9, 18, 27),
                    selected ? Color.rgb(133, 255, 235) : Color.rgb(38, 67, 81), dp(12)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(39));
            lp.rightMargin = dp(7);
            modeRow.addView(chip, lp);
            chip.setOnClickListener(v -> setMode(mode));
        }
    }

    private void openLiveWallpaper() {
        try {
            Intent intent = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            intent.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    new ComponentName(this, CodeLifeWallpaperService.class));
            startActivity(intent);
        } catch (Exception firstError) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (Exception secondError) {
                Toast.makeText(this, "Не удалось открыть выбор обоев", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private Button makeButton(String label, int fill, int border) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.rgb(220, 241, 247));
        button.setTextSize(9);
        button.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        button.setAllCaps(false);
        button.setPadding(dp(4), 0, dp(4), 0);
        button.setBackground(background(fill, border, dp(11)));
        return button;
    }

    private GradientDrawable background(int fill, int border, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), border);
        return drawable;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (artView != null && !paused) artView.resumeAnimation();
    }

    @Override
    protected void onPause() {
        if (artView != null) artView.pauseAnimation();
        super.onPause();
    }
}
