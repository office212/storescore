import sys,glob; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from drums import *
S=__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/'; ME=S+'Membranophones/Struck Membranophones/'; ID=S+'Idiophones/Struck Idiophones/'; O='dl/olpc/OpenPathMusic44V1/'
b=load('dl/commons/beben.flac')
def cut(t,e,fade=.05): a=int((t-.002)*SR); y=b[a:int((e-.012)*SR)].copy(); 
def cut(t,e,fade=.06):
    a=int((t-.01)*SR); w=b[a:a+int(.05*SR)]; en=np.convolve(w**2,np.ones(48)/48,'same'); a+=max(0,int(np.argmax(np.diff(en)>.12*np.diff(en).max()))-40); y=b[a:int((e-.045)*SR)].copy(); y[:30]*=np.linspace(0,1,30); y=damp(carry(y),.5,.03); f=int(.1*SR); y[-f:]*=np.cos(np.linspace(0,np.pi/2,f))**2; return y
def carry(y,t60=.45,extra=.45,order=260):
    """the stroke was cut off by the next one: let it ring on, predicted from its own last tenth of a second"""
    from scipy.linalg import solve_toeplitz
    from scipy.signal import lfilter,lfiltic
    z=y[-int(.1*SR):]*np.hanning(int(.1*SR)); r=np.correlate(z,z,'full')[len(z)-1:len(z)+order]; r[0]*=1+1e-6; a=solve_toeplitz(r[:-1],r[1:]); n=int(extra*SR); out=np.zeros(n); h=list(y[-order:][::-1]); A=np.concatenate([[1],-a]); zi=lfiltic([1],A,h); out,_=lfilter([1],A,np.zeros(n),zi=zi)
    out*=np.exp(-6.91*np.arange(n)/SR/t60); m=abs(y[-2000:]).max(); return np.concatenate([y,np.clip(out,-m,m)])
T=[.560,.839,1.219,1.486,1.736,2.122,2.397,2.656,3.036,3.320,3.585,3.982,4.275,4.513,4.928,5.216,5.451,5.851,6.130,6.385,6.734,7.062,8.0]
C={round(t,3):cut(t,e) for t,e in zip(T[:-1],T[1:])}
low=[C[t] for t in (.560,1.486,5.216,2.397,3.320,4.275,6.130)]; mid=[C[t] for t in (1.736,2.656,5.451,6.385,4.513)]; ring=[C[t] for t in (3.982,5.851,4.928,2.122,6.734,7.062,1.219)]
sofft=lambda y,g,s: tilt(y,s,1500)*g
def layers(t,n,seed,c=0,cents=0):
    t=[rs(y,cents) if cents else y for y in t]; r=[vary([sofft(y,g,s) for y in t[i%2:]+t[:i%2]],n,seed+i) for i,(g,s) in enumerate(((.3,-7),(.58,-3),(1.,0)))]; return r
if 1:
    k=Kit('kit_riq'); up=lambda L,c:[[rs(y,c) for y in l] for l in L]
    k.add('DUM',layers(low,5,1,cents=190),'beben low strokes, raised 2 semitones')
    tap=trim(load(O+'tambourine-classical-tap.wav'),.6); loud=trim(load(O+'tambourine-classical-loud.wav'),.6)
    def mix(a,c,g): L=max(len(a),len(c)); z=np.zeros(L); z[:len(a)]+=a; z[:len(c)]+=g*c*abs(a).max()/abs(c).max(); return z
    k.add('TEK',layers([mix(rs(y,150),tap if i%2 else loud,.55) for i,y in enumerate(mid)],5,11),'beben edge strokes + classical tambourine tap')
    k.add('KA',layers([rs(y,120)*.7 for y in ring],5,21),'beben ring-finger strokes')
    k.add('SAK',layers([mix(damp(trim(load(ME+f'Frame Drum/HDrumS_HitMuted_v3_rr{r}_Sum.wav'),.4),.12),damp(loud,.2),.7) for r in (1,2)],4,31),'small frame drum muted + tambourine')
    j=[trim(load(ID+f'Tambourine 2/Tamb2_Shake_rr{r}_Mid.wav'),.6) for r in (3,4)]+[trim(load(ID+f'Tambourine 1/Tamb1_Shake_rr{r}_Mid.wav'),.6) for r in (1,2)]
    j=[y/abs(y).max() for y in j]; k.add('RIQ_JINGLE',layers(j,5,41),'VCSL tambourine shakes'); k.add('TAMBOURINE',layers([y/abs(y).max() for y in [ring[0],ring[1],trim(load(ID+'Tambourine 2/Tamb2_Hit_v2_rr2_Mid.wav'),.6)]],3,45),'jingle strokes')
    th=trim(load(O+'tambourine-classical-thumbroll.wav'),1.1,thr=.01); sh=trim(load(O+'tambourine-classical-shake.wav'),1.2); k.add('ROLL',[[th*g,sh*g*.8] for g in (.35,.6,1.)],'classical tambourine thumb roll and shake')
    write('kit_riq',k.S,['beben','olpc1','vcsl'],0,127,"Real framed drum with jingles (Polish beben, close relative of the riq), single strokes, raised 1-2 semitones towards riq size, with taps, thumb roll and shake of a headed classical tambourine. No instrument sold as a riq was found under a clean licence. Strokes were recorded at one strength: softer layers are made (quieter, darker). The strokes follow each other quickly; past about 0.25 s the ring is predicted from the stroke's own last tenth of a second.",about=("Real frame drum with jingles and headed tambourine, played close to a riq.","תוף מסגרת אמיתי עם מצלתיים וטמבורין עם עור, קרובים לריק."),status='recorded on close relatives, ring shortened; soft layers derived')
if 1:
    k=Kit('kit_frame_drums'); F=lambda s,h,v,r:trim(denoise(load(ME+f'Frame Drum/HDrum{s}_{h}_v{v}_rr{r}_Sum.wav')),1.8)
    def two(s,h): a=[F(s,h,2,r) for r in (1,2)]; c=[F(s,h,3,r) for r in (1,2)]; m=[between(a[i],c[i])*.5 for i in (0,1)]; return a,m,c
    def nrm(A,g): p=[abs(y).max() for y in A]; return [y/max(p)*g for y in A]
    def lay(s,h,n,seed,f=lambda y:y,g=(.28,.55,1.)): return [vary(nrm([f(y) for y in A],q),n,seed+i) for i,(A,q) in enumerate(zip(two(s,h),g))]
    def rings(y,g,t=0): z=ring[t]; L=max(len(y),len(z)); o=np.zeros(L); o[:len(y)]+=y; q=int(.004*SR); m=min(len(z),L-q); o[q:q+m]+=hp(z,2500)[:m]*g*abs(y).max()/abs(z).max(); return o
    def snares(y,seed): # the gut strings under the skin: they rattle while the skin moves, so its own movement drives the noise
        n=lp(hp(np.random.default_rng(seed).normal(0,1,len(y)),900),5200); e=np.convolve(abs(lp(y,400)),np.ones(150)/150,'same'); g=np.maximum(np.sign(lp(y,400)),0); return y+n*e**1.3*(.35+.65*lp(g,3000))*.30/(e.max()**.3+1e-9)
    k.add('DAF_DUM',lay('L','Hit',4,1,lambda y:rings(y,.10)),'large hand drum + jingles of the beben'); k.add('DAF_RING',[nrm(l,g) for l,g in zip(layers([rings(damp(F('L','HitMuted',3,1+i%2),.3),.9,i) for i in range(4)],4,5),(.3,.55,1.))],'muted hand drum + jingles')
    k.add('BENDIR_DUM',[[snares(y,i*9+j) for j,y in enumerate(l)] for i,l in enumerate(lay('L','Hit',4,11,lambda y:rs(y,150)))],'large hand drum with made snare rattle')
    k.add('BENDIR_TAK',[[snares(y,i*9+j+50) for j,y in enumerate(l)] for i,l in enumerate(lay('S','HitMuted',4,21,lambda y:tilt(y,3,2000)))],'small hand drum, muted'); 
    k.add('DUM',lay('S','Hit',4,31),'small hand drum open'); k.add('TEK',lay('S','HitMuted',5,41,lambda y:tilt(rs(damp(y,.2),200),4,2000)),'small hand drum muted, raised 2 semitones'); k.add('KA',lay('S','HitMuted',4,51,lambda y:damp(rs(y,120),.13)),'small hand drum, short')
    write('kit_frame_drums',k.S,['vcsl','beben'],0,127,"Real hand drums (large and small frame drum, two dynamics with two takes each; middle layer and further takes derived). Daf rings are the real jingles of another frame drum added to the stroke. The buzz of the bendir's gut snares is made: noise driven by the skin's own movement.",status='recorded; rings layered, snare buzz modelled')
if 1:
    k=Kit('kit_davul'); D=lambda v,r:trim(denoise(load(ME+f'Bass Drum 1/BDrumNew_hit_v{v}_rr{r}_Sum.wav')),1.4)
    st=[trim(load(f),.25) for f in sorted(glob.glob(ME+'Snare Drum, Rope Tension/*sidestick*'))]; st=[y/abs(y).max() for y in st]
    def dd(y,g,i): y=damp(rs(y,220),.75,.05); y=y/abs(y).max(); z=lp(st[i%len(st)],3500); y=y.copy(); y[:len(z)]+=z*g; return y # the club's wooden knock
    k.add('DAVUL_DUM',[vary([dd(D(v,r),kn,r)*g for r in (1,2)],4,v) for v,kn,g in ((3,.05,.35),(5,.09,.62),(7,.14,1.))],'orchestral bass drum raised 2 semitones, damped, with stick knock')
    def dt(r,g): y=tilt(rs(damp(trim(denoise(load(ME+f'Frame Drum/HDrumS_HitMuted_v3_rr{r}_Sum.wav')),.5),.16),300),5,1800); y=y/abs(y).max(); z=hp(st[r%len(st)],1500); y[:min(len(z),len(y))]+=.35*z[:len(y)]; return y
    t=[dt(1,0),dt(2,0)]; k.add('DAVUL_TEK',layers(t,5,71),'thin side: small frame drum + stick'); k.add('TEK',layers([damp(y,.12) for y in t],4,75),'the same, short'); k.add('ROLL',[[k.roll([y/abs(y).max()*g for y in t],.5,15+r,90+r) for r in range(2)] for g in (.35,.6,1.)],'assembled from single switch strokes')
    write('kit_davul',k.S,['vcsl'],0,127,"Built from real drums: the low side is a real bass drum raised two semitones and damped with a wooden knock added; the thin side is a small frame drum with a stick. No davul recording with a clean licence was found.",about=("Built from a real bass drum, frame drum and stick; not a recording of a davul.","בנוי מתוף בס, תוף מסגרת ומקל אמיתיים; לא הקלטה של דאוול."),status='built from real relatives')
if 1: # sagat go into each kit that uses them
    a=trim(load(O+'fingercymbals.wav'),2.1); c=trim(load(O+'fingercymbals-large.wav'),1.6); a,c=[y/abs(y).max() for y in (a,c)]
    L=layers([a,c],4,81); short=layers([damp(a,.12),damp(c,.14)],3,85)
    for id in ('kit_riq','kit_darbuka','kit_frame_drums','kit_davul'):
        m=json.load(open(ROOT+id+'/manifest.json')); k=Kit(id); k.add('SAGAT',L,'finger cymbals'); m['samples']=[s for s in m['samples'] if s['art']!='SAGAT']+k.S
        if SRC['olpc1'] not in m['sources']: m['sources'].append(SRC['olpc1'])
        json.dump(m,open(ROOT+id+'/manifest.json','w'),indent=1,ensure_ascii=False); open(ROOT+id+'/READY','w').close()
