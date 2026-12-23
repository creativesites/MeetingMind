/* One small store for Work. The town and every screen read from it. Sample data; nothing leaves the page. */
const DAY=864e5,WD=['sunday','monday','tuesday','wednesday','thursday','friday','saturday'];
const iso=d=>new Date(d-d.getTimezoneOffset()*6e4).toISOString().slice(0,10);
const TODAY=iso(new Date()),plus=n=>iso(new Date(Date.now()+n*DAY)),diff=s=>Math.round((new Date(s+'T12:00')-new Date(TODAY+'T12:00'))/DAY);
const when=s=>{if(!s)return 'No date';const d=diff(s);return d===0?'Today':d===1?'Tomorrow':d===-1?'Yesterday':d<0?-d+' days late':d<7?new Date(s+'T12:00').toLocaleDateString('en-GB',{weekday:'long'}):new Date(s+'T12:00').toLocaleDateString('en-GB',{day:'numeric',month:'short'});};
const DIALS={watch:['Watch','Every change to the page waits for your tap.'],propose:['Propose','Zuri prepares changes. You approve them.'],safe:['Safe things','New things go on the page at once, with Undo.']};
const fill=t=>t.replace(/\{([+-]\d+)\}/g,(m,n)=>new Date(Date.now()+ +n*DAY).toLocaleDateString('en-GB',{day:'numeric',month:'long'}));
/* Only what a person did is stored. The page itself is rebuilt from the notes every time. */
const DB={key:'work-town-v2c',d:null,cur:null,
  load(){try{this.d=JSON.parse(localStorage.getItem(this.key));}catch(e){}if(!this.d?.by)this.d={who:'dev',by:{},size:17,chosen:false};this.use(this.d.who);},
  fresh(who){const w=WHO[who];return {projects:w.projects.map(p=>({...p,due:plus(p.due)})),people:w.people,meetings:w.meetings.map(m=>({...m,talk:fill(m.talk)})),notes:w.sources.map(n=>({...n,text:fill(n.text)})),
    over:{},added:[],hidden:{},picks:{},prefs:{},agenda:{},feed:[],pasteUsed:12,wrapped:false,streak:6,seq:100,read:{}};},
  use(who){this.d.who=who;this.cur=this.d.by[who]??=this.fresh(who);rebuild();if(!this.cur.seeded)seedNews();this.save();},
  save(){try{const by={};for(const k in this.d.by){const{items,org,...keep}=this.d.by[k];by[k]=keep;}localStorage.setItem(this.key,JSON.stringify({...this.d,by}));}catch(e){this.full=true;}},
  reset(){this.d.by={};this.use(this.d.who);}};
const W=()=>DB.cur;
/* the newest note of the first project counts as not looked at yet, so the street has something to show */
function seedNews(){const d=DB.cur;d.seeded=true;const p=d.projects[0],n=d.notes.filter(x=>x.project===p.id).sort((a,b)=>a.ago-b.ago)[0];
  const got=d.items.filter(i=>i.project===p.id&&i.ref?.s===n.id);if(got.length)(d.changed??={})[p.id]={note:n.id,title:n.title,seen:false,added:got.length,settled:0,lines:got.slice(0,4).map(i=>i.title)};}
function rebuild(){const d=DB.cur;d.org={};const items=[];
  for(const p of d.projects){const o=d.org[p.id]=organise(d.notes.filter(n=>n.project===p.id).map(n=>n.frozen!=null?{...n,text:n.frozen}:n),d.people);
    for(const it of o.items){if(d.hidden[it.id])continue;items.push({project:p.id,pr:0,due:null,owner:'me',to:null,doneAt:it.done?plus(-3):null,src:'From '+o.read.find(r=>r.src.id===it.ref.s).src.title+', “'+it.ref.at+'”',...it,...d.over[it.id]});}
    p.where=o.summary?.text||'Nothing to go on yet. Add a note.';}
  d.items=items.concat(d.added.map(a=>({...a,...d.over[a.id]})));}
const proj=id=>W().projects.find(p=>p.id===id),person_=id=>W().people.find(p=>p.id===id),item=id=>W().items.find(i=>i.id===id);
const first=id=>id==='me'?'You':person_(id)?.name.split(' ')[0]||'Someone';
const tasks=(f=()=>true)=>W().items.filter(i=>i.type==='task'&&f(i));
const openT=f=>tasks(i=>!i.done&&(!f||f(i))).sort((a,b)=>(a.due||'9999').localeCompare(b.due||'9999')||(a.pr||9)-(b.pr||9));
const late=i=>i.due&&diff(i.due)<0;
const iOwe=()=>openT(i=>i.owner==='me'&&i.to),owedMe=()=>openT(i=>i.owner!=='me');
const stats=id=>{const t=tasks(i=>i.project===id),done=t.filter(i=>i.done).length,over=t.filter(i=>!i.done&&late(i)),q=W().items.filter(i=>i.project===id&&i.type==='question'&&!i.done);
  const health=over.length>1?'risk':over.length||q.length>1?'watch':'good';
  return {total:t.length,done,pct:t.length?done/t.length:0,open:t.length-done,over,q,health,why:over.length?`${over.length} late: ${over[0].title.toLowerCase()}`:q.length?`${q.length} open question${q.length>1?'s':''}`:'Nothing late'};};
const HEALTH={good:['#3f9a52','On track'],watch:['#e8a33a','Watch'],risk:['#d9453b','At risk']};
const nextMeet=()=>W().meetings.find(m=>m.state==='next')||W().meetings.find(m=>m.state==='later');
/* ---------- changes, always undoable ---------- */
/** What a project has to show from the street: unseen news, plus anything its notes still disagree on. */
const newsOf=pid=>{const c=W().changed?.[pid],fresh=c&&!c.seen;return {added:fresh?c.added||0:0,settled:fresh?c.settled||0:0,fresh:!!fresh,
  clash:W().org[pid].facts.filter(f=>f.values.length>1&&W().picks[pid+f.key]==null).length};};
const newsLine=n=>[n.added&&`${n.added} new`,n.settled&&`${n.settled} settled`,n.clash&&`${n.clash} to decide`].filter(Boolean).join(' · ')||(n.fresh?'A note changed it':'');
const nid=()=>'x'+(++W().seq);
function apply(changes,text,project){const d=W(),ops=[];
  for(const c of changes){if(c.add){const it={id:nid(),project,due:null,owner:'me',to:null,done:false,pr:0,src:'Added by you',doneAt:null,...c.add};d.added.push(it);ops.push({add:it.id});}
    else if(c.set){ops.push({set:c.set,prev:d.over[c.set]||null});d.over[c.set]={...d.over[c.set],...c.to};}}
  const f={id:nid(),project,text,at:'Just now',ops,undone:false};if(text)d.feed.unshift(f);rebuild();DB.save();return f;}
function undo(id){const d=W(),f=d.feed.find(x=>x.id===id);if(!f||f.undone)return;for(const o of[...f.ops].reverse()){if(o.add)d.added=d.added.filter(i=>i.id!==o.add);else if(o.hide)for(const k of o.hide)d.hidden[k]=1;else if(o.set){if(o.prev)d.over[o.set]=o.prev;else delete d.over[o.set];}}f.undone=true;delete d.changed?.[f.project];rebuild();DB.save();}
/* ---------- reading plain words: quick add and paste ---------- */
function parseWhen(s){const t=s.toLowerCase();let due=null,hit=null,m;
  if(m=t.match(/\b(today|tonight)\b/)){due=TODAY;hit=m[0];}else if(m=t.match(/\btomorrow\b/)){due=plus(1);hit=m[0];}else if(m=t.match(/\bnext week\b/)){due=plus(7);hit=m[0];}
  else if(m=t.match(/\bin (\d{1,2}) days?\b/)){due=plus(+m[1]);hit=m[0];}
  else if(m=t.match(/\b(?:on |by |next )?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b/)){due=plus((WD.indexOf(m[1])-new Date().getDay()+7)%7||7);hit=m[0];}
  const tm=t.match(/\b(?:at )?(\d{1,2})(?::(\d\d))?\s?(am|pm)\b/)||t.match(/\b(?:at )?([01]?\d|2[0-3]):([0-5]\d)\b/);
  return {due:due||(tm?TODAY:null),hit,time:tm?tm[0].replace(/^at /,''):null,timeHit:tm?.[0]};}
const findProject=s=>{const t=s.toLowerCase();return W().projects.find(p=>t.includes(p.id)||t.includes(p.short.toLowerCase())||p.name.toLowerCase().split(/[^a-z]+/).some(w=>w.length>3&&!['mobile','year','report','second'].includes(w)&&new RegExp('\\b'+w+'\\b').test(t)));};
const findPerson=s=>W().people.find(p=>new RegExp('(^|[^a-z])@?'+p.name.split(' ')[0]+'\\b','i').test(s));
function parseQuick(s){const w=parseWhen(s);let title=s;const tag=s.match(/#(\w+)/),pr=s.match(/!([1-4])\b/),at=s.match(/@(\w+)/);
  const project=tag?findProject(tag[1])||W().projects.find(p=>p.short.toLowerCase().startsWith(tag[1].toLowerCase())):findProject(s);
  const who=at?W().people.find(p=>p.name.toLowerCase().startsWith(at[1].toLowerCase())):findPerson(s);
  for(const x of[tag&&project&&tag[0],pr?.[0],at&&who&&at[0],w.hit,w.timeHit])if(x)title=title.replace(new RegExp(x.replace(/[.*+?^${}()|[\]\\]/g,'\\$&'),'i'),'');
  title=title.replace(/\s+/g,' ').trim();return {title:title?title[0].toUpperCase()+title.slice(1):'',due:w.due,time:w.time,pr:pr?+pr[1]:0,project:project?.id||null,who:who?.id||null};}
