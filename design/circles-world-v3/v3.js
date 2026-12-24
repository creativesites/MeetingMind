'use strict';
/* v3. The world is never covered: a small card sits under it, and each place opens as a full page that keeps a
   live window onto its corner of the island. A big screen on every island shows what matters, in full. */

/* ---------- the big screen's place on the island ---------- */
AT.screen=[0,-4.5];SPOTS.push('screen');Z_AT.screen=[-1.75,-3.3];
VIEW.screen={tx:0,ty:2.85,tz:-4.4,dist:11,pitch:.07,yaw:0};
VIEW.home={tx:0,ty:1,tz:-.2,dist:18.5,pitch:.66,yaw:0};
Object.assign(VIEW.updates,{tz:-2.1,dist:9.6});Object.assign(VIEW.chat,{dist:9.4,pitch:.6});

let slide=0,slideT=0,mapSel=0;
const clip=(s,n)=>s.length>n?s.slice(0,n-1)+'…':s;
const names=c=>c.members.filter(m=>m.n!=='You');

/* what the big screen shows: only real things from this circle, the ones that need you first */
function slides(c){const out=[],seen=new Set(),add=(k,p)=>{if(!p||seen.has(p.id))return;seen.add(p.id);
    out.push({k:p.type==='prayer'?'prayer':p.type==='testimony'?'good':k,kicker:p.id===c.pinned?'Pinned':p.verse?p.verse:TYPES[p.type][0],body:p.body||p.share?.title||'Shared to the circle',who:`${p.anon?'Someone in the circle':p.who} · ${p.ago}`,post:p.id});};
  const rev=[...c.posts].reverse();
  add('pin',c.posts.find(p=>p.id===c.pinned));
  const fresh_=rev.filter(p=>p.isNew);add('new',fresh_[0]);
  const e=events(c)[0];if(e)out.push({k:'event',kicker:when(e),body:e.title,who:`${e.where||'Online'} · ${e.going.length} going`,event:e.id});
  fresh_.forEach(p=>add('new',p));
  add('word',rev.find(p=>p.type==='devotional'||p.type==='brief'||p.type==='announcement'));
  add('good',rev.find(p=>p.type==='testimony'||p.type==='achievement'));
  if(!out.length)out.push({k:'word',kicker:'Welcome',body:`Nothing on the screen yet. Share something with the ${c.vocab.toLowerCase()}.`,who:c.name});
  return out.slice(0,7);}
const SLIDE_C={pin:['#2c3566','#4a4fa8'],new:['#7a2f46','#b8546a'],prayer:['#35265c','#6a4f9e'],good:['#8a5a12','#c98a1f'],event:['#14504a','#2f8577'],word:['#23324a','#3f5f86']};
function wrap(x,text,w){const lines=[];let l='';for(const word of text.split(/\s+/)){const t=l?l+' '+word:word;if(x.measureText(t).width>w&&l){lines.push(l);l=word;}else l=t;}if(l)lines.push(l);return lines;}
function paintSlide(s,i,n){return(x,W,H)=>{const g=x.createLinearGradient(0,0,W,H),[a,b]=SLIDE_C[s.k];g.addColorStop(0,a);g.addColorStop(1,b);x.fillStyle=g;x.fillRect(0,0,W,H);
  x.textBaseline='alphabetic';x.textAlign='left';x.fillStyle='#ffd98a';x.font='700 46px Outfit,sans-serif';x.fillText(s.kicker.toUpperCase(),56,90);
  let fs=104,lines;do{x.font=`600 ${fs}px Outfit,sans-serif`;lines=wrap(x,s.body,W-112);fs-=6;}while(fs>44&&lines.length*fs*1.22>H-270);
  if(lines.length>7){lines=lines.slice(0,7);lines[6]+='…';}
  x.fillStyle='#fff';const lh=(fs+6)*1.18,top=130+(H-270-lines.length*lh)/2+fs*.8;lines.forEach((l,j)=>x.fillText(l,56,top+j*lh));
  x.fillStyle='rgba(255,255,255,.82)';x.font='500 40px Outfit,sans-serif';x.fillText(s.who,56,H-52);
  for(let j=0;j<n;j++){x.beginPath();x.arc(W-52-(n-1-j)*30,H-66,j===i?10:7,0,7);x.fillStyle=j===i?'#ffd98a':'rgba(255,255,255,.4)';x.fill();}};}
BUILD.screen=()=>{for(const s of[-1.9,1.9]){rod(null,[s,0,-4.55],[s,1.8,-4.55],.11,'#6d4526');D(PEBBLE,M(null,s,.08,-4.55,0,s,0,.35,.2,.35),'#b9b3a6');}
  D(BOX,M(null,0,2.95,-4.55,0,0,0,2.36,1.36,.07),'#5d3d27');D(BOX,M(null,0,4.36,-4.5,0,0,0,2.5,.09,.14),'#d9a441',{gloss:.8});};
DRAW.screen=(c,S)=>{const list=slides(c),i=tour?tour.i%list.length:slide%list.length;let s=list[i],n=list.length,at=i;
  if(tour){const it=tour.list[tour.i];if(!it){s={k:'good',kicker:'All caught up',body:'You have seen everything new. Thank you for being here.',who:c.name};n=1;at=0;}
    else{const p=it.post&&findPost(it.post),e=it.event&&c.events.find(e=>e.id===it.event);n=tour.list.length;at=tour.i;
      s=p?{k:p.type==='prayer'?'prayer':'new',kicker:it.reason,body:p.body||p.share?.title||'',who:`${p.anon?'Someone in the circle':p.who} · ${p.ago}`}:{k:'event',kicker:it.reason+' · '+when(e),body:e.title,who:`${e.where} · ${e.going.length} going`};}}
  picture(M(null,0,2.95,-4.46),'scr'+JSON.stringify([s,at,n,c.space]),4.5,2.5,paintSlide(s,at,n),{px:[1024,569],em:.92});
  for(let k=0;k<11;k++){const on=(Math.floor(T*3)+k)%3===0;D(DOT,M(null,-2.1+k*.42,4.5,-4.45,0,0,0,.06),on?'#fff2b0':'#c7792e',{em:on?1:.4,noCast:true});}};

/* ---------- moving about ---------- */
const PAGED=()=>[...UI.stack].reverse().find(s=>s.name!=='menu');
const WIN=()=>{const s=PAGED();return s?+s.node.dataset.win||0:0;};
const prevGoTo=goTo;
goTo=function(s,quiet){prevGoTo(s,quiet);mode='';if(s==='screen'){slideT=T;zuri.prop=null;zuri.wave=1.5;}};
frame=function(){const H=stage.clientHeight||844,w=WIN();cam.shift.t=w?1-w/H:clamp(($('sheet').offsetHeight/H)*.78,0,.34);};
const LINES={home:c=>`Welcome ${c.space==='work'?'to the harbour':c.space==='faith'?'in':'back'}.`,updates:c=>c.space==='faith'?'Every lantern is something shared.':'Here is what people have shared.',chat:()=>'Pull up a seat.',people:c=>c.requests.length&&isAdmin(c)?`${c.requests[0]} is waiting at the jetty.`:'Everyone is here.',gather:c=>events(c).length?'Shall I save you a seat?':'Nothing planned yet. Plan one?',care:c=>c.space==='faith'?'Light a candle with me.':'These could use a hand.',shared:()=>'Keep a copy of anything here.',screen:()=>'Tap the arrows. I’ll hold the pointer.'};
function visit(s){if(!here)return;const same=focus===s;shut();tour=null;if(!same){goTo(s);say(LINES[s](me_()),zTop(),2.6);}paint();}

/* ---------- the card under the world ---------- */
const cb=(a,l,x='',k='')=>`<button class="pill ${k}" data-a="${a}" data-x="${esc(x)}">${l}</button>`;
const card=(title,line,actions,more,extra='')=>`<div class="ct"><h2>${title}</h2>${extra}</div><p>${line}</p><div class="pills">${actions}</div>${more?`<button class="more" data-a="${more[0]}" data-x="${more[2]||''}">${more[1]} <span aria-hidden="true">›</span></button>`:''}`;
const arrows=(a,b)=>`<span class="arr"><button data-a="${a}" aria-label="Previous">‹</button><button data-a="${b}" aria-label="Next">›</button></span>`;
function cardHtml(){
  if(scene==='map'){const c=ST.circles[mapSel],dots=`<span class="dots3">${[...ST.circles,0].slice(0,6).map((_,i)=>`<i class="${i===mapSel?'on':''}"></i>`).join('')}</span>`;
    if(!c)return card('A new island','Start a circle of your own, or join one with a code.',cb('create','New circle','','gold')+cb('join','Join with a code'),['list','All circles'],arrows('prevc','nextc'));
    const n=newsTotal(c),p=[...c.posts].reverse().find(p=>p.isNew);
    return dots+card(esc(c.name),`<small>${space(c).tab} · ${esc(c.vocab)} · ${plural(c.members.length,'member')}</small>${esc(clip(n?(p?`${who(p)}: ${p.body}`:c.unreadChat?plural(c.unreadChat,'new message'):'Someone is waiting to join'):c.description||'All quiet.',92))}`,
      cb('enter',n?`Step ashore · ${n} new`:'Step ashore',c.id,'gold')+cb('peek','Catch me up',c.id),['list','All circles'],arrows('prevc','nextc'));}
  const c=me_();
  if(tour){const it=tour.list[tour.i];
    if(!it)return card('You’re caught up','Nothing else is new here.',cb('tourdone','Back to the island','','gold'));
    const p=it.post&&findPost(it.post),act_=p?(p.type==='prayer'?cb('pray',p.prayed?'Praying ✓':'I’m praying',p.id,p.prayed?'':'gold'):cb('quick',p.my?'Sent ✓':'Celebrate',p.id+':celebrate',p.my?'':'gold'))+cb('thread','Reply',p.id):cb('rsvp2','I’m going',it.event,'gold')+cb('event','Details',it.event);
    return card(`Catch up · ${tour.i+1} of ${tour.list.length}`,p?`From ${p.anon?'someone in the circle':esc(p.who)}. It’s on the big screen.`:'The next time you meet.',act_+cb('tournext',tour.i+1<tour.list.length?'Next ›':'Finish','', 'dark'),['tourdone','Stop'],`<span class="steps2">${tour.list.map((_,i)=>`<i class="${i<=tour.i?'on':''}"></i>`).join('')}</span>`);}
  const ev=events(c)[0],neu=c.posts.filter(p=>p.isNew).length;
  if(focus==='screen'){const list=slides(c),s=list[slide%list.length],p=s.post&&findPost(s.post);
    const a=s.event?cb('rsvp2',c.events.find(e=>e.id===s.event).rsvp==='going'?'Going ✓':'I’m going',s.event,'gold')+cb('event','Details',s.event)
      :p?(p.type==='prayer'&&!p.resolved?cb('pray',p.prayed?'Praying ✓':'I’m praying',p.id,'gold'):cb('quick',p.my==='celebrate'?'Sent ✓':'Celebrate',p.id+':celebrate','gold'))+cb('thread','Reply',p.id):cb('compose','Share something',c.types[0],'gold');
    return card('The big screen',`${slide%list.length+1} of ${list.length} · ${esc(s.kicker)}`,a,['visit','Back to the island','home'],arrows('prevs','nexts'));}
  if(focus==='updates'){const p=[...c.posts].reverse()[0];return card('Updates',`${plural(c.posts.length,'post')}${neu?`, ${neu} new`:''}. ${p?`Latest from ${p.anon?'someone':esc(p.who)}.`:''}`,cb('compose','New post','any','gold')+(neu?cb('open','Read the new ones','updates'):cb('compose','Photo',(c.types.includes('note')?'note':c.types[0])+':photo')),['open','Open Updates','updates']);}
  if(focus==='chat'){const m=[...c.chat].reverse().find(m=>!m.gone&&quoteOf(m));return card('Chat',m?`<b>${esc(m.who)}</b> ${esc(clip(quoteOf(m),84))}`:space(c).chatEmpty,cb('open','Join in','chat','gold')+cb('add','Poll','poll')+cb('add','Voice note','voice'),['open','Open chat','chat']);}
  if(focus==='people')return card('People',`${plural(c.members.length,'member')}${c.requests.length&&isAdmin(c)?`. <b>${esc(c.requests[0])}</b> asked to join.`:'. Wave and say hello.'}`,(c.requests.length&&isAdmin(c)?cb('letin',`Let ${esc(c.requests[0])} in`,c.requests[0],'gold'):cb('invite','Invite','','gold'))+cb('waveall','Wave at everyone'),['open','Open People','people']);
  if(focus==='gather')return ev?card(esc(ev.title),`${when(ev)} · ${esc(ev.where||'Online')}. ${ev.going.length} going.`,cb('rsvp2',ev.rsvp==='going'?'Going ✓':'I’m going',ev.id,'gold')+cb('event','What to bring',ev.id)+(canModerate(c)?cb('newevent','Plan another'):''),['open','All '+space(c).events.toLowerCase(),'gather']):card(space(c).events,'Nothing planned yet.',cb('newevent','Plan one','','gold'),['open','Open','gather']);
  if(focus==='care'){const l=careList(c),p=l.find(p=>c.space==='faith'?!p.prayed:true)||l[0];return card(space(c).care,p?`<b>${p.anon?'Someone':esc(p.who)}</b> ${esc(clip(p.body,84))}`:'Nothing waiting right now.',p?(p.type==='prayer'?cb('pray',p.prayed?'Praying ✓':'I’m praying',p.id,'gold'):cb('thread',c.space==='general'?'Say well done':'I can help',p.id,'gold'))+cb('compose','Ask',c.space==='faith'?'prayer':c.types[0]):cb('compose','Share','any','gold'),['open','See them all','care']);}
  if(focus==='shared')return card(c.space==='faith'?'The bookshelf':'Shared to keep','Notes, lessons and packs people shared. A copy you keep stays yours.',cb('tray','Share from MeetingMind','','gold'),['open','Open the shelf','shared']);
  return card(space(c).home,neu?`${plural(neu,'new thing')} since you were here.`:'All caught up. Tap anything on the island.',(catchUp(c).length?cb('tour','Catch up','','gold'):cb('compose','Share something','any','gold'))+cb('visit','Big screen','screen'),['open','Open '+space(c).home,'home']);}

paint=function(){const inC=scene==='circle',c=inC?me_():null,p=$('panel');
  $('mapb').style.visibility=inC?'':'hidden';$('dock').style.display=inC?'':'none';
  stage.classList.toggle('paged',!!PAGED());
  if(!inC){$('head').textContent='Your circles';$('when').textContent='Swipe to sail between them';}
  else{$('head').textContent=c.name;$('when').textContent=`${space(c).tab} · ${plural(c.members.length,'member')}`;
    const n=news(c);for(const b of DOCK){const s=b.dataset.s;if(!s)continue;const label=s==='home'?(c.space==='work'?'Overview':'Home'):s[0].toUpperCase()+s.slice(1),k=n[s]&&s!==focus?n[s]:'';b.querySelector('span').textContent=label;b.querySelector('u').textContent=k;b.setAttribute('aria-label',label+(k?`, ${k} new`:''));
      if(s===focus)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');}}
  const key=scene+here+focus+mapSel+(tour?tour.i:'')+slide;p.innerHTML=cardHtml();if(key!==paint.key){paint.key=key;p.classList.remove('in');void p.offsetWidth;p.classList.add('in');}
  paintTags();frame();};
paintTags=function(){const box=$('tags');box.textContent='';TAGS=[];if(scene!=='circle'||focus!=='home'||tour)return;const c=me_(),n=news(c),e=events(c)[0];
  const mk=(html,label,s,at)=>{const t=document.createElement('button');t.className='tag';t.innerHTML=html;t.setAttribute('aria-label',label);t.onclick=()=>visit(s);box.appendChild(t);TAGS.push({e:t,at});};
  mk('Big screen','Big screen','screen',[0,4.75,-4.45]);
  mk(`${ic('updates')}Updates${n.updates?`<u>${n.updates}</u>`:''}`,'Updates','updates',[AT.updates[0],3.4,AT.updates[1]]);
  mk(`${ic('chat')}Chat${n.chat?`<u>${n.chat}</u>`:''}`,'Chat','chat',[AT.chat[0],1.1,AT.chat[1]+.4]);
  if(e)mk(esc(clip(e.title,18)),e.title,'gather',[AT.gather[0],3.6,AT.gather[1]]);
  mk(esc(space(c).care),space(c).care,'care',[AT.care[0]-.4,1.7,AT.care[1]]);
  mk(`People${n.people?`<u>${n.people}</u>`:''}`,'People','people',[0,1.9,AT.people[1]]);};
placeTags=function(){const W=stage.clientWidth,H=stage.clientHeight,floor=H-$('sheet').offsetHeight-12;for(const{e,at}of TAGS){const s=project(at);if(!s||s[1]>floor||s[1]<86){e.style.display='none';continue;}e.style.display='';const half=e.offsetWidth/2+4;e.style.left=clamp(s[0],half,W-half)+'px';e.style.top=s[1]+'px';}};

/* ---------- tapping the world ---------- */
const prevTap=tap;
function zuriTalk(){const c=me_();zuri.wave=1.6;zuri.sq.v+=6;
  menu('What shall we do?',(catchUp(c).length?row_('tour','Catch me up','',`${plural(catchUp(c).length,'thing')}, one at a time on the big screen`):'')+row_('visit','Show me the big screen','screen')+row_('tray','Help me share something')+(events(c).length?row_('visit','When do we meet?','gather'):'')+row_('visit',c.space==='faith'?'Who needs prayer?':'Who needs a hand?','care')+row_('search','Find something'));}
tap=function(x,y){if(UI.stack.length)return;const near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;};
  if(scene==='map'){const i=[...ST.circles,0].slice(0,6).findIndex((_,i)=>near([i*GAP,.6,0],90));if(i<0)return;if(i!==mapSel){mapSel=i;seaLook();return;}return ST.circles[i]?travel(ST.circles[i].id):openCreate();}
  const c=me_();
  if(near([zuri.x,zuri.y+.6,zuri.z],38))return zuriTalk();
  const corner=(p)=>{const s=project(p);return s;},a=corner([-2.3,4.3,-4.45]),b=corner([2.3,1.6,-4.45]);
  if(a&&b&&x>a[0]&&x<b[0]&&y>a[1]&&y<b[1]){if(focus!=='screen')return visit('screen');const s=slides(c)[slide%slides(c).length];return s.post?act('thread',s.post):s.event?openEvent(s.event):null;}
  if(focus==='screen')return visit('home');
  if(focus==='home'){if(near([AT.updates[0],1.8,AT.updates[1]],55))return visit('updates');if(near([AT.chat[0],.8,AT.chat[1]],48))return visit('chat');if(near([0,.6,AT.people[1]],70))return visit('people');
    if(near([AT.gather[0],1.4,AT.gather[1]],52))return visit('gather');if(near([AT.care[0],.8,AT.care[1]],52))return visit('care');if(near([AT.shared[0],1,AT.shared[1]],44))return visit('shared');return;}
  if(focus==='gather'&&events(c)[0]&&near([AT.gather[0],1.4,AT.gather[1]],90))return openEvent(events(c)[0].id);
  prevTap(x,y);};
addEventListener('pointerdown',e=>{if(e.target.closest('button,#sheet,#screens'))return;tap.sx=e.clientX;});
addEventListener('pointerup',e=>{if(tap.sx==null)return;const d=e.clientX-tap.sx;tap.sx=null;if(Math.abs(d)<50||UI.stack.length)return;
  if(scene==='map')ACT[d<0?'nextc':'prevc']();else if(focus==='screen'){ACT[d<0?'nexts':'prevs']();paint();}});

/* ---------- the sea: one island at a time, sailed between ---------- */
const GAP=4.6;
const slots=()=>Math.min(6,ST.circles.length+1);
function seaLook(){cam.tx.t=mapSel*GAP;paint();const c=ST.circles[mapSel];say(c?(newsTotal(c)?`${newsTotal(c)} new on this one.`:'All quiet here.'):'Room for one more.',[mapSel*GAP-1,1.5,1.6],2);beep(520,.08);}
sea=function(){ST.circles.slice(0,6).forEach((c,i)=>{mini(c,i*GAP,0);const n=newsTotal(c);for(let k=0;k<min(n,5);k++)D(PUFF,M(null,i*GAP-.5+k*.25,2+abs(sin(T*3+k))*.12,0,0,0,0,.1),['#ff6f61','#ffd15c','#7fce8f','#4f9fd8','#c9b0ff'][k],{em:.8});
    board(null,i*GAP,2.55,-.4,2.2,.46,[[clip(c.name,22),92]],{bg:'#fffaf0'});});
  if(ST.circles.length<6){const x=ST.circles.length*GAP;D(DISC,M(null,x,.02,0,0,0,0,1.2),'#efdca4',{alpha:.55});D(BOX,M(null,x,.7,0,0,0,0,.45,.09,.09),'#fffdf6',{em:.7});D(BOX,M(null,x,.7,0,0,0,0,.09,.45,.09),'#fffdf6',{em:.7});}
  const bx=cam.tx.x-.95,by=-.02+sin(T*1.3)*.03;canoe(bx,by,1.75,.25,'#e0655f');if(pass!=='glass')drawZuri(M(null,bx,by+.16,1.75,0,.35,0,.62));
  clouds();birds();butterfly(cam.tx.x+1,1.6,.5,1,'#ffb13c');for(let i=0;i<8;i++)D(PEBBLE,M(null,i*4.1-3,0,-6-(i%3)*2,0,i,0,.6,.4,.5),'#a89c8e');};
const prevShow=show;
show=function(id){prevShow(id);if(!circle(id)){snapCam({tx:mapSel*GAP,ty:1,tz:0,dist:8.6,pitch:.5,fov:.96,shift:.22,yaw:0});if(!calm){cam.dist.x=24;cam.pitch.x=.8;}}else slide=0;paint();};

/* ---------- pages: a window onto the island, then the page ---------- */
const SPOT_OF={home:'home',updates:'updates',chat:'chat',people:'people',gather:'gather',care:'care',shared:'shared',ledger:'updates',thread:'updates',compose:'updates',media:'shared',search:'home',event:'gather',newevent:'gather',events:'gather',poll:'chat',card:'chat',chain:'chat',invite:'people',requests:'people',member:'people',settings:'home',notify:'home',allnotify:'home',text:'home',list:'map',create:'map',join:'map',comfort:'home'};
const winOf=n=>({chat:170,thread:150,compose:150,settings:130,search:130,text:130,allnotify:130,comfort:130,list:190,create:210,join:190}[n]||230);
for(const name in SCREENS){if(name==='menu')continue;const def=SCREENS[name];if(def.wrapped)continue;
  const view=def.view;def.view=(a,s)=>`<div class="winpad"></div><div class="win-sheet">${view(a,s)}</div>`;
  const bind=def.bind;def.bind=(node,a,s,fresh)=>{node.classList.add('win');const big=winOf(name),small=Math.min(96,big);if(fresh){node.dataset.win=big;const at=SPOT_OF[name];
        if(scene==='circle'&&at&&at!=='map'){focus=at==='home'?'home':at;look(focus);if(at==='home'){cam.dist.t=13;cam.pitch.t=.5;}}setTimeout(()=>{stage.classList.add('paged');frame();},0);}
      node.style.setProperty('--win',node.dataset.win+'px');const body=node.querySelector('.body');
      if(body)body.onscroll=()=>{if(name==='chat')return;const w=body.scrollTop>50?small:body.scrollTop<8?big:+node.dataset.win;if(w!==+node.dataset.win){node.dataset.win=w;node.style.setProperty('--win',w+'px');frame();}};
      bind?.(node,a,s,fresh);};def.wrapped=true;def.wrap=true;}
const prevPage=page;
/* the four places, the events, the prayers and the shelf, as pages */
function placePage(name,title,body,o={}){SCREENS[name]={theme:'paper',wrapped:true,
  view:a=>`<div class="winpad"></div><div class="win-sheet">${bar(esc(typeof title==='function'?title():title),o.right?o.right():'')}${o.head?`<div class="phead">${o.head()}</div>`:''}<div class="body pg-${name}">${body(a)}</div>${o.foot?`<div class="foot pg-${name}">${o.foot()}</div>`:''}</div>`,
  bind:(node,a,s,fresh)=>{node.classList.add('win');const big=winOf(name);if(fresh){node.dataset.win=big;focus=name;look(name);if(name==='home'){cam.dist.t=13;cam.pitch.t=.5;}setTimeout(()=>{stage.classList.add('paged');frame();},0);}
    node.style.setProperty('--win',node.dataset.win+'px');const b=node.querySelector('.body');
    if(name!=='chat')b.onscroll=()=>{const w=b.scrollTop>50?96:b.scrollTop<8?big:+node.dataset.win;if(w!==+node.dataset.win){node.dataset.win=w;node.style.setProperty('--win',w+'px');frame();}};
    o.bind?.(node,a,s,fresh);}};}
const ibtn=(a,icn,label)=>`<button class="b ib" data-a="${a}" data-x="" aria-label="${label}">${icon(icn)}</button>`;
const zsay=(line,a='')=>`<div class="zsay"><i class="zface" aria-hidden="true"></i><p>${line}</p>${a}</div>`;

const quick=c=>`<div class="quick">${[['tour','',catchUp(c).length?'Catch up':'',`✨`],['visit','screen','Big screen','📺'],['tray','','Share','＋'],['search','','Search','⌕']].filter(x=>x[2]).map(([a,x,l,e])=>`<button data-a="${a}" data-x="${x}"><i>${e}</i><span>${l}</span></button>`).join('')}</div>`;
function hero(c){const s=slides(c)[0],[a,b]=SLIDE_C[s.k];return`<button class="hero" style="--a:${a};--b:${b}" data-a="visit" data-x="screen"><span>${esc(s.kicker)}</span><b>${esc(clip(s.body,110))}</b><small>${esc(s.who)} · On the big screen ›</small></button>`;}
placePage('home',()=>space(me_()).home,()=>{const c=me_();return quick(c)+hero(c)+homeBody(c);},{right:()=>ibtn('circlemenu','more','More for this circle')});
placePage('updates','Updates',()=>{const c=me_();return updatesBody(c);},{head:()=>`<div class="chips">${FILTERS(me_()).map(f=>chip('filter',f,S_().filter===f,f)).join('')}</div>`,right:()=>ibtn('search','search','Search')});
placePage('chat','Chat',()=>chatBody(me_()),{foot:()=>chatFoot(me_()),right:()=>ibtn('search','search','Search'),
  head:()=>{const c=me_(),pm=c.chat.find(m=>m.id===c.pinnedMsg&&!m.gone);return pm?`<div class="pinbar"><button data-a="jump" data-x="${pm.id}"><small>Pinned by ${esc(pm.who)}</small><span>${esc(quoteOf(pm))}</span></button>${isAdmin(c)?link('unpinmsg','✕'):''}</div>`:'';},
  bind:(node,a,s,fresh)=>{const b=node.querySelector('.body'),len=me_().chat.length+(S_().typing?1:0);if(fresh||len!==a.len){b.scrollTop=b.scrollHeight;a.len=len;}}});
placePage('people','People',()=>{const c=me_();return peopleBody(c);},{right:()=>ibtn('invite','plus','Invite people')});
placePage('gather',()=>space(me_()).events,()=>{const c=me_(),l=events(c);return(l.map(e=>{const d=e.days===0?'Today':e.days===1?'1 day':e.days+' days';return`<article class="c ticket"><button data-a="event" data-x="${e.id}"><span class="stub"><b>${e.days}</b><small>${e.days===1?'day':'days'}</small></span><span class="grow"><b>${esc(e.title)}</b><small>${esc(e.time)} · ${esc(e.where||'Online')}</small><span class="who">${e.going.slice(0,4).map(n=>face(c,n,24)).join('')}<small>${e.going.length} going</small></span></span></button><div class="pr">${chip('rsvp2',e.rsvp==='going'?'Going ✓':'I’m going',e.rsvp==='going',e.id)}${e.bring.length?chip('event',`${e.bring.filter(b=>!b[1]).length} things still needed`,0,e.id):''}</div></article>`;}).join('')||zsay('No plans yet. When shall we meet?'))+(canModerate(c)?'<button class="dash" data-a="newevent" data-x="">＋ Plan one</button>':'');});
placePage('care',()=>space(me_()).care,()=>{const c=me_(),l=c.space==='faith'?c.posts.filter(p=>p.type==='prayer'):careList(c);
  const open=l.filter(p=>!p.resolved),done=l.filter(p=>p.resolved);
  return zsay(c.space==='faith'?'Each candle here is one request. Tap to pray.':'These are waiting on someone.')+(open.map(p=>postCard(c,p)).join('')||'<p class="note">Nothing waiting right now.</p>')+(done.length?sec('a','Answered')+done.map(p=>postCard(c,p)).join(''):'')+`<button class="dash" data-a="compose" data-x="${c.space==='faith'?'prayer':c.types[0]}">＋ ${c.space==='faith'?'Ask for prayer':'Ask for a hand'}</button>`;});
placePage('shared',()=>me_().space==='faith'?'The bookshelf':'Shared to keep',()=>{const c=me_(),l=[...c.posts].reverse().filter(p=>p.share||p.photos);
  return zsay('Keep a copy and it stays yours, even if they take it back.')+(l.length?`<div class="books">${l.map((p,i)=>`<article class="book b${i%4}"><button data-a="thread" data-x="${p.id}"><i>${p.photos?'🖼':'📘'}</i><b>${esc(p.share?.title||p.body.slice(0,40))}</b><small>${esc(p.who)}</small></button>${p.share?chip('keep',p.share.kept?'Kept ✓':'Keep a copy',p.share.kept,p.id,p.share.kept):''}</article>`).join('')}</div>`:'<p class="note">The shelf is empty.</p>')+'<button class="dash" data-a="tray" data-x="">＋ Share from MeetingMind</button>';});
/* every circle, as one full page */
SCREENS.list={theme:'paper',wrapped:true,view:a=>{const l=ST.circles.filter(c=>(c.name+c.description).toLowerCase().includes((a.q||'').toLowerCase()));return`<div class="winpad"></div><div class="win-sheet">${bar('All circles',ibtn('allnotify2','tune','Notification settings'))}<div class="body list"><input type="text" data-f="q" aria-label="Search circles" placeholder="Search your circles" value="${esc(a.q||'')}">${listRows(l)}</div><div class="foot"><button class="b gold grow" data-a="create" data-x="">＋ New circle</button><button class="b" data-a="join" data-x="">Join with a code</button></div></div>`;},
  bind:(node,a)=>{node.classList.add('win');node.dataset.win=190;node.style.setProperty('--win','190px');setTimeout(()=>{stage.classList.add('paged');frame();},0);const i=node.querySelector('input');i.oninput=()=>{a.q=i.value;node.querySelectorAll('.isle').forEach(e=>e.style.display=e.textContent.toLowerCase().includes(a.q.toLowerCase())?'':'none');};}};
const listRows=l=>l.map(c=>{const n=newsTotal(c),p=[...c.posts].reverse().find(p=>p.isNew),e=events(c)[0];return`<button class="c isle ${c.space}" data-a="enter2" data-x="${c.id}"><i class="orb3">${space(c).icon}</i><span class="grow"><b>${esc(c.name)}</b><small>${space(c).tab} · ${plural(c.members.length,'member')}</small><em>${esc(clip(p?`${who(p)}: ${p.body}`:e?`${e.title} · ${when(e)}`:c.description,60))}</em></span>${n?`<u>${n}</u>`:''}</button>`;}).join('')||'<p class="note">No circles found.</p>';

/* ---------- the things the new places can do ---------- */
function openPlace(s){const t=UI.stack.length&&UI.top;if(t&&t.name===s)return;go(s,{},{plain:false});}
Object.assign(ACT,{
  open(s){shut();tour=null;openPlace(s);},
  visit(s){const go_=()=>{focus='';visit(s);};if(PAGED()){UI.closeAll(go_);}else{shut();go_();}},
  tab(s){if(focus===s&&!UI.stack.length)return openPlace(s);visit(s);},
  list(){go('list',{q:''});},allnotify2(){openAllNotify();},
  enter2(id){mapSel=Math.max(0,ST.circles.findIndex(c=>c.id===id));UI.closeAll(()=>travel(id));},
  prevc(){mapSel=(mapSel+slots()-1)%slots();seaLook();},nextc(){mapSel=(mapSel+1)%slots();seaLook();},
  peek(id){travel(id);setTimeout(()=>{if(here===id&&catchUp(me_()).length){ACT.tour();paint();}},calm?350:1100);},
  prevs(){const n=slides(me_()).length;slide=(slide+n-1)%n;slideT=T;zuri.sq.v+=4;beep(500,.08);},nexts(){slide=(slide+1)%slides(me_()).length;slideT=T;zuri.sq.v+=4;beep(640,.08);},
  tour(){shut();const list=catchUp(me_());if(!list.length)return;const run=()=>{tour={list,i:0};focus='';goTo('screen',true);say('Let’s look together.',zTop(),2);paint();};if(PAGED())UI.closeAll(run);else run();},
  tournext(){tour.i++;const c=me_();zuri.wave=1.5;zuri.sq.v+=6;chime();if(!tour.list[tour.i]){burst([0,4.6,-4.4]);say('That’s everything!',zTop(),2.5);}},
  tourdone(){me_().posts.forEach(p=>p.isNew=false);save();tour=null;focus='';visit('home');},
  rsvp2(id){const e=evOf(id),i=e.going.indexOf('You');if(e.rsvp==='going'){e.rsvp='no';if(i>=0)e.going.splice(i,1);}else{e.rsvp='going';if(i<0)e.going.push('You');float('🎉',8);burst([AT.gather[0],1.6,AT.gather[1]+1],'#7fce8f');say('Saved you a seat!',zTop(),2);}save();},
  waveall(){const c=me_();zuri.wave=2.5;float('👋',9);say(`You waved at ${plural(names(c).length,'person','people')}.`,zTop(),2.2);names(c).forEach((m,i)=>setTimeout(()=>{if(here===c.id){S_().waved=m.n;burst([AT.people[0]+(i-2)*.9,1.3,AT.people[1]-.3],'#8fd0ff');}},i*220));},
  tray(){openTray();},circlemenu(){circleMenu();},
  jump(id){const e=UI.stack.length&&UI.top.node.querySelector(`[data-m="${id}"]`);if(e){e.scrollIntoView({block:'center'});e.classList.add('flash');}},
  jumpchat(id){UI.closeAll(()=>{openPlace('chat');setTimeout(()=>ACT.jump(id),500);});},
  filter(f){S_().filter=f;},prayers(){openPlace('care');},ledger(){shut();S_().filter='Decisions';if(UI.stack.length&&UI.top.name==='updates')return;openPlace('updates');},
});
/* a message sent from a composer brings you back to the chat page */
const prevPush=pushMsg;
pushMsg=function(o){const open=UI.stack.length&&UI.top.name==='chat';if(!open)focus='chat';const m=prevPush(o);if(!open)setTimeout(()=>openPlace('chat'),30);return m;};
scrollSec=function(){visit('gather');};
UI.onClose=()=>{stage.classList.remove('paged');zuri.mood='happy';if(scene==='circle'){focus=['screen','home','updates','chat','people','gather','care','shared'].includes(focus)?focus:'home';look(focus);}paint();};

/* ---------- chrome ---------- */
for(const b of DOCK)if(b.dataset.s)b.onclick=()=>{ACT.tab(b.dataset.s);};
const prevUpdate=update;
update=function(dt){prevUpdate(dt);if(scene==='circle'&&!tour&&!calm&&focus!=='screen'&&T-slideT>7){slideT=T;slide=(slide+1)%slides(me_()).length;}
  if(scene==='map'&&!zuri.wave&&rnd()<dt*.1)zuri.wave=1.2;};
const prevRender=render;
render=function(){prevRender();const b=$('bubble'),w=WIN(),bp=project(bubbleAt);if(bp){const half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,stage.clientWidth-half)+'px';b.style.top=clamp(bp[1],w?64+b.offsetHeight/2:150,w?Math.max(80,w-16):stage.clientHeight*.52)+'px';}};

$('mapb').innerHTML=ic('map');$('moreb').innerHTML=ic('more');
$('mapb').onclick=()=>travel(null);$('moreb').onclick=()=>scene==='circle'?circleMenu():go('list',{q:''});
comfort();resize();show(location.hash.slice(1));requestAnimationFrame(loop);
addEventListener('resize',()=>{resize();paint();});
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if((circle(id)?id:null)!==here)show(id);});
window.__world={manual:false,step(sec){this.manual=true;for(let i=0;i<sec*30;i++)update(1/30);render();},release(){this.manual=false;}};
