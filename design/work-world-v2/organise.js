/* Turns whole notes into the parts of a project page. The notes are never changed: every part
   keeps a pointer (note, line) back to the words it came from. In the app Zuri reads the notes in
   the cloud; this preview uses plain rules so you can try it on your own text. */
const MONTHS=['january','february','march','april','may','june','july','august','september','october','november','december'];
const hash=s=>{let h=5381;for(const c of s)h=(h*33^c.charCodeAt(0))>>>0;return h.toString(36);};
const plain=s=>s.replace(/\*\*|__|`/g,'').replace(/\s+/g,' ').trim();
const norm_=s=>plain(s).toLowerCase().replace(/[^a-z0-9 ]/g,'');
const wordCount=s=>(s.match(/\S+/g)||[]).length;
function dateIn(s){const t=s.toLowerCase(),m=t.match(new RegExp('\\b(\\d{1,2})(?:st|nd|rd|th)? ('+MONTHS.join('|')+')\\b'))||null;
  if(m){const now=new Date();let d=new Date(now.getFullYear(),MONTHS.indexOf(m[2]),+m[1],12);if(d-now<-120*DAY)d.setFullYear(d.getFullYear()+1);return {due:iso(d),hit:m[0]};}
  return parseWhen(s);}
function readNote(src,people){
  const L=src.text.split('\n'),out={src,sections:[],facts:[],items:[],tables:[],code:[],flows:[],stack:[],ideas:[],answers:[],summary:null,words:wordCount(src.text)};
  let sec={title:'Start',line:0,level:1,kind:''},first_=null;
  const who=name=>people.find(p=>new RegExp('\\b'+p.name.split(' ')[p.name.startsWith('Mrs')?1:0]+'\\b','i').test(name));
  const kindOf=h=>/^ask |questions for/i.test(h)?'question':/answered|settled/i.test(h)?'answered':/journey|how .+ works|process|lifecycle/i.test(h)?'flow':/built with|tech|stack|equipment|tools we use/i.test(h)?'stack':/idea|later|future|parked|someday/i.test(h)?'idea':/^(phase|step|week|stage|month|milestone|day|sprint)\s*\d/i.test(h)?'phase':/decision|decided|agreed/i.test(h)?'decision':/risk|watch|gotcha|careful/i.test(h)?'risk':/question|unknown|to settle/i.test(h)?'question':/next|to ?do|action|task|documents|checklist|to collect|before launch|this week/i.test(h)?'task':/summary|where (we|things)|status|tl;?dr|short version|bottom line|overview/i.test(h)?'summary':'';
  const ref=i=>({s:src.id,line:i,at:sec.title});
  const add=(type,title,i,extra={})=>{title=plain(title).replace(/[.:;]$/,'');if(title.length<4)return;out.items.push({type,title,ref:ref(i),phase:sec.kind==='phase'?sec.title:null,...extra});};
  const task=(raw,i,done)=>{let t=plain(raw),due=null;const by=t.match(/\s*\((?:by|due) ([^)]+)\)/i);if(by){due=dateIn(by[1]).due;t=t.replace(by[0],'');}else due=dateIn(t).due;
    let owner='me',to=null;const pre=t.match(/^([A-Z][a-zA-Z]+(?: [A-Z][a-z]+)?):\s*/)||t.match(/^((?:Mrs |Mr )?[A-Z][a-z]+) will\s+/);
    if(pre&&who(pre[1])){owner=who(pre[1]).id;to='me';t=t.slice(pre[0].length);t=t[0].toUpperCase()+t.slice(1);}else{const p=who(t);if(p)to=p.id;}
    add('task',t,i,{due,owner,to,done});};
  for(let i=0;i<L.length;i++){const l=L[i].trim();let m;
    if(l.startsWith('```')){const at=i,body=[];while(++i<L.length&&!L[i].trim().startsWith('```'))body.push(L[i]);out.code.push({lang:l.slice(3),text:body.join('\n'),ref:ref(at)});continue;}
    if(l.startsWith('|')&&L[i+1]?.trim().match(/^\|?[\s:|-]+$/)){const at=i,cells=x=>x.trim().replace(/^\||\|$/g,'').split('|').map(plain),head=cells(l),rows=[];i++;while(L[i+1]?.trim().startsWith('|'))rows.push(cells(L[++i]));out.tables.push({title:sec.title,head,rows,ref:ref(at)});continue;}
    if(m=l.match(/^(#{1,4})\s+(.*)/)){const title=plain(m[2]);sec={title,line:i,level:m[1].length,kind:kindOf(title)};out.sections.push(sec);continue;}
    if(!l)continue;
    const box=l.match(/^[-*+]\s*\[( |x|X)\]\s*(.*)/),bullet=l.match(/^(?:[-*+]|\d{1,2}[.)])\s+(.*)/),body=plain(box?box[2]:bullet?bullet[1]:l);
    if(sec.kind==='flow'&&bullet){let g=out.flows.find(x=>x.title===sec.title);if(!g)out.flows.push(g={title:sec.title,steps:[],ref:ref(i)});g.steps.push(body);continue;}
    if(sec.kind==='stack'){out.stack.push(...body.split(/,\s*/).map(x=>({name:x.replace(/\.$/,''),ref:ref(i)})).filter(x=>x.name));continue;}
    if(sec.kind==='idea'){out.ideas.push({text:body,ref:ref(i)});continue;}
    if(sec.kind==='answered'){const a=body.split(/\s+[—–-]\s+/);if(a[1])out.answers.push({q:a[0],a:a.slice(1).join(' '),ref:ref(i)});continue;}
    if(box){task(box[2],i,box[1]!==' ');continue;}
    if(sec.kind==='summary'&&!out.summary&&!bullet&&body.length>40)out.summary={text:body,ref:ref(i)};
    if(!first_&&!bullet&&body.length>80)first_={text:body,ref:ref(i)};
    if(m=body.match(/^(?:key things:\s*)?([A-Z][A-Za-z’' ]{2,28}):\s+(.{1,60})$/)){const label=m[1].trim();if(label.split(' ').length<=4&&!/^(you|note|decision|from|things|harbor clinic|open question)/i.test(label)&&!/[.?!]\s/.test(m[2])){out.facts.push({label,value:m[2].replace(/\.$/,''),ref:ref(i)});continue;}}
    if(bullet){if(sec.kind==='decision')add('decision',body,i);else if(sec.kind==='risk')add('risk',body,i);else if(sec.kind==='question'||/\?$/.test(body))add('question',body,i,{ask:sec.title.match(/^(?:ask|questions for)\s+(.+)$/i)?.[1]||null});else if(sec.kind==='task'||sec.kind==='phase')task(body,i,false);
      else if(/^(we (agreed|decided)|decided:)/i.test(body))add('decision',body,i);continue;}
    for(const s of body.split(/(?<=[.?!])\s+/)){if(/^(we (have )?(agreed|decided)|decision:)/i.test(s))add('decision',s.replace(/^decision:\s*/i,''),i);
      else if(m=s.match(/^(?:things i need to do:\s*)?i (?:need to|have to|must|told .{2,30} i would) (.{6,})/i)){const what=m[1].split(/,? (?:and|but|so) (?:i|that)\b|, so /i)[0];task(what[0].toUpperCase()+what.slice(1),i,false);}
      else if(/\?$/.test(s)&&s.length<140&&s.length>18&&(sec.kind==='question'||/^(do|does|can|should|who|what|was|is|are|will|how|when)\b/i.test(s))&&!/\byou\b/i.test(s))add('question',s,i);}}
  out.summary??=first_;return out;}
/** Everything a project's page is made of, from all of its notes, oldest first. */
function organise(notes,people){
  const read=[...notes].sort((a,b)=>b.ago-a.ago).map(n=>readNote(n,people)),facts=new Map(),items=new Map();
  for(const r of read){for(const f of r.facts){const k=norm_(f.label);let g=facts.get(k);if(!g)facts.set(k,g={key:k,label:f.label,values:[]});if(!g.values.some(v=>norm_(v.value)===norm_(f.value)))g.values.push({value:f.value,ref:f.ref,from:r.src.from});}
    for(const it of r.items){const k=it.type+norm_(it.title),old=items.get(k);items.set(k,{...it,id:'k'+hash(r.src.project+k),done:it.done||old?.done||false});}}
  const status=[...read].reverse().find(r=>r.summary&&/where|status|stand|overview/i.test(r.summary.ref.at));
  for(const r of read)for(const a of r.answers)for(const it of items.values())if(it.type==='question'&&norm_(it.title)===norm_(a.q)){it.done=true;it.answer=a.a;it.answerRef=a.ref;}
  const flows=new Map(),stack=new Map(),ideas=new Map();for(const r of read){for(const g of r.flows)flows.set(norm_(g.title),g);for(const x of r.stack)stack.set(norm_(x.name),x);for(const x of r.ideas)ideas.set(norm_(x.text),x);}
  const sum=status||[...read].reverse().find(r=>r.summary&&r.sections.some(s=>s.kind==='summary'))||[...read].reverse().find(r=>r.summary);
  return {read,flows:[...flows.values()],stack:[...stack.values()],ideas:[...ideas.values()],summary:sum?.summary||null,facts:[...facts.values()],items:[...items.values()],tables:read.flatMap(r=>r.tables),code:read.flatMap(r=>r.code),words:read.reduce((n,r)=>n+r.words,0)};}
DB.load();
