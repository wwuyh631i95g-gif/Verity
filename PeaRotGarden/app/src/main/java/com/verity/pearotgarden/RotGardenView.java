package com.verity.pearotgarden;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** A self-contained, original lane-defense prototype. All art is drawn locally with Canvas. */
public final class RotGardenView extends View {
    private static final float VW = 960f, VH = 540f;
    private static final int MENU = 0, PLAYING = 1, WIN = 2, LOSE = 3, HELP = 4;
    private static final int SUN_BLOOM = 0, PEA_SPROUT = 1, SPORE_CAP = 2, ROOT_KEEPER = 3;
    private static final int ROWS = 5, COLS = 9;
    private static final float BOARD_X = 108f, BOARD_Y = 145f, CELL_W = 92f, CELL_H = 72f;
    private static final float BOARD_RIGHT = BOARD_X + CELL_W * COLS;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random(73491L);
    private final Plant[][] plants = new Plant[ROWS][COLS];
    private final List<Shot> shots = new ArrayList<>();
    private final List<Foe> foes = new ArrayList<>();
    private final List<RotGlob> globs = new ArrayList<>();
    private final List<Sun> suns = new ArrayList<>();
    private final List<Pulse> pulses = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private int state = MENU, selectedPlant = PEA_SPROUT;
    private boolean shovelSelected = false, running = false;
    private int sun = 150, lives = 3;
    private float bossHp = 1250f, bossX = 790f, gameTime = 0f;
    private final float bossMaxHp = 1250f;
    private float enemyTimer = 4.5f, bossGlobTimer = 5f, parasiteTimer = 10f;
    private float slamTimer = 17f, ambientSunTimer = 6f, screenFlash = 0f, messageTimer = 0f;
    private String message = "Посади ростки и останови гнездо!";
    private long lastFrameNanos = 0L;
    private float scale = 1f, offsetX = 0f, offsetY = 0f;
    private final Runnable frameTask = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long now = System.nanoTime();
            float dt = lastFrameNanos == 0L ? 0.016f : (now - lastFrameNanos) / 1_000_000_000f;
            lastFrameNanos = now;
            update(Math.min(0.04f, Math.max(0f, dt)));
            invalidate();
            postDelayed(this, 16L);
        }
    };

    public RotGardenView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setFocusable(true);
    }

    public void resumeGame() {
        if (running) return;
        running = true;
        lastFrameNanos = 0L;
        removeCallbacks(frameTask);
        post(frameTask);
    }

    public void pauseGame() {
        running = false;
        removeCallbacks(frameTask);
        lastFrameNanos = 0L;
    }

    public boolean returnToMenu() {
        if (state == PLAYING || state == HELP || state == WIN || state == LOSE) {
            state = MENU;
            invalidate();
            return true;
        }
        return false;
    }

    private void startGame() {
        for (int r = 0; r < ROWS; r++) for (int col = 0; col < COLS; col++) plants[r][col] = null;
        shots.clear(); foes.clear(); globs.clear(); suns.clear(); pulses.clear(); particles.clear();
        selectedPlant = PEA_SPROUT; shovelSelected = false;
        sun = 150; lives = 3; bossHp = bossMaxHp; bossX = 790f; gameTime = 0f;
        enemyTimer = 4.5f; bossGlobTimer = 5f; parasiteTimer = 10f;
        slamTimer = 17f; ambientSunTimer = 6f;
        message = "Коснись карточки, затем свободной клетки";
        messageTimer = 4f; state = PLAYING;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF111827);
        float sx = getWidth() / VW, sy = getHeight() / VH;
        scale = Math.min(sx, sy);
        offsetX = (getWidth() - VW * scale) * 0.5f;
        offsetY = (getHeight() - VH * scale) * 0.5f;
        canvas.save(); canvas.translate(offsetX, offsetY); canvas.scale(scale, scale);
        drawBackdrop(canvas);
        if (state == MENU) drawMenu(canvas);
        else if (state == HELP) drawHelp(canvas);
        else {
            drawBoard(canvas); drawPlants(canvas); drawSuns(canvas); drawShots(canvas);
            drawFoes(canvas); drawBoss(canvas); drawGlobs(canvas); drawParticles(canvas); drawHud(canvas);
            if (state == WIN) drawEndOverlay(canvas, true);
            if (state == LOSE) drawEndOverlay(canvas, false);
        }
        canvas.restore();
    }

    private void drawBackdrop(Canvas c) {
        p.setShader(new LinearGradient(0, 0, 0, VH,
                new int[]{0xFF101A3A, 0xFF202A50, 0xFF243C45}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, VW, VH, p); p.setShader(null);
        p.setColor(0x55D4E8FF); c.drawCircle(850, 68, 34, p);
        p.setColor(0xFFE7E6C6); c.drawCircle(842, 60, 25, p);
        for (int i = 0; i < 38; i++) {
            float x = (i * 173f + 41f) % VW, y = (i * 61f + 17f) % 126f;
            p.setColor(i % 3 == 0 ? 0xAFFFFFFF : 0x55D7E5F5);
            c.drawCircle(x, y, i % 4 == 0 ? 1.8f : 1f, p);
        }
        p.setColor(0xFF24243D); c.drawRect(0, 105, VW, 143, p);
        p.setColor(0xFF55516B); c.drawRect(0, 112, VW, 119, p);
        p.setColor(0xFF3B3855); c.drawRect(0, 132, VW, 139, p);
        for (int i = 0; i < 19; i++) {
            float x = i * 54f - 10f;
            Path stake = new Path(); stake.moveTo(x, 145); stake.lineTo(x + 4, 28 + (i % 4) * 9);
            stake.quadTo(x + 22, 6 + (i % 3) * 10, x + 40, 30 + (i % 4) * 8);
            stake.lineTo(x + 44, 145); stake.close();
            p.setColor(i % 2 == 0 ? 0xFF393653 : 0xFF47405E); c.drawPath(stake, p);
            p.setColor(0xFF6D6583); p.setStrokeWidth(2); c.drawLine(x + 7, 42, x + 8, 136, p);
        }
        p.setColor(0xFF182C35);
        for (int i = 0; i < 12; i++) {
            float x = i * 88f + 10; c.drawOval(x, 112 + (i % 3) * 4, x + 72, 160, p);
        }
    }

    private void drawMenu(Canvas c) {
        drawGardenPatch(c, 86, 212, 788, 250);
        drawBossCreature(c, 650, 337, 1.1f, 0.6f);
        drawMenuSprout(c, 245, 372); drawMenuSprout(c, 350, 392); drawMenuSprout(c, 440, 363);
        drawCardPanel(c, 290, 130, 380, 72);
        text(c, "ГНИЛОЕ ГНЕЗДО", 480, 164, 32, 0xFFF2F1CC, true, Paint.Align.CENTER);
        text(c, "САД ОБОРОНЫ", 480, 193, 17, 0xFFB8DB91, true, Paint.Align.CENTER);
        drawButton(c, 355, 410, 250, 64, "ИГРАТЬ", 0xFF537F45);
        drawButton(c, 390, 482, 180, 39, "КАК ИГРАТЬ", 0xFF46536E);
        text(c, "ФАНАТСКАЯ АВТОРСКАЯ ВЕРСИЯ • V1.0", 480, 528, 10, 0x99E3E6E0, false, Paint.Align.CENTER);
        text(c, "Босс: 1250 HP  •  паразиты  •  плевки спор", 480, 236, 16, 0xFFE7D7B3, true, Paint.Align.CENTER);
    }

    private void drawHelp(Canvas c) {
        drawGardenPatch(c, 45, 80, 870, 415);
        drawCardPanel(c, 145, 86, 670, 367);
        text(c, "КАК ИГРАТЬ", 480, 132, 30, 0xFFF4EBCB, true, Paint.Align.CENTER);
        text(c, "1. Выбери росток в карточках сверху.", 205, 190, 19, 0xFFE5EBD7, false, Paint.Align.LEFT);
        text(c, "2. Коснись свободной клетки газона, чтобы посадить его.", 205, 230, 17, 0xFFE5EBD7, false, Paint.Align.LEFT);
        text(c, "3. Подсолнухи создают солнце. Коснись солнца, чтобы собрать его.", 205, 270, 17, 0xFFE5EBD7, false, Paint.Align.LEFT);
        text(c, "4. Горохострелы и спорники атакуют врагов в своей линии.", 205, 310, 17, 0xFFE5EBD7, false, Paint.Align.LEFT);
        text(c, "5. Корневик лечит соседние растения. Лопата убирает растение.", 205, 350, 17, 0xFFE5EBD7, false, Paint.Align.LEFT);
        text(c, "Берегись гнилого гнезда: оно плюётся слизью и выпускает червячков!", 205, 392, 15, 0xFFE4B58E, true, Paint.Align.LEFT);
        drawButton(c, 390, 426, 180, 48, "НАЗАД", 0xFF537F45);
    }

    private void drawBoard(Canvas c) {
        drawGardenPatch(c, BOARD_X - 15, BOARD_Y - 10, CELL_W * COLS + 20, CELL_H * ROWS + 18);
        for (int r = 0; r < ROWS; r++) for (int col = 0; col < COLS; col++) {
            float x = BOARD_X + col * CELL_W, y = BOARD_Y + r * CELL_H;
            p.setColor(((r + col) & 1) == 0 ? 0x2437A65A : 0x244A9B58);
            c.drawRoundRect(x + 1, y + 1, x + CELL_W - 2, y + CELL_H - 2, 8, 8, p);
            p.setColor(0x2A0A2630); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.3f);
            c.drawRoundRect(x + 1, y + 1, x + CELL_W - 2, y + CELL_H - 2, 8, 8, p); p.setStyle(Paint.Style.FILL);
            if ((r * 11 + col * 7) % 9 == 0) {
                p.setColor(0x6683B96C); c.drawCircle(x + 18 + (col % 3) * 10, y + 18 + (r % 2) * 24, 2.2f, p);
            }
        }
        p.setColor(0xFF4A4D67); c.drawRoundRect(22, 250, 77, 302, 15, 15, p);
        c.drawRoundRect(45, 215, 72, 270, 12, 12, p);
        p.setColor(0xFF77768A); c.drawRect(57, 224, 61, 260, p);
        text(c, "Ночная лужайка", 115, 137, 11, 0xBFE1E4D2, false, Paint.Align.LEFT);
    }

    private void drawGardenPatch(Canvas c, float x, float y, float w, float h) {
        p.setShader(new LinearGradient(x, y, x + w, y + h,
                new int[]{0xFF1E684D, 0xFF174E43, 0xFF143D3C}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(x, y, x + w, y + h, 22, 22, p); p.setShader(null);
        p.setColor(0x3322B56C); c.drawRoundRect(x + 7, y + 7, x + w - 7, y + h - 7, 18, 18, p);
        for (int i = 0; i < 50; i++) {
            float xx = x + ((i * 97f + 21f) % Math.max(1f, w - 20));
            float yy = y + ((i * 53f + 17f) % Math.max(1f, h - 20));
            p.setColor(i % 2 == 0 ? 0x22C5EA94 : 0x22318F62); c.drawOval(xx, yy, xx + 11, yy + 3, p);
        }
        p.setColor(0x2279D18D); p.setStrokeWidth(2); p.setStyle(Paint.Style.STROKE);
        c.drawRoundRect(x, y, x + w, y + h, 22, 22, p); p.setStyle(Paint.Style.FILL);
    }

    private void drawHud(Canvas c) {
        drawCardPanel(c, 12, 11, 415, 119);
        String[] names = {"Солнце", "Горох", "Споры", "Корень"}; int[] costs = {25, 50, 70, 85};
        for (int i = 0; i < 4; i++) {
            float x = 20 + i * 100; boolean chosen = !shovelSelected && selectedPlant == i;
            p.setColor(chosen ? 0xFFE2C979 : 0xFF5C6656); c.drawRoundRect(x, 20, x + 92, 119, 10, 10, p);
            p.setColor(chosen ? 0xFF66512D : 0xFF303A35); c.drawRoundRect(x + 3, 23, x + 89, 116, 8, 8, p);
            drawPlantIcon(c, i, x + 45, 66, 0.45f);
            text(c, names[i], x + 46, 99, 12, 0xFFF3F0D8, true, Paint.Align.CENTER);
            text(c, String.valueOf(costs[i]), x + 46, 113, 10, sun >= costs[i] ? 0xFFFFE37E : 0xFFDD887E, true, Paint.Align.CENTER);
        }
        drawCardPanel(c, 437, 22, 88, 85); drawSun(c, 480, 48, 0.55f);
        text(c, String.valueOf(sun), 480, 91, 23, 0xFFFFED9B, true, Paint.Align.CENTER);
        p.setColor(shovelSelected ? 0xFFB97A49 : 0xFF4B5B57); c.drawRoundRect(535, 22, 601, 107, 12, 12, p);
        drawShovel(c, 568, 53); text(c, "ЛОПАТА", 568, 92, 10, 0xFFF2E9D1, true, Paint.Align.CENTER);
        text(c, "ГНИЛОЕ ГНЕЗДО ГОРОХА", 626, 20, 13, 0xFFFFD6B0, true, Paint.Align.LEFT);
        p.setColor(0xFF292833); c.drawRoundRect(626, 29, 944, 56, 10, 10, p);
        float fraction = Math.max(0f, bossHp / bossMaxHp);
        p.setShader(new LinearGradient(626, 0, 944, 0, new int[]{0xFF7C332E, 0xFFB74E42, 0xFFDB9655}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(629, 32, 629 + 312 * fraction, 53, 8, 8, p); p.setShader(null);
        text(c, Math.max(0, (int)bossHp) + " / " + (int)bossMaxHp + " HP", 785, 48, 12, 0xFFFFFFFF, true, Paint.Align.CENTER);
        text(c, "ЖИЗНИ: " + lives, 626, 82, 15, 0xFFE6E9D7, true, Paint.Align.LEFT);
        text(c, "ВРЕМЯ " + (int)gameTime + "с", 944, 82, 13, 0xFFC9D7B7, true, Paint.Align.RIGHT);
        if (messageTimer > 0) {
            p.setColor(0xB51A2730); c.drawRoundRect(270, 505, 690, 535, 12, 12, p);
            text(c, message, 480, 526, 13, 0xFFF4EDCF, true, Paint.Align.CENTER);
        } else text(c, "Выбери росток → коснись клетки", 480, 528, 11, 0xAADDFFCC, false, Paint.Align.CENTER);
    }

    private void drawPlants(Canvas c) {
        for (int r=0;r<ROWS;r++) for (int col=0;col<COLS;col++) {
            Plant plant=plants[r][col];
            if (plant != null) {
                float x=cellCenterX(col), y=cellCenterY(r); drawPlant(c,plant,x,y);
                if (plant.hp < plant.maxHp*0.55f) {
                    p.setColor(0xFF332A26); c.drawRoundRect(x-24,y+25,x+24,y+31,3,3,p);
                    p.setColor(0xFFE59B55); c.drawRoundRect(x-22,y+27,x-22+44*plant.hp/plant.maxHp,y+29,2,2,p);
                }
            }
        }
    }

    private void drawPlant(Canvas c, Plant plant, float x, float y) {
        float bob=(float)Math.sin(gameTime*2.4f+plant.phase)*2.5f;
        p.setColor(0x5530201B); c.drawOval(x-29,y+23,x+31,y+37,p);
        p.setColor(0xFF3F9250); Path leaf=new Path();
        leaf.moveTo(x,y+22); leaf.quadTo(x-50,y+1,x-37,y+25); leaf.quadTo(x-18,y+33,x,y+22); leaf.close(); c.drawPath(leaf,p);
        leaf.reset(); leaf.moveTo(x,y+22); leaf.quadTo(x+52,y-1,x+39,y+25); leaf.quadTo(x+17,y+33,x,y+22); leaf.close(); c.drawPath(leaf,p);
        if (plant.type==SUN_BLOOM) {
            p.setColor(0xFF5EAB50); c.drawRoundRect(x-5,y-8+bob,x+5,y+28,5,5,p);
            for(int i=0;i<12;i++){double a=Math.PI*2*i/12;p.setColor(0xFFE8B94A);c.drawCircle(x+(float)Math.cos(a)*22,y-20+bob+(float)Math.sin(a)*22,8,p);}
            p.setColor(0xFFFFD85A);c.drawCircle(x,y-20+bob,20,p);
            p.setColor(0xFF744B28);c.drawCircle(x-6,y-22+bob,2.4f,p);c.drawCircle(x+6,y-22+bob,2.4f,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0xFF8F5A2A);c.drawArc(x-7,y-18+bob,x+7,y-6+bob,15,150,false,p);p.setStyle(Paint.Style.FILL);
        } else if (plant.type==PEA_SPROUT) {
            p.setColor(0xFF2D7C48);c.drawRoundRect(x-5,y-14+bob,x+5,y+29,5,5,p);
            p.setShader(new LinearGradient(x-22,y-40+bob,x+22,y+2+bob,new int[]{0xFF9FCF68,0xFF4C9A50,0xFF28613E},null,Shader.TileMode.CLAMP));
            c.drawOval(x-27,y-46+bob,x+24,y+8+bob,p);p.setShader(null);
            p.setColor(0xFF22553A);c.drawOval(x+11,y-32+bob,x+31,y-13+bob,p);
            p.setColor(0xFF172F2A);c.drawCircle(x+22,y-22+bob,4,p);
            p.setColor(0xFFF2EBC9);c.drawCircle(x-7,y-24+bob,4,p);
            p.setColor(0xFF202D27);c.drawCircle(x-7,y-24+bob,1.7f,p);
        } else if (plant.type==SPORE_CAP) {
            p.setColor(0xFFB4D17D);c.drawRoundRect(x-6,y-3+bob,x+7,y+27,6,6,p);
            p.setShader(new LinearGradient(x-32,y-45+bob,x+22,y+5+bob,new int[]{0xFFD98CCC,0xFF8D4E9D,0xFF563B78},null,Shader.TileMode.CLAMP));
            c.drawOval(x-32,y-42+bob,x+31,y-2+bob,p);p.setShader(null);
            p.setColor(0xFF57365F);c.drawCircle(x-14,y-24+bob,5,p);c.drawCircle(x+10,y-31+bob,4,p);
            p.setColor(0xFFFFEACF);c.drawCircle(x-8,y+2+bob,3.2f,p);c.drawCircle(x+8,y+2+bob,3.2f,p);
        } else {
            p.setColor(0xFF805B3B);Path trunk=new Path();trunk.moveTo(x-13,y+22);trunk.quadTo(x-21,y-7,x-4,y-26+bob);
            trunk.quadTo(x+5,y-38+bob,x+12,y-11);trunk.quadTo(x+25,y+8,x+16,y+25);trunk.close();c.drawPath(trunk,p);
            p.setColor(0xFFB3A66B);c.drawCircle(x-5,y-12+bob,11,p);
            p.setColor(0xFF2E573A);c.drawCircle(x-5,y-12+bob,7,p);
            p.setColor(0xFF9CCB78);c.drawCircle(x-7,y-14+bob,2.5f,p);
            p.setColor(0xFF508D4E);c.drawOval(x-31,y-25+bob,x-6,y-7+bob,p);c.drawOval(x+3,y-21+bob,x+30,y-2+bob,p);
        }
    }

    private void drawPlantIcon(Canvas c,int type,float x,float y,float s) {
        c.save();c.translate(x,y);c.scale(s,s);
        if(type==SUN_BLOOM){for(int i=0;i<10;i++){double a=Math.PI*2*i/10;p.setColor(0xFFE9B84C);c.drawCircle((float)Math.cos(a)*20,(float)Math.sin(a)*20,8,p);}p.setColor(0xFFFFD85B);c.drawCircle(0,0,17,p);}
        else if(type==PEA_SPROUT){p.setColor(0xFF4E9A50);c.drawOval(-22,-19,22,21,p);p.setColor(0xFF234A35);c.drawCircle(15,-3,5,p);}
        else if(type==SPORE_CAP){p.setColor(0xFFB6CE83);c.drawRoundRect(-8,-4,8,25,6,6,p);p.setColor(0xFF985AA6);c.drawOval(-27,-20,27,4,p);}
        else{p.setColor(0xFF795C3A);c.drawRoundRect(-10,-24,13,23,9,9,p);p.setColor(0xFF8ABD6A);c.drawCircle(-5,-12,12,p);c.drawCircle(12,-9,10,p);}
        c.restore();
    }

    private void drawSuns(Canvas c) { for(Sun s:suns) drawSun(c,s.x,s.y,0.5f*s.scale); }
    private void drawSun(Canvas c,float x,float y,float scale) {
        c.save();c.translate(x,y);c.scale(scale,scale);
        p.setColor(0x66FBE77B);c.drawCircle(0,0,30,p);
        for(int i=0;i<12;i++){double a=Math.PI*2*i/12;p.setColor(0xFFFFD84D);c.drawCircle((float)Math.cos(a)*20,(float)Math.sin(a)*20,7,p);}
        p.setShader(new RadialGradient(0,-3,19,new int[]{0xFFFFF3A3,0xFFFFC93E,0xFFE89322},null,Shader.TileMode.CLAMP));c.drawCircle(0,0,17,p);p.setShader(null);
        p.setColor(0xFFFFF6C8);c.drawCircle(-5,-7,4,p);c.restore();
    }

    private void drawShots(Canvas c) {
        for(Shot s:shots){
            if(s.spores){p.setColor(0x887D54B7);c.drawCircle(s.x,s.y,12,p);p.setColor(0xFFD7A7E7);c.drawCircle(s.x,s.y,6,p);p.setColor(0xFF8859AA);c.drawCircle(s.x-3,s.y-2,2,p);}
            else{p.setColor(0x883BEA7B);c.drawCircle(s.x,s.y,12,p);p.setShader(new RadialGradient(s.x-3,s.y-3,12,new int[]{0xFFD8FF9B,0xFF62D34E,0xFF26834A},null,Shader.TileMode.CLAMP));c.drawCircle(s.x,s.y,8,p);p.setShader(null);}
        }
    }

    private void drawFoes(Canvas c) {
        for(Foe foe:foes){
            if(foe.worm)drawWorm(c,foe.x,foe.y,0.8f);else drawGardenWalker(c,foe.x,foe.y);
            if(foe.hp<foe.maxHp){p.setColor(0xAA20242B);c.drawRoundRect(foe.x-18,foe.y-44,foe.x+18,foe.y-39,3,3,p);p.setColor(0xFFE3A06B);c.drawRoundRect(foe.x-17,foe.y-43,foe.x-17+34*foe.hp/foe.maxHp,foe.y-40,2,2,p);}
        }
    }

    private void drawGardenWalker(Canvas c,float x,float y) {
        float step=(float)Math.sin(gameTime*8+x*0.03f)*4;
        p.setColor(0x5530201B);c.drawOval(x-20,y+18,x+20,y+27,p);
        p.setColor(0xFF353846);c.drawRoundRect(x-13,y+5,x-5,y+26+step,4,4,p);c.drawRoundRect(x+5,y+5,x+13,y+25-step,4,4,p);
        p.setColor(0xFF282C3A);c.drawOval(x-20,y+20+step,x-1,y+29+step,p);c.drawOval(x+1,y+19-step,x+21,y+28-step,p);
        p.setColor(0xFF6B5146);Path coat=new Path();coat.moveTo(x-15,y-20);coat.lineTo(x+13,y-20);coat.lineTo(x+19,y+12);coat.lineTo(x-17,y+12);coat.close();c.drawPath(coat,p);
        p.setColor(0xFF9B7757);c.drawLine(x,y-14,x-4,y+8,p);
        p.setColor(0xFF9AC078);c.drawCircle(x,y-31,16,p);p.setColor(0xFFB6D18A);c.drawCircle(x-7,y-36,5,p);
        p.setColor(0xFFEDE9CB);c.drawCircle(x-6,y-32,5,p);c.drawCircle(x+7,y-32,5,p);
        p.setColor(0xFF1F2C2B);c.drawCircle(x-5,y-32,2.3f,p);c.drawCircle(x+8,y-32,2.3f,p);
        p.setColor(0xFF6C443C);c.drawOval(x-5,y-23,x+7,y-17,p);p.setColor(0xFFE9D9B3);c.drawCircle(x-1,y-21,1.4f,p);c.drawCircle(x+4,y-21,1.4f,p);
        p.setColor(0xFF9AC078);c.drawLine(x-13,y-12,x-22,y+1,p);c.drawLine(x+13,y-12,x+23,y+2,p);
    }

    private void drawBoss(Canvas c) {
        if(bossHp<=0)return;
        float bob=(float)Math.sin(gameTime*1.9f)*4f;
        drawBossCreature(c,bossX,cellCenterY(2)+10+bob,1f,1f);
    }

    /** Original mossy seedpod creature drawn with paths and gradients, not extracted textures. */
    private void drawBossCreature(Canvas c,float x,float y,float s,float opacity) {
        c.save();c.translate(x,y);c.scale(s,s);int a=(int)(255*opacity);
        p.setColor((a<<24)|0x00201816);c.drawOval(-112,52,110,82,p);
        p.setColor((a<<24)|0x005B6338);p.setStrokeWidth(9);p.setStrokeCap(Paint.Cap.ROUND);
        Path root=new Path();root.moveTo(-44,37);root.quadTo(-67,63,-87,67);root.quadTo(-98,70,-101,82);c.drawPath(root,p);
        root.reset();root.moveTo(5,43);root.quadTo(10,67,-4,78);root.quadTo(-11,81,-6,89);c.drawPath(root,p);
        root.reset();root.moveTo(66,31);root.quadTo(85,52,100,54);root.quadTo(111,58,112,72);c.drawPath(root,p);p.setStrokeCap(Paint.Cap.BUTT);
        Path body=new Path();body.moveTo(-104,28);body.quadTo(-126,-10,-91,-45);body.quadTo(-76,-80,-34,-72);
        body.quadTo(-8,-104,31,-72);body.quadTo(83,-82,104,-38);body.quadTo(132,-3,100,40);
        body.quadTo(62,70,4,57);body.quadTo(-53,72,-104,28);body.close();
        p.setShader(new LinearGradient(-65,-75,55,70,new int[]{0xFF9CB46B,0xFF63844D,0xFF354D39},null,Shader.TileMode.CLAMP));c.drawPath(body,p);p.setShader(null);
        p.setColor((a<<24)|0x00624635);c.drawOval(-46,-82,47,-38,p);c.drawOval(24,-77,91,-31,p);
        p.setColor((a<<24)|0x008B6844);c.drawOval(-34,-75,2,-48,p);c.drawOval(35,-70,72,-43,p);
        p.setColor((a<<24)|0x007A9E5A);c.drawOval(-98,-19,-53,25,p);c.drawOval(-10,-60,46,-12,p);c.drawOval(54,-24,103,21,p);
        p.setColor((a<<24)|0x00B1C477);c.drawOval(-83,-24,-64,-7,p);c.drawOval(3,-54,25,-36,p);
        p.setColor((a<<24)|0x00353B2E);c.drawOval(-59,-35,-43,-19,p);c.drawOval(-25,6,-7,22,p);c.drawOval(23,-29,41,-11,p);c.drawOval(65,12,85,27,p);
        p.setColor((a<<24)|0x005C4936);p.setStrokeWidth(3);c.drawLine(-48,-41,-39,-28,p);c.drawLine(-35,-26,-45,-14,p);c.drawLine(18,-41,10,-22,p);c.drawLine(10,-22,23,-8,p);
        p.setColor((a<<24)|0x001B2927);c.drawOval(-107,-10,-57,38,p);p.setColor((a<<24)|0x004C252C);c.drawOval(-98,-4,-67,29,p);
        p.setColor((a<<24)|0x00E47754);c.drawCircle(-78,13,5,p);
        p.setColor((a<<24)|0x00C3D987);c.drawOval(-58,-51,-38,-29,p);p.setColor((a<<24)|0x0025352A);c.drawCircle(-47,-40,5,p);
        p.setColor((a<<24)|0x00F2E6BF);c.drawCircle(-49,-42,2,p);
        for(int i=0;i<3;i++){float bx=24+i*28,by=-75-(i%2)*7;p.setColor((a<<24)|0x005E8B4E);c.drawOval(bx-11,by-8,bx+12,by+10,p);p.setColor((a<<24)|0x00D6BE8B);c.drawCircle(bx+2,by,4,p);p.setColor((a<<24)|0x002B382D);c.drawCircle(bx+3,by,2,p);}
        p.setColor((a<<24)|0x005B673A);
        for(int i=0;i<8;i++){float tx=-58+i*16;Path thorn=new Path();thorn.moveTo(tx,48);thorn.quadTo(tx+3,58,tx+8,65);thorn.quadTo(tx+7,52,tx,48);thorn.close();c.drawPath(thorn,p);}
        c.restore();
    }

    private void drawWorm(Canvas c,float x,float y,float s) {
        c.save();c.translate(x,y);c.scale(s,s);
        for(int i=0;i<5;i++){float xx=i*8,yy=(float)Math.sin(gameTime*9+i*0.8f)*4;p.setColor(i%2==0?0xFF719C50:0xFF4F8247);c.drawCircle(xx,yy,7-i*0.45f,p);}
        p.setColor(0xFF9FC66D);c.drawCircle(34,-2,8,p);p.setColor(0xFF1F342C);c.drawCircle(36,-4,2,p);c.drawCircle(30,-4,2,p);
        p.setColor(0xFFDAE4AF);c.drawCircle(36,-5,0.8f,p);c.restore();
    }

    private void drawGlobs(Canvas c) {
        for(RotGlob g:globs){p.setColor(0xAA5D3C65);c.drawCircle(g.x,g.y,16,p);
            p.setShader(new RadialGradient(g.x-3,g.y-4,15,new int[]{0xFFE8B5C9,0xFF9D658A,0xFF57384E},null,Shader.TileMode.CLAMP));c.drawCircle(g.x,g.y,11,p);p.setShader(null);
            p.setColor(0xFFB6D184);c.drawCircle(g.x-5,g.y-8,2,p);}
    }

    private void drawParticles(Canvas c) {
        for(Particle part:particles){int alpha=Math.max(0,Math.min(255,(int)(255*part.life/part.maxLife)));p.setColor((alpha<<24)|(part.color&0x00FFFFFF));c.drawCircle(part.x,part.y,part.radius,p);}
        for(Pulse pulse:pulses){p.setColor(0x5586C66E);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);c.drawCircle(pulse.x,pulse.y,pulse.radius,p);p.setStyle(Paint.Style.FILL);}
    }

    private void drawEndOverlay(Canvas c,boolean won) {
        p.setColor(0xCC0C1520);c.drawRect(0,0,VW,VH,p);drawCardPanel(c,260,145,440,250);
        text(c,won?"ГНЕЗДО ПОБЕЖДЕНО!":"САД ЗАХВАЧЕН",480,211,29,won?0xFFE4EFAF:0xFFE9B2A0,true,Paint.Align.CENTER);
        text(c,won?"Паразиты отступили. Лужайка спасена.":"Попробуй изменить расстановку ростков.",480,260,16,0xFFEAEBD9,false,Paint.Align.CENTER);
        drawButton(c,360,310,240,56,"ЕЩЁ РАЗ",0xFF537F45);
        text(c,"Коснись, чтобы вернуться в меню",480,430,13,0xFFDFE5D6,false,Paint.Align.CENTER);
    }

    private void drawCardPanel(Canvas c,float x,float y,float w,float h) {
        p.setColor(0xAA111927);c.drawRoundRect(x+4,y+6,x+w+4,y+h+6,16,16,p);
        p.setShader(new LinearGradient(x,y,x,y+h,new int[]{0xEE46516A,0xEE2B3549,0xEE1D2938},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(x,y,x+w,y+h,15,15,p);p.setShader(null);
        p.setColor(0x777D8A9B);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);c.drawRoundRect(x,y,x+w,y+h,15,15,p);p.setStyle(Paint.Style.FILL);
    }

    private void drawButton(Canvas c,float x,float y,float w,float h,String label,int color) {
        p.setColor(0xAA11151B);c.drawRoundRect(x+3,y+5,x+w+3,y+h+5,13,13,p);p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,13,13,p);
        p.setColor(0x66FFFFFF);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawRoundRect(x+2,y+2,x+w-2,y+h-2,11,11,p);p.setStyle(Paint.Style.FILL);
        text(c,label,x+w/2,y+h/2+7,20,0xFFF4F0D8,true,Paint.Align.CENTER);
    }

    private void drawShovel(Canvas c,float x,float y) {
        c.save();c.rotate(-38,x,y);p.setColor(0xFFB9824F);c.drawRoundRect(x-3,y-19,x+3,y+27,3,3,p);
        p.setColor(0xFFDFD4B5);Path blade=new Path();blade.moveTo(x-3,y+19);blade.quadTo(x-20,y+32,x,y+39);blade.quadTo(x+20,y+32,x+3,y+19);blade.close();c.drawPath(blade,p);
        p.setColor(0xFF72513A);c.drawRoundRect(x-9,y-24,x+9,y-16,4,4,p);c.restore();
    }

    private void drawMenuSprout(Canvas c,float x,float y) {
        p.setColor(0x5530201B);c.drawOval(x-22,y+13,x+22,y+22,p);p.setColor(0xFF438D4E);c.drawOval(x-5,y-25,x+5,y+18,p);
        p.setColor(0xFF8FBF60);c.drawCircle(x,y-28,19,p);p.setColor(0xFF244632);c.drawCircle(x+8,y-29,3,p);
        p.setColor(0xFFF4E8C7);c.drawCircle(x-6,y-31,4,p);
    }

    private void text(Canvas c,String value,float x,float y,float size,int color,boolean bold,Paint.Align align) {
        p.setShader(null);p.setColor(color);p.setTextSize(size);p.setTextAlign(align);
        p.setTypeface(bold?Typeface.create("sans-serif-condensed",Typeface.BOLD):Typeface.create("sans-serif",Typeface.NORMAL));
        p.setStyle(Paint.Style.FILL);p.clearShadowLayer();c.drawText(value,x,y,p);
    }

    private void update(float dt) {
        if(state!=PLAYING||dt<=0)return;
        gameTime+=dt;if(messageTimer>0)messageTimer-=dt;if(screenFlash>0)screenFlash-=dt;
        bossX=Math.max(585f,bossX-2f*dt);
        enemyTimer-=dt;
        if(enemyTimer<=0){int row=random.nextInt(ROWS);if(row==2)row=(row+2)%ROWS;foes.add(new Foe(BOARD_RIGHT+24,cellCenterY(row),row,false,78,24+random.nextInt(9)));enemyTimer=Math.max(3.2f,7.2f-gameTime*0.035f);}
        ambientSunTimer-=dt;
        if(ambientSunTimer<=0){float sx=BOARD_X+40+random.nextInt((int)(CELL_W*7));float sy=BOARD_Y+18+random.nextInt((int)(CELL_H*4));suns.add(new Sun(sx,sy-24,sy,25));ambientSunTimer=10f+random.nextFloat()*4f;}
        bossGlobTimer-=dt;
        if(bossGlobTimer<=0&&bossHp>0){int row=random.nextInt(ROWS);float y=cellCenterY(row)-5;globs.add(new RotGlob(bossX-65,y,row));addBurst(bossX-65,y,0xFFB67A9F,7);message="Гнездо плюётся гнилой слизью!";messageTimer=2.2f;bossGlobTimer=7.5f;}
        parasiteTimer-=dt;
        if(parasiteTimer<=0&&bossHp>0){for(int n=0;n<2;n++){int row=random.nextInt(ROWS);foes.add(new Foe(bossX-15+n*13,cellCenterY(row),row,true,62,34));addBurst(bossX-22,cellCenterY(row),0xFF83B85E,9);}
            message="Из гнезда выползли паразиты!";messageTimer=2.4f;parasiteTimer=bossHp<bossMaxHp*0.45f?8.5f:12.5f;}
        slamTimer-=dt;
        if(slamTimer<=0&&bossHp>0){int row=random.nextInt(ROWS);float y=cellCenterY(row);pulses.add(new Pulse(BOARD_X+220,y));for(int col=0;col<COLS;col++){Plant plant=plants[row][col];if(plant!=null)plant.hp-=18;}
            message="Удар корнями! Проверь растения.";messageTimer=2.2f;slamTimer=18f;}
        for(int r=0;r<ROWS;r++)for(int col=0;col<COLS;col++){
            Plant plant=plants[r][col];if(plant==null)continue;plant.phase+=dt*2.4f;plant.cooldown-=dt;
            if(plant.type==SUN_BLOOM&&plant.cooldown<=0){suns.add(new Sun(cellCenterX(col),cellCenterY(r)-28,cellCenterY(r)-55,25));plant.cooldown=7.5f;}
            else if(plant.type==ROOT_KEEPER&&plant.cooldown<=0){for(int cc=Math.max(0,col-1);cc<=Math.min(COLS-1,col+1);cc++){Plant other=plants[r][cc];if(other!=null&&other.hp<other.maxHp)other.hp=Math.min(other.maxHp,other.hp+16);}plant.cooldown=5.5f;addBurst(cellCenterX(col),cellCenterY(r)-12,0xFF8CCB75,4);}
            else if((plant.type==PEA_SPROUT||plant.type==SPORE_CAP)&&plant.cooldown<=0&&hasTargetAhead(r,col)){
                boolean spore=plant.type==SPORE_CAP;shots.add(new Shot(cellCenterX(col)+23,cellCenterY(r)-22,r,spore?17:28,spore));plant.cooldown=spore?1.45f:0.95f;}
        }
        Iterator<Shot> shotIt=shots.iterator();
        while(shotIt.hasNext()){
            Shot shot=shotIt.next();shot.x+=360f*dt;boolean hit=false;
            if(shot.row==2&&bossHp>0&&shot.x>=bossX-91&&shot.x<=bossX+72){
                bossHp-=shot.damage;addBurst(shot.x,shot.y,shot.spores?0xFFDDA6EB:0xFFB4E77A,4);hit=true;
                if(bossHp<=0){bossHp=0;state=WIN;addBurst(bossX,cellCenterY(2),0xFFE6D58A,42);message="Гнездо побеждено!";}
            }
            if(!hit)for(Foe foe:foes)if(foe.row==shot.row&&Math.abs(foe.x-shot.x)<(foe.worm?16:21)){
                foe.hp-=shot.damage;if(shot.spores)foe.slowTimer=2.6f;addBurst(shot.x,shot.y,shot.spores?0xFFDDA6EB:0xFFB4E77A,3);hit=true;break;}
            if(hit||shot.x>VW+15)shotIt.remove();
        }
        Iterator<Foe> foeIt=foes.iterator();
        while(foeIt.hasNext()){
            Foe foe=foeIt.next();if(foe.slowTimer>0)foe.slowTimer-=dt;Plant blocker=findBlockingPlant(foe.row,foe.x);
            if(blocker!=null){foe.attackTimer-=dt;if(foe.attackTimer<=0){blocker.hp-=foe.worm?17:12;foe.attackTimer=foe.worm?0.9f:1.15f;addBurst(foe.x-7,foe.y,0xFFB3A56D,2);}}
            else foe.x-=(foe.speed*(foe.slowTimer>0?0.45f:1f))*dt;
            if(foe.x<BOARD_X-18){foeIt.remove();lives--;screenFlash=0.25f;if(lives<=0)state=LOSE;}
            else if(foe.hp<=0){foeIt.remove();sun+=foe.worm?5:10;addBurst(foe.x,foe.y-12,0xFF9CCF70,9);}
        }
        Iterator<RotGlob> globIt=globs.iterator();
        while(globIt.hasNext()){
            RotGlob glob=globIt.next();glob.x-=230f*dt;int col=(int)((glob.x-BOARD_X)/CELL_W);
            if(col>=0&&col<COLS){Plant plant=plants[glob.row][col];if(plant!=null&&Math.abs(cellCenterX(col)-glob.x)<24){plant.hp-=38;addBurst(glob.x,glob.y,0xFFBE80A3,9);globIt.remove();continue;}}
            if(glob.x<BOARD_X-20)globIt.remove();
        }
        Iterator<Sun> sunIt=suns.iterator();
        while(sunIt.hasNext()){Sun s=sunIt.next();s.age+=dt;if(s.y<s.targetY)s.y+=32*dt;s.scale=1f+(float)Math.sin(s.age*5)*0.045f;if(s.age>13f)sunIt.remove();}
        Iterator<Pulse> pulseIt=pulses.iterator();
        while(pulseIt.hasNext()){Pulse pulse=pulseIt.next();pulse.radius+=185*dt;pulse.life-=dt;if(pulse.life<=0)pulseIt.remove();}
        Iterator<Particle> partIt=particles.iterator();
        while(partIt.hasNext()){Particle part=partIt.next();part.x+=part.vx*dt;part.y+=part.vy*dt;part.vy+=38*dt;part.life-=dt;if(part.life<=0)partIt.remove();}
        for(int r=0;r<ROWS;r++)for(int col=0;col<COLS;col++)if(plants[r][col]!=null&&plants[r][col].hp<=0){addBurst(cellCenterX(col),cellCenterY(r),0xFF7EA65B,12);plants[r][col]=null;}
    }

    private boolean hasTargetAhead(int row,int col) {
        float x=cellCenterX(col);if(row==2&&bossHp>0&&bossX>x+25)return true;
        for(Foe foe:foes)if(foe.row==row&&foe.x>x+20)return true;return false;
    }
    private Plant findBlockingPlant(int row,float enemyX) {
        int col=(int)((enemyX-BOARD_X+CELL_W*0.36f)/CELL_W);
        for(int c=Math.max(0,col-1);c>=0;c--){Plant plant=plants[row][c];if(plant!=null&&enemyX<=cellCenterX(c)+31&&enemyX>=cellCenterX(c)-32)return plant;}return null;
    }
    private void addBurst(float x,float y,int color,int count) {
        for(int i=0;i<count;i++){float angle=(float)(random.nextFloat()*Math.PI*2),speed=25+random.nextFloat()*105;
            particles.add(new Particle(x,y,(float)Math.cos(angle)*speed,(float)Math.sin(angle)*speed-20,color,0.45f+random.nextFloat()*0.35f,2+random.nextFloat()*3));}
    }
    private float cellCenterX(int col){return BOARD_X+col*CELL_W+CELL_W*0.5f;}
    private float cellCenterY(int row){return BOARD_Y+row*CELL_H+CELL_H*0.5f;}

    private void handleTap(float x,float y) {
        if(state==MENU){if(x>=320&&x<=640&&y>=395&&y<=480)startGame();else if(x>=360&&x<=600&&y>=474)state=HELP;invalidate();return;}
        if(state==HELP){if(y>410)state=MENU;invalidate();return;}
        if(state==WIN||state==LOSE){if(y>285&&y<390)startGame();else state=MENU;invalidate();return;}
        if(state!=PLAYING)return;
        for(int i=suns.size()-1;i>=0;i--){Sun s=suns.get(i);if(distance(x,y,s.x,s.y)<31){sun+=s.value;addBurst(s.x,s.y,0xFFFFE17A,8);suns.remove(i);message="+"+s.value+" солнца";messageTimer=1.1f;invalidate();return;}}
        if(y>=12&&y<=126&&x>=18&&x<=416){int card=Math.min(3,Math.max(0,(int)((x-20)/100)));shovelSelected=false;selectedPlant=card;invalidate();return;}
        if(x>=530&&x<=610&&y>=15&&y<=125){shovelSelected=!shovelSelected;message=shovelSelected?"Коснись растения, чтобы убрать его":"Выбери росток";messageTimer=1.8f;invalidate();return;}
        if(x>=BOARD_X&&x<BOARD_RIGHT&&y>=BOARD_Y&&y<BOARD_Y+CELL_H*ROWS){
            int col=(int)((x-BOARD_X)/CELL_W),row=(int)((y-BOARD_Y)/CELL_H);if(row<0||row>=ROWS||col<0||col>=COLS)return;
            Plant old=plants[row][col];
            if(shovelSelected){if(old!=null){plants[row][col]=null;sun+=5;addBurst(cellCenterX(col),cellCenterY(row),0xFFDABF8A,8);}return;}
            if(old!=null)return;int cost=costOf(selectedPlant);
            if(sun<cost){message="Не хватает солнца! Нужно "+cost;messageTimer=1.8f;invalidate();return;}
            sun-=cost;plants[row][col]=new Plant(selectedPlant,selectedPlant==SUN_BLOOM?95:selectedPlant==ROOT_KEEPER?160:115);
            addBurst(cellCenterX(col),cellCenterY(row),0xFFA8D77E,8);message=plantName(selectedPlant)+" посажен";messageTimer=1.2f;
        }
        invalidate();
    }
    private int costOf(int type){return type==SUN_BLOOM?25:type==PEA_SPROUT?50:type==SPORE_CAP?70:85;}
    private String plantName(int type){return type==SUN_BLOOM?"Солнечный бутон":type==PEA_SPROUT?"Горохострел":type==SPORE_CAP?"Спорник":"Корневик";}
    private float distance(float x1,float y1,float x2,float y2){float dx=x1-x2,dy=y1-y2;return(float)Math.sqrt(dx*dx+dy*dy);}

    @Override public boolean onTouchEvent(MotionEvent event) {
        if(event.getAction()==MotionEvent.ACTION_UP){float x=(event.getX()-offsetX)/scale,y=(event.getY()-offsetY)/scale;handleTap(x,y);performClick();return true;}
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}

    private static final class Plant {
        final int type;final float maxHp;float hp,cooldown,phase;
        Plant(int type,float hp){this.type=type;maxHp=hp;this.hp=hp;cooldown=type==SUN_BLOOM?3f:0.4f;phase=(float)Math.random()*6f;}
    }
    private static final class Shot {float x,y;final int row,damage;final boolean spores;Shot(float x,float y,int row,int damage,boolean spores){this.x=x;this.y=y;this.row=row;this.damage=damage;this.spores=spores;}}
    private static final class Foe {
        float x,y,hp,maxHp,speed,attackTimer=0.4f,slowTimer=0;final int row;final boolean worm;
        Foe(float x,float y,int row,boolean worm,float hp,float speed){this.x=x;this.y=y;this.row=row;this.worm=worm;this.hp=hp;maxHp=hp;this.speed=speed;}
    }
    private static final class RotGlob {float x,y;final int row;RotGlob(float x,float y,int row){this.x=x;this.y=y;this.row=row;}}
    private static final class Sun {float x,y,targetY,age=0,scale=1;final int value;Sun(float x,float y,float targetY,int value){this.x=x;this.y=y;this.targetY=targetY;this.value=value;}}
    private static final class Pulse {float x,y,radius=18,life=0.85f;Pulse(float x,float y){this.x=x;this.y=y;}}
    private static final class Particle {float x,y,vx,vy,life,maxLife,radius;final int color;Particle(float x,float y,float vx,float vy,int color,float life,float radius){this.x=x;this.y=y;this.vx=vx;this.vy=vy;this.color=color;this.life=life;maxLife=life;this.radius=radius;}}
}