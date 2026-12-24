'use strict';
/* Two frames, one page at a time, and what every button does. */
const V={'3d':{root:stage,page:pageEl,top:$('top'),nav:$('nav'),dr:$('drawer'),toast:$('toast')},pro:{root:$('pro'),page:$('ppage'),top:$('ptop'),nav:$('pnav'),dr:$('pdrawer'),toast:$('ptoast')}};
let LOOK='3d',ACTIVE='3d',opened=null;const trail=[];
const shown=()=>LOOK==='both'?['3d','pro']:[LOOK];
const view=()=>V[shown().includes(ACTIVE)?ACTIVE:shown()[0]];
const look_=()=>seg([['3d','3D'],['pro','Professional']],LOOK==='both'?null:LOOK,'look','How Work looks');

function navHtml(d){return TABS.map(([k,l,i])=>`<button class="${k}" aria-current="${d.tab===k?'page':'false'}" ${act('tab',k)}><span class="ni">${ico(i)}</span><span>${l}</span>${k==='today'&&S.asks.length?`<em>${S.asks.length}</em>`:''}</button>`).join('');}
function paint(fresh=false){const d=PAGES[route],fo=document.activeElement,fk=fo?.dataset?.k,fv=fo?.closest?.('#pro')?'pro':'3d',ss=fk?[fo.selectionStart,fo.selectionEnd]:null;
  for(const k of shown()){const v=V[k],o=d.f(k,ARG),y=v.page.scrollTop,home=route==='today',t=k==='3d'&&stageOf();
    const top=home&&LOOK!=='both'?look_():'',backB=TABS.some(t=>t[0]===route)?'':`<button class="round" aria-label="Back" ${act('back')}>${ico('back')}</button>`;
    if(k==='3d'){v.top.innerHTML=(backB||`<button class="round" aria-label="Search Work" ${act('go','search')}>${ico('search')}</button>`)+(top||`<h1>${esc(o.title)}</h1>`)+(t?`<button class="round" aria-label="${BIG?'Smaller world':'Bigger world'}" aria-pressed="${BIG}" ${act('big')}>${ico('grow')}</button>`:'<span class="round ghost"></span>');
      const lead=`<div class="lead">${o.sub?`<p class="sub">${esc(o.sub)}${o.pill||''}</p>`:o.pill?`<p class="sub">${o.pill}</p>`:''}${o.lede?`<h2>${esc(o.lede)}</h2>`:''}${o.note?`<p class="note_">${esc(o.note)}</p>`:''}${o.cta?`<div class="cta">${o.cta}</div>`:''}</div>`;
      let w=v.page.querySelector('.win'),sh=v.page.querySelector('.sheet');if(!sh){v.page.innerHTML='<div class="win"></div><div class="sheet"></div>';w=v.page.firstChild;sh=v.page.lastChild;}
      winEl=t?w:null;w.style.display=t?'':'none';w.classList.toggle('big',BIG);w.classList.toggle('home',home);w.setAttribute('aria-label','The world for this page. Everything in it is also on the page below.');sh.innerHTML=`<i class="grip"></i>`+lead+o.body;v.root.classList.toggle('flat',!t);v.root.dataset.page=route;}
    else{v.top.innerHTML=(backB||`<b class="brand">Work</b>`)+(top||`<h1>${esc(o.title)}</h1>`)+`<button class="round" aria-label="Search Work" ${act('go','search')}>${ico('search')}</button>`;
      v.page.innerHTML=`<div class="doc"><header class="ph"><div><h2>${esc(o.title)}${o.pill||''}</h2>${o.sub?`<p class="sub">${esc(o.sub)}</p>`:''}</div>${o.cta?`<div class="cta">${o.cta}</div>`:''}</header>${o.lede?`<p class="ledep">${esc(o.lede)}${o.note?' '+esc(o.note):''}</p>`:''}${o.body}</div>`;v.root.dataset.page=route;v.top.classList.toggle('home',home);}
    v.nav.innerHTML=navHtml(d);if(fresh){v.page.scrollTop=0;}else v.page.scrollTop=y;scrolled(k);}
  if(fk&&V[fv]){const e=V[fv].page.querySelector(`[data-k="${CSS.escape(fk)}"]`)||V[fv].dr.querySelector(`[data-k="${CSS.escape(fk)}"]`);if(e){e.focus({preventScroll:true});try{e.setSelectionRange(ss[0],ss[1]);}catch(_){}}}
  if(route==='zuri'&&S.chat.length)for(const k of shown()){const m=V[k].page.querySelectorAll('.chat .me');m[m.length-1]?.scrollIntoView({block:'center'});}
  const sel=$('jump');if(sel)sel.value=route;for(const b of document.querySelectorAll('#modes button'))b.setAttribute('aria-pressed',b.dataset.x===LOOK);}
function scrolled(k){const v=V[k];v.top.classList.toggle('solid',k==='pro'?v.page.scrollTop>40:v.page.scrollTop>winH()-84);if(k==='3d'&&v.page.scrollTop>40)$('bubble').classList.remove('on');}
for(const k in V)V[k].page.addEventListener('scroll',()=>scrolled(k),{passive:true});

function defArg(n){return ({project:'atlas',task:'t1',prepare:'m1',note:'n1',person:'priya',check:'w1',send:'follow'})[n]||'';}
function show(n,a=''){if(!PAGES[n])return;route=n;ARG=a;EDIT=false;EDITN=false;shut();if(n==='project'){const i=S.projects.findIndex(p=>p.id===a);if(i>=0)ISLE=i;}if(n!=='zuri')CTX=n==='project'?a:n==='task'?by('tasks',a)?.p||'':'';
  try{history.replaceState(history.state,'','#'+(n==='settings'?'worksettings':n)+(a&&/^[\w-]+$/.test(a)?'-'+a:''));}catch(e){}
  paint(true);if(shown().includes('3d')){const v=$('veil');v.classList.remove('go');void v.offsetWidth;v.classList.add('go');enter();render_();if(HINT[n]&&!S.greeted[n]){S.greeted[n]=1;setTimeout(()=>{if(route===n)say(HINT[n],4.5);},1100);}}}
const render_=()=>{if(playing())try{updateCam(0);render();}catch(e){console.error(e);}};
let lock=0;
function setLook(k){if(k==='both'&&innerWidth<900)k='3d';LOOK=k;ACTIVE=k==='pro'?'pro':'3d';document.body.dataset.look=k;try{localStorage.setItem('work-look',k);}catch(e){}paint();if(k!=='pro'){enter();render_();}}
function theme(){const r=document.documentElement,n=THEME==='auto'?(r.dataset.theme?r.dataset.theme==='dark':matchMedia('(prefers-color-scheme: dark)').matches):THEME==='dark';if(n!==dark){dark=n;env=envFor(stageOf());}document.body.classList.toggle('dark',dark);}

/* ---------- small windows ---------- */
function sheet(h){const v=view();opened=v;v.dr.innerHTML=`<div class="scrim" ${act('shut')}></div><div class="panel" role="dialog" aria-modal="true">${h}</div>`;v.dr.classList.add('on');v.dr.querySelector('.panel input,.panel textarea')?.focus();}
function shut(){for(const k in V){V[k].dr.classList.remove('on');V[k].dr.innerHTML='';}opened=null;}
let toastT=null,undoFn=null;
function toast(t,undo){for(const k in V)V[k].toast.classList.remove('on');const e=view().toast;undoFn=undo||null;e.innerHTML=`<span>${esc(t)}</span>${undo?`<button ${act('undo')}>Undo</button>`:''}`;e.classList.add('on');clearTimeout(toastT);toastT=setTimeout(()=>e.classList.remove('on'),undo?6000:3600);}
/** Every change goes through here, so every change can be undone. */
function change(msg,fn){undoFn=null;for(const k in V)V[k].toast.classList.remove('on');const was=structuredClone(S);fn();paint();if(msg)toast(msg,()=>{const chat=S.chat;S=was;S.chat=chat;paint();});}
const ask_=(t,s,val,ok,l='Save')=>{DR.sheet=val||'';sheet(`<h3>${esc(t)}</h3>${s?`<p>${esc(s)}</p>`:''}<form data-form="sheetOk"><input data-k="sheet" value="${esc(val||'')}" aria-label="${esc(t)}"><div class="cta"><button class="btn">${l}</button>${btn('shut','','Cancel','quiet')}</div></form>`);SHEETOK=v=>{shut();if(v)ok(v);};};
let SHEETOK=null;
const pickList=(t,l)=>sheet(`<h3>${esc(t)}</h3>${list(l)}`);
/* a flight in the world for something done with a button */
function send3(id,to,kind){const p=POS[id];if(!p||!playing())return;delete POS[id];fly([...p],to,deckColor(by('tasks',id)?.p),{kind});}

/* ---------- the changes themselves, shared by both views and by dragging ---------- */
const act_={
 tick(id){const t=by('tasks',id);if(!t)return;const z=stageOf()?.zones?.()[0];if(t.st!=='done'&&z?.id==='done')send3(id,z.p,route==='project'?'block':'parcel');else if(t.st!=='done'&&playing()&&stageOf())gold([zuri.x,zuri.y+1,zuri.z],26);GROW=1;
  change(t.st==='done'?'Back on the list.':`Done: ${t.t}`,()=>{const x=by('tasks',id);x.st=x.st==='done'?'todo':'done';x.isNew=0;S.asks=S.asks.filter(a=>a.task!==id);});},
 due(id,o){change(o===''?'No date now.':'Moved to '+dayName(+o).toLowerCase()+'.',()=>{by('tasks',id).due=o===''?null:+o;});},
 agenda(i,on){change('',()=>{S.agenda[i].on=on??(S.agenda[i].on?0:1);});},
 wrap(k){const w=S.wrap[S.wi];if(k==='all'){change('Kept the rest.',()=>{while(S.wi<S.wrap.length){S.wres[S.wi++]='keep';}for(const w of S.wrap){const x=by(...w.ref);if(x)x.isNew=0;}});return;}
  if(k==='back'){S.wi--;const o=S.wrap[S.wi];if(S.wres[S.wi]==='drop'&&o.gone)S[o.ref[0]].push(o.gone);S.wres.length=S.wi;paint();return;}if(!w)return;
  if(k==='edit'){ask_('Fix it','Say it the way you would.',w.t,v=>change('Changed.',()=>{const q=S.wrap[S.wi];q.t=v;const x=by(...q.ref);if(x)x.t=v;}));return;}
  if(POS.wrap&&playing()){const z=stageOf()?.zones?.().find(z=>z.id===k);if(z)fly([...POS.wrap],z.p,'#ffffff',{kind:'card',d:.55});delete POS.wrap;}
  change(k==='keep'?'Kept.':'Removed.',()=>{const q=S.wrap[S.wi],x=by(...q.ref);if(k==='keep'){if(x)x.isNew=0;}else{q.gone=x;S[q.ref[0]]=S[q.ref[0]].filter(y=>y!==x);}S.wres[S.wi++]=k;});},
 file(id,p){const x=by('inbox',id);if(!x)return;change(`Filed in ${P(p).name}.`,()=>{const x=by('inbox',id);S.inbox=S.inbox.filter(y=>y.id!==id);S.notes.push({id:newId('n'),t:x.t,p,k:x.k.split(',')[0],o:0,body:[x.line]});});},
 addTask(text,p){const t=readTask(text,p);if(!t.t)return;change(`Added: ${t.t}, ${dueName(t.due).toLowerCase()}`,()=>S.tasks.push(t));return t;},
 newProject(name){const c=['#3f8fb8','#b5862a','#7a5cc4','#c25a4a'][S.projects.length%4],id=newId('p');change('Project started.',()=>{S.projects.push({id,name,short:name.split(' ')[0].slice(0,12),color:c,kind:['cafe','tower','office'][S.projects.length%3],status:'Active',client:'',since:0,stands:'',changed:[],parts:[{id:'x1',kind:'facts'},{id:'x2',kind:'questions'}],facts:[]});});ISLE=S.projects.length-1;return id;},
 addPart(p,k){const base={budget:{kind:'table',title:'Budget',cols:['Item','Amount'],rows:P(p).parts.some(x=>x.title==='Costs')?[['Design','4,200'],['Build','6,300'],['Testing','1,500']]:[['Add amounts in your notes','']],total:P(p).parts.some(x=>x.title==='Costs')?'12,000':'',src:'your notes'},tracker:{kind:'table',title:'Tracker',cols:['What','When'],rows:[...S.tasks.filter(t=>t.p===p&&t.who!=='me').map(t=>[t.t,dueName(t.due)])],src:'what others owe you',track:1},timeline:{kind:'timeline'},risks:{kind:'risks'}}[k];change('Added to the page.',()=>{P(p).parts.push({...base,id:newId('x'),isNew:1});});},
 example(run){DR.paste='Priya: salons want the reminder at 9 in the morning.\nSam: bank keys land Thursday, I’ll send them over.\nPriya: budget can go to 13,500 so testing runs longer.\nWe agreed refunds are free up to 24 hours before.\nI need to extend the testing plan by Friday.';if(run)this.read('atlas');else paint();},
 read(pid){const text=(DR.paste||'').trim();if(!text)return toast('Paste or write something first.');const p=pid&&by('projects',pid)||S.projects.find(p=>!p.locked&&new RegExp('\\b'+p.short.replace(/\W/g,'.')+'\\b','i').test(text))||S.projects.find(p=>!p.locked);
  if(!p){const id=this.newProject('My first project');return this.read(id);}
  if(!S.ai||S.dial==='off'){change('Saved in Notes.',()=>{S.notes.push({id:newId('n'),t:cut(text.split('\n')[0],40),p:p.id,k:'Written',o:0,body:text.split('\n').filter(Boolean)});});DR.paste='';show('notes');return;}
  READING=true;paint();for(const k of shown())V[k].page.scrollTop=0;const run=route;
  setTimeout(()=>{READING=false;const add=[],asks=[],lines=text.split(/\n+/).map(s=>s.trim()).filter(Boolean),title=/Priya: salons/.test(text)?'Pasted chat':cut(lines[0],40),src=title,dup=[];const has=(l,t)=>S[l].some(x=>x.t.toLowerCase()===t.toLowerCase());
    for(const raw of lines){const s=raw.replace(/^[-•*]\s*/,'').replace(/^[A-Z][a-z]+:\s*/,''),cap=x=>x.charAt(0).toUpperCase()+x.slice(1).replace(/[.]$/,'');let m;
      if((m=s.match(/budget .*?([\d,]{4,})/i))&&p.facts.some(f=>/budget/i.test(f.k))){const f=p.facts.find(f=>/budget/i.test(f.k));if(f.v!==m[1])asks.push({id:newId('q'),kind:'change',p:p.id,t:'Change the budget?',fact:f.k,old:f.v,neu:m[1],q:s,src});}
      else if((m=s.match(/(?:we )?(?:agreed|decided)(?: that| to)? (.+)/i))){const t=cap(m[1]);has('decisions',t)?dup.push(t):add.push({k:'Decision',t,list:'decisions',obj:{id:newId('d'),t,p:p.id,when:0,src,ok:0,isNew:1,why:'Not said in the note.'}});}
      else if((m=s.match(/^(?:i|we) (?:need to|must|have to|should|will)\s+(.+)|^i[’']ll (.+)|^to-?do:?\s*(.+)/i))){const o=readTask(m[1]||m[2]||m[3],p.id);o.isNew=1;o.src=src;o.q=s;has('tasks',o.t)?dup.push(o.t):add.push({k:'Task, '+dueName(o.due).toLowerCase(),t:o.t,list:'tasks',obj:o});}
      else if(/bank keys/i.test(s))dup.push('The bank keys');
      else if(/\?$/.test(s)){add.push({k:'Open question',t:s,list:'questions',obj:{id:newId('u'),t:s,p:p.id,src}});}
      else if((m=s.match(/reminder at (.+)/i)))add.push({k:'Fact',t:'Reminder time: '+cap(m[1]),fact:{k:'Reminder time',v:cap(m[1]),src,isNew:1}});}
    const off=S.dial==='ask';change('',()=>{S.notes.push({id:newId('n'),t:title,p:p.id,k:'Pasted',o:0,body:lines});for(const a of add){a.off=off;if(!off)put(a,p.id);}S.asks.push(...asks);P(p.id).changed=[...add.filter(a=>!a.off).map(a=>a.t),...P(p.id).changed].slice(0,4);
      const refs=add.filter(a=>a.obj&&!a.off).map(a=>[a.list,a.obj.id]);if(add.length&&!off)S.log.unshift({id:newId('l'),t:`Added ${plural(add.length,'thing')} to ${p.short}`,s:title+', just now',refs});
      S.found={p:p.id,added:add,asks:asks.map(a=>a.id),same:dup.length?`${dup.join(' and ')} ${dup.length>1||/keys/.test(dup[0])?'were':'was'} already on your list, so nothing was added twice.`:add.length||asks.length?'':'Nothing to add. The note is saved. This prototype only spots simple phrases; the app uses the real AI.'};});
    DR.paste='';chime();if(run!==route)toast('Zuri finished reading.');},2200);}
};
const put=(a,p)=>{if(a.fact)P(p).facts.push({...a.fact});else S[a.list].push({...a.obj});},unput=(a,p)=>{if(a.fact)P(p).facts=P(p).facts.filter(f=>f.k!==a.fact.k);else S[a.list]=S[a.list].filter(x=>x.id!==a.obj.id);};

const DO={
 go(x){const i=String(x).indexOf(':'),n=i<0?String(x):x.slice(0,i),a=i<0?'':x.slice(i+1);if(!PAGES[n])return;trail.push([route,ARG]);if(n==='add'&&!READING)S.found=null;show(n,a);},
 back(){const t=trail.pop();t?show(...t):show('today');},tab(k){trail.length=0;if(k==='add'&&!READING)S.found=null;if(k==='zuri')return DO.zuriTab();show(k);},zuriTab(){const c=route==='project'?ARG:route==='task'?by('tasks',ARG)?.p:'';CTX=c&&!P(c).locked?c:'';show('zuri');},
 shut,big(){BIG=!BIG;pageEl.scrollTo({top:0});paint();},look:setLook,undo(){for(const k in V)V[k].toast.classList.remove('on');undoFn?.();undoFn=null;},toast(x){toast(x);},
 setTab(x){const[k,v]=x.split(':');TAB[k]=v;paint();},ptab(x){TAB.project=x;EDIT=false;paint();},ttab(x){TAB.tasks=x;paint();},tview(x){TAB.tview=x;paint();},tsort(x){TAB.sort=x;paint();},
 scrollTo(id){view().page.querySelector('#'+CSS.escape(id))?.scrollIntoView({behavior:REDUCED?'auto':'smooth',block:'center'});},
 isle(i){ISLE=+i;cam.tx.t=isl(ISLE);beep(520,.1,.03);paint();},
 tick:id=>act_.tick(id),step(id){change('',()=>{const t=by('tasks',id);t.st=t.st==='todo'?'doing':t.st==='doing'&&route!=='task'?'done':'todo';});},
 due(x){const[id,o]=x.split(':');act_.due(id,o);},pri(id){change('',()=>{const t=by('tasks',id);t.pri=t.pri?0:1;});},keepNew(id){change('Kept.',()=>{by('tasks',id).isNew=0;});},
 pickP(id){pickList('Which project?',S.projects.filter(p=>!p.locked).map(p=>row({t:p.name,lead:chipDot(p.color),go:['setP',id+':'+p.id]})));},setP(x){const[id,p]=x.split(':');shut();change('Moved to '+P(p).name+'.',()=>{by('tasks',id).p=p;});},
 rem(id){pickList('Remind me',['Off','09:00','12:30','16:30'].map(r=>row({t:r,go:['setRem',id+'|'+r]})));},setRem(x){const[id,r]=x.split('|');shut();change('',()=>{by('tasks',id).rem=r==='Off'?'':r;});},
 rep(id){pickList('Repeat',['Never','Every day','Every week','Every month'].map(r=>row({t:r,go:['setRep',id+'|'+r]})));},setRep(x){const[id,r]=x.split('|');shut();change('',()=>{by('tasks',id).rep=r==='Never'?'':r;});},
 stepTick(x){const[id,i]=x.split(':');change('',()=>{const s=by('tasks',id).steps[i];s[1]=s[1]?0:1;});},
 del(x){const[l,id]=x.split(':');change(l==='inbox'?'Discarded.':'Removed.',()=>{S[l]=S[l].filter(y=>y.id!==id);});if(l==='tasks'&&route==='task')DO.back();},
 answer(x){const i=x.indexOf(':'),id=x.slice(0,i),v=x.slice(i+1),a=by('asks',id);if(!a)return;const no=v==='no';
  change(no?(a.kind==='change'?`Kept ${a.old}.`:'I won’t ask again.'):a.kind==='change'?`${a.fact} is now ${a.neu}.`:a.kind==='done'?'Marked as done.':`${v==='me'?'You test':first(v)+' tests'} the payments.`,()=>{S.asks=S.asks.filter(q=>q.id!==id);if(no)return;
   if(a.kind==='change'){const f=P(a.p).facts.find(f=>f.k===a.fact);if(f){f.was=f.v;f.v=a.neu;f.src=a.src.split(' ·')[0];}}else if(a.kind==='done')by('tasks',a.task).st='done';else S.tasks.push({id:newId('t'),t:'Test the payment step',who:v,to:v==='me'?'':'',p:a.p,due:wd(4),st:'todo',steps:[],q:a.q,src:a.src,isNew:1});});
  if(!no){GROW=1;if(playing()&&stageOf()){gold([zuri.x,zuri.y+1.1,zuri.z],26);zuri.sprout.v+=6;}}},
 nudge(id){const t=by('tasks',id);DR.nudge=`Hi ${first(t.who)}, a quick check on this: ${t.t.charAt(0).toLowerCase()+t.t.slice(1)}. Do you need anything from me?`;sheet(`<h3>Nudge ${esc(first(t.who))}</h3><textarea data-k="nudge" rows="4" aria-label="Message">${esc(DR.nudge)}</textarea><div class="cta">${btn('copyN','','Copy','','paste')}${btn('shut','','Close','quiet')}</div><p class="none">You send it yourself.</p>`);},
 copyN(){DO.copyText(DR.nudge);shut();},copy(){DO.copyText(DR.send);},copyText(t){const ok=()=>toast('Copied.'),no=()=>toast('Couldn’t copy here. Select the text instead.');try{navigator.clipboard.writeText(t).then(ok,no);}catch(e){no();}},
 makePlan(){PLAN=mine().filter(t=>t.due!=null&&t.due<=0).map(t=>t.id);chime();paint();},unplan(){PLAN=null;paint();},planAdd(id){PLAN=[...(PLAN||mine().filter(t=>t.due!=null&&t.due<=0).map(t=>t.id)),id];paint();},
 record(){sheet(`<h3>Recording</h3><p>The app’s own recorder opens here and stays as it is. When you stop, Zuri files what was said and you get a quick check.</p><div class="cta">${btn('afterRec','','See the check')}${btn('shut','','Close','quiet')}</div>`);},afterRec(){shut();DO.go('check:w1');},
 grill(){sheet(`<h3>“You said Monday. Where is the quote?”</h3><p>Zuri plays Priya. Answer as you would in the meeting.</p><textarea data-k="gr" rows="3" aria-label="Your answer"></textarea><div class="cta">${btn('grill2','','Answer')}${btn('shut','','Stop','quiet')}</div>`);},grill2(){sheet(`<h3>Start with the date you can keep.</h3><p>Then give the reason in one sentence. Your note from the call backs you up.</p><div class="cta">${btn('shut','','Done')}</div>`);},
 agenda:i=>act_.agenda(+i),wrap:k=>act_.wrap(k),
 example:()=>{act_.example(route==='add'&&shown().includes('3d')&&ACTIVE==='3d');},read:p=>act_.read(p),addMore(){S.found=null;paint();},undoAdded(i){change('',()=>{const a=S.found.added[i];a.off?put(a,S.found.p):unput(a,S.found.p);a.off=!a.off;});},
 speak(){toast('In the app this opens the microphone.');},scan(){toast('In the app this opens the camera.');},pickFile(){toast('In the app this opens your files.');},
 file(x){const[id,p]=x.split(':');if(POS[id]&&playing()){const i=S.projects.findIndex(q=>q.id===p);if(HOLES[i])fly([...POS[id]],[HOLES[i][0],HOLES[i][1],-2.2],'#fffaf0',{kind:'card',d:.6});}act_.file(id,p);},fileAll(){change('All filed.',()=>{for(const x of S.inbox)S.notes.push({id:newId('n'),t:x.t,p:x.to,k:x.k.split(',')[0],o:0,body:[x.line]});S.inbox=[];});chime();},
 elsewhere(id){pickList('File it where?',S.projects.filter(p=>!p.locked).map(p=>row({t:p.name,lead:chipDot(p.color),go:['fileTo',id+':'+p.id]})));},fileTo(x){shut();DO.file(x);},
 newProjectAsk(){ask_('New project','','',v=>{act_.newProject(v);cam.tx.t=isl(ISLE);paint();},'Start');},addPerson(){ask_('Add someone','Only you see this.','',v=>change('Added.',()=>S.people.push({id:newId('h'),name:v,role:'Added today',c:'#3f8fb8',skin:'#b98060',hair:'#2a1d1a',cut:'short',ago:0})));},
 projectMenu(id){const p=P(id);sheet(`<h3>${esc(p.name)}</h3>${seg([['Active','Active'],['On hold','On hold'],['Finished','Finished']],p.status,'pstat','Status')}${list([row({t:'Write a brief',s:'A page to send about this project',go:['go','send:'+id]}),row({t:'Copy for another AI',s:'Everything here, ready to paste into ChatGPT, Claude or Gemini',go:['briefAI',id]}),row({t:'Tidy up',s:'Repeats, finished and stale things',go:['tidy',id]}),row({t:'Rename',go:['renameP',id]}),row({t:'Lock',s:'Zuri stops reading it',go:['lock',id]}),row({t:'Delete project',s:'Undo is offered',go:['delP',id]})])}`);SHEETP=id;},
 pstat(s){change('Status: '+s.toLowerCase()+'.',()=>{P(SHEETP).status=s;});shut();},renameP(id){ask_('Rename project','',P(id).name,v=>change('Renamed.',()=>{P(id).name=v;}));},lock(id){shut();change('Locked.',()=>{P(id).locked=true;});},unlock(id){change('Unlocked.',()=>{const p=P(id);p.locked=false;if(!p.stands)p.stands='Nothing here yet. Add a note to start it.';if(!p.parts.length)p.parts=[{id:'x1',kind:'facts'}];});},
 delP(id){shut();change('Project deleted.',()=>{S.projects=S.projects.filter(p=>p.id!==id);S.tasks=S.tasks.filter(t=>t.p!==id);S.asks=S.asks.filter(t=>t.p!==id);S.meetings=S.meetings.filter(t=>t.p!==id);S.decisions=S.decisions.filter(t=>t.p!==id);S.inbox=S.inbox.filter(t=>t.to!==id);});ISLE=0;show('projects');},
 briefAI(id){const p=P(id);shut();DO.copyText(`Project: ${p.name}\nWhere it stands: ${p.stands}\n\nFacts:\n${p.facts.map(f=>'- '+f.k+': '+f.v).join('\n')}\n\nOpen tasks:\n${open_().filter(t=>t.p===id).map(t=>`- ${t.t} (${t.who==='me'?'me':first(t.who)}, ${dueName(t.due)})`).join('\n')}\n\nDecisions:\n${S.decisions.filter(d=>d.p===id).map(d=>'- '+d.t).join('\n')}`);},
 tidy(id){const l=open_().filter(t=>t.p===id&&(late(t)||t.st==='doing'));sheet(`<h3>Tidy up</h3><p>Nothing changes until you tap.</p>${l.length?list(l.map(t=>row({t:t.t,s:late(t)?'Late. Move it to tomorrow?':'Started a while ago. Done?',right:link(late(t)?'due':'tick',late(t)?t.id+':1':t.id,late(t)?'Move':'Done')}))):none('This project is tidy.')}<div class="cta">${btn('shut','','Close','quiet')}</div>`);},
 seen(id){change('',()=>{P(id).changed=[];for(const l of['tasks','decisions'])for(const x of S[l])if(x.p===id)x.isNew=0;for(const f of P(id).facts)f.isNew=0;});},
 fixFact(x){const[p,i]=x.split(':'),f=P(p).facts[i];ask_(f.k,'From '+f.src+'. Your correction stays, whatever is read later.',f.v,v=>change(f.k+' corrected.',()=>{const f=P(p).facts[i];if(f.v!==v){f.was=f.v;f.v=v;f.src='You corrected this';}}));},
 editPage(){EDIT=!EDIT;paint();},partUp(x){part(x,-1);},partDown(x){part(x,1);},partHide(x){const[p,id]=x.split(':');change('Hidden.',()=>{P(p).parts.find(q=>q.id===id).hid=1;});},partShow(x){const[p,id]=x.split(':');change('',()=>{P(p).parts.find(q=>q.id===id).hid=0;});},addPart(x){const[p,k]=x.split(':');act_.addPart(p,k);},
 answerQ(id){const q=by('questions',id);ask_(q.t,'Zuri keeps the answer as a fact.','',v=>change('Answered.',()=>{S.questions=S.questions.filter(x=>x.id!==id);P(q.p).facts.push({k:cut(q.t.replace(/\?$/,''),34),v,src:'You answered this',isNew:1});}));},
 confirm(id){const i=S.decisions.findIndex(d=>d.id===id);change('Confirmed.',()=>{const d=by('decisions',id);d.ok=1;d.isNew=0;});if(route==='decisions'&&STONES[i]&&playing())gold([STONES[i][0],1.3,STONES[i][1]],34);},replace(id){ask_('What was decided instead?','The old one is kept in history.','',v=>change('Replaced.',()=>{const d=by('decisions',id);d.was=d.t;d.t=v;d.when=0;d.src='You changed this';}));},
 book(){ask_('Book a meeting','Say it in your own words.','Atlas review with Sam Friday 3pm',v=>{const d=readDate(v)??1,t=readTask(v,''),h=t.rem?+t.rem.slice(0,2)*60+ +t.rem.slice(3):600,w=S.people.filter(p=>v.includes(p.name.split(' ')[0]));change(`Booked for ${dayName(d).toLowerCase()} at ${clock(h)}.`,()=>{S.meetings.push({id:newId('m'),t:t.t.replace(/\s+with .*$/i,''),o:d,m:h,len:45,p:(findP(v)||S.projects[0]||{}).id||'',who:w.map(p=>p.id)});S.meetings.sort((a,b)=>a.o*1440+a.m-b.o*1440-b.m);});},'Book');},
 newNote(){const id=newId('n');S.notes.push({id,t:'New note',p:S.projects.find(p=>!p.locked)?.id||'',k:'Written',o:0,body:['']});trail.push([route,ARG]);show('note',id);DO.editNote(id);},
 editNote(id){const n=by('notes',id);if(EDITN){const l=(DR.note||'').split(/\n+/).filter(x=>x.trim());EDITN=false;change('Saved. Zuri will read it in the background.',()=>{const n=by('notes',id);n.body=l.length?l:[''];if(n.t==='New note'&&l[0])n.t=cut(l[0],40);});}else{EDITN=true;n.tidy=0;DR.note=n.body.map(b=>b.replace(/\*(.+?)\|[^*]+$/,'$1')).join('\n\n');paint();}},
 tidyNote(id){const n=by('notes',id);n.tidy=n.tidy?0:1;EDITN=false;paint();},
 logUndo(id){change('Undone.',()=>{const l=by('log',id);l.off=1;for(const[k,i]of l.refs)S[k]=S[k].filter(x=>x.id!==i);});},
 ai(){S.ai=!S.ai;zuri.mood=S.ai?'open':'sleep';paint();toast(S.ai?'Zuri is on.':'Zuri is off.');},dial(k){S.dial=k;paint();},theme(k){THEME=k;theme();paint();},sound(){soundOn=!soundOn;chime();paint();},firstDay(){S=EMPTY();ISLE=0;trail.length=0;show('today');},sample(){S=SAMPLE();ISLE=0;PLAN=null;trail.length=0;show('today');},
 zuriAbout(id){trail.push([route,ARG]);CTX=id;show('zuri');},zuriWho(id){trail.push([route,ARG]);CTX='';show('zuri');DO.ask('What is open with '+first(id)+'?');},zuriNote(id){const n=by('notes',id);trail.push([route,ARG]);CTX=n.p;show('zuri');DO.ask('What is happening with '+P(n.p).short+'?');},
 ask(q){q=q.trim();if(!q)return;S.chat.push({t:q});DR.ask='';paint();zuri.sq.v+=5;setTimeout(()=>{if(!S.ai){S.chat.push({r:1,t:'I’m off right now. Turn me on and I’ll answer.'});paint();return;}const r=zuriSays(q,CTX);if(r.run){const[a,...x]=r.run;if(a==='addTask'){const t=act_.addTask(...x);r.t=t?`Added “${t.t}”${t.p?' to '+P(t.p).short:''}, ${dueName(t.due).toLowerCase()}.`:'What should I add?';if(t)r.go=['task',t.id,'Open it'];}else if(a==='newProject'){const id=act_.newProject(...x);r.go=['project',id,'Open it'];}else act_[a](...x);}
  S.chat.push({r:1,t:r.t,src:r.src,yes:r.yes,go:r.go});zuri.sprout.v+=5;paint();},REDUCED?50:650);},
 zyes(i){const m=S.chat[i];m.did=1;act_[m.yes[0]](m.yes[1]);}
};
let SHEETP=null;
function part(x,d){const[p,id]=x.split(':');change('',()=>{const l=P(p).parts,i=l.findIndex(q=>q.id===id);let j=i+d;while(l[j]?.hid)j+=d;if(l[j])l.splice(j,0,l.splice(i,1)[0]);});}
const FORM={ask:v=>DO.ask(v),addTaskQ(v){DR.qadd='';TAB.tasks='mine';act_.addTask(v,'');},addTaskP(v,p){DR['padd-'+p]='';act_.addTask(v,p);},addAgenda(v){DR.ag='';change('',()=>S.agenda.push({t:v,why:'You added this',on:1}));},addStep(v,id){DR['st-'+id]='';change('',()=>by('tasks',id).steps.push([v,0]));},pageWords(v,p){DR.words='';const x=v.toLowerCase(),k=/timeline|dates/.test(x)?'timeline':/risk/.test(x)?'risks':/budget|cost|money/.test(x)?'budget':/track|quote|supplier|table/.test(x)?'tracker':null;const hide=x.match(/(?:hide|remove) (?:the )?(\w+)/);if(hide){const q=P(p).parts.find(q=>(PARTS[q.kind](P(p),q)[0]).toLowerCase().includes(hide[1]));if(q)return DO.partHide(p+':'+q.id);}k?act_.addPart(p,k):toast('This prototype knows budget, tracker, timeline, risks and “hide …”.');},sheetOk:v=>SHEETOK?.(v)};

document.addEventListener('click',e=>{const f=e.target.closest('.frame');if(f)ACTIVE=f.id==='pro'?'pro':'3d';const b=e.target.closest('[data-do]');if(!b||DRAGC?.live)return;const fn=DO[b.dataset.do];if(!fn)return;e.preventDefault();
  if(b.dataset.fly&&!REDUCED&&!lock){lock=1;const[x,y,z]=b.dataset.fly.split(',').map(Number);cam.tx.t=x;cam.ty.t=y;cam.tz.t=z;cam.zoom.t=.42;setTimeout(()=>{lock=0;fn(b.dataset.x,b);},300);return;}fn(b.dataset.x,b);});
document.addEventListener('submit',e=>{e.preventDefault();const f=e.target,x=f.dataset.form||'',i=x.indexOf(':'),n=i<0?x:x.slice(0,i),a=i<0?'':x.slice(i+1),v=f.querySelector('input').value.trim();if(v)FORM[n]?.(v,a);});
document.addEventListener('input',e=>{const k=e.target.dataset?.k;if(!k)return;DR[k]=e.target.value;if('live'in e.target.dataset)paint();});
addEventListener('keydown',e=>{if(e.key==='Escape'){opened?shut():trail.length&&DO.back();}});
$('jump').addEventListener('change',e=>{trail.length=0;S.found=null;show(e.target.value,defArg(e.target.value));});

/* dragging a card across the board */
let DRAGC=null;
document.addEventListener('pointerdown',e=>{const c=e.target.closest?.('.bcard');if(!c||e.button>0)return;DRAGC={c,id:c.dataset.card,x:e.clientX,y:e.clientY,touch:e.pointerType==='touch',ok:e.pointerType!=='touch'};if(DRAGC.touch)DRAGC.tm=setTimeout(()=>{if(DRAGC){DRAGC.ok=true;c.classList.add('lift');}},260);});
document.addEventListener('pointermove',e=>{const d=DRAGC;if(!d)return;const m=hyp(e.clientX-d.x,e.clientY-d.y);if(!d.ok){if(m>10){clearTimeout(d.tm);DRAGC=null;}return;}if(m<6&&!d.live)return;d.live=true;d.c.classList.add('lift');d.c.style.transform=`translate(${e.clientX-d.x}px,${e.clientY-d.y}px) rotate(1.5deg)`;d.c.style.pointerEvents='none';const col=document.elementFromPoint(e.clientX,e.clientY)?.closest?.('.col');for(const q of document.querySelectorAll('.col'))q.classList.toggle('over',q===col);d.col=col;});
document.addEventListener('touchmove',e=>{if(DRAGC?.ok&&DRAGC.touch)e.preventDefault();},{passive:false});
const dropC=()=>{const d=DRAGC;if(!d)return;clearTimeout(d.tm);const k=d.col?.dataset.col,t=by('tasks',d.id);if(d.live&&k&&t&&t.st!==k){if(k==='done')chime();change(k==='done'?'Done: '+t.t:'',()=>{by('tasks',d.id).st=k;});}else{d.c.style.transform='';d.c.style.pointerEvents='';d.c.classList.remove('lift');}for(const q of document.querySelectorAll('.col'))q.classList.remove('over');setTimeout(()=>{DRAGC=null;},0);};
document.addEventListener('pointerup',dropC);document.addEventListener('pointercancel',()=>{if(DRAGC){DRAGC.col=null;dropC();}});

/* ---------- run ---------- */
const fromHash=()=>{const h=location.hash.slice(1),i=h.indexOf('-'),n=h==='worksettings'?'settings':i<0?h:h.slice(0,i),a=i<0?defArg(n):h.slice(i+1);return PAGES[n]?[n,a]:null;};
addEventListener('hashchange',()=>{const h=fromHash();if(h&&(h[0]!==route||h[1]!==ARG)){trail.push([route,ARG]);show(...h);}});
let last=null,manual=false;
function loop(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!manual&&!document.hidden&&playing()&&stageOf()){update(dt);if(pageEl.scrollTop<winH()+10)render();}requestAnimationFrame(loop);}
function start(d){d=d||{};if(d.S&&d.S.projects)S=d.S;if(d.DR)Object.assign(DR,d.DR);let k=d.look;try{k=k||localStorage.getItem('work-look');}catch(e){}k=k||(innerWidth>=900?'both':'3d');if(k==='both'&&innerWidth<900)k='3d';LOOK=k;ACTIVE=k==='pro'?'pro':'3d';document.body.dataset.look=k;theme();
  $('jump').innerHTML=[['today','Today'],['projects','Projects'],['project','A project'],['tasks','Tasks'],['task','A task'],['plan','Plan my day'],['add','Add'],['inbox','Inbox'],['zuri','Zuri'],['meetings','Meetings'],['prepare','Prepare'],['check','Check a meeting'],['notes','Notes'],['note','A note'],['people','People'],['person','A person'],['decisions','Decisions'],['week','This week'],['send','Follow-up'],['log','What Zuri did'],['more','More'],['search','Search'],['settings','Settings']].map(([k,l])=>`<option value="${k}">${l}</option>`).join('');
  const h=location.hash&&fromHash()||[d.route&&PAGES[d.route]?d.route:'today',d.arg||''];show(...h);requestAnimationFrame(loop);}
window.claude?.hot?.snapshot?.(()=>({S,DR,route,arg:ARG,look:LOOK}));
window.claude?.hot?.ready?window.claude.hot.ready(start):start(window.claude?.hot?.data);
matchMedia('(prefers-color-scheme: dark)').addEventListener('change',()=>{theme();paint();});
const themeWatch=new MutationObserver(()=>{theme();paint();});themeWatch.observe(document.documentElement,{attributes:true,attributeFilter:['data-theme']});
addEventListener('resize',()=>{if(LOOK==='both'&&innerWidth<900)setLook('3d');});
window.__world={step(s){manual=true;for(let t=0;t<s;t+=1/30)update(1/30);render();},show,DO,get S(){return S;}};
