import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from sus import *
what=sys.argv[1:]
def st(f): x,sr=sf.read(f,always_2d=True); assert sr==SR; return x
low=lambda o:-int(o['alt'][0]) if o['alt'][0].isdigit() else 0
if 'violin' in what:
    I=Sus('eastern_violin'); solo(I,'Strings/Violin',list(range(55,92,2)),lambda x,k:peq(x,[(300,1.2,1.5),(3200,1.,-2.5)]),2,low)
    for f in sorted(glob.glob(VS+'Strings/Solo Violin/spic/*.wav')):
        y=trimsus(st(f).mean(1),1.); m=re.search(r'spic_([A-G]#?\d)_v(\d)_rr(\d)',f); I.addw(y,'staccato',int(m[2])-1,int(m[3])-1,m[1].replace('#','s'),f[len(VS):],midi_name(m[1])+12)
    for f in sorted(glob.glob(VS+'Strings/Solo Violin/Arco Vib/*.wav')):
        y=trimsus(peq(st(f).mean(1),[(3200,1.,-2)]),6.5); m=re.search(r'Vib_([A-G]#?\d)_(\w+)',f); n=midi_name(m[1])+12
        if n<93: I.addw(y,'vibrato',{'p':0,'mf':1,'f':1}.get(m[2],1),0,m[1].replace('#','s'),f[len(VS):],n)
    write('eastern_violin',I.S,['tinysol','vsco'],55,91,"Real solo violin, three dynamics, taken on the lower strings in high positions where possible (warmer, closer to eastern playing). The eastern manner is in the playing: slides of 80-140 ms into main notes, vibrato that starts late and widens, trills and quarter tones; ask for them in the performance.",player=dict(vibCents=28,vibHz=5.6,vibDelayMs=380,releaseMs=140,glideMs=110,tremoloHz=11,stereo=False,scoopCents=25),status='recorded')
if 'strings' in what:
    I=Sus('eastern_strings'); P=[]
    for sec,pat in (('Violin Section','susVib/VlnEns_susVib'),('Viola Section','susvib/ViolaEns_susvib')):
        for f in sorted(glob.glob(VS+f'Strings/{sec}/{pat}_*.wav')):
            m=re.search(r'us[vV]ib_([A-G]#?\d)_v(\d)',f); y=trimsus(st(f),7.); P.append((sec,steady(y),int(m[2])-1,y,f))
    print([(s[:5],round(m,1),v) for s,m,v,_,_ in P])
    vn=tiny('Strings/Violin'); r=np.random.default_rng(3)
    def st_rs(y,c): return np.stack([rs(y[:,0],c),rs(y[:,1],c)],1)
    for key in range(48,89,2):
        for v in (0,1):
            c=sorted([p for p in P if p[2]==v and abs(p[1]-key)<4.6],key=lambda p:abs(p[1]-key)+(2.5 if (p[0][:5]=='Viola')!=(key<56) else 0))[:2]
            if not c: continue
            z=None
            for i,p in enumerate(c):
                y=st_rs(p[3],(key-p[1])*100+(3,-4)[i]); y=y/np.sqrt((y[SR//2:2*SR]**2).mean()); y=y if i==0 else .8*y[:,::-1]
                if z is None: z=y
                else: L=min(len(z),len(y)); z=z[:L]+y[:L]
            solos=[o for o in vn if o['m']==key and o['dyn']==('pp','ff')[v]][:2]
            for i,o in enumerate(solos): # two desk players close by, so the section keeps a front
                y=rs(trimsus(load(o['f']),7.),(7,-8)[i]); y=y/np.sqrt((y[SR//2:2*SR]**2).mean())*.42; L=min(len(z),len(y)); a=int((.012,.031)[i]*SR); w=np.array(((.85,.45),(.45,.85))[i]); z=z[:L].copy(); z[a:]+=(y[:L-a,None]*w)
            f=int(.25*SR); z[-f:]*=np.linspace(1,0,f)[:,None]; I.addw(peq(z,[(2800,.9,-1.5)]),'sustain',v,0,str(key),'VSCO sections + TinySOL solo violins',key)
    for sec,pat,art in (('Violin Section','Trem/VlnEns_Trem','tremolo'),('Violin Section','Spic/VlnEns_Spic','staccato'),('Viola Section','spic/Violas_spic','staccato')):
        for f in sorted(glob.glob(VS+f'Strings/{sec}/{pat}_*.wav')):
            m=re.search(r'_([A-G]#?\d)_v(\d)(?:_rr(\d))?',f); y=trimsus(st(f),6 if art=='tremolo' else 1.6); I.addw(y,art,int(m[2])-1,int(m[3] or 1)-1,(sec[:5]+m[1]).replace('#','s').replace(' ',''),f[len(VS):],midi_name(m[1])+12)
    write('eastern_strings',I.S,['vsco','tinysol'],47,89,"Real violin and viola sections, two takes per key, with two real solo violins close in front. For the Egyptian section sound: unison or octave lines, slides of 100-160 ms together, answers to the soloist; no chords.",player=dict(vibCents=0,vibHz=0,vibDelayMs=0,releaseMs=260,glideMs=130,tremoloHz=11,stereo=True,scoopCents=20),status='recorded')
if 'kemenche' in what:
    I=Sus('kemenche'); fx=lambda x,k:peq(x,[(280,1.,-7),(520,1.6,3),(980,2.2,6),(1650,2.5,6.5),(2700,2.,3.5),(6500,.8,-7)])
    solo(I,'Strings/Violin',list(range(57,89,2)),fx,2,low); write('kemenche',I.S,['tinysol'],56,88,"Real bowed violin notes on the lower strings, passed through the narrow, nasal body resonances of a small pear-shaped fiddle. The resonances are set by hand from general descriptions of the instrument, not measured on a kemenche: no clean kemenche recording was found.",about=("Real bowed violin notes, reshaped towards a kemenche; not a kemenche recording.","צלילי כינור אמיתיים בקשת, מעוצבים לכיוון קמנצ'ה; לא הקלטה של קמנצ'ה."),player=dict(vibCents=18,vibHz=5.4,vibDelayMs=300,releaseMs=120,glideMs=90,tremoloHz=11,stereo=False,scoopCents=20),status='real violin, reshaped')
if 'winds' in what:
    I=Sus('klezmer_clarinet'); solo(I,'Winds/Clarinet_Bb',list(range(50,95,2)),lambda x,k:peq(x,[(2600,.9,2.5)]),2)
    for f in sorted(glob.glob(VS+'Woodwinds/Clarinet/stac/*.wav')): m=re.search(r'stac_([A-G]#?\d)_v(\d)_rr(\d)',f); I.addw(trimsus(st(f).mean(1),.8),'staccato',int(m[2])-1,int(m[3])-1,m[1].replace('#','s'),f[len(VS):],midi_name(m[1])+12)
    write('klezmer_clarinet',I.S,['tinysol','vsco'],50,94,"Real B flat clarinet in three dynamics, slightly brighter. Klezmer is in the playing: scoops into notes, the krekhts (a short catch upwards at the end of a note), fast light vibrato, trills, bends.",player=dict(vibCents=22,vibHz=6.2,vibDelayMs=260,releaseMs=90,glideMs=80,tremoloHz=12,stereo=False,scoopCents=45),status='recorded')
    I=Sus('accordion'); solo(I,'Keyboards/Accordion',list(range(41,95,3)),lambda x,k:x,1); write('accordion',I.S,['tinysol'],40,95,"Real concert accordion, three bellows dynamics, one register.",player=dict(vibCents=0,vibHz=0,vibDelayMs=0,releaseMs=90,glideMs=0,tremoloHz=9,stereo=False,scoopCents=0),status='recorded')
