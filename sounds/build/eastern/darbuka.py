from pathlib import Path
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
from drums import *
V=__import__('os').environ.get('CC0LIBS','cc0')+'/vcsl/Membranophones/Struck Membranophones/Darbuka/Darbuka_%d_hit_vl%d_rr%d.wav'; T='dl/olpc/tamtam44old/drum2darbuka%s.wav'
g=lambda s,v:[trim(denoise(load(V%(s,v,r))),1.2) for r in (1,2)]
k=Kit('kit_darbuka')
def three(s,seed,n=4,shelf=0,t60=None):
    a,b=g(s,1),g(s,2)
    if shelf: a,b=[tilt(y,shelf,2200) for y in a],[tilt(y,shelf,2200) for y in b]
    m=[between(a[i],b[i],.45) for i in (0,1)]; return [vary(a,n,seed),vary(m,n,seed+1),vary(b,n,seed+2)]
k.add('DUM',three(1,1,4,2),'vcsl Darbuka_1')
tek=three(2,11,5,3); k.add('TEK',tek,'vcsl Darbuka_2')
ka=three(3,21,5,4); k.add('KA',ka,'vcsl Darbuka_3')
# slap: pressed hand, short and hard. A second darbuka's slap (raised 2 semitones) over the hard stroke of the first, damped
sl=trim(load(T%'slap'),.5); tk=[trim(load(T%'tak'),.4)]; sk=rs(sl,200); h=g(2,2)
def sak(i,sh): 
    y=h[i%2]; L=min(len(y),len(sk)); z=.62*damp(sk[:L],.22)/abs(sk).max()+.55*damp(tilt(y,3,2500)[:L],.16)/abs(y).max(); return tilt(z,sh+6,1800)
k.add('SAK',[[q*l for q in vary([sak(0,s),sak(1,s)],4,31+j)] for j,(s,l) in enumerate(((-7,.3),(-3,.6),(0,1.)))],'tamtam44old darbuka slap + vcsl Darbuka_2')
k.add('ROLL',[[k.roll([x for p in zip(tek[v],ka[v]) for x in (p[0]*.8/abs(tek[v][0]).max(),p[1]*.7/abs(ka[v][0]).max())],.42,17+r,50+v*5+r)*(.35,.6,1.)[v] for r in range(3)] for v in range(3)],'assembled from the real TEK and KA strokes')
soft=g(4,1);loud=g(4,2); k.add('BONGO_HIGH',[vary(soft,3,61),vary(loud,3,62)],'vcsl Darbuka_4'); 
soft=g(5,1);loud=g(5,2); k.add('BONGO_LOW',[vary(soft,3,63),vary(loud,3,64)],'vcsl Darbuka_5')
write('kit_darbuka',k.S,['vcsl','tamtam'],0,127,"Real darbuka. DUM TEK KA: one drum, two recorded dynamics with two takes each; the middle layer is made between them, and round robins past the second are hand-varied copies (attack of one take over the ring of the other, small changes in band level and pitch). A mild treble lift (2-4 dB above 2 kHz) makes up for the distant microphone. SAK layers a second real darbuka's slap on it. ROLL is assembled from the single strokes. BONGO_LOW/HIGH hold two soft finger strokes of the same drum as fills.",status='recorded; extra takes derived')
