#include <math.h>
/* adds one partial: level a, quick+slow decay, 64-sample frames of amplitude am and phase ph (linear between) */
void osc(double*out,int n,double a,double w,double k1,double k2,double rise,const double*am,const double*ph,int nf){
  double e1=.62,e2=.38,d1=exp(-k1),d2=exp(-k2);
  for(int i=0,f=0;i<n;f++){
    int g=f<nf-1?f:nf-1,h=f+1<nf?f+1:nf-1; double A=am[g],dA=(am[h]-A)/64,p=ph[g]+w*(double)i,dp=(ph[h]-ph[g])/64+w,c=cos(p),s=sin(p),cd=cos(dp),sd=sin(dp);
    for(int j=0;j<64&&i<n;j++,i++){ double r=i<200?(i+8.8)/rise:1; if(r>1)r=1; out[i]+=a*(e1+e2)*A*r*c; double t=c*cd-s*sd; s=s*cd+c*sd; c=t; A+=dA; e1*=d1; e2*=d2; } } }
