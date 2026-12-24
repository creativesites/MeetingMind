'use strict';
/* The pages that open over the valley. Everything you can touch in 3D is also reachable here by button.
   Rule for every screen: the app never speaks for God and never writes a person's answer for them. */
const refresh=()=>{paint();if(UI.top)UI.paint();};
const field=(k,a,ph,rows)=>rows?`<textarea rows="${rows}" data-f="${k}" aria-label="${esc(ph)}" placeholder="${esc(ph)}">${esc(a[k]||'')}</textarea>`:`<input type="text" data-f="${k}" aria-label="${esc(ph)}" placeholder="${esc(ph)}" value="${esc(a[k]||'')}" autocomplete="off">`;
const link=(act,x,title,line,lead='')=>`<button class="item" data-do="${act}" data-x="${esc(x)}">${lead}<span class="grow"><b>${esc(title)}</b><small>${esc(line||'')}</small></span>${icon('right')}</button>`;
const body=h=>`<div class="body">${h}</div>`;
const label=t=>`<span class="label">${t}</span>`;
const steps=(n,i)=>`<div class="steps" aria-label="Step ${i+1} of ${n}">${Array.from({length:n},(_,k)=>`<i class="${k<=i?'on':''}"></i>`).join('')}</div>`;
const lamps=()=>`<div class="lamps">${week().map((d,i)=>`<span class="${d.on?'on':''} ${i===6?'now':''}" aria-label="${fmt(d.d,{weekday:'long'})}: ${d.on?'kept':'quiet'}"><i></i>${d.name}</span>`).join('')}</div>`;
const scr=(name,title,view,o={})=>SCREENS[name]={theme:o.theme||'paper',view:(a,s)=>bar(typeof title==='function'?title(a):title,o.right?.(a)||'',{close:o.close})+view(a,s),bind:o.bind,back:o.back};
const go=(n,a)=>()=>UI.go(n,a);
const light=()=>{if(keep()){chime();UI.toast('A lamp is lit for today');return true;}return false;};
const addNote=(kind,title,text,ref='')=>{F().notes.unshift({id:uid(),kind,title,body:text,d:TODAY,ref});light();DB.save();};

/* ---------- reading ---------- */
const openReader=(ref,n)=>{if(!BIBLE[ref]){UI.toast(ref+' opens in the full Bible in the app');return;}F().last=ref;DB.save();UI.go('reader',{ref,sel:n||null});};
const verseHtml=(ref,a)=>{const[first,list]=BIBLE[ref];return `<p class="scripture" style="--fs:${F().fs}px">${list.map((t,i)=>{const n=first+i;return `<button class="verse ${F().hl[ref+':'+n]?'hl':''} ${a.sel===n?'sel':''} ${a.at===n?'said':''}" data-do="verse" data-x="${n}" aria-pressed="${a.sel===n}"><sup>${n}</sup>${esc(t)}</button> `;}).join('')}</p>`;};
const textOf=(ref,n)=>BIBLE[ref][1][n-BIBLE[ref][0]];
scr('reader',a=>a.ref,a=>body(`${verseHtml(a.ref,a)}<p class="soft">King James Version. Tap a verse to keep it.</p>`)+
  (a.sel?`<div class="versebar">${B('vHl',F().hl[a.ref+':'+a.sel]?'Unmark':'Highlight',{k:'chip',i:'pen'})}${B('vMem','Memorise',{k:'chip',i:'book'})}${B('vNote','Write on it',{k:'chip',i:'chat'})}${B('vShare','Send to circle',{k:'chip',i:'send'})}</div>`
   :`<div class="foot">${B('listen',a.playing?'Stop':'Read to me',{k:'chip',i:a.playing?'pause':'play'})}${B('soap','Study it',{k:'chip',i:'search'})}${B('readDone','Amen',{k:'green',i:'check'})}</div>`),
  {right:()=>B('fs','',{k:'ib',i:'tune',a:'Change text size'})});
DO.verse=n=>{const a=UI.top.args;a.sel=a.sel===+n?null:+n;UI.paint();};
DO.fs=()=>{F().fs=F().fs>=25?17:F().fs+3;DB.save();UI.paint();};
DO.vHl=()=>{const a=UI.top.args,k=a.ref+':'+a.sel;F().hl[k]?delete F().hl[k]:F().hl[k]=1;DB.save();a.sel=null;UI.paint();};
DO.vMem=()=>{const{ref,sel}=UI.top.args;if(!F().memory.some(m=>m.ref===ref&&m.n===sel))F().memory.unshift({ref,n:sel});DB.save();UI.go('memorise',{i:F().memory.findIndex(m=>m.ref===ref&&m.n===sel),level:0});};
DO.vNote=()=>{const{ref,sel}=UI.top.args;UI.go('write',{kind:'Reflection',ref:vref(ref,sel)});};
DO.vShare=()=>{const{ref,sel}=UI.top.args;shareSheet('Verse',`“${textOf(ref,sel)}” ${vref(ref,sel)}`);};
DO.soap=()=>UI.go('study',{ref:UI.top.args.ref,step:0});
DO.readDone=()=>{light();UI.back();paint();};
DO.listen=()=>{const s=UI.top,a=s.args,[first,list]=BIBLE[a.ref];const stop=()=>{a.playing=false;a.at=null;a.run=null;window.speechSynthesis?.cancel();};
  if(a.playing){stop();return UI.paint();}a.playing=true;a.sel=null;const run=a.run=uid();
  const say_=i=>{if(a.run!==run||!UI.stack.includes(s))return;if(i>=list.length){stop();return UI.paint(s);}a.at=first+i;UI.paint(s);
    let done=false;const next=()=>{if(!done){done=true;say_(i+1);}};
    if(window.speechSynthesis&&soundOn){const u=new SpeechSynthesisUtterance(list[i]);u.rate=.85;u.onend=next;speechSynthesis.speak(u);}else setTimeout(next,900+list[i].length*45);};
  say_(0);s.off.length=0;};

scr('books','Open the Word',a=>body(`${field('q',a,'Type a passage, e.g. Psalm 23')}<div style="margin-top:8px">${B('openTyped','Open',{k:'green wide'})}</div>
  ${label('How are you?')}<div class="row2">${FEELINGS.map(([f,r])=>B('feel',f,{x:r,k:'chip'})).join('')}</div>
  ${label('In this prototype')}${Object.keys(BIBLE).map(r=>link('read',r,r,BIBLE[r][1][0].slice(0,60)+'…')).join('')}
  ${F().memory.length?label('Verses you are learning')+F().memory.map((m,i)=>link('mem',i,vref(m.ref,m.n),textOf(m.ref,m.n).slice(0,60)+'…')).join(''):''}`),{close:true});
DO.read=r=>openReader(r);DO.feel=r=>openReader(r);DO.mem=i=>UI.go('memorise',{i:+i,level:0});
const findRef=q=>{const t=(q||'').toLowerCase().replace(/\s+/g,' ').trim();if(t.length<3)return null;return Object.keys(BIBLE).find(r=>r.toLowerCase().startsWith(t)||r.split(':')[0].toLowerCase()===t)||null;};
DO.openTyped=()=>{const r=findRef(UI.top.args.q);r?openReader(r):UI.toast('Try one of the passages below');};

scr('memorise','Learn it by heart',a=>{const m=F().memory[a.i],w=textOf(m.ref,m.n).split(' ');
  return body(`${steps(4,a.level)}<p class="big">${w.map((t,i)=>a.level&&!a.peek&&(i*7+3)%4<a.level?`<span class="blank">${esc(t)}</span>`:esc(t)).join(' ')}</p><p class="center soft">${vref(m.ref,m.n)}</p>
  <p class="center soft">${['Read it aloud twice.','Some words are hidden. Say it all.','Most are hidden now.','From memory.'][a.level]}</p>`)+`<div class="foot">${a.level?B('peek',a.peek?'Hide':'Peek',{k:'chip'}):''}${B('harder',a.level<3?'Hide more':'I have it',{k:'green'})}</div>`;},{theme:'lamp'});
DO.peek=()=>{const a=UI.top.args;a.peek=!a.peek;UI.paint();};
DO.harder=()=>{const a=UI.top.args;a.peek=false;if(a.level<3){a.level++;UI.paint();}else{light();chime();UI.toast('Kept in your heart');UI.back();}};

/* Study: four short questions. Zuri asks and never writes the answer. */
const SOAP=[['Scripture','Which line stays with you? Copy it, or say it in your own words.'],['Observation','What do you notice? Who is speaking, and to whom?'],['Application','What would be different this week if you took it seriously?'],['Prayer','Say it back to God in your own words.']];
scr('study',a=>'Study '+a.ref,a=>{const[t,q]=SOAP[a.step];return body(`${steps(4,a.step)}<h2>${t}</h2><p>${q}</p>${field('a'+a.step,a,'Your words',5)}
  ${label(a.ref)}${BIBLE[a.ref]?`<div class="card2">${verseHtml(a.ref,{})}</div>`:''}`)+`<div class="foot">${a.step?B('sPrev','Back',{k:'chip'}):''}${B('sNext',a.step<3?'Next':'Keep my study',{k:'green'})}</div>`;});
DO.sPrev=()=>{UI.top.args.step--;UI.paint();};
DO.sNext=()=>{const a=UI.top.args;if(a.step<3){a.step++;return UI.paint();}const out=SOAP.map(([t],i)=>a['a'+i]?t+': '+a['a'+i]:'').filter(Boolean).join('\n\n');
  if(!out)return UI.toast('Write one line first');addNote('Study','Study of '+a.ref,out,a.ref);UI.toast('Kept in your journal');UI.back();};

/* ---------- the table ---------- */
scr('devotional','Today’s devotional',a=>body(`<h2>${DEVO.title}</h2><p class="soft">${fmt(TODAY,{weekday:'long',day:'numeric',month:'long'})} · sample reading</p>
  <p class="quote">“${esc(textOf(DEVO.ref,DEVO.verse))}” <span class="soft">${vref(DEVO.ref,DEVO.verse)}</span></p>${DEVO.body.map(p=>`<p class="serif" style="font-size:17.5px;line-height:1.7">${p}</p>`).join('')}
  <div class="card2"><h3>${DEVO.question}</h3>${field('a',a,'A line, if you like',3)}</div><div class="card2"><h3>A prayer</h3><p class="serif">${DEVO.prayer}</p></div>
  <div class="row2">${B('read','Read '+DEVO.ref,{x:DEVO.ref,k:'chip',i:'book'})}${B('devoShare','Share an excerpt',{k:'chip',i:'send'})}</div>`)+`<div class="foot">${B('devoDone','Amen',{k:'green wide',i:'check'})}</div>`,{theme:'lamp',close:true});
DO.devoShare=()=>shareSheet('Devotional',DEVO.body[0]+' ('+DEVO.ref+')');
DO.devoDone=()=>{const a=UI.top.args;if((a.a||'').trim())addNote('Devotional',DEVO.title,a.a,DEVO.ref);else light();UI.back();paint();};

/* ---------- prayer ---------- */
const personRow=p=>`<div class="it"><button class="tick" role="checkbox" aria-checked="${p.last===TODAY}" aria-label="Prayed for ${esc(p.name)} today" data-do="prayOne" data-x="${p.id}"><i>${icon('check')}</i></button><button class="open" data-do="person" data-x="${p.id}"><b>${esc(p.name)}</b><small>${esc(p.note||'Prayed '+since(p.last))}</small></button></div>`;
scr('prayers','Prayer list',a=>body(`${B('prayStart','Pray with me',{k:'green wide',i:'play'})}${label('People')}${F().people.map(personRow).join('')}
  <div class="row2 nowrap">${field('name',a,'Add someone')}${B('addPerson','Add',{k:'chip',i:'plus'})}</div>
  ${label('Requests')}${openReq().map(r=>link('request',r.id,r.title,'Asked '+since(r.d))).join('')||'<p class="soft">Nothing waiting.</p>'}${B('write','Add a request',{x:'Prayer request',k:'chip',i:'plus'})}
  ${F().requests.some(r=>r.answered)?label('Answered')+F().requests.filter(r=>r.answered).map(r=>link('request',r.id,r.title,'Answered '+since(r.answered))).join(''):''}`),{close:true});
DO.prayOne=id=>{prayed(id);beep(660,.3);refresh();};DO.person=id=>UI.go('person',{id});DO.request=id=>UI.go('request',{id});
DO.addPerson=()=>{const a=UI.top.args,n=(a.name||'').trim();if(!n)return UI.toast('Type a name');F().people.push({id:uid(),name:n,note:'',last:ago(1),count:0});DB.save();a.name='';chime();UI.toast('A new lantern for '+n);refresh();};

scr('person',a=>person_(a.id)?.name||'Prayer',a=>{const p=person_(a.id);if(!p)return body('<p>Removed.</p>');return body(`<div class="candle" role="img" aria-label="A candle"></div>
  <p class="center">${p.last===TODAY?'You prayed for '+esc(p.name)+' today.':'Last prayed '+since(p.last)+'.'}</p><p class="center soft">Prayed ${p.count} times since you added them.</p>
  ${label('What to pray about')}${field('note',Object.assign(a,{note:a.note??p.note}),'A line about them',3)}
  <div class="row2" style="margin-top:10px">${B('saveNote','Save',{k:'chip',x:p.id})}${B('removePerson','Remove',{k:'link',x:p.id,i:'trash'})}</div>`)+`<div class="foot">${B('prayFor',p.last===TODAY?'Pray again':'Pray now',{x:p.id,k:'green wide',i:'play'})}</div>`;},{theme:'vigil'});
DO.saveNote=id=>{person_(id).note=UI.top.args.note||'';DB.save();UI.toast('Saved');refresh();};
DO.removePerson=id=>{const p=person_(id),i=F().people.indexOf(p);F().people.splice(i,1);DB.save();UI.back();refresh();
  UI.toast('Removed');const t=$('toast');t.style.pointerEvents='auto';t.innerHTML='Removed · <u>Undo</u>';t.onclick=()=>{F().people.splice(i,0,p);DB.save();refresh();t.onclick=null;t.style.pointerEvents='';UI.toast('Back again');};setTimeout(()=>{t.onclick=null;t.style.pointerEvents='';},2400);};
DO.prayFor=id=>UI.go('pray',{queue:[id],i:0,solo:true});

/* Guided prayer: be still, then one person at a time, then the Lord's Prayer. */
const startPrayer=()=>UI.go('pray',{queue:[...waiting().map(p=>p.id),...openReq().map(r=>r.id)],i:-1});
DO.prayStart=startPrayer;
scr('pray','Pray with me',a=>{const id=a.queue[a.i],p=id&&person_(id),r=id&&F().requests.find(x=>x.id===id);
  if(a.i<0)return body(`<div class="breathe" aria-hidden="true"></div><h2 class="center">Be still</h2><p class="center soft">Breathe in as the circle grows, out as it falls.</p><p class="quote">“${esc(textOf('Psalm 46',10))}” <span class="soft">Psalm 46:10</span></p>`)+`<div class="foot">${B('pNext','I’m ready',{k:'green wide'})}</div>`;
  if(p||r)return body(`${steps(a.queue.length,a.i)}<div class="candle"></div><h2 class="center">${esc(p?p.name:r.title)}</h2><p class="center">${esc(p?p.note:r.body)}</p><p class="center soft">Take as long as you like. Nothing is recorded.</p>`)+`<div class="foot">${B('pSkip','Skip',{k:'chip'})}${B('pNext','Amen',{k:'green'})}</div>`;
  if(a.solo)return body(`<div class="candle"></div><h2 class="center">Amen</h2><p class="center soft">Their lantern is lit.</p>`)+`<div class="foot">${B('pEnd','Done',{k:'green wide'})}</div>`;
  return body(`<h2 class="center">To finish</h2>${verseHtml('Matthew 6:9-13',{})}`)+`<div class="foot">${B('pEnd','Amen',{k:'green wide',i:'check'})}</div>`;},{theme:'vigil',close:true});
DO.pNext=()=>{const a=UI.top.args,id=a.queue[a.i];if(id&&person_(id)){prayed(id);beep(660,.4);}a.i++;UI.paint();paint();};
DO.pSkip=()=>{UI.top.args.i++;UI.paint();};
DO.pEnd=()=>{light();UI.back();refresh();};

scr('request','Prayer request',a=>{const r=F().requests.find(x=>x.id===a.id);return body(`<h2>${esc(r.title)}</h2><p class="soft">Asked ${fmt(r.d)}${r.answered?' · answered '+fmt(r.answered):''}</p><p class="serif">${esc(r.body)}</p>`)+
  `<div class="foot">${r.answered?B('toStone','Tell the story',{x:r.id,k:'green wide',i:'pen'}):B('answered','It was answered',{x:r.id,k:'green wide',i:'check'})}</div>`;});
DO.answered=id=>{F().requests.find(x=>x.id===id).answered=TODAY;light();DB.save();chime();refresh();UI.toast('A new stone for the altar');};
DO.toStone=id=>{const r=F().requests.find(x=>x.id===id);UI.go('studio',{step:0,title:r.title,situation:r.body,prayedFor:r.title});};

/* ---------- plans ---------- */
scr('plans','Reading plans',a=>{const p=plan();return body(`${p?`<div class="hero2"><h2>${p.name}</h2><p>${p.done.length} of ${p.days.length} days read.</p><div class="meter" style="margin:6px 0 10px"><i style="width:${p.pct*100}%;background:#fff"></i></div>${B('day','Day '+(p.next+1)+' · '+p.days[p.next],{x:p.next})}</div>
  ${label('Every day')}${p.days.map((d,i)=>`<div class="it"><button class="tick" role="checkbox" aria-checked="${p.done.includes(i)}" aria-label="Read day ${i+1}" data-do="tickDay" data-x="${i}"><i>${icon('check')}</i></button><button class="open" data-do="day" data-x="${i}"><b>Day ${i+1}</b><small>${d}</small></button></div>`).join('')}`:'<p>Pick a journey. You can change your mind at any time.</p>'}
  ${label(p?'Other journeys':'Journeys')}${PLANSET.filter(x=>x.id!==p?.id).map(x=>link('startPlan',x.id,x.name,x.line)).join('')}`);},{close:true});
DO.startPlan=id=>{const had=F().plan;const go_=()=>{F().plan={id,done:[]};DB.save();chime();refresh();};
  if(had&&had.done.length)UI.sheet(`<h2>Start a new journey?</h2><p>Your ${had.done.length} days on the current one will be cleared.</p><div class="row2">${B('shutSheet','Keep it',{k:'chip'})}${B('startYes','Start new',{x:id,k:'green'})}</div>`);else go_();};
DO.startYes=id=>{F().plan={id,done:[]};DB.save();DO.shutSheet();chime();refresh();};
DO.tickDay=i=>{const d=F().plan.done,k=d.indexOf(+i);k<0?(d.push(+i),light()):d.splice(k,1);DB.save();beep(560,.2);refresh();};
DO.day=i=>UI.go('day',{i:+i});
scr('day',a=>'Day '+(a.i+1),a=>{const p=plan(),ref=p.days[a.i],done=p.done.includes(a.i);return body(`<h2>${ref}</h2><p class="soft">${p.name}</p>${BIBLE[ref]?`<div class="card2">${verseHtml(ref,{})}</div>`:`<div class="card2"><p>This chapter opens in the full Bible reader in the app.</p></div>`}
  <div class="row2">${B('write','Write a line',{x:'Reflection',k:'chip',i:'pen'})}${BIBLE[ref]?B('read','Open reader',{x:ref,k:'chip',i:'book'}):''}</div>`)+`<div class="foot">${B('markDay',done?'Read ✓':'Mark as read',{x:a.i,k:'green wide'})}</div>`;});
DO.markDay=i=>{if(!F().plan.done.includes(+i)){F().plan.done.push(+i);light();DB.save();chime();UI.toast('One stone further');}UI.back();refresh();};

/* ---------- stones of remembrance ---------- */
const CATS=['Healing','Provision','Breakthrough','Family','Guidance','Gratitude'];
const BEATS=[['situation','What was going on?'],['prayedFor','What did you pray for?'],['happened','What happened?'],['learned','What did you learn?'],['verse','Is there a verse that goes with it?']];
scr('stones','Stones of remembrance',a=>{const list=F().stones.filter(s=>!a.cat||s.cat===a.cat);return body(`<p class="quote">“What mean ye by these stones?” <span class="soft">Joshua 4:6</span></p>${B('newStone','Add a story',{k:'green wide',i:'plus'})}
  <div class="sugg" style="margin-top:10px">${['',...CATS].map(c=>B('cat',c||'All',{x:c,k:'chip',p:(a.cat||'')===c})).join('')}</div>${list.map(s=>link('stone',s.id,s.title,s.cat+' · '+fmt(s.d),'<span class="stonechip"></span>')).join('')||'<p class="soft">No stones here yet.</p>'}`);},{close:true});
DO.cat=c=>{UI.top.args.cat=c;UI.paint();};DO.stone=id=>UI.go('stone',{id});DO.newStone=()=>UI.go('studio',{step:0});
scr('stone','A stone',a=>{const s=F().stones.find(x=>x.id===a.id);return body(`<h2>${esc(s.title)}</h2><p class="soft">${s.cat} · ${fmt(s.d,{day:'numeric',month:'long',year:'numeric'})}${s.shared?' · shared with your circle':''}</p>
  ${BEATS.filter(([k])=>s[k]).map(([k,q])=>label(q)+`<p class="serif" style="font-size:17px">${esc(s[k])}</p>`).join('')}`)+`<div class="foot">${B('stoneShare',s.shared?'Shared':'Share with circle',{x:s.id,k:'green wide',i:'send'})}</div>`;});
DO.stoneShare=id=>{const s=F().stones.find(x=>x.id===id);if(!s.shared)shareSheet('Testimony',s.title+'. '+s.happened,()=>{s.shared=true;});};
scr('studio','Tell the story',a=>{const[k,q]=BEATS[a.step];return body(`${steps(BEATS.length,a.step)}${a.step===0?field('title',a,'Give it a short name')+'<div style="height:10px"></div>':''}<h2>${q}</h2>${field(k,a,'Your words. Leave it blank to skip.',6)}
  ${a.step===BEATS.length-1?label('Kind')+`<div class="row2">${CATS.map(c=>B('kind',c,{x:c,k:'chip',p:(a.cat||'Gratitude')===c})).join('')}</div>`:''}`)+`<div class="foot">${a.step?B('sPrev','Back',{k:'chip'}):''}${B('stoneNext',a.step<BEATS.length-1?'Next':'Set the stone',{k:'green'})}</div>`;},{theme:'lamp',close:true});
DO.kind=c=>{UI.top.args.cat=c;UI.paint();};
DO.stoneNext=()=>{const a=UI.top.args;if(a.step<BEATS.length-1){a.step++;return UI.paint();}if(!(a.happened||a.title||'').trim())return UI.toast('Add a name or what happened');
  F().stones.unshift({id:uid(),title:(a.title||a.happened).trim().slice(0,40),cat:a.cat||'Gratitude',d:TODAY,situation:a.situation||'',prayedFor:a.prayedFor||'',happened:a.happened||'',learned:a.learned||'',verse:a.verse||'',shared:false});light();DB.save();UI.closeAll(()=>{travel('stones');chime();UI.toast('The stone is set');});};

/* ---------- chapel ---------- */
scr('sermons','Sermons',a=>body(`<div class="row2">${B('rec','Record',{k:'green grow',i:'camera'})}${B('yt','From YouTube',{k:'chip',i:'video'})}</div>${label('Yours')}${F().sermons.map(m=>link('sermon',m.id,m.title,m.speaker+' · '+fmt(m.d))).join('')}`),{close:true});
DO.rec=()=>UI.go('record',{});DO.sermon=id=>UI.go('sermon',{id,tab:'notes'});
DO.yt=()=>UI.sheet(`<h2>Sermon from a YouTube video</h2><p>Paste a link. The app writes sermon notes from what is said.</p><input type="text" aria-label="YouTube link" placeholder="https://youtu.be/…"><div style="margin-top:10px">${B('ytGo','Make notes',{k:'green wide'})}</div>`);
DO.ytGo=()=>{DO.shutSheet();UI.toast('Importing works in the app, not in this prototype');};
scr('record','Record a sermon',a=>body(`<div class="rec" role="img" aria-label="Recording">${icon('mic')}</div><p class="clock" id="clock">00:00</p><p class="center soft">Simulated. Zuri stays quiet until you stop.</p>
  <div class="row2" style="justify-content:center">${B('mark','Mark this moment',{k:'chip',i:'pin'})}${B('mark','A verse was read',{k:'chip',i:'book',x:'verse'})}</div><div id="marks">${(a.marks||[]).map(m=>`<div class="it"><button class="open" disabled><b>${m}</b></button></div>`).join('')}</div>`)+`<div class="foot">${B('recStop','Stop and make notes',{k:'green wide',i:'check'})}</div>`,
  {theme:'vigil',close:true,bind(n,a,s){a.from??=Date.now();const t=()=>{const x=(Date.now()-a.from)/1000|0,e=n.querySelector('#clock');if(e)e.textContent=String(x/60|0).padStart(2,'0')+':'+String(x%60).padStart(2,'0');s.timers.push(setTimeout(t,500));};t();}});
DO.mark=x=>{const a=UI.top.args,t=$('screens').querySelector('#clock').textContent;(a.marks??=[]).push(t+(x?' · verse':' · moment'));beep(520,.15);UI.paint();};
DO.recStop=()=>{const a=UI.top.args,id=uid();F().sermons.unshift({id,title:'Sunday message',speaker:'Add the speaker',d:TODAY,mins:max(1,Math.round((Date.now()-a.from)/6e4)),ref:'',carry:'',
  points:(a.marks||[]).map(m=>['Marked '+(m.includes('verse')?'verse':'moment'),'',m.split(' ')[0]]),transcript:[]});light();DB.save();UI.replace('sermon',{id,tab:'notes'});};
scr('sermon',a=>F().sermons.find(m=>m.id===a.id).title,a=>{const m=F().sermons.find(x=>x.id===a.id);const seg=`<div class="seg">${[['notes','Notes'],['words','Words'],['ask','Ask']].map(([k,t])=>B('tab',t,{x:k,p:a.tab===k})).join('')}</div>`;
  if(a.tab==='words')return body(seg+(m.transcript.map(([t,s])=>`<p><span class="soft">${t}</span><br>${esc(s)}</p>`).join('')||'<p class="soft">The words appear here after the app has transcribed the recording.</p>'));
  if(a.tab==='ask')return body(`${seg}<p class="soft">Answers come only from this recording, with the time it was said. The app does not interpret Scripture for you.</p>${field('q',a,'What did the speaker say about pruning?',2)}<div style="margin-top:8px">${B('askSermon','Ask',{k:'green wide'})}</div>${a.ans!=null?`<div class="card2" style="margin-top:12px">${a.ans.map(([t,s])=>`<p class="quote">“${esc(s)}” <span class="soft">${t}</span></p>`).join('')||'<p>I can’t find that in this sermon.</p>'}</div>`:''}`);
  return body(`${seg}<p class="soft">${esc(m.speaker)} · ${fmt(m.d)} · ${m.mins} min</p>${label('Points')}${m.points.map(([p,r,t])=>r?link('read',r,p,[t,r].filter(Boolean).join(' · ')):`<div class="card2"><b>${esc(p)}</b><br><span class="soft">${esc(t)}</span></div>`).join('')||'<p class="soft">No points yet.</p>'}
  ${label('Carry into this week')}${field('carry',Object.assign(a,{carry:a.carry??m.carry}),'One thing you will do',2)}<div class="row2" style="margin-top:8px">${B('carry','Keep it in view',{k:'chip',i:'pin'})}${B('write','Write on it',{x:'Reflection',k:'chip',i:'pen'})}${B('sermonShare','Small-group pack',{k:'chip',i:'send'})}</div>`);},{close:false});
DO.tab=t=>{UI.top.args.tab=t;UI.paint();};
DO.carry=()=>{const a=UI.top.args,m=F().sermons.find(x=>x.id===a.id);m.carry=a.carry||'';F().carry=m.carry;DB.save();UI.toast('You’ll see it each morning');paint();};
DO.askSermon=()=>{const a=UI.top.args,m=F().sermons.find(x=>x.id===a.id),skip=['what','did','the','say','about','speaker','pastor','how','does','was','said','sermon'],w=(a.q||'').toLowerCase().match(/[a-z]+/g)?.filter(t=>t.length>2&&!skip.includes(t))||[];
  if(!w.length)return UI.toast('Ask about something that was preached');a.ans=m.transcript.filter(([,s])=>w.some(t=>s.toLowerCase().includes(t.slice(0,5))));UI.paint();};
DO.sermonShare=()=>{const m=F().sermons.find(x=>x.id===UI.top.args.id);shareSheet('Sermon notes',m.title+': '+m.points.map(p=>p[0]).join('. '));};

/* ---------- circle ---------- */
const postCard=p=>`<div class="card2"><div class="row2 between"><b>${esc(p.who)}</b><span class="pill" style="background:${p.c}">${p.kind}</span></div><p class="serif" style="margin:8px 0">${esc(p.text)}</p><div class="row2">${p.mine?`<span class="soft">${p.n} prayed</span>`:B('amen',(p.done?'Prayed':'I prayed')+' · '+p.n,{x:p.id,k:'chip',p:!!p.done,i:'check'})}${p.kind==='Prayer request'&&!p.mine?B('carryPost','Add to my lanterns',{x:p.id,k:'chip',i:'plus'}):''}</div></div>`;
scr('circle',()=>F().circle.name,()=>body(`${F().circle.posts.map(postCard).join('')}<p class="soft">Invite code ${F().circle.code}. Only members see what is posted.</p>`)+`<div class="foot">${B('newPost','Share with the circle',{k:'green wide',i:'plus'})}</div>`,{close:true});
scr('post',a=>F().circle.posts.find(p=>p.id===a.id).who,a=>body(postCard(F().circle.posts.find(p=>p.id===a.id))+B('openCircle','See the whole circle',{k:'link'})),{close:true});
DO.openCircle=()=>UI.replace('circle',{});
DO.amen=id=>{const p=F().circle.posts.find(x=>x.id===id);p.done=!p.done;p.n+=p.done?1:-1;if(p.done)light();DB.save();beep(660,.3);refresh();};
DO.carryPost=id=>{const p=F().circle.posts.find(x=>x.id===id);if(F().people.some(x=>x.name===p.who))return UI.toast(p.who+' already has a lantern');F().people.push({id:uid(),name:p.who,note:p.text,last:ago(1),count:0});DB.save();chime();UI.toast('A lantern for '+p.who);paint();};
let SHARE=null;
function shareSheet(kind,text,after){SHARE={kind,text:text.slice(0,600),after};UI.sheet(`<h2>Share with ${esc(F().circle.name)}?</h2><p class="quote">${esc(SHARE.text)}</p><p class="soft">Only what you see here is sent.</p><div class="row2">${B('shutSheet','Not now',{k:'chip'})}${B('shareYes','Share',{k:'green',i:'send'})}</div>`);}
DO.shareYes=()=>{F().circle.posts.unshift({id:uid(),who:'You',c:'#4f4796',kind:SHARE.kind,text:SHARE.text,n:0,mine:true});SHARE.after?.();DB.save();DO.shutSheet();chime();UI.toast('Shared with your circle');refresh();};
DO.newPost=()=>UI.sheet(`<h2>Share with the circle</h2><textarea rows="4" id="ptext" aria-label="Your message" placeholder="A request, thanks, or a verse"></textarea><div class="row2" style="margin-top:10px">${['Prayer request','Testimony','Verse'].map(k=>B('postIt',k,{x:k,k:'chip'})).join('')}</div>`);
DO.postIt=kind=>{const t=$('screens').querySelector('#ptext').value.trim();if(!t)return UI.toast('Write something first');F().circle.posts.unshift({id:uid(),who:'You',c:'#4f4796',kind,text:t,n:0,mine:true});DB.save();DO.shutSheet();chime();refresh();};

/* ---------- writing and the journal ---------- */
const KINDS=[['Prayer','Talk it through with God.'],['Prayer request','What are you asking for?'],['Blessing','What are you thankful for?'],['Testimony','What happened?'],['Reflection','What is on your heart?'],['Devotional','What did today’s reading say to you?']];
scr('write','Write',a=>{a.kind??='Reflection';return body(`<div class="sugg">${KINDS.map(([k])=>B('wkind',k,{x:k,k:'chip',p:a.kind===k})).join('')}</div>${a.ref?`<p class="soft">On ${esc(a.ref)}</p>`:''}${field('text',a,KINDS.find(k=>k[0]===a.kind)?.[1]||'Your words',9)}
  <div class="row2" style="margin-top:8px">${B('dictate','Speak instead',{k:'chip',i:'song'})}<span class="soft">Saved only when you tap Keep.</span></div>`)+`<div class="foot">${B('keepNote','Keep',{k:'green wide',i:'check'})}</div>`;},{close:true});
DO.wkind=k=>{UI.top.args.kind=k;UI.paint();};DO.write=k=>UI.go('write',{kind:k});DO.dictate=()=>UI.toast('Speaking works in the app, not in this prototype');
DO.keepNote=()=>{const a=UI.top.args,t=(a.text||'').trim();if(!t)return UI.toast('Write a line first');
  if(a.kind==='Testimony'){return UI.replace('studio',{step:2,happened:t});}
  if(a.kind==='Prayer request'){F().requests.unshift({id:uid(),title:t.split('\n')[0].slice(0,50),body:t,d:TODAY,answered:null});light();DB.save();}else addNote(a.kind,t.split('\n')[0].slice(0,44),t,a.ref||'');
  UI.toast(a.kind==='Prayer request'?'A candle in the prayer garden':'Kept in your journal');UI.back();refresh();};
scr('journal','Your journal',a=>body(`${field('q',a,'Search your journal')}<div id="found">${journalList(a)}</div>`),{close:true,bind(n,a){n.querySelector('input').addEventListener('input',e=>{a.q=e.target.value;n.querySelector('#found').innerHTML=journalList(a);});}});
const journalList=a=>{const q=(a.q||'').toLowerCase();return F().notes.filter(n=>(n.title+' '+n.body+' '+n.ref).toLowerCase().includes(q)).map(n=>link('note',n.id,n.title,[n.kind,fmt(n.d),n.ref].filter(Boolean).join(' · '))).join('')||'<p class="soft">Nothing found.</p>';};
DO.note=id=>UI.go('note',{id});
scr('note',a=>F().notes.find(n=>n.id===a.id).kind,a=>{const n=F().notes.find(x=>x.id===a.id);return body(`<h2>${esc(n.title)}</h2><p class="soft">${fmt(n.d)}${n.ref?' · '+esc(n.ref):''}</p><p class="serif" style="font-size:17.5px;line-height:1.7;white-space:pre-line">${esc(n.body)}</p>`);});

/* ---------- the week, ten quiet minutes, settings ---------- */
scr('week','Your week',()=>{const n=week().filter(d=>d.on).length;return body(`${lamps()}<h2>${n} of 7 days</h2><p>A lamp is lit for any day you read, prayed or wrote. A quiet day costs nothing.</p>
  ${F().carry?label('Carrying this week')+`<p class="quote">${esc(F().carry)}</p>`:''}${label('Look back')}${link('journal','','Your journal',F().notes.length+' entries')}${link('allStones','','Stones of remembrance',F().stones.length+' stories')}`);},{close:true});
DO.journal=()=>UI.go('journal',{});DO.allStones=()=>UI.go('stones',{});
scr('quiet','Ten quiet minutes',a=>{const v=votd();return body(steps(4,a.step)+[
  `<div class="breathe" aria-hidden="true"></div><h2 class="center">Be still</h2><p class="center soft">Breathe with the circle for as long as you like.</p>`,
  `<h2 class="center">Read</h2><p class="big">“${esc(v.text)}”</p><p class="center soft">${vref(v.ref,v.n)}</p><div class="row2" style="justify-content:center">${B('read','The whole passage',{x:v.ref,k:'chip',i:'book'})}</div>`,
  `<h2 class="center">Pray</h2><p class="center">${waiting().length?'Hold these people for a moment.':'Pray for whoever comes to mind.'}</p>${waiting().slice(0,3).map(personRow).join('')}`,
  `<h2 class="center">One line</h2><p class="center">What will you take with you?</p>${field('line',a,'Optional',3)}`][a.step])+`<div class="foot">${B('qNext',['Read','Pray','Last thing','Amen'][a.step],{k:'green wide'})}</div>`;},{theme:'vigil',close:true});
DO.qNext=()=>{const a=UI.top.args;if(a.step<3){a.step++;return UI.paint();}if((a.line||'').trim())addNote('Reflection',a.line.trim().slice(0,44),a.line,votd().ref);else light();UI.closeAll(()=>{travel('morning');paint();chime();});};
scr('settings','This space',()=>body(`<div class="card2">${toggle('setting','lock',F().lock,'Lock my faith space','Ask for your fingerprint before it opens')}${toggle('setting','personal',F().personal,'Personal touch','Let devotionals draw on your sermons and prayer list. Off by default')}</div>
  <div class="card2"><h3>What Zuri will not do</h3><p class="soft">Speak for God, say what a passage means for you, or write your answer in a study.</p></div>${B('reset','Start again with sample data',{k:'chip'})}`),{close:true});
DO.setting=k=>{F()[k]=!F()[k];DB.save();UI.paint();paint();};
DO.reset=()=>{DB.reset();UI.closeAll();paint();UI.toast('Sample data is back');};
SCREENS.locked={theme:'vigil',back:()=>true};
SCREENS.locked.view=()=>body(`<div class="center" style="padding-top:120px"><div class="seal" style="margin:0 auto 20px">${icon('lock')}</div><h2>Your faith space is locked</h2><p class="soft">In the app this asks for your fingerprint.</p></div>`)+`<div class="foot">${B('unlock','Unlock',{k:'green wide'})}</div>`;
DO.unlock=()=>{UI.pop();UI.unguard();};

/* ---------- pray, write or find: one box for everything ---------- */
const openCommand=(q='')=>{const s=UI.go('command',{q});s.node.querySelector('textarea')?.focus();};
const searchAll=q=>{const t=q.toLowerCase().trim();if(t.length<2)return[];const has=s=>s.toLowerCase().includes(t),out=[];
  for(const[r,[first,list]]of Object.entries(BIBLE)){if(has(r))out.push(link('read',r,r,'Passage'));else list.forEach((v,i)=>has(v)&&out.length<4&&out.push(link('read',r,vref(r,first+i),v.slice(0,70))));}
  F().people.filter(p=>has(p.name+' '+p.note)).forEach(p=>out.push(link('person',p.id,p.name,'On your prayer list')));
  F().requests.filter(r=>has(r.title+' '+r.body)).forEach(r=>out.push(link('request',r.id,r.title,'Prayer request')));
  F().stones.filter(s=>has(s.title+' '+s.happened+' '+s.situation)).forEach(s=>out.push(link('stone',s.id,s.title,'Testimony')));
  F().sermons.filter(m=>has(m.title+' '+m.transcript.map(x=>x[1]).join(' '))).forEach(m=>out.push(link('sermon',m.id,m.title,'Sermon')));
  F().notes.filter(n=>has(n.title+' '+n.body)).forEach(n=>out.push(link('note',n.id,n.title,n.kind)));return out.slice(0,8);};
function results(a){const q=(a.q||'').trim(),t=q.toLowerCase();
  if(!q)return `${label('Start')}${link('quiet','','Ten quiet minutes','Be still, read, pray, one line')}${link('prayNow','','Pray with me',waiting().length+' people waiting')}${link('newNote','','Write','Prayer, thanks, testimony, reflection')}${link('allBooks','','Open the Word','Or tell it how you feel')}
    ${label('Find')}${link('journal','','Your journal','')}${link('allPrayers','','Prayer list','')}${link('allSermons','','Sermons','')}${link('allStones','','Stones of remembrance','')}${link('settings','','This space','Lock and privacy')}`;
  const feel=FEELINGS.find(([f])=>t.includes(f.toLowerCase())),who=t.match(/^pray for (.+)/);let out='';
  if(who){const name=q.slice(9).trim(),p=F().people.find(x=>x.name.toLowerCase()===name.toLowerCase());out+=p?link('person',p.id,'Pray for '+p.name,p.note):`<div class="card2"><h3>${esc(name)}</h3><p class="soft">Not on your list yet.</p>${B('cmdAdd','Add to my lanterns',{x:name,k:'green wide',i:'plus'})}</div>`;}
  if(feel)out+=`<div class="card2"><h3>When you feel ${feel[0].toLowerCase()}</h3><p class="quote">“${esc(BIBLE[feel[1]][1][0])}”</p>${B('read','Read '+feel[1],{x:feel[1],k:'green wide'})}</div>`;
  const found=searchAll(q);if(found.length)out+=label('Found')+found.join('');
  if(!who)out+=`${label('Or keep it')}<div class="row2">${B('cmdWrite','Write it down',{x:'Reflection',k:'chip',i:'pen'})}${B('cmdWrite','Ask for prayer',{x:'Prayer request',k:'chip',i:'plus'})}</div>`;return out;}
scr('command','Pray, write or find',a=>body(`${field('q',a,'“I feel anxious”, “pray for Mum”, “vine”…',2)}<div id="cmdr">${results(a)}</div>`),{close:true,bind(n,a){const t=n.querySelector('textarea');t.addEventListener('input',()=>{a.q=t.value;n.querySelector('#cmdr').innerHTML=results(a);});}});
DO.quiet=()=>UI.go('quiet',{step:0});DO.prayNow=()=>startPrayer();DO.newNote=()=>UI.go('write',{});DO.allBooks=()=>UI.go('books',{});DO.allPrayers=()=>UI.go('prayers',{});DO.allSermons=()=>UI.go('sermons',{});DO.settings=()=>UI.go('settings',{});
DO.cmdAdd=n=>{const id=uid();F().people.push({id,name:n,note:'',last:ago(1),count:0});DB.save();chime();UI.replace('person',{id});paint();};
DO.cmdWrite=kind=>UI.replace('write',{kind,text:UI.top.args.q});
