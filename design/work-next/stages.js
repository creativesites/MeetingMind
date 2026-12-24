'use strict';
/* One small world per page. build() is scenery that never changes (baked once); draw() reacts to the
   data every frame; taps() is what a finger can touch. All of it uses the same few solids. */
const rolling=(amp,flat=6)=>(x,z)=>{const far=max(0,hyp(x*.8,z*.7)-flat);return min(far*far*.012*amp*(1+.6*sin(x*.3)+.4*sin(z*.4+x*.2)),3.2*amp);};
const earth=(a,b,extra)=>(x,z)=>{const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);let c=mix3(hex(a),hex(b),n);const f=sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9);c=c.map(v=>v*(1+f*.035));return extra?extra(c,x,z):c;};
const paved=(cx,cz,rx,rz,col)=>(c,x,z)=>mix3(c,hex(col),clamp((1.15-hyp((x-cx)/rx,(z-cz)/rz))*3,0,1));
const HILLS=['#8fbf7e','#8cb3a0','#a3b9c4'],GRASS=['#5e9a3a','#c6dd70'];
const meadowGround=(pave)=>({h:rolling(.6,6.5),c:earth('#72ad46','#a7c95c',pave)});

const POT=lathe([[.02,0],[.2,0],[.38,.2],[.4,.45],[.28,.62],[.18,.68],[.23,.74],[.02,.74]],22);
const tag=(x,y,z,w,text,o={})=>board(null,x,y,z,w,o.h||.26,[[text,o.size||96]],{bg:o.bg||'#fff6df',ink:o.ink||'#3a2a1a',edge:o.edge||'#7a5230',ry:o.ry||0,em:.3});
const gem=(x,y,z,c='#e5484d')=>{const b=y+(REDUCED?0:abs(sin(T*3+x))*.12);D(BEAK,M(null,x,b+.16,z,PI,T,0,.12,.22,.12),c,{em:.6});D(BEAK,M(null,x,b+.16,z,0,T,0,.12,.11,.12),c,{em:.6});};
const sway=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
const around=(z=-4,o={})=>{tree('oak',-4.2,z,1.05);tree('blossom',4.2,z-.4,1);tree('violet',-5.4,z-4,1.1);tree('acacia',5.6,z-3.5,1.15);tree('fruit',1.4,z-5,.95);
  if(!o.bare){border(-3.1,2.6,.9,1.1,26,['tulip','daisy','lavender','blue']);border(3.1,2.6,.9,1.1,26,['gold','daisy','tulip','lavender']);}};
const lamp=(x,z,h=1.4)=>{rod(null,[x,0,z],[x,h,z],.045,'#3a3550');BALL(null,x,h+.12,z,.15,.17,.15,'#ffe6a3',{em:.4+env.night*.6});D(CYL,M(null,x,h+.26,z,0,0,0,.17,.05,.17),'#3a3550');};
const table=(x,y,z,sx,sz,c='#a9794c')=>{for(const a of[-1,1])for(const b of[-1,1])D(CYL,M(null,x+a*(sx-.12),0,z+b*(sz-.1),0,0,0,.07,y,.07),'#6e4a33');D(BOX,M(null,x,y+.05,z,0,0,0,sx,.055,sz),c,{gloss:.25});};
const sheetProp=(x,y,z,ry,c='#fbf6ec',s=1)=>{D(BOX,M(null,x,y,z,0,ry,0,.2*s,.008,.27*s),c,{em:.2});for(let i=0;i<3;i++)D(BOX,M(null,x,y+.012,z-.12*s+i*.1*s,0,ry,0,.13*s,.002,.012),'#9a94b8',{em:.2,noCast:true});};
const parcel=(x,y,z,c,s=1,ry=0)=>{D(BOX,M(null,x,y+.17*s,z,0,ry,0,.22*s,.17*s,.2*s),c,{rim:.35});D(BOX,M(null,x,y+.17*s,z,0,ry,0,.04*s,.176*s,.206*s),'#fbf6ec');D(BOX,M(null,x,y+.17*s,z,0,ry,0,.226*s,.176*s,.04*s),'#fbf6ec');BALL(null,x,y+.37*s,z,.06*s,.04*s,.06*s,'#fbf6ec');};
const envelope=(x,y,z,ry,tilt=0,s=1)=>{const m=M(null,x,y,z,tilt,ry,0,s);D(BOX,M(m,0,0,0,0,0,0,.3,.2,.015),'#fbf6ec',{em:.25});rod(m,[-.3,.2,.02],[0,0,.02],.012,'#c9a45a');rod(m,[.3,.2,.02],[0,0,.02],.012,'#c9a45a');BALL(m,0,.0,.03,.05,.05,.02,'#d9453b',{em:.3});};

/* a house is a project: a floor for each piece done, scaffolding for what is left */
function projectHouse(x,z,p,s=1,o={}){
  const m=M(null,x,0,z,0,o.ry||0,0,s),h=.36,total=Math.min(p.total,6),done=Math.min(p.done+(o.extra||0),total),grow=o.grow??1;
  D(BOX,M(m,0,.05,0,0,0,0,.84,.06,.72),'#a89c8e',{rim:.1});
  for(let f=0;f<done;f++){const y=.11+f*h*grow+h/2,w=.58-f*.022;D(BOX,M(m,0,y,0,0,0,0,w,h/2*.94,w*.74),f%2?tint(p.color,1.14):hex(p.color),{rim:.25});
    D(BOX,M(m,0,y+h/2,0,0,0,0,w+.045,.02,w*.74+.045),'#fbf1d8');
    for(const wx of[-.27,0,.27])if(f||wx)D(BOX,M(m,wx,y,w*.74+.01,0,0,0,.075,.1,.008),'#fff3b0',{em:p.locked?0:.3+env.night*.7,gloss:1});}
  const top=.11+Math.max(done,1)*h*grow;
  D(BOX,M(m,0,.29,.45,0,0,0,.11,.18,.008),'#6d4526');BALL(m,.06,.29,.465,.018,.018,.012,'#ffd15c',{em:.6});
  if(o.scaffold&&done<total){const t2=.11+total*h;for(const a of[-.56,.56])for(const b of[-.4,.4])rod(m,[a,top,b],[a,t2,b],.018,'#c9a45a');
    for(let f=done+1;f<=total;f++){const y=.11+f*h;for(const b of[-.4,.4])rod(m,[-.56,y,b],[.56,y,b],.014,'#c9a45a');for(const a of[-.56,.56])rod(m,[a,y,-.4],[a,y,.4],.014,'#c9a45a');}}
  else{D(BEAK,M(m,0,top,0,0,PI/4,0,.74,.46,.58),'#8b4a3a',{rim:.3});rod(m,[0,top+.3,0],[0,top+.95,0],.018,'#70492c');
    D(BOX,M(m,.21,top+.82,0,0,REDUCED?0:sin(T*3+x)*.25,0,.2,.12,.008),{late:'#e5484d',risk:'#f2a33a',good:'#3f9a52'}[p.health],{em:.4});}
  if(p.locked){BALL(m,0,top+.62,.2,.14,.14,.08,'#f2bc55',{em:.5});D(RING,M(m,0,top+.72,.2,0,0,0,.1,.12,.2),'#f2bc55',{em:.5});}
  const lit=Math.min(p.news,4);if(lit&&!o.noNews){const lz=.7;rod(m,[-.66,.95,lz],[.66,.95,lz],.012,'#70492c');for(const e of[-.66,.66])rod(m,[e,0,lz],[e,1,lz],.018,'#70492c');
    for(let k=0;k<lit;k++){const lx=-(lit-1)*.14+k*.28,ly=.8+(REDUCED?0:sin(T*2+k+x)*.02);D(BOX,M(m,lx,ly,lz,0,0,0,.1,.13,.1),'#ffd15c',{em:1});D(BOX,M(m,lx,ly+.15,lz,0,0,0,.125,.022,.125),'#7a4a20');}}
  return top*s;}

/* two arrows pointing different ways: the notes give two answers */
function signpost(x,z,clash){const pick=clash.picked;rod(null,[x,0,z],[x,1.55,z],.055,'#70492c');
  [[-1,clash.a,'a',1.4],[1,clash.b,'b',1.05]].forEach(([s,v,k,y])=>{if(pick&&pick!==k)return;const c=pick?'#3f9a52':'#f2a51f';
    board(null,x+s*.38,y,z+.02,.72,.27,[[v[0].replace('ober','').toUpperCase(),120]],{bg:pick?'#d9f2dd':'#ffe3a3',edge:c,em:.5});D(BEAK,M(null,x+s*.76,y,z,0,0,-s*PI/2,.15,.16,.04),c,{em:.6});});}

/* something that flies from one spot to another, then makes a little burst */
const FX=[];
function fly(from,to,color,o={}){FX.push({from,to,color,t:0,d:o.d||.9,arc:o.arc??1.4,kind:o.kind||'parcel',done:o.done});}
function drawFx(){for(const f of FX){const k=ease(min(1,f.t/f.d)),p=[lerp(f.from[0],f.to[0],k),lerp(f.from[1],f.to[1],k)+sin(k*PI)*f.arc,lerp(f.from[2],f.to[2],k)];
  if(f.kind==='card')sheetProp(p[0],p[1],p[2],k*TAU,f.color,1.1);else if(f.kind==='block')D(BOX,M(null,p[0],p[1],p[2],0,k*PI,0,.3,.16,.22),f.color,{em:.3});else parcel(p[0],p[1]-.17,p[2],f.color,.9,k*TAU);}}
function stepFx(dt){for(let i=FX.length-1;i>=0;i--){const f=FX[i];f.t+=dt;if(f.t>=f.d){FX.splice(i,1);puff(f.to,26,{c:'#ffd45e',s:.16,up:1.6,spread:1,life:.9,k:2});chime();f.done?.();}}}

/* ---------- the scenes ---------- */
const HOUSE_AT=[[-1.2,-2.55],[1.2,-2.55],[-2.05,0],[2.05,0]];
const STAGES={
/* the town: every project, the next meeting, the post, in one look */
town:{cam:{dist:14.8,pitch:.62,ty:.4,tz:-.6},zuri:[.1,1.55],
  ground:meadowGround(paved(0,-.4,2.1,2,'#d9bd8c')),
  build(){path([[.1,5],[0,2.6],[0,.4],[0,-2.2]]);path([[0,.2],[-1.7,.6]]);path([[0,.2],[1.7,.6]]);path([[0,-.9],[-1.6,-1.9]]);path([[0,-.9],[1.6,-1.9]]);around(-4.4);
    D(BOX,M(null,0,1.35,-3.4,0,0,0,.5,1.35,.42),'#f0dbb0',{rim:.2});D(BEAK,M(null,0,2.7,-3.4,0,PI/4,0,.9,.85,.82),'#b5562f');D(BOX,M(null,0,.45,-2.96,0,0,0,.18,.45,.02),'#6d4526');
    lamp(-1,1.9,1);lamp(1,1.9,1);},
  draw(){const nm=MEETINGS[0];
    D(DISC,M(null,0,2.15,-2.96,PI/2,0,0,.32),'#fff8e4',{em:.45});const a=2/12*TAU;rod(null,[0,2.15,-2.93],[sin(a)*.2,2.15+cos(a)*.2,-2.93],.022,'#3a2a1a');rod(null,[0,2.15,-2.92],[0,2.42,-2.92],.012,'#e5484d');
    PROJECTS.forEach((p,i)=>{const[x,z]=HOUSE_AT[i],top=projectHouse(x,z,p,.82,{noNews:i<2});tag(x,.12,z+.72,.95,p.short,{size:p.short.length>7?84:104});if(p.health==='late')gem(x-.4,top+.6,z);if(p.clash&&!p.clash.picked)signpost(x+(x<0?.7:-.7),z+.55,p.clash);});
    /* the next meeting: a table under thatch */
    D(CYL,M(null,0,0,-.75,0,0,0,.06,.55,.06),'#6e4a33');D(DISC,M(null,0,.56,-.75,0,0,0,.55),'#a9794c');for(let i=0;i<3;i++){const b=i/3*TAU+.5;D(CYL,M(null,cos(b)*.75,0,-.75+sin(b)*.55,0,0,0,.14,.28,.14),'#8b5a36');sheetProp(cos(b)*.28,.58,-.75+sin(b)*.22,b,'#fbf6ec',.7);}
    tag(0,1.15,-.75,1.15,nm.time+'  '+nm.in.toUpperCase(),{size:76,bg:'#ffd15c'});
    /* the post */
    D(BOX,M(null,-.95,.4,1.3,0,.3,0,.24,.3,.2),'#d9453b',{gloss:.6});D(CYL,M(null,-.95,.7,1.1,PI/2,.3,0,.24,.4,.24),'#d9453b',{gloss:.6});D(BOX,M(null,-.89,.55,1.52,0,.3,0,.14,.025,.008),'#3a1a1a');
    if(INBOX.length)tag(-.95,1.25,1.3,.5,String(INBOX.length),{size:140,h:.34,bg:'#ffd15c'});
    person(null,1.05,1.15,{ry:-.6,dress:'#2f6f9f',hat:'#d9b46a',wave:true});butterfly(-1.8,1.6,-1,1,'#ffb13c');butterfly(2,1.4,1,2,'#8fb4ff');},
  taps(){return [...PROJECTS.map((p,i)=>[[HOUSE_AT[i][0],.8,HOUSE_AT[i][1]],46,()=>go('project',p.id)]),[[0,.6,-.75],42,()=>go('prepare','m1')],[[0,2.1,-3.2],40,()=>go('meetings')],[[-.95,.6,1.3],36,()=>go('inbox')],[[1.05,.9,1.15],34,()=>go('add')]];}},

projects:{cam:{dist:11.8,pitch:.42,ty:1.05,tz:-.3},zuri:[.85,1.05],ground:meadowGround(paved(0,-.3,3,1.9,'#d6bb8d')),
  build(){path([[0,5],[0,1.2]]);around(-3.6);},
  draw(){[[-1.75,-.2],[0,-.9],[1.75,-.2]].forEach(([x,z],i)=>{const p=PROJECTS[i],top=projectHouse(x,z,p,.95,{scaffold:true});tag(x,.14,z+.82,1.05,p.short,{size:96});if(p.health==='late')gem(x,top+1,z);});
    person(null,-2.6,1.4,{ry:.7,dress:'#f2a33a',hat:'#ffd12e'});},
  taps(){return [[-1.75,-.2],[0,-.9],[1.75,-.2]].map(([x,z],i)=>[[x,1,z],52,()=>go('project',PROJECTS[i].id)]);}},

project:{cam:{dist:11.4,pitch:.36,ty:1.4,tz:-.4},zuri:[1.4,.55],ground:meadowGround(paved(-.2,-.4,2.3,1.8,'#d6bb8d')),
  build(){around(-3.8,{bare:true});border(-2.6,1.8,.8,.7,20,['daisy','tulip','blue']);border(2.7,1.6,.8,.7,18,['gold','lavender']);},
  draw(S){const p=P(ARG);projectHouse(-.35,-.6,p,1.35,{scaffold:true,extra:p.extra||0});
    /* the crane lifts a block each time something gets done */
    rod(null,[1.85,0,-1.4],[1.85,3.5,-1.4],.07,'#f2bc55');rod(null,[2.3,3.4,-1.4],[-.2,3.4,-1.4],.05,'#f2bc55');D(BOX,M(null,2.3,3.25,-1.4,0,0,0,.18,.18,.18),'#6d4526');
    const hy=2.95+(REDUCED?0:sin(T*1.3)*.08);rod(null,[.35,3.4,-1.4],[.35,hy,-1.4],.01,'#3a2a1a');D(BOX,M(null,.35,hy-.1,-1.4,0,sway(1)*4,0,.22,.12,.16),p.color,{em:.2});
    for(let i=0;i<4;i++)D(BOX,M(null,1.55+(i%2)*.34,.13+(i>>1)*.24,.35,0,.1*i,0,.15,.11,.2),p.color,{rim:.3});
    if(p.clash)signpost(-1.6,.55,p.clash);
    else if(!p.locked)person(null,-1.5,.75,{ry:.4,dress:'#2f8f6b'});
    if(p.locked){D(BOX,M(null,0,.5,1.1,0,0,0,1.6,.05,.03),'#f2bc55',{em:.4});for(const s of[-1.6,0,1.6])rod(null,[s,0,1.1],[s,.7,1.1],.04,'#70492c');}},
  taps(){return [[[-1.6,1.2,.55],48,()=>{const c=P(ARG).clash;if(c)scrollToId('clash');}]];}},

promises:{cam:{dist:12.4,pitch:.62,ty:.3,tz:-.6},zuri:[1.15,.75],
  ground:{h:(x,z)=>{const r=abs(z+.55);return r<.75?-.42*ease(clamp((.75-r)/.3,0,1)):rolling(.6,6.5)(x,z);},c:earth('#72ad46','#a7c95c',(c,x,z)=>abs(z+.55)<.85?mix3(c,hex('#d8c393'),clamp((.85-abs(z+.55))*5,0,1)):c)},
  pools:[[0,-.14,-.55,14,.66]],avoid:(x,z)=>abs(z+.55)<.9,
  build(){around(-4);for(let i=0;i<9;i++){const z=-1.45+i*.225;D(BOX,M(null,.0,.07+sin(i/8*PI)*.28,z,0,0,0,.5,.035,.1),'#a9744a');}
    for(const s of[-.5,.5]){for(let i=0;i<=4;i++){const z=-1.45+i*.45,y=.07+sin(i/4*PI)*.28;rod(null,[s,y,z],[s,y+.4,z],.028,'#70492c');}}
    for(const[x,z]of[[-3,.1],[3.1,.15],[-2.6,-1.25],[2.7,-1.3]])bush(x,z,.3);},
  draw(){const a=mine(),b=theirs();
    tag(-1.45,.95,.3,1.25,'YOU OWE  '+a.length,{size:96,bg:'#ffd15c'});tag(1.45,1.05,-1.95,1.5,'OWED TO YOU  '+b.length,{size:88,bg:'#cfe4ff'});
    a.slice(0,5).forEach((t,i)=>{const x=-1.95+(i%3)*.62,z=.45+(i/3|0)*.55;parcel(x,0,z,P(t.p).color,1,i*.3);if(t.late)gem(x,.55,z);});
    b.slice(0,4).forEach((t,i)=>{const x=.95+i*.68,z=-1.85;parcel(x,0,z,P(t.p).color,.9,-i*.2);if(t.late)gem(x,.55,z);});
    person(null,2.6,-2.3,{ry:-.3,dress:'#4f8fd8',s:.9});},
  taps(){return [...mine().slice(0,5).map((t,i)=>[[-1.95+(i%3)*.62,.2,.45+(i/3|0)*.55],30,()=>go('promise',t.id)]),...theirs().slice(0,4).map((t,i)=>[[.95+i*.68,.2,-1.85],30,()=>go('promise',t.id)])];}},

promise:{cam:{dist:6.6,pitch:.42,ty:.85,tz:0},zuri:[1.05,.6],ground:meadowGround(paved(0,0,1.8,1.4,'#d9bd8c')),
  build(){around(-3.4,{bare:true});border(-2.2,1.2,.6,.6,14,['daisy','tulip']);border(2.3,1,.6,.6,14,['gold','blue']);},
  draw(){const t=PROMISES.find(t=>t.id===ARG)||PROMISES[0];table(0,.72,-.1,.95,.55);
    if(!t.done){parcel(-.15,.78,-.1,P(t.p).color,1.5,sin(T*.5)*.12);if(t.late)gem(-.15,1.75,-.1);}else{D(DISC,M(null,0,1.2,-.1,PI/2,0,0,.45),'#3f9a52',{em:.6});rod(null,[-.2,1.2,-.05],[-.05,1.05,-.05],.05,'#fff',{em:1});rod(null,[-.05,1.05,-.05],[.25,1.38,-.05],.05,'#fff',{em:1});}
    person(null,-1.3,-.25,{ry:.7,dress:who(t.who==='me'?t.to:t.who).dress});},
  taps(){return [];}},

meetings:{cam:{dist:11.5,pitch:.5,ty:.7,tz:-.6},zuri:[-1.6,1.3],ground:meadowGround(paved(0,-.3,2.9,1.5,'#d9bd8c')),
  build(){around(-4);path([[-3.4,.9],[-1.6,.35],[0,.7],[1.6,.35],[3.4,.9]],.5);
    D(BOX,M(null,0,1.2,-2.4,0,0,0,.45,1.2,.4),'#f0dbb0');D(BEAK,M(null,0,2.4,-2.4,0,PI/4,0,.8,.75,.75),'#b5562f');},
  draw(){D(DISC,M(null,0,1.9,-1.98,PI/2,0,0,.3),'#fff8e4',{em:.45});rod(null,[0,1.9,-1.95],[.17,2,-1.95],.022,'#3a2a1a');rod(null,[0,1.9,-1.94],[0,2.16,-1.94],.012,'#e5484d');
    MEETINGS.forEach((m,i)=>{const x=-1.8+i*1.8,z=i===1?-.2:-.55;thatchShade(x,z,.55);D(DISC,M(null,x,.42,z,0,0,0,.32),'#a9794c');D(CYL,M(null,x,0,z,0,0,0,.05,.42,.05),'#6e4a33');
      tag(x,1.55,z+.4,1.2,m.day.toUpperCase()+' '+m.time,{size:84,bg:m.next?'#ffd15c':'#fff6df'});if(m.next)gem(x,1.9,z);});
    person(null,1.9,1.05,{ry:-.5,dress:'#8a66cc'});},
  taps(){return MEETINGS.map((m,i)=>[[-1.8+i*1.8,.7,i===1?-.2:-.55],46,()=>go('prepare',m.id)]);}},

prepare:{cam:{dist:9.8,pitch:.62,ty:.6,tz:-.35},zuri:[1.6,.85],ground:meadowGround(paved(0,-.2,2.2,1.8,'#d9bd8c')),
  build(){around(-3.6,{bare:true});border(-2.7,1.6,.6,.6,14,['daisy','tulip']);border(2.7,1.6,.6,.6,14,['gold','lavender']);lamp(-2.2,-1.2);lamp(2.2,-1.2);},
  draw(){const m=MEETINGS.find(m=>m.id===ARG)||MEETINGS[0];D(CYL,M(null,0,0,-.2,0,0,0,.1,.66,.1),'#6e4a33');D(DISC,M(null,0,.68,-.2,0,0,0,1.05),'#a9794c',{gloss:.2});D(CYL,M(null,0,.6,-.2,0,0,0,1.06,.07,1.06),'#8b5a36');
    const on=AGENDA.filter(a=>a.on);on.forEach((a,i)=>{const x=-.6+i*(1.2/Math.max(1,on.length-1||1)),z=.05+abs(i-(on.length-1)/2)*-.14;sheetProp(x,.72,z,(i-1)*-.25,['#ffe08a','#bfe6ff','#ffc4da','#d9f2dd'][i%4],1);});
    const seats=[[-1.55,-.55,1.1],[1.55,-.55,-1.1],[0,-1.7,0]];m.who.slice(0,3).forEach((id,i)=>{const[x,z,ry]=seats[i];person(null,x,z,{ry,dress:who(id).dress});tag(x,1.6,z,.7,first(id).toUpperCase(),{size:110});});
    D(POT,M(null,.05,.69,-.6,0,0,0,.2),'#c9744f');D(LEAF,M(null,.05,.93,-.6,1.3,T*.2,0,.12,.1,.2),'#5aa64c');},
  taps(){return [];}},

wrapup:{cam:{dist:10,pitch:.62,ty:.6,tz:-.3},zuri:[-2.25,.6],ground:meadowGround(paved(0,-.2,2.4,1.7,'#d9bd8c')),
  build(){around(-3.6,{bare:true});lamp(-2.5,-.8);lamp(2.5,-.8);},
  draw(){table(0,.66,-.35,1.95,.75);const kinds=[['Decided','#ffd15c','DECIDED'],['To do','#8f91f4','TO DO'],['Owed to you','#6fc3a5','OWED TO YOU']];
    kinds.forEach(([k,c,label],i)=>{const x=-1.25+i*1.25,z=-.6;D(BOX,M(null,x,.76,z,0,0,0,.47,.04,.36),tint(c,.8));for(const s of[-1,1]){D(BOX,M(null,x+s*.47,.9,z,0,0,0,.035,.16,.36),c);}D(BOX,M(null,x,.9,z-.36,0,0,0,.47,.16,.035),c);D(BOX,M(null,x,.86,z+.36,0,0,0,.47,.11,.035),c);
      const n=WRAP.filter((w,j)=>w.k===k&&SORT.kept.has(j)).length;for(let j=0;j<n;j++)sheetProp(x,.82+j*.03,z,sin(j*7)*.2,'#fbf6ec',1.1);
      tag(x,.45,.42,1.05,label+(n?'  '+n:''),{size:label.length>7?78:96});});
    if(SORT.i<WRAP.length)sheetProp(0,.75+(REDUCED?0:sin(T*3)*.05)+.08,.12,sin(T)*.1,'#fff',1.35);},
  taps(){return [];}},

add:{cam:{dist:8.8,pitch:.45,ty:.85,tz:-.2},zuri:[-1.55,1],ground:meadowGround(paved(0,-.1,2.4,1.7,'#d6b488')),
  build(){around(-3.6,{bare:true});border(-2.8,1.6,.6,.6,14,['daisy','tulip']);
    /* the reading machine */
    D(BOX,M(null,.35,.7,-.65,0,0,0,.75,.7,.5),'#e9d3a8',{rim:.3});D(BOX,M(null,.35,1.45,-.65,0,0,0,.82,.06,.56),'#b5562f');D(BOX,M(null,.35,.75,-.13,0,0,0,.45,.32,.02),'#3a2f4f');
    D(lathe([[.02,0],[.14,0],[.16,.2],[.42,.5],[.38,.52],[.02,.4]],20),M(null,-.05,1.48,-.65),'#d9a441',{gloss:.8});D(CYL,M(null,.8,1.48,-.65,0,0,0,.08,.5,.08),'#8a8f9c');},
  draw(){const busy=SORT.reading;
    for(let i=0;i<3;i++)D(RING,M(null,.1+i*.28,.75,-.1,0,0,(busy?T*(i%2?-5:5):T*.4)+i,.11,.11,.2),['#ffd15c','#8f91f4','#6fc3a5'][i],{em:.7});
    if(busy){const k=(T*1.4)%1;sheetProp(-.05,2.55-k*.9,-.65,k*3,'#fbf6ec',1.2);if(!REDUCED&&rnd()<.12)puff([.8,2.05,-.65],3,{c:'#ffffff',s:.22,up:.8,spread:.2,life:1,g:.6});}
    const n=SORT.read?SORT.found.length:0;for(let i=0;i<Math.min(n,5);i++){const x=1.45+(i%2)*.5,z=.05+i*.22;sheetProp(x,.05+i*.015,z,.3*(i%2?1:-1),['#ffe08a','#bfe6ff','#ffc4da','#d9f2dd','#fbf6ec'][i],1.2);}
    if(!busy&&!SORT.read)envelope(-.05,2.25+(REDUCED?0:sin(T*2)*.08),-.55,0,-.2,1.1);
    D(BOX,M(null,-1.9,.4,-.4,0,.4,0,.26,.32,.22),'#d9453b',{gloss:.6});D(CYL,M(null,-1.9,.72,-.62,PI/2,.4,0,.26,.44,.26),'#d9453b',{gloss:.6});},
  taps(){return [];}},

inbox:{cam:{dist:7.6,pitch:.4,ty:.9,tz:-.2},zuri:[1.15,.8],ground:meadowGround(paved(0,0,1.9,1.5,'#d6b488')),
  build(){around(-3.4,{bare:true});border(-2.2,1.1,.6,.6,16,['daisy','tulip','blue']);border(2.3,.9,.6,.6,14,['gold','lavender']);},
  draw(){D(CYL,M(null,-.3,0,-.4,0,0,0,.09,.8,.09),'#70492c');D(BOX,M(null,-.3,1.05,-.4,0,0,0,.55,.34,.4),'#d9453b',{gloss:.7});D(CYL,M(null,-.3,1.38,-.8,PI/2,0,0,.55,.8,.55),'#d9453b',{gloss:.7});D(BOX,M(null,-.3,1.2,.02,0,0,0,.3,.035,.01),'#3a1a1a');
    INBOX.forEach((x,i)=>envelope(-.62+i*.34,1.62+(REDUCED?0:sin(T*2+i)*.05),-.15+i*.04,(i-1)*-.3,-.15,.8));
    rod(null,[.28,1.2,-.4],[.28,1.8,-.4],.02,'#f2bc55');if(INBOX.length)D(BOX,M(null,.42,1.72,-.4,0,0,0,.14,.09,.01),'#f2bc55',{em:.5});},
  taps(){return [];}},

library:{cam:{dist:9,pitch:.34,ty:.85,tz:-.6},zuri:[.1,.9],ground:meadowGround(paved(0,-.2,2.6,1.7,'#d9bd8c')),
  build(){around(-4,{bare:true});border(-2.8,1.3,.5,.6,12,['daisy','tulip']);border(2.8,1.3,.5,.6,12,['gold','blue']);
    for(const x of[-1.15,1.15]){D(BOX,M(null,x,1.15,-1.22,0,0,0,1,1.15,.05),'#6d4526');for(let r=0;r<4;r++)D(BOX,M(null,x,.06+r*.72,-.98,0,0,0,1.02,.035,.28),'#8a5a36');for(const s of[-1,1])D(BOX,M(null,x+s*1,1.15,-.98,0,0,0,.05,1.15,.28),'#8a5a36');D(BOX,M(null,x,2.34,-.98,0,0,0,1.08,.05,.34),'#8a5a36');}},
  draw(){let s=seed;seed=9;PROJECTS.slice(0,3).forEach((p,r)=>{for(const bx of[-1.15,1.15]){let x=bx-.88;while(x<bx+.82){const w=rnd(.05,.09),h=rnd(.22,.3),real=rnd()<.8;if(real)D(BOX,M(null,x+w,.1+r*.72+h,-.95,0,0,0,w,h,.2),rnd()<.75?p.color:pick(['#f2bc55','#fbf1d8','#6fc3a5']),{rim:.35});x+=w*2.2;}}
      tag(-1.15,.72+r*.72-.11,-.66,.8,p.short,{size:100,h:.19});});seed=s;
    lamp(2.45,-.3,1.3);},
  taps(){return [];}},

note:{cam:{dist:6.2,pitch:.5,ty:.8,tz:0},zuri:[1.05,.45],ground:meadowGround(paved(0,0,1.7,1.3,'#d9bd8c')),
  build(){around(-3.4,{bare:true});border(-2,1,.6,.5,12,['daisy','blue']);border(2.1,.9,.6,.5,12,['gold','tulip']);},
  draw(){table(0,.7,-.1,1,.6);const m=M(null,0,.78,-.05,0,0,0);for(const s of[-1,1]){D(BOX,M(m,s*.3,.03,0,0,0,s*.07,.3,.015,.4),'#fbf6ec',{em:.2});for(let i=0;i<6;i++)D(BOX,M(m,s*.3,.06,-.28+i*.11,0,0,s*.07,.22,.002,.014),i===2&&s>0?'#f2bc55':'#9a94b8',{em:.3,noCast:true});}
    lamp(-1.6,-.5,1.35);D(POT,M(null,.75,.76,-.45,0,0,0,.16),'#c9744f');},
  taps(){return [];}},

people:{cam:{dist:10,pitch:.55,ty:.6,tz:-.4},zuri:[0,1.4],ground:meadowGround(paved(0,-.3,2.6,2,'#d9bd8c')),
  pools:[[0,.2,-.5,.55,.55]],
  build(){around(-4);D(CYL,M(null,0,0,-.5,0,0,0,.66,.18,.66),'#cfc8ba');D(CYL,M(null,0,.18,-.5,0,0,0,.1,.55,.1),'#cfc8ba');D(DISC,M(null,0,.75,-.5,0,0,0,.28),'#cfc8ba');},
  draw(){if(!REDUCED&&rnd()<.5)puff([0,.82,-.5],2,{c:'#bfe6ff',s:.08,up:1.2,spread:.35,life:.8});
    [[-1.85,.25],[-1,-1.7],[1,-1.7],[1.85,.25]].forEach(([x,z],i)=>{const p=PEOPLE[i],n=open().filter(t=>t.who===p.id).length;person(null,x,z,{ry:-x*.3,dress:p.dress,wave:i===0});tag(x,.12,z+.55,.75,first(p.id).toUpperCase(),{size:110});if(n)gem(x,1.6,z,'#4f8fd8');});},
  taps(){return [[-1.85,.25],[-1,-1.7],[1,-1.7],[1.85,.25]].map(([x,z],i)=>[[x,.8,z],38,()=>go('person',PEOPLE[i].id)]);}},

person:{cam:{dist:8.2,pitch:.34,ty:.72,tz:-.2},zuri:[0,1.2],ground:meadowGround(paved(0,-.1,2.2,1.5,'#d9bd8c')),
  build(){around(-3.6,{bare:true});border(-2.6,1.2,.6,.6,14,['daisy','tulip']);border(2.7,1,.5,.6,12,['gold','lavender']);},
  draw(){const who_=who(ARG),a=mine().filter(t=>t.to===ARG),b=theirs().filter(t=>t.who===ARG),tilt=clamp((a.length-b.length)*.09,-.22,.22)+(REDUCED?0:sin(T*1.2)*.015);
    D(BEAK,M(null,0,0,-.5,0,0,0,.4,1.55,.4),'#d9a441',{gloss:.7});const m=M(null,0,1.55,-.5,0,0,tilt);D(BOX,M(m,0,0,0,0,0,0,1.35,.04,.06),'#d9a441',{gloss:.8});BALL(m,0,.02,0,.11,.11,.11,'#d9a441',{gloss:1});
    [[-1,a],[1,b]].forEach(([s,list])=>{const x=s*1.3*cos(tilt),y=1.55+s*1.3*sin(tilt)-.55;rod(null,[x,y+.55,-.5],[x-.3,y,-.5],.01,'#8a8f9c');rod(null,[x,y+.55,-.5],[x+.3,y,-.5],.01,'#8a8f9c');D(CYL,M(null,x,y-.04,-.5,0,0,0,.45,.05,.45),'#e9d3a8',{gloss:.6});list.slice(0,3).forEach((t,i)=>parcel(x-.17+i*.19,y,-.5+(i%2)*.1,P(t.p).color,.62,i));});
    tag(-1.1,.16,.55,.9,'YOU '+a.length,{size:110});tag(1.1,.16,.55,.9,who_.name.split(' ')[0].toUpperCase()+' '+b.length,{size:100});
    person(null,-1.75,-1,{ry:.6,dress:who_.dress});},
  taps(){return [];}},

decisions:{cam:{dist:9.6,pitch:.42,ty:.6,tz:-.4},zuri:[0,.95],ground:meadowGround(paved(0,-.3,2.7,1.5,'#cfc3a8')),
  build(){around(-4);path([[-3,.9],[0,.4],[3,.9]],.45);},
  draw(){DECISIONS.slice(0,4).forEach((d,i)=>{const x=-1.8+i*1.2,z=-.6-(i%2)*.35;D(BOX,M(null,x,.55,z,0,(i-1.5)*-.08,0,.42,.55,.11),'#d8d2c4',{rim:.3});D(CYL,M(null,x,1.1,z+.11,-PI/2,(i-1.5)*-.08,0,.42,.22,.42),'#d8d2c4');
      for(let k=0;k<3;k++)D(BOX,M(null,x,.82-k*.14,z+.125,0,(i-1.5)*-.08,0,.26-k*.03,.018,.005),'#8a8472');
      if(d.ok){D(DISC,M(null,x,.33,z+.135,PI/2,0,0,.15),'#3f9a52',{em:.5});rod(null,[x-.07,.33,z+.15],[x-.02,.28,z+.15],.018,'#fff',{em:1});rod(null,[x-.02,.28,z+.15],[x+.08,.39,z+.15],.018,'#fff',{em:1});}else gem(x,1.45,z,'#f2a33a');});},
  taps(){return [];}},

ask:{cam:{dist:7,pitch:.3,ty:.95,tz:0},zuri:[0,.35],ground:meadowGround(paved(0,0,2,1.4,'#d9bd8c')),
  build(){around(-3.4,{bare:true});border(-2.2,.9,.6,.6,14,['daisy','blue','lavender']);border(2.2,.9,.6,.6,14,['gold','tulip','daisy']);},
  draw(){for(let i=0;i<5;i++){const a=(REDUCED?0:T*.35)+i*TAU/5,x=sin(a)*1.45,z=cos(a)*.7-.25,y=1.35+sin(T*1.4+i)*.12;const m=M(null,x,y,z,-.1,sin(a)*-.4,0);D(BOX,M(m,0,0,0,0,0,0,.2,.27,.008),'#fbf6ec',{em:.45});for(let k=0;k<4;k++)D(BOX,M(m,0,.14-k*.09,.012,0,0,0,.13,.01,.002),'#9a94b8',{em:.4});BALL(m,.13,.2,.02,.05,.05,.02,['#5b5bd6','#1f9d8b','#e8833a'][i%3],{em:.7});}},
  taps(){return [];}},

brief:{cam:{dist:6.4,pitch:.55,ty:.75,tz:0},zuri:[1.1,.4],ground:meadowGround(paved(0,0,1.7,1.3,'#d9bd8c')),
  build(){around(-3.4,{bare:true});border(-2,1,.6,.5,12,['daisy','tulip']);},
  draw(){table(0,.7,-.1,1,.6);for(let i=0;i<5;i++)sheetProp(-.15+sin(i*9)*.02,.77+i*.025,-.1,sin(i*5)*.06,'#fbf6ec',1.5);D(DISC,M(null,.02,.9,.1,0,0,0,.09),'#d9453b',{em:.5});
    lamp(-1.6,-.6,1.3);D(POT,M(null,.75,.76,-.4,0,0,0,.17),'#8a66cc');D(LEAF,M(null,.75,1.0,-.4,1.3,T*.2,0,.12,.1,.2),'#5aa64c');},
  taps(){return [];}},

week:{cam:{dist:9.2,pitch:.42,ty:.8,tz:-.3},zuri:[-2.35,.8],ground:meadowGround(paved(0,-.3,2.7,1.4,'#d9bd8c')),
  build(){around(-4);},
  draw(){[['MON',3],['TUE',5],['WED',2],['THU',4],['FRI',1]].forEach(([d,n],i)=>{const x=-1.5+i*.75;for(let k=0;k<n;k++)D(BOX,M(null,x,.14+k*.27,-.5,0,0,0,.26,.12,.24),['#5b5bd6','#1f9d8b','#e8833a','#f2bc55','#c2417a'][i],{rim:.4});tag(x,.14,.05,.55,d,{size:120,h:.2});});
    rod(null,[2.45,0,-.7],[2.45,2,-.7],.03,'#70492c');D(BOX,M(null,2.72,1.82,-.7,0,REDUCED?0:sin(T*3)*.2,0,.27,.16,.008),'#3f9a52',{em:.4});},
  taps(){return [];}},

schedule:{cam:{dist:8.6,pitch:.3,ty:.95,tz:-.5},zuri:[1.2,.6],ground:meadowGround(paved(0,-.1,2.1,1.4,'#d9bd8c')),
  build(){around(-3.8,{bare:true});border(-2.5,1,.6,.6,12,['daisy','tulip']);
    for(const x of[-1.5,.6])rod(null,[x,0,-.9],[x,2.3,-.9],.06,'#70492c');D(BOX,M(null,-.45,1.5,-.9,0,0,0,1.15,.85,.05),'#c99a63');},
  draw(){for(let c=0;c<5;c++)for(let r=0;r<4;r++){const free=(c===1&&r===2)||(c===3&&r===0),picked=c===SCHED.c&&r===SCHED.r;D(BOX,M(null,-1.25+c*.4,2.05-r*.36,-.83,0,0,0,.17,.15,.01),picked?'#3f9a52':free?'#ffd15c':(c+r*2)%3?'#fbf6ec':'#b9b3d6',{em:picked||free?.6:.15});}
    D(DISC,M(null,1.45,1.9,-.7,PI/2,0,0,.42),'#fff8e4',{em:.4});D(RING,M(null,1.45,1.9,-.69,0,0,0,.43,.43,.4),'#b5562f');rod(null,[1.45,1.9,-.66],[1.45,2.18,-.66],.02,'#e5484d');const a=REDUCED?1:T*.4;rod(null,[1.45,1.9,-.65],[1.45+sin(a)*.3,1.9+cos(a)*.3,-.65],.018,'#3a2a1a');},
  taps(){return [];}},

share:{cam:{dist:7.6,pitch:.28,ty:1.2,tz:-.5},zuri:[1.15,.9],ground:meadowGround(paved(0,-.1,2.1,1.4,'#d9bd8c')),
  build(){around(-3.8,{bare:true});border(-2.3,.9,.6,.6,12,['daisy','tulip']);border(2.4,.9,.6,.6,12,['gold','blue']);
    for(const x of[-1.25,1.25])rod(null,[x,0,-.8],[x,2.35,-.8],.065,'#70492c');D(BOX,M(null,0,1.55,-.8,0,0,0,1.35,.85,.05),'#c99a63');D(BOX,M(null,0,2.48,-.8,0,0,0,1.45,.08,.1),'#8b4a3a');},
  draw(){const p=P(ARG);board(null,0,2.05,-.73,1.9,.36,[[p.name,84]],{bg:'#fbf6ec'});
    [[-.75,1.45,'#ffe08a'],[0,1.45,'#bfe6ff'],[.75,1.45,'#ffc4da'],[-.38,1.02,'#d9f2dd'],[.38,1.02,'#fbf6ec']].forEach(([x,y,c],i)=>{D(BOX,M(null,x,y,-.73,0,0,sway(i)*2,.31,.18,.008),c,{em:.25});for(let k=0;k<3;k++)D(BOX,M(null,x,y+.07-k*.07,-.718,0,0,sway(i)*2,.2,.01,.002),'#8a8472');BALL(null,x,y+.17,-.71,.035,.035,.03,p.color,{em:.4});});},
  taps(){return [];}},

settings:{cam:{dist:8.4,pitch:.42,ty:.9,tz:-.4},zuri:[1.4,.9],ground:meadowGround(paved(0,-.2,2.2,1.5,'#d9bd8c')),
  build(){around(-3.8);house(-.4,-1.2,.1,'#f0dbb0','#8b4a3a');fence(-3,-1.9,.6);fence(1.6,3,.6);},
  draw(){person(null,-1.45,.8,{ry:.5,dress:'#c9744f',hat:'#d9b46a'});},
  taps(){return [];}},

empty:{cam:{dist:10,pitch:.48,ty:.6,tz:-.3},zuri:[0,.8],ground:meadowGround(paved(0,-.3,1.8,1.4,'#d9bd8c')),
  build(){around(-3.8);path([[0,5],[0,1]]);D(BOX,M(null,0,.05,-.9,0,0,0,.9,.06,.75),'#a89c8e');},
  draw(){for(const a of[-.8,.8])for(const b of[-.65,.65])rod(null,[a,0,-.9+b],[a,.55,-.9+b],.022,'#c9a45a');for(const b of[-.65,.65])rod(null,[-.8,.55,-.9+b],[.8,.55,-.9+b],.016,'#c9a45a');tag(0,1,-.2,1.5,'YOUR FIRST PROJECT',{size:74});person(null,-1.6,.6,{ry:.6,dress:'#f2a33a',hat:'#ffd12e',wave:true});},
  taps(){return [[[0,.4,-.9],60,()=>go('add')]];}}
};
