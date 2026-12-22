import sys,glob,re; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from course import *
from scipy.signal import sosfilt,stft,istft
TS='dl/tinysol/'; VS=__import__('os').environ.get('CC0LIBS','cc0')+'/vsco-2-ce/'; PC={n:i for i,n in enumerate('C C# D D# E F F# G G# A A# B'.split())}
def midi_name(n): m=re.match(r'([A-G]#?)(-?\d)',n); return PC[m[1]]+12*(int(m[2])+1)
def steady(y,ch=0):
    x=y if y.ndim==1 else y.mean(1); a=x[int(.5*SR):int(2.5*SR)] if len(x)>2.6*SR else x[len(x)//5:len(x)*4//5]; n=len(a)//int(.4*SR); P=[]
    for i in range(max(1,n)):
        q=a[i*int(.4*SR):(i+1)*int(.4*SR)]
        if len(q)>7000: P.append(midi(pitch(q)[0]))
    return float(np.median(P))
def trimsus(y,maxlen=7.5,pre=.005):
    x=abs(y) if y.ndim==1 else abs(y).max(1); e=np.convolve(x,np.ones(300)/300,'same'); q=np.where(e>e.max()*.012)[0]; a=max(0,q[0]-int(pre*SR)); b=min(len(y),q[-1]+int(.05*SR)); y=y[a:b].copy()
    k=min(100,len(y)); w=np.ones(len(y)); w[:k]=np.linspace(0,1,k); L=int(maxlen*SR)
    if len(y)>L: y=y[:L]; w=w[:L]; f=int(.25*SR)
    else: f=int(.04*SR)
    w[-f:]*=np.cos(np.linspace(0,np.pi/2,f))**2; return y*(w if y.ndim==1 else w[:,None])
def peq(x,L):
    X=np.fft.rfft(x,2*len(x),axis=0); f=np.fft.rfftfreq(2*len(x),1/SR); s=1j*f; H=np.ones(len(f),complex)
    for fc,q,g in L: A=10**(g/40); H*=(s*s+s*fc*A/q+fc*fc)/(s*s+s*fc/(A*q)+fc*fc)
    return np.fft.irfft(X*(H if x.ndim==1 else H[:,None]),2*len(x),axis=0)[:len(x)]
def tiny(sub,test=lambda f:True):
    out=[]
    for f in sorted(glob.glob(TS+sub+'/ordinario/*.wav')):
        p=f.split('/')[-1][:-4].split('-'); out.append(dict(f=f,m=midi_name(p[2]),dyn=p[3],alt=p[4],tag=p[5]))
    return [o for o in out if test(o)]
def level_pitch(y,key):
    """takes out the slow drift of a held note (slower than about a second); vibrato stays"""
    from scipy.interpolate import make_interp_spline
    x=y if y.ndim==1 else y.mean(1); T=np.arange(.12,len(x)/SR-.3,.12)
    if len(T)<8: return y
    c=np.array([1200*np.log2(pitch(x[int(a*SR):int((a+.25)*SR)])[0]/hz(key)) for a in T]); c=(c+600)%1200-600; ok=abs(c-np.median(c))<60; c=np.where(ok,c,np.median(c)); k=9; p=np.pad(c,k//2,mode='edge'); d=np.array([np.median(p[i:i+k]) for i in range(len(c))]); d=np.convolve(np.pad(d,2,mode='edge'),np.ones(5)/5,'valid')
    r=2**(-np.interp(np.arange(len(x))/SR,T+.125,d)/1200); w=np.cumsum(r)-r[0]; w=w[w<len(x)-1]; return make_interp_spline(np.arange(len(x)),y,k=3)(w)
class Sus(Inst):
    def addw(s,y,art,vel,rr,name,src,nominal=None,**k):
        m=steady(y); 
        if nominal is not None:
            d=m-nominal; o=round(d/12)*12
            if abs(d-o)<.7: m-=o     # right note, octave misread
            elif abs(d)>.7: print('pitch unclear',name,art,round(m,2),nominal); m=nominal
        if art in ('sustain','vibrato') and len(y)>1.2*SR: m=round(m) if nominal is None else nominal; y=level_pitch(y,m)
        y=y*.8/abs(y).max(); f=f'{s.id}_{name}_{art}_v{vel}_r{rr}.flac'; sf.write(s.d+f,y,SR,subtype='PCM_16'); s.S.append(dict(file=f,key=round(m,3),art=art,vel=vel,rr=rr,loop=None,gainDb=0,src=src,**k))
def solo(inst,sub,keys,fx,maxrr=2,prefer=None,dyn=('pp','mf','ff')):
    A=tiny(sub)
    for key in keys:
        for v,d in enumerate(dyn):
            g=[o for o in A if o['m']==key and o['dyn']==d]; g.sort(key=lambda o:(prefer(o) if prefer else 0,o['tag']!='N',o['alt']))
            for rr,o in enumerate(g[:maxrr]): inst.addw(trimsus(fx(load(o['f']),key)),'sustain',v,rr,f'{key}',o['f'].split('tinysol/')[1],key)
