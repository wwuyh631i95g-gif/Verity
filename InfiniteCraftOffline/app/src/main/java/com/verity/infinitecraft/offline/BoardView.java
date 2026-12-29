package com.verity.infinitecraft.offline;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

public class BoardView extends View {
    private final MainActivity host;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private boolean worldMode = false;
    private long selectedId = -1;
    private CraftNode dragging;
    private float downX, downY, offsetX, offsetY;
    private boolean moved;

    public BoardView(Context context, MainActivity host) {
        super(context);
        this.host = host;
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private float dp(float value) { return value * density; }
    public void setWorldMode(boolean value) { worldMode = value; invalidate(); }
    public void setSelected(long id) { selectedId = id; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w=getWidth(), h=getHeight();
        if (w<=0 || h<=0) return;
        c.drawColor(0xff111c29);
        p.setColor(0x1d8daec6);
        p.setStrokeWidth(dp(1));
        for (float x=0; x<w; x+=dp(34)) c.drawLine(x,0,x,h,p);
        for (float y=0; y<h; y+=dp(34)) c.drawLine(0,y,w,y,p);
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        p.setTextSize(dp(10));
        p.setColor(0xff91a9bd);
        c.drawText(worldMode ? "ЖИВОЙ МИР · 2D" : "ПОЛЕ СОЕДИНЕНИЙ",dp(13),dp(20),p);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText("ПЕРЕТАСКИВАЙ ПАЛЬЦЕМ",w-dp(13),dp(20),p);
        p.setTextAlign(Paint.Align.LEFT);

        for (CraftNode node : host.nodes) {
            CraftItem item=host.inventory.get(node.itemName);
            if (item==null) continue;
            float x=node.x*w, y=node.y*h;
            boolean selected=node.id==selectedId;
            if (worldMode) drawWorldItem(c,item,x,y,selected);
            else drawWordItem(c,item,x,y,selected);
        }
    }

    private void drawWordItem(Canvas c,CraftItem item,float x,float y,boolean selected) {
        float ww=dp(122), hh=dp(62);
        RectF r=new RectF(x-ww/2,y-hh/2,x+ww/2,y+hh/2);
        p.setColor(0x90050b12); c.drawRoundRect(new RectF(r.left+dp(2),r.top+dp(4),r.right+dp(2),r.bottom+dp(4)),dp(15),dp(15),p);
        p.setColor(0xff233549); c.drawRoundRect(r,dp(15),dp(15),p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(selected?2.5f:1.2f));
        p.setColor(selected?Color.WHITE:item.color); c.drawRoundRect(r,dp(15),dp(15),p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(item.color); c.drawCircle(x-ww/2+dp(13),y,dp(4),p);
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        p.setTextSize(dp(13)); p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE);
        String label=item.name.length()>16?item.name.substring(0,15)+"…":item.name;
        c.drawText(label,x+dp(3),y+dp(4),p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawWorldItem(Canvas c,CraftItem item,float x,float y,boolean selected) {
        long tick=System.currentTimeMillis()/300L;
        float phase=(tick%2==0?1f:-1f);
        float bounce=(float)Math.sin(System.currentTimeMillis()/410.0 + item.name.hashCode()%9)*dp(2.2f);
        float size=dp(82);
        p.setColor((item.color&0x00ffffff)|0x33000000);
        c.drawCircle(x,y+bounce,size*.60f,p);
        c.save(); c.translate(x,y+bounce); c.scale(size/100f,size/100f);
        switch(item.kind) {
            case RecipeEngine.WATER: drawWater(c,phase); break;
            case RecipeEngine.FIRE: drawFire(c,phase); break;
            case RecipeEngine.EARTH:
            case RecipeEngine.STONE: drawStone(c,phase); break;
            case RecipeEngine.AIR:
            case RecipeEngine.WEATHER:
            case RecipeEngine.SKY: drawCloud(c,phase); break;
            case RecipeEngine.PLANT: drawPlant(c,phase); break;
            case RecipeEngine.ANIMAL: drawAnimal(c,item.name,phase); break;
            case RecipeEngine.FOOD: drawFood(c,item.name,phase); break;
            case RecipeEngine.TECH: drawTech(c,phase); break;
            case RecipeEngine.SOCIAL: drawSocial(c,phase); break;
            case RecipeEngine.MUSIC: drawMusic(c,phase); break;
            case RecipeEngine.MYTH:
            case RecipeEngine.MAGIC: drawMyth(c,phase); break;
            case RecipeEngine.MEME: drawMeme(c,item.name,phase); break;
            case RecipeEngine.METAL: drawMetal(c,phase); break;
            case RecipeEngine.VEHICLE: drawVehicle(c,phase); break;
            case RecipeEngine.BUILDING:
            case RecipeEngine.PLACE: drawBuilding(c,phase); break;
            default: drawUnknown(c,item,phase); break;
        }
        c.restore();

        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        p.setTextSize(dp(12)); p.setTextAlign(Paint.Align.CENTER); p.setColor(0xfff0f5fa);
        p.setShadowLayer(dp(4),0,dp(2),Color.BLACK);
        String label=item.name.length()>18?item.name.substring(0,17)+"…":item.name;
        c.drawText(label,x,y+dp(55)+bounce,p);
        p.clearShadowLayer();
        if(selected) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(Color.WHITE);
            c.drawCircle(x,y,dp(57),p); p.setStyle(Paint.Style.FILL);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawWater(Canvas c,float phase) {
        p.setColor(0xff50bce8); p.setStyle(Paint.Style.FILL);
        c.drawOval(-44,5,44,42,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xffb8eeff);
        for(int i=0;i<3;i++) {
            float yy=-19+i*18+phase*2;
            Path w=new Path(); w.moveTo(-40,yy); w.cubicTo(-22,yy-12,-8,yy+11,8,yy);
            w.cubicTo(22,yy-10,32,yy+7,42,yy); c.drawPath(w,p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawFire(Canvas c,float phase) {
        Path flame=new Path();
        flame.moveTo(0,-48); flame.cubicTo(12,-25,42,-20,34,13);
        flame.cubicTo(29,43,9,47,-12,40); flame.cubicTo(-43,28,-27,-12,-12,-25);
        flame.cubicTo(-12,-7,0,2,0,2); flame.cubicTo(9,-18,-4,-31,0,-48);
        p.setColor(0xffff8c38); c.drawPath(flame,p);
        Path inner=new Path(); inner.moveTo(6,-6); inner.cubicTo(24,16,13,35,-1,35);
        inner.cubicTo(-18,34,-17,13,-5,1); inner.cubicTo(-2,-3,3,-7,6,-6);
        p.setColor(0xffffe08a); c.drawPath(inner,p);
        p.setColor(0xffffc45c); c.drawCircle(-14,-42+phase*2,4,p);
    }

    private void drawStone(Canvas c,float phase) {
        Path rock=new Path(); rock.moveTo(-45,34); rock.lineTo(-34,-21); rock.lineTo(-7,-44);
        rock.lineTo(24,-29); rock.lineTo(45,28); rock.lineTo(21,43); rock.close();
        p.setColor(0xff899baa); c.drawPath(rock,p);
        p.setColor(0xffc7d1dc); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4);
        c.drawLine(-30,-18,-7,-37,p); c.drawLine(-7,-37,17,-23+phase*2,p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawCloud(Canvas c,float phase) {
        p.setColor(0xffb9d1e0);
        c.drawCircle(-23,2,22,p); c.drawCircle(0,-15,28,p); c.drawCircle(25,2,20,p);
        c.drawRoundRect(-42,-3,43,25,15,15,p);
        p.setColor(0x99ffffff); c.drawCircle(-10,-19,8,p);
    }

    private void drawPlant(Canvas c,float phase) {
        p.setColor(0xff88603f); c.drawRoundRect(-8,8,8,47,5,5,p);
        p.setColor(0xff51a76d); c.drawCircle(0,-20,26,p);
        c.drawCircle(-22,-5,18,p); c.drawCircle(22,-5,18,p);
        p.setColor(0xffb6e68d); c.drawCircle(-10,-28,8,p);
        p.setColor(0xffffd66b); c.drawCircle(23,-34+phase*2,5,p);
    }

    private void drawAnimal(Canvas c,String name,float phase) {
        String n=RecipeEngine.norm(name);
        if(n.contains("рыб")||n.contains("акул")||n.contains("дельфин")||n.contains("кит")) {
            p.setColor(0xff59b8c5); c.drawOval(-33,-21,31,22,p);
            Path tail=new Path(); tail.moveTo(26,0); tail.lineTo(47,-20); tail.lineTo(47,20); tail.close(); c.drawPath(tail,p);
            p.setColor(Color.WHITE); c.drawCircle(-20,-8,5,p);
            p.setColor(0xff173042); c.drawCircle(-19,-8,2.4f,p);
        } else if(n.contains("птиц")||n.contains("сова")||n.contains("ворон")||n.contains("орел")||n.contains("орёл")) {
            p.setColor(0xffd49d55); c.drawOval(-28,-28,28,30,p);
            p.setColor(0xfff0c77b); Path wing=new Path(); wing.moveTo(-5,-5); wing.cubicTo(-55,-33,-42,25,-5,15); wing.close(); c.drawPath(wing,p);
            p.setColor(0xffffdd71); Path beak=new Path(); beak.moveTo(25,-3); beak.lineTo(43,4); beak.lineTo(25,11); beak.close(); c.drawPath(beak,p);
            p.setColor(Color.WHITE); c.drawCircle(13,-9,5,p); p.setColor(Color.BLACK); c.drawCircle(14,-9,2,p);
        } else {
            p.setColor(0xffd7a56c); c.drawRoundRect(-28,-19,28,32,14,14,p);
            c.drawCircle(-17,-28,10,p); c.drawCircle(17,-28,10,p);
            p.setColor(0xff523d36); c.drawCircle(-13,-3,3,p); c.drawCircle(13,-3,3,p);
            p.setColor(0xffffc3a6); c.drawOval(-8,2,8,13,p);
        }
        p.setColor(0x55ffffff); c.drawCircle(-12,-15+phase*2,4,p);
    }

    private void drawFood(Canvas c,String name,float phase) {
        String n=RecipeEngine.norm(name);
        if(n.contains("яблок")||n.contains("груш")||n.contains("персик")) {
            p.setColor(0xffe45a58); c.drawOval(-30,-28,30,30,p);
            p.setColor(0xff6ba768); c.drawOval(0,-42,24,-29,p);
            p.setColor(0xff76523c); p.setStrokeWidth(5); c.drawLine(0,-27,2,-42,p);
        } else if(n.contains("пицц")) {
            Path slice=new Path(); slice.moveTo(0,-42); slice.lineTo(42,34); slice.quadTo(0,50,-42,34); slice.close();
            p.setColor(0xffeac36e); c.drawPath(slice,p);
            p.setColor(0xffda684a); c.drawCircle(-8,11,7,p); c.drawCircle(15,18,6,p);
            p.setColor(0xff6eaa63); c.drawCircle(3,-2,5,p);
        } else {
            p.setColor(0xffeabf75); c.drawRoundRect(-34,-27,34,27,10,10,p);
            p.setColor(0xfff6df9e); for(int i=-2;i<=2;i++) c.drawCircle(i*12,-8+phase*2,3,p);
        }
    }

    private void drawTech(Canvas c,float phase) {
        p.setColor(0xff202c3b); c.drawRoundRect(-31,-47,31,47,10,10,p);
        p.setColor(0xff75c8e8); c.drawRoundRect(-24,-34,24,32,5,5,p);
        p.setColor(0xfff7f8ff); c.drawCircle(0,39,3,p);
        p.setColor(0x99ffffff); c.drawRoundRect(-17,-26+phase*2,17,-20+phase*2,3,3,p);
    }

    private void drawSocial(Canvas c,float phase) {
        p.setColor(0xff182738); c.drawRoundRect(-40,-39,40,39,17,17,p);
        p.setColor(0xff68c9e8); c.drawCircle(0,-2,24,p);
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD)); p.setTextSize(34);
        c.drawText("♪",0,10+phase*2,p); p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawMusic(Canvas c,float phase) {
        p.setColor(0xffb697e8); c.drawCircle(-21,25,12,p); c.drawCircle(12,16,12,p);
        p.setStrokeWidth(8); p.setStrokeCap(Paint.Cap.ROUND); c.drawLine(-9,25,-9,-35,p);
        c.drawLine(24,16,24,-43,p); c.drawLine(-9,-35,24,-43+phase*2,p);
    }

    private void drawMyth(Canvas c,float phase) {
        p.setColor(0xffd5a45d); c.drawCircle(0,-17,24,p);
        p.setColor(0xffefe0b3); Path crown=new Path(); crown.moveTo(-28,-30); crown.lineTo(-23,-53);
        crown.lineTo(-8,-39); crown.lineTo(0,-57); crown.lineTo(10,-39); crown.lineTo(25,-53);
        crown.lineTo(28,-29); crown.close(); c.drawPath(crown,p);
        p.setColor(0xff6b91cb); c.drawRoundRect(-27,8,27,47,12,12,p);
        p.setColor(0xffffe47a); p.setStrokeWidth(6); c.drawLine(28,-48+phase*3,11,18,p);
        c.drawLine(18,-29,42,-29,p);
    }

    private void drawMeme(Canvas c,String name,float phase) {
        p.setColor(0xffefb45f); c.drawRoundRect(-38,-31,38,31,18,18,p);
        p.setColor(0xff3d394b); c.drawCircle(-14,-5,5,p); c.drawCircle(14,-5,5,p);
        p.setStrokeWidth(4); p.setStyle(Paint.Style.STROKE);
        c.drawArc(-14,0,14,21,10,160,false,p); p.setStyle(Paint.Style.FILL);
        p.setColor(0xfff5e3bf); c.drawCircle(0,-37+phase*2,5,p);
    }

    private void drawMetal(Canvas c,float phase) {
        p.setColor(0xff9aaab8); c.drawRoundRect(-34,-32,34,32,9,9,p);
        p.setColor(0xffdce7ec); c.drawRoundRect(-24,-23,23,-12,5,5,p);
        p.setColor(0xff677c8c); c.drawRect(-22,0+phase,22,6+phase,p);
    }

    private void drawVehicle(Canvas c,float phase) {
        p.setColor(0xff5797cd);
        Path body=new Path(); body.moveTo(-42,14); body.lineTo(-31,-10); body.lineTo(-9,-25);
        body.lineTo(20,-25); body.lineTo(39,7); body.lineTo(42,19); body.close(); c.drawPath(body,p);
        p.setColor(0xffbfe8f3); c.drawRoundRect(-12,-19,15,-3,5,5,p);
        p.setColor(0xff263746); c.drawCircle(-23,20,10,p); c.drawCircle(25,20,10,p);
        p.setColor(0xffc4ced4); c.drawCircle(-23,20,4,p); c.drawCircle(25,20,4,p);
    }

    private void drawBuilding(Canvas c,float phase) {
        p.setColor(0xff9aa9b9); c.drawRect(-34,-33,34,43,p);
        p.setColor(0xffd4bd86); c.drawRect(-42,-40,42,-30,p);
        p.setColor(0xff78a6c8);
        for(int row=0;row<3;row++) for(int col=0;col<3;col++)
            c.drawRoundRect(-24+col*18,-21+row*19, -13+col*18,-10+row*19,3,3,p);
        p.setColor(0xff765943); c.drawRect(-7,21,7,43,p);
    }

    private void drawUnknown(Canvas c,CraftItem item,float phase) {
        int base=item.color;
        p.setColor(base); c.drawCircle(0,0,32,p);
        p.setColor(0x88ffffff); c.drawCircle(-12,-13,10,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4);
        p.setColor(0xfff4f4f4);
        c.drawArc(-22,-22,22,22,(phase>0?20:200),130,false,p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff263746); c.drawCircle(12,5,4,p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float w=getWidth(), h=getHeight();
        if(w<=0||h<=0) return true;
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX=e.getX(); downY=e.getY(); dragging=findNode(downX,downY); moved=false;
                if(dragging!=null) {
                    offsetX=downX-dragging.x*w; offsetY=downY-dragging.y*h;
                    selectedId=dragging.id; invalidate();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if(dragging!=null) {
                    if(Math.abs(e.getX()-downX)+Math.abs(e.getY()-downY)>dp(8)) moved=true;
                    if(moved) {
                        dragging.x=clamp((e.getX()-offsetX)/w);
                        dragging.y=clamp((e.getY()-offsetY)/h);
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if(dragging!=null) {
                    CraftNode finished=dragging; dragging=null;
                    if(moved) {
                        CraftNode other=findOverlapping(finished);
                        if(other!=null) host.combineNodes(finished,other);
                        else host.onNodeMoved();
                    } else host.onNodeTapped(finished);
                } else host.onEmptyBoardTap(clamp(e.getX()/w),clamp(e.getY()/h));
                performClick(); return true;
            case MotionEvent.ACTION_CANCEL: dragging=null; moved=false; return true;
        }
        return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    private CraftNode findNode(float x,float y) {
        float radius=dp(worldMode?58:70);
        for(int i=host.nodes.size()-1;i>=0;i--) {
            CraftNode n=host.nodes.get(i);
            float dx=x-n.x*getWidth(), dy=y-n.y*getHeight();
            if(dx*dx+dy*dy<=radius*radius) return n;
        }
        return null;
    }

    private CraftNode findOverlapping(CraftNode source) {
        float radius=dp(worldMode?105:120);
        for(int i=host.nodes.size()-1;i>=0;i--) {
            CraftNode n=host.nodes.get(i); if(n.id==source.id) continue;
            float dx=(source.x-n.x)*getWidth(),dy=(source.y-n.y)*getHeight();
            if(dx*dx+dy*dy<radius*radius) return n;
        }
        return null;
    }

    private float clamp(float v) { return Math.max(.07f,Math.min(.93f,v)); }
}
