'use strict';
/* The camera, the drawing, the labels, and everything a finger can do to the world. */
let env,dark=false,ARG='',route='today',BIG=false;
const cam={tx:spring(0,30,11),ty:spring(1,30,11),tz:spring(0,30,11),dist:spring(14,24,9),pitch:spring(.4,24,9),yaw:spring(0,30,10),fov:spring(.96,26,9),shift:spring(.4,60,15),zoom:spring(1,40,12),eye:[0,0,0],f:[0,0,-1],r:[1,0,0],u:[0,1,0],vp:I()};
const TIMES={day:{top:'#3f95e0',mid:'#8fcaf0',hor:'#f7e3bd',sunC:'#ffe9b0',lit:'#a0845a',sky:'#647c9c',gnd:'#55432f',rim:'#e0cc9c',night:0,dir:[.45,.72,.52],w:'#2f7f97'},
 night:{top:'#04041a',mid:'#151550',hor:'#3f3474',sunC:'#000000',lit:'#4a5c99',sky:'#3b4a82',gnd:'#1c1c34',rim:'#7f8dff',night:1,dir:[.35,.7,.55],w:'#0e1440'}};
const rgb=o=>{const r={};for(const k in o)r[k]=typeof o[k]==='string'?hex(o[k]):o[k];return r;};
const envFor=t=>{const n=dark||t?.night,e=rgb({...TIMES[n?'night':'day'],...(n?{}:t?.sky)});if(t?.inside&&n){e.lit=e.lit.map((v,i)=>v*[1.1,.85,.7][i]);e.sky=e.sky.map((v,i)=>v*[1.7,1.35,1.1][i]);}return e;};
env=envFor();
const pageEl=$('page'),pinsEl=$('pins'),stageOf=()=>STAGES[PAGES[route]?.world]||null;
let winEl=null;const winH=()=>winEl?winEl.offsetHeight:0,playing=()=>stage.offsetParent!==null&&stage.clientWidth>0;

function groundOf(t){if(t.mesh)return t.mesh;const n=120,W_=52,D0=56,P_=[],N=[],C=[],X=[],h=t.ground.h,x0=t.swipe?12:0;
  for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const x=(i/n-.5)*W_+x0,z=j/n*D0-42,e=.2;P_.push(x,h(x,z),z);N.push(...norm([h(x-e,z)-h(x+e,z),2*e,h(x,z-e)-h(x,z+e)]));C.push(...t.ground.c(x,z));}
  for(let j=0;j<n;j++)for(let i=0;i<n;i++){const a=j*(n+1)+i,b=a+n+1;X.push(a,b,a+1,a+1,b,b+1);}
  t.mesh={land:mesh(P_,N,X,C)};if(t.grass===null||t.inside)return t.mesh;
  const GP=[],GN=[],GC=[],GS=[],GX=[],[c0,c1]=(t.grass||['#5e9a3a','#c6dd70']).map(hex);seed=11;let k=0,tries=0;
  while(k<1700&&tries++<10000){const x=rnd(-8,8),z=rnd(-8,7),y=h(x,z),col=t.ground.c(x,z);if(y<0||(!t.anyGrass&&col[1]<col[0]*.96)||t.avoid?.(x,z))continue;k++;const tone=mix3(c0,c1,rnd());
    for(let b=0;b<4;b++){const q=GP.length/3,a=rnd(0,TAU),bh=rnd(.07,.22),bx=x+rnd(-.09,.09),bz=z+rnd(-.09,.09),lx=cos(a)*.06,lz=sin(a)*.06;GP.push(bx-.022,y,bz,bx+.022,y,bz,bx+lx,y+bh,bz+lz);for(let v=0;v<3;v++)GN.push(lx,1,lz);GC.push(...col,...col,...tone.map(v=>v*1.16));GS.push(0,0,1);GX.push(q,q+1,q+2);}}
  t.mesh.grass=mesh(GP,GN,GX,GC,GS);return t.mesh;}
function scenery(t){const k=dark?'night':'day';t.scene=t.scene||{};if(t.scene[k])return t.scene[k];const s=seed;seed=29;t.scene[k]=bake(()=>{if(t.hills!==null&&!t.inside)hills(t.hills||['#8fbf7e','#8cb3a0','#a3b9c4'],t.woods,t.hillZ);if(t.fleck!==null&&!t.inside)meadow(t,110,t.avoid);t.build();});seed=s;return t.scene[k];}

/* ---------- things you can pick up ---------- */
const POS={};let near=null;
const thingsNow=()=>stageOf()?.things?.()||[];
function moveThings(dt){for(const t of thingsNow()){const p=POS[t.id]||(POS[t.id]=[t.home[0],t.home[1]+(REDUCED?0:1.6),t.home[2]]);if(HELD?.id===t.id&&HELD.at){for(let i=0;i<3;i++)p[i]+=(HELD.at[i]-p[i])*min(1,dt*18);}else for(let i=0;i<3;i++)p[i]+=(t.home[i]-p[i])*min(1,dt*7);}}
function drawAll(){const t=stageOf(),g=groundOf(t);D(g.land,I(),[1,1,1],{rim:.03,noCast:true});if(g.grass)D(g.grass,I(),[1,1,1],{wind:.05,rim:0,noCast:true});stampMesh(scenery(t),I());if(!t.inside)clouds();if(!t.inside&&!t.night)birds();
  const s=seed;seed=83;t.draw();for(const k of thingsNow()){const p=POS[k.id]||k.home;k.draw(p[0],p[1],p[2],HELD?.id===k.id);}drawFx();seed=s;
  if(pass!=='glass')drawZuri(M(null,zuri.x,zuri.y,zuri.z,0,zuri.yaw+(zuri.hop?0:cam.yaw.x),0,.62));}
function air(t){const k=t.air;if(!k||REDUCED)return;if(k==='snow'||k==='petals'||k==='leaves'){const c={snow:['#ffffff','#eef4ff'],petals:['#ffb7d2','#ffe0ec'],leaves:['#e8762c','#f2b544']}[k].map(hex),v={snow:.55,petals:.45,leaves:.6}[k];for(let i=0;i<70;i++){const y=5.5-((i*.77+T*v*(1+i%3*.25))%5.6),x=((i*3.71+T*.25+sin(T*.9+i)*.35)%9.6)-4.8,z=((i*2.13)%8)-5.2;dot_([x,y,z],c[i%2],.9,k==='snow'?.055:.075,1);}flush(false);}
  if(k==='motes'){for(let i=0;i<34;i++){const x=cam.tx.x+sin(i*12.9+T*.13)*4,z=cos(i*7.7+T*.11)*3-.5,y=.4+((i*.37+T*.06)%3);dot_([x,y,z],hex('#fff4c8'),.5+.3*sin(T*1.5+i),.05,0);}flush(true);}}
function updateCam(dt){for(const k of['tx','ty','tz','dist','pitch','yaw','fov','shift','zoom'])cam[k].step(dt);
  const yaw=cam.yaw.x+(REDUCED?0:sin(T*.22)*.03),p=cam.pitch.x,d=cam.dist.x*cam.zoom.x,t=[cam.tx.x,cam.ty.x,cam.tz.x];
  cam.eye=[t[0]+sin(yaw)*cos(p)*d,t[1]+sin(p)*d,t[2]+cos(yaw)*cos(p)*d];cam.f=[-sin(yaw)*cos(p),-sin(p),-cos(yaw)*cos(p)];cam.r=norm(cross(cam.f,[0,1,0]));cam.u=cross(cam.r,cam.f);
  const Pm=persp(cam.fov.x,cv.width/cv.height,.3,240);Pm[9]=-cam.shift.x;cam.vp=mul(Pm,lookAt(cam.eye,add(cam.eye,cam.f,d)));}
function project(p){const m=cam.vp,w=m[3]*p[0]+m[7]*p[1]+m[11]*p[2]+m[15];if(w<=0)return null;
  return [(m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12])/w*.5*stage.clientWidth+stage.clientWidth/2,stage.clientHeight/2-(m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13])/w*.5*stage.clientHeight];}
const shiftFor=()=>{const H=stage.clientHeight||844,w=winH();return 1-2*((w*(BIG?.66:.55)+16-min(pageEl.scrollTop,w)*.45)/H);};

function render(){const t=stageOf();if(!t||!playing())return;resize();
  const sun=norm(env.dir),c=[cam.tx.x,0,cam.tz.x-1],lvp=mul(ortho(8.5,1,80),lookAt(add(c,sun,40),c));
  gl.enable(gl.DEPTH_TEST);gl.disable(gl.BLEND);gl.bindFramebuffer(gl.FRAMEBUFFER,SH.f);gl.viewport(0,0,1024,1024);gl.clearColor(1,1,1,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,null);gl.useProgram(DEPTH.p);gl.uniformMatrix4fv(DEPTH.u.uLVP,false,lvp);gl.uniform1f(DEPTH.u.uT,T);pass='shadow';drawAll();
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,cv.width,cv.height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const th=Math.tan(cam.fov.x/2),asp=cv.width/cv.height,u=SKY.u,sunAt=(az,e_)=>{const a=az*PI/180,e=e_*PI/180;return [sin(a)*cos(e),sin(e),-cos(a)*cos(e)];};gl.useProgram(SKY.p);bind(quad);gl.depthMask(false);
  gl.uniform3fv(u.uF,add(cam.f,cam.u,-th*cam.shift.x));gl.uniform3fv(u.uR,cam.r.map(v=>v*th*asp));gl.uniform3fv(u.uU,cam.u.map(v=>v*th));gl.uniform3fv(u.uTop,env.top);gl.uniform3fv(u.uMid,env.mid);gl.uniform3fv(u.uHor,env.hor);
  gl.uniform3fv(u.uSun,sunAt(14,12));gl.uniform3fv(u.uSunC,env.sunC);gl.uniform3fv(u.uMoon,sunAt(11,13));gl.uniform1f(u.uNight,env.night);gl.uniform1f(u.uDay,1-env.night);gl.uniform1f(u.uT,T);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);gl.depthMask(true);
  const fogR=[cam.dist.x+9,cam.dist.x+42],l=LIT.u;gl.useProgram(LIT.p);gl.bindTexture(gl.TEXTURE_2D,SH.t);gl.uniform1i(l.uSh,0);
  gl.uniformMatrix4fv(l.uVP,false,cam.vp);gl.uniformMatrix4fv(l.uLVP,false,lvp);gl.uniform1f(l.uT,T);gl.uniform3fv(l.uEye,cam.eye);gl.uniform3fv(l.uSun,sun);gl.uniform3fv(l.uSunC,env.lit);gl.uniform3fv(l.uSky,env.sky);gl.uniform3fv(l.uGnd,env.gnd);gl.uniform3fv(l.uRimC,env.rim);gl.uniform3fv(l.uFog,env.hor);gl.uniform2f(l.uFogR,...fogR);
  gl.uniform3fv(l.uLP,[0,2.2,.5]);gl.uniform3fv(l.uLC,[1.6*env.night,1.1*env.night,.5*env.night]);
  SIGNS=[];pass='main';drawAll();
  gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);
  if(t.pools){const w=WATER2.u;gl.useProgram(WATER2.p);bind(DISC);gl.uniformMatrix4fv(w.uVP,false,cam.vp);gl.uniform3fv(w.uEye,cam.eye);gl.uniform3fv(w.uDeep,env.w);gl.uniform3fv(w.uRefl,mix3(env.mid,env.hor,.45));gl.uniform3fv(w.uSun,sunAt(14,14));gl.uniform3fv(w.uSunC,env.sunC);gl.uniform3fv(w.uFog,env.hor);gl.uniform2f(w.uFogR,...fogR);gl.uniform4fv(w.uRip,rip);gl.uniform1f(w.uT,T);gl.uniform1f(w.uNight,env.night);
    for(const[x,y,z,sx,sz]of t.pools){gl.uniformMatrix4fv(w.uM,false,M(null,x,y,z,0,0,0,sx,1,sz));gl.drawElements(gl.TRIANGLES,DISC.n,gl.UNSIGNED_SHORT,0);}}
  gl.useProgram(LIT.p);pass='glass';gl.depthMask(false);drawAll();gl.depthMask(true);air(t);
  if(env.night>.05&&!t.inside)for(let i=0;i<34;i++){const x=cam.tx.x+sin(i*12.9+T*.2)*5,z=cos(i*7.7+T*.17)*4.5-.5,y=.4+((i*.37)%2.4)+sin(T+i)*.2;dot_([x,y,z],hex('#ffd45e'),env.night*(.3+.3*sin(T*2+i)),.26,0);dot_([x,y,z],hex('#fff4c0'),env.night*.9,.05,1);}
  for(const p of parts)dot_(p.p,p.c,min(1,(1-p.age/p.life)*1.6),p.s,p.k);flush(env.night>.4);
  finish(.54+cam.shift.x*.5,.4);placePins();
  const b=$('bubble'),bp=project([zuri.x,zuri.y+1.2,zuri.z]);if(bp){const half=b.offsetWidth/2+8;b.style.left=clamp(bp[0],half,stage.clientWidth-half)+'px';b.style.top=clamp(bp[1],110,max(116,winH()-34))+'px';}}
const rip=new Float32Array(16).fill(-99);

/* ---------- labels that sit in the world ---------- */
let pinKey='',PIN=[];
function pinsNow(){if(HELD&&HELD.moved)return stageOf().zones().filter(z=>z.id!==HELD.id).map(z=>({p:z.p,t:z.label,zone:1,hot:near===z}));return stageOf()?.pins()||[];}
function placePins(){const l=pinsNow(),key=l.map(p=>[p.t,p.s,p.tone,p.go,p.zone].join('|')).join('~');
  if(key!==pinKey){pinKey=key;pinsEl.innerHTML=l.map(p=>`<${p.go?'button':'span'} class="pin ${p.tone||''}${p.zone?' zone':''}" ${p.go?act(p.go[0],p.go[1]):''} ${p.fly?`data-fly="${p.fly}"`:''}><b>${esc(p.t)}</b>${p.s?`<small>${esc(p.s)}</small>`:''}</${p.go?'button':'span'}>`).join('');PIN=[...pinsEl.children].map(e=>({e,w:e.offsetWidth,h:e.offsetHeight}));}
  const W=stage.clientWidth,lim=winH()-pageEl.scrollTop-24,out=[];
  l.forEach((p,i)=>{const q=project(p.p),n=PIN[i];if(!q||!n)return;out.push({n,x:q[0],y:q[1],hot:p.hot,out:q[0]<-20||q[0]>W+20||(stageOf().swipe&&abs(q[0]-W/2)>W*.42)});});
  out.sort((a,b)=>b.y-a.y);const put=[],bb=$('bubble');if(bubbleT&&bb.offsetWidth)put.push({x:parseFloat(bb.style.left)||0,y:(parseFloat(bb.style.top)||0),n:{w:bb.offsetWidth,h:bb.offsetHeight}});
  for(const o of out){const w=o.n.w,h=o.n.h;o.x=clamp(o.x,w/2+8,W-w/2-8);for(let k=0;k<6;k++){const c=put.find(q=>abs(q.x-o.x)<(q.n.w+w)/2+3&&o.y>q.y-q.n.h-h+h-3&&o.y-h<q.y+3);if(!c)break;o.y=c.y-c.n.h-5;}
    const off=o.out||o.y>lim||o.y-h<58;if(!off)put.push(o);o.n.e.style.transform=`translate(${(o.x-w/2).toFixed(1)}px,${(o.y-h).toFixed(1)}px)`;o.n.e.classList.toggle('off',off);o.n.e.classList.toggle('hot',!!o.hot);}}

/* ---------- each frame ---------- */
let bubbleT=0;
function say(s,sec=3.4){const b=$('bubble');b.textContent=s;b.classList.add('on');bubbleT=T+sec;}
function update(dt){T+=dt;watchSpeed(dt);const g=envFor(stageOf()),k=1-Math.exp(-dt*3);for(const f in g)env[f]=Array.isArray(g[f])?mix3(env[f],g[f],k):lerp(env[f],g[f],k);
  cam.shift.t=shiftFor();updateCam(dt);zuri.sq.step(dt);zuri.sprout.step(dt);stepFx(dt);moveThings(dt);GROW=max(0,GROW-dt*1.6);
  const h=zuri.hop;if(h){h.t+=dt;const k=min(1,h.t/h.d);zuri.x=lerp(h.from[0],h.to[0],k);zuri.z=lerp(h.from[2],h.to[2],k);zuri.y=lerp(h.from[1],h.to[1],k)+sin(k*PI)*.6;if(k>=1){zuri.hop=null;zuri.face=0;zuri.sq.v-=6;puff([zuri.x,zuri.y+.05,zuri.z],6,{c:'#ffffff',s:.12,up:.5,spread:.7,life:.5});}}
  else if(stageOf()?.swipe){const x=isl(ISLE)+1.05;if(abs(zuri.x-x)>1.2)hopTo(x,.75,isleY(ISLE)+.13);else zuri.y=isleY(ISLE)+.13;}
  zuri.blink-=dt;if(zuri.blink<0)zuri.blink=rnd(2,5);zuri.wave=max(0,zuri.wave-dt);let d=(zuri.face-zuri.yaw)%TAU;if(d>PI)d-=TAU;if(d<-PI)d+=TAU;zuri.yaw+=d*min(1,dt*9);
  for(let i=parts.length-1;i>=0;i--){const q=parts[i];q.age+=dt;q.v[1]+=q.g*dt;q.p=add(q.p,q.v,dt);if(q.age>=q.life)parts.splice(i,1);}
  if(bubbleT&&T>bubbleT){bubbleT=0;$('bubble').classList.remove('on');}}
function hopTo(x,z,y){zuri.hop={from:[zuri.x,zuri.y,zuri.z],to:[x,y??stageOf().ground.h(x,z),z],t:0,d:.55};zuri.face=Math.atan2(x-zuri.x,z-zuri.z);zuri.sq.v-=4;}
function enter(){const t=stageOf();for(const k in POS)delete POS[k];HELD=null;FX.length=0;parts.length=0;ENTER=T;bubbleT=0;$('bubble').classList.remove('on');if(!t)return;const c=t.cam;if(t.swipe)ISLE=min(ISLE,S.projects.length);
  for(const[k,v]of[['tx',t.swipe?isl(ISLE):0],['ty',c.ty],['tz',c.tz],['dist',c.dist],['pitch',c.pitch],['yaw',0],['zoom',1]]){cam[k].x=cam[k].t=v;cam[k].v=0;}
  scenery(t);groundOf(t);env=envFor(t);[zuri.x,zuri.z]=t.zuri;if(t.swipe)zuri.x+=isl(ISLE);zuri.y=t.ground.h(zuri.x,zuri.z);if(t.swipe)zuri.y=.13;if(t.zy)zuri.y=t.zy;zuri.hop=null;zuri.face=0;zuri.yaw=0;zuri.wave=1.4;zuri.mood=S.ai?'open':'sleep';zuri.prop=t.prop||null;
  if(!REDUCED){cam.dist.x=c.dist*1.25;cam.yaw.x=-.2;cam.pitch.x=c.pitch+.1;}cam.shift.x=shiftFor();}

/* ---------- touch: tap, pick up, look around, pinch, swipe ---------- */
const PT=new Map();let grab=null;
const local=e=>{const r=stage.getBoundingClientRect();return [e.clientX-r.left,e.clientY-r.top];};
const rayAt=(x,y)=>{const th=Math.tan(cam.fov.x/2),nx=(x/stage.clientWidth*2-1)*th*cv.width/cv.height,ny=(1-y/stage.clientHeight*2-cam.shift.x)*th;return norm(add(add(cam.f,cam.r,nx),cam.u,ny));};
const px=(p,x,y)=>{const s=project(p);return s?hyp(s[0]-x,s[1]-y):999;};
pageEl.addEventListener('pointerdown',e=>{if(!e.target.classList.contains('win')||e.button>0)return;const[x,y]=local(e);PT.set(e.pointerId,[x,y]);try{e.target.setPointerCapture(e.pointerId);}catch(_){}
  if(PT.size===2){HELD=null;const[a,b]=[...PT.values()];grab={pinch:hyp(a[0]-b[0],a[1]-b[1]),z:cam.zoom.t};return;}
  const hit=thingsNow().map(t=>[px(add(POS[t.id]||t.home,[0,.25,0]),x,y),t]).filter(h=>h[0]<44).sort((a,b)=>a[0]-b[0])[0];
  grab={x,y,yaw:cam.yaw.t,moved:false};if(hit){HELD={id:hit[1].id,thing:hit[1],moved:false,at:null};}});
addEventListener('pointermove',e=>{if(!PT.has(e.pointerId)||!grab)return;const[x,y]=local(e);PT.set(e.pointerId,[x,y]);
  if(grab.pinch){if(PT.size<2)return;const[a,b]=[...PT.values()];cam.zoom.t=clamp(grab.z*grab.pinch/hyp(a[0]-b[0],a[1]-b[1]),.6,1.35);return;}
  if(hyp(x-grab.x,y-grab.y)>8)grab.moved=true;if(!grab.moved)return;
  if(HELD){if(!HELD.moved&&bubbleT)bubbleT=T;HELD.moved=true;const dir=rayAt(x,y),zs=stageOf().zones();let sw=0,sd=0;const pull=[...zs.map(z=>z.p),HELD.thing.home];for(const p of pull){const r=px(p,x,y),w=1/(r*r+500);sw+=w;sd+=w*dot(sub(p,cam.eye),dir);}HELD.at=add(cam.eye,dir,sd/sw-.35);HELD.at[1]=max(.15,HELD.at[1]-.1);
    near=zs.map(z=>[px(z.p,x,y)/z.r,z]).filter(q=>q[0]<1).sort((a,b)=>a[0]-b[0])[0]?.[1]||null;return;}
  cam.yaw.t=stageOf()?.swipe?clamp(-(x-grab.x)*.002,-.2,.2):clamp(grab.yaw-(x-grab.x)*.0045,-.7,.7);if(stageOf()?.swipe)cam.tx.t=isl(ISLE)-(x-grab.x)*.011;});
function letGo(e){if(!PT.has(e.pointerId))return;PT.delete(e.pointerId);const g=grab,[x,y]=local(e),h=HELD;if(PT.size){return;}grab=null;HELD=null;
  if(!g||g.pinch||e.type==='pointercancel')return;const t=stageOf();if(!t)return;ACTIVE='3d';
  if(h&&h.moved){const z=near;near=null;if(z){const from=[...(POS[h.id]||z.p)];delete POS[h.id];puff(z.p,20,{c:'#ffd45e',s:.16,up:1.6,spread:1,life:.9,k:2});chime();zuri.sprout.v+=6;zuri.mood='happy';setTimeout(()=>zuri.mood=S.ai?'open':'sleep',1200);z.on(h.id,from);}return;}
  if(h){if(h.thing.tap)DO[h.thing.tap[0]]?.(h.thing.tap[1]);return;}
  if(t.swipe){const dx=x-g.x;cam.yaw.t=0;if(abs(dx)>42)DO.isle(clamp(ISLE-Math.sign(dx),0,S.projects.length));else{cam.tx.t=isl(ISLE);if(!g.moved&&S.projects[ISLE])DO.go('project:'+S.projects[ISLE].id);}return;}
  if(g.moved)return;if(px([zuri.x,zuri.y+.45,zuri.z],x,y)<36){zuri.sq.v+=7;zuri.sprout.v+=6;zuri.wave=1.4;say(HINT[route]||'Need me? Tap Zuri below.');return;}
  if(t.inside){zuri.sq.v+=5;return;}const dir=rayAt(x,y);for(let s=2;s<60;s+=.08){const p=add(cam.eye,dir,s),gy=t.ground.h(p[0],p[2]);if(p[1]<=gy){if(abs(p[0])<3.4&&p[2]>-2.6&&p[2]<3)hopTo(p[0],p[2]);return;}}}
addEventListener('pointerup',letGo);addEventListener('pointercancel',letGo);
pageEl.addEventListener('wheel',e=>{if(e.target.classList.contains('win')){e.preventDefault();cam.zoom.t=clamp(cam.zoom.t+e.deltaY*.0012,.6,1.35);}},{passive:false});
const HINT={today:'Tap a building to go in.',projects:'Swipe to the next island.',project:'Lift a block onto the tower when it’s done.',tasks:'Drag a parcel over the bridge when it’s done.',meetings:'Each coach is a meeting.',prepare:'Put cards on the table to raise them.',check:'Drag it to Keep or Remove.',add:'Drop the letter in the machine.',inbox:'Drop each one in its pigeonhole.',people:'Tap someone.',decisions:'Confirm one and it glows.',zuri:'Your notes are up there.',week:'A flower for each thing finished.'};
