/* Full pages for long entries, with pieces of the world set into them.
   A vignette is a small 3D scene that lives inside a scrolling page: <canvas class="dio" data-dio="kind" data-id="…">.
   It is drawn on the world's own canvas, which the page covers, and copied across. */
const DIO={kinds:{},st:new Map(),last:0,
  tag(kind,id,o={}){return`<figure class="diofig ${o.cls||''}"><canvas class="dio" data-dio="${kind}" data-id="${esc(id??'')}"${o.n!=null?` data-n="${o.n}"`:''}${o.src?` data-src="${o.src}"`:''} role="img" aria-label="${esc(o.a||'A small 3D scene. Tap things in it, drag to turn it.')}"></canvas><figcaption aria-live="polite">${esc(o.cap||'')}</figcaption></figure>`;},
  state(c){const d=c.dataset,k=[d.dio,d.id,d.n,d.src].join('|');let s=this.st.get(k);if(!s){s={yaw:0,springs:new Map(),parts:[],born:T,said:null,water:-9,poke:-9,near:[]};this.st.set(k,s);if(this.st.size>60)this.st.delete(this.st.keys().next().value);}return s;},
  grow(s,key,to=1,dt=0){let k=s.springs.get(key);if(!k){k=spring(REDUCED?to:0,11,4.2);s.springs.set(key,k);}k.t=to;k.step(dt);return k.x;},
  frame(){const top=UI.top;if(!top||scene==='ride')return;const all=top.node.querySelectorAll('canvas[data-dio]');if(!all.length)return;
    const now=performance.now(),dt=min(.05,(now-this.last)/1000||.016);this.last=now;const sr=stage.getBoundingClientRect();resize();
    for(const c of all){const r=c.getBoundingClientRect();if(!r.width||r.bottom<sr.top+4||r.top>sr.bottom-4)continue;this.render(c,r,dt);}},
  render(c,r,dt){const d=min(devicePixelRatio||1,1.5),w=min(cv.width,Math.round(r.width*d)),h=min(cv.height,Math.round(r.height*d));if(c.width!==w||c.height!==h){c.width=w;c.height=h;}
    const s=this.state(c),sc=this.kinds[c.dataset.dio]?.(c.dataset,s);if(!sc)return;
    const keep={env,vp:cam.vp,eye:cam.eye,f:cam.f,r:cam.r,u:cam.u,fov:cam.fov.x,mood:zuri.mood,prop:zuri.prop,hop:zuri.hop,pd:PD,pass};
    env=TIMES[sc.time||'day'];PD=[];zuri.hop=null;zuri.mood=sc.mood||'happy';zuri.prop=sc.prop||null;
    const asp=w/h,fov=.62,th=Math.tan(fov/2),dist=max((sc.wide||2.5)/(th*asp),(sc.tall||1.25)/th),pitch=sc.pitch??.34,ty=sc.ty??.55,yaw=s.yaw+(REDUCED?0:sin(T*.35+s.born)*.07);
    cam.fov.x=fov;cam.eye=[sin(yaw)*cos(pitch)*dist,ty+sin(pitch)*dist,cos(yaw)*cos(pitch)*dist];cam.f=norm(sub([0,ty,0],cam.eye));cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);cam.vp=mul(persp(fov,asp,.3,160),lookAt(cam.eye,[0,ty,0]));s.vp=cam.vp;
    const draw=()=>{sc.draw(dt);},sun=norm(env.dir),lvp=mul(ortho((sc.wide||2.5)+1.6,1,80),lookAt(add([0,0,0],sun,40),[0,0,0]));
    gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
    gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);pass='shadow';steady(83,draw);
    gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,w,h);gl.enable(gl.SCISSOR_TEST);gl.scissor(0,0,w,h);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
    const u=SKY.u;gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
    gl.uniform3fv(u.uF,cam.f);gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
    gl.uniform3fv(u.uSun,dirOf(14,12));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,dirOf(20,6));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
    const l=LIT.u,fog=[dist+9,dist+40];gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
    gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fog);gl.uniform3fv(l.uLP,[0,-50,0]);gl.uniform3fv(l.uLC,[0,0,0]);
    const signs=SIGNS;SIGNS=[];pass='main';steady(83,draw);
    gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);
    if(SIGNS.length){gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,...fog);gl.uniform1i(q.uTex,1);
      for(const g of SIGNS){const tx=tex(g.key,g.px[0],g.px[1],g.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,g.model);gl.uniform3fv(q.uLight,mix3([1,.98,.94],[.62,.68,.92],env.night));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}gl.activeTexture(gl.TEXTURE0);}
    SIGNS=signs;gl.useProgram(LIT.p);pass='glass';gl.depthMask(false);steady(83,draw);gl.depthMask(true);
    for(let i=s.parts.length-1;i>=0;i--){const q=s.parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)s.parts.splice(i,1);else dot_(q.p,q.c,min(1,(1-q.age/q.life)*1.6),q.s,q.k);}
    sc.air?.(dt);VIEW_H=h;flush(env.night>.4);VIEW_H=0;gl.disable(gl.SCISSOR_TEST);
    const g=c.getContext('2d');g.drawImage(cv,0,cv.height-h,w,h,0,0,w,h);
    env=keep.env;cam.vp=keep.vp;cam.eye=keep.eye;cam.f=keep.f;cam.r=keep.r;cam.u=keep.u;cam.fov.x=keep.fov;zuri.mood=keep.mood;zuri.prop=keep.prop;zuri.hop=keep.hop;PD=keep.pd;pass=keep.pass;},
  burst(s,p,c='#ffe69a',n=18){for(let i=0;i<n;i++)s.parts.push({p:[...p],v:[rnd(-1,1),rnd(.3,1.8),rnd(-.6,.6)],g:-2,life:rnd(.6,1.2),age:0,c:hex(c),s:rnd(.08,.17),k:2});}};
/* tap a thing to make it answer; drag sideways to turn the scene */
{let d=null;
  document.addEventListener('pointerdown',e=>{const c=e.target.closest?.('canvas[data-dio]');if(!c)return;d={c,x:e.clientX,y:e.clientY,yaw:DIO.state(c).yaw,moved:false};});
  document.addEventListener('pointermove',e=>{if(!d)return;const dx=e.clientX-d.x,dy=e.clientY-d.y;if(hyp(dx,dy)>8)d.moved=true;if(d.moved&&abs(dx)>abs(dy))DIO.state(d.c).yaw=clamp(d.yaw-dx*.008,-1.1,1.1);});
  document.addEventListener('pointercancel',()=>d=null);
  document.addEventListener('pointerup',e=>{if(!d)return;const{c,moved}=d;d=null;if(moved||!c.isConnected)return;const s=DIO.state(c),r=c.getBoundingClientRect(),x=e.clientX-r.left,y=e.clientY-r.top,m=s.vp;if(!m)return;
    let best=null,bd=60;for(const n of s.near){const p=n.p,q=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(q<=0)continue;const sx=(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/q*.5*r.width+r.width/2,sy=r.height/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/q*.5*r.height,k=hyp(sx-x,sy-y);if(k<bd){bd=k;best=n;}}
    const cap=c.parentElement.querySelector('figcaption');if(best){s.said={key:best.key,at:T};DIO.burst(s,[best.p[0],best.p[1]+.35,best.p[2]]);if(best.line)cap.textContent=best.line;best.fn?.(s);beep(best.tone||520,.18,.05);}else{s.poke=T;DIO.burst(s,[0,1,.5],'#ff9ecb',8);beep(660,.1,.04);}});}

/* ---------- the little island each vignette stands on ---------- */
const island=(rx,rz=rx*.62,turf='#8dbf55',soil='#b57f54')=>{D(ISLE,M(null,0,0,0,0,0,0,rx,.75,rz),soil,{rim:.3});D(DISC,M(null,0,.006,0,0,0,0,rx*.99,1,rz*.99),turf,{rim:.03,noCast:true});
  for(let i=0;i<22;i++){const a=i*2.4,k=.55+(i%5)*.09;D(PEBBLE,M(null,cos(a)*rx*k,.02,sin(a)*rz*k,0,i,0,.05,.028,.045),['#ffd23c','#ff8fb3','#ffffff','#b7a0ff'][i%4],{em:.3,noCast:true});}};
const zuriAt=(s,x,z,size=.62,y=0)=>{const hop=T-s.poke<.6?abs(sin((T-s.poke)*10))*.3*(1-(T-s.poke)/.6):0;if(pass!=='glass')drawZuri(M(null,x,y+hop,z,0,cam.eye?Math.atan2(cam.eye[0],cam.eye[2])*.8:0,0,size));};
const poked=(s,key)=>s.said?.key===key?max(0,1-(T-s.said.at)*1.6)*sin((T-s.said.at)*20)*.16:0;
const pageSlots={1:[[-.95,-.05]],2:[[-1.15,-.05],[1.15,-.1]],3:[[-1.3,.05],[1.3,0],[0,-.75]],4:[[-1.45,.05],[1.45,0],[-.55,-.72],[.65,-.72]],5:[[-1.65,.1],[1.65,.05],[-.8,-.72],[.85,-.72],[0,-.95]]};
/* stand the motifs of some words on the island */
function standUp(s,motifs,dt,o={}){const up=motifs.filter(m=>!m.mo.flat),slots=pageSlots[min(5,up.length)]||[];s.near=[];let n=0;
  for(const m of motifs){const g=DIO.grow(s,m.mo.id,1,dt),flat=m.mo.flat,q=flat?[0,.3]:slots[n++%slots.length],sc=flat?(o.flat||1.3):(o.size||1);
    s.near.push({key:m.mo.id,p:[q[0],flat?.1:(m.mo.sky?1.3:.55)*sc,q[1]],line:m.line?`${m.mo.name}: “${excerpt(m.line,90)}”`:m.mo.name,tone:440+n*70});
    if(g<.02)continue;const k=flat?sc*g:sc*max(.02,g);m.mo.build(M(null,q[0],.01,q[1],0,0,poked(s,m.mo.id),flat?k:sc,k,flat?k:sc));}
  return motifs.map(m=>m.mo.weather).find(Boolean);}
const weatherAir=(s,kind,night)=>dt=>{if(REDUCED)return;if(kind==='rain'&&rnd()<dt*26)s.parts.push({p:[rnd(-2.2,2.2),2.8,rnd(-1,1)],v:[0,-3.2,0],g:-1,life:.8,age:0,c:hex('#8fd3ff'),s:.06,k:1});
  if(kind==='snow'&&rnd()<dt*14)s.parts.push({p:[rnd(-2.2,2.2),2.6,rnd(-1,1)],v:[rnd(-.2,.2),-.55,0],g:0,life:4.4,age:0,c:hex('#ffffff'),s:.07,k:1});
  if(night)for(let i=0;i<14;i++)dot_([sin(i*12.9+T*.25)*2.1,.4+(i*.37)%1.6+sin(T+i)*.15,cos(i*7.7+T*.2)],hex('#ffd45e'),.5+.4*sin(T*2+i),.11,0);};
const motifList=(text,extra=[],max_=5)=>{const m=motifsIn(text||'',max_);for(const id of extra||[])if(!m.some(x=>x.mo.id===id)){const mo=MOTIFS.find(x=>x.id===id);if(mo)m.push({mo,line:''});}return m.slice(0,7);};
const gladMotifs=()=>['trees','flowers'].map(id=>({mo:MOTIFS.find(x=>x.id===id),line:''}));
const paraOf=(src,id,n)=>String((src==='seed'?seedById(id)?.details:pageById(id)?.text)||'').split(/\n\s*\n/)[+n]||'';

DIO.kinds.page=(d,s)=>{const p=pageById(d.id);if(!p)return null;let m=motifList(p.text,p.objects);if(!m.length)m=gladMotifs();const time=JW.sky({text:p.text,mood:p.mood});let weather;
  const few=m.filter(x=>!x.mo.flat).length<3;return{time,wide:few?1.9:2.35,tall:1.15,ty:.65,pitch:.3,draw:dt=>{island(few?1.85:2.3);weather=standUp(s,m,pass==='shadow'?dt:0,{size:few?1.15:1.05});zuriAt(s,.05,.62,.56);},air:dt=>weatherAir(s,weather||m.map(x=>x.mo.weather).find(Boolean),time==='night')(dt)};};
DIO.kinds.para=(d,s)=>{const text=paraOf(d.src,d.id,d.n),m=motifsIn(text,2);if(!m.length)return null;const p=d.src==='seed'?null:pageById(d.id),time=p?JW.sky({text,mood:p.mood}):'day';
  return{time,wide:1.95,tall:1.05,ty:.55,pitch:.3,draw:dt=>{island(1.85,1.1);standUp(s,m,pass==='shadow'?dt:0,{flat:1.05});zuriAt(s,m.filter(x=>!x.mo.flat).length>1?.02:.55,.42,.42);},air:weatherAir(s,m.map(x=>x.mo.weather).find(Boolean),time==='night')};};
DIO.kinds.write=(d,s)=>{const w=draftNow();if(!w)return null;const m=motifList(w.text,w.objects),time=JW.sky({text:w.text,mood:w.mood||(w.text?moodFrom(w.text):null)});
  return{time,wide:m.length<3?1.9:2.35,tall:1.1,ty:.55,prop:'book',mood:'open',draw:dt=>{island(m.length<3?1.85:2.3);standUp(s,m,pass==='shadow'?dt:0,{size:.92});if(!m.length){s.near=[];D(BOX,M(null,0,.03,.1,0,.2,0,.55,.03,.38),'#fbf6ec');D(BOX,M(null,0,.075,.1,0,.2,0,.02,.012,.38),'#c9b48a');}zuriAt(s,m.length?.05:0,.68,.55);},air:weatherAir(s,m.map(x=>x.mo.weather).find(Boolean),time==='night')};};

/* a seed: one plant in a pot, taller and fuller each time it is watered */
const FPOT=lathe([[.02,0],[.3,0],[.46,.56],[.55,.58],[.55,.72],[.45,.72],[.02,.66]],30);
function plantAt(m,stage,g,colour){const h=(.18+stage*.27)*g;
  if(stage<1){D(PEBBLE,M(m,0,.04,0,0,0,0,.14,.1,.12),'#f2c14a',{gloss:1,em:.3});return;}
  rod(m,[0,0,0],[sin(T*1.3)*.03,h,0],.035,'#4f9a57');
  for(let i=0;i<min(6,stage+1);i++){const y=h*(.3+i*.12),a=i*2.4,l=M(m,0,y,0,0,a,.5+sin(T*1.6+i)*.07);D(SPH,M(l,.2*g,0,0,0,0,0,.21*g,.045,.11*g),i%2?'#72bd78':'#5aa862',{rim:.5});}
  const top=M(m,sin(T*1.3)*.03,h,0);
  if(stage>=4){for(let i=0;i<8;i++){const a=i*PI/4+T*.2;D(SPH,M(top,cos(a)*.17*g,sin(a)*.17*g,0,0,0,a,.13*g,.06*g,.04),colour,{em:.25,rim:.5});}BALL(top,0,0,.04,.09*g,.09*g,.06,'#ffd23c',{em:.5});}
  else for(const a of[-1,1])D(SPH,M(top,a*.09*g,.05,0,0,0,a*.6,.13*g,.05,.08*g),'#8ddc9d',{rim:.5});}
const KINDTONE={'An idea':'#ffb13c','Something to try':'#ff7f9a','A dream':'#b7a0ff','A habit to grow':'#6fc8ff'};
DIO.kinds.seed=(d,s)=>{const v=seedById(d.id);if(!v)return null;const stage=min(5,(v.notes.length?1+v.notes.length:1)),m=motifsIn(v.title+'. '+v.details,2).filter(x=>!x.mo.flat),wet=T-s.water<2.2;
  return{time:v.kind==='A dream'?'dusk':'day',wide:1.75,tall:1.35,ty:.95,pitch:.26,prop:'can',draw:dt=>{island(2.05,1.25,'#8dbf55');const sh=pass==='shadow';
      const p=M(null,0,0,0,0,0,poked(s,'pot'));D(FPOT,p,'#c9744f',{gloss:.3,rim:.4});D(RING,M(p,0,.36,0,PI/2,0,0,.43,.43,.5),'#f4ead8');D(DISC,M(p,0,.715,0,0,0,0,.45),'#5a3a22',{noCast:true});
      const g=DIO.grow(s,'plant',1,sh?dt:0)+(s.springs.get('gulp')?.x||0);if(sh&&s.springs.get('gulp'))s.springs.get('gulp').step(dt);plantAt(M(p,0,.71,0),stage,g,KINDTONE[v.kind]||'#ff7f9a');
      s.near=[{key:'pot',p:[0,1,0],line:v.notes.length?`Watered ${v.notes.length} ${v.notes.length===1?'time':'times'}. Every note adds a leaf.`:'Planted. Water it with a note and it sprouts.',tone:330}];
      m.forEach((x,i)=>{const q=i?[1.35,-.1]:[-1.35,-.1],k=DIO.grow(s,x.mo.id,1,sh?dt:0);x.mo.build(M(null,q[0],.01,q[1],0,0,poked(s,x.mo.id),.85,.85*max(.02,k),.85));s.near.push({key:x.mo.id,p:[q[0],.5,q[1]],line:x.mo.name});});
      zuriAt(s,.78,.55,.5);},
    air:dt=>{if(wet&&rnd()<dt*70)s.parts.push({p:[.55+rnd(-.1,.05),1.75,.3],v:[rnd(-.8,-.4),rnd(-.4,.3),rnd(-.4,0)],g:-4,life:.6,age:0,c:hex('#8fd3ff'),s:.09,k:1});}};};
DIO.kinds.practice=(d,s)=>{const p=practiceById(d.id);if(!p)return null;const n=p.kept.length,g=.3+min(12,n)*.085,i=max(0,DATA.practices.indexOf(p))%4,kind=['lettuce','tomato','aubergine','pepper'][i];
  return{wide:1.7,tall:1,ty:.45,pitch:.42,prop:keptToday(p)?null:'can',draw:dt=>{island(1.65,1.05);D(BOX,M(null,-.2,.1,0,0,0,0,.92,.12,.55),'#a9744a');D(BOX,M(null,-.2,.21,0,0,0,0,.84,.03,.48),'#6b4026');
      const k=DIO.grow(s,'bed',1,pass==='shadow'?dt:0);for(let j=0;j<6;j++)crop(kind,-.75+(j%3)*.55,.23,j<3?-.2:.2,max(.02,(g+poked(s,'bed'))*k));s.near=[{key:'bed',p:[-.2,.5,0],line:`Kept ${n} ${n===1?'time':'times'}. Gaps don’t undo it.`}];zuriAt(s,1.15,.3,.48);}};};
DIO.kinds.journey=(d,s)=>{const j=journeyById(d.id);if(!j)return null;const lit=min(7,litPosts(j));
  return{time:j.done>=j.steps.length?'dusk':'day',wide:2.6,tall:1,ty:.4,pitch:.5,draw:dt=>{D(DISC,M(null,0,-.02,0,0,0,0,2.6,1,1.55),'#4fb3da',{em:.2,gloss:1,noCast:true});for(let i=0;i<3;i++){const k=(T*.25+i/3)%1;D(RING,M(null,-1.4+i*1.3,.0,.6-i*.5,PI/2,0,0,.1+k*.4,.1+k*.4,.1),'#dff6ff',{em:.8,noCast:true});}
      s.near=[];for(let i=0;i<7;i++){const x=-1.3+i*.52,z=-.45+sin(i*1.1)*.28,on=i<lit;D(CYL,M(null,x,-.1,z,0,0,0,.04,.45,.04),'#70492c');BALL(null,x,.45+poked(s,'b'+i),z,.1,.1,.1,on?'#ffd15c':'#d5d8cc',{em:on?.9:0});s.near.push({key:'b'+i,p:[x,.45,z],line:on?'Behind you':'Still ahead, whenever you’re ready'});}
      const g=DIO.grow(s,'boat',1,pass==='shadow'?dt:0),bx=-1.55+(lit?(lit-1)*.52+.25:0)*g,y=sin(T*1.6)*.03;canoe(bx,y-.02,.35,0,'#a0522d');zuriAt(s,bx-.1,.35,.42,y+.1);}};};
DIO.kinds.capsule=(d,s)=>{const c=capById(d.id);if(!c)return null;const open=c.opened;
  return{time:open?'dusk':'night',wide:1.6,tall:1.15,ty:.7,pitch:.3,mood:open?'up':'open',draw:dt=>{island(1.55,1);const g=DIO.grow(s,'lid',open?1:0,pass==='shadow'?dt:0),m=M(null,0,0,0,0,0,poked(s,'pot'));D(POT,M(m,0,0,0,0,0,0,1.3),'#b5562f',{gloss:.35,rim:.4});D(RING,M(m,0,.6,0,PI/2,0,0,.45,.45,.5),'#f4ead8');D(SPH,M(m,g*.75,.97+g*.75,0,0,0,-g*.8,.27,.09,.27),'#8a3f28',{gloss:.5});
      if(open&&g>.3){const e=M(m,0,1.5+sin(T*2)*.07,0,0,sin(T)*.4,0);D(BOX,M(e,0,0,0,0,0,0,.38,.25,.025),'#fbf6ec',{em:.5});BALL(e,0,0,.045,.09,.09,.04,'#c8506a');}
      s.near=[{key:'pot',p:[0,.8,0],line:open?'It waited, and here it is.':ripe(c)?'It’s ready when you are.':`${daysTo(c.until)} days to go. No peeking.`,tone:240}];zuriAt(s,.95,.3,.46);},
    air:()=>{for(let i=0;i<10;i++)dot_([sin(i*9+T*.3)*1.2,.6+(i*.31)%1.3+sin(T+i)*.1,cos(i*5+T*.2)*.6],hex('#ffe29a'),.4+.4*sin(T*2+i),.1,0);}};};
DIO.kinds.person=(d,s)=>{const p=DATA.circle.find(p=>p.id===d.id);if(!p)return null;const m=motifsIn(p.notes+'. '+p.soon,3).filter(x=>x.mo.id!=='people'&&!x.mo.flat).slice(0,2),h=Math.abs(hash(p.name));
  return{wide:2,tall:1.15,ty:.6,draw:dt=>{island(1.9,1.15);const sh=pass==='shadow';person(null,0,0,{dress:['#2f8f6b','#4f7fd8','#e0785f','#8a6ae0'][h%4],band:'#ffd15c',wrap:'#e0655f',s:.9,wave:T-(s.said?.at??-9)<1.2,y:poked(s,'them')});s.near=[{key:'them',p:[0,.8,0],line:p.soon||p.rel}];
      m.forEach((x,i)=>{const q=i?[1.2,-.1]:[-1.2,-.1],k=DIO.grow(s,x.mo.id,1,sh?dt:0);x.mo.build(M(null,q[0],.01,q[1],0,0,poked(s,x.mo.id),.8,.8*max(.02,k),.8));s.near.push({key:x.mo.id,p:[q[0],.5,q[1]],line:x.mo.name});});heart3(M(null,0,0,0),.02,1.5);zuriAt(s,.72,.6,.42);}};};

/* ================================================================ A JOURNAL PAGE, FULL SCREEN */
const wordCount=t=>(t.trim().match(/\S+/g)||[]).length;
/* the writing, with a scene set in after the paragraphs that call one up */
function illustrated(text,src,id,limit=4){const list=String(text||'').split(/\n\s*\n/),used=new Set();let shown=0;
  return list.map((para,i)=>{let out=`<p>${esc(para)}</p>`;const m=motifsIn(para,2);if(list.length>1&&shown<limit&&m.length&&!used.has(m[0].mo.id)){used.add(m[0].mo.id);shown++;out+=DIO.tag('para',id,{n:i,src,cls:'inline',cap:m[0].mo.name});}return out;});}
const mediaExtras=p=>p.media.filter(x=>x.k!=='photo'&&x.k!=='doodle'&&x.k!=='stamp').map(x=>x.k==='voice'?`<div class="clip">${B('playClip','',{k:'ib acc',i:'play',a:'Play voice note',x:x.len})}<span class="bars">${Array.from({length:30},(_,i)=>`<i style="height:${6+(i*7%13)}px"></i>`).join('')}</span><small>${clock(x.len)}</small></div>`:`<div class="slip">${icon(x.k==='song'?'song':x.k==='video'?'video':'ticket')}<span><small>${x.k==='song'?'SONG OF THE DAY':x.k==='video'?'VIDEO':'TICKET'}</small><br>${esc(x.t)}</span></div>`).join('');
const stickerRow=p=>p.stickers.length?`<div class="row2 stickers">${p.stickers.map(stick).join('')}</div>`:'';
const siblings=p=>pagesNewest(p.book);
SCREENS.page={theme:'paper',
  view(a,s){const p=pageById(a.id);if(!p)return bar('Your page')+'<div class="body"><p class="soft">This page is gone.</p></div>';
    if(sealedNow(p))return bar('A sealed page')+`<div class="body center" style="display:flex;flex-direction:column;justify-content:center"><div class="envelope"><span class="seal">${icon('lock')}</span><em>${esc(p.sealed.line)}</em></div><h2>Sealed on ${fmt(p.sealed.on)}</h2><p class="soft">You can open it on ${fmt(p.sealed.until,{weekday:'long',day:'numeric',month:'long',year:'numeric'})}. We’ll let you know.</p></div>`;
    const st=p.media.find(x=>x.k==='stamp'),list=siblings(p),i=list.indexOf(p),n=wordCount(p.text),photos=polaroids(p),body=illustrated(a.raw?p.said:p.text,'page',p.id);
    if(photos)body.splice(min(2,body.length),0,photos);
    const q=marginFor(p.text);
    return bar(fmt(p.d,{weekday:'short',day:'numeric',month:'long'}),B('pageMenu','',{k:'ib',i:'more',a:'Page options'}))+`<div class="body full">${a.raw||a.edit?'':DIO.tag('page',p.id,{cls:'hero',cap:'Tap anything from your day · drag to turn'})}
      <article class="leaf">${st?`<span class="postmark"><b>${esc(st.place)}</b><span>${esc(st.temp)}</span><small>${esc(st.wx)}</small></span>`:''}<h1>${esc(p.title)}</h1><p class="meta">${mdot(p.mood)}${moodOf(p.mood)?.[1]||'No mood yet'} · ${n} words · ${max(1,Math.round(n/200))} min</p>${p.prompt?`<p class="hand">${esc(p.prompt)}</p>`:''}
        ${p.voice?`<div class="player">${B('play','',{k:'ib acc',i:a.playing?'pause':'play',a:a.playing?'Pause':'Play recording'})}<div class="grow"><div class="track"><i style="width:${(a.at||0)/p.voice*100}%"></i></div><small class="soft">${clock(a.at||0)} / ${clock(p.voice)}</small></div></div>`:''}
        ${p.said?`<div class="seg">${B('said','Your page',{x:0,p:!a.raw})}${B('said','Exactly what you said',{x:1,p:!!a.raw})}</div>`:''}
        <div class="serif text long">${body.join('')}</div>${mediaExtras(p)}${p.flower?`<div class="pressed">${icon('garden')}<span class="hand">Pressed from “${esc(p.flower)}”</span></div>`:''}${stickerRow(p)}${p.said?'<p class="soft">Written up by Zuri from what you said.</p>':''}</article>
      <div class="row2 nowrap actions">${B('pg_edit','Keep writing',{k:'gold wide',i:'pen'})}${B('addSheet','Add',{i:'plus'})}</div>
      <span class="label">How it felt</span>${moodChips(p.mood,'setMood')}<div style="height:12px"></div>${drawnCard(p.drawn,true)}
      ${DATA.helpers.margin&&!p.text.includes(q)?`<div class="card2"><small class="soft">ZURI IN THE MARGIN</small><p class="wonder">${q}</p><textarea data-f="ans" class="auto" rows="2" aria-label="Your answer" placeholder="Carry on, if you like">${esc(a.ans||'')}</textarea><div style="margin-top:8px">${B('pg_answer','Add it to the page',{k:'chip'})}</div></div>`:''}
      <div class="row2 between nowrap turn">${i<list.length-1?B('pg_turn','Older',{x:list[i+1].id,i:'left'}):'<span></span>'}<small class="soft">Page ${pageNo(p)}</small>${i>0?B('pg_turn','Newer',{x:list[i-1].id,i:'right'}):'<span></span>'}</div></div>`;},
  bind(n,a,s){autoGrow(n);if(a.playing){const p=pageById(a.id),t=setTimeout(()=>{a.at=(a.at||0)+1;if(a.at>=p.voice){a.at=0;a.playing=false;}UI.paint(s);},1000);s.off.push(()=>clearTimeout(t));}}};
function autoGrow(n){for(const t of n.querySelectorAll('textarea.auto')){const size=()=>{t.style.height='auto';t.style.height=t.scrollHeight+2+'px';};t.addEventListener('input',()=>{const b=n.querySelector('.body'),y=b?.scrollTop;size();if(b)b.scrollTop=y;});size();setTimeout(size,60);}}
DO.pg_edit=()=>{const id=J().id;MIC.stop();UI.go('write',{id});};
DO.pg_turn=id=>{const a=J();Object.assign(a,{id,playing:false,at:0,raw:false,ans:''});beep(300,.28,.04,1.3);repaint();const b=UI.top.node.querySelector('.body');b.scrollTop=0;if(!REDUCED)b.animate([{opacity:0,transform:'perspective(900px) rotateY(-14deg)',transformOrigin:'left'},{opacity:1,transform:'none',transformOrigin:'left'}],{duration:420,easing:'cubic-bezier(.2,.8,.3,1)'});
  if(scene==='jw'&&JW.view==='book'){const i=JW.list().findIndex(p=>p.id===id);if(i>=0)JW.idx=i;}};
DO.pg_answer=()=>{const a=J(),p=pageById(a.id),t=(a.ans||'').trim();if(!t)return UI.toast('Write a line first');p.text+=`\n\n${marginFor(p.text)}\n\n${t}`;p.drawn=DATA.helpers.drawn?drawOut(p.text):p.drawn;a.ans='';kept();repaint();UI.toast('Added to the page');};

/* things from the world can be stood on any page */
const addSheet0=DO.addSheet;
DO.addSheet=()=>{addSheet0();const p=P(),sheet=UI.top.node.querySelector('.sheet2');if(!p||!sheet)return;sheet.insertAdjacentHTML('beforeend',`<span class="label">Stand something in the scene</span><div class="row2 wrap">${MOTIFS.map(m=>B('pg_object',m.name,{x:m.id,k:'chip',p:!!p.objects?.includes(m.id)})).join('')}</div>`);};
DO.pg_object=id=>{const p=P();p.objects||=[];const i=p.objects.indexOf(id);if(i>=0)p.objects.splice(i,1);else if(p.objects.length<4)p.objects.push(id);else return UI.toast('Four is plenty for one page');kept();DO.shutSheet();repaint();};

/* ================================================================ WRITING, FULL SCREEN */
const draftNow=()=>{const s=UI.stack.findLast(s=>s.name==='write');return s?s.args.d:null;};
const newDraft=o=>({text:'',title:'',mood:null,media:[],stickers:[],objects:[],spoken:false,seconds:0,prompt:promptToday(),flower:growing().find(keptToday)?.name||null,book:null,...o});
SCREENS.write={theme:'paper',
  view(a){if(!a.d){a.editing=!!a.id;a.d=a.id?pageById(a.id):(DATA.draft=Object.assign(newDraft({book:a.book??null}),DATA.draft||{},a.seed||{}));a.d.objects||=[];}const d=a.d;
    return bar(a.editing?'Keep writing':'Today',B('w_keep',a.editing?'Done':'Keep page',{k:'gold'}))+`<div class="body full">${DIO.tag('write','draft',{cls:'hero short',cap:motifsIn(d.text).length?'Your words are standing up':'What you write will grow here'})}
      <article class="leaf writing"><input type="text" id="wtitle" class="title" aria-label="Title" placeholder="A title, if you like" value="${esc(d.title||'')}">${d.prompt&&!a.editing?`<p class="hand">${esc(d.prompt)}</p>`:''}
        <textarea id="wtext" class="auto" rows="12" aria-label="Your page" placeholder="Take all the room you need.">${esc(d.text)}</textarea>${polaroids(d)}${mediaExtras(d)}${stickerRow(d)}</article>
      <div class="card2 margin" ${a.q?'':'hidden'}><small class="soft">ZURI IN THE MARGIN</small><p class="wonder">${esc(a.q||'')}</p>${B('w_takeQ','Answer it',{k:'gold chip'})} ${B('w_noQ','Not now',{k:'link'})}</div></div>
      <div class="dockw">${moodChips(d.mood,'w_mood')}<div class="row2 nowrap"><span class="soft grow" id="wcount">${wordCount(d.text)} words</span>${B('w_speak',a.saying?'Stop':'Speak',{k:a.saying?'gold':'',i:'mic',p:!!a.saying})}${B('addSheet','Add',{i:'plus'})}</div></div>`;},
  bind(n,a,s){autoGrow(n);const d=a.d,t=n.querySelector('#wtext'),cap=n.querySelector('.hero figcaption');let had=motifsIn(d.text).length;
    const changed=()=>{d.text=t.value;n.querySelector('#wcount').textContent=wordCount(d.text)+' words';const m=motifsIn(d.text);if(m.length>had)cap.textContent=m.at(-1).mo.name+' is standing up';had=m.length;save();
      clearTimeout(a.idle);if(DATA.helpers.margin&&!a.declined&&!a.q&&d.text.trim().length>=60)a.idle=setTimeout(()=>{a.q=marginFor(d.text);const c=n.querySelector('.margin');if(c){c.hidden=false;c.querySelector('.wonder').textContent=a.q;}},4000);};
    t.addEventListener('input',changed);n.querySelector('#wtitle').oninput=e=>{d.title=e.target.value;save();};
    if(a.saying){t.readOnly=true;const i=setInterval(()=>{const w=[a.base,MIC.words()].filter(Boolean).join(' ');if(w&&w!==t.value){t.value=w;d.spoken=true;t.dispatchEvent(new Event('input'));const b=n.querySelector('.body');b.scrollTop=b.scrollHeight;}if(!MIC.on){a.saying=false;d.seconds+=MIC.secs();UI.paint(s);}},250);s.off.push(()=>clearInterval(i));}},
  back(s){const a=s.args;if(a.saying){a.saying=false;MIC.stop();}clearTimeout(a.idle);if(!a.editing){const d=a.d;if(!d.text.trim()&&!d.title&&!d.media.length){delete DATA.draft;}else UI.toast('Draft kept');}save();if(a.editing)setTimeout(()=>UI.stack.length&&UI.paint());return false;}};
DO.w_mood=k=>{const d=J().d;d.mood=d.mood===k?null:k;save();repaint();};
DO.w_takeQ=()=>{const a=J();a.d.text=a.d.text.trimEnd()+`\n\n${a.q}\n\n`;a.q=null;a.declined=true;save();repaint();const t=UI.top.node.querySelector('#wtext');t.focus();t.selectionStart=t.selectionEnd=t.value.length;};
DO.w_noQ=()=>{const a=J();a.q=null;a.declined=true;UI.top.node.querySelector('.margin').hidden=true;};
const speakInto=a=>{if(!MIC.start(()=>UI.toast('The microphone isn’t available, so type it'))){noMic();return false;}a.base=a.d?.text||draftNow()?.text||DATA.draft?.text||'';a.saying=true;return true;};
DO.w_speak=()=>{const a=J();if(a.saying){a.saying=false;a.d.seconds+=MIC.secs();return MIC.stop().then(w=>{if(w){a.d.text=[a.base,w].filter(Boolean).join(' ');a.d.spoken=true;}save();repaint();});}if(speakInto(a))repaint();};
DO.w_keep=()=>{const a=J(),d=a.d,finish=()=>{if(a.editing){d.title=d.title.trim()||titleFrom(d.text);d.drawn=DATA.helpers.drawn?drawOut(d.text):d.drawn;clearTimeout(a.idle);kept();UI.pop();UI.unguard();return;}
    if(!d.text.trim()&&!d.media.length)return UI.toast('A line or a photo first');
    const p=makePage({...d,answer:'',q:null});Object.assign(p,{title:d.title.trim()||p.title,media:d.media,stickers:d.stickers,objects:d.objects});delete DATA.draft;clearTimeout(a.idle);kept();
    if(scene==='jw'){JW.book=p.book;JW.idx=max(0,JW.list().indexOf(p));JW.keptId=p.id;}UI.replace('page',{id:p.id});UI.toast('Kept. Page '+pageNo(p)+'.');chime();};
  if(a.saying){a.saying=false;d.seconds+=MIC.secs();MIC.stop().then(w=>{if(w){d.text=[a.base,w].filter(Boolean).join(' ');d.spoken=true;}finish();});}else finish();};
const openWriter=(mic,o={})=>{if(UI.stack.some(s=>s.name==='write'))return;const a={book:scene==='jw'?JW.book:null,...o};if(mic&&MIC.start(()=>UI.toast('The microphone isn’t available, so type it'))){a.base=DATA.draft?.text||'';a.saying=true;}else if(mic)noMic();UI.go('write',a);};
JW.startWrite=mic=>openWriter(mic);
/* a lantern answer that wants more room */
PA.lanFull=S=>{const l=S.lan;MIC.stop();S.lan=null;wide();openWriter(false,{seed:{text:l.text,prompt:l.q}});};

/* ================================================================ A SEED, FULL SCREEN */
SCREENS.seed={theme:'paper',view(a){const s=seedById(a.id);if(!s)return bar('Seed')+'<div class="body"><p class="soft">This seed was let go.</p></div>';
  const body=illustrated(s.details,'seed',s.id,3);
  return bar('Seed jar',B('s_edit',a.edit?'Done':'Edit',{k:'link'}))+`<div class="body full">${DIO.tag('seed',s.id,{cls:'hero tall',cap:'Tap the pot · drag to turn'})}
    <article class="leaf"><small class="kind">${s.kind.toUpperCase()}</small>${a.edit?`<input type="text" id="s-title" class="title" aria-label="Name" value="${esc(s.title)}">`:`<h1>${esc(s.title)}</h1>`}<p class="meta">planted ${fmt(s.planted,{day:'numeric',month:'short'})}${s.tags.length?' · '+s.tags.map(t=>'#'+t).join(' '):''}</p>
      ${a.edit?`<textarea id="s-details" class="auto" rows="6" aria-label="The details">${esc(s.details)}</textarea>`:`<div class="serif text long">${s.details?body.join(''):'<p class="soft">No details yet. Tap Edit and give it room.</p>'}</div>`}
      ${s.photo?`<div class="pols"><figure class="pol"><img src="${s.photo}" alt="Seed photo"><figcaption></figcaption></figure></div>`:''}${s.link?`<div class="slip">${icon('pin')}<span>${esc(s.link)}</span></div>`:''}
      ${s.voice?`<div class="slip">${icon('mic')}<span class="grow"><small>VOICE NOTE, ${clock(s.voice.secs)}</small><br>${esc(s.voice.text)}</span></div>`:''}</article>
    <div class="card2 watering"><textarea id="wn" data-f="note" class="auto" rows="3" aria-label="A new note" placeholder="What’s new with it? Write as much as you like.">${esc(a.note||'')}</textarea><div style="margin-top:8px">${B('s_water','Water it',{k:'gold wide',i:'drop'})}</div></div>
    <span class="label">Its story · watered ${s.notes.length} ${s.notes.length===1?'time':'times'}</span><ol class="timeline">${[...s.notes].reverse().map(n=>`<li><small>${fmt(n.d,{weekday:'short',day:'numeric',month:'short'})}</small>${paras(n.t)}</li>`).join('')}<li><small>${fmt(s.planted,{weekday:'short',day:'numeric',month:'short'})}</small>Planted.</li></ol>
    <div class="row2 wrap">${B('s_photoAdd','Photo',{k:'chip',i:'image'})}${B('s_task',DATA.tasks.includes(s.title)?'In your tasks ✓':'Make it a task',{k:'chip'})}${B('s_practise','Make it a practice',{k:'chip'})}${B('s_gone',a.sure?'Tap again to let it go':'Let it go',{k:'chip'})}</div></div>`;},
  bind(n,a){autoGrow(n);const s=seedById(a.id);if(a.edit&&s){n.querySelector('#s-title').oninput=e=>{s.title=e.target.value||s.title;save();};n.querySelector('#s-details').addEventListener('input',e=>{s.details=e.target.value;save();});}if(a.water){a.water=false;setTimeout(()=>n.querySelector('.watering')?.scrollIntoView({block:'center'}),80);}},
  back(){if(inPlace('seeds'))PLACES.seeds.sync(state());repaintWorld();return false;}};
DO.s_edit=()=>{J().edit=!J().edit;repaint();};
DO.s_photoAdd=()=>{const s=seedById(J().id);pickFile('image/*',f=>shrink(f).then(src=>{s.photo=src;save();repaint();}).catch(()=>UI.toast('That picture could not be read')));};
const water0=DO.s_water;
DO.s_water=()=>{const a=J(),s=seedById(a.id),n=s.notes.length;water0();if(s.notes.length===n)return;const c=UI.top.node.querySelector('canvas[data-dio=seed]');if(c){const st=DIO.state(c);st.water=T;const g=spring(0,60,6);g.v=2.2;st.springs.set('gulp',g);UI.top.node.querySelector('.body').scrollTo({top:0,behavior:REDUCED?'auto':'smooth'});}};

/* the other pages of single things get their own scene too */
for(const[name,kind,key]of[['practice','practice','id'],['journey','journey','id'],['capsule','capsule','id'],['person','person','id']]){const view=SCREENS[name].view;
  SCREENS[name].view=(a,s)=>view(a,s).replace(name==='practice'?/<svg class="sprout big"[\s\S]*?<\/svg>/:/$^/,'').replace(/<div class="body([^"]*)"([^>]*)>/,(m,c,rest)=>m+DIO.tag(kind,a[key],{cls:'hero short',cap:'Tap and drag'}));}

/* the journal lock covers pages reached from anywhere */
const locked=()=>DATA.priv.lock&&!UI.unlocked;
DO.openPage=id=>UI.go(locked()?'gatelock':'page',locked()?{then:id}:{id});
DO.v_unlock=()=>{const then=UI.top.args.then;UI.unlocked=true;if(then)UI.replace('page',{id:then});else UI.back();UI.toast('Welcome back');};

/* redraw scenes the moment a screen is painted */
{const paint0=UI.paint;UI.paint=function(s,fresh){paint0.call(this,s,fresh);DIO.frame();};}

/* sample entries long enough to show what a real page holds */
if(!DATA.longSample){DATA.longSample=1;
  const p=DATA.pages.find(p=>p.title==='A walk that helped');
  if(p&&p.text.startsWith('I took the long way home')){p.text=['I took the long way home along the river. The light was low and gold, and I didn’t look at my phone once. For the first few minutes my head was still in the afternoon, replaying a conversation I had already finished, and then somewhere past the second bend it simply stopped.',
    'Work had been a pile of small things. Two meetings that could have been one, a deadline that moved, and an inbox that kept filling while I was answering it. I said yes to one more thing than I should have. I noticed it as I said it, which is new. Next time I want to notice it just before.',
    'When I got in I made tea and sat in the kitchen with the window open. I did nothing for a whole mug of it. It felt strange for about three minutes and then it felt like the best part of the day.',
    'Mum called while the soup was on. We laughed about the old radio that only works if you hold the aerial, and she told me the same story about the neighbour twice, and I didn’t mind at all. I want to call her tomorrow too, without waiting for a reason.',
    'I’m still worried about the rent, but less than this morning. I wrote the numbers down and they are tight, not impossible.',
    'Rain started just as I was closing the curtains. Tonight I’m grateful for the river, for the tea, and for a day that ended softer than it began.'].join('\n\n');p.said=null;p.voice=null;p.drawn=drawOut(p.text);}
  const q=DATA.seeds.find(s=>s.id==='s2');
  if(q){q.details=['Start with flatbread: flour on everything is part of it. She likes anything she can squash with her hands, so dough first and patience later.','We could do it in my kitchen on a Saturday morning, with music on and the radio up, and no hurry about the mess.','If it goes well, a birthday cake with cinnamon in spring. If it goes badly we make tea, laugh about it and try again.'].join('\n\n');}
  save();}
