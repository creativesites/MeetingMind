'use strict';
/* v4: living screens. In every place one big surface stands in the world and holds what the app already knows:
   a verse, a passage, a person, a story, a sermon. You can read it from where you stand, swipe it round to the
   next page, tap a word or a button on it, or go in. It is drawn after the finishing pass, so it is always sharp.
   A page: {key, name, paint(c,W,H,hot), say (its words for a screen reader), acts() (the buttons below)}
   hot(x,y,w,h,tap) marks a part of the picture that answers a finger. */
for(const f of['600 40px Fraunces','500 40px Fraunces','600 40px Outfit','700 40px Outfit','600 40px Inter','500 40px Inter','700 40px Caveat','500 40px Lora','500 40px Playfair Display','700 40px Playfair Display'])document.fonts?.load(f).then(()=>{TEX.clear();},()=>{});
const SERIF='Fraunces,Georgia,serif',SANS='Outfit,Inter,sans-serif',PLAIN='Inter,system-ui,sans-serif';
const fr=n=>{const v=Math.sin(n*127.1+3.7)*43758.5453;return v-Math.floor(v);};

/* ---------- painting ---------- */
/** A painted country for a page to sit on: sky, light, ridges, trees, water, birds or stars. */
function vista(c,W,H,o){const n=o.n||1,g=c.createLinearGradient(0,0,0,H);o.sky.forEach((k,i)=>g.addColorStop(i/(o.sky.length-1),k));c.fillStyle=g;c.fillRect(0,0,W,H);
  if(o.stars)for(let i=0;i<120;i++){c.globalAlpha=.25+fr(i+n)*.7;c.fillStyle='#fff';c.beginPath();c.arc(fr(i*3+n)*W,fr(i*7+n)*H*.75,1+fr(i*5)*2.4,0,7);c.fill();}c.globalAlpha=1;
  if(o.sun){const[x,y,r,k]=o.sun,q=c.createRadialGradient(x*W,y*H,r*W*.2,x*W,y*H,r*W*4.4);q.addColorStop(0,k+'cc');q.addColorStop(.3,k+'44');q.addColorStop(1,k+'00');c.fillStyle=q;c.fillRect(0,0,W,H);c.fillStyle=o.disc||'#fffbe8';c.beginPath();c.arc(x*W,y*H,r*W,0,7);c.fill();}
  const base=o.base??.72;(o.ridges||[]).forEach((k,i,a)=>{const y0=H*(base+(1-base)*(i/a.length)*.95),amp=H*.055*(1+i*.12);c.beginPath();c.moveTo(0,H);const yy=x=>y0-Math.sin(x/W*(4+i*1.7)+n*2.1+i*2)*amp-Math.sin(x/W*(11+i*3)+i+n)*amp*.3;for(let x=0;x<=W;x+=8)c.lineTo(x,yy(x));c.lineTo(W,H);c.closePath();
    const q=c.createLinearGradient(0,y0-amp,0,y0+H*.22);q.addColorStop(0,k);q.addColorStop(1,o.haze||k);c.fillStyle=q;c.fill();
    if(o.trees&&i>0)for(let t=0;t<9;t++){const x=fr(t*9+i*31+n)*W,s=(9+fr(t+i)*13)*(1+i*.5),y=yy(x)+3;c.fillStyle=o.trees[(t+i)%o.trees.length];c.beginPath();if(o.pine){c.moveTo(x-s*.6,y);c.lineTo(x,y-s*2.4);c.lineTo(x+s*.6,y);}else{c.ellipse(x,y-s*.8,s*.95,s,0,0,7);}c.fill();}});
  if(o.water){const y=H*o.water;const q=c.createLinearGradient(0,y,0,H);q.addColorStop(0,o.wcol?.[0]||'#a9d8e6');q.addColorStop(1,o.wcol?.[1]||'#5fa6c4');c.fillStyle=q;c.fillRect(0,y,W,H-y);c.fillStyle='rgba(255,255,255,.45)';for(let i=0;i<26;i++){const t=fr(i+n*3);c.fillRect(fr(i*11)*W,y+t*(H-y),30+t*90,3);}}
  if(o.birds){c.strokeStyle=o.birds;c.lineWidth=5;c.lineCap='round';for(let i=0;i<4;i++){const x=W*(.1+fr(i+n)*.2)+i*34,y=H*(.1+fr(i*3+n)*.1);c.beginPath();c.moveTo(x-18,y-8);c.quadraticCurveTo(x-6,y-14,x,y);c.quadraticCurveTo(x+6,y-14,x+18,y-8);c.stroke();}}}
/** Words set in lines, sized down until they fit. `marks` turns some words into things to tap. */
function set(c,text,x,y,w,h,o={}){let size=o.size||58,min_=o.min||34,lines,lh;const toks=text.split(' ');
  for(;;size-=2){c.font=`${o.wt||500} ${size}px ${o.face||SERIF}`;lh=size*(o.lh||1.36);lines=[[]];let lw=0;const sp=c.measureText(' ').width;for(const t of toks){const tw=c.measureText(t).width;if(lw&&lw+tw>w){lines.push([]);lw=0;}lines[lines.length-1].push([t,lw,tw]);lw+=tw+sp;}if(lines.length*lh<=h||size<=min_)break;}
  let yy=o.mid?y+max(0,(h-lines.length*lh)/2):y,k=0;c.textBaseline='alphabetic';c.textAlign='left';
  for(const L_ of lines){const last=L_[L_.length-1],off=o.center?(w-last[1]-last[2])/2:0;for(const[t,tx,tw]of L_){const px=x+off+tx,by=yy+lh*.74,m=o.marks?.(t,k++);if(m){if(m.bg){c.fillStyle=m.bg;c.beginPath();c.roundRect(px-8,by-size*.86,tw+16,size*1.16,12);c.fill();}
        if(m.line){c.strokeStyle=m.line;c.lineWidth=5;c.lineCap='round';c.setLineDash([1,12]);c.beginPath();c.moveTo(px+3,by+size*.24);c.lineTo(px+tw-3,by+size*.24);c.stroke();c.setLineDash([]);}
        c.fillStyle=m.ink||o.ink;if(m.tap)o.hot?.(px-10,by-size,tw+20,size*1.45,m.tap,m.pop&&[px+tw/2,by-size*.4]);}else c.fillStyle=o.ink;if(!m?.hide)c.fillText(t,px,by);}yy+=lh;}
  return yy;}
const line_=(c,t,x,y,o={})=>{let s=o.size||38;c.font=`${o.wt||600} ${s}px ${o.face||PLAIN}`;const m=c.measureText(t).width,w=o.w||9999;if(m>w){s=s*w/m;c.font=`${o.wt||600} ${s}px ${o.face||PLAIN}`;}c.textAlign=o.al||'left';c.textBaseline='alphabetic';c.fillStyle=o.ink;c.fillText(t,x,y);return c.measureText(t).width;};
/** A button painted on the surface. */
function pill(c,t,x,y,o={}){const s=o.size||42,h=o.h||104;c.font=`600 ${s}px ${PLAIN}`;const w=o.w||c.measureText(t).width+84,x0=o.al==='center'?x-w/2:o.al==='right'?x-w:x;c.shadowColor='rgba(30,16,50,.35)';c.shadowBlur=16;c.shadowOffsetY=6;c.fillStyle=o.bg||'#ffd15c';c.beginPath();c.roundRect(x0,y,w,h,h/2);c.fill();c.shadowColor='transparent';c.fillStyle=o.ink||'#2a1f0e';c.textAlign='center';c.textBaseline='middle';c.fillText(t,x0+w/2,y+h/2+2);o.hot?.(x0-8,y-10,w+16,h+20,o.tap);return w;}
const dotsRow=(c,W,y,n,at,ink)=>{if(n<2)return;for(let i=0;i<n;i++){c.globalAlpha=i===at?1:.35;c.fillStyle=ink;c.beginPath();c.roundRect(W/2+(i-(n-1)/2)*34-(i===at?14:7),y,i===at?28:14,12,6);c.fill();}c.globalAlpha=1;};

/* ---------- the surface ---------- */
const HOT=new Map();let LATE=[];
const LS={turn:{k:0,dir:1,on:false,from:0},drag:0,pop:null,poke:spring(0,220,13),
  pages(id=here){const t=PLACES[id];if(!t?.screen)return[];return t.screen.pages(t.S);},
  at(id=here){const S=PLACES[id].S,n=this.pages(id).length;S.pg=clamp(S.pg||0,0,max(0,n-1));return S.pg;},
  page(){return this.pages()[this.at()];},
  go(d){const S=PLACES[here].S,n=this.pages().length;if(n<2)return;this.pop=null;this.turn={k:abs(this.drag),dir:d,on:true,from:this.at(),to:(this.at()+d+n)%n,done:false};this.drag=0;beep(392+this.turn.to*70,.25,.05,0,'triangle');beep(784,.12,.02,.12);},
  open(i){const S=PLACES[here].S;if(this.at()===i)return;this.turn={k:0,dir:i>this.at()?1:-1,on:true,from:this.at(),to:i,done:false};this.pop=null;beep(440+i*60,.25,.05,0,'triangle');},
  tick(dt){const t=this.turn;this.poke.step(dt);if(t.on){t.k+=dt/(REDUCED?.01:.62);if(!t.done&&t.k>=.5){t.done=true;PLACES[here].S.pg=t.to;PLACES[here].screen.turned?.(t.to);paint();}if(t.k>=1){t.on=false;t.k=0;}}
    if(this.pop&&T-this.pop.t>6)this.pop=null;},
  angle(){const t=this.turn;if(t.on){const k=ease(clamp(t.k,0,1));return(k<.5?k:k-1)*PI*-t.dir;}return this.drag*PI*.5;},
  model(){const s=PLACES[here].screen,b=s.sway?s.sway():[0,0,0];return M(M(null,s.p[0]+b[0],s.p[1]+b[1],s.p[2],s.rx||0,0,b[2]),0,0,0,this.poke.x*.05,this.angle(),0);},
  /** The turning leaf: a backing in the place's own material, then the page on it. */
  draw(){const t=PLACES[here],s=t.screen;if(!s||pass==='glass')return;const m=this.m=this.model();s.back(m,s);if(pass!=='main')return;const p=this.page();if(!p)return;const W=1024,H=Math.round(1024*s.h/s.w),n=this.pages().length,at=this.at();
    const key='LS|'+here+'|'+p.key+'|'+n;this.key=key;LATE.push({model:M(m,0,0,s.dz||.05,0,0,0,s.w/2,s.h/2,1),key,px:[W,H],em:s.em??.86,paint:(c,W,H)=>{const hs=[];HOT.set(key,hs);c.save();const r=s.round??26;c.beginPath();if(s.shape)s.shape(c,W,H);else c.roundRect(0,0,W,H,r);c.clip();p.paint(c,W,H,(x,y,w,h,tap,pop)=>tap&&hs.push({x,y,w,h,tap,pop}));if(n>1)dotsRow(c,W,H-34,n,at,p.dots||'#2a2440');c.restore();}});
    if(this.pop){const q=this.pop,k=REDUCED?1:min(1.06,(T-q.t)*5),kk=k>1?1:k,x=(q.x/W-.5)*s.w,y=(.5-q.y/H)*s.h,pw=2.5,ph=1.18,cx=clamp(x,-s.w/2+pw/2-.2,s.w/2-pw/2+.2);LATE.push({model:M(m,cx,y+ph*.5+.34,.5,0,0,(1-kk)*.2,pw/2*kk,ph/2*kk,1),key:'pop|'+q.w[0],px:[640,302],em:.95,paint:(c,W,H)=>{c.fillStyle='#2a2147';c.beginPath();c.roundRect(4,4,W-8,H-8,40);c.fill();c.strokeStyle='#ffd15c';c.lineWidth=6;c.stroke();line_(c,q.w[1],W/2,112,{size:78,wt:600,face:'Georgia,serif',ink:'#ffe7a8',al:'center',w:W-60});line_(c,q.w[2],W/2,172,{size:38,wt:500,ink:'#cfc6f2',al:'center',w:W-60});line_(c,'“'+q.w[3]+'”',W/2,244,{size:46,wt:600,face:SERIF,ink:'#fff',al:'center',w:W-60});}});}},
  /** Where on the page a finger is: [x,y] in the page's own pixels, or null. */
  uv(x,y){const t=PLACES[here];if(!t?.screen||!this.m||scene!=='town')return null;const s=t.screen,m=this.m,d=ray(x,y),o=[m[12],m[13],m[14]],n=[m[8],m[9],m[10]],k=dot(n,sub(o,cam.eye))/dot(n,d);if(!(k>0))return null;const p=sub(add(cam.eye,d,k),o),u=dot(p,[m[0],m[1],m[2]])/s.w+.5,v=.5-dot(p,[m[4],m[5],m[6]])/s.h;return u<0||u>1||v<0||v>1?null:[u*1024,v*1024*s.h/s.w];},
  tap(x,y){const q=this.uv(x,y);if(!q||this.turn.on)return false;this.poke.v+=5;const hs=HOT.get(this.key)||[];let b=null,bd=26;for(const h of hs){const dx=max(h.x-q[0],0,q[0]-h.x-h.w),dy=max(h.y-q[1],0,q[1]-h.y-h.h),d=hyp(dx,dy);if(d<bd){bd=d;b=h;}}
    if(b){beep(660,.14);b.tap(b.pop);return true;}this.pop=null;const p=this.page();if(p.enter){beep(587,.2);p.enter();}else beep(330,.1);return true;},
  word(w,at){this.pop={w,x:at[0],y:at[1],t:T};beep(587,.35,.05,0,'triangle');beep(880,.3,.03,.09);const s=PLACES[here].screen;burst([s.p[0]+(at[0]/1024-.5)*s.w,s.p[1],s.p[2]+.6],['#ffd15c','#fff1c0'],10,{v:.5,up:.5,g:-1});},
  flushLate(fogR){if(!LATE.length)return;gl.enable(gl.DEPTH_TEST);gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);gl.useProgram(SIGN.p);const q=SIGN.u;bind(PLANE);gl.uniformMatrix4fv(q.uVP,false,cam.vp);gl.uniform3fv(q.uEye,cam.eye);gl.uniform3fv(q.uFog,env.hor);gl.uniform2f(q.uFogR,fogR[0]+20,fogR[1]+30);gl.uniform1i(q.uTex,1);const lit=mix3([1.02,1,.97],[.62,.66,.92],env.night);
    for(const s of LATE){const tx=tex(s.key,s.px[0],s.px[1],s.paint);gl.activeTexture(gl.TEXTURE1);gl.bindTexture(gl.TEXTURE_2D,tx);gl.uniformMatrix4fv(q.uM,false,s.model);gl.uniform3fv(q.uLight,mix3(lit,[1,1,1],s.em));gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);}gl.activeTexture(gl.TEXTURE0);LATE=[];}};
