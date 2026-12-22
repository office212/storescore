# gobo.json -> gobo/<WORLD>.png : R = signed distance of the window, G = of what stands in front of it, B = colour of the pane
import json,subprocess,base64,sys,os
import numpy as np
from PIL import Image
from scipy import ndimage as nd
W,H,Q=448,512,4
RNG=8.0 # units
html='''<meta charset=utf8><style>@font-face{font-family:P;font-weight:700;src:url(plex_bold.ttf)}</style><body style="font:700 20px P">a<script src=gobo.js></script><script>
async function go(){await document.fonts.load('700 20px P');await document.fonts.ready;const S=%f;const out={};
for(const key of [...Object.keys(GOBO),'RETAIL_HE']){const k=key.replace('_HE','');for(let L=0;L<2;L++){const c=document.createElement('canvas');c.width=%d;c.height=%d;const g=c.getContext('2d');g.fillStyle='#000';g.fillRect(0,0,c.width,c.height);g.translate(c.width/2,c.height/2);g.scale(S,S);g.lineCap='round';g.lineJoin='round';
let any=0;for(const [l,m,w,p] of GOBO[k]){if(l!=L)continue;any=1;const cut=m[0]!='+';const hue=m[1]?+m[1]:0;const col=cut?'#000':(L?'#fff':['#ff0000','#ff8000','#ffff00'][hue]);g.fillStyle=g.strokeStyle=col;
if(m=='M'){const q=new Path2D();q.rect(-80,-90,160,180);q.addPath(new Path2D(p));g.fillStyle='#000';g.fill(q,'evenodd');continue}
if(m=='T'){const he=key.endsWith('_HE');g.font='700 '+(he?36:w+3)+'px P';g.textAlign='center';g.direction=he?'rtl':'ltr';const [x,y]=p.split(' ');g.fillText(he?'פתוח':'OPEN',+x,+y);continue}
const q=new Path2D(p);if(w>0){g.lineWidth=w;g.stroke(q)}else g.fill(q)}
if(any){const b=await new Promise(r=>c.toBlob(r));const a=document.createElement('a');out[key+L]=URL.createObjectURL(b);a.href=out[key+L];a.id=key+'_'+L;document.body.append(a)}}}document.title='done'}
go()</script>'''%(W*Q/140.0,W*Q,H*Q)
open('bake.html','w').write(html)
open('bake.mjs','w').write('''import {createRequire} from 'module';import fs from 'fs';const r=createRequire('/opt/node22/lib/node_modules/');const {chromium}=r('playwright');
const b=await chromium.launch({args:['--allow-file-access-from-files']});const p=await b.newPage();p.on('console',m=>console.log(m.text()));p.on('pageerror',e=>console.log(e.message));
await p.goto('file://'+process.cwd()+'/bake.html');await p.waitForFunction(()=>document.title=='done');
const l=await p.evaluate(async()=>{const o=[];for(const a of document.querySelectorAll('a')){const b=await (await fetch(a.href)).blob();const d=await new Promise(r=>{const f=new FileReader();f.onload=()=>r(f.result);f.readAsDataURL(b)});o.push([a.id,d.split(',')[1]])}return o});
fs.mkdirSync('raw',{recursive:true});for(const [n,d] of l)fs.writeFileSync('raw/'+n+'.png',Buffer.from(d,'base64'));await b.close();''')
subprocess.run('rm -rf raw; node bake.mjs',shell=True,check=True)
os.makedirs('gobo',exist_ok=True)
pu=W*Q/140.0
def sdf(m):
    d=np.where(m>.5,-(nd.distance_transform_edt(m>.5)-.5),nd.distance_transform_edt(m<=.5)-.5)/pu
    return d.reshape(H,Q,W,Q).mean((1,3)) # <0 inside
enc=lambda d:np.clip(np.round((.5-d/(2*RNG))*255),0,255).astype(np.uint8)
for n in sorted({f.rsplit('_',1)[0] for f in os.listdir('raw')}):
    a=np.asarray(Image.open(f'raw/{n}_0.png').convert('RGB')).astype(float)/255
    R=enc(sdf(a[...,0]));G=np.zeros((H,W),np.uint8)
    if os.path.exists(f'raw/{n}_1.png'): G=enc(sdf(np.asarray(Image.open(f'raw/{n}_1.png').convert('L'))/255.))
    B=np.zeros((H,W),np.uint8)
    if n in('KIDS','SEASONAL'):
        s=a[Q//2::Q,Q//2::Q]; m=s[...,0]>.5; i=nd.distance_transform_edt(~m,return_distances=False,return_indices=True)
        g=s[...,1][i[0],i[1]]; B=(np.round(g*2)*127).astype(np.uint8)
    Image.fromarray(np.dstack([R,G,B])).save(f'gobo/{n}.png',optimize=True)
print({f:os.path.getsize('gobo/'+f)//1024 for f in sorted(os.listdir('gobo'))})
# noise: four independent fields of random values, tiled
rng=np.random.default_rng(41);Image.fromarray(rng.integers(0,256,(128,128,3),dtype=np.uint8)).save('gobo/NOISE.png')
