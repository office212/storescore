"""Third-octave comparison of a built instrument with real reference notes, in three moments of the note.  cmp.py builtId refId"""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from lib import *; import json
R=__import__('os').environ.get('RAW','raw')+'/'; W=((0,.02),(.03,.12),(.15,.32),(.4,.6)); fc=125*2**(np.arange(17)/3)
def feat(f):
    x,_=sf.read(f); x=np.concatenate([x,np.zeros(SR)]); x=x/np.sqrt((x[:int(.4*SR)]**2).mean()); o=[]
    for a,b in W: s=x[int(a*SR):int(b*SR)]; S=abs(np.fft.rfft(s*np.hanning(len(s)),16384))**2/len(s); F=np.fft.rfftfreq(16384,1/SR); o.append([10*np.log10(S[(F>=c/1.122)&(F<c*1.122)].sum()+1e-6) for c in fc])
    return np.maximum(np.array(o),-45)
def get(id): return [(s['key'],feat(R+id+'/'+s['file']),s['vel']) for s in json.load(open(R+id+'/manifest.json'))['samples'] if s['art']=='pluck']
a,b=get(sys.argv[1]),get(sys.argv[2])
for lo,hi in ((40,46),(46,52),(52,58),(58,64),(64,70)):
    A=np.array([f for k,f,v in a if lo<=k<hi]); B=np.array([f for k,f,v in b if lo<=k<hi])
    if len(A)<2 or len(B)<3: continue
    d=np.median(A,0)-np.median(B,0); one=np.array([abs(B[i]-np.median(np.delete(B,i,0),0)).mean(1) for i in range(len(B))]).mean(0); each=np.array([abs(q-np.median(B,0)).mean(1) for q in A]).mean(0)
    print(f'keys {lo}-{hi} n {len(A)}/{len(B)}  mean diff of medians dB per moment',abs(d).mean(1).round(1),'| one built note from real median',each.round(1),'| one real note from other real',one.round(1))
    if len(sys.argv)>3:
        for w in range(4): print('   ',W[w],d[w].round().astype(int))
