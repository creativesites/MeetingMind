'use strict';
/* ---------- start ---------- */
$('mapb').innerHTML=ic('map');$('findb').innerHTML=icon('search');$('askb').innerHTML=ic('ask');$('setb').innerHTML=icon('tune');
$('mapb').onclick=()=>wipe(()=>{show('map');});$('findb').onclick=openSearch;$('askb').onclick=()=>openAsk(scene==='town'&&here==='library'?PLACES.library.S.pick:null);$('setb').onclick=openSettings;
applyPrefs();paintTags();show(PLACES[location.hash.slice(1)]?location.hash.slice(1):location.hash==='#map'?'map':'quad');
if(!gl){$('list').hidden=false;paintList();}else requestAnimationFrame(loop);
window.__world={manual:false,step(s){manual=true;this.manual=true;for(let t=0;t<s;t+=1/30)update(1/30);render();},show,travel,act,tap,project,get scene(){return scene;},get here(){return here;}};
