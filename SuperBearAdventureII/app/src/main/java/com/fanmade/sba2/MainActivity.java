package com.fanmade.sba2;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class MainActivity extends Activity {
    private GameSurface surface;
    private GameRenderer game;
    private TextView mapLabel, coinLabel, hintLabel;
    private Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer music;
    private int musicTrack = -1;
    private SharedPreferences prefs;
    private final Runnable hudUpdater = new Runnable() {
        @Override public void run() {
            if (game != null) {
                mapLabel.setText(game.getMapName());
                coinLabel.setText("✦ " + game.getCoins() + "  ★ " + game.getStickers() + "  ◈ " + game.getRescued() + "/20");
                hintLabel.setText(game.getHint());
            }
            handler.postDelayed(this, 250);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        prefs = getSharedPreferences("adventure_save", MODE_PRIVATE);
        buildScreen();
        handler.post(hudUpdater);
    }

    private void buildScreen() {
        FrameLayout root = new FrameLayout(this);
        surface = new GameSurface(this);
        game = surface.renderer;
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(dp(9), dp(6), dp(9), dp(6));
        top.setBackground(background(0xB914202B, 0x66FFFFFF, 14));
        FrameLayout.LayoutParams topLp = new FrameLayout.LayoutParams(-2, dp(48), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        topLp.topMargin = dp(7);
        root.addView(top, topLp);

        Button back = makeButton("‹", 44);
        Button next = makeButton("›", 44);
        mapLabel = makeLabel("Зелёная долина");
        coinLabel = makeLabel("✦ 0  ★ 0  ◈ 0/20");
        Button story = makeButton("ИСТОРИЯ", 94);
        Button skin = makeButton("СКИН", 64);
        Button settings = makeButton("НАСТРОЙКИ", 106);
        top.addView(back); top.addView(next);
        top.addView(mapLabel, new LinearLayout.LayoutParams(dp(160), -2));
        top.addView(coinLabel, new LinearLayout.LayoutParams(dp(150), -2));
        top.addView(story); top.addView(skin); top.addView(settings);

        back.setOnClickListener(v -> game.selectLevel(-1));
        next.setOnClickListener(v -> game.selectLevel(1));
        story.setOnClickListener(v -> showStory());
        skin.setOnClickListener(v -> {
            game.nextSkin();
            Toast.makeText(this, "Костюм изменён", Toast.LENGTH_SHORT).show();
        });
        settings.setOnClickListener(v -> showSettings());

        JoyPad joy = new JoyPad(this);
        FrameLayout.LayoutParams joyLp = new FrameLayout.LayoutParams(dp(142), dp(142), Gravity.LEFT | Gravity.BOTTOM);
        joyLp.leftMargin = dp(18); joyLp.bottomMargin = dp(18);
        root.addView(joy, joyLp);
        joy.setListener((x, y) -> game.setMove(x, y));

        LinearLayout action = new LinearLayout(this);
        action.setGravity(Gravity.CENTER);
        action.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams actionLp = new FrameLayout.LayoutParams(-2, dp(100), Gravity.RIGHT | Gravity.BOTTOM);
        actionLp.rightMargin = dp(20); actionLp.bottomMargin = dp(18);
        root.addView(action, actionLp);
        Button a = makeRound("A", 82, 0xFFE6A53B);
        Button b = makeRound("B", 76, 0xFF2C9B89);
        action.addView(a); action.addView(b);
        bindHold(a, "A"); bindHold(b, "B");

        hintLabel = makeLabel("Стик · обзор · A прыжок · B действие");
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(-2, dp(34), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hintLp.bottomMargin = dp(8);
        root.addView(hintLabel, hintLp);

        surface.setOnTouchListener(new View.OnTouchListener() {
            float px, py;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getPointerCount() > 1) return true;
                if (e.getAction() == MotionEvent.ACTION_DOWN) { px=e.getX(); py=e.getY(); return true; }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx=e.getX()-px, dy=e.getY()-py; px=e.getX(); py=e.getY();
                    if (Math.abs(dx)+Math.abs(dy)>1.5f) game.look(dx,dy);
                    return true;
                }
                return true;
            }
        });
        setContentView(root);
    }

    private void bindHold(Button button, String key) {
        button.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { game.button(key, true); button.setScaleX(.92f); button.setScaleY(.92f); return true; }
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                game.button(key, false); button.setScaleX(1f); button.setScaleY(1f); return true;
            }
            return true;
        });
    }

    private void showStory() {
        final String[] chapters = game.storyText();
        new android.app.AlertDialog.Builder(this)
                .setTitle(chapters[0])
                .setMessage(chapters[1] + "\n\n" + chapters[2])
                .setPositiveButton("ПРОДОЛЖИТЬ", (d,w) -> game.startCutscene())
                .setNegativeButton("ЗАКРЫТЬ", null)
                .show();
    }

    private void showSettings() {
        String[] options = {"Качество: " + (game.highQuality ? "высокое" : "обычное"),
                "Чувствительность камеры", "Сбросить позицию", "Музыка: " + (music == null ? "выключена" : "включена")};
        new android.app.AlertDialog.Builder(this).setTitle("Настройки приключения")
                .setItems(options, (d, which) -> {
                    if (which == 0) { game.highQuality = !game.highQuality; Toast.makeText(this, "Настройки графики обновлены", Toast.LENGTH_SHORT).show(); }
                    else if (which == 1) { game.cameraSensitivity = game.cameraSensitivity > .006f ? .004f : .009f; }
                    else if (which == 2) game.resetPlayer();
                    else toggleMusic();
                }).setNegativeButton("ГОТОВО", null).show();
    }

    private void toggleMusic() {
        if (music != null && music.isPlaying()) { music.pause(); return; }
        playTrack(game.currentLevel);
    }

    void playTrack(int index) {
        if (musicTrack == index && music != null && music.isPlaying()) return;
        musicTrack = index;
        handler.post(() -> {
            try {
                if (music != null) { music.stop(); music.release(); music=null; }
                AssetFileDescriptor afd = getAssets().openFd(String.format(Locale.US, "music/track_%02d.wav", index % 20));
                music = new MediaPlayer();
                music.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
                music.setLooping(true);
                music.setVolume(.45f,.45f);
                music.prepare();
                music.start();
            } catch (Exception ignored) { music = null; }
        });
    }

    private Button makeButton(String text, int widthDp) {
        Button b = new Button(this); b.setText(text); b.setTextColor(Color.WHITE);
        b.setTextSize(10); b.setAllCaps(false); b.setPadding(dp(3),0,dp(3),0);
        b.setBackground(background(0xE6294857,0x88FFFFFF,12));
        b.setMinWidth(0); b.setMinimumWidth(dp(widthDp)); b.setMinimumHeight(dp(34));
        return b;
    }
    private Button makeRound(String text, int size, int color) {
        Button b = new Button(this); b.setText(text); b.setTextColor(Color.WHITE); b.setTextSize(21);
        b.setPadding(0,0,0,0); b.setMinWidth(0); b.setMinimumWidth(dp(size)); b.setMinimumHeight(dp(size));
        GradientDrawable gd = new GradientDrawable(); gd.setColor(color); gd.setShape(GradientDrawable.OVAL);
        gd.setStroke(dp(2),0xEEFFFFFF); b.setBackground(gd); return b;
    }
    private TextView makeLabel(String text) {
        TextView t = new TextView(this); t.setText(text); t.setTextColor(Color.WHITE);
        t.setTextSize(11); t.setGravity(Gravity.CENTER); t.setPadding(dp(7),dp(6),dp(7),dp(6));
        t.setBackground(background(0xB914202B,0x55FFFFFF,10)); return t;
    }
    private GradientDrawable background(int color,int stroke,int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); d.setStroke(dp(1),stroke); return d;
    }
    private int dp(float v) { return (int)(v*getResources().getDisplayMetrics().density+.5f); }

    @Override protected void onResume() { super.onResume(); if(surface!=null) surface.onResume(); }
    @Override protected void onPause() {
        if(game!=null) game.save();
        if(surface!=null) surface.onPause();
        if(music!=null) { try { music.pause(); } catch(Exception ignored){} }
        super.onPause();
    }
    @Override protected void onDestroy() {
        handler.removeCallbacks(hudUpdater);
        if(music!=null) { music.release(); music=null; }
        super.onDestroy();
    }

    interface MoveListener { void move(float x,float y); }
    static class JoyPad extends View {
        Paint p=new Paint(3); float cx,cy,r,knobX,knobY; MoveListener listener;
        JoyPad(Context c){ super(c); setLayerType(View.LAYER_TYPE_SOFTWARE,null); }
        void setListener(MoveListener l){listener=l;}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c); cx=getWidth()/2f; cy=getHeight()/2f; r=Math.min(cx,cy)*.88f;
            p.setColor(0x7710212B); c.drawCircle(cx,cy,r,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xAAFFFFFF); c.drawCircle(cx,cy,r,p); p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFE6C35E); c.drawCircle(knobX==0?cx:knobX,knobY==0?cy:knobY,r*.37f,p);
            p.setColor(0xAAFFFFFF); p.setStyle(Paint.Style.STROKE); c.drawCircle(knobX==0?cx:knobX,knobY==0?cy:knobY,r*.37f,p); p.setStyle(Paint.Style.FILL);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            float x=e.getX()-getWidth()/2f, y=e.getY()-getHeight()/2f, max=Math.min(getWidth(),getHeight())*.40f;
            float len=(float)Math.sqrt(x*x+y*y); if(len>max){x*=max/len;y*=max/len;}
            if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){x=0;y=0;}
            knobX=getWidth()/2f+x; knobY=getHeight()/2f+y;
            if(listener!=null) listener.move(x/max,-y/max);
            invalidate(); return true;
        }
    }

    static class GameSurface extends GLSurfaceView {
        final GameRenderer renderer;
        GameSurface(Context c){ super(c); setEGLContextClientVersion(2); setPreserveEGLContextOnPause(true); renderer=new GameRenderer(c); setRenderer(renderer); setRenderMode(RENDERMODE_CONTINUOUSLY); }
    }

    static class GameRenderer implements GLSurfaceView.Renderer {
        static final int PAGE_COUNT=8;
        static final String[] IDS={"green_meadow","snow_crown","glass_desert","rootbound_city","mole_caverns",
                "coral_archive","ember_peaks","shattered_sky","cloud_garden","clockwork_harbor",
                "mirror_lake","mushroom_wood","forgotten_docks","crystal_range","astral_temple",
                "trial_world","echo_engine","honey_hive","star_observatory","kernel_citadel"};
        static final String[] NAMES={"Зелёная долина","Снежная корона","Стеклянная пустыня","Город под корнями",
                "Шахты кротов","Коралловый архив","Пепельные вершины","Осколки неба","Небесный сад","Часовая гавань",
                "Зеркальное озеро","Грибной лес","Забытые доки","Хрустальный хребет","Астральный храм",
                "Мир испытаний","Эхо-двигатель","Старый улей","Обсерватория звёзд","Цитадель ядра"};
        static final String[] INTRO={
                "После тихого праздника в долине гаснут маяки порталов. Баарен находит на траве светящийся осколок и слышит далёкий зов.",
                "Снежная корона замерла в бесконечной метели. Нужно вернуть свет семи колоколам и помочь заблудившимся жителям.",
                "В стеклянных дюнах ветер стирает дороги. Под песком спрятаны старые механизмы, которые помнят первые порталы.",
                "Город под корнями освещают грибы. Его жители знают легенду о камне, который удерживает воспоминания.",
                "В шахтах кротов перепутались рельсы и лифты. Следы ведут к закрытой мастерской.",
                "Под водой затонул архив. Его книги хранят карту всех забытых троп.",
                "Пепельные вершины просыпаются. Над лавовыми ущельями появились новые воздушные течения.",
                "Острова в небе разошлись после шторма. Между ними остались только тонкие мосты и старые флаги.",
                "Небесный сад выращивает светящиеся семена. Они помогут восстановить путь домой.",
                "В часовой гавани время идёт рывками. Нужно синхронизировать башенные механизмы.",
                "Зеркальное озеро показывает места, которых нет на карте. Отражения открывают тайные проходы.",
                "Грибной лес меняет тропы после каждого дождя. Его хранитель оставил подсказки у старых пней.",
                "В забытых доках лодки всё ещё покачиваются, хотя море давно отступило.",
                "Хрустальный хребет поёт от ветра. Внутри горы спрятан резонатор.",
                "Астральный храм соединяет звёздные маршруты. Нужно собрать три сигнала, чтобы открыть испытание.",
                "Мир испытаний был построен как площадка для проверки новых движений. Теперь его механизмы сами включились и закрыли выход.",
                "Эхо-двигатель повторяет действия прошлого. Баарен должен пройти путь, не повторяя чужих ошибок.",
                "Старый улей пуст, но пчелиные фонари продолжают светиться. За троном есть потайной ход.",
                "Обсерватория показывает маршрут к ядру. Каждая звезда соответствует одному восстановленному миру.",
                "В цитадели ядра сходятся все порталы. Последний осколок решит судьбу королевства."
        };
        static final String[] NPC={"Шики, хранитель старой карты","Лида, смотрительница колоколов","Норр, проводник по стеклянным дюнам","Фенн, хранитель корней","Мокка, инженер-крот","Нэра, библиотекарь приливов","Бронт, смотритель жаровен","Рифф, разведчик облачных островов","Сильви, садовница ветров","Тикк, часовщик гавани","Мира, проводница отражений","Муру, хранитель грибного леса","Таро, старый корабельщик","Вейл, певец кристаллов","Астра, звёздный навигатор","Шики, исследователь испытаний","Смотритель Эха","Биби, пчелиная королева","Орин, хранитель обсерватории","Шики и друзья из восстановленных миров"};
        static final String[] QUEST_TITLE={"Зажечь маяк долины","Вернуть голос семи колоколам","Настроить солнечное зеркало","Вырастить память-корень","Собрать рельсовый ключ","Вернуть страницу атласа","Разбудить три жаровни","Закрепить воздушные якоря","Вырастить мост из светосемян","Синхронизировать часы","Отличить отражение от настоящего пути","Найти дождевой звон","Поднять журнал капитана","Настроить кристальный резонатор","Составить звёздную карту","Пройти три старых испытания","Запустить обратную запись двигателя","Восстановить пчелиный маршрут","Собрать небесный циферблат","Собрать сеть порталов воедино"};
        static final String[] QUEST_TEXT={
            "Проведи свет от старого ветряка к четырём погасшим фонарям. На стене мельницы есть знак, которого нет на новых картах.",
            "Найди колокольный ключ и разбуди механизм башни. Правильная мелодия складывается из семи коротких нот.",
            "Поверни зеркало так, чтобы солнечный луч попал на стеклянный обелиск. В отражении появится знак часов.",
            "Найди спящее семя под корнями домов и верни его в центральную клумбу. Оно помнит голоса жителей.",
            "Переведи стрелки трёх шахтных стрелок на один маршрут. В вагонетке спрятана метка затонувшего архива.",
            "Отыщи выпавшую страницу журнала порталов и поставь её на место. На полях отмечена забытая тестовая зона.",
            "Разожги три безопасные сигнальные жаровни по краям кальдеры. Поднимающийся воздух укажет на небесный путь.",
            "Соедини три якоря островов световыми мостами. Один из фрагментов несёт эмблему старого сада.",
            "Посади светосемя в верхнем саду и напитай его водой из двух чаш. Мост вырастет к часовому порту.",
            "Совмести три часовых циферблата, пока стрелки не покажут один и тот же момент.",
            "Найди единственное отражение, которое не повторяет движения. Оно укажет на настоящую тропу и следы Тишины.",
            "Собери дождевой звон из трёх частей. После дождя грибные тропы покажут сухой проход к докам.",
            "Подними журнал капитана с палубы и прочитай отметку о грузе. Его доставляли к кристальному хребту.",
            "Настрой резонатор на ноту из журнала. Каменные столбы ответят и откроют звёздный храм.",
            "Соедини три созвездия с отметками на старой карте. Все двадцать порталов окажутся узлами одной сети.",
            "Пройди полосу прыжков, воздушный маршрут и зал точности. Это не просто испытание: здесь калибровали первые порталы.",
            "Включи три кольца записи в правильной последовательности. Двигатель покажет, кто первым нарушил сеть.",
            "Верни пчёлам три световых ориентира. Их маршрут соединяет сад, обсерваторию и ядро.",
            "Поставь звёздные линзы в правильные гнёзда. На небе появится последнее направление.",
            "Восстанови три центральных узла и активируй главный портал. Каждый мир должен снова отвечать остальным."
        };
        static final String[] STORY_LINK={
            "Первый знак указывает на снежную башню: сеть не сломалась сама по себе.",
            "Седьмая нота совпадает с частотой стеклянного зеркала в пустыне.",
            "На зеркале проступает чертёж корневого города и символ часов.",
            "Семя хранит воспоминание о шахтёрах, которые увезли страницу в архив.",
            "Старая запись направляет Баарена в затонувшую библиотеку.",
            "Архив подтверждает: Мир испытаний был узлом калибровки, а не случайной комнатой.",
            "Тёплый поток поднимает флаги на разорванных небесных островах.",
            "На одном якоре вырезан знак семени из Небесного сада.",
            "Светосемя раскрывает рисунок часовой шестерни.",
            "Часы показывают место, которого нет на обычной карте: Зеркальное озеро.",
            "В отражении впервые видна Тишина — пустое пятно между воспоминаниями.",
            "Дождевой звон показывает канал к старым докам.",
            "В журнале капитана указан груз: кристалл, настроенный на портальную частоту.",
            "Резонатор открывает звёздную дверь.",
            "Астра узнаёт координаты узла, который давно считали удалённым: Мир испытаний.",
            "Испытания раскрывают исходную схему сети и последовательность сбоя.",
            "Запись показывает: Тишина стирала связи между мирами, а не сами миры.",
            "Пчелиные огни возвращают короткий путь к обсерватории.",
            "Небесный циферблат направляет всех к цитадели ядра.",
            "Сеть снова соединена. В восстановленных мирах остаются необязательные игры, секреты и маршруты для исследования."
        };
        static final String[] TOY_NAMES={"Пружинный батут","Ветряная карусель","Медвежья карусель","Игрушечный поезд","Фонтан пузырей","Качели-балансир","Воздушная зип-линия","Пинбольный стол","Воздушный шар","Водная горка","Мини-гольф","Пружинный лабиринт","Музыкальный сад","Гигантский волчок","Запуск воздушных змеев","Фотобудка","Полёт через кольца","Мини-боулинг","Звёздный проектор","Баланс-маршрут"};
        static final String[] TOY_HINT={"Прыгни на полотно — оно подбросит тебя высоко.","Встань в центр потока — вентилятор зарядит планирование.","Прокатись по кругу и собери бонусные монеты.","Запусти игрушечный экспресс и получи ускорение.","Фонтан пузырей поднимет тебя и восстановит энергию полёта.","Наступи на край балансира — он отправит тебя в прыжок.","Используй трос, чтобы быстро пересечь площадку.","Отбей шар на столе и получи монетный бонус.","Воздушный шар мягко поднимет тебя над площадкой.","Скользни по горке и набери скорость.","Забей воображаемый лунный шар и получи три монеты.","Пружинные столбики устроят серию высоких подскоков.","Ударь по музыкальным барабанам и запусти световой всплеск.","Закрути волчок и получи короткое ускорение.","Поймай поток воздушного змея и восполни энергию.","Сделай памятный снимок — откроется дополнительная наклейка.","Пролетай через кольца и получи воздушный рывок.","Сбей кегли и получи монетный бонус.","Проектор устроит звёздный салют и восстановит энергию.","Пройди баланс-маршрут — он даст прыжковый импульс."};
        static final float[][] SKY_COLORS={
            {.54f,.79f,.91f},{.65f,.78f,.91f},{.83f,.68f,.48f},{.32f,.53f,.45f},{.29f,.34f,.41f},
            {.22f,.60f,.70f},{.37f,.29f,.28f},{.42f,.59f,.83f},{.61f,.78f,.78f},{.33f,.51f,.62f},
            {.53f,.69f,.78f},{.31f,.48f,.39f},{.25f,.44f,.56f},{.57f,.72f,.85f},{.13f,.15f,.31f},
            {.42f,.56f,.67f},{.20f,.24f,.33f},{.68f,.56f,.30f},{.16f,.19f,.36f},{.20f,.23f,.35f}
        };
        static final String[] MEMORY_NAMES={
            "Старый листок с эмблемой долины","Снежный колокольчик из прежнего пути","Песочные часы первого перехода",
            "Корневой жетон лесного поселения","Шахтёрская лампа старой дороги","Коралловая закладка архива",
            "Угольный значок горного маршрута","Обрывок флага небесного острова","Семечко старого сада",
            "Шестерёнка из портовой мастерской","Зеркальный осколок прежнего берега","Грибной фонарь из лесной тропы",
            "Корабельный свисток забытых доков","Кристалл горного перевала","Звёздная карта путешественника",
            "Знак первой тестовой площадки","Записная пластина эхо-машины","Медовая печать старого улья",
            "Линза старой обсерватории","Сердце первого портала"
        };
        static final String[] MEMORY_NOTES={
            "На обратной стороне нарисован маленький медвежонок, который когда-то отмечал безопасный путь.",
            "На колокольчике выбита метка снежной тропы из прежних приключений.",
            "Песок внутри пересыпается даже тогда, когда часы лежат неподвижно.",
            "Жетон напоминает, что под корнями всегда находилось маленькое поселение.",
            "На лампе царапинами отмечены старые повороты шахтной дороги.",
            "Закладка открывает страницу с рисунком кораллового моста.",
            "Значок хранит тепло давно погасшего горного костра.",
            "Флаг сшит из трёх лоскутов, каждый ведёт к отдельному острову.",
            "Семечко светится в ладонях и напоминает о первом зелёном маршруте.",
            "На шестерёнке заметны следы ремонта, сделанного задолго до сбоя.",
            "Осколок отражает берег, которого больше нет на нынешней карте.",
            "Фонарь всё ещё пахнет дождём и лесными грибами.",
            "Свисток издаёт тихий звук, похожий на зов старого корабля.",
            "Кристалл хранит ноту, которую можно услышать только на вершине.",
            "На карте отмечен забытый короткий путь к храму.",
            "Это памятный знак тех, кто проверял первые прыжки и порталы.",
            "Пластина повторяет один и тот же световой сигнал — будто кто-то оставил сообщение.",
            "Печать показывает путь пчёл между садом и ульем.",
            "Линза на мгновение собирает все звёзды в один рисунок.",
            "Сердце портала откликается на каждый восстановленный мир."
        };
        static final float[] QUEST_X={22,-22,24,-24,18,-18,25,-25,19,-19,23,-23,27,-27,20,-20,22,-22,18,-18};
        static final float[] QUEST_Z={-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35,-35};
        static final int[][] QUEST_SEQUENCE={
            {0,1,2},{1,2,0},{2,0,1},{0,2,1},{2,1,0},
            {1,0,2},{0,1,2},{1,2,0},{2,0,1},{0,2,1},
            {2,1,0},{1,0,2},{0,1,2},{1,2,0},{2,0,1},
            {0,2,1},{2,1,0},{1,0,2},{0,1,2},{1,2,0}
        };
        static final float[] TOY_X={38,-38,38,-38,38,-38,38,-38,38,-38,38,-38,38,-38,38,-38,38,-38,38,-38};
        static final float[] TOY_Z={20,20,20,20,20,20,20,20,20,20,20,20,20,20,20,20,20,20,20,20};
        static final float[] ECHO_X={-13,13,0};
        static final float[] ECHO_Z={-14,-32,-48};
        final Context context;
        volatile float moveX, moveY;
        volatile boolean aDown,bDown;
        volatile int requestedLevel=-999;
        volatile int currentLevel=0;
        volatile int coins=0,rescued=0,skin=0,stickers=0,easterEggs=0,easterEggMask=0;
        volatile boolean highQuality=true;
        volatile float cameraSensitivity=.006f;
        volatile String hint="Двигайся, исследуй и ищи светящиеся осколки";
        float px=0,py=0,pz=6,vy=0,yaw=0,camYaw=0.35f,camPitch=.30f;
        float speed=7.2f, time=0, bTime=0, dashTime=0, glideTime=0, cutscene=7.5f, punchTime=0, stompTime=0;
        int jumps=0, echoes=0, selectedSkin=0, questMask=0;
        boolean questDone=false;
        int questStage=0;
        int toyTexture=0;
        final Mesh[] toyCubes=new Mesh[16], toyRings=new Mesh[16];
        float flightEnergy=3.0f;
        volatile int requestedSkin=-1;
        boolean[] friendsSaved=new boolean[3];
        boolean onGround=true,swimming=false,stomped=false;
        long lastSave=0;
        Set<Integer> collected=new HashSet<>();
        Set<Integer> stickerCollected=new HashSet<>();
        boolean easterEggFound=false;
        WorldData world;
        Mesh worldMesh, sphereBrown, sphereCream, sphereBlack, sphereGold, sphereBlue, sphereGreen, ringMesh, cubeMesh;
        int program, whiteTex, textures[]=new int[PAGE_COUNT], skinTexture, vfxTexture;
        final int[] solidPages=new int[PAGE_COUNT];
        int aPos,aColor,aUv,aMat,uMvp,uPages[],uTime;
        final float[] projection=new float[16],view=new float[16],vp=new float[16],model=new float[16],mvp=new float[16];
        long lastNs=0;
        float lookX=0,lookY=0;
        final SharedPreferences prefs;
        final float[][] particles=new float[100][5];
        int particleCursor=0;
        GameRenderer(Context c){context=c;prefs=c.getSharedPreferences("adventure_save",MODE_PRIVATE);
            currentLevel=Math.max(0,Math.min(19,prefs.getInt("level",0))); coins=prefs.getInt("coins",0); rescued=prefs.getInt("rescued",0); stickers=prefs.getInt("stickers",0); easterEggs=prefs.getInt("easterEggs",0); skin=prefs.getInt("skin",0); questMask=prefs.getInt("questMask",0); easterEggMask=prefs.getInt("easterEggMask",0);
        }
        String getMapName(){return NAMES[currentLevel];}
        int getCoins(){return coins;}
        int getRescued(){return rescued;}
        int getStickers(){return stickers;}
        String getHint(){return hint;}
        String[] storyText(){
            return new String[]{"Глава "+(currentLevel+1)+": "+NAMES[currentLevel],
                INTRO[currentLevel]+"\n\nВстреча: "+NPC[currentLevel]+".\n\n"+QUEST_TITLE[currentLevel]+": "+QUEST_TEXT[currentLevel],
                "Связь с общей историей: "+STORY_LINK[currentLevel]+"\n\nСвободная активность (не относится к сюжету): "+TOY_NAMES[currentLevel]+". "+TOY_HINT[currentLevel]+"\n\nНайди три эхо-фрагмента и активируй механизм главы, затем портал откроется."};
        }
        void setMove(float x,float y){moveX=x;moveY=y;}
        void look(float dx,float dy){camYaw+=dx*cameraSensitivity;camPitch=Math.max(.12f,Math.min(.62f,camPitch+dy*cameraSensitivity));}
        void selectLevel(int delta){requestedLevel=(currentLevel+delta+20)%20;}
        void nextSkin(){skin=(skin+1)%24;requestedSkin=skin;prefs.edit().putInt("skin",skin).apply();}
        void startCutscene(){cutscene=8.0f;}
        void resetPlayer(){if(world!=null){px=world.spawnX;py=world.spawnY;pz=world.spawnZ;vy=0;onGround=true;jumps=0;stomped=false;bTime=0;}}
        void button(String key,boolean down){
            if("A".equals(key)){
                if(down&&!aDown){
                    if(bDown){performLongJump();}
                    else if(onGround){vy=9.4f;jumps=1;onGround=false;hint="Прыжок";}
                    else if(jumps<2){vy=8.1f;jumps=2;hint="Двойной прыжок";burst(0xFFBDEBFF);}
                }
                aDown=down;
            }else{
                if(down&&!bDown){
                    if(activateQuestConsole()){bDown=true;return;}
                    if(talkToGuide()){bDown=true;return;}
                    if(activateToy()){bDown=true;return;}
                    if(aDown){if(onGround)performLongJump();else performAirDash();}
                    else if(onGround){punchTime=.32f;hint="Удар";rescueNearbyFriend();}
                    else {dashTime=.45f;vy=Math.min(vy,-1.7f);hint="Нырок";}
                }
                bDown=down;
                if(!down)bTime=0;
            }
        }
        void rescueNearbyFriend(){
            for(int i=0;i<3;i++)if(!friendsSaved[i]){
                float fx=(float)Math.sin(i*1.7f+currentLevel)*9.0f;
                float fz=-12.0f-i*14.0f;
                float dx=px-fx,dz=pz-fz;
                if(dx*dx+dz*dz<9.0f){friendsSaved[i]=true;rescued=Math.min(20,rescued+1);hint="Друг найден и освобождён!";save();return;}
            }
        }
        void performLongJump(){vy=7.1f;dashTime=.65f;onGround=false;jumps=Math.max(1,jumps);hint="Длинный прыжок";}
        void performAirDash(){dashTime=.58f;vy=Math.max(vy,1.8f);hint="Воздушный рывок";burst(0xFF9CEBFF);}
        void burst(int color){for(int i=0;i<18;i++){float a=(float)(Math.random()*Math.PI*2);particles[particleCursor++%particles.length]=new float[]{px,py+1,pz,(float)Math.cos(a)*2,(float)Math.sin(a)*2};}}
        void save(){prefs.edit().putInt("level",currentLevel).putInt("coins",coins).putInt("rescued",rescued).putInt("stickers",stickers).putInt("easterEggs",easterEggs).putInt("skin",skin).putInt("questMask",questMask).putInt("questStage_"+currentLevel,questStage).putInt("easterEggMask",easterEggMask).apply();}
        boolean nearPoint(float x,float z,float radius){float dx=px-x,dz=pz-z;return dx*dx+dz*dz<=radius*radius;}
        float questNodeX(int node){return QUEST_X[currentLevel]+(node==1?6f:-6f);}
        float questNodeZ(int node){return QUEST_Z[currentLevel]+(node==0?-3f:node==1?0f:3f);}
        boolean activateQuestConsole(){
            int nearest=-1;float best=Float.MAX_VALUE;
            for(int i=0;i<3;i++){float dx=px-questNodeX(i),dz=pz-questNodeZ(i),d=dx*dx+dz*dz;if(d<best){best=d;nearest=i;}}
            if(best>18.0f)return false;
            if(questDone){hint="Механизм главы восстановлен. Ищи три эхо-фрагмента.";return true;}
            int expected=QUEST_SEQUENCE[currentLevel][Math.min(questStage,2)];
            if(nearest!=expected){
                questStage=0;prefs.edit().putInt("questStage_"+currentLevel,0).apply();
                hint="Печать не совпала. Последовательность сброшена — начни с первой.";burst(0xFFFFB46B);return true;
            }
            questStage++;
            if(questStage>=3){
                questDone=true;questMask|=(1<<currentLevel);coins+=2;
                hint="Глава восстановлена: "+QUEST_TITLE[currentLevel]+" · +2 монеты";
                burst(0xFF9DEBFF);
            }else{
                hint="Печать активирована: "+questStage+"/3. Ищи следующий светящийся знак.";
                burst(0xFF9DEBFF);
            }
            save();return true;
        }
        boolean activateToy(){
            if(!nearPoint(TOY_X[currentLevel],TOY_Z[currentLevel],5.0f))return false;
            switch(currentLevel){
                case 0: vy=15.5f;onGround=false;jumps=0;break;
                case 1: vy=8.5f;flightEnergy=3.0f;dashTime=.7f;onGround=false;break;
                case 2: coins+=2;camYaw+=1.2f;burst(0xFFFFD98A);break;
                case 3: dashTime=1.8f;pz-=2.0f;break;
                case 4: vy=7.5f;flightEnergy=3.0f;onGround=false;burst(0xFFBDEBFF);break;
                case 5: vy=14.0f;onGround=false;break;
                case 6: pz-=9.0f;py+=2.0f;vy=3.5f;dashTime=1.1f;onGround=false;break;
                case 7: vy=11.0f;coins++;onGround=false;break;
                case 8: vy=6.8f;flightEnergy=3.0f;onGround=false;break;
                case 9: pz-=6.0f;dashTime=2.0f;break;
                case 10: coins+=3;burst(0xFFFFD98A);break;
                case 11: vy=12.8f;onGround=false;jumps=0;break;
                case 12: camYaw+=.85f;flightEnergy=3.0f;burst(0xFFBDEBFF);break;
                case 13: dashTime=2.2f;yaw+=2.0f;break;
                case 14: vy=7.8f;flightEnergy=3.0f;onGround=false;break;
                case 15: stickers++;burst(0xFFFFD98A);break;
                case 16: dashTime=1.7f;flightEnergy=3.0f;onGround=false;break;
                case 17: coins+=2;burst(0xFFFFD98A);break;
                case 18: flightEnergy=3.0f;vy=5.0f;onGround=false;burst(0xFFBDEBFF);break;
                default: vy=10.5f;dashTime=.9f;onGround=false;break;
            }
            hint="Свободная активность: "+TOY_NAMES[currentLevel]+". "+TOY_HINT[currentLevel];
            save();return true;
        }
        @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
            GLES20.glClearColor(.50f,.76f,.91f,1);GLES20.glEnable(GLES20.GL_DEPTH_TEST);GLES20.glDisable(GLES20.GL_CULL_FACE);
            program=makeProgram();
            aPos=GLES20.glGetAttribLocation(program,"aPos");aColor=GLES20.glGetAttribLocation(program,"aColor");aUv=GLES20.glGetAttribLocation(program,"aUv");aMat=GLES20.glGetAttribLocation(program,"aMat");
            uMvp=GLES20.glGetUniformLocation(program,"uMvp");uTime=GLES20.glGetUniformLocation(program,"uTime");
            uPages=new int[PAGE_COUNT];for(int i=0;i<PAGE_COUNT;i++)uPages[i]=GLES20.glGetUniformLocation(program,"uTex"+i);
            whiteTex=createWhiteTexture();for(int i=0;i<PAGE_COUNT;i++)solidPages[i]=whiteTex;
            for(float[] p:particles)p[1]=-999f;
            sphereBrown=makeSphere(.43f,.25f,.12f);sphereCream=makeSphere(.88f,.72f,.48f);sphereBlack=makeSphere(.04f,.035f,.03f);
            sphereGold=makeSphere(1f,.72f,.12f);sphereBlue=makeSphere(.22f,.7f,.95f);sphereGreen=makeSphere(.28f,.72f,.27f);
            ringMesh=makeTorus();cubeMesh=makeCube();
            for(int i=0;i<16;i++){toyCubes[i]=makeCubeTile(i);toyRings[i]=makeTorusTile(i);}
            loadWorld(currentLevel);loadSkinTexture();
        }
        @Override public void onSurfaceChanged(GL10 gl,int width,int height){GLES20.glViewport(0,0,width,height);Matrix.perspectiveM(projection,0,52f,(float)width/Math.max(1,height),.1f,260f);}
        @Override public void onDrawFrame(GL10 gl){
            long now=System.nanoTime();float dt=lastNs==0?.016f:Math.min(.04f,(now-lastNs)/1e9f);lastNs=now;time+=dt;
            if(requestedLevel!=-999){int n=requestedLevel;requestedLevel=-999;loadWorld(n);}
            if(requestedSkin>=0){int n=requestedSkin;requestedSkin=-1;loadSkinTexture(n);}
            update(dt);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
            drawScene();
        }
        void loadWorld(int index){
            currentLevel=(index+20)%20;GLES20.glClearColor(SKY_COLORS[currentLevel][0],SKY_COLORS[currentLevel][1],SKY_COLORS[currentLevel][2],1.0f);collected.clear();stickerCollected.clear();easterEggFound=false;echoes=0;flightEnergy=3.0f;stomped=false;friendsSaved=new boolean[3];cutscene=7.5f;
            easterEggFound=(easterEggMask&(1<<currentLevel))!=0;
            questDone=(questMask&(1<<currentLevel))!=0;
            questStage=questDone?3:Math.max(0,Math.min(2,prefs.getInt("questStage_"+currentLevel,0)));
            try{
                DataInputStream in=new DataInputStream(new BufferedInputStream(context.getAssets().open("worlds/"+IDS[currentLevel]+"/world.wld")));
                int magic=in.readInt();if(magic!=0x53425732)throw new IOException("bad world");
                int vc=in.readInt();float[] data=new float[vc*9];for(int i=0;i<data.length;i++)data[i]=in.readFloat();
                worldMesh=new Mesh(data);
                int pc=in.readInt();world=new WorldData();world.platforms=new float[pc][5];
                for(int i=0;i<pc;i++)for(int j=0;j<5;j++)world.platforms[i][j]=in.readFloat();
                int cc=in.readInt();world.coins=new float[cc][3];for(int i=0;i<cc;i++)for(int j=0;j<3;j++)world.coins[i][j]=in.readFloat();
                world.spawnX=in.readFloat();world.spawnY=in.readFloat();world.spawnZ=in.readFloat();
                world.portalX=in.readFloat();world.portalY=in.readFloat();world.portalZ=in.readFloat();
                int wc=in.readInt();world.water=new float[wc][5];for(int i=0;i<wc;i++)for(int j=0;j<5;j++)world.water[i][j]=in.readFloat();
                in.close();
            }catch(Exception e){world=fallbackWorld();worldMesh=makeFallbackWorld();}
            questDone=(questMask&(1<<currentLevel))!=0;
            loadPages();loadVfxTexture();loadToyTexture();resetPlayer();
            hint="Исследуй "+NAMES[currentLevel]+": найди три эхо-фрагмента и восстанови механизм";
            save();
            if(context instanceof MainActivity)((MainActivity)context).playTrack(currentLevel);
            
        }
        WorldData fallbackWorld(){
            WorldData w=new WorldData();w.platforms=new float[][]{{0,0,100,100,0}};w.coins=new float[20][3];
            for(int i=0;i<20;i++)w.coins[i]=new float[]{(i%5-2)*4,1.1f,-i*2};
            w.spawnX=0;w.spawnY=0;w.spawnZ=5;w.portalX=0;w.portalY=1;w.portalZ=-30;w.water=new float[0][5];return w;
        }
        Mesh makeFallbackWorld(){MeshBuilder b=new MeshBuilder();b.box(0,-.3f,0,100,.5f,100,0,0);return new Mesh(b.array());}
        void loadPages(){
            if(textures==null)textures=new int[PAGE_COUNT];
            if(textures[0]!=0)GLES20.glDeleteTextures(PAGE_COUNT,textures,0);
            GLES20.glGenTextures(PAGE_COUNT,textures,0);
            for(int i=0;i<PAGE_COUNT;i++){
                try{android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(context.getAssets().open("worlds/"+IDS[currentLevel]+"/page_"+i+".jpg"));
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,textures[i]);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
                    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
                    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
                    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bmp,0);bmp.recycle();
                }catch(Exception ex){GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,textures[i]);GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D,0,GLES20.GL_RGBA,1,1,0,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,ByteBuffer.allocateDirect(4).put(new byte[]{80,120,90,(byte)255}).position(0));}
            }
        }
        void loadVfxTexture(){
            try{
                if(vfxTexture!=0){int[] old={vfxTexture};GLES20.glDeleteTextures(1,old,0);}
                int[] id=new int[1];GLES20.glGenTextures(1,id,0);vfxTexture=id[0];
                android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(context.getAssets().open(String.format(Locale.US,"expansion/vfx_%02d.png",currentLevel%12)));
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,vfxTexture);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bmp,0);bmp.recycle();
            }catch(Exception ignored){vfxTexture=whiteTex;}
        }
        void loadToyTexture(){
            try{
                if(toyTexture!=0&&toyTexture!=whiteTex){int[] old={toyTexture};GLES20.glDeleteTextures(1,old,0);}
                int[] id=new int[1];GLES20.glGenTextures(1,id,0);toyTexture=id[0];
                android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
                options.inSampleSize=2; // The shipped 4K material sheet is rendered at 2K on mobile.
                android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(
                    context.getAssets().open(String.format(Locale.US,"expansion/toys/world_%02d.jpg",currentLevel)),null,options);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,toyTexture);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bmp,0);bmp.recycle();
            }catch(Exception ignored){toyTexture=whiteTex;}
        }
        void loadSkinTexture(){loadSkinTexture(skin);}
        void loadSkinTexture(int skinNumber){
            // Skin pages are switched on the GL thread and sampled directly by the character shader.
            try{
                if(skinTexture!=0&&skinTexture!=whiteTex){int[] old={skinTexture};GLES20.glDeleteTextures(1,old,0);}
                int[] id=new int[1];GLES20.glGenTextures(1,id,0);skinTexture=id[0];
                android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(context.getAssets().open(String.format(Locale.US,"core/skins/skin_%02d.jpg",skinNumber%24)));
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,skinTexture);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bmp,0);bmp.recycle();
            }catch(Exception ignored){skinTexture=whiteTex;}
        }
        void update(float dt){
            if(world==null)return;
            if(cutscene>0){cutscene=Math.max(0,cutscene-dt);hint=cutscene>5.0f?"Сцена: сигнал портала пробуждается…":cutscene>2.5f?"Сцена: Баарен замечает следы эхо…":"Сцена: впереди открывается новый путь…";}
            float ix=moveX,iz=moveY;float len=(float)Math.sqrt(ix*ix+iz*iz);if(len>1){ix/=len;iz/=len;}
            float forwardX=(float)Math.sin(camYaw),forwardZ=-(float)Math.cos(camYaw);
            float rightX=(float)Math.cos(camYaw),rightZ=(float)Math.sin(camYaw);
            float dx=(rightX*ix+forwardX*iz),dz=(rightZ*ix+forwardZ*iz);
            float multiplier=dashTime>0?1.85f:1f;
            if(cutscene<=0){px+=dx*speed*multiplier*dt;pz+=dz*speed*multiplier*dt;}
            if(len>.12f)yaw=(float)Math.atan2(dx,dz);
            swimming=isWater(px,pz);
            if(swimming){vy=Math.max(vy,-1.4f);if(py<.35f)vy+=5f*dt;if(aDown)vy+=4f*dt;}
            else if(aDown&&!onGround&&vy<1.6f){vy+=5.2f*dt;glideTime+=dt;}
            else vy-=23f*dt;
            if(bDown&&!aDown&&!onGround){bTime+=dt;if(bTime>.27f&&!stomped){stomped=true;vy=-17f;stompTime=.4f;hint="Удар о землю";burst(0xFFFFD18B);}}
            py+=vy*dt;
            float floor=groundAt(px,pz,py);
            if(py<=floor&&vy<=0){py=floor;vy=0;if(!onGround&&stomped){hint="Усиленный отскок";vy=7.8f;stomped=false;stompTime=0;}else{onGround=true;jumps=0;}}
            else onGround=false;
            if(dashTime>0)dashTime=Math.max(0,dashTime-dt);
            if(punchTime>0)punchTime=Math.max(0,punchTime-dt);
            if(stompTime>0)stompTime=Math.max(0,stompTime-dt);
            if(py<-16){resetPlayer();hint="Возвращение к последней площадке";}
            if(world!=null){
                for(int i=0;i<world.coins.length;i++)if(!collected.contains(i)){
                    float[] c=world.coins[i];float ax=px-c[0],ay=py+1-c[1],az=pz-c[2];
                    if(ax*ax+ay*ay+az*az<2.8f){collected.add(i);coins++;hint="Монета найдена";if(coins%8==0)rescued=Math.min(20,rescued+1);save();}
                }
                float[] stickerX={-22,22,-25,25};float[] stickerZ={-22,-34,24,44};
                for(int i=0;i<4;i++)if(!stickerCollected.contains(i)){
                    float stickerDx=px-stickerX[i],stickerDz=pz-stickerZ[i];
                    if(stickerDx*stickerDx+stickerDz*stickerDz<3.0f){stickerCollected.add(i);stickers++;hint="Найден секретный стикер!";save();}
                }
                float secretX=(currentLevel%2==0)?55f:-55f,secretZ=50f;
                float secretDx=px-secretX,secretDz=pz-secretZ;
                if(!easterEggFound&&secretDx*secretDx+secretDz*secretDz<5.5f){
                    easterEggFound=true;easterEggMask|=(1<<currentLevel);easterEggs++;
                    hint="Найдено воспоминание: "+MEMORY_NAMES[currentLevel]+". "+MEMORY_NOTES[currentLevel];save();
                }
                for(int i=0;i<3;i++)if(i==echoes){
                    float echoX=ECHO_X[i];
                    float echoZ=ECHO_Z[i];
                    float echoDx=px-echoX,echoDz=pz-echoZ,echoDy=py+1.0f-1.3f;
                    if(echoDx*echoDx+echoDz*echoDz<2.2f&&Math.abs(echoDy)<2.0f){echoes++;hint="Эхо-осколок собран: "+echoes+"/3";burst(0xFF9DEBFF);}
                }
                float ax=px-world.portalX,az=pz-world.portalZ;
                if(ax*ax+az*az<16&&Math.abs(py-world.portalY)<3){
                    hint=(echoes>=3&&questDone)?"Портал открыт · нажми B":(!questDone?"Восстанови механизм главы: "+QUEST_TITLE[currentLevel]:"Эхо-фрагменты: "+echoes+"/3");
                    if(bDown&&echoes>=3&&questDone){selectLevel(1);return;}
                }else if(cutscene<=0&&len<.1f){
                    if(swimming)hint="Плавание · A — всплыть";
                    else if(nearPoint(guideX(),guideZ(),4.3f))hint="Нажми B, чтобы поговорить с "+NPC[currentLevel];
                    else if(nearPoint(TOY_X[currentLevel],TOY_Z[currentLevel],5.0f))hint="Нажми B: "+TOY_NAMES[currentLevel];
                    else if(!questDone)hint="Активируй печати в порядке: "+(questStage+1)+"/3 · B";
                    else hint="Ищи три эхо-фрагмента, секреты и друзей";
                }
            }
            if(aDown&&bDown&&!onGround&&flightEnergy>0){flightEnergy=Math.max(0,flightEnergy-dt);vy=Math.max(vy,3.0f);hint="Полёт · запас энергии "+(int)(flightEnergy*10)+"%";}else if(!aDown||onGround){flightEnergy=Math.min(3.0f,flightEnergy+dt*.42f);}
            for(float[] p:particles){p[0]+=p[3]*dt;p[1]-=dt*1.6f;p[2]+=p[4]*dt;}
            if(nowMs()-lastSave>8000){save();lastSave=nowMs();}
        }
        long nowMs(){return System.currentTimeMillis();}
        boolean isWater(float x,float z){if(world==null||world.water==null)return false;for(float[] w:world.water)if(Math.abs(x-w[0])<w[2]*.5f&&Math.abs(z-w[1])<w[3]*.5f)return true;return false;}
        float groundAt(float x,float z,float currentY){
            float h=-100;for(float[] p:world.platforms)if(Math.abs(x-p[0])<p[2]*.5f&&Math.abs(z-p[1])<p[3]*.5f&&p[4]<=currentY+.65f)h=Math.max(h,p[4]);
            return h;
        }
        void drawScene(){
            GLES20.glUseProgram(program);
            float cx=px-(float)Math.sin(camYaw)*9,cz=pz+(float)Math.cos(camYaw)*9,cy=py+3.0f+camPitch*6;
            if(cutscene>0){cx=px+(float)Math.sin(time*.25f)*11f;cz=pz+(float)Math.cos(time*.25f)*11f;cy=py+5.5f;}
            Matrix.setLookAtM(view,0,cx,cy,cz,px,py+1.0f,pz,0,1,0);Matrix.multiplyMM(vp,0,projection,0,view,0);
            GLES20.glUniform1f(uTime,time);
            if(worldMesh!=null)draw(worldMesh,identity(),textures);
            drawCollectibles();
            drawQuestObject();
            drawGadget();
            drawFriends();
            drawPortal();
            drawEnemies();
            drawBear();
            drawGuide();
            drawParticles();
            drawWeather();
        }
        float[] identity(){Matrix.setIdentityM(model,0);return model;}
        void draw(Mesh mesh,float[] transform,int[] pages){
            if(mesh==null||mesh.buffer==null)return;
            Matrix.multiplyMM(mvp,0,vp,0,transform,0);GLES20.glUniformMatrix4fv(uMvp,1,false,mvp,0);
            mesh.buffer.position(0);GLES20.glEnableVertexAttribArray(aPos);GLES20.glVertexAttribPointer(aPos,3,GLES20.GL_FLOAT,false,36,mesh.buffer);
            mesh.buffer.position(3);GLES20.glEnableVertexAttribArray(aColor);GLES20.glVertexAttribPointer(aColor,3,GLES20.GL_FLOAT,false,36,mesh.buffer);
            mesh.buffer.position(6);GLES20.glEnableVertexAttribArray(aUv);GLES20.glVertexAttribPointer(aUv,2,GLES20.GL_FLOAT,false,36,mesh.buffer);
            mesh.buffer.position(8);GLES20.glEnableVertexAttribArray(aMat);GLES20.glVertexAttribPointer(aMat,1,GLES20.GL_FLOAT,false,36,mesh.buffer);
            for(int i=0;i<PAGE_COUNT;i++){GLES20.glActiveTexture(GLES20.GL_TEXTURE0+i);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,pages!=null&&pages.length>i&&pages[i]!=0?pages[i]:whiteTex);GLES20.glUniform1i(uPages[i],i);}
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,mesh.count);
        }
        void part(Mesh m,float x,float y,float z,float sx,float sy,float sz,float rx,float ry,float rz,int tex){
            Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);Matrix.rotateM(model,0,ry,0,1,0);Matrix.rotateM(model,0,rx,1,0,0);Matrix.rotateM(model,0,rz,0,0,1);Matrix.scaleM(model,0,sx,sy,sz);
            int[] p=solidPages;for(int i=0;i<PAGE_COUNT;i++)p[i]=tex;draw(m,model,p);
        }
        void drawBear(){
            float run=(float)(Math.sin(time*11.0)*Math.min(1.0,Math.sqrt(moveX*moveX+moveY*moveY)));
            float bob=onGround?Math.abs(run)*.08f:(float)Math.sin(time*5)*.05f;
            float lean=dashTime>0?-.45f:0;
            int skinId=skinTexture==0?whiteTex:skinTexture;
            part(sphereBrown,px,py+1.0f+bob,pz,.52f,.68f,.42f,lean,yaw,0,skinId);
            part(sphereBrown,px,py+1.83f+bob,pz-.03f,.52f,.48f,.47f,0,yaw,0,skinId);
            part(sphereCream,px,py+1.67f+bob,pz-.43f,.31f,.22f,.10f,0,yaw,0,whiteTex);
            part(sphereBlack,px,py+1.72f+bob,pz-.53f,.07f,.06f,.045f,0,yaw,0,whiteTex);
            part(sphereBlack,px-.19f,py+1.9f+bob,pz-.43f,.055f,.065f,.04f,0,yaw,0,whiteTex);
            part(sphereBlack,px+.19f,py+1.9f+bob,pz-.43f,.055f,.065f,.04f,0,yaw,0,whiteTex);
            part(sphereBrown,px-.39f,py+2.17f+bob,pz-.02f,.16f,.18f,.12f,0,yaw,0,skinId);
            part(sphereBrown,px+.39f,py+2.17f+bob,pz-.02f,.16f,.18f,.12f,0,yaw,0,skinId);
            part(sphereBrown,px-.38f,py+.48f+bob,pz,.20f,.38f,.22f,run*.5f,yaw,0,skinId);
            part(sphereBrown,px+.38f,py+.48f+bob,pz,.20f,.38f,.22f,-run*.5f,yaw,0,skinId);
            part(sphereBrown,px-.25f,py+.12f+bob,pz+.03f,.23f,.16f,.30f,run,yaw,0,skinId);
            part(sphereBrown,px+.25f,py+.12f+bob,pz+.03f,.23f,.16f,.30f,-run,yaw,0,skinId);
            if(!onGround&&aDown&&bDown){part(sphereBlue,px-.7f,py+1.3f,pz+.3f,.50f,.07f,.25f,0,yaw,25,whiteTex);part(sphereBlue,px+.7f,py+1.3f,pz+.3f,.50f,.07f,.25f,0,yaw,-25,whiteTex);}
        }
        void drawWeather(){
            for(int i=0;i<22;i++){
                float phase=i*2.399f+time*(.22f+(currentLevel%4)*.06f);
                float radius=5.0f+(i%5)*1.45f;
                float drift=(i*1.73f+time*(.35f+(i%3)*.08f))%7.5f;
                float x=px+(float)Math.cos(phase)*radius;
                float z=pz+(float)Math.sin(phase)*radius;
                float y=.35f+drift;
                Mesh mote=(currentLevel==1||currentLevel==5||currentLevel==10||currentLevel==13)?sphereBlue:
                    (currentLevel==0||currentLevel==3||currentLevel==8||currentLevel==11)?sphereGreen:
                    (currentLevel==6||currentLevel==9||currentLevel==15||currentLevel==17)?sphereGold:sphereCream;
                float size=(currentLevel%3==0)?.10f:.075f;
                if(currentLevel==9||currentLevel==16||currentLevel==18||currentLevel==19){
                    part(ringMesh,x,y,z,size*2.8f,size*2.8f,.035f,90,time*28+i*14,0,vfxTexture==0?whiteTex:vfxTexture);
                }else if(currentLevel==1||currentLevel==5||currentLevel==10){
                    part(mote,x,y,z,size,size*1.35f,size,0,time*18+i*24,0,whiteTex);
                }else{
                    part(mote,x,y,z,size*1.1f,size,size*1.1f,0,time*22+i*17,0,whiteTex);
                }
            }
        }
        void drawMemoryRelic(float x,float z){
            int glow=vfxTexture==0?whiteTex:vfxTexture;
            part(cubeMesh,x,.16f,z,2.8f,.32f,2.8f,0,0,0,whiteTex);
            part(ringMesh,x,.55f,z,1.35f,1.35f,.22f,90,time*24,0,glow);
            switch(currentLevel){
                case 0:
                    part(sphereGreen,x,.95f+ (float)Math.sin(time*2)*.12f,z,.52f,.72f,.52f,0,time*18,0,whiteTex);
                    for(int i=0;i<4;i++)part(cubeMesh,x-1.0f+i*.67f,1.55f,z,.12f,.8f,.12f,0,0,0,whiteTex);break;
                case 1:
                    part(sphereBlue,x,1.15f,z,.36f,.55f,.36f,0,0,0,whiteTex);
                    for(int i=0;i<6;i++)part(cubeMesh,x+(float)Math.cos(i*Math.PI/3)*.95f,1.15f,z+(float)Math.sin(i*Math.PI/3)*.95f,.48f,.12f,.12f,0,i*60,0,whiteTex);break;
                case 2:
                    part(ringMesh,x,1.2f,z,.95f,.95f,.18f,90,-time*42,0,glow);
                    part(sphereGold,x,1.2f,z,.28f,.42f,.28f,0,time*30,0,whiteTex);break;
                case 3:
                    part(cubeMesh,x,1.0f,z,.32f,1.5f,.32f,0,0,0,whiteTex);
                    part(sphereGreen,x,1.85f,z,.72f,.42f,.72f,0,time*10,0,whiteTex);
                    part(sphereGreen,x-.55f,1.35f,z,.32f,.32f,.32f,0,0,0,whiteTex);break;
                case 4:
                    part(cubeMesh,x,1.0f,z,1.7f,.45f,.9f,0,0,0,whiteTex);
                    for(int i=-1;i<=1;i++)part(sphereBlack,x+i*.55f,.58f,z-.55f,.24f,.24f,.24f,0,0,0,whiteTex);
                    part(sphereGold,x,1.55f,z,.34f,.34f,.34f,0,time*20,0,whiteTex);break;
                case 5:
                    for(int i=0;i<5;i++)part(sphereBlue,x+(float)Math.cos(i*Math.PI*2/5)*.8f,1.1f,z+(float)Math.sin(i*Math.PI*2/5)*.8f,.28f,.28f,.28f,0,time*22,0,whiteTex);
                    part(sphereGold,x,1.2f,z,.28f,.28f,.28f,0,time*30,0,whiteTex);break;
                case 6:
                    part(sphereGold,x,1.0f,z,.45f,.65f,.45f,0,time*18,0,whiteTex);
                    part(sphereBrown,x,.48f,z,.62f,.35f,.62f,0,0,0,whiteTex);
                    part(ringMesh,x,1.75f,z,.75f,.75f,.16f,90,time*40,0,glow);break;
                case 7:
                    part(cubeMesh,x,1.0f,z,1.8f,.35f,1.8f,0,0,0,whiteTex);
                    part(sphereBlue,x,1.65f,z,.42f,.5f,.42f,0,0,0,whiteTex);
                    part(ringMesh,x,2.25f,z,1.0f,1.0f,.16f,90,time*30,0,glow);break;
                case 8:
                    part(sphereGreen,x,.98f,z,.4f,.55f,.4f,0,0,0,whiteTex);
                    for(int i=0;i<5;i++)part(sphereGold,x+(float)Math.cos(i*Math.PI*2/5)*.9f,1.25f,z+(float)Math.sin(i*Math.PI*2/5)*.9f,.28f,.5f,.22f,0,i*72,0,whiteTex);break;
                case 9:
                    part(cubeMesh,x,1.1f,z,.35f,1.6f,.35f,0,0,0,whiteTex);
                    for(int i=0;i<8;i++)part(cubeMesh,x+(float)Math.cos(i*Math.PI/4)*.85f,1.1f,z+(float)Math.sin(i*Math.PI/4)*.85f,.55f,.18f,.18f,0,i*45,0,whiteTex);break;
                case 10:
                    part(ringMesh,x,1.0f,z,1.15f,1.15f,.20f,90,time*38,0,glow);
                    part(sphereBlue,x,1.0f,z,.20f,.30f,.20f,0,0,0,whiteTex);break;
                case 11:
                    part(cubeMesh,x,.75f,z,.25f,1.2f,.25f,0,0,0,whiteTex);
                    part(sphereGreen,x,1.55f,z,.9f,.4f,.9f,0,0,0,whiteTex);break;
                case 12:
                    part(cubeMesh,x,.95f,z,1.6f,.45f,.7f,0,0,0,whiteTex);
                    part(cubeMesh,x,1.65f,z,.2f,1.2f,.2f,0,0,0,whiteTex);
                    part(ringMesh,x,1.9f,z,.7f,.7f,.14f,90,time*28,0,glow);break;
                case 13:
                    part(sphereBlue,x,1.25f,z,.36f,.7f,.36f,0,0,0,whiteTex);
                    for(int i=0;i<4;i++)part(sphereBlue,x+(float)Math.cos(i*Math.PI/2)*.8f,1.0f,z+(float)Math.sin(i*Math.PI/2)*.8f,.28f,.5f,.28f,0,0,0,whiteTex);break;
                case 14:
                    part(sphereGold,x,1.2f,z,.45f,.45f,.45f,0,time*20,0,whiteTex);
                    for(int i=0;i<8;i++)part(cubeMesh,x+(float)Math.cos(i*Math.PI/4)*1.0f,1.2f,z+(float)Math.sin(i*Math.PI/4)*1.0f,.18f,.18f,.18f,0,0,0,whiteTex);break;
                case 15:
                    part(cubeMesh,x,1.0f,z,1.8f,1.8f,.3f,0,0,0,whiteTex);
                    part(cubeMesh,x,2.0f,z,1.8f,.25f,.3f,0,0,0,whiteTex);
                    part(sphereGold,x,1.4f,z-.4f,.25f,.25f,.25f,0,0,0,whiteTex);break;
                case 16:
                    for(int i=0;i<3;i++)part(ringMesh,x,1.0f+i*.42f,z,.7f+i*.2f,.7f+i*.2f,.16f,90,time*(24+i*12),0,glow);break;
                case 17:
                    part(sphereGold,x,1.15f,z,.65f,.52f,.65f,0,0,0,whiteTex);
                    for(int i=0;i<6;i++)part(cubeMesh,x+(float)Math.cos(i*Math.PI/3)*.7f,1.0f,z+(float)Math.sin(i*Math.PI/3)*.7f,.3f,.3f,.3f,0,0,0,whiteTex);break;
                case 18:
                    part(cubeMesh,x,.8f,z,.3f,1.3f,.3f,0,0,0,whiteTex);
                    part(ringMesh,x,1.9f,z,1.0f,1.0f,.18f,90,time*20,0,glow);
                    part(sphereGold,x,2.3f,z,.2f,.35f,.2f,0,0,0,whiteTex);break;
                default:
                    part(ringMesh,x,1.0f,z,1.1f,1.1f,.2f,90,time*42,0,glow);
                    part(sphereGold,x,1.15f,z,.55f,.65f,.55f,0,time*25,0,whiteTex);
                    part(sphereBlue,x,1.85f,z,.28f,.35f,.28f,0,0,0,whiteTex);break;
            }
        }
        void drawCollectibles(){
            if(world==null)return;
            for(int i=0;i<world.coins.length;i++)if(!collected.contains(i)){
                float[] c=world.coins[i];float bob=(float)Math.sin(time*2.7f+i)*.16f;
                part(ringMesh,c[0],c[1]+bob,c[2],.42f,.42f,.12f,90,time*70+i*11,0,whiteTex);
            }
            float[] sx={-22,22,-25,25};float[] sz={-22,-34,24,44};
            for(int i=0;i<4;i++)if(!stickerCollected.contains(i)){
                float bob=(float)Math.sin(time*2+i)*.12f;
                part(sphereGreen,sx[i],1.2f+bob,sz[i],.32f,.32f,.10f,0,time*45,0,whiteTex);
                part(sphereGold,sx[i],1.2f+bob,sz[i]-.16f,.12f,.12f,.06f,0,0,0,whiteTex);
            }
            float secretX=(currentLevel%2==0)?55f:-55f;
            if(!easterEggFound)drawMemoryRelic(secretX,50f);
            for(int i=0;i<3;i++)if(i>=echoes){
                float x=ECHO_X[i],z=ECHO_Z[i];float bob=(float)Math.sin(time*2+i)*.15f;
                part(ringMesh,x,1.0f,z,.9f,.9f,.18f,90,time*28,0,whiteTex);
                part(sphereBlue,x,1.45f+bob,z,.28f,.42f,.28f,0,time*55,0,whiteTex);
            }
        }
        void drawFriends(){
            for(int i=0;i<3;i++)if(!friendsSaved[i]){
                float fx=(float)Math.sin(i*1.7f+currentLevel)*9.0f;
                float fz=-12.0f-i*14.0f;
                part(cubeMesh,fx-.48f,.64f,fz-.43f,.09f,1.3f,.09f,0,0,0,whiteTex);
                part(cubeMesh,fx+.48f,.64f,fz-.43f,.09f,1.3f,.09f,0,0,0,whiteTex);
                part(cubeMesh,fx-.48f,.64f,fz+.43f,.09f,1.3f,.09f,0,0,0,whiteTex);
                part(cubeMesh,fx+.48f,.64f,fz+.43f,.09f,1.3f,.09f,0,0,0,whiteTex);
                part(cubeMesh,fx,.20f,fz,.99f,.08f,.99f,0,0,0,whiteTex);
                part(cubeMesh,fx,1.25f,fz,.99f,.08f,.99f,0,0,0,whiteTex);
                part(sphereBrown,fx,.90f,fz,.31f,.42f,.29f,0,0,0,whiteTex);
                part(sphereCream,fx,.82f,fz-.25f,.19f,.14f,.06f,0,0,0,whiteTex);
                part(sphereBrown,fx-.24f,1.30f,fz,.11f,.13f,.10f,0,0,0,whiteTex);
                part(sphereBrown,fx+.24f,1.30f,fz,.11f,.13f,.10f,0,0,0,whiteTex);
            }
        }
        void drawQuestObject(){
            for(int i=0;i<3;i++){
                float x=questNodeX(i),z=questNodeZ(i);
                boolean next=!questDone&&i==QUEST_SEQUENCE[currentLevel][Math.min(questStage,2)];
                int tex=next?(vfxTexture==0?whiteTex:vfxTexture):whiteTex;
                float bob=next?(float)Math.sin(time*2.6f)*.18f:0;
                part(cubeMesh,x,.28f,z,3.4f,.56f,3.4f,0,0,0,whiteTex);
                part(ringMesh,x,.82f+bob,z,1.05f,1.05f,.24f,90,time*(next?48:18)*(i%2==0?1:-1),0,tex);
                part(sphereGold,x,1.25f+bob,z,.30f,.42f,.30f,0,time*35+i*70,0,tex);
                if(questDone)part(sphereGreen,x,1.58f,z,.16f,.16f,.16f,0,0,0,whiteTex);
            }
        }
        void drawGadget(){
            if(toyTexture==0)return;
            float x=TOY_X[currentLevel],z=TOY_Z[currentLevel];
            int tile=currentLevel%16,tex=toyTexture;
            Mesh body=toyCubes[tile],trim=toyCubes[(tile+3)%16],ring=toyRings[(tile+5)%16];
            if(currentLevel==0){ // trampoline
                part(body,x,.25f,z,8,.5f,6,0,0,0,tex);
                for(float dx:new float[]{-3.5f,3.5f})for(float dz:new float[]{-2.5f,2.5f})part(trim,x+dx,1,z+dz,.35f,1.8f,.35f,0,0,0,tex);
                part(ring,x,1.05f,z,3.2f,3.2f,.3f,90,time*8,0,tex);
            }else if(currentLevel==1){ // wind fan
                part(body,x,.9f,z,.65f,1.8f,.65f,0,0,0,tex);
                part(sphereGold,x,2.0f,z,.55f,.55f,.55f,0,time*80,0,tex);
                for(int i=0;i<4;i++)part(trim,x+(float)Math.cos(time*2+i*Math.PI/2)*1.5f,2.0f,z+(float)Math.sin(time*2+i*Math.PI/2)*1.5f,2.6f,.22f,.45f,0,time*35+i*90,0,tex);
            }else if(currentLevel==2){ // carousel
                part(ring,x,.45f,z,3.8f,3.8f,.35f,90,time*20,0,tex);
                part(body,x,2.0f,z,.4f,3.5f,.4f,0,0,0,tex);
                for(int i=0;i<6;i++){float a=(float)(i*Math.PI/3);part(trim,x+(float)Math.cos(a)*2.5f,1.35f,z+(float)Math.sin(a)*2.5f,1.0f,.9f,1.0f,0,time*18+i*60,0,tex);}
            }else if(currentLevel==3){ // toy train
                for(int i=0;i<3;i++){float zz=z-3+i*3;part(body,x,.55f,zz,3.8f,1.0f,2.1f,0,0,0,tex);part(trim,x,1.35f,zz,2.8f,.8f,1.7f,0,0,0,tex);for(float dx:new float[]{-1.1f,1.1f})part(sphereBlack,x+dx,.15f,zz-.9f,.35f,.35f,.35f,0,0,0,whiteTex);}
            }else if(currentLevel==4){ // bubble fountain
                part(body,x,.45f,z,4.0f,.9f,4.0f,0,0,0,tex);part(trim,x,1.8f,z,1.0f,2.6f,1.0f,0,0,0,tex);
                for(int i=0;i<8;i++){float a=(float)(i*Math.PI/4);part(sphereBlue,x+(float)Math.cos(a)*2,2.0f+(float)Math.sin(time*2+i)*.5f,z+(float)Math.sin(a)*2,.34f,.34f,.34f,0,time*30,0,whiteTex);}
            }else if(currentLevel==5){ // seesaw
                part(sphereGold,x,.8f,z,.85f,.85f,.85f,0,0,0,whiteTex);part(body,x,1.35f,z,8,.38f,1.0f,0,0,(float)Math.sin(time*2)*8,tex);
                part(trim,x-3.1f,1.7f,z,1.1f,.6f,1.2f,0,0,0,tex);part(trim,x+3.1f,1.7f,z,1.1f,.6f,1.2f,0,0,0,tex);
            }else if(currentLevel==6){ // zipline
                part(body,x-5,3,z,.45f,6,.45f,0,0,0,tex);part(body,x+5,3,z,.45f,6,.45f,0,0,0,tex);
                part(trim,x,5.7f,z,10,.15f,.15f,0,0,0,tex);part(ring,x,4.6f,z,.7f,.7f,.25f,90,time*40,0,tex);
            }else if(currentLevel==7){ // pinball table
                part(body,x,.75f,z,8,1.5f,10,0,0,0,tex);
                for(float dx:new float[]{-2.3f,0,2.3f})for(float dz:new float[]{-2.3f,2.3f})part(sphereGold,x+dx,1.7f,z+dz,.55f,.55f,.55f,0,time*40,0,tex);
                part(ring,x,1.7f,z,2.4f,2.4f,.3f,90,time*25,0,tex);
            }else if(currentLevel==8){ // balloon station
                part(body,x,.5f,z,2.3f,1.0f,2.3f,0,0,0,tex);part(sphereBlue,x,4.0f+(float)Math.sin(time)*.15f,z,2.5f,3.1f,2.5f,0,0,0,tex);
                part(trim,x,2.25f,z,.18f,2.0f,.18f,0,0,0,tex);
            }else if(currentLevel==9){ // water slide
                for(int i=0;i<6;i++)part(body,x-3+i,1.1f+i*.35f,z-i*.8f,1.35f,.35f,3.0f,0,0,-12,tex);
            }else if(currentLevel==10){ // mini golf
                part(body,x,.25f,z,11,.5f,9,0,0,0,tex);
                for(int i=0;i<3;i++)part(ring,x-3+i*3,.65f,z-1+i*2,.7f,.7f,.18f,90,0,0,tex);
            }else if(currentLevel==11){ // spring maze
                for(int i=0;i<6;i++){float xx=x-4+(i%3)*4,zz=z-3+(i/3)*6;part(trim,xx,.9f,zz,1.3f,1.8f,1.3f,0,time*18+i*30,0,tex);part(sphereGold,xx,1.9f,zz,.55f,.35f,.55f,0,0,0,tex);}
            }else if(currentLevel==12){ // music garden
                for(int i=0;i<6;i++){float xx=x-3+(i%3)*3,zz=z-2+(i/3)*4;part(body,xx,.7f,zz,1.7f,1.4f,1.7f,0,0,0,tex);part(sphereGold,xx,1.55f,zz,.85f,.18f,.85f,0,time*30,0,tex);}
            }else if(currentLevel==13){ // spinning top
                part(ring,x,.4f,z,3.6f,3.6f,.3f,90,time*110,0,tex);part(sphereGold,x,2.3f,z,2.0f,2.8f,2.0f,0,time*65,0,tex);
            }else if(currentLevel==14){ // kite launch
                part(body,x,.8f,z,.45f,1.6f,.45f,0,0,0,tex);part(trim,x,5,z,4.2f,.25f,.25f,0,0,0,tex);
                part(trim,x,5,z,.25f,4.2f,.25f,0,0,0,tex);part(ring,x,5,z,2.0f,2.0f,.2f,90,time*20,0,tex);
            }else if(currentLevel==15){ // photo booth
                part(body,x-3,2.5f,z,.45f,5,.45f,0,0,0,tex);part(body,x+3,2.5f,z,.45f,5,.45f,0,0,0,tex);
                part(trim,x,5,z,6.5f,.5f,.6f,0,0,0,tex);part(sphereGold,x,2.4f,z+1,.65f,.65f,.65f,0,time*20,0,tex);
            }else if(currentLevel==16){ // ring race
                for(int i=0;i<4;i++)part(ring,x-5+i*3.3f,2.4f+i*.25f,z-3-i*2.3f,1.7f,2.2f,.22f,90,0,0,tex);
            }else if(currentLevel==17){ // bowling
                part(body,x,.25f,z,10,.5f,12,0,0,0,tex);
                for(int row=0;row<3;row++)for(int col=0;col<3-row;col++)part(sphereCream,x+(col-(2-row)/2f)*1.5f,1.0f,z-4-row*1.4f,.4f,.9f,.4f,0,0,0,tex);
            }else if(currentLevel==18){ // star projector
                part(body,x,.6f,z,5,1.2f,5,0,0,0,tex);part(trim,x,3,z,.45f,5,.45f,0,0,0,tex);
                for(int i=0;i<8;i++){float a=(float)(i*Math.PI/4);part(sphereGold,x+(float)Math.cos(a)*2.6f,3+(float)Math.sin(time*1.4f+i)*.3f,z+(float)Math.sin(a)*2.6f,.3f,.3f,.3f,0,time*30,0,tex);}
            }else{ // balance beams
                for(int i=0;i<6;i++)part(body,x-5+i*2,.65f+(i%2)*.45f,z,1.8f,1.1f+(i%2)*.9f,1.8f,0,0,0,tex);
            }
        }

        float guideX(){return currentLevel%2==0?8f:-8f;}
        float guideZ(){return -3.0f;}
        void drawGuide(){
            float x=guideX(),z=guideZ(),bob=(float)Math.sin(time*2.1f)*.07f;
            Mesh body=currentLevel%4==0?sphereGreen:currentLevel%4==1?sphereBlue:currentLevel%4==2?sphereGold:sphereBrown;
            part(body,x,.85f+bob,z,.38f,.50f,.32f,0,0,0,whiteTex);
            part(body,x,1.48f+bob,z-.04f,.39f,.39f,.36f,0,0,0,whiteTex);
            part(sphereCream,x,1.36f+bob,z-.34f,.23f,.16f,.08f,0,0,0,whiteTex);
            part(sphereBlack,x-.14f,1.53f+bob,z-.36f,.045f,.055f,.035f,0,0,0,whiteTex);
            part(sphereBlack,x+.14f,1.53f+bob,z-.36f,.045f,.055f,.035f,0,0,0,whiteTex);
            part(body,x-.28f,1.80f+bob,z-.02f,.14f,.18f,.12f,0,0,0,whiteTex);
            part(body,x+.28f,1.80f+bob,z-.02f,.14f,.18f,.12f,0,0,0,whiteTex);
            part(sphereGold,x,1.02f+bob,z-.34f,.25f,.10f,.06f,0,0,0,whiteTex);
            part(body,x+.48f,1.12f+bob,z,.13f,.34f,.13f,(float)Math.sin(time*4)*24f,0,0,whiteTex);
        }
        boolean talkToGuide(){
            float dx=px-guideX(),dz=pz-guideZ();
            if(dx*dx+dz*dz>18.0f)return false;
            hint=NPC[currentLevel]+": "+QUEST_TEXT[currentLevel];
            if(context instanceof MainActivity)((MainActivity)context).showStory();
            return true;
        }
        void drawPortal(){
            if(world==null)return;
            part(ringMesh,world.portalX,world.portalY+1.6f,world.portalZ,2.0f,2.6f,.35f,90,time*18,0,vfxTexture==0?whiteTex:vfxTexture);
            part(sphereBlue,world.portalX,world.portalY+1.6f,world.portalZ,.12f,1.55f,.08f,0,0,0,whiteTex);
            part(sphereGold,world.portalX,world.portalY+.18f,world.portalZ,.9f,.15f,.7f,0,0,0,whiteTex);
        }
        void drawEnemies(){
            for(int i=0;i<5;i++){float ex=(float)Math.sin(time*.6+i*1.3)*5+(i%2==0?8:-8);float ez=pz-10-i*7;float ey=3+(float)Math.sin(time*2+i)*.5f;
                part(sphereGold,ex,ey,ez,.42f,.28f,.30f,0,time*75+i*40,0,whiteTex);
                part(sphereBlack,ex,ey-.05f,ez-.32f,.11f,.10f,.07f,0,0,0,whiteTex);
                part(sphereBlue,ex-.35f,ey+.22f,ez,.35f,.06f,.23f,0,time*90,25,whiteTex);
                part(sphereBlue,ex+.35f,ey+.22f,ez,.35f,.06f,.23f,0,-time*90,-25,whiteTex);
            }
        }
        void drawParticles(){
            for(float[] p:particles)if(p[1]>-10)part(sphereGold,p[0],p[1],p[2],.12f,.12f,.12f,0,time*90,0,vfxTexture==0?whiteTex:vfxTexture);
        }
        Mesh makeSphere(float r,float g,float b){
            MeshBuilder mb=new MeshBuilder();int lat=10,lon=14;
            for(int i=0;i<lat;i++)for(int j=0;j<lon;j++){
                float a0=(float)Math.PI*i/lat,a1=(float)Math.PI*(i+1)/lat;
                float b0=(float)(Math.PI*2*j/lon),b1=(float)(Math.PI*2*(j+1)/lon);
                float[] p00=sph(a0,b0),p01=sph(a0,b1),p10=sph(a1,b0),p11=sph(a1,b1);
                mb.tri(p00,p10,p11,r,g,b,0,0);mb.tri(p00,p11,p01,r,g,b,0,0);
            }
            return new Mesh(mb.array());
        }
        float[] sph(float a,float b){return new float[]{(float)Math.sin(a)*(float)Math.cos(b),(float)Math.cos(a),(float)Math.sin(a)*(float)Math.sin(b)};}
        Mesh makeCube(){MeshBuilder mb=new MeshBuilder();mb.box(0,0,0,1,1,1,1,1);return new Mesh(mb.array());}
        Mesh makeCubeTile(int tile){MeshBuilder mb=new MeshBuilder();mb.box(0,0,0,1,1,1,0,tile);return new Mesh(mb.array());}
        Mesh makeTorusTile(int tile){
            MeshBuilder mb=new MeshBuilder();int n=24,m=8;
            for(int i=0;i<n;i++)for(int j=0;j<m;j++){
                float a0=(float)(i*Math.PI*2/n),a1=(float)((i+1)*Math.PI*2/n);
                float b0=(float)(j*Math.PI*2/m),b1=(float)((j+1)*Math.PI*2/m);
                float[] p00=tor(a0,b0),p01=tor(a0,b1),p10=tor(a1,b0),p11=tor(a1,b1);
                mb.tri(p00,p10,p11,1,.75f,.2f,0,tile);mb.tri(p00,p11,p01,1,.75f,.2f,0,tile);
            }return new Mesh(mb.array());
        }
        Mesh makeTorus(){
            MeshBuilder mb=new MeshBuilder();int n=24,m=8;
            for(int i=0;i<n;i++)for(int j=0;j<m;j++){
                float a0=(float)(i*Math.PI*2/n),a1=(float)((i+1)*Math.PI*2/n);
                float b0=(float)(j*Math.PI*2/m),b1=(float)((j+1)*Math.PI*2/m);
                float[] p00=tor(a0,b0),p01=tor(a0,b1),p10=tor(a1,b0),p11=tor(a1,b1);
                mb.tri(p00,p10,p11,1,.75f,.2f,0,0);mb.tri(p00,p11,p01,1,.75f,.2f,0,0);
            }return new Mesh(mb.array());
        }
        float[] tor(float a,float b){float rr=1f+.12f*(float)Math.cos(b);return new float[]{rr*(float)Math.cos(a),.12f*(float)Math.sin(b),rr*(float)Math.sin(a)};}
        int makeProgram(){
            String vs="attribute vec3 aPos;attribute vec3 aColor;attribute vec2 aUv;attribute float aMat;uniform mat4 uMvp;varying vec3 vColor;varying vec2 vUv;varying float vMat;void main(){vColor=aColor;vUv=aUv;vMat=aMat;gl_Position=uMvp*vec4(aPos,1.0);}";
            String fs="precision mediump float;varying vec3 vColor;varying vec2 vUv;varying float vMat;uniform sampler2D uTex0;uniform sampler2D uTex1;uniform sampler2D uTex2;uniform sampler2D uTex3;uniform sampler2D uTex4;uniform sampler2D uTex5;uniform sampler2D uTex6;uniform sampler2D uTex7;uniform float uTime;void main(){vec4 t;if(vMat<0.5)t=texture2D(uTex0,vUv);else if(vMat<1.5)t=texture2D(uTex1,vUv);else if(vMat<2.5)t=texture2D(uTex2,vUv);else if(vMat<3.5)t=texture2D(uTex3,vUv);else if(vMat<4.5)t=texture2D(uTex4,vUv);else if(vMat<5.5)t=texture2D(uTex5,vUv);else if(vMat<6.5)t=texture2D(uTex6,vUv);else t=texture2D(uTex7,vUv);float light=0.82+0.18*max(0.0,normalize(vec3(0.3,1.0,0.2)).y);gl_FragColor=vec4(t.rgb*vColor*light,t.a);}";
            int v=shader(GLES20.GL_VERTEX_SHADER,vs),f=shader(GLES20.GL_FRAGMENT_SHADER,fs);int p=GLES20.glCreateProgram();GLES20.glAttachShader(p,v);GLES20.glAttachShader(p,f);GLES20.glLinkProgram(p);return p;
        }
        int shader(int type,String src){int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,src);GLES20.glCompileShader(s);return s;}
        int createWhiteTexture(){
            int[] id=new int[1];GLES20.glGenTextures(1,id,0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,id[0]);
            ByteBuffer b=ByteBuffer.allocateDirect(4);b.put(new byte[]{(byte)255,(byte)255,(byte)255,(byte)255}).position(0);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D,0,GLES20.GL_RGBA,1,1,0,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,b);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_NEAREST);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_NEAREST);return id[0];
        }
    }

    static class WorldData {float[][] platforms,coins,water;float spawnX,spawnY,spawnZ,portalX,portalY,portalZ;}
    static class Mesh {
        final FloatBuffer buffer;final int count;
        Mesh(float[] a){count=a.length/9;ByteBuffer b=ByteBuffer.allocateDirect(a.length*4).order(ByteOrder.nativeOrder());buffer=b.asFloatBuffer();buffer.put(a);buffer.position(0);}
    }
    static class MeshBuilder {
        final ArrayList<Float> v=new ArrayList<>();
        void vertex(float x,float y,float z,float r,float g,float b,float u,float vv,float mat){v.add(x);v.add(y);v.add(z);v.add(r);v.add(g);v.add(b);v.add(u);v.add(vv);v.add(mat);}
        void tri(float[] a,float[] b,float[] c,float r,float g,float bl,float mat,float tile){float u=(tile%4)*.25f,vv=(tile/4)*.25f;vertex(a[0],a[1],a[2],r,g,bl,u,vv,mat);vertex(b[0],b[1],b[2],r,g,bl,u+.25f,vv,mat);vertex(c[0],c[1],c[2],r,g,bl,u+.25f,vv+.25f,mat);}
        void box(float x,float y,float z,float w,float h,float d,float mat,float tile){
            float x0=x-w/2,x1=x+w/2,y0=y-h/2,y1=y+h/2,z0=z-d/2,z1=z+d/2;
            float[][] p={{x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}};
            face(p[0],p[1],p[2],p[3],mat,tile);face(p[5],p[4],p[7],p[6],mat,tile);
            face(p[4],p[0],p[3],p[7],mat,tile);face(p[1],p[5],p[6],p[2],mat,tile);
            face(p[3],p[2],p[6],p[7],mat,tile);face(p[4],p[5],p[1],p[0],mat,tile);
        }
        void face(float[] a,float[] b,float[] c,float[] d,float mat,float tile){
            float u=(tile%4)*.25f,vv=(tile/4)*.25f;
            vertex(a[0],a[1],a[2],1,1,1,u,vv,mat);vertex(b[0],b[1],b[2],1,1,1,u+.25f,vv,mat);vertex(c[0],c[1],c[2],1,1,1,u+.25f,vv+.25f,mat);
            vertex(a[0],a[1],a[2],1,1,1,u,vv,mat);vertex(c[0],c[1],c[2],1,1,1,u+.25f,vv+.25f,mat);vertex(d[0],d[1],d[2],1,1,1,u,vv+.25f,mat);
        }
        float[] array(){float[] a=new float[v.size()];for(int i=0;i<a.length;i++)a[i]=v.get(i);return a;}
    }
}
