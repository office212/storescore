"""A player's own recording of single notes -> raw/<id>/ : solo.py <id> file.wav [more.wav]
Finds the notes, measures pitch, takes the room noise away, sorts repeats of a note into soft/medium/loud, checks the tuning."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from drums import *
from check import worst,held
def notes(x):
    """[start, end) of every sound that rises 12 dB out of the room and has silence or a new attack after it"""
    e=np.sqrt(np.convolve(x**2,np.ones(441)/441,'same'))[::220]; db=20*np.log10(e+1e-7); fl=np.percentile(db,5); t,_=onsets(x,thr=4,gap=.25); out=[]
    for i,q in enumerate(t):
        n=(t[i+1]-.03) if i+1<len(t) else len(x)/SR; a=int(q*SR/220); seg=db[a:int(n*SR/220)]
        if len(seg)<30 or seg[:40].max()<fl+12: continue
        low=np.where(seg[20:]<fl+3)[0]; out.append((q-.004,min(n,q+(low[0]+20)*220/SR+.05 if len(low) else n)))
    return out,fl
def run(id,files):
    held_=id in ('ney','nay','violin','clarinet') or '--held' in sys.argv; G=[]
    for f in files:
        x=hp(load(f),35)
        if abs(x).max()>.999: print('WARNING clipped:',f)
        S,fl=notes(x); print(f,len(S),'sounds, room noise %.0f dB'%fl)
        for a,b in S:
            if b-a<(.8 if held_ else .35): continue
            y=x[int(a*SR):int(b*SR)].copy(); m=float(midi(pitch(y[int(.06*SR):int(min(b-a,.8)*SR)])[0])); y=trim(denoise(np.concatenate([y,x[int(.5*SR):int(.8*SR)]]),keep=.02)[:len(y)],8.,.003); G.append((m,20*np.log10(np.sqrt((y[:int(.3*SR)]**2).mean())+1e-9),y,f'{os.path.basename(f)} {a:.2f}s'))
    G.sort(key=lambda g:g[0]); k=[]; 
    for g in G: (k[-1].append(g) if k and abs(g[0]-np.median([q[0] for q in k[-1]]))<.35 else k.append([g]))
    d=ROOT+id+'/'; os.makedirs(d,exist_ok=True); out=[]
    for c in k:
        c.sort(key=lambda g:g[1]); L=min(3,max(1,len(c)//2)); 
        for v,ids in enumerate(np.array_split(np.arange(len(c)),L)):
            for rr,i in enumerate(ids):
                m,_,y,s=c[i]; e=float(np.median(held(y,m))) if held_ and len(y)>SR else worst(y,m)
                if abs(e)>60: print('left out, unsteady pitch:',s,round(m,2),round(e)); continue
                fn=f'{id}_{c[0][0]:.0f}_{v}_{rr}.flac'; sf.write(d+fn,y*.8/abs(y).max(),SR,subtype='PCM_24'); out.append(dict(file=fn,key=round(m,3),art='sustain' if held_ else 'pluck',vel=v,rr=rr,loop=None,gainDb=0,src=s))
    json.dump(dict(id=id,status='recorded',rights='FILL IN: player, date, signed CC0 permission',sources=[dict(title='FILL IN',author='FILL IN',url='',licence='CC0 1.0',licenceUrl=CC0,changes='cut into single notes, room noise removed')],samples=out,low=round(min(s['key'] for s in out))-1,high=round(max(s['key'] for s in out))+2,notes='Recorded for this app by the player.'),open(d+'manifest.json','w'),indent=1)
    print(id,len(out),'takes on',len(k),'pitches',[f"{np.median([g[0] for g in c]):.1f}x{len(c)}" for c in k])
if __name__=='__main__': a=[q for q in sys.argv[1:] if not q.startswith('--')]; run(a[0],a[1:])
