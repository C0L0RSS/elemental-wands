#!/usr/bin/env python3
"""Build the Pyre King's GeckoLib art and local workshop.
A plain run writes the review candidate and the workshop. --install also writes the game's
copies (INSTALL) and the generated Java clip table. --check compares all of them without writing;
the workshop is an ignored local preview, so it is compared only where it has been built.
Requires Pillow and NumPy.
"""
import argparse
import io
import json
import math
import subprocess
from pathlib import Path
from PIL import Image
from geometry import BONES, PARTS, sword_bones, BLADE_SOCKETS, BLADE_HALF_EXTENTS, P, GUARD_DIRECTION

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / '.local-previews/pyre-king'
ASSETS = ROOT / 'src/main/resources/assets/elementalwands'
# What --install writes into the mod, from which candidate file.
INSTALL = {
    'pyre_king.geo.json': ASSETS / 'geckolib/models/pyre_king.geo.json',
    'pyre_king.animation.json': ASSETS / 'geckolib/animations/pyre_king.animation.json',
    'pyre_king.png': ASSETS / 'textures/entity/pyre_king.png',
    'pyre_king_glowmask.png': ASSETS / 'textures/entity/pyre_king_glowmask.png',
    'bladefire.png': ASSETS / 'textures/entity/pyre_king_bladefire.png',
}
EFFECTS = ASSETS / 'pyre_king_effects.json'
CLIPS_JAVA = ROOT / 'src/main/java/com/anton/elementalwands/entity/pyreking/PyreKingClips.java'
TRACKS = ROOT / 'src/main/resources/data/elementalwands/pyre_king_tracks.json'
TRACK_RATE = 120
ATLAS_W = 1024
PALETTES = {
    'armor': ['101017','1d1e29','30313d','474854','656677'],
    'flute': ['17141d','272733','3d3e4b','585c6a','898b93'],
    'coat': ['151719','222428','303236','414044','505052'],
    'gauntlet':['222326','353639','494a4c','5b5c5b'],
    'char':['111213','202122','2d2e2f','393a38'],
    'ash':['3c3d3a','62655f','8d9089','b3b4aa','d2d0c4'],
    'leather':['1c1614','302320','46302a','654036'],
    'trim':['38201b','703c21','aa652e','dc9e46','ffe296'],
    'gold':['49231a','935021','ce822d','f3b447','ffedaa'],
    'mask':['281519','6a321d','aa5e25','db903b','ffcc65'],
    'iron':['272a2d','42484c','60686c','87908c'],
    'dark_iron':['131517','1f2225','2e3236','42474b'],
    'lock_iron':['1e1a14','3a3122','5a4b2e','7d6a3d'],
    'curse':['22171a','3b2724','5a3a30','7a5040','94604a'],
    'tabard':['251018','55101c','8e1726','b42727','de4840'],
    'molten':['5c3410','8a5418','b07a26','d49a38','f0bd5a'],
    'crimson':['250e19','500f20','821627','ae272e','e74b37'],
    'burnt_cloth':['191718','2f2022','53292c','793631'],
    'ruby':['260f13','54151c','8b2028','b6383a','dc6250'],
    'steel':['16111e','302b3a','524957','918187','efc896'],
    'grip':['2e191a','4b2526','6a3531','915147'],
    'plate_edge':['131518','24272b','373a3d'], 'ember':['632511','a94412','d46c1c'],
    'void':['040206'], 'coal':['781808','be2d06'],
    'blaze':['ff5c08','ff920c'], 'heart':['ffcd27','ffef76'],
    'flare':['ff9612','ffcc25'], 'cinder':['ec3408','ff6509'],
    'shard':['c7360b','f2660d','ffb72e','ffe780'],
    'hot':['fff1aa'], 'lock':['813815','b95911','dd7f1d','f2ad3c'],
    'fire':['df3515','fb6518','ff9622','ffcf3e','fff09b'],
}
PALETTES['joint']=PALETTES['armor']
PALETTES['royal']=PALETTES['crimson']
PALETTES['hem']=PALETTES['trim']
PALETTES['fire_mid']=PALETTES['fire']
PALETTES['fire_tip']=PALETTES['fire']
PALETTES={k:[tuple(bytes.fromhex(c)) for c in v] for k,v in PALETTES.items()}


def hashed(x,y,seed):
    v=(x*73856093 ^ y*19349663 ^ seed*83492791)&0xffffffff
    v=((v^(v>>16))*0x45d9f3b)&0xffffffff
    v=((v^(v>>16))*0x45d9f3b)&0xffffffff
    return ((v^(v>>16))&0xffff)/65535


def paint(w,h,mat,seed,face):
    im=Image.new('RGBA',(w,h)); glow=Image.new('RGBA',(w,h)); p=im.load(); g=glow.load()
    pal=PALETTES[mat]
    for y in range(h):
        for x in range(w):
            q=hashed(x//2,y//2,seed)
            v=2+(1 if q>.82 else -1 if q<.17 else 0)
            alpha=255; emit=False
            if mat=='flute':
                # A cold ridge down the centre of the plate. Let the shadow
                # widen at the bottom, where the next plate overlaps it.
                dx=abs(2*x+1-w)/w
                v=3 if dx<.22 else 2 if dx<.78 else 1
                if x<w//2 and y<h*.5 and dx<.48:v+=1
                if y==0 or x==0:v=4
                if y==h-1 or x==w-1:v=0
                if q<.06:v=max(0,v-1)
            elif mat in ('armor','coat','gauntlet','joint'):
                # Quiet broad plates: grain is low contrast and no random emissive dashes.
                v=2+(1 if q>.94 else -1 if q<.08 else 0)
                if x==0 or y==0:v=3
                if x==w-1 or y==h-1:v=0
                if (x,y) in ((2,3),(w-3,3)):v=3
                if hashed(x//7,y//9,seed)<.08:v=max(0,v-1)
                # Joint heat stays on one short seam, never through the plate field.
                if mat=='joint' and face in ('north','south') and y==h-3 and w*.3<x<w*.55:
                    p[x,y]=(142,54,18,255);g[x,y]=(154,57,14,145);continue
            elif mat in ('trim','gold','iron','curse','hem','dark_iron','lock_iron'):
                # A bevel and diagonal glint across irregular metal facets; no grain bands.
                v=2 if mat in ('iron','dark_iron','lock_iron') else 3
                if x==0 or y==0:v=4
                if x==w-1 or y==h-1:v=1
                glint=int(w*.28+y*.32)
                if abs(x-glint)<=max(0,w//16):v=4
                tarnish=hashed(x//3,y//4,seed)
                # A full dark patch across a narrow gold strip looks like a gap.
                if tarnish<.10 and min(w,h)>3:
                    v=2 if mat in ('gold','trim') and min(w,h)<=6 else (0 if tarnish<.045 else 1)
                if mat=='curse':
                    v=2 if v>2 else v
                    if y==0 and (x+seed)%3==0:
                        color=(176,64,26)
                        p[x,y]=(*color,255);g[x,y]=(*color,90);continue
                if mat=='hem' and y>=h-2 and (x+seed)%7<4:
                    color=(196,91,21) if (x+seed)%7<2 else (144,47,13)
                    p[x,y]=(*color,255);g[x,y]=(*color,150);continue
            elif mat=='mask':
                v=3 if x<w*.7 else 2
                if hashed(x//4,y//5,seed)<.20: v=1
                # A single jagged crack per plate, with restrained molten pinholes.
                crack=(seed%max(1,w)+y//4+(y//9))%w if w>=20 else -9
                if x==crack and y>h*.2:
                    v=0
                    if y%9==6: p[x,y]=(224,86,17,255);g[x,y]=(162,43,6,180);continue
                if x==crack+1 and y%4==0: v=1
                if y==0: v=min(4,v+1)
            elif mat=='ash':
                # Hair grain: one-texel strands run down the lock, shadowed at the root and
                # pale toward the tip, with a dark parting every few strands.
                strand=hashed(x,0,seed+7)
                v=2+(1 if strand>.6 else 0)-(1 if strand<.2 else 0)
                if x%4==3 and w>5:v=1
                if y<h*.22:v-=1
                if y>h*.62:v+=1
                if hashed(x,y//4,seed)<.07:v-=1
                v=max(0,min(4,v))
                if hashed(x,y,seed)>.998:
                    p[x,y]=(166,85,32,255);g[x,y]=(120,42,10,110);continue
            elif mat in ('crimson','royal','burnt_cloth'):
                q2=hashed(x//4,y//6,seed+3)
                v=2+(1 if q2>.86 else -1 if q2<.12 else 0)
                if y>h-2-(x//2*7+seed)%5 or hashed(x//3,y//3,seed)<(.04 if y<h*.8 else .2): v=0
                if mat=='royal' and face=='south':
                    # A gold crown and a long diamond woven on one cape panel
                    # so the device stays intact even when the folds separate.
                    dx=abs(x-w//2)
                    crown=(10<=y<=16 and dx==0) or (12<=y<=16 and dx==5) or (15<=y<=17 and dx<=5)
                    diamond=abs(y-25)+2*dx
                    if crown or 8<=diamond<=9 or (dx==0 and 22<=y<=28):
                        p[x,y]=(*PALETTES['gold'][2 if y%3 else 3],255);continue
                if mat=='burnt_cloth' and y>h-3 and (x+seed)%4==0:
                    p[x,y]=(176,59,17,255); g[x,y]=(100,24,4,130);continue
            elif mat=='tabard':
                v=2+(1 if (x//2+y//3+seed)%5==0 else 0)
                if hashed(x//2,y//2,seed)<.12:v=1
                if face in ('north','south'):
                    if x in (1,w-2) and 1<y<h-2: p[x,y]=(*PALETTES['gold'][2],255);continue
                    cx=w/2-.5; top=int(h*.12)+4
                    rel=y-top; dx=abs(x-cx)
                    crown=(0<=rel<=2 and dx<=4.5) or (-3<=rel<0 and (dx<=.6 or 3.4<=dx<=4.6)) or (rel==-4 and dx<=.6) or (-2<=rel<0 and 1.4<=dx<=2.6 and rel==-1)
                    if crown: p[x,y]=(*PALETTES['gold'][3 if rel!=2 else 2],255);continue
                    if 4<=rel<=5 and dx<=1.1: p[x,y]=(255,150,40,255);g[x,y]=(255,120,20,200);continue
            elif mat=='molten':
                v=2 if y<h-2 else 4
                if y>=h-2: p[x,y]=(*pal[4],255);g[x,y]=(*pal[4],150);continue
            elif mat=='steel':
                edge=min(x,w-1-x)
                v=4 if edge==0 else 3 if edge==1 else 2 if edge<4 else 1
                if (y+x//2)%29<3:v=min(4,v+1)
                if face in ('east','west'):
                    v=3 if q>.3 else 2
                elif face in ('north','south') and w>=8:
                    # Mirrored on both sides. A seam of fire swells into
                    # hollow lozenges, echoing the shard on his cuirass.
                    dx=abs(x-w//2)
                    d=abs(y-h//2) if h>=18 else 6
                    if h>=36:d=abs(d-h//4)
                    if dx<=2:v=0
                    if dx==max(0,2-d//2):
                        color=(255,196,68) if d in (0,4,5) else (249,82,12)
                        p[x,y]=(*color,255);g[x,y]=(*color,255);continue
            elif mat=='grip': v=1 if (x+y)%5<2 else 3
            elif mat=='ruby': v=4 if x<2 and y<3 else 3 if y<h*.4 else 1
            elif mat.startswith('fire'):
                # Broad tapering tongues with transparent caps and a clear blade between edges.
                stage={'fire':0,'fire_mid':1,'fire_tip':2}[mat]
                if face in ('up','down'):alpha=0;v=0
                else:
                    rise=(h-1-y)/max(1,h-1)
                    mid=(w-1)*(.5+.13*rise)
                    radius=max(.45,w*.5*(1-rise*.86))
                    edge=abs(x-mid)/radius
                    if edge>1 or (rise>.88 and abs(x-mid)>.6):alpha=0;v=0
                    else:
                        heat=(1-rise)*.8+(1-edge)*.2-stage*.13
                        v=min(4,max(0,int(heat*5)))
                        alpha=int((225-stage*40)*(1-rise*.45))
                        if edge>.7:alpha=int(alpha*.65)
                emit=True
            elif mat in ('coal','blaze','heart','flare','cinder'):
                v=int(y>=h//2)
                emit=True
            elif mat in ('shard','hot','lock','ember'):
                v=min(len(pal)-1,1+int((1-abs(x-w/2)/max(w/2,1))*(len(pal)-2)))
                emit=True
            color=pal[max(0,min(len(pal)-1,v))]
            p[x,y]=(*color,alpha)
            if emit:g[x,y]=(*color,int(alpha*{'lock':.9,'ember':.6}.get(mat,1)))
    return im,glow


def blade_fire_texture():
    """Pixel flames using only the existing block-fire atlas's exact colors.

    Frames 0-3 are tall tongues with opaque yellow-white roots, orange bodies and red
    tips. Frames 4-7 are low licks: broad, orange-bodied and red-tipped, with only a
    small yellow heart and no white core, so a row of them reads as one fire.
    Only the one-pixel perimeter and terminal tip are translucent.
    """
    source=Image.open(HERE.parent/'fire/blockfire/textures/blockfire.png').convert('RGBA')
    result=Image.new('RGBA',(128,32))
    # Every flame's root is rounded, not flat, so a row of them along a slanted blade
    # cannot stack into horizontal bands.
    def rounded(rise):return math.sqrt(min(1,(rise+.05)/.22))
    for frame in range(4):
        for y in range(32):
            rise=(31-y)/31
            center=7.5+round(2*rise*math.sin(rise*5+frame*math.pi/2))
            radius=max(.5,7*(1-rise)**.65*rounded(rise))
            for x in range(16):
                edge=abs(x-center)/radius
                if edge>1:continue
                # A hot core broadens into the blade; its shoulder is yellow,
                # then orange/red. Two-pixel contour steps keep a crisp flame.
                if rise<.32 and edge<.52*(1-rise):row=0
                elif rise<.55 and edge<.72:row=1
                elif rise<.82:row=2
                else:row=3
                alpha=255
                if edge>.83:alpha=175
                if rise>.93:alpha=min(alpha,135)
                color=source.getpixel((frame*16+x,row*16+y%16))[:3]
                result.putpixel((frame*16+x,y),(*color,alpha))
    for frame in range(4):
        for y in range(32):
            rise=(31-y)/31
            center=7.5+1.6*rise*math.sin(rise*4+frame*math.pi/2)
            radius=max(.5,7.6*(1-rise)**.5*rounded(rise))
            for x in range(16):
                edge=abs(x-center)/radius
                if edge>1:continue
                if rise<.38 and edge<.30:row=1
                elif rise<.74:row=2
                else:row=3
                alpha=255
                if edge>.8:alpha=170
                if rise>.9:alpha=min(alpha,130)
                color=source.getpixel((frame*16+x,row*16+y%16))[:3]
                result.putpixel((64+frame*16+x,y),(*color,alpha))
    assert any(p[3]==255 and min(p[:3])>170 for p in list(result.get_flattened_data()))
    return result


def sculpt():
    faces=[]
    for seed,(c,mat,b) in enumerate(PARTS):
        w,h,d=c['size'];c['uv']={}
        for face,a,z in [('north',w,h),('south',w,h),('east',d,h),('west',d,h),('up',w,d),('down',w,d)]:
            faces.append((c,mat,seed,face,max(1,math.ceil(a*2)),max(1,math.ceil(z*2))))
    x=y=row=0
    for c,mat,seed,face,w,h in sorted(faces,key=lambda f:-f[-1]):
        if x+w+2>ATLAS_W:x=0;y+=row;row=0
        c['uv'][face]={'uv':[x+1,y+1],'uv_size':[w,h]}
        x+=w+2;row=max(row,h+2)
    height=2**math.ceil(math.log2(y+row))
    atlas=Image.new('RGBA',(ATLAS_W,height)); glow=Image.new('RGBA',atlas.size)
    for c,mat,seed,face,w,h in faces:
        im,gm=paint(w,h,mat,seed,face); pos=tuple(c['uv'][face]['uv']);atlas.paste(im,pos);glow.paste(gm,pos)
    def geo(bones,identifier):return {'format_version':'1.12.0','minecraft:geometry':[{'description':{
        'identifier':'geometry.'+identifier,'texture_width':ATLAS_W,'texture_height':height,
        'visible_bounds_width':9,'visible_bounds_height':9,'visible_bounds_offset':[0,3,0]},'bones':bones}]}
    return geo(BONES,'pyre_king'),geo(sword_bones(),'pyre_king_sword'),atlas,glow


def build():
    model,sword,atlas,glow=sculpt()
    def stable(o):
        """Numbers as every machine writes them: maths libraries disagree in the last digits
        and in the sign of a rounded zero, which must not make the files differ."""
        if isinstance(o,float):return round(o,9)+0.
        if isinstance(o,dict):return {k:stable(v) for k,v in o.items()}
        if isinstance(o,(list,tuple)):return [stable(v) for v in o]
        return o
    def packed(o):return (json.dumps(stable(o),indent=2)+'\n').encode()
    def png(im):b=io.BytesIO();im.save(b,format='PNG');return b.getvalue()
    # The exported guard stays static; effects.js owns the workshop-only sweep exercise.
    from rig import bake, fk, player, pivot_world, baked_point
    from geometry import WRIST_LINKS
    from clips import CLIPS, GROUND_SPEED, END_TURN, END_OFFSET, UNBOUND_CHAINS, BRAND, GRASP, SEAT_FRONT, ARM_TOP
    anim={'format_version':'1.8.0','animations':{'animation.pyre_king.guard':{'loop':True,'animation_length':1,'bones':{}}}}
    for name,(fn,length,loop) in CLIPS.items():
        anim['animations']['animation.pyre_king.'+name]=bake(fn,length,loop)
    # Check the actual exported link transforms against the throne and the held pose.
    for name,t in [('throned',0), ('awaken',6), ('awaken',7.325), ('awaken',8), ('awaken',GRASP)]:
        W=fk(player(anim['animations']['animation.pyre_king.'+name])(t))
        points=[pivot_world(W,n) for n,a,z in WRIST_LINKS]
        for i,(n,a,z) in enumerate(WRIST_LINKS):
            end=points[i]+W[n][:3,:3]@(baked_point(z)-baked_point(a))
            if i+1<len(points):assert math.dist(end,points[i+1])<.001, (t,n)
            if t==GRASP:assert abs(W[n]-W['hanging_wrist_chain']).max()<.001, (t,n)
        if t<GRASP:
            assert end[1]<ARM_TOP and end[2]<SEAT_FRONT, (t,end)
            assert math.dist(end[[0,2]],points[-1][[0,2]])<.005
    assets={
        'pyre_king.geo.json':packed(model),'pyre_king_sword.geo.json':packed(sword),
        'pyre_king.png':png(atlas),'pyre_king_glowmask.png':png(glow),'pyre_king.animation.json':packed(anim),
    }
    manifest={'revision':'Crowned knight · flame eyes','date':'2026-12-12','summary':'5-block masked king · 4.5-block greatsword · plough guard',
        'cubes':len(PARTS),'bones':len(BONES),'sword_cubes':sum(len(b['cubes']) for b in sword_bones()),
        'sword_bones':len(sword_bones()),'texture_size':list(atlas.size),
        'translucent_bones':[], 'material_by_cube':[m for c,m,b in PARTS],
        'measurement_targets':{'body_height':80,'sword_length':72,'blade_length':56,'blade_width':2*BLADE_HALF_EXTENTS[0][0],'grip_length':11.6,'player_height':28.8,'player_eye':25.6},
        'sword_root_pivot':[0,0,0], 'sword_tip_axis':'+Y', 'source_front':'-Z', 'guard_direction':GUARD_DIRECTION,
        'grasp_seconds':GRASP,
        'eye_fire':{'bones':['right_eye_flame','left_eye_flame'],'count':11,'seconds':.84,
                    'rise_pixels':3.75,'outward_pixels':1.25,'forward_pixels':1.9,'width_pixels':.79},
        'blade_fire':{'bone':'sword','units':'model pixels','socket_space':'relative to sword pivot before bone rotation; reflect X and divide by 16 before applying baked bone matrix',
            'king_pivot':list(P),'sword_pivot':[0,0,0],'sockets':BLADE_SOCKETS,
            'socket_half_extents':BLADE_HALF_EXTENTS,'root_edge_fraction':1,
            'root':'each flame roots root_edge_fraction of the way from its socket toward the uppermost edge of the blade cross-section, on the top face (half_extents: local X half width, local Z half thickness, model pixels)',
            'world_up':[0,1,0],'atlas':'bladefire.png','atlas_grid':[8,1],'tongue_frames':[0,1,2,3],'lick_frames':[4,5,6,7],'atlas_fps':8,
            'active_socket_indices':list(range(17)), 'peak_sockets':[[2,.74],[4,.98],[10,1.18],[11,.8],[15,1.06]],
            'palette_source':'art/fire/blockfire/textures/blockfire.png',
            # The swing response: workshop/effects.js reads every number below from here.
            # Units are blocks and seconds; "up" is world_up; x runs 0 at a flame's root to 1 at its tip.
            'swing':{
                'about':'Fire reacts to the blade\'s real motion and to the body\'s own travel. Burning gas leaves the steel and stays where the blade was, rising: a moving flame lies back along the path its root just travelled, never shorter than it stands still and never hanging below the blade, and a fast blow leaves one glowing sheet of fire across the arc the blade swept. Slow moves (walking, re-cocks) only lean the fire; at rest every flame stands upright exactly as in the still fire.',
                'faces':'Every flame face: pts (4 world points), n, uvs into bladefire.png, alpha in (0,1], trail (true on the wake). Optional alphas [a0,a1,a2,a3]: per-vertex opacity used instead of alpha (alpha is then their largest). Optional blend \'add\': drawn after all other flame faces, back to front among themselves, additively (SRC_ALPHA, ONE) with depth test on and depth writes off; faces without blend use normal alpha blending. Cores (trail false) are opaque: alpha 1, no alphas, no blend.',
                'history':'Each flame root\'s world position (after the upper-edge rooting) and the blade axis (first socket to last) at history_samples earlier moments history_step_seconds apart, plus now. The workshop re-poses the clip at those times (looping clips wrap; one-shots and the test sweep clamp at 0; only the sword and its ancestor bones are posed); a game should keep the actual recent positions. scene(...,opts) takes opts.travel, the body\'s own world velocity in blocks/s (the workshop passes [0,0,-ground_speed] for a walk or run played in place): the body moves through still air, so the sample at age a shifts by -travel*a. Jumps: one extra sample past the window is taken; the newest slice in which any socket moves faster than teleport_speed_blocks_per_second is a jump (a parent switch, a teleport, a loop seam); the cut also takes the next newer slice (a jump can end partway through it) and any newer ones beside it that still run faster than half that speed, and every older sample repeats the sample at the cut, so the fire never traces a jump. The speed test cannot tell a jump smeared over a 20 Hz key interval at under teleport_speed from a real blow; those are fixed in the bake. path(age) is a cubic Hermite curve through the samples with Catmull-Rom tangents (the newest and oldest samples take their own chord), each tangent limited to twice the shorter chord beside it so a sudden stop cannot throw a loop; it is sampled path_substeps times per slice to measure distance along it.',
                'history_samples':8,'history_step_seconds':.015,'path_substeps':3,'speed_samples':16,'teleport_speed_blocks_per_second':400,
                'speed':'Cut the window into speed_samples equal slices along the path. speed is the fastest slice, velocity (and now, its length) the newest. stream = the average of ramp(stream_speed, slice speed) weighted speed_samples..1 from newest to oldest, so it builds fast and eases off over the whole window after a stop. ramp([a,b],v) = smoothstep(ln(v/a)/ln(b/a)), 0 at or below a. lean_speed sets how far a flame follows its path, stream_speed how hard the air pulls it (rise lost, thinning, curl, flutter), wake_speed how brightly the swept sheet shows; walking (3 blocks/s) and the re-cocks between blows (5-26 blocks/s) stay below the wake.',
                'lean_speed_blocks_per_second':[2,20],'stream_speed_blocks_per_second':[8,60],'wake_speed_blocks_per_second':[20,90],
                'tongue':{'about':'Every lick (its root nudged 0..45% of the way to the next root) and peak; trail false, opaque. life = seconds*(0.75..1.25 per flame); travelled = the distance its root covered along the path within life; lean = ramp(lean_speed, travelled/life); reach = L*tanh(travelled/L) with L = height*stretch + reach_blocks. Points x = 0..1 (segments of them, or one quad when lean is 0): P(x) = root - up*sink + d(x) + up*rise*(x - bend*x*(1-x)) + flutter, where d(x) = lean*(path(the age at which the path has covered x*reach) - root) with its downward part scaled by sag, rise = height*(1 - stream*(1 - rise_kept)), bend = curl*stream, and flutter = flutter_blocks*stream*x*x waving along the current blade axis by sin(9.1t + phase + 3.3x) and up by 0.6*sin(13.7t + 1.7*phase + 4.1x), phase 2.3*socket (+1.1 on peaks). Then, in order: if the tip is closer to the root than height, the rise is topped up linearly along x until it is exactly height away; no joint turns more than max_turn_degrees (the rest of the strip rotates rigidly about that joint); the height floor once more. Width and depth scale by 1 - thinning*stream. The front, back and cross sheets keep their world X (width) and Z (depth) axes, carried at each point by the shortest rotation from up to the strip\'s direction; with lean 0 each sheet is one straight quad, the still fire exactly.',
                    'segments':4,'seconds':.06,'stretch':1.3,'reach_blocks':.25,'thinning':.35,'rise_kept':.6,'curl':.5,'flutter_blocks':.1,'sag':.15,'max_turn_degrees':70},
                'stream':{'about':'The wake (trail true): one sheet across the arc the blade swept. drawn = the tip root\'s path length over min(seconds, window); W = the age at which the tip\'s path covers max_length_blocks*tanh(drawn/max_length_blocks). Every plain root is sampled at ages W*k/rows (k = 0..rows, x = k/rows) and lifted by rise_blocks*x*x plus an upward flutter 0.6*flutter_blocks*stream*x*x*sin(13.7t + 1.7*phase + 4.1x), phase 1.9*socket + 0.7; quads join neighbouring roots at neighbouring ages. Per-vertex opacity = ramp(wake_speed, that root\'s speed at that age) * (1 - smoothstep(age/window)) * smoothstep(x/fade_in) * (1 - smoothstep((x - hold)/(1 - hold))) * (1 - smoothstep(drop/drop_fade_blocks)), drop being how far the vertex hangs below that root now: zero at the blade and at the old edge, and a rising blade\'s sheet fades out below it instead of hanging as a curtain. Every quad is emitted twice: a normally blended tint (opacity*tint) that turns what is behind it fire-coloured, then an additive glow (opacity*glow, blend add). Texture: one lick frame per columns_per_frame roots, using the middle frame_span of its width, v from v_start at the blade to v_end at the old edge, so the sheet is continuous near the blade and breaks into a few ragged tongues behind.',
                    'rows':6,'seconds':.12,'max_length_blocks':2.4,'tint':.45,'glow':.5,'fade_in':.3,'hold':.45,'columns_per_frame':3,'frame_span':.6,'v_start':.85,'v_end':.15,'rise_blocks':.35,'flutter_blocks':.12,'drop_fade_blocks':1.2}}},
        'loose_chains':{'markers':UNBOUND_CHAINS,'about':'Six empty marker bones on the torso. A clip (Unbound) moves a marker to where the far end of a loose chain is; at rest each sits on the chest chain. Whatever draws him draws a chain from the rest place of the marker on the torso to the marker when they are more than draw_beyond_blocks apart. The workshop (effects.js) draws heavy links with a little sag, bowed while the chain is swung so that its far end trails (the sideways velocity of its far end over the last second, passed through a damped oscillator of bow_period_seconds and bow_damping so the chain lags, overshoots and settles, times bow_seconds, at most bow_share of its length, largest two thirds of the way along), every third one hot, a barbed hook hook_blocks long on the far end, lying flat and curving to his left, and fire: a low flame about every flame_spacing_blocks and a tall one on the hook, upright where the chain is still and laid back along its travel where it moves.','draw_beyond_blocks':.6,'hook_blocks':1.25,'flame_spacing_blocks':.6,'bow_seconds':.09,'bow_share':.22,'bow_period_seconds':.55,'bow_damping':.45},
        # The Pyre Brand: effects.js and the game's renderer draw the blade's fire draining into the floor from
        # these numbers; the fight's rules (PyreKingRules) light the floor's fire between the same moments.
        'brand':{'about':'The Pyre Brand, drawn only while its clip plays (t = seconds into the clip). He drives the sword into the floor and its fire goes into the stone: from drain[0] to drain[1] the blade goes dark from the hilt down until only lit_floor of its sockets (counted from the point) still burn; from catch[0] to catch[1], as he tears it free, the fire runs back up the blade from the point. Between burn[0] and burn[1] the game burns a fan of the floor ahead of the sword as blocks of fire; neither the workshop nor this layer draws that.',
            'clip':BRAND['clip'],'drain':list(BRAND['drain']),'lit_floor':0,'catch':list(BRAND['catch']),'burn':list(BRAND['burn'])},
        'clips':{name:{'length':length,'loop':loop,'ground_speed':GROUND_SPEED.get(name,0),'end_turn_degrees':END_TURN.get(name,0),'end_offset_blocks':[float(v) for v in END_OFFSET.get(name,(0,0,0))]} for name,(fn,length,loop) in CLIPS.items()},
        'preview_rendering':'Shared effects.js samples posed sockets: a low overlapping flame roots on the blade\'s upper edge at every socket, making one continuous fringe, and five taller peaks break the silhouette. Still flames stand upright in world space. As the blade moves, it re-poses the clip at a few earlier moments (carried back by the body\'s own travel for a walk or run played in place): each flame lies back along the path its root just travelled, never shorter than it stands still and never hanging below the blade, and a fast blow leaves one sheet of fire across the arc the blade swept, faded in from the blade, tinted and glowing additively. Slow moves only lean the fire, everything settles upright within a fraction of a second after the blade stops, and a teleport or parent switch is never traced. No flame geometry in either sword export.'}
    # Measure the transformed corners with the same GeckoLib baker as the workshop.
    def baked(data):
        return json.loads(subprocess.check_output(['node',str(HERE/'export_scene.cjs'),'-'],input=packed(data)))
    body_scene, sword_scene = baked(model), baked(sword)
    body_y=[p[1] for f in body_scene['faces'] if f['bone'] not in ('sword','sword_fire','pommel_ring') for p in f['pts']]
    sword_y=[p[1] for f in sword_scene['faces'] if f['bone']!='sword_fire' for p in f['pts']]
    manifest['measured_body_height_blocks']=round(max(body_y)-min(body_y),6)
    manifest['measured_held_silhouette_height_blocks']=round(max(p[1] for f in body_scene['faces'] for p in f['pts'])-min(body_y),6)
    manifest['measured_sword_length_blocks']=round(max(sword_y)-min(sword_y),6)
    # Upright he is exactly 80 px; the guard's lean and lowered head cost a few hundredths.
    assert abs(manifest['measured_body_height_blocks']-5)<.1, manifest['measured_body_height_blocks']
    assert manifest['measured_sword_length_blocks']==4.5
    assert len(next(b for b in BONES if b['name']=='sword_fire')['cubes'])==0
    assert sum(b['name'].startswith('curse_chain_') for b in BONES)==1
    assert all(n in [b['name'] for b in BONES] for n in ['death_mask','crown','ash_beard','chest_shard','right_wrist_shackle','hanging_wrist_chain','tabard','mantle_collar'])
    assert not any(b['name'].startswith('coat_flap_') for b in BONES)
    assert sum(b['name'].startswith('mantle_scrap_') for b in BONES)==9
    # The cape's burnt hem and the tabard's tip end on the thigh, well clear of the knees,
    # so the legs show; the knee cops' gold is a thin edge, never a lid that can face the
    # camera when the shin swings back.
    lowest=lambda pick:16*min(p[1] for f in body_scene['faces'] if pick(f['bone']) for p in f['pts'])
    knee=max(b['pivot'][1] for b in BONES if b['name'].endswith('_shin'))
    assert lowest(lambda n:n.startswith('mantle_scrap_0'))>=knee+5, lowest(lambda n:n.startswith('mantle_scrap_0'))
    assert lowest(lambda n:n=='tabard')>=knee+5, lowest(lambda n:n=='tabard')
    assert all(c['size'][2]<=1.2 for c,m,b in PARTS if b.endswith('_shin') and m=='trim')
    # The legs stand as straight columns: seen from the front each knee lies on the line from
    # hip to ankle, and the knee cop stays inside the leg's outline instead of standing out
    # from it. Both legs are the same length, so the gaits need no pelvis hitch.
    piv={b['name']:b['pivot'] for b in BONES}
    for side in ('right','left'):
        h,k,a=(piv[side+part] for part in ('_thigh','_shin','_foot'))
        assert abs(k[0]-(h[0]+(a[0]-h[0])*(h[1]-k[1])/(h[1]-a[1])))<1e-6, (side,k)
        line=lambda y:abs(h[0])+(abs(a[0])-abs(h[0]))*(h[1]-y)/(h[1]-a[1])
        past=lambda part,lo,hi:max(16*abs(p[0])-line(16*p[1]) for f in body_scene['faces'] if f['bone']==side+part for p in f['pts'] if lo<=16*p[1]<=hi)
        assert past('_shin',k[1]-3,k[1]+3)<=past('_thigh',k[1],h[1]), (side,past('_shin',k[1]-3,k[1]+3),past('_thigh',k[1],h[1]))
    legs=[math.dist(piv[s+'_thigh'],piv[s+'_shin'])+math.dist(piv[s+'_shin'],piv[s+'_foot']) for s in ('right','left')]
    assert abs(legs[0]-legs[1])<.05, legs
    assets['bladefire.png']=png(blade_fire_texture())
    assets['blockfire.png']=(HERE.parent/'fire/blockfire/textures/blockfire.png').read_bytes()
    subprocess.run(['node',str(HERE/'check_effects.cjs')],input=packed({'king':model,'sword':sword,'manifest':manifest}),check=True)
    assets['manifest.json']=packed(manifest)
    # Validate hierarchy, UVs and the requested structural contract before writing anything.
    names=[b['name'] for b in BONES];assert len(names)==len(set(names))
    assert 200<=len(PARTS)<=450, len(PARTS)
    for b in BONES:
        assert not b.get('parent') or names.index(b['parent'])<names.index(b['name'])
        for c in b['cubes']:
            assert all(v>0 for v in c['size'])
            for f in c['uv'].values():assert all(0<=a and a+s<=lim for a,s,lim in zip(f['uv'],f['uv_size'],atlas.size))
    assert next(b for b in BONES if b['name']=='sword')['parent']=='right_hand'
    files={HERE/'candidate'/n:v for n,v in assets.items()}
    for p in (HERE/'workshop').iterdir():
        if p.suffix in ('.js','.css') or p.name=='viewer.template.html':
            files[OUT/'workshop'/('index.html' if p.name=='viewer.template.html' else p.name)]=p.read_bytes()
    files.update({OUT/'workshop/candidate'/n:v for n,v in assets.items()})
    return files,manifest,runtime(assets,manifest,model,atlas)


def numbers(o):
    """A manifest block without its prose: the numbers and names the game reads."""
    if isinstance(o,dict):return {k:numbers(v) for k,v in o.items() if not isinstance(v,str) or k in ('bone','clip')}
    return o


def tracks(animations):
    """Where his weapon is at every moment of every attack clip, for the fight: the wrist shackle,
    the pommel and the blade's tip, TRACK_RATE times a second, in the frame he started the clip
    in (blocks: right, up, forward). Zip, Lunge, Haul and the intro's own haul add how far the
    chain has brought him, and Unbound adds its six chains' ends and where they leave his
    chest. The server sweeps these for hits, so what is drawn is what strikes."""
    import numpy as np
    from rig import fk, player, pivot_world, SWORD_LENGTH
    from clips import TRACKED, CLIPS, TRAVEL, UNBOUND_CHAINS
    def flat(points):return [round(float(v)+0.,3) for q in points for v in (q[0],q[1],-q[2])]
    out={}
    for name in TRACKED:
        at=player(animations['animation.pyre_king.'+name]);n=round(CLIPS[name][1]*TRACK_RATE)+1
        wrist,pommel,tip,chest,ends=[],[],[],[],[[] for _ in UNBOUND_CHAINS]
        for i in range(n):
            W=fk(at(i/TRACK_RATE));p=pivot_world(W,'sword')
            wrist.append(pivot_world(W,'right_wrist_shackle'));pommel.append(p)
            tip.append(p+SWORD_LENGTH*(W['sword'][:3,:3]@np.array([0,1,0])))
            if name=='unbound':
                chest.append(pivot_world({UNBOUND_CHAINS[0]:W['torso']},UNBOUND_CHAINS[0]))   # where the markers rest
                for j,marker in enumerate(UNBOUND_CHAINS):ends[j].append(pivot_world(W,marker))
        clip={'samples':n,'wrist':flat(wrist),'pommel':flat(pommel),'tip':flat(tip)}
        if name in TRAVEL:clip['travel']=[round(-float(TRAVEL[name](i/TRACK_RATE)[2])+0.,3) for i in range(n)]
        if name=='unbound':clip['chest']=flat(chest);clip['chains']=[flat(e) for e in ends]
        out[name]=clip
    body=',\n'.join('    %s: %s'%(json.dumps(k),json.dumps(v,separators=(',',':'))) for k,v in out.items())
    return ('{\n  "rate": %d,\n  "sword_blocks": %s,\n  "clips": {\n%s\n  }\n}\n'%(TRACK_RATE,SWORD_LENGTH,body)).encode()


def runtime(assets,manifest,model,atlas):
    """The game's files: the candidate's model, clips and textures under their runtime names, the
    effect numbers the renderer reads (the same ones the workshop's effects.js reads from the
    manifest), and the clip table as Java so the server knows each clip's length."""
    files={path:assets[name] for name,path in INSTALL.items()}
    bones={b['name']:b for b in model['minecraft:geometry'][0]['bones']}
    def rect(bone):                                  # the first cube's north face, as u0 v0 u1 v1 of the atlas
        f=bones[bone]['cubes'][0]['uv']['north'];(u,v),(w,h)=f['uv'],f['uv_size']
        return [u/atlas.size[0],v/atlas.size[1],(u+w)/atlas.size[0],(v+h)/atlas.size[1]]
    effects={'eye_fire':manifest['eye_fire'],'blade_fire':numbers(manifest['blade_fire']),'loose_chains':numbers(manifest['loose_chains']),'brand':numbers(manifest['brand']),
             'chain':{'wrist_bone':'right_wrist_shackle','sword_bone':'sword','hidden_tether':'hanging_wrist_chain',
                      'draw_beyond_blocks':.8,'bow_share':.12,'iron_uv':rect('wrist_link_1'),'hot_uv':rect('chest_shard')}}
    files[EFFECTS]=(json.dumps(effects,indent=2)+'\n').encode()
    files[TRACKS]=tracks(json.loads(assets['pyre_king.animation.json'])['animations'])
    rows=',\n'.join('        new Clip("%s", %sf, %s, %sf, %sf, %sf, %sf)'%(name,c['length'],str(c['loop']).lower(),c['end_turn_degrees'],*c['end_offset_blocks'])
                    for name,c in manifest['clips'].items())
    files[CLIPS_JAVA]=('''package com.anton.elementalwands.entity.pyreking;

import java.util.List;

/**
 * The Pyre King's clips: generated by art/pyre_king/build_art.py --install from clips.py. Do not edit.
 * endTurnDegrees (to his left) and end (blocks, in the frame he started in) say where a clip leaves him.
 */
public final class PyreKingClips {
    private PyreKingClips() {}

    public record Clip(String name, float seconds, boolean loop, float endTurnDegrees, float endX, float endY, float endZ) {
        public String animation() { return "animation.pyre_king." + name; }
    }

    public static final List<Clip> ALL = List.of(
'''+rows+''');

    public static Clip get(String name) {
        for (Clip clip : ALL) if (clip.name().equals(name)) return clip;
        return null;
    }
}
''').encode()
    return files


def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--check',action='store_true')
    p.add_argument('--install',action='store_true',help="also write the game's copies and PyreKingClips.java");args=p.parse_args()
    if args.check and args.install:p.error('--check never writes; run --install alone')
    files,manifest,installed=build();bad=[]
    if args.check or args.install:files={**files,**installed}
    if args.check and not (OUT/'workshop').exists():
        files={path:data for path,data in files.items() if OUT not in path.parents}
        print('The workshop has not been built here; checking the tracked files only.')
    for path,data in files.items():
        if args.check:
            if not path.exists() or path.read_bytes()!=data:bad.append(str(path.relative_to(ROOT)))
        else:path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(data)
    if bad:raise SystemExit('Stale or missing outputs:\n'+'\n'.join(bad))
    print(('CHECK OK' if args.check else 'INSTALLED' if args.install else 'BUILT')+f": {manifest['cubes']} cubes / {manifest['bones']} bones; sword {manifest['sword_cubes']} cubes / {manifest['sword_bones']} bones; atlas {manifest['texture_size']}")
if __name__=='__main__':main()
