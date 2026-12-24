'use strict';
/* Read here: a whole entry on a board that stands in the journal glade.
   It scrolls by button, drag or keys, plays by itself, can be read aloud, and the glade follows the
   paragraph you are on. Seeds, letters and stars use the same board. */
JW_VIEWS.push('read');
const RPACE=[['Slow',130],['Steady',180],['Quick',240]];
const RW=780,RPAD=58,RFS=37,RLH=57;
let TTS=null;const TTSP=Promise.resolve(window.claude?.use?.('tts')).then(t=>{TTS=t||null;t?.onLine(({line,id})=>READ.listening&&READ.goPara(id?+String(id).slice(1):line));return TTS;}).catch(()=>null);

/* ---------- what can be read ---------- */
const splitParas=t=>String(t||'').split(/\n\s*\n/).map(s=>s.trim()).filter(Boolean);
const minutes=words=>Math.max(1,Math.round(words/180));
function pageDoc(p){
  if(sealedNow(p))return{key:p.id,page:p,title:'A sealed page',kicker:'Sealed on '+fmt(p.sealed.on),mood:null,sealed:p.sealed,blocks:[{t:'p',text:`It opens on ${fmt(p.sealed.until,{day:'numeric',month:'long',year:'numeric'})}.`}]};
  const blocks=splitParas(p.text).map(text=>({t:'p',text})),photos=p.media.filter(m=>m.k==='photo'||m.k==='doodle');
  photos.forEach((m,i)=>blocks.splice(Math.min(blocks.length,i*2+2),0,{t:'photo',cap:m.cap,src:m.src}));
  for(const x of p.qa||[])blocks.push({t:'q',text:x.q},{t:'p',text:x.a});
  if(p.line)blocks.push({t:'keep',text:p.line});
  const d=p.drawn;if(d){const all=[...(d.grateful||[]),...(d.mind||[]),...(d.people||[])];if(all.length)blocks.push({t:'chips',label:'In this page',items:[...new Set(all)].slice(0,7)});}
  return{key:p.id,page:p,title:p.title,kicker:fmt(p.d,{weekday:'long',day:'numeric',month:'long'}),mood:p.mood,blocks};}
const openPages=()=>pagesNewest().filter(p=>!sealedNow(p)&&!p.hide);
/* a thread is your own sentences about one thing, gathered across pages */
const THREADS=[['Mum',/\b(mum|mom)\b/i],['Sam',/\bsam\b/i],['the rent',/\brent\b/i],['walking',/\bwalk(ed|ing)?\b/i]];
const threadLines=re=>openPages().slice().reverse().map(p=>({p,lines:(p.text.match(/[^.!?\n]+[.!?]*/g)||[]).map(s=>s.trim()).filter(s=>re.test(s))})).filter(x=>x.lines.length);
function threadDoc(name){const t=THREADS.find(x=>x[0]===name),list=threadLines(t[1]);
  return{key:'thread-'+name,title:name[0].toUpperCase()+name.slice(1),kicker:`A thread · ${list.length} ${list.length===1?'page':'pages'}`,mood:null,thread:name,
    blocks:list.flatMap(x=>[{t:'label',text:fmt(x.p.d,{weekday:'short',day:'numeric',month:'short'})},{t:'p',text:x.lines.join(' ')}])};}
function seedDoc(id){const v=DATA.seeds.find(s=>s.id===id);
  return{key:v.id,title:v.title,kicker:`${v.kind} · planted ${fmt(v.planted,{day:'numeric',month:'long'})}`,mood:null,from:'seeds',
    blocks:[{t:'p',text:v.details},...v.notes.flatMap(n=>[{t:'label',text:fmt(n.d,{day:'numeric',month:'short'})},{t:'p',text:n.t}]),{t:'q',text:v.notes.length?'Add a thought and it grows a leaf.':'Planted. Add a thought and it sprouts.'}]};}
function capsuleDoc(id){const c=DATA.capsules.find(x=>x.id===id);
  return{key:c.id,title:c.title,kicker:`You wrote this on ${fmt(c.made,{day:'numeric',month:'long',year:'numeric'})}`,mood:null,from:'keepsakes',blocks:[{t:'p',text:c.body},{t:'q',text:'What would you say back?'}]};}
function skyDoc(theme){const l=DATA.stars.filter(s=>s.theme===theme).slice(0,6).reverse();
  return{key:'sky-'+theme,title:theme,kicker:`Your sky · ${l.length} stars`,mood:'OKAY',from:'sky',night:true,blocks:l.flatMap(s=>[{t:'label',text:fmt(s.d,{day:'numeric',month:'short'})},{t:'p',text:s.a}])};}

/* ---------- the board ---------- */
const READ={doc:null,scroll:0,target:0,play:false,pace:1,listening:false,wait:0,cur:0,items:[],total:0,tops:[],text:[],H:960,dirty:true,key:'',gltex:null,up:new Map(),stepAt:0,
  cv:Object.assign(document.createElement('canvas'),{width:RW,height:960}),
  open(doc){this.quiet();this.doc=doc;this.scroll=this.target=0;this.play=false;this.wait=0;this.cur=0;this.up.clear();this.layout();
    if(scene==='jw'&&JW.view==='read'){JW.mood();paint();}else{JW.write=null;wipe(()=>JW.enter('read'));}},
  page(i){const l=JW.list(),p=l[clamp(i,0,l.length-1)];if(!p)return;JW.idx=l.indexOf(p);const playing=this.play;this.open(pageDoc(p));this.play=playing;paint();beep(300,.25,.04);},
  close(){const from=this.doc?.from;this.quiet();this.play=false;if(from){open(from);}else JW.go('book');},
  quiet(){if(!this.listening)return;this.listening=false;TTS?.stop();window.speechSynthesis?.cancel();},

  layout(){const c=this.cv.getContext('2d'),d=this.doc,items=[],wide=RW-RPAD*2;let y=44,para=-1;this.tops=[];this.text=[];let words=0;
    const wrap=(text,font,w=wide)=>{c.font=font;const out=[];let line='';for(const word of text.split(/\s+/)){const t=line?line+' '+word:word;if(c.measureText(t).width>w&&line){out.push(line);line=word;}else line=t;}if(line)out.push(line);return out;};
    const push=(t,h,o={})=>{items.push({t,y,h,para,...o});y+=h;};
    push('kicker',40,{text:d.kicker.toUpperCase()});
    for(const l of wrap(d.title,'600 58px Fraunces,Georgia,serif'))push('title',68,{text:l});
    push('rule',34);
    for(const b of d.blocks){
      if(b.t==='p'||b.t==='q'){const q=b.t==='q',font=q?'700 42px Caveat,cursive':`500 ${RFS}px Fraunces,Georgia,serif`;para++;this.tops[para]=y;this.text[para]=b.text;words+=b.text.split(/\s+/).length;
        for(const l of wrap(b.text,font))push(q?'qline':'line',q?52:RLH,{text:l});push('gap',26);}
      else if(b.t==='label')push('label',46,{text:b.text});
      else if(b.t==='photo'){push('photo',372,{cap:b.cap,src:b.src});}
      else if(b.t==='keep'){const ls=wrap(b.text,'700 46px Caveat,cursive',wide-70);push('keeplabel',44,{text:'THE LINE YOU KEPT'});for(const l of ls)push('keepline',54,{text:l});push('gap',24);}
      else if(b.t==='chips'){push('label',52,{text:b.label});let x=RPAD,row=[];c.font='500 28px Inter,sans-serif';for(const s of b.items){const w=c.measureText(s).width+44;if(x+w>RW-RPAD&&row.length){push('chips',66,{row});row=[];x=RPAD;}row.push({s,x,w});x+=w+14;}if(row.length)push('chips',66,{row});}}
    push('end',96,{text:'· the end of this page ·'});
    this.items=items;this.total=y+20;this.words=words;this.dirty=true;this.key='';},
  max(){return Math.max(0,this.total-this.H);},
  goPara(i){if(this.tops[i]!=null)this.target=clamp(this.tops[i]-this.H*.22,0,this.max());},
  page_(dir){this.target=clamp(this.target+dir*Math.max(RLH*2,this.H-RLH*3),0,this.max());this.wait=0;beep(dir>0?340:380,.12,.03);},

  dark(){return env.night>.5;},
  paintBoard(){const c=this.cv.getContext('2d'),H=this.H,s=this.scroll,dark=this.dark(),ink=dark?'#f1ecff':'#2a2118',soft=dark?'#b3acd8':'#7a6a54',acc=dark?'#f2bc55':'#a8641c',paper=dark?'#232748':'#fffaf0',follow=this.play||this.listening;
    c.fillStyle=paper;c.fillRect(0,0,RW,H);
    const drop=Math.max(0,(H-this.total)*.3);c.strokeStyle=dark?'rgba(255,255,255,.06)':'rgba(120,140,180,.16)';c.lineWidth=2;for(let y=RLH-(s%RLH);y<H;y+=RLH){c.beginPath();c.moveTo(24,y+8);c.lineTo(RW-24,y+8);c.stroke();}
    for(const it of this.items){const y=it.y-s+drop;if(y>H||y+it.h<0)continue;const on=!follow||it.para===this.cur||it.para<0;c.globalAlpha=on?1:.38;c.textAlign='left';c.textBaseline='middle';const mid=y+it.h/2;
      if(follow&&it.para===this.cur&&(it.t==='line'||it.t==='qline')){c.fillStyle=dark?'rgba(242,188,85,.5)':'rgba(242,188,85,.9)';c.fillRect(30,y,7,it.h);}
      if(it.t==='kicker'||it.t==='keeplabel'){c.fillStyle=acc;c.font='700 24px Inter,sans-serif';c.fillText(it.text,RPAD,mid);}
      else if(it.t==='title'){c.fillStyle=ink;c.font='600 58px Fraunces,Georgia,serif';c.fillText(it.text,RPAD,mid);}
      else if(it.t==='rule'){c.fillStyle=acc;c.fillRect(RPAD,mid-2,90,5);}
      else if(it.t==='line'){c.fillStyle=ink;c.font=`500 ${RFS}px Fraunces,Georgia,serif`;c.fillText(it.text,RPAD,mid);}
      else if(it.t==='qline'){c.fillStyle=dark?'#c9c3f2':'#4a4fa8';c.font='700 42px Caveat,cursive';c.fillText(it.text,RPAD,mid);}
      else if(it.t==='keepline'){c.fillStyle=ink;c.font='700 46px Caveat,cursive';c.fillText(it.text,RPAD+30,mid);}
      else if(it.t==='label'){c.fillStyle=soft;c.font='700 26px Inter,sans-serif';c.fillText(it.text,RPAD,mid+6);}
      else if(it.t==='end'){c.fillStyle=soft;c.font='700 38px Caveat,cursive';c.textAlign='center';c.fillText(it.text,RW/2,mid);}
      else if(it.t==='chips')for(const k of it.row){c.fillStyle=dark?'#343a66':'#eef2df';c.beginPath();c.roundRect?c.roundRect(k.x,y+8,k.w,50,25):c.rect(k.x,y+8,k.w,50);c.fill();c.fillStyle=ink;c.font='500 28px Inter,sans-serif';c.fillText(k.s,k.x+22,y+34);}
      else if(it.t==='photo'){c.save();c.translate(RW/2,y+182);c.rotate(-.025);c.shadowColor='rgba(40,25,5,.28)';c.shadowBlur=22;c.shadowOffsetY=8;c.fillStyle='#fff';c.fillRect(-250,-165,500,338);c.shadowColor='transparent';
          const im=it.src&&picOf(it.src);if(im){const k=Math.max(464/im.naturalWidth,262/im.naturalHeight);c.beginPath();c.rect(-232,-147,464,262);c.clip();c.drawImage(im,-im.naturalWidth*k/2,-16-im.naturalHeight*k/2,im.naturalWidth*k,im.naturalHeight*k);}
          else{const g=c.createLinearGradient(0,-147,0,115);g.addColorStop(0,'#9fd0ee');g.addColorStop(.62,'#f4e7c2');g.addColorStop(.63,'#8dbf55');g.addColorStop(1,'#6a9a3c');c.fillStyle=g;c.fillRect(-232,-147,464,262);c.fillStyle='#e0452f';for(const[x,yy,r]of[[-70,62,30],[-14,78,36],[48,60,28],[96,82,22]]){c.beginPath();c.arc(x,yy,r,0,7);c.fill();}}
          c.restore();c.save();c.translate(RW/2,y+182);c.rotate(-.025);c.fillStyle='#4a3a26';c.font='700 38px Caveat,cursive';c.textAlign='center';c.textBaseline='middle';c.fillText(it.cap||'',0,146);c.restore();}
      c.globalAlpha=1;}
    const fade=(y0,y1)=>{const g=c.createLinearGradient(0,y0,0,y1);g.addColorStop(0,paper);g.addColorStop(1,dark?'rgba(35,39,72,0)':'rgba(255,250,240,0)');c.fillStyle=g;c.fillRect(0,Math.min(y0,y1),RW,Math.abs(y1-y0));};
    if(s>4)fade(0,64);if(s<this.max()-4)fade(H,H-72);
    if(this.max()>0){const h=Math.max(70,H*H/this.total),y=16+(H-32-h)*(s/this.max());c.fillStyle=dark?'rgba(255,255,255,.12)':'rgba(90,70,30,.12)';c.fillRect(RW-18,16,7,H-32);c.fillStyle=acc;c.fillRect(RW-18,y,7,h);}},
  texture(){if(!this.gltex){this.gltex=gl.createTexture();gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,this.gltex);for(const[p,v]of[[gl.TEXTURE_MIN_FILTER,gl.LINEAR],[gl.TEXTURE_MAG_FILTER,gl.LINEAR],[gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE],[gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE]])gl.texParameteri(gl.TEXTURE_2D,p,v);this.dirty=true;}
    gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,this.gltex);if(this.dirty){gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,this.cv);this.dirty=false;}gl.activeTexture(gl.TEXTURE0);return this.gltex;},

  /* ---------- size and camera: the board fills the screen between the title and the card ---------- */
  geom(){const H=stage.clientHeight||844,W=stage.clientWidth||390,sheet=$('sheet').offsetHeight,top=74,strip=Math.min(116,H*.135),pw=Math.min(W*.93,460),ph=Math.max(200,H-top-strip-sheet),bw=4,bh=bw*ph/pw,ppu=pw/bw;
    return{bw,bh,y:.95+bh/2,ledge:.95-(strip-30)/ppu,dist:H/(ppu*2*Math.tan(.48)),shift:1-2*(top+ph/2)/H,ph,pw};},
  camera(snap){const g=this.geom(),o={tx:0,ty:g.y,tz:0,dist:g.dist,pitch:.035,yaw:0,fov:.96,shift:g.shift};if(snap){snapCam(o);if(!REDUCED){cam.dist.x=o.dist*1.35;cam.pitch.x=.2;}}else for(const k in o)cam[k].t=o[k];
    const H=Math.round(RW*g.bh/g.bw);if(H!==this.H){this.H=this.cv.height=H;this.dirty=true;this.key='';}},
  sky(){if(this.doc.night)return'night';const t=this.text[this.cur]||'';return/\b(night|tonight|midnight|stars?|bed)\b/i.test(t)?'night':/\b(evening|dinner|supper|sunset|tired|rain(ing|ed)?)\b/i.test(t)?'dusk':'day';},
  motifs(){return this.doc.sealed?[]:motifsIn(this.text[this.cur]||'',3).slice(0,3);},

  update(dt){this.camera(false);const max=this.max();
    if(this.play){if(REDUCED){if(T>this.stepAt){this.stepAt=T+7;if(this.target>=max-1)this.atEnd(dt);else this.page_(1);}}
      else if(this.target<max-.5){if(T>this.stepAt){const perSec=RLH*RPACE[this.pace][1]/(8*60);this.target=Math.min(max,this.target+perSec*dt);}}
      else this.atEnd(dt);}
    this.scroll+=(this.target-this.scroll)*Math.min(1,dt*(this.play?12:9));if(Math.abs(this.target-this.scroll)<.4)this.scroll=this.target;
    if(!this.listening){const line=this.scroll+this.H*(.2+.6*(max?this.scroll/max:0));let cur=0;this.tops.forEach((y,i)=>{if(y<=line)cur=i;});this.cur=cur;}
    else{let cur=0;this.tops.forEach((y,i)=>{if(y<=this.scroll+this.H*.23)cur=i;});this.cur=cur;}
    const sky=this.sky();if(sky!==timeName)timeName=sky;
    const now=new Set(this.motifs().map(m=>m.mo.id));for(const m of this.motifs())if(!this.up.has(m.mo.id))this.up.set(m.mo.id,{m,k:spring(REDUCED?1:0,60,9),slot:[0,1,2].find(s=>![...this.up.values()].some(u=>u.slot===s&&now.has(u.m.mo.id)))??2});
    for(const[id,u]of this.up){u.k.t=now.has(id)?1:0;u.k.step(dt);if(!now.has(id)&&u.k.x<.03)this.up.delete(id);}
    const weather=this.motifs().find(m=>m.mo.weather)?.mo.weather;
    if(weather&&!REDUCED&&rnd()<dt*30)parts.push({p:[rnd(-3.4,3.4),rnd(5,8),rnd(-3,-.6)],v:[0,weather==='snow'?-.7:-3.6,0],g:0,life:weather==='snow'?5:1.6,age:0,c:hex(weather==='snow'?'#ffffff':'#a9d4ff'),s:weather==='snow'?.1:.08,k:1});
    const key=[Math.round(this.scroll),this.cur,this.dark(),this.play||this.listening,document.fonts?.status].join();if(key!==this.key){this.key=key;this.paintBoard();this.dirty=true;}
    const bar=$('rfill');if(bar)bar.style.width=(max?Math.round(100*this.scroll/max):100)+'%';
    const n=$('rnext');if(n){const s=this.wait>0?Math.ceil(this.wait):0,label=s?`Next page in ${s} · tap to stay`:'';if(n.textContent!==label){n.textContent=label;n.hidden=!label;}}},
  atEnd(dt){const l=JW.list(),i=this.doc.page?l.indexOf(this.doc.page):-1;
    if(i<0||i>=l.length-1){this.play=false;zuri.mood='happy';paint();return;}
    if(!this.wait){this.wait=4;return;}this.wait-=REDUCED?4:dt;if(this.wait<=0){this.wait=0;this.page(i+1);this.stepAt=T+1.6;}},
  toggle(){if(this.listening){this.quiet();paint();return;}if(this.wait>0){this.wait=0;this.play=false;paint();return;}
    this.play=!this.play;if(this.play){if(this.target>=this.max()-1)this.target=this.scroll=0;this.stepAt=T+(REDUCED?5:.9);}beep(this.play?520:420,.12,.04);paint();},
  async listen(){if(this.listening){this.quiet();return paint();}if(this.doc.sealed)return;this.play=false;const lines=this.text.slice();if(!lines.length)return;
    const t=await TTSP,done=()=>{this.listening=false;paint();};this.listening=true;this.goPara(0);paint();
    if(t){t.speak(lines.map((text,i)=>({text:text.slice(0,1900),id:'p'+i}))).then(done).catch(e=>{done();if(e?.code&&!/stop|cancel/i.test(e.code))toast('Reading aloud isn’t available right now');});}
    else if(window.speechSynthesis){speechSynthesis.cancel();lines.forEach((text,i)=>{const u=new SpeechSynthesisUtterance(text);u.onstart=()=>this.listening&&this.goPara(i);if(i===lines.length-1)u.onend=done;u.onerror=done;speechSynthesis.speak(u);});}
    else{done();toast('This browser can’t read aloud');}},

  card(){const d=this.doc,l=JW.list(),i=d.page?l.indexOf(d.page):-1,b=(a,inner,label,cls='rb')=>`<button class="${cls}" data-j="${a}" aria-label="${label}">${inner}</button>`;
    const arrow=(a,ic_,label,off)=>`<button class="arrow" data-j="${a}" aria-label="${label}" ${off?'disabled':''}>${icon(ic_)}</button>`;
    const follow=d.sealed||d.from?null:d.thread?null:THREADS.find(([n,re])=>re.test(d.blocks.filter(x=>x.t==='p').map(x=>x.text).join(' '))&&threadLines(re).length>1);
    return`<div class="jhead">${i>=0?arrow('rnewer','left','Newer page',i===0):''}<span class="grow center"><h2>${esc(d.title)}</h2><small>${d.sealed?'sealed':`${minutes(this.words)} min read`}${i>=0?` · page ${pageNo(d.page)} of ${l.length}`:''}</small></span>${i>=0?arrow('rolder','right','Older page',i>=l.length-1):''}</div>
      <div class="rbar" aria-hidden="true"><i id="rfill"></i></div>
      <button class="rnext" id="rnext" data-j="rstay" hidden></button>
      <div class="rctl">${b('rup','<b>▲</b>','Scroll up')}${b('rdown','<b>▼</b>','Scroll down')}${b('rplay',`${icon(this.play?'pause':'play')}<span>${this.play?'Pause':'Autoplay'}</span>`,this.play?'Pause autoplay':'Start autoplay','rb go')}${b('rpace',`<small>pace</small>${RPACE[this.pace][0]}`,'Autoplay speed')}${b('rlisten',this.listening?'<small>stop</small>Listening':'<small>hear it</small>Listen',this.listening?'Stop reading aloud':'Read this page aloud')}</div>
      <div class="jtools">${d.page&&!d.sealed?'<button data-j="ropen">Open full page</button>':''}${follow?`<button data-j="rthread" data-x="${esc(follow[0])}">Follow “${esc(follow[0])}”</button>`:''}<button data-j="rclose">${d.from?'Back':'Close'}</button></div>`;},
  act(a,x){const l=JW.list(),i=this.doc.page?l.indexOf(this.doc.page):-1;
    if(a==='rup')this.page_(-1);else if(a==='rdown')this.page_(1);else if(a==='rplay')this.toggle();else if(a==='rlisten')this.listen();else if(a==='rstay'){this.wait=0;this.play=false;paint();}
    else if(a==='rpace'){this.pace=(this.pace+1)%RPACE.length;paint();}else if(a==='rnewer'){this.page(i-1);}else if(a==='rolder')this.page(i+1);
    else if(a==='ropen'){this.quiet();this.play=false;UI.go('page',{id:this.doc.page.id});}else if(a==='rthread')this.open(threadDoc(x));else if(a==='rclose')this.close();},

  draw(){const g=this.geom(),land=JSTAGE,gr=ground(land),B_=(x,y,z,sx,sy,sz,c,o)=>D(BOX,M(null,x,y,z,0,0,0,sx,sy,sz),c,o);
    D(gr.land,I(),[1,1,1],{rim:.03,noCast:true});D(gr.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(land),I());clouds();birds();
    const hw=g.bw/2,hh=g.bh/2,y=g.y,wood='#8a5a36',lite='#a9744a';
    B_(0,y,-.1,hw+.09,hh+.09,.05,wood,{gloss:.2});B_(0,y+hh+.1,-.04,hw+.16,.06,.09,lite);B_(0,y-hh-.1,-.04,hw+.16,.06,.09,lite);
    for(const s of[-1,1]){D(CYL,M(null,s*(hw-.25),-.2,-.14,0,0,0,.09,y-hh+.2,.09),'#6b4428');D(DOT,M(null,s*(hw-.3),y+hh+.1,.06,0,0,0,.07),'#d9a441',{gloss:1});}
    D(SPH,M(null,hw+.02,y+hh-.25,.12,0,0,0,.09,.12,.09),'#ffe39a',{em:.5+env.night*.5});
    if(pass==='main'&&!BAKE)SIGNS.push({model:M(null,0,y,-.04,0,0,0,hw,hh,1),tex:()=>this.texture(),em:1});
    /* the ledge under the board: what the paragraph is about stands up on it, beside Zuri */
    const ly=g.ledge;B_(0,ly-.06,.22,hw+.1,.05,.3,lite);B_(0,ly-.13,.22,hw+.02,.02,.24,wood);
    const spots=[-.2,.82,1.68];
    for(const u of this.up.values()){const k=u.k.x;if(k<.03)continue;const flat_=u.m.mo.flat,sc=flat_?.34*k:.5;u.m.mo.build(M(null,spots[u.slot],ly,.22,0,0,0,sc,flat_?sc:.5*Math.max(.02,k),flat_?.24*k:sc));}
    for(const[x,z]of[[-2.3,.7],[2.35,.5]])stampMesh(proto('jw-posy',()=>border(0,0,.4,.4,9,['daisy','gold','lavender'])),M(null,x,-.13,z));
    butterfly(-2.1,1.4,1.2,0,'#ffb13c');
    if(pass!=='glass')drawZuri(M(null,-1.45,ly,.28,0,.3,0,.56));}};

/* ---------- plug the board into the journal world ---------- */
{const card0=JW.card,draw0=JW.draw,update0=JW.update,head0=JW.head,act0=JW.act,tap0=JW.tap,enter0=JW.enter,shift0=JW.shiftFor,mood0=JW.mood,frame0=JW.frame,go0=JW.go;
  JW.card=function(){if(this.view==='read')return READ.card();const html=card0.call(this);
    return this.view==='book'&&!this.write&&!this.spread().empty&&!this.spread().sealed?html.replace('<div class="row">',`<div class="row"><button class="btn go" data-j="rhere">${icon('book')}Read here</button>`).replace(/<button class="btn go" data-j="inside"/,'<button class="btn " data-j="inside"').replace(/<button class="btn " data-j="read"[^>]*>.*?<\/button>/,''):html;};
  JW.draw=function(){return this.view==='read'?READ.draw():draw0.call(this);};
  JW.update=function(dt){if(this.view!=='read')return update0.call(this,dt);READ.update(dt);zuri.mood=READ.listening?'happy':zuri.mood;};
  JW.head=function(){return this.view==='read'?['Journal',READ.doc.thread?'following a thread':'reading']:head0.call(this);};
  JW.act=function(a,x){if(this.view==='read')return READ.act(a,x);if(a==='rhere'){const p=this.page();if(p)READ.open(pageDoc(p));return;}return act0.call(this,a,x);};
  JW.tap=function(x,y){if(this.view!=='read')return tap0.call(this,x,y);const zp=[-1.45,READ.geom().ledge+.3,.28],near=project(zp);if(near&&hyp(near[0]-x,near[1]-y)<34){zuri.sq.v+=7;zuri.wave=1.6;say(['I’m listening.','Take your time.','That was some day.'][Math.floor(Math.random()*3)],[zp[0],zp[1]+.7,zp[2]],2);return;}
    if(y<stage.clientHeight-$('sheet').offsetHeight)READ.toggle();};
  JW.shiftFor=function(){return this.view==='read'?READ.geom().shift:shift0.call(this);};
  JW.mood=function(snap){if(this.view!=='read')return mood0.call(this,snap);timeName=READ.sky();if(snap)env=JSON.parse(JSON.stringify(TIMES[timeName]));};
  JW.frame=function(snap){return this.view==='read'?READ.camera(snap):frame0.call(this,snap);};
  JW.go=function(view){if(view!=='read'){READ.quiet();READ.play=false;}return go0.call(this,view);};
  JW.enter=function(view){stage.classList.toggle('reading',view==='read');if(view!=='read')return enter0.call(this,view);
    reset();ride=null;$('skip').style.display='none';scene='jw';this.view='read';this.turn=null;here='journal';zuri.hop=null;zuri.mood='happy';zuri.prop=null;zuri.face=0;[zuri.x,zuri.y,zuri.z]=[-1.45,READ.geom().ledge,.28];
    this.mood(true);document.title='Reading · your journal';paint();READ.camera(true);stamp('journal');if(DATA.priv.lock&&!UI.unlocked&&!UI.stack.length)UI.go('lock',{});};
  const show0=show;show=function(id){if(id!=='read'){stage.classList.remove('reading');READ.quiet();READ.play=false;}else if(!READ.doc){READ.doc=pageDoc(openPages().find(p=>splitParas(p.text).length>3)||openPages()[0]);READ.layout();}return show0(id);};}
document.fonts?.load('500 37px Fraunces').then(()=>{if(READ.doc)READ.layout();});document.fonts?.ready.then(()=>{if(READ.doc)READ.layout();});

/* drag the board to scroll it; swipe sideways for the next page; keys do the same */
{let d=null;
  stage.addEventListener('pointerdown',e=>{if(scene!=='jw'||JW.view!=='read'||e.target.closest('button,#sheet,#screens'))return;d={x:e.clientX,y:e.clientY,at:READ.target,axis:null};});
  addEventListener('pointermove',e=>{if(!d)return;const dx=e.clientX-d.x,dy=e.clientY-d.y;if(!d.axis&&hyp(dx,dy)>8){d.axis=abs(dy)>abs(dx)?'y':'x';}if(d.axis==='y'){const k=RW/READ.geom().pw;READ.wait=0;READ.target=READ.scroll=clamp(d.at-dy*k,0,READ.max());READ.stepAt=T+2;}});
  addEventListener('pointerup',e=>{if(!d)return;const dx=e.clientX-d.x,{axis}=d;d=null;if(axis==='x'&&abs(dx)>60&&READ.doc.page){const l=JW.list(),i=l.indexOf(READ.doc.page)+(dx<0?1:-1);if(i>=0&&i<l.length)READ.page(i);}});
  addEventListener('pointercancel',()=>d=null);
  stage.addEventListener('wheel',e=>{if(scene==='jw'&&JW.view==='read'&&!UI.stack.length){e.preventDefault();READ.target=clamp(READ.target+e.deltaY*1.6,0,READ.max());READ.stepAt=T+2;}},{passive:false});
  addEventListener('keydown',e=>{if(scene!=='jw'||JW.view!=='read'||UI.stack.length||e.target.closest?.('textarea,input'))return;const k=e.key;
    if(k==='ArrowDown')READ.page_(1);else if(k==='ArrowUp')READ.page_(-1);else if(k===' '){e.preventDefault();READ.toggle();}else if(k==='ArrowRight')READ.act('rolder');else if(k==='ArrowLeft')READ.act('rnewer');else return;e.preventDefault();});}
