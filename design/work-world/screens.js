'use strict';
/* The pages that open over the town. Everything you can touch in 3D is also reachable here by button. */
const needs=()=>{const out=[];
  if(phase==='after'&&!W().wrapped)out.push({t:'Review Harbor sync',s:findings().length+' things Zuri heard',c:'#e8a33a',go:['wrap','']});
  for(const t of iOwe().filter(t=>diff(t.due||plus(9))<=0))out.push({t:t.title,s:'You told '+first(t.to)+' · '+when(t.due),c:late(t)?'#d9453b':'#e8a33a',go:['task',t.id]});
  for(const t of owedMe().filter(late))out.push({t:'Chase '+first(t.owner)+': '+t.title.toLowerCase(),s:when(t.due),c:'#4f8fd8',go:['nudge',t.id]});
  return out;};
const refresh=()=>{repaintTown();if(UI.top)UI.paint();};
const tick=t=>`<button class="tick" role="checkbox" aria-checked="${t.done}" aria-label="Done: ${esc(t.title)}" data-do="tick" data-x="${t.id}"><i>${icon('check')}</i></button>`;
const meta=t=>[proj(t.project)?.name,t.owner!=='me'?first(t.owner)+' owes you':t.to?'for '+first(t.to):null,t.due&&!t.done?when(t.due):null].filter(Boolean).join(' · ');
const row=t=>`<div class="it ${t.done?'off':''}">${t.type==='task'?tick(t):`<span class="pill" style="background:${t.type==='decision'?'#3f9a52':'#8a66cc'};margin:0 6px">${t.type==='decision'?'Decided':'?'}</span>`}<button class="open" data-do="task" data-x="${t.id}"><b>${esc(t.title)}</b><small class="${!t.done&&late(t)?'late':''}">${esc(meta(t))}</small></button></div>`;
const rows=(list,empty)=>list.length?list.map(row).join(''):`<p class="soft">${empty}</p>`;
const link=(act,x,title,line,c)=>`<button class="item" data-do="${act}" data-x="${esc(x)}">${c?`<i class="dot" style="background:${c}"></i>`:''}<span class="grow"><b>${esc(title)}</b><small>${esc(line||'')}</small></span>${icon('right')}</button>`;
const field=(k,a,ph,rowsN)=>rowsN?`<textarea rows="${rowsN}" data-f="${k}" aria-label="${esc(ph)}" placeholder="${esc(ph)}">${esc(a[k]||'')}</textarea>`:`<input type="text" data-f="${k}" aria-label="${esc(ph)}" placeholder="${esc(ph)}" value="${esc(a[k]||'')}" autocomplete="off">`;

const openProject=id=>UI.go('project',{id,tab:'now'}),openTask=id=>UI.go('task',{id}),openCommand=(q='')=>{const s=UI.go('command',{q});s.node.querySelector('input')?.focus();},openPaste=(pid)=>UI.go('paste',{pid,text:''});
const openBrief=()=>{const m=nextMeet();m?UI.go('prep',{id:m.id}):UI.go('plan');};
DO.project=openProject;DO.task=openTask;DO.person=id=>UI.go('person',{id});DO.note=id=>UI.go('write',{id});DO.nudge=id=>UI.go('nudge',{id});DO.wrap=()=>UI.go('wrap',{});
DO.go=id=>UI.closeAll(()=>travel(id));
DO.tick=id=>{const t=item(id);if(!t)return;const done=!t.done,f=apply([{set:id,to:{done,doneAt:done?TODAY:null}}],null,t.project);if(done){chime();UI.toast(t.to&&t.owner==='me'?'Promise kept. '+first(t.to)+' will like that.':'Done');}refresh();};
DO.undo=id=>{undo(id);UI.toast('Undone');refresh();};

/* ---------- ask or add: one box for everything ---------- */
function answer(q){const t=q.toLowerCase(),p=findProject(q);
  if(/owe|promis/.test(t))return {say:`You owe ${iOwe().length}. ${owedMe().length} are owed to you.`,list:[...iOwe(),...owedMe()]};
  if(/waiting|chase/.test(t))return {say:'Waiting on others:',list:owedMe()};
  if(/late|overdue|risk/.test(t))return {say:openT(late).length+' late.',list:openT(late)};
  if(p&&/where|status|how|stand|going/.test(t)){const s=stats(p.id);return {say:`${p.name}: ${p.where} ${s.done} of ${s.total} tasks done. ${HEALTH[s.health][1]}: ${s.why}.`,list:openT(i=>i.project===p.id).slice(0,3),project:p.id};}
  if(/decide|decision/.test(t))return {say:'What has been decided:',list:W().items.filter(i=>i.type==='decision'&&(!p||i.project===p.id))};
  if(/next meeting|today/.test(t)){const m=nextMeet();return {say:m?`${m.title} at ${m.time} with ${m.who.map(first).join(' and ')}.`:'Nothing else today.',list:[]};}
  return null;}
const searchAll=q=>{const t=q.toLowerCase().trim();if(t.length<2)return [];const has=s=>s.toLowerCase().includes(t);
  return [...W().projects.filter(p=>has(p.name)).map(p=>link('project',p.id,p.name,'Project',p.color)),...W().people.filter(p=>has(p.name)).map(p=>link('person',p.id,p.name,p.role,p.dress)),
    ...W().items.filter(i=>has(i.title)).map(row),...W().notes.filter(n=>has(n.title+' '+n.body)).map(n=>link('note',n.id,n.title,'Note · '+(proj(n.project)?.name||'Loose')))].slice(0,8);};
function commandResults(a){const q=(a.q||'').trim();
  if(!q)return `<span class="label">Try</span><div class="row2">${['What do I owe?','What’s late?','Where is Harbor?','What did we decide?'].map(s=>B('cmd_ask',s,{x:s,k:'chip'})).join('')}</div><span class="label">Do</span>${link('cmd_paste','','Hand Zuri a paste','Notes, an email, a chat. It gets sorted.')}${link('cmd_plan','','Plan my day','One card at a time')}${link('wrap','','Wrap up the last meeting','Review what Zuri heard')}${link('cmd_friday','','Friday wrap','What moved, and an update to send')}${link('cmd_reset','','Reset the sample data','Start the preview again')}`;
  if(q.length>140||q.split('\n').length>2)return `<div class="card2"><h3>That looks like a paste</h3><p class="soft">Zuri can sort it into tasks, decisions and notes.</p>${B('cmd_sort','Sort it',{k:'green wide'})}</div>`;
  const x=answer(q),found=searchAll(q),p=parseQuick(q),asks=/\?$|^(what|where|who|when|how|which)\b/i.test(q);
  let out='';
  if(x)out+=`<div class="bubbleline">${esc(x.say)}</div>${x.list.map(row).join('')}${x.project?link('project',x.project,'Open the project',''):''}`;
  if(!asks&&p.title)out+=`<span class="label">Add a task</span><div class="card2"><b>${esc(p.title)}</b><div class="chips"><span>${p.due?when(p.due)+(p.time?' '+p.time:''):'No date'}</span><span>${proj(p.project)?.name||'No project: goes to Loose'}</span>${p.who?`<span>for ${first(p.who)}</span>`:''}${p.pr?`<span>Priority ${p.pr}</span>`:''}</div>${B('cmd_add','Add task',{k:'green wide',i:'plus'})}</div>`;
  if(found.length)out+=`<span class="label">Found</span>${found.join('')}`;
  return out||'<p class="soft">Nothing matches yet. The app would ask Zuri here.</p>';}
SCREENS.command={theme:'paper',view:a=>bar('Ask or add','',{close:true})+`<div class="body">${field('q',a,'Call Maya tomorrow 3pm #harbor  ·  or ask',2)}<p class="soft">Dates, #project, @person and !1 are read as you type.</p><div id="cmdr">${commandResults(a)}</div></div>`,
  bind(n,a){const t=n.querySelector('textarea');t.addEventListener('input',()=>{a.q=t.value;n.querySelector('#cmdr').innerHTML=commandResults(a);});t.addEventListener('keydown',e=>{if(e.key==='Enter'&&!e.shiftKey){e.preventDefault();const p=parseQuick(a.q||'');if(!answer(a.q||'')&&!/\?$/.test(a.q)&&p.title)DO.cmd_add();}});}};
DO.cmd_ask=q=>{UI.top.args.q=q;UI.paint();};
DO.cmd_add=()=>{const a=UI.top.args,p=parseQuick(a.q||'');if(!p.title)return;apply([{add:{type:'task',title:p.title,project:p.project,due:p.due,to:p.who,pr:p.pr}}],null,p.project);a.q='';chime();UI.toast('Added'+(p.project?' to '+proj(p.project).name:' to Loose'));refresh();};
DO.cmd_paste=()=>openPaste();DO.cmd_plan=()=>UI.go('plan');DO.cmd_friday=()=>UI.go('friday',{});DO.cmd_sort=()=>{const text=UI.top.args.q;UI.replace('paste',{text});DO.paste_read();};
DO.cmd_reset=()=>{DB.reset();UI.closeAll();repaintTown();UI.toast('Sample data is back');};

/* ---------- hand Zuri a paste ---------- */
SCREENS.paste={theme:'seed',view(a){
  if(a.filed){const f=W().feed.find(x=>x.id===a.filed);return bar('Filed','',{close:true})+`<div class="body"><div class="hero2"><h2>${f.ops.length} things filed</h2><p>Into ${esc(proj(f.project).name)}.</p>${B('paste_done','Watch them land')}</div>${f.undone?'<p class="soft">Undone. Nothing was changed.</p>':B('undo','Undo all of it',{x:f.id,k:'wide'})}</div>`;}
  if(a.read){const n=a.read.out.filter(o=>!o.off).length,p=proj(a.read.project);
    return bar('Check before filing')+`<div class="body"><p>I read this as a meeting write-up for <b>${esc(p.name)}</b>. ${p.locked?'':'Untick anything that’s wrong.'}</p><div class="sugg">${W().projects.map(q=>B('paste_proj',q.short,{x:q.id,k:'chip',p:q.id===a.read.project})).join('')}</div>
      ${a.read.out.map((o,i)=>`<div class="it ${o.off?'off':''}"><button class="tick" role="checkbox" aria-checked="${!o.off}" aria-label="Keep ${esc(o.title)}" data-do="paste_tog" data-x="${i}"><i>${icon('check')}</i></button><button class="open" data-do="paste_tog" data-x="${i}"><b>${esc(o.title)}</b><small>${o.label}${o.due?' · '+when(o.due):''}${o.who&&o.who!=='me'?' · '+first(o.who):''}</small><small><i>${esc(o.src)}</i></small></button></div>`).join('')}</div>
      <div class="foot">${B('paste_file',n?'File '+n:'Nothing to file',{k:'green wide',i:'check'})}</div>`;}
  const left=50-W().pasteUsed;return bar('Hand Zuri a paste','',{close:true})+`<div class="body"><p>Meeting notes, an email, a chat, an answer from another AI tool. Zuri reads it against your projects.</p>${field('text',a,'Paste here',9)}<div class="row2 between" style="margin-top:8px">${B('paste_sample','Use a sample',{k:'chip'})}<span class="soft">${left} of 50 free pastes left this month</span></div><p class="soft">This preview reads with simple rules in your browser. In the app, Zuri reads it in the cloud.</p></div><div class="foot">${B('paste_read','Sort it',{k:'green wide'})}</div>`;}};
DO.paste_sample=()=>{UI.top.args.text=SAMPLE;UI.paint();};
DO.paste_read=()=>{const a=UI.top.args;if(!(a.text||'').trim())return UI.toast('Paste something first');const r=readPaste(a.text,a.pid);if(a.pid)r.project=a.pid;
  if(!r.out.length)return UI.toast('Nothing to sort in that');if(proj(r.project).locked)return UI.toast('You locked this project. Unlock it to send text to Zuri.');
  W().pasteUsed=Math.min(50,W().pasteUsed+1);DB.save();a.read=r;
  if(proj(r.project).dial==='safe'){const adds=r.out.filter(o=>o.change.add),f=apply(adds.map(o=>o.change),`Filed ${adds.length} new things from a paste`,r.project);const edits=r.out.filter(o=>o.change.set);if(edits.length){r.out=edits;UI.toast(adds.length+' filed. Edits wait for you.');}else{a.filed=f.id;fly(r.project,adds.length);}}
  UI.paint();};
DO.paste_tog=i=>{const o=UI.top.args.read.out[+i];o.off=!o.off;UI.paint();};
DO.paste_proj=id=>{const a=UI.top.args;a.read.project=id;a.read.out.forEach(o=>{if(o.change.add)o.change.add.project=id;});a.read.out=a.read.out.filter(o=>!o.change.set||item(o.change.set).project===id);UI.paint();};
DO.paste_file=()=>{const a=UI.top.args,keep=a.read.out.filter(o=>!o.off);if(!keep.length)return;const f=apply(keep.map(o=>o.change),`Filed ${keep.length} things from a paste`,a.read.project);a.filed=f.id;fly(a.read.project,keep.length);chime();refresh();};
const fly=(pid,n)=>{const i=W().projects.findIndex(p=>p.id===pid);pendingFly=Array.from({length:Math.min(n,7)},()=>i);};
DO.paste_done=()=>UI.closeAll(()=>travel('post'));

/* ---------- a project ---------- */
SCREENS.project={theme:'paper',view(a){const p=proj(a.id),s=stats(p.id),mine=W().items.filter(i=>i.project===p.id),tabs={now:'Now',work:'All work',people:'People',zuri:'Zuri'};let body='';
  if(a.tab==='now'){const next=openT(i=>i.project===p.id)[0],m=W().meetings.find(m=>m.project===p.id&&m.state!=='done');
    body=`<div class="card2"><div class="row2 between"><span class="pill" style="background:${HEALTH[s.health][0]}">${HEALTH[s.health][1]}</span><span class="soft">${s.why}</span></div><div class="bars" role="img" aria-label="${Math.round(s.pct*100)}% done"><i style="width:${s.pct*100}%;background:${p.color}"></i></div><p class="soft">${s.done} of ${s.total} tasks · due ${when(p.due)}</p><p>${esc(p.where)}</p></div>
    ${next?`<span class="label">Next move</span>${row(next)}`:''}${m?`<span class="label">Next meeting</span>${link('prep',m.id,m.title,(m.day?'Tomorrow ':'Today ')+m.time+' · Prepare')}`:''}
    ${s.q.length?`<span class="label">Still open</span>${s.q.map(row).join('')}`:''}<span class="label">Share it</span>${link('page',p.id,'Make a status page','A clean page you can send')}`;}
  if(a.tab==='work')body=`<span class="label">Open</span>${rows(openT(i=>i.project===p.id),'Nothing open.')}<span class="label">Decisions and questions</span>${rows(mine.filter(i=>i.type!=='task'),'None yet.')}<span class="label">Done</span>${rows(mine.filter(i=>i.type==='task'&&i.done),'Nothing yet.')}<span class="label">Notes</span>${W().notes.filter(n=>n.project===p.id).map(n=>link('note',n.id,n.title,n.body.slice(0,50))).join('')}`;
  if(a.tab==='people'){const ids=[...new Set(mine.flatMap(i=>[i.owner,i.to]).concat(W().meetings.filter(m=>m.project===p.id).flatMap(m=>m.who)))].filter(x=>x&&x!=='me');body=ids.map(id=>link('person',id,person_(id).name,person_(id).role,person_(id).dress)).join('')||'<p class="soft">Nobody yet.</p>';}
  if(a.tab==='zuri')body=`<span class="label">How much Zuri does here</span><div class="row2">${Object.entries(DIALS).map(([k,v])=>B('dial',v[0],{x:k,k:'chip',p:p.dial===k})).join('')}</div><p class="soft">${DIALS[p.dial][1]}</p>
    ${toggle('lock','',p.locked,'Lock this project','Nothing from it is sent to the cloud, so Zuri can’t read it.')}<span class="label">What Zuri did</span>${W().feed.filter(f=>f.project===p.id).map(f=>`<div class="it ${f.undone?'off':''}"><span class="open" style="flex:1;padding:8px"><b>${esc(f.text)}</b><small>${f.at}${f.undone?' · undone':''}</small></span>${f.ops.length&&!f.undone?B('undo','Undo',{x:f.id,k:'link'}):''}</div>`).join('')||'<p class="soft">Nothing yet.</p>'}`;
  return bar(esc(p.name))+`<div class="body"><p class="soft">${esc(p.goal)}</p><div class="sugg">${Object.entries(tabs).map(([k,v])=>B('ptab',v,{x:k,k:'chip',p:a.tab===k})).join('')}</div><div style="height:10px"></div>${body}</div><div class="foot">${B('padd','Add or ask',{x:p.id,k:'',i:'plus'})}${B('ppaste','Paste into it',{x:p.id,k:'green'})}</div>`;}};
DO.ptab=t=>{UI.top.args.tab=t;UI.paint();};DO.dial=k=>{proj(UI.top.args.id).dial=k;DB.save();UI.paint();};DO.lock=()=>{const p=proj(UI.top.args.id);p.locked=!p.locked;DB.save();refresh();};
DO.padd=id=>openCommand(' #'+id);DO.ppaste=id=>openPaste(id);DO.prep=id=>UI.go('prep',{id});DO.page=id=>UI.go('page',{id});

SCREENS.page={theme:'lamp',view(a){const p=proj(a.id),s=stats(p.id),dec=W().items.filter(i=>i.project===p.id&&i.type==='decision');
  return bar('Status page')+`<div class="body"><div class="leaf" style="margin:0 0 12px"><span class="kind">STATUS · ${new Date().toLocaleDateString('en-GB',{day:'numeric',month:'long'}).toUpperCase()}</span><h1>${esc(p.name)}</h1><p class="meta">${HEALTH[s.health][1]} · ${s.done} of ${s.total} done · due ${when(p.due)}</p><p>${esc(p.where)}</p>${a.short?'':`<h3>Decided</h3>${dec.map(d=>`<p>• ${esc(d.title)}</p>`).join('')||'<p>Nothing new.</p>'}<h3>Next</h3>${openT(i=>i.project===p.id).slice(0,3).map(t=>`<p>• ${esc(t.title)} (${first(t.owner)}, ${when(t.due).toLowerCase()})</p>`).join('')}`}</div></div><div class="foot">${B('page_len',a.short?'Full version':'Make it shorter',{k:''})}${B('copy_page','Copy',{k:'green'})}</div>`;}};
DO.page_len=()=>{UI.top.args.short=!UI.top.args.short;UI.paint();};
const copy=text=>{navigator.clipboard?.writeText(text).then(()=>UI.toast('Copied'),()=>UI.toast('Select the text to copy it'))??UI.toast('Select the text to copy it');};
DO.copy_page=()=>copy(UI.top.node.querySelector('.leaf').innerText);

/* ---------- a task, a decision or a question ---------- */
SCREENS.task={theme:'paper',view(a){const t=item(a.id);if(!t)return bar('Gone')+'<div class="body"><p>This was undone.</p></div>';const isT=t.type==='task';
  return bar(isT?(t.owner!=='me'?'Owed to you':t.to?'Your promise':'Task'):t.type==='decision'?'Decision':'Question')+`<div class="body">${row(t)}${t.src?`<span class="label">Where it came from</span><blockquote>${esc(t.src)}</blockquote>`:''}
    ${isT&&!t.done?`<span class="label">When</span><div class="row2">${[['Today',0],['Tomorrow',1],['In 3 days',3],['Next week',7]].map(([l,n])=>B('due',l,{x:n,k:'chip',p:t.due===plus(n)})).join('')}</div>`:''}
    <span class="label">Project</span><div class="row2">${W().projects.map(p=>B('move',p.short,{x:p.id,k:'chip',p:p.id===t.project})).join('')}</div>
    ${isT&&!t.done&&(t.to||t.owner!=='me')?`<span class="label">Keep it moving</span>${link('nudge',t.id,t.owner==='me'?'Tell '+first(t.to)+' where it is':'Nudge '+first(t.owner),'Zuri drafts the message')}`:''}
    ${t.type==='question'&&!t.done?`<span class="label">Settle it</span>${field('ans',a,'The answer is…')}<div style="height:8px"></div>${B('settle','Record the decision',{k:'green wide'})}`:''}</div>`;}};
DO.due=n=>{apply([{set:UI.top.args.id,to:{due:plus(+n)}}],null);refresh();};DO.move=p=>{apply([{set:UI.top.args.id,to:{project:p}}],null,p);refresh();};
DO.settle=()=>{const a=UI.top.args;if(!(a.ans||'').trim())return UI.toast('Write the answer first');const t=item(a.id);apply([{set:t.id,to:{type:'decision',title:a.ans.trim(),src:'Settles: '+t.title}}],null,t.project);chime();refresh();};

SCREENS.nudge={theme:'lamp',view(a){const t=item(a.id),them=t.owner==='me'?t.to:t.owner;
  a.msg??=t.owner==='me'?`Hi ${first(them)}, a quick one: “${t.title.toLowerCase()}” is mine and still on my list. You’ll have it ${late(t)?'by tomorrow. Sorry for the wait':'on time'}.`:`Hi ${first(them)}, how is “${t.title.toLowerCase()}” going? ${late(t)?'It was due '+when(t.due).toLowerCase().replace(' days late',' days ago')+'.':''} Tell me if anything is in the way.`;
  return bar('A message for '+first(them))+`<div class="body">${field('msg',a,'Message',6)}<p class="soft">A draft. Nothing is sent until you send it.</p></div><div class="foot">${B('copy_msg','Copy',{k:'green wide'})}</div>`;}};
DO.copy_msg=()=>copy(UI.top.args.msg);

SCREENS.person={theme:'seed',view(a){const p=person_(a.id),owe=iOwe().filter(t=>t.to===p.id),owes=openT(t=>t.owner===p.id),m=W().meetings.find(m=>m.who.includes(p.id)&&m.state!=='done');
  return bar(esc(p.name))+`<div class="body"><p class="soft">${esc(p.role)}</p>${m?`<div class="hero2"><h2>${m.title}</h2><p>${m.day?'Tomorrow':'Today'} at ${m.time}</p>${B('prep','Prepare',{x:m.id})}</div>`:''}<span class="label">You owe ${first(p.id)}</span>${rows(owe,'Nothing. Lovely.')}<span class="label">${first(p.id)} owes you</span>${rows(owes,'Nothing open.')}</div>`;}};

/* ---------- meetings: before, during, after ---------- */
SCREENS.prep={theme:'night',view(a){const m=W().meetings.find(x=>x.id===a.id),p=proj(m.project),agenda=W().agenda[m.id]||[];
  return bar('Prepare')+`<div class="body"><div class="hero2"><h2>${m.title}</h2><p>${m.day?'Tomorrow':'Today'} ${m.time} · ${m.who.map(first).join(', ')}</p><p>${esc(p.where)}</p></div>
    <span class="label">Settle before you leave</span>${rows([...stats(p.id).q,...openT(t=>t.project===p.id&&(late(t)||m.who.includes(t.owner)))],'Nothing outstanding.')}
    <span class="label">Your agenda</span>${agenda.map((x,i)=>`<div class="it"><span style="flex:1;padding:10px">${i+1}. ${esc(x)}</span>${B('ag_del','',{x:i,k:'ib',i:'close',a:'Remove'})}</div>`).join('')}<div class="row2"><div class="grow">${field('ag',a,'Add a point')}</div>${B('ag_add','',{k:'ib',i:'plus',a:'Add point'})}</div>
    ${p.locked?'<p class="soft">You locked this project, so Zuri can’t rehearse it. Unlock it on the project’s Zuri tab.</p>':`<div style="height:12px"></div>${B('grill','Grill me',{x:m.id,k:'wide',i:'chat'})}`}</div>
    <div class="foot">${B('live','Start the meeting',{x:m.id,k:'gold wide',i:'play'})}</div>`;}};
DO.ag_add=()=>{const a=UI.top.args,v=(a.ag||'').trim();if(!v)return;(W().agenda[a.id]??=[]).push(v);a.ag='';DB.save();UI.paint();};DO.ag_del=i=>{W().agenda[UI.top.args.id].splice(+i,1);DB.save();UI.paint();};
const hard=m=>{const p=proj(m.project),s=stats(p.id);return [s.over[0]?`“${s.over[0].title}” is late. What happened, and when will it land?`:'What has moved since we last spoke?',s.q[0]?.title||'What could still stop this?',`If ${p.name} slips a week, what do you cut?`];};
DO.grill=id=>UI.go('grill',{id,said:[]});
SCREENS.grill={theme:'night',view(a){const m=W().meetings.find(x=>x.id===a.id),q=hard(m),n=a.said.length;
  return bar('Grill me')+`<div class="body"><div class="row2"><div class="orb"><i></i></div><p class="soft grow">Three hard questions for ${m.title}. Answer as you would in the room.</p></div>${q.slice(0,n+1).map((x,i)=>`<div class="bubbleline">${esc(x)}</div>${a.said[i]?`<div class="bubbleline me">${esc(a.said[i])}</div>`:''}`).join('')}${n>=3?'<div class="card2"><h3>You’re ready</h3><p>Lead with the date you can keep. Name what you need from them.</p></div>':field('ans',a,'Your answer',3)}</div><div class="foot">${n>=3?B('back','Back to the brief',{k:'gold wide'}):B('grill_say','Answer',{k:'gold wide'})}</div>`;}};
DO.grill_say=()=>{const a=UI.top.args,v=(a.ans||'').trim();if(!v)return UI.toast('Type an answer');a.said.push(v);a.ans='';UI.paint();const b=UI.top.node.querySelector('.body');b.scrollTop=b.scrollHeight;};
DO.live=id=>{UI.replace('live',{id,t0:Date.now(),marks:[]});};
SCREENS.live={theme:'night',view(a){const m=W().meetings.find(x=>x.id===a.id);return bar(m.title,'',{close:true})+`<div class="body center"><h2 id="clk">00:00</h2><p class="soft">Preview: nothing is being recorded.</p><div class="wave">${Array.from({length:19},(_,i)=>`<i style="animation-delay:-${i*137%700}ms"></i>`).join('')}</div><span class="label">Mark a moment</span><div class="row2" style="justify-content:center">${['Decision','Task','Question','Important'].map(k=>B('mark',k,{x:k,k:'chip'})).join('')}</div>${a.marks.map(x=>`<div class="it"><span style="flex:1;padding:10px;text-align:left">${x}</span></div>`).join('')}</div><div class="foot">${B('end','End and review',{x:m.id,k:'gold wide',i:'check'})}</div>`;},
  bind(n,a,s){const f=()=>{const e=n.querySelector('#clk'),v=Math.floor((Date.now()-a.t0)/1000);if(e)e.textContent=String(v/60|0).padStart(2,'0')+':'+String(v%60).padStart(2,'0');};f();const i=setInterval(f,1000);s.off.push(()=>clearInterval(i));}};
DO.mark=k=>{const a=UI.top.args,v=Math.floor((Date.now()-a.t0)/1000);a.marks.push(`${k} at ${v/60|0}:${String(v%60).padStart(2,'0')}`);beep(660,.15);UI.paint();};
DO.end=id=>{const m=W().meetings.find(x=>x.id===id);m.state='done';const n=W().meetings.find(x=>x.state==='later');if(n)n.state='next';W().wrapped=false;DB.save();setPhase('after');UI.replace('wrap',{});};
SCREENS.wrap={theme:'lamp',view(a){
  if(W().wrapped&&!a.filed)return bar('Wrap-up','',{close:true})+`<div class="body center"><h2>All reviewed</h2><p class="soft">Harbor sync is filed.</p></div>`;
  const all=findings(),i=a.i||0;a.keep??=[];
  if(a.filed)return bar('Wrap-up','',{close:true})+`<div class="body"><div class="hero2"><h2>${a.keep.length} kept, ${all.length-a.keep.length} skipped</h2><p>Filed in Harbor Clinic bookings.</p>${B('go','See the promises',{x:'promises'})}</div>${a.keep.length&&!W().feed.find(f=>f.id===a.filed).undone?B('undo','Undo',{x:a.filed,k:'wide'}):''}</div>`;
  const f=all[i];return bar('Harbor sync: wrap-up','',{close:true})+`<div class="body"><p class="soft">${i+1} of ${all.length}. Nothing is kept without your tap.</p><div class="bars"><i style="width:${i/all.length*100}%;background:var(--green)"></i></div><div class="card2" style="min-height:220px"><span class="pill" style="background:#4a4fa8">${f.type}</span><h2 style="margin-top:12px">${esc(f.title)}</h2>${f.due?`<p>${first(f.owner)} · ${when(f.due)}</p>`:''}<blockquote>${esc(f.src)}</blockquote></div></div><div class="foot">${B('skip','Skip',{k:''})}${B('keep','Keep',{k:'green',i:'check'})}</div>`;}};
const step=keep=>{const a=UI.top.args,all=findings(),f=all[a.i||0];if(keep){const{k,...it}=f;a.keep.push({add:{...it,project:'harbor'}});}a.i=(a.i||0)+1;
  if(a.i>=all.length){const r=apply(a.keep,`Kept ${a.keep.length} things from Harbor sync`,'harbor');a.filed=r.id;W().wrapped=true;DB.save();chime();repaintTown();}UI.paint();};
DO.keep=()=>step(true);DO.skip=()=>step(false);

/* ---------- plan my day, notes, Friday ---------- */
SCREENS.plan={theme:'seed',view(a){a.q??=openT(t=>t.owner==='me'&&t.due&&diff(t.due)<=2).map(t=>t.id);a.i??=0;const t=item(a.q[a.i]);
  if(!t)return bar('Plan my day','',{close:true})+`<div class="body center"><h2>Your day is set</h2><p class="soft">${openT(t=>t.owner==='me'&&t.due===TODAY).length} for today.</p>${B('go','See the promises',{x:'promises',k:'green'})}</div>`;
  return bar('Plan my day','',{close:true})+`<div class="body"><p class="soft">${a.i+1} of ${a.q.length}</p><div class="card2" style="min-height:200px"><span class="pill" style="background:${proj(t.project)?.color||'#777'}">${proj(t.project)?.short||'LOOSE'}</span><h2 style="margin-top:14px">${esc(t.title)}</h2><p class="${late(t)?'late':'soft'}">${when(t.due)}${t.to?' · promised to '+first(t.to):''}</p></div></div><div class="foot">${B('pl','Today',{x:0,k:'green'})}${B('pl','Tomorrow',{x:1})}${B('pl','Next week',{x:7})}${B('pl_done','Already done',{k:'link'})}</div>`;}};
DO.pl=n=>{const a=UI.top.args;apply([{set:a.q[a.i],to:{due:plus(+n)}}],null);a.i++;refresh();};DO.pl_done=()=>{const a=UI.top.args;apply([{set:a.q[a.i],to:{done:true,doneAt:TODAY}}],null);a.i++;chime();refresh();};
SCREENS.library={theme:'paper',view(a){const t=(a.q||'').toLowerCase(),list=W().notes.filter(n=>(n.title+' '+n.body).toLowerCase().includes(t)&&(!a.p||n.project===a.p));
  return bar('Notes',B('note','New',{x:'',k:'link'}))+`<div class="body">${field('q',a,'Search notes')}<div class="sugg" style="margin:8px 0">${B('lib_p','All',{x:'',k:'chip',p:!a.p})}${W().projects.map(p=>B('lib_p',p.short,{x:p.id,k:'chip',p:a.p===p.id})).join('')}</div><div id="libr">${list.map(n=>link('note',n.id,n.title,(proj(n.project)?.short||'LOOSE')+' · '+n.body.slice(0,46))).join('')||'<p class="soft">No notes match.</p>'}</div></div>`;},
  bind(n,a){const i=n.querySelector('input');i.addEventListener('input',()=>{const t=i.value.toLowerCase();n.querySelector('#libr').innerHTML=W().notes.filter(x=>(x.title+' '+x.body).toLowerCase().includes(t)&&(!a.p||x.project===a.p)).map(x=>link('note',x.id,x.title,x.body.slice(0,50))).join('')||'<p class="soft">No notes match.</p>';});}};
DO.lib_p=p=>{UI.top.args.p=p;UI.paint();};
SCREENS.write={theme:'lamp',view(a){const n=W().notes.find(x=>x.id===a.id);a.title??=n?.title||'';a.text??=n?.body||'';a.p??=n?.project||'';
  return bar(n?'Note':'New note')+`<div class="body">${field('title',a,'Title')}<div style="height:8px"></div>${field('text',a,'Write, or paste',10)}<span class="label">Project</span><div class="row2">${W().projects.map(p=>B('w_p',p.short,{x:p.id,k:'chip',p:a.p===p.id})).join('')}</div><p class="soft">Zuri never edits your own words.</p></div><div class="foot">${B('w_sort','Pull out tasks',{k:''})}${B('w_save','Save',{k:'green'})}</div>`;}};
DO.w_p=p=>{UI.top.args.p=p;UI.paint();};
const saveNote=()=>{const a=UI.top.args;if(!(a.text||'').trim()&&!a.title)return false;const n=W().notes.find(x=>x.id===a.id),v={title:a.title||a.text.slice(0,40),body:a.text,project:a.p,date:TODAY};if(n)Object.assign(n,v);else{a.id=nid();W().notes.unshift({id:a.id,...v});}DB.save();return true;};
DO.w_save=()=>{if(!saveNote())return UI.toast('Nothing written yet');UI.toast('Saved');UI.back();repaintTown();};
DO.w_sort=()=>{if(!saveNote())return UI.toast('Write something first');const a=UI.top.args;UI.go('paste',{text:a.text,pid:a.p||undefined});DO.paste_read();};
SCREENS.friday={theme:'night',view(){const done=tasks(i=>i.done&&i.doneAt&&diff(i.doneAt)>-7);
  return bar('Friday wrap','',{close:true})+`<div class="body"><div class="hero2"><h2>${done.length} finished this week</h2><p>${W().streak} days in a row with something done.</p></div>${W().projects.map(p=>{const s=stats(p.id),d=done.filter(t=>t.project===p.id);return `<button class="item" data-do="project" data-x="${p.id}"><i class="dot" style="background:${HEALTH[s.health][0]}"></i><span class="grow"><b>${p.name}</b><small>${d.length} done this week · ${s.open} open · ${s.why}</small></span>${icon('right')}</button>`;}).join('')}<span class="label">Your update, drafted</span><div class="leaf" style="margin:0"><p>This week:</p>${done.map(t=>`<p>• ${esc(t.title)}</p>`).join('')}<p>Next:</p>${openT(t=>t.owner==='me').slice(0,3).map(t=>`<p>• ${esc(t.title)}</p>`).join('')}</div></div><div class="foot">${B('copy_page','Copy the update',{k:'gold wide'})}</div>`;}};
