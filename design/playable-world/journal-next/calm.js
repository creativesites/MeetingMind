/* Rituals by the lake and Journeys on the river. */
const SOUNDS=[['NONE','Quiet'],['RAIN','Soft Rain'],['FIREPLACE','Warm Ember'],['FOREST','Morning Woods'],['DAWN','Golden Hum']];
const soundName=k=>SOUNDS.find(s=>s[0]===k)?.[1]||'Quiet';
/* soundscapes made on the spot: shaped noise and a few soft tones */
const AMB={ctx:null,nodes:[],timer:0,kind:'NONE',
  stop(){clearInterval(this.timer);this.nodes.splice(0).forEach(n=>{try{n.stop?.();n.disconnect();}catch(e){}});this.kind='NONE';},
  start(kind){this.stop();if(kind==='NONE')return;try{const C=this.ctx||=new(window.AudioContext||window.webkitAudioContext)();C.resume?.();this.kind=kind;
    const out=C.createGain();out.gain.value=.09;out.connect(C.destination);this.nodes.push(out);
    const noise=(type,f,g,brown)=>{const b=C.createBuffer(1,C.sampleRate*3,C.sampleRate),d=b.getChannelData(0);let v=0;for(let i=0;i<d.length;i++){const w=Math.random()*2-1;v=brown?(v+.02*w)/1.02:w;d[i]=brown?v*3.5:v;}
      const s=C.createBufferSource(),fl=C.createBiquadFilter(),gn=C.createGain();s.buffer=b;s.loop=true;fl.type=type;fl.frequency.value=f;gn.gain.value=g;s.connect(fl);fl.connect(gn);gn.connect(out);s.start();this.nodes.push(s,fl,gn);};
    const blip=(f,len,g,to)=>{const o=C.createOscillator(),gn=C.createGain(),t=C.currentTime;o.frequency.setValueAtTime(f,t);if(to)o.frequency.exponentialRampToValueAtTime(to,t+len);gn.gain.setValueAtTime(g,t);gn.gain.exponentialRampToValueAtTime(.001,t+len);o.connect(gn);gn.connect(out);o.start(t);o.stop(t+len);};
    if(kind==='RAIN'){noise('lowpass',1800,.8);noise('highpass',4000,.12);}
    else if(kind==='FIREPLACE'){noise('lowpass',320,1,true);this.timer=setInterval(()=>{if(Math.random()<.5)blip(900+Math.random()*2200,.025,.35);},140);}
    else if(kind==='FOREST'){noise('bandpass',500,.35,true);this.timer=setInterval(()=>{if(Math.random()<.4)blip(2400+Math.random()*900,.14,.25,3600);},700);}
    else for(const f of[174,261.6,348]){const o=C.createOscillator(),gn=C.createGain();o.frequency.value=f;gn.gain.value=.22*174/f;o.connect(gn);gn.connect(out);o.start();this.nodes.push(o,gn);}
  }catch(e){}}};

/* =================================================================== RITUALS */
const WRITES=/name|write|sentence|line|intention|honest|gift|thank|good/i;
const RTEMPLATES=[
  ['Morning Reset','Arrive gently before the noise begins','Morning',['Three slow breaths','Drink something','Today’s intention']],
  ['Daily Reflection','Five quiet minutes to hear yourself think','Anytime',['Sit still','Write one honest sentence','Close gently']],
  ['Gratitude Practice','Train your attention toward what is good','Evening',['Name one gift from this week','Say why it mattered']],
  ['Reading Time','Unhurried pages that feed your mind','Anytime',['Settle in','Read a few pages','Keep one line']],
  ['Deep Focus Session','Clear the desk and enter flow','Morning',['Choose one target','Focus block','Note where you stopped']],
  ['Exercise & Movement','Move your body to clear your mind','Anytime',['Stretch','Move','Cool down']],
  ['Quiet Time & Stillness','Unhurried space for contemplation or grounding','Anytime',['Arrive','Stay quiet','One slow breath out']],
  ['Weekly Planning','Design your week on purpose','Evening',['Look back','Write the three that matter','Clear one thing']],
  ['Sunday Reset','Clear the slate and step into Monday calm','Evening',['Tidy one corner','Lay out tomorrow','Rest']],
  ['Creative Time','Make something before you consume','Morning',['Warm up','Make something small','Keep it']]];
const routineSecs=(r,g)=>r.steps.reduce((n,s)=>n+Math.max(15,Math.round(s[2]*(g?.35:1))),0);
const routineMins=(r,g)=>Math.max(1,Math.ceil(routineSecs(r,g)/60));
const routineById=id=>DATA.routines.find(r=>r.id===id);
DATA.routines.forEach(r=>{r.cue||='';r.sound||=r.id==='r1'?'RAIN':'NONE';r.days??=127;r.remind||=false;});
const stepSecs=run=>Math.max(15,Math.round(routineById(run.id).steps[run.i][2]*(run.gentle?.35:1)));
if(PLACES.rituals){const R=PLACES.rituals,draw0=R.draw;
R.sync=S=>{S.on=!!S.run;S.step=S.run?(/breath/i.test(routineById(S.run.id).steps[S.run.i]?.[0])?1:0):0;S.kept??=0;};
R.draw=S=>{draw0(S);for(let i=0;i<S.kept;i++){const x=-2.2+(i%5)*1.1+sin(T*.2+i)*.3,z=-5.2-Math.floor(i/5)*1.3-(i%2)*.5,y=-.06+sin(T*1.3+i*2)*.03;D(CYL,M(null,x,y,z,0,0,0,.2,.04,.2),'#8a5a36');D(CYL,M(null,x,y+.04,z,0,0,0,.13,.2,.13),'#ffe29a',{em:1,noCast:true});if(rnd()<.015)ripple(x,z);}};
R.panel=S=>{const run=S.run;
  if(run?.done){const r=routineById(run.id);return`<div class="center"><h2>Well kept.</h2><p>You finished ${esc(r.title||r.name)} (${run.kept} of ${r.steps.length} steps)${run.gentle?' using the gentle version. Showing up on low-energy days matters most.':'.'}</p></div><div class="row">${run.page?btn('rpage','Open today’s page',1,run.page,'journal'):''}${btn('rend','Back to the lake',run.page?0:1)}</div>`;}
  if(run){const r=routineById(run.id),[title,prompt]=r.steps[run.i],left=Math.max(0,stepSecs(run)-run.t),writes=WRITES.test(title);
    return`<div class="jhead"><span class="grow"><h2>${esc(title)}</h2><small>${esc(r.name)} · step ${run.i+1} of ${r.steps.length}${run.gentle?' · gentle':''}</small></span><button class="arrow" data-a="rend" data-x="" aria-label="Close ritual">${icon('close')}</button></div>
      <p>${esc(prompt)}</p><div class="rtime"><b id="rtime">${clock(Math.ceil(left))}</b><div class="meter"><i id="rbar" style="width:${100-left/stepSecs(run)*100}%"></i></div></div>
      ${writes?`<textarea id="rtext" rows="2" aria-label="Your words" placeholder="A few honest words, saved to today’s page">${esc(run.words[run.i]||'')}</textarea>`:''}
      <div class="row">${btn('rprev','Back')}${btn('rpause',run.paused?'Resume':'Pause',0)}${btn('rnext',run.i<r.steps.length-1?'Done · Next':'Finish',1)}</div>
      <div class="jtools"><button data-a="rgentle" data-x="">${run.gentle?'Full version':'Gentle version'}</button><button data-a="rsound" data-x="">Sound: ${soundName(run.sound)}</button><button data-a="rskip" data-x="">Skip step</button></div>`;}
  const hr=new Date().getHours(),want=hr>=17||hr<4?'Evening':'Anytime',r=DATA.routines.find(r=>r.when===want)||DATA.routines[0];
  if(!r)return card('Sit by the lake','No rituals yet. Start from a template.',btn('rall','See rituals',1,'','rituals'));
  return card(esc(r.name),`${r.steps.length} steps · about ${routineMins(r)} min${r.sound!=='NONE'?' · '+soundName(r.sound):''}`,btn('rstart','Start by the fire',1,r.id,'rituals')+btn('rall','All rituals')+btn('drumBtn','Drum'));};
R.bind=(p,S)=>{const t=p.querySelector('#rtext');if(t)t.oninput=()=>{S.run.words[S.run.i]=t.value;};};
R.tick=(S,dt)=>{const run=S.run;if(!run||run.done||run.paused)return;const total=stepSecs(run),before=run.t;run.t+=dt;const e=$('rtime');if(e){e.textContent=run.t>=total?'Take your time':clock(Math.ceil(total-run.t));$('rbar').style.width=Math.min(100,run.t/total*100)+'%';}if(before<total&&run.t>=total){beep(520,.5,.05);beep(780,.6,.04,.2);}};
}
const startRitual=(S,id,gentle)=>{const r=routineById(id);if(!r||!r.steps.length)return toast('Add a step first');S.run={id,i:0,t:0,paused:false,gentle:!!gentle,sound:r.sound,words:{},kept:0};S.kept=0;timeName='night';zuri.mood='happy';closer(0,.3,11.5);hopTo(-.9,1.2);AMB.start(r.sound);chime();};
const stepOn=(S,counted)=>{const run=S.run,r=routineById(run.id);if(counted){run.kept++;S.kept++;burst([0,.7,.3],'#ffb45e');}
  if(run.i<r.steps.length-1){run.i++;run.t=0;return;}
  const words=Object.entries(run.words).filter(([,v])=>v.trim()).map(([,v])=>v.trim()).join('\n\n');if(words)run.page=keepNote(null,words,r.name).id;
  run.done=true;AMB.stop();DATA.ritualLog=[...(DATA.ritualLog||[]),{d:TODAY,id:r.id,gentle:run.gentle}];save();burst([0,2,.3]);};
PA.rstart=(S,id)=>startRitual(S,id,false);
PA.rnext=S=>stepOn(S,true);PA.rskip=S=>stepOn(S,false);PA.rprev=S=>{if(S.run.i){S.run.i--;S.run.t=0;S.run.kept=Math.max(0,S.run.kept-1);}};
PA.rpause=S=>{S.run.paused=!S.run.paused;S.run.paused?AMB.stop():AMB.start(S.run.sound);};
PA.rgentle=S=>{S.run.gentle=!S.run.gentle;S.run.t=0;};
PA.rsound=S=>{const i=SOUNDS.findIndex(s=>s[0]===S.run.sound);S.run.sound=SOUNDS[(i+1)%SOUNDS.length][0];AMB.start(S.run.sound);toast(soundName(S.run.sound));};
PA.rend=S=>{S.run=null;AMB.stop();timeName='dusk';wide();};
PA.rpage=(S,id)=>UI.go('page',{id});PA.rall=()=>UI.go('rituals',{});
const DAYS=['M','T','W','T','F','S','S'];
SCREENS.rituals={theme:'lamp',view(){return bar('Rituals',B('r_new','New',{k:'gold',i:'plus'}))+`<div class="body stagger">${DATA.routines.map(r=>`<div class="card2"><div class="row2 between nowrap"><button class="grow plain" data-do="r_edit" data-x="${r.id}"><h3>${esc(r.name)}</h3><small class="soft">${r.when} · ${r.steps.length} steps · ${routineMins(r)} min</small></button>${B('r_start','Start',{x:r.id,k:'gold chip'})}</div><button class="b link" data-do="r_gentle" data-x="${r.id}">Gentle version, ${routineMins(r,true)} min</button></div>`).join('')}
  <span class="label">Start from a template</span>${RTEMPLATES.filter(t=>!DATA.routines.some(r=>r.name===t[0])).map(t=>`<button class="item" data-do="r_add" data-x="${esc(t[0])}"><span class="grow"><b>${t[0]}</b><small>${t[1]}</small></span><span class="soft">Add</span></button>`).join('')}</div>`;}};
const goRitual=(id,g)=>UI.closeAll(()=>{const go=()=>{startRitual(state(),id,g);paint();};if(inPlace('rituals'))go();});
DO.r_start=id=>goRitual(id,false);DO.r_gentle=id=>goRitual(id,true);
DO.r_add=name=>{const t=RTEMPLATES.find(t=>t[0]===name);DATA.routines.push({id:uid(),name:t[0],when:t[2],cue:'',sound:'NONE',days:127,remind:false,steps:t[3].map(s=>[s,s+'.',/breath|stretch|warm|close|settle/i.test(s)?45:90])});save();repaint();UI.toast('Added');};
DO.r_new=()=>UI.go('routine',{});DO.r_edit=id=>UI.go('routine',{id});
SCREENS.routine={theme:'lamp',view(a){const r=a.id&&routineById(a.id);a.draft||=r?JSON.parse(JSON.stringify(r)):{name:'',cue:'',when:'Evening',sound:'NONE',days:127,remind:false,steps:[['Take 3 slow arrival breaths','Arrive before you do anything.',45],['Write or speak one honest sentence','What feels most important right now?',90]]};const d=a.draft;
  return bar(r?'Edit ritual':'Create a ritual')+`<div class="body"><input type="text" id="rn" aria-label="Name" placeholder="Name (e.g. Afternoon reset)" value="${esc(d.name)}"><input type="text" id="rc" aria-label="Anchor cue" placeholder="Anchor cue (e.g. after a lunch walk)" value="${esc(d.cue)}" style="margin-top:8px">
    <span class="label">Time window</span>${chips('r_set',['Morning','Afternoon','Evening','Anytime'].map(v=>['when:'+v,v]),'when:'+d.when)}
    <span class="label">Days</span><div class="row2 nowrap">${DAYS.map((l,i)=>`<button class="day" data-do="r_day" data-x="${i}" aria-pressed="${!!(d.days&1<<i)}" aria-label="${['Monday','Tuesday','Wednesday','Thursday','Friday','Saturday','Sunday'][i]}">${l}</button>`).join('')}</div>
    <span class="label">Ambient soundscape</span>${chips('r_set',SOUNDS.map(([k,l])=>['sound:'+k,l]),'sound:'+d.sound)}
    <div class="card2" style="margin-top:14px">${toggle('r_remind','x',d.remind,'Gentle daily reminder','One quiet nudge, never a second one.')}</div>
    <span class="label">Steps</span>${d.steps.map((s,i)=>`<div class="item"><span class="grow"><b>${esc(s[0])}</b><small>${clock(s[2])}</small></span>${B('r_drop','',{x:i,k:'ib',i:'close',a:'Remove step'})}</div>`).join('')}
    <div class="row2 nowrap"><input type="text" id="rs" class="grow" aria-label="New step" placeholder="Step description…">${B('r_step','Add',{k:'chip'})}</div><div style="height:14px"></div>${B('r_save','Keep this ritual',{k:'gold wide'})}${r?`<div style="height:8px"></div>${B('r_arch',a.sure?'Tap again to archive':'Archive this ritual',{k:'link wide'})}`:''}</div>`;},
  bind(n,a){const d=a.draft;n.querySelector('#rn').oninput=e=>d.name=e.target.value;n.querySelector('#rc').oninput=e=>d.cue=e.target.value;}};
DO.r_set=x=>{const[k,v]=x.split(':');J().draft[k]=v;if(k==='sound'){AMB.start(v);setTimeout(()=>AMB.stop(),2600);}repaint();};
DO.r_day=i=>{J().draft.days^=1<<+i;repaint();};DO.r_remind=()=>{J().draft.remind=!J().draft.remind;repaint();};
DO.r_drop=i=>{J().draft.steps.splice(+i,1);repaint();};
DO.r_step=()=>{const v=UI.top.node.querySelector('#rs').value.trim();if(!v)return UI.toast('Describe the step');J().draft.steps.push([v,v,60]);repaint();};
DO.r_save=()=>{const a=J(),d=a.draft;d.name=d.name.trim();if(!d.name)return UI.toast('Name it first');if(!d.steps.length)return UI.toast('Add a step first');if(a.id)Object.assign(routineById(a.id),d);else DATA.routines.push({...d,id:uid()});save();UI.back();UI.toast('Ritual kept');repaintWorld();};
DO.r_arch=()=>{const a=J();if(!a.sure){a.sure=true;return repaint();}DATA.routines=DATA.routines.filter(r=>r.id!==a.id);save();UI.back();UI.toast('Archived');repaintWorld();};

/* ================================================================= JOURNEYS */
const J_STEPS={
  journaling:['Finding your voice','The low-energy rule: thirty seconds counts','One honest sentence','Write about an ordinary moment','Going deeper','A letter to next month','Design your weekly rhythm'],
  morning:['Wake gently','Drink something before you read anything','Step outside for two minutes','The hard-morning rescue','Choose one anchor','Leave the phone in another room','Keep what worked'],
  discipline:['Pick one small promise','Lay out the cue the night before','Do the two-minute version','Notice the resistance','Keep it on a busy day','Be kind after a miss','Name what changed'],
  focus:['Silence one notification','One 25-minute block','Clear the desk first','Single tab for one task','Write down the pull to switch','Finish one small thing','Choose your focus ritual'],
  gratitude:['Name one specific good thing','Thank someone by name','Notice something you’d miss','A small comfort','Someone who helped','A thing your body did','Read the week back'],
  generic:['Choose why this matters','Try the smallest version','Notice how it felt','Do it on a tired day','Tell someone','Make it easier','Keep what worked']};
const JOURNEYS=[['Build a Consistent Journaling Habit','Small daily reflections into lasting clarity.',14,'journaling'],['Create a Better Morning','Reclaim your first 15 minutes with breath and a calm intention.',21,'morning'],['Develop Self-Discipline','Quiet self-trust by keeping small promises.',21,'discipline'],['Rebuild Your Focus','Trade scattered multitasking for calm attention.',14,'focus'],['Become More Intentional','Align your days with what you actually care about.',21],['Improve Your Work-Life Balance','A clean shutdown ritual so rest feels like rest.',14],['Develop a Gratitude Practice','Notice the quiet abundance in ordinary days.',14,'gratitude'],['Become a More Confident Communicator','Think out loud, speak with warmth, listen.',21],['Turn Ideas into Action','Move your best sparks into small experiments.',14],['Build a Reading Habit','Five unhurried pages a day.',21],['Establish a Consistent Evening Routine','Unwind and wake restored.',14],['Become More Creative','Notice more and play.',14],['Develop a Personal Learning Habit','Turn talks and books into real skills.',14],['Create a Healthier Digital Life','Your phone as a tool, not endless scrolling.',14]];
const CHALLENGES=[['7 Days of Gratitude','One concrete good thing every day.',7,'gratitude'],['7 Days of Morning Reflection','A calm spoken intention to start each day.',7,'morning'],['14 Days of Better Focus','One distraction-free block each day.',14,'focus'],['21 Days of Consistent Journaling','Your story in your own words.',21,'journaling'],['30 Days of Reading','A few pages and one favourite line.',30],['7 Days Without Unnecessary Scrolling','Trade late scrolling for real rest.',7]];
DATA.journeys.forEach(j=>{j.status||=j.id==='j1'?'active':'new';j.kind||='Journey';j.why||=j.id==='j1'?'I want mornings that feel like mine.':'';j.log||=Array.from({length:j.done},(_,i)=>({d:ago(j.done-i),text:'',gentle:false}));});
DATA.journeys=DATA.journeys.filter(j=>j.status!=='new');
DATA.chapter.id||='ch';DATA.chapter.pages||=pagesNewest().filter(p=>!p.sealed).slice(0,DATA.chapter.notes||0).map(p=>p.id);
const journeyById=id=>DATA.journeys.find(j=>j.id===id);
const activeJourney=()=>DATA.journeys.find(j=>j.status==='active');
const loggedToday=j=>j.log.some(l=>l.d===TODAY);
const litPosts=j=>!j?0:j.steps.length<=7?j.done:Math.floor(j.done*7/j.steps.length+1e-6);
const moveBoat=(S,n)=>{if(!n){S.bx.t=0;S.bz.t=3.2;S.ry=1.57;return;}const[x,z]=POSTS[n-1],nx=x*.45,nz=z+.55;if(Math.hypot(nx-S.bx.t,nz-S.bz.t)>.05)S.ry=Math.atan2(-(nz-S.bz.x),nx-S.bx.x);S.bx.t=nx;S.bz.t=nz;};
if(PLACES.journeys){const P=PLACES.journeys;
P.sync=S=>{const j=activeJourney();S.day=Math.min(7,litPosts(j));S.total=j?j.steps.length:7;S.posts=Array.from({length:7},(_,i)=>j?Math.max(1,Math.round((i+1)*j.steps.length/7)):i+1);moveBoat(S,S.day);};
P.panel=S=>{const j=activeJourney();
  if(!j)return card('The river is waiting','Choose a journey or a challenge. One small step a day, and no dates slip.',btn('jlist','Choose one',1,'','journeys')+btn('jchapter','Life chapter'));
  const done=j.done>=j.steps.length,today=loggedToday(j);
  return card(esc(j.name),done?'You reached the far bank.':today?`Day ${j.done} of ${j.steps.length} is kept. Tomorrow can wait.`:`Day ${j.done+1} of ${j.steps.length} is next. No dates slip.`,(done?btn('jlist','Choose the next one',1):today?btn('jopen','See your steps',1,j.id,'journeys'):btn('jlog','I did today’s step',1,j.id,'journeys'))+btn('jlist','All journeys')+btn('jchapter','Chapter'),done||today?'':esc(j.steps[j.done]));};
}
const logStep=(j,text='',gentle=false)=>{j.log.push({d:TODAY,text,gentle});j.done++;if(j.done>=j.steps.length)j.status='done';if(text)j.log.at(-1).page=keepNote(`${j.name} · day ${j.done}`,text,j.steps[j.done-1]).id;save();};
const rowTheBoat=()=>{if(!inPlace('journeys'))return chime();const S=state(),j=activeJourney()||DATA.journeys.find(j=>j.status==='done'),n=Math.min(7,litPosts(j));S.day=n;moveBoat(S,n);if(n){const[x,z]=POSTS[n-1];closer(x*.3,z+1,13.5);S.arrive=T+1.5;}zuri.mood='happy';beep(180,.3,.08);};
PA.jlog=(S,id)=>{const j=journeyById(id);logStep(j);rowTheBoat();toast(j.status==='done'?'You finished '+j.name:'Day '+j.done+' kept');};
PA.jlist=()=>UI.go('journeys',{});PA.jopen=(S,id)=>UI.go('journey',{id});PA.jchapter=()=>UI.go('chapter',{});
const jRow=j=>`<button class="item" data-do="j_open" data-x="${j.id}"><span class="grow"><b>${esc(j.name)}</b><small>${j.kind} · ${j.done} of ${j.steps.length}${j.status==='paused'?' · paused':j.status==='done'?' · finished':''}</small><div class="track"><i style="width:${j.done/j.steps.length*100}%"></i></div></span></button>`;
SCREENS.journeys={theme:'paper',view(a){const cat=(l,kind)=>l.filter(c=>!DATA.journeys.some(j=>j.name===c[0]&&j.status!=='done'&&j.status!=='left')).map(c=>`<button class="item" data-do="j_begin" data-x="${kind}:${esc(c[0])}"><span class="grow"><b>${c[0]}</b><small>${c[1]}</small></span><small class="soft">${c[2]} days</small></button>`).join('');
  const mine=DATA.journeys.filter(j=>j.status!=='left');
  return bar('Journeys')+`<div class="body stagger">${mine.map(jRow).join('')}<div class="card2"><small class="soft">LIFE CHAPTER</small><h3>${esc(DATA.chapter.name)}</h3><p class="soft">Since ${fmt(DATA.chapter.since,{day:'numeric',month:'long'})} · ${DATA.chapter.pages.length} pages</p>${B('j_chapter','Open the chapter',{k:'chip'})}</div>
    <div class="seg">${B('j_tab','Journeys',{x:'j',p:!a.ch})}${B('j_tab','Challenges',{x:'c',p:!!a.ch})}</div>${a.ch?cat(CHALLENGES,'Challenge')+`<button class="item" data-do="j_custom"><span class="grow"><b>Make your own challenge</b><small>A title, a length and one daily action</small></span></button>`:cat(JOURNEYS,'Journey')}</div>`;}};
DO.j_tab=x=>{J().ch=x==='c';repaint();};DO.j_open=id=>UI.go('journey',{id});DO.j_chapter=()=>UI.go('chapter',{});
DO.j_begin=x=>{const i=x.indexOf(':');UI.go('begin',{kind:x.slice(0,i),name:x.slice(i+1)});};DO.j_custom=()=>UI.go('begin',{kind:'Challenge',custom:true,days:'7'});
SCREENS.begin={theme:'paper',view(a){const c=(a.kind==='Challenge'?CHALLENGES:JOURNEYS).find(c=>c[0]===a.name);
  return bar(a.kind)+`<div class="body">${a.custom?`<input type="text" data-f="name" aria-label="Title" placeholder="Title of your challenge" value="${esc(a.name||'')}"><input type="text" data-f="action" aria-label="Daily action" placeholder="The one daily action" value="${esc(a.action||'')}" style="margin-top:8px"><span class="label">How long</span>${chips('j_days',[['7','7 days'],['14','14 days'],['30','30 days']],a.days)}`:`<div class="card2 paper"><h2>${c[0]}</h2><p>${c[1]}</p><small class="soft">${c[2]} gentle days</small></div>`}
    <label class="label" for="why">Why are you doing this?</label><textarea id="why" data-f="why" rows="3" placeholder="You’ll see this on harder days">${esc(a.why||'')}</textarea><div style="height:14px"></div>${B('j_start','Begin',{k:'gold wide'})}</div>`;}};
DO.j_days=x=>{J().days=x;repaint();};
DO.j_start=()=>{const a=J();let name=a.name,days,list;if(a.custom){name=(a.name||'').trim();if(!name||!(a.action||'').trim())return UI.toast('A title and one daily action');days=+a.days;list=[a.action.trim()];}else{const c=(a.kind==='Challenge'?CHALLENGES:JOURNEYS).find(c=>c[0]===name);days=c[2];list=J_STEPS[c[3]||'generic'];}
  DATA.journeys.forEach(j=>{if(j.status==='active')j.status='paused';});const j={id:uid(),name,kind:a.kind,done:0,status:'active',why:(a.why||'').trim(),log:[],steps:Array.from({length:days},(_,i)=>list[i%list.length])};DATA.journeys.unshift(j);save();
  UI.closeAll(()=>{if(inPlace('journeys')){const S=state();PLACES.journeys.sync(S);wide();burst(zTop());}else chime();toast('Begun: '+name);repaintWorld();});};
SCREENS.journey={theme:'paper',view(a){const j=journeyById(a.id);if(!j)return bar('Journey');const today=loggedToday(j),done=j.done>=j.steps.length;
  return bar(j.kind)+`<div class="body stagger"><h2>${esc(j.name)}</h2><p class="soft">${j.done} of ${j.steps.length} steps</p><div class="track big"><i style="width:${j.done/j.steps.length*100}%"></i></div>
    ${j.why?`<div class="card2 paper"><small class="soft">YOUR DAY 1 WHY</small><p class="hand" style="color:var(--ink)">${esc(j.why)}</p></div>`:''}
    ${done?'<div class="card2 center"><h3>You reached the far bank.</h3></div>':j.status!=='active'?B('j_resume',`Resume this ${j.kind.toLowerCase()}`,{k:'gold wide'}):today?'<div class="card2 center"><h3>Today’s step is kept ✓</h3><p class="soft">Come back when tomorrow begins.</p></div>':`<div class="card2"><small class="soft">TODAY · DAY ${j.done+1}</small><h3>${esc(j.steps[j.done])}</h3><textarea data-f="text" rows="3" aria-label="Reflection" placeholder="A line about how it went (optional)">${esc(a.text||'')}</textarea>${toggle('j_gentle','x',!!a.gentle,'Gentle minimum version','The smallest version still counts')}${B('j_log','Log today’s step',{k:'gold wide'})}</div>`}
    ${j.log.length?`<span class="label">Steps kept</span>${[...j.log].map((l,i)=>[l,i]).reverse().map(([l,i])=>`<div class="item"><span class="tickmark">✓</span><span class="grow"><b>Day ${i+1} · ${esc(j.steps[i])}</b><small>${fmt(l.d,{day:'numeric',month:'short'})}${l.gentle?' · gentle minimum':''}</small></span>${l.page?B('openPage','Open note',{x:l.page,k:'link'}):''}</div>`).join('')}`:''}
    ${!done&&j.status==='active'?`<div style="height:6px"></div>${B('j_pause','Pause for now',{k:'wide'})}`:''}${!done?`<div style="height:8px"></div>${B('j_leave',a.sure?'Tap again to leave':'Leave quietly',{k:'link wide'})}`:''}</div>`;}};
DO.j_gentle=()=>{J().gentle=!J().gentle;repaint();};
DO.j_log=()=>{const a=J(),j=journeyById(a.id);logStep(j,(a.text||'').trim(),!!a.gentle);a.text='';repaint();UI.toast('Day '+j.done+' kept');chime();rowTheBoat();repaintWorld();};
DO.j_pause=()=>{journeyById(J().id).status='paused';save();repaint();repaintWorld();};
DO.j_resume=()=>{DATA.journeys.forEach(j=>{if(j.status==='active')j.status='paused';});journeyById(J().id).status='active';save();repaint();if(inPlace('journeys'))PLACES.journeys.sync(state());repaintWorld();};
DO.j_leave=()=>{const a=J();if(!a.sure){a.sure=true;return repaint();}journeyById(a.id).status='left';save();UI.back();UI.toast('Left, with no fuss');if(inPlace('journeys'))PLACES.journeys.sync(state());repaintWorld();};
SCREENS.chapter={theme:'paper',view(a){const c=DATA.chapter,mine=c.pages.map(pageById).filter(Boolean),other=pagesNewest().filter(p=>!c.pages.includes(p.id)&&!sealedNow(p)).slice(0,6);
  return bar('Life chapter')+`<div class="body stagger"><input type="text" id="cn" class="chname" aria-label="Chapter name" value="${esc(c.name)}"><p class="soft">Since ${fmt(c.since,{day:'numeric',month:'long',year:'numeric'})}</p>
    <span class="label">Pages in this chapter</span>${mine.map(p=>`<div class="item">${mdot(p.mood)}<button class="grow plain" data-do="openPage" data-x="${p.id}"><b>${esc(p.title)}</b><small>${fmt(p.d)}</small></button>${B('j_unpage','',{x:p.id,k:'ib',i:'close',a:'Take out of chapter'})}</div>`).join('')||'<p class="soft">No pages in this chapter yet.</p>'}
    ${a.adding?`<span class="label">Add a page</span>${other.map(p=>`<button class="item" data-do="j_addpage" data-x="${p.id}">${mdot(p.mood)}<span class="grow"><b>${esc(p.title)}</b><small>${fmt(p.d)}</small></span><span class="soft">Add</span></button>`).join('')||'<p class="soft">Every recent page is already here.</p>'}`:B('j_adding','Add pages',{k:'gold wide',i:'plus'})}
    <div style="height:10px"></div>${B('j_newch',a.sure?'Tap again: close this chapter and start a new one':'Close this chapter',{k:'link wide'})}</div>`;},
  bind(n){n.querySelector('#cn').oninput=e=>{DATA.chapter.name=e.target.value.slice(0,48);save();};}};
DO.j_adding=()=>{J().adding=true;repaint();};DO.j_addpage=id=>{DATA.chapter.pages.push(id);save();repaint();};DO.j_unpage=id=>{DATA.chapter.pages=DATA.chapter.pages.filter(v=>v!==id);save();repaint();};
DO.j_newch=()=>{const a=J();if(!a.sure){a.sure=true;return repaint();}a.sure=false;DATA.chapter={id:uid(),name:'A new chapter',since:TODAY,pages:[]};save();repaint();UI.toast('A new chapter begins');};
