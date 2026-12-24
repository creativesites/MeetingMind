'use strict';
/* Pray With Me as a place. The same choices and controls as the app's screen (PrayWithMeScreen, PraySession,
   PrayerCompanion), turned into things in a night clearing. The companion's words here are scripted samples;
   in the app they come from Gemini Live. It prays with the person, never for God to them. */
const MODES=[['TOGETHER','Pray together','It leads; you join in or add your own'],['FOR_ME','Pray for me','You share; it prays over you'],['TAKE_TURNS','Take turns','One of you prays, then the other'],['ONE_AT_A_TIME','One thing at a time','Walk through your list, item by item'],['LISTEN','Mostly listen','You pour out your heart; it stays with you']];
const STYLES=[['CONVERSATIONAL','Conversational','a fire to sit by'],['ACTS','ACTS','four standing stones'],['PSALMS','From the Psalms','an olive tree by water'],['LITURGICAL','Liturgical','a chapel arch and candles'],['QUIET','Quiet & contemplative','still water and stars']];
const VOICES=[['Any church',[['Warm pastor','Unhurried, kind, like Sunday morning'],['Gentle friend','Soft and close, like a friend across the table'],['Calm teacher','Clear and steady'],['Storyteller','Vivid, with a storyteller’s rhythm']]],['Pentecostal & charismatic',[['Pentecostal preacher','Fiery, joyful, full of faith — Sunday service in Lusaka'],['Church mother','Tender and prayerful, like a praying grandmother']]],['Catholic',[['Priest or sister','Reverent and prayerful, like a homily at Mass']]],['Evangelical & Baptist',[['Bold preacher','Stirring and confident']]],['Anglican, Methodist & Reformed',[['Liturgical reader','Clear and dignified, like a cathedral reading']]]];
const MOODS={idle:['#f6d365','#ff9f4a'],connecting:['#7b74d8','#9d8cf0'],listening:['#5fd6e8','#6f8cff'],speaking:['#ffd86a','#ff8f5a'],thinking:['#b79cff','#7b74d8'],paused:['#8a93a8','#5a6280'],ended:['#ffe29a','#c9a2ff']};
const LSPOT=[[-1.4,.75],[1.4,.75],[-.85,1.65],[.85,1.65]],PRING=[[-.95,-.2],[.95,-.2],[-.7,.45],[.7,.45],[0,.7]];
const SAMPLE=['My mum’s surgery on Friday.','Thank you for getting me through this week.','I’m tired and I need rest.','Amen, Lord.'];
const PW={S:null,was:null,
  fresh(o={}){return{step:'setup',tab:'how',mode:'TOGETHER',style:'CONVERSATIONAL',voice:'Gentle friend',gender:'Female voice',chosen:[],devotional:!!o.devotional,about:'',
    mood:'idle',lines:[],level:0,you:0,queue:[],speech:null,captions:true,muted:false,interrupt:false,started:0,elapsed:0,said:0,at:-1,turn:'them',pos:{},rise:0,quietUntil:0,slow:false,saved:false,draft:'',sample:0,hold:0,holding:false};},
  items(){const S=this.S;return[...S.chosen.map(id=>({id,title:F().requests.find(r=>r.id===id).title})),...(S.about.trim()?[{id:'heart',title:S.about.trim()}]:[])];},
  /* ---------- the world ---------- */
  place(id){return id==='heart'?[0,1.35]:LSPOT[F().requests.findIndex(r=>r.id===id)];},
  light(){const S=this.S,[c]=MOODS[S.mood],k=S.style==='QUIET'?.9:1.5+(REDUCED?0:sin(T*9)*.12)+S.level*1.2;return{p:[0,1.15,-.4],c:hex(c).map(v=>v*k*.95)};},
  tick(dt){const S=this.S;if(!S)return;
    S.level=lerp(S.level,S.speech&&!S.speech.done&&S.mood==='speaking'?.35+.65*abs(sin(T*13)*sin(T*5.3)):0,min(1,dt*14));
    S.you=lerp(S.you,S.youUntil>T&&!S.muted?.3+.7*abs(sin(T*11)*sin(T*4.1)):0,min(1,dt*14));
    for(const r of[...F().requests,{id:'heart'}]){const inRing=S.chosen.includes(r.id)||(r.id==='heart'&&S.about.trim());const i=this.items().findIndex(x=>x.id===r.id),a=inRing?PRING[i%PRING.length]:this.place(r.id);if(!a)continue;
      const p=S.pos[r.id]||(S.pos[r.id]=[...(this.place(r.id)||[0,1.4])]);p[0]=lerp(p[0],a[0],min(1,dt*5));p[1]=lerp(p[1],a[1],min(1,dt*5));}
    if(S.holding){S.hold=min(1,S.hold+dt/.9);const e=$('pw-hold');if(e)e.style.setProperty('--h',S.hold);if(S.hold>=1){S.holding=false;this.begin();}}
    cam.dist.t=(S.step==='setup'?9.6:S.step==='ended'?12.5:S.mood==='speaking'?7.9:8.7)+(REDUCED?0:sin(T*.21)*.25);cam.pitch.t=S.step==='ended'?.24:S.mood==='listening'&&S.step==='live'?.5:.4;cam.ty.t=S.step==='ended'?1.7:.85;
    if(S.step==='live'){const s=S.speech;if(s&&!s.done){s.t+=dt;const every=S.slow?.34:.2;while(s.t>every&&s.i<s.words.length){s.t-=every;s.line.text+=(s.i?' ':'')+s.words[s.i++];this.captions();}
          if(s.i>=s.words.length){s.done=true;s.wait=T+.7;}}
        else if(s&&s.done&&T>s.wait){S.speech=null;const n=S.queue.shift();if(n)this.utter(n);else{this.setMood(S.muted?'paused':'listening');}}
        const sec=Math.floor(T-S.started);if(sec!==S.elapsed){S.elapsed=sec;const e=$('pw-time');if(e)e.textContent=this.clock();}}
    if(S.step==='ended')S.rise=min(1,S.rise+dt*.14);},
  draw(){const S=this.S;if(!S)return;const[c1,c2]=MOODS[S.mood],st=S.style,hush=S.quietUntil>T;
    if(st==='CONVERSATIONAL')fire(0,-.4);
    if(st==='ACTS'){['ADORE','CONFESS','THANK','ASK'].forEach((w,i)=>{const x=[-1.75,-.8,.8,1.75][i],z=[-.9,-1.9,-1.9,-.9][i],on=S.step==='live'&&S.acts===i;D(PEBBLE,M(null,x,.55,z,0,i,0,.3,.72,.2),on?'#ffe2a0':'#b9ad9c',{rim:.6,em:on?.6:0});tag(x,1.45,z,.66,w,{size:120,h:.2,bg:on?'#ffd15c':'#fff6df'});});fire(0,-.4);}
    if(st==='PSALMS'){olive(-1.7,-2.1,1.2);for(let i=0;i<14;i++){const a=i/14*TAU;D(PEBBLE,M(null,1.3+cos(a)*.72,.05,-1.55+sin(a)*.72,0,a,0,.14,.09,.12),'#c9bda8');}D(CYL,M(null,0,0,-.4,0,0,0,.55,.28,.55),'#cfc3ac');flame(0,.42,-.4,2);}
    if(st==='LITURGICAL'){for(const s of[-1,1]){D(CYL,M(null,s*1.25,0,-1.5,0,0,0,.16,2,.16),'#d8ccb6');for(let i=0;i<3;i++){const x=s*(.55+i*.42),z=-.75+i*.25,h=.5-i*.08;D(CYL,M(null,x,0,z,0,0,0,.055,h,.055),'#fff3d8');flame(x,h+.1,z);}}
      for(let i=0;i<=12;i++){const a=PI*i/12;D(PEBBLE,M(null,cos(a)*1.25,2+sin(a)*.75,-1.5,0,0,a,.17,.15,.17),'#d8ccb6');}cross_(0,2.85,-1.5,.55,'#d9b46a');D(BOX,M(null,0,.3,-.4,0,0,0,.45,.3,.25),'#8b6a4e');D(BOX,M(null,0,.62,-.4,0,0,0,.52,.025,.3),'#fff9e8',{em:.2});}
    if(st==='QUIET'){for(let i=0;i<20;i++){const a=i/20*TAU;D(PEBBLE,M(null,cos(a)*1.3,.05,-.5+sin(a)*.95,0,a,0,.16,.1,.13),'#8f93a8');}}
    /* the companion: the app's living orb, with the voice as a ring of light around it */
    const y=(S.mode==='LISTEN'?1.05:1.35)+(REDUCED?0:sin(T*1.3)*.05)+(st==='LITURGICAL'?.2:0),x=S.mode==='FOR_ME'&&S.step==='live'?-.45:0,z=-.4,b=1+S.level*.22+(REDUCED?0:sin(T*1.9)*.025),r=(S.mode==='LISTEN'?.21:.27)*b;
    this.orb=[x,y,z];
    D(PUFF,M(null,x,y,z,0,T*.3,0,r,r,r),c1,{em:.85,rim:1,noCast:true});
    const lv=S.mood==='listening'?S.you:S.level;
    for(let i=0;i<48;i++){const a=i/48*TAU,n=.5+.5*sin(a*5+T*6)*sin(a*3-T*4),len=.025+lv*.17*n,R=r+.13+len;D(BOX,M(null,x+cos(a)*R,y+sin(a)*R,z,0,0,a-PI/2,.009,len,.009),S.mood==='listening'?'#8eeaf7':c2,{em:1,noCast:true});}
    dot_([x,y,z],hex(c1),hush?.12:.3+lv*.3,1.5+lv*.9,0);dot_([x,y,z+.1],hex('#fff8e0'),.55,.22,0);
    /* lanterns: one for each thing on the prayer list */
    const items=this.items();
    F().requests.forEach(q=>this.lamp(q.id,q.title,S.chosen.includes(q.id),items));if(S.about.trim())this.lamp('heart','What’s on your heart',true,items);
    /* today's devotional, open on a stand; and a page for what is on your heart */
    D(BOX,M(null,-1.72,.35,-.15,0,.4,0,.2,.35,.16),'#8b6a4e');for(const s of[-1,1])D(BOX,M(null,-1.72+s*.17,.74,-.15,.4,.4,s*-.08,.17,.02,.21),'#fff9e8',{em:S.devotional?.8:.15});
    tag(-1.72,1.12,-.15,.82,'DEVOTIONAL',{size:110,h:.2,bg:S.devotional?'#ffd15c':'#fff6df'});
    D(CYL,M(null,1.72,0,-.15,0,0,0,.2,.5,.2),'#8b6a4e');D(BOX,M(null,1.72,.56,-.15,.3,-.4,0,.2,.012,.26),'#fff9e8',{em:S.about?.8:.2});tag(1.72,1.0,-.15,.7,'MY HEART',{size:110,h:.2,bg:S.about?'#ffd15c':'#fff6df'});
    /* take turns: a small flame passes between you */
    if(S.mode==='TAKE_TURNS'){const k=S.turnK=lerp(S.turnK??0,S.mood==='listening'&&S.step==='live'?1:0,.07),fx=lerp(x+.55,zuri.x+.35,k),fz=lerp(z,zuri.z,k),fy=lerp(y,.75,k)+sin(k*PI)*.45;flame(fx,fy,fz,1.5);dot_([fx,fy,fz],hex('#ffcf6a'),.6,.35,0);}
    if(S.mode==='FOR_ME'&&S.step==='live'&&S.mood==='speaking'&&rnd()<.35)parts.push({p:[zuri.x+rnd(-.3,.3),1.9,zuri.z+rnd(-.2,.2)],v:[0,rnd(-.5,-.2),0],g:0,life:2.2,age:0,c:hex('#ffe6a8'),s:.07,k:2});
    if(S.you>.2&&rnd()<.12)ripple(zuri.x,zuri.z);
    for(let i=0;i<34;i++){const a=i*2.399,R=2+((i*.61)%2.2),yy=.35+((i*.29)%1.9)+sin(T*.7+i)*.18;dot_([cos(a+T*(hush?.02:.07))*R,yy,sin(a+T*.05)*R*.7-.6],hex('#ffd45e'),.35+.3*sin(T*2+i),.09,0);}},
  lamp(id,title,brought,items){const S=this.S,p=S.pos[id]||this.place(id);if(!p)return;const i=items.findIndex(x=>x.id===id),now=S.step==='live'&&i===S.at,up=S.rise?max(0,S.rise*1.35-i*.08):0;
    const x=p[0],z=p[1],yy=.34+(brought?up*up*4.5:0)+(now&&!REDUCED?.12+sin(T*3)*.03:0);
    if(!up){rod(null,[x,0,z],[x,yy,z],.022,'#5a4632');}lantern(x,yy,z,brought,now?'#fff0b8':'#ffc66a');if(brought)dot_([x,yy+.18,z],hex('#ffcf6a'),now?.85:.4,now?.55:.32,0);
    if(!up)tag(x,yy-.21,z+.13,.82,short(title,15).toUpperCase(),{size:104,h:.2,bg:brought?'#ffd15c':'#e9e2f5'});},
  taps(){const S=this.S;if(!S)return[];const t=[];
    if(S.step==='setup'){F().requests.forEach(q=>{const p=S.pos[q.id]||this.place(q.id);t.push([[p[0],.45,p[1]],34,()=>PW.toggle(q.id)]);});
      t.push([[-1.72,.75,-.15],40,()=>{S.devotional=!S.devotional;S.tab='bring';PW.paint();UI.toast(S.devotional?'Praying from today’s devotional':'Devotional put down');}]);
      t.push([[1.72,.65,-.15],40,()=>{S.tab='bring';PW.paint();$('pw-about')?.focus();}]);
      t.push([this.orb||[0,1.35,-.4],46,()=>{S.tab='voice';PW.paint();}]);}
    if(S.step==='live')t.push([this.orb||[0,1.35,-.4],70,()=>PW.cut()]);
    return t;},
  /* ---------- choosing ---------- */
  toggle(id){const S=this.S,i=S.chosen.indexOf(id);i<0?S.chosen.push(id):S.chosen.splice(i,1);S.tab='bring';beep(i<0?660:440,.25);this.paint();},
  setStyle(k){this.S.style=k;PLACES.pray.water=k==='PSALMS'?{level:-.5,pools:[[1.3,.045,-1.55,.68,.68]]}:k==='QUIET'?{level:-.5,pools:[[0,.035,-.5,1.28,.93]]}:null;phase=k==='PSALMS'||k==='LITURGICAL'?'dusk':'night';beep(523,.3);this.paint();},
  clock(){const s=this.S.elapsed;return Math.floor(s/60)+':'+String(s%60).padStart(2,'0');},
  /* ---------- praying ---------- */
  begin(){const S=this.S;S.step='live';S.started=T;S.hold=0;S.at=-1;S.acts=-1;S.mood='connecting';chime();this.paint();
    const it=this.items(),h=new Date().getHours(),part=h>=5&&h<12?'morning':h<17&&h>=12?'afternoon':h<21&&h>=17?'evening':'night';
    const hi={LISTEN:'I’m here. Pray whenever you’re ready.',TOGETHER:`Hello, it’s good to be with you this ${part}. I’ll begin, and you add your own words whenever you like.`,FOR_ME:`Hello. Let me pray for you this ${part}.`,TAKE_TURNS:`Hello. I’ll pray first, and then it’s your turn.`,ONE_AT_A_TIME:`Hello. We’ll take one thing at a time.`}[S.mode];
    this.say(hi);
    if(S.mode==='LISTEN')return;
    if(!it.length&&!S.devotional)return this.say('What is on your heart to bring before the Lord?');
    if(S.devotional)this.say('Lord Jesus, we come tired. Teach us your pace today, and let us find rest in walking with you.');
    if(S.style==='ACTS'){['Father, you are good, and we come to praise you.','Forgive us where we have hurried past you and past each other.','Thank you for bringing us through to this hour.'].forEach((w,i)=>this.say(w,{acts:i}));}
    const list=S.mode==='ONE_AT_A_TIME'?it.slice(0,1):it;list.forEach((x,i)=>this.say(this.prayFor(x.title),{at:i,acts:3}));
    if(S.mode==='TAKE_TURNS')this.say('Your turn.');else if(S.mode==='ONE_AT_A_TIME'&&it.length)this.say('Add anything you like, then we’ll go to the next.');},
  prayFor(t){const x=t.replace(/[.!?]+$/,''),s=this.S.style;
    if(s==='LITURGICAL')return`Almighty God, we bring before you: ${x}. Grant wisdom and peace, through Jesus Christ our Lord. Amen.`;
    if(s==='PSALMS')return`God is our refuge and strength, a very present help in trouble (Psalm 46:1). Lord, we bring you this: ${x}. Be our help in it. Amen.`;
    if(s==='QUIET')return`Lord… we hold this before you… ${x}. … Give peace. … Amen.`;
    return`Lord, we bring this to you: ${x}. Give wisdom and peace, and stay close. Amen.`;},
  say(text,o={}){const n={text,...o};if(this.S.speech)this.S.queue.push(n);else this.utter(n);},
  utter(n){const S=this.S;if(n.at!=null)S.at=n.at;if(n.acts!=null&&S.style==='ACTS')S.acts=n.acts;const line={mine:false,text:''};S.lines.push(line);S.speech={words:n.text.split(' '),i:0,t:0,line,done:false};this.setMood('speaking');
    if(window.speechSynthesis&&soundOn){speechSynthesis.cancel();const u=new SpeechSynthesisUtterance(n.text);u.rate=S.slow?.7:.9;speechSynthesis.speak(u);}},
  cut(){const S=this.S;if(!S.speech)return;window.speechSynthesis?.cancel();S.speech=null;S.queue=[];this.setMood('listening');beep(700,.15);},
  setMood(m){const S=this.S;if(S.mood===m)return;S.mood=m;this.status();},
  mine(text){const S=this.S,t=text.trim();if(!t||S.step!=='live')return;this.cut();S.lines.push({mine:true,text:t});S.youUntil=T+1.6;this.setMood('thinking');this.captions();
    if(/\b(kill myself|hurt myself|suicid|end my life|end it all|abus)/i.test(t)){S.queue=[];setTimeout(()=>PW.S===S&&S.step==='live'&&PW.say('I’m stopping the prayer here, because you matter. If you are in danger or thinking of harming yourself, please call your emergency number now. In the US call or text 988; in the UK and Ireland call Samaritans on 116 123; elsewhere see findahelpline.com. Please also tell someone you trust.'),600);return;}
    setTimeout(()=>{if(PW.S!==S||S.step!=='live')return;const it=this.items(),next=it[S.at+1];
      if(S.mode==='LISTEN')return this.say('Amen.');
      if(S.mode==='ONE_AT_A_TIME'){if(next){this.say(this.prayFor(next.title),{at:S.at+1,acts:3});return this.say('Add anything you like.');}return this.say('Lord, we leave each of these with you. Amen.');}
      this.say(S.mode==='TAKE_TURNS'?'Yes, Lord. Hear what was just prayed, and stay close. Amen. Your turn.':'Yes, Lord. We pray this together. Amen.');},900);},
  ask(k){const S=this.S;this.cut();
    if(k==='pray')this.say(this.prayFor(this.items()[0]?.title||'all that is on our hearts'),{at:0,acts:3});
    if(k==='verse')this.say('“Casting all your worries on him, because he cares for you.” 1 Peter 5:7.');
    if(k==='quiet'){S.quietUntil=T+20;this.say('Let’s be quiet together.');}
    if(k==='slow'){S.slow=true;this.say('Of course. We’ll take it slowly.');}},
  amen(){const S=this.S;this.cut();window.speechSynthesis?.cancel();S.lines.push({mine:false,text:'Go in peace. Amen.'});S.step='ended';S.mood='ended';S.at=-1;S.rise=.001;S.elapsed=Math.floor(T-S.started);chime();this.paint();},
  /* ---------- the controls over the world ---------- */
  frame(){const e=$('pray'),bottom=e.querySelector('.pw-bottom');if(!bottom)return;const h=stage.clientHeight||844;cam.shift.t=this.S.step==='live'&&this.S.captions?.3:clamp(bottom.offsetHeight/h*.78,.04,.42);},
  chip(do_,x,l,on){return`<button class="pc${on?' on':''}" data-pw="${do_}" data-x="${esc(x)}" aria-pressed="${!!on}">${l}</button>`;},
  setup(){const S=this.S,C=(...a)=>this.chip(...a);
    const tabs=[['how','How'],['where','Where'],['bring','Bring'],['voice','Voice']].map(([k,l])=>`<button role="tab" aria-selected="${S.tab===k}" data-pw="tab" data-x="${k}">${l}${k==='bring'&&this.items().length+(S.devotional?1:0)?`<em>${this.items().length+(S.devotional?1:0)}</em>`:''}</button>`).join('');
    const body={how:()=>`<h2>How would you like to pray?</h2><div class="modes">${MODES.map(([k,l,line])=>`<button class="mode${S.mode===k?' on':''}" data-pw="mode" data-x="${k}" aria-pressed="${S.mode===k}"><b>${l}</b><small>${line}</small></button>`).join('')}</div>`,
      where:()=>`<h2>Style</h2><p>Each way of praying has its own place.</p><div class="modes">${STYLES.map(([k,l,line])=>`<button class="mode${S.style===k?' on':''}" data-pw="style" data-x="${k}" aria-pressed="${S.style===k}"><b>${l}</b><small>${line}</small></button>`).join('')}</div>`,
      bring:()=>`<h2>From your prayer list</h2><p>Tap a lantern in the clearing, or here.</p><div class="chips">${F().requests.map(r=>C('req',r.id,esc(r.title),S.chosen.includes(r.id))).join('')}</div>
        <div class="chips">${C('devo','','Pray from today’s devotional',S.devotional)}</div><textarea id="pw-about" rows="2" maxlength="800" aria-label="What’s on your heart? (optional)" placeholder="What’s on your heart? (optional)">${esc(S.about)}</textarea>`,
      voice:()=>`<h2>Voice</h2>${VOICES.map(([t,l])=>`<h3>${t}</h3><div class="chips">${l.map(([v])=>C('voice',v,v,S.voice===v)).join('')}</div>`).join('')}<p class="hint">${VOICES.flatMap(v=>v[1]).find(v=>v[0]===S.voice)[1]}</p><div class="chips">${['Male voice','Female voice'].map(g=>C('gender',g,g,S.gender===g)).join('')}</div>`};
    return`<div class="pw-top"><button class="pr" data-pw="close" aria-label="Back">${icon('back')}</button><div class="pw-title"><h1>Pray with me</h1><small>Out loud, at your pace, in the way you pray.</small></div></div>
      <div class="pw-bottom"><div class="pw-sheet"><div class="tabs" role="tablist">${tabs}</div><div class="pw-body">${body[S.tab]()}</div></div>
      <button id="pw-hold" class="pw-begin">Hold to begin praying</button>
      <p class="fine">Your voice is sent to Gemini only during this conversation. Nothing is kept unless you save it at the end. <button data-pw="before">Compare with today’s screens</button></p></div>`;},
  statusLine(){const S=this.S;return{connecting:'Getting ready…',listening:S.lines.length?'I’m listening':'Say hello whenever you’re ready',speaking:'Praying…',paused:'Microphone off',thinking:'Thinking…',ended:'Amen',idle:''}[S.mood];},
  status(){const e=$('pw-status');if(e)e.textContent=this.statusLine();const h=$('pw-tap');if(h)h.style.visibility=this.S.mood==='speaking'&&!this.S.interrupt?'':'hidden';},
  captions(){const e=$('pw-lines');if(!e)return;const L=this.S.lines;e.innerHTML=L.map((l,i)=>`<p class="${l.mine?'mine':'them'}${i<L.length-2?' old':''}">${esc(l.text)}</p>`).join('');e.scrollTop=e.scrollHeight;},
  live(){const S=this.S,C=(...a)=>this.chip(...a),label=MODES.find(m=>m[0]===S.mode)[1];
    return`<div class="pw-top"><button class="pr" data-pw="close" aria-label="Close">${icon('back')}</button><div class="pill"><i></i>${label} · <span id="pw-time">${this.clock()}</span></div>
      <button class="pr" data-pw="report" aria-label="Report what was said">⚑</button><button class="pr" data-pw="cc" aria-label="${S.captions?'Hide words':'Show words'}" aria-pressed="${S.captions}">CC</button></div>
      <div class="pw-status"><b id="pw-status">${this.statusLine()}</b>${S.step==='live'?`<button class="pc small" data-pw="intr" aria-pressed="${S.interrupt}">Interrupt by voice · ${S.interrupt?'On':'Off'}</button><small id="pw-tap">Tap the light to interrupt</small>`:''}</div>
      <div class="pw-bottom">${S.captions?'<div id="pw-lines" aria-live="polite"></div>':'<p class="hint">Words are hidden. Just pray — the companion is listening.</p>'}
      ${S.step==='ended'?`<div class="ended"><h2>Go in peace</h2><p>${Math.floor(S.elapsed/60)} min ${S.elapsed%60} s together · ${S.lines.length} moments</p><div class="chips">${C('save','',S.saved?'Open saved prayer':'Keep as a note',true)}${C('again','','Pray again')}</div><button class="link" data-pw="close">Close</button></div>`
       :`<div class="quick">${C('ask','pray','Pray for me now')}${C('ask','verse','A verse for this')}${C('ask','quiet','Quiet moment')}${C('ask','slow','Slower, please')}</div>
        <div class="composer"><button class="pr mic${S.muted?' off':''}" data-pw="mute" aria-label="${S.muted?'Unmute':'Mute'}">${icon('mic')}</button><input id="pw-type" aria-label="Type a prayer" placeholder="Type a prayer…" value="${esc(S.draft)}" autocomplete="off"><button class="amen" data-pw="${S.draft?'send':'amen'}">${S.draft?'Send':'Amen'}</button></div>
        <button class="sample" data-pw="sample">Prototype: tap to “say” a sample prayer</button>`}</div>`;},
  paint(){const S=this.S,e=$('pray');if(!S)return;const top=e.querySelector('.pw-body')?.scrollTop||0;e.dataset.step=S.step;e.innerHTML=S.step==='setup'?this.setup():this.live();
    const b=e.querySelector('.pw-body');if(b)b.scrollTop=top;this.captions();this.status();this.frame();
    const a=$('pw-about');if(a)a.addEventListener('input',()=>{S.about=a.value;});if(a)a.addEventListener('change',()=>PW.paint());
    const t=$('pw-type');if(t){t.addEventListener('input',()=>{const had=!!S.draft;S.draft=t.value;if(had!==!!S.draft){const k=e.querySelector('.amen');k.dataset.pw=S.draft?'send':'amen';k.textContent=S.draft?'Send':'Amen';}});t.addEventListener('keydown',ev=>{if(ev.key==='Enter')PW.send();});}
    const h=$('pw-hold');if(h){const stop=()=>{S.holding=false;S.hold=0;h.style.setProperty('--h',0);};h.addEventListener('pointerdown',()=>{S.holding=true;beep(392,.6);});['pointerup','pointerleave','pointercancel'].forEach(n=>h.addEventListener(n,stop));h.addEventListener('click',ev=>{if(ev.detail===0)PW.begin();});h.addEventListener('contextmenu',ev=>ev.preventDefault());}},
  send(){const t=this.S.draft;this.S.draft='';const i=$('pw-type');if(i)i.value='';const k=$('pray').querySelector('.amen');if(k){k.dataset.pw='amen';k.textContent='Amen';}this.mine(t);}};
const PWDO={tab:x=>{PW.S.tab=x;PW.paint();},mode:x=>{PW.S.mode=x;beep(587,.25);PW.paint();},style:x=>PW.setStyle(x),req:x=>PW.toggle(x),devo:()=>{PW.S.devotional=!PW.S.devotional;PW.paint();},
  voice:x=>{PW.S.voice=x;PW.paint();},gender:x=>{PW.S.gender=x;PW.paint();},before:()=>openScreen('old_setup','Pray with me'),close:()=>leavePray(),
  cc:()=>{PW.S.captions=!PW.S.captions;PW.paint();},intr:()=>{PW.S.interrupt=!PW.S.interrupt;PW.paint();},mute:()=>{const S=PW.S;S.muted=!S.muted;if(!S.speech)PW.setMood(S.muted?'paused':'listening');PW.paint();},
  report:()=>UI.toast('In the app this opens the report sheet'),ask:x=>PW.ask(x),send:()=>PW.send(),amen:()=>PW.amen(),
  sample:()=>{if(PW.S.muted)return UI.toast('The microphone is off');PW.mine(SAMPLE[PW.S.sample++%SAMPLE.length]);},
  save:()=>{if(PW.S.saved)return UI.toast('In the app this opens the note');PW.S.saved=true;UI.toast('Kept as a prayer note');PW.paint();},
  again:()=>{const o=PW.S;PW.S=PW.fresh();Object.assign(PW.S,{mode:o.mode,style:o.style,voice:o.voice,gender:o.gender,pos:{}});PW.paint();}};
$('pray').addEventListener('click',e=>{const b=e.target.closest('[data-pw]');if(b)PWDO[b.dataset.pw](b.dataset.x);});

const GRASS=['#628f3e','#c9d878'],HILLS=['#96b88a','#94aea6','#b1b9cd'];
PLACES.pray={drift:{rate:3,cols:['#ffd45e','#fff1a8'],size:.06,rise:true,k:0},name:'Pray with me',line:'',hello:'',start:[0,1.5],ground:ground_('#b79a74',0,.1,2.6,2.2),grass:GRASS,hills:HILLS,avoid:(x,z)=>hyp(x/2.6,(z-.1)/2.2)<1,S:{},
  build(){path([[-.5,5.6],[-.8,3.4],[-.6,2.2]]);stoneWall(-6,-2.6,-2.9);stoneWall(2.6,6,-2.9);cypress(-3.3,-2.6,1.6);cypress(3.3,-2.5,1.7);cypress(-4.4,-4.4,1.9);cypress(4.6,-4.6,1.8);olive(3.6,-3.4,1.1);tree('oak',-5.5,-8,1.2);tree('blossom',2.6,-9,1.1);
    border(-3.1,2.5,.7,1,20,['lavender','blue','daisy']);border(3.1,2.5,.7,1,20,['lavender','daisy','blue']);},
  draw(){PW.draw();},taps(){return PW.taps();}};
function enterPray(o){if(here!=='pray'||scene!=='town')PW.was={place:scene==='town'?here:'map',phase};PW.S=PW.fresh(o);if(soundOn)window.speechSynthesis?.cancel();
  show('pray');phase='night';stage.classList.add('praying');$('pray').hidden=false;cam.dist.t=9.4;cam.pitch.t=.42;cam.ty.t=.85;PW.setStyle('CONVERSATIONAL');paint();}
function leavePray(){const w=PW.was||{place:'prayer'};window.speechSynthesis?.cancel();stage.classList.remove('praying');$('pray').hidden=true;$('pray').innerHTML='';phase=w.phase||clockHour();PW.S=null;show(w.place);}
addEventListener('keydown',e=>{if(e.key==='Escape'&&PW.S&&!UI.stack.length)leavePray();});
addEventListener('hashchange',()=>{if(location.hash!=='#pray'&&PW.S){window.speechSynthesis?.cancel();stage.classList.remove('praying');$('pray').hidden=true;PW.S=null;phase=clockHour();paint();}});
