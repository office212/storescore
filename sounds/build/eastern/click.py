"""How loud the pick is: level above 4 kHz in the first 12 ms against the first 100 ms of the whole note, dB, per register."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from lib import *; import json
for id in sys.argv[1:]:
    d=__import__('os').environ.get('RAW','raw')+'/'+id+'/'; R=[]
    for s in json.load(open(d+'manifest.json'))['samples']:
        if s['art']!='pluck': continue
        x,_=sf.read(d+s['file']); x=np.concatenate([np.zeros(500),x]); R.append((s['key'],s['vel'],20*np.log10(hp(x,4000)[400:500+int(.014*SR)].std()/x[500:500+int(.1*SR)].std())))
    R=np.array(R); print(id,*[f'{a}-{a+7}: '+'/'.join('%.0f'%np.median(R[(R[:,0]>=a)&(R[:,0]<a+7)&(R[:,1]==v),2]) if ((R[:,0]>=a)&(R[:,0]<a+7)&(R[:,1]==v)).any() else '-' for v in range(3)) for a in range(41,90,7)])
