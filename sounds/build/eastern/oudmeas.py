"""Measures the two field recordings: body response per frequency, pluck shape per partial number, ring, stiffness, pick noise. Only numbers leave here."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from strings import *
R=json.load(open('out/oud_sel.json')); D='dl/bahrain/'; rows=[];Bs=[];noise=[];TT=[]
ed=np.geomspace(90,14000,18); 
for n,o in enumerate(R):
    if o['bsn']<22 or o['np']<6: continue
    L=min(o['len'],1.5); x=hp(load(D+o['f'],o['on']-.35,o['on']+L-.02),45); on=int(.35*SR); A=apart(x,on,o['p'])
    if len(A['h'])<6: continue
    e=10*np.log10((10**(A['lev']/10)).sum()); 
    for h,f,l,t in zip(A['h'],A['fc'],A['lev'],A['t60']): rows.append((n,h,f,l-e,t,o['m'],L))
    for h,f,l in A['cens']: rows.append((n,h,f,l-e,-9,o['m'],L))
    Bs.append((o['m'],A['B']))
    q=A['resid'][30:30+int(.012*SR)]; q=q*np.hanning(2*len(q))[len(q):]; z=A['noise'][:len(q)]*np.hanning(2*len(q))[len(q):]; S=abs(np.fft.rfft(q,4096))**2-abs(np.fft.rfft(z,4096))**2; f=np.fft.rfftfreq(4096,1/SR)
    noise.append([10*np.log10(max(S[(f>=a)&(f<b)].sum(),1e-9)*2/4096)-e for a,b in zip(ed[:-1],ed[1:])])
P=np.array(rows); C=P[:,4]<0; fc=np.geomspace(75,8000,26); hk=np.array([1,2,3,4,5,6,8,10,13,17,23,32,45,70])
# level = body(f)+pluck(h): alternating medians
def hat(v,k): i=np.clip(np.searchsorted(k,v)-1,0,len(k)-2); w=np.clip((v-k[i])/(k[i+1]-k[i]),0,1); X=np.zeros((len(v),len(k))); X[np.arange(len(v)),i]=1-w; X[np.arange(len(v)),i+1]=w; return X
X=np.hstack([hat(np.log(P[:,2]),np.log(fc)),hat(np.log(P[:,1]),np.log(hk))]); y=P[:,3]; reg=[]; 
nb,nhk=len(fc),len(hk)
for k,n0,w in ((nb,0,1.5),(nhk,nb,5.)):
    for i in range(k-2): r=np.zeros(nb+nhk); r[n0+i:n0+i+3]=(w,-2*w,w); reg.append(r)
r=np.zeros(nb+nhk); r[nb:]=.3; reg.append(r); reg=np.array(reg); W=np.ones(len(y))
for _ in range(40):
    s=np.linalg.lstsq(np.vstack([X*W[:,None],reg]),np.concatenate([y*W,np.zeros(len(reg))]),rcond=None)[0]; e=y-X@s; W=1/np.sqrt(1+(e/4)**2); W[C&(e>0)]=0
print('notes',len(Bs),'partials',len(P),'residual of the fit, dB:',np.median(abs(e[~C])).round(1),'spread before',np.std(y[~C]).round(1),'below noise',int(C.sum()))
# censored ring: only notes long enough
T=[]
for a,b in zip(fc[:-1],fc[1:]):
    m=(P[:,2]>=a*.8)&(P[:,2]<b*1.25)&(P[:,6]>.45)&(P[:,4]<6)&(P[:,4]>0); T.append(np.median(P[m,4]) if m.sum()>4 else np.nan)
T=np.array(T); Bs=np.array(Bs); M=dict(fc=fc.tolist(),body=s[:nb].tolist(),hk=hk.tolist(),pluck=s[nb:].tolist(),tf=np.sqrt(fc[:-1]*fc[1:]).tolist(),t60=np.where(np.isnan(T),-1,T).tolist(),B=[float(np.median(Bs[abs(Bs[:,0]-k)<4,1])) for k in range(41,77,5)],ned=ed.tolist(),noise=np.median(noise,0).tolist(),spread=float(np.median(abs(e[~C]))))
json.dump(M,open('out/oud_meas.json','w'))
print('body',*[f'{f:.0f}:{v:.0f}' for f,v in zip(fc,s[:nb])]); print('pluck',*[f'{f}:{v:.0f}' for f,v in zip(hk,s[nb:])]); print('ring',*[f'{f:.0f}:{v:.2f}' for f,v in zip(M['tf'],M['t60'])]); print('B',np.array(M['B'])*1e6); print('noise',*[f'{f:.0f}:{v:.0f}' for f,v in zip(ed,M['noise'])])
