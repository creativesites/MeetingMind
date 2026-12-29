package com.craftflowtechnologies.meetingmind.feature.world.engine

/** GLSL 1.00. The phone compiles these as they are; the desktop preview adds its own version line. */
internal object Shaders {
    private const val PRECISION = """
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
"""

    // uFoot: where the companion stands; grass leans away from it.
    private const val WIND = """uniform float uT,uWind;uniform vec3 uFoot;
vec4 world(){vec4 w=uM*vec4(aP,1.);if(uWind>0.&&abs(w.y-uFoot.y-.3)<.45){vec2 q=w.xz-uFoot.xz;float r=length(q);float k=smoothstep(.85,.12,r)*min(1.,uWind*aS*22.);w.xz+=q/(r+.02)*k*.3;w.y-=k*.13;}float g=sin(uT*1.7+w.x*1.3+w.z*.7)+.5*sin(uT*3.1+w.x*2.7);w.x+=g*uWind*aS;w.z+=g*uWind*aS*.4;return w;}
"""

    const val LIT_V = """attribute vec3 aP,aN,aC;attribute float aS;uniform mat4 uM,uVP,uLVP;uniform mat3 uNm;
""" + WIND + """varying vec3 vN,vW,vC;varying vec4 vL;
void main(){vec4 w=world();vW=w.xyz;vN=uNm*aN;vC=aC;vL=uLVP*w;gl_Position=uVP*w;}"""

    val LIT_F = PRECISION + """varying vec3 vN,vW,vC;varying vec4 vL;
uniform vec3 uCol,uEye,uSun,uSunC,uSky,uGnd,uLP,uLC,uFog,uRimC;uniform vec2 uFogR;uniform float uEm,uA,uRim,uGloss,uRecv,uTexel;uniform sampler2D uSh;
float unpack(vec4 c){return dot(c,vec4(1.,1./255.,1./65025.,1./16581375.));}
void main(){vec3 n=normalize(vN);if(!gl_FrontFacing)n=-n;vec3 v=normalize(uEye-vW);vec3 base=uCol*vC;
 float sh=1.;if(uRecv>.5){vec3 p=vL.xyz/vL.w*.5+.5;if(p.x>0.&&p.x<1.&&p.y>0.&&p.y<1.){sh=0.;for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)sh+=step(p.z-.004,unpack(texture2D(uSh,p.xy+vec2(float(i),float(j))*uTexel*1.4)));sh/=9.;}}
 float d=smoothstep(-.25,.85,dot(n,uSun));
 vec3 amb=mix(uGnd,uSky,n.y*.5+.5);
 vec3 c=base*(amb+uSunC*d*(.35+.65*sh));
 vec3 lv=uLP-vW;float ld=length(lv);c+=base*uLC*max(dot(n,lv/ld)*.6+.4,0.)/(1.+ld*ld*.55);
 float f=pow(1.-max(dot(n,v),0.),2.6);c+=uRimC*f*uRim;
 c+=vec3(pow(max(dot(n,normalize(uSun+v)),0.),48.))*uGloss*sh;
 c=mix(c,base,uEm);
 float a=uA<1.?clamp(uA+f*.55,0.,1.):1.;
 c=mix(c,uFog,smoothstep(uFogR.x,uFogR.y,length(uEye-vW)));
 gl_FragColor=vec4(c,a);}"""

    const val DEPTH_V = """attribute vec3 aP;attribute float aS;uniform mat4 uM,uLVP;
""" + WIND + """void main(){gl_Position=uLVP*world();}"""

    val DEPTH_F = PRECISION + """void main(){vec4 e=fract(gl_FragCoord.z*vec4(1.,255.,65025.,16581375.));e-=e.yzww*vec4(1./255.,1./255.,1./255.,0.);gl_FragColor=e;}"""

    const val SKY_V = """attribute vec3 aP;uniform vec3 uF,uR,uU;varying vec3 vD;void main(){vD=uF+uR*aP.x+uU*aP.y;gl_Position=vec4(aP.xy,.9999,1.);}"""

    val SKY_F = PRECISION + """varying vec3 vD;uniform vec3 uTop,uMid,uHor,uSun,uMoon,uSunC;uniform float uNight,uT,uDay;
float h(vec3 p){return fract(sin(dot(p,vec3(12.9898,78.233,37.719)))*43758.5453);}
float noise(vec3 p){vec3 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);float a=mix(mix(h(i),h(i+vec3(1,0,0)),f.x),mix(h(i+vec3(0,1,0)),h(i+vec3(1,1,0)),f.x),f.y),b=mix(mix(h(i+vec3(0,0,1)),h(i+vec3(1,0,1)),f.x),mix(h(i+vec3(0,1,1)),h(i+vec3(1,1,1)),f.x),f.y);return mix(a,b,f.z);}
float fbm(vec3 p){return noise(p)*.55+noise(p*2.1)*.3+noise(p*4.3)*.15;}
void main(){vec3 d=normalize(vD);float y=max(d.y,0.);
 vec3 c=mix(uHor,uMid,smoothstep(0.,.1,y));c=mix(c,uTop,smoothstep(.09,.6,y));
 float s=max(dot(d,uSun),0.);c+=uSunC*(pow(s,900.)*1.4+pow(s,30.)*.14)*uDay;
 if(uNight>.01){float band=exp(-pow(dot(d,normalize(vec3(.75,-.35,.55)))*3.2,2.));float n=fbm(d*5.+vec3(uT*.004));
  c+=uNight*band*(vec3(.30,.22,.55)*n*n*1.3+vec3(.05,.12,.25)*fbm(d*11.));
  vec3 q=d*170.;vec3 cell=floor(q);float st=h(cell);if(st>.985){float r=length(fract(q)-.5);float tw=.6+.4*sin(uT*(1.+st*3.)+st*90.);c+=vec3(.9,.92,1.)*smoothstep(.45,.05,r)*tw*uNight*smoothstep(.02,.2,d.y);}
  float m=dot(d,uMoon);float disc=smoothstep(.9994,.99955,m);float bite=smoothstep(.9993,.9995,dot(d,normalize(uMoon+vec3(.022,.012,0.))));c=mix(c,vec3(1.,.96,.84),disc*(1.-bite)*uNight);c+=vec3(1.,.9,.7)*pow(max(m,0.),300.)*.22*uNight;}
 gl_FragColor=vec4(c,1.);}"""

    const val SIGN_V = """attribute vec3 aP;uniform mat4 uM,uVP;varying vec2 vT;varying vec3 vW;void main(){vec4 w=uM*vec4(aP,1.);vW=w.xyz;vT=vec2(aP.x*.5+.5,.5-aP.y*.5);gl_Position=uVP*w;}"""

    val SIGN_F = PRECISION + """varying vec2 vT;varying vec3 vW;uniform sampler2D uTex;uniform vec3 uLight,uFog,uEye;uniform vec2 uFogR;
void main(){vec4 c=texture2D(uTex,vT);if(c.a<.05)discard;vec3 col=mix(c.rgb*uLight,uFog,smoothstep(uFogR.x,uFogR.y,length(uEye-vW)));gl_FragColor=vec4(col,c.a);}"""

    const val WATER_V = """attribute vec3 aP;uniform mat4 uM,uVP;varying vec3 vW;void main(){vec4 w=uM*vec4(aP,1.);vW=w.xyz;gl_Position=uVP*w;}"""

    val WATER_F = PRECISION + """varying vec3 vW;uniform vec3 uEye,uDeep,uRefl,uSun,uSunC,uFog;uniform vec2 uFogR;uniform vec4 uRip[4];uniform float uT,uNight;
void main(){vec2 g=vec2(cos(vW.x*3.+uT*1.3)+cos(vW.z*5.-uT),cos(vW.z*3.5+uT*1.6)+cos(vW.x*2.2-uT*.8))*.03;float crest=0.;
 for(int i=0;i<4;i++){float age=uT-uRip[i].z;if(age>0.&&age<2.6){vec2 d=vW.xz-uRip[i].xy;float r=length(d);float w=exp(-pow((r-age*.8)*7.,2.))*(1.-age/2.6);g+=normalize(d+1e-4)*w*.5;crest+=w;}}
 vec3 n=normalize(vec3(-g.x,1.,-g.y));vec3 v=normalize(uEye-vW);float f=.25+.75*pow(1.-max(dot(n,v),0.),3.);
 vec3 c=mix(uDeep,uRefl,f)+vec3(crest*.3);c+=uSunC*pow(max(dot(reflect(-v,n),uSun),0.),60.)*.8;
 vec2 q=vW.xz*2.2,cell=floor(q);float s=fract(sin(dot(cell,vec2(12.9,78.2)))*43758.5);if(s>.93)c+=mix(vec3(.5),vec3(1.,.8,.45),uNight)*smoothstep(.2,0.,length(fract(q)-.5))*(.5+.5*sin(uT*2.+s*80.));
 c=mix(c,uFog,smoothstep(uFogR.x,uFogR.y,length(uEye-vW)));gl_FragColor=vec4(c,.97);}"""

    const val POINTS_V = """attribute vec3 aP;attribute vec3 aC;attribute float aS;attribute vec3 aN;uniform mat4 uVP;uniform float uH;varying vec4 vC;varying float vK;
void main(){gl_Position=uVP*vec4(aP,1.);gl_PointSize=clamp(aS*uH/gl_Position.w,1.,240.);vC=vec4(aC,aN.x);vK=aN.y;}"""

    val POINTS_F = PRECISION + """varying vec4 vC;varying float vK;void main(){vec2 p=gl_PointCoord*2.-1.;float r=length(p);if(r>1.)discard;float a;
 if(vK<.5)a=pow(1.-r,2.2);else if(vK<1.5)a=smoothstep(1.,.75,r);else{a=pow(1.-r,3.)+max(0.,1.-abs(p.x)*14.)*(1.-r)*.6+max(0.,1.-abs(p.y)*14.)*(1.-r)*.6+smoothstep(.2,.1,r);}
 gl_FragColor=vec4(vC.rgb,clamp(a,0.,1.)*vC.a);}"""

    const val POST_V = """attribute vec3 aP;varying vec2 v;void main(){v=aP.xy*.5+.5;gl_Position=vec4(aP.xy,0.,1.);}"""

    val BLUR_F = PRECISION + """varying vec2 v;uniform sampler2D uTex;uniform vec2 uStep;void main(){vec3 c=texture2D(uTex,v).rgb*.227;
 c+=(texture2D(uTex,v+uStep*1.385).rgb+texture2D(uTex,v-uStep*1.385).rgb)*.316;c+=(texture2D(uTex,v+uStep*3.23).rgb+texture2D(uTex,v-uStep*3.23).rgb)*.07;gl_FragColor=vec4(c,1.);}"""

    /** Soft focus above and below the focus line (the miniature look), a gentle glow and warmer colour. */
    val GRADE_F = PRECISION + """varying vec2 v;uniform sampler2D uTex,uSoft;uniform float uFocus,uTilt,uSat,uExp,uCon,uPivot,uVig;void main(){
 vec3 s=texture2D(uTex,v).rgb,b=texture2D(uSoft,v).rgb;float far=smoothstep(.17,.42,abs(v.y-uFocus));
 vec3 c=mix(s,b,far*uTilt);c+=max(b-.72,0.)*.55;float l=dot(c,vec3(.3,.59,.11));c=mix(vec3(l),c,uSat)*uExp;c=(c-uPivot)*uCon+uPivot;
 vec2 q=v-.5;c*=1.-dot(q,q)*uVig;gl_FragColor=vec4(c,1.);}"""
}
