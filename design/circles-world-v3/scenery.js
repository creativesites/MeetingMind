'use strict';
/* Lush scenery. Anything that never changes is baked into a few big meshes, so a garden of
   thousands of petals and leaves costs about as much to draw as a handful of objects. */
let SWAY=0;
function bake(fn){
  const G=new Map(),prev=BAKE,fresh=()=>({P:[],N:[],C:[],S:[],X:[]});
  BAKE={add(m,model,col,o){
    if(m===LEAF||m===PETAL)o={...o,noCast:true};else if(m===SPH)m=LOD.ball;else if(m===CYL)m=LOD.rod;else if(m===BLOB)m=LOD.blob;
    const c=typeof col==='string'?hex(col):col,nm=nmat(model),sway=SWAY||o.wind?1:0;
    const key=[o.em||0,o.rim??.22,o.gloss||0,o.noCast?1:0,o.alpha??1,o.noRecv?1:0,sway].join();
    let g=G.get(key);if(!g)G.set(key,g={o:{em:o.em,rim:o.rim,gloss:o.gloss,noCast:o.noCast,alpha:o.alpha,noRecv:o.noRecv,wind:sway},parts:[fresh()]});
    const n=m.P.length/3;let t=g.parts[g.parts.length-1];if(t.P.length/3+n>65000)g.parts.push(t=fresh());
    const base=t.P.length/3;
    for(let i=0;i<n;i++){const x=m.P[i*3],y=m.P[i*3+1],z=m.P[i*3+2],a=m.N[i*3],b=m.N[i*3+1],d=m.N[i*3+2];
      const wy=model[1]*x+model[5]*y+model[9]*z+model[13];
      t.P.push(model[0]*x+model[4]*y+model[8]*z+model[12],wy,model[2]*x+model[6]*y+model[10]*z+model[14]);
      const nx=nm[0]*a+nm[3]*b+nm[6]*d,ny=nm[1]*a+nm[4]*b+nm[7]*d,nz=nm[2]*a+nm[5]*b+nm[8]*d,l=hyp(nx,ny,nz)||1;t.N.push(nx/l,ny/l,nz/l);
      if(m.C)t.C.push(c[0]*m.C[i*3],c[1]*m.C[i*3+1],c[2]*m.C[i*3+2]);else t.C.push(c[0],c[1],c[2]);
      t.S.push(SWAY?SWAY*max(0,wy):(m.S?m.S[i]:0));}
    for(const ix of m.X)t.X.push(base+ix);}};
  fn();BAKE=prev;
  const out=[];for(const g of G.values())for(const p of g.parts)if(p.P.length)out.push({mesh:mesh(p.P,p.N,p.X,p.C,p.S),o:g.o});return out;}
const stampMesh=(pr,model)=>{for(const g of pr)D(g.mesh,model,[1,1,1],g.o);};
const PROTO=new Map();
const proto=(key,fn)=>{let p=PROTO.get(key);if(!p){const s=seed,w=SWAY;SWAY=0;seed=hyp(key.length,key.charCodeAt(0))*97|0||3;p=bake(fn);seed=s;SWAY=w;PROTO.set(key,p);}return p;};
const swaying=(k,fn)=>{const w=SWAY;SWAY=k;fn();SWAY=w;};

/* ---------- shapes ---------- */
function normalsFor(P,X){const key=i=>[P[i*3],P[i*3+1],P[i*3+2]].map(v=>Math.round(v*500)).join(),acc=new Map(),N=[];
  for(let i=0;i<X.length;i+=3){const[a,b,c]=[X[i],X[i+1],X[i+2]].map(j=>[P[j*3],P[j*3+1],P[j*3+2]]),n=cross(sub(b,a),sub(c,a));for(const j of[X[i],X[i+1],X[i+2]]){const k=key(j),v=acc.get(k)||[0,0,0];acc.set(k,add(v,n));}}
  for(let i=0;i<P.length/3;i++)N.push(...norm(acc.get(key(i))||[0,1,0]));return N;}
/** A lumpy ball: reads as a bush or a clump of leaves instead of a smooth marble. */
function lumpy(rows,seg,amt){const P=[],X=[];for(let i=0;i<=rows;i++){const a=-PI/2+i/rows*PI;for(let j=0;j<=seg;j++){const b=j/seg*TAU,x=cos(a)*sin(b),y=sin(a),z=cos(a)*cos(b);
      const r=1+amt*sin(x*5+1)*sin(y*6+2)*sin(z*5+.5)*2+amt*.6*sin(x*11+y*7)*sin(z*10-y*3);P.push(x*r,y*r,z*r);}}
  for(let i=0;i<rows;i++)for(let j=0;j<seg;j++){const a=i*(seg+1)+j,b=a+seg+1;X.push(a,a+1,b,b,a+1,b+1);}return mesh(P,normalsFor(P,X),X);}
const BLOB=lumpy(12,18,.11),PEBBLE=lumpy(6,8,.12),PUFF=lumpy(10,14,.05),DOT=lumpy(3,5,0);
const LOD={ball:lumpy(6,10,0),rod:lathe([[0,0],[1,0],[1,0],[.8,1],[.8,1],[0,1]],6),blob:lumpy(7,11,.12)};
const LEAF=mesh([0,0,-1,.55,0,0,0,0,1,-.55,0,0],[0,1,0,0,1,0,0,1,0,0,1,0],[0,2,1,0,3,2]);
const PETAL=(()=>{const P=[0,0,0,.34,.03,.3,.46,.09,.68,.27,.15,.94,0,.17,1,-.27,.15,.94,-.46,.09,.68,-.34,.03,.3],X=[];for(let i=1;i<7;i++)X.push(0,i+1,i);return mesh(P,normalsFor(P,X),X);})();
/** A matrix whose "up" points along d. */
const aim=(x,y,z,d,roll=0,s=1,sy=s,sz=s)=>M(M(null,x,y,z,Math.acos(clamp(d[1],-1,1)),Math.atan2(d[0],d[2]),0),0,0,0,0,roll,0,s,sy,sz);
const pick=a=>a[Math.floor(rnd(0,a.length))%a.length];
const tint=(c,k)=>(typeof c==='string'?hex(c):c).map(v=>min(1,v*k));
const sphereDir=(up=0)=>{const y=rnd(-1+up,1),a=rnd(0,TAU),r=Math.sqrt(max(0,1-y*y));return [r*sin(a),y,r*cos(a)];};

/** Leafy mass: a few lumpy balls, then loose leaves over the surface. */
function canopy(x,y,z,r,cols,leaves=130,sy=.8,leafSize=.085){
  leaves=Math.round(leaves*.75);leafSize*=1.12;
  BALL2(x,y,z,r*.82,r*.82*sy,r*.82,tint(cols[0],.82));
  for(let i=0;i<(r<.3?3:6);i++){const d=sphereDir(.6),rr=r*rnd(.42,.6);BALL2(x+d[0]*r*.6,y+d[1]*r*.55*sy,z+d[2]*r*.6,rr,rr*sy,rr,tint(pick(cols),rnd(.92,1.1)));}
  for(let i=0;i<leaves;i++){const d=sphereDir(.45),k=rnd(.95,1.2);D(LEAF,aim(x+d[0]*r*k,y+d[1]*r*k*sy,z+d[2]*r*k,d,rnd(0,TAU),leafSize*rnd(.7,1.35)),tint(pick(cols),rnd(1,1.28)),{rim:.3});}}
const BALL2=(x,y,z,sx,sy,sz,c)=>D(BLOB,M(null,x,y,z,0,rnd(0,TAU),0,sx,sy,sz),c,{rim:.3});

/* ---------- trees (built once each, then stamped) ---------- */
const trunk=(a,b,r,c='#7a5238')=>rod(null,a,b,r,c,{rim:.2});
const TREES={
 oak(){trunk([0,0,0],[0,1.3,0],.2);trunk([0,1,0],[-.6,1.9,.1],.1);trunk([0,1.05,0],[.65,1.85,-.1],.1);for(const[x,z]of[[.25,.1],[-.22,.15],[0,-.25]])trunk([0,.25,0],[x,0,z],.07);
   swaying(.012,()=>{canopy(0,2.55,0,1,['#4f9a45','#5fae4c','#43863d'],190);canopy(-.85,2.05,.1,.62,['#4f9a45','#6ab852'],90);canopy(.85,2.15,-.05,.66,['#43863d','#5fae4c'],90);});},
 blossom(){trunk([0,0,0],[.1,1.2,0],.15,'#6b4436');trunk([.1,1,0],[-.55,1.9,.1],.08,'#6b4436');trunk([.1,1.1,0],[.7,1.95,-.1],.08,'#6b4436');
   swaying(.012,()=>{canopy(.1,2.45,0,.8,['#f6a9c8','#ffc4da','#ee8db5'],200);canopy(-.65,2.05,.1,.55,['#f6a9c8','#ffd5e5'],100);canopy(.8,2.1,-.1,.55,['#ee8db5','#ffc4da'],100);});},
 violet(){trunk([0,0,0],[0,1.3,0],.15,'#5d4033');trunk([0,1.2,0],[-.6,2,.1],.085,'#5d4033');trunk([0,1.2,0],[.65,2.1,-.1],.085,'#5d4033');
   swaying(.012,()=>{canopy(0,2.7,0,.85,['#a27ede','#bb96ee','#8a66cc'],190);canopy(-.75,2.25,.1,.6,['#a27ede','#c9aaf4'],100);canopy(.8,2.35,-.1,.62,['#8a66cc','#bb96ee'],100);});},
 fruit(){trunk([0,0,0],[0,1.2,0],.21,'#5d4033');swaying(.01,()=>{canopy(0,2,0,1,['#2f7a3f','#3c8c49','#276634'],180);canopy(-.75,1.65,.2,.62,['#2f7a3f','#4a9a52'],80);canopy(.75,1.7,0,.65,['#276634','#3c8c49'],80);});
   for(let i=0;i<16;i++){const d=sphereDir(.9);D(DOT,M(null,d[0]*1.08,1.9+d[1]*.75,abs(d[2])*1.05,0,0,0,.085,.11,.085),pick(['#ffa52e','#ffc23e']),{gloss:.6,em:.12});}},
 acacia(){trunk([0,0,0],[.1,1.2,0],.14);trunk([.1,1.2,0],[-.7,2.15,.1],.08);trunk([.1,1.2,0],[.8,2.35,-.1],.08);
   swaying(.008,()=>{canopy(-.8,2.3,.1,.8,['#6b9a3c','#80ac46'],110,.3);canopy(.85,2.55,-.1,.95,['#5e8a36','#74a242'],140,.28);canopy(.05,2.9,.2,.68,['#80ac46','#6b9a3c'],90,.3);});},
 baobab(){D(lathe([[.02,0],[.85,0],[.6,.4],[.66,1.4],[.55,2.3],[.28,2.9],[.02,3]],18),I(),'#b0917c',{rim:.3});
   for(const[a,b,c]of[[-1.15,3.3,.2],[1.2,3.45,-.1],[.2,3.95,-.6],[-.4,3.7,.7],[.65,3.3,.8]]){trunk([a*.2,2.5,c*.2],[a,b,c],.13,'#b0917c');swaying(.006,()=>canopy(a,b+.12,c,.42,['#74a242','#88b64e'],55,.6));}},
 palm(){let p=[0,0,0];for(let i=1;i<=6;i++){const q=[i*i*.026,i*.46,0];trunk(p,q,.15-i*.012,'#94704c');D(RING,M(null,p[0],p[1]+.05,0,PI/2,0,0,.17-i*.012,.17-i*.012,.5),'#7a5a3c');p=q;}
   swaying(.02,()=>{for(let i=0;i<9;i++){const a=i*TAU/9;let q=p;for(let k=1;k<=7;k++){const u=k/7,n=[p[0]+cos(a)*u*1.7,p[1]+sin(u*PI*.75)*.55-u*u*.45,p[2]+sin(a)*u*1.7];rod(null,q,n,.022,'#5d9a45');
       for(const s of[-1,1])D(LEAF,M(null,n[0],n[1],n[2],s*.35,-a+s*.85,0,.09*(1.3-u),.02,.3*(1.25-u*.7)),k%2?'#58a84e':'#6dba58',{rim:.4});q=n;}}});
   for(const a of[0,2,4])D(DOT,M(null,p[0]+cos(a)*.14,p[1]-.15,sin(a)*.14,0,0,0,.12,.14,.12),'#b5772f');}
};
function tree(kind,x,z,s=1,y=0){stampMesh(proto(kind,TREES[kind]),M(null,x,y,z,0,x*2.3+z,0,s));}

/* ---------- flowers and small things (bake these) ---------- */
const stem=(x,z,h,y=0,c='#4f9140')=>{rod(null,[x,y,z],[x,y+h,z],.022,c);for(let i=0;i<2;i++){const a=rnd(0,TAU);D(LEAF,aim(x+cos(a)*.1,y+h*rnd(.2,.55),z+sin(a)*.1,norm([cos(a)*.4,1,sin(a)*.4]),a+PI/2,.07,.07,.15),'#62a84a',{rim:.3});}};
function tulip(x,z,h,c,y=0){stem(x,z,h,y);for(let i=0;i<5;i++){const a=i/5*TAU;D(PETAL,M(M(null,x,y+h-.02,z,0,a,0),0,0,.03,-1.28,0,0,.17,.17,.19),tint(c,i%2?1:1.1),{rim:.45,em:.08});}BALL(null,x,y+h+.04,z,.055,.07,.055,tint(c,.85));}
function daisy(x,z,h,c,y=0){stem(x,z,h,y);const d=norm([rnd(-.2,.2),1,rnd(.25,.7)]),m=aim(x,y+h,z,d,rnd(0,1));for(let i=0;i<10;i++)D(PETAL,M(m,0,0,0,0,i/10*TAU,0,.085,.11,.17),c,{rim:.3,em:.12});D(DOT,M(m,0,.025,0,0,0,0,.065,.04,.065),'#f2b32c',{em:.2});}
function lavender(x,z,h,y=0){for(let k=0;k<3;k++){const a=rnd(0,TAU),tx=x+cos(a)*.09,tz=z+sin(a)*.09,th=h*rnd(.8,1.15);rod(null,[x,y,z],[tx,y+th,tz],.012,'#6b8f4a');for(let i=0;i<7;i++)D(DOT,M(null,tx+rnd(-.03,.03),y+th-i*.045,tz+rnd(-.03,.03),0,0,0,.038-i*.001,.045,.038),i%2?'#9a7ad8':'#b59ae8',{em:.12});}}
function sunflower(x,z,h,y=0){stem(x,z,h,y);const m=aim(x,y+h,z,norm([0,.35,1]));for(let i=0;i<14;i++)D(PETAL,M(m,0,0,0,0,i/14*TAU,0,.1,.12,.27),i%2?'#ffc61e':'#ffd84a',{em:.15});D(DOT,M(m,0,.03,0,0,0,0,.12,.06,.12),'#7a4a22');}
function bush(x,z,s,cols=['#4a9243','#5aa64c','#3d7c38'],y=0){canopy(x,y+s*.62,z,s,cols,Math.round(60*min(1.4,s*2)),.78,.07);}
function roses(x,z,s,c,y=0){bush(x,z,s,['#3f8340','#4f9a46'],y);for(let i=0;i<9;i++){const d=sphereDir(.8),px=x+d[0]*s*1.05,py=y+s*.62+d[1]*s*.85,pz=z+abs(d[2])*s*1.05;rose(px,py,pz,norm([d[0],d[1]+.3,abs(d[2])+.3]),c);}}
function rose(x,y,z,d,c){const m=aim(x,y,z,d);for(let i=0;i<5;i++)D(PETAL,M(M(m,0,0,0,0,i/5*TAU,0),0,0,0,-.35,0,0,.085,.085,.1),c,{rim:.4,em:.1});for(let i=0;i<4;i++)D(PETAL,M(M(m,0,.015,0,0,i/4*TAU+.6,0),0,0,0,-.95,0,0,.05,.05,.065),tint(c,1.18),{em:.14});D(DOT,M(m,0,.03,0,0,0,0,.028),tint(c,.75));}
const rock=(x,z,s,y=0,c='#b9b3a6')=>D(PEBBLE,M(null,x,y+s*.4,z,0,rnd(0,TAU),0,s,s*rnd(.55,.75),s*rnd(.7,1)),tint(c,rnd(.9,1.08)),{rim:.3});
function mushroom(x,z,s,y=0){rod(null,[x,y,z],[x,y+s*.9,z],s*.25,'#f4ead8');D(PUFF,M(null,x,y+s,z,0,0,0,s*.7,s*.42,s*.7),'#e0533d',{gloss:.6});for(let i=0;i<5;i++){const a=i*1.3;D(DOT,M(null,x+cos(a)*s*.4,y+s*1.3,z+sin(a)*s*.4,0,0,0,s*.11,s*.06,s*.11),'#fff',{em:.3});}}
function bloom(kind,x,z,y=0){const h=rnd(.3,.55);if(kind==='tulip')tulip(x,z,h,pick(['#ff5d6c','#ff8a3c','#f7568f','#ffd23c']),y);else if(kind==='daisy')daisy(x,z,h*.85,pick(['#ffffff','#fff0f6','#ffd9ec']),y);else if(kind==='lavender')lavender(x,z,h*1.05,y);else if(kind==='blue')daisy(x,z,h*.75,pick(['#8fb4ff','#b7a0ff']),y);else daisy(x,z,h*.7,pick(['#ffcf3a','#ff9a5c']),y);}
/** A flower border inside an oval. */
function border(cx,cz,rx,rz,n,kinds){for(let i=0;i<n;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd()),x=cx+cos(a)*r*rx,z=cz+sin(a)*r*rz;swaying(.05,()=>bloom(kinds[i%kinds.length],x,z));}
  for(let i=0;i<n*.4;i++){const a=rnd(0,TAU),r=Math.sqrt(rnd());canopy(cx+cos(a)*r*rx,.06,cz+sin(a)*r*rz,rnd(.1,.18),['#4f9440','#68ac4c'],10,.6,.075);}}
function fence(x0,x1,z,c='#f7f1e2',h=.72){const n=Math.round(abs(x1-x0)/.24);for(let i=0;i<=n;i++){const x=lerp(x0,x1,i/n);D(BOX,M(null,x,h*.45,z,0,0,0,.055,h*.45,.03),c,{rim:.2});D(BEAK,M(null,x,h*.9,z,0,0,0,.075,.12,.05),c);}
  for(const y of[h*.28,h*.68])D(BOX,M(null,(x0+x1)/2,y,z-.035,0,0,0,abs(x1-x0)/2,.035,.02),c);}
function hedge(x0,x1,z,h){for(let x=x0;x<=x1;x+=h*.7)canopy(x,h*.55,z+rnd(-.12,.12),h*.62,['#3f7f3a','#4d9444','#356b32'],45,.95,.08);}
function path(pts,w=.42,c='#d9cbb0'){for(let i=1;i<pts.length;i++){const[ax,az]=pts[i-1],[bx,bz]=pts[i],n=Math.ceil(hyp(bx-ax,bz-az)/.42);
  for(let k=0;k<n;k++){const t=k/n,x=lerp(ax,bx,t)+rnd(-.07,.07),z=lerp(az,bz,t)+rnd(-.05,.05);D(PEBBLE,M(null,x,.012,z,0,rnd(0,TAU),0,w*rnd(.75,1),.04,rnd(.17,.24)),tint(c,rnd(.9,1.06)),{rim:.1,noCast:true});}}}

/* ---------- the far distance, meadow flecks and living things ---------- */
/** Soft layered hills with little woods on them. */
function hills(cols,woods=['#5d9a58','#4c8a50'],z0=-19){
  const row=(z,h,col,off)=>{for(let i=-3;i<=3;i++){const x=i*7.5+off+rnd(-1.5,1.5),rx=rnd(5,7.5),ry=h*rnd(.75,1.25);D(PUFF,M(null,x,-.6,z+rnd(-1,1),0,0,0,rx,ry,3.2),col,{rim:.25,noCast:true});
      for(let k=0;k<12;k++){const u=rnd(-.8,.8),v=Math.sqrt(1-u*u);D(DOT,M(null,x+u*rx,-.6+v*ry*.96,z+rnd(.4,1.6),0,0,0,rnd(.2,.42),rnd(.25,.55),.3),pick(woods),{rim:.4,noCast:true});}}};
  row(z0,2.6,cols[0],0);row(z0-7,4,cols[1],3.5);row(z0-15,5.6,cols[2],-2);}
function meadow(t,n,avoid){const h=t.ground.h,lv=t.water?t.water.level:-99;let k=0,tries=0;
  while(k<n&&tries++<n*5){const x=rnd(-7,7),z=rnd(-8,7),y=h(x,z),c=t.ground.c(x,z);if(y<lv+.05||c[1]<c[0]*.95||avoid?.(x,z))continue;k++;
    if(k%9===0){rock(x,z,rnd(.05,.11),y-.02);continue;}
    const col=pick(t.fleck||['#ffffff','#ffe15c','#ffb3d1','#c9b0ff']);swaying(.04,()=>{for(let i=0;i<3;i++){const px=x+rnd(-.16,.16),pz=z+rnd(-.16,.16),ph=rnd(.07,.16);rod(null,[px,y,pz],[px,y+ph,pz],.008,'#5a9a3c');for(let p=0;p<5;p++)D(PETAL,M(null,px,y+ph,pz,0,p/5*TAU,0,.035,.04,.055),col,{em:.2,noCast:true});D(DOT,M(null,px,y+ph+.01,pz,0,0,0,.018),'#f2a32c',{noCast:true});}});}}
const cloudProto=()=>proto('cloud',()=>{for(const[x,y,z,r]of[[0,0,0,1],[1.15,-.15,0,.72],[-1.1,-.2,0,.68],[.45,.5,-.1,.68],[-.5,.3,.2,.55],[2,-.35,0,.42]])D(PUFF,M(null,x,y,z,0,0,0,r,r*.72,r*.7),'#ffffff',{em:.72,rim:.6,noCast:true,noRecv:true});});
function clouds(){const col=mix3([1,1,1],mix3(env.hor,env.mid,.4),.25+env.night*.6);for(let i=0;i<5;i++){const x=((i*9.7+(REDUCED?0:T*.22)*(1+i%3*.3))%40+40)%40-20;for(const g of cloudProto())D(g.mesh,M(null,x,6.6+(i*37%5)*.9,-24-(i%3)*5,0,0,0,.7+(i%3)*.25),col,g.o);}}
function birds(){if(env.night>.6)return;for(let i=0;i<4;i++){const t=(REDUCED?0:T*.55)+i*.6,x=((t*1.6+i*1.3)%34)-17,y=6.4+sin(t+i)*.4+i*.25,z=-16-i,f=sin(T*7+i*2)*.5;for(const s of[-1,1])D(LEAF,M(null,x+s*.16,y+abs(f)*.1,z,0,0,s*f,.06,.02,.2),'#4a4458',{rim:0,noCast:true});}}
function butterfly(cx,cy,cz,i,col){const t=REDUCED?i:T*(.55+i*.08)+i*2.1,x=cx+sin(t)*1.1+sin(t*2.3)*.3,y=cy+sin(t*3.1)*.22,z=cz+cos(t*.8)*.8,hd=Math.atan2(cos(t),-sin(t*.8)*.64),f=REDUCED?.5:abs(sin(T*11+i));
  const b=M(null,x,y,z,0,hd,0);BALL(b,0,0,0,.018,.018,.085,'#2a1f30',{noCast:true});for(const s of[-1,1]){const w=M(b,0,0,0,0,0,s*(f*1.15));D(PETAL,M(w,0,0,0,0,s*1.25,0,.14,.05,.17),col,{em:.35,rim:.3,noCast:true});D(PETAL,M(w,0,0,0,0,s*2.2,0,.1,.05,.12),tint(col,.85),{em:.3,noCast:true});}}

/* ---------- a place's name board ---------- */
function crest(x,z,title,line,o={}){const w=o.w||2.2,y=(o.y||0)+(o.lift??.8);
  for(const s of[-1,1]){rod(null,[x+s*w*.4,o.y||0,z-.08],[x+s*w*.4,y+.75,z-.08],.065,'#7a5230');BALL(null,x+s*w*.4,y+.8,z-.08,.09,.09,.09,'#d9a441',{gloss:.8});}
  D(BOX,M(null,x,y+.33,z-.05,0,0,0,w/2+.06,.46,.04),'#6d4526');
  picture(M(null,x,y+.33,z),'crest'+title+line+w,w,.82,(c,W,H)=>{const g=c.createLinearGradient(0,0,0,H);g.addColorStop(0,'#b57a45');g.addColorStop(1,'#95602f');c.fillStyle=g;c.fillRect(0,0,W,H);
    c.strokeStyle='rgba(70,40,15,.28)';c.lineWidth=2;for(let i=1;i<7;i++){c.beginPath();c.moveTo(0,i*H/7);for(let px=0;px<=W;px+=32)c.lineTo(px,i*H/7+Math.sin(px*.02+i*2)*4);c.stroke();}
    c.strokeStyle='#f7e2b0';c.lineWidth=5;c.strokeRect(12,12,W-24,H-24);c.shadowColor='rgba(50,25,5,.6)';c.shadowOffsetY=4;words(c,W,H,[[title,116,'#fff8e4'],[line,58,'#ffefc4']],'#fff');},{px:[640,Math.round(640*.82/w)]});
  for(let i=0;i<9;i++){const px=x-w*.48+i*w*.12;D(LEAF,M(null,px,y+.78+sin(i*2)*.03,z-.02,1.2,i*1.7,0,.08,.05,.13),i%2?'#5aa64c':'#77bd58');if(i%3===1){for(let p=0;p<5;p++)D(PETAL,M(M(null,px,y+.8,z+.03,PI/2,0,0),0,0,0,0,p/5*TAU,0,.05,.05,.085),['#ff8fb3','#ffd23c','#ff6f61'][i%3===1?(i/3|0)%3:0],{em:.25});BALL(null,px,y+.8,z+.06,.028,.028,.02,'#fff2a8',{em:.4});}}}
