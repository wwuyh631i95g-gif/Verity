package com.verity.craftworld2d;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.Base64;
import android.view.MotionEvent;
import android.view.View;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Random;

/**
 * Fresh, self-contained 2D sandbox. Artwork comes from the user's supplied atlases.
 * No code or art is copied from the repository's older Minecraft projects.
 */
public final class GameView extends View {
    private static final int WORLD_W = 320, WORLD_H = 52, TS = 32, MOB_TOTAL = 84;
    private static final int DIM_OVERWORLD=0, DIM_NETHER=1, DIM_END=2;
    private static final int AIR=0, GRASS=1, DIRT=2, STONE=3, DEEP=4, SAND=5,
            WATER=6, WOOD=7, LEAVES=8, BRICK=9, LAVA=10, ORE=11, ICE=12,
            NETHERRACK=13, SOUL_SAND=14, END_STONE=15, OBSIDIAN=16, PORTAL=17, BEDROCK=18;
    private static final int[] HOTBAR={GRASS,DIRT,STONE,SAND,WOOD,BRICK};
    private static final String[] BLOCK_NAMES={"Воздух","Трава","Земля","Камень","Скала","Песок",
            "Вода","Дерево","Листва","Кирпич","Лава","Руда","Лёд","Незерак","Песок душ",
            "Камень Края","Обсидиан","Портал","Бедрок"};

    private final Paint p = new Paint();
    private final Paint ui = new Paint();
    private final Paint art = new Paint();
    private final SharedPreferences prefs;
    private final int[][] world = new int[WORLD_W][WORLD_H];
    private final int[] surface = new int[WORLD_W];
    private final int[] biome = new int[WORLD_W];
    private final ArrayList<Mob> mobs = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private final ArrayList<Projectile> projectiles = new ArrayList<>();
    private Bitmap mobAtlas, simpleAtlas, advancedAtlas;
    private final Rect src = new Rect();
    private final Rect dst = new Rect();

    private float playerX, playerY, vx, vy, cameraX, cameraY;
    private float health=20, hunger=20, exp=0;
    private boolean grounded, facingRight=true;
    private boolean leftHeld, rightHeld, jumpHeld, jumpWasDown, digHeld, placeHeld, hitHeld;
    private boolean settingsOpen, inventoryOpen, worldMenuOpen, helpOpen, advanced=true, paused=false;
    private int dimension=DIM_OVERWORLD;
    private int selected=1, dayTick=0, mineClock=0, hitClock=0, saveClock=0;
    private int[] counts = new int[19];
    private long lastFrame=0, elapsed=0, seed=928374L;
    private int worldChanges=0;
    private String toast="";
    private long toastUntil=0;
    private float swing=0, playerWalk=0, portalPulse=0;
    private float dragonHealth=100;

    private final RectF leftRect=new RectF(), rightRect=new RectF(), jumpRect=new RectF(),
            digRect=new RectF(), placeRect=new RectF(), hitRect=new RectF(),
            settingsRect=new RectF(), invRect=new RectF(), worldRect=new RectF(), helpRect=new RectF();
    private float vw=1, vh=1;

    private enum MobRole {
        BLAZE, GHAST, PIGLIN, HOGLIN, MAGMA_CUBE, ENDERMAN, CREEPER, SKELETON,
        SPIDER, SLIME, SHULKER, WARDEN, DRAGON, PHANTOM, RAVAGER, GUARDIAN,
        WITCH, ZOMBIE, DROWNED, SILVERFISH, GOLEM, SNOW_GOLEM, VILLAGER,
        ALLAY, GOAT, BEE, BAT, FROG, PUFFERFISH, SQUID, FISH, DOLPHIN,
        TURTLE, HORSE, COW, PIG, SHEEP, CHICKEN, WOLF, CAT, FOX, CAMEL,
        LLAMA, PARROT, POLAR_BEAR, RABBIT, AXOLOTL, PASSIVE
    }
    private static final class Mob {
        int id;
        float x,y,vx,vy;
        int direction=1, mood, hp=3;
        float phase, animTime, attackTimer, charge;
        boolean onGround, alive=true, teleported;
        Mob(int id,float x,float y,Random r) {
            this.id=id; this.x=x; this.y=y; phase=r.nextFloat()*6.28f; mood=r.nextInt(240);
        }
    }
    private static final class Particle {
        float x,y,vx,vy,life;
        int color, size=3;
        Particle(float x,float y,float vx,float vy,int c) {
            this.x=x;this.y=y;this.vx=vx;this.vy=vy;life=1;color=c;
        }
    }
    private static final class Projectile {
        float x,y,vx,vy,life=3,phase;
        int type,damage;
        Projectile(float x,float y,float vx,float vy,int type,int damage) {
            this.x=x;this.y=y;this.vx=vx;this.vy=vy;this.type=type;this.damage=damage;
        }
    }

    public GameView(Context context) {
        super(context);
        prefs=context.getSharedPreferences("craftworld2d_save",Context.MODE_PRIVATE);
        advanced=prefs.getBoolean("advanced",true);
        p.setAntiAlias(false); p.setFilterBitmap(false); p.setDither(false);
        ui.setAntiAlias(false); ui.setFilterBitmap(false);
        art.setAntiAlias(false); art.setFilterBitmap(false);
        setFocusable(true);
        loadArt();
        if (!loadGame()) generateWorld();
        post(frameLoop);
    }

    private void loadArt() {
        try (InputStream a=getContext().getAssets().open("mobs.webp");
             InputStream b=getContext().getAssets().open("blocks_simple.png");
             InputStream d=getContext().getAssets().open("blocks_advanced.png")) {
            BitmapFactory.Options o=new BitmapFactory.Options(); o.inScaled=false;
            mobAtlas=BitmapFactory.decodeStream(a,null,o);
            simpleAtlas=BitmapFactory.decodeStream(b,null,o);
            advancedAtlas=BitmapFactory.decodeStream(d,null,o);
        } catch(Exception e) {
            toast("Не удалось открыть атласы: "+e.getMessage());
        }
    }

    private final Runnable frameLoop=new Runnable() {
        @Override public void run() {
            long now=SystemClock.uptimeMillis();
            float dt=lastFrame==0?0.016f:Math.min(0.035f,(now-lastFrame)/1000f);
            lastFrame=now;
            if (!paused) update(dt);
            invalidate();
            postDelayed(this,16);
        }
    };

    private void generateWorld() {
        Random r=new Random(seed + dimension*99173L);
        mobs.clear(); particles.clear(); projectiles.clear();
        for(int x=0;x<WORLD_W;x++){surface[x]=WORLD_H-3;biome[x]=0;for(int y=0;y<WORLD_H;y++)world[x][y]=AIR;}
        if(dimension==DIM_OVERWORLD)generateOverworld(r);
        else if(dimension==DIM_NETHER)generateNether(r);
        else generateEnd(r);
        playerX=(dimension==DIM_END?116:12)*TS;
        int spawnX=Math.max(0,Math.min(WORLD_W-1,(int)(playerX/TS)));
        playerY=surface[spawnX]*TS-48;
        health=20;hunger=20;dragonHealth=100;dayTick=0;
        if(counts[GRASS]==0){counts[GRASS]=80;counts[DIRT]=80;counts[STONE]=60;counts[SAND]=24;
            counts[WOOD]=35;counts[BRICK]=24;counts[NETHERRACK]=80;counts[END_STONE]=48;counts[OBSIDIAN]=16;counts[PORTAL]=4;}
        spawnMobs(r);
        toast(dimensionName()+" создано. Кнопки управления показаны на экране.");
        saveGame();
    }

    private void generateOverworld(Random r) {
        for(int x=0;x<WORLD_W;x++) {
            biome[x]=(x/38)%5;
            int h=22+(int)(Math.sin(x*.071)*3)+(int)(Math.sin(x*.19)*2)+r.nextInt(3)-1;
            if(biome[x]==1)h++;if(biome[x]==2)h--;if(biome[x]==3)h-=3;if(biome[x]==4)h+=2;
            surface[x]=Math.max(14,Math.min(32,h));
            for(int y=0;y<WORLD_H;y++) {
                if(y<surface[x])world[x][y]=AIR;
                else if(y==surface[x])world[x][y]=(biome[x]==1?SAND:(biome[x]==2?ICE:(biome[x]==3?STONE:GRASS)));
                else if(y<surface[x]+4)world[x][y]=(biome[x]==1?SAND:(biome[x]==3?STONE:DIRT));
                else if(y>WORLD_H-5)world[x][y]=BEDROCK;
                else world[x][y]=(y>surface[x]+17?DEEP:STONE);
            }
        }
        for(int i=0;i<165;i++) {
            int cx=4+r.nextInt(WORLD_W-8),cy=surface[cx]+5+r.nextInt(24),rx=2+r.nextInt(5),ry=1+r.nextInt(3);
            for(int x=Math.max(1,cx-rx);x<Math.min(WORLD_W-1,cx+rx);x++)
                for(int y=Math.max(1,cy-ry);y<Math.min(WORLD_H-2,cy+ry);y++)
                    if(((x-cx)*(x-cx))/(float)(rx*rx)+((y-cy)*(y-cy))/(float)(ry*ry)<1f&&world[x][y]!=BEDROCK)world[x][y]=AIR;
        }
        for(int i=0;i<260;i++){int x=2+r.nextInt(WORLD_W-4),y=surface[x]+4+r.nextInt(26);if(y<WORLD_H-4&&world[x][y]==STONE&&r.nextInt(100)<38)world[x][y]=ORE;}
        for(int pond=0;pond<8;pond++) {
            int cx=18+r.nextInt(WORLD_W-36),half=3+r.nextInt(5),level=surface[cx]+1;
            for(int x=Math.max(1,cx-half);x<=Math.min(WORLD_W-2,cx+half);x++) {
                surface[x]=Math.min(surface[x],level);
                for(int y=level;y<Math.min(WORLD_H-5,level+2);y++)world[x][y]=WATER;
                if(world[x][level+2]==GRASS||world[x][level+2]==DIRT)world[x][level+2]=DIRT;
            }
        }
        for(int x=5;x<WORLD_W-5;x++)if(biome[x]!=1&&r.nextInt(100)<9&&world[x][surface[x]-1]==AIR) {
            int trunk=3+r.nextInt(3);for(int t=1;t<=trunk;t++)world[x][surface[x]-t]=WOOD;
            int top=surface[x]-trunk;
            for(int dx=-2;dx<=2;dx++)for(int dy=-2;dy<=1;dy++) {
                int xx=x+dx,yy=top+dy;
                if(xx>0&&xx<WORLD_W&&yy>0&&yy<WORLD_H&&world[xx][yy]==AIR&&Math.abs(dx)+Math.abs(dy)<5)world[xx][yy]=LEAVES;
            }
        }
    }

    private void generateNether(Random r) {
        for(int x=0;x<WORLD_W;x++) {
            surface[x]=34+(int)(Math.sin(x*.09)*2);
            for(int y=0;y<WORLD_H;y++) {
                if(y<5||y>=49)world[x][y]=BEDROCK;
                else if(y>=surface[x]||y>=8&&y<=11)world[x][y]=NETHERRACK;
                else world[x][y]=AIR;
            }
        }
        for(int i=0;i<55;i++) {
            int cx=8+r.nextInt(WORLD_W-16),cy=14+r.nextInt(18),rx=3+r.nextInt(12),ry=2+r.nextInt(5);
            for(int x=Math.max(1,cx-rx);x<Math.min(WORLD_W-1,cx+rx);x++)
                for(int y=Math.max(6,cy-ry);y<Math.min(47,cy+ry);y++)
                    if(((x-cx)*(x-cx))/(float)(rx*rx)+((y-cy)*(y-cy))/(float)(ry*ry)<1f)world[x][y]=AIR;
        }
        for(int x=0;x<WORLD_W;x++) {
            for(int y=surface[x];y<Math.min(48,surface[x]+2);y++)world[x][y]=NETHERRACK;
            if(r.nextInt(100)<12)for(int y=surface[x]-2;y<surface[x];y++)if(y>5)world[x][y]=SOUL_SAND;
        }
        for(int i=0;i<30;i++) {
            int x=4+r.nextInt(WORLD_W-8),y=29+r.nextInt(17);
            if(world[x][y]==AIR){world[x][y]=LAVA;if(world[x+1][y]==AIR)world[x+1][y]=LAVA;if(world[x][y-1]==AIR)world[x][y-1]=LAVA;}
        }
    }

    private void generateEnd(Random r) {
        for(int x=0;x<WORLD_W;x++)surface[x]=WORLD_H-3;
        makeEndIsland(160,34,72,12);makeEndIsland(48,31,18,6);makeEndIsland(91,25,15,5);
        makeEndIsland(238,29,20,7);makeEndIsland(282,22,14,5);
        for(int x=145;x<=175;x+=10) {
            int height=13+r.nextInt(13);
            for(int y=34-height;y<34;y++)world[x][y]=OBSIDIAN;
            world[x][34]=END_STONE;
            for(int dx=-1;dx<=1;dx++)if(x+dx>=0&&x+dx<WORLD_W)world[x+dx][34]=END_STONE;
        }
        for(int x=157;x<=163;x++)for(int y=32;y<=34;y++)world[x][y]=PORTAL;
        for(int x=0;x<WORLD_W;x++){surface[x]=WORLD_H-3;for(int y=1;y<WORLD_H-2;y++)if(world[x][y]!=AIR){surface[x]=y;break;}}
    }

    private void makeEndIsland(int cx,int cy,int rx,int ry) {
        for(int x=Math.max(1,cx-rx);x<=Math.min(WORLD_W-2,cx+rx);x++)
            for(int y=Math.max(8,cy-ry);y<=Math.min(WORLD_H-4,cy+ry);y++) {
                float dx=(x-cx)/(float)rx,dy=(y-cy)/(float)ry;
                if(dx*dx+dy*dy<=1f)world[x][y]=(y>cy+ry*.55f?STONE:END_STONE);
            }
        for(int x=Math.max(1,cx-rx);x<=Math.min(WORLD_W-2,cx+rx);x++)
            for(int y=1;y<WORLD_H-2;y++)if(world[x][y]!=AIR){surface[x]=Math.min(surface[x],y);break;}
    }

    private void spawnMobs(Random r) {
        mobs.clear();
        if(dimension==DIM_OVERWORLD) {
            int[] passive={27,28,30,32,34,35,36,37,38,39,40,41,45,46,48,53,54,57,59,60,61,62,63,64,65,66,67,68,69,70,71,72,73,74,75,76,77,78,79,80,81,82,83};
            for(int i=0;i<15;i++){int id=passive[r.nextInt(passive.length)],x=8+r.nextInt(WORLD_W-16);if(isAquatic(id))x=waterColumnNear(x,r);addMob(id,x*TS,spawnYForMob(id,x,r),r);}
            int[] underground={20,23,56,58,50,8};
            for(int i=0;i<4;i++){int x=18+r.nextInt(WORLD_W-36),y=Math.min(WORLD_H-8,surface[x]+8+r.nextInt(15));addMob(underground[r.nextInt(underground.length)],x*TS,y*TS,r);}
            int[] night={8,13,16,18,20,24,25,26,29,50,55,56};
            for(int i=0;i<7;i++){int x=18+r.nextInt(WORLD_W-36);addMob(night[r.nextInt(night.length)],x*TS,surface[x]*TS-38,r);}
        } else if(dimension==DIM_NETHER) {
            int[] nether={0,0,1,1,2,3,3,4,5,6,7,9,10,12,42,50};
            for(int i=0;i<17;i++){int id=nether[r.nextInt(nether.length)],x=12+r.nextInt(WORLD_W-24);float y=(id==1||id==2)?90+r.nextInt(180):surface[x]*TS-38;addMob(id,x*TS,y,r);}
        } else {
            for(int i=0;i<9;i++){int x=120+r.nextInt(80);addMob(11,x*TS,surface[Math.min(WORLD_W-1,x)]*TS-38,r);}
            for(int i=0;i<4;i++){int x=145+r.nextInt(31);addMob(22,x*TS,surface[x]*TS-36,r);}
            addMob(19,160*TS,120,r);
        }
    }
    private int waterColumnNear(int start,Random r) {
        for(int n=0;n<40;n++){int x=Math.max(2,Math.min(WORLD_W-3,start+r.nextInt(17)-8));for(int y=0;y<WORLD_H;y++)if(world[x][y]==WATER)return x;}
        return Math.max(2,Math.min(WORLD_W-3,start));
    }
    private float spawnYForMob(int id,int x,Random r) {
        if(isFlying(id))return Math.max(80,surface[x]*TS-(70+r.nextInt(110)));
        if(isAquatic(id))return Math.min(WORLD_H*TS-80,surface[x]*TS+12);
        return surface[x]*TS-38;
    }
    private void addMob(int id,float x,float y,Random r) {
        Mob mob=new Mob(id,x,y,r);mob.hp=mobRole(id)==MobRole.DRAGON?40:(isHostile(id)?4:2);mobs.add(mob);
    }
    private String dimensionName(){return dimension==DIM_NETHER?"Нижний мир":(dimension==DIM_END?"Край":"Обычный мир");}

    private void update(float dt) {
        elapsed+=(long)(dt*1000);dayTick=(dayTick+1)%24000;portalPulse+=dt;
        float move=(rightHeld?1f:0f)-(leftHeld?1f:0f);
        if(move!=0){vx=move*170f;facingRight=move>0;playerWalk+=dt*11f;}else{vx*=.78f;playerWalk+=dt*2f;}
        boolean inWater=atBlock(playerX+12,playerY+24)==WATER||atBlock(playerX+12,playerY+42)==WATER;
        if(jumpHeld&&!jumpWasDown&&(grounded||inWater)){vy=inWater?-160:-315;grounded=false;}
        if(inWater){vy=Math.min(vy,95);if(jumpHeld)vy=-110;vx*=.94f;}
        jumpWasDown=jumpHeld;vy=Math.min(560,vy+820*dt);
        movePlayer(vx*dt,0);movePlayer(0,vy*dt);
        grounded=solidAt(playerX+6,playerY+47)||solidAt(playerX+21,playerY+47);if(grounded&&vy>0)vy=0;
        if(digHeld&&mineClock<=0){mineBlock();mineClock=9;}
        if(placeHeld&&mineClock<=0){placeBlock();mineClock=9;}
        if(hitHeld&&hitClock<=0){hitMob();hitClock=17;swing=1f;}
        if(mineClock>0)mineClock--;if(hitClock>0)hitClock--;swing=Math.max(0,swing-dt*4.5f);
        hunger=Math.max(0,hunger-dt*.009f);if(hunger>17&&health<20)health=Math.min(20,health+dt*.06f);if(hunger<2)health=Math.max(0,health-dt*.08f);
        if(dimension==DIM_END&&playerY>WORLD_H*TS-110){playerX=116*TS;playerY=surface[116]*TS-48;vy=0;health=Math.max(1,health-2);toast("Пустота! Возвращение на остров.");}
        if(health<=0){health=15;hunger=12;playerX=(dimension==DIM_END?116:12)*TS;playerY=surface[(int)(playerX/TS)]*TS-48;vx=vy=0;toast("Ты возродился на точке появления.");}
        updateMobs(dt);updateProjectiles(dt);updateParticles(dt);
        cameraX=clamp(playerX-vw*.48f,0,WORLD_W*TS-vw);cameraY=clamp(playerY-vh*.57f,0,WORLD_H*TS-vh);
        if(++saveClock>1500){saveClock=0;saveGame();}
    }

    private void movePlayer(float dx,float dy) {
        float nx=playerX+dx,ny=playerY+dy;
        if(dx!=0){float edge=nx+(dx>0?24:0);
            if(!solidAt(edge,playerY+7)&&!solidAt(edge,playerY+25)&&!solidAt(edge,playerY+44))playerX=nx;else vx=0;
        } else if(dy!=0){float foot=ny+(dy>0?47:0),head=ny+(dy<0?1:0);
            if(!solidAt(playerX+5,head)&&!solidAt(playerX+22,head)&&!solidAt(playerX+5,foot)&&!solidAt(playerX+22,foot))playerY=ny;
            else{if(dy>0)grounded=true;vy=0;}
        }
    }
    private int atBlock(float px,float py){int x=(int)Math.floor(px/TS),y=(int)Math.floor(py/TS);if(x<0||x>=WORLD_W||y<0||y>=WORLD_H)return BEDROCK;return world[x][y];}
    private boolean solidAt(float x,float y){int b=atBlock(x,y);return b!=AIR&&b!=WATER&&b!=LAVA&&b!=LEAVES&&b!=PORTAL;}
    private int blockAtWorld(float x,float y){int tx=(int)(x/TS),ty=(int)(y/TS);if(tx<0||tx>=WORLD_W||ty<0||ty>=WORLD_H)return BEDROCK;return world[tx][ty];}

    private MobRole mobRole(int id) {
        switch(id) {
            case 0:return MobRole.BLAZE;case 1:case 2:return MobRole.GHAST;
            case 3:case 9:case 12:return MobRole.HOGLIN;case 4:return MobRole.MAGMA_CUBE;
            case 5:case 6:case 7:case 10:case 42:return MobRole.PIGLIN;
            case 8:case 25:case 26:case 29:case 55:return MobRole.SKELETON;
            case 11:return MobRole.ENDERMAN;case 13:return MobRole.RAVAGER;
            case 14:case 50:return MobRole.DROWNED;case 15:case 63:return MobRole.WOLF;
            case 16:return MobRole.CREEPER;case 17:case 31:return MobRole.GUARDIAN;
            case 18:return MobRole.SPIDER;case 19:return MobRole.DRAGON;case 20:return MobRole.SILVERFISH;
            case 21:return MobRole.SLIME;case 22:return MobRole.SHULKER;case 23:return MobRole.WARDEN;
            case 24:return MobRole.WITCH;case 27:case 60:return MobRole.COW;
            case 28:case 40:case 53:case 57:case 65:case 66:case 67:return MobRole.HORSE;
            case 30:return MobRole.FROG;case 32:case 49:return MobRole.CAMEL;
            case 33:return MobRole.PUFFERFISH;case 34:return MobRole.SQUID;
            case 35:case 37:case 82:return MobRole.FISH;case 36:case 80:case 81:return MobRole.AXOLOTL;
            case 38:return MobRole.TURTLE;case 39:case 83:return MobRole.DOLPHIN;
            case 41:return MobRole.COW;case 43:return MobRole.GOLEM;case 44:return MobRole.SNOW_GOLEM;
            case 45:case 76:return MobRole.LLAMA;case 46:case 47:case 51:return MobRole.VILLAGER;
            case 48:return MobRole.ALLAY;case 54:case 75:return MobRole.GOAT;case 56:case 58:return MobRole.ZOMBIE;
            case 59:return MobRole.CHICKEN;case 61:return MobRole.PIG;case 62:return MobRole.SHEEP;
            case 64:case 68:case 77:return MobRole.CAT;case 69:return MobRole.PARROT;
            case 70:case 74:return MobRole.FOX;case 71:case 78:return MobRole.POLAR_BEAR;
            case 72:return MobRole.BAT;case 73:return MobRole.BEE;case 79:return MobRole.RABBIT;
            default:return MobRole.PASSIVE;
        }
    }
    private boolean isHostile(int id) {
        MobRole k=mobRole(id);
        return k==MobRole.BLAZE||k==MobRole.GHAST||k==MobRole.HOGLIN||k==MobRole.MAGMA_CUBE
            ||k==MobRole.ENDERMAN||k==MobRole.CREEPER||k==MobRole.SKELETON||k==MobRole.SPIDER
            ||k==MobRole.SHULKER||k==MobRole.WARDEN||k==MobRole.DRAGON||k==MobRole.PHANTOM
            ||k==MobRole.RAVAGER||k==MobRole.GUARDIAN||k==MobRole.WITCH||k==MobRole.ZOMBIE
            ||k==MobRole.DROWNED||k==MobRole.SILVERFISH;
    }
    private boolean isAquatic(int id) {
        MobRole k=mobRole(id);
        return k==MobRole.GUARDIAN||k==MobRole.DROWNED||k==MobRole.SQUID||k==MobRole.FISH
            ||k==MobRole.DOLPHIN||k==MobRole.TURTLE||k==MobRole.PUFFERFISH||k==MobRole.AXOLOTL;
    }
    private boolean isFlying(int id) {
        MobRole k=mobRole(id);
        return k==MobRole.BLAZE||k==MobRole.GHAST||k==MobRole.DRAGON||k==MobRole.PHANTOM
            ||k==MobRole.ALLAY||k==MobRole.BAT||k==MobRole.BEE||k==MobRole.PARROT;
    }

    private void updateMobs(float dt) {
        boolean night=dayTick>12500&&dayTick<22500;
        for(int i=mobs.size()-1;i>=0;i--) {
            Mob m=mobs.get(i);if(!m.alive){mobs.remove(i);continue;}
            MobRole role=mobRole(m.id);m.animTime+=dt;m.mood++;m.attackTimer-=dt;
            float dx=playerX-m.x,dy=playerY-m.y,dist=(float)Math.hypot(dx,dy);
            boolean hostile=isHostile(m.id);
            if(role==MobRole.DRAGON) {
                m.x=160*TS+(float)Math.sin(elapsed*.00042+m.phase)*150;
                m.y=85+(float)Math.sin(elapsed*.0011+m.phase)*53;
                m.direction=Math.cos(elapsed*.00042+m.phase)>0?1:-1;
                if(m.attackTimer<=0&&dist<650){fireAtPlayer(m,5,180,4);m.attackTimer=3.4f;}
                continue;
            }
            if(role==MobRole.ENDERMAN) {
                if(dist<220&&m.mood%360==0)teleportMob(m);
                if(dist<48)moveMob(m,dx<0?-1:1,90,dt);else roamMob(m,dt,dist<300&&night);
                if(dist<34)meleeMob(m,1.4f);continue;
            }
            if(role==MobRole.BLAZE||role==MobRole.GHAST||role==MobRole.PHANTOM||role==MobRole.ALLAY
                    ||role==MobRole.BAT||role==MobRole.BEE||role==MobRole.PARROT) {
                float speed=role==MobRole.GHAST?20:(role==MobRole.BLAZE?34:27);
                if(role==MobRole.ALLAY||role==MobRole.BEE){m.x+=clamp(dx,-130,130)*dt*.22f;m.y+=clamp(dy-65,-90,90)*dt*.20f;}
                else{m.x+=m.direction*speed*dt;m.y+=(float)Math.sin(elapsed*.0028+m.phase)*26*dt;if(m.mood%190==0)m.direction=-m.direction;}
                if((role==MobRole.BLAZE||role==MobRole.GHAST)&&dist<340&&m.attackTimer<=0) {
                    fireAtPlayer(m,0,role==MobRole.GHAST?115:165,role==MobRole.GHAST?4:2);
                    if(role==MobRole.BLAZE){m.attackTimer=2.3f;if(dist<250){fireAtPlayer(m,0,155,2);m.attackTimer=2.0f;}}
                    else m.attackTimer=4.2f;
                }
                continue;
            }
            if(role==MobRole.CREEPER) {
                if(dist<190&&night){moveMob(m,dx<0?-1:1,62,dt);if(dist<62)m.charge+=dt;else m.charge=Math.max(0,m.charge-dt*1.3f);
                    if(m.charge>1.55f){explodeCreeper(m);mobs.remove(i);continue;}}
                else{m.charge=Math.max(0,m.charge-dt);roamMob(m,dt,false);}continue;
            }
            if(role==MobRole.SKELETON) {
                if(dist<280&&night){if(dist>175)moveMob(m,dx<0?-1:1,40,dt);else if(dist<95)moveMob(m,dx<0?1:-1,52,dt);
                    if(dist<270&&m.attackTimer<=0){fireAtPlayer(m,1,205,2);m.attackTimer=2.1f;}}
                else roamMob(m,dt,false);continue;
            }
            if(role==MobRole.WITCH) {
                if(dist<260&&m.attackTimer<=0){fireAtPlayer(m,3,135,2);m.attackTimer=3f;}
                roamMob(m,dt,dist<200&&night);continue;
            }
            if(role==MobRole.SHULKER) {
                if(dist<300&&m.attackTimer<=0){fireAtPlayer(m,4,118,2);m.attackTimer=3.2f;}continue;
            }
            if(role==MobRole.WARDEN) {
                if(dist<450){moveMob(m,dx<0?-1:1,52,dt);if(dist<250&&m.attackTimer<=0){fireAtPlayer(m,4,165,3);m.attackTimer=3.6f;}
                    if(dist<40)meleeMob(m,2f);}else roamMob(m,dt,false);continue;
            }
            if(role==MobRole.GUARDIAN) {
                if(atBlock(m.x+12,m.y+15)==WATER||dimension==DIM_OVERWORLD){m.x+=m.direction*18*dt;m.y+=(float)Math.sin(m.animTime*2+m.phase)*9*dt;
                    if(dist<210&&m.attackTimer<=0){fireAtPlayer(m,4,145,2);m.attackTimer=2.7f;}}
                else roamMob(m,dt,false);continue;
            }
            if(role==MobRole.MAGMA_CUBE||role==MobRole.SLIME) {
                roamMob(m,dt,hostile&&night);if(m.onGround&&m.mood%90==0)m.vy=-210;
                if(dist<45)meleeMob(m,role==MobRole.MAGMA_CUBE?1.4f:.8f);continue;
            }
            if(role==MobRole.SPIDER) {
                if(dist<260&&night){int ahead=blockAtWorld(m.x+m.direction*28,m.y+20);
                    if(ahead!=AIR&&ahead!=LEAVES){m.y-=46*dt*3;m.x+=(dx<0?-1:1)*44*dt;}else moveMob(m,dx<0?-1:1,88,dt);
                    if(dist<42)meleeMob(m,1.2f);}else roamMob(m,dt,false);continue;
            }
            if(role==MobRole.RAVAGER||role==MobRole.HOGLIN) {
                if(dist<260&&night){moveMob(m,dx<0?-1:1,role==MobRole.RAVAGER?74:88,dt);if(dist<48)meleeMob(m,2f);
                    if(dist<90&&m.attackTimer<=0){m.vy=-165;m.attackTimer=2.3f;}}else roamMob(m,dt,false);continue;
            }
            if(role==MobRole.ZOMBIE||role==MobRole.DROWNED||role==MobRole.PIGLIN||role==MobRole.SILVERFISH) {
                if((night||dimension!=DIM_OVERWORLD)&&dist<280){moveMob(m,dx<0?-1:1,role==MobRole.SILVERFISH?80:47,dt);if(dist<39)meleeMob(m,1f);}
                else roamMob(m,dt,false);continue;
            }
            if(role==MobRole.GOLEM||role==MobRole.SNOW_GOLEM) {
                if(dist<180&&isHostileNear(m.x,m.y)){if(role==MobRole.SNOW_GOLEM&&m.attackTimer<=0){fireAtPlayer(m,2,130,0);m.attackTimer=2.4f;}
                    else if(dist<65)meleeMob(m,2.4f);}roamMob(m,dt,false);continue;
            }
            if(role==MobRole.PUFFERFISH){m.x+=m.direction*10*dt;if(dist<70)m.charge=Math.min(1,m.charge+dt);else m.charge=Math.max(0,m.charge-dt);continue;}
            if(isAquatic(m.id)) {
                if(atBlock(m.x+12,m.y+16)!=WATER)m.y+=(float)Math.sin(elapsed*.002+m.phase)*.12f;
                else{m.x+=m.direction*22*dt;m.y+=(float)Math.sin(elapsed*.004+m.phase)*12*dt;if(m.mood%200==0)m.direction=-m.direction;}
                if(role==MobRole.DOLPHIN&&dist<120){m.x+=Math.signum(dx)*15*dt;m.y-=6*dt;}continue;
            }
            if(dist<90&&role!=MobRole.VILLAGER&&role!=MobRole.COW)moveMob(m,dx<0?1:-1,36,dt);
            else roamMob(m,dt,false);
            if(role==MobRole.GOAT&&m.mood%230==0)m.vy=-230;
            if(role==MobRole.FROG&&m.mood%140==0)m.vy=-190;
            if(dist<36&&hostile)meleeMob(m,1f);
        }
    }
    private boolean isHostileNear(float x,float y){for(Mob o:mobs)if(o.alive&&isHostile(o.id)&&Math.abs(o.x-x)<170&&Math.abs(o.y-y)<100)return true;return false;}
    private void moveMob(Mob m,int dir,float speed,float dt) {
        m.direction=dir;float nx=m.x+dir*speed*dt;
        if(blockAtWorld(nx+(dir>0?28:0),m.y+26)==AIR||blockAtWorld(nx+(dir>0?28:0),m.y+26)==LEAVES)m.x=nx;
        else if(m.onGround)m.vy=-150;
        m.vy=Math.min(330,m.vy+500*dt);m.y+=m.vy*dt;
        int foot=blockAtWorld(m.x+15,m.y+33);
        if(foot!=AIR&&foot!=WATER&&foot!=LEAVES&&foot!=LAVA&&foot!=PORTAL){m.y=(float)Math.floor((m.y+34)/TS)*TS-34;m.vy=0;m.onGround=true;}
        else m.onGround=false;
        m.x=clamp(m.x,TS,WORLD_W*TS-TS);
    }
    private void roamMob(Mob m,float dt,boolean chase) {
        float dx=playerX-m.x;if(chase&&Math.abs(dx)<230)m.direction=dx<0?-1:1;else if(m.mood%170==0)m.direction=-m.direction;
        moveMob(m,m.direction,chase?42:16,dt);if(m.onGround&&m.mood%210==0)m.vy=-150;
    }
    private void meleeMob(Mob m,float damage) {
        if(m.attackTimer<=0){health=Math.max(0,health-damage);vx=playerX<m.x?-105:105;vy=-75;m.attackTimer=1.15f;}
    }
    private void teleportMob(Mob m) {
        Random r=new Random(m.mood*31L+m.id*113L+seed);float oldX=m.x,oldY=m.y;
        for(int n=0;n<12;n++) {
            int x=Math.max(2,Math.min(WORLD_W-3,(int)(playerX/TS)+r.nextInt(19)-9));
            if(dimension==DIM_END&&surface[x]>=WORLD_H-3)continue;
            int y=surface[x]*TS-48;
            boolean bodyClear=blockAtWorld(x*TS+12,y+18)==AIR&&blockAtWorld(x*TS+12,y+43)==AIR;
            boolean floorBelow=blockAtWorld(x*TS+12,y+48)!=AIR;
            if(y>0&&bodyClear&&floorBelow){m.x=x*TS;m.y=y;break;}
        }
        m.teleported=true;spawnSparkles(oldX,oldY,0xffbd83ff);spawnSparkles(m.x,m.y,0xffbd83ff);
    }
    private void fireAtPlayer(Mob m,int type,float speed,int damage) {
        float dx=playerX-(m.x+16),dy=(playerY+22)-(m.y+16),len=Math.max(1,(float)Math.hypot(dx,dy));
        projectiles.add(new Projectile(m.x+16,m.y+16,dx/len*speed,dy/len*speed,type,damage));
    }
    private void explodeCreeper(Mob m) {
        if(Math.hypot(playerX-m.x,playerY-m.y)<112)health=Math.max(0,health-5);
        int cx=(int)(m.x/TS),cy=(int)((m.y+16)/TS);
        for(int x=cx-2;x<=cx+2;x++)for(int y=cy-2;y<=cy+2;y++)
            if(x>=0&&x<WORLD_W&&y>=0&&y<WORLD_H&&world[x][y]!=BEDROCK&&Math.abs(x-cx)+Math.abs(y-cy)<4&&world[x][y]!=AIR)world[x][y]=AIR;
        spawnSparkles(m.x,m.y,0xffff9955);spawnSparkles(m.x+20,m.y+5,0xffffcc66);
    }
    private void updateProjectiles(float dt) {
        for(int i=projectiles.size()-1;i>=0;i--) {
            Projectile q=projectiles.get(i);q.x+=q.vx*dt;q.y+=q.vy*dt;q.life-=dt;q.phase+=dt*12;
            if(q.type==4)q.vy*=.99f;
            if(q.x<0||q.x>WORLD_W*TS||q.y<0||q.y>WORLD_H*TS||q.life<=0){projectiles.remove(i);continue;}
            if(Math.abs(q.x-(playerX+12))<19&&Math.abs(q.y-(playerY+22))<24) {
                if(q.damage>0)health=Math.max(0,health-q.damage);if(q.type==3)hunger=Math.max(0,hunger-1.5f);
                spawnSparkles(q.x,q.y,q.type==0||q.type==5?0xffff8c35:0xffe6eaff);projectiles.remove(i);
            }
        }
    }
    private void updateParticles(float dt) {
        for(int i=particles.size()-1;i>=0;i--){Particle a=particles.get(i);a.x+=a.vx*dt;a.y+=a.vy*dt;a.vy+=26*dt;a.life-=dt*1.4f;if(a.life<=0)particles.remove(i);}
        if(advanced&&dayTick%9==0&&dimension==DIM_OVERWORLD&&Math.random()<.30){
            int x=Math.max(0,Math.min(WORLD_W-1,(int)(playerX/TS)+(int)(Math.random()*11)-5));int y=surface[x];
            if(y>0&&biome[x]==0)particles.add(new Particle(x*TS+16,y*TS-5,0,-8,0xffd5ff91));
        }
        if(dimension==DIM_END&&advanced&&Math.random()<.22)particles.add(new Particle(playerX+(float)(Math.random()*260-130),playerY-60,0,-10,0xffb98cff));
    }
    private void mineBlock() {
        int tx=(int)(playerX/TS)+(facingRight?1:-1),ty=(int)((playerY+27)/TS);
        if(tx<0||tx>=WORLD_W||ty<0||ty>=WORLD_H)return;int b=world[tx][ty];
        if(b==AIR||b==BEDROCK||b==PORTAL)return;world[tx][ty]=AIR;if(b>0&&b<counts.length)counts[b]++;
        worldChanges++;exp+=.1f;spawnSparkles(tx*TS+16,ty*TS+16,0xffffd18a);
    }
    private void placeBlock() {
        int tx=(int)(playerX/TS)+(facingRight?1:-1),ty=(int)((playerY+42)/TS);
        if(tx<0||tx>=WORLD_W||ty<0||ty>=WORLD_H||world[tx][ty]!=AIR)return;int b=selected;
        if(b<=AIR||b>=counts.length||counts[b]<=0)return;float bx=tx*TS,by=ty*TS;
        if(bx<playerX+24&&bx+TS>playerX&&by<playerY+46&&by+TS>playerY)return;
        world[tx][ty]=b;counts[b]--;worldChanges++;
    }
    private void hitMob() {
        Mob nearest=null;float best=74;
        for(Mob m:mobs){float d=(float)Math.hypot(m.x-playerX,m.y-playerY);if(m.alive&&d<best){best=d;nearest=m;}}
        if(nearest==null)return;nearest.hp--;nearest.vx=(nearest.x<playerX?-1:1)*190;nearest.vy=-135;
        if(mobRole(nearest.id)==MobRole.DRAGON){
            dragonHealth=Math.max(0,dragonHealth-5);
            nearest.hp=dragonHealth<=0?0:(int)Math.ceil(dragonHealth/3f);
        }
        if(nearest.hp<=0){nearest.alive=false;exp+=.5f;toast(nearest.id==19?"Дракон Края побеждён!":"Моб побеждён. Получен опыт.");}
        spawnSparkles(nearest.x+16,nearest.y+16,0xffffd66b);
    }
    private void spawnSparkles(float x,float y,int c){for(int i=0;i<7;i++)particles.add(new Particle(x,y,(float)(Math.random()*105-52),(float)(Math.random()*-105),c));}

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);vw=getWidth();vh=getHeight();if(vw<2||vh<2)return;
        layoutButtons();
        drawBackground(c);drawWorld(c);drawMobs(c);drawPlayer(c);drawParticles(c);drawHUD(c);
        if(settingsOpen)drawSettings(c);
        if(inventoryOpen)drawInventory(c);
        if(worldMenuOpen)drawWorldMenu(c);
        if(helpOpen)drawHelp(c);
        if(paused)drawPause(c);
        if(SystemClock.uptimeMillis()<toastUntil)drawToast(c);
    }

    private void layoutButtons() {
        leftRect.set(vw*.035f,vh*.70f,vw*.105f,vh*.88f);
        rightRect.set(vw*.12f,vh*.70f,vw*.19f,vh*.88f);
        digRect.set(vw*.70f,vh*.68f,vw*.81f,vh*.85f);
        placeRect.set(vw*.70f,vh*.45f,vw*.81f,vh*.62f);
        hitRect.set(vw*.86f,vh*.42f,vw*.97f,vh*.58f);
        jumpRect.set(vw*.86f,vh*.66f,vw*.97f,vh*.85f);
        worldRect.set(vw*.52f,7,vw*.64f,43);
        invRect.set(vw*.66f,7,vw*.79f,43);
        settingsRect.set(vw*.82f,7,vw*.97f,43);
        helpRect.set(vw*.40f,7,vw*.50f,43);
    }

    private void drawBackground(Canvas c) {
        if(dimension==DIM_NETHER) {
            c.drawColor(0xff2b1119);
            p.setColor(0x552c080c);for(int i=0;i<12;i++){float x=(i*137-cameraX*.18f)%(vw+170);c.drawRect(x,vh*.2f,x+80,vh*.8f,p);}
            p.setColor(0x66ff582b);for(int i=0;i<18;i++){float x=(i*91-cameraX*.33f)%(vw+80);float y=vh*.15f+(i%5)*vh*.12f;c.drawRect(x,y,x+3,y+8+(i%3)*3,p);}
            return;
        }
        if(dimension==DIM_END) {
            c.drawColor(0xff090719);
            p.setColor(0xffc4b8ff);
            for(int i=0;i<45;i++){float x=(i*71-cameraX*.08f)%(vw+4);float y=(i*43-cameraY*.04f)%(vh*.65f);c.drawRect(x,y,x+2,y+2,p);}
            p.setColor(0x553e236c);for(int i=0;i<5;i++){float x=(i*210-cameraX*.16f)%(vw+180);c.drawRect(x,vh*.53f,x+120,vh*.74f,p);}
            return;
        }
        float daylight=(float)(.5+.5*Math.sin(dayTick/24000.0*Math.PI*2-Math.PI/2));
        c.drawColor(Color.rgb((int)(13+95*daylight),(int)(22+145*daylight),(int)(48+178*daylight)));
        p.setColor(Color.argb((int)(210*daylight),255,240,170));
        float sx=vw*(.15f+(dayTick/24000f)*.7f);c.drawCircle(sx,vh*.22f,18,p);
        p.setColor(Color.argb((int)(145*(1-daylight)),225,233,255));c.drawCircle(vw-sx,vh*.18f,13,p);
        p.setColor(Color.argb(45,28,63,74));
        for(int i=0;i<8;i++){float x=(i*190-cameraX*.22f)%(vw+240);c.drawRect(x,vh*.53f,x+140,vh*.69f,p);}
    }

    private void drawWorld(Canvas c) {
        int x0=Math.max(0,(int)(cameraX/TS)-1), x1=Math.min(WORLD_W-1,(int)((cameraX+vw)/TS)+1);
        int y0=Math.max(0,(int)(cameraY/TS)-1), y1=Math.min(WORLD_H-1,(int)((cameraY+vh)/TS)+1);
        for(int x=x0;x<=x1;x++)for(int y=y0;y<=y1;y++) {
            int b=world[x][y]; if(b==AIR)continue;
            float sx=x*TS-cameraX, sy=y*TS-cameraY;
            drawBlock(c,b,x,y,sx,sy);
        }
    }

    private void drawBlock(Canvas c,int b,int x,int y,float sx,float sy) {
        if(b==PORTAL) {
            p.setColor(0xff21132f);c.drawRect(sx,sy,sx+TS,sy+TS,p);
            for(int i=0;i<5;i++){
                p.setColor((i%2==0)?0xff9a5add:0xff563b9c);
                float inset=3+i*2+(float)Math.sin(portalPulse*2+i+x)*1.5f;
                c.drawRect(sx+inset,sy+inset,sx+TS-inset,sy+TS-inset,p);
            }
            p.setColor(0xffe6c6ff);int glint=(int)((elapsed/90+x*7+y*5)%25);
            c.drawRect(sx+glint,sy+8,sx+glint+2,sy+11,p);return;
        }
        int tile;
        switch(b) {
            case GRASS:tile=0;break;case DIRT:tile=2;break;case STONE:tile=3;break;
            case DEEP:case NETHERRACK:case OBSIDIAN:case BEDROCK:tile=2;break;
            case SAND:case SOUL_SAND:tile=1;break;case WATER:tile=7;break;
            case WOOD:tile=5;break;case LEAVES:tile=0;break;case BRICK:tile=3;break;
            case LAVA:tile=4;break;case ORE:tile=3;break;case ICE:case END_STONE:tile=6;break;
            default:tile=2;break;
        }
        if(advanced) {
            int frame=(int)((elapsed/270+x*3L+y*5L)&1L);
            tile+=frame*8;
        }
        Bitmap atlas=advanced?advancedAtlas:simpleAtlas;
        if(atlas!=null) {
            int col=tile%4,row=tile/4;
            src.set(col*32,row*32,(col+1)*32,(row+1)*32);
            dst.set((int)sx,(int)sy,(int)sx+TS,(int)sy+TS);
            c.drawBitmap(atlas,src,dst,art);
        } else {
            p.setColor(blockColor(b));c.drawRect(sx,sy,sx+TS,sy+TS,p);
        }
        if(b==WATER) {
            p.setColor(0x8859c5ff);
            int shift=(int)((elapsed/55+x*7+y*11)%27);
            c.drawRect(sx+shift,sy+8,sx+shift+7,sy+10,p);
            c.drawRect(sx+(shift+15)%28,sy+22,sx+(shift+15)%28+4,sy+24,p);
        } else if(b==LAVA) {
            p.setColor(0xcfff9a28);
            int shift=(int)((elapsed/45+x*5+y*3)%25);
            c.drawRect(sx+shift,sy+7,sx+shift+5,sy+10,p);
            c.drawRect(sx+(shift+12)%27,sy+20,sx+(shift+12)%27+4,sy+23,p);
        } else if(b==LEAVES&&advanced) {
            p.setColor(0xff6ab747);int q=(int)((elapsed/200+x*7+y*3)%22);
            c.drawRect(sx+q,sy+5,sx+q+3,sy+8,p);
            p.setColor(0xffa4d95c);c.drawRect(sx+(q+13)%27,sy+19,sx+(q+13)%27+2,sy+22,p);
        } else if(b==ORE) {
            p.setColor(0xff73d5e0);c.drawRect(sx+7,sy+7,sx+11,sy+11,p);c.drawRect(sx+22,sy+19,sx+26,sy+23,p);
            if(advanced&&((elapsed/300+x+y)&1)==0){p.setColor(0xffc7ffff);c.drawRect(sx+8,sy+8,sx+10,sy+10,p);}
        } else if(b==ICE||b==END_STONE) {
            if(advanced){p.setColor(0x99ffffff);int q=(int)((elapsed/180+x*3+y*9)%27);c.drawRect(sx+q,sy+4,sx+q+2,sy+6,p);}
        }
    }

    private int blockColor(int b) {
        switch(b){
            case GRASS:return 0xff79ad47;case DIRT:return 0xff906343;case STONE:return 0xff888b91;
            case SAND:return 0xffd9bd7a;case WATER:return 0xff4a91c4;case WOOD:return 0xff93643a;
            case LEAVES:return 0xff4b963b;case BRICK:return 0xffa45d4e;case LAVA:return 0xffed6527;
            case ORE:return 0xff61b5c5;case ICE:return 0xffa2dceb;case NETHERRACK:return 0xff57304a;
            case SOUL_SAND:return 0xffa26e56;case END_STONE:return 0xffc4c08a;case OBSIDIAN:return 0xff30233f;
            case BEDROCK:return 0xff35313b;default:return 0xff555555;
        }
    }
    private void drawMobs(Canvas c) {
        if(mobAtlas==null)return;
        float cw=mobAtlas.getWidth()/8f,ch=mobAtlas.getHeight()/11f;
        for(Mob m:mobs)if(m.alive) {
            MobRole role=mobRole(m.id);
            float bob=(float)Math.sin(m.animTime*(isFlying(m.id)?5.2f:8f)+m.phase)*(isFlying(m.id)?5:2.1f);
            float sx=m.x-cameraX-5,sy=m.y-cameraY+bob,size=42;
            float sxScale=1f,syScale=1f;
            if(role==MobRole.SLIME||role==MobRole.MAGMA_CUBE) {
                float squash=(float)Math.sin(m.animTime*5+m.phase);
                sxScale=1f+squash*.12f;syScale=1f-squash*.10f;
            }
            if(role==MobRole.CREEPER&&m.charge>0) {
                p.setColor((m.charge%0.3f<0.15f)?0x88ff5b4b:0x3344ff66);
                c.drawCircle(sx+size/2,sy+size/2,25+m.charge*5,p);
            }
            p.setColor(0x55303030);c.drawOval(sx+7,sy+34,sx+36,sy+40,p);
            int col=m.id%8,row=m.id/8;
            src.set((int)(col*cw),(int)(row*ch),(int)((col+1)*cw),(int)((row+1)*ch));
            c.save();
            c.scale((m.direction<0?-sxScale:sxScale),syScale,sx+size/2,sy+size/2);
            dst.set((int)sx,(int)sy,(int)(sx+size),(int)(sy+size));
            if(m.teleported)art.setAlpha(170);else art.setAlpha(255);
            c.drawBitmap(mobAtlas,src,dst,art);
            art.setAlpha(255);
            c.restore();
            drawMobAnimation(c,m,sx,sy,size,role);
            m.teleported=false;
        }
    }

    private void drawMobAnimation(Canvas c,Mob m,float x,float y,float s,MobRole role) {
        float t=m.animTime+m.phase;
        if(role==MobRole.BLAZE) {
            p.setColor(0xffffb52e);
            for(int i=0;i<4;i++){double a=t*3+i*Math.PI/2;c.drawRect(x+21+(float)Math.cos(a)*20,y+18+(float)Math.sin(a)*17,
                    x+24+(float)Math.cos(a)*20,y+21+(float)Math.sin(a)*17,p);}
            p.setColor(0xffffe36b);c.drawRect(x+19,y+5,x+23,y+9,p);
        } else if(role==MobRole.GHAST) {
            p.setColor(0xffddd8dc);
            for(int i=0;i<5;i++){float wob=(float)Math.sin(t*4+i)*3;c.drawRect(x+7+i*6,y+32,x+10+i*6,y+39+wob,p);}
        } else if(role==MobRole.SPIDER) {
            p.setColor(0xff2a222d);p.setStrokeWidth(2);
            for(int i=0;i<4;i++){float wig=(float)Math.sin(t*10+i)*4;c.drawLine(x+11+i*5,y+25,x+2+i*2,y+31+wig,p);c.drawLine(x+11+i*5,y+25,x+28+i*2,y+31-wig,p);}
        } else if(role==MobRole.ENDERMAN) {
            if(m.teleported||m.mood%40<3){p.setColor(0xffb67aff);c.drawRect(x+12,y+7,x+15,y+10,p);c.drawRect(x+28,y+20,x+31,y+23,p);}
        } else if(role==MobRole.WARDEN) {
            if(m.attackTimer>2.5f){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0x995fe6d6);c.drawCircle(x+21,y+21,24+(float)Math.sin(t*9)*5,p);p.setStyle(Paint.Style.FILL);}
            p.setColor(0xff79ddd0);c.drawRect(x+18,y+13,x+24,y+16,p);
        } else if(role==MobRole.SHULKER) {
            p.setColor(0xffe6ccff);if((m.mood/28)%2==0)c.drawRect(x+16,y+10,x+26,y+12,p);
        } else if(role==MobRole.PUFFERFISH&&m.charge>.2f) {
            p.setColor(0xffffd66b);for(int i=0;i<8;i++){float a=i*.785f;c.drawRect(x+21+(float)Math.cos(a)*22,y+21+(float)Math.sin(a)*22,x+24+(float)Math.cos(a)*22,y+24+(float)Math.sin(a)*22,p);}
        } else if(role==MobRole.BEE||role==MobRole.PARROT||role==MobRole.PHANTOM||role==MobRole.DRAGON) {
            p.setColor(0x99d9eaff);float wing=(float)Math.sin(t*14)*5;
            c.drawRect(x+3,y+13+wing,x+12,y+17+wing,p);c.drawRect(x+30,y+13-wing,x+39,y+17-wing,p);
        } else if(role==MobRole.SLIME||role==MobRole.MAGMA_CUBE) {
            p.setColor(0x88ffffff);c.drawRect(x+14,y+16,x+18,y+20,p);c.drawRect(x+26,y+16,x+30,y+20,p);
        } else if(role==MobRole.CREEPER&&m.charge>0) {
            p.setColor(0xffff6c55);c.drawRect(x+7,y+4,x+12,y+7,p);
        } else if(role==MobRole.GUARDIAN) {
            p.setColor(0xffffedaa);if(m.attackTimer>1)c.drawRect(x+20,y+20,x+24,y+24,p);
        }
    }

    private void drawPlayer(Canvas c) {
        float sx=playerX-cameraX,sy=playerY-cameraY;
        float step=(float)Math.sin(playerWalk)*4;
        p.setColor(0x66303030);c.drawOval(sx+1,sy+43,sx+27,sy+49,p);
        p.setColor(0xff305b94);
        c.drawRect(sx+5,sy+34,sx+12,sy+45+step,p);
        c.drawRect(sx+17,sy+34-step,sx+24,sy+45,p);
        p.setColor(0xff4b83bd);c.drawRect(sx+4,sy+14,sx+24,sy+36,p);
        p.setColor(0xffd6a77d);c.drawRect(sx+5,sy+1,sx+23,sy+15,p);
        p.setColor(0xff654532);c.drawRect(sx+5,sy,sx+23,sy+5,p);
        p.setColor(Color.WHITE);c.drawRect(sx+(facingRight?16:8),sy+7,sx+(facingRight?19:11),sy+10,p);
        p.setColor(0xffd6a77d);
        float arm=swing>0?(float)Math.sin(swing*3.14f)*-9:step*.4f;
        c.drawRect(sx+(facingRight?21:1),sy+17+arm,sx+(facingRight?27:7),sy+31+arm,p);
    }

    private void drawParticles(Canvas c) {
        for(Particle a:particles) {
            p.setColor(a.color);c.drawRect(a.x-cameraX,a.y-cameraY,a.x-cameraX+a.size,a.y-cameraY+a.size,p);
        }
        for(Projectile q:projectiles) {
            float x=q.x-cameraX,y=q.y-cameraY;
            if(q.type==1) {
                p.setColor(0xffb7a99a);p.setStrokeWidth(2);c.drawLine(x-7,y+3,x+7,y-3,p);
                p.setColor(0xffece4dc);c.drawRect(x+4,y-4,x+8,y,p);
            } else if(q.type==2) {
                p.setColor(0xffe9f7ff);c.drawRect(x-4,y-4,x+5,y+5,p);p.setColor(0xffb5d8f0);c.drawRect(x-2,y-2,x+2,y+2,p);
            } else if(q.type==3) {
                p.setColor(0xff9d64db);c.drawRect(x-5,y-5,x+5,y+5,p);p.setColor(0xffdb9cff);c.drawRect(x-2,y-7,x+2,y-2,p);
            } else if(q.type==4) {
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0x9963e4d7);c.drawCircle(x,y,5+(q.phase%13),p);p.setStyle(Paint.Style.FILL);
            } else {
                p.setColor(q.type==5?0xffff642b:0xffc83c27);c.drawRect(x-7,y-7,x+7,y+7,p);
                p.setColor(0xffffd04d);c.drawRect(x-3,y-3,x+4,y+4,p);
                p.setColor(0xfffff29b);c.drawRect(x-1,y-1,x+2,y+2,p);
            }
        }
    }

    private void drawHUD(Canvas c) {
        p.setColor(0xaa101522);c.drawRoundRect(8,7,Math.min(vw*.36f,250),46,8,8,p);
        p.setColor(Color.WHITE);p.setTextSize(14);p.setFakeBoldText(true);c.drawText("CRAFTWORLD 2D",17,25,p);
        p.setTextSize(10);p.setFakeBoldText(false);c.drawText(dimensionName()+" • "+(advanced?"АНИМАЦИЯ":"ЭКО"),17,39,p);
        bar(c,17,53,88,6,health/20f,0xffdf5c58);bar(c,17,62,88,5,hunger/20f,0xffe6b24e);
        p.setColor(Color.WHITE);p.setTextSize(10);c.drawText("XP "+(int)(exp*10),113,62,p);
        button(c,worldRect,"МИР");button(c,invRect,"СУМКА");button(c,settingsRect,"НАСТР.");button(c,helpRect,"?");
        float hotW=vw*.37f,start=(vw-hotW)*.5f,cell=hotW/6f,hy=vh-58;
        for(int i=0;i<6;i++) {
            float x=start+i*cell;int item=HOTBAR[i];
            p.setColor(item==selected?0xfff1d66a:0xaa202633);c.drawRoundRect(x,hy,x+cell-3,hy+48,5,5,p);
            p.setColor(blockColor(item));c.drawRect(x+8,hy+7,x+cell-12,hy+27,p);
            p.setColor(Color.WHITE);p.setTextSize(9);c.drawText(""+counts[item],x+5,hy+41,p);
        }
        button(c,leftRect,"◀");button(c,rightRect,"▶");
        button(c,digRect,"ЛОМАТЬ");button(c,placeRect,"СТАВИТЬ");button(c,hitRect,"УДАР");button(c,jumpRect,"ПРЫЖОК ↑");
        p.setColor(0x99ffffff);p.setTextSize(9);c.drawText("ДВИЖЕНИЕ",vw*.055f,vh*.68f,p);
        c.drawText("УДЕРЖИВАЙ КНОПКИ",vw*.69f,vh*.90f,p);
        if(dimension==DIM_END&&dragonHealth<100) {
            p.setColor(0xaa21152d);c.drawRoundRect(vw*.37f,48,vw*.70f,64,5,5,p);
            p.setColor(0xff8e43c4);c.drawRoundRect(vw*.37f,48,vw*(.37f+.33f*dragonHealth/100f),64,5,5,p);
            p.setColor(Color.WHITE);p.setTextSize(9);c.drawText("ДРАКОН КРАЯ",vw*.47f,59,p);
        }
    }

    private void bar(Canvas c,float x,float y,float w,float h,float value,int color) {
        p.setColor(0xaa111722);c.drawRoundRect(x,y,x+w,y+h,3,3,p);
        p.setColor(color);c.drawRoundRect(x,y,x+w*clamp(value,0,1),y+h,3,3,p);
    }
    private void button(Canvas c,RectF r,String label) {
        p.setColor(0xdd26354a);c.drawRoundRect(r,8,8,p);
        p.setColor(Color.WHITE);p.setTextSize(Math.min(14,r.height()*.28f));p.setFakeBoldText(true);
        float width=p.measureText(label);c.drawText(label,r.centerX()-width/2,r.centerY()+p.getTextSize()*.35f,p);p.setFakeBoldText(false);
    }
    private void drawSettings(Canvas c) {
        p.setColor(0xe9141b2a);c.drawRoundRect(vw*.22f,vh*.18f,vw*.78f,vh*.82f,14,14,p);
        p.setColor(Color.WHITE);p.setTextSize(20);c.drawText("НАСТРОЙКИ",vw*.40f,vh*.31f,p);
        p.setTextSize(14);c.drawText("Графика блоков",vw*.36f,vh*.42f,p);
        p.setColor(advanced?0xff398c56:0xff4f719c);c.drawRoundRect(vw*.32f,vh*.47f,vw*.68f,vh*.59f,8,8,p);
        p.setColor(Color.WHITE);p.setTextSize(15);c.drawText(advanced?"МОЩНЫЙ • 2D АНИМАЦИЯ":"ЭКО • СТАТИЧНЫЕ 2D",vw*.34f,vh*.545f,p);
        p.setTextSize(11);c.drawText("Нажми на переключатель, чтобы изменить режим",vw*.29f,vh*.67f,p);
        c.drawText("Нажми вне окна, чтобы закрыть",vw*.36f,vh*.75f,p);
    }
    private void drawInventory(Canvas c) {
        p.setColor(0xe9141b2a);c.drawRoundRect(vw*.20f,vh*.12f,vw*.80f,vh*.88f,14,14,p);
        p.setColor(Color.WHITE);p.setTextSize(20);c.drawText("ИНВЕНТАРЬ",vw*.42f,vh*.23f,p);
        for(int i=1;i<counts.length;i++) {
            int col=(i-1)%5,row=(i-1)/5;float x=vw*.25f+col*vw*.103f,y=vh*.30f+row*vh*.13f;
            p.setColor(0xff35475c);c.drawRoundRect(x,y,x+vw*.09f,y+vh*.105f,6,6,p);
            p.setColor(blockColor(i));c.drawRect(x+7,y+7,x+vw*.09f-7,y+vh*.105f-23,p);
            p.setColor(Color.WHITE);p.setTextSize(9);c.drawText(BLOCK_NAMES[i],x+4,y+vh*.105f-11,p);
            c.drawText(""+counts[i],x+vw*.09f-20,y+vh*.105f-11,p);
        }
        p.setTextSize(11);c.drawText("Коснись блока, чтобы выбрать его для панели",vw*.31f,vh*.82f,p);
    }
    private void drawWorldMenu(Canvas c) {
        p.setColor(0xe9141b2a);c.drawRoundRect(vw*.18f,vh*.22f,vw*.82f,vh*.78f,14,14,p);
        p.setColor(Color.WHITE);p.setTextSize(20);c.drawText("ИЗМЕРЕНИЯ",vw*.41f,vh*.34f,p);
        String[] names={"ОБЫЧНЫЙ МИР","НИЖНИЙ МИР","КРАЙ"};
        int[] colors={0xff5d9c46,0xff9b3d39,0xff7252a7};
        for(int i=0;i<3;i++) {
            float x=vw*.23f+i*vw*.19f;
            p.setColor(colors[i]);c.drawRoundRect(x,vh*.43f,x+vw*.17f,vh*.64f,9,9,p);
            p.setColor(Color.WHITE);p.setTextSize(11);p.setFakeBoldText(true);
            float w=p.measureText(names[i]);c.drawText(names[i],x+(vw*.17f-w)/2,vh*.55f,p);p.setFakeBoldText(false);
            p.setTextSize(9);c.drawText(i==0?"БИОМЫ И ПЕЩЕРЫ":(i==1?"ЛАВА И КРЕПОСТИ":"ОСТРОВА И ДРАКОН"),x+4,vh*.60f,p);
        }
        p.setTextSize(11);p.setColor(Color.WHITE);c.drawText("Выбор сохранит текущий мир",vw*.37f,vh*.71f,p);
    }
    private void drawHelp(Canvas c) {
        p.setColor(0xe9141b2a);c.drawRoundRect(vw*.17f,vh*.14f,vw*.83f,vh*.86f,14,14,p);
        p.setColor(Color.WHITE);p.setTextSize(20);c.drawText("УПРАВЛЕНИЕ",vw*.40f,vh*.27f,p);
        p.setTextSize(13);c.drawText("◀  ▶  — передвижение",vw*.30f,vh*.39f,p);
        c.drawText("ПРЫЖОК ↑ — прыгать (удерживай)",vw*.30f,vh*.47f,p);
        c.drawText("ЛОМАТЬ — добыть блок перед собой",vw*.30f,vh*.55f,p);
        c.drawText("СТАВИТЬ — поставить выбранный блок",vw*.30f,vh*.63f,p);
        c.drawText("УДАР — атаковать ближайшего моба",vw*.30f,vh*.71f,p);
        p.setTextSize(10);c.drawText("Коснись экрана, чтобы вернуться в игру",vw*.32f,vh*.79f,p);
    }
    private void drawPause(Canvas c) {
        p.setColor(0xaa080c14);c.drawRect(0,0,vw,vh,p);p.setColor(Color.WHITE);p.setTextSize(24);
        c.drawText("ПАУЗА",vw*.45f,vh*.48f,p);p.setTextSize(13);c.drawText("Коснись экрана, чтобы продолжить",vw*.34f,vh*.56f,p);
    }
    private void drawToast(Canvas c) {
        p.setColor(0xdd121722);c.drawRoundRect(vw*.18f,vh*.10f,vw*.82f,vh*.20f,8,8,p);
        p.setColor(Color.WHITE);p.setTextSize(12);c.drawText(toast,vw*.21f,vh*.16f,p);
    }

    private void switchDimension(int next) {
        if(next<0||next>2||next==dimension)return;
        saveGame();dimension=next;projectiles.clear();mobs.clear();particles.clear();
        if(!loadGame())generateWorld();
        toast("Перемещение: "+dimensionName());
    }

    private void updateControlsFromPointers(MotionEvent e,boolean skipActionIndex) {
        leftHeld=rightHeld=jumpHeld=digHeld=placeHeld=hitHeld=false;
        int skip=(skipActionIndex?e.getActionIndex():-1);
        for(int i=0;i<e.getPointerCount();i++) {
            if(i==skip)continue;
            float x=e.getX(i),y=e.getY(i);
            if(leftRect.contains(x,y))leftHeld=true;
            if(rightRect.contains(x,y))rightHeld=true;
            if(jumpRect.contains(x,y))jumpHeld=true;
            if(digRect.contains(x,y))digHeld=true;
            if(placeRect.contains(x,y))placeHeld=true;
            if(hitRect.contains(x,y))hitHeld=true;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action=e.getActionMasked(),idx=e.getActionIndex();
        float x=e.getX(idx),y=e.getY(idx);
        if(action==MotionEvent.ACTION_DOWN) {
            if(paused){paused=false;return true;}
            if(helpOpen){helpOpen=false;return true;}
            if(worldMenuOpen) {
                if(y>vh*.40f&&y<vh*.68f&&x>vw*.22f&&x<vw*.78f) {
                    int choice=Math.max(0,Math.min(2,(int)((x-vw*.22f)/(vw*.19f))));
                    worldMenuOpen=false;switchDimension(choice);return true;
                }
                worldMenuOpen=false;return true;
            }
            if(settingsOpen) {
                if(x>vw*.30f&&x<vw*.70f&&y>vh*.44f&&y<vh*.63f) {
                    advanced=!advanced;prefs.edit().putBoolean("advanced",advanced).apply();
                    toast(advanced?"Включена пиксельная 2D-анимация":"Включены статичные 2D-текстуры");
                }
                settingsOpen=false;return true;
            }
            if(inventoryOpen) {
                if(x>=vw*.23f&&x<=vw*.77f&&y>=vh*.28f&&y<=vh*.78f) {
                    int col=(int)((x-vw*.25f)/(vw*.103f));
                    int row=(int)((y-vh*.30f)/(vh*.13f));
                    int item=row*5+col+1;
                    if(item>0&&item<counts.length)selected=item;
                }
                inventoryOpen=false;return true;
            }
            if(worldRect.contains(x,y)){worldMenuOpen=true;return true;}
            if(invRect.contains(x,y)){inventoryOpen=true;return true;}
            if(settingsRect.contains(x,y)){settingsOpen=true;return true;}
            if(helpRect.contains(x,y)){helpOpen=true;return true;}
            if(y>vh-62&&x>vw*.30f&&x<vw*.70f) {
                float cell=(vw*.37f)/6f;int slot=Math.max(0,Math.min(5,(int)((x-(vw-vw*.37f)*.5f)/cell)));
                selected=HOTBAR[slot];return true;
            }
        }
        if(action==MotionEvent.ACTION_UP) {
            leftHeld=rightHeld=jumpHeld=digHeld=placeHeld=hitHeld=false;jumpWasDown=false;return true;
        }
        if(action==MotionEvent.ACTION_CANCEL) {
            leftHeld=rightHeld=jumpHeld=digHeld=placeHeld=hitHeld=false;jumpWasDown=false;return true;
        }
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_MOVE) {
            updateControlsFromPointers(e,false);return true;
        }
        if(action==MotionEvent.ACTION_POINTER_UP) {
            updateControlsFromPointers(e,true);return true;
        }
        return true;
    }

    public void saveGame() {
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            DataOutputStream out=new DataOutputStream(bytes);
            out.writeInt(2);out.writeInt(dimension);out.writeLong(seed);out.writeInt(WORLD_W);out.writeInt(WORLD_H);
            for(int x=0;x<WORLD_W;x++)for(int y=0;y<WORLD_H;y++)out.writeByte(world[x][y]);
            out.writeFloat(playerX);out.writeFloat(playerY);out.writeFloat(health);out.writeFloat(hunger);
            for(int n:counts)out.writeInt(n);
            out.writeInt(selected);out.writeBoolean(advanced);out.writeFloat(dragonHealth);out.writeInt(dayTick);out.flush();
            prefs.edit().putString("world_"+dimension,Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP))
                    .putBoolean("advanced",advanced).apply();
        } catch(Exception ignored) {}
    }

    private boolean loadGame() {
        try {
            String s=prefs.getString("world_"+dimension,null);
            boolean old=false;
            if((s==null||s.isEmpty())&&dimension==DIM_OVERWORLD){s=prefs.getString("world","");old=true;}
            if(s==null||s.isEmpty())return false;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(Base64.decode(s,Base64.DEFAULT)));
            int version=in.readInt();
            if(version==1) {
                if(dimension!=DIM_OVERWORLD)return false;
                seed=in.readLong();if(in.readInt()!=WORLD_W||in.readInt()!=WORLD_H)return false;
                for(int x=0;x<WORLD_W;x++)for(int y=0;y<WORLD_H;y++)world[x][y]=in.readUnsignedByte();
                playerX=in.readFloat();playerY=in.readFloat();health=in.readFloat();hunger=in.readFloat();
                for(int i=0;i<13;i++)counts[i]=in.readInt();
                selected=in.readInt();advanced=in.readBoolean();dragonHealth=100;dayTick=0;
            } else if(version==2) {
                int storedDim=in.readInt();if(storedDim!=dimension)return false;
                seed=in.readLong();if(in.readInt()!=WORLD_W||in.readInt()!=WORLD_H)return false;
                for(int x=0;x<WORLD_W;x++)for(int y=0;y<WORLD_H;y++)world[x][y]=in.readUnsignedByte();
                playerX=in.readFloat();playerY=in.readFloat();health=in.readFloat();hunger=in.readFloat();
                for(int i=0;i<counts.length;i++)counts[i]=in.readInt();
                selected=in.readInt();advanced=in.readBoolean();dragonHealth=in.readFloat();dayTick=in.readInt();
            } else return false;
            selected=Math.max(1,Math.min(counts.length-1,selected));
            for(int x=0;x<WORLD_W;x++){surface[x]=WORLD_H-3;for(int y=1;y<WORLD_H-2;y++)if(world[x][y]!=AIR){surface[x]=y;break;}}
            spawnMobs(new Random(seed+dimension*701L+7));
            if(old)saveGame();
            return true;
        } catch(Exception e){return false;}
    }

    private void toast(String s){toast=s;toastUntil=SystemClock.uptimeMillis()+2600;}
    private static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    @Override protected void onDetachedFromWindow(){saveGame();removeCallbacks(frameLoop);super.onDetachedFromWindow();}
}
