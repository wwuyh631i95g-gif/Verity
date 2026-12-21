package com.verity.infiniteworld;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Random;

/**
 * Endless, deterministic side-scrolling scenery. Only chunks around the camera
 * are drawn; old chunks are calculated from their coordinate and not stored.
 */
public final class WorldRenderer {
    private final SharedPreferences prefs;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final long startedAt = System.currentTimeMillis();

    private boolean night = true, autoWeather = true, motion = true, highQuality = true;
    private String fixedBiome = "auto";
    private int manualWeather = 0;
    private float wind = 8f;
    private SceneScript script;
    private long scriptStart;

    public WorldRenderer(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("world_settings", Context.MODE_PRIVATE);
        reloadSettings();
    }

    public void reloadSettings() {
        night = prefs.getBoolean("night", true);
        autoWeather = prefs.getBoolean("weather_auto", true);
        motion = prefs.getBoolean("motion", true);
        highQuality = prefs.getBoolean("quality", true);
        fixedBiome = prefs.getString("biome", "auto");
        manualWeather = prefs.getInt("manual_weather", 0);
        wind = prefs.getFloat("wind_speed", 8f);
        scriptStart = prefs.getLong("script_start", System.currentTimeMillis());
        String json = prefs.getString("scene_script", "");
        try { script = json.isEmpty() ? null : SceneScript.parse(json); }
        catch (Exception ignored) { script = null; }
    }

    public long frameDelayMs() { return highQuality ? 33L : 50L; }

    public void draw(Canvas canvas, int pixelW, int pixelH, long now) {
        if (pixelW <= 0 || pixelH <= 0) return;
        int saved = canvas.save();
        float scale = pixelW / 1080f;
        canvas.scale(scale, scale);
        float w = 1080f, h = pixelH / scale;
        float hours = minskHours();
        float daylight = night ? smooth(5.3f, 8.0f, hours) * (1f - smooth(17.5f, 21.2f, hours)) : 1f;
        daylight = clamp(daylight, 0f, 1f);
        float horizon = h * 0.50f;
        float travel = motion ? Math.max(0, now - startedAt) * 0.060f : 0f;

        drawSky(canvas, w, h, hours, daylight, now);
        drawFarLandscape(canvas, w, horizon, daylight, travel);
        drawWorld(canvas, w, h, horizon, daylight, travel, now);
        drawRoad(canvas, w, h, horizon, daylight, travel);
        drawCar(canvas, w, h, horizon, daylight, now);
        drawWeather(canvas, w, h, daylight, now);
        canvas.restoreToCount(saved);
    }

    private float minskHours() {
        ZonedDateTime z = ZonedDateTime.now(ZoneId.of("Europe/Minsk"));
        return z.getHour() + z.getMinute()/60f + z.getSecond()/3600f;
    }

    private void drawSky(Canvas c, float w, float h, float hours, float day, long now) {
        int top = blend(0xff081323, 0xff62a8c4, day);
        int bottom = blend(0xff24253c, 0xffe6c29c, day);
        p.setShader(new LinearGradient(0, 0, 0, h*.61f, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        float sunX = w * (.08f + (hours/24f)*.84f);
        float sunY = h * (.31f - .15f*(float)Math.sin((hours-6)*Math.PI/12));
        p.setColor(alpha(blend(0xffffaa6b,0xffffedb0,day), (int)(day*50)));
        c.drawCircle(sunX,sunY,h*.13f,p);
        p.setColor(alpha(0xffffe2a0,(int)(day*245)));
        c.drawCircle(sunX,sunY,h*.034f,p);

        if (day < .70f) {
            Random stars=new Random(73125);
            for(int i=0;i<56;i++) {
                float x=stars.nextFloat()*w, y=stars.nextFloat()*h*.43f;
                p.setColor(alpha(0xffeaf3ff,(int)((1-day/.70f)*(100+stars.nextInt(140)))));
                c.drawCircle(x,y,1.1f+stars.nextFloat()*1.7f,p);
            }
            p.setColor(alpha(0xffe6edff,(int)((1-day/.70f)*230)));
            c.drawCircle(w*.78f,h*.17f,h*.025f,p);
        }

        for(int i=0;i<5;i++) {
            float x=wrap(i*286f-(now-startedAt)*.0042f,-170,w+160);
            float y=h*(.12f+i*.052f);
            int cloud=blend(0xff415875,0xfff5f0e9,day);
            p.setColor(alpha(cloud,115));
            c.drawOval(x,y,x+130,y+27,p);
            c.drawCircle(x+39,y,23,p); c.drawCircle(x+72,y-10,30,p); c.drawCircle(x+103,y+2,21,p);
        }
    }

    private void drawFarLandscape(Canvas c,float w,float horizon,float day,float travel) {
        p.setColor(blend(0xff172d43,0xff718d98,day*.8f));
        path.reset(); path.moveTo(0,horizon+65);
        Random r=new Random(4453);
        for(int x=0;x<=w+60;x+=60) path.lineTo(x,horizon-55-r.nextInt(130));
        path.lineTo(w,horizon+145); path.lineTo(0,horizon+145); path.close();
        c.drawPath(path,p);

        for(int i=0;i<4;i++) {
            float x=wrap(i*390f-travel*.13f,-250,w+250);
            p.setColor(blend(0xff283e4c,0xff9aaea8,day*.55f));
            path.reset(); path.moveTo(x,horizon+80);
            path.lineTo(x+175,horizon-160-i*17); path.lineTo(x+380,horizon+80); path.close();
            c.drawPath(path,p);
            p.setColor(alpha(0xffe2e8e8,day>0.3f?0:70));
            path.reset(); path.moveTo(x+175,horizon-160-i*17);
            path.lineTo(x+140,horizon-55); path.lineTo(x+220,horizon-50); path.close();
            if(day<.55f)c.drawPath(path,p);
        }
    }

    private void drawWorld(Canvas c,float w,float h,float horizon,float day,float travel,long now) {
        float ground=horizon+h*.195f;
        long first=(long)Math.floor(travel/390f)-3;
        for(long chunk=first;chunk<first+13;chunk++) {
            float x=chunk*390f-travel+540f;
            String biome=biomeAt(chunk,now);
            Random r=new Random(hash(chunk,0x5523));
            switch(biome) {
                case "city": case "cyber": drawCity(c,x,ground,r,day,"cyber".equals(biome)); break;
                case "harbor": drawHarbor(c,x,ground,r,day); break;
                case "forest": drawForest(c,x,ground,r,day); break;
                case "mountains": drawMountainTown(c,x,ground,r,day); break;
                case "coast": drawCoast(c,x,ground,r,day); break;
                case "blockland": drawBlockland(c,x,ground,r,day); break;
                default: drawCountryside(c,x,ground,r,day); break;
            }
            if(Math.floorMod(chunk,7)==2) drawSign(c,x+315,ground);
            if(Math.floorMod(chunk,9)==5) drawEvent(c,x+205,ground,chunk,day,now);
            if(Math.floorMod(chunk,13)==8) drawPowerTower(c,x+360,ground);
        }
        p.setColor(alpha(blend(0xff233a47,0xffc1cdbf,day),175));
        c.drawRect(0,ground+h*.015f,w,ground+h*.022f,p);
    }

    private String biomeAt(long chunk,long now) {
        SceneScript.Chapter chapter=currentChapter(now);
        if(chapter!=null && !"auto".equals(chapter.biome)) return chapter.biome;
        if(!"auto".equals(fixedBiome)) return fixedBiome;
        long zone=Math.floorDiv(chunk,18);
        int idx=(int)Math.floorMod(hash(zone,0x72a1),8);
        int prev=(int)Math.floorMod(hash(zone-1,0x72a1),8);
        if(idx==prev) idx=(idx+2+(int)Math.floorMod(zone,5))%8;
        String[] names={"city","harbor","forest","mountains","coast","cyber","blockland","countryside"};
        return names[idx];
    }

    private void drawCity(Canvas c,float x,float g,Random r,float day,boolean neon) {
        int count=2+r.nextInt(3);
        for(int i=0;i<count;i++) {
            float bx=x+i*(70+r.nextInt(35)), bw=54+r.nextInt(60), bh=100+r.nextInt(190);
            p.setColor(blend(neon?0xff1a2442:0xff33414b,0xffa4b0ab,day*.48f));
            c.drawRect(bx,g-bh,bx+bw,g,p);
            for(int wy=0;wy<bh-18;wy+=28) for(int wx=0;wx<bw-13;wx+=20) {
                if(r.nextFloat()>.42f) {
                    p.setColor(alpha(neon?0xff64e9eb:0xffffcf86,day<.38f?220:36));
                    c.drawRect(bx+7+wx,g-bh+10+wy,bx+14+wx,g-bh+19+wy,p);
                }
            }
            if(neon&&i==1) {
                p.setColor(alpha(0xfff078dc,175));
                c.drawRoundRect(bx+8,g-bh+32,bx+bw-8,g-bh+57,5,5,p);
            }
        }
        if(neon) {
            p.setColor(0xff34465d); c.drawRect(x+175,g-105,x+205,g,p);
            p.setColor(0xff63e9e3); c.drawCircle(x+190,g-120,14,p);
        }
    }

    private void drawHarbor(Canvas c,float x,float g,Random r,float day) {
        p.setColor(blend(0xff263c49,0xff839995,day*.45f));
        c.drawRect(x,g-85,x+390,g+8,p);
        for(int i=0;i<3;i++) {
            float bx=x+18+i*125;
            p.setColor(i%2==0?0xffb35d4c:0xffd0a45f);
            c.drawRect(bx,g-58,bx+100,g-6,p);
            p.setColor(0xffe4d7bf);
            for(int k=0;k<4;k++) c.drawLine(bx+18+k*21,g-51,bx+18+k*21,g-12,p);
        }
        drawCrane(c,x+270,g-85,.78f);
        p.setColor(0xff285267); c.drawRect(x+15,g+5,x+392,g+30,p);
    }

    private void drawForest(Canvas c,float x,float g,Random r,float day) {
        for(int i=0;i<4;i++) {
            float tx=x+i*(75+r.nextInt(20)), th=110+r.nextInt(105);
            p.setColor(0xff493d34); c.drawRect(tx+20,g-th*.34f,tx+31,g,p);
            p.setColor(i%2==0?0xff24503e:0xff315c43);
            path.reset(); path.moveTo(tx-9,g-th*.28f); path.lineTo(tx+26,g-th);
            path.lineTo(tx+65,g-th*.28f); path.close(); c.drawPath(path,p);
            p.setColor(alpha(0xffc2d5a5,(int)(day*38))); c.drawCircle(tx+24,g-th*.68f,8,p);
        }
        if(Math.floorMod((long)(x/390),3)==1) {
            p.setColor(0xff5d5141); c.drawRect(x+245,g-8,x+260,g,p);
        }
    }

    private void drawMountainTown(Canvas c,float x,float g,Random r,float day) {
        p.setColor(0xff3b505b); c.drawRoundRect(x+15,g-98,x+150,g+4,30,30,p);
        c.drawRoundRect(x+145,g-146,x+305,g+4,45,45,p);
        p.setColor(0xffbac9c6); c.drawRect(x+145,g-146,x+305,g-138,p);
        drawCabin(c,x+300,g,0.75f);
    }

    private void drawCoast(Canvas c,float x,float g,Random r,float day) {
        p.setColor(0xff316a78); c.drawRect(x,g-30,x+390,g+70,p);
        p.setColor(0xffd3b88f); c.drawRect(x,g-16,x+390,g+4,p);
        p.setColor(0xff715d49); c.drawRect(x+55,g-112,x+62,g-9,p);
        c.drawRect(x+55,g-110,x+176,g-103,p);
        p.setColor(0xffffe2b6); c.drawCircle(x+157,g-90,9,p);
    }

    private void drawBlockland(Canvas c,float x,float g,Random r,float day) {
        p.setColor(0xff505d63);
        c.drawRect(x+15,g-100,x+145,g+4,p); c.drawRect(x+145,g-148,x+250,g+4,p);
        c.drawRect(x+250,g-80,x+384,g+4,p);
        p.setColor(0xff4b8a57);
        c.drawRect(x+15,g-109,x+145,g-99,p); c.drawRect(x+145,g-157,x+250,g-147,p);
        c.drawRect(x+250,g-89,x+384,g-79,p);
        p.setColor(0xffb9a17c);
        c.drawRect(x+60,g-78,x+86,g-50,p);
    }

    private void drawCountryside(Canvas c,float x,float g,Random r,float day) {
        p.setColor(0xff6d7854); c.drawRect(x,g-35,x+390,g+8,p);
        drawCabin(c,x+74,g,1f);
        p.setColor(0xff7b8a67); c.drawOval(x+225,g-65,x+390,g+8,p);
        for(int i=0;i<5;i++) {
            float sx=x+230+i*34;
            p.setColor(0xffe5c77d); c.drawCircle(sx,g-45-(i%2)*18,3,p);
        }
    }

    private void drawCabin(Canvas c,float x,float g,float s) {
        p.setColor(0xffa77e5e); c.drawRect(x,g-95*s,x+116*s,g,p);
        path.reset(); path.moveTo(x-12*s,g-94*s); path.lineTo(x+58*s,g-151*s);
        path.lineTo(x+128*s,g-94*s); path.close();
        p.setColor(0xff614b46); c.drawPath(path,p);
        p.setColor(0xffffd68b); c.drawRect(x+18*s,g-73*s,x+42*s,g-46*s,p);
        c.drawRect(x+74*s,g-73*s,x+98*s,g-46*s,p);
        p.setColor(0xff473b35); c.drawRect(x+49*s,g-49*s,x+69*s,g,p);
    }

    private void drawCrane(Canvas c,float x,float y,float s) {
        line.setColor(0xffd0a067); line.setStrokeWidth(6*s);
        c.drawLine(x,y,x+8*s,y-160*s,line); c.drawLine(x+8*s,y-160*s,x+144*s,y-160*s,line);
        c.drawLine(x+124*s,y-160*s,x+124*s,y-45*s,line);
        c.drawLine(x+8*s,y-160*s,x+83*s,y-86*s,line);
        c.drawLine(x+83*s,y-86*s,x+124*s,y-160*s,line);
    }

    private void drawSign(Canvas c,float x,float y) {
        line.setColor(0xff526068); line.setStrokeWidth(5); c.drawLine(x,y,x,y-83,line);
        p.setColor(0xffd4ae69); c.drawRoundRect(x-30,y-115,x+31,y-75,7,7,p);
        p.setColor(0xff26363e); c.drawCircle(x,y-95,7,p);
    }

    private void drawPowerTower(Canvas c,float x,float y) {
        line.setColor(0xff415159); line.setStrokeWidth(4);
        c.drawLine(x,y,x+30,y-165,line); c.drawLine(x+30,y-165,x+65,y,line);
        c.drawLine(x+5,y-43,x+58,y-43,line); c.drawLine(x+15,y-85,x+50,y-85,line);
        c.drawLine(x-10,y-128,x+75,y-128,line);
    }

    private void drawEvent(Canvas c,float x,float y,long chunk,float day,long now) {
        SceneScript.Chapter chapter=currentChapter(now);
        String event=chapter==null?"auto":chapter.event;
        int type;
        if("siren".equals(event)) type=0;
        else if("portal".equals(event)) type=1;
        else if("person".equals(event)) type=2;
        else if("airship".equals(event)) type=3;
        else if("festival".equals(event)) type=4;
        else if("comet".equals(event)) type=5;
        else if("none".equals(event)) return;
        else type=(int)Math.floorMod(hash(chunk,0x917),6);
        if(type==0) {
            p.setColor(0xff17252c); c.drawRect(x-9,y-230,x+9,y,p);
            c.drawOval(x-28,y-267,x+28,y-210,p);
            line.setColor(0xff17252c); line.setStrokeWidth(11);
            c.drawLine(x-4,y-115,x-62,y-35,line); c.drawLine(x+4,y-115,x+58,y-30,line);
            p.setColor(0xffb9d1cf); c.drawCircle(x-13,y-238,4,p); c.drawCircle(x+13,y-238,4,p);
        } else if(type==1) {
            p.setColor(alpha(0xff53dce2,80)); c.drawCircle(x,y-105,75,p);
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(12); line.setColor(0xff5de1d6);
            c.drawOval(x-42,y-178,x+42,y-27,line);
            line.setColor(0xffa777ed); c.drawOval(x-27,y-160,x+27,y-46,line);
            line.setStyle(Paint.Style.FILL);
        } else if(type==2) {
            p.setColor(0xff263e4d); c.drawRect(x-36,y-84,x+36,y-78,p);
            c.drawRect(x-31,y-78,x-25,y,p); c.drawRect(x+25,y-78,x+31,y,p);
            p.setColor(0xffcba17b); c.drawCircle(x+3,y-105,10,p);
            p.setColor(0xffc65f4e); c.drawRoundRect(x-8,y-95,x+12,y-51,7,7,p);
            line.setColor(0xffd9e8e4); line.setStrokeWidth(5);
            c.drawLine(x-1,y-52,x-10,y-14,line); c.drawLine(x+5,y-52,x+15,y-14,line);
            p.setColor(0xff6de9e1); c.drawRoundRect(x+14,y-78,x+24,y-62,3,3,p);
        } else if(type==3) {
            p.setColor(0xff304454); c.drawOval(x-112,y-175,x+112,y-50,p);
            p.setColor(0xffd6c18d); c.drawCircle(x,y-112,7,p);
            p.setColor(0xff9ab3bf); c.drawOval(x-24,y-128,x+24,y-96,p);
        } else if(type==4) {
            p.setColor(0xff4b3b56); c.drawRect(x-112,y-93,x+112,y-8,p);
            for(int i=0;i<6;i++) { p.setColor(i%2==0?0xffffc66b:0xff64dcd5); c.drawCircle(x-84+i*34,y-55,8,p); }
        } else {
            line.setColor(0xffffdfb1); line.setStrokeWidth(5); c.drawLine(x-115,y-218,x+105,y-105,line);
            p.setColor(0xffffe6ae); c.drawCircle(x+105,y-105,9,p);
        }
    }

    private void drawRoad(Canvas c,float w,float h,float horizon,float day,float travel) {
        float y=horizon+h*.22f;
        p.setColor(blend(0xff1c2730,0xff535c5b,day*.42f)); c.drawRect(0,y,w,h,p);
        p.setColor(alpha(0xffd9c9a7,110)); c.drawRect(0,y,w,y+5,p);
        float shift=travel%250f;
        p.setColor(alpha(0xffe5d7b9,190));
        for(int i=-1;i<7;i++) {
            float x=i*250f-shift;
            c.drawRoundRect(x,y+h*.23f,x+112,y+h*.23f+8,4,4,p);
        }
        p.setColor(0xff121c24); c.drawRect(0,h-18,w,h,p);
    }

    private void drawCar(Canvas c,float w,float h,float horizon,float day,long now) {
        float road=horizon+h*.22f, x=w*.32f;
        float bob=motion?(float)Math.sin(now*.006f)*2.5f:0;
        float y=road+h*.17f+bob;
        p.setColor(alpha(0xff000000,100)); c.drawOval(x-145,y+58,x+151,y+94,p);
        p.setColor(0xff142b38); c.drawRoundRect(x-138,y-43,x+136,y+57,30,30,p);
        p.setColor(0xff3d9999);
        path.reset(); path.moveTo(x-77,y-42); path.lineTo(x-32,y-102);
        path.quadTo(x-12,y-117,x+35,y-111); path.lineTo(x+91,y-42); path.close(); c.drawPath(path,p);
        p.setColor(0xffa5d9d3);
        path.reset(); path.moveTo(x-55,y-48); path.lineTo(x-25,y-91);
        path.quadTo(x-8,y-101,x+24,y-96); path.lineTo(x+62,y-48); path.close(); c.drawPath(path,p);
        p.setColor(0xff193447); c.drawRoundRect(x-126,y-12,x+124,y+40,15,15,p);
        p.setColor(0xffffdf9b); c.drawRoundRect(x+118,y-17,x+137,y+4,7,7,p);
        p.setColor(0xffd85e51); c.drawRoundRect(x-143,y-14,x-126,y+10,5,5,p);
        if(day<.42f) {
            p.setColor(alpha(0xffffe4a9,70));
            path.reset(); path.moveTo(x+135,y-15); path.lineTo(x+315,y-66);
            path.lineTo(x+315,y+55); path.lineTo(x+135,y+15); path.close(); c.drawPath(path,p);
        }
        for(int i=0;i<2;i++) {
            float wx=x-82+i*164;
            p.setColor(0xff10171b); c.drawCircle(wx,y+52,31,p);
            p.setColor(0xff91a3a4); c.drawCircle(wx,y+52,17,p);
            p.setColor(0xff314958); c.drawCircle(wx,y+52,8,p);
            line.setColor(0xffd6e5e2); line.setStrokeWidth(3);
            float a=(now*.008f)%6.28f;
            c.drawLine(wx,y+52,wx+(float)Math.cos(a)*13,y+52+(float)Math.sin(a)*13,line);
        }
        p.setColor(alpha(0xffc4eee5,85)); c.drawRoundRect(x-106,y-29,x+75,y-21,4,4,p);
    }

    private int weatherKind(long now) {
        SceneScript.Chapter ch=currentChapter(now);
        String value=ch==null?"auto":ch.weather;
        if(!"auto".equals(value)) {
            switch(value) {
                case "clouds": return 1; case "fog": return 2; case "rain": return 3;
                case "snow": return 4; case "storm": return 5; case "wind": return 6;
                case "hail": return 7; default: return 0;
            }
        }
        if(!autoWeather) return manualWeather;
        int remote=prefs.getInt("weather_kind",-1);
        if(remote>=0&&remote<=5) return remote;
        int m=LocalDate.now(ZoneId.of("Europe/Minsk")).getMonthValue();
        return (m==12||m<=2)?4:(m>=6&&m<=8?1:3);
    }

    private void drawWeather(Canvas c,float w,float h,float day,long now) {
        int kind=weatherKind(now);
        if(kind==0) return;
        if(kind==1) {
            p.setColor(alpha(0xffd3dce0,55));
            for(int i=0;i<5;i++) {
                float x=wrap(i*252f-now*.006f,-190,w+180);
                c.drawOval(x,h*.27f,x+166,h*.32f,p);
            }
            return;
        }
        if(kind==2) { p.setColor(alpha(0xffcbd6db,82)); c.drawRect(0,h*.36f,w,h,p); return; }
        Random r=new Random(0x71a4);
        int count=highQuality?82:36;
        float sway=(float)Math.sin(now*.0004f)*wind*1.6f;
        for(int i=0;i<count;i++) {
            float sx=r.nextFloat()*w, sy=r.nextFloat()*h;
            float speed=kind==4?1.6f+r.nextFloat()*2.2f:kind==7?4f+r.nextFloat()*4f:8f+r.nextFloat()*10f;
            float y=wrap(sy+now*.025f*speed,-35,h+35);
            float x=wrap(sx+sway*y/h,-30,w+30);
            if(kind==4) {
                p.setColor(alpha(0xffeff8ff,220)); c.drawCircle(x,y,2+r.nextFloat()*2.2f,p);
            } else if(kind==7) {
                p.setColor(alpha(0xfff8f2de,225)); c.drawCircle(x,y,3+r.nextFloat()*2.4f,p);
            } else {
                line.setColor(alpha(kind==5?0xffd8e6f4:0xffc4dfeb,165));
                line.setStrokeWidth(kind==5?3.5f:2);
                c.drawLine(x,y,x-7-sway*.18f,y+(kind==5?15:33),line);
            }
        }
        if(kind==5) {
            p.setColor(alpha(0xffdce7f0,32)); c.drawRect(0,0,w,h,p);
            if((now/6800)%9==0) { p.setColor(alpha(0xfff5fbff,75)); c.drawRect(0,0,w,h,p); }
        }
        if(kind==3&&day>.45f) drawRainbow(c,w,h);
        if(kind==6) { p.setColor(alpha(0xffafc1cb,40)); c.drawRect(0,h*.55f,w,h,p); }
    }

    private void drawRainbow(Canvas c,float w,float h) {
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(13);
        int[] colors={0x99ed6a62,0x99edb85e,0x997ecb8a,0x9971acd9,0x99a88ddb};
        for(int i=0;i<colors.length;i++) {
            line.setColor(colors[i]);
            c.drawArc(w*.55f,h*.29f+i*8,w*1.08f,h*.86f+i*8,190,160,false,line);
        }
        line.setStyle(Paint.Style.FILL);
    }

    private SceneScript.Chapter currentChapter(long now) {
        return script==null?null:script.at(scriptStart,now);
    }
    private static long hash(long x,long salt) {
        x+=salt*0x9E3779B97F4A7C15L;
        x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;
        x=(x^(x>>>27))*0x94D049BB133111EBL;
        return x^(x>>>31);
    }
    private static int blend(int a,int b,float t) {
        t=clamp(t,0,1);
        return Color.rgb((int)(((a>>16)&255)+(((b>>16)&255)-((a>>16)&255))*t),
                (int)(((a>>8)&255)+(((b>>8)&255)-((a>>8)&255))*t),
                (int)((a&255)+((b&255)-(a&255))*t));
    }
    private static int alpha(int color,int a) { return (color&0x00ffffff)|(Math.max(0,Math.min(255,a))<<24); }
    private static float smooth(float a,float b,float x) {
        float t=clamp((x-a)/(b-a),0,1); return t*t*(3-2*t);
    }
    private static float clamp(float x,float a,float b) { return Math.max(a,Math.min(b,x)); }
    private static float wrap(float x,float min,float max) {
        float span=max-min; float v=(x-min)%span; if(v<0)v+=span; return min+v;
    }
}
