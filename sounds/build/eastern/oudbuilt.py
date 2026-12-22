import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from strings import *
from check import worst
V=__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Chordophones/'; M=json.load(open('out/oud_meas.json'))
def pool():
    P=[]
    for r in json.load(open('out/dt.json')):
        if '/Normal/' in r['f'] and '_mf_' not in r['f']: P.append(('zither',r['f']))
    for f in glob.glob(V+'Composite Chordophones/Strumstick/**/*.wav',recursive=True):
        if not any(k in f.lower() for k in ('mute','strum_','fx')): P.append(('strumstick',f))
    for f in glob.glob(V+'Composite Chordophones/Folk Harp/EWHarp_Normal_*_v3_*.wav'): P.append(('harp',f))
    out=[]
    for k,f in P:
        x=np.concatenate([np.zeros(12000),load(f,0,3.2)]); e=np.convolve(x**2,np.ones(200)/200,'same'); on=int(np.argmax(e>e.max()*.02)); q,c=pitch(x[on+1500:on+20000]); m=float(midi(q))
        if not 38<=m<=80: continue
        try: A=apart(x,on,q)
        except Exception as er: continue
        if len(A['h'])<6: continue
        A.update(kind=k,m=m,f=f); out.append(A)
    return out
PO=pool(); print('sources',{k:sum(a['kind']==k for a in PO) for k in ('zither','strumstick','harp')})
lf=np.log(M['fc']); lh=np.log(M['hk']); TF=np.log([80,200,500,1000,1700,2500,4000,7000]); TT=[1.7,1.7,1.8,1.8,1.35,1.0,.65,.38]
def body_(f): return np.interp(np.log(f),lf,M['body'])
# fine structure of the wooden top over the smooth body curve: a few resonances, the same for every note (one instrument)
rb=np.random.default_rng(5); WG=np.geomspace(90,8000,70); WV=np.convolve(rb.normal(0,1,72),(.25,.5,.25),'valid')*3.4*np.clip(1.15-np.abs(np.log2(WG/900))/6,.4,1)
def lev(dy,r,low=0.):
    j={}
    def g(f,h):
        if h not in j: j[h]=r.normal(0,1.7)
        return body_(f)+np.interp(np.log(h),lh,M['pluck'])+np.interp(np.log(f),np.log(WG),WV)+j[h]+low*min(1,max(0,(h-13)/9))+dy*np.log2(max(f,300)/700)
    return g
t60=lambda f,k=1.: float(np.interp(np.log(f),TF,TT))*k
ed=np.array(M['ned']); 
def pick(A,seed,dy):
    """the plectrum: the source's own noise at the moment of attack, set to the band levels measured on the ouds"""
    q=A['resid'].copy(); r=np.random.default_rng(seed); f=np.fft.rfftfreq(4096,1/SR); w=q[30:30+int(.012*SR)]; w=w*np.hanning(2*len(w))[len(w):]; S=abs(np.fft.rfft(w,4096))**2; c=np.sqrt(ed[:-1]*ed[1:]); have=[10*np.log10(S[(f>=a)&(f<b)].sum()*2/4096+1e-12) for a,b in zip(ed[:-1],ed[1:])]
    d=np.array(M['noise'])-np.array(have)+dy*np.log2(np.maximum(c,300)/700); d=np.minimum(d,np.median(d)+15); X=np.fft.rfft(q,8192); F=np.fft.rfftfreq(8192,1/SR)+1; y=np.fft.irfft(X*10**(np.interp(np.log(F),np.log(c),d,left=-40)/20),8192)[:len(q)]
    t=(np.arange(len(q))-60)/SR; y*=np.clip(np.arange(len(q))/40,0,1)*np.exp(-np.maximum(t-.004,0)/.014); return y
def stiff(key): return float(np.interp(key,range(41,72,5),np.clip(M['B'][:7],2.5e-5,9e-5)))
def note(key,v,rr,nz=1.):
    best=None
    for t in range(12):   # a course can beat so slowly that it seems out of tune; take the next pluck then
        y=note1(key,v,rr,nz,t); e=abs(worst(y[0],key,stiff(key)))
        if best is None or e<best[0]: best=(e,y)
        if e<4: break
    return best[1]
def note1(key,v,rr,nz,t,one=False):
    sd=int(key*10)*100+v*10+rr+t*100000; r=np.random.default_rng(sd); near=sorted(PO,key=lambda a:abs(a['m']-key)+r.uniform(0,5)); 
    ks=['zither','strumstick','harp']; o=[next(a for a in near if a['kind']==ks[(rr+i+v)%(2 if i==0 else 3)]) for i in range(2)]
    if o[1] is o[0]: o[1]=near[1]
    dy=(-3.2,-1.2,.6)[v]; B=stiff(key); L=lev(dy,r,14*float(np.clip((47.5-key)/3.5,0,1))); D=2.6
    n=1 if key<41.5 else 2; up=(rr+v)%2  # plectrum meets the strings in the other order on the way up
    a=together(o[0],key-.4/100,L,t60,B,D,sd); b=together(o[1],key+(1.4+abs(r.normal(0,.4)))/100,lambda f,h:L(f,h)-(60. if one else 4.)-(1.0*np.sin(h*1.3+rr)),t60,B,D,sd+1)
    # finger or nut end and the pick's own time on the string: strings a moment apart
    g=int(abs(r.normal(.0021,.0006))*SR); y=np.zeros(int(D*SR)+70); y[60:60+len(a)]+=a; 
    if n==2: y[60+g:60+len(b)]+=b[:len(b)-g]
    p=pick(o[0],sd,dy*1.1)*(.75,.9,1.05)[v]*nz; y[:len(p)]+=p; p=pick(o[1],sd,dy*1.1)*.6*nz; y[g:g+len(p)]+=p
    # knock of the thin top under the hand
    t=np.arange(int(.12*SR))/SR; kn=sum(q*np.exp(-t/d)*np.sin(2*np.pi*f*t) for f,d,q in ((104,.022,.5),(196,.014,.45),(342,.009,.3))); y[60:60+len(kn)]+=kn*np.sqrt((y[60:4000]**2).mean())*(.25,.4,.55)[v]*(.3 if one else 1)
    return hp(y[20:],45),y
if __name__=='__main__':
    I=Inst('oud_built'); 
    for key in [41,43,45,47,49,51,53,54.5,56,57.5,59,60.5,62,64,66,68,70,72,74,76]:
        for v in range(3):
            for rr in range(4):
                y,_=note(key,v,rr); I.add(y,key,'pluck',v,rr,stiff=stiff(key),stroke='up' if (rr+v)%2 else 'down')
            b=None
            for t in range(10):
                z=damp(note1(key,v,9,.6,t,True)[0],.32,.012)[:int(.6*SR)]; q=abs(worst(z,key,stiff(key)))
                if b is None or q<b[0]: b=(q,z)
                if q<5: break
            I.add(b[1],key,'mute',v,0,stiff=stiff(key))
        # a finger falling from the tone above, for slides: the note begins 1.8 semitones up and settles in 70 ms
    write('oud_built',I.S,['vcsl'],40,78,"Built, not recorded: an oud from cleanly released plucked strings. Partial by partial the movement and beating, and the pick noise, come from real strings (Dan Tranh, strumstick and folk harp, all CC0); their levels, ring, stiffness and pick noise are set to what was measured on real oud notes. Two strings per note, under 2 cents and about 2 ms apart, plucked in turn from above and below. No sound of the measured recordings is inside.",player=dict(vibCents=10,vibHz=5,vibDelayMs=300,releaseMs=160,glideMs=70,tremoloHz=11,stereo=False,scoopCents=0),about=("Built from real plucked strings of other instruments, shaped to measurements of an oud. No oud recording is used.","בנוי ממיתרים אמיתיים של כלי פריטה אחרים, לפי מדידות של עוד. אין כאן הקלטה של עוד."),status='built from real strings of other instruments')
