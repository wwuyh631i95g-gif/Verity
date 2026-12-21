package com.verity.infiniteworld;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
    private static final int PICK_JSON=4107;
    private SharedPreferences prefs;
    private WorldPreview preview;

    private static final String PROMPT =
        "Ты — режиссёр процедурного 2D-путешествия для живых обоев «Бесконечный мир». " +
        "Создай 6–10 визуально непохожих глав. Не повторяй шаблон «дерево-дом-дерево». " +
        "Меняй географию, архитектуру, палитру, рельеф, освещение и настроение. " +
        "Добавляй маленькие истории: человек у остановки смотрит в телефон, ночной рынок, " +
        "поезд на мосту, воздушный корабль, необычный радиосилуэт вдали, портал, фестиваль, " +
        "метеор, маяк, подводный купол, заброшенный парк или странную станцию. " +
        "Соседние главы не должны повторять биом и событие. Учитывай день/ночь и погоду. " +
        "Верни только валидный JSON, без Markdown, по схеме: " +
        "{\"title\":\"Название\",\"chapters\":[" +
        "{\"name\":\"Глава\",\"biome\":\"auto|city|harbor|forest|mountains|coast|cyber|blockland|countryside\"," +
        "\"weather\":\"auto|clear|clouds|fog|rain|snow|storm|hail|wind\"," +
        "\"event\":\"auto|siren|portal|person|airship|festival|comet|none\"," +
        "\"minutes\":5,\"accent\":\"#49D8C8\"}]} " +
        "Используй 1–16 глав и 1–45 минут на главу. Не вставляй программный код, ссылки и изображения.";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("world_settings",MODE_PRIVATE);
        makeScreen();
    }

    private void makeScreen() {
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(18),dp(18),dp(28));
        root.setBackgroundColor(0xff0d1723);
        scroll.addView(root);

        addText(root,"VERITY  /  LIVING WORLDS",11,0xff69d9cc,true);
        addText(root,"Бесконечный мир",28,0xfff1f7f5,true);
        addText(root,"Живые 2D-обои с непрерывным боковым путешествием. Мир меняется сам, пока машина остаётся в кадре.",14,0xffaebfc6,false);

        preview=new WorldPreview(this);
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(255));
        pp.topMargin=dp(16); root.addView(preview,pp);

        Button install=button("УСТАНОВИТЬ ЖИВЫЕ ОБОИ",true);
        addGap(root,install,12,dp(54));
        install.setOnClickListener(v->openWallpaper());

        section(root,"МИР И ДИНАМИКА");
        addText(root,"Маршрут",13,0xffaac0c7,true);
        Spinner spinner=new Spinner(this);
        String[] names={"Автопутешествие","Город","Порт","Лес","Горы","Побережье","Неоновый город","Блочное измерение","Сельская местность"};
        String[] codes={"auto","city","harbor","forest","mountains","coast","cyber","blockland","countryside"};
        spinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));
        int selected=0; String saved=prefs.getString("biome","auto");
        for(int i=0;i<codes.length;i++) if(codes[i].equals(saved)) selected=i;
        spinner.setSelection(selected);
        root.addView(spinner,new LinearLayout.LayoutParams(-1,dp(48)));
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a,View v,int pos,long id) {
                prefs.edit().putString("biome",codes[pos]).apply(); preview.invalidate();
            }
            @Override public void onNothingSelected(AdapterView<?> a) {}
        });

        addSwitch(root,"Смена дня и ночи по времени Минска","night",true);
        addSwitch(root,"Автоматическая погода Минска","weather_auto",true);
        addSwitch(root,"Плавное движение мира и автомобиля","motion",true);
        addSwitch(root,"Высокая детализация (до 30 кадров/с)","quality",true);

        addText(root,"Погода обновляется из Open-Meteo примерно раз в 30 минут. Геолокация не нужна: используется Минск. При отсутствии сети обои продолжают работать автономно.",12,0xff8fa5ad,false);

        section(root,"НЕЙРОСЦЕНАРИСТ");
        addText(root,"Скопируй промпт в любую нейросеть. Попроси её придумать необычное путешествие и вернуть JSON по встроенной схеме, затем импортируй JSON-файл. Приложение безопасно читает только данные сцен и не запускает неизвестный код.",13,0xffc6d6d8,false);
        Button copy=button("СКОПИРОВАТЬ ПРОМПТ ДЛЯ ИИ",false);
        addGap(root,copy,10,dp(50));
        copy.setOnClickListener(v->{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Infinite World AI prompt",PROMPT));
            Toast.makeText(this,"Промпт скопирован",Toast.LENGTH_SHORT).show();
        });
        Button load=button("ИМПОРТИРОВАТЬ JSON-СЦЕНАРИЙ",false);
        addGap(root,load,8,dp(50));
        load.setOnClickListener(v->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json");
            try { startActivityForResult(i,PICK_JSON); }
            catch(Exception e) { i.setType("text/*"); startActivityForResult(i,PICK_JSON); }
        });
        Button reset=button("СБРОСИТЬ СЦЕНАРИЙ И ВЕРНУТЬ ГЕНЕРАЦИЮ",false);
        addGap(root,reset,8,dp(48));
        reset.setOnClickListener(v->{
            prefs.edit().remove("scene_script").remove("script_start").apply();
            preview.invalidate(); Toast.makeText(this,"Включена процедурная генерация",Toast.LENGTH_SHORT).show();
        });

        addText(root,"В версии 1.0 нейросеть не подключена напрямую и API-ключ не встроен. Встроенный генератор создаёт мир локально; ИИ может расширять его через импортируемые сценарии.",12,0xffd2b18c,false);
        addText(root,"Verity • Infinite World 1.0 • Android 8–14",11,0xff6e8790,false);
        setContentView(scroll);
    }

    private void openWallpaper() {
        try {
            Intent i=new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    new ComponentName(this,EndlessWallpaperService.class));
            startActivity(i);
        } catch(Exception e) {
            try { startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); }
            catch(Exception ignored) { Toast.makeText(this,"Не удалось открыть выбор обоев Android",Toast.LENGTH_LONG).show(); }
        }
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=PICK_JSON||resultCode!=RESULT_OK||data==null||data.getData()==null) return;
        try(InputStream in=getContentResolver().openInputStream(data.getData())) {
            if(in==null) throw new IllegalStateException();
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[4096]; int n,total=0;
            while((n=in.read(buf))!=-1) { total+=n; if(total>128*1024) throw new IllegalArgumentException(); out.write(buf,0,n); }
            String json=new String(out.toByteArray(),StandardCharsets.UTF_8);
            SceneScript s=SceneScript.parse(json);
            prefs.edit().putString("scene_script",json).putLong("script_start",System.currentTimeMillis()).apply();
            preview.invalidate();
            Toast.makeText(this,"Сценарий «"+s.title+"» загружен: "+s.chapters.size()+" глав",Toast.LENGTH_LONG).show();
        } catch(Exception e) {
            Toast.makeText(this,"JSON не подходит. Проверь chapters, biome, weather и event.",Toast.LENGTH_LONG).show();
        }
    }

    private void addSwitch(LinearLayout root,String caption,String key,boolean def) {
        Switch sw=new Switch(this); sw.setText(caption); sw.setTextSize(14);
        sw.setTextColor(0xffd9e5e5); sw.setPadding(0,dp(7),0,dp(7));
        sw.setChecked(prefs.getBoolean(key,def));
        sw.setOnCheckedChangeListener((b,on)->{ prefs.edit().putBoolean(key,on).apply(); preview.invalidate(); });
        root.addView(sw,new LinearLayout.LayoutParams(-1,-2));
    }

    private void section(LinearLayout root,String s) {
        addGap(root,text(s,13,0xff69d9cc,true),22,-2);
    }
    private void addText(LinearLayout root,String value,int size,int color,boolean bold) {
        TextView t=text(value,size,color,bold);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(5); root.addView(t,lp);
    }
    private TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    private Button button(String value,boolean primary) {
        Button b=new Button(this); b.setText(value); b.setTextSize(12); b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD); b.setTextColor(primary?0xff082129:0xffd9e9e6);
        GradientDrawable bg=new GradientDrawable(primary?GradientDrawable.Orientation.LEFT_RIGHT:GradientDrawable.Orientation.TOP_BOTTOM,
                primary?new int[]{0xff16878a,0xff55d5bd}:new int[]{0xff1a3040,0xff172838});
        bg.setCornerRadius(dp(14)); if(!primary) bg.setStroke(dp(1),0xff385664);
        b.setBackground(bg); return b;
    }
    private void addGap(LinearLayout root,View view,int margin,int height) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height);
        lp.topMargin=dp(margin); root.addView(view,lp);
    }
    private int dp(float x) { return (int)(x*getResources().getDisplayMetrics().density+.5f); }

    private final class WorldPreview extends View {
        private final WorldRenderer renderer;
        WorldPreview(MainActivity c) { super(c); renderer=new WorldRenderer(c); setLayerType(View.LAYER_TYPE_SOFTWARE,null); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c); renderer.reloadSettings();
            renderer.draw(c,getWidth(),getHeight(),System.currentTimeMillis());
            postInvalidateDelayed(45);
        }
    }
}
