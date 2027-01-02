package dev.mori.b4;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.view.Surface;
import java.io.IOException;
import java.io.InputStream;
import static android.opengl.GLES30.*;

/** Single EGL context per visible portrait. Never invoked on the audio or UI thread. */
final class MoriGl {
    private EGLDisplay display=EGL14.EGL_NO_DISPLAY;
    private EGLSurface surface=EGL14.EGL_NO_SURFACE;
    private EGLContext context=EGL14.EGL_NO_CONTEXT;
    private Surface window;
    private boolean initialized, current;
    private int program,controls,view,turn,hand;
    private final int[] textures=new int[8];
    private final int[] size=new int[2];
    private final AssetManager files;
    private final String folder;
    /** Motion, vertex shader and fragment shader are shared; only pictures and measured proportions differ. */
    static final String SHARED="mori_b4";
    MoriGl(AssetManager files,String folder){this.files=files;this.folder=folder;}
    private static String art(String folder,String name){
        return folder+"/"+name+(folder.equals(SHARED)&&!name.equals("mood")&&!name.equals("turns")&&!name.equals("hand")?".png":".webp");
    }
    private static void expect(boolean condition,String what){
        if(!condition)throw new IllegalStateException("Mori B4: "+what);
    }
    private static int shader(int kind,String source){
        int s=glCreateShader(kind);glShaderSource(s,source);glCompileShader(s);
        int[] status=new int[1];glGetShaderiv(s,GL_COMPILE_STATUS,status,0);
        if(status[0]!=GL_TRUE)throw new IllegalStateException("Mori B4 compile: "+glGetShaderInfoLog(s));
        return s;
    }
    private byte[] data(String path)throws IOException{
        try(InputStream in=files.open(path)){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] block=new byte[8192];int n;
            while((n=in.read(block))!=-1)out.write(block,0,n);
            return out.toByteArray();
        }
    }
    static Bitmap decode(AssetManager files,String folder,String name,int scale)throws IOException{
        BitmapFactory.Options opt=new BitmapFactory.Options();
        opt.inScaled=false;opt.inSampleSize=scale;opt.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=files.open(art(folder,name))){
            Bitmap img=BitmapFactory.decodeStream(in,null,opt);
            if(img==null)throw new IOException("B4 texture");
            return img;
        }
    }
    MoriMotion init(SurfaceTexture texture,MoriActor actor)throws IOException{
        display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        expect(display!=EGL14.EGL_NO_DISPLAY,"display");
        int[] nums=new int[2];
        initialized=EGL14.eglInitialize(display,nums,0,nums,1);expect(initialized,"initialize");
        int[] attrs={EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,EGL14.EGL_RENDERABLE_TYPE,0x0040,
            EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_NONE};
        EGLConfig[] config=new EGLConfig[1];
        expect(EGL14.eglChooseConfig(display,attrs,0,config,0,1,nums,0)&&nums[0]>0,"ES3 config");
        context=EGL14.eglCreateContext(display,config[0],EGL14.EGL_NO_CONTEXT,
            new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE},0);
        expect(context!=EGL14.EGL_NO_CONTEXT,"context");
        window=new Surface(texture);
        surface=EGL14.eglCreateWindowSurface(display,config[0],window,new int[]{EGL14.EGL_NONE},0);
        expect(surface!=EGL14.EGL_NO_SURFACE,"window");
        current=EGL14.eglMakeCurrent(display,surface,surface,context);expect(current,"bind");
        glGetIntegerv(GL_MAX_TEXTURE_SIZE,nums,0);expect(nums[0]>=1536,"texture size");
        int vertex=shader(GL_VERTEX_SHADER,new String(data(SHARED+"/mori.vert"),"UTF-8"));
        String source=new String(data(SHARED+"/mori.frag"),"UTF-8");
        // The shader keeps each character's measured face behind one switch, so a fix reaches every character.
        if(!folder.equals(SHARED))source=source.replaceFirst("\n","\n#define DOYUN\n");
        int frag=shader(GL_FRAGMENT_SHADER,source);
        program=glCreateProgram();glAttachShader(program,vertex);glAttachShader(program,frag);
        glLinkProgram(program);glGetProgramiv(program,GL_LINK_STATUS,nums,0);
        expect(nums[0]==GL_TRUE,"link: "+glGetProgramInfoLog(program));
        glDeleteShader(vertex);glDeleteShader(frag);glUseProgram(program);
        view=glGetUniformLocation(program,"view");controls=glGetUniformLocation(program,"state[0]");
        expect(view>=0&&controls>=0,"uniforms");
        glGenTextures(8,textures,0);
        String[] labels={"base","ex","srcLip","mood","path"},names={"neutral","face","lips","mood"};
        glPixelStorei(GL_UNPACK_ALIGNMENT,1);
        for(int i=0;i<4;i++){
            Bitmap image=decode(files,folder,names[i],1);
            try{
                expect(image.getWidth()==(i==0?1031:1536)&&image.getHeight()==(i==0?1526:i==3?640:1024),"image dimensions");
                bind(i);
                // Top row first, as in B4's browser renderer. Do NOT flip this texture.
                GLUtils.texImage2D(GL_TEXTURE_2D,0,image,0);
                glUniform1i(glGetUniformLocation(program,labels[i]),i);
                expect(glGetError()==GL_NO_ERROR,"texture upload");
            }finally{image.recycle();}
        }
        // How far each skin point travels to the three expression portraits: half floats, x and y.
        byte[] way=data(folder+"/mood.f16");expect(way.length==384*160*4,"expression path");
        java.nio.ByteBuffer path=java.nio.ByteBuffer.allocateDirect(way.length).order(java.nio.ByteOrder.nativeOrder());
        path.put(way).position(0);
        bind(4);glTexImage2D(GL_TEXTURE_2D,0,GL_RG16F,384,160,0,GL_RG,GL_HALF_FLOAT,path);
        glUniform1i(glGetUniformLocation(program,labels[4]),4);
        expect(glGetError()==GL_NO_ERROR,"expression path upload");
        if(folder.equals(SHARED))turns();
        glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);
        return new MoriMotion(data(SHARED+"/motion.f32"),actor);
    }
    /** Photographs of her open hand, of the turned, lowered and tilted head, and how far each point travels to them. Only Mori has them. */
    private void turns()throws IOException{
        Bitmap image=decode(files,folder,"turns",1);
        try{
            expect(image.getWidth()==1900&&image.getHeight()==1900,"turn dimensions");
            bind(5);GLUtils.texImage2D(GL_TEXTURE_2D,0,image,0);
        }finally{image.recycle();}
        image=decode(files,folder,"hand",1);
        try{
            expect(image.getWidth()==300&&image.getHeight()==550,"hand dimensions");
            bind(7);GLUtils.texImage2D(GL_TEXTURE_2D,0,image,0);
        }finally{image.recycle();}
        byte[] way=data(folder+"/turns.f16");expect(way.length==238*238*4,"turn path");
        java.nio.ByteBuffer path=java.nio.ByteBuffer.allocateDirect(way.length).order(java.nio.ByteOrder.nativeOrder());
        path.put(way).position(0);
        bind(6);glTexImage2D(GL_TEXTURE_2D,0,GL_RG16F,238,238,0,GL_RG,GL_HALF_FLOAT,path);
        glUniform1i(glGetUniformLocation(program,"turns"),5);glUniform1i(glGetUniformLocation(program,"turnWay"),6);glUniform1i(glGetUniformLocation(program,"palm"),7);
        turn=glGetUniformLocation(program,"turn");hand=glGetUniformLocation(program,"hand");
        expect(turn>=0&&hand>=0&&glGetError()==GL_NO_ERROR,"turn upload");
    }
    private void bind(int i){
        glActiveTexture(GL_TEXTURE0+i);glBindTexture(GL_TEXTURE_2D,textures[i]);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
    }
    void draw(float[] values,float[] turned){
        expect(EGL14.eglQuerySurface(display,surface,EGL14.EGL_WIDTH,size,0)
            && EGL14.eglQuerySurface(display,surface,EGL14.EGL_HEIGHT,size,1),"surface size");
        int w=size[0],h=size[1];if(w<=0||h<=0)return;
        // Aspect fit the original portrait inside the host. No full-body stage/zoom.
        int vw=Math.min(w,h*3/4);vw-=vw%3;int vh=vw*4/3;if(vw<3)return;
        glClearColor(.851f,.835f,.804f,1);glClear(GL_COLOR_BUFFER_BIT);
        // Center the 3:4 viewport. The B4 shader uses
        // gl_FragCoord, so compensate for the viewport offset if host is not exactly 3:4.
        int x=(w-vw)/2,y=(h-vh)/2;
        glViewport(x,y,vw,vh);
        glUniform3f(view,56f-x*936f/vw,-36f+y*936f/vw,vw);
        glUniform1fv(controls,26,values,0);
        if(folder.equals(SHARED)){glUniform3f(turn,turned[0],turned[1],turned[2]);glUniform2f(hand,turned[3],turned[4]);}
        glDrawArrays(GL_TRIANGLES,0,3);
        expect(glGetError()==GL_NO_ERROR&&EGL14.eglSwapBuffers(display,surface),"draw/swap");
    }
    void release(){
        if(initialized){
            if(current){
                glDeleteTextures(8,textures,0);if(program!=0)glDeleteProgram(program);
                EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);
            }
            if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);
            if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);
            EGL14.eglReleaseThread();EGL14.eglTerminate(display);
        }
        if(window!=null)window.release();
    }
}
