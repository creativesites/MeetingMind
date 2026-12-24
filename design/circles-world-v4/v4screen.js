'use strict';
/* v4, the big screen. It plays channels: the live conversation, what is new, the next gathering, a poll, the
   prayer chain, the team's progress. Whatever is on it can be touched. Everything shown is already in the circle. */
coming=function(c,n,e){if(n!=='You'){toast(`${n} is coming to ${clip(e.title,24)}`);burst([AT.gather[0]-.4,1.4,AT.gather[1]+1.2],'#7fce8f');}};

/* ---------- faces: the same person in the world, on the screen and on a page ---------- */
const whoIs=(c,n)=>member(c,n)||(PEOPLE[n]?{n,dress:PEOPLE[n][0],skin:PEOPLE[n][1]}:null);
portrait=function(x,c,n,cx,cy,r){const m=whoIs(c,n),dot2=(a,b,s,col,sy)=>{x.fillStyle=col;x.beginPath();x.ellipse(a,b,s,sy||s,0,0,7);x.fill();};x.save();x.beginPath();x.arc(cx,cy,r,0,7);x.clip();
  const g=x.createLinearGradient(0,cy-r,0,cy+r);
  if(!m){g.addColorStop(0,'#8a86a8');g.addColorStop(1,'#5c587c');x.fillStyle=g;x.fillRect(cx-r,cy-r,2*r,2*r);dot2(cx,cy+r*1.05,r*.72,'#3f3b5c');dot2(cx,cy+r*.02,r*.46,'#4a4668');x.restore();return;}
  if(n==='You'){g.addColorStop(0,'#fff0b8');g.addColorStop(1,'#ffcf66');x.fillStyle=g;x.fillRect(cx-r,cy-r,2*r,2*r);dot2(cx,cy+r*.24,r*.7,'#8f91f4',r*.68);dot2(cx-r*.22,cy-r*.08,r*.2,'rgba(255,255,255,.35)',r*.13);
    for(const s of[-1,1]){dot2(cx+s*r*.24,cy+r*.16,r*.09,'#17142e',r*.12);dot2(cx+s*r*.24+r*.03,cy+r*.11,r*.03,'#fff');dot2(cx+s*r*.45,cy+r*.36,r*.1,'#ee8fc4',r*.06);}
    x.strokeStyle='#17142e';x.lineWidth=r*.05;x.lineCap='round';x.beginPath();x.arc(cx,cy+r*.27,r*.09,.3,PI-.3);x.stroke();x.fillStyle='#6fc481';for(const s of[-1,1]){x.beginPath();x.ellipse(cx+s*r*.17,cy-r*.56,r*.2,r*.1,s*-.5,0,7);x.fill();}x.restore();return;}
  const mix=(a,b,k)=>`rgb(${mix3(hex(a),hex(b),k).map(v=>Math.round(v*255))})`;g.addColorStop(0,mix(m.dress,'#ffffff',.78));g.addColorStop(1,mix(m.dress,'#ffffff',.5));x.fillStyle=g;x.fillRect(cx-r,cy-r,2*r,2*r);
  const w=wrapCol(n);dot2(cx,cy+r*1.12,r*.74,m.dress);x.strokeStyle='#ffd15c';x.lineWidth=r*.1;x.beginPath();x.arc(cx,cy+r*.42,r*.3,.35,PI-.35);x.stroke();
  dot2(cx,cy+r*.04,r*.48,m.skin);x.fillStyle=w;x.beginPath();x.ellipse(cx,cy-r*.12,r*.54,r*.46,0,PI,TAU);x.fill();dot2(cx,cy-r*.13,r*.54,w,r*.1);dot2(cx+r*.2,cy-r*.6,r*.18,w,r*.15);
  for(const s of[-1,1]){dot2(cx+s*r*.18,cy+r*.1,r*.06,'#1b1020',r*.08);dot2(cx+s*r*.18+r*.02,cy+r*.07,r*.02,'#fff');dot2(cx+s*r*.31,cy+r*.24,r*.08,'rgba(224,90,90,.4)',r*.05);}
  x.strokeStyle='#4a1f20';x.lineWidth=r*.05;x.lineCap='round';x.beginPath();x.arc(cx,cy+r*.2,r*.14,.25,PI-.25);x.stroke();x.restore();};
const SHEET=document.head.appendChild(document.createElement('style')),FACED=new Set();
function faceClass(c,n){const m=whoIs(c,n),k='fc-'+(m?n.replace(/\W/g,'')+m.dress.slice(1)+m.skin.slice(1):'none');if(!FACED.has(k)){FACED.add(k);const v=document.createElement('canvas');v.width=v.height=144;portrait(v.getContext('2d'),c,n,72,72,72);SHEET.append(`.${k}{background-image:url(${v.toDataURL()})}`);}return k;}
face=(c,n,size=28)=>`<i class="av pic ${faceClass(c,n)}" style="--s:${size}px" aria-hidden="true"></i>`;

/* sample pictures, drawn here */
const PICS=[`<rect width="320" height="220" fill="#9ad4f0"/><circle cx="256" cy="50" r="22" fill="#fff0b0"/><path d="M0 130Q80 84 170 118T320 104V220H0z" fill="#7cb868"/><path d="M0 176h320v44H0z" fill="#5b6068"/><path d="M10 198h40M80 198h40M150 198h40M220 198h40M290 198h30" stroke="#f4e7b0" stroke-width="5"/><path d="M62 164q4-24 28-26l22-26q6-8 18-8h58q12 0 20 9l24 27 30 6q12 3 12 18v14H62z" fill="#e2503f"/><path d="M118 138l18-20q3-4 9-4h16v24zM172 114h16q7 0 11 5l17 19h-44z" fill="#dff3ff"/><path d="M62 164h212v14H62z" fill="#b93a2e"/><circle cx="108" cy="180" r="18" fill="#26262c"/><circle cx="108" cy="180" r="8" fill="#d9d9e0"/><circle cx="228" cy="180" r="18" fill="#26262c"/><circle cx="228" cy="180" r="8" fill="#d9d9e0"/><circle cx="152" cy="126" r="8" fill="#6a3f28"/>`,
 `<linearGradient id="a" x2="0" y2="1"><stop stop-color="#4b3a86"/><stop offset=".6" stop-color="#f08a6a"/><stop offset="1" stop-color="#ffc97a"/></linearGradient><rect width="320" height="220" fill="url(#a)"/><circle cx="160" cy="128" r="30" fill="#fff0b8"/><path d="M0 128Q60 92 120 122T230 116T320 128z" fill="#5a3f74"/><path d="M0 128h320v92H0z" fill="#7a4d7c"/><path d="M130 142h60M116 156h88M138 170h44M122 186h76" stroke="#ffd9a0" stroke-width="5" stroke-linecap="round"/><path d="M40 176q34 18 74 0l-8 16q-28 8-58 0z" fill="#2e1f40"/>`,
 `<rect width="320" height="220" fill="#f6d9a8"/><path d="M0 120h320v100H0z" fill="#c08a58"/><ellipse cx="160" cy="160" rx="112" ry="34" fill="#fffaf0"/><path d="M92 146q0-52 68-52t68 52q0 16-68 16t-68-16z" fill="#c9793a"/><path d="M116 116l20 24M148 106l16 28M182 108l10 28" stroke="#f3cf95" stroke-width="7" stroke-linecap="round"/><circle cx="268" cy="152" r="17" fill="#e2503f"/><circle cx="50" cy="156" r="15" fill="#7cb868"/>`].map(s=>'data:image/svg+xml,'+encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 220" width="640" height="440">${s}</svg>`));
const PIC_IM=PICS.map(u=>{const i=new Image();i.onload=()=>dirty();i.src=u;return i;});SHEET.append(PICS.map((u,i)=>`#stage .ph${i}{background:url("${u}") center/cover!important}`).join(''));

/* ---------- channels ---------- */
const lastPoll=c=>lastOf(c.chat.filter(m=>m.kind==='poll'&&!m.gone&&!m.poll.closed)),lastChain=c=>lastOf(c.chat.filter(m=>m.kind==='chain'&&!m.gone));
slides=function(c){const out=[],used=new Set(),P=(k,p,kicker)=>{if(!p||used.has(p.id))return;used.add(p.id);out.push({k:'post',id:p.id,post:p.id,tone:k,kicker:kicker||TYPES[p.type][0],title:TYPES[p.type][0],body:p.body||p.share?.title||'',who:`${p.anon?'Someone in the circle':p.who} · ${p.ago}`});};
  const rev=[...c.posts].reverse(),fresh_=rev.filter(p=>p.isNew),talkCh={k:'talk',id:'talk',kicker:'Conversation',title:'Conversation',body:'',who:c.name};
  if(talk(c).length)out.push(talkCh);P('new',fresh_[0]);
  const e=events(c)[0];if(e)out.push({k:'event',id:e.id,event:e.id,kicker:when(e),title:'Coming up',body:e.title,who:`${e.where||'Online'} · ${e.going.length} going`});
  const po=lastPoll(c);if(po)out.push({k:'poll',id:po.id,msg:po.id,kicker:'Poll',title:'Poll',body:po.poll.q,who:po.who});
  const ch=lastChain(c);if(ch)out.push({k:'chain',id:ch.id,msg:ch.id,kicker:'Prayer chain',title:'Prayer chain',body:ch.chain.about,who:ch.who});
  if(c.space==='work'&&c.posts.some(p=>p.type==='task'))out.push({k:'work',id:'work',kicker:'Progress',title:'Actions',body:'',who:c.name});
  if(c.space==='learning'&&openQuestions(c).length)out.push({k:'ask',id:'ask',kicker:'Open questions',title:'Open questions',body:'',who:c.name});
  if(c.space==='faith'&&careList(c).length)out.push({k:'candles',id:'candles',kicker:'Hold in prayer',title:'Hold in prayer',body:'',who:c.name});
  fresh_.slice(1,3).forEach(p=>P('new',p));P('pin',c.posts.find(p=>p.id===c.pinned),'Pinned');P('word',rev.find(p=>['devotional','brief','announcement'].includes(p.type)));P('good',rev.find(p=>['testimony','achievement'].includes(p.type)));
  if(!out.length)out.push({k:'word',id:'hello',kicker:'Welcome',title:'Welcome',body:`Nothing on the screen yet. Share something with the ${c.vocab.toLowerCase()}.`,who:c.name});
  return out.slice(0,9);};
const chan=c=>{const l=slides(c);return l[slide%l.length];};
const goChan=(c,k)=>{const i=slides(c).findIndex(s=>s.k===k||s.id===k);if(i>=0){slide=i;slideT=T;}};

/* ---------- a canvas that is repainted only when what it shows changes ---------- */
const SCR={w:4.7,b:1.42,z:-4.46,hs:spring(2.6,70,15),cv:document.createElement('canvas'),t:null,sig:'',key:'',t0:-9,hits:[],W:1024,H:1024};SCR.cv.width=SCR.cv.height=1024;
let scroll4=0,scrollMax=0;const BORN=new Map(),HOLD=new Map();
const dirty=()=>{SCR.sig='';};
document.fonts?.ready.then(dirty);
function upload(){gl.activeTexture(gl.TEXTURE1);if(!SCR.t)SCR.t=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,SCR.t);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,SCR.cv);gl.generateMipmap(gl.TEXTURE_2D);
  for(const[p,v]of[[gl.TEXTURE_MIN_FILTER,gl.LINEAR_MIPMAP_LINEAR],[gl.TEXTURE_MAG_FILTER,gl.LINEAR],[gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE],[gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE]])gl.texParameteri(gl.TEXTURE_2D,p,v);gl.activeTexture(gl.TEXTURE0);}
const SGROUND={learning:['#1c4a5e','#10283a'],faith:['#35215f','#170f33'],work:['#174a63','#0c2536'],general:['#7a3a34','#3a1a24']};
const TONE={prayer:['#4a2f86','#1f1546'],testimony:['#e09a24','#9a5410'],achievement:['#e8a42a','#a8580f'],devotional:['#2f5aa8','#182f66'],study:['#1f7f8c','#0f4152'],question:['#1f7f8c','#0f4152'],reading:['#2f5aa8','#182f66'],announcement:['#d8553d','#8a2536'],encouragement:['#d9587f','#852a5a'],task:['#2f7d5a','#144434'],decision:['#3f459c','#1f2260'],blocker:['#c94a3a','#6e1c28'],brief:['#35617f','#17324a'],standup:['#35617f','#17324a'],note:['#c98a2c','#7a4a14'],shared:['#6a4a9c','#33225c']};
const OUT='Outfit,sans-serif',F=(x,s,w=600,fam=OUT)=>{x.font=`${w} ${s}px ${fam}`;};
const pop_=k=>{k=clamp(k,0,1);const c1=1.7,c3=c1+1;return 1+c3*(k-1)**3+c1*(k-1)**2;};
function fit(x,text,w,h,big,small_,weight=600,fam=OUT){let s=big,l;for(;;){F(x,s,weight,fam);l=wrap(x,text,w);if(s<=small_||l.length*s*1.2<=h&&l.every(t=>x.measureText(t).width<=w))break;s-=3;}const n=Math.max(1,Math.floor(h/(s*1.2)));if(l.length>n){l=l.slice(0,n);l[n-1]+='…';}return{l,s,lh:s*1.2,h:l.length*s*1.2};}
const put=(x,t,a,b)=>t.l.forEach((l,i)=>x.fillText(l,a,b+t.s*.86+i*t.lh));
const hit=(a,b,w,h,act_,arg)=>SCR.hits.push([a,b,w,h,act_,arg]);
const pill=(x,a,b,text,bg,ink,s=30)=>{F(x,s,600);const w=x.measureText(text).width+s*1.2;x.fillStyle=bg;rr(x,a,b,w,s*1.75,s*.87);x.fill();x.fillStyle=ink;x.fillText(text,a+s*.6,b+s*1.2);return w;};
function back(x,W,H,[a,b]){const g=x.createLinearGradient(0,0,W*.4,H);g.addColorStop(0,a);g.addColorStop(1,b);x.fillStyle=g;x.fillRect(0,0,W,H);x.fillStyle='rgba(255,255,255,.045)';for(const[cx,cy,r]of[[W*.9,H*.08,H*.5],[W*.05,H*1.02,H*.42]]){x.beginPath();x.arc(cx,cy,r,0,7);x.fill();}}
function head(x,W,title,right){x.textAlign='left';x.fillStyle='rgba(255,255,255,.95)';F(x,36,700);x.fillText(title,40,60);if(right){x.textAlign='right';x.fillStyle='rgba(255,255,255,.7)';F(x,30,600);x.fillText(right,W-40,60);x.textAlign='left';}}
const flameAt=(x,a,b,s)=>{const g=x.createRadialGradient(a,b,0,a,b,s*2.6);g.addColorStop(0,'rgba(255,180,80,.55)');g.addColorStop(1,'rgba(255,180,80,0)');x.fillStyle=g;x.fillRect(a-s*3,b-s*3,s*6,s*6);x.fillStyle='#ff9a3c';x.beginPath();x.moveTo(a,b-s*1.5);x.quadraticCurveTo(a+s,b,a,b+s*.6);x.quadraticCurveTo(a-s,b,a,b-s*1.5);x.fill();x.fillStyle='#ffe9a0';x.beginPath();x.ellipse(a,b+s*.1,s*.28,s*.45,0,0,7);x.fill();};

/* ----- the conversation ----- */
const bornAt=m=>BORN.get(m.id)??-99;
function bubble(x,c,m,W){const mine=m.who==='You',mw=W*.72,s=46,pad=26,o={mine,w:0,h:0};
  if(m.kind==='poll'){const p=m.poll,tot=p.votes.reduce((a,b)=>a+b,0)||1;o.w=mw;const q=fit(x,p.q,mw-pad*2,150,42,34,700);o.h=q.h+pad*1.6+p.o.length*66;o.draw=(a,b,k)=>{x.fillStyle='#fff';put(x,q,a+pad,b+pad*.7);p.o.forEach((t,i)=>{const y=b+pad+q.h+i*66,me=p.multi?p.mine?.includes(i):p.mine===i;x.fillStyle='rgba(255,255,255,.14)';rr(x,a+pad,y,mw-pad*2,54,18);x.fill();if(p.votes[i]){x.fillStyle=me?'#ffd15c':'#7fc6b8';rr(x,a+pad,y,Math.max(40,(mw-pad*2)*p.votes[i]/tot*ease(clamp(k,0,1))),54,18);x.fill();}x.fillStyle=p.votes[i]?'#14202a':'#fff';F(x,32,600);x.fillText(clip(t,24),a+pad+18,y+38);x.textAlign='right';x.fillStyle='#fff';x.fillText(p.votes[i],a+mw-pad-14,y+38);x.textAlign='left';hit(a+pad,y,mw-pad*2,60,'vote',m.id+':'+i);});};o.bg='#2b6a78';}
  else if(m.kind==='chain'){const n=Object.keys(m.chain.slots).length;o.w=mw;const q=fit(x,m.chain.about,mw-pad*2,110,42,32,700);o.h=q.h+130;o.bg='#5b3f94';o.draw=(a,b)=>{x.fillStyle='#fff';put(x,q,a+pad,b+18);const dw=(mw-pad*2)/24;for(let h=0;h<24;h++){x.fillStyle=m.chain.slots[h]?'#ffb648':'rgba(255,255,255,.2)';rr(x,a+pad+h*dw,b+q.h+34,dw-5,34,6);x.fill();}F(x,28,600);x.fillStyle='#e6dcff';x.fillText(`${n} of 24 hours covered`,a+pad,b+q.h+106);};}
  else if(m.kind==='voice'){o.w=mw*.8;o.h=96;o.draw=(a,b)=>{x.fillStyle=mine?'#2a1f0e':'#fff';x.beginPath();x.moveTo(a+34,b+28);x.lineTo(a+70,b+48);x.lineTo(a+34,b+68);x.fill();for(let k=0;k<26;k++){const hh=10+abs(sin(k*1.9+k*k*.3))*46;rr(x,a+92+k*((o.w-130)/26),b+48-hh/2,8,hh,4);x.fill();}};}
  else if(m.kind==='photo'||m.kind==='video'){o.w=mw*.86;o.h=o.w*.62;o.clear=1;o.draw=(a,b)=>{x.save();rr(x,a,b,o.w,o.h,34);x.clip();const im=PIC_IM[m.kind==='photo'?1:2];if(im.complete&&im.naturalWidth)x.drawImage(im,a,b-o.h*.05,o.w,o.h*1.12);x.restore();if(m.kind==='video'){x.fillStyle='rgba(0,0,0,.55)';x.beginPath();x.arc(a+o.w/2,b+o.h/2,46,0,7);x.fill();x.fillStyle='#fff';x.beginPath();x.moveTo(a+o.w/2-14,b+o.h/2-22);x.lineTo(a+o.w/2+24,b+o.h/2);x.lineTo(a+o.w/2-14,b+o.h/2+22);x.fill();}};}
  else if(m.kind==='celebrate'){const t=fit(x,said(m),mw-70,130,54,38,700);o.w=mw;o.h=t.h+84;o.bg='#ffcf5a';o.draw=(a,b)=>{for(let i=0;i<14;i++){x.fillStyle=['#e2503f','#2f7d9a','#fff','#7a4ac0'][i%4];x.save();x.translate(a+30+i*(mw-60)/13,b+20+(i*37%17));x.rotate(i);x.fillRect(-7,-4,14,8);x.restore();}x.fillStyle='#3a2208';put(x,t,a+34,b+48);};}
  else{const text=m.text||said(m),jumbo=/^(\p{Extended_Pictographic}|\uFE0F|\u200D|\s){1,6}$/u.test(text);F(x,s,jumbo?600:500);
    if(jumbo){F(x,96);o.w=x.measureText(text).width+10;o.h=112;o.clear=1;o.draw=(a,b)=>{F(x,96);x.fillStyle='#fff';x.fillText(text,a,b+90);};}
    else{const card=m.kind==='card';F(x,s,500,card?'Fraunces,serif':OUT);let l=wrap(x,text,mw-pad*2);if(l.length>5){l=l.slice(0,5);l[4]+='…';}const w=Math.max(...l.map(t=>{F(x,s,500,card?'Fraunces,serif':OUT);return x.measureText(t).width;})),q=m.reply&&c.chat.find(z=>z.id===m.reply),qh=q?44:0;o.w=Math.min(mw,Math.max(w+pad*2,q?W*.42:0));o.h=l.length*56+pad*1.3+qh;if(card)o.bg='#ffdcae',o.ink='#3a2208';
      o.draw=(a,b)=>{const ink=o.ink||(mine?'#2a1a04':'#1b2430');if(q){x.globalAlpha=.65;x.fillStyle=ink;F(x,28,600);x.fillText(clip(`${q.who}: ${said(q)}`,30),a+pad,b+42);x.globalAlpha=1;}F(x,s,500,card?'Fraunces,serif':OUT);x.fillStyle=ink;l.forEach((t,i)=>x.fillText(t,a+pad,b+qh+56+i*56-2));};}}
  return o;}
function paintTalk(x,W,H,c,big){back(x,W,H,SGROUND[c.space]);const all=talk(c).filter(m=>!HOLD.has(m.id)),ty=S_().typing,draft=focus==='chat'?(recording?'\u0000':c.chatDraft||'').trimEnd():'';
  const list=all.slice(-24);let y=H-34+scroll4,top=96,total=0;x.save();x.beginPath();x.rect(0,78,W,H-78);x.clip();
  // what you are writing shows here first, for you alone
  if(draft){const voice=draft==='\u0000';F(x,46,500);let l=voice?['']:wrap(x,draft,W*.72-52);if(l.length>4)l=l.slice(-4);const w=voice?W*.6:Math.max(W*.3,...l.map(t=>x.measureText(t).width+70)),h=l.length*56+34;y-=h;x.setLineDash([14,10]);x.lineWidth=5;x.strokeStyle='#ffd15c';x.fillStyle='rgba(255,209,92,.14)';rr(x,W-36-w,y,w,h,34);x.fill();x.stroke();x.setLineDash([]);x.fillStyle='#fff';
      if(voice)for(let k=0;k<24;k++){const hh=8+abs(sin(k*1.3+T*7)*sin(k*.5+T*3))*50;rr(x,W-10-w+k*((w-50)/24),y+h/2-hh/2,9,hh,4);x.fill();}
      else{l.forEach((t,i)=>x.fillText(t,W-36-w+26,y+58+i*56));if(Math.floor(T*2.2)%2===0){const lw=x.measureText(lastOf(l)).width;x.fillStyle='#ffd15c';x.fillRect(W-36-w+32+lw,y+20+(l.length-1)*56,5,48);}}
      F(x,26,600);x.fillStyle='#ffe3a0';x.textAlign='right';x.fillText('Only you can see this until you send',W-44,y-14);x.textAlign='left';y-=62;}
  if(ty){y-=84;portrait(x,c,ty,78,y+42,42);x.fillStyle='rgba(255,255,255,.95)';rr(x,136,y,150,84,40);x.fill();for(let k=0;k<3;k++){x.fillStyle='#5a6472';x.beginPath();x.arc(178+k*34,y+42-Math.max(0,sin(T*7-k*.8))*13,10,0,7);x.fill();}y-=26;}
  for(let i=list.length-1;i>=0;i--){const m=list[i],prev=list[i-1],next=list[i+1],first=!prev||prev.who!==m.who,last=!next||next.who!==m.who,o=bubble(x,c,m,W),age=(T-bornAt(m))/.5,k=calm?1:clamp(age,0,1),r=Object.entries(m.reactions).filter(([,v])=>v>0);
    const nameH=first&&!o.mine?42:0,rh=r.length?46:0,full=o.h+nameH+rh+(first?22:10);y-=full*ease(k);total+=full;
    if(y>H+40||y+full<60)continue;const a=o.mine?W-36-o.w:136,b=y+nameH+(first?14:4),s=k<1?.6+.4*pop_(k):1,ox=o.mine?a+o.w:a;
    x.save();x.globalAlpha=k;x.translate(ox,b+o.h);x.scale(s,s);x.translate(-ox,-b-o.h);
    if(nameH){F(x,28,600);x.fillStyle='rgba(255,255,255,.75)';x.fillText(m.who,142,b-12);}if(last&&!o.mine)portrait(x,c,m.who,78,b+o.h-42,42);
    if(!o.clear){x.fillStyle=o.bg||(o.mine?'#ffd15c':'#fff');rr(x,a,b,o.w,o.h,34);x.fill();if(last){x.beginPath();if(o.mine){x.moveTo(a+o.w-40,b+o.h-20);x.lineTo(a+o.w+12,b+o.h);x.lineTo(a+o.w-40,b+o.h);}else{x.moveTo(a+40,b+o.h-20);x.lineTo(a-12,b+o.h);x.lineTo(a+40,b+o.h);}x.fill();}}
    hit(a,b,o.w,o.h,'spot',m.id);o.draw(a,b,age/1.4);
    if(r.length){let px=o.mine?a+o.w-r.slice(0,4).length*84:a+16;r.slice(0,4).forEach(([e,v])=>{x.fillStyle='#fff';rr(x,px,b+o.h-10,78,48,24);x.fill();F(x,27,700);x.fillStyle='#1b2430';x.fillText(`${e}${v}`,px+10,b+o.h+24);px+=84;});}
    x.restore();}
  scrollMax=Math.max(0,total-(H-top-60));x.restore();
  const g=x.createLinearGradient(0,70,0,150);const[r0,g0,b0]=hex(SGROUND[c.space][0]).map(v=>Math.round(v*255));g.addColorStop(0,`rgba(${r0},${g0},${b0},1)`);g.addColorStop(1,`rgba(${r0},${g0},${b0},0)`);x.fillStyle=g;x.fillRect(0,78,W,74);
  head(x,W,ty?`${ty} is typing`:'Conversation',scroll4>20?'Earlier':c.unreadChat?`${c.unreadChat} new`:'');}

/* ----- posts ----- */
function paintPostSlide(x,W,H,c,p,kicker,age){const q=p.type==='study'&&p.body.trim().endsWith('?');back(x,W,H,TONE[p.type]||TONE.note);const k=calm?1:ease(clamp(age/.6,0,1));let right=0;
  if(p.photos&&PIC_IM[0].complete&&PIC_IM[0].naturalWidth){x.drawImage(PIC_IM[0],0,-H*.06*(1-k),W,Math.max(H,W*.69));const g=x.createLinearGradient(0,H*.25,0,H);g.addColorStop(0,'rgba(20,10,10,0)');g.addColorStop(1,'rgba(20,10,10,.86)');x.fillStyle=g;x.fillRect(0,0,W,H);x.fillStyle='rgba(20,10,10,.42)';x.fillRect(0,0,W,86);}
  if(p.type==='prayer'){right=170;const cx=W-120,cy=H*.44;x.fillStyle='#f7efdc';rr(x,cx-30,cy,60,H*.34,12);x.fill();x.fillStyle='#d9cdb0';x.fillRect(cx-3,cy-22,6,24);if(p.prayed||p.praying)flameAt(x,cx,cy-46+sin(T*8)*2,30);x.textAlign='center';F(x,30,600);x.fillStyle='#e6dcff';x.fillText(p.praying?`${p.praying} praying`:'Be the first',cx,cy+H*.34+44);x.textAlign='left';}
  if(['achievement','testimony'].includes(p.type)&&!p.photos){x.save();x.translate(W-130,H*.36);for(let i=0;i<12;i++){x.rotate(TAU/12);x.fillStyle='rgba(255,240,190,.2)';x.beginPath();x.moveTo(-16,0);x.lineTo(0,-W);x.lineTo(16,0);x.fill();}x.restore();}
  if(q){x.fillStyle='rgba(255,255,255,.14)';F(x,H*.95,700);x.fillText('?',W-H*.5,H*.92);}
  if(p.share){right=250;const bx=W-236,by=H*.24,bh=H*.52;x.fillStyle='#2f8f6b';rr(x,bx,by,196,bh,14);x.fill();x.fillStyle='rgba(0,0,0,.22)';x.fillRect(bx,by,18,bh);x.fillStyle='#fff';const t=fit(x,p.share.title,150,bh-90,34,24,700);put(x,t,bx+32,by+30);F(x,22,600);x.fillStyle='rgba(255,255,255,.8)';x.fillText(p.share.kind,bx+32,by+bh-24);}
  head(x,W,kicker||TYPES[p.type][0],p.verse||'');
  const foot_=118,t=fit(x,p.body||p.share?.title||'',W-90-right,H-foot_-110,p.photos?74:92,40,600,p.type==='devotional'||p.type==='prayer'?'Fraunces,serif':OUT);x.fillStyle='#fff';x.globalAlpha=k;put(x,t,44,p.photos?H-foot_-t.h-6:96+(H-foot_-96-t.h)/2+(1-k)*30);x.globalAlpha=1;
  portrait(x,c,p.anon?'':p.who,82,H-64,42);x.fillStyle='#fff';F(x,36,700);x.fillText(p.anon?'Someone':p.who,140,H-68);F(x,28,500);x.fillStyle='rgba(255,255,255,.8)';x.fillText(p.ago,140,H-32);
  let px=W-40;x.textAlign='left';Object.entries(p.reactions).filter(([,n])=>n>0).slice(0,3).forEach(([r,n])=>{px-=104;x.fillStyle='rgba(255,255,255,.2)';rr(x,px,H-92,94,56,28);x.fill();F(x,30,700);x.fillStyle='#fff';x.fillText(`${REACT[r][0]} ${n}`,px+14,H-54);});}

/* ----- the rest of the channels ----- */
const CH={
 post(x,W,H,c,s,age){const p=findPost(s.post);if(p)paintPostSlide(x,W,H,c,p,s.kicker,age);},
 word(x,W,H,c,s){back(x,W,H,SGROUND[c.space]);head(x,W,s.kicker);x.fillStyle='#fff';const t=fit(x,s.body,W-90,H-200,86,44);put(x,t,44,(H-t.h)/2);},
 event(x,W,H,c,s,age){const e=c.events.find(e=>e.id===s.event);if(!e)return;back(x,W,H,['#1f7a68','#0c3a3c']);head(x,W,'Coming up',`${e.going.length} going`);const k=calm?1:pop_(clamp(age/.6,0,1)),s_=Math.min(300,H*.4);
   x.save();x.translate(44+s_/2,104+s_/2);x.scale(k,k);x.fillStyle='#fffaf0';rr(x,-s_/2,-s_/2,s_,s_,30);x.fill();x.fillStyle='#e2503f';rr(x,-s_/2,-s_/2,s_,s_*.24,30);x.fill();x.fillRect(-s_/2,-s_/2+s_*.14,s_,s_*.1);x.textAlign='center';x.fillStyle='#14303a';F(x,s_*.48,700);x.fillText(e.days||'Now',0,s_*.24);F(x,s_*.13,600);x.fillText(e.days?e.days===1?'day to go':'days to go':'',0,s_*.41);x.restore();
   x.textAlign='left';const tx=76+s_,t=fit(x,e.title,W-tx-40,s_-60,96,40,700);x.fillStyle='#fff';put(x,t,tx,104);F(x,34,500);x.fillStyle='#c9f0e2';x.fillText(clip(`${e.time} · ${e.where||'Online'}`,30),tx,104+t.h+48);
   e.going.slice(0,6).forEach((n,i)=>portrait(x,c,n,84+i*78,H-78,44));const need=e.bring.filter(b=>!b[1]).length;if(need){x.textAlign='right';F(x,30,600);x.fillStyle='#ffe3a0';x.fillText(plural(need,'thing')+' still needed',W-40,H-66);x.textAlign='left';}hit(0,90,W,H-90,'event',e.id);},
 poll(x,W,H,c,s,age){const m=c.chat.find(m=>m.id===s.msg);if(!m)return;const p=m.poll,tot=p.votes.reduce((a,b)=>a+b,0),max_=Math.max(1,...p.votes),mine=i=>p.multi?p.mine?.includes(i):p.mine===i,did=p.multi?p.mine?.length:p.mine!=null,quiz=p.quiz!=null&&did;back(x,W,H,['#23607a','#0f2c40']);head(x,W,p.quiz!=null?'Quiz':'Poll',plural(tot,'vote'));
   const t=fit(x,p.q,W-88,H*.24,68,42,700);x.fillStyle='#fff';put(x,t,44,92);const y0=112+t.h,rh=Math.min(168,(H-y0-(quiz&&p.why?90:36))/p.o.length);
   p.o.forEach((o,i)=>{const y=y0+i*rh,k=calm?1:ease(clamp((age-i*.12)/.8,0,1)),h=rh-16;x.fillStyle='rgba(255,255,255,.12)';rr(x,44,y,W-88,h,22);x.fill();if(p.votes[i]){x.fillStyle=quiz&&i===p.quiz?'#7fd08a':mine(i)?'#ffd15c':'#66b7c9';rr(x,44,y,Math.max(56,(W-88)*(p.votes[i]/Math.max(tot,max_))*k),h,22);x.fill();}
     F(x,Math.min(42,h*.5),600);x.fillStyle=p.votes[i]/Math.max(1,tot)>.35?'#0f2430':'#fff';x.fillText((quiz&&i===p.quiz?'✓ ':'')+clip(o,26),70,y+h/2+14);x.textAlign='right';x.fillStyle='#fff';x.fillText(p.votes[i],W-(mine(i)?130:70),y+h/2+14);x.textAlign='left';if(mine(i))portrait(x,c,'You',W-86,y+h/2,Math.min(34,h*.42));hit(44,y,W-88,h+8,'vote',m.id+':'+i);});
   if(quiz&&p.why){F(x,30,500);x.fillStyle='#d9f2ff';const w=fit(x,p.why,W-88,80,32,26,500);put(x,w,44,H-88);}},
 chain(x,W,H,c,s,age){const m=c.chat.find(m=>m.id===s.msg);if(!m)return;const sl=m.chain.slots,n=Object.keys(sl).length;back(x,W,H,['#4a2f86','#170f33']);head(x,W,'Prayer chain',`${n} of 24 hours`);const R=Math.min(H*.4,W*.27),cx=R+70,cy=(H+70)/2;
   for(let h=0;h<24;h++){const a0=h/24*TAU-PI/2+.025,a1=(h+1)/24*TAU-PI/2-.025,on=sl[h],k=calm?1:clamp((age-h*.025)/.3,0,1);x.beginPath();x.arc(cx,cy,R*(.8+.2*k),a0,a1);x.arc(cx,cy,R*.62,a1,a0,true);x.closePath();x.fillStyle=on==='You'?'#ffd15c':on?'#ff9d45':'rgba(255,255,255,.16)';x.fill();const am=(a0+a1)/2;hit(cx+cos(am)*R*.82-R*.12,cy+sin(am)*R*.82-R*.12,R*.24,R*.24,'hour',m.id+':'+h);
     if(h%6===0){F(x,26,600);x.fillStyle='#e6dcff';x.textAlign='center';x.fillText(String(h).padStart(2,'0'),cx+cos(am)*R*1.13,cy+sin(am)*R*1.13+9);x.textAlign='left';}}
   flameAt(x,cx,cy+sin(T*8)*2,R*.2);const tx=cx+R+54,t=fit(x,m.chain.about,W-tx-36,H*.42,58,36,700);x.fillStyle='#fff';put(x,t,tx,cy-R*.8);F(x,30,500);x.fillStyle='#e6dcff';const free=[...Array(24).keys()].find(h=>!sl[h]);if(free!=null){const w=pill(x,tx,cy-R*.8+t.h+24,`Take ${String(free).padStart(2,'0')}:00`,'#ffd15c','#2a1a04',34);hit(tx,cy-R*.8+t.h+14,w,80,'hour',m.id+':'+free);}},
 work(x,W,H,c,s,age){const l=c.posts.filter(p=>p.type==='task'),d=l.filter(p=>p.resolved).length,need=needsTeam(c);back(x,W,H,['#17567a','#0a2436']);head(x,W,'Actions',events(c)[0]?`${events(c)[0].title} · ${events(c)[0].days}d`:'');const R=Math.min(H*.3,W*.2),cx=R+64,cy=(H+70)/2,k=calm?1:ease(clamp(age/1,0,1));
   x.lineWidth=R*.3;x.lineCap='round';x.strokeStyle='rgba(255,255,255,.15)';x.beginPath();x.arc(cx,cy,R*.82,0,TAU);x.stroke();x.strokeStyle='#ffd15c';if(d){x.beginPath();x.arc(cx,cy,R*.82,-PI/2,-PI/2+TAU*d/l.length*k);x.stroke();}x.textAlign='center';x.fillStyle='#fff';F(x,R*.56,700);x.fillText(`${d}/${l.length}`,cx,cy+R*.12);F(x,R*.2,600);x.fillStyle='#bfe0ef';x.fillText('done',cx,cy+R*.4);x.textAlign='left';
   const tx=cx+R+52,rh=(H-120)/3;F(x,30,600);(need.length?need.slice(0,3):l.filter(p=>!p.resolved).slice(0,3)).forEach((p,i)=>{const y=96+i*rh;x.fillStyle='rgba(255,255,255,.11)';rr(x,tx,y,W-tx-36,rh-16,22);x.fill();x.fillStyle=TONE[p.type]?.[0];rr(x,tx,y,14,rh-16,7);x.fill();F(x,26,700);x.fillStyle='#ffd98a';x.fillText(TYPES[p.type][0],tx+34,y+40);x.fillStyle='#fff';const t=fit(x,p.body,W-tx-96,rh-70,34,26,600);put(x,t,tx+34,y+48);hit(tx,y,W-tx-36,rh-16,'thread',p.id);});},
 ask(x,W,H,c){const l=openQuestions(c).slice(0,3);back(x,W,H,TONE.question);head(x,W,'Open questions');const rh=(H-110)/l.length;l.forEach((p,i)=>{const y=88+i*rh;x.fillStyle='rgba(255,255,255,.13)';rr(x,36,y,W-72,rh-18,26);x.fill();portrait(x,c,p.who,96,y+60,40);x.fillStyle='#fff';const t=fit(x,p.body,W-240,rh-86,62,32,600);put(x,t,156,y+16);F(x,28,600);x.fillStyle=p.comments.length?'#bff0c8':'#ffe3a0';x.fillText(p.comments.length?plural(p.comments.length,'answer'):'No answers yet',156,y+rh-40);hit(36,y,W-72,rh-18,'thread',p.id);});},
 candles(x,W,H,c,s,age){const l=careList(c).slice(0,5);back(x,W,H,TONE.prayer);head(x,W,'Hold in prayer','Touch a candle');const cw=(W-60)/l.length;l.forEach((p,i)=>{const cx=30+cw*(i+.5),top=H*.36+(i%2)*H*.05,h=H*.68-top;x.fillStyle='#f7efdc';rr(x,cx-28,top,56,h,12);x.fill();x.fillStyle='#d9cdb0';x.fillRect(cx-3,top-20,6,22);if(p.prayed)flameAt(x,cx,top-42+sin(T*8+i)*2,28);x.textAlign='center';F(x,34,700);x.fillStyle='#fff';x.fillText(p.anon?'Someone':p.who,cx,H*.68+48);F(x,26,500);x.fillStyle='#d9ccff';const t=fit(x,p.body,cw-20,H*.17,26,24,500);t.l.slice(0,2).forEach((q,j)=>x.fillText(q,cx,H*.68+86+j*30));x.textAlign='left';hit(cx-cw/2,90,cw,H-90,p.prayed?'thread':'pray',p.id);});x.fillStyle='#6b4a34';x.fillRect(30,H*.68,W-60,12);}
};
/* the message on its own, in full */
function paintSpot(x,W,H,c){const[m,i,n]=msgAt(c);paintMsg(c,m,i,n,m.kind==='voice'?Math.floor(T*6)%7:0)(x,W,H);}

const bigView=()=>focus==='chat'||focus==='screen'||!!tour;
function nowShowing(c){if(tour){const it=tour.list[tour.i];return!it?{k:'word',id:'done',kicker:'All caught up',body:'You have seen everything new. Thank you for being here.'}:it.post?{k:'post',id:'t'+it.post,post:it.post,kicker:it.reason}:{k:'event',id:'t'+it.event,event:it.event};}
  if(focus==='chat')return spot?{k:'spot',id:'spot'+msgAt(c)[0]?.id}:{k:'talk',id:'talk'};
  const p=UI.stack.length&&UI.top;if(p&&p.name==='poll')return{k:'draftpoll',id:'dp'};return chan(c);}
CH.draftpoll=(x,W,H,c)=>{const a=UI.top?.args||{},o=Array.from({length:a.n||2},(_,i)=>a['o'+i]||`Option ${i+1}`);back(x,W,H,['#23607a','#0f2c40']);head(x,W,a.quiz?'Your quiz':'Your poll','Not posted yet');const t=fit(x,a.q||'Your question',W-88,H*.3,68,42,700);x.fillStyle=a.q?'#fff':'rgba(255,255,255,.5)';put(x,t,44,92);const rh=Math.min(100,(H-t.h-140)/o.length);o.forEach((q,i)=>{x.fillStyle=a.quiz&&+a.right===i?'#7fd08a':'rgba(255,255,255,.16)';rr(x,44,112+t.h+i*rh,W-88,rh-14,20);x.fill();x.fillStyle=a.quiz&&+a.right===i?'#0f2430':'#fff';F(x,38,600);x.fillText(clip(q,30),70,112+t.h+i*rh+(rh-14)/2+13);});};
CH.talk=(x,W,H,c)=>paintTalk(x,W,H,c);CH.spot=(x,W,H,c)=>paintSpot(x,W,H,c);
function drawScreenTex(c){const s=nowShowing(c),big=bigView(),W=big?1024:s.k==='talk'?800:880,H=Math.round(W*SCR.hs.x/SCR.w),key=c.id+s.k+s.id;if(key!==SCR.key){SCR.key=key;SCR.t0=T;scroll4=0;}
  const age=T-SCR.t0,moving=age<1.6||(s.k==='talk'&&(S_().typing||focus==='chat'&&(c.chatDraft||recording)||talk(c).some(m=>T-bornAt(m)<.8)))||s.k==='spot'&&msgAt(c)[0]?.kind==='voice'||!calm&&['chain','candles'].includes(s.k)||s.k==='post'&&findPost(s.post)?.type==='prayer';
  const data=s.k==='talk'?[talk(c).slice(-24),S_().typing,c.unreadChat,c.chatDraft,recording,HOLD.size]:s.k==='spot'?msgAt(c):s.k==='draftpoll'?UI.top?.args:s.post?findPost(s.post):s.event?c.events:s.msg?c.chat.find(m=>m.id===s.msg):c.posts;
  const sig=JSON.stringify([key,W,H,Math.round(scroll4),moving?Math.floor(T*(manual()?60:20)):0,data]);if(sig===SCR.sig&&SCR.t)return;SCR.sig=sig;
  const x=SCR.cv.getContext('2d');x.setTransform(1024/W,0,0,1024/H,0,0);x.globalAlpha=1;x.textAlign='left';x.textBaseline='alphabetic';SCR.hits=[];SCR.W=W;SCR.H=H;(CH[s.k]||CH.word)(x,W,H,c,s,age);
  if(!tour&&focus!=='chat'){const n=slides(c).length,i=slide%n;x.setTransform(1024/W,0,0,1024/H,0,0);for(let j=0;j<n;j++){x.fillStyle=j===i?'#ffd98a':'rgba(255,255,255,.35)';x.beginPath();x.arc(W/2+(j-(n-1)/2)*24,H-14,j===i?7:5,0,7);x.fill();}}
  upload();}
BUILD.screen=()=>{for(const s of[-2,2]){rod(null,[s,0,-4.62],[s,1.6,-4.62],.12,'#6d4526');D(PEBBLE,M(null,s,.08,-4.6,0,s,0,.36,.2,.36),'#b9b3a6');rod(null,[s,1.1,-4.62],[s*.72,1.5,-4.62],.06,'#7a5230');}};
DRAW.screen=(c,S)=>{const h=SCR.hs.x,mid=SCR.b+h/2,w=SCR.w;
  D(BOX,M(null,0,mid,-4.56,0,0,0,w/2+.12,h/2+.12,.07),'#4a2f1f',{rim:.3});D(BOX,M(null,0,mid,-4.5,0,0,0,w/2+.04,h/2+.04,.02),'#1a1220');D(BOX,M(null,0,SCR.b+h+.16,-4.52,0,0,0,w/2+.28,.08,.15),'#d9a441',{gloss:.8});D(BOX,M(null,0,SCR.b-.14,-4.5,0,0,0,w/2+.18,.06,.13),'#8a5a36',{gloss:.3});
  for(const s of[-1,1])BALL(null,s*(w/2+.28),SCR.b+h+.16,-4.52,.13,.13,.13,'#d9a441',{gloss:1});
  if(pass==='main'){drawScreenTex(c);const pop=T-popT<.6&&!calm?1+sin((T-popT)*16)*.018*(1-(T-popT)/.6):1;TEX.set('LIVE',SCR.t);SIGNS.push({model:M(null,0,mid,SCR.z,0,0,0,w/2*pop,h/2*pop,1),key:'LIVE',px:[8,8],paint(){},em:.96});}
  const hot=T-popT<1.2;for(let k=0;k<13;k++){const on=hot||(Math.floor(T*(lamps.x>.5?5:2.5))+k)%3===0;D(DOT,M(null,-w/2-.05+k*(w+.1)/12,SCR.b+h+.3,-4.45,0,0,0,on?.075:.05),on?'#fff2b0':'#c7792e',{em:on?1:.4,noCast:true});}};
/* evict without losing the live picture */
const setTex=TEX.delete.bind(TEX);TEX.delete=k=>k==='LIVE'?true:setTex(k);const delTex=gl.deleteTexture.bind(gl);gl.deleteTexture=t=>t===SCR.t?undefined:delTex(t);

/* ---------- touching it ---------- */
function screenAt(px,py){const W=stage.clientWidth,H=stage.clientHeight,nx=px/W*2-1,ny=1-py/H*2,th=Math.tan(cam.fov.x/2),d=add(add(cam.f,cam.r,nx*th*W/H),cam.u,(ny-cam.shift.x)*th),k=(SCR.z-cam.eye[2])/d[2];if(!(k>0))return null;
  const wx=cam.eye[0]+d[0]*k,wy=cam.eye[1]+d[1]*k,u=wx/SCR.w+.5,v=1-(wy-SCR.b)/SCR.hs.x;return u<0||u>1||v<0||v>1?null:[u*SCR.W,v*SCR.H];}
function screenAct(p,only){for(let i=SCR.hits.length-1;i>=0;i--){const[a,b,w,h,f,arg]=SCR.hits[i];if(p[0]>=a&&p[0]<=a+w&&p[1]>=b&&p[1]<=b+h&&(!only||only.includes(f)))return[f,arg];}return null;}
const tap4=tap;
tap=function(x,y){if(UI.stack.length)return;if(scene==='circle'&&!tour){const c=me_(),p=screenAt(x,y),near=(q,r)=>{const s=project(q);return s&&hyp(s[0]-x,s[1]-y)<r;};
    if(near([zuri.x,zuri.y+.6,zuri.z],34))return zuriTalk();
    if(p&&focus==='chat'){if(spot){spot=false;paint();return;}const h=screenAct(p);if(h)act(...h);return;}
    if(p&&focus==='screen'){const s=chan(c);if(s.k==='talk')return visit('chat');const h=screenAct(p);if(h)return act(...h);return s.post?act('thread',s.post):s.event?openEvent(s.event):undefined;}
    if(p&&focus==='home')return visit('screen');
    if(['home','chat'].includes(focus))for(const m of ME(c)){const f=FOLK.get(m.n);if(f&&near([f.x,.75,f.z],24)){if(focus==='chat'){const q=lastOf(talk(c).filter(q=>q.who===m.n));actor={who:m.n,t0:T};if(q){chatAt=q.id;spot=true;popT=T;}else say(`${m.n} hasn’t said anything yet.`,[f.x,1.8,f.z],2);paint();return;}actor={who:m.n,t0:T};beep(520,.1);return act('member',m.n);}}
    if(focus==='chat')return;}
  tap4(x,y);};
/* drag the conversation on the screen to read back */
let pull=null;
addEventListener('pointerdown',e=>{pull=null;if(scene!=='circle'||focus!=='chat'||spot||tour||UI.stack.length||e.target.closest('button,#sheet,#screens'))return;const r=stage.getBoundingClientRect();if(screenAt(e.clientX-r.left,e.clientY-r.top))pull={y:e.clientY,s:scroll4,on:false};});
addEventListener('pointermove',e=>{if(!pull)return;const d=e.clientY-pull.y;if(abs(d)>7)pull.on=true;if(pull.on){down=null;scroll4=clamp(pull.s+d*2.6,0,scrollMax);}});
addEventListener('pointerup',()=>{pull=null;});
stage.addEventListener('wheel',e=>{if(focus==='chat'&&!UI.stack.length&&!spot&&!e.target.closest('#sheet')){const r=stage.getBoundingClientRect();if(screenAt(e.clientX-r.left,e.clientY-r.top)){scroll4=clamp(scroll4-e.deltaY,0,scrollMax);e.stopImmediatePropagation();}}},{capture:true,passive:true});

/* ---------- a message arrives: it lifts off its sender and lands in the conversation ---------- */
gotMessage=function(c,m){if(m.quiet)return;const p=seatOf(c,m.who),mine=m.who==='You';HOLD.set(m.id,T);perform(c,m.who,mine||focus==='chat'?'':clip(said(m),36));const land=()=>{HOLD.delete(m.id);BORN.set(m.id,T);if(here!==c.id)return;chatAt=m.id;popT=T;if(scroll4<200)scroll4=0;burst([mine?1.4:-1.4,SCR.b+.4,-4.2]);dirty();if(!UI.stack.length&&focus!=='chat')paint();};
  if(calm){land();return;}fly('letter',[p[0],p[1]+.3,p[2]],[mine?1.3:-1.3,SCR.b+.35,-4.3],{wait:mine?.1:.35,dur:mine?.7:.9,lift:1.1,land});};
const watch4=watch;watch=function(){watch4();for(const[id,t]of HOLD)if(T-t>2.6){HOLD.delete(id);BORN.set(id,T);}};
const upd5=update;
update=function(dt){SCR.hs.t=bigView()?3.95:UI.stack.length?2.75:2.55;if(calm||manual())SCR.hs.x=SCR.hs.t;else SCR.hs.step(dt);upd5(dt);};
showMsg=function(d){const c=me_(),l=talk(c),[,i]=msgAt(c),m=l[(i+d+l.length)%l.length];spot=true;chatAt=m.id;popT=T;if(m.who!=='You')perform(c,m.who,'');else{actor={who:'You',t0:T};zuri.sq.v+=6;}beep(560,.08);};
Object.assign(ACT,{spot(id){spot=true;chatAt=id;popT=T;const m=me_().chat.find(m=>m.id===id);if(m&&m.who!=='You')actor={who:m.who,t0:T};beep(560,.08);},unspot(){spot=false;playing=0;},channel(i){slide=+i;slideT=T;zuri.sq.v+=4;beep(500+i*40,.08);}});
const cheer4=ACT.cheer;ACT.cheer=x=>{cheer4(x);const m=me_().chat.find(m=>m.id===x.split(':')[0]);if(m?.mine)cheerFor={n:m.who,t0:T};};

/* where the camera stands for the screen */
Object.assign(VIEW.screen,{tx:0,ty:3.05,tz:-4.4,dist:11.4,pitch:.09,yaw:0});
Object.assign(VIEW.chat,{tx:0,ty:2.42,tz:-3.6,dist:12.2,pitch:.2,yaw:0});
Object.assign(VIEW.home,{tx:0,ty:1.7,tz:-.8,dist:18.6,pitch:.37,yaw:0});
Object.assign(VIEW.updates,{tx:-2.75,tz:-1.8,ty:2.15,dist:11.2,pitch:.27,yaw:.42});Z_AT.screen=[2.35,-1.2];
AT.live=[0,0];
/* the board above the tree shows the post you are on, or the one you are writing */
function boardPost(c){const s=UI.stack.length&&UI.top;if(s&&s.name==='compose'){const a=s.args;return{id:'draft',who:a.anon?'':'You',anon:a.anon,type:a.type,body:a.body||TYPES[a.type][2],ago:'not posted yet',reactions:{},comments:[],photos:a.photos,verse:a.verse};}
  if(focus==='updates'&&!s&&c.posts.length){const l=feedList(c);return l[upAt%l.length];}return null;}
const BOARD={cv:document.createElement('canvas')};
DRAW.live=(c,S)=>{drawFx(c);const p=boardPost(c),[x,z]=AT.updates;
  if(p){const y=3.75+sin(T*1.4)*.04,moving=p.type==='prayer'&&(p.prayed||p.praying)?Math.floor(T*6)%4:0;D(BOX,M(null,x+.6,y,z+1.02,0,.5,0,1.72,1.12,.05),'#5d3d27');picture(M(null,x+.63,y,z+1.09,0,.5,0),'post'+JSON.stringify([c.id,p,PIC_IM[0].complete,moving]),3.3,2.1,(g,W,H)=>paintPostSlide(g,W,H,c,p,p.id==='draft'?TYPES[p.type][0]:'',9),{px:[900,573],em:.94});}
  const lit=UI.stack.length&&['updates','thread'].includes(UI.top.name)?UI.top.args.on||UI.top.args.id:p?.id,h=lit&&hung(c,S).find(h=>h.p.id===lit);
  if(h&&(focus==='updates'))D(RING,M(null,...h.at,0,.5,0,.32+sin(T*5)*.04,.32,.6),'#fff2b0',{em:1,noCast:true});
  if(focus==='people'&&!UI.stack.length&&others(c).length){const i=whoAt%others(c).length,[px,pz]=arcPos(c,i);S.waved=others(c)[i].n;D(RING,M(null,px,.06,pz,PI/2,0,0,.46+sin(T*4)*.04,.46,.6),'#ffd15c',{em:1,noCast:true});}};
