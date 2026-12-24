'use strict';
/* One island per circle. Updates, Chat and People are the app's own tabs; Home is the island's middle, and the
   three things Home shows (next event, what needs care, what was shared) stand around it. build() is scenery
   baked once, draw() is everything that answers to what people have done. */
const AT={home:[0,.7],updates:[-3.3,-2.1],chat:[0,-2.5],people:[0,3.5],gather:[3.3,-2.1],care:[3.4,1.8],shared:[-3.4,1.8]};
const SPOTS=Object.keys(AT);

const isleH=(x,z)=>{const r=hyp(x,z*1.04)+sin(Math.atan2(z,x)*5)*.22;return r<6?0:-1.6*ease(clamp((r-6)/1.4,0,1));};
const soil=(a,b)=>(x,z)=>{const r=hyp(x,z*1.04)+sin(Math.atan2(z,x)*5)*.22;if(r>5.85)return mix3(hex('#efdca4'),hex('#b98f62'),clamp((r-6.5)*1.4,0,1));
  const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);return mix3(hex(a),hex(b),n).map(v=>v*(1+sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9)*.035));};
const nearSpot=(x,z,r)=>SPOTS.some(id=>hyp(x-AT[id][0],z-AT[id][1])<r);

const LOOK={
 learning:{land:['#6fae45','#a4c95a'],grass:['#5e9a3a','#c6dd70'],hills:['#8fbf7e','#8cb3a0','#a3b9c4'],path:'#e2d3b2',trees:['oak','violet','blossom','oak','fruit']},
 faith:{land:['#7a9a4c','#bdb262'],grass:['#6a8a3a','#d9c96a'],hills:['#8a9a76','#8a8fa8','#a7a0c4'],path:'#d9bf94',trees:['acacia','oak','baobab','acacia','blossom']},
 work:{land:['#86a878','#b4bf8a'],grass:['#6f9a5c','#c2cc86'],hills:['#7fa6a0','#88a8bc','#a3b9cc'],path:'#cfc6b4',trees:['palm','oak','palm','acacia','palm']},
 general:{land:['#79b24a','#b9cf5e'],grass:['#62a03c','#d5df74'],hills:['#97c57e','#8eb8a0','#a6c0c8'],path:'#ead7ac',trees:['fruit','blossom','oak','violet','fruit']}};

/* ---------- shared pieces ---------- */
function koi(cx,cz,y,i){const t=(REDUCED?0:T*(.5+i*.12))+i*3.1,x=cx+cos(t)*.55,z=cz+sin(t)*.42,m=M(null,x,y,z,0,Math.atan2(-sin(t),cos(t)*.8),0),c=i%2?'#ff7a2e':'#fff3e6';
  D(DOT,M(m,0,0,0,0,0,0,.065,.025,.15),c,{em:.35,noCast:true});D(LEAF,M(m,0,0,-.18,0,sin(T*9+i)*.5,0,.09,.02,.09),c,{em:.35,noCast:true});}
const sw=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
function lamp(x,z,on=true){rod(null,[x,0,z],[x,1.15,z],.04,'#3a3f55');D(PUFF,M(null,x,1.25,z,0,0,0,.14,.17,.14),on?'#ffe6a3':'#8d8a80',{em:on?.95:0});D(BEAK,M(null,x,1.38,z,0,0,0,.19,.13,.19),'#3a3f55');}
function owl(x,y,z,ry){const m=M(null,x,y+sw(x)*.4,z,0,ry,0),col='#8a6a4e',blink=(T+x)%4<.15?.15:1;BALL(m,0,.19,0,.17,.2,.15,col,{rim:.5});BALL(m,0,.14,.08,.12,.14,.09,'#e8d5b5');
  for(const s of[-1,1]){BALL(m,s*.075,.3,.12,.072,.072,.04,'#fff4dc');BALL(m,s*.075,.3,.155,.034,.04*blink,.02,'#20140c',{rim:0,gloss:1});D(BEAK,M(m,s*.1,.36,.02,0,0,-s*.35,.045,.12,.045),col);BALL(m,s*.16,.17,0,.05,.13,.09,col);}
  D(BEAK,M(m,0,.25,.15,PI/2+.5,0,0,.028,.07,.028),'#f2a33a');}
function flame(x,y,z,s=1,k=0){const f=1+sin(T*9+k*2)*.16;D(BEAK,M(null,x,y,z,0,0,sin(T*7+k)*.1,.09*s,.26*s*f,.09*s),'#ff9a3c',{em:1,noCast:true});D(BEAK,M(null,x,y+.01,z,0,0,0,.05*s,.16*s*f,.05*s),'#ffe27a',{em:1,noCast:true});}
function candle(x,y,z,lit,k){D(CYL,M(null,x,y,z,0,0,0,.07,.22,.07),'#f7efdc');if(lit)flame(x,y+.22,z,.8,k);}
const CARDC={study:'#fff4c9',achievement:'#dff0cf',announcement:'#dcebff',prayer:'#f6e2ff',task:'#fff4c9',decision:'#dff0cf',blocker:'#ffd9cf',brief:'#dcebff'};
const short=(s,n)=>s.length>n?s.slice(0,n-1)+'…':s;

/* ---------- Updates: the feed's posts as things you can see and tap ---------- */
const HANG=[[-.85,1.45,.8],[.05,1.2,1],[.9,1.6,.75],[-.4,2,1.05],[.5,2.15,.95],[-1.25,2.1,.6],[1.3,2.25,.5],[0,2.55,1]];
const drop=(S,id)=>S.drop===id?max(0,1-(T-S.dropT)*1.6)*1.6:0;
/* where each shown post hangs, so a tap on it opens that post */
function hung(c,S){const[x,z]=AT.updates,list=feed(c,S.filter).slice(0,c.space==='work'?9:c.space==='general'?4:8);
  if(c.space==='work'){const col=[0,0,0];return list.map(p=>{const i=p.resolved?2:p.meta?.assignee==='You'||p.who==='You'?1:0,j=col[i]++;return{p,i,j,at:[x+(i-1)*.72,1.62-j*.44,z+.05]};}).filter(h=>h.j<3);}
  if(c.space==='general')return list.map((p,i)=>{const k=(i+.5)/4;return{p,i,at:[x-1.35+2.7*k,1.75-sin(k*PI)*.22-.34,z]};});
  return list.map((p,i)=>{const[dx,y,dz]=HANG[i];return{p,i,base:[x+dx,y+.55,z+dz],at:[x+dx+sw(i)*2,y,z+dz+.35]};});}
function updatesDraw(c,S){const[x,z]=AT.updates,list=hung(c,S);
  if(c.space==='work'){['Open','Mine','Done'].forEach((t,i)=>board(null,x+(i-1)*.72,2.02,z+.04,.66,.24,[[t,120,'#fff']],{bg:'#2f5573',ink:'#fff'}));
    for(const{p,i,j,at}of list)board(null,at[0],at[1]+drop(S,p.id),at[2],.62,.38,[[(p.isNew?'● ':'')+TYPES[p.type][0],86],[short(p.body,18),64]],{bg:CARDC[p.type]||'#fff4d8',rz:sw(i+j)*.4});return;}
  if(c.space==='general'){let prev=[x-1.35,1.75,z];for(let i=1;i<=8;i++){const k=i/8,q=[x-1.35+2.7*k,1.75-sin(k*PI)*.22,z];rod(null,prev,q,.012,'#70492c');prev=q;}
    for(const{p,i,at}of list){const py=at[1]+drop(S,p.id);board(null,at[0],py,z,.58,.62,[[p.who,90],[short(p.body,14),62],[p.isNew?'new':p.my?'♥':'',70,'#d6455a']],{bg:'#fffdf6',rz:sw(i)*2.4,edge:'#fffdf6'});D(BOX,M(null,at[0],py+.34,z+.02,0,0,0,.03,.07,.02),'#b5562f');}return;}
  for(const{p,i,base,at}of list){const[px,y,pz]=at,py=y+drop(S,p.id),lit=p.resolved||p.my||p.prayed;
    rod(null,base,[px,py+.13,pz],.007,'#3a2a1a');
    if(c.space==='faith'){D(CYL,M(null,px,py-.14,pz,0,0,0,.12,.05,.12),'#c7792e');D(PUFF,M(null,px,py,pz,0,0,0,.14,.18,.14),'#fff1d0',{alpha:.45});flame(px,py-.1,pz,lit?1.6:1,i);}
    else{const col=lit?'#ffd15c':p.isNew?'#ff8f6b':'#8fd0ff';D(PUFF,M(null,px,py,pz,0,0,0,.23,.27,.23),col,{em:lit?.95:.55,gloss:.4});for(const k of[-.26,.26])D(DISC,M(null,px,py+k,pz,0,0,0,.12),'#3a3f55');rod(null,[px,py-.27,pz],[px+sw(i),py-.46,pz],.014,col);}
    if(p.isNew)D(DOT,M(null,px,py+.34+abs(sin(T*3+i))*.07,pz,0,0,0,.06),'#ff5a45',{em:1});}}

/* ---------- what needs care: candles, lamps, signal flags or balloons ---------- */
function careList(c){return c.space==='faith'?c.posts.filter(p=>p.type==='prayer'&&!p.resolved).slice(0,6):c.space==='learning'?openQuestions(c).slice(0,6):c.space==='work'?needsTeam(c):goodNews(c).slice(0,5);}
function careAt(c,i,n){const[x,z]=AT.care,k=n>1?i/(n-1)-.5:0;
  return c.space==='general'?[x+k*1.7,1.45+(i%2)*.4+sw(i)*2,z+(i%2)*.2]:[x+k*1.8,c.space==='faith'?.85:1.25,z-abs(k)*.5+.2];}
function careDraw(c,S){const[x,z]=AT.care,list=careList(c);
  if(c.space==='faith'){D(BOX,M(null,x,.28,z,0,0,0,1.15,.04,.4),'#8a5a36');for(const s of[-1,1])rod(null,[x+s,0,z],[x+s,.28,z],.06,'#70492c');}
  list.forEach((p,i)=>{const[px,py,pz]=careAt(c,i,list.length);
    if(c.space==='faith'){D(CYL,M(null,px,.3,pz,0,0,0,.08,py-.35,.08),'#f7efdc');if(p.prayed)flame(px,py-.02,pz,1.1,i);else D(DOT,M(null,px,py,pz,0,0,0,.035),'#5a4a3a');}
    else if(c.space==='learning'){lamp(px,pz,p.my||p.comments.length>0);if(!p.comments.length)board(null,px,1.75+sw(i),pz,.24,.26,[['?',180,'#b5562f']],{bg:'#fff4d8'});}
    else if(c.space==='work'){rod(null,[px,0,pz],[px,1.45,pz],.025,'#70492c');D(BOX,M(null,px+.19,1.25,pz,0,sw(i)*4,0,.19,.14,.008),p.type==='blocker'?'#e0655f':p.type==='decision'?'#c9b0ff':'#ffd15c',{em:.3});}
    else{const col=['#ff6f61','#ffd15c','#7fce8f','#4f9fd8','#c9b0ff'][i%5],big=p.my?1.25:1;rod(null,[x,0,z],[px,py-.2,pz],.006,'#6b6256');BALL(null,px,py,pz,.19*big,.24*big,.19*big,col,{em:p.my?.55:.2,gloss:.7});}});
  if(!list.length&&c.space!=='faith')butterfly(x,1.1,z,2,'#ff9ecb');
  if(c.space==='work'){const tasks=c.posts.filter(p=>p.type==='task'),done=tasks.filter(p=>p.resolved).length;
    for(let i=0;i<tasks.length;i++){const k=(i+.5)/tasks.length,px=lerp(x-1.2,x+.9,k),pz=lerp(z+1.1,z-2.9,k);D(PEBBLE,M(null,px,.05,pz,0,0,0,.15,.07,.15),i<done?'#ffd15c':'#c9c3b5',{em:i<done?.85:0});}
    if(S.focus==='home')board(null,x,1.95,z,1.3,.34,[[`${done} of ${tasks.length} actions done`,84]],{bg:'#fff4d8'});}}

/* ---------- scenery per space ---------- */
const BUILD={
 updates(k,x,z){if(k==='work'){for(const s of[-1.2,1.2])rod(null,[x+s,0,z],[x+s,2.3,z],.07,'#70492c');D(BOX,M(null,x,1.25,z-.04,0,0,0,1.2,1.02,.04),'#d9c49a');D(BOX,M(null,x,2.34,z,0,0,0,1.32,.07,.14),'#2f5573');}
   else if(k==='general'){for(const s of[-1.4,1.4]){rod(null,[x+s,0,z],[x+s,1.85,z],.08,'#70492c');BALL(null,x+s,1.9,z,.11,.11,.11,'#d9a441',{gloss:.8});}border(x,z+.5,1.3,.35,20,['daisy','tulip','blue']);}
   else{tree(k==='faith'?'acacia':'oak',x,z-.2,1.12);for(let i=0;i<9;i++){const a=i/9*TAU;rock(x+cos(a)*.85,z+sin(a)*.7,.1);}}},
 chat(k,x,z){if(k==='faith'){for(let i=0;i<9;i++){const a=i/9*TAU;rock(x+cos(a)*.42,z+sin(a)*.42,.11);}for(const a of[.2,1.3,2.5,3.9,5.4])D(CYL,M(null,x+cos(a)*1.35-.3,.14,z+sin(a)*1.1,0,0,-PI/2,.14,.6,.14),'#8b6a4e',{rim:.3});return;}
   if(k==='general'){D(BOX,M(null,x,.55,z,0,0,0,1.25,.05,.45),'#c08a58',{gloss:.2});D(BOX,M(null,x,.585,z,0,0,0,1.2,.008,.2),'#e0655f');for(const s of[-1,1]){rod(null,[x+s*1,0,z],[x+s*1,.55,z],.07,'#70492c');D(BOX,M(null,x,.3,z+s*.75,0,0,0,1.15,.045,.14),'#a9794c');}return;}
   if(k==='work'){D(BOX,M(null,x,.03,z,0,0,0,1.6,.04,1.15),'#c9a06a',{rim:.1});for(let i=-7;i<=7;i++)D(BOX,M(null,x+i*.21,.075,z,0,0,0,.006,.004,1.15),'#8a6238',{noCast:true});for(const[a,b]of[[-1,-1],[1,-1]])rod(null,[x+a*1.5,0,z+b*1.05],[x+a*1.5,1.9,z+b*1.05],.05,'#70492c');D(BOX,M(null,x,1.95,z-1.05,.25,0,0,1.65,.04,.45),'#2f5573');}
   D(CYL,M(null,x,0,z,0,0,0,.12,.55,.12),'#6e4a33');D(CYL,M(null,x,.55,z,0,0,0,.85,.08,.85),k==='work'?'#e8dcc4':'#cfc6b4',{gloss:.25});
   if(k==='learning'){for(let i=0;i<6;i++){const a=i/6*TAU+.5;D(CYL,M(null,x+cos(a)*1.25,0,z+sin(a)*1.05,0,0,0,.2,.32,.2),'#bfb6a4');}
     for(let i=0;i<4;i++){const a=i/4*TAU+.3;D(BOX,M(null,x+cos(a)*.48,.66,z+sin(a)*.48,0,-a,0,.17,.025,.12),['#2f8f6b','#3d6fd0','#b5562f','#c99a2f'][i],{gloss:.3});D(BOX,M(null,x+cos(a)*.48,.69,z+sin(a)*.48,0,-a,0,.15,.008,.1),'#fbf6ec',{em:.15});}}
   else for(let i=0;i<3;i++){const a=i*2.1;D(CYL,M(null,x+cos(a)*.45,.63,z+sin(a)*.45,0,0,0,.07,.13,.07),'#ffffff');}},
 gather(k,x,z){const m=M(null,x,0,z-.2,0,-.3,0);
   if(k==='learning'){D(BOX,M(m,0,1.1,0,0,0,0,.6,1.1,.5),'#d9a47c',{rim:.2});D(BOX,M(m,0,2.27,0,0,0,0,.7,.08,.6),'#f4ead8');D(BEAK,M(m,0,2.35,0,0,PI/4,0,.9,1,.8),'#3f6f8f',{gloss:.5});D(BOX,M(m,0,.45,.51,0,0,0,.24,.45,.02),'#4a2f20');}
   else if(k==='faith'){D(BOX,M(m,0,.75,0,0,0,0,.95,.75,.65),'#efe3cc',{rim:.2});for(const s of[-1,1])D(BOX,M(m,s*.52,1.72,0,0,0,-s*.62,.68,.05,.74),'#8a4b3a');D(BOX,M(m,0,1.62,.62,0,0,0,.45,.3,.02),'#efe3cc');D(BOX,M(m,0,2.2,.3,0,0,0,.24,.34,.24),'#efe3cc');D(BEAK,M(m,0,2.52,.3,0,PI/4,0,.42,.55,.42),'#8a4b3a');D(BOX,M(m,0,3.2,.3,0,0,0,.025,.2,.025),'#d9a441',{gloss:1});D(BOX,M(m,0,3.24,.3,0,0,0,.11,.025,.025),'#d9a441',{gloss:1});D(BOX,M(m,0,.45,.66,0,0,0,.24,.45,.02),'#6d4526');for(const s of[-1,1])D(ARC,M(m,s*.6,.8,.66,0,0,0,.17,.3,.1),'#ffd98a',{em:.9});}
   else if(k==='work'){for(let i=0;i<5;i++)D(CYL,M(m,0,i*.5,0,0,0,0,.55-i*.06,.5,.55-i*.06),i%2?'#e0655f':'#f7f4ea',{gloss:.3});D(CYL,M(m,0,2.5,0,0,0,0,.42,.07,.42),'#3a3f55');D(BEAK,M(m,0,2.95,0,0,0,0,.4,.4,.4),'#3a3f55');rock(x-.6,z+.3,.3);rock(x+.55,z+.1,.24);}
   else{for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])rod(m,[a*.85,0,b*.65],[a*.85,1.6,b*.65],.06,'#f7f1e2');D(BEAK,M(m,0,1.58,0,0,PI/4,0,1.55,.75,1.25),'#e0655f',{rim:.4});D(CYL,M(m,0,0,0,0,0,0,.3,.5,.3),'#c08a58');D(CYL,M(m,0,.5,0,0,0,0,.34,.06,.34),'#fffdf6');D(PUFF,M(m,0,.66,0,0,0,0,.2,.14,.2),'#ffb3c8');}},
 shared(k,x,z){const m=M(null,x,0,z,0,.45,0);
   if(k==='general'){rod(m,[0,0,0],[0,.9,0],.08,'#70492c');D(BOX,M(m,0,1.15,0,0,0,0,.45,.26,.3),'#e0453f',{gloss:.6});D(CYL,M(m,-.45,1.4,0,0,0,-PI/2,.3,.9,.3),'#e0453f',{gloss:.6});D(BOX,M(m,0,1.22,.31,0,0,0,.22,.03,.01),'#24140f');D(BOX,M(m,.52,1.5,0,0,0,0,.03,.25,.02),'#ffd15c');D(BOX,M(m,.64,1.68,0,0,0,0,.13,.08,.015),'#ffd15c');border(x,z+.55,.8,.3,16,['tulip','daisy','lavender']);return;}
   D(BOX,M(m,0,.95,-.2,0,0,0,.92,.95,.04),'#5d3d27');for(const s of[-1,1])D(BOX,M(m,s*.92,.95,0,0,0,0,.05,.98,.22),'#7a5230',{gloss:.2});for(const y of[.12,.7,1.28,1.88])D(BOX,M(m,0,y,0,0,0,0,.92,.035,.22),'#8a5a36');
   for(const s of[-1,1])D(BOX,M(m,s*.5,2.2,0,0,0,-s*.42,.62,.045,.4),k==='faith'?'#8a4b3a':k==='work'?'#2f5573':'#b5562f');},
 care(){},
 people(k,x,z){for(let i=0;i<22;i++){const a=i/21*PI;D(PEBBLE,M(null,x+cos(a)*2.3,.02,z-.35+sin(a)*.8,0,-a,0,.17,.035,.14),LOOK[k].path,{noCast:true});}},
 home(k,x,z){for(let r=0;r<4;r++)for(let i=0,n=r?r*8:1;i<n;i++){const a=i/n*TAU+r,d=r*.4;D(PEBBLE,M(null,x+cos(a)*d,.012,z+sin(a)*d,0,a,0,.19,.03,.17),tint(LOOK[k].path,rnd(.9,1.06)),{noCast:true,rim:.05});}}};

/* ---------- what changes ---------- */
const DRAW={
 updates(c,S){updatesDraw(c,S);if(c.space==='learning')owl(AT.updates[0]+1.05,.05,AT.updates[1]+.55,-.3);},
 chat(c,S){const[x,z]=AT.chat,fire=c.space==='faith';
   if(fire)for(let k=0;k<3;k++){const f=1+sin(T*9+k*2)*.16;D(BEAK,M(null,x+(k-1)*.12,.08,z,0,0,sin(T*7+k)*.12,.18,.65*f,.18),['#ff8a3c','#ffc23e','#ff6a3c'][k],{em:1,noCast:true});}
   const seats=[[-1.45,.05,1.25],[-.8,-.95,.5],[0,-1.15,0],[.8,-.95,-.5],[1.45,.05,-1.25]];
   c.members.filter(m=>m.n!=='You').slice(0,5).forEach((m,i)=>{const[dx,dz,ry]=seats[i];person(null,x+dx,z+dz,{s:.68,ry,dress:m.dress,skin:m.skin,y:-.08,wave:S.typing===m.n});
     if(S.typing===m.n)for(let k=0;k<3;k++)D(DOT,M(null,x+dx-.16+k*.16,1.45+abs(sin(T*6-k))*.09,z+dz,0,0,0,.045),'#fffdf6',{em:1,noCast:true});});
   // a prayer chain burns as a ring of 24 hours around the fire
   const chain=[...c.chat].reverse().find(m=>m.kind==='chain');
   if(chain)for(let h=0;h<24;h++){const a=h/24*TAU-PI/2,px=x+cos(a)*.78,pz=z+sin(a)*.68;D(CYL,M(null,px,0,pz,0,0,0,.035,.12,.035),'#f7efdc');if(chain.chain.slots[h])flame(px,.12,pz,.55,h);}
   const last=[...c.chat].reverse().find(m=>m.text);if(last&&S.focus==='chat')board(null,x,2.2,z-.9,2.3,.6,[[last.who,76,'#2a6c39'],[short(last.text,32),70]],{bg:'#fffdf6'});},
 gather(c,S){const[x,z]=AT.gather,e=events(c)[0];
   if(c.space==='work'&&!REDUCED){const a=T*.9;BALL(null,x,2.72,z-.2,.23,.23,.23,'#ffe9a0',{em:1});for(const s of[-1,1])D(BOX,M(null,x+cos(a)*s*.9,2.72,z-.2+sin(a)*s*.9,0,-a,0,.8,.05,.07),'#fff3c0',{em:1,alpha:.3,noCast:true});}
   if(!e)return;
   board(null,x,c.space==='general'?2.55:1.45,z+.55,1.45,.62,[[when(e),86,'#b5562f'],[short(e.title,22),66]],{bg:'#fffaf0',ry:-.25});
   e.going.slice(0,4).forEach((n,i)=>{const m=member(c,n);if(m)person(null,x-1.05+i*.55,z+1.1-(i%2)*.15,{s:.55,dress:m.dress,skin:m.skin,ry:-.2,wave:n==='You'});});
   e.bring.forEach(([,who],i)=>{if(!who)return;const bx=x-.6+i*.5;D(BOX,M(null,bx,.14,z+1.55,0,i,0,.16,.14,.16),['#e0655f','#f2c94c','#4f9fd8'][i%3],{gloss:.4});D(BOX,M(null,bx,.29,z+1.55,0,i,0,.17,.012,.03),'#fffdf6');});},
 care:careDraw,
 shared(c){const[x,z]=AT.shared,list=c.posts.filter(p=>p.type==='shared'||p.type==='brief'||p.type==='devotional');
   if(c.space==='general'){list.slice(0,3).forEach((p,i)=>D(BOX,M(null,x-.3+i*.22,1.55+sw(i)*.6+i*.08,z+.2,0,.45,(i-1)*.2,.17,.11,.012),'#fffdf6',{em:.35}));return;}
   const m=M(null,x,0,z,0,.45,0),cols=['#2f8f6b','#3d6fd0','#b5562f','#7b3a50','#c99a2f','#6a5aa8'];
   for(let r=0;r<3;r++){let bx=-.82,i=0;while(bx<.8){const w=.045+((i*7+r*3)%4)*.012,h=.17+((i*5+r)%5)*.022,mine=r===1&&i<list.length;D(BOX,M(m,bx+w,.155+r*.58+h,.03,0,0,0,w,h,.13),cols[(i*3+r*2)%6],{gloss:.35,em:mine?.55+.25*sin(T*3+i):0});bx+=w*2+.014;i++;}}},
 people(c,S){const[x,z]=AT.people,ms=c.members.filter(m=>m.n!=='You').slice(0,7);
   ms.forEach((m,i)=>{const k=ms.length>1?i/(ms.length-1):.5,a=lerp(PI*.86,PI*.14,k),px=x+cos(a)*2.3,pz=z-.35+sin(a)*.8-.1;person(null,px,pz,{s:.72,dress:m.dress,skin:m.skin,wave:S.waved===m.n,hat:m.role==='owner'?'#ffd15c':m.role==='admin'?'#8fd0ff':undefined});
     if(S.focus==='people')board(null,px,1.55+(i%2)*.3,pz,.62,.26,[[m.n,124]],{bg:'#fffdf6'});});
   // people waiting to join stand out on the jetty until an admin lets them in
   if(isAdmin(c))c.requests.forEach((n,i)=>{const[dress,skin]=PEOPLE[n]||['#7b8a3a','#a06a48'];person(null,i*.7-.2,6.7,{s:.68,dress,skin,wave:true,y:-.14});board(null,i*.7-.2,1.25,6.7,.85,.3,[[n+' is waiting',92]],{bg:'#fff4d8'});});},
 home(c){const[x,z]=AT.home,total=newsTotal(c);
   // the lantern post by the path: one small flag for each thing new since you were here
   rod(null,[x+1.35,0,z-.2],[x+1.35,1.7,z-.2],.05,'#70492c');for(let i=0;i<min(total,6);i++)D(BOX,M(null,x+1.53,1.6-i*.2,z-.2,0,sw(i)*5,0,.17,.075,.008),['#ff6f61','#ffd15c','#7fce8f','#4f9fd8','#c9b0ff','#ff8fc4'][i],{em:.35});
   butterfly(x-2,1.2,z,0,'#ffb13c');butterfly(x+2,1.5,z-1,1,'#8fb4ff');}};

/* One island's definition, built from its circle the first time it is seen. */
const PLACES={};
function place(id){const c=circle(id);if(PLACES[id])return PLACES[id];const look=LOOK[c.space];
  return PLACES[id]={ground:{h:isleH,c:soil(...look.land)},grass:look.grass,hills:look.hills,water:{level:-.5,at:[0,0,46,46]},
    avoid:(x,z)=>hyp(x,z)>5.6||nearSpot(x,z,1.55),
    S:{focus:'home',filter:'All',drop:null,dropT:0,waved:null,typing:null},
    build(){for(const s of SPOTS)if(s!=='home'){const[a,b]=AT.home,[x,z]=AT[s],d=hyp(x-a,z-b),e=s==='chat'?1.2:s==='people'?.5:1.25;if(d>e+.6)path([[a+(x-a)/d*.9,b+(z-b)/d*.9],[x-(x-a)/d*e,z-(z-b)/d*e]],.24,look.path);}
      for(const s of SPOTS)BUILD[s](c.space,...AT[s]);
      const ring=[[-5,-.4],[4.9,-.1],[-1.9,-4.7],[2,-4.7],[-4.6,3]];ring.forEach(([x,z],i)=>tree(look.trees[i],x,z,.85));
      border(-1.7,-.9,.6,.4,18,['daisy','tulip','blue']);border(1.8,-.8,.6,.4,18,['gold','lavender','daisy']);border(-1.8,2.3,.6,.4,16,['lavender','daisy','gold']);border(1.8,3,.5,.3,12,['tulip','daisy','blue']);
      for(let i=0;i<26;i++){const a=i/26*TAU;rock(cos(a)*rnd(6.3,6.8),sin(a)*rnd(6,6.6),rnd(.12,.3),-.55);}
      // a little jetty: the way back to your other circles
      for(let i=0;i<9;i++)D(BOX,M(null,0,-.18,5.9+i*.26,0,0,0,.55,.035,.11),'#b37c4b');for(const s of[-1,1])for(const z of[6.4,7.9])rod(null,[s*.5,-1,z],[s*.5,.12,z],.06,'#70492c');},
    draw(S){for(const s of SPOTS)DRAW[s](c,S);canoe(1.2,-.47+sw(1)*.4,7.4,1.45,'#e0655f');
      if(c.space==='work')canoe(-6.9,-.47+sw(2)*.4,3.2,.6,'#4f9fd8');koi(-7.2,1,-.44,0);}};}

/* ---------- the sea of circles ---------- */
const SPOT=[[-1.8,-2.7],[1.9,-1.7],[-1.9,.8],[1.8,1.8],[-.5,3.9],[.3,-5.3]];
const ISLE=lathe([[.02,-1],[.34,-.8],[.55,-.5],[.86,-.3],[.97,-.1],[1,0]],40);
function mini(c,x,z){const y=.05+(REDUCED?0:sin(T*.9+x*2)*.06),m=M(null,x,y,z);
  D(DISC,M(m,0,.02,0,0,0,0,1.42),'#efdca4',{rim:0});D(ISLE,M(m,0,0,0,0,x,0,1.4,1.1,1.4),'#c08a5c',{rim:.35});D(DISC,M(m,0,.04,0,0,0,0,1.2),LOOK[c.space].land[1],{rim:.05});
  stampMesh(proto('mini-'+c.space,()=>{const k=c.space;
    if(k==='learning'){tree('violet',-.5,-.3,.42);D(BOX,M(null,.45,.35,-.15,0,0,0,.28,.35,.24),'#d9a47c');D(BEAK,M(null,.45,.7,-.15,0,PI/4,0,.42,.4,.38),'#3f6f8f');D(CYL,M(null,0,.05,.5,0,0,0,.3,.14,.3),'#cfc6b4');}
    else if(k==='faith'){D(BOX,M(null,.35,.3,-.25,0,0,0,.4,.3,.3),'#efe3cc');D(BEAK,M(null,.35,.6,-.25,0,PI/4,0,.62,.45,.5),'#8a4b3a');D(BOX,M(null,.35,1.15,-.25,0,0,0,.02,.14,.02),'#d9a441');D(BOX,M(null,.35,1.18,-.25,0,0,0,.08,.02,.02),'#d9a441');tree('acacia',-.55,-.2,.36);D(BEAK,M(null,-.05,.05,.55,0,0,0,.11,.3,.11),'#ff9a3c',{em:1});}
    else if(k==='work'){for(let i=0;i<4;i++)D(CYL,M(null,.5,i*.25,-.3,0,0,0,.24-i*.03,.25,.24-i*.03),i%2?'#e0655f':'#f7f4ea');BALL(null,.5,1.12,-.3,.13,.13,.13,'#ffe9a0',{em:1});D(BOX,M(null,-.35,.18,.1,0,.4,0,.42,.18,.3),'#2f5573');tree('palm',-.6,-.5,.42);}
    else{house(0,-.25,0,'#f2d9b0','#b5562f');}}),c.space==='general'?M(m,0,0,0,0,0,0,.42):m);}
function sea(){ST.circles.slice(0,6).forEach((c,i)=>{const[x,z]=SPOT[i];mini(c,x,z);
    const n=newsTotal(c);for(let k=0;k<min(n,3);k++)D(PUFF,M(null,x-.3+k*.3,1.65+abs(sin(T*3+k))*.1,z,0,0,0,.1),'#ff6f61',{em:.8});});
  if(ST.circles.length<6){const[x,z]=SPOT[ST.circles.length];D(DISC,M(null,x,.02,z,0,0,0,.8),'#efdca4',{alpha:.55});D(BOX,M(null,x,.4,z,0,0,0,.28,.06,.06),'#fffdf6',{em:.7});D(BOX,M(null,x,.4,z,0,0,0,.06,.28,.06),'#fffdf6',{em:.7});}
  clouds();butterfly(0,1.6,0,1,'#ffb13c');canoe(.1+sin(T*.2)*.4,-.02,.4,1.2+sin(T*.15)*.2,'#e0655f');
  for(const[x,z]of[[-4.6,-5],[4.8,-6],[-5,4],[5.2,3]])D(PEBBLE,M(null,x,0,z,0,x,0,.5,.35,.45),'#a89c8e');}
