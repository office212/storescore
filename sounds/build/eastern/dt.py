import sys,glob,json; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from pluck import *
R=[]
for f in sorted(glob.glob(__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Chordophones/Zithers/Dan Tranh/**/*.wav',recursive=True)):
    if any(k in f for k in ('FX','Gliss')): continue
    x=np.concatenate([np.zeros(12000),load(f,0,4)]); e=np.convolve(x**2,np.ones(200)/200,'same'); on=int(np.argmax(e>e.max()*.02)); p,c=pitch(x[on+1500:on+20000]); p,B,n=refine(x[on+1500:on+20000],p)
    R.append(dict(f=f,p=p,m=float(midi(p)),on=on,len=len(x)/SR,lvl=float(10*np.log10(e.max()))))
json.dump(R,open('out/dt.json','w'))
for r in sorted(R,key=lambda r:r['m']): print('%.2f %.1fs %.0f dB'%(r['m'],r['len'],r['lvl']),r['f'].split('Tranh/')[1])
