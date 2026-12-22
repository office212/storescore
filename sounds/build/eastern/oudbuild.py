"""oud: real single notes from two field recordings, see SOURCES. Picks, cleans and layers them."""
import sys,json,os; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from pluck import *
import soundfile as sf
OUT=__import__('os').environ.get('RAW','raw')+'/oud/'; os.makedirs(OUT,exist_ok=True)
for f in os.listdir(OUT): os.remove(OUT+f)
F=np.log([80,200,500,1000,1700,2500,4000,7000]); T=[1.7,1.7,1.8,1.8,1.35,1.0,.65,.38]
t60=lambda f: float(np.interp(np.log(f),F,T))
D='dl/bahrain/'; R=json.load(open('out/oud_sel.json')); M=json.load(open('out/oud_mine.json'))
for o in M:   # the few high notes, taken even though the park is audible behind them; their partials stand clear
    if o['f'].startswith('aporee_59781') and any(abs(o['t']-t)<.02 for t in (57.33,50.57,33.3,58.83)): R.append(dict(o,p=o['hz'],m=o['midi'],B=20,on=o['t'],bsn=20,slope=-20,rise=15))
def cen(x):
    S=abs(np.fft.rfft(x[:int(.25*SR)]*np.hanning(int(.5*SR))[int(.25*SR):]))**2; f=np.fft.rfftfreq(int(.25*SR),1/SR); m=(f>70)&(f<7000); return float((S[m]*f[m]).sum()/S[m].sum())
G={}
for o in R:
    if o['bsn']<21: continue
    G.setdefault(round(o['m']/1.0*2)/2,[]).append(o)
# merge neighbours into centres 
cs=[41.2,43.6,45.0,46.6,48.8,50.5,51.8,53.4,55.1,56.6,58.7,60.5,61.4,63.6,65.7,67.25,68.6,74.3]
sam=[]; rep=[]
for c in cs:
    g=[o for o in R if abs(o['m']-c)<.45]
    g=[o for o in g if o.get('np',9)>=5]
    lv={f:np.median([o['lvl'] for o in R if o['f']==f]) for f in {o['f'] for o in R}}
    g.sort(key=lambda o:-(o['bsn']+.5*min(o['snr'],20)+10*min(o['len'],.9)+(0 if o['rise']>15 else -6))); g=g[:9]; made=[]
    for i,o in enumerate(g):
        x=hp(load(D+o['f'],max(0,o['on']-.5),o['on']+min(o['len'],1.6)+.1),50); on=int(min(.5,o['on'])*SR); inf={}
        y=extract(x,on,on+int(min(o['len'],1.6)*SR)-int(.02*SR),o['p'],dur=2.8,t60=t60,seed=int(c*100)+i,info=inf)
        if (np.median(inf['amps'][0][3])<0) or inf['kept']<5 or abs(midi(inf['f0'])-c)>.6: continue
        if inf.get('bad'): continue
        # agreement with the recording, 1/3 octave levels over the first 250 ms
        a=y[int(.003*SR):int(.253*SR)]; b=x[on:on+int(.25*SR)]; w=np.hanning(len(a)); A=abs(np.fft.rfft(a*w))**2; Bq=abs(np.fft.rfft(b*w))**2; f=np.fft.rfftfreq(len(a),1/SR)
        e=[10*np.log10((A[(f>=q)&(f<q*1.26)].sum()+1e-9)/(Bq[(f>=q)&(f<q*1.26)].sum()+1e-9)) for q in 160*1.26**np.arange(15)]
        if np.median(e)<-4.5: y=extract(x,on,on+int(min(o['len'],1.6)*SR)-int(.02*SR),o['p'],dur=2.8,t60=t60,seed=int(c*100)+i,resid=.25) # noisy place: mostly partials
        pe,cl=pitch(y[int(.05*SR):int(.6*SR)])
        if abs(midi(pe)-midi(inf['f0']))>.4: continue
        y/=max(abs(y).max(),1e-9)/.8
        made.append(dict(o=o,y=y,key=float(midi(inf['f0'])),cen=cen(y),dyn=o['lvl']-lv[o['f']],kept=inf['kept'],err=np.array(e),pe=float(midi(pe)) if pe else 0))
    if not made: print('none',c); continue
    # soft to loud: level against that recording's median, and brightness, count equally
    L=np.array([m['dyn'] for m in made]); C=np.log2([m['cen'] for m in made]); z=(L-L.mean())/(L.std()+1)+(C-C.mean())/(C.std()+.1)
    order=np.argsort(z); n=len(order); nl=3 if n>=6 else 2 if n>=4 else 1
    for k,ids in enumerate(np.array_split(order,nl)):
        for rr,j in enumerate(ids):
            m=made[j]; fn=f"oud_{c:.1f}_v{k}_r{rr}.flac".replace('.','p',1); sf.write(OUT+fn,m['y'],SR,subtype='PCM_24')
            sam.append(dict(file=fn,key=round(m['key'],3),art='pluck',vel=k,rr=rr,loop=None,gainDb=0,src=f"{m['o']['f']} @ {m['o']['on']:.3f}s"))
            rep.append([c,k,rr,m['key'],m['pe'],m['kept'],m['cen'],np.median(m['err']),abs(m['err']).max()])

from scipy.signal import resample_poly
def shift(y,st): 
    r=int(round(1000*2**(st/12))); return resample_poly(y,1000,r)
top=[('oud_67p2_v0_r2.flac',1.5),('oud_65p7_v0_r1.flac',2.9),('oud_65p7_v0_r0.flac',2.9)]
for i,(f,st) in enumerate(top):
    b=[s for s in sam if s['file']==f]
    if not b: print('no',f); continue
    y,_=sf.read(OUT+f); n=f'oud_68p6_v0_r{i+1}.flac'; sf.write(OUT+n,shift(y,st),SR,subtype='PCM_24'); sam.append(dict(b[0],file=n,key=round(b[0]['key']+12*np.log2(int(round(1000*2**(st/12)))/1000),3),rr=i+1,src=b[0]['src']+f' raised {st} semitones'))
mut=0
for s in [s for s in sam if s['vel']==0 or s['rr']==0]:
    if mut and False: break
    y,_=sf.read(OUT+s['file']); t=np.arange(len(y))/SR; y=(y*np.exp(-np.maximum(t-.02,0)*6.9/.28))[:int(.45*SR)]; y[-400:]*=np.linspace(1,0,400)
    n=s['file'].replace('.flac','_mute.flac'); sf.write(OUT+n,y,SR,subtype='PCM_24'); sam.append(dict(s,file=n,art='mute')); mut+=1
for r in rep: print('%.1f v%d r%d key %.2f comb %.2f partials %d centroid %.0f  bands median err %.1f max %.1f'%tuple(r)) if '-v' in sys.argv else None
R=np.array(rep); print('median of the per-note band error',np.median(R[:,7]).round(2),'dB; notes',len(R),'pitch check mean abs diff',np.abs(R[:,3]-R[:,4]).mean().round(3))
from raw import write
write('oud',sam,['bahrain','bologna'],40,76,"Real oud, two players (Bahrain duo; Bologna). Cut from outdoor performances: every partial and the plectrum noise are from the recording, background removed, the end of the ring is continued at the decay measured over many notes. Layers were sorted by level and brightness, the player's dynamics were moderate, so the difference between layers is modest: let velocity move level and brightness a little too. 'mute' notes are the same plucks damped by calculation. Above key 66 there are few notes and one layer.",player=dict(vibCents=10,vibHz=5,vibDelayMs=300,releaseMs=160,glideMs=70,tremoloHz=11,stereo=False,scoopCents=0),status='recorded, cleaned and ring continued',rights="weak: field recordings of other people playing in public, labelled Public Domain Mark by the recordist; the players' own permission is not documented. Not cleared.")
