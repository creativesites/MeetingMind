'use strict';
/* Signs, people, animals, trees and buildings. Everything is drawn in code from a few simple solids. */
let T=0,soundOn=false;
const spring=(v,k=60,d=11)=>({x:v,v:0,t:v,step(dt){this.v+=((this.t-this.x)*k-this.v*d)*dt;this.x+=this.v*dt;return this.x;}});
const zuri={x:0,y:0,z:1.5,yaw:0,face:0,hop:null,sq:spring(1,180,11),sprout:spring(0,70,4),mood:'open',prop:null,blink:2,wave:0};
const parts=[];
function puff(p,n,o){for(let i=0;i<n;i++)parts.push({p:[...p],v:[rnd(-1,1)*o.spread,rnd(.2,1)*o.up,rnd(-1,1)*o.spread],g:o.g??-3,life:o.life*rnd(.7,1.2),age:0,c:hex(o.c),s:o.s*rnd(.6,1.3),k:o.k??0});}
let ac=null;
function beep(f,d=.18,v=.05,delay=0,type='sine'){if(!soundOn)return;try{ac=ac||new AudioContext();const o=ac.createOscillator(),g=ac.createGain(),t=ac.currentTime+delay;o.type=type;o.frequency.value=f;g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(v,t+.01);g.gain.exponentialRampToValueAtTime(.001,t+d);o.connect(g).connect(ac.destination);o.start(t);o.stop(t+d);}catch(e){}}
const chime=()=>[523,659,784,1047].forEach((f,i)=>beep(f,.5,.05,i*.09));
const drum=()=>[0,.18,.36,.45,.72].forEach((d,i)=>beep(i%2?120:90,.22,.16,d,'triangle'));

/* ---------- painted text ---------- */
const SIGN=prog(`attribute vec3 aP;uniform mat4 uM,uVP;varying vec2 vT;varying vec3 vW;void main(){vec4 w=uM*vec4(aP,1.);vW=w.xyz;vT=vec2(aP.x*.5+.5,.5-aP.y*.5);gl_Position=uVP*w;}`,
`varying vec2 vT;varying vec3 vW;uniform sampler2D uTex;uniform vec3 uLight,uFog,uEye;uniform vec2 uFogR;void main(){vec4 c=texture2D(uTex,vT);if(c.a<.05)discard;vec3 col=mix(c.rgb*uLight,uFog,smoothstep(uFogR.x,uFogR.y,length(uEye-vW)));gl_FragColor=vec4(col,c.a);}`);
const WATER2=prog(`attribute vec3 aP;uniform mat4 uM,uVP;varying vec3 vW;void main(){vec4 w=uM*vec4(aP,1.);vW=w.xyz;gl_Position=uVP*w;}`,
`varying vec3 vW;uniform vec3 uEye,uDeep,uRefl,uSun,uSunC,uFog;uniform vec2 uFogR;uniform vec4 uRip[4];uniform float uT,uNight,uIsle;
void main(){vec2 g=vec2(cos(vW.x*3.+uT*1.3)+cos(vW.z*5.-uT),cos(vW.z*3.5+uT*1.6)+cos(vW.x*2.2-uT*.8))*.03;float crest=0.;
 for(int i=0;i<4;i++){float age=uT-uRip[i].z;if(age>0.&&age<2.6){vec2 d=vW.xz-uRip[i].xy;float r=length(d);float w=exp(-pow((r-age*.8)*7.,2.))*(1.-age/2.6);g+=normalize(d+1e-4)*w*.5;crest+=w;}}
 vec3 n=normalize(vec3(-g.x,1.,-g.y));vec3 v=normalize(uEye-vW);float f=.25+.75*pow(1.-max(dot(n,v),0.),3.);
 vec3 c=mix(uDeep,uRefl,f)+vec3(crest*.3);c+=uSunC*pow(max(dot(reflect(-v,n),uSun),0.),60.)*.8;
 vec2 q=vW.xz*2.2,cell=floor(q);float s=fract(sin(dot(cell,vec2(12.9,78.2)))*43758.5);if(s>.93)c+=mix(vec3(.5),vec3(1.,.8,.45),uNight)*smoothstep(.2,0.,length(fract(q)-.5))*(.5+.5*sin(uT*2.+s*80.));
 if(uIsle>.5){float R=length(vec2(vW.x,vW.z*1.04))+sin(atan(vW.z,vW.x)*5.)*.22,k=R-6.35;c=mix(c,mix(vec3(.42,.86,.80),uRefl,.25)*(1.-uNight*.45),smoothstep(3.2,0.,k)*.55);
  float wob=sin(vW.x*2.3+uT*.6)*.09+sin(vW.z*2.9-uT*.5)*.08;for(int i=0;i<3;i++){float ph=fract(uT*.11+float(i)/3.),rr=(1.-ph)*1.9+wob;c+=vec3(.9,.95,.92)*(1.-uNight*.5)*smoothstep(.10,.0,abs(k-rr))*sin(ph*3.14159)*.55;}c=mix(c,vec3(1.),smoothstep(.22+wob,.02,k)*.55*(1.-uNight*.4));}
 c=mix(c,uFog,smoothstep(uFogR.x,uFogR.y,length(uEye-vW)));gl_FragColor=vec4(c,.97);}`);
const PLANE=mesh([-1,-1,0,1,-1,0,1,1,0,-1,1,0],[0,0,1,0,0,1,0,0,1,0,0,1],[0,1,2,0,2,3]);
const TEX=new Map();let SIGNS=[];
document.fonts?.ready.then(()=>TEX.clear());
function tex(key,w,h,paint){let t=TEX.get(key);if(t)return t;const c=document.createElement('canvas');c.width=w;c.height=h;paint(c.getContext('2d'),w,h);
  t=gl.createTexture();gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,t);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,c);
  for(const[p,v]of[[gl.TEXTURE_MIN_FILTER,gl.LINEAR],[gl.TEXTURE_MAG_FILTER,gl.LINEAR],[gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE],[gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE]])gl.texParameteri(gl.TEXTURE_2D,p,v);
  gl.activeTexture(gl.TEXTURE0);TEX.set(key,t);return t;}
function words(x,w,h,lines,ink){const need=lines.reduce((s,l)=>s+l[1]*1.18,0),k=Math.min(1,(h-20)/need);lines=lines.map(([s,z,c])=>[s,z*k,c]);const total=need*k;let y=(h-total)/2;x.textAlign='center';x.textBaseline='middle';
  for(const[s,size,col]of lines){let fs=size;x.font=`600 ${fs}px Outfit,Inter,sans-serif`;const m=x.measureText(s).width;if(m>w-44){fs=fs*(w-44)/m;x.font=`600 ${fs}px Outfit,Inter,sans-serif`;}x.fillStyle=col||ink;x.fillText(s,w/2,y+size*.59);y+=size*1.18;}}
/** A flat painted picture standing in the world. */
function picture(model,key,w,h,paint,o={}){if(pass==='main'&&!BAKE)SIGNS.push({model:mul(model,M(null,0,0,0,0,0,0,w/2,h/2,1)),key,paint,px:o.px||[512,Math.max(64,Math.round(512*h/w))],em:o.em||0});}
/** A painted board: a wooden or tin plank with words on it. */
function board(p,x,y,z,w,h,lines,o={}){const m=M(p,x,y,z,o.rx||0,o.ry||0,o.rz||0),bg=o.bg||'#f7ecd2',ink=o.ink||'#3a2a1a',edge=o.edge||'#7a5230';
  D(BOX,M(m,0,0,-.035,0,0,0,w/2+.04,h/2+.04,.03),edge);
  picture(M(m,0,0,.004),JSON.stringify([lines,bg,ink,w,h]),w,h,(c,W,H)=>{c.fillStyle=bg;c.fillRect(0,0,W,H);c.strokeStyle=edge;c.lineWidth=10;c.strokeRect(5,5,W-10,H-10);words(c,W,H,lines,ink);},{em:o.em});}
function post(p,x,z,w,h,lines,o={}){const y=o.y||0,lift=o.lift||.75;for(const s of(w>1.1?[-1,1]:[0]))D(CYL,M(p,x+s*w*.34,y,z-.06,0,0,0,.05,lift,.05),'#70492c');board(p,x,y+lift+h/2-.05,z,w,h,lines,o);}

/* ---------- people ---------- */
const DRESS=lathe([[.02,0],[.4,0],[.34,.28],[.22,.66],[.17,.8],[.02,.84]],20);
function person(p,x,z,o={}){const y=o.y||0,b=REDUCED?0:abs(sin(T*2.2+x))*.025+(o.hop||0),m=M(p,x,y+b,z,0,o.ry||0,0,o.s||1),skin=o.skin||'#8a5636';
  D(DRESS,m,o.dress||'#e0655f',{rim:.3});for(const[h,r]of[[.14,.385],[.36,.32]])D(RING,M(m,0,h,0,PI/2,0,0,r,r,.45),o.band||'#ffd15c',{rim:.2});
  BALL(m,0,1.07,0,.25,.26,.24,skin,{rim:.3});for(const s of[-1,1]){BALL(m,s*.085,1.1,.225,.032,.042*((T*.9+x*3)%4<.13?.15:1),.02,'#1b1020',{rim:0,gloss:1});BALL(m,s*.15,1.02,.2,.05,.032,.02,'#b5655a',{rim:0});
    const hx=s*.42,hy=o.cheer?1.28+sin(T*11+s)*.09:o.wave&&s>0?1.15+sin(T*8)*.1:.55+sin(T*2+s)*.03;rod(m,[s*.17,.72,0],[hx,hy,.06],.055,skin);BALL(m,hx,hy,.06,.07,.07,.07,skin);}
  D(ARC,M(m,0,1.005,.232,0,0,PI,.06,.045,.05),'#4a1f20',{rim:0});
  if(o.hat){D(CYL,M(m,0,1.25,0,0,0,0,.38,.04,.38),o.hat);BALL(m,0,1.29,0,.22,.14,.22,o.hat);}
  else{BALL(m,0,1.25,-.03,.27,.16,.26,o.wrap||'#2f8f6b',{rim:.4});BALL(m,.12,1.38,0,.1,.08,.09,o.wrap||'#2f8f6b',{rim:.4});}
  if(o.paddle){const s=sin(T*2.2)*.35;rod(m,[.42,.85,.1],[.62,.05,.35+s],.03,'#70492c');BALL(m,.64,.0,.38+s,.11,.16,.03,'#8b5a36');}}

/* ---------- animals ---------- */
function chicken(x,z,ry,peck,col){const m=M(null,x,0,z,0,ry,0),h=peck?abs(sin(T*5+x*7))*.12:0;
  for(const s of[-1,1])rod(m,[s*.06,0,0],[s*.06,.16,0],.018,'#e8a33a');BALL(m,0,.28,0,.15,.14,.2,col,{rim:.5});BALL(m,0,.36,-.2,.06,.11,.09,col);
  BALL(m,0,.46-h,.16+h*.6,.085,.09,.085,col,{rim:.5});BALL(m,0,.56-h,.16+h*.6,.025,.045,.06,'#d9453b');D(BEAK,M(m,0,.45-h,.23+h*.6,PI/2,0,0,.035,.09,.035),'#f2a33a');
  for(const s of[-1,1])BALL(m,s*.06,.48-h,.21+h*.6,.014,.016,.012,'#17101a',{rim:0});}
function goat(x,z,ry,col){const m=M(null,x,0,z,0,ry,0),n=sin(T*1.7+x)*.05;for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])rod(m,[a*.15,0,b*.26],[a*.13,.34,b*.24],.04,'#6b5848');
  BALL(m,0,.48,0,.23,.22,.38,col,{rim:.4});BALL(m,0,.7+n,.4,.14,.15,.17,col,{rim:.4});BALL(m,0,.65+n,.55,.08,.08,.08,'#d8c3ab');
  for(const s of[-1,1]){rod(m,[s*.06,.82+n,.38],[s*.13,.98+n,.28],.025,'#cbb892');BALL(m,s*.17,.75+n,.36,.1,.035,.05,col);BALL(m,s*.07,.74+n,.53,.02,.024,.015,'#17101a',{rim:0});}rod(m,[0,.55,-.36],[0,.72,-.46],.03,col);}
function cow(x,z,ry){const m=M(null,x,0,z,0,ry,0),n=sin(T*1.2)*.06;for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])rod(m,[a*.28,0,b*.46],[a*.26,.55,b*.42],.085,'#8a4b2c');
  BALL(m,0,.8,0,.45,.42,.7,'#a85c34',{rim:.4});BALL(m,.25,.95,-.1,.24,.2,.26,'#f2e6d4');BALL(m,0,1.25,.3,.18,.2,.2,'#a85c34');
  BALL(m,0,1.05+n,.75,.24,.24,.27,'#a85c34',{rim:.4});BALL(m,0,.95+n,.96,.17,.13,.13,'#e9b9a0');
  for(const s of[-1,1]){rod(m,[s*.12,1.24+n,.72],[s*.42,1.46+n,.7],.035,'#efe6cf');BALL(m,s*.27,1.12+n,.68,.13,.06,.07,'#8a4b2c');BALL(m,s*.11,1.12+n,.99,.03,.035,.02,'#17101a',{rim:0});}
  rod(m,[0,1,-.66],[sin(T*2)*.18,.35,-.86],.025,'#8a4b2c');BALL(m,sin(T*2)*.18,.33,-.86,.06,.09,.06,'#3a2418');}
function dog(x,z,ry,awake){const m=M(null,x,awake?.12:0,z,0,ry,0),c='#c98a4b';
  if(awake)for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])rod(m,[a*.12,-.12,b*.2],[a*.11,.18,b*.18],.045,c);
  BALL(m,0,.22,0,.2,awake?.2:.17,.34,c,{rim:.4});const hy=awake?.52:.2;BALL(m,0,hy,.36,.17,.16,.17,c,{rim:.4});BALL(m,0,hy-.05,.52,.08,.07,.09,'#f0d7b5');BALL(m,0,hy-.02,.6,.035,.03,.025,'#21140f');
  for(const s of[-1,1]){BALL(m,s*.15,hy+.08,.32,.06,.13,.04,'#8a5530');if(awake)BALL(m,s*.065,hy+.04,.51,.022,.028,.015,'#17101a',{rim:0});else rod(m,[s*.04,hy+.04,.52],[s*.1,hy+.04,.5],.008,'#17101a');}
  rod(m,[0,.3,-.32],[sin(T*(awake?13:2))*.14,.55,-.5],.035,c);}
function elephant(x,y,z,ry,lift){const m=M(null,x,y,z,0,ry,0),c='#8d8b96',o={rim:.35};
  for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])D(CYL,M(m,a*.42,0,b*.55,0,0,0,.24,.9,.24),c,o);
  BALL(m,0,1.25,0,.72,.68,.98,c,o);BALL(m,0,1.55,.95,.46,.48,.44,c,o);
  for(const s of[-1,1]){D(SPH,M(m,s*.55,1.58,.82,0,s*(.5+sin(T*2.2)*.22),0,.34,.46,.06),'#9d98a6',o);BALL(m,s*.19,1.7,1.34,.045,.055,.035,'#17101a',{rim:0,gloss:1});rod(m,[s*.2,1.32,1.28],[s*.27,1.02,1.62],.055,'#f4ecd8');}
  let p=[0,1.45,1.34];for(let i=1;i<=6;i++){const k=i/6,q=[sin(T*1.6)*.08*k,1.45-k*1.05+lift*k*k*2.1,1.34+sin(k*PI*.6)*.42+lift*k*.25];rod(m,p,q,.17-k*.09,c,o);BALL(m,...q,.17-k*.09,.17-k*.09,.17-k*.09,c,o);p=q;}
  rod(m,[0,1.5,-.95],[sin(T*2)*.1,.8,-1.1],.035,c);}
function hippo(x,y,z,ry){const m=M(null,x,y,z,0,ry,0),c='#8a7688',o={rim:.5,gloss:.4};BALL(m,0,.05,-.6,.5,.3,.6,c,o);BALL(m,0,.18,0,.36,.3,.34,c,o);BALL(m,0,.08,.34,.34,.2,.3,'#a58a98',o);
  for(const s of[-1,1]){BALL(m,s*.24,.47,-.08,.07,.11,.05,c);BALL(m,s*.18,.4,.14,.085,.085,.08,c);BALL(m,s*.18,.41,.215,.038,.045,.025,'#17101a',{rim:0,gloss:1});BALL(m,s*.14,.24,.6,.045,.04,.035,'#4b3a4a');}}

/* ---------- places people build ---------- */
function hut(x,z,s,door='#4a2f20'){const m=M(null,x,0,z,0,-x*.18,0,s);D(CYL,M(m,0,0,0,0,0,0,.95,1.3,.95),'#c58a5c',{rim:.2});D(BEAK,M(m,0,1.02,0,0,0,0,1.3,1.15,1.3),'#c9a45a',{rim:.4});
  for(const[y,r]of[[1.08,1.27],[1.45,.86],[1.82,.43]])D(RING,M(m,0,y,0,PI/2,0,0,r,r,.5),'#a8853f');D(BOX,M(m,0,.45,.9,0,0,0,.24,.45,.05),door);D(DISC,M(m,.5,.75,.77,PI/2,.57,0,.13),'#3a2418');}
function house(x,z,ry,wall,roof){const m=M(null,x,0,z,0,ry,0);D(BOX,M(m,0,.75,0,0,0,0,1.25,.75,.8),wall,{rim:.15});
  for(const s of[-1,1]){D(BOX,M(m,0,1.78,s*.47,s*.5,0,0,1.45,.045,.57),roof,{gloss:.7});for(let i=-6;i<=6;i++)D(BOX,M(m,i*.22,1.82,s*.47,s*.5,0,0,.02,.04,.57),roof,{gloss:.7});}
  D(BOX,M(m,0,.5,.81,0,0,0,.24,.5,.02),'#3f6f8f');for(const s of[-1,1]){D(BOX,M(m,s*.75,.85,.81,0,0,0,.27,.23,.02),'#bfe6ff',{gloss:1,em:env.night*.9});D(BOX,M(m,s*.75,.85,.835,0,0,0,.02,.23,.01),'#f4f0e6');D(BOX,M(m,s*.75,.85,.835,0,0,0,.27,.02,.01),'#f4f0e6');}}
function thatchShade(x,z,s){const m=M(null,x,0,z,0,0,0,s);for(let i=0;i<6;i++){const a=i/6*TAU+.3;D(CYL,M(m,cos(a)*.9,0,sin(a)*.9,0,0,0,.07,1.4,.07),'#70492c');}D(BEAK,M(m,0,1.3,0,0,0,0,1.35,.95,1.35),'#c9a45a',{rim:.4});D(RING,M(m,0,1.36,0,PI/2,0,0,1.32,1.32,.5),'#a8853f');}
function fire(x,z){for(let k=0;k<9;k++){const a=k/9*TAU;D(LOW,M(null,x+cos(a)*.5,.07,z+sin(a)*.5,0,a,0,.15,.11,.12),'#9a9c95');}
  for(let k=0;k<3;k++)D(CYL,M(null,x,.1,z,PI/2-.25,k*2.1,0,.08,.6,.08),'#5d4033');
  for(let k=0;k<3;k++){const f=1+sin(T*9+k*2)*.16;D(BEAK,M(null,x+(k-1)*.12,.1,z+(k==1?.05:-.05),0,0,sin(T*7+k)*.12,.19-(k!=1)*.05,(.75-(k!=1)*.25)*f,.19-(k!=1)*.05),['#ff8a3c','#ffc23e','#ff6a3c'][k],{em:1,noCast:true});}}
function minibus(x,y,z,ry,slogan){const m=M(null,x,y+(REDUCED?0:abs(sin(T*9))*.015),z,0,ry,0),c='#4f9fd8';
  D(BOX,M(m,0,.68,0,0,0,0,1.15,.4,.55),c,{gloss:.7,rim:.4});D(BOX,M(m,-.1,1.24,0,0,0,0,1,.22,.53),c,{gloss:.7});BALL(m,.92,1.02,0,.28,.4,.52,c,{gloss:.7});
  D(BOX,M(m,0,.62,0,0,0,0,1.16,.07,.56),'#f7f4ea');for(let i=0;i<4;i++)D(BOX,M(m,-.82+i*.48,1.23,.535,0,0,0,.19,.15,.01),'#cdeeff',{gloss:1,em:.2});
  D(BOX,M(m,1.14,1.05,0,0,0,.55,.02,.2,.45),'#cdeeff',{gloss:1,em:.2});for(const s of[-1,1])BALL(m,1.16,.68,s*.34,.06,.08,.1,'#ffe9a0',{em:.9});
  for(const a of[-.72,.72])for(const s of[-1,1]){D(SPH,M(m,a,.28,s*.55,0,0,0,.27,.27,.12),'#22202a');D(SPH,M(m,a,.28,s*.64,0,0,0,.12,.12,.05),'#d9d9e0',{gloss:1});}
  D(BOX,M(m,-.3,1.5,0,0,0,0,.5,.03,.4),'#70492c');[['#e0655f',-.6,.16],['#f2c94c',-.2,.2],['#8a5a36',.1,.13]].forEach(([col,a,h])=>D(BOX,M(m,a,1.53+h,0,0,a,0,.19,h,.25),col,{rim:.4}));
  if(slogan)board(m,-.1,.87,.562,1.5,.2,[[slogan,76]],{bg:'#f7f4ea',ink:'#1d3f8f',edge:'#f7f4ea'});}
function canoe(x,y,z,ry,col){const m=M(null,x,y,z,0,ry,0);D(SPH,M(m,0,.1,0,0,0,0,1.35,.24,.36),col,{gloss:.3,rim:.4});D(SPH,M(m,0,.24,0,0,0,0,1.12,.1,.27),'#3f2a1c',{rim:0});for(const s of[-1,1])BALL(m,s*1.28,.22,0,.16,.1,.08,col);}
