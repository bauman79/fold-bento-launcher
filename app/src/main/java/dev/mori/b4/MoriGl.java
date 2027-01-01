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
    private int program,controls,view;
    private final int[] textures=new int[3];
    private final int[] size=new int[2];
    private final AssetManager files;
    MoriGl(AssetManager files){this.files=files;}
    private static void expect(boolean condition,String what){
        if(!condition)throw new IllegalStateException("Mori B4: "+what);
    }
    private static int shader(int kind,String source){
        int s=glCreateShader(kind);glShaderSource(s,source);glCompileShader(s);
        int[] status=new int[1];glGetShaderiv(s,GL_COMPILE_STATUS,status,0);
        if(status[0]!=GL_TRUE)throw new IllegalStateException("Mori B4 compile: "+glGetShaderInfoLog(s));
        return s;
    }
    private byte[] data(String name)throws IOException{
        try(InputStream in=files.open("mori_b4/"+name)){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] block=new byte[8192];int n;
            while((n=in.read(block))!=-1)out.write(block,0,n);
            return out.toByteArray();
        }
    }
    static Bitmap decode(AssetManager files,String name,int scale)throws IOException{
        BitmapFactory.Options opt=new BitmapFactory.Options();
        opt.inScaled=false;opt.inSampleSize=scale;opt.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=files.open("mori_b4/"+name)){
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
        int vertex=shader(GL_VERTEX_SHADER,new String(data("mori.vert"),"UTF-8"));
        int frag=shader(GL_FRAGMENT_SHADER,new String(data("mori.frag"),"UTF-8"));
        program=glCreateProgram();glAttachShader(program,vertex);glAttachShader(program,frag);
        glLinkProgram(program);glGetProgramiv(program,GL_LINK_STATUS,nums,0);
        expect(nums[0]==GL_TRUE,"link: "+glGetProgramInfoLog(program));
        glDeleteShader(vertex);glDeleteShader(frag);glUseProgram(program);
        view=glGetUniformLocation(program,"view");controls=glGetUniformLocation(program,"state[0]");
        expect(view>=0&&controls>=0,"uniforms");
        glGenTextures(3,textures,0);
        String[] labels={"base","ex","srcLip"},names={"neutral.png","face.png","lips.png"};
        glPixelStorei(GL_UNPACK_ALIGNMENT,1);
        for(int i=0;i<3;i++){
            Bitmap image=decode(files,names[i],1);
            try{
                expect(image.getWidth()==(i==0?1031:1536)&&image.getHeight()==(i==0?1526:1024),"image dimensions");
                glActiveTexture(GL_TEXTURE0+i);glBindTexture(GL_TEXTURE_2D,textures[i]);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
                // Top row first, as in B4's browser renderer. Do NOT flip this texture.
                GLUtils.texImage2D(GL_TEXTURE_2D,0,image,0);
                glUniform1i(glGetUniformLocation(program,labels[i]),i);
                expect(glGetError()==GL_NO_ERROR,"texture upload");
            }finally{image.recycle();}
        }
        glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);
        return new MoriMotion(data("motion.f32"),actor);
    }
    void draw(float[] values){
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
        glDrawArrays(GL_TRIANGLES,0,3);
        expect(glGetError()==GL_NO_ERROR&&EGL14.eglSwapBuffers(display,surface),"draw/swap");
    }
    void release(){
        if(initialized){
            if(current){
                glDeleteTextures(3,textures,0);if(program!=0)glDeleteProgram(program);
                EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);
            }
            if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);
            if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);
            EGL14.eglReleaseThread();EGL14.eglTerminate(display);
        }
        if(window!=null)window.release();
    }
}
