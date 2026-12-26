package com.verity.roomrush;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Room Rush — an original offline 2D precision platformer.
 * All graphics are drawn with Canvas; no network access or external assets.
 */
public class MainActivity extends Activity {
    private GameView gameView;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(8, 13, 23));
        window.setNavigationBarColor(Color.rgb(8, 13, 23));
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyImmersive();
        gameView = new GameView(this);
        setContentView(gameView);
    }

    private void applyImmersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersive();
    }

    @Override protected void onPause() {
        if (gameView != null) gameView.pauseForBackground();
        super.onPause();
    }

    private static final class Platform {
        float x, y, width, height;
        Platform(float x, float y, float width, float height) {
            this.x=x; this.y=y; this.width=width; this.height=height;
        }
    }

    private static final class Hazard {
        float x, y, width, height;
        int kind;
        float phase;
        Hazard(float x, float y, float width, float height, int kind, float phase) {
            this.x=x; this.y=y; this.width=width; this.height=height;
            this.kind=kind; this.phase=phase;
        }
    }

    private static final class Shard {
        float x, y;
        boolean taken;
        Shard(float x, float y) { this.x=x; this.y=y; }
    }

    private final class GameView extends View {
        private static final int HOME=0, PLAYING=1, PAUSED=2, FAILED=3, CLEARED=4;
        private static final float PLAYER_W=25f, PLAYER_H=34f;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF playerRect = new RectF();
        private final RectF hazardRect = new RectF();
        private final SharedPreferences prefs;
        private final ArrayList<Platform> platforms = new ArrayList<>();
        private final ArrayList<Hazard> hazards = new ArrayList<>();
        private final ArrayList<Shard> shards = new ArrayList<>();

        private float density, screenW, screenH;
        private float groundY, worldWidth, cameraX;
        private float playerX, playerY, velocityX, velocityY;
        private float checkpointX, goalX;
        private float runSeconds, roomSeconds, lastFrameSeconds;
        private float sawClock;
        private boolean grounded, checkpointReached;
        private boolean holdLeft, holdRight, holdJump, jumpRequest;
        private boolean dailyMode;
        private boolean newRecord;
        private int screen=HOME;
        private int roomNumber=1;
        private int bestRoom;
        private int totalShards;
        private int runShards;
        private int skin;
        private int deaths;
        private long roomSeed;
        private Random random = new Random();
        private String dateKey = "";
        private int themeIndex;

        private final int[][] themes = {
                {0xff111c2c, 0xff1a3140, 0xff41d6c3, 0xffff6c72},
                {0xff21172e, 0xff38294c, 0xffc08aff, 0xffff9a73},
                {0xff102b32, 0xff194b4d, 0xff9be564, 0xffffc45c},
                {0xff2a1e18, 0xff4a3022, 0xffffbd72, 0xffff6d8d},
                {0xff17233a, 0xff263c5f, 0xff7ab8ff, 0xffff7db2}
        };
        private final int[] skins = {0xffffd66b, 0xff6ee7d2, 0xffb69bff, 0xffff8f9e};

        GameView(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            prefs = context.getSharedPreferences("room_rush_data", Context.MODE_PRIVATE);
            bestRoom = prefs.getInt("best_room", 0);
            totalShards = prefs.getInt("shards", 0);
            skin = prefs.getInt("skin", 0);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setFocusable(true);
        }

        private float dp(float value) { return value * density; }

        private void fill(int color) {
            paint.setColor(color);
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeWidth(1f);
            paint.clearShadowLayer();
        }

        private void stroke(int color, float width) {
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.clearShadowLayer();
        }

        private void text(Canvas c, String value, float x, float y, float size,
                          int color, boolean bold, Paint.Align align) {
            textPaint.setColor(color);
            textPaint.setTextSize(size);
            textPaint.setTextAlign(align);
            textPaint.setTypeface(Typeface.create("sans-serif-condensed",
                    bold ? Typeface.BOLD : Typeface.NORMAL));
            textPaint.clearShadowLayer();
            c.drawText(value, x, y, textPaint);
        }

        private void center(Canvas c, String value, float x, float y, float size,
                            int color, boolean bold) {
            text(c, value, x, y, size, color, bold, Paint.Align.CENTER);
        }

        private void rounded(Canvas c, float l, float t, float r, float b,
                             float radius, int color) {
            fill(color);
            c.drawRoundRect(l,t,r,b,radius,radius,paint);
        }

        private void line(Canvas c, float x1, float y1, float x2, float y2,
                          int color, float width) {
            stroke(color,width);
            c.drawLine(x1,y1,x2,y2,paint);
        }

        private RectF button(Canvas c, float cx, float cy, float width, float height,
                             String label, int accent, float textSize) {
            RectF r = new RectF(cx-width/2f,cy-height/2f,cx+width/2f,cy+height/2f);
            rounded(c,r.left,r.top,r.right,r.bottom,14,0xff17273a);
            stroke(accent,1.5f);
            c.drawRoundRect(r,14,14,paint);
            center(c,label,cx,cy+textSize*0.34f,textSize,Color.WHITE,true);
            return r;
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            screenW = getWidth() / density;
            screenH = getHeight() / density;
            canvas.save();
            canvas.scale(density,density);
            if (screen == HOME) drawHome(canvas);
            else if (screen == PLAYING) {
                updateGame();
                drawGame(canvas);
            } else if (screen == PAUSED) {
                drawGameWorld(canvas);
                drawPause(canvas);
            } else if (screen == FAILED) {
                drawGameWorld(canvas);
                drawResult(canvas,false);
            } else if (screen == CLEARED) {
                drawGameWorld(canvas);
                drawResult(canvas,true);
            }
            canvas.restore();
            postInvalidateDelayed(16);
        }

        private void drawHome(Canvas c) {
            drawBackdrop(c,0);
            float cx=screenW/2f;
            center(c,"VERITY PRESENTS",cx,screenH*0.16f,12,0xff8ca8c6,true);
            center(c,"ROOM RUSH",cx,screenH*0.31f,Math.min(54,screenW*0.075f),Color.WHITE,true);
            center(c,"ОДНА КОМНАТА. ЕЩЁ ОДНА ПОПЫТКА.",cx,screenH*0.39f,13,0xffb3c5d6,true);

            // Tiny pixel runner illustration.
            drawPixelRunner(c,cx-17,screenH*0.49f,1.1f,skins[skin],true);
            rounded(c,cx-100,screenH*0.55f,cx+100,screenH*0.56f,4,0xff36546b);
            rounded(c,cx-100,screenH*0.55f,cx-100+200*(Math.min(1f,bestRoom/20f)),screenH*0.56f,4,0xff41d6c3);

            float mainY=screenH*0.68f;
            button(c,cx,mainY,Math.min(330,screenW-56),54,"НАЧАТЬ ЗАБЕГ",0xff41d6c3,18);
            button(c,cx,mainY+67,Math.min(270,screenW-70),42,"ЧЕЛЛЕНДЖ ДНЯ",0xffbd91ff,14);

            text(c,"РЕКОРД: КОМНАТА "+Math.max(1,bestRoom),24,screenH-23,12,0xffa9bfd0,true,Paint.Align.LEFT);
            text(c,"✦ "+totalShards,screenW-24,screenH-23,13,0xffffd66b,true,Paint.Align.RIGHT);
            center(c,"СКИН: "+skinName(),cx,screenH-23,11,0xff9fb4c7,false);
            center(c,"Нажми на скин, чтобы сменить героя",cx,screenH-7,9,0xff667f98,false);
        }

        private String skinName() {
            String[] names={"СОЛНЕЧНЫЙ","МЯТНЫЙ","ЛАВАНДА","КОРАЛЛ"};
            return names[skin%names.length];
        }

        private void drawBackdrop(Canvas c,int theme) {
            int[] colors=themes[Math.floorMod(theme,themes.length)];
            fill(colors[0]);
            c.drawRect(0,0,screenW,screenH,paint);
            // Soft vertical light wells.
            fill(0x1829d7c5);
            c.drawCircle(screenW*0.18f,screenH*0.22f,screenH*0.55f,paint);
            fill(0x142e8dff);
            c.drawCircle(screenW*0.82f,screenH*0.18f,screenH*0.42f,paint);
            // Distant blocky skyline.
            float base=screenH-74;
            for(int i=0;i<14;i++) {
                float x=i*(screenW/12f)-24;
                float height=35+((i*37)%95);
                fill(colors[1]);
                c.drawRect(x,base-height,x+50,base,paint);
                fill(0x223ffffff);
                c.drawRect(x+8,base-height+13,x+13,base-height+18,paint);
                c.drawRect(x+28,base-height+29,x+33,base-height+34,paint);
            }
            // Floating pixels.
            for(int i=0;i<34;i++) {
                float x=(i*83f+29f)%screenW;
                float y=(i*47f+23f)%(screenH*0.72f);
                fill(i%3==0?0x66ffffff:0x335ed6d0);
                c.drawRect(x,y,x+2.5f,y+2.5f,paint);
            }
            fill(colors[2]);
            c.drawRect(0,base,screenW,base+3,paint);
        }

        private void startRun(boolean daily) {
            dailyMode=daily;
            roomNumber=1;
            runShards=0;
            deaths=0;
            runSeconds=0;
            dateKey=new SimpleDateFormat("yyyyMMdd",Locale.US).format(new Date());
            roomSeed=daily ? (long)dateKey.hashCode()*7919L : System.nanoTime();
            prepareRoom();
            screen=PLAYING;
            lastFrameSeconds=System.nanoTime()/1_000_000_000f;
            invalidate();
        }

        private void prepareRoom() {
            screenH=Math.max(300,screenH);
            groundY=screenH-78;
            cameraX=0;
            playerX=62;
            playerY=groundY-PLAYER_H;
            velocityX=0;
            velocityY=0;
            grounded=true;
            checkpointReached=false;
            checkpointX=worldWidth*0.52f;
            worldWidth=1760+Math.min(roomNumber,12)*45;
            checkpointX=worldWidth*0.53f;
            goalX=worldWidth-74;
            platforms.clear();
            hazards.clear();
            shards.clear();
            random=new Random(roomSeed+(long)roomNumber*104729L);
            themeIndex=(roomNumber-1+(dailyMode?2:0))%themes.length;

            // Floating stepping stones, with safe gaps between them.
            int platformCount=6+Math.min(4,roomNumber/3);
            for(int i=0;i<platformCount;i++) {
                float x=210+i*225+random.nextInt(55);
                float y=groundY-(72+random.nextInt(88));
                float pw=92+random.nextInt(53);
                platforms.add(new Platform(x,y,pw,15));
                if(i%2==0) shards.add(new Shard(x+pw*0.5f,y-27));
            }

            // Floor spikes and a few moving saws. The opening is intentionally safe.
            int hazardCount=5+Math.min(5,roomNumber/2);
            for(int i=0;i<hazardCount;i++) {
                float x=245+i*245+random.nextInt(45);
                int kind=(i+roomNumber)%4==0?1:0;
                if(kind==0) hazards.add(new Hazard(x,groundY-22,48,22,0,random.nextFloat()*6.28f));
                else hazards.add(new Hazard(x,groundY-37,38,38,1,random.nextFloat()*6.28f));
            }

            // Small rewards close to the route, but not inside a hazard.
            for(int i=0;i<4;i++) {
                float x=380+i*340+random.nextInt(85);
                float y=groundY-45-random.nextInt(70);
                shards.add(new Shard(x,y));
            }
            roomSeconds=0;
            sawClock=0;
            newRecord=false;
        }

        private void updateGame() {
            float now=System.nanoTime()/1_000_000_000f;
            float dt=now-lastFrameSeconds;
            lastFrameSeconds=now;
            dt=Math.max(0.001f,Math.min(0.034f,dt));
            roomSeconds+=dt;
            runSeconds+=dt;
            sawClock+=dt;

            float speed=255+Math.min(70,roomNumber*4);
            float target=0;
            if(holdLeft) target-=speed;
            if(holdRight) target+=speed;
            if(target!=0) velocityX += (target-velocityX)*Math.min(1f,dt*10f);
            else velocityX *= Math.max(0f,1f-dt*8f);
            if(Math.abs(velocityX)<3) velocityX=0;
            if(jumpRequest && grounded) {
                velocityY=-535;
                grounded=false;
            }
            jumpRequest=false;

            float previousBottom=playerY+PLAYER_H;
            playerX+=velocityX*dt;
            playerX=Math.max(12,Math.min(worldWidth-PLAYER_W-8,playerX));
            velocityY+=1420*dt;
            playerY+=velocityY*dt;
            grounded=false;

            if(playerY+PLAYER_H>=groundY) {
                playerY=groundY-PLAYER_H;
                velocityY=0;
                grounded=true;
            }
            if(velocityY>=0) {
                for(Platform platform:platforms) {
                    if(previousBottom<=platform.y+3
                            && playerY+PLAYER_H>=platform.y
                            && playerX+PLAYER_W>platform.x+4
                            && playerX<platform.x+platform.width-4) {
                        playerY=platform.y-PLAYER_H;
                        velocityY=0;
                        grounded=true;
                    }
                }
            }

            // Collect glowing shards.
            for(Shard shard:shards) {
                if(!shard.taken) {
                    float dx=(playerX+PLAYER_W/2f)-shard.x;
                    float dy=(playerY+PLAYER_H/2f)-shard.y;
                    if(dx*dx+dy*dy<29*29) {
                        shard.taken=true;
                        runShards++;
                        totalShards++;
                        prefs.edit().putInt("shards",totalShards).apply();
                    }
                }
            }

            // Checkpoint marker saves the current room position after a fall.
            if(!checkpointReached && playerX>checkpointX) checkpointReached=true;

            // Hazard collision with a slightly forgiving player hitbox.
            playerRect.set(playerX+5,playerY+5,playerX+PLAYER_W-4,playerY+PLAYER_H-2);
            for(Hazard hazard:hazards) {
                if(hazard.kind==0) {
                    hazardRect.set(hazard.x+7,hazard.y+8,hazard.x+hazard.width-7,hazard.y+hazard.height);
                    if(RectF.intersects(playerRect,hazardRect)) {
                        failRun();
                        return;
                    }
                } else {
                    float cx=hazard.x+hazard.width/2f;
                    float cy=hazard.y+hazard.height/2f;
                    float dx=(playerX+PLAYER_W/2f)-cx;
                    float dy=(playerY+PLAYER_H/2f)-cy;
                    float radius=20;
                    if(dx*dx+dy*dy<radius*radius) {
                        failRun();
                        return;
                    }
                }
            }

            if(playerX+PLAYER_W>=goalX) {
                clearRoom();
                return;
            }

            float desiredCamera=playerX-screenW*0.34f;
            cameraX=Math.max(0,Math.min(worldWidth-screenW,desiredCamera));
        }

        private void failRun() {
            screen=FAILED;
            deaths++;
            holdLeft=holdRight=holdJump=false;
            newRecord=false;
            invalidate();
        }

        private void clearRoom() {
            screen=CLEARED;
            if(roomNumber>bestRoom) {
                bestRoom=roomNumber;
                prefs.edit().putInt("best_room",bestRoom).apply();
                newRecord=true;
            } else newRecord=false;
            holdLeft=holdRight=holdJump=false;
            invalidate();
        }

        private void nextRoom() {
            if(dailyMode && roomNumber>=3) {
                dailyMode=false;
                screen=HOME;
                prefs.edit().putString("daily_done",dateKey).apply();
                return;
            }
            roomNumber++;
            roomSeed+=0x9E3779B97F4A7C15L;
            prepareRoom();
            screen=PLAYING;
            lastFrameSeconds=System.nanoTime()/1_000_000_000f;
        }

        private void retryRoom() {
            if(!checkpointReached) {
                prepareRoom();
            } else {
                float savedX=checkpointX;
                prepareRoom();
                playerX=savedX;
                playerY=groundY-PLAYER_H;
                cameraX=Math.max(0,playerX-screenW*0.34f);
                checkpointReached=true;
            }
            screen=PLAYING;
            lastFrameSeconds=System.nanoTime()/1_000_000_000f;
        }

        private void drawGame(Canvas c) {
            drawGameWorld(c);
        }

        private void drawGameWorld(Canvas c) {
            drawBackdrop(c,themeIndex);
            c.save();
            c.translate(-cameraX,0);

            // Main floor and segmented platform edges.
            fill(themes[themeIndex][1]);
            c.drawRect(0,groundY,worldWidth,screenH+20,paint);
            fill(themes[themeIndex][2]);
            c.drawRect(0,groundY,worldWidth,groundY+4,paint);
            for(int x=0;x<worldWidth;x+=54) {
                fill(0x263ffffff);
                c.drawRect(x+4,groundY+18,x+7,groundY+21,paint);
                c.drawRect(x+27,groundY+36,x+30,groundY+39,paint);
            }

            for(Platform platform:platforms) {
                rounded(c,platform.x,platform.y,platform.x+platform.width,platform.y+platform.height,4,0xff26394b);
                fill(themes[themeIndex][2]);
                c.drawRect(platform.x,platform.y,platform.x+platform.width,platform.y+4,paint);
                fill(0x33ffffff);
                c.drawRect(platform.x+10,platform.y+8,platform.x+24,platform.y+10,paint);
            }

            for(Hazard hazard:hazards) {
                if(hazard.kind==0) drawSpikes(c,hazard.x,hazard.y,hazard.width,hazard.height);
                else drawSaw(c,hazard.x+hazard.width/2f,hazard.y+hazard.height/2f,17,sawClock+hazard.phase);
            }

            // Checkpoint beacon.
            fill(checkpointReached?0xff67e8a4:0xff74889b);
            c.drawRect(checkpointX,groundY-53,checkpointX+4,groundY,paint);
            fill(checkpointReached?0xff67e8a4:0xff607b91);
            path.reset();
            path.moveTo(checkpointX+4,groundY-52);
            path.lineTo(checkpointX+31,groundY-44);
            path.lineTo(checkpointX+4,groundY-35);
            path.close();
            c.drawPath(path,paint);

            // Exit gate.
            rounded(c,goalX,groundY-82,goalX+48,groundY,9,0xff142638);
            stroke(themes[themeIndex][2],3);
            c.drawRoundRect(goalX,groundY-82,goalX+48,groundY,9,9,paint);
            fill(0x333ffffff);
            c.drawRect(goalX+9,groundY-68,goalX+39,groundY-8,paint);
            fill(themes[themeIndex][2]);
            c.drawCircle(goalX+24,groundY-43,5,paint);

            for(Shard shard:shards) {
                if(!shard.taken) drawShard(c,shard.x,shard.y,sawClock);
            }

            drawPixelRunner(c,playerX,playerY,1f,skins[skin],false);
            c.restore();

            drawHud(c);
            drawControls(c);
        }

        private void drawSpikes(Canvas c,float x,float y,float width,float height) {
            int count=Math.max(2,(int)(width/12));
            float step=width/count;
            fill(themes[themeIndex][3]);
            for(int i=0;i<count;i++) {
                path.reset();
                path.moveTo(x+i*step,y+height);
                path.lineTo(x+i*step+step*0.5f,y+1);
                path.lineTo(x+(i+1)*step,y+height);
                path.close();
                c.drawPath(path,paint);
            }
            fill(0xff402a35);
            c.drawRect(x,y+height-3,x+width,y+height,paint);
        }

        private void drawSaw(Canvas c,float cx,float cy,float radius,float phase) {
            c.save();
            c.rotate((phase*105)%360,cx,cy);
            fill(0xffbac9d6);
            for(int i=0;i<8;i++) {
                c.save();
                c.rotate(i*45,cx,cy);
                path.reset();
                path.moveTo(cx-4,cy-radius);
                path.lineTo(cx+4,cy-radius);
                path.lineTo(cx+7,cy-radius+13);
                path.lineTo(cx-7,cy-radius+13);
                path.close();
                c.drawPath(path,paint);
                c.restore();
            }
            fill(0xff5d7187);
            c.drawCircle(cx,cy,radius-4,paint);
            fill(0xff1b2b3c);
            c.drawCircle(cx,cy,6,paint);
            fill(0xffff6c72);
            c.drawCircle(cx,cy,2.4f,paint);
            c.restore();
        }

        private void drawShard(Canvas c,float x,float y,float time) {
            c.save();
            c.rotate((float)Math.sin(time*2.7f+x*0.01f)*10,x,y);
            fill(0x5541d6c3);
            c.drawCircle(x,y,13,paint);
            fill(0xffffd66b);
            path.reset();
            path.moveTo(x,y-9);
            path.lineTo(x+7,y);
            path.lineTo(x,y+9);
            path.lineTo(x-7,y);
            path.close();
            c.drawPath(path,paint);
            fill(Color.WHITE);
            c.drawCircle(x-1,y-2,1.8f,paint);
            c.restore();
        }

        private void drawPixelRunner(Canvas c,float x,float y,float scale,int color,boolean idle) {
            c.save();
            c.translate(x,y);
            c.scale(scale,scale);
            // Shadow
            fill(0x55000000);
            c.drawOval(-2,PLAYER_H-1,PLAYER_W+5,PLAYER_H+5,paint);
            // Backpack and body
            fill(0xff182535);
            c.drawRect(2,15,8,27,paint);
            fill(color);
            c.drawRect(8,13,19,27,paint);
            fill(0xfff0f3f5);
            c.drawRect(17,16,20,19,paint);
            // Head and visor
            fill(0xff26384b);
            c.drawRect(7,2,21,15,paint);
            fill(0xffffe3bd);
            c.drawRect(9,4,19,13,paint);
            fill(0xff26384b);
            c.drawRect(15,7,20,11,paint);
            // Legs animate in two crisp poses.
            int step=(int)(sawClock*9)%2;
            fill(0xff172538);
            if(idle || step==0) {
                c.drawRect(8,26,12,33,paint);
                c.drawRect(16,26,21,32,paint);
                fill(0xffd5e0e9);
                c.drawRect(6,31,13,34,paint);
                c.drawRect(16,30,23,33,paint);
            } else {
                c.drawRect(7,26,12,31,paint);
                c.drawRect(15,25,19,34,paint);
                fill(0xffd5e0e9);
                c.drawRect(5,29,12,32,paint);
                c.drawRect(14,32,22,35,paint);
            }
            // Tiny antenna / highlight.
            fill(0xffffd66b);
            c.drawRect(12,0,15,3,paint);
            c.restore();
        }

        private void drawHud(Canvas c) {
            rounded(c,16,13,screenW-16,55,12,0xdd0a1422);
            center(c,dailyMode?"ЧЕЛЛЕНДЖ ДНЯ":"ROOM RUSH",screenW*0.19f,37,12,0xff9db5c8,true);
            center(c,"КОМНАТА "+roomNumber,screenW*0.48f,37,15,Color.WHITE,true);
            text(c,"✦ "+runShards,screenW*0.77f,37,13,0xffffd66b,true,Paint.Align.CENTER);
            // Progress strip.
            rounded(c,screenW*0.35f,58,screenW*0.65f,62,4,0xff1a2c3d);
            rounded(c,screenW*0.35f,58,screenW*0.35f+(screenW*0.30f)*(playerX/worldWidth),62,4,themes[themeIndex][2]);
            // Pause button.
            rounded(c,screenW-58,72,screenW-18,108,10,0x990c1725);
            text(c,"Ⅱ",screenW-38,96,18,Color.WHITE,true,Paint.Align.CENTER);
        }

        private void drawControls(Canvas c) {
            float base=screenH-51;
            drawControlCircle(c,58,base,"◀",holdLeft);
            drawControlCircle(c,136,base,"▶",holdRight);
            drawControlCircle(c,screenW-70,base,"↑",holdJump);
            center(c,"ДВИЖЕНИЕ",98,screenH-12,8,0xff7890a5,true);
            center(c,"ПРЫЖОК",screenW-70,screenH-12,8,0xff7890a5,true);
        }

        private void drawControlCircle(Canvas c,float x,float y,String label,boolean active) {
            fill(active?0xcc2d6570:0x9930475d);
            c.drawCircle(x,y,27,paint);
            stroke(active?0xff80f0dd:0xff58748d,1.5f);
            c.drawCircle(x,y,27,paint);
            center(c,label,x,y+7,21,Color.WHITE,true);
        }

        private void drawPause(Canvas c) {
            fill(0xbb050b13);
            c.drawRect(0,0,screenW,screenH,paint);
            float cx=screenW/2f, cy=screenH/2f;
            rounded(c,cx-190,cy-118,cx+190,cy+118,20,0xff142438);
            center(c,"ПАУЗА",cx,cy-55,28,Color.WHITE,true);
            button(c,cx,cy+5,230,48,"ПРОДОЛЖИТЬ",0xff41d6c3,16);
            button(c,cx,cy+68,180,40,"В МЕНЮ",0xff8199b0,13);
        }

        private void drawResult(Canvas c,boolean success) {
            fill(0xc9070d16);
            c.drawRect(0,0,screenW,screenH,paint);
            float cx=screenW/2f, cy=screenH/2f;
            rounded(c,cx-210,cy-142,cx+210,cy+142,22,0xff142438);
            if(success) {
                center(c,dailyMode&&roomNumber>=3?"ЧЕЛЛЕНДЖ ПРОЙДЕН!":"КОМНАТА ПРОЙДЕНА",cx,cy-83,24,0xff75edc9,true);
                center(c,"Время: "+String.format(Locale.US,"%.1f",roomSeconds)+" сек.",cx,cy-49,14,0xffc0d0de,false);
                center(c,"Собрано осколков: "+runShards,cx,cy-25,13,0xffffd66b,true);
                if(newRecord) center(c,"НОВЫЙ РЕКОРД!",cx,cy+1,14,0xffffd66b,true);
                button(c,cx,cy+55,260,48,dailyMode&&roomNumber>=3?"ЗАВЕРШИТЬ":"СЛЕДУЮЩАЯ КОМНАТА",0xff41d6c3,15);
                button(c,cx,cy+111,150,34,"В МЕНЮ",0xff8199b0,12);
            } else {
                center(c,"ПОПЫТКА ОКОНЧЕНА",cx,cy-82,24,0xffff8b91,true);
                center(c,"Комната "+roomNumber+" · "+String.format(Locale.US,"%.1f",roomSeconds)+" сек.",cx,cy-46,14,0xffc0d0de,false);
                if(checkpointReached) center(c,"Чекпоинт сохранён — продолжай отсюда",cx,cy-17,11,0xff75edc9,false);
                else center(c,"Попробуй ещё раз — маршрут уже знаком",cx,cy-17,11,0xffa8bacb,false);
                button(c,cx,cy+42,235,48,checkpointReached?"ВОЗРОДИТЬСЯ":"ПОВТОРИТЬ КОМНАТУ",0xff41d6c3,15);
                button(c,cx,cy+101,150,34,"В МЕНЮ",0xff8199b0,12);
            }
        }

        private void drawPauseButtonHitArea(Canvas c) { }

        private void pauseForBackground() {
            if(screen==PLAYING) {
                screen=PAUSED;
                holdLeft=holdRight=holdJump=false;
            }
        }

        private void goHome() {
            screen=HOME;
            holdLeft=holdRight=holdJump=false;
            invalidate();
        }

        private boolean inside(float x,float y,float cx,float cy,float width,float height) {
            return x>=cx-width/2f && x<=cx+width/2f && y>=cy-height/2f && y<=cy+height/2f;
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x=event.getX()/density;
            float y=event.getY()/density;
            int action=event.getActionMasked();

            if(screen==HOME) {
                if(action==MotionEvent.ACTION_UP) {
                    float cx=screenW/2f;
                    if(y>screenH*0.60f && y<screenH*0.75f) startRun(false);
                    else if(y>=screenH*0.75f && y<screenH*0.91f) startRun(true);
                    else if(y>screenH-52 && Math.abs(x-cx)<screenW*0.28f) {
                        skin=(skin+1)%skins.length;
                        prefs.edit().putInt("skin",skin).apply();
                    }
                    invalidate();
                }
                return true;
            }

            if(screen==PAUSED || screen==FAILED || screen==CLEARED) {
                if(action==MotionEvent.ACTION_UP) {
                    float cx=screenW/2f, cy=screenH/2f;
                    if(screen==PAUSED) {
                        if(inside(x,y,cx,cy+5,230,48)) {
                            screen=PLAYING;
                            lastFrameSeconds=System.nanoTime()/1_000_000_000f;
                        } else if(inside(x,y,cx,cy+68,180,40)) goHome();
                    } else if(screen==FAILED) {
                        if(inside(x,y,cx,cy+42,250,52)) retryRoom();
                        else if(inside(x,y,cx,cy+101,170,42)) goHome();
                    } else {
                        if(inside(x,y,cx,cy+55,270,54)) nextRoom();
                        else if(inside(x,y,cx,cy+111,170,42)) goHome();
                    }
                    invalidate();
                }
                return true;
            }

            if(screen==PLAYING) {
                if(action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN) {
                    if(x>screenW-86 && y<125) {
                        screen=PAUSED;
                        holdLeft=holdRight=holdJump=false;
                        invalidate();
                        return true;
                    }
                    if(x>screenW*0.67f && y>screenH*0.48f) jumpRequest=true;
                }
                if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP
                        || action==MotionEvent.ACTION_MOVE || action==MotionEvent.ACTION_DOWN
                        || action==MotionEvent.ACTION_POINTER_DOWN) {
                    boolean left=false,right=false,jump=false;
                    int skip=(action==MotionEvent.ACTION_POINTER_UP)?event.getActionIndex():-1;
                    for(int i=0;i<event.getPointerCount();i++) {
                        if(i==skip) continue;
                        float tx=event.getX(i)/density;
                        float ty=event.getY(i)/density;
                        if(ty>screenH*0.52f) {
                            if(tx<screenW*0.12f) left=true;
                            else if(tx<screenW*0.26f) right=true;
                            else if(tx>screenW*0.67f) jump=true;
                        }
                    }
                    holdLeft=left;
                    holdRight=right;
                    holdJump=jump;
                    if(action==MotionEvent.ACTION_UP) {
                        holdLeft=holdRight=holdJump=false;
                    }
                    invalidate();
                }
                return true;
            }
            return true;
        }
    }
}
