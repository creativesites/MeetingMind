'use strict';
/* Nine places, each its own page. build() is scenery that never changes (baked once);
   draw() is everything that moves or reacts. Each place holds one part of Personal. */
const ICON={
 garden:'<circle cx="12" cy="9" r="2.4"/><path d="M12 3.5c2 0 2.6 2 2 3.4 1.4-.6 3.6 0 3.6 2.100s-2.200 2.700-3.600 2.100c.600 1.400 0 3.400-2 3.400s-2.600-2-2-3.400c-1.400.600-3.600 0-3.600-2.100s2.200-2.700 3.600-2.100c-.600-1.400 0-3.400 2-3.400zM12 14.500V21M12 19c-3 0-5-1.500-5.500-3.500 3 0 5 1.200 5.500 3.500z"/>',
 journal:'<path d="M12 6C10 4.500 6.500 4 3.500 5v13c3-1 6.500-.5 8.5 1 2-1.500 5.500-2 8.500-1V5c-3-1-6.500-.5-8.5 1zM12 6v13"/>',
 seeds:'<path d="M12 21v-9M12 13C12 8 8.500 6 4 6c0 5 3.500 7 8 7zM12 11c0-4.500 3-7 8-7 0 5-3.500 7-8 7zM7 21h10"/>',
 practices:'<path d="M19.500 12a7.500 7.500 0 1 1-2.400-5.500M19.500 3.500v4h-4M8.500 12.500l2.500 2.500 4.500-5"/>',
 rituals:'<path d="M12 3c1 4 6 5.500 6 11a6 6 0 0 1-12 0c0-2.500 1.200-4 2.500-5 0 2 1 3 2 3C9.500 8.500 11 5.500 12 3z"/>',
 journeys:'<path d="M3 16h18l-3 4H6zM12 16V3l7 10h-7M10 6l-5 7h5"/>',
 sky:'<path d="M12 3l2.200 5.800L20 11l-5.800 2.200L12 19l-2.200-5.800L4 11l5.800-2.200zM19 16v4M17 18h4"/>',
 keepsakes:'<path d="M4 10h16v10H4zM3 6.500h18V10H3zM12 6.500V20M12 6.500C9 2 5 4.500 8 6.500M12 6.500c3-4.500 7-2 4 0"/>',
 privacy:'<path d="M6 10.500h12V20H6zM8.500 10.500V7.500a3.500 3.500 0 0 1 7 0v3M12 14v2.500"/>',
 moon:'<path d="M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z"/>',
 drop:'<path d="M12 3c4 5 6 8 6 11a6 6 0 0 1-12 0c0-3 2-6 6-11z"/>',
 mic:'<path d="M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M8.500 21h7"/>',
 plant:'<path d="M12 14V7M12 9C12 5.500 9.500 4 6.500 4c0 3.500 2.500 5 5.500 5zM12 8c0-3 2-4.500 5.500-4.500 0 3.500-2.500 4.500-5.500 4.500zM6 14h12l-1.500 7h-9z"/>',
 map:'<path d="M3 6l6-2.500 6 2.500 6-2.500V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',
 sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100"/>',
 sound:'<path d="M4 9.500h3.500L13 5v14l-5.500-4.500H4zM16.500 9a4 4 0 0 1 0 6M19 6.500a8 8 0 0 1 0 11"/>'};
const ic=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]}</svg>`;
const btn=(a,l,g,x='',i)=>`<button class="btn${g?' go':''}" data-a="${a}" data-x="${x}">${i?ic(i):''}${l}</button>`;
const tile=(a,i,l,g)=>`<button class="tile${g?' go':''}" data-a="${a}" data-x="">${ic(i)}<span>${l}</span></button>`;
const wave=()=>`<div class="wave">${Array.from({length:19},(_,i)=>`<i style="animation-delay:-${i*137%700}ms"></i>`).join('')}</div>`;
const card=(h,p,b,q)=>`<h2>${h}</h2><p>${p}</p>${q?`<q>${q}</q>`:''}<div class="row">${b}</div>`;
const grow=()=>Array.from({length:4},(_,i)=>spring(.55+i*.14,90,8));
const bounce=S=>k=>S.hit&&S.hit[k]!=null?max(0,1-(T-S.hit[k])/1.1):0;
const jump=(S,k)=>abs(sin(bounce(S)(k)*PI*2.5))*.35*bounce(S)(k);
/** Draw something made of random petals every frame without it shimmering. */
const steady=(n,fn)=>{const s=seed;seed=n;fn();seed=s;};
const rnd0=i=>{const v=Math.sin(i*127.1+311.7)*43758.5453;return v-Math.floor(v);};
const sw=x=>REDUCED?0:sin(T*1.1+x*1.7)*.035;
const PLOTS=[[-1.15,-1.35],[1.15,-1.35],[-1.15,.6],[1.15,.6]];
const POSTS=Array.from({length:7},(_,i)=>[(i%2?1:-1)*1.55+(i===6?0:sin(i)*.3),2.4-i*1.35]);
const POT=lathe([[.02,0],[.2,0],[.38,.2],[.4,.45],[.28,.62],[.18,.68],[.23,.74],[.02,.74]],22);
const DRUM=lathe([[.02,0],[.24,0],[.2,.3],[.34,.6],[.36,.82],[.02,.82]],22);
const BOWL=lathe([[.02,0],[.2,.02],[.16,.3],[.14,.55],[.3,.66],[.55,.82],[.6,.92],[.5,.9],[.3,.8],[.02,.78]],26);
const ARCF=torus(1,.03,PI,44), BOW=torus(1,.016,PI,80), ARCH=torus(1,.05,PI,40);

/* ---------- ground ---------- */
const earth=(a,b,path_,extra)=>(x,z)=>{const n=.5+.5*sin(x*1.3+sin(z*1.1)*2)*cos(z*1.6+x*.3);let c=mix3(hex(a),hex(b),n);
  const f=sin(x*4.1+sin(z*3.3))*sin(z*4.7+x*.9);c=c.map(v=>v*(1+f*.035));if(path_)c=mix3(c,hex('#c99a63'),clamp(path_(x,z),0,1));return extra?extra(c,x,z):c;};
const rolling=(amp,flat=7)=>(x,z)=>{const far=max(0,hyp(x*.8,z*.7)-flat);return min(far*far*.012*amp*(1+.6*sin(x*.3)+.4*sin(z*.4+x*.2)),3.5*amp);};

/* ---------- crops and growing things, built once and scaled as they grow ---------- */
const CROPS={
 corn(){rod(null,[0,0,0],[0,1.1,0],.032,'#7fa94a');for(let i=0;i<5;i++){const y=.2+i*.18,a=i*2.4;D(LEAF,aim(cos(a)*.17,y+.06,sin(a)*.17,norm([cos(a)*.5,1,sin(a)*.5]),a+PI/2,.08,.08,.27),'#8fc250',{rim:.4});}
   D(DOT,M(null,.07,.6,.03,0,0,-.2,.065,.16,.065),'#f7cd45',{gloss:.4});rod(null,[0,1.1,0],[0,1.32,0],.012,'#ead9a0');},
 sunflower(){sunflower(0,0,.85);},
 herb(){canopy(0,.2,0,.22,['#4f9f4a','#6cb853','#3f8a45'],46,.85,.075);},
 rose(){roses(0,0,.27,'#ff7fa8');},
 lettuce(){for(let i=0;i<9;i++){const a=i*2.4,o=i<6?1:.5;D(PETAL,M(null,0,.02+(i>5?.05:0),0,-.35-(i>5?.5:0),a,0,.17*o,.2,.2*o),i%2?'#86c955':'#a4dc68',{rim:.4});}D(PUFF,M(null,0,.1,0,0,0,0,.08,.07,.08),'#c4e884');},
 tomato(){canopy(0,.24,0,.2,['#3f8a3f','#52a047'],30,.9,.07);for(let i=0;i<6;i++){const a=i*1.9;D(DOT,M(null,cos(a)*.17,.18+(i%3)*.1,abs(sin(a))*.18,0,0,0,.065),'#ef4634',{gloss:.9,rim:.5});}},
 aubergine(){canopy(0,.24,0,.2,['#4f9450','#66a850'],30,.9,.07);for(let i=0;i<4;i++){const a=i*1.6;D(DOT,M(null,cos(a)*.16,.19+(i%2)*.09,abs(sin(a))*.18,0,0,cos(a)*.4,.055,.12,.055),'#7d3f96',{gloss:.9,rim:.5});}},
 pepper(){canopy(0,.24,0,.2,['#3f8a45','#58a84c'],30,.9,.07);for(let i=0;i<5;i++){const a=i*2.2;D(DOT,M(null,cos(a)*.17,.17+(i%3)*.08,abs(sin(a))*.18,0,0,0,.055,.08,.055),i%2?'#ffd23c':'#ff8f2e',{gloss:.9,rim:.5});}}};
const crop=(k,x,y,z,s)=>{if(s>.04)stampMesh(proto(k,CROPS[k]),M(null,x,y,z,0,x*3+z,0,s));};
const blooms=()=>proto('lily',()=>{D(DISC,M(null,0,0,0,0,0,0,.22),'#4fa35c',{noCast:true,rim:.1});D(DISC,M(null,.2,.004,.14,0,0,0,.14),'#5fb468',{noCast:true});});
const lotus=()=>proto('lotus',()=>{for(let r=0;r<2;r++)for(let i=0;i<7;i++)D(PETAL,M(M(null,0,0,0,0,i/7*TAU+r*.45,0),0,0,0,-.35-r*.5,0,0,.11-r*.02,.12,.17-r*.04),r?'#ffc9de':'#ff9cc2',{em:.3});D(DOT,M(null,0,.07,0,0,0,0,.05),'#ffd54a',{em:.4});});
function koi(cx,cz,y,i){const t=(REDUCED?0:T*(.5+i*.12))+i*3.1,x=cx+cos(t)*(.55-i*.08),z=cz+sin(t)*(.42-i*.05),hd=Math.atan2(-sin(t),cos(t)*.8),m=M(null,x,y,z,0,hd,0),c=i%2?'#ff7a2e':'#fff3e6';
  D(DOT,M(m,0,0,0,0,0,0,.065,.025,.15),c,{em:.35,noCast:true});D(DOT,M(m,0,.008,.04,0,0,0,.045,.022,.05),i%2?'#fff3e6':'#ff7a2e',{em:.35,noCast:true});D(LEAF,M(m,0,0,-.18,0,sin(T*9+i)*.5,0,.09,.02,.09),c,{em:.35,noCast:true});}
function littleBird(x,y,z,ry,col){const m=M(null,x,y+(REDUCED?0:abs(sin(T*4+x))*.03),z,0,ry,0);BALL(m,0,.09,0,.085,.085,.11,col,{rim:.5});BALL(m,0,.18,.07,.065,.065,.065,col,{rim:.5});D(BEAK,M(m,0,.175,.13,PI/2,0,0,.022,.06,.022),'#f2a33a');for(const s of[-1,1])BALL(m,s*.035,.2,.125,.012,.014,.01,'#17101a',{rim:0});BALL(m,0,.11,-.13,.03,.02,.09,col);}
function cat(x,y,z,ry){const m=M(null,x,y,z,0,ry,0),c='#e8a35a';BALL(m,0,.16,0,.14,.16,.2,c,{rim:.4});BALL(m,0,.38,.12,.13,.12,.12,c,{rim:.4});for(const s of[-1,1]){D(BEAK,M(m,s*.08,.45,.12,0,0,-s*.25,.05,.1,.05),c);BALL(m,s*.047,.39,.235,.018,.024,.012,'#2b3a1a',{rim:0,gloss:1});}
  BALL(m,0,.34,.24,.022,.016,.015,'#d9677a');let p=[0,.12,-.18];for(let i=1;i<=4;i++){const q=[sin(T*2+i*.6)*.06*i,.12-i*.09,-.18-i*.03];rod(m,p,q,.028,c);p=q;}}

/* ---------- the nine places ---------- */
const PLACES={
garden:{name:'Garden',line:'grow a little every day',hello:'Welcome back to your garden.',time:'day',hat:'#e0655f',start:[.1,1.9],
  ground:{h:rolling(.55,8),c:earth('#6fae45','#a4c95a')},grass:['#5e9a3a','#c6dd70'],hills:['#8fbf7e','#8cb3a0','#a3b9c4'],
  pools:[[1.75,.055,1.35,1.12,1]],avoid:(x,z)=>hyp((x-1.75)/1.3,(z-1.35)/1.2)<1||(abs(x)<.45&&z>-3.5),
  build(){path([[.6,5.6],[.15,3.5],[-.3,2.2],[.2,.9],[0,-.9],[0,-3.6]]);
    // the rose arch that carries the garden's name
    for(const s of[-1,1]){for(let i=0;i<8;i++){const y=.14+i*.215,a=i*2.1,x=s*.96+cos(a)*.13,z=-2.32+sin(a)*.08;canopy(x,y,z,.23,['#3f8a3f','#54a348','#67b552'],26,.95,.085);
      for(let k=0;k<2;k++)rose(x+rnd(-.17,.17),y+rnd(-.1,.12),z+.23,norm([rnd(-.4,.4),.35,1]),['#ff4f7d','#ff9fbd','#ff7a5c','#ffffff'][(i+k)%4]);}roses(s*1.42,-2.3,.34,'#ff5f86');}
    fence(-7.5,-1.55,-3.7);fence(1.55,7.5,-3.7);hedge(-7,-1.3,-4.45,.62);hedge(1.3,7,-4.45,.62);
    tree('oak',-3.15,-2.7,1.15);tree('blossom',3.1,-2.9,1.1);tree('fruit',-5.6,-6,1.1);tree('violet',5.6,-6.2,1.25);tree('oak',1.9,-7.5,1);tree('acacia',-2.6,-8.5,1.2);
    border(-1.95,-3.15,.95,.4,30,['tulip','daisy','lavender','blue']);border(2,-3.15,.9,.4,28,['lavender','daisy','tulip']);
    border(-2.45,2.7,.95,1.25,56,['tulip','daisy','lavender','daisy','gold','blue']);border(2.7,3.5,.95,.9,38,['gold','lavender','tulip','daisy']);border(-3.3,.1,.55,1.1,22,['blue','lavender','daisy']);border(3.35,.2,.5,1.2,22,['tulip','gold','daisy']);
    bush(-3.55,1.35,.45);bush(3.5,2.2,.5);bush(3.3,-1.15,.42);roses(-3.45,-1.1,.42,'#ffffff');
    // pond: stones round the edge and reeds at the back
    for(let i=0;i<26;i++){const a=i/26*TAU;rock(1.75+cos(a)*1.19,1.35+sin(a)*1.06,rnd(.09,.17),-.03,pick(['#c9c2b4','#b7b0a6','#d8cfbd']));}
    swaying(.03,()=>{for(let i=0;i<14;i++){const x=2.5+rnd(-.3,.35),z=.55+rnd(-.25,.25),h=rnd(.45,.9);rod(null,[x,0,z],[x+rnd(-.08,.08),h,z],.013,'#6da34a');if(i%3===0)D(DOT,M(null,x,h,z,0,0,0,.035,.11,.035),'#8a5434');}});
    // bird bath
    D(BOWL,M(null,-1.85,0,-.45),'#d9d2c4',{rim:.4});D(DISC,M(null,-1.85,.865,-.45,0,0,0,.47),'#8fd3e8',{gloss:1,em:.25,noCast:true});border(-1.85,-.45,.6,.55,16,['daisy','blue']);
    // bench under the blossom
    for(const x of[1.75,2.85])for(const z of[-1.65,-1.3])D(BOX,M(null,x,.2,z,0,0,0,.05,.2,.05),'#8a5a36');for(let i=0;i<3;i++)D(BOX,M(null,2.3,.42,-1.66+i*.17,0,0,0,.7,.03,.07),'#c08a58',{gloss:.2});for(const y of[.66,.86])D(BOX,M(null,2.3,y,-1.75,-.1,0,0,.7,.07,.03),'#c08a58');for(const x of[1.75,2.85])D(BOX,M(null,x,.6,-1.77,-.1,0,0,.04,.35,.035),'#8a5a36');
    D(BOX,M(null,2,.5,-1.45,0,.2,0,.17,.05,.14),'#e0655f');mushroom(-2.5,-1.7,.13);mushroom(-2.3,-1.55,.09);mushroom(2.9,.9,.11);
    // your planter
    D(BOX,M(null,-1.55,.14,1.15,0,.12,0,.72,.14,.34),'#a9744a',{gloss:.2});D(BOX,M(null,-1.55,.29,1.15,0,.12,0,.64,.02,.28),'#5b3a24');for(const s of[-1,1])D(BOX,M(null,-1.55+s*.73,.18,1.15-s*.09,0,.12,0,.05,.2,.37),'#7a5230');},
  draw(S){crest(0,-2.26,'GARDEN','grow a little every day',{w:2.3,lift:1.95});
    // your three flowers
    [['sunflower',-2.02,1.21],['rose',-1.55,1.15],['herb',-1.08,1.1]].forEach(([k,x,z],i)=>crop(k,x,.3,z,S.g[i].x*(i===1?1.05:i===2?1:.82)));
    board(null,-1.51,.14,1.515,.66,.19,[['TODAY',96]],{bg:'#fff4d8',ry:.12});
    // the lantern that holds tonight's question
    const on=S.answered?1:.35+env.night*.4;rod(null,[.95,0,.05],[.95,1.55,.05],.05,'#5a4632');rod(null,[.95,1.55,.05],[1.3,1.55,.05],.03,'#5a4632');const l=M(null,1.3,1.5,.05,0,0,sw(1)*2);D(BEAK,M(l,0,-.14,0,0,0,0,.18,.14,.18),'#c7792e');D(CYL,M(l,0,-.42,0,0,0,0,.14,.28,.14),'#ffe29a',{em:on,alpha:undefined});D(CYL,M(l,0,-.46,0,0,0,0,.17,.05,.17),'#c7792e');
    // swing on the old tree
    const a=REDUCED?0:sin(T*1.3)*.09,top=[-2.45,2.05,-1.95],seat=[-2.45,.62,-1.95+Math.sin(a)*1.4];for(const s of[-.22,.22])rod(null,[top[0]+s,top[1],top[2]],[seat[0]+s,seat[1],seat[2]],.012,'#c9b183');D(BOX,M(null,seat[0],seat[1],seat[2],a,0,0,.3,.035,.12),'#a9744a');
    // pond life
    for(const[x,z,r]of[[1.2,1.0,1],[2.25,1.75,.85],[1.45,1.95,.7],[2.35,.9,.65]]){stampMesh(blooms(),M(null,x,.08+sin(T*1.4+x*3)*.006,z,0,x*4+(REDUCED?0:sin(T*.3+z)*.2),0,r));if(x<1.3||x>2.3)stampMesh(lotus(),M(null,x,.1,z,0,z,0,r));}
    koi(1.75,1.35,.068,0);koi(1.75,1.35,.068,1);koi(1.75,1.35,.068,2);
    littleBird(-2.2,.9,-.3,.9,'#4f9fe0');littleBird(-1.5,.9,-.55,-1.1+sin(T*.7)*.4,'#ff8a5c');
    butterfly(-2.2,1.1,2.4,0,'#ffb13c');butterfly(1.9,1.3,-1.4,1,'#8fb4ff');butterfly(.4,1.6,-2.2,2,'#ff8fc4');butterfly(-2.6,1.2,-.6,3,'#c99bff');butterfly(2.4,.9,3.2,4,'#fff06a');},
  hits:[['bird',[-1.85,1.05,-.45],['Tweet! The water is lovely.','Chirp.']],['koiT',[1.75,.2,1.35],['Blub. Blub.','The fish are pleased to see you.']],['swing',[-2.45,.8,-1.95],['Whee!']]],
  panel(S){if(S.speak)return card('I’m listening','Say what made today good. This preview doesn’t use your microphone.'+wave(),btn('lit','Done',1));
    const pct=Math.round(min(1,S.g.slice(0,3).reduce((s,g)=>s+g.t,0)/4.2)*100);
    return `<div class="bar"><h2>${S.answered?'The lantern is lit':'What made you smile today?'}</h2><div class="meter" role="img" aria-label="Garden ${pct}% in bloom"><i style="width:${pct}%"></i></div><small>${pct}% in bloom</small></div><div class="tiles">${tile('speak','mic','Answer',!S.answered)}${tile('water','drop','Water',S.answered)}${tile('gplant','plant','Plant')}</div>`;}},

journal:{name:'Journal',line:'a page under the big tree',hello:'Sit in the shade. Write a little.',time:'day',hat:null,start:[-1.5,1.4],
  ground:{h:rolling(.7,9),c:earth('#7cad46','#b3c65c',(x,z)=>1.5-hyp(x*.7,z-.6)*.6)},grass:['#669a3a','#d0d56c'],hills:['#93bd74','#8eb197','#a6bac2'],
  build(){path([[.4,5.6],[-.1,3.5],[0,1.9]]);
    for(const[a,b,h]of[[-.45,0,2.6],[.4,.15,2.8],[0,-.35,3],[.1,.3,2.3]]){trunk([.2+a*1.5,0,-3.3+b*1.5],[.2+a*.5,1.2,-3.3+b*.5],.34);trunk([.2+a*.5,1.2,-3.3+b*.5],[.2+a*2.4,h+.7,-3.3+b*2],.22);}
    swaying(.008,()=>{[[0,4.7,0,1.9],[-2.2,3.9,.3,1.3],[2.3,4,0,1.4],[-1,5.5,-.3,1.2],[1.25,5.4,.2,1.15],[-3.1,3.4,-.2,.85],[3.3,3.4,.2,.85]].forEach(([x,y,z,r])=>canopy(.2+x,y,-3.3+z,r,['#4a9446','#5ca94c','#3d823f','#6db556'],Math.round(110*r),.66,.11));});
    D(BOX,M(null,0,.015,.4,0,0,0,1.75,.015,1.15),'#c2483c',{noCast:true});for(const i of[-2,-1,0,1,2])D(BOX,M(null,i*.62,.035,.4,0,0,0,.08,.005,1.15),i%2?'#ffd15c':'#2f8f6b',{noCast:true});
    for(const x of[-.75,.75])for(const z of[-.35,.35])D(CYL,M(null,x,0,.2+z,0,0,0,.07,.72,.07),'#6e4a33');D(BOX,M(null,0,.76,.2,0,0,0,1.05,.06,.62),'#a9794c',{gloss:.2});
    for(const[x,z,c]of[[-1.35,.9,'#e0655f'],[1.35,1,'#4f8fd8'],[-1.2,-.25,'#f2bc55']])D(PUFF,M(null,x,.12,z,0,x,0,.34,.11,.3),c,{rim:.4});
    // a stump with books waiting
    D(CYL,M(null,-2.35,0,.8,0,0,0,.45,.42,.45),'#8b6a4e');D(DISC,M(null,-2.35,.34,.8,0,0,0,.37),'#d9b88a');[['#3f6f8f',0],['#7b3a50',.3],['#4f8a5a',-.2]].forEach(([c,r],i)=>{D(BOX,M(null,-2.35,.4+i*.09,.8,0,r,0,.24,.04,.17),c,{gloss:.3});D(BOX,M(null,-2.35,.4+i*.09,.8,0,r,0,.245,.022,.175),'#fbf6ec');});
    border(-1.35,-2.3,.8,.5,22,['daisy','blue','lavender']);border(1.55,-2.35,.8,.5,22,['tulip','daisy','gold']);border(-2.75,2.6,.8,1.1,34,['lavender','daisy','blue','tulip']);border(2.8,2.3,.8,1.2,34,['daisy','gold','tulip']);
    bush(-3.5,-1.2,.55);bush(3.5,-1,.6);roses(3.3,1.1,.36,'#ff8a6c');mushroom(1.15,-2,.16);mushroom(1.45,-1.85,.1);
    tree('fruit',-5.2,-4.5,1.1);tree('acacia',5.3,-5.5,1.3);tree('oak',-6,-9,1.2);tree('blossom',4.4,-8.5,1.1);},
  draw(S){for(let i=0;i<5;i++){const x=-2+i,y=2.5+(i%2)*.3;rod(null,[x,3.8,-2.6],[x+sw(i)*3,y,-2.6],.008,'#3a2a1a');D(PUFF,M(null,x+sw(i)*3,y-.16,-2.6,0,0,0,.14,.17,.14),['#ffd98a','#ffb3a0','#ffe9a0'][i%3],{em:.85});}
    const k=S.book.x,b=M(null,0,.9,.25,.5,0,0),B=(x,y,z,sx,sy,sz,c,o,rz=0)=>D(BOX,M(b,x,y,z,0,0,rz,sx,sy,sz),c,o);
    if(k<.5){B(0,.06,0,.5,.09,.64,'#7b3a50',{gloss:.4});picture(M(b,0,.155,0,-PI/2,0,0),'cover',.82,1.05,(c,W,H)=>{c.strokeStyle='#f5c86b';c.lineWidth=10;c.strokeRect(20,20,W-40,H-40);words(c,W,H,[['MY',90],['JOURNAL',90]],'#f5c86b');},{px:[400,512]});}
    else{B(-.5,0,0,.52,.035,.68,'#7b3a50');B(.5,0,0,.52,.035,.68,'#7b3a50');const n=Math.round(S.ink*40)/40;
      for(const s of[-1,1]){B(s*.48,.07,0,.47,.03,.63,'#fbf6ec',{rim:.05},s*.05);const lines=s<0?S.page[0]:S.page[1],from=s<0?0:.5;
        picture(M(b,s*.48,.112,0,-PI/2,0,0),'pg'+s+lines.join()+n,.88,1.2,(c,W,H)=>{c.fillStyle='#2b2650';c.font='500 40px Outfit,sans-serif';c.textBaseline='top';let left=Math.max(0,n-from)*2*lines.join('').length;lines.forEach((t,i)=>{if(left>0)c.fillText(t.slice(0,Math.ceil(left)),26,34+i*62);left-=t.length;});},{px:[384,524],em:.1});}
      if(S.flip>0){const f=M(b,0,.12,0,0,0,(1-S.flip)*PI);D(BOX,M(f,.47,sin(S.flip*PI)*.04,0,0,0,0,.46,.008,.62),'#fff9ee',{em:.15});}}
    person(null,2.35,.5,{ry:-.7,dress:'#2f6f9f',band:'#f4ead8',hat:'#d9b46a',wave:bounce(S)('gran')>0,y:jump(S,'gran')});goat(-3,-.5,1.1,'#e8ddc8');
    butterfly(-1.6,1.5,-1.6,1,'#ffb13c');butterfly(2,1.2,2.2,2,'#8fb4ff');butterfly(-2.4,1,2.4,3,'#ff8fc4');
    crest(-2.15,-1.35,'JOURNAL','a page under the tree',{w:1.85,lift:.75});},
  hits:[['book',[0,1.1,.3],[]],['gran',[2.35,1,.5],['Sit. Write something.','This tree has heard many stories.']],['goatK',[-3,.6,-.5],['Meee!','It wants to eat your page.']]],
  panel(S){return card('Your journal',`${pagesNewest(null).length} pages under the tree. Each one stands up off the paper.`,btn('enter','Open the book',1,'','journal')+btn('jwrite','Write')+btn('jspeak','Speak',0,'','mic'));}},

seeds:{name:'Seeds',line:'ideas, left to grow',hello:'Plant an idea and see what comes up.',time:'day',hat:'#e0bd6a',start:[0,2.5],
  ground:{h:rolling(1.2,8),c:earth('#c98a4f','#dca764',null,(c,x,z)=>z<-2.4||abs(x)>3?mix3(c,hex('#8fb84e'),.88):c)},grass:['#7f9a3c','#d9d06a'],hills:['#a8bd66','#97ac88','#aab8bd'],
  build(){path([[.5,5.6],[0,3.2],[0,1.6],[0,-2.2]],.36,'#e6c896');
    PLOTS.forEach(([x,z])=>{for(const s of[-1,1]){D(BOX,M(null,x+s*.93,.12,z,0,0,0,.05,.13,.68),'#8a5a36');D(BOX,M(null,x,.12,z+s*.68,0,0,0,.95,.13,.05),'#8a5a36');}for(const i of[-1,0,1])D(PEBBLE,M(null,x+i*.55,.15,z,0,i,0,.27,.07,.55),'#6b4026',{rim:.1});});
    for(const[x,z]of[[3.3,-2.9]]){for(const a of[-.55,.55])for(const b of[-.55,.55])D(CYL,M(null,x+a,0,z+b,0,0,0,.09,.8,.09),'#70492c');D(CYL,M(null,x,.75,z,0,0,0,.85,1,.85),'#b98a55');for(const y of[.95,1.3,1.6])D(RING,M(null,x,y,z,PI/2,0,0,.85-(y-.9)*.2,.85-(y-.9)*.2,.4),'#8a6a3f');D(BEAK,M(null,x,1.68,z,0,0,0,1.15,.95,1.15),'#c9a45a',{rim:.4});}
    hut(-3.1,-3.7,1.1);hut(-.8,-6.6,.95,'#2f5f7f');fence(-7,-4.6,-2.6,'#c9a06a');fence(4.6,7,-2.6,'#c9a06a');
    for(let i=0;i<70;i++)stampMesh(proto('corn',CROPS.corn),M(null,1.6+(i%14)*.52+rnd(-.1,.1),0,-6.4-Math.floor(i/14)*.75,0,rnd(0,6),0,rnd(1,1.35)));
    // pumpkins, sacks and a watering can
    for(const[x,z,s]of[[-2.75,.9,.3],[-3.1,1.4,.2],[-2.55,1.55,.16],[2.85,-.6,.22]]){for(let i=0;i<7;i++){const a=i/7*TAU;D(PUFF,M(null,x+cos(a)*s*.45,s*.8,z+sin(a)*s*.45,0,-a,0,s*.65,s*.8,s*.65),'#f08a2a',{gloss:.4,rim:.4});}rod(null,[x,s*1.5,z],[x+.05,s*1.95,z],s*.14,'#5f8a3a');}
    for(const[x,z]of[[2.75,1.35],[3.1,.95]]){D(PUFF,M(null,x,.28,z,0,x,0,.27,.32,.24),'#d9c39a',{rim:.4});D(PUFF,M(null,x,.6,z,0,x,0,.13,.08,.12),'#c4a878');D(RING,M(null,x,.55,z,PI/2,0,0,.13,.13,.6),'#8a6a3f');}
    border(-2.7,3.1,.85,1,30,['gold','daisy','tulip']);border(2.7,3,.85,1,30,['daisy','lavender','gold']);border(-1.9,-2.8,.8,.4,20,['gold','daisy']);border(1.5,-2.9,.7,.4,16,['tulip','gold']);
    bush(-3.5,-1,.5);bush(3.5,2,.45);tree('fruit',-5.6,-5,1.2);tree('baobab',-8,-12,1.4);tree('acacia',8.5,-13,1.9);},
  draw(S){const names=S.names,kinds=['corn','herb','sunflower','corn'];
    PLOTS.forEach(([x,z],i)=>{const g=S.g[i].x;if(S.plot===i)D(RING,M(null,x,.29,z,PI/2,0,0,1.15,.9,.3),'#ffd15c',{em:.8,noCast:true});
      for(let k=0;k<6;k++)crop(kinds[i],x-.55+(k%3)*.55,.2,z+(k<3?-.3:.1),g);
      board(null,x,.45,z+.76,1.05,.5,[[names[i][0],88],[names[i][1],88]],{rx:-.15});});
    // a scarecrow with a soft hat
    const s=M(null,-2.55,0,-1.7,0,.25,sw(3)*1.5);rod(s,[0,0,0],[0,1.35,0],.05,'#8a6a3f');rod(s,[-.55,1.05,0],[.55,1.05,0],.04,'#8a6a3f');D(BOX,M(s,0,.9,0,0,0,0,.24,.3,.12),'#4f7fb8',{rim:.4});for(const a of[-1,1])BALL(s,a*.56,1.05,0,.09,.07,.07,'#e8cf7a');BALL(s,0,1.45,0,.19,.19,.18,'#e8d29a');for(const a of[-1,1])BALL(s,a*.07,1.48,.17,.026,.026,.015,'#2a1c10');D(ARC,M(s,0,1.4,.18,0,0,PI,.06,.04,.04),'#2a1c10');D(CYL,M(s,0,1.6,0,0,0,.1,.32,.04,.32),'#b5563a');D(BEAK,M(s,0,1.62,0,0,0,.1,.19,.27,.19),'#b5563a');
    person(null,2.6,.2,{ry:-.75,dress:'#2f8f6b',band:'#ffd15c',hat:'#e0bd6a',wave:bounce(S)('farmer')>0,y:jump(S,'farmer')});goat(-3,2.2+jump(S,'goatC')*.5,1.4,'#8a6a52');chicken(2.3,2.6,-1,true,'#f4ead8');chicken(-2,3.3,1.2,true,'#a0522d');
    butterfly(-2.2,1.2,2.6,0,'#ff8fc4');butterfly(2.4,1.3,2.4,2,'#fff06a');crest(0,-2.6,'SEEDS','ideas, left to grow',{w:2,lift:1.05});},
  hits:[['farmer',[2.6,1,.2],['The rains will like this.','Water it a little, often.']],['goatC',[-3,.6,2.2],['Meee! Not the maize!','Meee.']],['crow',[-2.55,1.3,-1.7],['I have seen no birds. Honest.']]],
  panel(S){const i=S.plot,n=['A walking meeting on Fridays','Teach my niece to bake','A tiny newsletter','Fix the bike'][i];
    if(i!=null)return card(n,'Planted 9 days ago. Add a thought and it grows.',btn('sprinkle','Water it',1,'','drop')+btn('task','Make it a task')+btn('letgo','Let it go')+btn('plot','All seeds',0,'-1'));
    return card('Your seed field','Four ideas are growing. Tap a plot or its sign.',btn('newseed','Plant a new seed',1,'','plant')+btn('plot','Look closer',0,'0'));}},

practices:{name:'Practices',line:'little by little',hello:'Little by little. It all counts.',time:'day',hat:'#e0bd6a',start:[0,2.6],
  ground:{h:rolling(.9,9),c:earth('#82ac48','#bfc65a',(x,z)=>1.2-hyp(x*.46,(z-.1)*.66))},grass:['#6d9a38','#dcd26a'],hills:['#9fc06a','#90ae8c','#a6b9c0'],
  build(){path([[.5,5.6],[0,3],[0,-.4],[.3,-2.6]],.36);
    PLOTS.forEach(([x,z])=>{D(BOX,M(null,x,.13,z,0,0,0,.92,.14,.66),'#a9744a',{gloss:.15});D(BOX,M(null,x,.27,z,0,0,0,.83,.03,.57),'#6b4026');for(const a of[-1,1])for(const b of[-1,1])D(BOX,M(null,x+a*.92,.18,z+b*.66,0,0,0,.06,.21,.06),'#7a5230');});
    for(let i=0;i<6;i++){const a=i/6*TAU+.3;D(CYL,M(null,.4+cos(a)*1.08,0,-4.4+sin(a)*1.08,0,0,0,.08,1.68,.08),'#70492c');}D(BEAK,M(null,.4,1.55,-4.4,0,0,0,1.65,1.15,1.65),'#c9a45a',{rim:.4});for(const[y,r]of[[1.62,1.6],[2,1.05],[2.35,.55]])D(RING,M(null,.4,y,-4.4,PI/2,0,0,r,r,.5),'#a8853f');
    fence(-7,-1.6,-5.6,'#c9a06a');fence(2.4,7,-5.6,'#c9a06a');
    for(const[x,z,r]of[[-2.9,1.5,.3],[-2.45,1.9,-.4],[-2.7,1.7,.1]]){D(CYL,M(null,x-.3,.25+(r===.1?.4:0),z,0,0,-PI/2,.26,.6,.26),'#e3bd5c',{rim:.5});for(const s of[-.15,.15])D(RING,M(null,x+s,.25+(r===.1?.4:0),z,0,PI/2,0,.27,.27,.3),'#b98a3a');}
    border(-2.7,3.2,.8,.9,28,['daisy','gold','blue']);border(2.8,2.7,.8,1,34,['tulip','daisy','lavender']);border(2.9,-1.6,.6,.6,16,['daisy','gold']);bush(-3.6,-.2,.45);bush(3.6,.9,.5);
    tree('acacia',-5,-6.5,1.6);tree('oak',4.6,-4.6,1.1);tree('acacia',-9,-14,2);tree('baobab',9,-16,1.4);},
  draw(S){const names=S.names,kinds=['lettuce','tomato','aubergine','pepper'];
    PLOTS.forEach(([x,z],i)=>{const g=S.g[i].x;if(S.bed===i)D(RING,M(null,x,.34,z,PI/2,0,0,1.15,.9,.3),'#ffd15c',{em:.8,noCast:true});
      for(let k=0;k<6;k++)if(S.g[i].t)crop(kinds[i],x-.55+(k%3)*.55,.29,z+(k<3?-.28:.16),g*.55+.45);board(null,x,.4,z+.72,1.12,.34,[[names[i],74]],{rx:-.15});});
    const p=M(null,2.75,0,-.35),h=bounce(S)('pump')>0?sin(T*14)*.3:0;D(CYL,M(p,0,0,0,0,0,0,.7,.1,.7),'#b4b2ba');D(CYL,M(p,0,.1,0,0,0,0,.14,1,.14),'#2f6f9f',{gloss:.8});BALL(p,0,1.12,0,.18,.16,.18,'#2f6f9f',{gloss:.8});rod(p,[0,1.02,0],[-.5,.82,.15],.055,'#2f6f9f');rod(p,[0,1.2,0],[.75,1.38+h,0],.045,'#22202a');D(CYL,M(p,-.55,.1,.18,0,0,0,.22,.28,.22),'#e0655f',{gloss:.5});
    // the windmill
    const w=M(null,-3.2,-.7,-4.6);for(const a of[-1,1])for(const b of[-1,1])rod(w,[a*.55,0,b*.55],[a*.12,3,b*.12],.045,'#8a6a4a');const hub=M(w,0,3.05,.2,0,0,REDUCED?0:T*1.1);for(let i=0;i<6;i++){const q=M(hub,0,0,0,0,0,i*PI/3);D(BOX,M(q,0,.52,0,0,.35,0,.14,.4,.015),i%2?'#f4f0e6':'#e0655f',{rim:.4});}BALL(hub,0,0,.05,.12,.12,.1,'#d9a441',{gloss:.8});
    cow(-3.5,-1.6,.8);cow(5.5,-6,-.9);person(null,-.1,-3.2,{dress:'#e0655f',band:'#f4ead8',wrap:'#2f6f9f',wave:bounce(S)('mama')>0});
    butterfly(2.6,1,2.6,1,'#ffb13c');butterfly(-2.5,1.2,3,2,'#c99bff');crest(-2.4,-2.75,'PRACTICES','little by little',{w:2,lift:.85});},
  hits:[['pump',[2.75,.8,-.35],['Splash! Cold and sweet.']],['cowTap',[-3.5,1,-1.6],['Mooo.','She approves of your routine.']],['mama',[-.1,1,-3.2],['Little by little.','Thank you for coming.']]],
  panel(S){const i=S.bed,N=['Protect the first hour','Lunch walk','Read one page','Evening stretch'];
    if(i!=null)return card(N[i],`Kept on ${8+i*3+(S.done[i]?1:0)} days since October. Every one counts; gaps don’t.<span class="dots">${Array.from({length:21},(_,k)=>`<i class="${(k*7+i*3)%5<3?'on':''}"></i>`).join('')}</span>`,(S.done[i]?btn('noop','Tended today ✓',1):btn('tend','Tend today',1,'','drop'))+btn('bed','All beds',0,'-1'));
    return card('Your beds','Each practice grows in its own bed. Tap one.',btn('bed','Protect the first hour',1,'0')+btn('pumpBtn','Pump water'));}},

rituals:{name:'Rituals',line:'slow down here',hello:'The lake is quiet. Stay a while.',time:'dusk',hat:'#3f6f8f',start:[-1.5,1.2],water:{level:-.12,at:[0,-19,30,15.5]},
  ground:{h:(x,z)=>z<-4?max(-.9,(z+4)*.4):rolling(.5,10)(x,z),c:earth('#d6a96a','#e6c386',null,(c,x,z)=>z>1.8?mix3(c,hex('#86a84a'),clamp((z-1.8)*.5,0,.85)):c)},grass:['#86983c','#d9c46a'],
  hills:['#5f7a6a','#6d7590','#9a86a8'],hillsAt:-34,
  build(){for(let k=0;k<11;k++){const a=k/11*TAU;rock(cos(a)*.52,.3+sin(a)*.52,.13,-.02,'#a9a49a');}
    for(const[x,z,a]of[[-1.55,.6,1.25],[1.55,.6,-1.25],[0,-1.15,0]]){D(CYL,M(null,x-cos(a)*.55,.2,z+sin(a)*.55,0,a,-PI/2,.2,1.1,.2),'#8b6a4e');for(const s of[0,1.1])D(DISC,M(null,x-cos(a)*(.55-s),.2,z+sin(a)*(.55-s),0,a,-PI/2,.19),'#d9b88a');}
    for(const[x,z,c]of[[-1.05,1.7,'#c2483c'],[1.15,1.75,'#4f7fb8'],[.1,2.15,'#f2bc55']])D(PUFF,M(null,x,.1,z,0,x,0,.34,.11,.3),c,{rim:.4});
    D(BEAK,M(null,-2.95,0,-1.7,0,.5,0,1.15,1.5,1.15),'#e0785f',{rim:.4});D(BEAK,M(null,-2.62,0,-1.1,0,.5,0,.42,.95,.3),'#3a2a3a');rod(null,[-2.95,1.4,-1.7],[-2.95,1.75,-1.7],.02,'#5a3a2a');
    swaying(.03,()=>{for(let i=0;i<46;i++){const x=(i%2?-1:1)*rnd(2.2,6),z=rnd(-4.6,-3.6),h=rnd(.4,.85);rod(null,[x,-.3,z],[x+rnd(-.1,.1),h,z],.014,'#7a9a4a');if(i%3===0)D(DOT,M(null,x,h,z,0,0,0,.035,.1,.035),'#8a5434');}});
    for(const x of[-2.5,2.5])rod(null,[x,0,-2.6],[x,2.5,-2.6],.055,'#6e4a33');
    border(-3,2.6,.7,1,18,['gold','tulip']);border(3,2.6,.7,1,18,['daisy','gold']);bush(-3.6,.8,.45,['#4a7a48','#5a8a4c']);bush(3.7,.2,.5,['#4a7a48','#5a8a4c']);
    tree('palm',-4.3,-2.4,1.05);tree('palm',4.2,-2.9,1.2);tree('baobab',-6.8,.2,.8);tree('palm',5.6,-1.6,.85);},
  draw(S){fire(0,.3);
    for(let i=0;i<=14;i++){const u=i/14,x=-2.5+5*u,y=2.45-sin(u*PI)*.45+sw(i)*.6;if(i<14){const v=(i+1)/14;rod(null,[x,y,-2.6],[-2.5+5*v,2.45-sin(v*PI)*.45+sw(i+1)*.6,-2.6],.008,'#3a2a2a');}BALL(null,x,y-.08,-2.6,.055,.07,.055,['#ffd15c','#ff8a6c','#8fd0ff','#b7a0ff'][i%4],{em:.95,noCast:true});}
    const d=M(null,2.45,0,1,0,0,0,1+jump(S,'drumTap')*.4);D(DRUM,d,'#8b4a2c',{gloss:.3});D(DISC,M(d,0,.83,0,0,0,0,.34),'#efe0c0');D(RING,M(d,0,.8,0,PI/2,0,0,.35,.35,.5),'#f4ead8');
    person(null,2.55,-.5,{ry:-.8,dress:'#d9822f',band:'#1f5f7f',hat:'#d9b46a',wave:bounce(S)('fisher')>0});
    for(const[x,z,i]of[[-4.5,-10,0],[1.5,-14,1],[6.5,-11,2],[-1.5,-22,3]]){const y=-.05+sin(T*1.2+i*2)*.05,m=M(null,x,y,z,0,.15*i,0);for(const s of[-1,1])D(BOX,M(m,0,.12,s*.45,0,0,0,1.1,.12,.16),'#3f4f66');D(BOX,M(m,0,.3,0,0,0,0,.8,.04,.6),'#8a5a36');
      rod(m,[-.5,.3,0],[-.5,1.7,0],.035,'#2c3848');rod(m,[-.5,1.7,0],[.8,1.25,0],.03,'#2c3848');BALL(m,.8,1.18,0,.1,.12,.1,'#ffe9a0',{em:1,noCast:true});D(BOX,M(m,.3,.6,0,0,0,0,.28,.26,.3),'#e9dcc3');}
    canoe(-3.2,-.08+sin(T)*.02,-4.7,.3,'#8b4a2c');hippo(2.6,-.3+jump(S,'hippoTap')*1.1+sin(T*.7)*.05,-6,-.35);
    if(S.on){const b=.5-.5*cos(S.t*TAU/8),r=.2+b*.38;BALL(null,0,1.9,.3,r,r,r,'#9fc7ff',{em:.75,rim:.9,noCast:true});D(RING,M(null,0,1.9,.3,0,0,0,.66,.66,.25),'#f0f6ff',{em:.9,noCast:true});}
    crest(-2.25,-.55,'RITUALS','slow down here',{w:1.75,lift:.55});},
  hits:[['drumTap',[2.45,.6,1],['Boom ba-boom!']],['hippoTap',[2.6,.3,-6],['Hrmph.','The hippo was relaxing first.']],['fisher',[2.55,1,-.5],['A good evening for it.','Watch the lamps come on.']]],
  panel(S){const STEPS=[['Arrive','Sit by the water. Let your shoulders drop.'],['Breathe','In for four, out for four.'],['Name one thing','What went right today?'],['Let it rest','The lake can hold the rest until tomorrow.']];
    if(S.on)return card(STEPS[S.step][0],STEPS[S.step][1],btn('next',S.step<3?'Next':'Finish',1)+btn('stopR','Stop'));
    return card('Sit by the lake','An evening wind-down: 4 steps, about 5 minutes.',btn('ritual','Start by the fire',1,'','rituals')+btn('drumBtn','Play the drum'));}},

journeys:{name:'Journeys',line:'one day at a time',hello:'No hurry. The canoe waits for you.',time:'day',hat:'#e0bd6a',start:[0,0],water:{level:0,at:[0,-6,34,22]},boat:true,
  ground:{h:(x,z)=>{const l=1-min(1,hyp((x+5.2)/3,(z+4)/3.4)),r=1-min(1,hyp((x-8)/5,(z+17)/5)),f=max(0,-30-z)*.25+max(0,abs(x)-13)*.18;return -1+l*1.7+r*2.6+f;},c:earth('#74ac46','#b4c65c')},grass:['#6d9f3a','#d3d66c'],
  hills:['#8fbb74','#8cae9a','#a6bac6'],hillsAt:-34,
  build(){POSTS.forEach(([x,z])=>D(CYL,M(null,x,-.4,z,0,0,0,.07,1.15,.07),'#70492c'));
    for(let i=0;i<9;i++)D(BOX,M(null,-.2+i*.02,.09,3.85+i*.24,0,0,0,.72,.04,.105),i%2?'#b07c4f':'#a06f45');for(const s of[-.75,.75])for(const z of[3.85,5])D(CYL,M(null,-.2+s,-.4,z,0,0,0,.07,.85,.07),'#70492c');
    swaying(.03,()=>{for(let i=0;i<110;i++){const x=rnd(-7,7),z=rnd(-9,4);if(abs(x)<2.9&&z>-6)continue;const h=rnd(.3,.75);rod(null,[x,-.3,z],[x+rnd(-.08,.08),h,z],.015,'#7fae46');if(i%3===0)D(DOT,M(null,x,h,z,0,0,0,.035,.1,.035),'#8a5434');}});
    for(const[x,z,s]of[[-2.6,3.2,1],[2.7,2.9,1.1],[2.9,-.4,.85],[-2.9,.2,.9],[2.5,4.4,.8],[-2.2,4.7,.7],[3.2,-4,1],[-2.3,-7,.9]]){stampMesh(blooms(),M(null,x,.02,z,0,x,0,s));stampMesh(blooms(),M(null,x+.35,.025,z+.25,0,z,0,s*.7));stampMesh(lotus(),M(null,x,.04,z,0,z,0,s));}
    tree('palm',-5.4,-4.2,1.1);tree('fruit',-6.6,-2.4,.8);hut(-4.6,-5.2,.75);border(-4.3,-2.6,.8,.6,22,['tulip','gold','daisy']);bush(-4,-4.3,.5);
    hut(7,-15.5,1.4);hut(9.4,-17,1.1);tree('palm',5.6,-15,1.5);tree('oak',11,-14,1.3);
    rod(null,[3.4,-.4,-9.4],[3.4,2.4,-9.4],.06,'#70492c');D(BOX,M(null,3.85,2.1,-9.4,0,0,0,.45,.24,.02),'#e0503d',{em:.25});},
  draw(S){POSTS.forEach(([x,z],i)=>{const lit=i<S.day;BALL(null,x,.86,z,.13,.13,.13,lit?'#ffd15c':'#c9cbc2',{em:lit?.9:0,gloss:.5});board(null,x,.5,z+.09,.4,.34,[[String(S.posts[i]),200]],{bg:lit?'#ffd15c':'#f4ead8'});});
    const x=S.bx.x,z=S.bz.x,y=sin(T*1.6)*.035,ry=S.ry;canoe(x,y-.04,z,ry,'#a0522d');person(null,x-cos(ry)*.82,z+sin(ry)*.82,{y:y+.15,s:.72,ry:.2,dress:'#c2483c',band:'#f4ead8',hat:'#c2483c',paddle:true,wave:bounce(S)('paddler')>0});
    // a sailing boat going by
    const n=M(null,-3+sin(T*.14)*3.5,.05+sin(T)*.03,-15,0,.1,sin(T*.9)*.02);D(SPH,M(n,0,.2,0,0,0,0,1.8,.42,.55),'#c9654a',{gloss:.4});D(BOX,M(n,0,.45,0,0,0,0,1.3,.06,.4),'#e8d2a8');rod(n,[.1,.4,0],[.1,3,0],.045,'#6e4a33');for(let i=0;i<7;i++){const k=i/7;D(BOX,M(n,.14+(1-k)*.5,.85+i*.29,0,0,0,0,(1-k)*.5+.03,.15,.015),i%2?'#fff4dc':'#f2a86a',{em:.25});}D(BOX,M(n,.32,3.02,0,0,0,sin(T*4)*.1,.2,.09,.01),'#e0503d',{em:.3});
    hippo(3.7,-.32+jump(S,'hippoM')*1.1,1.7,-.7);
    butterfly(-3.6,1.4,-2.8,1,'#ffb13c');butterfly(2.2,1,3,2,'#8fb4ff');
    post(null,3,-9.6,2.6,.8,[['THE FAR BANK',110],['day '+S.total,60]],{y:-.3,lift:.75,bg:'#fff4d8'});crest(-1.85,-3.6,'JOURNEYS','one day at a time',{w:1.85,y:-.4,lift:1.2});},
  hits:[['paddler',[0,1,0],['One stroke at a time.','No hurry out here.']],['hippoM',[3.7,.3,1.7],['Blub.','Stay on your side, friend.']]],
  panel(S){const line=['Leave the phone in another room.','Drink something before you read anything.','Step outside for two minutes.','Write one line first.','Open the curtains slowly.','Eat sitting down.','Choose what to keep.'][min(S.day,6)];
    return card('Seven days of quieter mornings',S.day<7?`Day ${S.day+1} is next. No dates slip.`:'You reached the far bank.',(S.day<7?btn('paddle','I did today’s step',1,'','journeys'):btn('rerow','Paddle it again',1))+btn('drumBtn','Beat the drum'),S.day<7?line:'');}},

sky:{name:'Sky',line:'stand still and look up',hello:'Stand here and look up.',time:'day',hat:'#ffd12e',coat:true,start:[-1.4,1.5],
  ground:{h:(x,z)=>z<-5?max(-5,(z+5)*2.2):rolling(.3,11)(x,z),c:earth('#54a046','#8fbc52',(x,z)=>.95-abs(x+.4-sin(z*.8)*.6)*1.6,(c,x,z)=>z<-4.4?hex('#5a4c42'):c)},grass:['#3f9038','#aed060'],
  water:{level:-3.6,at:[0,-9,30,4.4]},hills:['#6f9a66','#7c9a8e','#9aaebc'],hillsAt:-24,
  build(){D(BOX,M(null,0,-1.2,-14,0,0,0,30,4.2,1),'#5a4c42');for(let i=-12;i<=12;i++){canopy(i*1.3,3.15+rnd(-.1,.25),-13.9,.8,['#3f7a40','#52914a','#356b38'],26,.62,.14);}
    for(const x of[-3.4,2.6]){D(BOX,M(null,x,-.3,-12.9,0,0,0,.22,3.3,.06),'#66564a');canopy(x,3.15,-12.9,.45,['#52914a','#3f7a40'],30,.7,.12);}
    const b=M(null,5.4,.55,-9);D(BOX,M(b,0,0,0,0,0,0,3.6,.08,.35),'#5a6478');D(ARCF,M(b,0,-2.5,0,0,0,0,3,2.45,3),'#5a6478');for(let i=-4;i<=4;i++){const x=i*.6;rod(b,[x,-2.5+2.45*Math.sqrt(max(0,1-x*x/9)),0],[x,0,0],.035,'#5a6478');}for(let i=-6;i<=6;i++)rod(b,[i*.55,.08,.3],[i*.55,.42,.3],.02,'#c9cbd2');rod(b,[-3.6,.42,.3],[3.6,.42,.3],.025,'#c9cbd2');
    for(let i=-12;i<=12;i++){const x=i*.55;if(abs(x)<6){D(CYL,M(null,x,0,-4.2,0,0,0,.05,.55,.05),'#70492c');rod(null,[x,.45,-4.2],[x+.55,.45,-4.2],.028,'#8a5a36');}}
    for(let i=0;i<18;i++){const x=(i%2?-1:1)*rnd(1.7,6);rock(x,rnd(-4.6,-4),rnd(.16,.34),-.05,'#8f8a80');}
    // stargazing deck
    D(CYL,M(null,-2.75,0,.2,0,0,0,.95,.14,.95),'#a9744a');D(DISC,M(null,-2.75,.12,.2,0,0,0,.78),'#c08a58',{noCast:true});for(const a of[0,2.1,4.2])rod(null,[-2.85+cos(a)*.3,.12,.05+sin(a)*.3],[-2.85,.85,.05],.025,'#4a3a2a');D(CYL,M(null,-2.62,.72,.18,-.9,-.55,0,.11,.8,.11),'#f2bc55',{gloss:1,rim:.6});
    border(2.9,2.6,.8,1.1,30,['daisy','blue','lavender']);border(-2.9,2.8,.8,1,26,['blue','daisy']);bush(3.6,.4,.5);bush(-3.7,-2,.6);
    tree('baobab',-4,-2.6,1.05);tree('palm',4.3,-2.8,.9);tree('palm',-6,-1,1.1);},
  draw(S){for(let i=0;i<52;i++){const x=-7.2+i*.28;if(abs(x-2.6)<.4||abs(x+3.4)<.25)continue;D(BOX,M(null,x,-.3,-12.98+rnd0(i)*.04,0,0,0,.15,3.25+rnd0(i+9)*.15,.02),['#cfeaf6','#e3f5fc','#bfe0f0'][i%3],{em:.75,noCast:true});}
    for(let i=0;i<150;i++){const x=-7.2+rnd0(i)*14.4;if(abs(x-2.6)<.5||abs(x+3.4)<.35)continue;const y=2.6-((T*3.6+rnd0(i+7)*7)%5.8);D(DOT,M(null,x,y,-12.85,0,0,0,.05,.42,.03),'#ffffff',{em:.95,noCast:true,rim:0});}
    for(let i=0;i<34;i++)D(PEBBLE,M(null,-7+i*.42,3+sin(T*3+i)*.05,-12.9,0,i,0,.3,.14,.2),'#f4fcff',{em:.8,noCast:true});
    for(let i=0;i<20;i++){const x=-7+i*.74,s=.5+sin(T*1.4+i)*.08;D(SPH,M(null,x,-2.9+sin(T+i*2)*.15,-12.2,0,0,0,s,s*.7,s*.6),'#eef6ff',{alpha:.16,noRecv:true});}
    ['#ff5a5a','#ff9a3c','#ffe14a','#5fd06a','#4fb4f5','#8a6ae0'].forEach((c,i)=>D(BOW,M(null,-1.2,.2,-11,0,0,0,4.7-i*.13),env.night>.6?mix3(hex(c),[.9,.92,1],.75):c,{alpha:env.night>.6?.3:.42,em:1,noRecv:true,rim:0}));
    elephant(2.35,0,-1.7,-.55,S.spray!=null?max(0,sin(clamp((T-S.spray)/1.8,0,1)*PI)):0);
    butterfly(2.8,1,2.6,2,'#8fb4ff');butterfly(-3,1.4,2.4,0,'#fff06a');crest(-1.2,-1.1,'SKY','stand still and look up',{w:2,lift:.65});},
  hits:[['ele',[2.35,1.4,-.9],['Pffffshhh!','Now you look like the falls too.']],['falls',[0,.8,-12],['Hear that roar?']],['scope',[-2.7,.9,.2],['I can see your mornings from here.']]],
  panel(S){if(S.sky)return card(S.con!=null?`You kept coming back to ${['your inbox','mornings','walking'][S.con]}`:'18 nights in November',S.con!=null?['5 nights, up from 1 in October.','3 nights, often alongside your inbox.','4 nights, every one Okay or lighter.'][S.con]:'Each answered evening is a star. Tap a shape.',(S.con!=null?btn('letter','What Zuri sees',1)+btn('con','Whole sky',0,'-1'):btn('letter','Zuri’s letter',1))+btn('down','Look down'),S.con!=null?['I opened it before I was even out of bed.','Coffee on the step, nothing else for ten minutes.','The long way home was the best part.'][S.con]:'');
    if(S.letter)return card('A letter from Zuri','Five nights this month you came back to your inbox. I wonder what one morning without it first would feel like.',btn('practice','Plant it as a practice',1,'','plant')+btn('down','Close'));
    return card('Your sky','Stand by the falls and look up.',btn('up','Look up',1,'','sky')+btn('spray','Say hi to the elephant'));}},

keepsakes:{name:'Keepsakes',line:'sealed until their day',hello:'Some things are worth waiting for.',time:'day',hat:'#8a6a3f',start:[-1.7,1.4],
  ground:{h:rolling(1,8),c:earth('#6ea646','#b0bd58',(x,z)=>1.25-hyp(x*.52,z-.4)*.47)},grass:['#5a9238','#cccc62'],hills:['#86b46c','#86a690','#a2b4c0'],
  build(){const stone=(x,y,z,sx,sy,sz,a)=>D(PEBBLE,M(null,x,y,z,0,a,0,sx,sy,sz),'#bda694',{rim:.3});
    stone(-1.1,.9,-3.4,1.9,1.5,1.1,.1);stone(1.6,.65,-3.6,1.4,1.1,.9,.2);stone(.2,2.55,-3.8,1.05,.75,.8,.2);stone(-3.4,.4,-2.4,.8,.6,.7,2);stone(3.6,.5,-2.6,.9,.75,.8,.8);
    for(let i=0;i<8;i++)canopy(rnd(-2.6,2.6),rnd(.1,.3),-2.7+rnd(-.5,.2),rnd(.25,.4),['#4a9243','#62a84a'],30,.7,.08);canopy(.2,3.3,-3.9,.5,['#4a9243','#62a84a'],50,.6,.09);
    D(BOX,M(null,-6,2.4,-19,0,0,0,3.2,2.4,.8),'#7d6a60');D(DISC,M(null,-6,.06,-17,0,0,0,2.6,1,1.4),'#5fb4d0',{gloss:1,noCast:true,em:.2});
    // treasure chest
    const c=M(null,-2.7,0,.6,0,.5,0);D(BOX,M(c,0,.22,0,0,0,0,.42,.22,.28),'#8a5a36',{gloss:.3});D(CYL,M(c,-.42,.44,0,0,0,-PI/2,.27,.84,.27),'#9d6a42',{gloss:.4});for(const x of[-.27,.27])D(BOX,M(c,x,.3,.285,0,0,0,.04,.3,.015),'#e0ab46',{gloss:1});D(DOT,M(c,0,.42,.3,0,0,0,.07,.09,.04),'#ffd86a',{gloss:1});
    path([[.5,5.6],[0,3],[0,2]],.34);border(-2.9,2.7,.8,1.1,32,['tulip','daisy','gold']);border(2.8,2.6,.8,1.1,32,['lavender','daisy','blue']);roses(3.35,-.9,.42,'#ff6f61');bush(-3.6,-.9,.5);mushroom(2.4,1.7,.13);
    tree('acacia',4.8,-6,1.5);tree('oak',-5.2,-6.5,1.3);tree('baobab',7.5,-13,1.3);tree('fruit',-7,-4,1);},
  draw(S){picture(M(null,-1.1,1.15,-2.21,-.12,0,0),'art1',1.9,1.25,paintArt(0),{px:[512,336]});picture(M(null,1.55,.85,-2.62,-.12,.06,0),'art2',1.3,.95,paintArt(1),{px:[384,280]});
    for(let i=0;i<28;i++){const x=-7.6+(i%7)*.5,y=4.7-((T*2.6+i*1.37)%4.6);D(BOX,M(null,x+rnd0(i)*.3,y,-18.1,0,0,0,.09,.42,.03),'#e6f6ff',{em:.75,noCast:true});}
    POTS.forEach(([x,z],i)=>{const l=S.labels[i],op=S.openI===i,m=M(null,x,0,z);D(POT,m,['#b5562f','#c9744f','#9a4a34'][i],{gloss:.35,rim:.4});D(RING,M(m,0,.45,0,PI/2,0,0,.34,.34,.5),'#f4ead8');
      const lid=op?S.lid.x:0;D(SPH,M(m,lid*.5,.73+lid*.75,0,0,0,-lid*.8,.2,.07,.2),'#8a3f28',{gloss:.5});board(m,0,.27,.4,.66,.24,[[l,100]],{bg:'#fff4d8'});if(S.ready[i]&&!op){const y=1.25+abs(sin(T*3))*.12;D(BEAK,M(null,x,y,z,PI,0,0,.13,.24,.13),'#ffd15c',{em:.8});}
      if(op&&S.lid.x>.3){const e=M(m,0,1.35+sin(T*2)*.07,0,0,sin(T)*.4,0);D(BOX,M(e,0,0,0,0,0,0,.28,.19,.02),'#fbf6ec',{em:.5});BALL(e,0,0,.035,.07,.07,.035,'#c8506a');}});
    if(S.seal!=null){const k=clamp((T-S.seal)/1.3,0,1);if(k<1){const to=S.sealTo||POTS[2],x=lerp(-2.6,to[0],ease(k)),y=lerp(1.2,.8,k)+sin(k*PI)*1.6;D(BOX,M(null,x,y,lerp(.6,to[1],k),k*2,k*7,0,.28,.19,.02),'#fbf6ec',{em:.4});}}
    person(null,2.55,.1,{ry:-.6,dress:'#c2483c',band:'#2f8f6b',wrap:'#ffd15c',wave:bounce(S)('guide')>0,y:jump(S,'guide')});
    butterfly(-2.4,1.2,2.4,3,'#ff8fc4');butterfly(2.4,1.4,2.2,1,'#ffb13c');crest(-2.15,-1,'KEEPSAKES','sealed until their day',{w:1.95,lift:.7});},
  hits:[['jar',[.05,.6,1.55],[]],['guide',[2.55,1,.1],['These paintings have waited a very long time.','Your pots can wait a while too.']],['art',[-1.1,1.2,-2.2],['Someone kept this here, long ago.']]],
  panel(S){if(S.open)return card('To me, a year on','Sealed last December.',btn('closePot','Keep it safe',1)+btn('sealIt','Seal something'),'You were braver than you felt.');
    return card('Sealed until their day','One clay pot opens today: the one marked Birthday.',btn('openPot','Open the pot',1,'','keepsakes')+btn('sealIt','Seal something'));}},

privacy:{name:'Privacy',line:'yours alone',hello:'Your own yard. Lock it if you like.',time:'day',hat:'#ffd12e',start:[1.5,1.6],
  ground:{h:rolling(.8,9),c:earth('#77ab46','#aec25a',(x,z)=>z>-1.6?1.15-abs(x)*.55:0)},grass:['#639a38','#c8d266'],hills:['#90bd72','#8cae94','#a4b8c2'],
  build(){path([[.4,5.6],[0,3],[0,-1.2],[0,-3]],.4,'#e0d4bc');
    for(const s of[-1,1]){D(BOX,M(null,s*3.2,.8,-1.2,0,0,0,1.65,.8,.14),'#f0e2c6');D(BOX,M(null,s*3.2,1.65,-1.2,0,0,0,1.7,.07,.2),'#c0604a');D(BOX,M(null,s*1.5,.95,-1.2,0,0,0,.2,.95,.22),'#d3c0a0');
      for(let i=0;i<13;i++)canopy(s*(1.95+i*.24),1.66+rnd(-.06,.1),-1.06,rnd(.14,.24),['#3f8a40','#57a449'],18,.75,.075);for(let i=0;i<8;i++)rose(s*(2+i*.38),1.62+rnd(-.2,.18),-.86,norm([rnd(-.3,.3),.3,1]),pick(['#ff5f86','#ffb3c8','#ffffff']));}
    for(const[x,z]of[[-1,0],[.95,.9]])rock(x,z,.11);
    hut(-3.3,-4.6,.75);D(BOX,M(null,.1,.75,-4.6,0,0,0,1.3,.75,.8),'#fbe3bd');for(const s of[-1,1]){D(BOX,M(null,.1,1.78,-4.6+s*.47,s*.5,0,0,1.5,.05,.57),'#5a86b0',{gloss:.6});for(let i=-6;i<=6;i++)D(BOX,M(null,.1+i*.23,1.83,-4.6+s*.47,s*.5,0,0,.02,.04,.57),'#4a729c');}
    D(BOX,M(null,.1,.5,-3.79,0,0,0,.24,.5,.02),'#c0604a');for(const s of[-1,1]){D(BOX,M(null,.1+s*.75,.85,-3.79,0,0,0,.27,.23,.02),'#bfe6ff',{gloss:1,em:.25});D(BOX,M(null,.1+s*.75,.55,-3.74,0,0,0,.32,.05,.07),'#8a5a36');for(let i=0;i<4;i++)daisy(.1+s*.75-.21+i*.14,-3.74,.12,'#ff7f9a',.58);}
    border(-2.6,.1,.95,.8,34,['tulip','daisy','lavender','blue']);border(2.85,-.2,.8,.7,28,['daisy','gold','tulip']);border(-2.6,2.8,.8,1,28,['lavender','daisy']);border(2.7,3,.8,.9,26,['gold','blue','daisy']);bush(-3.6,1.4,.55);bush(3.6,1.6,.5);
    tree('fruit',2.9,-4.4,1.15);tree('blossom',-6,-3,.95);tree('oak',6,-6,1.1);tree('acacia',-7,-9,1.5);
    rod(null,[1.95,0,.55],[1.95,.75,.55],.04,'#70492c');D(BOX,M(null,1.95,.9,.55,0,-.3,0,.24,.15,.17),'#e0503d',{gloss:.6});D(CYL,M(null,1.71,1.05,.62,0,-.3,-PI/2,.17,.48,.17),'#e0503d',{gloss:.6});},
  draw(S){const k=S.gate.x;for(const s of[-1,1]){BALL(null,s*1.5,2.05,-1.2,.17,.17,.17,'#ffe9a0',{em:.3+env.night*.7});
      const d=M(null,s*1.3,0,-1.2,0,s*(1-k)*1.6,0);for(let i=0;i<6;i++){D(CYL,M(d,-s*(.1+i*.22),.1,0,0,0,0,.04,1.5,.04),'#35455a',{gloss:.8});D(BEAK,M(d,-s*(.1+i*.22),1.58,0,0,0,0,.07,.17,.07),'#d9a441',{gloss:1});}for(const y of[.35,1.3])D(BOX,M(d,-s*.65,y,0,0,0,0,.66,.05,.05),'#35455a',{gloss:.8});}
    board(null,0,1.02,-1.08,1.15,.4,[[k>.6?'LOCKED':'WELCOME',110,'#fff']],{bg:k>.6?'#b8433a':'#1f7a4c',edge:'#f4f0e6'});
    if(k>.85){BALL(null,0,.66,-1.05,.14,.13,.08,'#f5c86b',{gloss:1,em:.3});D(ARC,M(null,0,.77,-1.05,0,0,0,.09,.11,.1),'#d8a441',{gloss:1});}
    board(null,2.55,.95,-1.02,1.3,.52,[['KNOCK FIRST',80],['private garden',46]],{bg:'#fff4d8'});
    cat(-2.3,1.72,-1.1,.5);dog(2.45,.4,-.6,k>.5);if(k>.8)D(SPH,M(null,0,0,-2.8,0,0,0,4.8,3.6,3.6),'#9fc7ff',{alpha:.04,rim:.7,noRecv:true});
    butterfly(-2.4,1.2,.6,0,'#ffb13c');butterfly(2.4,1.1,2.8,3,'#8fb4ff');crest(0,-2.4,'PRIVACY','yours alone',{w:1.9,lift:1.55});},
  hits:[['gateTap',[0,1,-1.2],[]],['dogTap',[2.45,.4,.4],['Woof! I’m on guard.','…five more minutes.']],['catTap',[-2.3,1.95,-1.1],['Purr. I saw nothing.']]],
  panel(S){const on=(k,l)=>btn('tog',`${l}: ${S[k]?'on':'off'}`,0,k);
    return card(S.gate.t?'The gate is locked':'Your own yard','Lock your personal space behind your fingerprint.',btn('lock',S.gate.t?'Unlock':'Lock the gate',1,'','privacy')+on('shield','Screenshot shield')+on('obs','Obsidian copy')+on('d1','Day One export'));}}
};
const ORDER=['garden','journal','seeds','practices','rituals','journeys','sky','keepsakes','privacy'];
/* marks in the style of very old rock art, drawn here */
function paintArt(v){return(c,W,H)=>{c.strokeStyle=c.fillStyle='rgba(150,48,30,.92)';c.lineCap='round';c.lineWidth=11;
  if(!v){for(const r of[20,44,68]){c.beginPath();c.arc(W*.24,H*.46,r,0,7);c.stroke();}c.beginPath();c.ellipse(W*.68,H*.4,70,34,0,0,7);c.fill();for(const d of[-48,-18,20,50]){c.beginPath();c.moveTo(W*.68+d,H*.46);c.lineTo(W*.68+d*1.1,H*.68);c.stroke();}
    c.beginPath();c.moveTo(W*.8,H*.34);c.quadraticCurveTo(W*.9,H*.24,W*.88,H*.12);c.stroke();for(let i=0;i<7;i++){c.beginPath();c.arc(W*.46+i*34,H*.86,8,0,7);c.fill();}}
  else{for(let i=0;i<5;i++){c.beginPath();c.moveTo(40+i*42,50);c.lineTo(20+i*42,150);c.stroke();}c.beginPath();c.arc(W*.72,H*.62,46,0,7);c.stroke();for(let i=0;i<8;i++){const a=i*PI/4;c.beginPath();c.moveTo(W*.72+cos(a)*58,H*.62+sin(a)*58);c.lineTo(W*.72+cos(a)*82,H*.62+sin(a)*82);c.stroke();}}};}
