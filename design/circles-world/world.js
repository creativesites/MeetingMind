'use strict';
/* One island per circle. The seven stations sit in the same spots on every island, so a person learns the
   layout once; what stands on each spot belongs to the kind of circle. build() is scenery baked once,
   draw() is everything that moves or answers to what people have done. */
const AT={home:[0,.7],board:[-3.3,-2.1],chat:[0,-2.5],events:[3.3,-2.1],relay:[3.4,1.8],shelf:[-3.4,1.8],people:[0,3.5]};

const isleH=(x,z)=>{const r=hyp(x,z*1.04)+sin(Math.atan2(z,x)*5)*.22;return r<6?0:-1.6*ease(clamp((r-6)/1.4,0,1));};
const soil=(a,b)=>(x,z)=>{const r=hyp(x,z*1.04)+sin(Math.atan2(z,x)*5)*.22;if(r>5.85)return mix3(hex('#efdca4'),hex('#b98f62'),clamp((r-6.5)*1.4,0,1));
  const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);return mix3(hex(a),hex(b),n).map(v=>v*(1+sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9)*.035));};
const nearSpot=(x,z,r)=>ORDER.some(id=>hyp(x-AT[id][0],z-AT[id][1])<r);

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
const CARDC={question:'#fff4c9',win:'#dff0cf',announce:'#dcebff',prayer:'#f6e2ff',task:'#fff4c9',decision:'#dff0cf',blocker:'#ffd9cf'};
const short=(s,n)=>s.length>n?s.slice(0,n-1)+'…':s;

/* ---------- the board station: the circle's posts as things you can see ---------- */
const HANG=[[-.85,1.45,.8],[.05,1.2,1],[.9,1.6,.75],[-.4,2,1.05],[.5,2.15,.95],[-1.25,2.1,.6],[1.3,2.25,.5],[0,2.55,1]];
function hangingTree(c,S,x,z){ // question tree and prayer tree
  c.posts.slice(-8).forEach((p,i)=>{const[dx,y,dz]=HANG[i],s=sw(i)*2,px=x+dx+s,py=y+(S.drop===p.id?max(0,1-(T-S.dropT)*1.6)*1.6:0),pz=z+dz+.35;
    rod(null,[x+dx,y+.55,z+dz],[px,py+.13,pz],.007,'#3a2a1a');
    if(c.kind==='faith'){D(CYL,M(null,px,py-.14,pz,0,0,0,.12,.05,.12),'#c7792e');D(PUFF,M(null,px,py,pz,0,0,0,.14,.18,.14),'#fff1d0',{alpha:.45});flame(px,py-.1,pz,p.done?1.6:1.15,i);}
    else{const col=p.done?'#ffd15c':p.unread?'#ff8f6b':'#8fd0ff';D(PUFF,M(null,px,py,pz,0,0,0,.23,.27,.23),col,{em:p.done?.95:.55,gloss:.4});for(const k of[-.26,.26])D(DISC,M(null,px,py+k,pz,0,0,0,.12),'#3a3f55');rod(null,[px,py-.27,pz],[px+s,py-.46,pz],.014,col);}
    if(p.unread)D(DOT,M(null,px,py+.34+abs(sin(T*3+i))*.07,pz,0,0,0,.06),'#ff5a45',{em:1});});}
function taskWall(c,S,x,z){const cols=[['Needs us',p=>!p.done&&!p.mine],['Mine',p=>!p.done&&p.mine],['Done',p=>p.done]];
  cols.forEach(([t,f],i)=>{const cx=x+(i-1)*.72;board(null,cx,2.02,z+.04,.66,.24,[[t,120,'#fff']],{bg:'#2f5573',ink:'#fff'});
    c.posts.filter(f).slice(-3).forEach((p,j)=>board(null,cx,1.62-j*.44+(S.drop===p.id?max(0,1-(T-S.dropT)*1.6):0),z+.05,.62,.38,[[p.who,100],[short(p.text,18),64]],{bg:CARDC[p.type]||'#fff4d8',rz:sw(i+j)*.4}));});}
function memoryLine(c,S,x,z){const a=[x-1.35,1.75,z],b=[x+1.35,1.75,z];let prev=a;for(let i=1;i<=8;i++){const k=i/8,q=[lerp(a[0],b[0],k),1.75-sin(k*PI)*.22,z];rod(null,prev,q,.012,'#70492c');prev=q;}
  c.posts.slice(-4).forEach((p,i)=>{const k=(i+.5)/4,px=lerp(a[0],b[0],k),py=1.75-sin(k*PI)*.22-.34+(S.drop===p.id?max(0,1-(T-S.dropT)*1.6):0);
    board(null,px,py,z,.58,.62,[[p.who,90],[short(p.text,14),62],[p.done?'♥':'',80,'#d6455a']],{bg:'#fffdf6',rz:sw(i)*2.4,edge:'#fffdf6'});D(BOX,M(null,px,py+.34,z+.02,0,0,0,.03,.07,.02),'#b5562f');});}

/* ---------- stations: scenery per kind ---------- */
const BUILD={
 board(k,x,z){if(k==='work'){for(const s of[-1.2,1.2])rod(null,[x+s,0,z],[x+s,2.3,z],.07,'#70492c');D(BOX,M(null,x,1.25,z-.04,0,0,0,1.2,1.02,.04),'#d9c49a');D(BOX,M(null,x,2.34,z,0,0,0,1.32,.07,.14),'#2f5573');}
   else if(k==='general'){for(const s of[-1.4,1.4]){rod(null,[x+s,0,z],[x+s,1.85,z],.08,'#70492c');BALL(null,x+s,1.9,z,.11,.11,.11,'#d9a441',{gloss:.8});}border(x,z+.5,1.3,.35,20,['daisy','tulip','blue']);}
   else{tree(k==='faith'?'acacia':'oak',x,z-.2,1.12);for(let i=0;i<9;i++){const a=i/9*TAU;rock(x+cos(a)*.85,z+sin(a)*.7,.1);}}},
 chat(k,x,z){if(k==='faith'){for(let i=0;i<9;i++){const a=i/9*TAU;rock(x+cos(a)*.42,z+sin(a)*.42,.11);}for(const a of[.2,1.3,2.5,3.9,5.4])D(CYL,M(null,x+cos(a)*1.35-.3,.14,z+sin(a)*1.1,0,0,-PI/2,.14,.6,.14),'#8b6a4e',{rim:.3});return;}
   if(k==='general'){D(BOX,M(null,x,.55,z,0,0,0,1.25,.05,.45),'#c08a58',{gloss:.2});D(BOX,M(null,x,.585,z,0,0,0,1.2,.008,.2),'#e0655f');for(const s of[-1,1]){rod(null,[x+s*1,0,z],[x+s*1,.55,z],.07,'#70492c');D(BOX,M(null,x,.3,z+s*.75,0,0,0,1.15,.045,.14),'#a9794c');}return;}
   if(k==='work'){D(BOX,M(null,x,.03,z,0,0,0,1.6,.04,1.15),'#c9a06a',{rim:.1});for(let i=-7;i<=7;i++)D(BOX,M(null,x+i*.21,.075,z,0,0,0,.006,.004,1.15),'#8a6238',{noCast:true});for(const[a,b]of[[-1,-1],[1,-1]])rod(null,[x+a*1.5,0,z+b*1.05],[x+a*1.5,1.9,z+b*1.05],.05,'#70492c');D(BOX,M(null,x,1.95,z-1.05,.25,0,0,1.65,.04,.45),'#2f5573');}
   D(CYL,M(null,x,0,z,0,0,0,.12,.55,.12),'#6e4a33');D(CYL,M(null,x,.55,z,0,0,0,.85,.08,.85),k==='work'?'#e8dcc4':'#cfc6b4',{gloss:.25});
   if(k==='learning'){for(let i=0;i<6;i++){const a=i/6*TAU+.5;D(CYL,M(null,x+cos(a)*1.25,0,z+sin(a)*1.05,0,0,0,.2,.32,.2),'#bfb6a4');}
     for(let i=0;i<4;i++){const a=i/4*TAU+.3;D(BOX,M(null,x+cos(a)*.48,.66,z+sin(a)*.48,0,-a,0,.17,.025,.12),['#2f8f6b','#3d6fd0','#b5562f','#c99a2f'][i],{gloss:.3});D(BOX,M(null,x+cos(a)*.48,.69,z+sin(a)*.48,0,-a,0,.15,.008,.1),'#fbf6ec',{em:.15});}}
   else for(let i=0;i<3;i++){const a=i*2.1;D(CYL,M(null,x+cos(a)*.45,.63,z+sin(a)*.45,0,0,0,.07,.13,.07),'#ffffff');}},
 events(k,x,z){const m=M(null,x,0,z-.2,0,-.3,0);
   if(k==='learning'){D(BOX,M(m,0,1.1,0,0,0,0,.6,1.1,.5),'#d9a47c',{rim:.2});D(BOX,M(m,0,2.27,0,0,0,0,.7,.08,.6),'#f4ead8');D(BEAK,M(m,0,2.35,0,0,PI/4,0,.9,1,.8),'#3f6f8f',{gloss:.5});D(BOX,M(m,0,.45,.51,0,0,0,.24,.45,.02),'#4a2f20');}
   else if(k==='faith'){D(BOX,M(m,0,.75,0,0,0,0,.95,.75,.65),'#efe3cc',{rim:.2});for(const s of[-1,1])D(BOX,M(m,s*.52,1.72,0,0,0,-s*.62,.68,.05,.74),'#8a4b3a');D(BOX,M(m,0,1.62,.62,0,0,0,.45,.3,.02),'#efe3cc');D(BOX,M(m,0,2.2,.3,0,0,0,.24,.34,.24),'#efe3cc');D(BEAK,M(m,0,2.52,.3,0,PI/4,0,.42,.55,.42),'#8a4b3a');D(BOX,M(m,0,3.2,.3,0,0,0,.025,.2,.025),'#d9a441',{gloss:1});D(BOX,M(m,0,3.24,.3,0,0,0,.11,.025,.025),'#d9a441',{gloss:1});D(BOX,M(m,0,.45,.66,0,0,0,.24,.45,.02),'#6d4526');for(const s of[-1,1])D(ARC,M(m,s*.6,.8,.66,0,0,0,.17,.3,.1),'#ffd98a',{em:.9});}
   else if(k==='work'){for(let i=0;i<5;i++)D(CYL,M(m,0,i*.5,0,0,0,0,.55-i*.06,.5,.55-i*.06),i%2?'#e0655f':'#f7f4ea',{gloss:.3});D(CYL,M(m,0,2.5,0,0,0,0,.42,.07,.42),'#3a3f55');D(BEAK,M(m,0,2.95,0,0,0,0,.4,.4,.4),'#3a3f55');rock(x-.6,z+.3,.3);rock(x+.55,z+.1,.24);}
   else{for(const[a,b]of[[-1,-1],[1,-1],[-1,1],[1,1]])rod(m,[a*.85,0,b*.65],[a*.85,1.6,b*.65],.06,'#f7f1e2');D(BEAK,M(m,0,1.58,0,0,PI/4,0,1.55,.75,1.25),'#e0655f',{rim:.4});D(CYL,M(m,0,0,0,0,0,0,.3,.5,.3),'#c08a58');D(CYL,M(m,0,.5,0,0,0,0,.34,.06,.34),'#fffdf6');D(PUFF,M(m,0,.66,0,0,0,0,.2,.14,.2),'#ffb3c8');}},
 relay(){},
 shelf(k,x,z){const m=M(null,x,0,z,0,.45,0);
   if(k==='general'){rod(m,[0,0,0],[0,.9,0],.08,'#70492c');D(BOX,M(m,0,1.15,0,0,0,0,.45,.26,.3),'#e0453f',{gloss:.6});D(CYL,M(m,-.45,1.4,0,0,0,-PI/2,.3,.9,.3),'#e0453f',{gloss:.6});D(BOX,M(m,0,1.22,.31,0,0,0,.22,.03,.01),'#24140f');D(BOX,M(m,.52,1.5,0,0,0,0,.03,.25,.02),'#ffd15c');D(BOX,M(m,.64,1.68,0,0,0,0,.13,.08,.015),'#ffd15c');border(x,z+.55,.8,.3,16,['tulip','daisy','lavender']);return;}
   D(BOX,M(m,0,.95,-.2,0,0,0,.92,.95,.04),'#5d3d27');for(const s of[-1,1])D(BOX,M(m,s*.92,.95,0,0,0,0,.05,.98,.22),'#7a5230',{gloss:.2});for(const y of[.12,.7,1.28,1.88])D(BOX,M(m,0,y,0,0,0,0,.92,.035,.22),'#8a5a36');
   for(const s of[-1,1])D(BOX,M(m,s*.5,2.2,0,0,0,-s*.42,.62,.045,.4),k==='faith'?'#8a4b3a':k==='work'?'#2f5573':'#b5562f');},
 people(k,x,z){for(let i=0;i<22;i++){const a=i/21*PI;D(PEBBLE,M(null,x+cos(a)*2.3,.02,z-.35+sin(a)*.8,0,-a,0,.17,.035,.14),LOOK[k].path,{noCast:true});}},
 home(k,x,z){for(let r=0;r<4;r++)for(let i=0,n=r?r*8:1;i<n;i++){const a=i/n*TAU+r,d=r*.4;D(PEBBLE,M(null,x+cos(a)*d,.012,z+sin(a)*d,0,a,0,.19,.03,.17),tint(LOOK[k].path,rnd(.9,1.06)),{noCast:true,rim:.05});}
   if(k==='general'){const m=M(null,x-1.55,0,z-.25,0,.5,0);D(BOX,M(m,0,.12,0,0,0,0,.6,.05,.3),'#a9794c');for(let i=0;i<3;i++)D(BOX,M(m,0,.55+i*.14,-.27,-.12,0,0,.6,.05,.025),'#f7f1e2');}}};

/* ---------- stations: what changes ---------- */
const DRAW={
 board(c,S){const[x,z]=AT.board;if(c.kind==='work')taskWall(c,S,x,z);else if(c.kind==='general')memoryLine(c,S,x,z);else{hangingTree(c,S,x,z);if(c.kind==='learning')owl(x+1.05,.05,z+.55,-.3);}},
 chat(c,S){const[x,z]=AT.chat,others=c.members.slice(1,6),fire=c.kind==='faith';
   if(fire)for(let k=0;k<3;k++){const f=1+sin(T*9+k*2)*.16;D(BEAK,M(null,x+(k-1)*.12,.08,z,0,0,sin(T*7+k)*.12,.18,.65*f,.18),['#ff8a3c','#ffc23e','#ff6a3c'][k],{em:1,noCast:true});}
   const seats=[[-1.45,.05,1.25],[-.8,-.95,.5],[0,-1.15,0],[.8,-.95,-.5],[1.45,.05,-1.25]];
   others.forEach((m,i)=>{const[dx,dz,ry]=seats[i];person(null,x+dx,z+dz,{s:.68,ry,dress:m.dress,skin:m.skin,y:-.08});});
   const last=c.chat[c.chat.length-1];if(last&&S.focus==='chat')board(null,x,2.15,z-.9,2.3,.6,[[last[0],76,'#2a6c39'],[short(last[1],34),70]],{bg:'#fffdf6'});},
 events(c,S){const[x,z]=AT.events,e=c.events[0];
   if(c.kind==='work'&&!REDUCED){const a=T*.9;BALL(null,x,2.72,z-.2,.23,.23,.23,'#ffe9a0',{em:1});for(const s of[-1,1])D(BOX,M(null,x+cos(a)*s*.9,2.72,z-.2+sin(a)*s*.9,0,-a,0,.8,.05,.07),'#fff3c0',{em:1,alpha:.3,noCast:true});}
   if(!e){board(null,x,1.2,z+.75,1.3,.45,[['Nothing planned',80]]);return;}
   board(null,x,c.kind==='general'?2.55:1.45,z+.55,1.45,.62,[[e.when,96,'#b5562f'],[short(e.title,22),66]],{bg:'#fffaf0',ry:-.25});
   e.going.slice(0,4).forEach((n,i)=>{const m=c.members.find(p=>p.n===n);if(m)person(null,x-1.05+i*.55,z+1.1-(i%2)*.15,{s:.55,dress:m.dress,skin:m.skin,ry:-.2,wave:n==='You'});});
   e.bring.forEach(([,who],i)=>{if(!who)return;const bx=x-.6+i*.5;D(BOX,M(null,bx,.14,z+1.55,0,i,0,.16,.14,.16),['#e0655f','#f2c94c','#4f9fd8'][i%3],{gloss:.4});D(BOX,M(null,bx,.29,z+1.55,0,i,0,.17,.012,.03),'#fffdf6');});},
 relay(c,S){const[x,z]=AT.relay,n=c.slots.length;
   c.slots.forEach(([label,who],i)=>{const a=i/n*TAU-PI/2,px=x+cos(a)*1.05,pz=z+sin(a)*.85;
     if(c.kind==='learning')lamp(px,pz,!!who);
     else if(c.kind==='faith'){D(CYL,M(null,px,0,pz,0,0,0,.17,.35,.17),'#bfb6a4');candle(px,.35,pz,!!who,i);}
     else if(c.kind==='work'){rod(null,[px,0,pz],[px,.95,pz],.025,'#70492c');D(BOX,M(null,px+.17,who?.82:.25,pz,0,sw(i)*4,0,.17,.11,.008),who?(who==='You'?'#ffd15c':'#7fce8f'):'#c9c3b5',{em:.25});}
     else{D(CYL,M(null,px,0,pz,0,0,0,.17,.26,.17),'#c46a43');if(who){rod(null,[px,.26,pz],[px,.55,pz],.015,'#4f9140');BALL(null,px,.62,pz,.11,.09,.11,who==='You'?'#ffd15c':'#ff8fb3',{em:.3});}else D(PEBBLE,M(null,px,.27,pz,0,0,0,.14,.04,.14),'#7a5238');}});
   const got=c.slots.filter(s=>s[1]).length;if(S.focus==='relay')board(null,x,1.75,z-.2,1.05,.4,[[`${got} of ${n} taken`,92]],{bg:'#fff4d8'});},
 shelf(c,S){const[x,z]=AT.shelf;if(c.kind==='general'){c.shelf.slice(0,3).forEach((s,i)=>D(BOX,M(null,x-.3+i*.22,1.55+sw(i)*.6+i*.08,z+.2,0,.45,(i-1)*.2,.17,.11,.012),'#fffdf6',{em:.35}));return;}
   const m=M(null,x,0,z,0,.45,0),cols=['#2f8f6b','#3d6fd0','#b5562f','#7b3a50','#c99a2f','#6a5aa8'];
   for(let r=0;r<3;r++){let bx=-.82,i=0;while(bx<.8){const w=.045+((i*7+r*3)%4)*.012,h=.17+((i*5+r)%5)*.022,mine=r===1&&i<c.shelf.length;D(BOX,M(m,bx+w,.155+r*.58+h,.03,0,0,0,w,h,.13),cols[(i*3+r*2)%6],{gloss:.35,em:mine?.55+.25*sin(T*3+i):0});bx+=w*2+.014;i++;}}},
 people(c,S){const[x,z]=AT.people,ms=c.members.slice(1,8);
   ms.forEach((m,i)=>{const k=ms.length>1?i/(ms.length-1):.5,a=lerp(PI*.86,PI*.14,k),px=x+cos(a)*2.3,pz=z-.35+sin(a)*.8-.1;person(null,px,pz,{s:.72,dress:m.dress,skin:m.skin,wave:S.waved===m.n,hat:m.role==='Owner'?'#ffd15c':undefined});
     if(S.focus==='people')board(null,px,1.55+(i%2)*.3,pz,.62,.26,[[m.n,124]],{bg:'#fffdf6'});});},
 home(c,S){const[x,z]=AT.home,total=newsTotal(c);
   // the lantern post by the path: one small flag for each thing waiting
   rod(null,[x+1.35,0,z-.2],[x+1.35,1.7,z-.2],.05,'#70492c');for(let i=0;i<min(total,6);i++)D(BOX,M(null,x+1.53,1.6-i*.2,z-.2,0,sw(i)*5,0,.17,.075,.008),['#ff6f61','#ffd15c','#7fce8f','#4f9fd8','#c9b0ff','#ff8fc4'][i],{em:.35});
   butterfly(x-2,1.2,z,0,'#ffb13c');butterfly(x+2,1.5,z-1,1,'#8fb4ff');}};

/* One island's definition, built from its circle the first time it is seen. */
const PLACES={};
function place(id){const c=circle(id);if(PLACES[id])return PLACES[id];const look=LOOK[c.kind];
  return PLACES[id]={ground:{h:isleH,c:soil(...look.land)},grass:look.grass,hills:look.hills,water:{level:-.5,at:[0,0,46,46]},
    avoid:(x,z)=>hyp(x,z)>5.6||nearSpot(x,z,1.55),
    S:{focus:'home',drop:null,dropT:0,waved:null},
    build(){for(const s of ORDER)if(s!=='home'){const[a,b]=AT.home,[x,z]=AT[s],d=hyp(x-a,z-b),e=s==='chat'?1.2:s==='people'?.5:1.25;if(d>e+.6)path([[a+(x-a)/d*.9,b+(z-b)/d*.9],[x-(x-a)/d*e,z-(z-b)/d*e]],.24,look.path);}
      for(const s of ORDER)BUILD[s](c.kind,...AT[s]);
      const ring=[[-5,-.4],[4.9,-.1],[-1.9,-4.7],[2,-4.7],[-4.6,3]];ring.forEach(([x,z],i)=>tree(look.trees[i],x,z,.85));
      border(-1.7,-.9,.6,.4,18,['daisy','tulip','blue']);border(1.8,-.8,.6,.4,18,['gold','lavender','daisy']);border(-1.8,2.3,.6,.4,16,['lavender','daisy','gold']);border(1.8,2.4,.6,.4,16,['tulip','daisy','blue']);
      for(let i=0;i<26;i++){const a=i/26*TAU;rock(cos(a)*rnd(6.3,6.8),sin(a)*rnd(6,6.6),rnd(.12,.3),-.55);}
      // a little jetty, the way back to the other islands
      for(let i=0;i<9;i++)D(BOX,M(null,0,-.18,5.9+i*.26,0,0,0,.55,.035,.11),'#b37c4b');for(const s of[-1,1])for(const z of[6.4,7.9])rod(null,[s*.5,-1,z],[s*.5,.12,z],.06,'#70492c');},
    draw(S){for(const s of ORDER)DRAW[s](c,S);canoe(1.2,-.47+sw(1)*.4,7.4,1.45,'#e0655f');
      if(c.kind==='work')canoe(-6.9,-.47+sw(2)*.4,3.2,.6,'#4f9fd8');koi(-7.2,1,-.44,0);}};}

/* ---------- the sea of circles ---------- */
const SPOT=[[-1.8,-2.7],[1.9,-1.7],[-1.9,.8],[1.8,1.8],[-.5,3.9],[.3,-5.3]];
const ISLE=lathe([[.02,-1],[.34,-.8],[.55,-.5],[.86,-.3],[.97,-.1],[1,0]],40);
function mini(c,x,z){const y=.05+(REDUCED?0:sin(T*.9+x*2)*.06),m=M(null,x,y,z);
  D(DISC,M(m,0,.02,0,0,0,0,1.42),'#efdca4',{rim:0});D(ISLE,M(m,0,0,0,0,x,0,1.4,1.1,1.4),'#c08a5c',{rim:.35});D(DISC,M(m,0,.04,0,0,0,0,1.2),LOOK[c.kind].land[1],{rim:.05});
  stampMesh(proto('mini-'+c.kind,()=>{const k=c.kind;
    if(k==='learning'){tree('violet',-.5,-.3,.42);D(BOX,M(null,.45,.35,-.15,0,0,0,.28,.35,.24),'#d9a47c');D(BEAK,M(null,.45,.7,-.15,0,PI/4,0,.42,.4,.38),'#3f6f8f');D(CYL,M(null,0,.05,.5,0,0,0,.3,.14,.3),'#cfc6b4');}
    else if(k==='faith'){D(BOX,M(null,.35,.3,-.25,0,0,0,.4,.3,.3),'#efe3cc');D(BEAK,M(null,.35,.6,-.25,0,PI/4,0,.62,.45,.5),'#8a4b3a');D(BOX,M(null,.35,1.15,-.25,0,0,0,.02,.14,.02),'#d9a441');D(BOX,M(null,.35,1.18,-.25,0,0,0,.08,.02,.02),'#d9a441');tree('acacia',-.55,-.2,.36);D(BEAK,M(null,-.05,.05,.55,0,0,0,.11,.3,.11),'#ff9a3c',{em:1});}
    else if(k==='work'){for(let i=0;i<4;i++)D(CYL,M(null,.5,i*.25,-.3,0,0,0,.24-i*.03,.25,.24-i*.03),i%2?'#e0655f':'#f7f4ea');BALL(null,.5,1.12,-.3,.13,.13,.13,'#ffe9a0',{em:1});D(BOX,M(null,-.35,.18,.1,0,.4,0,.42,.18,.3),'#2f5573');tree('palm',-.6,-.5,.42);}
    else{house(0,-.25,0,'#f2d9b0','#b5562f');}}),c.kind==='general'?M(m,0,0,0,0,0,0,.42):m);}
function sea(){ST.circles.slice(0,6).forEach((c,i)=>{const[x,z]=SPOT[i];mini(c,x,z);
    const n=newsTotal(c);for(let k=0;k<min(n,3);k++)D(PUFF,M(null,x-.3+k*.3,1.65+abs(sin(T*3+k))*.1,z,0,0,0,.1),'#ff6f61',{em:.8});});
  if(ST.circles.length<6){const[x,z]=SPOT[ST.circles.length];D(DISC,M(null,x,.02,z,0,0,0,.8),'#efdca4',{alpha:.55});D(BOX,M(null,x,.4,z,0,0,0,.28,.06,.06),'#fffdf6',{em:.7});D(BOX,M(null,x,.4,z,0,0,0,.06,.28,.06),'#fffdf6',{em:.7});}
  clouds();butterfly(0,1.6,0,1,'#ffb13c');canoe(.1+sin(T*.2)*.4,-.02,.4,1.2+sin(T*.15)*.2,'#e0655f');
  for(const[x,z]of[[-4.6,-5],[4.8,-6],[-5,4],[5.2,3]])D(PEBBLE,M(null,x,0,z,0,x,0,.5,.35,.45),'#a89c8e');}
