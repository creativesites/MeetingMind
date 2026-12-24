'use strict';
// A small hand-written WebGL world: no engine, so every effect here can be rebuilt with OpenGL ES on Android.
const $=id=>document.getElementById(id), stage=$('stage'), cv=$('gl'), lc=$('lines'), L=lc.getContext('2d');
const gl=cv.getContext('webgl',{antialias:true,alpha:false});
if(!gl){$('fail').style.display='grid';throw new Error('no webgl');}
const REDUCED=matchMedia('(prefers-reduced-motion: reduce)').matches;
const PI=Math.PI,TAU=PI*2,sin=Math.sin,cos=Math.cos,abs=Math.abs,min=Math.min,max=Math.max,hyp=Math.hypot;
const clamp=(v,a,b)=>v<a?a:v>b?b:v, lerp=(a,b,t)=>a+(b-a)*t, ease=t=>t*t*(3-2*t);
const mix3=(a,b,t)=>[lerp(a[0],b[0],t),lerp(a[1],b[1],t),lerp(a[2],b[2],t)];
const hex=h=>[1,3,5].map(i=>parseInt(h.slice(i,i+2),16)/255);
let seed=7;const rnd=(a=0,b=1)=>{seed=(seed*16807)%2147483647;return a+(b-a)*(seed/2147483647);};

/* ---------- maths ---------- */
function mul(a,b){const o=new Float32Array(16);for(let c=0;c<4;c++)for(let r=0;r<4;r++)o[c*4+r]=a[r]*b[c*4]+a[4+r]*b[c*4+1]+a[8+r]*b[c*4+2]+a[12+r]*b[c*4+3];return o;}
const I=()=>new Float32Array([1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]);
function M(p,x=0,y=0,z=0,rx=0,ry=0,rz=0,sx=1,sy=sx,sz=sx){
  const cx=cos(rx),X=sin(rx),cy=cos(ry),Y=sin(ry),cz=cos(rz),Z=sin(rz);
  const m=new Float32Array([(cy*cz+Y*X*Z)*sx,cx*Z*sx,(-Y*cz+cy*X*Z)*sx,0,(-cy*Z+Y*X*cz)*sy,cx*cz*sy,(Y*Z+cy*X*cz)*sy,0,Y*cx*sz,-X*sz,cy*cx*sz,0,x,y,z,1]);
  return p?mul(p,m):m;}
function nmat(m){const a=m[0],b=m[1],c=m[2],d=m[4],e=m[5],f=m[6],g=m[8],h=m[9],i=m[10];
  const A=e*i-f*h,B=f*g-d*i,C=d*h-e*g,det=a*A+b*B+c*C||1;
  return new Float32Array([A/det,B/det,C/det,(c*h-b*i)/det,(a*i-c*g)/det,(b*g-a*h)/det,(b*f-c*e)/det,(c*d-a*f)/det,(a*e-b*d)/det]);}
function persp(fov,asp,n,f){const t=1/Math.tan(fov/2);return new Float32Array([t/asp,0,0,0,0,t,0,0,0,0,(f+n)/(n-f),-1,0,0,2*f*n/(n-f),0]);}
function ortho(s,n,f){return new Float32Array([1/s,0,0,0,0,1/s,0,0,0,0,-2/(f-n),0,0,0,-(f+n)/(f-n),1]);}
const sub=(a,b)=>[a[0]-b[0],a[1]-b[1],a[2]-b[2]],add=(a,b,k=1)=>[a[0]+b[0]*k,a[1]+b[1]*k,a[2]+b[2]*k];
const norm=a=>{const l=hyp(...a)||1;return [a[0]/l,a[1]/l,a[2]/l];};
const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
function lookAt(e,c){const z=norm(sub(e,c)),x=norm(cross([0,1,0],z)),y=cross(z,x);
  return new Float32Array([x[0],y[0],z[0],0,x[1],y[1],z[1],0,x[2],y[2],z[2],0,-dot(x,e),-dot(y,e),-dot(z,e),1]);}

/* ---------- shaders ---------- */
function prog(vs,fs){const p=gl.createProgram();for(const[t,s]of[[gl.VERTEX_SHADER,vs],[gl.FRAGMENT_SHADER,'precision highp float;\n'+fs]]){const h=gl.createShader(t);gl.shaderSource(h,s);gl.compileShader(h);if(!gl.getShaderParameter(h,gl.COMPILE_STATUS))throw new Error(gl.getShaderInfoLog(h)+s);gl.attachShader(p,h);}
  ['aP','aN','aC','aS'].forEach((n,i)=>gl.bindAttribLocation(p,i,n));gl.linkProgram(p);if(!gl.getProgramParameter(p,gl.LINK_STATUS))throw new Error(gl.getProgramInfoLog(p));
  const u={};for(let i=0;i<gl.getProgramParameter(p,gl.ACTIVE_UNIFORMS);i++){const n=gl.getActiveUniform(p,i).name.replace('[0]','');u[n]=gl.getUniformLocation(p,n);}return {p,u};}
const WIND=`uniform float uT,uWind;uniform vec3 uFoot;vec4 world(){vec4 w=uM*vec4(aP,1.);if(uWind>0.&&w.y-uFoot.y<.75){vec2 q=w.xz-uFoot.xz;float r=length(q);float k=smoothstep(.85,.12,r)*min(1.,uWind*aS*22.);w.xz+=q/(r+.02)*k*.3;w.y-=k*.13;}float g=sin(uT*1.7+w.x*1.3+w.z*.7)+.5*sin(uT*3.1+w.x*2.7);w.x+=g*uWind*aS;w.z+=g*uWind*aS*.4;return w;}`;
const LIT=prog(`attribute vec3 aP,aN,aC;attribute float aS;uniform mat4 uM,uVP,uLVP;uniform mat3 uNm;${WIND}
varying vec3 vN,vW,vC;varying vec4 vL;void main(){vec4 w=world();vW=w.xyz;vN=uNm*aN;vC=aC;vL=uLVP*w;gl_Position=uVP*w;}`,
`varying vec3 vN,vW,vC;varying vec4 vL;uniform vec3 uCol,uEye,uSun,uSunC,uSky,uGnd,uLP,uLC,uFog,uRimC;uniform vec2 uFogR;uniform float uEm,uA,uRim,uGloss,uRecv;uniform sampler2D uSh;
float unpack(vec4 c){return dot(c,vec4(1.,1./255.,1./65025.,1./16581375.));}
void main(){vec3 n=normalize(vN);if(!gl_FrontFacing)n=-n;vec3 v=normalize(uEye-vW);vec3 base=uCol*vC;
 float sh=1.;if(uRecv>.5){vec3 p=vL.xyz/vL.w*.5+.5;if(p.x>0.&&p.x<1.&&p.y>0.&&p.y<1.){sh=0.;for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)sh+=step(p.z-.004,unpack(texture2D(uSh,p.xy+vec2(i,j)*1.4/1024.)));sh/=9.;}}
 float d=smoothstep(-.25,.85,dot(n,uSun));
 vec3 amb=mix(uGnd,uSky,n.y*.5+.5);
 vec3 c=base*(amb+uSunC*d*(.35+.65*sh));
 vec3 lv=uLP-vW;float ld=length(lv);c+=base*uLC*max(dot(n,lv/ld)*.6+.4,0.)/(1.+ld*ld*.55);
 float f=pow(1.-max(dot(n,v),0.),2.6);c+=uRimC*f*uRim;
 c+=vec3(pow(max(dot(n,normalize(uSun+v)),0.),48.))*uGloss*sh;
 c=mix(c,base,uEm);
 float a=uA<1.?clamp(uA+f*.55,0.,1.):1.;
 c=mix(c,uFog,smoothstep(uFogR.x,uFogR.y,length(uEye-vW)));
 gl_FragColor=vec4(c,a);}`);
const DEPTH=prog(`attribute vec3 aP;attribute float aS;uniform mat4 uM,uLVP;${WIND}
void main(){gl_Position=uLVP*world();}`,
`void main(){vec4 e=fract(gl_FragCoord.z*vec4(1.,255.,65025.,16581375.));e-=e.yzww*vec4(1./255.,1./255.,1./255.,0.);gl_FragColor=e;}`);
const SKY=prog(`attribute vec3 aP;uniform vec3 uF,uR,uU;varying vec3 vD;void main(){vD=uF+uR*aP.x+uU*aP.y;gl_Position=vec4(aP.xy,.9999,1.);}`,
`varying vec3 vD;uniform vec3 uTop,uMid,uHor,uSun,uMoon,uSunC;uniform float uNight,uT,uDay;
float h(vec3 p){return fract(sin(dot(p,vec3(12.9898,78.233,37.719)))*43758.5453);}
float noise(vec3 p){vec3 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);float a=mix(mix(h(i),h(i+vec3(1,0,0)),f.x),mix(h(i+vec3(0,1,0)),h(i+vec3(1,1,0)),f.x),f.y),b=mix(mix(h(i+vec3(0,0,1)),h(i+vec3(1,0,1)),f.x),mix(h(i+vec3(0,1,1)),h(i+vec3(1,1,1)),f.x),f.y);return mix(a,b,f.z);}
float fbm(vec3 p){return noise(p)*.55+noise(p*2.1)*.3+noise(p*4.3)*.15;}
void main(){vec3 d=normalize(vD);float y=max(d.y,0.);
 vec3 c=mix(uHor,uMid,smoothstep(0.,.1,y));c=mix(c,uTop,smoothstep(.09,.6,y));
 float s=max(dot(d,uSun),0.);c+=uSunC*(pow(s,900.)*1.4+pow(s,30.)*.14)*uDay;
 if(uNight>.01){float band=exp(-pow(dot(d,normalize(vec3(.75,-.35,.55)))*3.2,2.));float n=fbm(d*5.+vec3(uT*.004));
  c+=uNight*band*(vec3(.30,.22,.55)*n*n*1.3+vec3(.05,.12,.25)*fbm(d*11.));
  vec3 q=d*170.;vec3 cell=floor(q);float st=h(cell);if(st>.985){float r=length(fract(q)-.5);float tw=.6+.4*sin(uT*(1.+st*3.)+st*90.);c+=vec3(.9,.92,1.)*smoothstep(.45,.05,r)*tw*uNight*smoothstep(.02,.2,d.y);}
  float m=dot(d,uMoon);float disc=smoothstep(.9994,.99955,m);float bite=smoothstep(.9993,.9995,dot(d,normalize(uMoon+vec3(.022,.012,0.))));c=mix(c,vec3(1.,.96,.84),disc*(1.-bite)*uNight);c+=vec3(1.,.9,.7)*pow(max(m,0.),300.)*.22*uNight;}
 gl_FragColor=vec4(c,1.);}`);
const WATER=prog(`attribute vec3 aP;uniform mat4 uM,uVP;varying vec3 vW;varying vec2 vQ;void main(){vec4 w=uM*vec4(aP,1.);vW=w.xyz;vQ=aP.xz;gl_Position=uVP*w;}`,
`varying vec3 vW;varying vec2 vQ;uniform vec3 uEye,uDeep,uRefl,uSun;uniform vec4 uRip[4];uniform float uT,uNight;
void main(){vec2 g=vec2(cos(vW.x*5.+uT*1.3)+cos(vW.z*7.-uT),cos(vW.z*6.+uT*1.7)+cos(vW.x*4.-uT*.8))*.035;float crest=0.;
 for(int i=0;i<4;i++){float age=uT-uRip[i].z;if(age>0.&&age<2.6){vec2 d=vW.xz-uRip[i].xy;float r=length(d);float w=exp(-pow((r-age*.7)*9.,2.))*(1.-age/2.6);g+=normalize(d+1e-4)*w*.5;crest+=w;}}
 vec3 n=normalize(vec3(-g.x,1.,-g.y));vec3 v=normalize(uEye-vW);float f=.25+.75*pow(1.-max(dot(n,v),0.),3.);
 vec3 c=mix(uDeep,uRefl,f)+vec3(crest*.35);c+=vec3(pow(max(dot(reflect(-v,n),uSun),0.),90.))*.7;
 vec2 cell=floor(vQ*14.);float s=fract(sin(dot(cell,vec2(12.9,78.2)))*43758.5);if(s>.94)c+=vec3(1.,.85,.5)*uNight*smoothstep(.4,.0,length(fract(vQ*14.)-.5))*(.5+.5*sin(uT*2.+s*80.));
 float rim=smoothstep(.86,1.,length(vQ));c=mix(c,vec3(.85,.93,.95),rim*.35);gl_FragColor=vec4(c,.96);}`);
const PTS=prog(`attribute vec3 aP;attribute vec3 aC;attribute float aS;attribute vec3 aN;uniform mat4 uVP;uniform float uH;varying vec4 vC;varying float vK;void main(){gl_Position=uVP*vec4(aP,1.);gl_PointSize=clamp(aS*uH/gl_Position.w,1.,240.);vC=vec4(aC,aN.x);vK=aN.y;}`,
`varying vec4 vC;varying float vK;void main(){vec2 p=gl_PointCoord*2.-1.;float r=length(p);if(r>1.)discard;float a;
 if(vK<.5)a=pow(1.-r,2.2);else if(vK<1.5)a=smoothstep(1.,.75,r);else{a=pow(1.-r,3.)+max(0.,1.-abs(p.x)*14.)*(1.-r)*.6+max(0.,1.-abs(p.y)*14.)*(1.-r)*.6+smoothstep(.2,.1,r);}
 gl_FragColor=vec4(vC.rgb,clamp(a,0.,1.)*vC.a);}`);

/* ---------- meshes ---------- */
function mesh(P,N,Ix,C,S){const n=P.length/3,d=new Float32Array(n*10);for(let i=0;i<n;i++)d.set([P[i*3],P[i*3+1],P[i*3+2],N[i*3],N[i*3+1],N[i*3+2],C?C[i*3]:1,C?C[i*3+1]:1,C?C[i*3+2]:1,S?S[i]:0],i*10);
  const v=gl.createBuffer(),e=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,v);gl.bufferData(gl.ARRAY_BUFFER,d,gl.STATIC_DRAW);gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,e);gl.bufferData(gl.ELEMENT_ARRAY_BUFFER,new Uint16Array(Ix),gl.STATIC_DRAW);return {v,e,n:Ix.length,P,N,X:Ix,C,S};}
function lathe(prof,seg,arc=TAU){const P=[],N=[],X=[],K=prof.length;for(let i=0;i<K;i++){const a=prof[max(i-1,0)],b=prof[min(i+1,K-1)],t=[b[0]-a[0],b[1]-a[1]];
  for(let j=0;j<=seg;j++){const th=j/seg*arc,c=cos(th),s=sin(th),r=prof[i][0];P.push(r*s,prof[i][1],r*c);const n=norm([t[1]*s,-t[0],t[1]*c]);N.push(...n);}}
  for(let i=0;i<K-1;i++)for(let j=0;j<seg;j++){const a=i*(seg+1)+j,b=a+seg+1;X.push(a,a+1,b,b,a+1,b+1);}return mesh(P,N,X);}
const arcProf=n=>Array.from({length:n+1},(_,i)=>{const a=-PI/2+i/n*PI;return [cos(a),sin(a)];});
const SPH=lathe(arcProf(18),28), LOW=lathe(arcProf(8),10);
const CYL=lathe([[0,0],[1,0],[1,0],[.8,1],[.8,1],[0,1]],14), BEAK=lathe([[0,0],[1,0],[0,1]],10);
function torus(R,r,arc,seg=20){const P=[],N=[],X=[];for(let i=0;i<=seg;i++){const a=i/seg*arc;for(let j=0;j<=8;j++){const b=j/8*TAU;const n=[cos(a)*cos(b),sin(a)*cos(b),sin(b)];P.push(cos(a)*R+n[0]*r,sin(a)*R+n[1]*r,n[2]*r);N.push(...n);}}
  for(let i=0;i<seg;i++)for(let j=0;j<8;j++){const a=i*9+j,b=a+9;X.push(a,b,a+1,a+1,b,b+1);}return mesh(P,N,X);}
const ARC=torus(1,.24,PI,14), RING=torus(1,.09,TAU,28);
const BOX=(()=>{const P=[],N=[],X=[];for(let a=0;a<3;a++)for(const s of[-1,1]){const b=(a+1)%3,c=(a+2)%3,o=P.length/3;for(const[u,v]of[[-1,-1],[1,-1],[1,1],[-1,1]]){const p=[0,0,0],n=[0,0,0];p[a]=s;p[b]=u;p[c]=v;n[a]=s;P.push(...p);N.push(...n);}X.push(o,o+1,o+2,o,o+2,o+3);}return mesh(P,N,X);})();
const DISC=(()=>{const P=[0,0,0],N=[0,1,0],X=[];for(let i=0;i<=40;i++){const a=i/40*TAU;P.push(cos(a),0,sin(a));N.push(0,1,0);if(i)X.push(0,i+1,i);}return mesh(P,N,X);})();

/* ---------- drawing ---------- */
let pass='main',VIEW_H=0;
const bind=(m,P)=>{gl.bindBuffer(gl.ARRAY_BUFFER,m.v);gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,m.e);[[0,3,0],[1,3,12],[2,3,24],[3,1,36]].forEach(([i,n,o])=>{gl.enableVertexAttribArray(i);gl.vertexAttribPointer(i,n,gl.FLOAT,false,40,o);});};
let BAKE=null;
function D(m,model,col,o={}){
  if(BAKE){BAKE.add(m,model,col,o);return;}
  if(o.alpha!==undefined&&pass!=='glass')return; if(o.alpha===undefined&&pass==='glass')return;
  const P=pass==='shadow'?DEPTH:LIT;if(pass==='shadow'&&o.noCast)return;
  bind(m);gl.uniformMatrix4fv(P.u.uM,false,model);gl.uniform1f(P.u.uWind,o.wind||0);
  if(pass!=='shadow'){gl.uniformMatrix3fv(P.u.uNm,false,nmat(model));gl.uniform3fv(P.u.uCol,typeof col=='string'?hex(col):col);gl.uniform1f(P.u.uEm,o.em||0);gl.uniform1f(P.u.uA,o.alpha??1);gl.uniform1f(P.u.uRim,o.rim??.22);gl.uniform1f(P.u.uGloss,o.gloss||0);gl.uniform1f(P.u.uRecv,o.noRecv?0:1);}
  gl.drawElements(gl.TRIANGLES,m.n,gl.UNSIGNED_SHORT,0);}
const BALL=(p,x,y,z,sx,sy,sz,c,o)=>D(SPH,M(p,x,y,z,0,0,0,sx,sy,sz),c,o);
function rod(p,a,b,r,c,o){const d=sub(b,a),l=hyp(...d),ry=Math.atan2(d[0],d[2]),rx=Math.acos(clamp(d[1]/l,-1,1));D(CYL,M(p,a[0],a[1],a[2],rx,ry,0,r,l,r),c,o);}

/* Zuri. mood is how it stands; feel is a passing look (a gasp, a side-eye) that fades by itself. */
const ZSKIN='#8f91f4',ZINK='#17142e';
const CUPS=lathe([[.02,0],[.09,0],[.13,.05],[.15,.16],[.13,.16],[.11,.06],[.02,.04]],16);
const DOME=lathe([[.6,.02],[.66,0],[.61,.13],[.47,.235],[.25,.305],[.02,.33]],24);
function teacup(m,c='#fff6ea',full=true){D(CUPS,m,c,{gloss:.7,rim:.5});if(full)D(DISC,M(m,0,.13,0,0,0,0,.13),'#b8672c',{gloss:1,noCast:true});D(RING,M(m,.17,.09,0,0,0,0,.05,.055,.2),c,{gloss:.6});D(RING,M(m,0,.115,0,PI/2,0,0,.143,.143,.25),'#f08fb0');}
function drawZuri(base){
  const night=zuri.mood==='sleep',F=night?null:zuri.feel,br=REDUCED?0:sin(T*(night?1.4:2.6))*.018;
  const gig=F==='giggle'&&!REDUCED?abs(sin(T*13))*.045:0,sq=clamp(zuri.sq.x+gig,.6,1.45),wide=1/Math.sqrt(sq);
  const tip=(zuri.lean?.x||0),root=M(base,0,gig*.6,0,0,0,tip,wide,sq+br,wide), B=M(root,0,.56,0);
  const o={rim:.75,gloss:.55},dang=zuri.held?.12:0;
  for(const s of[-1,1])D(SPH,M(base,s*.19,.07+(zuri.hop?.06:0)-dang,.06,zuri.held?sin(T*9+s)*.5:0,0,0,.13,.085,.18),'#6f6fd6',{rim:.5});
  BALL(B,0,0,0,.5,.52,.48,ZSKIN,o);
  BALL(B,0,-.17,.1,.36,.31,.392,'#a9abfb',{rim:.3,gloss:.3,noCast:true});                     // a paler tummy
  for(const[x,y]of[[-.045,.012],[0,.03],[.045,.012]])BALL(B,x,y+.035,.482,.0085,.0085,.006,'#6d6fdc',{noCast:true,rim:0});
  const lx=clamp(zuri.look?.[0]||0,-1,1)*.038+(F==='side'?.05:0),ly=clamp(zuri.look?.[1]||0,-1,1)*.028;
  const shut=F==='giggle'||F==='proud'||!F&&zuri.mood==='happy'&&!zuri.talk,wideEye=F==='gasp'||zuri.held?1.28:F==='soft'?1.08:1,blink=zuri.blink<.13&&F!=='gasp'?.12:1;
  for(const s of[-1,1]){const ex=s*.17,ey=.07,ez=.445;
    if(night)D(ARC,M(B,ex,ey,ez+.02,-.08,s*.34,PI,.07,.05,.05),ZINK,{rim:0});
    else if(shut)D(ARC,M(B,ex,ey,ez+.02,-.08,s*.34,0,.075,.075,.05),ZINK,{rim:0});
    else{const up=(zuri.mood==='up'||F==='wonder'?.05:0)+ly,x=ex+lx;
      BALL(B,x,ey+up,ez,.068*wideEye,.094*blink*wideEye,.05,ZINK,{rim:0,gloss:1});
      if(blink>.5){BALL(B,x+.022,ey+.035+up,ez+.045,.023*wideEye,.026*wideEye,.012,'#ffffff',{em:1,noCast:true});BALL(B,x-.022,ey-.03+up,ez+.048,.011,.011,.008,'#ffffff',{em:1,noCast:true});}
      if(F==='side')BALL(B,x,ey+.078,ez+.004,.088,.062,.062,'#8486ec',{rim:.3,noCast:true});}
    // eyebrows carry most of the gossip
    if(!night&&F){const h={gasp:.255,side:s>0?.225:.175,soft:.205,wonder:.24,giggle:.2,proud:.2,hush:.2}[F]||.2,r={gasp:0,side:s>0?-.32:.1,soft:s*.42,wonder:0,giggle:0,proud:0,hush:-s*.25}[F]||0;
      D(SPH,M(B,ex+lx*.5,h,.437-h*.1,-.45,s*.34,r,.058,.0135,.018),'#4b4cae',{rim:0,noCast:true});}
    D(SPH,M(B,s*.3,-.07,.375,0,s*.66,0,.085,.05,.02),F==='giggle'||F==='proud'?'#ff83bd':'#ee8fc4',{em:.4,noCast:true});
    // hands
    const wv=s>0&&zuri.wave>0?sin(T*14)*.12+.34:0;let hx=s*(.5+(wv?.05:0)),hy=-.14+wv+(zuri.hop?.16:0)+sin(T*2.6+s)*.012,hz=.1;
    if(zuri.held){hy=.27+sin(T*11+s)*.04;hx=s*.47;}
    else if(F==='gasp'){hx=s*.3;hy=-.17;hz=.42;}else if(F==='hush'&&s>0){hx=.1;hy=-.09;hz=.52;}else if(F==='soft'){hx=s*.13;hy=-.2;hz=.46;}else if(F==='proud'){hx=s*.46;hy=-.2;hz=.22;}else if(F==='wonder'&&s>0){hx=.24;hy=-.13;hz=.44;}
    if(s<0&&zuri.tea&&F!=='gasp'&&F!=='soft'){const k=zuri.sip>0?sin(clamp(zuri.sip/.9,0,1)*PI):0;hx=-.33+k*.2;hy=-.12-k*.06;hz=.42+k*.06;teacup(M(B,hx+.02,hy+.03,hz+.1,(zuri.sip>0?-.4:0),-.5,0,.95));}
    BALL(B,hx,hy,hz,.11,.1,.11,ZSKIN,o);}
  // mouth: closed smile, or open and moving while it talks
  const tk=zuri.talk||0;
  if(night)BALL(B,0,-.09,.475,.035,.04,.02,ZINK);
  else if(F==='gasp'&&tk<.05)BALL(B,0,-.095,.468,.042,.058,.03,'#3a1430',{rim:0});
  else if(tk>.05){const h=.018+.05*tk;BALL(B,0,-.085-h*.4,.466,.055+.02*(1-tk),h,.032,'#3a1430',{rim:0});BALL(B,0,-.098-h*.85,.474,.034,h*.4,.028,'#ff7f9f',{rim:0,noCast:true});}
  else if(F==='side')D(ARC,M(B,.035,-.075,.476,.14,.1,PI+.35,.05,.03,.04),ZINK,{rim:0});
  else if(F==='giggle'||F==='proud'){BALL(B,0,-.092,.464,.072,.05,.03,'#3a1430',{rim:0});BALL(B,0,-.115,.474,.042,.022,.026,'#ff7f9f',{rim:0,noCast:true});}
  else D(ARC,M(B,0,-.065,.478,.14,0,PI,F==='soft'?.042:.06,F==='soft'?.026:.045,.04),ZINK,{rim:0});
  // sprout on a spring
  const sp=zuri.sprout.x,droop=F==='soft'?.5:F==='gasp'?-.25:0,S=M(B,0,.5,0,sp*.6,0,sp+sin(T*1.9)*.05);
  rod(S,[0,-.02,0],[0,.24,0],.028,'#4e9a68');for(const s of[-1,1]){const lm=M(S,0,.23,0,0,0,s*(.5+sp*s*.8-droop));D(SPH,M(lm,s*.14,0,0,0,0,0,.15,.04,.085),'#8ddc9d',{rim:.5,gloss:.3});D(SPH,M(lm,s*.14,.012,0,0,0,0,.12,.034,.014),'#6cc384',{noCast:true});}
  const pr=zuri.held?null:zuri.prop;
  if(pr==='lantern'){const l=M(B,.66,-.12,.14,0,0,sin(T*2)*.12);D(RING,M(l,0,.03,0,0,0,0,.07,.07,.1),'#c7792e');BALL(l,0,-.14,0,.11,.14,.11,'#ffe6a3',{em:.95});D(CYL,M(l,0,-.03,0,0,0,0,.085,.04,.085),'#c7792e');D(CYL,M(l,0,-.3,0,0,0,0,.075,.04,.075),'#c7792e');}
  if(pr==='can'){const c=M(B,.68,-.08,.2,0,-.2,-.55+sin(T*5)*.06);waterCan(c);}
  if(pr==='book'){const b=M(B,0,-.2,.56,-.55,0,0);for(const s of[-1,1])D(BOX,M(b,s*.15,0,0,0,s*-.22,0,.15,.19,.015),'#fbf6ec',{em:.15});D(BOX,M(b,0,0,-.04,0,0,0,.31,.2,.012),'#8b4a5a');}
  if(pr==='umbrella'){const u=M(B,.52,-.1,.12,0,0,-.12);rod(u,[0,-.1,0],[0,1.18,0],.02,'#7a5230');const cn=M(u,-.2,.98,0);D(DOME,cn,'#ff8fa9',{rim:.5,gloss:.5});for(let i=0;i<8;i++){const a=i/8*TAU;for(let k=0;k<4;k++){const e=q=>[cos(a)*.665*sin(q),.012+.33*cos(q),sin(a)*.665*sin(q)];rod(cn,e(k*PI/8),e((k+1)*PI/8),.013,'#fff3e0');}BALL(cn,cos(a)*.66,.0,sin(a)*.66,.03,.03,.03,'#fff3e0');}BALL(u,-.2,1.34,0,.05,.05,.05,'#d9a441',{gloss:.8});}
}
function waterCan(c){D(CYL,M(c,0,-.17,0,0,0,0,.17,.28,.17),'#7fc4ea',{gloss:.8,rim:.5});D(RING,M(c,0,-.15,0,PI/2,0,0,.172,.172,.35),'#f2bc55',{gloss:.7});D(RING,M(c,0,.1,0,PI/2,0,0,.145,.145,.3),'#f2bc55',{gloss:.7});rod(c,[.12,-.04,0],[.42,.2,0],.035,'#7fc4ea',{gloss:.6});BALL(c,.43,.21,0,.065,.04,.065,'#a9dcf5');D(RING,M(c,-.12,.02,0,0,0,0,.12,.14,.2),'#5fa9d4');}
/* ---------- particles ---------- */
const pbuf=gl.createBuffer();let PD=[];
const dot_=(p,c,a,s,k)=>PD.push(p[0],p[1],p[2],a,k,0,c[0],c[1],c[2],s);
function flush(add_){if(!PD.length)return;gl.useProgram(PTS.p);gl.uniformMatrix4fv(PTS.u.uVP,false,cam.vp);gl.uniform1f(PTS.u.uH,(VIEW_H||cv.height)/(2*Math.tan(cam.fov.x/2)));
  gl.bindBuffer(gl.ARRAY_BUFFER,pbuf);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(PD),gl.DYNAMIC_DRAW);
  [[0,3,0],[1,3,12],[2,3,24],[3,1,36]].forEach(([i,n,o])=>{gl.enableVertexAttribArray(i);gl.vertexAttribPointer(i,n,gl.FLOAT,false,40,o);});
  gl.blendFunc(gl.SRC_ALPHA,add_?gl.ONE:gl.ONE_MINUS_SRC_ALPHA);gl.depthMask(false);gl.drawArrays(gl.POINTS,0,PD.length/10);gl.depthMask(true);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);PD=[];}
const SH=(()=>{const t=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,t);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,1024,1024,0,gl.RGBA,gl.UNSIGNED_BYTE,null);for(const[p,v]of[[gl.TEXTURE_MIN_FILTER,gl.NEAREST],[gl.TEXTURE_MAG_FILTER,gl.NEAREST],[gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE],[gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE]])gl.texParameteri(gl.TEXTURE_2D,p,v);
  const f=gl.createFramebuffer();gl.bindFramebuffer(gl.FRAMEBUFFER,f);gl.framebufferTexture2D(gl.FRAMEBUFFER,gl.COLOR_ATTACHMENT0,gl.TEXTURE_2D,t,0);const r=gl.createRenderbuffer();gl.bindRenderbuffer(gl.RENDERBUFFER,r);gl.renderbufferStorage(gl.RENDERBUFFER,gl.DEPTH_COMPONENT16,1024,1024);gl.framebufferRenderbuffer(gl.FRAMEBUFFER,gl.DEPTH_ATTACHMENT,gl.RENDERBUFFER,r);return {t,f};})();
const quad=mesh([-1,-1,0,1,-1,0,1,1,0,-1,1,0],[0,0,1,0,0,1,0,0,1,0,0,1],[0,1,2,0,2,3]);
function resize(){const d=min(devicePixelRatio||1,2),w=stage.clientWidth,h=stage.clientHeight;if(cv.width!==Math.round(w*d)||cv.height!==Math.round(h*d)){cv.width=lc.width=Math.round(w*d);cv.height=lc.height=Math.round(h*d);}L.setTransform(d,0,0,d,0,0);}
