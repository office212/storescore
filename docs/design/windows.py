# Window drawings. Units: 100 = one screen width; x -70..70, y -80..80, centre 0,0. Ops: [layer, mode, width, path]
# layer 0 lets light through, layer 1 stands in the way and sways. mode + adds, - cuts. width 0 fills, else strokes. hue 0..3
import json,math,random,sys
INS=json.load(open('instr.json'))
W={}
def f(x): return ('%.2f'%x).rstrip('0').rstrip('.')
def rect(x,y,w,h,r=0):
    if r: return f"M{f(x+r)} {f(y)}H{f(x+w-r)}Q{f(x+w)} {f(y)} {f(x+w)} {f(y+r)}V{f(y+h-r)}Q{f(x+w)} {f(y+h)} {f(x+w-r)} {f(y+h)}H{f(x+r)}Q{f(x)} {f(y+h)} {f(x)} {f(y+h-r)}V{f(y+r)}Q{f(x)} {f(y)} {f(x+r)} {f(y)}Z"
    return f"M{f(x)} {f(y)}H{f(x+w)}V{f(y+h)}H{f(x)}Z"
def poly(p): return 'M'+'L'.join(f"{f(x)} {f(y)}" for x,y in p)+'Z'
def line(*p): return 'M'+'L'.join(f"{f(x)} {f(y)}" for x,y in p)
K=.5523
def circ(x,y,r): return f"M{f(x-r)} {f(y)}C{f(x-r)} {f(y-r*K)} {f(x-r*K)} {f(y-r)} {f(x)} {f(y-r)}C{f(x+r*K)} {f(y-r)} {f(x+r)} {f(y-r*K)} {f(x+r)} {f(y)}C{f(x+r)} {f(y+r*K)} {f(x+r*K)} {f(y+r)} {f(x)} {f(y+r)}C{f(x-r*K)} {f(y+r)} {f(x-r)} {f(y+r*K)} {f(x-r)} {f(y)}Z"
def half(x,y,r): return f"M{f(x-r)} {f(y)}C{f(x-r)} {f(y-r*K)} {f(x-r*K)} {f(y-r)} {f(x)} {f(y-r)}C{f(x+r*K)} {f(y-r)} {f(x+r)} {f(y-r*K)} {f(x+r)} {f(y)}"
def arch(x,y,r,h): return half(x,y,r)+f"V{f(y+h)}H{f(x-r)}Z"
def leaf(x,y,a,l,w):
    ca,sa=math.cos(a),math.sin(a)
    P=lambda u,v:(x+u*ca-v*sa,y+u*sa+v*ca)
    q=[P(l*.3,-w),P(l*.75,-w*.8),P(l,0),P(l*.75,w*.8),P(l*.3,w)]
    n=lambda t:f"{f(t[0])} {f(t[1])}"
    return f"M{f(x)} {f(y)}C{n(q[0])} {n(q[1])} {n(q[2])}C{n(q[3])} {n(q[4])} {f(x)} {f(y)}Z"
def branch(rnd,x,y,a,n,step,l,w,bend=.05,both=True):
    """A stem with leaves; returns ops."""
    o=[];pts=[(x,y)]
    for i in range(n):
        a+=bend+rnd.uniform(-.06,.06);x+=math.cos(a)*step;y+=math.sin(a)*step;pts.append((x,y))
        k=1-.45*i/n
        for s in ((-1,1) if both else ((-1)**i,)): o.append([1,'+',0,leaf(x,y,a+s*rnd.uniform(.65,1.05),l*k*rnd.uniform(.85,1.15),w*k)])
    o.append([1,'+',0,leaf(x,y,a,l*.8,w*.8)]); return [[1,'+',.8,line(*pts)]]+o
def add(k,*o): W[k]=[list(x) for x in o]
def inst(name,x,y,s,layer=1,mode='+'):
    """One of our own instrument drawings as a silhouette, baseline at x,y."""
    import re
    out=[]
    for t,w,p in INS[name] if isinstance(INS,dict) else []:
        if t in 'ks': continue
        out.append([layer,mode,w*s,xf(p,x,y,s)])
    return out
def xf(p,x,y,s):
    import re
    tok=re.findall(r'[A-Za-z]|-?\d*\.?\d+(?:e-?\d+)?',p);o=[];c='M';i=0;n=0
    ox,oy=x-50*s,y-114*s
    while i<len(tok):
        if tok[i].isalpha(): c=tok[i];o.append(c);i+=1;n=0;continue
        v=float(tok[i]);u=c.upper();rel=c.islower()
        if u=='A':
            k=n%7
            v= v*s if k in(0,1) else v if k in(2,3,4) else v*s+(0 if rel else (ox if k==5 else oy))
        elif u=='H': v=v*s+(0 if rel else ox)
        elif u=='V': v=v*s+(0 if rel else oy)
        else: v=v*s+(0 if rel else (ox if n%2==0 else oy))
        o.append(f(v));n+=1;i+=1
    return ' '.join(o)
R=random.Random
# CAFE: tall window with panes, a cup on the sill, a fig branch leaning in
r=R(4)
add('CAFE',(0,'+',0,rect(-44,-66,88,118,2)),*[(0,'-',3.2,line((x,-70),(x,60))) for x in(-15,15)],*[(0,'-',3.2,line((-50,y),(50,y))) for y in(-37,-7,23)],
 (0,'-',0,"M4 50C-4 46 -7 38 -7 30H23C23 38 20 46 12 50Z"),(0,'-',2.4,"M22 33C31 31 32 42 19 43"),(0,'-',0,"M-14 50H30Q28 54 22 54H-6Q-12 54 -14 50Z"),
 *branch(r,-62,-62,.35,9,8,17,6),*branch(r,-60,-20,-.2,5,7,14,5),)
# RETAIL: shop window under a scalloped awning; the lettering is painted on the glass (drawn in the app's language by the painter)
sc="M-60 -80H60V-50"+''.join(f"Q{f(60-12*i-1)} -38 {f(60-12*i-6)} -38Q{f(60-12*i-11)} -38 {f(60-12*i-12)} -50" for i in range(10))+"Z"
add('RETAIL',(0,'+',0,rect(-54,-80,108,146,1)),(0,'-',0,sc),(0,'-',2.4,line((-60,34),(60,34))),(0,'-',2.4,line((-18,34),(-18,70))),(0,'-',2.4,line((18,34),(18,70))),
 (0,'T',30,"0 14"),(0,'-',1.1,line((-40,20),(40,20))),
 (1,'+',.9,line((-34,-60),(-34,-30))))
# SPA: reeds over water (the water itself is mathematics)
r=R(9);reeds=[]
for i in range(8):
    x=-66+i*7+r.uniform(-2,2);a=r.uniform(-.10,.22);h=r.uniform(95,150)-i*7;tx=x+h*math.sin(a)
    reeds.append([1,'+',0,f"M{f(x-1.5)} 82Q{f(x-1+(tx-x)*.3)} {f(82-h*.6)} {f(tx+h*.10)} {f(82-h)}Q{f(x+2.5+(tx-x)*.35)} {f(82-h*.55)} {f(x+1.8)} 82Z"])
add('SPA',(0,'+',0,rect(-70,-80,140,160)),*reeds)
# HOTEL: the great fanlight over the lobby doors, and a palm
o=[(0,'+',0,arch(0,-14,48,86))]
for i in range(1,8):
    a=math.pi*i/8;o.append((0,'-',1.7,line((-math.cos(a)*13,-14-math.sin(a)*13),(-math.cos(a)*50,-14-math.sin(a)*50))))
o+=[(0,'-',1.7,half(0,-14,31)),(0,'-',1.7,half(0,-14,13)),(0,'-',4.4,line((-50,-14),(50,-14))),(0,'-',4.4,line((0,-14),(0,80)))]
o+=[(0,'-',1.7,line((x,-14),(x,80))) for x in(-24,24)]+[(0,'-',1.7,line((-50,y),(50,y))) for y in(20,)]+[(0,'-',0,circ(-5,34,2.6)),(0,'-',0,circ(5,34,2.6))]
r=R(3);palm=[]
for a in(-2.6,-2.2,-1.75,-1.35,-.9,-.5,-.1):
    x,y=-46,60;L=46;pts=[]
    for i in range(12):
        x+=math.cos(a)*L/12;y+=math.sin(a)*L/12;a+=.10 if a>-1.57 else -.10;pts.append((x,y))
        for s in(-1,1): palm.append([1,'+',0,leaf(x,y,a+s*.75,15*(1-abs(i-5)/11),1.5)])
    palm.append([1,'+',.9,line((-46,60),*pts)])
add('HOTEL',*o,*palm)
# OFFICE: blinds, one slat hanging, cords, a monstera
o=[(0,'+',0,rect(-50,-70,100,130))]
for i in range(16):
    y=-68+i*8.2;t=2.6 if i==9 else 0
    o.append((0,'-',0,poly([(-54,y-t),(54,y+t),(54,y+t+4.1),(-54,y-t+4.1)])))
o+=[(0,'-',1,line((x,-80),(x,70))) for x in(-28,28)]+[(0,'-',.9,line((44,-80),(44,20))),(0,'-',0,circ(44,21,2))]
def mon(x,y,a,s):
    ca,sa=math.cos(a),math.sin(a);P=lambda u,v:(x+(u*ca-v*sa)*s,y+(u*sa+v*ca)*s)
    top=[(0,0),(-4,9),(3,17),(10,18),(9,9),(15,18),(21,17),(18,8),(25,14),(30,11),(26,5),(34,6),(40,0)]
    pts=[P(*q) for q in top]+[P(u,-v) for u,v in top[::-1]]
    return [[1,'+',0,poly(pts)],[1,'+',1,line(P(0,0),P(-26,4),P(-44,18))]]
add('OFFICE',*o,*mon(-40,30,-.7,1.05),*mon(-52,2,-1.25,.8),*mon(-22,54,-.25,.8))
# KIDS: paper cut-outs hanging in the window
def star(x,y,r1,r2,n,a0=-math.pi/2): return poly([(x+math.cos(a0+i*math.pi/n)*(r1 if i%2==0 else r2),y+math.sin(a0+i*math.pi/n)*(r1 if i%2==0 else r2)) for i in range(2*n)])
o=[(0,'+0',0,star(-26,-42,17,7.6,5)),(0,'+1',0,circ(24,-46,14)),(0,'+2',0,"M2 -22A17 17 0 1 0 14 6A14 14 0 1 1 2 -22Z"),
 (0,'+1',0,"M-46 12H-14L-20 24H-40Z"),(0,'+0',0,"M-29 9V-14L-13 9Z"),(0,'+2',0,"M-32 9V-9L-44 9Z"),
 (0,'+0',0,"M18 34Q12 34 12 28Q12 22 18 22Q20 14 28 14Q36 14 38 21Q46 21 46 28Q46 34 40 34Z"),(0,'+2',0,star(40,-14,9,4,5,.3)),
 (0,'+0',0,"M-18 40L-4 56L-18 74L-32 56Z"),(0,'+1',0,circ(-46,-14,6)),(0,'+2',0,circ(-52,-58,8)),(0,'+1',0,star(26,58,13,5.8,5,.1)),(0,'+0',0,circ(4,30,5)),(0,'+2',0,circ(50,48,6)),(0,'+0',0,circ(48,-70,7)),(0,'+2',0,circ(2,-66,6)),(0,'+1',0,circ(-48,38,5))]
add('KIDS',*o,*[(1,'+',.7,line((x,-90),(x,y))) for x,y in((-26,-58),(24,-59),(12,-22),(-29,-10),(28,14),(40,-22),(-18,40),(26,46),(-52,-65))])
# MIDDLE_EASTERN: carved star lattice in a pointed arch, a hanging lantern
A="M-46 80V-22C-46 -46 -22 -56 0 -76C22 -56 46 -46 46 -22V80Z"
o=[(0,'+',0,A)];s=23
for j in range(-4,5):
    for i in range(-3,4):
        x,y=i*s,j*s-4
        o.append((0,'-',1.9,star(x,y,s*.5,s*.5*.7654,8,math.pi/8*0)))
        o.append((0,'-',1.5,star(x,y,s*.235,s*.235*.5412*1.42,8,math.pi/8)))
        for k in range(4):
            a=k*math.pi/2; o.append((0,'-',1.5,line((x+math.cos(a)*s*.5,y+math.sin(a)*s*.5),(x+math.cos(a)*s*.5,y+math.sin(a)*s*.5+.01))))
        cx,cy=x+s/2,y+s/2
        o.append((0,'-',1.5,poly([(cx-s*.13,cy),(cx,cy-s*.13),(cx+s*.13,cy),(cx,cy+s*.13)])))
        for k in range(4):
            a=math.pi/4+k*math.pi/2;o.append((0,'-',1.5,line((x+math.cos(a)*s*.5,y+math.sin(a)*s*.5),(cx+math.cos(a+math.pi)*s*.13 if k==0 else x+math.cos(a)*s*.577,cy+math.sin(a+math.pi)*s*.13 if k==0 else y+math.sin(a)*s*.577))))
o.append((0,'M',0,A)); o.append((0,'-',3.2,A))
lan=[(1,'+',1.1,line((-26,-90),(-26,-30))),(1,'+',0,"M-26 -34C-22 -30 -18 -28 -17 -23H-35C-34 -28 -30 -30 -26 -34Z"),(1,'+',1.5,"M-34 -23L-39 -8L-33 9H-19L-13 -8L-18 -23"),(1,'+',1.2,line((-26,-23),(-26,9))),(1,'+',1.2,line((-39,-8),(-13,-8))),(1,'+',1.1,"M-34 -23L-26 -8L-33 9M-18 -23L-26 -8L-19 9"),(1,'+',0,"M-34 9H-18L-21 14H-31Z"),(1,'+',1,line((-26,14),(-26,22)))]
add('MIDDLE_EASTERN',*o,*lan)
# HASIDIC: twin round-headed windows, two candlesticks on the sill
o=[]
for x in(-25,25):
    o+=[(0,'+',0,arch(x,-34,20,88)),(0,'-',1.9,line((x,-60),(x,60))),(0,'-',1.9,half(x,-34,10)),(0,'-',1.9,line((x-22,-34),(x+22,-34))),(0,'-',1.9,line((x-22,-10),(x+22,-10))),(0,'-',1.9,line((x-22,14),(x+22,14)))]
    for a in(math.pi/4,3*math.pi/4): o.append((0,'-',1.6,line((x+math.cos(a)*10,-34-math.sin(a)*10),(x+math.cos(a)*22,-34-math.sin(a)*22))))
def candle(x,y,s=1):
    P=lambda q:' '.join((c if c.isalpha() else '') for c in q)
    b=[(-9,0),(9,0),(8,-3),(3,-5),(2,-10),(4,-13),(2,-16),(1.6,-26),(5,-29),(5,-31),(2.6,-31),(2.6,-46),(-2.6,-46),(-2.6,-31),(-5,-31),(-5,-29),(-1.6,-26),(-2,-16),(-4,-13),(-2,-10),(-3,-5),(-8,-3)]
    return [[0,'-',0,poly([(x+u*s,y+v*s) for u,v in b])],[0,'-',0,f"M{f(x)} {f(y-60*s)}C{f(x+4*s)} {f(y-54*s)} {f(x+3*s)} {f(y-48*s)} {f(x)} {f(y-48*s)}C{f(x-3*s)} {f(y-48*s)} {f(x-4*s)} {f(y-54*s)} {f(x)} {f(y-60*s)}Z"]]
add('HASIDIC',*o,*candle(-33,54,.72),*candle(-16,54,.72))
# MEDITERRANEAN: pergola and vine
r=R(12);o=[(0,'+',0,rect(-70,-80,140,160))]+[(0,'-',5.6,line((-74,y),(74,y+4))) for y in range(-76,90,15)]+[(0,'-',4,line((-30,-90),(-34,90))),(0,'-',4,line((36,-90),(32,90)))]
v=[]
def vine(x,y,s,a):
    P=[(0,0),(-6,-9),(2,-7),(6,-15),(10,-7),(18,-9),(15,-1),(22,4),(13,6),(12,13),(5,8),(-3,11),(-2,4)]
    ca,sa=math.cos(a),math.sin(a);return [1,'+',0,poly([(x+(u*ca-w*sa)*s,y+(u*sa+w*ca)*s) for u,w in P])]
for i in range(34):
    t=r.random();x=-66+t*70+r.uniform(-12,12);y=-78+(t**1.5)*30+r.uniform(-14,34)*(1-t*.6);v.append(vine(x,y,r.uniform(.45,.85),r.uniform(0,6.28)))
for i in range(14): v.append(vine(52+r.uniform(-14,18),-20+r.uniform(-12,70),r.uniform(.4,.75),r.uniform(0,6.28)))
add('MEDITERRANEAN',*o,*v)
# JAZZ: a round spot, louvres, the old microphone
o=[(0,'+',0,circ(4,-6,46))]+[(0,'-',2.6,line((-60,y),(60,y))) for y in range(-60,60,9)]
mic=[(0,'-',0,"M-22 -34Q-22 -46 -10 -46Q2 -46 2 -34V-10Q2 2 -10 2Q-22 2 -22 -10Z"),(0,'-',2.4,"M-27 -22V-10Q-27 7 -10 7Q7 7 7 -10V-22"),(0,'-',3,line((-10,6),(-10,60))),
 *[(0,'+',1.1,line((-18.5,y),(-1.5,y))) for y in(-38,-32.5,-18,-12.5,-7)],(0,'+',1.1,line((-18.5,-25),(-1.5,-25)))]
add('JAZZ',*o,*mic)
# CLASSICAL: the house curtain drawn apart, the spot between; folds are added by the painter
cur="M-70 -80H70V-46C40 -60 24 -62 0 -50C-24 -62 -40 -60 -70 -46Z"
L="M-70 -80H2C2 -40 -14 -6 -44 14C-36 34 -34 60 -34 90H-70Z";Rr="M70 -80H-2C-2 -40 14 -6 44 14C36 34 34 60 34 90H70Z"
add('CLASSICAL',(0,'+',0,rect(-70,-80,140,160)),(0,'-',0,L),(0,'-',0,Rr),(0,'-',0,cur),*[(0,m if False else '-',w,p) for _,m,w,p in inst('cello',0,66,.62,0,'-')])
# LOFI: window, a cat on the sill, a trailing plant
r=R(21)
cat="M-2 52C-6 36 0 22 10 14C8 8 8 2 9 -6L15 -1Q20 -3 25 -1L31 -6C32 2 32 8 29 13C38 24 40 38 37 52ZM36 50C46 52 54 47 53 37Q53 33 49.500 34.500C50 41 46 44 36 43Z"
tr=[]
for x0,n in((-40,9),(-31,6),(-49,7)):
    x,y=x0,-60;pts=[(x,y)]
    for i in range(n):
        x+=r.uniform(-2.5,2.5);y+=8.5;pts.append((x,y));tr.append([1,'+',0,leaf(x,y,(.4 if i%2 else 2.74)+r.uniform(-.2,.2),9.5,3.8)])
    tr.append([1,'+',.8,line(*pts)])
add('LOFI',(0,'+',0,rect(-46,-58,92,110,3)),(0,'-',2.8,line((0,-70),(0,60))),(0,'-',2.8,line((-50,-14),(50,-14))),(0,'-',0,cat),(1,'+',0,"M-54 -66H-26L-30 -52H-50Z"),(1,'+',.8,"M-54 -66L-40 -96L-26 -66"),*tr)
add('ELECTRONIC',(0,'+',0,rect(-70,-80,140,160)))
# ACOUSTIC: the crown of a tree in front of the sun
r=R(31);far=[];o=[]
for x,y,a,n in((-78,-74,.35,17),(-78,-46,.10,14),(-78,-14,-.05,13),(-78,22,.12,12),(-78,58,-.2,10),(78,-60,2.9,13),(78,-22,3.05,11),(78,22,3.2,12),(78,60,3.35,9),(-10,-88,1.4,8),(34,-88,1.9,9)):
    for _,m,w,p in branch(r,x,y,a,n,6.5,12.5,4.2,r.uniform(-.03,.04)): far.append((0,'-',w,p))
for x,y,a,n in((-76,-30,.25,9),(76,-84,2.5,12),(76,44,3.5,8)): o+=branch(r,x,y,a,n,9,17,5.6,.03)
add('ACOUSTIC',(0,'+',0,rect(-70,-80,140,160)),*far,*o)
# WORLD: kilim cut-outs
o=[]
def dia(x,y,w,h,st=4):
    p=[]
    for q in range(st): p+=[(x+w*q/st,y-h*(1-q/st)),(x+w*(q+1)/st,y-h*(1-q/st))]
    r1=p; r2=[(a,2*y-b) for a,b in p[::-1]]; q=r1+r2; return q+[(2*x-a,b) for a,b in q[::-1]]
for j in range(-3,4):
    for i in range(-2,3):
        x=i*34+(17 if j%2 else 0);y=j*25
        o+=[(0,'+',0,poly(dia(x,y,14.5,22))),(0,'-',0,poly(dia(x,y,9.5,14))),(0,'+',0,poly(dia(x,y,5,7.5,2)))]
add('WORLD',*o)
# SEASONAL: strings of lights out of focus, a pine twig
r=R(5);o=[]
for y0,sg in((-58,10),(-22,14),(18,12),(56,12)):
    for i in range(7):
        x=-62+i*21+r.uniform(-3,3);y=y0+sg*(1-((i-3)/3.)**2)+r.uniform(-4,4);o.append((0,'+%d'%r.randrange(3),0,circ(x,y,r.uniform(4.5,9.5))))
p=[]
for x,y,a in((-76,-66,.55),(-76,-30,.15),(-40,-90,1.0)):
    pts=[(x,y)]
    for i in range(22):
        x+=math.cos(a)*2.6;y+=math.sin(a)*2.6;a+=.012;pts.append((x,y))
        for s in(-1,1): p.append([1,'+',.7,line((x,y),(x+math.cos(a+s*.7)*(12-i*.3),y+math.sin(a+s*.7)*(12-i*.3)))])
    p.append([1,'+',1.2,line(*pts)])
add('SEASONAL',*o,*p)
json.dump(W,open('gobo.json','w'),separators=(',',':'));open('gobo.js','w').write('const GOBO='+json.dumps(W,separators=(',',':')))
print({k:len(json.dumps(v)) for k,v in W.items()})
