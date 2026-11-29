import json, os, zipfile
from PIL import Image, ImageDraw
import pathlib; OUT=str(pathlib.Path(__file__).parent/'src')
def p(*a):
    path=os.path.join(OUT,*a); os.makedirs(os.path.dirname(path),exist_ok=True); return path

# ---------- gift textures 16x16 ----------
def gift(box, box_dark, ribbon, ribbon_dark):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); d=im.load()
    # box body (rows 6..15, cols 2..13), lid (rows 4..6, cols 1..14)
    for y in range(7,15):
        for x in range(2,14):
            d[x,y]=box if x<11 else box_dark
    for y in range(4,7):
        for x in range(1,15):
            d[x,y]=box if y<6 else box_dark
    for x in range(1,15): d[x,4]=tuple(min(255,c+40) for c in box[:3])+(255,)
    # outline
    for y in range(4,15):
        for x in range(1,15):
            if d[x,y][3]:
                for nx,ny in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                    if not (0<=nx<16 and 0<=ny<16) or d[nx,ny][3]==0:
                        pass
    # ribbon vertical
    for y in range(4,15):
        d[7,y]=ribbon; d[8,y]=ribbon_dark
    # ribbon horizontal on body
    for x in range(2,14):
        d[x,10]=ribbon if x<11 else ribbon_dark
    # bow
    bow=[(5,1),(6,1),(4,2),(7,2),(5,3),(6,3),(9,1),(10,1),(8,2),(11,2),(9,3),(10,3),(7,3),(8,3),(6,2),(9,2),(5,2),(10,2)]
    for x,y in bow: d[x,y]=ribbon
    for x,y in [(7,3),(8,3)]: d[x,y]=ribbon_dark
    # dark outline around the shape
    out=im.copy(); od=out.load()
    for y in range(16):
        for x in range(16):
            if d[x,y][3]==0:
                if any(0<=x+a<16 and 0<=y+b<16 and d[x+a,y+b][3] for a,b in ((1,0),(-1,0),(0,1),(0,-1))):
                    od[x,y]=(40,20,20,255)
    # keep outline inside bounds only where adjacent
    return out
R=(214,40,40,255); Rd=(150,22,22,255)
G=(46,140,60,255); Gd=(26,95,38,255)
B=(50,120,210,255); Bd=(30,80,150,255)
O=(230,180,40,255); Od=(170,125,20,255)
W=(250,250,250,255); Wd=(205,210,220,255)
Y=(255,214,64,255); Yd=(200,150,20,255)
gifts={'cadeau_rouge':(R,Rd,Y,Yd),'cadeau_vert':(G,Gd,R,Rd),'cadeau_bleu':(B,Bd,W,Wd),'cadeau_or':(O,Od,R,Rd)}
for name,(a,b,c,e) in gifts.items():
    gift(a,b,c,e).save(p('assets','noelmod','textures','item',name+'.png'))
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"noelmod:item/"+name}},open(p('assets','noelmod','models','item',name+'.json'),'w'),indent=2)
    json.dump({"model":{"type":"minecraft:model","model":"noelmod:item/"+name}},open(p('assets','noelmod','items',name+'.json'),'w'),indent=2)

# ---------- Santa skin 64x64 (classic/wide layout) ----------
sk=Image.new('RGBA',(64,64),(0,0,0,0)); D=ImageDraw.Draw(sk)
def rect(x,y,w,h,c): D.rectangle([x,y,x+w-1,y+h-1],fill=c)
SKIN=(240,196,160,255); SKIN_D=(222,170,135,255)
RED=(196,28,36,255); RED_D=(150,18,26,255)
WHT=(245,245,245,255); WHT_D=(215,215,220,255)
BLK=(30,30,34,255); GOLD=(240,200,60,255); EYE=(40,60,110,255); CHEEK=(235,140,130,255)
# head: top(8,0) bottom(16,0) right(0,8) front(8,8) left(16,8) back(24,8)
rect(8,0,8,8,RED); rect(16,0,8,8,WHT)
for fx in (0,8,16,24):
    rect(fx,8,8,8,WHT_D if fx!=8 else WHT)   # sides & back: white hair/beard
    rect(fx,8,8,2,WHT)                         # fur band of the hat
rect(0,10,8,3,WHT); rect(16,10,8,3,WHT)
rect(24,10,8,6,WHT_D)
# face
rect(8,10,8,3,SKIN)
sk.putpixel((10,11),EYE); sk.putpixel((13,11),EYE)
sk.putpixel((9,12),CHEEK); sk.putpixel((14,12),CHEEK)
rect(11,12,2,1,SKIN_D)        # nose
rect(8,13,8,3,WHT)            # beard
rect(10,13,4,1,WHT_D)         # moustache
sk.putpixel((11,14),(170,60,60,255)); sk.putpixel((12,14),(170,60,60,255))  # mouth
# hat overlay (32,0): top red, front band
rect(40,0,8,8,RED); 
for fx in (32,40,48,56): rect(fx,8,8,1,WHT)
sk.putpixel((43,3),WHT); sk.putpixel((44,3),WHT); sk.putpixel((43,4),WHT); sk.putpixel((44,4),WHT)  # pompon
# body: top(20,16) bottom(28,16) right(16,20) front(20,20) left(28,20) back(32,20)
rect(20,16,8,4,RED); rect(28,16,8,4,RED)
rect(16,20,24,12,RED); rect(16,20,4,12,RED_D); rect(28,20,4,12,RED_D)
rect(23,20,2,12,WHT)                    # front trim
rect(16,27,24,2,BLK)                    # belt
rect(22,27,4,2,GOLD); rect(23,27,2,2,BLK) ; sk.putpixel((22,27),GOLD)
rect(16,31,24,1,WHT)                    # bottom fur
# right arm (40,16): top(44,16) bottom(48,16) right(40,20) front(44,20) left(48,20) back(52,20)
rect(44,16,8,4,RED); rect(40,20,16,12,RED); rect(40,20,4,12,RED_D)
rect(40,29,16,1,WHT); rect(40,30,16,2,BLK); rect(48,16,4,4,BLK)
# left arm (32,48): top(36,48) bottom(40,48) sides(32..48,52)
rect(36,48,8,4,RED); rect(32,52,16,12,RED); rect(44,52,4,12,RED_D)
rect(32,61,16,1,WHT); rect(32,62,16,2,BLK); rect(40,48,4,4,BLK)
# right leg (0,16): top(4,16) bottom(8,16) sides(0..16,20)
rect(4,16,8,4,RED); rect(0,20,16,12,RED); rect(0,20,4,12,RED_D)
rect(0,28,16,1,WHT); rect(0,29,16,3,BLK); rect(8,16,4,4,BLK)
# left leg (16,48)
rect(20,48,8,4,RED); rect(16,52,16,12,RED); rect(28,52,4,12,RED_D)
rect(16,60,16,1,WHT); rect(16,61,16,3,BLK); rect(24,48,4,4,BLK)
sk.save(p('assets','noelmod','textures','entity','pere_noel.png'))

# ---------- pack icon 64x64 ----------
ic=Image.new('RGBA',(64,64),(18,40,72,255)); I=ImageDraw.Draw(ic)
import random; random.seed(3)
for _ in range(40):
    x,y=random.randrange(64),random.randrange(48); ic.putpixel((x,y),(255,255,255,255))
I.rectangle([0,50,63,63],fill=(240,244,250,255))
# tree
for i,(w,y0) in enumerate([(10,10),(16,20),(22,30),(28,40)]):
    I.polygon([(32,y0-8),(32-w//2,y0+4),(32+w//2,y0+4)],fill=(30,110,50,255))
I.rectangle([30,44,33,50],fill=(110,70,40,255))
I.polygon([(32,1),(34,5),(38,5),(35,8),(36,12),(32,9),(28,12),(29,8),(26,5),(30,5)],fill=(255,214,64,255))
for (x,y,c) in [(28,18,(214,40,40,255)),(36,26,(255,214,64,255)),(26,34,(80,150,230,255)),(38,38,(214,40,40,255)),(31,30,(255,255,255,255))]:
    I.ellipse([x-1,y-1,x+1,y+1],fill=c)
g=gift(R,Rd,Y,Yd).resize((24,24),Image.NEAREST); ic.alpha_composite(g,(2,38))
g=gift(G,Gd,R,Rd).resize((20,20),Image.NEAREST); ic.alpha_composite(g,(42,42))
ic.save(p('pack.png'))

json.dump({"pack":{"description":["",{"text":"❄ ","color":"aqua"},{"text":"Pack de Noël","color":"red","bold":True},{"text":" — NoelMod","color":"gray"}],"min_format":[97,0],"max_format":[97,1]}},open(p('pack.mcmeta'),'w',encoding='utf-8'),indent=2,ensure_ascii=False)

zp=str(pathlib.Path(__file__).parent/'noel-pack.zip')
with zipfile.ZipFile(zp,'w',zipfile.ZIP_DEFLATED) as z:
    for root,_,files in os.walk(OUT):
        for f in files:
            full=os.path.join(root,f); z.write(full,os.path.relpath(full,OUT))
print('ok')
