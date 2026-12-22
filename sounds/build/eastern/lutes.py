"""saz, buzuq, bouzouki, santur: real donor strings (own levels, ring, wobble, pick noise), laid as that instrument's courses, on a body of its own."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from strings import *
from check import worst
V=__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Chordophones/'; L3=dict(vl1=0,vl2=1,vl3=2,mf=0,f=1,ff=2)
def donors():
    F=[('zither',q['f'],L3[q['f'].split('_')[-2]]) for q in json.load(open('out/dt.json')) if '/Normal/' in q['f']]
    F+=[('strumstick',f,L3[re.search(r'_(vl\d)_',f)[1]]) for f in glob.glob(V+'Composite Chordophones/Strumstick/Finger/*Main*.wav')]; O=[]
    for k,f,v in F:
        x=np.concatenate([np.zeros(12000),load(f,0,4.)]); e=np.convolve(x**2,np.ones(200)/200,'same'); on=int(np.argmax(e>e.max()*.02)); q=pitch(x[on+1500:on+20000])[0]
        A=apart(x,on,q,dur=3.6)
        if len(A['h'])<6: continue
        A.update(kind=k,m=float(midi(q)),v=v,f=f); O.append(A)
    return O
import re
def string(A,key,sd,gain,tk=1.,B=None,shape=lambda f,h:0.,dur=3.6):
    r=np.random.default_rng(sd); d=dict(zip(A['h'],zip(A['lev'],A['t60']))); hh=np.array(A['h']); L=np.array(A['lev']); T=np.array(A['t60'])
    lev=lambda f,h:(d[h][0] if h in d else float(np.interp(h,hh,L,right=L[-3:].mean()-3*max(0,h-hh[-1]))-3))+r.normal(0,.8)+shape(f,h)
    t60=lambda f:float(np.clip((lambda h:d[h][1] if h in d else np.interp(h,hh,T))(int(round(f/float(hz(key)))))*tk,.15,6.))
    return together(A,key,lev,t60,A['B'] if B is None else B,dur,sd)*gain,A['resid']*gain
def take(PO,key,v,sd,kinds,cs,ws,octave,modes,tl,tk,pickgain,spread,dur,donorpick=None):
    r=np.random.default_rng(sd); y=np.zeros(int((dur+.1)*SR)); at=0.; used=[]; X=[]
    for i,(c,w) in enumerate(zip(cs,ws)):
        k=key+(octave[i] if octave else 0); K=kinds[(i+int(r.integers(2)))%len(kinds)]; g=sorted([a for a in PO if a['v']==v and a['kind']==K],key=lambda a:abs(a['m']-k)+r.uniform(0,2)+(50 if a['f'] in used else 0)); A=g[0]; used.append(A['f']); X.append((c,w,k,A))
    B=float(np.clip(np.median([a['B'] for _,_,_,a in X]),0,1.3e-4))   # one gauge of string in a course
    for i,(c,w,k,A) in enumerate(X):
        n=w/np.sqrt((10**(np.array(A['lev'])/10)).sum()); q,p=string(A,k+(c+r.normal(0,.2))/100,sd+i,n,tk,B,dur=dur); a=60+int(at*SR); y[a:a+len(q)]+=q[:len(y)-a]
        P=donorpick or A; p=P['resid']*w/np.sqrt((10**(np.array(P['lev'])/10)).sum())*pickgain; y[a-60:a-60+len(p)]+=p; at+=abs(r.normal(spread,spread*.35))
    return y,B
def build(id,PO,scale,cfg,rrs=3,mute=True):
    I=Inst(id)
    for key in scale:
        for v in range(3):
            for rr in range(rrs):
                b=None; c=dict(cfg); lo=c.pop('octbelow',0); c['octave']=([0,12,0,12][:len(c['cs'])] if key<lo else None)
                for t in range(10):
                    y,B=take(PO,key,v,int(key*10)*100+v*10+rr+t*100003,**c); e=abs(worst(y,key,B))
                    if b is None or e<b[0]: b=(e,y,B)
                    if e<4: break
                e,y,B=b; y=hp(body(tilt(y,c['tl'][v],2000),c['modes']),60); I.add(y,key,'pluck',v,rr,stiff=B,**({'stroke':'up' if rr%2 else 'down'} if id!='santur' else {}))
            if mute:   # damped: one string, short, chosen for a steady pitch
                b=None; c=dict(cfg); c.pop('octbelow',0); c['cs'],c['ws'],c['octave'],c['pickgain']=c['cs'][:1],c['ws'][:1],None,c['pickgain']*.7
                for t in range(8):
                    y,B=take(PO,key,v,int(key*10)*100+v*10+9+t*100003,**c); y=damp(y,.32,.01)[:int(.6*SR)]; e=abs(worst(y,key,B))
                    if b is None or e<b[0]: b=(e,y,B)
                    if e<5: break
                I.add(hp(body(tilt(b[1],c['tl'][v],2000),[(f,t,g*.5) for f,t,g in c['modes']]),60),key,'mute',v,0,stiff=b[2])
    return I
NOREC=" No clean recording of this instrument was found."
def ab(en,he): return ("Built from real plucked strings of related instruments; not a recording of %s."%en,"בנוי ממיתרים אמיתיים של כלי פריטה קרובים; לא הקלטה של %s."%he)
if __name__=='__main__':
    PO=cached('lutes',donors); w=sys.argv[1:]; rng=lambda a,b,s=2:list(range(a,b,s))
    if 'saz' in w: write('saz',build('saz',PO,rng(45,87),dict(kinds=['strumstick'],cs=(-.3,1.2),ws=(1,.62),octbelow=57,modes=((175,.05,.30),(390,.05,.34),(760,.035,.26)),tl=(3,3,2.5),tk=.85,pickgain=1.5,spread=.0022,dur=3.4)).S,['vcsl'],44,87,"Real steel strings on a small long-necked fretted instrument (strumstick, CC0, three dynamics), laid as double courses with an octave string below key 57 and the resonances of a deep bowl."+NOREC,about=ab('a saz','סאז'),player=dict(vibCents=8,vibHz=5.5,vibDelayMs=250,releaseMs=200,glideMs=50,tremoloHz=12,stereo=False,scoopCents=0),status='real strings of related instruments, built as double courses')
    if 'buzuq' in w: write('buzuq',build('buzuq',PO,rng(47,88),dict(kinds=['zither','strumstick'],cs=(-.3,1.2),ws=(1,.65),modes=((160,.06,.32),(330,.05,.32),(610,.04,.25)),tl=(1.5,1.5,1),tk=.7,pickgain=1.2,spread=.002,dur=3.)).S,['vcsl'],46,88,"Real steel strings of a strumstick and a Dan Tranh zither (CC0), laid as double courses on the resonances of a mid-sized bowl."+NOREC,about=ab('a buzuq','בוזוק'),player=dict(vibCents=8,vibHz=5.5,vibDelayMs=250,releaseMs=180,glideMs=50,tremoloHz=12,stereo=False,scoopCents=0),status='real strings of related instruments, built as double courses')
    if 'bouzouki' in w: write('bouzouki',build('bouzouki',PO,rng(48,89),dict(kinds=['zither','strumstick'],cs=(.3,-1.3),ws=(1,.75),octbelow=59,modes=((210,.05,.25),(480,.045,.30),(980,.03,.30)),tl=(4.5,4.5,4),tk=.9,pickgain=1.4,spread=.0018,dur=3.4)).S,['vcsl'],47,89,"Real steel strings of a strumstick and a Dan Tranh zither (CC0), laid as double courses, octave pairs below key 59, bright. Tremolo is the natural way to hold a note."+NOREC,about=ab('a bouzouki','בוזוקי'),player=dict(vibCents=8,vibHz=5.5,vibDelayMs=250,releaseMs=200,glideMs=40,tremoloHz=13,stereo=False,scoopCents=0),status='real strings of related instruments, built as double courses')
    if 'santur' in w:
        f=glob.glob('dl/olpc/Boul*/*ulcimer*')[0]; x=np.concatenate([np.zeros(12000),load(f)]); e=np.convolve(x**2,np.ones(200)/200,'same'); on=int(np.argmax(e>e.max()*.02)); H=apart(x,on,pitch(x[on+1500:on+20000])[0])
        SRC['boul']=S('One Laptop per Child sound library: Boulanger TamTam replacements','Richard Boulanger and students, Berklee College of Music',IA+'BoulangerTamTamReplacements','CC BY 3.0',BY3,'the stroke noise of the hammer')
        write('santur',build('santur',PO,rng(45,94),dict(kinds=['zither'],cs=(-.2,1.1,-1.,.6),ws=(1,.5,.42,.35),modes=((240,.08,.22),(560,.06,.25),(1250,.04,.2)),tl=(1,2,3),tk=1.35,pickgain=1.,spread=.0004,dur=5.,donorpick=H),mute=False).S,['vcsl','boul'],44,94,"Four real zither strings per note (Dan Tranh, CC0), struck together, with the hammer noise of a real hammered dulcimer (CC BY 3.0) and a long ring."+NOREC,about=ab('a santur','סנטור'),player=dict(vibCents=0,vibHz=0,vibDelayMs=0,releaseMs=900,glideMs=0,tremoloHz=12,stereo=False,scoopCents=0),status='real strings of related instruments, built as four-string courses')
