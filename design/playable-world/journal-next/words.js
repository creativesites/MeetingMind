'use strict';
/* The tour of what is new, and the wording pass. Every "now" line is copied from the app today. */
const WORDS=[
  ['Journal',[
    ['A new question every day, picked from a list of ten','No daily question. A blank page, plus your own unfinished lines if you want them.'],
    ['What do you want to remember about today?','Nothing. If there is nothing worth asking, Zuri says nothing.'],
    ['A quiet notification at nine. Pages you hide never come back.','One quiet notification at nine. Hidden pages never appear in it.'],
    ['Write or speak, and watch it stand up off the paper.','Say it or write it. It stands up off the page.'],
    ['Tap what you see.','Tap anything to hear the line behind it.']]],
  ['Seeds',[
    ['No ideas planted yet.','Nothing here yet. Say an idea before it slips away.'],
    ['Planted, not watered yet.','Planted. Add a thought and it sprouts.'],
    ['Paste any public YouTube video link to extract retention bytes, quotes, and an actionable checklist.','Paste a YouTube link. You get the key ideas, quotes and a checklist.']]],
  ['Practices',[
    ['Nothing planted yet. Plant something you’d like to do more of.','What would you like more of? Plant it here.'],
    ['Tap a bed to choose a practice.','Tap a bed to tend it.']]],
  ['Sky',[
    ['Constellations appear as themes come back in your reflections.','Write about something a few times and it gets its own stars.'],
    ['Stand still and look up.','Every reflection you keep is a star. Look up.']]],
  ['Keepsakes',[
    ['Nothing sealed yet.','Write to a later you. It stays shut until the day you pick.'],
    ['Write what you want your future self to hear…','Dear later me…']]],
  ['When something fails',[
    ['Authentication failed.','That didn’t unlock it. Try again.'],
    ['Zuri has no model to read with yet. Choose one in Setup, or let Zuri think over the internet in Journal helpers.','Zuri can’t read yet. Turn on cloud help in Journal helpers, or download a phone model in Setup.']]]];

SCREENS.words={theme:'paper',view(){return bar('Better words',"",{close:true})+`<div class="body stagger"><p class="soft">Rules used here: say what happens, use the words you would say out loud, no pressure, and no line that could be read two ways.</p>${WORDS.map(([place,l])=>`<div class="card2"><h3>${place}</h3>${l.map(([a,b])=>`<p class="was"><span>Now</span>${esc(a)}</p><p class="now"><span>New</span>${esc(b)}</p>`).join('')}</div>`).join('')}</div>`;}};

const TOUR=[
  ['read','book','Read a whole page on the board','Scroll it, let it play, or listen. The glade follows along.'],
  ['write','pen','Write with Zuri beside you','Questions that quote you, or none at all.'],
  ['thread','pin','Follow a thread','Everything you wrote about Mum, in your own words.'],
  ['seed','seeds','Read a seed’s story','The same board, out in the seed garden.'],
  ['letter','keepsakes','Open a letter to yourself','The one that is ready today.'],
  ['stars','sky','Read your stars','What a constellation is made of.'],
  ['words','tune','Better words','The wording, before and after.']];
SCREENS.tour={theme:'paper',view(){return bar('What’s new',"",{close:true})+`<div class="body stagger"><p class="soft">Your little world, with rituals and journeys gone. Pick something to try. All the pages here are made up.</p>${TOUR.map(([k,i,t,l])=>`<button class="item tour" data-do="tourGo" data-x="${k}">${icon(i)}<span class="grow"><b>${t}</b><small>${l}</small></span></button>`).join('')}</div>`;}};
const longPage=()=>openPages().find(p=>splitParas(p.text).length>4)||openPages()[0];
DO.tourGo=k=>{if(k==='words')return UI.replace('words',{});
  UI.closeAll(()=>{if(k==='write')return ASK.open();const doc=k==='read'?pageDoc(longPage()):k==='thread'?threadDoc('Mum'):k==='seed'?seedDoc('s1'):k==='letter'?capsuleDoc('c1'):skyDoc('Walking');
    JW.book=null;if(doc.page)JW.idx=max(0,JW.list().indexOf(doc.page));READ.open(doc);});};

/* a button to come back to the list */
{const b=document.createElement('button');b.className='round';b.id='newb';b.setAttribute('aria-label','What’s new');b.innerHTML=icon('shuffle').replace(/<path[^>]*>/,'<path d="M12 4l2 5.500 5.500 2-5.500 2L12 19l-2-5.500-5.500-2 5.500-2z"/>');b.onclick=()=>{READ.quiet();READ.play=false;if(scene==='jw'&&JW.view==='read')paint();UI.go('tour',{});};$('ui').appendChild(b);}

/* the journal glade offers the last page, too */
{const P=PLACES.journal,panel0=P.panel;P.panel=S=>panel0(S)+`<div class="row" style="margin-top:7px"><button class="btn" data-a="rlast">${icon('book')}Read my last page here</button></div>`;
  ACT.rlast=()=>{JW.book=null;JW.idx=0;const p=openPages()[0];if(p){JW.idx=max(0,JW.list().indexOf(p));READ.open(pageDoc(p));}};}
