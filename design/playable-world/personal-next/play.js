'use strict';
/* Things to do with your hands. grab() decides what a finger has hold of; if nothing, the drag
   looks around as before. Each toy does something real, and every one also has a button. */
DATA.wild||=[];

/* ---------- light and weather ---------- */
const WX={kind:'clear',soft:false,rain:0,foot:()=>zuri.held||zuri.fall?[0,-9,0]:[zuri.x,zuri.y,zuri.z],
  shade(g,S){const k=S?.sky?0:this.rain;if(k<.02)return g;const o={};for(const f in g)o[f]=Array.isArray(g[f])?(['top','mid','hor'].includes(f)?mix3(g[f],mix3([.45,.52,.6],[.1,.11,.2],env.night),.62*k):f==='lit'||f==='sunC'?g[f].map(v=>v*(1-.42*k)):g[f]):g[f];o.dir=g.dir;return o;},
  tick(dt){const want=this.kind==='rain'||this.soft?1:0;this.rain+=(want-this.rain)*min(1,dt*1.2);if(this.soft&&TALK.on&&!zuri.held)zuri.prop='umbrella';else if(zuri.prop==='umbrella')zuri.prop=null;
    if(this.kind==='petals'&&!REDUCED&&scene==='town'&&rnd()<dt*14)parts.push({p:[rnd(-4,4),4,rnd(-3,3)],v:[rnd(-.5,.3),-.6,rnd(0,.3)],g:0,life:6,age:0,c:hex(pick(['#ffb3d1','#ffd9e8','#fff'])),s:.12,k:1});
    if(this.rain>.4&&PLACES[here]?.pools&&!REDUCED&&rnd()<dt*7)ripple(1.75+rnd(-1,1),1.35+rnd(-.9,.9));},
  draw(){if(this.rain<.05||scene!=='town'||cur().S.sky)return;const W=stage.clientWidth,H=stage.clientHeight,n=Math.round(90*this.rain);L.strokeStyle='#e8f4ff';L.lineWidth=1.1;L.lineCap='round';for(let i=0;i<n;i++){const z=.5+rnd0(i)*.9,x=(rnd0(i+50)*W*1.2+(REDUCED?0:T*30*z))%(W*1.1),y=((rnd0(i+90)+(REDUCED?0:T*1.5*z))%1)*H*1.1-20;L.globalAlpha=.16*z+.1;L.beginPath();L.moveTo(x,y);L.lineTo(x-3*z,y+17*z);L.stroke();}L.globalAlpha=1;}};

/* ---------- where a finger points ---------- */
const rayOf=(x,y)=>{const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th;return norm(add(add(cam.f,cam.r,nx),cam.u,ny));};
const onPlane=(x,y,h=0)=>{const d=rayOf(x,y);if(d[1]>-.02)return null;const k=(h-cam.eye[1])/d[1];return k>0?add(cam.eye,d,k):null;};
/** The upright plane that faces you, through a point: for lifting things. */
const onCard=(x,y,p)=>{const d=rayOf(x,y),n=[cam.f[0],0,cam.f[2]],k=dot(sub(p,cam.eye),n)/dot(d,n);return add(cam.eye,d,k);};
const lob=(p,v,g,t)=>[p[0]+v[0]*t,p[1]+v[1]*t-g*t*t/2,p[2]+v[2]*t];

/* ---------- objects ---------- */
const TPOT=lathe([[.02,0],[.17,0],[.25,.1],[.26,.2],[.2,.31],[.11,.35],[.02,.35]],20),BASKET=lathe([[.02,0],[.3,0],[.4,.32],[.36,.32],[.28,.06],[.02,.06]],20);
const TEA=[.62,2.42];
function teaTable(S){const[x,z]=TEA,b=M(null,x,0,z);
  D(CYL,M(b,0,0,0,0,0,0,.44,.36,.44),'#8b6a4e',{rim:.2});for(const r of[.12,.25])D(RING,M(b,0,.362,0,PI/2,0,0,r,r,.2),'#a9835f',{noCast:true});D(DISC,M(b,0,.36,0,0,0,0,.35),'#d9b88a');
  D(DISC,M(b,0,.372,0,0,0,0,.33),'#f7dfe6',{noCast:true});for(let i=0;i<14;i++){const a=i/14*TAU;BALL(b,cos(a)*.33,.366,sin(a)*.33,.05,.008,.05,'#fff7f2',{noCast:true});}
  const pour=S.pour!=null?clamp(1-abs(T-S.pour-.7)/.7,0,1):0,p=M(b,.06,.375+pour*.2,-.14,0,-.5,pour*-.75);
  D(TPOT,p,'#f6c0d1',{gloss:.9,rim:.6});D(RING,M(p,0,.2,0,PI/2,0,0,.255,.255,.35),'#fff6ea',{gloss:.5});BALL(p,0,.38,0,.045,.045,.045,'#e0655f',{gloss:.9});rod(p,[-.2,.12,0],[-.4,.3,0],.04,'#f6c0d1',{gloss:.8});D(RING,M(p,.29,.18,0,0,0,0,.09,.11,.28),'#f6c0d1',{gloss:.8});
  if(!TALK.on)teacup(M(b,-.2,.375,.08,0,2.4,0));teacup(M(b,.12,.375,.2,0,-.6,0),'#d9ecff');
  // the paper, rolled up with a ribbon
  const g=M(b,.27,.42,-.02,0,.9,PI/2);D(CYL,M(g,0,-.16,0,0,0,0,.05,.32,.05),'#fbf6ea',{rim:.4});D(RING,M(g,0,0,0,PI/2,0,0,.054,.054,.6),'#e0655f');
  for(const[a,c]of[[-.2,.08],[.12,.2]])if(pass==='main'&&!REDUCED&&rnd0(Math.floor(T*20)+a*9)<.18)parts.push({p:[x+a,.56,z+c],v:[.02,.26,0],g:0,life:1.3,age:0,c:[1,1,1],s:.4,k:0});}
/* string lights: a slack line with bulbs that wake up as it gets dark */
const bulbs=(a,b,n,sag)=>{let q=a;for(let i=1;i<=n;i++){const k=i/n,p=[lerp(a[0],b[0],k),lerp(a[1],b[1],k)-sin(k*PI)*sag,lerp(a[2],b[2],k)];rod(null,q,p,.007,'#4a3a2a');if(i<n)BALL(null,p[0],p[1]-.07,p[2],.045,.06,.045,['#ffe29a','#ffb3a0','#bfe6ff'][i%3],{em:.35+.65*env.night,noCast:true});q=p;}};
/* better koi: a tapering body, patches, and a tail that swims; they come when there is food */
koi=function(cx,cz,y,i){const S=PLACES.garden.S,fd=S.food&&T-S.food.t<5?S.food:null,t=(REDUCED?0:T*(.42+i*.09))+i*1.9,e=.62-i*.06;let x=cx+cos(t)*e,z=cz+sin(t)*e*.8,h=Math.atan2(-sin(t),cos(t)*.8);
  if(fd){const k=ease(clamp((T-fd.t-.3)/1.1,0,1))*ease(clamp((5-(T-fd.t))/1,0,1)),a=i*1.6+T*1.3,fx=fd.x+cos(a)*.17,fz=fd.z+sin(a)*.17;x=lerp(x,fx,k);z=lerp(z,fz,k);h=lerp(h,Math.atan2(-cos(a),-sin(a)),k);}
  let ry=0,up=y;if(i===0&&S.leap!=null){const k=(T-S.leap)/.95;if(k<1){up=y+sin(k*PI)*.95;ry=lerp(-1.1,1.1,k);x=lerp(1.3,2.2,k);z=1.5;h=PI/2;}else{S.leap=null;ripple(2.2,1.5);puff([2.2,.12,1.5],22,{spread:.9,up:2,g:-6,life:.6,c:'#dff4ff',s:.1,k:1});beep(300,.2,.06);}}
  const m=M(null,x,up,z,ry,h,0,i===0&&S.leap!=null?1.5:1.15),c=['#fff3e6','#ff7a2e','#ffd34a','#fff3e6'][i],c2=['#ff6a2a','#fff3e6','#ff8f2e','#2f3350'][i],o={em:.3,noCast:true,gloss:.6},sw_=sin(T*(fd?14:7)+i)*.35;
  D(DOT,M(m,0,0,.02,0,0,0,.07,.045,.15),c,o);D(DOT,M(m,sw_*.03,0,-.12,0,sw_*.4,0,.042,.03,.1),c,o);D(DOT,M(m,.015,.022,.05,0,0,0,.045,.03,.06),c2,o);D(DOT,M(m,-.01,.022,-.07,0,0,0,.034,.025,.045),c2,o);
  D(LEAF,M(m,sw_*.07,0,-.24,0,sw_,0,.075,.02,.085),c,o);for(const s of[-1,1]){D(LEAF,M(m,s*.075,0,.05,0,s*1.1,0,.03,.01,.06),c,o);BALL(m,s*.04,.022,.12,.01,.01,.01,'#17101a',{noCast:true,rim:0});}};
const WILD=['tulip','daisy','lavender','blue','gold','rose2'];
const wildProto=(k,v)=>proto('wild'+k+v,()=>{for(let i=0;i<v;i++)rnd();if(k==='rose2'){stem(0,0,.42);rose(0,.45,0,norm([0,1,.6]),pick(['#ff5f86','#ffb3c8','#ff8a6c']));}else bloom(k,0,0);});
const bee=(cx,cy,cz,i)=>{const t=(REDUCED?0:T*(1.1+i*.2))+i*2.4,x=cx+sin(t)*.35,y=cy+sin(t*2.7)*.09,z=cz+cos(t*.9)*.3,m=M(null,x,y,z,0,Math.atan2(cos(t),-sin(t*.9)),0);BALL(m,0,0,0,.034,.032,.05,'#ffc531',{rim:.4});for(const a of[-.012,.02])D(RING,M(m,0,0,a,0,0,0,.034,.032,.35),'#2a1f1a',{noCast:true});for(const s of[-1,1])D(LEAF,M(m,s*.035,.035,0,0,s*.4,s*(.4+(REDUCED?0:sin(T*60)*.4)),.05,.01,.035),'#ffffff',{em:.6,noCast:true});};
const veg=(k,m)=>{if(k===0){for(let i=0;i<7;i++){const a=i*2.4;D(PETAL,M(m,0,0,0,-.5,a,0,.13,.16,.15),i%2?'#86c955':'#a4dc68',{rim:.4});}D(PUFF,M(m,0,.06,0,0,0,0,.07),'#c4e884');}else if(k===1){D(PUFF,M(m,0,.08,0,0,0,0,.1,.085,.1),'#ef4634',{gloss:.9,rim:.5});for(let i=0;i<5;i++)D(LEAF,M(m,0,.16,0,0,i*1.25,0,.02,.02,.06),'#4f9a45');}else if(k===2){BALL(m,0,.09,0,.075,.13,.075,'#7d3f96',{gloss:.9,rim:.5});D(BEAK,M(m,0,.2,0,PI,0,0,.05,.06,.05),'#5f9a48');}else{BALL(m,0,.09,0,.075,.1,.075,'#ffd23c',{gloss:.9,rim:.5});rod(m,[0,.17,0],[.02,.24,0],.014,'#5f9a48');}};

/* ---------- the toys ---------- */
const BIN=[1.42,2.35],BALLP=[1.15,1.75];
const PLAY={canP:null,trace:null,
  reset(){zuri.held=false;zuri.fall=null;zuri.y=max(0,zuri.y);zuri.lean.t=0;this.canP=null;this.trace=null;for(const k in PLACES){const S=PLACES[k].S;S.tool=null;S.pull=null;S.shot=null;S.hold=null;S.sw=null;S.pot=null;S.leaf=null;S.caught=null;}},
  /* Zuri watches your finger */
  eye(x,y){const p=scene==='town'&&project([zuri.x,zuri.y+.6,zuri.z]);if(!p)return;zuri.lookTo=[clamp((x-p[0])/120,-1,1),clamp((p[1]-y)/120,-1,1)];zuri.lookT=T+2.4;},
  poke(){const l=[['giggle','That tickles!'],['giggle','Again. No, don’t. Again.'],['gasp','Rude! Do it again.'],['side','I felt that.']],[f,s]=l[(this.pk=(this.pk??-1)+1)%l.length];feel(f,2);if(!TALK.on)say(s,zTop(),2);},
  zuri(dt){if(zuri.lookT&&T>zuri.lookT){zuri.lookT=0;zuri.lookTo=[0,0];}for(const i of[0,1])zuri.look[i]+=(zuri.lookTo[i]-zuri.look[i])*min(1,dt*12);zuri.lean.step(dt);if((zuri.held||zuri.fall||scene==='town'&&here==='garden'&&state().ride)&&!TALK.on&&bubbleT)bubbleAt=zTop();zuri.sip=max(0,zuri.sip-dt);if(zuri.feel&&T>zuri.feelT)zuri.feel=null;
    if(scene!=='town'){zuri.held=false;zuri.fall=null;return;}
    if(zuri.fall){const f=zuri.fall,g=cur().ground.h(zuri.x,zuri.z);f.v-=13*dt;zuri.y+=f.v*dt;zuri.x=clamp(zuri.x+f.vx*dt,-3.4,3.4);zuri.z=clamp(zuri.z+f.vz*dt,-1.8,3);
      if(cur().avoid?.(zuri.x,zuri.z)&&abs(zuri.x)>.5&&zuri.y<.1){zuri.fall=null;puff([zuri.x,.1,zuri.z],40,{spread:1.6,up:3,g:-7,life:.8,c:'#dff4ff',s:.13,k:1});ripple(zuri.x,zuri.z);feel('gasp',2.4);say('COLD. Cold cold cold.',[zuri.x,1.6,zuri.z],2.4);beep(260,.3,.08);hopTo(-.25,2.1);}
      else if(zuri.y<=g){zuri.y=g;if(f.v<-3.4&&!REDUCED){zuri.sq.v-=9;f.v*=-.32;f.vx*=.5;f.vz*=.5;puff([zuri.x,g+.05,zuri.z],12,{spread:1.2,up:.7,g:0,life:.5,c:'#e9d9a9',s:.2});beep(200,.08,.05);}else{zuri.fall=null;zuri.sq.v-=5;zuri.lean.t=0;}}}},
  /* what does this finger have hold of? */
  grab(x,y){if(scene!=='town')return null;const S=state(),near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;};
    if(S.sky)return this.grabSky(x,y,S);if(S.lan)return null;
    if(S.tool==='can')return this.pourAt(x,y),{move:(a,b)=>this.pourAt(a,b),up:()=>{this.pouring=false;}};
    if(near([zuri.x,zuri.y+.55,zuri.z],40)&&!zuri.hop&&!S.ride)return this.grabZuri(x,y);
    if(TALK.on)return null;return this['grab_'+here]?.(x,y,near,S)||null;},
  /* pick Zuri up. It dangles, and it can be dropped */
  grabZuri(x,y){let lx=x,vx=0,vz=0,at=T;return{move:(a,b)=>{if(!zuri.held){zuri.held=true;zuri.fall=null;feel('gasp',1);if(!TALK.on)say('Up! Up up up.',zTop(),1.4);beep(520,.15);}
      const c=onCard(a,b,[zuri.x,1,zuri.z]);zuri.x=clamp(c[0],-3.2,3.2);zuri.y=clamp(c[1]-.6,0,2.7);const w=T-at||.016;vx=lerp(vx,(a-lx)/w*.006,.4);zuri.lean.t=clamp((a-lx)*-.05,-.5,.5);lx=a;at=T;if(TALK.on)return;},
    up:(m,dx,dy,a,b)=>{if(!m)return'tap';zuri.held=false;zuri.fall={v:0,vx:clamp(vx,-4,4),vz:0};zuri.lean.t=0;feel('giggle',1.6);}};},
  /* drag down to look up, from any place */
  lift(dx,dy){if(scene!=='town'||TALK.on)return false;const S=state();if(!S.sky&&!S.lan&&dy>130&&abs(dx)<dy*.6){down=null;act('up');return true;}if(S.sky&&dy<-170&&abs(dx)<-dy*.5&&down.pitch>-.46){down=null;act('down');return true;}return false;},

  /* --- garden --- */
  grab_garden(x,y,near,S){
    if(near([S.sw?.x??-2.45,.75,-1.95],46))return{move:(a,b,dx)=>{S.sw||={a:0,v:0};S.sw.v+=clamp((a-x)*.02,-.5,.5);x=a;},up:m=>{if(!m)PLAY.swing(S);}};
    return null;},
  swing(S){if(S.ride){S.ride=false;S.sw.v+=1.4;zuri.fall={v:3.6,vx:1.6,vz:2.4};feel('giggle',2);say('Wheeee!',zTop(),1.4);return;}hopTo(-2.35,-1.5,()=>{S.ride=true;S.sw||={a:0,v:1.6};feel('giggle',4);say('Push me! Swipe the swing.',zTop(),2.6);});},
  feed(S,x,z){S.food={x,z,t:T};for(let i=0;i<9;i++)parts.push({p:[x+rnd(-.18,.18),1+rnd(0,.3),z+rnd(-.18,.18)],v:[0,-.4,0],g:-5,life:.62,age:0,c:hex('#c98a4b'),s:.07,k:1});ripple(x,z);feel('wonder',3);if((this.fd=(this.fd||0)+1)%3===0)S.leap=T+1.6;else say(['They know your footsteps.','The gold one’s a bit greedy.','Not a word about the bread.'][this.fd%3],[x,1,z],2.4);},
  pourAt(x,y){const p=onPlane(x,y,0);if(!p)return;this.canP=[clamp(p[0],-3.6,3.6),clamp(p[2],-3,3.6)];this.pouring=true;},
  plantWild(x,z){if(!('wild'in DATA))DATA.wild=[];const W=DATA.wild;let n=null,d=.42;for(const f of W){const e=hyp(f.x-x,f.z-z);if(e<d){d=e;n=f;}}if(n){n.s=min(1.5,n.s+.12);const g=this.sp(n);g.t=n.s;g.v+=1.5;return;}
    if(hyp(x-1.75,z-1.35)<1.25||hyp(x-TEA[0],z-TEA[1])<.5||hyp(x+1.55,z-1.15)<.8)return;if(W.length>=34)W.shift();const f={x:+x.toFixed(2),z:+z.toFixed(2),k:Math.floor(Math.random()*6),v:Math.floor(Math.random()*3),s:.9};W.push(f);this.sp(f).t=.9;beep(620+Math.random()*300,.16,.05);puff([x,.15,z],6,{spread:.5,up:1,g:-2,life:.5,c:'#c8f08a',s:.1,k:1});},
  spr:new WeakMap(),sp(f){let s=this.spr.get(f);if(!s){s=spring(0,95,7);s.t=f.s;this.spr.set(f,s);}return s;},

  /* --- journal: lanterns that are pages, and a tree you can shake --- */
  lampAt:i=>[-2+i,2.34+(i%2)*.3,-2.6],
  lanterns(S){const P=privateNow()?[]:openPages().slice(0,5);S.lamps=P;for(let i=0;i<5;i++){const[x,y,z]=this.lampAt(i),p=P[i],w=S.wob?.[i],sway=(REDUCED?0:sin(T*1.1+i*1.7)*.05)+(w?sin((T-w)*9)*.35*max(0,1-(T-w)/1.6):0),m=M(null,x,3.8,z,0,0,sway),d=y-3.8,on=p?.95:.5,c=p?hex({HEAVY:'#9db4ff',TIRED:'#e0b3ff',OKAY:'#ffd166',LIGHT:'#ffb27a'}[p.mood]||'#ffe29a'):hex('#ffd98a');
      rod(m,[0,0,0],[0,d,0],.009,'#3a2a1a');D(CYL,M(m,0,d-.04,0,0,0,0,.1,.05,.1),'#c7792e',{gloss:.5});D(PUFF,M(m,0,d-.22,0,0,i,0,.17,.21,.17),c,{em:on});for(const k of[-.1,.1])D(RING,M(m,0,d-.22+k,0,PI/2,0,0,.155,.155,.25),'#c7792e');D(CYL,M(m,0,d-.45,0,0,0,0,.08,.04,.08),'#c7792e');rod(m,[0,d-.45,0],[0,d-.62,0],.012,'#e0655f');}},
  tapLamp(S,i){const p=S.lamps?.[i];(S.wob||={})[i]=T;beep(660+i*90,.4,.05);if(!p){feel('hush',3);say(privateNow()?'Locked. My lips are sealed.':'This one’s waiting for a page.',zTop(),2.4);return;}
    if(S.lampSel===i&&T-S.lampT<7){JW.book=null;JW.idx=max(0,JW.list().indexOf(p));READ.open(pageDoc(p));return;}S.lampSel=i;S.lampT=T;const[x,y,z]=this.lampAt(i);puff([x,y-.2,z],14,{spread:.8,up:.9,g:-.6,life:1,c:moodOf(p.mood)?.[2]||'#ffd98a',s:.16,k:2});say(`${p.title}, ${whenOf(p.d)}. Tap again to read.`,[clamp(x,-1.2,1.2),y+.25,z],5);},
  grab_journal(x,y,near,S){if(!near([.2,4.2,-3.2],150)||y>stage.clientHeight*.4||this.nearLamp(x,y)>=0)return null;let last=x,sum=0;return{move:(a,b)=>{sum+=abs(a-last);last=a;S.shake=T;if(rnd()<.7)parts.push({p:[rnd(-2.4,2.6),rnd(3,4.4),-2.3],v:[rnd(-.6,.6),-.5,rnd(.1,.8)],g:-.25,life:3.4,age:0,c:hex(pick(['#6db556','#9ad06a','#d8e27a'])),s:.13,k:1});if(sum>150&&!S.leaf){sum=0;this.dropLeaf(S);}},up:m=>m?null:'tap'};},
  nearLamp(x,y){for(let i=0;i<5;i++){const p=this.lampAt(i),s=project([p[0],p[1]-.22,p[2]]);if(s&&hyp(s[0]-x,s[1]-y)<30)return i;}return-1;},
  dropLeaf(S){if(privateNow()){feel('hush',3);say('Locked. Only plain leaves today.',zTop(),2.6);return;}const old=openPages().filter(p=>p.d<ago(2)),l=[];for(const p of old)for(const s of sentencesOf(p.text))if(s.length>24&&s.length<96&&!HEAVY.test(s))l.push({p,s});if(!l.length)return;S.leaf={...l[(this.lf=(this.lf??Math.floor(Math.random()*9))+3)%l.length],t:T};feel('gasp',3);beep(880,.4);say('Catch it!',zTop(),1.6);},
  leafPos(S){const k=min(1,(T-S.leaf.t)/4.2);return[.9+sin(k*9)*.7*(1-k*.4),lerp(4,.35,k),lerp(-2.2,2.1,k)];},
  openLeaf(S){const l=S.leaf;S.leaf=null;const at=zTop();burst([zuri.x,1.6,zuri.z]);feel('wonder',7);say(`“${l.s}” You, ${whenOf(l.p.d)}.`,at,7);S.memo=l.p.id;paint();},

  /* --- seeds: a sling. Where it lands, that idea wakes up --- */
  grab_seeds(x,y,near,S){if(!near([JAR[0],.95,JAR[2]],50)||S.shot)return null;return{move:(a,b,dx,dy)=>{const k=min(1,110/(hyp(dx,dy)||1));S.pull=[dx*k,dy*k];feel('wonder',1);},up:(m,dx,dy,a,b,off)=>{const p=S.pull;S.pull=null;if(!m||off)return off?null:'tap';if(hyp(...p)<22)return;S.shot={t:0,p:[JAR[0],1.35,JAR[2]],v:this.aim(p)};beep(420,.12,.06);beep(760,.3,.04,.06);}};},
  aim:p=>[-p[0]*.036,3.6+hyp(...p)*.016,-Math.max(0,p[1])*.031-.4],
  land(S,p){puff([p[0],.2,p[2]],24,{spread:1.1,up:1.8,g:-5,life:.7,c:'#a86a3a',s:.14,k:1});beep(180,.15,.07);let b=-1,d=1.25;PLOTS.forEach(([x,z],i)=>{const e=hyp((p[0]-x)*.8,p[2]-z);if(e<d){d=e;b=i;}});const s=b>=0&&S.four?.[b];
    if(s){S.g[b].v+=7;burst([PLOTS[b][0],1.2,PLOTS[b][1]],'#ffe29a');act('plot',b);const n=s.notes.at(-1)?.t,q=n?`“${n}” What happened next?`:`“${s.title}”. What’s the first tiny bit?`;setTimeout(()=>{if(here==='seeds'&&scene==='town'){feel('gasp',3);say(q,zTop(),5);}},500);}
    else{(S.wild||=[]).push({x:p[0],z:p[2],g:spring(0,80,6)});S.wild.at(-1).g.t=1;if(S.wild.length>8)S.wild.shift();feel('giggle',2);say(['A sunflower! Sure, why not.','Nobody planned that one.','It lives there now.'][S.wild.length%3],zTop(),2.6);}},

  /* --- practices: hold a bed until it is tended, and the vegetable jumps in the basket --- */
  grab_practices(x,y,near,S){for(let i=0;i<4;i++){const p=growing()[i];if(!p||!near([PLOTS[i][0],.45,PLOTS[i][1]+.2],46))continue;if(keptToday(p))return null;S.hold={i,k:0};zuri.prop='can';return{move(){},up:()=>{const k=S.hold?.k||0;S.hold=null;return k<.25?'tap':null;}};}return null;},
  crop(S,i){const p=growing()[i];S.hold=null;if(!p)return;if(!keptToday(p))toggleTend(p);PLACES.practices.sync(S);S.g[i].v+=6;S.fly={i,t:T};const[x,z]=PLOTS[i];puff([x,.6,z],26,{spread:1.2,up:2.2,g:-3,life:.9,c:'#c8f08a',s:.16,k:2});chime();feel('proud',4);const left=tendLeft().length;setTimeout(()=>{if(here==='practices'&&scene==='town')say(left?[`${p.name}. In the basket.`,'Oh, that’s a good one.','Straight in the basket.'][left%3]:'That’s the lot. We’re having soup.',zTop(),3);},700);paint();},
  basket:()=>growing().slice(0,4).flatMap((p,i)=>p.kept.filter(d=>d>=monday()).map(()=>i)),

  /* --- keepsakes: shake a pot; rub the wax off the one that is ready --- */
  grab_keepsakes(x,y,near,S){for(let i=0;i<3;i++){if(!S.caps?.[i]||!near([POTS[i][0],.45,POTS[i][1]],42))continue;let last=x,dir=0,turns=0;S.pot={i,k:S.pot?.i===i?S.pot.k:0,r:0};return{move:(a,b)=>{const d=a-last;last=a;S.pot.r=clamp(S.pot.r+d*.012,-.32,.32);S.pot.at=T;if(d&&Math.sign(d)!==dir){dir=Math.sign(d);turns++;beep(170+rnd(0,90),.05,.06,0,'triangle');}
          if(S.ready[i]){S.pot.k=min(1,S.pot.k+abs(d)*.0045);if(rnd()<.6)puff([POTS[i][0]+rnd(-.2,.2),.8,POTS[i][1]+.2],2,{spread:.8,up:1.3,g:-6,life:.6,c:'#d9453b',s:.1,k:1});if(S.pot.k>=1){S.pot=null;down=null;act('pot',i);}}
          else if(turns===5){turns=0;this.guess(S,i);}},up:m=>{if(m){if(S.pot)S.pot.r=0;return null;}return'tap';}};}return null;},
  guess(S,i){const c=S.caps[i],n=daysTo(c.until);feel('wonder',4);say([`Paper. Definitely paper. ${n} days to go.`,`It’s from you. It rattles like you. ${n} days.`,`I could guess, but I’d be right. ${n} days.`][(this.gs=(this.gs??-1)+1)%3],[POTS[i][0],1.5,POTS[i][1]],3.4);},

  /* --- privacy: the guard needs exercise --- */
  grab_privacy(x,y,near,S){if(!near([BALLP[0],.2,BALLP[1]],36)||S.dog)return null;return{move:(a,b,dx,dy)=>{S.toy=onCard(a,b,[BALLP[0],.2,BALLP[1]]);S.fl=[dx,dy];},up:(m,dx,dy)=>{if(!m)return this.throw_(S,[60,-90]);S.toy=null;this.throw_(S,[dx,dy]);}};},
  throw_(S,[dx,dy]){S.dog={x:2.45,z:-.6,ry:.4,m:'go'};S.ballT={t:0,p:[...[BALLP[0],.3,BALLP[1]]],v:[clamp(dx*.022,-3,3),4.2,clamp(dy*.02,-3,1)]};S.bp=null;feel('giggle',3);say('Go go go!',zTop(),1.6);beep(500,.1);},

  /* --- the sky: draw your own constellation, catch a falling star --- */
  dust:Array.from({length:30},(_,i)=>[-30+rnd0(i+3)*60,28+rnd0(i+41)*44]),
  stars(){return[...CONS.flatMap(c=>c.s),...this.dust].map(s=>({s,p:project(starPos(s))})).filter(o=>o.p);},
  grabSky(x,y){const hit=(a,b)=>{let n=null,d=30;for(const o of this.stars()){const e=hyp(o.p[0]-a,o.p[1]-b);if(e<d){d=e;n=o.s;}}return n;};const f=hit(x,y);if(!f)return null;
    return{move:(a,b)=>{this.trace||={l:[f],at:[a,b]};this.trace.at=[a,b];const h=hit(a,b);if(h&&h!==this.trace.l.at(-1)&&this.trace.l.length<9){this.trace.l.push(h);beep(520+this.trace.l.length*80,.4,.05);}},
      up:m=>{const t=this.trace;this.trace=null;if(!m)return'tap';if(!t||t.l.length<3)return;const names=['The Long Way Home','The Good Tomato','Ten Quiet Minutes','A Dog, Pleased With Itself','Tea Before Phone'],n=names[(DATA.shapes||=[]).length%names.length];DATA.shapes.push({n,s:t.l});if(DATA.shapes.length>5)DATA.shapes.shift();save();chime();toast('You drew “'+n+'”');}};},
  skyTap(x,y){const f=this.fall;if(f?.p&&hyp(f.p[0]-x,f.p[1]-y)<60){this.fall=null;this.nextFall=T+7;if(privateNow()){toast('Caught it. Your words stay locked.');return true;}const l=[...DATA.stars.map(s=>({s:s.a,d:s.d}))].filter(s=>!HEAVY.test(s.s)),q=l[(this.sf=(this.sf??2)+5)%l.length];chime();state().caught=q;paint();return true;}return false;},
  skyDraw(S,fade){L.lineCap='round';L.lineJoin='round';for(const s of this.dust)dot_(starPos(s),[.85,.88,1],fade*.75,1.5,2);
    const shape=(l,a,name,live)=>{const p=l.map(s=>project(starPos(s))).filter(Boolean);if(p.length<1)return;if(live)p.push(live);L.strokeStyle='#ffd9ec';for(const[w,o]of[[7,.2],[1.6,.9]]){L.globalAlpha=a*o;L.lineWidth=w;L.beginPath();p.forEach((q,i)=>i?L.lineTo(...q):L.moveTo(...q));L.stroke();}if(name){L.globalAlpha=a;L.fillStyle='#ffd9ec';L.font='600 14px Outfit,sans-serif';L.textAlign='center';L.fillText(name,p.reduce((s,q)=>s+q[0],0)/p.length,max(...p.map(q=>q[1]))+24);}};
    if(S.con==null)for(const c of DATA.shapes||[])shape(c.s,fade*.8,c.n);if(this.trace)shape(this.trace.l,1,'',this.trace.at);
    if(REDUCED)return;if(!this.fall&&T>(this.nextFall??(this.nextFall=T+2.5)))this.fall={t:T,x:rnd(.1,.5),y:rnd(.16,.34)};const f=this.fall;if(f){const k=(T-f.t)/3.4;if(k>1){this.fall=null;this.nextFall=T+5;return;}const W=stage.clientWidth,H=stage.clientHeight,q=[W*(f.x+k*.5),H*(f.y+k*.2)];f.p=q;const g=L.createLinearGradient(q[0]-84,q[1]-42,q[0],q[1]);g.addColorStop(0,'rgba(255,240,200,0)');g.addColorStop(1,'rgba(255,246,220,.95)');L.globalAlpha=sin(k*PI);L.strokeStyle=g;L.lineWidth=3.4;L.beginPath();L.moveTo(q[0]-84,q[1]-42);L.lineTo(...q);L.stroke();L.fillStyle='#fffbe8';L.beginPath();L.arc(...q,5,0,TAU);L.fill();L.globalAlpha=1;}},

  /* ---------- taps the old world did not know ---------- */
  tap(x,y,near,S){if(TALK.on){if(TALK.quick())return true;}
    if(here==='garden'){if(near([TEA[0],.5,TEA[1]],36)){const p=project([TEA[0]+.27,.42,TEA[1]-.02]);if(p&&x>p[0]-14&&!TALK.on){act('paper');return true;}act('tea');return true;}
      if(near([1.3,1.25,.05],30)&&!TALK.on){act('lanWrite');return true;}const w=onPlane(x,y,.05);if(w&&hyp((w[0]-1.75)/1.12,w[2]-1.35)<1&&!TALK.on){this.feed(S,w[0],w[2]);return true;}
      if(w&&!TALK.on)for(const f of DATA.wild)if(hyp(f.x-w[0],f.z-w[2])<.22){const g=this.sp(f);g.v+=5;beep(700,.12);puff([f.x,.5,f.z],8,{spread:.6,up:1,g:-1,life:.8,c:'#fff3b0',s:.12,k:2});return true;}}
    if(here==='journal'){if(S.leaf){const p=project(this.leafPos(S));if(p&&hyp(p[0]-x,p[1]-y)<60){this.openLeaf(S);return true;}}const i=this.nearLamp(x,y);if(i>=0){this.tapLamp(S,i);return true;}}
    return TALK.on;},

  /* ---------- time passing in each place ---------- */
  tick(id,S,dt){
    if(id==='garden'){if(this.pouring&&this.canP&&S.tool){const[x,z]=this.canP;for(let i=0;i<2;i++)parts.push({p:[x-.42+rnd(-.05,.05),1.12,z+rnd(-.05,.05)],v:[rnd(-.25,.05),-.3,rnd(-.1,.1)],g:-7,life:.5,age:0,c:hex('#bfe8ff'),s:.075,k:1});
        this.pw=(this.pw||0)+dt;if(this.pw>.17){this.pw=0;const wx=x-.5+rnd(-.16,.16),wz=z+rnd(-.12,.12);if(hyp(wx-1.75,wz-1.35)<1.1)ripple(wx,wz);else if(hyp((wx+1.55)*.8,wz-1.15)<.6){S.g.forEach(g=>g.v+=.9);}else this.plantWild(wx,wz);}}
      for(const f of DATA.wild)this.sp(f).step(dt);
      if(S.sw){S.sw.v+=(-S.sw.a*6.2-S.sw.v*.22)*dt;S.sw.a=clamp(S.sw.a+S.sw.v*dt,-1,1);if(S.ride){zuri.x=-2.45;zuri.y=.62+(1-cos(S.sw.a))*1.4;zuri.z=-1.95+sin(S.sw.a)*1.4;zuri.face=0;zuri.lean.t=0;}else if(abs(S.sw.a)<.02&&abs(S.sw.v)<.02)S.sw=null;}}
    if(id==='journal'&&S.leaf&&T-S.leaf.t>5.4){if(hyp(zuri.x-.9,zuri.z-2)<3)this.openLeaf(S);else S.leaf=null;}
    if(id==='seeds'){if(S.shot){const s=S.shot;s.t+=dt;const p=lob(s.p,s.v,9,s.t);s.at=p;if(!REDUCED)parts.push({p:[...p],v:[0,0,0],g:0,life:.5,age:0,c:hex('#ffd76a'),s:.12,k:2});if(p[1]<.25&&s.t>.2){S.shot=null;p[0]=clamp(p[0],-3.4,3.4);p[2]=clamp(p[2],-3.4,3.2);this.land(S,p);}}for(const w of S.wild||[])w.g.step(dt);}
    if(id==='practices'&&S.hold){const h=S.hold,[x,z]=PLOTS[h.i];h.k+=dt/1.05;S.g[h.i].v+=dt*3;if(rnd()<.5)parts.push({p:[x+rnd(-.6,.6),1.5,z+rnd(-.4,.4)],v:[0,-.5,0],g:-6,life:.55,age:0,c:hex('#8fd3ff'),s:.09,k:1});if(h.k>=1){this.crop(S,h.i);}}
    if(id==='privacy'&&S.ballT){const b=S.ballT;if(!b.rest){b.t+=dt;const p=lob(b.p,b.v,9,b.t);if(p[1]<.12){b.rest=true;p[1]=.12;p[0]=clamp(p[0],-2.2,2.6);p[2]=clamp(p[2],-.4,3);}b.at=p;}const d=S.dog,to=d.m==='go'?[b.at[0],b.at[2]]:d.m==='back'?[BALLP[0]+.35,BALLP[1]]:[2.45,-.6],dx=to[0]-d.x,dz=to[1]-d.z,l=hyp(dx,dz);
      if(l>.14){const v=min(l,dt*(d.m==='home'?1.6:4));d.x+=dx/l*v;d.z+=dz/l*v;d.ry=Math.atan2(dx,dz);if(rnd()<.3)puff([d.x,.05,d.z],1,{spread:.4,up:.4,g:0,life:.4,c:'#e9d9a9',s:.14});}else if(d.m==='go'&&b.rest){d.m='back';beep(330,.1);}else if(d.m==='back'){d.m='home';b.done=true;say('Woof! Again.',[BALLP[0],1.1,BALLP[1]],2);}else if(d.m==='home'){S.dog=null;S.ballT=null;}
      if(d&&d.m==='back')b.at=[d.x+sin(d.ry)*.55,.42,d.z+cos(d.ry)*.55];if(b.done&&S.ballT)b.at=[BALLP[0],.12,BALLP[1]];}},

  /* ---------- drawing ---------- */
  draw(id,S){if(pass==='glass')return;
    if(id==='garden'){teaTable(S);bulbs([-2.5,2.75,-1.9],[-.96,1.95,-2.2],8,.35);bulbs([.96,1.95,-2.2],[3,2.7,-2.2],10,.4);
      const W=DATA.wild;for(const f of W){const g=this.sp(f).x;if(g>.03)stampMesh(wildProto(WILD[f.k],f.v),M(null,f.x,0,f.z,0,f.x*9,0,g));}W.slice(-3).forEach((f,i)=>bee(f.x,.75,f.z,i));if(!W.length)for(let i=0;i<2;i++)bee(-2.4,.95,2.3+i*.5,i);
      if(S.tool==='can'&&this.canP){const[x,z]=this.canP;waterCan(M(null,x,1.05,z,0,PI,this.pouring?-.75:-.1,1.35));}}
    if(id==='journal'&&S.leaf){const p=this.leafPos(S);D(LEAF,M(null,...p,.6,sin(T*2)*.8,sin(T*3)*.6,.17,.05,.3),'#ffcf4a',{em:.75});if(pass==='main'&&rnd()<.4)parts.push({p:[...p],v:[0,-.2,0],g:0,life:.8,age:0,c:hex('#ffe29a'),s:.12,k:2});}
    if(id==='seeds'){const j=[JAR[0],1.35,JAR[2]];if(S.pull){const h=[j[0]+S.pull[0]*.006,j[1]-S.pull[1]*.004,j[2]+S.pull[1]*.006];BALL(null,...h,.1,.14,.1,'#ffd76a',{em:.8,gloss:1});for(const s of[-1,1])rod(null,[JAR[0]+s*.24,1.25,JAR[2]],h,.016,'#c9525a');const v=this.aim(S.pull);for(let i=1;i<15;i++){const p=lob(j,v,9,i*.085);if(p[1]<.2)break;BALL(null,...p,.05-i*.002,.05-i*.002,.05-i*.002,'#fff6cf',{em:.9,noCast:true});}}
      if(S.shot?.at)BALL(null,...S.shot.at,.1,.14,.1,'#ffd76a',{em:.9});for(const w of S.wild||[])crop('sunflower',w.x,0,w.z,max(0,w.g.x)*1.15);}
    if(id==='practices'){const b=M(null,BIN[0],0,BIN[1]),l=this.basket();D(BASKET,b,'#c9954f',{rim:.3});for(let r=0;r<5;r++)D(RING,M(b,0,.04+r*.065,0,PI/2,0,0,.305+r*.022,.305+r*.022,.55),r%2?'#a8743a':'#dcae68',{noCast:true});D(ARC,M(b,0,.3,0,0,0,0,.37,.4,.5),'#a8743a');
      l.slice(-11).forEach((k,i)=>{const a=i*2.4,r=i?.17:0;veg(k,M(b,cos(a)*r,.2+Math.floor(i/5)*.12,sin(a)*r,.3*sin(i*3),i,.3*cos(i*2),1));});
      if(S.fly){const k=(T-S.fly.t)/.8;if(k<1){const[x,z]=PLOTS[S.fly.i];veg(S.fly.i,M(null,lerp(x,BIN[0],k),.5+sin(k*PI)*1.7,lerp(z,BIN[1],k),k*8,0,0,1.7));}else{S.fly=null;beep(330,.12,.07);puff([BIN[0],.5,BIN[1]],10,{spread:.7,up:1,g:-3,life:.5,c:'#ffe29a',s:.12,k:2});}}
      if(S.hold){const[x,z]=PLOTS[S.hold.i],n=Math.ceil(clamp(S.hold.k,0,1)*28);for(let i=0;i<28;i++){const a=i/28*TAU-PI/2;BALL(null,x+cos(a)*1.05,.42,z+sin(a)*.8,.05,.05,.05,i<n?'#ffd15c':'#fff7df',{em:i<n?1:.3,noCast:true});}}}
    if(id==='privacy'){const p=S.ballT?.at||S.toy||[BALLP[0],.13,BALLP[1]];BALL(null,...p,.13,.13,.13,'#ff5d5d',{gloss:1,rim:.5});D(RING,M(null,...p,.6,T*(S.ballT&&!S.ballT.rest?9:0),0,.131,.131,.4),'#fff3e0',{noCast:true});}
    if(id==='keepsakes'&&S.ready)S.ready.forEach((r_,i)=>{const p=S.pot?.i===i?S.pot:null;if(!r_||S.openI===i)return;const[x,z]=POTS[i],k=1-(p?.k||0);if(k>.02){D(PUFF,M(null,x,.76,z,0,0,0,.25*Math.sqrt(k),.05,.25*Math.sqrt(k)),'#d9453b',{gloss:.9,rim:.4});for(let j=0;j<Math.ceil(k*6);j++){const a=j*1.05;BALL(null,x+cos(a)*.22,.68-(j%3)*.03,z+sin(a)*.22,.04,.09,.04,'#d9453b',{gloss:.9});}}
      if(pass==='main'&&!REDUCED&&rnd()<.12)parts.push({p:[x+rnd(-.3,.3),.8,z+rnd(-.2,.3)],v:[0,.5,0],g:0,life:1.2,age:0,c:hex('#ffe29a'),s:.12,k:2});});},
  toolPanel(S){return`<div class="line1"><h2>Drag to pour</h2>${btn('dryup','Done',1)}</div>`;}};

/* ---------- new buttons ---------- */
Object.assign(ACT,{tea(S){S.pour=T;TALK.open();},paper(){UI.go('gazette',{},{from:project([TEA[0],.5,TEA[1]])});},
  can(S){S.tool='can';PLAY.canP=[-.3,2.6];feel('wonder',3);say('Go on, get everything wet.',zTop(),2.4);},dryup(S){S.tool=null;PLAY.pouring=false;save();feel('proud',3);if(DATA.wild.length)say('Those are staying. You grew those.',zTop(),3);},
  swingB(S){PLAY.swing(S);},shakeB(S){for(let i=0;i<24;i++)parts.push({p:[rnd(-2.4,2.6),rnd(3,4.4),-2.3],v:[rnd(-.6,.6),-.5,rnd(.1,.8)],g:-.25,life:3.4,age:0,c:hex(pick(['#6db556','#9ad06a','#d8e27a'])),s:.13,k:1});PLAY.dropLeaf(S);},
  slingB(S){const i=Math.floor(Math.random()*4),[x,z]=PLOTS[i],v0=5,t=(v0+Math.sqrt(v0*v0+2*9*1.1))/9;S.shot={t:0,p:[JAR[0],1.35,JAR[2]],v:[(x-JAR[0])/t,v0,(z-JAR[2])/t]};beep(420,.12,.06);},
  fetchB(S){if(!S.dog)PLAY.throw_(S,[60,-90]);},memo(S){const p=pageById(S.memo);if(p){JW.book=null;JW.idx=max(0,JW.list().indexOf(p));READ.open(pageDoc(p));}},
  soulB(){TALK.open();}});
const up0=ACT.up;ACT.up=S=>{S.caught=null;PLACES.sky.sync(S);PLAY.fall=null;PLAY.nextFall=T+2.6;up0(S);feel('wonder',4);};
PA.water=S=>ACT.can(S);

/* ---------- slimmer cards: one line, one main thing, small tools ---------- */
const tb=(a,i,l,x='')=>`<button class="tb" data-a="${a}" data-x="${x}">${icon(i)}<span>${l}</span></button>`;
Object.assign(I2,{basket:'<path d="M4 11h16l-2 9H6zM7 11a5 6 0 0 1 10 0M10 14v3M14 14v3"/>',swing:'<path d="M6 3l2 13M18 3l-2 13M6 16h12"/>',fling:'<path d="M5 19c2-8 6-12 13-13M18 6l-5-1M18 6l-1 5"/><circle cx="5" cy="19" r="1.500"/>',shake:'<path d="M12 21v-7M12 14c-5 0-7-3-6-6s4-5 6-5 5 2 6 5-1 6-6 6zM2 8v4M22 8v4"/>',paper:'<path d="M5 4h14v16H5zM8 8h8M8 12h8M8 16h5"/>',up:'<path d="M12 20V5M6 11l6-6 6 6"/>',ball:'<circle cx="12" cy="12" r="8"/><path d="M6 6.500c3 3 3 8 0 11M18 6.500c-3 3-3 8 0 11"/>'});
const line1=(t,b='')=>`<div class="line1"><h2>${t}</h2>${b}</div>`,tools=(...l)=>`<div class="tools">${l.join('')}</div>`;
{const G=PLACES.garden,g0=G.panel;G.panel=S=>{if(S.lan)return g0(S);const a=DATA.lantern[TODAY],n=tendLeft().length;return line1(a&&privateNow()?'The lantern is lit':a?`“${esc(excerpt(a.a,60))}”`:questionToday(),a?'':`<button class="tb1 go" data-a="lanSpeak" data-x="" aria-label="Answer out loud">${icon('mic')}</button><button class="tb1" data-a="lanWrite" data-x="" aria-label="Write an answer">${icon('pen')}</button>`)+tools(tb('water','drop','Pour'),tb('gtend','practices',n?'Tend · '+n:'Tended'),tb('gadd','plant','Add'),tb('paper','paper','The Tea'),tb('up','up','Look up'));};
 G.hits=G.hits.filter(h=>h[0]==='bird');G.start=[-.25,2.1];}
{const P=PLACES.journal;P.panel=S=>line1(S.memo&&pageById(S.memo)?esc(pageById(S.memo).title):'Your journal',S.memo&&pageById(S.memo)?btn('memo','Read it',1):btn('jwrite','Write',1,'','journal')+`<button class="tb1" data-a="jspeak" data-x="" aria-label="Speak a page">${icon('mic')}</button>`)+tools(tb('enter','book','Open book'),tb('rlast','shelf','Last page'),tb('shakeB','shake','Shake tree'),tb('up','up','Look up'));}
{const P=PLACES.seeds,p0=P.panel;P.panel=S=>S.plot!=null&&S.four[S.plot]?p0(S):line1(`${DATA.seeds.length} ideas growing`,btn('snew','New idea',1,'','plant'))+tools(tb('slingB','fling','Fling one'),tb('jar','seeds','Open jar'),tb('up','up','Look up'));}
{const P=PLACES.practices,p0=P.panel;P.panel=S=>{if(S.bed!=null&&growing()[S.bed])return p0(S);const n=tendLeft().length,b=PLAY.basket().length;return line1(n?'Hold a bed to tend it':growing().length?'All tended':'Nothing planted yet',btn('pnew','Plant',!growing().length,'','plant'))+tools(tb('gtend','check',n?'Tend · '+n:'Tended'),tb('pall','practices','All'),tb('noopB','basket',b+' this week'),tb('up','up','Look up'));};
 ACT.tendB=(S,id)=>{const p=practiceById(id),i=bedOf(p);if(i>=0)PLAY.crop(S,i);else{toggleTend(p);chime();}};ACT.noopB=()=>UI.go('practices',{});}
{const P=PLACES.sky,s0=P.sync;P.panel=S=>{if(!S.sky)return line1(DATA.lantern[TODAY]?'Today’s star is up':'Stand by the falls and look up',btn('up','Look up',1,'','sky'))+tools(tb('skybook','book','Sky book'),tb('spray','drop','Elephant'),tb('answer','pen','Answer'));
  if(S.con!=null){const n=THEMES[S.con],l=byTheme(starsSince(ago(30)),n);return line1(`${n} · ${l.length} nights`,btn('pattern','What Zuri sees',1,n))+(l[0]&&!privateNow()?`<q>${esc(excerpt(l[0].a,80))}</q>`:'')+tools(tb('con','left','All stars','-1'),tb('down','plant','Look down'));}
  if(S.caught)return line1('Caught one of yours')+`<q>${esc(S.caught.s)}</q>`+tools(tb('skybook','book','Sky book'),tb('down','plant','Look down'));
  return line1('Join the stars with a finger')+tools(tb('skybook','book','Sky book'),tb('down','plant','Look down'));};
 for(const id in PLACES)if(id!=='sky')PLACES[id].S.today=null;}
{const P=PLACES.keepsakes;P.panel=S=>{const c=sealedCaps(),n=c.filter(ripe).length;return line1(n?'One is ready. Rub off the wax':c.length?`Next one opens in ${daysTo(c[0].until)} days`:'Nothing is waiting yet',n?btn('popready','Open it',1):btn('cnew','Seal something',1))+tools(n?tb('cnew','plus','Seal one'):'',tb('call','keepsakes','All'),tb('cpeople','chat','People'),tb('up','up','Look up'));};
 const d0=P.draw;P.draw=S=>{const p=S.pot,o=POTS.map(q=>[...q]);if(p&&T-(p.at||0)<.5){POTS[p.i][0]+=sin(T*38)*.035;}d0(S);if(p)POTS[p.i]=o[p.i];};}
{const P=PLACES.privacy;P.panel=S=>line1(DATA.priv.lock?'Locked. Only you':'Your own yard',btn('lock',DATA.priv.lock?'Unlock':'Lock the gate',1,'','privacy'))+tools(tb('vault','lock','Copies'),tb('tkknows','book','What Zuri knows'),tb('fetchB','ball','Throw ball'),tb('up','up','Look up'));P.hits.forEach(h=>{if(h[0]==='dogTap')h[2]=['Woof! I’m on guard.','Throw the ball?'];});}
