'use strict';
/* v3: the far country behind each place, and the things that drift through its air. */
function mountains(z,cols,snow,n=7,h=6){for(let i=0;i<n;i++){const x=(i-(n-1)/2)*7.5+rnd(-2,2),H=h*rnd(.65,1.35),R=rnd(4.5,6.5),k=cols[i%cols.length],zz=z+rnd(-2,2);
  D(lathe([[R,0],[R*.72,H*.3],[R*.42,H*.62],[R*.18,H*.86],[.02,H]],14),M(null,x,-1,zz,0,i*1.3,0),k,{rim:.35,noCast:true});
  if(snow)D(lathe([[R*.2,H*.845],[R*.11,H*.94],[.02,H*1.012]],14),M(null,x,-1,zz,0,i*1.3,0),snow,{em:.25,rim:.5,noCast:true});}}
function cloudSea(cx,cz,r0,r1,n,y=-1.5){for(let i=0;i<n;i++){const a=i/n*TAU*3+i*.37,r=lerp(r0,r1,(i*.618)%1),x=cx+cos(a)*r,z=cz+sin(a)*r;if(z>5&&abs(x)<6)continue;
  D(PUFF,M(null,x,y+rnd(-.35,.25),z,0,a,0,rnd(1.6,3.2),rnd(.45,.8),rnd(1.4,2.6)),'#f4f0fa',{em:.3,rim:.35,noCast:true,noRecv:true});}}
function pine(x,z,s,y=0){rod(null,[x,y,z],[x,y+.5*s,z],.09*s,'#6e4a33');[[.62,.4,.8],[.5,.85,.7],[.36,1.28,.65]].forEach(([r,yy,h],i)=>D(BEAK,M(null,x,y+yy*s,z,0,i*.7,0,r*s,h*s,r*s),['#2f6b45','#3a7a4c','#468957'][i],{rim:.35}));}
function reeds(cx,cz,r,n,y=-.1){swaying(.09,()=>{for(let i=0;i<n;i++){const x=cx+rnd(-r,r),z=cz+rnd(-r*.3,r*.3),h=rnd(.35,.75);rod(null,[x,y,z],[x+rnd(-.08,.08),y+h,z],.014,'#7f9a4e');if(i%3===0)D(DOT,M(null,x,y+h,z,0,0,0,.03,.1,.03),'#8a5a36');}});}
/* what falls or floats here: petals, leaves, pollen, embers of the river's light */
let driftT=0;
function drift(dt,d){if(!d||REDUCED)return;driftT+=dt;while(driftT>1/d.rate){driftT-=1/d.rate;const x=cam.tx.x+rnd(-4,4),z=cam.tz.x+rnd(-3.5,2.5),up=d.rise;
  parts.push({p:[x,up?rnd(0,.6):rnd(2.6,4.6),z],v:[rnd(-.05,.3),up?rnd(.15,.45):rnd(-.55,-.25),rnd(-.1,.1)],g:0,life:rnd(4,7),age:0,c:hex(d.cols[(rnd()*d.cols.length)|0]),s:d.size*rnd(.7,1.3),k:d.k??1,sway:rnd(0,6)});}}
/* a burst of light or petals where a finger did something */
function burst(p,cols,n=26,o={}){if(REDUCED)return;const rnd=(a=0,b=1)=>a+Math.random()*(b-a);for(let i=0;i<n;i++){const a=rnd(0,TAU),v=rnd(.4,1.6)*(o.v||1);parts.push({p:[...p],v:[cos(a)*v,rnd(.6,2.6)*(o.up||1),sin(a)*v*.6],g:o.g??-3,life:rnd(.7,1.5),age:0,c:hex(cols[i%cols.length]),s:rnd(.06,.14),k:o.k??(i%3?2:1)});}}
