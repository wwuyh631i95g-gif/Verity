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

    private final Paint p = new Paint();    private final Paint p = new Paint();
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
        Random r=new Random(seed);
        for(int x=0;x<WORLD_W;x++) {
            biome[x]=(x/38)%5;
            int h=22+(int)(Math.sin(x*.071)*3)+(int)(Math.sin(x*.19)*2)+r.nextInt(3)-1;
            if (biome[x]==1) h+=1;
            if (biome[x]==2) h-=1;
            if (biome[x]==3) h-=3;
            if (biome[x]==4) h+=2;
            surface[x]=Math.max(14,Math.min(32,h));
            for(int y=0;y<WORLD_H;y++) {
                if(y<surface[x]) world[x][y]=AIR;
                else if(y==surface[x]) world[x][y]=(biome[x]==1?SAND:(biome[x]==2?ICE:(biome[x]==3?STONE:GRASS)));
                else if(y<surface[x]+4) world[x][y]=(biome[x]==1?SAND:(biome[x]==3?STONE:DIRT));
                else if(y>WORLD_H-5) world[x][y]=DEEP;
                else world[x][y]=(y>surface[x]+17?DEEP:STONE);
            }
        }
        // Caves, mineral pockets, shallow pools and lava pockets.
        for(int i=0;i<165;i++) {
            int cx=4+r.nextInt(WORLD_W-8), cy=surface[cx]+5+r.nextInt(24);
            int rx=2+r.nextInt(5), ry=1+r.nextInt(3);
            for(int x=Math.max(1,cx-rx);x<Math.min(WORLD_W-1,cx+rx);x++)
                for(int y=Math.max(1,cy-ry);y<Math.min(WORLD_H-2,cy+ry);y++)
                    if(((x-cx)*(x-cx))/(float)(rx*rx)+((y-cy)*(y-cy))/(float)(ry*ry)<1.0f
                            && world[x][y]!=DEEP) world[x][y]=AIR;
        }
        for(int i=0;i<240;i++) {
            int x=2+r.nextInt(WORLD_W-4), y=surface[x]+4+r.nextInt(27);
            if(y>=WORLD_H-3) continue;
            if(r.nextInt(100)<64) world[x][y]=ORE;
            else world[x][y]=STONE;
        }
        for(int i=0;i<13;i++) {
            int x=4+r.nextInt(WORLD_W-8), y=surface[x]+1;
            if(biome[x]!=1 && r.nextBoolean()) {
                for(int d=0;d<3;d++) if(y+d<WORLD_H) world[x][y+d]=WATER;
            }
        }
        // Underground lava pockets at the deepest cave levels.
        for(int i=0;i<18;i++) {
            int x=4+r.nextInt(WORLD_W-8), y=Math.min(WORLD_H-4,surface[x]+22+r.nextInt(7));
            if(world[x][y]==AIR) {
                world[x][y]=LAVA;
                if(world[x+1][y]==AIR)world[x+1][y]=LAVA;
                if(world[x][y+1]==AIR)world[x][y+1]=LAVA;
            }
        }
        for(int x=5;x<WORLD_W-5;x++) {
            if(biome[x]!=1 && r.nextInt(100)<9 && world[x][surface[x]-1]==AIR) {
                int trunk=3+r.nextInt(3);
                for(int t=1;t<=trunk;t++) world[x][surface[x]-t]=WOOD;
                int top=surface[x]-trunk;
                for(int dx=-2;dx<=2;dx++) for(int dy=-2;dy<=1;dy++) {
                    int xx=x+dx, yy=top+dy;
                    if(xx>0&&xx<WORLD_W&&yy>0&&yy<WORLD_H&&world[xx][yy]==AIR
                            && Math.abs(dx)+Math.abs(dy)<5) world[xx][yy]=LEAVES;
                }
            }
        }
        playerX=11*TS; playerY=surface[11]*TS-48;
        counts[1]=80; counts[2]=80; counts[3]=40; counts[5]=20; counts[7]=30;
        counts[9]=20; counts[10]=2; counts[11]=10;
        mobs.clear();
        // One exact source sprite per creature type; no generated or substituted mob art.
        for(int id=0;id<MOB_TOTAL;id++) {
            int x=18+r.nextInt(WORLD_W-36);
            mobs.add(new Mob(id,x*TS,surface[x]*TS-30,r));
        }
        toast("Мир создан. Добро пожаловать!");
        saveGame();
    }

    private void update(float dt) {
        elapsed+=(long)(dt*1000);
        dayTick=(dayTick+1)%24000;
        float move=leftHeld?-1f:(rightHeld?1f:0f);
        if (move!=0) { vx=move*150f; facingRight=move>0; }
        else vx*=0.78f;
        boolean inWater=atBlock(playerX+10,playerY+25)==WATER || atBlock(playerX+10,playerY+42)==WATER;
        if (jumpHeld && grounded) { vy=-300; grounded=false; }
        if (inWater) { vy=Math.min(vy,70); if(jumpHeld) vy=-115; vx*=0.92f; }
        vy=Math.min(520,vy+790*dt);
        movePlayer(vx*dt,0);
        movePlayer(0,vy*dt);
        grounded=solidAt(playerX+7,playerY+46)||solidAt(playerX+20,playerY+46);
        if(grounded&&vy>0) vy=0;
        if (digHeld && mineClock<=0) { mineBlock(); mineClock=8; }
        if (placeHeld && mineClock<=0) { placeBlock(); mineClock=8; }
        if (hitHeld && hitClock<=0) { hitMob(); hitClock=18; }
        if(mineClock>0)mineClock--; if(hitClock>0)hitClock--;
        hunger=Math.max(0,hunger-dt*.012f);
        if(hunger>18&&health<20)health=Math.min(20,health+dt*.025f);
        if(hunger<2)health=Math.max(0,health-dt*.015f);
        if(health<=0) { health=15; hunger=12; playerX=11*TS; playerY=surface[11]*TS-48; toast("Ты вернулся на точку появления."); }
        updateMobs(dt,inWater);
        updateParticles(dt);
        cameraX=clamp(playerX-vw*.48f,0,WORLD_W*TS-vw);
        cameraY=clamp(playerY-vh*.57f,0,WORLD_H*TS-vh);
        if(++saveClock>1800){saveClock=0;saveGame();}
    }

    private void movePlayer(float dx,float dy) {
        float nx=playerX+dx, ny=playerY+dy;
        if(dx!=0) {
            if(!solidAt(nx+(dx>0?24:0),playerY+8)&&!solidAt(nx+(dx>0?24:0),playerY+42)) playerX=nx;
            else vx=0;
        } else if(dy!=0) {
            if(!solidAt(playerX+5,ny+(dy>0?46:0))&&!solidAt(playerX+22,ny+(dy>0?46:0))) playerY=ny;
            else { if(dy>0) grounded=true; vy=0; }
        }
    }

    private int atBlock(float px,float py) {
        int x=(int)Math.floor(px/TS), y=(int)Math.floor(py/TS);
        if(x<0||x>=WORLD_W||y<0||y>=WORLD_H)return DEEP;
        return world[x][y];
    }
    private boolean solidAt(float x,float y) {
        int b=atBlock(x,y);
        return b!=AIR&&b!=WATER&&b!=LAVA&&b!=LEAVES;
    }
    private void updateMobs(float dt,boolean playerInWater) {
        boolean night=dayTick>13000&&dayTick<22500;
        for(Mob m:mobs) {
            m.mood++;
            float distance=playerX-m.x;
            boolean hostile=isHostile(m.id);
            boolean aquatic=isAquatic(m.id);
            if(aquatic) {
                if(atBlock(m.x+12,m.y+15)!=WATER) m.y+=Math.sin(elapsed*.002+m.phase)*.18f;
                else {m.x+=Math.signum(distance)*18*dt; m.y+=Math.sin(elapsed*.004+m.phase)*12*dt;}
            } else if(isTeleporter(m.id)) {
                if(Math.abs(distance)<250 && m.mood%300==0) {
                    m.x=clamp(playerX+(distance<0?1:-1)*(110+Math.abs(distance)*.35f),TS,WORLD_W*TS-TS);
                    spawnSparkles(m.x,m.y,Color.rgb(166,88,255));
                } else roam(m,dt,hostile&&night);
            } else if(isClimber(m.id)) {
                if(blockAtWorld(m.x+m.direction*14,m.y+30)!=AIR) {m.y-=30*dt*4;m.x+=m.direction*28*dt;}
                else roam(m,dt,hostile&&night);
            } else if(isFlyer(m.id)) {
                m.x+=m.direction*27*dt;
                m.y+=Math.sin(elapsed*.003+m.phase)*18*dt;
            } else {
                roam(m,dt,hostile&&night);
            }
            m.y+=m.vy*dt;
            m.vy=Math.min(260,m.vy+500*dt);
            int foot=atBlock(m.x+12,m.y+33);
            if(foot!=AIR&&foot!=WATER&&foot!=LEAVES&&foot!=LAVA){m.y=(float)Math.floor((m.y+34)/TS)*TS-34;m.vy=0;m.onGround=true;}
            else m.onGround=false;
            m.x=clamp(m.x,TS,WORLD_W*TS-TS);
            if(hostile&&Math.abs(distance)<28&&moodReady(m)) {health=Math.max(0,health-.35f); if(playerX<m.x)vx=-80;else vx=80;}
        }
        // Passive mobs remain in the world; the same source sprites are merely flipped and bobbed.
    }

    private boolean moodReady(Mob m){return m.mood%44==0;}
    private void roam(Mob m,float dt,boolean chase) {
        float dx=playerX-m.x;
        if(chase&&Math.abs(dx)<230) m.direction=dx<0?-1:1;
        else if(m.mood%155==0) m.direction=-m.direction;
        m.x+=m.direction*(chase?45:18)*dt;
        if(m.onGround && (blockAtWorld(m.x+m.direction*24,m.y+25)!=AIR || m.mood%210==0))m.vy=-190;
    }
    private int blockAtWorld(float x,float y) {
        int tx=(int)(x/TS),ty=(int)(y/TS);
        if(tx<0||tx>=WORLD_W||ty<0||ty>=WORLD_H)return DEEP;
        return world[tx][ty];
    }
    private boolean isHostile(int id) {
        return id==0||id==4||id==8||id==11||id==13||id==16||id==18||id==21||id==25
                ||id==27||id==31||id==34||id==37||id==42||id==48||id==54||id==60||id==65||id==71||id==79;
    }
    private boolean isAquatic(int id){return id==34||id==35||id==36||id==39||id==52||id==57||id==83;}
    private boolean isFlyer(int id){return id==0||id==1||id==13||id==16||id==24||id==31||id==42||id==50||id==59;}
    private boolean isTeleporter(int id){return id==11;}
    private boolean isClimber(int id){return id==18;}

    private void updateParticles(float dt) {
        for(int i=particles.size()-1;i>=0;i--) {
            Particle a=particles.get(i); a.x+=a.vx*dt;a.y+=a.vy*dt;a.vy+=30*dt;a.life-=dt*1.6f;
            if(a.life<=0)particles.remove(i);
        }
        if(advanced && (dayTick%13==0)) {
            int x=(int)(playerX/TS)+new Random().nextInt(11)-5;
            int y=surface[Math.max(0,Math.min(WORLD_W-1,x))];
            if(x>=0&&x<WORLD_W && y>0 && biome[x]==0 && Math.random()<.25)
                particles.add(new Particle(x*TS+16,y*TS-8,0,-7,Color.rgb(210,245,125)));
        }
    }

    private void mineBlock() {
        int tx=(int)(playerX/TS)+(facingRight?1:-1), ty=(int)((playerY+26)/TS);
        if(tx<0||tx>=WORLD_W||ty<0||ty>=WORLD_H)return;
        int b=world[tx][ty];
        if(b==AIR||b==DEEP)return;
        world[tx][ty]=AIR; counts[Math.min(12,b)]++; worldChanges++;
        exp+=.1f; spawnSparkles(tx*TS+16,ty*TS+16,Color.rgb(238,207,130));
    }
    private void placeBlock() {
        int tx=(int)(playerX/TS)+(facingRight?1:-1), ty=(int)((playerY+25)/TS);
        if(tx<0||tx>=WORLD_W||ty<0||ty>=WORLD_H||world[tx][ty]!=AIR)return;
        int b=selected;
        if(b<1||b>12||counts[b]<=0)return;
        if(tx*TS>playerX-25&&tx*TS<playerX+25&&ty*TS>playerY-40&&ty*TS<playerY+45)return;
        world[tx][ty]=b;counts[b]--;worldChanges++;
    }
    private void hitMob() {
        for(Mob m:mobs) if(Math.abs(m.x-playerX)<64&&Math.abs(m.y-playerY)<50) {
            m.vx=(m.x<playerX?-1:1)*180;m.vy=-130;m.x+=m.vx*.08f;
            spawnSparkles(m.x+16,m.y+16,Color.rgb(255,225,120));
            exp+=.2f; return;
        }
    }
    private void spawnSparkles(float x,float y,int c) {
        for(int i=0;i<6;i++) particles.add(new Particle(x,y,(float)(Math.random()*90-45),(float)(Math.random()*-90),c));
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        vw=getWidth();vh=getHeight();
        if(vw<2||vh<2)return;
        jumpRect.set(vw*.84f,vh*.70f,vw*.98f,vh*.90f);
        digRect.set(vw*.64f,vh*.73f,vw*.75f,vh*.90f);
        placeRect.set(vw*.76f,vh*.73f,vw*.84f,vh*.90f);
        hitRect.set(vw*.88f,vh*.48f,vw*.98f,vh*.65f);
        settingsRect.set(vw*.84f,8,vw*.98f,vh*.13f);
        invRect.set(vw*.67f,8,vw*.81f,vh*.13f);
        drawBackground(c);
        drawWorld(c);
        drawMobs(c);
        drawPlayer(c);
        drawParticles(c);
        drawHUD(c);
        if(settingsOpen)drawSettings(c);
        if(inventoryOpen)drawInventory(c);
        if(paused)drawPause(c);
        if(SystemClock.uptimeMillis()<toastUntil)drawToast(c);
    }

    private void drawBackground(Canvas c) {
        float daylight=(float)(.5+.5*Math.sin(dayTick/24000.0*Math.PI*2-Math.PI/2));
        int sky=Color.rgb((int)(13+95*daylight),(int)(22+145*daylight),(int)(48+178*daylight));
        c.drawColor(sky);
        p.setColor(Color.argb((int)(210*daylight),255,240,170));
        float sx=vw*(.15f+(dayTick/24000f)*.7f);
        c.drawCircle(sx,vh*.22f,18,p);
        p.setColor(Color.argb((int)(145*(1-daylight)),225,233,255));
        c.drawCircle(vw-sx,vh*.18f,13,p);
        p.setColor(Color.argb(45,28,63,74));
        for(int i=0;i<8;i++){
            float x=(i*190-cameraX*.22f)%(vw+240);
            c.drawRect(x,vh*.53f,x+140,vh*.69f,p);
        }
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
        if(b==WATER) {
            p.setColor(0xff3d8fc2);c.drawRect(sx,sy,sx+TS,sy+TS,p);
            p.setColor(0xff6fc3e8);c.drawRect(sx+3,sy+7,sx+12,sy+9,p);
            if(advanced){p.setColor(0x99d5f7ff);int shift=(int)((elapsed/60+x*9)%21);c.drawRect(sx+shift,sy+17,sx+shift+6,sy+19,p);}
            return;
        }
        int[] advancedTiles={0,1,0,14,15,7,9,13,2,12,10,8,9};
        int ti=advanced?advancedTiles[Math.min(12,Math.max(0,b))]:TILE_FOR_BLOCK[Math.min(12,Math.max(0,b))];
        Bitmap atlas=advanced?advancedAtlas:simpleAtlas;
        int rows=advanced?4:2;
        if(atlas!=null) {
            int col=ti%4,row=ti/4;
            src.set(col*32,row*32,(col+1)*32,(row+1)*32);
            dst.set((int)sx,(int)sy,(int)sx+TS,(int)sy+TS);
            c.drawBitmap(atlas,src,dst,art);
        } else {
            int[] colors={0,0xff75ad47,0xff906343,0xff888b91,0xff37394b,0xffd9bd7a,0xff4a91c4,0xff93643a,0xff4b963b,0xffa45d4e,0xffed6527,0xff61b5c5,0xffa2dceb};
            p.setColor(colors[Math.min(12,b)]);c.drawRect(sx,sy,sx+TS,sy+TS,p);
        }
        if(b==ORE) {
            p.setColor(0x99b9f4f4);c.drawRect(sx+7,sy+7,sx+11,sy+11,p);c.drawRect(sx+22,sy+19,sx+26,sy+23,p);
        }
        if(!advanced)return;
        long phase=(elapsed/65+x*13+y*7);
        if(b==WATER) {
            p.setColor(Color.argb(95,185,235,255));
            int w=(int)(Math.sin(phase*.12)*7+10);
            c.drawRect(sx+w,sy+5,sx+w+7,sy+7,p);
        } else if(b==LAVA) {
            p.setColor(Color.argb(150,255,190,52));
            int w=(int)(Math.sin(phase*.08)*8+12);
            c.drawRect(sx+w,sy+11,sx+w+5,sy+14,p);
        } else if(b==GRASS && (phase%7==0)) {
            p.setColor(0x99d9ff83);c.drawRect(sx+((int)phase%23),sy+3,sx+((int)phase%23)+2,sy+5,p);
        } else if(b==STONE && (x+y)%11==0) {
            p.setColor(0x559deaff);c.drawRect(sx+18,sy+17,sx+21,sy+20,p);
        }
    }

    private void drawMobs(Canvas c) {
        if(mobAtlas==null)return;
        float cw=mobAtlas.getWidth()/8f, ch=mobAtlas.getHeight()/11f;
        for(Mob m:mobs) {
            float bob=(float)Math.sin(elapsed*.006+m.phase)*(isFlyer(m.id)?4:2);
            float sx=m.x-cameraX-8, sy=m.y-cameraY+bob;
            float size=35;
            p.setColor(0x55303030);c.drawOval(sx+4,sy+29,sx+31,sy+35,p);
            int col=m.id%8,row=m.id/8;
            src.set((int)(col*cw),(int)(row*ch),(int)((col+1)*cw),(int)((row+1)*ch));
            if(m.direction<0) {
                c.save();c.scale(-1,1,sx+size*.5f,sy+size*.5f);
                dst.set((int)sx,(int)sy,(int)sx+(int)size,(int)sy+(int)size);
                c.drawBitmap(mobAtlas,src,dst,art);c.restore();
            } else {
                dst.set((int)sx,(int)sy,(int)sx+(int)size,(int)sy+(int)size);
                c.drawBitmap(mobAtlas,src,dst,art);
            }
        }
    }

    private void drawPlayer(Canvas c) {
        float sx=playerX-cameraX,sy=playerY-cameraY;
        p.setColor(0x66303030);c.drawOval(sx+2,sy+42,sx+26,sy+48,p);
        p.setColor(0xff4b83bd);c.drawRect(sx+5,sy+14,sx+23,sy+36,p);
        p.setColor(0xffd6a77d);c.drawRect(sx+6,sy+1,sx+22,sy+15,p);
        p.setColor(0xff654532);c.drawRect(sx+6,sy,sx+22,sy+5,p);
        p.setColor(0xff305b94);c.drawRect(sx+6,sy+35,sx+12,sy+45,p);c.drawRect(sx+17,sy+35,sx+23,sy+45,p);
        p.setColor(Color.WHITE);c.drawRect(sx+(facingRight?16:8),sy+7,sx+(facingRight?19:11),sy+10,p);
    }

    private void drawParticles(Canvas c) {
        for(Particle a:particles) {
            p.setColor(a.color);c.drawRect(a.x-cameraX,a.y-cameraY,a.x-cameraX+3,a.y-cameraY+3,p);
        }
    }

    private void drawHUD(Canvas c) {
        p.setColor(0xaa101522);c.drawRoundRect(8,8,Math.min(vw*.50f,310),45,8,8,p);
        p.setColor(Color.WHITE);p.setTextSize(15);p.setFakeBoldText(true);
        c.drawText("CRAFTWORLD 2D",18,27,p);
        p.setTextSize(10);p.setFakeBoldText(false);
        c.drawText(advanced?"КАЧЕСТВО: МАКС":"КАЧЕСТВО: ЭКО",18,39,p);
        bar(c,18,53,100,6,health/20f,0xffdf5c58);
        bar(c,18,63,100,5,hunger/20f,0xffe6b24e);
        p.setColor(Color.WHITE);p.setTextSize(10);c.drawText("XP "+(int)(exp*10),128,63,p);
        button(c,invRect,"СУМКА");button(c,settingsRect,"НАСТР.");
        float hotW=vw*.37f, start=(vw-hotW)*.5f, cell=hotW/6f, y=vh-64;
        for(int i=0;i<6;i++) {
            float x=start+i*cell;
            p.setColor(i==selected-1?0xfff1d66a:0xaa202633);c.drawRoundRect(x,y,x+cell-3,y+47,5,5,p);
            int item=i+1;
            p.setColor(item==1?0xff6ba746:item==5?0xffd8bd7c:0xff9b8060);
            c.drawRect(x+8,y+7,x+cell-12,y+27,p);
            p.setColor(Color.WHITE);p.setTextSize(9);c.drawText(""+counts[item],x+5,y+41,p);
        }
        p.setColor(0x990c111b);c.drawRoundRect(10,vh-112,vw*.30f,vh-8,15,15,p);
        p.setColor(0xffc7d5e5);c.drawCircle(vw*.15f,vh-60,24,p);
        p.setColor(0xff506277);c.drawCircle(vw*.15f+joyX*13,vh-60+joyY*13,12,p);
        button(c,jumpRect,"ПРЫЖОК");button(c,digRect,"КОПАТЬ");button(c,placeRect,"СТАВИТЬ");button(c,hitRect,"УДАР");
        p.setColor(Color.WHITE);p.setTextSize(9);c.drawText("ДЕНЬ "+(dayTick/1000+1),vw*.43f,22,p);
    }

    private void bar(Canvas c,float x,float y,float w,float h,float value,int color) {
        p.setColor(0xaa111722);c.drawRoundRect(x,y,x+w,y+h,3,3,p);
        p.setColor(color);c.drawRoundRect(x,y,x+w*clamp(value,0,1),y+h,3,3,p);
    }
    private void button(Canvas c,RectF r,String label) {
        p.setColor(0xdd26354a);c.drawRoundRect(r,8,8,p);
        p.setColor(Color.WHITE);p.setTextSize(11);p.setFakeBoldText(true);
        c.drawText(label,r.left+7,r.centerY()+4,p);p.setFakeBoldText(false);
    }
    private void drawSettings(Canvas c) {
        p.setColor(0xe9141b2a);c.drawRoundRect(vw*.25f,vh*.23f,vw*.75f,vh*.77f,14,14,p);
        p.setColor(Color.WHITE);p.setTextSize(19);c.drawText("НАСТРОЙКИ",vw*.42f,vh*.34f,p);
        p.setTextSize(14);c.drawText("Качество блоков:",vw*.34f,vh*.45f,p);
        p.setColor(advanced?0xff66bd68:0xff4f719c);
        c.drawRoundRect(vw*.35f,vh*.50f,vw*.65f,vh*.60f,8,8,p);
        p.setColor(Color.WHITE);c.drawText(advanced?"МОЩНЫЙ РЕЖИМ":"ЭКО-РЕЖИМ",vw*.40f,vh*.56f,p);
        p.setTextSize(11);c.drawText("Нажми на режим, чтобы переключить",vw*.32f,vh*.68f,p);
        c.drawText("Нажми вне окна, чтобы закрыть",vw*.36f,vh*.73f,p);
    }
    private void drawInventory(Canvas c) {
        p.setColor(0xe9141b2a);c.drawRoundRect(vw*.22f,vh*.17f,vw*.78f,vh*.83f,14,14,p);
        p.setColor(Color.WHITE);p.setTextSize(19);c.drawText("ИНВЕНТАРЬ",vw*.42f,vh*.29f,p);
        for(int i=1;i<=12;i++) {
            int col=(i-1)%4,row=(i-1)/4;
            float x=vw*.29f+col*vw*.105f,y=vh*.36f+row*vh*.12f;
            p.setColor(0xff35475c);c.drawRoundRect(x,y,x+vw*.085f,y+vh*.09f,6,6,p);
            p.setColor(Color.WHITE);p.setTextSize(12);c.drawText("БЛОК "+i,x+5,y+17,p);
            c.drawText(""+counts[i],x+5,y+34,p);
        }
        p.setTextSize(11);c.drawText("Коснись ячейки, чтобы выбрать",vw*.36f,vh*.76f,p);
    }
    private void drawPause(Canvas c) {
        p.setColor(0xaa080c14);c.drawRect(0,0,vw,vh,p);
        p.setColor(Color.WHITE);p.setTextSize(24);c.drawText("ПАУЗА",vw*.45f,vh*.48f,p);
        p.setTextSize(13);c.drawText("Коснись экрана, чтобы продолжить",vw*.34f,vh*.56f,p);
    }
    private void drawToast(Canvas c) {
        p.setColor(0xdd121722);c.drawRoundRect(vw*.22f,vh*.12f,vw*.78f,vh*.21f,8,8,p);
        p.setColor(Color.WHITE);p.setTextSize(12);c.drawText(toast,vw*.25f,vh*.17f,p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a=e.getActionMasked(), idx=e.getActionIndex();
        float x=e.getX(idx), y=e.getY(idx);
        if(a==MotionEvent.ACTION_DOWN) {
            if(paused){paused=false;return true;}
            if(settingsOpen) {
                if(x>vw*.30f&&x<vw*.70f&&y>vh*.46f&&y<vh*.64f){advanced=!advanced;prefs.edit().putBoolean("advanced",advanced).apply();toast(advanced?"Мощный режим":"Эко-режим");}
                settingsOpen=false;return true;
            }
            if(inventoryOpen) {
                if(x>=vw*.27f&&x<=vw*.72f&&y>=vh*.33f&&y<=vh*.72f) {
                    int col=(int)((x-vw*.29f)/(vw*.105f));int row=(int)((y-vh*.36f)/(vh*.12f));
                    selected=Math.max(1,Math.min(12,row*4+col+1));
                }
                inventoryOpen=false;return true;
            }
            if(settingsRect.contains(x,y)){settingsOpen=true;return true;}
            if(invRect.contains(x,y)){inventoryOpen=true;return true;}
            if(y<vh*.16f&&x>vw*.5f){paused=true;return true;}
            if(y>vh-64 && x>vw*.31f && x<vw*.69f) {
                float cell=(vw*.37f)/6f;selected=Math.max(1,Math.min(6,(int)((x-(vw-vw*.37f)*.5f)/cell)+1));return true;
            }
        }
        if(a==MotionEvent.ACTION_UP) {
            leftHeld=rightHeld=jumpHeld=digHeld=placeHeld=hitHeld=false;joyX=joyY=0;
            if(y<vh*.16f&&x>vw*.5f&&x<vw*.83f) inventoryOpen=true;
            return true;
        }
        if(a==MotionEvent.ACTION_CANCEL) {
            leftHeld=rightHeld=jumpHeld=digHeld=placeHeld=hitHeld=false;joyX=joyY=0;return true;
        }
        if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN||a==MotionEvent.ACTION_MOVE) {
            leftHeld=rightHeld=jumpHeld=digHeld=placeHeld=hitHeld=false;
            joyX=joyY=0;
            for(int i=0;i<e.getPointerCount();i++) {
                float tx=e.getX(i),ty=e.getY(i);
                if(tx<vw*.31f&&ty>vh*.48f) {
                    joyX=clamp((tx-vw*.15f)/32f,-1,1);
                    joyY=clamp((ty-(vh-60))/32f,-1,1);
                    leftHeld=joyX<-.18f;rightHeld=joyX>.18f;
                }
                if(jumpRect.contains(tx,ty))jumpHeld=true;
                if(digRect.contains(tx,ty))digHeld=true;
                if(placeRect.contains(tx,ty))placeHeld=true;
                if(hitRect.contains(tx,ty))hitHeld=true;
            }
            return true;
        }
        return true;
    }

    public void saveGame() {
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            DataOutputStream out=new DataOutputStream(bytes);
            out.writeInt(1);out.writeLong(seed);out.writeInt(WORLD_W);out.writeInt(WORLD_H);
            for(int x=0;x<WORLD_W;x++)for(int y=0;y<WORLD_H;y++)out.writeByte(world[x][y]);
            out.writeFloat(playerX);out.writeFloat(playerY);out.writeFloat(health);out.writeFloat(hunger);
            for(int n:counts)out.writeInt(n);
            out.writeInt(selected);out.writeBoolean(advanced);out.flush();
            prefs.edit().putString("world",Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP)).apply();
        } catch(Exception ignored) {}
    }
    private boolean loadGame() {
        try {
            String s=prefs.getString("world","");
            if(s.isEmpty())return false;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(Base64.decode(s,Base64.DEFAULT)));
            if(in.readInt()!=1)return false;
            seed=in.readLong();if(in.readInt()!=WORLD_W||in.readInt()!=WORLD_H)return false;
            for(int x=0;x<WORLD_W;x++)for(int y=0;y<WORLD_H;y++)world[x][y]=in.readUnsignedByte();
            playerX=in.readFloat();playerY=in.readFloat();health=in.readFloat();hunger=in.readFloat();
            for(int i=0;i<counts.length;i++)counts[i]=in.readInt();
            selected=in.readInt();advanced=in.readBoolean();
            for(int x=0;x<WORLD_W;x++){surface[x]=0;for(int y=0;y<WORLD_H;y++)if(world[x][y]!=AIR){surface[x]=y;break;}}
            Random r=new Random(seed+7);mobs.clear();
            for(int id=0;id<MOB_TOTAL;id++){int x=18+r.nextInt(WORLD_W-36);mobs.add(new Mob(id,x*TS,surface[x]*TS-34,r));}
            return true;
        } catch(Exception e){return false;}
    }
    private void toast(String s){toast=s;toastUntil=SystemClock.uptimeMillis()+2200;}
    private static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    @Override protected void onDetachedFromWindow(){saveGame();removeCallbacks(frameLoop);super.onDetachedFromWindow();}
}
