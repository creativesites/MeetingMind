'use strict';
/* Every page has the same shape: a window onto its own small world, one sentence on where things
   stand, one thing to do next, then the detail. `about` says which of today's screens it replaces. */
const SORT={i:0,kept:new Set(),dropped:new Set(),reading:false,read:false,found:[],text:''};
const SCHED={c:1,r:2,len:30};
const UIS={promTab:'mine',projTab:'now',ask:null,briefFor:'Client',recording:false,dial:'Propose',asList:false};

const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const SVG={back:'<path d="M15 5l-7 7 7 7"/>',map:'<path d="M3 6l6-2.5 6 2.5 6-2.5V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',more:'<path d="M5 12h.01M12 12h.01M19 12h.01" stroke-width="3"/>',
  sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100"/>',moon:'<path d="M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z"/>',
  town:'<path d="M3 21V11l5-4 5 4v10M13 21V8l4-3 4 3v13M2 21h20M7 21v-4h2v4"/>',projects:'<path d="M4 21V9l6-3v15M10 21V4l10 4v13M2 21h20"/>',meet:'<circle cx="12" cy="13" r="5"/><circle cx="12" cy="4" r="2"/><circle cx="3.500" cy="16" r="2"/><circle cx="20.500" cy="16" r="2"/>',
  prom:'<path d="M3 17c3-8 15-8 18 0M3 17v3M21 17v3M7 12.500V20M12 11v9M17 12.500V20"/>',book:'<path d="M12 6C10 4.500 6.500 4 3.500 5v13c3-1 6.500-.5 8.500 1 2-1.500 5.500-2 8.500-1V5c-3-1-6.500-.5-8.500 1zM12 6v13"/>',
  plus:'<path d="M12 5v14M5 12h14"/>',check:'<path d="M5 12.500l4.500 4.500L19 7.500"/>',mic:'<rect x="9" y="3" width="6" height="12" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3"/>',send:'<path d="M4 12l16-8-6 16-3-6z"/>',
  play:'<path d="M8 5l11 7-11 7z"/>',arrow:'<path d="M5 12h14M13 6l6 6-6 6"/>',grid:'<path d="M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z"/>',lock:'<rect x="5" y="11" width="14" height="9" rx="2.500"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  paste:'<path d="M9 4h6v3H9zM9 5H6v15h12V5h-3"/>',spark:'<path d="M4 5h16v11H11l-5 4v-4H4zM9 10.500h.01M15 10.500h.01M9.500 13c1.500 1 3.500 1 5 0"/>'};
const ico=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${SVG[n]||''}</svg>`;

/* ---------- parts every page is made of ---------- */
const act=(a,x)=>`data-do="${a}"${x!=null?` data-x="${esc(x)}"`:''}`;
const btn=(a,label,o={})=>`<button class="btn ${o.k||''}" ${act(a,o.x)}>${o.i?ico(o.i):''}<span>${label}</span></button>`;
const head=(kicker,lede,under='')=>`<div class="lead"><p class="kicker">${kicker}</p><h2 class="lede">${lede}</h2>${under?`<p class="under">${under}</p>`:''}</div>`;
const cta=(...b)=>`<div class="cta">${b.join('')}</div>`;
const sec=(title,body,right='')=>`<section class="sec"><header><h3>${title}</h3>${right}</header>${body}</section>`;
const link=(a,label,x)=>`<button class="link" ${act(a,x)}>${label}</button>`;
const card=(body,o={})=>`<div class="card ${o.k||''}"${o.id?` id="${o.id}"`:''}>${body}</div>`;
const row=(o)=>`<div class="row${o.done?' done':''}">${o.check?`<button class="tick" aria-label="${o.done?'Done':'Mark done'}" aria-pressed="${!!o.done}" ${act(o.check[0],o.check[1])}>${ico('check')}</button>`:o.dot?`<i class="dot" style="--c:${o.dot}"></i>`:o.face?`<i class="face" style="--c:${o.face[1]}">${o.face[0]}</i>`:''}
 <button class="main" ${o.go?act(o.go[0],o.go[1]):'tabindex="-1"'}><b>${o.t}</b>${o.s?`<small class="${o.late?'late':''}">${o.s}</small>`:''}</button>${o.right||''}</div>`;
const rows=list=>card(list.join(''),{k:'list'});
const chips=(list,on,a)=>`<div class="chips" role="tablist">${list.map(([k,l])=>`<button role="tab" aria-selected="${k===on}" class="chip" ${act(a,k)}>${l}</button>`).join('')}</div>`;
const quote=(q,src,a='play',x='')=>`<figure class="quote"><button class="play" aria-label="Play this moment" ${act(a,x||src)}>${ico('play')}</button><figcaption><q>${q.replace(/^“|”$/g,'')}</q><small>${src}</small></figcaption></figure>`;
const empty=t=>`<p class="none">${t}</p>`;
const promRow=t=>row({t:t.t,s:`${t.who==='me'?'You':first(t.who)} · ${t.done?'Done':t.due} · ${P(t.p).short.charAt(0)+P(t.p).short.slice(1).toLowerCase()}`,late:t.late&&!t.done,done:t.done,check:['tick',t.id],go:['open','promise:'+t.id],
  right:t.who!=='me'&&!t.done?link('nudge','Nudge',t.id):''});
/* once a disagreement is settled the sentence says so */
const standsOf=p=>p.clash?.picked?p.stands.replace('The launch date needs your call.','Launch is set for '+p.clash[p.clash.picked][0]+'.'):p.stands;
const projRow=p=>row({dot:p.color,t:p.name,s:p.locked?'Locked':p.news?`${p.news} new since you looked`:`${p.done} of ${p.total} done`,go:['open','project:'+p.id],right:p.health==='late'?'<em class="pill bad">Late</em>':p.health==='risk'?'<em class="pill warn">To decide</em>':p.locked?ico('lock'):'<em class="pill ok">On track</em>'});

/* ---------- the pages ---------- */
const PAGES={
town:{title:'Work',stage:'town',tab:'town',home:true,
 about:{replaces:'The Work town and its “List view”, plus the older Work Today page.',change:'One home. The next meeting is back on it, what needs you shows at any hour, and “List” is a switch on this page, not a second app.'},
 view(){const nm=MEETINGS[0],late=mine().filter(t=>t.late),clash=PROJECTS.filter(p=>p.clash&&!p.clash.picked);
  const needs=[...clash.map(p=>row({dot:'#f2a33a',t:`${p.clash.label}: 14 or 21 October?`,s:p.name+' · your notes disagree',go:['open','project:'+p.id]})),
    ...late.map(t=>row({dot:'#e5484d',t:t.t,s:'Yours · '+t.due,late:1,go:['open','promise:'+t.id]})),
    ...PAST.filter(w=>w.wrap&&SORT.i<WRAP.length).map(w=>row({dot:'#5b5bd6',t:'Sort what came out of '+w.t,s:WRAP.length-SORT.i+' things to check · '+w.day,go:['open','wrapup:'+w.id]})),
    ...theirs().filter(t=>t.late).map(t=>row({dot:'#4f8fd8',t:t.t,s:first(t.who)+' owes you · '+t.due,go:['open','promise:'+t.id]}))];
  const next=card(`<div class="next"><div><p class="kicker">Next · ${nm.in}</p><h3>${nm.t}</h3><p>${nm.time} · ${nm.who.map(first).join(' and ')}</p></div>
    <div class="cta">${btn('open','Prepare',{x:'prepare:'+nm.id})}${btn('record','Record',{k:'quiet',i:'mic'})}</div></div>`,{k:'hero'});
  return next+sec(needs.length?`${needs.length} ${needs.length>1?'things need':'thing needs'} you`:'You’re clear',needs.length?rows(needs.slice(0,UIS.all?9:3)):empty('Nothing is late and nothing is waiting on you.'),needs.length>3?link('all',UIS.all?'Show fewer':'Show all'):'')
   +sec('Projects',rows(PROJECTS.map(projRow)),link('open','All','projects'))
   +sec('Also here',`<div class="tiles">${[['meetings','Meetings',MEETINGS.length+' this week','meet'],['people','People',PEOPLE.length+' in your work','spark'],['inbox','Inbox',INBOX.length+' to sort','paste'],['week','This week','Friday wrap','grid'],['decisions','Decisions',DECISIONS.filter(d=>!d.ok).length+' to confirm','check'],['library','Library',NOTES.length+' notes','book'],['ask','Ask','From your own notes','spark']].map(([k,l,s,i])=>`<button class="tile" ${act('open',k)}>${ico(i)}<b>${l}</b><small>${s}</small></button>`).join('')}</div>`);}},

projects:{title:'Projects',stage:'projects',tab:'projects',
 about:{replaces:'Projects tab with its city cards, plus the town’s Projects street.',change:'The same houses as the town. A floor is a thing done; the bare frame above is what is left. Health is one word, not a paragraph.'},
 view(){return head('4 projects','Atlas is late and needs one decision from you.','The rest are moving.')
   +cta(btn('open','Open Atlas',{x:'project:atlas'}),btn('newProject','New project',{k:'quiet',i:'plus'}))
   +sec('All projects',rows(PROJECTS.map(projRow)));}},

project:{title:a=>P(a).name,stage:'project',tab:'projects',
 about:{replaces:'Three separate project pages: the town’s page, the older project page behind “All”, and the made page.',change:'One page with four views. “Where it stands” is one sentence, a disagreement is settled right here, and ticking a task adds a floor to the house.'},
 view(a){const p=P(a);
  if(p.locked)return head('Locked project','You locked this project.','Nothing in it is read by Zuri or shown in the town until you unlock it.')+cta(btn('unlock','Unlock with your phone',{i:'lock'}))+sec('Still yours to open',rows([row({dot:p.color,t:'Notes and recordings',s:'On this phone, unchanged',go:['open','library']})]));
  const t=UIS.projTab,open_=PROMISES.filter(x=>x.p===p.id&&x.who==='me'),wait=PROMISES.filter(x=>x.p===p.id&&x.who!=='me');
  let body='';
  if(t==='now'){
    if(p.clash&&!p.clash.picked)body+=card(`<p class="kicker warn">Your notes disagree · ${p.clash.label}</p><div class="two">${['a','b'].map(k=>`<div><h4>${p.clash[k][0]}</h4><button class="src" ${act('open','note:n'+(k==='a'?2:1))}>${p.clash[k][1]} · ${p.clash[k][2]}</button>${btn('settle','This one',{x:p.id+':'+k,k:'quiet'})}</div>`).join('')}</div>`,{k:'alert',id:'clash'});
    else if(p.clash)body+=card(`<p class="kicker ok">Settled</p><p>${p.clash.label} is <b>${p.clash[p.clash.picked][0]}</b>. The other date is kept in history.</p>${link('unsettle','Undo',p.id)}`,{id:'clash'});
    body+=sec('You owe',open_.length?rows(open_.map(promRow)):empty('Nothing on you.'),link('addTask','Add'))
      +sec('Waiting on',wait.length?rows(wait.map(promRow)):empty('Nobody owes this project anything.'));}
  if(t==='page'){body+=sec('Facts',rows(p.facts.map(f=>row({t:f[1],s:f[0]+' · '+f[2],go:['open','note:n1']}))))
      +(p.steps.length?sec('How it works',card(`<ol class="steps">${p.steps.map(s=>`<li>${s}</li>`).join('')}</ol>`)):'')
      +(p.missing?sec('Not said yet',card(`<p>${p.missing}</p>${link('askAbout','Ask who should',p.missing)}`)):'')
      +cta(btn('open','Share this page',{x:'share:'+p.id,k:'quiet',i:'send'}));}
  if(t==='notes'){body+=sec('Notes',rows(NOTES.filter(n=>n.p===p.id).map(n=>row({dot:p.color,t:n.t,s:`${n.k} · ${n.words.toLocaleString()} words · ${n.when}`,go:['open','note:'+n.id]}))),link('open','Add','add'))
      +sec('Meetings',rows([...MEETINGS,...PAST].filter(m=>m.p===p.id).map(m=>row({dot:p.color,t:m.t,s:m.time?m.day+' '+m.time:m.day+' · '+m.len,go:['open',m.time?'prepare:'+m.id:m.wrap?'wrapup:'+m.id:'note:n1']}))));}
  if(t==='past'){body+=sec('Decided',rows(DECISIONS.filter(d=>d.p===p.id).map(d=>row({dot:d.ok?'#3f9a52':'#f2a33a',t:d.t,s:d.when+' · '+d.src,go:['open','decisions']}))))
      +sec('What Zuri did',rows([row({t:'Added 3 to-dos from Call with Priya',s:'Today 09:45 · you tapped Keep',right:link('undo','Undo')}),row({t:'Updated “Payments”',s:'Yesterday · from Planning chat',right:link('undo','Undo')})]));}
  return head(p.health==='late'?'Late · 1 promise past due':p.health==='risk'?'One thing to decide':'On track',standsOf(p),`Made from ${NOTES.filter(n=>n.p===p.id).length} notes · ${p.done} of ${p.total} done`)
   +cta(btn('open','Add to this project',{x:'add',i:'plus'}),btn('projectMenu','More',{x:p.id,k:'quiet icon',i:'more'}))
   +chips([['now','Now'],['page','Page'],['notes','Notes & meetings'],['past','History']],t,'projTab')+body;}},

promises:{title:'Promises',stage:'promises',tab:'promises',
 about:{replaces:'Tasks list, Kanban board, “All” screen and the Promises card on Today.',change:'Two sides of one river: what you owe on this bank, what you are owed on the other. Every one keeps the words it came from. The board stays, as a view.'},
 view(){const t=UIS.promTab,list=t==='mine'?PROMISES.filter(x=>x.who==='me'):PROMISES.filter(x=>x.who!=='me');
  const groups=[['Late',list.filter(x=>x.late&&!x.done)],['This week',list.filter(x=>!x.late&&!x.done)],['Done',list.filter(x=>x.done)]].filter(g=>g[1].length);
  return head(`${mine().length} on you · ${theirs().length} owed to you`,mine().some(t=>t.late)?'One of yours is late: the quote for Priya.':'Nothing of yours is late.')
   +cta(btn('addTask','New task',{i:'plus'}),btn('open','Board',{x:'board',k:'quiet',i:'grid'}))
   +chips([['mine','You owe'],['theirs','Owed to you']],t,'promTab')
   +(t==='board'?'':groups.map(([g,l])=>sec(g,rows(l.map(promRow)))).join(''));}},

board:{title:'Board',stage:'promises',tab:'promises',
 about:{replaces:'The Kanban board.',change:'Kept. Three columns you swipe across; moving a card to Done sends its parcel over the bridge.'},
 view(){const cols=[['To do',mine().filter(t=>t.id!=='t3')],['Doing',mine().filter(t=>t.id==='t3')],['Done',PROMISES.filter(t=>t.who==='me'&&t.done)]];
  return head('Your tasks','Swipe across the three columns.')+`<div class="board">${cols.map(([n,l])=>`<div class="col"><h3>${n} <em>${l.length}</em></h3>${l.map(t=>card(`<b>${t.t}</b><small class="${t.late?'late':''}">${t.due}</small>${t.done?'':btn('tick','Done',{x:t.id,k:'quiet'})}`)).join('')||empty('Empty')}</div>`).join('')}</div>`;}},

promise:{title:'Promise',stage:'promise',tab:'promises',
 about:{replaces:'The task sheet.',change:'A page of its own: the sentence that made it a promise, playable, then when, who and project.'},
 view(a){const t=PROMISES.find(x=>x.id===a)||PROMISES[0],them=t.who!=='me';
  return head(t.done?'Done':them?`${first(t.who)} owes you · ${t.due}`:`You owe ${first(t.to)} · ${t.due}`,t.t)
   +cta(t.done?btn('tick','Not done after all',{x:t.id,k:'quiet'}):btn('tick','Done',{x:t.id,i:'check'}),them?btn('nudge','Write a nudge',{x:t.id,k:'quiet',i:'send'}):btn('when','Move it',{x:t.id,k:'quiet'}))
   +sec('Where it was said',card(quote(t.q,t.src)))
   +sec('Details',rows([row({t:t.due,s:'Due',right:link('when','Change',t.id)}),row({face:[who(them?t.who:t.to).name[0],who(them?t.who:t.to).dress],t:who(them?t.who:t.to).name,s:them?'Owes it':'Is waiting for it',go:['open','person:'+(them?t.who:t.to)]}),row({dot:P(t.p).color,t:P(t.p).name,s:'Project',go:['open','project:'+t.p]})]));}},

meetings:{title:'Meetings',stage:'meetings',tab:'meet',
 about:{replaces:'The calendar tab, the Scheduler entry in a menu, and the wrap-up reached from notes.',change:'Next and past in one place. Every past meeting says whether it still needs sorting.'},
 view(){return head('Next in 40 minutes','Atlas weekly, with Priya and Sam.')
   +cta(btn('open','Prepare',{x:'prepare:m1'}),btn('open','Book a meeting',{x:'schedule',k:'quiet',i:'plus'}))
   +sec('Coming up',rows(MEETINGS.map(m=>row({dot:P(m.p).color,t:m.t,s:`${m.day} ${m.time} · ${m.who.map(first).join(', ')}`,go:['open','prepare:'+m.id]}))))
   +sec('Just happened',rows(PAST.map(m=>row({dot:P(m.p).color,t:m.t,s:`${m.day} · ${m.len}`,go:['open',m.wrap?'wrapup:'+m.id:'brief:'+m.id],right:m.wrap&&SORT.i<WRAP.length?'<em class="pill warn">To sort</em>':''}))));}},

prepare:{title:'Prepare',stage:'prepare',tab:'meet',
 about:{replaces:'The Prepare screen and the Prepare sheet.',change:'The table is the meeting: who sits there and what you bring. Cards on the table are your agenda; each says why it is there.'},
 view(a){const m=MEETINGS.find(x=>x.id===a)||MEETINGS[0];
  return head(`${m.day} ${m.time} · ${m.who.map(first).join(' and ')}`,`${AGENDA.filter(x=>x.on).length} things to settle in ${m.t}.`)
   +cta(btn('record','Record',{i:'mic'}),btn('grill','Grill me',{k:'quiet',i:'spark'}))
   +sec('Your agenda',rows(AGENDA.map((x,i)=>row({t:x.t,s:x.why,done:!x.on?false:undefined,check:null,right:`<button class="sw" role="switch" aria-checked="${!!x.on}" aria-label="On the agenda: ${x.t}" ${act('agenda',i)}><i></i></button>`}))),link('addAgenda','Add'))
   +sec('Last time',card(quote('“Let’s say the twenty-first and stop moving it.”','Call with Priya · 18:40')))
   +sec('Between you',rows(PROMISES.filter(t=>m.who.includes(t.who==='me'?t.to:t.who)).slice(0,4).map(promRow)));}},

wrapup:{title:'Wrap-up',stage:'wrapup',tab:'meet',
 about:{replaces:'The wrap-up swipe deck, its done screen and the follow-up sheet.',change:'One card, three crates. Keep and it flies into its crate; drop and it is gone, with Undo. The title no longer takes a third of the screen.'},
 view(){const i=SORT.i,w=WRAP[i];
  if(!w){const n=SORT.kept.size;return head('Call with Priya · sorted',`${n} kept, ${SORT.dropped.size} dropped. Atlas is up to date.`)+cta(btn('open','Send Priya the follow-up',{x:'followup',i:'send'}),btn('resort','Sort again',{k:'quiet'}))
    +sec('Kept',rows(WRAP.map((w,j)=>[w,j]).filter(([w,j])=>SORT.kept.has(j)).map(([w])=>row({t:w.t,s:w.k+' · '+w.at,go:['open','project:atlas']}))));}
  return head(`Call with Priya · ${i+1} of ${WRAP.length}`,'Is this right?')
   +`<div class="bars">${WRAP.map((x,j)=>`<i class="${SORT.kept.has(j)?'kept':SORT.dropped.has(j)?'dropped':j===i?'now':''}"></i>`).join('')}</div>`
   +card(`<p class="kicker">${w.k}</p><h3 class="big">${w.t}</h3>${quote(w.q,'Call with Priya · '+w.at)}<div class="cta">${btn('keep','Keep',{i:'check'})}${btn('edit','Change it',{k:'quiet'})}${btn('drop','Drop',{k:'quiet'})}</div>`,{k:'deck'})
   +(i?cta(btn('unsort','Undo the last one',{k:'text'})):'')+cta(btn('keepAll','Keep the rest',{k:'text'}));}},

followup:{title:'Follow-up',stage:'share',tab:'meet',
 about:{replaces:'The follow-up sheet.',change:'A full page to read before sending. Built only from what you kept. Nothing is sent for you.'},
 view(){const kept=WRAP.filter((w,j)=>SORT.kept.has(j));
  return head('To Priya Shah','Here is what you agreed.','Read it, change anything, then send it yourself.')
   +card(`<div class="letter" contenteditable="true" role="textbox" aria-label="Follow-up message"><p>Hi Priya,</p><p>Good to talk today. What we agreed:</p><ul>${(kept.length?kept:WRAP.slice(0,3)).map(w=>`<li>${w.t}</li>`).join('')}</ul><p>I’ll send the revised quote on Monday.</p></div>`)
   +cta(btn('copy','Copy',{i:'paste'}),btn('share','Share',{k:'quiet',i:'send'}));}},

add:{title:'Add',stage:'add',tab:'town',
 about:{replaces:'“Drop it in” / “Hand Zuri a paste”, the change-review sheet and the town’s post room.',change:'Paste, speak or write. You watch it being read, then approve each change on the same page before anything is filed.'},
 view(){if(SORT.reading)return head('Reading','Zuri is reading your paste in parts.','6,400 words. Nothing is filed until you say so.')+card('<div class="progress"><i></i></div>');
  if(SORT.read)return head(`Atlas booking app · ${SORT.found.length} changes`,'This is what would change.','Untick anything that is wrong.')
    +rows(SORT.found.map((f,i)=>row({t:f.t,s:f.s,right:`<button class="sw" role="switch" aria-checked="${!!f.on}" aria-label="Apply: ${f.t}" ${act('found',i)}><i></i></button>`})))
    +cta(btn('file',`File ${SORT.found.filter(f=>f.on).length} changes`,{i:'check'}),btn('cancelAdd','Cancel',{k:'quiet'}));
  return head('Anything long is fine','Paste a chat, an email thread or your notes.','It is kept word for word. The project page is built from it.')
   +card(`<textarea id="paste" rows="6" placeholder="Paste here…" aria-label="Paste text">${esc(SORT.text)}</textarea><div class="cta">${btn('read','Read it',{i:'spark'})}${btn('example','Use an example',{k:'quiet'})}</div>`)
   +`<div class="tiles">${[['record','Record a meeting','mic'],['speak','Say it','mic'],['writeNote','Write a note','book'],['inbox','Files and links','paste']].map(([k,l,i])=>`<button class="tile" ${k==='inbox'?act('open','inbox'):act(k)}>${ico(i)}<b>${l}</b></button>`).join('')}</div>`;}},

inbox:{title:'Inbox',stage:'inbox',tab:'town',
 about:{replaces:'The Inbox, the inbox item screen and the four coloured capture buttons.',change:'Each thing already says where Zuri thinks it goes, so one tap files it. Capture moved to the Add page.'},
 view(){if(!INBOX.length)return head('Inbox','Nothing to sort.')+cta(btn('open','Add something',{x:'add',i:'plus'}));
  return head(`${INBOX.length} to sort`,'Zuri has a guess for each. Nothing files itself.')+cta(btn('fileAll',`File all ${INBOX.length}`,{i:'check'}),btn('open','Add',{x:'add',k:'quiet',i:'plus'}))
   +INBOX.map(x=>card(`<p class="kicker">${x.k}</p><h3>${x.t}</h3><p>${x.line}</p><div class="cta">${btn('fileOne','File to '+P(x.to).short.charAt(0)+P(x.to).short.slice(1).toLowerCase(),{x:x.id})}${btn('elsewhere','Elsewhere',{x:x.id,k:'quiet'})}${btn('dismiss','Dismiss',{x:x.id,k:'text'})}</div>`)).join('');}},

library:{title:'Library',stage:'library',tab:'book',
 about:{replaces:'The Notes tab (audio cards, pinned paper, its own bottom bar).',change:'A shelf per project. One list, newest first, with search. The second bottom bar is gone.'},
 view(){return head(`${NOTES.length} notes, kept whole`,'Today’s call with Priya is the newest.')
   +`<label class="search">${ico('spark')}<input id="q" placeholder="Search your work" aria-label="Search your work"></label>`
   +PROJECTS.slice(0,3).map(p=>sec(p.name,rows(NOTES.filter(n=>n.p===p.id).map(n=>row({dot:p.color,t:n.t,s:`${n.k} · ${n.words.toLocaleString()} words · ${n.when}`,go:['open','note:'+n.id]}))))).join('');}},

note:{title:a=>(NOTES.find(n=>n.id===a)||NOTES[0]).t,stage:'note',tab:'book',
 about:{replaces:'Opening a note from Work (the shared editor keeps doing the editing).',change:'When a note is opened from Work, the margin shows what each passage became. That link was designed for the town and never built.'},
 view(a){const n=NOTES.find(x=>x.id===a)||NOTES[0];
  return head(`${n.k} · ${n.when} · ${n.words.toLocaleString()} words`,n.t)
   +cta(btn('writeNote','Edit',{k:'quiet'}),btn('askAbout','Ask about this',{x:n.t,k:'quiet',i:'spark'}))
   +card(`<article class="note"><p>We went through the booking flow again. Priya wants the salon owner to see tomorrow’s bookings on one screen.</p>
     <p class="hi"><mark>Let’s say the twenty-first and stop moving it.</mark><button class="margin" ${act('open','decisions')}>Decision</button></p>
     <p>On payments, card and mobile wallet both at launch. The pilot stays at three salons.</p>
     <p class="hi"><mark>I’ll send you the new number by Monday.</mark><button class="margin" ${act('open','promise:t1')}>Your promise</button></p>
     <p class="hi"><mark>Twenty percent, not a flat fee.</mark><button class="margin" ${act('open','decisions')}>Decision</button></p>
     <p>We should look at reminder messages next week.</p></article>`);}},

people:{title:'People',stage:'people',tab:'town',
 about:{replaces:'The People and Organisations tabs.',change:'Each person shows one number that matters: what is open between you. Organisations group the same list.'},
 view(){return head(`${PEOPLE.length} people`,'Sam is the one you are waiting on.')
   +sec('People',rows(PEOPLE.map(p=>{const a=mine().filter(t=>t.to===p.id).length,b=theirs().filter(t=>t.who===p.id).length;return row({face:[p.name[0],p.dress],t:p.name,s:`${p.role} · you owe ${a} · owes you ${b}`,go:['open','person:'+p.id]});})),link('addPerson','Add'))
   +sec('Organisations',rows([row({dot:'#5b5bd6',t:'Atlas',s:'Priya Shah · 1 project',go:['open','project:atlas']}),row({dot:'#1f9d8b',t:'Harbour Café',s:'Lena Park · 1 project',go:['open','project:harbour']})]));}},

person:{title:a=>who(a).name,stage:'person',tab:'town',
 about:{replaces:'The person and organisation context pages.',change:'The scale tips toward whoever owes more. Then both lists and the conversations behind them.'},
 view(a){const p=who(a),m=mine().filter(t=>t.to===a),th=theirs().filter(t=>t.who===a),nm=MEETINGS.find(x=>x.who.includes(a));
  return head(p.role,`You owe ${first(a)} ${m.length||'nothing'}. ${first(a)} owes you ${th.length||'nothing'}.`)
   +cta(nm?btn('open','Prepare for '+(nm.day==='Today'?'today':nm.day),{x:'prepare:'+nm.id}):btn('open','Book a meeting',{x:'schedule'}),btn('askAbout','Ask',{x:p.name,k:'quiet',i:'spark'}))
   +sec('You owe',m.length?rows(m.map(promRow)):empty('Nothing.'))+sec(`${first(a)} owes you`,th.length?rows(th.map(promRow)):empty('Nothing.'))
   +sec('Conversations',rows([...MEETINGS,...PAST].filter(x=>x.who?.includes(a)||(a==='priya'&&x.id==='w1')).map(x=>row({dot:P(x.p).color,t:x.t,s:x.day,go:['open',x.time?'prepare:'+x.id:'wrapup:'+x.id]}))));}},

decisions:{title:'Decisions',stage:'decisions',tab:'projects',
 about:{replaces:'The Decisions pane and its in-force timeline.',change:'A stone waits with a gem until you confirm it, then gets its stamp. Replaced decisions stay readable underneath.'},
 view(){const w=DECISIONS.filter(d=>!d.ok);
  return head(`${w.length} to confirm`,w.length?'Were these really decided?':'Everything here is confirmed.')
   +w.map(d=>card(`<p class="kicker">${P(d.p).name} · ${d.when}</p><h3>${d.t}</h3>${quote('“'+(d.id==='d1'?'Let’s say the twenty-first and stop moving it.':'Twenty percent, not a flat fee.')+'”',d.src)}<div class="cta">${btn('confirm','Confirm',{x:d.id,i:'check'})}${btn('notDecided','Not decided',{x:d.id,k:'quiet'})}</div>`)).join('')
   +sec('In force',rows(DECISIONS.filter(d=>d.ok).map(d=>row({dot:'#3f9a52',t:d.t,s:P(d.p).name+' · '+d.when,right:link('replace','Replace',d.id)}))));}},

ask:{title:'Ask',stage:'ask',tab:'town',
 about:{replaces:'The Ask screen, the scoped Ask sheet and the town’s ask field.',change:'One place, scoped to the page you came from. No source, no answer.'},
 view(){const q=UIS.ask;
  return (q?head('Only from your recordings and notes',esc(q))+card(`<p class="answer">The revised quote is yours and was due Monday<sup>1</sup>. Sam has not sent the bank sandbox keys<sup>2</sup>, so the payment step can’t be tested yet.</p>`)+sec('Sources',card(quote('“I’ll send you the new number by Monday.”','Call with Priya · 04:12')+quote('“I’ll chase the bank for the keys.”','Atlas weekly · 12:05')))
      :head('Ask Zuri','What do you want to know?','Answers come only from your own work, with the moment they came from.'))
   +sec('Try',rows(['What is late on Atlas?','What did we decide this month?','What am I waiting for?','What should I raise with Priya?'].map(x=>row({t:x,go:['ask',x]}))));}},

brief:{title:'Brief',stage:'brief',tab:'projects',
 about:{replaces:'The Intelligence Brief and the Professional X-Ray view.',change:'One page to send: what changed, what is decided, what is open. People and risks, which X-Ray showed as boxes, are sections here.'},
 view(){return head('Atlas booking app · this week','Scope is agreed. The launch date moved and the quote is the one open thing.')
   +chips([['Client','For a client'],['Team','For your team'],['You','For you']],UIS.briefFor,'briefFor')
   +sec('Decided',rows(DECISIONS.filter(d=>d.p==='atlas').map(d=>row({t:d.t,s:d.src,go:['open','decisions']}))))
   +sec('Open',rows(open().filter(t=>t.p==='atlas'&&(UIS.briefFor!=='Client'||t.who!=='me'||t.id==='t1')).map(promRow)))
   +sec('Risks',card('<p>Nobody has said who tests the payment step.</p>'))
   +sec('People',card('<p>Priya Shah (client) · Sam Ortiz (engineering)</p>'))
   +cta(btn('share','Share',{i:'send'}),btn('pdf','PDF',{k:'quiet'}));}},

week:{title:'This week',stage:'week',tab:'town',
 about:{replaces:'Friday wrap and Weekly review, two screens with overlapping jobs.',change:'One page: the week as five stacks, what got done, what carries over. The Friday sweep switch lives here.'},
 view(){return head('Mon to Fri','15 things finished. 3 carry into next week.')
   +cta(btn('open','Send the team a summary',{x:'brief',i:'send'}),btn('tidy','Tidy up',{k:'quiet'}))
   +sec('Carries over',rows(open().filter(t=>t.who==='me').map(promRow)))
   +sec('Projects this week',rows(PROJECTS.slice(0,3).map(projRow)))
   +card(`<div class="tog"><div><b>Prepare my Friday</b><small>Every Friday at 15:00 Zuri gets the week ready. It changes nothing by itself.</small></div><button class="sw" role="switch" aria-checked="true" aria-label="Prepare my Friday" ${act('switch')}><i></i></button></div>`);}},

schedule:{title:'Book a meeting',stage:'schedule',tab:'meet',
 about:{replaces:'The Scheduler.',change:'Free slots are the gold squares on the board. The agenda is filled from what is open.'},
 view(){const days=['Mon','Tue','Wed','Thu','Fri'],times=['09:00','11:00','14:00','16:00'];
  return head('With Priya Shah and Sam Ortiz',`${days[SCHED.c]} ${times[SCHED.r]}, ${SCHED.len} minutes.`,'Both are free then.')
   +chips([[15,'15 min'],[30,'30 min'],[60,'1 hour']],SCHED.len,'len')
   +sec('Free for everyone',`<div class="slots">${[[1,2],[2,0],[3,0],[4,3]].map(([c,r])=>`<button class="chip" aria-pressed="${c===SCHED.c&&r===SCHED.r}" ${act('slot',c+':'+r)}>${days[c]} ${times[r]}</button>`).join('')}</div>`)
   +sec('Agenda, from what is open',rows(AGENDA.slice(0,3).map(x=>row({t:x.t,s:x.why}))))
   +cta(btn('book','Add to calendar and invite',{i:'check'}));}},

share:{title:'Shared page',stage:'share',tab:'projects',
 about:{replaces:'Make a page, its builder and its view.',change:'A preview of exactly what the other person sees. Change it by saying what you want.'},
 view(a){const p=P(a);
  return head('What they will see',`${p.name}: where we are.`,'Made from your notes. Private notes are never included.')
   +card(`<div class="doc"><h3>${p.name}</h3><p>${standsOf(p)}</p><h4>Facts</h4>${p.facts.map(f=>`<p class="kv"><span>${f[0]}</span><b>${f[1]}</b></p>`).join('')}<h4>Next</h4><ol class="steps">${p.steps.map(s=>`<li>${s}</li>`).join('')}</ol></div>`)
   +`<label class="search">${ico('spark')}<input placeholder="Say what to change, like “shorter, no budget”" aria-label="Change this page in words"></label>`
   +cta(btn('pdf','PDF',{i:'send'}),btn('image','Image',{k:'quiet'}),btn('circle','To a Circle',{k:'quiet'}));}},

settings:{title:'Work settings',stage:'settings',tab:'town',
 about:{replaces:'Work settings.',change:'Four groups instead of a long wall of chips. “How much Zuri does” is also on each project.'},
 view(){return head('Work settings','Set up for client work.')
   +sec('Your words',rows([row({t:'Client work',s:'Kind of work',right:link('change','Change')}),row({t:'Client, project',s:'What you call them',right:link('change','Change')})]))
   +sec('How much Zuri does',card(chips([['Watch','Watch'],['Propose','Propose'],['Safe','Handle safe things']],UIS.dial,'dial')+`<p>${{Watch:'Every change waits for your tap. Pages are left alone.',Propose:'Zuri prepares changes. You approve them.',Safe:'New notes and tasks are filed with Undo. Edits still wait.'}[UIS.dial]}</p>`))
   +sec('Home',card(`<div class="tog"><div><b>Open Work as a list</b><small>For quiet days or slow phones. The town is one tap away.</small></div><button class="sw" role="switch" aria-checked="${UIS.asList}" aria-label="Open Work as a list" ${act('view',UIS.asList?'town':'list')}><i></i></button></div>`))
   +sec('Meetings',rows([row({t:'Quiet hours, nudges, voices',s:'Reminders and privacy',right:link('change','Open')})]));}},

empty:{title:'Work',stage:'empty',tab:'town',
 about:{replaces:'The first day.',change:'One empty plot and one thing to do. No demo projects, no tour.'},
 view(){return head('Your town','It starts with one thing from your work.','Paste something long, or record a meeting. A house appears when there is a project.')+cta(btn('open','Paste something',{x:'add',i:'paste'}),btn('record','Record a meeting',{k:'quiet',i:'mic'}));}}
};
