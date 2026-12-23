'use strict';
/* Eight places in one valley. build() is scenery that never changes (baked once);
   draw() is what moves or reacts to your data. taps() is what a finger can touch. */
const ICON={
 morning:'<path d="M3 17h18M6 21h12M7 17a5 5 0 0 1 10 0M12 5v4M5 9l2 2M19 9l-2 2"/>',
 word:'<path d="M12 6C10 4.500 6.500 4 3.500 5v13c3-1 6.500-.5 8.500 1 2-1.500 5.500-2 8.500-1V5c-3-1-6.500-.5-8.500 1zM12 6v13"/>',
 table:'<path d="M3 10h18M5 10v9M19 10v9M9 10V7a3 3 0 0 1 6 0v3"/>',
 prayer:'<path d="M9 4h6M12 4v3M8 7h8l1 4v7H7v-7zM7 21h10M12 11v4"/>',
 path:'<path d="M3 20l6-11 4 6 3-4 5 9zM9 9V3l4 2-4 2"/>',
 stones:'<path d="M5 20h14l-2-5H7zM8 15l1.500-4h5L16 15M10.500 11l.5-3h2l.5 3"/>',
 chapel:'<path d="M12 2v6M9.500 4.500h5M5 21v-9l7-4 7 4v9zM10 21v-5h4v5"/>',
 circle:'<path d="M12 4c1 4 5 5 5 9a5 5 0 0 1-10 0c0-2 1-3 2-4 0 2 1 2 2 2-1-3 0-5 1-7zM4 21l16-3M4 18l16 3"/>',
 map:'<path d="M3 6l6-2.500 6 2.500 6-2.500V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',
 moon:'<path d="M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z"/>',
 sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100"/>',
 dawn:'<path d="M3 18h18M7 18a5 5 0 0 1 10 0M12 4v6M9 7l3-3 3 3"/>',
 dusk:'<path d="M3 17h18M6 21h12M7 17a5 5 0 0 1 10 0M12 5v4M5 9l2 2M19 9l-2 2"/>',
 sound:'<path d="M4 9.500h3.500L13 5v14l-5.500-4.500H4zM16.500 9a4 4 0 0 1 0 6M19 6.500a8 8 0 0 1 0 11"/>',
 mic:'<path d="M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M8.500 21h7"/>'};
const ic=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]||''}</svg>`;

/* ---------- shapes of this valley ---------- */
const POT=lathe([[.02,0],[.2,0],[.38,.2],[.4,.45],[.28,.62],[.18,.68],[.23,.74],[.02,.74]],22);
const CUP=lathe([[.02,0],[.16,0],[.06,.05],[.05,.2],[.18,.3],[.2,.48],[.17,.48],[.02,.34]],18);
const rolling=(amp,flat=7)=>(x,z)=>{const far=max(0,hyp(x*.8,z*.7)-flat);return min(far*far*.012*amp*(1+.6*sin(x*.3)+.4*sin(z*.4+x*.2)),3.5*amp);};
const earth=(a,b,extra)=>(x,z)=>{const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);let c=mix3(hex(a),hex(b),n);const f=sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9);c=c.map(v=>v*(1+f*.035));return extra?extra(c,x,z):c;};
const paved=(cx,cz,rx,rz,col)=>(c,x,z)=>mix3(c,hex(col),clamp((1.15-hyp((x-cx)/rx,(z-cz)/rz))*3,0,1));
const tag=(x,y,z,w,text,o={})=>board(null,x,y,z,w,o.h||.24,[[text,o.size||92]],{bg:o.bg||'#fff6df',ink:o.ink||'#3a2a1a',edge:o.edge||'#7a5230',ry:o.ry||0,em:.25});
const sway=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
const short=(s,n=14)=>s.length>n?s.slice(0,n-1)+'…':s;
/** An olive: a twisted grey trunk and a low silver-green crown. */
function olive(x,z,s=1){const m=M(null,x,0,z,0,x*3+z,0,s);const t=(a,b,r)=>rod(m,a,b,r,'#8b7560',{rim:.3});
  t([0,0,0],[.12,.55,.05],.2);t([.12,.5,.05],[-.1,1.05,0],.15);t([-.1,1,0],[-.6,1.5,.1],.08);t([-.1,1,0],[.55,1.55,-.1],.09);
  for(const[a,b,c,r]of[[-.65,1.65,.1,.5],[.6,1.7,-.1,.55],[0,1.95,0,.62]]){D(BLOB,M(m,a,b,c,0,a*4,0,r,r*.62,r),'#7f9a6b',{rim:.4,wind:.01});for(let i=0;i<34;i++){const d=sphereDir(.45);D(LEAF,M(m,a+d[0]*r,b+d[1]*r*.62,c+d[2]*r,d[1],i*2.4,0,.05,.02,.11),i%3?'#9db488':'#c1cfa8',{rim:.4,noCast:true});}}}
function cypress(x,z,s=1){rod(null,[x,0,z],[x,.3*s,z],.07*s,'#6e4a33');D(lathe([[.02,0],[.3,.12],[.36,.45],[.3,.95],[.17,1.4],[.02,1.8]],12),M(null,x,.2*s,z,0,0,0,s),'#3f6b47',{rim:.35});}
function sheep(x,z,ry,graze){const m=M(null,x,0,z,0,ry,0),n=graze?abs(sin(T*1.3+x))*.14:0;for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])rod(m,[a*.11,0,b*.17],[a*.11,.24,b*.17],.035,'#3f342c');
  D(BLOB,M(m,0,.38,0,0,0,0,.25,.23,.33),'#f6efe2',{rim:.7});D(BLOB,M(m,0,.52-n,.34,0,1,0,.13,.14,.14),'#4a3d33',{rim:.3});D(BLOB,M(m,0,.64-n,.3,0,0,0,.11,.08,.11),'#f6efe2',{rim:.6});
  for(const s of[-1,1]){BALL(m,s*.14,.55-n,.32,.07,.03,.04,'#4a3d33');BALL(m,s*.05,.55-n,.46,.018,.022,.012,'#fff',{em:1,noCast:true});}}
function lantern(x,y,z,lit,c='#ffd27a'){D(CYL,M(null,x,y,z,0,0,0,.13,.04,.13),'#6d4526');D(BOX,M(null,x,y+.17,z,0,0,0,.085,.13,.085),lit?c:'#8a8fa8',{em:lit?.95:.05,gloss:1});
  for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])D(BOX,M(null,x+a*.09,y+.17,z+b*.09,0,0,0,.012,.14,.012),'#6d4526');D(BEAK,M(null,x,y+.3,z,0,PI/4,0,.17,.13,.17),'#6d4526');D(RING,M(null,x,y+.45,z,0,0,0,.05,.05,.1),'#6d4526');}
const flame=(x,y,z,s=1)=>{const f=REDUCED?1:1+sin(T*9+x*7)*.15;D(BEAK,M(null,x,y,z,0,0,sin(T*7+x)*.08,.045*s,.14*s*f,.045*s),'#ffb43c',{em:1,noCast:true});};
const cross_=(x,y,z,s,c='#7a5230')=>{D(BOX,M(null,x,y+.5*s,z,0,0,0,.055*s,.55*s,.055*s),c);D(BOX,M(null,x,y+.72*s,z,0,0,0,.3*s,.055*s,.055*s),c);};
function stoneWall(x0,x1,z){for(let x=x0;x<=x1;x+=.38){D(PEBBLE,M(null,x,.14,z,0,x*7,0,.24,.17,.19),tint('#c9bda8',1-((x*7)%1+1)%1*.12),{rim:.2});D(PEBBLE,M(null,x+.19,.38,z,0,x*3,0,.2,.14,.17),'#bcae98',{rim:.2});}}
const around=(greens=true)=>{olive(-3.6,-3.4,1.1);olive(4,-4.2,1.2);cypress(-5,-7,1.6);cypress(-4.3,-7.6,1.3);cypress(5.2,-6.8,1.7);tree('oak',-6,-10,1.2);tree('blossom',2.2,-10,1.1);
  if(greens){border(-3,2.7,.9,1.1,28,['lavender','daisy','blue','daisy']);border(3,2.7,.9,1.1,28,['gold','daisy','lavender']);bush(-3.4,-.6,.4);bush(3.4,-.4,.4);}};
const G={h:rolling(.7,8),c:earth('#77a94e','#afc665')};
const GRASS=['#628f3e','#c9d878'],HILLS=['#96b88a','#94aea6','#b1b9cd'];
const ground_=(col,px,pz,rx,rz)=>({h:G.h,c:earth('#77a94e','#afc665',paved(px,pz,rx,rz,col))});
const LAMPS=Array.from({length:7},(_,i)=>{const a=(i-3)/3;return[a*2.35,-1.55+a*a*1.5];});
const HANG=[[-1.6,-.9],[1.6,-.9],[-1.05,.55],[1.05,.55],[0,-1.75],[-2.1,.6],[2.1,.6]];
const STONES=[[-.95,.45],[.95,.45],[-1.75,-.35],[1.75,-.35],[-.8,1.6],[.8,1.6]];
const SEATS=[[-1.55,-.35],[1.55,-.35],[-1.05,1.05],[1.05,1.05],[0,-1.55]];
const STEPS=[[-.2,2.1],[-1.05,1.55],[-1.45,.8],[-.9,.15],[0,-.15],[.9,-.45],[1.4,-1.1],[.85,-1.75],[0,-2.05]];
const stepY=i=>i<5?0:(i-4)*.2;

const PLACES={
morning:{name:'Morning',line:'where today begins',hello:'Good to see you. Start wherever you like.',start:[.15,1.5],ground:ground_('#d9c096',0,.5,1.5,2.4),grass:GRASS,hills:HILLS,
  avoid:(x,z)=>abs(x)<.5,
  build(){path([[.4,5.4],[0,3],[.15,1],[-.1,-.6],[.2,-2.4],[0,-4.6]]);around();stoneWall(-6,-1.1,-3.2);stoneWall(1.1,6,-3.2);
    // the far hill, and the cross on it
    D(PUFF,M(null,0,-.7,-12,0,0,0,5.5,2.5,2.6),'#8fb472',{rim:.3});cross_(0,1.75,-11.6,1.7);
    for(const s of[-1,1]){D(CYL,M(null,s*1.05,0,-3.2,0,0,0,.17,1.5,.17),'#c9bda8');D(PEBBLE,M(null,s*1.05,1.55,-3.2,0,0,0,.22,.14,.22),'#bcae98');}},
  draw(){const w=week();crest(0,-3.3,'MORNING','where today begins',{w:2,lift:1.6});
    w.forEach((day,i)=>{const[x,z]=LAMPS[i];rod(null,[x,0,z],[x,.62,z],.035,'#6d4526');lantern(x,.62,z,day.on);tag(x,.3,z+.07,.24,day.name,{size:240,h:.17,bg:i===6?'#ffd15c':'#fff6df'});});
    sheep(-2.2,.9,1.2,true);sheep(2.35,1.35,-2,true);sheep(1.9,.4,-1,false);
    person(null,-1.3,.45,{ry:.7,dress:'#8a5a9f',band:'#f4ead8',hat:'#d9b46a'});butterfly(-1.6,1.6,-1.4,1,'#ffd27a');butterfly(2,1.2,1.6,2,'#ffffff');},
  taps(){return[[[0,.8,1.5],1,null],...LAMPS.map(([x,z])=>[[x,.8,z],26,()=>UI.go('week',{})]),[[-1.3,1,.45],34,()=>UI.go('quiet',{step:0})]].slice(1);}},

word:{name:'Word',line:'read, and stay a while',hello:'The page is where you left it.',start:[-1.5,1.6],ground:ground_('#c9b78e',0,-.4,2.1,1.7),grass:GRASS,hills:HILLS,
  pools:[[3.2,.045,.8,1.15,2.6]],avoid:(x,z)=>hyp((x-3.2)/1.3,(z-.8)/2.8)<1||hyp(x/1.4,(z+.6)/1.2)<1,
  build(){path([[-1.2,5.4],[-1.5,3],[-1.2,1.3],[-.4,.3]]);olive(0,-2.75,1.95);around(false);border(-3,2.6,.9,1.1,28,['lavender','blue','daisy']);
    for(let i=0;i<22;i++){const a=i/22*TAU;D(PEBBLE,M(null,3.2+cos(a)*1.17,.05,.8+sin(a)*2.62,0,a,0,.19,.11,.15),'#c9bda8');}
    D(BOX,M(null,0,.45,-.55,0,0,0,.34,.45,.26),'#cfc3ac',{rim:.3});D(BOX,M(null,0,.06,-.55,0,0,0,.55,.07,.45),'#bcae98');D(BOX,M(null,0,.93,-.55,.42,0,0,.66,.05,.42),'#c2b49b');
    D(POT,M(null,-1.7,0,-.9,0,0,0,.75),'#b5764a');D(POT,M(null,-2.15,0,-.35,0,0,0,.55),'#c9906a');
    for(const x of[-1.72,-1.66])rod(null,[x,.45,-.9],[x-.1,.95,-.9],.05,'#f2e2bc');
    D(CYL,M(null,1.55,0,-1.2,0,0,0,.5,.3,.5),'#cfc3ac');mushroom(-2.5,.9,.1);},
  draw(){crest(-1.8,-1.9,'BIBLE','read, and stay a while',{w:1.6,lift:1.55});
    for(const s of[-1,1]){D(BOX,M(null,s*.29,1.02,-.53,.42,0,s*-.07,.28,.022,.34),'#fff9e8',{em:.3});for(let i=0;i<5;i++)D(BOX,M(M(null,s*.29,1.02,-.53,.42,0,s*-.07),0,.026,-.2+i*.1,0,0,0,.2,.003,.012),'#a08f74',{noCast:true});}
    D(BOX,M(null,0,1.06,-.5,.42,0,0,.018,.012,.36),'#b5443a');tag(0,.45,-.27,1.25,short(F().last.toUpperCase(),18),{size:76});
    person(null,1.55,-1.2,{y:.05,s:.85,ry:-.5,dress:'#3f6f8f',wrap:'#f2bc55'});
    if(!REDUCED&&rnd()<.06)parts.push({p:[rnd(-.4,.4),1.2,-.5],v:[rnd(-.1,.1),rnd(.2,.45),0],g:0,life:2.4,age:0,c:hex('#ffe6a8'),s:.07,k:2});
    butterfly(1.6,1.5,-.8,3,'#bfe6ff');koi(3.1,.3,.07,0);},
  taps(){return[[[0,1.05,-.55],60,()=>openReader(F().last)],[[1.55,.9,-1.2],36,()=>UI.go('study',{ref:F().last,step:0})],[[-1.9,.4,-.6],38,()=>UI.go('books',{})]];}},

table:{name:'Table',line:'bread for today',hello:'Today’s reading is set out.',start:[-2,1.6],ground:ground_('#cdae84',0,-.3,2.5,1.8),grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.5,(z+.4)/1.9)<1,
  build(){path([[-1.6,5.4],[-2,3],[-1.8,1.4],[-.9,.7]]);around();hut(3.3,-3.4,.9,'#6d4526');
    for(const x of[-1.5,1.5])for(const z of[-1.35,.15])D(CYL,M(null,x,0,z,0,0,0,.065,2.05,.065),'#7a5a3c');
    for(const z of[-1.35,.15])rod(null,[-1.6,2.05,z],[1.6,2.05,z],.05,'#7a5a3c');for(let i=0;i<6;i++)rod(null,[-1.5+i*.6,2.09,-1.5],[-1.5+i*.6,2.09,.3],.03,'#8b6a4e');
    for(let i=0;i<16;i++)canopy(-1.55+i*.21,2.15,-1.35+(i%3)*.12,.17,['#5a9a46','#72ae52'],14,.7,.09);
    for(const x of[-1.5,1.5])for(let i=0;i<7;i++)canopy(x,.4+i*.27,-1.35,.12,['#4f8f3f','#67a84c'],8,1,.08);
    D(BOX,M(null,0,.68,-.5,0,0,0,1.15,.055,.45),'#a9794c',{gloss:.2});for(const x of[-1,1])for(const z of[-.8,-.2])D(CYL,M(null,x,0,z,0,0,0,.065,.65,.065),'#6e4a33');
    D(BOX,M(null,0,.32,.3,0,0,0,1.05,.04,.14),'#8b6a4e');for(const x of[-.9,.9])D(BOX,M(null,x,.15,.3,0,0,0,.05,.16,.1),'#6e4a33');},
  draw(){crest(0,-2.7,'DEVOTIONAL','bread for today',{w:2,lift:1.9});
    for(let i=0;i<6;i++)for(let k=0;k<6-i;k++)D(DOT,M(null,-.9+i*.34+(k%3-1)*.05,1.95-(k>>1)*.08-(k>2?.05:0),.17,0,0,0,.05),'#7b4a8f',{gloss:.9});
    D(PUFF,M(null,-.55,.8,-.45,0,.4,0,.24,.13,.17),'#d99a52',{rim:.4});D(PUFF,M(null,-.82,.77,-.66,0,1,0,.17,.1,.13),'#c98a46',{rim:.4});
    D(CUP,M(null,.1,.73,-.42,0,0,0,.8),'#c9b05a',{gloss:1,rim:.6});D(BOX,M(null,.55,.745,-.5,0,-.15,0,.24,.012,.17),'#fff9e8',{em:.2});
    D(POT,M(null,.9,.73,-.55,0,0,0,.22),'#b5764a');flame(.9,.9,-.55,1.3);D(DOT,M(null,-.2,.76,-.25,0,0,0,.05),'#ffa52e',{gloss:.6});
    tag(0,.5,.47,1.5,short(DEVO.title.toUpperCase(),20),{size:66});person(null,1.95,.1,{ry:-.8,dress:'#c0604a',wrap:'#f4ead8'});cat(-2.3,0,-.3,.7);},
  taps(){return[[[0,.85,-.45],64,()=>UI.go('devotional',{})],[[1.95,1,.1],34,()=>UI.go('write',{kind:'Devotional',ref:DEVO.ref})]];}},

prayer:{name:'Prayer',line:'the ones you carry',hello:'One lantern for each person. Tap to pray.',start:[.1,2.1],ground:ground_('#c2ac8c',0,-.3,2.4,2),grass:['#5c8a46','#b4cc7c'],hills:HILLS,
  avoid:(x,z)=>HANG.some(([a,b])=>hyp(x-a,z-b)<.35),
  build(){path([[.3,5.4],[0,3],[0,1.2],[0,-.4]]);olive(-2.9,-1.8,1.35);olive(2.9,-1.9,1.4);around(false);stoneWall(-6,6,-2.85);border(-2.9,2.6,.8,1,26,['lavender','blue','lavender','daisy']);border(2.9,2.6,.8,1,26,['lavender','daisy','blue']);
    // the kneeling stone
    D(PEBBLE,M(null,0,.14,-.45,0,.4,0,.55,.24,.4),'#bcae98',{rim:.4});},
  draw(){const d=F();crest(0,-3,'PRAYER','the ones you carry',{w:2,lift:1.55});
    d.people.slice(0,7).forEach((p,i)=>{const[x,z]=HANG[i],lit=p.last===TODAY,y=.72+sway(i)*.6;rod(null,[x,0,z-.14],[x,1.35,z-.14],.028,'#5a4632');rod(null,[x,1.35,z-.14],[x,1.3,z],.02,'#5a4632');lantern(x,y,z,lit);tag(x,.34,z+.12,.6,short(p.name.toUpperCase(),9),{size:120,h:.18,bg:lit?'#ffe08a':'#fff6df'});});
    openReq().slice(0,6).forEach((r,i)=>{const x=-.42+(i%3)*.42,z=-.62+(i/3|0)*.34;D(CYL,M(null,x,.33,z,0,0,0,.05,.14,.05),'#fbf1d8',{em:.2});flame(x,.47,z,.8);});
    if(d.requests.some(r=>r.answered===TODAY)&&!REDUCED&&rnd()<.4)parts.push({p:[rnd(-.3,.3),.6,-.45],v:[rnd(-.1,.1),rnd(.6,1.1),0],g:0,life:3,age:0,c:hex('#ffe29a'),s:rnd(.1,.2),k:2});
    person(null,-2.35,1.3,{ry:.9,dress:'#4a5a8f',wrap:'#c9bdf2'});},
  taps(){return[...F().people.slice(0,7).map((p,i)=>[[HANG[i][0],.9,HANG[i][1]],34,()=>UI.go('person',{id:p.id})]),[[0,.45,-.45],44,()=>startPrayer()]];}},

path:{name:'Path',line:'one day, then the next',hello:'No catching up needed. Take the next stone.',start:[1.1,1.8],ground:{h:G.h,c:earth('#7cae4f','#b9c96a')},grass:GRASS,hills:HILLS,
  avoid:(x,z)=>STEPS.some(([a,b])=>hyp(x-a,z-b)<.5),
  build(){path([[.3,5.4],[-.1,3],[-.2,2.3]]);around();for(let i=5;i<STEPS.length;i++){const[x,z]=STEPS[i];D(CYL,M(null,x,0,z,0,0,0,.42,stepY(i)+.02,.42),'#9a8a74',{rim:.2});D(PEBBLE,M(null,x,stepY(i)*.4,z,0,i,0,.55,stepY(i)*.55+.05,.55),'#8fae5c',{rim:.3});}
    D(PUFF,M(null,0,-.3,-4.6,0,0,0,3.4,2.6,1.5),'#8aab68',{rim:.3});D(PUFF,M(null,-2.6,-.4,-5,0,0,0,2,1.8,1.3),'#97b374',{rim:.3});D(PUFF,M(null,2.7,-.4,-5,0,0,0,2.2,2,1.3),'#97b374',{rim:.3});cross_(.2,2.15,-4.3,.8);},
  draw(){const p=plan();crest(-1.75,-2.3,'PLANS',p?short(p.name,22):'choose a journey',{w:1.8,lift:1.3});
    const from=p?clamp(p.next-4,0,max(0,p.days.length-STEPS.length)):0;
    STEPS.forEach(([x,z],i)=>{const day=from+i,y=stepY(i),has=p&&day<p.days.length,done=has&&p.done.includes(day),now=has&&day===p.next&&!done;
      D(PEBBLE,M(null,x,y+.05,z,0,i*2,0,.34,.1,.28),done?'#f2bc55':now?'#fff6df':'#c9bda8',{em:done?.25:now?.4:0,rim:.4});if(has)tag(x,y+.24,z+.2,.28,''+(day+1),{size:230,h:.2,bg:done?'#ffe08a':'#fff6df'});
      if(now){lantern(x+.36,y+.05,z,true);person(null,x-.05,z-.08,{y:y+.08,s:.75,ry:.4,dress:'#2f8f6b',hat:'#d9b46a'});}});
    const[ex,ez]=STEPS.at(-1),top=stepY(STEPS.length-1);rod(null,[ex-.5,top,ez],[ex-.5,top+1,ez],.025,'#6d4526');D(BOX,M(null,ex-.28,top+.86,ez,0,REDUCED?0:sin(T*3)*.25,0,.21,.13,.008),'#8d6fb0',{em:.35});
    sheep(2.3,.9,-1.7,true);butterfly(-2,1.3,.8,2,'#ffd27a');},
  taps(){const p=plan();if(!p)return[[[0,.6,0],90,()=>UI.go('plans',{})]];const from=clamp(p.next-4,0,max(0,p.days.length-STEPS.length));
    return STEPS.map(([x,z],i)=>[[x,stepY(i)+.2,z],30,()=>from+i<p.days.length&&UI.go('day',{i:from+i})]);}},

stones:{name:'Stones',line:'remember what happened',hello:'These stones remember, so you don’t have to.',start:[-1.6,2.1],ground:{h:(x,z)=>abs(z+1.75)<.6&&abs(x)<9?-.22:G.h(x,z),c:earth('#70a84b','#a9c464',(c,x,z)=>abs(z+1.75)<.8?mix3(c,hex('#d8c49a'),.8):paved(0,.4,2,1.3,'#c9b592')(c,x,z))},grass:GRASS,hills:HILLS,
  pools:[-7,-4.6,-2.3,0,2.3,4.6,7].map(x=>[x,-.07,-1.75,1.9,.56]),avoid:(x,z)=>abs(z+1.75)<.9||hyp(x/2.2,(z-.5)/1.6)<1,
  build(){path([[.3,5.4],[-.3,3],[0,1.6]]);around();for(let i=0;i<30;i++)rock(rnd(-7,7),-1.75+(i%2?1:-1)*rnd(.62,.8),rnd(.07,.15),-.05);
    for(let i=0;i<9;i++){const a=i/9*TAU;D(PEBBLE,M(null,cos(a)*.62,.08,.15+sin(a)*.45,0,a,0,.2,.13,.17),'#a89c8c',{rim:.3});}cypress(-2.6,-3.2,1.2);cypress(2.7,-3.3,1.35);},
  draw(){const d=F();crest(0,-3.1,'REMEMBRANCE','what God has done',{w:2.1,lift:1.15});
    // the altar grows with every story and every answered prayer
    const n=clamp(d.stones.length+d.requests.filter(r=>r.answered).length+2,3,11);for(let i=0;i<n;i++){const row=i<4?0:i<7?1:i<9?2:i-6,in_=[4,3,2][row]||1,k=i-[0,4,7,9,10][min(row,4)];
      D(PEBBLE,M(null,(k-(in_-1)/2)*.3,.2+row*.22,.15+(i%2)*.05,0,i*2.1,0,.2,.15,.19),['#bcae98','#a89c8c','#cfc3ac'][i%3],{rim:.4});}
    d.stones.slice(0,6).forEach((s,i)=>{const[x,z]=STONES[i];D(PEBBLE,M(null,x,.28,z,0,i,0,.26,.4,.18),['#cfc3ac','#bcae98','#c4b6a4'][i%3],{rim:.4});tag(x,.34,z+.22,.6,short(s.title,11).toUpperCase(),{size:84,h:.18});});
    person(null,2.3,1,{ry:-.9,dress:'#8a5a36',hat:'#c99a63'});littleBird(.0,.25+[0,0,0,.22,.22,.22,.22,.44,.44,.66,.88,1.1][n],.15,.5,'#e0785f');},
  taps(){return[...F().stones.slice(0,6).map((s,i)=>[[STONES[i][0],.35,STONES[i][1]],36,()=>UI.go('stone',{id:s.id})]),[[0,.6,.15],48,()=>UI.go('stones',{})]];}},

chapel:{name:'Chapel',line:'hear it, keep it',hello:'Sunday’s words are still here.',start:[1.6,1.9],ground:ground_('#d3bc94',0,.2,2,2),grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.3,(z+1.4)/1.6)<1,
  build(){path([[.6,5.4],[0,3],[0,-.6]]);around();stoneWall(-7,-2.6,-2.4);stoneWall(2.6,7,-2.4);
    D(BOX,M(null,0,.85,-2,0,0,0,1.15,.85,.75),'#fbf5e8',{rim:.2});for(const s of[-1,1])D(BOX,M(null,s*.62,2.02,-2,0,0,-s*.55,.78,.05,.86),'#8a4f46',{gloss:.3});
    for(let i=0;i<7;i++)D(BOX,M(null,0,1.72+i*.1,-1.27,0,0,0,.95-i*.14,.055,.01),'#fbf5e8');
    D(BOX,M(null,0,2.55,-2.1,0,0,0,.36,.42,.36),'#fbf5e8');D(BOX,M(null,0,2.66,-1.73,0,0,0,.19,.2,.01),'#3a2a22');D(BEAK,M(null,0,2.95,-2.1,0,PI/4,0,.62,.75,.62),'#8a4f46');cross_(0,3.6,-2.1,.55,'#d9a441');
    D(BOX,M(null,0,.5,-1.24,0,0,0,.3,.5,.02),'#6d4526');D(ARC,M(null,0,1,-1.23,0,0,0,.33,.33,.2),'#d9c9a8');
    D(DISC,M(null,0,1.45,-1.235,PI/2,0,0,.17),'#f2bc55',{em:.6});for(const s of[-1,1]){D(BOX,M(null,s*.72,.85,-1.24,0,0,0,.14,.32,.012),'#8d86d6',{em:.45,gloss:1});D(ARC,M(null,s*.72,1.17,-1.23,0,0,0,.14,.14,.15),'#d9c9a8');}},
  draw(S){const m=F().sermons[0];crest(-2,-.9,'SERMON','hear it, keep it',{w:1.5,lift:1.25});
    const sw_=S.ring&&T-S.ring<2.2?sin((T-S.ring)*9)*.6*(1-(T-S.ring)/2.2):0;D(lathe([[.17,0],[.13,.1],[.09,.24],[.02,.28]],16),M(M(null,0,2.82,-1.75,0,0,sw_),0,-.28,0),'#d9a441',{gloss:1});
    if(m){rod(null,[1.75,0,-.55],[1.75,.75,-.55],.04,'#6d4526');board(null,1.75,1.02,-.55,1.05,.56,[[short(m.title,16),96],[m.speaker.replace('Pastor ','Ps '),52]],{em:.25});}
    person(null,-1.05,-.45,{ry:.35,dress:'#2f4a6f',band:'#f4ead8',hat:'#3a2a22'});person(null,1.15,.6,{ry:-.5,dress:'#e0655f',wrap:'#f2bc55',s:.9});person(null,1.6,.85,{ry:-.6,dress:'#4f8fd8',s:.6});
    if(env.night<.6)for(let i=0;i<3;i++)butterfly(-2+i*2,1.4,.6,i,'#ffffff');},
  taps(){const m=F().sermons[0];return[[[0,2.75,-1.75],36,()=>{PLACES.chapel.S.ring=T;[523,392,523].forEach((f,i)=>beep(f,.9,.07,i*.45));}],[[1.75,1,-.55],48,()=>m&&UI.go('sermon',{id:m.id})],[[0,.7,-1.24],48,()=>UI.go('sermons',{})],[[-1.05,1,-.45],32,()=>UI.go('record',{})]];}},

circle:{name:'Circle',line:'you’re not alone in it',hello:'Pull up closer to the fire.',start:[-1.9,1.9],ground:ground_('#c9a878',0,.1,2,1.8),grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.2,(z-.1)/1.9)<1,
  build(){path([[-1.6,5.4],[-1.9,3],[-1.6,1.6],[-.7,.8]]);around();hut(-3.1,-2.9,.85,'#3f6f8f');thatchShade(2.9,-2.8,.8);
    for(const[x,z]of SEATS)D(CYL,M(null,x,0,z,0,0,0,.27,.22,.27),'#8b6a4e');},
  draw(){const c=F().circle;crest(0,-2.6,short(c.name.toUpperCase(),20),'you’re not alone in it',{w:2.2,lift:1.6});fire(0,.1);
    const who=[...c.posts.filter(p=>!p.mine).slice(0,3),{who:'Friend',c:'#8a66cc'}];
    who.forEach((p,i)=>{const[x,z]=SEATS[i];person(null,x,z,{y:.1,s:.88,ry:Math.atan2(-x,.1-z),dress:p.c,wrap:i%2?'#f2bc55':undefined,hat:i===2?'#d9b46a':undefined});tag(x,1.55,z,.58,p.who.toUpperCase(),{size:120,h:.18});});
    if(env.night>.2&&!REDUCED&&rnd()<.3)parts.push({p:[rnd(-.1,.1),.6,.1],v:[rnd(-.2,.2),rnd(.6,1.3),rnd(-.2,.2)],g:0,life:1.6,age:0,c:hex('#ffb45e'),s:.07,k:1});dog(1.6,1.5,-2.3,true);},
  taps(){return[[[0,.5,.1],52,()=>UI.go('circle',{})],...F().circle.posts.filter(p=>!p.mine).slice(0,3).map((p,i)=>[[SEATS[i][0],1,SEATS[i][1]],36,()=>UI.go('post',{id:p.id})])];}}
};
const ORDER=Object.keys(PLACES);
function cat(x,y,z,ry){const m=M(null,x,y,z,0,ry,0),c='#e8a35a';BALL(m,0,.16,0,.14,.16,.2,c,{rim:.4});BALL(m,0,.38,.12,.13,.12,.12,c,{rim:.4});for(const s of[-1,1]){D(BEAK,M(m,s*.08,.45,.12,0,0,-s*.25,.05,.1,.05),c);BALL(m,s*.047,.39,.235,.018,.024,.012,'#2b3a1a',{rim:0,gloss:1});}
  let p=[0,.12,-.18];for(let i=1;i<=4;i++){const q=[sin(T*2+i*.6)*.06*i,.12-i*.09,-.18-i*.03];rod(m,p,q,.028,c);p=q;}}
function koi(cx,cz,y,i){const t=(REDUCED?0:T*.5)+i,x=cx+cos(t)*.45,z=cz+sin(t)*1.2,m=M(null,x,y,z,0,Math.atan2(-sin(t)*.45,cos(t)*1.2),0);D(DOT,M(m,0,0,0,0,0,0,.065,.025,.15),'#ff7a2e',{em:.35,noCast:true});D(LEAF,M(m,0,0,-.18,0,sin(T*9)*.5,0,.09,.02,.09),'#fff3e6',{em:.35,noCast:true});}
function littleBird(x,y,z,ry,col){const m=M(null,x,y+(REDUCED?0:abs(sin(T*4+x))*.03),z,0,ry,0);BALL(m,0,.09,0,.085,.085,.11,col,{rim:.5});BALL(m,0,.18,.07,.065,.065,.065,col,{rim:.5});D(BEAK,M(m,0,.175,.13,PI/2,0,0,.022,.06,.022),'#f2a33a');for(const s of[-1,1])BALL(m,s*.035,.2,.125,.012,.014,.01,'#17101a',{rim:0});BALL(m,0,.11,-.13,.03,.02,.09,col);}

/* v2: places carry the app's own names, and tapping things opens the app's own screens. */
(()=>{const names={morning:['Faith','Faith home, where today begins'],word:['Bible','read, and stay a while'],table:['Devotional','today’s reading is set'],prayer:['Prayer','pray with me'],path:['Plans','one day, then the next'],stones:['Remembrance','what God has done'],chapel:['Sermon','hear it, keep it'],circle:['Circles','you’re not alone in it']};
  const signs={morning:['FAITH','where today begins'],word:['BIBLE','read, and stay a while']};
  for(const k in names){PLACES[k].name=names[k][0];PLACES[k].line=names[k][1];}
  const only=k=>()=>openScreen(k),to=(id,fn)=>{const was=PLACES[id].taps;PLACES[id].taps=()=>was().map(([p,r])=>[p,r,fn]);};
  to('morning',only('home'));to('word',only('bible'));to('table',only('devotional'));to('path',only('plans'));to('stones',only('remembrance'));to('chapel',only('sermon'));to('circle',only('circle'));
  to('prayer',()=>enterPray());
  PLACES.morning.hello='Good to see you. Start wherever you like.';PLACES.prayer.hello='Sit by the light and pray with me.';PLACES.word.hello='Your place is kept.';})();
