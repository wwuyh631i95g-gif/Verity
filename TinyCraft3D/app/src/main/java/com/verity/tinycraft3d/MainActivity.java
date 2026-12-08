package com.verity.tinycraft3d;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;

public final class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        setContentView(new Game(this));
    }

    static final class Game extends View {
        private static final int X = 16, Y = 4, Z = 16;
        private final byte[][][] world = new byte[X][Y][Z];
        private final Paint paint = new Paint(3);
        private final Path path = new Path();
        private final ArrayList<Face> faces = new ArrayList<>();

        private float px = 8.5f, py = 2.15f, pz = 2.5f;
        private float yaw, pitch = -0.16f;
        private float sy, cy, sp, cp, focal, sw, sh;
        private float joyX, joyY, lastX, lastY;
        private long lastFrame;
        private int joyId = -1, lookId = -1;
        private long ticks;

        Game(Context context) {
            super(context);
            setFocusable(true);
            for (int x = 0; x < X; x++) {
                for (int z = 0; z < Z; z++) {
                    int height = 1 + (((x * 13 + z * 17 + x * z * 3) % 29) == 0 ? 1 : 0);
                    for (int y = 0; y < height; y++) world[x][y][z] = (byte)(y == height - 1 ? 1 : 2);
                }
            }
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            long now = System.nanoTime();
            float dt = lastFrame == 0 ? 0.016f : Math.min(0.04f, (now - lastFrame) / 1000000000f);
            lastFrame = now;
            move(dt);

            sw = getWidth();
            sh = getHeight();
            sy = (float)Math.sin(yaw);
            cy = (float)Math.cos(yaw);
            sp = (float)Math.sin(pitch);
            cp = (float)Math.cos(pitch);
            focal = Math.min(sw, sh) * 0.92f;

            c.drawColor(0xFF9CCFE8);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF719653);
            c.drawRect(0, sh * 0.62f, sw, sh, paint);

            faces.clear();
            collectFaces();
            Collections.sort(faces, (a, b) -> Float.compare(b.depth, a.depth));
            for (Face f : faces) {
                path.reset();
                path.moveTo(f.xy[0], f.xy[1]);
                path.lineTo(f.xy[2], f.xy[3]);
                path.lineTo(f.xy[4], f.xy[5]);
                path.lineTo(f.xy[6], f.xy[7]);
                path.close();
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(f.color);
                c.drawPath(path, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1f);
                paint.setColor(0x332B3028);
                c.drawPath(path, paint);
            }

            drawHud(c);
            ticks++;
            postInvalidateOnAnimation();
        }

        private void move(float dt) {
            float forward = -joyY, side = joyX;
            float length = (float)Math.sqrt(forward * forward + side * side);
            if (length > 1f) { forward /= length; side /= length; }
            if (length > 0.08f) {
                float speed = 3.6f * dt;
                float nx = px + (sy * forward + cy * side) * speed;
                float nz = pz + (cy * forward - sy * side) * speed;
                if (air((int)Math.floor(nx), (int)Math.floor(py), (int)Math.floor(pz))) px = clamp(nx, 0.7f, X - 0.7f);
                if (air((int)Math.floor(px), (int)Math.floor(py), (int)Math.floor(nz))) pz = clamp(nz, 0.7f, Z - 0.7f);
            }
        }

        private void collectFaces() {
            for (int x = 0; x < X; x++) for (int y = 0; y < Y; y++) for (int z = 0; z < Z; z++) {
                int type = world[x][y][z];
                if (type == 0) continue;
                boolean grass = type == 1;
                int top = grass ? 0xFF70AE4C : 0xFF92989A;
                int a = grass ? 0xFF8A603D : 0xFF747B7E;
                int b = grass ? 0xFF9C7047 : 0xFF858C8E;
                int d = grass ? 0xFF765136 : 0xFF646C70;

                if (air(x, y + 1, z))
                    face(x,y+1,z, x+1,y+1,z, x+1,y+1,z+1, x,y+1,z+1, top);
                if (air(x-1,y,z))
                    face(x,y,z, x,y+1,z, x,y+1,z+1, x,y,z+1, a);
                if (air(x+1,y,z))
                    face(x+1,y,z+1, x+1,y+1,z+1, x+1,y+1,z, x+1,y,z, b);
                if (air(x,y,z-1))
                    face(x+1,y,z, x+1,y+1,z, x,y+1,z, x,y,z, d);
                if (air(x,y,z+1))
                    face(x,y,z+1, x,y+1,z+1, x+1,y+1,z+1, x+1,y,z+1, a);
            }
        }

        private void face(float x1,float y1,float z1, float x2,float y2,float z2,
                          float x3,float y3,float z3, float x4,float y4,float z4, int color) {
            float[] q = new float[3];
            float[] xy = new float[8];
            if (!project(x1,y1,z1,q)) return;
            xy[0]=q[0]; xy[1]=q[1]; float depth=q[2];
            if (!project(x2,y2,z2,q)) return;
            xy[2]=q[0]; xy[3]=q[1]; depth+=q[2];
            if (!project(x3,y3,z3,q)) return;
            xy[4]=q[0]; xy[5]=q[1]; depth+=q[2];
            if (!project(x4,y4,z4,q)) return;
            xy[6]=q[0]; xy[7]=q[1]; depth+=q[2];
            faces.add(new Face(depth * 0.25f, color, xy));
        }

        private boolean project(float x,float y,float z,float[] out) {
            float dx=x-px, dy=y-py, dz=z-pz;
            float right=dx*cy-dz*sy;
            float forward=dx*sy+dz*cy;
            float up=dy*cp-forward*sp;
            float depth=dy*sp+forward*cp;
            if (depth < 0.12f) return false;
            out[0]=sw*0.5f+right*focal/depth;
            out[1]=sh*0.45f-up*focal/depth;
            out[2]=depth;
            return true;
        }

        private boolean air(int x,int y,int z) {
            return x<0 || x>=X || y<0 || y>=Y || z<0 || z>=Z || world[x][y][z]==0;
        }

        private int[] target() {
            float dx=sy*cp, dy=sp, dz=cy*cp;
            int lx=(int)Math.floor(px), ly=(int)Math.floor(py), lz=(int)Math.floor(pz);
            for (float t=0.2f; t<6.0f; t+=0.07f) {
                int x=(int)Math.floor(px+dx*t);
                int y=(int)Math.floor(py+dy*t);
                int z=(int)Math.floor(pz+dz*t);
                if (x<0 || x>=X || y<0 || y>=Y || z<0 || z>=Z) return null;
                if (world[x][y][z]!=0) return new int[]{x,y,z,lx,ly,lz};
                lx=x; ly=y; lz=z;
            }
            return null;
        }

        private void breakBlock() {
            int[] t=target();
            if (t!=null) world[t[0]][t[1]][t[2]]=0;
        }

        private void placeBlock() {
            int[] t=target();
            if (t==null) return;
            int x=t[3], y=t[4], z=t[5];
            float dx=x+0.5f-px, dz=z+0.5f-pz;
            if (!air(x,y,z) || dx*dx+dz*dz<1.5f) return;
            world[x][y][z]=1;
        }

        private void drawHud(Canvas c) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xDD12202A);
            c.drawRoundRect(12, 12, 172, 43, 10, 10, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(17);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText("TINYCRAFT 3D", 92, 33, paint);
            paint.setTextSize(12);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setColor(0xEE20313A);
            c.drawText("Свайп — обзор • слева — ходьба", 14, 61, paint);

            float cx=sw*0.5f, cyy=sh*0.45f;
            paint.setColor(0xEEFFFFFF);
            paint.setStrokeWidth(2.2f);
            c.drawLine(cx-9,cyy,cx-3,cyy,paint);
            c.drawLine(cx+3,cyy,cx+9,cyy,paint);
            c.drawLine(cx,cyy-9,cx,cyy-3,paint);
            c.drawLine(cx,cyy+3,cx,cyy+9,paint);

            float radius=joyRadius();
            float jx=sw*0.18f, jy=sh*0.81f;
            paint.setColor(0x55303B47);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(jx,jy,radius,paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            paint.setColor(0xAFFFFFFF);
            c.drawCircle(jx,jy,radius,paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xCCEDF4F7);
            c.drawCircle(jx+joyX*radius,jy+joyY*radius,radius*0.37f,paint);

            button(c, true, "ЛОМАТЬ");
            button(c, false, "СТАВИТЬ");
        }

        private void button(Canvas c, boolean destroy, String label) {
            float h=50, w=Math.min(138,sw*0.34f);
            float left=sw-w-13;
            float top=destroy ? sh-h*2-25 : sh-h-13;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xE51A2C38);
            c.drawRoundRect(left,top,left+w,top+h,12,12,paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(15);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(label,left+w/2,top+31,paint);
        }

        private float joyRadius() { return Math.max(34,Math.min(sw,sh)*0.13f); }

        private void updateJoy(float x,float y) {
            float r=joyRadius();
            joyX=clamp((x-sw*0.18f)/r,-1,1);
            joyY=clamp((y-sh*0.81f)/r,-1,1);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            int action=e.getActionMasked();
            int index=e.getActionIndex();
            int id=e.getPointerId(index);
            float x=e.getX(index), y=e.getY(index);

            if (action==MotionEvent.ACTION_DOWN) {
                float bw=Math.min(138,sw*0.34f), left=sw-bw-13, h=50;
                if (x>=left && y>=sh-h*2-25 && y<=sh-h-25) {
                    breakBlock(); invalidate(); return true;
                }
                if (x>=left && y>=sh-h-13 && y<=sh-13) {
                    placeBlock(); invalidate(); return true;
                }
                if (x<sw*0.40f && y>sh*0.58f) {
                    joyId=id; updateJoy(x,y);
                } else {
                    lookId=id; lastX=x; lastY=y;
                }
                return true;
            }
            if (action==MotionEvent.ACTION_MOVE) {
                for (int i=0;i<e.getPointerCount();i++) {
                    int pid=e.getPointerId(i);
                    if (pid==joyId) updateJoy(e.getX(i),e.getY(i));
                    if (pid==lookId) {
                        float nx=e.getX(i), ny=e.getY(i);
                        yaw+=(nx-lastX)*0.008f;
                        pitch=clamp(pitch-(ny-lastY)*0.008f,-0.85f,0.85f);
                        lastX=nx; lastY=ny;
                    }
                }
                return true;
            }
            if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP || action==MotionEvent.ACTION_CANCEL) {
                if (id==joyId || action==MotionEvent.ACTION_CANCEL) {
                    joyId=-1; joyX=0; joyY=0;
                }
                if (id==lookId || action==MotionEvent.ACTION_CANCEL) lookId=-1;
                return true;
            }
            return true;
        }

        private static float clamp(float v,float lo,float hi) {
            return Math.max(lo,Math.min(hi,v));
        }

        static final class Face {
            final float depth;
            final int color;
            final float[] xy;
            Face(float d,int c,float[] p) { depth=d; color=c; xy=p; }
        }
    }
}
