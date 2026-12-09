package com.verity.tinycraft3d;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

public final class MainActivity extends Activity {
    public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        setContentView(new World(this));
    }

    static final class World extends View {
        final byte[] map = new byte[256];
        final Paint p = new Paint(3);
        float x=8.5f, z=8.5f, a, jx, jy, lx, ly, w, h;
        int joy=-1, look=-1, tx=-1, tz, bx, bz;
        long frame;

        World(Context c) {
            super(c);
            for (int i=0;i<256;i++) {
                int xx=i&15, zz=i>>4, n=(xx*7+zz*13+xx*zz*3)%11;
                map[i]=(byte)(n<3 ? 1+n%3 : 0);
            }
            for (int xx=5;xx<12;xx++) for (int zz=5;zz<12;zz++)
                map[zz*16+xx]=0;
        }

        protected void onDraw(Canvas c) {
            w=getWidth(); h=getHeight();
            long now=System.nanoTime();
            float dt=frame==0?.016f:Math.min(.04f,(now-frame)/1000000000f);
            frame=now; move(dt);
            float mid=h*.48f, step=8;
            c.drawColor(0xff9bc9df);
            p.setColor(0xff647d51);
            c.drawRect(0,mid,w,h,p);
            p.setTextAlign(Paint.Align.CENTER);
            for (int sx=4;sx<w;sx+=step) {
                float off=(sx/w-.5f)*1.25f, sn=(float)Math.sin(a+off), cs=(float)Math.cos(a+off);
                float d=.2f; int v=0;
                for (;d<13;d+=.12f) {
                    int xx=(int)(x+sn*d), zz=(int)(z+cs*d);
                    if (xx<0||xx>15||zz<0||zz>15) { v=3; break; }
                    v=map[zz*16+xx];
                    if (v>0) break;
                }
                if (v==0) continue;
                float dist=Math.max(.35f,d*(float)Math.cos(off));
                float size=Math.min(h*1.4f, h*.33f*v/dist);
                float top=mid-size, bottom=mid+size*.22f;
                float fs=Math.max(7,Math.min(19,180/dist));
                p.setTextSize(fs);
                for (float yy=top;yy<bottom;yy+=fs*.83f) {
                    float f=(yy-top)/Math.max(1,bottom-top);
                    p.setColor(f<.18f?0xff8ad45d:f<.72f?0xffd0d5d0:0xff9a805d);
                    c.drawText(f<.18f?"A":f<.72f?"1":":",sx,yy+fs,p);
                }
            }

            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(15);
            p.setColor(0xff142b34);
            c.drawText("A1",12,24,p);
            p.setColor(0xddffffff);
            c.drawText("X",w-52,h*.80f,p);
            c.drawText("+",w-28,h*.94f,p);
            float r=Math.min(w,h)*.11f, cx=w*.17f, cy=h*.82f;
            p.setColor(0x55303b47);
            c.drawCircle(cx,cy,r,p);
            p.setColor(0xccedf4f7);
            c.drawCircle(cx+jx*r,cy+jy*r,r*.35f,p);
            postInvalidateOnAnimation();
        }

        void move(float dt) {
            float f=-jy, s=jx, len=(float)Math.sqrt(f*f+s*s);
            if(len>1){f/=len;s/=len;}
            float nx=x+((float)Math.sin(a)*f+(float)Math.cos(a)*s)*dt*3;
            float nz=z+((float)Math.cos(a)*f-(float)Math.sin(a)*s)*dt*3;
            if(open(nx,z)) x=nx;
            if(open(x,nz)) z=nz;
        }

        boolean open(float xx,float zz) {
            int ix=(int)xx, iz=(int)zz;
            return ix>=0&&ix<16&&iz>=0&&iz<16&&map[iz*16+ix]==0;
        }

        void cast() {
            tx=-1;
            int px=(int)x, pz=(int)z;
            float sn=(float)Math.sin(a), cs=(float)Math.cos(a);
            for(float d=.2f;d<6;d+=.08f) {
                int xx=(int)(x+sn*d), zz=(int)(z+cs*d);
                if(xx<0||xx>15||zz<0||zz>15) return;
                int v=map[zz*16+xx];
                if(v>0){tx=xx;tz=zz;bx=px;bz=pz;return;}
                px=xx;pz=zz;
            }
        }

        void hit(boolean put) {
            cast();
            if(tx<0)return;
            int i=tz*16+tx;
            if(put) {
                int j=bz*16+bx;
                if(map[j]<3)map[j]++;
            } else if(map[i]>0) map[i]--;
        }

        public boolean onTouchEvent(MotionEvent e) {
            int act=e.getActionMasked(), k=e.getActionIndex(), id=e.getPointerId(k);
            float xx=e.getX(k), yy=e.getY(k);
            if(act==MotionEvent.ACTION_DOWN) {
                if(xx>w*.78f&&yy>h*.68f){hit(yy>h*.84f);return true;}
                if(xx<w*.4f&&yy>h*.6f){joy=id;joy(xx,yy);}
                else {look=id;lx=xx;ly=yy;}
                return true;
            }
            if(act==MotionEvent.ACTION_MOVE) {
                for(int i=0;i<e.getPointerCount();i++){
                    int q=e.getPointerId(i); float px=e.getX(i),py=e.getY(i);
                    if(q==joy)joy(px,py);
                    if(q==look){a+=(px-lx)*.008f;lx=px;ly=py;}
                }
                return true;
            }
            if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_POINTER_UP||act==MotionEvent.ACTION_CANCEL) {
                if(id==joy||act==MotionEvent.ACTION_CANCEL){joy=-1;jx=jy=0;}
                if(id==look||act==MotionEvent.ACTION_CANCEL)look=-1;
            }
            return true;
        }

        void joy(float xx,float yy) {
            float r=Math.min(w,h)*.11f;
            jx=Math.max(-1,Math.min(1,(xx-w*.17f)/r));
            jy=Math.max(-1,Math.min(1,(yy-h*.82f)/r));
        }
    }
}
