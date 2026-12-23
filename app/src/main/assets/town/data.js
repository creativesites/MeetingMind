/* The town's data, from the app. places.js and app.js read the same names they read in the approved
   design (design/work-world-v2); here they come from TownHost instead of sample data. */
'use strict';
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const HOST=window.TownHost||{data:()=>'{}',open(){}};
const icon=n=>ic(n)||'';
const HEALTH={good:['#3f9a52','On track'],risk:['#e8a33a','To decide'],late:['#d9453b','Late']};
const COLORS=['#4f8fd8','#e0655f','#3f9a52','#8a66cc','#f2a33a','#2f8f9a'],CLOTHES=['#2f8f6b','#4f8fd8','#8a66cc','#c9744f','#2f6f9f'];
let D_={},W_=null,TODAY='';
const iso=d=>{const z=new Date(d.getTime()-d.getTimezoneOffset()*6e4);return z.toISOString().slice(0,10);};
const plus=n=>{const d=new Date(TODAY+'T12:00');d.setDate(d.getDate()+n);return iso(d);};
const diff=day=>Math.round((new Date(day+'T12:00')-new Date(TODAY+'T12:00'))/864e5);
const when=day=>!day?'No date':diff(day)===0?'Today':diff(day)===1?'Tomorrow':diff(day)===-1?'Yesterday':diff(day)<0?-diff(day)+' days late':new Date(day+'T12:00').toLocaleDateString('en-GB',{weekday:'short',day:'numeric',month:'short'});
function load(){try{D_=JSON.parse(HOST.data()||'{}');}catch(e){D_={};}
  TODAY=iso(new Date());
  const projects=(D_.projects||[]).map((p,i)=>({...p,color:p.color||COLORS[i%COLORS.length]}));
  W_={projects:projects.length?projects:[{id:'',name:'Your first project',short:'NEW',color:COLORS[0],ghost:true,done:0,total:0,pct:0,health:'good',why:''}],
    empty:!projects.length,
    tasks:(D_.tasks||[]).map(t=>({...t,owner:t.person||'me',to:t.person?null:t.project})),
    people:(D_.people||[]).map((p,i)=>({...p,dress:CLOTHES[i%CLOTHES.length]})),
    meetings:D_.meeting?[D_.meeting]:[],
    notes:(D_.notes||[]).map(n=>({...n,text:n.words,from:n.from||'',ago:0})),
    streak:D_.streak||0,wrapped:!D_.wrap,locked:false};}
load();
const W=()=>W_;
const proj=id=>W().projects.find(p=>p.id===id)||(id?W().projects[0]:undefined);
const person_=id=>W().people.find(p=>p.id===id)||{id,name:id||'',dress:CLOTHES[0]};
const first=id=>!id?'':(W().people.find(p=>p.id===id)?.name||proj(id)?.short||id).split(' ')[0];
const tasks=f=>W().tasks.filter(f);
const openT=f=>W().tasks.filter(t=>!t.done&&(!f||f(t)));
const late=t=>!t.done&&!!t.due&&diff(t.due)<0;
const byDue=(a,b)=>(a.due||'9999').localeCompare(b.due||'9999');
const iOwe=()=>openT(t=>t.owner==='me').sort(byDue);
const owedMe=()=>openT(t=>t.owner!=='me').sort(byDue);
const stats=id=>{const p=proj(id)||W().projects[0];return {pct:p.pct||0,done:p.done||0,total:p.total||0,health:HEALTH[p.health]?p.health:'good',why:p.why||'',over:openT(t=>t.project===id&&late(t))};};
const nextMeet=()=>W().meetings[0];
const lastDone=()=>D_.wrap||null;
const wordCount=x=>typeof x==='number'?x:String(x||'').trim().split(/\s+/).filter(Boolean).length;
const newsOf=id=>{const p=proj(id)||{};return {added:p.added||0,settled:p.settled||0,clash:p.clash||0,fresh:!!p.fresh};};
const newsLine=n=>[n.added&&n.added+' new',n.settled&&n.settled+' settled',n.clash&&n.clash+' to decide'].filter(Boolean).join(' · ');
const needs=()=>{const out=[];
  for(const p of W().projects)if(p.clash)out.push({t:'Your notes disagree',s:p.name,c:'#e8a33a',go:['project',p.id]});
  for(const t of openT(late).sort(byDue))out.push({t:t.title,s:(t.owner==='me'?'Yours':first(t.owner)+' owes you')+' · '+when(t.due),c:'#d9453b',go:['task',t.id]});
  for(const p of W().projects)if(p.fresh&&!p.clash)out.push({t:'What changed in '+p.name,s:newsLine(newsOf(p.id))||'Open the house to read it',c:'#f2b21f',go:['project',p.id]});
  return out;};
const resumeNote=()=>W().notes[0];
/* every tap that leaves the town is the app's to answer */
const go=(route,arg)=>HOST.open(route,arg==null?'':String(arg));
const UI={stack:[],at:0,onClose:null,go:(name,a={})=>go(name,a.id),toast(t){const e=document.getElementById('toast');e.textContent=t;e.classList.add('on');clearTimeout(this.tt);this.tt=setTimeout(()=>e.classList.remove('on'),2400);}};
const openProject=id=>go(id?'project':'add',id),openTask=id=>go('task',id),openCommand=()=>go('add'),openBrief=()=>go('brief'),openNote=id=>go('note',id),openAdd=()=>go('add');
