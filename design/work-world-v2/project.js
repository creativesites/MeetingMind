'use strict';
/* The long-note half of the town: a project's page built from its notes, adding, reading, searching. */
const lastDone=()=>W().meetings.find(m=>m.id===W().last&&m.talk);
const note=id=>W().notes.find(n=>n.id===id);
const resumeNote=()=>note(W().reading)||[...W().notes].sort((a,b)=>a.ago-b.ago)[0];
const mins=w=>Math.max(1,Math.round(w/220));
const agoText=n=>n.ago===0?'today':n.ago===1?'yesterday':n.ago+' days ago';
const openNote=(id,line)=>UI.go('read',{id,line});
const openAdd=(kind='paste',pid)=>UI.go('add',{kind,pid,text:''});
const cite=r=>`<button class="cite" data-do="cite" data-x="${r.s}:${r.line}">${esc(note(r.s)?.from||'Note')} · ${esc(r.at)} ↗</button>`;
DO.cite=x=>{const[s,l]=x.split(':');openNote(s,+l);};DO.read=id=>openNote(id);
const noteRow=n=>`<button class="item" data-do="read" data-x="${n.id}"><i class="dot" style="background:${proj(n.project)?.color||'#999'}"></i><span class="grow"><b>${esc(n.title)}</b><small>${esc(n.from)} · ${agoText(n)} · ${wordCount(n.text).toLocaleString()} words, ${mins(wordCount(n.text))} min</small></span>${icon('right')}</button>`;

/* ---------- search inside whole notes ---------- */
const STOP=new Set('what when where which who how does did the and for with about that this from have will should can are was our you out get got'.split(' '));
function passages(q,pid){const terms=q.toLowerCase().split(/[^a-z0-9$]+/).filter(t=>t.length>2&&!STOP.has(t));if(!terms.length)return [];const hits=[];
  for(const n of W().notes){if(pid&&n.project!==pid)continue;let head=n.title;n.text.split('\n').forEach((l,i)=>{const h=l.match(/^#{1,4}\s+(.*)/);if(h){head=plain(h[1]);return;}
      const t=l.toLowerCase(),at=(s,x)=>new RegExp('\\b'+x.replace(/\$/g,'\\$').replace(/s$/,'')).test(s),score=terms.filter(x=>at(t,x)).length+terms.filter(x=>at(head.toLowerCase(),x)).length*.5;if(score>=1&&l.length>15)hits.push({s:n.id,line:i,at:head,text:plain(l.replace(/^[-*+]\s*(\[.\])?\s*/,'')),score,terms});});}
  return hits.sort((a,b)=>b.score-a.score).slice(0,4);}
const marked=(text,terms)=>{let h=esc(text.length>220?text.slice(0,218)+'…':text);for(const t of terms)h=h.replace(new RegExp('('+t.replace(/\$/g,'\\$')+')','gi'),'<mark>$1</mark>');return h;};
const passageRow=p=>`<div class="card2 passage"><p>${marked(p.text,p.terms)}</p>${cite(p)}</div>`;

/* ---------- the parts a page can be made of. Only the ones the notes call for appear. ---------- */
const money=v=>/^\$?[\d,]+(\.\d+)?$/.test(v)?+v.replace(/[$,]/g,''):null;
const tableHTML=t=>{const sums=t.head.map((h,i)=>i&&t.rows.length>1&&t.rows.every(r=>money(r[i]||'')!=null)?t.rows.reduce((s,r)=>s+money(r[i]),0):null);
  return `<div class="tbl"><table><thead><tr>${t.head.map(h=>`<th>${esc(h)}</th>`).join('')}</tr></thead><tbody>${t.rows.map(r=>`<tr>${r.map(c=>`<td>${esc(money(c)!=null?money(c).toLocaleString():c)}</td>`).join('')}</tr>`).join('')}</tbody>${sums.some(x=>x!=null)?`<tfoot><tr>${sums.map((x,i)=>`<td>${x!=null?x.toLocaleString():i?'':'Total'}</td>`).join('')}</tr></tfoot>`:''}</table></div>`;};
const mine=(p,type)=>W().items.filter(i=>i.project===p.id&&i.type===type);
const some=l=>l.length?l:null;
const said=(text,ref,cls='')=>`<div class="said ${cls}"><p>${text}</p>${ref?cite(ref):''}</div>`;
/* A part: what Zuri may choose it for (when), the data it takes (data) and how that data is drawn (draw).
   Zuri only ever picks a part and fills its data. It never writes the screen itself. */
const PARTS={
 changed:{name:'Since your last note',when:'A new note changed something',data:p=>W().changed?.[p.id]||null,
  draw:d=>`<ul class="delta">${d.lines.map(l=>`<li>${esc(l)}</li>`).join('')}</ul><button class="cite" data-do="read" data-x="${d.note}">From “${esc(d.title)}” ↗</button>`},
 stand:{name:'Where it stands',when:'A note says how things are going',data:(p,o)=>o.summary,
  draw:d=>`<p class="lead">${esc(d.text)}</p>${cite(d.ref)}`},
 clash:{name:'Your notes disagree',when:'Two notes give different answers',data:(p,o)=>{const l=o.facts.filter(f=>f.values.length>1&&W().picks[p.id+f.key]==null);return l.length?{pid:p.id,list:l}:null;},
  draw:d=>d.list.map(f=>`<div class="clash"><b>${esc(f.label)}</b>${f.values.map((v,i)=>`<div class="opt">${B('pick',esc(v.value),{x:d.pid+'|'+f.key+'|'+i,k:'chip'})}${cite(v.ref)}</div>`).join('')}</div>`).join('')},
 facts:{name:'Key facts',when:'Notes state values: dates, prices, counts',data:(p,o)=>some(o.facts.filter(f=>f.values.length===1||W().picks[p.id+f.key]!=null).map(f=>({label:f.label,...(f.values[W().picks[p.id+f.key]??f.values.length-1]||f.values.at(-1))}))),
  draw:d=>`<div class="facts">${d.map(v=>`<button data-do="cite" data-x="${v.ref.s}:${v.ref.line}"><small>${esc(v.label)}</small><b>${esc(v.value)}</b></button>`).join('')}</div>`},
 flow:{name:'How it works',when:'A note lays out steps in order',data:(p,o)=>some(o.flows),
  draw:d=>d.map(g=>`<h4>${esc(g.title)}</h4><ol class="flow">${g.steps.map(s=>`<li>${esc(s)}</li>`).join('')}</ol>${cite(g.ref)}`).join('')},
 plan:{name:'The plan',when:'Work is split into phases or weeks',data:p=>{const ph={};for(const t of mine(p,'task'))if(t.phase)(ph[t.phase]??=[]).push(t);return Object.keys(ph).length?ph:null;},
  draw:d=>{let now=false;return Object.entries(d).map(([name,list])=>{const done=list.filter(t=>t.done).length,all=done===list.length,open=!all&&!now;if(open)now=true;return `<details class="phase ${all?'done':''}" ${open?'open':''}><summary><i>${all?'✓':open?'●':'○'}</i><span>${esc(name)}</span><small>${done}/${list.length}</small></summary>${list.map(row).join('')}</details>`;}).join('');}},
 todo:{name:'To do',when:'You have things to do',data:p=>some(openT(t=>t.project===p.id&&!t.phase&&t.owner==='me')),
  draw:d=>d.slice(0,5).map(row).join('')+(d.length>5?`<p class="soft">${d.length-5} more under Tasks.</p>`:'')},
 wait:{name:'Waiting on others',when:'Someone owes you something',data:p=>some(openT(t=>t.project===p.id&&!t.phase&&t.owner!=='me')),draw:d=>d.map(row).join('')},
 money:{name:'Figures',when:'A note has a table',data:(p,o)=>some(o.tables),
  draw:d=>d.map(t=>`<h4>${esc(t.title)}</h4>${tableHTML(t)}${cite(t.ref)}`).join('')},
 dates:{name:'Coming up',when:'Two or more things have dates',data:p=>{const l=openT(t=>t.project===p.id&&t.due).slice(0,4);return l.length>1?l:null;},
  draw:d=>`<ol class="dates">${d.map(t=>`<li class="${late(t)?'late':''}"><b>${when(t.due)}</b><button data-do="task" data-x="${t.id}">${esc(t.title)}</button></li>`).join('')}</ol>`},
 open:{name:'Questions to ask',when:'Something is not settled yet',data:p=>some(mine(p,'question').filter(i=>!i.done)),
  draw:d=>{const g={};for(const q of d)(g[q.ask?'Ask '+q.ask:'Still open']??=[]).push(q);return Object.entries(g).map(([k,l])=>`<h4>${esc(k)}</h4>${l.map(row).join('')}`).join('');}},
 answered:{name:'Answered',when:'A later note answers an open question',data:p=>some(mine(p,'question').filter(i=>i.done&&i.answer)),
  draw:d=>d.map(q=>said(`${esc(q.title)}<br><b>${esc(q.answer)}</b>`,q.answerRef)).join('')},
 decided:{name:'Decided',when:'Something was agreed',data:p=>some(mine(p,'decision')),draw:d=>d.map(i=>said('✓ '+esc(i.title),i.ref)).join('')},
 risks:{name:'Watch out',when:'A note names a risk',data:p=>some(mine(p,'risk')),draw:d=>d.map(i=>said(esc(i.title),i.ref,'risk')).join('')},
 stack:{name:'Built with',when:'A note lists tools or systems',data:(p,o)=>some(o.stack),
  draw:d=>`<div class="chips">${d.map(x=>`<button class="chip2" data-do="cite" data-x="${x.ref.s}:${x.ref.line}">${esc(x.name)}</button>`).join('')}</div>`},
 ideas:{name:'Ideas, not agreed',when:'Ideas for later. Never turned into tasks on their own',data:(p,o)=>some(o.ideas),
  draw:d=>d.map(x=>said(esc(x.text),x.ref)).join('')},
 code:{name:'Snippets',when:'A note has code',data:(p,o)=>some(o.code.map((c,i)=>({...c,pid:p.id,i}))),
  draw:d=>d.map(c=>`<pre><code>${esc(c.text)}</code></pre><div class="row2 between">${cite(c.ref)}${B('copy_code','Copy',{x:c.pid+'|'+c.i,k:'link'})}</div>`).join('')},
 gaps:{name:'Not in your notes',when:'Something a project usually needs is missing',data:(p,o)=>{const labels=o.facts.map(f=>f.key).join(' '),g=[];
    if(!/date|deadline/.test(labels))g.push('No date to work towards');
    if(!o.tables.length&&!/price|cost|budget|fee|turnover|balance|deposit|size|used/.test(labels))g.push('No price or cost');
    const n=openT(t=>t.project===p.id&&!t.due).length;if(n)g.push(n+(n>1?' open tasks have':' open task has')+' no date');return o.words?some(g):null;},
  draw:d=>`<ul class="delta">${d.map(x=>`<li>${esc(x)}</li>`).join('')}</ul>`}
};
/** The page as data: which parts, in which order, filled with what. */
const compose=pid=>{const p=proj(pid),o=W().org[pid];return prefsOf(pid).order.map(k=>({part:k,data:PARTS[k].data(p,o)})).filter(x=>x.data);};
const drawPart=(x,a)=>`<section class="part" data-part="${x.part}"><header><h3>${PARTS[x.part].name}</h3>${a.arrange?`<span class="arr">${B('up','',{x:x.part,k:'ib',i:'left',a:'Move '+PARTS[x.part].name+' up'})}${B('hide','',{x:x.part,k:'ib',i:'close',a:'Hide '+PARTS[x.part].name})}</span>`:''}</header>${a.arrange?`<p class="soft">Here because: ${PARTS[x.part].when.toLowerCase()}.</p>`:''}${PARTS[x.part].draw(x.data)}</section>`;
const prefsOf=id=>{const P=W().prefs[id]??={order:Object.keys(PARTS),hidden:[]};for(const k in PARTS)if(!P.order.includes(k))P.order.push(k);return P;};
DO.pick=x=>{const[pid,key,i]=x.split('|');W().picks[pid+key]=+i;DB.save();UI.paint();UI.toast('Page updated. The notes are unchanged.');};
DO.copy_code=x=>{const[pid,i]=x.split('|');copy(W().org[pid].code[+i].text);};
DO.up=k=>{const P=prefsOf(UI.top.args.id),shown=[...UI.top.node.querySelectorAll('.part')].map(e=>e.dataset.part),at=shown.indexOf(k);if(at<1)return;P.order.splice(P.order.indexOf(k),1);P.order.splice(P.order.indexOf(shown[at-1]),0,k);DB.save();UI.paint();};
DO.hide=k=>{prefsOf(UI.top.args.id).hidden.push(k);DB.save();UI.paint();};
DO.unhide=k=>{const P=prefsOf(UI.top.args.id);P.hidden=P.hidden.filter(x=>x!==k);DB.save();UI.paint();};
DO.arrange=()=>{UI.top.args.arrange=!UI.top.args.arrange;UI.paint();};
/** Say what you want to see and the page rearranges. */
const WANT={money:/money|cost|figure|budget|price|table/,plan:/plan|phase|roadmap|week/,todo:/task|to ?do|next|action/,wait:/waiting|others|chase/,decided:/decid|decision/,open:/question|open/,answered:/answer/,changed:/changed|new since/,flow:/journey|how it works|steps|process/,stack:/built|tools|stack/,ideas:/idea/,gaps:/missing|gap/,risks:/risk|watch/,code:/code|snippet/,dates:/date|deadline|due|coming/,facts:/fact|key|number/,stand:/summary|stand|status/,clash:/disagree|conflict/};
function reshape(pid,text){const t=text.toLowerCase(),P=prefsOf(pid),keys=Object.keys(WANT).filter(k=>WANT[k].test(t));if(!keys.length)return false;
  if(/hide|remove|without|no /.test(t))P.hidden=[...new Set([...P.hidden,...keys])];else if(/only|just/.test(t))P.hidden=Object.keys(PARTS).filter(k=>!keys.includes(k));else{P.hidden=P.hidden.filter(k=>!keys.includes(k));P.order=[...keys,...P.order.filter(k=>!keys.includes(k))];}DB.save();return true;}
DO.shape=()=>{const a=UI.top.args;if(!(a.want||'').trim())return UI.toast('Say what you want to see');if(!reshape(a.id,a.want))return UI.toast('Try “money first”, “only the plan” or “hide code”');a.want='';UI.paint();UI.top.node.querySelector('.body').scrollTop=0;};
DO.reshow=()=>{W().prefs[UI.top.args.id]=null;delete W().prefs[UI.top.args.id];DB.save();UI.paint();};

SCREENS.project={theme:'paper',view(a){const c=W().changed?.[a.id];if(c&&!c.seen){c.seen=true;DB.save();}const p=proj(a.id),o=W().org[p.id],s=stats(p.id),notes=W().notes.filter(n=>n.project===p.id).sort((x,y)=>x.ago-y.ago),P=prefsOf(p.id),tabs={page:'Page',notes:'Notes · '+notes.length,tasks:'Tasks · '+s.open,zuri:'Zuri'};a.tab??='page';let body='';
  if(a.tab==='page'){const parts=compose(p.id).filter(x=>!P.hidden.includes(x.part)).map(x=>drawPart(x,a)).join('');
    body=`<div class="status"><span class="pill" style="background:${HEALTH[s.health][0]}">${HEALTH[s.health][1]}</span><span class="soft">${s.done}/${s.total} done · due ${when(p.due)}</span></div><p class="soft made">Built from ${notes.length} note${notes.length===1?'':'s'}, ${o.words.toLocaleString()} words. Tap any ↗ to read the passage.</p>${parts||'<div class="card2"><p>Add a note and this page builds itself from it.</p></div>'}
    <div class="row2 between">${B('arrange',a.arrange?'Done arranging':'Arrange',{k:'link'})}${P.hidden.length?B('reshow',`Show everything (${P.hidden.length} hidden)`,{k:'link'}):''}</div>
    <div class="row2"><div class="grow">${field('want',a,'Change this page: “money first”')}</div>${B('shape','',{k:'ib acc',i:'check',a:'Change the page'})}</div>`;}
  if(a.tab==='notes')body=notes.map(noteRow).join('')||'<p class="soft">No notes yet.</p>';
  if(a.tab==='tasks'){const mine=W().items.filter(i=>i.project===p.id);body=`<span class="label">Open</span>${rows(openT(i=>i.project===p.id),'Nothing open.')}<span class="label">Done</span>${rows(mine.filter(i=>i.type==='task'&&i.done),'Nothing yet.')}`;}
  if(a.tab==='zuri')body=`${B('parts','See every page part Zuri can use',{k:'wide'})}<span class="label">How much Zuri does here</span><div class="row2">${Object.entries(DIALS).map(([k,v])=>B('dial',v[0],{x:k,k:'chip',p:p.dial===k})).join('')}</div><p class="soft">${DIALS[p.dial][1]}</p>${toggle('lock','',p.locked,'Lock this project','Nothing from it is sent to the cloud. The page stops updating.')}<p class="soft">Zuri never edits your notes. It only builds the page.</p><span class="label">What changed</span>${W().feed.filter(f=>f.project===p.id).map(f=>`<div class="it ${f.undone?'off':''}"><span style="flex:1;padding:8px"><b>${esc(f.text)}</b><small>${f.at}${f.undone?' · undone':''}</small></span>${!f.undone?B('undo','Undo',{x:f.id,k:'link'}):''}</div>`).join('')||'<p class="soft">Nothing yet.</p>'}`;
  return bar(esc(p.name))+`<div class="body"><p class="soft">${esc(p.goal)}</p><div class="sugg">${Object.entries(tabs).map(([k,v])=>B('ptab',v,{x:k,k:'chip',p:a.tab===k})).join('')}</div>${body}</div><div class="foot">${B('pask','Ask',{x:p.id,i:'chat'})}${B('pbrief','Brief my AI',{x:p.id,i:'send'})}${B('padd','Add',{x:p.id,k:'green',i:'plus'})}</div>`;}};
DO.ptab=t=>{UI.top.args.tab=t;UI.paint();};DO.dial=k=>{proj(UI.top.args.id).dial=k;DB.save();UI.paint();};DO.lock=()=>{const p=proj(UI.top.args.id);p.locked=!p.locked;
  for(const n of W().notes)if(n.project===p.id){if(p.locked)n.frozen=n.text;else delete n.frozen;}rebuild();DB.save();refresh();};
DO.padd=id=>openAdd('paste',id);DO.pask=id=>UI.go('ask',{id});DO.pbrief=id=>UI.go('brief',{id});DO.prep=id=>UI.go('prep',{id});

/* ---------- add: paste, speak, write or open a file ---------- */
const guessProject=text=>findProject(text.slice(0,600))?.id||findProject(text)?.id||null;
const titleOf=text=>{const h=text.match(/^#{1,3}\s+(.+)$/m);return plain(h?h[1]:text.split('\n').find(l=>l.trim().length>3)||'A note').slice(0,70);};
let DICT=null,live=null;
window.claude?.use?.('dictation').then(d=>{if(!d)return;DICT=d;d.onPartial(e=>{if(live){live.partial=e.text;live.show();}});d.onFinal(e=>{if(live){live.a.text=(live.a.text?live.a.text+' ':'')+e.text;live.partial='';live.show();}});d.onState(e=>{if(e.state==='idle'&&live){const l=live;live=null;l.a.saying=false;if(UI.top?.args===l.a)UI.paint();}});}).catch(()=>{});
const SPOKEN='So a few things before I forget. We agreed the next step goes ahead this week. I need to write up what we talked about and send it round. I need to check the price again before I promise anything. The other thing is, who is covering when I am away?';
SCREENS.add={theme:'seed',view(a){a.kind??='paste';a.text??='';const n=wordCount(a.text),left=50-W().pasteUsed;
  return bar('Add to your work','',{close:true})+`<div class="body"><div class="sugg">${[['paste','Paste'],['speak','Speak'],['write','Write'],['file','Open a file']].map(([k,l])=>B('akind',l,{x:k,k:'chip',p:a.kind===k})).join('')}</div>
  ${a.kind==='speak'?`<div class="card2 center">${a.saying?`<div class="wave">${Array.from({length:19},(_,i)=>`<i style="animation-delay:-${i*137%700}ms"></i>`).join('')}</div>${B('stop','Stop',{k:'gold'})}`:B('say','Start speaking',{k:'gold',i:'chat'})}<p class="soft" id="hear">${a.saying?'Listening…':'Talk as long as you like. Your words are kept as you said them.'}</p>${DICT?'':B('spoken','Use a sample voice note',{k:'link'})}</div>`:''}
  ${a.kind==='file'?`<div class="card2 center">${B('afile','Choose a .txt or .md file',{k:'gold',i:'upload'})}<p class="soft">PDF and Word are read in the app, not in this preview.</p></div>`:''}
  ${field('text',a,a.kind==='paste'?'Paste a whole chat, an email thread, anything. Long is fine.':a.kind==='write'?'Write here. Headings start with #':'Your words appear here',a.kind==='speak'||a.kind==='file'?6:11)}
  <p class="soft" id="count">${n?`${n.toLocaleString()} words · ${mins(n)} min read · all of it is kept and read`:'Nothing added yet'}</p>
  ${a.kind==='paste'?B('asample','Use a sample later update',{k:'chip'}):''}<p class="soft">${left} of 50 free pastes left this month. This preview reads with simple rules in your browser; the app reads with Zuri in the cloud.</p></div>
  <div class="foot">${B('asave','Keep it and update the page',{k:'green wide',i:'check'})}</div>`;},
  bind(node,a){const t=node.querySelector('textarea');t.addEventListener('input',()=>{const n=wordCount(t.value);node.querySelector('#count').textContent=n?`${n.toLocaleString()} words · ${mins(n)} min read · all of it is kept and read`:'Nothing added yet';});if(live&&live.a===a)live.node=node;},
  back(){if(live){DICT.stop();live=null;}return false;}};
DO.akind=k=>{UI.top.args.kind=k;UI.paint();};
DO.say=()=>{const a=UI.top.args;if(!DICT)return UI.toast('No microphone here. Use the sample.');DICT.start().then(()=>{}).catch(()=>{live=null;a.saying=false;UI.toast('The microphone isn’t available, so type it');UI.paint();});
  a.saying=true;a.kind='speak';UI.paint();live={a,partial:'',node:UI.top.node,show(){const t=this.node.querySelector('textarea'),h=this.node.querySelector('#hear');if(t)t.value=a.text;if(h)h.textContent=this.partial||'Listening…';}};};
DO.stop=()=>DICT?.stop();
DO.spoken=()=>{const a=UI.top.args;a.text=SPOKEN;a.spoken=true;UI.paint();};
DO.afile=()=>pickFile('.txt,.md,text/plain,text/markdown',f=>{if(f.size>400000)return UI.toast('This preview takes files up to 400 KB');f.text().then(t=>{const a=UI.top.args;a.text=t;a.kind='file';a.name=f.name.replace(/\.\w+$/,'');UI.paint();});});
DO.asample=()=>{UI.top.args.text=fill(WHO[DB.d.who].later);UI.top.args.pid=W().projects[0].id;UI.paint();};
/** The project as it is now, to compare against after a note arrives. */
const snapshot=pid=>{const o=W().org[pid];return {items:o.items.map(i=>i.id),facts:o.facts.map(f=>[f.key,f.values.length]),
  open:W().items.filter(i=>i.project===pid&&!i.done&&(i.type==='task'||i.type==='question')).map(i=>i.id),
  parts:compose(pid).filter(x=>x.part!=='changed').map(x=>[x.part,JSON.stringify(x.data)])};};
/** The note is kept first, whole. Then you see what it would change on the page. */
function keepNote(a){const d=W(),pid=a.pid||guessProject(a.text)||d.projects[0].id;
  const n={id:'n'+(++d.seq),project:pid,title:a.name||titleOf(a.text),from:a.kind==='speak'||a.spoken?'You, spoken':a.kind==='write'?'You, typed':AI_FROM(a.text),ago:0,text:a.text.trim()};if(proj(pid).locked)n.frozen='';
  const prev=d.changed?.[pid];delete d.changed?.[pid];const before=snapshot(pid);d.notes.unshift(n);rebuild();DB.save();return {n,before,prev};}
const AI_FROM=t=>/ChatGPT said/i.test(t)?'ChatGPT':/Claude said/i.test(t)?'Claude':/Gemini said/i.test(t)?'Gemini':/DeepSeek said/i.test(t)?'DeepSeek':'Pasted';
const openChanges=(n,before,prev)=>({note:n.id,before,prev,off:[]});
DO.asave=()=>{const a=UI.top.args;if(!(a.text||'').trim())return UI.toast('Add something first');if(live){DICT.stop();live=null;}
  const {n,before,prev}=keepNote(a);if(a.kind==='paste')W().pasteUsed=Math.min(50,W().pasteUsed+1);if(DB.full)UI.toast('Too big to remember after a reload, in this preview');UI.replace('changes',openChanges(n,before,prev));};
const changesOf=a=>{const n=note(a.note),o=W().org[n.project],b=a.before,had=new Set(b.items),facts=new Map(b.facts),was=new Set(b.open),parts=new Map(b.parts);
  const items=o.items.filter(i=>!had.has(i.id)),now=W().items.filter(i=>i.project===n.project),after=compose(n.project).filter(x=>x.part!=='changed');
  return {n,p:proj(n.project),items,done:now.filter(i=>was.has(i.id)&&i.done),
   known:(o.read.find(r=>r.src.id===n.id)?.items.filter(i=>had.has('k'+hash(n.project+i.type+norm_(i.title))))||[]).length,
   newFacts:o.facts.filter(f=>!facts.has(f.key)),clash:o.facts.filter(f=>facts.has(f.key)&&f.values.length>facts.get(f.key)),
   page:[...after.filter(x=>!parts.has(x.part)).map(x=>['Added',x.part]),...after.filter(x=>parts.has(x.part)&&parts.get(x.part)!==JSON.stringify(x.data)).map(x=>['Updated',x.part]),...[...parts.keys()].filter(k=>!after.some(x=>x.part===k)).map(k=>['No longer needed',k])]};};
const KIND={task:['Tasks','#4f8fd8'],decision:['Decisions','#3f9a52'],question:['Questions','#8a66cc'],risk:['Watch outs','#e8a33a']};
const tickRow=(i,off,sub_)=>`<div class="it ${off.has(i.id)?'off':''}"><button class="tick" role="checkbox" aria-checked="${!off.has(i.id)}" aria-label="Put on page: ${esc(i.title)}" data-do="ctog" data-x="${i.id}"><i>${icon('check')}</i></button><span style="flex:1;padding:8px 0"><b>${esc(i.title)}</b><small>${esc(sub_)}</small></span></div>`;
SCREENS.changes={theme:'lamp',view(a){const c=changesOf(a),p=c.p,off=new Set(a.off),n=c.items.length+c.done.length+c.newFacts.length+c.clash.length-off.size;
  if(p.locked)return bar('Kept','',{close:true})+`<div class="body"><div class="hero2"><h2>Note kept</h2><p>You locked ${esc(p.name)}, so Zuri does not read it.</p></div></div>`;
  return bar('What this changes','',{close:true})+`<div class="body"><div class="kept">${icon('check')}<span><b>Your note is saved, all ${wordCount(c.n.text).toLocaleString()} words.</b> ${B('read','Read it',{x:c.n.id,k:'link'})}</span></div><span class="label">It goes on this page</span><div class="sugg">${W().projects.map(q=>B('cproj',q.short,{x:q.id,k:'chip',p:q.id===p.id})).join('')}</div>
    ${c.clash.length?`<span class="label">It disagrees with what was there</span>${c.clash.map(f=>`<div class="card2 clash"><b>${esc(f.label)}</b>${f.values.map((v,i)=>`<div class="opt">${B('cpick',esc(v.value),{x:p.id+'|'+f.key+'|'+i,k:'chip',p:W().picks[p.id+f.key]===i})}${cite(v.ref)}</div>`).join('')}</div>`).join('')}`:''}
    ${c.newFacts.length?`<span class="label">New facts</span><div class="facts">${c.newFacts.map(f=>`<div><small>${esc(f.label)}</small><b>${esc(f.values[0].value)}</b></div>`).join('')}</div>`:''}
    ${c.done.length?`<span class="label">Settled by this note · ${c.done.length}</span>${c.done.map(i=>tickRow(i,off,i.answer?'Answered: '+i.answer:'Marked done')).join('')}`:''}
    ${Object.entries(KIND).map(([k,[name]])=>{const l=c.items.filter(i=>i.type===k);return l.length?`<span class="label">${name} · ${l.length}</span>${l.map(i=>tickRow(i,off,(i.due?when(i.due)+' · ':'')+i.ref.at)).join('')}`:'';}).join('')}
    ${c.known?`<p class="soft">${c.known} thing${c.known>1?'s were':' was'} already on the page, so ${c.known>1?'they are':'it is'} not added twice.</p>`:''}
    ${c.page.length?`<span class="label">How the page will change</span><div class="card2">${c.page.map(([v,k])=>`<p class="pchg"><i class="${v[0]}">${v}</i>${PARTS[k].name}</p>`).join('')}</div>`:'<div class="card2"><p>Nothing new for the page. The note is still in the project and in search.</p></div>'}</div>
    <div class="foot">${B('cdone',n?'Update the page':'Open the page',{k:'green wide',i:'check'})}</div>`;},
  back(s){if(!s.args.done)finishChanges(s.args,true);return false;}};
DO.ctog=id=>{const a=UI.top.args;a.off.includes(id)?a.off.splice(a.off.indexOf(id),1):a.off.push(id);UI.paint();};
DO.cpick=x=>{const[pid,key,i]=x.split('|');W().picks[pid+key]=+i;DB.save();UI.paint();};
DO.cproj=id=>{const a=UI.top.args,n=note(a.note),all=W().notes;W().notes=all.filter(x=>x!==n);n.project=id;rebuild();a.before=snapshot(id);W().notes=all;rebuild();a.off=[];DB.save();UI.paint();};
/** Closing without approving keeps the note but leaves the page as it was (unless this project handles safe things). */
function finishChanges(a,closed){if(a.done)return;a.done=true;const c=changesOf(a),skip=closed&&c.p.dial!=='safe';
  for(const i of c.items)if(skip||a.off.includes(i.id))W().hidden[i.id]=1;
  const ops=[],open={done:false,doneAt:null};for(const i of c.done)if(skip||a.off.includes(i.id))W().over[i.id]={...W().over[i.id],...open};else ops.push({set:i.id,prev:{...W().over[i.id],...open}});
  const added=c.items.filter(i=>!W().hidden[i.id]),lines=[];
  for(const [k,[name]] of Object.entries(KIND)){const n=added.filter(i=>i.type===k).length;if(n)lines.push(`${n} new in ${name.toLowerCase()}`);}
  for(const i of c.done)if(!skip&&!a.off.includes(i.id))lines.push((i.type==='question'?'Answered: ':'Done: ')+i.title);
  for(const fct of c.clash)lines.push(`${fct.label} now has ${fct.values.length} answers`);
  for(const fct of c.newFacts)lines.push(`${fct.label}: ${fct.values[0].value}`);
  if(!skip&&lines.length){const was=a.prev&&!a.prev.seen?a.prev:{},settled=c.done.filter(i=>!a.off.includes(i.id)).length;
    (W().changed??={})[c.p.id]={note:c.n.id,title:c.n.title,seen:false,added:added.length+(was.added||0),settled:settled+(was.settled||0),lines:[...lines,...was.lines||[]].slice(0,6)};if(added.length)ops.push({hide:added.map(i=>i.id)});
    W().feed.unshift({id:'f'+(++W().seq),project:c.p.id,text:`Updated the page from “${c.n.title}”`,at:'Just now',ops,undone:false});}
  else if(a.prev)(W().changed??={})[c.p.id]=a.prev;
  rebuild();DB.save();repaintTown();}
DO.cdone=()=>{const a=UI.top.args,p=proj(note(a.note).project);finishChanges(a);chime();UI.closeAll(()=>{travel('projects');UI.toast('Look for '+p.short+'. Tap the house to read what changed.');});};
DO.wrap=()=>{const m=lastDone();if(!m||W().wrapped)return UI.toast('No meeting waiting');W().wrapped=true;const {n,before,prev}=keepNote({pid:m.project,text:m.talk,kind:'write',name:m.title+': transcript'});n.from='Meeting';DB.save();UI.go('changes',openChanges(n,before,prev));};

/* ---------- reading a long note ---------- */
function md(text){const L=text.split('\n');let h='',i=0;const inline=s=>esc(s).replace(/\*\*(.+?)\*\*/g,'<b>$1</b>').replace(/`(.+?)`/g,'<code>$1</code>');
  for(;i<L.length;i++){const l=L[i].trim();let m;if(!l)continue;const at=` data-l="${i}"`;
    if(l.startsWith('```')){const from=i,b=[];while(++i<L.length&&!L[i].trim().startsWith('```'))b.push(L[i]);h+=`<pre data-l="${from}"><code>${esc(b.join('\n'))}</code></pre>`;}
    else if(l.startsWith('|')&&L[i+1]?.trim().match(/^\|?[\s:|-]+$/)){const from=i,cells=x=>x.trim().replace(/^\||\|$/g,'').split('|').map(plain),head=cells(l),rs=[];i++;while(L[i+1]?.trim().startsWith('|'))rs.push(cells(L[++i]));h+=`<div data-l="${from}">${tableHTML({head,rows:rs})}</div>`;}
    else if(m=l.match(/^(#{1,4})\s+(.*)/))h+=`<h${m[1].length+1}${at}>${inline(m[2])}</h${m[1].length+1}>`;
    else if(m=l.match(/^[-*+]\s*\[( |x|X)\]\s*(.*)/))h+=`<p class="li"${at}><i>${m[1]===' '?'☐':'☑'}</i>${inline(m[2])}</p>`;
    else if(m=l.match(/^(?:[-*+]|(\d{1,2})[.)])\s+(.*)/))h+=`<p class="li"${at}><i>${m[1]?m[1]+'.':'•'}</i>${inline(m[2])}</p>`;
    else h+=`<p${at}>${inline(l)}</p>`;}
  return h;}
SCREENS.read={theme:'paper',view(a){const n=note(a.id),p=proj(n.project),r=W().org[n.project]?.read.find(r=>r.src.id===n.id),count=k=>r?.items.filter(i=>i.type===k).length||0;
  if(a.edit){a.draft??=n.text;return bar('Edit note')+`<div class="body">${field('draft',a,'Your note',18)}</div><div class="foot">${B('rsave','Save',{k:'green wide'})}</div>`;}
  return bar(esc(p?.short||'Note'),B('size','Aa',{k:'link',a:'Text size'})+B('outline','Contents',{k:'link'}))+`<div class="progress"><i></i></div><div class="body"><article class="reader" style="font-size:${DB.d.size}px"><p class="meta">${esc(n.from)} · ${agoText(n)} · ${wordCount(n.text).toLocaleString()} words · ${mins(wordCount(n.text))} min</p><p class="meta">On the page from this note: ${count('task')} tasks, ${count('decision')} decisions, ${count('question')} questions, ${r?.facts.length||0} facts</p>${md(n.text)}</article></div>
  <div class="foot">${B('redit','Edit',{i:'pen'})}${B('copy_note','Copy')}${B('project','Project page',{x:n.project,k:'green'})}</div>`;},
  bind(node,a,s,fresh){const b=node.querySelector('.body'),bar_=node.querySelector('.progress i');if(a.edit||!bar_)return;W().reading=a.id;
    const on=()=>{const k=b.scrollTop/Math.max(1,b.scrollHeight-b.clientHeight);bar_.style.width=k*100+'%';W().read[a.id]=k;};b.addEventListener('scroll',on,{passive:true});s.off.push(()=>DB.save());
    if(fresh)s.timers.push(setTimeout(()=>{if(a.line!=null){const els=[...b.querySelectorAll('[data-l]')],el=els.filter(e=>+e.dataset.l<=a.line).pop();if(el){b.scrollTop=el.offsetTop-b.offsetTop-90;el.classList.add('hit');}}else if(W().read[a.id])b.scrollTop=W().read[a.id]*(b.scrollHeight-b.clientHeight);on();},60));}};
DO.size=()=>{DB.d.size=DB.d.size>=20?15:DB.d.size+1.5;DB.save();UI.paint();};
DO.outline=()=>{const n=note(UI.top.args.id);let h='<h2>Contents</h2>';n.text.split('\n').forEach((l,i)=>{const m=l.match(/^(#{1,4})\s+(.*)/);if(m)h+=`<button class="item" style="padding-left:${m[1].length*14}px!important" data-do="jump" data-x="${i}"><span class="grow"><b>${esc(plain(m[2]))}</b></span></button>`;});UI.sheet(h);};
DO.jump=i=>{DO.shutSheet();const b=UI.top.node.querySelector('.body'),el=b.querySelector(`[data-l="${i}"]`);if(el)b.scrollTo({top:el.offsetTop-b.offsetTop-20,behavior:REDUCED?'auto':'smooth'});};
DO.redit=()=>{const a=UI.top.args;a.edit=true;a.draft=null;delete a.draft;UI.paint();};
DO.rsave=()=>{const a=UI.top.args,n=note(a.id);if(!(a.draft||'').trim())return UI.toast('The note is empty');n.text=a.draft;a.edit=false;delete a.draft;rebuild();DB.save();repaintTown();UI.paint();UI.toast('Saved. The page follows your note.');};
DO.copy_note=()=>copy(note(UI.top.args.id).text);

/* ---------- the library, asking, and briefing another AI ---------- */
const libList=a=>{const q=(a.q||'').trim();if(q.length>2){const h=passages(q,a.p||undefined);return h.map(passageRow).join('')||'<p class="soft">Nothing in your notes says that.</p>';}
  return W().notes.filter(n=>!a.p||n.project===a.p).sort((x,y)=>x.ago-y.ago).map(noteRow).join('')||'<p class="soft">No notes yet.</p>';};
SCREENS.library={theme:'paper',view(a){return bar('Library',B('lib_add','Add',{k:'link'}))+`<div class="body">${field('q',a,'Search inside every note')}<div class="sugg">${B('lib_p','All',{x:'',k:'chip',p:!a.p})}${W().projects.map(p=>B('lib_p',p.short,{x:p.id,k:'chip',p:a.p===p.id})).join('')}</div><div id="libr">${libList(a)}</div></div>`;},
  bind(n,a){n.querySelector('input').addEventListener('input',e=>{a.q=e.target.value;n.querySelector('#libr').innerHTML=libList(a);});}};
DO.lib_p=p=>{UI.top.args.p=p;UI.paint();};DO.lib_add=()=>openAdd('paste');
/* a question that names a key fact gets the fact, with every value the notes give for it */
const factsFor=(pid,q)=>{const t=q.toLowerCase().split(/[^a-z]+/).filter(x=>x.length>2&&!STOP.has(x)).map(x=>x.replace(/s$/,''));const scored=W().org[pid].facts.map(f=>{const k=f.key.split(' ').map(x=>x.replace(/s$/,''));return {f,n:!/^when/i.test(q)||/date|time|timing|day|due|deadline/.test(f.key)?t.filter(x=>k.includes(x)).length:0};}),best=Math.max(0,...scored.map(x=>x.n));return best?scored.filter(x=>x.n===best).slice(0,3).map(x=>x.f):[];};
/* a passage the fact card already shows isn't shown twice */
const newOnly=(hits,facts)=>hits.filter(h=>!facts.some(f=>f.values.some(v=>v.ref.s===h.s&&v.ref.line===h.line)));
SCREENS.ask={theme:'night',view(a){const p=proj(a.id),q=(a.q||'').trim(),hits=a.asked?passages(a.asked,a.id):[];
  return bar('Ask '+esc(p.short))+`<div class="body">${p.locked?'<p>You locked this project, so Zuri can’t read it.</p>':`${a.asked?`<div class="bubbleline me">${esc(a.asked)}</div><div class="bubbleline">${hits.length||factsFor(a.id,a.asked).length?'Here is what your notes say.':'Your notes don’t say. I won’t guess.'}</div>${factsFor(a.id,a.asked).map(f=>`<div class="card2 passage"><b>${esc(f.label)}</b>${f.values.length>1?'<p class="soft">Your notes give more than one answer.</p>':''}${f.values.map(v=>`<p>${esc(v.value)}<br>${cite(v.ref)}</p>`).join('')}</div>`).join('')}${newOnly(hits,factsFor(a.id,a.asked)).map(passageRow).join('')}`:`<p class="soft">Answers come only from this project’s notes, with the passage shown.</p><div class="row2">${['When do reminders go out?','What did we decide?','What could go wrong?'].map((s,i)=>B('asks',DB.d.who==='dev'?s:['What are the key dates?','What did we decide?','What could go wrong?'][i],{x:DB.d.who==='dev'?s:['What are the key dates?','What did we decide?','What could go wrong?'][i],k:'chip'})).join('')}</div>`}`}</div>
  <div class="foot"><div class="grow">${field('q',a,'Ask about this project')}</div>${B('asks','',{x:'',k:'ib acc',i:'send',a:'Ask'})}</div>`;}};
DO.asks=x=>{const a=UI.top.args,q=x||(a.q||'').trim();if(!q)return;
  a.asked=q;a.q='';UI.paint();if(!passages(q,a.id).length&&!factsFor(a.id,q).length){const k=/decid/i.test(q)?'decision':/wrong|risk/i.test(q)?'risk':/date|deadline/i.test(q)?'task':null;if(k){const l=W().items.filter(i=>i.project===a.id&&i.type===k&&i.ref).slice(0,4);UI.top.node.querySelectorAll('.bubbleline')[1].textContent=l.length?'From your notes:':'Your notes don’t say.';UI.top.node.querySelectorAll('.bubbleline')[1].insertAdjacentHTML('afterend',l.map(i=>passageRow({...i.ref,text:i.title,terms:[]})).join(''));}}};
function briefText(a){const p=proj(a.id),o=W().org[p.id],mine=k=>W().items.filter(i=>i.project===p.id&&i.type===k&&!i.done),list=(t,l)=>l.length?`\n## ${t}\n${l.map(x=>'- '+x).join('\n')}\n`:'';
  return `# ${p.name}\nGoal: ${p.goal}\n\n## Where it stands\n${p.where}\n`+list('Key facts',o.facts.map(f=>`${f.label}: ${f.values[W().picks[p.id+f.key]??f.values.length-1].value}`))+list('Already decided (do not reopen)',mine('decision').map(i=>i.title))+list('Open tasks',mine('task').map(i=>`${i.title} (${first(i.owner)}${i.due?', '+when(i.due).replace(/^(Today|Tomorrow|Yesterday)$/,m=>m.toLowerCase()):''})`))+list('Open questions',mine('question').map(i=>i.title))+(a.full?'\n## Full notes\n'+W().notes.filter(n=>n.project===p.id).map(n=>n.text).join('\n\n---\n\n'):'')+'\nContinue from here. Help me with: ';}
SCREENS.brief={theme:'lamp',view(a){const p=proj(a.id),t=briefText(a);
  return bar('Brief my AI')+`<div class="body">${p.locked?'<p>You locked this project. Unlock it to copy its contents elsewhere.</p>':`<p>Paste this into ChatGPT, Claude or Gemini and it knows where you are. Paste its answer back here to keep one record.</p>${toggle('full','',!!a.full,'Include the full notes','Longer, with every word')}<p class="soft">${wordCount(t).toLocaleString()} words</p><pre class="brief">${esc(t)}</pre>`}</div>${p.locked?'':`<div class="foot">${B('bcopy','Copy',{k:'green wide',i:'check'})}</div>`}`;}};
DO.full=()=>{UI.top.args.full=!UI.top.args.full;UI.paint();};DO.bcopy=()=>copy(briefText(UI.top.args));

/* ---------- every part Zuri can choose from ---------- */
SCREENS.parts={theme:'paper',view(a){return bar('Page parts')+`<div class="body"><p class="soft">Zuri builds a page only from these. It picks a part and fills in its data; the app draws it. Shown with your own notes.</p>${Object.entries(PARTS).map(([k,part])=>{let hit;for(const p of W().projects){const d=part.data(p,W().org[p.id]);if(d){hit={p,d};break;}}
    return `<section class="part" data-part="${k}"><header><h3>${part.name}</h3><span class="arr soft">${hit?esc(hit.p.short):'not used yet'}</span></header><p class="soft">Used when: ${part.when.toLowerCase()}.</p>${hit?(a.open===k?`<pre class="brief">${esc(JSON.stringify({part:k,data:hit.d},null,1).slice(0,1200))}</pre>`:`<div class="demo" inert>${part.draw(hit.d)}</div>`)+B('spec',a.open===k?'Show it drawn':'Show what Zuri sends',{x:k,k:'link'}):''}</section>`;}).join('')}</div>`;}};
DO.parts=()=>UI.go('parts',{});DO.spec=k=>{const a=UI.top.args;a.open=a.open===k?null:k;UI.paint();};

/* ---------- whose town ---------- */
SCREENS.who={theme:'seed',view(){return bar('Who’s working?','',{close:true})+`<div class="body">${Object.entries(WHO).map(([k,w])=>`<button class="item" data-do="who" data-x="${k}"><span class="grow"><b>${w.label}</b><small>${w.line}</small></span>${DB.d.who===k?icon('check'):icon('right')}</button>`).join('')}<p class="soft">Same town, same tools. The page builds itself from whatever that person writes down.</p></div>`;}};
function switchWho(k){DB.d.chosen=true;DB.use(k);phase='before';UI.closeAll();repaintTown();toast_('Now: '+WHO[k].label.toLowerCase());}
const toast_=s=>UI.toast(s);
DO.who=switchWho;
