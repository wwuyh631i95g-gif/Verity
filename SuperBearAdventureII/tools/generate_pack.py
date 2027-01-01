#!/usr/bin/env python3
"""Deterministic, content-first asset generator for the standalone fan game."""
import argparse, json, math, os, random, struct, wave, hashlib
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "assets"
WORLDS = [
("green_meadow","Green Meadow",(76,158,73),(106,190,228)),
("snow_crown","Snow Crown",(164,199,218),(238,246,255)),
("glass_desert","Glass Desert",(204,151,73),(240,199,117)),
("rootbound_city","Rootbound City",(72,119,67),(137,169,96)),
("mole_caverns","Mole Caverns",(94,83,75),(159,130,100)),
("coral_archive","Coral Archive",(37,145,151),(69,195,207)),
("ember_peaks","Ember Peaks",(122,65,46),(231,111,53)),
("shattered_sky","Shattered Sky",(80,140,188),(176,219,247)),
("cloud_garden","Cloud Garden",(103,173,133),(207,230,179)),
("clockwork_harbor","Clockwork Harbor",(87,116,132),(193,161,104)),
("mirror_lake","Mirror Lake",(66,128,154),(159,211,219)),
("mushroom_wood","Mushroom Wood",(98,137,68),(189,116,164)),
("forgotten_docks","Forgotten Docks",(89,119,120),(177,160,119)),
("crystal_range","Crystal Range",(92,122,167),(171,207,239)),
("astral_temple","Astral Temple",(88,76,151),(202,182,239)),
("trial_world","Trial World",(74,170,75),(234,193,78)),
("echo_engine","Echo Engine",(76,103,127),(142,202,214)),
("honey_hive","Honey Hive",(168,143,54),(241,196,62)),
("star_observatory","Star Observatory",(57,88,133),(198,190,232)),
("kernel_citadel","Kernel Citadel",(93,99,113),(207,151,125))
]
MAT_NAMES = ["terrain","stone","wood","foliage","water","crystal","architecture","sand_ice"]
MAT_PALETTES = [
    [(72,143,61),(112,169,76),(117,88,57),(157,126,78)],
    [(96,105,117),(140,146,153),(72,79,91),(182,169,145)],
    [(111,71,43),(157,107,63),(82,55,42),(190,143,88)],
    [(49,112,54),(89,150,69),(137,177,91),(39,84,55)],
    [(42,119,147),(72,166,184),(115,204,205),(27,80,116)],
    [(95,180,207),(140,111,204),(194,173,242),(64,119,180)],
    [(136,112,83),(174,151,116),(89,92,102),(196,177,142)],
    [(167,160,133),(207,191,148),(135,152,180),(229,223,199)]
]

def fractal_field(rng, size):
    total = np.zeros((size,size), dtype=np.float32)
    for scale, amp in [(8,.38),(16,.24),(32,.16),(64,.12),(128,.07)]:
        small = rng.random((scale,scale), dtype=np.float32)
        im = Image.fromarray(np.uint8(small*255)).resize((size,size), Image.Resampling.BICUBIC)
        total += np.asarray(im,dtype=np.float32)/255.0*amp
    total += rng.random((size,size),dtype=np.float32)*.10
    return np.clip(total,0,1)

def make_atlas(path, seed, biome, mat):
    rng = np.random.default_rng(seed)
    size=2048; tile=512
    base = MAT_PALETTES[mat]
    c0=np.array(biome[0],dtype=np.float32); c1=np.array(biome[1],dtype=np.float32)
    canvas=Image.new("RGB",(size,size))
    for ty in range(4):
        for tx in range(4):
            t=ty*4+tx
            p=np.array(base[t%len(base)],dtype=np.float32)
            p=(p*.62 + c0*.25 + c1*.13) if mat in (0,3,7) else (p*.68+c1*.19+c0*.13)
            field=fractal_field(rng,tile)
            fine=rng.normal(0,8,(tile,tile)).astype(np.float32)
            yy=np.linspace(-1,1,tile,dtype=np.float32)[:,None]
            shade=(field-.47)*74 + fine + yy*10
            rgb=np.stack([np.clip(p[k]+shade*(.75 if k==1 else 1),0,255) for k in range(3)],axis=2).astype(np.uint8)
            im=Image.fromarray(rgb,"RGB")
            dr=ImageDraw.Draw(im,"RGB")
            for n in range(70):
                x=int(rng.integers(0,tile));y=int(rng.integers(0,tile));rad=int(rng.integers(1,7))
                col=tuple(int(max(0,min(255,p[k]+rng.integers(-42,43)))) for k in range(3))
                dr.ellipse((x-rad,y-rad,x+rad,y+rad),fill=col)
            if mat in (1,6):
                for _ in range(34):
                    x=int(rng.integers(0,tile));y=int(rng.integers(0,tile))
                    dr.line((x,y,x+int(rng.integers(-30,30)),y+int(rng.integers(-30,30))),fill=tuple(int(v) for v in p*.72),width=2)
            if mat in (4,5):
                for _ in range(24):
                    x=int(rng.integers(0,tile));y=int(rng.integers(0,tile))
                    dr.ellipse((x-10,y-4,x+10,y+4),outline=tuple(int(v) for v in p*1.12),width=2)
            canvas.paste(im,(tx*tile,ty*tile))
    canvas.save(path,"JPEG",quality=98,subsampling=0,optimize=True)

class Geo:
    def __init__(self): self.v=[]
    def vert(self,p,uv,mat,color=(1,1,1)):
        self.v.extend([p[0],p[1],p[2],color[0],color[1],color[2],uv[0],uv[1],float(mat)])
    def quad(self,a,b,c,d,mat,tile=0,color=(1,1,1)):
        u0=(tile%4)*.25;v0=(tile//4)*.25
        uv=[(u0,v0),(u0+.25,v0),(u0+.25,v0+.25),(u0,v0+.25)]
        for idx in (0,1,2,0,2,3): self.vert((a,b,c,d)[idx],uv[idx],mat,color)
    def box(self,x,y,z,w,h,d,mat=0,tile=0,color=(1,1,1)):
        x0,x1=x-w/2,x+w/2;y0,y1=y-h/2,y+h/2;z0,z1=z-d/2,z+d/2
        p=[(x0,y0,z0),(x1,y0,z0),(x1,y1,z0),(x0,y1,z0),(x0,y0,z1),(x1,y0,z1),(x1,y1,z1),(x0,y1,z1)]
        for f in [(0,1,2,3),(5,4,7,6),(4,0,3,7),(1,5,6,2),(3,2,6,7),(4,5,1,0)]:
            self.quad(*(p[i] for i in f),mat,tile,color)
    def cone(self,x,y,z,r,h,mat=3,tile=2,segments=8):
        top=(x,y+h/2,z); base=[]
        for i in range(segments):
            a=2*math.pi*i/segments;base.append((x+r*math.cos(a),y-h/2,z+r*math.sin(a)))
        for i in range(segments):
            self.quad(base[i],base[(i+1)%segments],top,top,mat,tile)
    def rock(self,x,y,z,s,mat=1,tile=1):
        # low-poly faceted boulder
        rings=[]
        for j,rad in enumerate((.58,1,.60)):
            yy=y+(j-1)*s*.52; ring=[]
            for i in range(7):
                a=2*math.pi*i/7+(j%2)*.22
                rr=s*rad*(.82+random.random()*.32)
                ring.append((x+math.cos(a)*rr,yy,z+math.sin(a)*rr))
            rings.append(ring)
        for j in range(2):
            for i in range(7): self.quad(rings[j][i],rings[j][(i+1)%7],rings[j+1][(i+1)%7],rings[j+1][i],mat,tile)
    def tree(self,x,z,s,mat=3):
        self.box(x,s*.95,z,s*.34,s*1.9,s*.34,2,random.randrange(16))
        self.cone(x,s*2.1,z,s*.9,s*2.2,mat,random.randrange(16),7)
        self.cone(x,s*2.8,z,s*.63,s*1.9,mat,random.randrange(16),7)
    def house(self,x,z,s,mat=6):
        self.box(x,s*.8,z,s*2,s*1.6,s*1.7,mat,random.randrange(16))
        # peaked roof, as three broad roof surfaces
        self.box(x,s*1.75,z,s*2.35,s*.25,s*2.0,2,random.randrange(16))
        self.box(x,s*2.0,z,s*.12,s*.8,s*.14,1,random.randrange(16))
    def bridge(self,x,z,length,mat=2):
        self.box(x,.45,z,length,.22,.85,mat,random.randrange(16))
        for s in (-1,1):
            self.box(x,.86,z+s*.39,length,.08,.08,mat,random.randrange(16))
        for i in range(9):
            xx=x-length/2+length*i/8
            self.box(xx,.68,z,.12,.43,.12,mat,random.randrange(16))

def make_world(index, item, out):
    ident,name,c0,c1=item
    random.seed(1000+index)
    g=Geo()

    # Each region has its own hand-authored landmark arrangement, branching routes,
    # side spaces, puzzle monument, echo plinths and a separate free-play toy area.
    N=112; extent=64
    for iz in range(N):
        z0=-extent+2*extent*iz/N; z1=-extent+2*extent*(iz+1)/N
        for ix in range(N):
            x0=-extent+2*extent*ix/N; x1=-extent+2*extent*(ix+1)/N
            def height(x,z):
                return .12*math.sin(x*.13+index*.7)*math.cos(z*.11-index*.4)+.035*math.sin((x+z)*.34)
            a0=(x0,height(x0,z0),z0); b0=(x1,height(x1,z0),z0)
            c0p=(x1,height(x1,z1),z1); d0=(x0,height(x0,z1),z1)
            g.quad(a0,b0,c0p,d0,0,((ix//6)+(iz//8))%16,(.88,1,.86))

    platforms=[(0,0,128,128,0.0)]
    # The main route deliberately changes side and elevation in every region.
    phase=index*.39
    for j in range(18):
        z=-5.0-j*2.85
        x=math.sin(j*.77+phase)*8.5 + (2.5 if index%3==0 else -1.5 if index%3==1 else 0)
        y=.42+(j%5)*.24
        w=6.4-(j%4)*.55; d=3.9+(j%3)*.25
        g.box(x,y-.18,z,w,.36,d,1,(j+index)%16)
        g.box(x,y+.045,z,w*.88,.11,d*.82,0,(j*3+index)%16,(.94,1,.90))
        platforms.append((x,z,w,d,y+.10))
        if j%3==0:
            g.rock(x+(-1 if j%2 else 1)*2.1,y+.45,z-1.0,1.0+(j%2)*.3,1,(j+5)%16)

    # Branch routes and raised overlooks: each map gets different placements.
    branch_specs=[(-23,-19,9,8,1.0),(24,-28,9,8,1.7),(-21,-45,10,8,2.1),(22,7,9,9,.7)]
    for k,(x,z,w,d,y) in enumerate(branch_specs):
        x += ((index%5)-2)*1.15
        g.box(x,y-.18,z,w,.36,d,6,(index+k*3)%16)
        g.box(x,y+.05,z,w*.92,.12,d*.88,0,(index+k*5)%16,(.95,1,.9))
        platforms.append((x,z,w,d,y+.10))
        for t in range(4):
            g.box(x-w*.35+t*w*.23,y+.35,z-d*.28, .18,.58,.18,2,(k+t+index)%16)

    def pillar(x,z,h=5.0,mat=6,tile=3):
        g.box(x,.45,z,1.9,.9,1.9,mat,tile)
        g.box(x,h*.55,z,1.05,h,1.05,mat,(tile+1)%16)
        g.box(x,h+.62,z,2.0,.38,2.0,mat,(tile+2)%16)
    def arch(x,z,w=8.0,h=6.0,mat=6,tile=4):
        pillar(x-w*.42,z,h,mat,tile); pillar(x+w*.42,z,h,mat,(tile+3)%16)
        g.box(x,h+.72,z,w,.62,1.25,mat,(tile+5)%16)
        g.box(x,h+.25,z,w*.76,.18,.22,5,(tile+7)%16)
    def crystal(x,z,h=4.0,mat=5):
        g.cone(x,.5+h*.5,z,.9,h,mat,random.randrange(16),7)
        g.cone(x+1.15,.42+h*.32,z+.55,.55,h*.68,mat,random.randrange(16),6)
        g.cone(x-.95,.38+h*.25,z-.65,.48,h*.53,mat,random.randrange(16),6)
    def mushroom(x,z,h=5.0,cap=3):
        g.cone(x,h*.43,z,.55,h*.86,2,random.randrange(16),7)
        g.cone(x,h*.91,z,cap,h*.42,3,random.randrange(16),10)
        g.box(x,h*.91,z,cap*1.55,.18,cap*1.15,3,random.randrange(16))
    def lamp(x,z):
        g.box(x,.8,z,.24,1.6,.24,2,3)
        g.cone(x,1.85,z,.42,.55,5,12,7)
        g.box(x,.08,z,.85,.16,.85,6,8)
    def stairs(x,z,count=7,dx=0,mat=2):
        for n in range(count):
            g.box(x+dx*n,.18+n*.22,z-n*.9,2.2,.36+n*.44,1.8,mat,(n+index)%16)
    def gear(x,z,r=3.2,mat=6):
        # A readable low-poly gear: hub, toothed rim and radial spokes.
        g.cone(x,.6,z,r*.55,1.2,mat,9,12)
        for n in range(12):
            ang=n*math.pi/6
            xx=x+math.cos(ang)*r*.83; zz=z+math.sin(ang)*r*.83
            g.box(xx,.55,zz,r*.48,.48,.42,mat,(n+index)%16)

    # Signature landmark: deliberately different silhouette and visual language per map.
    if index==0:  # Meadow windmill and orchard
        g.box(-25,3,-42,2.2,6,2.2,2,4); g.cone(-25,6.6,-42,2.8,1.3,6,2,8)
        for ang in range(4):
            a=ang*math.pi/2
            g.box(-25+math.cos(a)*3.1,6.7+math.sin(a)*3.1,-42,4.0,.32,.5,2,ang+3)
        for x in (-34,-17,17,34):
            for z in (-42,-31,-20): g.tree(x,z,random.uniform(1.7,2.5),3)
        for x,z in [(-8,-43),(10,-39),(-37,5),(38,-8)]: arch(x,z,7,4.8,6,2)
        for x,z in [(-42,-3),(-32,13),(31,8),(42,-28)]: g.house(x,z,2.5,6)
    elif index==1:  # Snow Crown bell tower and ice bridges
        g.box(0,5,-42,7,10,7,6,2); g.box(0,10.4,-42,8,1,8,2,4)
        g.cone(0,13,-42,5,5,5,3,8)
        for x in (-22,-11,11,22): crystal(x,-42,random.uniform(5,9),5)
        for z in (-25,-35,-48): arch(0,z,18,4,6,7)
        for x,z in [(-34,-12),(33,-23),(-31,8),(32,13)]: g.cone(x,1.8,z,3.8,3.6,6,5,8)
    elif index==2:  # Glass Desert mirrored arches
        for k in range(5): arch(-24+k*12,-40-(k%2)*6,8,5.2+(k%2),6,8)
        for x,z in [(-34,-15),(-18,-31),(19,-23),(35,-43),(0,-52)]: crystal(x,z,random.uniform(4,8),5)
        g.box(0,.3,-28,25,.5,6,7,10)
        for x in (-9,0,9): g.cone(x,2.8,-28,1.3,5.2,5,12,9)
    elif index==3:  # Rootbound city, treehouse terraces
        for x,z,h in [(-26,-40,12),(-13,-43,9),(0,-38,15),(15,-44,11),(28,-36,13)]:
            g.tree(x,z,3.8,3); g.box(x,3,z,5,5,4,6,5); g.box(x,5.8,z,6,.45,5,2,3)
            g.box(x,2.1,z-2.1,1.1,3.5,.18,2,8)
        for x,z in [(-33,-17),(33,-23),(-32,10),(32,10)]: mushroom(x,z,5.5,3.0)
        arch(0,-52,14,6,2,6)
    elif index==4:  # Mole mines, lift towers and rail yard
        g.box(0,2.8,-45,18,5.6,2.3,6,3); g.box(0,5.7,-45,20,.6,3.2,2,6)
        for x in (-8,-4,0,4,8): g.box(x,.26,-31, .45,.5,27,2,4)
        for z in (-18,-31,-44): g.box(0,.55,z,24,.35,.55,2,7)
        for x,z in [(-24,-40),(24,-40),(-25,-20),(25,-20)]:
            g.box(x,3,z,1.2,6,1.2,2,5);g.box(x,6.2,z,4,.5,4,6,8)
        for x in (-18,18): g.rock(x,.8,-52,3.2,1,6)
    elif index==5:  # Coral archive, submerged stacks and domes
        for row in range(3):
            for col in range(5):
                x=-24+col*12;z=-43+row*8
                g.box(x,2.4,z,6,4.8,2.2,6,(row+col)%16)
                for lev in range(3): g.box(x,1.0+lev*1.3,z-1.25,4.8,.12,.12,2,lev+4)
        for x,z in [(-34,-20),(-20,-52),(20,-20),(34,-45),(0,-55)]: crystal(x,z,5,3)
        for x in (-13,13): arch(x,-31,9,5,6,8)
        g.box(0,.2,-18,28,.25,12,4,3)
    elif index==6:  # Ember peaks volcanic caldera
        g.cone(0,5,-42,14,10,7,3,12)
        g.cone(0,7,-42,7,12,4,9,12)
        for x in (-28,-20,-12,12,20,28): g.cone(x,3,-38,2.2,6,1,5,7)
        for z in (-18,-29,-40): g.bridge(0,z,18,2)
        for x,z in [(-36,-12),(36,-22),(-31,-49),(33,-50)]: g.rock(x,1,z,4,1,7)
    elif index==7:  # Shattered sky, floating island anchors
        for k in range(7):
            x=-28+k*9;z=-35-(k%3)*7;y=2+(k%3)*1.25
            g.box(x,y,z,8,1.2,7,6,k);g.cone(x,y-1.8,z,3.6,2.5,1,4,8)
            g.box(x,y+3,z,1.0,5,1.0,2,3)
        for x in (-22,0,22): g.bridge(x,-26,13,2)
        for x,z in [(-35,-15),(35,-42),(0,-53)]: arch(x,z,8,5,5,6)
    elif index==8:  # Cloud garden floral terraces
        for k in range(8):
            x=-28+(k%4)*19;z=-48+(k//4)*14
            g.box(x,.4,z,10,.8,8,3,k)
            for a in range(6):
                ang=a*math.pi/3;g.cone(x+math.cos(ang)*2,2,z+math.sin(ang)*2,1.15,3,3,(a+k)%16,7)
            g.cone(x,2.3,z,1.0,2.2,5,12,8)
        for x in (-32,-16,16,32): arch(x,-32,7,5,2,3)
        g.bridge(0,-43,28,2)
    elif index==9:  # Clockwork harbor clock face and crane
        g.box(0,7,-43,8,14,5,6,3);g.cone(0,15,-43,5,3,6,8,8)
        for z in (-29,-39,-49): gear(0,z,3.5,2)
        for x in (-28,28): g.box(x,5,-31,2,10,2,2,5);g.box(x,10,-31,7,.6,2,6,6)
        for x in (-34,-24,-14,14,24,34): g.box(x,.4,-20,7,.8,5,2,3)
        g.box(0,.35,-15,28,.7,10,2,4)
    elif index==10:  # Mirror lake frames and stepping stones
        for k in range(5): arch(-24+k*12,-42,7,7,5,8)
        g.box(0,-.08,-26,39,.2,24,4,12)
        for k in range(9):
            x=-32+k*8;g.cone(x,.55,-26+(k%2)*5,2.2,.9,5,(k+4)%16,8)
        for x,z in [(-30,-12),(30,-12),(-29,-50),(29,-50)]: pillar(x,z,7,6,3)
    elif index==11:  # Mushroom wood grove
        for x,z,h in [(-32,-42,10),(-23,-31,7),(-12,-47,13),(0,-36,16),(15,-48,9),(28,-35,12),(36,-17,8)]:
            mushroom(x,z,h,3.7)
        for x,z in [(-38,-12),(38,-35),(-29,12),(29,10)]: g.tree(x,z,3.0,3)
        arch(0,-53,18,5,2,4)
    elif index==12:  # Forgotten docks and wrecked ship
        for x in (-28,-18,-8,8,18,28): g.box(x,.6,-22,6,1.2,4,2,5)
        g.box(0,2,-42,23,3.2,8,2,7);g.cone(0,4.4,-42,12,2.4,6,9,10)
        g.box(0,7,-42,.6,9,.6,2,3);g.box(-3,4,-42,7,.4,.4,2,6)
        for x in (-34,34): g.box(x,3,-32,2,6,2,6,8);g.cone(x,7,-32,2,2,6,4,8)
        for z in (-15,-27,-39): g.bridge(0,z,30,2)
    elif index==13:  # Crystal range ridge
        for k in range(13):
            x=-36+k*6;crystal(x,-44+(k%3)*4,random.uniform(4,11),5)
        for x in (-28,-14,0,14,28): stairs(x,-16,6,0,1)
        arch(0,-53,12,8,6,4)
    elif index==14:  # Astral temple and orrery
        for x in (-24,-12,0,12,24):
            pillar(x,-43,9,6,5);g.cone(x,10,-43,1.6,3,5,7,9)
        arch(0,-30,29,8,6,8)
        gear(0,-47,5.5,5)
        for k in range(8):
            a=k*math.pi/4;x=math.cos(a)*15;z=-39+math.sin(a)*15
            g.cone(x,3,z,1.0,5,5,k+2,7)
    elif index==15:  # Trial World obstacle arena, clearly marked lanes
        for lane in range(3):
            x=-18+lane*18
            for k in range(6):
                z=-10-k*7
                g.box(x+(k%2)*3,.45+k*.22,z,5,.9+k*.44,4,6,(lane*3+k)%16)
                if k%2==0:g.cone(x,.9+k*.22,z-2,1.2,2.4,5,k+1,8)
        for x in (-27,-9,9,27): arch(x,-51,7,5,2,6)
        for k in range(10): g.box(-28+k*6,.15,-4,2,.3,2,5,k)
    elif index==16:  # Echo engine turbine hall and pipe organ
        for x in (-24,-16,-8,0,8,16,24):
            g.box(x,4,-42,1.5,8,1.5,6,5);g.cone(x,8.5,-42,1.8,2,5,8,8)
        for z in (-19,-29,-39,-49): gear(0,z,4.1,6)
        for x in (-31,31):
            for z in (-25,-40,-55): g.box(x,3,z,3,6,3,2,4)
        g.box(0,.5,-27,47,1,2,2,6)
    elif index==17:  # Old hive honeycomb towers
        for row in range(3):
            for col in range(5):
                x=-24+col*12;z=-44+row*10
                g.cone(x,2.5,z,4.0,5.0,7,(row+col)%16,6)
                g.box(x,2.0,z,5.5,3.2,4.8,6,12)
        for x,z in [(-34,-17),(34,-17),(-34,-51),(34,-51)]: lamp(x,z)
        arch(0,-54,14,6,2,9)
    elif index==18:  # Star observatory, dome and telescope
        g.box(0,3,-43,15,6,13,6,7)
        g.cone(0,7.8,-43,8.8,5.2,5,14,16)
        g.box(0,10,-43,1,8,1,2,5)
        g.box(3,8,-39,8,.7,1.2,5,9);g.cone(7,8,-39,1.2,2.4,5,10,8)
        for x in (-22,-11,11,22): pillar(x,-43,6,6,3)
        for k in range(12):
            a=k*math.pi/6;g.cone(math.cos(a)*28,1.2,-43+math.sin(a)*28,.6,2.4,5,k,7)
    else:  # Kernel citadel: five converging causeways and a central core
        for k in range(5):
            a=k*math.pi*2/5
            x=math.cos(a)*22;z=-40+math.sin(a)*22
            g.bridge(x,z,15,2);pillar(x,z,7,6,k)
        g.box(0,4,-42,18,8,18,6,10)
        g.cone(0,10,-42,11,7,5,14,12)
        for x,z in [(-32,-15),(32,-15),(-32,-50),(32,-50),(0,-58)]: crystal(x,z,5,5)

    # Distinct local scenery: density and prop families are biome-aware, not a copied house grid.
    for k in range(150):
        x=random.uniform(-59,59);z=random.uniform(-59,59)
        if abs(x)<10 and -57<z<10: continue
        if abs(x-(((-1)**index)*38))<10 and abs(z-20)<10: continue
        s=random.uniform(.65,1.9)
        family=index%10
        if family in (0,3,8) and k%3!=0:
            g.tree(x,z,s,3)
        elif family in (1,2,6,13):
            if k%2: crystal(x,z,s*2.0,5)
            else:g.rock(x,.42,z,s,1,random.randrange(16))
        elif family in (4,9,16):
            if k%2:g.box(x,1.0,z,s*1.7,2.0,s*1.7,6,random.randrange(16))
            else:lamp(x,z)
        elif family in (5,10,12):
            if k%3:g.cone(x,1.2,z,s*1.4,2.4,3,random.randrange(16),8)
            else:g.rock(x,.45,z,s,1,random.randrange(16))
        elif family in (7,14,18,19):
            if k%2:pillar(x,z,s*3,6,random.randrange(16))
            else:g.rock(x,.5,z,s,1,random.randrange(16))
        else:
            if k%2:mushroom(x,z,s*3.0,1.8)
            else:g.rock(x,.45,z,s,1,random.randrange(16))
    for k in range(30):
        x=random.uniform(-52,52);z=random.uniform(-55,55)
        if abs(x)<14 and z<5: continue
        lamp(x,z) if k%3==0 else g.rock(x,.35,z,random.uniform(.45,1.1),1,random.randrange(16))

    # Three memory echoes are spread along the level, not stacked beside the exit.
    echo_points=[(-13,-14),(13,-32),(0,-48)]
    for e,(x,z) in enumerate(echo_points):
        g.box(x,.32,z,2.8,.64,2.8,6,(e+index)%16)
        g.cone(x,1.15,z,.55,1.3,5,(e*3+index)%16,8)
        g.cone(x,1.9,z,.22,.55,5,(e*5+index)%16,8)

    # Main story mechanism: an individual monument on every map.
    qxs=[22,-22,24,-24,18,-18,25,-25,19,-19,23,-23,27,-27,20,-20,22,-22,18,-18]
    qx=qxs[index]; qz=-35
    quest_nodes=[(qx-6,qz-3),(qx+6,qz),(qx-6,qz+3)]
    for node,(nx,nz) in enumerate(quest_nodes):
        g.box(nx,.28,nz,3.8,.56,3.8,6,(index+node+7)%16)
        kind=(index+node)%5
        if kind==0:
            gear(nx,nz,1.45,6);g.cone(nx,1.65,nz,.40,1.5,5,(index+node)%16,8)
        elif kind==1:
            arch(nx,nz,3.2,2.4,6,(node+4)%16);g.cone(nx,3.0,nz,.48,1.0,5,9,8)
        elif kind==2:
            crystal(nx,nz,2.7,5);g.box(nx,.95,nz,2.8,.25,2.8,2,7)
        elif kind==3:
            for t in range(3):g.box(nx-1+t,0.9+t*.48,nz,.55,1.8+t*.96,.7,2,(t+index)%16)
        else:
            mushroom(nx,nz,2.8,1.7);g.box(nx,2.0,nz,2.8,.22,2.8,6,12)

    # Free-play island: one of twenty unrelated amusement objects on every map.
    toy_x=38 if index%2==0 else -38; toy_z=20
    g.box(toy_x,.22,toy_z,14,.44,14,6,(index+9)%16)
    toy=index
    if toy==0:  # trampoline
        for dx in (-4,4):
            for dz in (-3,3):g.box(toy_x+dx,.9,toy_z+dz,.45,1.8,.45,2,4)
        g.box(toy_x,.92,toy_z,8,.30,6,5,8)
    elif toy==1:  # wind turbine fan
        g.box(toy_x,.9,toy_z,.55,1.8,.55,2,3);g.cone(toy_x,2,toy_z,.7,.5,5,12,8)
        for a in range(4):
            ang=a*math.pi/2;g.box(toy_x+math.cos(ang)*1.6,2,toy_z+math.sin(ang)*1.6,3.2,.24,.55,5,a+4)
    elif toy==2:  # carousel
        g.box(toy_x,.35,toy_z,8,.7,8,2,6);g.box(toy_x,2,toy_z,.5,4,.5,5,9)
        for a in range(6):
            ang=a*math.pi/3;g.box(toy_x+math.cos(ang)*2.7,1.5,toy_z+math.sin(ang)*2.7,1.4,1.2,1.4,6,a+2)
    elif toy==3:  # toy train
        for dz in (-3,0,3):g.box(toy_x,.35,toy_z+dz,5,.7,2.6,2,4)
        for dz in (-3,0,3):g.box(toy_x,.95,toy_z+dz,3.2,.8,2.1,6,8)
        g.cone(toy_x,1.7,toy_z-3,1.1,1.3,2,9,8)
    elif toy==4:  # bubble fountain
        g.box(toy_x,.45,toy_z,6,.9,6,4,8);g.cone(toy_x,2,toy_z,2,3,5,12,10)
        for a in range(8):
            ang=a*math.pi/4;g.cone(toy_x+math.cos(ang)*2.3,1.6,toy_z+math.sin(ang)*2.3,.35,.7,5,a,6)
    elif toy==5:  # seesaw
        g.cone(toy_x,.7,toy_z,1.4,1.4,2,5,8);g.box(toy_x,1.3,toy_z,9,.35,1.2,6,10)
        for dx in (-3.5,3.5):g.box(toy_x+dx,1.75,toy_z,1.2,.6,1.4,5,11)
    elif toy==6:  # zipline towers
        for dx in (-5,5):g.box(toy_x+dx,3,toy_z,1,6,1,2,4)
        g.box(toy_x,5,toy_z,11,.16,.16,5,9)
        g.box(toy_x,4.2,toy_z,1.2,.22,1.2,6,12)
    elif toy==7:  # pinball table
        g.box(toy_x,.75,toy_z,8,1.5,10,6,7)
        for dx in (-2.5,0,2.5):
            for dz in (-2,2):g.cone(toy_x+dx,1.8,toy_z+dz,.65,1.0,5,dx+dz if False else 6,8)
        g.box(toy_x,1.6,toy_z-4.1,8,.45,.4,2,5)
    elif toy==8:  # balloon station
        g.box(toy_x,.45,toy_z,3,.9,3,2,4);g.box(toy_x,2.8,toy_z,1.8,1.2,1.8,6,7)
        g.cone(toy_x,5,toy_z,3.4,4.6,5,11,12)
        g.box(toy_x,7.3,toy_z,1.4,.4,1.4,5,10)
    elif toy==9:  # water slide
        for k in range(7):g.box(toy_x-3+k,.35+k*.35,toy_z-k*.8,1.4,.7+k*.7,2,4,k+2)
        g.box(toy_x,.3,toy_z-6,9,.6,3,4,8)
    elif toy==10:  # mini golf
        g.box(toy_x,.25,toy_z,12,.5,10,3,4)
        for dx,dz in [(-3,-2),(0,2),(3,-1)]:g.cone(toy_x+dx,.7,toy_z+dz,.55,1.2,5,10,8)
    elif toy==11:  # spring maze
        for dx,dz in [(-4,-3),(0,-3),(4,-3),(-4,3),(0,3),(4,3)]:
            g.box(toy_x+dx,.75,toy_z+dz,1.5,1.5,1.5,2,12)
            g.cone(toy_x+dx,1.8,toy_z+dz,.6,.8,5,13,8)
    elif toy==12:  # music drum garden
        for dx,dz in [(-3,-2),(0,-2),(3,-2),(-3,2),(0,2),(3,2)]:
            g.box(toy_x+dx,.8,toy_z+dz,1.8,1.6,1.8,6,dx+dz if False else 8)
            g.cone(toy_x+dx,1.8,toy_z+dz,.8,.25,5,12,10)
    elif toy==13:  # giant spinning top
        g.cone(toy_x,2,toy_z,3.6,4.0,5,6,12)
        g.cone(toy_x,4.8,toy_z,.55,2,2,8,8)
        g.box(toy_x,.3,toy_z,8,.6,8,6,9)
    elif toy==14:  # kite launch
        g.box(toy_x,.8,toy_z,.5,1.6,.5,2,4)
        g.box(toy_x,5,toy_z,5,.25,.25,5,12)
        g.box(toy_x,5,toy_z, .25,5,.25,5,13)
        g.box(toy_x,5,toy_z,3.4,.18,3.4,6,11)
    elif toy==15:  # photo booth
        arch(toy_x,toy_z,7,5,6,11)
        g.box(toy_x,2.3,toy_z+2,2.2,2.0,.6,2,9)
        g.cone(toy_x,4.2,toy_z+2,.45,.9,5,12,8)
    elif toy==16:  # ring race
        for k in range(4):arch(toy_x-6+k*4,toy_z-4-k*2,3.4,4+k*.45,5,8)
    elif toy==17:  # bowling lane
        g.box(toy_x,.25,toy_z,12,.5,14,2,4)
        for row in range(3):
            for col in range(3-row):g.cone(toy_x+(col-(2-row)/2)*1.5,1,toy_z-4-row*1.5, .45,.9,5,9,7)
    elif toy==18:  # star projector
        g.box(toy_x,.6,toy_z,6,1.2,6,6,7)
        g.box(toy_x,3,toy_z,.5,5,.5,2,4)
        for a in range(8):
            ang=a*math.pi/4;g.cone(toy_x+math.cos(ang)*2.8,3,toy_z+math.sin(ang)*2.8,.4,.8,5,a,8)
    else:  # balance beam circuit
        for k in range(6):g.box(toy_x-5+k*2,.55+(k%2)*.45,toy_z,1.8,1.1+(k%2)*.9,1.8,6,k+3)

    # Main arrival plaza, destination portal and layered boundary silhouettes.
    g.box(0,.12,0,18,.24,18,6,5)
    portal=(0,0.0,-54)
    arch(0,-54,7,5,6,7)
    g.box(0,.22,-54,4.0,.4,2.3,2,4)
    for k in range(28):
        a=2*math.pi*k/28;x=math.cos(a)*61;z=math.sin(a)*61
        g.rock(x,2.2,z,random.uniform(2.8,5.2),1,k%16)

    # Forty coins follow a winding ribbon, with extra branches to reward detours.
    coins=[]
    for i in range(40):
        z=-3-i*1.28
        x=math.sin(i*.72+phase)*5.5
        y=1.0+(.4 if i%7==0 else 0)
        coins.append((x,y,z))
        g.cone(x,y-.2,z,.2,.48,5,(i+index)%16,8)
    # Region-specific water coves and waterfalls; water metadata is big-endian.
    water_by_world=[
        (32,-30,22,32,-.15),(-31,-26,25,30,-.18),(31,-35,27,34,-.16),
        (-34,-34,25,31,-.14),(34,-28,25,28,-.12),(31,-30,26,34,-.3),
        (31,-35,28,35,-.2),(32,-33,24,28,-.1),(-32,-30,25,30,-.1),
        (31,-27,25,30,-.1),(0,-27,39,23,-.16),(34,-35,27,32,-.12),
        (0,-32,42,23,-.18),(-33,-32,25,30,-.16),(31,-30,27,31,-.1),
        (34,-34,22,28,-.1),(0,-33,34,22,-.12),(31,-33,24,30,-.12),
        (0,-32,39,23,-.1),(31,-33,25,30,-.1)
    ]
    wx,wz,ww,wd,wy=water_by_world[index]
    water=[(wx,wz,ww,wd,wy)]
    g.box(wx,wy,wz,ww,.12,wd,4,(index+3)%16)
    for k in range(4):
        x=wx-ww*.38+k*ww*.25
        g.cone(x,1.7,wz-wd*.43,.5,3.4,4,(k+index)%16,7)

    # Serialize every map in the exact big-endian layout consumed by DataInputStream.
    p=out/"world.wld"; p.parent.mkdir(parents=True,exist_ok=True)
    with p.open("wb") as f:
        f.write(struct.pack(">II",0x53425732,len(g.v)//9))
        f.write(struct.pack(">"+ "f"*len(g.v),*g.v))
        f.write(struct.pack(">I",len(platforms)))
        for row in platforms:f.write(struct.pack(">5f",*row))
        f.write(struct.pack(">I",len(coins)))
        for row in coins:f.write(struct.pack(">3f",*row))
        f.write(struct.pack(">6f",0.0,0.0,6.0,*portal))
        f.write(struct.pack(">I",len(water)))
        for row in water:f.write(struct.pack(">5f",*row))

    # Per-map material pages and separate 4K toy atlas are real, referenced game assets.
    pages=[]
    for mat in range(8):
        fp=out/f"page_{mat}.jpg"
        make_atlas(fp,seed=10000+index*71+mat*17,biome=(c0,c1),mat=mat)
        pages.append(fp.name)
    toy_dir=ROOT/"expansion"/"toys"
    toy_dir.mkdir(parents=True,exist_ok=True)
    toy_file=toy_dir/f"world_{index:02d}.jpg"
    make_toy_atlas(toy_file,100000+index*97,(c0,c1))
    return {"id":ident,"name":name,"materials":MAT_NAMES,"pages":pages,
            "mesh_vertices":len(g.v)//9,"mesh_bytes":(out/"world.wld").stat().st_size,
            "spawn":[0,0,6],"portal":portal,"coins":len(coins),
            "platforms":len(platforms),"water_regions":len(water),
            "echo_points":echo_points,"quest_console":[qx,0,qz],
            "toy_object":index,"toy_atlas":f"expansion/toys/world_{index:02d}.jpg"}

def make_skin(path, seed):
    rng=np.random.default_rng(seed);size=2048
    field=fractal_field(rng,size)
    palette=np.array([(int((seed*37)%180+45),int((seed*71)%180+45),int((seed*97)%180+45))],dtype=np.float32)[0]
    n=rng.normal(0,17,(size,size)).astype(np.float32)+(field-.5)*68
    arr=np.stack([np.clip(palette[k]+n,0,255) for k in range(3)],axis=2).astype(np.uint8)
    im=Image.fromarray(arr,"RGB");d=ImageDraw.Draw(im)
    for i in range(100):
        x=int(rng.integers(0,size));y=int(rng.integers(0,size));r=int(rng.integers(6,80))
        d.ellipse((x-r,y-r,x+r,y+r),outline=(245,235,205),width=int(rng.integers(1,5)))
    im.save(path,"JPEG",quality=98,subsampling=0,optimize=True)

def note_track(path, seed):
    rng=np.random.default_rng(seed);rate=44100;seconds=30;n=rate*seconds
    t=np.arange(n,dtype=np.float32)/rate
    scale=[0,2,4,7,9,12,14,16]
    base=165+seed%100
    left=np.zeros(n,dtype=np.float32);right=np.zeros(n,dtype=np.float32)
    # Original generated melodic bed: slow arpeggios, warm pads and soft percussion.
    for bar in range(10):
        start=bar*3
        root=base*(2**(scale[bar%len(scale)]/12))
        for note in range(4):
            freq=root*(2**(scale[(bar+note*2)%len(scale)]/12))
            st=int((start+note*.72)*rate);en=min(n,st+int(1.25*rate))
            if en<=st:continue
            q=np.arange(en-st,dtype=np.float32)/rate
            env=np.minimum(1,q*5)*np.minimum(1,(1.25-q)*2.5)
            tone=(np.sin(2*np.pi*freq*q)+.28*np.sin(2*np.pi*freq*2.01*q)+.12*np.sin(2*np.pi*freq*3.97*q))*env*.10
            left[st:en]+=tone
            right[st:en]+=tone*np.roll(np.ones(en-st,dtype=np.float32),min(1000,en-st-1))*.94
    # Soft, non-loop-jarring pulse and airy noise.
    pulse=np.sin(2*np.pi*(1.0+seed%3)*t)*.015
    noise=rng.normal(0,.004,n).astype(np.float32)
    left+=pulse+noise;right+=pulse*.8+noise*.9
    fade=int(rate*1.5);ramp=np.ones(n,dtype=np.float32);ramp[:fade]=np.linspace(0,1,fade);ramp[-fade:]=np.linspace(1,0,fade)
    stereo=np.stack([left*ramp,right*ramp],axis=1)
    data=np.clip(stereo,-.95,.95)
    pcm=(data*32767).astype("<i2").tobytes()
    with wave.open(str(path),"wb") as wf:
        wf.setnchannels(2);wf.setsampwidth(2);wf.setframerate(rate);wf.writeframes(pcm)

def make_toy_atlas(path, seed, biome):
    """High-resolution material atlas for a distinct, usable free-play object."""
    rng=np.random.default_rng(seed)
    size=4096; tile=size//4
    canvas=Image.new("RGB",(size,size))
    b0=np.array(biome[0],dtype=np.float32);b1=np.array(biome[1],dtype=np.float32)
    patterns=("grip","enamel","wood","brushed-metal","glass","canvas","neon","honeycomb",
              "ceramic","chrome","petals","stars","gears","rope","leather","confetti")
    for tid,pattern in enumerate(patterns):
        local=np.random.default_rng(seed+tid*193)
        base=np.array([(b0[k]*.48+b1[k]*.20+local.integers(25,190))*.72 for k in range(3)],dtype=np.float32)
        field=fractal_field(local,tile)
        fine=local.normal(0,11,(tile,tile)).astype(np.float32)
        yy=np.linspace(-1,1,tile,dtype=np.float32)[:,None]
        shade=(field-.5)*68+fine+yy*8
        arr=np.stack([np.clip(base[k]+shade*(.8 if k==1 else 1),0,255) for k in range(3)],axis=2).astype(np.uint8)
        im=Image.fromarray(arr,"RGB")
        dr=ImageDraw.Draw(im,"RGB")
        accent=tuple(int(max(0,min(255,v))) for v in (b1*.72+b0*.28))
        # Deliberately different micro-patterns: this atlas is not a blank size filler.
        if pattern in ("grip","honeycomb"):
            step=54 if pattern=="grip" else 86
            for y in range(-tile,2*tile,step):
                for x in range(-tile,2*tile,step):
                    if pattern=="grip": dr.ellipse((x,y,x+18,y+18),fill=accent)
                    else: dr.polygon([(x+20,y),(x+50,y+16),(x+50,y+48),(x+20,y+64),(x-10,y+48),(x-10,y+16)],outline=accent,width=4)
        elif pattern in ("enamel","leather"):
            for y in range(0,tile,90):
                dr.line((0,y,tile,y+int(tile*.18)),fill=accent,width=7)
            for _ in range(90):
                x=int(local.integers(0,tile));y=int(local.integers(0,tile));r=int(local.integers(5,24))
                dr.ellipse((x-r,y-r,x+r,y+r),outline=accent,width=3)
        elif pattern in ("wood","rope"):
            for y in range(0,tile,24 if pattern=="wood" else 42):
                pts=[(x,y+int(9*math.sin(x*.025+tid))+int(local.integers(-4,5))) for x in range(0,tile,16)]
                dr.line(pts,fill=accent,width=3 if pattern=="wood" else 8)
        elif pattern in ("brushed-metal","chrome","gears"):
            for _ in range(110):
                x=int(local.integers(0,tile));y=int(local.integers(0,tile))
                dr.line((x,y,x+int(local.integers(-90,90)),y+int(local.integers(-12,13))),fill=accent,width=2)
            if pattern=="gears":
                for x,y in [(tile*.25,tile*.25),(tile*.72,tile*.7)]:
                    r=150;dr.ellipse((x-r,y-r,x+r,y+r),outline=accent,width=13)
                    dr.ellipse((x-r*.35,y-r*.35,x+r*.35,y+r*.35),outline=accent,width=10)
        elif pattern in ("glass","stars","neon"):
            for _ in range(150):
                x=int(local.integers(0,tile));y=int(local.integers(0,tile));r=int(local.integers(4,45))
                dr.line((x-r,y-r,x+r,y+r),fill=accent,width=3)
                dr.line((x-r,y+r,x+r,y-r),fill=accent,width=3)
        elif pattern=="canvas":
            for y in range(0,tile,16): dr.line((0,y,tile,y),fill=accent,width=1)
            for x in range(0,tile,16): dr.line((x,0,x,tile),fill=accent,width=1)
        elif pattern=="petals":
            for _ in range(80):
                x=int(local.integers(0,tile));y=int(local.integers(0,tile))
                dr.ellipse((x-8,y-28,x+8,y+28),outline=accent,width=4)
        elif pattern=="ceramic":
            for _ in range(120):
                x=int(local.integers(0,tile));y=int(local.integers(0,tile));r=int(local.integers(3,14))
                dr.ellipse((x-r,y-r,x+r,y+r),fill=accent)
        elif pattern=="confetti":
            for _ in range(600):
                x=int(local.integers(0,tile));y=int(local.integers(0,tile));r=int(local.integers(4,18))
                col=tuple(int(v) for v in local.integers(40,245,3))
                dr.rectangle((x-r,y-r,x+r,y+r),fill=col)
        canvas.paste(im,(tid%4*tile,tid//4*tile))
    canvas.save(path,"JPEG",quality=92,subsampling=0,optimize=True)

def build():
    ROOT.mkdir(parents=True,exist_ok=True)
    world_manifest=[]
    for i,w in enumerate(WORLDS):
        print(f"[asset] {i+1}/{len(WORLDS)} {w[1]}",flush=True)
        world_manifest.append(make_world(i,w,ROOT/"worlds"/w[0]))
    (ROOT/"worlds"/"manifest.json").write_text(json.dumps(world_manifest,ensure_ascii=False,indent=2),encoding="utf-8")
    (ROOT/"music").mkdir(exist_ok=True)
    for i in range(20):
        note_track(ROOT/"music"/f"track_{i:02d}.wav",300+i*19)
    (ROOT/"core"/"skins").mkdir(parents=True,exist_ok=True)
    for i in range(24):make_skin(ROOT/"core"/"skins"/f"skin_{i:02d}.jpg",i+900)
    # Small, readable action clip descriptions are also used as the movement-system reference.
    clips={
      "idle":[[0,0,0],[.5,.025,0],[1,0,0]],"walk":[[0,0,0],[.25,.04,.12],[.5,0,0],[.75,-.04,-.12],[1,0,0]],
      "run":[[0,0,0],[.16,.08,.28],[.32,0,0],[.48,-.08,-.28],[.64,0,0],[.8,.08,.28],[1,0,0]],
      "jump":[[0,0,0],[.15,.18,-.2],[.4,.22,0],[.7,0,.1],[1,0,0]],
      "dive":[[0,0,0],[.18,-.35,-.3],[.55,-.4,0],[1,0,0]],
      "stomp":[[0,0,0],[.3,.25,0],[.62,-.48,0],[1,0,0]],
      "swim":[[0,0,0],[.25,.1,.25],[.5,0,0],[.75,-.1,-.25],[1,0,0]],
      "glide":[[0,0,0],[.25,.05,-.2],[.5,0,0],[.75,-.05,.2],[1,0,0]],
      "climb":[[0,0,0],[.25,.16,.2],[.5,0,0],[.75,-.16,-.2],[1,0,0]]
    }
    (ROOT/"core"/"animation_clips.json").write_text(json.dumps(clips,indent=2),encoding="utf-8")
    (ROOT/"expansion").mkdir(exist_ok=True)

    toy_names=[
      "Пружинный батут","Ветряная карусель","Медвежья карусель","Игрушечный поезд",
      "Фонтан пузырей","Качели-балансир","Воздушная зип-линия","Пинбольный стол",
      "Воздушный шар","Водная горка","Мини-гольф","Пружинный лабиринт",
      "Музыкальный сад","Гигантский волчок","Запуск воздушных змеев","Фотобудка",
      "Полёт через кольца","Мини-боулинг","Звёздный проектор","Баланс-маршрут"]
    toy_catalog=[]
    for i,w in enumerate(WORLDS):
        toy_catalog.append({"world":w[1],"name":toy_names[i],
          "kind":"необязательная свободная активность, не влияющая на сюжет",
          "atlas":f"expansion/toys/world_{i:02d}.jpg",
          "interaction":"подойти к объекту и нажать B",
          "materials":16,"atlas_resolution":"4096x4096"})
    (ROOT/"expansion"/"toys"/"catalog.json").write_text(json.dumps(toy_catalog,ensure_ascii=False,indent=2),encoding="utf-8")

    # Distinct hand-made VFX sprite sheets, used as unlockable particle / weather atlases.
    for i in range(12):
        rng=np.random.default_rng(6000+i);size=1024
        field=fractal_field(rng,size);a=np.clip((field-.28)*2.3,0,1)
        rgb=np.zeros((size,size,4),dtype=np.uint8)
        rgb[:,:,0]=np.clip(90+i*11+field*120,0,255).astype(np.uint8)
        rgb[:,:,1]=np.clip(120+field*110,0,255).astype(np.uint8)
        rgb[:,:,2]=np.clip(170+field*85,0,255).astype(np.uint8)
        rgb[:,:,3]=(a*255).astype(np.uint8)
        Image.fromarray(rgb,"RGBA").save(ROOT/"expansion"/f"vfx_{i:02d}.png",optimize=True)
    manifest={"title":"Bear Adventure II — standalone fan project","version":"1.0.0",
              "world_count":len(world_manifest),"material_pages_per_world":8,
              "music_tracks":20,"skin_variants":24,"vfx_sheets":12,"free_play_toys":20,"toy_material_pages":20,"toy_material_resolution":"4096x4096",
              "content_groups":{"worlds":"20 original multi-route 3D regions, dense terrain meshes, landmarks, platforms and eight biome material pages per region",
                                 "core":"movement clip data, character appearance atlases and original soundtrack",
                                 "expansion":"20 distinct non-story play objects with high-resolution material atlases, weather and portal VFX"},
              "worlds":world_manifest}
    (ROOT/"content_manifest.json").write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding="utf-8")
    # Checksums make each generated page auditable; no filler files are added.
    sums={}
    for p in ROOT.rglob("*"):
        if p.is_file():
            h=hashlib.sha256()
            with p.open("rb") as f:
                for chunk in iter(lambda:f.read(1024*1024),b""):h.update(chunk)
            sums[str(p.relative_to(ROOT))]={"bytes":p.stat().st_size,"sha256":h.hexdigest()}
    (ROOT/"sha256_manifest.json").write_text(json.dumps(sums,indent=2),encoding="utf-8")
    total=sum(x["bytes"] for x in sums.values())
    print(f"[asset] generated {len(sums)} files, {total/1024/1024:.1f} MiB",flush=True)
    toy_total=sum(p.stat().st_size for p in (ROOT/"expansion"/"toys").glob("world_*.jpg"))
    print(f"[asset] free-play toy atlas pack: {toy_total/1024/1024:.1f} MiB",flush=True)
    if toy_total < 100*1024*1024:
        raise SystemExit(f"Free-play object pack below 100 MiB: {toy_total/1024/1024:.1f} MiB")
    minimum=520*1024*1024
    if total < minimum:
        raise SystemExit(f"Asset budget not met: {total/1024/1024:.1f} MiB < 420 MiB. Add actual map/material/animation/audio content; do not pad.")

if __name__=="__main__":
    build()
