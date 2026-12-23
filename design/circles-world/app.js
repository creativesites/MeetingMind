'use strict';
/* Camera, travel between circles and stations, the card at the bottom, the catch-up walk and drawing. */
let here=null,scene='map',focus='home',tour=null,env;
const cam={tx:spring(0,18,8),ty:spring(.6,18,8),tz:spring(0,18,8),dist:spring(19,14,7),pitch:spring(.9,14,7),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(0,30,10),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 dusk:{top:'#35357a',mid:'#b0587c',hor:'#ffb066',sunC:'#ffb45e',lit:'#d88a52',sky:'#76609a',gnd:'#44303a',rim:'#ff9a62',night:.35,dir:[-.55,.42,.6],w:'#35406e'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
env=JSON.parse(JSON.stringify(TIMES.day));
let calm=REDUCED||ST.calm,timeName='day';
const cur=()=>scene==='circle'?PLACES[here]:null;

/* ---------- ground, grass and baked scenery, built once per island ---------- */
function ground(t){if(t.mesh)return t.mesh;const n=130,W=18,P=[],N=[],C=[],X=[],h=t.ground.h;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W,z=(j/n-.5)*W,e=.15;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=t.grass.map(hex);seed=11;let k=0,tries=0;
  while(k<1700&&tries++<12000){const x=rnd(-6,6),z=rnd(-6,6);if(hyp(x,z)>5.7||nearSpot(x,z,1.15))continue;k++;const y=h(x,z),col=t.ground.c(x,z),tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.07,.2),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.024,y,bz,bx+.024,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function scenery(t){if(t.scene)return t.scene;const s=seed;seed=29;t.scene=bake(()=>{hills(t.hills,['#5d9a58','#4c8a50'],-26);meadow(t,110,t.avoid);t.build();});seed=s;return t.scene;}

/* ---------- words ---------- */
let bubbleT=0,bubbleAt=[0,2,0];
function say(s,p,sec=3){const b=$('bubble');b.textContent=s;bubbleAt=p;b.classList.remove('on');void b.offsetWidth;b.classList.add('on');bubbleT=T+sec;}
const toast=s=>UI.toast(s);
const zTop=()=>[zuri.x,zuri.y+1.45,zuri.z];
function burst(p,c='#ffe69a'){puff(p,36,{spread:1.7,up:2.4,g:-1.5,life:1.1,c,s:.2,k:2});chime();zuri.sq.v+=6;}
const rip=new Float32Array(16).fill(-99);let ripI=0;function ripple(x,z){rip.set([x,z,T,0],ripI*4);ripI=(ripI+1)%4;}

/* ---------- travel ---------- */
const wipe=fn=>{if(calm||window.__world?.manual)return fn();$('wipe').style.opacity=1;setTimeout(()=>{fn();$('wipe').style.opacity=0;},300);};
function snapCam(o){for(const k in o){cam[k].x=cam[k].t=o[k];cam[k].v=0;}}
/* each station is seen from an angle that keeps the others out of the way */
const VIEW={home:{tx:0,ty:.5,tz:.3,dist:20,pitch:.72,yaw:0},board:{ty:1.4,dist:9,pitch:.36,yaw:.66},chat:{ty:.8,dist:8.8,pitch:.52,yaw:0},events:{ty:1.2,dist:10,pitch:.42,yaw:-.66},relay:{ty:.6,dist:8.4,pitch:.68,yaw:-.42},shelf:{ty:1,dist:8.2,pitch:.42,yaw:.42},people:{ty:.7,dist:10.5,pitch:.42,yaw:0}};
function zuriSpot(s){const[x,z]=AT[s];return s==='home'?[x,z]:s==='chat'?[x+.15,z+1.35]:s==='people'?[x,z-.45]:[x+(x<0?1.35:-1.35),z+.9];}
function goTo(s,quiet){const c=circle(here),t=PLACES[here],v=VIEW[s],[x,z]=AT[s];focus=s;t.S.focus=s;
  cam.tx.t=v.tx??x;cam.ty.t=v.ty;cam.tz.t=v.tz??z+(s==='people'?-.3:0);cam.dist.t=v.dist;cam.pitch.t=v.pitch;cam.yaw.t=v.yaw;
  const[hx,hz]=zuriSpot(s);if(hyp(hx-zuri.x,hz-zuri.z)>.2){if(calm){zuri.x=hx;zuri.z=hz;zuri.hop=null;}else hopTo(hx,hz);}zuri.prop=s==='shelf'||s==='board'&&c.kind==='learning'?'book':s==='events'?'lantern':null;
  if(s==='chat'&&!c.chatRead){c.chatRead=true;save();}
  if(!quiet){$('bubble').classList.remove('on');bubbleT=0;}}
function show(id){parts.length=0;$('bubble').classList.remove('on');bubbleT=0;tour=null;
  if(!circle(id)){scene='map';here=null;timeName='day';env=JSON.parse(JSON.stringify(TIMES.day));snapCam({tx:0,ty:0,tz:.3,dist:18,pitch:1,yaw:0,fov:.96,shift:.15});if(!calm){cam.dist.x=29;cam.pitch.x=.6;}document.title='Your circles world';paint();return;}
  scene='circle';here=id;focus='home';const c=circle(id),t=place(id);t.S.focus='home';timeName=kind(c).time;env=JSON.parse(JSON.stringify(TIMES[timeName]));
  snapCam({...VIEW.home,fov:.96,shift:.2});scenery(t);ground(t);if(!calm){cam.dist.x=33;cam.pitch.x=.5;cam.yaw.x=-.5;}
  [zuri.x,zuri.z]=AT.home;zuri.y=0;zuri.hop=null;zuri.mood='happy';zuri.prop=null;zuri.wave=2;zuri.face=0;
  const n=newsTotal(c);setTimeout(()=>{if(here===id&&scene==='circle'){zuri.mood='open';if(!UI.stack.length&&focus==='home')say(n?`${n} new since you were here.`:'All caught up. Look around.',zTop(),3.2);}},900);
  document.title=c.name+' · your circles world';paint();}
function travel(id){if(here===id)return;wipe(()=>{try{history.replaceState(history.state,'',id?'#'+id:location.pathname);}catch(e){}show(id);});}
function hopTo(x,z){zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,0,z],t:-.08,d:clamp(hyp(x-zuri.x,z-zuri.z)*.14,.34,.8)};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}

/* ---------- the card ---------- */
let mini_=false;
const btn=(a,l,go,x='',i)=>`<button class="btn${go?' go':''}" data-a="${a}" data-x="${esc(x)}">${i?ic(i):''}<span>${l}</span></button>`;
const line=(a,x,title,sub,em='',dot_c='')=>`<button class="line" data-a="${a}" data-x="${esc(x)}">${dot_c?`<span class="dot" style="background:${dot_c}"></span>`:''}<span><b>${title}</b><small>${sub}</small></span>${em?`<em>${em}</em>`:''}</button>`;
const clip=(s,n=64)=>esc(short(s,n));
const openPosts=c=>c.posts.filter(p=>!p.done&&(c.kind!=='general'||p.unread));
function catchList(c){const l=[];c.posts.filter(p=>p.unread).forEach(p=>l.push({s:'board',h:`${p.who} posted`,t:p.text,a:['thread',p.id],do:'Open'}));
  if(!c.chatRead){const m=c.chat[c.chat.length-1];l.push({s:'chat',h:`${m[0]} in chat`,t:m[1],a:['chatopen',''],do:'Reply'});}
  c.events.filter(e=>e.unread).forEach(e=>l.push({s:'events',h:e.when+' · '+e.title,t:e.where+'. '+(e.going.includes('You')?'You are going.':'Are you coming?'),a:['rsvp',e.id],do:e.going.includes('You')?'Open':'I’m going'}));return l;}
function panel(){const c=circle(here),k=kind(c);
  if(tour){const it=tour.list[tour.i];
    return`<div class="head"><h2>Catch up</h2><span class="soft">${tour.i+1} of ${tour.list.length}</span></div><q>${clip(it.t,120)}</q><p>${esc(it.h)}</p>
    <div class="row">${btn('tourdo',it.do,0)}${btn('tournext',tour.i<tour.list.length-1?'Next':'Done',1)}</div>`;}
  if(focus==='home'){const l=catchList(c),e=c.events[0],open=openPosts(c).length;
    return`<h2>${l.length?`${l.length} thing${l.length>1?'s':''} for you`:'All caught up'}</h2>
    ${e?line('go','events',esc(e.title),`${e.when} · ${esc(e.where)}`,e.going.includes('You')?'Going ✓':'Answer'):''}
    ${line('go','board',`${open} ${k.open}${open===1?'':'s'}`,'On the '+k.names.board.toLowerCase(),'See')}
    <div class="row">${l.length?btn('tour','Catch me up',1,'','catch'):btn('share','Share something',1)}${l.length?btn('share','Share'):btn('go','Say hello',0,'chat')}</div>`;}
  if(focus==='board'){const ps=c.posts.slice().reverse();
    return`<h2>${k.names.board}</h2>${ps.slice(0,4).map(p=>line('thread',p.id,clip(p.text,58),`${esc(p.who)} · ${p.replies.length} repl${p.replies.length===1?'y':'ies'}${p.done?' · '+k.otherDone:''}`,p.unread?'New':'Open')).join('')||`<p>Nothing yet. Be the first.</p>`}
    <div class="row">${btn('share',k.types[0][1],1)}${ps.length>4?btn('all','All '+ps.length):''}</div>`;}
  if(focus==='chat'){return`<h2>${k.names.chat}</h2>${c.chat.slice(-2).map(([w,t])=>`<p><b>${esc(w)}</b> ${clip(t,70)}</p>`).join('')}<div class="row">${btn('chatopen','Open the chat',1,'','chat')}${c.poll?btn('poll',c.poll.a!=null?'Quiz':'Poll'):''}</div>`;}
  if(focus==='events'){const e=c.events[0];if(!e)return`<h2>${k.names.events}</h2><p>Nothing planned yet.</p><div class="row">${btn('plan','Plan one',1)}</div>`;
    const go=e.going.includes('You');
    return`<div class="head"><h2>${esc(e.title)}</h2></div><p>${e.when} · ${esc(e.where)} · ${e.going.length} going</p>
    ${e.bring.map(([t,who],i)=>line('bring',i,esc(t),who?(who==='You'?'You’re bringing it':esc(who)+' is bringing it'):'Nobody yet',who==='You'?'Undo':who?'':'I’ll bring it')).join('')}
    <div class="row">${btn('rsvp',go?'Going ✓ (tap to leave)':'I’m going',!go,e.id)}${btn('plan','Plan another')}</div>`;}
  if(focus==='relay'){return`<h2>${k.relay.title}</h2><p>${k.relay.line}</p><div class="slots">${c.slots.map(([t,w],i)=>`<button class="btn${w==='You'?' on':''}" data-a="slot" data-x="${i}" ${w&&w!=='You'?'disabled':''} aria-label="${esc(t)}: ${w?esc(w):k.relay.claim}"><span><b>${esc(t)}</b><small>${w?esc(w):'Free'}</small></span></button>`).join('')}</div>`;}
  if(focus==='shelf'){return`<h2>${k.names.shelf}</h2>${c.shelf.map(([t,by,kept],i)=>line('item',i,esc(t),esc(by),kept?'Kept ✓':'Open')).join('')||'<p>Nothing shared yet.</p>'}<div class="row">${btn('shareitem','Share from MeetingMind',1)}</div>`;}
  if(focus==='people'){return`<h2>${c.members.length} people</h2><p>Tap a name to wave. Code to join: <b>${c.code}</b></p><div class="row">${c.members.slice(1).map(m=>btn('wave',esc(m.n),0,m.n)).join('')}</div><div class="row">${btn('invite','Invite',1)}${btn('notify','Notifications',0,'','bell')}</div>`;}
  return'';}
function mapPanel(){const need=ST.circles.map(c=>[c,newsTotal(c)]).filter(x=>x[1]).sort((a,b)=>b[1]-a[1]);
  return`<h2>${need.length?'Waiting for you':'All quiet'}</h2>${need.slice(0,2).map(([c,n])=>line('enter',c.id,esc(c.name),`${n} new · ${esc(c.next)}`,'Visit')).join('')||'<p>Tap an island to visit.</p>'}
  <div class="row">${btn('create','New circle',!need.length)}${btn('join','Join with a code')}</div>`;}
function paint(){const p=$('panel'),a=document.activeElement,had=a&&p.contains(a)?a.dataset.a+'|'+a.dataset.x:null,inC=scene==='circle',c=inC?circle(here):null;
  $('mapb').style.display=inC?'':'none';$('catchb').style.display=inC&&catchList(c).length?'':'none';$('dock').style.display=inC?'':'none';
  if(!inC){$('badge').innerHTML=ic('map');$('head').textContent='Your circles';$('when').textContent='Each circle is an island';}
  else{$('badge').textContent=kind(c).icon;$('head').textContent=c.name;$('when').textContent=focus==='home'?`${kind(c).world} · ${c.members.length} ${c.members.length===1?'person':'people'}`:kind(c).names[focus];
    const n=news(c);DOCK.forEach((b,i)=>{const s=ORDER[i];b.querySelector('span').textContent=kind(c).dock[i];b.setAttribute('aria-label',kind(c).names[s]+(n[s]?`, ${n[s]} new`:''));b.querySelector('u').textContent=n[s]||'';
      if(s===focus){b.setAttribute('aria-current','page');$('dock').scrollTo({left:b.offsetLeft-$('dock').clientWidth/2+b.offsetWidth/2,behavior:calm?'auto':'smooth'});}else b.removeAttribute('aria-current');});}
  p.innerHTML=`<button id="grab" data-a="mini" data-x="" aria-label="${mini_?'Show the card':'Hide the card and look around'}" aria-expanded="${!mini_}"><i></i></button><div id="body">${inC?panel():mapPanel()}</div>`;p.classList.toggle('min',mini_);
  p.querySelectorAll('[data-a]').forEach(b=>{b.onclick=()=>act(b.dataset.a,b.dataset.x);if(had===b.dataset.a+'|'+b.dataset.x)b.focus({preventScroll:true});});paintTags();frame();}
function frame(){if(scene!=='circle')return;const h=$('sheet').offsetHeight/(stage.clientHeight||844);cam.shift.t=clamp(h*.8,0,.42);}
const DOCK=ORDER.map(id=>{const b=document.createElement('button');b.innerHTML=ic(id)+'<span></span><u></u>';b.onclick=()=>{mini_=false;tour=null;goTo(id);paint();};$('dock').appendChild(b);return b;});

/* ---------- what the card's buttons do ---------- */
const ev=id=>circle(here).events.find(e=>e.id===id);
function tourStep(){const it=tour.list[tour.i];goTo(it.s,true);chime();}
const ACT={
  mini(){mini_=!mini_;},
  go(s){tour=null;goTo(s);},
  enter(id){travel(id);},
  tour(){const list=catchList(circle(here));if(!list.length)return;mini_=false;tour={list,i:0};tourStep();},
  tournext(){const c=circle(here),it=tour.list[tour.i];if(it.a[0]==='thread'){const p=c.posts.find(p=>p.id===it.a[1]);if(p)p.unread=false;}if(it.s==='chat')c.chatRead=true;if(it.s==='events'){const e=ev(it.a[1]);if(e)e.unread=false;}save();
    if(++tour.i>=tour.list.length){tour=null;goTo('home');burst(zTop());say('All caught up.',zTop(),2.5);}else tourStep();},
  tourdo(){const[a,x]=tour.list[tour.i].a;if(a==='rsvp'&&!ev(x).going.includes('You'))return ACT.rsvp(x);if(a==='rsvp')return;ACT[a](x);},
  thread(id){const p=circle(here).posts.find(p=>p.id===id);p.unread=false;save();openThread(id);},
  all(){openAll();},share(){openShare();},shareitem(){openShareItem();},chatopen(){const c=circle(here);c.chatRead=true;save();openChat();},poll(){openChat(true);},
  rsvp(id){const e=ev(id),i=e.going.indexOf('You');e.unread=false;if(i<0){e.going.push('You');burst([AT.events[0],1.4,AT.events[1]+1],'#7fce8f');toast('You’re going. The others can see.');}else e.going.splice(i,1);save();},
  bring(i){const e=circle(here).events[0],b=e.bring[i];if(b[1]&&b[1]!=='You')return;b[1]=b[1]?null:'You';if(b[1])burst([AT.events[0],.6,AT.events[1]+1.5]);save();},
  plan(){openPlan();},
  slot(i){const c=circle(here),s=c.slots[i];if(s[1]&&s[1]!=='You')return;s[1]=s[1]?null:'You';if(s[1]){const a=i/c.slots.length*TAU-PI/2;burst([AT.relay[0]+cos(a)*1.05,1,AT.relay[1]+sin(a)*.85]);toast(`${s[0]} is yours. A reminder is set.`);}save();},
  item(i){openItem(+i);},
  wave(n){const t=PLACES[here];t.S.waved=n;zuri.wave=2;say(`You waved at ${n}.`,zTop(),2);beep(700,.2);setTimeout(()=>{if(t.S.waved===n)t.S.waved=null;},2200);},
  invite(){openInvite();},notify(){openNotify();},create(){openCreate();},join(){openJoin();}};
function act(a,x){ACT[a]?.(x);if(!UI.stack.length)paint();}

/* ---------- camera ---------- */
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(calm?0:sin(T*.22)*.02),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  cam.eye=[t[0]+sin(yaw)*cos(p)*d,t[1]+sin(p)*d,t[2]+cos(yaw)*cos(p)*d];
  cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const P=persp(cam.fov.x,cv.width/cv.height,.3,240);P[9]=-cam.shift.x;cam.vp=mul(P,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return[(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}

/* ---------- floating name tags: islands on the sea, stations on an island ---------- */
let TAGS=[];
const TAGY={home:0,board:3.1,chat:1.5,events:3.4,relay:2.2,shelf:2.6,people:1.9};
function paintTags(){const box=$('tags');box.textContent='';
  const mk=(html,label,fn,at)=>{const e=document.createElement('button');e.className='tag';e.innerHTML=html;e.setAttribute('aria-label',label);e.onclick=fn;box.appendChild(e);return{e,at};};
  if(scene==='map'){TAGS=ST.circles.slice(0,6).map((c,i)=>{const n=newsTotal(c),[x,z]=SPOT[i];return mk(`<i>${kind(c).icon}</i>${esc(c.name)}${n?`<u>${n}</u>`:''}`,`${c.name}${n?`, ${n} new`:''}`,()=>travel(c.id),[x,0,z+1.25]);});
    if(ST.circles.length<6){const[x,z]=SPOT[ST.circles.length];TAGS.push(mk('＋ New circle','New circle',()=>openCreate(),[x,0,z+.6]));}}
  else{const c=circle(here),n=news(c);TAGS=focus!=='home'||tour?[]:ORDER.slice(1).map(s=>{const[x,z]=AT[s];return mk(`${ic(s)}${kind(c).names[s]}${n[s]?`<u>${n[s]}</u>`:''}`,kind(c).names[s],()=>{mini_=false;goTo(s);paint();},[x,TAGY[s],z]);});}
  placeTags();}
function placeTags(){const W=stage.clientWidth,H=stage.clientHeight;for(const{e,at}of TAGS){const s=project(at);if(!s){e.style.display='none';continue;}e.style.display='';const half=e.offsetWidth/2+4,y=clamp(s[1],88,H-20);e.style.left=clamp(s[0],half,W-half-(y<240?56:0))+'px';e.style.top=y+'px';}}

/* ---------- touch: drag to look, pinch or wheel to zoom, tap things ---------- */
let down=null;const pts=new Map();let pinch=0;
stage.addEventListener('pointerdown',e=>{if(e.target.closest('button,#sheet,#screens'))return;pts.set(e.pointerId,[e.clientX,e.clientY]);if(pts.size===2){const[a,b]=[...pts.values()];pinch=hyp(a[0]-b[0],a[1]-b[1]);down=null;return;}down={x:e.clientX,y:e.clientY,yaw:cam.yaw.t,pitch:cam.pitch.t,moved:false};});
const zoomBy=k=>{if(scene!=='circle')return;cam.dist.t=clamp(cam.dist.t*k,6,28);};
addEventListener('pointermove',e=>{if(pts.has(e.pointerId))pts.set(e.pointerId,[e.clientX,e.clientY]);if(pts.size===2){const[a,b]=[...pts.values()],d=hyp(a[0]-b[0],a[1]-b[1]);if(pinch&&d)zoomBy(pinch/d);pinch=d;return;}
  if(!down)return;const dx=e.clientX-down.x,dy=e.clientY-down.y;if(hyp(dx,dy)>8)down.moved=true;if(!down.moved)return;
  cam.yaw.t=scene==='map'?clamp(down.yaw-dx*.004,-.5,.5):down.yaw-dx*.006;if(scene==='circle')cam.pitch.t=clamp(down.pitch+dy*.003,.18,1.15);});
const lift=e=>{pts.delete(e.pointerId);pinch=0;};
addEventListener('pointerup',e=>{lift(e);if(!down)return;const m=down.moved;down=null;if(!m){const r=stage.getBoundingClientRect();tap(e.clientX-r.left,e.clientY-r.top);}});
addEventListener('pointercancel',e=>{lift(e);down=null;});
stage.addEventListener('wheel',e=>{if(e.target.closest('#sheet,#screens'))return;e.preventDefault();zoomBy(e.deltaY>0?1.08:.92);},{passive:false});
function tap(x,y){
  const near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;};
  if(scene==='map'){ST.circles.slice(0,6).forEach((c,i)=>{const[a,b]=SPOT[i];if(near([a,.5,b],55))travel(c.id);});if(ST.circles.length<6){const[a,b]=SPOT[ST.circles.length];if(near([a,.4,b],45))openCreate();}return;}
  const c=circle(here);
  if(near([zuri.x,zuri.y+.55,zuri.z],34)){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.6;puff(zTop(),12,{spread:.9,up:1.6,g:-1,life:.9,c:'#ff9ecb',s:.18,k:2});say(['That tickles!','Good to see you here.','Who shall we visit?'][Math.floor(rnd(0,3))],zTop(),2);beep(700,.2);return;}
  if(focus==='relay'){const n=c.slots.length;for(let i=0;i<n;i++){const a=i/n*TAU-PI/2;if(near([AT.relay[0]+cos(a)*1.05,.6,AT.relay[1]+sin(a)*.85],24))return act('slot',i);}}
  for(const s of ORDER.slice(1)){const[a,b]=AT[s];if(near([a,s==='board'?1.6:.8,b],focus===s?90:44)){tour=null;if(focus!==s){goTo(s);return paint();}
      if(s==='chat')return act('chatopen');if(s==='board'){const p=c.posts[c.posts.length-1];return p&&act('thread',p.id);}if(s==='events'&&c.events[0])return say(`${c.events[0].when}. ${c.events[0].title}.`,[a,2.4,b]);return;}}
  if(focus!=='home'){tour=null;goTo('home');paint();}}

/* ---------- time passing ---------- */
function update(dt){T+=dt;watchSpeed(dt);const dark=env.night>.5;if(dark!==stage.classList.contains('dark'))stage.classList.toggle('dark',dark);updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);
  const t=cur();
  if(t){const h=zuri.hop;if(h){h.t+=dt;if(h.t>0){const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=sin(k*PI)*.8;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;zuri.sprout.v+=4.5;beep(340,.06,.03);}}}
    if(!calm){if(rnd()<dt*1.2){const a=rnd(0,TAU),r=rnd(6.8,9);ripple(cos(a)*r,sin(a)*r);}const c=circle(here);if(rnd()<dt*5)parts.push(c.kind==='faith'?{p:[AT.chat[0],.6,AT.chat[1]],v:[rnd(-.2,.2),rnd(.7,1.3),rnd(-.2,.2)],g:0,life:1.3,age:0,c:hex('#ffb45e'),s:.07,k:1}:{p:[rnd(-4,4),2.8,rnd(-3,3)],v:[rnd(-.2,.2),-.35,rnd(-.2,.2)],g:0,life:5,age:0,c:hex('#fff6cf'),s:.06,k:1});}}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;$('bubble').classList.remove('on');}}

/* ---------- drawing ---------- */
function world3(){const t=cur();if(!t){sea();return;}
  const g=ground(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(t),I());clouds();birds();const s=seed;seed=83;t.draw(t.S);seed=s;
  if(pass!=='glass')drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,.9));}
function render(){
  resize();updateCam(0);const t=cur(),dusk=timeName==='dusk';
  const sun=norm(env.dir),c=[0,0,0],size=t?8.5:8,lvp=mul(ortho(size,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);pass='shadow';world3();
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u;gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,norm([dusk?-.16:.25,dusk?.05:.2,-1]));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,norm([.14,.09,-1]));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=t?[cam.dist.x+14,cam.dist.x+52]:[60,100],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  const flick=1+.1*sin(T*9)+.06*sin(T*23),fire=t&&circle(here).kind==='faith'?[AT.chat[0],.8,AT.chat[1]]:null;
  gl.uniform3fv(l.uLP,fire||[0,-50,0]);gl.uniform3fv(l.uLC,[2.4*flick,1.35*flick,.5]);
  SIGNS=[];pass='main';world3();
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fogR);gl.uniform1i(q.uTex,1);
  const lightC=mix3([1.04,1,.94],[.56,.62,.9],env.night);
  for(const s of SIGNS){const tx=tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lightC,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}
  gl.activeTexture(gl.TEXTURE0);if(TEX.size>80){for(const[k,v]of TEX){gl.deleteTexture(v);TEX.delete(k);if(TEX.size<=50)break;}}
  const w=WATER2.u;gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.55));gl.uniform3fv(w.uSun,norm([.2,.3,-1]));gl.uniform3fv(w.uSunC,env.sunC.map(v=>v*.4));gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
  gl.uniformMatrix4fv(w.uM,false,M(null,0,t?-.5:-.12,0,0,0,0,70,1,70));gl.drawElements(gl.TRIANGLES,DISC.n,gl.UNSIGNED_SHORT,0);
  gl.useProgram(LIT.p);pass='glass';gl.depthMask(false);world3();gl.depthMask(true);
  if(fire)dot_(fire,hex('#ff9a3c'),.5,3*flick,0);
  for(const p of parts)dot_(p.p,p.c,min(1,(1-p.age/p.life)*1.6)*(p.s>.35?.22:1),p.s,p.k);
  flush(env.night>.4);
  finish(.54+cam.shift.x*.5,t?(focus==='home'?.35:.75):.4);
  placeTags();
  const b=$('bubble'),bp=project(bubbleAt);if(bp){const W=stage.clientWidth,half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,W-half)+'px';b.style.top=clamp(bp[1],150,stage.clientHeight*.55)+'px';}}
let last=null;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!window.__world?.manual){update(dt);if(!(UI.stack.length&&now-UI.at>900))render();}requestAnimationFrame(loop);}
