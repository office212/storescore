"""Turns one plucked note inside a real recording into a clean sampler note.
Every partial is taken from the recording itself (narrow complex band around it, so real beating and wobble stay); once a
partial sinks into the background its ring is carried on at the decay measured for that instrument. The plectrum noise is the
recording minus its partials, first 60 ms."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from lib import *
from scipy.signal import fftconvolve
from scipy.ndimage import gaussian_filter1d
def refine(x,f0,nh=14):
    """f0 and inharmonicity B from partial peaks; x = steady part."""
    n=len(x); N=2**18; S=abs(np.fft.rfft(x*np.hanning(n),N)); f=SR/N; pts=[]
    B=0.; p=f0
    for it in range(3):
        pts=[]
        for h in range(1,nh+1):
            c=h*p*np.sqrt(1+B*h*h); w=max(6,c*.008 if it else c*.014)
            a,b=int((c-w)/f),int((c+w)/f)+1
            if b>=len(S)-2 or c>7000: break
            k=a+S[a:b].argmax(); fl=np.median(S[int(max(0,c-.45*p)/f):int((c+.45*p)/f)])
            if S[k]>4*fl and a<k<b-1: pts.append((h,k*f,min(20*np.log10(S[k]/fl),40)))
        if len(pts)<3: return p,0.,len(pts)
        h,fr,w=np.array(pts).T; y=(fr/h)**2; A=np.vstack([np.ones_like(h),h*h]).T; W=np.sqrt(w)/ (y.mean())
        s,*_=np.linalg.lstsq(A*W[:,None],y*W,rcond=None); 
        if s[0]<=0: return p,0.,len(pts)
        p=np.sqrt(s[0]); B=float(np.clip(s[1]/s[0],0,3e-4))
        if B==0: p=float(np.average(fr/h,weights=w*h))
    return p,B,len(pts)
_c={}
def band(x,fc,bw):
    """Complex baseband of x around fc with a Gaussian response of about +-bw Hz (one FFT per recording, cached)."""
    from scipy.fft import fft,ifft,next_fast_len
    k=(id(x),len(x),float(x[len(x)//2]),float(x[len(x)//3]))
    if _c.get('k')!=k: N=next_fast_len(len(x)+4096); _c.update(k=k,X=fft(x,N),N=N)
    N=_c['N']; X=_c['X']; f=SR/N; c=int(round(fc/f)); r=int(4*bw/f)+1; j=np.arange(c-r,c+r+1)
    G=np.zeros(N,complex); j=j[(j>0)&(j<N//2)]; G[(j-c)%N]=X[j]*np.exp(-.5*((j*f-fc)/bw)**2)
    return 2*ifft(G)[:len(x)]*np.exp(-2j*np.pi*(fc-c*f)*np.arange(len(x))/SR)
def extract(x,on,end,f0,dur=3.0,t60=lambda f:1.,seed=0,fmax=7000,detc=2.,t60low=None,resid=1.,info=None):
    """x: context audio, on/end sample indices of the note, returns clean note starting 3 ms before the attack."""
    rng=np.random.default_rng(seed); pad=int(.25*SR); a=max(0,on-pad); seg=np.concatenate([np.zeros(pad-(on-a)),x[a:end+int(.06*SR)]]); on=pad; e=on+(end-a-(pad if False else 0))-0
    e=len(seg)-int(.06*SR)
    p,B,np_=refine(seg[on+int(.03*SR):min(e-int(.02*SR),on+int(.45*SR))],f0)
    N=int(dur*SR); st=on-int(.003*SR); L=e-int(.03*SR)-st; out=np.zeros(N); har=np.zeros(len(seg)); kept=0; amps=[]
    tt=np.arange(N)/SR
    for h in range(1,80):
        fc=h*p*np.sqrt(1+B*h*h)
        if fc>fmax: break
        bw=min(.16*p,28.)
        y=band(seg,fc,bw); A=abs(y); 
        pre=np.sqrt((A[int(.05*SR):on-int(.03*SR)]**2).mean()) if on>int(.1*SR) else 1e-6
        # background right beside the partial
        z=(abs(band(seg,fc+.42*p,bw)[on+int(.05*SR):e])**2).mean()**.5
        fl=max(z,min(pre,A[on:on+int(.12*SR)].max()*.2),1e-7); pk=A[on:on+int(.12*SR)].max()
        if pk<(2.2 if fc<2500 else 3.2)*fl: continue
        kept+=1; har+=(y*np.exp(2j*np.pi*fc*np.arange(len(seg))/SR)).real
        c=y[st:st+L]; m=abs(c); q0=int(.06*SR)
        lo=np.where(m[q0:]<2.2*fl)[0]; Tx=q0+(lo[0] if len(lo) else L-q0-1); Tx=max(int(.07*SR),min(Tx,L-1))
        o=np.zeros(N,complex); o[:min(Tx,N)]=c[:min(Tx,N)]
        # carry on: two strings of the course, slightly apart, continuous with the recording at Tx
        T=t60(fc)*float(np.exp(rng.normal(0,.08))); k=6.9078/T
        w0=int(.03*SR); u=c[max(0,Tx-w0):Tx]; fr=np.angle((u[1:]*u[:-1].conj()).sum()+1e-20) if len(u)>200 else 0.; fr=np.clip(fr,-2*np.pi*3/SR,2*np.pi*3/SR)
        t=(np.arange(N)-Tx)/SR; t=t[Tx:]
        d=2*np.pi*fc*(2**(detc*(1+rng.normal(0,.15))/1200)-1); r=.3+.25*rng.random(); ph=rng.uniform(-.5,.5)
        g=(np.exp(1j*0*t)+r*np.exp(1j*(d*t+ph)))/(1+r*np.exp(1j*ph))
        amp=np.sqrt((m[max(0,Tx-w0):Tx]**2).mean()); y0=amp*np.exp(1j*np.angle(c[Tx-1]))
        o[Tx:]=y0*np.exp(1j*fr*SR*t)*np.exp(-k*t)*g[:len(t)]
        X=min(int(.02*SR),Tx-1)  # short crossfade over the seam
        if X>8:
            b=y0*np.exp(1j*fr*(np.arange(-X,0))); w=np.linspace(0,1,X); o[Tx-X:Tx]=o[Tx-X:Tx]*(1-w)+b*w
        o[:int(.012*SR)]*=np.clip((np.arange(int(.012*SR))-int(.0015*SR))/(.003*SR),0,1) # no band-filter pre-echo ahead of the pluck
        out+=(o*np.exp(2j*np.pi*fc*(np.arange(N)+st)/SR)).real; amps.append((h,fc,20*np.log10(pk),20*np.log10(pk/fl),Tx/SR))
    r=hp(seg-har,140)[st:st+int(.075*SR)].copy(); w=np.ones(len(r)); w[:44]=np.linspace(0,1,44); k=int(.03*SR); w[k:]=np.cos(np.linspace(0,np.pi/2,len(r)-k))**2
    out[:len(r)]+=resid*r*w
    f=int(.12*SR); out[-f:]*=np.linspace(1,0,f)**2
    if info is not None: info.update(f0=p,B=B,kept=kept,amps=amps)
    return out
