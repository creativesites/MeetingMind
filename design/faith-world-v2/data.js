'use strict';
/* What the valley needs to draw itself. Sample content only, matching the sample screens in img/. */
const DAY=864e5;
const NOW=new Date(),TODAY=NOW.toISOString().slice(0,10);
const fmt=(s,o={day:'numeric',month:'long'})=>new Date(s+'T12:00:00').toLocaleDateString('en-GB',o);
const DEVO={title:'Rest in the middle of the work',ref:'Matthew 11:28-30'};
/* Verse of the day, as the sample Faith home shows it (World English Bible, public domain). */
const VERSE={ref:'Philippians 4:6-7',text:'In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God.'};
const FD={
 last:'John 3:16',
 people:[{id:'grace',name:'Grace',note:'recovering from surgery',last:''},{id:'daniel',name:'Daniel',note:'starting the new job',last:''},{id:'mum',name:'Mum',note:'rest and sleep',last:''}],
 requests:[{id:'r1',title:'Wisdom about the new job'},{id:'r2',title:'Mum’s surgery on Friday'},{id:'r3',title:'Rest and sleep'},{id:'r4',title:'My brother’s interview'}],
 stones:[{id:'s1',title:'The rent came through'},{id:'s2',title:'Dad and I talked again'}],
 sermons:[{id:'m1',title:'Sunday service',speaker:'Record Sunday'}],
 circle:{name:'Tuesday Night',posts:[{id:'p1',who:'Olive',c:'#e0655f'},{id:'p2',who:'Ben',c:'#2f8f6b'},{id:'p3',who:'Chidi',c:'#4f8fd8'}]}};
const F=()=>FD;
const week=()=>Array.from({length:7},(_,i)=>{const d=new Date(NOW-(6-i)*DAY);return{on:[1,3,5,6].includes(i),name:d.toLocaleDateString('en-GB',{weekday:'narrow'})};});
const plan=()=>({done:[0,1,2,3,4,5],next:6,days:Array.from({length:12},(_,i)=>i),name:'The Bible in a year',pct:6/365});
const openReq=()=>FD.requests.slice(0,3);
