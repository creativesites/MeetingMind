'use strict';
/* The reader: a lecture is a book, one to two hours long. Chapters, a timeline, your place, the words as they
   were said, your own marks, and audio that stays with you while you read. Nothing is cut short. */
function openLesson(id,chapter){const l=lessonById(id);if(!l)return;ST.last=id;const n=chapter??ST.pos[id]??nextChapter(l);ST.pos[id]=n;save();go('lesson',{id,n,tab:'read',play:false,t:l.chapters[n].at,speed:1,q:''});}
const linked=(body)=>body.replace(/\{(\w+)\}/g,(_,k)=>{const i=ideaById(k);return`<button class="term" data-do="idea" data-x="${k}">${esc(i.name)}</button>`;});
const curve=()=>{let d='M8 92';for(let s=0;s<=20;s+=.5)d+=`L${8+s*12} ${(92-78*s/(2+s)).toFixed(1)}`;return`<svg class="chart" viewBox="0 0 260 108" role="img" aria-label="Reaction rate rises steeply then levels off towards Vmax. Km is the substrate level at half of Vmax."><path class="axis" d="M8 6v86h246"/><path class="dash" d="M8 14h246M8 53h24M32 53v39"/><path class="curve" d="${d}"/><text x="214" y="11">Vmax</text><text x="36" y="50">half</text><text x="24" y="104">Km</text><text x="176" y="104">substrate →</text></svg>`;};
const timeline=(l,n,t)=>`<div class="timeline" role="group" aria-label="Lecture timeline">${l.chapters.map((c,i)=>{const end=l.chapters[i+1]?.at??l.dur;return`<button style="flex:${end-c.at}" class="${i===n?'now':readOf(l.id)[i]?'done':''}" data-do="chap" data-x="${i}" aria-label="Chapter ${i+1}, ${esc(c.t)}, at ${mmss(c.at)}${c.stress?', stressed by the lecturer':''}">${c.stress?'<i>★</i>':''}</button>`;}).join('')}</div>`;
const markKey=(id,n,p)=>`${id}:${n}:${p}`;
function readPane(a,l){const c=l.chapters[a.n],n=a.n,next=l.chapters[n+1];
  return`${n===0?`<div class="card2"><span class="label">The whole lecture in brief</span><p>${l.summary}</p></div>`:''}
  <p class="kicker">Chapter ${n+1} of ${l.chapters.length} · ${mmss(c.at)} · about ${chapMin(l,n)} min read</p><h2 class="ctitle">${c.t}</h2>
  ${c.stress?`<blockquote><p>“${c.stress[1]}”</p><div class="row2">${play(l.id,c.stress[0])}<span class="soft">${c.stress[2]}</span></div></blockquote>`:''}
  ${c.p.map((para,p)=>{const k=markKey(l.id,n,p),m=ST.marks[k],note=ST.notes[k];return`<div class="para ${m?'marked':''}"><p class="serif">${linked(para)}</p><button class="more" data-do="para" data-x="${p}" aria-label="Highlight, note or explain this paragraph">${icon('more')}</button>${note?`<p class="mynote">${icon('pen')}<span>${esc(note)}</span></p>`:''}</div>`;}).join('')}
  ${c.formula?`<div class="formula">${c.formula}</div>`:''}${c.chart?curve():''}${c.table?`<table>${c.table.map((r,i)=>`<tr>${r.map(v=>i?`<td>${v}</td>`:`<th>${v}</th>`).join('')}</tr>`).join('')}</table>`:''}
  ${c.check?`<div class="check"><span class="label">Check yourself</span><p>${c.check[0]}</p>${a['open'+n]?`<p class="ans">${c.check[1]}</p>`:B('reveal','Show the answer',{k:'chip',x:n})}</div>`:''}
  <div class="chapend">${B('chapDone',next?`Done. Next: ${next.t}`:'Done. Finish the lecture',{k:'gold wide'})}${n?B('chap','Previous chapter',{k:'link',x:n-1}):''}</div>`;}
function saidPane(a,l){const q=a.q.toLowerCase(),lines=transcriptOf(l).filter(x=>x[1].toLowerCase().includes(q));
  return lines.length?lines.map(([t,s,n])=>`<button class="said" data-do="listen" data-x="${l.id}:${t}"><em>${mmss(t)}</em><span>${s}</span><small>Chapter ${n+1}</small></button>`).join(''):`<p class="soft">Nothing said matches “${esc(a.q)}”.</p>`;}
function minePane(a,l){const rows=[];l.chapters.forEach((c,n)=>c.p.forEach((para,p)=>{const k=markKey(l.id,n,p);if(ST.marks[k]||ST.notes[k])rows.push(`<button class="item" data-do="chap" data-x="${n}"><span class="grow"><small>Chapter ${n+1} · ${c.t}</small><b class="clip">${para.replace(/\{(\w+)\}/g,(_,i)=>ideaById(i).name)}</b>${ST.notes[k]?`<small>Your note: ${esc(ST.notes[k])}</small>`:''}</span></button>`);}));
  return`<span class="label">Your highlights and notes</span>${rows.join('')||'<p class="soft">Tap ⋯ beside any paragraph to highlight it or write a note. Everything lands here.</p>'}
  <span class="label">Stressed by the lecturer</span>${stressedOf(l).map(([t,s])=>`<blockquote><p>“${s}”</p>${play(l.id,t)}</blockquote>`).join('')}
  <span class="label">Ideas in this lecture</span>${l.ideas.map(i=>{const x=ideaById(i.id);return`<button class="item" data-do="idea" data-x="${x.id}"><span class="grow"><b>${esc(x.name)}</b></span>${chipS(x.state)}</button>`;}).join('')}`;}
const player=(a,l)=>`<div class="player">${B('play','',{k:'ib',i:a.play?'pause':'play',a:a.play?'Pause':'Play from this chapter'})}<div class="grow"><b id="pt">${mmss(a.t)}</b><small>${l.src==='YouTube'?'Video audio':'Your recording'} · of ${hm(l.dur)}</small></div>${B('rate2',a.speed+'×',{k:'chip',a:'Speed'})}${B('ask','Ask',{k:'chip',x:l.id})}${B('practise','Quiz',{k:'gold',x:l.id})}</div>`;
SCREENS.lesson={theme:'paper',view(a){const l=lessonById(a.id),c=courseById(l.course),pct=Math.round(progress(l)*100);
  return bar(l.title,B('contents','',{k:'ib',i:'book',a:'Contents'})+B('lessonMenu','',{k:'ib',i:'more',a:'Lesson options'}))+
  `<div class="rhead"><p class="soft">${c.code} · ${l.src} · ${hm(l.dur)} lecture · about ${readMin(l)} min to read · ${pct}% read</p>${timeline(l,a.n)}<div class="tabs" role="tablist">${[['read','Lesson'],['said','Transcript'],['mine','Notes']].map(([k,t])=>`<button role="tab" aria-selected="${a.tab===k}" data-do="tab" data-x="${k}">${t}</button>`).join('')}</div></div>
  <div class="body read ${ST.paper}">${a.tab==='said'?`<input type="text" id="tq" data-f="q" value="${esc(a.q)}" placeholder="Search what was said" aria-label="Search the transcript" autocomplete="off"><div id="said">${saidPane(a,l)}</div><p class="soft">Sample lines. In the app this is the full transcript, every line timed.</p>`:a.tab==='mine'?minePane(a,l):readPane(a,l)}</div>${player(a,l)}`;},
  bind(n,a,s){const l=lessonById(a.id),q=n.querySelector('#tq');if(q)q.oninput=()=>{a.q=q.value;n.querySelector('#said').innerHTML=saidPane(a,l);};
    s.timers.forEach(clearInterval);s.timers=[];if(a.play){const t=setInterval(()=>{a.t=Math.min(l.dur,a.t+a.speed);const e=n.querySelector('#pt');if(e)e.textContent=mmss(a.t);},1000);s.timers.push(t);s.off.push(()=>clearInterval(t));}}};
const top0=s=>{const b=s.node.querySelector('.body');if(b)b.scrollTop=0;};
const setChap=(s,n)=>{const l=lessonById(s.args.id);s.args.n=n;s.args.tab='read';s.args.t=l.chapters[n].at;ST.pos[l.id]=n;save();UI.paint(s);top0(s);};
DO.chap=(n,_,s)=>{DO.shutSheet();setChap(s,+n);};
DO.tab=(k,_,s)=>{s.args.tab=k;UI.paint(s);top0(s);};
DO.reveal=(n,_,s)=>{s.args['open'+n]=1;UI.paint(s);};
DO.play=(_,__,s)=>{s.args.play=!s.args.play;UI.paint(s);if(s.args.play)UI.toast('This preview runs the clock without audio');};
DO.rate2=(_,__,s)=>{s.args.speed={1:1.25,1.25:1.5,1.5:2,2:1}[s.args.speed];UI.paint(s);};
DO.chapDone=(_,__,s)=>{const l=lessonById(s.args.id),n=s.args.n;(ST.read[l.id]||={})[n]=1;if(!ST.done.plan.read&&l.id===ST.last)tick('read');save();
  if(n+1<l.chapters.length)setChap(s,n+1);else{UI.toast('Lecture finished. It stays on your shelf.');UI.paint(s);}};
DO.contents=(_,__,s)=>{const l=lessonById(s.args.id);UI.sheet(`<h2>Contents</h2><p class="soft">${doneCount(l)} of ${l.chapters.length} chapters read</p>${l.chapters.map((c,i)=>`<button class="item" data-do="chap" data-x="${i}" ${i===s.args.n?'aria-current="true"':''}><span class="tickc">${readOf(l.id)[i]?'✓':i+1}</span><span class="grow"><b>${c.t}</b><small>${mmss(c.at)} · ${chapMin(l,i)} min${c.stress?' · ★ stressed':''}</small></span></button>`).join('')}`);};
DO.para=(p,_,s)=>{const k=markKey(s.args.id,s.args.n,+p);UI.sheet(`<h2>This paragraph</h2><div class="row2">${B('mark',ST.marks[k]?'Remove highlight':'Highlight',{k:'gold',x:k})}${B('hearPara','Hear this part',{i:'play'})}${B('askPara','Ask about it',{i:'chat'})}</div><span class="label">Your note</span><textarea rows="3" id="pn" aria-label="Your note">${esc(ST.notes[k]||'')}</textarea><div class="row2 acts">${B('saveNote','Save note',{k:'gold',x:k})}${B('shutSheet','Close')}</div>`);};
DO.mark=(k,_,s)=>{ST.marks[k]?delete ST.marks[k]:ST.marks[k]=1;save();DO.shutSheet();UI.paint(s);};
DO.saveNote=(k,_,s)=>{const v=$('pn').value.trim();v?ST.notes[k]=v:delete ST.notes[k];save();DO.shutSheet();UI.paint(s);UI.toast('Note saved');};
DO.hearPara=(_,__,s)=>{DO.shutSheet();s.args.play=true;UI.paint(s);};
DO.askPara=(_,__,s)=>{DO.shutSheet();openAsk(s.args.id);};
DO.practise=id=>{const l=lessonById(id);startRound(l.ideas.map(i=>i.id),null,true);};
DO.lessonMenu=()=>UI.sheet(`<h2>Reading</h2><span class="label">Page</span><div class="row2">${[['paper','Paper'],['sepia','Sepia'],['ink','Ink']].map(([v,t])=>B('paper',t,{k:'chip',x:v,p:ST.paper===v})).join('')}</div><button class="item acts" data-do="settings"><b>Text size and motion</b></button><button class="item" data-do="soon" data-x="Sharing opens your study circles"><b>Share with a study circle</b></button><button class="item" data-do="soon" data-x="Thanks. That part is checked again against the audio."><b>Something looks wrong</b></button>`);
DO.paper=(v,_,s)=>{ST.paper=v;save();DO.shutSheet();UI.paint(s);};
DO.soon=t=>{DO.shutSheet();UI.toast(t||'Coming in the app');};
