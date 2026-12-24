'use strict';
/* The camera, the drawing, moving between pages, and what every button does. */
let env,dark=matchMedia('(prefers-color-scheme: dark)').matches,ARG='',route='town';
const cam={tx:spring(0,30,11),ty:spring(1,30,11),tz:spring(0,30,11),dist:spring(14,24,9),pitch:spring(.4,24,9),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(.4,60,15),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 night:{top:'#04041a',mid:'#151550',hor:'#3f3474',sunC:'#000000',lit:'#4a5c99',sky:'#3b4a82',gnd:'#1c1c34',rim:'#7f8dff',night:1,dir:[.35,.7,.55],w:'#0e1440'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
env=JSON.parse(JSON.stringify(TIMES[dark?'night':'day']));
function blendEnv(dt){const g=TIMES[dark?'night':'day'],k=1-Math.exp(-dt*3);for(const f in g){if(Array.isArray(g[f]))env[f]=mix3(env[f],g[f],k);else env[f]=lerp(env[f],g[f],k);}}

const el=id=>document.getElementById(id),page=el('page');
const stageOf=()=>{const d=PAGES[route];if(!d||!d.stage)return null;if(route==='town'&&UIS.asList)return null;return STAGES[route==='project'&&!PROJECTS.length?'empty':d.stage];};
const winH=()=>{if(!stageOf())return 0;const h=stage.clientHeight;return Math.round(PAGES[route].home?h*.44:min(h*.36,330));};

/* ---------- world ---------- */
function ground(t){if(t.mesh)return t.mesh;const n=110,W_=48,D0=52,P_=[],N=[],C=[],X=[],h=t.ground.h;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W_,z=j/n*D0-38,e=.2;P_.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=GRASS.map(hex);seed=11;let k=0,tries=0;
  while(k<1700&&tries++<10000){const x=rnd(-8,8),z=rnd(-8,7),y=h(x,z),col=t.ground.c(x,z);if(y<0||col[1]<col[0]*.96||t.avoid?.(x,z))continue;k++;const tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.07,.22),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.06,lz=sin(a)*.06;GP.push(bx-.022,y,bz,bx+.022,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P_,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function scenery(t){if(t.scene)return t.scene;const s=seed;seed=29;t.scene=bake(()=>{hills(HILLS);meadow(t,110,t.avoid);t.build();});seed=s;return t.scene;}

function world3(){const t=stageOf();const g=ground(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(t),I());clouds();birds();
  {const s=seed;seed=83;t.draw();drawFx();seed=s;}
  if(pass!=='glass')drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,.64));}

function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(REDUCED?0:sin(T*.22)*.03),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  cam.eye=[t[0]+sin(yaw)*cos(p)*d,t[1]+sin(p)*d,t[2]+cos(yaw)*cos(p)*d];cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const Pm=persp(cam.fov.x,cv.width/cv.height,.3,240);Pm[9]=-cam.shift.x;cam.vp=mul(Pm,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return [(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}
const shiftFor=()=>{const H=stage.clientHeight||844,w=winH();return 1-2*((w*.58+8-min(page.scrollTop,w)*.45)/H);};

function render(){const t=stageOf();if(!t)return;resize();cam.shift.t=shiftFor();updateCam(0);
  const sun=norm(env.dir),c=[cam.tx.x,0,cam.tz.x-1],lvp=mul(ortho(8.5,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);pass='shadow';world3();
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u,sunAt=(az,e_)=>{const a=az*PI/180,e=e_*PI/180;return [sin(a)*cos(e),sin(e),-cos(a)*cos(e)];};gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,sunAt(14,12));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,sunAt(8,5));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=[cam.dist.x+9,cam.dist.x+40],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  gl.uniform3fv(l.uLP,[0,2.2,.5]);gl.uniform3fv(l.uLC,[1.6*env.night,1.1*env.night,.5*env.night]);
  SIGNS=[];pass='main';world3();
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fogR);gl.uniform1i(q.uTex,1);
  const lightC=mix3([1.04,1,.94],[.56,.62,.9],env.night);
  for(const s of SIGNS){const tx=tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lightC,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}
  gl.activeTexture(gl.TEXTURE0);if(TEX.size>90){for(const[k,v]of TEX){gl.deleteTexture(v);TEX.delete(k);if(TEX.size<=60)break;}}
  if(t.pools){const w=WATER2.u;gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.55));gl.uniform3fv(w.uSun,sunAt(14,14));gl.uniform3fv(w.uSunC,env.sunC);gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
    for(const[x,y,z,sx,sz]of t.pools){gl.uniformMatrix4fv(w.uM,false,M(null,x,y,z,0,0,0,sx,1,sz));gl.drawElements(gl.TRIANGLES,DISC.n,gl.UNSIGNED_SHORT,0);}}
  gl.useProgram(LIT.p);pass='glass';gl.depthMask(false);world3();gl.depthMask(true);
  if(env.night>.05)for(let i=0;i<34;i++){const x=sin(i*12.9+T*.2)*5,z=cos(i*7.7+T*.17)*4.5-.5,y=.4+((i*.37)%2.4)+sin(T+i)*.2;dot_([x,y,z],hex('#ffd45e'),env.night*(.3+.3*sin(T*2+i)),.26,0);dot_([x,y,z],hex('#fff4c0'),env.night*.9,.05,1);}
  for(const p of parts)dot_(p.p,p.c,min(1,(1-p.age/p.life)*1.6),p.s,p.k);flush(env.night>.4);
  finish(.54+cam.shift.x*.5,.55);
  const b=el('bubble'),bp=project([zuri.x,zuri.y+1.3,zuri.z]);if(bp){const half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,stage.clientWidth-half)+'px';b.style.top=clamp(bp[1]-page.scrollTop*.0,104,max(110,winH()-10))+'px';}}
const rip=new Float32Array(16).fill(-99);

let bubbleT=0;const greeted={};
const HELLO={town:'One thing is late. Start there?',projects:'Gold lanterns are news.',project:'A floor for each thing done.',promises:'Yours on this bank, theirs across.',prepare:'Take a seat. Here is who is coming.',wrapup:'Keep it and it goes in its crate.',add:'Long is fine.',people:'Tap someone.',ask:'No source, no answer.',empty:'Shall we lay the first floor?'};
function say(s,sec=3.2){const b=el('bubble');b.textContent=s;b.classList.add('on');bubbleT=T+sec;}
function update(dt){T+=dt;watchSpeed(dt);blendEnv(dt);cam.shift.t=shiftFor();updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);stepFx(dt);
  const t=stageOf();if(t){const h=zuri.hop;if(h){h.t+=dt;const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=lerp(h.from[1],h.to[1],k)+sin(k*PI)*.6;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;}}}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;el('bubble').classList.remove('on');}}

/* ---------- moving between pages ---------- */
const trail=[];
function go(name,arg=''){if(!PAGES[name]&&!DOCS[name])return;if(name===route&&arg===ARG){page.scrollTo({top:0,behavior:REDUCED?'auto':'smooth'});return;}
  trail.push([route,ARG,page.scrollTop]);show(name,arg);}
function back(){const t=trail.pop();if(t)show(t[0],t[1],t[2]);else if(route!=='town')show('town','');}
function show(name,arg='',scroll=0){route=name;ARG=arg;shut();FX.length=0;parts.length=0;el('bubble').classList.remove('on');bubbleT=0;
  try{history.replaceState(history.state,'','#'+name+(arg?'-'+arg:''));}catch(e){}
  const t=stageOf();if(t){const c=t.cam;for(const[k,v]of[['tx',0],['ty',c.ty],['tz',c.tz],['dist',c.dist],['pitch',c.pitch],['yaw',0]]){cam[k].x=cam[k].t=v;cam[k].v=0;}
    scenery(t);ground(t);[zuri.x,zuri.z]=t.zuri;zuri.y=t.ground.h(zuri.x,zuri.z);zuri.hop=null;zuri.face=0;zuri.yaw=0;zuri.mood='open';zuri.wave=1.4;
    zuri.prop=name==='library'||name==='note'?'book':name==='ask'?'lantern':null;if(!REDUCED){cam.dist.x=c.dist*1.22;cam.yaw.x=-.22;}}
  paint(true);page.scrollTop=scroll;if(t){cam.shift.x=shiftFor();if(HELLO[name]&&!greeted[name]){greeted[name]=1;setTimeout(()=>{if(route===name)say(HELLO[name]);},600);}}}
const viewSeg=()=>`<div class="seg" role="group" aria-label="View"><button aria-pressed="${!UIS.asList}" ${act('view','town')}>Town</button><button aria-pressed="${UIS.asList}" ${act('view','list')}>List</button></div>`;
function paint(fresh=false){const doc=DOCS[route],d=doc||PAGES[route],y=page.scrollTop,t=stageOf(),wh=winH();
  const title=typeof d.title==='function'?d.title(ARG):d.title,home=!!d.home;
  stage.classList.toggle('flat',!t);
  page.innerHTML=(t?`<div class="win" style="height:${wh}px" aria-label="The world for this page. Tap things in it."></div>`:'')+`<div class="sheet${fresh&&!REDUCED?' rise':''}">${home&&!t?viewSeg():''}${d.view(ARG)}</div>`;
  el('top').innerHTML=`${home?`<button class="round" aria-label="All screens" ${act('index')}>${ico('grid')}</button>`:`<button class="round" aria-label="Back" ${act('back')}>${ico('back')}</button>`}<h1>${title}</h1>${home&&t?viewSeg():''}
    ${home?`<button class="pillbtn" ${act('open','audit')}>Audit</button>`:''}${d.about?`<button class="round info" aria-label="About this screen" ${act('about')}>i</button>`:''}<button class="round" aria-label="${dark?'Day':'Evening'}" ${act('theme')}>${ico(dark?'sun':'moon')}</button>`;
  const scope=route==='project'?P(ARG).short.charAt(0)+P(ARG).short.slice(1).toLowerCase():route==='person'?first(ARG):'';
  const tabs=[['town','Work','town'],['projects','Projects','projects'],['add','Add','plus'],['meetings','Meetings','meet'],['promises','Promises','prom']];
  el('bottom').innerHTML=doc||route==='wrapup'?'':`<div class="askbar"><button class="askf" ${act('askHere',scope)}>${scope?'Ask about '+scope:'Ask Zuri anything'}</button><button class="round go" aria-label="Paste" ${act('open','add')}>${ico('paste')}</button></div>
    <nav>${tabs.map(([k,l,i])=>`<button class="${k==='add'?'add':''}" aria-current="${d.tab===k&&k!=='add'?'page':'false'}" ${act('tab',k)}>${ico(i)}<span>${l}</span>${k==='promises'&&mine().some(t=>t.late)?'<em></em>':''}</button>`).join('')}</nav>`;
  if(!fresh)page.scrollTop=y;onScroll();paintSide();
  const pa=el('paste');if(pa)pa.oninput=()=>SORT.text=pa.value;}
function onScroll(){const w=winH();el('top').classList.toggle('solid',!stageOf()||page.scrollTop>w-72);if(page.scrollTop>40)el('bubble').classList.remove('on');}
page.addEventListener('scroll',onScroll,{passive:true});
function scrollToId(id){el(id)?.scrollIntoView({behavior:REDUCED?'auto':'smooth',block:'center'});}
const lookUp=()=>{if(page.scrollTop<520)page.scrollTo({top:0,behavior:REDUCED?'auto':'smooth'});};

/* ---------- touch on the window into the world ---------- */
let down=null;
page.addEventListener('pointerdown',e=>{if(e.target.classList.contains('win'))down={x:e.clientX,y:e.clientY,yaw:cam.yaw.t,moved:false};});
addEventListener('pointermove',e=>{if(!down)return;const dx=e.clientX-down.x;if(hyp(dx,e.clientY-down.y)>8)down.moved=true;if(down.moved)cam.yaw.t=clamp(down.yaw-dx*.004,-.55,.55);});
addEventListener('pointercancel',()=>down=null);
addEventListener('pointerup',e=>{if(!down)return;const m=down.moved;down=null;if(m)return;const r=stage.getBoundingClientRect(),x=e.clientX-r.left,y=e.clientY-r.top,near=(p,rad)=>{const s=project(p);return s?hyp(s[0]-x,s[1]-y)/rad:9;};
  const t=stageOf();if(!t)return;if(near([zuri.x,zuri.y+.5,zuri.z],30)<1){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.4;say(HELLO[route]||'Ask me about this.',2.4);return;}
  const hit=t.taps().map(([p,rad,fn])=>[near(p,rad),fn]).filter(h=>h[0]<1).sort((a,b)=>a[0]-b[0])[0];if(hit){hit[1]();return;}
  const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th,dir=norm(add(add(cam.f,cam.r,nx),cam.u,ny));
  for(let s=2;s<60;s+=.08){const p=add(cam.eye,dir,s),g=t.ground.h(p[0],p[2]);if(p[1]<=g){if(abs(p[0])<3.6&&p[2]>-2.4&&p[2]<3.4){const gy=t.ground.h(p[0],p[2]);zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[p[0],gy,p[2]],t:0,d:.55};zuri.face=Math.atan2(p[0]-zuri.x,p[2]-zuri.z);zuri.sq.v-=4;}return;}}});

/* ---------- sheets, toasts ---------- */
function sheet(html){el('sheetwrap').innerHTML=`<div class="scrim" ${act('shut')}></div><div class="drawer" role="dialog" aria-modal="true"><i class="grab"></i>${html}</div>`;el('sheetwrap').classList.add('on');}
function shut(){el('sheetwrap').classList.remove('on');el('sheetwrap').innerHTML='';}
let toastT=null,undoFn=null;
function toast(t,undo){const e=el('toast');undoFn=undo||null;e.innerHTML=`<span>${t}</span>${undo?`<button ${act('undoToast')}>Undo</button>`:''}`;e.classList.add('on');clearTimeout(toastT);toastT=setTimeout(()=>e.classList.remove('on'),3200);}
const ask_=(title,line,field,ok)=>{sheet(`<h3>${title}</h3><p>${line}</p><input id="field" placeholder="${field}" aria-label="${field}"><div class="cta">${btn('fieldOk','Save')}${btn('shut','Cancel',{k:'quiet'})}</div>`);DO.fieldOk=()=>{const v=el('field').value.trim();shut();if(v)ok(v);};};

/* ---------- what the buttons do ---------- */
const slotPos=i=>[-1.95+(i%3)*.62,.2,.45+(i/3|0)*.55];
function tick(id){const t=PROMISES.find(x=>x.id===id);if(!t)return;const p=P(t.p),i=mine().indexOf(t);t.done=t.done?0:1;
  if(t.done){if(p.done<p.total)p.done++,t.floor=1;
    if(t.p==='atlas'&&!mine().some(x=>x.p==='atlas'&&x.late))p.health='risk';
    lookUp();if(route==='promises'&&i>=0)fly(slotPos(Math.min(i,4)),[2.3,.3,-1.9],p.color,{arc:1.6});
    else if(route==='project')fly([1.7,.5,.35],[-.35,.3+p.done*.49,-.6],p.color,{kind:'block',arc:1.2});
    else if(route==='promise')puff([-.15,1.2,-.1],40,{c:'#ffd45e',s:.16,up:2,spread:1.2,life:1,k:2}),chime();
    else if(stageOf())puff([0,1.2,0],30,{c:'#ffd45e',s:.15,up:1.8,spread:1,life:.9,k:2}),chime();
    toast('Done. A floor went up on '+p.name+'.',()=>{tick(id);});}
  else if(t.floor){p.done--;t.floor=0;if(t.late&&t.p==='atlas')p.health='late';}
  paint();}
const DO={
  jump(k){shut();trail.length=0;if(k==='list'){UIS.asList=true;show('town','');return;}if(k==='town')UIS.asList=false;const[n,a]=k.split(':');if(n!=='town')trail.push(['town','',0]);show(n,a||'');},
  back, index:()=>sheet(`<h3>All screens</h3>${indexHtml()}`), shut, theme(){dark=!dark;document.body.classList.toggle('dark',dark);paint();},
  about(){const a=PAGES[route].about;sheet(`<h3>About this screen</h3><p class="kicker">Replaces</p><p>${a.replaces}</p><p class="kicker">What changes</p><p>${a.change}</p>`);},
  open(x){const[n,a]=String(x).split(':');go(n,a||'');},
  tab(x){if(x===route&&!ARG)return page.scrollTo({top:0,behavior:'smooth'});trail.length=0;if(x!=='town')trail.push(['town','',0]);show(x,'');},
  view(x){UIS.asList=x==='list';if(route==='town')show('town','');else paint();},
  all(){UIS.all=!UIS.all;paint();}, tick, projTab(x){UIS.projTab=x;paint();},
  promTab(x){UIS.promTab=x;paint();}, briefFor(x){UIS.briefFor=x;paint();}, dial(x){UIS.dial=x;route==='settings'?paint():DO.projectMenu(ARG);},
  settle(x){const[id,k]=x.split(':'),p=P(id);p.clash.picked=k;p.health='late';if(mine().every(t=>t.p!==id||!t.late))p.health='good';lookUp();puff([-2.05,1.4,.55],40,{c:'#ffd45e',s:.16,up:1.8,spread:1.2,life:1,k:2});chime();toast('Launch date set to '+p.clash[k][0]+'.',()=>{p.clash.picked=null;paint();});paint();},
  unsettle(id){P(id).clash.picked=null;paint();},
  keep(){const w=WRAP[SORT.i];if(!w)return;const col={Decided:0,'To do':1,'Owed to you':2}[w.k],j=SORT.i;SORT.i++;lookUp();fly([0,.9,.12],[-1.25+col*1.25,.95,-.6],'#ffffff',{kind:'card',arc:.9,d:.65,done:()=>{}});SORT.kept.add(j);paint();},
  drop(){const j=SORT.i;SORT.dropped.add(j);SORT.i++;puff([0,.9,.12],18,{c:'#b9b3d6',s:.18,up:1,spread:.8,life:.6});paint();toast('Dropped.',()=>DO.unsort());},
  unsort(){if(!SORT.i)return;SORT.i--;SORT.kept.delete(SORT.i);SORT.dropped.delete(SORT.i);paint();},
  keepAll(){while(SORT.i<WRAP.length)SORT.kept.add(SORT.i++);chime();paint();}, resort(){SORT.i=0;SORT.kept.clear();SORT.dropped.clear();paint();},
  edit(){const w=WRAP[SORT.i];ask_('Change it','Say it the way you would.',w.t,v=>{w.t=v;paint();});},
  example(){SORT.text='Priya: can we move the launch to the 21st?\nMe: yes. I’ll send the new quote Monday.\nPriya: and both card and mobile wallet at launch.\nSam: I’ll chase the bank for sandbox keys.';paint();},
  read(){if(!SORT.text.trim())return toast('Paste something first, or use the example.');SORT.reading=true;paint();page.scrollTop=0;setTimeout(()=>{SORT.reading=false;SORT.read=true;SORT.found=[{t:'Launch date: 21 October',s:'Changes a fact · was 14 October',on:1},{t:'Send Priya the new quote',s:'New to-do · you · Monday',on:1},{t:'Card and mobile wallet at launch',s:'New decision',on:1},{t:'Sandbox keys from the bank',s:'Already on the list · no change',on:0}];chime();if(route==='add')paint();},2600);},
  found(i){SORT.found[i].on^=1;paint();}, cancelAdd(){SORT.read=false;paint();},
  file(){const n=SORT.found.filter(f=>f.on).length;SORT.read=false;SORT.text='';P('atlas').news+=n;go('project','atlas');toast(n+' changes filed to Atlas.',()=>{P('atlas').news-=n;paint();});},
  fileOne(id){const i=INBOX.findIndex(x=>x.id===id),x=INBOX[i];INBOX.splice(i,1);lookUp();fly([-.3,1.7,-.2],[2.2,.4,.8],'#fbf6ec',{kind:'card',arc:1});P(x.to).news++;paint();toast('Filed to '+P(x.to).name+'.',()=>{INBOX.splice(i,0,x);P(x.to).news--;paint();});},
  dismiss(id){const i=INBOX.findIndex(x=>x.id===id),x=INBOX[i];INBOX.splice(i,1);paint();toast('Dismissed.',()=>{INBOX.splice(i,0,x);paint();});},
  fileAll(){const all=INBOX.splice(0);all.forEach((x,i)=>setTimeout(()=>fly([-.3,1.7,-.2],[2.2-i*.4,.4,.8],'#fbf6ec',{kind:'card',arc:1}),i*160));paint();toast(all.length+' filed.',()=>{INBOX.push(...all);paint();});},
  elsewhere(id){sheet(`<h3>File it where?</h3>${rows(PROJECTS.filter(p=>!p.locked).map(p=>row({dot:p.color,t:p.name,go:['moveTo',id+':'+p.id]})))}`);},
  moveTo(x){const[id,p]=x.split(':');INBOX.find(i=>i.id===id).to=p;shut();DO.fileOne(id);},
  agenda(i){AGENDA[i].on^=1;paint();}, addAgenda(){ask_('Add to the agenda','Kept on this phone for this meeting.','What do you want to raise?',v=>{AGENDA.push({t:v,why:'Added by you',on:1});paint();});},
  grill(){sheet(`<p class="kicker">Zuri, playing Priya</p><h3>“You said Monday. Where is the quote?”</h3><p>Answer as you would in the room.</p><textarea rows="3" aria-label="Your answer" placeholder="Type, or hold to speak"></textarea><div class="cta">${btn('grillNext','Answer')}${btn('shut','Stop',{k:'quiet'})}</div>`);},
  grillNext(){sheet(`<p class="kicker">Zuri</p><h3>Lead with the date you can keep.</h3><p>Then give the reason in one sentence. You have the call notes to back it up.</p><div class="cta">${btn('shut','Done')}${btn('grill','Another question',{k:'quiet'})}</div>`);},
  record(){sheet(`<p class="kicker">Recorder</p><h3>Record ${route==='prepare'?'this meeting':'a meeting'}</h3><p>This opens the app’s recorder, which keeps its own design. When it ends you land on the wrap-up.</p><div class="cta">${btn('recorded','See the wrap-up')}${btn('shut','Close',{k:'quiet'})}</div>`);},
  recorded(){shut();DO.resort();go('wrapup','w1');},
  speak(){toast('Opens the mic. What you say lands in the box.');}, writeNote(){toast('Opens a blank note, not a list.');},
  play(x){toast('Plays the recording at '+x.split('· ').pop()+'.');},
  nudge(id){const t=PROMISES.find(x=>x.id===id);sheet(`<p class="kicker">To ${who(t.who).name}</p><h3>A short nudge</h3><textarea rows="4" aria-label="Message">Hi ${first(t.who)}, quick check on this: ${t.t.toLowerCase()}. Is there anything you need from me?</textarea><div class="cta">${btn('copy','Copy',{i:'paste'})}${btn('share','Share',{k:'quiet',i:'send'})}</div><p class="small">You send it. Nothing goes out by itself.</p>`);},
  when(id){sheet(`<h3>Move it to</h3><div class="slots">${['Today','Tomorrow','Fri','Next Mon'].map(d=>`<button class="chip" ${act('moveDue',id+':'+d)}>${d}</button>`).join('')}</div>`);},
  moveDue(x){const[id,d]=x.split(':'),t=PROMISES.find(p=>p.id===id);t.due=d;t.late=0;shut();paint();},
  copy(){shut();toast('Copied.');}, share(){shut();toast('Opens the phone’s share sheet.');}, pdf(){toast('Makes a PDF.');}, image(){toast('Makes a picture to send.');}, circle(){toast('Shares to a Work Circle, after you confirm.');},
  change(){toast('Opens this setting.');}, switch(_,b){b.setAttribute('aria-checked',b.getAttribute('aria-checked')!=='true');}, undo(){toast('Undone.');}, undoToast(){el('toast').classList.remove('on');undoFn?.();},
  confirm(id){const d=DECISIONS.find(x=>x.id===id);d.ok=1;lookUp();puff([-1.8+DECISIONS.indexOf(d)*1.2,1,-.6],30,{c:'#ffd45e',s:.15,up:1.6,spread:.9,life:.9,k:2});chime();paint();},
  notDecided(id){const i=DECISIONS.findIndex(d=>d.id===id),[d]=DECISIONS.splice(i,1);paint();toast('Removed from decisions.',()=>{DECISIONS.splice(i,0,d);paint();});},
  replace(id){const d=DECISIONS.find(x=>x.id===id);ask_('Replace this decision','The old one stays in history.','What was decided instead?',v=>{d.t=v;d.when='Today';paint();});},
  projectMenu(id){const p=P(id);sheet(`<h3>${p.name}</h3><p class="kicker">How much Zuri does here</p>${chips([['Watch','Watch'],['Propose','Propose'],['Safe','Safe things']],UIS.dial,'dial')}
    ${rows([row({t:'Book a meeting',go:['open','schedule']}),row({t:'Brief',s:'A page to send',go:['open','brief:'+id]}),row({t:'Share this page',go:['open','share:'+id]}),row({t:'Tidy up',s:'Duplicates, stale questions, late tasks',go:['tidy','']}),row({t:'Lock this project',s:'Zuri stops reading it',go:['lock',id]}),row({t:'Rename, archive or delete',go:['change','']})])}`);},
  lock(id){P(id).locked=true;shut();paint();toast('Locked.',()=>{P(id).locked=false;paint();});}, unlock(){P(ARG).locked=false;paint();toast('Unlocked.');},
  tidy(){sheet(`<h3>Tidy up</h3><p>3 suggestions. Nothing changes until you apply them.</p>${rows([row({t:'Merge two “send quote” tasks',right:'<button class="sw" role="switch" aria-checked="true" aria-label="Merge" data-do="switch"><i></i></button>'}),row({t:'Close “pick a date”: it was decided',right:'<button class="sw" role="switch" aria-checked="true" aria-label="Close" data-do="switch"><i></i></button>'}),row({t:'Chase: who tests payments?',right:'<button class="sw" role="switch" aria-checked="true" aria-label="Chase" data-do="switch"><i></i></button>'})])}<div class="cta">${btn('tidied','Apply')}</div>`);},
  tidied(){shut();toast('Tidied.',()=>{});},
  addTask(){ask_('New task','For '+(route==='project'?P(ARG).name:'your list')+'.','What needs doing?',v=>{PROMISES.push({id:'t'+(PROMISES.length+1),t:v,who:'me',to:'priya',p:route==='project'?ARG:'atlas',due:'Fri',done:0,q:'Added by you.',src:'Typed today'});paint();});},
  newProject(){ask_('New project','A house goes up for it.','Name the project',v=>{PROJECTS.push({id:'p'+PROJECTS.length,name:v,short:v.split(' ')[0].toUpperCase(),color:'#3f8fb8',health:'good',done:0,total:3,news:0,stands:'Nothing here yet. Paste something to start it.',facts:[],steps:[],missing:''});paint();});},
  addPerson(){ask_('New person','Only you see this.','Name',v=>{PEOPLE.push({id:'x'+PEOPLE.length,name:v,role:'Added today',dress:'#3f8fb8'});paint();});},
  slot(x){[SCHED.c,SCHED.r]=x.split(':').map(Number);paint();}, len(x){SCHED.len=+x;paint();}, book(){toast('Added to your calendar, invitations sent after you confirm.');},
  askHere(scope){UIS.ask=null;go('ask','');if(scope){UIS.ask='What is open on '+scope+'?';paint();}}, ask(q){UIS.ask=q;page.scrollTop=0;paint();}, askAbout(x){UIS.ask='What about '+x+'?';go('ask','');}
};
document.addEventListener('click',e=>{const b=e.target.closest('[data-do]');if(!b)return;const fn=DO[b.dataset.do];if(fn){e.preventDefault();fn(b.dataset.x,b);}});
addEventListener('keydown',e=>{if(e.key==='Escape'){el('sheetwrap').classList.contains('on')?shut():back();}});

/* ---------- run ---------- */
function fromHash(){const h=location.hash.slice(1),i=h.indexOf('-'),n=i<0?h:h.slice(0,i),a=i<0?'':h.slice(i+1);return PAGES[n]||DOCS[n]?[n,a]:['town',''];}
addEventListener('hashchange',()=>{const[n,a]=fromHash();if(n!==route||a!==ARG){trail.push([route,ARG,0]);show(n,a);}});
let last=null,manual=false;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!manual){update(dt);if(page.scrollTop<winH()+10)render();}requestAnimationFrame(loop);}
function start(data){document.body.classList.toggle('dark',dark);const[n,a]=location.hash?fromHash():[data?.route||'town',data?.arg||''];show(n,a);requestAnimationFrame(loop);}
window.claude?.hot?.snapshot?.(()=>({route,arg:ARG}));
window.claude?.hot?.ready?window.claude.hot.ready(start):start(window.claude?.hot?.data);
new ResizeObserver(()=>paint()).observe(stage);
window.__world={manual:false,step(s){manual=true;this.manual=true;for(let t=0;t<s;t+=1/30)update(1/30);render();},show};
