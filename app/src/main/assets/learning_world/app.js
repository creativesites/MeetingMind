'use strict';
/* Camera, travel, the island map, the card at the bottom and drawing. */
let here='quad',scene='map',ride=null,env;
const cam={tx:spring(0,18,8),ty:spring(1,18,8),tz:spring(0,18,8),dist:spring(15,14,7),pitch:spring(.32,14,7),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(0,30,10),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 dusk:{top:'#2b2a66',mid:'#a2497a',hor:'#ff9d52',sunC:'#ffb45e',lit:'#d8743f',sky:'#6a548a',gnd:'#3a2830',rim:'#ff9a62',night:.35,dir:[-.55,.34,.6],w:'#2c2f5c'},
 night:{top:'#04041a',mid:'#151550',hor:'#3f3474',sunC:'#000000',lit:'#4a5c99',sky:'#3b4a82',gnd:'#1c1c34',rim:'#7f8dff',night:1,dir:[.35,.7,.55],w:'#0e1440'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
let timeName='day';env=JSON.parse(JSON.stringify(TIMES.day));
let calm=REDUCED,dirty=true,paused=false;
const cur=()=>scene==='town'?PLACES[here]:null;
function blendEnv(dt){const S=cur()?.S,g=TIMES[S&&S.sky?'night':timeName],k=1-Math.exp(-dt*2.4);for(const f in g){if(Array.isArray(g[f]))env[f]=mix3(env[f],g[f],k);else env[f]=lerp(env[f],g[f],k);}}
for(const id in PLACES)PLACES[id].S={sky:false,con:null,planks:0,drop:0,topic:'',topicAt:0,pick:null,said:{}};

/* ---------- ground, grass and baked scenery, built once per place ---------- */
function ground(t){if(t.mesh)return t.mesh;const n=150,W=56,D0=60,P=[],N=[],C=[],X=[],h=t.ground.h;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W,z=j/n*D0-44,e=.2;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=t.grass.map(hex);seed=11;let k=0,tries=0;const lv=t.water?t.water.level:-99;
  while(k<2000&&tries++<12000){const x=rnd(-8,8),z=rnd(-8,7),y=h(x,z),col=t.ground.c(x,z);if(y<lv+.02||col[1]<col[0]*.96||t.avoid?.(x,z))continue;k++;const tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.08,.25),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.024,y,bz,bx+.024,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function scenery(t){if(t.scene)return t.scene;const s=seed;seed=29;t.scene=bake(()=>{hills(t.hills);meadow(t,160,t.avoid);t.build();});seed=s;return t.scene;}
function outfit(base,t){if(!t.hat)return;const sq=clamp(zuri.sq.x,.6,1.45),w=1/Math.sqrt(sq),m=M(M(M(base,0,0,0,0,0,0,w,sq,w),0,.56,0),-.06,.45,-.02,0,0,.14);D(CYL,M(m,0,0,0,0,0,0,.45,.05,.45),t.hat,{rim:.4});BALL(m,0,.05,0,.3,.19,.3,t.hat,{rim:.4});}

/* ---------- the island ---------- */
const SPOT={quad:[0,1.1],library:[-2.45,-.5],hall:[2.5,-.55],bridge:[2.3,2.5],circle:[-2.45,2.4],observatory:[-1.35,-3.1],summit:[1.7,-3]};
const ISLE=lathe([[.02,-1],[.34,-.8],[.55,-.5],[.86,-.3],[.97,-.1],[1,0]],44);
let WORLD=null;
function worldScene(){if(WORLD)return WORLD;const s=seed;seed=51;
  WORLD=bake(()=>{D(DISC,M(null,0,.45,0,0,0,0,4.4,1,5.4),'#8dbf55',{rim:.05});D(ISLE,M(null,0,.45,0,0,0,0,4.4,2.6,5.4),'#c08a5c',{rim:.35});D(DISC,M(null,0,.3,0,0,0,0,4.68,1,5.7),'#efdca4',{rim:0});
    for(let i=0;i<34;i++){const a=i/34*TAU,k=rnd(.9,1.06),x=cos(a)*4.3*k,z=sin(a)*5.25*k,r=rnd(.3,.62);D(DISC,M(null,x,.447,z,0,0,0,r),'#8dbf55',{rim:.05});D(DISC,M(null,x,.301+i*.0001,z,0,0,0,r+.24),'#efdca4',{rim:0});D(ISLE,M(null,x,.447,z,0,i,0,r,rnd(.7,1.5),r),'#b57f54',{rim:.35});if(i%3===0)rock(x*1.13,z*1.12,rnd(.1,.22),-1.3,'#a89c8e');}
    for(let i=0;i<46;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd());D(DISC,M(null,cos(a)*r*3.6,.452+i*.0001,sin(a)*r*4.6,0,0,0,rnd(.3,.8),1,rnd(.25,.6)),pick(['#9cc95e','#80b34c','#a9cf66']),{rim:0,noCast:true});}
    for(const id of ORDER.slice(1)){const a=SPOT.quad,b=SPOT[id],n=Math.floor(hyp(b[0]-a[0],b[1]-a[1])/.2);for(let k=1;k<n;k++)D(PEBBLE,M(null,lerp(a[0],b[0],k/n)+sin(k)*.04,.47,lerp(a[1],b[1],k/n)+cos(k*2)*.04,0,k,0,.075,.02,.065),'#f1dfb4',{noCast:true,em:.2});}
    for(let i=0;i<240;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd()),x=cos(a)*r*4.1,z=sin(a)*r*5;if(ORDER.some(id=>hyp(x-SPOT[id][0],z-SPOT[id][1])<.85))continue;
      if(i%4===0)D(PEBBLE,M(null,x,.47,z,0,i,0,.07),pick(['#ffd23c','#ff8fb3','#ffffff']),{em:.3});else{rod(null,[x,.45,z],[x,.6,z],.025,'#70492c');canopy(x,.72,z,rnd(.12,.22),pick([['#4a9446','#5ca94c'],['#3d823f','#4a9446'],['#6db556','#86c45c']]),12,.95,.05);}}
    const at=(id,fn)=>{const[x,z]=SPOT[id];fn(x,z);};
    at('quad',(x,z)=>{D(DISC,M(null,x,.48,z,0,0,0,.72),'#dccfb4');D(BOX,M(null,x,.9,z-.3,0,0,0,.18,.45,.16),'#d9a47c');D(BEAK,M(null,x,1.3,z-.3,0,PI/4,0,.28,.4,.26),'#3f6f8f');D(DISC,M(null,x,1.12,z-.13,PI/2,0,0,.11),'#fffaf0',{em:.4});});
    at('library',(x,z)=>{D(BOX,M(null,x,.75,z,0,0,0,.55,.3,.35),'#efe8d8');D(BEAK,M(null,x,1.02,z,0,PI/4,0,.82,.4,.6),'#b5562f');for(let i=-2;i<=2;i++)rod(null,[x+i*.22,.45,z+.42],[x+i*.22,1,z+.42],.035,'#efe8d8');});
    at('hall',(x,z)=>{for(let r=0;r<2;r++)for(let i=0;i<7;i++){const a=i/6*PI,d=.45+r*.22;D(PEBBLE,M(null,x+cos(a)*d,.52+r*.07,z+sin(a)*d*.8,0,-a,0,.11,.07+r*.05,.1),'#d8cfbd');}D(BOX,M(null,x,.85,z-.25,0,0,0,.38,.25,.03),'#21463c',{em:.2});});
    at('bridge',(x,z)=>{D(DISC,M(null,x,.48,z,0,.6,0,.34,1,.85),'#5fc0e0',{em:.35});for(let i=0;i<5;i++)D(BOX,M(null,x-.36+i*.18,.55+sin(i/4*PI)*.14,z,0,0,0,.075,.025,.22),'#b37c4b');});
    at('circle',(x,z)=>{for(let i=0;i<6;i++){const a=i/6*TAU;D(PEBBLE,M(null,x+cos(a)*.5,.54,z+sin(a)*.4,0,a,0,.14,.09,.11),'#8b6a4e');}D(BEAK,M(null,x,.47,z,0,0,0,.14,.42,.14),'#ff9a3c',{em:1});});
    at('observatory',(x,z)=>{D(CYL,M(null,x,.45,z,0,0,0,.45,.4,.45),'#d8cfbd');D(SPH,M(null,x,.85,z,0,0,0,.44,.38,.44),'#7f95b8',{gloss:.8});D(CYL,M(null,x+.15,1.05,z+.1,.8,.5,0,.07,.45,.07),'#c99a4f',{gloss:1});});
    at('summit',(x,z)=>{D(BEAK,M(null,x,.45,z,0,0,0,.85,1.35,.75),'#9b8d7a');D(BEAK,M(null,x,1.35,z,0,0,0,.29,.45,.26),'#ffffff',{em:.3});D(BOX,M(null,x+.1,1.93,z,0,0,0,.1,.07,.008),'#ff6f61',{em:.4});rod(null,[x,1.75,z],[x,2.03,z],.012,'#6b5848');});});
  seed=s;return WORLD;}
function mapScene(){stampMesh(worldScene(),I());clouds();
  for(const[x,y,z,sc]of[[-5.6,.6,-4,.7],[5.8,.2,1.5,.8],[-5.2,-.3,5.4,.6],[4.6,1,-6,.55]])for(const g of cloudProto())D(g.mesh,M(null,x+sin(T*.2+z)*.25,y,z,0,0,0,sc),[1,1,1],g.o);
  butterfly(0,1.4,1,1,'#ffb13c');const[x,z]=SPOT[here],y=1.9+abs(sin(T*3))*.14;D(BEAK,M(null,x,y+.4,z,PI,0,0,.17,.32,.17),'#e0452f',{em:.4});BALL(null,x,y+.53,z,.2,.2,.2,'#e0452f',{em:.4,gloss:.6});}

/* ---------- words ---------- */
let bubbleT=0,bubbleAt=[0,2,0],toastT=0;
function say(s,p,sec=3){const b=$('bubble');b.textContent=s;bubbleAt=p;b.classList.remove('on');void b.offsetWidth;b.classList.add('on');bubbleT=T+sec;}
function toast(s){const e=$('toast');e.textContent=s;e.classList.add('on');clearTimeout(toastT);toastT=setTimeout(()=>e.classList.remove('on'),2600);}
const zTop=()=>[zuri.x,zuri.y+1.45,zuri.z];
function burst(p,c='#ffe69a'){puff(p,36,{spread:1.7,up:2.4,g:-1.5,life:1.1,c,s:.2,k:2});chime();zuri.sq.v+=6;}
const rip=new Float32Array(16).fill(-99);let ripI=0;function ripple(x,z){rip.set([x,z,T,0],ripI*4);ripI=(ripI+1)%4;}

/* ---------- travel ---------- */
const wipe=fn=>{if(calm||window.__world?.manual)return fn();$('wipe').style.opacity=1;setTimeout(()=>{fn();$('wipe').style.opacity=0;},300);};
function snapCam(o){for(const k in o){cam[k].x=cam[k].t=o[k];cam[k].v=0;}}
function show(id){parts.length=0;$('bubble').classList.remove('on');bubbleT=0;
  if(!PLACES[id]){scene='map';timeName='day';env=JSON.parse(JSON.stringify(TIMES.day));snapCam({tx:0,ty:0,tz:.2,dist:19.6,pitch:1.02,yaw:0,fov:.96,shift:-.03});if(!calm){cam.dist.x=28;cam.pitch.x=.65;}paint();return;}
  scene='town';here=id;const t=PLACES[id],S=t.S;S.sky=false;S.con=null;S.pick=null;
  timeName=t.time;env=JSON.parse(JSON.stringify(TIMES[timeName]));snapCam({tx:0,ty:.85,tz:-.2,dist:13.2,pitch:.42,yaw:0,fov:.96,shift:.22});scenery(t);ground(t);
  if(!calm){cam.dist.x=21;cam.pitch.x=.55;cam.yaw.x=-.45;}
  [zuri.x,zuri.z]=t.start;zuri.y=t.ground.h(zuri.x,zuri.z);zuri.hop=null;zuri.mood='happy';zuri.prop=t.prop||null;zuri.wave=2;zuri.face=0;
  setTimeout(()=>{if(here===id&&scene==='town'){zuri.mood='open';say(t.hello,zTop(),3.2);}},700);bridge('place',id);paint();}
function travel(id){if(scene==='town'&&id===here)return;wipe(()=>show(id));}
function hopTo(x,z,then){const t=cur(),y=t.ground.h(x,z);zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,y,z],t:-.08,d:clamp(hyp(x-zuri.x,z-zuri.z)*.16,.34,.9),then};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}

/* ---------- the card ---------- */
let mini=false,wasAway=null;
const btn=(a,l,go,x='',i)=>`<button class="btn${go?' go':''}" data-a="${a}" data-x="${esc(x)}">${i?ic(i):''}<span>${esc(l)}</span></button>`;
const chip=s=>`<span class="st ${s}">${WORDS[s]}</span>`;
function panel(){const S=PLACES[here].S;
  if(DATA.loading)return`<h2>Opening your island</h2><p>Reading your lectures.</p>`;
  const empty=!DATA.lectures.length;
  if(here==='quad'){const p=plan(),next=p.find(s=>!s.done),left=p.filter(s=>!s.done).reduce((a,s)=>a+s.min,0);
    if(empty)return`<h2>Start with one lecture</h2><p>Record a class, or bring in audio, video or a PDF. It becomes a lesson you can read and practise.</p><div class="row">${btn('record','Record a lecture',1,'','mic')}${btn('add','Import')}</div>`;
    return`<h2>${next?`${left} minutes, planned`:p.length?'Done for today':'Nothing due today'}</h2><div class="budget" role="group" aria-label="Time you have"><span>I have</span>${[10,25,45].map(m=>`<button data-a="budget" data-x="${m}" aria-pressed="${DATA.budget===m}">${m} min</button>`).join('')}</div>
    <ol class="plan">${p.map((s,i)=>`<li class="${s.done?'done':''}${s===next?' next':''}"><button data-a="step" data-x="${s.key}"><i>${s.done?'✓':i+1}</i><span><b>${esc(s.title)}</b><small>${s.done?'Done':esc(s.sub)+' · '+s.min+' min'}</small></span></button></li>`).join('')}</ol>
    <div class="row">${next?btn('step',next.key==='round'?'Start practising':next.key==='read'?'Continue reading':'Start explaining',1,next.key):btn('round','Practise anyway',1)}</div>`;}
  if(here==='library'){const c=S.pick!=null&&courseById(S.pick);
    if(c){const ls=inCourse(c.id);
      return`<div class="head"><h2>${esc(c.name)}</h2><button class="x" data-a="shelf" data-x="~" aria-label="Back to all shelves">✕</button></div><p>${ls.length} book${ls.length===1?'':'s'}${total(ls)?' · '+total(ls)+' of lectures':''}${c.examDays!=null?` · exam in ${c.examDays} days`:''}</p>
      ${ls.map(l=>`<button class="line" data-a="lesson" data-x="${esc(l.id)}"><span><b>${esc(l.title)}</b><small>${esc(l.meta)}</small>${l.lesson?`<span class="pbar"><u style="width:${l.progress*100}%"></u></span>`:''}</span><em>${!l.lesson?'Open':!l.ready?'Making…':l.progress>=1?'Reread':l.progress>0?'Continue':'Read'}</em></button>`).join('')||'<p>No lecture here yet.</p>'}
      <div class="row">${c.id&&ls.length?btn('course','Practise this course',1,c.id):btn('add','Add a lecture',1)}${c.id?btn('courseOpen','Course page',0,c.id):''}</div>`;}
    if(empty&&!COURSES.length)return`<h2>Your shelves are empty</h2><p>Each lecture you add becomes a book here.</p><div class="row">${btn('add','Add a lecture',1)}</div>`;
    const l=current();
    return`<h2>Your shelves</h2>${l?`<button class="line" data-a="lesson" data-x="${esc(l.id)}"><span><b>Continue: ${esc(l.title)}</b><small>${esc(l.where||l.meta)}</small><span class="pbar"><u style="width:${l.progress*100}%"></u></span></span><em>Read</em></button>`:''}
    ${COURSES.map(c=>{const ls=inCourse(c.id);return`<button class="line" data-a="shelf" data-x="${esc(c.id)}"><span class="dot" style="background:${c.c}"></span><span><b>${esc(c.name)}</b><small>${ls.length} book${ls.length===1?'':'s'}${total(ls)?' · '+total(ls):''}</small></span><em>Open</em></button>`;}).join('')}<div class="row">${btn('search','Find anything',1,'','ask')}${btn('add','Add a lecture')}</div>`;}
  if(here==='hall'){const m=DATA.making;
    return`${m?`<h2>Making your lesson</h2><p>${esc(m.title)} is being written up. You can leave; it waits on the shelf.</p><div class="row">${btn('lesson','See how it is going',0,m.id)}</div>`:'<h2>In class now?</h2><p>Record the lecture. You get a readable lesson, the moments your lecturer stressed, and questions from their words.</p>'}<div class="row">${btn('record','Record the lecture',1,'','mic')}${btn('add','Import')}</div><p class="fine">Ask your lecturer before recording.</p>`;}
  if(here==='bridge'){const d=DATA.due;
    if(!DATA.ideas.length)return`<h2>Nothing to practise yet</h2><p>Questions come from your lectures. Add one first.</p><div class="row">${btn('add','Add a lecture',1)}</div>`;
    return`<h2>${d?`${d} to practise`:'All caught up'}</h2><p>Each right answer lays a plank.${DATA.practised?` ${DATA.practised} answered today.`:''}</p><div class="row">${btn('round',d?'Start a round':'Practise anyway',1)}</div>`;}
  if(here==='circle'){const list=DATA.teach||[],i=list[S.topicAt%Math.max(1,list.length)];
    if(!i){S.topic='';return`<h2>Teach me, soon</h2><p>Once a lecture has ideas, you can explain one aloud and see what you covered.</p><div class="row">${btn('add','Add a lecture',1)}</div>`;}
    S.topic=short(i.name,26);return`<h2>Explain ${esc(i.name)} to me</h2><p>Say it as if I missed the lecture. I’ll tell you what you covered and what was missing.</p><div class="row">${btn('teach','Start explaining',1,i.id,'mic')}${list.length>1?btn('topics','Another idea'):''}</div>`;}
  if(here==='observatory'){const all=DATA.ideas,n=s=>all.filter(i=>i.state===s).length;
    if(!all.length)return`<h2>No stars yet</h2><p>Every idea in your lectures becomes a star here.</p>`;
    if(S.sky)return`<div class="head"><h2>${S.con!=null&&courseById(S.con)?esc(courseById(S.con).name):'Your sky'}</h2>${btn('down','Back down')}</div><div class="row">${COURSES.slice(0,6).map(c=>`<button class="btn${S.con===c.id?' on':''}" data-a="con" data-x="${esc(c.id)}">${esc(c.code)}</button>`).join('')}</div>
      ${S.con!=null?all.filter(i=>i.course===S.con).slice(0,40).map(i=>`<button class="line" data-a="idea" data-x="${esc(i.id)}"><span><b>${esc(i.name)}</b></span>${chip(i.state)}</button>`).join(''):'<p>Tap a star, or pick a course.</p>'}`;
    return`<h2>${n('solid')} of ${all.length} ideas are solid</h2><div class="legend">${Object.keys(WORDS).map(k=>`<span>${chip(k)} ${n(k)}</span>`).join('')}</div><div class="row">${btn('up','Look up',1)}${btn('round','Practise')}</div>`;}
  if(here==='summit'){const x=DATA.exam;
    if(!x)return`<h2>No exam set</h2><p>Add an exam date to a course and the climb starts here.</p><div class="row">${btn('exam','Set an exam date',1,COURSES[0]?COURSES[0].id:'')}</div>`;
    return`<h2>${esc(x.code)} ${x.days<1?'exam today':x.days===1?'in 1 day':`in ${x.days} days`}</h2><p>${x.open} idea${x.open===1?' is':'s are'} not solid yet. You can practise any time.</p><div class="row">${btn('course','Practise '+x.code,1,x.course)}${btn('exam','Day-by-day plan',0,x.course)}</div>`;}
  return'';}
function paint(){const p=$('panel'),a=document.activeElement,had=a&&p.contains(a)?a.dataset.a+'|'+a.dataset.x:null;
  $('mapb').style.display=scene==='map'?'none':'';
  DOCK.forEach((b,i)=>{const on=scene==='town'&&ORDER[i]===here,n=ORDER[i]==='bridge'?DATA.due:0;b.querySelector('u').textContent=n||'';if(on){b.setAttribute('aria-current','page');$('dock').scrollTo({left:b.offsetLeft-$('dock').clientWidth/2+b.offsetWidth/2,behavior:calm?'auto':'smooth'});}else b.removeAttribute('aria-current');});
  if(scene==='map'){$('badge').innerHTML=ic('map');$('head').textContent='Your study world';$('when').textContent='Tap a place to go there';const s=plan().find(s=>!s.done);p.innerHTML=`<div id="body"><div class="row">${DATA.lectures.length?btn('next',s?'Next: '+s.title:'Practise anyway',1):btn('record','Record your first lecture',1,'','mic')}</div></div>`;p.classList.remove('min');}
  else{const t=PLACES[here];$('badge').innerHTML=ic(here);$('head').textContent=t.name;$('when').textContent=t.line;
    p.innerHTML=`<button id="grab" data-a="mini" data-x="" aria-label="${mini?'Show the card':'Hide the card and look around'}" aria-expanded="${!mini}"><i></i></button><div id="body">${panel()}</div>`;p.classList.toggle('min',mini);}
  const away=scene==='town'||PLACES.library.S.pick!=null;if(away!==wasAway){wasAway=away;bridge('away',away?1:0);}
  p.querySelectorAll('[data-a]').forEach(b=>{b.onclick=()=>act(b.dataset.a,b.dataset.x);if(had===b.dataset.a+'|'+b.dataset.x)b.focus({preventScroll:true});});frame();}
function frame(){if(scene!=='town')return;const h=$('sheet').offsetHeight/(stage.clientHeight||844);cam.shift.t=cur().S.sky?.06:clamp(h*.8,0,.4);}
const DOCK=ORDER.map(id=>{const b=document.createElement('button');b.innerHTML=ic(id)+'<span>'+PLACES[id].name.replace('Exam summit','Exam').replace('Lecture hall','Record')+'</span><u></u>';b.onclick=()=>{mini=false;travel(id);};$('dock').appendChild(b);return b;});

/* ---------- what the card's buttons do ---------- */
const ACT={
  mini(){mini=!mini;},
  next(){const s=plan().find(s=>!s.done);if(s)bridge('step',s.key);else bridge('round');},
  step(k){bridge('step',k);},round(){bridge('round');},course(id){bridge('course',id);},courseOpen(id){bridge('courseOpen',id);},
  shelf(id){const S=PLACES.library.S;S.pick=id==='~'?null:id;PICK=S.pick;const i=shelves().findIndex(c=>c.id===S.pick);cam.tx.t=S.pick!=null&&i>=0?shelfAt(i)[0]*.8:0;cam.dist.t=S.pick!=null?9.2:13.2;cam.pitch.t=S.pick!=null?.26:.42;},
  budget(m){DATA.budget=+m;bridge('budget',m);},
  lesson(id){bridge('lesson',id);},ask(){bridge('ask');},search(){bridge('search');},add(){bridge('add');},record(){bridge('record');},
  teach(id){bridge('teach',id);},topics(){PLACES.circle.S.topicAt++;},
  up(){const S=PLACES.observatory.S;S.sky=true;S.upT=T;S.con=null;cam.pitch.t=-.68;cam.fov.t=1.24;cam.ty.t=1.15;cam.yaw.t=0;$('bubble').classList.remove('on');chime();},
  down(){const S=PLACES.observatory.S;S.sky=false;S.con=null;cam.pitch.t=.42;cam.fov.t=.96;cam.ty.t=.85;cam.yaw.t=0;},
  con(id){const S=PLACES.observatory.S;S.con=S.con===id?null:id;S.conT=T;const c=conOf(id);cam.yaw.t=S.con!=null?-c.az*PI/180:0;cam.pitch.t=S.con!=null?-(c.el-12)*PI/180:-.68;cam.fov.t=S.con!=null?1:1.24;},
  idea(id){bridge('idea',id);},exam(id){bridge('exam',id);}};
function act(a,x){ACT[a]?.(x);if(scene!=='ride')paint();}

/* ---------- the sky: a constellation per course ---------- */
/* up to six constellations; a course keeps its place in the sky by its place on the shelf */
const CONS=[[-13,56],[12,47],[2,30],[-20,38],[17,62],[-2,68]].map(([az,el])=>({az,el,at:[[-7,-2],[0,5],[6,-4],[-1,-12],[-9,7],[8,7],[3,12],[-12,-9],[11,-11],[0,-19]].map(([a,e])=>[az+a,el+e*.6])}));
const conOf=id=>CONS[max(0,COURSES.findIndex(c=>c.id===id))%CONS.length];
const dirOf=(az,el)=>{const a=az*PI/180,e=el*PI/180;return[sin(a)*cos(e),sin(e),-cos(a)*cos(e)];};
const stars=()=>{const n={};return DATA.ideas.filter(i=>{n[i.course]=(n[i.course]??0)+1;return n[i.course]<=10;}).map(i=>{const c=conOf(i.course),k=n['k'+i.course]=(n['k'+i.course]??-1)+1;return{...i,c:i.course,p:add(cam.eye,dirOf(...c.at[k%c.at.length]),60)};});};

/* ---------- camera ---------- */
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(calm?0:sin(T*.22)*.025),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  const k=clamp((.15-p)/.8,0,1),orbit=[t[0]+sin(yaw)*cos(.33)*d,t[1]+sin(.33)*d,t[2]+cos(yaw)*cos(.33)*d],hi=max(p,.03);
  cam.eye=mix3([t[0]+sin(yaw)*cos(hi)*d,t[1]+sin(hi)*d,t[2]+cos(yaw)*cos(hi)*d],orbit,k);
  cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const P=persp(cam.fov.x,cv.width/cv.height,.3,240);P[9]=-cam.shift.x;cam.vp=mul(P,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return[(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}
const TAGS=ORDER.map(id=>{const e=document.createElement('button');e.className='tag';e.onclick=()=>travel(id);$('tags').appendChild(e);return e;});
const badge=id=>id==='bridge'?DATA.due:id==='quad'?plan().filter(s=>!s.done).length:0;
function paintTags(){TAGS.forEach((e,i)=>{const id=ORDER[i],n=badge(id);e.innerHTML=ic(id)+PLACES[id].name+(n?`<u>${n}</u>`:'');});}

/* ---------- touch ---------- */
let down=null;
stage.addEventListener('pointerdown',e=>{if(e.target.closest('button,#sheet'))return;down={x:e.clientX,y:e.clientY,yaw:cam.yaw.t,pitch:cam.pitch.t,moved:false};});
addEventListener('pointermove',e=>{if(!down)return;const dx=e.clientX-down.x,dy=e.clientY-down.y;if(hyp(dx,dy)>8)down.moved=true;if(!down.moved)return;
  const lim=scene==='map'?.5:.75;cam.yaw.t=clamp(down.yaw-dx*.004,-lim,lim);if(cur()?.S.sky)cam.pitch.t=clamp(down.pitch-dy*.003,-1.15,-.35);});
addEventListener('pointerup',e=>{if(!down)return;const m=down.moved;down=null;if(!m){const r=stage.getBoundingClientRect();tap(e.clientX-r.left,e.clientY-r.top);}});
addEventListener('pointercancel',()=>down=null);
function tap(x,y){
  const near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;};
  if(scene==='map'){for(const id of ORDER){const[a,b]=SPOT[id];if(near([a,.8,b],36))return travel(id);}return;}
  const t=PLACES[here],S=t.S;
  if(S.sky){const s=stars().find(s=>near(s.p,26));if(s)bridge('idea',s.id);return;}
  if(near([zuri.x,zuri.y+.55,zuri.z],38)){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.6;puff(zTop(),12,{spread:.9,up:1.6,g:-1,life:.9,c:'#ff9ecb',s:.18,k:2});say(['That tickles!','You’ve got this.','Where next?'][Math.floor(rnd(0,3))],zTop(),2);beep(700,.2);return;}
  if(here==='library'){for(const b of BOOKS)if(near(b.p,S.pick!=null?34:16))return act('lesson',b.id);const sh=shelves();for(let i=0;i<sh.length;i++){const[x,z]=shelfAt(i);if(near([x,1.1,z],50))return act('shelf',sh[i].id);}if(near([0,.7,.3],36)&&current())return act('lesson',current().id);}
  if(here==='quad'){const p=plan().slice(0,3);for(let i=0;i<p.length;i++)if(near([(i-1)*1.35,.8,-1.55],36))return act('step',p[i].key);}
  if(here==='hall'&&near([.62,1.1,-1.18],40))return act('record');
  if(here==='circle'&&near([0,1.35,-2.05],60))return act('topics');
  if(here==='observatory'&&near([1,1.9,-1],60)&&DATA.ideas.length)return act('up');
  if(here==='bridge'&&near([0,.1,1.6],60)&&DATA.ideas.length)return act('round');
  if(here==='summit'&&near([0,3.8,-2.2],50)){say(t.hits[0][1][0],[0,4.2,-2.2]);return;}
  for(const[p,lines]of t.hits)if(near(p,42)){const n=S.said[p]=((S.said[p]??-1)+1)%lines.length;say(lines[n],[p[0],p[1]+.7,p[2]]);beep(440,.2,.06,0,'triangle');puff(p,10,{spread:.8,up:1.2,g:-1,life:.8,c:'#fff3b0',s:.16,k:2});return;}
  // otherwise Zuri hops to where the ground was tapped
  const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th,dir=norm(add(add(cam.f,cam.r,nx),cam.u,ny)),lv=t.water?t.water.level:-99;
  for(let s=2;s<60;s+=.08){const p=add(cam.eye,dir,s),g=t.ground.h(p[0],p[2]);
    if(p[1]<=max(g,lv)){if(g<lv){ripple(p[0],p[2]);beep(520,.2);return;}if(here==='bridge'||p[2]<-1.2||abs(p[0])>3.6||p[2]>4.5)return;hopTo(p[0],p[2]);return;}}}

/* ---------- time passing ---------- */
function update(dt){T+=dt;watchSpeed(dt);const dark=env.night>.5;if(dark!==stage.classList.contains('dark'))stage.classList.toggle('dark',dark);blendEnv(dt);updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);
  const t=cur();
  if(t){const h=zuri.hop;
    if(h){h.t+=dt;if(h.t>0){const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=lerp(h.from[1],h.to[1],k)+sin(k*PI)*.7;
      if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;zuri.sprout.v+=4.5;beep(340,.06,.03);h.then?.();}}}
    if(!calm){if(t.water&&rnd()<dt*.9)ripple(rnd(-1,1),rnd(-6,4));if((here==='circle'||here==='quad')&&rnd()<dt*5)parts.push({p:here==='circle'?[0,.5,.35]:[rnd(-3,3),2.6,rnd(-2,2)],v:[rnd(-.2,.2),here==='circle'?rnd(.7,1.3):-.35,rnd(-.2,.2)],g:0,life:here==='circle'?1.3:5,age:0,c:hex(here==='circle'?'#ffb45e':'#fff6cf'),s:.07,k:1});}}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;$('bubble').classList.remove('on');}}

/* ---------- drawing ---------- */
function world3(){const t=cur();if(!t){mapScene();return;}
  const g=ground(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(t),I());clouds();birds();steady(83,()=>t.draw(t.S));
  const zm=M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,.95);if(pass!=='glass'){drawZuri(zm);outfit(zm,t);}}
function render(){
  resize();updateCam(0);const t=cur(),S=t?.S;
  const sun=norm(env.dir),c=[cam.tx.x,0,cam.tz.x-(t?1.5:0)],size=t?9.5:8,lvp=mul(ortho(size,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);pass='shadow';world3();
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u,dusk=timeName==='dusk';gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,dirOf(dusk?-9:14,dusk?3:12));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,S?.sky?dirOf(25,70):dirOf(8,5));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=t?[cam.dist.x+10,cam.dist.x+44]:[70,110],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  const flick=1+.1*sin(T*9)+.06*sin(T*23),flame=t&&here==='circle'?[0,.8,.35]:null;
  gl.uniform3fv(l.uLP,flame||[0,-50,0]);gl.uniform3fv(l.uLC,[3*flick*(.25+env.night),1.7*flick*(.25+env.night),.6*(.25+env.night)]);
  SIGNS=[];pass='main';world3();
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fogR);gl.uniform1i(q.uTex,1);
  const lightC=mix3([1.04,1,.94],[.56,.62,.9],env.night);
  for(const s of SIGNS){const tx=tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lightC,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}
  gl.activeTexture(gl.TEXTURE0);if(TEX.size>60){for(const[k,v]of TEX){gl.deleteTexture(v);TEX.delete(k);if(TEX.size<=40)break;}}
  if(!t||t.water){const w=WATER2.u;gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.55));gl.uniform3fv(w.uSun,dirOf(14,14));gl.uniform3fv(w.uSunC,env.sunC);gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
    const[x,y,z,sx,sz]=t?[t.water.at[0],t.water.level,t.water.at[1],t.water.at[2],t.water.at[3]]:[0,-1.3,0,46,46];gl.uniformMatrix4fv(w.uM,false,M(null,x,y,z,0,0,0,sx,1,sz));gl.drawElements(gl.TRIANGLES,DISC.n,gl.UNSIGNED_SHORT,0);}
  gl.useProgram(LIT.p);pass='glass';gl.depthMask(false);world3();gl.depthMask(true);
  if(flame)dot_(flame,hex('#ff9a3c'),.4+.3*env.night,3*flick,0);
  if(env.night>.05&&t)for(let i=0;i<40;i++){const x=sin(i*12.9+T*.2)*5,z=cos(i*7.7+T*.17)*4.5-.5,y=.4+((i*.37)%2.4)+sin(T+i)*.2;dot_([x,y,z],hex('#ffd45e'),env.night*(.25+.25*sin(T*2+i)),.26,0);}
  for(const p of parts)dot_(p.p,p.c,min(1,(1-p.age/p.life)*1.6)*(p.s>.35?.22:1),p.s,p.k);
  flush(env.night>.4);
  finish(.54+cam.shift.x*.5,S?.sky?0:t?.8:.5);
  L.clearRect(0,0,stage.clientWidth,stage.clientHeight);
  if(S?.sky&&T-S.upT>.5){const fade=clamp((T-S.upT-.5)/.8,0,1),all=stars();
    for(const c of COURSES){const mine=all.filter(s=>s.c===c.id),pts=mine.map(s=>project(s.p)),on=!S.con||S.con===c.id,a=fade*(on?1:.2);
      L.strokeStyle='#b9c4ff';L.lineWidth=1.2;L.globalAlpha=a*.55;L.beginPath();pts.forEach((p,i)=>p&&(i?L.lineTo(...p):L.moveTo(...p)));L.stroke();
      mine.forEach((s,i)=>{dot_(s.p,hex(STAR[s.state]),a*(s.state==='new'?.7:1),s.state==='solid'?4:s.state==='new'?2.2:3.2+sin(T*3+i)*.35,2);if(S.con===c.id&&pts[i]){L.globalAlpha=a;L.fillStyle='#eeeaff';L.font='600 11px Inter,sans-serif';L.textAlign='center';L.fillText(short(s.name,26),clamp(pts[i][0],60,stage.clientWidth-60),pts[i][1]+22);}});
      const v=pts.filter(Boolean);if(!S.con&&v.length){L.globalAlpha=a;L.fillStyle='#fff';L.font='600 15px Outfit,sans-serif';L.textAlign='center';L.fillText(short(c.name,22),v.reduce((s,p)=>s+p[0],0)/v.length,max(...v.map(p=>p[1]))+24);}}
    L.globalAlpha=1;flush(true);}
  const W=stage.clientWidth,H=stage.clientHeight;
  TAGS.forEach((e,i)=>{const id=ORDER[i];if(scene!=='map'){e.style.display='none';return;}const[x,z]=SPOT[id],s=project([x,.45,z+.75]);if(!s)return;e.style.display='';e.classList.toggle('here',id===here);
    const half=e.offsetWidth/2+4;e.style.left=clamp(s[0],half,W-half)+'px';e.style.top=s[1]+'px';});
  const b=$('bubble'),bp=project(bubbleAt);if(bp){const half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,W-half)+'px';b.style.top=clamp(bp[1],150,H*.55)+'px';}}
let last=null,manual=false;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!manual&&!paused){update(dt);render();}requestAnimationFrame(loop);}

/* ---------- the app ---------- */
function bridge(action,arg=''){try{window.MMWorld?.act(String(action),String(arg??''));}catch(e){}}
const fail=why=>{paused=true;bridge('failed',why);};
window.world={
  setData(json){const d=typeof json==='string'?JSON.parse(json):json,first=DATA.loading;DATA=d;COURSES=d.courses;calm=REDUCED||d.calm;
    stage.classList.toggle('appdark',!!d.dark);
    PLACES.bridge.S.planks=min(8,d.practised);
    const x=d.exam;PLACES.summit.hello=x?`${x.days<1?'Exam day':x.days===1?'One day to go':x.days+' days to go'}. One camp at a time.`:'One camp at a time.';
    paintTags();if(first&&!d.loading&&scene==='town')PLACES[here].S.said={};paint();},
  setPaused(v){paused=!!v;if(!paused)last=null;},
  go(id){if(PLACES[id])show(id);else show('map');},
  /* the system back button: true when the world used it */
  back(){const S=cur()?.S;if(S?.sky){act('down');return true;}if(S&&here==='library'&&S.pick!=null){act('shelf','~');return true;}if(scene==='town'){show('map');paint();return true;}return false;}};
for(const[id,n,a]of[['findb','find','search'],['askb','ask','ask'],['listb','list','list']]){const e=$(id);e.innerHTML=ic(n);e.onclick=()=>bridge(a);}
$('mapb').innerHTML=ic('map');$('mapb').onclick=()=>travel('map');
cv.addEventListener('webglcontextlost',()=>fail('context'));
addEventListener('error',e=>fail(e.message||'script'));
addEventListener('resize',frame);
try{show('map');requestAnimationFrame(loop);bridge('ready');}catch(e){fail(e.message);}
window.__world={step(n){manual=true;this.manual=true;for(let t=0;t<n;t+=1/30)update(1/30);render();},show,travel,act,tap,project,get scene(){return scene;},get here(){return here;}};
