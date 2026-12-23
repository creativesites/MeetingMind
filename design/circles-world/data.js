'use strict';
/* The circles, their words and their things. Sample data only; nothing here reaches a server.
   Each field mirrors something the app already stores: posts, messages, polls, events, bring lists,
   chains (the "relay"), shared items and members. */
const ICON={
 home:'<path d="M4 11l8-7 8 7M6 10v10h12V10M10 20v-5h4v5"/>',
 board:'<path d="M12 21v-7M12 3a6 6 0 0 0-4 10.500h8A6 6 0 0 0 12 3zM9 17l3-3 3 3"/>',
 chat:'<path d="M4 5h16v11H9l-5 4zM8 9h8M8 12h5"/>',
 events:'<path d="M5 6h14v14H5zM5 10h14M9 3v5M15 3v5M9 14h2M13 17h2"/>',
 relay:'<path d="M12 3c2 3 4 4.500 4 7.500a4 4 0 0 1-8 0C8 8 10 6.500 12 3zM7 20h10M9 17h6"/>',
 shelf:'<path d="M5 4v16M9 4v16M14 5l5 15M3 20h18"/>',
 people:'<circle cx="9" cy="8" r="3"/><circle cx="17" cy="10" r="2.300"/><path d="M3 20c0-4 2.500-6 6-6s6 2 6 6M15.500 15c3 0 5.500 1.700 5.500 5"/>',
 map:'<path d="M3 6l6-2.500 6 2.500 6-2.500V18l-6 2.500L9 18l-6 2.500zM9 3.500V18M15 6v14.500"/>',
 catch:'<path d="M5 4l9 8-9 8zM14 4l6 8-6 8"/>',
 bell:'<path d="M6 17V11a6 6 0 0 1 12 0v6l1.500 1.500h-15zM10 21h4"/>'};
const ic=n=>`<svg viewBox="0 0 24 24" aria-hidden="true">${ICON[n]||''}</svg>`;

const ORDER=['home','board','chat','events','relay','shelf','people'];

/* What each kind of circle calls things. The app's post types and reactions drive the verbs. */
const KINDS={
 learning:{label:'Study group',world:'Study grove',icon:'🎓',time:'day',
  dock:['Home','Questions','Table','Sessions','Relay','Shelf','People'],
  names:{home:'Courtyard',board:'Question tree',chat:'Round table',events:'Sessions',relay:'Study relay',shelf:'Shared shelf',people:'Classmates'},
  types:[['question','Ask a question','What are you stuck on?'],['win','Share a win','What finally clicked?'],['announce','Announcement','What should everyone know?']],
  verb:'I know this',verbDone:'Answered',other:'Me too',otherDone:'You too ✓',open:'open question',thing:'lantern',
  relay:{title:'Revision relay',line:'Take an hour. Somebody is always revising, and the lamps show who.',claim:'Take this hour'}},
 faith:{label:'Small group',world:'Hillside fellowship',icon:'🕊️',time:'dusk',
  dock:['Home','Prayer','Fire','Gather','Chain','Word','People'],
  names:{home:'The clearing',board:'Prayer tree',chat:'Fire circle',events:'Gatherings',relay:'Prayer chain',shelf:'Scripture house',people:'Our people'},
  types:[['prayer','Ask for prayer','How can we pray for you?'],['win','Share a testimony','What has God done?'],['announce','Encourage the group','A word for everyone']],
  verb:'I’m praying',verbDone:'Praying ✓',other:'Answered!',otherDone:'Answered',open:'prayer request',thing:'candle',
  relay:{title:'Prayer chain',line:'Claim an hour. Each claimed hour keeps one candle burning.',claim:'Pray this hour'}},
 work:{label:'Project team',world:'Harbour workshop',icon:'⚓',time:'day',
  dock:['Home','Tasks','Deck','Events','Rota','Briefs','Crew'],
  names:{home:'The quay',board:'Task wall',chat:'Deck table',events:'Lighthouse',relay:'Review rota',shelf:'Brief shed',people:'The crew'},
  types:[['task','Assign an action','What needs doing, and by when?'],['decision','Record a decision','What was decided?'],['blocker','Ask for unblock','What is in the way?']],
  verb:'Take it',verbDone:'Yours ✓',other:'Mark done',otherDone:'Done',open:'open item',thing:'card',
  relay:{title:'Review rota',line:'Pick a slot to review the draft, so it never waits on one person.',claim:'Take this slot'}},
 general:{label:'Friends & family',world:'Porch garden',icon:'🏡',time:'day',
  dock:['Home','Memories','Table','Meet','Turns','Letters','Family'],
  names:{home:'The porch',board:'Memory line',chat:'Long table',events:'Get-togethers',relay:'Whose turn',shelf:'Letter box',people:'Family'},
  types:[['win','Share good news','What happened?'],['question','Ask everyone','What would you like to know?'],['announce','Tell the family','What should they know?']],
  verb:'Celebrate',verbDone:'Celebrating ✓',other:'Reply',otherDone:'Replied',open:'new moment',thing:'photo',
  relay:{title:'Whose turn',line:'Cooking, lifts, the dog. Claim one so nobody has to chase.',claim:'I’ll do it'}}};

const person_=(n,dress,skin,role='Member')=>({n,dress,skin,role});
const post_=(id,who,type,text,o={})=>({id,who,type,text,replies:[],done:false,mine:false,unread:false,...o});

const SEED=[
 {id:'bio',kind:'learning',name:'BIO 201 night owls',code:'OWL4-27',next:'Biochemistry exam in 9 days',
  members:[person_('You','#3d6fd0','#8a5636'),person_('Amara','#e0655f','#7a4a2e','Owner'),person_('Tom','#2f8f6b','#c98f68'),person_('Lin','#c99a2f','#e0b08a'),person_('Sefa','#7b3a50','#6a3f28'),person_('Noor','#6a5aa8','#b27a52')],
  posts:[
   post_('q1','Tom','question','Why does a competitive inhibitor raise Km but leave Vmax alone?',{unread:true}),
   post_('q2','Lin','question','Is glycolysis aerobic or anaerobic? My notes say both.',{replies:[['Amara','It needs no oxygen. What happens next to the pyruvate does.']]}),
   post_('w1','Sefa','win','Got 9 out of 10 on the enzyme round. Kinetics finally makes sense.',{unread:true})],
  chat:[['Amara','Session is Thursday in the library, room 2.'],['Noor','I recorded Tuesday’s lecture. It’s on the shelf.'],['Tom','Legend. Quiz below, no peeking at notes.']],
  poll:{q:'Quick quiz: what does a small Km mean?',o:['Weak binding','Tight binding','Slow enzyme'],a:1,why:'The enzyme reaches half its top speed with little substrate.',votes:[1,3,0]},
  events:[{id:'e1',title:'Kinetics study session',when:'Thu 18:00',where:'Library, room 2',going:['Amara','Tom','Noor'],bring:[['Past papers','Amara'],['Snacks',null],['Whiteboard pens',null]],unread:true}],
  slots:[['16:00','Lin'],['17:00','Tom'],['18:00',null],['19:00',null],['20:00','Noor'],['21:00',null],['22:00',null],['23:00','Sefa']],
  shelf:[['Lecture: Enzyme kinetics','Noor · lesson from a recording, 1 h 14 min',true],['Cram sheet: Metabolism','Amara · one page',false],['My notes on inhibitors','Tom · note with diagrams',false]]},

 {id:'cell',kind:'faith',name:'Tuesday cell group',code:'HOPE-58',next:'Gathering on Tuesday',
  members:[person_('You','#3d6fd0','#8a5636'),person_('Grace','#6a5aa8','#6a3f28','Owner'),person_('David','#2f8f6b','#b27a52'),person_('Ruth','#e0655f','#7a4a2e'),person_('Musa','#c99a2f','#5e3a24')],
  posts:[
   post_('p1','Ruth','prayer','My mother’s operation is on Friday. Pray for calm and skilled hands.',{unread:true}),
   post_('p2','Anonymous','prayer','A hard week at work. Pray for patience.'),
   post_('t1','David','win','The job came through. Thank you for standing with me.',{unread:true})],
  chat:[['Grace','Psalm 27 this week. Read it slowly before Tuesday.'],['David','“The Lord is my light and my salvation.”'],['Ruth','See you all at seven.']],
  poll:{q:'Which study next month?',o:['Philippians','James','Psalms of ascent'],votes:[2,1,1]},
  events:[{id:'e1',title:'Cell group gathering',when:'Tue 19:00',where:'Grace’s house',going:['Grace','David'],bring:[['Tea and milk','Grace'],['Something baked',null],['A song to sing',null]],unread:false}],
  slots:[['06:00','Grace'],['07:00','David'],['08:00',null],['12:00',null],['13:00','Ruth'],['18:00',null],['21:00','Musa'],['22:00',null]],
  shelf:[['Devotional: Light in the valley','Grace · excerpt and reading link',true],['Sermon notes: Sunday','David · note',false]]},

 {id:'atlas',kind:'work',name:'Atlas launch team',code:'ATLS-09',next:'Client review in 4 days',
  members:[person_('You','#3d6fd0','#8a5636'),person_('Priya','#b5562f','#b27a52','Owner'),person_('Jon','#4f6fa0','#e0b08a'),person_('Chipo','#2f8f6b','#6a3f28')],
  posts:[
   post_('k1','Priya','task','Send the pricing one-pager to the client by Wednesday.',{unread:true}),
   post_('k2','Jon','blocker','Waiting on the logo files before the site can go out.',{unread:true}),
   post_('k3','Chipo','decision','We ship the pilot to two sites first, not five.',{done:true})],
  chat:[['Priya','Review moved to Friday 10:00.'],['Jon','Still blocked on the logo.'],['Chipo','I can chase it this afternoon.']],
  poll:{q:'Demo format on Friday?',o:['Live product','Short video','Both'],votes:[1,0,2]},
  events:[{id:'e1',title:'Client review',when:'Fri 10:00',where:'Boardroom',going:['Priya','Jon'],bring:[['Demo laptop','Jon'],['Printed one-pager',null]],unread:true}],
  slots:[['Mon am',null],['Mon pm','Jon'],['Tue am',null],['Tue pm','Chipo'],['Wed am',null],['Wed pm',null],['Thu am','Priya'],['Thu pm',null]],
  shelf:[['Meeting brief: Kickoff','Priya · decisions and actions',true],['Notes: Client call','Jon · note',false]]},

 {id:'fam',kind:'general',name:'The Banda family',code:'HOME-33',next:'Sunday lunch',
  members:[person_('You','#3d6fd0','#8a5636'),person_('Mum','#e0655f','#6a3f28','Owner'),person_('Dad','#4f6fa0','#5e3a24'),person_('Tari','#c99a2f','#8a5636')],
  posts:[
   post_('f1','Tari','win','I passed my driving test!',{unread:true}),
   post_('f2','Mum','announce','The mangoes are ready. Come and take some.'),
   post_('f3','Dad','question','Who has the ladder?')],
  chat:[['Mum','Lunch at one on Sunday.'],['Tari','Can I bring a friend?'],['Dad','Bring the friend. Bring the ladder.']],
  poll:{q:'Sunday pudding?',o:['Fruit salad','Cake'],votes:[1,2]},
  events:[{id:'e1',title:'Sunday lunch',when:'Sun 13:00',where:'Home',going:['Mum','Dad'],bring:[['Bread',null],['Juice','Dad'],['Salad',null]],unread:false}],
  slots:[['Cook Sat','Mum'],['Shopping',null],['School lift','Dad'],['Walk dog',null],['Dishes',null],['Water plants','Tari']],
  shelf:[['A letter for Gran','Tari · note',false],['Holiday photos','Mum · 12 photos',false]]}];

const KEY='circles-world-v1';
const fresh=()=>({circles:JSON.parse(JSON.stringify(SEED)),notify:{},calm:false,zoom:1});
let ST=fresh();
try{const s=JSON.parse(localStorage.getItem(KEY));if(s&&Array.isArray(s.circles))ST=s;}catch(e){}
const save=()=>{try{localStorage.setItem(KEY,JSON.stringify(ST));}catch(e){}};
const circle=id=>ST.circles.find(c=>c.id===id);
const kind=c=>KINDS[c.kind];

/* What is new, by station. One count, used by the island flags, the dock and the catch-up walk. */
function news(c){const n={home:0,board:0,chat:0,events:0,relay:0,shelf:0,people:0};
  n.board=c.posts.filter(p=>p.unread).length;n.chat=c.chatRead?0:c.chat.length?c.newChat??2:0;n.events=c.events.filter(e=>e.unread).length;return n;}
const newsTotal=c=>Object.values(news(c)).reduce((a,b)=>a+b,0);
