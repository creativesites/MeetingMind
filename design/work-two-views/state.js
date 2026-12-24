'use strict';
/* One set of sample data and one set of rules. Both views read this and change only this,
   so anything done in one shows in the other. Dates are worked out from today. */
const DAY=864e5,NOW=new Date();
const at=o=>new Date(NOW.getFullYear(),NOW.getMonth(),NOW.getDate()+o);
const wd=n=>{let o=0;while(n>0){o++;if(at(o).getDay()%6)n--;}return o;};
const short=o=>at(o).toLocaleDateString('en-GB',{day:'numeric',month:'short'});
const dayName=o=>o===0?'Today':o===1?'Tomorrow':o===-1?'Yesterday':o>1&&o<7?at(o).toLocaleDateString('en-GB',{weekday:'long'}):short(o);
const dueName=o=>o==null?'No date':o<0?(o===-1?'1 day late':-o+' days late'):dayName(o);
const clock=m=>String(m/60|0).padStart(2,'0')+':'+String(m%60).padStart(2,'0');
const L1=short(52),L2=short(59);
/* the working day starts at 09:00; "now" is fixed at 13:20 so the day always has something in it */
const NOWMIN=800;

const SAMPLE=()=>({ai:true,plan:'Free',dial:'add',greeted:{},n:100,
projects:[
 {id:'atlas',name:'Atlas booking app',short:'Atlas',color:'#5b5bd6',kind:'tower',status:'Active',client:'Priya Shah',since:-41,
  stands:'Booking screens are approved. Payments are next, and the quote is holding that up.',
  changed:['Deposit is 20 percent, not a flat fee','Card and mobile wallet both at launch','A reminder message to write'],
  parts:[{id:'a1',kind:'facts'},{id:'a2',kind:'steps',title:'How a booking works',items:['Customer picks a time','Pays the deposit','Gets a reminder the day before']},{id:'a3',kind:'questions'},{id:'a4',kind:'table',title:'Costs',cols:['Item','Amount'],rows:[['Design','4,200'],['Build','6,300'],['Testing','1,500']],total:'12,000',src:'Planning chat'},{id:'a5',kind:'people'}],
  facts:[{k:'Launch',v:L1,src:'Planning chat'},{k:'Budget',v:'12,000',src:'Planning chat'},{k:'Payments',v:'Card and mobile wallet',src:'Call with Priya',isNew:1},{k:'Pilot',v:'3 salons',src:'Kickoff'}]},
 {id:'harbour',name:'Harbour Café rebrand',short:'Harbour',color:'#1f9d8b',kind:'cafe',status:'Active',client:'Lena Park',since:-23,
  stands:'Two logo routes are with Lena. The menu waits on that choice.',changed:['Lena wants the menu a week early'],
  parts:[{id:'h1',kind:'facts'},{id:'h2',kind:'table',title:'Printing quotes',cols:['Printer','Price','Ready in'],rows:[['Copperplate','640','5 days'],['Northside Print','590','8 days'],['Paper Boat','710','4 days']],src:'3 emails',track:1},{id:'h3',kind:'questions'},{id:'h4',kind:'people'}],
  facts:[{k:'Deadline',v:'Before the spring menu',src:'Email from Lena'},{k:'Routes',v:'Wave and Anchor',src:'Design chat'}]},
 {id:'hiring',name:'Hiring two engineers',short:'Hiring',color:'#e8833a',kind:'office',status:'Active',client:'',since:-60,
  stands:'One offer accepted. The last candidate has a final call this week.',changed:[],
  parts:[{id:'i1',kind:'table',title:'Candidates',cols:['Name','Stage'],rows:[['A. Romero','Offer accepted'],['J. Okafor','Final call'],['T. Lind','Kept warm']],src:'Hiring notes',track:1},{id:'i2',kind:'facts'},{id:'i3',kind:'people'}],
  facts:[{k:'Start date',v:'First week of the quarter',src:'Hiring notes'}]},
 {id:'northwind',name:'Northwind accounts',short:'Northwind',color:'#c2417a',kind:'vault',status:'Active',client:'',since:-12,locked:true,stands:'',changed:[],parts:[],facts:[]}],
people:[
 {id:'priya',name:'Priya Shah',role:'Client, Atlas',c:'#2f8f6b',skin:'#a9714b',hair:'#241a1c',cut:'long',ago:0},
 {id:'sam',name:'Sam Ortiz',role:'Engineering',c:'#4f8fd8',skin:'#d9a27c',hair:'#4a2f20',cut:'short',ago:-3},
 {id:'lena',name:'Lena Park',role:'Owner, Harbour Café',c:'#8a66cc',skin:'#ecc3a0',hair:'#1e1a22',cut:'bun',ago:-8},
 {id:'marco',name:'Marco Diaz',role:'Designer',c:'#c9744f',skin:'#7d4c33',hair:'#17120f',cut:'curl',ago:-19}],
/* one list of tasks, one count. who:'me' is yours; anyone else means you are waiting on them */
tasks:[
 {id:'t1',t:'Send the revised quote to Priya',who:'me',to:'priya',p:'atlas',due:-2,st:'todo',pri:1,rem:'',steps:[['Check hours with Sam',1],['Update the total',0],['Attach the terms',0]],q:'I’ll send you the new number by Monday.',src:'Call with Priya · 04:12',mins:45},
 {id:'t2',t:'Book the design review room',who:'me',to:'sam',p:'atlas',due:0,st:'todo',rem:'16:30',steps:[],q:'I’ll get a room for Thursday.',src:'Atlas weekly · 21:40',mins:10},
 {id:'t8',t:'Read the offer letter',who:'me',to:'marco',p:'hiring',due:0,st:'todo',steps:[],q:'Can you read it before it goes out?',src:'Hiring sync · 11:02',mins:20},
 {id:'t3',t:'Two menu layouts for Lena',who:'me',to:'lena',p:'harbour',due:wd(2),st:'doing',steps:[['One-page layout',1],['Folded layout',0]],q:'You’ll have both layouts Friday.',src:'Harbour walk-through · 09:03',mins:90},
 {id:'t7',t:'Write the reminder message',who:'me',to:'priya',p:'atlas',due:wd(1),st:'todo',steps:[],q:'Can you write the reminder text?',src:'Call with Priya · 29:30',isNew:1,mins:30},
 {id:'t4',t:'Sandbox keys from the bank',who:'sam',p:'atlas',due:-1,st:'todo',steps:[],q:'I’ll chase the bank for the keys.',src:'Atlas weekly · 12:05'},
 {id:'t15',t:'Share the logo files',who:'priya',p:'atlas',due:0,st:'todo',steps:[],q:'I’ll drop the files in today.',src:'Call with Priya · 27:02',isNew:1},
 {id:'t5',t:'Sign off the logo route',who:'lena',p:'harbour',due:wd(3),st:'todo',steps:[],q:'Give me till Wednesday.',src:'Harbour walk-through · 18:22'},
 {id:'t6',t:'Scorecard for the final candidate',who:'marco',p:'hiring',due:wd(1),st:'todo',steps:[],q:'I’ll write it up tonight.',src:'Hiring sync · 07:48'},
 {id:'t9',t:'Approve the booking screens',who:'me',p:'atlas',due:-6,st:'done',steps:[],q:'These are good to go.',src:'Atlas weekly · 03:10'},
 {id:'t10',t:'Pick the pilot salons',who:'me',p:'atlas',due:-9,st:'done',steps:[],q:'Three salons is enough.',src:'Kickoff · 30:00'},
 {id:'t16',t:'Choose the payment provider',who:'me',p:'atlas',due:-1,st:'doing',steps:[],q:'We’re going with the first provider.',src:'Call with Priya · 14:20',mins:30},
 {id:'t11',t:'Collect the menu text',who:'me',p:'harbour',due:-4,st:'done',steps:[],q:'Send me the words first.',src:'Harbour kickoff · 12:00'},
 {id:'t14',t:'Share the brand brief',who:'me',p:'harbour',due:-12,st:'done',steps:[],q:'I’ll send the brief tonight.',src:'Harbour kickoff · 40:10'},
 {id:'t12',t:'Publish the job post',who:'me',p:'hiring',due:-30,st:'done',steps:[],q:'Post it this week.',src:'Hiring notes'},
 {id:'t13',t:'Screen 14 applicants',who:'me',p:'hiring',due:-15,st:'done',steps:[],q:'I’ll get through them by Friday.',src:'Hiring notes'},
 {id:'t17',t:'Send the first offer',who:'me',p:'hiring',due:-7,st:'done',steps:[],q:'Let’s make the offer.',src:'Hiring sync · 02:00'}],
/* what Zuri must not do alone: change, close or replace something you already have */
asks:[
 {id:'q1',kind:'change',p:'atlas',t:'Move the launch date?',fact:'Launch',old:L1,neu:L2,q:'Let’s say the week after, and stop moving it.',src:'Call with Priya · 18:40'},
 {id:'q2',kind:'done',p:'atlas',t:'Is “Choose the payment provider” done?',task:'t16',q:'We’re going with the first provider.',src:'Call with Priya · 14:20'},
 {id:'q3',kind:'who',p:'atlas',t:'Who tests the payment step?',q:'Somebody has to run through payments before the pilot.',src:'Atlas weekly · 33:12'}],
decisions:[
 {id:'d2',t:'Deposit is 20 percent, not a flat fee',p:'atlas',when:0,src:'Call with Priya · 11:15',ok:0,isNew:1,why:'A flat fee puts off small bookings.'},
 {id:'d5',t:'Card and mobile wallet both at launch',p:'atlas',when:0,src:'Call with Priya · 13:48',ok:0,isNew:1,why:'Half of the pilot customers pay by wallet.'},
 {id:'d3',t:'Phase one ships without single sign-on',p:'atlas',when:-20,src:'Kickoff · 22:01',ok:1,why:'No salon asked for it.'},
 {id:'d4',t:'The menu goes down to one page',p:'harbour',when:-16,src:'Harbour kickoff · 31:10',ok:1,why:'Fewer dishes, faster orders.'}],
questions:[{id:'u1',t:'Can owners change a price during the day?',p:'atlas',src:'Atlas weekly · 26:18'},{id:'u2',t:'Is there a budget for printing?',p:'harbour',src:'Email from Lena'}],
risks:[{t:'The bank keys are late, so payment testing may slip',p:'atlas'}],
meetings:[
 {id:'m1',t:'Atlas weekly',o:0,m:840,len:45,p:'atlas',who:['priya','sam']},
 {id:'m2',t:'Harbour walk-through',o:wd(1),m:630,len:60,p:'harbour',who:['lena','marco']},
 {id:'m3',t:'Final candidate call',o:wd(2),m:960,len:45,p:'hiring',who:['marco']}],
past:[{id:'w1',t:'Call with Priya',o:0,m:550,len:32,p:'atlas',who:['priya'],check:1},{id:'w2',t:'Hiring sync',o:-1,m:600,len:18,p:'hiring',who:['marco']},{id:'w3',t:'Harbour kickoff',o:-16,m:660,len:47,p:'harbour',who:['lena']}],
agenda:[{t:'Agree the launch date',why:'Two dates in your notes',on:1},{t:'The revised quote',why:'You promised it on Monday',on:1},{t:'Bank sandbox keys',why:'Sam is a day late',on:1},{t:'Who tests payments',why:'Nobody has said',on:0},{t:'Printer for the posters',why:'Mentioned last time',on:0}],
/* what the morning call added, each already filed and marked New */
wrap:[{k:'Decision',t:'Deposit is 20 percent, not a flat fee',ref:['decisions','d2'],q:'Twenty percent, not a flat fee.',at:'11:15'},{k:'Decision',t:'Card and mobile wallet both at launch',ref:['decisions','d5'],q:'Both of them, from day one.',at:'13:48'},{k:'Waiting on',t:'Share the logo files',ref:['tasks','t15'],q:'I’ll drop the files in today.',at:'27:02'},{k:'Task',t:'Write the reminder message',ref:['tasks','t7'],q:'Can you write the reminder text?',at:'29:30'}],
wi:0,wres:[],
notes:[
 {id:'n1',t:'Call with Priya',p:'atlas',k:'Meeting',o:0,body:['We went through the booking flow again. Priya wants owners to see tomorrow’s bookings on one screen.','*Let’s say the week after, and stop moving it.|A question for you','On payments: *Both of them, from day one.|Decision','*Twenty percent, not a flat fee.|Decision','*Can you write the reminder text?|Your task']},
 {id:'n2',t:'Planning chat',p:'atlas',k:'Pasted',o:-9,body:[`Launch is planned for ${L1}. Budget is 12,000 in total: design 4,200, build 6,300, testing 1,500.`,'The pilot runs in three salons for two weeks.']},
 {id:'n6',t:'Payment ideas',p:'atlas',k:'Written',o:-2,body:['Keep the deposit screen to one tap. Show the refund rule before they pay, not after.','Ask Sam how long the bank takes with keys.']},
 {id:'n3',t:'Email from Lena',p:'harbour',k:'Email',o:-5,body:['Could the menu come a week early? The spring dishes start sooner than planned.','*Is there a budget for printing?|Open question']},
 {id:'n4',t:'Design chat',p:'harbour',k:'Pasted',o:-11,body:['Two routes. Wave is softer and works small. Anchor is bolder and works on the sign.']},
 {id:'n5',t:'Hiring notes',p:'hiring',k:'Written',o:-7,body:['Romero accepted. Okafor has one call left. Keep Lind warm in case.']}],
inbox:[{id:'i1',t:'Statement of work',k:'PDF, 4 pages',line:'Fees and a new timeline for phase one.',to:'atlas'},{id:'i2',t:'Voice note from Lena',k:'Voice, 0:48',line:'“Can the menu come a week early?”',to:'harbour'},{id:'i3',t:'Interview slots',k:'Photo',line:'A whiteboard with four times on it.',to:'hiring'}],
log:[{id:'l1',t:'Added 2 tasks and 2 decisions',s:'Call with Priya, today 09:45',refs:[['tasks','t7'],['tasks','t15'],['decisions','d2'],['decisions','d5']]},{id:'l2',t:'Left 3 repeats alone',s:'Planning chat was read again after you edited it',refs:[]}],
chat:[],draft:null,found:null});
const EMPTY=()=>({...SAMPLE(),projects:[],people:[],tasks:[],asks:[],decisions:[],questions:[],risks:[],meetings:[],past:[],agenda:[],wrap:[],notes:[],inbox:[],log:[],chat:[],first:true});

let S=SAMPLE();
const by=(list,id)=>S[list].find(x=>x.id===id);
const P=id=>by('projects',id)||{id:'',name:'No project',short:'No project',color:'#8a879c',kind:'cafe',facts:[],parts:[],changed:[],stands:''};
const who=id=>by('people',id)||{id,name:id==='me'?'You':'Someone',role:'',c:'#8a879c',skin:'#b07a58',hair:'#222',cut:'short',ago:0};
const first=id=>who(id).name.split(' ')[0];
const open_=()=>S.tasks.filter(t=>t.st!=='done');
const mine=()=>open_().filter(t=>t.who==='me').sort((a,b)=>(a.due??99)-(b.due??99));
const theirs=()=>open_().filter(t=>t.who!=='me').sort((a,b)=>(a.due??99)-(b.due??99));
const late=t=>t.st!=='done'&&t.due!=null&&t.due<0;
const inP=id=>S.tasks.filter(t=>t.p===id);
const doneOf=id=>{const l=inP(id),d=l.filter(t=>t.st==='done').length;return {d,n:l.length};};
const asksFor=id=>S.asks.filter(a=>a.p===id);
const health=p=>p.locked?['Locked','mute']:p.status!=='Active'?[p.status,'mute']:inP(p.id).some(t=>late(t)&&t.who==='me')?['Late','bad']:asksFor(p.id).length?['Needs you','warn']:inP(p.id).some(late)?['Waiting','warn']:doneOf(p.id).n?['On track','ok']:['New','mute'];
const nextOf=id=>mine().find(t=>t.p===id)||theirs().find(t=>t.p===id);
const newId=k=>k+(++S.n);
const plural=(n,w)=>n+' '+w+(n===1?'':'s');

/* "Send deck friday 3pm !1 #harbour" becomes a task */
const DAYS=['sunday','monday','tuesday','wednesday','thursday','friday','saturday'];
function readDate(s){const x=s.toLowerCase();if(/\btoday\b/.test(x))return 0;if(/\btomorrow\b/.test(x))return 1;if(/\bnext week\b/.test(x))return 7;
  const m=x.match(/\b(sun|mon|tue|wed|thu|fri|sat)[a-z]*\b/);if(m){const i=DAYS.findIndex(d=>d.startsWith(m[1]));return((i-NOW.getDay()+7)%7)||7;}const n=x.match(/\bin (\d+) days?\b/);return n?+n[1]:null;}
function readTask(s,p){const due=readDate(s),proj=S.projects.find(q=>!q.locked&&(s.toLowerCase().includes('#'+q.short.toLowerCase())||new RegExp('\\b(to|for|on|in) '+q.short,'i').test(s))),tm=s.match(/\b(\d{1,2})(?::(\d\d))?\s?(am|pm)\b/i);
  let t=s.replace(/#\w+/g,'').replace(/!1/g,'').replace(new RegExp('\\s*\\b(to|for|on|in) '+(proj?.short||'§')+'\\b','i'),'').replace(/\b(by |on |due |for )?(today|tomorrow|next week|(sun|mon|tues?|wed(nes)?|thur?s?|fri|sat(ur)?)(day)?)\b/ig,'').replace(/\bin \d+ days?\b/i,'').replace(tm?.[0]||'§','').replace(/\b(at|by|on)\s*$/i,'').replace(/\s+/g,' ').trim();
  t=t.charAt(0).toUpperCase()+t.slice(1);let rem='';if(tm){let h=+tm[1]%12;if(/pm/i.test(tm[3]))h+=12;rem=String(h).padStart(2,'0')+':'+(tm[2]||'00');}
  return {id:newId('t'),t,who:'me',p:proj?.id||p||'',due:due??(rem?0:null),st:'todo',pri:/!1/.test(s)?1:0,rem,steps:[],q:'',src:'You typed this',mins:30};}

/* ---------- Zuri, as far as a sample can go: it really reads and changes the data above ---------- */
const findTask=s=>{const w=s.toLowerCase().match(/[a-z]{4,}/g)||[],skip=/^(move|mark|done|finish|today|tomorrow|friday|monday|tuesday|wednesday|thursday|saturday|sunday|next|week|task|please|with|from|send)$/;let best=null,n=0;
  for(const t of open_()){const k=w.filter(x=>!skip.test(x)&&t.t.toLowerCase().includes(x)).length;if(k>n){n=k;best=t;}}return best;};
const findP=s=>S.projects.find(p=>new RegExp('\\b'+p.short.replace(/[^\w ]/g,'.')+'\\b','i').test(s));
const findWho=s=>S.people.find(p=>new RegExp('\\b'+p.name.split(' ')[0].replace(/[^\w ]/g,'.')+'\\b','i').test(s));
function zuriSays(q,ctx){const x=q.toLowerCase().trim(),p=findP(q)||(ctx&&by('projects',ctx)),h=findWho(q);
  const list=(l,none)=>l.length?l.map(t=>'• '+t.t+' ('+(t.who==='me'?'':first(t.who)+', ')+dueName(t.due).toLowerCase()+')').join('\n'):none,src=l=>[...new Set(l.map(t=>(t.src||'').split(' ·')[0]))].filter(s=>S.notes.some(n=>n.t===s)).slice(0,3);
  if(p?.locked)return {t:'You locked '+p.name+', so I don’t read it. Unlock it first if you want me to help there.',go:['project',p.id,'Open it']};
  let m;
  if((m=q.match(/^(?:please )?(?:create|start|new|make)(?: a)?(?: new)? project(?: called| named)?\s*[:“"]?(.+?)["”]?$/i))&&m[1].trim())return {t:'Started a project called '+m[1].trim()+'.',run:['newProject',m[1].trim()]};
  if((m=q.match(/^(?:please )?(?:add|remind me to|create|new)(?: a)?(?: new)?(?: task| to-?do)?(?: to)?\s*:?\s+(.+)$/i))&&!/budget|table|tracker|timeline|risk/i.test(x))return {t:'Added.',run:['addTask',m[1],ctx]};
  if(/^(move|push|change|shift)/.test(x)){const t=findTask(q),d=readDate(q);if(t&&d!=null)return {t:`Moved “${t.t}” from ${dueName(t.due).toLowerCase()} to ${dayName(d).toLowerCase()}.`,run:['due',t.id,d]};return {t:'Tell me which task and when. For example: move the quote to Friday.'};}
  if(/\b(done|finished|complete)\b/.test(x)&&!/what|which/.test(x)){const t=findTask(q);if(t)return {t:`Mark “${t.t}” as done?`,yes:['tick',t.id,'Yes, it’s done']};}
  if(/budget|table|tracker|timeline|risk/.test(x)&&/add|show|track|make/.test(x)&&p){return {t:'Added to the bottom of the '+p.short+' page, marked New.',run:['addPart',p.id,/timeline/.test(x)?'timeline':/risk/.test(x)?'risks':/budget/.test(x)?'budget':'tracker'],go:['project',p.id,'Open '+p.short]};}
  if(/decid|decision/.test(x)){const l=S.decisions.filter(d=>!p||d.p===p.id);return {t:l.length?l.map(d=>'• '+d.t+(d.ok?'':' (not confirmed yet)')).join('\n'):'I can’t find a decision about that in your notes.',src:src(l)};}
  if(h){const a=mine().filter(t=>t.to===h.id),b=theirs().filter(t=>t.who===h.id);return {t:`You owe ${h.name.split(' ')[0]}:\n${list(a,'• Nothing')}\n\n${h.name.split(' ')[0]} owes you:\n${b.length?b.map(t=>'• '+t.t+' ('+dueName(t.due).toLowerCase()+')').join('\n'):'• Nothing'}`,src:src([...a,...b]),go:['person',h.id,'Open '+h.name.split(' ')[0]]};}
  if(/late|overdue/.test(x)){const l=open_().filter(late);return {t:list(l,'Nothing is late.'),src:src(l),go:['tasks','','Open tasks']};}
  if(/today|next|should i|start/.test(x)&&!p){const l=mine().filter(t=>t.due!=null&&t.due<=0);return {t:l.length?`Start with “${l[0].t}”. It’s ${dueName(l[0].due).toLowerCase()} and ${l[0].to?first(l[0].to)+' is waiting for it':'it’s the oldest one'}.\n\nAlso for today:\n${list(l.slice(1),'• Nothing else')}`:'Nothing is due today.',src:src(l),go:['plan','','Plan my day']};}
  if(p){const a=mine().filter(t=>t.p===p.id),b=theirs().filter(t=>t.p===p.id),k=asksFor(p.id),g=doneOf(p.id);return {t:`${p.stands}\n\nOn you:\n${list(a,'• Nothing')}\n\nWaiting on:\n${list(b,'• Nothing')}\n\n${g.d} of ${g.n} tasks are done${k.length?`, and ${plural(k.length,'thing')} ${k.length===1?'needs':'need'} your answer`:''}.`,src:src([...a,...b]),go:['project',p.id,'Open '+p.short]};}
  return {t:'I can’t find that in your notes. This sample understands things like “what is happening with Atlas”, “what do I owe Priya”, “add call the bank Friday” and “move the quote to Monday”.'};}
