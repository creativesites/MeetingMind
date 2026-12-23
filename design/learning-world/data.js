'use strict';
/* One small store for the whole study space. The world and every screen read from it. Sample data only.
   Every claim carries the moment in a lecture it came from, and mastery is a plain word, never a number. */
const WORDS={solid:'Solid',getting:'Getting there',new:'New',look:'Worth a look'};
const STAR={solid:'#ffe08a',getting:'#8fd8ff',new:'#e8e6ff',look:'#ff9a8a'};
const mmss=s=>`${Math.floor(s/60)}:${String(Math.floor(s%60)).padStart(2,'0')}`;

const COURSES=[
 {id:'bio',code:'BIO 201',name:'Biochemistry',c:'#2f8f6b',exam:9},
 {id:'sta',code:'STA 110',name:'Statistics',c:'#3d6fd0',exam:23},
 {id:'law',code:'LAW 105',name:'Contract law',c:'#b5562f',exam:null}];

/* c = concept: name, plain definition, lecturer's words, second in the lecture, then three other ways to say it */
const idea=(id,name,def,quote,at,state,simpler,analogy,example)=>({id,name,def,quote,at,state,simpler,analogy,example});

const LESSONS=[
 {id:'enz',course:'bio',title:'Enzyme kinetics',when:'Tuesday',len:'1 h 14 min',dur:4440,
  summary:'An enzyme speeds up a reaction until its active sites are full. Km tells you how much substrate it takes to get halfway there. Inhibitors change that picture in different, testable ways.',
  stressed:[[842,'This will be on the exam: know what each inhibitor does to Km and Vmax.','Named the exam'],[2490,'Competitive fights for the site. Non-competitive does not. Say it back to me.','Said it twice']],
  sections:[
   {t:'Michaelis–Menten',body:'The speed of the reaction rises with substrate, then levels off at {vmax}. The {km} is the substrate concentration that gives half of that top speed.',formula:'v = Vmax[S] / (Km + [S])',chart:true,check:['What does a small Km tell you?','The enzyme reaches half its top speed with little substrate, so it binds that substrate readily.']},
   {t:'Inhibition',body:'A {comp} looks enough like the substrate to sit in the active site. A {noncomp} binds elsewhere and lowers how fast the enzyme can work at all.',table:[['Inhibitor','Apparent Km','Vmax'],['Competitive','Goes up','Same'],['Non-competitive','Same','Goes down'],['Uncompetitive','Goes down','Goes down']],check:['Can adding more substrate beat a competitive inhibitor?','Yes. With enough substrate it wins the active site, so Vmax is still reached.']}],
  ideas:[
   idea('vmax','Vmax','The top speed of the reaction, reached when every active site is busy.','Past this point, more substrate buys you nothing. Every site is taken.',610,'solid','The fastest the enzyme can go.','A checkout with every till open: a longer queue does not make it serve faster.','Doubling substrate near Vmax barely changes the rate.'),
   idea('km','Km','The substrate concentration at which the reaction runs at half of Vmax.','Km is where you are at half speed. It is a concentration, not a speed.',755,'getting','How much fuel you need to get to half speed.','How loud a room must be before you catch half the words. A low number means good hearing.','Vmax 100 and Km 2: at a substrate level of 2 the rate is 50.'),
   idea('comp','competitive inhibitor','A molecule that competes with the substrate for the active site. Apparent Km rises; Vmax stays the same.','It is sitting in the chair. Bring enough substrate and somebody else gets the chair.',2490,'look','An impostor in the parking space.','Musical chairs: more real players means the impostor rarely gets a seat.','Statins compete with the natural substrate of HMG-CoA reductase.'),
   idea('noncomp','non-competitive inhibitor','A molecule that binds away from the active site and lowers Vmax without changing Km.','It does not care about the chair. It breaks the table.',2640,'new','It slows the enzyme from a side door.','Turning down the speed of a conveyor belt: more parcels do not help.','Heavy metal ions can act this way on some enzymes.')]},
 {id:'ci',course:'sta',title:'Confidence intervals',when:'Monday',len:'52 min',dur:3120,
  summary:'A sample mean is an estimate, and it wobbles from sample to sample. The standard error measures that wobble. A 95% interval is a method that catches the true mean 95 times in 100.',
  stressed:[[1265,'The 95 percent is about the method, not about this one interval.','Slowed right down']],
  sections:[
   {t:'Standard error',body:'The {se} shrinks as the sample grows, but only with the square root of the size.',formula:'SE = s / √n',check:['To halve the standard error, how much bigger must the sample be?','Four times bigger.']},
   {t:'What 95% means',body:'A {cint} is built by a rule. Use the rule again and again and about 95 in 100 of the intervals hold the true mean.',check:['Is there a 95% chance the true mean is inside your one interval?','No. The true mean is fixed. The 95% describes how often the method succeeds.']}],
  ideas:[
   idea('se','standard error','How much a sample mean typically varies from sample to sample.','Standard deviation is about people. Standard error is about averages.',640,'getting','The wobble of an average.','Weigh one bag and you learn little. The average of many bags barely moves.','s = 12 and n = 36 gives a standard error of 2.'),
   idea('cint','confidence interval','A range made by a method that captures the true value a stated share of the time.','The 95 percent is about the method, not about this one interval.',1265,'look','A net that catches the truth most of the time.','Throwing a hoop at a fixed peg: the peg never moves, the hoop does.','Mean 50 with standard error 2 gives roughly 46 to 54.')]},
 {id:'offer',course:'law',title:'Offer and acceptance',when:'Last Thursday',len:'1 h 02 min',dur:3720,
  summary:'A contract starts with a clear offer and a matching acceptance. A shop display is usually only an invitation to treat. A counter-offer ends the offer it answers.',
  stressed:[[1980,'If you change the terms, you have not accepted. You have made a counter-offer.','Called it important']],
  sections:[
   {t:'Offer or invitation?',body:'Goods on a shelf are normally an {itt}: the customer makes the offer at the till. This was settled in Pharmaceutical Society v Boots (1953).',check:['Who makes the offer in a self-service shop?','The customer, by taking the goods to the till.']},
   {t:'Acceptance',body:'Acceptance must mirror the offer. A {counter} rejects the original offer, as in Hyde v Wrench (1840).',check:['After a counter-offer, can you still accept the first offer?','No. The counter-offer destroyed it.']}],
  ideas:[
   idea('itt','invitation to treat','An invitation for others to make an offer. Not itself an offer.','The display says come and offer me money. It does not say I am bound.',520,'solid','A “come and ask” sign.','A menu in a window: you still have to order.','A shop advert with a price is usually only an invitation to treat.'),
   idea('counter','counter-offer','A reply that changes the terms. It ends the original offer.','If you change the terms, you have not accepted. You have made a counter-offer.',1980,'getting','“Yes, but” means no.','Handing back a form with a line rewritten: it is a new form now.','Offered for £1,000, you reply £950: the £1,000 offer is gone.')]}];

/* the lecture you record in the lecture hall arrives as a new lesson */
const NEW_LESSON={id:'resp',course:'bio',title:'Cellular respiration',when:'Today',len:'just now',dur:2900,
  summary:'Cells release energy from glucose in stages. Glycolysis happens in the cytoplasm; the Krebs cycle and the electron transport chain happen in the mitochondrion, where most ATP is made.',
  stressed:[[905,'Know where each stage happens. That is the easy mark people lose.','Named the exam']],
  sections:[{t:'Three stages',body:'{glyc} splits glucose into two pyruvate. The Krebs cycle then strips electrons, and the transport chain uses them to make most of the {atp}.',check:['Where does glycolysis happen?','In the cytoplasm.']}],
  ideas:[
   idea('glyc','Glycolysis','The first stage: glucose is split into two pyruvate, with a small net gain of ATP.','Glycolysis needs no oxygen and no mitochondrion.',420,'new','Cutting the sugar in half.','Breaking a large note into two smaller ones before spending.','Net gain: 2 ATP per glucose.'),
   idea('atp','ATP','The molecule cells use to carry usable energy.','ATP is the currency. Everything else is savings.',1310,'new','Pocket money for the cell.','A charged battery you hand to whoever needs power.','Muscle contraction spends ATP.')]};

/* practice: one item per idea, in the format that suits the subject */
const Q={
 vmax:{f:'choice',q:'What limits the rate once an enzyme reaches Vmax?',o:['The amount of substrate','All active sites are busy','The product has run out'],a:1,why:'Every site is occupied, so extra substrate has nowhere to go.'},
 km:{f:'number',q:'Vmax = 100 and Km = 2. What is the rate when [S] = 6?',a:75,why:'v = 100 × 6 / (2 + 6) = 75.',hint:'v = Vmax[S] / (Km + [S])'},
 comp:{f:'choice',q:'Which inhibitor raises the apparent Km but leaves Vmax the same?',o:['Competitive','Non-competitive','Uncompetitive'],a:0,why:'It competes for the active site, so enough substrate still reaches Vmax.'},
 noncomp:{f:'recall',q:'What does a non-competitive inhibitor do to Km and to Vmax?',a:'Km stays the same. Vmax goes down.'},
 se:{f:'number',q:'The sample standard deviation is 12 and n = 36. What is the standard error?',a:2,why:'12 / √36 = 12 / 6 = 2.',hint:'SE = s / √n'},
 cint:{f:'choice',q:'What does “95% confidence” describe?',o:['The chance the true mean is in this interval','How often the method captures the true mean','The share of data inside the interval'],a:1,why:'The true mean is fixed. The percentage is about the method over many samples.'},
 itt:{f:'choice',q:'A price tag on a jacket in a shop window is usually…',o:['An offer','An invitation to treat','An acceptance'],a:1,why:'The customer makes the offer; the shop may accept or refuse it.'},
 counter:{f:'recall',q:'What happens to an offer when it is met with a counter-offer?',a:'It is rejected and can no longer be accepted.'},
 glyc:{f:'choice',q:'Where does glycolysis take place?',o:['Mitochondrion','Cytoplasm','Nucleus'],a:1,why:'Glycolysis runs in the cytoplasm and needs no oxygen.'},
 atp:{f:'recall',q:'What is ATP for?',a:'It carries usable energy to the processes in a cell that need it.'}};

const TRANSCRIPT={enz:[[830,'So here is the part I want you to hold on to.'],[842,'This will be on the exam: know what each inhibitor does to Km and Vmax.'],[858,'Start with the competitive one.'],[871,'It looks like the substrate, so it sits in the active site.'],[889,'Add enough substrate and you push it out of the way.'],[902,'So the top speed is unchanged, but you need more to get halfway.']]};

/* ---------- what the person has done ---------- */
const fresh=()=>({state:{},done:{plan:{},taught:0},planks:0,round:null,lessons:[],renamed:{},text:1,calm:false,days:[1,1,0,1,0,0,0]});
let ST=fresh();
try{ST={...fresh(),...JSON.parse(localStorage.getItem('study-world')||'{}')};}catch(e){}
const save=()=>{try{localStorage.setItem('study-world',JSON.stringify(ST));}catch(e){}};
const allLessons=()=>[...ST.lessons.includes('resp')?[NEW_LESSON]:[],...LESSONS];
const lessonById=id=>allLessons().find(l=>l.id===id);
const courseById=id=>COURSES.find(c=>c.id===id);
const ideasAll=()=>allLessons().flatMap(l=>l.ideas.map(i=>({...i,lesson:l,state:ST.state[i.id]||i.state,name:ST.renamed[i.id]||i.name})));
const ideaById=id=>ideasAll().find(i=>i.id===id);
/* due: anything worth a look first, then new and getting there */
const RANK={look:0,new:1,getting:2,solid:3};
const due=(filter)=>ideasAll().filter(i=>i.state!=='solid'&&(!filter||filter(i))).sort((a,b)=>RANK[a.state]-RANK[b.state]);
const roundIds=filter=>{let l=due(filter);if(!l.length)l=ideasAll().filter(i=>!filter||filter(i));return l.slice(0,6).map(i=>i.id);};
const minutes=n=>Math.max(1,Math.round(n*.8));
/* today's plan: three steps, each a real action, ticking off as it is done */
function plan(){const d=due(),weak=d[0];
  return[
   {k:'round',t:`Practise ${Math.min(6,d.length)||3} ideas`,s:'The ones that need you most',m:minutes(Math.min(6,d.length)||3),done:!!ST.done.plan.round},
   {k:'read',t:'Read “Enzyme kinetics”',s:'Your exam is in 9 days',m:6,done:!!ST.done.plan.read},
   {k:'teach',t:`Explain ${weak?weak.name:'one idea'} to Zuri`,s:'Saying it out loud shows the gaps',m:3,done:!!ST.done.plan.teach}];}
const tick=k=>{ST.done.plan[k]=1;ST.days[2]=1;save();};
function grade(id,right){const cur=ideaById(id).state;ST.state[id]=right?(cur==='new'||cur==='look'?'getting':'solid'):'look';save();}
