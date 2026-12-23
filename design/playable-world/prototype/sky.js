/* Sky, Keepsakes and Privacy, plus the things that hang from them: letters from Zuri, your people and lists. */
const THEMES=['Inbox','Mornings','Walking'];
const themeColour=n=>({Inbox:'#f5c86b',Mornings:'#9fc7ff',Walking:'#9fe3c2'})[n]||'#c9c3f2';
const themeWords={Inbox:'your inbox',Mornings:'mornings',Walking:'walking'};
const starsSince=d=>DATA.stars.filter(s=>s.d>d);
const byTheme=(list,n)=>list.filter(s=>s.theme===n).sort((a,b)=>a.d<b.d?1:-1);
const monthKey=off=>{const d=asDate(TODAY);d.setDate(1);d.setMonth(d.getMonth()+off);return iso(d).slice(0,7);};
const monthName=k=>fmt(k+'-01',{month:'long'});
const inMonth=k=>DATA.stars.filter(s=>s.d.startsWith(k));
const topTheme=list=>THEMES.map(n=>[n,byTheme(list,n).length]).sort((a,b)=>b[1]-a[1])[0];
const zuriRead=(n,list)=>({Inbox:`${list.length} nights you came back to your inbox. I wonder what one morning without it first would feel like.`,
  Mornings:`Mornings came up ${list.length} times, and you wrote about them gently. What would protect the next one?`,
  Walking:`Walking shows up ${list.length} times, and it reads lighter than the rest. Is there room for one more this week?`})[n]||`You wrote about ${n.toLowerCase()} ${list.length} times.`;

/* ====================================================================== SKY */
const answerNow=(text,q)=>{DATA.lantern[TODAY]={a:text,q};DATA.stars.push({d:TODAY,theme:themeFrom(text),a:text});keepNote(null,text,q);save();};
{const P=PLACES.sky;
P.sync=S=>{const month=starsSince(ago(30));for(const c of CONS)c.dates=byTheme(DATA.stars,c.n).map(s=>s.d);S.count=month.length;S.today=DATA.lantern[TODAY]?themeFrom(DATA.lantern[TODAY].a):null;};
P.panel=S=>{const month=starsSince(ago(30));
  if(S.sky){const n=S.con!=null?THEMES[S.con]:null,l=n?byTheme(month,n):month;
    return card(n?`You kept coming back to ${themeWords[n]}`:`${l.length} ${l.length===1?'star':'stars'} in thirty days`,n?`${l.length} ${l.length===1?'night':'nights'} in the last thirty days.`:'Each answered question is a star. Tap a shape.',
      (n?btn('pattern','What Zuri sees',1,n)+btn('con','Whole sky',0,'-1'):btn('skybook','Open the sky book',1))+btn('down','Look down'),n&&l[0]?esc(excerpt(l[0].a,80)):'');}
  return card('Your sky',DATA.lantern[TODAY]?'Today’s star is up. Look for it.':'Stand by the falls and look up.',btn('up','Look up',1,'','sky')+btn('skybook','Sky book')+(DATA.lantern[TODAY]?btn('spray','Elephant'):btn('answer','Answer')));};
}
PA.pattern=(S,n)=>UI.go('sky',{theme:n});PA.skybook=()=>UI.go('sky',{});PA.answer=()=>UI.go('answer',{});
function starMap(list){const at={Inbox:[86,56],Mornings:[222,44],Walking:[156,118]};
  return`<svg class="starmap" viewBox="0 0 310 165" role="img" aria-label="${list.length} stars">${THEMES.map(n=>{const l=byTheme(list,n),p=l.map((s,i)=>{const a=i*2.4+n.length,r=11+Math.sqrt(i)*13;return[at[n][0]+Math.cos(a)*r*1.25,at[n][1]+Math.sin(a)*r*.75];});
    return`${p.length>1?`<polyline points="${p.map(q=>q.join(',')).join(' ')}" fill="none" stroke="${themeColour(n)}" stroke-width=".8" opacity=".5"/>`:''}${p.map(([x,y],i)=>`<circle cx="${x}" cy="${y}" r="${i?2.6:4}" fill="${themeColour(n)}" class="tw" style="animation-delay:${i*.2}s"/>`).join('')}${p.length?`<text x="${at[n][0]}" y="${at[n][1]+40}" text-anchor="middle" fill="${themeColour(n)}">${n}</text>`:''}`;}).join('')}</svg>`;}
SCREENS.sky={theme:'sky',view(a){a.m??=0;const k=monthKey(a.m),list=inMonth(k),prev=inMonth(monthKey(a.m-1)),days=new Set(list.map(s=>s.d)).size,[top,n]=topTheme(list),
    sel=a.theme&&byTheme(list,a.theme).length?a.theme:n>1?top:null,l=sel?byTheme(list,sel):[],was=sel?byTheme(prev,sel).length:0;
  return bar('Your sky',B('k_letters','Letters',{k:'link'}))+`<div class="body"><div class="row2 between nowrap">${B('k_month','',{x:-1,k:'ib',i:'left',a:'Earlier month'})}<div class="center"><h3>${monthName(k)}</h3><small class="soft">${list.length} ${list.length===1?'reflection':'reflections'} on ${days} ${days===1?'day':'days'}</small></div><button class="b ib" data-do="k_month" data-x="1" aria-label="Later month" ${a.m>=0?'disabled':''}>${icon('right')}</button></div>
    ${list.length?starMap(list):'<p class="center soft" style="padding:30px 10px">Your sky fills as you answer the day’s question. Each answer becomes a star.</p>'}
    ${list.length?`<div class="row2 wrap" style="justify-content:center">${THEMES.filter(t=>byTheme(list,t).length).map(t=>B('k_theme',`${t} · ${byTheme(list,t).length}`,{x:t,k:'chip',p:sel===t})).join('')}</div>`:''}
    ${sel?`<div class="card2" style="margin-top:14px"><small class="soft">PATTERN</small><h3>This month you kept coming back to ${themeWords[sel]||sel.toLowerCase()}.</h3><div class="row2 wrap" style="margin:8px 0"><span class="tagx">${l.length} ${l.length===1?'night':'nights'}</span><span class="tagx">${l.length>was?'Up':l.length<was?'Down':'Same as'}${l.length===was?' ':' from '+was+' in '}${monthName(monthKey(a.m-1))}</span></div><span class="label">In your words</span>${l.slice(0,3).map(s=>`<blockquote>“${esc(excerpt(s.a,100))}”<small>${fmt(s.d,{day:'numeric',month:'short'})}</small></blockquote>`).join('')}</div>
    <div class="card2 zletter"><div class="row2 nowrap"><span class="orb"><i></i></span><small class="soft">ZURI’S READ · ${sel.toUpperCase()}</small></div><h3 style="margin-top:8px">What your stars say</h3><p class="hand" style="color:var(--ink)">${a.again?`Read them side by side: the first and the latest. Which one sounds more like the you that you want?`:zuriRead(sel,l)}</p><p class="hand">— Zuri</p><div class="row2 wrap">${B('k_keepRead',a.kept===sel?'In your journal ✓':'Keep it in my journal',{x:sel,k:'gold chip'})}${B('k_again','Ask again',{k:'chip'})}${B('k_practise','Plant it as a practice',{x:sel,k:'chip'})}</div></div>`:list.length?'<p class="soft center" style="margin-top:12px">Patterns appear once a theme comes up twice.</p>':''}
    ${a.m===0&&!DATA.lantern[TODAY]?B('k_answer','Answer today’s question',{k:'gold wide'}):''}</div>`;}};
DO.k_month=d=>{const a=J(),m=a.m+ +d;if(m>0||m<-23)return;a.m=m;a.theme=null;a.again=false;repaint();};
DO.k_theme=t=>{J().theme=t;J().again=false;repaint();};DO.k_again=()=>{J().again=!J().again;repaint();};
DO.k_keepRead=t=>{const a=J();if(a.kept===t)return;const l=byTheme(inMonth(monthKey(a.m)),t);keepNote('What my stars say',zuriRead(t,l)+'\n\n— Zuri');a.kept=t;repaint();UI.toast('Kept in your journal');};
DO.k_practise=t=>UI.go('plant',{name:{Inbox:'One quiet morning before the inbox',Mornings:'A slow first ten minutes',Walking:'A short walk after lunch'}[t]||t,source:'your sky'});
DO.k_answer=()=>UI.go('answer',{});DO.k_letters=()=>UI.go('letters',{});
SCREENS.answer={theme:'lamp',view(a){return bar('','<span class="tagx">Only you</span>',{close:true})+`<div class="body center"><h2 style="font-size:26px;margin:18px 0">${questionToday()}</h2><textarea data-f="text" id="ans" rows="5" aria-label="Your answer" placeholder="${a.saying?'Zuri is listening. Take your time.':'A line is plenty.'}">${esc(a.text||'')}</textarea><div class="row2" style="justify-content:center;margin-top:12px">${B('k_say',a.saying?'Stop':'Speak',{k:a.saying?'gold':'',i:'mic'})}${B('k_keep','Keep it',{k:'gold'})}</div></div>`;},
  bind(n,a,s){if(a.saying){const i=setInterval(()=>{const t=n.querySelector('#ans'),w=[a.base,MIC.words()].filter(Boolean).join(' ');if(t&&w)t.value=a.text=w;if(!MIC.on){a.saying=false;UI.paint(s);}},250);s.off.push(()=>clearInterval(i));}},
  back(s){if(s.args.saying)MIC.stop();return false;}};
DO.k_say=()=>{const a=J();if(a.saying){a.saying=false;return MIC.stop().then(w=>{a.text=[a.base,w].filter(Boolean).join(' ');repaint();});}if(!MIC.start(()=>UI.toast('The microphone isn’t available')))return noMic();a.base=a.text||'';a.saying=true;repaint();};
DO.k_keep=()=>{const a=J(),done=()=>{const text=(a.text||'').trim();if(!text)return UI.toast('Say or write a line first');answerNow(text,questionToday());UI.back();UI.toast('Kept. Your sky has a new light.');chime();if(UI.stack.length)UI.paint();};
  if(a.saying){a.saying=false;MIC.stop().then(w=>{a.text=[a.base,w].filter(Boolean).join(' ');done();});}else done();};

/* letters from Zuri, and the standing requests behind them */
DATA.autopilot||={weekly:true,evening:false,blueprint:false,prep:false};
const RECIPES=[['evening','Evening debrief','At the end of a day with notes, one gentle paragraph and one question'],['blueprint','Idea to blueprint','When a seed is watered three times, a first plan for it'],['prep','Session prep sheet','Before a meeting, what you said last time'],['weekly','Weekly life letter','Once a week, what you wrote about and what you were glad of']];
SCREENS.letters={theme:'lamp',view(a){return bar('Letters from Zuri')+`<div class="body stagger">${B('k_write','Write this week’s letter',{k:'gold wide',i:'pen'})}
  ${DATA.letters.length?`<span class="label">Kept letters</span>${[...DATA.letters].reverse().map(l=>`<button class="item" data-do="k_read" data-x="${l.id}"><span class="grow"><b>${esc(l.title)}</b><small>${fmt(l.d)}</small></span></button>${a.open===l.id?`<div class="card2"><p class="hand" style="color:var(--ink)">${esc(l.text)}</p><p class="hand">— Zuri</p>${B('k_toPage','Keep it in my journal',{x:l.id,k:'chip'})}</div>`:''}`).join('')}`:'<p class="soft center" style="margin-top:14px">No letters yet.</p>'}
  <span class="label">Zuri can do these for you</span><div class="card2">${RECIPES.map(([k,t,l])=>toggle('k_auto',k,DATA.autopilot[k],t,l)).join('')}</div><p class="soft">These are part of the paid plan in the app. Here the letters are put together on your device, from your own words.</p></div>`;}};
DO.k_write=()=>{const l={id:uid(),d:TODAY,title:'Your week',text:weekLetter()};DATA.letters=DATA.letters.filter(x=>x.d!==TODAY);DATA.letters.push(l);save();J().open=l.id;repaint();chime();};
DO.k_read=id=>{J().open=J().open===id?null:id;repaint();};DO.k_auto=k=>{DATA.autopilot[k]=!DATA.autopilot[k];save();repaint();};
DO.k_toPage=id=>{const l=DATA.letters.find(l=>l.id===id);keepNote(l.title,l.text+'\n\n— Zuri');UI.toast('Kept in your journal');};

/* ================================================================ KEEPSAKES */
const POTS=[[-1.05,1.25],[.05,1.55],[1.15,1.2]];
const capById=id=>DATA.capsules.find(c=>c.id===id);
const ripe=c=>c.until<=TODAY;
const sealedCaps=()=>DATA.capsules.filter(c=>!c.opened).sort((a,b)=>a.until<b.until?-1:1);
const daysTo=d=>Math.max(0,Math.round((asDate(d)-asDate(TODAY))/DAY));
{const P=PLACES.keepsakes;
P.sync=S=>{const l=sealedCaps().slice(0,3);S.caps=l;S.labels=[0,1,2].map(i=>l[i]?shortName(l[i].title,12):'EMPTY');S.ready=[0,1,2].map(i=>!!l[i]&&ripe(l[i]));};
P.panel=S=>{const n=sealedCaps().filter(ripe).length,all=sealedCaps().length;
  return card('Sealed until their day',n?`${n} ${n===1?'pot is':'pots are'} ready to open today.`:all?`${all} waiting. The next opens in ${daysTo(sealedCaps()[0].until)} days.`:'Nothing is waiting yet. Seal something for later.',
    (n?btn('popready','Open the pot',1,'','keepsakes'):'')+btn('cnew','Seal something',n?0:1)+btn('call','All keepsakes')+btn('cpeople','Your people'));};
}
const openCap=(S,i)=>{const c=S.caps[i];if(!c)return UI.go('capsuleNew',{});if(ripe(c)){S.openI=i;S.lid.t=1;closer(POTS[i][0]*.6,.9,10);zuri.mood='up';burst([POTS[i][0],1.4,POTS[i][1]]);setTimeout(()=>UI.go('capsule',{id:c.id},{from:project([POTS[i][0],.8,POTS[i][1]])}),REDUCED||window.__world?.manual?0:750);}else UI.go('capsule',{id:c.id});};
PA.pot=(S,i)=>openCap(S,+i);PA.popready=S=>openCap(S,S.ready.indexOf(true));
PA.cnew=()=>UI.go('capsuleNew',{});PA.call=()=>UI.go('capsules',{});PA.cpeople=()=>UI.go('people',{});
const capRow=c=>`<button class="item ${!c.opened&&ripe(c)?'gold':''}" data-do="c_open" data-x="${c.id}">${icon(c.opened?'book':ripe(c)?'keepsakes':'lock')}<span class="grow"><b>${esc(c.title)}</b><small>${c.opened?(c.reply?'Opened, and you wrote back':'Opened'):ripe(c)?'Ready to open':`Opens ${fmt(c.until,{day:'numeric',month:'short',year:'numeric'})} · ${daysTo(c.until)} days`}</small></span></button>`;
SCREENS.capsules={theme:'paper',view(){const s=sealedCaps(),o=DATA.capsules.filter(c=>c.opened),pages=DATA.pages.filter(sealedNow);
  return bar('Keepsakes')+`<div class="body stagger">${B('c_new','Seal something',{k:'gold wide',i:'plus'})}${s.length?`<span class="label">Waiting</span>${s.map(capRow).join('')}`:''}${o.length?`<span class="label">Opened</span>${o.map(capRow).join('')}`:''}
    ${pages.length?`<span class="label">Sealed journal pages</span>${pages.map(p=>`<button class="item" data-do="openPage" data-x="${p.id}">${icon('lock')}<span class="grow"><b>${esc(p.sealed.line)}</b><small>Opens ${fmt(p.sealed.until,{day:'numeric',month:'short',year:'numeric'})}</small></span></button>`).join('')}`:''}</div>`;}};
DO.c_open=id=>UI.go('capsule',{id});DO.c_new=()=>UI.go('capsuleNew',{});
SCREENS.capsuleNew={theme:'paper',view(a){a.when||=ahead(365);
  return bar('Seal something')+`<div class="body"><div class="envelope">${a.pressed?`<span class="seal press">${icon('lock')}</span>`:''}<em>${esc(a.title||'for later')}</em></div>
    <input type="text" data-f="title" aria-label="Title" placeholder="Who is it for? (me, a year on)" value="${esc(a.title||'')}"><textarea data-f="body" rows="4" aria-label="What to seal" placeholder="Write what you want to find again" style="margin-top:8px">${esc(a.body||'')}</textarea>
    <span class="label">Open it</span>${chips('c_when',[[ahead(30),'In a month'],[ahead(91),'In three months'],[ahead(365),'In a year']],a.when)}<input type="date" id="cd" aria-label="Or choose a day" min="${ahead(1)}" value="${a.when}" style="margin-top:8px"><div style="height:14px"></div>${B('c_seal','Seal it',{k:'gold wide',i:'lock'})}</div>`;},
  bind(n,a){n.querySelector('#cd').onchange=e=>{if(e.target.value>TODAY){a.when=e.target.value;UI.paint();}};}};
DO.c_when=d=>{J().when=d;repaint();};
DO.c_seal=()=>{const a=J();if(a.pressed)return;const title=(a.title||'').trim(),body=(a.body||'').trim();if(!title||!body)return UI.toast('A name and a few words');a.pressed=true;repaint();beep(130,.3,.1);
  UI.later(()=>{DATA.capsules.push({id:uid(),title,body,made:TODAY,until:a.when,opened:false,reply:''});save();UI.closeAll(()=>{if(inPlace('keepsakes')){const S=state();S.openI=null;S.lid.t=0;wide();PLACES.keepsakes.sync(S);S.seal=T;const i=S.caps.findIndex(c=>c.title===title&&c.until===a.when);S.sealTo=POTS[i<0?2:i];}else chime();toast('Sealed');repaintWorld();});},REDUCED?150:1000);};
SCREENS.capsule={theme:'paper',view(a){const c=capById(a.id);if(!c)return bar('Keepsake');
  if(!c.opened&&!ripe(c))return bar('Sealed')+`<div class="body center"><div class="envelope"><span class="seal">${icon('lock')}</span><em>${esc(c.title)}</em></div><h2>${daysTo(c.until)} days to go</h2><p class="soft">Sealed on ${fmt(c.made,{day:'numeric',month:'long',year:'numeric'})}. You can read it on ${fmt(c.until,{day:'numeric',month:'long',year:'numeric'})}, not before.</p>${B('c_drop',a.sure?'Tap again to throw it away':'Throw it away unread',{k:'link'})}</div>`;
  if(!c.opened)return bar('Ready')+`<div class="body center"><button class="envelope ready" data-do="c_break" aria-label="Break the seal"><span class="seal">${icon('lock')}</span><em>${esc(c.title)}</em></button><h2>It’s time.</h2><p class="soft">You sealed this on ${fmt(c.made,{day:'numeric',month:'long',year:'numeric'})}.</p>${B('c_break','Break the seal',{k:'gold'})}</div>`;
  return bar('Unsealed memory')+`<div class="body stagger"><div class="card2 paper unfold"><small class="soft">${fmt(c.made,{day:'numeric',month:'long',year:'numeric'}).toUpperCase()}</small><h2>${esc(c.title)}</h2><div class="serif text">${paras(c.body)}</div></div>
    ${c.reply?`<div class="card2"><small class="soft">YOUR REPLY</small><p class="hand" style="color:var(--ink)">${esc(c.reply)}</p></div>`:`<span class="label">Reply to your past self</span><textarea data-f="reply" rows="3" aria-label="Your reply" placeholder="Dear past me…">${esc(a.reply||'')}</textarea><div style="height:10px"></div>${B('c_reply','Send reply and link them',{k:'gold wide',i:'send'})}`}</div>`;},
  back(){if(inPlace('keepsakes')){const S=state();S.openI=null;S.lid.t=0;wide();}return false;}};
DO.c_break=()=>{const c=capById(J().id);c.opened=true;save();beep(200,.2,.1);chime();repaint();repaintWorld();};
DO.c_reply=()=>{const a=J(),c=capById(a.id),t=(a.reply||'').trim();if(!t)return UI.toast('Write a line back first');c.reply=t;keepNote('A reply to '+fmt(c.made,{month:'long',year:'numeric'}),`${c.body}\n\nMy reply: ${t}`);save();repaint();UI.toast('Sent back in time, and kept');};
DO.c_drop=()=>{const a=J();if(!a.sure){a.sure=true;return repaint();}DATA.capsules=DATA.capsules.filter(c=>c.id!==a.id);save();UI.back();repaintWorld();};

/* ---------- your people, and the lists of a life ---------- */
const mentions=name=>pagesNewest().concat(DATA.pages.filter(p=>p.book)).filter(p=>!sealedNow(p)&&new RegExp('\\b'+name.replace(/[.*+?^${}()|[\]\\]/g,'\\$&')+'\\b','i').test(p.title+' '+p.text)).slice(0,6);
SCREENS.people={theme:'paper',view(a){return bar('Your people',B('c_lists','Lists',{k:'link'}))+`<div class="body stagger">${DATA.circle.map(p=>`<button class="item" data-do="c_person" data-x="${p.id}"><span class="face2">${esc(p.name[0])}</span><span class="grow"><b>${esc(p.name)}</b><small>${esc(p.soon||p.rel)}</small></span></button>`).join('')}
  ${a.adding?`<div class="card2"><input type="text" data-f="name" aria-label="Name" placeholder="Name" value="${esc(a.name||'')}"><input type="text" data-f="rel" aria-label="Relationship" placeholder="Who are they to you?" value="${esc(a.rel||'')}" style="margin-top:8px"><textarea data-f="notes" rows="3" aria-label="Notes" placeholder="Things to remember: likes, gift ideas…" style="margin-top:8px">${esc(a.notes||'')}</textarea><div style="height:8px"></div>${B('c_addPerson','Add them',{k:'gold wide'})}</div>`:B('c_adding','Add someone',{k:'gold wide',i:'plus'})}</div>`;}};
DO.c_adding=()=>{J().adding=true;repaint();};DO.c_person=id=>UI.go('person',{id});DO.c_lists=()=>UI.go('lists',{});
DO.c_addPerson=()=>{const a=J(),name=(a.name||'').trim();if(!name)return UI.toast('A name first');DATA.circle.push({id:uid(),name,rel:(a.rel||'').trim()||'Friend',notes:(a.notes||'').trim(),soon:''});save();Object.assign(a,{adding:false,name:'',rel:'',notes:''});repaint();};
SCREENS.person={theme:'paper',view(a){const p=DATA.circle.find(p=>p.id===a.id);if(!p)return bar('Person');const m=DATA.priv.lock&&!UI.unlocked?[]:mentions(p.name);
  return bar(esc(p.name))+`<div class="body"><p class="soft">${esc(p.rel)}</p><label class="label" for="ps">Coming up</label><input type="text" id="ps" placeholder="A birthday, an exam, a visit" value="${esc(p.soon)}"><label class="label" for="pn2">To remember</label><textarea id="pn2" rows="4">${esc(p.notes)}</textarea>
    <span class="label">In your pages</span>${m.map(x=>`<button class="item" data-do="openPage" data-x="${x.id}">${mdot(x.mood)}<span class="grow"><b>${esc(x.title)}</b><small>${fmt(x.d)}</small></span></button>`).join('')||'<p class="soft">Not mentioned yet.</p>'}<div style="height:8px"></div>${B('c_forget',a.sure?'Tap again to remove':'Remove',{k:'link wide'})}</div>`;},
  bind(n,a){const p=DATA.circle.find(p=>p.id===a.id);if(!p)return;n.querySelector('#ps').oninput=e=>{p.soon=e.target.value;save();};n.querySelector('#pn2').oninput=e=>{p.notes=e.target.value;save();};},
  back(){if(UI.stack.length>1)setTimeout(()=>UI.paint());return false;}};
DO.c_forget=()=>{const a=J();if(!a.sure){a.sure=true;return repaint();}DATA.circle=DATA.circle.filter(p=>p.id!==a.id);save();UI.back();};
DATA.tasksDone||=[];
SCREENS.lists={theme:'paper',view(a){const row=(list,t,done,i)=>`<button class="check" data-do="c_tick" data-x="${list}:${i}" role="checkbox" aria-checked="${done}"><i>${done?'✓':''}</i><span>${esc(t)}</span></button>`;
  const add=id=>`<div class="row2 nowrap" style="margin-top:6px"><input type="text" data-f="new_${id}" aria-label="New item" placeholder="Add…" value="${esc(a['new_'+id]||'')}">${B('c_addItem','Add',{x:id,k:'chip'})}</div>`;
  return bar('Lists')+`<div class="body stagger"><div class="card2"><h3>Tasks</h3>${DATA.tasks.map((t,i)=>row('tasks',t,DATA.tasksDone.includes(t),i)).join('')||'<p class="soft">Make a seed or an idea into a task and it lands here.</p>'}${add('tasks')}</div>
    ${DATA.lists.map(l=>`<div class="card2"><h3>${esc(l.name)}</h3>${l.items.map((x,i)=>row(l.id,x.t,x.done,i)).join('')}${add(l.id)}</div>`).join('')}
    <div class="row2 nowrap"><input type="text" data-f="list" aria-label="New list name" placeholder="A new list" value="${esc(a.list||'')}">${B('c_addList','Start',{k:'chip'})}</div></div>`;}};
DO.c_tick=x=>{const[id,i]=x.split(':');if(id==='tasks'){const t=DATA.tasks[+i],k=DATA.tasksDone.indexOf(t);k<0?DATA.tasksDone.push(t):DATA.tasksDone.splice(k,1);}else{const it=DATA.lists.find(l=>l.id===id).items[+i];it.done=!it.done;}save();beep(600,.08);repaint();};
DO.c_addItem=id=>{const a=J(),t=(a['new_'+id]||'').trim();if(!t)return;if(id==='tasks')addTask(t);else DATA.lists.find(l=>l.id===id).items.push({t,done:false});a['new_'+id]='';save();repaint();};
DO.c_addList=()=>{const a=J(),n=(a.list||'').trim();if(!n)return UI.toast('Name the list');DATA.lists.push({id:uid(),name:n,items:[]});a.list='';save();repaint();};

/* ================================================================== PRIVACY */
{const P=PLACES.privacy;
P.sync=S=>{S.gate.t=DATA.priv.lock?1:0;};
P.panel=S=>card(DATA.priv.lock?'The gate is locked':'Your own yard',DATA.priv.lock?'Your journal and sealed things ask for your fingerprint.':'Lock your personal space behind your fingerprint.',btn('lock',DATA.priv.lock?'Unlock the gate':'Lock the gate',1,'','privacy')+btn('vault','Privacy and copies'));
}
const setLock=on=>{DATA.priv.lock=on;UI.unlocked=!on;save();if(inPlace('privacy')){state().gate.t=on?1:0;say(on?'Woof! Nobody gets in.':'Come in, come in.',[2.3,1.2,.4]);zuri.mood=on?'happy':'open';}beep(on?200:660,.4);};
PA.lock=()=>setLock(!DATA.priv.lock);PA.vault=()=>UI.go('privacy',{});
SCREENS.privacy={theme:'paper',view(){const p=DATA.priv;
  return bar('Privacy and copies')+`<div class="body stagger"><div class="card2">${toggle('v_lock','x',p.lock,'Require fingerprint or PIN','Locks the journal and capsules, separately from work')}${toggle('v_shield','x',p.shield,'Blur in recent apps','Hides your pages from the app switcher and screenshots')}</div>
    ${p.lock?B('v_now','Lock it now',{k:'wide',i:'lock'}):''}<span class="label">Copies you control</span><div class="card2">${toggle('v_obs','x',p.obs,'Obsidian Markdown vault',p.synced?'Last synced '+p.synced:'Each page also saved as a plain text file')}${p.obs?`<div class="row2" style="margin-top:8px">${B('v_folder','Change folder',{k:'chip'})}${B('v_sync','Sync now',{k:'gold chip'})}</div>`:''}</div>
    <div class="card2"><h3>Bring in a Day One journal</h3><p class="soft">Choose the JSON file Day One exports. Your pages are added with their dates.</p>${B('v_import','Pick file',{k:'chip',i:'upload'})}</div>
    <p class="soft">In this preview everything stays in this browser. The lock and the folder copy are acted out; the app does the real thing.</p></div>`;}};
DO.v_lock=()=>{setLock(!DATA.priv.lock);repaint();repaintWorld();};DO.v_shield=()=>{DATA.priv.shield=!DATA.priv.shield;save();repaint();};DO.v_obs=()=>{DATA.priv.obs=!DATA.priv.obs;save();repaint();};
DO.v_folder=()=>UI.toast('The app opens your folders here');DO.v_sync=()=>{DATA.priv.synced='today, '+new Date().toLocaleTimeString('en-GB',{hour:'2-digit',minute:'2-digit'});save();repaint();UI.toast(`${DATA.pages.filter(p=>!sealedNow(p)).length} pages copied`);};
DO.v_now=()=>{UI.unlocked=false;UI.go('gatelock',{});};
function importDayOne(json){const list=JSON.parse(json).entries;if(!Array.isArray(list))throw 0;let n=0;
  for(const e of list){const text=String(e.text||'').replace(/!\[\]\([^)]*\)/g,'').replace(/^#+\s*/gm,'').replace(/\\([.\-!()])/g,'$1').trim(),when=new Date(e.creationDate);if(!text||isNaN(when))continue;const d=iso(when);if(DATA.pages.some(p=>p.d===d&&p.text===text))continue;
    DATA.pages.push({id:uid(),d,title:titleFrom(text),text,mood:null,prompt:null,said:null,voice:null,media:[],stickers:[],flower:null,drawn:null,sealed:null,book:null,hide:false});n++;}
  return n;}
DO.v_import=()=>pickFile('.json,application/json',f=>f.text().then(t=>{const n=importDayOne(t);if(!save())return UI.toast('This preview is out of storage');UI.toast(n?`${n} ${n===1?'page':'pages'} added`:'Nothing new in that file');}).catch(()=>UI.toast('That isn’t a Day One export')));
SCREENS.gatelock={theme:'desk',view(){return bar('')+`<div class="body center" style="display:flex;flex-direction:column;justify-content:center;align-items:center"><span class="seal">${icon('lock')}</span><h2 style="margin-top:22px">Your space is locked</h2><p class="soft">The app asks for your fingerprint or PIN.</p>${B('v_unlock','Use fingerprint',{k:'gold'})}</div>`;}};
DO.v_unlock=()=>{UI.unlocked=true;UI.back();UI.toast('Welcome back');};
