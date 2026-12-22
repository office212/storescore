import sys,json; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from course import *
from qref import stat,show
from strings import *
from check import worst
def load_po():
    PO=[]
    for q in json.load(open('out/dt.json')):
        if '/Normal/' not in q['f']: continue
        l=dict(mf=0,f=1,ff=2)[q['f'].split('_')[-2]]; x=np.concatenate([np.zeros(12000),load(q['f'],0,4.3)]); A=apart(x,q['on'],q['p'],dur=4.); A.update(m=q['m'],v=l,f=q['f']); PO.append(A)
    return PO
PO=cached('qanun',load_po)
def string(A,key,sd,gain,B):
    # the donor's own partial levels and ring, by partial number, over a smoothed line where one is missing; ring shortens a little as it goes up
    r=np.random.default_rng(sd); d=dict(zip(A['h'],zip(A['lev'],A['t60']))); hh=np.array(A['h']); L=np.array(A['lev']); T=np.array(A['t60'])
    def lev(f,h): return (d[h][0] if h in d else float(np.interp(h,hh,L,right=L[-3:].mean()-3*max(0,h-hh[-1]))-3))+r.normal(0,.8)
    tq={}
    def t60(f): h=int(round(f/hz(key))); t=d[h][1] if h in d else float(np.interp(h,hh,T)); return float(np.clip(t,.25,4.5))
    return together(A,key,lev,t60,B,4.0,sd)*gain, A['resid']*gain
def one(key,v,rr,t,n1=3):
    sd=int(key*10)*100+v*10+rr+t*100003; r=np.random.default_rng(sd); near=sorted([a for a in PO if a['v']==v],key=lambda a:abs(a['m']-key)+r.uniform(0,1.6))[:n1]; r.shuffle(near); B=float(np.clip(np.median([a['B'] for a in near]),0,1.3e-4))
    y=np.zeros(int(4.1*SR)); at=0.
    for A,g,c in zip(near,(1,.62,.5),(-.3,1.1,-.9)):
        n=g/np.sqrt((10**(np.array(A['lev'])/10)).sum()); q,p=string(A,key+(c+r.normal(0,.2))/100,sd,n,B); a=60+int(at*SR); y[a:a+len(q)]+=q[:len(y)-a]; y[a-60:a-60+len(p)]+=p; at+=abs(r.normal(.0017,.0006))
    return y,B
def skin(y,key,v): y=tilt(y,(3.5,3.,2.)[v]+(3.5 if 61<key<74 else 0),1700); y=body(y,((310,.09,.35),(520,.07,.3),(890,.05,.22))); return halo(y,[key+n for n in near_],-36,int(key*10),1.6)
I=Inst('qanun'); rep=[]
scale=[45,47,49,51,53,55,56.5,58,59.5,61,62.5,64,66,68,70,71.5,73,75,77,78.5,80,82,84,86]; near_=[2,5,7,12,-5,-12,3,4]
for key in scale:
    for v in range(3):
        for rr in range(3):
            b=None
            for t in range(10):
                y,B=one(key,v,rr,t); e=abs(worst(y,key,B))
                if b is None or e<b[0]: b=(e,y,B)
                if e<4: break
            e,y,B=b; y=skin(y,key,v); I.add(y,key,'pluck',v,rr,'dan tranh courses',stiff=B)
            if v==1 and rr==0: rep.append(stat(np.concatenate([np.zeros(9000),y]),9000+60,9000+int(1.2*SR),float(hz(key))))
        b=None
        for t in range(8):
            y,B=one(key,v,9,t,1); y=damp(y,.32,.01)[:int(.6*SR)]; e=abs(worst(y,key,B))
            if b is None or e<b[0]: b=(e,y,B)
            if e<5: break
        I.add(tilt(b[1],3,1700),key,'mute',v,0,stiff=b[2])
show('qanun(made)',rep)
write('qanun',I.S,['vcsl'],44,87,"No licence-clean qanun recording was found. Every string comes from a real plectrum-plucked zither string (Dan Tranh, CC0, three recorded dynamics), put together again partial by partial from its own levels, ring, wobble and pick noise, without the donor's drift in tuning; three separate recordings are laid together as one qanun course, tuned within about a cent and caught 1-3 ms apart, with a treble correction and short skin-panel resonances, and a faint answer of the open strings. So: real strings of a related zither, qanun by construction. Open strings: let notes ring over each other; two-hand tremolo = repeated plucks.",player=dict(vibCents=0,vibHz=0,vibDelayMs=0,releaseMs=700,glideMs=40,tremoloHz=12,stereo=False,scoopCents=0),about=('Built from real plectrum-plucked zither strings, three to a note as on a qanun. No recording of a qanun is used.', 'בנוי ממיתרי ציתר אמיתיים בפריטת מפרט, שלושה לכל צליל כמו בקאנון. אין כאן הקלטה של קאנון.'),status='real strings of a related zither, built into qanun courses')
