'use strict';
/* The Bible, so every reading here is the real one. A book loads the first time it is read. */
const TEXT={},WAIT={};
const BOOK=(code,ch)=>{TEXT[code]=ch;(WAIT[code]||[]).forEach(f=>f(ch));delete WAIT[code];};
const bookOf=c=>BOOKS.find(b=>b[0]===c);
const loadBook=code=>TEXT[code]?Promise.resolve(TEXT[code]):new Promise((ok,no)=>{const first=!WAIT[code];(WAIT[code]=WAIT[code]||[]).push(ok);if(!first)return;const s=document.createElement('script');s.src=`bible/${code}.js`;s.onerror=()=>{delete WAIT[code];no(new Error(code));};document.head.appendChild(s);});
/** A passage: {b:'JHN',c:3,v:16,w:17}; no v means the whole chapter. */
function parseRef(s){const m=String(s).trim().toLowerCase().replace(/[–—]/g,'-').match(/^((?:[123]\s*)?[a-z][a-z ]*?)\.?\s*(\d+)?(?:\s*[:.]\s*(\d+)(?:\s*-\s*(\d+))?)?$/);if(!m)return null;
  const n=m[1].replace(/\s+/g,' ').replace(/^([123])\s*/,'$1 ').trim(),num=/^[123]/.test(n)?n[0]:'',base=n.replace(/^[123] /,'');
  const b=BOOKS.find(([c,name])=>name.toLowerCase()===n)||BOOKS.find(([c,name,al])=>(/^\d/.test(name)?name[0]:'')===num&&al.includes(base))||(base.length>2&&BOOKS.find(([c,name])=>name.toLowerCase().startsWith(n)));if(!b)return null;
  const c=+(m[2]||1);if(c<1||c>b[3])return null;return{b:b[0],c,...(m[3]?{v:+m[3],w:+(m[4]||m[3])}:{})};}
const refName=r=>{const n=r.b==='PSA'?'Psalm':bookOf(r.b)[1];return`${n} ${r.c}${r.v?`:${r.v}${r.w>r.v?'-'+r.w:''}`:''}`;};
/** The verses of a passage, [number, words] each. */
const versesIn=(ch,r)=>{const a=ch[r.c-1]||[],from=r.v||1,to=Math.min(r.w||a.length,a.length);return a.slice(from-1,to).map((t,i)=>[from+i,t]).filter(v=>v[1]);};
const passage=r=>loadBook(r.b).then(ch=>versesIn(ch,r));
/** The passage if its book is already here, else null (and it starts loading, then calls back). */
function verseNow(r,then){if(TEXT[r.b])return versesIn(TEXT[r.b],r);loadBook(r.b).then(()=>then?.(),()=>UI.toast('That book could not be opened'));return null;}

/* ---------- reading plans, worked out as core/faith/ReadingPlans.kt does ---------- */
const chaptersOf=l=>l.flatMap(b=>Array.from({length:b[3]},(_,i)=>({b:b[0],c:i+1})));
const spread_=(it,d)=>Array.from({length:d},(_,i)=>it.slice(Math.floor(it.length*i/d),Math.floor(it.length*(i+1)/d))).filter(x=>x.length);
const OT=BOOKS.slice(0,39),NT=BOOKS.slice(39),rl=s=>s.split('|').map(x=>[parseRef(x)]);
const PLANS=[
 {id:'year',name:'The Bible in a year',line:'Every chapter, Genesis to Revelation, in 365 days',days:spread_(chaptersOf(BOOKS),365)},
 {id:'ot-nt',name:'Old & New together',line:'A year through both Testaments side by side, with a psalm most days',days:(()=>{const o=spread_(chaptersOf(OT),365),n=spread_(chaptersOf(NT),365),p=chaptersOf([bookOf('PSA')]);return Array.from({length:365},(_,d)=>[...(o[d]||[]),...(n[d]||[]),...(d<p.length?[p[d]]:[])]);})()},
 {id:'nt90',name:'New Testament in 90 days',line:'Three chapters a day through the New Testament',days:spread_(chaptersOf(NT),90)},
 {id:'gospels30',name:'The Gospels in 30 days',line:'Matthew, Mark, Luke and John',days:spread_(chaptersOf(NT.slice(0,4)),30)},
 {id:'psaprov',name:'Psalms & Proverbs',line:'Five psalms and a proverb each day for a month',days:(()=>{const p=chaptersOf([bookOf('PSA')]),q=chaptersOf([bookOf('PRO')]);return Array.from({length:31},(_,d)=>[0,1,2,3,4].map(k=>p[d+31*k]).concat(q[d]).filter(Boolean));})()},
 {id:'advent',name:'Advent',line:'24 days of promise and waiting, to Christmas',days:rl('Isaiah 40:1-11|Isaiah 9:1-7|Isaiah 11:1-10|Jeremiah 33:14-16|Micah 5:2-5|Isaiah 7:10-14|Malachi 3:1-4|Luke 1:5-25|Luke 1:26-38|Luke 1:39-56|Matthew 1:18-25|Isaiah 35|Luke 1:57-80|Isaiah 61:1-4|Zephaniah 3:14-20|Psalm 80|Isaiah 60:1-6|John 1:1-14|Galatians 4:4-7|Romans 15:4-13|Philippians 4:4-7|Isaiah 52:7-10|Hebrews 1:1-4|Luke 2:1-20')},
 {id:'lent',name:'Lent',line:'40 days toward the cross and the empty tomb',days:rl('Joel 2:12-17|Psalm 51|Isaiah 58:1-12|Matthew 6:1-18|Matthew 4:1-11|Genesis 12:1-4|Psalm 121|John 3:1-17|Exodus 17:1-7|John 4:5-42|Psalm 95|1 Samuel 16:1-13|John 9|Ephesians 5:8-14|Ezekiel 37:1-14|John 11:1-45|Romans 8:6-11|Psalm 130|Luke 15:1-10|Luke 15:11-32|Micah 6:6-8|Psalm 32|Isaiah 43:16-21|Philippians 3:4-14|Hebrews 4:14-16|Mark 10:32-45|Isaiah 50:4-9|Psalm 22|Isaiah 53|Philippians 2:5-11|Mark 11:1-11|John 12:1-8|John 12:20-36|John 13:1-17|Luke 22:39-46|John 18|John 19:1-30|Luke 23:44-56|Psalm 16|John 20:1-18')}];
const planOf=id=>PLANS.find(p=>p.id===id);
/** One label for a day: "Genesis 1–3", "John 3; Psalm 23". Neighbouring chapters join up. */
function describe(day){const g=[];for(const r of day){const l=g[g.length-1]?.at(-1);if(l&&l.b===r.b&&!l.v&&!r.v&&r.c===l.c+1)g[g.length-1].push(r);else g.push([r]);}return g.map(a=>a.length===1?refName(a[0]):`${refName(a[0])}–${a.at(-1).c}`).join('; ');}
/* where this person is: sample progress in two plans */
const rangeSet=n=>new Set(Array.from({length:n},(_,i)=>i));
const GOING={gospels30:{done:rangeSet(23),today:24},year:{done:rangeSet(11),today:11}};
const nextOf=(p,g=GOING[p.id])=>{for(let i=0;i<p.days.length;i++)if(!g?.done.has(i))return i;return p.days.length;};
const behindOf=(p,g=GOING[p.id])=>{let n=0;for(let i=0;i<Math.min(g.today,p.days.length);i++)if(!g.done.has(i))n++;return n;};
let MAINPLAN='gospels30';
