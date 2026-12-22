"""spectrogram sheet: files side by side, each cut to d seconds.  sheet.py out.png d maxHz files..."""
import sys; import numpy as np, soundfile as sf, matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
from scipy.signal import stft
o,d,m=sys.argv[1],float(sys.argv[2]),float(sys.argv[3]); fs=sys.argv[4:]; c=6; r=-(-len(fs)//c); fig,ax=plt.subplots(r,c,figsize=(20,3.1*r),squeeze=False)
for a,f in zip(ax.flat,fs):
    x,s=sf.read(f,always_2d=True); x=x.mean(1)[:int(d*s)]; F,T,Z=stft(x,s,nperseg=2048,noverlap=1536); Z=20*np.log10(abs(Z)+1e-7); k=F<m
    a.pcolormesh(T,F[k],Z[k],vmin=Z.max()-75,vmax=Z.max(),cmap='magma',shading='auto'); a.set_title(f.split('/')[-1],fontsize=8); a.tick_params(labelsize=6)
for a in ax.flat[len(fs):]: a.axis('off')
plt.tight_layout(); plt.savefig(o,dpi=60)
