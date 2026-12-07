package com.verity.gamebridge;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;

public class GamePreviewActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(9,13,22));
        getWindow().setNavigationBarColor(Color.rgb(9,13,22));
        String path=getIntent().getStringExtra("index_path");
        if(path==null||!new File(path).isFile()){
            Toast.makeText(this,"Файл игры не найден",Toast.LENGTH_LONG).show();finish();return;
        }

        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        web=new WebView(this);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebChromeClient(new WebChromeClient());web.setBackgroundColor(Color.BLACK);
        web.loadUrl("file://"+path);
        root.addView(web,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout bar=new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(9),dp(7),dp(9),dp(7));bar.setBackgroundColor(0x990A1320);

        LinearLayout dpad=new LinearLayout(this);dpad.setOrientation(LinearLayout.VERTICAL);dpad.setGravity(Gravity.CENTER);
        LinearLayout middle=new LinearLayout(this);middle.setGravity(Gravity.CENTER);
        middle.addView(key("◀","ArrowLeft"),keyParams());
        middle.addView(key("▼","ArrowDown"),keyParams());
        middle.addView(key("▶","ArrowRight"),keyParams());
        dpad.addView(key("▲","ArrowUp"),keyParams());dpad.addView(middle);
        bar.addView(dpad,new LinearLayout.LayoutParams(0,-2,1f));

        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER);
        actions.addView(key("A","Enter"),keyParams());actions.addView(key("B","Space"),keyParams());
        bar.addView(actions,new LinearLayout.LayoutParams(0,-2,1f));

        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        root.addView(bar,bp);setContentView(root);
    }

    private TextView key(String title,String key){
        TextView t=new TextView(this);t.setText(title);t.setTextColor(Color.WHITE);
        t.setTextSize(18);t.setTypeface(null,android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.CENTER);t.setBackground(buttonBackground());t.setElevation(dp(3));
        t.setOnTouchListener((v,e)->{
            if(e.getAction()==MotionEvent.ACTION_DOWN){v.setAlpha(.55f);sendKey(key,true);return true;}
            if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){
                v.setAlpha(1f);sendKey(key,false);return true;
            }
            return true;
        });
        return t;
    }
    private void sendKey(String key,boolean down){
        if(web==null)return;
        String type=down?"keydown":"keyup";
        String js="document.dispatchEvent(new KeyboardEvent('"+type+"',{key:'"+key+"',bubbles:true}));"+
                "window.dispatchEvent(new KeyboardEvent('"+type+"',{key:'"+key+"',bubbles:true}));";
        web.evaluateJavascript(js,null);
    }
    private android.graphics.drawable.GradientDrawable buttonBackground(){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(0xCC2B3C52);d.setCornerRadius(dp(28));d.setStroke(dp(1),0xFF79DCC6);return d;
    }
    private LinearLayout.LayoutParams keyParams(){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(54),dp(54));
        p.setMargins(dp(4),dp(4),dp(4),dp(4));return p;
    }
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){
        if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();
    }
}
