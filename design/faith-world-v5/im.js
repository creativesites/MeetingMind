'use strict';
/* v5: worlds you go into. Plans, Bible study, Create and Pray With Me each get a whole place, with one sheet of real
   paper at the bottom that holds the words and the controls. The sheet can be put away to look around.
   A world is {id, title(), sub(), card(), key(), act:{name(x,button)}, tick(dt), cam(), env(), enter(o), leave(),
   turn(d), field(name,value)}. Its scenery is an ordinary place in PLACES. */
const IMW={},IM={id:null,was:null,min:false,look:0,lookY:0,zoom:1,k:'',
  get w(){return IMW[this.id];},
  btn:(a,l,o={})=>`<button class="wb ${o.k||''}${o.on?' on':''}" data-i="${a}" data-x="${esc(o.x??'')}"${o.a?` aria-label="${esc(o.a)}"`:''}${o.on!=null?` aria-pressed="${!!o.on}"`:''}>${o.i?icon(o.i):''}${l?`<span>${l}</span>`:''}</button>`,
  open(id,o={}){const from=scene==='town'&&here&&!IMW[here]&&here!=='walk'?here:this.was||'morning';const back=o.from||(here==='walk'?{walk:Math.round(WK.u)}:IMW[here]&&here!==id&&scene==='town'?{im:here}:null);if(here==='walk'&&scene==='town')closeWalk();
    wipe(()=>{if(this.id)this.shut();this.was=from;this.back_=back;this.id=id;this.min=false;this.look=this.lookY=0;this.zoom=1;this.k='';const e=$('im');e.hidden=false;e.dataset.world=id;stage.classList.add('immersed');UI.origin=null;this.w.enter?.(o);show(id);this.w.shown?.(o);
      e.innerHTML=`<div class="wtop"><button class="wi" data-i="_close" aria-label="Leave">${icon('back')}</button><div class="imt"><b></b><small></small></div><span class="imr"></span></div><div id="im-play" hidden></div><div id="im-pop" hidden></div><div id="im-mid" aria-live="polite"></div><div id="im-sheet"><button id="im-grab" data-i="_min"><i></i></button><div id="im-card" tabindex="-1"></div></div>`;
      this.paint();const c=this.w.cam();snapCam({tx:c.tx||0,ty:c.ty,tz:c.tz||0,dist:c.dist,pitch:c.pitch,yaw:c.yaw||0,fov:.96,shift:.4});if(!REDUCED&&!window.__world?.manual){cam.dist.x=c.dist+8;cam.pitch.x=c.pitch+.25;}try{history.replaceState(history.state,'','#'+id);}catch(e){}});},
  shut(){RD.stop();this.w?.leave?.();$('im').hidden=true;$('im').innerHTML='';stage.classList.remove('immersed');this.id=null;},
  close(){if(this.w?.back?.()===true)return;const b=this.back_,to=this.was||'morning';this.back_=null;if(b?.im)return this.open(b.im,{again:true,from:null});if(b?.walk!=null)return enterWalk(b.walk);wipe(()=>{this.shut();try{history.replaceState(history.state,'','#'+to);}catch(e){}show(to);});},
  paint(){const w=this.w,e=$('im-card');if(!w||!e)return;const k=w.key?.()||'',same=k===this.k,y=e.scrollTop,a=document.activeElement,f=same&&e.contains(a)&&a.dataset.i?`[data-i="${a.dataset.i}"][data-x="${CSS.escape(a.dataset.x||'')}"]`:null;this.k=k;
    if(!same){RD.stop();const s=$('im-sheet');if(!REDUCED&&!window.__world?.manual)s.animate([{transform:'translateY(26px)',opacity:.4},{transform:'none',opacity:1}],{duration:320,easing:'cubic-bezier(.2,.8,.3,1)'});this.min=false;$('im-pop').hidden=true;}
    e.innerHTML=w.card();e.scrollTop=same?y:0;if(f)e.querySelector(f)?.focus({preventScroll:true});$('im').dataset.key=k.split(' ')[0];
    const t=$('im').querySelector('.imt');t.children[0].textContent=w.title();const s=w.sub?.()||'';t.children[1].textContent=s;t.children[1].hidden=!s;$('im').querySelector('.imr').innerHTML=w.tools?.()||'';
    $('im').classList.toggle('min',this.min);$('im-grab').setAttribute('aria-label',this.min?'Show the page':'Put the page away and look around');$('im-sheet').classList.toggle('tall',!!w.tall?.());$('im-mid').innerHTML=w.mid?.()||'';w.bound?.();},
  refresh(html){const e=$('im-card');if(e)e.innerHTML=html;},
  /* the page leaves this much of the world to see */
  tick(dt){const w=this.w;if(!w)return;w.tick?.(dt);RD.tick(dt);const s=$('im-sheet'),H=stage.clientHeight||780,q=(s?.offsetHeight||300)/H,top=100/H,room=max(.2,1-q-top),c=w.cam();
    for(const k of['tx','ty','tz'])cam[k].t=c[k]||0;cam.dist.t=c.dist*clamp(.42/room,.92,1.5)*this.zoom;cam.pitch.t=clamp(c.pitch+this.lookY,.05,1.2);cam.yaw.t=(c.yaw||0)+this.look;if(!down){this.look=lerp(this.look,0,min(1,dt*(this.min?.15:.9)));this.lookY=lerp(this.lookY,0,min(1,dt*(this.min?.15:.9)));}cam.shift.t=clamp(1-(top+1-q)+(c.shift||0),-.1,.66);},
  pop(k,h){const e=$('im-pop');if(!e.hidden&&e.dataset.k===k){e.hidden=true;return;}e.dataset.k=k;e.innerHTML=h;e.hidden=false;}};
const words_=(t,g='')=>String(t).split(/\s+/).filter(Boolean).map(w=>`<i>${esc(w)}</i>`).join(' ');
const copy_=t=>navigator.clipboard?.writeText(t).then(()=>UI.toast('Copied'),()=>UI.toast('Copying is blocked in this preview'));

/* ---------- read to me ----------
   Reads whatever is marked .say on the page, a piece at a time, and lights each word as it is said. It uses the
   phone's own voice here; the app has its own voices. With no voice it keeps the same pace in silence. */
const RD={p:null,rate:1,voice:null,
  start(o={}){const els=[...document.querySelectorAll('#im .say')].filter(e=>e.querySelector('i'));if(!els.length)return;this.stop();let i=o.from!=null?els.findIndex(e=>+e.dataset.v===o.from):0;if(i<0)i=0;this.p={els,i:i-1,w:0,t:0,words:[],paused:false,on:o.on,done:o.done,name:o.name||'Reading to you'};const b=$('im-play');b.hidden=false;this.bar();this.next();},
  bar(){const b=$('im-play'),p=this.p;if(!b||!p)return;b.innerHTML=`<button class="wi" data-i="_rback" aria-label="Back a verse">${icon('left')}</button><button class="wi go" data-i="_rpause" aria-label="${p.paused?'Play':'Pause'}">${icon(p.paused?'play':'pause')}</button><button class="wi" data-i="_rnext" aria-label="Next verse">${icon('right')}</button><b>${esc(p.name)}</b><button class="wb" data-i="_rrate" aria-label="Speed ${this.rate}">${this.rate}×</button><button class="wi" data-i="_rstop" aria-label="Stop">${icon('close')}</button>`;},
  next(d=1){const p=this.p;if(!p)return;p.i=max(0,p.i+d);const e=p.els[p.i];if(!e?.isConnected){const f=p.done;this.stop();f?.();return;}p.words=[...e.querySelectorAll('i')];p.w=0;p.t=-.25;p.wait=false;p.heard=false;p.on?.(+e.dataset.v||p.i,p.i,e);this.mark();
    const c=$('im-card');if(c){const r=e.getBoundingClientRect(),q=c.getBoundingClientRect();if(r.bottom>q.bottom-40||r.top<q.top+20)c.scrollTo({top:c.scrollTop+r.top-q.top-46,behavior:REDUCED||window.__world?.manual?'auto':'smooth'});}
    if(window.speechSynthesis){speechSynthesis.cancel();const u=new SpeechSynthesisUtterance(p.words.map(w=>w.textContent).join(' '));u.rate=.94*this.rate;if(this.voice)u.voice=this.voice;const id=p.id=(p.id||0)+1,mine=()=>this.p===p&&p.id===id;u.onstart=()=>{if(mine())p.heard=true;};u.onboundary=ev=>{if(!mine())return;p.heard=true;p.w=min(p.words.length-1,u.text.slice(0,ev.charIndex).split(' ').length-1);p.t=0;this.mark();};u.onend=()=>{if(mine())this.next();};speechSynthesis.speak(u);}},
  tick(dt){const p=this.p;if(!p||p.paused)return;p.t+=dt;const w=p.words[p.w]?.textContent||'',need=(.17+w.length*.035+(/[.,;:?!”]$/.test(w)?.24:0))/this.rate;if(p.t>need){if(p.w<p.words.length-1){p.t=0;p.w++;this.mark();}else if(!p.heard)this.next();else if(p.t>6)this.next();}},
  mark(){document.querySelectorAll('#im i.now').forEach(e=>e.classList.remove('now'));this.p?.words[this.p.w]?.classList.add('now');},
  pause(){const p=this.p;if(!p)return;p.paused=!p.paused;if(window.speechSynthesis)p.paused?speechSynthesis.pause():speechSynthesis.resume();this.bar();},
  speed(){const r=[.8,1,1.25,1.5];this.rate=r[(r.indexOf(this.rate)+1)%r.length];this.bar();if(this.p&&!this.p.paused)this.next(0);},
  stop(){if(this.p)window.speechSynthesis?.cancel();this.p=null;document.querySelectorAll('#im i.now').forEach(e=>e.classList.remove('now'));const b=$('im-play');if(b){b.hidden=true;b.innerHTML='';}}};
const IMACT={_close:()=>IM.close(),_min(){IM.min=!IM.min;IM.paint();},_rpause:()=>RD.pause(),_rstop:()=>RD.stop(),_rnext:()=>RD.next(),_rback:()=>RD.next(-1),_rrate:()=>RD.speed(),_toast:x=>toastApp(x),_screen:x=>openScreen(x,IM.w.title()),_go:x=>IM.open(x)};
$('im').addEventListener('click',e=>{const b=e.target.closest('[data-i]');if(!b){if(!e.target.closest('#im-pop')&&$('im-pop'))$('im-pop').hidden=true;return;}const n=b.dataset.i;(IM.w?.act[n]||IMACT[n])?.(b.dataset.x,b);});
$('im').addEventListener('keydown',e=>{if((e.key==='Enter'||e.key===' ')&&e.target.matches('[role=button][data-i]')){e.preventDefault();e.target.click();}});
$('im').addEventListener('input',e=>{const f=e.target.dataset?.n;if(f)IM.w?.field?.(f,e.target.value,e.target);});
/* press and hold: a button marked data-hold fills while it is held, then acts */
const HOLD={k:0,b:null};
$('im').addEventListener('pointerdown',e=>{const b=e.target.closest('[data-hold]');if(!b)return;HOLD.b=b;HOLD.k=0;beep(392,.8,.04);});
for(const n of['pointerup','pointercancel'])addEventListener(n,()=>{if(HOLD.b){HOLD.b.style.setProperty('--h',0);HOLD.b=null;HOLD.k=0;IM.w?.held?.(0);}});
$('im').addEventListener('contextmenu',e=>{if(e.target.closest('[data-hold]'))e.preventDefault();});
$('im').addEventListener('click',e=>{const b=e.target.closest('[data-hold]');if(b&&e.detail===0)IM.w.act[b.dataset.hold]?.(b.dataset.x,b);});
function holdTick(dt){const b=HOLD.b;if(!b)return;if(!b.isConnected){HOLD.b=null;return;}HOLD.k=min(1,HOLD.k+dt/1.5);b.style.setProperty('--h',HOLD.k);IM.w?.held?.(HOLD.k);if(HOLD.k>=1){HOLD.b=null;HOLD.k=0;IM.w.act[b.dataset.hold]?.(b.dataset.x,b);}}
addEventListener('keydown',e=>{if(!IM.id||UI.stack.length||e.target.matches('textarea,input'))return;if(e.key==='Escape')IM.close();if(e.key==='ArrowRight'||e.key==='ArrowLeft')IM.w.turn?.(e.key==='ArrowRight'?1:-1);});

/* how the light changes: a mix of two hours, with a tint if the place has one */
function hour_(a,b,k,sky){const o=MIX(a,b,clamp(k,0,1));if(sky)for(const f in sky)if(f!=='k'&&o[f])o[f]=mix3(o[f],hex(sky[f]),sky.k);return o;}
/* one soft material: pieces built once and stamped where they are needed */
const stamp=(key,fn,x,y,z,ry=0,s=1)=>stampMesh(proto(key,fn),M(null,x,y,z,0,ry,0,s));
