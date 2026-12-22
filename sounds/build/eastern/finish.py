"""Last step for the built plucked instruments: a pick louder than on the measured recordings (oud -21..-10, qanun -15..-10 dB) is brought
down in the first 25 ms above 3.5 kHz only; takes further than 8 cents from their key are left out.  finish.py id..."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from raw import *; from check import worst
from scipy.signal import butter,sosfiltfilt
hi=butter(3,3500,'high',fs=SR,output='sos'); h4=butter(4,4000,'high',fs=SR,output='sos')
def click(x): z=np.concatenate([np.zeros(600),x]); return 20*np.log10(sosfiltfilt(h4,z)[500:600+int(.014*SR)].std()/z[600:600+int(.1*SR)].std())
for id in sys.argv[1:]:
    d=ROOT+id+'/'; m=json.load(open(d+'manifest.json')); keep=[]; n=0; before=[];after=[]
    for s in m['samples']:
        x,_=sf.read(d+s['file']); c=click(x); T=(-12,-10,-8)[s['vel']]+(2 if s['key']>76 else 0); before.append(c)
        if c>T+.5:
            H=sosfiltfilt(hi,np.concatenate([np.zeros(600),x]))[600:]; t=np.arange(len(x))/SR; w=np.clip((.025-t)/.013,0,1); lo,hi_=0.,.85
            for _ in range(8): g=(lo+hi_)/2; lo,hi_=(g,hi_) if click(x-H*w*g)>T else (lo,g)
            x=x-H*w*hi_; sf.write(d+s['file'],x*.8/abs(x).max(),SR,subtype='PCM_16'); n+=1
        after.append(click(x)); e=worst(x,s['key'],s.get('stiff',0))
        if abs(e)>8: print('left out',s['file'],round(e)); continue
        keep.append(s)
    m['samples']=keep; use={s['file'] for s in keep}
    for f in os.listdir(d):
        if f.endswith('.flac') and f not in use: os.remove(d+f)
    json.dump(m,open(d+'manifest.json','w'),indent=1,ensure_ascii=False); open(d+'READY','w').close(); print(id,'softened',n,'of',len(keep),'pick level median %.0f -> %.0f, loudest %.0f -> %.0f dB'%(np.median(before),np.median(after),max(before),max(after)))
