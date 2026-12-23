'use strict';
/* One small store for the faith space. The world and every screen read from it. Sample data only.
   Scripture is quoted from the King James Version. */
const DAY=864e5;
const iso=d=>new Date(d-d.getTimezoneOffset()*6e4).toISOString().slice(0,10);
const NOW=new Date(),TODAY=iso(NOW),ago=n=>iso(new Date(NOW-n*DAY));
const fmt=(s,o={day:'numeric',month:'long'})=>new Date(s+'T12:00:00').toLocaleDateString('en-GB',o);
const since=d=>{const n=Math.round((new Date(TODAY)-new Date(d))/DAY);return n<=0?'today':n===1?'yesterday':n+' days ago';};
const uid=()=>Math.random().toString(36).slice(2,9);

const BIBLE={
 'Psalm 23':[1,['The Lord is my shepherd; I shall not want.','He maketh me to lie down in green pastures: he leadeth me beside the still waters.','He restoreth my soul: he leadeth me in the paths of righteousness for his name’s sake.','Yea, though I walk through the valley of the shadow of death, I will fear no evil: for thou art with me; thy rod and thy staff they comfort me.','Thou preparest a table before me in the presence of mine enemies: thou anointest my head with oil; my cup runneth over.','Surely goodness and mercy shall follow me all the days of my life: and I will dwell in the house of the Lord for ever.']],
 'Psalm 46':[1,['God is our refuge and strength, a very present help in trouble.','Therefore will not we fear, though the earth be removed, and though the mountains be carried into the midst of the sea;','Though the waters thereof roar and be troubled, though the mountains shake with the swelling thereof. Selah.','There is a river, the streams whereof shall make glad the city of God, the holy place of the tabernacles of the most High.','God is in the midst of her; she shall not be moved: God shall help her, and that right early.','The heathen raged, the kingdoms were moved: he uttered his voice, the earth melted.','The Lord of hosts is with us; the God of Jacob is our refuge. Selah.','Come, behold the works of the Lord, what desolations he hath made in the earth.','He maketh wars to cease unto the end of the earth; he breaketh the bow, and cutteth the spear in sunder; he burneth the chariot in the fire.','Be still, and know that I am God: I will be exalted among the heathen, I will be exalted in the earth.','The Lord of hosts is with us; the God of Jacob is our refuge. Selah.']],
 'John 15:1-8':[1,['I am the true vine, and my Father is the husbandman.','Every branch in me that beareth not fruit he taketh away: and every branch that beareth fruit, he purgeth it, that it may bring forth more fruit.','Now ye are clean through the word which I have spoken unto you.','Abide in me, and I in you. As the branch cannot bear fruit of itself, except it abide in the vine; no more can ye, except ye abide in me.','I am the vine, ye are the branches: He that abideth in me, and I in him, the same bringeth forth much fruit: for without me ye can do nothing.','If a man abide not in me, he is cast forth as a branch, and is withered; and men gather them, and cast them into the fire, and they are burned.','If ye abide in me, and my words abide in you, ye shall ask what ye will, and it shall be done unto you.','Herein is my Father glorified, that ye bear much fruit; so shall ye be my disciples.']],
 'Matthew 11:28-30':[28,['Come unto me, all ye that labour and are heavy laden, and I will give you rest.','Take my yoke upon you, and learn of me; for I am meek and lowly in heart: and ye shall find rest unto your souls.','For my yoke is easy, and my burden is light.']],
 'Philippians 4:6-8':[6,['Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God.','And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus.','Finally, brethren, whatsoever things are true, whatsoever things are honest, whatsoever things are just, whatsoever things are pure, whatsoever things are lovely, whatsoever things are of good report; if there be any virtue, and if there be any praise, think on these things.']],
 'Lamentations 3:22-24':[22,['It is of the Lord’s mercies that we are not consumed, because his compassions fail not.','They are new every morning: great is thy faithfulness.','The Lord is my portion, saith my soul; therefore will I hope in him.']],
 'Isaiah 40:28-31':[28,['Hast thou not known? hast thou not heard, that the everlasting God, the Lord, the Creator of the ends of the earth, fainteth not, neither is weary? there is no searching of his understanding.','He giveth power to the faint; and to them that have no might he increaseth strength.','Even the youths shall faint and be weary, and the young men shall utterly fall:','But they that wait upon the Lord shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint.']],
 'Matthew 6:9-13':[9,['After this manner therefore pray ye: Our Father which art in heaven, Hallowed be thy name.','Thy kingdom come. Thy will be done in earth, as it is in heaven.','Give us this day our daily bread.','And forgive us our debts, as we forgive our debtors.','And lead us not into temptation, but deliver us from evil: For thine is the kingdom, and the power, and the glory, for ever. Amen.']]};
const FEELINGS=[['Anxious','Philippians 4:6-8'],['Tired','Matthew 11:28-30'],['Afraid','Psalm 46'],['Low','Lamentations 3:22-24'],['Worn out','Isaiah 40:28-31'],['Thankful','Psalm 23']];
const VOTD=[['Lamentations 3:22-24',1],['Psalm 46',9],['Matthew 11:28-30',0],['Psalm 23',1],['Philippians 4:6-8',0],['Isaiah 40:28-31',3],['John 15:1-8',3]];
const votd=()=>{const[r,i]=VOTD[Math.floor(Date.parse(TODAY)/DAY)%VOTD.length];return{ref:r,n:BIBLE[r][0]+i,text:BIBLE[r][1][i]};};
const vref=(ref,n)=>{const c=ref.split(':')[0];return c+':'+n;};

/* A sample devotional, written for this prototype. In the app it is the person's chosen devotional. */
const DEVO={title:'Beside still waters',ref:'Psalm 23',verse:2,
  body:['A shepherd does not drive sheep to water. He leads, and waits while they drink. Notice the order in the verse: lying down comes before walking on.','Many mornings start the other way round: walking first, fast, and rest only if something is left at the end. The psalm begins with someone who has already stopped.','You do not have to feel calm to sit by the water. You only have to sit.'],
  question:'Where could you lie down today before you walk on?',prayer:'Lord, lead me beside still waters today. Slow me where I hurry, and restore what is worn. Amen.'};

const PLANSET=[
 {id:'john',name:'The Gospel of John',line:'21 days, a chapter a day',days:Array.from({length:21},(_,i)=>'John '+(i+1))},
 {id:'psalms',name:'Psalms for hard days',line:'7 days',days:['Psalm 23','Psalm 46','Psalm 27','Psalm 34','Psalm 91','Psalm 121','Psalm 139']},
 {id:'proverbs',name:'Proverbs',line:'31 days of wisdom',days:Array.from({length:31},(_,i)=>'Proverbs '+(i+1))}];

function seedData(){return{v:1,
 kept:[ago(1),ago(2),ago(4)],
 last:'John 15:1-8',hl:{'John 15:1-8:5':1},memory:[{ref:'Psalm 46',n:10}],fs:19,
 plan:{id:'john',done:[0,1,2,3,4,5,6,7,8]},
 people:[{id:'mum',name:'Mum',note:'Knee operation on Friday',last:ago(1),count:14},{id:'david',name:'David',note:'Looking for work',last:ago(3),count:6},{id:'ruth',name:'Ruth and Sam',note:'New baby',last:TODAY,count:3},{id:'church',name:'Our church',note:'The youth weekend',last:ago(6),count:2}],
 requests:[{id:'r1',title:'Peace about the move',body:'We have to decide by the end of the month.',d:ago(12),answered:null},{id:'r2',title:'Patience with the children',body:'',d:ago(20),answered:null}],
 stones:[{id:'s1',title:'The rent came through',cat:'Provision',d:ago(40),situation:'We were short for the month and I could not see how.',prayedFor:'Enough to cover the rent.',happened:'A refund I had forgotten about arrived two days before it was due.',learned:'I worry far ahead of the day.',verse:'Lamentations 3:23',shared:true},
   {id:'s2',title:'Dad and I talked again',cat:'Family',d:ago(120),situation:'Nearly a year without a real conversation.',prayedFor:'A way back.',happened:'He rang on my birthday and we talked for an hour.',learned:'',verse:'',shared:false}],
 notes:[{id:'n1',kind:'Reflection',title:'Abiding is not striving',body:'Read John 15 on the bus. A branch does not try hard. It stays joined.',d:ago(1),ref:'John 15:1-8'},
   {id:'n2',kind:'Blessing',title:'Three good things',body:'Sun on the kitchen table. David laughing. An early night.',d:ago(2),ref:''}],
 sermons:[{id:'m1',title:'Abide',speaker:'Pastor Grace Banda',d:ago(3),mins:34,ref:'John 15:1-8',carry:'Ten minutes of quiet before the phone.',
   points:[['Stay before you do','John 15:1-8','03:10'],['Pruning is care, not rejection','John 15:1-8','14:45'],['Fruit grows, it is not made','John 15:1-8','26:02']],
   transcript:[['02:30','Turn with me to John fifteen. Jesus says, I am the vine, ye are the branches.'],['03:10','Before he asks for any fruit, he asks you to stay. Stay before you do.'],['14:45','Pruning is not rejection. The gardener only takes that much care over a branch he means to keep.'],['26:02','You cannot manufacture fruit. A branch that stays joined will bear it in season.'],['31:40','So this week, give him ten minutes of quiet before you give the day to your phone.']]}],
 circle:{name:'Tuesday house group',code:'RIVER-42',posts:[
   {id:'p1',who:'Thandi',c:'#e0655f',kind:'Prayer request',text:'My interview is on Thursday morning. Please pray for a clear head.',n:4,mine:false},
   {id:'p2',who:'Joseph',c:'#2f8f6b',kind:'Testimony',text:'The test results came back clear. Thank you all for praying.',n:9,mine:false},
   {id:'p3',who:'Mercy',c:'#4f8fd8',kind:'Verse',text:'“They are new every morning: great is thy faithfulness.” Holding this one this week.',n:3,mine:false}]},
 personal:false,lock:false,carry:'Ten minutes of quiet before the phone.'};}

const KEY='faith-world-v1';
const DB={d:null,
  load(){try{const s=JSON.parse(localStorage.getItem(KEY));this.d=s&&s.v===1?s:seedData();}catch(e){this.d=seedData();}},
  save(){try{localStorage.setItem(KEY,JSON.stringify(this.d));}catch(e){}},
  reset(){this.d=seedData();this.save();}};
DB.load();
const F=()=>DB.d;
/* A lamp is lit for any day something was kept. Nothing is ever lost by missing a day. */
const keep=()=>{if(!F().kept.includes(TODAY)){F().kept.push(TODAY);DB.save();return true;}DB.save();return false;};
const week=()=>Array.from({length:7},(_,i)=>{const d=ago(6-i);return{d,on:F().kept.includes(d),name:fmt(d,{weekday:'narrow'})};});
const plan=()=>{const p=F().plan&&PLANSET.find(x=>x.id===F().plan.id);if(!p)return null;const done=F().plan.done;let next=p.days.findIndex((_,i)=>!done.includes(i));if(next<0)next=p.days.length-1;return{...p,done,next,pct:done.length/p.days.length};};
const person_=id=>F().people.find(p=>p.id===id);
const waiting=()=>F().people.filter(p=>p.last!==TODAY);
const openReq=()=>F().requests.filter(r=>!r.answered);
function prayed(id){const p=person_(id);if(!p||p.last===TODAY)return;p.last=TODAY;p.count++;keep();}
