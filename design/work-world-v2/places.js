'use strict';
/* Eight places, each one question about your work. build() is scenery that never changes (baked once);
   draw() is what moves or reacts to your data. taps() is what a finger can touch. */
const ICON={
 today:'<circle cx="12" cy="12" r="4"/><path d="M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100"/>',
 projects:'<path d="M4 21V9l6-3v15M10 21V4l10 4v13M2 21h20M7 12v1M7 16v1M14 11h2M14 15h2"/>',
 post:'<path d="M3 6h18v12H3zM3 7l9 7 9-7"/>',
 promises:'<path d="M3 17c3-8 15-8 18 0M3 17v3M21 17v3M7 12.500V20M12 11v9M17 12.500V20"/>',
 meetings:'<circle cx="12" cy="13" r="5"/><circle cx="12" cy="4" r="2"/><circle cx="3.500" cy="16" r="2"/><circle cx="20.500" cy="16" r="2"/>',
 notes:'<path d="M12 6C10 4.500 6.500 4 3.500 5v13c3-1 6.500-.5 8.500 1 2-1.500 5.500-2 8.500-1V5c-3-1-6.500-.5-8.500 1zM12 6v13"/>',
 people:'<circle cx="9" cy="8" r="3.200"/><path d="M3.500 20c0-7 11-7 11 0M16 5.500a3 3 0 0 1 0 5.500M17 14.500c2.500.5 3.500 2.500 3.500 5.500"/>',
 week:'<path d="M3 20h18M6 20v-6M11 20V9M16 20v-9M20 4l-5 4-4-3-7 5"/>',
 map:'<path d="M3 6l6-2.500 6 2.500 6-2.500V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',
 moon:'<path d="M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z"/>',
 sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100"/>',
 dusk:'<path d="M3 17h18M6 21h12M7 17a5 5 0 0 1 10 0M12 5v4M5 9l2 2M19 9l-2 2"/>',
 sound:'<path d="M4 9.500h3.500L13 5v14l-5.500-4.500H4zM16.500 9a4 4 0 0 1 0 6M19 6.500a8 8 0 0 1 0 11"/>',
 zuri:'<path d="M4 5h16v11H11l-5 4v-4H4zM9 10.500h.01M15 10.500h.01M9.500 13c1.500 1 3.500 1 5 0"/>'};
const ic=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]}</svg>`;
const POT=lathe([[.02,0],[.2,0],[.38,.2],[.4,.45],[.28,.62],[.18,.68],[.23,.74],[.02,.74]],22);
const rolling=(amp,flat=7)=>(x,z)=>{const far=max(0,hyp(x*.8,z*.7)-flat);return min(far*far*.012*amp*(1+.6*sin(x*.3)+.4*sin(z*.4+x*.2)),3.5*amp);};
const earth=(a,b,extra)=>(x,z)=>{const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);let c=mix3(hex(a),hex(b),n);const f=sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9);c=c.map(v=>v*(1+f*.035));return extra?extra(c,x,z):c;};
const paved=(cx,cz,rx,rz,col)=>(c,x,z)=>mix3(c,hex(col),clamp((1.15-hyp((x-cx)/rx,(z-cz)/rz))*3,0,1));
// back row stands on a terrace, so no house hides behind another
const SLOTS=[[-1.05,-2.3,.8],[1.05,-2.3,.8],[-1.5,.55,0],[1.5,.55,0]];
const tag=(x,y,z,w,text,o={})=>board(null,x,y,z,w,o.h||.24,[[text,o.size||92]],{bg:o.bg||'#fff6df',ink:o.ink||'#3a2a1a',edge:o.edge||'#7a5230',ry:o.ry||0,em:.25});
const sway=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
/** A gem that bobs over anything that wants you. */
const marker=(x,y,z,c='#d9453b')=>{const b=y+(REDUCED?0:abs(sin(T*3+x))*.12);D(BEAK,M(null,x,b+.16,z,PI,T,0,.11,.2,.11),c,{em:.55});D(BEAK,M(null,x,b+.16,z,0,T,0,.11,.1,.11),c,{em:.55});};
const around=(greens=true)=>{tree('oak',-4,-3.6,1.1);tree('blossom',4,-4,1.05);tree('acacia',-5.4,-8,1.2);tree('violet',5.6,-7.5,1.15);tree('fruit',1.6,-9,1);
  if(greens){border(-3,2.7,.9,1.1,34,['tulip','daisy','lavender','blue']);border(3,2.7,.9,1.1,34,['gold','daisy','tulip','lavender']);bush(-3.4,-.4,.45);bush(3.4,-.2,.45);}};
const G={h:rolling(.6,8),c:earth('#72ad46','#a7c95c')};
const GRASS=['#5e9a3a','#c6dd70'],HILLS=['#8fbf7e','#8cb3a0','#a3b9c4'];

const PLACES={
today:{name:'Today',line:'what matters now',hello:'Morning. Here’s what needs you.',start:[.15,1.5],ground:{h:G.h,c:earth('#72ad46','#a7c95c',paved(0,.4,2.3,1.9,'#d9bd8c'))},grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.4,(z-.2)/2)<1,
  build(){path([[.3,5.4],[0,3.2],[.1,2]]);around();
    // clock tower
    D(BOX,M(null,0,1.3,-3.1,0,0,0,.55,1.3,.45),'#e9d3a8',{rim:.2});D(BEAK,M(null,0,2.6,-3.1,0,PI/4,0,.95,.8,.85),'#b5562f');D(BOX,M(null,0,.45,-2.64,0,0,0,.2,.45,.02),'#6d4526');
    // the desk
    for(const x of[-.85,.85])for(const z of[-.3,.3])D(CYL,M(null,x,0,-.75+z,0,0,0,.07,.7,.07),'#6e4a33');D(BOX,M(null,0,.74,-.75,0,0,0,1.05,.06,.5),'#a9794c',{gloss:.2});
    // pinboard
    for(const x of[1.55,2.55])rod(null,[x,0,-.9],[x,1.5,-.9],.045,'#70492c');D(BOX,M(null,2.05,1.15,-.9,0,0,0,.65,.48,.04),'#c99a63');
    bush(-2.4,-1.4,.4);mushroom(-2.6,.9,.12);},
  draw(){const d=W(),m=nextMeet(),need=needs();
    crest(-1.95,-2.6,'TODAY','what matters now',{w:1.7,lift:1.5});
    D(DISC,M(null,0,2.05,-2.63,PI/2,0,0,.34),'#fff8e4',{em:.4});const a=m?(+m.time.split(':')[0]%12+ +m.time.split(':')[1]/60)/12*TAU:0;
    rod(null,[0,2.05,-2.6],[sin(a)*.2,2.05+cos(a)*.2,-2.6],.022,'#3a2a1a');rod(null,[0,2.05,-2.59],[0,2.33,-2.59],.012,'#d9453b');
    if(m)tag(0,1.45,-2.6,1,m.time+' '+m.title.split(' ')[0].toUpperCase(),{size:80});
    // the brief: one folder, in the project's colour
    const p=proj(m?.project)||W().projects[0];D(BOX,M(null,-.05,.83,-.7,0,.12,0,.34,.025,.25),p.color);D(BOX,M(null,-.05,.86,-.7,0,.12,0,.3,.008,.21),'#fbf6ec');tag(-.05,.66,-.22,.8,'THE BRIEF',{size:100});
    D(POT,M(null,.72,.8,-.85,0,0,0,.22),'#c9744f');D(LEAF,M(null,.72,1.05,-.85,1.3,T*.2,0,.12,.1,.2),'#5aa64c');
    need.slice(0,3).forEach((n,i)=>{const x=1.62+i*.43;D(BOX,M(null,x,1.17-(i%2)*.14,-.85,0,0,sway(i)*2,.17,.2,.008),['#ffe08a','#ffc4da','#bfe6ff'][i],{em:.3});D(DOT,M(null,x,1.34-(i%2)*.14,-.83,0,0,0,.04),'#d9453b',{em:.3});});
    tag(2.05,1.78,-.86,1,'NEEDS YOU',{size:90});if(need.length)marker(2.05,2.05,-.9);
    person(null,-1.85,.2,{ry:.6,dress:'#2f6f9f',band:'#f4ead8',hat:'#d9b46a'});butterfly(-1.6,1.6,-1.4,1,'#ffb13c');butterfly(2,1.2,1.6,2,'#8fb4ff');},
  taps(){return [[[0,.9,-.7],52,()=>openBrief()],[[2.05,1.15,-.9],46,()=>UI.go('plan')],[[0,2.05,-2.65],40,()=>travel('meetings')],[[-1.85,1,.2],34,()=>openCommand()]];}},

projects:{name:'Projects',line:'houses going up',hello:'Lanterns are news. A signpost means your notes disagree.',start:[0,2],ground:{h:G.h,c:earth('#7cae49','#b9c664',paved(0,-.5,2.6,2.3,'#cdae80'))},grass:['#669a3a','#d0d56c'],hills:HILLS,
  avoid:(x,z)=>SLOTS.some(([a,b])=>hyp(x-a,z-b)<1),
  build(){path([[.3,5.4],[0,3],[0,.6],[0,-2.4]]);around(false);border(-2.8,2.8,.9,1,30,['daisy','tulip','blue']);border(2.8,2.8,.9,1,30,['gold','lavender','daisy']);
    for(const[x,z,y]of SLOTS){D(BOX,M(null,x,y+.05,z,0,0,0,.82,.06,.68),'#a89c8e',{rim:.1});}
    D(BOX,M(null,0,.4,-2.35,0,0,0,2.1,.4,.85),'#c0a47e',{rim:.1});D(BOX,M(null,0,.81,-2.35,0,0,0,2.15,.02,.9),'#8dbf55',{rim:.05});
    // a crane watching over it all
    rod(null,[3.1,0,-2.6],[3.1,3.6,-2.6],.07,'#f2bc55');rod(null,[3.6,3.5,-2.6],[.9,3.5,-2.6],.05,'#f2bc55');D(BOX,M(null,3.6,3.35,-2.6,0,0,0,.2,.2,.2),'#6d4526');
    for(let i=0;i<5;i++)D(BOX,M(null,-3+i%3*.3,.12+(i/3|0)*.2,-1.2,0,.1*i,0,.14,.1,.2),'#c0604a');},
  draw(S){crest(0,-3.8,'PROJECTS','taller means more done',{w:2.2,lift:2.9});
    W().projects.slice(0,4).forEach((p,i)=>{const[x,z,base]=SLOTS[i],s=stats(p.id),floors=1+Math.round(s.pct*4),rise=S.grow[i].x,h=.34,o={rim:.2};
      for(let f=0;f<floors;f++){const y=base+.1+f*h*rise+h/2,w=.56-f*.025;D(BOX,M(null,x,y,z,0,0,0,w,h/2*.92,w*.72),f%2?tint(p.color,1.12):hex(p.color),o);
        D(BOX,M(null,x,y+h/2,z,0,0,0,w+.04,.02,w*.72+.04),'#fbf1d8',o);for(const sx of[-.25,0,.25])if(f||sx)D(BOX,M(null,x+sx,y,z+w*.72+.008,0,0,0,.07,.09,.008),'#fff3b0',{em:p.locked?0:.25+env.night*.7,gloss:1});}
      const top=base+.1+floors*h*rise;D(BOX,M(null,x,base+.27,z+.42,0,0,0,.1,.17,.008),'#6d4526');
      D(BEAK,M(null,x,top,z,0,PI/4,0,.72,.42,.56),'#8b4a3a',o);rod(null,[x,top+.3,z],[x,top+.95,z],.018,'#70492c');
      D(BOX,M(null,x+.2,top+.82,z,0,REDUCED?0:sin(T*3+i)*.25,0,.2,.12,.008),HEALTH[s.health][0],{em:.35});
      if(s.over.length)marker(x-.45,top+.45,z);if(p.locked)tag(x,top+1.15,z,.6,'LOCKED');
      tag(x,base+.16,z+.82,.9,p.short,{size:120,h:.26});
      const n=newsOf(p.id);
      // lanterns on a line for what is new, green pennants for what got settled
      const lit=min(n.added,5),flags=min(n.settled,5),lz=z+.62;
      if(lit){rod(null,[x-.66,base+.86,lz],[x+.66,base+.86,lz],.012,'#70492c');for(const e of[-.66,.66])rod(null,[x+e,base,lz],[x+e,base+.9,lz],.018,'#70492c');
        for(let k=0;k<lit;k++){const lx=x-(lit-1)*.13+k*.26,ly=base+.71+(REDUCED?0:sin(T*2+k+i)*.02);
          D(BOX,M(null,lx,ly,lz,0,0,0,.105,.14,.105),'#ffd15c',{em:1});D(BOX,M(null,lx,ly+.15,lz,0,0,0,.13,.022,.13),'#7a4a20');}}
      for(let k=0;k<flags;k++)D(BEAK,M(null,x-(flags-1)*.12+k*.24,base+.42,z+.66,PI,0,0,.12,.22,.03),'#3f9a52',{em:.6});
      // a two-way signpost while the notes give different answers
      if(n.clash){const sx=x+(x<0?-.86:.86);rod(null,[sx,base,z+.6],[sx,base+1.4,z+.6],.045,'#70492c');for(const s of[-1,1]){const sy=base+1.3-(s>0?0:.3);
        D(BOX,M(null,sx+s*.16,sy,z+.6,0,0,0,.19,.1,.03),'#f2a51f',{em:.7});D(BEAK,M(null,sx+s*.44,sy,z+.6,0,0,-s*PI/2,.14,.17,.03),'#f2a51f',{em:.7});}}
      if(n.fresh)tag(x,top+1.3,z,.95,n.added?n.added+' NEW':'CHANGED',{size:130,h:.36,bg:'#ffd15c'});});
    person(null,-2.75,1.3,{ry:.8,dress:'#f2a33a',hat:'#ffd12e',y:0,wave:S.wave>T});},
  taps(){return W().projects.slice(0,4).map((p,i)=>{const[x,z,y]=SLOTS[i];return [[x,y+.8,z],50,()=>openProject(p.id)];});}},

post:{name:'Add',line:'paste, speak or write',hello:'Long is fine. It’s kept whole.',start:[.9,1.6],ground:{h:G.h,c:earth('#79a94a','#b4c468',paved(0,.1,2.5,2,'#d6b488'))},grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.6,z/2.1)<1,
  build(){path([[.6,5.4],[.9,3],[.6,1.4],[-.2,.8]]);around();
    hut(-2.6,-2.6,.95,'#2f6f9f');
    // the post box
    D(BOX,M(null,-.95,.55,.3,0,0,0,.42,.55,.32),'#d9453b',{gloss:.7,rim:.4});D(CYL,M(null,-.95,1.1,-.02,PI/2,0,0,.42,.64,.42),'#d9453b',{gloss:.7,rim:.4});D(BOX,M(null,-.95,.85,.63,0,0,0,.26,.04,.01),'#3a1a14');
    // the sorting belt
    D(BOX,M(null,.35,.32,-.45,0,0,0,1.1,.05,.24),'#4a4458');for(let i=0;i<6;i++)D(CYL,M(null,-.6+i*.38,0,-.45,0,0,0,.05,.3,.05),'#6b6474');},
  draw(S){crest(0,-2.7,'POST ROOM','paste, speak or write',{w:2.3,lift:1.2});tag(-.95,.45,.66,.6,'DROP HERE',{size:88});
    for(let i=0;i<5;i++){const u=((REDUCED?0:T*.25)+i/5)%1;D(BOX,M(null,-.65+u*2,.45,-.45,0,u*3,0,.12,.09,.12),'#c99a63');D(BOX,M(null,-.65+u*2,.545,-.45,0,u*3,0,.125,.006,.025),'#fbf6ec');}
    W().projects.slice(0,4).forEach((p,i)=>{const x=-1.5+i*1,z=-1.55,n=openT(t=>t.project===p.id).length;D(BOX,M(null,x,.2,z,0,0,0,.33,.2,.28),'#a9744a',{gloss:.2});D(BOX,M(null,x,.42,z,0,0,0,.34,.025,.29),p.color);
      for(let k=0;k<min(n,5);k++)D(BOX,M(null,x+(k%2-.5)*.2,.5+(k/2|0)*.12,z,0,k,0,.11,.06,.11),'#e2bd85');tag(x,.2,z+.3,.62,p.short,{size:130,h:.2});});
    // parcels in flight after filing
    if(S.fly){const k=(T-S.fly.t)/1.6;if(k>1.5)S.fly=null;else S.fly.to.forEach((pi,i)=>{const u=clamp(k-i*.08,0,1);if(u>=1)return;const x=lerp(-.95,-1.5+pi,ease(u)),z=lerp(.3,-1.55,u);D(BOX,M(null,x,.9+sin(u*PI)*1.6,z,u*6,u*4,0,.13,.1,.13),'#ffd15c',{em:.4});});}
    person(null,1.95,.4,{ry:-.6,dress:'#4f8fd8',hat:'#e0655f',wave:!!S.fly});chicken(2.3,1.6,-2,true,'#f4ead8');},
  taps(){return [[[-.95,.8,.3],56,()=>UI.go('add',{})],...W().projects.slice(0,4).map((p,i)=>[[-1.5+i,.35,-1.55],30,()=>openProject(p.id)])];}},

promises:{name:'Promises',line:'who owes what',hello:'Yours on this bank. Theirs across the water.',start:[.1,2.3],ground:{h:(x,z)=>abs(z+.55)<.75&&abs(x)<9?-.22:G.h(x,z),c:earth('#6fae45','#a4c95a',(c,x,z)=>abs(z+.55)<.95?mix3(c,hex('#d8c49a'),.8):c)},grass:GRASS,hills:HILLS,
  pools:[-7,-4.6,-2.3,0,2.3,4.6,7].map(x=>[x,-.07,-.55,1.9,.72]),avoid:(x,z)=>abs(z+.55)<1.1||abs(x)<.5,
  build(){path([[.3,5.4],[0,2.8],[0,.4]]);path([[0,-1.6],[0,-3.4]]);
    for(let i=0;i<9;i++){const u=i/8,z=.4-u*1.9,y=.04+sin(u*PI)*.42;D(BOX,M(null,0,y,z,-cos(u*PI)*.4,0,0,.5,.045,.13),'#a9744a',{gloss:.2});for(const s of[-1,1])rod(null,[s*.48,y,z],[s*.48,y+.42,z],.025,'#70492c');}
    around(false);border(-2.7,2.6,.8,.9,24,['daisy','tulip']);for(let i=0;i<22;i++)rock(rnd(-6,6),-.55+(i%2?1:-1)*rnd(.78,.95),rnd(.08,.16),-.05);},
  draw(){crest(0,-3.4,'PROMISES','who owes what',{w:2.1,lift:1.05});
    tag(-1.7,.42,1.25,1.1,'YOU OWE',{size:100,bg:'#ffe08a'});tag(1.7,.62,-1.35,1.2,'OWED TO YOU',{size:80,bg:'#bfe6ff'});
    iOwe().slice(0,5).forEach((t,i)=>{const[x,z]=OWE_AT[i],l=late(t);D(BOX,M(null,x,.2,z,0,i*.4,0,.24,.2,.24),l?'#e0655f':proj(t.project).color,{rim:.3});D(BOX,M(null,x,.405,z,0,i*.4,0,.25,.01,.05),'#fff4d8');D(BOX,M(null,x,.405,z,0,i*.4+PI/2,0,.25,.012,.05),'#fff4d8');
      tag(x,.16,z+.3,.56,first(t.to).toUpperCase(),{size:130,h:.17});if(l)marker(x,.62,z);});
    owedMe().slice(0,5).forEach((t,i)=>{const[x,z]=OWED_AT[i],l=late(t);rod(null,[x,0,z],[x,1,z],.035,'#5a4632');D(PUFF,M(null,x+sway(i)*3,1.12,z,0,0,0,.19,.23,.19),l?'#ff8a6c':'#ffe29a',{em:.75});tag(x,.55,z+.06,.54,first(t.owner).toUpperCase(),{size:130,h:.17});if(l)marker(x,1.45,z);});
    for(const x of[-3,2.6])goat(x,1.9,x<0?1:-1,'#e8ddc8');},
  taps(){return [...iOwe().slice(0,5).map((t,i)=>[[OWE_AT[i][0],.25,OWE_AT[i][1]],34,()=>openTask(t.id)]),...owedMe().slice(0,5).map((t,i)=>[[OWED_AT[i][0],1,OWED_AT[i][1]],34,()=>openTask(t.id)])];}},

meetings:{name:'Meetings',line:'walk in ready',hello:'Pull up a stool.',start:[-1.9,1.6],ground:{h:G.h,c:earth('#70a944','#a8c45e',paved(0,-.3,2.4,2,'#c9a878'))},grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.5,(z+.3)/2.1)<1,
  build(){path([[-1.6,5.4],[-1.8,3],[-1.7,1.4],[-.9,.6]]);around();thatchShade(0,-3.3,1);
    D(CYL,M(null,0,0,-.3,0,0,0,.14,.68,.14),'#6e4a33');D(CYL,M(null,0,.68,-.3,0,0,0,.95,.08,.95),'#a9794c',{gloss:.25});},
  draw(S){const m=nextMeet();crest(0,-3.5,'MEETINGS','walk in ready',{w:2,lift:2.05});
    (m?m.who:[]).concat('me').slice(0,4).forEach((id,i)=>{if(id==='me')return;const p=person_(id),a=[-1.9,1.9,PI,2.6][i],x=sin(a)*1.3,z=-.3+cos(a)*1.3;
      D(CYL,M(null,x,0,z,0,0,0,.26,.24,.26),'#8b6a4e');person(null,x,z,{y:.1,s:.9,ry:a+PI,dress:p.dress,hat:p.hat||undefined});tag(x,1.62,z,.6,first(id).toUpperCase(),{size:130,h:.18});});
    D(BOX,M(null,0,.79,-.25,0,.2,0,.25,.02,.18),'#fbf6ec');D(CYL,M(null,.45,.76,-.5,0,0,0,.07,.14,.07),'#4f8fd8');
    if(m)tag(0,1.95,-1.6,1.6,m.time+'  '+m.title.toUpperCase(),{size:54,h:.3});
    if(phase==='after'&&!W().wrapped){marker(0,1.25,-.3,'#e8a33a');for(let i=0;i<4;i++)D(PETAL,M(null,cos(i*1.7)*.45,.8,-.3+sin(i*1.7)*.4,0,i,0,.18,.1,.24),'#ffe08a',{em:.4});}},
  taps(){const m=nextMeet();return [[[0,.8,-.3],56,()=>phase==='after'&&!W().wrapped?UI.go('wrap',{}):m&&UI.go('prep',{id:m.id})],...(m?m.who:[]).slice(0,3).map((id,i)=>{const a=[-1.9,1.9,PI][i];return [[sin(a)*1.3,1.1,-.3+cos(a)*1.3],34,()=>UI.go('person',{id})];})];}},

notes:{name:'Library',line:'every note, whole',hello:'Every note, shelved by project.',start:[-1.6,1.5],ground:{h:G.h,c:earth('#74a847','#afc264',paved(0,-.5,2.5,1.8,'#c9a878'))},grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.6,(z+.5)/1.9)<1,
  build(){path([[.3,5.4],[0,3],[-.2,1.2]]);around();
    for(const x of[-1.35,1.35]){D(BOX,M(null,x,.95,-1.6,0,0,0,.95,.95,.16),'#8a5a36');D(BOX,M(null,x,.95,-1.5,0,0,0,.86,.86,.1),'#4a2f20');for(const y of[.12,.7,1.3,1.88])D(BOX,M(null,x,y,-1.34,0,0,0,.95,.04,.14),'#a9744a');D(BOX,M(null,x,1.95,-1.55,0,0,0,1.02,.07,.24),'#70492c');D(POT,M(null,x+.6,2.02,-1.45,0,0,0,.28),'#c9744f');D(PEBBLE,M(null,x+.6,2.3,-1.45,0,0,0,.14),'#5aa64c');}
    D(CYL,M(null,0,0,-.2,0,0,0,.1,.6,.1),'#6e4a33');D(BOX,M(null,0,.66,-.2,.35,0,0,.5,.03,.34),'#a9794c');},
  draw(){crest(0,-2.6,'LIBRARY','every note, whole',{w:2,lift:1.8});
    seed=91;for(const x of[-1.35,1.35])for(const y of[.16,.74,1.34])for(let k=0;k<11;k++){const h=rnd(.15,.24);D(BOX,M(null,x-.75+k*.15,y+h,-1.34,0,0,k%7==3?.18:0,.055,h,.09),W().projects[(k+(x>0?2:0)+(y*3|0))%W().projects.length].color,{gloss:.3});}
    D(BOX,M(null,-.2,.72,-.17,.35,0,0,.2,.01,.27),'#fbf6ec',{em:.15});D(BOX,M(null,.2,.72,-.17,.35,0,0,.2,.01,.27),'#fbf6ec',{em:.15});tag(0,.32,.14,.8,'NEW NOTE',{size:100});
    W().notes.slice(0,5).forEach((n,i)=>D(BOX,M(null,-.55+i*.04,.74+i*.06,-.3,0,i*.35,0,.16,.025+min(wordCount(n.text),900)/30000,.12),proj(n.project)?.color||'#999',{gloss:.3}));
    person(null,2.2,.6,{ry:-.7,dress:'#8a66cc',wrap:'#f2bc55'});cat(-2.1,0,.5,.6);},
  taps(){return [[[0,.7,-.2],50,()=>UI.go('add',{})],[[-1.35,1,-1.4],60,()=>UI.go('library',{})],[[1.35,1,-1.4],60,()=>UI.go('library',{})]];}},

people:{name:'People',line:'the ones in your work',hello:'Who needs a word?',start:[0,2.2],ground:{h:G.h,c:earth('#76ab48','#aec662',paved(0,-.4,2.7,2.3,'#d5bc92'))},grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.8,(z+.4)/2.4)<1,
  build(){path([[.3,5.4],[0,3],[0,1.6]]);around();D(CYL,M(null,0,0,-.55,0,0,0,.75,.24,.75),'#d9d2c4',{rim:.4});D(DISC,M(null,0,.25,-.55,0,0,0,.66),'#7fd0ea',{gloss:1,em:.3});D(CYL,M(null,0,.2,-.55,0,0,0,.1,.7,.1),'#d9d2c4');D(DISC,M(null,0,.92,-.55,0,0,0,.28),'#7fd0ea',{gloss:1,em:.3});},
  draw(){crest(0,-3.6,'PEOPLE','the ones in your work',{w:2.2,lift:1.95});
    W().people.slice(0,5).forEach((p,i)=>{const[x,z]=STAND[i],owe=iOwe().filter(t=>t.to===p.id),owes=owedMe().filter(t=>t.owner===p.id);
      person(null,x,z,{ry:-x*.3,dress:p.dress,hat:p.hat||undefined,wave:owes.some(late)});tag(x,.2,z+.42,.62,first(p.id).toUpperCase(),{size:130,h:.2});
      if(owe.length)tag(x-.2,1.68,z,.34,'↑'+owe.length,{size:170,bg:'#ffe08a'});if(owes.length)tag(x+.2,1.68,z,.34,'↓'+owes.length,{size:170,bg:'#bfe6ff'});if([...owe,...owes].some(late))marker(x,1.9,z);});
    if(!REDUCED&&rnd()<.25)parts.push({p:[rnd(-.1,.1),1.05,-.55],v:[rnd(-.4,.4),rnd(.5,1),rnd(-.4,.4)],g:-3,life:.55,age:0,c:hex('#d6f4ff'),s:.07,k:1});},
  taps(){return W().people.slice(0,5).map((p,i)=>[[STAND[i][0],.9,STAND[i][1]],36,()=>UI.go('person',{id:p.id})]);}},

week:{name:'Week',line:'how it really went',hello:'Look how far you got.',start:[-2.6,.9],ground:{h:G.h,c:earth('#6da848','#9fc25c',paved(0,-.6,2.5,1.6,'#c9ae84'))},grass:GRASS,hills:HILLS,
  avoid:(x,z)=>hyp(x/2.6,(z+.6)/1.7)<1,
  build(){path([[-1.4,5.4],[-1.8,3],[-1.6,1.3],[-.8,.3]]);around();
    D(BOX,M(null,0,.07,-1,0,0,0,2.1,.07,.5),'#a89c8e');
    rod(null,[2,0,.6],[2,.8,.6],.04,'#70492c');for(const s of[-1,1])rod(null,[2+s*.25,0,.75],[2,.7,.6],.025,'#70492c');D(CYL,M(null,1.9,.85,.7,-1,.5,0,.09,.55,.09),'#f2bc55',{gloss:1});},
  draw(){const t=tasks(i=>i.done&&i.doneAt&&diff(i.doneAt)>-7);crest(0,-2.6,'THE WEEK','how it really went',{w:2.2,lift:1.95});
    for(let k=0;k<7;k++){const day=plus(k-6),n=t.filter(i=>i.doneAt===day).length,x=-1.8+k*.6,h=.16+n*.42;D(BOX,M(null,x,.14+h/2,-1,0,0,0,.2,h/2,.2),k===6?'#f2bc55':n?'#5cb86a':'#b9b3a6',{em:n?.15:0,rim:.3});
      if(n)tag(x,h+.4,-1,.36,''+n,{size:230,h:.3});tag(x,.07,-.44,.44,new Date(day+'T12:00').toLocaleDateString('en-GB',{weekday:'short'}).toUpperCase(),{size:150,h:.16});}
    for(let i=0;i<W().streak;i++){const x=-1.9+i*.32;rod(null,[x,0,1.15],[x,.5,1.15],.012,'#70492c');D(BOX,M(null,x+.09,.44,1.15,0,REDUCED?0:sin(T*4+i)*.3,0,.09,.06,.006),['#e0655f','#f2bc55','#4f8fd8'][i%3],{em:.3});}
    tag(-.9,.16,1.3,1.1,W().streak+' DAY STREAK',{size:88});person(null,2.55,.35,{ry:-2.4,dress:'#2f8f6b',hat:'#d9b46a'});},
  taps(){return [[[0,1,-1],90,()=>UI.go('friday',{})],[[2,.85,.65],38,()=>UI.go('friday',{})]];}}
};
const OWE_AT=[[-.95,.95],[-1.75,.55],[-.9,1.9],[-2.35,1.45],[-1.7,1.95]],OWED_AT=[[.95,-1.65],[1.75,-1.45],[2.45,-1.9],[1.25,-2.45],[2.15,-2.6]];
const STAND=[[-1.75,-.9],[1.75,-.9],[-1.6,.85],[1.6,.85],[0,-2.1]];
const ORDER=Object.keys(PLACES);
function cat(x,y,z,ry){const m=M(null,x,y,z,0,ry,0),c='#e8a35a';BALL(m,0,.16,0,.14,.16,.2,c,{rim:.4});BALL(m,0,.38,.12,.13,.12,.12,c,{rim:.4});for(const s of[-1,1]){D(BEAK,M(m,s*.08,.45,.12,0,0,-s*.25,.05,.1,.05),c);BALL(m,s*.047,.39,.235,.018,.024,.012,'#2b3a1a',{rim:0,gloss:1});}
  let p=[0,.12,-.18];for(let i=1;i<=4;i++){const q=[sin(T*2+i*.6)*.06*i,.12-i*.09,-.18-i*.03];rod(m,p,q,.028,c);p=q;}}
