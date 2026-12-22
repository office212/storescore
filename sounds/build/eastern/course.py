"""Several real single-string plucks laid together as one double or triple course: each string is its own recording, tuned to the key
within a cent or two and caught by the plectrum a moment after its neighbour."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from drums import *
from pluck import refine,band
from scipy.signal import butter,sosfiltfilt
class Bank:
    """notes: list of (layer, midi, waveform cut 2 ms before its attack)"""
    def __init__(s,notes): s.n=notes
    def pick(s,layer,key,k,seed,reach=3.2):
        r=np.random.default_rng(seed); g=sorted([(abs(m-key)+.35*abs(l-layer)*3+r.uniform(0,.9),i) for i,(l,m,_) in enumerate(s.n) if l==layer and abs(m-key)<=reach])
        return [s.n[i] for _,i in g[:k]]
def body(x,modes,seed=0):
    """soundboard or skin: adds short ringing at its own resonances, driven by the string itself. modes: (Hz, T60 s, level)"""
    out=x.copy(); X=np.fft.rfft(x,2*len(x)); f=np.fft.rfftfreq(2*len(x),1/SR); s=2j*np.pi*f; H=np.zeros(len(f),complex)
    for fc,t,g in modes: a=6.91/t; w=2*np.pi*fc; H+=g*(2*a*s)/(s*s+2*a*s+w*w)
    return x+np.fft.irfft(X*H,2*len(x))[:len(x)]
def course(bank,layer,key,seed,strings=3,spread=.0016,det=1.3,dur=4.,octave=None,w=(1,.92,.85)):
    r=np.random.default_rng(seed); P=bank.pick(layer,key,strings,seed); out=np.zeros(int(dur*SR)); t=0.; 
    if not P: return None
    for i in range(strings):
        l,m,x=P[i%len(P)]; up=octave[i] if octave else 0
        if up: q=bank.pick(layer,key+up,1,seed+7); l,m,x=q[0] if q else (l,m,x)
        c=(key+(up if up and q else 0)-m)*100+r.normal(0,det) if i or 1 else 0; y=rs(x,c); y=y/np.sqrt((y[:int(.4*SR)]**2).mean()+1e-12)
        if i>=len(P): y=bands(y,r.normal(0,2.5,9))
        a=int(t*SR); L=min(len(y),len(out)-a); out[a:a+L]+=w[i]*(1+r.normal(0,.06))*y[:L]; t+=abs(r.normal(spread,spread*.35))
    f=int(.3*SR); out[-f:]*=np.linspace(1,0,f)**2; return out
def halo(x,keys,level=-36,seed=0,t60=3.):
    """the other open strings answering: those that share a partial with the note ring on softly"""
    r=np.random.default_rng(seed); X=np.fft.rfft(x,2*len(x)); f=np.fft.rfftfreq(2*len(x),1/SR); s=2j*np.pi*f; H=np.zeros(len(f),complex)
    for k in keys:
        for h in range(1,6):
            fc=hz(k+r.normal(0,.03))*h
            if fc<6000: a=6.91/(t60*(400/max(fc,400))**.5); H+=(2*a*s)/(s*s+2*a*s+(2*np.pi*fc)**2)/h*r.choice((-1,1))
    y=np.fft.irfft(X*H,2*len(x))[:len(x)]; return x+y*10**(level/20)*np.sqrt((x[:SR]**2).mean()/((y[:SR]**2).mean()+1e-15))
def level(ys): return ys
class Inst:
    def __init__(s,id): s.id=id; s.d=ROOT+id+'/'; os.makedirs(s.d,exist_ok=True); s.S=[]
    def add(s,y,key,art,vel,rr,src='',loop=None,fmt='flac',peak=.8,**k):
        f=f'{s.id}_{key:.1f}'.replace('.','p')+f'_{art}_v{vel}_r{rr}.flac'; y=y*peak/abs(y).max()
        if loop is None: e=np.where(abs(y)>10**(-66/20))[0][-1]+1; y=y[:e]; z=min(len(y)//5,2500); y[-z:]*=np.linspace(1,0,z)
        sf.write(s.d+f,y,SR,subtype='PCM_16'); s.S.append(dict(file=f,key=round(float(key),3),art=art,vel=vel,rr=rr,loop=loop,gainDb=0,src=src,**k))
def tuned(y,key,a=.06,b=.6):
    """measured pitch of the finished note"""
    p,c=pitch(y[int(a*SR):int(b*SR)]); p2,B,n=refine(y[int(a*SR):int(b*SR)],p); m=float(midi(p2)); return m
