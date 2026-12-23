'use strict';
/* The full pages that open out of the world: a post, the chat, sharing, planning, finding and settings. */
const from=()=>scene==='circle'?project([zuri.x,zuri.y+.6,zuri.z]):null;
const go=(name,args,o={})=>UI.go(name,args,{from:from(),...o});
UI.onClose=()=>{zuri.mood='happy';paint();};
const me=()=>circle(here);
const sheetOr=(name,html)=>{SCREENS[name]={theme:'paper',view:a=>bar(a.title,'',{close:true})+`<div class="body">${html(a)}</div>`};};
const dropIn=id=>{const S=PLACES[here].S;S.drop=id;S.dropT=T;};

/* ---------- one post and its replies ---------- */
function openThread(id){go('thread',{id});}
SCREENS.thread={theme:'paper',view(a){const c=me(),k=kind(c),p=c.posts.find(p=>p.id===a.id),did=p.mine;
  const first=c.kind==='work'?(p.mine?k.verbDone:k.verb):c.kind==='learning'?null:p.mine?k.verbDone:k.verb;
  return bar(k.names.board,'')+`<div class="body"><div class="card2"><span class="label">${esc(p.who)}${p.done?' · '+(c.kind==='learning'?k.verbDone:k.otherDone):''}</span><p class="serif">${esc(p.text)}</p>
    <div class="row2">${first?B('verb',first,{k:'chip',x:p.id,p:!!did}):''}${c.kind==='general'?'':B('finish',c.kind==='learning'?(p.done?'Answered ✓':p.mine?'Me too ✓':'Me too'):p.done?k.otherDone:k.other,{k:'chip',x:p.id,p:c.kind==='learning'?!!p.mine:p.done})}</div></div>
    ${p.replies.map(([w,t],i)=>`<div class="them card2"><span class="label">${esc(w)}</span><p>${esc(t)}</p>${c.kind==='learning'&&!p.done?B('accept','This answered it',{k:'link',x:p.id}):''}</div>`).join('')||`<p class="soft center">No replies yet.</p>`}</div>
  <div class="foot askf"><input type="text" data-f="draft" aria-label="Your reply" placeholder="${c.kind==='learning'?'Explain it in your words':c.kind==='faith'?'Write an encouragement':'Write a reply'}" value="${esc(a.draft||'')}">${B('reply','Send',{k:'gold',x:p.id})}</div>`;}};
const findPost=id=>me().posts.find(p=>p.id===id);
DO.verb=(id,_,s)=>{const p=findPost(id);p.mine=!p.mine;save();UI.paint(s);if(p.mine)UI.toast(me().kind==='faith'?'They’ll see you’re praying.':me().kind==='work'?'It’s on your list.':'Sent with love.');};
DO.finish=(id,_,s)=>{const c=me(),p=findPost(id);if(c.kind==='learning'){p.mine=!p.mine;}else{p.done=!p.done;if(p.done){dropIn(id);UI.toast(c.kind==='faith'?'Answered. The candle burns brighter.':'Done. Moved on the wall.');}}save();UI.paint(s);};
DO.accept=(id,_,s)=>{findPost(id).done=true;dropIn(id);save();UI.paint(s);UI.toast('Answered. The lantern turns gold.');};
DO.reply=(id,_,s)=>{const v=(s.args.draft||'').trim();if(!v)return;findPost(id).replies.push(['You',v]);s.args.draft='';save();UI.paint(s);};
function openAll(){go('all',{});}
SCREENS.all={theme:'paper',view(){const c=me();return bar(kind(c).names.board,B('share','',{k:'ib',i:'plus',a:'Share something'}))+`<div class="body">${c.posts.slice().reverse().map(p=>`<button class="item" data-do="openPost" data-x="${p.id}"><span class="grow"><b>${esc(p.text)}</b><small>${esc(p.who)} · ${p.replies.length} replies${p.done?' · closed':''}</small></span></button>`).join('')}</div>`;}};
DO.openPost=id=>{findPost(id).unread=false;save();openThread(id);};

/* ---------- the chat, with its quiz or poll ---------- */
function openChat(toPoll){const c=me();go('chat',{title:kind(c).names.chat,toPoll});}
SCREENS.chat={theme:'seed',view(a){const c=me(),p=c.poll,voted=p&&p.mine!=null,total=p?p.votes.reduce((x,y)=>x+y,0):0;
  return bar(kind(c).names.chat,'')+`<div class="body">${c.chat.map(([w,t])=>w==='You'?`<p class="me">${esc(t)}</p>`:`<div class="them card2"><span class="label">${esc(w)}</span><p>${esc(t)}</p></div>`).join('')}
  ${p?`<div class="card2" id="pollc"><span class="label">${p.a!=null?'Quiz':'Poll'}</span><h3>${esc(p.q)}</h3>${p.o.map((o,i)=>`<button class="opt ${voted&&p.a!=null?(i===p.a?'right':i===p.mine?'wrong':'dim'):''}" data-do="vote" data-x="${i}" ${voted?'disabled':''}>${esc(o)}${voted?`<em>${p.votes[i]} of ${total}${i===p.mine?' · you':''}</em>`:''}</button>`).join('')}${voted&&p.why?`<p class="ans">${esc(p.why)}</p>`:''}</div>`:''}</div>
  <div class="foot askf"><input type="text" data-f="draft" aria-label="Message" placeholder="Message" value="${esc(a.draft||'')}">${B('send','Send',{k:'gold'})}</div>`;},
  bind(n,a,s,fresh){const b=n.querySelector('.body');if(fresh)requestAnimationFrame(()=>b.scrollTop=b.scrollHeight);n.querySelector('input').onkeydown=e=>{if(e.key==='Enter')DO.send(null,null,s);};}};
DO.send=(_,__,s)=>{const v=(s.args.draft||'').trim();if(!v)return;me().chat.push(['You',v]);me().chatRead=true;s.args.draft='';save();UI.paint(s);const b=s.node.querySelector('.body');b.scrollTop=b.scrollHeight;};
DO.vote=(i,_,s)=>{const p=me().poll;if(p.mine!=null)return;p.mine=+i;p.votes[+i]++;save();UI.paint(s);if(p.a!=null)UI.toast(+i===p.a?'Right.':'Not quite. Here is why.');};

/* ---------- sharing: the + tray, the same on every station ---------- */
function openShare(){go('share',{title:'Share with '+me().name});}
SCREENS.share={theme:'paper',view(a){const c=me(),k=kind(c);
  if(a.type){const t=k.types.find(t=>t[0]===a.type);return bar(t[1],'')+`<div class="body"><textarea data-f="text" rows="5" aria-label="${esc(t[2])}" placeholder="${esc(t[2])}">${esc(a.text||'')}</textarea>
    ${c.kind==='faith'?toggle('anon','x',!!a.anon,'Without my name','Nobody sees who asked. An admin approves it first.'):''}</div><div class="foot">${B('publish','Post to '+k.names.board.toLowerCase(),{k:'gold',x:a.type})}</div>`;}
  return bar(a.title,'',{close:true})+`<div class="body">${k.types.map(([id,t,h])=>`<button class="item" data-do="pickType" data-x="${id}"><span class="grow"><b>${t}</b><small>${h}</small></span></button>`).join('')}
    <span class="label">From MeetingMind</span><button class="item" data-do="shareItemHere"><span class="grow"><b>${c.kind==='learning'?'A lesson, notes or a study pack':c.kind==='faith'?'A devotional or sermon notes':c.kind==='work'?'A meeting brief or note':'A note or photos'}</b><small>Others can keep a copy. You can take it back.</small></span></button></div>`;}};
DO.pickType=(t,_,s)=>{s.args.type=t;UI.paint(s);};
DO.anon=(_,__,s)=>{s.args.anon=!s.args.anon;UI.paint(s);};
DO.publish=(type,_,s)=>{const c=me(),v=(s.args.text||'').trim();if(!v){UI.toast('Write a few words first');return;}
  if(s.args.anon){UI.closeAll();UI.toast('Sent to your admin to approve.');return;}
  const id='n'+Date.now();c.posts.push(post_(id,'You',type,v));save();tour=null;UI.closeAll(()=>{goTo('board');paint();dropIn(id);burst([AT.board[0],2,AT.board[1]+.6]);say(`Your ${kind(c).thing} is up.`,zTop(),2.5);});};
const MINE={learning:[['Lecture: Cell signalling','lesson from a recording'],['Flashcards: Amino acids','24 cards']],faith:[['Devotional: Morning by morning','excerpt and reading link'],['My sermon notes','note']],work:[['Meeting brief: Monday stand-up','decisions and actions'],['Note: Launch risks','note']],general:[['Photos from Saturday','6 photos'],['Gran’s bread recipe','note']]};
function openShareItem(){go('mine',{title:'Choose what to share'});}
DO.shareItemHere=()=>{const s=UI.top;s.name='mine';s.args={title:'Choose what to share'};UI.paint(s,true);};
sheetOr('mine',()=>MINE[me().kind].map(([t,w],i)=>`<button class="item" data-do="give" data-x="${i}"><span class="grow"><b>${t}</b><small>${w}</small></span></button>`).join('')+`<p class="soft center">Private and confidential notes are never offered here.</p>`);
DO.give=i=>{const[t,w]=MINE[me().kind][i];me().shelf.unshift([t,'You · '+w,true]);save();tour=null;UI.closeAll(()=>{goTo('shelf');paint();burst([AT.shelf[0],2,AT.shelf[1]+.4]);UI.toast('On the '+kind(me()).names.shelf.toLowerCase());});};
function openItem(i){go('item',{i,title:'Shared'});}
SCREENS.item={theme:'lamp',view(a){const[t,by,kept]=me().shelf[a.i];return bar('Shared','')+`<div class="body"><h2>${esc(t)}</h2><p class="soft">${esc(by)}</p><div class="card2"><p class="serif">A preview of the shared item opens here, read-only, with its own player or pages.</p></div></div><div class="foot">${B('keep',kept?'Kept in your Library ✓':'Keep a copy',{k:'gold',x:a.i})}</div>`;}};
DO.keep=(i,_,s)=>{me().shelf[i][2]=true;save();UI.paint(s);UI.toast('Kept. Yours even if they take it back.');};

/* ---------- plan something ---------- */
function openPlan(){go('plan',{title:'Plan something'});}
sheetOr('plan',a=>`<span class="label">What</span><input type="text" data-f="what" aria-label="What" value="${esc(a.what||'')}" placeholder="${me().kind==='learning'?'Past-paper night':'Name it'}">
  <span class="label">When</span><input type="text" data-f="when" aria-label="When" value="${esc(a.when||'')}" placeholder="Sat 10:00"><span class="label">Where</span><input type="text" data-f="where" aria-label="Where" value="${esc(a.where||'')}" placeholder="Room, house or link">
  <span class="label">Ask people to bring</span><input type="text" data-f="bring" aria-label="Things to bring, separated by commas" value="${esc(a.bring||'')}" placeholder="Snacks, past papers"><div class="row2 acts">${B('makeEvent','Put it on the island',{k:'gold'})}</div>`);
DO.makeEvent=(_,__,s)=>{const a=s.args;if(!(a.what||'').trim()){UI.toast('Give it a name');return;}
  me().events.unshift({id:'e'+Date.now(),title:a.what.trim(),when:(a.when||'Soon').trim(),where:(a.where||'To be decided').trim(),going:['You'],bring:(a.bring||'').split(',').map(x=>x.trim()).filter(Boolean).slice(0,6).map(x=>[x,null]),unread:false});save();
  UI.closeAll(()=>{goTo('events');paint();burst([AT.events[0],2,AT.events[1]+.6]);});};

/* ---------- invite, notifications, new circle, join ---------- */
function openInvite(){go('invite',{title:'Invite'});}
sheetOr('invite',()=>`<p class="center soft">Anyone with this code can ask to join ${esc(me().name)}.</p><h2 class="center code">${me().code}</h2><div class="row2 acts">${B('copy','Copy the code',{k:'gold'})}</div>`);
DO.copy=()=>{navigator.clipboard?.writeText(me().code).then(()=>UI.toast('Copied'),()=>UI.toast('Select the code to copy it'));};
function openNotify(){go('notify',{title:'Notifications'});}
sheetOr('notify',()=>{const v=ST.notify[here]||'all';return[['all','Everything','Posts, chat, prayer and reminders'],['mentions','Mentions and replies','Only when someone means you'],['muted','Muted','Nothing buzzes. The flags on the island still count.']].map(([k,t,l])=>`<button class="opt ${v===k?'right':''}" data-do="setNotify" data-x="${k}" aria-pressed="${v===k}">${t}<em>${l}</em></button>`).join('');});
DO.setNotify=(k,_,s)=>{ST.notify[here]=k;save();UI.paint(s);};
function openCreate(){go('create',{title:'New circle'});}
sheetOr('create',a=>`<p class="soft">Pick a kind. It decides the island and the words.</p>${Object.entries(KINDS).map(([k,v])=>`<button class="opt ${a.k===k?'right':''}" data-do="pickKind" data-x="${k}" aria-pressed="${a.k===k}">${v.icon} ${v.label}<em>${v.world}: ${v.names.board.toLowerCase()}, ${v.names.chat.toLowerCase()}, ${v.names.relay.toLowerCase()}</em></button>`).join('')}
  <span class="label">Name</span><input type="text" data-f="name" aria-label="Circle name" value="${esc(a.name||'')}" placeholder="Name your circle"><div class="row2 acts">${B('makeCircle','Raise the island',{k:'gold'})}</div>`);
DO.pickKind=(k,_,s)=>{s.args.k=k;UI.paint(s);};
const newCircle=(k,name)=>{const id='c'+Date.now(),base=SEED.find(c=>c.kind===k);ST.circles.push({id,kind:k,name,code:id.slice(-4)+'-'+id.slice(-6,-4),next:'Just created',members:[{...base.members[0],role:'Owner'}],posts:[],chat:[['Zuri','Your circle is ready. Invite people with the code.']],chatRead:true,poll:null,events:[],slots:base.slots.map(([t])=>[t,null]),shelf:[]});save();return id;};
DO.makeCircle=(_,__,s)=>{const a=s.args;if(!a.k){UI.toast('Pick a kind first');return;}if(ST.circles.length>=6){UI.toast('This preview holds six islands');return;}const id=newCircle(a.k,(a.name||'').trim()||KINDS[a.k].label);UI.closeAll(()=>travel(id));};
function openJoin(){go('join',{title:'Join with a code'});}
sheetOr('join',a=>`<input type="text" data-f="code" aria-label="Invite code" value="${esc(a.code||'')}" placeholder="ABCD-12">${a.seen?`<div class="card2"><h3>🕊️ Sunday choir</h3><p class="soft">Small group · 14 people · invited by Grace. (Sample preview.)</p></div>`:''}<div class="row2 acts">${a.seen?B('joinNow','Join',{k:'gold'}):B('preview','See the circle first',{k:'gold'})}</div>`);
DO.preview=(_,__,s)=>{if((s.args.code||'').trim().length<4){UI.toast('Enter the code you were given');return;}s.args.seen=true;UI.paint(s);};
DO.joinNow=()=>{if(ST.circles.length>=6){UI.toast('This preview holds six islands');return;}const id=newCircle('faith','Sunday choir');circle(id).members=JSON.parse(JSON.stringify(SEED[1].members));circle(id).chat=[['Grace','Welcome! Practice is Saturday.']];save();UI.closeAll(()=>travel(id));};

/* ---------- find anything, and comfort settings ---------- */
function openFind(){go('find',{title:'Find'});}
function hits(q){q=q.trim().toLowerCase();if(!q)return'<p class="soft center">Posts, chat, events and shared things, across all your circles.</p>';const out=[];
  for(const c of ST.circles){const add=(s,t,w)=>{if((t+' '+w).toLowerCase().includes(q))out.push(`<button class="item" data-do="jump" data-x="${c.id}:${s}"><span class="grow"><b>${esc(t)}</b><small>${kind(c).icon} ${esc(c.name)} · ${esc(w)}</small></span></button>`);};
    c.posts.forEach(p=>add('board',p.text,p.who));c.chat.forEach(([w,t])=>add('chat',t,w));c.events.forEach(e=>add('events',e.title,e.when));c.shelf.forEach(([t,by])=>add('shelf',t,by));}
  return out.slice(0,20).join('')||'<p class="soft center">Nothing found.</p>';}
SCREENS.find={theme:'paper',view:a=>bar('Find','',{close:true})+`<div class="body"><input type="text" id="q" data-f="q" aria-label="Search your circles" placeholder="Search your circles" value="${esc(a.q||'')}"><div id="hits">${hits(a.q||'')}</div></div>`,bind(n,a){const i=n.querySelector('#q');i.oninput=()=>n.querySelector('#hits').innerHTML=hits(i.value);}};
const visit=(id,s)=>{const there=()=>{goTo(s);paint();};UI.closeAll(()=>{if(here===id)there();else{travel(id);setTimeout(there,calm?60:900);}});};
DO.jump=x=>{const[id,s]=x.split(':');visit(id,s);};
function openList(){go('list',{title:'List view'});}
sheetOr('list',()=>ST.circles.map(c=>`<span class="label">${kind(c).icon} ${esc(c.name)}</span>${ORDER.map(s=>`<button class="item" data-do="jump" data-x="${c.id}:${s}"><span class="grow"><b>${kind(c).names[s]}</b>${news(c)[s]?`<small>${news(c)[s]} new</small>`:''}</span></button>`).join('')}`).join(''));
function openSettings(){go('settings',{title:'Comfort'});}
sheetOr('settings',()=>toggle('setCalm','x',calm,'Calm movement','No swooping camera or hopping')+toggle('setBig','x',ST.zoom>1,'Bigger text','Cards and pages')+toggle('setSound','x',soundOn,'Sound','Little chimes')+`<div class="row2 acts">${B('listview','Use the list view instead',{k:'chip'})}${B('reset','Start the sample again',{k:'link'})}</div>`);
const comfort=()=>{stage.classList.toggle('calm',calm);stage.style.setProperty('--zoom',ST.zoom);};
DO.setCalm=(_,__,s)=>{calm=ST.calm=!calm;save();comfort();UI.paint(s);};
DO.setBig=(_,__,s)=>{ST.zoom=ST.zoom>1?1:1.18;save();comfort();UI.paint(s);};
DO.setSound=(_,__,s)=>{soundOn=!soundOn;UI.paint(s);if(soundOn)chime();};
DO.listview=()=>{const s=UI.top;s.name='list';s.args={title:'List view'};UI.paint(s,true);};
DO.reset=()=>{ST=fresh();save();for(const k in PLACES)delete PLACES[k];calm=REDUCED;comfort();UI.closeAll(()=>{try{history.replaceState(history.state,'',location.pathname);}catch(e){}show(null);});};

/* ---------- start ---------- */
$('findb').innerHTML=icon('search');$('catchb').innerHTML=ic('catch');$('mapb').innerHTML=ic('map');$('setb').innerHTML=icon('tune');
$('findb').onclick=openFind;$('setb').onclick=openSettings;$('mapb').onclick=()=>travel(null);$('catchb').onclick=()=>act('tour');
comfort();resize();show(location.hash.slice(1));requestAnimationFrame(loop);
addEventListener('resize',()=>{resize();paint();});
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if((circle(id)?id:null)!==here)show(id);});
/* for screenshots: step time by hand */
window.__world={manual:false,step(sec){this.manual=true;for(let i=0;i<sec*30;i++)update(1/30);render();},release(){this.manual=false;}};
