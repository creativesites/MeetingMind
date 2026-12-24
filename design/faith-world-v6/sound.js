'use strict';
/* Each place has its own quiet sound when sound is on: wind, water, birds or crickets, all made here, no files. */
const AIR={morning:[500,.018,'birds'],word:[900,.02,'birds'],table:[420,.012,'birds'],prayer:[300,.02,'crickets'],trail:[650,.03,'birds'],study:[950,.026,'birds'],make:[620,.02,'birds'],write:[520,.02,'birds'],stones:[1100,.028,'birds'],chapel:[420,.014,'birds'],church:[240,.012,''],pray:[300,.024,'crickets'],map:[380,.02,'']};
let air=null,airT=0,padT=0,padI=0;
/* a slow, soft chord under the quiet places */
const PADS=[[131,196,330],[110,165,262],[87,175,262],[98,196,294]],PADIN={church:1,pray:1,morning:1,chapel:1,study:.6,stones:.7,write:.6};
function pad_(f,v){const o=ac.createOscillator(),g=ac.createGain(),l=ac.createBiquadFilter(),t=ac.currentTime;o.type='triangle';o.frequency.value=f;l.type='lowpass';l.frequency.value=620;g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(v,t+3.2);g.gain.linearRampToValueAtTime(0,t+9.5);o.connect(l).connect(g).connect(ac.destination);o.start(t);o.stop(t+9.6);}
function airTick(dt){if(!soundOn){if(air){air.g.gain.setTargetAtTime(0,ac.currentTime,.3);}return;}if(!ac)return;
  /* nothing sounds while a service is being recorded */
  if(IM.id==='church'&&CH.view==='rec'){air?.g.gain.setTargetAtTime(0,ac.currentTime,.2);return;}padT-=dt;const pv=STILL.on?1.3:PADIN[here]||0;if(padT<0&&pv&&!RD.p){padT=6.6;for(const f of PADS[padI++%4])pad_(f,.02*pv);}
  if(!air){const n=ac.sampleRate*3,b=ac.createBuffer(1,n,ac.sampleRate),d=b.getChannelData(0);let v=0;for(let i=0;i<n;i++){v=v*.97+(Math.random()*2-1)*.03;d[i]=v*6;}for(let i=0;i<4000;i++)d[i]=d[i]*(i/4000)+d[n-4000+i]*(1-i/4000);const s=ac.createBufferSource();s.buffer=b;s.loop=true;s.loopEnd=(n-4000)/ac.sampleRate;const f=ac.createBiquadFilter();f.type='lowpass';const g=ac.createGain();g.gain.value=0;s.connect(f).connect(g).connect(ac.destination);s.start();air={f,g};}
  let k=AIR[scene==='map'?'map':here]||AIR.morning;if(here==='walk'){const u=Math.round(WK.u);k=[[500,.016,'birds'],[1300,.034,'birds'],[600,.016,'birds'],[800,.024,'birds'],[300,.012,''],[420,.014,'crickets'],[260,.02,'crickets']][u];}
  air.f.frequency.setTargetAtTime(k[0]*(1+.3*sin(T*.4)),ac.currentTime,.6);air.g.gain.setTargetAtTime(k[1]*(1+.3*sin(T*.23)),ac.currentTime,.8);
  airT-=dt;if(airT<0){airT=1.5+Math.random()*4;if(k[2]==='birds'&&env.night<.5){const f=1900+Math.random()*1300,n=2+(Math.random()*3|0);for(let i=0;i<n;i++)beep(f*(1+(i%2)*.14),.09,.012,i*.12);}if(k[2]==='crickets')for(let i=0;i<4;i++)beep(3900,.035,.006,i*.07,'triangle');}}
