import sys,json; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from lib import *
def hnr(x,p,fmax=3500):
    n=len(x); S=abs(np.fft.rfft(x*np.hanning(n)))**2; F=np.fft.rfftfreq(n,1/SR); m=(F>70)&(F<fmax); d=abs((F/p+.5)%1-.5)*p; h=d<max(2.2*SR/n,8)
    return 10*np.log10(S[m&h].sum()/(S[m&~h].sum()+1e-12))
out=[]
for f in sys.argv[2:]:
    D=sf.info(f).duration
    for a in np.arange(0,D,30):
        x=hp(load(f,a,min(a+31,D)),60); t,s=onsets(x,thr=3.5,gap=.05)
        for i,q in enumerate(t):
            if q>30 : break
            e=t[i+1] if i+1<len(t) else len(x)/SR
            if e-q<.28: continue
            i0=int((q+.02)*SR); i1=int(min(e-.02,q+.5)*SR)
            if i1-i0<9000 or len(x[int((q-.055)*SR):int((q-.015)*SR)])<900: continue
            p,c=pitch(x[i0:i1]); h=hnr(x[i0:i1],p); pre=x[int((q-.055)*SR):int((q-.015)*SR)]; seg=x[int((q)*SR):int((q+.1)*SR)]
            # leftover of the previous note: harmonicity of the last 90 ms before onset against the note itself
            out.append(dict(f=f.split('/')[-1],t=round(a+q,3),len=round(e-q,2),hz=round(p,1),midi=round(float(midi(p)),2),hnr=round(h,1),lvl=round(20*np.log10(seg.std()+1e-9),1),snr=round(20*np.log10(seg.std()/(pre.std()+1e-9)),1),flux=round(float(s[i]),1)))
json.dump(out,open(sys.argv[1],'w'))
good=[o for o in out if o['hnr']>9 and o['snr']>6]
print(len(out),len(good))
for o in sorted(good,key=lambda o:o['midi']): print(*o.values())
