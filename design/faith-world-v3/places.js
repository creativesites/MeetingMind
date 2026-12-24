'use strict';
/* v3: seven places, each its own country, each with one thing your hand can do that the app already does.
   far() and build() never change (baked once). draw() is what moves. taps() is what a finger can touch:
   {p:point, r:radius, tap(), hold:{s:seconds,label,done()}, pull:{done()}} */
const ICON={
 morning:'<path d="M3 17h18M6 21h12M7 17a5 5 0 0 1 10 0M12 5v4M5 9l2 2M19 9l-2 2"/>',
 word:'<path d="M12 6C10 4.500 6.500 4 3.500 5v13c3-1 6.500-.5 8.500 1 2-1.500 5.500-2 8.500-1V5c-3-1-6.500-.5-8.500 1zM12 6v13"/>',
 table:'<path d="M3 10h18M5 10v9M19 10v9M9 10V7a3 3 0 0 1 6 0v3"/>',
 prayer:'<path d="M9 4h6M12 4v3M8 7h8l1 4v7H7v-7zM7 21h10M12 11v4"/>',
 path:'<path d="M3 20l6-11 4 6 3-4 5 9zM9 9V3l4 2-4 2"/>',
 stones:'<path d="M5 20h14l-2-5H7zM8 15l1.500-4h5L16 15M10.500 11l.5-3h2l.5 3"/>',
 chapel:'<path d="M12 2v6M9.500 4.500h5M5 21v-9l7-4 7 4v9zM10 21v-5h4v5"/>',
 map:'<path d="M3 6l6-2.500 6 2.500 6-2.500V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',
 moon:'<path d="M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z"/>',
 sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100"/>',
 dawn:'<path d="M3 18h18M7 18a5 5 0 0 1 10 0M12 4v6M9 7l3-3 3 3"/>',
 dusk:'<path d="M3 17h18M6 21h12M7 17a5 5 0 0 1 10 0M12 5v4M5 9l2 2M19 9l-2 2"/>',
 sound:'<path d="M4 9.500h3.500L13 5v14l-5.500-4.500H4zM16.500 9a4 4 0 0 1 0 6M19 6.500a8 8 0 0 1 0 11"/>',
 mic:'<path d="M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M8.500 21h7"/>'};
const ic=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]||''}</svg>`;

/* ---------- shared shapes ---------- */
const POT=lathe([[.02,0],[.2,0],[.38,.2],[.4,.45],[.28,.62],[.18,.68],[.23,.74],[.02,.74]],22);
const CUP=lathe([[.02,0],[.16,0],[.06,.05],[.05,.2],[.18,.3],[.2,.48],[.17,.48],[.02,.34]],18);
const BELL=lathe([[.34,0],[.26,.12],[.19,.3],[.15,.46],[.02,.56]],18);
const rolling=(amp,flat=7)=>(x,z)=>{const far=max(0,hyp(x*.8,z*.7)-flat);return min(far*far*.012*amp*(1+.6*sin(x*.3)+.4*sin(z*.4+x*.2)),3.5*amp);};
const earth=(a,b,extra)=>(x,z)=>{const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);let c=mix3(hex(a),hex(b),n);const f=sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9);c=c.map(v=>v*(1+f*.035));return extra?extra(c,x,z):c;};
const paved=(cx,cz,rx,rz,col)=>(c,x,z)=>mix3(c,hex(col),clamp((1.15-hyp((x-cx)/rx,(z-cz)/rz))*3,0,1));
const tag=(x,y,z,w,text,o={})=>board(null,x,y,z,w,o.h||.24,[[text,o.size||92]],{bg:o.bg||'#fff6df',ink:o.ink||'#3a2a1a',edge:o.edge||'#7a5230',ry:o.ry||0,em:o.em??.25});
const sway=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
const short=(s,n=14)=>s.length>n?s.slice(0,n-1)+'…':s;
function olive(x,z,s=1,y=0){const m=M(null,x,y,z,0,x*3+z,0,s);const t=(a,b,r)=>rod(m,a,b,r,'#8b7560',{rim:.3});
  t([0,0,0],[.12,.55,.05],.2);t([.12,.5,.05],[-.1,1.05,0],.15);t([-.1,1,0],[-.6,1.5,.1],.08);t([-.1,1,0],[.55,1.55,-.1],.09);
  for(const[a,b,c,r]of[[-.65,1.65,.1,.5],[.6,1.7,-.1,.55],[0,1.95,0,.62]]){D(BLOB,M(m,a,b,c,0,a*4,0,r,r*.62,r),'#7f9a6b',{rim:.4});for(let i=0;i<34;i++){const d=sphereDir(.45);D(LEAF,M(m,a+d[0]*r,b+d[1]*r*.62,c+d[2]*r,d[1],i*2.4,0,.05,.02,.11),i%3?'#9db488':'#c1cfa8',{rim:.4,noCast:true});}}}
function cypress(x,z,s=1,y=0){rod(null,[x,y,z],[x,y+.3*s,z],.07*s,'#6e4a33');D(lathe([[.02,0],[.3,.12],[.36,.45],[.3,.95],[.17,1.4],[.02,1.8]],12),M(null,x,y+.2*s,z,0,0,0,s),'#3f6b47',{rim:.35});}
function sheep(x,z,ry,graze){const m=M(null,x,0,z,0,ry,0),n=graze?abs(sin(T*1.3+x))*.14:0;for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])rod(m,[a*.11,0,b*.17],[a*.11,.24,b*.17],.035,'#3f342c');
  D(BLOB,M(m,0,.38,0,0,0,0,.25,.23,.33),'#f6efe2',{rim:.7});D(BLOB,M(m,0,.52-n,.34,0,1,0,.13,.14,.14),'#4a3d33',{rim:.3});D(BLOB,M(m,0,.64-n,.3,0,0,0,.11,.08,.11),'#f6efe2',{rim:.6});
  for(const s of[-1,1]){BALL(m,s*.14,.55-n,.32,.07,.03,.04,'#4a3d33');BALL(m,s*.05,.55-n,.46,.018,.022,.012,'#fff',{em:1,noCast:true});}}
function lantern(x,y,z,lit,c='#ffd27a',k=1){const P=k===1?null:M(null,x,y,z,0,0,0,k);if(P){x=y=z=0;}const D_=D,D__=(m,mm,col,o)=>D_(m,P?mul(P,mm):mm,col,o);{const D=D__;D(CYL,M(null,x,y,z,0,0,0,.13,.04,.13),'#6d4526');D(BOX,M(null,x,y+.17,z,0,0,0,.085,.13,.085),lit?c:'#8a8fa8',{em:lit?.95:.05,gloss:1});
  for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])D(BOX,M(null,x+a*.09,y+.17,z+b*.09,0,0,0,.012,.14,.012),'#6d4526');D(BEAK,M(null,x,y+.3,z,0,PI/4,0,.17,.13,.17),'#6d4526');D(RING,M(null,x,y+.45,z,0,0,0,.05,.05,.1),'#6d4526');}}
const flame=(x,y,z,s=1)=>{const f=REDUCED?1:1+sin(T*9+x*7)*.15;D(BEAK,M(null,x,y,z,0,0,sin(T*7+x)*.08,.045*s,.14*s*f,.045*s),'#ffb43c',{em:1,noCast:true});};
const cross_=(x,y,z,s,c='#7a5230')=>{D(BOX,M(null,x,y+.5*s,z,0,0,0,.055*s,.55*s,.055*s),c);D(BOX,M(null,x,y+.72*s,z,0,0,0,.3*s,.055*s,.055*s),c);};
function stoneWall(x0,x1,z){for(let x=x0;x<=x1;x+=.38){D(PEBBLE,M(null,x,.14,z,0,x*7,0,.24,.17,.19),tint('#c9bda8',1-((x*7)%1+1)%1*.12),{rim:.2});D(PEBBLE,M(null,x+.19,.38,z,0,x*3,0,.2,.14,.17),'#bcae98',{rim:.2});}}
function cat(x,y,z,ry){const m=M(null,x,y,z,0,ry,0),c='#e8a35a';BALL(m,0,.16,0,.14,.16,.2,c,{rim:.4});BALL(m,0,.38,.12,.13,.12,.12,c,{rim:.4});for(const s of[-1,1]){D(BEAK,M(m,s*.08,.45,.12,0,0,-s*.25,.05,.1,.05),c);BALL(m,s*.047,.39,.235,.018,.024,.012,'#2b3a1a',{rim:0,gloss:1});}
  let p=[0,.12,-.18];for(let i=1;i<=4;i++){const q=[sin(T*2+i*.6)*.06*i,.12-i*.09,-.18-i*.03];rod(m,p,q,.028,c);p=q;}}
function koi(cx,cz,y,i){const t=(REDUCED?0:T*.5)+i*2.4,x=cx+cos(t)*(.5+i*.25),z=cz+sin(t)*(.9+i*.2),m=M(null,x,y,z,0,Math.atan2(-sin(t)*.5,cos(t)*.9),0);D(DOT,M(m,0,0,0,0,0,0,.065,.025,.15),['#ff7a2e','#fff3e6','#ffb02e'][i%3],{em:.35,noCast:true});D(LEAF,M(m,0,0,-.18,0,sin(T*9+i)*.5,0,.09,.02,.09),'#fff3e6',{em:.35,noCast:true});}

const G={h:rolling(.7,8),c:earth('#77a94e','#afc665')};
function ground_(col,px,pz,rx,rz){return{h:G.h,c:earth('#6f9e4a','#b5c468',paved(px,pz,rx,rz,col))};}

/* ---------- what each place remembers while you are there ---------- */
const P7=Array.from({length:7},(_,i)=>{const a=(i-3)/3;return[a*2.2,-1.35+a*a*1.3];});
const HANG=[[-1.35,.05],[0,-.75],[1.35,.05]];
const CANDLE=[[-.55,.7],[0,.95],[.55,.7],[-1.05,1.15]];
const TRAIL=Array.from({length:14},(_,i)=>{const x=sin(i*.78)*1.6,z=2.1-i*.5;return[x,z];});
const trailY=z=>clamp((.6-z)*.42,0,3.2);
const STONES=[[-.85,.45],[.9,.25],[-.8,-.45],[.85,-.55],[0,.1],[-2,-.5]];
const BOWLS=[['Scripture',-.75],['Reflection',0],['Prayer',.75]];
const say_=(s,sec)=>say(s,zTop(),sec||2.6);
const toastApp=what=>UI.toast('In the app: '+what);
const bellS={a:0,v:0,pull:0,rung:0};
const listen={on:false,at:0,t:0};
const LINES=['“Come to me, all you who labour and are heavily burdened, and I will give you rest.”','Rest is not the reward for finishing. It is where the work is meant to start.','Lord, teach me your pace today, and let me find rest in walking with you.'];

/* ---------- the seven places ---------- */
const PLACES={
morning:{name:'Faith',line:'where today begins',hello:'Good to see you. Pull the sun up.',start:[.5,1.7],hour:'dawn',
  ground:{h:(x,z)=>{const r=hyp(x/1.15,(z+.3)/1.0);return r<5?0:-(r-5)*(r-5)*.35;},c:earth('#82b25a','#c2cd72',paved(0,.4,1.6,1.9,'#d9c096'))},grass:['#6d9a42','#d8dc80'],hills:null,
  cam:{ty:1.15,dist:12.6,pitch:.33},drift:{rate:5,cols:['#ffd9ec','#fff6e0','#ffc4da'],size:.09},cue:'Drag the sun up · tap a lamp',
  far(){cloudSea(0,-4,7,24,130,-2.1);mountains(-34,['#8f86b8','#a596c4','#7d79ad'],'#fff4f0',7,9);},
  build(){path([[.4,5.2],[0,3],[.15,1],[-.1,-.6],[0,-2.4]]);olive(-3.6,-2.4,1.15);tree('blossom',3.7,-2.7,1.05);cypress(-4.4,-1,1.3);
    border(-2.9,2.5,1,1.2,34,['daisy','gold','daisy','lavender']);border(2.9,2.5,1,1.2,34,['lavender','daisy','blue']);stoneWall(-4.6,-2.2,-2.9);stoneWall(2.2,4.6,-2.9);
    for(const s of[-1,1]){D(CYL,M(null,s*1.15,0,-2.7,0,0,0,.19,1.7,.19),'#d8ccb6');D(PEBBLE,M(null,s*1.15,1.75,-2.7,0,0,0,.26,.16,.26),'#bcae98');}
    for(let i=0;i<=12;i++){const a=PI*i/12;D(PEBBLE,M(null,cos(a)*1.15,1.75+sin(a)*.8,-2.7,0,0,a,.19,.16,.18),'#d8ccb6');}},
  draw(S){const up=ease(S.sun||0),sy=.3+up*3.5;
    /* the sun you pull up, rising behind the arch */
    D(SPH,M(null,0,sy,-7.5,0,0,0,.62),mix3(hex('#ff9a52'),hex('#fff2b0'),up),{em:1,noCast:true,noRecv:true});dot_([0,sy,-7.4],hex('#ffd58a'),.3+up*.25,3.4+up*2,0);
    week().forEach((d,i)=>{const[x,z]=P7[i],hop=S.lamp===i&&T-S.lampT<.6?sin((T-S.lampT)/.6*PI)*.35:0;rod(null,[x,0,z],[x,.55,z],.035,'#6d4526');lantern(x,.55+hop,z,d.on);if(d.on)dot_([x,.72+hop,z],hex('#ffc66a'),.4,.55,0);
      tag(x,.26,z+.09,.24,d.name,{size:240,h:.17,bg:i===6?'#ffd15c':'#fff6df'});});
    sheep(-2.5,.7,1.2,true);sheep(2.55,1.05,-2,true);butterfly(-1.6,1.5,-1,1,'#ffd27a');butterfly(1.8,1.1,1.2,2,'#ffffff');},
  taps(){const S=this.S;return[{p:[0,.3+ease(S.sun||0)*3.5,-7.5],r:52,sun:true},
    ...P7.map(([x,z],i)=>({p:[x,.75,z],r:24,tap(){S.lamp=i;S.lampT=T;const d=week()[i];beep(d.on?784+i*40:330,.4);if(d.on)burst([x,.9,z],['#ffd27a','#fff1c0'],14);UI.toast(d.on?'A day you kept':i===6?'Today is still open':'A quiet day');}}))];},
  panel(){const night=phase==='night'||phase==='dusk';return night?`<h2>Before you sleep</h2><p>Name one thing from today and give it back to God.</p><div class="row">${PRAY('Pray now',1)}${app_('write','Write it down')}</div>`
    :`<h2>Verse of the day</h2><p>${VERSE.ref} · your week 4 of 7 days</p><div class="row">${open_('bible','Read',1)}${app_('write on the verse','Write on it')}${app_('share the verse as a card','Share')}</div>
      <div class="kinds">${['Write a prayer','Prayer request','Count blessings','Testimony','Reflection','Devotional'].map(k=>app_('start a '+k.toLowerCase().replace('write a ','')+' note',k)).join('')}${open_('home','All of Faith home')}</div>`;}},

word:{name:'Bible',line:'read, and stay a while',hello:'Your place is kept.',start:[-.7,2.1],hour:'day',sky:{mid:'#79c0d8',hor:'#d8f0d0',k:.5},
  ground:{h:(x,z)=>{const r=hyp((x-.4)/2.7,(z+.1)/1.9);return r<1?-.28*(1-r*r)-.05:G.h(x,z);},c:earth('#4f8a54','#8fb864',(c,x,z)=>{const r=hyp((x-.4)/2.7,(z+.1)/1.9);return r<1.2?mix3(c,hex('#c9bc92'),clamp((1.2-r)*4,0,1)):paved(-1.7,1.9,1,1.2,'#c9b78e')(c,x,z);})},grass:['#3f7a44','#a8cc74'],hills:['#5f9a78','#6f9c96','#93aebb'],
  water:{level:-.09,pools:[[.4,-.09,-.1,2.62,1.84]]},cam:{ty:1.05,tz:-.3,dist:11,pitch:.46},drift:{rate:4,cols:['#9fd06a','#d6e88a','#6ab852'],size:.11},cue:'Hide words and say it from memory · tap the book',
  avoid:(x,z)=>hyp((x-.4)/2.7,(z+.1)/1.9)<1.05,
  build(){path([[-1.2,5.4],[-1.8,3.2],[-1.7,2]]);
    /* one great old tree over the water */
    stampMesh(proto('oak',TREES.oak),M(null,.3,0,-3.4,0,.5,0,2.25));olive(-3.8,-1.2,1.3);cypress(4.4,-3.6,2);cypress(-4.6,-4.2,1.8);tree('oak',5.6,-6,1.3);tree('oak',-5.6,-7,1.4);
    for(let i=0;i<40;i++){const a=i/40*TAU;D(PEBBLE,M(null,.4+cos(a)*2.75,-.02,-.1+sin(a)*1.94,0,a,0,.2,.11,.15),tint('#c9bda8',.9+(i%4)*.05));}
    reeds(-1.9,-1.2,.5,26);reeds(2.7,.4,.35,18);border(-3.2,2.3,.8,1,24,['blue','daisy','lavender']);border(2.8,2.6,.9,.9,24,['daisy','blue']);mushroom(-2.9,1,.12);
    D(PEBBLE,M(null,-1.7,.06,1.45,0,.3,0,.45,.2,.3),'#bcae98');},
  draw(S){
    /* the open book on its rock; its pages turn when you touch it */
    const m=M(null,-1.7,.34,1.45,.5,.3,0);D(BOX,M(m,0,-.03,0,0,0,0,.5,.03,.33),'#8b4a5a');for(const s of[-1,1]){D(BOX,M(m,s*.24,.02,0,0,0,s*-.08,.22,.018,.29),'#fff9e8',{em:.3});for(let i=0;i<5;i++)D(BOX,M(M(m,s*.24,.02,0,0,0,s*-.08),0,.022,-.18+i*.09,0,0,0,.16,.002,.01),'#a08f74',{noCast:true});}
    const flip=S.flip&&T-S.flip<.9?(T-S.flip)/.9:0;if(flip)D(BOX,M(M(m,0,.04,0,0,0,flip*PI),.23,0,0,0,0,0,.22,.006,.29),'#fffef4',{em:.4});D(BOX,M(m,0,.04,0,0,0,0,.015,.01,.31),'#b5443a');
    /* the memory verse floats over the water on leaves */
    const words_=maskWords(MEMORY.text,MEMORY.level),rows=[words_.slice(0,4),words_.slice(4,7),words_.slice(7)];let n=0;
    rows.forEach((row,j)=>{const widths=row.map(w=>.24+w.length*.11),total=widths.reduce((a,b)=>a+b+.07,-.07);let x=.3-total/2;row.forEach((w,i)=>{const k=n++,wd=widths[i],hidden=w.includes('_'),pop=S.pop&&T-S.pop<.7&&hidden?sin((T-S.pop)/.7*PI)*.3:0;
      const px=x+wd/2,py=2.25-j*.48+(REDUCED?0:sin(T*1.2+k*.8)*.035)+pop,pz=-.5;tag(px,py,pz,wd,w,{size:200,h:.4,bg:hidden?'#dbe8d0':'#fff8e0',edge:hidden?'#7f9a6b':'#d9a441',em:.55});
      D(LEAF,M(null,x-.01,py+.1,pz+.02,1.2,0,.7,.09,.03,.13),'#77bd58',{em:.3,noCast:true});x+=wd+.07;});});
    for(let i=0;i<3;i++)koi(.5,-.1,-.13,i);butterfly(1.8,1.4,-.6,3,'#bfe6ff');person(null,2.95,1.2,{y:0,s:.85,ry:-1.1,dress:'#3f6f8f',wrap:'#f2bc55'});},
  taps(){const S=this.S;return[{p:[-1.7,.45,1.45],r:46,tap(){S.flip=T;beep(520,.25);beep(690,.2,.04,.2);burst([-1.7,.6,1.45],['#fff1c0','#ffe08a'],14,{g:0,v:.4,up:.5});setTimeout(()=>openScreen('bible'),REDUCED?0:800);}},
    {p:[.3,1.65,-.5],r:100,tap(){DO.hide();}}];},
  panel(){const l=MEMORY.level;return `<h2>Memory verse</h2><p>${MEMORY.ref} · ${['say it once as you read','every third word is hidden','every other word is hidden','only first letters are left'][l]}</p>
    <div class="row"><button class="btn go" data-do="hide">${l<3?'Hide more':'Start again'}</button>${l?'<button class="btn" data-do="showAll">Show all</button>':''}</div>
    <div class="kinds">${open_('bible','Continue · John 3:16')}${app_('a guided walk through today’s reading','Guide me')}${app_('today’s reading, just the text','Just read')}</div>`;}},

table:{name:'Devotional',line:'bread for today',hello:'Today’s reading is set out.',start:[-1.45,1.6],hour:'day',sky:{mid:'#f2c9a0',hor:'#ffe9c4',top:'#6fa6d8',k:.55},
  ground:ground_('#d8a877',0,-.2,2.6,2),grass:['#7a9a40','#d2c872'],hills:['#b5ad78','#b8a58a','#c4b2b0'],
  cam:{ty:1,dist:11.6,pitch:.4},drift:{rate:3,cols:['#fff1c0','#ffe08a'],size:.05,rise:true,k:0},cue:'Tap the candle to listen · tap a bowl to start there',
  avoid:(x,z)=>hyp(x/2.5,(z+.3)/1.9)<1,
  build(){path([[-1.6,5.4],[-2,3],[-1.8,1.5],[-.9,.8]]);olive(-3.9,-2.6,1.2);olive(4,-3,1.3);tree('fruit',-2.9,-4.6,1.1);tree('fruit',2.8,-4.9,1.2);cypress(-5,-6,1.8);cypress(5.2,-6,1.9);hut(3.6,-3.9,.95,'#6d4526');
    for(let i=0;i<26;i++){const x=-5+i*.4;D(PEBBLE,M(null,x,.16,-2.5,0,i,0,.24,.19,.2),tint('#d9b48a',.9+(i%3)*.06));}
    for(const x of[-1.75,1.75])for(const z of[-1.5,.1])D(CYL,M(null,x,0,z,0,0,0,.07,2.25,.07),'#7a5a3c');
    for(const z of[-1.5,.1])rod(null,[-1.85,2.25,z],[1.85,2.25,z],.055,'#7a5a3c');for(let i=0;i<7;i++)rod(null,[-1.75+i*.583,2.3,-1.65],[-1.75+i*.583,2.3,.25],.03,'#8b6a4e');
    for(let i=0;i<20;i++)canopy(-1.8+i*.19,2.38,-1.5+(i%3)*.14,.19,['#5a9a46','#72ae52'],16,.7,.09);
    for(const x of[-1.75,1.75])for(let i=0;i<8;i++)canopy(x,.4+i*.26,-1.5,.13,['#4f8f3f','#67a84c'],9,1,.08);
    D(BOX,M(null,0,.7,-.4,0,0,0,1.35,.06,.52),'#a9794c',{gloss:.2});D(BOX,M(null,0,.765,-.4,0,0,0,1.0,.006,.53),'#f2e6cc');for(const x of[-1.2,1.2])for(const z of[-.75,-.05])D(CYL,M(null,x,0,z,0,0,0,.07,.68,.07),'#6e4a33');
    for(const x of[-2.5,2.5]){D(POT,M(null,x,0,.3,0,0,0,.7),'#b5764a');canopy(x,.75,.3,.34,['#3f7f3a','#4d9444'],50,.9,.07);for(let i=0;i<7;i++)D(DOT,M(null,x+rnd(-.25,.25),.6+rnd(0,.4),.3+rnd(.1,.3),0,0,0,.07),'#ffd23c',{gloss:.6});}
    border(-3,2.6,.9,1,24,['gold','daisy','gold']);border(3,2.6,.9,1,24,['lavender','gold','daisy']);},
  draw(){for(let i=0;i<8;i++)for(let k=0;k<6;k++)D(DOT,M(null,-1.4+i*.4+(k%3-1)*.05,2.14-(k>>1)*.08-(k>2?.05:0),.14+sway(i),0,0,0,.05),'#7b4a8f',{gloss:.9});
    D(PUFF,M(null,-1,.86,-.55,0,.4,0,.26,.14,.18),'#d99a52',{rim:.4});D(CUP,M(null,1,.77,-.55,0,0,0,.8),'#c9b05a',{gloss:1,rim:.6});D(POT,M(null,.55,.76,-.7,0,0,0,.2),'#b5764a');
    /* the candle that reads to you */
    const loud=listen.on&&!REDUCED?abs(sin(T*9)*sin(T*3.7)):0;D(CYL,M(null,0,.76,-.55,0,0,0,.075,.36,.075),'#fff3d8',{em:.25});flame(0,1.2,-.55,listen.on?2+loud:1.4);dot_([0,1.28,-.53],hex('#ffcf6a'),listen.on?.75:.35,listen.on?1.1+loud*.6:.5,0);
    if(listen.on&&!REDUCED&&pass==='main'){listen.r=(listen.r||0)-1/30;if(listen.r<0){listen.r=.5;parts.push({p:[0,1.3,-.5],v:[Math.random()*.4-.2,.45,.1],g:0,life:2.2,age:0,c:hex('#ffe9a8'),s:.09,k:2});}}
    BOWLS.forEach(([name,x],i)=>{const on=listen.on&&listen.at===i;D(CUP,M(null,x,.77,-.08,0,0,0,on?.66+sin(T*5)*.04:.55),on?'#ffd15c':'#e8dcc4',{em:on?.6:0,gloss:.8});if(on)dot_([x,1.05,-.08],hex('#ffd15c'),.6,.5,0);tag(x,.55,.2,.7,name,{size:110,h:.22,bg:on?'#ffd15c':'#fff6df'});});
    person(null,2.15,.15,{ry:-.9,dress:'#c0604a',wrap:'#f4ead8'});cat(-2.2,0,-.55,.8);butterfly(1.2,1.7,.4,1,'#ffd27a');},
  taps(){return[{p:[0,1.15,-.55],r:40,tap(){DO.listen(listen.on?-1:0);}},...BOWLS.map(([,x],i)=>({p:[x,.85,-.08],r:30,tap(){DO.listen(i);}}))];},
  panel(){return `<h2>${DEVO.title}</h2><p>Today’s devotional · ${DEVO.ref}</p>${listen.on?`<blockquote>${LINES[listen.at]}</blockquote>`:''}<div class="row"><button class="btn go" data-do="listen" data-x="${listen.on?-1:0}">${listen.on?'Pause':'Listen'}</button>${open_('devotional','Open and read')}${PRAY('Pray with me')}</div>`;}},

prayer:{name:'Prayer',line:'the ones you carry',hello:'Hold a lantern to pray for them.',start:[1.05,2.1],hour:'dusk',sky:{top:'#1b1f5e',mid:'#6b4a9a',hor:'#f08a78',k:.55},
  ground:{h:(x,z)=>hyp(x/3.1,(z-.25)/1.9)<1?.02:z<-1.5?-.4:G.h(x,z),c:earth('#4c7a52','#86a060',paved(0,.4,2.6,1.6,'#a89478'))},grass:['#3f6b48','#98b070'],hills:['#4f5c86','#646a98','#8a80ae'],
  water:{level:-.12,pools:[[0,-.12,-7,13,5.6]]},cam:{ty:.85,dist:10.4,pitch:.42},drift:{rate:3,cols:['#ffd45e','#fff1a8'],size:.06,rise:true,k:0},cue:'Press and hold a lantern to pray',
  avoid:(x,z)=>hyp(x/2.9,(z-.25)/1.8)<1||z<-1.6,
  build(){path([[1.4,5.4],[1.7,3.2],[1.4,1.8],[.2,1.3]]);olive(-3.8,-.9,1.35);olive(3.9,-1,1.4);cypress(-4.6,.8,1.5);cypress(4.7,.6,1.6);
    for(let x=-5;x<=5;x+=.34)D(PEBBLE,M(null,x,-.04,-1.62+sin(x*2)*.08,0,x*5,0,.22,.13,.18),'#9a8f88');reeds(-3,-1.9,.7,30,-.15);reeds(3.1,-2,.7,30,-.15);
    mountains(-30,['#4a4a78','#5a5688','#6a6296'],null,7,6);border(-3.2,2.4,.8,1,22,['lavender','blue']);border(3.4,2.6,.8,.9,22,['lavender','daisy']);},
  draw(S){const d=F();
    /* lights already set on the water */
    for(let i=0;i<9;i++){const x=-5+i*1.25+sin(T*.2+i)*.3,z=-3.2-(i%4)*.9,y=-.07+sway(i)*.3;D(DISC,M(null,x,y,z,0,0,0,.14),'#6d4526');flame(x,y+.03,z,1.1);dot_([x,y+.12,z],hex('#ffcf6a'),.5,.5,0);}
    d.people.forEach((p,i)=>{const[x,z]=HANG[i],lit=p.last===TODAY,k=S.h?.id===p.id?S.h.k:0,up=lit?.32:k*.32,y=.72+up+sway(i)*.5;rod(null,[x,0,z-.16],[x,1.75,z-.16],.035,'#5a4632');rod(null,[x,1.75,z-.16],[x,y+.45,z],.012,'#3a2a22');
      lantern(x,y,z,lit||k>0,lit?'#ffe29a':'#ffc66a',1.6);dot_([x,y+.18,z],hex('#ffcf6a'),lit?.85:k*.9,lit?1.05:.3+k,0);tag(x,.36,z+.14,.82,p.name.toUpperCase(),{size:130,h:.27,bg:lit?'#ffe08a':'#fff6df'});});
    d.requests.slice(0,4).forEach((r,i)=>{if(r.answered)return;const[x,z]=CANDLE[i],k=S.h?.id===r.id?S.h.k:0;D(CYL,M(null,x,.02+k*.25,z,0,0,0,.09,.2,.09),'#fbf1d8',{em:.25});flame(x,.28+k*.25,z,1.2+k*1.4);dot_([x,.35+k*.25,z],hex('#ffcf6a'),.3+k*.6,.45+k*.8,0);
      if(S.req===r.id||k)tag(x,.66+k*.25,z,1.25,short(r.title,22),{size:84,h:.24,bg:'#ffe08a'});});
    /* released: an answered prayer goes up as a sky lantern */
    for(const s of S.sky||[]){const a=T-s.t,x=s.x+sin(a*.8)*.25,y=.5+a*a*.12+a*.3,z=s.z-a*.45;if(a<7){D(lathe([[.13,0],[.2,.18],[.17,.34],[.02,.4]],12),M(null,x,y,z),'#ffb45e',{em:.9,noCast:true});dot_([x,y+.15,z],hex('#ffcf6a'),.8,1.3,0);}}
    person(null,-2.7,1,{ry:.9,dress:'#4a5a8f',wrap:'#c9bdf2'});},
  taps(){const S=this.S,d=F();return[...d.people.map((p,i)=>({p:[HANG[i][0],.95,HANG[i][1]],r:40,id:p.id,
      ...(p.last===TODAY?{tap(){say_(`You prayed for ${p.name} today.`);}}:{hold:{s:1.5,label:'Praying for '+p.name,done(){p.last=TODAY;chime();burst([HANG[i][0],1.25,HANG[i][1]],['#ffe08a','#ffffff','#ffb45e'],34,{g:-1});UI.toast(`Prayed for ${p.name}`);paint();}},tap(){say_(`${p.name} · ${p.note}. Press and hold to pray.`);}})})),
    ...d.requests.slice(0,4).flatMap((r,i)=>r.answered?[]:[{p:[CANDLE[i][0],.22,CANDLE[i][1]],r:26,id:r.id,tap(){S.req=r.id;say_(r.title+'. Hold it when God answers.');paint();},hold:{s:2,label:'Answered · '+r.title,done(){DO.answered(r.id);}}}])];},
  panel(){const d=F(),n=d.people.filter(p=>p.last===TODAY).length,open=d.requests.filter(r=>!r.answered),r=open.find(x=>x.id===this.S.req);
    return `<h2>Praying for</h2><p>${n} of ${d.people.length} prayed for today · ${open.length} open requests</p><div class="row">${PRAY('Pray with me',1)}${r?`<button class="btn" data-do="answered" data-x="${r.id}">Mark answered</button>`:''}${open_('prayerlist','The whole list')}</div>`;}},

path:{name:'Plans',line:'one day, then the next',hello:'Take the next stone when you’re ready.',start:[1.3,2.6],hour:'day',sky:{top:'#2f6fd0',mid:'#7fbcf0',hor:'#cfe4fa',k:.8},
  ground:{h:(x,z)=>trailY(z)*clamp(1.35-abs(x)/6,0,1)+(abs(x)>3.5?G.h(x,z):0),c:earth('#5c9150','#a6b868',(c,x,z)=>mix3(c,hex('#b9ab90'),clamp((trailY(z)-2.4)*.8,0,1)*(1-clamp(abs(x)-2,0,1))))},grass:['#4f8044','#bcc870'],hills:['#6f9a80','#8aa4a8','#aebccc'],
  cam:{ty:2.1,dist:12,pitch:.27},drift:{rate:3,cols:['#ffffff','#eaf4ff'],size:.07},cue:'Mark today read and climb',
  avoid:(x,z)=>TRAIL.some(([a,b])=>hyp(x-a,z-b)<.45),
  build(){path([[.3,5.4],[0,3.4],[TRAIL[0][0],TRAIL[0][1]]]);for(let i=0;i<34;i++){const s=i%2?1:-1,x=s*rnd(2.3,6.5),z=rnd(-7,2.5);pine(x,z,rnd(.7,1.35),PLACES.path.ground.h(x,z)-.05);}
    for(let i=0;i<30;i++){const x=rnd(-4,4),z=rnd(-6,2);if(PLACES.path.avoid(x,z))continue;rock(x,z,rnd(.08,.22),PLACES.path.ground.h(x,z)-.05,'#b8b4ac');}
    const[sx,sz]=TRAIL[13];cross_(sx,PLACES.path.ground.h(sx,sz)+.1,sz-.5,1.2);mountains(-24,['#5a74a8','#6e88b8','#4c6498'],'#ffffff',7,13);border(-2.4,2.9,.8,.8,20,['daisy','blue','gold']);border(2.8,2.9,.8,.8,20,['daisy','blue']);},
  draw(S){const p=plan(),g=PLACES.path.ground.h;
    TRAIL.forEach(([x,z],i)=>{const done=p.done.includes(i),now=i===p.next,y=g(x,z),lit=S.litT&&S.lit===i&&T-S.litT<1?sin((T-S.litT)*PI)*.18:0;
      D(PEBBLE,M(null,x,y+.06+lit,z,0,i*2,0,.34,.11,.27),done?'#f2bc55':now?'#fff6df':'#c4bcae',{em:done?.3:now?.45:0,rim:.5});tag(x+.3,y+.3,z+.14,.32,''+(i+1),{size:250,h:.25,bg:done?'#ffe08a':'#fff6df'});
      if(now){dot_([x,y+.45,z],hex('#fff1b0'),.45+.2*sin(T*3),.8,0);lantern(x-.4,y+.02,z,true);}});
    const[cx,cz]=TRAIL[min(p.next,13)],flagY=g(cx,cz);rod(null,[cx+.45,flagY,cz-.1],[cx+.45,flagY+.9,cz-.1],.025,'#6d4526');D(BOX,M(null,cx+.67,flagY+.78,cz-.1,0,REDUCED?0:sin(T*3)*.3,0,.2,.12,.008),'#8d6fb0',{em:.4});
    sheep(-2.3,1.6,1.4,true);butterfly(2,1.5,1,2,'#ffd27a');},
  taps(){const p=plan(),g=PLACES.path.ground.h;return TRAIL.map(([x,z],i)=>({p:[x,g(x,z)+.2,z],r:26,tap(){if(i===p.next)return DO.read();beep(500+i*30,.2);openScreen('plans');}}));},
  panel(){const p=plan(),done=p.next>=p.days;return `<h2>${p.name}</h2><p>${done?'You’ve walked this stretch.':`Day ${p.next+1} · John ${p.next+1}`}${p.behind?` · ${p.behind} behind`:''}</p><div class="row">${done?'':'<button class="btn go" data-do="read">Mark read</button>'}${p.behind?'<button class="btn" data-do="caught">I’ve caught up</button>':''}${open_('plans','All plans')}</div>`;}},

stones:{name:'Remembrance',line:'what God has done',hello:'These stones remember, so you don’t have to.',start:[-.1,1.7],hour:'day',sky:{top:'#6a78c0',mid:'#f0b890',hor:'#ffd99a',k:.8},
  ground:{h:(x,z)=>abs(z+2.1)<.95&&abs(x)<14?-.32:G.h(x,z),c:earth('#5f9448','#98b05a',(c,x,z)=>abs(z+2.1)<1.2?mix3(c,hex('#d8b88a'),.85):paved(0,.1,2.4,1.4,'#c9ae84')(c,x,z))},grass:['#5c8438','#d0c468'],hills:['#9a8860','#a8887c','#b89aa6'],
  water:{level:-.1,pools:[-9,-6,-3,0,3,6,9].map(x=>[x,-.1,-2.1,2.4,.9])},cam:{ty:.8,dist:10.6,pitch:.44},drift:{rate:5,cols:['#ffd58a','#ffb45e'],size:.05,rise:true,k:0},cue:'Tap a stone to read its story',
  avoid:(x,z)=>abs(z+2.1)<1.3||hyp(x/2.5,(z-.1)/1.5)<1,
  build(){path([[-1.4,5.4],[-2.2,3],[-2,1.5]]);for(let i=0;i<46;i++)rock(rnd(-8,8),-2.1+(i%2?1:-1)*rnd(.95,1.2),rnd(.07,.18),-.08);
    for(let i=0;i<5;i++)D(PEBBLE,M(null,-.2+(i%2)*.3,-.14,-2.75+i*.33,0,i,0,.24,.1,.18),'#bcae98');reeds(-3,-1.1,.8,34);reeds(3.2,-3,.8,34);tree('acacia',-3.9,-4.6,1.25);tree('acacia',4,-4.4,1.35);olive(-4,.2,1.1);olive(4.1,0,1.2);
    mountains(-30,['#8a6a88','#9c7a8c','#7a608a'],null,7,5.5);border(-3,2.5,.8,1,20,['gold','daisy']);border(3,2.5,.8,1,20,['gold','daisy','tulip']);},
  draw(S){const d=F();
    d.stones.slice(0,6).forEach((s,i)=>{const[x,z]=STONES[i],sel=S.sel===s.id,lift=sel?.16+sin(T*2.4)*.035:0,h=.6+(i%2)*.14;
      D(PEBBLE,M(null,x,.05,z,0,i*3,0,.45,.12,.36),'#a89c8c',{rim:.3});D(PEBBLE,M(null,x,.12+h*.8+lift,z,0,i*1.3+(sel?sin(T)*.3:0),0,.36,h,.27),['#eee6da','#d8d0c6','#e4dacb'][i%3],{rim:sel?.9:.45,em:sel?.22:0});
      tag(x,.3,z+.42,1.15,short(s.title,20),{size:70,h:.27,bg:sel?'#ffd15c':'#fff6df'});if(sel||s.rejoiced){dot_([x,.7+lift,z+.2],hex('#ffd58a'),sel?.55:.3,1.1,0);}if(s.rejoiced&&pass==='main'&&Math.random()<.05)burst([x,1.2,z],['#ffd23c','#ff8fb3'],3,{v:.3});});
    littleBird(2.2,.05,1,-.6,'#e0785f');butterfly(-1,1.4,-.8,1,'#ffd27a');
    if(env.night<.7)for(let i=0;i<5;i++){const t=T*.4+i*1.7,x=((t*1.3+i*2.3)%18)-9,y=2.6+sin(t*2+i)*.3+i*.2,f=sin(T*8+i)*.6;for(const s of[-1,1])D(LEAF,M(null,x+s*.14,y,-6-i*.4,0,0,s*f,.05,.02,.17),'#fff4e8',{em:.5,noCast:true});}},
  taps(){const S=this.S;return F().stones.slice(0,6).map((s,i)=>({p:[STONES[i][0],.65,STONES[i][1]],r:42,tap(){S.sel=S.sel===s.id?null:s.id;beep(392+i*60,.5);if(S.sel)burst([STONES[i][0],.9,STONES[i][1]],['#ffd58a','#fff1c0'],16,{g:-1,v:.5});paint();}}));},
  panel(){const s=F().stones.find(x=>x.id===this.S.sel);return s?`<h2>${esc(s.title)}</h2><blockquote>${esc(s.story)}</blockquote><div class="row"><button class="btn go" data-do="rejoice">${s.rejoiced?'Rejoicing':'Rejoice'}</button>${app_('celebrate this one again','Celebrate again')}${open_('remembrance','Open the wall')}</div>`
    :`<h2>Wall of Remembrance</h2><p>${F().stones.length} stories of answered prayer and faithfulness.</p><div class="row">${open_('remembrance','Open the wall',1)}${app_('write a testimony','Write story')}${app_('speak a testimony','Speak')}</div>`;}},

chapel:{name:'Sermon',line:'hear it, keep it',hello:'Pull the bell when church begins.',start:[1.9,2.1],hour:'day',sky:{mid:'#a8b8e8',hor:'#ffdfc0',k:.45},
  ground:ground_('#d3bc94',0,.2,2.2,2.2),grass:['#5c8c48','#b8c870'],hills:['#86a878','#8a9ca0','#a8aec4'],
  cam:{ty:1.8,dist:12.8,pitch:.3},drift:{rate:3,cols:['#c9b0ff','#ffd27a','#8fd0ff'],size:.05,k:2},cue:'Pull the bell rope down · tap a window',
  avoid:(x,z)=>hyp(x/2.6,(z+1.4)/1.8)<1,
  build(){path([[.6,5.4],[0,3],[0,-.4]]);olive(-3.8,-1,1.2);olive(3.9,-.8,1.15);cypress(-3.2,-3.6,2);cypress(3.3,-3.6,2.1);cypress(-4.4,-4.4,1.7);cypress(4.6,-4.4,1.7);stoneWall(-6,-2.6,-2.4);stoneWall(2.6,6,-2.4);mountains(-32,['#8a96b8','#9aa6c4'],'#ffffff',6,7);
    D(BOX,M(null,0,1.05,-2,0,0,0,1.7,1.05,.75),'#fbf5e8',{rim:.2});for(const s of[-1,1])D(BOX,M(null,s*.92,2.47,-2,0,0,-s*.52,1.12,.055,.9),'#8a4f46',{gloss:.3});
    for(let i=0;i<8;i++)D(BOX,M(null,0,2.1+i*.11,-1.27,0,0,0,1.5-i*.19,.06,.01),'#fbf5e8');
    D(BOX,M(null,0,3.15,-2.1,0,0,0,.45,.5,.4),'#fbf5e8');D(BOX,M(null,0,3.2,-1.69,0,0,0,.3,.36,.01),'#3a2a22');D(BEAK,M(null,0,3.65,-2.1,0,PI/4,0,.75,.95,.75),'#8a4f46');cross_(0,4.45,-2.1,.6,'#d9a441');
    D(BOX,M(null,0,.55,-1.24,0,0,0,.34,.55,.02),'#6d4526');D(ARC,M(null,0,1.1,-1.23,0,0,0,.37,.37,.2),'#d9c9a8');D(DISC,M(null,0,1.75,-1.235,PI/2,0,0,.2),'#f2bc55',{em:.7});
    for(let i=0;i<3;i++)D(BOX,M(null,0,.03+i*.001,-.95+i*.22,0,0,0,.5+i*.12,.035-i*.008,.11),'#cfc3ac');
    border(-2.8,2.4,.9,1.1,26,['lavender','daisy','blue']);border(2.9,2.4,.9,1.1,26,['tulip','daisy','gold']);},
  draw(){const dt=1/30;bellS.v+=(-bellS.a*22-bellS.v*1.4)*dt;bellS.a+=bellS.v*dt;const bm=M(null,0,3.55,-1.62,0,0,bellS.a);D(BELL,M(bm,0,-.56,0),'#d9a441',{gloss:1,em:.12});BALL(bm,0,-.56-.02,bellS.v*.02,.06,.06,.06,'#8a6a2a');
    /* the rope you pull */
    const px=.62,low=.95-bellS.pull*.5;rod(null,[.3,3.4,-1.6],[px,low,-.85],.022,'#c9a45a');D(PUFF,M(null,px,low-.06,-.85,0,0,0,.1,.16,.1),'#b5443a');dot_([px,low-.06,-.83],hex('#ffd27a'),.3+.2*sin(T*3),.55,0);
    /* past sermons, one window each */
    F().sermons.slice(0,3).forEach((s,i)=>{const x=[-1.15,1.15,-.62][i],y=[1.05,1.05,1.2][i],w=i<2?.24:.13;D(BOX,M(null,x,y,-1.235,0,0,0,w,.4,.012),['#8d86d6','#e8915a','#5ab0c4'][i],{em:.55+sway(i*3),gloss:1});D(ARC,M(null,x,y+.4,-1.23,0,0,0,w,w,.15),'#d9c9a8');
      if(i<2){tag(x,y-.58,-1.18,.82,s.title,{size:76,h:.19});dot_([x,y,-1.1],hex(['#b7a8ff','#ffbf80'][i]),.25,1.2,0);}});
    person(null,-2.1,.1,{ry:.6,dress:'#2f4a6f',band:'#f4ead8',hat:'#3a2a22'});person(null,2.1,.5,{ry:-.7,dress:'#e0655f',wrap:'#f2bc55',s:.9});person(null,2.55,.75,{ry:-.7,dress:'#4f8fd8',s:.6});
    butterfly(-2,1.6,.8,3,'#ffffff');},
  taps(){return[{p:[.62,.9,-.85],r:40,pull:{done(){DO.ring();}},tap(){say_('Pull the rope down.');}},{p:[0,3.3,-1.62],r:34,tap(){bellS.v+=3.5;[523,392].forEach((f,i)=>beep(f,1.1,.07,i*.3));}},
    ...[-1.15,1.15,-.62].map((x,i)=>({p:[x,1.1,-1.23],r:30,tap(){const s=F().sermons[i];beep(660+i*80,.4);burst([x,1.4,-1.1],['#c9b0ff','#ffd27a','#8fd0ff'],18,{g:-1,v:.5,up:.7});UI.toast('In the app: opens “'+s.title+'”');}}))];},
  panel(){return `<h2>Sermon</h2><p>Scripture, key points and notes, gathered for you.</p><div class="row">${open_('sermon','Record a sermon',1)}</div>`;}}
};
function littleBird(x,y,z,ry,col){const m=M(null,x,y+(REDUCED?0:abs(sin(T*4+x))*.03),z,0,ry,0);BALL(m,0,.09,0,.085,.085,.11,col,{rim:.5});BALL(m,0,.18,.07,.065,.065,.065,col,{rim:.5});D(BEAK,M(m,0,.175,.13,PI/2,0,0,.022,.06,.022),'#f2a33a');for(const s of[-1,1])BALL(m,s*.035,.2,.125,.012,.014,.01,'#17101a',{rim:0});}
for(const k in PLACES)PLACES[k].S={};
const ORDER=Object.keys(PLACES);
