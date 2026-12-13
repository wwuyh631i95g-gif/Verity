package com.verity.superbirdjump;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public final class BirdJumpView extends View {
    private static final float W=400f, FLOOR=86f;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Random random=new Random();
    private final List<Pipe> pipes=new ArrayList<>();
    private final Runnable frame=this::tick;
    private float worldH=800f, birdY, birdVY, wing, clouds, ground;
    private long lastFrame;
    private int score,best,state=0;
    private boolean running;
    private static final class Pipe { float x,gap; boolean scored; Pipe(float x,float gap){this.x=x;this.gap=gap;} }
    public BirdJumpView(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);reset();}
    public void resumeGame(){running=true;lastFrame=SystemClock.uptimeMillis();handler.removeCallbacks(frame);handler.post(frame);}
    public void pauseGame(){running=false;handler.removeCallbacks(frame);}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();resumeGame();}
    @Override protected void onDetachedFromWindow(){pauseGame();super.onDetachedFromWindow();}
    private void tick(){
        if(!running)return;
        long now=SystemClock.uptimeMillis(); float dt=Math.min(.035f,Math.max(.001f,(now-lastFrame)/1000f)); lastFrame=now;
        update(dt); invalidate(); handler.postDelayed(frame,16);
    }
    private void reset(){score=0;birdY=worldH*.43f;birdVY=0;wing=0;state=0;pipes.clear();addPipe(W+80);addPipe(W+325);}
    private void addPipe(float x){float lo=190,hi=Math.max(lo+1,worldH-FLOOR-205);pipes.add(new Pipe(x,lo+random.nextFloat()*(hi-lo)));}
    private void update(float dt){
        clouds=(clouds+12*dt)%520;
        if(state!=1){wing+=dt*7;return;}
        birdVY+=1450*dt;birdY+=birdVY*dt;wing+=dt*15;ground=(ground+175*dt)%48;
        float speed=178+Math.min(score*1.6f,90);
        for(Pipe q:pipes){q.x-=speed*dt;if(!q.scored&&q.x+74<120){q.scored=true;score++;best=Math.max(best,score);}}
        if(!pipes.isEmpty()&&pipes.get(pipes.size()-1).x<W-125)addPipe(pipes.get(pipes.size()-1).x+245);
        Iterator<Pipe> it=pipes.iterator();while(it.hasNext())if(it.next().x< -100)it.remove();
        if(birdY+16>=worldH-FLOOR||birdY-16<=0){gameOver();return;}
        for(Pipe q:pipes){if(135>q.x&&105<q.x+74&&(birdY-14<q.gap-91||birdY+14>q.gap+91)){gameOver();return;}}
    }
    private void gameOver(){state=2;birdVY=0;}
    private void flap(){birdVY=-475;}
    @Override public boolean onTouchEvent(MotionEvent e){
        if(e.getAction()==MotionEvent.ACTION_DOWN){
            if(state==2){reset();state=1;flap();}
            else if(state==0){state=1;flap();}
            else flap();
            performClick();return true;
        } return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);worldH=Math.max(650,h/(w/W));reset();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float s=getWidth()/W;worldH=getHeight()/s;c.save();c.scale(s,s);
        background(c);for(Pipe q:pipes)pipe(c,q);ground(c);bird(c);hud(c);c.restore();
    }
    private void background(Canvas c){
        p.setShader(new android.graphics.LinearGradient(0,0,0,worldH,0xff70cdea,0xffd5f6ef,android.graphics.Shader.TileMode.CLAMP));c.drawRect(0,0,W,worldH,p);p.setShader(null);
        p.setColor(0xffffdf7b);c.drawCircle(315,105,42,p);
        p.setColor(0x66ffffff);
        for(int i=0;i<4;i++){float x=((i*145f-clouds+520)%520)-60,y=110+(i%2)*95;c.drawCircle(x,y,21,p);c.drawCircle(x+24,y-10,27,p);c.drawCircle(x+53,y,20,p);c.drawRoundRect(x-2,y-2,x+55,y+17,10,10,p);}
        p.setColor(0xff9ed98a);Path h=new Path();h.moveTo(0,worldH-FLOOR-15);h.cubicTo(80,worldH-FLOOR-110,150,worldH-FLOOR+20,245,worldH-FLOOR-52);h.cubicTo(310,worldH-FLOOR-100,355,worldH-FLOOR-40,400,worldH-FLOOR-74);h.lineTo(400,worldH-FLOOR);h.lineTo(0,worldH-FLOOR);h.close();c.drawPath(h,p);
    }
    private void pipe(Canvas c,Pipe q){
        float top=q.gap-91,bottom=q.gap+91;p.setColor(0xff278d42);c.drawRect(q.x+5,0,q.x+69,top,p);c.drawRect(q.x+5,bottom,q.x+69,worldH-FLOOR,p);
        p.setColor(0xff55c94f);c.drawRect(q.x+13,0,q.x+27,top,p);c.drawRect(q.x+13,bottom,q.x+27,worldH-FLOOR,p);
        p.setColor(0xff19753a);c.drawRoundRect(q.x,top-22,q.x+74,top+3,5,5,p);c.drawRoundRect(q.x,bottom-3,q.x+74,bottom+22,5,5,p);
        p.setColor(0xff80e55b);c.drawRect(q.x+5,top-17,q.x+16,top-1,p);c.drawRect(q.x+5,bottom+2,q.x+16,bottom+17,p);
    }
    private void ground(Canvas c){
        float y=worldH-FLOOR;p.setColor(0xffded08a);c.drawRect(0,y,W,worldH,p);p.setColor(0xff85c947);c.drawRect(0,y,W,y+13,p);p.setColor(0xff5eac38);c.drawRect(0,y+13,W,y+18,p);
        p.setColor(0xffc4a86b);for(int x=-48;x<W+48;x+=48){float xx=x-ground;c.drawRect(xx,y+34,xx+22,y+39,p);c.drawRect(xx+27,y+57,xx+38,y+62,p);}
    }
    private void bird(Canvas c){
        c.save();c.rotate(Math.max(-25,Math.min(70,birdVY*.055f)),120,birdY);
        p.setColor(0xffe6a51c);c.drawOval(98,birdY-19,143,birdY+17,p);p.setColor(0xffffd247);c.drawOval(105,birdY-20,139,birdY+13,p);
        p.setColor(0xffed9b24);float w=(float)Math.sin(wing)*5;c.drawOval(104,birdY-2-w,127,birdY+11-w,p);
        p.setColor(0xfff28a2e);Path b=new Path();b.moveTo(137,birdY-5);b.lineTo(155,birdY+1);b.lineTo(137,birdY+7);b.close();c.drawPath(b,p);
        p.setColor(0xffffffff);c.drawCircle(132,birdY-10,7,p);p.setColor(0xff252525);c.drawCircle(134,birdY-10,3,p);p.setColor(0xff9b5426);c.drawOval(91,birdY-4,102,birdY+8,p);c.restore();
    }
    private void hud(Canvas c){
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.create("sans-serif-black",android.graphics.Typeface.BOLD));p.setShadowLayer(3,2,3,0x99000000);p.setColor(0xffffffff);p.setTextSize(48);c.drawText(""+score,200,78,p);p.clearShadowLayer();
        if(state==0){p.setColor(0xff26364a);p.setTextSize(31);c.drawText("SUPER BIRD JUMP",200,worldH*.25f,p);p.setColor(-1);p.setTextSize(20);c.drawText("Tap to fly",200,worldH*.25f+38,p);button(c,"START",worldH*.25f+100);}
        else if(state==2){p.setColor(0x99000000);c.drawRoundRect(45,worldH*.31f,355,worldH*.68f,22,22,p);p.setColor(0xffffdd75);p.setTextSize(32);c.drawText("GAME OVER",200,worldH*.39f,p);p.setColor(-1);p.setTextSize(20);c.drawText("Score: "+score,200,worldH*.46f,p);c.drawText("Best: "+best,200,worldH*.50f,p);button(c,"PLAY AGAIN",worldH*.58f);}
        p.setTextAlign(Paint.Align.LEFT);
    }
    private void button(Canvas c,String label,float y){p.setColor(0xffee9e25);c.drawRoundRect(123,y-24,277,y+25,20,20,p);p.setColor(0xff7b461d);p.setTextSize(17);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);c.drawText(label,200,y+6,p);}
}
