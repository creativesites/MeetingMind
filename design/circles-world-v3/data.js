'use strict';
/* Sample circles. Every field mirrors something in CirclesModels.kt: spaces, templates, post types, reactions,
   comments, updates, events with bring lists, chat kinds, polls, prayer chains, roles and settings.
   Nothing here reaches a server. */
const ICON={
 home:'<path d="M4 11l8-7 8 7M6 10v10h12V10M10 20v-5h4v5"/>',
 updates:'<path d="M5 4h14v16H5zM8 8h8M8 12h8M8 16h5"/>',
 plus:'<path d="M12 5v14M5 12h14"/>',
 chat:'<path d="M4 5h16v11H9l-5 4zM8 9h8M8 12h5"/>',
 people:'<circle cx="9" cy="8" r="3"/><circle cx="17" cy="10" r="2.300"/><path d="M3 20c0-4 2.500-6 6-6s6 2 6 6M15.500 15c3 0 5.500 1.700 5.500 5"/>',
 map:'<path d="M3 6l6-2.500 6 2.500 6-2.500V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',
 more:'<path d="M5 12h.01M12 12h.01M19 12h.01"/>',
 bell:'<path d="M6 17V11a6 6 0 0 1 12 0v6l1.500 1.500h-15zM10 21h4"/>',
 comment:'<path d="M4 5h16v11H10l-4 4v-4H4z"/>',
 mark:'<path d="M7 4h10v16l-5-4-5 4z"/>',
 share:'<path d="M12 15V4M8 8l4-4 4 4M5 13v7h14v-7"/>',
 heart:'<path d="M12 20s-7-4.500-7-10a4 4 0 0 1 7-2.500A4 4 0 0 1 19 10c0 5.500-7 10-7 10z"/>',
 mic:'<path d="M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0zM6 11a6 6 0 0 0 12 0M12 17v4"/>',
 mute:'<path d="M5 9h3l5-4v14l-5-4H5zM17 9l5 6M22 9l-5 6"/>'};
const ic=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]||''}</svg>`;

const ORDER=['home','updates','chat','people']; // the app's own dock, with ＋ in the middle

/* The post types (PostType): name, verb and the placeholder the composer shows. */
const TYPES={
 prayer:['Prayer request','Ask for prayer','What would you like prayer for?'],
 testimony:['Testimony','Share a testimony','Tell the story of how God moved…'],
 achievement:['Achievement','Share a win','What went well?'],
 devotional:['Devotional','Share a devotional','What did God speak to you through this reading?'],
 study:['Study share','Share from your study','Your study takeaways or a question…'],
 encouragement:['Encouragement','Encourage the group','A word of encouragement for the group…'],
 reading:['Reading plan','Post about the plan','Where are you in the plan?'],
 announcement:['Announcement','Make an announcement','What should everyone know?'],
 task:['Action item','Assign an action','What needs doing, and by whom?'],
 decision:['Decision','Record a decision','What was decided, and why?'],
 brief:['Meeting brief','Share meeting summary','Key points, next steps and milestones…'],
 standup:['Status update','Share an update','Done, next, and anything in the way…'],
 blocker:['Blocker','Ask for unblock','What’s in the way, and what would unblock it?'],
 note:['Free-form','Share anything','Share something with the group…'],
 shared:['Shared','Share from MeetingMind','']};
const REACT={praying:['🙏','Praying'],amen:['✨','Amen'],heart:['❤️','Love'],celebrate:['🎉','Celebrate'],ack:['👍','On it'],approved:['✅','Approved'],priority:['🔥','Urgent'],reviewing:['👀','Looking'],win:['🎉','Win']};
const CELEBRATE={birthday:['It’s my birthday','has a birthday'],answered:['My prayer was answered','had a prayer answered'],streak:['I hit a streak','hit a streak'],milestone:['I reached a milestone','reached a milestone']};

/* The four spaces: what the app calls each Home, and what the island looks like. */
const SPACES={
 learning:{tab:'Study',icon:'🎓',world:'Study grove',home:'Study room',time:'day',reactions:['heart','celebrate','ack'],emoji:['💡','👏','🎯','📚','👍','🔥'],
  chatEmpty:'Say hello, ask a study question, or start a poll to schedule a study session.',poll:'Which topic should we cover next?',tags:['exam','summary','formula','review'],
  events:'Study sessions',care:'Open questions',shared:'On the table',
  templates:[['study_group','Study group','Study guides, practice quizzes and session notes.',['study','announcement','encouragement','achievement','note'],'Study group'],['course_cohort','Course cohort','A class working through a syllabus together.',['study','announcement','note'],'Course'],['exam_prep_room','Exam prep room','Intensive revision and past papers.',['study','announcement','achievement','note'],'Prep room'],['custom_learning','Custom study group','Configure your own.',['study','announcement','encouragement','achievement','note'],'Group']]},
 faith:{tab:'Faith',icon:'🕊️',world:'Hillside fellowship',home:'Living room',time:'dusk',reactions:['praying','amen','heart','celebrate'],emoji:['🙏','❤️','😂','🎉','👍','🔥'],
  chatEmpty:'Say hello, ask a question, or start a poll to pick a night for your next meeting.',poll:'Which night works for Bible study?',tags:['gratitude','prayer','event','resource'],
  events:'Gatherings',care:'Hold in prayer',shared:'Today’s devotional',
  templates:[['small_group','Small group','A cell or home group that meets and prays together.',['prayer','testimony','devotional','study','encouragement'],'Cell group'],['prayer_partners','Prayer partners','Two to six people who pray for each other.',['prayer','encouragement'],'Prayer partners'],['bible_study','Bible study','Read and discuss together.',['devotional','study','reading','prayer'],'Bible study'],['family','Family','Pray, celebrate and encourage at home.',['prayer','testimony','devotional','encouragement','achievement'],'Family']]},
 work:{tab:'Work',icon:'⚓',world:'Harbour workshop',home:'Overview',time:'day',reactions:['ack','approved','priority','reviewing','win'],emoji:['👍','🙌','🎯','🚀','💡','🔥'],
  chatEmpty:'Say hello, share an update, or start a poll to align with the team.',poll:'What should we prioritize next?',tags:['sprint','shipped','blocked','decision'],
  events:'Next up',care:'Needs the team',shared:'Latest brief',
  templates:[['project_team','Project team','Deliverables, decisions and tasks.',['task','decision','brief','standup','blocker','announcement','note'],'Team'],['client_engagement','Client engagement','External client or partner collaboration.',['decision','brief','task','blocker','announcement','note'],'Project'],['exec_board','Leadership & Board','Executive team or committee.',['decision','brief','announcement','note'],'Board'],['department','Department','A division sharing updates.',['announcement','standup','task','decision','blocker','note'],'Department']]},
 general:{tab:'Community',icon:'🏡',world:'Porch garden',home:'Front porch',time:'day',reactions:['heart','celebrate','praying'],emoji:['🙏','❤️','😂','🎉','👍','🔥'],
  chatEmpty:'Say hello, share a thought, or start a poll to pick a time for your next hangout.',poll:'What should we do for our next hangout?',tags:['news','photos','plans','help'],
  events:'Get-togethers',care:'Good news',shared:'Shared to keep',
  templates:[['friends_group','Friends & family','Celebrate wins and share everyday updates.',['achievement','encouragement','reading','announcement','note'],'Group'],['community_club','Club or community','Hobby groups and associations.',['announcement','achievement','encouragement','reading','note'],'Club'],['book_club','Book club','Reading plans and chapter reflections.',['reading','encouragement','announcement','achievement','note'],'Book club'],['custom_general','Custom group','Configure your own.',['achievement','encouragement','reading','announcement','note'],'Group']]}};

const PEOPLE={Amara:['#e0655f','#7a4a2e'],Tom:['#2f8f6b','#c98f68'],Lin:['#c99a2f','#e0b08a'],Sefa:['#7b3a50','#6a3f28'],Noor:['#6a5aa8','#b27a52'],Grace:['#6a5aa8','#6a3f28'],David:['#2f8f6b','#b27a52'],Ruth:['#e0655f','#7a4a2e'],Musa:['#c99a2f','#5e3a24'],Priya:['#b5562f','#b27a52'],Jon:['#4f6fa0','#e0b08a'],Chipo:['#2f8f6b','#6a3f28'],Mum:['#e0655f','#6a3f28'],Dad:['#4f6fa0','#5e3a24'],Tari:['#c99a2f','#8a5636'],Kay:['#4fa0a0','#8a5636'],Ben:['#8a6a4e','#e0b08a']};
const person_=(n,role='member',o={})=>{const[dress,skin]=n==='You'?['#3d6fd0','#8a5636']:PEOPLE[n]||['#7b8a3a','#a06a48'];return{n,dress,skin,role,joined:'Sep 2026',...o};};
let pid=0;
const post_=(who,type,body,o={})=>({id:'p'+(++pid),who,type,body,ago:'2 h',comments:[],updates:[],reactions:{},tags:[],checklist:[],...o});
const msg_=(who,text,o={})=>({id:'m'+(++pid),who,text,kind:'text',ago:'1 h',reactions:{},...o});
const circle_=o=>({guidelines:'',code:'',requests:[],pending:[],pinned:null,pinnedMsg:null,unreadChat:0,level:'all',rhythm:'off',draft:null,chatDraft:'',whoCanInvite:'admins',prayerApproval:true,joinApproval:false,...o,types:o.types||SPACES[o.space].templates[0][3],reactions:o.reactions||SPACES[o.space].reactions});

const SEED=()=>{pid=0;const list=[
 circle_({id:'bio',space:'learning',vocab:'Study group',name:'BIO 201 night owls',description:'Past papers, lecture notes and each other, until the biochem exam.',code:'OWL4-27',
  types:['study','announcement','encouragement','achievement','note'],
  members:[person_('You'),person_('Amara','owner',{title:'Class rep'}),person_('Tom'),person_('Lin'),person_('Sefa'),person_('Noor')],
  posts:[
   post_('Tom','study','Why does a competitive inhibitor raise Km but leave Vmax alone?',{isNew:true,ago:'40 min',tags:['exam']}),
   post_('Lin','study','Is glycolysis aerobic or anaerobic? My notes say both?',{ago:'1 d',comments:[{id:'c1',who:'Amara',text:'It needs no oxygen. What happens to the pyruvate next does.'}]}),
   post_('Sefa','achievement','9 out of 10 on the enzyme round. Kinetics finally makes sense!',{isNew:true,ago:'3 h',reactions:{celebrate:3}}),
   post_('Noor','shared','Recorded Tuesday’s lecture and tidied it up.',{ago:'1 d',share:{kind:'Lecture',title:'Enzyme kinetics',sub:'Lesson from a recording · 1 h 14 min'},reactions:{heart:4}}),
   post_('Amara','shared','One page for the whole of metabolism.',{ago:'2 d',share:{kind:'Cram sheet',title:'Metabolism on one page',sub:'Study pack'}}),
   post_('Amara','announcement','Past paper night is Thursday. Bring question 4.',{ago:'2 d'})],
  chat:[msg_('Amara','Session is Thursday in the library, room 2.',{day:'Yesterday'}),msg_('Noor','Lecture’s up in Updates.',{reactions:{'👏':2}}),msg_('Tom','Legend. Quiz below, no peeking at notes.'),
   msg_('Tom','',{kind:'poll',poll:{q:'What does a small Km mean?',o:['Weak binding','Tight binding','Slow enzyme'],votes:[1,3,0],quiz:1,why:'The enzyme reaches half its top speed with very little substrate.'}})],
  unreadChat:2,
  events:[{id:'e1',title:'Study Jam: kinetics',days:2,time:'18:00',where:'Library, room 2',desc:'Focused study session with collaborative Q&A.',going:['Amara','Tom','Noor'],bring:[['Past papers','Amara'],['Snacks',null],['Whiteboard pens',null]],isNew:true}]}),

 circle_({id:'cell',space:'faith',vocab:'Cell group',name:'Tuesday cell group',description:'We meet at Grace’s on Tuesdays. Pray, eat, read, repeat.',code:'HOPE-58',
  guidelines:'Be kind. What’s shared here stays here.',types:['prayer','testimony','devotional','study','encouragement'],
  members:[person_('You','admin'),person_('Grace','owner',{title:'Leader'}),person_('David'),person_('Ruth','moderator'),person_('Musa')],
  requests:['Kay'],
  pending:[post_('Anonymous','prayer','Pray for my marriage. We are trying.',{anon:true,ago:'20 min'})],
  posts:[
   post_('Ruth','prayer','My mother’s operation is on Friday. Pray for calm and skilled hands.',{isNew:true,praying:2,ago:'2 h',comments:[{id:'c2',who:'Grace',text:'With you both. I’ll call tonight.'}]}),
   post_('Anonymous','prayer','A hard week at work. Pray for patience.',{anon:true,praying:4,ago:'1 d'}),
   post_('Musa','prayer','Exams start Monday for my daughter.',{isNew:true,praying:1,ago:'5 h'}),
   post_('David','testimony','The job came through. Thank you for standing with me.',{isNew:true,ago:'3 h',reactions:{amen:3,celebrate:2}}),
   post_('Grace','devotional','Fear shrinks when you name whose house you are in. Where do you need that today?',{verse:'Psalm 27:1',ago:'6 h',reactions:{amen:2},comments:[{id:'c3',who:'Ruth',text:'Needed this before the hospital.'}]}),
   post_('Grace','shared','Sunday’s notes, if you missed it.',{ago:'3 d',share:{kind:'Note',title:'Sunday sermon: Whose house you are in',sub:'Note from a recording'},reactions:{heart:2}}),
   post_('Grace','study','Read Psalm 27 slowly before Tuesday. Underline every “I will”.',{verse:'Psalm 27',ago:'2 d'})],
  chat:[msg_('Grace','Psalm 27 this week. Read it slowly before Tuesday.',{day:'Yesterday'}),
   msg_('David','“The Lord is my light and my salvation.”',{reactions:{'🙏':3}}),
   msg_('Ruth','',{kind:'chain',chain:{about:'Mum’s operation on Friday',slots:{6:'Grace',7:'David',13:'Ruth',21:'Musa'}}}),
   msg_('Ruth','See you all at seven.')],
  unreadChat:2,
  events:[{id:'e2',title:'Cell group gathering',days:4,time:'19:00',where:'214 Maple St, Grace’s',desc:'Reading, discussion, and practical application of the Word.',going:['Grace','David'],bring:[['Tea and milk','Grace'],['Something baked',null],['A song to sing',null]]}]}),

 circle_({id:'atlas',space:'work',vocab:'Team',name:'Atlas launch team',description:'Ship the pilot. Keep the client close.',code:'ATLS-09',
  types:['task','decision','brief','standup','blocker','announcement','note'],whoCanInvite:'members',joinApproval:true,
  members:[person_('You','owner',{title:'Product'}),person_('Priya','admin',{title:'Lead'}),person_('Jon'),person_('Chipo'),person_('Ben','member',{title:'Client',external:true})],
  posts:[
   post_('Priya','task','Send the pricing one-pager to the client.',{isNew:true,meta:{assignee:'You',dueIn:1,priority:'High',meeting:'Mon 14 Dec'},checklist:[['Draft the numbers',true],['Legal check',false],['Send it',false]]}),
   post_('Jon','blocker','Waiting on the logo files before the site can go out.',{isNew:true,meta:{blockedOn:'Client design team'}}),
   post_('Chipo','decision','We ship the pilot to two sites first, not five.',{meta:{status:'Proposed',owner:'Priya',meeting:'Mon 14 Dec'},reactions:{ack:2}}),
   post_('Priya','task','Book the demo room.',{meta:{assignee:'Priya',dueIn:-1},resolved:true}),
   post_('Jon','task','Test the sign-up flow on a small phone.',{meta:{dueIn:3}}),
   post_('Priya','brief','Kickoff: pilot in two sites, pricing by Wednesday, review on Friday.',{ago:'1 d',meta:{meeting:'Mon 14 Dec'},reactions:{ack:3}}),
   post_('Chipo','standup','Done: onboarding copy. Next: empty states. Blockers: none.',{ago:'4 h'})],
  chat:[msg_('Priya','Review moved to Friday 10:00.',{day:'Yesterday'}),msg_('Jon','Still blocked on the logo.',{reactions:{'👍':1}}),msg_('Chipo','@You can you chase it this afternoon?'),
   msg_('Priya','',{kind:'poll',poll:{q:'Demo format on Friday?',o:['Live product','Short video','Both'],votes:[1,0,2]}})],
  unreadChat:3,
  events:[{id:'e3',title:'Client review',days:4,time:'10:00',where:'Boardroom',url:'meet.example/atlas',desc:'Walk through completed work and collect feedback.',going:['Priya','Jon'],bring:[['Demo laptop','Jon'],['Printed one-pager',null]],isNew:true},
   {id:'e4',title:'Weekly Standup',days:5,time:'09:00',where:'Online',url:'meet.example/standup',desc:'What’s done, what’s next, and blockers.',going:['Chipo'],bring:[]}]}),

 circle_({id:'fam',space:'general',vocab:'Family',name:'The Banda family',description:'Lunches, lifts and good news.',code:'HOME-33',
  types:['achievement','encouragement','reading','announcement','note'],whoCanInvite:'members',
  members:[person_('You','admin'),person_('Mum','owner'),person_('Dad','admin'),person_('Tari')],
  posts:[
   post_('Tari','achievement','I PASSED my driving test!',{isNew:true,photos:1,reactions:{celebrate:2,heart:1},ago:'1 h'}),
   post_('Mum','announcement','The mangoes are ready. Come and take some.',{ago:'1 d'}),
   post_('Dad','encouragement','Proud of you all this week. Keep going.',{ago:'2 d',reactions:{heart:3}}),
   post_('Dad','note','Who has the ladder?',{ago:'3 h',isNew:true}),
   post_('Mum','shared','Gran’s bread, written down at last.',{ago:'3 d',share:{kind:'Note',title:'Gran’s bread recipe',sub:'Note'}})],
  chat:[msg_('Mum','Lunch at one on Sunday.',{day:'Yesterday'}),msg_('Tari','Can I bring a friend?'),msg_('Dad','Bring the friend. Bring the ladder.',{reactions:{'😂':2}}),msg_('Mum','',{kind:'celebrate',what:'milestone',note:'Tari can drive!'})],
  unreadChat:1,
  events:[{id:'e5',title:'Sunday lunch',days:6,time:'13:00',where:'Home',desc:'Casual catch-up and community social time.',going:['Mum','Dad'],bring:[['Bread',null],['Juice','Dad'],['Salad',null]]}]})];
 const grace=list[1].chat[0];list[1].pinnedMsg=grace.id;return list;};

const KEY='circles-world-v3';
const fresh=()=>({circles:SEED(),calm:false,zoom:1,quiet:false,hideWords:false,mentions:true,allOn:true});
let ST=fresh();
try{const s=JSON.parse(localStorage.getItem(KEY));if(s&&Array.isArray(s.circles)){ST=s;pid=9000+Math.floor(Math.random()*1e6);}}catch(e){}
const save=()=>{try{localStorage.setItem(KEY,JSON.stringify(ST));}catch(e){}};
const uid=()=>'n'+(++pid)+Date.now().toString(36);
const circle=id=>ST.circles.find(c=>c.id===id);
const space=c=>SPACES[c.space];
const myself=c=>c.members.find(m=>m.n==='You');
const isAdmin=c=>['owner','admin'].includes(myself(c).role);
const canModerate=c=>isAdmin(c)||myself(c).role==='moderator';
const member=(c,n)=>c.members.find(m=>m.n===n);
const events=c=>c.events.filter(e=>!e.cancelled).sort((a,b)=>a.days-b.days);
const when=e=>`${e.days===0?'Today':e.days===1?'Tomorrow':'In '+e.days+' days'} · ${e.time}`;
const openQuestions=c=>c.posts.filter(p=>(p.type==='study'||p.type==='note')&&p.body.trim().endsWith('?')&&!p.resolved);
const goodNews=c=>c.posts.filter(p=>['achievement','encouragement','testimony'].includes(p.type));
const needsTeam=c=>{const open=c.posts.filter(p=>!p.resolved);return[...open.filter(p=>p.type==='blocker'),...open.filter(p=>p.type==='decision'&&p.who!=='You'&&p.my!=='ack'),...open.filter(p=>p.type==='task'&&!p.meta?.assignee)].slice(0,4);};

/* The catch-up deck, ranked as CircleHomeDigest.catchUp does: at most five cards. */
function catchUp(c){const fresh_=c.posts.filter(p=>p.isNew&&p.who!=='You');
  const names=p=>p.meta?.assignee==='You'||p.body.includes('@You');
  const rank=p=>names(p)?1:['prayer','decision'].includes(p.type)?2:['testimony','brief','devotional'].includes(p.type)?3:4;
  const reason=p=>names(p)?'Needs you':TYPES[p.type][0];
  const cards=fresh_.sort((a,b)=>rank(a)-rank(b)).map(p=>({post:p.id,rank:rank(p),reason:reason(p)}));
  if(!cards.length)return[];
  const soon=events(c).filter(e=>e.days<=7).slice(0,1).map(e=>({event:e.id,reason:c.space==='work'?'Coming up':'Gathering'}));
  return[...cards.filter(x=>x.rank<=3),...soon,...cards.filter(x=>x.rank>3)].slice(0,5);}
/* What is new, by dock place. One count for the island flags, the dock and the list. */
const news=c=>({home:0,updates:c.posts.filter(p=>p.isNew).length,chat:c.unreadChat,people:isAdmin(c)?c.requests.length:0});
const newsTotal=c=>Object.values(news(c)).reduce((a,b)=>a+b,0);
