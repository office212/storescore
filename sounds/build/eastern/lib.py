"""Shared tools: loading, onset detection, pitch by harmonic comb, partial tracking, decay."""
import numpy as np, soundfile as sf
from scipy.signal import butter,sosfiltfilt,resample_poly
from fractions import Fraction
SR=44100
def load(f,a=0,b=None):
    i=sf.info(f); x,r=sf.read(f,start=int(a*i.samplerate),stop=None if b is None else int(b*i.samplerate))
    if x.ndim>1: x=x.mean(1)
    if r!=SR:
        q=Fraction(SR,r); x=resample_poly(x,q.numerator,q.denominator)
    return x
def onsets(x,lo=300,hi=9000,thr=6.,gap=.06,hop=128,n=1024):
    """Log spectral flux on band energies; returns times (s) and strength."""
    w=np.hanning(n); m=(len(x)-n)//hop
    F=np.fft.rfftfreq(n,1/SR); ed=np.geomspace(lo,hi,25); E=np.zeros((m,24))
    ix=[np.where((F>=ed[k])&(F<max(ed[k+1],ed[k]+44)))[0] for k in range(24)]
    for i in range(m):
        S=abs(np.fft.rfft(x[i*hop:i*hop+n]*w))**2
        for k in range(24): E[i,k]=S[ix[k]].mean() if len(ix[k]) else 0
    L=10*np.log10(E+1e-9*E.max()); d=np.maximum(L[3:]-L[:-3],0).mean(1); d=np.concatenate([[0]*3,d])
    from scipy.ndimage import median_filter
    b=median_filter(d,61); s=d-b; pk=[]
    for i in range(1,len(s)-1):
        if s[i]>thr and s[i]==s[max(0,i-int(gap*SR/hop)):i+int(gap*SR/hop)+1].max(): pk.append(i)
    return np.array(pk)*hop/SR+n/2/SR, s[pk] if len(pk) else np.array([])
def pitch(x,fmin=60,fmax=1100,nh=10):
    """Harmonic comb over a long zero-padded spectrum, then refined by weighted partials. Returns Hz, clarity 0..1."""
    n=len(x); w=np.hanning(n); N=2**int(np.ceil(np.log2(n*4))); S=abs(np.fft.rfft(x*w,N)); f=SR/N
    A=np.sqrt(S/ (S.max()+1e-12)); c=np.geomspace(fmin,fmax,int(np.log2(fmax/fmin)*480)); sc=np.zeros(len(c))
    for h in range(1,nh+1):
        k=np.minimum((c*h/f+.5).astype(int),len(A)-1); k2=np.minimum((c*(h-.5)/f+.5).astype(int),len(A)-1)
        sc+= .87**h*(A[k]-.8*A[k2])
    p=c[sc.argmax()]; num=den=0
    for h in range(1,7):
        k=int(round(p*h/f)); r=max(2,int(k*.012)); 
        if k+r+1>=len(S): break
        j=k-r+S[k-r:k+r+1].argmax()
        if 0<j<len(S)-1:
            a,b,cc=np.log(S[j-1:j+2]+1e-12); d=.5*(a-cc)/(a-2*b+cc+1e-12); num+=S[j]*(j+np.clip(d,-1,1))*f/h; den+=S[j]
    tot=(S**2).sum(); har=0
    p=num/den if den else p
    for h in range(1,40):
        k=int(p*h/f); r=max(3,int(3.0*SR/n/f/2*1.5))
        if k+r>=len(S): break
        har+=(S[max(0,k-r):k+r+1]**2).sum()
    return p,min(1,har/(tot+1e-12))
midi=lambda f:69+12*np.log2(f/440)
hz=lambda m:440*2**((m-69)/12)
def hp(x,f,o=4): return sosfiltfilt(butter(o,f/(SR/2),'high',output='sos'),x)
def lp(x,f,o=4): return sosfiltfilt(butter(o,f/(SR/2),'low',output='sos'),x)
def partials(x,f0,nh=30,hop=256,n=4096):
    """Amplitude tracks (dB) of each partial at multiples of f0 with inharmonic search; frames x nh."""
    w=np.hanning(n); m=max(1,(len(x)-n)//hop); T=np.zeros((m,nh)); f=SR/n
    for i in range(m):
        S=abs(np.fft.rfft(x[i*hop:i*hop+n]*w))/ (w.sum()/2)
        for h in range(nh):
            k=(h+1)*f0/f; 
            if k+3>=len(S): T[i,h]=1e-9; continue
            a=int(k)-1; T[i,h]=S[a:a+4].max()
    return 20*np.log10(T+1e-9)
def t60s(T,hop=256):
    out=[]
    for h in range(T.shape[1]):
        y=T[:,h]; i=y.argmax(); e=np.where(y[i:]<y[i]-25)[0]; e=i+(e[0] if len(e) else len(y)-i)
        if e-i<4: out.append(np.nan); continue
        p=np.polyfit(np.arange(i,e)*hop/SR,y[i:e],1); out.append(-60/p[0] if p[0]<0 else np.nan)
    return np.array(out)
