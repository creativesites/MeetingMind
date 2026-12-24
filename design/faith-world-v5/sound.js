'use strict';
/* Each place has its own quiet sound when sound is on: wind, water, birds or crickets, all made here, no files. */
const AIR={morning:[500,.018,'birds'],word:[900,.02,'birds'],table:[420,.012,'birds'],prayer:[300,.02,'crickets'],trail:[650,.03,'birds'],study:[950,.026,'birds'],make:[620,.02,'birds'],write:[520,.02,'birds'],stones:[1100,.028,'birds'],chapel:[420,.014,'birds'],pray:[300,.024,'crickets'],map:[380,.02,'']};
let air=null,airT=0;
function airTick(dt){if(!soundOn){if(air){air.g.gain.setTargetAtTime(0,ac.currentTime,.3);}return;}if(!ac)return;
  if(!air){const n=ac.sampleRate*3,b=ac.createBuffer(1,n,ac.sampleRate),d=b.getChannelData(0);let v=0;for(let i=0;i<n;i++){v=v*.97+(Math.random()*2-1)*.03;d[i]=v*6;}for(let i=0;i<4000;i++)d[i]=d[i]*(i/4000)+d[n-4000+i]*(1-i/4000);const s=ac.createBufferSource();s.buffer=b;s.loop=true;s.loopEnd=(n-4000)/ac.sampleRate;const f=ac.createBiquadFilter();f.type='lowpass';const g=ac.createGain();g.gain.value=0;s.connect(f).connect(g).connect(ac.destination);s.start();air={f,g};}
  let k=AIR[scene==='map'?'map':here]||AIR.morning;if(here==='walk'){const u=Math.round(WK.u);k=[[500,.016,'birds'],[1300,.034,'birds'],[600,.016,'birds'],[800,.024,'birds'],[300,.012,''],[420,.014,'crickets'],[260,.02,'crickets']][u];}
  air.f.frequency.setTargetAtTime(k[0]*(1+.3*sin(T*.4)),ac.currentTime,.6);air.g.gain.setTargetAtTime(k[1]*(1+.3*sin(T*.23)),ac.currentTime,.8);
  airT-=dt;if(airT<0){airT=1.5+Math.random()*4;if(k[2]==='birds'&&env.night<.5){const f=1900+Math.random()*1300,n=2+(Math.random()*3|0);for(let i=0;i<n;i++)beep(f*(1+(i%2)*.14),.09,.012,i*.12);}if(k[2]==='crickets')for(let i=0;i<4;i++)beep(3900,.035,.006,i*.07,'triangle');}}
