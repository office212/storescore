package com.storescore.app.ui.visual

import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color

/**
 * The light on the wall as a graphics program, for Android 13 and later. [LightPainter] is the same arithmetic in Kotlin; LightTest holds the two
 * together. All lengths are in shop-window widths, so the picture is the same on every screen.
 */
internal object LightProgram {
    private const val HEAD = """
uniform float2 R;uniform float U,T,F,Bass,Mid,High,S,Day,Dust,Zoom,Flip,Cy,Tilt,Spread,Across;uniform float2 Calm;uniform float3 cS,cL,cG,cW;uniform shader tn;uniform shader tg;
float3 noi(float2 p){float2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return tn.eval(i+f+.5).rgb;}
float3 gob(float2 q){return tg.eval(float2((q.x/1.4+.5)*448.,(q.y/1.6+.5)*512.)).rgb;}
"""
    private const val BODY = """
float sm(float a,float b,float x){float t=clamp((x-a)/(b-a),0.,1.);return t*t*(3.-2.*t);}
float so(float d,float b){return clamp(.5-d/(2.*b),0.,1.);}
float2 turn(float2 p,float a){float s=sin(a),c=cos(a);return float2(c*p.x-s*p.y,s*p.x+c*p.y);}
float4 light(float2 frag){
 float2 p=frag/U;float wu=R.x/U,hu=R.y/U;
 if(Flip>.5)p.x=wu-p.x;
 float2 c=float2(wu-Across,Cy);
 float2 src=c+float2(.66,-.78);
 float2 v=p-src;float dist=length(v);
 float3 n1=noi(p*1.7+float2(T*.021+S*7.,-T*.016));float3 n2=noi(p*4.3+float2(-T*.03,T*.024)+S*3.);
 float2 air=n1.xy*.65+n2.xy*.35-.5;float flow=n1.z*.65+n2.z*.35;
 float2 q=p-c;float along=dot(q,float2(-.646,.763));
 q=turn(q,Tilt+.012*sin(T*.07));q.x+=q.y*.20;q/=(1.+.34*along)*Zoom;q+=air*(.012+.020*Mid);if(K==1&&Flip>.5)q.x=-q.x;
 float far=clamp((dist-.35)/1.35,0.,1.);
 float b=(.0030+(Day>.5?.017:.036)*far*far)/Zoom;
 float3 g=gob(q);float d0=(.5-g.x)*.16;
 float sway=(sin(T*.31+S)+.5*sin(T*.47+1.))*.012;
 float2 q2=q+float2(sway*(K==13?1.6:1.)*(.4-q.y),sway*.35)+air*.012;
 float d1=(.5-gob(q2).y)*.16;
 float m=so(d0,b);
 float ghost=so((.5-gob(q+float2(.020,-.014)*(.5+far)).x)*.16,b*2.2+.006);
 float shade=so(d1,b*1.5+.004);
 float k=1.;
 if(K==2){
  float2 u=q*5.2+S*2.;float3 w0=noi(u*.9+float2(T*.09,-T*.06));u+=(w0.xy-.5)*2.6;
  float3 w1=noi(u*1.25+float2(-T*.10,T*.07));float3 w2=noi(u*2.1+float2(T*.12,T*.05)+7.);
  float r1=1.-abs(w1.x-w1.y)*(3.6-1.7*far);float r2=1.-abs(w2.x-w2.y)*(3.0-1.4*far);
  float e=7.-4.5*far;k=pow(max(r1,0.),e)+.55*pow(max(r2,0.),e);k=clamp(k*(.55+.8*w0.z)+.10,0.,1.15);ghost=k*.7;}
 if(K==10){float x=(q.x-sign(q.x)*q.y*.16)*52.;float f=.5+.5*sin(x+2.2*sin(q.y*2.+x*.21)+air.x*2.);float hem=sm(.62,.0,abs(q.y+.05));k=max(m,f*f*.30*hem*sm(.72,.35,abs(q.x)));m=1.;ghost=max(ghost,k);}
 if(K==12){float a=.5+.5*sin(q.x*62.);float e=.5+.5*sin(q.x*56.+q.y*7.+T*.10+air.x*3.);k=sm(.30-b*3.,.52+b*3.,a*e);ghost=k;}
 m*=k*(1.-shade*.93);ghost*=1.-shade*.9;
 float env=sm(1.02*Spread,.30*Spread,length((p-c)*float2(1.05,.86)));
 float calm=1.-(1.-sm(Calm.x-.02,Calm.x+.20,p.y))*.80;
 calm*=1.-sm(Calm.y-.42,Calm.y+.05,p.y)*.90;
 env*=calm;
 float pool=sm(1.35+.25*Bass,.0,length((p-c)*float2(.95,.78)))*(.55+.45*flow);
 float3 lit=mix(cL,cG,sm(.25,1.45,dist+(flow-.5)*.7));
 if(K==5||K==15){lit=g.z<.25?cL:(g.z<.75?cG:mix(cL,cG,.5));if(K==5&&g.z>.75)lit=cW*.35+float3(.62,.66,.62);}
 float a=clamp(m*env,0.,1.);float gh=clamp(ghost*env,0.,1.);
 float2 dir=v/max(dist,.001);float side=dir.x*.763+dir.y*.646;
 float ray=noi(float2(side*11.+S,T*.05)).x*.55+noi(float2(side*29.,3.+T*.06)).y*.45;
 float beam=sm(.56,.05,abs(side-.02))*exp(-dist*.95)*(.35+1.1*ray)*calm;
 float3 col;
 if(Day<.5){
  float3 wall=mix(cS*.62,cS,sm(1.7,.3,dist));
  wall=mix(wall,cW,clamp(pool*(.62+.55*Bass),0.,1.));
  wall=mix(wall,cS*.55,sm(.55*hu,hu,p.y)*(Calm.y>3.?.35:.8));
  col=wall+cG*gh*.13+cL*max(gh-a,0.)*.05;
  col=mix(col,lit*(1.06-.22*far),a*(.95-.12*far));
  col+=cG*.10*a*(1.-a)*4.*(.3+far);
  col+=mix(cL,cG,.45)*beam*(.42+.25*Mid);
  col+=cG*pool*calm*.05;
 }else{
  float low=1.-calm;
  float3 wall=mix(cS,mix(cS,cW,.26),clamp(pool*(.55+.45*Bass),0.,1.));
  wall=mix(wall,cS*.90,sm(1.15,.25,dist)*.55);
  wall=mix(wall,cW,clamp(max(low*1.05,Calm.y>3.?0.:sm(.40*hu,.85*hu,p.y)),0.,1.));
  col=mix(wall,cW,max(gh-a,0.)*.22);
  float3 sun=(K==5||K==15)?lit:mix(cL,mix(cL,cG,.38),sm(.75,1.7,dist));
  sun=mix(sun,mix(cW,float3(1.),.5),clamp(low*1.1,0.,1.));
  col=mix(col,sun,a);
  col=mix(col,cG,(1.-low)*a*(1.-a)*4.*(.26+.12*far)*((K==5||K==15)?0.:1.));
  col=mix(col,float3(1.),clamp(beam*.30,0.,.5));
 }
 float3 pl=noi(p*31.);float3 pl2=noi(p*230.);
 col*=1.+(pl.x*.6+pl2.y*.4-.5)*(Day>.5?.022:.075);
 for(int l=0;l<3;l++){float z=float(l);float s=.060+.045*z;float2 u=p/s+float2(F*(.05+.03*z)+z*9.3,-F*(.08+.02*z))+air*1.3;float2 i=floor(u);
  float3 h=noi(i+.5+z*31.);float r=h.x;float2 o=h.yz*.6+.2;float dd=length(fract(u)-o)*s;float r2=fract(r*17.3);float sz=.0011+.0034*r2*r2*(1.+z*.45);
  float tw=.55+.45*sin(T*.6+r*60.);float gl=sm(sz*1.8,sz*.15,dd)*step(.50,r)*tw;float inb=clamp(beam*2.2+env*.35*(.3+.7*a),0.,1.);
  col=mix(col,Day>.5?float3(1.):mix(cL,float3(1.),.35),clamp(gl*Dust*(.10+inb)*(.45+.75*High),0.,1.));}
 return float4(clamp(col+(noi(frag*.77).x-.5)*.012,0.,1.),1.);
}
"""

    /** The program with the parts of other windows left out, which keeps it small for weak phones. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun compile(kind: Int) = RuntimeShader("const int K=$kind;" + HEAD + BODY + "half4 main(float2 p){return half4(light(p));}")

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun set(s: RuntimeShader, v: LightView, width: Float, height: Float) {
        s.setFloatUniform("R", width, height); s.setFloatUniform("U", v.unit(width, height))
        s.setFloatUniform("T", v.time); s.setFloatUniform("F", v.flow)
        s.setFloatUniform("Bass", v.bass); s.setFloatUniform("Mid", v.mid); s.setFloatUniform("High", v.high)
        s.setFloatUniform("S", v.seed); s.setFloatUniform("Day", if (v.day) 1f else 0f); s.setFloatUniform("Dust", v.dust)
        s.setFloatUniform("Zoom", v.zoom); s.setFloatUniform("Flip", if (v.flip) 1f else 0f); s.setFloatUniform("Cy", v.centre); s.setFloatUniform("Tilt", v.tilt)
        s.setFloatUniform("Spread", v.spread); s.setFloatUniform("Across", v.across); s.setFloatUniform("Calm", v.calmTop, v.calmBottom)
        val p = v.palette
        colour(s, "cS", p.shade); colour(s, "cL", p.light); colour(s, "cG", p.glow); colour(s, "cW", p.bounce)
        s.setInputBuffer("tn", LightTextures.noiseShader); s.setInputBuffer("tg", LightTextures.windowShader(v))
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun colour(s: RuntimeShader, name: String, c: Color) = s.setFloatUniform(name, c.red, c.green, c.blue)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun buffer(b: android.graphics.Bitmap, tile: Shader.TileMode) = BitmapShader(b, tile, tile).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
}
