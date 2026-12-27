package com.verity.memefusion;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Locale;
import java.util.Random;

/** A self-contained, portrait-device-friendly landscape arcade mash-up. */
public class GameView extends View {
    public interface HostActions {
        void showMultiplayerDialog();
    }

    private static final float W = 1600f, H = 900f;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Random rng = new Random();
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Bullet> bullets = new ArrayList<>();
    private final ArrayList<Plant> plants = new ArrayList<>();
    private final ArrayList<Drop> drops = new ArrayList<>();
    private static final int MINE_SIDE = 8, MINE_TOTAL = 10;
    private static final float MINES_LEFT = 585f, MINES_TOP = 305f, MINES_CELL = 56f;
    private final boolean[][] mineGrid = new boolean[MINE_SIDE][MINE_SIDE];
    private final boolean[][] mineOpen = new boolean[MINE_SIDE][MINE_SIDE];
    private final boolean[][] mineFlagged = new boolean[MINE_SIDE][MINE_SIDE];
    private boolean minesStarted = false, minesLost = false, minesWon = false;
    private int mineFlagCount = 0, mineHitRow = -1, mineHitCol = -1;
    private float minesElapsed = 0f;
    private final String[] plantNames = {"Искра", "Светолист", "Щитолист", "Иней", "Вспышка", "Кристалл", "Колючка", "Двойная искра", "Сумеречник", "Купол", "Жар-пульс", "Пожиратель тени", "Ветродуй", "Звездник", "Малютка", "Ночной цветок"};
    private final String[] plantFiles = {"sprout_1", "sprout_2", "sprout_3", "sprout_4", "sprout_5", "sprout_6", "sprout_7", "sprout_8", "sprout_9", "sprout_10", "sprout_11", "sprout_12", "sprout_13", "sprout_14", "sprout_15", "sprout_16"};
    private final int[] plantCosts = {30, 25, 35, 45, 50, 40, 55, 60, 30, 60, 75, 70, 45, 85, 25, 90};
    private final int[] plantCols = {0, 1, 2, 3, 4};
    private final String[] chessPieces = {"♜", "♞", "♝", "♛", "♚", "♟", "♖", "♘", "♗", "♕", "♔", "♙"};
    private final String[][] board = new String[8][8];
    private final boolean[][] boardWhite = new boolean[8][8];
    private HostActions hostActions;

    private int screen = 0; // 0 menu, 1 game, 2 game over, 3 win
    private int tab = 0; // 0 field, 1 chess, 2 sapper
    private int coins = 140, stars = 0, hp = 5, maxHp = 5, hunger = 18, maxHunger = 20;
    private int superCharge = 0, armor = 0, kills = 0, waves = 0, zombiesDefeated = 0;
    private int chessMoves = 0, minesSolved = 0, pacX = 0, pacY = 3, pacDir = 1;
    private int selectedPlant = -1, selectedChessR = -1, selectedChessC = -1, aimLane = 2;
    private int eventKind = 0; // 1 Ronaldo, 2 knight, 3 parachute, 4 X7
    private float eventX = 0f, eventTimer = 0f, eventCooldown = 23f;
    private boolean alarmActive = false, windPrompt = false, parachuteActive = false, kingActive = false;
    private boolean alarmEnabled = true, multiplayer = false, peerConnected = false, shopOpen = false;
    private LanLink lanLink;
    private float luckyBlockTimer = 22f, lastTouchX = -1;
    private boolean scrollingMap = false;
    private boolean kingDefeated = false;
    private final ArrayList<LuckyDrop> luckyDrops = new ArrayList<>();
    private float kingHp = 0f, kingLane = 2f, kingX = 1650f, dropX = 1550f;
    private float totalTime = 0f, alarmTick = 10f, minuteTick = 60f, windDeadline = 0f;
    private float spawnTick = 4f, hungerTick = 0f, pacTick = 0f, mapOffset = 0f, superFlash = 0f;
    private float leftDx = 0f, leftDy = 0f, rightDx = 0f, rightDy = 0f;
    private boolean leftHeld = false, rightHeld = false;
    private float playerX = 250f, playerY = 430f;
    private long lastFrame = 0L;
    private String toast = "Найди выход из мемного хаоса!";
    private float toastTime = 4f;
    private boolean tutorialShown = false;

    public void setLanLink(LanLink link) { this.lanLink = link; }
    public void beginMultiplayer() { startGame(true); }

    public GameView(Context context, HostActions actions) {
        super(context);
        this.hostActions = actions;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        initChess();
        initMines();
    }

    private void initChess() {
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
            board[r][c] = "";
            boardWhite[r][c] = r >= 6;
        }
        String[] back = {"♜", "♞", "♝", "♛", "♚", "♝", "♞", "♜"};
        for (int c = 0; c < 8; c++) {
            board[0][c] = back[c]; board[1][c] = "♟";
            board[6][c] = "♙"; board[7][c] = back[c].replace("♜", "♖").replace("♞", "♘").replace("♝", "♗").replace("♛", "♕").replace("♚", "♔");
            boardWhite[0][c] = false; boardWhite[1][c] = false;
            boardWhite[6][c] = true; boardWhite[7][c] = true;
        }
    }

    private void initMines() {
        for (int r=0;r<MINE_SIDE;r++) for(int c=0;c<MINE_SIDE;c++) { mineGrid[r][c]=false; mineOpen[r][c]=false; mineFlagged[r][c]=false; }
        int placed=0;
        while(placed<MINE_TOTAL){int r=rng.nextInt(MINE_SIDE),c=rng.nextInt(MINE_SIDE);if(!mineGrid[r][c]){mineGrid[r][c]=true;placed++;}}
        minesStarted=minesLost=minesWon=false; mineFlagCount=0; mineHitRow=mineHitCol=-1; minesElapsed=0f; minesSolved=0;
    }

    private void startGame(boolean multi) {
        screen = 1; tab = 0; multiplayer = multi; peerConnected = lanLink != null && lanLink.isConnected();
        coins = 140; stars = 0; hp = maxHp = 5; hunger = maxHunger = 18; superCharge = 0; armor = 1;
        kills = zombiesDefeated = waves = chessMoves = minesSolved = 0;
        totalTime = 0; alarmTick = 10; minuteTick = 60; windDeadline = 0; spawnTick = 2.8f; hungerTick = 0;
        eventCooldown = 22f; eventTimer = 0; eventKind = 0; alarmActive = windPrompt = parachuteActive = kingActive = false;
        playerX = 250; playerY = 430; mapOffset = 0; selectedPlant = -1; shopOpen=false; selectedChessR = selectedChessC = -1;
        enemies.clear(); bullets.clear(); plants.clear(); drops.clear(); luckyDrops.clear(); kingDefeated=false; luckyBlockTimer=20f; initChess(); initMines();
        for (int lane = 0; lane < 3; lane++) plants.add(new Plant(455, lane, lane == 1 ? 0 : 1));
        toast = "Защити маяк. Выращивай защитные ростки и следи за запасом сил!"; toastTime = 6;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() == 0 || getHeight() == 0) return;
        float sx = getWidth() / W, sy = getHeight() / H;
        canvas.save(); canvas.scale(sx, sy);
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (screen == 0) drawMenu(canvas);
        else if (screen == 1) { update(dt); drawGame(canvas); }
        else drawEnd(canvas);
        canvas.restore();
        postInvalidateDelayed(16);
    }

    private void update(float dt) {
        totalTime += dt;
        if (minesStarted && !minesLost && !minesWon) minesElapsed += dt;
        if (toastTime > 0) toastTime -= dt;
        if (superFlash > 0) superFlash -= dt;
        playerX = clamp(playerX + leftDx * 240f * dt, 150, 500);
        playerY = clamp(playerY + leftDy * 240f * dt, 220, 770);
        if (leftHeld && (Math.abs(leftDx) + Math.abs(leftDy) < 0.1f)) { leftDx = leftDy = 0; }

        spawnTick -= dt;
        if (spawnTick <= 0 && zombiesDefeated < 18) {
            spawnTick = Math.max(2.2f, 5.2f - waves * 0.16f) + rng.nextFloat() * 1.8f;
            int lane = rng.nextInt(5);
            String[] z = {"shade_wanderer", "shade_runner", "shade_guard", "shade_tall", "shade_captain", "shade_colossus"};
            String file = z[rng.nextInt(z.length)];
            float speed = file.contains("runner") ? 50 : file.contains("colossus") ? 18 : file.contains("captain") ? 25 : 34 + rng.nextInt(14);
            enemies.add(new Enemy(1630 + rng.nextInt(120), lane, file, speed, file.contains("giant") ? 8 : file.contains("guard") ? 3 : 2));
            if (rng.nextFloat() < 0.14f) { waves++; spawnTick *= 0.75f; }
        }
        // Plants keep their original, recognizable sprites and use role-specific behavior.
        for (Plant plant : plants) {
            plant.cooldown -= dt;
            if (plant.type == 1 && plant.cooldown <= 0) { coins += 6; plant.cooldown = 8f; }
            else if (plant.type == 0 || plant.type == 3 || plant.type == 6 || plant.type == 7 || plant.type == 8 || plant.type == 13 || plant.type == 14 || plant.type == 15) {
                float range = (plant.type == 8 || plant.type == 14) ? 620 : 1030;
                Enemy target = nearestEnemyInLane(plant.lane, range);
                if (target != null && plant.cooldown <= 0) {
                    int damage = (plant.type == 6 || plant.type == 15) ? 2 : 1;
                    boolean slow = plant.type == 3;
                    bullets.add(new Bullet(plant.x + 45, plant.lane, plant.type == 8 ? 520 : 400, damage, slow));
                    if (plant.type == 7) bullets.add(new Bullet(plant.x + 28, plant.lane, 430, 1, false));
                    if (plant.type == 13) {
                        if (plant.lane > 0) bullets.add(new Bullet(plant.x + 40, plant.lane - 1, 380, 1, false));
                        if (plant.lane < 4) bullets.add(new Bullet(plant.x + 40, plant.lane + 1, 380, 1, false));
                    }
                    plant.cooldown = plant.type == 6 || plant.type == 7 ? 1.2f : plant.type == 14 ? 2.2f : 1.6f;
                }
            } else if (plant.type == 2 || plant.type == 9) {
                // Walnut and pumpkin act as lane barriers; enemy collision wears them down.
            } else if (plant.type == 4 && plant.cooldown <= 0) {
                Enemy target = nearestEnemyInLane(plant.lane, 270);
                if (target != null) { target.hp -= 3; plant.cooldown = 7f; superFlash = 0.3f; }
            } else if (plant.type == 5 && plant.cooldown <= 0) {
                Enemy target = nearestEnemyInLane(plant.lane, 250);
                if (target != null) { target.hp -= 5; plant.cooldown = 9f; }
            } else if (plant.type == 10 && plant.cooldown <= 0) {
                Enemy target = nearestEnemyInLane(plant.lane, 850);
                if (target != null) { for (Enemy e : enemies) if (e.lane == plant.lane) e.hp -= 5; plant.cooldown = 12f; superFlash = 0.6f; }
            } else if (plant.type == 11 && plant.cooldown <= 0) {
                Enemy target = nearestEnemyInLane(plant.lane, 230);
                if (target != null) { target.hp -= 8; plant.cooldown = 6f; }
            } else if (plant.type == 12 && plant.cooldown <= 0) {
                boolean any = false; for (Enemy e : enemies) { e.slowTimer = 0; e.x += 22; any = true; }
                if (any) plant.cooldown = 14f;
            }
        }
        Iterator<Bullet> bit = bullets.iterator();
        while (bit.hasNext()) {
            Bullet b = bit.next(); b.x += b.speed * dt;
            if (b.x > 1680) { bit.remove(); continue; }
            for (Enemy e : enemies) if (e.lane == b.lane && Math.abs(e.x - b.x) < 34) { e.hp -= b.damage; if (b.slow) e.slowTimer = 1.8f; bit.remove(); break; }
        }
        Iterator<Enemy> eit = enemies.iterator();
        while (eit.hasNext()) {
            Enemy e = eit.next(); if (e.slowTimer > 0) e.slowTimer -= dt;
            e.x -= e.speed * (e.slowTimer > 0 ? 0.48f : 1f) * dt;
            for (Plant pl : plants) if ((pl.type == 2 || pl.type == 9) && pl.hp > 0 && pl.lane == e.lane && e.x < pl.x + 66 && e.x > pl.x + 18) { e.x = pl.x + 66; pl.hp -= dt * 0.38f; break; }
            if (e.hp <= 0) {
                eit.remove(); zombiesDefeated++; kills++; coins += 8 + rng.nextInt(8); superCharge = Math.min(100, superCharge + 9);
                if (rng.nextFloat() < 0.45f) drops.add(new Drop(e.x, laneY(e.lane), "flesh", 9));
                if (kills > 0 && kills % 3 == 0) { stars = Math.min(7, stars + 1); toast = "Серия! +1 метка. Помехи становятся активнее."; toastTime = 3.2f; }
            } else if (e.x < playerX + 80 && e.lane == nearestLane(playerY)) {
                eit.remove();
                boolean shielded = armor > 0;
                if (shielded) armor--; else hp--;
                if (hp <= 0) { finish(false); return; }
                toast = shielded ? "Тень достигла героя: защита поглотила толчок." : "Тень достигла героя: потеряно сердце."; toastTime = 3;
            }
        }
        Iterator<Drop> dit = drops.iterator();
        while (dit.hasNext()) { Drop d = dit.next(); d.life -= dt; if (d.life <= 0) dit.remove(); }
        Iterator<Plant> pit = plants.iterator();
        while (pit.hasNext()) { Plant pl = pit.next(); if ((pl.type == 2 || pl.type == 9) && pl.hp <= 0) pit.remove(); }

        hungerTick += dt;
        if (hungerTick >= 8f) {
            hungerTick = 0; hunger = Math.max(0, hunger - 1);
            if (hunger == 0) { hp--; toast = "Запас сил истощается. Найди энергетический паёк."; toastTime = 2.5f; if (hp <= 0) { finish(false); return; } }
        }
        pacTick += dt;
        if (pacTick >= 2.8f) { pacTick = 0; pacX = (pacX + pacDir + 8) % 8; if (rng.nextFloat() < 0.35f) pacY = rng.nextInt(8); if (rng.nextFloat() < 0.2f) pacDir *= -1; if (!board[pacY][pacX].isEmpty()) { board[pacY][pacX] = ""; toast = "Световой шар коснулся фигуры. Подай сигнал, чтобы остановить его."; toastTime = 2.5f; } }

        alarmTick -= dt;
        if (alarmTick <= 0 && alarmEnabled) { alarmActive = true; alarmTick = 10f; playTone(false); toast = "⏰ БУДИЛЬНИК ЗВЕНИТ! Нажми ВЫКЛ."; toastTime = 4; }
        minuteTick -= dt;
        if (minuteTick <= 0 && !windPrompt) { windPrompt = true; windDeadline = 10f; toast = "Нужно завести таймер! Осталось 10 секунд."; toastTime = 5; }
        if (windPrompt) { windDeadline -= dt; if (windDeadline <= 0) { windPrompt = false; stars = Math.min(7, stars + 1); eventKind = 4; eventX = 1630; eventTimer = 7f; playTone(true); toast = "Таймер пропущен: активировался критический сбой!"; toastTime = 4; minuteTick = 60; } }

        eventCooldown -= dt;
        if (eventKind == 0 && eventCooldown <= 0 && stars > 0) {
            eventKind = stars >= 7 ? 4 : (rng.nextBoolean() ? 1 : 2);
            if (eventKind == 4) playTone(true);
            eventX = 1630; eventTimer = 7f; eventCooldown = Math.max(14f, 31f - stars * 1.5f);
            toast = eventKind == 1 ? "Появилась цифровая помеха! Используй сигнал." : eventKind == 2 ? "Приближается тень! Подай сигнал." : "Критический сбой! Седьмая метка активна!";
            toastTime = 4;
        }
        if (eventKind != 0) {
            eventTimer -= dt; eventX -= (eventKind == 4 ? 235 : 180) * dt;
            if (eventX < 380) {
                if (eventKind == 4) { finish(false); return; }
                if (armor > 0) armor--; else hp--;
                stars = Math.max(0, stars - 1);
                if (hp <= 0) { finish(false); return; }
                toast = "Помеха достигла героя: потеряно сердце и метка."; toastTime = 3;
                eventKind = 0; eventCooldown = 18f;
            }
            if (eventTimer <= 0) eventKind = 0;
        }
        if (parachuteActive) {
            dropX -= 130 * dt;
            if (dropX < 350) { parachuteActive = false; if (armor > 0) armor--; else hp--; if (hp <= 0) { finish(false); return; } toast = "Груз упал! Потеряно сердце."; toastTime = 3; }
        } else if (totalTime > 35 && ((int) totalTime) % 47 == 0) {
            parachuteActive = true; dropX = 1550; kingLane = rng.nextInt(5); toast = "Парашютный груз приближается! Уведи его сигналом."; toastTime = 3.5f;
        }
        if (!kingActive && !kingDefeated && totalTime > 70 && zombiesDefeated >= 8) { kingActive = true; kingHp = 12; kingX = 1620; kingLane = 2; toast = "Кристальный хранитель движется по линии! Останови его."; toastTime = 4; }
        if (kingActive) {
            kingX -= 42 * dt;
            if (kingX < 420) {
                kingActive = false;
                plants.removeIf(pl -> pl.lane == (int)kingLane);
                enemies.removeIf(en -> en.lane == (int)kingLane);
                if (armor > 0) armor--; else hp--; if (hp <= 0) { finish(false); return; }
                toast = "Хранитель смёл всю линию! Потеряно сердце."; toastTime = 3;
            }
        }
        if (zombiesDefeated >= 18 && enemies.isEmpty() && chessMoves >= 12 && minesSolved >= 54 && kingDefeated) finish(true);
        luckyBlockTimer -= dt;
        if (luckyBlockTimer <= 0 && luckyDrops.size() < 2) { luckyDrops.add(new LuckyDrop(720 + rng.nextInt(550), laneY(rng.nextInt(5)) - 10)); luckyBlockTimer = 24 + rng.nextInt(22); }
        Iterator<LuckyDrop> ldit = luckyDrops.iterator(); while (ldit.hasNext()) { LuckyDrop ld = ldit.next(); ld.life -= dt; if (ld.life <= 0) ldit.remove(); }
        if (lanLink != null) { lanLink.send(playerX, playerY, hp); peerConnected = lanLink.isConnected(); }
    }

    private Enemy nearestEnemyInLane(int lane, float range) {
        Enemy nearest = null; float dist = range;
        for (Enemy e : enemies) if (e.lane == lane && e.x > 0) { float d = e.x; if (d < dist) { dist = d; nearest = e; } }
        return nearest;
    }

    private void drawMenu(Canvas c) {
        drawBackground(c);
        fill(c, 0, 0, W, H, 0x99000000);
        text(c, "МЕМЕ: ВЫЖИВАНИЕ", 800, 170, 72, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "СТРАТЕГИЯ • ГОЛОВОЛОМКИ • ВЫЖИВАНИЕ", 800, 225, 24, 0xFFFFD35A, true, Paint.Align.CENTER);
        drawImage(c, "hero_bot", 140, 320, 300, 410);
        drawImage(c, "mystery_crate", 1170, 360, 145, 145);
        drawImage(c, "shade_group", 1330, 390, 180, 230);
        round(c, 500, 340, 1100, 445, 26, 0xFF293C42, 0xFFFFD35A, 4);
        text(c, "ОДИНОЧНАЯ ИГРА", 800, 400, 34, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "Защита линий, шахматы и классический Сапёр", 800, 450, 21, 0xFFE1EAF0, false, Paint.Align.CENTER);
        button(c, 650, 505, 950, 585, "ИГРАТЬ", 0xFF2E9957);
        button(c, 650, 610, 950, 690, "МУЛЬТИПЛЕЕР", 0xFF326DAD);
        text(c, "Авторская графика без сторонних игровых спрайтов", 800, 755, 18, 0xFFCFD8DC, false, Paint.Align.CENTER);
    }

    private void drawGame(Canvas c) {
        drawBackground(c);
        fill(c, 0, 0, W, 170, 0xD91B2027);
        text(c, "МОНЕТЫ", 270, 35, 15, 0xFFFFD98A, true, Paint.Align.LEFT);
        text(c, String.valueOf(coins), 360, 72, 36, 0xFFFFE08A, true, Paint.Align.LEFT);
        text(c, "МЕТКИ", 470, 35, 15, 0xFFFFD98A, true, Paint.Align.LEFT);
        text(c, stars + "/7", 600, 70, 32, Color.WHITE, true, Paint.Align.LEFT);
        text(c, String.format(Locale.US, "%02d:%02d", (int)totalTime / 60, (int)totalTime % 60), 820, 64, 34, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "ВРЕМЯ", 820, 98, 18, 0xFFBBC7CC, false, Paint.Align.CENTER);
        button(c, 940, 24, 1080, 82, alarmActive ? "ВЫКЛ" : "⏱", alarmActive ? 0xFFB63D3D : 0xFF48545F);
        if (windPrompt) button(c, 1090, 24, 1270, 82, "ЗАВЕСТИ", 0xFFAE6C20);
        button(c, 1300, 24, 1450, 82, "МАГАЗИН", 0xFF9B7027);
        button(c, 1460, 24, 1580, 82, "ПАУЗА", 0xFF49535A);
        text(c, "♥ " + hp + "/" + maxHp, 70, 145, 26, 0xFFFF7777, true, Paint.Align.LEFT);
        drawHeartRow(c, 240, 111);
        drawHunger(c, 475, 112);
        text(c, multiplayer ? (peerConnected ? "ДУО: ПОДКЛЮЧЁН" : "ДУО: ЖДЁМ ДРУГА") : "ОДИНОЧНО", 1225, 135, 18, peerConnected ? 0xFF84E89C : 0xFFB4C0C7, true, Paint.Align.CENTER);
        drawBar(c, 700, 122, 160, 18, armor / 5f, 0xFF35C66B, "Броня");
        drawBar(c, 880, 122, 160, 18, superCharge / 100f, 0xFF39A9EA, "ИМПУЛЬС");
        drawBar(c, 1065, 122, 135, 16, hp / (float) Math.max(1,maxHp), 0xFFE44848, "HP");

        // The battlefield scrolls with the finger; repeated tiles make the arena feel broad.
        for (int i = 0; i < 7; i++) {
            float x = 70 + i * 230 - (mapOffset % 230);
            fill(c, x, 185, x + 215, 790, 0x223A5640);
            for (int lane = 0; lane < 5; lane++) line(c, x, laneY(lane) + 52, x + 215, laneY(lane) + 52, 0x447A8E61, 2);
        }
        for (Plant plant : plants) drawPlant(c, plant);
        for (Drop d : drops) drawImage(c, "energy_snack", d.x, d.y, 36, 36);
        for (LuckyDrop ld : luckyDrops) { drawImage(c, "lucky_block.webp", ld.x, ld.y, 58, 58); text(c, "?", ld.x+29, ld.y+39, 26, Color.WHITE, true, Paint.Align.CENTER); }
        for (Bullet b : bullets) {
            fillOval(c, b.x, laneY(b.lane) + 38, b.x + 27, laneY(b.lane) + 65, b.slow ? 0xFF9BEFFF : 0xFF7DEB8E);
            fillOval(c, b.x + 5, laneY(b.lane) + 43, b.x + 13, laneY(b.lane) + 51, Color.WHITE);
        }
        for (Enemy e : enemies) drawEnemy(c, e);
        drawImage(c, "golden_freddy.webp", playerX - 60, playerY - 100, 145, 180);
        if (peerConnected && lanLink != null) { drawImage(c, "golden_freddy.webp", lanLink.getPeerX() - 42, lanLink.getPeerY() - 80, 110, 142); text(c, "ДРУГ", lanLink.getPeerX() + 10, lanLink.getPeerY() + 70, 16, 0xFF9FEAFF, true, Paint.Align.CENTER); }
        if (eventKind != 0) drawEvent(c);
        if (parachuteActive) drawParachute(c);
        if (kingActive) drawKing(c);
        if (tab == 1) drawChessPanel(c);
        if (tab == 2) drawMinesPanel(c);
        drawControls(c);
        if (shopOpen) drawShop(c);
        if (alarmActive) {
            round(c, 610, 184, 1010, 255, 18, 0xEE6F2222, 0xFFFFD6D6, 3);
            text(c, "ЗВЕНИТ! ОТКЛЮЧИ СИГНАЛ", 810, 230, 25, Color.WHITE, true, Paint.Align.CENTER);
        }
        if (toastTime > 0) {
            round(c, 450, 758, 1150, 806, 12, 0xDD151C24, 0xFF9DB8C7, 2);
            text(c, toast, 800, 790, 20, Color.WHITE, true, Paint.Align.CENTER);
        }
        if (windPrompt) text(c, "Завести: " + Math.max(0, (int)Math.ceil(windDeadline)) + "с", 1180, 102, 20, 0xFFFFC56E, true, Paint.Align.CENTER);
        button(c, 20, 810, 170, 870, "ПОЛЕ", tab == 0 ? 0xFF426F4D : 0xFF37424A);
        button(c, 185, 810, 335, 870, "ШАХМАТЫ", tab == 1 ? 0xFF426F4D : 0xFF37424A);
        button(c, 350, 810, 500, 870, "САПЁР", tab == 2 ? 0xFF426F4D : 0xFF37424A);
        text(c, "Тени " + zombiesDefeated + "/18  •  шахматы " + chessMoves + "/12  •  сапёр " + minesSolved + "/54", 840, 890, 18, 0xFFDCE6E8, false, Paint.Align.CENTER);
    }

    private void drawBackground(Canvas c) {
        fill(c,0,0,W,H,0xFF18283B); fill(c,0,170,W,790,0xFF284437); fill(c,0,790,W,900,0xFF162B25); fill(c,0,0,W,170,0xFF20344A);
        for(int i=0;i<7;i++){float x=i*270f-35;fillOval(c,x,115+(i%3)*28,x+210,250+(i%3)*28,0xFF344C59);fillOval(c,x+38,155+(i%3)*26,x+250,278+(i%3)*26,0xFF3B5948);}
        for(int i=0;i<5;i++){float y=235+i*108;fill(c,0,y+52,W,y+108,0x223A654A);line(c,0,y+53,W,y+53,0x558EBB79,2);}
    }

    private void drawPlant(Canvas c, Plant plant) {
        String file = plantFiles[Math.max(0, Math.min(plant.type, plantFiles.length - 1))];
        float y = laneY(plant.lane);
        drawImage(c, file, plant.x, y - 10, 78, 93);
        if (plant.type == 2 || plant.type == 9) { round(c, plant.x - 2, y + 67, plant.x + 78, y + 75, 4, 0xFFB99551, 0xFF5C482A, 1); drawBar(c, plant.x, y - 18, 75, 7, plant.hp / 9f, 0xFF79C66A, ""); }
    }

    private void drawEnemy(Canvas c, Enemy e) {
        drawImage(c, e.file, e.x - 36, laneY(e.lane) - 7, e.file.contains("giant") ? 110 : 78, e.file.contains("giant") ? 128 : 96);
        drawBar(c, e.x - 20, laneY(e.lane) - 18, 54, 7, e.hp / e.maxHp, 0xFF78D85A, "");
    }

    private void drawEvent(Canvas c) {
        fill(c,0,180,W,790,0x18000000);float size=210+(1630-eventX)*.10f,cx=eventX+size*.5f,cy=450;
        round(c,eventX,300,eventX+size,600,24,0xFF202C43,0xFF7DE6EA,5);
        fillOval(c,cx-58,cy-72,cx+58,cy+44,0xFF74D5C5);fillOval(c,cx-32,cy-33,cx-12,cy-13,Color.WHITE);fillOval(c,cx+12,cy-33,cx+32,cy-13,Color.WHITE);
        fillOval(c,cx-25,cy-26,cx-17,cy-18,0xFF152A35);fillOval(c,cx+17,cy-26,cx+25,cy-18,0xFF152A35);
        text(c,eventKind==1?"СБОЙ":eventKind==2?"ТЕНЬ":"X7",cx,540,30,Color.WHITE,true,Paint.Align.CENTER);
        round(c,1070,710,1530,770,12,0xCC22232C,0xFFFFFFFF,2);text(c,"ПОДАТЬ СИГНАЛ",1300,750,27,Color.WHITE,true,Paint.Align.CENTER);
    }

    private void drawParachute(Canvas c) {
        float x = dropX;
        fillOval(c, x - 5, 245, x + 145, 310, 0xFFDC665D);
        line(c, x + 10, 285, x + 56, 362, Color.WHITE, 3); line(c, x + 130, 285, x + 78, 362, Color.WHITE, 3);
        round(c, x + 38, 355, x + 112, 430, 10, 0xFFB7823D, 0xFFFFE3A0, 3);
        text(c, "DROP", x + 75, 399, 20, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void drawKing(Canvas c) {
        drawImage(c, "crystal_boss", kingX, laneY((int)kingLane) - 42, 145, 140);
        drawBar(c, kingX + 8, laneY((int)kingLane) - 54, 120, 10, kingHp / 12f, 0xFFDE4B52, "");
    }

    private void drawControls(Canvas c) {
        // Left stick moves the explorer; right stick chooses a lane for the signal.
        fillOval(c, 55, 560, 245, 750, 0x66505C68);
        fillOval(c, 104 + leftDx * 35, 609 + leftDy * 35, 196 + leftDx * 35, 701 + leftDy * 35, 0xCCB7C7D0);
        fillOval(c, 1320, 560, 1510, 750, 0x66505C68);
        fillOval(c, 1370 + rightDx * 28, 610 + rightDy * 28, 1460 + rightDx * 28, 700 + rightDy * 28, 0xCCB7C7D0);
        button(c, 1040, 470, 1210, 550, "СИГНАЛ", 0xFF397E85);
        button(c, 1225, 470, 1415, 550, "ИМПУЛЬС", 0xFF397E85);
        button(c, 1450, 470, 1580, 550, "УЛЬТА", superCharge >= 100 ? 0xFF238EC2 : 0xFF45525A);
        drawImage(c, "pulse_icon", 1504, 480, 38, 38);
        button(c, 270, 725, 430, 790, "СОБРАТЬ", 0xFF80602C);
        text(c, "ходьба", 150, 778, 17, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "прицел", 1415, 778, 17, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void drawChessPanel(Canvas c) {
        round(c, 520, 195, 1100, 780, 14, 0xEE17212A, 0xFFFFD57A, 3);
        text(c, "ШАХМАТЫ: ХОД ОТКРЫВАЕТ КЛЕТКУ", 810, 238, 25, Color.WHITE, true, Paint.Align.CENTER);
        float size = 56, left = 585, top = 260;
        for (int r = 0; r < 8; r++) for (int col = 0; col < 8; col++) {
            int color = ((r + col) % 2 == 0) ? 0xFFD5C7A6 : 0xFF56715E;
            fill(c, left + col * size, top + r * size, left + (col + 1) * size, top + (r + 1) * size, color);
            if (!board[r][col].isEmpty()) text(c, board[r][col], left + col * size + size / 2, top + r * size + 43, 42,
                    boardWhite[r][col] ? Color.WHITE : 0xFF1E2228, true, Paint.Align.CENTER);
            if (r == selectedChessR && col == selectedChessC) stroke(c, left + col * size, top + r * size, left + (col + 1) * size, top + (r + 1) * size, 4, 0xFFFFD54B);
        }
        drawImage(c, "glow_orb", 585 + pacX * 56, 260 + pacY * 56, 50, 50);
        drawImage(c, "chess_reference.webp", 1045, 310, 45, 90);
        text(c, "Коснись белой фигуры, затем клетки назначения. Ход откроет клетку Сапёра.", 810, 745, 18, 0xFFE3E9EA, false, Paint.Align.CENTER);
        button(c, 1020, 685, 1070, 735, "СИГНАЛ", 0xFFB84C36);
    }

    private void drawMinesPanel(Canvas c) {
        round(c,520,195,1080,780,10,0xFFE0E0E0,0xFF777777,4);text(c,"САПЁР",800,223,25,0xFF202020,true,Paint.Align.CENTER);
        round(c,570,235,1038,292,5,0xFFBEBEBE,0xFF707070,3);round(c,590,246,700,281,3,0xFF242424,0xFF8A8A8A,2);
        text(c,String.format(Locale.US,"%03d",Math.max(0,MINE_TOTAL-mineFlagCount)),645,272,27,0xFFFF3333,true,Paint.Align.CENTER);
        fillOval(c,781,242,819,280,0xFFFFD84D);fillOval(c,790,252,796,258,0xFF222222);fillOval(c,804,252,810,258,0xFF222222);line(c,791,266,809,266,0xFF222222,2);
        round(c,907,246,1018,281,3,0xFF242424,0xFF8A8A8A,2);text(c,String.format(Locale.US,"%03d",Math.min(999,(int)minesElapsed)),963,272,27,0xFFFF3333,true,Paint.Align.CENTER);
        if(minesLost)text(c,"ПОЛЕ ПРОИГРАНО — нажми смайлик, чтобы начать заново",800,325,17,0xFF9C2525,true,Paint.Align.CENTER);
        else if(minesWon)text(c,"ПОБЕДА! ВСЕ БЕЗОПАСНЫЕ КЛЕТКИ ОТКРЫТЫ",800,325,17,0xFF24713D,true,Paint.Align.CENTER);
        else text(c,"Короткое касание — открыть • удержание — флажок",800,325,17,0xFF202020,false,Paint.Align.CENTER);
        for(int r=0;r<MINE_SIDE;r++)for(int col=0;col<MINE_SIDE;col++){
            float x=MINES_LEFT+col*MINES_CELL,y=MINES_TOP+r*MINES_CELL;
            if(mineOpen[r][col]){
                fill(c,x,y,x+53,y+53,0xFFBEBEBE);stroke(c,x,y,x+53,y+53,1,0xFF8D8D8D);
                if(mineGrid[r][col]){fillOval(c,x+15,y+14,x+39,y+38,mineHitRow==r&&mineHitCol==col?0xFFFF3333:0xFF333333);line(c,x+10,y+10,x+44,y+44,0xFF262626,3);line(c,x+44,y+10,x+10,y+44,0xFF262626,3);}
                else{int n=adjacentMines(r,col);if(n>0){int[] colors={0,0xFF1454D1,0xFF23833D,0xFFD52B24,0xFF171B78,0xFF7C2020,0xFF168A91,0xFF222222,0xFF777777};text(c,String.valueOf(n),x+26,y+39,31,colors[n],true,Paint.Align.CENTER);}}
            }else{
                round(c,x,y,x+53,y+53,0,0xFFC7C7C7,0xFFFFFFFF,2);stroke(c,x+3,y+3,x+50,y+50,2,0xFF777777);
                if(mineFlagged[r][col]){line(c,x+25,y+12,x+25,y+42,0xFF333333,3);fill(c,x+26,y+12,x+42,y+25,0xFFD62D27);fill(c,x+15,y+42,x+36,y+45,0xFF444444);}
            }
        }
        text(c,"Открыто: "+minesSolved+"/54   •   Ход шахмат открывает клетку с теми же координатами.",800,765,16,0xFF202020,false,Paint.Align.CENTER);
    }
    private int adjacentMines(int r,int col){int n=0;for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){int rr=r+y,cc=col+x;if((x!=0||y!=0)&&rr>=0&&rr<MINE_SIDE&&cc>=0&&cc<MINE_SIDE&&mineGrid[rr][cc])n++;}return n;}

    private void drawEnd(Canvas c) {
        drawBackground(c); fill(c, 0, 0, W, H, 0xDD060A0E);
        String title = screen == 3 ? "ПОБЕДА! МЕМНЫЙ ХАОС ПОБЕЖДЁН" : "ИГРА ОКОНЧЕНА";
        text(c, title, 800, 250, 54, screen == 3 ? 0xFFFFD65B : 0xFFFF6B6B, true, Paint.Align.CENTER);
        text(c, "Тени: " + zombiesDefeated + "/18     Шахматных ходов: " + chessMoves + "     Сапёр: " + minesSolved + "/54", 800, 350, 28, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "Монеты " + coins + "  •  Звёзды " + stars + "  •  Время " + (int)totalTime + " сек.", 800, 415, 28, 0xFFFFD98A, true, Paint.Align.CENTER);
        button(c, 590, 520, 1010, 620, "ЕЩЁ РАЗ", 0xFF2E9957);
        button(c, 590, 650, 1010, 740, "В МЕНЮ", 0xFF3C596B);
    }

    private void drawHeartRow(Canvas c,float x,float y){for(int i=0;i<maxHp;i++){int color=i<hp?0xFFE75C63:0xFF4A4247;fillOval(c,x+i*27,y-15,x+i*27+22,y+7,color);fillOval(c,x+i*27+8,y-15,x+i*27+30,y+7,color);line(c,x+i*27+2,y-2,x+i*27+14,y+13,color,5);line(c,x+i*27+27,y-2,x+i*27+14,y+13,color,5);}}
    private void drawHunger(Canvas c,float x,float y){text(c,"ЗАПАС СИЛ",x,y-2,15,0xFFE8E8E8,true,Paint.Align.LEFT);for(int i=0;i<10;i++)round(c,x+i*20,y+8,x+i*20+15,y+25,4,i<hunger/2?0xFF83C68B:0xFF514A41,0xFF2B2520,1);}

    private void drawBar(Canvas c, float x, float y, float w, float h, float value, int color, String label) {
        round(c, x, y, x + w, y + h, h / 2, 0xFF282E34, 0xFFB0BEC5, 1);
        round(c, x + 2, y + 2, x + 2 + (w - 4) * clamp(value, 0, 1), y + h - 2, h / 2, color, color, 0);
        if (!label.isEmpty()) text(c, label, x + w / 2, y - 4, 13, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void drawImage(Canvas c,String name,float x,float y,float w,float h){String key=name.toLowerCase(Locale.ROOT);if(key.contains("hero"))drawHeroBot(c,x,y,w,h);else if(key.contains("sprout")||key.contains("plant"))drawSprout(c,x,y,w,h,key.hashCode());else if(key.contains("shade")||key.contains("zombie"))drawShade(c,x,y,w,h);else if(key.contains("crate")||key.contains("lucky"))drawMysteryCrate(c,x,y,w,h);else if(key.contains("snack")||key.contains("flesh"))drawSnack(c,x,y,w,h);else if(key.contains("boss")||key.contains("king"))drawCrystalBoss(c,x,y,w,h);else if(key.contains("orb")||key.contains("pacman"))drawGlowOrb(c,x,y,w,h);else drawPulseIcon(c,x,y,w,h);}
    private void drawHeroBot(Canvas c,float x,float y,float w,float h){float cx=x+w*.5f;fillOval(c,x+w*.17f,y+h*.08f,x+w*.83f,y+h*.95f,0x6643B9B0);round(c,x+w*.22f,y+h*.22f,x+w*.78f,y+h*.56f,22,0xFF658B91,0xFFB7E4D9,4);fillOval(c,x+w*.34f,y+h*.34f,x+w*.44f,y+h*.43f,0xFFB8F3DE);fillOval(c,x+w*.56f,y+h*.34f,x+w*.66f,y+h*.43f,0xFFB8F3DE);round(c,x+w*.28f,y+h*.56f,x+w*.72f,y+h*.86f,24,0xFF456C7C,0xFFB7E4D9,4);line(c,cx,y+h*.57f,cx,y+h*.79f,0xFFB7E4D9,4);fillOval(c,x+w*.08f,y+h*.57f,x+w*.28f,y+h*.76f,0xFF547D83);fillOval(c,x+w*.72f,y+h*.57f,x+w*.92f,y+h*.76f,0xFF547D83);}
    private void drawSprout(Canvas c,float x,float y,float w,float h,int seed){int[] colors={0xFF79C85C,0xFFB3D85A,0xFF77BDE0,0xFFDC9D56,0xFFB189D8};int color=colors[Math.abs(seed)%colors.length];float cx=x+w*.5f;line(c,cx,y+h*.55f,cx,y+h*.93f,0xFF4F9B50,Math.max(3,w*.055f));fillOval(c,x+w*.08f,y+h*.63f,x+w*.49f,y+h*.88f,0xFF4C9C55);fillOval(c,x+w*.51f,y+h*.63f,x+w*.92f,y+h*.88f,0xFF61AE61);fillOval(c,x+w*.23f,y+h*.08f,x+w*.77f,y+h*.66f,color);fillOval(c,x+w*.36f,y+h*.25f,x+w*.46f,y+h*.36f,0xFF17362C);fillOval(c,x+w*.54f,y+h*.25f,x+w*.64f,y+h*.36f,0xFF17362C);fillOval(c,x+w*.42f,y+h*.43f,x+w*.58f,y+h*.49f,0xFF315D43);}
    private void drawShade(Canvas c,float x,float y,float w,float h){fillOval(c,x+w*.18f,y+h*.05f,x+w*.82f,y+h*.94f,0x66323D4D);fillOval(c,x+w*.28f,y+h*.08f,x+w*.72f,y+h*.48f,0xFF7B8B8A);round(c,x+w*.23f,y+h*.43f,x+w*.77f,y+h*.95f,18,0xFF44535E,0xFF93A9A7,3);fillOval(c,x+w*.38f,y+h*.25f,x+w*.45f,y+h*.33f,0xFFE8F4C8);fillOval(c,x+w*.55f,y+h*.25f,x+w*.62f,y+h*.33f,0xFFE8F4C8);}
    private void drawMysteryCrate(Canvas c,float x,float y,float w,float h){round(c,x+w*.08f,y+h*.08f,x+w*.92f,y+h*.92f,12,0xFFE0B54E,0xFF654A25,5);round(c,x+w*.18f,y+h*.18f,x+w*.82f,y+h*.82f,8,0xFFF4D36A,0xFF9A722F,3);text(c,"?",x+w*.5f,y+h*.69f,Math.min(w,h)*.54f,0xFF5C4928,true,Paint.Align.CENTER);}
    private void drawSnack(Canvas c,float x,float y,float w,float h){round(c,x+w*.08f,y+h*.25f,x+w*.92f,y+h*.75f,10,0xFF9D764E,0xFF563C2D,3);line(c,x+w*.2f,y+h*.4f,x+w*.8f,y+h*.4f,0xFFD6B37B,3);line(c,x+w*.2f,y+h*.58f,x+w*.8f,y+h*.58f,0xFFD6B37B,3);}
    private void drawCrystalBoss(Canvas c,float x,float y,float w,float h){float cx=x+w*.5f;round(c,x+w*.18f,y+h*.24f,x+w*.82f,y+h*.96f,20,0xFF7667A2,0xFFD8C9FF,4);fill(c,x+w*.22f,y+h*.12f,cx,y+h*.32f,0xFF99D7E3);fill(c,cx,y+h*.12f,x+w*.78f,y+h*.32f,0xFFB9E5E8);fillOval(c,x+w*.31f,y+h*.42f,x+w*.44f,y+h*.53f,0xFFFFE79C);fillOval(c,x+w*.56f,y+h*.42f,x+w*.69f,y+h*.53f,0xFFFFE79C);}
    private void drawGlowOrb(Canvas c,float x,float y,float w,float h){fillOval(c,x+w*.05f,y+h*.05f,x+w*.95f,y+h*.95f,0x5538D7D1);fillOval(c,x+w*.2f,y+h*.2f,x+w*.8f,y+h*.8f,0xFF8FE5C9);fillOval(c,x+w*.35f,y+h*.33f,x+w*.47f,y+h*.45f,Color.WHITE);}
    private void drawPulseIcon(Canvas c,float x,float y,float w,float h){fillOval(c,x+w*.08f,y+h*.08f,x+w*.92f,y+h*.92f,0xFF347F88);line(c,x+w*.2f,y+h*.5f,x+w*.38f,y+h*.5f,Color.WHITE,3);line(c,x+w*.38f,y+h*.5f,x+w*.5f,y+h*.25f,Color.WHITE,3);line(c,x+w*.5f,y+h*.25f,x+w*.62f,y+h*.75f,Color.WHITE,3);line(c,x+w*.62f,y+h*.75f,x+w*.78f,y+h*.5f,Color.WHITE,3);}
    private void text(Canvas c, String s, float x, float y, float size, int color, boolean bold, Paint.Align align) {
        p.setColor(color); p.setTextSize(size); p.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL)); p.setTextAlign(align); p.setStyle(Paint.Style.FILL); p.setShadowLayer(bold ? 2 : 0, 1, 2, Color.BLACK); c.drawText(s, x, y, p); p.clearShadowLayer();
    }
    private void fill(Canvas c, float l, float t, float r, float b, int color) { p.setColor(color); p.setStyle(Paint.Style.FILL); c.drawRect(l,t,r,b,p); }
    private void fillOval(Canvas c, float l,float t,float r,float b,int color) { p.setColor(color); p.setStyle(Paint.Style.FILL); c.drawOval(l,t,r,b,p); }
    private void line(Canvas c,float x1,float y1,float x2,float y2,int color,float width) { p.setColor(color); p.setStrokeWidth(width); p.setStyle(Paint.Style.STROKE); c.drawLine(x1,y1,x2,y2,p); p.setStyle(Paint.Style.FILL); }
    private void round(Canvas c,float l,float t,float r,float b,float radius,int color,int border,float sw) { p.setColor(color); p.setStyle(Paint.Style.FILL); c.drawRoundRect(l,t,r,b,radius,radius,p); if(sw>0){p.setColor(border);p.setStrokeWidth(sw);p.setStyle(Paint.Style.STROKE);c.drawRoundRect(l,t,r,b,radius,radius,p);p.setStyle(Paint.Style.FILL);} }
    private void stroke(Canvas c,float l,float t,float r,float b,float sw,int color) { p.setColor(color); p.setStrokeWidth(sw); p.setStyle(Paint.Style.STROKE); c.drawRect(l,t,r,b,p); p.setStyle(Paint.Style.FILL); }
    private void button(Canvas c,float l,float t,float r,float b,String label,int color) { round(c,l,t,r,b,14,color,0xCCFFFFFF,2); text(c,label,(l+r)/2,(t+b)/2+9,23,Color.WHITE,true,Paint.Align.CENTER); }
    private float laneY(int lane) { return 245 + lane * 108; }
    private int nearestLane(float y) { return Math.max(0, Math.min(4, Math.round((y - 245) / 108))); }
    private float clamp(float x,float lo,float hi) { return Math.max(lo,Math.min(hi,x)); }
    private void finish(boolean won) { screen = won ? 3 : 2; leftHeld = rightHeld = false; leftDx = leftDy = rightDx = rightDy = 0; }

    private void playTone(boolean scary) {
        try { android.media.ToneGenerator tone = new android.media.ToneGenerator(android.media.AudioManager.STREAM_ALARM, 75);
            tone.startTone(scary ? android.media.ToneGenerator.TONE_SUP_ERROR : android.media.ToneGenerator.TONE_PROP_BEEP, scary ? 850 : 450);
            postDelayed(tone::release, 1000);
        } catch (Exception ignored) { }
    }

    private void playerAttack(){if(screen!=1)return;int lane=Math.abs(rightDy)>.12f?aimLane:nearestLane(playerY),affected=0;for(Enemy e:enemies)if(e.lane==lane&&Math.abs(e.x-playerX)<560){e.slowTimer=3.4f;e.x=Math.min(1600,e.x+54);affected++;}if(eventKind!=0&&eventX<1320){eventKind=0;stars=Math.max(0,stars-1);}if(parachuteActive&&dropX<1360)dropX=Math.min(1550,dropX+120);if(kingActive&&kingX<1250){kingActive=false;kingDefeated=true;coins+=80;stars=Math.min(7,stars+1);toast="Хранитель услышал сигнал и покинул арену: +80 монет.";}else toast="Сигнал подан: "+affected+" теней замедлено, прямого контакта нет.";toastTime=2.3f;}

    private void useSuper(){if(superCharge<100){toast="Импульс ещё заряжается.";toastTime=2;return;}superCharge=0;superFlash=1.2f;for(Enemy e:enemies){e.slowTimer=6f;e.x=Math.min(1600,e.x+110);}if(eventKind!=0){eventKind=0;stars=Math.max(0,stars-1);}if(parachuteActive){parachuteActive=false;coins+=20;}if(kingActive){kingActive=false;kingDefeated=true;coins+=50;stars=Math.min(7,stars+1);}toast="ЗАЩИТНЫЙ ИМПУЛЬС! Все тени временно остановлены.";toastTime=3;}

    private void openShop() { shopOpen = !shopOpen; selectedPlant = -1; }

    private void drawShop(Canvas c) {
        round(c, 430, 210, 1170, 690, 22, 0xF018242C, 0xFFFFD16C, 4);
        text(c, "МАГАЗИН • КОНТЕЙНЕРЫ-СЮРПРИЗЫ", 800, 260, 30, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "Купи блок — получи случайное растение. Чем дороже блок, тем выше шанс редкого!", 800, 300, 18, 0xFFD8E1E5, false, Paint.Align.CENTER);
        drawLuckyOffer(c, 490, 355, 210, 255, "Обычный", "50", 0xFF4C8D42);
        drawLuckyOffer(c, 695, 355, 210, 255, "Редкий", "100", 0xFF3475B4);
        drawLuckyOffer(c, 900, 355, 210, 255, "Легендарный", "180", 0xFF9655C4);
        button(c, 650, 625, 950, 675, "ЗАКРЫТЬ", 0xFF59636A);
    }

    private void drawLuckyOffer(Canvas c, float x, float y, float w, float h, String title, String cost, int color) {
        round(c, x, y, x + w, y + h, 16, 0xFF26333C, color, 3);
        drawImage(c, "lucky_block.webp", x + 65, y + 18, 80, 80);
        text(c, title, x + w / 2, y + 133, 22, Color.WHITE, true, Paint.Align.CENTER);
        text(c, cost + " монет", x + w / 2, y + 174, 19, 0xFFFFD77A, true, Paint.Align.CENTER);
        text(c, "КУПИТЬ", x + w / 2, y + 218, 17, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void buyLuckyBlock(int tier) {
        int cost = tier == 0 ? 50 : tier == 1 ? 100 : 180;
        if (coins < cost) { toast = "Не хватает монет на Lucky Block."; toastTime=2; return; }
        coins -= cost;
        int[] common = {0,1,2,3,6,7,8,12,14};
        int[] rare = {4,5,9,10,11,13,15};
        int type;
        if (tier == 0) type = common[rng.nextInt(common.length)];
        else if (tier == 1 && rng.nextFloat() < .58f) type = rare[rng.nextInt(rare.length)];
        else if (tier == 1) type = common[rng.nextInt(common.length)];
        else type = rare[rng.nextInt(rare.length)];
        selectedPlant = type; shopOpen = false;
        toast = "В блоке: " + plantNames[selectedPlant] + "! Коснись дорожки, чтобы посадить."; toastTime=3;
    }

    private void placePlant(float x, float y) {
        int lane = nearestLane(y);
        float plantX = clamp(470 + (x - 470) / 180 * 180, 465, 1040);
        if (plants.size() > 25) { toast = "Слишком много растений на поле."; toastTime = 2; return; }
        plants.add(new Plant(plantX, lane, selectedPlant));
        toast = plantNames[selectedPlant] + " посажен на дорожке " + (lane + 1) + "."; toastTime = 2;
        selectedPlant = -1;
    }

    private void chessTap(float x, float y) {
        float left=585, top=260, size=56;
        int col=(int)((x-left)/size), row=(int)((y-top)/size);
        if(row<0||row>=8||col<0||col>=8) return;
        if(selectedChessR<0) {
            if(!board[row][col].isEmpty() && boardWhite[row][col]) { selectedChessR=row; selectedChessC=col; }
            else { toast="Выбери свою белую фигуру."; toastTime=1.5f; }
            return;
        }
        if(row==selectedChessR && col==selectedChessC) { selectedChessR=selectedChessC=-1; return; }
        if(!board[row][col].isEmpty() && boardWhite[row][col]) { selectedChessR=row; selectedChessC=col; return; }
        if(!legalChessMove(selectedChessR,selectedChessC,row,col)) { toast="Так фигура не ходит. Выбери другую клетку."; toastTime=2; return; }
        String moved=board[selectedChessR][selectedChessC];board[row][col]=moved;boardWhite[row][col]=true;
        board[selectedChessR][selectedChessC]="";chessMoves++;selectedChessR=selectedChessC=-1;
        chessMineStep(row,col);blackAutoMove();
        if(!minesLost){toast="Ход выполнен: открыта клетка Сапёра с теми же координатами.";toastTime=2;}
    }
    private void chessMineStep(int chessRow,int chessCol){
        if(minesLost||minesWon)return;int start=chessRow*MINE_SIDE+chessCol,chosen=-1;
        for(int offset=0;offset<MINE_SIDE*MINE_SIDE;offset++){int index=(start+offset)%(MINE_SIDE*MINE_SIDE),r=index/MINE_SIDE,c=index%MINE_SIDE;if(!mineOpen[r][c]&&!mineFlagged[r][c]){chosen=index;break;}}
        if(chosen<0)return;int r=chosen/MINE_SIDE,c=chosen%MINE_SIDE;
        if(revealMineCell(r,c)){board[chessRow][chessCol]="";boardWhite[chessRow][chessCol]=true;toast="БУМ! Мина взорвалась — шахматная фигура на этом ходу уничтожена.";toastTime=3.2f;}
    }

    private boolean legalChessMove(int r0,int c0,int r1,int c1) {
        String piece=board[r0][c0]; if(piece.isEmpty()) return false;
        int dr=r1-r0, dc=c1-c0, ar=Math.abs(dr), ac=Math.abs(dc);
        if(!board[r1][c1].isEmpty() && boardWhite[r1][c1]) return false;
        if(piece.equals("♙")) return (dc==0 && dr==-1 && board[r1][c1].isEmpty()) ||
                (dc==0 && r0==6 && dr==-2 && board[r1][c1].isEmpty() && board[5][c1].isEmpty()) ||
                (ac==1 && dr==-1 && !board[r1][c1].isEmpty());
        if(piece.equals("♘")) return (ar==2 && ac==1) || (ar==1 && ac==2);
        if(piece.equals("♖")) return (dr==0 || dc==0) && pathClear(r0,c0,r1,c1);
        if(piece.equals("♗")) return ar==ac && pathClear(r0,c0,r1,c1);
        if(piece.equals("♕")) return (dr==0 || dc==0 || ar==ac) && pathClear(r0,c0,r1,c1);
        if(piece.equals("♔")) return ar<=1 && ac<=1;
        return false;
    }

    private boolean pathClear(int r0,int c0,int r1,int c1) {
        int sr=Integer.compare(r1,r0), sc=Integer.compare(c1,c0);
        int r=r0+sr, c=c0+sc;
        while(r!=r1 || c!=c1) {
            if(r<0||r>=8||c<0||c>=8||!board[r][c].isEmpty()) return false;
            r+=sr; c+=sc;
        }
        return true;
    }

    private void blackAutoMove() {
        for(int tries=0; tries<120; tries++) {
            int r=rng.nextInt(8), c=rng.nextInt(8), rr=rng.nextInt(8), cc=rng.nextInt(8);
            if(board[r][c].isEmpty() || boardWhite[r][c] || (r==rr && c==cc)) continue;
            String piece=board[r][c]; int dr=rr-r, dc=cc-c, ar=Math.abs(dr), ac=Math.abs(dc);
            boolean legal=false;
            if(piece.equals("♟")) legal=(dc==0 && dr==1 && board[rr][cc].isEmpty()) ||
                    (dc==0 && r==1 && dr==2 && board[rr][cc].isEmpty() && board[2][cc].isEmpty()) ||
                    (ac==1 && dr==1 && !board[rr][cc].isEmpty() && boardWhite[rr][cc]);
            else if(piece.equals("♞")) legal=(ar==2&&ac==1)||(ar==1&&ac==2);
            else if(piece.equals("♜")) legal=(dr==0||dc==0)&&pathClear(r,c,rr,cc);
            else if(piece.equals("♝")) legal=ar==ac&&pathClear(r,c,rr,cc);
            else if(piece.equals("♛")) legal=(dr==0||dc==0||ar==ac)&&pathClear(r,c,rr,cc);
            else if(piece.equals("♚")) legal=ar<=1&&ac<=1;
            if(legal && (board[rr][cc].isEmpty() || boardWhite[rr][cc])) {
                board[rr][cc]=piece; boardWhite[rr][cc]=false; board[r][c]=""; return;
            }
        }
    }

    private void minesTap(float x,float y,boolean flagAction){
        int col=(int)((x-MINES_LEFT)/MINES_CELL),row=(int)((y-MINES_TOP)/MINES_CELL);
        if(row<0||row>=MINE_SIDE||col<0||col>=MINE_SIDE||minesLost||minesWon||mineOpen[row][col])return;
        if(flagAction){mineFlagged[row][col]=!mineFlagged[row][col];mineFlagCount+=mineFlagged[row][col]?1:-1;toast=mineFlagged[row][col]?"Флажок установлен.":"Флажок снят.";toastTime=1.4f;return;}
        boolean exploded=revealMineCell(row,col);toast=exploded?"МИНА! Поле проиграно — все мины показаны. Нажми смайлик для новой игры.":"Клетка открыта.";toastTime=exploded?3.4f:1.4f;
    }
    private boolean revealMineCell(int row,int col){
        if(row<0||row>=MINE_SIDE||col<0||col>=MINE_SIDE||mineOpen[row][col]||mineFlagged[row][col]||minesLost||minesWon)return false;
        if(!minesStarted){minesStarted=true;if(mineGrid[row][col]){outer:for(int r=0;r<MINE_SIDE;r++)for(int c=0;c<MINE_SIDE;c++)if(!mineGrid[r][c]&&(r!=row||c!=col)){mineGrid[r][c]=true;mineGrid[row][col]=false;break outer;}}}
        java.util.ArrayDeque<Integer> queue=new java.util.ArrayDeque<>();queue.add(row*MINE_SIDE+col);boolean exploded=false;
        while(!queue.isEmpty()){
            int idx=queue.removeFirst(),r=idx/MINE_SIDE,c=idx%MINE_SIDE;if(mineOpen[r][c]||mineFlagged[r][c])continue;
            if(mineGrid[r][c]){minesLost=true;mineHitRow=r;mineHitCol=c;exploded=true;for(int mr=0;mr<MINE_SIDE;mr++)for(int mc=0;mc<MINE_SIDE;mc++)if(mineGrid[mr][mc])mineOpen[mr][mc]=true;break;}
            else{mineOpen[r][c]=true;minesSolved++;coins+=2;if(adjacentMines(r,c)==0)for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int nr=r+dy,nc=c+dx;if(nr>=0&&nr<MINE_SIDE&&nc>=0&&nc<MINE_SIDE&&!mineOpen[nr][nc]&&!mineFlagged[nr][nc]&&!mineGrid[nr][nc])queue.add(nr*MINE_SIDE+nc);}}
        }
        if(!exploded&&minesSolved>=MINE_SIDE*MINE_SIDE-MINE_TOTAL){minesWon=true;for(int r=0;r<MINE_SIDE;r++)for(int c=0;c<MINE_SIDE;c++)if(mineGrid[r][c])mineFlagged[r][c]=true;mineFlagCount=MINE_TOTAL;toast="Сапёр пройден! Все безопасные клетки открыты.";toastTime=3f;}
        return exploded;
    }

    private void collectDrops() {
        if(drops.isEmpty()) { toast="Пока нет пайка. Продолжай исследование!"; toastTime=2; return; }
        drops.remove(0); hunger = Math.min(maxHunger, hunger + 5); hp = Math.min(maxHp, hp + 1); armor = Math.min(5, armor + 1);
        toast="Паёк: запас сил +5, сердце +1, защита +1."; toastTime=2.8f;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() * W / Math.max(1,getWidth());
        float y = event.getY() * H / Math.max(1,getHeight());
        int action = event.getActionMasked();
        if (screen == 0 && action == MotionEvent.ACTION_UP) {
            if (hit(x,y,650,505,950,585)) startGame(false);
            else if (hit(x,y,650,610,950,690) && hostActions != null) hostActions.showMultiplayerDialog();
            return true;
        }
        if ((screen == 2 || screen == 3) && action == MotionEvent.ACTION_UP) {
            if (hit(x,y,590,520,1010,620)) startGame(multiplayer);
            else if (hit(x,y,590,650,1010,740)) screen=0;
            return true;
        }
        if (screen != 1) return true;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (x < 270 && y > 550 && y < 780) { leftHeld=true; leftDx=clamp((x-150)/95f,-1,1); leftDy=clamp((y-655)/95f,-1,1); return true; }
            if (x > 1300 && y > 550 && y < 780) { rightHeld=true; rightDx=clamp((x-1415)/95f,-1,1); rightDy=clamp((y-655)/95f,-1,1); aimLane=nearestLane(playerY + rightDy*220); return true; }
            if (action == MotionEvent.ACTION_DOWN) { lastTouchX=x; scrollingMap = y>185 && y<790 && x>500; }
            else if (action == MotionEvent.ACTION_MOVE && scrollingMap && lastTouchX>=0) { mapOffset += lastTouchX-x; lastTouchX=x; return true; }
        }
        if (action == MotionEvent.ACTION_UP) {
            scrollingMap=false; lastTouchX=-1;
            if (x < 270 && y > 550 && y < 790) { leftHeld=false; leftDx=leftDy=0; return true; }
            if (x > 1300 && y > 550 && y < 790) { rightHeld=false; return true; }
            if (hit(x,y,20,810,170,870)) { tab=0; return true; }
            if (hit(x,y,185,810,335,870)) { tab=1; return true; }
            if (hit(x,y,350,810,500,870)) { tab=2; return true; }
            if (hit(x,y,940,24,1080,82)) { if(alarmActive) { alarmActive=false; toast="Будильник выключен."; toastTime=2; } return true; }
            if (hit(x,y,1090,24,1270,82) && windPrompt) { windPrompt=false; minuteTick=60; toast="Таймер заведен ещё на минуту."; toastTime=2; return true; }
            if (hit(x,y,1300,24,1450,82)) { openShop(); return true; }
            if (hit(x,y,1460,24,1580,82)) { screen=0; return true; }
            if (shopOpen) {
                if (hit(x,y,490,355,700,610)) { buyLuckyBlock(0); return true; }
                if (hit(x,y,695,355,905,610)) { buyLuckyBlock(1); return true; }
                if (hit(x,y,900,355,1110,610)) { buyLuckyBlock(2); return true; }
                if (hit(x,y,650,625,950,675)) { shopOpen=false; return true; }
                return true;
            }
            if (hit(x,y,1040,470,1210,550) || hit(x,y,1225,470,1415,550)) { playerAttack(); return true; }
            if (hit(x,y,1450,470,1580,550)) { useSuper(); return true; }
            if (hit(x,y,270,725,430,790)) { collectDrops(); return true; }
            if (tab==1 && hit(x,y,585 + pacX*56,260 + pacY*56,635 + pacX*56,310 + pacY*56)) { pacTick=-1.4f; toast="Световой шар остановлен сигналом."; toastTime=2; return true; }
            if (tab==1 && hit(x,y,1020,685,1070,735)) { pacTick=-1.4f; toast="Пакман оглушён на пару секунд."; toastTime=2; return true; }
            if (tab==1 && hit(x,y,585,260,1033,708)) { chessTap(x,y); return true; }
            if (tab==2 && hit(x,y,781,242,819,280)) { initMines(); toast="Новое поле Сапёра."; toastTime=2; return true; }
            if (tab==2 && hit(x,y,MINES_LEFT,MINES_TOP,MINES_LEFT+MINE_SIDE*MINES_CELL,MINES_TOP+MINE_SIDE*MINES_CELL)) {
                boolean longPress=event.getEventTime()-event.getDownTime()>=450;
                minesTap(x,y,longPress);return true;
            }
            Iterator<LuckyDrop> lit = luckyDrops.iterator();
            while (lit.hasNext()) { LuckyDrop ld = lit.next(); if (hit(x,y,ld.x,ld.y,ld.x+58,ld.y+58)) { lit.remove(); int reward=15+rng.nextInt(31); coins+=reward; if(rng.nextFloat()<.18f){armor=Math.min(5,armor+1); toast="Контейнер: броня +1!";} else if(rng.nextFloat()<.24f){selectedPlant=rng.nextInt(plantFiles.length); toast="Контейнер: " + plantNames[selectedPlant] + "! Коснись дорожки.";} else toast="Бонус-блок: +"+reward+" монет!"; toastTime=3; return true; } }
            if (selectedPlant>=0 && y>220 && y<780) { placePlant(x,y); return true; }
            if (y>185 && y<790 && x>500 && x<1200) { mapOffset += 80; return true; }
        }
        return true;
    }
    private boolean hit(float x,float y,float l,float t,float r,float b){return x>=l&&x<=r&&y>=t&&y<=b;}

    private static class Enemy { float x,speed,hp,maxHp,slowTimer; int lane; String file; Enemy(float x,int lane,String f,float s,int h){this.x=x;this.lane=lane;file=f;speed=s;hp=maxHp=h;} }
    private static class Bullet { float x,speed; int lane,damage; boolean slow; Bullet(float x,int lane,float speed,int damage,boolean slow){this.x=x;this.lane=lane;this.speed=speed;this.damage=damage;this.slow=slow;} }
    private static class Plant { float x,cooldown,hp=9; int lane,type; Plant(float x,int lane,int type){this.x=x;this.lane=lane;this.type=type;cooldown=0.8f;} }
    private static class Drop { float x,y,life; String kind; Drop(float x,float y,String k,float life){this.x=x;this.y=y;kind=k;this.life=life;} }
    private static class LuckyDrop { float x,y,life=20; LuckyDrop(float x,float y){this.x=x;this.y=y;} }
}
