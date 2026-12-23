'use strict';
/* Camera, the clock of the working day, the town map, the card at the bottom, touch and drawing. */
const greeted={};let here=null,scene='map',env,phase='before',pendingFly=null,mini=false;
const cam={tx:spring(0,18,8),ty:spring(1,18,8),tz:spring(0,18,8),dist:spring(15,14,7),pitch:spring(.32,14,7),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(0,30,10),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={before:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 after:{top:'#2b2a66',mid:'#a2497a',hor:'#ff9d52',sunC:'#ffb45e',lit:'#d8743f',sky:'#6a548a',gnd:'#3a2830',rim:'#ff9a62',night:.35,dir:[-.55,.34,.6],w:'#2c2f5c'},
 done:{top:'#04041a',mid:'#151550',hor:'#3f3474',sunC:'#000000',lit:'#4a5c99',sky:'#3b4a82',gnd:'#1c1c34',rim:'#7f8dff',night:1,dir:[.35,.7,.55],w:'#0e1440'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
env=JSON.parse(JSON.stringify(TIMES.before));
const PHASE={before:['sun','Morning, before 10:30'],after:['dusk','After the meeting'],done:['moon','Day’s done']};
function setPhase(p){phase=p;paint();}
function blendEnv(dt){const g=TIMES[phase],k=1-Math.exp(-dt*2.4);for(const f in g){if(Array.isArray(g[f]))env[f]=mix3(env[f],g[f],k);else env[f]=lerp(env[f],g[f],k);}}
for(const id of ORDER)PLACES[id].S={fly:null,wave:0,grow:Array.from({length:4},()=>spring(1,60,9))};
const cur=()=>scene==='town'?PLACES[here]:null;

function ground(t){if(t.mesh)return t.mesh;const n=150,WD_=56,D0=60,P=[],N=[],C=[],X=[],h=t.ground.h;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*WD_,z=j/n*D0-44,e=.2;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=t.grass.map(hex);seed=11;let k=0,tries=0;
  while(k<2100&&tries++<12000){const x=rnd(-8,8),z=rnd(-8,7),y=h(x,z),col=t.ground.c(x,z);if(y<0||col[1]<col[0]*.96||t.avoid?.(x,z))continue;k++;const tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.08,.27),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.024,y,bz,bx+.024,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function scenery(t){if(t.scene)return t.scene;const s=seed;seed=29;t.scene=bake(()=>{hills(t.hills);meadow(t,150,t.avoid);t.build();});seed=s;return t.scene;}

/* ---------- the town map ---------- */
const SPOT={today:[0,.7],projects:[-2.35,-.5],post:[2.4,-.35],promises:[-2.3,2.35],meetings:[2.25,2.6],notes:[-1.55,-3],people:[0,3.95],week:[1.9,-2.8]};
const ISLE=lathe([[.02,-1],[.34,-.8],[.55,-.5],[.86,-.3],[.97,-.1],[1,0]],44);
let TOWN=null;
function townScene(){if(TOWN)return TOWN;const s=seed;seed=51;
  TOWN=bake(()=>{D(DISC,M(null,0,.45,0,0,0,0,4.4,1,5.6),'#8dbf55',{rim:.05});D(ISLE,M(null,0,.45,0,0,0,0,4.4,2.6,5.6),'#c08a5c',{rim:.35});D(DISC,M(null,0,.3,0,0,0,0,4.68,1,5.9),'#efdca4',{rim:0});
    for(let i=0;i<34;i++){const a=i/34*TAU,k=rnd(.9,1.06),x=cos(a)*4.3*k,z=sin(a)*5.45*k,r=rnd(.3,.62);D(DISC,M(null,x,.447,z,0,0,0,r),'#8dbf55',{rim:.05});D(DISC,M(null,x,.301+i*.0001,z,0,0,0,r+.24),'#efdca4',{rim:0});D(ISLE,M(null,x,.447,z,0,i,0,r,rnd(.7,1.5),r),'#b57f54',{rim:.35});}
    for(let i=0;i<ORDER.length;i++){const a=SPOT.today,b=SPOT[ORDER[i]],l=hyp(b[0]-a[0],b[1]-a[1]),n=Math.floor(l/.2);for(let k=1;k<n;k++)D(PEBBLE,M(null,lerp(a[0],b[0],k/n),.47,lerp(a[1],b[1],k/n),0,k,0,.085,.02,.075),'#f1dfb4',{noCast:true,em:.2});}
    for(let i=0;i<230;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd()),x=cos(a)*r*4.1,z=sin(a)*r*5.2;if(ORDER.some(id=>hyp(x-SPOT[id][0],z-SPOT[id][1])<.85))continue;
      if(i%4===0)D(PEBBLE,M(null,x,.47,z,0,i,0,.07),pick(['#ffd23c','#ff8fb3','#ffffff']),{em:.3});else{rod(null,[x,.45,z],[x,.6,z],.025,'#70492c');canopy(x,.72,z,rnd(.13,.24),pick([['#4a9446','#5ca94c'],['#3d823f','#4a9446'],['#6db556','#86c45c']]),14,.95,.05);}}
    const at=(id,fn)=>{const[x,z]=SPOT[id];fn(x,z);},box=(x,y,z,sx,sy,sz,c,o)=>D(BOX,M(null,x,y,z,0,0,0,sx,sy,sz),c,o),roof=(x,y,z,s,c)=>D(BEAK,M(null,x,y,z,0,PI/4,0,s,s*.7,s),c);
    at('today',(x,z)=>{box(x,1,z-.3,.2,.55,.18,'#e9d3a8');roof(x,1.55,z-.3,.38,'#b5562f');D(DISC,M(null,x,1.35,z-.11,PI/2,0,0,.13),'#fff8e4',{em:.5});box(x,.62,z+.25,.35,.05,.18,'#a9794c');});
    at('projects',(x,z)=>{[['#e0655f',-.4,.5],['#4f8fd8',0,.8],['#3f9a52',.4,.35]].forEach(([c,a,h])=>{box(x+a,.45+h/2,z-.1,.16,h/2,.16,c);roof(x+a,.45+h,z-.1,.28,'#8b4a3a');});});
    at('post',(x,z)=>{box(x,.75,z,.26,.3,.2,'#d9453b',{gloss:.7});D(CYL,M(null,x,1.05,z-.2,PI/2,0,0,.26,.4,.26),'#d9453b',{gloss:.7});});
    at('promises',(x,z)=>{D(DISC,M(null,x,.47,z,0,0,0,.85,1,.42),'#5fc0e0',{em:.35,gloss:1});for(let i=0;i<5;i++)box(x,.52+sin(i/4*PI)*.2,z-.48+i*.24,.22,.03,.11,'#a9744a');});
    at('meetings',(x,z)=>{D(CYL,M(null,x,.45,z,0,0,0,.34,.25,.34),'#a9794c');D(BEAK,M(null,x,1.15,z,0,0,0,.7,.45,.7),'#c9a45a');rod(null,[x,.6,z],[x,1.2,z],.03,'#70492c');});
    at('notes',(x,z)=>{box(x,.85,z,.55,.4,.16,'#8a5a36');for(let i=0;i<8;i++)box(x-.42+i*.12,.9,z+.17,.045,.22,.02,['#e0655f','#4f8fd8','#8a66cc','#3f9a52'][i%4]);});
    at('people',(x,z)=>{[['#2f8f6b',-.35],['#4f8fd8',0],['#8a66cc',.35]].forEach(([c,a])=>{D(BEAK,M(null,x+a,.45,z,0,0,0,.14,.42,.14),c);BALL(null,x+a,.95,z,.11,.11,.11,'#8a5636');});});
    at('week',(x,z)=>{[.25,.45,.35,.65,.8].forEach((h,i)=>box(x-.4+i*.2,.45+h/2,z,.07,h/2,.1,'#f2bc55',{em:.2}));});});
  seed=s;return TOWN;}
function mapScene(){stampMesh(townScene(),I());clouds();
  for(const[x,y,z,sc]of[[-5.6,.6,-4,.7],[5.8,.2,1.5,.8],[-5.2,-.3,5.4,.6]])for(const g of cloudProto())D(g.mesh,M(null,x+sin(T*.2+z)*.25,y,z,0,0,0,sc),[1,1,1],g.o);
  butterfly(0,1.4,1,1,'#ffb13c');const[x,z]=SPOT[here||'today'];marker(x,1.9,z);}

/* ---------- words ---------- */
let bubbleT=0,bubbleAt=[0,2,0],toastT=0;
function say(s,p,sec=3){const b=$('bubble');b.textContent=s;bubbleAt=p;b.classList.remove('on');void b.offsetWidth;b.classList.add('on');bubbleT=T+sec;}
const zTop=()=>[zuri.x,zuri.y+1.45,zuri.z];
const rip=new Float32Array(16).fill(-99);let ripI=0;function ripple(x,z){rip.set([x,z,T,0],ripI*4);ripI=(ripI+1)%4;}

/* ---------- moving between places: quick, because this is work ---------- */
function wipe(fn){if(REDUCED||window.__town?.manual)return fn();$('wipe').style.opacity=1;setTimeout(()=>{fn();$('wipe').style.opacity=0;},220);}
function snapCam(o){for(const k in o){cam[k].x=cam[k].t=o[k];cam[k].v=0;}}
function show(id){parts.length=0;$('bubble').classList.remove('on');bubbleT=0;
  if(!PLACES[id]){scene='map';snapCam({tx:0,ty:0,tz:.2,dist:19.6,pitch:1.02,yaw:0,fov:.96,shift:-.03});if(!REDUCED){cam.dist.x=27;cam.pitch.x=.7;}paint();return;}
  scene='town';here=id;const t=PLACES[id],S=t.S;mini=false;
  snapCam({tx:0,ty:.7,tz:-.45,dist:15,pitch:.54,yaw:0,fov:.96,shift:.2});scenery(t);ground(t);if(!REDUCED){cam.dist.x=19;cam.yaw.x=-.3;}
  [zuri.x,zuri.z]=t.start;zuri.y=t.ground.h(zuri.x,zuri.z);zuri.hop=null;zuri.mood='happy';zuri.prop=id==='notes'?'book':null;zuri.wave=1.6;zuri.face=0;
  if(id==='projects')S.grow.forEach((g,i)=>{g.x=.15;g.v=-i*.5;});
  if(id==='post'&&pendingFly){S.fly={t:T+.3,to:pendingFly};pendingFly=null;}
  setTimeout(()=>{if(here===id&&scene==='town'){zuri.mood='open';if(!greeted[id]){greeted[id]=1;say(t.hello,zTop(),2.2);}}},500);paint();}
function travel(id){if(scene==='town'&&id===here&&!pendingFly)return;beep(520,.12);wipe(()=>{try{history.replaceState(history.state,'','#'+id);}catch(e){}show(id);});}
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if(id&&(id==='map'?scene!=='map':PLACES[id]&&id!==here))show(id);});

/* ---------- the card at the bottom ---------- */
const prow=(a,x,title,line,c)=>`<button class="rowi" data-a="${a}" data-x="${esc(x)}">${c?`<i class="dot" style="background:${c}"></i>`:''}<span class="grow">${esc(title)}${line?`<small>${esc(line)}</small>`:''}</span></button>`;
const btn=(a,l,go,x='')=>`<button class="btn${go?' go':''}" data-a="${a}" data-x="${x}">${l}</button>`;
const words_=n=>wordCount(n.text).toLocaleString()+' words';
const PANEL={
  today(){const n=needs(),m=nextMeet(),last=resumeNote();
    if(!DB.d.chosen)return `<h2>Who’s working here?</h2><p>The town fills with that person’s work. You can change it any time.</p>${Object.entries(WHO).map(([k,w])=>prow('who',k,w.label,w.line)).join('')}`;
    if(phase==='done')return `<h2>Day’s done</h2><p>${tasks(i=>i.doneAt===TODAY).length} finished today. Tomorrow starts with ${W().meetings.find(m=>m.day)?.title||'a clear morning'}.</p><div class="row">${btn('plan','Plan tomorrow',1)}${btn('friday','This week')}</div>`;
    return `<h2>${n.length?n.length+(n.length>1?' things need you':' thing needs you'):'You’re clear'}</h2>${n.slice(0,1).map(x=>prow(x.go[0],x.go[1],x.t,x.s,x.c)).join('')}${last?prow('read',last.id,'Keep reading: '+last.title,words_(last)+' · '+last.from,proj(last.project)?.color):''}<div class="row">${m?btn('prep','Prepare for '+m.time,1,m.id):''}${btn('plan','Plan my day',!m)}</div>`;},
  projects(){return `<h2>Your ${WHO[DB.d.who].word.toLowerCase()}</h2>${W().projects.map(p=>{const s=stats(p.id);const n=newsOf(p.id),line=newsLine(n);return prow('project',p.id,p.name,line||`${HEALTH[s.health][1]} · ${s.done}/${s.total} done · ${s.why}`,n.fresh?'#f2b21f':HEALTH[s.health][0]);}).join('')}<p class="legend">${[['#ffd15c','new'],['#3f9a52','settled'],['#e8a33a','decide'],['#d9453b','late']].map(([c,t])=>`<span><i style="background:${c}"></i>${t}</span>`).join('')}</p>`;},
  post(){return `<h2>Add to a project</h2><p>A whole AI chat, an email thread, a voice note. It is kept as it is, and the project page is updated from it.</p><div class="tiles">${['paste','speak','write'].map((k,i)=>`<button class="tile${i?'':' go'}" data-a="add" data-x="${k}">${icon(['upload','chat','pen'][i])}<span>${['Paste','Speak','Write'][i]}</span></button>`).join('')}</div>`;},
  promises(){const a=iOwe(),b=owedMe();return `<h2>You owe ${a.length}, they owe ${b.length}</h2>${[...a.filter(late),...b.filter(late),...a.filter(t=>!late(t))].slice(0,3).map(t=>prow('task',t.id,t.title,(t.owner==='me'?'For '+first(t.to):first(t.owner)+' owes you')+' · '+when(t.due),late(t)?'#d9453b':t.owner==='me'?'#e8a33a':'#4f8fd8')).join('')}<div class="row">${btn('owe','See all',1)}</div>`;},
  meetings(){const m=nextMeet(),w=phase==='after'&&!W().wrapped;return (w?`<h2>Wrap up ${lastDone().title}</h2><p>The transcript is ready. Check what it changes.</p><div class="row">${btn('wrap','Review them',1)}</div>`:'')+(m?`<h2>${m.title}</h2><p>${m.day?'Tomorrow':'Today'} ${m.time} with ${m.who.map(first).join(' and ')}</p><div class="row">${btn('prep','Prepare',!w,m.id)}${btn('live','Start now',0,m.id)}</div>`:'<h2>No more meetings</h2>');},
  notes(){return `<h2>${W().notes.length} notes, ${W().notes.reduce((s,n)=>s+wordCount(n.text),0).toLocaleString()} words</h2>${[...W().notes].sort((a,b)=>a.ago-b.ago).slice(0,2).map(n=>prow('read',n.id,n.title,words_(n)+' · '+n.from,proj(n.project)?.color)).join('')}<div class="row">${btn('library','Search all',1)}${btn('parts','Page parts')}</div>`;},
  people(){return `<h2>People</h2>${W().people.slice(0,5).map(p=>({p,a:iOwe().filter(t=>t.to===p.id).length,b:owedMe().filter(t=>t.owner===p.id).length})).filter(x=>x.a+x.b).slice(0,3).map(x=>prow('person',x.p.id,x.p.name,[x.a&&'you owe '+x.a,x.b&&'owes you '+x.b].filter(Boolean).join(' · '),x.p.dress)).join('')||'<p>Nothing owed either way.</p>'}`;},
  week(){const d=tasks(i=>i.done&&i.doneAt&&diff(i.doneAt)>-7).length;return `<h2>${d} finished this week</h2><p>${W().streak} days in a row. Each column in the yard is a day.</p><div class="row">${btn('friday','Friday wrap and update',1)}</div>`;}};
const ACT={project:openProject,task:openTask,person:id=>UI.go('person',{id}),read:id=>openNote(id),note:id=>openNote(id),library:()=>UI.go('library',{}),parts:()=>UI.go('parts',{}),add:k=>openAdd(k),
  who:k=>{DB.d.chosen=true;switchWho(k);},plan:()=>UI.go('plan'),friday:()=>UI.go('friday',{}),prep:id=>UI.go('prep',{id}),live:id=>DO.live(id),wrap:()=>DO.wrap(),nudge:id=>UI.go('nudge',{id}),owe:()=>UI.go('owe',{})};
SCREENS.owe={theme:'paper',view:()=>bar('Promises','',{close:true})+`<div class="body"><span class="label">You owe</span>${rows(iOwe(),'Nothing. Lovely.')}<span class="label">Owed to you</span>${rows(owedMe(),'Nothing open.')}<span class="label">Other open tasks</span>${rows(openT(t=>t.owner==='me'&&!t.to),'None.')}</div>`};

const badges=()=>({projects:W().projects.filter(p=>newsOf(p.id).fresh).length,promises:[...iOwe(),...owedMe()].filter(late).length,meetings:phase==='after'&&!W().wrapped&&lastDone()?1:0,today:needs().length});
const DOCK=ORDER.map(id=>{const b=document.createElement('button');b.onclick=()=>travel(id);$('dock').appendChild(b);return b;});
const TAGS=ORDER.map(id=>{const e=document.createElement('button');e.className='tag';e.onclick=()=>travel(id);$('tags').appendChild(e);return e;});
function paint(){const p=$('panel'),bd=badges();
  DOCK.forEach((b,i)=>{const id=ORDER[i];b.innerHTML=ic(id)+'<span>'+PLACES[id].name+'</span>'+(bd[id]?`<em>${bd[id]}</em>`:'');const on=scene==='town'&&id===here;if(on){b.setAttribute('aria-current','page');$('dock').scrollTo({left:b.offsetLeft-$('dock').clientWidth/2+b.offsetWidth/2,behavior:REDUCED?'auto':'smooth'});}else b.removeAttribute('aria-current');});
  TAGS.forEach((e,i)=>{const id=ORDER[i];e.innerHTML=ic(id)+PLACES[id].name+(bd[id]?` <em>${bd[id]}</em>`:'');});
  $('timeb').innerHTML=ic(PHASE[phase][0]);$('mapb').style.display=scene==='town'?'':'none';
  if(scene==='map'){p.classList.add('off');$('badge').innerHTML=ic('map');$('head').textContent='Your work town';$('when').textContent=PHASE[phase][1];return;}
  const t=PLACES[here];$('badge').innerHTML=ic(here);$('head').textContent=t.name;$('when').textContent=here==='today'?PHASE[phase][1]:t.line;
  p.innerHTML=`<button id="grab" data-a="mini" data-x="" aria-label="${mini?'Show the card':'Hide the card and look around'}"><i></i></button><div id="body">${PANEL[here]()}</div>`;p.classList.toggle('min',mini);p.classList.remove('off');
  p.querySelectorAll('[data-a]').forEach(b=>b.onclick=()=>{const a=b.dataset.a;if(a==='mini'){mini=!mini;paint();}else ACT[a](b.dataset.x);});frame();}
function frame(){if(scene==='town')cam.shift.t=clamp($('sheet').offsetHeight/(stage.clientHeight||844)*.8,0,.36);}
const repaintTown=()=>paint();
UI.onClose=()=>{paint();if(scene==='town'&&here==='post'&&pendingFly){PLACES.post.S.fly={t:T+.3,to:pendingFly};pendingFly=null;}};

$('ask').innerHTML='<span>Ask, add, or paste anything</span><i>+</i>';$('ask').onclick=()=>openCommand();
$('mapb').innerHTML=ic('map');$('sound').innerHTML=ic('sound');$('mapb').onclick=()=>{beep(440,.1);wipe(()=>show('map'));};
$('timeb').onclick=()=>{setPhase({before:'after',after:'done',done:'before'}[phase]);UI.toast(PHASE[phase][1]);beep(440,.2);};
$('sound').onclick=()=>{soundOn=!soundOn;$('sound').setAttribute('aria-label',soundOn?'Sound on':'Sound off');$('sound').classList.toggle('on',soundOn);chime();};
addEventListener('keydown',e=>{if(UI.stack.length||e.target.matches('input,textarea'))return;if(e.key==='/'||(e.key==='k'&&(e.metaKey||e.ctrlKey))){e.preventDefault();openCommand();}else if(e.key>='1'&&e.key<='8')travel(ORDER[+e.key-1]);});

/* ---------- camera and touch ---------- */
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(REDUCED?0:sin(T*.22)*.03),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  cam.eye=[t[0]+sin(yaw)*cos(p)*d,t[1]+sin(p)*d,t[2]+cos(yaw)*cos(p)*d];cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const P=persp(cam.fov.x,cv.width/cv.height,.3,240);P[9]=-cam.shift.x;cam.vp=mul(P,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return [(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}
let down=null;
stage.addEventListener('pointerdown',e=>{if(e.target.closest('button,#sheet,#screens'))return;down={x:e.clientX,y:e.clientY,yaw:cam.yaw.t,moved:false};});
addEventListener('pointermove',e=>{if(!down)return;const dx=e.clientX-down.x;if(hyp(dx,e.clientY-down.y)>8)down.moved=true;if(down.moved){const lim=scene==='map'?.5:.7;cam.yaw.t=clamp(down.yaw-dx*.004,-lim,lim);}});
addEventListener('pointerup',e=>{if(!down)return;const m=down.moved;down=null;if(!m){const r=stage.getBoundingClientRect();tap(e.clientX-r.left,e.clientY-r.top);}});
addEventListener('pointercancel',()=>down=null);
function tap(x,y){const near=(p,r)=>{const s=project(p);return s?hyp(s[0]-x,s[1]-y)/r:9;};
  if(scene==='map'){for(const id of ORDER){const[a,b]=SPOT[id];if(near([a,.9,b],38)<1)return travel(id);}return;}
  if(near([zuri.x,zuri.y+.55,zuri.z],34)<1){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.4;return openCommand();}
  const hits=PLACES[here].taps().map(([p,r,fn])=>[near(p,r),fn]).filter(h=>h[0]<1).sort((a,b)=>a[0]-b[0]);if(hits.length){beep(660,.12);return hits[0][1]();}
  const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th,dir=norm(add(add(cam.f,cam.r,nx),cam.u,ny)),t=PLACES[here];
  for(let s=2;s<60;s+=.08){const p=add(cam.eye,dir,s),g=t.ground.h(p[0],p[2]),water=t.pools&&g<-.1;
    if(p[1]<=(water?-.07:g)){if(water){ripple(p[0],p[2]);beep(520,.2);return;}if(p[2]<-2.2||abs(p[0])>3.5||p[2]>3.5)return;hopTo(p[0],p[2]);return;}}}
function hopTo(x,z){const y=cur().ground.h(x,z);zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,y,z],t:0,d:clamp(hyp(x-zuri.x,z-zuri.z)*.16,.34,.9)};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}

/* ---------- time passing and drawing ---------- */
function update(dt){T+=dt;watchSpeed(dt);const dark=env.night>.5;if(dark!==stage.classList.contains('dark'))stage.classList.toggle('dark',dark);blendEnv(dt);updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);
  const t=cur();if(t){t.S.grow.forEach(g=>g.step(dt));const h=zuri.hop;if(h){h.t+=dt;const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=lerp(h.from[1],h.to[1],k)+sin(k*PI)*.7;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;}}
    if(!REDUCED&&t.pools&&rnd()<dt*.8)ripple(rnd(-4,4),-.55+rnd(-.3,.3));}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;$('bubble').classList.remove('on');}if(toastT&&T>toastT){toastT=0;$('toast').classList.remove('on');}}
function world3(){const t=cur();if(!t){mapScene();return;}
  const g=ground(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(t),I());clouds();birds();{const s=seed;seed=83;t.draw(t.S);seed=s;}
  if(pass!=='glass')drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,.9));}
function render(){resize();updateCam(0);const t=cur();
  const sun=norm(env.dir),c=[cam.tx.x,0,cam.tz.x-(scene==='town'?1.5:0)],size=scene==='map'?8:9.5,lvp=mul(ortho(size,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);pass='shadow';world3();
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u,dusk=phase==='after',sunAt=(az,el)=>{const a=az*PI/180,e=el*PI/180;return [sin(a)*cos(e),sin(e),-cos(a)*cos(e)];};gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,sunAt(dusk?-9:14,dusk?3:12));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,sunAt(8,5));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=scene==='map'?[70,110]:[cam.dist.x+10,cam.dist.x+44],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  gl.uniform3fv(l.uLP,[0,2.2,.5]);gl.uniform3fv(l.uLC,[1.6*env.night,1.1*env.night,.5*env.night]);
  SIGNS=[];pass='main';world3();
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fogR);gl.uniform1i(q.uTex,1);
  const lightC=mix3([1.04,1,.94],[.56,.62,.9],env.night);
  for(const s of SIGNS){const tx=tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lightC,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}
  gl.activeTexture(gl.TEXTURE0);if(TEX.size>90){for(const[k,v]of TEX){gl.deleteTexture(v);TEX.delete(k);if(TEX.size<=60)break;}}
  if(scene==='map'||t?.pools){const w=WATER2.u,dir=sunAt(dusk?-9:14,dusk?5:14);gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.55));gl.uniform3fv(w.uSun,dir);gl.uniform3fv(w.uSunC,env.sunC);gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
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
function start(data){const id=location.hash.slice(1)||data?.here||'today';show(id);requestAnimationFrame(loop);}
window.claude?.hot?.snapshot?.(()=>({here:scene==='town'?here:null}));
window.claude?.hot?.ready?window.claude.hot.ready(start):start(window.claude?.hot?.data);
window.__town={manual:false,step(s){manual=true;this.manual=true;for(let t=0;t<s;t+=1/30)update(1/30);render();},show,travel,tap,project,get here(){return here;}};
