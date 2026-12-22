import sys,json; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from pluck import *
D='dl/bahrain/'; M=json.load(open('out/oud_mine.json')); res=[]
for o in M:
    hi=o['midi']>61
    if o['hnr']<(3 if hi else 5.5) or o['snr']<(4 if hi else 5) or o['flux']<4: continue
    x=hp(load(D+o['f'],max(0,o['t']-.4),o['t']+min(o['len'],1.5)+.1),55); on=int(min(.4,o['t'])*SR); en=min(len(x)-10,on+int((min(o['len'],1.5)-.02)*SR))
    # sharpen the onset: largest rise of the high band within 25 ms
    y=abs(hp(x,1500)); y=np.convolve(y,np.ones(64)/64,'same'); q=on+int(-.02*SR)+int(np.argmax(np.diff(np.log(y[on-int(.02*SR):on+int(.02*SR)]+1e-6),n=1)[::1])); on=q
    s=x[on+int(.03*SR):min(en,on+int(.45*SR))]
    if len(s)<6000: continue
    p,B,n=refine(s,o['hz'])
    # decay and steadiness of the strongest partials
    T=[];dev=[];sn=[]
    for h in range(1,9):
        c=band(x,h*p*np.sqrt(1+B*h*h),min(.16*p,28)); z=(abs(band(x,h*p+.42*p,min(.16*p,28))[on+2000:en])**2).mean()**.5
        a=abs(c[on+int(.05*SR):en-int(.02*SR)]); pk=abs(c[on:on+5000]).max(); pre=abs(c[on-int(.05*SR):on-int(.02*SR)]).mean()
        sn.append(20*np.log10(pk/(z+1e-9)));
        if pk<4*z: continue
        g=20*np.log10(a+1e-9); k=np.polyfit(np.arange(len(g))/SR,g,1); T.append(k[0]); dev.append(20*np.log10(pk/(pre+1e-9)))
    if len(T)<3: continue
    o.update(p=round(float(p),2),m=round(float(midi(p)),2),B=round(B*1e6),np=n,on=round(max(0,o['t']-.4)+on/SR,4),slope=round(float(np.median(T)),1),rise=round(float(np.median(dev)),1),bsn=round(float(np.mean(sorted(sn)[-5:])),1))
    if o['slope']>-12 or o['rise']<9 or o['bsn']<14 or (o['m']<40): continue
    res.append(o)
json.dump(res,open('out/oud_sel.json','w')); print(len(res))
for o in sorted(res,key=lambda o:o['m']): print(o['f'][7:18],o['t'],'len',o['len'],'m',o['m'],'B',o['B'],'np',o['np'],'lvl',o['lvl'],'snr',o['snr'],'hnr',o['hnr'],'slope',o['slope'],'rise',o['rise'],'bsn',o['bsn'])
