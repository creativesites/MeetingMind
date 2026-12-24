/* The layer above the world: a stack of screens, the way in and out of them, and the parts they share. */
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const I2={menu:'<path d="M4 7h16M4 12h16M4 17h10"/>',lock:'<rect x="5" y="11" width="14" height="9" rx="2.5"/><path d="M8 11V8a4 4 0 0 1 8 0v3M12 14.500v2"/>',back:'<path d="M15 5l-7 7 7 7M8 12h12"/>',close:'<path d="M6 6l12 12M18 6L6 18"/>',left:'<path d="M15 5l-7 7 7 7"/>',right:'<path d="M9 5l7 7-7 7"/>',
  shelf:'<path d="M5 4v16M9 4v16M14 5l5 15M3 20h18"/>',tune:'<path d="M4 7h10M18 7h2M4 17h2M10 17h10"/><circle cx="16" cy="7" r="2"/><circle cx="8" cy="17" r="2"/>',
  pen:'<path d="M4 20l4-1 11-11-3-3L5 16zM14 7l3 3"/>',check:'<path d="M5 12.500l4.500 4.500L19 7.500"/>',plus:'<path d="M12 5v14M5 12h14"/>',play:'<path d="M8 5l11 7-11 7z"/>',pause:'<path d="M9 5v14M15 5v14"/>',
  shuffle:'<path d="M3 7h4l10 10h4M3 17h4l3-3M14 10l3-3h4M18 4l3 3-3 3M18 14l3 3-3 3"/>',search:'<circle cx="11" cy="11" r="6"/><path d="M16 16l4 4"/>',more:'<path d="M5 12h.01M12 12h.01M19 12h.01"/>',
  camera:'<path d="M4 8h4l1.500-2.500h5L16 8h4v11H4z"/><circle cx="12" cy="13" r="3.200"/>',image:'<path d="M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4"/><circle cx="9" cy="9" r="1.500"/>',video:'<path d="M3 7h12v10H3zM15 11l6-3v8l-6-3"/>',
  doodle:'<path d="M3 17c3-6 6-9 7-6s-2 7 1 7 4-8 7-8 1 5 3 5"/>',pin:'<path d="M12 21s7-6 7-12a7 7 0 0 0-14 0c0 6 7 12 7 12z"/><circle cx="12" cy="9" r="2.500"/>',weather:'<circle cx="12" cy="12" r="4"/><path d="M12 3v2M12 19v2M3 12h2M19 12h2M6 6l1.500 1.500M16.500 16.500L18 18M18 6l-1.500 1.500M7.500 16.500L6 18"/>',
  song:'<path d="M9 18V5l10-2v13"/><circle cx="6.500" cy="18" r="2.500"/><circle cx="16.500" cy="16" r="2.500"/>',ticket:'<path d="M3 7h18v3a2 2 0 0 0 0 4v3H3v-3a2 2 0 0 0 0-4zM14 7v10"/>',send:'<path d="M4 12l16-8-6 16-3-6z"/>',trash:'<path d="M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13"/>',upload:'<path d="M12 16V4M7 9l5-5 5 5M4 20h16"/>',chat:'<path d="M4 5h16v11H9l-5 4z"/>',book:'<path d="M12 6C10 4.500 6.500 4 3.500 5v13c3-1 6.500-.5 8.500 1 2-1.500 5.500-2 8.500-1V5c-3-1-6.500-.5-8.500 1zM12 6v13"/>'};
const icon=n=>I2[n]?`<svg viewBox="0 0 24 24" aria-hidden="true">${I2[n]}</svg>`:ic(n);
/* a button: what it does, its argument, its words, and a look */
const B=(act,label,o={})=>`<button class="b ${o.k||''}" data-do="${act}"${o.x!=null?` data-x="${esc(o.x)}"`:''}${o.a?` aria-label="${esc(o.a)}"`:''}${o.p!=null?` aria-pressed="${o.p}"`:''}>${o.i?icon(o.i):''}${label?`<span>${label}</span>`:''}</button>`;
const bar=(title,right='',o={})=>`<header class="bar2">${B('back','',{k:'ib',i:o.close?'close':'back',a:o.close?'Close':'Back'})}<h1>${title}</h1>${right}</header>`;
const toggle=(act,x,on,title,line)=>`<div class="tog"><div><b>${title}</b><small>${line}</small></div><button class="sw" role="switch" aria-checked="${on}" aria-label="${esc(title)}" data-do="${act}" data-x="${x}"><i></i></button></div>`;

const SCREENS={},DO={};
const UI={stack:[],guard:false,ignore:false,origin:null,onClose:null,
  get top(){return this.stack[this.stack.length-1];},
  el:()=>document.getElementById('screens'),
  /* open a screen. from = the point in the world it grows out of */
  go(name,args={},o={}){const l=this.el(),first=!this.stack.length,node=document.createElement('section');
    node.className='scr';node.setAttribute('role','dialog');node.setAttribute('aria-modal','true');
    const s={name,args,node,timers:[],off:[]};this.at=performance.now();
    if(o.replace&&!first)this.drop();
    this.stack.push(s);l.appendChild(node);l.classList.add('on');document.getElementById('ui').inert=true;this.paint(s,true);
    if(first){this.origin=o.from||null;try{history.pushState({scr:1},'');this.guard=true;}catch(e){}}
    if(!REDUCED&&!o.plain){if(first&&this.origin){const[x,y]=this.origin;node.animate([{clipPath:`circle(0px at ${x}px ${y}px)`,filter:'brightness(1.5)'},{clipPath:`circle(130% at ${x}px ${y}px)`,filter:'brightness(1)'}],{duration:620,easing:'cubic-bezier(.3,.7,.3,1)'});}
      else node.animate([{opacity:0,transform:'translateY(26px)'},{opacity:1,transform:'none'}],{duration:320,easing:'cubic-bezier(.2,.8,.3,1)'});}
    node.querySelector('h1,h2,button')?.focus?.({preventScroll:true});return s;},
  replace(name,args,o={}){return this.go(name,args,{...o,replace:true});},
  paint(s=this.top,fresh=false){if(!s)return;const def=SCREENS[s.name],old=s.node.querySelector('.body'),y=old?.scrollTop||0;
    const a=document.activeElement,key=!fresh&&s.node.contains(a)&&a.dataset.do?`[data-do="${a.dataset.do}"]${a.dataset.x!=null?`[data-x="${CSS.escape(a.dataset.x)}"]`:''}`:null;
    s.off.splice(0).forEach(f=>f());s.node.dataset.theme=def.theme||'paper';s.node.dataset.name=s.name;s.node.innerHTML=def.view(s.args,s);
    const body=s.node.querySelector('.body');if(body&&!fresh)body.scrollTop=y;def.bind?.(s.node,s.args,s,fresh);if(key)s.node.querySelector(key)?.focus({preventScroll:true});},
  drop(){const s=this.stack.pop();if(!s)return;s.timers.forEach(clearTimeout);s.off.forEach(f=>f());s.node.remove();},
  /* close the top screen */
  pop(){const s=this.stack.pop();if(!s)return;this.at=performance.now();s.timers.forEach(clearTimeout);s.off.forEach(f=>f());const n=s.node;
    const last=!this.stack.length;if(!last)this.paint(this.top);
    const done=()=>{n.remove();if(!this.stack.length)this.el().classList.remove('on');};
    if(REDUCED)done();else{const o=last&&this.origin;n.style.pointerEvents='none';const an=o?n.animate([{clipPath:`circle(130% at ${o[0]}px ${o[1]}px)`},{clipPath:`circle(0px at ${o[0]}px ${o[1]}px)`}],{duration:440,easing:'cubic-bezier(.6,0,.7,.4)'}):n.animate([{opacity:1,transform:'none'},{opacity:0,transform:'translateY(22px)'}],{duration:220});an.onfinish=done;setTimeout(done,600);}
    if(last){document.getElementById('ui').inert=false;this.onClose?.();}},
  back(){const s=this.top;if(!s)return;if(SCREENS[s.name].back?.(s)===true)return;this.pop();this.unguard();},
  unguard(){if(!this.stack.length&&this.guard){this.guard=false;this.ignore=true;history.back();}},
  closeAll(then){while(this.stack.length>1)this.drop();if(this.stack.length)this.pop();this.unguard();if(then)setTimeout(then,REDUCED?80:460);},
  later(fn,ms){const s=this.top;if(s)s.timers.push(setTimeout(fn,ms));},
  toast(t){const e=document.getElementById('toast');e.textContent=t;e.classList.add('on');clearTimeout(this.tt);this.tt=setTimeout(()=>e.classList.remove('on'),2400);},
  /* a sheet over the top screen */
  sheet(html,bind){const s=this.top;if(!s)return;s.node.querySelector('.sheetwrap')?.remove();const w=document.createElement('div');w.className='sheetwrap';w.innerHTML=`<div class="scrim" data-do="shutSheet"></div><div class="sheet2">${html}</div>`;s.node.appendChild(w);bind?.(w);return w;}};
/* a field marked data-f keeps its words in the screen's arguments */
document.addEventListener('input',e=>{const f=e.target.dataset?.f;if(f&&UI.top)UI.top.args[f]=e.target.value;});
DO.back=()=>UI.back();DO.shutSheet=()=>UI.top?.node.querySelector('.sheetwrap')?.remove();
addEventListener('popstate',()=>{if(UI.ignore){UI.ignore=false;return;}if(UI.stack.length){UI.guard=false;const s=UI.top;if(SCREENS[s.name].back?.(s)!==true)UI.pop();if(UI.stack.length){history.pushState({scr:1},'');UI.guard=true;}}});
addEventListener('keydown',e=>{if(e.key==='Escape'&&UI.stack.length){const w=UI.top.node.querySelector('.sheetwrap');w?w.remove():UI.back();}});
document.addEventListener('click',e=>{const b=e.target.closest('#screens [data-do]');if(!b)return;const fn=DO[b.dataset.do];if(fn)fn(b.dataset.x,b,UI.top);});
/* shrink a chosen picture before keeping it */
function shrink(file,max=480){return new Promise((ok,no)=>{const url=URL.createObjectURL(file),im=new Image();im.onload=()=>{const k=Math.min(1,max/Math.max(im.width,im.height)),c=document.createElement('canvas');c.width=im.width*k;c.height=im.height*k;c.getContext('2d').drawImage(im,0,0,c.width,c.height);URL.revokeObjectURL(url);ok(c.toDataURL('image/jpeg',.8));};im.onerror=no;im.src=url;});}
function pickFile(accept,then){const i=document.createElement('input');i.type='file';i.accept=accept;i.onchange=()=>i.files[0]&&then(i.files[0]);i.click();}
const reduceStep=()=>REDUCED?0:1;
