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
 stones:[{id:'s1',title:'The rent came through',story:'Three days before it was due, the work came in. We prayed on the Sunday.',rejoiced:false},{id:'s2',title:'Dad and I talked again',story:'Eight months of silence, and then an hour on the phone.',rejoiced:false}],
 sermons:[{id:'m1',title:'Abide in me',speaker:'John 15'},{id:'m2',title:'The good shepherd',speaker:'John 10'},{id:'m3',title:'Do not worry',speaker:'Matthew 6'}]};
const F=()=>FD;
const week=()=>Array.from({length:7},(_,i)=>{const d=new Date(NOW-(6-i)*DAY);return{on:[1,3,5,6].includes(i),name:d.toLocaleDateString('en-GB',{weekday:'narrow'})};});
const PLAN={name:'The Bible in a year',days:14,done:[0,1,2,3,4],next:5,behind:0};
const plan=()=>PLAN;
const openReq=()=>FD.requests.slice(0,3);
/* A memory verse (1 Peter 5:7, World English Bible) and the app's own way of hiding words: core/faith/MemoryVerses.mask. */
const MEMORY={ref:'1 Peter 5:7',text:'casting all your worries on him, because he cares for you.',level:0};
const maskWords=(text,level)=>{let n=0;return text.split(' ').map(t=>t.replace(/\p{L}[\p{L}'’]*/gu,w=>{if(!level)return w;const hide=level===1?n%3===2:level===2?n%2===1:true;n++;return !hide?w:level>=3?w[0]+'_'.repeat(Math.min(w.length-1,8)):'_'.repeat(Math.min(w.length,10));}));};
