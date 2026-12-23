'use strict';
/* One small store for the whole study space. The world and every screen read from it. Sample data only.
   Every claim carries the moment in a lecture it came from, and mastery is a plain word, never a number. */
const WORDS={solid:'Solid',getting:'Getting there',new:'New',look:'Worth a look'};
const STAR={solid:'#ffe08a',getting:'#8fd8ff',new:'#e8e6ff',look:'#ff9a8a'};
const mmss=s=>`${Math.floor(s/60)}:${String(Math.floor(s%60)).padStart(2,'0')}`;

const COURSES=[
 {id:'bio',code:'BIO 201',name:'Biochemistry',c:'#2f8f6b',exam:9},
 {id:'pm',code:'PROJECTS',name:'Leading projects',c:'#3d6fd0',exam:null},
 {id:'law',code:'LAW 105',name:'Contract law',c:'#b5562f',exam:null}];

/* c = concept: name, plain definition, lecturer's words, second in the lecture, then three other ways to say it */
const idea=(id,name,def,quote,at,state,simpler,analogy,example)=>({id,name,def,quote,at,state,simpler,analogy,example});
/* a chapter of a long lecture: title, second it starts, the written lesson in full paragraphs, extras */
const ch=(t,at,p,x={})=>({t,at,p,...x});

const LESSONS=[
{id:'enz',course:'bio',title:'Enzyme kinetics',when:'Tuesday',src:'Recorded',dur:4440,
 summary:'An enzyme speeds up a reaction by lowering its activation energy, and its speed rises with substrate until every active site is busy. Km says how much substrate it takes to get halfway to that limit. Inhibitors change Km, Vmax or both, and the pattern of change tells you where they bind.',
 chapters:[
 ch('What an enzyme actually does',0,[
  'A reaction can be favourable and still be hopelessly slow. Sugar in a jar sits for years even though burning it would release energy. What holds it back is the activation energy: the molecules have to pass through a strained, high-energy arrangement called the transition state before they can become products.',
  'An enzyme does not change where the reaction ends up. The difference in energy between substrate and product is the same with or without it, and so the equilibrium is the same too. What it changes is the height of the hill in between. It holds the substrate in a pocket, the active site, whose shape and charges fit the transition state better than they fit the starting material.',
  'Because the enzyme is not used up, one molecule can repeat this thousands of times a second. That is why a cell can control chemistry by controlling a small number of proteins.'],
  {said:[[95,'Favourable does not mean fast. Keep those two ideas apart for the rest of the term.'],[240,'The enzyme lowers the hill. It does not move the valleys on either side.']]}),
 ch('Measuring speed: initial rates',420,[
  'To compare enzymes fairly we measure the initial rate, written v0: the speed in the first moments, before much product has built up and before the substrate has noticeably run down. At that point we know how much substrate is present because we have only just added it.',
  'Run the experiment many times, each with a different starting concentration of substrate and the same small amount of enzyme. Plot each initial rate against its concentration and you get the curve this whole lecture is about. At low concentrations the line climbs almost straight. Later it bends over and flattens.',
  'The flat part is not the reaction finishing. It is a traffic limit. Every enzyme molecule is already holding a substrate, so adding more substrate cannot make any of them work sooner.'],
  {check:['Why do we measure the rate at the very start?','Because the substrate concentration is still the one we added, and there is too little product to push the reaction backwards.'],said:[[455,'Initial rate. Write it down. If you let the reaction run, you are measuring a different thing.']]}),
 ch('The Michaelis–Menten equation',755,[
  'The model has two steps. Enzyme and substrate come together to make a complex, ES, which can fall apart again. From ES the reaction can go forward, giving product and returning the free enzyme. Assume the amount of ES stays roughly steady during the period we measure, and a little algebra gives the equation below.',
  '{vmax} is the rate when all the enzyme is in the complex. It depends on how much enzyme you used: double the enzyme and you double it. {km} is the substrate concentration that gives half of Vmax. It is a concentration, measured in moles per litre, and it does not change with the amount of enzyme.',
  'Two limits make the equation easy to remember. When substrate is far below Km, the rate is nearly proportional to substrate. When substrate is far above Km, the Km in the bottom of the fraction hardly matters and the rate is close to Vmax.'],
  {formula:'v = Vmax[S] / (Km + [S])',chart:true,check:['What does a small Km tell you?','The enzyme reaches half its top speed with little substrate, so it works well even when substrate is scarce.'],stress:[755,'Km is where you are at half speed. It is a concentration, not a speed.','Said it twice'],said:[[780,'Km is where you are at half speed. It is a concentration, not a speed.'],[920,'Glucokinase has a high Km. Hexokinase has a low one. Think about why the liver wants that.']]}),
 ch('Reading a double reciprocal plot',1500,[
  'The curve is awkward to read by eye, because you never quite reach Vmax. Turning both sides of the equation upside down gives a straight line. Plot 1/v against 1/[S] and the line crosses the vertical axis at 1/Vmax and the horizontal axis at minus 1/Km.',
  'This is the Lineweaver–Burk plot. It is useful for seeing at a glance how an inhibitor changes things, and that is why examiners like it. It is less good for fitting real data: taking reciprocals stretches the small, noisy measurements at low substrate and gives them too much weight. In the laboratory, fit the curve itself by computer.'],
  {formula:'1/v = (Km/Vmax)(1/[S]) + 1/Vmax',check:['Where does the line cross the vertical axis?','At 1/Vmax.']}),
 ch('Turnover and efficiency',2010,[
  'Dividing Vmax by the total amount of enzyme gives the turnover number, kcat: how many substrate molecules one active site converts each second when it is never kept waiting. Values run from less than one to many hundreds of thousands. Carbonic anhydrase is among the fastest.',
  'A cell rarely floods an enzyme with substrate, so kcat alone can mislead. The ratio kcat/Km describes performance when substrate is scarce. It cannot be larger than the rate at which enzyme and substrate bump into each other in water, roughly 100 million to 1,000 million per mole per litre per second. Enzymes that reach this range are sometimes called catalytically perfect.']),
 ch('Inhibition',2490,[
  'An inhibitor is anything that slows the enzyme by binding to it. The useful question is where it binds, because that decides what happens to the curve.',
  'A {comp} resembles the substrate closely enough to sit in the active site. While it is there, substrate cannot get in. But the two are competing, so a large enough excess of substrate wins. Vmax is unchanged, and you need more substrate to get halfway: the apparent Km goes up.',
  'A {noncomp} binds somewhere else, and binds equally well whether or not substrate is present. Adding substrate does not remove it. In effect there is less working enzyme, so Vmax falls while Km stays where it was.',
  'An uncompetitive inhibitor binds only to the enzyme–substrate complex. It lowers Vmax and apparent Km by the same factor, which gives parallel lines on the double reciprocal plot.'],
  {table:[['Inhibitor','Apparent Km','Vmax'],['Competitive','Goes up','Same'],['Non-competitive','Same','Goes down'],['Uncompetitive','Goes down','Goes down']],check:['Can adding more substrate beat a competitive inhibitor?','Yes. With enough substrate it wins the active site, so Vmax is still reached.'],stress:[2490,'This will be on the exam: know what each inhibitor does to Km and Vmax.','Named the exam'],said:[[2490,'This will be on the exam: know what each inhibitor does to Km and Vmax.'],[2510,'Start with the competitive one.'],[2540,'It is sitting in the chair. Bring enough substrate and somebody else gets the chair.'],[2640,'The non-competitive one does not care about the chair. It breaks the table.']]}),
 ch('Inhibitors as medicines',3180,[
  'A large share of drugs work by inhibiting an enzyme. Statins resemble part of the natural substrate of HMG-CoA reductase, an early step in making cholesterol, and compete with it. Methotrexate resembles folate and blocks dihydrofolate reductase, starving fast-dividing cells of the building blocks of DNA.',
  'Some inhibitors do not let go. Aspirin transfers an acetyl group onto cyclooxygenase, and that enzyme molecule is finished; the body has to make a new one. Irreversible inhibitors like this do not follow the patterns above, because the enzyme is removed rather than occupied.']),
 ch('Regulation beyond Michaelis–Menten',3720,[
  'Not every enzyme gives the simple curve. Many enzymes that sit at control points are made of several subunits, and binding at one changes the shape of the others. Their curve is S-shaped: slow to start, then steep. A small change in substrate near the steep part makes a large change in rate.',
  'These allosteric enzymes are also switched by molecules that bind away from the active site. Often the end product of a pathway inhibits the first committed step, so the cell stops making what it already has. This is feedback inhibition, and it is where next week begins.'],
  {said:[[4380,'Next week: regulation. Read ahead on feedback inhibition.']]})],
 ideas:[
  idea('vmax','Vmax','The top speed of the reaction, reached when every active site is busy.','Past this point, more substrate buys you nothing. Every site is taken.',790,'solid','The fastest the enzyme can go.','A checkout with every till open: a longer queue does not make it serve faster.','Doubling substrate near Vmax barely changes the rate.'),
  idea('km','Km','The substrate concentration at which the reaction runs at half of Vmax.','Km is where you are at half speed. It is a concentration, not a speed.',755,'getting','How much fuel you need to get to half speed.','How loud a room must be before you catch half the words. A low number means good hearing.','Vmax 100 and Km 2: at a substrate level of 2 the rate is 50.'),
  idea('comp','competitive inhibitor','A molecule that competes with the substrate for the active site. Apparent Km rises; Vmax stays the same.','It is sitting in the chair. Bring enough substrate and somebody else gets the chair.',2540,'look','An impostor in the parking space.','Musical chairs: more real players means the impostor rarely gets a seat.','Statins compete with the natural substrate of HMG-CoA reductase.'),
  idea('noncomp','non-competitive inhibitor','A molecule that binds away from the active site and lowers Vmax without changing Km.','It does not care about the chair. It breaks the table.',2640,'new','It slows the enzyme from a side door.','Turning down the speed of a conveyor belt: more parcels do not help.','Heavy metal ions can act this way on some enzymes.')]},
{id:'prot',course:'bio',title:'Protein structure',when:'Last week',src:'Recorded',dur:3480,
 summary:'A protein is a chain of amino acids that folds into a shape, and the shape is what lets it work. Structure is described at four levels. Heat and pH can undo the folding without breaking the chain.',
 chapters:[
 ch('Amino acids and the peptide bond',0,[
  'Proteins are built from twenty standard amino acids. Each has the same backbone and a different side chain, and the side chains are where the personality lies: some avoid water, some carry charge, some form links with one another.',
  'Amino acids are joined by peptide bonds into a chain with a direction, from the free amino end to the free carboxyl end. The order of amino acids is the primary structure, and it is written in the gene.']),
 ch('Helices and sheets',900,[
  'Short stretches of the backbone settle into regular patterns held by hydrogen bonds. The alpha helix coils the chain so that each turn is tied to the next. The beta sheet lays stretches side by side. Together these are the secondary structure.'],
  {check:['What holds an alpha helix together?','Hydrogen bonds between atoms of the backbone.']}),
 ch('Folding the whole chain',1800,[
  'The {tert} is the full three-dimensional fold of one chain. In water the oily side chains tend to bury themselves in the middle while charged ones face outwards. That tendency does much of the work of folding.',
  'When a protein is built from more than one chain, their arrangement is the quaternary structure. Haemoglobin has four.'],
  {stress:[2050,'Sequence decides shape, and shape decides function. Everything else follows.','Called it important'],said:[[2050,'Sequence decides shape, and shape decides function. Everything else follows.']]}),
 ch('When proteins unfold',2760,[
  '{denat} is the loss of that folded shape through heat, extremes of pH or chemicals. The peptide bonds usually survive, so the sequence is intact, but the active site no longer exists as a site. Cooking an egg is the familiar, and irreversible, example.'])],
 ideas:[
  idea('tert','tertiary structure','The complete three-dimensional fold of a single protein chain.','Sequence decides shape, and shape decides function.',2050,'getting','The final shape of one chain.','A sentence is the letters; this is the folded paper crane.','Myoglobin’s compact ball is its tertiary structure.'),
  idea('denat','Denaturation','Loss of a protein’s folded shape, and with it its function, without breaking the chain.','You have not cut the string. You have tangled it.',2790,'solid','The protein loses its shape.','A wool jumper that felts in a hot wash: same wool, no longer a jumper.','Egg white turning solid on heating.')]},
{id:'risk',course:'pm',title:'Managing risk in real projects',when:'Sunday',src:'YouTube',dur:7080,
 summary:'A risk is an uncertain event that would matter if it happened; an issue is one that already has. Good practice is a short, owned, living list, reviewed on a rhythm. Score to start a conversation, choose a response on purpose, and keep a reserve you can explain.',
 chapters:[
 ch('Risk, issue and assumption',0,[
  'Teams lose hours arguing about words, so settle them first. A {riskw} is something that might happen and would change your outcome if it did. An issue is something that has happened. An assumption is something you are treating as true without having proved it.',
  'The distinction matters because each needs different work. You reduce or prepare for a risk. You resolve an issue. You test an assumption. A list that mixes them becomes a diary of complaints.',
  'A well written risk has three parts: the cause, the uncertain event and the effect. Compare “vendor problems” with “because our vendor has one integration engineer, the connector may slip past March, which would delay the pilot”. The second one tells you what to do.'],
  {check:['What is the difference between a risk and an issue?','A risk may happen; an issue already has.'],stress:[310,'If your risk does not name a cause, you cannot act on it.','Said it twice'],said:[[310,'If your risk does not name a cause, you cannot act on it.']]}),
 ch('Finding the risks that matter',1020,[
  'Brainstorms produce the risks people are comfortable saying aloud. To get the others, ask people to write before anyone speaks. A premortem helps: imagine it is a year from now and the project has failed, then write the story of why. It gives people permission to voice doubts without sounding disloyal.',
  'Also look at your assumptions and your dependencies, and at what went wrong on the last similar piece of work. Past projects are the cheapest evidence you have, and the most ignored.']),
 ch('Scoring without false precision',2160,[
  'The common method rates likelihood and impact, often one to five, and multiplies them. It is a sorting tool, not a measurement. A score of twelve is not twice as bad as a score of six in any meaningful sense.',
  'Watch for the rare, severe risk. One with a likelihood of one and an impact of five scores the same as a daily nuisance, and it deserves a different conversation. Where money is at stake and you have data, estimate the cost and the probability and multiply to get an expected value.'],
  {table:[['Likelihood','Impact','What to do'],['High','High','Act now, name an owner'],['Low','High','Plan the fallback'],['High','Low','Fix the process'],['Low','Low','Note it and move on']]}),
 ch('Choosing a response',3300,[
  'There are four honest choices for a threat. Avoid it by changing the plan so it cannot happen. Reduce it by lowering its likelihood or its effect. Transfer it, through insurance or contract, to someone better placed to carry it. Or accept it, deliberately and in writing.',
  '{accept} is not the same as ignoring. It names who accepted the risk, why, and what would make them reconsider. What remains after your response is the residual risk, and responses can create new, secondary risks of their own.'],
  {stress:[3420,'Accepting is a decision. Forgetting is not.','Called it important'],check:['Name the four responses to a threat.','Avoid, reduce, transfer and accept.'],said:[[3420,'Accepting is a decision. Forgetting is not.']]}),
 ch('Owners, triggers and rhythm',4500,[
  'Each risk needs one {owner}: a person, not a team. The owner does not have to do all the work, but answers for knowing its state. Give each serious risk a trigger, an observable sign that tells you to act, such as the connector not passing its first test by the end of January.',
  'Then set a rhythm. A short review every week or fortnight that asks only what changed, what is new and what can be closed will beat a long quarterly session. Closing risks matters: a list that only grows stops being read.']),
 ch('Reserves and reporting upwards',5640,[
  'Contingency is time or money set aside for identified risks. Management reserve covers what nobody foresaw, and is usually released by a sponsor. Say which is which, or the first surprise will be paid for out of the wrong one.',
  'When you report upwards, lead with the few risks that need a decision from the person in front of you. Say what you want them to decide, by when, and what happens if they do not.']),
 ch('Questions from the room',6480,[
  'Asked what to do when a sponsor does not want to hear about risk, the speaker suggested framing each one as a choice the sponsor owns, with options and a date, instead of a warning. Asked about small teams, the answer was that five risks reviewed honestly are worth more than fifty in a spreadsheet.'])],
 ideas:[
  idea('riskw','risk','An uncertain event or condition that would affect your objectives if it happened.','A risk might happen. An issue already has. Do not mix them.',140,'getting','Something that might go wrong, or right.','Cloud on the way is a risk; being rained on is an issue.','The connector may slip past March.'),
  idea('accept','Accepting a risk','A deliberate, recorded choice to take no further action, with a named person and a reason to revisit.','Accepting is a decision. Forgetting is not.',3420,'new','Choosing to live with it, on purpose.','Skipping travel insurance after reading the price, not because you never thought about it.','“Sponsor accepts a one-week slip risk; revisit if testing starts late.”'),
  idea('owner','risk owner','The one person who answers for knowing the state of a risk.','A team cannot own a risk. A name can.',4560,'solid','The person you ask about it.','The one holding the keys.','The integration lead owns the vendor risk.')]},
{id:'offer',course:'law',title:'Offer and acceptance',when:'Last Thursday',src:'Recorded',dur:3720,
 summary:'A contract starts with a clear offer and a matching acceptance. A shop display is usually only an invitation to treat. A counter-offer ends the offer it answers, and acceptance by post can bind before the letter arrives.',
 chapters:[
 ch('What makes an offer',0,[
  'An offer is a statement of terms on which someone is willing to be bound as soon as the other side accepts. It has to be definite enough that a simple “yes” would create an agreement anyone could enforce.',
  'Goods on a shelf are normally an {itt}: the customer makes the offer at the till. This was settled in Pharmaceutical Society v Boots (1953), and Fisher v Bell (1961) reached the same view of a knife in a shop window.'],
  {check:['Who makes the offer in a self-service shop?','The customer, by taking the goods to the till.'],said:[[520,'The display says come and offer me money. It does not say I am bound.']]}),
 ch('Advertisements that do bind',900,[
  'Most advertisements are invitations to treat. The well known exception is Carlill v Carbolic Smoke Ball Company (1893). The company promised money to anyone who used its product as directed and still caught influenza, and said it had deposited funds to show it meant it. The court held this was an offer to the world, accepted by doing what it asked.']),
 ch('Acceptance must mirror the offer',1800,[
  'Acceptance is unconditional agreement to the terms offered. A {counter} changes them, and so rejects the original offer, as in Hyde v Wrench (1840). A mere request for information does not.'],
  {stress:[1980,'If you change the terms, you have not accepted. You have made a counter-offer.','Called it important'],check:['After a counter-offer, can you still accept the first offer?','No. The counter-offer destroyed it.'],said:[[1980,'If you change the terms, you have not accepted. You have made a counter-offer.']]}),
 ch('Communicating acceptance',2700,[
  'As a rule acceptance counts when it reaches the offeror, and silence is not acceptance. The postal rule is the exception: where post is a reasonable way to reply, acceptance is complete when the letter is posted, following Adams v Lindsell (1818). An offer can exclude the rule by saying that notice must actually be received.'])],
 ideas:[
  idea('itt','invitation to treat','An invitation for others to make an offer. Not itself an offer.','The display says come and offer me money. It does not say I am bound.',520,'solid','A “come and ask” sign.','A menu in a window: you still have to order.','A shop advert with a price is usually only an invitation to treat.'),
  idea('counter','counter-offer','A reply that changes the terms. It ends the original offer.','If you change the terms, you have not accepted. You have made a counter-offer.',1980,'getting','“Yes, but” means no.','Handing back a form with a line rewritten: it is a new form now.','Offered £1,000, you reply £950: the £1,000 offer is gone.')]}];

/* the lecture you record in the lecture hall arrives as a new lesson */
const NEW_LESSON={id:'resp',course:'bio',title:'Cellular respiration',when:'Today',src:'Recorded',dur:2900,
 summary:'Cells release energy from glucose in stages. Glycolysis happens in the cytoplasm; the Krebs cycle and the electron transport chain happen in the mitochondrion, where most ATP is made.',
 chapters:[
 ch('Glycolysis',0,['{glyc} splits one glucose into two pyruvate in the cytoplasm. It costs two ATP to start and yields four, a net gain of two, and needs no oxygen.'],{check:['Where does glycolysis happen?','In the cytoplasm.']}),
 ch('The Krebs cycle',900,['In the mitochondrion each pyruvate is trimmed to a two-carbon unit that enters a cycle of reactions. The cycle releases carbon dioxide and, more importantly, loads carrier molecules with electrons.'],{stress:[905,'Know where each stage happens. That is the easy mark people lose.','Named the exam'],said:[[905,'Know where each stage happens. That is the easy mark people lose.']]}),
 ch('The transport chain',1800,['The carriers hand their electrons to a chain of proteins in the inner membrane. The energy pumps protons across it, and their flow back drives the enzyme that makes most of the cell’s {atp}. Oxygen takes the electrons at the end and becomes water.'])],
 ideas:[
  idea('glyc','Glycolysis','The first stage: glucose is split into two pyruvate, with a small net gain of ATP.','Glycolysis needs no oxygen and no mitochondrion.',420,'new','Cutting the sugar in half.','Breaking a large note into two smaller ones before spending.','Net gain: 2 ATP per glucose.'),
  idea('atp','ATP','The molecule cells use to carry usable energy.','ATP is the currency. Everything else is savings.',1810,'new','Pocket money for the cell.','A charged battery you hand to whoever needs power.','Muscle contraction spends ATP.')]};

/* practice: one item per idea, in the format that suits the subject */
const Q={
 vmax:{f:'choice',q:'What limits the rate once an enzyme reaches Vmax?',o:['The amount of substrate','All active sites are busy','The product has run out'],a:1,why:'Every site is occupied, so extra substrate has nowhere to go.'},
 km:{f:'number',q:'Vmax = 100 and Km = 2. What is the rate when [S] = 6?',a:75,why:'v = 100 × 6 / (2 + 6) = 75.',hint:'v = Vmax[S] / (Km + [S])'},
 comp:{f:'choice',q:'Which inhibitor raises the apparent Km but leaves Vmax the same?',o:['Competitive','Non-competitive','Uncompetitive'],a:0,why:'It competes for the active site, so enough substrate still reaches Vmax.'},
 noncomp:{f:'recall',q:'What does a non-competitive inhibitor do to Km and to Vmax?',a:'Km stays the same. Vmax goes down.'},
 tert:{f:'choice',q:'Which describes tertiary structure?',o:['The order of amino acids','The full fold of one chain','Several chains fitted together'],a:1,why:'Primary is the order; quaternary is the arrangement of several chains.'},
 denat:{f:'recall',q:'What is lost, and what usually survives, when a protein is denatured?',a:'The folded shape and function are lost. The chain of peptide bonds usually survives.'},
 riskw:{f:'choice',q:'“Our only tester has resigned and leaves on Friday.” What is this?',o:['A risk','An issue','An assumption'],a:1,why:'It has already happened. What it might cause next is the risk.'},
 accept:{f:'recall',q:'What should be recorded when a risk is accepted?',a:'Who accepted it, why, and what would make them reconsider.'},
 owner:{f:'choice',q:'Who should own a risk?',o:['The whole team','One named person','Nobody until it happens'],a:1,why:'One person answers for knowing its state.'},
 itt:{f:'choice',q:'A price tag on a jacket in a shop window is usually…',o:['An offer','An invitation to treat','An acceptance'],a:1,why:'The customer makes the offer; the shop may accept or refuse it.'},
 counter:{f:'recall',q:'What happens to an offer when it is met with a counter-offer?',a:'It is rejected and can no longer be accepted.'},
 glyc:{f:'choice',q:'Where does glycolysis take place?',o:['Mitochondrion','Cytoplasm','Nucleus'],a:1,why:'Glycolysis runs in the cytoplasm and needs no oxygen.'},
 atp:{f:'recall',q:'What is ATP for?',a:'It carries usable energy to the processes in a cell that need it.'}};

/* ---------- long lectures: everything is derived from the chapters ---------- */
/* a written lesson takes roughly a third of the lecture's own running time to read; samples here are shortened */
const hm=s=>{const h=Math.floor(s/3600),m=Math.round(s%3600/60);return h?`${h} h ${String(m).padStart(2,'0')} min`:`${m} min`;};
const chapMin=(l,i)=>Math.max(1,Math.round(((l.chapters[i+1]?.at??l.dur)-l.chapters[i].at)/180));
const readMin=l=>l.chapters.reduce((n,c,i)=>n+chapMin(l,i),0);
const chapAt=(l,sec)=>l.chapters.reduce((k,c,i)=>c.at<=sec?i:k,0);
const stressedOf=l=>l.chapters.filter(c=>c.stress).map(c=>c.stress);
const transcriptOf=l=>l.chapters.flatMap((c,n)=>(c.said||[]).map(([t,q])=>[t,q,n]));
const readOf=id=>ST.read[id]||{};
const doneCount=l=>Object.keys(readOf(l.id)).length;
const progress=l=>doneCount(l)/l.chapters.length;
const nextChapter=l=>{const i=l.chapters.findIndex((_,n)=>!readOf(l.id)[n]);return i<0?0:ST.pos[l.id]!=null&&!readOf(l.id)[ST.pos[l.id]]?ST.pos[l.id]:i;};
const current=()=>lessonById(ST.last)||lessonById('enz');

/* ---------- what the person has done ---------- */
const fresh=()=>({v:2,state:{},read:{enz:{0:1,1:1},risk:{0:1}},pos:{},marks:{},notes:{},last:'enz',budget:25,paper:'paper',done:{plan:{},taught:0},planks:0,round:null,lessons:[],renamed:{},text:1,calm:false,days:[1,1,0,1,0,0,0]});
let ST=fresh();
try{const old=JSON.parse(localStorage.getItem('study-world')||'{}');if(old.v===2)ST={...fresh(),...old};}catch(e){}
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
/* today's plan is sized to the time you have, and reads long lectures a chapter at a time */
function plan(){const d=due(),l=current(),first=nextChapter(l),budget=ST.budget;
  const n=Math.min(d.length||3,budget<=10?3:budget<=25?6:8);
  let chs=[first],m=chapMin(l,first);const room=budget-minutes(n)-(budget<=10?0:3);
  for(let i=first+1;i<l.chapters.length&&m+chapMin(l,i)<=room;i++){chs.push(i);m+=chapMin(l,i);}
  const out=[{k:'read',t:`Read ${l.title}`,s:chs.length>1?`Chapters ${first+1} to ${chs.at(-1)+1} of ${l.chapters.length}`:`Chapter ${first+1} of ${l.chapters.length}: ${l.chapters[first].t}`,m,done:!!ST.done.plan.read},
    {k:'round',t:`Practise ${n} ideas`,s:'The ones that need you most',m:minutes(n),done:!!ST.done.plan.round}];
  if(budget>10)out.push({k:'teach',t:`Explain ${d[0]?d[0].name:'one idea'}`,s:'Saying it shows the gaps',m:3,done:!!ST.done.plan.teach});
  return out;}
const tick=k=>{ST.done.plan[k]=1;ST.days[2]=1;save();};
function grade(id,right){const cur=ideaById(id).state;ST.state[id]=right?(cur==='new'||cur==='look'?'getting':'solid'):'look';save();}
