'use strict';
/* Sample data for one person's week. Everything on screen is computed from this, so ticking,
   sorting and choosing change the page and the world together. */
const PROJECTS=[
 {id:'atlas',name:'Atlas booking app',short:'ATLAS',color:'#5b5bd6',health:'late',done:4,total:7,news:3,
  stands:'Booking is designed and the payment step is next. The launch date needs your call.',
  clash:{label:'Launch date',a:['14 October','Planning chat','2 Oct'],b:['21 October','Call with Priya','today'],picked:null},
  facts:[['Budget','12,000','Planning chat'],['Payments','Card and mobile wallet','Call with Priya'],['Pilot','3 salons','Kickoff']],
  steps:['Customer picks a time','Pays the deposit','Gets a reminder the day before'],
  missing:'Nobody has said who tests the payment step.'},
 {id:'harbour',name:'Harbour Café rebrand',short:'HARBOUR',color:'#1f9d8b',health:'risk',done:3,total:8,news:2,
  stands:'Two logo routes are with the owner. Menu printing waits on the choice.',facts:[['Deadline','Before the spring menu','Owner email'],['Routes','Wave and Anchor','Design chat']],steps:['Owner picks a route','Menu layout','Print proof'],missing:'No printing budget yet.'},
 {id:'hiring',name:'Hiring two engineers',short:'HIRING',color:'#e8833a',health:'good',done:5,total:6,news:0,
  stands:'One offer accepted. The second candidate has a final call this week.',facts:[['Offers','1 accepted, 1 open','Hiring notes']],steps:['Final call','Offer','Start date'],missing:''},
 {id:'northwind',name:'Northwind accounts',short:'NORTHWIND',color:'#c2417a',health:'good',done:2,total:5,news:0,locked:true,stands:'',facts:[],steps:[],missing:''}];

const PEOPLE=[
 {id:'priya',name:'Priya Shah',role:'Client, Atlas',dress:'#2f8f6b'},
 {id:'sam',name:'Sam Ortiz',role:'Engineering',dress:'#4f8fd8'},
 {id:'lena',name:'Lena Park',role:'Harbour Café owner',dress:'#8a66cc'},
 {id:'marco',name:'Marco Diaz',role:'Designer',dress:'#c9744f'}];

/* who: 'me' = you owe it, otherwise that person owes you */
const PROMISES=[
 {id:'t1',t:'Send the revised quote to Priya',who:'me',to:'priya',p:'atlas',due:'2 days late',late:1,done:0,q:'“I’ll send you the new number by Monday.”',src:'Call with Priya · 04:12'},
 {id:'t2',t:'Book the design review room',who:'me',to:'sam',p:'atlas',due:'Today',done:0,q:'“I’ll get a room for Thursday.”',src:'Atlas weekly · 21:40'},
 {id:'t3',t:'Two menu layouts for Lena',who:'me',to:'lena',p:'harbour',due:'Fri',done:0,q:'“You’ll have both layouts Friday.”',src:'Harbour walk-through · 09:03'},
 {id:'t4',t:'Sandbox keys from the bank',who:'sam',p:'atlas',due:'Yesterday',late:1,done:0,q:'“I’ll chase the bank for the keys.”',src:'Atlas weekly · 12:05'},
 {id:'t5',t:'Sign-off on the logo route',who:'lena',p:'harbour',due:'Wed',done:0,q:'“Give me till Wednesday.”',src:'Harbour walk-through · 18:22'},
 {id:'t6',t:'Scorecard for the final candidate',who:'marco',p:'hiring',due:'Tomorrow',done:0,q:'“I’ll write it up tonight.”',src:'Hiring sync · 07:48'}];

const MEETINGS=[
 {id:'m1',t:'Atlas weekly',day:'Today',time:'14:00',in:'in 40 min',p:'atlas',who:['priya','sam'],next:1},
 {id:'m2',t:'Harbour walk-through',day:'Wed',time:'10:30',p:'harbour',who:['lena','marco']},
 {id:'m3',t:'Final candidate call',day:'Thu',time:'16:00',p:'hiring',who:['marco']}];
const PAST=[{id:'w1',t:'Call with Priya',day:'Today 09:10',p:'atlas',len:'32 min',wrap:1},{id:'w2',t:'Hiring sync',day:'Yesterday',p:'hiring',len:'18 min'},{id:'w3',t:'Harbour kickoff',day:'Last Tue',p:'harbour',len:'47 min'}];

const AGENDA=[
 {t:'Agree the launch date',why:'Your notes say 14 and 21 October',on:1},
 {t:'The revised quote',why:'You promised it for Monday',on:1},
 {t:'Bank sandbox keys',why:'Sam owes them since yesterday',on:1},
 {t:'Who tests payments',why:'Nobody has said',on:0}];

/* the wrap-up of the morning call */
const WRAP=[
 {k:'Decided',t:'Launch moves to 21 October',q:'“Let’s say the twenty-first and stop moving it.”',at:'18:40'},
 {k:'To do',t:'Send the revised quote to Priya',q:'“I’ll send you the new number by Monday.”',at:'04:12'},
 {k:'Owed to you',t:'Priya shares the logo files',q:'“I’ll drop the files in today.”',at:'27:02'},
 {k:'Decided',t:'Deposit is 20 percent',q:'“Twenty percent, not a flat fee.”',at:'11:15'},
 {k:'To do',t:'Draft the reminder message',q:'“Can you write the reminder text?”',at:'29:30'}];

const DECISIONS=[
 {id:'d1',t:'Launch moves to 21 October',p:'atlas',when:'Today',src:'Call with Priya · 18:40',ok:0},
 {id:'d2',t:'Deposit is 20 percent, not a flat fee',p:'atlas',when:'Today',src:'Call with Priya · 11:15',ok:0},
 {id:'d3',t:'Phase one ships without single sign-on',p:'atlas',when:'6 Oct',src:'Kickoff · 22:01',ok:1},
 {id:'d4',t:'Menu goes down to one page',p:'harbour',when:'1 Oct',src:'Harbour kickoff · 31:10',ok:1}];

const NOTES=[
 {id:'n1',t:'Call with Priya',p:'atlas',k:'Meeting',words:4200,when:'Today'},
 {id:'n2',t:'Planning chat with Claude',p:'atlas',k:'Pasted',words:6420,when:'2 Oct'},
 {id:'n3',t:'Owner email: spring menu',p:'harbour',k:'Email',words:640,when:'1 Oct'},
 {id:'n4',t:'Design chat: two routes',p:'harbour',k:'Pasted',words:2100,when:'30 Sep'},
 {id:'n5',t:'Hiring notes',p:'hiring',k:'Written',words:380,when:'28 Sep'}];

const INBOX=[
 {id:'i1',t:'Atlas statement of work.pdf',k:'PDF · 4 pages',line:'Fees and a revised timeline for phase one.',to:'atlas'},
 {id:'i2',t:'Voice note from Lena',k:'Voice · 0:48',line:'“Can the menu come a week early?”',to:'harbour'},
 {id:'i3',t:'A link about wallet fees',k:'Link',line:'Pricing page for mobile wallet payments.',to:'atlas'}];

const P=id=>PROJECTS.find(p=>p.id===id)||PROJECTS[0];
const who=id=>PEOPLE.find(p=>p.id===id)||{id,name:'Someone',role:'',dress:'#8a66cc'};
const first=id=>who(id).name.split(' ')[0];
const open=()=>PROMISES.filter(t=>!t.done);
const mine=()=>open().filter(t=>t.who==='me');
const theirs=()=>open().filter(t=>t.who!=='me');
