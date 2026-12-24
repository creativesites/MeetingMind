'use strict';
/* The review beside the world: things to try, light, choices, and answers to copy. */
const REVIEW=(()=>{
  const R=$('review'),show=on=>{R.classList.toggle('on',on);if(!on)$('planb').focus({preventScroll:true});};
  const at=(id,then)=>{show(false);if(UI.stack.length)UI.closeAll();if(TALK.on)TALK.shut(true);setTimeout(()=>{open(id);setTimeout(()=>then?.(PLACES[id]?.S),REDUCED?200:1100);},60);};
  const TRY=[['Have tea with Zuri','Tap the tea table or Zuri’s face. Let it read the journal, then type something back.','garden',()=>act('tea')],
    ['Pour water and grow something','Drag the can around. Flowers come up where the water lands, and stay.','garden',()=>act('water')],
    ['Pick Zuri up','Drag Zuri into the air and let go. The pond is also an option.','garden',()=>{feel('side',4);say('Don’t you dare.',zTop(),3);}],
    ['Feed the koi, push the swing','Tap the pond three times. Tap the swing, then swipe it.','garden',S=>PLAY.feed(S,1.8,1.5)],
    ['Shake the memory tree','Swipe through the leaves and catch the gold one. The lanterns are your last pages.','journal',()=>{}],
    ['Fling a seed','Pull back from the jar and let go. The idea it hits wakes up.','seeds',()=>{}],
    ['Hold a bed to tend it','Keep a finger on a bed until the ring closes.','practices',()=>{}],
    ['Draw a constellation','Join stars with a finger, and catch the falling one.','sky',()=>act('up')],
    ['Rub the wax off a pot','Rub the sealed red one. Shake the others.','keepsakes',()=>{}],
    ['Throw the ball','The guard dog fetches.','privacy',()=>act('fetchB')],
    ['Read The Tea','Your week as a newspaper with one reader.','garden',()=>act('paper')]];
  $('tries').innerHTML=TRY.map((t,i)=>`<div class="try"><div><h3>${t[0]}</h3><p>${t[1]}</p></div><button data-try="${i}" aria-label="Take me there: ${t[0]}">Take me there</button></div>`).join('');
  $('tries').onclick=e=>{const b=e.target.closest('[data-try]');if(!b)return;const t=TRY[+b.dataset.try];at(t[2],t[3]);};
  const LIGHT=[['day','Day'],['dusk','Dusk'],['night','Night']],WEA=[['clear','Clear'],['rain','Rain'],['petals','Petals']];
  const paintL=()=>{$('light').innerHTML=LIGHT.map(([k,l])=>`<button data-l="${k}" aria-pressed="${timeName===k}">${l}</button>`).join('')+WEA.map(([k,l])=>`<button data-w="${k}" aria-pressed="${WX.kind===k}">${l}</button>`).join('');};
  $('light').onclick=e=>{const b=e.target.closest('button');if(!b)return;if(b.dataset.l)timeName=b.dataset.l;else WX.kind=b.dataset.w;const k=b.dataset.l?'l':'w',v=b.dataset[k];paintL();$('light').querySelector(`[data-${k}="${v}"]`).focus();};
  const DEC=[['pay','How should talking to Zuri count?','A chat that eats the allowance stops feeling like a friend.',['One tea is one action, up to 12 replies','Every reply is one action','Chat has its own separate allowance'],0],
    ['voice','How does Zuri talk on day one?','People can change it any time.',['Best friend','Ask at the first tea','Warm, best friend is a choice'],0],
    ['news','The Tea newspaper','It would use the weekly letter’s place and its sources.',['Offer paper or letter','Paper replaces the letter','Leave it out'],0],
    ['wild','Flowers you pour','They are only for joy, and hold no data.',['They stay','They change with the seasons','Only for that visit'],0],
    ['go','Overall','',['Build it','Build it with my changes','Another round first'],null]];
  let ans={};try{ans=JSON.parse(localStorage.getItem('personal-next-answers')||'{}');}catch(e){}
  const keep=()=>{try{localStorage.setItem('personal-next-answers',JSON.stringify(ans));}catch(e){}};
  const paintD=()=>{$('decs').innerHTML=DEC.map(([id,q,w,o,rec])=>`<div class="dec"><h3>${q}</h3>${w?`<p>${w}${rec!=null?` My pick: ${o[rec].toLowerCase()}.`:''}</p>`:''}<div class="set" role="group" aria-label="${q}">${o.map((t,i)=>`<button data-d="${id}" data-i="${i}" aria-pressed="${ans[id]===i}">${t}</button>`).join('')}</div></div>`).join('');};
  $('decs').onclick=e=>{const b=e.target.closest('[data-d]');if(!b)return;const{d,i}=b.dataset;ans[d]=+i;keep();paintD();$('decs').querySelector(`[data-d="${d}"][data-i="${i}"]`).focus({preventScroll:true});};
  $('notes').value=ans.notes||'';$('notes').oninput=e=>{ans.notes=e.target.value;keep();};
  $('copyfb').onclick=async()=>{const t='Personal world review\n'+DEC.map(([id,q,,o])=>`- ${q} ${ans[id]!=null?o[ans[id]]:'(not answered)'}`).join('\n')+(ans.notes?`\n\nNotes: ${ans.notes}`:'');try{await navigator.clipboard.writeText(t);$('copied').textContent='Copied';}catch(e){$('notes').value=t;$('notes').select();$('copied').textContent='Copy it from the box above';}};
  $('planb').onclick=()=>{paintL();show(true);R.scrollTop=0;};$('rclose').onclick=()=>show(false);
  paintL();paintD();
  $('zb').onclick=()=>act('tea');
  return{start(){}};
})();
