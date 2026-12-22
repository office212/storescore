"""Shared writer of raw/<id>/manifest.json with the source and licence texts, and a check of what was written."""
import json,os,sys,time; import numpy as np, soundfile as sf
ROOT=__import__('os').environ.get('RAW','raw')+'/'; SR=44100
PDM='https://creativecommons.org/publicdomain/mark/1.0/'; CC0='https://creativecommons.org/publicdomain/zero/1.0/'; BY3='https://creativecommons.org/licenses/by/3.0/'; BY4='https://creativecommons.org/licenses/by/4.0/'
def S(t,a,u,l,lu,c): return dict(title=t,author=a,url=u,licence=l,licenceUrl=lu,changes=c)
IA='https://archive.org/details/'
SRC={
 'bahrain':S('aporee_55719 (68163, 68164, 68165, 68166, 63684): oud and darbuka duo, Bahrain, 2021','Jean-Francois Cavro (radio aporee)',IA+'aporee_55719_68163','Public Domain Mark 1.0 (declared by the recordist)',PDM,'single notes cut out; partials separated from the background; end of the ring continued at measured decay'),
 'bologna':S('aporee_59781_68629: Oud Player','Massimo Carozzi (radio aporee)',IA+'aporee_59781_68629','Public Domain Mark 1.0 (declared by the recordist)',PDM,'single notes cut out; partials separated from the background; end of the ring continued at measured decay'),
 'tehran':S('aporee_53920_61641: santur player, Tehran','matebehbudi (radio aporee)',IA+'aporee_53920_61641','Public Domain Mark 1.0 (declared by the recordist)',PDM,'single strokes cut out; partials separated from the background; end of the ring continued at measured decay'),
 'vcsl':S('Versilian Community Sample Library','Versilian Studios and contributors','https://github.com/sgossner/VCSL','CC0 1.0',CC0,'selected, trimmed, layered'),
 'vsco':S('VSCO 2 Community Edition','Versilian Studios','https://github.com/sgossner/VSCO-2-CE','CC0 1.0',CC0,'selected, trimmed, layered'),
 'tamtam':S('One Laptop per Child sound library: TamTam44','OLPC TamTam project',IA+'tamtam44old','CC BY 3.0',BY3,'selected, trimmed, layered'),
 'olpc1':S('One Laptop per Child sound library: Open Path Music 44 V1','Open Path Music',IA+'OpenPathMusic44V1','CC BY 3.0',BY3,'selected, trimmed, layered'),
 'olpc2':S('One Laptop per Child sound library: Open Path Music 44 V2','Open Path Music',IA+'OpenPathMusic44V2','CC BY 3.0',BY3,'selected, trimmed, layered'),
 'olpc3':S('One Laptop per Child sound library: Open Path Music 44 V3','Open Path Music',IA+'OpenPathMusic44V3','CC BY 3.0',BY3,'selected, trimmed, layered'),
 'tinysol':S('TinySOL','Carmine Emanuele Cella, Daniele Ghisi, Vincent Lostanlen, Fabien Levy, Joshua Fineberg, Yan Maresz (Ircam)','https://zenodo.org/record/3685367','CC BY 4.0',BY4,'selected, trimmed, loops found'),
 'beben':S('Beben obreczowy, uderzenia pojedyncze (frame drum with jingles, single hits), 2024','Swietliste','https://commons.wikimedia.org/wiki/File:B%C4%99ben_obr%C4%99czowy_uderzenia_pojedyncze.flac','CC0 1.0',CC0,'single hits cut out, layered'),
 'zill':S('Audio Zill big 1-3, small 1-2, 2022','Hadi','https://commons.wikimedia.org/wiki/File:Audio_Zill_small_1.mp3','CC0 1.0',CC0,'trimmed'),
}
def write(id,samples,srcs,low,high,notes,extra=None,player=None,status='recorded',about=None,rights='clean: released by the people who made the recording'):
    d=ROOT+id+'/'; m=dict(id=id,status=status,sources=[SRC[s] for s in srcs]+(extra or []),samples=samples,low=low,high=high,notes=notes,rights=rights)
    if about: m['about']=dict(en=about[0],he=about[1])
    if player: m['player']=player
    use={s['file'] for s in samples}
    for f in os.listdir(d):
        if f.endswith(('.flac','.wav')) and f not in use: os.remove(d+f)
    for s in samples:
        i=sf.info(d+s['file']); assert i.samplerate==SR,(s['file'],i)
        if s.get('loop'): assert 0<=s['loop'][0]<s['loop'][1]<=i.frames,s
    json.dump(m,open(d+'manifest.json','w'),indent=1); open(d+'READY','w').close()
    print(id,len(samples),'samples',sorted({(s['art']) for s in samples}),'%.1f MB'%(sum(os.path.getsize(d+f) for f in os.listdir(d))/1e6))
