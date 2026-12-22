"""ney: real flute tone and real flute breath, set to the balance of an end-blown reed: weak ground tone with strong 2nd and 3rd partials in the
low register, air as a full part of the sound, breath before tone, pitch rising into the note."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from sus import *
# partial levels in dB (1..10) wanted per register: chosen from general acoustics of open end-blown pipes, not measured on a ney
REG=[(55,(-5,0,-2,-9,-10,-16,-19,-24,-27,-31)),(66,(-3,0,-5,-12,-15,-21,-25,-30,-34,-38)),(72,(0,-4,-10,-17,-22,-27,-31,-36,-40,-44)),(79,(0,-8,-15,-23,-29,-34,-38,-42,-46,-50)),(91,(0,-14,-23,-31,-38,-44,-48,-52,-55,-58))]
def want(key): K=[k for k,_ in REG]; return np.array([np.interp(key,K,[r[i] for _,r in REG]) for i in range(10)])
def split(x,f0):
    """tone and air: bins near a partial against the rest"""
    f,t,Z=stft(x,SR,nperseg=4096,noverlap=3072); d=abs((f/f0+.5)%1-.5)*f0; h=(f>f0*.6)[:,None]&(d<34)[:,None]; A=abs(Z); L=[]
    M=np.clip((34-d)/10,0,1)*(f>f0*.6); tone=istft(Z*M[:,None],SR,nperseg=4096,noverlap=3072)[1][:len(x)]; 
    air=Z*(1-M[:,None]); near=(M>0); g=np.interp(f,f[~near],np.sqrt((A[~near]**2).mean(1))); ph=np.exp(2j*np.pi*np.random.default_rng(1).random(Z.shape)); w=np.sqrt((A[~near]**2).mean(0)); w/=w.mean()+1e-12
    air=np.where(near[:,None],g[:,None]*w*ph*M[:,None],0)+air; return tone,istft(air,SR,nperseg=4096,noverlap=3072)[1][:len(x)]
def make(x,key,shift,v,seed,short=False):
    r=np.random.default_rng(seed); f0=float(hz(key-shift)); tone,air=split(x,f0); n=len(x); S=abs(np.fft.rfft(tone[int(.6*SR):int(2.6*SR)]*np.hanning(2*SR),2**18)); fr=np.fft.rfftfreq(2**18,1/SR); have=np.array([20*np.log10(S[(fr>h*f0*.98)&(fr<h*f0*1.02)].max()+1e-6) if h*f0<15000 else -99 for h in range(1,11)]); have-=have.max(); g=want(key)+(-4,0,2.5)[v]*np.log2(np.arange(1,11))*.5-have; g=np.clip(g,-26,15); 
    X=np.fft.rfft(tone); f=np.fft.rfftfreq(n,1/SR); tone=np.fft.irfft(X*10**(np.interp(f/f0,np.arange(1,11),g,right=g[-1])/20),n)
    # air: louder than on a flute, strongest where the tube answers
    X=np.fft.rfft(air); q=abs((f/f0+.5)%1-.5); air=np.fft.irfft(X*(.55+1.1*np.exp(-(q/.16)**2))*10**(np.interp(np.log2(f+1),np.log2([150,500,1500,3000,6000,12000]),[-9,-1,2,1,-6,-16])/20),n)
    s=slice(int(.6*SR),int(2.4*SR)); lv=(-17,-21,-23)[v]-(0 if key<72 else 3); air*=10**(lv/20)*np.sqrt((tone[s]**2).mean()/(air[s]**2).mean())
    if shift: tone,air=rs(tone,shift*100),rs(air,shift*100)
    # attack: air first, the tone grows into it; pitch comes up from below
    e=np.convolve(tone**2,np.ones(800)/800,'same'); a=max(0,int(np.argmax(e>e.max()*.02))-int(.012*SR)); tone,air=tone[a:],air[a:]; n=len(tone); t=np.arange(n)/SR; T=(.13,.095,.06)[v]*(.45 if short else 1); sc=(38,30,22)[v]*(1+r.normal(0,.2))*(.6 if short else 1)
    warp=np.cumsum(2**(-sc*np.exp(-t/(T*.7))/1200)); from scipy.interpolate import make_interp_spline
    tone=np.interp(warp,np.arange(n),tone) if False else make_interp_spline(np.arange(n),tone,k=3)(np.minimum(warp,n-1)); up=np.clip(t/T,0,1); y=tone*np.sin(up*np.pi/2)**1.5+air*(np.clip(t/.018,0,1)*(1+1.6*np.exp(-t/.07)))
    if short: k=int(.30*SR); y=y[:k]; y[-int(.07*SR):]*=np.cos(np.linspace(0,np.pi/2,int(.07*SR)))**2; return y
    k=int(6.5*SR); y=y[:k]; z=int(.12*SR) if n>k else int(.05*SR); y[-z:]*=np.cos(np.linspace(0,np.pi/2,z))**2; return y
if __name__=='__main__':
    I=Sus('ney'); A=tiny('Winds/Flute')
    for key in range(55,92,2):
        for v,d in enumerate(('pp','mf','ff')):
            g=sorted([o for o in A if o['dyn']==d and abs(o['m']-key)<=(5 if key<60 else 1)],key=lambda o:(abs(o['m']-key),o['tag']!='N'))[:2]
            for rr,o in enumerate(g):
                x=load(o['f']); I.addw(make(x,key,key-o['m'],v,key*10+v+rr*7),'sustain',v,rr,str(key),o['f'][len(TS):],key)
                if rr==0: I.addw(np.pad(make(x,key,key-o['m'],v,key*10+v,True),(0,1)),'staccato',v,rr,str(key),o['f'][len(TS):],key)
    write('ney',I.S,['tinysol'],54,91,"Not a ney: no clean recording was found. Real flute notes (three dynamics) taken apart into tone and breath and put together with the balance of an end-blown reed: strong second and third partials in the low register, much more air, breath before tone, pitch rising into the note. Those target levels are a judgement from general acoustics, not measured on a ney. Slides, late vibrato and turns are the player's work.",about=("Built from real flute tone and breath; not a recording of a ney.","בנוי מצליל ונשיפה אמיתיים של חליל; לא הקלטה של ניי."),player=dict(vibCents=22,vibHz=5.,vibDelayMs=450,releaseMs=160,glideMs=120,tremoloHz=8,stereo=False,scoopCents=30),status='real flute, reshaped')
