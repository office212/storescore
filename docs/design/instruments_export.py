# instr.json + ids.txt (lines naming the instruments of the bank) -> app/src/main/res/raw/instruments.txt, given as argument.
import json,re,sys
D=json.load(open('instr.json'))
def tok(p): return re.findall(r'[A-Za-z]|-?\d*\.?\d+(?:e-?\d+)?',p)
def walk(p,fn):
    """fn maps an absolute point; all our paths use absolute commands."""
    t=tok(p);i=0;n=0;c='M';o=[]
    f=lambda x:('%.1f'%x).rstrip('0').rstrip('.') if '.' in '%.1f'%x else '%.1f'%x
    while i<len(t):
        if t[i].isalpha(): c=t[i];o.append(c);i+=1;n=0;assert c.isupper(),p;continue
        v=float(t[i])
        if c=='A':
            k=n%7;v=v*fn.s if k<2 else v if k<5 else (fn.x(v) if k==5 else fn.y(v))
        elif c=='H': v=fn.x(v)
        elif c=='V': v=fn.y(v)
        else: v=fn.x(v) if n%2==0 else fn.y(v)
        o.append(f(v));n+=1;i+=1
    r=''
    for a in o:
        if r and (r[-1].isdigit() or r[-1]=='.') and (a[0].isdigit() or a[0]=='.'): r+=' '
        r+=a
    return r
class T:
    def __init__(s,sc,cx=50,cy=114,dx=0,dy=0): s.s=sc;s.cx=cx;s.cy=cy;s.dx=dx;s.dy=dy
    def x(s,v): return s.cx+(v-s.cx)*s.s+s.dx
    def y(s,v): return s.cy+(v-s.cy)*s.s+s.dy
class B(T):
    def __init__(s): super().__init__(1);s.X=[];s.Y=[]
    def x(s,v): s.X.append(v);return v
    def y(s,v): s.Y.append(v);return v
def move(layers,t): return [[a,w*t.s,walk(p,t)] for a,w,p in layers]
def box(layers):
    b=B();w=max(l[1] for l in layers)/2
    for l in layers: walk(l[2],b)
    return min(b.X),min(b.Y),max(b.X),max(b.Y)
D['saxes']=move(D['sax'],T(.72,dx=16,dy=-26))+move(D['sax'],T(.86,dx=-14))
fix={}
for k,l in list(D.items()):
    x0,y0,x1,y1=box(l)
    s=min(1,(114-3)/(114-y0) if y0<3 else 1,96/(x1-x0) if x1-x0>96 else 1)
    dx=0
    a=(x0-50)*s+50; z=(x1-50)*s+50
    if a<2: dx=2-a
    elif z>98: dx=98-z
    if s<1 or abs(dx)>.3: D[k]=move(l,T(s,dx=dx));fix[k]=(round(s,2),round(dx,1))
    else: D[k]=move(l,T(1))
print('refit',fix)
M='''grand grand_piano concert_grand bright_piano felt_piano soft_piano prepared_piano electric_grand muted_piano
upright upright_piano honky_tonk lofi_piano parlour_piano tack_piano toy_piano clavichord
epiano rhodes wurli fm_piano clavinet sync_keys poly_keys piano_bass
grand harpsichord
musicbox celesta music_box
organ organ_church organ_flute organ_reed organ_pad
epiano organ_jazz organ_ballad organ_gospel organ_percussive house_bass
accordion accordion
bandoneon accordion_dry
harmonium harmonium
melodica melodica
violin violin fiddle eastern_violin
viola viola nyckelharpa viola_da_gamba
cello cello
bass contrabass_arco upright_bass jazz_bass_soft
strings string_ensemble strings eastern_strings oriental_synth_strings drone_strings
kemence kemenche joza
spike kamancheh
rebab rebab
erhu erhu
sarangi sarangi yayli_tanbur
oud oud yemeni_oud
lute lute
saz saz cura baglamas tanbur
bouzouki bouzouki buzuq
tar tar_lute
bouzouki setar
sarod sarod rubab
cumbus cumbus
qanun qanun
santur santur cimbalom
zither zither
guitar nylon_guitar nylon parlor_guitar cuatro
steel steel_guitar steel twelve_string hawaiian_guitar lofi_guitar
resonator resonator_guitar
jazzguitar jazz_guitar
electric clean_electric lead_guitar funk_guitar surf_guitar tremolo_guitar ambient_guitar
ukulele ukulele charango
mandolin mandolin mandola
balalaika balalaika
banjo banjo
harp harp celtic_harp
pedalsteel pedal_steel
guitar guitarron acoustic_bass
ebass finger_bass pick_bass fretless_bass slap_bass muted_bass vintage_bass dub_bass wah_bass
synth synth_bass moog_bass square_bass reese_bass synth_brass synth_lead synthwave_lead square_lead soft_lead
pluck synth_pluck soft_pluck marimba_pluck pulse_seq
drummachine deep_808 house_stab sub_bass
gimbri gimbri ngoni
flute flute alto_flute bass_flute
piccolo piccolo flute_wood
ney ney kaval shakuhachi bansuri dizi quena shepherd_flute
recorder recorder bass_recorder
whistle whistle low_whistle whistle_lead
clarinet clarinet klezmer_clarinet turkish_clarinet
bassclarinet bass_clarinet
oboe oboe english_horn
bassoon bassoon
sax alto_sax tenor_sax baritone_sax
saxes sax_section woodwind_ensemble
sopranosax soprano_sax
duduk duduk
zurna zurna
doublepipe mijwiz
panflute pan_flute
ocarina ocarina
whistling whistling voice_hum
harmonica harmonica chromatic_harmonica
shofar shofar
alphorn alphorn
bagpipes bagpipes
didgeridoo didgeridoo
trumpet trumpet cornet
flugelhorn flugelhorn trumpet_soft
mutedtrumpet trumpet_muted trumpet_cup
trombone trombone
horn french_horn horn_stopped horn_section
tuba tuba euphonium
brassgroup brass_section brass_mizrahi brass_soft brass trombones
drumkit kit_acoustic kit_jazz kit_studio_big kit_vintage kit_rods kit_mizrahi_stage kit
brushes kit_brush
snare kit_march kit_folk
drummachine kit_808 kit_electronic kit_house kit_lofi kit_minimal kit_synthwave
congas kit_latin kit_afro kit_bossa rototoms
cajon kit_cajon
shaker kit_soft_perc kit_kids
timpani timpani kit_orchestral
taiko kit_taiko
tabla kit_tabla
djembe kit_djembe
darbuka kit_darbuka
doholla kit_doholla kit_takht
riq kit_riq
framedrum kit_frame_drums kit_bendir kit_tar_frame
daf kit_daf kit_mazhar
davul kit_davul kit_dohol kit_khaliji
tombak kit_tombak
kudum kit_kudum
zills kit_sagat
jerrycan kit_yemenite
bell kit_sleigh church_bell
pad warm_pad air_pad analog_pad ocean_pad sweep_pad tape_pad dark_pad fifth_pad pad strings_pad strings_vintage
glass glass_pad shimmer_pad bright_pad crystal_bells granular_cloud
drone drone throat_singing
theremin theremin
voice voice_lead synth_voice voice voice_eastern
cantor voice_cantor voice_tenor
choir choir choir_ah boys_choir chamber_voices doo_choir mens_choir womens_choir
vibraphone vibraphone gamelan
marimba marimba balafon
xylophone xylophone wood_xylophone glockenspiel
tubular tubular_bells
handbells hand_bells cowbells_tuned fm_bells
kalimba kalimba mbira
bowl singing_bowl crystal_bowl
gong gong
chimes wind_chimes
glasses glass_harp
blocks temple_blocks
handpan handpan
tonguedrum tongue_drum
steelpan steel_pan
koto koto guzheng
shamisen shamisen
pipa pipa
sitar sitar tanpura
kora kora
electric saz_electric
tambourine tambourine
claps claps'''
m={}
for l in M.splitlines():
    a=l.split();assert a[0] in D,a[0]
    for i in a[1:]: m[i]=a[0]
def find(i):
    while i:
        if i in m: return m[i]
        if '_' not in i: return None
        i=i.rsplit('_',1)[0]
ids=[re.search(r'"([a-z0-9_]+)"',l).group(1) for l in open('ids.txt')]
print('unmapped',[i for i in ids if not find(i)]); print('unused',set(D)-set(m.values()))
out=[f"{k}\t"+'\t'.join(f"{a}{('%.2f'%w).rstrip('0').rstrip('.')} {p}" for a,w,p in l) for k,l in D.items()]
open(sys.argv[1],'w').write('\n'.join(out)+'\n--\n'+'\n'.join(f"{i} {d}" for i,d in sorted(m.items()))+'\n')
