'use strict';
/* The island comes alive: whoever does something is seen doing it. A message flies from its sender to the big
   screen, a post becomes a lantern, a prayer sends a flame, a newcomer walks up from the jetty. It all follows
   what changes in the circle, so in the app it would run off the same live data the pages use. */
AT.live=[0,0];Z_AT.chat=[1.15,-.5];SPOTS.push('live');BUILD.live=()=>{};
Object.assign(VIEW.chat,{tx:0,ty:1.75,tz:-3.2,dist:13,pitch:.24,yaw:0});
Object.assign(VIEW.updates,{ty:2.45,dist:11,pitch:.3});

let spot=false,chatAt=null,upAt=0,whoAt=0,playing=0,playT=0,actor=null,popT=-9,fx=[],seen=null,ambT=0,ambN=0;
const SEATS=[[-1.45,.05,1.25],[-.8,-.95,.5],[0,-1.15,0],[.8,-.95,-.5],[1.45,.05,-1.25]];
const SCREEN=[0,2.95,-4.4];
const lastOf=a=>a[a.length-1];
const talk=c=>c.chat.filter(m=>!m.gone);
/* what a message says in a line of plain words, whatever its kind */
const said=m=>m.kind==='celebrate'?m.note||(CELEBRATE[m.what]?`Celebrating: ${CELEBRATE[m.what][0].toLowerCase()}`:'Celebrating'):m.text||m.poll?.q||m.chain?.about||({voice:'A voice note',photo:'A photo',video:'A video',file:'A file'})[m.kind]||'';
const msgAt=c=>{const l=talk(c);let i=l.findIndex(m=>m.id===chatAt);if(i<0)i=l.length-1;return[l[i],i,l.length];};
function seated(c){const l=c.members.filter(m=>m.n!=='You').slice(0,5),want=actor&&T-actor.t0<4?actor.who:msgAt(c)[0]?.who;
  if(want&&want!=='You'&&!l.some(m=>m.n===want)){const m=member(c,want);if(m)l[l.length-1]=m;}return l;}
function seatOf(c,n){if(n==='You')return[zuri.x,1,zuri.z];const i=seated(c).findIndex(m=>m.n===n),[dx,dz]=SEATS[i<0?2:i];return[AT.chat[0]+dx,1.05,AT.chat[1]+dz];}
/* a wrap for each person: always the same one, and never shared with someone in the same circle */
const WRAPS=['#2f8f6b','#d9a02c','#a3304f','#3d6fd0','#c95a2a','#7a5ac0','#1f8fa3','#d8658f'],WRAP=new Map();
const wrapCol=n=>{if(!WRAP.has(n)){const used=new Set();ST.circles.filter(c=>c.members.some(m=>m.n===n)).forEach(c=>c.members.forEach(m=>WRAP.has(m.n)&&used.add(WRAP.get(m.n))));const i=[...n].reduce((a,b)=>a+b.charCodeAt(0),0);for(let k=0;k<8;k++){const w=WRAPS[(i+k)%8];if(!used.has(w)||k===7){WRAP.set(n,w);break;}}}return WRAP.get(n);};

/* ---------- things that travel ---------- */
const fly=(kind,from,to,o={})=>{if(calm){o.land?.();return;}fx.push({kind,from,to,t0:T+(o.wait||0),dur:o.dur||1.1,lift:o.lift??1.6,...o});};
function at(f,k){return[lerp(f.from[0],f.to[0],k),lerp(f.from[1],f.to[1],k)+sin(k*PI)*f.lift,lerp(f.from[2],f.to[2],k)];}
function drawFx(c){for(const f of fx){const k=clamp((T-f.t0)/f.dur,0,1);if(T<f.t0)continue;const p=at(f,k),m=M(null,...p,0,0,sin(k*9)*.25);
  if(f.kind==='letter'){D(BOX,M(m,0,0,0,0,0,0,.26,.17,.02),'#fffdf6',{em:.85,noCast:true});for(const s of[-1,1])D(BOX,M(m,s*.11,.04,.025,0,0,s*.55,.15,.012,.005),'#e0655f',{em:.6,noCast:true});D(DOT,M(m,0,-.02,.035,0,0,0,.05),'#e0655f',{em:1,noCast:true});}
  if(f.kind==='lantern'){D(PUFF,M(m,0,0,0,0,0,0,.2,.24,.2),f.col||'#ffd15c',{em:1,noCast:true});flame(p[0],p[1]-.1,p[2],.9,1);}
  if(f.kind==='flame')flame(p[0],p[1],p[2],1.5,2);
  if(f.kind==='book'){D(BOX,M(m,0,0,0,0,T*6,0,.17,.22,.05),'#3d6fd0',{gloss:.5,em:.3,noCast:true});D(BOX,M(m,0,0,.055,0,T*6,0,.13,.17,.008),'#fbf6ec',{em:.6,noCast:true});}
  if(f.kind==='walk')person(null,p[0],p[2],{s:.72,dress:f.who.dress,skin:f.who.skin,wrap:wrapCol(f.who.n),wave:k>.85,hop:abs(sin(k*PI*7))*.12,ry:Math.atan2(f.to[0]-f.from[0],f.to[2]-f.from[2])*(k<.85?1:0)});
  if(f.kind!=='walk'&&Math.random()<.6)puff(p,1,{spread:.25,up:.3,g:-.5,life:.7,c:'#ffe69a',s:.13,k:2});}}
function stepFx(){for(let i=fx.length-1;i>=0;i--){const f=fx[i];if(T>f.t0+f.dur+(f.stay||0)){fx.splice(i,1);f.land?.();}}}

/* ---------- someone does something ---------- */
function perform(c,who_,line,then){actor={who:who_,t0:T};if(who_==='You'){zuri.wave=1.4;zuri.sq.v+=7;}
  const p=seatOf(c,who_);if(line&&(focus==='home'||focus==='chat'&&UI.stack.length)&&!tour)say(who_==='You'?line:`${who_}: ${line}`,[p[0],p[1]+.75,p[2]],2.8);beep(430,.1);then?.(p);}
function gotMessage(c,m){const p=seatOf(c,m.who);perform(c,m.who,clip(said(m),36));
  fly('letter',[p[0],p[1]+.3,p[2]],SCREEN,{wait:.45,dur:1.05,land:()=>{if(here!==c.id)return;chatAt=m.id;popT=T;burst(SCREEN);if(!UI.stack.length)paint();}});}
function gotPost(c,p){const n=p.anon?null:p.who,from=n?seatOf(c,n):[0,.5,.7];if(n)perform(c,n,'');upAt=0;
  fly('lantern',[from[0],from[1]+.4,from[2]],[AT.updates[0],2.4,AT.updates[1]+.4],{wait:.3,dur:1.5,lift:2.2,land:()=>{if(here!==c.id)return;burst([AT.updates[0],2.4,AT.updates[1]+.4]);if(!UI.stack.length)paint();}});}
function joined(c,m){const to=[AT.people[0],0,AT.people[1]-1.3];say(`Welcome, ${m.n}!`,[0,1.8,AT.people[1]],3);
  fly('walk',[0,0,7.2],to,{who:m,dur:2.6,lift:0,stay:1.5,land:()=>burst([0,1.4,AT.people[1]-1.3],'#8fd0ff')});}
function coming(c,n,e){const m=member(c,n);if(!m||n==='You')return;const to=[AT.gather[0]-.6,0,AT.gather[1]+1.4];
  fly('walk',[0,0,.6],to,{who:m,dur:2.2,lift:0,stay:1,land:()=>{burst([to[0],1.4,to[2]],'#7fce8f');}});toast(`${n} is coming to ${clip(e.title,24)}`);}
const snap=c=>({id:c.id,chat:new Set(c.chat.map(m=>m.id)),posts:new Set(c.posts.map(p=>p.id)),members:new Set(c.members.map(m=>m.n)),going:new Set(c.events.flatMap(e=>e.going.map(n=>e.id+n))),
  prayed:new Set(c.posts.filter(p=>p.prayed).map(p=>p.id)),kept:new Set(c.posts.filter(p=>p.share?.kept).map(p=>p.id))});
function watch(){if(scene!=='circle'){seen=null;return;}const c=me_();if(!seen||seen.id!==c.id){seen=snap(c);fx=[];actor=null;chatAt=null;playing=0;upAt=whoAt=0;ambT=T+6;ambN=0;return;}
  for(const m of c.chat)if(!seen.chat.has(m.id))gotMessage(c,m);
  for(const p of c.posts)if(!seen.posts.has(p.id))gotPost(c,p);
  for(const m of c.members)if(!seen.members.has(m.n))joined(c,m);
  for(const e of c.events)for(const n of e.going)if(!seen.going.has(e.id+n))coming(c,n,e);
  for(const p of c.posts){const i=careList(c).findIndex(q=>q.id===p.id);
    if(p.prayed&&!seen.prayed.has(p.id))fly('flame',[zuri.x,1.3,zuri.z],i<0?[AT.care[0],1,AT.care[1]]:careAt(c,i,careList(c).length),{dur:1,land:()=>{const a=!p.anon&&member(c,p.who);if(a)say(`${p.who} will know you’re praying.`,[AT.care[0],2,AT.care[1]],2.6);}});
    if(p.share?.kept&&!seen.kept.has(p.id))fly('book',[AT.shared[0],1.4,AT.shared[1]],[zuri.x,1,zuri.z],{dur:1});}
  seen=snap(c);}

/* sample company, so the island is never still in this preview */
const SAMPLE={faith:[['Grace','Bring a chair if you can, we’re full!'],['David','Praising God with you all.'],['Ruth','Mum is home and resting. Thank you.'],['Musa','Running ten minutes late.']],
  learning:[['Amara','Room moved to B12.'],['Tom','Anyone cracked question 4?'],['Noor','Slides are up now.'],['Lin','Got it at last!']],
  work:[['Priya','Client moved to 10:30.'],['Jon','Logo files just landed!'],['Chipo','Draft is ready for eyes.'],['Priya','Nice one, team.']],
  general:[['Mum','Bring the ladder on Sunday, please.'],['Tari','Can someone drop me in town?'],['Dad','Found the ladder. It was in the car.'],['Mum','Lunch at one, don’t be late.']]};
function company(){const c=me_();if(calm||tour||playing||ambN>=4||T<ambT||UI.stack.some(s=>s.name!=='chat')||!['chat','home'].includes(focus))return;
  const[n,text]=SAMPLE[c.space][ambN%4];ambN++;ambT=T+(focus==='chat'?11:22);if(!member(c,n))return;
  c.chat.push({id:uid(),who:n,text,kind:'text',ago:'now',reactions:{}});if(focus!=='chat'){c.unreadChat++;toast(`${n} sent a message`);}save();if(UI.stack.length)repaint();else paint();}

/* ---------- the campfire, the porch table, the study table: people who move ---------- */
DRAW.chat=(c,S)=>{const[x,z]=AT.chat;
  if(c.space==='faith')for(let k=0;k<3;k++){const f=1+sin(T*9+k*2)*.16;D(BEAK,M(null,x+(k-1)*.12,.08,z,0,0,sin(T*7+k)*.12,.18,.65*f,.18),['#ff8a3c','#ffc23e','#ff6a3c'][k],{em:1,noCast:true});}
  const shown=msgAt(c)[0]?.who;
  seated(c).forEach((m,i)=>{const[dx,dz,ry]=SEATS[i],acting=actor?.who===m.n&&T-actor.t0<3,a=acting?min(1,(T-actor.t0)*4)*min(1,(3-(T-actor.t0))*2):0,sel=focus==='chat'&&shown===m.n;
    const px=x+dx,pz=z+dz,y=-.08+a*.3+(acting?abs(sin((T-actor.t0)*9))*.1*a:0);
    person(null,px,pz,{s:.7+a*.12,ry:ry*(1-a*.8),dress:m.dress,skin:m.skin,wrap:wrapCol(m.n),y,wave:acting||S.typing===m.n});
    if(acting){D(BOX,M(null,px-.22,y+.62,pz+.3,-.3,0,0,.085,.13,.015),'#2a2a3a');D(BOX,M(null,px-.22,y+.62,pz+.318,-.3,0,0,.068,.11,.004),'#bfe6ff',{em:1,noCast:true});}
    if(S.typing===m.n)for(let k=0;k<3;k++)D(DOT,M(null,px-.16+k*.16,1.5+abs(sin(T*6-k))*.09,pz,0,0,0,.05),'#fffdf6',{em:1,noCast:true});
    if(sel||acting)D(RING,M(null,px,.05,pz,PI/2,0,0,.42+sin(T*4)*.03,.42,.6),'#ffd15c',{em:1,noCast:true});
    if(focus==='chat')board(null,px,y+1.2+(i%2)*.16,pz+.1,.62,.22,[[m.n,128]],{bg:sel?'#ffd15c':'#fffdf6'});});
  const chain=lastOf(c.chat.filter(m=>m.kind==='chain'));
  if(chain)for(let h=0;h<24;h++){const a=h/24*TAU-PI/2,px=x+cos(a)*.78,pz=z+sin(a)*.68;D(CYL,M(null,px,0,pz,0,0,0,.035,.12,.035),'#f7efdc');if(chain.chain.slots[h])flame(px,.12,pz,.55,h);}};

/* ---------- painted panels with a face on them ---------- */
function rr(x,a,b,w,h,r){x.beginPath();x.moveTo(a+r,b);x.arcTo(a+w,b,a+w,b+h,r);x.arcTo(a+w,b+h,a,b+h,r);x.arcTo(a,b+h,a,b,r);x.arcTo(a,b,a+w,b,r);x.closePath();}
function portrait(x,c,n,cx,cy,r){const m=member(c,n),dot_2=(a,b,s,col)=>{x.fillStyle=col;x.beginPath();x.arc(a,b,s,0,7);x.fill();};
  dot_2(cx,cy,r,'#fff3d6');x.save();x.beginPath();x.arc(cx,cy,r-6,0,7);x.clip();
  if(!m){x.fillStyle='#6a6256';x.font=`700 ${r}px Outfit,sans-serif`;x.textAlign='center';x.fillText('?',cx,cy+r*.35);x.restore();return;}
  if(n==='You'){dot_2(cx,cy+r*.18,r*.7,'#8f91f4');for(const s of[-1,1]){dot_2(cx+s*r*.24,cy+r*.1,r*.09,'#17142e');dot_2(cx+s*r*.46,cy+r*.32,r*.1,'#ee8fc4');}x.fillStyle='#6fc481';x.beginPath();x.ellipse(cx+r*.14,cy-r*.56,r*.2,r*.1,-.6,0,7);x.fill();}
  else{dot_2(cx,cy+r*1.05,r*.72,m.dress);dot_2(cx,cy+r*.02,r*.48,m.skin);x.fillStyle=wrapCol(n);x.beginPath();x.arc(cx,cy-r*.12,r*.52,PI,TAU);x.fill();dot_2(cx+r*.22,cy-r*.6,r*.17,wrapCol(n));
    for(const s of[-1,1])dot_2(cx+s*r*.18,cy+r*.04,r*.065,'#1b1020');x.strokeStyle='#4a1f20';x.lineWidth=r*.05;x.lineCap='round';x.beginPath();x.arc(cx,cy+r*.16,r*.16,.25,PI-.25);x.stroke();}
  x.restore();}
function words2(x,text,w,h,max_,min_){let fs=max_,l;do{x.font=`600 ${fs}px Outfit,sans-serif`;l=wrap(x,text,w);fs-=4;}while(fs>min_&&l.length*(fs+4)*1.22>h);const lh=(fs+4)*1.22,n=Math.max(1,Math.floor(h/lh));if(l.length>n){l=l.slice(0,n);l[n-1]+='…';}return{l,lh,fs:fs+4};}
function paintMsg(c,m,i,n,phase){return(x,W,H)=>{const g=x.createLinearGradient(0,0,0,H);g.addColorStop(0,'#2b2f5e');g.addColorStop(1,'#1b1d3d');x.fillStyle=g;x.fillRect(0,0,W,H);
  x.textAlign='left';x.textBaseline='alphabetic';portrait(x,c,m.who,118,128,78);
  x.fillStyle='#fff';x.font='700 66px Outfit,sans-serif';x.fillText(m.who,224,122);x.fillStyle='#ffd98a';x.font='500 38px Outfit,sans-serif';
  x.fillText(`${m.day||'Today'} · ${m.ago}${m.reply?' · a reply':''}`,224,174);x.textAlign='right';x.fillStyle='rgba(255,255,255,.55)';x.fillText(`${i+1} of ${n}`,W-44,84);x.textAlign='left';
  const bx=44,by=232,bw=W-88,bh=H-by-96;
  if(m.kind==='poll'){const p=m.poll,tot=p.votes.reduce((a,b)=>a+b,0)||1;x.fillStyle='#fff';const q=words2(x,p.q,bw,100,54,34);x.fillText(q.l[0],bx,by+40);
    p.o.slice(0,3).forEach((o,j)=>{const y=by+70+j*62;x.fillStyle='rgba(255,255,255,.14)';rr(x,bx,y,bw,50,25);x.fill();x.fillStyle='#ffd15c';rr(x,bx,y,Math.max(50,bw*p.votes[j]/tot),50,25);x.globalAlpha=p.votes[j]?1:0;x.fill();x.globalAlpha=1;x.fillStyle=p.votes[j]?'#2a1f0e':'#fff';x.font='600 34px Outfit,sans-serif';x.fillText(`${o}  ·  ${p.votes[j]}`,bx+24,y+37);});}
  else{x.fillStyle=m.who==='You'?'#2f7d4a':'#fff';rr(x,bx,by,bw,bh,44);x.fill();x.beginPath();x.moveTo(100,by+4);x.lineTo(132,by-30);x.lineTo(168,by+4);x.fill();
    const ink=m.who==='You'?'#fff':'#201c16';x.fillStyle=ink;
    if(m.kind==='voice'){for(let k=0;k<30;k++){const hh=20+Math.abs(Math.sin(k*1.7+phase*1.3))*130;rr(x,bx+50+k*29,by+bh/2-hh/2,15,hh,7);x.fill();}}
    else if(m.kind==='chain'){const s=m.chain.slots;for(let h=0;h<24;h++){x.fillStyle=s[h]?'#f29a2e':'#e8e0d0';rr(x,bx+40+h*37,by+bh-70,28,44,10);x.fill();}x.fillStyle=ink;const t=words2(x,m.chain.about,bw-80,bh-100,60,34);t.l.forEach((l,j)=>x.fillText(l,bx+40,by+62+j*t.lh));}
    else{const text=m.kind==='celebrate'?`🎉 ${m.note||(CELEBRATE[m.what]?CELEBRATE[m.what][1]:'Celebrating')}`:m.text||({photo:'📷 Sent a photo',video:'🎬 Sent a video',file:'📄 Sent a file'}[m.kind]||'');
      const t=words2(x,text,bw-90,bh-50,84,40);t.l.forEach((l,j)=>x.fillText(l,bx+46,by+(bh-t.l.length*t.lh)/2+t.fs*.86+j*t.lh));}}
  const r=Object.entries(m.reactions).filter(([,v])=>v>0);x.font='600 40px Outfit,sans-serif';r.slice(0,5).forEach(([e,v],j)=>{const a=44+j*140;x.fillStyle='rgba(255,255,255,.16)';rr(x,a,H-80,124,60,30);x.fill();x.fillStyle='#fff';x.fillText(`${e} ${v}`,a+24,H-37);});};}
const prevScreen=DRAW.screen;
DRAW.screen=(c,S)=>{const pop=T-popT<.8?1+sin((T-popT)*14)*.09*(1-(T-popT)/.8):1;
  if(focus==='chat'&&!tour&&talk(c).length){const[m,i,n]=msgAt(c),phase=m.kind==='voice'&&!calm?Math.floor(T*4)%5:0;
    picture(M(null,0,2.95,-4.46),'msg'+JSON.stringify([c.id,m,i,n,phase]),4.5*pop,2.5*pop,paintMsg(c,m,i,n,phase),{px:[1024,569],em:.95});
    for(let k=0;k<11;k++){const on=pop>1.01||(Math.floor(T*3)+k)%3===0;D(DOT,M(null,-2.1+k*.42,4.5,-4.45,0,0,0,on?.08:.05),on?'#fff2b0':'#c7792e',{em:on?1:.4,noCast:true});}return;}
  prevScreen(c,S);};

/* ---------- a board above the tree, and a spotlight on a person ---------- */
const feedList=c=>[...c.posts].reverse();
function paintPost(c,p){return(x,W,H)=>{x.fillStyle='#fffaf0';x.fillRect(0,0,W,H);x.strokeStyle='#7a5230';x.lineWidth=16;x.strokeRect(8,8,W-16,H-16);x.textAlign='left';x.textBaseline='alphabetic';
  portrait(x,c,p.anon?'':p.who,104,108,62);x.fillStyle='#2a1f0e';x.font='700 52px Outfit,sans-serif';x.fillText(p.anon?'Someone':p.who,190,102);x.fillStyle='#8a5a12';x.font='600 34px Outfit,sans-serif';x.fillText(`${TYPES[p.type][0]} · ${p.ago}`,190,148);
  x.fillStyle='#2a1f0e';const t=words2(x,p.body||p.share?.title||'',W-100,H-270,66,34);t.l.forEach((l,j)=>x.fillText(l,50,205+t.fs*.8+j*t.lh));
  x.fillStyle='#6a6256';x.font='600 34px Outfit,sans-serif';x.fillText([reactions(p),p.comments.length?plural(p.comments.length,'reply','replies'):''].filter(Boolean).join('    '),50,H-36);};}
const arcPos=(c,i)=>{const n=Math.min(7,c.members.length-1),k=n>1?i/(n-1):.5,a=lerp(PI*.86,PI*.14,k);return[AT.people[0]+cos(a)*2.3,AT.people[1]-.35+sin(a)*.8-.1];};
const others=c=>c.members.filter(m=>m.n!=='You').slice(0,7);
DRAW.live=(c,S)=>{drawFx(c);
  if(focus==='updates'&&!UI.stack.length&&c.posts.length){const l=feedList(c),p=l[upAt%l.length],y=3.95+sin(T*1.4)*.04,[x,z]=AT.updates;
    picture(M(null,x+.15,y,z+1.1,0,.55,0),'post'+JSON.stringify([c.id,p.id,p.body,p.reactions,p.comments.length]),2.9,1.75,paintPost(c,p),{px:[900,543],em:.9});
    const h=hung(c,S).find(h=>h.p.id===p.id);if(h){D(RING,M(null,...h.at,0,.55,0,.3+sin(T*5)*.03,.3,.5),'#fff2b0',{em:1,noCast:true});}}
  if(focus==='people'&&!UI.stack.length&&others(c).length){const i=whoAt%others(c).length,m=others(c)[i],[px,pz]=arcPos(c,i);S.waved=m.n;
    D(RING,M(null,px,.06,pz,PI/2,0,0,.46+sin(T*4)*.04,.46,.6),'#ffd15c',{em:1,noCast:true});D(BEAK,M(null,px,1.95+abs(sin(T*3))*.12,pz,PI,0,0,.14,.26,.14),'#ffd15c',{em:.8,noCast:true});}};

/* ---------- the cards that drive it ---------- */
const prevCard=cardHtml;
cardHtml=function(){if(scene!=='circle'||tour)return prevCard();const c=me_();
  if(focus==='chat'&&talk(c).length){const[m,i,n]=msgAt(c),mine=m.who==='You';
    return card(`${mine?'You':esc(m.who)} <em>${i+1}/${n}</em>`,esc(clip(said(m),80)),
      `<span class="emo2">${space(c).emoji.slice(0,4).map(e=>`<button data-a="cheer" data-x="${m.id}:${e}" aria-label="React ${e}" aria-pressed="${m.mine===e}">${e}</button>`).join('')}</span>`,null,arrows('prevm','nextm'))
      +`<div class="pills">${cb('replyto','Reply',m.id,'gold')}${cb('replay',playing?'❚❚ Pause':'▶ Play')}${cb('open','All messages','chat')}</div>`;}
  if(focus==='updates'&&c.posts.length){const l=feedList(c),p=l[upAt%l.length];
    return card(`Updates <em>${upAt%l.length+1}/${l.length}</em>`,`<b>${p.anon?'Someone':esc(p.who)}</b> · ${TYPES[p.type][0]} · ${esc(p.ago)}. Read it on the board above the tree.`,
      (p.type==='prayer'&&!p.resolved?cb('pray',p.prayed?'Praying ✓':'I’m praying',p.id,'gold'):cb('quick',p.my==='celebrate'?'Sent ✓':'Celebrate',p.id+':celebrate','gold'))+cb('thread','Reply',p.id)+cb('compose','New','any'),['open','Open Updates','updates'],arrows('prevp','nextp'));}
  if(focus==='people'&&others(c).length){const m=others(c)[whoAt%others(c).length],k=c.posts.filter(p=>p.who===m.n&&!p.anon).length,waiting=isAdmin(c)&&c.requests[0];
    return card(esc(m.n),`${esc(m.title||m.role[0].toUpperCase()+m.role.slice(1))} · joined ${esc(m.joined)} · ${plural(k,'post')}${waiting?`<br><b>${esc(waiting)}</b> is waiting at the jetty.`:''}`,
      cb('wave2','👋 Wave',m.n,'gold')+cb('mention2','Message',m.n)+(waiting?cb('letin',`Let ${esc(waiting)} in`,waiting,'dark'):cb('invite','Invite')),['open','Everyone','people'],arrows('prevw','nextw'));}
  return prevCard();};
function showMsg(d){const c=me_(),l=talk(c),[,i]=msgAt(c),m=l[(i+d+l.length)%l.length];chatAt=m.id;popT=T;if(m.who!=='You')perform(c,m.who,'');else{actor={who:'You',t0:T};zuri.sq.v+=6;}beep(560,.08);}
function hearts(p,e){const s=project(p);if(s){lastTap=s;float(e,10);}}
Object.assign(ACT,{
  prevm(){playing=0;showMsg(-1);},nextm(){playing=0;showMsg(1);},
  replay(){playing=!playing;if(playing){const c=me_(),[,i,n]=msgAt(c);if(i===n-1)chatAt=talk(c)[0].id;showMsg(0);playT=T+2.6;}},
  cheer(x){const[id,e]=x.split(':'),c=me_(),m=c.chat.find(m=>m.id===id);ACT.mreact(x);if(m.mine===e){const p=seatOf(c,m.who);setTimeout(()=>hearts(p,e),60);if(m.who!=='You'){actor={who:m.who,t0:T};say('Aw, thank you!',[p[0],p[1]+.8,p[2]],2);}}},
  replyto(id){replyTo=id;editMsg=null;openPlace('chat');},
  prevp(){const n=me_().posts.length;upAt=(upAt+n-1)%n;beep(500,.08);},nextp(){upAt=(upAt+1)%me_().posts.length;beep(640,.08);},
  prevw(){const n=others(me_()).length;whoAt=(whoAt+n-1)%n;zuri.sq.v+=4;beep(500,.08);},nextw(){whoAt=(whoAt+1)%others(me_()).length;zuri.sq.v+=4;beep(640,.08);},
  wave2(n){const c=me_(),i=others(c).findIndex(m=>m.n===n),[px,pz]=arcPos(c,i);zuri.wave=2;hearts([px,1.4,pz],'👋');say(`${n} waves back!`,[px,1.9,pz],2.2);beep(700,.2);},
});
/* swipe the screen, the board or the line of people; tap a seated figure to hear their last message */
addEventListener('pointerup',e=>{if(tap.lx==null)return;const d=e.clientX-tap.lx;tap.lx=null;if(Math.abs(d)<50||UI.stack.length||scene!=='circle'||tour)return;
  const k={chat:spot?'m':'',updates:'p',people:'w'}[focus];if(k){ACT[(d<0?'next':'prev')+k]();paint();}});
addEventListener('pointerdown',e=>{if(!e.target.closest('button,#sheet,#screens'))tap.lx=e.clientX;});
const prevTap2=tap;
tap=function(x,y){if(!UI.stack.length&&scene==='circle'&&!tour){const c=me_(),near=(p,r)=>{const s=project(p);return s&&hyp(s[0]-x,s[1]-y)<r;};
    if(focus==='chat'){const a=project([-2.3,4.3,-4.45]),b=project([2.3,1.6,-4.45]);
      for(const m of seated(c)){const p=seatOf(c,m.n);if(near([p[0],.7,p[2]],30)){const last=lastOf(talk(c).filter(q=>q.who===m.n));playing=0;actor={who:m.n,t0:T};if(last){chatAt=last.id;popT=T;}else say(`${m.n} hasn’t said anything yet.`,[p[0],1.9,p[2]],2);paint();return;}}
      if(a&&b&&x>a[0]&&x<b[0]&&y>a[1]&&y<b[1]){chatAt=msgAt(c)[0]?.id;return ACT.open('chat');}}
    if(focus==='people'){const l=others(c);for(let i=0;i<l.length;i++){const[px,pz]=arcPos(c,i);if(near([px,.6,pz],28)){whoAt=i;paint();return;}}}}
  prevTap2(x,y);};
/* on the chat page the window stays on the table, so whoever speaks is seen */
const chatBind=SCREENS.chat.bind;
SCREENS.chat.bind=(node,a,s,fresh)=>{chatBind(node,a,s,fresh);if(fresh){cam.ty.t=1.1;cam.tz.t=AT.chat[1];cam.dist.t=9.4;cam.pitch.t=.52;}};

const liveUpdate=update;
update=function(dt){liveUpdate(dt);watch();stepFx();if(scene!=='circle')return;company();
  if(playing&&T>playT){const[,i,n]=msgAt(me_());if(focus!=='chat'||i>=n-1)playing=0;else{showMsg(1);playT=T+2.6;}if(!UI.stack.length)paint();}};
/* the window on a page keeps moving, as the island does */
loop=function(now){const dt=last===null?.016:min(.05,(now-last)/1000);last=now;if(!manual()){update(dt);if(!UI.stack.length||UI.top.name==='menu'||WIN()||now-UI.at<900)render();}requestAnimationFrame(loop);};
