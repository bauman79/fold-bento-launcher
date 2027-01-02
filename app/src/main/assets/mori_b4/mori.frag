#version 300 es
precision highp float;
precision highp int;
uniform highp sampler2D base,ex,srcLip,mood,path;
uniform vec3 view;
uniform float state[26];
out vec4 frag;
#ifndef DOYUN
vec3 B(float x,float y){return textureLod(base,(vec2(x,y)+.5)/vec2(1031.,1526.),0.).rgb*255.;}
#else /* DOYUN */
// Doyun's own proportions. Every motion below is written in one shared face space; D places it on his portrait.
float span(float y){return clamp((y-440.)/190.,0.,1.)*(1.-clamp((y-760.)/200.,0.,1.));}
vec2 D(float x,float y){
 float t=span(y),v=y<440.?y-3.6:y<630.?436.4+(y-440.)*1.149474:y<754.?654.8+(y-630.)*1.190323:y+48.4;
 return vec2(526.6+2.5*t+(x-527.5-5.5*t)*(.987+.203*t),v);
}
vec2 Di(float x,float v){
 float y=v<436.4?v+3.6:v<654.8?440.+(v-436.4)/1.149474:v<802.4?630.+(v-654.8)/1.190323:v-48.4;
 float t=span(y);return vec2((x-526.6-2.5*t)/(.987+.203*t)+527.5+5.5*t,y);
}
vec3 B(float x,float y){vec2 q=D(x,y);x=q.x;y=q.y;return textureLod(base,(vec2(x,y)+.5)/vec2(1031.,1526.),0.).rgb*255.;}
#endif /* DOYUN */
vec3 V(float x,float y){return textureLod(srcLip,(vec2(x,y)+.5)/vec2(1536.,1024.),0.).rgb*255.;}
vec3 E(float x,float y){return textureLod(ex,(vec2(x,y)+.5)/vec2(1536.,1024.),0.).rgb*255.;}
#ifndef DOYUN
const float seam[141]=float[141](633.1468,633.1236,633.0919,633.0496,632.9957,632.9314,632.8611,632.7942,632.7458,632.7343,632.7747,632.8692,633.0032,633.1513,633.2891,633.4016,633.4847,633.5429,633.5836,633.6107,633.6209,633.6072,633.5653,633.4986,633.4162,633.3268,633.2340,633.1365,633.0302,632.9114,632.7777,632.6294,632.4694,632.3026,632.1327,631.9606,631.7854,631.6088,631.4356,631.2696,631.1082,630.9417,630.7601,630.5595,630.3438,630.1214,629.9021,629.6961,629.5127,629.3571,629.2308,629.1362,629.0818,629.0811,629.1434,629.2655,629.4289,629.6058,629.7692,629.9021,630.0009,630.0728,630.1304,630.1864,630.2488,630.3158,630.3723,630.3952,630.3677,630.2946,630.2010,630.1156,630.0539,630.0150,629.9897,629.9644,629.9208,629.8378,629.6990,629.5011,629.2562,628.9893,628.7293,628.5009,628.3193,628.1905,628.1132,628.0815,628.0869,628.1209,628.1770,628.2513,628.3399,628.4386,628.5419,628.6453,628.7463,628.8451,628.9446,629.0483,629.1589,629.2775,629.4026,629.5298,629.6534,629.7679,629.8703,629.9594,630.0353,630.0999,630.1581,630.2176,630.2851,630.3616,630.4399,630.5085,630.5572,630.5815,630.5821,630.5617,630.5237,630.4714,630.4078,630.3337,630.2464,630.1414,630.0155,629.8703,629.7131,629.5558,629.4105,629.2877,629.1964,629.1461,629.1456,629.1953,629.2825,629.3858,629.4857,629.5705,629.6367);
#else /* DOYUN */
const float seam[141]=float[141](631.2952,631.3887,631.6196,631.8723,632.0475,632.1197,632.1346,632.1547,632.2230,632.3491,632.5038,632.6484,632.7557,632.8206,632.8518,632.8633,632.8682,632.8741,632.8805,632.8757,632.8438,632.7791,632.6893,632.5837,632.4693,632.3550,632.2506,632.1548,632.0562,631.9389,631.7933,631.6278,631.4583,631.2935,631.1344,630.9745,630.8063,630.6281,630.4508,630.2870,630.1370,630.0018,629.8819,629.7721,629.6614,629.5416,629.4138,629.2879,629.1821,629.1132,629.0930,629.1223,629.1951,629.2996,629.4239,629.5601,629.7103,629.8781,630.0492,630.1995,630.3138,630.3958,630.4557,630.5009,630.5328,630.5456,630.5354,630.5037,630.4576,630.3995,630.3314,630.2720,630.2479,630.2723,630.3290,630.3882,630.4268,630.4334,630.4113,630.3665,630.2998,630.2051,630.0767,629.9149,629.7322,629.5554,629.4072,629.2879,629.1707,629.0350,628.8777,628.7137,628.5729,628.4865,628.4690,628.5026,628.5570,628.6121,628.6692,628.7410,628.8386,628.9629,629.1009,629.2380,629.3726,629.5168,629.6696,629.8172,629.9523,630.0782,630.2052,630.3417,630.4929,630.6547,630.8184,630.9742,631.1105,631.2225,631.3163,631.4008,631.4773,631.5355,631.5651,631.5681,631.5651,631.5732,631.5839,631.5713,631.5141,631.4116,631.2730,631.1029,630.9077,630.7099,630.5422,630.4202,630.3206,630.2153,630.0905,629.9739,629.9261);
#endif /* DOYUN */
float getSeam(float x){float t=clamp(x-462.,0.,139.99);int i=int(t);return mix(seam[i],seam[i+1],fract(t));}
float min1(float x){return max(0.,min(1.,x));}
float sq(float a){return a*a;}
float s(float a,float b,float x){float z=min1((x-a)/(b-a));return z*z*(3.-2.*z);}
float ga(float x){return exp(-x*x);}
float rad(float x,float y){return exp(-x*x-y*y);}
float mx(float a,float b,float x){return a+(b-a)*x;}
vec3 mx(vec3 a,vec3 b,float x){return a*(1.-x)+b*x;}
struct P{
 float yaw,pitch,tilt,x,y,body,lift,breath,hair;
 float gazeX,gazeY,blink,raise,browDelta,wide,cheek;
 float gap,spread,purse,smile,liftLip,press,teeth,tongue,asym,jaw;
};
struct Point{float x,y,light;};
float m_interp(float t,float k[9],int n){
 float x=min1(t)*float(n-1);int a=min(n-2,int(x));float u=x-float(a);
 float m0=.5*(k[a+1]-k[max(0,a-1)]),m1=.5*(k[min(n-1,a+2)]-k[a]);
 return k[a]+(k[a+1]-k[a])*u*u*(3.-2.*u)+u*(1.-u)*((1.-u)*m0-u*m1);
}
vec3 inside(float dx,float v,float width,float openY,float top,float bot,float crv,float gap,P p){
 // Inside of mouth attached to the skull, not to the changing border of a still image
 float t=dx/max(width,1.),a=abs(t);
 float z=min1((v-top)/max(.1,gap));
 float wall=pow(max(.01,1.-t*t),.58);
 float tongueY=min1(.54*z+.46*(v-627.+10.)/(24.+.70*p.gap)-.08*p.tongue);
#ifndef DOYUN
 float X=784.+dx*.386;
 float Y=314.9+1.9*p.tongue+tongueY*15.4;
 vec3 deep=V(clamp(X,761.,805.),clamp(Y,315.15,329.35));
#else /* DOYUN */
 float X=775.+dx*.452;
 float Y=334.5+2.*p.tongue+tongueY*18.;
 vec3 deep=V(clamp(X,756.,794.),clamp(Y,334.5,353.));
#endif /* DOYUN */
 deep=mx(vec3(45.,15.,22.),deep,.945*(1.-s(.53,.97,a)));
 // Lower teeth ride with lower jaw. The lower lip occludes them at small apertures.
 float bottomDepth=bot-v;
 float lowH= (1.35+3.45*s(7.,22.,p.gap))*(1.-.74*p.purse)*(1.-p.smile*.92);
 float low=s(.1,2.1,lowH-bottomDepth)*s(.1,2.5,bottomDepth)*(1.-s(29.,49.,abs(dx)))*s(7.,19.,p.gap);
#ifndef DOYUN
 vec3 down=V(1296.45+dx*.49,318.6-.00124*dx*dx-clamp(bottomDepth*.39,0.,2.9));
#else /* DOYUN */
 vec3 down=V(1286.7+dx*.573,334.4-.0005*dx*dx-clamp(bottomDepth*.46,0.,3.6));
#endif /* DOYUN */
 deep=mx(deep,down*vec3(.795,.725,.758),.38*low);
 // Smile atlas E5: one texture. Physical tooth line anchored independent of opening and width
#ifndef DOYUN
 float tx=dx/2.14;
#else /* DOYUN */
 float tx=dx/1.83;
#endif /* DOYUN */
 float ab=abs(tx);
#ifndef DOYUN
 const float upper[9]=float[9](817.7,817.2,816.6,815.6,814.9,814.0,813.2,812.7,812.5);
 const float lower[9]=float[9](827.5,827.9,826.6,825.7,824.2,822.7,820.85,818.7,816.6);
 float yt=m_interp(ab/33.,upper,9)-tx*.048+.68;
 float yb=m_interp(ab/33.,lower,9)-tx*.046;
#else /* DOYUN */
 const float upper[9]=float[9](826.9,826.6,826.4,825.8,825.3,824.9,824.7,824.5,824.5);
 const float lower[9]=float[9](838.6,838.7,838.2,837.1,836.5,835.6,834.0,832.1,829.6);
 float yt=m_interp(ab/37.,upper,9)+.5;
 float yb=m_interp(ab/37.,lower,9);
#endif /* DOYUN */
 float cap=630.5+6.20-.033*dx-.00052*dx*dx;
 // Lower enamel edge follows the natural arc. The occluding lips move past it.
#ifndef DOYUN
 float end=cap+(yb-827.5)*1.08-.76*s(15.,29.,p.gap);
 float u=clamp(tx,-33.,33.);
 float sy=clamp(yb+(v-end)*.558,yt,yb-.48);
 vec3 enamel=E(783.2+u,sy);
 float mask=(1.-s(28.,34.,ab))*(1.-s(-1.,1.,v-end))*s(-.4,2.5,v-top+.1);
#else /* DOYUN */
 float end=cap+(yb-838.6)*1.0-.76*s(15.,29.,p.gap);
 float u=clamp(tx,-37.,37.);
 float sy=clamp(yb+(v-end)*.60,yt,yb-.48);
 vec3 enamel=E(774.5+u,sy);
 float mask=(1.-s(31.,37.,ab))*(1.-s(-1.,1.,v-end))*s(-.4,2.5,v-top+.1);
#endif /* DOYUN */
 float shade=(.78+.175*p.smile-.126*p.purse)*(.78+.22*s(0.,5.,v-top))*(1.-.38*s(12.,35.,ab));
 float expose=s(1.5,6.,p.gap)*min1(p.teeth)*(1.-.48*p.purse);
#ifndef DOYUN
 vec3 col=mx(deep,enamel*vec3(shade,shade*.971,shade*.97),mask*expose);
#else /* DOYUN */
 vec3 col=mx(deep,enamel*shade*vec3(1.09,1.045,.985),mask*expose);
#endif /* DOYUN */
 float edge=.63+.37*s(.1,3.5,min(v-top,bot-v));
 col=col*(1.-.16*ga((v-end-1.)/2.5)*expose*(1.-s(.5,.93,a)));return col*(edge*(.66+.34*wall)*(1.-.115*p.purse));
}
// B4. Jaw hinge travel + soft tissue. Single inverse path, evaluated at skin coordinates.
struct Lip { float x,y,top,bot,alpha,cap,q,w,edge,light; };
Lip surface(float x,float y,P p){
 float a=x-533.,b=y-630.,ax=abs(a);
 float chin=p.jaw*(1.-s(47.,177.,ax))*(1.-s(749.,845.,y));
 float hinge=chin*(.75+.25*s(624.,732.,y))*s(587.,679.,y);
 float shiftx=hinge*(.006*a+.27*p.yaw+.022)*s(603.,691.,y);
 float ux=x+shiftx;
 float light=1.-.013*p.jaw*.1*rad(a/88.,(b-124.-p.jaw)/17.);
 if(ax>=139.||b>100.||b< -69.)return Lip(ux,y-hinge,0.,0.,0.,0.,3.,0.,0.,light);
 float m_round=p.purse,joy=p.smile;
 float g=p.gap;
 float base=63.7,side=1.-s(72.,137.,ax);
 float W=base+p.spread+10.8*joy-12.55*m_round-.099*g;
 float zone=1.-s(W+1.,132.,ax);
 float lateral=zone*(1.-s(23.,72.,abs(b-g*.12)));
 float q=a/W,k=min1(abs(q)),k2=k*k;
 float glide=m_round*1.55+g*.015;
 float shift=(W-base)*q*(1.-.32*m_round*(1.-k2));
 ux=ux-(shift+(glide*(1.-k2)-.5*joy)*p.yaw*2.1)*lateral;
 float orig=getSeam(ux);
 float inner=.877-.315*m_round+.040*joy-.035*s(9.,26.,g);
 float w=W*inner;
 float aa=abs(q)/inner;
 float r=min1(aa),r2=r*r;
 float cap=pow(max(0.,(1.-r2)),.95-.29*m_round-.13*joy)*(1.+.19*r2-.08*m_round*r2);
 float gap=g*cap;
 float bulb=1.-s(.22,.96,k);
 float outer=1.-s(.50,1.08,k);
 float open=s(0.,16.,g);
 float m_smooth=mx(orig-630.,1.55*k2-1.70*q-.44*ga(a/10.5),(.74*open+.13*joy)*(.5+.50*outer));
 float lift=p.liftLip+g*.102+.93*joy;
 float wing=joy*(13.35*k2+1.)+p.asym*q*(.17+.83*k);
 float seam0=630.+m_smooth-wing+m_round*(1.33-1.40*k2)-p.press*.40;
 float dv=mx(.72,1.,bulb);
 float upper=seam0-lift*(1.-k2)+.071*g*k2-1.3*m_round*open*bulb;
 float center=mx(orig,upper,zone);
 float top=center,bot=center+gap;
 float dy=y-top,db=y-bot;
 float coverage=s(-1.12,1.12,dy)*(1.-s(-1.12,1.12,db))*s(0.,1.23,gap);
 float v=y;
 float inRoll=s(0.,3.6,gap)*(1.-s(.74,1.,aa));
 float shine=1.;
 if(dy<=gap*.5){
   float up=max(0.,-dy);
   float roll=(.088*g+2.05*joy-2.62*m_round+1.16*p.press)*outer;
   float skin=top-orig+roll*s(0.,23.,up);
   v-=skin*(1.-s(11.,62.,up));
   v=min(orig-.13*gap,v-.90*inRoll*ga(dy/5.8));
   shine+=(.060*ga((up-14.)/6.7)-.098*ga((up-3.6)/4.8))*m_round*bulb;
   shine-=.058*open*outer*ga((up-1.6)/3.45);
 }else{
   float down=max(0.,db);
   float roll=(.179*g+.68*joy-2.95*m_round+2.3*p.press)*outer;
   float local=bot-orig-roll*s(0.,26.,down);
   float peel=s(13.,83.,down);
   float skin=mx(local,hinge,peel);
   v-=skin;
   v=max(orig+.13*gap,v+.70*inRoll*ga(db/5.4));
   shine+=m_round*bulb*(.097*ga((down-12.)/7.8)-.110*ga((down-30.)/9.8));
   shine+=open*bulb*(.015*ga((down-13.)/7.)-.058*ga((down-2.)/4.85)-.041*ga((down-30.)/10.));
 }
 shine-=.064*m_round*rad((ax-.86*W)/15.,(b-2.)/13.);
 shine-=.071*joy*rad((ax-W-6.)/10.,(b+13.*joy-.84)/12.);
 return Lip(ux,v,top,bot,coverage,cap,aa,w,W,shine*light);
}
vec3 mouth(float x,float y,P p){
 Lip j=surface(x,y,p);
 vec3 c=B(j.x,j.y)*j.light;
 if(j.alpha<=.00001)return c;
 float gap=j.bot-j.top;
 vec3 deep=inside(x-533.,y,j.w,y-j.top,j.top,j.bot,j.cap,gap,p);
 return mx(c,deep,j.alpha);
}
// Lid margins measured on neutral.png, every 12 px from the outer to the inner corner. Right eye is mirrored.
#ifndef DOYUN
const float upL[9]=float[9](2.,-3.,-9.3,-13.4,-14.9,-14.2,-9.9,-.2,14.);
const float upR[9]=float[9](4.,-1.4,-8.3,-13.5,-14.4,-13.5,-9.7,-.9,14.);
const float loL[9]=float[9](-3.,1.2,9.7,14.3,15.1,14.4,12.9,12.1,11.);
const float loR[9]=float[9](-3.,4.3,9.9,13.5,15.1,15.3,14.6,13.1,11.5);
#else /* DOYUN */
const float upL[9]=float[9](5.96,-2.32,-9.68,-12.90,-13.36,-11.52,-6.00,3.20,15.15);
const float upR[9]=float[9](6.04,-1.78,-8.68,-12.36,-12.36,-10.52,-5.92,3.28,17.35);
const float loL[9]=float[9](3.20,7.80,13.15,14.75,14.75,13.15,11.94,11.94,15.95);
const float loR[9]=float[9](2.36,7.88,12.48,14.15,14.15,12.94,11.10,10.64,17.75);
const float shutL[9]=float[9](12.55,14.13,17.11,18.41,18.82,18.17,16.22,13.61,13.37);
const float shutR[9]=float[9](15.67,19.68,21.56,21.40,20.16,18.41,16.42,15.36,14.88);
#endif /* DOYUN */
// Eyelids and gaze use different constraints. A lid carries its own lashes and covers the iris without squashing it.
vec3 gaze(float x,float y,P p){
 bool R=x>530.;
 float mSign=R?1.:-1.;
#ifndef DOYUN
 float X=R?627.:428.,Y=R?422.:428.;
#else /* DOYUN */
 float X=R?627.:428.,Y=R?427.:428.;
#endif /* DOYUN */
 float xlocal=x-X,ylocal=y-Y,w=xlocal/46.7;
 float side=1.-s(.83,1.36,abs(w)), arch=min1(1.-w*w);
#ifndef DOYUN
 float h=-mSign*w*5.2-1.7;
#endif /* ! DOYUN */
 float along=(48.-mSign*xlocal)/96.;
 float low=R?m_interp(along,loR,9):m_interp(along,loL,9);
 float up=min(low,R?m_interp(along,upR,9):m_interp(along,upL,9));
 // 2..3 is a one-eye wink carried on the same channel; 0..1 is the ordinary blink.
 float blink=p.blink>1.5?(R?min1(p.blink-2.):0.):min1(p.blink*(R?1.:.997));
 float brows=p.raise+(R?p.browDelta:-p.browDelta);
 float reduceLid= (.08*p.cheek-.045*p.wide-.008*brows)*arch;
 float adj=arch*(3.10*p.cheek+2.9*p.smile-2.5*p.wide);
 float upper=up+3.*reduceLid+2.9*p.cheek*arch+min(4.,max(-3.5,p.gazeY*.37))*arch-2.0*arch*p.wide-brows*1.5*arch;
 float bottom=low-adj;
#ifndef DOYUN
 float lash=h+13.8*arch;
#else /* DOYUN */
 float lash=R?m_interp(along,shutR,9):m_interp(along,shutL,9);
#endif /* DOYUN */
 // The upper lid does the work; the lower one only meets it at the end.
 // It slides down in its own curve and flattens only where it touches: a straight half-closed lid looks angry.
 float span=lash-upper,slide=mx(max(0.,span),30.,.22)*blink,k=12.*blink*(1.-blink)+.001;
 float soft=max(k-abs(span-slide),0.)/k;
 float shut=upper+(span>0.?max(0.,min(span,slide)-soft*soft*k*.25):span*s(.55,1.,blink));
 float lo=max(shut,mx(bottom,min(bottom,lash),s(.45,1.,blink)));
#ifndef DOYUN
 float fx=1.-s(46.,63.,abs(xlocal));
 float eyeDepth=(R?622.:434.);
#else /* DOYUN */
 float outward=xlocal*mSign;
 float fx=outward>0.?1.-s(64.,80.,outward):1.-s(46.,63.,-outward);
 float eyeDepth=(R?627.9:425.6);
#endif /* DOYUN */
 float dist=ylocal-shut,below=ylocal-lo;
 // Between the lids: still, except where a wider eye has to show more than the photograph holds.
 float a=s(0.,1.,min1(dist/max(.01,lo-shut)));
 float u=ylocal+(max(0.,up-shut)*(1.-a)+min(0.,low-lo)*a)*side;
#ifndef DOYUN
 float near=1.-s(16.,38.,abs(x-eyeDepth-p.gazeX*.5));
 float rim=s(up+.25,up+6.,u),foot=1.-s(low-5.,low+.3,u);
#else /* DOYUN */
 float near=1.-s(19.,38.,abs(x-eyeDepth-p.gazeX*.5));
 float rim=s(up+.25,up+4.,u),foot=1.-s(low-3.5,low+.3,u);
#endif /* DOYUN */
 float gx=p.gazeX*near*rim*foot,gy=p.gazeY*near*(p.gazeY>0.?rim:foot);
 vec3 c=B(x-gx,Y+u-gy);
 c*=1.-.30*s(0.,6.,shut-up)*(1.-s(0.,8.,dist))*(1.-s(.8,1.,abs(w)));
 // Above and below, skin and lashes travel with their lid.
 if(dist<1.)c=mx(B(x,Y+ylocal-(shut-up)*(1.-s(5.,50.,-dist))*side),c,s(-1.,1.,dist));
 if(below>-1.)c=mx(c,B(x,Y+ylocal+(low-lo)*(1.-s(7.,34.,below))*side),s(-1.,1.,below));
 if(blink>.003){
#ifndef DOYUN
  float xx=R?1340.55+xlocal*.493:1241.+xlocal*.525;
  float yy=(R?230.1:231.65)-6.45*w*w+(R?-1.38:.28)*w;
  vec3 closed=E(xx,yy+dist*.515)* (R?vec3(1.046,1.048,1.063):vec3(1.017,1.047,1.065));
  float mixX=1.-s(.84,1.20,abs(w-mSign*.026));
#else /* DOYUN */
  vec2 q=D(x,y-shut+lash);
  vec3 closed=E(0.49326*q.x+0.00131*q.y+1022.651,-0.00131*q.x+0.49326*q.y+5.435)*vec3(.985,.985,.958);
  float mixX=outward>0.?1.-s(1.38,1.66,abs(w)):1.-s(.84,1.20,abs(w));
#endif /* DOYUN */
  float amt=mx(s(.40,.80,blink)*(1.-s(0.,4.,dist)),1.,s(.72,.954,blink));
  float blend=amt*mixX*(1.-s(mx(9.,16.,s(.6,1.,blink)),mx(39.,46.,s(.6,1.,blink)),abs(dist)));
  c=mx(c,closed,blend);
 }
 return mx(B(x,y),c,fx*(1.-s(42.,58.,abs(ylocal))));
}
Point mapHead(float x,float y,P p){
 // Inverse of a small turn about the upper neck with depth for muzzle, cheeks, nose and sockets
 float b= p.breath;
 float core=1.-s(648.,961.,y);
 float torso=s(649.,929.,y);
 float xx=x-524.;
 float ends= s(496.,865.,y)*s(108.,216.,abs(xx))*(1.-s(302.,412.,abs(xx)));
 float arm=p.body;
 float ws=xx/480.;
 float kX=x-p.x*core-arm*(1.-core)-ends*p.hair-xx*b*.006*torso;
 float kY=y-p.y*core+(b*6.+p.lift+ws*p.body*.25)*(1.-core)+b*1.8*core;
 float cx=kX-522.,cy=kY-627.;
 float r=p.tilt*(core+.22*ends*(1.-core));
 float u=cos(r)*cx+sin(r)*cy+522.;
 float v=cos(r)*cy-sin(r)*cx+627.;
 float hh=1.-s(700.,914.,v);
 float dx=u-526.,dy=v-432.;
 float area=rad(dx/272.,dy/355.);
 float shell=1.-s(232.,335.,abs(dx));
 float oval=1.-s(0.22,1.58,sq(dx/221.)+sq(dy/343.));
 float nose=rad((dx-4.)/56.,(dy-92.)/83.);
 float depth=129.*area+52.*nose+33.*rad((dx-6.)/110.,(dy-190.)/109.)
       -13.*rad((abs(dx)-96.)/59.,(dy+7.)/47.)-30.*(1.-oval)
       +25.*rad((dx-6.)/106.,(dy-270.)/86.);
 float t=hh*(depth-14.);
 u-=p.yaw*t;
 v-=p.pitch*t;
 u+=.47*sq(p.yaw)*dx*hh*area;
 v+=.38*sq(p.pitch)*dy*hh*area;
 float light=1.+area*(p.yaw*(dx*.00109-nose*.035)+p.pitch*dy*.00041);
 // Small lift from zygomatic area; outer cheek has no vertical jaw warp.
 float smile=p.smile, joy=p.cheek;
 float side=abs(u-531.);
 float cheek=rad((side-116.)/51.,(v-538.)/63.)*(1.-s(510.,612.,v))*(1.-s(142.,187.,side));
 float corner=rad((side-90.)/33.,(v-608.)/37.)*s(58.,95.,side)*(1.-s(626.,669.,v))*(1.-s(121.,163.,side));
 float sgn=u-531.>0.?1.:-1.;
 v+=cheek*(joy*3.55+smile*1.30)+corner*(smile*2.15);
 u-=sgn*(cheek*(joy*1.02+smile*.44)+smile*.94*corner);
 v+=rad((side-101.)/58.,(v-484.)/42.)*joy*4.8;
 float noseLift=rad((side-43.)/34.,(v-545.)/31.);
 v+=noseLift*smile*1.43;
 u-=sgn*smile*.82*noseLift;

 // Shape change across the masseter and mouth corners, not the whole cheek.
 float tension=rad((side-100.)/33.,(v-634.)/49.);
 float mound=rad((side-102.)/41.,(v-577.)/47.);
 float activate=s(480.,540.,v)*(1.-s(676.,716.,v))*s(38.,79.,side)*(1.-s(135.,178.,side));
 u+=sgn*activate*(tension*(p.purse*2.62+.074*p.jaw-.12*p.spread)-mound*.70*p.smile);
 v+=activate*(mound*(.45*p.liftLip+.83*p.smile)-tension*(p.jaw*.12+.8*p.purse));
 light+=activate*(.016*mound*p.smile-.019*tension*p.purse);

 // forehead, two eyebrows and slight asymmetry
 float bd=u>526.?1.:-1.;
#ifndef DOYUN
 float bx=u-(bd<0.?418.:620.),by=v-(bd<0.?366.:360.);
#else /* DOYUN */
 float bx=u-(bd<0.?419.:636.),by=v-(bd<0.?369.:369.);
#endif /* DOYUN */
 float brow=rad(bx/74.,by/37.);
 v+=brow*(p.raise*14.+bd*p.browDelta*8.0+p.wide*3.05-bd*bx*.027*p.raise);
 light*=1.+.021*cheek*joy-.038*rad((side-86.)/21.,(v-581.)/45.)*smile;
 return Point(u,v,light);
}
vec3 shade(Point f,P p){
 float u=f.x,v=f.y;
 vec3 col;
 if (u>347. &&u<713.&&v>355.&&v<497.) col=gaze(u,v,p);
 else if(v>541.&&v<861.&&u>346.&&u<725.)col=mouth(u,v,p);
 else col=B(u,v);
 if(v<7.)col=mx(mx(B(92.,4.),B(912.,5.),min1((u-80.)/818.)),col,s(-2.,6.,v));
 return col*f.light;
}

// Three whole-face portraits (soft smile, laugh, worry) and the path every skin point takes to reach them.
// The face itself moves along that path while the photograph fades in, so no outline is ever seen twice.
#ifndef DOYUN
vec2 toC(vec2 q){return q;}
vec2 toF(vec2 q){return q;}
vec2 tile(int i,vec2 q){q=clamp(q-vec2(279.,185.),vec2(2.),vec2(509.,637.));return (vec2(q.x+float(i)*512.,q.y)+.5)/vec2(1536.,640.);}
#else /* DOYUN */
vec2 toC(vec2 q){return D(q.x,q.y);}
vec2 toF(vec2 q){return Di(q.x,q.y);}
vec2 tile(int i,vec2 q){q=clamp(q-vec2(271.,200.),vec2(2.),vec2(509.,637.));return (vec2(q.x+float(i)*512.,q.y)+.5)/vec2(1536.,640.);}
#endif /* DOYUN */
vec2 way(int i,vec2 q){return textureLod(path,tile(i,q),0.).rg;}
vec3 photo(int i,vec2 q){return textureLod(mood,tile(i,q),0.).rgb*255.;}
float eyeWindow(float x,float y,float X,float Y){return (1.-s(44.,64.,abs(x-X)))*(1.-s(24.,42.,abs(y-Y)));}

#ifndef DOYUN
// Four photographs of the head itself: turned left, turned right, reading, tilted. Same idea as above, but hair and neck
// travel too. turn.x is -1 left .. 1 right, turn.y is 0..1 down, turn.z is 0..1 tilted.
uniform sampler2D turns,turnWay;
uniform vec3 turn;
// An open hand in front of everything: hand.x is how far it is raised, hand.y how far it leans, in radians.
uniform sampler2D palm;
uniform vec2 hand;
vec4 palmAt(vec2 q){
 // It turns about the elbow, just below the picture, and never shows where the photograph ends.
 vec2 c=vec2(886.,1240.),d=q-c-vec2(70.,760.)*(1.-hand.x);
 float a=cos(hand.y),b=sin(hand.y);d=vec2(a*d.x+b*d.y,-b*d.x+a*d.y)/1.2; // nearer than the face, so larger
 vec2 u=(d+vec2(215.,550.))/vec2(300.,550.);
 return u.x<0.||u.x>1.||u.y<0.||u.y>1.?vec4(0.):textureLod(palm,u,0.);
}
vec2 cell(int i,vec2 q){return (clamp((q-vec2(40.,0.))/950.,.0045,.9955)+vec2(float(i%2),float(i/2)))*.5;}
vec2 headWay(int i,vec2 q){return textureLod(turnWay,cell(i,q),0.).rg;}
#endif /* ! DOYUN */
void main(){
 vec2 h=view.xy+vec2(gl_FragCoord.x,view.z*4./3.-gl_FragCoord.y)*936./view.z;
#ifdef DOYUN
 h=Di(h.x,h.y);
#endif /* DOYUN */
 P p=P(state[0],state[1],state[2],state[3],state[4],state[5],state[6],state[7],state[8],state[9],state[10],state[11],state[12],state[13],state[14],state[15],state[16],state[17],state[18],state[19],state[20],state[21],state[22],state[23],state[24],state[25]);
 // The cheek channel also carries whole faces: 2..3 is the laugh, 4..5 is worry; 0..1 stays the ordinary cheek.
 float laugh=p.cheek>1.5&&p.cheek<3.5?min1(p.cheek-2.):0.,worry=p.cheek>3.5?min1(p.cheek-4.):0.;
 float calm=(1.-laugh)*(1.-worry),soft=min1(p.smile*1.55+(p.cheek<1.5?p.cheek*.2:0.))*calm;
 p.smile=0.;p.cheek=0.;p.raise*=calm;p.browDelta*=calm;p.wide*=calm;p.gazeX*=1.-laugh;p.gazeY*=1.-laugh;
#ifndef DOYUN
 float away=max(abs(turn.x),max(turn.y,turn.z));
 vec2 there=vec2(0.);
 int side=turn.z>=away?3:turn.y>=away?2:turn.x<0.?0:1;
 // The photograph turns the head, so the drawn turn only adds a little.
 p.yaw*=1.-.75*away;p.pitch*=1.-.5*turn.y;p.tilt*=1.-.8*turn.z;
#endif /* ! DOYUN */
 Point f=mapHead(h.x,h.y,p);
#ifndef DOYUN
 if(away>.002){
  vec2 to=vec2(f.x,f.y),from=to;
  // Half steps settle even where hair leaves the bare wall behind.
  for(int i=0;i<9;i++)from+=.6*(to-away*headWay(side,from)-from);
  f.x=from.x;f.y=from.y;there=to;
 }
 vec2 still0=vec2(f.x,f.y);
#endif /* ! DOYUN */
 vec2 q=toC(vec2(f.x,f.y)),z=q;
#ifndef DOYUN
 float any=soft+laugh+worry,ring=length((q-vec2(535.,500.))/vec2(232.,275.));
#else /* DOYUN */
 float any=soft+laugh+worry,ring=length((q-vec2(527.,520.))/vec2(250.,310.));
#endif /* DOYUN */
 bool face=any>.002&&ring<1.12;
 if(face){
  for(int i=0;i<6;i++){
   vec2 d=vec2(0.);
   if(soft>0.)d+=soft*way(0,z);
   if(laugh>0.)d+=laugh*way(1,z);
   if(worry>0.)d+=worry*way(2,z);
   z=q-d;
  }
  q=toF(z);f.x=q.x;f.y=q.y;
 }
 vec3 col=shade(f,p);
 if(face){
#ifndef DOYUN
  float skin=1.-s(.78,1.,length((z-vec2(535.,500.))/vec2(232.,275.)));
#else /* DOYUN */
  float skin=1.-s(.78,1.,length((z-vec2(527.,520.))/vec2(250.,310.)));
#endif /* DOYUN */
  // Eyes keep their own gaze and blink; a speaking mouth always belongs to the lip sync.
#ifndef DOYUN
  float lid=p.blink>1.5?min1(p.blink-2.):p.blink,R=eyeWindow(f.x,f.y,627.,422.),L=eyeWindow(f.x,f.y,428.,428.);
#else /* DOYUN */
  float lid=p.blink>1.5?min1(p.blink-2.):p.blink,R=eyeWindow(f.x,f.y,627.,427.),L=eyeWindow(f.x,f.y,428.,428.);
#endif /* DOYUN */
  float shut=s(0.,.35,lid),closing=(p.blink>1.5?R:max(R,L))*shut;
#ifndef DOYUN
  float talk=s(.25,2.2,p.gap+2.*p.purse),lips=1.-s(.72,1.15,length((vec2(f.x,f.y)-vec2(534.,632.))/vec2(104.,66.)));
#else /* DOYUN */
  float talk=s(.25,2.2,p.gap+2.*p.purse),lips=1.-s(.72,1.15,length((vec2(f.x,f.y)-vec2(532.,632.))/vec2(104.,66.)));
#endif /* DOYUN */
  skin*=1.-talk*lips;
  float still=skin*(1.-max(R,L));
  float a0=soft*still,a1=laugh*skin*(1.-closing),a2=worry*still;
  vec3 mixd=col*(1.-a0-a1-a2);
  if(a0>0.)mixd+=a0*f.light*photo(0,z+way(0,z));
  if(a1>0.)mixd+=a1*f.light*photo(1,z+way(1,z));
  if(a2>0.)mixd+=a2*f.light*photo(2,z+way(2,z));
  col=mixd;
 }
#ifndef DOYUN
 if(away>.002){
  vec2 n=still0;
  float edge=s(3.,13.,n.y)*s(40.,85.,n.x)*(1.-s(945.,989.,n.x))*(1.-s(800.,925.,n.y));
  float lid=p.blink>1.5?min1(p.blink-2.):p.blink,R=eyeWindow(n.x,n.y,627.,422.),L=eyeWindow(n.x,n.y,428.,428.);
  // To the side her own eyes keep looking and blinking. Reading, the lowered lids come from the photograph.
  float eyes=max(R,L)*(side==2?s(.4,.8,lid):1.);
  float talk=s(.25,2.2,p.gap+2.*p.purse)*(1.-s(.72,1.15,length((n-vec2(534.,632.))/vec2(104.,66.))));
  // Any expression at all is the drawn face's: half a smile over a calm photograph would show two mouths.
  float mood1=s(0.,.22,any)*(1.-s(.78,1.,length((n-vec2(535.,500.))/vec2(232.,275.))))*(side==2?1.-max(R,L):1.);
  float a=s(0.,1.,away)*edge*(1.-eyes)*(1.-talk)*(1.-mood1);
  col=mx(col,f.light*textureLod(turns,cell(side,there+(1.-away)*headWay(side,n)),0.).rgb*255.,a);
 }
#endif /* ! DOYUN */
#ifndef DOYUN
 if(hand.x>.002){
  vec2 q=vec2(h.x,h.y);
  col*=1.-.20*palmAt(q+vec2(12.,-16.)).a;
  vec4 o=palmAt(q);
  col=mx(col,o.rgb*255.,o.a);
 }
#endif /* ! DOYUN */
 frag=vec4(col*(1./255.),1.);
}
