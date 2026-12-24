'use strict';
/* The written parts: what is wrong with Work today, where every screen goes, and the list of screens. */
const fig=(f,cap)=>`<figure class="shot"><img src="audit/${f}.jpg" alt="${cap}" loading="lazy"><figcaption>${cap}</figcaption></figure>`;
const finding=(n,t,body,figs='')=>`<article class="finding"><span>${n}</span><div><h3>${t}</h3><p>${body}</p>${figs?`<div class="shots">${figs}</div>`:''}</div></article>`;
const MOVED=[
 ['Town, List view, Work Today','Work (town or list)','town'],['Projects city, town Projects','Projects','projects'],['Town project page, project page behind “All”, made page','Project','project:atlas'],
 ['Make a page','Shared page','share:atlas'],['Tasks list, Kanban, “All”, Promises card','Promises and Board','promises'],['Task sheet','Promise','promise:t1'],
 ['Decisions pane','Decisions','decisions'],['Brief, X-Ray','Brief','brief:atlas'],['Timeline, “What Zuri did”','Project → History','project:atlas'],
 ['Calendar tab, Scheduler','Meetings, Book a meeting','meetings'],['Prepare screen and sheet, Grill me','Prepare','prepare:m1'],['Wrap-up deck, done screen, follow-up sheet','Wrap-up, Follow-up','wrapup:w1'],
 ['Drop it in, change review, town post room, four capture buttons','Add','add'],['Inbox, inbox item','Inbox','inbox'],['Notes tab','Library and Note','library'],
 ['People and Organisations tabs, person and organisation pages','People, Person','people'],['Ask screen, scoped Ask sheet, town ask field','Ask','ask'],
 ['Friday wrap, Weekly review, Friday sweep','This week','week'],['Tidy up, “How much Zuri does”, lock','Project → More','project:atlas'],['Work settings','Work settings','settings'],['Bytes, streak chips','“Things need you” and lanterns on the houses','town'],
 ['Recorder, note editor, meeting transcript, document viewer','Unchanged, shared with the whole app','']];
const DOCS={
audit:{title:'What is wrong today',view(){return head('Audit of Work as built on 23 December','It has been redesigned five times, and each time screens were added and none removed.','Checked by reading the code and rendering it with sample data. Not checked on a phone.')
  +cta(btn('open','See the new design',{x:'town',i:'arrow'}),btn('open','Where each screen goes',{x:'moved',k:'quiet'}))
  +finding(1,'Two homes and three project pages','The town has a “List view” that is a second Work app with its own bottom bar. One project has a town page, an older page behind “All”, and a made page.',fig('project-town','The town’s project page')+fig('project-list','The page behind “All” (test sample data)'))
  +finding(2,'The town never hears about meetings','The town is given projects, tasks, people and notes. It is given no next meeting and no wrap-up, so preparing and sorting, the heart of Work, are missing from the home.')
  +finding(3,'After 7 pm it hides what needs you','The card says “Day’s done” while the badge says 4. Zuri says “Morning” at any hour, and the header says “before 10:30” all day.',fig('town-night','Four things need you; the card says done'))
  +finding(4,'“Write a note” opens a list','It should open a blank note.')
  +finding(5,'It does not fit a phone','Eight places in a bar that shows five and a half. House signs cut to the first word (“HIRING:”). Only four projects get a house. Bubbles cover the houses.',fig('town-projects','Projects in the town'))
  +finding(6,'Inner pages have no shared shape','Rows of white boxes or bare lists with nothing to do first, each screen in its own style, nothing connecting them to the town. A wrap-up title can take a third of the screen.',fig('wrapup','Wrap-up')+fig('inbox','Inbox'))
  +finding(7,'A second 3D engine','The town is a web page inside the app. Personal and the other worlds use the app’s own engine, so Work behaves and ages differently.')
  +sec('The fix',card('<ol class="steps"><li>One home, one page per thing.</li><li>One shape for every page: its world, where it stands, one next step, then detail.</li><li>Play that means something: a done task is a new floor, a kept item lands in its crate.</li><li>Build it on the app’s own engine, like Personal.</li></ol>'));}},
moved:{title:'Where each screen goes',view(){return head('Nothing is removed','Every screen today has one place in the new design.')
  +rows(MOVED.map(([from,to,g])=>row({t:to,s:'Was: '+from,go:g?['open',g]:null})));}}};

const INDEX=[['Read first',[['audit','What is wrong today'],['moved','Where each screen goes']]],
 ['Home',[['town','Work: the town'],['list','Work: as a list'],['empty','First day']]],
 ['Projects',[['projects','Projects'],['project:atlas','Project'],['project:northwind','Locked project'],['share:atlas','Shared page'],['brief:atlas','Brief'],['decisions','Decisions']]],
 ['Meetings',[['meetings','Meetings'],['prepare:m1','Prepare'],['wrapup:w1','Wrap-up'],['followup','Follow-up'],['schedule','Book a meeting']]],
 ['Promises',[['promises','Promises'],['board','Board'],['promise:t1','A promise']]],
 ['Capture and notes',[['add','Add or paste'],['inbox','Inbox'],['library','Library'],['note:n1','A note']]],
 ['People and more',[['people','People'],['person:priya','A person'],['ask','Ask'],['week','This week'],['settings','Work settings']]]];
const indexHtml=()=>INDEX.map(([g,l])=>`<p class="kicker">${g}</p><div class="index">${l.map(([k,n])=>`<button ${act('jump',k)} aria-current="${k===route+(ARG?':'+ARG:'')}">${n}</button>`).join('')}</div>`).join('');
function paintSide(){const s=document.getElementById('side');if(!s)return;const y=s.scrollTop,d=PAGES[route];
  s.innerHTML=`<h1>Work, redesigned</h1><p class="small">Tap the phone to use it. Tap things in the world too.</p>${indexHtml()}${d?.about?`<div class="aboutbox"><p class="kicker">This screen replaces</p><p>${d.about.replaces}</p><p class="kicker">What changes</p><p>${d.about.change}</p></div>`:''}`;s.scrollTop=y;}
