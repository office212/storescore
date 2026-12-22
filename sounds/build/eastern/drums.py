"""Hand-drum helpers. A stroke recorded few times gets further takes the way a hand varies it: slightly different place (band levels),
slightly different tension (pitch), another take's attack over this take's ring. Middle layers sit between two recorded layers."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from lib import *
from raw import *
from scipy.signal import resample_poly
def trim(x,dur=1.5,pre=.0015,thr=.03):
    e=np.convolve(x**2,np.ones(64)/64,'same'); on=int(np.argmax(e>e.max()*thr**2*10)); a=max(0,on-int(pre*SR)-32); y=x[a:a+int(dur*SR)].copy(); k=min(40,len(y)); y[:k]*=np.linspace(0,1,k); f=min(int(.06*SR),len(y)//4); y[-f:]*=np.linspace(1,0,f)**2; return y
def denoise(x,floor_db=None,tail=.12,keep=.02):
    """Fades the ring into silence where it reaches the room noise at the end of the take (per band)."""
    from scipy.signal import stft,istft
    f,t,Z=stft(x,SR,nperseg=1024,noverlap=768); n=max(4,int(tail*SR/256)); N=np.sqrt((abs(Z[:,-n:])**2).mean(1,keepdims=True)); G=np.clip(1-(1.6*N/(abs(Z)+1e-9))**2,keep,1); _,y=istft(Z*G,SR,nperseg=1024,noverlap=768); return y[:len(x)]
def bands(x,g,seed=None):
    """g: dB at log-spaced points 60..16000 Hz"""
    X=np.fft.rfft(x,2*len(x)); f=np.fft.rfftfreq(2*len(x),1/SR)+1; G=np.interp(np.log(f),np.log(np.geomspace(60,16000,len(g))),g); from scipy.signal import hilbert
    m=G*np.log(10)/20; full=np.concatenate([m,m[-2:0:-1]]); c=np.fft.ifft(full).real; w=np.zeros(len(full)); w[0]=1; w[1:len(full)//2]=2; w[len(full)//2]=1; H=np.exp(np.fft.fft(c*w))[:len(m)] # minimum phase, no pre-echo
    return np.fft.irfft(X*H,2*len(x))[:len(x)]
def rs(x,cents):
    a=int(round(4000*2**(cents/1200))); 
    n=np.arange(int(len(x)*4000/a))*a/4000; from scipy.interpolate import make_interp_spline
    return make_interp_spline(np.arange(len(x)),x,k=3)(np.minimum(n,len(x)-1))
def tilt(x,db,at=1200): # high shelf
    g=[db/(1+np.exp(-(np.log2(f/at))*2)) for f in np.geomspace(60,16000,12)]; return bands(x,g)
def damp(x,t60,start=.004):
    t=np.arange(len(x))/SR; return x*np.exp(-6.91*np.maximum(t-start,0)/t60)
def vary(takes,n,seed,cents=18,db=1.8):
    """n takes out of the recorded ones: the recorded first and untouched, then hand-varied ones."""
    r=np.random.default_rng(seed); out=[t.copy() for t in takes[:n]]
    while len(out)<n:
        i=len(out); a=takes[i%len(takes)]; b=takes[(i+1)%len(takes)]; L=min(len(a),len(b)); a=a[:L]; b=b[:L]*np.sqrt((a**2).mean()/((b**2).mean()+1e-12)); x=np.arange(L)/SR; w=np.clip((x-.012)/.02,0,1); lo=lp(a,1500); 
        y=b*(1-w)+a*w if len(takes)>1 else a
        y=bands(y,r.normal(0,db,9)); y=rs(y,r.normal(0,cents)); out.append(y*10**(r.normal(0,.5)/20))
    return out
def between(s,l,k=.5):
    """a layer between a soft and a loud take: the loud take brought k of the way to the soft one's band levels."""
    fc=np.geomspace(60,16000,9); P=[]
    for y in (s,l):
        S=abs(np.fft.rfft(y,2**16))**2; f=np.fft.rfftfreq(2**16,1/SR); P.append([10*np.log10(S[(f>c/1.45)&(f<c*1.45)].sum()+1e-9) for c in fc])
    d=np.array(P[0])-np.array(P[1]); return bands(l,np.clip(d,-40,6)*k)
class Kit:
    def __init__(s,id): s.id=id; s.d=ROOT+id+'/'; os.makedirs(s.d,exist_ok=True); s.S=[]
    def add(s,art,layers,src,gain=0.,pan=None):
        top=max(abs(y).max() for L in layers for y in L)
        for v,L in enumerate(layers):
            for r,y in enumerate(L):
                f=f'{art.lower()}_v{v}_r{r}.flac'; y=y*.85/top; k=len(y); y=y[:np.max(np.where(abs(y)>10**(-72/20)*.85)[0])+1] ; z=min(len(y)//5,900); y[-z:]*=np.linspace(1,0,z); sf.write(s.d+f,y,SR,subtype='PCM_24'); e=dict(file=f,key=None,art=art,vel=v,rr=r,loop=None,gainDb=gain,src=src)
                if pan is not None: e['pan']=pan
                s.S.append(e)
    def roll(s,strokes,dur,rate,seed,swell=.5):
        r=np.random.default_rng(seed); out=np.zeros(int((dur+.7)*SR)); t=0; i=0
        while t<dur:
            y=strokes[(i*2+r.integers(2))%len(strokes)]; g=(1-swell+swell*np.sin(np.pi*min(1,.25+t/dur*.75)))*(1 if i%2==0 else .72)*(1+r.normal(0,.08)); a=int(t*SR); L=min(len(y),len(out)-a); out[a:a+L]+=g*y[:L]; i+=1; t+=(1+r.normal(0,.04))/(rate*(1+.12*t/dur))
        return out
