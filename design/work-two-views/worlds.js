'use strict';
/* Fifteen places. Each one has its own ground, weather and light, so you know where you are at a glance.
   build() never changes and is baked once. draw() follows the data. pins() are readable labels,
   things() can be picked up and dropped on zones(). */
const rolling=(amp,flat=6)=>(x,z)=>{const far=max(0,hyp(x*.8,z*.7)-flat);return min(far*far*.012*amp*(1+.6*sin(x*.3)+.4*sin(z*.4+x*.2)),3.2*amp);};
const earth=(a,b,extra)=>(x,z)=>{const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);let c=mix3(hex(a),hex(b),n);const f=sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9);c=c.map(v=>v*(1+f*.035));return extra?extra(c,x,z):c;};
const paved=(cx,cz,rx,rz,col)=>(c,x,z)=>mix3(c,hex(col),clamp((1.15-hyp((x-cx)/rx,(z-cz)/rz))*3,0,1));
const sway=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
const box=(m,x,y,z,sx,sy,sz,c,o)=>D(BOX,M(m,x,y,z,0,0,0,sx,sy,sz),c,o);
const still=(key,m,fn)=>stampMesh(proto(key+(dark?'n':''),fn),m);
const lamp=(x,z,h=1.5,y=0)=>{rod(null,[x,y,z],[x,y+h,z],.045,'#3a3550');BALL(null,x,y+h+.12,z,.15,.17,.15,'#ffe6a3',{em:.4+env.night*.6});D(CYL,M(null,x,y+h+.26,z,0,0,0,.17,.05,.17),'#3a3550');};
const table=(x,y,z,sx,sz,c='#a9794c')=>{for(const a of[-1,1])for(const b of[-1,1])D(CYL,M(null,x+a*(sx-.12),0,z+b*(sz-.1),0,0,0,.07,y,.07),'#6e4a33');box(null,x,y+.05,z,sx,.055,sz,c,{gloss:.25});};
const paper=(x,y,z,ry,c='#fbf6ec',s=1,rx=0)=>{const m=M(null,x,y,z,rx,ry,0);D(BOX,M(m,0,0,0,0,0,0,.2*s,.008,.27*s),c,{em:.2});for(let i=0;i<3;i++)D(BOX,M(m,0,.012,-.12*s+i*.1*s,0,0,0,.13*s,.002,.012),'#9a94b8',{em:.2,noCast:true});};
const parcel=(x,y,z,c,s=1,ry=0)=>{const m=M(null,x,y,z,0,ry,0,s);box(m,0,.17,0,.22,.17,.2,c,{rim:.35});box(m,0,.17,0,.04,.176,.206,'#fbf6ec');box(m,0,.17,0,.226,.176,.04,'#fbf6ec');BALL(m,0,.37,0,.06,.04,.06,'#fbf6ec');};
const envelope=(x,y,z,ry,tilt=0,s=1,seal='#d9453b')=>{const m=M(null,x,y,z,tilt,ry,0,s);D(BOX,M(m,0,0,0,0,0,0,.3,.2,.015),'#fffaf0',{em:.25});rod(m,[-.3,.2,.02],[0,0,.02],.012,'#c9a45a');rod(m,[.3,.2,.02],[0,0,.02],.012,'#c9a45a');BALL(m,0,0,.03,.055,.055,.02,seal,{em:.3});};
const pennant=(x,y,z,c)=>{rod(null,[x,y,z],[x,y+.7,z],.018,'#5d4636');D(BOX,M(null,x+.17,y+.6,z,0,REDUCED?0:sin(T*3+x)*.25,0,.17,.1,.008),c,{em:.35});};

/* ---------- people, drawn as people ---------- */
function folk(p,x,z,o={}){const w=o.who||{},y=o.y||0,b=REDUCED?0:abs(sin(T*2+x*3))*.018,m=M(p,x,y,z,0,o.ry||0,0,(o.s||1)*1.02),skin=w.skin||'#b07a58',c=w.c||'#4f8fd8',sit=o.sit?.26:0,hair=w.hair||'#241a1c';
  for(const s of[-1,1]){if(sit){rod(m,[s*.1,.44,0],[s*.11,.42,.3],.075,'#3a3d5c');rod(m,[s*.11,.42,.3],[s*.11,.04,.32],.06,'#3a3d5c');BALL(m,s*.11,.05,.37,.075,.055,.12,'#efe9dc');}
    else{rod(m,[s*.1,.05,0],[s*.1,.5,0],.085,'#3a3d5c');BALL(m,s*.1,.05,.05,.085,.06,.14,'#efe9dc');}}
  const B=M(m,0,b-sit*.12,0);D(LOD_TORSO,M(B,0,.42,0),c,{rim:.3});D(SPH,M(B,0,.94,0,0,0,0,.1,.07,.1),skin);
  BALL(B,0,1.17,0,.23,.245,.22,skin,{rim:.3});for(const s of[-1,1]){BALL(B,s*.08,1.18,.205,.026,.034,.016,'#1b1020',{rim:0,gloss:1});BALL(B,s*.225,1.15,0,.035,.05,.04,skin);
    const up=o.wave&&s>0,hx=s*(up?.42:.31),hy=up?1.18+sin(T*8)*.07:.5+sin(T*2+s)*.015,hz=o.sit?.2:.05;rod(B,[s*.21,.84,0],[hx,hy,hz],.06,c);BALL(B,hx,hy,hz,.065,.065,.065,skin);}
  D(ARC,M(B,0,1.095,.205,0,0,PI,.05,.035,.05),'#5a2323',{rim:0});
  BALL(B,0,1.27,-.03,.25,.19,.24,hair,{rim:.3});BALL(B,-.05,1.3,.13,.17,.085,.09,hair,{rim:.3});
  if(w.cut==='long'){BALL(B,0,1.08,-.13,.24,.28,.13,hair,{rim:.3});}if(w.cut==='bun')BALL(B,0,1.5,-.08,.11,.1,.11,hair,{rim:.3});
  if(w.cut==='curl')for(let i=0;i<6;i++){const a=i/6*TAU;BALL(B,sin(a)*.17,1.37,cos(a)*.15-.03,.1,.09,.1,hair,{rim:.3});}}
const LOD_TORSO=lathe([[.02,0],[.2,0],[.215,.12],[.2,.3],[.19,.42],[.12,.5],[.02,.52]],16);

/* ---------- a project is a building: one floor for each thing done ---------- */
const FL=.4;
function building(p,x,z,s,o={}){const g=doneOf(p.id),shown=min(g.d,7),n=max(1,shown),tot=o.scaffold?min(g.n,n+(route==='projects'?2:3)):n,col=p.color,grow=o.grow??1;
  still(['b',p.kind,col,n,tot,p.locked].join(),M(null,x,o.y||0,z,0,o.ry||0,0,s,s*grow,s),()=>{const w=.62,d=.48,glow=dark?.95:.28;
    box(null,0,.05,0,.82,.05,.66,'#b9ad9c');
    if(p.kind==='vault'){box(null,0,.55,0,.68,.45,.5,'#b8b3c4');box(null,0,1.04,0,.76,.06,.58,'#d5d0dd');D(BEAK,M(null,0,1.1,0,0,PI/4,0,.95,.36,.76),'#8f889f');for(const a of[-.5,-.25,.25,.5])D(CYL,M(null,a,.1,.54,0,0,0,.055,.9,.055),'#e7e3ee');D(DISC,M(null,0,.52,.515,PI/2,0,0,.2),col,{gloss:1});D(RING,M(null,0,.52,.53,0,0,0,.2),'#f2bc55',{gloss:1});for(let i=0;i<3;i++)D(BOX,M(null,0,.52,.545,0,0,i*PI/3,.13,.014,.01),'#f2bc55');return;}
    for(let f=0;f<n;f++){const y=.1+f*FL+FL/2;box(null,0,y,0,w,FL/2*.97,d,p.kind==='office'?'#eef1f4':f%2?tint(col,1.16):hex(col),{rim:.2});box(null,0,y+FL/2,0,w+.03,.018,d+.03,'#fbf3e0');
      if(p.kind==='office'){box(null,0,y+.02,d+.004,w-.07,.1,.006,dark?'#ffe39a':'#7fb6d9',{em:glow,gloss:1});for(const s_ of[-1,1])box(null,s_*(w+.004),y+.02,0,.006,.1,d-.07,dark?'#ffe39a':'#7fb6d9',{em:glow,gloss:1});for(const a of[-.28,0,.28])box(null,a,y+.02,d+.012,.012,.11,.006,col);}
      else{for(const a of[-.38,0,.38]){if(!f&&!a)continue;box(null,a,y+.02,d+.004,.105,.125,.01,'#fbf3e0');box(null,a,y+.02,d+.014,.08,.1,.008,'#ffeeb0',{em:glow,gloss:1});}for(const s_ of[-1,1])for(const b of[-.2,.2]){box(null,s_*(w+.006),y+.02,b,.008,.1,.08,'#ffeeb0',{em:glow,gloss:1});}}}
    box(null,0,.27,d+.012,.12,.17,.014,'#5d3d26');BALL(null,.07,.26,d+.034,.016,.016,.012,'#ffd15c');
    const top=.1+n*FL;
    if(p.kind==='cafe'){for(let i=-4;i<=4;i++)D(BOX,M(null,i*.135,.47,d+.14,.55,0,0,.066,.012,.17),i%2?'#ffffff':col);if(tot===n){for(const s_ of[-1,1])D(BOX,M(null,0,top+.18,s_*.27,s_*.62,0,0,w+.1,.03,.34),'#a94f3a',{rim:.3});box(null,.35,top+.35,-.1,.07,.22,.07,'#8a4334');}}
    else if(tot===n){box(null,0,top+.05,0,w+.04,.05,d+.04,'#fbf3e0');box(null,0,top+.06,0,w-.05,.05,d-.05,'#7a6a5a');if(p.kind==='tower'){for(const a of[-.36,-.05,.34])canopy(a,top+.18,.05,.17,['#5aa64c','#77bd58'],12,.8,.07);D(CYL,M(null,.32,top+.1,-.25,0,0,0,.15,.34,.15),'#c9a45a');}else{box(null,-.25,top+.2,-.1,.17,.12,.15,'#c9ccd2');rod(null,[.3,top,0],[.3,top+.7,0],.014,'#5a5f6b');BALL(null,.3,top+.72,0,.035,.035,.035,'#e5484d',{em:.8});}}
    if(tot>n){const t2=.1+tot*FL;for(const a of[-.68,.68])for(const b of[-.52,.52])rod(null,[a,.08,b],[a,t2,b],.018,'#d9a441');for(let f=1;f<=tot;f++){const y=.1+f*FL,on=f>n;for(const b of[-.52,.52])rod(null,[-.68,y,b],[.68,y,b],.013,'#d9a441');for(const a of[-.68,.68])rod(null,[a,y,-.52],[a,y,.52],.013,'#d9a441');if(on)box(null,0,y-.01,0,.64,.008,.48,'#e3c58f');}}});
  return ((p.kind==='vault'?1.45:.1+n*FL+.5)*grow)*s;}
const lockSign=(x,y,z)=>{BALL(null,x,y,z,.16,.15,.08,'#f2bc55',{em:.5});D(RING,M(null,x,y+.13,z,0,0,0,.1,.13,.2),'#f2bc55',{em:.5});};
/* new things in a project float above it as lanterns */
const lanterns=(x,y,z,n)=>{for(let k=0;k<min(n,4);k++){const lx=x-(min(n,4)-1)*.17+k*.34,ly=y+(REDUCED?0:sin(T*1.6+k*1.3+x)*.07);D(CYL,M(null,lx,ly,z,0,0,0,.1,.2,.1),'#ffcf5a',{em:1});box(null,lx,ly+.21,z,.09,.02,.09,'#a5642a');}};

/* something that flies from one spot to another, then a small burst */
const FX=[];
function fly(from,to,color,o={}){FX.push({from,to,color,t:0,d:o.d||.8,arc:o.arc??1.2,kind:o.kind||'parcel',done:o.done});}
function drawFx(){for(const f of FX){const k=ease(min(1,f.t/f.d)),p=[lerp(f.from[0],f.to[0],k),lerp(f.from[1],f.to[1],k)+sin(k*PI)*f.arc,lerp(f.from[2],f.to[2],k)];
  if(f.kind==='card')paper(p[0],p[1],p[2],k*TAU,f.color,1.2);else if(f.kind==='block')D(BOX,M(null,p[0],p[1],p[2],0,k*PI,0,.3,.17,.24),f.color,{em:.3});else parcel(p[0],p[1]-.17,p[2],f.color,.9,k*TAU);}}
function stepFx(dt){for(let i=FX.length-1;i>=0;i--){const f=FX[i];f.t+=dt;if(f.t>=f.d){FX.splice(i,1);gold(f.to,24);f.done?.();}}}
const gold=(p,n=30)=>{puff(p,n,{c:'#ffd45e',s:.16,up:1.7,spread:1,life:.9,k:2});chime();};

/* ---------- rooms ---------- */
/** A room with a real window: the hills and sky you see through it are the world outside. */
function room(wall,trim,floor,win=[-.95,.95,1.35,3]){const[a,b,c,d]=win,Z=-3,o={noCast:true,rim:.05};
  for(let i=0;i<17;i++)box(null,-3.36+i*.42,-.03,.6,.205,.035,3.7,tint(floor,.9+(i*37%7)*.035),{rim:.05,gloss:.12,noCast:true});
  box(null,(-3.4+a)/2,3,Z,(a+3.4)/2,3,.1,wall,o);box(null,(3.4+b)/2,3,Z,(3.4-b)/2,3,.1,wall,o);box(null,(a+b)/2,c/2,Z,(b-a)/2,c/2,.1,wall,o);box(null,(a+b)/2,(d+6)/2,Z,(b-a)/2,(6-d)/2,.1,wall,o);
  for(const s of[-1,1]){box(null,s*3.4,3,.6,.1,3,3.7,tint(wall,.93),o);box(null,s*3.28,.14,.6,.03,.14,3.7,trim,o);}
  box(null,0,.14,Z+.12,3.4,.14,.03,trim,o);box(null,0,4.1,Z+.12,3.4,.05,.04,trim,o);
  for(const x of[a,b,(a+b)/2])box(null,x,(c+d)/2,Z+.1,.045,(d-c)/2,.06,'#fbf6ec',o);for(const y of[c,d,(c+d)/2])box(null,(a+b)/2,y,Z+.1,(b-a)/2+.06,.045,.06,'#fbf6ec',o);box(null,(a+b)/2,c-.06,Z+.2,(b-a)/2+.16,.04,.16,'#fbf6ec',o);
  for(let i=0;i<5;i++)tree(['oak','blossom','fruit'][i%3],-3+i*1.5,-6-(i%2)*1.5,.9);}
const plant=(x,y,z,s=1)=>{D(lathe_pot,M(null,x,y,z,0,0,0,.3*s),'#c9744f',{rim:.3});still('plant',M(null,x,y+.28*s,z,0,x,0,s),()=>{for(let i=0;i<9;i++){const a=i*2.4;D(LEAF,aim(cos(a)*.13,.18+(i%3)*.12,sin(a)*.13,norm([cos(a),1.1,sin(a)]),a,.12,.1,.26),i%2?'#4f9a45':'#6dba58',{rim:.3});}});};
const lathe_pot=lathe([[.02,0],[.55,0],[.72,.8],[.8,.82],[.8,1],[.62,1],[.6,.9],[.02,.88]],18);
const rug=(x,z,rx,rz,a,b)=>{for(const[k,c]of[[1,a],[.86,b],[.8,a],[.4,b],[.34,a]])D(DISC,M(null,x,.012+(1-k)*.012,z,0,0,0,rx*k,1,rz*k),c,{noCast:true,rim:.05});};
const crate=(x,z,c,s=1)=>{const m=M(null,x,0,z,0,0,0,s);box(m,0,.05,0,.46,.05,.34,tint(c,.75));for(const a of[-1,1]){box(m,a*.46,.27,0,.035,.24,.36,c);for(const y of[.14,.38])box(m,0,y,a*.35,.48,.09,.03,c);}};
const INDOOR={h:()=>0,c:earth('#72ad46','#a7c95c')};

/* ---------- nature that isn't a lawn ---------- */
TREES.pine=()=>{trunk([0,0,0],[0,.6,0],.13,'#5d4033');for(let i=0;i<5;i++){D(BEAK,M(null,0,.4+i*.42,0,0,i,0,.95-i*.17,.75,.95-i*.17),i%2?'#2f6b52':'#3a7a5c',{rim:.3});D(BEAK,M(null,0,.62+i*.42,0,0,i,0,.72-i*.14,.56,.72-i*.14),'#f4f8fc',{rim:.4});}};
TREES.maple=()=>{trunk([0,0,0],[0,1.3,0],.17,'#6b4436');trunk([0,1,0],[-.55,1.85,.1],.09,'#6b4436');trunk([0,1.05,0],[.6,1.8,-.1],.09,'#6b4436');swaying(.012,()=>{canopy(0,2.4,0,.95,['#e8762c','#f2a033','#d9542b'],190);canopy(-.8,2,.1,.6,['#d9542b','#f2a033'],90);canopy(.8,2.05,0,.6,['#f2b544','#e8762c'],90);});};
TREES.cypress=()=>{trunk([0,0,0],[0,.5,0],.09);swaying(.008,()=>{for(let i=0;i<5;i++)canopy(0,.7+i*.42,0,.36-i*.045,['#3f7f5a','#4d9468'],30,1.2,.07);});};
const cactus=(x,z,s)=>{const m=M(null,x,0,z,0,x,0,s),c='#5b9a5a';D(CYL,M(m,0,0,0,0,0,0,.18,1.3,.18),c,{rim:.4});BALL(m,0,1.3,0,.145,.14,.145,c);for(const[a,y,h]of[[-1,.55,.5],[1,.75,.4]]){rod(m,[a*.1,y,0],[a*.4,y,0],.09,c);rod(m,[a*.4,y,0],[a*.4,y+h,0],.09,c);BALL(m,a*.4,y+h,0,.075,.08,.075,c);BALL(m,a*.4,y,0,.09,.09,.09,c);}BALL(m,.03,1.44,.05,.07,.06,.07,'#ff7fa5',{em:.2});};
const mesa=(x,z,r,h)=>{let y=-.3;for(let i=0;i<6;i++){D(CYL,M(null,x,y,z,0,i*.7,0,r*(1-i*.07),h/6*1.05,r*.7*(1-i*.07)),['#c8613b','#e08a55','#b95232','#e9a26b','#cf6f45','#d98252'][i],{rim:.15,noCast:true});y+=h/6;}};
const sail=(x,z,c,s)=>{const y=-.22+(REDUCED?0:sin(T*1.2+x)*.05),m=M(null,x+(REDUCED?0:sin(T*.12+z)*1.2),y,z,0,.25,sway(x),s);D(SPH,M(m,0,.12,0,0,0,0,.75,.2,.26),'#fbf6ec',{noCast:true});rod(m,[0,.2,0],[0,1.7,0],.03,'#70492c');D(BEAK,M(m,.27,.4,0,0,0,0,.42,1.15,.03),c,{rim:.4,em:.15,noCast:true});};
const rough=(prof,seg,amt)=>{const g=lathe(prof,seg),Q=g.P.slice();for(let i=0;i<Q.length;i+=3){const x=Q[i],y=Q[i+1],z=Q[i+2],r=1+amt*(sin(x*4.1+y*3)*sin(z*3.7-y*2)+.5*sin(y*7+x*2));if(y<-.05){Q[i]*=r;Q[i+2]*=r;}}return mesh(Q,normalsFor(Q,g.X),g.X);};
const ROCK=rough([[.02,-2.5],[.35,-2.1],[.75,-1.35],[1.35,-.7],[1.75,-.2],[1.9,0]],26,.22),TURF=lathe([[1.9,-.08],[1.93,.04],[1.8,.12],[.02,.15]],34);
const skyline=(z,cols,n=11)=>{for(let i=0;i<n;i++){const x=(i-(n-1)/2)*1.9+rnd(-.4,.4),h=rnd(1.6,4.6),w=rnd(.55,.9),c=pick(cols);box(null,x,h/2,z+rnd(-1.5,1.5),w,h/2,.6,c,{noCast:true,rim:.1});for(let k=0;k<h*2.2;k++)for(const a of[-.5,0,.5])if(rnd()<.7)box(null,x+a*w*1.1,.4+k*.42,z+2.16,w*.13,.09,.01,'#fff1bf',{em:dark?1:.35,noCast:true});}};

/* ---------- the pages' places ---------- */
const HOUSES=[[-1.95,-1.7],[-.15,-2.75],[1.75,-1.9],[-2.35,.75],[2.4,-3.6],[-3,-3.4]];
const isl=i=>i*5.6;let ISLE=0;
const taskSpot=i=>[-1.75+(i%3)*.82,.02,.75+(i/3|0)*.72];
const blockSpot=i=>[1.3+(i%2)*.75,.02,.3+(i>>1)*.72];
const deckColor=p=>P(p).color;
const STAGES={
/* Home: a harbour town that is your work. */
today:{cam:{dist:13.4,pitch:.47,ty:.75,tz:-.7},zuri:[.15,1.15],air:'gulls',
  ground:{h:(x,z)=>z<-4.3?-.75*ease(clamp((-4.3-z)/.8,0,1)):rolling(.5,6.5)(x,max(z,-1)),c:earth('#7db454','#a9cc66',(c,x,z)=>{c=paved(0,-.1,2.5,2.1,'#e6cfa4')(c,x,z);return z<-3.7?mix3(c,hex('#efdcae'),clamp((-3.7-z)*3,0,1)):c;})},
  pools:[[0,-.3,-26,30,21.4]],avoid:(x,z)=>z<-3.6,hillZ:-33,woods:['#6fa97a','#5f9a70'],hills:['#8fc09a','#9cc4b4','#b4cdd6'],
  build(){path([[.1,5],[0,3],[0,1.6]],.42,'#eadcc0');path([[0,.6],[-1.7,-.6]],.4,'#eadcc0');path([[0,.6],[1.5,-.8]],.4,'#eadcc0');
    for(let i=0;i<11;i++)box(null,-3.8+i*.42,.04,-4.75,.19,.04,.75,i%2?'#b98a5a':'#a97c4e');for(let i=0;i<4;i++)D(CYL,M(null,-3.8+i*1.4,-.7,-5.4,0,0,0,.08,1.05,.08),'#6e4a33');
    /* lighthouse */
    for(let i=0;i<4;i++)D(CYL,M(null,3.25,-.2+i*.7,-5.1,0,0,0,.46-i*.055,.72,.46-i*.055),i%2?'#e5533d':'#fbf6ec',{rim:.3});D(CYL,M(null,3.25,2.6,-5.1,0,0,0,.36,.06,.36),'#3a3550');D(BEAK,M(null,3.25,3,-5.1,0,0,0,.3,.34,.3),'#e5533d');for(let i=0;i<9;i++)rock(3.25+cos(i*.7)*.75,-5.1+sin(i*.7)*.6,.22,-.25);
    /* fountain */
    D(CYL,M(null,0,0,-.55,0,0,0,.62,.2,.62),'#d9d3c6');D(CYL,M(null,0,.18,-.55,0,0,0,.09,.45,.09),'#d9d3c6');D(DISC,M(null,0,.62,-.55,0,0,0,.24),'#d9d3c6');
    tree('blossom',-3.7,-1.1,.72);tree('fruit',3.6,-.2,.75);tree('oak',-3.6,2.4,.8);tree('acacia',3.9,2.1,.8);
    border(-2.2,2.5,.9,.6,20,['tulip','daisy','lavender']);border(2.3,2.7,.8,.6,18,['gold','daisy','tulip']);lamp(-.95,.6,1.25);lamp(1,.6,1.25);
    /* station platform */
    box(null,2.55,.09,.75,1,.09,.42,'#d9cdb8');},
  draw(){D(DISC,M(null,0,.19,-.55,0,0,0,.52),'#7fd0ea',{gloss:1,em:.2});if(!REDUCED&&rnd()<.6)puff([0,.68,-.55],1,{c:'#cdeefc',s:.09,up:1.3,spread:.3,life:.8});
    D(CYL,M(null,3.25,2.66,-5.1,0,0,0,.2,.34,.2),'#ffe9a0',{em:.9});sail(-1.6,-8.5,'#ff8a5c',.8);sail(2,-12,'#5b5bd6',.9);sail(-4.4,-14,'#ffd15c',1);
    S.projects.slice(0,6).forEach((p,i)=>{const[x,z]=HOUSES[i],h=building(p,x,z,.92,{ry:-x*.09});if(p.locked)lockSign(x,h-.05,z+.2);else{const n=newIn(p.id);if(n)lanterns(x,h+.12,z,n);}});
    const m=S.meetings[0];if(m){const c=P(m.p).color,x=2.5+(REDUCED?0:sin(T*.8)*.02);still('tram'+c,M(null,x,.05,1.25,0,0,0,.8),()=>tram(c));}
    if(S.inbox.length){box(null,-1.05,.36,1.85,.2,.26,.17,'#e5533d',{gloss:.6});D(CYL,M(null,-1.05,.62,1.68,PI/2,0,0,.2,.34,.2),'#e5533d',{gloss:.6});box(null,-1.05,.5,2.03,.12,.02,.01,'#3a1a1a');envelope(-1.05,.98+(REDUCED?0:sin(T*2)*.04),1.85,.2,-.1,.6);}
    butterfly(-1.8,1.4,.8,1,'#ffb13c');butterfly(1.6,1.6,1.8,2,'#ffffff');},
  pins(){const l=S.projects.slice(0,6).map((p,i)=>{const h=health(p),[x,z]=HOUSES[i],g=max(1,min(doneOf(p.id).d,7));return {p:[x,(p.kind==='vault'?1.6:.55+g*.38+(newIn(p.id)?.55:.25)),z],t:p.short,s:h[1]==='bad'||h[1]==='warn'?h[0]:'',tone:h[1],go:['go','project:'+p.id],fly:[x,g*.2,z],low:1};});
    const m=S.meetings[0];if(m)l.push({p:[2.5,1.05,1.25],t:clock(m.m),s:m.t,tone:'sun',go:['go','prepare:'+m.id],fly:[2.5,.5,1.2]});
    if(S.inbox.length)l.push({p:[-1.05,1.25,1.85],t:'Inbox',s:S.inbox.length+' to file',tone:'warn',go:['go','inbox'],fly:[-1.05,.6,1.8]});
    if(!S.projects.length)l.push({p:[0,1,-1.8],t:'Your first project goes here',s:'Add something to start',tone:'sun',go:['go','add']});return l;}},

/* Projects: islands in the sky. Swipe between them; there is always room for one more. */
projects:{cam:{dist:11.2,pitch:.24,ty:.75,tz:0},zuri:[1.05,.75],swipe:1,air:'motes',sky:{top:'#5b8fe8',mid:'#f3b9c8',hor:'#ffe3c2',sunC:'#fff0c8',lit:'#a78a66',sky:'#7c80ac',gnd:'#75566a'},
  ground:{h:(x,z)=>-4.2+.5*sin(x*.6+1)*cos(z*.5)+.3*sin(x*1.3+z),c:(x,z)=>mix3([1,.95,.96],[.98,.84,.86],.5+.5*sin(x*.7+z*.6))},grass:null,fleck:null,hills:null,
  build(){for(let i=0;i<26;i++){const x=rnd(-10,34),z=rnd(-16,-5);BALL(null,x,-3.6+rnd(-.3,.6),z,rnd(1.2,2.6),rnd(.5,.9),rnd(1,1.6),'#ffffff',{em:.55,rim:.6,noCast:true});}},
  draw(){const n=S.projects.length;for(let i=0;i<=n;i++){const p=S.projects[i],x=isl(i);if(abs(x-cam.tx.x)>11)continue;const y=isleY(i),m=M(null,x,y,0,0,.4*i,0);
      still('isle'+(p?p.kind:'0'),m,()=>{D(ROCK,I(),'#a98672',{rim:.25});D(TURF,I(),p?({tower:'#86bd58',cafe:'#7cc08a',office:'#b9c25a',vault:'#9aa7a0'}[p.kind]||'#86bd58'):'#a9cc7a',{rim:.2});for(let k=0;k<6;k++)rock(sin(k)*1.6,cos(k)*1.6,.13,.08);swaying(.04,()=>{for(let k=0;k<14;k++){const a=k*2.4,r=1.25+rnd(0,.4);bloom(['daisy','tulip','gold','lavender'][k%4],cos(a)*r,sin(a)*r,.12);}});});
      if(!p){for(const a of[-.55,.55])for(const b of[-.4,.4])rod(null,[x+a,y+.1,b],[x+a,y+.7,b],.025,'#d9a441');for(const b of[-.4,.4])rod(null,[x-.55,y+.7,b],[x+.55,y+.7,b],.018,'#d9a441');continue;}
      tree({tower:'oak',cafe:'palm',office:'cypress',vault:'pine'}[p.kind]||'fruit',x-1.15,-.55,.62,y+.1);const h=building(p,x+.1,-.15,1.02,{y:y+.12,scaffold:true});
      if(p.locked)lockSign(x+.1,y+h,.1);else if(newIn(p.id))lanterns(x+.1,y+h+.75,0,newIn(p.id));}
    if(!REDUCED)for(let k=0;k<3;k++){const a=T*.3+k*2;BALL(null,cam.tx.x+sin(a)*3.4,2.4+k*.4+sin(a*2)*.2,-2+cos(a),.05,.03,.12,'#fff',{em:.6,noCast:true});}},
  pins(){return S.projects.map((p,i)=>({p:[isl(i),isleY(i)-.55,1.5],t:p.name,s:p.locked?'Locked':`${doneOf(p.id).d} of ${doneOf(p.id).n} done`,tone:health(p)[1],go:i===ISLE?['go','project:'+p.id]:['isle',i],fly:[isl(i),1,0]})).concat({p:[isl(S.projects.length),isleY(S.projects.length)+1.1,.4],t:'New project',tone:'sun',go:['newProjectAsk']}).filter((_,i)=>abs(i-ISLE)<2);}},

/* One project: a building site at golden hour. Lift a block onto it and a floor goes up. */
project:{cam:{dist:12.2,pitch:.34,ty:1.35,tz:-.3},zuri:[-.35,1.55],sky:{top:'#5d9fe0',mid:'#f3d3b4',hor:'#ffedd0',sunC:'#ffdf9a',lit:'#9c7d58',sky:'#76809c',gnd:'#5a4a40',dir:[.62,.6,.5]},
  ground:{h:()=>0,c:(x,z)=>{const t=(Math.floor(x*1.1)+Math.floor(z*1.1))&1;return z<-3.4?[.72,.62,.55]:t?[.89,.79,.66]:[.86,.75,.61];}},grass:null,fleck:null,hills:null,
  build(){skyline(-13,['#c9b6b4','#b3a3b0','#d8c4b4','#a7a2b8']);skyline(-19,['#d3c8cc','#c5bfcc'],13);
    for(const[x,z]of[[-3.3,-1.6],[3.5,-2.2],[-3.6,1.6]]){D(CYL,M(null,x,0,z,0,0,0,.5,.22,.5),'#c9bcae');tree('cypress',x,z,.95,.15);}
    fence(-3.9,-1.9,-3,'#e8a33a',.6);fence(2,3.9,-3,'#e8a33a',.6);lamp(-2.5,-2.4,1.9);
    /* crane */
    for(const a of[-.13,.13])for(const b of[-.13,.13])rod(null,[2.1+a,0,-1.7+b],[2.1+a,4.6,-1.7+b],.03,'#f2a51f');for(let i=0;i<11;i++){const y=i*.42;rod(null,[1.97,y,-1.57],[2.23,y+.42,-1.57],.018,'#f2a51f');rod(null,[1.97,y,-1.83],[1.97,y+.42,-1.57],.018,'#f2a51f');}
    rod(null,[2.9,4.65,-1.7],[-1.2,4.65,-1.7],.06,'#f2a51f');rod(null,[2.1,5.3,-1.7],[-.9,4.7,-1.7],.015,'#70492c');rod(null,[2.1,5.3,-1.7],[2.9,4.7,-1.7],.015,'#70492c');rod(null,[2.1,4.6,-1.7],[2.1,5.3,-1.7],.05,'#f2a51f');box(null,2.7,4.4,-1.7,.2,.22,.2,'#8a8f9c');},
  draw(){const p=P(ARG);building(p,-.75,-.9,1.3,{scaffold:true,grow:1+(GROW>0?sin(GROW*PI)*.06:0)});if(p.locked){lockSign(-.75,2.4,-.6);return;}
    const cx=.75+(REDUCED?0:sin(T*.5)*.35),cy=3.5+(REDUCED?0:sin(T*1.1)*.1);rod(null,[cx,4.6,-1.7],[cx,cy,-1.7],.012,'#3a2a1a');D(RING,M(null,cx,cy-.08,-1.7,0,0,0,.07),'#3a2a1a');
    if(HELD)D(RING,M(null,-.75,1.3+doneOf(p.id).d*.02,-.2,PI/2,0,0,1.25+sin(T*5)*.05,1.25,1),'#ffd15c',{em:1,noCast:true});
    if(p.id==='atlas')folk(null,2.7,-.6,{who:who('sam'),ry:-.6,s:.85});},
  things(){const p=P(ARG);return p.locked?[]:mine().filter(t=>t.p===p.id).slice(0,5).map((t,i)=>({id:t.id,home:blockSpot(i),draw:(x,y,z,held)=>{const m=M(null,x,y,z,0,.08*i+(held?T*.6:0),0);box(m,0,.2,0,.3,.19,.24,p.color,{rim:.35,em:held?.2:0});box(m,0,.2,.245,.09,.07,.006,'#ffeeb0',{em:.5});box(m,0,.395,0,.32,.015,.26,'#fbf3e0');if(late(t))BALL(m,.2,.5,.1,.075,.075,.075,'#e5484d',{em:.7});},tap:['go','task:'+t.id]}));},
  zones(){const y=1.2;return [{id:'done',p:[-.75,y,-.4],r:95,label:'Drop here: done',on:id=>act_.tick(id)}];},
  pins(){const p=P(ARG),l=[];if(p.locked)return [{p:[-.75,2.9,-.4],t:'Locked',s:'Zuri doesn’t read this',go:['unlock',p.id]}];
    mine().filter(t=>t.p===p.id).slice(0,3).forEach((t,i)=>{if(i<2)l.push({p:[blockSpot(i)[0],.85,blockSpot(i)[2]],t:cut(t.t,17),s:dueName(t.due),tone:late(t)?'bad':'',go:['go','task:'+t.id]});});
    if(asksFor(p.id).length)l.push({p:[-1.9,.9,.6],t:plural(asksFor(p.id).length,'question'),s:'for you',tone:'warn',go:['scrollTo','asks']});return l;}},

/* Tasks: an autumn river. Yours on this bank. Carry one over the bridge and it is done. */
tasks:{cam:{dist:13.2,pitch:.6,ty:.25,tz:-.7},zuri:[1.05,.55],air:'leaves',sky:{top:'#5fa0d8',mid:'#cfe0e4',hor:'#fbe3bd',lit:'#ad8250',gnd:'#6b4a2a'},
  ground:{h:(x,z)=>{const r=abs(z+1+sin(x*.6)*.25);return r<.95?-.5*ease(clamp((.95-r)/.35,0,1)):rolling(.7,6.5)(x,z);},c:earth('#c99a3e','#e0bd62',(c,x,z)=>{const r=abs(z+1+sin(x*.6)*.25);return r<1.1?mix3(c,hex('#ead7a4'),clamp((1.1-r)*4,0,1)):c;})},grass:['#b98a2e','#ecc766'],anyGrass:1,fleck:['#e8762c','#d9542b','#f7d774'],hills:['#d99a4e','#c98a62','#b99aa0'],woods:['#d9742e','#e8a03a','#c9542f'],
  pools:[[0,-.17,-1,15,1.15]],avoid:(x,z)=>abs(z+1+sin(x*.6)*.25)<1.1||hyp(x+.9,z-1.2)<1.5,
  build(){tree('maple',-3.5,-3.2,1.05);tree('maple',3.4,-4,1.1);tree('maple',-3.9,2.6,.9);tree('acacia',.6,-6,1.1);tree('maple',4.3,1.6,.85);
    for(let i=0;i<11;i++){const z=-2.15+i*.23;D(BOX,M(null,.35,.09+sin(i/10*PI)*.36,z,0,0,0,.52,.04,.105),i%2?'#a9744a':'#b8835a');}for(const s of[-.53,.53])for(let i=0;i<=5;i++){const z=-2.15+i*.46,y=.09+sin(i/5*PI)*.36;rod(null,[.35+s,y,z],[.35+s,y+.45,z],.03,'#70492c');if(i<5){const y2=.09+sin((i+1)/5*PI)*.36;rod(null,[.35+s,y+.42,z],[.35+s,y2+.42,z+.46],.025,'#8a5a36');}}
    for(let i=0;i<16;i++)rock(rnd(-4,4),(i%2?.05:-2.05)+rnd(-.1,.1),rnd(.08,.18));box(null,-.95,.02,1.15,1.35,.03,.85,'#c99a63');for(let i=0;i<7;i++)box(null,-2.1+i*.38,.055,1.15,.012,.004,.84,'#8a5a36');
    /* the cart for later */
    box(null,2.55,.42,1.55,.5,.05,.36,'#a9744a');for(const s of[-1,1])box(null,2.55,.55,1.55+s*.34,.5,.1,.03,'#b8835a');rod(null,[2.1,.42,1.55],[1.55,.35,1.6],.03,'#70492c');},
  draw(){for(const s of[-1,1])D(RING,M(null,2.65,.27,1.55+s*.42,0,0,0,.26,.26,.7),'#5d4033');
    theirs().slice(0,3).forEach((t,i)=>{const x=-2.5+i*1.05,z=-1.02+sin(x*.6)*-.2,y=-.08+(REDUCED?0:sin(T*1.3+i)*.03),m=M(null,x,y,z,0,.1*i,sway(i));for(let k=0;k<4;k++)D(CYL,M(m,-.3,0,-.18+k*.12,0,0,-PI/2,.06,.62,.06),'#a9744a');parcel(x,y+.06,z,deckColor(t.p),.72,.3);});
    theirs().slice(0,2).forEach((t,i)=>folk(null,-2.35+i*1.15,-2.75,{who:who(t.who),ry:.1,s:.85,wave:i===0}));
    const n=S.tasks.filter(t=>t.st==='done'&&t.who==='me').length;for(let i=0;i<min(n,9);i++){const r=i<4?0:i<7?1:2,k=i<4?i:i<7?i-4:i-7;parcel(1.5+k*.5+r*.22,r*.36,-2.95,['#c9a45a','#b98d5a','#d9b46a'][i%3],.85,.1*k);}
    if(HELD)for(const[x,z,r]of[[1.9,-2.7,.95],[2.55,1.55,.75]])D(RING,M(null,x,.12,z,PI/2,0,0,r+sin(T*5)*.04,r,1),'#fff2a8',{em:1,noCast:true});},
  things(){return mine().slice(0,6).map((t,i)=>({id:t.id,home:taskSpot(i),draw:(x,y,z,h)=>{parcel(x,y+.05,z,deckColor(t.p),1.12,h?T:i*.25);if(late(t))BALL(null,x+.2,y+.62,z,.07,.07,.07,'#e5484d',{em:.8});if(t.st==='doing')D(RING,M(null,x,y+.03,z,PI/2,0,0,.36,.36,.6),'#5b5bd6',{em:.6});},tap:['go','task:'+t.id]}));},
  zones(){return [{id:'done',p:[1.9,.3,-2.7],r:70,label:'Done',on:id=>act_.tick(id)},{id:'later',p:[2.55,.5,1.55],r:62,label:'Tomorrow',on:id=>act_.due(id,1)}];},
  pins(){const l=[];const a=mine()[0];if(a)l.push({p:[taskSpot(0)[0],.8,taskSpot(0)[2]],t:cut(a.t,20),s:dueName(a.due),tone:late(a)?'bad':'',go:['go','task:'+a.id]});
    const b=theirs()[0];if(b)l.push({p:[-2.35,1.3,-2.75],t:first(b.who)+' owes you',s:cut(b.t,18),tone:late(b)?'warn':'',go:['go','task:'+b.id]});l.push({p:[1.95,.95,-2.9],t:'Done',s:S.tasks.filter(t=>t.st==='done').length+'',tone:'ok',go:['setTab','tasks:done']});l.push({p:[2.55,.95,1.55],t:'Tomorrow',go:['toast','Drag a parcel here to move it to tomorrow.']});return l;}},

/* Meetings: a mountain station in the snow. Each coach is a meeting. */
meetings:{cam:{dist:12.6,pitch:.36,ty:.8,tz:-.5},zuri:[-1.3,1.55],air:'snow',sky:{top:'#4f8fd0',mid:'#b5d3ea',hor:'#f4ecea',lit:'#8f8268',sky:'#7f93b8',gnd:'#66708c'},
  ground:{h:rolling(.9,6),c:(x,z)=>{const n=.5+.5*sin(x*1.1+z*.8);let c=mix3([.93,.96,1],[.82,.89,.97],n);return abs(z+.9)<.55?mix3(c,[.55,.5,.5],.75):c;}},grass:null,fleck:null,hills:['#dfe9f5','#c5d6ea','#aec4de'],woods:['#4a7f70','#5f9484','#dfeaf4'],
  build(){for(const[x,z,s]of[[-3.4,-3.6,1],[3.7,-3.4,1.1],[-4.6,-5.5,1.25],[1.6,-5.4,1.1],[-4,2,.8],[4.1,1.8,.8]])tree('pine',x,z,s);
    for(const s of[-.22,.22])box(null,0,.1,-.9+s,12,.025,.025,'#6b7280');for(let i=-16;i<=16;i++)box(null,i*.5,.05,-.9,.08,.03,.38,'#7a5a44',{noCast:true});
    box(null,0,.11,.35,4.4,.11,.55,'#cfd4de');box(null,0,.225,.35,4.4,.01,.5,'#eef2f8');for(let i=0;i<9;i++)box(null,-4+i,.23,-.14,.42,.012,.03,'#ffd15c');
    /* the station house */
    box(null,-.4,1.05,-3,1.5,1,.6,'#c46a4a');box(null,-.4,.2,-3,1.55,.2,.65,'#8a8f9c');for(const s of[-1,1])D(BOX,M(null,-.4,2.4,-3+s*.4,s*.7,0,0,1.75,.05,.62),'#f2f7fc');box(null,-.4,2.55,-2.98,.42,.55,.42,'#c46a4a');D(BEAK,M(null,-.4,3.1,-2.98,0,PI/4,0,.72,.62,.72),'#f2f7fc');for(const x of[-1.5,-.95,.15,.7])box(null,x,1.05,-2.38,.18,.28,.02,'#ffe9a0',{em:dark?1:.45});box(null,-.4,.75,-2.38,.22,.5,.02,'#5d3d26');
    lamp(-2.4,.65,1.5,.2);lamp(2.5,.65,1.5,.2);box(null,2.9,.5,.5,.42,.04,.16,'#a9744a');box(null,2.9,.72,.37,.42,.12,.02,'#a9744a');},
  draw(){const f=clamp((T-ENTER)/1.8,0,1),x0=REDUCED?0:(1-ease(f))*-9;D(DISC,M(null,-.4,2.65,-2.54,PI/2,0,0,.26),'#fff8e4',{em:.5});rod(null,[-.4,2.65,-2.52],[-.4,2.84,-2.52],.014,'#3a2a1a');rod(null,[-.4,2.65,-2.52],[-.28,2.58,-2.52],.018,'#3a2a1a');
    S.meetings.slice(0,3).forEach((m,i)=>{const c=P(m.p).color,x=x0+1.95-i*1.95;still('coach'+c,M(null,x,.12,-.9),()=>coach(c));});
    const ex=x0+3.85;still('engine',M(null,ex,.12,-.9),()=>{box(null,-.25,.62,0,.38,.42,.36,'#2f3a5c');box(null,-.25,1.08,0,.44,.05,.42,'#e5533d');D(CYL,M(null,.1,.5,0,0,0,-PI/2,.3,.72,.3),'#3b4a78',{gloss:.7});D(CYL,M(null,.6,.72,0,0,0,0,.1,.4,.1),'#2f3a5c');box(null,.8,.2,0,.1,.1,.36,'#e5533d');for(const a of[-.35,.1,.5])for(const s of[-1,1])D(SPH,M(null,a,.16,s*.33,0,0,0,.17,.17,.05),'#1f2438');BALL(null,.86,.5,0,.08,.1,.1,'#ffe9a0',{em:1});});
    if(!REDUCED&&rnd()<.25)puff([ex+.6,1.35,-.9],1,{c:'#ffffff',s:.42,up:.9,spread:.2,life:1.7,g:.3});
    const m=S.meetings[0];if(m)m.who.slice(0,2).forEach((id,i)=>folk(null,.7+i*.75,.45,{who:who(id),y:.22,ry:.2-i*.5,s:.85,wave:i===0}));},
  pins(){return T-ENTER<1.3&&!REDUCED?[]:S.meetings.slice(0,3).map((m,i)=>({p:[1.95-i*1.95,1.55,-.9],t:(m.o?dayName(m.o).slice(0,3)+' ':'')+clock(m.m),s:cut(m.t,16),tone:i?'':'sun',go:['go','prepare:'+m.id],fly:[1.95-i*1.95,.7,-.9]}));}},

/* Prepare: a table in a lavender field. Put on it what you want to raise. */
prepare:{cam:{dist:10.6,pitch:.66,ty:.45,tz:0},zuri:[2.05,1.05],air:'motes',sky:{top:'#7c86dc',mid:'#e9b9d6',hor:'#ffe0c4',lit:'#a88368',sky:'#7a76a8',gnd:'#5a4668'},
  ground:{h:rolling(.6,6.5),c:(x,z)=>{const row=.5+.5*sin(x*5.2);let c=mix3([.56,.68,.38],[.62,.52,.78],row*.8);return paved(0,-.1,2.3,1.9,'#ead9ba')(c,x,z);}},grass:null,fleck:null,hills:['#a99ad0','#b6a8d6','#c9bcdc'],woods:['#6d8f62','#8372b4'],
  build(){swaying(.05,()=>{for(let r=0;r<9;r++)for(let k=0;k<12;k++){const x=-4.4+r*1.1,z=-6+k*.72;if(hyp(x/2.7,(z+.1)/2.25)<1.02||z>2.9)continue;lavender(x+rnd(-.15,.15),z+rnd(-.1,.1),rnd(.45,.62));}});tree('cypress',-3.4,-4.6,1.3);tree('cypress',3.3,-5,1.35);tree('cypress',2.3,-6.6,1.2);lamp(-2.25,-1.3,1.7);lamp(2.25,-1.3,1.7);
    D(CYL,M(null,0,0,-.3,0,0,0,.14,.62,.14),'#6e4a33');D(CYL,M(null,0,.6,-.3,0,0,0,1.22,.08,1.22),'#8b5a36');for(const[x,z]of[[-1.55,-.6],[1.55,-.6],[0,-1.8]])D(CYL,M(null,x,0,z,0,0,0,.3,.36,.3),'#a9744a');table(0,.34,1.62,1.45,.34,'#c99a63');},
  draw(){D(DISC,M(null,0,.69,-.3,0,0,0,1.0),'#b98a5a',{gloss:.2});const m=by('meetings',ARG)||S.meetings[0];if(m)m.who.slice(0,3).forEach((id,i)=>{const[x,z,r]=[[-1.55,-.6,1.2],[1.55,-.6,-1.2],[0,-1.8,0]][i];folk(null,x,z,{who:who(id),ry:r,sit:1});});plant(0,.69,-.75,.6);if(HELD)D(RING,M(null,0,.76,-.3,PI/2,0,0,.95+sin(T*5)*.03,.95,1),'#ffd15c',{em:1,noCast:true});},
  things(){const on=S.agenda.filter(a=>a.on),off=S.agenda.filter(a=>!a.on);return S.agenda.map((a,i)=>{const k=(a.on?on:off).indexOf(a),n=(a.on?on:off).length,u=n>1?k/(n-1)-.5:0;return {id:'ag'+i,home:a.on?[u*1.25,.74,.12+u*u*-.5]:[u*2,.44,1.62],draw:(x,y,z,h)=>paper(x,y,z,h?.2:-u*.5,['#ffe08a','#bfe6ff','#ffc4da','#d9f2dd','#fbf6ec'][i%5],1.12,h?-.5:0),tap:['agenda',i]};});},
  zones(){return [{id:'table',p:[0,.7,-.3],r:80,label:'Raise it',on:id=>act_.agenda(+id.slice(2),1)},{id:'tray',p:[0,.4,1.62],r:60,label:'Leave it out',on:id=>act_.agenda(+id.slice(2),0)}];},
  pins(){const m=by('meetings',ARG)||S.meetings[0];if(!m)return [];return m.who.slice(0,3).map((id,i)=>({p:[[-1.55,1.62,-.6],[1.55,1.62,-.6],[0,1.72,-1.8]][i],t:first(id),s:theirs().filter(t=>t.who===id).length?'owes you '+theirs().filter(t=>t.who===id).length:'',go:['go','person:'+id]}));}},

/* After a meeting: the sorting room. Everything is already filed; you only check it. */
check:{cam:{dist:7.7,pitch:.5,ty:.75,tz:-.2},zuri:[.05,.7],ground:INDOOR,inside:1,
  build(){room('#f2c9a0','#b5623f','#c08a5a',[-1.1,1.1,1.75,3.2]);rug(0,1.2,2.1,.9,'#e8b04a','#fbf1d8');for(const x of[-2.5,2.5]){box(null,x,2.5,-2.75,.55,.04,.2,'#8a5a36');plant(x-.2,2.54,-2.75,.7);}
    /* belt */
    box(null,0,.42,-1.35,2.7,.06,.42,'#5a5f6b');for(const x of[-2.3,-.8,.8,2.3])for(const z of[-1.65,-1.05])D(CYL,M(null,x,0,z,0,0,0,.05,.42,.05),'#3f4450');for(const s of[-1,1])box(null,0,.52,-1.35+s*.42,2.7,.06,.03,'#e8a33a');},
  draw(){for(let i=0;i<14;i++){const x=((i*.4+(REDUCED?0:T*.35))%5.6)-2.8;box(null,x,.485,-1.35,.015,.004,.38,'#8a8f9c');}
    crate(-1.2,.3,'#8f91f4');crate(1.3,.3,'#c8c3b8',.86);S.wres.filter(r=>r==='keep').forEach((_,i)=>paper(-1.2,.16+i*.05,.3,sin(i*7)*.25,'#fbf6ec',1.2));S.wres.filter(r=>r==='drop').forEach((_,i)=>paper(1.3,.14+i*.05,.3,sin(i*5)*.3,'#d9d4c8',1));
    S.wrap.slice(S.wi+1).forEach((w,i)=>paper(-.95-i*.75,.52,-1.35,PI/2,'#fbf6ec',1.05));if(HELD)for(const[x,z]of[[-1.2,.3],[1.3,.3]])D(RING,M(null,x,.6,z,PI/2,0,0,.62+sin(T*5)*.03,.62,1),'#ffd15c',{em:1,noCast:true});},
  things(){const w=S.wrap[S.wi];return w?[{id:'wrap',home:[.05,.95,-.45],draw:(x,y,z,h)=>{paper(x,y+(REDUCED?0:sin(T*2.4)*.04),z,sin(T)*.08,'#ffffff',2.1,.55);D(BOX,M(M(null,x,y+(REDUCED?0:sin(T*2.4)*.04),z,.55,sin(T)*.08,0),0,.02,-.47,0,0,0,.42,.006,.06),{Decision:'#f2a51f',Task:'#5b5bd6','Waiting on':'#1f9d8b'}[w.k]||'#5b5bd6',{em:.5});}}]:[];},
  zones(){return [{id:'keep',p:[-1.2,.4,.3],r:70,label:'Keep',on:()=>act_.wrap('keep')},{id:'drop',p:[1.3,.4,.3],r:70,label:'Remove',on:()=>act_.wrap('drop')}];},
  pins(){const w=S.wrap[S.wi];return w?[{p:[-1.2,.75,.3],t:'Keep',tone:'ok',go:['wrap','keep']},{p:[1.3,.75,.3],t:'Remove',go:['wrap','drop']}]:[{p:[-1.2,.8,.3],t:'All checked',tone:'ok'}];}},

/* Add: the reading workshop. */
add:{cam:{dist:9.4,pitch:.38,ty:1.15,tz:-.4},zuri:[1.45,1.25],ground:INDOOR,inside:1,
  build(){room('#9fd0c4','#2f7f78','#b98a5a',[-2.6,-1.2,1.5,3.1]);rug(0,1.1,2.2,1,'#2f7f78','#e9f3e4');
    /* the machine */
    box(null,.75,.95,-1.4,1.05,.95,.62,'#f4dfb4',{rim:.25});box(null,.75,1.95,-1.4,1.13,.07,.7,'#e5533d');box(null,.75,.08,-1.4,1.13,.08,.7,'#e5533d');box(null,.55,1.12,-.76,.6,.42,.03,'#3a2f4f');D(CYL,M(null,1.5,2,-1.4,0,0,0,.12,.75,.12),'#8a8f9c');D(CYL,M(null,1.5,2.75,-1.4,0,0,0,.18,.08,.18),'#8a8f9c');
    D(lathe([[.02,0],[.16,0],[.18,.25],[.6,.72],[.55,.74],[.02,.55]],24),M(null,.35,2,-1.4),'#d9a441',{gloss:.8});box(null,.55,.42,-.45,.62,.04,.36,'#8a8f9c');for(const s of[-1,1])box(null,.55+s*.62,.47,-.45,.03,.07,.36,'#e8a33a');
    box(null,-2.7,1,-2.6,.55,.04,.3,'#8a5a36');plant(-2.75,1.04,-2.6,.7);},
  draw(){const b=READING;for(let i=0;i<3;i++)D(RING,M(null,.2+i*.36,1.12,-.72,0,0,(REDUCED?0:b?T*(i%2?-5:5):T*.4)+i,.15,.15,.3),['#ffd15c','#8f91f4','#6fc3a5'][i],{em:.75});for(let i=0;i<3;i++)BALL(null,1.35,1.35-i*.2,-.76,.05,.05,.04,b&&(T*4|0)%3===i?'#ffef9e':['#e5484d','#f2a51f','#3f9a52'][i],{em:b?1:.5});
    if(b&&!REDUCED){const k=(T*1.3)%1;paper(.35,3.3-k*.9,-1.4,k*3,'#fffaf0',1.3);if(rnd()<.3)puff([1.5,2.95,-1.4],1,{c:'#ffffff',s:.35,up:.9,spread:.25,life:1.3,g:.4});}
    const n=S.found?S.found.added.length+S.found.asks.length:0;for(let i=0;i<min(n,5);i++)paper(.2+(i%3)*.33,.5+(i/3|0)*.03,-.42+(i%2)*.08,.2*i,['#ffe08a','#bfe6ff','#ffc4da','#d9f2dd','#fbf6ec'][i],1);if(HELD)D(RING,M(null,.35,2.78,-1.4,PI/2,0,0,.66+sin(T*5)*.04,.66,1),'#fff2a8',{em:1,noCast:true});},
  things(){return READING||S.found?[]:[{id:'sample',home:[-.95,.12,.75],draw:(x,y,z)=>{envelope(x,y+.42+(REDUCED?0:sin(T*2)*.05),z,.15,-.25,1.25);}}];},
  zones(){return [{id:'m',p:[.35,2.6,-1.4],r:85,label:'Read this',on:()=>act_.example(true)}];},
  pins(){return READING||S.found?[]:[{p:[-.95,1.05,.75],t:'Try an example',s:'Drop it in the machine',tone:'sun',go:['example','1']}];}},

/* Inbox: the post office. One pigeonhole for each project. */
inbox:{cam:{dist:9.6,pitch:.28,ty:1.5,tz:-.5},zy:.74,zuri:[1.5,-.3],ground:INDOOR,inside:1,
  build(){room('#e9b7a5','#8b3f3a','#b07a4c',[1.75,3,1.7,3.1]);rug(0,1.25,2.2,.8,'#c9483f','#fbe6cf');box(null,0,.42,.35,1.9,.42,.36,'#a9693f');box(null,0,.87,.35,2,.04,.46,'#e2bd84',{gloss:.2});for(let i=0;i<6;i++)box(null,-1.55+i*.62,.42,.72,.26,.3,.012,'#c0814f');
    box(null,-.75,1.95,-2.8,1.75,1.15,.1,'#7a4a2e');for(const y of[.8,1.95,3.1])box(null,-.75,y,-2.5,1.8,.05,.34,'#a9693f');for(const x of[-2.5,-.75,1])box(null,x,1.95,-2.5,.05,1.18,.34,'#a9693f');},
  draw(){S.projects.slice(0,4).forEach((p,i)=>{const[x,y]=HOLES[i];box(null,x,y+.48,-2.15,.8,.05,.02,p.color,{em:.3});const n=S.notes.filter(n=>n.p===p.id).length;for(let k=0;k<min(n,5);k++)box(null,x-.55+k*.16,y-.12,-2.45,.045,.36,.22,k%2?'#fbf6ec':tint(p.color,1.25));if(p.locked)lockSign(x+.45,y-.1,-2.12);if(HELD&&!p.locked)box(null,x,y,-2.13,.82,.54,.01,'#ffd15c',{em:1,alpha:.25+sin(T*5)*.1});});
    D(CYL,M(null,1.72,.91,.4,0,0,0,.1,.12,.1),'#d9a441',{gloss:1});BALL(null,1.72,1.05,.4,.05,.05,.05,'#d9a441',{gloss:1});},
  things(){return S.inbox.slice(0,4).map((x,i)=>({id:x.id,home:[-1.15+i*.95,1.02,.45],draw:(a,b,c,h)=>envelope(a,b+.18+(h?0:REDUCED?0:sin(T*2+i)*.02),c,h?0:(i-1)*-.15,h?0:-.45,1.05,P(x.to).color),tap:['toast',x.t+': '+x.line]}));},
  zones(){return S.projects.slice(0,4).filter(p=>!p.locked).map(p=>{const i=S.projects.indexOf(p);return {id:p.id,p:[HOLES[i][0],HOLES[i][1],-2.2],r:58,label:p.short,on:id=>act_.file(id,p.id)};});},
  pins(){return S.projects.slice(0,4).map((p,i)=>({p:[HOLES[i][0]+.4,HOLES[i][1]-.42,-2.1],t:p.short,go:['go','project:'+p.id]}));}},

/* Notes: a library with a shelf for each project. */
notes:{cam:{dist:9,pitch:.24,ty:1.5,tz:-.8},zuri:[.3,.9],prop:'book',ground:INDOOR,inside:1,
  build(){room('#5f7fae','#2f3f66','#9a6a44',[-.6,.6,2.1,3.6]);rug(0,.9,2,1,'#b9483f','#f0d49a');for(const s of[-1,1]){box(null,s*1.98,1.75,-2.8,1.2,1.75,.06,'#5d3a26');for(let r=0;r<5;r++)box(null,s*1.98,.05+r*.85,-2.5,1.22,.045,.32,'#8a5a36');for(const e of[-1,1])box(null,s*1.98+e*1.2,1.75,-2.5,.05,1.75,.32,'#8a5a36');}
    for(const a of[1.05,1.4])rod(null,[a,0,-1.5],[a,3.3,-2.2],.035,'#d9a441');for(let i=1;i<9;i++)rod(null,[1.05,i*.38,-1.5-i*.08],[1.4,i*.38,-1.5-i*.08],.025,'#d9a441');
    box(null,-1.75,.3,.1,.42,.3,.4,'#c9744f');box(null,-1.75,.8,-.28,.42,.5,.1,'#c9744f');for(const s of[-1,1])box(null,-1.75+s*.42,.55,.1,.09,.25,.4,'#d98a62');BALL(null,-1.75,.62,.12,.35,.08,.34,'#e2a07c');lamp(-2.7,-.3,1.8);box(null,0,1.9,-2.7,.75,.05,.22,'#8a5a36');plant(.3,1.95,-2.7,.6);},
  draw(){S.projects.filter(p=>!p.locked).slice(0,4).forEach((p,r)=>{still('books'+p.color+r,I(),()=>{for(const s of[-1,1]){let x=s*1.98-1.08;while(x<s*1.98+1.02){const w=rnd(.045,.085),h=rnd(.22,.32);if(rnd()<.88)box(null,x+w,.1+(3-r)*.85+h,-2.45,w,h,.2,rnd()<.7?tint(p.color,rnd(.85,1.25)):pick(['#f2bc55','#fbf1d8','#6fc3a5','#d9795f']),{rim:.3});x+=w*2.15;}}});});},
  pins(){return S.projects.filter(p=>!p.locked).slice(0,4).map((p,r)=>({p:[r%2?1.9:-1.9,.12+(3-r)*.85,-2.1],t:p.short,s:plural(S.notes.filter(n=>n.p===p.id).length,'note'),go:['setTab','notes:'+p.id]}));}},

/* People: a park in blossom. The longer since you spoke, the further away they stand. */
people:{cam:{dist:12,pitch:.42,ty:.6,tz:-1},zuri:[0,1.6],air:'petals',sky:{top:'#6fa8e8',mid:'#f5cfe0',hor:'#fff0e0'},
  ground:{h:rolling(.7,7),c:earth('#8fc46a','#b9d987',(c,x,z)=>{const p=sin(x*3.1)*sin(z*2.7);return p>.35?mix3(c,[1,.78,.87],(p-.35)*.9):c;})},grass:['#6fae4a','#d6e88a'],fleck:['#ffc4da','#ffffff','#ffd9ec'],hills:['#f0b4cc','#d9b0d6','#c3b8e0'],woods:['#f6a9c8','#e993ba','#ffd0e0'],
  build(){for(const[x,z,s]of[[-3.3,-2.6,1],[3.5,-3.2,1.05],[-3.9,.9,.85],[4.2,.6,.9],[.2,-7,1.2]])tree('blossom',x,z,s);path([[0,5],[0,2.5],[.3,.3],[-.3,-1.6],[.2,-3.6],[0,-6]],.5,'#f0e2cc');for(const[x,z]of[[-2.4,-.9],[2.5,-1.2]]){box(null,x,.32,z,.5,.03,.18,'#b98a5a');box(null,x,.55,z-.17,.5,.1,.02,'#b98a5a');for(const s of[-.4,.4])box(null,x+s,.15,z,.03,.16,.15,'#4a4458');}lamp(-2.6,1.6);lamp(1.4,-2.2);},
  draw(){S.people.slice(0,6).forEach((p,i)=>{const[x,z]=standAt(p,i);folk(null,x,z,{who:p,ry:-x*.22,wave:i===0});const n=theirs().filter(t=>t.who===p.id).length;for(let k=0;k<n;k++)parcel(x+.48,k*.3,z+.1,'#ffd15c',.62,k);});},
  pins(){return S.people.slice(0,6).map((p,i)=>{const[x,z]=standAt(p,i),b=theirs().filter(t=>t.who===p.id).length;return {p:[x,1.62,z],t:p.name.split(' ')[0],s:b?'owes you '+b:p.ago<-14?'quiet '+-p.ago+' days':'',tone:b?'warn':'',go:['go','person:'+p.id],fly:[x,1,z]};});}},

/* One person: a seesaw. It tips to whoever owes more. */
person:{cam:{dist:9.6,pitch:.3,ty:.95,tz:-.2},zuri:[-1.1,1.15],air:'petals',sky:{top:'#6fa8e8',mid:'#f5cfe0',hor:'#fff0e0'},
  ground:{h:rolling(.7,6),c:earth('#8fc46a','#b9d987',paved(0,-.2,2.5,1.4,'#f0e2cc'))},grass:['#6fae4a','#d6e88a'],fleck:['#ffc4da','#ffffff'],hills:['#f0b4cc','#d9b0d6','#c3b8e0'],woods:['#f6a9c8','#e993ba','#ffd0e0'],
  build(){for(const[x,z,s]of[[-3,-3.2,1],[3.2,-3.4,1.05],[0,-5.5,1.15]])tree('blossom',x,z,s);border(-2.7,.9,.5,.6,12,['daisy','tulip']);border(2.8,.9,.5,.6,12,['tulip','daisy']);},
  draw(){const w=who(ARG),a=mine().filter(t=>t.to===ARG),b=theirs().filter(t=>t.who===ARG),tl=clamp((a.length-b.length)*.12,-.24,.24)+(REDUCED?0:sin(T*1.2)*.012);D(BEAK,M(null,0,0,-.4,0,0,0,.42,.72,.36),'#e5533d',{rim:.3});const m=M(null,0,.7,-.4,0,0,tl);box(m,0,0,0,2.05,.045,.24,'#f2bc55');for(const s of[-1,1])box(m,s*1.95,.1,0,.03,.12,.24,'#c98a2e');
    [[-1,a],[1,b]].forEach(([s,l])=>l.slice(0,3).forEach((t,i)=>{const q=M(m,s*(1.65-i*.42),.05,0);box(q,0,.17,0,.2,.17,.18,deckColor(t.p),{rim:.3});box(q,0,.17,0,.035,.175,.185,'#fbf6ec');}));folk(null,1.15,-1.5,{who:w,ry:-.2,wave:true});},
  pins(){const a=mine().filter(t=>t.to===ARG).length,b=theirs().filter(t=>t.who===ARG).length;return [{p:[-1.45,1.55,-.4],t:'You owe '+(a||'nothing')},{p:[1.45,.25,.3],t:first(ARG)+' owes you '+(b||'nothing'),tone:b?'warn':''}];}},

/* Decisions: carved in canyon stone once you confirm them. */
decisions:{cam:{dist:11,pitch:.32,ty:.85,tz:-.5},zuri:[.1,1.5],sky:{top:'#3f8fd8',mid:'#a9d3ea',hor:'#fbe6cc',sunC:'#ffe0a0',lit:'#98754f',sky:'#70799a',gnd:'#5c4438'},
  ground:{h:rolling(.5,7),c:earth('#dfb07a','#ecc894',(c,x,z)=>{const f=sin(z*7+sin(x*1.4)*1.6);return c.map(v=>v*(1+f*.03));})},grass:null,fleck:null,hills:null,
  build(){mesa(-7,-15,3.6,5.5);mesa(6.5,-17,4.2,6.6);mesa(0,-24,4.5,5);mesa(-13,-22,4,7.5);mesa(13,-24,4.4,7);for(const[x,z,s]of[[-3.3,-2.3,1.1],[3.5,-2.8,1.25],[-3.7,1.7,.8],[3.6,1.4,.85]])cactus(x,z,s);for(let i=0;i<22;i++)rock(rnd(-5,5),rnd(-5,3),rnd(.06,.2),0,'#c98a62');},
  draw(){S.decisions.slice(0,4).forEach((d,i)=>{const[x,z]=STONES[i],m=M(null,x,0,z,0,-x*.1,0);D(BOX,M(m,0,.68,0,0,0,0,.52,.68,.15),d.ok?'#f0e6d6':'#b39a8c',{rim:.3});D(CYL,M(m,0,1.36,.15,-PI/2,0,0,.52,.3,.52),d.ok?'#f0e6d6':'#b39a8c',{rim:.3});for(let k=0;k<4;k++)box(m,0,1.12-k*.17,.155,.33-k*.045,.022,.008,d.ok?'#e58a1f':'#93694f',{em:d.ok?.75:0});if(d.ok){D(DISC,M(m,0,1.44,.17,PI/2,0,0,.13),'#ffcf5a',{em:.9});}});},
  pins(){return S.decisions.slice(0,4).map((d,i)=>({p:[STONES[i][0],d.ok?.28:1.95,STONES[i][1]+.2],t:d.ok?P(d.p).short:'Confirm?',s:d.ok?short(d.when):cut(d.t,18),tone:d.ok?'':'warn',go:d.ok?['scrollTo','d-'+d.id]:['confirm',d.id]}));}},

/* Zuri: a hill under the stars. What it found in your notes lights up. */
zuri:{cam:{dist:8.8,pitch:.2,ty:1.25,tz:0},zuri:[0,.75],night:1,prop:'lantern',
  ground:{h:rolling(.7,5.5),c:earth('#2f5a4c','#40715a',paved(0,.1,1.7,1.2,'#7a6f8c'))},grass:['#2f6a52','#5f9a78'],fleck:['#b7a0ff','#8fb4ff','#ffffff'],hills:['#2c3a6a','#28305e','#222850'],woods:['#1f3a4a','#26465a'],
  build(){tree('violet',-3.2,-2.6,1);tree('oak',3.6,-3.4,1.05);D(CYL,M(null,-1.75,0,-2.3,0,0,0,1.05,.95,1.05),'#d9d3e6');D(lathe([[1,0],[.92,.4],[.7,.72],[.38,.93],[.02,1]],22),M(null,-1.75,.9,-2.3,0,0,0,.92),'#7a72c8',{rim:.5,gloss:.4});D(CYL,M(null,-1.6,1.45,-1.9,.9,.25,0,.17,1.1,.17),'#f2bc55',{gloss:.8});box(null,-1.75,.42,-1.28,.22,.4,.03,'#4a4470');for(let i=0;i<6;i++){const a=i/6*TAU;mushroom(cos(a)*2.3,sin(a)*1.6-.2,.13);}},
  draw(){const last=S.chat.filter(m=>m.r).slice(-1)[0],src=last?.src||[],l=S.notes.slice(0,7);l.forEach((n,i)=>{const a=-1.25+i*(2.5/max(1,l.length-1)),x=sin(a)*2.15,y=2.35+cos(a)*.75+(REDUCED?0:sin(T*1.1+i)*.07),z=-.9,hit=src.includes(n.t),m=M(null,x,y,z,-.1,-a*.3,0,hit?1.25:1);D(BOX,M(m,0,0,0,0,0,0,.2,.27,.01),hit?'#fff3b8':'#c9c4ea',{em:hit?1:.45});for(let k=0;k<4;k++)box(m,0,.14-k*.09,.014,.13,.01,.002,'#6b6598',{em:.5});BALL(m,.13,.2,.02,.05,.05,.02,P(n.p).color,{em:.9});if(hit)rod(null,[x,y-.3,z],[zuri.x,1.15,zuri.z],.012,'#ffe08a',{em:1,noCast:true});});},
  pins(){const last=S.chat.filter(m=>m.r).slice(-1)[0],src=last?.src||[];return S.notes.slice(0,7).map((n,i)=>[n,i]).filter(([n])=>src.includes(n.t)).map(([n,i])=>{const a=-1.25+i*(2.5/max(1,min(7,S.notes.length)-1));return {p:[sin(a)*2.15,2.95+cos(a)*.75,-.9],t:cut(n.t,18),tone:'sun',go:['go','note:'+n.id]};});}},

/* The week: garden terraces. A flower for each thing finished. */
week:{cam:{dist:11.6,pitch:.52,ty:.7,tz:-.7},zuri:[-1.4,1.75],sky:{top:'#4fa3e0',mid:'#b5e0ee',hor:'#fdf3cf'},
  ground:{h:rolling(.7,7),c:earth('#7dba5a','#b5d873',paved(0,1.6,2.8,.7,'#eadcc0'))},grass:['#5fa844','#d2e27a'],hills:['#a5cf8a','#a9cdb4','#bcd3da'],
  build(){for(let i=0;i<5;i++){const y=i*.42,z=.6-i*.95;box(null,0,y/2+.14,z,2.75-i*.12,y/2+.14,.46,'#cdbfa6');box(null,0,y+.3,z,2.6-i*.12,.02,.36,'#7a5238');for(let k=0;k<14;k++)rock(-2.6+k*.4,z+.45,.13,y+.1,'#d9ccb4');}tree('fruit',-3.7,-2.5,.95);tree('blossom',3.8,-3,.95);tree('cypress',3.5,.9,.8);},
  draw(){WEEK.forEach((n,i)=>still('bed'+i+n,I(),()=>{const y=.32+i*.42,z=.6-i*.95;for(let k=0;k<n;k++){const x=-1.9+k*.62;swaying(.05,()=>{const kind=['tulip','sunflower','daisy','lavender','tulip'][i];if(kind==='sunflower')sunflower(x,z,.55,y);else{bloom(kind,x,z,y);bloom(kind,x+.16,z+.08,y);}});}}));},
  pins(){return WEEK.map((n,i)=>({p:[2.15-i*.1,.62+i*.42,.65-i*.95],t:['Mon','Tue','Wed','Thu','Fri'][i],s:n+' done'}));}},

/* A desk by the window: a task, a note, a page to send. */
desk:{cam:{dist:6.6,pitch:.5,ty:.95,tz:-.4},zy:.83,zuri:[-1.12,-.42],ground:INDOOR,inside:1,
  build(){room('#dcd3ee','#7a6bb0','#c39a6a',[-1.5,1.5,1.5,3.3]);rug(0,1,2,.8,'#8f91f4','#f1ecff');box(null,0,.78,-.85,1.65,.05,.7,'#c98f58',{gloss:.25});for(const a of[-1.5,1.5])for(const b of[-1.4,-.3])D(CYL,M(null,a,0,b,0,0,0,.06,.76,.06),'#8a5a36');
    D(CYL,M(null,-1.2,.83,-1.15,0,0,0,.2,.04,.2),'#3a3550');rod(null,[-1.2,.85,-1.15],[-1.35,1.45,-1.15],.025,'#3a3550');rod(null,[-1.35,1.45,-1.15],[-1,1.75,-1],.025,'#3a3550');D(BEAK,M(null,-.98,1.62,-.98,0,0,-.3,.22,.24,.22),'#f2bc55');BALL(null,-.96,1.62,-.97,.09,.08,.09,'#fff3b0',{em:1});plant(1.25,.83,-1.2,.62);D(CYL,M(null,1.15,.83,-.5,0,0,0,.11,.2,.11),'#e5533d');},
  draw(){if(route==='task'){const t=by('tasks',ARG);if(!t)return;if(t.st==='done'){D(DISC,M(null,0,1.35,-.75,PI/2,0,0,.4),'#3f9a52',{em:.5});rod(null,[-.18,1.35,-.7],[-.04,1.21,-.7],.045,'#fff',{em:1});rod(null,[-.04,1.21,-.7],[.22,1.5,-.7],.045,'#fff',{em:1});return;}
      parcel(-.1,.84,-.75,deckColor(t.p),1.75,.2+sway(1));t.steps.forEach((s,i)=>{const x=.62,z=-1.1+i*.27;box(null,x,.87,z,.09,.05,.09,s[1]?'#3f9a52':'#fbf6ec',{em:s[1]?.4:.1});});if(late(t))BALL(null,.3,1.62,-.7,.09,.09,.09,'#e5484d',{em:.8});}
    else if(route==='note'){const m=M(null,0,.87,-.75);for(const s of[-1,1]){D(BOX,M(m,s*.34,.02,0,0,0,s*.07,.34,.015,.44),'#fffaf0',{em:.2});for(let i=0;i<7;i++)D(BOX,M(m,s*.34,.055,-.32+i*.105,0,0,s*.07,.25,.002,.012),i===2&&s>0?'#f2bc55':'#9a94b8',{em:.3,noCast:true});}}
    else{for(let i=0;i<5;i++)paper(-.1+sin(i*9)*.02,.85+i*.02,-.75,.1+sin(i*5)*.05,'#fffaf0',1.6);envelope(.62,.9,-.5,.4,-1.4,.7);}},pins(){return [];}}
};
/* ---------- small shared pieces ---------- */
const HOLES=[[-1.62,2.52],[.12,2.52],[-1.62,1.36],[.12,1.36]],STONES=[[-1.75,-.35],[-.55,-1.15],[.7,-1.15],[1.85,-.35]],WEEK=[3,5,2,4,1];
const isleY=i=>REDUCED?0:sin(T*.7+i*1.4)*.09;
const standAt=(p,i)=>[[-1.25,.95,-1.35,1.5,-.4,2.1][i%6],1-min(20,-p.ago)*.24-(i%2)*.2];
const newIn=id=>S.tasks.filter(t=>t.p===id&&t.isNew&&t.st!=='done').length+S.decisions.filter(d=>d.p===id&&d.isNew).length;
const cut=(s,n)=>s.length>n?s.slice(0,n-1).trim()+'…':s;
let HELD=null,GROW=0,READING=false,ENTER=0;
function tram(c){box(null,0,.5,0,.95,.32,.36,c,{gloss:.5,rim:.3});box(null,0,.22,0,.97,.05,.38,'#fbf6ec');D(SPH,M(null,0,.84,0,0,0,0,1.02,.12,.42),'#fbf6ec');for(let i=0;i<4;i++)box(null,-.66+i*.44,.6,.365,.17,.14,.01,dark?'#ffe39a':'#cdeeff',{em:.5,gloss:1});for(const a of[-.55,.55])for(const s of[-1,1])D(SPH,M(null,a,.12,s*.3,0,0,0,.14,.14,.05),'#22202a');}
function coach(c){box(null,0,.62,0,.86,.36,.38,c,{gloss:.5,rim:.3});box(null,0,.3,0,.88,.05,.4,'#fbf6ec');D(SPH,M(null,0,.98,0,0,0,0,.92,.13,.44),'#f4f8fc');for(let i=0;i<4;i++){box(null,-.6+i*.4,.72,.385,.14,.14,.01,dark?'#ffe39a':'#e4f4ff',{em:.55,gloss:1});}for(const a of[-.5,.5])for(const s of[-1,1])D(SPH,M(null,a,.15,s*.33,0,0,0,.16,.16,.05),'#1f2438');rod(null,[-1.05,.25,0],[-.86,.25,0],.04,'#3f4450');}
