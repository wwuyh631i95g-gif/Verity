package com.verity.stickmanbecker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * A small hand-drawn 2D action adventure inspired by the uploaded Color Gang clip.
 * All characters and environments are drawn locally with Canvas; no network or
 * special Android permissions are needed.
 */
public final class StickmanGameView extends View {
    private static final float H = 540f;
    private static final float FLOOR = 440f;
    private static final int TITLE = 0, INTRO = 1, PLAY = 2, PAUSE = 3, WIN = 4, GAME_OVER = 5;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random(7143);
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Orb> orbs = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private final Runnable frame = this::tick;

    private float scale = 1f, viewW = 960f;
    private int playerFacing = 1;
    private float cameraX, playerX = 100f, playerY = FLOOR, playerVY;
    private float elapsed, lastFrame, attackTimer, attackCooldown, specialCooldown;
    private float playerInvulnerable, stageBanner = 2.4f, stageClearTimer;
    private float energy = 100f, firePulse, shake;
    private int state = TITLE, stage = 0, hp = 8, maxHp = 8, defeated = 0;
    private int selectedHero = 2;
    private int score;
    private boolean running;
    private boolean leftPressed, rightPressed, jumpPressed, attackPressed, specialPressed;
    private boolean oldJump, oldAttack, oldSpecial;
    private float menuPulse;

    private static final int[] HERO_COLORS = {
            0xffffdc31, 0xff70e34c, 0xffff7b16, 0xff258bff
    };
    private static final String[] HERO_NAMES = {"ЖЁЛТЫЙ", "ЗЕЛЁНЫЙ", "ОРАНЖЕВЫЙ", "СИНИЙ"};

    private static final class Enemy {
        float x, hp, maxHp, speed, cooldown, anim, hitFlash;
        boolean boss;
        Enemy(float x, float hp, float speed, boolean boss) {
            this.x = x; this.hp = hp; this.maxHp = hp; this.speed = speed; this.boss = boss;
        }
    }

    private static final class Orb {
        float x, y, vx, life;
        int color, damage;
        boolean hostile;
        Orb(float x, float y, float vx, int color, boolean hostile, int damage) {
            this.x = x; this.y = y; this.vx = vx; this.color = color;
            this.hostile = hostile; this.damage = damage; this.life = 2.3f;
        }
    }

    private static final class Particle {
        float x, y, vx, vy, life, maxLife, size;
        int color;
        Particle(float x, float y, float vx, float vy, float life, float size, int color) {
            this.x=x; this.y=y; this.vx=vx; this.vy=vy; this.life=life;
            this.maxLife=life; this.size=size; this.color=color;
        }
    }

    public StickmanGameView(Context context) {
        super(context);
        setFocusable(true);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void resumeGame() {
        if (running) return;
        running = true;
        lastFrame = SystemClock.uptimeMillis();
        handler.removeCallbacks(frame);
        handler.post(frame);
    }

    public void pauseGame() {
        running = false;
        handler.removeCallbacks(frame);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        resumeGame();
    }

    @Override protected void onDetachedFromWindow() {
        pauseGame();
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        scale = Math.max(0.1f, h / H);
        viewW = w / scale;
    }

    private void tick() {
        if (!running) return;
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.04f, Math.max(0.001f, (now - lastFrame) / 1000f));
        lastFrame = now;
        update(dt);
        invalidate();
        handler.postDelayed(frame, 16);
    }

    private void update(float dt) {
        elapsed += dt;
        menuPulse += dt;
        firePulse += dt * 3.2f;
        if (state != PLAY) return;

        if (stageBanner > 0) stageBanner = Math.max(0, stageBanner - dt);
        if (attackTimer > 0) attackTimer = Math.max(0, attackTimer - dt);
        if (attackCooldown > 0) attackCooldown = Math.max(0, attackCooldown - dt);
        if (specialCooldown > 0) specialCooldown = Math.max(0, specialCooldown - dt);
        if (playerInvulnerable > 0) playerInvulnerable = Math.max(0, playerInvulnerable - dt);
        if (shake > 0) shake = Math.max(0, shake - dt * 2.6f);
        energy = Math.min(100f, energy + dt * 5.2f);

        float direction = (rightPressed ? 1f : 0f) - (leftPressed ? 1f : 0f);
        if (direction != 0) {
            playerX += direction * 225f * dt;
            playerX = Math.max(54f, Math.min(2100f, playerX));
            if (playerInvulnerable <= 0) { /* movement remains responsive during hit flashes */ }
        }
        playerVY += 1450f * dt;
        playerY += playerVY * dt;
        if (playerY >= FLOOR) { playerY = FLOOR; playerVY = 0; }

        if (jumpPressed && !oldJump && playerY >= FLOOR - 0.1f) playerVY = -570f;
        if (attackPressed && !oldAttack) performAttack();
        if (specialPressed && !oldSpecial) performSpecial();
        oldJump = jumpPressed; oldAttack = attackPressed; oldSpecial = specialPressed;

        cameraX = Math.max(0, Math.min(1450f, playerX - viewW * 0.34f));

        if (stageClearTimer > 0) {
            stageClearTimer -= dt;
            updateParticles(dt);
            if (stageClearTimer <= 0) {
                if (stage >= 2) {
                    state = WIN;
                } else {
                    startStage(stage + 1);
                }
            }
            return;
        }

        for (Enemy e : enemies) {
            e.anim += dt * (e.boss ? 5.2f : 7.5f);
            if (e.cooldown > 0) e.cooldown -= dt;
            if (e.hitFlash > 0) e.hitFlash -= dt;
            float dx = playerX - e.x;
            float ad = Math.abs(dx);
            if (ad > (e.boss ? 105f : 78f)) {
                e.x += Math.signum(dx) * e.speed * dt;
            } else if (e.cooldown <= 0) {
                e.cooldown = e.boss ? 1.15f : 1.35f;
                if (playerInvulnerable <= 0 && playerY > FLOOR - 72f) damagePlayer(e.boss ? 2 : 1);
                if (e.boss) spawnBurst(e.x, FLOOR - 68, 8, 0xffff682d);
            }
            if (e.boss && ad < 510f && e.cooldown < 0.2f && random.nextFloat() < dt * 0.7f) {
                orbs.add(new Orb(e.x - 26f, FLOOR - 65f, -Math.signum(e.x-playerX) * 295f,
                        0xffff5428, true, 1));
            }
        }

        Iterator<Orb> oi = orbs.iterator();
        while (oi.hasNext()) {
            Orb o = oi.next();
            o.x += o.vx * dt;
            o.life -= dt;
            if (o.hostile) {
                if (Math.abs(o.x-playerX) < 30f && Math.abs(o.y-(playerY-48f)) < 55f) {
                    if (playerInvulnerable <= 0) damagePlayer(o.damage);
                    oi.remove(); continue;
                }
            } else {
                boolean hit = false;
                for (Enemy e : enemies) {
                    if (Math.abs(o.x-e.x) < (e.boss ? 52f : 34f) && Math.abs(o.y-(FLOOR-55f)) < 66f) {
                        e.hp -= o.damage; e.hitFlash = 0.18f; hit = true;
                        spawnBurst(e.x, FLOOR-65f, 9, 0xff54ddff);
                        if (e.hp <= 0) defeatEnemy(e);
                        break;
                    }
                }
                if (hit) { oi.remove(); continue; }
            }
            if (o.life <= 0 || o.x < cameraX-100 || o.x > cameraX+viewW+200) oi.remove();
        }

        Iterator<Enemy> ei = enemies.iterator();
        while (ei.hasNext()) {
            Enemy e = ei.next();
            if (e.hp <= 0) {
                if (e.boss) spawnBurst(e.x, FLOOR-65, 34, 0xffff8c31);
                else spawnBurst(e.x, FLOOR-52, 13, 0xff7b8ca6);
                defeated++;
                score += e.boss ? 1000 : 125;
                ei.remove();
            }
        }

        updateParticles(dt);
        if (hp <= 0) {
            state = GAME_OVER;
            leftPressed = rightPressed = jumpPressed = attackPressed = specialPressed = false;
        } else if (enemies.isEmpty() && stageClearTimer <= 0) {
            stageClearTimer = 2.0f;
            spawnBurst(playerX, FLOOR-70, 24, 0xff55dfff);
        }
    }

    private void updateParticles(float dt) {
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle a = it.next();
            a.x += a.vx * dt; a.y += a.vy * dt; a.vy += 220f * dt;
            a.life -= dt;
            if (a.life <= 0) it.remove();
        }
    }

    private void damagePlayer(int amount) {
        hp -= amount;
        playerInvulnerable = 0.9f;
        shake = 0.85f;
        spawnBurst(playerX, playerY-50, 12, 0xffff4f58);
    }

    private void defeatEnemy(Enemy e) {
        e.hp = Math.min(e.hp, 0);
    }

    private void performAttack() {
        if (attackCooldown > 0) return;
        attackCooldown = 0.34f;
        attackTimer = 0.23f;
        boolean hit = false;
        for (Enemy e : enemies) {
            float dx = e.x-playerX;
            if (Math.abs(dx) < (e.boss ? 150f : 128f)
                    && Math.signum(dx) == playerFacing
                    && Math.abs(playerY-FLOOR) < 80f) {
                e.hp -= e.boss ? 1.0f : 2.0f;
                e.hitFlash = 0.22f;
                spawnBurst(e.x, FLOOR-64, 10, 0xffffc84a);
                hit = true;
            }
        }
        if (!hit) spawnBurst(playerX + (leftPressed ? -45 : 45), playerY-53, 5, 0xffffc84a);
    }

    private void performSpecial() {
        if (energy < 25f || specialCooldown > 0) return;
        energy -= 25f;
        specialCooldown = 0.42f;
        float dir = playerFacing;
        orbs.add(new Orb(playerX + dir*42f, playerY-57f, dir*570f, 0xff5ce4ff, false, 3));
        spawnBurst(playerX + dir*42f, playerY-57f, 9, 0xff5ce4ff);
    }

    private void spawnBurst(float x, float y, int count, int color) {
        for (int i=0; i<count; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            float speed = 35f + random.nextFloat()*190f;
            particles.add(new Particle(x, y, (float)Math.cos(a)*speed,
                    (float)Math.sin(a)*speed-25f, 0.25f+random.nextFloat()*0.45f,
                    2.2f+random.nextFloat()*4.5f, color));
        }
    }

    private void startGame() {
        hp = maxHp = 8; energy = 100; score = 0; defeated = 0;
        state = INTRO;
        stage = 0;
        cameraX = 0;
        enemies.clear(); orbs.clear(); particles.clear();
    }

    private void startStage(int number) {
        stage = number;
        playerX = 100f; playerY = FLOOR; playerVY = 0;
        cameraX = 0; playerFacing = 1; hp = Math.min(maxHp, hp+1);
        enemies.clear(); orbs.clear();
        stageBanner = 2.6f; stageClearTimer = 0;
        if (stage == 0) {
            enemies.add(new Enemy(610, 3, 70, false));
            enemies.add(new Enemy(880, 3, 82, false));
            enemies.add(new Enemy(1190, 4, 76, false));
        } else if (stage == 1) {
            enemies.add(new Enemy(560, 4, 88, false));
            enemies.add(new Enemy(820, 4, 92, false));
            enemies.add(new Enemy(1080, 4, 94, false));
            enemies.add(new Enemy(1370, 5, 90, false));
        } else {
            Enemy boss = new Enemy(810, 22, 58, true);
            enemies.add(boss);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float s = getHeight() / H;
        if (s > 0) { scale = s; viewW = getWidth()/s; }
        canvas.save();
        canvas.scale(scale, scale);

        if (state == TITLE) {
            cameraX = 0;
            drawMenuScene(canvas);
        } else if (state == INTRO) {
            cameraX = 0;
            drawIntroScene(canvas);
        } else if (state == PLAY || state == PAUSE || state == WIN || state == GAME_OVER) {
            drawGameScene(canvas);
            if (state == PLAY || state == PAUSE) drawHud(canvas);
            if (state == PAUSE) drawPause(canvas);
            if (state == WIN) drawEndCard(canvas, true);
            if (state == GAME_OVER) drawEndCard(canvas, false);
        }
        canvas.restore();
    }

    private void drawMenuScene(Canvas c) {
        drawBackdrop(c);
        float center = viewW*0.5f;
        drawTerminal(c, center-112, 90, 1.15f, false);
        drawStickman(c, center-255, FLOOR, HERO_COLORS[0], menuPulse, 1, false, 0.88f, true);
        drawStickman(c, center-115, FLOOR, HERO_COLORS[1], menuPulse+1, 1, false, 0.93f, false);
        drawStickman(c, center+22, FLOOR, HERO_COLORS[2], menuPulse+2, 1, false, 1.08f, true);
        drawStickman(c, center+170, FLOOR, HERO_COLORS[3], menuPulse+3, -1, false, 0.94f, false);
        drawStickman(c, center+340, FLOOR, 0xff080b12, menuPulse, -1, false, 1.05f, false);
        drawText(c, "COLOR GANG", center, 72, 46, 0xffffffff, true, Paint.Align.CENTER);
        drawText(c, "ВОЗВРАЩЕНИЕ ИЗБРАННОГО", center, 108, 18, 0xff72ddff, true, Paint.Align.CENTER);
        drawText(c, "ФАН-ИГРА ПО МОТИВАМ ЦВЕТНЫХ СТИКМАНОВ", center, 142, 13, 0xffc7d7e8, false, Paint.Align.CENTER);

        float gap = 82f, start = center - 1.5f*gap;
        for (int i=0;i<4;i++) {
            float x=start+i*gap, y=386;
            p.setColor(selectedHero==i ? 0xfff6f9ff : 0xff34485d);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(selectedHero==i?4:2);
            c.drawCircle(x,y,25,p); p.setStyle(Paint.Style.FILL);
            p.setColor(HERO_COLORS[i]); c.drawCircle(x,y,15,p);
            drawText(c, HERO_NAMES[i], x, 424, 10, selectedHero==i?0xffffffff:0xff9caec2, true, Paint.Align.CENTER);
        }
        drawButton(c, center, 482, "НАЧАТЬ ПРИКЛЮЧЕНИЕ", 0xff13a9d8);
        drawText(c, "Выбери цвет героя. Управление — сенсорные кнопки.", center, 526, 12, 0xff9fb2c8, false, Paint.Align.CENTER);
    }

    private void drawIntroScene(Canvas c) {
        drawBackdrop(c);
        float center = viewW*0.5f;
        drawTerminal(c, center-110, 108, 1.1f, false);
        drawStickman(c, center-250, FLOOR, HERO_COLORS[0], elapsed*2, 1, false, 0.92f, true);
        drawStickman(c, center-105, FLOOR, HERO_COLORS[1], elapsed*2+1, 1, false, 0.95f, false);
        drawStickman(c, center+35, FLOOR, HERO_COLORS[2], elapsed*2+2, 1, false, 1.05f, true);
        drawStickman(c, center+182, FLOOR, HERO_COLORS[3], elapsed*2+3, -1, false, 0.95f, false);
        // A blue-sleeved hand reaches toward the glowing yellow hero, echoing the clip's opening shot.
        p.setColor(0xff1764c5); c.save(); c.rotate(-18, center+335, FLOOR-82);
        c.drawRoundRect(center+300, FLOOR-105, center+390, FLOOR-59, 22, 22, p);
        p.setColor(0xffe6d9c4); c.drawRoundRect(center+365, FLOOR-119, center+425, FLOOR-48, 25, 25, p);
        c.restore();
        p.setColor(0x9958caff); c.drawCircle(center-250, FLOOR-72, 57+(float)Math.sin(elapsed*3)*6, p);
        p.setColor(0xff172335); c.drawRoundRect(center-420, 345, center+420, 510, 18, 18, p);
        p.setColor(0xff46627c); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
        c.drawRoundRect(center-420, 345, center+420, 510, 18, 18, p); p.setStyle(Paint.Style.FILL);
        drawText(c, "АЛАН ПЕРЕДАЛ ЦВЕТНОЙ КОМАНДЕ СИЛУ", center, 382, 22, 0xffffffff, true, Paint.Align.CENTER);
        drawText(c, "Но старый терминал поймал неизвестный сигнал.", center, 415, 16, 0xffa9c5df, false, Paint.Align.CENTER);
        drawText(c, "В глубине лаборатории проснулся Чёрный.", center, 444, 16, 0xffff9a73, true, Paint.Align.CENTER);
        drawButton(c, center, 488, "ВПЕРЁД", 0xff13a9d8);
    }

    private void drawGameScene(Canvas c) {
        c.save();
        float sx = shake > 0 ? (float)Math.sin(elapsed*47f)*shake*5f : 0;
        c.translate(sx, 0);
        c.save();
        c.translate(-cameraX, 0);
        drawBackdrop(c);

        if (stage == 0 && playerX < 270) {
            drawStickman(c, 280, FLOOR, HERO_COLORS[1], elapsed*2, 1, false, 0.70f, false);
            drawStickman(c, 355, FLOOR, HERO_COLORS[3], elapsed*2+1, -1, false, 0.70f, false);
        }
        for (Enemy e : enemies) drawEnemy(c,e);
        for (Orb o : orbs) drawOrb(c,o);
        for (Particle a : particles) drawParticle(c,a);
        drawStickman(c, playerX, playerY, HERO_COLORS[selectedHero], elapsed*10,
                playerFacing, attackTimer>0, 1f, playerInvulnerable>0);
        c.restore();
        c.restore();

        if (stageBanner > 0 && state == PLAY) {
            float alpha = Math.min(1f, stageBanner*1.6f);
            p.setColor(((int)(alpha*180)<<24)|0x06121f);
            c.drawRoundRect(viewW*0.5f-210, 78, viewW*0.5f+210, 132, 12, 12, p);
            String[] labels={"ГЛАВА 1  •  ЛАБОРАТОРИЯ","ГЛАВА 2  •  СЕРВЕРНЫЙ КОРИДОР","ГЛАВА 3  •  ВОЗВРАЩЕНИЕ"};
            drawText(c, labels[Math.min(stage,2)], viewW*0.5f, 111, 21, 0xffe9f5ff, true, Paint.Align.CENTER);
        }
        if (stageClearTimer > 0) {
            drawText(c, stage==2 ? "ИЗБРАННЫЙ ПОВЕРЖЕН" : "ЗОНА ОЧИЩЕНА",
                    viewW*0.5f, 235, 32, 0xff7cf0ff, true, Paint.Align.CENTER);
        }
    }

    private void drawHud(Canvas c) {
        p.setColor(0xc8101a29); c.drawRoundRect(18,16,268,92,14,14,p);
        drawText(c, HERO_NAMES[selectedHero], 32, 39, 13, 0xffd9e8f7, true, Paint.Align.LEFT);
        drawBar(c, 32, 50, 214, 13, hp/(float)maxHp, 0xffef5360, "HP");
        drawBar(c, 32, 72, 214, 9, energy/100f, 0xff43d9ff, "ENERGY");
        String[] chapter={"ЛАБОРАТОРИЯ","СЕРВЕРНЫЙ КОРИДОР","ЯДРО ИЗБРАННОГО"};
        drawText(c, chapter[Math.min(stage,2)]+"   •   "+score+" очков",
                viewW*0.5f, 31, 14, 0xffe1edf8, true, Paint.Align.CENTER);
        if (stage==2 && !enemies.isEmpty()) {
            Enemy boss=enemies.get(0);
            drawText(c, "THE CHOSEN ONE", viewW*0.5f, 57, 12, 0xffff9279, true, Paint.Align.CENTER);
            drawBar(c, viewW*0.5f-155, 65, 310, 10, boss.hp/boss.maxHp, 0xfffa563f, "");
        }
        drawControl(c, 66, 470, 39, "◀", leftPressed);
        drawControl(c, 153, 470, 39, "▶", rightPressed);
        drawControl(c, viewW-252, 470, 37, "↑", jumpPressed);
        drawControl(c, viewW-158, 470, 37, "УДАР", attackPressed);
        drawControl(c, viewW-62, 470, 37, "СИЛА", specialPressed);
        drawText(c, "Ⅱ", viewW-28, 38, 22, 0xffffffff, true, Paint.Align.CENTER);
    }

    private void drawPause(Canvas c) {
        p.setColor(0xcc050b13); c.drawRect(0,0,viewW,H,p);
        drawText(c, "ПАУЗА", viewW/2, 206, 42, 0xffffffff, true, Paint.Align.CENTER);
        drawButton(c, viewW/2, 286, "ПРОДОЛЖИТЬ", 0xff13a9d8);
        drawText(c, "Коснись экрана, чтобы вернуться в игру", viewW/2, 338, 14, 0xffbdcbd9, false, Paint.Align.CENTER);
    }

    private void drawEndCard(Canvas c, boolean won) {
        p.setColor(0xe908101d); c.drawRect(0,0,viewW,H,p);
        drawText(c, won ? "ЦВЕТНАЯ КОМАНДА ПОБЕДИЛА" : "СВЯЗЬ ПОТЕРЯНА",
                viewW/2, 186, 36, won?0xffffa45a:0xffff6873, true, Paint.Align.CENTER);
        drawText(c, won ? "Цветная команда спасла лабораторию." : "Чёрный оказался сильнее. Попробуй ещё раз.",
                viewW/2, 232, 17, 0xffd5e5f3, false, Paint.Align.CENTER);
        drawText(c, "Счёт: "+score+"     Побеждено противников: "+defeated,
                viewW/2, 272, 15, 0xff8fc9e7, true, Paint.Align.CENTER);
        drawButton(c, viewW/2, 355, won?"В ГЛАВНОЕ МЕНЮ":"ПОВТОРИТЬ", 0xff13a9d8);
    }

    private void drawBackdrop(Canvas c) {
        float left = cameraX-100, right = cameraX+viewW+100;
        int top = stage==2 ? 0xff10131d : (stage==1 ? 0xff182c43 : 0xff244259);
        int bottom = stage==2 ? 0xff090b12 : 0xff101a28;
        p.setShader(new LinearGradient(0,0,0,H,top,bottom,Shader.TileMode.CLAMP));
        c.drawRect(left,0,right,H,p); p.setShader(null);

        // Metallic wall panels and seams.
        for (float x=(float)Math.floor(left/260f)*260f; x<right+260; x+=260) {
            p.setColor(stage==2?0xff171a23:0xff29445a);
            c.drawRect(x,50,x+238,344,p);
            p.setColor(stage==2?0xff24202a:0xff35556b);
            c.drawRect(x+8,58,x+230,337,p);
            p.setColor(0xff182b3c); c.drawRect(x+16,68,x+222,326,p);
            p.setColor(0xff4a6578);
            for(int j=0;j<4;j++) {
                c.drawCircle(x+13+(j%2)*210,70+(j/2)*250,2.1f,p);
            }
            p.setColor(stage==2?0xff71372f:0xff47718a);
            c.drawRect(x+18,350,x+220,354,p);
        }

        if (stage==0) {
            for (float x=(float)Math.floor(left/620f)*620f+60; x<right+300; x+=620) {
                drawMonitor(c,x,92,176,112,state==PLAY && stage==0 && elapsed>9.0f);
                drawConsole(c,x-40,320,0);
                drawConsole(c,x+150,328,1);
            }
            // The recognizable blue technical diagram monitor from the clip.
            drawDiagramScreen(c, left+viewW*0.42f, 76, 195, 120);
        } else if (stage==1) {
            for(float x=(float)Math.floor(left/210f)*210f; x<right+210; x+=210) {
                drawServerRack(c,x+15,140,126,205);
                drawServerRack(c,x+150,140,42,205);
            }
            drawDiagramScreen(c,left+viewW*0.56f,82,150,92);
        } else {
            drawReactor(c,left+viewW*0.63f,245);
            for(float x=(float)Math.floor(left/330f)*330f; x<right+330; x+=330) {
                drawConsole(c,x+30,330,2);
                drawFire(c,x+225,430,0.65f);
            }
        }

        // Floor, glowing perspective seams, and scattered floor lights.
        p.setColor(0xff111c29); c.drawRect(left,FLOOR,right,H,p);
        p.setColor(stage==2?0xff572c2c:0xff29485d); c.drawRect(left,FLOOR,right,FLOOR+7,p);
        p.setColor(stage==2?0xff6e3a32:0xff3d6c80);
        for(float x=(float)Math.floor(left/120f)*120f; x<right+120; x+=120) {
            p.setStrokeWidth(1.5f); c.drawLine(x,FLOOR+8,x-45,H,p);
            p.setColor(0xff263c50); c.drawRect(x+18,FLOOR+28,x+45,FLOOR+31,p);
            p.setColor(stage==2?0xff6e3a32:0xff3d6c80);
        }
        p.setColor(0xff0a121d); c.drawRect(left,H-9,right,H,p);
    }

    private void drawTerminal(Canvas c,float x,float y,float terminalScale,boolean warning) {
        c.save();
        c.translate(x,y);
        c.scale(terminalScale,terminalScale);
        drawMonitor(c,-86,0,172,112,warning);
        p.setColor(0xff344b5e);
        c.drawRoundRect(-31,112,31,158,5,5,p);
        p.setColor(0xff182838);
        c.drawRoundRect(-76,154,76,168,5,5,p);
        p.setColor(0xff5d7789);
        c.drawRect(-60,157,60,161,p);
        c.restore();
    }

    private void drawMonitor(Canvas c,float x,float y,float w,float h,boolean warning) {
        p.setColor(0xff101722); c.drawRoundRect(x,y,x+w,y+h,8,8,p);
        p.setColor(0xff526879); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
        c.drawRoundRect(x+3,y+3,x+w-3,y+h-3,7,7,p); p.setStyle(Paint.Style.FILL);
        p.setColor(warning?0xff4c151c:0xff102f50); c.drawRect(x+10,y+10,x+w-10,y+h-15,p);
        if(warning) {
            drawText(c,"ALERT",x+w/2,y+44,24,0xffff5d55,true,Paint.Align.CENTER);
            drawText(c,"SIGNAL LOST",x+w/2,y+70,10,0xffffc1a8,true,Paint.Align.CENTER);
        } else {
            p.setColor(0xff36d68a); p.setStrokeWidth(2);
            for(int i=0;i<5;i++) {
                float yy=y+24+i*12;
                c.drawLine(x+19,yy,x+42+(i%3)*13,yy,p);
                c.drawLine(x+w-45,yy,x+w-20,yy,p);
            }
            p.setColor(0xff61b6ff);
            c.drawCircle(x+w*0.58f,y+h*0.45f,18,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f);
            c.drawCircle(x+w*0.58f,y+h*0.45f,30,p); p.setStyle(Paint.Style.FILL);
        }
        p.setColor(0xff31495b); c.drawRect(x+w*0.45f,y+h,x+w*0.55f,y+h+16,p);
    }

    private void drawDiagramScreen(Canvas c,float x,float y,float w,float h) {
        p.setColor(0xff0c1c31); c.drawRoundRect(x,y,x+w,y+h,6,6,p);
        p.setColor(0xff395c78); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
        c.drawRoundRect(x+3,y+3,x+w-3,y+h-3,5,5,p); p.setStyle(Paint.Style.FILL);
        p.setColor(0xff173e62); c.drawRect(x+8,y+8,x+w-8,y+h-8,p);
        p.setColor(0xff6ab6f1); p.setStrokeWidth(1.5f);
        for(int i=0;i<6;i++) {
            float xx=x+22+i*25, yy=y+25+(float)Math.sin(i*1.7+elapsed)*17;
            c.drawCircle(xx,yy,4,p);
            if(i>0) c.drawLine(xx-25,y+25+(float)Math.sin((i-1)*1.7+elapsed)*17,xx,yy,p);
        }
        p.setColor(0xffabdcff);
        c.drawCircle(x+w*0.75f,y+h*0.68f,8,p);
        c.drawCircle(x+w*0.48f,y+h*0.42f,11,p);
        p.setColor(0xff24547a);
        for(int i=0;i<4;i++) c.drawLine(x+18,y+h-18-i*5,x+w-20,y+h-18-i*5,p);
    }

    private void drawConsole(Canvas c,float x,float y,int variant) {
        p.setColor(0xff101a25); c.drawRoundRect(x,y,x+152,y+112,8,8,p);
        p.setShader(new LinearGradient(x,y,x,y+110,0xff556a79,0xff1a2938,Shader.TileMode.CLAMP));
        c.drawRoundRect(x+4,y+4,x+148,y+108,7,7,p); p.setShader(null);
        p.setColor(variant==2?0xff7d3129:0xff132c3b);
        c.drawRoundRect(x+13,y+12,x+139,y+64,4,4,p);
        p.setColor(variant==2?0xffff6d48:0xff49d77e);
        for(int i=0;i<4;i++) {
            float xx=x+23+i*27;
            c.drawRoundRect(xx,y+23,xx+17,y+49,3,3,p);
            p.setColor(variant==2?0xffffa14d:0xff93ffb3);
            c.drawRect(xx+4,y+28,xx+13,y+32+(i%2)*8,p);
            p.setColor(variant==2?0xffff6d48:0xff49d77e);
        }
        p.setColor(0xff879aa7);
        for(int i=0;i<6;i++) c.drawCircle(x+22+i*21,y+83,4,p);
        p.setColor(0xff293a49); c.drawRect(x+18,y+96,x+134,y+101,p);
    }

    private void drawServerRack(Canvas c,float x,float y,float w,float h) {
        p.setColor(0xff080e18); c.drawRoundRect(x,y,x+w,y+h,5,5,p);
        p.setColor(0xff26394c); c.drawRoundRect(x+4,y+4,x+w-4,y+h-4,4,4,p);
        for(int i=0;i<6;i++) {
            float yy=y+14+i*29;
            p.setColor(0xff0d1d2b); c.drawRect(x+10,yy,x+w-10,yy+22,p);
            p.setColor(i%2==0?0xff31d99b:0xff329de2);
            c.drawRect(x+17,yy+7,x+Math.min(w-15,37),yy+11,p);
            p.setColor(0xff5d7287);
            for(int k=0;k<Math.max(1,(int)(w/14));k++) c.drawCircle(x+w-15-k*9,yy+12,2,p);
        }
    }

    private void drawReactor(Canvas c,float x,float y) {
        float r=92+(float)Math.sin(firePulse)*5;
        p.setColor(0x333e9eff); c.drawCircle(x,y,r+28,p);
        p.setColor(0xff101824); c.drawCircle(x,y,r+14,p);
        p.setColor(0xff263d55); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(9);
        c.drawCircle(x,y,r,p); p.setStyle(Paint.Style.FILL);
        p.setColor(0xffff6c32); c.drawCircle(x,y,r*0.68f,p);
        p.setColor(0xffffc05d); c.drawCircle(x,y,r*0.38f,p);
        p.setColor(0xffffe7a5); c.drawCircle(x,y,r*0.15f,p);
        p.setColor(0xff6d3c36); c.drawRoundRect(x-r-42,y-10,x-r+4,y+10,5,5,p);
        c.drawRoundRect(x+r-4,y-10,x+r+42,y+10,5,5,p);
    }

    private void drawFire(Canvas c,float x,float base,float size) {
        for(int i=0;i<4;i++) {
            float h=(35+(float)Math.sin(firePulse+i*2.2f)*15+i*11)*size;
            Path flame=new Path();
            flame.moveTo(x-17*size,base);
            flame.cubicTo(x-26*size,base-h*.45f,x-3*size,base-h*.75f,x,base-h);
            flame.cubicTo(x+19*size,base-h*.65f,x+20*size,base-h*.25f,x+17*size,base);
            flame.close();
            p.setColor(i%2==0?0xffff5b2e:0xffffb13b); c.drawPath(flame,p);
        }
    }

    private void drawEnemy(Canvas c,Enemy e) {
        if(e.boss) {
            p.setColor(0x553b0e13); c.drawCircle(e.x,FLOOR-64,72+(float)Math.sin(e.anim)*5,p);
            drawFire(c,e.x,FLOOR-7,1.0f);
            drawStickman(c,e.x,FLOOR,0xff080a10,e.anim,playerX<e.x?-1:1,false,1.36f,e.hitFlash>0);
            p.setColor(0xffff4d3e); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
            c.drawCircle(e.x,FLOOR-72,31+(float)Math.sin(e.anim*2)*4,p); p.setStyle(Paint.Style.FILL);
        } else {
            if(e.hitFlash>0) { p.setColor(0x77ff4c54); c.drawCircle(e.x,FLOOR-57,53,p); }
            drawStickman(c,e.x,FLOOR,0xff10121b,e.anim,playerX<e.x?-1:1,false,0.95f,e.hitFlash>0);
            p.setColor(0xffb64047); c.drawCircle(e.x,FLOOR-73,4,p);
        }
    }

    private void drawStickman(Canvas c,float x,float footY,int color,float anim,int facing,
                              boolean attacking,float size,boolean glow) {
        c.save();
        c.translate(x,footY);
        c.scale(size,size);
        if(glow) { p.setColor(0x5538cfff); c.drawCircle(0,-46,61,p); }
        float walk=(float)Math.sin(anim)*0.55f;
        float shoulderY=-43, hipY=-13;
        p.setColor(color); p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(10.5f);
        c.drawLine(0,-51,0,hipY,p);
        c.drawCircle(0,-73,20,p);
        // Arms are animated independently so the figures don't look like rigid icons.
        float nearX=22*facing;
        if(attacking) {
            c.drawLine(0,shoulderY,nearX+42,-50,p);
            c.drawLine(nearX+42,-50,nearX+69,-58,p);
            c.drawLine(0,shoulderY,-24*facing,-20,p);
        } else {
            c.drawLine(0,shoulderY,nearX+12*walk,-24-7*Math.abs(walk),p);
            c.drawLine(nearX+12*walk,-24-7*Math.abs(walk),nearX+23*walk,-8,p);
            c.drawLine(0,shoulderY,-nearX-12*walk,-24+7*Math.abs(walk),p);
            c.drawLine(-nearX-12*walk,-24+7*Math.abs(walk),-nearX-23*walk,-8,p);
        }
        c.drawLine(0,hipY,14+22*walk,-2,p);
        c.drawLine(14+22*walk,-2,20+32*walk,0,p);
        c.drawLine(0,hipY,-14-22*walk,-2,p);
        c.drawLine(-14-22*walk,-2,-20-32*walk,0,p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    private void drawOrb(Canvas c,Orb o) {
        p.setColor(o.color); p.setShadowLayer(14,0,0,o.color);
        c.drawCircle(o.x,o.y,o.hostile?10:12,p); p.clearShadowLayer();
        p.setColor(0x99ffffff); c.drawCircle(o.x-3,o.y-4,3,p);
    }

    private void drawParticle(Canvas c,Particle a) {
        int alpha=(int)(255*Math.max(0,Math.min(1,a.life/a.maxLife)));
        p.setColor((alpha<<24)|(a.color&0x00ffffff));
        c.drawCircle(a.x,a.y,a.size,p);
    }

    private void drawBar(Canvas c,float x,float y,float w,float h,float ratio,int color,String label) {
        p.setColor(0xff253648); c.drawRoundRect(x,y,x+w,y+h,h/2,h/2,p);
        p.setColor(color); c.drawRoundRect(x,y,x+w*Math.max(0,Math.min(1,ratio)),y+h,h/2,h/2,p);
        if(label.length()>0) drawText(c,label,x+w+9,y+h,9,0xffb7c9dc,true,Paint.Align.LEFT);
    }

    private void drawControl(Canvas c,float x,float y,float r,String label,boolean pressed) {
        p.setColor(pressed?0xc93ec4ee:0x9b0a1422); c.drawCircle(x,y,r,p);
        p.setColor(pressed?0xffeaffff:0xffb8d2e8);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f); c.drawCircle(x,y,r,p); p.setStyle(Paint.Style.FILL);
        drawText(c,label,x,y+ (label.length()>2?5:9),label.length()>2?11:24,
                0xffffffff,true,Paint.Align.CENTER);
    }

    private void drawButton(Canvas c,float x,float y,String label,int color) {
        float w=Math.max(156,label.length()*10.3f+38);
        p.setColor(0x66000000); c.drawRoundRect(x-w/2+3,y-24+4,x+w/2+3,y+24+4,15,15,p);
        p.setShader(new LinearGradient(x-w/2,y-24,x+w/2,y+24,color,0xff12628a,Shader.TileMode.CLAMP));
        c.drawRoundRect(x-w/2,y-24,x+w/2,y+24,15,15,p); p.setShader(null);
        p.setColor(0x99ffffff); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f);
        c.drawRoundRect(x-w/2,y-24,x+w/2,y+24,15,15,p); p.setStyle(Paint.Style.FILL);
        drawText(c,label,x,y+6,15,0xffffffff,true,Paint.Align.CENTER);
    }

    private void drawText(Canvas c,String text,float x,float y,float size,int color,
                          boolean bold,Paint.Align align) {
        p.setStyle(Paint.Style.FILL); p.setShader(null);
        p.setColor(color);
        p.setTypeface(Typeface.create("sans-serif-condensed",bold?Typeface.BOLD:Typeface.NORMAL));
        p.setTextAlign(align); p.setTextSize(size);
        p.setShadowLayer(2.5f,1.3f,1.5f,0x99000000);
        c.drawText(text,x,y,p);
        p.clearShadowLayer();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float x = event.getX() / Math.max(0.1f,scale);
        float y = event.getY() / Math.max(0.1f,scale);

        if (action == MotionEvent.ACTION_DOWN) {
            if (state == TITLE) {
                float center=viewW*0.5f;
                if (y >= 370 && y <= 432) {
                    float start=center-123f;
                    int pick=Math.round((x-start)/82f);
                    selectedHero=Math.max(0,Math.min(3,pick));
                } else if (y > 430 || y < 360) {
                    startGame();
                }
                invalidate(); performClick(); return true;
            }
            if (state == INTRO) {
                startStage(0); state=PLAY; invalidate(); performClick(); return true;
            }
            if (state == WIN || state == GAME_OVER) {
                startGame(); invalidate(); performClick(); return true;
            }
            if (state == PAUSE) {
                state=PLAY; invalidate(); performClick(); return true;
            }
            if (state == PLAY && x > viewW-86 && y < 78) {
                state=PAUSE; invalidate(); performClick(); return true;
            }
        }

        if (state == PLAY) {
            boolean wasJump=jumpPressed, wasAttack=attackPressed, wasSpecial=specialPressed;
            if (action == MotionEvent.ACTION_CANCEL) {
                leftPressed=rightPressed=jumpPressed=attackPressed=specialPressed=false;
            } else {
                leftPressed=rightPressed=jumpPressed=attackPressed=specialPressed=false;
                int skip = (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP)
                        ? event.getActionIndex() : -1;
                for (int i=0;i<event.getPointerCount();i++) {
                    if(i==skip) continue;
                    float px=event.getX(i)/Math.max(0.1f,scale);
                    float py=event.getY(i)/Math.max(0.1f,scale);
                    if(py>400 && px<205) {
                        if(px<111) leftPressed=true; else rightPressed=true;
                    } else if(py>400 && px>viewW-290) {
                        if(px<viewW-202) jumpPressed=true;
                        else if(px<viewW-108) attackPressed=true;
                        else specialPressed=true;
                    }
                }
            }
            if (jumpPressed && !wasJump && playerY >= FLOOR-0.1f) playerVY=-570f;
            if (attackPressed && !wasAttack) performAttack();
            if (specialPressed && !wasSpecial) performSpecial();
            oldJump=jumpPressed; oldAttack=attackPressed; oldSpecial=specialPressed;
            invalidate();
        }
        if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) performClick();
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
