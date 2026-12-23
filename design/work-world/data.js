/* One small store for Work. The town and every screen read from it. Sample data; nothing leaves the page. */
const DAY=864e5,WD=['sunday','monday','tuesday','wednesday','thursday','friday','saturday'];
const iso=d=>new Date(d-d.getTimezoneOffset()*6e4).toISOString().slice(0,10);
const TODAY=iso(new Date()),plus=n=>iso(new Date(Date.now()+n*DAY)),diff=s=>Math.round((new Date(s+'T12:00')-new Date(TODAY+'T12:00'))/DAY);
const when=s=>{if(!s)return 'No date';const d=diff(s);return d===0?'Today':d===1?'Tomorrow':d===-1?'Yesterday':d<0?-d+' days late':d<7?new Date(s+'T12:00').toLocaleDateString('en-GB',{weekday:'long'}):new Date(s+'T12:00').toLocaleDateString('en-GB',{day:'numeric',month:'short'});};
const DIALS={watch:['Watch','Every change waits for your tap.'],propose:['Propose','Zuri prepares changes. You approve them.'],safe:['Safe things','New items are filed at once, with Undo. Edits still wait.']};
function seedData(){
  const P=(id,name,short,color,goal,where,dial,due)=>({id,name,short,color,goal,where,dial,due,locked:false});
  const H=(id,name,role,dress,hat)=>({id,name,role,dress,hat});
  let n=0;const X=(type,project,title,o={})=>({id:'i'+(++n),type,project,title,due:null,owner:'me',to:null,done:false,pr:0,src:null,doneAt:null,...o});
  return {
    projects:[P('harbor','Harbor Clinic bookings','HARBOR','#e0655f','Patients book online by the end of the month.','The booking flow works. SMS reminders are the last big piece, and the clinic has not signed off the wording.','propose',plus(12)),
      P('acme','Acme rebrand','ACME','#4f8fd8','A new identity that sales can use in March.','Logo and colour are agreed. The deck template is being built.','safe',plus(34)),
      P('raise','Pre-seed raise','RAISE','#8a66cc','Close the round before the runway gets short.','Six investors contacted, two second meetings. The numbers page needs refreshing.','watch',plus(48)),
      P('app','Mobile app v2','APP V2','#3f9a52','Ship the new onboarding.','Design is done. Build is about half way.','propose',plus(21))],
    people:[H('maya','Maya Okafor','Clinic manager','#2f8f6b',null),H('tom','Tom Reyes','Designer','#4f8fd8','#d9b46a'),H('priya','Priya Nair','Investor, Fern Capital','#8a66cc',null),H('sam','Sam Lee','Developer','#f2a33a','#e0655f'),H('lena','Lena Fischer','Acme, head of sales','#e0655f',null)],
    items:[
      X('task','harbor','Send Maya the SMS wording',{due:plus(-2),to:'maya',pr:1,src:'“I’ll send you the wording on Monday.” Harbor sync'}),
      X('task','harbor','Confirm the clinic’s opening hours',{owner:'maya',to:'me',due:plus(-1),src:'“I’ll check the hours with reception.” Harbor sync'}),
      X('task','harbor','Test booking on an old Android phone',{due:plus(2)}),
      X('task','harbor','Set up the SMS provider',{owner:'sam',due:plus(4)}),
      X('task','harbor','Booking form',{done:true,doneAt:plus(-3)}),X('task','harbor','Calendar sync',{done:true,doneAt:plus(-1)}),
      X('decision','harbor','Reminders go by SMS, not email',{src:'Harbor sync, last week'}),
      X('question','harbor','Who approves the reminder wording?'),
      X('task','acme','Share the deck template with Lena',{due:TODAY,to:'lena',pr:2}),
      X('task','acme','Export logo files',{owner:'tom',due:plus(3)}),X('task','acme','Pick the two brand colours',{done:true,doneAt:plus(-4)}),X('task','acme','Logo round two',{done:true,doneAt:plus(-2)}),
      X('decision','acme','Keep the old name; change the mark only'),
      X('task','raise','Update the numbers page',{due:plus(1),to:'priya',pr:1}),
      X('task','raise','Intro to Fern’s platform partner',{owner:'priya',to:'me',due:plus(5)}),
      X('task','raise','Write the one-page memo',{due:plus(6)}),X('task','raise','Build the investor list',{done:true,doneAt:plus(-5)}),
      X('question','raise','How much runway do we show: 9 or 12 months?'),
      X('task','app','Wire up the new sign-in screen',{due:plus(1),pr:2}),X('task','app','Draw the empty states',{owner:'tom',due:plus(-3)}),
      X('task','app','Onboarding design',{done:true,doneAt:plus(-6)}),X('task','app','Crash reporting',{done:true,doneAt:plus(-2)}),
      X('decision','app','No account needed to try the app')],
    meetings:[{id:'m1',title:'Harbor sync',project:'harbor',day:0,time:'10:30',who:['maya','sam'],state:'next'},
      {id:'m2',title:'Deck review with Acme',project:'acme',day:0,time:'15:00',who:['lena','tom'],state:'later'},
      {id:'m3',title:'Fern Capital, second call',project:'raise',day:1,time:'09:15',who:['priya'],state:'later'}],
    notes:[{id:'n1',project:'harbor',title:'Harbor sync, last week',body:'Reminders go by SMS. Maya checks the hours with reception. I send the wording on Monday.',date:plus(-7)},
      {id:'n2',project:'raise',title:'What Priya asked',body:'Retention after month two. Cost to serve one clinic. Who else is on the round.',date:plus(-3)},
      {id:'n3',project:'acme',title:'Lena on tone',body:'Calm, not corporate. Sales need one slide that explains the change.',date:plus(-2)},
      {id:'n4',project:'app',title:'Onboarding ideas',body:'Show the value first. Ask for the account last.',date:plus(-9)}],
    feed:[{id:'f0',project:'acme',text:'Filed 2 tasks from the deck paste',at:'Yesterday',ops:[],undone:false}],
    agenda:{},pages:[],pasteUsed:12,planned:null,wrapped:false,streak:6,seq:100};
}
const DB={d:null,key:'work-town-v1',
  load(){try{this.d=JSON.parse(localStorage.getItem(this.key));}catch(e){}if(!this.d?.projects)this.d=seedData();},
  save(){try{localStorage.setItem(this.key,JSON.stringify(this.d));}catch(e){}},
  reset(){this.d=seedData();this.save();}};
DB.load();
const W=()=>DB.d;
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
const findings=()=>[{k:'f1',type:'decision',title:'SMS reminders go out 24 hours before',src:'“Let’s do a day before, not two hours.” Maya'},
  {k:'f2',type:'task',title:'Send the provider’s price sheet to Maya',due:plus(1),owner:'me',to:'maya',src:'“Can you send me what it costs?” Maya'},
  {k:'f3',type:'task',title:'Try two-way replies with the SMS provider',due:plus(3),owner:'sam',src:'“I’ll have a go on Thursday.” Sam'},
  {k:'f4',type:'question',title:'Do patients need to confirm by reply?',src:'Raised at 24:10, not settled'}];

/* ---------- changes, always undoable ---------- */
const nid=()=>'x'+(++W().seq);
function apply(changes,text,project){
  const ops=[];for(const c of changes){
    if(c.add){const it={id:nid(),project,due:null,owner:'me',to:null,done:false,pr:0,src:null,doneAt:null,...c.add};
      if(it.type==='note'){W().notes.unshift({id:it.id,project:it.project,title:it.title,body:it.body||it.title,date:TODAY});ops.push({note:it.id});}else{W().items.push(it);ops.push({add:it.id});}}
    else if(c.set){const it=item(c.set);if(!it)continue;const prev={};for(const k in c.to)prev[k]=it[k];Object.assign(it,c.to);ops.push({set:c.set,prev});}}
  const f={id:nid(),project,text,at:'Just now',ops,undone:false};if(text)W().feed.unshift(f);DB.save();return f;}
function undo(id){const f=W().feed.find(x=>x.id===id);if(!f||f.undone)return;for(const o of[...f.ops].reverse()){if(o.add)W().items=W().items.filter(i=>i.id!==o.add);else if(o.note)W().notes=W().notes.filter(n=>n.id!==o.note);else Object.assign(item(o.set)||{},o.prev);}f.undone=true;DB.save();}

/* ---------- reading plain words: quick add and paste ---------- */
function parseWhen(s){const t=s.toLowerCase();let due=null,hit=null,m;
  if(m=t.match(/\b(today|tonight)\b/)){due=TODAY;hit=m[0];}else if(m=t.match(/\btomorrow\b/)){due=plus(1);hit=m[0];}else if(m=t.match(/\bnext week\b/)){due=plus(7);hit=m[0];}
  else if(m=t.match(/\bin (\d{1,2}) days?\b/)){due=plus(+m[1]);hit=m[0];}
  else if(m=t.match(/\b(?:on |by |next )?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b/)){due=plus((WD.indexOf(m[1])-new Date().getDay()+7)%7||7);hit=m[0];}
  const tm=t.match(/\b(?:at )?(\d{1,2})(?::(\d\d))?\s?(am|pm)\b/)||t.match(/\b(?:at )?([01]?\d|2[0-3]):([0-5]\d)\b/);
  return {due:due||(tm?TODAY:null),hit,time:tm?tm[0].replace(/^at /,''):null,timeHit:tm?.[0]};}
const findProject=s=>{const t=s.toLowerCase();return W().projects.find(p=>t.includes(p.id)||t.includes(p.short.toLowerCase())||p.name.toLowerCase().split(' ').some(w=>w.length>3&&!['mobile'].includes(w)&&new RegExp('\\b'+w+'\\b').test(t)));};
const findPerson=s=>W().people.find(p=>new RegExp('(^|[^a-z])@?'+p.name.split(' ')[0]+'\\b','i').test(s));
function parseQuick(s){const w=parseWhen(s);let title=s;const tag=s.match(/#(\w+)/),pr=s.match(/!([1-4])\b/),at=s.match(/@(\w+)/);
  const project=tag?findProject(tag[1])||W().projects.find(p=>p.short.toLowerCase().startsWith(tag[1].toLowerCase())):findProject(s);
  const who=at?W().people.find(p=>p.name.toLowerCase().startsWith(at[1].toLowerCase())):findPerson(s);
  for(const x of[tag&&project&&tag[0],pr?.[0],at&&who&&at[0],w.hit,w.timeHit])if(x)title=title.replace(new RegExp(x.replace(/[.*+?^${}()|[\]\\]/g,'\\$&'),'i'),'');
  title=title.replace(/\s+/g,' ').trim();return {title:title?title[0].toUpperCase()+title.slice(1):'',due:w.due,time:w.time,pr:pr?+pr[1]:0,project:project?.id||null,who:who?.id||null};}
/** A deliberately simple reader for the preview. In the app this is Zuri, in the cloud. */
function readPaste(text,fallback){
  const lines=text.split(/\n+|(?<=[.?!])\s+/).map(l=>l.replace(/^[\s\-*•\d.)\[\]]+/,'').trim()).filter(l=>l.length>5).slice(0,14);
  const project=findProject(text)?.id||fallback||W().projects[0].id,out=[],rest=[];
  for(const l of lines){const src='“'+(l.length>90?l.slice(0,88)+'…':l)+'”',who=findPerson(l),w=parseWhen(l),title=l.replace(/[.!]+$/,'');
    const dup=openT(i=>i.project===project).find(i=>{const a=i.title.toLowerCase().split(/\W+/).filter(x=>x.length>2&&!['the','and','for','with'].includes(x));return a.length&&a.filter(x=>l.toLowerCase().includes(x)).length>=Math.max(2,a.length*.5);});
    if(dup&&/\b(done|sent|finished|shipped|fixed)\b/i.test(l))out.push({label:'Close task',type:'edit',title:dup.title,src,change:{set:dup.id,to:{done:true,doneAt:TODAY}}});
    else if(/\?$/.test(l))out.push({label:'Question',type:'question',title:l,src,change:{add:{type:'question',title:l,project,src}}});
    else if(/\b(decided|agreed|approved|we(’|'| wi)ll go with|going with|settled on)\b/i.test(l))out.push({label:'Decision',type:'decision',title,src,change:{add:{type:'decision',title,project,src}}});
    else if(/\b(will|i’ll|i'll|need to|needs to|todo|to do|action|send|follow up|call|email|draft|fix|review|book|by (mon|tues|wednes|thurs|fri)|tomorrow|next week)\b/i.test(l)){
      const mine=!who||!new RegExp('^'+who.name.split(' ')[0]+'\\b','i').test(l);
      out.push({label:'Task',type:'task',title,due:w.due,who:mine?'me':who.id,src,change:{add:{type:'task',title,project,due:w.due,owner:mine?'me':who.id,to:mine?who?.id||null:'me',src}}});}
    else rest.push(l);}
  if(rest.length){const title='Notes from a paste';out.push({label:'Note',type:'note',title:rest[0],src:rest.length+' line'+(rest.length>1?'s':'')+' kept together',change:{add:{type:'note',title,body:rest.join(' '),project}}});}
  return {project,out};}
const SAMPLE='Harbor catch-up with Maya\nWe agreed reminders go out the day before.\nMaya will send the list of doctors by Friday.\nI need to fix the time zone bug tomorrow.\nSMS wording is done and sent.\nCan patients cancel by text?\nReception is closed on public holidays.';
