/* One small store for the whole personal space. The world and every screen read from it. Sample data only. */
const DAY=864e5;
const iso=d=>new Date(d-d.getTimezoneOffset()*6e4).toISOString().slice(0,10);
const NOW=new Date(),TODAY=iso(NOW),ago=n=>iso(new Date(NOW-n*DAY)),ahead=n=>iso(new Date(+NOW+n*DAY));
const asDate=s=>new Date(s+'T12:00:00');
const fmt=(s,o={weekday:'long',day:'numeric',month:'long'})=>asDate(s).toLocaleDateString('en-GB',o);
const uid=()=>Math.random().toString(36).slice(2,9);
const PROMPTS=['What made today feel like today?','What are you carrying that you could set down?','Who did you think about today, and why?','What went better than you expected?','What would you like to remember about today?','What is asking for your attention right now?','What gave you a little energy today?','What are you grateful for tonight?','What surprised you today?','What do you need more of this week?'];
const promptToday=()=>PROMPTS[Math.floor(asDate(TODAY)/DAY)%PROMPTS.length];
const MOODS=[['HEAVY','Heavy','#4f5f8f'],['TIRED','Tired','#8d7bb0'],['OKAY','Okay','#b98f2d'],['LIGHT','Light','#4a9468']];
const moodOf=k=>MOODS.find(m=>m[0]===k);

function seedData(){
  const pg=(d,title,text,mood,x={})=>({id:uid(),d,title,text,mood,prompt:null,said:null,voice:null,media:[],stickers:[],flower:null,drawn:null,sealed:null,book:null,hide:false,...x});
  return{v:4,
  owner:'',cover:0,
  pages:[
    pg(ago(1),'A walk that helped','I took the long way home along the river. The light was low and gold, and I didn’t look at my phone once.\n\nThere was a dog that kept running into the water and coming out very pleased with itself. I laughed out loud on my own and didn’t mind who saw.\n\nI’m still worried about the rent, but less than this morning. Walking seems to shrink it to its real size.\n\nI want to call Mum tomorrow. I keep saying that.','LIGHT',{prompt:PROMPTS[0],voice:154,said:'um, so I took the long way home, along the river, and the light was, like, low and gold, and I didn’t look at my phone once. I’m still worried about the rent but less than this morning. I want to call Mum tomorrow.',drawn:{grateful:['the low gold light'],mind:['the rent'],people:['Mum'],todo:['Call Mum']},stickers:['sun','leaf'],media:[{k:'photo',src:null,cap:'the gold bit'}]}),
    pg(ago(3),'The long Wednesday','Woke before the alarm with rain on the roof. I made tea and drank it at the window while the street was still asleep, and for about ten minutes nothing needed me.\n\nThen the day began all at once. Three messages before eight, the bus late, and a meeting that had moved without anyone saying. I spent the first hour catching up to where I thought I already was.\n\nIn the afternoon meeting I said yes to the client report as well as the budget. I heard myself say it. I already knew I couldn’t do both properly, and I smiled while I said it.\n\nAt lunch I walked to the park and sat under the trees. Sam sent a photo of the tomatoes, finally red, with no words at all. It was the best message of the day.\n\nMum called in the evening about her old radio. She asked if I’m eating properly and I said of course, and changed the subject quickly. She told me the story about the radio and the long drive again. I let her tell all of it.\n\nNight now. The rain is back. I keep thinking about that yes. I think I was afraid of looking like the person who can’t manage, and I’m not sure that person is so bad. Tomorrow I could ask which one matters more, the report or the budget, and let the other wait.','TIRED',{media:[{k:'photo',src:null,cap:'Sam’s tomatoes'}],drawn:{grateful:['the quiet ten minutes','Sam’s photo'],mind:['that yes'],people:['Mum','Sam'],todo:['Ask which matters more']}}),
    pg(ago(2),'Quiet evening','Tea, a book, and an early night.','OKAY'),
    pg(ago(4),'Heavy Monday','Back to back meetings, and I said yes to two more things I didn’t need to. The walk at lunch helped.','HEAVY',{flower:'Lunch walk',media:[{k:'photo',src:null,cap:'lunch walk'}]}),
    pg(ago(11),'Market morning','We went early, before the crowd. Sam found the good tomatoes and would not stop talking about them.','LIGHT',{media:[{k:'photo',src:null,cap:'good tomatoes'},{k:'stamp',place:'Market street',wx:'Sunny',temp:'27°'}]}),
    pg(ago(40),'For me, in a year','I hope you kept the slow mornings.','OKAY',{sealed:{until:ahead(325),line:'for me, in a year',on:ago(40)}}),
    pg(ago(700),'First snow','Snow on the hills this morning. We made soup and stayed home.','LIGHT'),
    pg(ago(90),'The night bus','A long ride through the mountains, music in one ear.','TIRED',{book:'travel',media:[{k:'photo',src:null,cap:'somewhere high'}]}),
    pg(ago(365),'A year ago','First cold morning. I stood outside with the tea until it went lukewarm and felt, for once, on time.','LIGHT'),
  ],
  books:[{id:'travel',name:'Travel',cover:1,paper:'Lined'},{id:'lee',name:'For Lee',cover:4,paper:'Dotted'}],
  helpers:{where:'notes',tidy:true,title:true,mood:true,drawn:true,margin:true,letter:true,ask:true,sunday:false,writeVoice:true},
  stars:Array.from({length:17},(_,i)=>({d:ago(i*2+1),theme:['Inbox','Mornings','Walking'][i%3],a:[['I opened the inbox before I was properly up.','Two messages could have waited until noon.','I left the phone in the kitchen and nothing broke.'],['The quiet before the phone was good.','Tea first. Everything after went slower.','I woke before the alarm and didn’t mind.'],['Ten minutes outside changed the afternoon.','Walked past my stop on purpose.','The long way home was worth it.']][i%3][Math.floor(i/3)%3]})),
  practices:[
    {id:'p1',name:'Protect the first hour',how:'Weekdays',kept:[ago(1),ago(2),ago(5),ago(7),ago(9)],state:'growing'},
    {id:'p2',name:'Lunch walk',how:'Weekdays',kept:[ago(4),ago(6),ago(8)],state:'growing'},
    {id:'p3',name:'Read one page',how:'Every day',kept:[ago(1),ago(3),ago(4),ago(6)],state:'growing'},
    {id:'p4',name:'Evening stretch',how:'3 times a week',kept:[ago(2),ago(8)],state:'growing'},
    {id:'p5',name:'Ten-minute walk after lunch',how:'Weekdays',kept:[ago(20)],state:'part'},
    {id:'p6',name:'No phone at dinner',how:'Every day',kept:[],state:'letgo'}],
  seeds:[
    {id:'s1',title:'A walking meeting on Fridays',details:'Ask the team to try it once. Twenty minutes, no laptops.',kind:'Something to try',tags:['work'],planted:ago(9),notes:[{d:ago(3),t:'Two people said yes already.'}]},
    {id:'s2',title:'Teach my niece to bake',details:'Start with flatbread: flour on everything is part of it.',kind:'Something to try',tags:['family','food'],planted:ago(20),notes:[{d:ago(12),t:'She chose cinnamon.'},{d:ago(2),t:'Saturday works.'}]},
    {id:'s3',title:'A tiny newsletter',details:'One thing learned each week. No schedule promises.',kind:'An idea',tags:['work'],planted:ago(5),notes:[]},
    {id:'s4',title:'Fix the bike',details:'Back brake and a new chain.',kind:'Something to try',tags:['home'],planted:ago(30),notes:[]}],
  sort:[{id:uid(),title:'Budget numbers for the client review',from:'Voice memo',to:'Work'},{id:uid(),title:'Renew the passport before the trip',from:'General',to:'Tasks'}],
  tasks:[],
  routines:[
    {id:'r1',name:'Evening wind-down',when:'Evening',steps:[['Arrive','Sit by the water. Let your shoulders drop.',30],['Breathe','In for four, out for four.',60],['Name one thing','What went right today?',45],['Let it rest','The lake can hold the rest until tomorrow.',30]]},
    {id:'r2',name:'A gentle start',when:'Whenever you begin',steps:[['Three slow breaths','Arrive before you do anything.',30],['One sentence','Say or write what matters most right now.',45],['First small step','Choose one thing you can finish.',30]]}],
  journeys:[
    {id:'j1',name:'Seven days of quieter mornings',done:3,steps:['Leave the phone in another room.','Drink something before you read anything.','Step outside for two minutes.','Write one line first.','Open the curtains slowly.','Eat sitting down.','Choose what to keep.']},
    {id:'j2',name:'Fourteen days of small kindness',done:0,steps:['Thank someone by name.','Send the message you keep drafting.','Hold a door.','Ask a second question.','Leave a note.','Share something you made.','Say what you noticed.','Call instead of typing.','Offer ten minutes.','Forgive a small thing.','Be on time for someone.','Give credit out loud.','Check on the quiet one.','Do one for yourself.']}],
  chapter:{name:'Finding my feet again',since:ago(40),notes:3},
  capsules:[
    {id:'c1',title:'To me, a year on',body:'You were braver than you felt.',made:ago(365),until:TODAY,opened:false,reply:''},
    {id:'c2',title:'For the next birthday',body:'Remember the afternoon on the porch.',made:ago(60),until:ahead(120),opened:false,reply:''},
    {id:'c3',title:'New year, gently',body:'Fewer yeses. Longer walks.',made:ago(10),until:ahead(16),opened:false,reply:''}],
  circle:[
    {id:'m',name:'Mum',rel:'Family',notes:'Loves the old radio. Call on Sundays.',soon:'Birthday in 3 weeks'},
    {id:'s',name:'Sam',rel:'Close friend',notes:'Gift idea: the good tomato seeds.',soon:''},
    {id:'n',name:'Lee',rel:'Niece',notes:'Wants to bake something with cinnamon.',soon:'School play on Friday'}],
  lists:[{id:'l1',name:'Errands',items:[{t:'Pick up the parcel',done:false},{t:'Book the dentist',done:true}]},{id:'l2',name:'Books to read',items:[{t:'The one Sam lent me',done:false}]}],
  priv:{lock:false,shield:false,obs:false},
  lantern:{},
  letters:[]};}

let DATA;
try{DATA=JSON.parse(localStorage.getItem('journal-next-data'));}catch(e){}
if(!DATA||DATA.v!==4)DATA=seedData();
function save(){try{localStorage.setItem('journal-next-data',JSON.stringify(DATA));return true;}catch(e){return false;}}

/* ---------- questions every part of the app asks ---------- */
const sealedNow=p=>p.sealed&&p.sealed.until>TODAY;
const pagesNewest=(book=null)=>DATA.pages.filter(p=>(p.book||null)===book).reverse().sort((a,b)=>a.d<b.d?1:a.d>b.d?-1:0);
const pageNo=p=>[...DATA.pages].filter(q=>(q.book||null)===(p.book||null)).sort((a,b)=>a.d>b.d?1:a.d<b.d?-1:0).indexOf(p)+1;
const pageById=id=>DATA.pages.find(p=>p.id===id);
const keptToday=p=>p.kept.includes(TODAY);
const growing=()=>DATA.practices.filter(p=>p.state==='growing');
const bloomPct=()=>{const g=growing();if(!g.length)return 8;const week=g.reduce((n,p)=>n+min(4,p.kept.filter(d=>d>ago(7)).length),0)/(g.length*4);return Math.round(100*clamp(.15+week*.7+(DATA.lantern[TODAY]?.15:0),0,1));};

/* Words only, on this device: what a spoken or written page is made of. */
function tidy(said){let t=said.replace(/\b(um+|uh+|erm|you know|i mean)\b[, ]*/gi,'').replace(/,?\s*\blike,\s*/gi,' ').replace(/\b(\w+)( \1\b)+/gi,'$1').replace(/\s+/g,' ').trim();
  t=t.replace(/(^|[.!?]\s+)([a-z])/g,(m,a,b)=>a+b.toUpperCase()).replace(/\bi\b/g,'I');if(t&&!/[.!?…]$/.test(t))t+='.';
  const s=t.match(/[^.!?…]+[.!?…]+["”]?/g)||[t],out=[];for(let i=0;i<s.length;i+=3)out.push(s.slice(i,i+3).join('').trim());return out.join('\n\n');}
function titleFrom(t){const w=(t.split(/[.!?,\n]/)[0]||'').trim().split(/\s+/).slice(0,5).join(' ');return w?w[0].toUpperCase()+w.slice(1):'A page';}
function moodFrom(t){const l=t.toLowerCase();return /worried|sad|hard|heavy|lonely|angry/.test(l)?'HEAVY':/tired|exhausted|drained|long day/.test(l)?'TIRED':/glad|happy|laugh|good|gold|grateful|lovely|fun/.test(l)?'LIGHT':'OKAY';}
function drawOut(t){const s=(t.match(/[^.!?\n]+/g)||[]).map(x=>x.trim()),pick=re=>s.filter(x=>re.test(x)).map(x=>x.split(/\s+/).slice(0,8).join(' ')).slice(0,2);
  return{grateful:pick(/grateful|thankful|glad|loved|lovely|laugh|good/i),mind:pick(/worried|thinking about|on my mind|afraid|nervous|still/i),
    people:[...new Set((t.match(/\b(Mum|Mom|Dad|Gran|Grandma|Sam|Lee|[A-Z][a-z]+(?= (said|called|and I)))\b/g)||[]))].filter(n=>!['I','We','The','Then','But','And'].includes(n)).slice(0,3),
    todo:(t.match(/\b(?:want to|need to|should|must|going to)\s+[^.,!?\n]+/gi)||[]).map(x=>x.replace(/^(want to|need to|should|must|going to)\s+/i,'')).filter(x=>!/^have\b/i.test(x)).map(x=>x[0].toUpperCase()+x.slice(1)).slice(0,3)};}
function themeFrom(t){return /inbox|email|phone|work|meeting/i.test(t)?'Inbox':/walk|outside|river|garden/i.test(t)?'Walking':'Mornings';}
