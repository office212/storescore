"""Takes a real plucked-string recording apart into partial tracks and pick noise, and puts strings together again with another
instrument's measured level and ring per partial. What stays from the recording: each partial's own wobble, beating and phase, and the noise of the pick."""
import sys,json,glob; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from course import *
from scipy.ndimage import gaussian_filter1d
import ctypes,os
_so=os.path.join(os.path.dirname(os.path.abspath(__file__)),'osc.so')
if not os.path.exists(_so): import subprocess; subprocess.check_call(['gcc','-O3','-shared','-fPIC','-o',_so,_so[:-3]+'.c','-lm'])
_osc=ctypes.CDLL(_so).osc; _osc.restype=None; _osc.argtypes=[ctypes.c_void_p,ctypes.c_int]+[ctypes.c_double]*5+[ctypes.c_void_p]*2+[ctypes.c_int]
def apart(x,on,f0,dur=2.8,nh=70,fmax=8500,end=None):
    """-> dict(p,B,h,fc,lev(dB),t60,mod[h x frames],resid). mod is the partial divided by its own straight decay, sampled every 64 samples"""
    end=end or len(x); st0=x[on+int(.03*SR):min(end,on+int(.45*SR))]; p,B,n=refine(st0,f0); N=int(dur*SR)//64; pre=min(on,int(.25*SR)); s=x[on-pre:end]; on=pre
    H=[];L=[];T=[];M=[];FC=[];CE=[]; har=np.zeros(len(s)); tt=(np.arange(len(s))-on)/SR
    for h in range(1,nh+1):
        fc=h*p*np.sqrt(1+B*h*h)
        if fc>fmax: break
        bw=min(.16*p,28.); c=band(s,fc,bw); z=(abs(band(s,fc+.45*p,bw)[on+2000:])**2).mean()**.5+1e-9; a=abs(c); i0=on+int(max(.02,.45/bw)*SR)
        if a[i0]<2.5*z: CE.append((h,fc,20*np.log10(2.5*z))); continue
        q=np.where(a[i0:]<3*z)[0]; Tx=(q[0] if len(q) else len(a)-i0-int(.02*SR)); 
        if Tx<int(.05*SR): continue
        # straight decay in dB, frequency drift allowed
        t=np.arange(Tx)/SR; g=20*np.log10(a[i0:i0+Tx]+1e-9); w=1/(1+3*t); k,b=np.polyfit(t,g,1,w=w) if Tx>int(.12*SR) else (-60/.35,g[0]); k=min(k,-6); b=float(np.average(g-k*t,weights=np.exp(-t/.1)))
        seg=c[i0:i0+Tx]*10**(-(b+k*t)/20); ph=np.unwrap(np.angle(seg)); m=np.clip(abs(seg),.05,3)
        fr=np.polyfit(t[:int(.15*SR)],ph[:int(.15*SR)],1)[0] if Tx>int(.15*SR) else 0.
        lin=np.zeros(N); lph=np.zeros(N); tg=np.arange(N)*64/SR-(i0-on)/SR; lin=np.interp(tg,t,m); lph=np.interp(tg,t,ph); e=tg>t[-1]; frend=np.polyfit(t[-min(Tx,8000):],ph[-min(Tx,8000):],1)[0] if Tx>2000 else 0; frend=np.clip(frend,-12,12); lph[e]=ph[-1]+frend*(tg[e]-t[-1]); f=tg<0; lph[f]=ph[0]+fr*tg[f]
        lev=b-k*(i0-on)/SR; H.append(h);L.append(lev);T.append(-60/k);M.append(lin*np.exp(1j*lph));FC.append(fc)
        env=np.interp(tt,np.arange(N)*64/SR,lin)*10**((lev+k*np.maximum(tt,0))/20)*(tt>=0)*np.clip(tt/.0006,0,1); har+=env*np.cos(2*np.pi*fc*(np.arange(len(s)))/SR+np.interp(tt,np.arange(N)*64/SR,lph))
    r=(s-har)[on-60:on+int(.09*SR)]
    return dict(p=p,B=B,h=np.array(H),fc=np.array(FC),lev=np.array(L),t60=np.array(T),mod=np.array(M),resid=r,cens=CE,noise=s[max(0,on-int(.1*SR)):on-int(.01*SR)],on=on)
def scrape(A):
    """the pick's own noise, gone within some 40 ms; what is left over later is only misfit of the partials"""
    q=A['resid']; t=(np.arange(len(q))-60)/SR; return q*np.clip(np.arange(len(q))/40,0,1)*np.exp(-np.maximum(t-.004,0)/.014)*np.clip((.085-t)/.02,0,1)
def cached(tag,f):
    import pickle; p='out/cache_%s.pkl'%tag   # own intermediate results only
    if os.path.exists(p): return pickle.load(open(p,'rb'))
    v=f(); pickle.dump(v,open(p,'wb')); return v
def together(A,key,lev,t60,B,dur,seed,dyn=0,wob=1.,comb=None):
    """one string at `key` (fractional MIDI) carrying A's partial tracks. lev(f,h) in dB, t60(f) in s."""
    r=np.random.default_rng(seed); p=hz(key); N=int(dur*SR); t=np.arange(N)/SR; out=np.zeros(N); g=np.arange(A['mod'].shape[1])*64/SR; hs=list(A['h'])
    for h in range(1,90):
        fc=h*p*np.sqrt(1+B*h*h)
        if fc>8500: break
        i=hs.index(h) if h in hs else int(r.integers(max(0,len(hs)-12),len(hs)))   # partial lost in the source's noise: borrow a neighbour's wobble
        # keep the quick wobble of the real partial, drop its slow drift: the donor's own tuning wander must not travel along
        m=A['mod'][i]; am=1+(np.clip(abs(m),.2,2.2)-1)*wob; u=np.unwrap(np.angle(m)); j=np.arange(len(u)); q=gaussian_filter1d(u,.05*SR/64,mode='nearest'); ph=u[0]+np.clip(u-q,-.6,.6)
        a=10**(lev(fc,h)/20); T=t60(fc)*np.exp(r.normal(0,.12)); n=min(N,int(T*1.5*SR))
        # quick first part, slower second part: the two directions a string swings in
        am=np.ascontiguousarray(am,float); ph=np.ascontiguousarray(ph,float)
        _osc(out.ctypes.data,n,a,2*np.pi*fc/SR,6.91/(T*.72)/SR,6.91/(T*1.35)/SR,(.0004+.0006*min(1,400/fc))*SR,am.ctypes.data,ph.ctypes.data,len(am))
    return out
