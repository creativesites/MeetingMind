'use strict';
/* What every button does, and the pages that open out of the world: a thread, the composer, an event, search,
   settings, notifications and the create, join and invite flows. Each one is something Circles already has. */
const from=()=>scene==='circle'?project([zuri.x,zuri.y+.6,zuri.z]):null;
/* a page chosen from a ⋯ menu takes the menu's place */
const go=(name,args,o={})=>{const t=UI.stack.length&&UI.top;if(t&&t.name==='menu'){t.name=name;t.args=args;UI.paint(t,true);}else UI.go(name,args,{from:from(),...o});};
UI.onClose=()=>{if(scene==='circle')zuri.mood='happy';paint();};
const repaint=()=>{if(UI.stack.length&&UI.top.name!=='menu')UI.paint(UI.top);paint();};
const page=(name,title,body,o={})=>{SCREENS[name]={theme:o.theme||'paper',view:a=>bar(esc(typeof title==='function'?title(a):title),o.right?o.right(a):'',{close:o.close!==false})+`<div class="body">${body(a)}</div>`+(o.foot?`<div class="foot">${o.foot(a)}</div>`:''),bind:o.bind};};
const field=(f,a,label,ph,rows)=>`<label class="label" for="f_${f}">${label}</label>${rows?`<textarea id="f_${f}" data-f="${f}" rows="${rows}" placeholder="${esc(ph)}">${esc(a[f]||'')}</textarea>`:`<input type="text" id="f_${f}" data-f="${f}" placeholder="${esc(ph)}" value="${esc(a[f]||'')}" autocomplete="off">`}`;
const picks=(a,l,items,cur)=>`<span class="label">${l}</span><div class="wrap">${items.map(([v,t])=>chip(a,t,Array.isArray(cur)?cur.includes(v):cur===v,v)).join('')}</div>`;
const gold=(a,l,x='')=>`<button class="b gold wide" data-a="${a}" data-x="${esc(x)}">${l}</button>`;
const sw_=(a,on,title,line,x='')=>`<div class="tog"><div><b>${title}</b><small>${line}</small></div><button class="sw" role="switch" aria-checked="${!!on}" aria-label="${esc(title)}" data-a="${a}" data-x="${esc(x)}"><i></i></button></div>`;
const close_=()=>{if(UI.stack.length){UI.pop();UI.unguard();}};
const shut=()=>{if(UI.stack.length&&UI.top.name==='menu')close_();};

/* ---------- a small sheet of choices, used by every ⋯ menu ---------- */
SCREENS.menu={theme:'clear',view:a=>`<button class="scrim" data-do="back" aria-label="Close"></button><div class="sheet2">${a.title?`<h2>${esc(a.title)}</h2>`:''}${a.html}</div>`};
function menu(title,html){if(UI.stack.length&&UI.top.name==='menu'){Object.assign(UI.top.args,{title,html});UI.paint(UI.top);}else UI.go('menu',{title,html},{plain:true});}
const row_=(a,l,x='',sub='',bad)=>`<button class="item${bad?' bad':''}" data-a="${a}" data-x="${esc(x)}"><span class="grow"><b>${l}</b>${sub?`<small>${sub}</small>`:''}</span></button>`;

/* ---------- a post and its comments ---------- */
function openThread(id){const p=findPost(id);if(!p)return;p.isNew=false;save();go('thread',{id});}
page('thread',a=>findPost(a.id)?TYPES[findPost(a.id).type][0]:'Post',a=>{const c=me_(),p=findPost(a.id);if(!p)return'<p class="soft center">This post was removed.</p>';
  const one=(m,reply)=>`<div class="cm${reply?' reply':''}">${face(c,m.who,30)}<div><b>${esc(m.who)}</b><p>${esc(m.text)}</p>${reply?'':link('replyc','Reply',m.id)}${m.who==='You'||canModerate(c)?link('delc','Delete',p.id+':'+m.id):''}</div></div>`;
  return postCard(c,{...p,isNew:false})+`<span class="label">Comments (${p.comments.length})</span>`+(p.comments.filter(m=>!m.parent).map(m=>one(m)+p.comments.filter(r=>r.parent===m.id).map(r=>one(r,1)).join('')).join('')||'<p class="soft center">No comments yet. Start the conversation.</p>');},
  {close:false,foot:a=>{const to=a.parent&&findPost(a.id)?.comments.find(m=>m.id===a.parent);return`${to?`<div class="rbar"><span><b>Replying to ${esc(to.who)}</b></span>${link('replyc','✕','')}</div>`:''}<div class="say"><input type="text" data-f="draft" aria-label="Add a comment" placeholder="Add a comment" value="${esc(a.draft||'')}" autocomplete="off"><button class="send" data-a="comment" data-x="${a.id}" aria-label="Send comment">➤</button></div>`;},
   bind(n,a){const i=n.querySelector('.say input');if(i)i.onkeydown=e=>{if(e.key==='Enter')act('comment',a.id);};}});

/* ---------- the ＋ tray, post types and the composer (ShareTray, PostTypeSheet, ComposerSheet) ---------- */
const MINE={faith:[['devotional','Today’s devotional','Morning by morning · excerpt and reading link','Devotional'],['shared','Sunday sermon notes','Note · Faith','Note']],learning:[['shared','Cell signalling','Lesson from a recording · 48 min','Lecture'],['shared','Amino acids','Study pack · 24 cards','Flashcards']],work:[['brief','Monday stand-up','Meeting · decisions and actions','Meeting brief'],['shared','Launch risks','Note · Work','Note']],general:[['shared','Saturday at the lake','Note with 6 photos','Note'],['shared','Sunday stew','Note · recipe','Note']]};
function openTray(){const c=me_();menu('Add to '+c.name,row_('compose','Write a post','any',c.space==='faith'?'A prayer, a testimony, a reflection':'An update, a question, good news')
  +'<span class="label">Share from MeetingMind</span>'+MINE[c.space].map(([,t,s],i)=>row_('give',t,i,s)).join('')+'<p class="soft center">Private and confidential notes are never offered here.</p>');}
function openTypes(){const c=me_();menu('New post',c.types.filter(t=>t!=='announcement'||isAdmin(c)).map(t=>row_('compose',TYPES[t][1],t,TYPES[t][0])).join(''));}
/* "the post type follows the words" (TypeSuggester) */
function suggest(c,a){const t=(a.body||'').toLowerCase(),rules=[['prayer',/pray for|please pray|need prayer/],['testimony',/god answered|thank god|testimony/],['decision',/we decided|agreed to|decision:/],['blocker',/blocked|waiting on|stuck on/],['task',/\bto do\b|action:|please (send|book|fix)/],['achievement',/i passed|we won|shipped/]];
  const hit=rules.find(([k,r])=>c.types.includes(k)&&k!==a.type&&r.test(t));return hit&&a.no!==hit[0]?hit[0]:null;}
function openCompose(x){const c=me_();let[type,extra]=String(x).split(':');if(type==='any')return openTypes();if(!c.types.includes(type))type=c.types[0];
  const d=c.draft&&c.draft.type===type?c.draft:{};const args={type,body:d.body||'',verse:d.verse||'',photos:d.photos||(extra==='photo'?1:0),pdf:d.pdf||extra==='pdf',tags:[...(d.tags||[])],list:[...(d.list||[])],more:false};
  go('compose',args);}
page('compose',a=>TYPES[a.type][1],a=>{const c=me_(),t=a.type,s=suggest(c,a),work=['task','decision','blocker'].includes(t),others=c.members.filter(m=>m.n!=='You');
  return`<p class="soft">To ${esc(c.name)}</p>
   <div id="sug">${s?`<div class="c draft row3"><span>Looks like a ${TYPES[s][0].toLowerCase()}</span>${link('switch','Switch',s)}${link('nosug','✕',s)}</div>`:''}</div>
   <textarea data-f="body" rows="5" aria-label="${esc(TYPES[t][2])}" placeholder="${esc(TYPES[t][2])}">${esc(a.body)}</textarea>
   ${t==='standup'?link('outline','Use the Done, Next, Blockers outline'):''}
   ${['devotional','study','prayer','testimony'].includes(t)&&c.space==='faith'?field('verse',a,'Scripture (optional)','Romans 8:28'):''}
   ${t==='prayer'?sw_('anon',a.anon,'Post anonymously','Nobody sees who asked, not even leaders.')+(c.prayerApproval?'<p class="soft">An admin reviews prayer requests before they appear.</p>':''):''}
   ${work?picks('assign',t==='decision'?'Decision owner':'Who',[['You','You'],...others.map(m=>[m.n,esc(m.n)])],a.who)+picks('due','When',[[0,'Today'],[1,'Tomorrow'],[3,'This week']],a.due)+picks('prio','Priority',['Low','Normal','High','Urgent'].map(v=>[v,v]),a.prio):''}
   ${t==='blocker'?field('blockedOn',a,'Blocked on','A person or a dependency'):''}
   <div class="wrap tools">${chip('addphoto',`🖼 Photo${a.photos?` ${a.photos}/4`:''}`,a.photos,'',a.photos>=4)}${chip('addpdf','PDF',a.pdf)}${chip('more','Tags and a shared list',a.more)}</div>
   ${a.photos?`<div class="photos">${Array.from({length:a.photos},(_,i)=>`<button class="ph${i%3}" data-a="dropphoto" data-x="" aria-label="Remove photo ${i+1}">✕</button>`).join('')}</div>`:''}
   ${a.more?picks('tag',`Tags · ${a.tags.length} of 4`,space(c).tags.map(v=>[v,'#'+v]),a.tags)+`<span class="label">Shared list · ${a.list.length} of 8</span>${a.list.map((v,i)=>`<div class="row3 li"><span>○ ${esc(v)}</span>${link('dropitem','Remove',i)}</div>`).join('')}<div class="say"><input type="text" data-f="item" aria-label="Add an item" placeholder="Add an item" value="${esc(a.item||'')}">${link('additem','Add')}</div>`:''}`;},
  {foot:a=>gold('publish',a.type==='prayer'&&me_().prayerApproval?'Send':'Post'),
   bind(n,a){const t=n.querySelector('textarea');t.oninput=()=>{a.body=t.value;const c=me_(),s=suggest(c,a);n.querySelector('#sug').innerHTML=s?`<div class="c draft row3"><span>Looks like a ${TYPES[s][0].toLowerCase()}</span>${link('switch','Switch',s)}${link('nosug','✕',s)}</div>`:'';};}});
/* closing a composer with words in it keeps them as a draft, as the app does */
SCREENS.compose.back=s=>{const c=me_(),a=s.args;if(a.body?.trim()){c.draft={type:a.type,body:a.body,verse:a.verse,photos:a.photos,pdf:a.pdf,tags:a.tags,list:a.list};save();toast('Draft saved');}return false;};
function arrive(id,msg){tour=null;const c=me_(),p=c.posts.find(p=>p.id===id);UI.closeAll(()=>{S_().filter='All';goTo('updates');paint();const S=S_();S.drop=id;S.dropT=T;burst([AT.updates[0],2,AT.updates[1]+.6]);say(msg||`It’s up${p&&c.space==='faith'?'. A new candle on the tree.':'.'}`,zTop(),2.5);});}
function publish(){const c=me_(),s=UI.top,a=s.args,body=(a.body||'').trim();if(!body&&!a.photos&&!a.pdf){toast('Write a few words first');return;}
  const p={id:uid(),who:a.anon?'Anonymous':'You',anon:!!a.anon,type:a.type,body,ago:'now',comments:[],updates:[],reactions:{},tags:a.tags,checklist:a.list.map(v=>[v,false]),verse:a.verse||undefined,photos:a.photos,share:a.pdf?{kind:'PDF',title:'notes.pdf',sub:'Attached file'}:undefined};
  if(a.who||a.due!=null||a.prio||a.blockedOn||a.type==='decision')p.meta={assignee:a.type==='decision'?undefined:a.who,owner:a.type==='decision'?a.who:undefined,dueIn:a.due,priority:a.prio,blockedOn:a.blockedOn,status:a.type==='decision'?'Proposed':undefined};
  c.draft=null;
  if(a.type==='prayer'&&c.prayerApproval){c.pending.push(p);save();UI.closeAll(()=>{goTo('updates');paint();toast(isAdmin(c)?'Waiting for approval. You can approve it here.':'Sent to your admins to approve.');});return;}
  if(a.replaces){const old=c.posts.find(x=>x.id===a.replaces);if(old)old.meta={...old.meta,status:'Replaced'};}
  c.posts.push(p);save();arrive(p.id);}

/* ---------- events (EventsSection): RSVP, what to bring, join link ---------- */
function openEvent(id){go('event',{id});}
page('event','Event',a=>{const c=me_(),e=c.events.find(e=>e.id===a.id);if(!e||e.cancelled)return'<p class="soft center">This event was cancelled.</p>';e.isNew=false;const going=e.going;
  return`<h2>${esc(e.title)}</h2><p><b>${when(e)}</b><br>${esc(e.where||'Online')}</p>${e.desc?`<p class="soft">${esc(e.desc)}</p>`:''}
   ${picks('rsvp','Are you coming?',[['going','Going'],['maybe','Maybe'],['no','Can’t']],e.rsvp)}
   <div class="wrap who">${going.map(n=>`<span>${face(c,n,34)}<small>${esc(n)}</small></span>`).join('')}</div>
   ${e.bring.length?`<span class="label">${c.space==='work'?'Checklist':'What to bring'}</span>${e.bring.map(([t,w],i)=>`<div class="item"><span class="grow"><b>${esc(t)}</b><small>${w==='You'?'You’re bringing this':w?esc(w)+' is bringing it':'Nobody yet'}</small></span>${w&&w!=='You'?'':chip('bring',w?'Release':'I’ll bring it',w,e.id+':'+i)}</div>`).join('')}`:''}
   <div class="wrap">${e.url?chip('copy','Copy join link',0,e.url):''}${chip('calendar','Add to calendar',0)}${canModerate(c)?link('cancelevent','Cancel event',e.id):''}</div>`;});
const EVENT_TEMPLATES={faith:['Prayer Night','Bible Study','Service','Breakfast'],learning:['Study Jam','Mock Exam Prep','Paper Review','Workshop'],work:['Weekly Standup','Sprint Review','Team Sync','Client review'],general:['Monthly Hangout','Community Call','Breakfast','Game night']};
function openNewEvent(){go('newevent',{days:2,time:'18:00',list:[]});}
page('newevent','New event',a=>picks('template','Templates',EVENT_TEMPLATES[me_().space].map(v=>[v,v]),a.title)+field('title',a,'Title','Name it')+picks('day','When',[[1,'Tomorrow'],[2,'In 2 days'],[4,'In 4 days'],[7,'Next week']],a.days)+field('time',a,'Time','18:00')+field('where',a,'Where (optional)','214 Maple St')+field('url',a,'Online link (optional)','meet.example/room')+field('desc',a,'Details (optional)','',3)
  +field('bring',a,me_().space==='work'?'Checklist, separated by commas':'What to bring, separated by commas','Snacks, past papers'),{foot:()=>gold('makeevent','Save event')});

/* ---------- search in this circle (CircleSearchSheet) ---------- */
function openSearch(){go('search',{q:'',cat:'All'});}
function hits(a){const c=me_(),q=(a.q||'').trim().toLowerCase(),cat=a.cat;if(!q&&cat==='All')return'<p class="soft center">Posts, messages, tasks and media in this circle.</p>';
  const posts=cat==='Messages'?[]:c.posts.filter(p=>(cat!=='Tasks'||p.type==='task')&&(cat!=='Media'||p.photos||p.share)&&(p.body+' '+who(p)+' '+p.tags.join(' ')+' '+(p.share?.title||'')).toLowerCase().includes(q));
  const msgs=['Posts','Tasks'].includes(cat)?[]:c.chat.filter(m=>!m.gone&&(cat!=='Media'||['photo','video','voice','file'].includes(m.kind))&&(quoteOf(m)+' '+m.who).toLowerCase().includes(q));
  return(posts.map(p=>row_('thread',esc(p.body||p.share?.title||''),p.id,`${TYPES[p.type][0]} · ${esc(who(p))}`)).join('')+msgs.map(m=>row_('jumpchat',esc(quoteOf(m)),m.id,`Chat · ${esc(m.who)}`)).join(''))||'<p class="soft center">Nothing found.</p>';}
page('search',()=>'Search in '+me_().name,a=>`<input type="text" data-f="q" aria-label="Search in circle" placeholder="Type keyword, person, or topic…" value="${esc(a.q)}" autocomplete="off"><div class="wrap">${['All','Posts','Messages','Tasks','Media'].map(v=>chip('cat',v,a.cat===v,v)).join('')}</div><div id="hits">${hits(a)}</div>`,
  {bind(n,a){const i=n.querySelector('input');i.oninput=()=>{a.q=i.value;n.querySelector('#hits').innerHTML=hits(a);};}});
page('media','Photos and files',()=>{const c=me_(),l=c.posts.filter(p=>p.photos||p.share);return l.length?`<div class="grid">${l.map(p=>`<button data-a="thread" data-x="${p.id}">${p.photos?'<i class="ph0"></i>':'<i class="doc">📄</i>'}<small>${esc(p.share?.title||p.body.slice(0,30))}</small></button>`).join('')}</div>`:'<p class="soft center">Nothing shared yet.</p>';});

/* ---------- chat: poll, card, celebration and prayer chain (FunCards) ---------- */
function openPoll(){go('poll',{q:'',o0:'',o1:'',n:2});}
page('poll','Start a poll',a=>(me_().space==='work'?picks('preset','Templates',[['time','Meeting time'],['go','Go / No-Go']]):'')+field('q',a,'Question',space(me_()).poll)
  +Array.from({length:a.n},(_,i)=>`<div class="row3">${a.quiz?`<button class="tick" data-a="right" data-x="${i}" aria-pressed="${a.right===i}" aria-label="Mark option ${i+1} as correct">✓</button>`:''}<input type="text" data-f="o${i}" aria-label="Option ${i+1}" placeholder="Option ${i+1}" value="${esc(a['o'+i]||'')}"></div>`).join('')
  +(a.n<6?link('addopt','Add an option'):'')+sw_('quiz',a.quiz,'Quiz poll (mark the correct answer)','Shows who got it after voting')+(a.quiz?field('why',a,'Explanation (shown after voting)','Why this is correct'):'')+sw_('multi',a.multi,'Allow more than one choice',''),{foot:()=>gold('postpoll','Post poll')});
const STYLES=['dawn','stone','gold','night'];
function openCard(){go('card',{style:'dawn',text:''});}
page('card','Share a card',a=>`<div class="vcard big ${a.style}" id="prev"><p>${esc(a.text||(me_().space==='faith'?'Be still, and know that I am God.':'Small steps every day lead to big results.'))}</p><small>${esc(a.source||'')}</small></div>${picks('style','Background',STYLES.map(v=>[v,v[0].toUpperCase()+v.slice(1)]),a.style)}${field('text',a,'Words on the card','Type a thought, win, or takeaway…',3)}${field('source',a,'Verse or source (optional)','e.g. Psalm 23:1')}`,
  {foot:()=>gold('postcard','Send to chat'),bind(n,a){n.querySelectorAll('[data-f]').forEach(i=>i.oninput=()=>{a[i.dataset.f]=i.value;n.querySelector('#prev p').textContent=a.text||'…';n.querySelector('#prev small').textContent=a.source||'';});}});
function openCelebrate(){menu('Celebrate',Object.entries(CELEBRATE).map(([k,v])=>row_('celebrate',v[0],k,'Tell the circle something good. Zuri will cheer.')).join(''));}
function openChain(about){go('chain',{about:about||''});}
page('chain','Start a prayer chain',a=>`<p class="soft">For the next 24 hours, members each take an hour to pray, so the request is covered around the clock.</p>${field('about',a,'What are we praying for?','Mum’s operation on Friday',3)}`,{foot:()=>gold('startchain','Start chain')});

/* ---------- messages ---------- */
function pushMsg(o){const c=me_(),m={id:uid(),who:'You',text:'',kind:'text',ago:'now',reactions:{},seen:0,...o};c.chat.push(m);newFrom=null;save();
  if(focus!=='chat'){tour=null;goTo('chat');}mode=m.kind==='chain'?'tall':mode;paint();return m;}
const REPLIES={faith:['Amen.','I’m in. See you then.','Praying with you.'],learning:['Good shout.','Same question here.','I’ll bring my notes.'],work:['On it.','Sounds good.','I’ll pick that up.'],general:['Love it!','Count me in.','Ha!']};
function answer(m){const c=me_(),others=c.members.filter(x=>x.n!=='You'),p=others[Math.floor(Math.random()*others.length)],id=c.id;if(!p)return;
  const step=(ms,fn)=>setTimeout(()=>{if(here===id&&circle(id)===c){fn();if(focus==='chat'&&!UI.stack.length)paint();}},ms);
  step(900,()=>{S_().typing=p.n;m.seen=others.length;});
  step(2600,()=>{S_().typing=null;const L=REPLIES[c.space];c.chat.push({id:uid(),who:p.n,text:L[c.chat.length%L.length],kind:'text',ago:'now',reactions:{}});if(focus!=='chat')c.unreadChat++;save();beep(620,.12);});}
function send(){const c=me_(),v=(c.chatDraft||'').trim();if(!v)return;c.chatDraft='';
  if(editMsg){const m=c.chat.find(m=>m.id===editMsg);if(m){m.text=v;m.edited=true;}editMsg=null;save();paint();return;}
  const m=pushMsg({text:v,reply:replyTo||undefined});replyTo=null;paint();answer(m);}
function msgMenu(id){const c=me_(),m=c.chat.find(m=>m.id===id);if(!m||m.gone)return;const mine=m.who==='You',plain=m.kind==='text';
  menu('',`<div class="emo">${space(c).emoji.map(e=>`<button data-a="mreact" data-x="${id}:${e}" aria-pressed="${m.mine===e}">${e}</button>`).join('')}</div>`
   +row_('reply','Reply',id)+(m.text?row_('copy','Copy text',m.text):'')+(mine&&plain?row_('editm','Edit',id):'')+(plain?row_('forward','Forward',id):'')
   +(c.space==='work'&&m.text?row_('promote','Create action item',id,'Turns this message into a post in Updates')+row_('promoted','Record as a decision',id):'')
   +(isAdmin(c)?row_('pinmsg',c.pinnedMsg===id?'Unpin':'Pin to the top',id):'')+(mine||canModerate(c)?row_('delm','Delete',id,'',1):'')+(mine?'':row_('report','Report','',' ',1)));}

/* ---------- post menu ---------- */
function postMenu(id){const c=me_(),p=findPost(id),mine=p.who==='You';
  let h=(p.body?row_('copy','Copy text',p.body):'')+row_('sharepost','Share post',id);
  if(mine&&p.type==='prayer'&&!p.resolved)h+=row_('updatepost','Post an update',id)+row_('answered','Mark answered',id);
  if(p.type==='decision'){if(p.meta?.status!=='Confirmed')h+=row_('status','Mark confirmed',id+':Confirmed');if(p.meta?.status!=='Proposed')h+=row_('status','Mark as proposed',id+':Proposed');h+=row_('replace','Replace with a new decision',id);}
  if(isAdmin(c))h+=row_('pin',c.pinned===id?'Unpin':'Pin to top',id);
  if(p.type==='prayer'&&c.space==='faith')h+=row_('chainfor','Start a prayer chain',id);
  if(mine)h+=row_('editpost','Edit',id);if(mine||canModerate(c))h+=row_('delpost','Delete',id,'',1);if(!mine)h+=row_('report','Report','','',1);
  menu('',h);}
page('text',a=>a.title,a=>field('v',a,a.label,'',4),{foot:a=>gold('savetext',a.cta)});

/* ---------- people ---------- */
function openMember(n){const c=me_(),m=member(c,n);if(!m)return;const posts=c.posts.filter(p=>p.who===n&&!p.anon).length;
  menu('',`<div class="center">${face(c,n,72)}<h2>${esc(n)}</h2><p class="soft">${esc([m.title,m.role,'Member since '+m.joined,plural(posts,'post')].filter(Boolean).join(' · '))}</p></div>`
   +(n==='You'?row_('tab','See everyone','people'):row_('mention2','Message in chat',n)+row_('wave','Wave',n)+(canModerate(c)?row_('membermenu','Manage',n):'')));}
function memberMenu(n){const c=me_(),m=member(c,n),admin=isAdmin(c);
  menu(n,(admin?row_('settitle','Set title',n)+['admin','moderator','member'].filter(r=>r!==m.role).map(r=>row_('role',r==='member'?'Make a regular member':'Make '+r,n+':'+r)).join('')+(myself(c).role==='owner'?row_('role','Make owner',n+':owner'):''):'')
   +(c.space==='work'&&admin?row_('external',m.external?'Not external':'Mark as external',n):'')+(m.role==='owner'?'':row_('remove','Remove from circle',n,'They stop seeing new posts.',1)));}

/* ---------- circle menu, settings and notifications ---------- */
function circleMenu(){const c=me_();menu(c.name,row_('notify','Notifications and daily rhythm')+row_('media','Photos and files')+(c.space==='work'?row_('ledger','Decision ledger'):'')+row_('search','Search in circle')+row_('settings','Settings')+row_('comfort','Comfort and sound','','For this preview'));}
function openSettings(){const c=me_();go('settings',{name:c.name,vocab:c.vocab,description:c.description,guidelines:c.guidelines});}
page('settings','Settings',a=>{const c=me_(),ad=isAdmin(c),all=[...new Set(SPACES[c.space].templates.flatMap(t=>t[3]))];
  return(ad?field('name',a,'Name',c.name)+field('vocab',a,'What your group is called',c.vocab)+field('description',a,'About this circle (optional)','',3)+field('guidelines',a,'Community guidelines','Be kind. What’s shared here stays here.',3)
   +picks('stype','What members can share',all.map(t=>[t,TYPES[t][0]]),c.types)
   +picks('who','Who can invite',[['admins','Only admins'],['members','Every member']],c.whoCanInvite)+(c.space==='faith'?sw_('flag',c.prayerApproval,'Approve prayer requests before posting','Anonymous requests stay anonymous to admins too.','prayerApproval'):'')+sw_('flag',c.joinApproval,'Admins let new people in','When on, people wait until an admin approves them.','joinApproval')
   +picks('sreact','Reactions',space(c).reactions.map(k=>[k,REACT[k][0]+' '+REACT[k][1]]),c.reactions)
   :`<p class="soft">Only admins can change these. You can still mute or leave.</p>${c.guidelines?`<div class="c">${esc(c.guidelines)}</div>`:''}`)
   +`<span class="label">For you</span>${sw_('flag',c.level==='none','Mute this circle',`No notifications from ${esc(c.name)}.`,'mute')}<div class="wrap">${link('leave','Leave this '+esc(c.vocab.toLowerCase()))}</div>`;},
  {foot:()=>isAdmin(me_())?gold('savesettings','Save changes'):''});
const LEVELS=[['all','Everything','New posts, messages, events and reminders'],['mentions','Nothing, except mentions and replies to you','You’ll still hear announcements'],['none','Nothing from this circle','Counts and dots still show what’s new']];
function openNotify(){go('notify',{});}
page('notify',()=>'Notifications from '+me_().name,()=>{const c=me_();return`<span class="label">What reaches you</span>${LEVELS.map(([k,t,l])=>`<button class="opt${c.level===k?' right':''}" data-a="level" data-x="${k}" aria-pressed="${c.level===k}">${t}<em>${l}</em></button>`).join('')}
  ${picks('rhythm','Daily rhythm',[['off','Off'],['am','Morning, 7:00'],['mid','Midday, 12:30'],['pm','Evening, 7:00']],c.rhythm)}<p class="soft">${c.space==='work'?'One quiet nudge a day to look at the board. Nothing is counted.':'One quiet invitation a day to spend a moment here. Nothing is counted, and missing a day is fine.'}</p>`;});
function openAllNotify(){go('allnotify',{});}
page('allnotify','Circles notifications',()=>sw_('pref',ST.allOn,'All circles','Everything you get from Circles','allOn')+sw_('pref',ST.quiet,'Quiet hours','Pause Circles notifications overnight, 22:00 to 07:00.','quiet')+sw_('pref',ST.hideWords,'Hide names and words','Notifications say only that there is something new, and the circle’s name.','hideWords')+sw_('pref',ST.mentions,'Mentions and replies still reach me','Even in a muted circle.','mentions')
  +'<span class="label">Each circle</span>'+ST.circles.map(c=>row_('notifyfor',esc(c.name),c.id,LEVELS.find(l=>l[0]===c.level)[1])).join(''));

/* ---------- invite, create (Blueprint, Identity, Feed & Privacy) and join ---------- */
function openInvite(){go('invite',{});}
page('invite','Invite people',a=>{const c=me_();return`<p class="soft">Only people with the code can join. Circles are stored on MeetingMind’s servers, not end-to-end encrypted.</p><h2 class="center code">${esc(c.code)}</h2><div class="wrap">${chip('copy','Copy the code',0,c.code)}${chip('copy','Copy message',0,`Join ${c.name} on MeetingMind with code ${c.code}`)}</div><span class="label">By email</span>${a.sent?`<p class="ans">Invite created for ${esc(a.sent)}. (Sample: nothing is sent.)</p>`:`<input type="text" data-f="email" aria-label="Email address" placeholder="Email address" value="${esc(a.email||'')}">${chip('email','Send email invite',0)}`}`;});
function openCreate(){go('create',{step:1,sp:'faith',tpl:0,name:'',about:'',label:'',approve:true,join:false,inv:'admins'});}
page('create',a=>`New circle · ${['Blueprint','Identity','Feed & Privacy'][a.step-1]}`,a=>{const s=SPACES[a.sp],t=s.templates[a.tpl];
  const steps=`<div class="steps2">${[1,2,3].map(i=>`<i class="${i<=a.step?'on':''}"></i>`).join('')}</div>`;
  if(a.step===1)return steps+picks('csp','What kind',Object.entries(SPACES).map(([k,v])=>[k,v.icon+' '+v.tab]),a.sp)+`<p class="soft">Your island: ${s.world}.</p><span class="label">Select template</span>`+s.templates.map((t,i)=>`<button class="opt${a.tpl===i?' right':''}" data-a="tpl" data-x="${i}" aria-pressed="${a.tpl===i}">${t[1]}<em>${t[2]}</em></button>`).join('');
  if(a.step===2)return steps+field('name',a,'Circle name',{faith:'e.g. Tuesday Night Cell',learning:'e.g. Organic Chem 201',work:'e.g. Q4 Launch',general:'e.g. Sunday Book Club'}[a.sp])+field('about',a,'Purpose (optional)','What brings this group together',3)+field('label',a,'What members call this group',t[4]);
  return steps+picks('ctype','What members can share',[...new Set(s.templates.flatMap(t=>t[3]))].map(x=>[x,TYPES[x][0]]),a.types)+picks('cinv','Who can invite new people',[['admins','Only admins'],['members','Every member']],a.inv)+(a.sp==='faith'?sw_('cflag',a.approve,'Admins approve prayer requests first','Anonymous requests stay anonymous to admins too.','approve'):'')+sw_('cflag',a.join,'Approval required','Approve new members before entry','join');},
  {foot:a=>`${a.step>1?'<button class="b" data-a="cback" data-x="">Back</button>':''}<button class="b gold grow" data-a="cnext" data-x="">${a.step<3?'Next':'Create '+SPACES[a.sp].tab.toLowerCase()+' circle'}</button>`});
function addCircle(o){const id=uid();ST.circles.push(circle_({id,code:id.slice(-4).toUpperCase()+'-'+id.slice(-6,-4).toUpperCase(),members:[person_('You','owner')],posts:[],chat:[],events:[],...o}));save();return id;}
function openJoin(){go('join',{});}
page('join','Join a circle',a=>`<p class="soft">Paste the code, the link, or the whole message you were sent.</p><textarea data-f="code" rows="2" aria-label="Invite code or message" placeholder="GRACE-7K2Q">${esc(a.code||'')}</textarea>${a.seen?`<div class="c"><h3>🕊️ Sunday choir</h3><p class="soft">Faith · 14 members · Invited by Grace (sample preview)</p></div>`:''}`,{foot:a=>a.seen?gold('joinnow','Join'):gold('preview','See the circle first')});
function openComfort(){go('comfort',{});}
page('comfort','Comfort and sound',()=>sw_('comf',calm,'Calm movement','No swooping camera, hopping or floating emoji','calm')+sw_('comf',ST.zoom>1,'Bigger text','Cards and pages','big')+sw_('comf',soundOn,'Sound','Little chimes','sound')+`<div class="wrap">${link('reset','Start the sample again')}</div>`);
const comfort=()=>{stage.classList.toggle('calm',calm);stage.style.setProperty('--zoom',ST.zoom);};

/* ---------- what every button does ---------- */
const react=(p,k)=>{if(p.my)p.reactions[p.my]=Math.max(0,(p.reactions[p.my]||1)-1);if(p.my===k)p.my=null;else{p.my=k;p.reactions[k]=(p.reactions[k]||0)+1;float(REACT[k][0]);beep(760,.12);if(scene==='circle')zuri.sq.v+=4;}};
const evOf=id=>me_().events.find(e=>e.id===id);
const toggleIn=(l,v,max=99)=>{const i=l.indexOf(v);if(i<0){if(l.length<max)l.push(v);}else l.splice(i,1);};
const top_=()=>UI.top.args;
function tourStep(){const it=tour.list[tour.i];if(!it){look('home');burst(zTop());return;}
  look(it.event?'gather':'updates');S_().focus=it.event?'gather':'updates';if(it.post){const S=S_();S.filter='All';S.drop=it.post;S.dropT=T;}chime();}
const ACT={
  grab(){if(performance.now()-pulled<300)return;mode=mode==='half'?'tall':'half';},
  tab(s){shut();tour=null;goTo(s);},
  enter(id){travel(id);},space(t){mapSpace=t;},
  tour(){const list=catchUp(me_());if(!list.length)return;mode='half';tour={list,i:0};focus='home';tourStep();},
  tournext(){tour.i++;tourStep();},tourback(){tour.i--;tourStep();},
  tourdone(){me_().posts.forEach(p=>p.isNew=false);save();tour=null;goTo('home');say('You’re caught up.',zTop(),2.5);},
  filter(f){S_().filter=f;},prayers(){goTo('updates');S_().filter='Prayer';},ledger(){shut();tour=null;goTo('updates');S_().filter='Decisions';},
  compose(x){openCompose(x);},resume(){openCompose(me_().draft.type);},discard(){me_().draft=null;save();},
  pray(id){const p=findPost(id);if(!p||p.prayed)return;p.prayed=true;p.praying=(p.praying||0)+1;save();float('🙏',5);burst([AT.care[0],1.2,AT.care[1]],'#ffb45e');say(p.anon?'Your candle is lit. They’ll know someone is praying.':`Your candle is lit for ${p.who}.`,zTop(),2.6);},
  quick(x){const[id,k]=x.split(':');react(findPost(id),k);save();},
  reactopen(id){reactOpen=reactOpen===id?null:id;},
  react(x){const[id,k]=x.split(':');react(findPost(id),k);reactOpen=null;save();},
  resolve(id){const p=findPost(id);p.resolved=true;save();float('✅',5);burst([AT.care[0],1,AT.care[1]],'#7fce8f');toast('Done. Nice work.');},
  take(id){const p=findPost(id);p.meta={...p.meta,assignee:'You'};save();float('🙌',4);toast('It’s yours.');},
  tick(x){const[id,i]=x.split(':'),p=findPost(id);p.checklist[i][1]=!p.checklist[i][1];if(p.checklist[i][1]){float('✓',3);beep(700,.1);}save();},
  keep(id){const s=findPost(id).share;s.kept=!s.kept;if(s.kept){float('📚',4);toast('In your Library. Yours even if they take it back.');}save();},
  save(id){const p=findPost(id);p.saved=!p.saved;save();toast(p.saved?'Saved':'Removed from Saved');},
  testimony(id){const p=findPost(id);openCompose('testimony');if(UI.top?.name==='compose'){top_().body=`God answered. ${p.body}`;UI.paint(UI.top);}},
  thread(id){if(UI.stack.length&&UI.top.name==='thread'&&UI.top.args.id===id)return;openThread(id);},
  comment(id){const a=top_(),v=(a.draft||'').trim();if(!v)return;findPost(id).comments.push({id:uid(),who:'You',text:v,parent:a.parent});a.draft='';a.parent=null;save();float('💬',2);},
  replyc(id){top_().parent=id||null;},delc(x){const[pid_,cid]=x.split(':'),p=findPost(pid_);p.comments=p.comments.filter(m=>m.id!==cid&&m.parent!==cid);save();},
  postmenu(id){postMenu(id);},
  sharepost(id){const p=findPost(id);shut();navigator.clipboard?.writeText(`${me_().name} · ${TYPES[p.type][0]}\n${p.body}`).then(()=>toast('Copied, ready to share'),()=>toast('Sharing opens your phone’s share sheet'));},
  updatepost(id){go('text',{title:'Post an update',label:'What’s new?',cta:'Post update',v:'',kind:'update',id});},
  editpost(id){go('text',{title:'Edit post',label:'Your post',cta:'Save',v:findPost(id).body,kind:'edit',id});},
  savetext(){const a=top_(),c=me_(),v=(a.v||'').trim();if(!v)return;if(a.kind==='update')findPost(a.id).updates.push(v);if(a.kind==='edit'){const p=findPost(a.id);p.body=v;p.edited=true;}if(a.kind==='title')member(c,a.id).title=v;save();close_();},
  answered(id){shut();const p=findPost(id);p.resolved=true;save();float('🎉',12);burst([AT.updates[0],2.2,AT.updates[1]],'#ffd15c');say('Answered! Share it as a testimony?',zTop(),3);},
  status(x){const[id,v]=x.split(':');shut();findPost(id).meta={...findPost(id).meta,status:v};save();},
  replace(id){openCompose('decision');top_().replaces=id;},
  pin(id){shut();const c=me_();c.pinned=c.pinned===id?null:id;save();},
  chainfor(id){openChain(findPost(id).body);},
  delpost(id){menu('Remove this post?',`<p class="soft">It disappears for everyone in the circle.</p>${row_('delpost2','Remove',id,'',1)}${row_('back','Keep')}`);},
  delpost2(id){shut();const c=me_();c.posts=c.posts.filter(p=>p.id!==id);if(UI.top?.name==='thread')close_();save();},
  back(){UI.back();},report(){shut();toast('Reported. The admins will take a look.');},
  approve(id){const c=me_(),p=c.pending.find(p=>p.id===id);c.pending=c.pending.filter(x=>x!==p);p.ago='now';c.posts.push(p);save();const S=S_();S.drop=p.id;S.dropT=T;toast('Shared with the circle.');burst([AT.updates[0],2,AT.updates[1]]);},
  reject(id){const c=me_();c.pending=c.pending.filter(p=>p.id!==id);save();toast('Not shared.');},
  give(i){const c=me_(),[type,title,sub,kind_]=MINE[c.space][i],id=uid();c.posts.push({id,who:'You',type:type==='devotional'||type==='brief'?type:'shared',body:type==='devotional'?'Today’s devotional. Read it when you have a quiet minute.':type==='brief'?'Monday stand-up: decisions and actions from the meeting.':'',ago:'now',comments:[],updates:[],reactions:{},tags:[],checklist:[],share:{kind:kind_,title,sub}});save();arrive(id,'Shared. They can keep a copy.');},
  switch(t){const a=top_();a.type=t;},nosug(t){top_().no=t;},outline(){top_().body='Done:\n- \n\nNext:\n- \n\nBlockers:\n- None';},
  anon(){top_().anon=!top_().anon;},assign(v){top_().who=v;},due(v){top_().due=+v;},prio(v){top_().prio=v;},
  addphoto(){top_().photos=Math.min(4,top_().photos+1);},dropphoto(){top_().photos--;},addpdf(){top_().pdf=!top_().pdf;},more(){top_().more=!top_().more;},
  tag(v){toggleIn(top_().tags,v,4);},additem(){const a=top_(),v=(a.item||'').trim();if(v&&a.list.length<8){a.list.push(v);a.item='';}},dropitem(i){top_().list.splice(+i,1);},
  publish(){publish();},
  event(id){openEvent(id);},newevent(){shut();openNewEvent();},
  rsvp(v){const a=top_(),e=evOf(a.id),i=e.going.indexOf('You');e.rsvp=v;if(v==='going'){if(i<0)e.going.push('You');float('🎉',6);burst([AT.gather[0],1.4,AT.gather[1]+1],'#7fce8f');toast('You’re going. The others can see.');}else if(i>=0)e.going.splice(i,1);save();},
  bring(x){const[id,i]=x.split(':'),b=evOf(id).bring[i];b[1]=b[1]?null:'You';if(b[1]){float('🧺',4);beep(700,.12);}save();},
  calendar(){toast('Opens your calendar with the event filled in');},
  cancelevent(id){menu('Cancel this event?',`<p class="soft">Everyone in the circle will see it as cancelled.</p>${row_('cancel2','Cancel event',id,'',1)}${row_('back','Keep it')}`);},
  cancel2(id){shut();evOf(id).cancelled=true;save();},
  template(v){top_().title=v;},day(v){top_().days=+v;},
  makeevent(){const c=me_(),a=top_();if(!(a.title||'').trim()){toast('Give it a name');return;}c.events.push({id:uid(),title:a.title.trim(),days:a.days,time:(a.time||'18:00').trim(),where:(a.where||'').trim(),url:(a.url||'').trim()||undefined,desc:(a.desc||'').trim(),going:['You'],rsvp:'going',bring:(a.bring||'').split(',').map(x=>x.trim()).filter(Boolean).slice(0,20).map(x=>[x,null])});save();UI.closeAll(()=>{goTo('home');paint();burst([AT.gather[0],2.5,AT.gather[1]]);scrollSec('gather');});},
  search(){openSearch();},cat(v){top_().cat=v;},media(){go('media',{});},
  jumpchat(id){UI.closeAll(()=>{goTo('chat');mode='tall';paint();ACT.jump(id);});},
  jump(id){const e=$('panel').querySelector(`[data-m="${id}"]`);if(e){e.scrollIntoView({block:'center'});e.classList.add('flash');}else toast('That message isn’t in the chat any more.');},
  attach(){const c=me_();menu('Share to the chat',`<div class="grid tiles2">${[['photo','🖼','Photo'],['video','🎬','Video'],['file','📄','PDF'],['poll','📊','Poll'],['card','🎴','Card'],['celebrate','🎉','Celebrate'],...(c.space==='faith'?[['chain','🕯','Prayer chain']]:[])].map(([k,e,l])=>`<button data-a="add" data-x="${k}"><i>${e}</i><small>${l}</small></button>`).join('')}</div>`);},
  add(k){if(k==='poll')return openPoll();if(k==='card')return openCard();if(k==='celebrate')return openCelebrate();if(k==='chain')return openChain();shut();answer(pushMsg({kind:k}));},
  record(){recording=true;},recstop(v){recording=false;if(+v)answer(pushMsg({kind:'voice',secs:4}));},
  send(){send();},mention(n){const c=me_();c.chatDraft=c.chatDraft.replace(/@\w*$/,'@'+n+' ');},
  mention2(n){shut();tour=null;goTo('chat');me_().chatDraft=`@${n} `;},
  msgmenu(id){msgMenu(id);},
  mreact(x){const[id,e]=x.split(':'),m=me_().chat.find(m=>m.id===id);if(UI.top?.name==='menu')shut();if(m.mine)m.reactions[m.mine]--;if(m.mine===e)m.mine=null;else{m.mine=e;m.reactions[e]=(m.reactions[e]||0)+1;float(e);beep(760,.12);}save();},
  reply(id){shut();replyTo=id;editMsg=null;},cancelreply(){replyTo=null;},
  editm(id){shut();editMsg=id;replyTo=null;me_().chatDraft=me_().chat.find(m=>m.id===id).text;},canceledit(){editMsg=null;me_().chatDraft='';},
  copy(t){navigator.clipboard?.writeText(t).then(()=>toast('Copied'),()=>toast('Select the text to copy it'));if(UI.top?.name==='menu')shut();},
  forward(id){const m=me_().chat.find(m=>m.id===id);menu('Forward to…',ST.circles.filter(c=>c.id!==here).map(c=>row_('forwardto',esc(c.name),c.id+':'+m.id)).join(''));},
  forwardto(x){const[cid,id]=x.split(':'),m=me_().chat.find(m=>m.id===id);shut();circle(cid).chat.push({id:uid(),who:'You',text:m.text,kind:'text',ago:'now',reactions:{},forwarded:true});save();toast('Forwarded to '+circle(cid).name);},
  promote(id){const m=me_().chat.find(m=>m.id===id);openCompose('task');top_().body=m.text;UI.paint(UI.top);},
  promoted(id){const m=me_().chat.find(m=>m.id===id);openCompose('decision');top_().body=m.text;UI.paint(UI.top);},
  pinmsg(id){shut();const c=me_();c.pinnedMsg=c.pinnedMsg===id?null:id;save();toast(c.pinnedMsg?'Pinned to the top of the chat.':'Unpinned.');},unpinmsg(){me_().pinnedMsg=null;save();},
  delm(id){shut();const m=me_().chat.find(m=>m.id===id);m.gone=true;m.reactions={};save();},
  preset(k){const a=top_();Object.assign(a,k==='time'?{q:'Preferred meeting time?',o0:'Tomorrow 10:00 AM',o1:'Tomorrow 2:00 PM',o2:'Tomorrow 4:30 PM',n:3}:{q:'Release Go / No-Go',o0:'Ship (Go)',o1:'Hold (No-Go)',o2:'Needs review',n:3});},
  addopt(){top_().n++;},quiz(){const a=top_();a.quiz=!a.quiz;if(a.quiz){a.right??=0;a.multi=false;}},right(i){top_().right=+i;},multi(){const a=top_();a.multi=!a.multi;if(a.multi)a.quiz=false;},
  postpoll(){const a=top_(),o=Array.from({length:a.n},(_,i)=>(a['o'+i]||'').trim());const set=o.filter(Boolean);if(!(a.q||'').trim()||new Set(set).size<2){toast('Add a question and at least two different options.');return;}
    const poll={q:a.q.trim(),o:set,votes:set.map(()=>0),multi:a.multi,quiz:a.quiz?Math.max(0,set.indexOf(o[a.right])):undefined,why:a.quiz?a.why:undefined};UI.closeAll(()=>pushMsg({kind:'poll',poll}));},
  vote(x){const[id,i]=x.split(':'),p=me_().chat.find(m=>m.id===id).poll,n=+i;if(p.multi){p.mine??=[];if(p.mine.includes(n)){p.mine=p.mine.filter(v=>v!==n);p.votes[n]--;}else{p.mine.push(n);p.votes[n]++;}}else{if(p.mine!=null)return;p.mine=n;p.votes[n]++;}
    if(p.quiz!=null){if(n===p.quiz){float('🎯',9);chime();say('Right!',zTop(),2);zuri.sq.v+=8;}else say('Not quite. Here is why.',zTop(),2);}else beep(700,.12);save();},
  closepoll(id){me_().chat.find(m=>m.id===id).poll.closed=true;save();toast('Poll closed.');},
  style(v){top_().style=v;},postcard(){const a=top_(),text=(a.text||'').trim();if(!text){toast('Add the words first');return;}UI.closeAll(()=>answer(pushMsg({kind:'card',text,style:a.style,source:a.source})));},
  celebrate(k){shut();const c=me_();pushMsg({kind:'celebrate',what:k,note:''});float('🎉',16);burst([AT.chat[0],2,AT.chat[1]],'#ffd15c');zuri.wave=3;say('Yes! This calls for a dance.',zTop(),3);for(let i=1;i<4;i++)setTimeout(()=>{if(here===c.id){zuri.sq.v+=9;burst([AT.chat[0]+(i-2),2,AT.chat[1]],['#ff6f61','#7fce8f','#c9b0ff'][i-1]);}},i*350);},
  startchain(){const about=(top_().about||'').trim();if(!about){toast('Say what you are praying for');return;}UI.closeAll(()=>{pushMsg({kind:'chain',chain:{about,slots:{}}});toast('Prayer chain started.');});},
  hour(x){const[id,h]=x.split(':'),s=me_().chat.find(m=>m.id===id).chain.slots;if(s[h]&&s[h]!=='You')return;if(s[h])delete s[h];else{s[h]='You';float('🕯',5);burst([AT.chat[0],1,AT.chat[1]],'#ffb45e');toast(`Hour ${String(h).padStart(2,'0')}:00 is yours.`);}save();},
  member(n){openMember(n);},membermenu(n){memberMenu(n);},
  wave(n){if(UI.top?.name==='menu')shut();const S=S_();S.waved=n;zuri.wave=2;float('👋',3);say(`You waved at ${n}.`,zTop(),2);beep(700,.2);setTimeout(()=>{if(S.waved===n)S.waved=null;},2200);},
  role(x){const[n,r]=x.split(':'),c=me_();shut();if(r==='owner')myself(c).role='admin';member(c,n).role=r;save();},
  settitle(n){go('text',{title:'Title for '+n,label:'Pastor, Treasurer, Youth lead…',cta:'Save',v:member(me_(),n).title||'',kind:'title',id:n});},
  external(n){shut();const m=member(me_(),n);m.external=!m.external;save();},
  remove(n){menu(`Remove ${n}?`,`<p class="soft">They leave the circle and stop seeing new posts. They can join again with a new invite.</p>${row_('remove2','Remove',n,'',1)}${row_('back','Keep')}`);},
  remove2(n){shut();const c=me_();c.members=c.members.filter(m=>m.n!==n);save();toast(`${n} was removed.`);},
  letin(n){const c=me_();c.requests=c.requests.filter(x=>x!==n);c.members.push(person_(n,'member',{joined:'today'}));save();float('👋',6);burst([0,1.5,AT.people[1]],'#8fd0ff');S_().waved=n;say(`Welcome, ${n}!`,zTop(),2.5);},
  decline(n){const c=me_();c.requests=c.requests.filter(x=>x!==n);save();},
  invite(){openInvite();},email(){const a=top_();if(!/.+@.+\..+/.test(a.email||'')){toast('Enter an email address');return;}a.sent=a.email;},
  notify(){openNotify();},level(k){me_().level=k;save();},rhythm(v){me_().rhythm=v;save();},
  notifyfor(id){shut();UI.closeAll(()=>{travel(id);setTimeout(openNotify,calm?80:900);});},
  pref(k){ST[k]=!ST[k];save();},
  settings(){openSettings();},stype(t){const c=me_();if(c.types.length>1||!c.types.includes(t)){toggleIn(c.types,t);save();}},who(v){me_().whoCanInvite=v;save();},sreact(k){const c=me_();if(c.reactions.length>1||!c.reactions.includes(k)){toggleIn(c.reactions,k);save();}},
  flag(k){const c=me_();if(k==='mute')c.level=c.level==='none'?'all':'none';else c[k]=!c[k];save();},
  savesettings(){const c=me_(),a=top_();c.name=(a.name||'').trim()||c.name;c.vocab=(a.vocab||'').trim()||c.vocab;c.description=a.description||'';c.guidelines=a.guidelines||'';save();close_();toast('Saved');},
  leave(){const c=me_();if(myself(c).role==='owner'&&c.members.length>1){toast('Make someone else the owner first.');return;}menu(`Leave ${c.name}?`,`<p class="soft">You’ll need a new invite code to come back.</p>${row_('leave2','Leave','','',1)}${row_('back','Stay')}`);},
  leave2(){const id=here;UI.closeAll(()=>{travel(null);setTimeout(()=>{ST.circles=ST.circles.filter(c=>c.id!==id);delete PLACES[id];save();paint();},calm?0:350);});},
  csp(k){Object.assign(top_(),{sp:k,tpl:0,types:undefined});},tpl(i){Object.assign(top_(),{tpl:+i,types:undefined});},
  ctype(t){const a=top_();if(a.types.length>1||!a.types.includes(t))toggleIn(a.types,t);},cinv(v){top_().inv=v;},cflag(k){top_()[k]=!top_()[k];},cback(){top_().step--;},
  cnext(){const a=top_(),t=SPACES[a.sp].templates[a.tpl];if(a.step===2&&!(a.name||'').trim()){toast('Give the circle a name');return;}a.types??=[...t[3]];if(a.step<3){a.step++;return;}
    if(ST.circles.length>=6){toast('This preview holds six islands');return;}const id=addCircle({space:a.sp,vocab:(a.label||'').trim()||t[4],name:a.name.trim(),description:(a.about||'').trim(),types:a.types,whoCanInvite:a.inv,prayerApproval:a.approve,joinApproval:a.join});UI.closeAll(()=>travel(id));},
  preview(){const a=top_();if((a.code||'').trim().length<4){toast('Enter the code you were given');return;}a.seen=true;},
  joinnow(){if(ST.circles.length>=6){toast('This preview holds six islands');return;}const id=addCircle({space:'faith',vocab:'Choir',name:'Sunday choir',description:'Songs for Sunday, and each other.',members:[person_('You'),person_('Grace','owner'),person_('David'),person_('Ruth')],chat:[{id:uid(),who:'Grace',text:'Welcome! Practice is Saturday.',kind:'text',ago:'now',reactions:{}}],unreadChat:1});UI.closeAll(()=>travel(id));},
  create(){openCreate();},join(){openJoin();},
  comfort(){openComfort();},comf(k){if(k==='calm'){calm=ST.calm=!calm;}else if(k==='big')ST.zoom=ST.zoom>1?1:1.18;else{soundOn=!soundOn;if(soundOn)chime();}save();comfort();},
  reset(){ST=fresh();save();for(const k in PLACES)delete PLACES[k];calm=REDUCED;comfort();UI.closeAll(()=>{try{history.replaceState(history.state,'',location.pathname);}catch(e){}show(null);});}};
/* actions that open or close a page paint for themselves; everything else repaints what is on show */
function act(a,x){const fn=ACT[a];if(!fn)return;fn(x);repaint();}
document.addEventListener('click',e=>{const b=e.target.closest('[data-a]');if(b&&!b.disabled)act(b.dataset.a,b.dataset.x??'');});
/* fields in the sheet keep their words without repainting the whole thing */
document.addEventListener('input',e=>{const f=e.target.dataset?.f;if(!f)return;
  if(f==='chat'){const c=me_();c.chatDraft=e.target.value;const p=$('panel');p.querySelector('.mentions').innerHTML=mentionChips(c);p.querySelector('#micb').hidden=!!c.chatDraft;p.querySelector('#sendb').hidden=!c.chatDraft;}
  if(f==='mapq'){mapQuery=e.target.value;$('panel').querySelector('#body').innerHTML=mapRows();}});
document.addEventListener('keydown',e=>{if(e.key==='Enter'&&e.target.id==='chatin')act('send','');});

/* ---------- start ---------- */
$('mapb').innerHTML=ic('map');$('findb').innerHTML=icon('search');$('bellb').innerHTML=ic('bell');$('moreb').innerHTML=ic('more');
$('mapb').onclick=()=>travel(null);$('findb').onclick=()=>{if(scene==='circle')return openSearch();mapQuery=mapQuery==null?'':null;mode='half';paint();$('panel').querySelector('#mapq')?.focus();};
$('bellb').onclick=()=>openAllNotify();$('moreb').onclick=()=>circleMenu();
comfort();resize();show(location.hash.slice(1));requestAnimationFrame(loop);
addEventListener('resize',()=>{resize();paint();});
addEventListener('hashchange',()=>{const id=location.hash.slice(1);if((circle(id)?id:null)!==here)show(id);});
/* for screenshots: step time by hand */
window.__world={manual:false,step(sec){this.manual=true;for(let i=0;i<sec*30;i++)update(1/30);render();},release(){this.manual=false;}};
