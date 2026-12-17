package com.verity.rotnestreborn;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/** Original lane-defense game. All artwork is drawn locally with Android Canvas. */
public final class RotNestGameView extends View {
    private static final float VW = 960f, VH = 540f;
    private static final int MENU = 0, PLAY = 1, WIN = 2, LOSE = 3, HELP = 4;
    private static final int SUNBUD = 0, PEA = 1, SPORE = 2, ROOT = 3, BURST = 4;
    private static final int ROWS = 5, COLS = 8;
    private static final float BX = 98f, BY = 145f, CW = 94f, CH = 70f;
    private static final float RIGHT = BX + CW * COLS;
    private static final int[] COSTS = {50, 100, 75, 125, 150};
    private static final String[] CARD_NAMES = {
            "СОЛНЕЧНИК", "ГОРОХ", "СПОРЫ", "КОРЕНЬ", "ВСПЫШКА"
    };

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random(712903L);
    private final Plant[][] plants = new Plant[ROWS][COLS];
    private final ArrayList<Shot> shots = new ArrayList<>();
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<RotGlob> globs = new ArrayList<>();
    private final ArrayList<Sun> suns = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private final ArrayList<Wave> waves = new ArrayList<>();
    private int state = MENU, mode = 0, selected = PEA;
    private int sunlight = 200, lives = 5, waveNumber = 1, score = 0;
    private float bossHp = 1800f, bossMaxHp = 1800f, bossX = 825f;
    private float gameTime, enemyTimer, sunTimer, globTimer, larvaTimer, slamTimer, burstTimer;
    private float messageTimer, attackWarningTimer, warningRow = -1;
    private float scale = 1f, ox = 0f, oy = 0f;
    private boolean running, shovel, phaseTwo, paused;
    private String message = "Посади ростки и останови заражённое гнездо!";
    private long lastFrame;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long now = System.nanoTime();
            float dt = lastFrame == 0 ? 0.016f : (now - lastFrame) / 1_000_000_000f;
            lastFrame = now;
            if (!paused) update(Math.min(0.04f, Math.max(0f, dt)));
            invalidate();
            postDelayed(this, 16L);
        }
    };

    public RotNestGameView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setFocusable(true);
    }

    public void resumeGame() {
        if (running) return;
        running = true;
        lastFrame = 0;
        removeCallbacks(ticker);
        post(ticker);
    }

    public void pauseGame() {
        running = false;
        lastFrame = 0;
        removeCallbacks(ticker);
    }

    public boolean backToMenu() {
        if (state != MENU) {
            state = MENU;
            paused = false;
            invalidate();
            return true;
        }
        return false;
    }

    private void startGame(int selectedMode) {
        mode = selectedMode;
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++) plants[r][c] = null;
        shots.clear();
        enemies.clear();
        globs.clear();
        suns.clear();
        particles.clear();
        waves.clear();
        sunlight = mode == 1 ? 250 : 200;
        lives = mode == 2 ? 7 : 5;
        score = 0;
        waveNumber = 1;
        bossHp = bossMaxHp = mode == 2 ? 2600f : mode == 1 ? 2200f : 1800f;
        bossX = 825f;
        gameTime = 0;
        enemyTimer = mode == 1 ? 2.0f : mode == 2 ? 4.2f : 5.2f;
        sunTimer = 4f;
        globTimer = 5.5f;
        larvaTimer = 10f;
        slamTimer = 15f;
        burstTimer = 8.5f;
        messageTimer = 3f;
        warningRow = -1;
        attackWarningTimer = 0;
        phaseTwo = false;
        selected = PEA;
        shovel = false;
        paused = false;
        message = mode == 1 ? "УСЛОЖНЁННЫЙ РЕЖИМ: атаки отмечаются стрелками!"
                : mode == 2 ? "ВЫЖИВАНИЕ: продержись против бесконечных волн!"
                : "Собирай солнце, ставь защиту и бей по гнезду!";
        state = PLAY;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF101A22);
        float sx = getWidth() / VW, sy = getHeight() / VH;
        scale = Math.min(sx, sy);
        ox = (getWidth() - VW * scale) * 0.5f;
        oy = (getHeight() - VH * scale) * 0.5f;
        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(scale, scale);
        if (state == MENU) drawMenu(canvas);
        else if (state == HELP) {
            drawBackdrop(canvas);
            drawHelp(canvas);
        } else {
            drawBackdrop(canvas);
            drawBoard(canvas);
            drawPlants(canvas);
            drawSuns(canvas);
            drawShots(canvas);
            drawEnemies(canvas);
            drawGlobs(canvas);
            drawBoss(canvas);
            drawParticles(canvas);
            drawHud(canvas);
            if (state == WIN) drawEnd(canvas, true);
            if (state == LOSE) drawEnd(canvas, false);
            if (paused) drawPause(canvas);
        }
        canvas.restore();
    }

    private void drawBackdrop(Canvas c) {
        p.setShader(new LinearGradient(0, 0, 0, VH,
                new int[]{0xFF18243E, 0xFF28385A, 0xFF142F36}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, VW, VH, p);
        p.setShader(null);
        p.setColor(0xFF1B2737);
        c.drawRect(0, 104, VW, 144, p);
        p.setColor(0xFF596078);
        c.drawRect(0, 111, VW, 117, p);
        c.drawRect(0, 133, VW, 139, p);
        for (int i = 0; i < 20; i++) {
            float x = i * 51f - 10;
            Path plank = new Path();
            plank.moveTo(x, 143);
            plank.lineTo(x + 5, 28 + (i % 4) * 12);
            plank.quadTo(x + 24, 4 + (i % 3) * 10, x + 43, 29 + (i % 4) * 12);
            plank.lineTo(x + 48, 143);
            plank.close();
            p.setColor(i % 2 == 0 ? 0xFF454362 : 0xFF514B70);
            c.drawPath(plank, p);
            p.setColor(0xFF82799C);
            p.setStrokeWidth(1.7f);
            c.drawLine(x + 9, 43, x + 10, 136, p);
        }
        p.setColor(0xFF102C2B);
        for (int i = 0; i < 13; i++) {
            float x = i * 78f + 2;
            c.drawOval(x, 116 + (i % 3) * 4, x + 82, 166, p);
        }
        for (int i = 0; i < 48; i++) {
            float x = (i * 197f + 31) % VW;
            float y = (i * 73f + 16) % 108;
            p.setColor(i % 3 == 0 ? 0x99E9E9FF : 0x4487C4E8);
            c.drawCircle(x, y, i % 4 == 0 ? 1.8f : 1f, p);
        }
    }

    private void drawMenu(Canvas c) {
        p.setShader(new LinearGradient(0, 0, 0, VH,
                new int[]{0xFF17223D, 0xFF485078, 0xFF244C42}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, VW, VH, p);
        p.setShader(null);
        for (int i = 0; i < 32; i++) {
            float x = (i * 163f + 42) % VW, y = (i * 59f + 15) % 250;
            p.setColor(0x88DAE4FF);
            c.drawCircle(x, y, i % 5 == 0 ? 2.4f : 1.1f, p);
        }
        drawBossBody(c, 300, 317, 1.45f, false);
        drawPlantArt(c, 120, 395, SUNBUD, 1.25f, 0);
        drawPlantArt(c, 515, 422, PEA, 1.15f, 0);
        p.setColor(0xAA111629);
        c.drawRoundRect(505, 62, 926, 453, 28, 28, p);
        p.setColor(0xFF6D718A);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        c.drawRoundRect(505, 62, 926, 453, 28, 28, p);
        p.setStyle(Paint.Style.FILL);
        text(c, "ГНИЛОЕ ГНЕЗДО", 714, 118, 35, 0xFFE4E79A, true, Paint.Align.CENTER);
        text(c, "ВОЗРОЖДЕНИЕ", 714, 149, 18, 0xFFF4D8A7, true, Paint.Align.CENTER);
        text(c, "САД ЗАЩИТЫ • НОЧНАЯ ОСАДА", 714, 174, 13, 0xFFD8E1E5, false, Paint.Align.CENTER);
        menuButton(c, 570, 202, 292, 60, "ПРИКЛЮЧЕНИЕ", 0xFF557E4E);
        menuButton(c, 570, 274, 292, 60, "УСЛОЖНЁННЫЙ РЕЖИМ", 0xFF8A594B);
        menuButton(c, 570, 346, 292, 60, "ВЫЖИВАНИЕ", 0xFF526A91);
        text(c, "СОБСТВЕННАЯ ФАНАТСКАЯ ИГРА • V1.0", 22, 521, 12, 0xFFC9D2D1, false, Paint.Align.LEFT);
        text(c, "КАК ИГРАТЬ  ?", 850, 500, 14, 0xFFE7E0C8, true, Paint.Align.CENTER);
    }

    private void menuButton(Canvas c, float x, float y, float w, float h, String label, int color) {
        p.setColor(0xAA0A1118);
        c.drawRoundRect(x + 3, y + 5, x + w + 3, y + h + 5, 12, 12, p);
        p.setColor(color);
        c.drawRoundRect(x, y, x + w, y + h, 12, 12, p);
        p.setColor(0x66FFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        c.drawRoundRect(x + 3, y + 3, x + w - 3, y + h - 3, 10, 10, p);
        p.setStyle(Paint.Style.FILL);
        text(c, label, x + w / 2, y + h / 2 + 7, 18, 0xFFF7F0DA, true, Paint.Align.CENTER);
    }

    private void drawBoard(Canvas c) {
        p.setShader(new LinearGradient(0, BY, 0, BY + CH * ROWS,
                new int[]{0xFF397E45, 0xFF286943, 0xFF245A3D}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(BX - 20, BY - 5, 887, BY + CH * ROWS + 6, 12, 12, p);
        p.setShader(null);
        for (int r = 0; r < ROWS; r++) {
            p.setColor(r % 2 == 0 ? 0x2232C75A : 0x22213A28);
            c.drawRect(BX - 10, BY + r * CH, 880, BY + (r + 1) * CH, p);
            for (int col = 0; col < COLS; col++) {
                float x = BX + col * CW, y = BY + r * CH;
                p.setColor(((r + col) & 1) == 0 ? 0x1BDBF18B : 0x142B4D32);
                c.drawRoundRect(x + 2, y + 2, x + CW - 2, y + CH - 2, 5, 5, p);
                p.setColor(0x1FFFFFFF);
                c.drawLine(x + 4, y + 4, x + CW - 6, y + 4, p);
            }
        }
        p.setColor(0xFF8A8D9A);
        c.drawRect(0, BY - 9, 77, BY + CH * ROWS + 9, p);
        p.setColor(0xFF55596C);
        for (int r = 0; r < ROWS; r++) {
            c.drawRect(8, BY + r * CH + 5, 69, BY + (r + 1) * CH - 5, p);
            p.setColor(0xFFB2AEB5);
            c.drawCircle(38, BY + r * CH + 18, 3, p);
            p.setColor(0xFF55596C);
        }
        p.setColor(0xFF573F35);
        c.drawRect(875, BY, 960, BY + CH * ROWS, p);
        p.setColor(0xFF89644D);
        for (int i = 0; i < 15; i++) {
            float x = 885 + (i % 3) * 22, y = BY + i * 24;
            c.drawOval(x, y, x + 15, y + 7, p);
        }
        if (mode == 1 && attackWarningTimer > 0 && warningRow >= 0) {
            drawWarningArrow(c, 79, cellY((int) warningRow), true);
            drawWarningArrow(c, 900, cellY((int) warningRow), false);
        } else if (mode == 1) {
            for (int r = 0; r < ROWS; r++) {
                if (((int) (gameTime * 1.6f) + r) % 6 == 0) {
                    drawWarningArrow(c, 80, cellY(r), true);
                    drawWarningArrow(c, 899, cellY(r), false);
                }
            }
        }
        for (int i = 0; i < 84; i++) {
            float x = BX + ((i * 97f + 13) % (CW * COLS));
            float y = BY + ((i * 53f + 9) % (CH * ROWS));
            p.setColor(i % 2 == 0 ? 0x6683B35A : 0x5591B6A0);
            c.drawLine(x, y, x + (i % 3 - 1) * 3, y - 4, p);
        }
    }

    private void drawWarningArrow(Canvas c, float x, float y, boolean left) {
        c.save();
        if (!left) c.scale(-1, 1, x, y);
        p.setColor(0xDDF4B55B);
        Path a = new Path();
        a.moveTo(x + 12, y - 10);
        a.lineTo(x - 5, y);
        a.lineTo(x + 12, y + 10);
        a.lineTo(x + 7, y);
        a.close();
        c.drawPath(a, p);
        c.restore();
    }

    private void drawPlants(Canvas c) {
        for (int r = 0; r < ROWS; r++) {
            for (int col = 0; col < COLS; col++) {
                Plant plant = plants[r][col];
                if (plant == null) continue;
                float bob = (float) Math.sin(gameTime * 3.2f + plant.phase) * 2.4f;
                drawPlantArt(c, cellX(col), cellY(r) + bob, plant.type, 0.76f,
                        plant.hp / plant.maxHp);
                if (plant.hp < plant.maxHp * 0.48f) {
                    p.setColor(0xCC2B2521);
                    c.drawRoundRect(cellX(col) - 25, cellY(r) + 27, cellX(col) + 25,
                            cellY(r) + 32, 3, 3, p);
                    p.setColor(0xFFCB6C48);
                    c.drawRoundRect(cellX(col) - 25, cellY(r) + 27,
                            cellX(col) - 25 + 50 * plant.hp / plant.maxHp,
                            cellY(r) + 32, 3, 3, p);
                }
            }
        }
    }

    private void drawPlantArt(Canvas c, float x, float y, int type, float s, float health) {
        c.save();
        c.translate(x, y);
        c.scale(s, s);
        p.setColor(0x55301D17);
        c.drawOval(-28, 24, 29, 34, p);
        if (type == SUNBUD) {
            p.setColor(0xFF39784A);
            c.drawLine(0, 20, 0, -8, p);
            drawLeaf(c, -14, 7, -1.0f);
            drawLeaf(c, 15, 7, 1.0f);
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * i / 12;
                float px = (float) Math.cos(a) * 23, py = (float) Math.sin(a) * 23 - 17;
                p.setColor(i % 2 == 0 ? 0xFFFFD75B : 0xFFE9A83C);
                c.drawOval(px - 8, py - 12, px + 8, py + 12, p);
            }
            p.setShader(new RadialGradient(0, -17, 18,
                    new int[]{0xFFFFEBA0, 0xFFF1B943, 0xFFBD722F}, null, Shader.TileMode.CLAMP));
            c.drawCircle(0, -17, 17, p);
            p.setShader(null);
            p.setColor(0xFF54382A);
            c.drawCircle(-6, -20, 2.8f, p);
            c.drawCircle(6, -20, 2.8f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.4f);
            c.drawArc(-7, -17, 7, -6, 10, 155, false, p);
            p.setStyle(Paint.Style.FILL);
        } else if (type == PEA) {
            p.setColor(0xFF3B8A4B);
            c.drawLine(-2, 16, -2, -8, p);
            drawLeaf(c, -18, 10, -1);
            drawLeaf(c, 16, 11, 1);
            p.setShader(new RadialGradient(-5, -17, 29,
                    new int[]{0xFFC1E27A, 0xFF73B94F, 0xFF376D40}, null, Shader.TileMode.CLAMP));
            c.drawOval(-23, -35, 22, 8, p);
            p.setShader(null);
            p.setColor(0xFF4A8B49);
            c.drawOval(3, -29, 39, -7, p);
            p.setColor(0xFFDAE9A0);
            c.drawCircle(-4, -22, 5.5f, p);
            p.setColor(0xFF152C29);
            c.drawCircle(-2, -22, 2.3f, p);
            p.setColor(0xFFDAE9A0);
            c.drawCircle(11, -21, 4.5f, p);
            p.setColor(0xFF152C29);
            c.drawCircle(12, -21, 2.2f, p);
            p.setColor(0xFF477E43);
            c.drawOval(8, -12, 30, -1, p);
        } else if (type == SPORE) {
            p.setColor(0xFF8A5E9F);
            c.drawRoundRect(-4, -5, 4, 25, 4, 4, p);
            p.setShader(new RadialGradient(-8, -22, 33,
                    new int[]{0xFFD8B6EC, 0xFF935CB5, 0xFF573C73}, null, Shader.TileMode.CLAMP));
            c.drawOval(-30, -42, 30, -1, p);
            p.setShader(null);
            p.setColor(0xFF55385F);
            c.drawOval(-5, -28, 4, -21, p);
            c.drawOval(12, -15, 21, -9, p);
            p.setColor(0xFF9DCB73);
            c.drawOval(-12, 17, 13, 28, p);
        } else if (type == ROOT) {
            p.setColor(0xFF75513A);
            c.drawRoundRect(-22, -20, 22, 25, 10, 10, p);
            p.setColor(0xFF9B7048);
            c.drawOval(-23, -36, 20, 5, p);
            p.setColor(0xFF5C9B4D);
            Path leaves = new Path();
            leaves.moveTo(0, -28); leaves.quadTo(-31, -53, -31, -29);
            leaves.quadTo(-20, -14, 0, -20); leaves.close();
            c.drawPath(leaves, p);
            leaves.reset();
            leaves.moveTo(0, -28); leaves.quadTo(29, -57, 34, -30);
            leaves.quadTo(20, -14, 0, -20); leaves.close();
            c.drawPath(leaves, p);
            p.setColor(0xFFF1D6A0);
            c.drawCircle(-7, -13, 3, p);
            c.drawCircle(7, -13, 3, p);
        } else {
            p.setColor(0xFF4A8C4B);
            c.drawLine(0, 18, 0, -5, p);
            p.setColor(0xFFDB8B3E);
            c.drawCircle(0, -18, 24, p);
            p.setColor(0xFFEBCB70);
            c.drawCircle(-7, -22, 6, p);
            c.drawCircle(8, -22, 6, p);
            p.setColor(0xFF57332D);
            c.drawCircle(-6, -22, 2.5f, p);
            c.drawCircle(9, -22, 2.5f, p);
            p.setColor(0xFFE9D9A4);
            c.drawCircle(0, -7, 5, p);
            p.setColor(0xFFD06B3C);
            c.drawOval(-20, -2, 20, 22, p);
        }
        c.restore();
    }

    private void drawLeaf(Canvas c, float x, float y, float flip) {
        c.save();
        c.translate(x, y);
        c.scale(flip, 1);
        p.setColor(0xFF3D904B);
        Path leaf = new Path();
        leaf.moveTo(0, 0);
        leaf.quadTo(-25, -24, -27, -4);
        leaf.quadTo(-17, 15, 0, 0);
        leaf.close();
        c.drawPath(leaf, p);
        p.setColor(0xFF7DBB61);
        c.drawLine(-3, 0, -22, -5, p);
        c.restore();
    }

    private void drawSuns(Canvas c) {
        for (Sun s : suns) {
            p.setColor(0xFFFFE37E);
            c.drawCircle(s.x, s.y, 13 * s.scale, p);
            p.setColor(0xFFFFF3B7);
            c.drawCircle(s.x - 3, s.y - 4, 5 * s.scale, p);
            p.setColor(0xFFFFC64D);
            c.drawCircle(s.x, s.y, 8 * s.scale, p);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                c.drawCircle(s.x + (float) Math.cos(a) * 17, s.y + (float) Math.sin(a) * 17, 2.4f, p);
            }
        }
    }

    private void drawShots(Canvas c) {
        for (Shot s : shots) {
            if (s.spore) {
                p.setColor(0x995F356E);
                c.drawCircle(s.x, s.y, 14, p);
                p.setShader(new RadialGradient(s.x - 3, s.y - 3, 11,
                        new int[]{0xFFE6C8F6, 0xFFB27AD0, 0xFF754B8F}, null, Shader.TileMode.CLAMP));
                c.drawCircle(s.x, s.y, 10, p);
                p.setShader(null);
            } else {
                p.setColor(0xFF3F793C);
                c.drawCircle(s.x, s.y, 10, p);
                p.setColor(0xFFB6E16D);
                c.drawCircle(s.x - 2, s.y - 3, 6, p);
            }
        }
    }

    private void drawEnemies(Canvas c) {
        for (Enemy e : enemies) {
            if (e.larva) drawLarva(c, e.x, e.y, e.slow > 0);
            else drawBogWalker(c, e.x, e.y, e.kind, e.slow > 0, e.hp / e.maxHp);
        }
    }

    private void drawBogWalker(Canvas c, float x, float y, int kind, boolean slowed, float hp) {
        c.save();
        c.translate(x, y);
        float bob = (float) Math.sin(gameTime * 6 + x * 0.02f) * 2;
        c.translate(0, bob);
        p.setColor(0x5530261B);
        c.drawOval(-21, 24, 22, 32, p);
        p.setColor(0xFF39453A);
        c.drawRoundRect(-12, -2, -6, 28, 3, 3, p);
        c.drawRoundRect(5, -2, 11, 28, 3, 3, p);
        p.setColor(kind == 1 ? 0xFF6C5341 : kind == 2 ? 0xFF455A58 : 0xFF70513F);
        Path coat = new Path();
        coat.moveTo(-14, -9); coat.lineTo(13, -9); coat.lineTo(21, 23);
        coat.lineTo(-19, 23); coat.close();
        c.drawPath(coat, p);
        p.setColor(0xFF8DAD79);
        c.drawCircle(0, -23, kind == 1 ? 17 : 15, p);
        p.setColor(0xFFB8C98C);
        c.drawCircle(-4, -29, 4, p);
        p.setColor(0xFFF0E8D0);
        c.drawCircle(-6, -24, 5, p);
        c.drawCircle(8, -24, 5, p);
        p.setColor(0xFF1D2725);
        c.drawCircle(-5, -24, 2.1f, p);
        c.drawCircle(9, -24, 2.1f, p);
        p.setColor(0xFF4B2D2A);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        c.drawArc(-6, -17, 10, -7, 5, 155, false, p);
        p.setStyle(Paint.Style.FILL);
        if (kind == 1) {
            p.setColor(0xFF9FA6A0);
            c.drawRoundRect(-20, -48, 20, -39, 3, 3, p);
            c.drawRect(-14, -57, 14, -47, p);
        } else if (kind == 2) {
            p.setColor(0xFFB8B8A4);
            c.drawRoundRect(-15, -45, 16, -37, 5, 5, p);
        } else {
            p.setColor(0xFF3C493D);
            c.drawOval(-15, -42, 10, -36, p);
        }
        p.setColor(0xFF839D70);
        c.drawLine(-15, 0, -28, 12, p);
        c.drawLine(14, 0, 25, 12, p);
        if (slowed) {
            p.setColor(0x997FCFE6);
            c.drawCircle(-18, -38, 4, p);
            c.drawCircle(20, -38, 3, p);
        }
        if (hp < 0.99f) {
            p.setColor(0x99231C18);
            c.drawRoundRect(-20, 31, 20, 35, 2, 2, p);
            p.setColor(0xFFD78C56);
            c.drawRect(-20, 31, -20 + 40 * hp, 35, p);
        }
        c.restore();
    }

    private void drawLarva(Canvas c, float x, float y, boolean slowed) {
        c.save();
        c.translate(x, y);
        float wobble = (float) Math.sin(gameTime * 10 + x * 0.03f) * 4;
        p.setColor(0x55331F1B);
        c.drawOval(-16, 9, 40, 17, p);
        for (int i = 0; i < 6; i++) {
            float xx = i * 8.2f, yy = (float) Math.sin(gameTime * 8 + i * 0.75f + x * 0.02f) * 4;
            p.setShader(new LinearGradient(xx - 7, yy - 8, xx + 7, yy + 8,
                    new int[]{0xFFBED77A, 0xFF6D9A4A, 0xFF355D3B}, null, Shader.TileMode.CLAMP));
            c.drawCircle(xx, yy, 7.5f - i * 0.3f, p);
            p.setShader(null);
            p.setColor(0xFF3A673D);
            c.drawLine(xx - 2, yy + 3, xx - 5, yy + 9, p);
            c.drawLine(xx + 3, yy + 3, xx + 6, yy + 8, p);
        }
        p.setColor(0xFF9FC66D);
        c.drawCircle(39, wobble, 11, p);
        p.setColor(0xFFF6EAC6);
        c.drawCircle(43, wobble - 4, 3.4f, p);
        p.setColor(0xFF1F3327);
        c.drawCircle(44, wobble - 4, 1.8f, p);
        p.setColor(slowed ? 0xFF9CD6E8 : 0xFF6F332C);
        c.drawCircle(33, wobble + 3, 3, p);
        c.restore();
    }

    private void drawBoss(Canvas c) {
        float y = cellY(2) + (float) Math.sin(gameTime * 1.7f) * 4;
        drawBossBody(c, bossX, y, 1f, phaseTwo);
        for (int i = 0; i < 4; i++) {
            float px = bossX - 42 + i * 25;
            float py = y + 48 + (float) Math.sin(gameTime * 5 + i) * 6;
            p.setColor(0xFF6A9E4E);
            c.drawOval(px - 8, py - 8, px + 9, py + 8, p);
            p.setColor(0xFF344A34);
            c.drawCircle(px + 4, py - 2, 2, p);
        }
        p.setColor(0xCC151B23);
        c.drawRoundRect(731, 112, 923, 126, 7, 7, p);
        p.setColor(0xFF563B3A);
        c.drawRoundRect(734, 114, 920, 124, 5, 5, p);
        p.setColor(phaseTwo ? 0xFFE56B4A : 0xFF9BC95D);
        c.drawRoundRect(734, 114, 734 + 186 * Math.max(0, bossHp / bossMaxHp), 124, 5, 5, p);
        text(c, phaseTwo ? "ГНЕЗДО • ФАЗА II" : "ГНИЛОЕ ГНЕЗДО", 826, 105, 13,
                0xFFF3E7C8, true, Paint.Align.CENTER);
        if (phaseTwo) {
            p.setColor(0x44F15D40);
            c.drawCircle(bossX - 8, y - 3, 102, p);
        }
    }

    private void drawBossBody(Canvas c, float x, float y, float s, boolean enraged) {
        c.save();
        c.translate(x, y);
        c.scale(s, s);
        float breathe = (float) Math.sin(gameTime * 2.2f) * 3;
        p.setColor(0x55301D19);
        c.drawOval(-99, 67, 93, 88, p);
        p.setColor(0xFF394A30);
        p.setStrokeWidth(11);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 7; i++) {
            float xx = -72 + i * 23;
            Path root = new Path();
            root.moveTo(xx, 38 + breathe);
            root.cubicTo(xx - 16, 62, xx + 15, 62, xx + (i % 2 == 0 ? -9 : 12), 80);
            c.drawPath(root, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        Path body = new Path();
        body.moveTo(-90, -22);
        body.cubicTo(-105, -70, -51, -91, 4, -77);
        body.cubicTo(62, -96, 103, -56, 87, -4);
        body.cubicTo(111, 34, 55, 62, 3, 57);
        body.cubicTo(-44, 71, -98, 36, -90, -22);
        body.close();
        p.setShader(new LinearGradient(-80, -70, 95, 55,
                enraged ? new int[]{0xFF6C5741, 0xFF4D6737, 0xFF273D32}
                        : new int[]{0xFF9A8652, 0xFF617D45, 0xFF354D37},
                null, Shader.TileMode.CLAMP));
        c.drawPath(body, p);
        p.setShader(null);
        p.setColor(0xFF3E4F32);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        c.drawPath(body, p);
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 11; i++) {
            float px = -66 + ((i * 47) % 136), py = -42 + ((i * 29) % 77);
            p.setColor(i % 2 == 0 ? 0xFF594332 : 0xFF35442E);
            c.drawOval(px - 9, py - 7, px + 10, py + 8, p);
            p.setColor(0x66522C2B);
            c.drawCircle(px + 2, py - 2, 3, p);
        }
        p.setShader(new RadialGradient(-55, 8, 24,
                new int[]{0xFF0D1110, 0xFF211A1B, 0xFF604B36}, null, Shader.TileMode.CLAMP));
        c.drawOval(-80, -11, -28, 43, p);
        p.setShader(null);
        p.setColor(0xFF090E0D);
        c.drawCircle(-52, 16, 12 + breathe, p);
        p.setColor(0xFFD0D8AD);
        c.drawCircle(54, 2, 13, p);
        p.setColor(0xFF1B2A20);
        c.drawCircle(58, 4, 6, p);
        p.setColor(0xFFF0B75C);
        c.drawCircle(60, 2, 2, p);
        p.setColor(0xFF3B2A26);
        Path seam = new Path();
        seam.moveTo(25, 25); seam.quadTo(52, 44, 79, 24);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(7);
        c.drawPath(seam, p);
        p.setColor(0xFFB74938);
        p.setStrokeWidth(3);
        c.drawPath(seam, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF557C40);
        for (int i = 0; i < 4; i++) {
            float tx = -42 + i * 27;
            Path tendril = new Path();
            tendril.moveTo(tx, 48);
            tendril.quadTo(tx - 8, 61 + breathe, tx + 2, 70 + breathe);
            tendril.quadTo(tx + 10, 57, tx + 6, 48);
            tendril.close();
            c.drawPath(tendril, p);
        }
        if (enraged) {
            p.setColor(0xB8E45B43);
            c.drawCircle(55, -34, 8, p);
            c.drawCircle(-6, -62, 7, p);
        }
        c.restore();
    }

    private void drawGlobs(Canvas c) {
        for (RotGlob g : globs) {
            p.setColor(0x66512A49);
            c.drawCircle(g.x, g.y, g.splash ? 23 : 17, p);
            p.setShader(new RadialGradient(g.x - 4, g.y - 6, 22,
                    new int[]{0xFFE5D58B, 0xFF91B85A, 0xFF557641, 0xFF48383B},
                    null, Shader.TileMode.CLAMP));
            c.drawOval(g.x - 15, g.y - 18, g.x + 15, g.y + 16, p);
            p.setShader(null);
            p.setColor(0xFF3B5236);
            c.drawCircle(g.x + 5, g.y + 7, 3, p);
            p.setColor(0xFFF1E4A2);
            c.drawCircle(g.x - 6, g.y - 9, 3, p);
            if (g.splash) {
                p.setColor(0x885B9A55);
                c.drawCircle(g.x - 15, g.y + 14, 7, p);
                c.drawCircle(g.x + 17, g.y + 11, 6, p);
            }
        }
    }

    private void drawParticles(Canvas c) {
        for (Particle part : particles) {
            int alpha = Math.max(0, Math.min(255, (int) (255 * part.life / part.maxLife)));
            p.setColor((alpha << 24) | (part.color & 0x00FFFFFF));
            c.drawCircle(part.x, part.y, part.radius, p);
        }
        for (Wave w : waves) {
            p.setColor(w.color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5);
            c.drawCircle(w.x, w.y, w.radius, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    private void drawHud(Canvas c) {
        p.setColor(0xDD151F2B);
        c.drawRoundRect(10, 9, 564, 111, 14, 14, p);
        for (int i = 0; i < 5; i++) {
            float x = 18 + i * 108;
            boolean active = selected == i && !shovel;
            p.setColor(active ? 0xFFB8A76B : 0xFF596276);
            c.drawRoundRect(x, 17, x + 99, 101, 9, 9, p);
            p.setColor(0xFF202A37);
            c.drawRoundRect(x + 3, 20, x + 96, 98, 7, 7, p);
            drawPlantArt(c, x + 49, 56, i, 0.54f, 1);
            text(c, String.valueOf(COSTS[i]), x + 50, 93, 15, 0xFFFFEFB4, true, Paint.Align.CENTER);
        }
        p.setColor(shovel ? 0xFFB7A37A : 0xFF5B6473);
        c.drawRoundRect(558, 19, 630, 99, 9, 9, p);
        text(c, "ЛОПАТА", 594, 52, 12, 0xFFF0E4C5, true, Paint.Align.CENTER);
        drawShovel(c, 594, 72);
        p.setColor(0xDD15202C);
        c.drawRoundRect(644, 13, 948, 105, 12, 12, p);
        text(c, "СОЛНЦЕ " + sunlight, 660, 41, 18, 0xFFFFE37E, true, Paint.Align.LEFT);
        text(c, "ЖИЗНИ " + lives, 835, 41, 16, 0xFFE6C7A7, true, Paint.Align.LEFT);
        text(c, "ВОЛНА " + waveNumber + "   СЧЁТ " + score, 795, 70, 14, 0xFFD6E5CB, true, Paint.Align.CENTER);
        p.setColor(0xFF425044);
        c.drawRoundRect(659, 82, 933, 94, 6, 6, p);
        p.setColor(0xFFDAA75C);
        c.drawRoundRect(659, 82, 659 + 274 * Math.min(1, gameTime / 55f), 94, 6, 6, p);
        text(c, messageTimer > 0 ? message : (mode == 1 ? "УСЛОЖНЁННЫЙ РЕЖИМ" : mode == 2 ? "ВЫЖИВАНИЕ" : "ЗАЩИТИ САД"),
                480, 530, 13, 0xFFF4E8C9, true, Paint.Align.CENTER);
        p.setColor(0xAA111923);
        c.drawRoundRect(907, 157, 950, 203, 8, 8, p);
        text(c, "Ⅱ", 928, 189, 24, 0xFFEDE5D2, true, Paint.Align.CENTER);
        if (phaseTwo && state == PLAY) {
            p.setColor(0x22EB593E);
            c.drawRect(0, 0, VW, VH, p);
        }
    }

    private void drawShovel(Canvas c, float x, float y) {
        c.save();
        c.rotate(-35, x, y);
        p.setColor(0xFF8D603F);
        c.drawRoundRect(x - 3, y - 22, x + 3, y + 24, 3, 3, p);
        p.setColor(0xFFD9D1B4);
        Path blade = new Path();
        blade.moveTo(x - 3, y + 17);
        blade.quadTo(x - 19, y + 31, x, y + 40);
        blade.quadTo(x + 19, y + 31, x + 3, y + 17);
        blade.close();
        c.drawPath(blade, p);
        c.restore();
    }

    private void drawHelp(Canvas c) {
        p.setColor(0xEE151F2C);
        c.drawRoundRect(95, 52, 865, 482, 18, 18, p);
        text(c, "ПРАВИЛА САДА", 480, 100, 30, 0xFFE8E5B0, true, Paint.Align.CENTER);
        String[] lines = {
                "1. Выбери карточку сверху и коснись свободной клетки.",
                "2. Собирай солнечные искры касанием — они нужны для посадки.",
                "3. Горох бьёт прямо, споры замедляют, корень держит проход.",
                "4. Вспышка уничтожает ближайших врагов вокруг себя.",
                "5. Гнездо плюётся слизью, выпускает личинок и заражённые залпы.",
                "6. На второй фазе атаки учащаются. Следи за здоровьем босса.",
                "7. В сложном режиме стрелки показывают опасную дорожку.",
                "Лопата справа от карточек удаляет растение с клетки."
        };
        for (int i = 0; i < lines.length; i++)
            text(c, lines[i], 145, 151 + i * 35, 17, 0xFFE0E6D8, false, Paint.Align.LEFT);
        menuButton(c, 365, 420, 230, 48, "НАЗАД", 0xFF536F53);
    }

    private void drawEnd(Canvas c, boolean win) {
        p.setColor(0xCC09131A);
        c.drawRect(0, 0, VW, VH, p);
        p.setColor(0xFF34404B);
        c.drawRoundRect(240, 145, 720, 395, 18, 18, p);
        text(c, win ? "ГНЕЗДО ПОВЕРЖЕНО!" : "САД ПОГЛОЩЁН", 480, 210, 29,
                win ? 0xFFE3EAA8 : 0xFFE7A99A, true, Paint.Align.CENTER);
        text(c, "СЧЁТ: " + score, 480, 254, 20, 0xFFFFE5B4, true, Paint.Align.CENTER);
        menuButton(c, 360, 290, 240, 54, "ЕЩЁ РАЗ", 0xFF557D4B);
        text(c, "Коснись вне кнопки, чтобы вернуться в меню", 480, 380, 13,
                0xFFE2E5D9, false, Paint.Align.CENTER);
    }

    private void drawPause(Canvas c) {
        p.setColor(0xAA0A1118);
        c.drawRect(0, 0, VW, VH, p);
        p.setColor(0xFF34404D);
        c.drawRoundRect(330, 185, 630, 355, 16, 16, p);
        text(c, "ПАУЗА", 480, 236, 28, 0xFFE8E4C9, true, Paint.Align.CENTER);
        menuButton(c, 370, 270, 220, 55, "ПРОДОЛЖИТЬ", 0xFF557D4B);
    }

    private void update(float dt) {
        if (state != PLAY || dt <= 0) return;
        gameTime += dt;
        if (messageTimer > 0) messageTimer -= dt;
        if (attackWarningTimer > 0) attackWarningTimer -= dt;
        if (!phaseTwo && bossHp <= bossMaxHp * 0.45f) {
            phaseTwo = true;
            message = "ВТОРАЯ ФАЗА! Гнездо пробудилось!";
            messageTimer = 3f;
        }
        enemyTimer -= dt;
        if (enemyTimer <= 0) {
            int row = rng.nextInt(ROWS);
            int kind = rng.nextFloat() < (gameTime > 38 ? 0.33f : 0.18f) ? 1
                    : rng.nextFloat() < 0.24f ? 2 : 0;
            float hp = kind == 1 ? 230 : kind == 2 ? 145 : 95;
            float speed = kind == 2 ? 57 : kind == 1 ? 24 : 34;
            if (mode == 1) { hp *= 1.25f; speed *= 1.22f; }
            enemies.add(new Enemy(918, cellY(row), row, kind, hp, speed, false));
            enemyTimer = Math.max(mode == 1 ? 1.35f : 2.5f,
                    (mode == 2 ? 5.5f : mode == 1 ? 4.3f : 7f) - gameTime * 0.025f);
        }

        sunTimer -= dt;
        if (sunTimer <= 0) {
            float x = BX + 35 + rng.nextInt((int) (CW * 6));
            float y = BY + 15 + rng.nextInt((int) (CH * 4));
            suns.add(new Sun(x, y - 24, y, 25));
            sunTimer = 8.5f + rng.nextFloat() * 3.5f;
        }
        globTimer -= dt;
        if (globTimer <= 0 && bossHp > 0) {
            int row = rng.nextInt(ROWS);
            warningRow = row;
            attackWarningTimer = mode == 1 ? 1.6f : 0.8f;
            globs.add(new RotGlob(bossX - 80, cellY(row) - 2, row, true, 44));
            addBurst(bossX - 72, cellY(row), 0xFF9BBE65, 8);
            message = "Гнездо выплюнуло гнилой ком!";
            messageTimer = 2.1f;
            globTimer = phaseTwo ? 3.7f : 6.4f;
        }
        larvaTimer -= dt;
        if (larvaTimer <= 0 && bossHp > 0) {
            int row = rng.nextInt(ROWS);
            for (int i = 0; i < (phaseTwo ? 3 : 2); i++) {
                enemies.add(new Enemy(bossX - 18 - i * 11, cellY(row) + 7, row, 0,
                        phaseTwo ? 82 : 65, phaseTwo ? 62 : 48, true));
                addBurst(bossX - 12, cellY(row), 0xFF9BC16A, 5);
            }
            message = "Из гнезда выползли личинки!";
            messageTimer = 2.2f;
            larvaTimer = phaseTwo ? 6.2f : 11f;
        }
        burstTimer -= dt;
        if (burstTimer <= 0 && bossHp > 0) {
            int row = rng.nextInt(ROWS);
            int spread = phaseTwo ? 2 : 1;
            for (int r = Math.max(0, row - spread); r <= Math.min(ROWS - 1, row + spread); r++) {
                globs.add(new RotGlob(bossX - 87, cellY(r) - 12, r, false, 28));
                addBurst(bossX - 88, cellY(r) - 12, 0xFFB2CF70, 4);
            }
            message = "Залп заражённых горошин!";
            messageTimer = 2f;
            burstTimer = phaseTwo ? 4.5f : 9f;
        }
        slamTimer -= dt;
        if (slamTimer <= 0 && bossHp > 0) {
            int row = rng.nextInt(ROWS);
            warningRow = row;
            attackWarningTimer = 1.1f;
            waves.add(new Wave(BX + 80, cellY(row), 0x998FCA78));
            for (int col = 0; col < COLS; col++) {
                Plant plant = plants[row][col];
                if (plant != null) plant.hp -= phaseTwo ? 35 : 22;
            }
            message = "УДАР КОРНЯМИ! Полоса повреждена.";
            messageTimer = 2.4f;
            slamTimer = phaseTwo ? 9f : 16f;
        }

        for (int r = 0; r < ROWS; r++) {
            for (int col = 0; col < COLS; col++) {
                Plant plant = plants[r][col];
                if (plant == null) continue;
                plant.phase += dt * 2.5f;
                plant.cooldown -= dt;
                if (plant.type == SUNBUD && plant.cooldown <= 0) {
                    suns.add(new Sun(cellX(col), cellY(r) - 28, cellY(r) - 50, 25));
                    plant.cooldown = 7.6f;
                } else if (plant.type == PEA && plant.cooldown <= 0 && hasTarget(r, col)) {
                    shots.add(new Shot(cellX(col) + 25, cellY(r) - 19, r, 36, false));
                    plant.cooldown = 0.95f;
                } else if (plant.type == SPORE && plant.cooldown <= 0 && hasTarget(r, col)) {
                    shots.add(new Shot(cellX(col) + 23, cellY(r) - 16, r, 22, true));
                    plant.cooldown = 1.35f;
                } else if (plant.type == ROOT && plant.cooldown <= 0) {
                    for (int cc = Math.max(0, col - 1); cc <= Math.min(COLS - 1, col + 1); cc++) {
                        Plant near = plants[r][cc];
                        if (near != null && near.hp < near.maxHp)
                            near.hp = Math.min(near.maxHp, near.hp + 16);
                    }
                    plant.cooldown = 5.5f;
                    addBurst(cellX(col), cellY(r), 0xFF8CCB75, 4);
                } else if (plant.type == BURST && plant.cooldown <= 0 && hasEnemyNearby(r, col)) {
                    explode(cellX(col), cellY(r), r);
                    plants[r][col] = null;
                    break;
                }
            }
        }

        Iterator<Shot> si = shots.iterator();
        while (si.hasNext()) {
            Shot shot = si.next();
            shot.x += 410f * dt;
            boolean hit = false;
            for (Enemy enemy : enemies) {
                if (enemy.row == shot.row && Math.abs(enemy.x - shot.x) < (enemy.larva ? 23 : 25)) {
                    enemy.hp -= shot.damage;
                    if (shot.spore) enemy.slow = 2.8f;
                    addBurst(shot.x, shot.y, shot.spore ? 0xFFDDB5E9 : 0xFFB9E77B, 4);
                    hit = true;
                    break;
                }
            }
            if (!hit && shot.row == 2 && bossHp > 0
                    && shot.x >= bossX - 113 && shot.x <= bossX + 35) {
                bossHp -= shot.damage;
                addBurst(shot.x, shot.y, shot.spore ? 0xFFDDB5E9 : 0xFFB9E77B, 5);
                hit = true;
                if (bossHp <= 0) {
                    bossHp = 0;
                    score += 1000;
                    state = WIN;
                    addBurst(bossX, cellY(2), 0xFFE8D98D, 60);
                }
            }
            if (hit || shot.x > VW + 20) si.remove();
        }

        Iterator<Enemy> ei = enemies.iterator();
        while (ei.hasNext()) {
            Enemy e = ei.next();
            if (e.slow > 0) e.slow -= dt;
            Plant blocker = findBlockingPlant(e.row, e.x);
            if (blocker != null) {
                e.attack -= dt;
                if (e.attack <= 0) {
                    blocker.hp -= e.larva ? 18 : e.kind == 1 ? 22 : 13;
                    e.attack = e.larva ? 0.75f : 1.15f;
                    addBurst(e.x - 8, e.y, 0xFFB6A36B, 3);
                }
            } else {
                e.x -= e.speed * (e.slow > 0 ? 0.48f : 1f) * dt;
            }
            if (e.x < BX - 22) {
                ei.remove();
                lives--;
                if (lives <= 0) state = LOSE;
            } else if (e.hp <= 0) {
                ei.remove();
                score += e.larva ? 20 : 10;
                sunlight += e.larva ? 5 : 10;
                addBurst(e.x, e.y - 16, 0xFF9BC16A, 10);
            }
        }

        Iterator<RotGlob> gi = globs.iterator();
        while (gi.hasNext()) {
            RotGlob g = gi.next();
            g.x -= (g.splash ? 225 : 265) * dt;
            int col = (int) ((g.x - BX) / CW);
            if (col >= 0 && col < COLS) {
                Plant plant = plants[g.row][col];
                if (plant != null && Math.abs(cellX(col) - g.x) < 27) {
                    plant.hp -= g.damage;
                    addBurst(g.x, g.y, 0xFFC28AA0, 12);
                    if (g.splash) {
                        if (col > 0 && plants[g.row][col - 1] != null)
                            plants[g.row][col - 1].hp -= 15;
                        if (col < COLS - 1 && plants[g.row][col + 1] != null)
                            plants[g.row][col + 1].hp -= 15;
                    }
                    gi.remove();
                    continue;
                }
            }
            if (g.x < BX - 30) {
                addBurst(g.x, g.y, 0xFF9AB45C, 5);
                gi.remove();
            }
        }

        Iterator<Sun> sui = suns.iterator();
        while (sui.hasNext()) {
            Sun s = sui.next();
            s.age += dt;
            if (s.y < s.targetY) s.y += 34 * dt;
            s.scale = 1 + (float) Math.sin(s.age * 5) * 0.045f;
            if (s.age > 15) sui.remove();
        }
        Iterator<Wave> wi = waves.iterator();
        while (wi.hasNext()) {
            Wave w = wi.next();
            w.radius += 195 * dt;
            w.life -= dt;
            if (w.life <= 0) wi.remove();
        }
        Iterator<Particle> pi = particles.iterator();
        while (pi.hasNext()) {
            Particle part = pi.next();
            part.x += part.vx * dt;
            part.y += part.vy * dt;
            part.vy += 42 * dt;
            part.life -= dt;
            if (part.life <= 0) pi.remove();
        }
        for (int r = 0; r < ROWS; r++) {
            for (int col = 0; col < COLS; col++) {
                Plant plant = plants[r][col];
                if (plant != null && plant.hp <= 0) {
                    addBurst(cellX(col), cellY(r), 0xFF7EA65B, 12);
                    plants[r][col] = null;
                }
            }
        }
        if (gameTime > waveNumber * 24f) {
            waveNumber++;
            sunlight += 25;
            if (mode == 2) {
                bossHp = Math.min(bossMaxHp, bossHp + bossMaxHp * 0.035f);
                message = "НОВАЯ ВОЛНА " + waveNumber + " — враги быстрее!";
            } else {
                message = "ВОЛНА " + waveNumber + " приближается!";
            }
            messageTimer = 2.4f;
        }
    }

    private boolean hasTarget(int row, int col) {
        float x = cellX(col);
        if (row == 2 && bossHp > 0 && bossX > x + 25) return true;
        for (Enemy e : enemies) if (e.row == row && e.x > x + 20) return true;
        return false;
    }

    private boolean hasEnemyNearby(int row, int col) {
        float x = cellX(col);
        for (Enemy e : enemies) if (e.row == row && Math.abs(e.x - x) < 115) return true;
        return false;
    }

    private Plant findBlockingPlant(int row, float enemyX) {
        int col = (int) ((enemyX - BX + CW * 0.34f) / CW);
        for (int cc = Math.max(0, col - 1); cc >= 0; cc--) {
            Plant plant = plants[row][cc];
            if (plant != null && enemyX <= cellX(cc) + 31 && enemyX >= cellX(cc) - 32)
                return plant;
        }
        return null;
    }

    private void explode(float x, float y, int row) {
        waves.add(new Wave(x, y, 0xAAE9A85B));
        for (Enemy e : enemies) if (e.row == row && Math.abs(e.x - x) < 155) e.hp -= 250;
        if (row == 2 && Math.abs(bossX - x) < 170) bossHp -= 90;
        addBurst(x, y, 0xFFFFC66D, 32);
        message = "ВСПЫШКА! Взрыв очистил дорожку.";
        messageTimer = 1.7f;
    }

    private void addBurst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            float angle = rng.nextFloat() * (float) Math.PI * 2;
            float speed = 25 + rng.nextFloat() * 120;
            particles.add(new Particle(x, y,
                    (float) Math.cos(angle) * speed,
                    (float) Math.sin(angle) * speed - 20,
                    color, 0.45f + rng.nextFloat() * 0.4f, 2 + rng.nextFloat() * 3));
        }
    }

    private void handleTap(float x, float y) {
        if (state == MENU) {
            if (x >= 550 && x <= 890 && y >= 195 && y <= 270) startGame(0);
            else if (x >= 550 && x <= 890 && y >= 270 && y <= 340) startGame(1);
            else if (x >= 550 && x <= 890 && y >= 340 && y <= 420) startGame(2);
            else if (y > 460 && x > 760) state = HELP;
            invalidate();
            return;
        }
        if (state == HELP) { state = MENU; invalidate(); return; }
        if (state == WIN || state == LOSE) {
            if (x >= 350 && x <= 610 && y >= 280 && y <= 355) startGame(mode);
            else state = MENU;
            invalidate();
            return;
        }
        if (state != PLAY) return;
        if (paused) { paused = false; invalidate(); return; }
        if (x > 900 && y > 150 && y < 210) { paused = true; invalidate(); return; }
        for (int i = suns.size() - 1; i >= 0; i--) {
            Sun s = suns.get(i);
            if (distance(x, y, s.x, s.y) < 30) {
                sunlight += s.value;
                addBurst(s.x, s.y, 0xFFFFE17A, 8);
                suns.remove(i);
                invalidate();
                return;
            }
        }
        if (y >= 12 && y <= 108 && x >= 15 && x <= 552) {
            selected = Math.max(0, Math.min(4, (int) ((x - 18) / 108)));
            shovel = false;
            invalidate();
            return;
        }
        if (x >= 558 && x <= 630 && y >= 18 && y <= 102) {
            shovel = !shovel;
            invalidate();
            return;
        }
        if (x >= BX && x < RIGHT && y >= BY && y < BY + CH * ROWS) {
            int col = (int) ((x - BX) / CW);
            int row = (int) ((y - BY) / CH);
            Plant old = plants[row][col];
            if (shovel) {
                if (old != null) {
                    plants[row][col] = null;
                    sunlight += 10;
                    addBurst(cellX(col), cellY(row), 0xFFDABF8A, 8);
                }
                return;
            }
            if (old != null) return;
            if (sunlight < COSTS[selected]) {
                message = "Нужно больше солнца: " + COSTS[selected];
                messageTimer = 1.5f;
                invalidate();
                return;
            }
            sunlight -= COSTS[selected];
            float hp = selected == ROOT ? 245 : selected == BURST ? 80 : 125;
            plants[row][col] = new Plant(selected, hp);
            addBurst(cellX(col), cellY(row), 0xFFA8D77E, 8);
            message = CARD_NAMES[selected] + " ПОСАЖЕН";
            messageTimer = 1.2f;
        }
        invalidate();
    }

    private float cellX(int col) { return BX + col * CW + CW * 0.5f; }
    private float cellY(int row) { return BY + row * CH + CH * 0.5f; }
    private float distance(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = (event.getX() - ox) / scale;
            float y = (event.getY() - oy) / scale;
            handleTap(x, y);
            performClick();
            return true;
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    private void text(Canvas c, String value, float x, float y, float size,
                      int color, boolean bold, Paint.Align align) {
        p.setShader(null);
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(align);
        p.setTypeface(Typeface.create("sans-serif-condensed",
                bold ? Typeface.BOLD : Typeface.NORMAL));
        p.setStyle(Paint.Style.FILL);
        p.clearShadowLayer();
        c.drawText(value, x, y, p);
    }

    private static final class Plant {
        final int type;
        final float maxHp;
        float hp, cooldown = 0.5f, phase;
        Plant(int type, float hp) {
            this.type = type; this.maxHp = hp; this.hp = hp;
            this.cooldown = type == SUNBUD ? 2.5f : type == BURST ? 0.2f : 0.4f;
            this.phase = (float) Math.random() * 6;
        }
    }

    private static final class Shot {
        float x, y;
        final int row, damage;
        final boolean spore;
        Shot(float x, float y, int row, int damage, boolean spore) {
            this.x=x; this.y=y; this.row=row; this.damage=damage; this.spore=spore;
        }
    }

    private static final class Enemy {
        float x, y, hp, maxHp, speed, attack=0.4f, slow=0;
        final int row, kind;
        final boolean larva;
        Enemy(float x, float y, int row, int kind, float hp, float speed, boolean larva) {
            this.x=x; this.y=y; this.row=row; this.kind=kind; this.hp=hp;
            this.maxHp=hp; this.speed=speed; this.larva=larva;
        }
    }

    private static final class RotGlob {
        float x, y;
        final int row, damage;
        final boolean splash;
        RotGlob(float x, float y, int row, boolean splash, int damage) {
            this.x=x; this.y=y; this.row=row; this.splash=splash; this.damage=damage;
        }
    }

    private static final class Sun {
        float x, y, targetY, age=0, scale=1;
        final int value;
        Sun(float x,float y,float targetY,int value) {
            this.x=x; this.y=y; this.targetY=targetY; this.value=value;
        }
    }

    private static final class Particle {
        float x,y,vx,vy,life,maxLife,radius;
        final int color;
        Particle(float x,float y,float vx,float vy,int color,float life,float radius) {
            this.x=x; this.y=y; this.vx=vx; this.vy=vy; this.color=color;
            this.life=life; this.maxLife=life; this.radius=radius;
        }
    }

    private static final class Wave {
        float x,y,radius=18,life=0.9f;
        final int color;
        Wave(float x,float y,int color) { this.x=x; this.y=y; this.color=color; }
    }
}
