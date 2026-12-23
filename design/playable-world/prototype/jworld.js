/* The journal world: a pop-up book you can step into, a meadow of days, a line of photos and a shelf of books. */
const JW_VIEWS=['book','inside','days','line','shelf'];
const rollLow=(y,a)=>(x,z)=>y+(sin(x*.33)*cos(z*.29)+sin(z*.17)*.6)*a*clamp((hyp(x,z)-5)/8,0,1);
const JSTAGE={avoid:(x,z)=>abs(x)<3.15&&z>-2.5&&z<3.5,ground:{h:rollLow(-.14,.9),c:earth('#74aa44','#a9c75a')},grass:['#62983a','#cbd86c'],hills:['#8fbf7e','#8cb3a0','#a3b9c4'],
  build(){tree('oak',-4.6,-5,1.25,-.14);tree('blossom',4.6,-6,1.15,-.14);tree('oak',3,-12,1.5,-.2);tree('violet',-4,-13,1.5,-.2);bush(-3.7,-2.2,.55,undefined,-.14);bush(3.8,-1.8,.6,undefined,-.14);
    for(const[x,z]of[[-3.6,1.6],[3.6,.6],[-3.3,-.6],[3.4,2.8],[-2.8,-3.4],[2.6,-3.6],[-1,-4],[1.2,-4.4]])border(x,z,.6,.45,12,['daisy','gold','lavender','blue','tulip']);mushroomAt(-3.2,-.14,2.6);mushroomAt(-3.45,-.14,2.35);}};
const JMEMORY={ground:{h:rollLow(0,1.1),c:earth('#76ac45','#b4cb5e')},grass:['#5f9a3a','#d2dc6e'],hills:['#8fbf7e','#8cb3a0','#a3b9c4'],
  build(){tree('oak',-6.5,-7,1.3);tree('acacia',6.5,-8,1.4);tree('fruit',8,-3,1);}};
const FLOOR_SLOTS=[[-1.3,-.35,1.2],[1.28,-.3,1.2],[-.02,-.7,.95],[-1.36,.85,1],[1.38,.9,1]],SKY_SLOTS=[[1.82,-1.05,.95],[-1.82,-1.05,.95]];
const WORLD_SLOTS=[[-1.75,-2.3],[1.85,-2.7],[.1,-4.6],[-1.6,-.1],[1.7,-.2]];
const MOODSKY={LIGHT:'day',OKAY:'day',TIRED:'dusk',HEAVY:'dusk'};
const SKIES={day:['#7cc0ee','#cfeaf6','#fdeec4'],dusk:['#57518f','#c9729a','#ffc184'],night:['#141a4a','#35356f','#6f5a92']};
const IMGS=new Map();
function picOf(src){let im=IMGS.get(src);if(!im){im=new Image();im.src=src;IMGS.set(src,im);}return im.complete&&im.naturalWidth?im:null;}
function wrapText(c,text,w,maxLines){const out=[];let line='';for(const word of text.split(/\s+/)){const t=line?line+' '+word:word;if(c.measureText(t).width>w&&line){out.push(line);line=word;if(out.length===maxLines)break;}else line=t;}if(out.length<maxLines&&line)out.push(line);else if(line&&out.length===maxLines)out[maxLines-1]+='…';return out;}
const hash=s=>{let h=0;for(let i=0;i<s.length;i++)h=(h*31+s.charCodeAt(i))|0;return h;};

/* the viewer's own dictation, where the view offers it; typing works everywhere else */
let DICT=null,heard='',partial='';
window.claude?.use?.('dictation').then(d=>{if(!d)return;DICT=d;d.onPartial(e=>partial=e.text);d.onFinal(e=>{heard+=e.text;partial='';});d.onState(e=>{if(e.state==='idle'){if(JW.mic)JW.stopMic();else if(typeof MIC!=='undefined')MIC.on=false;}});}).catch(()=>{});
const JW={view:'book',idx:0,book:null,month:TODAY.slice(0,7),write:null,keptId:null,turn:null,open:spring(0,13,5.5),openT:0,springs:new Map(),anchors:[],said:{},key:'',mic:false,
  list(){return pagesNewest(this.book);},
  page(){const l=this.list();this.idx=clamp(this.idx,0,max(0,l.length-1));return l[this.idx];},
  /* what is on the open spread just now */
  spread(){if(this.write){const d=this.write,body=(d.shown??=(d.text+' '+(d.answer||'')).trim());return{id:'draft',title:body?titleFrom(body):'Today',date:TODAY,text:body,mood:d.mood||(body?moodFrom(body):null),no:this.list().length+1,draft:true};}
    const p=this.page();if(!p)return{id:'empty',title:'Your first page',date:TODAY,text:'',mood:null,no:1,empty:true};
    if(sealedNow(p))return{id:p.id,title:'Sealed',date:p.d,text:'',mood:null,no:pageNo(p),sealed:p};
    return{id:p.id,title:p.title,date:p.d,text:p.text,mood:p.mood,no:pageNo(p),page:p};},
  motifs(s){const m=motifsIn(s.text);if(!m.length&&!s.sealed&&!s.empty&&!s.draft)for(const id of['trees','flowers'])m.push({mo:MOTIFS.find(x=>x.id===id),line:''});return m;},
  sky(s){const night=/\b(night|tonight|evening|late)\b/i.test(s.text);return s.sealed?'night':night&&s.mood!=='LIGHT'?'night':MOODSKY[s.mood]||'day';},
  spring(id){let k=this.springs.get(id);if(!k){k=spring(0,11,4.2);this.springs.set(id,k);}return k;},

  /* ---------- coming and going ---------- */
  enter(view){const from=scene==='jw';reset();ride=null;$('skip').style.display='none';scene='jw';this.view=view;this.turn=null;this.said={};if(view!=='book'||!this.write)this.stopMic();
    if(!from){here='journal';this.open.x=this.open.v=0;this.openT=T;this.springs.clear();}
    zuri.hop=null;zuri.mood='happy';zuri.prop=null;zuri.face=0;
    if(view==='inside'){[zuri.x,zuri.y,zuri.z]=[0,0,.9];this.springs.clear();}else if(view==='book')[zuri.x,zuri.y,zuri.z]=[.1,.07,1.25];else if(view==='shelf')[zuri.x,zuri.y,zuri.z]=[-1.5,-.11,1.1];else[zuri.x,zuri.y,zuri.z]=view==='days'?[-1.6,-.11,2.5]:[-1.55,-.11,1.6];
    this.mood(true);this.frame(true);
    document.title=({book:'The book',inside:'Inside a page',days:'Days',line:'Photo line',shelf:'Shelf'})[view]+' · your journal';
    paint();stamp('journal');
    if(DATA.priv.lock&&!UI.unlocked&&!UI.stack.length)UI.go('lock',{});},
  leave(){travel('journal');},
  go(view){if(view!=='book')this.write=this.keptId=null;wipe(()=>{try{location.hash=view;}catch(e){}this.enter(view);});},
  mood(snap){const k=this.view==='days'||this.view==='shelf'||this.view==='line'?'day':this.sky(this.spread());timeName=k;if(snap)env=JSON.parse(JSON.stringify(TIMES[k]));},
  frame(snap){const v=this.view,sh=this.shiftFor();const o={book:{tx:0,ty:1.2,tz:0,dist:11.7,pitch:.46,yaw:0},inside:{tx:0,ty:1.1,tz:-1.3,dist:12,pitch:.27,yaw:0},days:{tx:0,ty:0,tz:.1,dist:11,pitch:1.02,yaw:0},line:{tx:0,ty:1.35,tz:0,dist:11.4,pitch:.16,yaw:0},shelf:{tx:0,ty:1.4,tz:0,dist:11.4,pitch:.2,yaw:0}}[v];
    if(snap){snapCam({...o,fov:.96,shift:sh});if(!REDUCED){cam.dist.x=o.dist*1.55;cam.pitch.x=o.pitch+.3;cam.yaw.x=v==='inside'?-.5:-.25;}}else{for(const k in o)cam[k].t=o[k];cam.shift.t=sh;}},
  shiftFor(){const h=$('sheet').offsetHeight/(stage.clientHeight||844);return clamp(h*(this.write?.86:.74),.05,this.write?.39:.32);},
  turnTo(i){const l=this.list();i=clamp(i,0,max(0,l.length-1));if(i===this.idx||this.turn||this.write)return;
    if(REDUCED){this.idx=i;this.said={};this.mood();paint();return;}this.turn={t:0,dir:i>this.idx?1:-1,to:i,done:false};beep(300,.28,.04,1.3);},
  turnToPage(id){const p=pageById(id);if(!p)return;this.book=p.book||null;this.write=this.keptId=null;const i=this.list().indexOf(p);
    if(scene==='jw'&&this.view==='book'){this.turnTo(i);return;}this.idx=i;this.go('book');},
  startWrite(mic){const bloom=growing().find(keptToday)?.name;this.keptId=null;this.write={text:DATA.draft?.text||'',answer:'',q:null,mood:DATA.draft?.mood||null,prompt:promptToday(),flower:bloom||null,spoken:false,seconds:0,book:this.book};
    if(scene!=='jw'||this.view!=='book'){this.go('book');}else{this.mood();paint();}if(mic)this.startMic();},
  finishWrite(){if(this.mic)return this.stopMic().then(()=>this.finishWrite());const d=this.write;if(!d||!(d.text.trim()||d.answer.trim())){this.write=null;delete DATA.draft;save();this.mood();paint();return;}
    const p=makePage(d);delete DATA.draft;save();this.write=null;this.idx=this.list().indexOf(p);this.keptId=p.id;for(const k of this.springs.values())k.v+=5;this.mood();burst([0,2.4,-.2]);burst([-1.3,1.6,.4],'#ff9ecb');burst([1.3,1.6,.4],'#9fe0ff');zuri.mood='up';beep(262,.5,.06);beep(392,.6,.05,.15);toast('Kept. Page '+pageNo(p)+'.');paint();},
  /* the microphone, when this view has one. start() has to run straight from the tap */
  startMic(){const d=this.write;if(!d||this.mic)return;const type=why=>{toast(why);setTimeout(()=>$('jtext')?.focus(),700);};
    if(!DICT||this.denied)return type(this.denied?'The microphone is off for this page, so type it':'No microphone here, so type it');
    this.base=d.text;heard='';partial='';this.mic=true;this.micAt=T;paint();
    DICT.start().catch(e=>{this.mic=false;if(e?.code==='stopped')return;if(e?.code==='not_granted')this.denied=true;type('The microphone isn’t available, so type it');paint();});},
  hear(d,base){const words=(heard+(partial&&!partial.startsWith(' ')?' ':'')+partial).trim();if(!words)return;const said=[base.trim(),words].filter(Boolean).join(' ');if(said===d.text)return;d.text=said;d.spoken=true;const t=$('jtext');if(t){t.value=said;t.scrollTop=1e4;}this.typed();},
  stopMic(){if(!this.mic)return Promise.resolve();this.mic=false;const d=this.write,base=this.base;if(d)d.seconds+=T-this.micAt;
    return Promise.resolve(DICT.stop()).catch(()=>{}).then(()=>{if(d&&this.write===d){this.hear(d,base);paint();}});},
  typed(){const d=this.write;if(!d)return;DATA.draft={text:d.text,mood:d.mood};save();clearTimeout(this.idle);
    if(DATA.helpers.margin&&!d.q&&!this.declined&&d.text.trim().length>=60)this.idle=setTimeout(()=>{if(this.write===d){d.q=marginFor(d.text);paint();}},4000);
    this.lag||=setTimeout(()=>{this.lag=0;const w=this.write;if(w){w.shown=(w.text+' '+(w.answer||'')).trim();this.mood();}},700);},

  /* ---------- the card ---------- */
  dock(){return[['world','map','World'],['glade','journal','Glade'],['book','book','Book'],['days','practices','Days'],['line','camera','Photos'],['shelf','shelf','Shelf']];},
  card(){const v=this.view,s=this.spread(),l=this.list(),b=(a,label,o={})=>`<button class="btn ${o.go?'go':''}" data-j="${a}"${o.x!=null?` data-x="${esc(o.x)}"`:''}${o.a?` aria-label="${o.a}"`:''}>${o.i?icon(o.i):''}${label}</button>`,arrow=(a,i,label,off)=>`<button class="arrow" data-j="${a}" aria-label="${label}" ${off?'disabled':''}>${icon(i)}</button>`;
    if(v==='book'&&this.write){const d=this.write;return`<div class="jhead"><span class="grow"><h2>${esc(d.prompt)}</h2></span>${b('cancel','',{i:'close',a:'Close and keep the draft'})}</div>
      <div class="moodrow">${MOODS.map(([k,n,c])=>`<button class="mchip" data-j="mood" data-x="${k}" aria-pressed="${d.mood===k}"><i style="background:${c}"></i>${n}</button>`).join('')}</div>
      <textarea id="jtext" rows="3" ${this.mic?'readonly':''} aria-label="Your page" placeholder="Start anywhere. Watch the page as you write: try a walk by the river, or tea with Mum.">${esc(d.text)}</textarea>
      ${d.q?`<p class="wonder"><b>Zuri wonders</b> ${esc(d.q)}</p>${d.answering?`<textarea id="janswer" rows="2" aria-label="Your answer">${esc(d.answer)}</textarea>`:`<div class="row">${b('answer','Answer it')}${b('notNow','Not now')}</div>`}`:''}
      <div class="row">${b('mic',this.mic?'Listening · stop':'Speak',{i:'mic'})}${b('done','Keep this page',{go:1,i:'check'})}</div>`;}
    if(v==='book'){if(s.empty)return`<h2>Your first page is waiting</h2><p>Write or speak, and watch it stand up off the paper.</p><div class="row">${b('write','Write',{go:1,i:'pen'})}${b('speak','Speak',{i:'mic'})}</div>`;
      const m=moodOf(s.mood);return`<div class="jhead">${arrow('newer','left','Newer page',this.idx===0)}<span class="grow center"><h2>${esc(s.title)}</h2><small>${m?`<i class="md" style="background:${m[2]}"></i>${m[1]} · `:''}${fmt(s.date,{weekday:'short',day:'numeric',month:'short',year:s.date.slice(0,4)===TODAY.slice(0,4)?undefined:'numeric'})} · page ${s.no} of ${l.length}</small></span>${arrow('older','right','Older page',this.idx>=l.length-1)}</div>
        ${s.sealed?`<p class="jtext">Sealed until ${fmt(s.sealed.sealed.until,{day:'numeric',month:'long',year:'numeric'})}.</p>`:this.keptId===s.id?'<p class="jtext">Closed and kept, just for you.</p>':''}
        <div class="row">${s.sealed?b('read','See the envelope',{go:1,i:'lock'}):b('inside','Step inside',{go:1,i:'sky'})+b('read','Read',{i:'book'})}${b('write','',{i:'pen',a:'Write a new page'})}${b('speak','',{i:'mic',a:'Speak a new page'})}</div>
        <div class="jtools">${[['contents','Contents'],['shuffle','Shuffle a memory'],['ask','Ask'],['helpers','Helpers']].map(([a,n])=>`<button data-j="${a}">${n}</button>`).join('')}</div>`;}
    if(v==='inside')return`<div class="jhead"><span class="grow"><h2>${esc(s.title)}</h2><small>${fmt(s.date)} · tap what you see</small></span></div><p class="jtext">${esc(excerpt(s.text,110))||'A quiet page.'}</p><div class="row">${b('back','Back to the book',{go:1,i:'book'})}${b('read','Read',{})}</div>`;
    if(v==='days'){const n=this.list().filter(p=>p.d.startsWith(this.month)),year=this.list().find(p=>p.d.slice(5)===TODAY.slice(5)&&p.d<TODAY.slice(0,4));
      return`<div class="jhead">${arrow('month','left','Previous month')}<span class="grow center"><h2>${fmt(this.month+'-01',{month:'long',year:'numeric'})}</h2><small>${new Set(n.map(p=>p.d)).size} days written · a flower for each</small></span><button class="arrow" data-j="month" data-x="1" aria-label="Next month" ${this.month>=TODAY.slice(0,7)?'disabled':''}>${icon('right')}</button></div>
      <div class="legend">${MOODS.map(([k,l2,c])=>`<span><i class="md" style="background:${c}"></i>${l2}</span>`).join('')}</div>${year?`<div class="row">${b('jump','On this day, a year ago',{x:year.id,i:'journal'})}</div>`:''}`;}
    if(v==='line'){const n=this.photos().length;return`<h2>Your photo line</h2><p>${n?'Tap a picture to turn the book to its day.':'Photos and doodles you add to pages are pegged up here.'}</p><div class="row">${b('addPhoto','Add to a page',{go:1,i:'plus'})}</div>`;}
    return`<h2>Your shelf</h2><p>One book a year, and books for one thing. Tap a spine to open it.</p><div class="row">${b('bind','Bind a new book',{go:1,i:'plus'})}${b('search','Search',{i:'search'})}</div>`;},
  head(){const v=this.view,s=this.spread();return[this.book?DATA.books.find(b=>b.id===this.book)?.name||'Journal':'Journal',this.write?'writing today’s page':({book:this.list().length===1?'one page that stands up':`${this.list().length} pages that stand up`,inside:'you’re inside this day',days:'the meadow of days',line:'moments, pegged up',shelf:'every book you’ve kept'})[v]];},
  act(a,x){const s=this.spread();
    if(a==='older')this.turnTo(this.idx+1);else if(a==='newer')this.turnTo(this.idx-1);
    else if(a==='shuffle'){const l=this.list().filter(p=>!p.hide);if(l.length>1){let i=this.idx;while(i===this.idx)i=this.list().indexOf(l[Math.floor(Math.random()*l.length)]);this.turnTo(i);toast('A memory');}}
    else if(a==='inside')this.go('inside');else if(a==='back')this.go('book');
    else if(a==='read')UI.go('page',{id:s.id},{from:project([0,1,0])});
    else if(a==='contents')UI.go('contents',{book:this.book});else if(a==='ask'){if(DATA.helpers.ask)UI.go('ask',{});else toast('Ask is switched off in Helpers');}
    else if(a==='helpers')UI.go('helpers',{});else if(a==='search')UI.go('search',{});else if(a==='bind')UI.go('shelf',{});
    else if(a==='write')this.startWrite(false);else if(a==='speak')this.startWrite(true);
    else if(a==='cancel'){this.stopMic();this.write=null;this.mood();paint();if(DATA.draft?.text)toast('Draft kept');}
    else if(a==='mood'){this.write.mood=this.write.mood===x?null:x;this.typed();this.mood();paint();}
    else if(a==='mic'){if(this.mic){this.stopMic();paint();}else this.startMic();}
    else if(a==='answer'){this.write.answering=true;paint();$('janswer')?.focus();}else if(a==='notNow'){this.declined=true;this.write.q=null;paint();}
    else if(a==='done')this.finishWrite();
    else if(a==='month'){const[y,m]=this.month.split('-').map(Number),d=new Date(y,m-1+(+x||-1),1),k=`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}`;if(k<=TODAY.slice(0,7)){this.month=k;paint();}}
    else if(a==='jump')this.turnToPage(x);
    else if(a==='addPhoto'){const p=this.list().find(p=>!sealedNow(p));if(p){UI.go('page',{id:p.id});DO.addSheet();}else this.startWrite(false);}},
  bind(panel){panel.querySelectorAll('[data-j]').forEach(e=>e.onclick=()=>this.act(e.dataset.j,e.dataset.x));
    const t=panel.querySelector('#jtext'),an=panel.querySelector('#janswer');if(t)t.oninput=()=>{this.write.text=t.value;this.typed();};if(an)an.oninput=()=>{this.write.answer=an.value;};},
  /* a screen closed: the data may have changed */
  refresh(){if(!this.list()[this.idx])this.idx=0;this.mood();paint();},

  /* ---------- time passing ---------- */
  update(dt){this.open.t=this.view!=='book'||T-this.openT>.35?1:0;this.open.step(dt);
    if(this.mic&&this.write)this.hear(this.write,this.base);
    const tn=this.turn;if(tn){tn.t+=dt/.95;if(tn.t>=.5&&!tn.done){tn.done=true;this.idx=tn.to;this.said={};this.mood();paint();}if(tn.t>=1)this.turn=null;}
    const s=this.spread(),motifs=this.motifs(s),folded=this.view==='book'&&(tn&&tn.t<.6||this.open.x<.55);
    motifs.forEach((m,i)=>{const k=this.spring(s.id+m.mo.id);k.t=folded?0:1;if(!folded&&this.view==='book'&&k.x<.02&&!REDUCED){k.wait=(k.wait??i*.11)-dt;if(k.wait>0)return;}k.step(dt);if(REDUCED){k.x=k.t;}});
    const h=zuri.hop;if(h){h.t+=dt;if(h.t>0){const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=h.to[1]+sin(k*PI)*.55;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;zuri.sprout.v+=4;}}}
    if(!REDUCED&&(this.view==='book'||this.view==='inside')){const wide=this.view==='inside',w=motifs.find(m=>m.mo.weather)?.mo.weather;
      if(w&&!folded&&rnd()<dt*(wide?45:16))parts.push({p:[rnd(-1,1)*(wide?5:2.1),wide?rnd(3,5):rnd(2.4,3),rnd(-1,1)*(wide?4:1.2)-(wide?1:0)],v:[0,w==='snow'?-.6:-3.2,0],g:0,life:w==='snow'?3.5:1,age:0,c:hex(w==='snow'?'#ffffff':'#a9d4ff'),s:w==='snow'?.09:.07,k:1});
      if(wide&&!w&&rnd()<dt*5)parts.push({p:[rnd(-4,4),rnd(.2,2),rnd(-4,2)],v:[rnd(-.1,.1),rnd(.05,.2),0],g:0,life:3,age:0,c:hex(timeName==='day'?'#fff3b0':'#ffd45e'),s:.09,k:1});}},

  /* ---------- drawing ---------- */
  backdrop(s){const k=this.sky(s),photo=s.page?.media.find(m=>(m.k==='photo'||m.k==='doodle')&&m.src),ready=photo?picOf(photo.src):null;
    return[`bd|${s.id}|${s.title}|${s.text.slice(0,160)}|${k}|${s.mood}|${s.no}|${!!ready}|${s.page?.stickers.join()||''}`,(c,W,H)=>{const[a,b,h]=SKIES[k],g=c.createLinearGradient(0,0,0,H);g.addColorStop(0,a);g.addColorStop(.6,b);g.addColorStop(1,h);c.fillStyle=g;c.fillRect(0,0,W,H);
      if(k==='night'){c.fillStyle='#fff';for(let i=0;i<60;i++){c.globalAlpha=.3+(i%5)*.14;c.beginPath();c.arc((i*137)%W,(i*71)%(H*.65),1+(i%3)*.7,0,7);c.fill();}c.globalAlpha=1;}
      c.fillStyle=k==='night'?'#f4efd0':k==='dusk'?'#ffd590':'#fff3b8';c.beginPath();c.arc(W*.9,H*.11,W*.034,0,7);c.fill();
      const tone=k==='night'?['#2b3566','#1f2a50']:k==='dusk'?['#8a5f8f','#5f4a72']:['#a5cf8e','#7db46c'];[[.72,.13,1.7,0],[.84,.1,2.9,2]].forEach(([y,amp,f,ph],i)=>{c.fillStyle=tone[i];c.beginPath();c.moveTo(0,H);for(let x=0;x<=W;x+=8)c.lineTo(x,H*y-Math.sin(x/W*f*Math.PI+ph+hash(s.id)%7)*H*amp);c.lineTo(W,H);c.fill();});
      c.textAlign='center';c.fillStyle=k==='day'?'#233a3f':'#fdf6e4';c.font='500 26px Inter,sans-serif';c.fillText(fmt(s.date).toUpperCase(),W/2,44);
      c.font='600 54px Fraunces,Georgia,serif';const tl=wrapText(c,s.title,W-60,2);tl.forEach((t,i)=>c.fillText(t,W/2,102+i*56));
      const words_=s.sealed?'It will wait for you.':s.text||(s.draft?'Your words will land here, and the page will grow.':'');c.font='700 36px Caveat,cursive';const y0=106+tl.length*54;wrapText(c,words_,W-(ready?270:180),s.sealed?2:tl.length>1?2:3).forEach((t,i)=>c.fillText(t,W/2+(ready?100:0),(s.sealed?y0+232:y0)+i*38));
      if(s.sealed){c.fillStyle='#a63f2c';c.beginPath();c.arc(W/2,H*.62,52,0,7);c.fill();c.strokeStyle='#f6d6c8';c.lineWidth=7;c.strokeRect(W/2-20,H*.62-4,40,30);c.beginPath();c.arc(W/2,H*.62-6,14,Math.PI,0);c.stroke();}
      if(ready){const w=170,hh=w*ready.naturalHeight/ready.naturalWidth;c.save();c.translate(120,H*.5);c.rotate(-.09);c.fillStyle='#fff';c.fillRect(-w/2-10,-hh/2-10,w+20,hh+46);c.drawImage(ready,-w/2,-hh/2,w,hh);c.restore();}
      (s.page?.stickers||[]).slice(0,6).forEach((st,i)=>{const x=W-44-i*58,y=H*.9;c.fillStyle='#fffdf6';c.beginPath();c.arc(x,y,26,0,7);c.fill();c.fillStyle={sun:'#f4b63a',leaf:'#5aa862',heart:'#de6456',rain:'#4f78b8',star:'#f0bf3f',cup:'#b97a4f'}[st];c.beginPath();c.arc(x,y,13,0,7);c.fill();});}];},
  popups(s,inside){this.anchors=[];const motifs=this.motifs(s),slots=inside?WORLD_SLOTS:FLOOR_SLOTS;let slot=0,high=0;
    motifs.forEach(m=>{const k=this.spring(s.id+m.mo.id),kx=k.x;let x,z,sc;if(m.mo.flat){[x,z,sc]=inside?[0,-1.6,2.1]:[.05,.22,1.05];}else{const q=!inside&&m.mo.sky&&high<2?SKY_SLOTS[high++]:slots[slot++%slots.length];x=q[0];z=q[1];sc=inside?(m.mo.sky?1.9:1.65):q[2];}
      const poke=this.said.id===m.mo.id?max(0,1-(T-this.said.at)*2)*sin((T-this.said.at)*22)*.12:0,y=inside?JMEMORY.ground.h(x,z):.07;
      this.anchors.push({id:m.mo.id,name:m.mo.name,line:m.line,p:[x,y+(m.mo.flat?.1:m.mo.sky?1.3*sc:.55*sc),z],foot:[x,y,z]});if(kx<.02)return;
      const base=m.mo.flat||inside?M(null,x,y,z,0,0,poke,sc*(m.mo.flat?kx:1),sc*max(.02,inside?kx:1),sc*(m.mo.flat?kx:1)):M(null,x,y,z,-(1-min(1.15,kx))*PI/2,0,poke,sc,sc,sc);m.mo.build(base);});},
  draw(){const v=this.view,s=this.spread(),land=v==='inside'?JMEMORY:JSTAGE,g=ground(land);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(land),I());clouds();
    const zm=()=>{if(pass!=='glass')drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,v==='inside'?.95:v==='days'?.42:.55));};
    if(v==='inside'){birds();butterfly(-2,1.4,.5,0,'#ffb13c');butterfly(2.2,1.7,-1,1,'#8fb4ff');this.popups(s,true);zm();return;}
    if(v==='days'){this.meadow();zm();return;}
    if(v==='line'){this.photoLine();zm();return;}
    if(v==='shelf'){this.shelf();zm();return;}
    this.drawBook(s);zm();},
  blanket(w,d,z=.3){D(BOX,M(null,0,-.135,z,0,0,0,w,.02,d),'#f2e6cc',{rim:.04});for(let k=-3;k<=3;k++){D(BOX,M(null,k*w/3.4,-.112,z,0,0,0,.09,.004,d),'#e2857a',{noCast:true,rim:0});D(BOX,M(null,0,-.108,z+k*d/3.4,0,0,0,w,.004,.09),'#e8a08f',{noCast:true,rim:0});}},
  drawBook(s){const o=this.open.x,[c1,c2]=COVERS[this.book?DATA.books.find(b=>b.id===this.book)?.cover??0:DATA.cover],tn=this.turn,up=95*PI/180;this.blanket(3.1,2.6);
    const hinge=(a,y=0)=>M(null,0,.02+y,-1.45,-a,0,0),lift=lerp(.13,-.02,min(o,1));
    // the covers and the pages still to be read
    D(BOX,M(null,0,-.055,.3,0,0,0,2.42,.04,1.86),c2,{gloss:.35});const thick=clamp(this.list().length,3,14);for(let i=0;i<4;i++)D(BOX,M(null,0,-.012+i*.014,.3,0,0,0,2.3-i*.004,.006,1.77+(i%2)*.012),i%2?'#e9dfc8':'#f6efdd');
    D(BOX,M(null,0,.052,.3,0,0,0,2.27,.012,1.73),'#fbf6ea',{rim:.04});
    const back=hinge(min(o,1)*up,lift);D(BOX,M(back,0,.035,1.89,0,0,0,2.42,.035,1.97),c2,{gloss:.35});D(BOX,M(back,0,-.02,1.88,0,0,0,2.27,.018,1.91),'#fbf6ea',{rim:.04});
    D(BOX,M(null,1.55,.06,2.12,.5,0,0,.11,.012,.3),'#c8553d');for(const x of[-2.3,2.3])D(CYL,M(null,x,.04,-1.45,0,0,PI/2,.05,.1,.05),'#d9b66a',{gloss:1});
    if(o>.6){const[key,paint]=this.backdrop(s);picture(M(back,0,-.045,1.88,PI/2,0,0),key,4.34,3.6,paint,{px:[640,530],em:.7});}
    else picture(M(back,0,.075,1.75,-PI/2,0,0),'cvr|'+c1+DATA.owner,3.6,2.9,(c,W,H)=>{c.strokeStyle='#d9b66a';c.lineWidth=8;c.strokeRect(14,14,W-28,H-28);c.fillStyle='#d9b66a';c.textAlign='center';c.font='600 100px Fraunces,Georgia,serif';c.fillText('Journal',W/2,H*.45);c.font='500 44px Caveat,cursive';c.fillText(DATA.owner||'yours',W/2,H*.66);},{px:[600,484],em:.4});
    for(let i=0;i<6;i++)D(BOX,M(null,0,.066,.15+i*.3,0,0,0,1.95,.001,.008),'#cdd6e6',{noCast:true,rim:0});
    // a page in the middle of turning curls as it goes
    if(tn){const e=ease(clamp(tn.t,0,1)),a=(tn.dir>0?e:1-e)*up,curl=sin(e*PI)*.13*tn.dir;let seg=hinge(a,.06+sin(e*PI)*.05);for(let i=0;i<6;i++){seg=M(seg,0,0,0,i?curl:0,0,0);D(BOX,M(seg,0,0,.29,0,0,0,2.26,.007,.3),'#fffaf0',{em:.14});D(BOX,M(seg,0,.011,.29,0,0,0,1.9,.002,.01),'#cfc6b4',{noCast:true});seg=M(seg,0,0,.575);}}
    if(o>.5)this.popups(s,false);
    for(const[x,z]of[[-2.95,1.5],[3,-.9]])stampMesh(proto('jw-posy',()=>border(0,0,.4,.4,9,['daisy','gold','lavender'])),M(null,x,-.1,z));butterfly(-2.6,1.6,.5,0,'#ffb13c');butterfly(2.6,2.3,-.8,1,'#8fb4ff');},
  days(){const[y,m]=this.month.split('-').map(Number),first=(new Date(y,m-1,1).getDay()+6)%7,n=new Date(y,m,0).getDate();return Array.from({length:n},(_,i)=>{const c=first+i,row=Math.floor(c/7),rows=Math.ceil((first+n)/7);return{d:i+1,k:`${this.month}-${String(i+1).padStart(2,'0')}`,x:(c%7-3)*.66,z:(row-(rows-1)/2)*.74};});},
  meadow(){const by={};this.list().forEach(p=>by[p.d]||=p);['M','T','W','T','F','S','S'].forEach((l,i)=>picture(M(null,(i-3)*.66,.0,-2.45,-PI/2,0,0),'wd'+l+i,.4,.4,(c,W,H)=>{c.fillStyle='#6b5230';c.font='700 80px Outfit,sans-serif';c.textAlign='center';c.fillText(l,W/2,90);},{px:[128,128]}));
    for(const q of this.days()){const p=by[q.k],today=q.k===TODAY,future=q.k>TODAY,col=p&&(moodOf(p.mood)?.[2]||'#b9a98a');D(CYL,M(null,q.x,-.09,q.z,0,0,0,.31,.06,.31),today?'#ffd15c':future?'#c9b291':'#efe6d2',{rim:.2,em:today?.35:0});
      picture(M(null,q.x,-.026,q.z+(p?.19:.02),-PI/2,0,0),'dn'+q.d,.34,.24,(c,W,H)=>{c.fillStyle='#5a4a30';c.font='700 74px Outfit,sans-serif';c.textAlign='center';c.fillText(q.d,W/2,74);},{px:[128,90],em:.2});
      if(p){const sway=REDUCED?0:sin(T*1.5+q.d)*.015,top=[q.x+sway,.07,q.z-.09];for(let i=0;i<6;i++){const a=i/6*TAU+q.d;BALL(null,top[0]+cos(a)*.11,top[1],top[2]+sin(a)*.11,.09,.04,.09,col,{em:.3,rim:.5});}BALL(null,top[0],top[1]+.04,top[2],.07,.06,.07,'#ffe27a',{em:.45});if(sealedNow(p))BALL(null,top[0],top[1]+.16,top[2],.08,.08,.08,'#a63f2c',{gloss:1});}}
    butterfly(-2,1,1.5,0,'#ffb13c');butterfly(2.2,1.2,-1,1,'#c99bff');},
  photos(){return this.list().filter(p=>!sealedNow(p)).flatMap(p=>p.media.filter(m=>m.k==='photo'||m.k==='doodle').map(m=>({p,m}))).slice(0,6);},
  linePlaces(){const all=[...this.photos(),...this.list().filter(sealedNow).map(p=>({p,sealed:true}))].slice(0,9);return all.map((q,i)=>{const row=Math.floor(i/3),col=i%3,x=(col-1)*1.42,y=2.75-row*1.25-.14*(col===1);return{...q,x,y,z:-.2+row*.45};});},
  photoLine(){const rows=max(2,Math.ceil(this.linePlaces().length/3));this.blanket(2.9,1.6,.8);for(let row=0;row<rows;row++){const y=3.45-row*1.25,z=-.2+row*.45;for(const s of[-1,1]){post_(null,s*2.35,z,y+.1,.05,'#70492c');D(DOT,M(null,s*2.35,y+.12,z,0,0,0,.1),'#d9a441',{gloss:1});}let prev=[-2.35,y,z];for(let i=1;i<=12;i++){const x=-2.35+i*4.7/12,p=[x,y-sin(i/12*PI)*.16,z];rod(null,prev,p,.01,'#e9dcc0');prev=p;}}
    this.linePlaces().forEach((q,i)=>{const sw_=REDUCED?0:sin(T*1.3+i*1.7)*.05,m=M(null,q.x,q.y+.6,q.z,0,0,sw_);D(BOX,M(m,0,-.02,0,0,0,0,.05,.09,.04),'#c9a06a');D(BOX,M(m,0,-.55,0,0,0,0,.55,.52,.02),q.sealed?'#efe4cc':'#ffffff',{em:.15});
      if(q.sealed){D(SPH,M(m,0,-.55,.04,0,0,0,.16,.16,.05),'#a63f2c',{gloss:.6,em:.2});return;}const src=q.m.src,im=src&&picOf(src);picture(M(m,0,-.5,.025),`ph|${q.p.id}|${q.m.cap}|${src?src.length:0}|${!!im}`,.96,.82,(c,W,H)=>{if(im){const k=max(W/im.naturalWidth,H/im.naturalHeight);c.drawImage(im,(W-im.naturalWidth*k)/2,(H-im.naturalHeight*k)/2,im.naturalWidth*k,im.naturalHeight*k);}else{const g=c.createLinearGradient(0,0,0,H),v=abs(hash(q.m.cap||q.p.id))%3;g.addColorStop(0,['#bfe0f2','#f6c9a8','#c9c6f0'][v]);g.addColorStop(1,['#f6e2b4','#fbe7c6','#f3dfea'][v]);c.fillStyle=g;c.fillRect(0,0,W,H);c.fillStyle=['#8fba74','#c98a5a','#7f9fc4'][v];c.beginPath();c.ellipse(W*(.3+v*.2),H,W*.7,H*(.3+v*.08),0,0,7);c.fill();c.fillStyle='#ffd15c';c.beginPath();c.arc(W*.74,H*.28,22,0,7);c.fill();}},{px:[256,220],em:.4});
      picture(M(m,0,-1.0,.025),`cap|${q.p.id}|${q.m.cap}`,.96,.17,(c,W,H)=>{c.fillStyle='#4a4038';c.font='500 36px Caveat,cursive';c.textAlign='center';c.fillText(q.m.cap||fmt(q.p.d,{day:'numeric',month:'short'}),W/2,34);},{px:[256,46]});});
    butterfly(-2.6,1.4,1,3,'#ff8fc4');butterfly(2.6,2.4,.5,1,'#ffb13c');},
  spines(){const years=[...new Set(DATA.pages.map(p=>p.d.slice(0,4)))].sort().slice(-5),ys=years.map((y,i)=>({label:y,cover:y===TODAY.slice(0,4)?DATA.cover:(i+4)%5,book:null,year:y,n:DATA.pages.filter(p=>p.d.startsWith(y)&&!p.book).length})),bs=DATA.books.slice(0,6).map(b=>({label:b.name,cover:b.cover,book:b.id,n:DATA.pages.filter(p=>p.book===b.id).length}));
    return[...ys.map((b,i)=>({...b,x:(i-(ys.length-1)/2)*.62,y:1.72})),...bs.map((b,i)=>({...b,x:(i-(bs.length-1)/2)*.62,y:.16}))];},
  shelf(){this.blanket(2.9,1.7,.4);for(const y of[.04,1.6,3.24])D(BOX,M(null,0,y,-.3,0,0,0,2.2,.08,.52),'#9d6a42',{gloss:.3});for(const x of[-2.2,2.2])D(BOX,M(null,x,1.6,-.3,0,0,0,.09,1.72,.54),'#8a5a36',{gloss:.3});D(BOX,M(null,0,1.6,-.82,0,0,0,2.2,1.72,.04),'#6e4a33');
    for(const b of this.spines()){const[c1,c2]=COVERS[b.cover],h=1.18+(hash(b.label)%3+3)%3*.06,m=M(null,b.x,b.y+(this.said.id==='b'+b.label?max(0,.4-(T-this.said.at))*.4:0),-.18);D(BOX,M(m,0,h/2,0,0,0,0,.25,h/2,.36),c1,{gloss:.3,rim:.3});D(BOX,M(m,0,h-.03,.005,0,0,0,.21,.035,.34),'#f4ecd8');for(const k of[.12,.86])D(BOX,M(m,0,h*k,.365,0,0,0,.25,.018,.008),'#d9b66a',{gloss:1});
      picture(M(m,0,h*.49,.372),`sp|${b.label}|${b.cover}`,.44,h*.66,(c,W,H)=>{c.translate(W/2,H/2);c.rotate(Math.PI/2);c.fillStyle='#f3dfae';c.font='600 62px Fraunces,Georgia,serif';c.textAlign='center';c.fillText(b.label,0,20,H-20);},{px:[128,Math.round(128*h*.66/.44)],em:.4});}
    D(POT,M(null,1.65,3.32,-.3,0,0,0,.5),'#c9744f');stampMesh(proto('jw-pot',()=>canopy(0,0,0,.3,['#4a9446','#5ca94c'],30,.8,.09)),M(null,1.65,3.9,-.3));D(BOX,M(null,-1.3,3.42,-.3,0,.2,0,.4,.1,.3),'#4f7fb8');D(SPH,M(null,-1.3,3.66,-.3,0,0,0,.16),'#ffe39a',{em:.6+env.night*.4});butterfly(2.4,1.4,.9,0,'#ffb13c');},

  /* ---------- touch ---------- */
  tap(x,y){const near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;},v=this.view;
    if(near([zuri.x,zuri.y+.4,zuri.z],30)){zuri.sq.v+=7;zuri.wave=1.6;say(['Turn a page with me.','Every day is in here somewhere.','That tickles!'][Math.floor(Math.random()*3)],[zuri.x,zuri.y+1,zuri.z],2.2);beep(700,.2);return;}
    if(v==='days'){const by={};this.list().forEach(p=>by[p.d]||=p);let best=null,bd=28;for(const q of this.days()){const s=project([q.x,.15,q.z]);if(s){const d=hyp(s[0]-x,s[1]-y);if(d<bd){bd=d;best=q;}}}
      if(!best)return;if(by[best.k])return this.turnToPage(by[best.k].id);if(best.k===TODAY)return this.startWrite(false);toast(best.k>TODAY?'Not here yet':'No page that day');return;}
    if(v==='line'){for(const q of this.linePlaces())if(near([q.x,q.y,q.z],52))return q.sealed?UI.go('page',{id:q.p.id}):this.turnToPage(q.p.id);return;}
    if(v==='shelf'){for(const b of this.spines())if(near([b.x,b.y+.6,.2],30)||near([b.x,b.y+1,.2],28)||near([b.x,b.y+.2,.2],28)){this.said={id:'b'+b.label,at:T};beep(440,.2);
        this.book=b.book;this.idx=b.year&&b.year!==TODAY.slice(0,4)?max(0,this.list().findIndex(p=>p.d.startsWith(b.year))):0;setTimeout(()=>this.go('book'),REDUCED?0:260);return;}return;}
    let hit=null,hd=62;for(const a of this.anchors){const s=project(a.p);if(s){const d=hyp(s[0]-x,s[1]-y);if(d<hd){hd=d;hit=a;}}}
    if(hit){this.said={id:hit.id,at:T};say(hit.line?'“'+excerpt(hit.line,80)+'”':hit.name,[hit.p[0],hit.p[1]+(v==='inside'?1.1:.7),hit.p[2]],3.4);puff(hit.p,14,{spread:1,up:1.4,g:-1,life:.9,c:'#fff3b0',s:.16,k:2});beep(520+hit.p[0]*60,.25,.06,0,'triangle');
      const to=[hit.foot[0]*.55,v==='inside'?0:.07,min(v==='inside'?1.2:1.15,hit.foot[2]+(v==='inside'?1.4:.75))];zuri.hop={from:[zuri.x,zuri.y,zuri.z],to,t:-.05,d:.5};zuri.face=Math.atan2(hit.foot[0]-to[0],hit.foot[2]-to[2])*.4;}}
};
const mushroomAt=(x,y,z)=>{D(CYL,M(null,x,y,z,0,0,0,.06,.2,.06),'#f4ecd8');D(SPH,M(null,x,y+.22,z,0,0,0,.17,.1,.17),'#d9534a',{gloss:.6});};
UI.onClose=()=>{if(scene==='jw')JW.refresh();else if(scene==='town')paint();};
