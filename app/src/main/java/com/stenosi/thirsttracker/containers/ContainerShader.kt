package com.stenosi.thirsttracker.containers

// Shader dei recipienti, approvato sul design "Recipienti 3D": ray marching di un solido
// di rotazione, con vetro o plastica, acqua che rifrange ed etichette inventate.
// Le misure sono in centimetri.
internal const val CONTAINER_SHADER = """#version 300 es
precision highp float;
out vec4 fragColor;
uniform vec2 uRes;uniform float uTime,uAlpha;uniform int uType;
uniform float uR,uYn,uYc,uH,uRn,uCapR,uPetal,uBase,uWall,uInB,uTop,uLevel,uViewH,uTargetY,uEl,uFloor,uLabStyle;
uniform mat3 uWo,uOw;uniform vec3 uPiv,uN,uCap,uAcc,uLabBg;uniform vec2 uLab;
const float PI=3.14159265;
float gr(float y,float ph,float c,float d,float w,float a,float f){float yy=y-c-a*sin(f*ph);return d*exp(-yy*yy/(w*w));}
float sh(float y,float y0,float R,float e){float t=clamp((y-y0)/(uYn-y0),0.,1.);return uRn+(R-uRn)*(1.-pow(t,e));}
float body(float y,float ph){
 if(uType==1){
  if(y<.9)return 2.6+.7*sqrt(smoothstep(0.,.9,y));
  if(y<9.9)return 3.3;
  if(y<10.95){float t=(y-9.9)/1.05;return 2.68+.62*(.5+.5*cos(PI*t));}
  return 2.74-.06*smoothstep(11.3,11.5,y);
 }
 float r;
 if(uType==5){r=5.2;
  r-=.45*smoothstep(14.,15.5,y)*(1.-smoothstep(18.,19.5,y));
  r-=gr(y,ph,15.3,.22,.35,.5,2.)+gr(y,ph,16.8,.22,.35,.5,2.)+gr(y,ph,18.3,.22,.35,.5,2.);
  if(y>19.5){float t=(y-19.5)/(uYn-19.5);r=sh(y,19.5,5.2,1.5)-(gr(y,ph,21.6,.24,.4,.6,2.)+gr(y,ph,23.8,.2,.4,.6,2.)+gr(y,ph,26.,.15,.4,.5,2.))*(1.-t);}
 }else if(uType==4){r=4.5;
  r-=gr(y,ph,3.6,.55,.5,.35,3.)+gr(y,ph,6.4,.55,.5,.35,3.)+gr(y,ph,9.2,.55,.5,.35,3.)+gr(y,ph,11.8,.45,.45,.3,3.)+gr(y,ph,21.,.5,.5,.35,3.);
  if(y>22.5){float t=(y-22.5)/(uYn-22.5);r=sh(y,22.5,4.5,1.3)-(gr(y,ph,24.6,.3,.45,.4,3.)+gr(y,ph,26.8,.22,.45,.4,3.))*(1.-t);}
 }else if(uType==3){r=3.9-gr(y,ph,1.7,.07,.12,0.,0.);
  if(y>21.){float t=(y-21.)/(uYn-21.);r=uRn+(3.9-uRn)*(1.-t)+.3*sin(PI*t)*(1.-t);}
 }else{r=3.4;
  r-=.5*smoothstep(8.4,9.6,y)*(1.-smoothstep(10.8,12.,y));
  r-=gr(y,ph,9.5,.16,.3,.35,2.)+gr(y,ph,10.3,.16,.3,.35,2.)+gr(y,ph,11.1,.16,.3,.35,2.);
  if(y>13.8){float t=(y-13.8)/(uYn-13.8);r=sh(y,13.8,3.4,1.9)-(gr(y,ph,15.2,.24,.35,.5,2.)+gr(y,ph,16.6,.2,.35,.5,2.)+gr(y,ph,17.9,.14,.3,.4,2.))*(1.-t);}
 }
 return r;}
float prof(float y,float ph){
 if(uType==0){float r=3.+.8*y/uH;r-=.12*(1.-smoothstep(0.,.25,y));return r;}
 if(uType==1)return body(y,ph);
 float r;
 if(y<uYn)r=body(y,ph);
 else if(y<uYc){r=uRn;if(y>uYn+.25&&y<uYn+.5)r=uRn+.45;}
 else{r=uCapR+.03*cos(36.*ph);r-=.12*(1.-smoothstep(0.,.18,uH-y));}
 float b=clamp(y/uBase,0.,1.);
 r*=mix(.62,1.,sqrt(b));
 r*=1.-uPetal*(1.-b)*(.5-.5*cos(5.*ph));
 return r;}
float sdO(vec3 p){float r=prof(clamp(p.y,0.,uH),atan(p.z,p.x));return max((length(p.xz)-r)*.7,max(-p.y,p.y-uH));}
float sdI(vec3 p){float r=prof(clamp(p.y,0.,uH),atan(p.z,p.x))-uWall;return max((length(p.xz)-r)*.7,max(uInB-p.y,p.y-uTop));}
float sdW(vec3 p){float pl=dot(p-vec3(0.,uLevel,0.),uN)+.035*sin(p.x*1.3+uTime*1.7)*sin(p.z*1.1+uTime*1.3);return max(sdI(p),pl);}
vec3 nO(vec3 p){vec2 e=vec2(.01,0.);return normalize(vec3(sdO(p+e.xyy)-sdO(p-e.xyy),sdO(p+e.yxy)-sdO(p-e.yxy),sdO(p+e.yyx)-sdO(p-e.yyx)));}
vec3 nW(vec3 p){vec2 e=vec2(.01,0.);return normalize(vec3(sdW(p+e.xyy)-sdW(p-e.xyy),sdW(p+e.yxy)-sdW(p-e.yxy),sdW(p+e.yyx)-sdW(p-e.yyx)));}
vec3 bgDir(vec3 d){float az=atan(d.x,-d.z);
 vec3 c=mix(vec3(.015,.045,.085),vec3(.045,.115,.19),clamp(.5+d.y*2.2,0.,1.));
 c+=vec3(.05,.08,.11)*exp(-pow((az+.085)*55.,2.));c+=vec3(.03,.05,.07)*exp(-pow((az-.095)*110.,2.));return c;}
vec3 scene(vec3 ro,vec3 rd){
 if(uAlpha>.5)return vec3(0.);
 if(uFloor>.5&&rd.y<0.){float t=-ro.y/rd.y;vec3 h=ro+rd*t;float l=length(h.xz);
  float s=smoothstep(uR*.5,uR*2.2,l);vec3 f=mix(vec3(.004,.015,.03),vec3(.035,.09,.14),s);
  return mix(f,bgDir(rd),smoothstep(10.,40.,l));}
 return bgDir(rd);}
vec3 env(vec3 d){float a=atan(d.x,d.z);
 vec3 c=mix(vec3(.02,.05,.09),vec3(.1,.18,.26),clamp(d.y*.7+.4,0.,1.));
 float v=smoothstep(-.35,-.1,d.y)*(1.-smoothstep(.6,.9,d.y));
 c+=vec3(1.6,1.75,1.85)*exp(-pow((a+.75)/.12,2.))*v;
 c+=vec3(.9,1.1,1.25)*exp(-pow((a-1.)/.07,2.))*v;
 c+=vec3(.5,.75,.9)*exp(-pow((abs(a)-2.6)/.15,2.))*v;
 c+=vec3(.45)*smoothstep(.85,.98,d.y);return c;}
float fres(vec3 n,vec3 v,float f0){return f0+(1.-f0)*pow(1.-clamp(abs(dot(n,v)),0.,1.),5.);}
float hash(vec2 p){return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453);}
void main(){
 vec2 uv=(gl_FragCoord.xy-.5*uRes)/uRes.y;float fov=.42;float dist=uViewH/fov;
 vec3 ta=vec3(0.,uTargetY,0.);vec3 ro=ta+dist*vec3(0.,sin(uEl),cos(uEl));
 vec3 ww=normalize(ta-ro),uu=normalize(cross(ww,vec3(0.,1.,0.))),vv=cross(uu,ww);
 vec3 rd=normalize(uv.x*fov*uu+uv.y*fov*vv+ww);
 vec3 col=scene(ro,rd);float cov=uAlpha>.5?0.:1.;
 vec3 o=uWo*(ro-uPiv)+uPiv,d=uWo*rd;
 float t=dist*.6;bool hit=false;
 for(int i=0;i<140;i++){float h=sdO(o+d*t);if(h<.004){hit=true;break;}t+=h;if(t>dist*1.6)break;}
 if(hit){
  vec3 p=o+d*t,n=nO(p),v=-d;float y=p.y,ph=atan(p.z,p.x),qx=length(p.xz);
  vec3 L1=uWo*normalize(vec3(-.6,.6,.8));vec3 hv=normalize(L1+v);
  float F=fres(n,v,.04),dif=max(dot(n,L1),0.);vec3 rf=env(uOw*reflect(d,n));
  if(uType==1){
   float sp=pow(max(dot(n,hv),0.),70.);
   vec3 c;
   if(y>uH-.03&&qx<2.6){
    vec2 l=p.xz;c=vec3(.7,.72,.75);
    float tab=length(max(abs(l-vec2(0.,.45))-vec2(.32,.62),0.))-.28;
    if(tab<0.)c=vec3(.86,.87,.89);
    if(length((l-vec2(0.,-1.3))*vec2(1.,1.7))<.55)c=vec3(.07);
    if(abs(qx-2.45)<.09)c*=.65;
    col=c*(.3+.5*dif)+rf*.4*c+vec3(1.)*sp*.6;
   }else if(y<.95||y>9.85){c=vec3(.76,.78,.81);col=c*(.22+.35*dif)+rf*.75*c+vec3(1.)*sp;}
   else{
    float w=(y-.95)/8.9,u=ph/(2.*PI)+.5;
    c=mix(vec3(1.,.7,.42),vec3(.93,.38,.28),w);
    float wave=.3+.05*sin(ph*2.+1.);
    if(w<wave-.03)c=mix(vec3(.98,.55,.35),vec3(.9,.36,.3),w*2.);
    if(abs(w-wave)<.03)c=vec3(1.,.95,.86);
    float fu=fract(u*2.+.1);
    if(w>.56&&w<.72&&fu>.25&&fu<.75)c=vec3(1.,.97,.92);
    if(w>.49&&w<.52&&fu>.33&&fu<.67)c=vec3(1.,.9,.8);
    float pc=length(vec2((fu-.5)*2.4,(w-.83)*4.));if(pc<.3)c=mix(vec3(1.,.82,.5),vec3(.98,.5,.32),pc/.3);
    col=c*(.3+.65*dif)+rf*.3+vec3(1.)*sp*.8;
    float lv=dot(p-vec3(0.,uLevel,0.),uN)+.08*sin(ph*7.+1.3)+.05*sin(ph*13.);
    if(lv<0.){
     float e=smoothstep(0.,-.35,lv),u2=ph/(2.*PI)+.5;
     col=mix(col,col*.8+vec3(.09,.11,.13),.55*e);
     vec2 g=vec2(u2*220.,y*10.6);vec2 id=floor(g);float h=hash(id);vec2 f=fract(g)-.5-(vec2(fract(h*5.3),fract(h*9.1))-.5)*.5;
     col+=vec3(.5,.55,.6)*smoothstep(.22,.1,length(f))*step(.35,h)*e*(.3+.7*dif);
     for(int k=0;k<2;k++){
      float sc=k==0?26.:48.;
      vec2 G=vec2(u2*sc,y*sc/20.7);vec2 I=floor(G);float H=hash(I+float(k)*17.);
      vec2 off=(vec2(fract(H*7.1),fract(H*3.7))-.5)*.5;vec2 q=fract(G)-.5-off;
      float sz=(k==0?.18:.14)+.16*fract(H*13.);
      if(H>.25){
       vec2 qq=q/sz;qq.y*=k==0?.85:1.;float r2=dot(qq,qq);
       if(H>.88&&abs(q.x)<sz*.35&&q.y>0.&&q.y<.48)col=mix(col,col*.7+vec3(.02,.03,.04),.6*e);
       if(r2<1.){
        float rim=smoothstep(.45,1.,r2);
        vec3 dc=col*1.12+vec3(.03);
        dc=mix(dc,col*.45,rim*.8);
        vec2 a1=qq-vec2(-.35,.4),a2=qq-vec2(.3,-.45);
        dc+=vec3(1.)*exp(-dot(a1,a1)*14.)*(.5+.5*dif);
        dc+=vec3(.6)*exp(-dot(a2,a2)*30.)*.35;
        col=mix(col,dc,e);
       }
      }
     }
    }
   }
   cov=1.;
  }else if(uType>0&&y>uYc-.02){
   col=uCap*(dif*.8+.22)+vec3(1.)*pow(max(dot(n,hv),0.),50.)*.5+rf*F*.6;cov=1.;
  }else if(uType>1&&uLabStyle<.5&&y>uLab.x&&y<uLab.y){
   float u=ph/(2.*PI)+.5,w=(y-uLab.x)/(uLab.y-uLab.x);
   vec3 lc=uLabBg;
   float wave=.35+.07*sin(ph*3.+1.)+.03*sin(ph*7.);
   if(w<wave)lc=mix(uAcc,uAcc*.6,clamp((wave-w)*1.6,0.,1.));
   if(abs(w-wave)<.03)lc=vec3(.95,.98,1.);
   float fu=fract(u*2.+.1);
   if(w>.6&&w<.78&&fu>.28&&fu<.72)lc=vec3(.97,.98,1.);
   if(w>.52&&w<.56&&fu>.35&&fu<.65)lc=mix(lc,uAcc,.8);
   float ci=length(vec2((fu-.5)*2.6,(w-.88)*6.));if(abs(ci-.35)<.06)lc=vec3(.97,.98,1.);
   if(w<.03||w>.97)lc*=.85;
   col=lc*(.32+.75*dif)+vec3(1.)*pow(max(dot(n,hv),0.),90.)*.5+rf*F*.5;cov=1.;
  }else{
   bool open=uType==0&&y>uH-.06&&qx<prof(uH,0.)-uWall;
   bool rim=uType==0&&y>uH-.06&&!open;
   if(open)F=0.;
   float s=.05;for(int i=0;i<70;i++){float h=sdO(p+d*s);if(h>.002)break;s+=max(-h,.03);}
   vec3 pe=p+d*s,ne=nO(pe);
   float sw=0.;bool wh=false;
   if(uLevel>uInB)for(int i=0;i<70;i++){if(sw>s)break;float h=sdW(p+d*sw);if(h<.004){wh=true;break;}sw+=max(h,.02);}
   vec3 T=vec3(1.),add=vec3(0.),dir=d,pos=pe;
   if(wh){
    vec3 pw=p+d*sw,nw=nW(pw);float Fw=fres(nw,d,.02);
    vec3 rw=refract(d,nw,.75);if(dot(rw,rw)<.01)rw=reflect(d,nw);
    float th=.05;for(int i=0;i<50;i++){float h=sdW(pw+rw*th);if(h>.002)break;th+=max(-h,.04);}
    vec3 px=pw+rw*th,nx=nW(px);vec3 rx=refract(rw,-nx,1.33);if(dot(rx,rx)<.01)rx=reflect(rw,-nx);
    T=exp(-th*vec3(.16,.055,.03));
    add=vec3(.07,.52,.8)*(1.-T.g)*.9+env(uOw*reflect(d,nw))*Fw*.8+vec3(.9,1.,1.)*pow(max(dot(nw,normalize(L1-d)),0.),140.)*.7;
    if(uAlpha>.5)add+=vec3(.1,.45,.8)*(1.-T.g)*1.3;
    float s2=.03;for(int i=0;i<44;i++){float h=sdO(px+rx*s2);if(h>.002)break;s2+=max(-h,.03);}
    pos=px+rx*s2;ne=nO(pos);dir=rx;
   }
   vec3 behind=scene(uOw*(pos-uPiv)+uPiv,uOw*dir);
   float Fb=fres(ne,dir,.04);behind=mix(behind,env(uOw*reflect(dir,-ne)),Fb*.55);
   vec3 tint=uType==0?vec3(.9,.97,.95):vec3(.95,.975,1.);
   col=mix(behind*T*tint+add,rf,F);
   if(!open)col+=vec3(1.)*pow(max(dot(n,hv),0.),220.)*1.2;
   if(uType==0){float e=pow(1.-abs(dot(n,v)),2.);col=mix(col,col*vec3(.72,.95,.9),e*.5);}
   float pm=0.;
   if(uLabStyle>.5&&y>uLab.x&&y<uLab.y){
    float u=ph/(2.*PI)+.5,w=(y-uLab.x)/(uLab.y-uLab.x),fu=fract(u*2.+.1);
    if(fu>.22&&fu<.78){
     if(w>.42&&w<.56&&fu>.27&&fu<.73)pm=step(.5,fract(fu*14.))*.15+.85;
     if(w>.36&&w<.39&&fu>.34&&fu<.66)pm=.9;
     float ci=length(vec2((fu-.5)*3.,(w-.72)*5.));if(abs(ci-.4)<.03||ci<.12)pm=.9;
     if(abs(w-.2)<.008||abs(w-.25)<.008||abs(w-.29)<.008)pm=step(.4,fract(fu*30.))*.8;
     if(abs(w-.62)<.005||abs(w-.86)<.005)pm=.6;
    }
    col=mix(col,uAcc*(.35+.7*dif),pm);
   }
   if(uAlpha>.5)cov=clamp(.14+F*1.5+(wh?.6:0.)+(rim?.6:0.)+pm,0.,1.);
   if(rim)col=vec3(.7,.88,.9)*(.55+.45*max(dot(vec3(0.,1.,0.),uWo*vec3(0.,1.,0.)),0.))+rf*.3;
  }
 }
 col=pow(clamp(col,0.,1.),vec3(.95));cov=max(cov,max(col.r,max(col.g,col.b)));
 fragColor=vec4(col,cov);
}"""
