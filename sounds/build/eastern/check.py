"""Every partial of every plucked take against its key; steady pitch of every held note.  check.py id..."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from lib import *; import json; from scipy.fft import rfft
ROOT=__import__('os').environ.get('RAW','raw')+'/'
def parts(y,key,a,b,nh=8,floor=-32):
    """[(h, cents, dB)] of the partials that carry the note in this window"""
    f0=float(hz(key)); s=y[int(a*SR):int(b*SR)]
    if len(s)<.14*SR or abs(s).max()<10**(-55/20)*abs(y).max(): return []
    n=1<<17; X=abs(rfft(s.astype(np.float32)*np.hanning(len(s)).astype(np.float32),n)); o=[]
    for h in range(1,nh+1):
        w=.7 if h<6 else .4; lo,hi=int(f0*h*2**(-w/12)*n/SR),int(f0*h*2**(w/12)*n/SR)+1
        if hi>=len(X): break
        k=lo+int(X[lo:hi].argmax()); 
        if lo<k<hi-1: p=np.log(X[k-1:k+2]+1e-12); k=k+.5*(p[0]-p[2])/(p[0]-2*p[1]+p[2]-1e-12)
        o.append((h,1200*np.log2(k*SR/n/f0/h),X[int(round(k))]))
    m=max(q[2] for q in o); return [(h,c,20*np.log10(v/m+1e-9)) for h,c,v in o if v>m*10**(floor/20)]
def worst(y,key,B=0.,lim=8):
    W=((.1,.6),(.5,1.5),(1.,2.)) if len(y)>.8*SR else ((.02,min(.3,len(y)/SR-.01)),); w=0
    for a,b in W:
        for h,c,d in parts(y,key,a,b): 
            c-=865.6*B*h*h  # stiffness, natural
            if abs(c)>abs(w): w=c
    return w
def held(y,key):
    x=y if y.ndim==1 else y.mean(1); o=[]
    for a in np.arange(.15,len(x)/SR-.45,.4): o.append(1200*np.log2(pitch(x[int(a*SR):int((a+.4)*SR)])[0]/hz(key)))
    o=np.array(o); return (o+600)%1200-600
if __name__=='__main__':
    for id in sys.argv[1:]:
        m=json.load(open(ROOT+id+'/manifest.json')); R={}
        for s in m['samples']:
            if s['key'] is None: continue
            y,_=sf.read(ROOT+id+'/'+s['file'])
            if s['art'] in ('pluck','mute') : e=worst(y if y.ndim==1 else y.mean(1),s['key'],s.get('stiff',0))
            elif s['art'] in ('sustain','vibrato'): q=held(y,s['key']); e=float(np.median(q)) if len(q) else 0
            else: continue
            if s['art'] in ('pluck','mute') and e==0: print('NOT MEASURED',s['file'])
            R.setdefault(s['art'],[]).append((abs(e),e,s['file']))
        for a,r in R.items(): v=np.array([q[0] for q in r]); print(f'{id} {a}: takes {len(v)} median {np.median(v):.1f} 95% {np.percentile(v,95):.1f} worst {v.max():.1f} cents; over 5: {(v>5).sum()}, over 8: {(v>8).sum()}',[f'{q[2][len(id)+1:-5]} {q[1]:.0f}' for q in sorted(r,reverse=True)[:4]])
