package com.personal.foldbento.scenery;

import android.opengl.GLES30;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * Draws one little place. Needs a current OpenGL ES 3.0 context and nothing else from Android.
 * Places are made by tools/diorama; shade from nearby things is already stored in each point.
 */
public final class SceneryGl {
    private static final int SPIN = 1, BOB = 2, DRIVE = 3, BEAM = 4, SMOKE = 5, FLY = 6, SHADE = 1024, LAMPS = 6, DROPS = 420;

    private static final String VERTEX = "#version 300 es\n"
        + "layout(location=0) in vec3 aPos; layout(location=1) in float aMat; layout(location=2) in vec3 aNormal; layout(location=3) in vec4 aColor;\n"
        + "uniform mat4 uCamera,uModel,uSun; uniform float uTime,uWind;\n"
        + "out vec3 vPos,vLocal,vNormal,vSun; out vec4 vColor; flat out int vMat;\n"
        + "void main(){ vec3 p=aPos/2048.; vMat=int(aMat+.5);\n"
        + " if(vMat==4){ float k=max(p.y,0.)*(.006+.03*uWind); p.x+=sin(uTime*(1.3+2.*uWind)+p.z*1.7+p.x)*k; p.z+=cos(uTime*1.1+p.x*1.9)*k*.6; }\n"
        + " vec4 w=uModel*vec4(p,1.); vPos=w.xyz; vLocal=p; vNormal=mat3(uModel)*aNormal; vColor=vec4(pow(aColor.rgb,vec3(2.2)),aColor.a);\n"
        + " vSun=(uSun*w).xyz*.5+.5; gl_Position=uCamera*w; }\n";

    private static final String FRAGMENT = "#version 300 es\n"
        + "precision highp float; precision highp int; precision highp sampler2DShadow;\n"
        + "in vec3 vPos,vLocal,vNormal,vSun; in vec4 vColor; flat in int vMat; out vec4 o;\n"
        + "uniform sampler2DShadow uShade; uniform vec3 uLight,uLightColor,uAbove,uBelow,uEye,uSkyTop,uSkyLow; uniform vec4 uLamp[6]; uniform vec3 uLampColor[6];\n"
        + "uniform float uTime,uNight,uSnow,uWet,uFog,uCloudy,uWind,uRain,uFlash; uniform int uSoft;\n"
        + "float hash(vec2 p){return fract(sin(dot(p,vec2(41.3,289.1)))*43758.5);}\n"
        + "float noise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);}\n"
        + "void main(){ vec3 n=normalize(vNormal),c=vColor.rgb,v=normalize(uEye-vPos); float ao=vColor.a; bool water=vMat==2;\n"
        + " if(uSoft==1){ float up=n.y*.5+.5; vec3 q=(uAbove*(.9+.6*up)+uBelow*.6+uLightColor*(.16+.22*max(dot(n,uLight),0.)))*mix(1.,.72,uCloudy*.6); q=q/(1.+.35*q); o=vec4(pow(q,vec3(1./2.2)),1.); return; }\n"
        + " if(water&&n.y>.5){ float a=uTime*.9; vec2 p=vLocal.xz; float s=.05+.10*uWind; n=normalize(vec3(n.x+s*(sin(p.x*3.1+a)+sin(p.y*4.3-a*1.3+p.x)),1.,n.z+s*(cos(p.y*3.7+a*.8)+sin(p.x*5.1+a*1.1))));\n"
        + "  float shore=smoothstep(.93,.55,ao); c=mix(c,vec3(.30,.66,.64),shore*.5); float foam=smoothstep(.62,.8,noise(p*2.3+vec2(a*.25,0.))+shore*.55-.35+.12*uWind); c=mix(c,vec3(.95),foam*.7);\n"
        + "  if(uRain>0.){ vec2 g=p*3.5; vec2 id=floor(g); float h=hash(id),t=fract(uTime*1.4+h*7.); float r=length(fract(g)-.5); c+=vec3(.25)*uRain*smoothstep(.06,0.,abs(r-t*.45))*(1.-t); } ao=mix(ao,1.,.6); }\n"
        + " float flat_=smoothstep(.45,.8,n.y);\n"
        + " if(uSnow>0.&&!water&&vMat!=3&&vMat!=5){ float d=noise(vLocal.xz*2.6)*.5+noise(vLocal.xz*9.)*.2; float s=smoothstep(0.,.25,uSnow*1.25-d)*smoothstep(.25,.6,n.y+.15*uSnow); c=mix(c,vec3(.86,.91,.98),s); }\n"
        + " if(uWet>0.&&!water) c*=mix(1.,.62,uWet*flat_*(vMat==4?.3:1.));\n"
        + " float shade=0.; if(vSun.x>0.&&vSun.x<1.&&vSun.y>0.&&vSun.y<1.){ float b=.0016+.003*(1.-max(dot(n,uLight),0.)); for(int i=0;i<9;i++){ vec2 k=vec2(i%3-1,i/3-1)/1024.*1.3; shade+=texture(uShade,vec3(vSun.xy+k,vSun.z-b)); } shade/=9.; } else shade=1.;\n"
        + " float d=max(dot(n,uLight),0.); if(vMat==4) d=mix(d,1.,.18);\n"
        + " vec3 l=mix(uBelow,uAbove,n.y*.5+.5)*ao*1.15+uLightColor*d*shade*mix(.75,1.,ao)+uBelow*.25*ao*max(dot(n,normalize(vec3(1.,-.2,1.))),0.);\n"
        + " vec3 warm=vec3(0.); for(int i=0;i<6;i++){ vec3 k=uLamp[i].xyz-vPos; float r=uLamp[i].w; if(r<=0.) continue; float q=length(k)/r; float f=max(1.-q*q,0.); warm+=uLampColor[i]*f*f*(.25+.75*max(dot(n,k/max(length(k),.01)),0.)); }\n"
        + " l+=warm*uNight*2.5*ao+vec3(.5,.55,.8)*uFlash;\n"
        + " vec3 q=c*l; vec3 sky=pow(mix(uSkyLow,uSkyTop,clamp(reflect(-v,n).y,0.,1.)),vec3(2.2)); float fr=pow(1.-max(dot(n,v),0.),4.);\n"
        + " float shine=water?1.:uWet*flat_*(vMat==4?.15:1.); q=mix(q,sky,shine*(.10+.55*fr)); vec3 h=normalize(uLight+v);\n"
        + " q+=uLightColor*shade*(water?pow(max(dot(n,h),0.),90.)*.8:shine*pow(max(dot(n,h),0.),40.)*.35)+warm*uNight*shine*.5*pow(max(n.y,0.),3.);\n"
        + " if(vMat==1){ q=mix(q,sky*.9,.28*(1.-uNight)+.3*fr*(1.-uNight)); q=mix(q,vec3(2.3,1.12,.36)*(.7+.5*hash(floor(vLocal.xz*3.+vLocal.y*5.))),uNight); }\n"
        + " if(vMat==5) q+=sky*.12*fr;\n"
        + " if(vMat==3) q=mix(q*1.05,c*2.6+.12,uNight);\n"
        + " q=q*1.12/(1.+.30*q); q=mix(q,pow(mix(uSkyLow,uSkyTop,.35),vec3(2.2)),uFog*clamp(.35+.35*smoothstep(3.,-1.,vPos.y)+.12*noise(vPos.xz*.8+uTime*.15),0.,.8)*.75);\n"
        + " o=vec4(pow(clamp(q,0.,1.),vec3(1./2.2)),1.); }\n";

    private static final String DEPTH = "#version 300 es\nprecision highp float; out vec4 o; void main(){o=vec4(1.);}\n";

    private static final String SKY_V = "#version 300 es\nout vec2 u; void main(){ u=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.); gl_Position=vec4(u,.9999,1.); }\n";
    private static final String SKY_F = "#version 300 es\nprecision highp float; in vec2 u; out vec4 o; uniform vec3 uSkyTop,uSkyLow; uniform vec4 uSpot; uniform vec2 uSize; uniform float uStars,uTime,uFlash;\n"
        + "float hash(vec2 p){return fract(sin(dot(p,vec2(12.9,78.2)))*43758.5);}\n"
        + "void main(){ float y=u.y*.5+.5; vec3 c=mix(uSkyLow,uSkyTop,smoothstep(0.,1.,y)); vec2 p=(u-uSpot.xy)/uSpot.zw; float s=exp(-dot(p,p)*1.6); c*=1.-.30*s;\n"
        + " if(uStars>0.){ vec2 g=gl_FragCoord.xy/uSize.y*26.; vec2 i=floor(g); float h=hash(i); vec2 q=fract(g)-.2-.6*vec2(hash(i+7.),hash(i+13.)); c+=uStars*step(.86,h)*smoothstep(.055,.0,length(q))*(.45+.35*sin(uTime*1.3+h*90.))*smoothstep(.35,.8,y); }\n"
        + " o=vec4(c+uFlash*.35+(hash(gl_FragCoord.xy)-.5)/255.,1.); }\n";

    private static final String DROP_V = "#version 300 es\nlayout(location=0) in vec4 aSeed; uniform mat4 uCamera; uniform float uTime,uWind,uAmount,uDot; uniform int uSnowing; out float a; out vec2 q;\n"
        + "void main(){ vec3 p; float s=aSeed.w; vec2 corner=vec2(gl_VertexID%6==1||gl_VertexID%6==2||gl_VertexID%6==4?1.:-1.,gl_VertexID%6==2||gl_VertexID%6==4||gl_VertexID%6==5?1.:0.); q=corner;\n"
        + " float fall=uSnowing==1?.11+.07*s:.85+.35*s; float t=fract(aSeed.y+uTime*fall); p.y=7.-7.2*t; float side=uWind*(uSnowing==1?2.4:1.3)*(t-.5);\n"
        + " p.x=(aSeed.x-.5)*9.6+side; p.z=(aSeed.z-.5)*9.6-side; if(uSnowing==1){ p.x+=sin(uTime*.8+s*40.)*.22; p.z+=cos(uTime*.7+s*70.)*.22; }\n"
        + " vec4 c=uCamera*vec4(p,1.); vec2 r=vec2(.7071,-.7071); float z;\n"
        + " if(uSnowing==1){ z=.032+.035*s; c+=uCamera*vec4(vec3(r.x,0.,r.y)*corner.x*z,0.)+uCamera*vec4(vec3(0.,1.,0.)*(corner.y*2.-1.)*z,0.); }\n"
        + " else { float len=.42+.2*s; c+=uCamera*vec4(vec3(r.x,0.,r.y)*corner.x*.013,0.)+uCamera*vec4(vec3(-.18*uWind,1.,.18*uWind)*corner.y*len,0.); }\n"
        + " a=step(s*.999,uAmount)*smoothstep(0.,.1,t)*smoothstep(1.,.93,t); gl_Position=c; }\n";
    private static final String DROP_F = "#version 300 es\nprecision highp float; precision highp int; in float a; in vec2 q; uniform vec3 uTint; uniform int uSnowing; out vec4 o; void main(){ float s=uSnowing==1?smoothstep(1.,.55,length(vec2(q.x,q.y*2.-1.))):.55*q.y*(1.-abs(q.x)*.5); o=vec4(uTint,a*s); }\n";

    private static final String GLOW_V = "#version 300 es\nlayout(location=0) in vec4 aSeed; uniform mat4 uCamera; uniform vec4 uAt; out vec2 q; void main(){ q=vec2(gl_VertexID%3==1?3.:-1.,gl_VertexID%3==2?3.:-1.); vec4 c=uCamera*vec4(uAt.xyz+vec3(.25,.15,.25),1.); c+=uCamera*vec4(vec3(.7071,0.,-.7071)*q.x*uAt.w,0.)+uCamera*vec4(vec3(-.33,.88,-.33)*q.y*uAt.w,0.); gl_Position=c+aSeed*0.; }\n";
    private static final String GLOW_F = "#version 300 es\nprecision highp float; in vec2 q; uniform vec3 uTint; out vec4 o; void main(){ float d=max(1.-length(q),0.); o=vec4(uTint*d*d*d,1.); }\n";
    private static final String BEAM_F = "#version 300 es\nprecision highp float; precision highp int; in vec3 vLocal; in vec4 vColor; in vec3 vPos,vNormal,vSun; flat in int vMat; uniform float uNight; out vec4 o; void main(){ float d=length(vLocal.xz)/5.2; o=vec4(vec3(1.,.9,.62)*uNight*.34*pow(max(1.-d,0.),1.5),1.); }\n";

    private static final class Part { int kind, start, count; float x, y, z; final float[] p = new float[4]; final float[] model = new float[16]; boolean cloud; }

    private final Part[] parts;
    private final float[][] lamps;
    private final ByteBuffer points, corners;
    private int solid, depth, sky, drop, glow, beam, mesh, rainMesh, shadeTexture, shadeBuffer;
    private final int[] buffers = new int[3];
    private final float[] camera = new float[16], sun = new float[16], a = new float[16], b = new float[16], eye = new float[3];

    public SceneryGl(InputStream file) throws IOException {
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(file, 1 << 16))) {
            byte[] head = new byte[20]; in.readFully(head);
            ByteBuffer h = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
            if (h.getInt() != 0x31444246) throw new IOException("not a place");
            int n = h.getInt(), m = h.getInt(), np = h.getInt(), nl = h.getInt();
            if (n < 1 || n > 65535 || m < 3 || m > 1_500_000 || np < 1 || np > 200 || nl < 0 || nl > 64) throw new IOException("bad place");
            byte[] table = new byte[np * 40 + nl * 36]; in.readFully(table);
            ByteBuffer t = ByteBuffer.wrap(table).order(ByteOrder.LITTLE_ENDIAN);
            parts = new Part[np];
            for (int i = 0; i < np; i++) {
                Part q = parts[i] = new Part(); q.kind = t.getInt(); q.start = t.getInt(); q.count = t.getInt(); q.x = t.getFloat(); q.y = t.getFloat(); q.z = t.getFloat();
                for (int k = 0; k < 4; k++) q.p[k] = t.getFloat();
                if (q.start < 0 || q.count < 0 || q.start + q.count > m) throw new IOException("bad place");
                q.cloud = q.kind == BOB && q.p[3] == 1;
            }
            lamps = new float[nl][9];
            for (float[] l : lamps) for (int k = 0; k < 9; k++) l[k] = t.getFloat();
            byte[] raw = new byte[n * 16]; in.readFully(raw); points = direct(raw);
            raw = new byte[m * 2]; in.readFully(raw); corners = direct(raw);
        }
    }

    private static ByteBuffer direct(byte[] raw) { ByteBuffer d = ByteBuffer.allocateDirect(raw.length).order(ByteOrder.nativeOrder()); d.put(raw).position(0); return d; }

    /** Call once with the context current. */
    public void init() {
        solid = program(VERTEX, FRAGMENT); depth = program(VERTEX, DEPTH); sky = program(SKY_V, SKY_F); drop = program(DROP_V, DROP_F); glow = program(GLOW_V, GLOW_F); beam = program(VERTEX, BEAM_F);
        int[] id = new int[2];
        GLES30.glGenVertexArrays(2, id, 0); mesh = id[0]; rainMesh = id[1];
        GLES30.glGenBuffers(3, buffers, 0);
        GLES30.glBindVertexArray(mesh);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers[0]); GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, points.capacity(), points, GLES30.GL_STATIC_DRAW);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffers[1]); GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, corners.capacity(), corners, GLES30.GL_STATIC_DRAW);
        for (int i = 0; i < 4; i++) GLES30.glEnableVertexAttribArray(i);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_SHORT, false, 16, 0); GLES30.glVertexAttribPointer(1, 1, GLES30.GL_SHORT, false, 16, 6);
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_BYTE, true, 16, 8); GLES30.glVertexAttribPointer(3, 4, GLES30.GL_UNSIGNED_BYTE, true, 16, 12);
        java.util.Random random = new java.util.Random(5);
        FloatBuffer seeds = ByteBuffer.allocateDirect(DROPS * 6 * 16).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int i = 0; i < DROPS; i++) { float x = random.nextFloat(), y = random.nextFloat(), z = random.nextFloat(), w = random.nextFloat(); for (int k = 0; k < 6; k++) seeds.put(x).put(y).put(z).put(w); }
        seeds.position(0);
        GLES30.glBindVertexArray(rainMesh);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers[2]); GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, DROPS * 6 * 16, seeds, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 4, GLES30.GL_FLOAT, false, 16, 0);
        GLES30.glBindVertexArray(0);

        GLES30.glGenTextures(1, id, 0); shadeTexture = id[0];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadeTexture);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, SHADE, SHADE, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_COMPARE_REF_TO_TEXTURE); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_FUNC, GLES30.GL_LEQUAL);
        GLES30.glGenFramebuffers(1, id, 0); shadeBuffer = id[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadeBuffer);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadeTexture, 0);
        IntBuffer none = IntBuffer.wrap(new int[]{GLES30.GL_NONE}); GLES30.glDrawBuffers(1, none); GLES30.glReadBuffer(GLES30.GL_NONE);
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("no shadow buffer");
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    /**
     * @param time  seconds since this place appeared
     * @param turn  degrees the island is turned
     * @param x,y   middle of the island on the card, -1..1
     * @param size  width of the island as a share of the card's width
     */
    public void draw(SceneryLook k, float time, float turn, int w, int h, float x, float y, float size) {
        float flash = k.storm ? flash(time) : 0;
        place(k, time, turn);
        // camera
        float far = 46, up = .50f; eye[0] = eye[2] = (float) (Math.cos(up) * far * .7071); eye[1] = (float) Math.sin(up) * far;
        look(a, eye, new float[]{0, 1.0f, 0});
        float zoom = far * 2 / 14.9f * size, aspect = (float) w / h;
        java.util.Arrays.fill(b, 0); b[0] = zoom; b[5] = zoom * aspect; b[10] = -(far + 14 + far - 14) / 28f; b[11] = -1; b[14] = -2 * (far + 14) * (far - 14) / 28f; b[8] = -x; b[9] = -y;
        multiply(camera, b, a);

        GLES30.glDisable(GLES30.GL_BLEND); GLES30.glEnable(GLES30.GL_DEPTH_TEST); GLES30.glDepthMask(true); GLES30.glEnable(GLES30.GL_CULL_FACE); GLES30.glDepthFunc(GLES30.GL_LEQUAL);
        // shadows
        look(a, new float[]{k.light[0] * 20, k.light[1] * 20 + 1.2f, k.light[2] * 20}, new float[]{0, 1.2f, 0});
        java.util.Arrays.fill(b, 0); b[0] = b[5] = 1 / 7.9f; b[10] = -2 / 24f; b[14] = -40 / 24f; b[15] = 1;
        multiply(sun, b, a);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadeBuffer); GLES30.glViewport(0, 0, SHADE, SHADE); GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL); GLES30.glPolygonOffset(1.5f, 2f);
        GLES30.glUseProgram(depth); matrix(depth, "uCamera", sun); one(depth, "uTime", time); one(depth, "uWind", k.wind);
        GLES30.glBindVertexArray(mesh);
        for (Part p : parts) if (!p.cloud && p.kind != BEAM && p.kind != SMOKE) part(depth, p);
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0); GLES30.glViewport(0, 0, w, h);

        GLES30.glClearColor(k.skyTop[0], k.skyTop[1], k.skyTop[2], 1); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        // sky
        GLES30.glDisable(GLES30.GL_DEPTH_TEST); GLES30.glUseProgram(sky); three(sky, "uSkyTop", k.skyTop); three(sky, "uSkyLow", k.skyBottom);
        GLES30.glUniform4f(at(sky, "uSpot"), x, y - .50f * size * aspect, size * .62f, size * aspect * .11f); GLES30.glUniform2f(at(sky, "uSize"), w, h);
        one(sky, "uStars", Math.max(0, k.night - k.cloud * 1.2f)); one(sky, "uTime", time); one(sky, "uFlash", flash);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3); GLES30.glEnable(GLES30.GL_DEPTH_TEST);

        // the place
        GLES30.glUseProgram(solid); matrix(solid, "uCamera", camera); matrix(solid, "uSun", sun); one(solid, "uTime", time); one(solid, "uWind", k.wind);
        three(solid, "uLight", k.light); three(solid, "uLightColor", k.lightColor); three(solid, "uAbove", k.above); three(solid, "uBelow", k.below); three(solid, "uEye", eye); three(solid, "uSkyTop", k.skyTop); three(solid, "uSkyLow", k.skyBottom);
        one(solid, "uNight", k.night); one(solid, "uSnow", k.snowCover); one(solid, "uWet", k.wet); one(solid, "uFog", k.fog); one(solid, "uCloudy", k.cloud); one(solid, "uRain", k.rain); one(solid, "uFlash", flash);
        double c = Math.cos(Math.toRadians(turn)), s = Math.sin(Math.toRadians(turn));
        float[] where = new float[LAMPS * 4], what = new float[LAMPS * 3];
        int used = 0;
        for (float[] l : lamps) if (l[6] > 0 && used < LAMPS) {
            where[used * 4] = (float) (l[0] * c + l[2] * s); where[used * 4 + 1] = l[1]; where[used * 4 + 2] = (float) (l[2] * c - l[0] * s); where[used * 4 + 3] = l[6];
            System.arraycopy(l, 3, what, used * 3, 3); used++;
        }
        GLES30.glUniform4fv(at(solid, "uLamp"), LAMPS, where, 0); GLES30.glUniform3fv(at(solid, "uLampColor"), LAMPS, what, 0);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadeTexture); GLES30.glUniform1i(at(solid, "uShade"), 0);
        int soft = at(solid, "uSoft"), clouds = 0, total = 0;
        for (Part p : parts) if (p.cloud) total++;
        int show = k.cloud <= .05f ? Math.min(1, total) : Math.round(1 + k.cloud * (total - 1));
        for (Part p : parts) {
            if (p.kind == BEAM || p.cloud && clouds++ >= show) continue;
            GLES30.glUniform1i(soft, p.cloud || p.kind == SMOKE ? 1 : 0); part(solid, p);
        }

        // light that only adds
        GLES30.glEnable(GLES30.GL_BLEND); GLES30.glDepthMask(false); GLES30.glDisable(GLES30.GL_CULL_FACE);
        if (k.night > .02f) {
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE);
            GLES30.glUseProgram(beam); matrix(beam, "uCamera", camera); matrix(beam, "uSun", sun); one(beam, "uTime", time); one(beam, "uWind", 0); one(beam, "uNight", k.night);
            for (Part p : parts) if (p.kind == BEAM) part(beam, p);
            GLES30.glUseProgram(glow); matrix(glow, "uCamera", camera); GLES30.glBindVertexArray(rainMesh);
            for (float[] l : lamps) if (l[7] > 0) {
                float on = k.night * (l[8] == 1 ? .15f + .85f * (float) Math.pow(Math.max(0, Math.sin(time * 2.2f)), 3) : 1) * .62f;
                GLES30.glUniform4f(at(glow, "uAt"), (float) (l[0] * c + l[2] * s), l[1], (float) (l[2] * c - l[0] * s), l[7]);
                GLES30.glUniform3f(at(glow, "uTint"), l[3] * on, l[4] * on, l[5] * on); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
            }
        }
        // rain and snow
        float falling = Math.max(k.rain, k.snowfall);
        if (falling > 0) {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
            GLES30.glUseProgram(drop); matrix(drop, "uCamera", camera); one(drop, "uTime", time); one(drop, "uWind", k.wind); one(drop, "uAmount", falling); GLES30.glUniform1i(at(drop, "uSnowing"), k.snowfall > 0 ? 1 : 0);
            float t = mix(1f, .72f, k.night); GLES30.glUniform3f(at(drop, "uTint"), t * .93f, t * .97f, mix(1, .95f, k.night));
            GLES30.glBindVertexArray(rainMesh); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, DROPS * 6);
        }
        GLES30.glDepthMask(true); GLES30.glBindVertexArray(0);
    }

    public void release() {
        GLES30.glDeleteBuffers(3, buffers, 0); GLES30.glDeleteVertexArrays(2, new int[]{mesh, rainMesh}, 0);
        GLES30.glDeleteTextures(1, new int[]{shadeTexture}, 0); GLES30.glDeleteFramebuffers(1, new int[]{shadeBuffer}, 0);
        for (int p : new int[]{solid, depth, sky, drop, glow, beam}) GLES30.glDeleteProgram(p);
    }

    /** A short double flicker every few seconds. */
    private static float flash(float t) { float q = t % 6.5f; return q > 2 && q < 2.12f ? .8f : q > 2.2f && q < 2.5f ? .6f * (2.5f - q) / .3f : 0; }

    private void place(SceneryLook k, float t, float turn) {
        float[] island = new float[16], local = new float[16]; rotation(island, 1, (float) Math.toRadians(turn));
        for (Part p : parts) {
            identity(local); float x = p.x, y = p.y, z = p.z, size = 1;
            switch (p.kind) {
                case SPIN: rotation(local, (int) p.p[1], t * p.p[0] * (p.p[3] == 1 ? .25f + 2.2f * k.wind : 1) + p.p[2]); break;
                case BEAM: rotation(local, 1, t * p.p[0]); break;
                case BOB: y += p.p[0] * (float) Math.sin(t * p.p[1] * 6.28f + p.p[2]); if (p.cloud) { x += .25f * (float) Math.sin(t * .12f + p.p[2]); z -= .25f * (float) Math.sin(t * .12f + p.p[2]); } else rotation(local, 0, .05f * (float) Math.sin(t * 1.3f + p.p[2])); break;
                case DRIVE: {   // along (p0, p1), which is the whole way; once in p2 seconds, starting at p3
                    float q = ((t / p.p[2] + p.p[3]) % 1 + 1) % 1; x += p.p[0] * (q - .5f); z += p.p[1] * (q - .5f);
                    size = SceneryLook.step(0, .06f, q) * SceneryLook.step(1, .94f, q); rotation(local, 1, (float) Math.atan2(-p.p[1], p.p[0])); break; }
                case SMOKE: { float q = (t / p.p[1] + p.p[2]) % 1; y += p.p[0] * q; x += .5f * q * (.3f + k.wind); size = (float) Math.sin(Math.min(1, q * 1.15f) * Math.PI) * (.5f + q); break; }
                case FLY: { float q = t * p.p[1] + p.p[2]; x += p.p[0] * (float) Math.cos(q); z += p.p[0] * (float) Math.sin(q); y += .15f * (float) Math.sin(q * 3); rotation(local, 1, -q - 1.5708f); break; }
                default:
            }
            for (int i = 0; i < 12; i++) local[i] *= Math.max(size, .001f);
            // turn about the pivot, then put it back where it was
            float px = p.x, py = p.y, pz = p.z;
            local[12] = x - (local[0] * px + local[4] * py + local[8] * pz); local[13] = y - (local[1] * px + local[5] * py + local[9] * pz); local[14] = z - (local[2] * px + local[6] * py + local[10] * pz);
            // clouds stay where they are while the island turns
            if (p.cloud) System.arraycopy(local, 0, p.model, 0, 16); else multiply(p.model, island, local);
        }
    }

    private void part(int program, Part p) { matrix(program, "uModel", p.model); GLES30.glDrawElements(GLES30.GL_TRIANGLES, p.count, GLES30.GL_UNSIGNED_SHORT, p.start * 2); }

    // ---- small things
    private final java.util.HashMap<String, Integer> places = new java.util.HashMap<>();
    private int at(int program, String name) { String key = program + name; Integer v = places.get(key); if (v == null) places.put(key, v = GLES30.glGetUniformLocation(program, name)); return v; }
    private void matrix(int p, String n, float[] m) { GLES30.glUniformMatrix4fv(at(p, n), 1, false, m, 0); }
    private void three(int p, String n, float[] v) { GLES30.glUniform3f(at(p, n), v[0], v[1], v[2]); }
    private void one(int p, String n, float v) { GLES30.glUniform1f(at(p, n), v); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static void identity(float[] m) { java.util.Arrays.fill(m, 0); m[0] = m[5] = m[10] = m[15] = 1; }
    private static void rotation(float[] m, int axis, float a) {
        identity(m); float c = (float) Math.cos(a), s = (float) Math.sin(a); int i = (axis + 1) % 3, j = (axis + 2) % 3;
        m[i * 4 + i] = c; m[i * 4 + j] = s; m[j * 4 + i] = -s; m[j * 4 + j] = c;
    }
    private static void multiply(float[] o, float[] l, float[] r) { for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) { float v = 0; for (int k = 0; k < 4; k++) v += l[k * 4 + j] * r[i * 4 + k]; o[i * 4 + j] = v; } }
    private static void look(float[] m, float[] e, float[] c) {
        float fx = c[0] - e[0], fy = c[1] - e[1], fz = c[2] - e[2], l = (float) Math.sqrt(fx * fx + fy * fy + fz * fz); fx /= l; fy /= l; fz /= l;
        float sx = -fz, sz = fx, q = (float) Math.sqrt(sx * sx + sz * sz); sx /= q; sz /= q;
        float ux = -sz * fy, uy = sz * fx - sx * fz, uz = sx * fy;
        m[0] = sx; m[4] = 0; m[8] = sz; m[1] = ux; m[5] = uy; m[9] = uz; m[2] = -fx; m[6] = -fy; m[10] = -fz; m[3] = m[7] = m[11] = 0; m[15] = 1;
        m[12] = -(sx * e[0] + sz * e[2]); m[13] = -(ux * e[0] + uy * e[1] + uz * e[2]); m[14] = fx * e[0] + fy * e[1] + fz * e[2];
    }
    private static int program(String v, String f) {
        int p = GLES30.glCreateProgram();
        for (int i = 0; i < 2; i++) {
            int s = GLES30.glCreateShader(i == 0 ? GLES30.GL_VERTEX_SHADER : GLES30.GL_FRAGMENT_SHADER); GLES30.glShaderSource(s, i == 0 ? v : f); GLES30.glCompileShader(s);
            int[] ok = new int[1]; GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) throw new IllegalStateException("shader: " + GLES30.glGetShaderInfoLog(s));
            GLES30.glAttachShader(p, s); GLES30.glDeleteShader(s);
        }
        GLES30.glLinkProgram(p); int[] ok = new int[1]; GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException("program: " + GLES30.glGetProgramInfoLog(p));
        return p;
    }
}
