"""Typical partial levels and decays of a plucked instrument from a list of notes (median over notes)."""
import sys,json; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from pluck import *
def stat(x,on,en,f0):
    p,B,n=refine(x[on+int(.02*SR):min(en,on+int(.35*SR))],f0); L=[];T=[]
    for h in range(1,25):
        fc=h*p*np.sqrt(1+B*h*h)
        if fc>11000: break
        a=abs(band(x,fc,.16*p)); z=(abs(band(x,fc+.45*p,.16*p)[on:en])**2).mean()**.5; k=a[on:on+int(.1*SR)].max(); L.append(20*np.log10(k+1e-9) if k>1.6*z else np.nan)
        g=20*np.log10(a[on+int(.03*SR):en-int(.01*SR)]+1e-9); q=np.where(g<20*np.log10(z*1.8+1e-9))[0]; e=q[0] if len(q) else len(g)
        T.append(-60/np.polyfit(np.arange(e)/SR,g[:e],1)[0] if e>int(.08*SR) else np.nan)
    c=hp(x[max(0,on-90):on+int(.012*SR)],4000); d=x[on:on+int(.1*SR)]
    return p,B,np.array(L)-np.nanmax(L[:4]),np.array(T),20*np.log10(c.std()/d.std())
def show(name,R):
    for lo,hi in ((55,62),(62,68),(68,74),(74,84)):
        g=[r for r in R if lo<=midi(r[0])<hi]
        if len(g)<2: continue
        A=np.full((len(g),16),np.nan); D=A.copy()
        for i,r in enumerate(g): n=min(16,len(r[2])); A[i,:n]=r[2][:n]; D[i,:n]=np.where((r[3][:n]>0)&(r[3][:n]<12),r[3][:n],np.nan)
        import warnings; warnings.simplefilter('ignore')
        print(name,f'{lo}-{hi} n{len(g)} B{np.median([r[1] for r in g])*1e6:.0f}e-6 click{np.median([r[4] for r in g]):.0f} | lvl',*np.nan_to_num(np.nanmedian(A,0),nan=-99).round().astype(int),'| T60',*np.nan_to_num(np.nanmedian(D,0)).round(1))
if __name__=='__main__':
    q=json.load(open('out/q_mine.json')); R=[]
    for o in q:
        if o['midi']<55 or o['snr']<5 or o['hnr']<-2: continue
        x=hp(load('dl/noorits/n.wav',o['t']-.2,o['t']+o['len']+.05),60); on=int(.2*SR); R.append(stat(x,on,on+int((o['len']-.02)*SR),o['hz']))
    show('qanun(ref)',R)
    import glob
    for nm,pat in (('psaltery',__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Chordophones/Zithers/Psaltery*/**/*luck*.wav'),('dantranh',__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Chordophones/Zithers/Dan Tranh/**/*.wav'),('folkharp',__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Chordophones/Composite Chordophones/Folk Harp/**/*.wav'),('strum',__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Chordophones/Composite Chordophones/Strumstick/**/*.wav')):
        R=[]
        for f in sorted(glob.glob(pat,recursive=True)):
            if any(k in f.lower() for k in ('trem','vib','mute','bow')): continue
            x=np.concatenate([np.zeros(9000),load(f,0,1.6)]); e=np.convolve(x**2,np.ones(200)/200,'same'); on=int(np.argmax(e>e.max()*.02)); p,c=pitch(x[on+1500:on+20000])
            try: R.append(stat(x,on,min(len(x)-100,on+int(1.2*SR)),p))
            except Exception as er: pass
        show(nm,R)
