'use strict';
/* The finishing pass: soft focus at the top and bottom (the miniature look), a gentle glow and warmer colour.
   The scene is drawn as usual (keeping anti-aliasing), copied to a texture, then redrawn through this. */
const POST_VS=`attribute vec3 aP;varying vec2 v;void main(){v=aP.xy*.5+.5;gl_Position=vec4(aP.xy,0.,1.);}`;
const BLUR=prog(POST_VS,`varying vec2 v;uniform sampler2D uTex;uniform vec2 uStep;void main(){vec3 c=texture2D(uTex,v).rgb*.227;
 c+=(texture2D(uTex,v+uStep*1.385).rgb+texture2D(uTex,v-uStep*1.385).rgb)*.316;c+=(texture2D(uTex,v+uStep*3.23).rgb+texture2D(uTex,v-uStep*3.23).rgb)*.07;gl_FragColor=vec4(c,1.);}`);
const GRADE=prog(POST_VS,`varying vec2 v;uniform sampler2D uTex,uSoft;uniform float uFocus,uTilt,uRay;uniform vec2 uSunP;uniform vec3 uRayC;void main(){
 vec3 s=texture2D(uTex,v).rgb,b=texture2D(uSoft,v).rgb;float far=smoothstep(.17,.42,abs(v.y-uFocus));
 vec3 c=mix(s,b,far*uTilt);c+=max(b-.72,0.)*.55;float l=dot(c,vec3(.3,.59,.11));c=mix(vec3(l),c,1.13);c=(c-.5)*1.05+.51;
 if(uRay>.01){vec2 d=(uSunP-v)/18.;vec2 p=v;float a=1.,l2=0.;for(int i=0;i<18;i++){p+=d;vec3 k=texture2D(uSoft,clamp(p,0.,1.)).rgb;l2+=max(dot(k,vec3(.33))-.62,0.)*a;a*=.92;}c+=uRayC*l2*uRay*.22*(1.-smoothstep(.1,1.2,length(uSunP-v)));}
 vec2 q=v-.5;c*=1.-dot(q,q)*.3;gl_FragColor=vec4(c,1.);}`);
let POST=null,postOn=true,slow=0;
function target(w,h){const t=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,t);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGB,w,h,0,gl.RGB,gl.UNSIGNED_BYTE,null);texParams();const f=gl.createFramebuffer();gl.bindFramebuffer(gl.FRAMEBUFFER,f);gl.framebufferTexture2D(gl.FRAMEBUFFER,gl.COLOR_ATTACHMENT0,gl.TEXTURE_2D,t,0);return {t,f,w,h};}
function texParams(){for(const[p,v]of[[gl.TEXTURE_MIN_FILTER,gl.LINEAR],[gl.TEXTURE_MAG_FILTER,gl.LINEAR],[gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE],[gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE]])gl.texParameteri(gl.TEXTURE_2D,p,v);}
function finish(focus,tilt,sun){if(!postOn)return;const W=cv.width,H=cv.height,w=max(1,W>>2),h=max(1,H>>2);
  gl.activeTexture(gl.TEXTURE2);
  if(!POST||POST.W!==W||POST.H!==H){if(POST){for(const t of[POST.a,POST.b]){gl.deleteTexture(t.t);gl.deleteFramebuffer(t.f);}gl.deleteTexture(POST.full);}
    const full=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,full);texParams();POST={W,H,full,a:target(w,h),b:target(w,h)};gl.bindFramebuffer(gl.FRAMEBUFFER,null);}
  gl.bindTexture(gl.TEXTURE_2D,POST.full);gl.copyTexImage2D(gl.TEXTURE_2D,0,gl.RGB,0,0,W,H,0);
  gl.disable(gl.DEPTH_TEST);gl.disable(gl.BLEND);bind(quad);
  gl.useProgram(BLUR.p);gl.uniform1i(BLUR.u.uTex,2);
  const pass_=(src,dst,x,y)=>{gl.bindFramebuffer(gl.FRAMEBUFFER,dst.f);gl.viewport(0,0,dst.w,dst.h);gl.bindTexture(gl.TEXTURE_2D,src);gl.uniform2f(BLUR.u.uStep,x,y);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);};
  pass_(POST.full,POST.a,1/w,0);pass_(POST.a.t,POST.b,0,1/h);pass_(POST.b.t,POST.a,1.6/w,0);pass_(POST.a.t,POST.b,0,1.6/h);
  gl.bindFramebuffer(gl.FRAMEBUFFER,null);gl.viewport(0,0,W,H);gl.useProgram(GRADE.p);gl.bindTexture(gl.TEXTURE_2D,POST.full);gl.uniform1i(GRADE.u.uTex,2);
  gl.activeTexture(gl.TEXTURE3);gl.bindTexture(gl.TEXTURE_2D,POST.b.t);gl.uniform1i(GRADE.u.uSoft,3);gl.uniform1f(GRADE.u.uFocus,focus);gl.uniform1f(GRADE.u.uTilt,tilt);gl.uniform1f(GRADE.u.uRay,sun?sun.k:0);gl.uniform2f(GRADE.u.uSunP,sun?sun.x:.5,sun?sun.y:1);gl.uniform3fv(GRADE.u.uRayC,sun?sun.c:[1,.9,.7]);gl.drawElements(gl.TRIANGLES,6,gl.UNSIGNED_SHORT,0);
  gl.activeTexture(gl.TEXTURE0);gl.enable(gl.DEPTH_TEST);gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);}
/** A slow phone drops the finishing pass rather than the frame rate. */
function watchSpeed(dt){if(!postOn||window.__world?.manual)return;slow=dt>.04?slow+1:max(0,slow-1);if(slow>90)postOn=false;}
