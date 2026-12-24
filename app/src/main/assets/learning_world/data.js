'use strict';
/* What the app knows, as the world reads it. Kotlin builds the snapshot (WorldModel.kt) and calls
   world.setData; nothing here invents a course, a lecture or a mark. */
const WORDS={solid:'Solid',getting:'Getting there',new:'New',look:'Worth a look'};
const STAR={solid:'#ffe08a',getting:'#8fd8ff',new:'#e8e6ff',look:'#ff9a8a'};
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
let DATA={loading:true,courses:[],lectures:[],ideas:[],plan:[],due:0,practised:0,current:null,exam:null,making:null,budget:25,calm:false,dark:false};
let COURSES=[];
const hm=s=>{if(!s)return'';const h=Math.floor(s/3600),m=Math.max(1,Math.round(s%3600/60));return h?`${h} h ${String(m).padStart(2,'0')} min`:`${m} min`;};
const allLessons=()=>DATA.lectures;
const lessonById=id=>DATA.lectures.find(l=>l.id===id);
const courseById=id=>COURSES.find(c=>c.id===id);
const current=()=>lessonById(DATA.current)||DATA.lectures.find(l=>l.lesson)||null;
const plan=()=>DATA.plan;
const inCourse=id=>DATA.lectures.filter(l=>l.course===id);
const total=ls=>hm(ls.reduce((a,l)=>a+l.dur,0));
