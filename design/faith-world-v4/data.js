'use strict';
/* What the valley needs to draw itself. Sample content only, matching the app's own sample screens in img/. */
const DAY=864e5;
const NOW=new Date(),iso=d=>`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`,TODAY=iso(NOW);
const fmt=(s,o={day:'numeric',month:'long'})=>new Date(s+'T12:00:00').toLocaleDateString('en-GB',o);
/* The church year, worked out as the app does it (core/devotional/LiturgicalCalendar): name, colour. */
function seasonOf(d){const y=d.getFullYear(),a=y%19,b=y/100|0,c=y%100,e=b%4,f=(b+8)/25|0,g=(b-f+1)/3|0,h=(19*a+b-(b>>2)-g+15)%30,l=(32+2*e+2*(c>>2)-h-c%4)%7,m=(a+11*h+22*l)/451|0,n=h+l-7*m+114;
  const D0=(yy,mm,dd)=>new Date(yy,mm,dd).getTime(),E=D0(y,(n/31|0)-1,n%31+1),t=D0(y,d.getMonth(),d.getDate()),q=k=>new Date(new Date(E).getFullYear(),new Date(E).getMonth(),new Date(E).getDate()+k).getTime();
  const xm=new Date(y,11,25),adv=new Date(y,11,25-(xm.getDay()||7)-21).getTime();
  if(t>=xm.getTime()||t<=D0(y,0,5))return'Christmas';if(t>=adv)return'Advent';if(t<q(-46))return t<=D0(y,0,13)?'Epiphany':'Ordinary Time';if(t<q(-7))return'Lent';if(t<E)return'Holy Week';if(t<q(49))return'Easter';if(t<q(56))return'Pentecost';return'Ordinary Time';}
const SEASON={now:seasonOf(NOW)};
/* Today's devotional: the app's own sample (img/devotional.jpg), in the order the app shows it. */
const DEVO={title:'Rest for the weary',ref:'Matthew 11:28-30',label:'Written with AI',
 scripture:['“Come to me, all you who labor and are heavily burdened, and I will give you rest.','Take my yoke upon you and learn from me, for I am gentle and humble in heart; and you will find rest for your souls.','For my yoke is easy, and my burden is light.”'],first:28,
 reflection:['Jesus doesn’t wait for the tired to tidy themselves up. He calls them as they are.','Rest, in his hands, isn’t a reward for finishing. It’s where the work begins.'],
 question:'Where are you trying to earn rest instead of receiving it?',
 prayer:['Lord Jesus, I come tired.','Teach me your pace today,','and let me find rest in walking with you. Amen.'],
 live:'Put your phone down for ten quiet minutes and breathe slowly.'};
/* Verse of the day, as the sample Faith home shows it (World English Bible, public domain), with the Greek behind some of its words. */
const VERSE={ref:'Philippians 4:6-7',text:'In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God.',
 words:{'anxious,':['anxious','μεριμνᾶτε','merimnate','be anxious'],'prayer':['prayer','προσευχῇ','proseuchē','prayer'],'petition':['petition','δεήσει','deēsei','petition'],'thanksgiving,':['thanks','εὐχαριστίας','eucharistias','thanksgiving'],'requests':['requests','αἰτήματα','aitēmata','requests'],'known':['known','γνωριζέσθω','gnōrizesthō','let be made known']}};
const FD={
 last:'John 3:16',
 people:[{id:'grace',name:'Grace',note:'recovering from surgery',last:''},{id:'daniel',name:'Daniel',note:'starting the new job',last:''},{id:'mum',name:'Mum',note:'rest and sleep',last:''}],
 requests:[{id:'r1',title:'Wisdom about the new job'},{id:'r2',title:'Mum’s surgery on Friday'},{id:'r3',title:'Rest and sleep'},{id:'r4',title:'My brother’s interview'}],
 stones:[{id:'s1',title:'The rent came through',story:'Three days before it was due, the work came in. We prayed on the Sunday.',rejoiced:false},{id:'s2',title:'Dad and I talked again',story:'Eight months of silence, and then an hour on the phone.',rejoiced:false}],
 sermons:[{id:'m1',title:'Abide in me',speaker:'John 15:1-11',points:['Remaining comes before doing','Fruit grows; it isn’t forced','Joy is where he is leading us']},{id:'m2',title:'The good shepherd',speaker:'John 10:11-18',points:['He knows his own by name','He doesn’t run from the wolf','There is room for more in the fold']},{id:'m3',title:'Do not worry',speaker:'Matthew 6:25-34',points:['Look at the birds','Tomorrow can wait for tomorrow','Seek the kingdom first']}]};
const F=()=>FD;
const week=()=>Array.from({length:7},(_,i)=>{const d=new Date(NOW-(6-i)*DAY);return{on:[1,3,5,6].includes(i),name:d.toLocaleDateString('en-GB',{weekday:'narrow'})};});
const PLAN={name:'The Bible in a year',days:14,done:[0,1,2,3,4],next:5,behind:0,peek:{5:'After these things, Jesus went away to the other side of the sea of Galilee, which is also called the Sea of Tiberias.'}};
const plan=()=>PLAN;
const openReq=()=>FD.requests.slice(0,3);
const READING={ref:'John 3',verses:[[16,'For God so loved the world, that he gave his one and only Son, that whoever believes in him should not perish, but have eternal life.'],[17,'For God didn’t send his Son into the world to judge the world, but that the world should be saved through him.']],marks:{}};
/* the app's highlight colours, by the names it keeps them under */
const INKS=[null,'#fff0a8','#cdeccf','#cfe2fb','#fbd3e0'];
/* A memory verse (1 Peter 5:7, World English Bible) and the app's own way of hiding words: core/faith/MemoryVerses.mask. */
const MEMORY={ref:'1 Peter 5:7',text:'casting all your worries on him, because he cares for you.',level:0,got:0};
const maskWords=(text,level)=>{let n=0;return text.split(' ').map(t=>t.replace(/\p{L}[\p{L}'’]*/gu,w=>{if(!level)return w;const hide=level===1?n%3===2:level===2?n%2===1:true;n++;return !hide?w:level>=3?w[0]+'_'.repeat(Math.min(w.length-1,8)):'_'.repeat(Math.min(w.length,10));}));};
const hiddenWords=()=>{const full=MEMORY.text.split(' ');return maskWords(MEMORY.text,MEMORY.level).map((w,i)=>w.includes('_')?i:-1).filter(i=>i>=0).map(i=>({i,w:full[i].replace(/[^\p{L}’']/gu,'')}));};
