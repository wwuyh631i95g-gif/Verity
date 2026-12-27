package com.verity.memefusion;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Random;

/** A self-contained, portrait-device-friendly landscape arcade mash-up. */
public class GameView extends View {
    public interface HostActions {
        void showMultiplayerDialog();
        void requestTextureImport();
    }

    private static final float W = 1600f, H = 900f;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final HashMap<String, Bitmap> images = new HashMap<>();
    private final Random rng = new Random();
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Bullet> bullets = new ArrayList<>();
    private final ArrayList<Plant> plants = new ArrayList<>();
    private final ArrayList<Drop> drops = new ArrayList<>();
    private final boolean[][] mineGrid = new boolean[5][5];
    private final boolean[][] mineOpen = new boolean[5][5];
    private final String[] plantNames = {"Горохострел", "Подсолнух", "Орех", "Снежный горох", "Вишня", "Мина", "Кактус", "Двойной горох", "Гриб", "Тыква", "Халапеньо", "Жующий", "Бловер", "Звёздный", "Малый гриб", "Тёмный гриб"};
    private final String[] plantFiles = {"plant_peashooter.webp", "plant_sunflower.webp", "plant_wallnut.webp", "plant_snowpea.webp", "plant_cherry.webp", "plant_mine.webp", "plant_cactus.webp", "plant_twinpea.webp", "plant_mushroom.webp", "plant_pumpkin.webp", "plant_jalapeno.webp", "plant_chomper.webp", "plant_blover.webp", "plant_star.webp", "plant_small_mushroom.webp", "plant_purple_mushroom.webp"};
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
    private int weaponMode = 0; // 0 pea-energy blaster, 1 crowbar melee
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

    /** Imports the user's sprite pack through Android's document picker without storage permissions. */
    public void importTexturePack(java.io.InputStream input) {
        int loaded = 0;
        try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(input)) {
            java.util.zip.ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String path = entry.getName();
                int slash = path.lastIndexOf('/');
                String name = slash >= 0 ? path.substring(slash + 1) : path;
                String lower = name.toLowerCase(java.util.Locale.ROOT);
                if (!(lower.endsWith(".webp") || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg"))) {
                    continue;
                }
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                int count;
                while ((count = zip.read(buffer)) != -1) bytes.write(buffer, 0, count);
                byte[] data = bytes.toByteArray();
                Bitmap decoded = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (decoded != null) {
                    images.put(name, decoded);
                    loaded++;
                }
            }
            toast = loaded > 0 ? "Загружено текстур: " + loaded + ". Перезапусти раунд для полного обновления." :
                    "В архиве не найдены подходящие изображения.";
        } catch (Exception e) {
            toast = "Не удалось импортировать текстуры. Выбери ZIP-пакет Verity.";
        }
        toastTime = 6f;
        invalidate();
    }

    public GameView(Context context, HostActions actions) {
        super(context);
        this.hostActions = actions;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        loadImages();
        initChess();
        initMines();
    }

    private void loadImages() {
        String[] files = {"backrooms_bg.webp", "golden_freddy.webp", "ronaldo.webp", "knight.webp", "crowbar.webp",
                "hud_fist.webp", "hud_level.webp", "hud_redbar.webp", "hud_money.webp", "hud_stars.webp",
                "minecraft_hud_sheet.webp", "mc_hearts.webp", "mc_hunger.webp", "lucky_block.webp", "chess_reference.webp", "mines_reference.webp",
                "pacman_pixel.webp", "rotten_flesh.webp", "royal_king.webp", "super_button.webp",
                "zombie_cone.webp", "zombie_newspaper.webp", "zombie_bucket.webp", "zombie_football.webp", "zombie_giant.webp", "zombie_flag.webp",
                "plant_peashooter.webp", "plant_sunflower.webp", "plant_wallnut.webp", "plant_snowpea.webp", "plant_cherry.webp", "plant_mine.webp", "plant_blover.webp", "plant_cactus.webp", "plant_chomper.webp", "plant_jalapeno.webp", "plant_mushroom.webp", "plant_pumpkin.webp", "plant_purple_mushroom.webp", "plant_small_mushroom.webp", "plant_star.webp", "plant_twinpea.webp", "zombies_group.webp"};
        for (String file : files) {
            try (InputStream is = getContext().getAssets().open(file)) {
                images.put(file, BitmapFactory.decodeStream(is));
            } catch (Exception ignored) { }
        }
    }

    private Bitmap bmp(String name) { return images.get(name); }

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
        for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) { mineGrid[r][c] = false; mineOpen[r][c] = false; }
        int placed = 0;
        while (placed < 5) { int r = rng.nextInt(5), c = rng.nextInt(5); if (!mineGrid[r][c]) { mineGrid[r][c] = true; placed++; } }
    }

    private void startGame(boolean multi) {
        screen = 1; tab = 0; multiplayer = multi; peerConnected = lanLink != null && lanLink.isConnected();
        coins = 140; stars = 0; hp = maxHp = 5; hunger = maxHunger = 18; superCharge = 0; armor = 1;
        kills = zombiesDefeated = waves = chessMoves = minesSolved = 0;
        totalTime = 0; alarmTick = 10; minuteTick = 60; windDeadline = 0; spawnTick = 2.8f; hungerTick = 0;
        eventCooldown = 22f; eventTimer = 0; eventKind = 0; alarmActive = windPrompt = parachuteActive = kingActive = false;
        playerX = 250; playerY = 430; mapOffset = 0; selectedPlant = -1; shopOpen=false; weaponMode=0; selectedChessR = selectedChessC = -1;
        enemies.clear(); bullets.clear(); plants.clear(); drops.clear(); luckyDrops.clear(); kingDefeated=false; luckyBlockTimer=20f; initChess(); initMines();
        for (int lane = 0; lane < 3; lane++) plants.add(new Plant(455, lane, lane == 1 ? 0 : 1));
        toast = "Защити Голден Фредди. Поставь растения и следи за голодом!"; toastTime = 6;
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
        if (toastTime > 0) toastTime -= dt;
        if (superFlash > 0) superFlash -= dt;
        playerX = clamp(playerX + leftDx * 240f * dt, 150, 500);
        playerY = clamp(playerY + leftDy * 240f * dt, 220, 770);
        if (leftHeld && (Math.abs(leftDx) + Math.abs(leftDy) < 0.1f)) { leftDx = leftDy = 0; }

        spawnTick -= dt;
        if (spawnTick <= 0 && zombiesDefeated < 18) {
            spawnTick = Math.max(2.2f, 5.2f - waves * 0.16f) + rng.nextFloat() * 1.8f;
            int lane = rng.nextInt(5);
            String[] z = {"zombie_cone.webp", "zombie_newspaper.webp", "zombie_bucket.webp", "zombie_football.webp", "zombie_flag.webp", "zombie_giant.webp"};
            String file = z[rng.nextInt(z.length)];
            float speed = file.contains("football") ? 50 : file.contains("giant") ? 18 : file.contains("newspaper") ? 25 : 34 + rng.nextInt(14);
            enemies.add(new Enemy(1630 + rng.nextInt(120), lane, file, speed, file.contains("giant") ? 8 : file.contains("bucket") ? 3 : 2));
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
                if (kills > 0 && kills % 3 == 0) { stars = Math.min(7, stars + 1); toast = "Серия! +1 звезда. Но скримеры становятся опаснее."; toastTime = 3.2f; }
            } else if (e.x < playerX + 80 && e.lane == nearestLane(playerY)) {
                eit.remove();
                boolean shielded = armor > 0;
                if (shielded) armor--; else hp--;
                if (hp <= 0) { finish(false); return; }
                toast = shielded ? "Зомби добрался до тебя! Броня поглотила удар." : "Зомби добрался до тебя! Потеряно сердце."; toastTime = 3;
            }
        }
        Iterator<Drop> dit = drops.iterator();
        while (dit.hasNext()) { Drop d = dit.next(); d.life -= dt; if (d.life <= 0) dit.remove(); }
        Iterator<Plant> pit = plants.iterator();
        while (pit.hasNext()) { Plant pl = pit.next(); if ((pl.type == 2 || pl.type == 9) && pl.hp <= 0) pit.remove(); }

        hungerTick += dt;
        if (hungerTick >= 8f) {
            hungerTick = 0; hunger = Math.max(0, hunger - 1);
            if (hunger == 0) { hp--; toast = "Голод! Подбери гнилую плоть."; toastTime = 2.5f; if (hp <= 0) { finish(false); return; } }
        }
        pacTick += dt;
        if (pacTick >= 2.8f) { pacTick = 0; pacX = (pacX + pacDir + 8) % 8; if (rng.nextFloat() < 0.35f) pacY = rng.nextInt(8); if (rng.nextFloat() < 0.2f) pacDir *= -1; if (!board[pacY][pacX].isEmpty()) { board[pacY][pacX] = ""; toast = "Пакман съел фигуру! Ударь его, чтобы успокоить."; toastTime = 2.5f; } }

        alarmTick -= dt;
        if (alarmTick <= 0 && alarmEnabled) { alarmActive = true; alarmTick = 10f; playTone(false); toast = "⏰ БУДИЛЬНИК ЗВЕНИТ! Нажми ВЫКЛ."; toastTime = 4; }
        minuteTick -= dt;
        if (minuteTick <= 0 && !windPrompt) { windPrompt = true; windDeadline = 10f; toast = "Нужно завести таймер! Осталось 10 секунд."; toastTime = 5; }
        if (windPrompt) { windDeadline -= dt; if (windDeadline <= 0) { windPrompt = false; stars = Math.min(7, stars + 1); eventKind = 4; eventX = 1630; eventTimer = 7f; playTone(true); toast = "Таймер пропущен: приближается X7!"; toastTime = 4; minuteTick = 60; } }

        eventCooldown -= dt;
        if (eventKind == 0 && eventCooldown <= 0 && stars > 0) {
            eventKind = stars >= 7 ? 4 : (rng.nextBoolean() ? 1 : 2);
            if (eventKind == 4) playTone(true);
            eventX = 1630; eventTimer = 7f; eventCooldown = Math.max(14f, 31f - stars * 1.5f);
            toast = eventKind == 1 ? "Роналду приближается! Успей попасть по нему!" : eventKind == 2 ? "Рыцарь идёт на тебя! Нажми АТАКА!" : "X7! Седьмая звезда — критическая опасность!";
            toastTime = 4;
        }
        if (eventKind != 0) {
            eventTimer -= dt; eventX -= (eventKind == 4 ? 235 : 180) * dt;
            if (eventX < 380) {
                if (eventKind == 4) { finish(false); return; }
                if (armor > 0) armor--; else hp--;
                stars = Math.max(0, stars - 1);
                if (hp <= 0) { finish(false); return; }
                toast = "Скример задел тебя! Минус сердце и звезда."; toastTime = 3;
                eventKind = 0; eventCooldown = 18f;
            }
            if (eventTimer <= 0) eventKind = 0;
        }
        if (parachuteActive) {
            dropX -= 130 * dt;
            if (dropX < 350) { parachuteActive = false; if (armor > 0) armor--; else hp--; if (hp <= 0) { finish(false); return; } toast = "Груз упал! Потеряно сердце."; toastTime = 3; }
        } else if (totalTime > 35 && ((int) totalTime) % 47 == 0) {
            parachuteActive = true; dropX = 1550; kingLane = rng.nextInt(5); toast = "Сброс с парашютом! Сбей ящик до посадки."; toastTime = 3.5f;
        }
        if (!kingActive && !kingDefeated && totalTime > 70 && zombiesDefeated >= 8) { kingActive = true; kingHp = 12; kingX = 1620; kingLane = 2; toast = "Королевский блок движется по линии! Останови его."; toastTime = 4; }
        if (kingActive) {
            kingX -= 42 * dt;
            if (kingX < 420) {
                kingActive = false;
                plants.removeIf(pl -> pl.lane == (int)kingLane);
                enemies.removeIf(en -> en.lane == (int)kingLane);
                if (armor > 0) armor--; else hp--; if (hp <= 0) { finish(false); return; }
                toast = "Король смёл всю линию! Потеряно сердце."; toastTime = 3;
            }
        }
        if (zombiesDefeated >= 18 && enemies.isEmpty() && chessMoves >= 12 && minesSolved >= 20 && kingDefeated) finish(true);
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
        text(c, "GOLDEN FREDDY × PVZ × GTA × MINECRAFT × CHESS", 800, 225, 24, 0xFFFFD35A, true, Paint.Align.CENTER);
        drawImage(c, "golden_freddy.webp", 140, 275, 420, 570);
        drawImage(c, "lucky_block.webp", 1120, 330, 170, 170);
        drawImage(c, "zombies_group.webp", 1320, 390, 230, 250);
        round(c, 540, 340, 1060, 445, 26, 0xFF293C42, 0xFFFFD35A, 4);
        text(c, "ОДИНОЧНАЯ ИГРА", 800, 400, 34, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "Мультижанровое выживание: растения, шахматы и сапёр", 800, 450, 21, 0xFFE1EAF0, false, Paint.Align.CENTER);
        button(c, 650, 505, 950, 585, "ИГРАТЬ", 0xFF2E9957);
        button(c, 650, 610, 950, 690, "МУЛЬТИПЛЕЕР", 0xFF326DAD);
        button(c, 650, 715, 950, 785, "ИМПОРТ ТЕКСТУР", 0xFF8A642B);
        text(c, "Для оригинальных спрайтов скачай assets_bundle.zip и импортируй его.", 800, 832, 18, 0xFFCFD8DC, false, Paint.Align.CENTER);
    }

    private void drawGame(Canvas c) {
        drawBackground(c);
        fill(c, 0, 0, W, 170, 0xD91B2027);
        drawImage(c, "hud_fist.webp", 18, 15, 95, 95);
        drawImage(c, "hud_level.webp", 112, 22, 130, 75);
        drawImage(c, "hud_money.webp", 270, 20, 72, 72);
        text(c, String.valueOf(coins), 360, 72, 36, 0xFFFFE08A, true, Paint.Align.LEFT);
        drawImage(c, "hud_stars.webp", 470, 22, 120, 68);
        text(c, stars + "/7", 600, 70, 32, Color.WHITE, true, Paint.Align.LEFT);
        text(c, String.format(Locale.US, "%02d:%02d", (int)totalTime / 60, (int)totalTime % 60), 820, 64, 34, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "GTA timer", 820, 98, 18, 0xFFBBC7CC, false, Paint.Align.CENTER);
        button(c, 940, 24, 1080, 82, alarmActive ? "ВЫКЛ" : "⏱", alarmActive ? 0xFFB63D3D : 0xFF48545F);
        if (windPrompt) button(c, 1090, 24, 1270, 82, "ЗАВЕСТИ", 0xFFAE6C20);
        button(c, 1300, 24, 1450, 82, "МАГАЗИН", 0xFF9B7027);
        button(c, 1460, 24, 1580, 82, "ПАУЗА", 0xFF49535A);
        text(c, "♥ " + hp + "/" + maxHp, 70, 145, 26, 0xFFFF7777, true, Paint.Align.LEFT);
        drawHeartRow(c, 240, 111);
        drawHunger(c, 475, 112);
        text(c, multiplayer ? (peerConnected ? "ДУО: ПОДКЛЮЧЁН" : "ДУО: ЖДЁМ ДРУГА") : "ОДИНОЧНО", 1225, 135, 18, peerConnected ? 0xFF84E89C : 0xFFB4C0C7, true, Paint.Align.CENTER);
        drawBar(c, 700, 122, 160, 18, armor / 5f, 0xFF35C66B, "Броня");
        drawBar(c, 880, 122, 160, 18, superCharge / 100f, 0xFF39A9EA, "УЛЬТА");
        drawImage(c, "hud_redbar.webp", 1065, 118, 135, 23);
        drawBar(c, 1065, 122, 135, 16, hp / (float) Math.max(1,maxHp), 0xFFE44848, "HP");

        // The battlefield scrolls with the finger; repeated tiles make the arena feel broad.
        for (int i = 0; i < 7; i++) {
            float x = 70 + i * 230 - (mapOffset % 230);
            fill(c, x, 185, x + 215, 790, 0x223A5640);
            for (int lane = 0; lane < 5; lane++) line(c, x, laneY(lane) + 52, x + 215, laneY(lane) + 52, 0x447A8E61, 2);
        }
        for (Plant plant : plants) drawPlant(c, plant);
        for (Drop d : drops) drawImage(c, "rotten_flesh.webp", d.x, d.y, 36, 36);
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
        text(c, "Зомби " + zombiesDefeated + "/18  •  шахматы " + chessMoves + "/12  •  сапёр " + minesSolved + "/20", 840, 890, 18, 0xFFDCE6E8, false, Paint.Align.CENTER);
    }

    private void drawBackground(Canvas c) {
        Bitmap bg = bmp("backrooms_bg.webp");
        if (bg != null) drawBitmap(c, bg, new RectF(0, 0, W, H));
        else fill(c, 0, 0, W, H, 0xFF25312D);
        fill(c, 0, 0, W, H, 0x55313C31);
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
        fill(c, 0, 180, W, 790, 0x18000000);
        if (eventKind == 1) drawImage(c, "ronaldo.webp", eventX, 300, 240 + (1630 - eventX) * 0.16f, 370 + (1630 - eventX) * 0.22f);
        else if (eventKind == 2) drawImage(c, "knight.webp", eventX, 310, 260 + (1630 - eventX) * 0.16f, 360 + (1630 - eventX) * 0.22f);
        else {
            round(c, eventX, 300, eventX + 250, 600, 22, 0xFF271C36, 0xFFE971FF, 5);
            text(c, "X7", eventX + 125, 480, 100, 0xFFFF55E7, true, Paint.Align.CENTER);
            text(c, "MEME GLITCH", eventX + 125, 535, 22, Color.WHITE, true, Paint.Align.CENTER);
        }
        round(c, 1070, 710, 1530, 770, 12, 0xCC22232C, 0xFFFFFFFF, 2);
        text(c, "АТАКУЙ СЕЙЧАС!", 1300, 750, 27, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void drawParachute(Canvas c) {
        float x = dropX;
        fillOval(c, x - 5, 245, x + 145, 310, 0xFFDC665D);
        line(c, x + 10, 285, x + 56, 362, Color.WHITE, 3); line(c, x + 130, 285, x + 78, 362, Color.WHITE, 3);
        round(c, x + 38, 355, x + 112, 430, 10, 0xFFB7823D, 0xFFFFE3A0, 3);
        text(c, "DROP", x + 75, 399, 20, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void drawKing(Canvas c) {
        drawImage(c, "royal_king.webp", kingX, laneY((int)kingLane) - 42, 145, 140);
        drawBar(c, kingX + 8, laneY((int)kingLane) - 54, 120, 10, kingHp / 12f, 0xFFDE4B52, "");
    }

    private void drawControls(Canvas c) {
        // Left joystick: walking. Right joystick: aim; the ATTACK pad triggers a pea-energy burst.
        fillOval(c, 55, 560, 245, 750, 0x66505C68);
        fillOval(c, 104 + leftDx * 35, 609 + leftDy * 35, 196 + leftDx * 35, 701 + leftDy * 35, 0xCCB7C7D0);
        fillOval(c, 1320, 560, 1510, 750, 0x66505C68);
        fillOval(c, 1370 + rightDx * 28, 610 + rightDy * 28, 1460 + rightDx * 28, 700 + rightDy * 28, 0xCCB7C7D0);
        button(c, 1040, 470, 1210, 550, weaponMode == 0 ? "ЭНЕРГО" : "ЛОМ", 0xFF59616C);
        if (weaponMode == 1) drawImage(c, "crowbar.webp", 1070, 493, 45, 37);
        button(c, 1225, 470, 1415, 550, "АТАКА", 0xFFB94D38);
        button(c, 1450, 470, 1580, 550, "УЛЬТА", superCharge >= 100 ? 0xFF238EC2 : 0xFF45525A);
        drawImage(c, "super_button.webp", 1504, 480, 38, 38);
        button(c, 270, 725, 430, 790, "СОБРАТЬ", 0xFF80602C);
        text(c, "ходьба", 150, 778, 17, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "прицел", 1415, 778, 17, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void drawChessPanel(Canvas c) {
        round(c, 520, 195, 1100, 780, 14, 0xEE17212A, 0xFFFFD57A, 3);
        text(c, "ШАХМАТЫ: КАЖДЫЙ ХОД — РИСК", 810, 238, 25, Color.WHITE, true, Paint.Align.CENTER);
        float size = 56, left = 585, top = 260;
        for (int r = 0; r < 8; r++) for (int col = 0; col < 8; col++) {
            int color = ((r + col) % 2 == 0) ? 0xFFD5C7A6 : 0xFF56715E;
            fill(c, left + col * size, top + r * size, left + (col + 1) * size, top + (r + 1) * size, color);
            if (!board[r][col].isEmpty()) text(c, board[r][col], left + col * size + size / 2, top + r * size + 43, 42,
                    boardWhite[r][col] ? Color.WHITE : 0xFF1E2228, true, Paint.Align.CENTER);
            if (r == selectedChessR && col == selectedChessC) stroke(c, left + col * size, top + r * size, left + (col + 1) * size, top + (r + 1) * size, 4, 0xFFFFD54B);
        }
        drawImage(c, "pacman_pixel.webp", 585 + pacX * 56, 260 + pacY * 56, 50, 50);
        drawImage(c, "chess_reference.webp", 1045, 310, 45, 90);
        text(c, "Коснись фигуры, затем клетки для хода. Пакман ест фигуры.", 810, 745, 18, 0xFFE3E9EA, false, Paint.Align.CENTER);
        button(c, 1020, 685, 1070, 735, "УДАР", 0xFFB84C36);
    }

    private void drawMinesPanel(Canvas c) {
        round(c, 560, 210, 1040, 750, 14, 0xEE1A242B, 0xFFFFD57A, 3);
        text(c, "САПЁР: ОТКРОЙ ВСЕ БЕЗОПАСНЫЕ КЛЕТКИ", 800, 253, 22, Color.WHITE, true, Paint.Align.CENTER);
        float size = 82, left = 630, top = 300;
        for (int r = 0; r < 5; r++) for (int col = 0; col < 5; col++) {
            int color = mineOpen[r][col] ? 0xFF9AB18A : 0xFF45545B;
            round(c, left + col * size, top + r * size, left + col * size + 74, top + r * size + 74, 8, color, 0xFFCAD6D0, 2);
            if (mineOpen[r][col]) text(c, mineGrid[r][col] ? "✹" : String.valueOf(adjacentMines(r, col)), left + col * size + 37, top + r * size + 52, 30, mineGrid[r][col] ? 0xFFB92525 : Color.WHITE, true, Paint.Align.CENTER);
        }
        drawImage(c, "mines_reference.webp", 1048, 320, 55, 100);
        text(c, "Открыто безопасных: " + minesSolved + "/20. На мине теряешь сердце.", 800, 735, 18, 0xFFE0E7EA, false, Paint.Align.CENTER);
    }

    private int adjacentMines(int r, int col) {
        int n = 0; for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { int rr = r + y, cc = col + x; if (rr >= 0 && rr < 5 && cc >= 0 && cc < 5 && mineGrid[rr][cc]) n++; } return n;
    }

    private void drawEnd(Canvas c) {
        drawBackground(c); fill(c, 0, 0, W, H, 0xDD060A0E);
        String title = screen == 3 ? "ПОБЕДА! МЕМНЫЙ ХАОС ПОБЕЖДЁН" : "ИГРА ОКОНЧЕНА";
        text(c, title, 800, 250, 54, screen == 3 ? 0xFFFFD65B : 0xFFFF6B6B, true, Paint.Align.CENTER);
        text(c, "Зомби: " + zombiesDefeated + "/18     Шахматных ходов: " + chessMoves + "     Сапёр: " + minesSolved + "/20", 800, 350, 28, Color.WHITE, true, Paint.Align.CENTER);
        text(c, "Монеты " + coins + "  •  Звёзды " + stars + "  •  Время " + (int)totalTime + " сек.", 800, 415, 28, 0xFFFFD98A, true, Paint.Align.CENTER);
        button(c, 590, 520, 1010, 620, "ЕЩЁ РАЗ", 0xFF2E9957);
        button(c, 590, 650, 1010, 740, "В МЕНЮ", 0xFF3C596B);
    }

    private void drawHeartRow(Canvas c, float x, float y) {
        Bitmap hearts = bmp("mc_hearts.webp");
        if (hearts != null) {
            c.drawBitmap(hearts, null, new RectF(x, y - 18, x + 220, y + 16), p);
            for (int i = hp * 10 / Math.max(1, maxHp); i < 10; i++) fill(c, x + i * 22, y - 18, x + i * 22 + 21, y + 16, 0xAA20252A);
        } else for (int i = 0; i < maxHp; i++) text(c, "♥", x + i * 30, y, 25, i < hp ? 0xFFFF5757 : 0xFF4A4247, true, Paint.Align.CENTER);
    }
    private void drawHunger(Canvas c, float x, float y) {
        text(c, "ГОЛОД", x, y - 2, 15, 0xFFE8E8E8, true, Paint.Align.LEFT);
        Bitmap food = bmp("mc_hunger.webp");
        if (food != null) {
            c.drawBitmap(food, null, new RectF(x, y + 8, x + 190, y + 31), p);
            for (int i = hunger / 2; i < 10; i++) fill(c, x + i * 19, y + 8, x + i * 19 + 18, y + 31, 0xAA20252A);
        } else for (int i = 0; i < 10; i++) round(c, x + i * 20, y + 8, x + i * 20 + 15, y + 25, 4, i < hunger / 2 ? 0xFFE9A13C : 0xFF514A41, 0xFF2B2520, 1);
    }

    private void drawBar(Canvas c, float x, float y, float w, float h, float value, int color, String label) {
        round(c, x, y, x + w, y + h, h / 2, 0xFF282E34, 0xFFB0BEC5, 1);
        round(c, x + 2, y + 2, x + 2 + (w - 4) * clamp(value, 0, 1), y + h - 2, h / 2, color, color, 0);
        if (!label.isEmpty()) text(c, label, x + w / 2, y - 4, 13, Color.WHITE, true, Paint.Align.CENTER);
    }

    private void drawImage(Canvas c, String name, float x, float y, float w, float h) {
        Bitmap b = bmp(name); if (b != null) drawBitmap(c, b, new RectF(x, y, x + w, y + h));
    }
    private void drawBitmap(Canvas c, Bitmap b, RectF dst) { p.setAlpha(255); c.drawBitmap(b, null, dst, p); }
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

    private void playerAttack() {
        if (screen != 1) return;
        int lane = Math.abs(rightDy) > 0.12f ? aimLane : nearestLane(playerY);
        if (weaponMode == 0) {
            // Bright pea-energy burst; intentionally stylised and non-realistic.
            bullets.add(new Bullet(playerX + 80, lane, 720, 2, false));
        } else {
            Enemy hit = nearestEnemyInLane(lane, 290);
            if (hit != null) hit.hp -= 3;
            if (eventKind != 0 && eventX < 1140) eventX -= 260;
            toast = "Лом: короткий удар на близкой дистанции."; toastTime = 1.8f;
        }
        if (eventKind != 0 && eventX < 1320) { eventX -= 230; if (eventX < 350) { stars = Math.max(0, stars - 1); eventKind = 0; kills++; coins += 25; superCharge = Math.min(100, superCharge + 15); toast = "Скример отбит! +25 монет."; toastTime = 2.5f; } }
        if (parachuteActive && dropX < 1360) { parachuteActive = false; coins += 20; toast = "Аирдроп сбит! +20 монет."; toastTime = 2.5f; }
        if (kingActive && kingX < 1250) { kingHp -= 2; if (kingHp <= 0) { kingActive = false; kingDefeated=true; coins += 80; stars = Math.min(7, stars + 1); toast = "Король остановлен! +80 монет и звезда."; toastTime = 3; } }
    }

    private void useSuper() {
        if (superCharge < 100) { toast = "Ульта ещё заряжается от побед!"; toastTime = 2; return; }
        superCharge = 0; superFlash = 1.2f;
        Iterator<Enemy> it = enemies.iterator(); while (it.hasNext()) { Enemy e = it.next(); zombiesDefeated++; coins += 12; kills++; if (kills % 3 == 0) stars = Math.min(7, stars + 1); it.remove(); }
        if (eventKind != 0) { eventKind = 0; stars = Math.max(0, stars - 1); }
        if (parachuteActive) { parachuteActive = false; coins += 20; }
        if (kingActive) { kingHp -= 5; if (kingHp <= 0) { kingActive = false; kingDefeated=true; coins += 50; stars = Math.min(7, stars + 1); } }
        toast = "УЛЬТА ШЕЛЛИ! Волна энергии очистила дорожки."; toastTime = 3;
    }

    private void openShop() { shopOpen = !shopOpen; selectedPlant = -1; }

    private void drawShop(Canvas c) {
        round(c, 430, 210, 1170, 690, 22, 0xF018242C, 0xFFFFD16C, 4);
        text(c, "МАГАЗИН • МАРИО LUCKY BLOCKS", 800, 260, 30, Color.WHITE, true, Paint.Align.CENTER);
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
        board[row][col]=board[selectedChessR][selectedChessC]; boardWhite[row][col]=true;
        board[selectedChessR][selectedChessC]=""; chessMoves++; selectedChessR=selectedChessC=-1;
        blackAutoMove();
        chessMineStep();
        toast="Ход выполнен — на поле сапёра открылась новая клетка."; toastTime=2;
    }

    private void chessMineStep() {
        for(int tries=0; tries<50; tries++) {
            int r=rng.nextInt(5), c=rng.nextInt(5);
            if(mineOpen[r][c]) continue;
            mineOpen[r][c]=true;
            if(mineGrid[r][c]) { if(armor>0) armor--; else hp--; toast="Шахматный ход задел мину! Защита/сердце потеряно."; if(hp<=0) finish(false); }
            else { minesSolved++; coins += 2; }
            return;
        }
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

    private void minesTap(float x,float y) {
        float left=630, top=300, size=82;
        int col=(int)((x-left)/size), row=(int)((y-top)/size);
        if(row<0||row>=5||col<0||col>=5||mineOpen[row][col]) return;
        mineOpen[row][col]=true;
        if(mineGrid[row][col]) { if(armor>0) armor--; else hp--; toast="Мина! Сработала защита или потеряно сердце."; if(hp<=0) finish(false); }
        else { minesSolved++; coins += 2; toast="Безопасная клетка открыта."; }
        toastTime=2;
    }

    private void collectDrops() {
        if(drops.isEmpty()) { toast="Пока нет гнилой плоти. Уничтожай зомби!"; toastTime=2; return; }
        drops.remove(0); hunger = Math.min(maxHunger, hunger + 5); hp = Math.min(maxHp, hp + 1); armor = Math.min(5, armor + 1);
        toast="Съел гнилую плоть: сытость +5, сердце +1, броня +1."; toastTime=2.8f;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() * W / Math.max(1,getWidth());
        float y = event.getY() * H / Math.max(1,getHeight());
        int action = event.getActionMasked();
        if (screen == 0 && action == MotionEvent.ACTION_UP) {
            if (hit(x,y,650,505,950,585)) startGame(false);
            else if (hit(x,y,650,610,950,690) && hostActions != null) hostActions.showMultiplayerDialog();
            else if (hit(x,y,650,715,950,785) && hostActions != null) hostActions.requestTextureImport();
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
            if (hit(x,y,1040,470,1210,550)) { weaponMode = 1 - weaponMode; toast = weaponMode == 0 ? "Выбран энерго-бластер." : "Выбран лом."; toastTime=1.8f; return true; }
            if (hit(x,y,1225,470,1415,550)) { playerAttack(); return true; }
            if (hit(x,y,1450,470,1580,550)) { useSuper(); return true; }
            if (hit(x,y,270,725,430,790)) { collectDrops(); return true; }
            if (tab==1 && hit(x,y,585 + pacX*56,260 + pacY*56,635 + pacX*56,310 + pacY*56)) { pacTick=-1.4f; toast="Пакман оглушён на пару секунд."; toastTime=2; return true; }
            if (tab==1 && hit(x,y,1020,685,1070,735)) { pacTick=-1.4f; toast="Пакман оглушён на пару секунд."; toastTime=2; return true; }
            if (tab==1 && hit(x,y,585,260,1033,708)) { chessTap(x,y); return true; }
            if (tab==2 && hit(x,y,630,300,1040,710)) { minesTap(x,y); return true; }
            Iterator<LuckyDrop> lit = luckyDrops.iterator();
            while (lit.hasNext()) { LuckyDrop ld = lit.next(); if (hit(x,y,ld.x,ld.y,ld.x+58,ld.y+58)) { lit.remove(); int reward=15+rng.nextInt(31); coins+=reward; if(rng.nextFloat()<.18f){armor=Math.min(5,armor+1); toast="Бонус-блок: броня +1!";} else if(rng.nextFloat()<.24f){selectedPlant=rng.nextInt(plantFiles.length); toast="Сюрприз-блок: " + plantNames[selectedPlant] + "! Коснись дорожки.";} else toast="Бонус-блок: +"+reward+" монет!"; toastTime=3; return true; } }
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
