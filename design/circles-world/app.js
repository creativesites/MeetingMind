'use strict';
/* Camera, travel between circles, and the four places of the app (Home, Updates, Chat, People). Each place is
   the real page in a sheet you can pull up, with the island above answering what you do. */
let here=null,scene='map',focus='home',tour=null,env,mode='half',reactOpen=null,mapSpace='All',mapQuery=null,replyTo=null,editMsg=null,recording=false,newFrom=null;
const cam={tx:spring(0,18,8),ty:spring(.6,18,8),tz:spring(0,18,8),dist:spring(19,14,7),pitch:spring(.9,14,7),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(0,30,10),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 dusk:{top:'#35357a',mid:'#b0587c',hor:'#ffb066',sunC:'#ffb45e',lit:'#d88a52',sky:'#76609a',gnd:'#44303a',rim:'#ff9a62',night:.35,dir:[-.55,.42,.6],w:'#35406e'}};
for(const k in TIMES){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
env=JSON.parse(JSON.stringify(TIMES.day));
let calm=REDUCED||ST.calm,timeName='day';
const cur=()=>scene==='circle'?PLACES[here]:null;
const me_=()=>circle(here);
const S_=()=>PLACES[here].S;
const manual=()=>window.__world?.manual;

/* ---------- ground, grass and baked scenery, built once per island ---------- */
function ground(t){if(t.mesh)return t.mesh;const n=130,W=18,P=[],N=[],C=[],X=[],h=t.ground.h;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W,z=(j/n-.5)*W,e=.15;P.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=t.grass.map(hex);seed=11;let k=0,tries=0;
  while(k<1700&&tries++<12000){const x=rnd(-6,6),z=rnd(-6,6);if(hyp(x,z)>5.7||nearSpot(x,z,1.15))continue;k++;const y=h(x,z),col=t.ground.c(x,z),tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.07,.2),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.07,lz=sin(a)*.07;GP.push(bx-.024,y,bz,bx+.024,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh={land:mesh(P,N,X,C),grass:mesh(GP,GN,GX,GC,GS)};return t.mesh;}
function scenery(t){if(t.scene)return t.scene;const s=seed;seed=29;t.scene=bake(()=>{hills(t.hills,['#5d9a58','#4c8a50'],-26);meadow(t,110,t.avoid);t.build();});seed=s;return t.scene;}

/* ---------- words and sparks ---------- */
let bubbleT=0,bubbleAt=[0,2,0];
function say(s,p,sec=3){const b=$('bubble');b.textContent=s;bubbleAt=p;b.classList.remove('on');void b.offsetWidth;b.classList.add('on');bubbleT=T+sec;}
const toast=s=>UI.toast(s);
const zTop=()=>[zuri.x,zuri.y+1.45,zuri.z];
function burst(p,c='#ffe69a'){puff(p,36,{spread:1.7,up:2.4,g:-1.5,life:1.1,c,s:.2,k:2});chime();zuri.sq.v+=6;}
/* emoji that float up from where the finger landed, so every tap on someone's news feels received */
let lastTap=[195,500];
addEventListener('pointerdown',e=>{const r=stage.getBoundingClientRect();lastTap=[e.clientX-r.left,e.clientY-r.top];},true);
function float(emoji,n=7){if(calm||manual())return;const box=$('fx');for(let i=0;i<n;i++){const s=document.createElement('span');s.textContent=emoji;s.style.left=lastTap[0]+'px';s.style.top=lastTap[1]+'px';box.appendChild(s);
  const dx=(Math.random()-.5)*130,dy=-90-Math.random()*190;s.animate([{transform:'translate(-50%,-50%) scale(.4)',opacity:1},{transform:`translate(calc(-50% + ${dx}px),${dy}px) scale(${1+Math.random()*.7}) rotate(${dx/4}deg)`,opacity:0}],{duration:900+Math.random()*700,delay:i*45,easing:'cubic-bezier(.2,.7,.4,1)',fill:'both'}).onfinish=()=>s.remove();}}
const rip=new Float32Array(16).fill(-99);let ripI=0;function ripple(x,z){rip.set([x,z,T,0],ripI*4);ripI=(ripI+1)%4;}

/* ---------- travel ---------- */
const wipe=fn=>{if(calm||manual())return fn();$('wipe').style.opacity=1;setTimeout(()=>{fn();$('wipe').style.opacity=0;},300);};
function snapCam(o){for(const k in o){cam[k].x=cam[k].t=o[k];cam[k].v=0;}}
const VIEW={home:{tx:0,ty:.5,tz:.4,dist:20,pitch:.72,yaw:0},updates:{ty:1.4,dist:9.2,pitch:.36,yaw:.66},chat:{ty:1.5,dist:9.6,pitch:.52,yaw:0},people:{ty:.7,dist:11,pitch:.44,yaw:0},gather:{ty:1.2,dist:10,pitch:.42,yaw:-.66},care:{ty:.8,dist:8,pitch:.45,yaw:-.42},shared:{ty:1,dist:8.2,pitch:.42,yaw:.42}};
const Z_AT={home:[0,.7],updates:[-1.95,-1.2],chat:[.15,-1.15],people:[0,3.05],gather:[1.95,-1.2],care:[2.05,2.7],shared:[-2.05,2.7]};
function look(s){const t=PLACES[here],v=VIEW[s],[x,z]=AT[s];t.S.focus=s;cam.tx.t=v.tx??x;cam.ty.t=v.ty;cam.tz.t=v.tz??z+(s==='people'?.4:0);cam.dist.t=v.dist;cam.pitch.t=v.pitch;cam.yaw.t=v.yaw;
  const[hx,hz]=Z_AT[s];if(hyp(hx-zuri.x,hz-zuri.z)>.2){if(calm){zuri.x=hx;zuri.z=hz;zuri.hop=null;}else hopTo(hx,hz);}zuri.prop=s==='shared'||s==='updates'&&me_().space==='learning'?'book':s==='gather'?'lantern':null;}
/* the app's four places */
function goTo(s,quiet){const c=me_();if(focus==='updates'&&s!=='updates'){c.posts.forEach(p=>p.isNew=false);save();}
  if(s==='chat'){if(focus!=='chat')newFrom=c.unreadChat?c.chat[c.chat.length-c.unreadChat]?.id:null;c.unreadChat=0;save();}
  focus=s;mode='half';reactOpen=null;replyTo=editMsg=null;recording=false;look(s);if(!quiet){$('bubble').classList.remove('on');bubbleT=0;}}
function show(id){parts.length=0;$('bubble').classList.remove('on');bubbleT=0;tour=null;reactOpen=null;replyTo=editMsg=null;mapQuery=null;
  if(!circle(id)){scene='map';here=null;mode='half';timeName='day';env=JSON.parse(JSON.stringify(TIMES.day));snapCam({tx:0,ty:0,tz:.3,dist:18,pitch:1,yaw:0,fov:.96,shift:.3});if(!calm){cam.dist.x=29;cam.pitch.x=.6;}document.title='Your circles world';paint();return;}
  scene='circle';here=id;focus='home';mode='half';const c=circle(id),t=place(id);Object.assign(t.S,{focus:'home',filter:'All',typing:null});timeName=space(c).time;env=JSON.parse(JSON.stringify(TIMES[timeName]));
  snapCam({...VIEW.home,fov:.96,shift:.34});scenery(t);ground(t);if(!calm){cam.dist.x=33;cam.pitch.x=.5;cam.yaw.x=-.5;}
  [zuri.x,zuri.z]=AT.home;zuri.y=0;zuri.hop=null;zuri.mood='happy';zuri.prop=null;zuri.wave=2;zuri.face=0;
  setTimeout(()=>{if(here===id&&scene==='circle'){zuri.mood='open';if(!UI.stack.length&&focus==='home'){const n=c.posts.filter(p=>p.isNew).length;say(n?`${n} new since you were here.`:'All caught up. Look around.',zTop(),3.2);}}},900);
  document.title=c.name+' · your circles world';paint();}
function travel(id){if(here===id)return;wipe(()=>{try{history.replaceState(history.state,'',id?'#'+id:location.pathname);}catch(e){}show(id);});}
function hopTo(x,z){zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,0,z],t:-.08,d:clamp(hyp(x-zuri.x,z-zuri.z)*.14,.34,.8)};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}

/* ---------- small shared pieces ---------- */
const btn=(a,l,go,x='',i)=>`<button class="btn${go?' go':''}" data-a="${a}" data-x="${esc(x)}">${i?ic(i):''}<span>${l}</span></button>`;
const chip=(a,l,on,x='',dis,label)=>`<button class="chip" data-a="${a}" data-x="${esc(x)}" aria-pressed="${!!on}"${dis?' disabled':''}${label?` aria-label="${esc(label)}"`:''}>${l}</button>`;
const link=(a,l,x='')=>`<button class="lk" data-a="${a}" data-x="${esc(x)}">${l}</button>`;
const face=(c,n,size=28)=>{const m=member(c,n),d=m?m.dress:PEOPLE[n]?.[0]||'#8d8a80';return`<i class="av" style="--s:${size}px;background:${d}" aria-hidden="true">${esc(n==='Anonymous'?'?':n[0])}</i>`;};
const sec=(name,title,action='')=>`<div class="sh" data-sec="${name}"><h3>${title}</h3>${action}</div>`;
const plural=(n,w,ws)=>`${n} ${n===1?w:ws||w+'s'}`;
const who=p=>p.anon?'Anonymous':p.who;
const findPost=id=>me_().posts.find(p=>p.id===id);

/* ---------- the feed ---------- */
const FILTERS=c=>[...(c.space==='work'?['All','My Tasks','Decisions','Blockers','Tasks','Briefs','Updates']:['All']),...(c.posts.some(p=>p.saved)?['Saved']:[]),'Media'];
function feed(c,f){const byType={Decisions:['decision'],Blockers:['blocker'],Tasks:['task'],Briefs:['brief'],Updates:['standup','note','announcement'],Prayer:['prayer']};
  const l=c.posts.filter(p=>f==='All'?true:f==='Saved'?p.saved:f==='Media'?p.photos||p.share:f==='My Tasks'?p.type==='task'&&p.meta?.assignee==='You':byType[f]?.includes(p.type));
  return[...l].reverse().sort((a,b)=>(b.id===c.pinned)-(a.id===c.pinned)||(!!b.isNew)-(!!a.isNew));}
function badge(p){
  if(p.type==='prayer')return p.resolved?['Prayer answered','ok']:['Prayer request','gold'];
  if(p.type==='decision')return['Decision · '+(p.meta?.status||'Proposed').toLowerCase(),p.meta?.status==='Confirmed'?'ok':p.meta?.status==='Replaced'?'mut':'acc'];
  if(p.type==='blocker')return p.resolved?['Blocker · resolved','ok']:['Blocker','bad'];
  if(p.type==='task')return p.resolved?['Action · done','ok']:['Action','acc'];
  if(p.type==='brief')return['Project brief','gold'];return[TYPES[p.type][0],'mut'];}
/* the one thing a person can do for this post, by type */
function verb(c,p){const mine=p.who==='You';
  if(p.type==='prayer'&&!p.resolved)return chip('pray',p.prayed?'Praying ✓':'I’m praying',p.prayed,p.id,p.prayed)+(p.praying?`<small>${p.praying} praying</small>`:'');
  if(p.type==='prayer')return mine?chip('testimony','Turn into testimony',0,p.id):chip('quick',p.my==='amen'?'Amen ✓':'Amen',p.my==='amen',p.id+':amen');
  if(p.type==='decision'||p.type==='brief')return chip('quick',p.my==='ack'?'Seen ✓':'Seen it',p.my==='ack',p.id+':ack');
  if(p.type==='blocker'&&!p.resolved)return mine||canModerate(c)?chip('resolve','Mark resolved',0,p.id):chip('thread','I can help',0,p.id);
  if(p.type==='task'&&!p.resolved)return mine||canModerate(c)||p.meta?.assignee==='You'?chip('resolve','Mark done',0,p.id):p.meta?.assignee?'':chip('take','Take it',0,p.id);
  if(p.type==='devotional')return chip('quick',p.my==='amen'?'Amen ✓':'Amen',p.my==='amen',p.id+':amen')+chip('thread','Reflect',0,p.id);
  if(['achievement','testimony','encouragement'].includes(p.type))return chip('quick',p.my==='celebrate'?'Celebrating ✓':'Celebrate',p.my==='celebrate',p.id+':celebrate');
  return'';}
function shareCard(p){const s=p.share;return`<div class="shared"><span class="label">${esc(s.kind)}</span><b>${esc(s.title)}</b><small>${esc(s.sub)}</small><div class="pr">${chip('keep',s.kept?'Kept ✓':'Keep a copy',s.kept,p.id,s.kept)}${s.kept?link('keep','Undo',p.id):''}</div></div>`;}
function metaLine(p){const m=p.meta||{},a=[];if(m.assignee)a.push(m.assignee==='You'?'You':esc(m.assignee));if(m.dueIn!=null)a.push(m.dueIn<0?(p.resolved?'Was due':'<em class="bad">Overdue</em>'):m.dueIn===0?'Due today':m.dueIn===1?'Due tomorrow':`Due in ${m.dueIn} days`);
  if(m.priority)a.push(esc(m.priority)+' priority');if(m.owner)a.push('Owner: '+esc(m.owner));if(m.blockedOn)a.push('<em class="bad">Waiting on '+esc(m.blockedOn)+'</em>');if(m.meeting)a.push('Meeting '+esc(m.meeting));return a.length?`<p class="meta">${a.join(' · ')}</p>`:'';}
const reactions=p=>Object.entries(p.reactions).filter(([,n])=>n>0).map(([k,n])=>`${REACT[k][0]} ${n}`).join('  ');
function postCard(c,p){const[b,tone]=badge(p),total=Object.values(p.reactions).reduce((a,x)=>a+x,0),long=p.body.length>150;
  return`<article class="c post${p.isNew?' new':''}${p.prayed&&!p.resolved?' lit':''}">
  ${p.id===c.pinned?'<span class="label">📌 Pinned</span>':''}
  <header>${face(c,who(p),32)}<div><b>${esc(who(p))}</b><small>${esc(p.ago)}${p.edited?' · edited':''}</small></div><span class="tone ${tone}">${b}</span>
    <button class="ib" data-a="postmenu" data-x="${p.id}" aria-label="More for this post">${ic('more')}</button></header>
  ${p.verse?`<p class="verse">${esc(p.verse)}</p>`:''}
  ${p.body?`<button class="words${c.space==='faith'?' serif':''}" data-a="thread" data-x="${p.id}">${esc(long?p.body.slice(0,140)+'…':p.body)}${long?' <u>Read more</u>':''}</button>`:''}
  ${p.share?shareCard(p):''}${p.photos?`<div class="photos">${Array.from({length:p.photos},(_,i)=>`<i class="ph${i%3}" role="img" aria-label="Shared photo ${i+1}"></i>`).join('')}</div>`:''}
  ${p.tags.length?`<p class="meta">${p.tags.map(t=>'#'+esc(t)).join(' ')}</p>`:''}${metaLine(p)}
  ${p.checklist.length?`<ul class="check2">${p.checklist.map(([t,d],i)=>`<li><button data-a="tick" data-x="${p.id}:${i}" aria-pressed="${!!d}"><i>${d?'✓':''}</i>${esc(t)}</button></li>`).join('')}</ul>`:''}
  ${p.updates.length?`<p class="meta">${plural(p.updates.length,'update')} from the author: “${esc(p.updates[p.updates.length-1])}”</p>`:''}
  <div class="pr">${verb(c,p)}</div>
  <footer>${chip('reactopen',total?reactions(p):ic('heart')+' React',!!p.my,p.id,0,total?`${total} reactions. React`:'React')}
    <button class="ib" data-a="thread" data-x="${p.id}" aria-label="${plural(p.comments.length,'comment')}">${ic('comment')}<span>${p.comments.length||''}</span></button>
    <button class="ib" data-a="save" data-x="${p.id}" aria-label="${p.saved?'Remove bookmark':'Bookmark post'}" aria-pressed="${!!p.saved}">${ic('mark')}</button>
    <button class="ib" data-a="sharepost" data-x="${p.id}" aria-label="Share post">${ic('share')}</button></footer>
  ${reactOpen===p.id?`<div class="reacts">${c.reactions.map(k=>`<button data-a="react" data-x="${p.id}:${k}" aria-pressed="${p.my===k}">${REACT[k][0]}<small>${REACT[k][1]}</small></button>`).join('')}</div>`:''}</article>`;}

function updatesBody(c){const f=S_().filter,list=feed(c,f),first=c.types.includes('note')?'note':c.types[0];
  const composer=`<div class="c composer"><button class="ask" data-a="compose" data-x="${first}">${face(c,'You',32)}<span>Share an update with ${esc(c.name)}…</span></button>
    <div class="pr">${chip('compose',TYPES[first][0],1,first)}${chip('compose','Photo',0,first+':photo')}${chip('compose','PDF',0,first+':pdf')}${canModerate(c)?chip('newevent','Event',0):''}</div></div>`;
  const draft=c.draft?`<div class="c draft"><span class="label">Draft · ${TYPES[c.draft.type][0]}</span><p>${esc(c.draft.body.slice(0,80))}</p><div class="pr">${chip('resume','Resume',1)}${link('discard','Discard')}</div></div>`:'';
  const pending=f==='All'&&c.pending.length?(isAdmin(c)?sec('pending','Waiting for approval')+c.pending.map(p=>`<div class="c"><span class="label">${p.anon?'Anonymous prayer request':TYPES[p.type][0]}</span><p>${esc(p.body)}</p>${p.anon?'<small>Nobody, including you, can see who wrote an anonymous request.</small>':''}<div class="pr">${chip('approve','Approve',1,p.id)}${chip('reject','Not now',0,p.id)}</div></div>`).join(''):'<p class="note">Your request is with the admins. It will appear here once approved.</p>'):'';
  const empty={Saved:['No saved posts','Bookmark posts with the bookmark icon to save them for quick reference later.'],Decisions:['No decisions recorded yet','Record key team decisions and their context to keep everyone aligned.'],All:['Nothing shared yet',c.space==='work'?'Share tasks, decisions, briefs and updates. Only members of this team can see it.':`Share something with the ${c.vocab.toLowerCase()}. Only members can see it.`]}[f]||['No posts found',`No posts match the “${f}” filter.`];
  return composer+draft+pending+(f==='Decisions'?sec('log','Decision ledger'):'')+(list.map(p=>postCard(c,p)).join('')||`<div class="c center"><b>${empty[0]}</b><p>${empty[1]}</p></div>`);}

/* ---------- Home: living room, study room, front porch or work overview ---------- */
const lead=m=>['owner','admin'].includes(m.role);
const faces=c=>[...c.members].sort((a,b)=>lead(b)-lead(a)||a.n.localeCompare(b.n));
function facesLine(c){const o=c.members.filter(m=>m.n!=='You');return o.length>1?`You, ${o[0].n} and ${plural(o.length-1,'other')}`:o.length?`You and ${o[0].n}`:'Just you so far';}
const faceRow=c=>sec('faces',c.space==='work'?'The team':'Faces',link('tab','Everyone','people'))+`<div class="faces">${faces(c).map(m=>`<button data-a="member" data-x="${esc(m.n)}">${face(c,m.n,48)}<b>${esc(m.n)}</b><small>${esc(m.title||(lead(m)?'Leader':''))}</small></button>`).join('')}</div>`;
const banner=c=>`<button class="c banner" data-a="tab" data-x="people">${c.description?`<p>${esc(c.description)}</p>`:''}<span class="pr">${faces(c).slice(0,5).map(m=>face(c,m.n,28)).join('')}<small>${esc(facesLine(c))}</small></span></button>`;
function since(c){const k=c.posts.filter(p=>p.isNew).length;return catchUp(c).length?`<button class="c since" data-a="tour" data-x=""><span><b>${k} new since you were here</b><small>Last visit yesterday</small></span><em>Catch up ▸</em></button>`:'';}
function gatherings(c,word,list=events(c)){
  return sec('gather',word,canModerate(c)?link('newevent','Plan one'):'')+(list.slice(0,2).map(e=>`<button class="c ev" data-a="event" data-x="${e.id}"><i>${e.days===0?'Now':e.days+'d'}</i><span><b>${esc(e.title)}</b><small>${when(e)} · ${esc(e.where||'Online')}</small></span><em>${e.rsvp==='going'?'Going ✓':'Answer'}</em></button>`).join('')||`<p class="note">${c.space==='learning'?'No study sessions planned yet.':c.space==='faith'?'No gatherings planned yet.':'Nothing planned yet.'}</p>`);}
const small=(c,p,extra)=>`<div class="c warm"><button class="words${c.space==='faith'?' serif':''}" data-a="thread" data-x="${p.id}">${p.verse?`<em class="verse">${esc(p.verse)}</em> `:''}${esc(p.body)}</button><small>${esc(who(p))} · ${esc(p.ago)}</small><div class="pr">${extra||verb(c,p)}</div></div>`;
function homeBody(c){const shared=[...c.posts].reverse().filter(p=>p.type==='shared');
  if(c.space==='work')return workHome(c);
  if(c.space==='learning'){const q=openQuestions(c).slice(-3).reverse();
    return banner(c)+since(c)+sec('shared','On the table',shared.length?link('tab','Everything','updates'):'')+(shared.slice(0,2).map(p=>postCard(c,p)).join('')||'<p class="note">Nothing shared to study from yet. Use ＋ to share a lecture or notes.</p>')
     +sec('care','Open questions')+(q.map(p=>`<button class="c" data-a="thread" data-x="${p.id}"><p>${esc(p.body)}</p><small>${esc(p.who)} · ${p.comments.length?plural(p.comments.length,'answer'):'no answers yet'}</small></button>`).join('')||`<div class="c"><p class="note">No open questions.</p><div class="pr">${chip('compose','Ask a question',0,'study')}</div></div>`)
     +gatherings(c,'Study sessions')+faceRow(c);}
  if(c.space==='general'){const good=[...goodNews(c)].reverse().slice(0,3);
    return banner(c)+since(c)+sec('care','Good news',good.length?link('tab','All updates','updates'):'')+(good.map(p=>small(c,p)).join('')||'<p class="note">No wins shared in the last two weeks.</p>')+gatherings(c,'Get-togethers')+(shared.length?sec('shared','Shared to keep')+shared.slice(0,2).map(p=>postCard(c,p)).join(''):'')+faceRow(c);}
  const rev=[...c.posts].reverse(),dev=rev.find(p=>p.type==='devotional'),prayers=rev.filter(p=>p.type==='prayer'&&!p.resolved).slice(0,3),tes=rev.find(p=>p.type==='testimony')||rev.find(p=>p.type==='prayer'&&p.resolved),read=rev.find(p=>p.type==='reading'||p.type==='study');
  return banner(c)+since(c)+(isAdmin(c)&&c.pending.length?`<button class="c since" data-a="tab" data-x="updates"><span><b>${c.pending.length} waiting for your approval</b></span><em>Review ▸</em></button>`:'')
   +sec('shared','Today’s devotional')+(dev?small(c,dev,verb(c,dev)+(dev.comments.length?`<small>${plural(dev.comments.length,'reflection')}</small>`:'')):`<div class="c warm"><p>Nobody has shared a devotional today.</p>${link('compose','Share one','devotional')}</div>`)
   +sec('care','Hold in prayer',prayers.length?link('prayers','All requests'):'')+(prayers.map(p=>`<div class="c post${p.prayed?' lit':''}"><small>${p.anon?'Someone in the circle':esc(p.who)} · ${esc(p.ago)}</small><button class="words" data-a="thread" data-x="${p.id}">${esc(p.body)}</button><div class="pr"><i class="candle${p.prayed?' on':''}" aria-hidden="true"></i>${verb(c,p)}</div></div>`).join('')||`<p class="note">No open prayer requests right now. ${link('compose','Ask for prayer','prayer')}</p>`)
   +gatherings(c,'Gatherings')+(tes?sec('tes',tes.type==='testimony'?'Testimony':'Prayer answered')+small(c,tes,chip('quick',tes.my==='amen'?'Amen ✓':'Amen',tes.my==='amen',tes.id+':amen')+chip('quick',tes.my==='celebrate'?'Celebrating ✓':'Celebrate',tes.my==='celebrate',tes.id+':celebrate')):'')
   +(read?sec('read','Reading together')+`<button class="c" data-a="thread" data-x="${read.id}"><p class="verse">${esc(read.verse||'')}</p><p>${esc(read.body)}</p></button>`:'')+faceRow(c);}
function workHome(c){const next=events(c)[0],tasks=c.posts.filter(p=>p.type==='task'),done=tasks.filter(p=>p.resolved).length,needs=needsTeam(c);
  const due=tasks.filter(p=>!p.resolved&&p.meta?.dueIn!=null&&p.meta.dueIn<=7),owners={};due.forEach(p=>(owners[p.meta.assignee||'Nobody yet']??=[]).push(p));
  const brief=[...c.posts].reverse().find(p=>p.type==='brief'),dec=c.posts.filter(p=>p.type==='decision').length,meet={};c.posts.forEach(p=>{if(p.meta?.meeting)meet[p.meta.meeting]=(meet[p.meta.meeting]||0)+1;});
  const dueWord=d=>d<0?'Overdue':d===0?'today':d===1?'tomorrow':'in '+d+' days';
  return`<div class="c runway"><span class="label">Runway</span><h3>${next?esc(next.title):'No review or milestone scheduled'}</h3>${next?`<b>${next.days===0?'Today':next.days===1?'Tomorrow':'In '+next.days+' days'}</b>`:''}
    ${tasks.length?`<div class="meter"><i style="width:${done/tasks.length*100}%"></i></div><small>${done} of ${tasks.length} actions done</small>`:''}<div class="pr">${next?chip('event','Open',1,next.id):''}${canModerate(c)?chip('newevent','Schedule',0):''}</div></div>`
   +since(c)+sec('care',`Needs the team${needs.length?` · ${needs.length}`:''}`)+(needs.map(p=>`<div class="c"><span class="tone ${badge(p)[1]}">${badge(p)[0]}</span> <small>${esc(p.who)} · ${esc(p.ago)}</small><button class="words" data-a="thread" data-x="${p.id}">${esc(p.body)}</button>${p.meta?.blockedOn?`<p class="meta"><em class="bad">Waiting on ${esc(p.meta.blockedOn)}</em></p>`:''}<div class="pr">${verb(c,p)}</div></div>`).join('')||'<p class="note">Nothing is waiting on the team. Blockers, new decisions and unowned actions show up here.</p>')
   +sec('due','Due this week')+(Object.entries(owners).sort(([a],[b])=>(b==='You')-(a==='You')).map(([o,l])=>`<div class="c"><b>${esc(o)}</b><ul class="check2">${l.map(p=>`<li class="two2"><button data-a="resolve" data-x="${p.id}" aria-label="Mark done: ${esc(p.body)}"${p.meta.assignee==='You'||canModerate(c)?'':' disabled'}><i></i></button><button data-a="thread" data-x="${p.id}">${esc(p.body)} <em class="${p.meta.dueIn<0?'bad':''}">${dueWord(p.meta.dueIn)}</em></button></li>`).join('')}</ul></div>`).join('')||'<p class="note">No actions due in the next seven days.</p>')
   +(brief?sec('shared','Latest brief')+`<div class="c"><small>${brief.meta?.meeting?'Meeting '+esc(brief.meta.meeting)+' · ':''}${esc(brief.who)} · ${esc(brief.ago)}</small><p>${esc(brief.body)}</p><div class="pr">${verb(c,brief)}${link('thread','Read brief',brief.id)}</div></div>`:'')
   +(events(c).length>1?gatherings(c,'Next up',events(c).slice(1)):'')
   +`<button class="c ev" data-a="ledger" data-x=""><span><b>Decision ledger</b><small>${plural(dec,'decision')} on record</small></span><em>Open</em></button>`
   +(Object.keys(meet).length?sec('meet','From meetings')+Object.entries(meet).map(([m,n])=>`<p class="note">Meeting ${esc(m)} · ${plural(n,'post')}</p>`).join(''):'')+faceRow(c);}

/* ---------- Chat ---------- */
function pollCard(c,m){const p=m.poll,answered=p.multi?!!p.mine?.length:p.mine!=null,seen=answered||p.closed,total=p.votes.reduce((a,b)=>a+b,0),q=p.quiz!=null;
  return`<div class="c poll"><span class="label">${q?'Quiz poll':'Poll'}</span><b>${esc(p.q)}</b>${p.o.map((o,i)=>{const mine=p.multi?!!p.mine?.includes(i):p.mine===i;return`<button class="opt2${seen&&q?(i===p.quiz?' right':mine?' wrong':''):mine?' mine':''}" data-a="vote" data-x="${m.id}:${i}" ${p.closed||(!p.multi&&answered)?'disabled':''} style="--w:${seen&&total?p.votes[i]/total*100:0}%" aria-label="${esc(o)}, ${p.votes[i]} votes${mine?', your vote':''}"><span>${seen&&q&&i===p.quiz?'✓ ':''}${esc(o)}</span><em>${seen?p.votes[i]:''}</em></button>`;}).join('')}
    ${seen&&p.why?`<p class="ans">${esc(p.why)}</p>`:''}<div class="pr"><small>${plural(total,'vote')}${p.multi?' · choose any':''}${p.closed?' · closed':''}</small>${!p.closed&&(m.who==='You'||canModerate(c))?link('closepoll','Close poll',m.id):''}</div></div>`;}
function chainCard(m){const s=m.chain.slots,n=Object.keys(s).length;
  return`<div class="c chain"><div class="pr"><div class="ring" style="--p:${n/24*100}"><b>${n}/24</b></div><div><span class="label">24-hour prayer chain</span><b>${esc(m.chain.about)}</b><small>${n} of 24 hours covered</small></div></div>
    <div class="hours">${Array.from({length:24},(_,h)=>`<button data-a="hour" data-x="${m.id}:${h}" class="${s[h]==='You'?'mine':s[h]?'taken':''}"${s[h]&&s[h]!=='You'?' disabled':''} aria-label="${h}:00, ${s[h]==='You'?'yours. Tap to give it back':s[h]?'taken by '+esc(s[h]):'free. Tap to take it'}">${String(h).padStart(2,'0')}<small>${s[h]?esc(s[h]):''}</small></button>`).join('')}</div><small>Tap an hour to take it. Tap yours again to give it back.</small></div>`;}
const quoteOf=m=>m?m.gone?'Message removed':m.text||m.poll?.q||m.chain?.about||m.kind:'';
function msgBody(c,m){const q=m.reply&&c.chat.find(x=>x.id===m.reply),text=esc(m.text).replace(/@(\w+)/g,'<em class="at">@$1</em>');
  if(m.kind==='poll')return pollCard(c,m);if(m.kind==='chain')return chainCard(m);
  if(m.kind==='card')return`<button class="vcard ${esc(m.style)}" data-a="msgmenu" data-x="${m.id}"><p>${text}</p>${m.source?`<small>${esc(m.source)}</small>`:''}</button>`;
  if(m.kind==='celebrate')return`<div class="c party"><span>🎉</span><b>${esc(m.who)} ${m.who==='You'?CELEBRATE[m.what][1].replace(/^has /,'have ').replace(/^is /,'are '):CELEBRATE[m.what][1]}</b>${m.note?`<p>${esc(m.note)}</p>`:''}<div class="pr">${chip('mreact','Celebrate',m.mine==='🎉',m.id+':🎉')}</div></div>`;
  return`<button class="bub" data-a="msgmenu" data-x="${m.id}">${q?`<span class="quote">${esc(q.who)}: ${esc(quoteOf(q))}</span>`:''}${m.forwarded?'<small>Forwarded</small>':''}${m.kind==='photo'?'<i class="ph1 big" role="img" aria-label="Photo"></i>':m.kind==='video'?'<i class="ph2 big" role="img" aria-label="Video">▶</i>':m.kind==='voice'?`<span class="voice">▶ <i></i> 0:0${m.secs}</span>`:m.kind==='file'?'<span class="file">PDF · notes.pdf</span>':''}${text?`<span>${text}</span>`:''}${m.edited?'<small>Edited</small>':''}</button>`;}
function chatBody(c){if(!c.chat.length)return`<div class="c center"><b>No messages yet</b><p>${space(c).chatEmpty}</p></div>`;
  let day=null;const lastMine=[...c.chat].reverse().find(m=>m.who==='You');
  return c.chat.map((m,i)=>{const d=m.day||'Today',mine=m.who==='You',same=i&&c.chat[i-1].who===m.who&&(c.chat[i-1].day||'Today')===d;
    let h=d!==day?`<div class="day">${d}</div>`:'';day=d;if(m.id===newFrom)h+='<div class="day new">New messages</div>';
    const rs=Object.entries(m.reactions).filter(([,n])=>n>0);
    return h+`<div class="msg${mine?' mine':''}" data-m="${m.id}">${mine?'':same?'<i class="av gap"></i>':face(c,m.who,28)}<div>${!mine&&!same&&m.kind!=='celebrate'?`<b class="from">${esc(m.who)}</b>`:''}${m.gone?'<span class="bub gone">Message removed</span>':msgBody(c,m)}
      ${rs.length?`<div class="rx">${rs.map(([e,n])=>chip('mreact',`${e} ${n}`,m.mine===e,m.id+':'+e)).join('')}</div>`:''}<small class="when">${esc(m.ago)}${m===lastMine&&m.seen?` · Seen by ${m.seen}`:''}</small></div></div>`;}).join('')
   +(S_().typing?`<div class="msg"><i class="av gap"></i><div class="bub typing" role="status" aria-label="${esc(S_().typing)} is typing"><i></i><i></i><i></i></div></div>`:'');}
function chatFoot(c){const m=c.chat.find(x=>x.id===(editMsg||replyTo)),bar_=m&&(editMsg?['Editing your message','canceledit']:[`Replying to ${m.who}`,'cancelreply']);
  return(bar_?`<div class="rbar"><span><b>${esc(bar_[0])}</b><small>${esc(quoteOf(m))}</small></span>${link(bar_[1],'✕')}</div>`:'')+`<div class="mentions">${mentionChips(c)}</div>`
   +(recording?`<div class="say"><button class="ib" data-a="recstop" data-x="0" aria-label="Cancel recording">✕</button><span class="rec">● Recording a voice note…</span><button class="send" data-a="recstop" data-x="1" aria-label="Send">➤</button></div>`
   :`<div class="say"><button class="ib" data-a="attach" data-x="" aria-label="More: photo, video, PDF, poll, card, ${c.space==='faith'?'prayer chain, ':''}celebrate">${ic('plus')}</button><input type="text" id="chatin" data-f="chat" aria-label="Message" placeholder="Message…" value="${esc(c.chatDraft||'')}" autocomplete="off">
    <button class="ib" data-a="record" data-x="" id="micb" aria-label="Record a voice note"${c.chatDraft?' hidden':''}>${ic('mic')}</button><button class="send" data-a="send" data-x="" id="sendb" aria-label="Send"${c.chatDraft?'':' hidden'}>➤</button></div>`);}
function mentionChips(c){const at=/@(\w*)$/.exec(c.chatDraft||'');return at?c.members.filter(m=>m.n!=='You'&&m.n.toLowerCase().startsWith(at[1].toLowerCase())).slice(0,4).map(m=>chip('mention','@'+esc(m.n),0,m.n)).join(''):'';}

/* ---------- People ---------- */
function peopleBody(c){const posts=m=>c.posts.filter(p=>p.who===m.n&&!p.anon).length,top=Math.max(0,...c.members.map(posts));
  const cap=s=>s[0].toUpperCase()+s.slice(1);
  const card=m=>`<div class="c person">${face(c,m.n,44)}<button class="grow" data-a="member" data-x="${esc(m.n)}"><b>${m.n==='You'?'You':esc(m.n)}${m.external?' <span class="tone mut">External</span>':''}</b><small>${[m.title,m.role!=='member'?cap(m.role):null,'Joined '+m.joined,posts(m)?plural(posts(m),'post'):null,posts(m)&&posts(m)===top?'Top contributor':null].filter(Boolean).map(esc).join(' · ')}</small></button>${m.n==='You'?'':chip('wave','👋',0,m.n,0,'Wave at '+m.n)}${m.n!=='You'&&canModerate(c)?`<button class="ib" data-a="membermenu" data-x="${esc(m.n)}" aria-label="Actions for ${esc(m.n)}">${ic('more')}</button>`:''}</div>`;
  const leaders=faces(c).filter(m=>m.role!=='member'),rest=faces(c).filter(m=>m.role==='member');
  return`<p class="note">${plural(c.members.length,'member')} · ${c.members.filter(posts).length} active · ${plural(c.posts.length,'post')}</p>
   ${c.whoCanInvite==='members'||isAdmin(c)?`<button class="c ev" data-a="invite" data-x=""><i>＋</i><span><b>Invite people</b><small>Share a code or a link</small></span></button>`:''}
   ${isAdmin(c)&&c.requests.length?sec('req',`Waiting to join · ${c.requests.length}`)+c.requests.map(n=>`<div class="c person">${face(c,n,44)}<span class="grow"><b>${esc(n)}</b><small>Asked to join</small></span>${chip('decline','Decline',0,n)}${chip('letin','Let in',1,n)}</div>`).join(''):''}
   ${leaders.length?sec('lead',`Leaders · ${leaders.length}`)+leaders.map(card).join(''):''}${rest.length?sec('mem',`Members · ${rest.length}`)+rest.map(card).join(''):''}`;}

/* ---------- the Circles list, over a sea of islands ---------- */
const inSpace=c=>mapSpace==='All'||space(c).tab===mapSpace;
function mapRows(){const q=(mapQuery||'').toLowerCase(),l=ST.circles.filter(inSpace).filter(c=>(c.name+' '+c.description).toLowerCase().includes(q)).sort((a,b)=>newsTotal(b)-newsTotal(a));
  return l.map((c,i)=>{const n=newsTotal(c),fresh_=c.posts.find(p=>p.isNew),line=n?(c.unreadChat?plural(c.unreadChat,'new message'):fresh_?`${who(fresh_)}: ${fresh_.body}`:`${c.requests.length} waiting to join`):c.description||'Open '+c.name;
    return`<button class="c circ${i===0&&n&&!q?' feat':''}" data-a="enter" data-x="${c.id}"><i class="orb2 ${c.space}">${space(c).icon}</i><span><b>${esc(c.name)}</b><small>${space(c).tab} · ${esc(c.vocab)} · ${plural(c.members.length,'member')}</small><small class="news">${esc(line.slice(0,70))}</small></span>${c.level==='none'?ic('mute'):''}${n?`<u>${n}</u>`:''}</button>`;}).join('')||`<div class="c center"><b>No circles found</b><p>${q?'Nothing matches. Check the spelling or clear the search.':`You’re not in a ${mapSpace} circle yet. Start one, or join with an invite.`}</p></div>`;}

/* ---------- the sheet ---------- */
function content(){
  if(scene==='map'){const used=['All','Work','Study','Faith','Community'].filter(t=>t==='All'||ST.circles.some(c=>space(c).tab===t));
    return{head:`<div class="chips">${used.map(t=>chip('space',t==='All'?`All · ${ST.circles.length}`:t,mapSpace===t,t)).join('')}</div>${mapQuery!=null?`<input type="text" id="mapq" data-f="mapq" aria-label="Search circles" placeholder="Name or description" value="${esc(mapQuery)}">`:''}`,
      body:mapRows(),foot:`<div class="two">${btn('create','New circle',1,'','plus')}${btn('join','Join with a code')}</div>`};}
  const c=me_();
  if(tour){const it=tour.list[tour.i];
    if(!it)return{head:'',body:`<div class="c center caught"><span>✓</span><h3>You’re caught up</h3><p>${c.space==='work'?'Everything new on the board has been seen.':'Thank you for being here.'}</p></div>`,foot:`<div class="two">${btn('tourdone','Done',1)}</div>`};
    const p=it.post&&findPost(it.post),e=it.event&&c.events.find(e=>e.id===it.event);
    return{head:`<div class="sh"><h3>Catch up</h3><small>${tour.i+1} of ${tour.list.length}</small></div><div class="steps2">${tour.list.map((_,i)=>`<i class="${i<=tour.i?'on':''}"></i>`).join('')}</div>`,
      body:`<div class="c warm deck"><span class="label">${esc(it.reason)}</span>${p?`<small>${p.anon?'Someone in the circle':esc(p.who)} · ${esc(p.ago)}</small><button class="words${c.space==='faith'?' serif':''}" data-a="thread" data-x="${p.id}">${esc(p.body)}</button><div class="pr">${verb(c,p)||chip('thread','Open',0,p.id)}</div>`:`<h3>${esc(e.title)}</h3><p>${when(e)} · ${esc(e.where)}</p><div class="pr">${chip('event','Answer',1,e.id)}</div>`}</div>`,
      foot:`<div class="two">${tour.i?btn('tourback','Back'):btn('tourdone','Close')}${btn('tournext','Next',1)}</div>`};}
  if(focus==='updates')return{head:`<div class="chips">${FILTERS(c).map(f=>chip('filter',f,S_().filter===f,f)).join('')}${S_().filter==='Prayer'?chip('filter','Prayer',1,'Prayer'):''}</div>`,body:updatesBody(c),foot:''};
  if(focus==='chat'){const pm=c.chat.find(m=>m.id===c.pinnedMsg&&!m.gone);return{head:pm?`<div class="pinbar"><button data-a="jump" data-x="${pm.id}"><small>📌 Pinned by ${esc(pm.who)}</small><span>${esc(quoteOf(pm))}</span></button>${isAdmin(c)?link('unpinmsg','✕'):''}</div>`:'',body:chatBody(c),foot:chatFoot(c)};}
  if(focus==='people')return{head:'',body:peopleBody(c),foot:''};
  return{head:'',body:homeBody(c),foot:''};}
let lastKey='',lastLen=0;
function paint(){const p=$('panel'),inC=scene==='circle',c=inC?me_():null,key=scene+here+focus+(tour?'t'+tour.i:'');
  const a=document.activeElement,inside=a&&p.contains(a),field=inside&&a.dataset.f,sel=field?a.selectionStart:0,again=inside&&a.dataset.a?`[data-a="${a.dataset.a}"][data-x="${CSS.escape(a.dataset.x||'')}"]`:null;
  const old=p.querySelector('#body'),sx=p.querySelector('.chips')?.scrollLeft||0,y=key===lastKey?old?.scrollTop||0:0,atEnd=old&&old.scrollHeight-old.scrollTop-old.clientHeight<60;
  $('mapb').style.display=inC?'':'none';$('moreb').style.display=inC?'':'none';$('bellb').style.display=inC?'none':'';$('dock').style.display=inC?'':'none';
  if(!inC){$('badge').innerHTML=ic('people');$('head').textContent='Circles';$('when').textContent='Each circle is an island';}
  else{$('badge').textContent=space(c).icon;$('head').textContent=c.name;
    $('when').textContent=focus==='home'?`${space(c).home} · ${plural(c.members.length,'member')}`:focus==='chat'?`Chat · ${plural(c.members.length,'member')}`:focus==='updates'?'Updates':'People';
    const n=news(c);for(const b of DOCK){const s=b.dataset.s;if(!s){b.style.visibility=focus==='chat'?'hidden':'';continue;}
      const label=s==='home'?(c.space==='work'?'Overview':'Home'):s[0].toUpperCase()+s.slice(1),k=n[s]&&s!==focus?n[s]:'';b.querySelector('span').textContent=label;b.querySelector('u').textContent=k;b.setAttribute('aria-label',label+(k?`, ${k} new`:''));
      if(s===focus)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');}}
  const q=content();
  p.className=mode;
  p.innerHTML=`<button id="grab" data-a="grab" data-x="" aria-label="${mode==='tall'?'Make the sheet smaller':mode==='half'?'Make the sheet bigger':'Show the sheet'}"><i></i></button>${q.head?`<div id="phead">${q.head}</div>`:''}<div id="body">${q.body}</div>${q.foot?`<div id="pfoot">${q.foot}</div>`:''}`;
  const b=p.querySelector('#body');
  if(inC&&focus==='chat'&&!tour){const len=c.chat.length+(S_().typing?1:0);b.scrollTop=key!==lastKey||len>lastLen&&(atEnd||c.chat[c.chat.length-1].who==='You')?b.scrollHeight:y;lastLen=len;}else b.scrollTop=y;
  const chips=p.querySelector('.chips');if(chips&&key===lastKey)chips.scrollLeft=sx;lastKey=key;
  if(field){const i=p.querySelector(`[data-f="${field}"]`);if(i){i.focus({preventScroll:true});try{i.setSelectionRange(sel,sel);}catch(e){}}}else if(again)p.querySelector(again)?.focus({preventScroll:true});
  paintTags();frame();}
function frame(){const h=$('sheet').offsetHeight/(stage.clientHeight||844);cam.shift.t=clamp(h*.82,0,.46);}
const DOCK=['home','updates','','chat','people'].map(s=>{const b=document.createElement('button');b.dataset.s=s;
  if(s){b.innerHTML=ic(s)+'<span></span><u></u>';b.onclick=()=>{tour=null;goTo(s);paint();};}else{b.id='plusb';b.innerHTML=ic('plus');b.setAttribute('aria-label','New post');b.onclick=()=>openTray();}$('dock').appendChild(b);return b;});

/* ---------- camera ---------- */
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift'])cam[k].step(dt);
  const yaw=cam.yaw.x+(calm?0:sin(T*.22)*.02),p=cam.pitch.x,d=cam.dist.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  cam.eye=[t[0]+sin(yaw)*cos(p)*d,t[1]+sin(p)*d,t[2]+cos(yaw)*cos(p)*d];
  cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const P=persp(cam.fov.x,cv.width/cv.height,.3,240);P[9]=-cam.shift.x;cam.vp=mul(P,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return[(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}

/* ---------- floating name tags: islands on the sea, places on an island ---------- */
let TAGS=[];
function paintTags(){const box=$('tags');box.textContent='';
  const mk=(html,label,fn,at)=>{const e=document.createElement('button');e.className='tag';e.innerHTML=html;e.setAttribute('aria-label',label);e.onclick=fn;box.appendChild(e);return{e,at};};
  if(scene==='map'){TAGS=mode==='tall'?[]:ST.circles.slice(0,6).map((c,i)=>{const n=newsTotal(c),[x,z]=SPOT[i],t=mk(`<i>${space(c).icon}</i>${esc(c.name)}${n?`<u>${n}</u>`:''}`,`${c.name}${n?`, ${n} new`:''}`,()=>travel(c.id),[x,0,z+1.25]);t.e.style.opacity=inSpace(c)?1:.35;return t;});}
  else{const c=me_(),n=news(c),e=events(c)[0];TAGS=focus!=='home'||tour||mode==='tall'?[]:[
    mk(`${ic('updates')}Updates${n.updates?`<u>${n.updates}</u>`:''}`,'Updates',()=>ACT.tab('updates'),[AT.updates[0],3.1,AT.updates[1]]),
    mk(`${ic('chat')}Chat${n.chat?`<u>${n.chat}</u>`:''}`,'Chat',()=>ACT.tab('chat'),[AT.chat[0],1.5,AT.chat[1]]),
    ...(e?[mk(`📅 ${esc(e.title.length>18?e.title.slice(0,17)+'…':e.title)}`,e.title,()=>openEvent(e.id),[AT.gather[0],3.4,AT.gather[1]])]:[])];}
  placeTags();}
function placeTags(){const W=stage.clientWidth,H=stage.clientHeight,floor=H-$('sheet').offsetHeight-20;for(const{e,at}of TAGS){const s=project(at);if(!s||scene==='map'&&s[1]>floor){e.style.display='none';continue;}e.style.display='';const half=e.offsetWidth/2+4,y=clamp(s[1],88,H-20);e.style.left=clamp(s[0],half,W-half-(y<240?56:0))+'px';e.style.top=y+'px';}}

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
/* drag the handle to size the sheet */
const SIZES=['min','half','tall'];let pull=null,pulled=0;
addEventListener('pointerdown',e=>{if(e.target.closest('#grab'))pull=e.clientY;});
addEventListener('pointerup',e=>{if(pull==null)return;const d=e.clientY-pull;pull=null;if(Math.abs(d)<24)return;mode=SIZES[clamp(SIZES.indexOf(mode)+(d<0?1:-1),0,2)];pulled=performance.now();paint();});
function scrollSec(name){mode='half';paint();const b=$('panel').querySelector('#body'),s=b.querySelector(`[data-sec="${name}"]`);if(s)b.scrollTo({top:s.offsetTop-b.offsetTop-6,behavior:calm?'auto':'smooth'});}
function tap(x,y){
  const near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;};
  if(scene==='map'){ST.circles.slice(0,6).forEach((c,i)=>{const[a,b]=SPOT[i];if(near([a,.5,b],55))travel(c.id);});return;}
  const c=me_(),S=S_();
  if(near([zuri.x,zuri.y+.55,zuri.z],30)){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.6;puff(zTop(),12,{spread:.9,up:1.6,g:-1,life:.9,c:'#ff9ecb',s:.18,k:2});say(['That tickles!','Good to see you here.','Who shall we visit?'][Math.floor(rnd(0,3))],zTop(),2);beep(700,.2);return;}
  if(focus==='updates'){for(const h of hung(c,S))if(near(h.at,30))return act('thread',h.p.id);}
  if(focus==='people'){const ms=c.members.filter(m=>m.n!=='You').slice(0,7);for(let i=0;i<ms.length;i++){const k=ms.length>1?i/(ms.length-1):.5,a=lerp(PI*.86,PI*.14,k);if(near([AT.people[0]+cos(a)*2.3,.6,AT.people[1]-.35+sin(a)*.8-.1],28))return act('member',ms[i].n);}}
  if(focus==='home'){const list=careList(c);for(let i=0;i<list.length;i++){if(!near(careAt(c,i,list.length),22))continue;const p=list[i];
    if(c.space==='faith'&&!p.prayed)return act('pray',p.id);if(c.space==='general'&&p.my!=='celebrate')return act('quick',p.id+':celebrate');return act('thread',p.id);}}
  const e=events(c)[0];if(e&&near([AT.gather[0],1,AT.gather[1]],46))return openEvent(e.id);
  if(near([AT.updates[0],1.6,AT.updates[1]],focus==='updates'?90:48))return act('tab','updates');
  if(near([AT.chat[0],.8,AT.chat[1]],48))return act('tab','chat');
  if(near([0,.5,AT.people[1]],60))return act('tab','people');
  if(focus==='home'&&near([AT.shared[0],1,AT.shared[1]],40)){look('shared');return scrollSec('shared');}
  if(focus==='home'&&near([AT.care[0],.8,AT.care[1]],50)){look('care');return scrollSec('care');}
  if(focus!=='home'){tour=null;goTo('home');paint();}}

/* ---------- time passing ---------- */
function update(dt){T+=dt;watchSpeed(dt);const dark=env.night>.5;if(dark!==stage.classList.contains('dark'))stage.classList.toggle('dark',dark);updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);
  const t=cur();
  if(t){const h=zuri.hop;if(h){h.t+=dt;if(h.t>0){const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=sin(k*PI)*.8;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;zuri.sprout.v+=4.5;beep(340,.06,.03);}}}
    if(!calm){if(rnd()<dt*1.2){const a=rnd(0,TAU),r=rnd(6.8,9);ripple(cos(a)*r,sin(a)*r);}const c=me_();if(rnd()<dt*5)parts.push(c.space==='faith'?{p:[AT.chat[0],.6,AT.chat[1]],v:[rnd(-.2,.2),rnd(.7,1.3),rnd(-.2,.2)],g:0,life:1.3,age:0,c:hex('#ffb45e'),s:.07,k:1}:{p:[rnd(-4,4),2.8,rnd(-3,3)],v:[rnd(-.2,.2),-.35,rnd(-.2,.2)],g:0,life:5,age:0,c:hex('#fff6cf'),s:.06,k:1});}}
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
  const flick=1+.1*sin(T*9)+.06*sin(T*23),fire=t&&me_().space==='faith'?[AT.chat[0],.8,AT.chat[1]]:null;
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
  const b=$('bubble'),bp=project(bubbleAt);if(bp){const W=stage.clientWidth,half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,W-half)+'px';b.style.top=clamp(bp[1],150,stage.clientHeight*.45)+'px';}}
let last=null;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!manual()){update(dt);if(!(UI.stack.length&&now-UI.at>900&&UI.top.name!=='menu'))render();}requestAnimationFrame(loop);}
