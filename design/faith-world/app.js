'use strict';
/* Camera, the hours of the day, the valley map, the card at the bottom, touch and drawing. */
const greeted={};let here=null,scene='map',env,mini=false;
const cam={tx:spring(0,18,8),ty:spring(1,18,8),tz:spring(0,18,8),dist:spring(15,14,7),pitch:spring(.32,14,7),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(0,30,10),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={dawn:{top:'#6c7fd0',mid:'#e7a9c0',hor:'#ffd9a8',sunC:'#ffd9a0',lit:'#b08068',sky:'#726a9c',gnd:'#50403c',rim:'#ffc4a8',night:.05,dir:[.55,.5,.55],w:'#4a6f97'},
 day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 dusk:{top:'#2b2a66',mid:'#a2497a',hor:'#ff9d52',sunC:'#ffb45e',lit:'#d8743f',sky:'#6a548a',gnd:'#3a2830',rim:'#ff9a62',night:.35,dir:[-.55,.34,.6],w:'#2c2f5c'},
 night:{top:'#04041a',mid:'#151550',hor:'#3f3474',sunC:'#000000',lit:'#4a5c99',sky:'#3b4a82',gnd:'#1c1c34',rim:'#7f8dff',night:1,dir:[.35,.7,.55],w:'#0e1440'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
const HOURS={dawn:['dawn','Morning light'],day:['sun','Full day'],dusk:['dusk','Evening'],night:['moon','Night watch']};
const clockHour=()=>{const h=new Date().getHours();return h>=5&&h<10?'dawn':h<17&&h>=10?'day':h>=17&&h<20?'dusk':'night';};
let phase=clockHour();
env=JSON.parse(JSON.stringify(TIMES[phase]));
function blendEnv(dt){const g=TIMES[phase],k=1-Math.exp(-dt*2.4);for(const f in g){if(Array.isArray(g[f]))env[f]=mix3(env[f],g[f],k);else env[f]=lerp(env[f],g[f],k);}}
for(const id of ORDER)PLACES[id].S={};
const cur=()=>scene==='town'?PLACES[here]:null;

function ground(t){if(t.mesh)return t.mesh;const n=150,W=56,D0=60,P=[],N=[],C=[],X=[],h=t.ground.h;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W,z=j/n*D0-44,e=.2;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=t.grass.map(hex);seed=11;let k=0,tries=0;
  while(k<2100&&tries++<12000){const x=rnd(-8,8),z=rnd(-8,7),y=h(x,z),col=t.ground.c(x,z);if(y<0||col[1]<col[0]*.96||t.avoid?.(x,z))continue;k++;const tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.08,.27),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.024,y,bz,bx+.024,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function scenery(t){if(t.scene)return t.scene;const s=seed;seed=29;t.scene=bake(()=>{hills(t.hills);meadow(t,150,t.avoid);t.build();});seed=s;return t.scene;}

/* ---------- the valley map ---------- */
const SPOT={morning:[0,.8],word:[-2.35,-.4],table:[2.4,-.3],prayer:[-2.3,2.35],path:[1.9,-2.9],stones:[2.3,2.55],chapel:[-1.5,-3],circle:[0,3.95]};
const ISLE=lathe([[.02,-1],[.34,-.8],[.55,-.5],[.86,-.3],[.97,-.1],[1,0]],44);
let VALLEY=null;
function valley(){if(VALLEY)return VALLEY;const s=seed;seed=51;
  VALLEY=bake(()=>{D(DISC,M(null,0,.45,0,0,0,0,4.4,1,5.6),'#8dbf55',{rim:.05});D(ISLE,M(null,0,.45,0,0,0,0,4.4,2.6,5.6),'#c08a5c',{rim:.35});D(DISC,M(null,0,.3,0,0,0,0,4.68,1,5.9),'#efdca4',{rim:0});
    for(let i=0;i<34;i++){const a=i/34*TAU,k=rnd(.9,1.06),x=cos(a)*4.3*k,z=sin(a)*5.45*k,r=rnd(.3,.62);D(DISC,M(null,x,.447,z,0,0,0,r),'#8dbf55',{rim:.05});D(DISC,M(null,x,.301+i*.0001,z,0,0,0,r+.24),'#efdca4',{rim:0});D(ISLE,M(null,x,.447,z,0,i,0,r,rnd(.7,1.5),r),'#b57f54',{rim:.35});}
    for(const id of ORDER){const a=SPOT.morning,b=SPOT[id],l=hyp(b[0]-a[0],b[1]-a[1]),n=Math.floor(l/.2);for(let k=1;k<n;k++)D(PEBBLE,M(null,lerp(a[0],b[0],k/n),.47,lerp(a[1],b[1],k/n),0,k,0,.085,.02,.075),'#f1dfb4',{noCast:true,em:.2});}
    // the still water
    for(let i=0;i<60;i++){const u=i/59,x=lerp(3.6,-3.7,u)+sin(u*9)*.35,z=lerp(-1.9,3.2,u)+cos(u*7)*.25;D(DISC,M(null,x,.455+i*.0002,z,0,0,0,.2+u*.09),'#6cc4de',{em:.3,gloss:1,noCast:true});}
    for(let i=0;i<230;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd()),x=cos(a)*r*4.1,z=sin(a)*r*5.2;if(ORDER.some(id=>hyp(x-SPOT[id][0],z-SPOT[id][1])<.9))continue;
      if(i%4===0)D(PEBBLE,M(null,x,.47,z,0,i,0,.07),pick(['#ffffff','#c9b0ff','#ffd23c']),{em:.3});else{rod(null,[x,.45,z],[x,.6,z],.025,'#70492c');canopy(x,.72,z,rnd(.13,.23),pick([['#5f8a58','#82a672'],['#3f6b47','#4f7f52'],['#8aa878','#a3bc8c']]),12,.95,.05);}}
    const at=(id,fn)=>{const[x,z]=SPOT[id];fn(x,z);};
    at('morning',(x,z)=>{D(PUFF,M(null,x,.45,z-.3,0,0,0,.55,.38,.45),'#7fae55');cross_(x,.75,z-.3,.8);for(const s of[-1,1])lantern(x+s*.55,.47,z+.1,true);});
    at('word',(x,z)=>{olive(x-.1,z-.3,.55);D(BOX,M(null,x+.3,.62,z+.15,.4,0,0,.3,.04,.2),'#fff9e8',{em:.3});D(BOX,M(null,x+.3,.52,z+.15,0,0,0,.14,.12,.1),'#cfc3ac');});
    at('table',(x,z)=>{D(BOX,M(null,x,.78,z,0,0,0,.46,.04,.24),'#a9794c');for(const s of[-1,1])D(BOX,M(null,x+s*.38,.6,z,0,0,0,.04,.16,.18),'#6e4a33');D(PUFF,M(null,x-.15,.89,z,0,0,0,.14,.08,.11),'#d99a52');D(CUP,M(null,x+.18,.82,z,0,0,0,.5),'#c9b05a',{gloss:1});});
    at('prayer',(x,z)=>{for(const[a,b]of[[-.4,.1],[0,-.2],[.4,.15]]){rod(null,[x+a,.45,z+b],[x+a,.8,z+b],.02,'#5a4632');lantern(x+a,.8,z+b,true);}});
    at('path',(x,z)=>{D(BEAK,M(null,x,.45,z-.15,0,.4,0,.85,1.1,.75),'#8aab68');D(BEAK,M(null,x+.45,.45,z+.1,0,1,0,.5,.65,.5),'#97b374');cross_(x,1.45,z-.15,.4);for(let i=0;i<4;i++)D(PEBBLE,M(null,x-.5+i*.17,.5+i*.09,z+.35-i*.1,0,0,0,.1,.04,.08),'#f2bc55');});
    at('stones',(x,z)=>{for(const[a,b,s]of[[-.22,0,.24],[.2,0,.22],[0,.2,.2],[0,.38,.14]])D(PEBBLE,M(null,x+a,.56+b,z,0,a*9,0,s,s*.72,s),'#bcae98');});
    at('chapel',(x,z)=>{D(BOX,M(null,x,.75,z,0,0,0,.3,.3,.24),'#fbf5e8');D(BEAK,M(null,x,1.04,z,0,PI/4,0,.5,.34,.42),'#8a4f46');D(BOX,M(null,x,1.2,z,0,0,0,.09,.2,.09),'#fbf5e8');cross_(x,1.4,z,.35,'#d9a441');});
    at('circle',(x,z)=>{fire(x,z);for(const[a,c]of[[-.6,'#e0655f'],[.6,'#2f8f6b']]){D(BEAK,M(null,x+a,.45,z,0,0,0,.14,.42,.14),c);BALL(null,x+a,.95,z,.11,.11,.11,'#8a5636');}});});
  seed=s;return VALLEY;}
function mapScene(){stampMesh(valley(),I());clouds();
  for(const[x,y,z,sc]of[[-5.6,.6,-4,.7],[5.8,.2,1.5,.8],[-5.2,-.3,5.4,.6]])for(const g of cloudProto())D(g.mesh,M(null,x+sin(T*.2+z)*.25,y,z,0,0,0,sc),[1,1,1],g.o);
  butterfly(0,1.4,1,1,'#ffd27a');const[x,z]=SPOT[here||'morning'],y=2+abs(sin(T*3))*.12;D(BEAK,M(null,x,y,z,PI,T,0,.14,.26,.14),'#f2bc55',{em:.6});}

/* ---------- words ---------- */
let bubbleT=0,bubbleAt=[0,2,0];
function say(s,p,sec=3){const b=$('bubble');b.textContent=s;bubbleAt=p;b.classList.remove('on');void b.offsetWidth;b.classList.add('on');bubbleT=T+sec;}
const zTop=()=>[zuri.x,zuri.y+1.45,zuri.z];
const rip=new Float32Array(16).fill(-99);let ripI=0;function ripple(x,z){rip.set([x,z,T,0],ripI*4);ripI=(ripI+1)%4;}

/* ---------- moving between places: unhurried ---------- */
function wipe(fn){if(REDUCED||window.__world?.manual)return fn();$('wipe').style.opacity=1;setTimeout(()=>{fn();$('wipe').style.opacity=0;},320);}
function snapCam(o){for(const k in o){cam[k].x=cam[k].t=o[k];cam[k].v=0;}}
function show(id){parts.length=0;$('bubble').classList.remove('on');bubbleT=0;
  if(!PLACES[id]){scene='map';snapCam({tx:0,ty:0,tz:.2,dist:19.6,pitch:1.02,yaw:0,fov:.96,shift:-.03});if(!REDUCED){cam.dist.x=27;cam.pitch.x=.7;}paint();return;}
  scene='town';here=id;const t=PLACES[id];mini=false;
  snapCam({tx:0,ty:.75,tz:-.5,dist:14.6,pitch:.5,yaw:0,fov:.96,shift:.2});scenery(t);ground(t);if(!REDUCED){cam.dist.x=20;cam.yaw.x=-.35;}
  [zuri.x,zuri.z]=t.start;zuri.y=t.ground.h(zuri.x,zuri.z);zuri.hop=null;zuri.mood='happy';zuri.prop=id==='word'?'book':id==='prayer'?'lantern':null;zuri.wave=1.6;zuri.face=0;
  setTimeout(()=>{if(here===id&&scene==='town'&&!UI.stack.length){zuri.mood='open';if(!greeted[id]){greeted[id]=1;say(t.hello,zTop(),2.6);}}},600);paint();}
function travel(id){if(scene==='town'&&id===here)return;beep(523,.5,.04);beep(784,.6,.03,.12);wipe(()=>{try{history.replaceState(history.state,'','#'+id);}catch(e){}show(id);});}
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if(id&&(id==='map'?scene!=='map':PLACES[id]&&id!==here))show(id);});

/* ---------- the card at the bottom ---------- */
const prow=(a,x,title,line,c)=>`<button class="rowi" data-a="${a}" data-x="${esc(x)}">${c?`<i class="dot" style="background:${c}"></i>`:''}<span class="grow">${esc(title)}${line?`<small>${esc(line)}</small>`:''}</span></button>`;
const btn=(a,l,go_,x='')=>`<button class="btn${go_?' go':''}" data-a="${a}" data-x="${esc(x)}">${l}</button>`;
const PANEL={
  morning(){const v=votd(),p=plan(),w=waiting();return `<q>${esc(v.text)}</q><p>${vref(v.ref,v.n)}</p>${lamps()}<div class="row">${btn('quiet','Ten quiet minutes',1)}${btn('week','My week')}</div>
    <div style="height:8px"></div>${prow('go','table','Today’s devotional',DEVO.title,'#e8a15a')}${p?prow('day',p.next,'Day '+(p.next+1)+' · '+p.days[p.next],p.name,'#2f8f6b'):''}${w.length?prow('go','prayer',w.length+(w.length>1?' people':' person')+' to pray for',w.map(x=>x.name).join(', '),'#4f4796'):''}${F().carry?prow('week','','Carrying this week',F().carry,'#b5764a'):''}`;},
  word(){return `<h2>${F().last}</h2><p>Where you left off.</p><div class="row">${btn('read','Continue reading',1,F().last)}${btn('study','Study it',0,F().last)}${btn('books','All / how I feel')}${F().memory.length?btn('memory','Verses'):''}</div>`;},
  table(){return `<h2>${DEVO.title}</h2><p>${DEVO.ref} · about 3 minutes · sample reading</p><div class="row">${btn('devo','Sit and read',1)}${btn('write','Write on it',0,'Devotional')}</div>`;},
  prayer(){const w=waiting().length;return `<h2>${w?w+' waiting for prayer':'Everyone is lit today'}</h2><p>${openReq().length} requests burning on the stone.</p><div class="row">${btn('pray','Pray with me',1)}${btn('prayers','Prayer list')}${btn('write','Add a request',0,'Prayer request')}</div>`;},
  path(){const p=plan();return p?`<h2>${p.name}</h2><p>Day ${p.next+1} of ${p.days.length}. The path waits for you.</p><div class="row">${btn('day','Read '+p.days[p.next],1,p.next)}${btn('plans','All days')}</div>`:`<h2>Choose a journey</h2><p>A few verses a day, at your own pace.</p><div class="row">${btn('plans','See plans',1)}</div>`;},
  stones(){return `<h2>${F().stones.length} stones set</h2><p>${esc(F().stones[0]?.title||'Your first story goes here.')}</p><div class="row">${btn('newStone','Add a story',1)}${btn('stones','Read them')}</div>`;},
  chapel(){const m=F().sermons[0];return `<h2>${esc(m?.title||'No sermons yet')}</h2><p>${m?esc(m.speaker)+' · '+fmt(m.d):'Record Sunday’s message.'}</p><div class="row">${btn('record','Record a sermon',1)}${m?btn('sermon','Notes',0,m.id):''}${btn('sermons','All')}</div>`;},
  circle(){const c=F().circle,r=c.posts.find(p=>!p.mine&&!p.done);return `<h2>${esc(c.name)}</h2>${r?prow('post',r.id,r.who+': '+r.kind.toLowerCase(),r.text,r.c):'<p>You’ve prayed with everyone.</p>'}<div class="row">${btn('circle','Open the circle',1)}</div>`;}};
const ACT={go:travel,quiet:()=>UI.go('quiet',{step:0}),week:()=>UI.go('week',{}),day:i=>UI.go('day',{i:+i}),read:r=>openReader(r),study:r=>UI.go('study',{ref:r,step:0}),books:()=>UI.go('books',{}),memory:()=>UI.go('memorise',{i:0,level:0}),
  devo:()=>UI.go('devotional',{}),write:k=>UI.go('write',{kind:k}),pray:()=>startPrayer(),prayers:()=>UI.go('prayers',{}),plans:()=>UI.go('plans',{}),newStone:()=>UI.go('studio',{step:0}),stones:()=>UI.go('stones',{}),
  record:()=>UI.go('record',{}),sermon:id=>UI.go('sermon',{id,tab:'notes'}),sermons:()=>UI.go('sermons',{}),post:id=>UI.go('post',{id}),circle:()=>UI.go('circle',{})};
const badges=()=>({prayer:waiting().length});
const DOCK=ORDER.map(id=>{const b=document.createElement('button');b.onclick=()=>travel(id);$('dock').appendChild(b);return b;});
const TAGS=ORDER.map(id=>{const e=document.createElement('button');e.className='tag';e.onclick=()=>travel(id);$('tags').appendChild(e);return e;});
function paint(){const p=$('panel'),bd=badges();
  DOCK.forEach((b,i)=>{const id=ORDER[i];b.innerHTML=ic(id)+'<span>'+PLACES[id].name+'</span>'+(bd[id]?`<em aria-label="${bd[id]} waiting">${bd[id]}</em>`:'');const on=scene==='town'&&id===here;if(on){b.setAttribute('aria-current','page');$('dock').scrollTo({left:b.offsetLeft-$('dock').clientWidth/2+b.offsetWidth/2,behavior:REDUCED?'auto':'smooth'});}else b.removeAttribute('aria-current');});
  TAGS.forEach((e,i)=>{e.innerHTML=ic(ORDER[i])+PLACES[ORDER[i]].name;});
  $('timeb').innerHTML=ic(HOURS[phase][0]);$('mapb').style.display=scene==='town'?'':'none';
  if(scene==='map'){p.classList.add('off');$('badge').innerHTML=ic('map');$('head').textContent='Still Waters';$('when').textContent=fmt(TODAY,{weekday:'long',day:'numeric',month:'long'});return;}
  const t=PLACES[here];$('badge').innerHTML=ic(here);$('head').textContent=t.name;$('when').textContent=here==='morning'?HOURS[phase][1]+' · '+fmt(TODAY,{weekday:'long'}):t.line;
  p.innerHTML=`<button id="grab" data-a="mini" data-x="" aria-label="${mini?'Show the card':'Hide the card and look around'}"><i></i></button><div id="body">${PANEL[here]()}</div>`;p.classList.toggle('min',mini);p.classList.remove('off');
  p.querySelectorAll('[data-a]').forEach(b=>b.onclick=()=>{const a=b.dataset.a;if(a==='mini'){mini=!mini;paint();}else ACT[a](b.dataset.x);});
  p.querySelectorAll('[data-do]').forEach(b=>b.onclick=()=>DO[b.dataset.do](b.dataset.x));frame();}
function frame(){if(scene==='town')cam.shift.t=clamp($('sheet').offsetHeight/(stage.clientHeight||844)*.8,0,.38);}
UI.onClose=()=>paint();

$('ask').innerHTML='<span>Pray, write or find</span><i>+</i>';$('ask').onclick=()=>openCommand();
$('mapb').innerHTML=ic('map');$('sound').innerHTML=ic('sound');$('mapb').onclick=()=>{beep(440,.1);wipe(()=>show('map'));};
$('timeb').onclick=()=>{const k=Object.keys(TIMES);phase=k[(k.indexOf(phase)+1)%k.length];paint();UI.toast(HOURS[phase][1]);beep(440,.2);};
$('sound').onclick=()=>{soundOn=!soundOn;$('sound').setAttribute('aria-label',soundOn?'Sound on':'Sound off');$('sound').classList.toggle('on',soundOn);chime();};
addEventListener('keydown',e=>{if(UI.stack.length||e.target.matches('input,textarea'))return;if(e.key==='/'||(e.key==='k'&&(e.metaKey||e.ctrlKey))){e.preventDefault();openCommand();}else if(e.key>='1'&&e.key<='8')travel(ORDER[+e.key-1]);});

/* ---------- camera and touch ---------- */
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(REDUCED?0:sin(T*.18)*.035),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  cam.eye=[t[0]+sin(yaw)*cos(p)*d,t[1]+sin(p)*d,t[2]+cos(yaw)*cos(p)*d];cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const P=persp(cam.fov.x,cv.width/cv.height,.3,240);P[9]=-cam.shift.x;cam.vp=mul(P,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return[(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}
let down=null;
stage.addEventListener('pointerdown',e=>{if(e.target.closest('button,#sheet,#screens'))return;down={x:e.clientX,y:e.clientY,yaw:cam.yaw.t,moved:false};});
addEventListener('pointermove',e=>{if(!down)return;const dx=e.clientX-down.x;if(hyp(dx,e.clientY-down.y)>8)down.moved=true;if(down.moved){const lim=scene==='map'?.5:.7;cam.yaw.t=clamp(down.yaw-dx*.004,-lim,lim);}});
addEventListener('pointerup',e=>{if(!down)return;const m=down.moved;down=null;if(!m){const r=stage.getBoundingClientRect();tap(e.clientX-r.left,e.clientY-r.top);}});
addEventListener('pointercancel',()=>down=null);
function tap(x,y){const near=(p,r)=>{const s=project(p);return s?hyp(s[0]-x,s[1]-y)/r:9;};
  if(scene==='map'){for(const id of ORDER){const[a,b]=SPOT[id];if(near([a,.9,b],38)<1)return travel(id);}return;}
  if(near([zuri.x,zuri.y+.55,zuri.z],34)<1){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.4;return openCommand();}
  const t=PLACES[here],hits=t.taps().map(([p,r,fn])=>[near(p,r),fn]).filter(h=>h[0]<1).sort((a,b)=>a[0]-b[0]);if(hits.length){beep(660,.12);return hits[0][1]();}
  const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th,dir=norm(add(add(cam.f,cam.r,nx),cam.u,ny));
  for(let s=2;s<60;s+=.08){const p=add(cam.eye,dir,s),g=t.ground.h(p[0],p[2]),water=t.pools&&g<-.1;
    if(p[1]<=(water?-.07:g)){if(water){ripple(p[0],p[2]);beep(520,.2);return;}if(p[2]<-2.2||abs(p[0])>3.5||p[2]>3.5)return;hopTo(p[0],p[2]);return;}}}
function hopTo(x,z){const y=cur().ground.h(x,z);zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,y,z],t:0,d:clamp(hyp(x-zuri.x,z-zuri.z)*.16,.34,.9)};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}

/* ---------- time passing and drawing ---------- */
function update(dt){T+=dt;watchSpeed(dt);const dark=env.night>.5;if(dark!==stage.classList.contains('dark'))stage.classList.toggle('dark',dark);blendEnv(dt);updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);
  const t=cur();if(t){const h=zuri.hop;if(h){h.t+=dt;const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=lerp(h.from[1],h.to[1],k)+sin(k*PI)*.7;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;}}
    if(!REDUCED&&t.pools&&rnd()<dt*.8)ripple(here==='word'?3.2+rnd(-.6,.6):rnd(-4,4),here==='word'?.8+rnd(-1.5,1.5):-1.75+rnd(-.25,.25));}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;$('bubble').classList.remove('on');}}
function world3(){const t=cur();if(!t){mapScene();return;}
  const g=ground(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(t),I());clouds();birds();{const s=seed;seed=83;t.draw(t.S);seed=s;}
  if(pass!=='glass')drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,.8));}
function render(){resize();updateCam(0);const t=cur();
  const sun=norm(env.dir),c=[cam.tx.x,0,cam.tz.x-(scene==='town'?1.5:0)],size=scene==='map'?8:9.5,lvp=mul(ortho(size,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);pass='shadow';world3();
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u,low=phase==='dusk'||phase==='dawn',side=phase==='dawn'?9:-9,sunAt=(az,el)=>{const a=az*PI/180,e=el*PI/180;return[sin(a)*cos(e),sin(e),-cos(a)*cos(e)];};gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,sunAt(low?side:14,low?3:12));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,sunAt(8,5));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=scene==='map'?[70,110]:[cam.dist.x+10,cam.dist.x+44],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  gl.uniform3fv(l.uLP,here==='circle'?[0,.9,.1]:[0,1.8,0]);const fl=here==='circle'?2.2+(REDUCED?0:sin(T*11)*.25):1;gl.uniform3fv(l.uLC,[1.6*env.night*fl,1.1*env.night*fl,.5*env.night*fl]);
  SIGNS=[];pass='main';world3();
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fogR);gl.uniform1i(q.uTex,1);
  const lightC=mix3([1.04,1,.94],[.56,.62,.9],env.night);
  for(const s of SIGNS){const tx=tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lightC,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}
  gl.activeTexture(gl.TEXTURE0);if(TEX.size>90){for(const[k,v]of TEX){gl.deleteTexture(v);TEX.delete(k);if(TEX.size<=60)break;}}
  if(scene==='map'||t?.pools){const w=WATER2.u,dir=sunAt(low?side:14,low?5:14);gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.55));gl.uniform3fv(w.uSun,dir);gl.uniform3fv(w.uSunC,env.sunC);gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
    for(const[x,y,z,sx,sz]of scene==='map'?[[0,-1.3,0,46,46]]:t.pools){gl.uniformMatrix4fv(w.uM,false,M(null,x,y,z,0,0,0,sx,1,sz));gl.drawElements(gl.TRIANGLES,DISC.n,gl.UNSIGNED_SHORT,0);}}
  gl.useProgram(LIT.p);pass='glass';gl.depthMask(false);world3();gl.depthMask(true);
  if(env.night>.05&&scene==='town')for(let i=0;i<40;i++){const x=sin(i*12.9+T*.2)*5,z=cos(i*7.7+T*.17)*4.5-.5,y=.4+((i*.37)%2.4)+sin(T+i)*.2;dot_([x,y,z],hex('#ffd45e'),env.night*(.3+.3*sin(T*2+i)),.28,0);dot_([x,y,z],hex('#fff4c0'),env.night*.9,.05,1);}
  for(const p of parts)dot_(p.p,p.c,min(1,(1-p.age/p.life)*1.6),p.s,p.k);flush(env.night>.4);
  finish(.54+cam.shift.x*.5,scene==='map'?.5:.8);L.clearRect(0,0,stage.clientWidth,stage.clientHeight);
  const Wd=stage.clientWidth,H=stage.clientHeight;
  TAGS.forEach((e,i)=>{const id=ORDER[i];if(scene!=='map'){e.style.display='none';return;}const[x,z]=SPOT[id],s=project([x,.45,z+.62]);if(!s)return;e.style.display='';e.classList.toggle('here',id===here);const half=e.offsetWidth/2+4;e.style.left=clamp(s[0],half,Wd-half)+'px';e.style.top=s[1]+'px';});
  const b=$('bubble'),bp=project(bubbleAt);if(bp){const half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,Wd-half)+'px';b.style.top=clamp(bp[1],150,H*.62)+'px';}}
let last=null,manual=false;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!manual){update(dt);if(!(UI.stack.length&&now-UI.at>900))render();}requestAnimationFrame(loop);}
function start(data){const id=location.hash.slice(1)||data?.here||'morning';show(id);if(F().lock)UI.go('locked',{},{plain:true});requestAnimationFrame(loop);}
window.claude?.hot?.snapshot?.(()=>({here:scene==='town'?here:null}));
window.claude?.hot?.ready?window.claude.hot.ready(start):start(window.claude?.hot?.data);
window.__world={manual:false,step(s){manual=true;this.manual=true;for(let t=0;t<s;t+=1/30)update(1/30);render();},show,travel,tap,project,get here(){return here;}};
