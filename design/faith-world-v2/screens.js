'use strict';
/* The app's own screens, shown as they are. Each image in img/ is rendered from the current Android code
   (its screenshot tests); nothing here redraws them. `taps` are areas of the picture: [x, y, w, h, where]. */
const APP={
 home:{name:'Faith home',w:780,h:4175,taps:[[20,18,96,96,'back'],[615,1108,110,48,'bible'],[30,1437,720,80,'bible'],[30,1580,720,215,'devotional'],[30,1932,348,280,'pray'],[402,1932,348,280,'circles'],[30,2355,330,200,'prayerlist'],[30,2790,720,345,'plans'],[30,3452,226,204,'remembrance'],[402,3755,320,92,'sermon']]},
 bible:{name:'Bible',w:780,h:1691,taps:[[36,40,76,70,'back'],[278,1138,226,230,'plans']]},
 devotional:{name:'Today’s devotional',w:780,h:3796,taps:[[18,18,70,70,'back'],[70,2342,252,78,'pray']]},
 prayerlist:{name:'Praying for',w:780,h:1691,taps:[[30,36,70,62,'back'],[628,620,124,310,'pray']]},
 plans:{name:'Reading plans',w:780,h:1691,taps:[[30,36,70,62,'back']]},
 remembrance:{name:'Wall of Remembrance',w:780,h:1691,taps:[[24,24,70,62,'back']]},
 circles:{name:'Circles',w:780,h:1738,taps:[[24,26,62,62,'back'],[30,578,720,460,'circle']]},
 circle:{name:'Tuesday Night',w:780,h:2088,taps:[[24,24,76,76,'back']]},
 sermon:{name:'Record a sermon',w:780,h:1691,taps:[[30,14,66,62,'back']]},
 old_setup:{name:'Pray with me today: before',w:780,h:1691,taps:[[18,18,70,70,'back']]},
 old_live:{name:'Pray with me today: praying',w:780,h:1691,taps:[[18,18,70,70,'back']]}};
const pct=(v,of)=>(v/of*100).toFixed(3)+'%';
SCREENS.app={theme:'app',view(a){const s=APP[a.k];return `<div class="appscroll"><div class="appimg"><img src="img/${a.k}.jpg" alt="The app's ${esc(s.name)} screen" width="${s.w}" height="${s.h}">
  ${s.taps.map(([x,y,w,h,to])=>`<button class="hot" style="left:${pct(x,s.w)};top:${pct(y,s.h)};width:${pct(w,s.w)};height:${pct(h,s.h)}" data-do="hot" data-x="${to}" aria-label="${to==='back'?'Back':to==='pray'?'Pray with me':'Open '+APP[to].name}"></button>`).join('')}</div></div>
  <div class="apptag"><button data-do="back">‹ Back to ${a.from||'the valley'}</button><span>Your screen today, unchanged · sample content</span></div>`;},
 bind(n,a,s,fresh){if(fresh){n.classList.add('flash');const t=setTimeout(()=>n.classList.remove('flash'),1400);s.timers.push(t);}}};
function openScreen(k,from){return UI.go('app',{k,from});}
DO.hot=to=>{if(to==='back')return UI.back();if(to==='pray')return UI.closeAll(()=>enterPray({devotional:true}));openScreen(to,APP[UI.top.args.k].name);};
