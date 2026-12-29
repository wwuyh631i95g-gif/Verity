package com.verity.infinitecraft.offline;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;

public class MainActivity extends Activity {
    private static final String STATE_PREFS = "infinite_craft_offline_state";
    final ArrayList<CraftNode> nodes = new ArrayList<>();
    final LinkedHashMap<String,CraftItem> inventory = new LinkedHashMap<>();

    private long nextId=1;
    private String pendingPlacement=null;
    private long pendingCombineId=-1;
    private boolean busy=false;
    private boolean worldMode=false;

    private LinearLayout root, shelf;
    private TextView statusView, craftTab, worldTab;
    private BoardView board;
    private final Handler handler=new Handler();
    private final Runnable animationTick=new Runnable() {
        @Override public void run() {
            if(board!=null&&!isFinishing()) {
                board.invalidate();
                handler.postDelayed(this,180);
            }
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Window window=getWindow();
        window.setStatusBarColor(0xff101a26);
        window.setNavigationBarColor(0xff101a26);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        restoreState();
        ensureStarterItems();
        buildInterface();
        refreshShelf();
        refreshBoard();
        updateStatus("Офлайн-режим: выбирай слово, размещай его и соединяй с другим.");
    }

    @Override protected void onResume() {
        super.onResume();
        handler.postDelayed(animationTick,180);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(animationTick);
        saveState();
    }

    private int dp(float v) {
        return (int)(v*getResources().getDisplayMetrics().density+.5f);
    }

    private void buildInterface() {
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12),dp(8),dp(12),dp(8));
        root.setBackgroundColor(0xff101a26);
        setContentView(root);

        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=label("VERITY · INFINITECRAFT",17,Color.WHITE,true);
        TextView subtitle=label("ПОЛНОСТЬЮ ОФЛАЙН · СЛОВАРЬ + РЕЦЕПТЫ",9,0xff8fa9bd,true);
        LinearLayout titleGroup=new LinearLayout(this);
        titleGroup.setOrientation(LinearLayout.VERTICAL);
        titleGroup.addView(title);
        titleGroup.addView(subtitle);
        header.addView(titleGroup,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(button("МИРЫ",0xff30485d,v->showWorldMenu()));
        header.addView(space(dp(6),1));
        header.addView(button("СЛОВАРЬ",0xff355c69,v->showDictionary()));
        root.addView(header);

        LinearLayout tabs=new LinearLayout(this);
        tabs.setPadding(0,dp(9),0,dp(4));
        craftTab=button("🧪  КРАФТ",0xff396a7b,v->setWorldMode(false));
        worldTab=button("🌍  МИР",0xff26394c,v->setWorldMode(true));
        tabs.addView(craftTab,new LinearLayout.LayoutParams(0,dp(40),1));
        tabs.addView(space(dp(7),1));
        tabs.addView(worldTab,new LinearLayout.LayoutParams(0,dp(40),1));
        root.addView(tabs);

        statusView=label("",11,0xffc3d4e1,false);
        statusView.setMinHeight(dp(35));
        statusView.setGravity(Gravity.CENTER_VERTICAL);
        statusView.setPadding(dp(4),0,dp(4),0);
        root.addView(statusView);

        board=new BoardView(this,this);
        LinearLayout.LayoutParams boardLp=new LinearLayout.LayoutParams(-1,0,1);
        boardLp.topMargin=dp(3);
        boardLp.bottomMargin=dp(7);
        root.addView(board,boardLp);

        TextView shelfTitle=label("ОТКРЫТЫЕ СЛОВА · КОСНИСЬ ДЛЯ ВЫБОРА",10,0xff8fa9bd,true);
        shelfTitle.setPadding(dp(4),dp(4),0,dp(5));
        root.addView(shelfTitle);
        HorizontalScrollView hs=new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        shelf=new LinearLayout(this);
        shelf.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(shelf);
        root.addView(hs,new LinearLayout.LayoutParams(-1,dp(47)));

        LinearLayout actions=new LinearLayout(this);
        actions.setPadding(0,dp(8),0,0);
        actions.addView(button("＋ СВОЁ СЛОВО",0xff315f55,v->showCustomWord()),
                new LinearLayout.LayoutParams(0,dp(39),1));
        actions.addView(space(dp(7),1));
        actions.addView(button("СБРОС",0xff61424d,v->confirmReset()),
                new LinearLayout.LayoutParams(dp(96),dp(39)));
        root.addView(actions);
    }

    private TextView label(String text,int size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(text); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        return t;
    }

    private TextView button(String text,int color,View.OnClickListener listener) {
        TextView b=label(text,11,Color.WHITE,true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(10),0,dp(10),0);
        b.setBackground(background(color));
        b.setOnClickListener(listener);
        return b;
    }

    private GradientDrawable background(int color) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color); bg.setCornerRadius(dp(13));
        bg.setStroke(dp(1),0x445c7c97);
        return bg;
    }

    private View space(int width,int height) {
        View v=new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(width,height));
        return v;
    }

    private void setWorldMode(boolean enabled) {
        worldMode=enabled;
        craftTab.setBackground(background(enabled?0xff26394c:0xff396a7b));
        worldTab.setBackground(background(enabled?0xff396a7b:0xff26394c));
        board.setWorldMode(enabled);
        board.setSelected(pendingCombineId);
        updateStatus(enabled
                ?"Один и тот же мир: слова заменены простыми 2D-моделями с анимацией."
                :"Перетаскивай слова по полю или выбери два касаниями для крафта.");
    }

    private void ensureStarterItems() {
        addItemIfMissing("Вода","Первая стихия.");
        addItemIfMissing("Огонь","Первая стихия.");
        addItemIfMissing("Земля","Первая стихия.");
        addItemIfMissing("Воздух","Первая стихия.");
        addItemIfMissing("Жизнь","Начало живого мира.");
        addItemIfMissing("Человек","Житель мира.");
        if(nodes.isEmpty()) {
            nodes.add(new CraftNode(nextId++,"Вода",.22f,.30f));
            nodes.add(new CraftNode(nextId++,"Огонь",.76f,.30f));
            nodes.add(new CraftNode(nextId++,"Земля",.22f,.69f));
            nodes.add(new CraftNode(nextId++,"Воздух",.76f,.69f));
        }
    }

    private void addItemIfMissing(String name,String description) {
        if(!inventory.containsKey(name)) inventory.put(name,new CraftItem(name,description));
    }

    private void refreshShelf() {
        if(shelf==null) return;
        shelf.removeAllViews();
        for(String name:inventory.keySet()) {
            CraftItem item=inventory.get(name);
            TextView chip=label(name,12,Color.WHITE,true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12),0,dp(12),0);
            GradientDrawable bg=background(0xff24384a);
            if(item!=null) bg.setStroke(dp(1),item.color);
            chip.setBackground(bg);
            chip.setOnClickListener(v->{
                pendingPlacement=name;
                pendingCombineId=-1;
                board.setSelected(-1);
                updateStatus("Выбрано «"+name+"». Коснись места на карте, чтобы поставить.");
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(37));
            lp.rightMargin=dp(7);
            shelf.addView(chip,lp);
        }
    }

    void onEmptyBoardTap(float x,float y) {
        if(pendingPlacement!=null) {
            String name=pendingPlacement;
            addNode(name,x,y);
            pendingPlacement=null;
            updateStatus("Размещено: "+name+". Можно соединять с другими словами.");
        } else {
            pendingCombineId=-1;
            board.setSelected(-1);
            updateStatus("Выбери слово внизу или коснись существующего объекта.");
        }
    }

    void onNodeTapped(CraftNode node) {
        if(busy) return;
        pendingPlacement=null;
        if(pendingCombineId==-1) {
            pendingCombineId=node.id;
            board.setSelected(node.id);
            updateStatus("Выбрано «"+node.itemName+"». Теперь коснись второго элемента.");
            return;
        }
        if(pendingCombineId==node.id) {
            pendingCombineId=-1; board.setSelected(-1);
            updateStatus("Выбор отменён.");
            return;
        }
        CraftNode first=findNode(pendingCombineId);
        pendingCombineId=-1; board.setSelected(-1);
        if(first!=null) combineNodes(first,node);
    }

    void onNodeMoved() {
        pendingCombineId=-1;
        board.setSelected(-1);
        saveState();
        updateStatus("Положение сохранено и одинаково в обоих режимах.");
    }

    void combineNodes(CraftNode first,CraftNode second) {
        if(first==null||second==null||first.id==second.id||busy) return;
        CraftItem a=inventory.get(first.itemName), b=inventory.get(second.itemName);
        if(a==null||b==null) return;
        busy=true;
        pendingCombineId=-1; pendingPlacement=null; board.setSelected(-1);
        updateStatus("Офлайн-рецепт: "+a.name+" + "+b.name+"…");
        CraftItem result=RecipeEngine.combine(a,b);
        inventory.put(result.name,result);
        float x=(first.x+second.x)/2f;
        float y=(first.y+second.y)/2f+.13f;
        if(y>.88f) y=Math.max(.12f,y-.26f);
        nodes.add(new CraftNode(nextId++,result.name,x,y));
        busy=false;
        refreshShelf(); refreshBoard(); saveState();
        updateStatus("ОТКРЫТИЕ: "+result.name+". "+result.description);
    }

    private CraftNode findNode(long id) {
        for(CraftNode node:nodes) if(node.id==id) return node;
        return null;
    }

    private void addNode(String name,float x,float y) {
        if(!inventory.containsKey(name)) addItemIfMissing(name,"Слово из полного словаря.");
        nodes.add(new CraftNode(nextId++,name,x,y));
        refreshBoard(); saveState();
    }

    private void refreshBoard() {
        if(board!=null) board.invalidate();
    }

    private void updateStatus(String message) {
        if(statusView!=null) statusView.setText(message);
    }

    private void showCustomWord() {
        EditText input=new EditText(this);
        input.setSingleLine(true);
        input.setHint("Например: Камень, Зевс, ТикТок");
        new AlertDialog.Builder(this).setTitle("Добавить слово")
                .setMessage("Новое слово можно разместить на карте и смешивать с любым другим.")
                .setView(input)
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Добавить",(d,w)->{
                    String name=input.getText().toString().trim();
                    if(name.isEmpty()) return;
                    addItemIfMissing(name,"Пользовательское слово.");
                    refreshShelf();
                    pendingPlacement=name;
                    updateStatus("Добавлено «"+name+"». Коснись карты для размещения.");
                }).show();
    }

    private void showDictionary() {
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16),dp(8),dp(16),dp(8));
        EditText query=new EditText(this);
        query.setSingleLine(true);
        query.setTextColor(Color.WHITE);
        query.setHintTextColor(0xff93a9bc);
        query.setHint("Поиск по русским словам...");
        layout.addView(query,new LinearLayout.LayoutParams(-1,dp(48)));
        TextView info=label("Загрузка словаря при первом поиске может занять несколько секунд.",10,
                0xff92a9ba,false);
        layout.addView(info);
        ListView list=new ListView(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>());
        list.setAdapter(adapter);
        layout.addView(list,new LinearLayout.LayoutParams(-1,dp(330)));

        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Большой русский словарь")
                .setView(layout).setNegativeButton("Закрыть",null)
                .setNeutralButton("Добавить своё слово",(d,w)->showCustomWord()).create();
        list.setOnItemClickListener((parent,view,position,id)->{
            String name=adapter.getItem(position);
            if(name==null) return;
            addItemIfMissing(name,"Слово из офлайн-словаря.");
            refreshShelf();
            pendingPlacement=name;
            dialog.dismiss();
            updateStatus("Выбрано «"+name+"». Коснись карты, чтобы разместить.");
        });

        final Runnable[] searchTask=new Runnable[1];
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {
                if(searchTask[0]!=null) handler.removeCallbacks(searchTask[0]);
                String value=s.toString().trim();
                searchTask[0]=()->{
                    if(value.length()==0) {
                        adapter.clear();
                        info.setText("Введи начало слова. В словаре около 1,5 млн словоформ.");
                    } else {
                        info.setText("Ищу в локальном словаре…");
                        DictionarySearch.search(MainActivity.this,value,(words,message)->{
                            adapter.clear();
                            adapter.addAll(words);
                            adapter.notifyDataSetChanged();
                            info.setText(message.isEmpty()
                                    ?("Найдено: "+words.size()+" · нажми на слово, чтобы добавить его на карту.")
                                    :message);
                        });
                    }
                };
                handler.postDelayed(searchTask[0],220);
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        dialog.getWindow();
        dialog.show();
    }

    private void showWorldMenu() {
        String[] options={"Сохранить текущий мир","Открыть сохранённый мир","Создать новый мир"};
        new AlertDialog.Builder(this).setTitle("Мои миры")
                .setItems(options,(d,which)->{
                    if(which==0) saveNamedWorld();
                    else if(which==1) openNamedWorld();
                    else createNewWorld();
                }).show();
    }

    private void saveNamedWorld() {
        EditText name=new EditText(this);
        name.setSingleLine(true); name.setText("Мой мир");
        new AlertDialog.Builder(this).setTitle("Название карты").setView(name)
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Сохранить",(d,w)->{
                    String key=name.getText().toString().trim();
                    if(key.isEmpty()) key="Мой мир";
                    try {
                        JSONObject worlds=new JSONObject(getSharedPreferences(STATE_PREFS,MODE_PRIVATE)
                                .getString("worlds","{}"));
                        worlds.put(key,serializeState());
                        getSharedPreferences(STATE_PREFS,MODE_PRIVATE).edit()
                                .putString("worlds",worlds.toString()).apply();
                        Toast.makeText(this,"Мир «"+key+"» сохранён",Toast.LENGTH_SHORT).show();
                    } catch(Exception ex) {
                        Toast.makeText(this,"Не удалось сохранить мир",Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void openNamedWorld() {
        try {
            JSONObject worlds=new JSONObject(getSharedPreferences(STATE_PREFS,MODE_PRIVATE)
                    .getString("worlds","{}"));
            if(worlds.length()==0) {
                Toast.makeText(this,"Сохранённых миров пока нет",Toast.LENGTH_SHORT).show();
                return;
            }
            ArrayList<String> names=new ArrayList<>();
            Iterator<String> keys=worlds.keys();
            while(keys.hasNext()) names.add(keys.next());
            String[] options=names.toArray(new String[0]);
            new AlertDialog.Builder(this).setTitle("Открыть мир")
                    .setItems(options,(d,which)->{
                        try { loadState(worlds.getString(options[which])); }
                        catch(Exception ex) { Toast.makeText(this,"Не удалось открыть карту",Toast.LENGTH_SHORT).show(); }
                    }).show();
        } catch(Exception ex) {
            Toast.makeText(this,"Нет сохранённых миров",Toast.LENGTH_SHORT).show();
        }
    }

    private void createNewWorld() {
        new AlertDialog.Builder(this).setTitle("Создать новый мир?")
                .setMessage("Текущая карта сохранится в автосохранении. Новый мир начнётся с четырёх стихий.")
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Создать",(d,w)->{
                    nodes.clear(); inventory.clear(); nextId=1;
                    pendingPlacement=null; pendingCombineId=-1;
                    ensureStarterItems(); refreshShelf(); refreshBoard(); saveState();
                    updateStatus("Новый мир создан.");
                }).show();
    }

    private void confirmReset() {
        new AlertDialog.Builder(this).setTitle("Сбросить текущую карту?")
                .setMessage("Элементы на поле вернутся к начальным стихиям.")
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Сбросить",(d,w)->{
                    nodes.clear(); inventory.clear(); nextId=1;
                    pendingPlacement=null; pendingCombineId=-1;
                    ensureStarterItems(); refreshShelf(); refreshBoard(); saveState();
                    updateStatus("Карта сброшена.");
                }).show();
    }

    private String serializeState() throws JSONException {
        JSONObject out=new JSONObject();
        JSONArray items=new JSONArray(), placed=new JSONArray();
        for(CraftItem item:inventory.values()) items.put(item.toJson());
        for(CraftNode node:nodes) placed.put(node.toJson());
        out.put("items",items); out.put("nodes",placed); out.put("nextId",nextId);
        return out.toString();
    }

    private void saveState() {
        try {
            getSharedPreferences(STATE_PREFS,MODE_PRIVATE).edit()
                    .putString("current",serializeState()).apply();
        } catch(Exception ignored) { }
    }

    private void restoreState() {
        String state=getSharedPreferences(STATE_PREFS,MODE_PRIVATE).getString("current","");
        if(!state.isEmpty()) {
            try { loadState(state); } catch(Exception ignored) { }
        }
    }

    private void loadState(String json) throws JSONException {
        JSONObject in=new JSONObject(json);
        inventory.clear(); nodes.clear();
        JSONArray items=in.optJSONArray("items");
        if(items!=null) for(int i=0;i<items.length();i++) {
            JSONObject object=items.optJSONObject(i);
            if(object!=null) {
                CraftItem item=CraftItem.fromJson(object);
                inventory.put(item.name,item);
            }
        }
        JSONArray placed=in.optJSONArray("nodes");
        if(placed!=null) for(int i=0;i<placed.length();i++) {
            JSONObject object=placed.optJSONObject(i);
            if(object!=null) {
                CraftNode node=CraftNode.fromJson(object);
                if(inventory.containsKey(node.itemName)) nodes.add(node);
            }
        }
        nextId=Math.max(1,in.optLong("nextId",nodes.size()+1));
        pendingPlacement=null; pendingCombineId=-1;
        ensureStarterItems();
        if(shelf!=null) refreshShelf();
        refreshBoard(); saveState();
    }
}
