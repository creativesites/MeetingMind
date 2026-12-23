'use strict';
/* The study island: seven places, one for each thing a student does. build() is scenery baked once;
   draw() is everything that moves or reacts to what the student has done. */
const ICON={
 quad:'<path d="M9 21V8l3-4 3 4v13M4 21h16"/><circle cx="12" cy="11" r="1.600"/>',
 library:'<path d="M12 6C10 4.500 6.500 4 3.500 5v13c3-1 6.500-.5 8.500 1 2-1.500 5.500-2 8.500-1V5c-3-1-6.500-.5-8.500 1zM12 6v13"/>',
 hall:'<path d="M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M8.500 21h7"/>',
 bridge:'<path d="M3 17h18M5 17c1-7 13-7 14 0M9 17v-4.500M12 17v-5.500M15 17v-4.500M3 21h18"/>',
 circle:'<circle cx="12" cy="7" r="3"/><path d="M6 20c0-4 2.500-6 6-6s6 2 6 6M3 10l2 1M21 10l-2 1"/>',
 observatory:'<path d="M12 3l2.200 5.800L20 11l-5.800 2.200L12 19l-2.200-5.800L4 11l5.800-2.200zM19 16v4M17 18h4"/>',
 summit:'<path d="M3 20l7-12 4 6 2-3 5 9zM10 8V3l4 1.500-4 1.500"/>',
 map:'<path d="M3 6l6-2.500 6 2.500 6-2.500V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',
 moon:'<path d="M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z"/>',
 sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100"/>',
 mic:'<path d="M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M8.500 21h7"/>',
 ask:'<path d="M4 5h16v11H9l-5 4zM10 9a2 2 0 1 1 2.500 2c-.5.2-.5.600-.5 1M12 14h.01"/>'};
const ic=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]||''}</svg>`;

const grow=()=>spring(0,60,9);
const sw=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
const steady=(n,fn)=>{const s=seed;seed=n;fn();seed=s;};
const earth=(a,b,path_,extra)=>(x,z)=>{const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);let c=mix3(hex(a),hex(b),n);
  const f=sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9);c=c.map(v=>v*(1+f*.035));if(path_)c=mix3(c,hex('#c99a63'),clamp(path_(x,z),0,1));return extra?extra(c,x,z):c;};
const rolling=(amp,flat=7)=>(x,z)=>{const far=max(0,hyp(x*.8,z*.7)-flat);return min(far*far*.012*amp*(1+.6*sin(x*.3)+.4*sin(z*.4+x*.2)),3.5*amp);};

/* ---------- small creatures, shared with the personal world ---------- */
function koi(cx,cz,y,i){const t=(REDUCED?0:T*(.5+i*.12))+i*3.1,x=cx+cos(t)*(.55-i*.08),z=cz+sin(t)*(.42-i*.05),hd=Math.atan2(-sin(t),cos(t)*.8),m=M(null,x,y,z,0,hd,0),c=i%2?'#ff7a2e':'#fff3e6';
  D(DOT,M(m,0,0,0,0,0,0,.065,.025,.15),c,{em:.35,noCast:true});D(DOT,M(m,0,.008,.04,0,0,0,.045,.022,.05),i%2?'#fff3e6':'#ff7a2e',{em:.35,noCast:true});D(LEAF,M(m,0,0,-.18,0,sin(T*9+i)*.5,0,.09,.02,.09),c,{em:.35,noCast:true});}
function littleBird(x,y,z,ry,col){const m=M(null,x,y+(REDUCED?0:abs(sin(T*4+x))*.03),z,0,ry,0);BALL(m,0,.09,0,.085,.085,.11,col,{rim:.5});BALL(m,0,.18,.07,.065,.065,.065,col,{rim:.5});D(BEAK,M(m,0,.175,.13,PI/2,0,0,.022,.06,.022),'#f2a33a');for(const s of[-1,1])BALL(m,s*.035,.2,.125,.012,.014,.01,'#17101a',{rim:0});BALL(m,0,.11,-.13,.03,.02,.09,col);}
function cat(x,y,z,ry){const m=M(null,x,y,z,0,ry,0),c='#e8a35a';BALL(m,0,.16,0,.14,.16,.2,c,{rim:.4});BALL(m,0,.38,.12,.13,.12,.12,c,{rim:.4});for(const s of[-1,1]){D(BEAK,M(m,s*.08,.45,.12,0,0,-s*.25,.05,.1,.05),c);BALL(m,s*.047,.39,.235,.018,.024,.012,'#2b3a1a',{rim:0,gloss:1});}
  BALL(m,0,.34,.24,.022,.016,.015,'#d9677a');let p=[0,.12,-.18];for(let i=1;i<=4;i++){const q=[sin(T*2+i*.6)*.06*i,.12-i*.09,-.18-i*.03];rod(m,p,q,.028,c);p=q;}}

/* ---------- things a campus has ---------- */
const BOOKC=['#2f8f6b','#3d6fd0','#b5562f','#7b3a50','#c99a2f','#4f6fa0','#6a5aa8'];
/* three bookcases stand in the library; a fourth course or later swaps in when it is chosen */
let PICK=null,BOOKS=[];
const shelves=()=>{const list=COURSES.length?COURSES:[{id:'',name:'Your first course',c:'#6a5aa8'}];const i=list.findIndex(c=>c.id===PICK);const from=i>2?i-2:0;return list.slice(from,from+3);};
const shelfAt=(i,n=shelves().length)=>{const o=i-(n-1)/2;return[o*1.9,-1.85+Math.abs(o)*.35,-o*.3];};
const short=(s,n)=>s.length>n?s.slice(0,n-1).trimEnd()+'…':s;
/** An open bookcase holding one book per lecture, cover out, thicker the longer the lecture ran. */
function bookcase(c,i,glow){const[x,z,ry]=shelfAt(i),m=M(null,x,0,z,0,ry,0),ls=inCourse(c.id);
  D(BOX,M(m,0,1,-.17,0,0,0,.82,1,.035),'#5d3d27');for(const s of[-1,1])D(BOX,M(m,s*.82,1,0,0,0,0,.05,1.02,.22),'#7a5230',{gloss:.2});D(BOX,M(m,0,2.03,0,0,0,0,.92,.06,.27),'#8a5a36',{gloss:.2});
  for(const y of[.14,1.06])D(BOX,M(m,0,y,0,0,0,0,.8,.035,.23),'#8a5a36');
  ls.slice(0,6).forEach((l,k)=>{const col=k%3,row=Math.floor(k/3),bx=-.5+col*.5,by=(row?.18:1.1)+.34,d=.035+min(l.dur,7200)/7200*.1,w=.21,h=.32;
    D(BOX,M(m,bx,by,.02,-.06,0,0,w,h,d),c.c,{gloss:.3,em:glow?.3:.1});D(BOX,M(m,bx+.015,by+h+.001,.02,-.06,0,0,w-.02,.012,d-.012),'#fbf6ec',{em:.2});
    const face=M(M(m,bx,by,.02,-.06,0,0),0,0,d+.006);const pct=l.progress;
    picture(face,'book'+l.id+l.title+Math.round(pct*20),w*1.9,h*1.9,(g,W,H)=>{g.fillStyle=c.c;g.fillRect(0,0,W,H);g.strokeStyle='#ffe9a8';g.lineWidth=8;g.strokeRect(14,14,W-28,H-28);g.fillStyle='#fff';g.textAlign='center';g.font='600 46px sans-serif';const ws=l.title.split(/\s+/),rows=[''];for(const t of ws){const q=(rows.at(-1)+' '+t).trim();if(g.measureText(q).width>W-52&&rows.at(-1))rows.push(t);else rows[rows.length-1]=q;}rows.slice(0,4).forEach((r,n)=>g.fillText(n===3&&rows.length>4?r+'…':r,W/2,92+n*52,W-44));g.font='500 30px sans-serif';g.fillStyle='#ffe9a8';g.fillText(hm(l.dur),W/2,H-78);g.fillStyle='rgba(255,255,255,.3)';g.fillRect(36,H-52,W-72,12);g.fillStyle='#ffe08a';g.fillRect(36,H-52,(W-72)*pct,12);},{px:[300,Math.round(300*h/w)],em:.25});
    const wp=M(m,bx,by,.1);BOOKS.push({id:l.id,p:[wp[12],wp[13],wp[14]]});});
  board(null,x,2.4,z+.12,1.35,.34,[[short(c.name,18),c.name.length>12?64:84,'#fff']],{bg:c.c,ink:'#fff',ry});}
function lamp(x,z){rod(null,[x,0,z],[x,1.45,z],.045,'#3a3f55');D(PUFF,M(null,x,1.55,z,0,0,0,.14,.17,.14),'#ffe6a3',{em:.35+env.night*.65});D(BEAK,M(null,x,1.68,z,0,0,0,.2,.14,.2),'#3a3f55');}
function bench(x,z,ry){const m=M(null,x,0,z,0,ry,0);for(const s of[-1,1])D(BOX,M(m,s*.55,.18,0,0,0,0,.05,.18,.18),'#3a3f55');for(let i=0;i<3;i++)D(BOX,M(m,0,.38,-.13+i*.13,0,0,0,.7,.028,.055),'#c08a58',{gloss:.2});for(const y of[.6,.76])D(BOX,M(m,0,y,-.22,-.1,0,0,.7,.055,.025),'#c08a58');}
function owl(x,y,z,ry,col='#8a6a4e'){const m=M(null,x,y+sw(x)*.4,z,0,ry,0),blink=(T+x)%4<.15?.15:1;BALL(m,0,.19,0,.17,.2,.15,col,{rim:.5});BALL(m,0,.14,.08,.12,.14,.09,'#e8d5b5');
  for(const s of[-1,1]){BALL(m,s*.075,.3,.12,.072,.072,.04,'#fff4dc');BALL(m,s*.075,.3,.155,.034,.04*blink,.02,'#20140c',{rim:0,gloss:1});D(BEAK,M(m,s*.1,.36,.02,0,0,-s*.35,.045,.12,.045),col);BALL(m,s*.16,.17,0,.05,.13,.09,col);}
  D(BEAK,M(m,0,.25,.15,PI/2+.5,0,0,.028,.07,.028),'#f2a33a');}
function column(x,z,h){D(CYL,M(null,x,0,z,0,0,0,.2,.1,.2),'#d8cfbd');rod(null,[x,.1,z],[x,h,z],.11,'#efe8d8',{rim:.35,gloss:.2});D(BOX,M(null,x,h+.07,z,0,0,0,.18,.07,.18),'#d8cfbd');}
function flag(x,y,z,col,h=.9){rod(null,[x,y,z],[x,y+h,z],.022,'#6b5848');D(BOX,M(null,x+.17,y+h-.12,z,0,sw(x+z)*4,0,.17,.11,.008),col,{em:.25});}
function tent(x,y,z,col){D(BEAK,M(null,x,y,z,0,PI/4,0,.5,.55,.5),col,{rim:.4});D(BOX,M(null,x,y+.13,z+.29,-.45,0,0,.09,.14,.01),'#3a2418');}

const SPOTS={bridge:[[-1.65,1.6],[1.65,1.6]]};
const PLACES={
quad:{name:'Today',line:'your plan, one step at a time',hello:'Good to see you. Three small steps today.',time:'day',hat:'#3d6fd0',start:[0,2.1],
  ground:{h:rolling(.55,8),c:earth('#6fae45','#a4c95a')},grass:['#5e9a3a','#c6dd70'],hills:['#8fbf7e','#8cb3a0','#a3b9c4'],avoid:(x,z)=>hyp(x,z-.1)<2.2||abs(x)<.5,
  build(){for(let r=0;r<5;r++)for(let i=0,n=r?r*9:1;i<n;i++){const a=i/n*TAU+r,d=r*.46;D(PEBBLE,M(null,cos(a)*d,.012,.1+sin(a)*d,0,a,0,.21,.03,.19),tint('#dccfb4',rnd(.88,1.06)),{noCast:true,rim:.05});}
    path([[0,5.6],[0,2.3]],.36);path([[0,-2.1],[0,-3.2]],.36);
    // the clock tower
    D(BOX,M(null,0,1.35,-3.55,0,0,0,.72,1.35,.6),'#d9a47c',{rim:.2});D(BOX,M(null,0,2.78,-3.55,0,0,0,.84,.09,.72),'#f4ead8');D(BOX,M(null,0,3.32,-3.55,0,0,0,.62,.46,.52),'#d9a47c');D(BEAK,M(null,0,3.76,-3.55,0,PI/4,0,1.05,1.25,.95),'#3f6f8f',{gloss:.5});BALL(null,0,5.05,-3.55,.11,.11,.11,'#ffd15c',{em:.5});
    D(BOX,M(null,0,.55,-2.93,0,0,0,.3,.55,.03),'#4a2f20');D(ARC,M(null,0,1.1,-2.91,0,0,0,.3,.3,.12),'#f4ead8');
    for(const s of[-1,1]){lamp(s*2.15,-1.2);lamp(s*2.15,1.7);D(BOX,M(null,s*.45,1.8,-2.93,0,0,0,.12,.22,.02),'#bfe6ff',{em:.4,gloss:1});}
    bench(-2.55,.25,PI/2);bench(2.55,.25,-PI/2);
    tree('oak',-3.4,-2.6,1.1);tree('blossom',3.3,-2.7,1.1);tree('violet',-5.6,-5.5,1.2);tree('fruit',5.5,-5,1.1);tree('oak',3.8,-8,1);tree('acacia',-3,-8.5,1.2);
    border(-2.5,-1.95,.8,.45,24,['tulip','daisy','blue']);border(2.5,-1.95,.8,.45,24,['lavender','daisy','gold']);border(-2.7,3,.9,1,36,['daisy','tulip','blue']);border(2.7,3,.9,1,36,['gold','lavender','daisy']);
    bush(-3.6,1.2,.5);bush(3.6,1.1,.5);fence(-7,-1.6,-4.6);fence(1.6,7,-4.6);},
  draw(S){const face=M(null,0,3.32,-3.01);D(DISC,M(face,0,0,0,PI/2,0,0,.36),'#fffaf0',{em:.4});D(RING,M(face,0,0,.01,0,0,0,.37,.37,.5),'#ffd15c',{em:.3});
    const now=new Date(),h=(now.getHours()%12+now.getMinutes()/60)/12*TAU,mi=now.getMinutes()/60*TAU;for(const[a,l,w]of[[h,.18,.022],[mi,.27,.014]])D(BOX,M(face,sin(a)*l/2,cos(a)*l/2,.04,0,0,-a,w,l/2,.01),'#24361f');
    // three plan pillars: a flame lights as each step is done
    plan().slice(0,3).forEach((p,i)=>{const x=(i-1)*1.35,z=-1.55;column(x,z,.8);if(p.done){const f=1+sin(T*9+i*2)*.16;D(BEAK,M(null,x,.94,z,0,0,0,.13,.34*f,.13),'#ff9a3c',{em:1,noCast:true});D(BEAK,M(null,x,.95,z,0,0,0,.07,.22*f,.07),'#ffe27a',{em:1,noCast:true});}else D(PUFF,M(null,x,1.05,z,0,0,0,.13,.11,.13),'#b7b0a6');
      board(null,x,.45,z+.2,.55,.3,[[String(i+1),150],[p.done?'Done':p.min+' min',52]],{bg:p.done?'#dff0cf':'#fff4d8'});});
    butterfly(-2.2,1.1,2,0,'#ffb13c');butterfly(1.9,1.3,-1.2,1,'#8fb4ff');littleBird(-2.55,.46,.6,1.4,'#4f9fe0');},
  hits:[[[0,3.3,-3],['Time flies. Three small steps will do.','Tick tock. No rush.']]]},

library:{name:'Library',line:'every lecture, on its shelf',hello:'One lecture, one book. Take one down.',time:'day',hat:null,prop:'book',start:[1.25,2.1],
  ground:{h:rolling(.7,9),c:earth('#7cad46','#b3c65c',(x,z)=>1.6-hyp(x*.6,z-.2)*.6)},grass:['#669a3a','#d0d56c'],hills:['#93bd74','#8eb197','#a6bac2'],avoid:(x,z)=>abs(x)<3&&z<2.4&&z>-3,
  build(){D(BOX,M(null,0,.015,-.3,0,0,0,3.05,.02,2.15),'#c9a06a',{noCast:true});for(let i=-7;i<=7;i++)D(BOX,M(null,i*.4,.04,-.3,0,0,0,.008,.006,2.15),'#a9794c',{noCast:true});
    D(BOX,M(null,0,.05,.4,0,0,0,1.2,.012,.9),'#8a3f5a',{noCast:true});D(BOX,M(null,0,.065,.4,0,0,0,1.02,.008,.74),'#c2485a',{noCast:true});
    for(const x of[-3,3])for(const z of[-2.4,1.7])column(x,z,2.35);for(const z of[-2.4,1.7])D(BOX,M(null,0,2.55,z,0,0,0,3.2,.08,.09),'#efe8d8');
    // reading table and a stack
    D(CYL,M(null,0,0,.3,0,0,0,.09,.55,.09),'#6e4a33');D(CYL,M(null,0,.55,.3,0,0,0,.62,.07,.62),'#a9794c',{gloss:.2});
    bench(-1.45,.55,PI/2);bench(1.45,.55,-PI/2);
    tree('oak',-4.6,-3.2,1.2);tree('blossom',4.6,-3,1.15);tree('fruit',-5.5,-6,1.1);tree('violet',2.5,-7,1.3);tree('acacia',-2.5,-8,1.3);border(-3.8,2.6,.7,.9,26,['daisy','blue','lavender']);border(3.8,2.6,.7,.9,26,['tulip','daisy','gold']);},
  draw(S){BOOKS=[];PICK=S.pick;shelves().forEach((c,i)=>bookcase(c,i,S.pick===c.id));
    for(const s of[-1,1])for(let i=0;i<2;i++){const x=s*(2.75+i*.45);rod(null,[x,2.5,1.7],[x+sw(i)*3,2.15,1.7],.008,'#3a2a1a');D(PUFF,M(null,x+sw(i)*3,2.02,1.7,0,0,0,.11,.14,.11),'#ffd98a',{em:.85});}
    // the open book on the table
    for(const s of[-1,1])D(BOX,M(null,s*.17,.66+sw(2)*.2,.3,0,0,s*.12,.17,.018,.23),'#fbf6ec',{em:.15});owl(-.42,.62,.12,.5);cat(1.9,0,1.35,-.6);},
  hits:[[[-.42,.9,.12],['Hoo. The thick books are the long lectures.','Take your time. It keeps your place.']],[[1.9,.4,1.35],['Purr. A quiet place to read.']]]},

hall:{name:'Lecture hall',line:'record it, and it becomes a lesson',hello:'Record the class. I’ll take it from there.',time:'day',hat:null,start:[1.6,1.7],
  ground:{h:rolling(.9,8),c:earth('#8aa858','#c2bd74',(x,z)=>1.5-hyp(x*.55,z)*.55)},grass:['#7f9a3c','#d9d06a'],hills:['#a8bd66','#97ac88','#aab8bd'],avoid:(x,z)=>hyp(x*.8,z)<3,
  build(){for(let r=0;r<3;r++)for(let i=0;i<=10+r*3;i++){const a=PI*.08+i/(10+r*3)*PI*.84,d=1.75+r*.6;D(BOX,M(null,cos(a)*d*1.15,.08+r*.09,-.35+sin(a)*d,0,-a+PI/2,0,(PI*.42*d)/(10+r*3),.08+r*.09,.15),r%2?'#e6dcc6':'#d8cfbd',{rim:.2});}
    D(CYL,M(null,0,0,-1.7,0,0,0,1.75,.14,.95),'#c9a06a',{rim:.2});for(const s of[-1,1])rod(null,[s*1.25,0,-2.3],[s*1.25,2.2,-2.3],.06,'#70492c');D(BOX,M(null,0,1.55,-2.32,0,0,0,1.35,.72,.05),'#70492c');
    D(BOX,M(null,.85,.42,-1.35,0,0,0,.2,.3,.16),'#8a5a36');D(BOX,M(null,.85,.75,-1.35,.3,0,0,.25,.03,.2),'#a9794c');
    for(const s of[-1,1]){lamp(s*2.1,-2.1);column(s*3.2,-2.6,2);}tree('baobab',-6,-7,1.3);tree('acacia',5,-6,1.5);tree('oak',-4.5,-3,1);tree('fruit',4.6,-2.4,1);border(-3.6,2.4,.7,1,28,['gold','daisy','tulip']);border(3.6,2.4,.7,1,28,['daisy','lavender','gold']);},
  draw(S){const rec=false,mk=DATA.making,c=COURSES[0];
    picture(M(null,0,1.55,-2.26),'chalk'+(mk?mk.title:'')+(c?c.code:''),2.56,1.32,(g,W,H)=>{g.fillStyle='#21463c';g.fillRect(0,0,W,H);words(g,W,H,mk?[[short(mk.title,22),56,'#fff'],['Making your lesson',38,'#ffe9a8']]:[[short(c?c.code:'Your class',14),80,'#fff'],['Press record when class starts',38,'#cfe8d8']],'#fff');});
    person(null,-.55,-1.55,{ry:.25,dress:'#6a5aa8',band:'#f4ead8',skin:'#7a4a2e',wave:!!rec,y:.14});
    const my=.92;rod(null,[.85,.75,-1.35],[.62,my+.12,-1.18],.018,'#3a3f55');BALL(null,.62,my+.17,-1.18,.065,.085,.065,rec?'#ff6f61':'#3a3f55',{em:rec?.8:0,gloss:.8});
    if(rec&&!REDUCED)for(let i=0;i<3;i++){const k=(T*.8+i/3)%1;D(RING,M(null,.62,my+.17,-1.18,PI/2,0,0,.12+k*.9,.12+k*.9,.12),'#ff9a8a',{em:1,noCast:true,alpha:(1-k)*.8});}
    owl(-2.45,.34,.35,1.1);owl(2.3,.34,.6,-1.2,'#9a7a8e');},
  hits:[[[-.55,1.3,-1.55],['Class is about to start.','Phones down, microphone on.']]]},

bridge:{name:'Practice',line:'every answer lays a plank',hello:'Answer, and watch the bridge grow.',time:'day',hat:'#e0655f',start:[-1.75,1.6],
  ground:{h:(x,z)=>{const d=abs(x+sin(z*.5)*.25);return d<1.35?-.75*ease(clamp((1.35-d)/.6,0,1)):rolling(.8,8)(x,z);},c:(x,z)=>{const d=abs(x+sin(z*.5)*.25);return d<1.45?mix3(hex('#c7a878'),hex('#8d7a5c'),clamp((1.3-d),0,1)):earth('#6fae45','#a4c95a')(x,z);}},
  grass:['#5e9a3a','#c6dd70'],hills:['#8fbf7e','#8cb3a0','#a3b9c4'],water:{level:-.34,at:[0,-4,1.55,22]},avoid:(x,z)=>abs(x)<1.6,
  build(){path([[-4.5,3.8],[-2.4,2.2],[-1.6,1.6]],.34);path([[1.6,1.6],[2.4,.6],[2.6,-1.6]],.34);
    for(const s of[-1,1]){for(const z of[1.15,2.05]){rod(null,[s*1.38,-.1,z],[s*1.38,1,z],.08,'#70492c');BALL(null,s*1.38,1.05,z,.11,.11,.11,'#d9a441',{gloss:.8});}
      for(let i=0;i<14;i++)rock(s*rnd(1,1.6),rnd(-6,5),rnd(.1,.26),-.5,'#b7b0a6');}
    tree('oak',-3.4,-2,1.2);tree('blossom',-4,.6,.9);tree('fruit',3.9,-.6,1);tree('violet',3.2,-3.6,1.2);tree('palm',-2.6,-5,1.1);tree('acacia',4.8,-7,1.3);tree('oak',-5.5,-7,1.1);
    D(BOX,M(null,2.65,.6,-1.9,0,-.25,0,.06,.6,.06),'#70492c');border(-2.9,3.1,.8,.8,30,['tulip','daisy','blue']);border(2.9,3.1,.8,.8,30,['gold','daisy','lavender']);bush(-2,-.6,.45);bush(2.2,3.3,.4);},
  draw(S){const n=S.planks,N=8;
    for(const z of[1.2,2])for(let i=0;i<10;i++){const a=-1.38+i*.276,b=a+.276,h=x=>.72-.16*(1-(x/1.38)**2);rod(null,[a,h(a),z],[b,h(b),z],.016,'#c9b183');}
    for(let i=0;i<N;i++){const x=-1.21+i*.345,y=.06-.05*sin(i/(N-1)*PI);if(i<n){const drop=i===n-1&&S.drop?max(0,1-(T-S.drop)*2.4)*1.2:0;D(BOX,M(null,x,y+drop,1.6,0,0,0,.15,.04,.5),i%2?'#c08a58':'#b37c4b',{gloss:.2,rim:.3});}
      else D(BOX,M(null,x,y,1.6,0,0,0,.14,.015,.48),i===n?'#ffe08a':'#ffffff',{em:1,alpha:i===n?.5+.25*sin(T*4):.22,noCast:true});}
    flag(2.15,0,2.3,'#ffd15c',1.3);board(null,2.65,1.25,-1.85,.9,.55,[[n>=N?'Crossed':`${n} of ${N}`,96],[n>=N?'Well done':'planks laid',54]],{ry:-.25});
    koi(.1,-1.2,-.3,0);koi(-.2,2.9,-.3,1);butterfly(2.4,1.1,1,2,'#ff8fc4');butterfly(-2.6,1.3,-.8,3,'#8fb4ff');},
  hits:[]},

circle:{name:'Teach Zuri',line:'explain it, and find the gaps',hello:'Teach me something. I’ll listen.',time:'dusk',hat:null,prop:'book',start:[0,1.55],
  ground:{h:rolling(1,8),c:earth('#6f9a45','#b0b85c',(x,z)=>1.5-hyp(x*.6,z-.2)*.6)},grass:['#5e8a3a','#c6cc70'],hills:['#7fa076','#7c98a0','#8f9fc0'],avoid:(x,z)=>hyp(x,z-.2)<2.2,
  build(){for(let k=0;k<9;k++){const a=k/9*TAU;rock(cos(a)*.42,.35+sin(a)*.42,.11);}
    for(const a of[.25,1.0,2.15,2.9])D(CYL,M(null,cos(a)*1.75-.33,.16,.35+sin(a)*1.55,0,a*.4,-PI/2,.17,.66,.17),'#8b6a4e',{rim:.3});
    for(const s of[-1,1])rod(null,[s*.85,0,-2],[s*.7,1.9,-2.05],.05,'#70492c');D(BOX,M(null,0,1.35,-2.1,0,0,0,1.05,.68,.04),'#70492c');
    tree('oak',-3.2,-2.6,1.3);tree('oak',3.3,-2.4,1.2);tree('acacia',-5,-5.5,1.3);tree('blossom',4.8,-5.5,1.1);tree('fruit',0,-7,1.3);for(const s of[-1,1]){lamp(s*2.6,-1.4);border(s*3,2.4,.8,1,30,['daisy','blue','lavender','gold']);mushroom(s*2.3,-.6,.14);}},
  draw(S){const t=S.topic;picture(M(null,0,1.35,-2.05),'teach'+t,1.98,1.24,(c,W,H)=>{c.fillStyle='#21463c';c.fillRect(0,0,W,H);words(c,W,H,[['Today’s teacher: you',40,'#cfe8d8'],[t||'Pick an idea',66,'#fff']],'#fff');});
    for(let k=0;k<3;k++){const f=1+sin(T*9+k*2)*.16;D(BEAK,M(null,(k-1)*.11,.08,.35,0,0,sin(T*7+k)*.12,.17-(k!==1)*.04,(.6-(k!==1)*.2)*f,.17-(k!==1)*.04),['#ff8a3c','#ffc23e','#ff6a3c'][k],{em:1,noCast:true});}
    goat(-1.9,.3,1.5,'#e8ddc8');dog(1.9,.55,-1.4,true);owl(.9,.36,-1.05,-.35);cat(-.95,0,-1,.6);},
  hits:[[[-1.9,.6,.3],['Meee? Say it simpler.','Meee!']],[[1.9,.5,.55],['Woof! Give an example.']],[[.9,.6,-1.05],['Hoo. Why is that true?']]]},

observatory:{name:'Sky',line:'every idea is a star',hello:'Look up. Bright stars are ideas you know.',time:'night',hat:null,start:[-1.2,1.7],
  ground:{h:rolling(1.5,6.5),c:earth('#3f6f58','#5c8a6a')},grass:['#3f6a50','#8fb88a'],hills:['#4f7a6a','#506a80','#66769c'],avoid:(x,z)=>hyp(x-.9,z+1)<1.9,
  build(){D(CYL,M(null,1,0,-1.4,0,0,0,1.25,1.2,1.25),'#d8cfbd',{rim:.3});D(SPH,M(null,1,1.2,-1.4,0,0,0,1.22,1.05,1.22),'#7f95b8',{gloss:.8,rim:.5});D(RING,M(null,1,1.22,-1.4,PI/2,0,0,1.27,1.27,.7),'#d9a441',{gloss:.8});D(BOX,M(null,1,.45,-.13,0,0,0,.25,.45,.04),'#4a2f20');
    path([[-.4,5.6],[.1,2.4],[1,.1]],.34,'#bcb4a0');for(const s of[[-2.6,-.4],[3.1,.4],[-3.4,2.6]])lamp(s[0],s[1]);tree('oak',-4,-3,1);tree('acacia',4.6,-4,1.2);tree('oak',-2,-6,.9);border(-2.8,2.4,.8,.9,26,['blue','lavender','daisy']);border(2.8,2.4,.8,.9,26,['daisy','blue','gold']);},
  draw(S){const m=M(null,1,1.95,-.75,-.75,-.35,0);D(CYL,M(m,0,-.2,0,0,0,0,.17,1.15,.17),'#c99a4f',{gloss:1});D(RING,M(m,0,.93,0,PI/2,0,0,.17,.17,.7),'#ffd15c',{gloss:1});
    rod(null,[-1.4,0,.2],[-1.25,.75,.3],.03,'#70492c');rod(null,[-1.1,0,.45],[-1.25,.75,.3],.03,'#70492c');D(CYL,M(null,-1.25,.75,.3,-.9,.5,0,.07,.55,.07),'#ffd15c',{gloss:1});owl(1,2.3,-1.4,0);},
  hits:[[[1,2.5,-1.4],['Hoo. Tap “Look up”.']]]},

summit:{name:'Exam summit',line:'the climb to exam day',hello:'One camp at a time.',time:'dusk',hat:'#ffd12e',start:[-1.3,2.2],
  ground:{h:rolling(.7,8),c:earth('#7a9a50','#b7b06a')},grass:['#6a8a3a','#cfc870'],hills:['#8a9a86','#8794a8','#a0a8c4'],avoid:(x,z)=>hyp(x*.8,z+1.6)<2.8,
  build(){for(const[y,r,c]of[[0,2.9,'#8d8070'],[.7,2.2,'#9b8d7a'],[1.45,1.55,'#a89a86'],[2.2,.9,'#b7ab98']])D(PEBBLE,M(null,0,y+.15,-2.2,0,y,0,r,.62,r*.82),c,{rim:.35});D(BEAK,M(null,0,2.7,-2.2,0,0,0,.8,1.1,.7),'#b7ab98');D(BEAK,M(null,0,3.4,-2.2,0,0,0,.34,.45,.3),'#ffffff',{em:.3});
    path([[-2,5.6],[-1.4,2.6],[-.4,.9],[.2,.1]],.3,'#d9cbb0');tree('oak',-4,-1.5,1);tree('acacia',4.2,-2,1.2);tree('fruit',-3.6,-5,1);tree('violet',4,-6,1.1);border(2.6,2.6,.9,1,32,['gold','daisy','tulip']);border(-3.4,2.6,.7,.9,24,['daisy','blue']);bush(2.9,-.2,.5);bush(-2.9,.2,.45);},
  draw(S){const trail=[[-1.5,0,1.5],[.55,0,.35],[1.75,.55,-.75],[-1.2,1.1,-.8],[.7,1.85,-1.25],[0,3.85,-2.2]];
    trail.forEach(([x,y,z],i)=>{flag(x,y,z,i===0?'#7fce8f':i===5?'#ff6f61':'#ffd15c',i===5?.7:.55);if(i&&i<5)for(let k=1;k<4;k++){const a=trail[i-1];D(PEBBLE,M(null,lerp(a[0],x,k/4),lerp(a[1],y,k/4)+.06,lerp(a[2],z,k/4),0,k,0,.07,.03,.07),'#f1dfb4',{em:.3,noCast:true});}});
    tent(-2.3,0,1.2,'#e0655f');tent(2.1,0,1.1,'#4f8fd8');const x=DATA.exam;board(null,-.55,.75,1.55,.95,.5,x?[[short(x.code,12),92],[x.days<1?'Exam today':x.days===1?'1 day to go':x.days+' days to go',56]]:[['No exam',80],['set yet',56]],{ry:.2});goat(2.55,-.35,-1,'#e8ddc8');},
  hits:[[[0,3.9,-2.2],['The top is exam day. No need to sprint.']]]}
};
ICON.find='<circle cx="11" cy="11" r="6"/><path d="M16 16l4 4"/>';ICON.list='<path d="M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01"/>';
const ORDER=['quad','library','hall','bridge','circle','observatory','summit'];
