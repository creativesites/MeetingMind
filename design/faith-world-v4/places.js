'use strict';
/* v4: seven places, each its own country, each with a living screen (living.js) and things to do by hand.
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
const say_=(s,sec)=>say(s,zTop(),sec||2.6);
const toastApp=what=>UI.toast('In the app: '+what);
const bellS={a:0,v:0,pull:0,rung:0};

/* ---------- what holds each screen up ---------- */
const barX=(m,y,w,r,c,z=0)=>{rod(m,[-w,y,z],[w,y,z],r,c,{gloss:.4});for(const s of[-1,1])BALL(m,s*w,y,z,r*1.6,r*1.6,r*1.6,'#d9a441',{gloss:.9});};
const BACK={
 linen(m,s){D(BOX,M(m,0,0,0,0,0,0,s.w/2+.09,s.h/2+.09,.035),'#fbf1da',{rim:.3});D(BOX,M(m,0,0,-.001,0,0,0,s.w/2+.13,s.h/2+.13,.02),'#c9973f',{gloss:.5});barX(m,s.h/2+.16,s.w/2+.22,.065,'#8a5a36');barX(m,-s.h/2-.16,s.w/2+.22,.065,'#8a5a36');},
 book(m,s){D(BOX,M(m,0,0,-.05,0,0,0,s.w/2+.16,s.h/2+.14,.04),'#2f5d50',{gloss:.4});for(let i=0;i<4;i++)D(BOX,M(m,0,0,-.012+i*.012,0,0,0,s.w/2+.07-i*.012,s.h/2+.06-i*.01,.006),i%2?'#e7dcc2':'#fbf6e8');},
 sail(m,s){D(BOX,M(m,0,0,0,0,0,0,s.w/2+.08,s.h/2+.08,.02),'#fff3dc',{rim:.5});barX(m,s.h/2+.13,s.w/2+.2,.055,'#7a5238');barX(m,-s.h/2-.13,s.w/2+.2,.055,'#7a5238');},
 slab(m,s){D(PEBBLE,M(m,0,-.1,-.32,0,0,0,s.w/2*1.46,s.h/2*1.5,.4),'#b9ab98',{rim:.35});D(BOX,M(m,0,0,.0,0,0,0,s.w/2-.09,s.h/2-.09,.05),'#a89a86',{rim:.3});},
 glass(m,s){D(BOX,M(m,0,0,0,0,0,0,s.w/2+.09,s.h/2+.09,.04),'#4a3550',{gloss:.6});}};
const inkD='#2a2147',softD='#5d5478';
const DAWN=['#8f8fd6','#f0b3c4','#ffe3b0','#fff3d6'];
const cover_=(c,W,H,n)=>{const d={Advent:['#1d1a4e','#5b3f8c','#d98aa8'],Christmas:['#2a3a7a','#c98a5a','#ffe2a0'],Lent:['#4a3a6e','#a5708f','#e8c0a0'],'Holy Week':['#3a1830','#8e3b4c','#e8a080'],Easter:['#5a8fd8','#ffd9a0','#fff3d6'],Pentecost:['#5a2040','#d0563f','#ffc070'],Epiphany:['#1f4a6e','#4f9a90','#e8e0a8']}[SEASON.now]||['#28506a','#7fa88a','#f0d8a0'];
  vista(c,W,H,{n:n||4,sky:d,sun:[.8,.44,.045,'#ffd9a0'],ridges:['#6a5a88','#4a4474','#2f2c58'],trees:['#2a2850','#38346a'],pine:true,base:.6,stars:['Advent','Christmas'].includes(SEASON.now)});const g=c.createLinearGradient(0,0,0,H);g.addColorStop(0,'rgba(20,14,44,.35)');g.addColorStop(.5,'rgba(20,14,44,.12)');g.addColorStop(1,'rgba(20,14,44,.75)');c.fillStyle=g;c.fillRect(0,0,W,H);};
const paper_=(c,W,H,a='#fffaf0',b='#f6ead2')=>{const g=c.createLinearGradient(0,0,0,H);g.addColorStop(0,a);g.addColorStop(1,b);c.fillStyle=g;c.fillRect(0,0,W,H);};
/* pages more than one place can show */
const PG={
 devo:()=>({key:'devo'+SEASON.now,name:'Today’s devotional',dots:'#fff',say:`${DEVO.title}. ${DEVO.ref}.`,enter:()=>enterWalk(0),paint(c,W,H,hot){cover_(c,W,H);line_(c,SEASON.now,70,104,{ink:'#ffe7b8',size:40});set(c,DEVO.title,66,130,W-140,H*.36,{size:104,wt:600,ink:'#fff',lh:1.08});
   line_(c,DEVO.ref,70,H*.57,{ink:'#ffe08a',size:46});set(c,DEVO.question,70,H*.6,W-160,H*.17,{size:42,face:PLAIN,wt:500,ink:'#efeaff',lh:1.3});pill(c,'Walk into it',66,H-190,{hot,tap:()=>enterWalk(0)});},
   acts:()=>act_('walk','Walk into it',1,0)+act_('listen','Listen')+open_('devotional','Page view')}),
 plan:()=>{const p=plan(),done=p.next>=p.days;return{key:'plan'+p.next+p.behind,name:'Reading plan',say:`${p.name}. Day ${p.next+1}, John ${p.next+1}.`,enter:()=>travel('path'),paint(c,W,H,hot){vista(c,W,H,{n:7,sky:['#7fc0ee','#cfe8f8','#fdf3dc'],ridges:['#a9bfd8','#8fb39a','#6f9f6a'],trees:['#4d8a56','#3f7a4a'],pine:true,base:.68,birds:'#5a6a8a'});
     line_(c,p.name,W/2,110,{al:'center',ink:softD,size:42});line_(c,done?'Walked':`Day ${p.next+1}`,W/2,238,{al:'center',ink:inkD,size:124,face:SANS,wt:700});line_(c,done?'You’ve finished this stretch':`John ${p.next+1}`,W/2,310,{al:'center',ink:inkD,size:54,face:SERIF});
     for(let i=0;i<p.days;i++){const x=W/2+(i-(p.days-1)/2)*62,y=390+Math.sin(i*.8)*18;c.fillStyle=i<p.next?'#e8a92f':i===p.next?'#fff':'rgba(70,60,110,.22)';c.beginPath();c.ellipse(x,y,23,17,0,0,7);c.fill();if(i===p.next){c.strokeStyle='#e8a92f';c.lineWidth=7;c.stroke();}}
     if(!done)pill(c,'Mark read',W/2,H-190,{al:'center',hot,tap:()=>DO.read()});},acts:()=>(done?'':act_('read','Mark read',1))+act_('go','Walk the trail',0,'path')+open_('plans','All plans')};},
 people:()=>{const d=F(),n=d.people.filter(p=>p.last===TODAY).length;return{key:'ppl'+n,name:'Praying for',dots:'#fff',say:'Praying for '+d.people.map(p=>p.name).join(', '),enter:()=>travel('prayer'),paint(c,W,H,hot){vista(c,W,H,{n:9,sky:['#1c1c58','#6b4a9a','#f08a78'],ridges:['#4a3f78','#352f62'],base:.7,stars:1,water:.84,wcol:['#a8688c','#4a3a78']});line_(c,'Praying for',W/2,116,{al:'center',ink:'#fff',size:66,face:SERIF});line_(c,`${n} of ${d.people.length} prayed for today`,W/2,176,{al:'center',ink:'#e6dcff',size:40,wt:500});
     d.people.forEach((p,i)=>{const x=W*(i+.5)/3,lit=p.last===TODAY,y=H*.52;const g=c.createRadialGradient(x,y,4,x,y,150);g.addColorStop(0,lit?'rgba(255,215,120,.85)':'rgba(255,215,120,.16)');g.addColorStop(1,'rgba(255,200,90,0)');c.fillStyle=g;c.fillRect(x-150,y-150,300,300);c.fillStyle='#6d4526';c.beginPath();c.roundRect(x-52,y-76,104,18,8);c.roundRect(x-52,y+58,104,18,8);c.fill();c.fillStyle=lit?'#ffe9ae':'#8f86b8';c.beginPath();c.roundRect(x-42,y-58,84,116,12);c.fill();
       line_(c,p.name,x,y+142,{al:'center',ink:'#fff',size:52});hot(x-140,y-120,280,280,()=>{PLACES.prayer.S.pg=i;travel('prayer');});});},acts:()=>PRAY('Pray with me',1)+act_('go','Go to the lake',0,'prayer')};},
};
const act_=(a,l,go_,x='')=>`<button class="btn${go_?' go':''}" data-${ACT_[a]?'a':'do'}="${a}" data-x="${esc(x)}">${l}</button>`,ACT_={walk:1,go:1,listen:1};

/* ---------- the seven places ---------- */
const PLACES={
morning:{name:'Faith',line:'where today begins',hello:'Good to see you. Pull the sun up!',start:[1.45,2.35],hour:'dawn',
  ground:{h:(x,z)=>{const r=hyp(x/1.15,(z+.3)/1.0);return r<5.6?0:-(r-5.6)*(r-5.6)*.35;},c:earth('#86bd58','#c9d873',paved(0,.7,2,1.7,'#e2c99c'))},grass:['#74a843','#e2e588'],hills:null,
  cam:{ty:2.5,dist:12.3,pitch:.15},drift:{rate:6,cols:['#ffd9ec','#fff6e0','#ffc4da'],size:.1},cue:'Drag the sun · swipe the banner · tap a gold word',
  light(S){return ease(S.sun??.4);},
  far(){cloudSea(0,-4,8,26,150,-2.3);mountains(-36,['#8f86b8','#a596c4','#7d79ad'],'#fff4f0',7,9);},
  screen:{p:[0,2.62,-1.75],w:4.5,h:3.85,rx:-.02,back:BACK.linen,sway:()=>[0,0,REDUCED?0:sin(T*.9)*.006],
    pages(){const night=env.night>.3;return[...(night?[{key:'sleep',name:'Before you sleep',dots:'#fff',say:'Name one thing from today and give it back to God.',paint(c,W,H,hot){vista(c,W,H,{n:3,sky:['#07072a','#2a2470','#7a5aa0'],ridges:['#3a3470','#262352','#161436'],base:.7,stars:1});line_(c,'Before you sleep',W/2,H*.27,{al:'center',ink:'#fff',size:84,face:SERIF,w:W-100});set(c,'Name one thing from today and give it back to God.',110,H*.35,W-220,H*.25,{size:56,center:true,ink:'#e6dcff'});pill(c,'Pray now',W/2,H*.66,{al:'center',hot,tap:()=>enterPray()});},acts:()=>PRAY('Pray now',1)+app_('write','Write it down')}]:[]),
      {key:'verse',name:'Verse of the day',say:VERSE.text+' '+VERSE.ref,dots:inkD,paint(c,W,H,hot){vista(c,W,H,{n:2,sky:['#ffe9c8','#fff3dd','#ffe3c2','#ffd0b0'],sun:[.84,.8,.05,'#ffb45e'],ridges:['#c9a9cf','#a897c9','#7f86b0'],haze:'#e8b8b8',base:.88});
        line_(c,'Verse of the day',W/2,102,{al:'center',ink:'#8a5a2a',size:42});set(c,VERSE.text,72,128,W-144,H*.58,{size:72,lh:1.32,center:true,mid:true,ink:inkD,hot,marks:t=>VERSE.words[t]&&{ink:'#8a4a10',line:'#d98a1f',pop:1,tap:at=>LS.word(VERSE.words[t],at)}});line_(c,VERSE.ref,W/2,H*.79,{al:'center',ink:softD,size:44});},
        acts:()=>open_('bible','Read',1)+app_('write on the verse','Write on it')+app_('share the verse as a card','Share')},PG.devo(),PG.plan(),PG.people()];}},
  build(){path([[1.2,6.2],[.6,4],[.2,2.4],[0,1.2]],.5,'#e6d6b4');
    for(const s of[-1,1]){D(CYL,M(null,s*2.72,0,-1.78,0,0,0,.17,5.1,.17),'#8a5a36',{rim:.3});BALL(null,s*2.72,5.12,-1.78,.2,.2,.2,'#d9a441',{gloss:1});for(let i=0;i<13;i++)canopy(s*2.72+rnd(-.08,.08),.2+i*.38,-1.72,.17,['#5a9a46','#72ae52'],9,1,.08);for(let i=0;i<9;i++)rose(s*2.72+rnd(-.2,.2),.4+i*.52,-1.55,norm([rnd(-.4,.4),.3,1]),pick(['#ff9ab8','#fff0e0','#ffc46a']));}
    rod(null,[-2.8,4.9,-1.78],[2.8,4.9,-1.78],.09,'#8a5a36');for(let i=0;i<19;i++)canopy(-2.7+i*.3,5+sin(i*1.4)*.06,-1.74,.2,['#5a9a46','#72ae52'],12,.8,.09);for(let i=0;i<14;i++)rose(-2.6+i*.4,5.02+rnd(-.1,.12),-1.52,norm([0,.3,1]),pick(['#ff9ab8','#fff0e0','#ffc46a']));
    olive(-4.6,-3,1.3);tree('blossom',4.7,-3.4,1.25);tree('blossom',-5.4,-.4,1);border(-3.1,2.5,1,1.3,44,['daisy','gold','daisy','lavender','tulip']);border(3.2,2.3,1,1.3,44,['lavender','daisy','blue','tulip']);stoneWall(-6,-3.2,-2.6);stoneWall(3.2,6,-2.6);},
  draw(S){const up=ease(S.sun??.4),[sx,sy,sz]=S.sp=[-3.1+up*3.6,3.2+up*6.3,-10];
    if(env.night<.5){D(SPH,M(null,sx,sy,sz,0,0,0,.72),mix3(hex('#ff9a52'),hex('#fff2b0'),up),{em:1,noCast:true,noRecv:true});dot_([sx,sy,sz+.1],hex('#ffd58a'),.34+up*.2,4.4+up*2,0);for(let i=0;i<10;i++){const a=i/10*TAU+T*.12,r=1.05+sin(T*1.6+i*2)*.05;D(DOT,M(null,sx+cos(a)*r,sy+sin(a)*r,sz,0,0,a,.12,.035,.03),'#ffe08a',{em:1,noCast:true});}}
    week().forEach((d,i)=>{const x=(i-3)*.72,z=.62+abs(i-3)**2*.07,hop=S.lamp===i&&T-S.lampT<.6?sin((T-S.lampT)/.6*PI)*.35:0;rod(null,[x,0,z],[x,.2,z],.035,'#6d4526');lantern(x,.2+hop,z,d.on,'#ffd27a',.86);if(d.on)dot_([x,.36+hop,z],hex('#ffc66a'),.4,.5,0);});
    sheep(-2.7,1.5,1.2,true);sheep(2.75,.9,-2,true);sheep(-3.6,.7,.4,false);butterfly(-1.6,.8,1.6,1,'#ffd27a');butterfly(1.6,.7,2.2,2,'#ffffff');},
  taps(){const S=this.S;return[...(env.night<.5?[{p:S.sp||[-3,3,-10],r:54,sun:true}]:[]),...week().map((d,i)=>({p:[(i-3)*.72,.42,.62+abs(i-3)**2*.07],r:21,tap(){S.lamp=i;S.lampT=T;beep(d.on?784+i*40:330,.4);if(d.on)burst([(i-3)*.72,.7,.8],['#ffd27a','#fff1c0'],14);UI.toast(d.on?'A day you kept':i===6?'Today is still open':'A quiet day');}}))];},
  extra:()=>`<div class="kinds">${['Write a prayer','Prayer request','Count blessings','Testimony','Reflection','Devotional'].map(k=>app_('start a '+k.toLowerCase().replace('write a ','')+' note',k)).join('')}${open_('home','All of Faith home')}</div>`},

word:{name:'Bible',line:'read, and stay a while',hello:'Your place is kept.',start:[-2.05,2.15],hour:'day',sky:{mid:'#7fd0e0',hor:'#e6f6d2',k:.5},
  ground:{h:(x,z)=>{const r=hyp(x/2.75,(z-.55)/1.5);return r<1?-.28*(1-r*r)-.05:G.h(x,z);},c:earth('#58a058','#9fc96c',(c,x,z)=>{const r=hyp(x/2.75,(z-.55)/1.5);return r<1.2?mix3(c,hex('#d6c99a'),clamp((1.2-r)*4,0,1)):c;})},grass:['#4a934e','#b6dc80'],hills:['#6cb088','#7fb0a8','#a3c0cc'],
  water:{level:-.09,pools:[[0,-.09,.55,2.68,1.44]]},cam:{ty:2.4,tz:-.3,dist:11.8,pitch:.23},drift:{rate:4,cols:['#9fd06a','#d6e88a','#6ab852'],size:.11},cue:'Tap a verse · swipe for your memory verse',
  avoid:(x,z)=>hyp(x/2.75,(z-.55)/1.5)<1.05,
  screen:{p:[0,2.5,-1.6],w:4.4,h:3.75,rx:-.05,back:BACK.book,round:8,
    turned(i){PLACES.word.cue_=i?1:0;},
    pages(){const R=READING;return[{key:'read'+JSON.stringify(R.marks),name:'Continue · '+R.ref,say:R.verses.map(v=>v[0]+' '+v[1]).join(' '),paint(c,W,H,hot){paper_(c,W,H);c.fillStyle='#b5443a';c.beginPath();c.moveTo(W-150,0);c.lineTo(W-94,0);c.lineTo(W-94,150);c.lineTo(W-122,122);c.lineTo(W-150,150);c.fill();line_(c,R.ref,80,112,{ink:inkD,size:66,face:SERIF});
        let y=160;for(const[n,t]of R.verses){const mk=INKS[R.marks[n]||0],y0=y;y=set(c,n+'\u00a0'+t,80,y,W-160,H*.33,{size:54,lh:1.36,ink:inkD,marks:(w,k)=>({ink:inkD,bg:mk||null})})+22;hot(70,y0,W-140,y-y0-14,()=>{R.marks[n]=((R.marks[n]||0)+1)%INKS.length;burst([0,2.4,-1],[INKS[R.marks[n]]||'#ffffff'],14,{v:.6,g:-1});paint();});}
        line_(c,'Tap a verse to highlight it',80,H-74,{ink:softD,size:36,wt:500});},acts:()=>open_('bible','Continue',1)+app_('a guided walk through today’s reading','Guide me')+app_('today’s reading, just the text','Just read')},
      {key:'mem'+MEMORY.level+'.'+MEMORY.got,name:'Memory verse',say:MEMORY.ref,paint(c,W,H,hot){vista(c,W,H,{n:5,sky:['#dff3ea','#f7fbe8','#fff6da'],ridges:['#b9d8bc','#96c29a'],trees:['#6aa56c','#7db678'],base:.84});const hid=hiddenWords(),mask=maskWords(MEMORY.text,MEMORY.level),full=MEMORY.text.split(' '),next=hid[MEMORY.got]?.i,win=MEMORY.level&&MEMORY.got>=hid.length;hid.slice(0,MEMORY.got).forEach(h=>mask[h.i]=full[h.i]);
        line_(c,'Memory verse · '+MEMORY.ref,W/2,106,{al:'center',ink:softD,size:42});set(c,mask.join(' '),72,140,W-144,H*.52,{size:88,lh:1.36,center:true,mid:true,ink:inkD,marks:(t,k)=>k===next?{ink:'#8a4a10',bg:'#ffe39a'}:hid.some(h=>h.i===k)?{ink:k<(next??99)?'#2f7a4a':'#9a93b4'}:null});
        line_(c,win?'You know it by heart':MEMORY.level?'Tap the lily pads in order':'Read it once, then hide some words',W/2,H*.79,{al:'center',ink:win?'#2f7a4a':softD,size:42});},
       acts:()=>`<button class="btn go" data-do="hide">${MEMORY.level<3?'Hide more':'Start again'}</button>`+(MEMORY.level?'<button class="btn" data-do="showAll">Show all</button>':'')}];}},
  build(){path([[-2.4,6],[-3,4],[-2.6,2.4]]);stampMesh(proto('oak',TREES.oak),M(null,-3.6,0,-3.6,0,.5,0,2.2));stampMesh(proto('oak',TREES.oak),M(null,4.2,0,-4.2,0,2.5,0,2));olive(-4.6,-.6,1.2);cypress(5,-1.4,1.9);tree('oak',5.6,-8,1.4);tree('oak',-6,-8,1.5);
    for(let i=0;i<44;i++){const a=i/44*TAU;D(PEBBLE,M(null,cos(a)*2.82,-.02,.55+sin(a)*1.56,0,a,0,.2,.11,.15),tint('#d6cbb4',.9+(i%4)*.05));}
    D(BOX,M(null,0,.12,-1.35,0,0,0,2.42,.05,.62),'#2f5d50',{gloss:.4});for(let i=0;i<6;i++)D(BOX,M(null,0,.18+i*.05,-1.35,0,0,0,2.3-i*.012,.022,.56+(i%2)*.01),i%2?'#e7dcc2':'#fbf6e8');rod(null,[-2.4,.42,-1.75],[2.4,.42,-1.75],.1,'#24493f');
    reeds(-2.9,-.5,.4,30);reeds(2.9,-.3,.35,24);border(-3.6,1.5,.7,1.1,30,['blue','daisy','lavender']);border(3.5,1.7,.8,1.2,34,['daisy','blue','tulip']);mushroom(-3,2.9,.12);mushroom(3.1,-.9,.16);},
  pads(){const h=hiddenWords().map((x,k)=>({...x,k}));const ord=h.map((x,i)=>[fr(x.i*3+MEMORY.level),x]).sort((a,b)=>a[0]-b[0]).map(a=>a[1]),rows=h.length<=4?1:h.length<=7?2:3,per=Math.ceil(h.length/rows);return ord.map((x,i)=>{const r=Math.floor(i/per),n=min(per,ord.length-r*per),wid=rows>1&&r!==1?3.7:4.5;return{...x,p:[((i%per)-(n-1)/2)*min(1.25,wid/n),-.05,.55+(r-(rows-1)/2)*.92]};});},
  draw(S){const mem=LS.at('word')===1;if(!REDUCED||1)for(let i=0;i<4;i++)koi(0,.55,-.13,i);
    if(mem&&MEMORY.level){for(const q of this.pads()){const got=q.k<MEMORY.got,w=S.wob===q.i&&T-S.wobT<.5?sin((T-S.wobT)*30)*.09:0,y=q.p[1]+(REDUCED?0:sin(T*1.3+q.i)*.02),[x,,z]=q.p;D(DISC,M(null,x+w,y,z,0,q.i,0,.42,1,.34),got?'#a9cf9a':'#4f9f56',{rim:.4});D(DISC,M(null,x+w,y+.006,z,0,q.i,0,.34,1,.27),got?'#c4deb4':'#68b566',{rim:.2});if(!got)tag(x+w,y+.24,z+.02,.34+q.w.length*.125,q.w,{size:230,h:.38,bg:'#fff8e0',edge:'#7f9a6b',em:.6});else{for(let p=0;p<8;p++)D(PETAL,M(M(null,x,y+.05,z,0,p/8*TAU,0),0,0,.02,-.7,0,0,.13,.13,.2),p%2?'#ffd0e4':'#ffffff',{em:.3});BALL(null,x,y+.1,z,.05,.05,.05,'#ffd23c',{em:.4});}}}
    else for(let i=0;i<5;i++){const x=[-1.8,-.9,1.2,2,.1][i],z=[.9,1.4,.2,1,.75][i],y=-.05+sway(i)*.4;D(DISC,M(null,x,y,z,0,i,0,.32,1,.27),'#5aa85c',{rim:.4});if(i%2===0){for(let p=0;p<8;p++)D(PETAL,M(M(null,x,y+.05,z,0,p/8*TAU,0),0,0,.02,-.75,0,0,.12,.12,.19),p%2?'#ffd0e4':'#ffffff',{em:.25});BALL(null,x,y+.1,z,.045,.045,.045,'#ffd23c',{em:.4});}}
    butterfly(1.8,.5,.9,3,'#bfe6ff');butterfly(-2,.6,1.4,1,'#ffd27a');person(null,3.1,2.1,{y:0,s:.85,ry:-1.1,dress:'#3f6f8f',wrap:'#f2bc55'});},
  taps(){const S=this.S;return LS.at('word')===1&&MEMORY.level?this.pads().filter(q=>q.k>=MEMORY.got).map(q=>({p:[q.p[0],.18,q.p[2]],r:27,tap(){const h=hiddenWords()[MEMORY.got];if(q.w===h.w){MEMORY.got++;beep(523+MEMORY.got*60,.35,.05,0,'triangle');burst([q.p[0],.3,q.p[2]],['#ffd0e4','#ffffff','#ffe39a'],18,{up:1.2,g:-.6});ripple(q.p[0],q.p[2]);if(MEMORY.got>=hiddenWords().length){chime();burst([0,3,-1],['#ffd23c','#ff8fb3','#ffffff','#9fd06a'],54,{v:1.6});zuri.sq.v+=7;zuri.mood='happy';}paint();}else{S.wob=q.i;S.wobT=T;beep(220,.2);ripple(q.p[0],q.p[2]);}}})):[];}},

table:{name:'Devotional',line:'bread for today',hello:'Shall we walk?',start:[1.5,2.3],hour:'day',sky:{mid:'#f6cfa6',hor:'#ffeccb',top:'#74aede',k:.55},
  ground:ground_('#e2b784',0,.5,2.6,2),grass:['#86a843','#dccf78'],hills:['#bdb67e','#c4b092','#cdbab6'],
  cam:{ty:2.55,dist:12.3,pitch:.17},drift:{rate:4,cols:['#fff1c0','#ffe08a'],size:.06,rise:true,k:0},cue:'Tap the picture and walk into it',
  avoid:(x,z)=>hyp(x/2.5,(z-.4)/1.9)<1,
  screen:{p:[0,2.75,-1.6],w:4.3,h:3.9,back:BACK.linen,pages(){return[PG.devo(),{key:'dv2',name:'Scripture',say:DEVO.scripture.join(' '),enter:()=>enterWalk(1),paint(c,W,H,hot){paper_(c,W,H);line_(c,DEVO.ref,80,118,{ink:'#8a5a2a',size:46});set(c,DEVO.scripture[0],80,150,W-160,H*.5,{size:72,mid:true,ink:inkD,lh:1.36});pill(c,'Start at the spring',76,H-190,{hot,tap:()=>enterWalk(1)});},acts:()=>act_('walk','Start at the spring',1,1)+act_('listen','Listen')},
      {key:'dv3',name:'A question to sit with',say:DEVO.question,enter:()=>enterWalk(3),paint(c,W,H,hot){vista(c,W,H,{n:6,sky:['#d8eef0','#eef7ee','#fff6e2'],ridges:['#a9ccc4','#86b0a8'],trees:['#5a8a78'],base:.7,water:.84});line_(c,'A question to sit with',W/2,118,{al:'center',ink:'#35645a',size:44});set(c,DEVO.question,90,150,W-180,H*.46,{size:78,mid:true,center:true,ink:inkD,lh:1.28});pill(c,'Sit by the lake',W/2,H-190,{al:'center',hot,tap:()=>enterWalk(3)});},acts:()=>act_('walk','Sit by the lake',1,3)+PRAY('Pray with me')}];}},
  build(){path([[1.4,6.2],[1.8,4],[1,2.4],[.2,1]],.5);olive(-4.6,-2.6,1.4);olive(4.8,-3,1.5);tree('fruit',-3.7,-5,1.2);tree('fruit',3.9,-5.4,1.3);cypress(-5.6,-6,2);cypress(5.8,-6,2.1);
    for(let i=0;i<32;i++){const x=-6.4+i*.4;if(abs(x)<2.9)continue;D(PEBBLE,M(null,x,.16,-2.1,0,i,0,.24,.19,.2),tint('#e0bd94',.9+(i%3)*.06));}
    for(const x of[-2.65,2.65])for(const z of[-1.9,-.9])D(CYL,M(null,x,0,z,0,0,0,.1,5.3,.1),'#7a5a3c');for(const z of[-1.9,-.9])rod(null,[-2.95,5.2,z],[2.95,5.2,z],.08,'#7a5a3c');for(let i=0;i<10;i++)rod(null,[-2.7+i*.6,5.3,-2.2],[-2.7+i*.6,5.3,-.6],.045,'#8b6a4e');
    for(let i=0;i<30;i++)canopy(-2.8+i*.193,5.4,-1.9+(i%4)*.34,.24,['#5a9a46','#72ae52'],16,.7,.1);for(const x of[-2.65,2.65])for(let i=0;i<15;i++)canopy(x,.3+i*.34,-.9,.17,['#4f8f3f','#67a84c'],10,1,.085);
    for(const x of[-2.95,2.95]){D(POT,M(null,x,0,.5,0,0,0,.8),'#c9824f');canopy(x,.85,.5,.38,['#3f7f3a','#4d9444'],50,.9,.07);for(let i=0;i<8;i++)D(DOT,M(null,x+rnd(-.28,.28),.7+rnd(0,.45),.5+rnd(.1,.33),0,0,0,.075),'#ffd23c',{gloss:.6});}
    D(BOX,M(null,0,.44,.62,0,0,0,1.25,.05,.42),'#a9794c',{gloss:.2});D(BOX,M(null,0,.495,.62,0,0,0,.9,.006,.43),'#fbf1da');for(const x of[-1.1,1.1])for(const z of[.35,.9])D(CYL,M(null,x,0,z,0,0,0,.06,.42,.06),'#6e4a33');
    border(-3.4,2.6,.9,1.1,34,['gold','daisy','gold','tulip']);border(3.6,2.4,.9,1.1,34,['lavender','gold','daisy']);},
  draw(){for(let i=0;i<9;i++)for(let k=0;k<6;k++)D(DOT,M(null,-2.2+i*.55+(k%3-1)*.06,5.05-(k>>1)*.1-(k>2?.06:0),-.8+sway(i),0,0,0,.062),'#7b4a8f',{gloss:.9});
    D(PUFF,M(null,-.7,.6,.55,0,.4,0,.28,.15,.2),'#dea45c',{rim:.4});D(CUP,M(null,.75,.5,.55,0,0,0,.85),'#d9bf66',{gloss:1,rim:.6});D(CYL,M(null,0,.5,.6,0,0,0,.075,.3,.075),'#fff3d8',{em:.25});flame(0,.87,.6,1.5);dot_([0,.96,.62],hex('#ffcf6a'),.45,.7,0);cat(-2.2,0,1.5,.8);butterfly(1.4,.7,1.8,1,'#ffd27a');},
  taps(){return[{p:[0,.85,.6],r:32,tap(){ACT.listen();}}];}},

prayer:{name:'Prayer',line:'the ones you carry',hello:'Hold a lantern to pray for them.',start:[1.95,2.7],hour:'dusk',sky:{top:'#232a78',mid:'#8557b0',hor:'#ff9d80',k:.6},
  ground:{h:(x,z)=>hyp(x/3.3,(z-1.1)/1.7)<1?.02:z<-.5?-.4:G.h(x,z),c:earth('#558a5a','#93ac68',paved(0,1.2,2.8,1.5,'#b8a184'))},grass:['#467650','#a6bd78'],hills:['#5a68a0','#7074ac','#9a8ac0'],
  water:{level:-.12,pools:[[0,-.12,-7.4,15,7]]},cam:{ty:2.25,dist:11.8,pitch:.21},drift:{rate:4,cols:['#ffd45e','#fff1a8'],size:.07,rise:true,k:0},cue:'Hold a lantern to pray · swipe the sail',
  avoid:(x,z)=>hyp(x/3.1,(z-1.1)/1.6)<1||z<-.6,
  screen:{p:[0,2.78,-2],w:4.3,h:3.5,back:BACK.sail,sway:()=>REDUCED?[0,0,0]:[sin(T*.5)*.05,sin(T*1.1)*.035,sin(T*.8)*.014],
    pages(S){const d=F(),open=d.requests.filter(r=>!r.answered);return[...d.people.map((p,i)=>{const lit=p.last===TODAY;return{key:'p'+p.id+lit,name:p.name,dots:'#fff',say:`${p.name}, ${p.note}`,paint(c,W,H,hot){vista(c,W,H,{n:11+i,sky:[['#2a2a78','#8a5aa8','#ffb08a'],['#1f3a6e','#5a78b0','#f0b8a0'],['#3a2468','#a0588c','#ffc090']][i%3],ridges:['#5a4a88','#403870'],base:.76,stars:1,water:.87,wcol:['#b87a90','#54427e']});
          line_(c,'Praying for',W/2,112,{al:'center',ink:'#f3e6ff',size:42});line_(c,p.name,W/2,262,{al:'center',ink:'#fff',size:150,face:SERIF});set(c,p.note,120,300,W-240,130,{size:58,center:true,ink:'#fff',min:40});if(lit)line_(c,'Prayed for today',W/2,H*.73,{al:'center',ink:'#ffe08a',size:50});else pill(c,'I’ve prayed',W/2,H*.62,{al:'center',hot,tap:()=>DO.prayed(p.id)});},acts:()=>PRAY('Pray with me',1)+open_('prayerlist','The whole list')};}),
      {key:'req'+open.map(r=>r.id).join()+S.req,name:'Requests',say:open.map(r=>r.title).join(', '),paint(c,W,H,hot){paper_(c,W,H,'#fff8ea','#f4e4d2');line_(c,open.length?'Requests':'Every one answered',70,108,{ink:inkD,size:62,face:SERIF});open.forEach((r,i)=>{const y=150+i*132,on=S.req===r.id;c.fillStyle=on?'#ffe08a':'#ffffff';c.beginPath();c.roundRect(56,y,W-112,116,30);c.fill();c.fillStyle='#f2a53a';c.beginPath();c.ellipse(112,y+56,15,26,0,0,7);c.fill();line_(c,r.title,160,y+74,{ink:inkD,size:46,wt:500,w:W-250});hot(56,y,W-112,116,()=>{S.req=on?null:r.id;paint();});});},acts:()=>S.req?act_('answered','God answered this',1,S.req)+PRAY('Pray with me'):PRAY('Pray with me',1)+open_('prayerlist','The whole list')}];}},
  build(){path([[1.6,6],[2,4.2],[1.5,2.9]]);olive(-4.5,.2,1.4);olive(4.7,-.1,1.5);cypress(-5.2,1.6,1.6);cypress(5.4,1.4,1.7);for(let x=-6;x<=6;x+=.34)D(PEBBLE,M(null,x,-.04,-.62+sin(x*2)*.08,0,x*5,0,.22,.13,.18),'#a89c94');reeds(-3.4,-.9,.7,36,-.15);reeds(3.5,-1,.7,36,-.15);mountains(-30,['#55558c','#66609a','#7a70a8'],null,7,6);border(-3.7,2.4,.8,1,26,['lavender','blue']);border(3.9,2.6,.8,.9,26,['lavender','daisy']);},
  draw(S){const d=F(),b=PLACES.prayer.screen.sway();canoe(b[0],-.12+b[1],-2,0,'#8a5238');D(BOX,M(null,b[0],.12+b[1],-2,0,0,0,1.9,.14,.36),'#8a5238',{rim:.4});for(const s of[-1,1])D(BEAK,M(null,b[0]+s*1.85,.12+b[1],-2,0,0,-s*1.2,.34,.7,.34),'#8a5238',{rim:.4});rod(null,[b[0],0,-2.12],[b[0]-b[2]*4,4.95,-2.12],.08,'#6d4526');BALL(null,b[0]-b[2]*4,5,-2.12,.12,.12,.12,'#ffd27a',{em:.7});dot_([b[0],5,-2.1],hex('#ffcf6a'),.6,.9,0);
    for(let i=0;i<14;i++){const x=-6+i*1+sin(T*.2+i)*.3,z=-3.4-(i%5)*1.1,y=-.07+sway(i)*.3;D(DISC,M(null,x,y,z,0,0,0,.14),'#6d4526');flame(x,y+.03,z,1.1);dot_([x,y+.12,z],hex('#ffcf6a'),.5,.5,0);}
    d.people.forEach((p,i)=>{const x=(i-1)*1.35,z=.75+abs(i-1)*.18,lit=p.last===TODAY,sel=S.pg===i,k=S.h?.id===p.id?S.h.k:0,y=.42+(lit?.14:k*.3)+(sel?.05:0);rod(null,[x,0,z],[x,y,z],.045,'#5a4632');lantern(x,y,z,lit||k>0,lit?'#ffe29a':'#ffc66a',1.5);dot_([x,y+.2,z],hex('#ffcf6a'),lit?.85:.12+k*.9,lit?1.1:.4+k,0);tag(x,.24,z+.16,.84,p.name,{size:130,h:.26,bg:lit||sel?'#ffe08a':'#fff6df'});});
    d.requests.slice(0,4).forEach((r,i)=>{if(r.answered)return;const[x,z]=[(i-1.5)*.72,1.75+(i%3?.12:0)],k=S.h?.id===r.id?S.h.k:0,on=S.req===r.id;D(CYL,M(null,x,.02+k*.25,z,0,0,0,.09,.2,.09),on?'#ffe08a':'#fbf1d8',{em:.25});flame(x,.28+k*.25,z,1.2+k*1.4+(on?.5:0));dot_([x,.35+k*.25,z],hex('#ffcf6a'),.3+k*.6+(on?.3:0),.45+k*.8,0);});
    for(const s of S.sky||[]){const a=T-s.t,x=s.x+sin(a*.8)*.25,y=.5+a*a*.12+a*.4,z=s.z-a*.45;if(a<7){D(lathe([[.13,0],[.2,.18],[.17,.34],[.02,.4]],12),M(null,x,y,z,0,0,0,1.3),'#ffb45e',{em:.9,noCast:true});dot_([x,y+.15,z],hex('#ffcf6a'),.8,1.5,0);}}},
  taps(){const S=this.S,d=F();return[...d.people.map((p,i)=>({p:[(i-1)*1.35,.7,.75+abs(i-1)*.18],r:38,id:p.id,...(p.last===TODAY?{tap(){LS.open(i);say_(`You prayed for ${p.name} today.`);}}:{hold:{s:1.5,label:'Praying for '+p.name,done(){DO.prayed(p.id);}},tap(){LS.open(i);say_('Press and hold to pray.');}})})),
    ...d.requests.slice(0,4).flatMap((r,i)=>r.answered?[]:[{p:[(i-1.5)*.72,.22,1.75],r:24,id:r.id,tap(){S.req=r.id;LS.open(d.people.length);paint();},hold:{s:2,label:'Answered · '+r.title,done(){DO.answered(r.id);}}}])];}},

path:{name:'Plans',line:'one day, then the next',hello:'Take the next stone when you’re ready.',start:[1.75,2.2],hour:'day',sky:{top:'#3a7ee0',mid:'#8cc8f6',hor:'#dceefc',k:.8},
  ground:{h:(x,z)=>trailY(z)*clamp(1.35-abs(x)/6,0,1)+(abs(x)>3.5?G.h(x,z):0),c:earth('#66a358','#b4c871',(c,x,z)=>mix3(c,hex('#c4b698'),clamp((trailY(z)-2.4)*.8,0,1)*(1-clamp(abs(x)-2,0,1))))},grass:['#5a944a','#c9dc7c'],hills:['#7aae8c','#98b4b8','#bccbd8'],
  cam:{ty:3.9,dist:13,pitch:.13},drift:{rate:3,cols:['#ffffff','#eaf4ff'],size:.07},cue:'Mark today read and climb',
  avoid:(x,z)=>TRAIL.some(([a,b])=>hyp(x-a,z-b)<.45),
  screen:{p:[0,5.35,-5.4],w:6.1,h:4.3,back:BACK.linen,sway:()=>[0,0,REDUCED?0:sin(T*.8)*.006],pages(){const p=plan();return[{...PG.plan(),enter:()=>openScreen('bible')},{key:'txt'+p.next,name:`John ${p.next+1}`,say:p.peek[p.next]||'',enter:()=>openScreen('bible'),paint(c,W,H,hot){paper_(c,W,H);line_(c,`Day ${p.next+1}`,80,96,{ink:'#8a5a2a',size:40});line_(c,`John ${p.next+1}`,80,182,{ink:inkD,size:80,face:SERIF});set(c,p.peek[p.next]||'Open the passage to read it. Come back and mark it read when you’re done.',80,215,W-160,H*.4,{size:54,ink:inkD,lh:1.4});pill(c,'Read it',76,H-176,{hot,tap:()=>openScreen('bible')});},acts:()=>open_('bible','Read it',1)+act_('read','Mark read')}];}},
  extra(){return plan().behind?'<div class="kinds"><button class="btn" data-do="caught">I’ve caught up</button></div>':'';},
  build(){path([[1.4,6],[.8,4],[TRAIL[0][0],TRAIL[0][1]]]);for(let i=0;i<40;i++){const s=i%2?1:-1,z=rnd(-8,2.4),x=s*rnd(z<-3?3.9:2.5,7);pine(x,z,rnd(.75,1.45),PLACES.path.ground.h(x,z)-.05);}
    for(let i=0;i<30;i++){const x=rnd(-4,4),z=rnd(-6,2);if(PLACES.path.avoid(x,z))continue;rock(x,z,rnd(.08,.22),PLACES.path.ground.h(x,z)-.05,'#c4c0b8');}
    for(const s of[-1,1]){const x=s*3.55,y=PLACES.path.ground.h(x,-5.4)-.2;for(let i=0;i<11;i++)D(PEBBLE,M(null,x+rnd(-.06,.06),y+i*.62,-5.45,0,i*1.7,0,.52-i*.012,.4,.46),tint('#c9c2b6',rnd(.9,1.06)),{rim:.3});}rod(null,[-3.6,7.85,-5.45],[3.6,7.85,-5.45],.1,'#8a5a36');
    mountains(-26,['#6484bc','#7a96c8','#5672a6'],'#ffffff',7,14);border(-2.7,2.9,.9,.9,28,['daisy','blue','gold']);border(3.1,2.7,.8,.9,28,['daisy','blue','tulip']);},
  draw(S){const p=plan(),g=PLACES.path.ground.h;
    TRAIL.forEach(([x,z],i)=>{const done=p.done.includes(i),now=i===p.next,y=g(x,z),lit=S.litT&&S.lit===i&&T-S.litT<1?sin((T-S.litT)*PI)*.18:0;D(PEBBLE,M(null,x,y+.08+lit,z,0,i*2,0,.42,.13,.32),done?'#f7c257':now?'#fff6df':'#d0c8ba',{em:done?.35:now?.5:0,rim:.5});
      if(done){for(let q=0;q<5;q++)D(PETAL,M(M(null,x,y+.23+lit,z,0,q/5*TAU,0),0,0,0,-.3,0,0,.09,.09,.13),['#ff8fb3','#ffffff','#ffd23c'][i%3],{em:.3});BALL(null,x,y+.26+lit,z,.035,.035,.035,'#fff2a8',{em:.5});}
      if(now){dot_([x,y+.45,z],hex('#fff1b0'),.5+.2*sin(T*3),1,0);lantern(x-.5,y+.02,z,true,'#ffd27a',1.2);rod(null,[x+.5,y,z-.1],[x+.5,y+1,z-.1],.03,'#6d4526');D(BOX,M(null,x+.76,y+.86,z-.1,0,REDUCED?0:sin(T*3)*.3,0,.24,.14,.008),'#8d6fb0',{em:.4});}});
    sheep(-2.5,1.7,1.4,true);butterfly(2,1.5,1,2,'#ffd27a');},
  taps(){const p=plan(),g=PLACES.path.ground.h;return TRAIL.map(([x,z],i)=>({p:[x,g(x,z)+.2,z],r:24,tap(){if(i===p.next)return DO.read();beep(500+i*30,.2);burst([x,g(x,z)+.3,z],['#ffffff'],6,{v:.4});UI.toast(i<p.next?`Day ${i+1} · John ${i+1} · read`:`Day ${i+1} · John ${i+1}`);}}));}},

stones:{name:'Remembrance',line:'what God has done',hello:'These stones remember, so you don’t have to.',start:[1.9,2.5],hour:'day',sky:{top:'#7482d0',mid:'#f8c49c',hor:'#ffe2a8',k:.8},
  ground:{h:(x,z)=>abs(z+.55)<.8&&abs(x)<14?-.32:G.h(x,z),c:earth('#6aa250','#a6be62',(c,x,z)=>abs(z+.55)<1.05?mix3(c,hex('#e2c598'),.85):paved(0,1.4,2.4,1,'#d6bc92')(c,x,z))},grass:['#66943f','#dcd074'],hills:['#a6946a','#b49486','#c4a6b0'],
  water:{level:-.1,pools:[-9,-6,-3,0,3,6,9].map(x=>[x,-.1,-.55,2.4,.78])},cam:{ty:2.2,dist:11.9,pitch:.21},drift:{rate:6,cols:['#ffd58a','#ffb45e'],size:.06,rise:true,k:0},cue:'Tap a small stone to raise its story',
  avoid:(x,z)=>abs(z+.55)<1.1||hyp(x/2.5,(z-1.4)/1.1)<1||hyp(x/2.8,(z+2.2)/.9)<1,
  screen:{p:[0,2.3,-2.05],w:3.9,h:3.35,dz:.09,back:BACK.slab,round:60,pages(){return F().stones.slice(0,6).map(s=>({key:s.id+s.rejoiced,name:s.title,dots:'#4a4038',say:`${s.title}. ${s.story}`,enter:()=>openScreen('remembrance'),paint(c,W,H,hot){paper_(c,W,H,'#ded3c1','#c2b39c');for(let i=0;i<260;i++){c.fillStyle=i%2?'rgba(90,70,50,.08)':'rgba(255,255,255,.16)';c.beginPath();c.arc(fr(i)*W,fr(i*5)*H,2+fr(i*3)*9,0,7);c.fill();}
        c.shadowColor='rgba(255,250,235,.9)';c.shadowOffsetY=3;const y=set(c,s.title,80,84,W-160,H*.28,{size:88,wt:600,ink:'#3f3226',lh:1.1});c.fillStyle='rgba(63,50,38,.35)';c.fillRect(82,y+16,150,5);set(c,s.story,80,y+42,W-160,H*.42,{size:56,ink:'#4a3b2d',lh:1.38});c.shadowColor='transparent';c.shadowOffsetY=0;pill(c,s.rejoiced?'Rejoicing':'Rejoice',76,H-186,{hot,tap:()=>DO.rejoice(),bg:s.rejoiced?'#ffd15c':'#fff6df'});},
        acts:()=>act_('rejoice',s.rejoiced?'Rejoicing':'Rejoice',1)+app_('celebrate this one again','Celebrate again')+open_('remembrance','The wall')}));}},
  extra:()=>`<div class="kinds">${app_('write a testimony','Write a story')}${app_('speak a testimony','Speak a story')}</div>`,
  build(){path([[1.8,6],[2.4,4],[1.8,2.6]]);for(let i=0;i<60;i++)rock(rnd(-8,8),-.55+(i%2?1:-1)*rnd(.8,1.05),rnd(.07,.2),-.08);for(let i=0;i<4;i++)D(PEBBLE,M(null,-.1+(i%2)*.3,-.12,-1.1+i*.4,0,i,0,.28,.12,.2),'#cdc0ac');reeds(-3.3,-1.4,.8,40);reeds(3.6,.35,.8,40);tree('acacia',-4.4,-4.2,1.5);tree('acacia',4.6,-4.4,1.6);olive(-4.7,1,1.2);olive(4.9,1.3,1.3);
    mountains(-30,['#9a7a98','#ac8a9c','#8a709a'],null,7,6);border(-3.3,2.4,.9,1,30,['gold','daisy','tulip']);border(3.6,2.8,.8,1,30,['gold','daisy','tulip']);border(-2.9,-2,.6,.4,16,['gold','daisy']);border(2.9,-2,.6,.4,16,['daisy','tulip']);},
  draw(S){const d=F(),n=min(6,d.stones.length);d.stones.slice(0,6).forEach((s,i)=>{const x=(i-(n-1)/2)*.95,z=1.25+(i%2)*.18,sel=(S.pg||0)===i,l=S.pop&&S.popI===i&&T-S.pop<.6?sin((T-S.pop)/.6*PI)*.4:0;D(PEBBLE,M(null,x,.05,z,0,i*3,0,.36,.1,.3),'#b5a998',{rim:.3});D(PEBBLE,M(null,x,.36+l,z,0,i*1.3,0,.28,.34,.22),['#f6eee2','#e2dacf','#eee4d4'][i%3],{rim:sel?.9:.45,em:sel?.25:0});if(sel||s.rejoiced)dot_([x,.45+l,z+.15],hex('#ffd58a'),sel?.55:.3,.9,0);if(s.rejoiced&&pass==='main'&&Math.random()<.05)burst([x,.8,z],['#ffd23c','#ff8fb3'],3,{v:.3});});
    littleBird(2.6,.05,1.5,-.6,'#ff8f6a');littleBird(-1.5,4.1,-2.1,.5,'#8fb4ff');butterfly(-1.4,.7,2,1,'#ffd27a');if(env.night<.7)for(let i=0;i<6;i++){const t=T*.4+i*1.7,x=((t*1.3+i*2.3)%18)-9,y=4.6+sin(t*2+i)*.3+i*.2,f=sin(T*8+i)*.6;for(const s of[-1,1])D(LEAF,M(null,x+s*.16,y,-6-i*.4,0,0,s*f,.06,.02,.2),'#fff4e8',{em:.5,noCast:true});}},
  taps(){const S=this.S,n=min(6,F().stones.length);return F().stones.slice(0,6).map((s,i)=>({p:[(i-(n-1)/2)*.95,.4,1.3],r:34,tap(){S.pop=T;S.popI=i;LS.open(i);beep(392+i*60,.5);burst([(i-(n-1)/2)*.95,.8,1.3],['#ffd58a','#fff1c0'],16,{g:-1,v:.5});}}));}},

chapel:{name:'Sermon',line:'hear it, keep it',hello:'Pull the bell when church begins.',start:[1.35,2.8],hour:'day',sky:{mid:'#b4c6f4',hor:'#ffe6cc',k:.45},
  ground:ground_('#e0ca9f',0,.6,2.2,2.2),grass:['#679a50','#c4d87a'],hills:['#94b886','#98acb0','#b8bed2'],
  cam:{ty:3.35,dist:14.2,pitch:.12},drift:{rate:4,cols:['#c9b0ff','#ffd27a','#8fd0ff'],size:.06,k:2},cue:'Pull the bell rope down · swipe the window',
  avoid:(x,z)=>hyp(x/3.2,(z+1.4)/1.8)<1,
  screen:{p:[0,3.05,-1.28],w:3.9,h:3.35,back:BACK.glass,round:20,em:1,
    shape(c,W,H){c.moveTo(0,H);c.lineTo(0,H*.26);c.quadraticCurveTo(W*.06,0,W/2,0);c.quadraticCurveTo(W*.94,0,W,H*.26);c.lineTo(W,H);c.closePath();},
    pages(){return F().sermons.map((s,i)=>({key:s.id,name:s.title,dots:inkD,say:`${s.title}. ${s.speaker}. ${s.points.join('. ')}`,enter:()=>toastApp('opens “'+s.title+'”'),paint(c,W,H){const pal=[['#5a4fc0','#8f7be0','#e8a23a','#d2587a','#3f8fc4'],['#c4573a','#e89a3a','#f0c95a','#7a5ac0','#4a9a78'],['#2f7fa8','#55b4c0','#8fd0a0','#e8b84a','#6a6ad0']][i%3];const nx=9,ny=8,p=(a,b)=>[(a+(a%nx&&b%ny?fr(a*7+b*13+i)*.7-.35:0))*W/nx,(b+(a%nx&&b%ny?fr(a*3+b*17+i)*.7-.35:0))*H/ny];c.lineJoin='round';
        for(let a=0;a<nx;a++)for(let b=0;b<ny;b++){const q=[p(a,b),p(a+1,b),p(a+1,b+1),p(a,b+1)];for(const t of[[0,1,2],[0,2,3]]){c.beginPath();t.forEach((k,j)=>j?c.lineTo(...q[k]):c.moveTo(...q[k]));c.closePath();c.fillStyle=pal[Math.floor(fr(a*5+b*11+t[1]+i)*5)];c.fill();c.strokeStyle='#33233c';c.lineWidth=7;c.stroke();}}
        c.fillStyle='#fffaf0';c.strokeStyle='#33233c';c.lineWidth=12;c.beginPath();c.moveTo(112,H-70);c.lineTo(112,H*.3);c.quadraticCurveTo(150,90,W/2,90);c.quadraticCurveTo(W-150,90,W-112,H*.3);c.lineTo(W-112,H-70);c.closePath();c.fill();c.stroke();
        line_(c,s.speaker,W/2,196,{al:'center',ink:'#8a5a2a',size:42});line_(c,s.title,W/2,290,{al:'center',ink:inkD,size:86,face:SERIF,w:W-300});s.points.forEach((t,k)=>{const y=H*.44+k*H*.125;c.fillStyle=pal[k];c.beginPath();c.arc(184,y+18,14,0,7);c.fill();set(c,t,224,y-14,W-370,96,{size:48,face:PLAIN,wt:500,ink:inkD,min:36,lh:1.15});});},
        acts:()=>open_('sermon','Record a sermon',1)+app_('opens “'+s.title+'”','Open the notes')}));}},
  build(){path([[1.3,6.4],[.6,4],[0,2],[0,.2]],.6);olive(-4.5,-.8,1.3);olive(4.7,-.6,1.3);cypress(-3.9,-2.6,2.4);cypress(4,-2.6,2.5);cypress(-5.2,-4,2);cypress(5.4,-4,2.1);stoneWall(-7,-3.1,-2);stoneWall(3.1,7,-2);mountains(-34,['#9aa6cc','#aab6d8'],'#ffffff',6,8);
    D(BOX,M(null,0,2.55,-2.2,0,0,0,2.55,2.55,.85),'#fffaf0',{rim:.2});for(let i=0;i<13;i++)D(BOX,M(null,0,5.1+i*.13,-1.4,0,0,0,2.45-i*.19,.07,.05),'#fffaf0');for(const s of[-1,1])D(BOX,M(null,s*1.42,5.98,-2.1,0,0,-s*.6,1.78,.08,1.05),'#a45a4c',{gloss:.3});
    for(const s of[-1,1]){D(BOX,M(null,s*2.45,1.4,-1.28,0,0,0,.2,1.4,.14),'#efe4cd');D(CYL,M(null,s*2.5,2.8,-1.28,0,0,0,.2,.5,.2),'#d9c9a8');}
    D(BOX,M(null,0,7,-2.3,0,0,0,.55,.7,.5),'#fffaf0');D(BOX,M(null,0,7.05,-1.79,0,0,0,.36,.45,.01),'#4a3a42');D(BEAK,M(null,0,7.65,-2.3,0,PI/4,0,.92,1.15,.92),'#a45a4c');cross_(0,8.6,-2.3,.8,'#d9a441');
    D(BOX,M(null,0,.52,-1.32,0,0,0,.42,.55,.03),'#7a4e2c');D(ARC,M(null,0,1.05,-1.3,0,0,0,.46,.3,.2),'#d9c9a8');for(let i=0;i<3;i++)D(BOX,M(null,0,.03,-1+i*.24,0,0,0,.65+i*.14,.04-i*.01,.12),'#dccfb6');border(-3.2,2.4,1,1.2,36,['lavender','daisy','blue','tulip']);border(3.4,2.2,1,1.2,36,['tulip','daisy','gold']);},
  draw(){const dt=1/90;bellS.v+=(-bellS.a*22-bellS.v*1.4)*dt;bellS.a+=bellS.v*dt;const bm=M(null,0,7.45,-1.7,0,0,bellS.a);D(BELL,M(bm,0,-.66,0,0,0,0,1.2),'#e0ab48',{gloss:1,em:.12});BALL(bm,0,-.68,bellS.v*.02,.07,.07,.07,'#8a6a2a');
    const px=2.25,low=1.15-bellS.pull*.55;rod(null,[.5,7.1,-1.6],[2.3,5,-1],.022,'#d9b468');rod(null,[2.3,5,-1],[px,low,-.75],.026,'#d9b468');D(PUFF,M(null,px,low-.08,-.75,0,0,0,.13,.22,.13),'#c4483c',{rim:.6});dot_([px,low-.06,-.7],hex('#ffd27a'),.35+.2*sin(T*3),.7,0);
    const g=[['#8f7be0','#e8a23a'],['#e89a3a','#d2587a'],['#55b4c0','#8fd0a0']][LS.at('chapel')%3];for(let i=0;i<5;i++)dot_([-1.6+i*.8,.12,.4+(i%2)*.7],hex(g[i%2]),.2,1.8,0);
    person(null,-2.2,1,{ry:.6,dress:'#2f4a6f',band:'#f4ead8',hat:'#3a2a22'});person(null,-1.75,1.6,{ry:.5,dress:'#4f8fd8',s:.6});person(null,2.7,1.5,{ry:-.7,dress:'#e0655f',wrap:'#f2bc55',s:.9});butterfly(-1,.8,2.4,3,'#ffffff');},
  taps(){return[{p:[2.25,1.1,-.75],r:42,pull:{done(){DO.ring();}},tap(){say_('Pull the rope down.');}},{p:[0,7.1,-1.62],r:34,tap(){bellS.v+=3.5;[523,392].forEach((f,i)=>beep(f,1.1,.07,i*.3));}}];}}
};
function littleBird(x,y,z,ry,col){const m=M(null,x,y+(REDUCED?0:abs(sin(T*4+x))*.03),z,0,ry,0);BALL(m,0,.09,0,.085,.085,.11,col,{rim:.5});BALL(m,0,.18,.07,.065,.065,.065,col,{rim:.5});D(BEAK,M(m,0,.175,.13,PI/2,0,0,.022,.06,.022),'#f2a33a');for(const s of[-1,1])BALL(m,s*.035,.2,.125,.012,.014,.01,'#17101a',{rim:0});}
for(const k in PLACES)PLACES[k].S={};
const ORDER=Object.keys(PLACES);
