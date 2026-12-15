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
    private float enemyTimer = 4.5f, bossGlobTimer = 5f, parasiteTimer = 10f, peaBurstTimer = 8f;
    private float slamTimer = 17f, ambientSunTimer = 6f, screenFlash = 0f, messageTimer = 0f;
    private String message = "Посади ростки и останови гнездо!";
    private String menuNotice = "";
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
        enemyTimer = 4.5f; bossGlobTimer = 5f; parasiteTimer = 10f; peaBurstTimer = 8f;
        slamTimer = 17f; ambientSunTimer = 6f;
        message = "Коснись карточки, затем свободной клетки";
        messageTimer = 4f; menuNotice = ""; state = PLAYING;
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
        p.setShader(new LinearGradient(0,0,0,VH,new int[]{0xFF63C4E4,0xFFB5E5E8,0xFF5C9B65},null,Shader.TileMode.CLAMP));
        c.drawRect(0,0,VW,VH,p); p.setShader(null);
        // Clouds, hills and lawn
        p.setColor(0xFFEAF7F2);
        c.drawCircle(175,92,28,p); c.drawCircle(205,80,38,p); c.drawCircle(237,94,25,p);
        c.drawCircle(458,74,24,p); c.drawCircle(484,63,34,p); c.drawCircle(514,78,22,p);
        p.setColor(0xFF5B9B68); c.drawOval(-80,250,560,550,p);
        p.setColor(0xFF397E54); c.drawOval(330,275,1040,575,p);
        p.setColor(0xFF2B6548); c.drawRect(0,388,VW,VH,p);
        // Fence
        p.setColor(0xFFE9E2C8);
        for(int i=0;i<24;i++){float x=220+i*35;c.drawRect(x,280,x+6,363,p);Path tip=new Path();tip.moveTo(x-2,282);tip.lineTo(x+3,268);tip.lineTo(x+8,282);tip.close();c.drawPath(tip,p);}
        p.setColor(0xFFB9AD8A);c.drawRect(215,315,1040,322,p);c.drawRect(215,345,1040,352,p);
        // Old tree to the left
        p.setShader(new LinearGradient(0,0,145,0,new int[]{0xFF56351E,0xFF98653C,0xFF654124},null,Shader.TileMode.CLAMP));
        Path trunk=new Path();trunk.moveTo(0,0);trunk.lineTo(112,0);trunk.quadTo(95,105,145,186);trunk.quadTo(170,240,133,311);trunk.lineTo(94,371);trunk.lineTo(0,372);trunk.close();c.drawPath(trunk,p);p.setShader(null);
        p.setColor(0xFF2D5E3D);c.drawOval(-45,-76,300,145,p);
        p.setColor(0xFF39764A);c.drawOval(-20,-47,258,127,p);
        p.setColor(0xFF4E8950);c.drawOval(18,-30,230,110,p);
        p.setColor(0xFF6D482C);p.setStrokeWidth(5);p.setStyle(Paint.Style.STROKE);
        c.drawLine(65,30,78,170,p);c.drawLine(79,170,54,252,p);c.drawLine(92,100,124,165,p);p.setStyle(Paint.Style.FILL);
        // Cottage, roof, windows and door
        p.setColor(0xFFE8DCC2);c.drawRoundRect(200,265,430,422,12,12,p);
        p.setColor(0xFFD4C8AB);c.drawRect(217,285,416,420,p);
        p.setColor(0xFF9B5540);Path roof=new Path();roof.moveTo(185,278);roof.lineTo(300,190);roof.lineTo(445,278);roof.close();c.drawPath(roof,p);
        p.setColor(0xFFB76A4C);c.drawRect(294,196,320,253,p);
        p.setColor(0xFFFFE59A);c.drawRoundRect(228,302,276,355,5,5,p);c.drawRoundRect(342,302,390,355,5,5,p);
        p.setColor(0xFF8A6448);c.drawRect(250,302,254,355,p);c.drawRect(228,326,276,330,p);c.drawRect(363,302,367,355,p);
        p.setColor(0xFF79513A);c.drawRoundRect(292,342,334,422,6,6,p);p.setColor(0xFFE7BF71);c.drawCircle(324,383,3,p);
        // Monument-style menu panel
        Path stone=new Path();stone.moveTo(600,415);stone.lineTo(600,152);stone.quadTo(600,62,685,59);stone.lineTo(868,59);stone.quadTo(940,64,940,140);stone.lineTo(940,415);stone.quadTo(775,455,600,415);stone.close();
        p.setShader(new LinearGradient(600,60,930,430,new int[]{0xFF9B9CAC,0xFF65697C,0xFF3D4357},null,Shader.TileMode.CLAMP));c.drawPath(stone,p);p.setShader(null);
        p.setColor(0xFFBFC0C6);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);c.drawPath(stone,p);p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF33394B);p.setStrokeWidth(3);p.setStyle(Paint.Style.STROKE);
        c.drawLine(625,117,642,95,p);c.drawLine(642,95,662,107,p);c.drawLine(904,94,890,126,p);
        c.drawLine(650,402,666,385,p);c.drawLine(666,385,681,394,p);c.drawLine(916,359,897,378,p);p.setStyle(Paint.Style.FILL);
        String[] labels={"ПРИКЛЮЧЕНИЕ","МИНИ-ИГРЫ","ГОЛОВОЛОМКА","ВЫЖИВАНИЕ"};
        for(int i=0;i<4;i++)drawStoneButton(c,625,126+i*70,292,61,labels[i],i==0);
        // Constellation lines
        p.setColor(0x66F4F4FF);p.setStrokeWidth(2.5f);p.setStyle(Paint.Style.STROKE);
        c.drawLine(30,65,112,112,p);c.drawLine(112,112,178,42,p);c.drawLine(178,42,235,105,p);
        c.drawLine(790,20,845,80,p);c.drawLine(845,80,920,36,p);c.drawLine(920,36,945,110,p);
        p.setStyle(Paint.Style.FILL);p.setColor(0xFFE7F3FF);
        c.drawCircle(30,65,4,p);c.drawCircle(112,112,4,p);c.drawCircle(178,42,4,p);c.drawCircle(235,105,4,p);
        c.drawCircle(790,20,4,p);c.drawCircle(845,80,4,p);c.drawCircle(920,36,4,p);
        // Title ribbon
        p.setShader(new LinearGradient(8,110,525,175,new int[]{0xCC31436D,0xDD6C3D7C,0xCC312D58},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(8,112,548,184,15,15,p);p.setShader(null);
        text(c,"ГНИЛОЕ ГНЕЗДО",28,145,35,0xFFF0E98C,true,Paint.Align.LEFT);
        text(c,"САД ОБОРОНЫ • НОЧНОЙ КОШМАР",30,170,16,0xFFFFE5D3,true,Paint.Align.LEFT);
        drawMenuSunflower(c,120,360,1.05f);
        drawWateringCan(c,365,421);drawMenuBook(c,500,425);
        drawBottomMenuLabel(c,635,475,"МАГАЗИН",0xFFDBD0B5);
        drawBottomMenuLabel(c,735,475,"НАСТРОЙКИ",0xFFB8C6D9);
        drawBottomMenuLabel(c,835,475,"ПОМОЩЬ",0xFFE7DDAF);
        drawBottomMenuLabel(c,925,475,"ВЫХОД",0xFFD9B6A9);
        text(c,"ЗЕН-САД",365,505,14,0xFFDAF2B1,true,Paint.Align.CENTER);
        text(c,"АЛЬМАНАХ",500,505,13,0xFFFFE7B5,true,Paint.Align.CENTER);
        if(menuNotice!=null&&!menuNotice.isEmpty()){p.setColor(0xBB18233A);c.drawRoundRect(285,522,930,540,8,8,p);text(c,menuNotice,607,536,11,0xFFFFEDC2,true,Paint.Align.CENTER);}
        text(c,"ФАНАТСКАЯ ВЕРСИЯ • V1.1",16,530,10,0xBFFFFFFF,false,Paint.Align.LEFT);
    }

    private void drawStoneButton(Canvas c,float x,float y,float w,float h,String label,boolean active) {
        p.setColor(0xFF272B3D);c.drawRoundRect(x+4,y+5,x+w+5,y+h+5,12,12,p);
        p.setShader(new LinearGradient(x,y,x+w,y+h,active?new int[]{0xFFB6B8C5,0xFF767B90,0xFF4E5367}:new int[]{0xFF9A9DAD,0xFF666B81,0xFF42475D},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(x,y,x+w,y+h,11,11,p);p.setShader(null);
        p.setColor(0xFF303549);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawRoundRect(x+4,y+4,x+w-4,y+h-4,9,9,p);p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFBFC2CC);c.drawLine(x+12,y+7,x+w-15,y+7,p);
        text(c,label,x+w/2,y+h/2+7,18,0xFF171B2A,true,Paint.Align.CENTER);
    }
    private void drawMenuSunflower(Canvas c,float x,float y,float s) {
        c.save();c.translate(x,y);c.scale(s,s);
        p.setColor(0xFFB47B33);c.drawRoundRect(-26,12,27,73,9,9,p);p.setColor(0xFFDAA746);c.drawOval(-48,50,48,88,p);
        p.setColor(0xFF8D6235);c.drawRoundRect(-32,62,32,83,10,10,p);p.setColor(0xFF4B9250);c.drawLine(0,25,0,57,p);
        p.setColor(0xFF3C874B);Path lf=new Path();lf.moveTo(-2,51);lf.quadTo(-61,15,-51,53);lf.quadTo(-23,68,-2,51);lf.close();c.drawPath(lf,p);
        lf.reset();lf.moveTo(1,51);lf.quadTo(58,12,52,52);lf.quadTo(26,69,1,51);lf.close();c.drawPath(lf,p);
        for(int i=0;i<14;i++){double a=Math.PI*2*i/14;p.setColor(i%2==0?0xFFFFD75C:0xFFEFB943);float px=(float)Math.cos(a)*31,py=(float)Math.sin(a)*31-6;c.drawOval(px-10,py-15,px+10,py+15,p);}
        p.setShader(new RadialGradient(0,-6,32,new int[]{0xFFFFE68B,0xFFE7A82C,0xFFB87922},null,Shader.TileMode.CLAMP));c.drawCircle(0,-6,31,p);p.setShader(null);
        p.setColor(0xFF533B27);c.drawCircle(-10,-12,4,p);c.drawCircle(10,-12,4,p);
        p.setColor(0xFF352A25);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawArc(-12,-7,12,12,12,155,false,p);p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFF3C1);c.drawCircle(-14,-21,4,p);c.restore();
    }
    private void drawWateringCan(Canvas c,float x,float y) {
        p.setColor(0xFF1E574F);Path body=new Path();body.moveTo(x-34,y-12);body.quadTo(x-30,y-32,x-8,y-28);body.lineTo(x+31,y-18);body.lineTo(x+25,y+27);body.quadTo(x,y+40,x-28,y+23);body.close();c.drawPath(body,p);
        p.setColor(0xFF54C5AE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(8);c.drawArc(x-5,y-37,x+52,y+13,190,155,false,p);p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF9ACCC5);p.setStrokeWidth(7);c.drawLine(x+26,y-16,x+55,y-34,p);p.setColor(0xFFBCE6E0);c.drawCircle(x+57,y-36,5,p);
        p.setColor(0xFF83DCE0);c.drawOval(x-15,y-20,x+10,y-9,p);
    }
    private void drawMenuBook(Canvas c,float x,float y) {
        p.setColor(0xFF503B2C);Path book=new Path();book.moveTo(x-28,y-34);book.lineTo(x+31,y-27);book.lineTo(x+27,y+30);book.lineTo(x-32,y+23);book.close();c.drawPath(book,p);
        p.setColor(0xFFE2C58D);book.reset();book.moveTo(x-23,y-31);book.lineTo(x+25,y-24);book.lineTo(x+21,y+24);book.lineTo(x-27,y+18);book.close();c.drawPath(book,p);
        p.setColor(0xFF815E3D);p.setStrokeWidth(2);c.drawLine(x-3,y-28,x-6,y+21,p);c.drawLine(x+4,y-15,x+19,y-13,p);
        text(c,"КНИГА",x,y+3,12,0xFF543A26,true,Paint.Align.CENTER);
    }
    private void drawBottomMenuLabel(Canvas c,float x,float y,String label,int color) {
        p.setColor(0x66302A29);c.drawRoundRect(x-48,y-29,x+48,y+4,10,10,p);
        p.setColor(0xFFB4A17B);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawRoundRect(x-48,y-29,x+48,y+4,10,10,p);p.setStyle(Paint.Style.FILL);
        text(c,label,x,y-7,12,color,true,Paint.Align.CENTER);
    }
    private void drawHelp(Canvas c) {
        drawGardenPatch(c,45,65,870,440);drawCardPanel(c,130,72,700,390);
        text(c,"КАК ИГРАТЬ",480,120,31,0xFFF4EBCB,true,Paint.Align.CENTER);
        text(c,"СОЛНЦЕ — собирай светящиеся капли, чтобы покупать ростки.",180,177,17,0xFFE5EBD7,false,Paint.Align.LEFT);
        drawPlantIcon(c,SUN_BLOOM,157,205,0.65f);
        text(c,"ГОРОХОСТРЕЛ — стреляет зелёными горошинами по своей линии.",205,238,17,0xFFE5EBD7,false,Paint.Align.LEFT);
        drawPlantIcon(c,PEA_SPROUT,157,267,0.65f);
        text(c,"СПОРНИК — выпускает замедляющие фиолетовые споры.",205,300,17,0xFFE5EBD7,false,Paint.Align.LEFT);
        drawPlantIcon(c,SPORE_CAP,157,330,0.65f);
        text(c,"КОРНЕВИК — восстанавливает здоровье соседних растений.",205,362,17,0xFFE5EBD7,false,Paint.Align.LEFT);
        drawPlantIcon(c,ROOT_KEEPER,157,394,0.65f);
        text(c,"БОСС: слизь, корневой удар и волны паразитов. У него 1250 HP.",480,436,15,0xFFFFD2A9,true,Paint.Align.CENTER);
        drawButton(c,390,466,180,48,"НАЗАД",0xFF537F45);
    }

    private void drawBoard(Canvas c) {
        p.setColor(0xFF243E37);c.drawRoundRect(88,126,950,520,20,20,p);
        p.setShader(new LinearGradient(95,128,95,518,new int[]{0xFF66B94B,0xFF3A963F,0xFF1D6A3F},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(98,132,944,512,16,16,p);p.setShader(null);
        for(int row=0;row<ROWS;row++){
            float y=BOARD_Y+row*CELL_H;
            p.setColor(row%2==0?0x1839E878:0x18245135);c.drawRect(BOARD_X-5,y,BOARD_RIGHT+2,y+CELL_H,p);
            p.setColor(0x227BD66B);c.drawRect(BOARD_X-5,y+CELL_H-4,BOARD_RIGHT+2,y+CELL_H-1,p);
            for(int i=0;i<18;i++){float gx=BOARD_X+((i*47+row*31)%810);float gy=y+8+(i%4)*14;p.setColor(i%2==0?0x5577C75D:0x4470B754);c.drawLine(gx,gy,gx-3,gy-7,p);}
        }
        for(int col=0;col<COLS;col++)for(int row=0;row<ROWS;row++){
            float x=BOARD_X+col*CELL_W,y=BOARD_Y+row*CELL_H;
            p.setColor(((row+col)&1)==0?0x143A813B:0x14306C38);c.drawRoundRect(x+1,y+1,x+CELL_W-2,y+CELL_H-2,5,5,p);
            if((row*11+col*7)%7==0){p.setColor(0x6686C76B);c.drawCircle(x+18+(col%3)*10,y+17+(row%2)*19,2,p);}
        }
        p.setColor(0xFF6F5941);c.drawRect(82,140,96,506,p);
        for(int i=0;i<14;i++){p.setColor(0xFFB9A17A);c.drawRect(83,145+i*26,95,150+i*26,p);}
        text(c,"НОЧНОЙ САД",115,137,11,0xDDE1F0CF,true,Paint.Align.LEFT);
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
        float bob=(float)Math.sin(gameTime*2.7f+plant.phase)*2.8f;
        p.setColor(0x66301D16);c.drawOval(x-31,y+23,x+33,y+39,p);
        Path leaf=new Path();leaf.moveTo(x,y+24);leaf.quadTo(x-57,y-4,x-48,y+25);leaf.quadTo(x-23,y+39,x,y+24);leaf.close();
        p.setShader(new LinearGradient(x-35,y+5,x-8,y+34,new int[]{0xFF9CCB67,0xFF347F44},null,Shader.TileMode.CLAMP));c.drawPath(leaf,p);p.setShader(null);
        leaf.reset();leaf.moveTo(x,y+24);leaf.quadTo(x+58,y-4,x+48,y+25);leaf.quadTo(x+23,y+39,x,y+24);leaf.close();
        p.setShader(new LinearGradient(x+8,y+5,x+40,y+35,new int[]{0xFFB1D66F,0xFF387E42},null,Shader.TileMode.CLAMP));c.drawPath(leaf,p);p.setShader(null);
        p.setColor(0xFF174E35);p.setStrokeWidth(2);c.drawLine(x-2,y+24,x-38,y+20,p);c.drawLine(x+2,y+24,x+38,y+20,p);
        if(plant.type==SUN_BLOOM){
            p.setShader(new LinearGradient(x-5,y-5,x+7,y+35,new int[]{0xFF86C451,0xFF286A3B},null,Shader.TileMode.CLAMP));c.drawRoundRect(x-6,y-9+bob,x+6,y+30,6,6,p);p.setShader(null);
            for(int i=0;i<16;i++){double a=Math.PI*2*i/16;float px=x+(float)Math.cos(a)*26,py=y-25+bob+(float)Math.sin(a)*26;p.setColor(i%2==0?0xFFFFE06A:0xFFF2B83F);c.drawOval(px-7,py-12,px+7,py+12,p);}
            p.setShader(new RadialGradient(x-5,y-31+bob,24,new int[]{0xFFFFED9B,0xFFFFD450,0xFFD58D22},null,Shader.TileMode.CLAMP));c.drawCircle(x,y-25+bob,22,p);p.setShader(null);
            p.setColor(0xFF70451F);c.drawCircle(x-7,y-31+bob,2.7f,p);c.drawCircle(x+7,y-31+bob,2.7f,p);
            p.setColor(0xFF58351D);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.3f);c.drawArc(x-8,y-27+bob,x+8,y-12+bob,12,155,false,p);p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFF1C4);c.drawCircle(x-10,y-37+bob,3,p);
        } else if(plant.type==PEA_SPROUT){
            p.setShader(new LinearGradient(x-7,y-8,x+6,y+32,new int[]{0xFF81C35A,0xFF286C40},null,Shader.TileMode.CLAMP));c.drawRoundRect(x-6,y-10+bob,x+6,y+32,6,6,p);p.setShader(null);
            p.setShader(new LinearGradient(x-31,y-57+bob,x+28,y+4+bob,new int[]{0xFFB7DD74,0xFF72B64F,0xFF347A43},null,Shader.TileMode.CLAMP));c.drawOval(x-29,y-54+bob,x+27,y+5+bob,p);p.setShader(null);
            p.setShader(new LinearGradient(x+3,y-36+bob,x+39,y-14+bob,new int[]{0xFF9FD35D,0xFF377D43},null,Shader.TileMode.CLAMP));c.drawRoundRect(x+10,y-38+bob,x+43,y-13+bob,12,12,p);p.setShader(null);
            p.setColor(0xFF214A31);c.drawOval(x+27,y-33+bob,x+39,y-17+bob,p);p.setColor(0xFF122E27);c.drawCircle(x+34,y-25+bob,4.2f,p);
            p.setColor(0xFFE8F1D4);c.drawCircle(x-11,y-28+bob,6,p);c.drawCircle(x+1,y-29+bob,5,p);
            p.setColor(0xFF1E342B);c.drawCircle(x-9,y-28+bob,2.8f,p);c.drawCircle(x+2,y-29+bob,2.4f,p);
            p.setColor(0xFFFFFFFF);c.drawCircle(x-11,y-30+bob,1.5f,p);
            p.setColor(0xFF2F663D);p.setStrokeWidth(2);c.drawLine(x-20,y-43+bob,x-11,y-50+bob,p);
        } else if(plant.type==SPORE_CAP){
            p.setShader(new LinearGradient(x-6,y-5,x+7,y+32,new int[]{0xFFD7E7A8,0xFF8DAD60},null,Shader.TileMode.CLAMP));c.drawRoundRect(x-7,y-9+bob,x+8,y+31,7,7,p);p.setShader(null);
            p.setShader(new LinearGradient(x-37,y-51+bob,x+30,y+1+bob,new int[]{0xFFE6A5D3,0xFFAA68B7,0xFF65427F},null,Shader.TileMode.CLAMP));c.drawOval(x-38,y-52+bob,x+36,y-6+bob,p);p.setShader(null);
            p.setColor(0xFF5F397B);c.drawCircle(x-19,y-33+bob,7,p);c.drawCircle(x+13,y-42+bob,5,p);c.drawCircle(x+24,y-22+bob,4,p);
            p.setColor(0xFFFFF0D8);c.drawCircle(x-8,y-2+bob,3.8f,p);c.drawCircle(x+9,y-2+bob,3.8f,p);
            p.setColor(0xFF382A43);c.drawCircle(x-7,y-2+bob,1.7f,p);c.drawCircle(x+10,y-2+bob,1.7f,p);
        } else {
            p.setShader(new LinearGradient(x-15,y-42+bob,x+18,y+28,new int[]{0xFF9D7449,0xFF5E452E,0xFF3D362B},null,Shader.TileMode.CLAMP));
            Path bark=new Path();bark.moveTo(x-19,y+26);bark.quadTo(x-28,y-7,x-9,y-34+bob);bark.quadTo(x+1,y-51+bob,x+17,y-30+bob);bark.quadTo(x+28,y-6,x+18,y+26);bark.close();c.drawPath(bark,p);p.setShader(null);
            p.setColor(0xFFB8A36D);c.drawOval(x-23,y-30+bob,x+1,y-6+bob,p);c.drawOval(x+2,y-34+bob,x+26,y-7+bob,p);
            p.setColor(0xFF344C35);c.drawCircle(x-10,y-18+bob,8,p);c.drawCircle(x+13,y-20+bob,8,p);
            p.setColor(0xFFDAE4AF);c.drawCircle(x-9,y-20+bob,3,p);c.drawCircle(x+12,y-22+bob,3,p);
            p.setColor(0xFF26362B);c.drawCircle(x-9,y-20+bob,1.5f,p);c.drawCircle(x+12,y-22+bob,1.5f,p);
            p.setColor(0xFF3E7E47);c.drawOval(x-39,y-22+bob,x-8,y-5+bob,p);c.drawOval(x+4,y-17+bob,x+38,y+1+bob,p);
            p.setColor(0xFFCFB783);p.setStrokeWidth(2);c.drawLine(x-13,y-6+bob,x-17,y+14,p);c.drawLine(x+8,y-7+bob,x+12,y+15,p);
        }
    }

    private void drawPlantIcon(Canvas c,int type,float x,float y,float s) {
        c.save();c.translate(x,y);c.scale(s,s);
        if(type==SUN_BLOOM){for(int i=0;i<14;i++){double a=Math.PI*2*i/14;p.setColor(0xFFFFD153);c.drawOval((float)Math.cos(a)*23-7,(float)Math.sin(a)*23-10,(float)Math.cos(a)*23+7,(float)Math.sin(a)*23+10,p);}p.setColor(0xFFFFE58A);c.drawCircle(0,0,21,p);p.setColor(0xFF6A451F);c.drawCircle(-7,-3,3,p);c.drawCircle(7,-3,3,p);}
        else if(type==PEA_SPROUT){p.setColor(0xFF4D9A4D);c.drawRoundRect(-5,0,5,31,5,5,p);p.setColor(0xFF8CC85A);c.drawOval(-25,-27,20,17,p);p.setColor(0xFF79B74D);c.drawRoundRect(9,-14,33,5,9,9,p);p.setColor(0xFF213F2D);c.drawCircle(-8,-7,4,p);c.drawCircle(24,-5,3,p);}
        else if(type==SPORE_CAP){p.setColor(0xFFD0DEA0);c.drawRoundRect(-7,-2,8,29,7,7,p);p.setColor(0xFF985AA6);c.drawOval(-29,-25,29,6,p);p.setColor(0xFF5F397B);c.drawCircle(-14,-12,5,p);c.drawCircle(12,-18,4,p);}
        else{p.setColor(0xFF795C3A);c.drawRoundRect(-14,-26,15,28,8,8,p);p.setColor(0xFF8ABD6A);c.drawCircle(-10,-13,12,p);c.drawCircle(12,-14,12,p);p.setColor(0xFF25372A);c.drawCircle(-10,-13,3,p);c.drawCircle(12,-14,3,p);}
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
            p.setColor(0x55302B24);c.drawOval(s.x-12,s.y+8,s.x+12,s.y+13,p);
            if(s.spores){p.setColor(0x668E5AB4);c.drawCircle(s.x,s.y,15,p);p.setShader(new RadialGradient(s.x-3,s.y-4,11,new int[]{0xFFF3D6F0,0xFFCB9BD9,0xFF704A9A},null,Shader.TileMode.CLAMP));c.drawCircle(s.x,s.y,8,p);p.setShader(null);}
            else{p.setColor(0x7742D96B);c.drawCircle(s.x,s.y,15,p);p.setShader(new RadialGradient(s.x-3,s.y-3,12,new int[]{0xFFE5FFAD,0xFF82D954,0xFF2B8749},null,Shader.TileMode.CLAMP));c.drawCircle(s.x,s.y,9,p);p.setShader(null);p.setColor(0xFFE8FFB0);c.drawCircle(s.x-3,s.y-4,2.5f,p);}
        }
    }

    private void drawFoes(Canvas c) {
        for(Foe foe:foes){
            if(foe.worm)drawWorm(c,foe.x,foe.y,0.8f);else drawGardenWalker(c,foe.x,foe.y);
            if(foe.hp<foe.maxHp){p.setColor(0xAA20242B);c.drawRoundRect(foe.x-18,foe.y-44,foe.x+18,foe.y-39,3,3,p);p.setColor(0xFFE3A06B);c.drawRoundRect(foe.x-17,foe.y-43,foe.x-17+34*foe.hp/foe.maxHp,foe.y-40,2,2,p);}
        }
    }

    private void drawGardenWalker(Canvas c,float x,float y) {
        float walk=(float)Math.sin(gameTime*8+x*0.035f),leg=walk*6,arm=walk*5;
        p.setColor(0x66301D17);c.drawOval(x-22,y+21,x+24,y+31,p);
        p.setColor(0xFF313548);c.drawRoundRect(x-15,y+5,x-5,y+29+leg,5,5,p);c.drawRoundRect(x+5,y+5,x+15,y+29-leg,5,5,p);
        p.setColor(0xFF202638);c.drawOval(x-22,y+22+leg,x-4,y+31+leg,p);c.drawOval(x+3,y+22-leg,x+24,y+31-leg,p);
        p.setColor(0xFF76513F);Path coat=new Path();coat.moveTo(x-17,y-23);coat.quadTo(x,y-31,x+16,y-22);coat.lineTo(x+21,y+13);coat.lineTo(x-20,y+13);coat.close();c.drawPath(coat,p);
        p.setColor(0xFFB99E7E);c.drawCircle(x+1,y-12,3,p);
        p.setColor(0xFF98BC72);p.setStrokeWidth(8);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x-14,y-14,x-22,y+arm,p);c.drawLine(x+14,y-14,x+23,y-arm,p);p.setStrokeCap(Paint.Cap.BUTT);
        p.setShader(new LinearGradient(x-14,y-47,x+16,y-15,new int[]{0xFFC5D99A,0xFF819F62,0xFF566D4A},null,Shader.TileMode.CLAMP));c.drawOval(x-17,y-51,x+17,y-15,p);p.setShader(null);
        p.setColor(0xFFF3EBD4);c.drawCircle(x-7,y-39,6,p);c.drawCircle(x+8,y-38,5,p);
        p.setColor(0xFF202C2B);c.drawCircle(x-6,y-39,2.7f,p);c.drawCircle(x+9,y-38,2.4f,p);
        p.setColor(0xFF643D38);c.drawRoundRect(x-7,y-27,x+8,y-20,3,3,p);
        p.setColor(0xFFECE5CE);for(int i=0;i<4;i++)c.drawRect(x-4+i*3,y-26,x-2+i*3,y-23,p);
        p.setColor(0xFF9E3D3C);Path tie=new Path();tie.moveTo(x-2,y-18);tie.lineTo(x+3,y-18);tie.lineTo(x+1,y-4);tie.lineTo(x-1,y-7);tie.close();c.drawPath(tie,p);
        p.setColor(0xFFBE9870);p.setStrokeWidth(1.7f);c.drawLine(x-10,y-8,x-13,y+8,p);c.drawLine(x+12,y-9,x+16,y+7,p);
        // crude equipment variants by lane
        int lane=Math.round((y-BOARD_Y-CELL_H/2)/CELL_H);
        if(lane==0||lane==4){
            p.setColor(0xFFCE713D);Path cone=new Path();cone.moveTo(x-12,y-48);cone.lineTo(x+11,y-48);cone.lineTo(x+1,y-78);cone.close();c.drawPath(cone,p);
            p.setColor(0xFFE8B36B);c.drawRect(x-10,y-49,x+10,y-45,p);
        } else if(lane==1){
            p.setColor(0xFF858D98);c.drawRoundRect(x-19,y-65,x+18,y-45,6,6,p);p.setColor(0xFFB9C1C3);c.drawOval(x-15,y-68,x+15,y-53,p);
        } else if(lane==3){
            p.setColor(0xFF9BA7A3);c.drawRoundRect(x-34,y-28,x-18,y+19,3,3,p);p.setColor(0xFF383E45);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawRect(x-34,y-28,x-18,y+19,p);p.setStyle(Paint.Style.FILL);
        }
    }

    private void drawBoss(Canvas c) {
        if(bossHp<=0)return;
        float bob=(float)Math.sin(gameTime*1.7f)*4f;
        drawBossCreature(c,bossX,cellCenterY(2)+12+bob,1.14f,1f);
    }

    /** Original mossy seedpod creature drawn with paths and gradients, not extracted textures. */
    private void drawBossCreature(Canvas c,float x,float y,float s,float opacity) {
        c.save();c.translate(x,y);c.scale(s,s);int a=(int)(255*opacity);float breathe=(float)Math.sin(gameTime*2.2f)*3.2f;
        p.setColor((a<<24)|0x00201618);c.drawOval(-160,54,150,93,p);
        p.setColor((a<<24)|0x004D6136);p.setStrokeWidth(8);p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<9;i++){float lx=-118+i*29,ly=35+(i%2)*7;Path leg=new Path();leg.moveTo(lx,ly);leg.quadTo(lx-5,ly+24+breathe,lx+(i%2==0?-12:13),ly+47);leg.quadTo(lx+(i%2==0?-20:22),ly+52,lx+(i%2==0?-23:25),ly+43);c.drawPath(leg,p);}
        p.setStrokeCap(Paint.Cap.BUTT);
        Path body=new Path();body.moveTo(-147,25);body.quadTo(-170,-6,-137,-47);body.quadTo(-123,-91,-67,-82);body.quadTo(-37,-108,13,-82);
        body.quadTo(70,-101,117,-63);body.quadTo(161,-31,143,17);body.quadTo(124,67,65,61+breathe);
        body.quadTo(8,79,-46,61);body.quadTo(-112,70,-147,25);body.close();
        p.setShader(new LinearGradient(-104,-90,83,77,new int[]{0xFFB2C77A,0xFF78964F,0xFF52683C,0xFF35472F},null,Shader.TileMode.CLAMP));c.drawPath(body,p);p.setShader(null);
        p.setColor((a<<24)|0x006D5138);c.drawOval(-113,-82,-36,-40,p);c.drawOval(-12,-91,71,-48,p);c.drawOval(65,-73,131,-30,p);
        p.setColor((a<<24)|0x008B6844);c.drawOval(-96,-75,-59,-49,p);c.drawOval(-6,-85,29,-57,p);c.drawOval(83,-68,112,-42,p);
        p.setColor((a<<24)|0x00A7BF70);c.drawOval(-126,-25,-86,21,p);c.drawOval(-57,-60,-22,-19,p);c.drawOval(13,-61,56,-17,p);c.drawOval(80,-23,128,18,p);
        p.setColor((a<<24)|0x00515E39);c.drawOval(-119,-9,-90,11,p);c.drawOval(-48,-44,-29,-23,p);c.drawOval(25,-42,49,-18,p);c.drawOval(91,-2,119,15,p);
        // branching rotten veins
        p.setColor((a<<24)|0x00513F30);p.setStrokeWidth(3);
        Path vein=new Path();vein.moveTo(-78,-61);vein.quadTo(-58,-42,-67,-21);vein.quadTo(-79,-3,-56,12);c.drawPath(vein,p);
        vein.reset();vein.moveTo(8,-72);vein.quadTo(-7,-48,13,-32);vein.quadTo(35,-16,24,8);c.drawPath(vein,p);
        vein.reset();vein.moveTo(78,-51);vein.quadTo(57,-28,83,-12);vein.quadTo(97,3,77,28);c.drawPath(vein,p);
        p.setColor((a<<24)|0x003D2D2B);c.drawOval(-106,-40,-76,-8,p);c.drawOval(-28,3,3,32,p);c.drawOval(49,-48,75,-22,p);c.drawOval(101,12,123,33,p);
        p.setColor((a<<24)|0x00916C4B);c.drawOval(-101,-36,-82,-13,p);c.drawOval(-23,7,-4,25,p);c.drawOval(53,-44,70,-25,p);
        p.setColor((a<<24)|0x00523C30);c.drawCircle(-93,-25,4,p);c.drawCircle(-14,18,3,p);c.drawCircle(61,-35,3,p);
        // huge dark feeding hollow at the front
        float bite=38f+7f*(0.5f+0.5f*(float)Math.sin(gameTime*4.4f));p.setColor((a<<24)|0x00151B19);c.drawOval(-156,-4,-99,bite,p);p.setColor((a<<24)|0x003A171D);c.drawOval(-148,2,-109,bite-6,p);
        p.setColor((a<<24)|0x00D5B879);for(int i=0;i<6;i++)c.drawCircle(-143+i*7,4,2.5f,p);
        p.setColor((a<<24)|0x00E47756);c.drawCircle(-124,29,5,p);
        // helmeted infected head growing from its back
        p.setColor((a<<24)|0x005C7046);c.drawOval(91,-98,154,-30,p);p.setColor((a<<24)|0x00B5C39A);c.drawOval(93,-105,155,-57,p);
        p.setColor((a<<24)|0x00D3D0B5);c.drawArc(87,-118,160,-48,180,180,true,p);p.setColor((a<<24)|0x00767E7A);c.drawRoundRect(87,-119,160,-84,13,13,p);
        p.setColor((a<<24)|0x00282D2D);c.drawOval(109,-88,143,-56,p);
        p.setColor((a<<24)|0x00F2EBD4);c.drawCircle(119,-76,5,p);c.drawCircle(139,-75,5,p);
        p.setColor((a<<24)|0x001F2728);c.drawCircle(120,-76,2.3f,p);c.drawCircle(140,-75,2.3f,p);
        p.setColor((a<<24)|0x00783D35);c.drawRoundRect(120,-63,144,-55,4,4,p);
        // baby pods across its back
        for(int i=0;i<4;i++){float bx=-22+i*34,by=-76-(i%2)*10;p.setColor((a<<24)|0x004D7E43);c.drawOval(bx-13,by-9,bx+13,by+10,p);
            p.setColor((a<<24)|0x00A5C96C);c.drawOval(bx-9,by-8,bx+7,by+6,p);p.setColor((a<<24)|0x00233427);c.drawCircle(bx+6,by-1,3,p);p.setColor((a<<24)|0x00F2E6BF);c.drawCircle(bx+5,by-2,1.1f,p);}
        p.setColor((a<<24)|0x00526337);
        for(int i=0;i<10;i++){float tx=-91+i*20,dy=50+breathe;Path thorn=new Path();thorn.moveTo(tx,dy);thorn.quadTo(tx+4,dy+17,tx+10,dy+23);thorn.quadTo(tx+9,dy+8,tx,dy);thorn.close();c.drawPath(thorn,p);}
        p.setColor((a<<24)|0x007B9D57);p.setStrokeWidth(3);for(int i=0;i<4;i++){float lx=-61+i*32;c.drawLine(lx,57+breathe,lx-4,72+breathe,p);}
        c.restore();
    }

    private void drawWorm(Canvas c,float x,float y,float s) {
        c.save();c.translate(x,y);c.scale(s,s);float wave=(float)Math.sin(gameTime*10+x*0.02f);
        p.setColor(0x5530201B);c.drawOval(-5,9,52,17,p);
        for(int i=0;i<6;i++){float xx=i*8.6f,yy=(float)Math.sin(gameTime*8+i*0.72f+x*0.02f)*4;
            p.setShader(new LinearGradient(xx-6,yy-9,xx+7,yy+8,new int[]{0xFFB5D77C,0xFF679C4D,0xFF345D3D},null,Shader.TileMode.CLAMP));c.drawCircle(xx,yy,7.6f-i*0.42f,p);p.setShader(null);
            p.setColor(0xFF375E3A);c.drawLine(xx-2,yy+4,xx-5,yy+9,p);c.drawLine(xx+3,yy+4,xx+6,yy+8,p);p.setColor(0xFFD2E59A);c.drawCircle(xx-2,yy-3,1.8f,p);
        }
        float hx=42,hy=wave*2;p.setShader(new LinearGradient(hx-8,hy-12,hx+7,hy+10,new int[]{0xFFC5DF86,0xFF6CA04D,0xFF3C6A40},null,Shader.TileMode.CLAMP));c.drawOval(hx-10,hy-10,hx+11,hy+10,p);p.setShader(null);
        p.setColor(0xFFF1EBCF);c.drawCircle(hx+3,hy-5,3.7f,p);p.setColor(0xFF22362A);c.drawCircle(hx+4,hy-5,2,p);
        p.setColor(0xFF5A3035);c.drawArc(hx-3,hy-1,hx+11,hy+8,0,160,false,p);c.restore();
    }

    private void drawGlobs(Canvas c) {
        for(RotGlob g:globs){p.setColor(0x66552E55);c.drawCircle(g.x,g.y,20,p);
            p.setShader(new RadialGradient(g.x-4,g.y-6,17,new int[]{0xFFE8D68E,0xFF9CC05D,0xFF557C40,0xFF443A35},null,Shader.TileMode.CLAMP));c.drawOval(g.x-14,g.y-17,g.x+14,g.y+14,p);p.setShader(null);
            p.setColor(0xFF3D5639);c.drawCircle(g.x+5,g.y+7,3,p);p.setColor(0xFFEADBA7);c.drawCircle(g.x-6,g.y-9,3,p);
            p.setColor(0xFFB0CB6B);c.drawOval(g.x-3,g.y+9,g.x+4,g.y+18,p);
        }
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
        peaBurstTimer-=dt;
        if(peaBurstTimer<=0&&bossHp>0){
            int row=random.nextInt(ROWS);
            int spread=bossHp<bossMaxHp*0.5f?2:1;
            for(int rr=Math.max(0,row-spread);rr<=Math.min(ROWS-1,row+spread);rr++){
                globs.add(new RotGlob(bossX-73,cellCenterY(rr)-13,rr));
                addBurst(bossX-70,cellCenterY(rr)-13,0xFFB5D46A,5);
            }
            message=bossHp<bossMaxHp*0.5f?"Гнездо выпускает залп заражённых горошин!":"Заражённые горошины летят по газону!";
            messageTimer=2.2f;
            peaBurstTimer=bossHp<bossMaxHp*0.5f?5.5f:10.5f;
        }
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
        if(state==MENU){
            if(x>=615&&x<=935&&y>=125&&y<=414){
                int choice=Math.max(0,Math.min(3,(int)((y-126)/70)));
                startGame();
                if(choice==1){enemyTimer=2.8f;parasiteTimer=7f;message="МИНИ-ИГРЫ: быстрый натиск!";messageTimer=3.0f;}
                else if(choice==2){sun=650;enemyTimer=9f;message="ГОЛОВОЛОМКА: расставь защиту заранее.";messageTimer=3.0f;}
                else if(choice==3){enemyTimer=2.1f;parasiteTimer=5.5f;message="ВЫЖИВАНИЕ: атаки идут без передышки.";messageTimer=3.0f;}
                invalidate();return;
            }
            if(x>=300&&x<=430&&y>=390){menuNotice="ЗЕН-САД: здесь можно передохнуть между волнами.";invalidate();return;}
            if(x>=450&&x<=550&&y>=390){state=HELP;invalidate();return;}
            if(x>=600&&x<=690&&y>=430){menuNotice="МАГАЗИН: новые ростки появятся в следующем обновлении.";invalidate();return;}
            if(x>=690&&x<=790&&y>=430){menuNotice="НАСТРОЙКИ: звук и оформление будут добавлены отдельно.";invalidate();return;}
            if(x>=790&&x<=885&&y>=430){state=HELP;invalidate();return;}
            if(x>885&&y>=430){menuNotice="Чтобы выйти, используй кнопку Назад Android.";invalidate();return;}
            invalidate();return;
        }
        if(state==HELP){if(y>455)state=MENU;invalidate();return;}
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