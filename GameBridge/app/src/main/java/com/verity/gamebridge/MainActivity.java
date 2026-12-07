package com.verity.gamebridge;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class MainActivity extends Activity {
    private static final int PICK_FILE=4101;
    private static final int BG=Color.rgb(12,17,29), PANEL=Color.rgb(24,32,49);
    private static final int ACCENT=Color.rgb(87,220,190), TXT=Color.rgb(240,245,250), MUTED=Color.rgb(160,174,193);
    private TextView selectedLabel;
    private LinearLayout reportArea;
    private String selectedTarget="Авто · Android "+Build.VERSION.SDK_INT+" · "+Build.SUPPORTED_ABIS[0];
    private Analysis current;
    private Uri currentSourceUri;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);
        LinearLayout page=new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18),dp(18),dp(18),dp(30));
        page.setBackgroundColor(BG);
        scroll.addView(page);
        setContentView(scroll);

        TextView brand=label("VERITY  /  PORTABLE LAB",11,ACCENT,true);
        brand.setLetterSpacing(.13f); page.addView(brand);
        TextView title=label("GameBridge",34,TXT,true);
        title.setPadding(0,dp(7),0,0); page.addView(title);
        TextView sub=label("Мастер анализа и переноса игр на Android",14,MUTED,false);
        sub.setPadding(0,dp(3),0,dp(16)); page.addView(sub);

        LinearLayout device=card();
        device.addView(label("ТЕКУЩЕЕ УСТРОЙСТВО",10,ACCENT,true));
        TextView deviceInfo=label(Build.MANUFACTURER+" "+Build.MODEL+" · Android "+Build.VERSION.RELEASE+
                " (API "+Build.VERSION.SDK_INT+")\nАрхитектура: "+String.join(", ",Build.SUPPORTED_ABIS),13,TXT,false);
        deviceInfo.setPadding(0,dp(7),0,0); device.addView(deviceInfo); page.addView(device);

        heading(page,"1. Добавь игру или проект");
        LinearLayout importCard=card();
        importCard.addView(label("APK · ZIP · IPA · JAR · EXE · ROM · архивы исходников",13,MUTED,false));
        Button pick=action("＋   Выбрать файл проекта");
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(52)); pp.topMargin=dp(12);
        importCard.addView(pick,pp);
        selectedLabel=label("Пока ничего не выбрано",12,MUTED,false);
        selectedLabel.setPadding(0,dp(10),0,0); importCard.addView(selectedLabel);
        pick.setOnClickListener(v->chooseFile()); page.addView(importCard);

        heading(page,"2. Целевое устройство");
        LinearLayout targetCard=card();
        Spinner target=new Spinner(this);
        String[] targets={
            "Авто · Android "+Build.VERSION.SDK_INT+" · "+Build.SUPPORTED_ABIS[0],
            "Android 14+ · ARM64","Android 12–13 · ARM64",
            "Android 8–11 · ARM / ARM64","Универсальная проверка проекта"
        };
        target.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,targets));
        target.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){selectedTarget=targets[pos];}
            @Override public void onNothingSelected(android.widget.AdapterView<?> p){}
        });
        targetCard.addView(target);
        TextView note=label("Цель меняет рекомендации. Подмена номера Android не превращает несовместимый код в совместимый.",11,MUTED,false);
        note.setPadding(0,dp(8),0,0); targetCard.addView(note); page.addView(targetCard);

        heading(page,"3. Инструменты");
        LinearLayout tools=card();
        tool(tools,"🔎  Анализ проекта","Формат, структура, движок, архитектура и ограничения.");
        tool(tools,"🎮  HTML5-предпросмотр","Запуск ZIP-игр с index.html и экранными кнопками.");
        tool(tools,"🧠  AI-помощник","Необязательная диагностика через совместимый HTTPS API.");
        tool(tools,"📦  Экспорт в APK","Для каждой платформы нужны отдельные модули порта или эмуляторы.");
        page.addView(tools);

        reportArea=new LinearLayout(this);
        reportArea.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2); rp.topMargin=dp(14);
        page.addView(reportArea,rp);
        TextView footer=label("GAMEBRIDGE 1.0  ·  VERITY PROJECT",10,MUTED,true);
        footer.setGravity(Gravity.CENTER); footer.setPadding(0,dp(24),0,0); page.addView(footer);
    }

    private void heading(LinearLayout parent,String text){
        TextView h=label(text,19,TXT,true); h.setPadding(0,dp(20),0,dp(9)); parent.addView(h);
    }
    private void tool(LinearLayout parent,String title,String desc){
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0,dp(8),0,dp(8)); row.addView(label(title,14,TXT,true));
        TextView d=label(desc,11,MUTED,false); d.setPadding(0,dp(3),0,0); row.addView(d); parent.addView(row);
    }
    private void chooseFile(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*"); startActivityForResult(i,PICK_FILE);
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=PICK_FILE||resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData(); currentSourceUri=uri; String name=getName(uri); selectedLabel.setText("Импортирую: "+name);
        new Thread(()->{
            try{
                File inbox=new File(getCacheDir(),"imports");
                if(!inbox.exists()&&!inbox.mkdirs())throw new Exception("Не удалось создать временную папку");
                String safe=name.replaceAll("[^A-Za-z0-9._-]","_");
                if(safe.isEmpty())safe="game-file.bin";
                File copy=new File(inbox,System.currentTimeMillis()+"_"+safe);
                try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(copy)){
                    if(in==null)throw new Exception("Файл недоступен");
                    byte[] buf=new byte[16384]; long total=0; int n;
                    while((n=in.read(buf))!=-1){total+=n;if(total>600L*1024L*1024L)throw new Exception("Размер больше лимита 600 МБ");out.write(buf,0,n);}
                }
                Analysis a=inspect(copy,name);
                runOnUiThread(()->showAnalysis(a));
            }catch(Exception e){runOnUiThread(()->{selectedLabel.setText("Ошибка импорта");message("Не удалось прочитать файл",e.getMessage());});}
        }).start();
    }
    private String getName(Uri uri){
        String name="game-file";
        try(Cursor c=getContentResolver().query(uri,null,null,null,null)){
            if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(ix>=0)name=c.getString(ix);}
        }catch(Exception ignored){}
        return name;
    }

    private Analysis inspect(File file,String displayName){
        Analysis a=new Analysis(); a.file=file;a.name=displayName;
        String lower=displayName.toLowerCase(Locale.ROOT);
        String ext=lower.contains(".")?lower.substring(lower.lastIndexOf('.')+1):"";
        a.type="Неизвестный формат";a.summary="Файл принят. Определяем возможный способ переноса.";
        a.findings.add("Размер: "+size(file.length()));
        a.findings.add("Целевое устройство: "+selectedTarget);
        if(ext.equals("apk")){
            a.type="Android APK";a.summary="Готовый Android-пакет. Проверяем его метаданные и архитектуры.";inspectApk(a);
        }else if(ext.equals("ipa")){
            a.type="iOS-приложение (IPA)";
            a.summary="IPA содержит приложение для iOS. Его бинарник нельзя превратить в Android APK одной заменой расширения.";
            a.findings.add("Нужен исходный код и сборка под Android либо отдельная совместимая среда.");inspectArchive(a);
        }else if(ext.equals("jar")){
            a.type="Java / Java ME JAR";a.summary="JAR может быть Java-программой или игрой для старого телефона.";
            a.findings.add("Для Java ME часто нужны эмулятор, адаптация клавиатуры, экрана и звука.");inspectArchive(a);
        }else if(ext.equals("exe")||ext.equals("msi")||ext.equals("appx")||ext.equals("dll")){
            a.type="Windows-программа / игра";
            a.summary="Файл рассчитан на Windows. Для Android нужны исходники, порт движка или отдельная среда совместимости.";
        }else if(isRom(ext)){
            a.type="Образ игры / ROM";
            a.summary="Похоже на файл игры для консоли или ретро-платформы. ROM сам по себе не является APK.";
            a.findings.add("Для APK нужен совместимый эмуляторный модуль и законно полученный файл игры.");
        }else if(ext.equals("zip")||ext.equals("7z")||ext.equals("rar")){
            a.type="Архив проекта";a.summary="Изучаем структуру архива, чтобы найти движок и способ экспорта.";inspectArchive(a);
        }else if(ext.equals("aab")){
            a.type="Android App Bundle (AAB)";a.summary="AAB — формат публикации Android, не готовый APK. Его можно собрать в APK-набор инструментом bundletool.";
        }else{
            a.type="Файл проекта / игры";a.summary="Формат не распознан однозначно. AI-помощник может разобрать результаты анализа.";inspectArchive(a);
        }
        a.findings.add("GameBridge 1.0 · Android "+Build.VERSION.SDK_INT);
        return a;
    }
    private void inspectApk(Analysis a){
        try{
            PackageInfo p=getPackageManager().getPackageArchiveInfo(a.file.getAbsolutePath(),PackageManager.GET_META_DATA);
            if(p==null){a.findings.add("Манифест APK не прочитан: файл повреждён или имеет неподдерживаемый формат.");return;}
            if(p.applicationInfo!=null){
                int min=p.applicationInfo.minSdkVersion,target=p.applicationInfo.targetSdkVersion;
                long version=Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;
                a.findings.add("Пакет: "+p.packageName);
                a.findings.add("Версия: "+p.versionName+" (code "+version+")");
                a.findings.add("Минимальный Android (minSdk): "+min);
                a.findings.add("Целевой Android (targetSdk): "+target);
                if(min>Build.VERSION.SDK_INT)a.findings.add("⚠ minSdk выше API этого телефона: простой подменой манифеста совместимость не гарантируется.");
                else a.findings.add("✓ minSdk не выше API этого телефона.");
                if(target<26)a.findings.add("Старый targetSdk: на новых Android возможны изменения поведения и ограничения.");
                else if(target<Build.VERSION.SDK_INT)a.findings.add("targetSdk ниже версии телефона. Это не обязательно мешает установке.");
            }
            ArrayList<String> abis=new ArrayList<>();
            try(ZipFile z=new ZipFile(a.file)){
                Enumeration<? extends ZipEntry> it=z.entries();
                while(it.hasMoreElements()){
                    String n=it.nextElement().getName();
                    if(n.startsWith("lib/")&&n.endsWith(".so")){
                        String[] parts=n.split("/");if(parts.length>2&&!abis.contains(parts[1]))abis.add(parts[1]);
                    }
                }
            }
            a.findings.add(abis.isEmpty()?"Нативные библиотеки не обнаружены (возможно, чистый Java/Kotlin APK).":"Архитектуры APK: "+String.join(", ",abis));
        }catch(Exception e){a.findings.add("Ошибка чтения APK: "+e.getMessage());}
    }
    private void inspectArchive(Analysis a){
        String fn=a.file.getName().toLowerCase(Locale.ROOT);
        if(!(fn.endsWith(".zip")||fn.endsWith(".jar")||fn.endsWith(".ipa")))return;
        boolean html=false,android=false,ios=false,unity=false,godot=false,windows=false;
        int count=0;ArrayList<String> samples=new ArrayList<>();
        try(ZipFile z=new ZipFile(a.file)){
            Enumeration<? extends ZipEntry> it=z.entries();
            while(it.hasMoreElements()&&count<30000){
                ZipEntry e=it.nextElement();if(e.isDirectory())continue;count++;
                String n=e.getName().toLowerCase(Locale.ROOT);
                if(n.equals("index.html")||n.endsWith("/index.html"))html=true;
                if(n.endsWith("androidmanifest.xml")||n.endsWith("settings.gradle")||n.endsWith("settings.gradle.kts"))android=true;
                if(n.contains("payload/")&&n.endsWith(".app/info.plist"))ios=true;
                if(n.endsWith(".unity3d")||n.endsWith(".asmdef")||n.contains("unityprojectsettings"))unity=true;
                if(n.endsWith("project.godot")||n.endsWith(".pck"))godot=true;
                if(n.endsWith(".exe")||n.endsWith(".dll"))windows=true;
                if(samples.size()<7&&(n.endsWith(".js")||n.endsWith(".godot")||n.endsWith(".uproject")||
                   n.endsWith(".csproj")||n.endsWith(".java")||n.endsWith(".kt")||n.endsWith(".swift")||
                   n.endsWith(".nes")||n.endsWith(".gba")||n.endsWith(".so")))samples.add(e.getName());
            }
            a.findings.add("Файлов в архиве (просмотрено): "+count);
            if(html){a.canPreview=true;a.findings.add("✓ Найден index.html: можно открыть HTML5-проект во встроенном WebView с экранными кнопками.");}
            if(android)a.findings.add("Найдены признаки Android-проекта/манифеста. Для APK нужна сборка Android SDK и проверка зависимостей.");
            if(ios)a.findings.add("Найдены элементы iOS-проекта. Для Android всё равно требуется портирование исходного кода.");
            if(unity)a.findings.add("Похоже на Unity-проект/ресурсы. Нужен экспорт Unity-проекта под Android.");
            if(godot)a.findings.add("Похоже на проект Godot. Для Android нужен экспорт подходящей версией Godot.");
            if(windows)a.findings.add("Найдены Windows-бинарники. Их нельзя напрямую встроить в обычный Android APK.");
            if(!samples.isEmpty())a.findings.add("Примеры файлов: "+String.join(", ",samples));
            if(!html&&!android&&!ios&&!unity&&!godot&&!windows)a.findings.add("Явные признаки поддерживаемого проекта не найдены.");
        }catch(Exception e){a.findings.add("Архив не прочитан: "+e.getMessage());}
    }
    private boolean isRom(String x){
        return Arrays.asList("nes","gb","gbc","gba","sfc","smc","n64","z64","nds","3ds","iso","chd","cue","bin","pbp").contains(x);
    }

    private void showAnalysis(Analysis a){
        current=a;selectedLabel.setText(a.name+" · "+size(a.file.length()));reportArea.removeAllViews();
        LinearLayout result=card();result.addView(label("АНАЛИЗ ГОТОВ",10,ACCENT,true));
        TextView type=label(a.type,20,TXT,true);type.setPadding(0,dp(7),0,dp(4));result.addView(type);
        result.addView(label(a.summary,12,MUTED,false));
        for(String line:a.findings){TextView item=label("• "+line,12,TXT,false);item.setPadding(0,dp(8),0,0);result.addView(item);}
        Button ai=action("🧠  Разобрать отчёт нейросетью");
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.topMargin=dp(15);
        result.addView(ai,p);ai.setOnClickListener(v->showAiDialog());
        if(a.canPreview){
            Button preview=action("▶  Открыть HTML5-игру с кнопками");
            LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,dp(48));q.topMargin=dp(9);
            result.addView(preview,q);preview.setOnClickListener(v->openPreview(a));
        }
        if(a.type.equals("Java / Java ME JAR")){
            Button j2me=action("🎮  Запустить JAR в J2ME Loader");
            LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,dp(48));q.topMargin=dp(9);
            result.addView(j2me,q);j2me.setOnClickListener(v->openInJ2meLoader());
            TextView j2meNote=label("Игра запускается в отдельной совместимой среде J2ME Loader. Это запуск, а не создание отдельного APK-файла игры.",11,MUTED,false);
            j2meNote.setPadding(0,dp(7),0,0);result.addView(j2meNote);
        }
        TextView limits=label("Важно: первая версия умеет анализировать проекты и запускать HTML5-превью. Перенос Windows/iOS/консольных бинарников в самостоятельный APK требует отдельного runtime или исходного кода; простая упаковка файла не создаёт совместимость.",11,MUTED,false);
        limits.setPadding(0,dp(14),0,0);result.addView(limits);reportArea.addView(result);
    }

    private void openPreview(Analysis a){
        try{
            File dest=new File(getFilesDir(),"html_game_preview");deleteTree(dest);
            if(!dest.mkdirs()&&!dest.isDirectory())throw new Exception("Не удалось создать папку");
            String root=dest.getCanonicalPath()+File.separator;File index=null;long total=0;int files=0;
            try(ZipFile z=new ZipFile(a.file)){
                Enumeration<? extends ZipEntry> it=z.entries();
                while(it.hasMoreElements()){
                    ZipEntry e=it.nextElement();File out=new File(dest,e.getName());
                    if(!out.getCanonicalPath().startsWith(root))continue;
                    if(e.isDirectory()){out.mkdirs();continue;}
                    if(++files>12000)throw new Exception("Слишком много файлов в архиве");
                    File parent=out.getParentFile();if(parent!=null)parent.mkdirs();
                    try(InputStream in=z.getInputStream(e);FileOutputStream stream=new FileOutputStream(out)){
                        byte[] b=new byte[8192];int n;
                        while((n=in.read(b))!=-1){total+=n;if(total>180L*1024L*1024L)throw new Exception("Распакованный проект больше 180 МБ");stream.write(b,0,n);}
                    }
                    if(index==null&&out.getName().equalsIgnoreCase("index.html"))index=out;
                }
            }
            if(index==null)throw new Exception("index.html не найден");
            Intent i=new Intent(this,GamePreviewActivity.class);i.putExtra("index_path",index.getAbsolutePath());startActivity(i);
        }catch(Exception e){message("Не удалось открыть игру",e.getMessage());}
    }
    private void deleteTree(File f){
        if(f==null||!f.exists())return;
        if(f.isDirectory()){File[] children=f.listFiles();if(children!=null)for(File c:children)deleteTree(c);}
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    private void openInJ2meLoader(){
        if(currentSourceUri==null){
            message("Нет исходного файла","Выбери JAR-файл повторно.");
            return;
        }
        try{
            Intent i=new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(currentSourceUri,"application/java-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        }catch(android.content.ActivityNotFoundException e){
            message("J2ME Loader не найден","Для запуска Java ME-игр нужна совместимая среда J2ME Loader. В GameBridge пока нет встроенного J2ME runtime, поэтому отдельный APK этой игры ещё не создаётся.");
        }catch(Exception e){
            message("Не удалось открыть JAR",e.getMessage());
        }
    }

    private void showAiDialog(){
        if(current==null)return;
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18),dp(8),dp(18),dp(4));
        EditText endpoint=field("HTTPS API endpoint","https://api.openai.com/v1/chat/completions");
        EditText model=field("Модель","gpt-4o-mini");
        EditText key=field("API-ключ (не сохраняется)","");
        key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(endpoint);box.addView(model);box.addView(key);
        new AlertDialog.Builder(this).setTitle("AI-помощник")
            .setMessage("Ключ используется только для этого запроса и не сохраняется. Вводи ключ только от доверенного HTTPS-провайдера.")
            .setView(box).setNegativeButton("Отмена",null)
            .setPositiveButton("Анализировать",(d,w)->runAi(endpoint.getText().toString().trim(),model.getText().toString().trim(),key.getText().toString().trim()))
            .show();
    }
    private EditText field(String hint,String value){
        EditText e=new EditText(this);e.setSingleLine(true);e.setText(value);e.setHint(hint);e.setTextSize(13);
        e.setPadding(dp(10),dp(7),dp(10),dp(7));e.setTextColor(TXT);e.setHintTextColor(MUTED);
        e.setBackgroundColor(0xFF1F2A3E);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.topMargin=dp(8);e.setLayoutParams(p);return e;
    }
    private void runAi(String endpoint,String model,String key){
        if(!endpoint.startsWith("https://")||key.length()<8||model.isEmpty()){
            message("Проверь настройки","Нужны HTTPS endpoint, название модели и API-ключ.");return;
        }
        Toast.makeText(this,"AI анализирует отчёт…",Toast.LENGTH_LONG).show();
        new Thread(()->{
            HttpURLConnection c=null;
            try{
                c=(HttpURLConnection)new URL(endpoint).openConnection();c.setRequestMethod("POST");
                c.setConnectTimeout(15000);c.setReadTimeout(45000);c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");
                c.setRequestProperty("Authorization","Bearer "+key);
                String prompt="Ты помощник по легальному переносу игр на Android. Используй только эти метаданные. "+
                    "Объясни, что известно, какие исходники/движок/эмулятор нужны, возможные проблемы API и следующие шаги. "+
                    "Не обещай автоматическую конвертацию произвольных бинарников и не предлагай обход DRM. Отвечай по-русски.\n"+
                    "Цель: "+selectedTarget+"\nТип: "+current.type+"\nФайл: "+current.name+"\n"+
                    current.summary+"\n"+String.join("\n",current.findings);
                JSONObject m=new JSONObject();m.put("role","user");m.put("content",prompt);
                JSONArray messages=new JSONArray();messages.put(m);
                JSONObject body=new JSONObject();body.put("model",model);body.put("messages",messages);body.put("temperature",0.2);
                try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
                int status=c.getResponseCode();
                InputStream stream=(status>=200&&status<300)?c.getInputStream():c.getErrorStream();
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                if(stream!=null)try(InputStream in=stream){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)bytes.write(b,0,n);}
                String raw=new String(bytes.toByteArray(),StandardCharsets.UTF_8);
                if(status<200||status>=300)throw new Exception("HTTP "+status+": "+raw.substring(0,Math.min(600,raw.length())));
                String answer=new JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                runOnUiThread(()->message("Совет AI",answer));
            }catch(Exception e){runOnUiThread(()->message("AI не ответил",e.getMessage()));}
            finally{if(c!=null)c.disconnect();}
        }).start();
    }

    private LinearLayout card(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(15),dp(15),dp(15),dp(15));
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(PANEL);d.setCornerRadius(dp(17));box.setBackground(d);return box;
    }
    private Button action(String s){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);
        b.setTextColor(Color.rgb(7,25,28));b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(ACCENT);d.setCornerRadius(dp(13));b.setBackground(d);return b;
    }
    private TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private String size(long n){
        if(n<1024)return n+" Б";
        if(n<1024*1024)return String.format(Locale.US,"%.1f КБ",n/1024.0);
        return String.format(Locale.US,"%.1f МБ",n/(1024.0*1024.0));
    }
    private void message(String title,String body){
        new AlertDialog.Builder(this).setTitle(title).setMessage(body==null?"Неизвестная ошибка":body).setPositiveButton("ОК",null).show();
    }
    private static class Analysis{
        File file;String name,type,summary;boolean canPreview;ArrayList<String> findings=new ArrayList<>();
    }
}
