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


# ======================================================================== PACK HIVER
import math, random as _r

def ecrire_json(obj, *chemin):
    json.dump(obj, open(p(*chemin), 'w', encoding='utf-8'), indent=2, ensure_ascii=False)

# --- Herbe enneigée partout (références aux textures vanilla : neige + côté enneigé + terre)
ecrire_json({"parent": "minecraft:block/cube_bottom_top", "textures": {
    "bottom": "minecraft:block/dirt", "particle": "minecraft:block/snow",
    "side": "minecraft:block/grass_block_snow", "top": "minecraft:block/snow"}},
    'assets', 'noelmod', 'models', 'block', 'herbe_enneigee.json')
ecrire_json({"variants": {
    "snowy=false": [{"model": "noelmod:block/herbe_enneigee", "y": a} if a else {"model": "noelmod:block/herbe_enneigee"} for a in (0, 90, 180, 270)],
    "snowy=true": {"model": "minecraft:block/grass_block_snow"}}},
    'assets', 'minecraft', 'blockstates', 'grass_block.json')

# --- Feuilles saupoudrées de neige : textures de surcouche
_r.seed(26)
dessus = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); dd = dessus.load()
for y in range(16):
    for x in range(16):
        n = _r.random()
        if n < 0.62:
            v = 240 + _r.randint(0, 15)
            dd[x, y] = (v, v, min(255, v + 4), 255)
        elif n < 0.70:
            dd[x, y] = (215, 225, 240, 255)
dessus.save(p('assets', 'noelmod', 'textures', 'block', 'neige_feuilles.png'))
cote = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); dc = cote.load()
for x in range(16):
    h = 2 + (_r.random() < 0.5) + (_r.random() < 0.3)
    for y in range(h):
        v = 245 - y * 8
        dc[x, y] = (v, v, min(255, v + 6), 255)
    if _r.random() < 0.25:
        dc[x, h] = (230, 235, 245, 255)
cote.save(p('assets', 'noelmod', 'textures', 'block', 'neige_feuilles_cote.png'))

faces = {}
for f in ("down", "up", "north", "south", "west", "east"):
    faces[f] = {"uv": [0, 0, 16, 16], "texture": "#all", "tintindex": 0, "cullface": f}
neige = {"from": [-0.02, -0.02, -0.02], "to": [16.02, 16.02, 16.02], "faces": {
    "up": {"uv": [0, 0, 16, 16], "texture": "#neige_dessus", "cullface": "up"},
    **{f: {"uv": [0, 0, 16, 16], "texture": "#neige_cote", "cullface": f} for f in ("north", "south", "west", "east")}}}
ecrire_json({"parent": "block/block",
             "textures": {"particle": "#all", "neige_dessus": "noelmod:block/neige_feuilles", "neige_cote": "noelmod:block/neige_feuilles_cote"},
             "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}, neige]},
            'assets', 'minecraft', 'models', 'block', 'leaves.json')

# --- Lune de Noël : pleine lune avec le traîneau et les rennes en ombre chinoise
def lune():
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0)); d = im.load()
    cx, cy, r = 15.5, 15.5, 13
    for y in range(32):
        for x in range(32):
            dist = math.hypot(x - cx, y - cy)
            if dist <= r:
                v = 236 - int(dist * 1.6)
                d[x, y] = (v, v, min(255, v + 12), 255)
    for (x, y) in [(10, 9), (11, 9), (18, 20), (19, 21), (21, 11)]:
        d[x, y] = (200, 200, 214, 255)  # cratères
    S = (25, 30, 48, 255)
    # traîneau
    for x in range(14, 22): d[x, 19] = S
    for x in range(15, 21): d[x, 18] = S
    for y in range(15, 18): d[15, y] = S
    d[16, 16] = S; d[16, 17] = S; d[17, 17] = S
    d[13, 18] = S; d[22, 18] = S  # patins recourbés
    # rennes (3)
    for i, bx in enumerate((3, 7, 11)):
        by = 14 - i
        for x in range(bx, bx + 3): d[x, by] = S
        d[bx, by + 1] = S; d[bx + 2, by + 1] = S
        d[bx + 3, by - 1] = S; d[bx + 3, by - 2] = S; d[bx + 4, by - 3] = S
    for x in range(6, 14): d[x, 14 - (x - 6) // 4 + 1] = (25, 30, 48, 160)  # rênes
    return im
for nom in ("full_moon", "waning_gibbous", "third_quarter", "waning_crescent", "new_moon", "waxing_crescent", "first_quarter", "waxing_gibbous"):
    lune().save(p('assets', 'minecraft', 'textures', 'environment', 'celestial', 'moon', nom + '.png'))

# --- Icônes en pixel art pour le chat (police) : ❄ 🎁 🎄 🎅 -> ..
def icone(dessin):
    im = Image.new('RGBA', (9, 9), (0, 0, 0, 0)); d = im.load()
    for (x, y), c in dessin.items(): d[x, y] = c
    return im
B = (230, 245, 255, 255); C = (140, 200, 255, 255)
flocon = {}
for i in range(9):
    flocon[(4, i)] = B; flocon[(i, 4)] = B
for i in range(1, 8):
    flocon[(i, i)] = C; flocon[(i, 8 - i)] = C
flocon[(4, 4)] = (255, 255, 255, 255)
cadeau = {}
for y in range(3, 9):
    for x in range(1, 8): cadeau[(x, y)] = (214, 40, 40, 255) if y > 3 else (235, 70, 70, 255)
for y in range(3, 9): cadeau[(4, y)] = (255, 214, 64, 255)
for x in range(1, 8): cadeau[(x, 5)] = (255, 214, 64, 255)
for (x, y) in [(2, 1), (3, 2), (5, 2), (6, 1), (2, 2), (6, 2), (4, 2)]: cadeau[(x, y)] = (255, 214, 64, 255)
sapin = {}
for y, (a, b) in enumerate([(4, 4), (3, 5), (3, 5), (2, 6), (1, 7), (2, 6), (0, 8)]):
    for x in range(a, b + 1): sapin[(x, y + 1)] = (40, 130, 60, 255)
sapin[(4, 0)] = (255, 214, 64, 255); sapin[(4, 8)] = (110, 70, 40, 255)
for (x, y) in [(3, 3), (5, 5), (2, 6), (6, 7)]: sapin[(x, y)] = (220, 40, 40, 255)
bonnet = {}
for y, (a, b) in enumerate([(5, 6), (4, 6), (3, 6), (2, 6), (2, 6), (1, 7)]):
    for x in range(a, b + 1): bonnet[(x, y + 1)] = (210, 30, 40, 255)
for x in range(0, 9): bonnet[(x, 7)] = (245, 245, 245, 255); bonnet[(x, 8)] = (225, 225, 230, 255)
bonnet[(7, 0)] = (255, 255, 255, 255); bonnet[(8, 1)] = (255, 255, 255, 255); bonnet[(7, 1)] = (240, 240, 240, 255)
for nom, ic in (("flocon", flocon), ("cadeau", cadeau), ("sapin", sapin), ("bonnet", bonnet)):
    icone(ic).save(p('assets', 'noelmod', 'textures', 'font', nom + '.png'))
ecrire_json({"providers": [
    {"type": "bitmap", "file": "noelmod:font/flocon.png", "ascent": 8, "height": 9, "chars": [""]},
    {"type": "bitmap", "file": "noelmod:font/cadeau.png", "ascent": 8, "height": 9, "chars": [""]},
    {"type": "bitmap", "file": "noelmod:font/sapin.png", "ascent": 8, "height": 9, "chars": [""]},
    {"type": "bitmap", "file": "noelmod:font/bonnet.png", "ascent": 8, "height": 9, "chars": [""]}]},
    'assets', 'minecraft', 'font', 'default.json')

# ======================================================================== PACK NOËL (inspiré des packs « default style » de Noël, dessins originaux)
def img(w, h): 
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); return im, im.load()
_r.seed(1225)

# --- Sucre d'orge à la place de la canne à sucre (bloc non teinté + objet)
im, d = img(16, 16)
for cx in (3, 8, 13):
    for y in range(16):
        for dx in (-1, 0, 1):
            x = cx + dx
            if 0 <= x < 16:
                rouge = ((y + dx) // 2) % 2 == 0
                c = (215, 30, 40, 255) if rouge else (250, 250, 250, 255)
                if dx == 1: c = tuple(int(v * 0.8) for v in c[:3]) + (255,)
                d[x, y] = c
im.save(p('assets', 'minecraft', 'textures', 'block', 'sugar_cane.png'))
ecrire_json({"parent": "minecraft:block/cross", "textures": {"cross": "minecraft:block/sugar_cane"}},
            'assets', 'minecraft', 'models', 'block', 'sugar_cane.json')
im, d = img(16, 16)
crosse = [(10, 1), (11, 1), (12, 2), (13, 3), (13, 4), (12, 5), (9, 2), (8, 3), (8, 4)] + [(8 - k // 3, 5 + k) for k in range(10)]
for i, (x, y) in enumerate(crosse):
    for dx in (0, 1):
        if 0 <= x + dx < 16 and 0 <= y < 16:
            d[x + dx, y] = (215, 30, 40, 255) if (i // 2) % 2 == 0 else (250, 250, 250, 255)
im.save(p('assets', 'minecraft', 'textures', 'item', 'sugar_cane.png'))

# --- Bonhomme de neige à la place de la pivoine (plante haute)
BL = (246, 248, 252, 255); BO = (215, 222, 235, 255); NO = (30, 30, 36, 255); CA = (240, 130, 30, 255); EC = (200, 30, 40, 255)
def boule(d, cx, cy, r):
    for y in range(16):
        for x in range(16):
            dist = math.hypot(x - cx, y - cy)
            if dist <= r: d[x, y] = BO if (x - cx) + (y - cy) > r * 0.6 else BL
im, d = img(16, 16)          # bas : grosse boule + boule du milieu
boule(d, 7.5, 11, 5.2); boule(d, 7.5, 3.5, 3.8)
for y in (2, 4, 11): d[7, y] = NO
im.save(p('assets', 'minecraft', 'textures', 'block', 'peony_bottom.png'))
im, d = img(16, 16)          # haut : tête, écharpe, chapeau
boule(d, 7.5, 11.5, 3.6)
for x in range(4, 12): d[x, 14] = EC
d[10, 15] = EC
d[6, 11] = NO; d[9, 11] = NO; d[8, 12] = CA; d[9, 12] = CA
for x in range(5, 11): d[x, 8] = NO
for y in range(3, 8):
    for x in range(6, 10): d[x, y] = NO
for x in range(6, 10): d[x, 7] = EC
im.save(p('assets', 'minecraft', 'textures', 'block', 'peony_top.png'))
im, d = img(16, 16)          # objet : le bonhomme entier
for y in range(16):
    for x in range(16):
        for (cx, cy, r) in ((7.5, 12.5, 3.4), (7.5, 7.5, 2.6), (7.5, 3.8, 2.0)):
            if math.hypot(x - cx, y - cy) <= r: d[x, y] = BL if x <= cx else BO
for x in range(5, 11): d[x, 1] = NO
for x in range(6, 10): d[x, 0] = NO
d[6, 3] = NO; d[9, 3] = NO; d[8, 4] = CA; d[9, 4] = CA
for x in range(5, 11): d[x, 6] = EC
d[7, 8] = NO; d[7, 10] = NO; d[7, 12] = NO
im.save(p('assets', 'noelmod', 'textures', 'item', 'bonhomme.png'))
ecrire_json({"parent": "minecraft:item/generated", "textures": {"layer0": "noelmod:item/bonhomme"}},
            'assets', 'minecraft', 'models', 'item', 'peony.json')

# --- Biscuit : bonhomme en pain d'épices
im, d = img(16, 16)
PE = (176, 104, 48, 255); PF = (140, 78, 34, 255); GL = (250, 250, 250, 255)
forme = ["      ####      ", "     ######     ", "     ######     ", "      ####      ", "  ############  ",
         " ############## ", "  ############  ", "     ######     ", "     ######     ", "    ########    ",
         "    ###  ###    ", "   ###    ###   ", "   ###    ###   ", "   ##      ##   ", "                ", "                "]
for y, l in enumerate(forme):
    for x, ch in enumerate(l):
        if ch == '#': d[x, y + 1] = PE if x < 9 else PF
for (x, y) in [(6, 2), (9, 2), (7, 4), (8, 4), (7, 7), (7, 9), (2, 6), (13, 6), (4, 13), (11, 13)]: d[x, y] = GL
for (x, y) in [(6, 5), (7, 5), (8, 5)]: d[x, y] = (210, 40, 40, 255)
im.save(p('assets', 'minecraft', 'textures', 'item', 'cookie.png'))

# --- Creeper en pain d'épices (texture 64×32, glaçage blanc et boutons)
im, d = img(64, 32)
def zone(x0, y0, w, h, bord=True):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            v = _r.randint(-10, 10)
            d[x, y] = (176 + v, 104 + v // 2, 48, 255)
            if bord and (y == y0 + h - 1 or (y == y0 and h > 4)): d[x, y] = GL
for (x0, y0, w, h) in [(8, 0, 8, 8), (16, 0, 8, 8), (0, 8, 8, 8), (8, 8, 8, 8), (16, 8, 8, 8), (24, 8, 8, 8),
                       (20, 16, 8, 4), (28, 16, 8, 4), (16, 20, 4, 12), (20, 20, 8, 12), (28, 20, 4, 12), (32, 20, 8, 12),
                       (4, 16, 4, 4), (8, 16, 4, 4), (0, 20, 4, 6), (4, 20, 4, 6), (8, 20, 4, 6), (12, 20, 4, 6)]:
    zone(x0, y0, w, h)
VI = (60, 30, 15, 255)
for (x, y) in [(9, 11), (10, 11), (13, 11), (14, 11), (9, 12), (10, 12), (13, 12), (14, 12),
               (11, 13), (12, 13), (10, 14), (11, 14), (12, 14), (13, 14), (10, 15), (13, 15)]: d[x, y] = VI  # visage
for (x, y) in [(8, 10), (11, 10), (12, 10), (15, 10)]: d[x, y] = GL                                   # sourcils en glaçage
for y in (22, 25, 28): d[23, y] = (210, 40, 40, 255); d[24, y] = (210, 40, 40, 255)                       # boutons
for x in range(20, 28): d[x, 30] = GL
im.save(p('assets', 'minecraft', 'textures', 'entity', 'creeper', 'creeper.png'))

# --- Sélection de la barre d'objets en sucre d'orge (24×23)
im, d = img(24, 23)
for y in range(23):
    for x in range(24):
        if x < 2 or x > 21 or y < 2 or y > 20:
            d[x, y] = (215, 30, 40, 255) if ((x + y) // 2) % 2 == 0 else (250, 250, 250, 255)
im.save(p('assets', 'minecraft', 'textures', 'gui', 'sprites', 'hud', 'hotbar_selection.png'))

# --- Guirlandes lumineuses sur les sapins (épicéas) : points colorés + neige
im, d = img(16, 16)
couleurs = [(255, 60, 60, 255), (255, 210, 60, 255), (80, 170, 255, 255), (90, 230, 110, 255), (255, 120, 220, 255)]
for k in range(9):
    x, y = _r.randrange(1, 15), _r.randrange(1, 15)
    c = couleurs[k % len(couleurs)]
    d[x, y] = c
    halo = tuple(int(v * 0.75) for v in c[:3]) + (150,)
    for (a, b) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        if 0 <= x + a < 16 and 0 <= y + b < 16 and d[x + a, y + b][3] == 0: d[x + a, y + b] = halo
im.save(p('assets', 'noelmod', 'textures', 'block', 'guirlande.png'))
lumieres = {"from": [-0.04, -0.04, -0.04], "to": [16.04, 16.04, 16.04], "faces": {
    f: {"uv": [0, 0, 16, 16], "texture": "#lumieres", "cullface": f} for f in ("up", "north", "south", "west", "east")}}
ecrire_json({"parent": "block/block",
             "textures": {"particle": "#all", "all": "minecraft:block/spruce_leaves",
                          "neige_dessus": "noelmod:block/neige_feuilles", "neige_cote": "noelmod:block/neige_feuilles_cote",
                          "lumieres": "noelmod:block/guirlande"},
             "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}, neige, lumieres]},
            'assets', 'minecraft', 'models', 'block', 'spruce_leaves.json')

# ======================================================================== SHADERS INTERNES (rendu réaliste)
import shutil, os.path
_dossier_shaders = os.path.join(os.path.dirname(os.path.abspath(OUT)), 'shaders')
if os.path.isdir(_dossier_shaders):
    shutil.copytree(_dossier_shaders, OUT, dirs_exist_ok=True)

zp=str(pathlib.Path(__file__).parent/'noel-pack.zip')
with zipfile.ZipFile(zp,'w',zipfile.ZIP_DEFLATED) as z:
    for root,_,files in os.walk(OUT):
        for f in files:
            full=os.path.join(root,f); z.write(full,os.path.relpath(full,OUT))
print('ok')
