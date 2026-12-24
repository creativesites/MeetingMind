'use strict';
/* Camera, light, moving between places, what your finger does, the card at the bottom and drawing. */
const greeted={};let here=null,scene='map',env,mini=false,picked=false;
const cam={tx:spring(0,18,8),ty:spring(1,18,8),tz:spring(0,18,8),dist:spring(15,14,7),pitch:spring(.32,14,7),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(0,30,10),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={dawn:{top:'#5f74c8',mid:'#e7a9c0',hor:'#ffd9a8',sunC:'#ffd9a0',lit:'#b8886c',sky:'#726a9c',gnd:'#50403c',rim:'#ffc4a8',night:.05,dir:[.55,.5,.55],w:'#4a6f97'},
 day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 dusk:{top:'#2b2a66',mid:'#a2497a',hor:'#ff9d52',sunC:'#ffb45e',lit:'#d8743f',sky:'#6a548a',gnd:'#3a2830',rim:'#ff9a62',night:.35,dir:[-.55,.34,.6],w:'#2c2f5c'},
 night:{top:'#04041a',mid:'#151550',hor:'#3f3474',sunC:'#000000',lit:'#4a5c99',sky:'#3b4a82',gnd:'#1c1c34',rim:'#7f8dff',night:1,dir:[.35,.7,.55],w:'#0e1440'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
const HOURS={dawn:['dawn','Morning light'],day:['sun','Full day'],dusk:['dusk','Evening'],night:['moon','Night watch']};
const clockHour=()=>{const h=new Date().getHours();return h>=5&&h<10?'dawn':h<17&&h>=10?'day':h>=17&&h<20?'dusk':'night';};
let phase=clockHour();
env=JSON.parse(JSON.stringify(TIMES[phase]));
/* each place has its own light; choosing an hour from the sun button overrides it everywhere */
const placeHour=id=>picked?phase:(clockHour()==='night'?'night':PLACES[id]?.hour||clockHour());
function blendEnv(dt){if(scene==='town'&&IMW[here]){const g=IM.w?.env();if(!g)return;const k=1-Math.exp(-dt*(window.__world?.manual?9:2.4));for(const f in g)env[f]=Array.isArray(g[f])?mix3(env[f],g[f],k):lerp(env[f],g[f],k);return;}
  if(scene==='town'&&here==='walk'){const g=WK.env(),k=1-Math.exp(-dt*5);phase=WK.u>5.4?'night':WK.u>3.3?'dusk':WK.u<.5?'dawn':'day';for(const f in g)env[f]=Array.isArray(g[f])?mix3(env[f],g[f],k):lerp(env[f],g[f],k);return;}
  const lk=scene==='town'&&!picked&&phase==='dawn'&&PLACES[here]?.light;const g=lk?MIX('dawn','day',.12+PLACES[here].light(PLACES[here].S)*.8):TIMES[phase],sk=scene==='town'&&PLACES[here]?.sky,k=1-Math.exp(-dt*3);for(const f in g){let to=g[f];if(sk&&sk[f]&&phase!=='night')to=mix3(g[f],hex(sk[f]),sk.k);if(Array.isArray(to))env[f]=mix3(env[f],to,k);else env[f]=lerp(env[f],to,k);}}
const cur=()=>scene==='town'?PLACES[here]:null;

function ground(t){if(t.own)return null;if(t.mesh)return t.mesh;if(t.span)return bigGround(t);const n=150,W=56,D0=60,P=[],N=[],C=[],X=[],h=t.ground.h,lv=t.water?t.water.level:-99;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W,z=j/n*D0-44,e=.2;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=t.grass.map(hex);seed=11;let k=0,tries=0;
  while(k<3600&&tries++<18000){const x=rnd(-8,8),z=rnd(-8,7),y=h(x,z),col=t.ground.c(x,z);if(y<lv+.02||y<-.5||col[1]<col[0]*.96||t.avoid?.(x,z))continue;k++;const tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.09,.3),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.022,y,bz,bx+.022,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.2));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function bigGround(t){const{W,D,z0,nx,nz}=t.span,P=[],N=[],C=[],X=[],h=(x,z)=>t.ground.h(x,z);for(let j=0;j<=nz;j++)for(let i=0;i<=nx;i++){const x=(i/nx-.5)*W,z=z0+j/nz*D,e=.2;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<nz;j++)for(let i=0;i<nx;i++){const a=j*(nx+1)+i,b=a+nx+1;X.push(a,b,a+1,a+1,b,b+1);}
  const[c0,c1]=land_().gr.map(hex),s=seed;seed=11;const lawns=[];for(let q=0;q<7;q++){const GP=[],GN=[],GC=[],GS=[],GX=[];for(let k=0;k<2300;k++){const z=WSTOP[q]+rnd(-4.6,4.6),x=wx(z)+(rnd()<.5?-1:1)*(.45+Math.pow(rnd(),1.5)*7),y=h(x,z);if(y<-.01||t.avoid(x,z))continue;const col=t.ground.c(x,z);if(col[1]<col[0]*.93)continue;const tone=mix3(c0,c1,rnd());for(let b=0;b<4;b++){const v=GP.length/3,a=rnd(0,TAU),bh=rnd(.09,.3),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.022,y,bz,bx+.022,y,bz,bx+lx,y+bh,bz+lz);for(let w=0;w<3;w++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.2));GS.push(0,0,1);GX.push(v,v+1,v+2);}}lawns.push(mesh(GP,GN,GX,GC,GS));}
  seed=s;t.mesh={land:mesh(P,N,X,C),lawns};return t.mesh;}
function scenery(t){if(t.span||t.own)return null;if(t.scene)return t.scene;const s=seed;seed=29;t.scene=bake(()=>{t.far?.();if(t.hills)hills(t.hills);meadow(t,190,t.avoid);t.build();});seed=s;return t.scene;}

/* ---------- the valley map ---------- */
const SPOT={morning:[0,-.9],pray:[1.6,3.7],word:[-2.75,-.7],study:[-.25,1.05],trail:[-1.9,-2.9],table:[2.75,-.7],prayer:[-1.6,3.7],write:[-2.7,1.6],stones:[2.7,2],make:[1.9,-2.9],chapel:[0,-4.3]};
const ISLE=lathe([[.02,-1],[.34,-.8],[.55,-.5],[.86,-.3],[.97,-.1],[1,0]],44);
let VALLEY=null;
function valley(){if(VALLEY)return VALLEY;const s=seed;seed=51;
  VALLEY=bake(()=>{D(DISC,M(null,0,.45,0,0,0,0,4.4,1,5.6),'#8dbf55',{rim:.05});D(ISLE,M(null,0,.45,0,0,0,0,4.4,2.6,5.6),'#c08a5c',{rim:.35});D(DISC,M(null,0,.3,0,0,0,0,4.68,1,5.9),'#efdca4',{rim:0});
    for(let i=0;i<34;i++){const a=i/34*TAU,k=rnd(.9,1.06),x=cos(a)*4.3*k,z=sin(a)*5.45*k,r=rnd(.3,.62);D(DISC,M(null,x,.447,z,0,0,0,r),'#8dbf55',{rim:.05});D(DISC,M(null,x,.301+i*.0001,z,0,0,0,r+.24),'#efdca4',{rim:0});D(ISLE,M(null,x,.447,z,0,i,0,r,rnd(.7,1.5),r),'#b57f54',{rim:.35});}
    for(const id of ORDER){const a=SPOT.morning,b=SPOT[id],l=hyp(b[0]-a[0],b[1]-a[1]),n=Math.floor(l/.2);for(let k=1;k<n;k++)D(PEBBLE,M(null,lerp(a[0],b[0],k/n),.47,lerp(a[1],b[1],k/n),0,k,0,.085,.02,.075),'#f1dfb4',{noCast:true,em:.2});}
    for(let i=0;i<60;i++){const u=i/59,x=lerp(3.6,-3.7,u)+sin(u*9)*.35,z=lerp(-1.9,3.4,u)+cos(u*7)*.25;D(DISC,M(null,x,.455+i*.0002,z,0,0,0,.2+u*.09),'#6cc4de',{em:.3,gloss:1,noCast:true});}
    for(let i=0;i<240;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd()),x=cos(a)*r*4.1,z=sin(a)*r*5.2;if(ORDER.some(id=>hyp(x-SPOT[id][0],z-SPOT[id][1])<.95))continue;
      if(i%4===0)D(PEBBLE,M(null,x,.47,z,0,i,0,.07),pick(['#ffffff','#c9b0ff','#ffd23c']),{em:.3});else{rod(null,[x,.45,z],[x,.6,z],.025,'#70492c');canopy(x,.72,z,rnd(.13,.23),pick([['#5f8a58','#82a672'],['#3f6b47','#4f7f52'],['#8aa878','#a3bc8c']]),12,.95,.05);}}
    const at=(id,fn)=>{const[x,z]=SPOT[id];fn(x,z);};
    at('morning',(x,z)=>{D(PUFF,M(null,x,.45,z-.3,0,0,0,.55,.38,.45),'#7fae55');cross_(x,.75,z-.3,.8);for(const s of[-1,1])lantern(x+s*.55,.47,z+.1,true);});
    at('word',(x,z)=>{D(DISC,M(null,x+.2,.47,z+.15,0,0,0,.55,1,.42),'#6cc4de',{em:.3,gloss:1});olive(x-.25,z-.25,.6,.45);D(BOX,M(null,x+.45,.55,z+.4,.4,0,0,.22,.03,.15),'#fff9e8',{em:.3});});
    at('table',(x,z)=>{D(BOX,M(null,x,.78,z,0,0,0,.46,.04,.24),'#a9794c');for(const s of[-1,1])D(BOX,M(null,x+s*.38,.6,z,0,0,0,.04,.16,.18),'#6e4a33');D(PUFF,M(null,x-.15,.89,z,0,0,0,.14,.08,.11),'#d99a52');D(CUP,M(null,x+.18,.82,z,0,0,0,.5),'#c9b05a',{gloss:1});});
    at('prayer',(x,z)=>{D(DISC,M(null,x,.47,z-.2,0,0,0,.7,1,.5),'#5a78b8',{em:.3,gloss:1});for(const[a,b]of[[-.4,.2],[0,-.1],[.4,.25]]){rod(null,[x+a,.45,z+b],[x+a,.8,z+b],.02,'#5a4632');lantern(x+a,.8,z+b,true);}});
    at('trail',(x,z)=>{D(lathe([[.9,0],[.55,.55],[.25,1],[.02,1.3]],12),M(null,x,.45,z-.2),'#8a9a98',{rim:.4});D(lathe([[.26,.99],[.14,1.17],[.02,1.33]],12),M(null,x,.45,z-.2),'#ffffff',{em:.3});for(let i=0;i<5;i++)D(PEBBLE,M(null,x-.55+i*.17,.5+i*.12,z+.5-i*.13,0,0,0,.1,.04,.08),'#f2bc55');});
    at('pray',(x,z)=>{D(DISC,M(null,x,.47,z-.3,0,0,0,.6,1,.4),'#5a78b8',{em:.3,gloss:1});for(let i=0;i<=10;i++){const t=PI*i/10;D(PEBBLE,M(null,x+cos(t)*.42,.95+sin(t)*.36,z,0,0,t,.1,.09,.1),'#e0d4be');}for(const s of[-1,1])for(let j=0;j<3;j++)D(PEBBLE,M(null,x+s*.42,.52+j*.16,z,0,j,0,.11,.09,.11),'#e0d4be');flame(x,.62,z+.1,1.6);});
    at('study',(x,z)=>{rod(null,[x,.45,z],[x,.95,z],.07,'#8a6246');canopy(x,1.25,z,.44,['#5fae4c','#7cc45c'],50,.9,.08);for(let i=0;i<5;i++)BALL(null,x-.3+i*.15,1.12+(i%2)*.22,z+.4,.06,.06,.06,'#ffb02e');});
    at('make',(x,z)=>{for(const s of[-1,1])rod(null,[x+s*.34,.45,z+.1],[x+s*.08,1.5,z-.1],.03,'#8a5a36');D(BOX,M(null,x,1.02,z+.06,-.08,0,0,.26,.36,.02),'#f0b3c4',{em:.4});D(BOX,M(null,x,.84,z+.09,-.08,0,0,.26,.16,.02),'#6f5aa8',{em:.3});for(let i=0;i<4;i++)BALL(null,x-.36+i*.24,.52,z+.4,.07,.07,.07,['#ff8f6a','#ffd23c','#8fb4ff','#9fd06a'][i]);});
    at('write',(x,z)=>{D(BOX,M(null,x,.85,z,-.15,0,0,.34,.36,.03),'#8a5a36');D(BOX,M(null,x,.86,z+.03,-.15,0,0,.3,.31,.03),'#fffaf0',{em:.3});for(let i=0;i<3;i++)D(BOX,M(null,x,.98-i*.12,z+.075-i*.02,-.15,0,0,.2,.012,.01),'#6b5f8a');lantern(x+.5,.47,z+.15,true);});
    at('stones',(x,z)=>{for(const[a,b,s]of[[-.25,0,.26],[.2,.05,.24],[0,.26,.2],[0,.46,.14]])D(PEBBLE,M(null,x+a,.56+b,z,0,a*9,0,s,s*.72,s),'#cfc0ae');});
    at('chapel',(x,z)=>{D(BOX,M(null,x,.75,z,0,0,0,.34,.3,.24),'#fbf5e8');D(BEAK,M(null,x,1.04,z,0,PI/4,0,.55,.34,.42),'#8a4f46');D(BOX,M(null,x,1.2,z,0,0,0,.09,.2,.09),'#fbf5e8');cross_(x,1.4,z,.35,'#d9a441');});});
  seed=s;return VALLEY;}
function mapScene(){stampMesh(valley(),I());clouds();
  for(const[x,y,z,sc]of[[-5.6,.6,-4,.7],[5.8,.2,1.5,.8],[-5.2,-.3,5.4,.6]])for(const g of cloudProto())D(g.mesh,M(null,x+sin(T*.2+z)*.25,y,z,0,0,0,sc),[1,1,1],g.o);
  butterfly(0,1.4,1,1,'#ffd27a');for(const id of['morning','prayer','chapel']){const[x,z]=SPOT[id];dot_([x,1,z],hex('#ffd27a'),.3+.15*sin(T*2+x),1.2,0);}
  const[x,z]=SPOT[here&&SPOT[here]?here:'morning'],y=2.1+abs(sin(T*3))*.14;D(BEAK,M(null,x,y,z,PI,T,0,.14,.26,.14),'#f2bc55',{em:.6});}

/* ---------- words ---------- */
let bubbleT=0,bubbleAt=[0,2,0];
function say(s,p,sec=3){const b=$('bubble');b.textContent=s;bubbleAt=p;b.classList.remove('on');void b.offsetWidth;b.classList.add('on');bubbleT=T+sec;}
const zTop=()=>[zuri.x,zuri.y+1.45,zuri.z];
const rip=new Float32Array(16).fill(-99);let ripI=0;function ripple(x,z){rip.set([x,z,T,0],ripI*4);ripI=(ripI+1)%4;}
/* ---------- moving between places: up through the clouds and down again ---------- */
let fly=null,cueT=0;
const PUFFS=Array.from({length:26},(_,i)=>[(i*.618)%1,(i*.383+.1)%1,.28+((i*.77)%1)*.35]);
function wipe(fn){if(REDUCED||window.__world?.manual)return fn();fly={t:0,fn,done:false};cam.dist.t=cam.dist.x+11;cam.pitch.t=.85;}
function drawFly(dt){if(!fly)return;fly.t+=dt;if(!fly.done&&fly.t>.5){fly.done=true;fly.fn();}const k=fly.t<.5?fly.t/.5:max(0,1-(fly.t-.56)/.7);if(fly.t>1.3){fly=null;return;}
  const W=stage.clientWidth,H=stage.clientHeight,a=ease(clamp(k,0,1));L.fillStyle=`rgba(255,244,226,${a*a*.92})`;L.fillRect(0,0,W,H);
  for(const[x,y,r]of PUFFS){const push=(fly.t-.5)*1.4,px=(x+(x-.5)*push)*W,py=(y+(y-.5)*push)*H,R=r*W*(.5+a*.8),g=L.createRadialGradient(px,py,0,px,py,R);g.addColorStop(0,`rgba(255,250,240,${a})`);g.addColorStop(1,'rgba(255,250,240,0)');L.fillStyle=g;L.fillRect(px-R,py-R,R*2,R*2);}}
function showSay(){const e=$('says');if(e)e.textContent=scene==='town'&&LS.pages().length?LS.page()?.say||'':'';}
function snapCam(o){for(const k in o){cam[k].x=cam[k].t=o[k];cam[k].v=0;}}
function show(id){parts.length=0;$('bubble').classList.remove('on');bubbleT=0;hold=null;if(here==='walk'&&id!=='walk'&&!$('walk').hidden)closeWalk();if(IM.id&&IM.id!==id)IM.shut();
  if(!PLACES[id]){scene='map';snapCam({tx:0,ty:0,tz:.2,dist:19.6,pitch:1.02,yaw:0,fov:.96,shift:-.03});if(!REDUCED){cam.dist.x=28;cam.pitch.x=.7;}paint();return;}
  scene='town';here=id;const t=PLACES[id];mini=false;const c=t.cam||{};LS.pop=null;LS.turn.on=false;LS.drag=0;
  if(!IMW[id]&&id!=='walk'){if(!picked)phase=placeHour(id);if(!t.S.met){t.S.met=1;}}
  snapCam({tx:0,ty:c.ty??.75,tz:c.tz??-.5,dist:c.dist??14.6,pitch:c.pitch??.5,yaw:0,fov:.96,shift:.2});scenery(t);ground(t);if(!REDUCED){cam.dist.x=(c.dist??14.6)+7;cam.pitch.x=(c.pitch??.5)+.3;cam.yaw.x=-.55;}LS.poke.x=REDUCED?0:3;
  if(window.__world?.manual||REDUCED){for(const f of['top','mid','hor','sunC','lit','sky','gnd','rim','night','dir','w'])env[f]=TIMES[phase][f];blendEnv(9);}
  [zuri.x,zuri.z]=t.start;zuri.y=t.own?0:t.ground.h(zuri.x,zuri.z);zuri.hop=null;zuri.mood='happy';zuri.prop=id==='word'?'book':id==='prayer'?'lantern':null;zuri.wave=1.6;zuri.face=0;
  t.S.sun=.4;cueT=T+7;
  setTimeout(()=>{if(here===id&&scene==='town'&&!UI.stack.length){zuri.mood='open';if(!IMW[id]&&id!=='walk'&&!greeted[id]){greeted[id]=1;say(id==='morning'&&phase==='night'?'You made it to evening.':t.hello,zTop(),2.8);}}},900);paint();}
function travel(id){if(id==='walk')return enterWalk(0);if(IMW[id])return IM.open(id);if(scene==='town'&&id===here)return;beep(523,.5,.04);beep(784,.6,.03,.12);wipe(()=>{try{history.replaceState(history.state,'','#'+id);}catch(e){}show(id);});}
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if(id==='walk'){if(here!=='walk')enterWalk(0);return;}if(IMW[id]){if(here!==id)IM.open(id);return;}if(id&&(id==='map'?scene!=='map':PLACES[id]&&id!==here))show(id);});

/* ---------- the card at the bottom ---------- */
const btn=(a,l,go_,x='')=>`<button class="btn${go_?' go':''}" data-a="${a}" data-x="${esc(x)}">${l}</button>`;
const open_=(x,l,go_)=>btn('open',l,go_,x),PRAY=(l,go_)=>btn('pray',l,go_),app_=(x,l,go_)=>btn('app',l,go_,x);
const ACT={open:k=>openScreen(k),pray:()=>enterPray(),app:x=>toastApp(x),walk:i=>enterWalk(+i||0),go:id=>travel(id),listen:()=>enterWalk(1,()=>WK.listen(1))};
/* one door to all of it from Faith home and the map */
ACT.write=x=>x==='all'?FM.open():IM.open('write',x?{kind:x}:{view:'pick'});ACT.church=x=>IM.open('church',x?{view:x}:{});ACT.im=x=>IM.open(x);ACT.any=x=>goAny(x);
ACT.vcard=()=>IM.open('make',{source:'VERSE',ref:VERSE.ref});ACT.scard=()=>{const s=F().stones[LS.at()];IM.open('make',{source:'TESTIMONY',text:s.story,vibe:'Celebratory'});};ACT.mcard=()=>{const s=F().sermons[LS.at()];IM.open('make',{source:'SERMON_NOTE',text:s.points[0]});};
ACT.guide=()=>IM.open('study',{ref:parseRef('John 3:16-17')});ACT.planread=()=>IM.open('trail',{view:'read'});ACT.plans=()=>IM.open('trail',{view:'choose'});
Object.assign(DO,{
  hide(){MEMORY.level=MEMORY.level<3?MEMORY.level+1:0;MEMORY.got=0;LS.open(1);beep(700-MEMORY.level*90,.3);for(let i=0;i<3;i++)ripple(rnd(-2,2),rnd(0,1.2));burst([0,.3,.6],['#9fd06a','#d6e88a','#ffffff'],MEMORY.level?26:30,{v:1.4,up:1});paint();},
  showAll(){MEMORY.level=0;MEMORY.got=0;chime();paint();},
  prayed(id){const i=F().people.findIndex(p=>p.id===id),p=F().people[i];if(p.last===TODAY)return;p.last=TODAY;LS.open(i);chime();if(here==='prayer')burst([(i-1)*1.35,1.1,.8],['#ffe08a','#ffffff','#ffb45e'],40,{g:-1});UI.toast(`Prayed for ${p.name}`);paint();},
  answered(id){const r=F().requests.find(x=>x.id===id);if(!r||r.answered)return;r.answered=TODAY;const S=PLACES.prayer.S,[x,z]=[(F().requests.indexOf(r)-1.5)*.72,1.75];(S.sky||(S.sky=[])).push({x,z,t:T});S.req=null;
    F().stones.unshift({id:'s-'+id,title:r.title,story:'Answered today. Add the story while you still remember it.',rejoiced:false});chime();burst([x,.5,z],['#ffd27a','#ffffff','#ff8fb3'],40,{up:1.3,g:-1});cam.pitch.t=.12;cam.ty.t=2.9;setTimeout(()=>{if(here==='prayer'){cam.pitch.t=.21;cam.ty.t=2.25;}},3600);UI.toast('Answered. A new stone is in Remembrance');paint();},
  rejoice(){const i=PLACES.stones.S.pg||0,s=F().stones[i];if(!s)return;s.rejoiced=!s.rejoiced;if(s.rejoiced){chime();burst([0,3,-1.4],['#ffd23c','#ff8fb3','#ffffff','#ffb45e'],60,{up:1.3,v:1.7});zuri.sq.v+=7;zuri.wave=1.6;}paint();},
  ring(){bellS.v+=6;bellS.rung=T;[523,392,523,659].forEach((f,i)=>beep(f,1.2,.08,i*.42));burst([0,7,-1.3],['#ffd27a','#ffffff'],26,{g:-1});for(let i=0;i<10;i++)parts.push({p:[rnd(-.4,.4),7,-1.6],v:[rnd(-1.4,1.4),rnd(.4,1.4),rnd(.2,1)],g:-.2,life:3,age:0,c:hex('#ffffff'),s:.09,k:1});setTimeout(()=>{if(here==='chapel'&&scene==='town')IM.open('church',{view:'ready'});},REDUCED?100:1700);}});
const DOCK=ORDER.map(id=>{const b=document.createElement('button');b.onclick=()=>travel(id);$('dock').appendChild(b);return b;});
const TAGS=ORDER.map(id=>{const e=document.createElement('button');e.className='tag';e.onclick=()=>travel(id);$('tags').appendChild(e);return e;});
const card_=()=>{const t=PLACES[here],n=LS.pages().length,p=LS.page(),i=LS.at();return`<div class="pgr">${n>1?`<button data-pg="-1" aria-label="Previous page">${icon('left')}</button>`:''}<h2>${esc(p.name)}</h2>${n>1?`<button data-pg="1" aria-label="Next page, ${i+1} of ${n}">${icon('right')}</button>`:''}</div><div class="row">${p.acts()}</div>${t.extra?t.extra():''}`;};
function paint(){const p=$('panel');
  DOCK.forEach((b,i)=>{const id=ORDER[i];b.innerHTML=ic(id)+'<span>'+PLACES[id].name+'</span>';const on=scene==='town'&&id===here;if(on){b.setAttribute('aria-current','page');$('dock').scrollTo({left:b.offsetLeft-$('dock').clientWidth/2+b.offsetWidth/2,behavior:REDUCED?'auto':'smooth'});}else b.removeAttribute('aria-current');});
  TAGS.forEach((e,i)=>{e.innerHTML=ic(ORDER[i])+PLACES[ORDER[i]].name;});
  $('timeb').innerHTML=ic((HOURS[phase]||HOURS.day)[0]);$('mapb').style.display=scene==='town'?'':'none';
  const cue=$('cue');cue.textContent=scene==='map'?'Tap a place':here==='morning'&&phase==='night'?'Swipe the banner · tap a lamp':PLACES[here]?.cue||'';cue.classList.toggle('off',!cue.textContent||scene==='town'&&(IMW[here]||here==='walk'||T>cueT));showSay();
  if(scene==='map'){p.classList.add('off');$('badge').innerHTML=ic('map');$('head').textContent='Still Waters';$('when').textContent=fmt(TODAY,{weekday:'long',day:'numeric',month:'long'});return;}
  if(IMW[here]||here==='walk'){p.classList.add('off');return;}
  const t=PLACES[here];$('badge').innerHTML=ic(here);$('head').textContent=t.name;$('when').textContent=here==='morning'?HOURS[phase][1]+' · '+fmt(TODAY,{weekday:'long'}):t.line;
  p.innerHTML=`<button id="grab" data-a="mini" data-x="" aria-label="${mini?'Show the card':'Hide the card and look around'}"><i></i></button><div id="body">${card_()}</div>`;p.classList.toggle('min',mini);p.classList.remove('off');
  p.querySelectorAll('[data-a]').forEach(b=>b.onclick=()=>{const a=b.dataset.a;if(a==='mini'){mini=!mini;paint();}else ACT[a](b.dataset.x);});
  p.querySelectorAll('[data-pg]').forEach(b=>b.onclick=()=>LS.go(+b.dataset.pg));p.querySelectorAll('[data-do]').forEach(b=>b.onclick=()=>DO[b.dataset.do](b.dataset.x));frame();}
function frame(){if((IMW[here]||here==='walk')&&scene==='town')return;if(scene==='town')cam.shift.t=clamp(($('sheet').offsetHeight-34)/(stage.clientHeight||844)*.8,0,.38);}
UI.onClose=()=>paint();
$('menub').innerHTML=icon('menu');$('menub').onclick=()=>FM.open();$('mapb').innerHTML=ic('map');$('sound').innerHTML=ic('sound');$('mapb').onclick=()=>{beep(440,.1);wipe(()=>show('map'));};
$('timeb').onclick=()=>{const k=Object.keys(TIMES);picked=true;phase=k[(k.indexOf(phase)+1)%k.length];paint();UI.toast(HOURS[phase][1]);beep(440,.2);};
$('sound').onclick=()=>{soundOn=!soundOn;$('sound').setAttribute('aria-label',soundOn?'Sound on':'Sound off');$('sound').classList.toggle('on',soundOn);chime();};
addEventListener('keydown',e=>{if(UI.stack.length||IM.id||here==='walk'||e.target.matches('input,textarea'))return;if(e.key==='ArrowRight'||e.key==='ArrowLeft')return LS.go(e.key==='ArrowRight'?1:-1);if(e.key>='1'&&e.key<='9'&&ORDER[+e.key-1])travel(ORDER[+e.key-1]);});

/* ---------- camera and touch ---------- */
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(REDUCED?0:sin(T*.18)*.04),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  cam.eye=[t[0]+sin(yaw)*cos(p)*d,max(.6,t[1]+sin(p)*d),t[2]+cos(yaw)*cos(p)*d];cam.f=norm(sub(t,cam.eye));cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const P=persp(cam.fov.x,cv.width/cv.height,.3,240);P[9]=-cam.shift.x;cam.vp=mul(P,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return[(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}
let down=null,hold=null,pinch=0,trail=[];
const pts=new Map();
const at=e=>{const r=stage.getBoundingClientRect();return[e.clientX-r.left,e.clientY-r.top];};
function hit(x,y){const near=(p,r)=>{const s=project(p);return s?hyp(s[0]-x,s[1]-y)/r:9;};return cur()?cur().taps().map(h=>[near(h.p,h.r),h]).filter(h=>h[0]<1).sort((a,b)=>a[0]-b[0])[0]?.[1]:null;}
function ray(x,y){const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th;return norm(add(add(cam.f,cam.r,nx),cam.u,ny));}
function groundAt(x,y){const t=cur(),dir=ray(x,y),lv=t.water?t.water.level:-99;for(let s=2;s<60;s+=.08){const p=add(cam.eye,dir,s),g=t.ground.h(p[0],p[2]);if(p[1]<=max(g,lv))return{p,water:g<lv};}return null;}
stage.addEventListener('pointerdown',e=>{if(e.target.closest('button,#sheet,#screens,#walk .card,#walk .wtop,#w-pop,#w-play,#im-sheet,#im-pop,#im-play'))return;const[x,y]=at(e);pts.set(e.pointerId,[x,y]);
  if(pts.size===2){const[a,b]=[...pts.values()];pinch=hyp(a[0]-b[0],a[1]-b[1]);down=null;hold=null;return;}
  const h=scene==='town'?hit(x,y):null;down={x,y,yaw:cam.yaw.t,pitch:cam.pitch.t,moved:false,h,mode:h?.sun?'sun':h?.pull?'pull':!h&&scene==='town'&&LS.uv(x,y)?'page':'look',sun:cur()?.S.sun||0};
  if(h?.hold&&down.mode==='look'){hold={h,k:0,x,y};$('bubble').classList.remove('on');bubbleT=0;beep(392,.8,.03);}});
addEventListener('pointermove',e=>{if(!pts.has(e.pointerId))return;const[x,y]=at(e);pts.set(e.pointerId,[x,y]);
  if(pts.size===2){const[a,b]=[...pts.values()],d=hyp(a[0]-b[0],a[1]-b[1]);if(pinch){if(IM.id)IM.zoom=clamp(IM.zoom*pinch/d,.6,1.5);else cam.dist.t=clamp(cam.dist.t*pinch/d,7,20);}pinch=d;return;}
  if(!down)return;const dx=x-down.x,dy=y-down.y;if(hyp(dx,dy)>9){down.moved=true;if(hold){hold=null;if(cur())cur().S.h=null;}}if(!down.moved)return;
  if(down.mode==='sun'){const S=cur().S;S.sun=clamp(down.sun-dy/260,0,1);picked=false;phase=clockHour()==='night'?'night':'dawn';if(S.sun>=1&&!S.risen){S.risen=1;chime();burst(add(S.sp,[0,0,.4]),['#ffe08a','#ffffff'],30,{g:-1,v:2});}return;}
  if(down.mode==='page'){if(abs(dx)<abs(dy)*.8&&!LS.drag)down.mode='look';else{if(LS.pages().length>1&&!LS.turn.on)LS.drag=clamp(dx/260,-.48,.48);return;}}
  if(down.mode==='pull'){bellS.pull=clamp(dy/110,0,1);if(bellS.pull>=1){down=null;bellS.pull=0;DO.ring();}return;}
  if(scene==='town'&&!cur().own){const g=groundAt(x,y);if(g){if(g.water){if(T-(down.rt||0)>.12){down.rt=T;ripple(g.p[0],g.p[2]);}}else if(!REDUCED&&rnd()<.5)parts.push({p:[g.p[0],g.p[1]+.1,g.p[2]],v:[rnd(-.3,.3),rnd(.3,.9),rnd(-.3,.3)],g:-.6,life:1,age:0,c:hex(pick(['#fff1c0','#ffd9ec','#d6e88a'])),s:.08,k:2});}}
  if(IM.id&&scene==='town'){if(IM.w.drag?.(dx,dy,down))return;IM.look=clamp((down.look0??=IM.look)-dx*.0055,-.9,.9);IM.lookY=clamp((down.lookY0??=IM.lookY)+dy*.002,-.2,.4);return;}if(here==='walk'&&scene==='town'){WK.look=clamp(-dx*.0045,-.6,.6);return;}const lim=scene==='map'?.5:1.15;cam.yaw.t=clamp(down.yaw-dx*.0055,-lim,lim);if(scene==='town')cam.pitch.t=clamp(down.pitch+dy*.0026,.16,.95);});
function up(e){if(!pts.has(e.pointerId))return;pts.delete(e.pointerId);pinch=0;bellS.pull=0;const d=down;down=null;if(LS.drag){const g=LS.drag;if(abs(g)>.13)LS.go(g<0?1:-1);else LS.drag=0;}const was=hold;hold=null;if(cur())cur().S.h=null;
  if(!d||d.moved)return;if(was&&was.k>.25)return;const[x,y]=at(e);tap(x,y);}
addEventListener('pointerup',up);addEventListener('pointercancel',e=>{pts.delete(e.pointerId);down=null;hold=null;bellS.pull=0;LS.drag=0;});
stage.addEventListener('wheel',e=>{if(e.target.closest('#sheet,#screens,#walk,#im-sheet,#im-pop')||scene!=='town')return;if(IM.id){if(IM.w.wheel)IM.w.wheel(e.deltaY);else IM.zoom=clamp(IM.zoom+e.deltaY*.0008,.6,1.5);return;}cam.dist.t=clamp(cam.dist.t+e.deltaY*.01,7,20);},{passive:true});
stage.addEventListener('contextmenu',e=>e.preventDefault());
function tap(x,y){const near=(p,r)=>{const s=project(p);return s?hyp(s[0]-x,s[1]-y)/r:9;};
  if(scene==='map'){for(const id of ORDER){const[a,b]=SPOT[id];if(near([a,.9,b],42)<1)return travel(id);}return;}
  if(near([zuri.x,zuri.y+.55,zuri.z],34)<1){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.4;return say(IM.id&&IM.w.hello?IM.w.hello():PLACES[here].hello,zTop(),2.4);}
  if(here!=='walk'&&!IM.id&&!hit(x,y)&&LS.tap(x,y))return;const h=hit(x,y);if(h){if(h.tap){beep(660,.1);h.tap();}return;}
  if(cur().own)return;const g=groundAt(x,y);if(!g){burst(add(cam.eye,ray(x,y),10),['#ffffff','#fff1c0'],8,{g:0,v:.5,up:.2});return;}
  const[px,,pz]=g.p;if(g.water){ripple(px,pz);beep(520,.2);burst(g.p,['#bfe6ff','#ffffff'],8,{v:.4,up:.6});return;}
  burst([px,g.p[1]+.05,pz],['#d6e88a','#ffd9ec','#ffffff'],10,{v:.5,up:.5});if(here==='walk'||IM.id||pz<-.3||abs(px)>3.5||pz>3.5)return;hopTo(px,pz);}
function hopTo(x,z){const y=cur().ground.h(x,z);zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,y,z],t:0,d:clamp(hyp(x-zuri.x,z-zuri.z)*.16,.34,.9)};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}

/* ---------- time passing and drawing ---------- */
function update(dt){T+=dt;STILL.tick(dt);watchSpeed(dt);airTick(dt);holdTick(dt);if(scene==='town'&&here==='walk')WK.tick(dt);else if(scene==='town'&&IM.id)IM.tick(dt);else if(scene==='town'&&PLACES[here]?.screen)LS.tick(dt);if(cueT&&T>cueT){cueT=0;$('cue').classList.add('off');}const dark=env.night>.5;if(dark!==stage.classList.contains('dark'))stage.classList.toggle('dark',dark);blendEnv(dt);updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);
  const t=cur();if(t){const h=zuri.hop;if(h){h.t+=dt;const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=lerp(h.from[1],h.to[1],k)+sin(k*PI)*.7;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;}}
    if(hold){hold.k=min(1,hold.k+dt/hold.h.hold.s);t.S.h={id:hold.h.id,k:hold.k};if(!REDUCED&&rnd()<.5)parts.push({p:[hold.h.p[0]+rnd(-.5,.5),hold.h.p[1]-.4,hold.h.p[2]+rnd(-.3,.3)],v:[0,rnd(.4,1),0],g:0,life:1.1,age:0,c:hex('#ffe29a'),s:.07,k:2});
      if(hold.k>=1){const d=hold.h.hold.done;hold=null;down=null;t.S.h=null;d();}}
    if(!REDUCED&&t.water&&rnd()<dt*1.1){const[x,,z,sx,sz]=t.water.pools[(rnd()*t.water.pools.length)|0];ripple(x+rnd(-.6,.6)*sx,z+rnd(-.6,.6)*sz);}
    drift(dt,t.drift);}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.sway!==undefined)q.p[0]+=sin(T*2+q.sway)*dt*.35;if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;$('bubble').classList.remove('on');}}
function world3(){const t=cur();if(!t){mapScene();return;}
  if(t.own){t.own();if(pass!=='glass'&&!t.noZuri)drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw,0,.8));return;}
  const g=ground(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});if(g.lawns)g.lawns.forEach((m,i)=>{if(abs(i-WK.u)<1.6)D(m,I(),[1,1,1],{wind:.065,rim:0,noCast:true});});else D(g.grass,I(),[1,1,1],{wind:.065,rim:0,noCast:true});if(t.scenery_)t.scenery_();else stampMesh(scenery(t),I());clouds();birds();{const s=seed;seed=83;t.draw(t.S);seed=s;if(t.screen)LS.draw();}
  if(pass!=='glass')drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,.8));}
function render(){resize();updateCam(0);const t=cur();
  const sun=norm(env.dir),c=[cam.tx.x,0,cam.tz.x-(scene==='town'?1.5:0)],size=scene==='map'?8:9.5,lvp=mul(ortho(size,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);PD=[];pass='shadow';world3();PD=[];
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u,low=phase==='dusk'||phase==='dawn',side=phase==='dawn'?9:-9,sunAt=(az,el)=>{const a=az*PI/180,e=el*PI/180;return[sin(a)*cos(e),sin(e),-cos(a)*cos(e)];};gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  const sunDir=scene==='town'&&cur().S?.sp&&env.night<.5&&(here==='morning'||IM.id)?norm(sub(cur().S.sp,cam.eye)):sunAt(low?side:14,low?3:12);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,sunDir);gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,sunAt(8,5));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=scene==='map'?[70,110]:t?.fog?t.fog():[cam.dist.x+11,cam.dist.x+52],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  const pl=IM.id&&scene==='town'?IM.w.light?.():here==='walk'&&scene==='town'?cur().light():null,lamp=here==='prayer'?[0,1.2,1]:[0,1.8,.6],warm=max(env.night,here==='prayer'?.5:0);
  gl.uniform3fv(l.uLP,pl?pl.p:lamp);gl.uniform3fv(l.uLC,pl?pl.c:[1.6*warm,1.1*warm,.5*warm]);
  SIGNS=[];pass='main';world3();
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fogR);gl.uniform1i(q.uTex,1);
  const lightC=mix3([1.04,1,.94],[.56,.62,.9],env.night);
  for(const s of SIGNS){const tx=tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lightC,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}
  gl.activeTexture(gl.TEXTURE0);if(TEX.size>110){for(const[k,v]of TEX){gl.deleteTexture(v);TEX.delete(k);if(TEX.size<=80)break;}}
  if(scene==='map'||t?.water){const w=WATER2.u,dir=sunAt(low?side:14,low?5:14);gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.55));gl.uniform3fv(w.uSun,dir);gl.uniform3fv(w.uSunC,env.sunC);gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
    for(const[x,y,z,sx,sz]of scene==='map'?[[0,-1.3,0,46,46]]:t.water.pools){gl.uniformMatrix4fv(w.uM,false,M(null,x,y,z,0,0,0,sx,1,sz));gl.drawElements(gl.TRIANGLES,DISC.n,gl.UNSIGNED_SHORT,0);}}
  gl.useProgram(LIT.p);const kept=PD;PD=[];pass='glass';gl.depthMask(false);world3();gl.depthMask(true);PD=kept;
  if(env.night>.05&&scene==='town'&&!t.noFly)for(let i=0;i<40;i++){const x=(here==='walk'||t.own?cam.tx.x:0)+sin(i*12.9+T*.2)*5,z=(here==='walk'||t.own?cam.tz.x:0)+cos(i*7.7+T*.17)*4.5-.5,y=(here==='walk'?WK.y(cam.tz.x):0)+.4+((i*.37)%2.4)+sin(T+i)*.2;dot_([x,y,z],hex('#ffd45e'),env.night*(.3+.3*sin(T*2+i)),.28,0);dot_([x,y,z],hex('#fff4c0'),env.night*.9,.05,1);}
  for(const p of parts)dot_(p.p,p.c,min(1,(1-p.age/p.life)*1.6)*min(1,p.age*3+.2),p.s,p.k);flush(env.night>.3||here==='prayer');
  /* shafts of light when the sun is in the picture */
  const s=scene==='town'?project(add(cam.eye,sunDir,60)):null,W=stage.clientWidth,H=stage.clientHeight;
  finish(.54+cam.shift.x*.5,scene==='map'?.5:here==='walk'?.45:t?.tilt??.6,s&&{x:s[0]/W,y:1-s[1]/H,k:(1-env.night)*(t?.ray??(low?.4:.2)),c:env.sunC});LS.flushLate(fogR);L.clearRect(0,0,W,H);
  if(hold&&hold.k>.04){const p=project(hold.h.p);if(p){L.lineCap='round';L.lineWidth=7;L.strokeStyle='rgba(20,14,40,.45)';L.beginPath();L.arc(p[0],p[1],36,0,TAU);L.stroke();L.strokeStyle='#ffd15c';L.beginPath();L.arc(p[0],p[1],36,-PI/2,-PI/2+hold.k*TAU);L.stroke();
    L.font='600 13px Inter,sans-serif';L.textAlign='center';const tw=L.measureText(hold.h.hold.label).width+22,tx=clamp(p[0],tw/2+8,W-tw/2-8);L.fillStyle='rgba(20,14,40,.72)';L.beginPath();L.roundRect?.(tx-tw/2,p[1]-76,tw,27,13);L.fill();L.fillStyle='#fff';L.fillText(hold.h.hold.label,tx,p[1]-58);}}
  TAGS.forEach((e,i)=>{const id=ORDER[i];if(scene!=='map'){e.style.display='none';return;}const[x,z]=SPOT[id],s=project([x,.45,z+.62]);if(!s)return;e.style.display='';e.classList.toggle('here',id===here);const half=e.offsetWidth/2+4;e.style.left=clamp(s[0],half,W-half)+'px';e.style.top=s[1]+'px';});
  const b=$('bubble'),bp=project(bubbleAt);if(bp){const half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,W-half)+'px';b.style.top=clamp(bp[1],150,H*.62)+'px';}}
let last=null;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!window.__world.manual){update(dt);if(!(UI.stack.length&&now-UI.at>900)){render();drawFly(dt);}}requestAnimationFrame(loop);}
function start(data){const id=location.hash.slice(1)||data?.here||'morning';if(IMW[id]){here='morning';IM.open(id);}else if(id==='walk'){here='table';enterWalk(0);}else show(PLACES[id]||id==='map'?id:'morning');requestAnimationFrame(loop);}
window.__world={state:()=>IM.w?.S,manual:false,step(s){this.manual=true;for(let t=0;t<s;t+=1/30){update(1/30);render();}},show,travel,tap,project,get here(){return here;}};
window.claude?.hot?.snapshot?.(()=>({here:scene==='town'?here:null}));
window.claude?.hot?.ready?window.claude.hot.ready(start):start(window.claude?.hot?.data);
