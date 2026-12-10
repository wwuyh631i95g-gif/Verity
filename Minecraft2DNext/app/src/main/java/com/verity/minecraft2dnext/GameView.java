package com.verity.minecraft2dnext;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.os.SystemClock;
import android.util.Base64;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * BlockWorld 2D is a standalone side-view sandbox written for Android Canvas.
 * Pixel art atlases are made from the user's supplied screenshot textures and existing player art.
 */
public final class GameView extends View {
    private static final int WORLD_W = 640;
    private static final int WORLD_H = 88;
    private static final int MOB_COUNT = 84;
    private static final int SAVE_VERSION = 3;

    private static final int AIR=0, GRASS=1, DIRT=2, STONE=3, BEDROCK=4,
            LOG=5, LEAVES=6, SAND=7, WATER=8, COAL=9, IRON=10, GOLD=11,
            CRYSTAL=12, SNOW=13, ICE=14, GLASS=15, PLANKS=16, BRICK=17,
            TABLE=18, FURNACE=19, CHEST=20, TORCH=21, LADDER=22, DOOR=23,
            FENCE=24, SLAB=25, LAMP=26, FARMLAND=27, SEEDS=28, CROP=29,
            WHEAT=30, FLOWER=31, MUSHROOM=32, CACTUS=33, REED=34, WOOL=35,
            CLAY=36, BASALT=37, LAVA=38, OBSIDIAN=39, REDSTONE=40,
            LEVER=41, PLATE=42, APPLE=43, BREAD=44, RAW_FOOD=45,
            COOKED_FOOD=46, STICK=47, PICKAXE=48, AXE=49, SHOVEL=50,
            HOE=51, FISH=52, BUCKET=53, BOAT=54, BONE=55, STRING=56,
            FEATHER=57, EGG=58, SLIMEBALL=59, IRON_INGOT=60, GOLD_INGOT=61,
            LAPIS=62, BOOK=63, MAP=64, GLOW_ORB=65, ARMOR=66, POTION=67, SAPLING=68;

    private static final String[] ITEM_NAMES = {
            "Воздух","Трава","Земля","Камень","Бедрок","Бревно","Листва","Песок","Вода",
            "Угольная руда","Железная руда","Золотая руда","Кристалл","Снег","Лёд","Стекло",
            "Доски","Кирпич","Верстак","Печь","Сундук","Факел","Лестница","Дверь","Забор",
            "Плита","Лампа","Грядка","Семена","Росток","Пшеница","Цветок","Гриб","Кактус",
            "Тростник","Шерсть","Глина","Базальт","Лава","Обсидиан","Красный камень","Рычаг",
            "Нажимная плита","Яблоко","Хлеб","Сырое мясо","Приготовленная еда","Палка","Кирка",
            "Топор","Лопата","Мотыга","Рыба","Ведро","Лодка","Кость","Нить","Перо","Яйцо",
            "Слизь","Железный слиток","Золотой слиток","Лазурит","Книга","Карта","Светящийся кристалл",
            "Защитная одежда","Зелье","Саженец"
    };

    private static final int[] BASE_COLORS = new int[] {
            Color.TRANSPARENT, 0xff76ad45,0xff8a6040,0xff85888a,0xff30343b,
            0xff9a6739,0xff4b963b,0xffd9c17b,0xff397fae,0xff43464c,
            0xffa99d95,0xffd8b63e,0xff61d3db,0xffeef3f4,0xffa6d9e8,
            0xff9bd5df,0xffbd8953,0xffa45d4e,0xff9b7149,0xff777d83,
            0xff926744,0xffe6c45e,0xffa68c65,0xffa9784b,0xff94673d,
            0xffbd9d71,0xffe3d06d,0xff6d8d45,0xff9cbd56,0xff70bd48,
            0xffd2b94b,0xffe4a5c1,0xffb77990,0xff45a84e,0xff63b67a,
            0xffe7e2d4,0xffb9a17c,0xff55585e,0xffeb742d,0xff29293d,
            0xffa64f43,0xff8b754c,0xffb5a16d,0xffd65c2d,0xffc28a3c,
            0xffa45e40,0xffb9794b,0xffd6b17a,0xff777d89,0xff8f704d,
            0xffc9b58e,0xff7c9f49,0xff4b9fc0,0xff6c9eac,0xff9a7049,
            0xffddd0af,0xff9f8268,0xffede5cb,0xffe9d8b3,0xff86d85f,
            0xffd0d2d7,0xffdcad35,0xff5488ca,0xffc5b88c,0xff7da7c0,
            0xffc1c7d2,0xff8a9a9f,0xffb38bd1
    };

    private static final String[][] SPRITES = {
            {"....WWWW....","...WWWWWW...","..WWWWWWWW..",".WWWWWWWWWW.","WWWWKWWKWWWW",".WWWWWWWWWW.","..WWWWWWWW..","..W.WW.WW...","..D.WW.WD..."},
            {"....CCCC....","...CCCCCC...","..CCKKCCKK..",".CCCHHHHCCCC","CCCCCCCCCCCC",".CCCCCCCCCC.","..C.CC.CC...","..D.CC.CD..."},
            {"....PPPP....","...PPPPPP...","..PPPPPPPP..",".PPPKPPKPPPP","PPPPPPPPPPPP",".PPPPPPPPPP.","..P.PP.PP...","..D.PP.PD..."},
            {".....WW.....","....WWWW....","...WWKWWW...","...WWWWWW...","....WWWW....",".....WW.....","....W..W....","....O..O...."},
            {".....OOOO...","....OOOOOO..","...OOOKKOOO.","..OOOKKKOOOO","..OOOOOOOOO.",".OOCOOOOOOO..","..O..OO..O...","..D..OO..D..."},
            {"............","............",".GGGGGGGGG..","GGGGBGGBGGGG",".GGGGGGGGGG.","..GGGGGGGG..","............","............"},
            {"............","..GGGGGGGG..",".GGGGGGGGGG.","GGGBGGGBGGGG","GGGGGGGGGGGG","GGGGGGGGGGGG",".GGGGGGGGGG.","..GGGGGG...."},
            {"....BBBB....","...BBBBBB...","..BBVVVVBB..","..BBVVVVBB..",".BBBBBBBBBB.","..BBBBBBBB..","..BB....BB...","..BB....BB..."},
            {".....TT.....","....TTTT....","...TTTTTT...","..TTTTTTTT..","..TTTTTTTT..","...TTTTTT...","....T..T....","....T..T...."},
            {"....GGGG....","...GGGGGG...","..GGGGGGGG..",".GGGGGGGGGG.","GGGGGGGGGGGG","..GGGGGGGG..","...GGGGGG...","....GGGG...."},
            {"....DDDD....","...DDDDDD...","..DDDDDDDD..",".DDDDDDDDDD.","DDDDDDDDDDDD",".DDDDDDDDDD.","..DD..DD....","..DD..DD...."},
            {"....FFFF....","...FFFFFF...","..FFFFFFFF..",".FFFFFFFFFF.","FFFFFFFFFFFF",".FFFFFFFFFF.","..FF....FF...","..FF....FF..."}
    };

    private static final String[] FEATURES = {
            "Боковая камера и движение по миру",
            "Генерация мира с числовым seed",
            "Холмы и низины",
            "Пять климатических зон",
            "Лесная зона",
            "Пустынная зона",
            "Снежная зона",
            "Каменистая зона",
            "Слои грунта и каменной породы",
            "Неразрушаемый нижний слой",
            "Разветвлённые подземные полости",
            "Угольная руда",
            "Железная руда",
            "Золотая руда",
            "Редкие кристаллы",
            "Глиняные жилы",
            "Поверхностные водоёмы",
            "Падающая вода",
            "Подземная лава",
            "Превращение воды и лавы в обсидиан",
            "Смена дня и ночи",
            "Солнце и луна",
            "Звёзды ночью",
            "Параллаксные холмы",
            "Движущиеся облака",
            "Дождь",
            "Снег",
            "Пиксельный атлас блоков 16×16",
            "Текстуры блоков с оттенками и деталями",
            "Дерево из отдельных блоков ствола",
            "Срубание всего связанного дерева одним действием",
            "Крона дерева из листвы",
            "Саженец как предмет",
            "Посадка саженца",
            "Рост посаженного дерева",
            "Цветы и грибы",
            "Кактусы и тростник",
            "Семена и посадка",
            "Вспашка земли мотыгой",
            "Стадии роста пшеницы",
            "Сбор урожая",
            "Пиксельная анимация персонажа",
            "Анимация ходьбы",
            "Анимация прыжка",
            "Анимация добычи блока",
            "Анимация удара",
            "Виртуальный джойстик",
            "Управление несколькими пальцами",
            "Поворот персонажа по направлению движения",
            "Гравитация и столкновения",
            "Урон от падения",
            "Замедление движения в воде",
            "Плавание",
            "Запас воздуха под водой",
            "Подъём по лестнице",
            "Здоровье и получение урона",
            "Голод и сытость",
            "Постепенное восстановление здоровья",
            "Возрождение у точки старта",
            "Камера следует за игроком",
            "Добыча блоков",
            "Разная прочность блоков",
            "Кирка ускоряет добычу камня и руды",
            "Топор ускоряет добычу дерева",
            "Лопата ускоряет добычу грунта",
            "Выпадение ресурсов из блоков",
            "Подбор выпавших предметов",
            "Установка блоков",
            "Девять слотов быстрого доступа",
            "Инвентарь с сеткой предметов",
            "Стеки предметов",
            "Творческий режим",
            "Режим выживания",
            "Рецепты создания предметов",
            "Верстак",
            "Создание досок и палок",
            "Создание кирки, топора и лопаты",
            "Создание и использование декоративных предметов",
            "Печь и топливо",
            "Переплавка железа и золота",
            "Приготовление еды",
            "Еда восстанавливает сытость",
            "Сундук для хранения",
            "Перемещение предметов в сундук",
            "Открывающиеся двери",
            "Рычаг включает лампу",
            "Факелы и светящиеся лампы",
            "Овцы с анимацией ходьбы",
            "Коровы с анимацией ходьбы",
            "Свиньи с анимацией ходьбы",
            "Куры с анимацией",
            "Лисы",
            "Змеи со змеевидным движением",
            "Слизни с прыжковой анимацией",
            "Летучие существа с движением крыльев",
            "Каменный страж",
            "Лесной странник-торговец",
            "Ледяной дух",
            "Пещерный жук",
            "Блуждание пассивных животных",
            "Кормление животных",
            "Обмен предметов с лесным странником",
            "Появление враждебных существ ночью",
            "Преследование игрока",
            "Перезарядка атак существ",
            "Отбрасывание существ ударом",
            "Разная прочность существ",
            "Разные трофеи с существ",
            "Получение опыта",
            "Локальное сохранение мира",
            "Автосохранение",
            "Пауза и продолжение игры",
            "Создание нового мира",
            "84 существа вырезаны из присланного листа спрайтов",
            "Пиксельное движение, покачивание и разворот 84 существ",
            "Пассивные, торговые и враждебные группы мобов",
            "Появление животных днём",
            "Появление враждебных мобов ночью",
            "Разный набор мобов по биомам",
            "Летающее поведение пчёл, летучих мышей, фантомов и духов",
            "Плавающее поведение водных существ",
            "Прыжки слизней, магмовых кубов и хоглинов",
            "Разные типы здоровья существ",
            "Отдельные таблицы добычи для 40 видов существ",
            "Торговля с жителями и странствующими торговцами",
            "Разведение животных кормлением",
            "Пиксельный спрайт игрока с увеличенным размером пикселя",
            "Усиленная пикселизация всех 68 текстурных ячеек",
            "Скриншотные текстуры граней земли, бедрока, обсидиана, магмы, кирпича и лазурита"
    };

    private static final class Recipe {
        final String title;
        final int[] input;
        final int[] amount;
        final int output;
        final int outputAmount;
        Recipe(String title, int[] input, int[] amount, int output, int outputAmount) {
            this.title=title; this.input=input; this.amount=amount; this.output=output; this.outputAmount=outputAmount;
        }
    }

    private static final Recipe[] RECIPES = {
            new Recipe("4 доски",new int[]{LOG},new int[]{1},PLANKS,4),
            new Recipe("4 палки",new int[]{PLANKS},new int[]{2},STICK,4),
            new Recipe("Верстак",new int[]{PLANKS},new int[]{4},TABLE,1),
            new Recipe("Печь",new int[]{COBBLESTONE()},new int[]{8},FURNACE,1),
            new Recipe("Кирка",new int[]{PLANKS,STICK},new int[]{3,2},PICKAXE,1),
            new Recipe("Топор",new int[]{PLANKS,STICK},new int[]{3,2},AXE,1),
            new Recipe("Лопата",new int[]{PLANKS,STICK},new int[]{1,2},SHOVEL,1),
            new Recipe("Мотыга",new int[]{PLANKS,STICK},new int[]{2,2},HOE,1),
            new Recipe("Факелы ×4",new int[]{COAL,STICK},new int[]{1,1},TORCH,4),
            new Recipe("Дверь",new int[]{PLANKS},new int[]{6},DOOR,1),
            new Recipe("Сундук",new int[]{PLANKS},new int[]{8},CHEST,1),
            new Recipe("Забор ×3",new int[]{PLANKS,STICK},new int[]{4,2},FENCE,3),
            new Recipe("Хлеб",new int[]{WHEAT},new int[]{3},BREAD,1),
            new Recipe("Стекло",new int[]{SAND,COAL},new int[]{1,1},GLASS,1),
            new Recipe("Лампа",new int[]{GLASS,REDSTONE},new int[]{1,1},LAMP,1),
            new Recipe("Лодка",new int[]{PLANKS},new int[]{5},BOAT(),1)
    };

    private static int COBBLESTONE(){ return STONE; }
    private static int BOAT(){ return 54; }

    private final Paint p = new Paint();
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap tileAtlas, mobAtlas, playerAtlas;
    private final Rect spriteSource = new Rect();
    private final byte[] blocks = new byte[WORLD_W * WORLD_H];
    private final byte[] cropGrowth = new byte[WORLD_W * WORLD_H];
    private final int[] inventory = new int[80];
    private final int[] hotbar = {DIRT, LOG, STONE, PLANKS, TORCH, SEEDS, APPLE, PICKAXE, AXE};
    private final ArrayList<Mob> mobs = new ArrayList<>();
    private final ArrayList<Drop> drops = new ArrayList<>();
    private final SharedPreferences preferences;

    private float screenW, screenH, tile, cameraX, cameraY;
    private float playerX=12f, playerY=25f, playerVX, playerVY, facing=1f;
    private float health=20f, hunger=20f, air=10f, experience=0;
    private float dayTime=.28f, gameTime, saveTimer, spawnTimer, cropTimer, treeTimer, fluidTimer, weatherTimer;
    private float invulnerable, mineTimer, attackTimer, animationTime, fallSpeed, playerActionTimer;
    private int playerActionFrame;
    private int selectedSlot, playerMode=0, currentBiome, worldSeed;
    private boolean grounded, paused, creative, rain, snow, gameOver, released;
    private int panel=0, featurePage=0, inventoryPage=0, craftPage=0;
    private String toast="Добро пожаловать в Minecraft 2D Verity";
    private long toastAt=SystemClock.uptimeMillis();
    private int joystickPointer=-1, breakPointer=-1;
    private float joyX, joyY, joyBaseX, joyBaseY;
    private boolean jumpRequested, breakHeld;
    private int inventorySelectedItem=DIRT;
    private int chestItemCount=0, chestItem=0;
    private long lastFrame=SystemClock.uptimeMillis();

    private static final class Mob {
        int type;
        float x,y,vx,vy,dir,hp,age,cooldown;
        boolean grounded;
        Mob(int type,float x,float y,float dir) {
            this.type=type;this.x=x;this.y=y;this.dir=dir;
            this.hp=(type==31||type==38)?14f:(type==13||type==16||type==39)?7f:
                    (type==12||type==28||type==36||type==37)?5f:3.5f;
        }
    }
    private static final class Drop {
        int item,count;
        float x,y,vx,vy,life;
        Drop(int item,int count,float x,float y) {this.item=item;this.count=count;this.x=x;this.y=y;this.life=28;}
    }

    public GameView(Context context) {
        super(context);
        preferences=context.getSharedPreferences("minecraft2dnext",Context.MODE_PRIVATE);
        p.setAntiAlias(false);p.setFilterBitmap(false);
        textPaint.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.LEFT);
        setLayerType(View.LAYER_TYPE_HARDWARE,null);
        loadArt();
        if(!loadWorld()) {
            worldSeed=(int)System.currentTimeMillis();
            generateWorld();
            inventory[DIRT]=20;inventory[LOG]=5;inventory[APPLE]=3;inventory[SEEDS]=4;
            inventory[STICK]=2;inventory[TORCH]=4;
            addMob(0,playerX+5);addMob(1,playerX+8);addMob(2,playerX+11);addMob(3,playerX+14);addMob(4,playerX+17);addMob(5,playerX+20);addMob(9,playerX+25);
            addMob(46,playerX+28);addMob(49,playerX+31);addMob(53,playerX+34);
            addMob(64,playerX+37);addMob(73,playerX+40);
        }
        setFocusable(true);
    }

    private void loadArt() {
        try (InputStream tileStream=getContext().getAssets().open("tiles.webp");
             InputStream mobStream=getContext().getAssets().open("mobs.webp");
             InputStream playerStream=getContext().getAssets().open("player.png")) {
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inScaled=false;
            tileAtlas=BitmapFactory.decodeStream(tileStream,null,options);
            mobAtlas=BitmapFactory.decodeStream(mobStream,null,options);
            playerAtlas=BitmapFactory.decodeStream(playerStream,null,options);
            if(playerAtlas!=null)playerAtlas=pixelatePlayerAtlas(playerAtlas);
            if(tileAtlas==null||mobAtlas==null||playerAtlas==null)showToast("Не удалось загрузить пиксельные спрайты");
        } catch(IOException ex) {
            showToast("Ошибка загрузки игровых текстур");
        }
    }

    /** Downsample then upscale with nearest-neighbour filtering so Steve uses the same coarse pixel grid. */
    private Bitmap pixelatePlayerAtlas(Bitmap source) {
        int width=source.getWidth(),height=source.getHeight();
        Bitmap small=Bitmap.createScaledBitmap(source,Math.max(1,width/2),Math.max(1,height/2),false);
        Bitmap enlarged=Bitmap.createScaledBitmap(small,width,height,false);
        if(small!=source)small.recycle();
        source.recycle();
        return enlarged;
    }

    private void drawAtlasTile(Canvas c,int id,float x,float y,float size) {
        if(tileAtlas==null||id<=0||id>68) {
            p.setColor(0xff777777);c.drawRect(x,y,x+size,y+size,p);return;
        }
        int cell=id-1;
        spriteSource.set((cell%8)*16,(cell/8)*16,(cell%8+1)*16,(cell/8+1)*16);
        p.setAlpha(255);
        c.drawBitmap(tileAtlas,spriteSource,new RectF(x,y,x+size,y+size),p);
    }

    private int idx(int x,int y){return x*WORLD_H+y;}
    private boolean inWorld(int x,int y){return x>=0&&x<WORLD_W&&y>=0&&y<WORLD_H;}
    private int blockAt(int x,int y){
        if(y<0)return AIR;
        if(x<0||x>=WORLD_W||y>=WORLD_H)return BEDROCK;
        return blocks[idx(x,y)]&255;
    }
    private void putBlock(int x,int y,int id){
        if(inWorld(x,y))blocks[idx(x,y)]=(byte)id;
    }
    private int groundHeight(int x){
        double v=29+Math.sin(x*.044)*2.5+Math.sin(x*.013)*4.0+Math.sin(x*.16)*.8;
        int b=biomeAt(x);
        if(b==2)v+=2.5;
        if(b==3)v-=1.5;
        return Math.max(12,Math.min(39,(int)v));
    }
    private int biomeAt(int x){return Math.floorMod(x/92,5);}
    private float hash(int x,int y){
        int n=x*374761393+y*668265263+worldSeed;
        n=(n^(n>>>13))*1274126177;
        n^=n>>>16;
        return (n&0x7fffffff)/(float)Integer.MAX_VALUE;
    }

    private void generateWorld() {
        Arrays.fill(blocks,(byte)AIR);Arrays.fill(cropGrowth,(byte)0);
        mobs.clear();drops.clear();
        for(int x=0;x<WORLD_W;x++) {
            int b=biomeAt(x),surface=groundHeight(x);
            for(int y=surface;y<WORLD_H;y++) {
                int id;
                if(y==surface) id=b==2?SAND:(b==3?SNOW:GRASS);
                else if(y<surface+5) id=b==2?SAND:DIRT;
                else id=b==4?BASALT:STONE;
                if(y==WORLD_H-1)id=BEDROCK;
                if(y>surface+5 && y<WORLD_H-3 && caveNoise(x,y))id=AIR;
                if(y>surface+4 && y<WORLD_H-2) {
                    float r=hash(x*3+17,y*7+9);
                    if(r<.012f)id=COAL;
                    else if(r<.020f && y>surface+9)id=IRON;
                    else if(r<.023f && y>surface+16)id=GOLD;
                    else if(r<.0245f && y>surface+22)id=CRYSTAL;
                    else if(r>.997f)id=CLAY;
                    if(y>surface+24&&caveNoise(x,y)&&hash(x+101,y+71)<.20f)id=LAVA;
                }
                if(y==WORLD_H-1)id=BEDROCK;
                putBlock(x,y,id);
            }
            if(surface>23 && hash(x,901)>.94f) {
                for(int y=22;y<surface;y++)if(blockAt(x,y)==AIR)putBlock(x,y,WATER);
            }
        }
        for(int x=4;x<WORLD_W-4;x++) {
            int b=biomeAt(x),s=groundHeight(x);
            if((b==0||b==1||b==4)&&hash(x,11)>.86f && blockAt(x,s-1)==AIR)makeTree(x,s-1);
            if(b==2 && hash(x,15)>.86f && blockAt(x,s-1)==AIR) {
                putBlock(x,s-1,CACTUS);if(hash(x,17)>.5f)putBlock(x,s-2,CACTUS);
            }
            if(hash(x,19)>.95f&&blockAt(x,s-1)==AIR)putBlock(x,s-1,FLOWER);
            if(hash(x,23)>.975f&&blockAt(x,s-1)==AIR)putBlock(x,s-1,MUSHROOM);
            if(hash(x,29)>.986f&&blockAt(x,s-1)==AIR)putBlock(x,s-1,SAPLING);
            if(hash(x,31)>.992f&&blockAt(x,s-1)==AIR)putBlock(x,s-1,REED);
        }
        playerX=12;playerY=groundHeight(12);playerVX=playerVY=0;
        health=hunger=20;air=10;dayTime=.28f;experience=0;creative=false;playerMode=0;
    }

    private boolean caveNoise(int x,int y) {
        float a=hash(x/3,y/2),b=hash(x/7+37,y/4+91);
        return (a>.81f&&b>.31f)||(hash(x/2+100,y/3+200)>.94f);
    }

    private void makeTree(int x,int y) {
        int height=4+(int)(hash(x,81)*3);
        for(int i=0;i<height;i++)putBlock(x,y-i,LOG);
        int crown=y-height+1;
        for(int dx=-2;dx<=2;dx++)for(int dy=-2;dy<=2;dy++) {
            if(Math.abs(dx)+Math.abs(dy)<5 && blockAt(x+dx,crown+dy)==AIR)
                putBlock(x+dx,crown+dy,LEAVES);
        }
        if(blockAt(x,crown-3)==AIR)putBlock(x,crown-3,LEAVES);
    }

    private void addMob(int type,float x) {
        if(mobs.size()>=48)return;
        type=Math.max(0,Math.min(MOB_COUNT-1,type));
        x=Math.max(2,Math.min(WORLD_W-3,x));
        float y=groundHeight((int)x);
        if(isFlyingMob(type))y-=2.0f;
        else if(isAquaticMob(type))y-=1.0f;
        mobs.add(new Mob(type,x,y,hash((int)x,type)>.5f?1:-1));
    }

    private boolean isMerchantMob(int type) {
        return type==9||type==26||type==46||type==47;
    }

    private boolean isHostileMob(int type) {
        switch(type) {
            case 10: case 11: case 12: case 13: case 14: case 15: case 16:
            case 17: case 18: case 27: case 28: case 29: case 30: case 31:
            case 32: case 34: case 36: case 37: case 38: case 39:
            case 40: case 42: case 48: case 50: case 51: case 58: case 71: case 78: case 81:
                return true;
            default:return false;
        }
    }

    private boolean isFlyingMob(int type) {
        return type==15||type==16||type==19||type==20||type==29||type==39||
                type==64||type==65||type==69;
    }

    private boolean isAquaticMob(int type) {
        return type==17||type==18||type==21||type==22||type==23||type==31||
                type==32||type==33||type==34||type==38||type==73||type==74||type==75;
    }

    private boolean canBreedMob(int type) {
        if(type>=40)return !isHostileMob(type)&&!isMerchantMob(type);
        return type==0||type==1||type==2||type==3||type==4||type==7||
                type==8||type==19||type==21||type==22||type==23||type==35;
    }

    private int mobDrop(int type) {
        if(type>=40) {
            switch(type%7) {
                case 0:return RAW_FOOD;
                case 1:return BONE;
                case 2:return STRING;
                case 3:return FEATHER;
                case 4:return FISH;
                case 5:return SLIMEBALL;
                default:return GLOW_ORB;
            }
        }
        switch(type) {
            case 0: case 8: case 20: return FEATHER;
            case 1: case 2: case 4: case 5: case 7: case 30: return RAW_FOOD;
            case 3: return WOOL;
            case 6: case 10: case 11: case 28: case 32: return BONE;
            case 9: case 26: case 36: return BOOK;
            case 12: return REDSTONE;
            case 13: return GLOW_ORB;
            case 14: case 37: return GOLD_INGOT;
            case 15: return TORCH;
            case 16: case 29: case 39: return FEATHER;
            case 17: return BASALT;
            case 18: return SLIMEBALL;
            case 19: return APPLE;
            case 21: case 22: case 33: case 34: return FISH;
            case 23: case 35: return STRING;
            case 24: return IRON_INGOT;
            case 25: return SNOW;
            case 27: return POTION;
            case 31: case 38: return CRYSTAL;
            default: return RAW_FOOD;
        }
    }

    private int chooseDayMob(int x) {
        int biome=biomeAt(x);
        int roll=(int)(hash(x+(int)(gameTime*7),53)*100);
        if(biome==2) {
            int[] water={21,22,23,31,32,33,34,38,73,74,75};
            return water[roll%water.length];
        }
        if(biome==3&&roll<12)return 25;
        if(roll<4)return 9;
        if(roll<7)return 26;
        if(roll<10)return 46;
        if(roll<13)return 47;
        int start=Math.floorMod(roll*17+x*3+biome*11,MOB_COUNT);
        for(int k=0;k<MOB_COUNT;k++) {
            int candidate=(start+k)%MOB_COUNT;
            if(!isHostileMob(candidate))return candidate;
        }
        return 0;
    }

    private int chooseNightMob(int x) {
        int biome=biomeAt(x);
        int roll=(int)(hash(x+(int)(gameTime*11),71)*100);
        if(biome==2&&roll<35) {
            int[] waterHostiles={17,18,31,32,34,38};
            return waterHostiles[roll%waterHostiles.length];
        }
        if(biome==3&&roll<35) {
            int[] coldHostiles={11,13,27,39,71,78};
            return coldHostiles[roll%coldHostiles.length];
        }
        int[] night={10,11,12,13,14,15,16,17,18,27,28,29,30,31,32,34,36,37,38,39,
                40,42,48,50,51,58,71,78,81};
        return night[roll%night.length];
    }

    private Bitmap makeTexture(int id) {
        int base=id<BASE_COLORS.length?BASE_COLORS[id]:0xff777777;
        int[] pix=new int[256];
        Random random=new Random(worldSeedForTexture(id));
        for(int y=0;y<16;y++)for(int x=0;x<16;x++) {
            int color=base;
            int shade=random.nextInt(31)-15;
            if(id==GRASS && y<4)color=shadeColor(0xff78b848,shade);
            else if(id==DIRT)color=shadeColor(0xff8f6544,shade);
            else if(id==STONE||id==BASALT)color=shadeColor(base,shade);
            else if(id==LEAVES) {
                if(random.nextFloat()<.24f)color=0xff2e7736;
                else if(random.nextFloat()<.2f)color=0xff77b94c;
                else color=shadeColor(base,shade);
            } else if(id==LOG) {
                color=shadeColor((x%5==0||x%5==1)?0xff6f472d:0xffa77543,shade/2);
            } else if(id==SAND)color=shadeColor(0xffd9c27f,shade/2);
            else if(id==WATER)color=0xff438dc0;
            else if(id==COAL||id==IRON||id==GOLD||id==CRYSTAL) {
                if((x*7+y*11+id)%17<4)color=id==COAL?0xff26282d:(id==IRON?0xffd0b1a0:(id==GOLD?0xffffd044:0xff9bf4ed));
                else color=shadeColor(id==COAL?0xff858789:0xff898d8e,shade);
            } else if(id==BRICK||id==PLANKS) {
                if(id==BRICK&&(y%5==0 || (y%5==2&&x%8<2)))color=0xff704a43;
                if(id==PLANKS&&(x%5==0))color=0xff8d613d;
            } else if(id==GLASS) {
                color=(x<3||y<3)?0x88e9fbff:0x559bd9ed;
            } else if(id==SNOW) {
                color=shadeColor(0xfff0f3f4,shade/3);
            } else if(id==ICE) {
                color=(x+y)%5==0?0xffd7f4ff:0xff9ed5e9;
            } else if(id==OBSIDIAN) {
                color=(x*3+y*5)%9==0?0xff5d3d7a:0xff211d32;
            } else if(id==LAVA) {
                color=(x+y+random.nextInt(4))%5==0?0xffffd044:0xffe65c20;
            } else if(id==FARMLAND) {
                color=y<3?0xff72502e:shadeColor(0xff5b422f,shade/3);
            } else if(id==TORCH) {
                color=(x>6&&x<10&&y<5)?0xffffdc65:0xff8a633e;
            } else if(id==FURNACE) {
                color=(x>4&&x<12&&y>7&&y<13)?0xff292c31:shadeColor(0xff777c82,shade);
            } else if(id==TABLE) {
                color=(y<5&&x>3&&x<13)?0xffc18b54:shadeColor(0xff986a42,shade);
            } else if(id==CHEST) {
                color=(y==5||x==7)?0xff523a2a:shadeColor(0xffa8753f,shade);
            } else if(id==FLOWER) {
                color=(y<8&&x>4&&x<12)?0xffeaa8ca:0xff4c9a42;
            } else if(id==MUSHROOM) {
                color=y<7?0xffc67d9a:0xffeee0c7;
            } else if(id==CACTUS) {
                color=x%5==0?0xff267f3e:0xff48a653;
            } else if(id==REDSTONE) {
                color=(x+y)%4==0?0xffe85b50:0xff6f4a44;
            } else if(id==WHEAT) {
                color=y<8?0xffe2c34e:0xff5d9c45;
            } else if(id==SAPLING) {
                color=(y<12 && (x==7||x==8||x==5||x==10))?0xff59a94c:(y>=12?0xff80552f:0x00000000);
            } else {
                color=shadeColor(base,shade);
            }
            pix[y*16+x]=color;
        }
        if(id==GRASS)for(int y=0;y<3;y++)for(int x=0;x<16;x++)pix[y*16+x]=shadeColor(0xff75b746,(x+y)%3);
        return Bitmap.createBitmap(pix,16,16,Bitmap.Config.ARGB_8888);
    }

    private int worldSeedForTexture(int id){return (id*10007)+0x2345;}
    private int shadeColor(int color,int amount) {
        int r=Math.max(0,Math.min(255,Color.red(color)+amount));
        int g=Math.max(0,Math.min(255,Color.green(color)+amount));
        int b=Math.max(0,Math.min(255,Color.blue(color)+amount));
        return Color.argb(Color.alpha(color),r,g,b);
    }

    private void showToast(String message) {
        toast=message;toastAt=SystemClock.uptimeMillis();
    }

    private boolean isSolid(int id) {
        return id!=AIR&&id!=WATER&&id!=LAVA&&id!=FLOWER&&id!=MUSHROOM&&id!=CROP&&id!=WHEAT&&id!=REED&&id!=TORCH&&id!=SAPLING&&id!=LADDER;
    }

    private boolean canOccupy(float x,float feetY) {
        int left=(int)Math.floor(x-.28f),right=(int)Math.floor(x+.28f);
        int bottom=(int)Math.floor(feetY-.02f),top=(int)Math.floor(feetY-1.68f);
        return !isSolid(blockAt(left,bottom))&&!isSolid(blockAt(right,bottom))
                &&!isSolid(blockAt(left,top))&&!isSolid(blockAt(right,top))
                &&!isSolid(blockAt((int)Math.floor(x), (int)Math.floor(feetY-.82f)));
    }

    private boolean inWater() {
        int id=blockAt((int)playerX,(int)(playerY-.7f));
        return id==WATER;
    }

    private void updateGame(float dt) {
        if(panel!=0||paused||gameOver)return;
        gameTime+=dt;dayTime=(dayTime+dt*.0033f)%1f;animationTime+=dt;
        invulnerable=Math.max(0,invulnerable-dt);playerActionTimer=Math.max(0,playerActionTimer-dt);
        mineTimer=Math.max(0,mineTimer-dt);attackTimer=Math.max(0,attackTimer-dt);
        float speed=5.1f;
        boolean inWater=inWater();
        playerVX=joyX*speed;
        if(Math.abs(playerVX)>.12f)facing=playerVX>0?1:-1;
        if(jumpRequested) {
            if(grounded)playerVY=-8.0f;
            else if(inWater)playerVY=-4.5f;
            else if(blockAt((int)playerX,(int)(playerY-1.2f))==LADDER)playerVY=-4.6f;
            jumpRequested=false;
        }
        float gravity=inWater?5.0f:20.0f;
        boolean onLadder=blockAt((int)playerX,(int)(playerY-1.3f))==LADDER
                || blockAt((int)playerX,(int)(playerY-.35f))==LADDER;
        if(onLadder){gravity=0f;playerVY=joyY*4.2f;}
        else playerVY=Math.min(inWater?3.5f:13f,playerVY+gravity*dt);
        float nextX=playerX+playerVX*dt;
        if(canOccupy(nextX,playerY))playerX=Math.max(1.0f,Math.min(WORLD_W-2.0f,nextX));
        float nextY=playerY+playerVY*dt;
        if(!canOccupy(playerX,nextY)) {
            if(playerVY>0) {
                if(playerVY>10.5f)damage(1);
                playerY=(float)Math.floor(nextY-.02f)+1.0f;
                playerY-=1.0f; // align feet with the top edge of the solid tile
                grounded=true;
            } else {
                playerY=(float)Math.ceil(nextY-1.68f)+1.68f;
            }
            playerVY=0;
        } else {
            playerY=nextY;grounded=false;
        }
        if(inWater) {
            air=Math.max(0,air-dt);
            if(air<=0)damage(.12f);
        } else air=Math.min(10,air+dt*2);
        if(blockAt((int)playerX,(int)(playerY-.45f))==CACTUS)damage(.25f);
        if(blockAt((int)playerX,(int)(playerY-.45f))==LAVA)damage(.65f);
        if(playerY>WORLD_H-2) {
            playerX=12;playerY=groundHeight(12);damage(20);
        }
        if(!creative) {
            hunger=Math.max(0,hunger-dt*.009f);
            if(hunger>17&&health<20)health=Math.min(20,health+dt*.11f);
            if(hunger<=0&&((int)(gameTime*2)%4==0))damage(.08f);
        }
        if(breakHeld&&mineTimer<=0)mineBlock();
        updateMobs(dt);
        updateDrops(dt);
        cropTimer+=dt;treeTimer+=dt;fluidTimer+=dt;spawnTimer+=dt;
        if(cropTimer>8){cropTimer=0;growCrops();}
        weatherTimer+=dt;
        if(weatherTimer>48f){weatherTimer=0;float r=hash((int)gameTime,91);rain=r>.42f;snow=rain&&biomeAt((int)playerX)==3;}
        if(treeTimer>16){treeTimer=0;growSaplings();}
        if(fluidTimer>1.8f){fluidTimer=0;flowFluids();}
        boolean night=dayTime>.72f||dayTime<.18f;
        if(spawnTimer>(night?8.0f:13.0f)&&mobs.size()<28) {
            spawnTimer=0;
            int x=(int)playerX+(hash((int)(gameTime*3),4)>.5f?12:-12);
            if(x>2&&x<WORLD_W-2)addMob(night?chooseNightMob(x):chooseDayMob(x),x);
        }
        if(SystemClock.uptimeMillis()-saveTimer>20000){saveNow();saveTimer=SystemClock.uptimeMillis();}
        if(playerX<1)playerX=1;
    }

    private void damage(float amount) {
        if(creative||invulnerable>0||amount<=0)return;
        health=Math.max(0,health-amount);invulnerable=.9f;
        if(health<=0) {
            health=20;hunger=Math.max(5,hunger-4);playerX=12;playerY=groundHeight(12);
            playerVX=playerVY=0;showToast("Ты вернулся к месту появления");
        }
    }

    private void updateMobs(float dt) {
        for(int i=mobs.size()-1;i>=0;i--) {
            Mob m=mobs.get(i);
            m.age+=dt;
            m.cooldown=Math.max(0,m.cooldown-dt);
            boolean hostile=isHostileMob(m.type);
            if(hostile) {
                float dx=playerX-m.x;
                if(Math.abs(dx)<10)m.dir=dx>0?1:-1;
                float speed=m.type==12?.72f:(m.type==13?1.65f:(m.type==39?1.35f:(m.type==16?.8f:1.0f)));
                m.vx=m.dir*speed;
                if(Math.abs(dx)<.9f&&Math.abs(playerY-m.y)<2.0f&&m.cooldown<=0&&!creative) {
                    damage(m.type==31||m.type==38?1.5f:1f);
                    m.cooldown=m.type==12?1.8f:1.25f;
                }
            } else {
                if(hash((int)(m.age*2),(int)(m.x*3))>.982f)m.dir*=-1;
                m.vx=m.dir*(isMerchantMob(m.type)?.35f:.55f);
            }

            // Slimes and magma cubes use a short hop instead of a flat walk.
            if((m.type==17||m.type==18||m.type==30)&&m.grounded&&hash((int)(m.age*4),(int)m.x)>.965f)
                m.vy=-3.6f;

            float nx=m.x+m.vx*dt;
            if(isFlyingMob(m.type)||isAquaticMob(m.type)) {
                m.x=Math.max(1,Math.min(WORLD_W-2,nx));
                float lift=isAquaticMob(m.type)?1.05f:2.1f;
                m.y=groundHeight((int)m.x)-lift+(float)Math.sin(m.age*(m.type==20?4.8f:3.1f))*.55f;
                m.vy=0;m.grounded=false;
            } else {
                if(!isSolid(blockAt((int)(nx+m.dir*.4f),(int)(m.y-.12f)))&&
                        !isSolid(blockAt((int)(nx+m.dir*.4f),(int)(m.y-1.0f))))m.x=nx;
                else m.dir*=-1;
                m.vy=Math.min(12,m.vy+17*dt);
                float ny=m.y+m.vy*dt;
                if(isSolid(blockAt((int)m.x,(int)ny))) {
                    m.y=(float)Math.floor(ny);m.vy=0;m.grounded=true;
                } else {m.y=ny;m.grounded=false;}
            }

            if(m.y>WORLD_H-2)m.hp=0;
            if(m.hp<=0) {
                drops.add(new Drop(mobDrop(m.type),1,m.x,m.y-1));
                experience+=1;
                mobs.remove(i);
            }
        }
    }

    private void updateDrops(float dt) {
        for(int i=drops.size()-1;i>=0;i--) {
            Drop d=drops.get(i);d.life-=dt;d.vy=Math.min(8,d.vy+12*dt);
            d.x+=d.vx*dt;
            float nextY=d.y+d.vy*dt;
            if(isSolid(blockAt((int)d.x,(int)nextY))){d.y=(float)Math.floor(nextY);d.vy=0;}else d.y=nextY;
            if(Math.abs(d.x-playerX)<.75f&&Math.abs(d.y-playerY)<1.6f) {
                addItem(d.item,d.count);drops.remove(i);
            } else if(d.life<=0)drops.remove(i);
        }
    }

    private void growCrops() {
        int from=Math.max(0,(int)playerX-25),to=Math.min(WORLD_W,(int)playerX+32);
        for(int x=from;x<to;x++)for(int y=2;y<WORLD_H-2;y++) {
            int i=idx(x,y);
            if(blocks[i]==CROP) {
                cropGrowth[i]++;
                if(cropGrowth[i]>=3){blocks[i]=(byte)WHEAT;cropGrowth[i]=0;}
            }
        }
    }

    private void growSaplings() {
        for(int x=Math.max(2,(int)playerX-30);x<Math.min(WORLD_W-2,(int)playerX+34);x++) {
            for(int y=3;y<WORLD_H-5;y++)if(blockAt(x,y)==SAPLING&&blockAt(x,y-1)==AIR&&hash(x,y+(int)gameTime)>.38f) {
                putBlock(x,y,AIR);makeTree(x,y);
            }
        }
    }

    private void flowFluids() {
        int left=Math.max(1,(int)playerX-18),right=Math.min(WORLD_W-1,(int)playerX+20);
        for(int x=left;x<right;x++)for(int y=WORLD_H-3;y>2;y--) {
            int id=blockAt(x,y);
            if(id==WATER&&blockAt(x,y+1)==AIR)putBlock(x,y+1,WATER);
            if(id==LAVA&&blockAt(x,y+1)==AIR&&hash(x,y+(int)gameTime)>.8f)putBlock(x,y+1,LAVA);
            if(id==WATER&&blockAt(x+1,y)==LAVA){putBlock(x+1,y,OBSIDIAN);putBlock(x,y,AIR);}
            if(id==LAVA&&blockAt(x-1,y)==WATER){putBlock(x,y,OBSIDIAN);putBlock(x-1,y,AIR);}
        }
    }

    private void addItem(int item,int count) {
        if(item>0&&item<inventory.length)inventory[item]=Math.min(999,inventory[item]+count);
    }
    private boolean spendItem(int item,int count) {
        if(creative)return true;
        if(item<=0||inventory[item]<count)return false;
        inventory[item]-=count;return true;
    }
    private int selectedItem(){return hotbar[Math.max(0,Math.min(8,selectedSlot))];}

    private int targetX(){return Math.max(1,Math.min(WORLD_W-2,(int)Math.floor(playerX+facing*.9f)));}
    private int targetY(){
        int x=targetX();
        int upper=(int)Math.floor(playerY-1.0f);
        int feet=(int)Math.floor(playerY);
        if(blockAt(x,upper)!=AIR)return Math.max(1,Math.min(WORLD_H-2,upper));
        if(blockAt(x,feet)!=AIR)return Math.max(1,Math.min(WORLD_H-2,feet));
        return Math.max(1,Math.min(WORLD_H-2,upper));
    }

    /** Removes the connected trunk and canopy as one tree-harvesting action. */
    private void fellTree(int startX,int startY) {
        final int maxCells=512;
        int[] queue=new int[maxCells];
        boolean[] visited=new boolean[blocks.length];
        int head=0,tail=0;
        int start=idx(startX,startY);
        queue[tail++]=start;
        visited[start]=true;

        while(head<tail) {
            int cell=queue[head++];
            int x=cell/WORLD_H,y=cell%WORLD_H;
            for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++) {
                if(dx==0&&dy==0)continue;
                int nx=x+dx,ny=y+dy;
                if(!inWorld(nx,ny))continue;
                int next=idx(nx,ny);
                if(visited[next])continue;
                int block=blockAt(nx,ny);
                if(block!=LOG&&block!=LEAVES)continue;
                if(tail<queue.length) {
                    visited[next]=true;
                    queue[tail++]=next;
                }
            }
        }

        int logs=0;
        for(int i=0;i<tail;i++) {
            int cell=queue[i],x=cell/WORLD_H,y=cell%WORLD_H;
            int block=blockAt(x,y);
            putBlock(x,y,AIR);
            if(block==LOG) {
                logs++;
                drops.add(new Drop(LOG,1,x+.5f,y+.5f));
            } else {
                float chance=hash(x,y);
                if(chance<.075f)drops.add(new Drop(SAPLING,1,x+.5f,y+.5f));
                else if(chance<.095f)drops.add(new Drop(APPLE,1,x+.5f,y+.5f));
            }
        }
        showToast("Дерево срублено целиком · брёвен: "+logs);
    }

    private void mineBlock() {
        if(mineTimer>0)return;
        int x=targetX(),y=targetY(),id=blockAt(x,y);
        if(id==AIR||id==BEDROCK||id==WATER||id==LAVA)return;
        float hardness=(id==STONE||id==COAL||id==IRON||id==GOLD||id==CRYSTAL||id==OBSIDIAN)?1.2f:.4f;
        int tool=selectedItem();
        if(tool==PICKAXE&&(id==STONE||id==COAL||id==IRON||id==GOLD||id==CRYSTAL))hardness*=.35f;
        if(tool==AXE&&(id==LOG||id==PLANKS||id==CHEST))hardness*=.35f;
        if(tool==SHOVEL&&(id==DIRT||id==SAND||id==SNOW||id==CLAY))hardness*=.35f;
        mineTimer=Math.max(.12f,hardness);playerActionFrame=4;playerActionTimer=.28f;
        if(id==LOG) {
            fellTree(x,y);
            return;
        }
        putBlock(x,y,AIR);
        int drop=id;
        if(id==GRASS)drop=DIRT;
        if(id==STONE)drop=STONE;
        if(id==LEAVES)drop=hash(x,y)>.72f?SAPLING:AIR;
        if(id==CROP)drop=SEEDS;
        if(id==WHEAT){drop=WHEAT;addItem(SEEDS,1);}
        if(id==COAL)drop=COAL;
        if(drop>0)drops.add(new Drop(drop,1,x+.5f,y+.5f));
        showToast(ITEM_NAMES[Math.min(id,ITEM_NAMES.length-1)]);
    }

    private void placeBlock() {
        int id=selectedItem();
        if(id<=0)return;
        if(id==APPLE||id==BREAD||id==COOKED_FOOD||id==RAW_FOOD||id==FISH){eat(id);return;}
        if(id==GLOW_ORB||id==ARMOR||id==PICKAXE||id==AXE||id==SHOVEL||id==HOE||id==STICK||id==IRON_INGOT||id==GOLD_INGOT||id==BOOK||id==MAP||id==POTION||id==FEATHER||id==EGG||id==SLIMEBALL||id==BONE||id==STRING||id==LAPIS) {
            showToast("Этот предмет используется через инвентарь");return;
        }
        int x=targetX();
        int y=(int)Math.floor(playerY-1.0f);
        if(blockAt(x,y)!=AIR)y=(int)Math.floor(playerY);
        if(blockAt(x,y)!=AIR)return;
        if(isSolid(id)&&Math.abs(x+.5f-playerX)<.62f&&Math.abs(y+.5f-(playerY-.82f))<.95f)return;
        if(!spendItem(id,1)){showToast("В выбранном слоте нет предмета");return;}
        if(id==SEEDS){putBlock(x,y,CROP);cropGrowth[idx(x,y)]=0;}
        else if(id==SAPLING){putBlock(x,y,SAPLING);}
        else putBlock(x,y,id);
    }

    private void eat(int id) {
        if(!spendItem(id,1)){showToast("Нет еды");return;}
        int points=id==BREAD?6:(id==COOKED_FOOD?7:(id==APPLE?4:3));
        hunger=Math.min(20,hunger+points);health=Math.min(20,health+1);
        showToast("Восстановлена сытость");
    }

    private void attackPulse() {
        if(attackTimer>0)return;
        attackTimer=.4f;playerActionFrame=5;playerActionTimer=.34f;
        boolean hit=false;
        for(Mob m:mobs) {
            if(Math.abs(m.x-playerX)<1.65f&&Math.abs(m.y-playerY)<1.55f) {
                m.hp-=2;m.x+=facing*.75f;m.vy=-1.2f;hit=true;
            }
        }
        if(hit){experience+=1;showToast("Импульс оттолкнул существо");}
        else showToast("Рядом нет существ");
    }

    private void interact() {
        int x=targetX(),y=targetY(),id=blockAt(x,y);
        if(id==GRASS||id==DIRT) {
            if(selectedItem()==HOE && (creative || inventory[HOE]>0)) {putBlock(x,y,FARMLAND);showToast("Почва вспахана");return;}
        }
        if(id==TABLE){panel=2;return;}
        if(id==CHEST){panel=4;return;}
        if(id==FURNACE) {
            if(inventory[IRON]>0&&inventory[COAL]>0) {
                spendItem(IRON,1);spendItem(COAL,1);addItem(IRON_INGOT,1);showToast("Железный слиток готов");
            } else if(inventory[GOLD]>0&&inventory[COAL]>0) {
                spendItem(GOLD,1);spendItem(COAL,1);addItem(GOLD_INGOT,1);showToast("Золотой слиток готов");
            } else if(inventory[RAW_FOOD]>0&&inventory[COAL]>0) {
                spendItem(RAW_FOOD,1);spendItem(COAL,1);addItem(COOKED_FOOD,1);showToast("Еда приготовлена");
            } else showToast("Для печи нужны топливо и материал");
            return;
        }
        if(id==DOOR){putBlock(x,y,AIR);showToast("Дверь открыта");return;}
        if(id==LEVER){putBlock(x,y,LAMP);showToast("Свет включён");return;}
        if(id==FARMLAND&&selectedItem()==SEEDS){if(spendItem(SEEDS,1)){putBlock(x,y-1,CROP);cropGrowth[idx(x,y-1)]=0;showToast("Семена посажены");}return;}
        Mob nearby=null;
        for(Mob m:mobs)if(Math.abs(m.x-playerX)<1.2f&&Math.abs(m.y-playerY)<1.5f){nearby=m;break;}
        if(nearby!=null&&isMerchantMob(nearby.type)&&inventory[APPLE]>=3) {
            spendItem(APPLE,3);addItem(nearby.type==26?GLOW_ORB:IRON_INGOT,1);
            showToast("Торговец обменял яблоки");return;
        }
        if(nearby!=null&&canBreedMob(nearby.type)&&inventory[WHEAT]>0) {
            spendItem(WHEAT,1);addMob(nearby.type,nearby.x+1);
            showToast("Животное накормлено — появилось потомство");return;
        }
        if(selectedItem()==BOAT)showToast("Лодка готова к воде");
        else showToast("Нечего использовать");
    }

    private void craft(int index) {
        if(index<0||index>=RECIPES.length)return;
        Recipe r=RECIPES[index];
        for(int i=0;i<r.input.length;i++)if(inventory[r.input[i]]<r.amount[i]&&!creative) {
            showToast("Не хватает: "+ITEM_NAMES[r.input[i]]);return;
        }
        for(int i=0;i<r.input.length;i++)spendItem(r.input[i],r.amount[i]);
        addItem(r.output,r.outputAmount);showToast("Создано: "+r.title);
    }

    private void toggleCreative() {
        creative=!creative;
        if(creative) {
            for(int i=1;i<inventory.length;i++)inventory[i]=Math.max(inventory[i],64);
            showToast("Творческий режим");
        } else showToast("Режим выживания");
    }

    public void saveNow() {
        if(released)return;
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            GZIPOutputStream gzip=new GZIPOutputStream(bytes);
            DataOutputStream out=new DataOutputStream(gzip);
            out.writeInt(SAVE_VERSION);out.writeInt(worldSeed);out.writeInt(blocks.length);out.write(blocks);
            out.writeInt(cropGrowth.length);out.write(cropGrowth);
            out.writeFloat(playerX);out.writeFloat(playerY);out.writeFloat(health);out.writeFloat(hunger);
            out.writeFloat(dayTime);out.writeFloat(experience);out.writeBoolean(creative);
            out.writeInt(selectedSlot);
            for(int v:inventory)out.writeInt(v);
            for(int v:hotbar)out.writeInt(v);
            out.flush();gzip.finish();
            preferences.edit().putString("world",Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP)).apply();
        } catch(Exception ignored) {}
    }

    private boolean loadWorld() {
        try {
            String encoded=preferences.getString("world","");
            if(encoded.isEmpty())return false;
            byte[] data=Base64.decode(encoded,Base64.DEFAULT);
            DataInputStream in=new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(data)));
            int version=in.readInt();if(version!=SAVE_VERSION)return false;
            worldSeed=in.readInt();int len=in.readInt();if(len!=blocks.length)return false;in.readFully(blocks);
            int cropLen=in.readInt();if(cropLen!=cropGrowth.length)return false;in.readFully(cropGrowth);
            playerX=in.readFloat();playerY=in.readFloat();health=in.readFloat();hunger=in.readFloat();
            dayTime=in.readFloat();experience=in.readFloat();creative=in.readBoolean();selectedSlot=in.readInt();
            for(int i=0;i<inventory.length;i++)inventory[i]=in.readInt();
            for(int i=0;i<hotbar.length;i++)hotbar[i]=in.readInt();
            selectedSlot=Math.max(0,Math.min(8,selectedSlot));
            for(int x=22;x<WORLD_W-10;x+=24)if(mobs.size()<12)addMob(biomeAt(x)==2?3:0,x);
            return true;
        } catch(Exception ignored){return false;}
    }

    public void release() {
        released=true;
        if(tileAtlas!=null&&!tileAtlas.isRecycled())tileAtlas.recycle();
        if(mobAtlas!=null&&!mobAtlas.isRecycled())mobAtlas.recycle();
        if(playerAtlas!=null&&!playerAtlas.isRecycled())playerAtlas.recycle();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        screenW=getWidth();screenH=getHeight();
        tile=Math.max(21,Math.min(43,Math.min(screenW/28f,screenH/15f)));
        long now=SystemClock.uptimeMillis();
        float dt=Math.min(.05f,Math.max(.001f,(now-lastFrame)/1000f));lastFrame=now;
        if(!paused&&panel==0)updateGame(dt);
        cameraX=Math.max(8,Math.min(WORLD_W-8,playerX));
        cameraY=playerY-3.7f;
        drawWorld(canvas);
        drawMobs(canvas);
        drawDrops(canvas);
        drawPlayer(canvas);
        drawHud(canvas);
        if(panel!=0)drawPanel(canvas);
        if(toast!=null&&!toast.isEmpty()&&now-toastAt<2300) {
            drawPanelBox(canvas,screenW*.28f,screenH-94,screenW*.44f,33,0xdd202731);
            drawText(canvas,toast,screenW*.5f,screenH-73,13,Color.WHITE,Paint.Align.CENTER);
        }
        postInvalidateOnAnimation();
    }

    private void drawWorld(Canvas c) {
        boolean night=dayTime>.72f||dayTime<.18f;
        int sky=night?0xff17233d:0xff91cbe5;
        c.drawColor(sky);
        if(night) {
            for(int i=0;i<46;i++) {
                float sx=hash(i,17)*screenW;
                float sy=hash(i,31)*screenH*.43f;
                p.setColor((i%5==0)?0xfffff2c5:0xffdbe5f2);
                c.drawRect(sx,sy,sx+2,sy+2,p);
            }
        }
        float sunX=(float)(screenW*((dayTime+.12f)%1));
        p.setColor(night?0xffd8deee:0xffffe28b);
        c.drawCircle(sunX,screenH*.15f,tile*.48f,p);
        drawParallaxHills(c,.12f,screenH*.52f,night?0xff25354c:0xff77a9a0,screenH*.13f);
        drawParallaxHills(c,.27f,screenH*.66f,night?0xff1e2c40:0xff638e76,screenH*.10f);
        for(int i=0;i<8;i++) {
            float x=(i*163f-(gameTime*4f)%(screenW+80)+screenW+80)%(screenW+80)-40;
            float y=screenH*(.12f+(i%3)*.07f);
            p.setColor(night?0xff3d4a62:0xffeef4f1);
            c.drawRect(x,y,x+42,y+9,p);c.drawRect(x+8,y-7,x+32,y+12,p);
        }
        int left=Math.max(0,(int)(cameraX-screenW/(2*tile))-2);
        int right=Math.min(WORLD_W,(int)(cameraX+screenW/(2*tile))+3);
        int top=Math.max(0,(int)(cameraY-screenH/(2*tile))-2);
        int bottom=Math.min(WORLD_H,(int)(cameraY+screenH/(2*tile))+3);
        for(int x=left;x<right;x++)for(int y=top;y<bottom;y++) {
            int id=blockAt(x,y);if(id==AIR)continue;
            float sx=worldToScreenX(x),sy=worldToScreenY(y);
            drawBlock(c,id,sx,sy,tile,x,y);
        }
        if(night) {
            p.setColor(0x4c142033);
            c.drawRect(0,screenH*.35f,screenW,screenH,p);
            for(int x=left;x<right;x++)for(int y=top;y<bottom;y++) {
                int id=blockAt(x,y);
                if(id==TORCH||id==LAMP) {
                    float lx=worldToScreenX(x)+tile*.5f,ly=worldToScreenY(y)+tile*.5f;
                    p.setColor(id==LAMP?0x55ffe28a:0x44ffd37b);
                    c.drawCircle(lx,ly,tile*(id==LAMP?1.8f:1.25f),p);
                    p.setColor(0x22ffe7a0);c.drawCircle(lx,ly,tile*.7f,p);
                }
            }
        }
        if(rain||snow) {
            p.setColor(snow?0xbdeff6ff:0x8dbfe2f5);
            for(int i=0;i<56;i++) {
                float x=(hash(i,(int)(gameTime*5))*screenW);
                float y=(hash(i+91,(int)(gameTime*4))*screenH);
                if(snow)c.drawRect(x,y,x+2,y+3,p);else c.drawLine(x,y,x-3,y+10,p);
            }
        }
    }

    private void drawParallaxHills(Canvas c,float rate,float baseY,int color,float amplitude) {
        float step=tile*2.2f;
        float offset=(cameraX*tile*rate)%(step);
        int columns=(int)(screenW/step)+4;
        for(int i=-2;i<columns;i++) {
            float x=i*step-offset;
            float sample=(i*step+cameraX*tile*rate);
            float wave=(float)(Math.sin(sample*.0065)+.55*Math.sin(sample*.014))*amplitude;
            float top=baseY-wave;
            float cap=tile*.18f;
            p.setColor(color);
            c.drawRect(x,top,x+step+2,screenH,p);
            p.setColor(color==0xff77a9a0||color==0xff25354c?0x55ffffff:0x330d2419);
            c.drawRect(x,top,x+step+2,top+cap,p);
        }
    }

    private float worldToScreenX(float x){return (x-cameraX)*tile+screenW*.5f;}
    private float worldToScreenY(float y){return (y-cameraY)*tile+screenH*.58f;}

    private void drawBlock(Canvas c,int id,float x,float y,float size,int wx,int wy) {
        if(id==GLASS) {
            p.setAlpha(155);drawAtlasTile(c,id,x,y,size);p.setAlpha(255);
            p.setColor(0x99eaffff);c.drawRect(x+size*.12f,y+size*.1f,x+size*.22f,y+size*.66f,p);
            return;
        }
        drawAtlasTile(c,id,x,y,size);
        if(id==WATER) {
            p.setColor(0x66c7efff);
            float wave=(float)Math.sin(gameTime*3+wx*.7f)*size*.04f;
            c.drawRect(x+size*.12f,y+size*.2f+wave,x+size*.48f,y+size*.25f+wave,p);
        } else if(id==LAVA) {
            p.setColor(0x99ffe26a);
            float flicker=(float)Math.sin(gameTime*7+wx+wy)*size*.12f;
            c.drawRect(x+size*.18f,y+size*.32f+flicker,x+size*.53f,y+size*.4f+flicker,p);
        } else if(id==TORCH) {
            p.setColor(0xffffef9a);
            float flicker=(float)Math.sin(gameTime*11+wx)*size*.07f;
            c.drawRect(x+size*.39f,y+size*.05f+flicker,x+size*.62f,y+size*.2f+flicker,p);
        } else if(id==LAMP) {
            p.setColor(0x44ffe28a);c.drawCircle(x+size*.5f,y+size*.5f,size*.58f,p);
        } else if(id==FARMLAND) {
            p.setColor(0x5577a64b);c.drawRect(x,y+size*.04f,x+size,y+size*.2f,p);
        }
    }

    private void drawMobs(Canvas c) {
        for(Mob m:mobs) {
            if(mobAtlas==null)continue;
            int type=Math.max(0,Math.min(MOB_COUNT-1,m.type));
            boolean moving=Math.abs(m.vx)>.12f||isFlyingMob(type)||isAquaticMob(type);
            int frame=((int)(m.age*(moving?8.0f:2.2f)))%4;
            spriteSource.set(0,type*24,24,(type+1)*24);
            float bob=(float)Math.sin(m.age*(moving?7.0f:3.4f))*tile*.035f;
            float scale=(type==31||type==38)?1.38f:1.22f;
            float w=tile*scale,h=tile*(type==16?1.26f:scale*.98f);
            float x=worldToScreenX(m.x)-w*.5f,y=worldToScreenY(m.y)-h+bob;
            if(m.dir<0) {
                c.save();c.scale(-1,1,x+w*.5f,y+h*.5f);
                c.drawBitmap(mobAtlas,spriteSource,new RectF(x,y,x+w,y+h),p);c.restore();
            } else c.drawBitmap(mobAtlas,spriteSource,new RectF(x,y,x+w,y+h),p);
        }
    }

    private void drawDrops(Canvas c) {
        for(Drop d:drops) {
            float x=worldToScreenX(d.x),y=worldToScreenY(d.y);
            float bob=(float)Math.sin(gameTime*5+d.x)*tile*.08f;
            drawItemIcon(c,d.item,x-tile*.18f,y-tile*.42f+bob,tile*.36f);
        }
    }

    private void drawPlayer(Canvas c) {
        if(playerAtlas==null)return;
        int frame=0;
        if(playerActionTimer>0)frame=playerActionFrame;
        else if(playerVY<-.55f)frame=3;
        else if(Math.abs(playerVX)>.35f)frame=1+((int)(animationTime*9)%2);
        spriteSource.set(frame*32,0,(frame+1)*32,48);
        float w=tile*1.02f,h=tile*1.52f;
        float x=worldToScreenX(playerX)-w*.5f;
        float y=worldToScreenY(playerY)-h;
        if(invulnerable>0&&((int)(gameTime*12)%2==0))p.setAlpha(115);else p.setAlpha(255);
        if(facing<0) {
            c.save();c.scale(-1,1,x+w*.5f,y+h*.5f);
            c.drawBitmap(playerAtlas,spriteSource,new RectF(x,y,x+w,y+h),p);c.restore();
        } else c.drawBitmap(playerAtlas,spriteSource,new RectF(x,y,x+w,y+h),p);
        p.setAlpha(255);
    }

    private void drawSprite(Canvas c,String[] sprite,float x,float y,float w,float h,boolean flip) {
        int rows=sprite.length,cols=0;
        for(String row:sprite)cols=Math.max(cols,row.length());
        float cw=w/cols,ch=h/rows;
        for(int yy=0;yy<rows;yy++) {
            String row=sprite[yy];
            for(int xx=0;xx<row.length();xx++) {
                char q=row.charAt(xx);if(q=='.')continue;
                p.setColor(spriteColor(q));
                float sx=x+(flip?(cols-1-xx):xx)*cw;
                c.drawRect((float)Math.floor(sx),(float)Math.floor(y+yy*ch),
                        (float)Math.ceil(sx+cw),(float)Math.ceil(y+(yy+1)*ch),p);
            }
        }
    }

    private int spriteColor(char q) {
        switch(q) {
            case 'K':return 0xff30292a;case 'W':return 0xffe9e5d7;case 'B':return 0xff27252b;
            case 'P':return 0xffe99ba1;case 'G':return 0xff59ad4e;case 'R':return 0xffa83f37;
            case 'Y':return 0xffffce4d;case 'O':return 0xffe58c36;case 'C':return 0xff94623d;
            case 'D':return 0xff8d9297;case 'T':return 0xff477ca7;case 'S':return 0xffc99264;
            case 'H':return 0xffd5a779;case 'V':return 0xffa47bd2;case 'F':return 0xffbdb08f;
            default:return Color.WHITE;
        }
    }

    private void drawHud(Canvas c) {
        drawButton(c,10,8,105,34,"ИНВЕНТАРЬ",0xff48596a);
        drawButton(c,122,8,82,34,"КРАФТ",0xff5e6b50);
        drawButton(c,211,8,86,34,creative?"ВЫЖИВ.":"ТВОРЧ.",0xff655781);
        drawButton(c,304,8,108,34,"МЕХАНИКИ",0xff586577);
        drawButton(c,screenW-56,8,46,34,paused?"▶":"Ⅱ",0xff4f5b69);

        drawText(c,"❤ "+(int)Math.ceil(health)+"/20",12,62,15,0xffffd0d0,Paint.Align.LEFT);
        drawText(c,"● "+(int)Math.ceil(hunger)+"/20",116,62,14,0xffffe0a1,Paint.Align.LEFT);
        drawText(c,"XP "+(int)experience,228,62,13,0xffd9e9ff,Paint.Align.LEFT);
        if(air<9.5f)drawText(c,"ВОЗДУХ "+(int)air,310,62,12,0xffd8f4ff,Paint.Align.LEFT);

        float slot=Math.min(45,(screenW-260)/9f);
        float start=(screenW-slot*9)/2;
        float top=screenH-54;
        for(int i=0;i<9;i++) {
            float x=start+i*slot;
            p.setColor(i==selectedSlot?0xffd8c46a:0xc52c333c);
            c.drawRoundRect(x,top,x+slot-2,top+45,4,4,p);
            p.setColor(i==selectedSlot?Color.WHITE:0xffaeb7c0);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);
            c.drawRoundRect(x,top,x+slot-2,top+45,4,4,p);p.setStyle(Paint.Style.FILL);
            int id=hotbar[i];
            drawItemIcon(c,id,x+slot*.2f,top+5,slot*.58f);
            if(inventory[id]>0)drawText(c,""+inventory[id],x+slot-6,top+40,10,Color.WHITE,Paint.Align.RIGHT);
        }
        drawJoystick(c);
        drawRoundButton(c,screenW-76,screenH-112,32,"ПРЫЖОК");
        drawRoundButton(c,screenW-166,screenH-105,27,"КОПАТЬ");
        drawRoundButton(c,screenW-76,screenH-190,27,"СТАВИТЬ");
        drawRoundButton(c,screenW-166,screenH-182,26,"ИСП.");
        drawRoundButton(c,screenW-246,screenH-112,23,"УДАР");
        if(paused)drawPauseHud(c);
    }

    private void drawJoystick(Canvas c) {
        float bx=screenW*.12f,by=screenH*.78f;
        p.setColor(0x66323d4b);c.drawCircle(bx,by,51,p);
        p.setColor(0x8affffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawCircle(bx,by,51,p);p.setStyle(Paint.Style.FILL);
        p.setColor(0xdde8eef4);c.drawCircle(bx+joyX*31,by+joyY*31,20,p);
        p.setColor(0x66808e9b);c.drawCircle(bx+joyX*31,by+joyY*31,20,p);
    }

    private void drawRoundButton(Canvas c,float cx,float cy,float radius,String label) {
        p.setColor(0xc735414d);c.drawCircle(cx,cy,radius,p);
        p.setColor(0xffc8d0d7);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.6f);c.drawCircle(cx,cy,radius,p);p.setStyle(Paint.Style.FILL);
        drawText(c,label,cx,cy+4,label.length()>5?9:11,Color.WHITE,Paint.Align.CENTER);
    }

    private void drawButton(Canvas c,float x,float y,float w,float h,String label,int color) {
        p.setColor(0xff161b22);c.drawRect(x-2,y-2,x+w+2,y+h+2,p);
        p.setColor(color);c.drawRect(x,y,x+w,y+h,p);
        p.setColor(0xffd5d9de);c.drawRect(x,y,x+w,y+2,p);c.drawRect(x,y,x+2,y+h,p);
        p.setColor(0xff252b33);c.drawRect(x+2,y+h-3,x+w,y+h,p);c.drawRect(x+w-3,y+2,x+w,y+h,p);
        drawText(c,label,x+w/2,y+h/2+5,Math.min(13,h*.36f),Color.WHITE,Paint.Align.CENTER);
    }

    private void drawText(Canvas c,String s,float x,float y,float size,int color,Paint.Align align) {
        textPaint.setTextSize(size);textPaint.setColor(color);textPaint.setTextAlign(align);c.drawText(s,x,y,textPaint);
    }

    private void drawItemIcon(Canvas c,int id,float x,float y,float size) {
        if(id==GLOW_ORB) {
            p.setColor(0xff233a54);c.drawCircle(x+size*.5f,y+size*.5f,size*.48f,p);
            p.setColor(0xff66dce9);c.drawCircle(x+size*.5f,y+size*.5f,size*.34f,p);
            p.setColor(0xffe6ffff);c.drawCircle(x+size*.37f,y+size*.34f,size*.10f,p);
            return;
        }
        if(tileAtlas==null||id<=0||id>68) {
            p.setColor(0xffb4a47f);c.drawRect(x,y,x+size,y+size,p);return;
        }
        int cell=id-1;
        spriteSource.set((cell%8)*16,(cell/8)*16,(cell%8+1)*16,(cell/8+1)*16);
        c.drawBitmap(tileAtlas,spriteSource,new RectF(x,y,x+size,y+size),p);
    }

    private void drawPanelBox(Canvas c,float x,float y,float w,float h,int color) {
        p.setColor(0xff161b22);c.drawRect(x-3,y-3,x+w+3,y+h+3,p);
        p.setColor(color);c.drawRect(x,y,x+w,y+h,p);
        p.setColor(0xffd5d9de);c.drawRect(x,y,x+w,y+3,p);c.drawRect(x,y,x+3,y+h,p);
        p.setColor(0xff11151b);c.drawRect(x+3,y+h-3,x+w,y+h,p);c.drawRect(x+w-3,y+3,x+w,y+h,p);
    }

    private void drawPanel(Canvas c) {
        float x=screenW*.06f,y=screenH*.09f,w=screenW*.88f,h=screenH*.8f;
        drawPanelBox(c,x,y,w,h,0xf02c333c);
        String title=panel==1?"ИНВЕНТАРЬ":panel==2?"СОЗДАНИЕ":panel==3?"МЕХАНИКИ":panel==4?"СУНДУК":"ПАУЗА";
        drawText(c,title,screenW*.5f,y+30,22,Color.WHITE,Paint.Align.CENTER);
        drawButton(c,screenW-75,y+8,48,32,"×",0xff76585a);
        if(panel==1)drawInventoryPanel(c,x,y,w,h);
        else if(panel==2)drawCraftPanel(c,x,y,w,h);
        else if(panel==3)drawFeaturesPanel(c,x,y,w,h);
        else if(panel==4)drawChestPanel(c,x,y,w,h);
        else drawPausePanel(c,x,y,w,h);
    }

    private int countVisibleInventoryItems() {
        int count=0;
        for(int id=1;id<ITEM_NAMES.length;id++)if(inventory[id]>0||creative)count++;
        return count;
    }

    private void drawInventoryPanel(Canvas c,float x,float y,float w,float h) {
        int cols=8,pageSize=32;
        float cell=Math.min(49,(w-32)/cols),left=(screenW-cell*cols)/2,top=y+54;
        int start=inventoryPage*pageSize,visible=0,skipped=0;
        for(int id=1;id<ITEM_NAMES.length;id++) {
            if(inventory[id]<=0&&!creative)continue;
            if(skipped<start){skipped++;continue;}
            if(visible>=pageSize)break;
            int col=visible%cols,row=visible/cols;
            float sx=left+col*cell,sy=top+row*cell;
            drawSlot(c,sx,sy,cell-4,cell-4);
            drawItemIcon(c,id,sx+cell*.17f,sy+cell*.12f,cell*.55f);
            drawText(c,creative?"∞":""+inventory[id],sx+cell-7,sy+cell-8,10,Color.WHITE,Paint.Align.RIGHT);
            drawText(c,ITEM_NAMES[id],sx+cell*.5f,sy+cell+5,8,0xffe7eaf0,Paint.Align.CENTER);
            visible++;
        }
        int pages=Math.max(1,(countVisibleInventoryItems()+pageSize-1)/pageSize);
        drawButton(c,x+18,y+h-48,80,30,"◀",0xff5b6470);
        drawButton(c,x+w-98,y+h-48,80,30,"▶",0xff5b6470);
        drawText(c,(inventoryPage+1)+" / "+pages,screenW*.5f,y+h-29,11,Color.WHITE,Paint.Align.CENTER);
    }

    private void drawCraftPanel(Canvas c,float x,float y,float w,float h) {
        float cw=Math.min(250,(w-36)/2),left=screenW*.5f-cw-6;
        for(int i=0;i<RECIPES.length;i++) {
            int row=i/2,col=i%2;float sx=left+col*(cw+12),sy=y+55+row*32;
            if(sy+31>y+h-30)break;
            drawButton(c,sx,sy,cw,31,(i+1)+". "+RECIPES[i].title,0xff566b53);
        }
        drawText(c,"Материалы берутся из инвентаря",screenW*.5f,y+h-15,11,0xffd9dfe8,Paint.Align.CENTER);
    }

    private void drawFeaturesPanel(Canvas c,float x,float y,float w,float h) {
        int start=featurePage*10;
        for(int i=0;i<10;i++) {
            int number=start+i;
            if(number>=FEATURES.length)break;
            drawText(c,String.format("%03d",number+1)+". "+FEATURES[number],x+24,y+61+i*24,12,0xffe8edf2,Paint.Align.LEFT);
        }
        drawButton(c,x+35,y+h-44,104,32,"НАЗАД",0xff5b6470);
        drawButton(c,x+w-139,y+h-44,104,32,"ДАЛЕЕ",0xff5b6470);
        drawText(c,"Страница "+(featurePage+1)+" / "+((FEATURES.length+9)/10),screenW*.5f,y+h-18,10,Color.WHITE,Paint.Align.CENTER);
    }

    private void drawChestPanel(Canvas c,float x,float y,float w,float h) {
        drawText(c,"ХРАНИЛИЩЕ",screenW*.5f,y+83,15,Color.WHITE,Paint.Align.CENTER);
        drawSlot(c,screenW*.5f-25,y+104,50,50);
        if(chestItem>0)drawItemIcon(c,chestItem,screenW*.5f-12,y+117,24);
        drawText(c,"Предмет: "+(chestItem>0?ITEM_NAMES[chestItem]:"пусто")+" × "+chestItemCount,screenW*.5f,y+183,13,Color.WHITE,Paint.Align.CENTER);
        drawButton(c,screenW*.5f-112,y+205,100,36,"ПОЛОЖИТЬ",0xff596c52);
        drawButton(c,screenW*.5f+12,y+205,100,36,"ЗАБРАТЬ",0xff596c52);
    }

    private void drawPausePanel(Canvas c,float x,float y,float w,float h) {
        drawText(c,"Мир сохранён на устройстве",screenW*.5f,y+92,14,0xffdce7ed,Paint.Align.CENTER);
        drawButton(c,screenW*.5f-110,y+125,220,38,"ПРОДОЛЖИТЬ",0xff55764d);
        drawButton(c,screenW*.5f-110,y+174,220,38,"СОХРАНИТЬ МИР",0xff59677a);
        drawButton(c,screenW*.5f-110,y+223,220,38,"НОВЫЙ МИР",0xff775a54);
    }

    private void drawPauseHud(Canvas c) {
        drawPanelBox(c,screenW*.30f,screenH*.26f,screenW*.40f,screenH*.44f,0xee242d37);
        drawText(c,"ПАУЗА",screenW*.5f,screenH*.37f,25,Color.WHITE,Paint.Align.CENTER);
        drawButton(c,screenW*.39f,screenH*.44f,screenW*.22f,39,"ПРОДОЛЖИТЬ",0xff58764e);
        drawButton(c,screenW*.39f,screenH*.54f,screenW*.22f,39,"СОХРАНИТЬ",0xff5b6878);
    }

    private void drawSlot(Canvas c,float x,float y,float w,float h) {
        p.setColor(0xff5b626b);c.drawRect(x,y,x+w,y+h,p);
        p.setColor(0xffd7dce2);c.drawRect(x,y,x+w,y+2,p);c.drawRect(x,y,x+2,y+h,p);
        p.setColor(0xff313942);c.drawRect(x+2,y+h-2,x+w,y+h,p);c.drawRect(x+w-2,y+2,x+w,y+h,p);
    }

    private void togglePanel(int requested) {
        if(panel==requested)panel=0;else panel=requested;
    }

    private void handleTopUi(float x,float y) {
        if(y<48&&x<118){togglePanel(1);return;}
        if(y<48&&x<207){togglePanel(2);return;}
        if(y<48&&x<300){toggleCreative();return;}
        if(y<48&&x<420){panel=3;featurePage=0;return;}
        if(y<48&&x>screenW-66){paused=!paused;panel=paused?5:0;return;}
    }

    private void handlePanelTap(float x,float y) {
        float px=screenW*.06f,py=screenH*.09f,pw=screenW*.88f,ph=screenH*.8f;
        if(x>screenW-82&&y<py+47){panel=0;return;}
        if(panel==1) {
            if(y>py+ph-52) {
                int pages=Math.max(1,(countVisibleInventoryItems()+31)/32);
                if(x<screenW*.5f)inventoryPage=Math.max(0,inventoryPage-1);
                else inventoryPage=Math.min(pages-1,inventoryPage+1);
                return;
            }
            int cols=8;float cell=Math.min(49,(pw-32)/cols),left=(screenW-cell*cols)/2,top=py+54;
            int count=0,skipped=0;
            for(int id=1;id<ITEM_NAMES.length;id++) {
                if(inventory[id]<=0&&!creative)continue;
                if(skipped<inventoryPage*32){skipped++;continue;}
                if(count>=32)break;
                int col=count%cols,row=count/cols;
                float sx=left+col*cell,sy=top+row*cell;
                if(x>=sx&&x<=sx+cell-4&&y>=sy&&y<=sy+cell-4) {
                    inventorySelectedItem=id;hotbar[selectedSlot]=id;panel=0;showToast("Выбрано: "+ITEM_NAMES[id]);return;
                }
                count++;
            }
        } else if(panel==2) {
            float cw=Math.min(250,(pw-36)/2),left=screenW*.5f-cw-6;
            for(int i=0;i<RECIPES.length;i++) {
                int row=i/2,col=i%2;float sx=left+col*(cw+12),sy=py+55+row*32;
                if(x>=sx&&x<=sx+cw&&y>=sy&&y<=sy+31){craft(i);return;}
            }
        } else if(panel==3) {
            if(y>py+ph-52){if(x<screenW*.5f)featurePage=Math.max(0,featurePage-1);else featurePage=Math.min((FEATURES.length-1)/10,featurePage+1);}
        } else if(panel==4) {
            if(y>py+195&&y<py+250) {
                int item=selectedItem();
                if(x<screenW*.5f) {
                    if(spendItem(item,1)) {if(chestItem==0||chestItem==item){chestItem=item;chestItemCount++;showToast("Положено в сундук");}else{addItem(item,1);showToast("В сундуке другой предмет");}}
                } else if(chestItemCount>0){addItem(chestItem,1);chestItemCount--;if(chestItemCount==0)chestItem=0;}
            }
        } else if(panel==5) {
            if(y>py+110&&y<py+170){panel=0;paused=false;}
            else if(y>py+170&&y<py+225){saveNow();showToast("Мир сохранён");}
            else if(y>py+225&&y<py+280){worldSeed=(int)System.currentTimeMillis();generateWorld();panel=0;paused=false;showToast("Создан новый мир");}
        }
    }

    private float distance(float x1,float y1,float x2,float y2){float dx=x1-x2,dy=y1-y2;return (float)Math.sqrt(dx*dx+dy*dy);}

    private void pointerDown(int id,float x,float y) {
        if(panel!=0){handlePanelTap(x,y);return;}
        if(paused) {
            if(x>screenW*.37f&&x<screenW*.63f&&y>screenH*.43f&&y<screenH*.52f){paused=false;return;}
            if(x>screenW*.37f&&x<screenW*.63f&&y>screenH*.53f&&y<screenH*.63f){saveNow();showToast("Мир сохранён");return;}
            return;
        }
        if(y<49&&(x<420||x>screenW-66)){handleTopUi(x,y);return;}
        float slot=Math.min(45,(screenW-260)/9f),start=(screenW-slot*9)/2,hotTop=screenH-55;
        if(y>=hotTop&&y<=hotTop+49) {
            int index=(int)((x-start)/slot);
            if(index>=0&&index<9){selectedSlot=index;return;}
        }
        if(distance(x,y,screenW-76,screenH-112)<38){jumpRequested=true;return;}
        if(distance(x,y,screenW-166,screenH-105)<32){breakPointer=id;breakHeld=true;mineBlock();return;}
        if(distance(x,y,screenW-76,screenH-190)<32){placeBlock();return;}
        if(distance(x,y,screenW-166,screenH-182)<31){interact();return;}
        if(distance(x,y,screenW-246,screenH-112)<27){attackPulse();return;}
        if(x<screenW*.34f&&y>screenH*.52f&&joystickPointer<0) {
            joystickPointer=id;joyBaseX=screenW*.12f;joyBaseY=screenH*.78f;
            setJoystick(x,y);return;
        }
    }

    private void setJoystick(float x,float y) {
        float dx=x-joyBaseX,dy=y-joyBaseY,dist=(float)Math.sqrt(dx*dx+dy*dy),max=47;
        if(dist>max){dx=dx/dist*max;dy=dy/dist*max;}
        joyX=dx/max;joyY=dy/max;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action=event.getActionMasked(),index=event.getActionIndex();
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN) {
            pointerDown(event.getPointerId(index),event.getX(index),event.getY(index));return true;
        }
        if(action==MotionEvent.ACTION_MOVE) {
            for(int i=0;i<event.getPointerCount();i++) {
                int id=event.getPointerId(i);
                if(id==joystickPointer)setJoystick(event.getX(i),event.getY(i));
            }
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL) {
            joystickPointer=-1;breakPointer=-1;joyX=joyY=0;breakHeld=false;
            return true;
        }
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP) {
            int id=event.getPointerId(index);
            if(id==joystickPointer){joystickPointer=-1;joyX=joyY=0;}
            if(id==breakPointer){breakPointer=-1;breakHeld=false;}
            return true;
        }
        return true;
    }
}
