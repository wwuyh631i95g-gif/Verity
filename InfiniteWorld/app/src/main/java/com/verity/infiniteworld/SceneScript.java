package com.verity.infiniteworld;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Declarative AI story packs: app reads scene data only and never executes downloaded code. */
public final class SceneScript {
    public static final class Chapter {
        public final String name, biome, weather, event, accent;
        public final int minutes;
        Chapter(String n, String b, String w, String e, int m, String a) {
            name=n; biome=b; weather=w; event=e; minutes=m; accent=a;
        }
    }
    public final String title;
    public final List<Chapter> chapters;
    private SceneScript(String t, List<Chapter> c) { title=t; chapters=c; }

    public static SceneScript parse(String source) throws JSONException {
        JSONObject root = new JSONObject(source);
        JSONArray array = root.optJSONArray("chapters");
        if (array == null || array.length() == 0) throw new JSONException("No chapters");
        List<Chapter> list = new ArrayList<>();
        for (int i=0; i<array.length() && i<16; i++) {
            JSONObject o=array.getJSONObject(i);
            String biome=oneOf(o.optString("biome","auto"),"auto","city","harbor","forest","mountains","coast","cyber","blockland","countryside");
            String weather=oneOf(o.optString("weather","auto"),"auto","clear","clouds","fog","rain","snow","storm","hail","wind");
            String event=oneOf(o.optString("event","auto"),"auto","siren","portal","person","airship","festival","comet","none");
            int minutes=Math.max(1,Math.min(45,o.optInt("minutes",5)));
            String accent=o.optString("accent","#49D8C8");
            if (!accent.matches("#[0-9a-fA-F]{6}")) accent="#49D8C8";
            String name=o.optString("name","Глава "+(i+1));
            if (name.length()>48) name=name.substring(0,48);
            list.add(new Chapter(name,biome,weather,event,minutes,accent));
        }
        String title=root.optString("title","Моё путешествие");
        if (title.length()>64) title=title.substring(0,64);
        return new SceneScript(title,list);
    }
    private static String oneOf(String value,String... options) {
        for(String option:options) if(option.equals(value)) return value;
        return "auto";
    }
    public Chapter at(long start,long now) {
        long total=0;
        for(Chapter c:chapters) total+=c.minutes*60000L;
        long pos=Math.max(0,now-start)%Math.max(1,total);
        for(Chapter c:chapters) {
            long length=c.minutes*60000L;
            if(pos<length) return c;
            pos-=length;
        }
        return chapters.get(0);
    }
}
