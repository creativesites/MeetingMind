/* Garden, Practices and Seeds: their cards in the world, and their screens. */
const PA={};                                   // what a card's buttons do, ahead of the world's own actions
const inPlace=id=>scene==='town'&&here===id;
const repaintWorld=()=>{if(scene==='town')paint();};
DATA.packets||=[{id:uid(),kind:'Talk or podcast',title:'Deep work in a distracted week',items:['Write tomorrow’s three before you close the laptop','Take one real break with no screen'],link:''}];
DATA.seeds.forEach(s=>{s.link||='';s.voice||=null;});

/* ---------- small shared pieces ---------- */
const QUESTIONS=['What would make tomorrow lighter?','What took more energy today than it should have?','What made you smile today?','What do you want to keep from today?','Who was good to be around today?'];
const questionToday=()=>QUESTIONS[Math.floor(asDate(TODAY)/DAY)%QUESTIONS.length];
const chips=(act,list,sel,attr='')=>`<div class="row2 wrap">${list.map(v=>{const[x,l]=Array.isArray(v)?v:[v,v];return B(act,esc(l),{x,k:'chip',p:Array.isArray(sel)?sel.includes(x):sel===x});}).join('')}</div>`;
const sinceDays=d=>Math.round((asDate(TODAY)-asDate(d))/DAY);
const monday=()=>{const d=asDate(TODAY);return iso(new Date(+d-((d.getDay()+6)%7)*DAY));};
const weekDots=p=>`<div class="week">${'MTWTFSS'.split('').map((l,i)=>{const d=iso(new Date(+asDate(monday())+i*DAY)),on=p.kept.includes(d);return`<i class="${on?'on':''} ${d===TODAY?'now':''} ${d>TODAY?'later':''}">${on?'✓':l}</i>`;}).join('')}</div>`;
const thisWeek=p=>p.kept.filter(d=>d>=monday()).length;
const daysWeek=p=>{const n=thisWeek(p);return n+(n===1?' day':' days')+' this week';};
const sproutSvg=(p,big)=>{const n=Math.min(5,Math.ceil(p.kept.length/2));return`<svg class="sprout ${big?'big':''}" viewBox="0 0 40 48" aria-hidden="true"><path d="M20 46V${36-n*5}" stroke="#4f9a57" stroke-width="3" stroke-linecap="round"/>${Array.from({length:n},(_,i)=>`<path d="M20 ${40-i*6}q${i%2?11:-11} -2 ${i%2?13:-13} -10q${i%2?-11:11} 0 ${i%2?-13:13} 10z" fill="${i%2?'#72bd78':'#5aa862'}"/>`).join('')}${p.kept.includes(TODAY)?'<circle cx="20" cy="9" r="5.5" fill="#f4b63a"/>':n?'':'<ellipse cx="20" cy="42" rx="6" ry="4" fill="#a9744a"/>'}</svg>`;};
const shortName=(t,n=16)=>{const w=t.toUpperCase();if(w.length<=n)return w;const cut=w.slice(0,n);return cut.includes(' ')?cut.slice(0,cut.lastIndexOf(' ')):cut;};
const twoLines=t=>{const w=t.split(/\s+/);let a='';while(w.length&&(a+' '+w[0]).trim().length<=13)a=(a+' '+w.shift()).trim();let b='';while(w.length&&(b+' '+w[0]).trim().length<=13)b=(b+' '+w.shift()).trim();return[(a||w.shift()||'').toUpperCase().slice(0,14),b.toUpperCase()];};
const keepNote=(title,text,prompt=null)=>{const p=makePage({text,seconds:0,mood:null,prompt,flower:null,book:null,answer:'',q:null});if(title){p.title=title;save();}return p;};
const addTask=t=>{if(!DATA.tasks.includes(t)){DATA.tasks.push(t);save();}};

/* one microphone for the whole world, on the viewer's own dictation where the view offers it */
const MIC={on:false,denied:false,t0:0,
  /* must run straight from a tap */
  start(fail){if(this.on)return true;if(!DICT||this.denied){return false;}heard='';partial='';this.on=true;this.t0=performance.now();
    DICT.start().catch(e=>{this.on=false;if(e?.code==='stopped')return;if(e?.code==='not_granted')this.denied=true;fail?.();});return true;},
  words(){return(heard+(partial&&!partial.startsWith(' ')?' ':'')+partial).trim();},
  secs(){return Math.round((performance.now()-this.t0)/1000);},
  stop(){if(!this.on)return Promise.resolve(this.words());this.on=false;return Promise.resolve(DICT.stop()).catch(()=>{}).then(()=>this.words());}};
const noMic=()=>UI.toast('No microphone here, so type it');

/* =================================================================== GARDEN */
const lightsThisWeek=()=>Object.keys(DATA.lantern).filter(d=>d>ago(7)).length;
const tendLeft=()=>growing().filter(p=>!keptToday(p));
{const G=PLACES.garden,draw0=G.draw;
G.sync=S=>{S.answered=!!DATA.lantern[TODAY];const g=growing();for(let i=0;i<3;i++)S.g[i].t=g[i]?.45+Math.min(10,g[i].kept.length)*.085:.2;};
G.draw=S=>{draw0(S);
  if(S.rise!=null){const k=(T-S.rise)/3.4;if(k<1){const y=1.2+ease(k)*4.6,x=1.3-k*.7;BALL(null,x+sin(T*4)*.08,y,.05-k*1.5,.13*(1-k*.4),.13*(1-k*.4),.13,'#ffe9a0',{em:1,noCast:true});if(rnd()<.6)parts.push({p:[x,y-.1,.05-k*1.5],v:[rnd(-.2,.2),-.3,0],g:0,life:.9,age:0,c:hex('#ffd46a'),s:.09,k:1});}else S.rise=null;}};
G.panel=S=>{const l=S.lan;
  if(l){const listening=l.mode==='speak';return`<div class="jhead"><span class="grow"><h2>${l.q}</h2><small>Only you can see this</small></span><button class="arrow" data-a="lanClose" data-x="" aria-label="Close without keeping">${icon('close')}</button></div>
    ${listening?`<div class="listen"><b id="ltime">${clock(MIC.secs())}</b>${wave()}</div>`:''}
    <textarea id="ltext" rows="3" aria-label="Your answer" placeholder="${listening?'Zuri is listening. Take your time.':'A line is plenty.'}" ${listening?'readonly':''}>${esc(l.text)}</textarea>
    <div class="row">${listening?btn('lanPause','Stop and edit',0,'','mic'):btn('lanSpeak','Speak',0,'','mic')}${btn('lanFull','Full page')}${btn('lanKeep','Keep it',1)}</div>`;}
  const a=DATA.lantern[TODAY],left=tendLeft().length,pct=bloomPct(),n=lightsThisWeek();
  return`<div class="bar"><h2>${a?'The lantern is lit':questionToday()}</h2><div class="meter" role="img" aria-label="Garden ${pct}% in bloom"><i style="width:${pct}%"></i></div><small>${n} ${n===1?'light':'lights'} this week</small></div>
    ${a?`<p class="jtext">“${esc(excerpt(a.a,90))}”</p>`:`<div class="row">${btn('lanSpeak','Answer out loud',1,'','mic')}${btn('lanWrite','Write')}</div>`}
    <div class="tiles">${tile('water','drop','Water',!!a)}${tile('gtend','practices',left?`Tend · ${left}`:'Tended')}${tile('gadd','plant','Add')}</div>`;};
G.bind=(p,S)=>{const t=p.querySelector('#ltext');if(t&&S.lan)t.oninput=()=>{S.lan.text=t.value;};};
G.tick=S=>{const l=S.lan;if(!l||l.mode!=='speak')return;const t=$('ltext'),e=$('ltime');if(e)e.textContent=clock(MIC.secs());if(!MIC.on){l.mode='write';l.text=[l.base,MIC.words()].filter(Boolean).join(' ');paint();return;}
  const said=[l.base,MIC.words()].filter(Boolean).join(' ');if(t&&said!==l.text){l.text=t.value=said;t.scrollTop=1e4;S.g[0].v+=.6;puff([1.3,1.25,.05],3,{spread:.4,up:.8,g:0,life:1,c:'#ffd46a',s:.1,k:2});}};
}
const openLantern=(S,mode)=>{S.lan={mode,q:questionToday(),text:S.lan?.text||'',base:'',secs:0};closer(.9,.1,9);hopTo(.35,.95);zuri.prop=null;zuri.mood='happy';};
PA.lanWrite=S=>openLantern(S,'write');
PA.lanSpeak=S=>{if(!MIC.start(()=>{toast('The microphone isn’t available, so type it');if(S.lan){S.lan.mode='write';paint();}})){if(!S.lan)openLantern(S,'write');else S.lan.mode='write';noMic();return;}
  const base=S.lan?.text||'';if(!S.lan)openLantern(S,'speak');S.lan.mode='speak';S.lan.base=base;};
PA.lanPause=S=>{const l=S.lan;l.secs+=MIC.secs();l.mode='write';MIC.stop().then(w=>{if(S.lan===l){l.text=[l.base,w].filter(Boolean).join(' ');repaintWorld();}});};
PA.lanClose=S=>{MIC.stop();S.lan=null;wide();};
PA.lanKeep=S=>{const l=S.lan;if(!l)return;const done=words=>{const text=(words?[l.base,words].filter(Boolean).join(' '):l.text).trim();if(!text){toast('Say or write a line first');l.mode='write';repaintWorld();return;}
  DATA.lantern[TODAY]={a:text,q:l.q};DATA.stars.push({d:TODAY,theme:themeFrom(text),a:text});keepNote(null,text,l.q);save();S.lan=null;S.rise=T;wide();burst([1.3,1.3,.05]);zuri.mood='up';toast('Kept. Your sky has a new light.');repaintWorld();};
  if(MIC.on)MIC.stop().then(done);else done('');};
PA.gtend=S=>UI.go('tend',{},{from:project([0,.6,0])});
PA.gadd=S=>UI.go('addNew',{});
PA.water=S=>{zuri.prop='can';zuri.mood='happy';hopTo(-.55,1.7,()=>{S.g.forEach(g=>{g.v+=3;});burst([-1.55,1.2,1.15],'#8fd3ff');toast(tendLeft().length?'Lovely. A tend or two is still waiting':'Your flowers perk up');});};

const tendRow=p=>`<div class="item tend">${sproutSvg(p)}<button class="grow plain" data-do="p_open" data-x="${p.id}"><b>${esc(p.name)}</b><small>${p.how} · ${keptToday(p)?'tended today':daysWeek(p)}</small></button><button class="tick" data-do="p_tend" data-x="${p.id}" aria-pressed="${keptToday(p)}" aria-label="${keptToday(p)?'Undo':'I did'} ${esc(p.name)}">✓</button></div>`;
SCREENS.tend={theme:'garden',view(){const g=growing(),pk=DATA.packets.filter(k=>k.items.length),recent=DATA.priv.lock&&!UI.unlocked?[]:pagesNewest().filter(p=>!sealedNow(p)).slice(0,3);
  return bar('To tend today',B('p_all','All',{k:'link'}))+`<div class="body stagger">${g.map(tendRow).join('')||`<button class="item" data-do="p_new"><span class="grow"><b>Start a small practice</b><small>It grows each day you keep it.</small></span></button>`}
    ${pk.length?`<span class="label">From what you’re learning</span>${pk.map(k=>`<div class="card2 packet"><small>${k.kind.toUpperCase()}</small><h3>${esc(k.title)}</h3>${k.items.map((t,i)=>`<div class="row2 between"><span class="grow">${esc(t)}</span>${B('g_plantFrom','Plant',{x:k.id+':'+i,k:'gold chip'})}</div>`).join('')}</div>`).join('')}`:''}
    ${recent.length?`<span class="label">Recent</span>${recent.map(p=>`<button class="item" data-do="openPage" data-x="${p.id}">${mdot(p.mood)}<span class="grow"><b>${esc(p.title)}</b><small>${fmt(p.d)}</small></span></button>`).join('')}`:''}</div>`;}};
DO.g_plantFrom=x=>{const[id,i]=x.split(':'),k=DATA.packets.find(k=>k.id===id);UI.go('plant',{name:k.items[+i],source:k.title,packet:x});};

SCREENS.addNew={theme:'garden',view(){const r=(act,i,t,l,gold)=>`<button class="item${gold?' gold':''}" data-do="${act}">${icon(i)}<span class="grow"><b>${t}</b><small>${l}</small></span></button>`;
  return bar('Add to your garden','',{close:true})+`<div class="body stagger">${r('g_answer','mic','Answer today’s question',questionToday(),!DATA.lantern[TODAY])}${r('p_new','plant','Plant something','A small practice, on a rhythm you choose')}${r('s_new','seeds','Drop an idea in the jar','Say it or write it; it grows in the jar')}${r('g_journal','journal','Write in your journal','A private page, just for you')}${r('g_talk','book','Notes from a talk or video','Keep what’s worth trying')}</div>`;}};
DO.g_answer=()=>UI.closeAll(()=>{if(!inPlace('garden'))return;openLantern(state(),'write');paint();});
DO.g_journal=()=>UI.closeAll(()=>JW.startWrite(false));
DO.g_talk=()=>UI.replace('talk',{});
SCREENS.talk={theme:'garden',view(a){return bar('Notes from a talk')+`<div class="body"><input type="text" data-f="title" aria-label="What was it?" placeholder="What was it? (a talk, a video, a book)" value="${esc(a.title||'')}"><input type="text" data-f="link" aria-label="Link" placeholder="Paste a link (optional)" value="${esc(a.link||'')}" style="margin-top:8px">
  <span class="label">Worth trying</span>${[0,1,2].map(i=>`<input type="text" data-f="i${i}" aria-label="Thing to try ${i+1}" placeholder="${['One small thing to try','Another, if there is one','And a third'][i]}" value="${esc(a['i'+i]||'')}" style="margin-bottom:8px">`).join('')}<p class="soft">Each one becomes a seed packet in your garden, ready to plant.</p>${B('g_saveTalk','Keep the packet',{k:'gold wide'})}</div>`;}};
DO.g_saveTalk=()=>{const a=J(),items=[a.i0,a.i1,a.i2].map(v=>(v||'').trim()).filter(Boolean);if(!a.title?.trim()||!items.length)return UI.toast('A name and one thing to try');DATA.packets.unshift({id:uid(),kind:'Talk or video',title:a.title.trim(),items,link:a.link||''});save();UI.replace('tend',{});UI.toast('A new seed packet');};

/* ================================================================ PRACTICES */
const practiceById=id=>DATA.practices.find(p=>p.id===id);
const RHYTHMS=['Every day','Weekdays','3 times a week','Once a week'];
const toggleTend=p=>{const on=keptToday(p);p.kept=on?p.kept.filter(d=>d!==TODAY):[...p.kept,TODAY];save();return!on;};
const bedOf=p=>growing().slice(0,4).indexOf(p);
const cheer=p=>{const i=bedOf(p),S=PLACES.practices.S;if(inPlace('practices')&&i>=0){const[x,z]=PLOTS[i];S.g[i].v+=4;burst([x,1.1,z]);}else if(inPlace('garden')){PLACES.garden.S.g[Math.max(0,Math.min(2,i))].v+=4;burst([-1.55,1.2,1.15]);}else chime();zuri.mood='up';};
{const P=PLACES.practices;
P.sync=S=>{const g=growing();S.names=[0,1,2,3].map(i=>g[i]?shortName(g[i].name):'EMPTY BED');for(let i=0;i<4;i++){S.g[i].t=g[i]?.15+Math.min(12,g[i].kept.length)*.09:0;S.done[i]=g[i]&&keptToday(g[i])?1:0;}};
P.panel=S=>{const g=growing(),p=S.bed!=null?g[S.bed]:null;
  if(p)return`<div class="jhead"><span class="grow"><h2>${esc(p.name)}</h2><small>${p.how} · ${daysWeek(p)}</small></span><button class="arrow" data-a="bed" data-x="-1" aria-label="All beds">${icon('close')}</button></div>${weekDots(p)}<div class="row">${btn('tendId',keptToday(p)?'Tended today ✓':'I did it today',1,p.id)}${btn('popen','Details',0,p.id)}</div>`;
  return`<div class="jhead"><span class="grow"><h2>${g.length?tendLeft().length?'To tend today':'All tended. Well done.':'Nothing planted yet'}</h2></span></div>
    <div class="ticks">${g.slice(0,4).map(p=>`<div><button class="tname" data-a="popen" data-x="${p.id}">${esc(p.name)}</button><button class="tick" data-a="tendId" data-x="${p.id}" aria-pressed="${keptToday(p)}" aria-label="I did ${esc(p.name)}">✓</button></div>`).join('')||'<p>A practice is something small you want to keep doing. It grows each day you tend it, and nothing withers when you miss one.</p>'}</div>
    <div class="row">${btn('pall','All practices',0)}${btn('pnew','Plant',1,'','plant')}</div>`;};
}
PA.tendId=(S,id)=>{const p=practiceById(id);if(toggleTend(p)){cheer(p);toast('Tended. Well done.');}PLACES.practices.sync(PLACES.practices.S);};
PA.popen=(S,id)=>UI.go('practice',{id});PA.pall=()=>UI.go('practices',{});PA.pnew=()=>UI.go('plant',{});
DO.p_tend=id=>{const p=practiceById(id),now=toggleTend(p);repaint();if(now){UI.toast('Tended. Well done.');cheer(p);}};
DO.p_open=id=>UI.go('practice',{id});DO.p_all=()=>UI.go('practices',{});DO.p_new=()=>UI.go('plant',{});
SCREENS.practices={theme:'garden',view(a){const by=s=>DATA.practices.filter(p=>p.state===s),row=p=>`<button class="item" data-do="p_open" data-x="${p.id}">${sproutSvg(p)}<span class="grow"><b>${esc(p.name)}</b><small>${p.state==='part'?'Part of you now':`${p.how} · ${keptToday(p)?'tended today':daysWeek(p)}`}</small></span></button>`;
  return bar('Practices',B('p_new','Plant',{k:'gold',i:'plus'}))+`<div class="body stagger">${by('growing').length?`<span class="label">Growing · ${by('growing').length}</span>${by('growing').map(row).join('')}`:'<div class="center"><h2>Nothing planted yet</h2><p class="soft">A practice is something small you want to keep doing. It grows each day you tend it, and nothing withers when you miss one.</p></div>'}
    ${by('part').length?`<span class="label">Part of you now · ${by('part').length}</span>${by('part').map(row).join('')}`:''}
    ${by('letgo').length?`${B('p_showGone',`Let go · ${by('letgo').length} ${a.gone?'▴':'▾'}`,{k:'link'})}${a.gone?by('letgo').map(p=>`<div class="item"><span class="grow"><b>${esc(p.name)}</b><small>Resting</small></span>${B('p_again','Plant again',{x:p.id,k:'chip'})}</div>`).join(''):''}`:''}</div>`;}};
DO.p_showGone=()=>{J().gone=!J().gone;repaint();};DO.p_again=id=>{practiceById(id).state='growing';save();repaint();UI.toast('Planted again');};
SCREENS.practice={theme:'garden',view(a){const p=practiceById(a.id);if(!p)return bar('Practice');const chances=p.planted?sinceDays(p.planted)+1:null;
  return bar('Practice')+`<div class="body stagger"><div class="center">${sproutSvg(p,true)}<h2>${esc(p.name)}</h2><p class="soft">${p.how}${p.source?` · from “${esc(p.source)}”`:''}</p></div>${weekDots(p)}
    <p class="soft center">${daysWeek(p)} · kept ${p.kept.length} ${p.kept.length===1?'time':'times'}${chances?` over ${chances} days`:''}</p>
    ${p.state==='growing'?B('p_tend',keptToday(p)?'Tended today ✓':'I did it today',{x:p.id,k:'gold wide'}):B('p_again','Plant it again',{x:p.id,k:'gold wide'})}
    ${a.adjust?`<div class="card2"><span class="label" style="margin-top:0">How often</span>${chips('p_how',RHYTHMS,p.how)}<span class="label">Nudge me</span>${chips('p_nudge',['No reminder','Morning, 08:00','Evening, 17:30'],p.nudge||'No reminder')}</div>`:B('p_adjust','Adjust how often or the nudge',{k:'wide'})}
    ${p.state==='growing'?`<div style="height:8px"></div>${B('p_part','It’s part of me now',{k:'wide',x:p.id})}<div style="height:8px"></div>${B('p_letgo',a.sure?'Tap again to let it go':'Let it go',{k:'link wide',x:p.id})}`:''}</div>`;}};
DO.p_adjust=()=>{J().adjust=true;repaint();};
DO.p_how=x=>{practiceById(J().id).how=x;save();repaint();};DO.p_nudge=x=>{practiceById(J().id).nudge=x;save();repaint();};
DO.p_part=id=>{practiceById(id).state='part';save();UI.back();UI.toast('It’s part of you now');chime();};
DO.p_letgo=id=>{if(!J().sure){J().sure=true;return repaint();}const p=practiceById(id),i=bedOf(p);p.state='letgo';save();UI.closeAll(()=>{if(inPlace('practices')&&i>=0){const[x,z]=PLOTS[i];state().bed=null;wide();puff([x,.9,z],50,{spread:.9,up:1.7,g:.25,life:2.4,c:'#fff6cf',s:.14,k:2});}toast('Let go, gently');repaintWorld();});};
SCREENS.plant={theme:'garden',view(a){a.how||=RHYTHMS[1];a.nudge||='No reminder';a.check||='2 weeks';
  return bar('Plant it')+`<div class="body"><label class="label" style="margin-top:0" for="pn">What will you practise?</label><input type="text" id="pn" data-f="name" placeholder="Something small" value="${esc(a.name||'')}">
    <span class="label">How often</span>${chips('p_set',RHYTHMS.map(v=>['how:'+v,v]),'how:'+a.how)}<span class="label">Nudge me</span>${chips('p_set',['No reminder','Morning, 08:00','Evening, 17:30'].map(v=>['nudge:'+v,v]),'nudge:'+a.nudge)}
    <span class="label">Check in with me after</span>${chips('p_set',['1 week','2 weeks','No end'].map(v=>['check:'+v,v]),'check:'+a.check)}
    <p class="soft" style="margin-top:14px">Missed days rest the plant; nothing withers.</p>${B('p_plant','Plant it in my garden',{k:'gold wide'})}</div>`;}};
DO.p_set=x=>{const i=x.indexOf(':');J()[x.slice(0,i)]=x.slice(i+1);repaint();};
DO.p_plant=()=>{const a=J(),name=(a.name||'').trim();if(!name)return UI.toast('Name it first');
  const p={id:uid(),name,how:a.how,nudge:a.nudge,check:a.check,source:a.source||null,planted:TODAY,kept:[],state:'growing'};DATA.practices.push(p);
  if(a.packet){const[id,i]=a.packet.split(':'),k=DATA.packets.find(k=>k.id===id);k?.items.splice(+i,1);}save();
  UI.closeAll(()=>{const i=bedOf(p);if(inPlace('practices')&&i>=0){const S=state(),[x,z]=PLOTS[i];PLACES.practices.sync(S);S.g[i].x=0;S.g[i].v=1.5;S.g[i].t=.4;S.bed=i;closer(x*.5,z*.6+.3,9.8);burst([x,1.6,z]);}else burst(zTop());zuri.mood='up';toast('Planted: '+name);repaintWorld();});};

/* ==================================================================== SEEDS */
const KINDS=['An idea','Something to try','A dream','A habit to grow'],TAGSET=['work','family','food','travel','home','learning'];
const seedById=id=>DATA.seeds.find(s=>s.id===id);
const newestSeeds=()=>[...DATA.seeds].sort((a,b)=>a.planted<b.planted?1:-1);
const watered=()=>DATA.seeds.filter(s=>s.notes.some(n=>n.d>ago(7))).length;
const JAR=[-1.55,.42,2.3];
{const P=PLACES.seeds,draw0=P.draw,build0=P.build;
P.build=()=>{build0();D(CYL,M(null,JAR[0],0,JAR[2],0,0,0,.52,.36,.52),'#8b6a4e');D(DISC,M(null,JAR[0],.37,JAR[2],0,0,0,.47),'#d9b88a');};
P.sync=S=>{const l=newestSeeds().slice(0,4);S.four=l;S.names=[0,1,2,3].map(i=>l[i]?twoLines(l[i].title):['ROOM FOR','ONE MORE']);for(let i=0;i<4;i++)S.g[i].t=l[i]?Math.min(1.5,.45+l[i].notes.length*.35):0;};
P.draw=S=>{draw0(S);const m=M(null,JAR[0],JAR[1],JAR[2]),n=Math.min(36,DATA.seeds.length);
  for(let i=0;i<n;i++){const a=i*2.4,r=.27*Math.sqrt((i%9+.5)/9),y=.06+Math.floor(i/9)*.095;BALL(m,cos(a)*r,y,sin(a)*r,.062,.085,.062,'#f2c14a',{gloss:1,em:.35+.15*sin(T*2+i)});}
  if(S.drop!=null){const k=(T-S.drop)/.9;if(k<1)BALL(m,0,2*(1-k*k)+.25,0,.08,.11,.08,'#ffd76a',{em:.9});else{S.drop=null;beep(880,.2);puff([JAR[0],1,JAR[2]],14,{spread:.7,up:1.2,g:-2,life:.7,c:'#ffe29a',s:.12,k:2});}}
  D(CYL,M(m,0,0,0,0,0,0,.4,.72,.4),'#dff4ff',{alpha:.2,noRecv:true,rim:1});D(RING,M(m,0,.72,0,PI/2,0,0,.31,.31,.5),'#cfe8f5',{gloss:1});D(CYL,M(m,0,.74,0,0,0,0,.27,.13,.27),'#c9863f',{gloss:.3});
  board(null,JAR[0],.2,JAR[2]+.55,.62,.22,[['IDEAS',110]],{rx:-.1});};
P.panel=S=>{const s=S.plot!=null?S.four[S.plot]:null;
  if(s)return`<div class="jhead"><span class="grow"><h2>${esc(s.title)}</h2><small>planted ${fmt(s.planted,{day:'numeric',month:'short'})} · watered ${s.notes.length} ${s.notes.length===1?'time':'times'}</small></span><button class="arrow" data-a="plot" data-x="-1" aria-label="All seeds">${icon('close')}</button></div><p>${esc(excerpt(s.notes.at(-1)?.t||s.details||'Add a thought and it grows.',90))}</p><div class="row">${btn('sopen','Open',1,s.id)}${btn('swater','Water it',0,s.id,'drop')}</div>`;
  const n=DATA.seeds.length,sort=DATA.sort.length;return card('Your seed field',`${n} ${n===1?'idea':'ideas'} growing · ${watered()} watered this week${sort?` · ${sort} to sort`:''}`,btn('jar','Open the jar',1,'','seeds')+btn('snew','Drop in a seed',0,'','plant'));};
}
PA.jar=S=>UI.go('jar',{},{from:project([JAR[0],.8,JAR[2]])});
PA.snew=()=>UI.go('seedNew',{});PA.sopen=(S,id)=>UI.go('seed',{id});PA.swater=(S,id)=>UI.go('seed',{id,water:true});
PA.newseed=PA.snew;
DO.s_new=()=>UI.go('seedNew',{});DO.s_open=id=>UI.go('seed',{id});
SCREENS.jar={theme:'seed',view(a){const l=newestSeeds(),lift=a.lift&&seedById(a.lift),n=Math.min(25,l.length);
  return bar('Seed jar')+`<div class="body"><p class="soft center">${l.length} ${l.length===1?'idea':'ideas'} growing · ${watered()} watered this week</p>
    <div class="jar"><i class="lid"></i><span class="tagname">ideas</span>${l.slice(0,n).map((s,i)=>`<button class="pip ${a.lift===s.id?'up':''}" data-do="s_lift" data-x="${s.id}" aria-label="${esc(s.title)}" style="left:${8+(i%5)*17+(Math.floor(i/5)%2)*6}%;bottom:${4+Math.floor(i/5)*17}%"></button>`).join('')}</div>
    ${lift?`<div class="card2 lifted"><small class="soft">DROPPED IN ${fmt(lift.planted,{day:'numeric',month:'short'}).toUpperCase()}</small><h3>${esc(lift.title)}</h3><div class="row2">${B('s_open','Open',{x:lift.id,k:'gold'})}${B('s_lift','Put it back',{x:lift.id,k:'link'})}</div></div>`:'<p class="soft center">Tap a seed to lift it out</p>'}
    <div class="row2 nowrap">${B('s_new','Drop in a seed',{k:'gold wide',i:'plus'})}${B('s_say','',{k:'ib',i:'mic',a:'Say a new idea'})}</div>
    <div class="seg" style="margin-top:14px">${B('s_tab',`Ideas · ${l.length}`,{x:'ideas',p:!a.sort})}${B('s_tab',`To sort · ${DATA.sort.length}`,{x:'sort',p:!!a.sort})}</div>
    ${a.sort?`<p class="soft">Quick recordings that didn’t say what they were. Nothing moves until you choose.</p>${DATA.sort.map(s=>`<div class="card2"><small class="soft">${esc(s.from)}</small><h3>${esc(s.title)}</h3><div class="row2 wrap">${B('s_move','Move to '+s.to,{x:s.id+':'+s.to,k:'gold chip'})}${['Work','Tasks','Learning'].filter(t=>t!==s.to).map(t=>B('s_move',t,{x:s.id+':'+t,k:'chip'})).join('')}${B('s_move','Keep here',{x:s.id+':here',k:'chip'})}</div></div>`).join('')||'<p class="soft center">All sorted.</p>'}`
    :l.map(s=>`<button class="item" data-do="s_open" data-x="${s.id}"><i class="dot" style="background:#f2c14a"></i><span class="grow"><b>${esc(s.title)}</b><small>${fmt(s.planted,{day:'numeric',month:'short'})}${s.tags.length?' · '+s.tags.join(' · '):''}</small></span></button>`).join('')}</div>`;}};
DO.s_lift=id=>{J().lift=J().lift===id?null:id;beep(600,.1);repaint();};
DO.s_tab=x=>{J().sort=x==='sort';repaint();};
DO.s_say=()=>{if(!MIC.start(()=>UI.toast('The microphone isn’t available'))){noMic();return UI.go('seedNew',{});}UI.go('seedNew',{saying:true});};
DO.s_move=x=>{const[id,to]=x.split(':'),s=DATA.sort.find(s=>s.id===id);if(!s)return;DATA.sort=DATA.sort.filter(v=>v!==s);
  if(to==='here')DATA.seeds.push({id:uid(),title:s.title,details:'',kind:'An idea',tags:[],planted:TODAY,notes:[],link:'',voice:null});else if(to==='Tasks')addTask(s.title);save();repaint();UI.toast(to==='here'?'Kept in the jar':to==='Tasks'?'Added to your tasks':'Moved to '+to);};
const stopSaying=a=>{if(!a.saying)return Promise.resolve();a.saying=false;const secs=MIC.secs();return MIC.stop().then(w=>{a.voice={secs,text:w};});};
SCREENS.seedNew={theme:'paper',view(a){a.kind||=KINDS[0];a.tags||=[];
  return bar('Plant a seed')+`<div class="body"><p class="hand">An idea, a dream, something to try. Give it room.</p><div class="card2"><span class="label" style="margin-top:0">Name it</span><input type="text" data-f="title" aria-label="Name it" placeholder="Learn to make flatbread" value="${esc(a.title||'')}">
    <span class="label">The details</span><textarea data-f="details" rows="4" aria-label="The details" placeholder="What, why, who to ask, what you’ll need…">${esc(a.details||'')}</textarea>
    ${a.photo?`<div class="pols"><figure class="pol"><img src="${a.photo}" alt="Seed photo"><figcaption></figcaption></figure></div>`:''}
    ${a.linking?`<input type="text" data-f="link" aria-label="Link" placeholder="https://…" value="${esc(a.link||'')}" style="margin-top:8px">`:''}
    <div class="row2" style="margin-top:10px">${B('s_photo','Photo',{k:'chip',i:'image'})}${B('s_link','Link',{k:'chip',i:'pin'})}${B('s_voice',a.saying?'Stop':'Say it',{k:a.saying?'gold chip':'chip',i:'mic',p:!!a.saying})}</div>
    ${a.saying?`<p class="soft" id="saylive" style="margin-top:8px">Listening…</p>`:a.voice?`<div class="slip">${icon('mic')}<span class="grow"><small>VOICE NOTE, ${clock(a.voice.secs)}</small><br>${esc(a.voice.text||'Nothing was heard')}</span>${B('s_noVoice','',{k:'ib',i:'close',a:'Remove voice note'})}</div>`:''}</div>
    <span class="label">What kind of seed</span>${chips('s_kind',KINDS,a.kind)}<span class="label">Tags</span>${chips('s_tag',TAGSET.map(t=>[t,'#'+t]),a.tags)}<div style="height:14px"></div>${B('s_plant','Plant it',{k:'gold wide',i:'plus'})}</div>`;},
  bind(n,a,s){if(a.saying){const i=setInterval(()=>{const e=n.querySelector('#saylive');if(e)e.textContent=MIC.words()||'Listening…';if(!MIC.on&&a.saying){a.saying=false;a.voice={secs:MIC.secs(),text:MIC.words()};UI.paint(s);}},250);s.off.push(()=>clearInterval(i));}},
  back(s){if(s.args.saying)MIC.stop();return false;}};
DO.s_photo=()=>pickFile('image/*',f=>shrink(f).then(src=>{J().photo=src;repaint();}).catch(()=>UI.toast('That picture could not be read')));
DO.s_link=()=>{J().linking=!J().linking;repaint();};
DO.s_voice=()=>{const a=J();if(a.saying)return stopSaying(a).then(repaint);if(!MIC.start(()=>UI.toast('The microphone isn’t available')))return noMic();a.saying=true;repaint();};
DO.s_noVoice=()=>{J().voice=null;repaint();};
DO.s_kind=x=>{J().kind=x;repaint();};DO.s_tag=x=>{const t=J().tags,i=t.indexOf(x);i<0?t.push(x):t.splice(i,1);repaint();};
DO.s_plant=()=>{const a=J();stopSaying(a).then(()=>{const title=(a.title||'').trim()||(a.voice?.text?titleFrom(a.voice.text):'');if(!title)return UI.toast('Name it first');
  DATA.seeds.push({id:uid(),title,details:(a.details||'').trim(),kind:a.kind,tags:a.tags,planted:TODAY,notes:[],link:a.link||'',photo:a.photo||null,voice:a.voice||null});if(!save())UI.toast('This preview is out of storage');
  UI.closeAll(()=>{if(inPlace('seeds')){const S=state();PLACES.seeds.sync(S);S.drop=T;S.g[0].x=0;S.g[0].v=1.5;}else chime();zuri.mood='up';toast('Planted in the jar');repaintWorld();});});};
SCREENS.seed={theme:'paper',view(a){const s=seedById(a.id);if(!s)return bar('Seed')+'<div class="body"><p class="soft">This seed was let go.</p></div>';
  return bar('Seed jar')+`<div class="body stagger"><div class="card2 seedpacket"><small>${s.kind.toUpperCase()}</small><h2>${esc(s.title)}</h2><p class="soft">planted ${fmt(s.planted,{day:'numeric',month:'short'})}${s.tags.length?' · '+s.tags.join(' · '):''}</p>${sproutSvg({kept:Array(Math.min(10,s.notes.length*3+1)).fill('x')})}</div>
    ${s.details?`<div class="serif text">${paras(s.details)}</div>`:''}${s.photo?`<div class="pols"><figure class="pol"><img src="${s.photo}" alt="Seed photo"><figcaption></figcaption></figure></div>`:''}${s.link?`<div class="slip">${icon('pin')}<span>${esc(s.link)}</span></div>`:''}
    ${s.voice?`<div class="slip">${icon('mic')}<span class="grow"><small>VOICE NOTE, ${clock(s.voice.secs)}</small><br>${esc(s.voice.text)}</span></div>`:''}
    <span class="label">Watered ${s.notes.length} ${s.notes.length===1?'time':'times'} · each note helps it grow</span><ol class="timeline">${[...s.notes].reverse().map(n=>`<li><small>${fmt(n.d,{weekday:'short',day:'numeric',month:'short'})}</small>${esc(n.t)}</li>`).join('')}<li><small>${fmt(s.planted,{weekday:'short',day:'numeric',month:'short'})}</small>Planted.</li></ol>
    <div class="card2"><textarea id="wn" data-f="note" rows="2" aria-label="A new note" placeholder="What’s new with it?">${esc(a.note||'')}</textarea><div style="margin-top:8px">${B('s_water','Water it',{k:'gold wide',i:'drop'})}</div></div>
    <div class="row2 wrap">${B('s_task',DATA.tasks.includes(s.title)?'In your tasks ✓':'Make it a task',{k:'chip'})}${B('s_practise','Make it a practice',{k:'chip'})}${B('s_gone',a.sure?'Tap again to let it go':'Let it go',{k:'chip'})}</div></div>`;},
  bind(n,a){if(a.water){a.water=false;n.querySelector('#wn')?.focus();}}};
DO.s_water=()=>{const a=J(),s=seedById(a.id),t=(a.note||'').trim();if(!t)return UI.toast('Write a line first');s.notes.push({d:TODAY,t});a.note='';save();repaint();UI.toast('It grew');chime();if(inPlace('seeds')){const S=state();PLACES.seeds.sync(S);const i=S.four.indexOf(s);if(i>=0){S.g[i].v+=4;burst([PLOTS[i][0],1.2,PLOTS[i][1]],'#8fd3ff');}}};
DO.s_task=()=>{addTask(seedById(J().id).title);repaint();UI.toast('Added to your tasks');};
DO.s_practise=()=>{const s=seedById(J().id);UI.go('plant',{name:s.title,source:'your seed jar'});};
DO.s_gone=()=>{const a=J();if(!a.sure){a.sure=true;return repaint();}DATA.seeds=DATA.seeds.filter(s=>s.id!==a.id);save();UI.back();UI.toast('Let go, gently');if(inPlace('seeds')){state().plot=null;wide();}repaintWorld();};
