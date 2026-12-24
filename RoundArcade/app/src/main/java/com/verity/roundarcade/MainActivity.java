package com.verity.roundarcade;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private ArcadeView arcadeView;
    private float tiltX = 0f;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setStatusBarColor(Color.rgb(5, 9, 18));
        w.setNavigationBarColor(Color.rgb(5, 9, 18));
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        arcadeView = new ArcadeView(this);
        setContentView(arcadeView);
    }

    @Override protected void onResume() {
        super.onResume();
        if (sensorManager != null && accelerometer != null)
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        super.onPause();
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            tiltX = Math.max(-1f, Math.min(1f, event.values[0] / 6.5f));
            if (arcadeView != null && (arcadeView.gameId == 7 || arcadeView.gameId == 10))
                arcadeView.invalidate();
        }
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    private static class Enemy {
        float angle;
        float progress;
        Enemy(float a, float p) { angle = a; progress = p; }
    }

    private class ArcadeView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final SharedPreferences prefs;
        private final Random random = new Random(20261224L);
        private final String[] names = {
            "Мини-гольф", "Орбитальный бег", "Три кольца", "Прилив", "Защита ядра", "Ритм-кольцо",
            "Кольцевая гонка", "Песочные часы", "Клапан давления", "Тур по лункам",
            "Бег с наклоном", "Поиск слова"
        };
        private final String[] english = {
            "TAP-IN GOLF", "ORBIT RUNNER", "SPIN CYCLE", "TIDE RING", "CLOCKWERK DEFENSE",
            "PULSE RING", "RING RACER", "HOUR GLASS DROP", "PRESSURE VALVE", "TAP-IN TOUR",
            "TILT RUNNER", "WORD SEARCH ROUND"
        };
        private final String[] descriptions = {
            "Прицелься и закати шар в лунку", "Переключай орбиты и избегай преград",
            "Останови три вращающихся кольца", "Поймай цель до закрытия прилива",
            "Касайся точек до их попадания в ядро", "Попадай в ритм светового маркера",
            "Набирай скорость касаниями и обгони призрака", "Направляй падающие зёрна в сектор",
            "Сбрасывай давление в зелёной зоне", "Пройди серию из пяти лунок",
            "Управляй дорожкой наклоном телефона", "Собери слово из букв на кольце"
        };
        private final int[] accents = {
            0xff6edcff, 0xff66e6d2, 0xffffc45c, 0xff7ac7ff, 0xffff6d91, 0xffb18cff,
            0xff6ee6a2, 0xffffc45c, 0xff73ddff, 0xff78dfa3, 0xff8bc4ff, 0xffed94cd
        };
        private float density;
        private float screenW, screenH;
        private float scrollY = 0f;
        private float downX, downY, lastY;
        private boolean moved = false;
        private int screen = 0;
        private int gameId = -1;
        private long startTime, lastUpdate, lastBeat, lastSpawn;
        private int score, best, lives, round, combo, lane, targetLane;
        private int ringStops, wordProgress, shots;
        private float cx, cy, radius;
        private float markerAngle, targetAngle, power, pressure, playerProgress, ghostProgress;
        private float catcherX, dropY, dropX;
        private boolean powerLocked, over, sensorControl;
        private final ArrayList<Enemy> enemies = new ArrayList<>();
        private final String targetWord = "КРУГ";
        private final char[] wordLetters = {'К','А','Р','У','Г','И'};
        private final int[] wordOrder = {0,2,3,4};
        private final float[] ringAngles = {0f, 125f, 247f};
        private int lastTick = -1;
        private String resultText = "";

        ArcadeView(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            prefs = context.getSharedPreferences("round_arcade_scores", Context.MODE_PRIVATE);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        private float dp(float v) { return v * density; }
        private int col(String hex) { return Color.parseColor(hex); }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.save();
            canvas.scale(density, density);
            screenW = getWidth() / density;
            screenH = getHeight() / density;
            canvas.drawColor(Color.rgb(5, 9, 18));
            if (screen == 0) drawHome(canvas);
            else drawGame(canvas, System.currentTimeMillis());
            canvas.restore();
        }

        private void style(int color, Paint.Style s, float width) {
            p.setColor(color);
            p.setStyle(s);
            p.setStrokeWidth(width);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.clearShadowLayer();
        }

        private void txt(Canvas c, String text, float x, float y, float size, int color, boolean bold, Paint.Align align) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setTextSize(size);
            p.setTypeface(bold ? Typeface.create("sans-serif", Typeface.BOLD) : Typeface.create("sans-serif", Typeface.NORMAL));
            p.setTextAlign(align);
            p.clearShadowLayer();
            c.drawText(text, x, y, p);
        }

        private void center(Canvas c, String text, float x, float y, float size, int color, boolean bold) {
            txt(c, text, x, y, size, color, bold, Paint.Align.CENTER);
        }

        private void ring(Canvas c, float x, float y, float r, int color, float width) {
            style(color, Paint.Style.STROKE, width);
            c.drawCircle(x, y, r, p);
        }

        private void dot(Canvas c, float x, float y, float r, int color) {
            style(color, Paint.Style.FILL, 1);
            c.drawCircle(x, y, r, p);
        }

        private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float width) {
            style(color, Paint.Style.STROKE, width);
            c.drawLine(x1, y1, x2, y2, p);
        }

        private void rounded(Canvas c, float l, float t, float r, float b, float rad, int color) {
            style(color, Paint.Style.FILL, 1);
            c.drawRoundRect(l, t, r, b, rad, rad, p);
        }

        private void drawHome(Canvas c) {
            p.setShader(new android.graphics.LinearGradient(0, 0, screenW, screenH,
                    Color.rgb(10, 23, 42), Color.rgb(5, 9, 18), android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0, 0, screenW, screenH, p);
            p.setShader(null);

            center(c, "VERITY", screenW / 2f, 38, 12, 0xff6edcff, true);
            center(c, "КРУГОВАЯ АРКАДА", screenW / 2f, 72, 25, Color.WHITE, true);
            center(c, "12 мини-игр с неоновыми кольцами", screenW / 2f, 99, 13, 0xff9aabc1, false);

            float left = 18, top = 126, gap = 11;
            float cardW = (screenW - left * 2 - gap) / 2f;
            float cardH = 112;
            float contentBottom = top + ((names.length + 1) / 2) * (cardH + gap);
            c.save();
            c.clipRect(0, top, screenW, screenH - 12);
            c.translate(0, -scrollY);
            for (int i = 0; i < names.length; i++) {
                int row = i / 2;
                int col = i % 2;
                float x = left + col * (cardW + gap);
                float y = top + row * (cardH + gap);
                drawCard(c, i, x, y, cardW, cardH);
            }
            c.restore();

            if (contentBottom - scrollY > screenH - 10) {
                rounded(c, 18, screenH - 9, screenW - 18, screenH - 5, 2, 0xff1a2c42);
                float ratio = (screenH - top) / Math.max(1, contentBottom - top);
                float thumbH = Math.max(25, (screenH - top) * ratio);
                float maxScroll = Math.max(1, contentBottom - screenH + 25);
                float thumbY = top + (screenH - top - thumbH) * (scrollY / maxScroll);
                rounded(c, 18, thumbY, 20, thumbY + thumbH, 2, 0xff4b7599);
            }
            center(c, "Касание — выбрать игру", screenW / 2f, screenH - 18, 11, 0xff8497ad, false);
        }

        private void drawCard(Canvas c, int i, float x, float y, float w, float h) {
            rounded(c, x, y, x + w, y + h, 16, 0xff101d2e);
            style(0xff263a52, Paint.Style.STROKE, 1);
            c.drawRoundRect(x, y, x + w, y + h, 16, 16, p);
            float ix = x + 34, iy = y + 34;
            ring(c, ix, iy, 20, 0xff35516d, 2);
            ring(c, ix, iy, 13, accents[i], 2);
            float a = (i * 43 + 22) * (float)Math.PI / 180f;
            dot(c, ix + (float)Math.cos(a) * 13, iy + (float)Math.sin(a) * 13, 4, accents[i]);
            txt(c, String.format(Locale.getDefault(), "%02d", i + 1), x + w - 13, y + 18, 9, 0xff6c8198, true, Paint.Align.RIGHT);
            txt(c, names[i], x + 13, y + 72, 14, Color.WHITE, true, Paint.Align.LEFT);
            txt(c, english[i], x + 13, y + 89, 8, accents[i], true, Paint.Align.LEFT);
            txt(c, "РЕКОРД " + prefs.getInt("best_" + i, 0), x + 13, y + 103, 8, 0xff8194aa, false, Paint.Align.LEFT);
        }

        private void startGame(int id) {
            gameId = id;
            screen = 1;
            score = 0;
            lives = 3;
            round = 0;
            combo = 0;
            lane = 0;
            targetLane = 1;
            ringStops = 0;
            wordProgress = 0;
            shots = 0;
            markerAngle = 0f;
            targetAngle = 95f;
            power = 0.25f;
            pressure = 0.20f;
            playerProgress = 0f;
            ghostProgress = 0.08f;
            catcherX = 0f;
            dropY = 0f;
            dropX = 0f;
            powerLocked = false;
            over = false;
            resultText = "";
            enemies.clear();
            random.setSeed(20261224L + id * 991L + System.currentTimeMillis() % 10000);
            startTime = System.currentTimeMillis();
            lastUpdate = startTime;
            lastBeat = -1;
            lastSpawn = startTime;
            lastTick = -1;
            invalidate();
        }

        private void finishGame(String message) {
            if (over) return;
            over = true;
            resultText = message;
            int old = prefs.getInt("best_" + gameId, 0);
            if (score > old) prefs.edit().putInt("best_" + gameId, score).apply();
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        }

        private void drawGame(Canvas c, long now) {
            if (!over) updateGame(now);
            center(c, "‹", 29, 42, 34, Color.WHITE, false);
            txt(c, names[gameId], 56, 38, 18, Color.WHITE, true, Paint.Align.LEFT);
            txt(c, english[gameId], 56, 56, 9, accents[gameId], true, Paint.Align.LEFT);
            txt(c, "ОЧКИ  " + score, screenW - 18, 38, 12, Color.WHITE, true, Paint.Align.RIGHT);
            float r = Math.min(screenW * 0.40f, (screenH - 235) * 0.34f);
            radius = Math.max(112, r);
            cx = screenW / 2f;
            cy = Math.max(240, screenH * 0.48f);
            ring(c, cx, cy, radius + 15, 0xff172c42, 1.5f);
            ring(c, cx, cy, radius, accents[gameId], 2.2f);
            ring(c, cx, cy, radius * 0.68f, 0xff21364c, 1.4f);
            drawGameWorld(c, now);
            if (!over) {
                center(c, "РЕКОРД  " + prefs.getInt("best_" + gameId, 0), screenW / 2f, screenH - 132, 11, 0xff8094aa, false);
                center(c, helpFor(gameId), screenW / 2f, screenH - 101, 12, 0xffd0dbe8, true);
                center(c, "Нажми «‹» сверху, чтобы выйти", screenW / 2f, screenH - 77, 10, 0xff71859c, false);
            } else {
                rounded(c, 22, screenH - 185, screenW - 22, screenH - 52, 18, 0xff13243a);
                style(0xff2a4865, Paint.Style.STROKE, 1);
                c.drawRoundRect(22, screenH - 185, screenW - 22, screenH - 52, 18, 18, p);
                center(c, "РАУНД ЗАВЕРШЁН", screenW / 2f, screenH - 153, 17, Color.WHITE, true);
                center(c, resultText, screenW / 2f, screenH - 126, 12, accents[gameId], true);
                center(c, "СЧЁТ  " + score + "     РЕКОРД  " + prefs.getInt("best_" + gameId, 0), screenW / 2f, screenH - 101, 12, 0xffd4e0ed, true);
                rounded(c, 38, screenH - 87, screenW / 2f - 6, screenH - 61, 13, 0xff1e6f91);
                rounded(c, screenW / 2f + 6, screenH - 87, screenW - 38, screenH - 61, 13, 0xff26384e);
                center(c, "ЕЩЁ РАЗ", screenW * 0.27f, screenH - 69, 11, Color.WHITE, true);
                center(c, "К ИГРАМ", screenW * 0.73f, screenH - 69, 11, Color.WHITE, true);
            }
            if (!over) postInvalidateDelayed(28);
        }

        private String helpFor(int id) {
            switch (id) {
                case 0: return "Два касания: сила → удар";
                case 1: return "Касайся, чтобы менять орбиту";
                case 2: return "Останови кольцо в цветном секторе";
                case 3: return "Касайся, когда маркер у цели";
                case 4: return "Касайся светящихся точек";
                case 5: return "Попади в ритм голубой дуги";
                case 6: return "Быстро касайся для ускорения";
                case 7: return "Наклоняй или веди пальцем";
                case 8: return "Сбрось давление в зелёной зоне";
                case 9: return "Сила → удар, пять лунок";
                case 10: return "Наклон телефона меняет дорожку";
                default: return "Собери слово КРУГ по буквам";
            }
        }

        private void updateGame(long now) {
            long dt = Math.min(80, Math.max(0, now - lastUpdate));
            lastUpdate = now;
            float elapsed = (now - startTime) / 1000f;
            switch (gameId) {
                case 0:
                case 9:
                    power = (float)(0.12 + 0.88 * (0.5 + 0.5 * Math.sin(elapsed * 2.5)));
                    break;
                case 1: {
                    int tick = (int)(elapsed / 1.65f);
                    if (tick > lastTick) {
                        lastTick = tick;
                        targetLane = (tick * 7 + 1) % 2;
                        if (lane == targetLane) {
                            lives--;
                            combo = 0;
                            if (lives <= 0) finishGame("Орбита потеряна");
                        } else {
                            score += 10 + Math.min(combo, 10);
                            combo++;
                        }
                    }
                    markerAngle = (elapsed * 118f) % 360f;
                    break;
                }
                case 2:
                    for (int i = 0; i < 3; i++) ringAngles[i] = (elapsed * (70 + i * 31) + i * 91) % 360f;
                    break;
                case 3:
                case 5:
                    markerAngle = (elapsed * (gameId == 3 ? 150f : 220f)) % 360f;
                    break;
                case 4: {
                    if (now - lastSpawn > 950 && enemies.size() < 7) {
                        enemies.add(new Enemy(random.nextInt(360), 0.05f));
                        lastSpawn = now;
                    }
                    for (int i = enemies.size() - 1; i >= 0; i--) {
                        Enemy e = enemies.get(i);
                        e.progress += dt / 8500f;
                        if (e.progress > 0.93f) {
                            enemies.remove(i);
                            lives--;
                            if (lives <= 0) finishGame("Ядро перегружено");
                        }
                    }
                    break;
                }
                case 6:
                    ghostProgress = Math.min(0.96f, 0.08f + elapsed * 0.035f);
                    playerProgress = Math.min(1f, playerProgress + dt * 0.00045f);
                    if (playerProgress >= 1f) finishGame("Финиш! Ты обогнал соперника");
                    else if (elapsed > 32f) finishGame("Гонка завершена");
                    break;
                case 7:
                    catcherX = Math.max(-0.75f, Math.min(0.75f, catcherX + (tiltX - catcherX) * 0.045f));
                    if (now - lastSpawn > 1500) {
                        if (dropY > 0.70f) {
                            if (Math.abs(dropX - catcherX) < 0.23f) {
                                score += 20;
                                combo++;
                            } else {
                                lives--;
                                combo = 0;
                                if (lives <= 0) finishGame("Песок рассыпался");
                            }
                        }
                        dropY = 0f;
                        dropX = random.nextFloat() * 1.4f - 0.7f;
                        lastSpawn = now;
                    }
                    dropY += dt / 2200f;
                    break;
                case 8:
                    pressure += dt / 8500f;
                    if (pressure >= 1f) {
                        pressure = 0.18f;
                        lives--;
                        combo = 0;
                        if (lives <= 0) finishGame("Давление вышло из-под контроля");
                    }
                    break;
                case 10: {
                    if (Math.abs(tiltX) > 0.08f) lane = tiltX > 0 ? 1 : 0;
                    int tick = (int)(elapsed / 1.35f);
                    if (tick > lastTick) {
                        lastTick = tick;
                        targetLane = (tick * 5 + 1) % 2;
                        if (lane == targetLane) {
                            lives--;
                            combo = 0;
                            if (lives <= 0) finishGame("Препятствие!");
                        } else {
                            score += 10;
                            combo++;
                        }
                    }
                    markerAngle = (elapsed * 175f) % 360f;
                    break;
                }
            }
        }

        private void drawGameWorld(Canvas c, long now) {
            float elapsed = (now - startTime) / 1000f;
            switch (gameId) {
                case 0:
                case 9:
                    drawGolf(c, gameId == 9 ? 5 : 3);
                    break;
                case 1:
                case 10:
                    drawRunner(c, elapsed);
                    break;
                case 2:
                    drawSpin(c);
                    break;
                case 3:
                case 5:
                    drawTiming(c);
                    break;
                case 4:
                    drawDefense(c);
                    break;
                case 6:
                    drawRace(c);
                    break;
                case 7:
                    drawDrop(c);
                    break;
                case 8:
                    drawPressure(c);
                    break;
                case 11:
                    drawWordSearch(c);
                    break;
            }
            if (over) {
                dot(c, cx, cy, 24, 0xff162b40);
                center(c, "✓", cx, cy + 10, 28, accents[gameId], true);
            }
        }

        private void drawGolf(Canvas c, int holes) {
            ring(c, cx, cy, radius * 0.82f, 0xff244c3c, 7);
            float a = (float)(-Math.PI / 2 + (powerLocked ? 0 : power * Math.PI * 1.65));
            float bx = cx + (float)Math.cos(a) * radius * 0.57f;
            float by = cy + (float)Math.sin(a) * radius * 0.57f;
            dot(c, cx, cy, 8, 0xffe6f4ff);
            dot(c, cx + radius * 0.50f, cy + radius * 0.12f, 9, 0xff08111c);
            ring(c, cx + radius * 0.50f, cy + radius * 0.12f, 11, 0xff6edcff, 1.5f);
            line(c, cx, cy, bx, by, 0xff72dbff, 3);
            dot(c, bx, by, 7, 0xffffffff);
            center(c, (gameId == 9 ? "ЛУНКА " : "ХОЛЬ ") + Math.min(holes, round + 1) + "/" + holes, cx, cy - radius * 0.25f, 13, Color.WHITE, true);
            center(c, powerLocked ? "УДАР!" : "СИЛА " + (int)(power * 100) + "%", cx, cy + radius * 0.42f, 17, 0xff85e7b6, true);
            rounded(c, cx - radius * 0.55f, cy + radius * 0.55f, cx + radius * 0.55f, cy + radius * 0.55f + 7, 4, 0xff183247);
            rounded(c, cx - radius * 0.55f, cy + radius * 0.55f, cx - radius * 0.55f + radius * 1.10f * power, cy + radius * 0.55f + 7, 4, 0xff6edcff);
        }

        private void drawRunner(Canvas c, float elapsed) {
            ring(c, cx, cy, radius * 0.35f, 0xff263a50, 2);
            ring(c, cx, cy, radius * 0.67f, 0xff263a50, 2);
            ring(c, cx, cy, radius * 0.98f, 0xff263a50, 2);
            float laneR = lane == 0 ? radius * 0.35f : radius * 0.67f;
            dot(c, cx, cy - laneR, 9, 0xff70ddff);
            float hazardR = targetLane == 0 ? radius * 0.35f : radius * 0.67f;
            float ha = (elapsed * 90f + 35) * (float)Math.PI / 180f;
            dot(c, cx + (float)Math.cos(ha) * hazardR, cy + (float)Math.sin(ha) * hazardR, 7, 0xffff718e);
            center(c, gameId == 10 ? "TILT RUN" : "ORBIT RUN", cx, cy - 10, 14, 0xffb8c8d8, true);
            center(c, "КОМБО  " + combo, cx, cy + 18, 17, 0xff7de5c7, true);
            center(c, "ЖИЗНИ  " + lives, cx, cy + radius * 0.45f, 12, 0xffffa4b8, true);
            center(c, lane == 0 ? "ВНУТРЕННЯЯ" : "ВНЕШНЯЯ", cx, cy + radius * 0.82f, 10, 0xff8ca3ba, false);
        }

        private void drawSpin(Canvas c) {
            int[] colors = {0xff6edcff, 0xffffc35c, 0xff74e4a6};
            for (int i = 0; i < 3; i++) {
                float rr = radius * (0.30f + i * 0.23f);
                ring(c, cx, cy, rr, 0xff20354a, 8);
                float a = ringAngles[i] * (float)Math.PI / 180f;
                float tx = cx + (float)Math.cos(a) * rr;
                float ty = cy + (float)Math.sin(a) * rr;
                dot(c, tx, ty, 7, colors[i]);
            }
            center(c, (ringStops + 1) + "/3", cx, cy + 7, 28, Color.WHITE, true);
            center(c, "СОВМЕСТИ ЦВЕТА", cx, cy + radius * 0.78f, 11, 0xff9db2c9, true);
        }

        private void drawTiming(Canvas c) {
            float tr = radius * 0.74f;
            float a = markerAngle * (float)Math.PI / 180f;
            float tx = cx + (float)Math.cos(a) * tr;
            float ty = cy + (float)Math.sin(a) * tr;
            float ta = targetAngle * (float)Math.PI / 180f;
            float gx = cx + (float)Math.cos(ta) * tr;
            float gy = cy + (float)Math.sin(ta) * tr;
            dot(c, gx, gy, 11, gameId == 3 ? 0xffffc45c : 0xffb18cff);
            dot(c, tx, ty, 8, 0xff6edcff);
            ring(c, cx, cy, tr, 0xff20364c, 4);
            center(c, gameId == 3 ? "ПОЙМАЙ ЦЕЛЬ" : "ПОПАДИ В РИТМ", cx, cy - 8, 13, Color.WHITE, true);
            center(c, "КОМБО  " + combo, cx, cy + 21, 20, accents[gameId], true);
            center(c, "ЦИКЛ " + (score / 50 + 1), cx, cy + radius * 0.58f, 11, 0xff90a5bb, false);
        }

        private void drawDefense(Canvas c) {
            ring(c, cx, cy, radius * 0.28f, 0xff6edcff, 4);
            ring(c, cx, cy, radius * 0.52f, 0xff283e56, 2);
            ring(c, cx, cy, radius * 0.78f, 0xff283e56, 2);
            dot(c, cx, cy, 14, 0xff6edcff);
            center(c, "ЯДРО", cx, cy + 34, 10, 0xffa8bfd3, true);
            for (Enemy e : enemies) {
                float rr = radius * (0.92f - e.progress * 0.63f);
                float a = e.angle * (float)Math.PI / 180f;
                float ex = cx + (float)Math.cos(a) * rr;
                float ey = cy + (float)Math.sin(a) * rr;
                dot(c, ex, ey, 7 + e.progress * 4, 0xffff668b);
                ring(c, ex, ey, 11 + e.progress * 3, 0xffff9bb0, 1);
            }
            center(c, "КАСАЙСЯ ТОЧЕК", cx, cy + radius * 0.62f, 12, Color.WHITE, true);
            center(c, "ЯДРО  " + lives + " ♥", cx, cy - radius * 0.60f, 12, 0xffff8da7, true);
        }

        private void drawRace(Canvas c) {
            ring(c, cx, cy, radius * 0.78f, 0xff263a50, 10);
            float a = -((playerProgress * 360f) - 90f) * (float)Math.PI / 180f;
            float ga = -((ghostProgress * 360f) - 90f) * (float)Math.PI / 180f;
            dot(c, cx + (float)Math.cos(a) * radius * 0.78f, cy + (float)Math.sin(a) * radius * 0.78f, 9, 0xff6edcff);
            dot(c, cx + (float)Math.cos(ga) * radius * 0.78f, cy + (float)Math.sin(ga) * radius * 0.78f, 7, 0xffff758f);
            center(c, "КРУГ " + Math.min(3, (int)(playerProgress * 3) + 1) + "/3", cx, cy - 13, 17, Color.WHITE, true);
            center(c, "ТВОЯ СКОРОСТЬ", cx, cy + 13, 10, 0xff8ea4ba, true);
            rounded(c, cx - radius * 0.54f, cy + radius * 0.42f, cx + radius * 0.54f, cy + radius * 0.42f + 7, 4, 0xff21374b);
            rounded(c, cx - radius * 0.54f, cy + radius * 0.42f, cx - radius * 0.54f + radius * 1.08f * playerProgress, cy + radius * 0.42f + 7, 4, 0xff6edcff);
            center(c, "ПРИЗРАК " + (int)(ghostProgress * 100) + "%", cx, cy + radius * 0.62f, 10, 0xffff8ca4, false);
        }

        private void drawDrop(Canvas c) {
            ring(c, cx, cy, radius * 0.75f, 0xff283d54, 3);
            float dx = cx + dropX * radius * 0.55f;
            float dy = cy - radius * 0.72f + dropY * radius * 1.18f;
            dot(c, dx, dy, 7, 0xffffc45c);
            dot(c, dx, dy - 7, 4, 0xffffe8a9);
            float catchX = cx + catcherX * radius * 0.55f;
            rounded(c, catchX - 25, cy + radius * 0.54f, catchX + 25, cy + radius * 0.54f + 10, 5, 0xff6edcff);
            center(c, "ПОПАДАНИЯ  " + combo, cx, cy + 8, 14, Color.WHITE, true);
            center(c, "ЖИЗНИ " + lives, cx, cy + radius * 0.82f, 11, 0xffa5bbd0, false);
        }

        private void drawPressure(Canvas c) {
            float start = 135f;
            float sweep = 270f;
            rect.set(cx - radius * 0.78f, cy - radius * 0.78f, cx + radius * 0.78f, cy + radius * 0.78f);
            style(0xff253b52, Paint.Style.STROKE, 17);
            c.drawArc(rect, start, sweep, false, p);
            style(pressure < 0.70f ? 0xff73dfa3 : pressure < 0.88f ? 0xffffc45c : 0xffff6789, Paint.Style.STROKE, 17);
            c.drawArc(rect, start, sweep * pressure, false, p);
            center(c, (int)(pressure * 100) + "%", cx, cy + 8, 34, Color.WHITE, true);
            center(c, "ДАВЛЕНИЕ", cx, cy - 23, 11, 0xff91a8bf, true);
            center(c, "СБРОСЬ В ЗЕЛЁНОЙ ЗОНЕ", cx, cy + radius * 0.57f, 10, 0xff8de2b5, true);
            center(c, "ОСТАЛОСЬ " + lives, cx, cy + radius * 0.80f, 10, 0xff91a8bf, false);
        }

        private void drawWordSearch(Canvas c) {
            float rr = radius * 0.70f;
            for (int i = 0; i < wordLetters.length; i++) {
                float a = (-90 + i * 60) * (float)Math.PI / 180f;
                float x = cx + (float)Math.cos(a) * rr;
                float y = cy + (float)Math.sin(a) * rr;
                dot(c, x, y, 22, i == wordOrder[Math.min(wordProgress, 3)] ? 0xff254e66 : 0xff162b40);
                ring(c, x, y, 22, i == wordOrder[Math.min(wordProgress, 3)] ? 0xff6edcff : 0xff35516c, 1.5f);
                center(c, String.valueOf(wordLetters[i]), x, y + 7, 20, Color.WHITE, true);
            }
            center(c, "СЛОВО", cx, cy - 20, 11, 0xff91a7bd, true);
            center(c, targetWord, cx, cy + 17, 28, Color.WHITE, true);
            center(c, "СОБРАНО " + wordProgress + "/4", cx, cy + radius * 0.62f, 12, 0xff6edcff, true);
        }

        private void tapGame(float x, float y) {
            performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            float elapsed = (System.currentTimeMillis() - startTime) / 1000f;
            switch (gameId) {
                case 0:
                case 9: {
                    if (!powerLocked) {
                        powerLocked = true;
                        return;
                    }
                    shots++;
                    score += power > 0.55f ? 30 : 10;
                    powerLocked = false;
                    int total = gameId == 9 ? 5 : 3;
                    if (shots >= total) finishGame("Ты прошёл " + total + " лунки");
                    break;
                }
                case 1:
                case 10:
                    lane = 1 - lane;
                    break;
                case 2: {
                    float wanted = (ringStops * 105f + 30f) % 360f;
                    float actual = ringAngles[ringStops % 3];
                    float diff = angleDiff(actual, wanted);
                    if (diff < 26f) score += 100;
                    else score += 15;
                    ringStops++;
                    if (ringStops >= 3) finishGame("Все три кольца остановлены");
                    break;
                }
                case 3:
                case 5: {
                    float diff = angleDiff(markerAngle, targetAngle);
                    if (diff < (gameId == 3 ? 22 : 18)) {
                        score += 50;
                        combo++;
                    } else {
                        combo = 0;
                        score = Math.max(0, score - 5);
                    }
                    targetAngle = (targetAngle + 69f) % 360f;
                    if (combo >= 5) finishGame("Отличная точность!");
                    break;
                }
                case 4: {
                    int bestIndex = -1;
                    float bestDistance = radius * 0.34f;
                    for (int i = 0; i < enemies.size(); i++) {
                        Enemy e = enemies.get(i);
                        float rr = radius * (0.92f - e.progress * 0.63f);
                        float a = e.angle * (float)Math.PI / 180f;
                        float ex = cx + (float)Math.cos(a) * rr;
                        float ey = cy + (float)Math.sin(a) * rr;
                        float d = (float)Math.hypot(x - ex, y - ey);
                        if (d < bestDistance) { bestDistance = d; bestIndex = i; }
                    }
                    if (bestIndex >= 0) {
                        enemies.remove(bestIndex);
                        score += 25;
                    } else {
                        score = Math.max(0, score - 2);
                    }
                    if (score >= 200) finishGame("Ядро защищено!");
                    break;
                }
                case 6:
                    playerProgress = Math.min(1f, playerProgress + 0.08f + random.nextFloat() * 0.035f);
                    score += 10;
                    if (playerProgress >= 1f) finishGame("Финиш!");
                    break;
                case 7:
                    catcherX = Math.max(-0.75f, Math.min(0.75f, (x - cx) / (radius * 0.55f)));
                    break;
                case 8:
                    if (pressure >= 0.45f && pressure <= 0.83f) {
                        score += 40;
                        combo++;
                        pressure = 0.15f;
                        if (combo >= 5) finishGame("Давление стабилизировано");
                    } else {
                        lives--;
                        pressure = 0.18f;
                        if (lives <= 0) finishGame("Слишком рано или поздно");
                    }
                    break;
                case 11: {
                    float rr = radius * 0.70f;
                    int chosen = -1;
                    float nearest = 46f;
                    for (int i = 0; i < wordLetters.length; i++) {
                        float a = (-90 + i * 60) * (float)Math.PI / 180f;
                        float lx = cx + (float)Math.cos(a) * rr;
                        float ly = cy + (float)Math.sin(a) * rr;
                        float d = (float)Math.hypot(x - lx, y - ly);
                        if (d < nearest) { chosen = i; nearest = d; }
                    }
                    if (chosen == wordOrder[wordProgress]) {
                        wordProgress++;
                        score += 25;
                        if (wordProgress >= 4) finishGame("Слово «КРУГ» собрано!");
                    } else if (chosen >= 0) {
                        wordProgress = 0;
                        combo = 0;
                    }
                    break;
                }
            }
            invalidate();
        }

        private float angleDiff(float a, float b) {
            float d = Math.abs((a - b) % 360f);
            return Math.min(d, 360f - d);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX() / density;
            float y = event.getY() / density;
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                downX = x; downY = y; lastY = y; moved = false;
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                if (screen == 0) {
                    float dy = lastY - y;
                    if (Math.abs(y - downY) > 5) moved = true;
                    float contentBottom = 126 + 6 * (112 + 11);
                    float maxScroll = Math.max(0, contentBottom - screenH + 35);
                    scrollY = Math.max(0, Math.min(maxScroll, scrollY + dy));
                    lastY = y;
                    invalidate();
                } else if (gameId == 7 && !over) {
                    catcherX = Math.max(-0.75f, Math.min(0.75f, (x - cx) / (radius * 0.55f)));
                    invalidate();
                }
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP) {
                if (screen == 0) {
                    if (!moved && Math.abs(y - downY) < 12) {
                        float contentY = y + scrollY;
                        float top = 126, cardH = 112, gap = 11, left = 18;
                        float cardW = (screenW - left * 2 - gap) / 2f;
                        int row = (int)((contentY - top) / (cardH + gap));
                        int colIndex = x < screenW / 2f ? 0 : 1;
                        int id = row * 2 + colIndex;
                        float cardY = top + row * (cardH + gap);
                        if (contentY >= cardY && contentY <= cardY + cardH && id >= 0 && id < names.length)
                            startGame(id);
                    }
                } else {
                    if (y < 76 && x < 76) {
                        screen = 0; gameId = -1; invalidate(); return true;
                    }
                    if (over) {
                        if (y > screenH - 95 && x < screenW / 2f) startGame(gameId);
                        else if (y > screenH - 95) { screen = 0; gameId = -1; invalidate(); }
                    } else {
                        tapGame(x, y);
                    }
                }
                invalidate();
                return true;
            }
            return true;
        }
    }
}
