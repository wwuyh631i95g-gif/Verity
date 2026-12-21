package com.verity.infiniteworld;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class WeatherClient {
    private static final long INTERVAL=30L*60L*1000L;
    private WeatherClient() {}
    public static void refreshIfDue(Context context) {
        Context app=context.getApplicationContext();
        SharedPreferences p=app.getSharedPreferences("world_settings",Context.MODE_PRIVATE);
        if(!p.getBoolean("weather_auto",true)) return;
        long now=System.currentTimeMillis();
        if(now-p.getLong("weather_attempt",0)<INTERVAL) return;
        p.edit().putLong("weather_attempt",now).apply();
        Thread t=new Thread(() -> {
            HttpURLConnection c=null;
            try {
                URL url=new URL("https://api.open-meteo.com/v1/forecast?latitude=53.9006&longitude=27.5590&current=temperature_2m,precipitation,weather_code,wind_speed_10m&timezone=Europe%2FMinsk");
                c=(HttpURLConnection)url.openConnection();
                c.setConnectTimeout(7000); c.setReadTimeout(7000);
                c.setRequestProperty("User-Agent","Verity-InfiniteWorld/1.0");
                StringBuilder body=new StringBuilder();
                try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8))) {
                    String line; while((line=r.readLine())!=null && body.length()<24000) body.append(line);
                }
                JSONObject current=new JSONObject(body.toString()).getJSONObject("current");
                int code=current.optInt("weather_code",0);
                float temp=(float)current.optDouble("temperature_2m",4);
                float wind=(float)current.optDouble("wind_speed_10m",8);
                float rain=(float)current.optDouble("precipitation",0);
                p.edit().putInt("weather_kind",kind(code,rain)).putFloat("temperature",temp)
                    .putFloat("wind_speed",wind).putLong("weather_updated",System.currentTimeMillis()).apply();
            } catch(Exception ignored) {
                // Offline fallback is rendered locally.
            } finally { if(c!=null) c.disconnect(); }
        },"World-Weather");
        t.setDaemon(true); t.start();
    }
    private static int kind(int code,float rain) {
        if(code==95||code==96||code==99) return 5;
        if(code==71||code==73||code==75||code==77||code==85||code==86) return 4;
        if(code==45||code==48) return 2;
        if(code==51||code==53||code==55||code==56||code==57||code==61||code==63||code==65||
                code==66||code==67||code==80||code==81||code==82||rain>0.15f) return 3;
        if(code==1||code==2||code==3) return 1;
        return 0;
    }
}
