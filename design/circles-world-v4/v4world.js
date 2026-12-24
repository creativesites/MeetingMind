'use strict';
/* v4, the world. People are one crowd now: each person is in one place and walks to where things are happening.
   The island has a time of day, lights that come on in the evening, and a screen that dims the house when you watch. */

/* ---------- light ---------- */
Object.assign(TIMES,{
 dawn:{top:'#7fb2e6',mid:'#f3c7c9',hor:'#ffe3bd',sunC:'#ffd9a8',lit:'#a98468',sky:'#7488a8',gnd:'#54453c',rim:'#ffdcb4',night:0,dir:[-.6,.5,.5],w:'#4a8ea6'},
 gold:{top:'#5f9fd6',mid:'#ffd9a0',hor:'#ffc37a',sunC:'#ffc66e',lit:'#c68f4e',sky:'#7c7488',gnd:'#5b422c',rim:'#ffc98a',night:.08,dir:[.62,.46,.5],w:'#3b8496'},
 night:{top:'#0d1236',mid:'#27306a',hor:'#5a5a94',sunC:'#9fb4ff',lit:'#5d6fae',sky:'#4b5590',gnd:'#272a4a',rim:'#93a6ff',night:.9,dir:[-.4,.7,.5],w:'#17204e'}});
for(const k of['dawn','gold','night']){const t=TIMES[k];for(const f in t)if(typeof t[f]==='string')t[f]=hex(t[f]);}
Object.assign(SPACES.general,{time:'gold'});
const TIME_NAMES={place:'As the island',clock:'My clock',dawn:'Morning',day:'Day',gold:'Golden hour',dusk:'Dusk',night:'Night'};
const byClock=()=>{const h=new Date().getHours();return h<5?'night':h<9?'dawn':h<16?'day':h<18?'gold':h<20?'dusk':'night';};
const timeNow=c=>{const s=ST.sky||'place';return s==='place'?space(c).time:s==='clock'?byClock():s;};
/* house lights: 1 when the big screen has everyone's eyes */
const lamps=spring(0,20,9);
function envGoal(){const b=TIMES[timeName]||TIMES.day,d=lamps.x*.42,o={};for(const k in b)o[k]=Array.isArray(b[k])?(k==='dir'?b[k]:['lit','sky','gnd','rim'].includes(k)?b[k].map(v=>v*(1-d)):b[k].map((v,i)=>lerp(v,v*[.62,.62,.8][i],lamps.x*.6))):b[k];o.night=min(.95,b.night+lamps.x*.12);return o;}
function easeEnv(dt){const g=envGoal(),k=calm||manual()?1:min(1,dt*2.4);for(const f in g)env[f]=Array.isArray(g[f])?env[f].map((v,i)=>lerp(v,g[f][i],k)):lerp(env[f],g[f],k);}

/* ---------- the crowd ---------- */
const FOLK=new Map();let folkOf=null;
const ME=c=>c.members.filter(m=>m.n!=='You');
const arcAt=(i,n)=>{const k=n>1?i/(n-1):.5,a=lerp(PI*.86,PI*.14,k);return[AT.people[0]+cos(a)*2.3,AT.people[1]-.45+sin(a)*.8,0];};
const seatPos=i=>[AT.chat[0]+SEATS[i][0],AT.chat[1]+SEATS[i][1],SEATS[i][2]];
const treeSpot=()=>[AT.updates[0]+1.5,AT.updates[1]+1.35,-.35];
let readBy=null; // whose post is being read, on the Updates page
function placeFor(c,m,i,l){const n=l.length,st=seated(c),si=st.findIndex(x=>x.n===m.n);
  if(focus==='people')return i<7?arcAt(i,min(7,n)):seatPos(i%5);
  if(focus==='chat'||focus==='screen')return si>=0?seatPos(si):arcAt(i%7,7);
  if(focus==='gather'){const e=events(c)[0],g=e?e.going.filter(x=>x!=='You').indexOf(m.n):-1;if(g>=0&&g<5)return[AT.gather[0]-1.15+g*.55,AT.gather[1]+1.15-(g%2)*.2,-.2];}
  if(focus==='care'&&i<3)return[AT.care[0]-1.1+i*1.1,AT.care[1]+1+(i%2)*.2,PI*.9];
  if(focus==='updates'){if(readBy===m.n)return treeSpot();if(i<2&&!readBy)return[AT.updates[0]+.95+i*.7,AT.updates[1]+1.6+i*.15,-.6];}
  // at rest: the last to speak sit together, the newest poster is by the tree, the rest are about the green
  const talkers=[...new Set([...c.chat].reverse().map(x=>x.who))].filter(x=>x!=='You').slice(0,3),newest=[...c.posts].reverse().find(p=>!p.anon&&p.who!=='You')?.who;
  if(m.n===newest&&!(talkers[0]===m.n))return[AT.updates[0]+1.25,AT.updates[1]+1.5,.2];
  if(talkers.includes(m.n)&&si>=0)return seatPos(si);
  const w=FOLK.get(m.n)?.wander;return w||arcAt(i%7,min(7,n));}
function crowd(dt){const c=me_();if(folkOf!==c.id){FOLK.clear();folkOf=c.id;}
  const l=ME(c),gone=new Set(FOLK.keys());
  l.forEach((m,i)=>{gone.delete(m.n);let f=FOLK.get(m.n);const walkIn=fx.some(q=>q.kind==='walk'&&q.who.n===m.n);if(!f){const[x,z,r]=placeFor(c,m,i,l);f={x,z,ry:r,v:0,hop:0,wander:null,next:T+4+i*3.1};FOLK.set(m.n,f);}
    if(walkIn){const q=fx.find(q=>q.kind==='walk'&&q.who.n===m.n),k=clamp((T-q.t0)/q.dur,0,1);f.x=lerp(q.from[0],q.to[0],k);f.z=lerp(q.from[2],q.to[2],k);f.in=true;}else f.in=false;
    if(!calm&&focus==='home'&&T>f.next){f.next=T+9+((i*7.3+T)%8);const a=(T*1.7+i*2.4)%TAU;f.wander=f.wander&&i%2?null:[cos(a)*1.9+.2,1.9+sin(a)*1.1,a];}
    const[x,z,r]=placeFor(c,m,i,l),dx=x-f.x,dz=z-f.z,d=hyp(dx,dz);
    if(f.in){}
    else if(calm||manual()&&dt>1){f.x=x;f.z=z;f.v=0;f.ry=r;}
    else if(d>.06){const far=d>2.5?3.6:2.1;f.v=min(far,f.v+dt*7);const s=min(d,f.v*dt);f.x+=dx/d*s;f.z+=dz/d*s;f.gait=(f.gait||0)+s*5.2;f.hop=abs(sin(f.gait))*.11;turn(f,Math.atan2(dx,dz),dt*9);}
    else{f.v=0;f.hop=0;const sp=focus==='chat'&&actor&&T-actor.t0<4&&actor.who!==m.n?FOLK.get(actor.who):null;turn(f,sp?Math.atan2(sp.x-f.x,sp.z-f.z+.9):r,dt*5);}});
  for(const n of gone)FOLK.delete(n);}
function turn(f,to,k){let d=(to-f.ry)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;f.ry+=d*min(1,k);}
let cheerFor=null; // {n,t0}: someone whose words were just loved
AT.crowd=[0,0];SPOTS.push('crowd');BUILD.crowd=()=>{};
DRAW.crowd=(c,S)=>{const shown=msgAt(c)[0]?.who,wave_=S.waved,peek=!UI.stack.length;
  ME(c).forEach((m,i)=>{const f=FOLK.get(m.n);if(!f||f.in)return;const act_=actor?.who===m.n&&T-actor.t0<3&&(focus==='chat'||focus==='screen'||focus==='home'),a=act_?min(1,(T-actor.t0)*4)*min(1,(3-(T-actor.t0))*2):0,typing=S.typing===m.n,cheer=cheerFor?.n===m.n&&T-cheerFor.t0<1.8;
    const y=-.02+a*.22+f.hop+(act_&&!f.v?abs(sin((T-actor.t0)*9))*.08*a:0)+(cheer?abs(sin((T-cheerFor.t0)*8))*.22:0);
    person(null,f.x,f.z,{s:.7+a*.1,ry:f.ry*(1-a*.7),dress:m.dress,skin:m.skin,wrap:wrapCol(m.n),y,wave:act_||wave_===m.n,cheer,hat:m.role==='owner'?'#ffd15c':undefined});
    if(act_||typing){D(BOX,M(null,f.x-.2,y+.62,f.z+.3,-.3,0,0,.085,.13,.015),'#2a2a3a');D(BOX,M(null,f.x-.2,y+.62,f.z+.318,-.3,0,0,.068,.11,.004),'#bfe6ff',{em:1,noCast:true});}
    if(typing)for(let k=0;k<3;k++)D(DOT,M(null,f.x-.16+k*.16,1.36+abs(sin(T*6-k))*.09,f.z,0,0,0,.055),'#fffdf6',{em:1,noCast:true});
    if(focus==='chat'&&(act_||shown===m.n)&&!f.v)D(RING,M(null,f.x,.05,f.z,PI/2,0,0,.42+sin(T*4)*.03,.42,.6),'#ffd15c',{em:1,noCast:true});
    if(peek&&(focus==='people'&&i<7||focus==='chat'&&!f.v))board(null,f.x,y+(focus==='chat'?1.16:1.42+(i%2)*.28),f.z+.12,.6,.21,[[m.n,128]],{bg:focus==='chat'&&shown===m.n?'#ffd15c':'#fffdf6'});});};
seatOf=function(c,n){if(n==='You')return[zuri.x,1,zuri.z];const f=FOLK.get(n);return f?[f.x,1.05,f.z]:[AT.chat[0],1.05,AT.chat[1]];};
/* the fire and the ring of hours stay where they were; the people are drawn by the crowd */
DRAW.chat=c=>{const[x,z]=AT.chat;
  if(c.space==='faith')for(let k=0;k<3;k++){const f=1+sin(T*9+k*2)*.16;D(BEAK,M(null,x+(k-1)*.12,.08,z,0,0,sin(T*7+k)*.12,.17,.4*f,.17),['#ff8a3c','#ffc23e','#ff6a3c'][k],{em:1,noCast:true});}
  const chain=lastOf(c.chat.filter(m=>m.kind==='chain'&&!m.gone));
  if(chain)for(let h=0;h<24;h++){const a=h/24*TAU-PI/2,px=x+cos(a)*.78,pz=z+sin(a)*.68;D(CYL,M(null,px,0,pz,0,0,0,.035,.12,.035),'#f7efdc');if(chain.chain.slots[h])flame(px,.12,pz,.55,h);}};

/* ---------- evening lights, lanterns on the water, lanterns in the sky ---------- */
const STRING=[[[-2.35,4.5,-4.5],[-4.2,2.7,-3.6]],[[2.35,4.5,-4.5],[4.1,2.9,-3.4]],[[-4.2,2.7,-3.6],[-4.9,1.9,-.2]],[[4.1,2.9,-3.4],[4.8,2,-.1]]];
AT.lights=[0,0];SPOTS.push('lights');
BUILD.lights=()=>{for(const[a,b]of STRING){let p=a;for(let i=1;i<=8;i++){const k=i/8,q=[lerp(a[0],b[0],k),lerp(a[1],b[1],k)-sin(k*PI)*.5,lerp(a[2],b[2],k)];rod(null,p,q,.012,'#3a2f28');p=q;}}
  for(const[x,z]of[[-4.9,-.2],[4.8,-.1]]){rod(null,[x,0,z],[x,2.05,z],.055,'#70492c');BALL(null,x,2.08,z,.09,.09,.09,'#d9a441',{gloss:.8});}};
DRAW.lights=c=>{const on=clamp(env.night*1.6+.25,0,1),col=['#ffd98a','#ff9f7a','#ffe9b0','#a9d8ff','#c9f0a8'];
  STRING.forEach(([a,b],s)=>{for(let i=1;i<8;i++){const k=i/8;D(PUFF,M(null,lerp(a[0],b[0],k),lerp(a[1],b[1],k)-sin(k*PI)*.5-.08,lerp(a[2],b[2],k),0,0,0,.07,.085,.07),col[(i+s)%5],{em:on*(.8+.2*sin(T*2+i+s*3)),noCast:true});}});
  if(c.space!=='faith')return;
  // each prayer you have lit floats on the water; each one answered rises
  c.posts.filter(p=>p.type==='prayer'&&p.prayed&&!p.resolved).slice(0,6).forEach((p,i)=>{const a=-.5+i*.62+sin(T*.1+i)*.05,r=7.3+(i%2)*.6,x=sin(a)*r,z=cos(a)*r;D(CYL,M(null,x,-.46+sw(i)*.4,z,0,i,0,.2,.06,.2),'#8a5a36');D(BOX,M(null,x,-.27+sw(i)*.4,z,0,i,0,.12,.15,.12),'#ffcf7a',{em:.95});});
  c.posts.filter(p=>p.type==='prayer'&&p.resolved).slice(0,6).forEach((p,i)=>{const h=REDUCED?.4:(T*.045+i*.31)%1,x=-3+i*1.7+sin(T*.3+i)*.4;D(PUFF,M(null,x,2.5+h*7,-6.5-h*4,0,0,0,.26,.34,.26),'#ffb45e',{em:1,noCast:true});});};
/* what drifts in the air */
function air(dt){if(calm||scene!=='circle')return;const n=env.night,s=me_().space;
  if(n>.25&&rnd()<dt*4)parts.push({p:[rnd(-5,5),rnd(.4,1.6),rnd(-3.5,4.5)],v:[rnd(-.25,.25),rnd(-.05,.15),rnd(-.25,.25)],g:0,life:2.6,age:0,c:hex('#e6ff8a'),s:.1,k:0});
  if(n<.25&&rnd()<dt*2.4)parts.push({p:[rnd(-5.5,1),rnd(2.4,3.8),rnd(-4,3)],v:[rnd(.35,.7),rnd(-.32,-.18),rnd(-.1,.2)],g:0,life:6,age:0,c:hex(pick(s==='work'?['#ffffff','#eaf6ff']:s==='general'?['#ffb9cf','#ffe0a8']:['#ffc8dd','#fff4c9'])),s:.075,k:1});}

/* ---------- Zuri has more to say with her body ---------- */
const typingHere=()=>scene==='circle'&&!!me_().chatDraft;

const show3=show;
show=function(id){FOLK.clear();folkOf=null;lamps.x=lamps.t=0;spot=false;show3(id);if(circle(id)){timeName=timeNow(circle(id));env=JSON.parse(JSON.stringify(TIMES[timeName]));stage.dataset.space=circle(id).space;}else stage.dataset.space='sea';};
const update3=update;
update=function(dt){if(scene==='circle'){lamps.t=(focus==='screen'||focus==='chat')&&!UI.stack.length||tour?1:0;if(calm||manual())lamps.x=lamps.t;else lamps.step(dt);easeEnv(dt);crowd(dt);air(dt);}
  update3(dt);if(typingHere()&&focus==='chat'&&!zuri.prop){zuri.mood='up';}else if(zuri.mood==='up')zuri.mood='open';};
