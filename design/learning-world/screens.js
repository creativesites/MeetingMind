'use strict';
/* The full pages that open out of the world: lesson, practice, explain, ask, search, exam, listen, settings. */
const chipS=s=>`<span class="st ${s}">${WORDS[s]}</span>`;
const from=()=>{const p=project([zuri.x,zuri.y+.6,zuri.z]);return p||[stage.clientWidth/2,stage.clientHeight/2];};
const go=(name,args,o={})=>UI.go(name,args,{from:scene==='town'?from():null,...o});
UI.onClose=()=>{const S=PLACES.bridge.S;if(S.planks!==ST.planks){S.planks=ST.planks;S.drop=T;}zuri.mood='happy';paint();paintTags();};
const play=(lesson,at,label)=>`<button class="hear" data-do="listen" data-x="${lesson}:${at}" aria-label="Hear your lecturer at ${mmss(at)}">${icon('play')}<span>${label||mmss(at)}</span></button>`;
const quote=(i,l)=>`<blockquote><p>“${esc(i.quote)}”</p>${play(l,i.at,'Your lecturer, '+mmss(i.at))}</blockquote>`;

/* ---------- the lesson: the lecture is the page ---------- */
function openLesson(id){if(!lessonById(id))return;go('lesson',{id});}
const linked=(body,l)=>body.replace(/\{(\w+)\}/g,(_,k)=>{const i=ideaById(k);return`<button class="term" data-do="idea" data-x="${k}">${esc(i.name)}</button>`;});
const curve=()=>{let d='M8 92';for(let s=0;s<=20;s+=.5)d+=`L${8+s*12} ${(92-78*s/(2+s)).toFixed(1)}`;return`<svg class="chart" viewBox="0 0 260 108" role="img" aria-label="Reaction rate rises steeply then levels off towards Vmax. Km is the substrate level at half of Vmax."><path class="axis" d="M8 6v86h246"/><path class="dash" d="M8 14h246M8 53h24M32 53v39"/><path class="curve" d="${d}"/><text x="214" y="11">Vmax</text><text x="36" y="50">half</text><text x="24" y="104">Km</text><text x="176" y="104">substrate →</text></svg>`;};
SCREENS.lesson={theme:'paper',view(a){const l=lessonById(a.id),c=courseById(l.course);
  return bar(`${c.code} · ${l.when}`,B('lessonMenu','',{k:'ib',i:'more',a:'Lesson options'}))+`<div class="body read"><h2 class="title">${l.title}</h2><p class="soft">${l.len} · ${l.ideas.length} ideas</p>
  <div class="card2"><span class="label">In 30 seconds</span><p>${l.summary}</p></div>
  <span class="label">What your lecturer stressed</span>${l.stressed.map(([at,q,why])=>`<blockquote><p>“${q}”</p><div class="row2">${play(l.id,at)}<span class="soft">${why}</span></div></blockquote>`).join('')}
  ${l.sections.map((s,n)=>`<section><h3>${n+1}. ${s.t}</h3><p class="serif">${linked(s.body,l)}</p>${s.formula?`<div class="formula">${s.formula}</div>`:''}${s.chart?curve():''}${s.table?`<table>${s.table.map((r,i)=>`<tr>${r.map(v=>i?`<td>${v}</td>`:`<th>${v}</th>`).join('')}</tr>`).join('')}</table>`:''}
    <div class="check"><span class="label">Quick check</span><p>${s.check[0]}</p>${a['open'+n]?`<p class="ans">${s.check[1]}</p>`:B('reveal','Show the answer',{k:'chip',x:n})}</div></section>`).join('')}
  <p class="soft center">Underlined words open the idea. Every quote plays the moment it came from.</p></div>
  <div class="foot">${B('listen','Listen',{i:'play',x:l.id+':0'})}${B('practise','Practise',{k:'gold',x:l.id})}${B('ask','Ask',{i:'chat',x:l.id})}</div>`;},
  bind(n,a,s){const body=n.querySelector('.body');body.onscroll=()=>{if(body.scrollTop+body.clientHeight>body.scrollHeight-60&&a.id==='enz'&&!ST.done.plan.read){tick('read');UI.toast('Lesson read. Plan ticked.');}};}};
DO.reveal=(n,_,s)=>{s.args['open'+n]=1;UI.paint(s);};
DO.practise=id=>{const ids=lessonById(id).ideas.map(i=>i.id);startRound(ids,null,true);};
DO.lessonMenu=()=>UI.sheet(`<h2>This lesson</h2>${[['Text size','settings'],['Share with a study circle','soon:Sharing opens your study circles'],['Open the full transcript','listen2'],['Something looks wrong','soon:Thanks. Tell us which line, and it is re-checked against the audio.']].map(([t,a])=>`<button class="item" data-do="${a.split(':')[0]}" data-x="${a.split(':')[1]||''}"><b>${t}</b></button>`).join('')}`);
DO.listen2=()=>{const id=UI.top.args.id;DO.shutSheet();DO.listen(id+':0');};
DO.soon=t=>{DO.shutSheet();UI.toast(t||'Coming in the app');};

/* ---------- one idea, as a sheet over wherever you are ---------- */
function ideaHTML(i,mode){return`<div class="head"><h2>${esc(i.name)}</h2>${chipS(i.state)}</div><p class="serif">${i.def}</p>${quote(i,i.lesson.id)}
  <div class="row2">${[['simpler','Simpler'],['analogy','An analogy'],['example','An example']].map(([k,t])=>B('explain',t,{k:'chip',x:k,p:mode===k})).join('')}</div>${mode?`<p class="ans">${i[mode]}</p><p class="soft">Written from your lecture at ${mmss(i.at)}.</p>`:''}
  <div class="row2 acts">${B('quizOne','Quiz me',{k:'gold',x:i.id})}${B('teachOne','Explain it myself',{x:i.id})}${B('rename','Edit name',{k:'link',x:i.id})}</div>`;}
function openIdea(id){const i=ideaById(id);if(!UI.stack.length)go('idea',{id},{plain:true});else{UI.top.args.sheet=id;UI.sheet(ideaHTML(i));}}
SCREENS.idea={theme:'paper',view:a=>bar('Idea','')+`<div class="body">${ideaHTML(ideaById(a.id),a.mode)}</div>`};
DO.idea=openIdea;
DO.explain=(mode,_,s)=>{if(s.name==='idea'){s.args.mode=mode;UI.paint(s);}else UI.sheet(ideaHTML(ideaById(s.args.sheet),mode));};
DO.quizOne=id=>{DO.shutSheet();startRound([id],null,true);};
DO.teachOne=id=>{DO.shutSheet();openTeach(id,true);};
DO.rename=id=>UI.sheet(`<h2>Edit the name</h2><input type="text" id="newname" value="${esc(ideaById(id).name)}" aria-label="Idea name"><div class="row2 acts">${B('saveName','Save',{k:'gold',x:id})}${B('shutSheet','Cancel')}</div>`);
DO.saveName=(id,_,s)=>{const v=$('newname').value.trim();if(!v)return;ST.renamed[id]=v;save();DO.shutSheet();UI.paint(s);UI.toast('Saved. Your wording wins.');};

/* ---------- practice: one question per page, every right answer lays a plank ---------- */
function startRound(ids,planKey,side){const r={ids,i:0,right:0,again:[],plan:planKey||null};if(side){go('practice',{r,side:true});return;}ST.round=r;if(ST.planks>=8)ST.planks=0;PLACES.bridge.S.planks=ST.planks;save();openPractice();}
function openPractice(){if(!ST.round)return;go('practice',{r:ST.round});}
const planks=n=>`<div class="planks" role="img" aria-label="${n} of 8 planks laid">${Array.from({length:8},(_,i)=>`<i class="${i<n?'on':''}"></i>`).join('')}</div>`;
SCREENS.practice={theme:'seed',view(a){const r=a.r;
  if(r.i>=r.ids.length){const left=due().length;return bar('Round done','',{close:true})+`<div class="body center">${planks(ST.planks)}<div class="orb"><i></i></div><h2>${r.right} of ${r.ids.length} right first time</h2><p>${ST.planks>=8?'You crossed the bridge.':'The bridge is longer than before.'} ${left?left+' ideas will come back.':'Nothing else is waiting.'}</p>
    ${r.again.length?`<span class="label">Worth another look</span>${r.again.map(id=>{const i=ideaById(id);return`<button class="item" data-do="idea" data-x="${id}"><span class="grow"><b>${esc(i.name)}</b><small>See it, and hear your lecturer</small></span>${chipS(i.state)}</button>`;}).join('')}`:''}</div><div class="foot">${B('finish','Back to the world',{k:'gold'})}</div>`;}
  const id=r.ids[r.i],i=ideaById(id),q=Q[id],c=courseById(i.lesson.course),f=a.fb;
  let body='';
  if(q.f==='choice')body=q.o.map((o,k)=>{const cls=f?k===q.a?'right':k===f.pick?'wrong':'dim':'';return`<button class="opt ${cls}" data-do="pick" data-x="${k}" ${f?'disabled':''}><span>${o}</span>${f&&k===q.a?'<em>✓ Correct answer</em>':f&&k===f.pick?'<em>✗ Your answer</em>':''}</button>`;}).join('');
  if(q.f==='number')body=`<div class="formula">${q.hint}</div>${f?`<p class="opt ${f.ok?'right':'wrong'}"><span>You answered ${esc(f.pick)}</span><em>${f.ok?'✓ Correct':'✗ It is '+q.a}</em></p>`:`<form class="numf"><input type="text" inputmode="decimal" id="num" aria-label="Your answer" placeholder="Your answer" autocomplete="off"><button class="b gold" type="submit">Check</button></form>`}`;
  if(q.f==='recall')body=!a.shown?`<p class="soft">Say it in your head, or out loud.</p>${B('flip','Show the answer',{k:'wide gold'})}`:`<p class="ans">${q.a}</p>${f?'':`<span class="label">How did you do?</span><div class="rate">${B('rate','✗ Missed it',{x:0})}${B('rate','≈ Nearly',{x:1})}${B('rate','✓ Got it',{x:2})}</div>`}`;
  return bar(`${c.code} · ${i.lesson.title}`,'',{close:true})+`<div class="body"><div class="dots2" aria-label="Question ${r.i+1} of ${r.ids.length}">${r.ids.map((_,k)=>`<i class="${k<r.i?'on':k===r.i?'now':''}"></i>`).join('')}</div>${a.side?'':planks(ST.planks)}
  <h2 class="q">${q.q}</h2>${body}${f?`<div class="why" role="status"><b>${f.ok?'✓ Right':'✗ Not yet'}</b><p>${q.why||q.a}</p>${quote(i,i.lesson.id)}<p class="soft">${f.ok?'Comes back in a few days.':'This one comes back soon.'}</p></div>`:''}</div>${f?`<div class="foot">${B('nextQ','Continue',{k:'gold wide'})}</div>`:''}`;},
  bind(n){const f=n.querySelector('.numf');if(f)f.onsubmit=e=>{e.preventDefault();const v=$('num').value.trim().replace(',','.');if(v==='')return;const s=UI.top;answer(s,Number(v)===Q[s.args.r.ids[s.args.r.i]].a,v);};n.querySelector('.why')?.scrollIntoView({block:'nearest'});},
  back(s){const r=s.args.r;if(!s.args.side&&r.i>0&&r.i<r.ids.length)UI.toast('Saved. Resume any time.');}};
function answer(s,ok,pickv){const r=s.args.r,id=r.ids[r.i];if(s.args.fb)return;grade(id,ok);s.args.fb={ok,pick:pickv};if(ok){r.right++;if(!s.args.side)ST.planks=Math.min(8,ST.planks+1);beep(880,.25,.06);}else{r.again.push(id);beep(220,.2,.05);}save();UI.paint(s);}
DO.pick=(k,_,s)=>answer(s,+k===Q[s.args.r.ids[s.args.r.i]].a,+k);
DO.flip=(_,__,s)=>{s.args.shown=true;UI.paint(s);};
DO.rate=(k,_,s)=>answer(s,+k===2,+k);
DO.nextQ=(_,__,s)=>{const r=s.args.r;r.i++;s.args.fb=null;s.args.shown=false;if(r.i>=r.ids.length){if(!s.args.side){ST.round=null;if(r.plan)tick(r.plan);}chime();}save();UI.paint(s);s.node.querySelector('.body').scrollTop=0;};
DO.finish=()=>UI.closeAll();

function openMix(){go('mix',{});}
SCREENS.mix={theme:'seed',view:()=>bar('Choose a round','',{close:true})+`<div class="body stagger">${[['','Mixed','What needs you most, across courses'],...COURSES.map(c=>[c.id,`${c.code} ${c.name}`,`${due(i=>i.lesson.course===c.id).length} waiting`])].map(([id,t,s])=>`<button class="item" data-do="mixGo" data-x="${id}"><span class="grow"><b>${t}</b><small>${s}</small></span>${icon('right')}</button>`).join('')}</div>`};
DO.mixGo=id=>{UI.drop();UI.stack.length||UI.el().classList.remove('on');UI.unguard();startRound(roundIds(id?i=>i.lesson.course===id:null),'round');};

/* ---------- explain it to Zuri ---------- */
const POINTS={comp:[['It goes for the active site',/active site|same site|chair|compet/i],['Apparent Km goes up',/km[^.]*(up|rise|increas|higher)|(rais|increas)[^.]*km/i],['Vmax stays the same',/vmax[^.]*(same|unchang|not change)|(same|unchang)[^.]*vmax/i]],
  noncomp:[['It binds away from the active site',/away|elsewhere|other site|different site|allosteric/i],['Vmax goes down',/vmax[^.]*(down|lower|fall|decreas|reduc)|(lower|reduc|decreas)[^.]*vmax/i],['Km stays the same',/km[^.]*(same|unchang)|(same|unchang)[^.]*km/i]]};
function pointsFor(i){if(POINTS[i.id])return POINTS[i.id];return i.def.split(/(?<=[.;])\s+|, and |, /).filter(s=>s.length>12).slice(0,3).map(s=>{const w=(s.toLowerCase().match(/[a-z]{5,}/g)||[]).slice(0,5);return[s.replace(/[.;]$/,''),new RegExp(w.join('|')||'$^','i')];});}
function openTeach(id){go('teach',{id,text:''});}
SCREENS.teach={theme:'lamp',view(a){const i=ideaById(a.id),p=pointsFor(i);
  if(a.res){const n=a.res.filter(Boolean).length;return bar('What I heard','',{close:true})+`<div class="body"><div class="orb"><i></i></div><h2 class="center">${n===p.length?'You covered it all':n?'Good start':'Let’s build it together'}</h2>${p.map(([t],k)=>`<div class="pt ${a.res[k]?'ok':''}"><b>${a.res[k]?'✓ You said':'○ Missing'}</b><span>${t}</span></div>`).join('')}${quote(i,i.lesson.id)}</div><div class="foot">${B('teachAgain','Try again')}${B('finish','Done',{k:'gold'})}</div>`;}
  return bar('Teach Zuri','',{close:true})+`<div class="body"><div class="orb"><i></i></div><h2 class="center">What is ${/^[aeiou]/i.test(i.name)?'an':'a'} ${esc(i.name)}?</h2><p class="soft center">Explain it like I missed the lecture.</p><textarea rows="6" data-f="text" aria-label="Your explanation" placeholder="Type, or tap the microphone to speak">${esc(a.text)}</textarea></div><div class="foot">${B('say','Speak',{i:'mic'})}${B('judge','Check my explanation',{k:'gold'})}</div>`;}};
DO.say=(_,__,s)=>{const i=ideaById(s.args.id);s.args.text=i.id==='comp'?'It competes with the substrate for the active site, and Vmax stays the same.':i.def.split('.')[0]+'.';UI.paint(s);UI.toast('Sample words. This preview doesn’t use your microphone.');};
DO.judge=(_,__,s)=>{const t=s.args.text.trim();if(!t){UI.toast('Say or type a sentence first');return;}const i=ideaById(s.args.id);s.args.res=pointsFor(i).map(([,re])=>re.test(t));if(s.args.res.filter(Boolean).length>=2)tick('teach');ST.done.taught++;save();UI.paint(s);chime();};
DO.teachAgain=(_,__,s)=>{s.args.res=null;UI.paint(s);};
function openTopics(){go('topics',{});}
SCREENS.topics={theme:'paper',view:()=>bar('What will you teach?','',{close:true})+`<div class="body stagger">${ideasAll().sort((a,b)=>RANK[a.state]-RANK[b.state]).map(i=>`<button class="item" data-do="topic" data-x="${i.id}"><span class="grow"><b>${esc(i.name)}</b><small>${courseById(i.lesson.course).code}</small></span>${chipS(i.state)}</button>`).join('')}</div>`};
DO.topic=id=>{PLACES.circle.S.topicId=id;UI.closeAll();};

/* ---------- ask, answered from the lectures only ---------- */
function answerFor(q,scope){const words=q.toLowerCase().match(/[a-z]{2,}/g)?.filter(w=>!['is','of','to','in','on','it','an','do','be','or','me','my','can','are','with','what','does','the','and','how','why','explain','about','difference','between'].includes(w))||[];
  const pool=ideasAll().filter(i=>!scope||i.lesson.id===scope||i.lesson.course===scope);
  const score=i=>words.reduce((n,w)=>n+(i.name.toLowerCase().includes(w)?4:0)+(i.def.toLowerCase().includes(w)?1:0),0);
  return pool.map(i=>[score(i),i]).filter(x=>x[0]>1).sort((a,b)=>b[0]-a[0]).slice(0,2).map(x=>x[1]);}
const scopeName=s=>!s?'all your lectures':lessonById(s)?.title||courseById(s)?.name;
function openAsk(scope){go('ask',{scope,log:[],q:''});}
SCREENS.ask={theme:'paper',view(a){const sugg=['What is Km?','What does a counter-offer do?','Explain a confidence interval'];
  return bar('Ask','',{close:true})+`<div class="body chat"><div class="row2"><span class="soft">Looking in ${esc(scopeName(a.scope))}</span>${a.scope?B('widen','Search everything',{k:'link'}):''}</div>
  ${a.log.length?a.log.map(m=>`<p class="me">${esc(m.q)}</p><div class="them">${m.ids.length?m.ids.map(id=>{const i=ideaById(id);return`<p class="serif"><b>${esc(i.name)}.</b> ${i.def}</p>${quote(i,i.lesson.id)}`;}).join('')+B('askQuiz','Quiz me on this',{k:'chip',x:m.ids.join(',')}):'<p>I can’t find that in these lectures, so I won’t guess. Try another word, or search everything.</p>'}</div>`).join(''):`<p>Ask about anything you were taught. Answers come with the moment your lecturer said it.</p>${sugg.map(q=>B('suggest',q,{k:'chip',x:q})).join(' ')}`}</div>
  <form class="foot askf"><input type="text" data-f="q" value="${esc(a.q)}" aria-label="Your question" placeholder="Ask your lectures" autocomplete="off"><button class="b gold" type="submit" aria-label="Send">${icon('send')}</button></form>`;},
  bind(n,a,s){n.querySelector('.askf').onsubmit=e=>{e.preventDefault();ask(s,s.args.q);};const b=n.querySelector('.body');if(a.log.length)b.scrollTop=b.scrollHeight;}};
function ask(s,q){q=q.trim();if(!q)return;s.args.log.push({q,ids:answerFor(q,s.args.scope).map(i=>i.id)});s.args.q='';UI.paint(s);}
DO.suggest=(q,_,s)=>ask(s,q);
DO.widen=(_,__,s)=>{s.args.scope=null;s.args.log=s.args.log.map(m=>({q:m.q,ids:answerFor(m.q).map(i=>i.id)}));UI.paint(s);};
DO.askQuiz=ids=>startRound(ids.split(','),null,true);
DO.ask=id=>openAsk(id);

/* ---------- search: ideas, lecture moments, lessons and actions in one box ---------- */
function hits(q){q=q.trim().toLowerCase();const has=s=>s.toLowerCase().includes(q);const out=[];
  const acts=[['Start a practice round','doRound'],['Record a lecture','doHall'],['Explain an idea to Zuri','doTeach'],['See your sky','doSky'],['Settings','settings']];
  acts.filter(([t])=>!q||has(t)).forEach(([t,d])=>out.push(['Actions',t,'',d,'']));
  if(q){ideasAll().filter(i=>has(i.name)||has(i.def)).forEach(i=>out.push(['Ideas',i.name,WORDS[i.state],'idea',i.id]));
    allLessons().forEach(l=>{if(has(l.title)||has(l.summary))out.push(['Lessons',l.title,courseById(l.course).code,'lessonGo',l.id]);l.stressed.forEach(([at,t])=>has(t)&&out.push(['Said in class',`“${t}”`,`${l.title} · ${mmss(at)}`,'listen',l.id+':'+at]));l.ideas.forEach(i=>has(i.quote)&&out.push(['Said in class',`“${i.quote}”`,`${l.title} · ${mmss(i.at)}`,'listen',l.id+':'+i.at]));});}
  return out;}
const hitsHTML=q=>{const h=hits(q);if(!h.length)return`<p class="soft">Nothing in your lectures matches “${esc(q)}”.</p>${B('askThis','Ask Zuri instead',{k:'gold',x:q})}`;let g='';return h.map(([group,t,s,d,x])=>`${group!==g?`<span class="label">${g=group}</span>`:''}<button class="item" data-do="${d}" data-x="${esc(x)}"><span class="grow"><b>${esc(t)}</b>${s?`<small>${s}</small>`:''}</span></button>`).join('');};
function openSearch(){go('search',{q:''});}
SCREENS.search={theme:'paper',view:a=>bar('Find anything','',{close:true})+`<div class="body"><input type="text" id="sq" data-f="q" value="${esc(a.q)}" aria-label="Search" placeholder="Km, counter-offer, record…" autocomplete="off"><div id="hits">${hitsHTML(a.q)}</div></div>`,
  bind(n){n.querySelector('#sq').oninput=e=>{n.querySelector('#hits').innerHTML=hitsHTML(e.target.value);};}};
const leaveTo=fn=>{UI.closeAll(fn);};
DO.lessonGo=id=>{UI.replace('lesson',{id});};
DO.doRound=()=>leaveTo(()=>startRound(roundIds(),'round'));
DO.doHall=()=>leaveTo(()=>travel('hall'));
DO.doTeach=()=>leaveTo(()=>travel('circle'));
DO.doSky=()=>leaveTo(()=>travel('observatory'));
DO.askThis=q=>{UI.replace('ask',{scope:null,log:[],q:''});ask(UI.top,q);};

/* ---------- listen: read along from the moment ---------- */
DO.listen=x=>{const[id,at]=x.split(':');DO.shutSheet();const l=lessonById(id),lines=TRANSCRIPT[id]&&Math.abs(+at-860)<60?TRANSCRIPT[id]:[...l.stressed.map(([t,q])=>[t,q]),...l.ideas.map(i=>[i.at,i.quote])].sort((a,b)=>a[0]-b[0]).filter((v,i,a)=>!i||v[1]!==a[i-1][1]);
  let k=0;lines.forEach((v,i)=>{if(v[0]<=+at)k=i;});go('listen',{id,lines,k,on:true,speed:1});};
SCREENS.listen={theme:'night',view(a){const l=lessonById(a.id);return bar('Listen',B('speed',a.speed+'×',{k:'chip',a:'Playback speed'}))+`<div class="body"><h2>${l.title}</h2><p class="soft">${mmss(a.lines[a.k][0])} of ${l.len}</p>${a.lines.map(([t,s],i)=>`<button class="say ${i===a.k?'now':''}" data-do="seek" data-x="${i}"><em>${mmss(t)}</em><span>${s}</span></button>`).join('')}<p class="soft">This preview shows the words without the audio.</p></div><div class="foot">${B('seek','',{i:'left',x:Math.max(0,a.k-1),a:'Previous line'})}${B('toggle',a.on?'Pause':'Play',{k:'gold',i:a.on?'pause':'play'})}${B('seek','',{i:'right',x:Math.min(a.lines.length-1,a.k+1),a:'Next line'})}</div>`;},
  bind(n,a,s){s.timers.forEach(clearTimeout);s.timers=[];n.querySelector('.say.now')?.scrollIntoView({block:'nearest'});if(a.on&&a.k<a.lines.length-1)s.timers.push(setTimeout(()=>{a.k++;UI.paint(s);},3200/a.speed));}};
DO.seek=(k,_,s)=>{s.args.k=+k;UI.paint(s);};
DO.toggle=(_,__,s)=>{s.args.on=!s.args.on;UI.paint(s);};
DO.speed=(_,__,s)=>{s.args.speed={1:1.5,1.5:2,2:1}[s.args.speed];UI.paint(s);};

/* ---------- exam plan: a calm paid extra, never a dead end ---------- */
function openExam(){go('exam',{});}
SCREENS.exam={theme:'lamp',view:()=>{const d=due(i=>i.lesson.course==='bio');return bar('Day-by-day plan','',{close:true})+`<div class="body"><h2>Nine days, laid out</h2><p>A plan across all your BIO 201 lectures: what to practise each day, weakest first, with a one-page sheet for the night before.</p>
  <ol class="days">${[['Today',d.slice(0,2)],['In 3 days',d.slice(2,4)],['In 6 days',[]],['Exam eve',[]]].map(([t,l],i)=>`<li class="${i?'locked':''}"><b>${t}</b><span>${l.length?l.map(x=>esc(x.name)).join(', '):i<3?'Review what slipped':'Cram sheet and a light round'}</span></li>`).join('')}</ol>
  <div class="card2"><h3>Part of Pro</h3><p class="soft">Today’s practice, your lessons and your sky stay free.</p><div class="row2">${B('soon','See plans',{k:'gold',x:'Opens the plans page in the app'})}${B('doRound','Practise free')}</div></div></div>`;}};

/* ---------- add a lecture, and settings ---------- */
function openAdd(){go('add',{});}
SCREENS.add={theme:'paper',view:()=>bar('Add a lecture','',{close:true})+`<div class="body stagger">${[['Record now','In the lecture hall','doHall',''],['Import audio or video','From your phone','soon','Opens your files in the app'],['A YouTube lecture','Paste the link','soon','Paste a link in the app'],['Slides or notes','PDF, photo or text','soon','Opens your files in the app']].map(([t,s,d,x])=>`<button class="item" data-do="${d}" data-x="${x}"><span class="grow"><b>${t}</b><small>${s}</small></span>${icon('right')}</button>`).join('')}</div>`};
function openSettings(){go('settings',{});}
DO.settings=()=>{DO.shutSheet();if(UI.stack.length)UI.go('settings',{});else openSettings();};
const applyPrefs=()=>{stage.style.setProperty('--zoom',[1,1.15,1.3][ST.text-1]||1);stage.dataset.big=ST.text;calm=REDUCED||ST.calm;stage.classList.toggle('calm',calm);};
SCREENS.settings={theme:'paper',view:()=>bar('Make it comfortable','',{close:true})+`<div class="body"><span class="label">Text size</span><div class="row2">${[['Normal',1],['Large',2],['Largest',3]].map(([t,v])=>B('textsize',t,{k:'chip',x:v,p:ST.text===v})).join('')}</div>
  <div class="card2" style="margin-top:16px">${toggle('pref','calm',ST.calm,'Calm motion','No camera swoops or drifting')}${toggle('pref','list',!$('list').hidden,'List view','The same places as a plain list, without 3D')}${toggle('pref','sound',soundOn,'Sound','Soft chimes')}</div>
  <div class="row2">${B('tod','Change time of day')}${B('reset','Start the demo again',{k:'link'})}</div></div>`};
DO.textsize=(v,_,s)=>{ST.text=+v;save();applyPrefs();UI.paint(s);};
DO.pref=(k,_,s)=>{if(k==='calm'){ST.calm=!ST.calm;save();applyPrefs();}else if(k==='sound'){soundOn=!soundOn;chime();}else{$('list').hidden=!$('list').hidden;paintList();}UI.paint(s);};
DO.tod=()=>{timeName={day:'dusk',dusk:'night',night:'day'}[timeName];UI.closeAll();};
DO.reset=()=>{try{localStorage.removeItem('study-world');}catch(e){}location.reload();};

/* ---------- the list view: everything the world does, without the world ---------- */
function paintList(){const l=$('list');if(l.hidden)return;const next=plan().find(s=>!s.done);
  l.innerHTML=`<h2>Study</h2><button data-l="next" class="go">${next?'Next: '+next.t:'Practise anyway'}</button>${[['round','Practise',`${due().length} ideas waiting`],['lessons','Lessons',`${allLessons().length} on the shelf`],['record','Record a lecture',''],['teach','Explain an idea',''],['ask','Ask your lectures',''],['progress','Progress',`${ideasAll().filter(i=>i.state==='solid').length} of ${ideasAll().length} solid`],['world','Back to the world','']].map(([k,t,s])=>`<button data-l="${k}"><b>${t}</b><small>${s}</small></button>`).join('')}`;
  l.querySelectorAll('[data-l]').forEach(b=>b.onclick=()=>({next:()=>next?ACT.step(next.k):startRound(roundIds()),round:()=>startRound(roundIds(),'round'),lessons:openSearchLessons,record:()=>{l.hidden=true;show('hall');},teach:openTopics,ask:()=>openAsk(null),progress:openTopics,world:()=>{l.hidden=true;show(here);}})[b.dataset.l]());}
function openSearchLessons(){go('lessons',{});}
SCREENS.lessons={theme:'paper',view:()=>bar('Lessons','',{close:true})+`<div class="body">${allLessons().map(l=>`<button class="item" data-do="lessonGo" data-x="${l.id}"><span class="grow"><b>${l.title}</b><small>${courseById(l.course).code} · ${l.when}</small></span></button>`).join('')}</div>`};

/* ---------- start ---------- */
$('mapb').innerHTML=ic('map');$('findb').innerHTML=icon('search');$('askb').innerHTML=ic('ask');$('setb').innerHTML=icon('tune');
$('mapb').onclick=()=>wipe(()=>{show('map');});$('findb').onclick=openSearch;$('askb').onclick=()=>openAsk(scene==='town'&&here==='library'?PLACES.library.S.pick:null);$('setb').onclick=openSettings;
applyPrefs();paintTags();show(PLACES[location.hash.slice(1)]?location.hash.slice(1):location.hash==='#map'?'map':'quad');
if(!gl){$('list').hidden=false;paintList();}else requestAnimationFrame(loop);
window.__world={manual:false,step(s){manual=true;this.manual=true;for(let t=0;t<s;t+=1/30)update(1/30);render();},show,travel,act,tap,project,get scene(){return scene;},get here(){return here;}};
