'use strict';
/* Pages, camera, travel, the world map and drawing. */
let here=null,scene='map',ride=null,env;
const cam={tx:spring(0,18,8),ty:spring(1,18,8),tz:spring(0,18,8),dist:spring(15,14,7),pitch:spring(.32,14,7),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(0,30,10),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};

/* ---------- time of day ---------- */
const TIMES={day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 dusk:{top:'#2b2a66',mid:'#a2497a',hor:'#ff9d52',sunC:'#ffb45e',lit:'#d8743f',sky:'#6a548a',gnd:'#3a2830',rim:'#ff9a62',night:.35,dir:[-.55,.34,.6],w:'#2c2f5c'},
 night:{top:'#04041a',mid:'#151550',hor:'#3f3474',sunC:'#000000',lit:'#4a5c99',sky:'#3b4a82',gnd:'#1c1c34',rim:'#7f8dff',night:1,dir:[.35,.7,.55],w:'#0e1440'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
let timeName='day';env=JSON.parse(JSON.stringify(TIMES.day));
const cur=()=>scene==='town'?PLACES[here]:null;
const state=()=>PLACES[here].S;
function blendEnv(dt){const S=cur()?.S,g=WX.shade(TIMES[S&&(S.sky)?'night':timeName],S),k=1-Math.exp(-dt*2.4);for(const f in g){if(Array.isArray(g[f]))env[f]=mix3(env[f],g[f],k);else env[f]=lerp(env[f],g[f],k);}}
for(const id in PLACES){const S={hit:{},g:grow(),done:{},book:spring(0,30,8),flip:0,ink:1,inkTo:1,page:[['Walked the long','way home today.','Didn’t check','anything until','the gate.'],['Mum called.','We laughed about','the old radio.','A good day.']],gate:spring(0,30,9),lid:spring(0,40,7),day:3,bx:spring(0,6,4.6),bz:spring(0,6,4.6),ry:1.2,step:0,t:0};
  if(id==='journeys'){const[x,z]=POSTS[2];S.bx=spring(x*.45,6,4.6);S.bz=spring(z+.55,6,4.6);}PLACES[id].S=S;}

/* ---------- ground, grass and baked scenery, built once per place ---------- */
function ground(t){if(t.mesh)return t.mesh;const n=150,W=56,D0=60,P=[],N=[],C=[],X=[],h=t.ground.h;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W,z=j/n*D0-44,e=.2;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=t.grass.map(hex);seed=11;let k=0,tries=0;const lv=t.water?t.water.level:-99;
  while(k<2100&&tries++<12000){const x=rnd(-8,8),z=rnd(-8,7),y=h(x,z),col=t.ground.c(x,z);if(y<lv+.02||col[1]<col[0]*.96||t.avoid?.(x,z))continue;k++;const tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.08,.27),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.024,y,bz,bx+.024,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function scenery(t){if(t.scene)return t.scene;const s=seed;seed=29;
  t.scene=bake(()=>{hills(t.hills,undefined,t.hillsAt);meadow(t,170,t.avoid);t.build();});seed=s;return t.scene;}

/* ---------- Zuri's outfits ---------- */
function outfit(base,t){const sq=clamp(zuri.sq.x,.6,1.45),w=1/Math.sqrt(sq),B=M(M(base,0,0,0,0,0,0,w,sq,w),0,.56,0);
  if(t.coat){D(DRESS,M(B,0,-.5,0,0,0,0,1.38,.52,1.3),'#ffd12e',{rim:.6,gloss:.6});BALL(B,0,.2,-.13,.55,.46,.46,'#ffd12e',{rim:.6,gloss:.6});}
  else if(t.hat&&zuri.prop!=='umbrella'){const m=M(B,-.06,.45,-.02,0,0,.14);D(CYL,M(m,0,0,0,0,0,0,.45,.05,.45),t.hat,{rim:.4});BALL(m,0,.05,0,.3,.19,.3,t.hat,{rim:.4,gloss:t.hat==='#ffd12e'?.8:.1});}}

/* ---------- the world map: an island of our own ---------- */
const SPOT={garden:[0,.9],journal:[-2.45,-.35],seeds:[2.55,-.2],practices:[2.25,2.75],sky:[-1.6,-3.15],keepsakes:[2,-2.75],privacy:[.25,-1.6]};
const ISLE=lathe([[.02,-1],[.34,-.8],[.55,-.5],[.86,-.3],[.97,-.1],[1,0]],44);
const RIVER=[[-1.6,-2.5],[-1.1,-1.5],[-1.35,-.3],[-.95,.7],[-1.6,1.7],[-2.5,2.6],[-3.7,3]];
let WORLD=null;
function worldScene(){if(WORLD)return WORLD;const s=seed;seed=51;
  WORLD=bake(()=>{D(DISC,M(null,0,.45,0,0,0,0,4.4,1,5.6),'#8dbf55',{rim:.05});D(ISLE,M(null,0,.45,0,0,0,0,4.4,2.6,5.6),'#c08a5c',{rim:.35});D(DISC,M(null,0,.3,0,0,0,0,4.68,1,5.9),'#efdca4',{rim:0});
    for(let i=0;i<34;i++){const a=i/34*TAU,k=rnd(.9,1.06),x=cos(a)*4.3*k,z=sin(a)*5.45*k,r=rnd(.3,.62);D(DISC,M(null,x,.447,z,0,0,0,r),'#8dbf55',{rim:.05});D(DISC,M(null,x,.301+i*.0001,z,0,0,0,r+.24),'#efdca4',{rim:0});D(ISLE,M(null,x,.447,z,0,i,0,r,rnd(.7,1.5),r),'#b57f54',{rim:.35});if(i%3===0)rock(x*1.13,z*1.12,rnd(.1,.22),-1.3,'#a89c8e');}
    for(let i=0;i<46;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd());D(DISC,M(null,cos(a)*r*3.6,.452+i*.0001,sin(a)*r*4.7,0,0,0,rnd(.3,.8),1,rnd(.25,.6)),pick(['#9cc95e','#80b34c','#a9cf66']),{rim:0,noCast:true});}
    for(let i=1;i<RIVER.length;i++){const[a,b]=[RIVER[i-1],RIVER[i]];for(let k=0;k<6;k++){const u=k/6;D(DISC,M(null,lerp(a[0],b[0],u),.462+i*.001+k*.0001,lerp(a[1],b[1],u),0,0,0,.2+i*.012),'#5fc0e0',{em:.35,gloss:1,noCast:true});}}
    D(DISC,M(null,.1,.475,4.35,0,0,0,1.05,1,.62),'#5fc0e0',{em:.35,gloss:1,noCast:true});
    for(let i=0;i<ORDER.length;i++){const a=SPOT[ORDER[i]],b=SPOT[ORDER[(i+1)%ORDER.length]],l=hyp(b[0]-a[0],b[1]-a[1]),n=Math.max(2,Math.floor(l/.2));for(let k=1;k<n;k++)D(PEBBLE,M(null,lerp(a[0],b[0],k/n)+sin(k)*.04,.47,lerp(a[1],b[1],k/n)+cos(k*2)*.04,0,k,0,.075,.02,.065),'#f1dfb4',{noCast:true,em:.2});}
    for(let i=0;i<260;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd()),x=cos(a)*r*4.1,z=sin(a)*r*5.2;if(ORDER.some(id=>hyp(x-SPOT[id][0],z-SPOT[id][1])<.75)||RIVER.some(p=>hyp(x-p[0],z-p[1])<.45))continue;
      if(i%4===0)D(PEBBLE,M(null,x,.47,z,0,i,0,.07),pick(['#ffd23c','#ff8fb3','#ffffff']),{em:.3});else{rod(null,[x,.45,z],[x,.6,z],.025,'#70492c');canopy(x,.72,z,rnd(.13,.24),pick([['#4a9446','#5ca94c'],['#3d823f','#4a9446'],['#6db556','#86c45c']]),14,.95,.05);}}
    const at=(id,fn)=>{const[x,z]=SPOT[id];fn(x,z);};
    at('garden',(x,z)=>{D(ARCH,M(null,x,.75,z-.25,0,0,0,.42,.5,.42),'#f7f1e2');for(let i=0;i<9;i++){const a=i/8*PI;rose(x+cos(a)*.42,.75+sin(a)*.5,z-.2,norm([0,.5,1]),i%2?'#ff5f86':'#ffb3c8');}for(let i=0;i<16;i++){const a=i/16*TAU;BALL(null,x+cos(a)*.6,.5,z+sin(a)*.45,.07,.07,.07,pick(['#ffd23c','#ff5d6c','#b99aff','#ffffff']),{em:.25});}D(DISC,M(null,x+.15,.49,z+.15,0,0,0,.24),'#5fc0e0',{em:.35});});
    at('journal',(x,z)=>{trunk([x,.45,z],[x,1.15,z],.12);canopy(x,1.45,z,.6,['#3d823f','#5ca94c'],90,.7,.07);D(BOX,M(null,x+.1,.56,z+.5,0,.3,0,.2,.05,.15),'#8a3f5a');});
    at('seeds',(x,z)=>{D(CYL,M(null,x+.25,.45,z-.2,0,0,0,.28,.45,.28),'#b98a55');D(BEAK,M(null,x+.25,.82,z-.2,0,0,0,.42,.4,.42),'#c9a45a');for(let i=0;i<8;i++)stampMesh(proto('sunflower',CROPS.sunflower),M(null,x-.5+(i%4)*.22,.45,z+.2+(i>3?.22:0),0,0,0,.42));});
    at('practices',(x,z)=>{for(const a of[-.3,.3])for(const b of[-.22,.22]){D(BOX,M(null,x+a,.5,z+b,0,0,0,.24,.06,.16),'#a9744a');for(const c of[-.12,.02,.14])BALL(null,x+a+c,.6,z+b,.065,.065,.065,pick(['#86c955','#ef4634','#ffd23c']));}});
    at('sky',(x,z)=>{D(PEBBLE,M(null,x,.75,z-.35,0,.3,0,.85,.75,.55),'#8d8490');D(PEBBLE,M(null,x+.6,.6,z-.3,0,1.3,0,.45,.45,.4),'#9d949e');D(BOX,M(null,x,.85,z+.19,-.12,0,0,.14,.42,.03),'#e9f7ff',{em:.9});D(DOT,M(null,x-.25,1.75,z-.2,0,0,0,.11),'#ffe9ae',{em:1});D(CYL,M(null,x+.55,.95,z-.2,-.8,.4,0,.07,.45,.07),'#f2bc55',{gloss:1});});
    at('keepsakes',(x,z)=>{D(PEBBLE,M(null,x-.25,.72,z-.15,0,.4,0,.4,.36,.3),'#bda694');for(const[a,c]of[[.15,'#b5562f'],[.45,'#c9744f']])D(POT,M(null,x+a,.45,z+.15,0,0,0,.45),c);});
    at('privacy',(x,z)=>{D(BOX,M(null,x,.68,z-.2,0,0,0,.32,.23,.24),'#fbe3bd');D(BEAK,M(null,x,.9,z-.2,0,PI/4,0,.5,.34,.44),'#5a86b0');D(BOX,M(null,x,.58,z+.045,0,0,0,.07,.13,.01),'#c0604a');for(let i=-4;i<=4;i++)if(abs(i)>1)D(BOX,M(null,x+i*.13,.56,z+.3,0,0,0,.035,.11,.02),'#f7f1e2');});});
  seed=s;return WORLD;}
function mapScene(){stampMesh(worldScene(),I());clouds();
  for(const[x,y,z,sc]of[[-5.6,.6,-4,.7],[5.8,.2,1.5,.8],[-5.2,-.3,5.4,.6],[4.6,1,-6,.55]])for(const g of cloudProto())D(g.mesh,M(null,x+sin(T*.2+z)*.25,y,z,0,0,0,sc),[1,1,1],g.o);
  butterfly(0,1.4,1,1,'#ffb13c');butterfly(-2.4,1.7,-.3,3,'#8fb4ff');const[x,z]=SPOT[here||'garden'],y=1.55+abs(sin(T*3))*.14;D(BEAK,M(null,x,y+.4,z,PI,0,0,.17,.32,.17),'#e0452f',{em:.4});BALL(null,x,y+.53,z,.2,.2,.2,'#e0452f',{em:.4,gloss:.6});}

/* ---------- the minibus ride ---------- */
const ROAD=mesh([-30,0,-1.4,30,0,-1.4,30,0,1.4,-30,0,1.4],[0,1,0,0,1,0,0,1,0,0,1,0],[0,2,1,0,3,2]);
const VERGE=mesh([-40,-.02,-40,40,-.02,-40,40,-.02,20,-40,-.02,20],[0,1,0,0,1,0,0,1,0,0,1,0],[0,2,1,0,3,2]);
function rideScene(){const t=PLACES[ride.to],d=ride.t*7;stampMesh(proto('ridehills',()=>hills(['#8fbf7e','#8cb3a0','#a3b9c4'])),I());clouds();birds();D(VERGE,I(),'#86b84e',{noCast:true,rim:0});D(ROAD,M(null,0,0,.2),'#8a6a5a',{noCast:true,rim:0});
  for(let i=-12;i<13;i++){const x=((i*1.6-d)%40+60)%40-20;D(BOX,M(null,x,.012,.2,0,0,0,.4,.006,.05),'#f4ead8',{noCast:true});}
  for(let i=0;i<14;i++){const x=((i*3.9-d*.8)%54+81)%54-27,z=-3.5-(i*5%9);if(i%4===0)tree('blossom',x,z-2,.9);else if(i%4===1)hut(x,z,.8);else if(i%4===2)tree('oak',x,z,1.05);else tree('acacia',x,z,.9);}
  const verge=proto('verge',()=>{border(0,0,1.1,.55,22,['daisy','tulip','gold','lavender','blue']);bush(1.5,.3,.3);rock(-1.4,.2,.16);});
  for(let i=0;i<9;i++){const x=((i*5.3-d)%40+60)%40-20;stampMesh(verge,M(null,x,0,2.4+(i*7%3)*.6));stampMesh(verge,M(null,((x+22.6)%40)-20,0,4.6+(i*5%3)*.7,0,PI,0));}
  minibus(-.3,0,.2,0,'SLOW BUT SURE');
  const k=clamp(ride.t/ride.len,0,1),sx=lerp(14,1.7,ease(k));post(null,sx,-1.7,2.5,1.25,[['NEXT STOP',54,'#ffe08a'],[t.name.toUpperCase(),112,'#fff'],[t.line,44,'#ffe08a']],{bg:'#1f7a4c',edge:'#f4f0e6',lift:.6});
  if(k<1&&rnd()<.5)puff([-1.6,.1,.6],2,{spread:.4,up:.5,g:0,life:.6,c:'#e0b08a',s:.3});}

/* ---------- words and toasts ---------- */
let bubbleT=0,bubbleAt=[0,2,0],toastT=0;const says={};
function say(s,p,sec=3){const b=$('bubble');b.textContent=s;bubbleAt=p;b.classList.remove('on');void b.offsetWidth;b.classList.add('on');bubbleT=T+sec;}
function toast(s){$('toast').textContent=s;$('toast').classList.add('on');toastT=T+2.6;}
const zTop=()=>[zuri.x,zuri.y+1.45,zuri.z];
function burst(p,c='#ffe69a'){puff(p,36,{spread:1.7,up:2.4,g:-1.5,life:1.1,c,s:.2,k:2});chime();zuri.sq.v+=6;}
const rip=new Float32Array(16).fill(-99);let ripI=0;function ripple(x,z){rip.set([x,z,T,0],ripI*4);ripI=(ripI+1)%4;}

/* ---------- places visited ---------- */
let seen={};try{seen=JSON.parse(localStorage.getItem('world-visited')||'{}');}catch(e){}
const stamp=id=>{const fresh=!seen[id];seen[id]=1;try{localStorage.setItem('world-visited',JSON.stringify(seen));}catch(e){}return fresh;};

/* ---------- pages ---------- */
const nextOf=(id,d)=>ORDER[(ORDER.indexOf(id)+d+ORDER.length)%ORDER.length];
function wipe(fn){if(REDUCED||window.__world?.manual)return fn();$('wipe').style.opacity=1;setTimeout(()=>{fn();$('wipe').style.opacity=0;},360);}
function snapCam(o){for(const k in o){cam[k].x=cam[k].t=o[k];cam[k].v=0;}}
function reset(){parts.length=0;TALK.shut(true);PLAY.reset();$('bubble').classList.remove('on');bubbleT=0;$('breath').textContent='';}
function leave(id){MIC.stop();for(const k in PLACES){const S=PLACES[k].S;S.lan=null;if(k!==id){if(S.run){S.run=null;AMB.stop();}S.openI=null;S.lid.t=0;}}}
function show(id){leave(id);if(JW_VIEWS.includes(id))return JW.enter(id);if(scene==='jw'){JW.stopMic();JW.write=JW.keptId=null;}reset();ride=null;$('skip').style.display='none';
  if(!PLACES[id]){scene='map';timeName='day';env=JSON.parse(JSON.stringify(TIMES.day));snapCam({tx:0,ty:0,tz:.2,dist:19.6,pitch:1.02,yaw:0,fov:.96,shift:-.03});if(!REDUCED){cam.dist.x=30;cam.pitch.x=.6;}document.title='Your little world';paint();return;}
  scene='town';here=id;const t=PLACES[id],S=t.S;S.sky=false;S.con=null;S.letter=false;S.speak=false;S.on=false;S.plot=null;S.bed=null;S.hit={};S.run=null;S.kept=0;S.rise=null;S.drop=null;S.seal=null;
  timeName=t.time;env=JSON.parse(JSON.stringify(TIMES[timeName]));frame();snapCam({tx:0,ty:.95,tz:0,dist:11.2,pitch:.38,yaw:0,fov:.96});cam.shift.x=.1;scenery(t);ground(t);
  if(!REDUCED){cam.dist.x=23;cam.pitch.x=.55;cam.yaw.x=-.6;}
  if(t.boat){zuri.x=S.bx.x+.35;zuri.z=S.bz.x;zuri.y=.12;}else{[zuri.x,zuri.z]=t.start;zuri.y=t.ground.h(zuri.x,zuri.z);}
  zuri.hop=null;zuri.mood='happy';zuri.prop=id==='journal'?'book':id==='garden'?'can':null;zuri.wave=2;zuri.face=0;setTimeout(()=>{if(here===id&&scene==='town'){zuri.mood='open';SOULB.hello(id,t);}},900);
  document.title=t.name+' · your little world';paint();stamp(id);}
function open(id){wipe(()=>{try{location.hash=id==='map'?'map':id;}catch(e){}show(id);});}
function travel(id){if(scene==='town'&&id===here)return;if(REDUCED||scene==='jw'&&id==='journal'){open(id);return;}
  wipe(()=>{reset();scene='ride';ride={to:id,t:0,len:2.8,done:false};timeName='day';env=JSON.parse(JSON.stringify(TIMES.day));snapCam({tx:0,ty:1,tz:0,dist:12.5,pitch:.24,yaw:-.12,fov:.96,shift:0});
    zuri.mood='happy';zuri.prop=null;$('skip').style.display='block';beep(392,.12,.08,0,'square');beep(392,.2,.08,.18,'square');paint();});}
addEventListener('hashchange',()=>{const id=location.hash.slice(1)||'garden';if(scene==='ride')return;if(JW_VIEWS.includes(id)?(scene!=='jw'||JW.view!==id):PLACES[id]?(scene!=='town'||id!==here):scene!=='map')show(id);});

/* ---------- card and dock ---------- */
let mini=false;
function frame(){if(scene==='jw'){cam.shift.t=JW.shiftFor();return;}if(scene!=='town')return;const h=$('sheet').offsetHeight/(stage.clientHeight||844);cam.shift.t=cur().S.sky?.08:TALK.on?clamp(h*.62,0,.3):clamp(h*.5,0,.2);}
const DOCK=ORDER.map(id=>{const b=document.createElement('button');b.innerHTML=ic(id)+'<span>'+PLACES[id].name+'</span>';b.onclick=()=>travel(id);$('dock').appendChild(b);return b;});
const JDOCK=JW.dock().map(([k,i,n])=>{const b=document.createElement('button');b.className='jd';b.dataset.k=k;b.innerHTML=icon(i)+'<span>'+n+'</span>';b.onclick=()=>{if(k==='world')return open('map');if(k==='glade')return scene==='jw'?open('journal'):null;if(scene==='town')return k==='book'?act('enter'):JW.go(k);if(k!==JW.view||JW.write){if(k==='book')JW.book=null;JW.go(k);}};$('dock').appendChild(b);return b;});
$('mapb').innerHTML=ic('map');$('sound').innerHTML=ic('sound');$('mapb').onclick=()=>open(scene==='map'?here||'garden':'map');
function paint(){const p=$('panel'),a=document.activeElement,had=a&&p.contains(a)?a.dataset.a+'|'+a.dataset.x:null;
  $('timeb').style.display=scene==='town'?'':'none';$('mapb').style.display=scene==='town'?'':'none';$('dock').style.display=scene==='ride'?'none':'';
  const at=scene==='town'?here:scene==='ride'?ride.to:null,inJournal=scene==='jw'||at==='journal'&&scene==='town';
  DOCK.forEach(b=>b.style.display=inJournal?'none':'');JDOCK.forEach(b=>{b.style.display=inJournal?'':'none';if(b.dataset.k===(scene==='jw'?(['inside','read'].includes(JW.view)?'book':JW.view):'glade'))b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');});
  if(scene==='jw'){const[h,w]=JW.head();$('head').textContent=h;$('when').textContent=w;$('badge').innerHTML=ic('journal');$('mapb').style.display='none';$('timeb').style.display='none';
    const old=document.activeElement?.id,pos=document.activeElement?.selectionStart;p.classList.remove('talk');SOULB.paint();p.innerHTML=`<div id="body">${JW.card()}</div>`;p.classList.remove('min','off');JW.bind(p);
    if(old==='jtext'||old==='janswer'){const e=$(old);if(e){e.focus({preventScroll:true});e.selectionStart=e.selectionEnd=pos;}}frame();return;}
  DOCK.forEach((b,i)=>{const on=ORDER[i]===at;if(on){b.setAttribute('aria-current','page');$('dock').scrollTo({left:b.offsetLeft-$('dock').clientWidth/2+b.offsetWidth/2,behavior:REDUCED?'auto':'smooth'});}else b.removeAttribute('aria-current');});
  $('badge').innerHTML=ic(at||'map');
  SOULB.paint();if(scene==='map'){p.classList.add('off');$('head').textContent='Your world';$('when').textContent=`Tap a place · ${ORDER.filter(k=>seen[k]).length} of ${ORDER.length} visited`;return;}
  if(scene==='ride'){p.classList.add('off');$('head').textContent=PLACES[ride.to].name;$('when').textContent='On the way';return;}
  const t=PLACES[here],S=t.S;t.sync?.(S);$('head').textContent=S.sky?'Looking up':t.name;$('when').textContent=S.sky?'drag to look around':t.line;const inner=TALK.on?TALK.panel(S):S.sky?PLACES.sky.panel(S):S.tool?PLAY.toolPanel(S):t.panel(S);
  p.innerHTML=`<button id="grab" data-a="mini" data-x="" aria-label="${mini?'Show the card':'Hide the card and look around'}"><i></i></button><div id="body">${inner}</div>`;p.classList.toggle('talk',TALK.on);
  p.classList.toggle('min',mini);p.classList.remove('off');
  p.querySelectorAll('[data-a]').forEach(b=>{b.onclick=()=>act(b.dataset.a,b.dataset.x);if(had===b.dataset.a+'|'+b.dataset.x)b.focus();});if(TALK.on)TALK.bind(p);else t.bind?.(p,S);SOULB.paint();frame();}
function hopTo(x,z,then){const t=cur(),y=t.ground.h(x,z);zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,y,z],t:-.08,d:clamp(hyp(x-zuri.x,z-zuri.z)*.16,.34,.9),then};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}
function closer(x,z,d=10.5){cam.tx.t=x;cam.tz.t=z;cam.dist.t=d;cam.ty.t=.9;}
function wide(){cam.tx.t=0;cam.tz.t=0;cam.ty.t=.95;cam.dist.t=11.2;cam.pitch.t=.38;cam.fov.t=.96;cam.yaw.t=0;}
function act(a,x){if(a==='map')return open('map');if(a==='ride')return travel(x);const S=state();(PA[a]||ACT[a])(S,x);if(scene==='town')paint();}
const ACT={noop(){},mini(){mini=!mini;},
  enter(){JW.write=null;JW.book=null;JW.idx=0;if(REDUCED||window.__world?.manual)return JW.go('book');closer(0,.25,5.4);cam.pitch.t=.8;hopTo(-.9,1.1);chime();setTimeout(()=>{if(here==='journal'&&scene==='town')JW.go('book');},820);},
  jwrite(){JW.book=null;JW.startWrite(false);},jspeak(){JW.book=null;JW.startWrite(true);},
  speak(S){S.speak=true;zuri.mood='happy';},lit(S){S.speak=false;S.answered=true;burst([zuri.x,zuri.y+1.6,zuri.z]);S.star=T;toast('A new star in your sky');},
  water(S){zuri.prop='can';zuri.mood='happy';hopTo(-.55,1.7,()=>{S.g.forEach(g=>{g.t=min(1.4,g.t+.25);g.v+=3;});burst([-1.55,1.2,1.15],'#8fd3ff');toast('Your flowers perk up');paint();});},gplant(){travel('seeds');},
  open(S){S.book.t=1;S.ink=S.inkTo=1;closer(0,.2,9.4);cam.pitch.t=.55;chime();},shut(S){S.book.t=0;wide();},
  flip(S){S.flip=1;S.page=[S.page[1],['Tomorrow:','call Dad,','walk at lunch,','leave the phone','outside.']];if(S.page[0][0]==='Tomorrow:')S.page[0]=['Rain at last.','Smelt the soil.'];S.ink=0;S.inkTo=1;beep(300,.2);},
  speakPage(S){S.book.t=1;S.speak=true;S.page=[S.page[0],['Today under','the big tree','I slowed down','and breathed.']];S.ink=.5;S.inkTo=1;closer(0,.2,9.4);cam.pitch.t=.55;zuri.mood='happy';},
  inked(S){S.speak=false;S.ink=S.inkTo=1;burst([0,1.6,.3]);toast('Page kept');},
  lock(S){S.gate.t=S.gate.t?0:1;beep(S.gate.t?200:660,.4);say(S.gate.t?'Woof! Nobody gets in.':'Come in, come in.',[2.3,1.2,.4]);zuri.mood=S.gate.t?'happy':'open';},
  tog(S,k){S[k]=!S[k];beep(520,.15);},
  openPot(S){S.open=true;S.lid.t=1;closer(0,.9,10);zuri.mood='up';burst([.05,1.4,1.55]);},closePot(S){S.open=false;S.lid.t=0;wide();zuri.mood='open';},
  sealIt(S){S.seal=T;toast('Sealed for one year');beep(500,.3,.06,1.2);},
  plot(S,i){S.plot=+i<0?null:+i;if(S.plot==null){wide();return;}const[x,z]=PLOTS[S.plot];closer(x*.5,z*.6+.3,10.8);hopTo(x+(x<0?1.15:-1.15),z+.85);},
  sprinkle(S){const i=S.plot,[x,z]=PLOTS[i];zuri.prop='can';zuri.mood='happy';S.g[i].t=min(1.5,S.g[i].t+.3);S.g[i].v+=3;burst([x,1.2,z],'#8fd3ff');toast('It grew');},
  task(S){toast('Added to your tasks');burst([PLOTS[S.plot][0],1.4,PLOTS[S.plot][1]]);},
  letgo(S){const i=S.plot,[x,z]=PLOTS[i];S.g[i].t=0;puff([x,.9,z],50,{spread:.9,up:1.7,g:.25,life:2.4,c:'#fff6cf',s:.14,k:2});toast('Let go, gently');S.plot=null;wide();},
  newseed(S){const i=S.g.reduce((a,g,k)=>g.t<S.g[a].t?k:a,0),[x,z]=PLOTS[i];S.g[i].x=0;S.g[i].t=.55;S.g[i].v=2;burst([x,2.2,z]);toast('Seed planted');},
  bed(S,i){S.bed=+i<0?null:+i;if(S.bed==null){wide();return;}const[x,z]=PLOTS[S.bed];closer(x*.5,z*.6+.3,10.8);hopTo(x+(x<0?1.15:-1.15),z+.85);},
  tend(S){const i=S.bed,[x,z]=PLOTS[i];S.done[i]=1;S.g[i].t=min(1.5,S.g[i].t+.35);S.g[i].v+=3;zuri.prop='can';zuri.mood='happy';burst([x,1.1,z]);toast('Tended. Well done.');},
  pumpBtn(S){S.hit.pump=T;puff([2.35,.8,-.2],30,{spread:.6,up:1.4,g:-4,life:.8,c:'#8fd3ff',s:.13,k:1});beep(240,.3);say('Splash! Cold and sweet.',[2.9,1.7,-.4]);},
  drumBtn(S){S.hit.drumTap=T;drum();puff([here==='journeys'?S.bx.x:2.45,1.2,here==='journeys'?S.bz.x:1],14,{spread:1,up:1.4,g:-1,life:.9,c:'#ffd15c',s:.18,k:2});say('Boom ba-boom!',zTop(),2);},
  ritual(S){S.on=true;S.step=0;S.t=0;timeName='night';zuri.mood='happy';closer(0,.3,11.5);chime();},
  next(S){if(S.step<3){S.step++;beep(520,.6);}else{ACT.stopR(S);burst([0,1.6,.3],'#ffb45e');toast('A quiet end to the day');}},
  stopR(S){S.on=false;timeName='dusk';wide();},
  paddle(S){const i=S.day,[x,z]=POSTS[i];S.day++;const nx=x*.45,nz=z+.55;S.ry=Math.atan2(-(nz-S.bz.x),nx-S.bx.x);S.bx.t=nx;S.bz.t=nz;closer(x*.3,z+1,13.5);S.arrive=T+1.5;zuri.mood='happy';beep(180,.3,.08);},
  rerow(S){S.day=0;S.bx.t=0;S.bz.t=3.2;S.ry=1.57;wide();},
  spray(S){S.spray=T;say('Pffffshhh!',[2.35,2.7,-1.2]);beep(300,.6,.08,0,'sawtooth');},
  up(S){S.sky=true;S.con=null;S.upT=T;cam.pitch.t=-.68;cam.fov.t=1.24;cam.ty.t=1.15;cam.yaw.t=0;$('bubble').classList.remove('on');chime();},
  down(S){S.sky=false;S.con=null;S.letter=false;wide();},
  con(S,i){if(+i<0){S.con=null;cam.yaw.t=0;cam.pitch.t=-.68;cam.fov.t=1.24;return;}S.con=+i;S.conT=T;const c=CONS[+i],az=c.s.reduce((a,s)=>a+s[0],0)/c.s.length,el=c.s.reduce((a,s)=>a+s[1],0)/c.s.length;cam.yaw.t=-az*PI/180;cam.pitch.t=-(el-8)*PI/180;cam.fov.t=.9;chime();},
  letter(S){S.sky=false;S.con=null;S.letter=true;wide();zuri.prop='letter';burst([zuri.x,zuri.y+2,zuri.z],'#cfd8ff');},
  practice(S){S.letter=false;toast('Planted in Practices: one quiet morning');chime();}};

/* ---------- the sky's constellations ---------- */
const dirOf=(az,el)=>{const a=az*PI/180,e=el*PI/180;return [sin(a)*cos(e),sin(e),-cos(a)*cos(e)];};
const CONS=[{n:'Inbox',c:'#f5c86b',s:[[-14,58,2],[-6,64,3],[2,59,5],[-1,52,7],[9,53,11]],e:[[0,1],[1,2],[2,3],[3,0],[3,4]]},{n:'Mornings',c:'#9fc7ff',s:[[1,43,9],[10,47,14],[14,38,21]],e:[[0,1],[1,2]]},{n:'Walking',c:'#9fe3c2',s:[[-15,34,12],[-7,37,18],[-2,29,24],[-11,27,27]],e:[[0,1],[1,2],[2,3],[3,0]]}];
const starPos=s=>add(cam.eye,dirOf(s[0],s[1]),60);

/* ---------- camera ---------- */
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(REDUCED||scene==='jw'&&JW.view==='read'?0:sin(T*.22)*.03),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  const k=scene==='jw'&&JW.view==='read'?0:clamp((.15-p)/.8,0,1),orbit=[t[0]+sin(yaw)*cos(.33)*d,t[1]+sin(.33)*d,t[2]+cos(yaw)*cos(.33)*d],hi=max(p,.03);
  cam.eye=mix3([t[0]+sin(yaw)*cos(hi)*d,t[1]+sin(hi)*d,t[2]+cos(yaw)*cos(hi)*d],orbit,k);
  cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const P=persp(cam.fov.x,cv.width/cv.height,.3,240);P[9]=-cam.shift.x;cam.vp=mul(P,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return [(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}
const TAGS=ORDER.map(id=>{const e=document.createElement('button');e.className='tag';e.innerHTML=ic(id)+PLACES[id].name;e.onclick=()=>travel(id);$('tags').appendChild(e);return e;});

/* ---------- touch ---------- */
let down=null;
stage.addEventListener('pointerdown',e=>{if(e.target.closest('button,#sheet,#screens,#review'))return;const rc=stage.getBoundingClientRect(),gx=e.clientX-rc.left,gy=e.clientY-rc.top;PLAY.eye(gx,gy);const g=PLAY.grab(gx,gy);down={g,x:e.clientX,y:e.clientY,yaw:cam.yaw.t,pitch:cam.pitch.t,moved:false};});
addEventListener('pointermove',e=>{if(!down)return;const dx=e.clientX-down.x,dy=e.clientY-down.y;if(hyp(dx,dy)>8)down.moved=true;if(!down.moved)return;const rc=stage.getBoundingClientRect(),gx=e.clientX-rc.left,gy=e.clientY-rc.top;PLAY.eye(gx,gy);if(down.g){down.g.move?.(gx,gy,dx,dy);return;}
  if(PLAY.lift(dx,dy))return;
  if(scene==='jw'&&JW.view!=='inside')return;const lim=scene==='map'?.5:scene==='jw'?.9:.75;cam.yaw.t=clamp(down.yaw-dx*.004,-lim,lim);if(cur()?.S.sky)cam.pitch.t=clamp(down.pitch-dy*.003,-1.15,-.4);});
addEventListener('pointerup',e=>{if(!down)return;const m=down.moved,dx=e.clientX-down.x,dy=e.clientY-down.y,g=down.g;down=null;if(g){const rc=stage.getBoundingClientRect();if(g.up?.(m,dx,dy,e.clientX-rc.left,e.clientY-rc.top)!=='tap')return;}if(m&&scene==='jw'&&JW.view==='book'&&abs(dx)>50&&abs(dx)>abs(dy))return JW.turnTo(JW.idx+(dx<0?1:-1));if(!m){const r=stage.getBoundingClientRect();tap(e.clientX-r.left,e.clientY-r.top);}});
addEventListener('pointercancel',()=>{down?.g?.up?.(true,0,0,0,0,true);down=null;});
function tap(x,y){
  if(scene==='jw')return JW.tap(x,y);
  if(scene==='ride'){ride.t=ride.len+.5;return;}
  const near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;};
  if(scene==='map'){for(const id of ORDER){const[a,b]=SPOT[id];if(near([a,.8,b],34))return travel(id);}return;}
  const t=PLACES[here],S=t.S;
  if(S.sky){if(PLAY.skyTap(x,y))return;for(let i=0;i<3;i++){const q=CONS[i].s.map(s=>project(starPos(s))).filter(Boolean);if(q.length&&x>min(...q.map(p=>p[0]))-22&&x<max(...q.map(p=>p[0]))+22&&y>min(...q.map(p=>p[1]))-22&&y<max(...q.map(p=>p[1]))+22)return act('con',i);}return;}
  if(near([zuri.x,zuri.y+.55,zuri.z],38)){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.6;puff(zTop(),12,{spread:.9,up:1.6,g:-1,life:.9,c:'#ff9ecb',s:.18,k:2});PLAY.poke();beep(700,.2);return;}
  if(PLAY.tap(x,y,near,S))return;
  if(here==='journal'&&near([0,1,.3],52))return act('enter');
  if(here==='privacy'&&near([0,1,-1.2],60))return act('lock');
  if(here==='keepsakes')for(let i=0;i<3;i++)if(near([POTS[i][0],.5,POTS[i][1]],34))return act('pot',i);
  if(here==='seeds'&&near([JAR[0],.8,JAR[2]],46))return act('jar');
  if(here==='seeds')for(let i=0;i<4;i++)if(near([PLOTS[i][0],.45,PLOTS[i][1]+.3],44))return act(S.four?.[i]?'plot':'snew',i);
  if(here==='practices')for(let i=0;i<4;i++)if(near([PLOTS[i][0],.45,PLOTS[i][1]+.3],44))return act(growing()[i]?'bed':'pnew',i);
  for(const[k,p,lines]of t.hits){const q=here==='journeys'&&k==='paddler'?[S.bx.x,1,S.bz.x]:p;if(!lines.length||!near(q,46))continue;
    S.hit[k]=T;const n=(says[k]=(says[k]??-1)+1)%lines.length;say(lines[n],[q[0],q[1]+1,q[2]]);
    if(k==='drumTap')drum();else if(k==='ele'){S.spray=T;zuri.feel='giggle';zuri.feelT=T+1.6;}else beep(k==='bird'?1300:k==='cowTap'?140:k.startsWith('goat')?330:k.startsWith('hippo')?110:440,.25,.07,0,'triangle');
    puff([q[0],q[1]+.6,q[2]],10,{spread:.8,up:1.2,g:-1,life:.8,c:'#fff3b0',s:.16,k:2});return;}
  // otherwise, where does the tap meet the ground or water?
  const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th,dir=norm(add(add(cam.f,cam.r,nx),cam.u,ny)),lv=t.water?t.water.level:-99;
  for(let s=2;s<60;s+=.08){const p=add(cam.eye,dir,s),g=t.ground.h(p[0],p[2]);
    if(p[1]<=max(g,lv)){if(g<lv){ripple(p[0],p[2]);puff([p[0],lv+.1,p[2]],14,{spread:.5,up:1.2,g:-4,life:.6,c:'#bfe8ff',s:.11,k:1});beep(520,.25);return;}
      if(t.boat||p[2]<-2.2||abs(p[0])>4||p[2]>4.5||t.avoid?.(p[0],p[2]))return;zuri.prop=here==='journal'?'book':null;hopTo(p[0],p[2]);puff([p[0],g+.08,p[2]],10,{spread:.6,up:.5,g:0,life:.6,c:'#ffe1a8',s:.16});return;}}}
$('timeb').onclick=()=>{timeName={day:'dusk',dusk:'night',night:'day'}[timeName];beep(440,.2);};
$('sound').onclick=()=>{soundOn=!soundOn;$('sound').setAttribute('aria-label',soundOn?'Sound on':'Sound off');$('sound').classList.toggle('on',soundOn);chime();};
$('skip').onclick=()=>{if(ride)ride.t=ride.len+.5;};

/* ---------- time passing ---------- */
function update(dt){T+=dt;watchSpeed(dt);PLAY.zuri(dt);TALK.tick(dt);WX.tick(dt);const dark=env.night>.62;if(dark!==stage.classList.contains('dark'))stage.classList.toggle('dark',dark);const ti=timeName==='day'?'sun':'moon';if($('timeb').dataset.i!==ti){$('timeb').dataset.i=ti;$('timeb').innerHTML=ic(ti);}blendEnv(dt);updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);
  if(scene==='ride'){ride.t+=dt;zuri.x=-.55;zuri.z=.2;zuri.y=1.5+abs(sin(T*9))*.04;zuri.face=.25;if(ride.t>ride.len+.5&&!ride.done){ride.done=true;const to=ride.to;scene='ride';open(to);}}
  if(scene==='jw')JW.update(dt);
  const t=cur();
  if(t){const S=t.S;for(const s of[...S.g,S.book,S.gate,S.lid,S.bx,S.bz])s.step(dt);S.flip=max(0,S.flip-dt*1.6);S.ink+=(S.inkTo-S.ink)*min(1,dt*(S.speak?.5:1.6));
    if(S.on)S.t+=dt;t.tick?.(S,dt);$('breath').textContent=S.on&&S.step===1?(S.t%8<4?'Breathe in…':'…and out'):'';
    if(S.arrive&&T>S.arrive){S.arrive=0;const[x,z]=POSTS[Math.max(0,S.day-1)];burst([x,1.3,z]);if(S.day>=7)toast('You reached the far bank');}
    PLAY.tick(here,S,dt);const h=zuri.hop;
    if(zuri.held||zuri.fall){}else if(t.boat){zuri.x=S.bx.x+.3*cos(S.ry);zuri.z=S.bz.x-.3*sin(S.ry);zuri.y=.14+sin(T*1.6)*.035;zuri.face=.15;}
    else if(h){h.t+=dt;if(h.t>0){const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=lerp(h.from[1],h.to[1],k)+sin(k*PI)*.7;
        if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;zuri.sprout.v+=4.5;puff([zuri.x,zuri.y+.05,zuri.z],8,{spread:1,up:.8,life:.5,c:'#e9c89a',s:.18});beep(340,.06,.03);if(h.then)h.then();}}}
    // little bits of life in the air
    if(!REDUCED){if(here==='garden'&&rnd()<dt*4)parts.push({p:[3.1+rnd(-1.4,1.2),2.9,-2.9+rnd(-.6,1.6)],v:[rnd(-.5,.1),-.45,.15],g:0,life:6,age:0,c:hex('#ffb3d1'),s:.11,k:1});
      if(here==='garden'&&rnd()<dt*16)parts.push({p:[-1.85+rnd(-.05,.05),.95,-.45+rnd(-.05,.05)],v:[rnd(-.5,.5),rnd(.7,1.2),rnd(-.5,.5)],g:-4,life:.55,age:0,c:hex('#d6f4ff'),s:.07,k:1});
      if(here==='sky'&&rnd()<dt*26)parts.push({p:[rnd(-7,7),-2.6,-12+rnd(-.5,.8)],v:[rnd(-.1,.3),rnd(.8,1.8),rnd(0,.5)],g:-.15,life:3.4,age:0,c:hex('#f2fbff'),s:rnd(.4,.9),k:0});
      if(here==='rituals'&&rnd()<dt*14)parts.push({p:[0,.7,.3],v:[rnd(-.2,.2),rnd(.7,1.5),rnd(-.2,.2)],g:0,life:1.3,age:0,c:hex('#ffb45e'),s:.08,k:1});
      if(t.water&&rnd()<dt*.7)ripple(rnd(-5,5),here==='journeys'?rnd(-8,3):rnd(-12,-5));
      if(t.pools&&rnd()<dt*.5)ripple(1.75+rnd(-.7,.7),1.35+rnd(-.6,.6));}
    if(S.spray&&T-S.spray<1.8&&T-S.spray>.4&&rnd()<dt*60)parts.push({p:[1.6,2.5,-.6],v:[rnd(-1.6,-.4),rnd(1,2.4),rnd(.3,1.4)],g:-4.5,life:.9,age:0,c:hex('#8fd3ff'),s:.14,k:1});}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;$('bubble').classList.remove('on');}if(toastT&&T>toastT){toastT=0;$('toast').classList.remove('on');}}

/* ---------- drawing ---------- */
function world3(){const t=cur();
  if(scene==='jw'){JW.draw();return;}
  if(scene==='map'){mapScene();return;}
  if(scene==='ride'){rideScene();drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw,0,.55));return;}
  const g=ground(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(t),I());clouds();birds();steady(83,()=>t.draw(t.S));PLAY.draw(here,t.S);
  const s=t.boat?.66:.95,zm=M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,s);if(pass!=='glass'){drawZuri(zm);if(!zuri.held)outfit(zm,t);}}
function render(){
  resize();updateCam(0);const t=cur(),S=t?.S;
  const sun=norm(env.dir),c=[cam.tx.x,0,cam.tz.x-(scene==='town'?1.5:0)],size=scene==='map'?8:scene==='ride'?11:scene==='jw'&&JW.view!=='inside'?5.5:9.5,lvp=mul(ortho(size,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);gl.uniform3fv(DEPTH.u.uFoot,WX.foot());pass='shadow';world3();
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u;gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,dirOf(timeName==='dusk'?-9:14,timeName==='dusk'?3:12));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,S?.sky?dirOf(15,72):dirOf(8,5));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=scene==='map'?[70,110]:scene==='jw'&&JW.view!=='inside'?[30,75]:[cam.dist.x+10,cam.dist.x+44],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);gl.uniform3fv(l.uFoot,WX.foot());
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  const flick=1+.1*sin(T*9)+.06*sin(T*23),flame=scene==='town'&&(here==='rituals'?[0,.8,.3]:here==='garden'?(S?.rise!=null?[0,-50,0]:[1.3,1.2,.05]):here==='journal'?[0,2.3,-2.4]:null);
  gl.uniform3fv(l.uLP,flame||[0,-50,0]);gl.uniform3fv(l.uLC,[3*flick*(.25+env.night),1.7*flick*(.25+env.night),.6*(.25+env.night)]);
  SIGNS=[];pass='main';world3();
  // painted words and pictures
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fogR);gl.uniform1i(q.uTex,1);
  const lightC=mix3([1.04,1,.94],[.56,.62,.9],env.night);
  for(const s of SIGNS){const tx=s.tex?s.tex():tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lightC,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}
  gl.activeTexture(gl.TEXTURE0);if(TEX.size>60){for(const[k,v]of TEX){gl.deleteTexture(v);TEX.delete(k);if(TEX.size<=40)break;}}
  if(scene==='map'||t&&(t.water||t.pools)){const w=WATER2.u;gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.55));gl.uniform3fv(w.uSun,dirOf(timeName==='dusk'?-9:14,timeName==='dusk'?5:14));gl.uniform3fv(w.uSunC,env.sunC);gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
    for(const[x,y,z,sx,sz]of scene==='map'?[[0,-1.3,0,46,46]]:t.pools||[[t.water.at[0],t.water.level,t.water.at[1],t.water.at[2],t.water.at[3]]]){gl.uniformMatrix4fv(w.uM,false,M(null,x,y,z,0,0,0,sx,1,sz));gl.drawElements(gl.TRIANGLES,DISC.n,gl.UNSIGNED_SHORT,0);}}
  gl.useProgram(LIT.p);pass='glass';gl.depthMask(false);world3();gl.depthMask(true);
  // glows
  if(flame)dot_(flame,hex(here==='garden'?'#ffd46a':'#ff9a3c'),here==='garden'?(state().answered?.45:.1)+.35*env.night:.25+.35*env.night,(here==='rituals'?3.4:2)*flick,0);
  if(here==='rituals'&&scene==='town')for(const[x,z]of[[-4.5,-10],[1.5,-14],[6.5,-11],[-1.5,-22]])dot_([x+.8,1.15,z],hex('#ffe29a'),.2+.7*env.night,1.4,0);
  if(env.night>.05&&scene==='town')for(let i=0;i<46;i++){const x=sin(i*12.9+T*.2)*5,z=cos(i*7.7+T*.17)*4.5-.5,y=.4+((i*.37)%2.4)+sin(T+i)*.2;dot_([x,y,z],hex('#ffd45e'),env.night*(.3+.3*sin(T*2+i)),.28,0);dot_([x,y,z],hex('#fff4c0'),env.night*.9,.05,1);}
  for(const p of parts)dot_(p.p,p.c,min(1,(1-p.age/p.life)*1.6)*(p.s>.35?.22:1),p.s,p.k);
  flush(env.night>.4);
  finish(.54+cam.shift.x*.5,S?.sky?0:scene==='map'?.5:scene==='ride'?.7:scene==='jw'?(JW.view==='inside'?.75:JW.view==='read'?0:.25):.85);
  L.clearRect(0,0,stage.clientWidth,stage.clientHeight);
  if(S?.sky&&T-S.upT>.6){const fade=clamp((T-S.upT-.6)/.8,0,1);
    CONS.forEach((cn,ci)=>{const col=hex(cn.c),on=S.con==null||S.con===ci,a=fade*(on?1:.25),pts=cn.s.map(s=>project(starPos(s))),since=S.con===ci?(T-S.conT)*2.6:(T-S.upT-1-ci*.5)*2.2;
      L.lineCap='round';cn.e.forEach(([i,j],k)=>{const f=clamp(since-k*.6,0,1);if(!f||!pts[i]||!pts[j])return;const ex=lerp(pts[i][0],pts[j][0],ease(f)),ey=lerp(pts[i][1],pts[j][1],ease(f));L.strokeStyle=cn.c;L.globalAlpha=a*.22;L.lineWidth=6;L.beginPath();L.moveTo(...pts[i]);L.lineTo(ex,ey);L.stroke();L.globalAlpha=a*.85;L.lineWidth=1.3;L.stroke();});
      cn.s.forEach((s,i)=>{dot_(starPos(s),col,a,3+sin(T*2+i*2+ci)*.4,2);if(S.con===ci&&pts[i]){L.globalAlpha=a;L.fillStyle='#eeeaff';L.font='600 11px Inter,sans-serif';L.textAlign='center';L.fillText(cn.dates?.[i]?fmt(cn.dates[i],{day:'numeric',month:'short'}):'',pts[i][0],pts[i][1]+22);}});
      const v=pts.filter(Boolean);if(S.con==null&&v.length){L.globalAlpha=a*clamp(since-2,0,1);L.fillStyle=cn.c;L.font='600 17px Outfit,sans-serif';L.textAlign='center';L.fillText(cn.n,v.reduce((s,p)=>s+p[0],0)/v.length,max(...v.map(p=>p[1]))+26);}});
    const ti=S.today?THEMES.indexOf(S.today):-1;if(ti>=0){const q=CONS[ti].s.at(-1),s=[q[0]+10,q[1]+5],p=project(starPos(s)),a=fade*(S.con==null||S.con===ti?1:.25);dot_(starPos(s),hex('#ffffff'),a,4.4+sin(T*4),2);if(p){L.globalAlpha=a;L.fillStyle='#fff';L.font='600 11px Inter,sans-serif';L.textAlign='center';L.fillText('Today',p[0],p[1]-18);}}
    L.globalAlpha=1;PLAY.skyDraw(S,fade);flush(true);}
  WX.draw();
  const W=stage.clientWidth,H=stage.clientHeight;
  TAGS.forEach((e,i)=>{const id=ORDER[i];if(scene!=='map'){e.style.display='none';return;}const[x,z]=SPOT[id],s=project([x,.45,z+.62]);if(!s)return;e.style.display='';e.classList.toggle('here',id===here);
    const half=e.offsetWidth/2+4;e.style.left=clamp(s[0],half,W-half)+'px';e.style.top=s[1]+'px';const w=SOULB.waiting(id);if(e.dataset.w!==w){e.dataset.w=w;e.querySelector('em')?.remove();if(w){const m=document.createElement('em');m.textContent=w;e.appendChild(m);}}});
  const b=$('bubble'),bp=project(bubbleAt);if(bp){const half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,W-half)+'px';b.style.top=clamp(bp[1],150,H*.62)+'px';}}
let last=null,manual=false;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;DIO.frame();if(!manual){update(dt);if(!(UI.stack.length&&now-UI.at>900))render();}requestAnimationFrame(loop);}
function start(data){const hash=location.hash.slice(1),id=hash||data?.here||'garden';show(id);requestAnimationFrame(loop);REVIEW.start?.(!hash&&!data?.here);}
/* the start waits for the scripts that come after this one */
function boot(){window.claude?.hot?.snapshot?.(()=>({here:scene==='town'?here:null}));
window.claude?.hot?.ready?window.claude.hot.ready(start):start(window.claude?.hot?.data);}
window.__world={manual:false,get PLAY(){return PLAY;},get TALK(){return TALK;},get S(){return state();},step(s){manual=true;this.manual=true;for(let t=0;t<s;t+=1/30)update(1/30);DIO.frame();render();},show,travel,act,tap,project,get scene(){return scene;},get here(){return here;}};
