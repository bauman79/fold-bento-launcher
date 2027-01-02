package dev.mori.b4;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.PowerManager;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import static dev.mori.b4.MoriMotion.Mode;

/**
 * Launcher-owned widget, not a RemoteViews AppWidget. API 21+, Java 8. Construct on main.
 * The app owns geometry, edit mode, lifecycle, conversation state and audio.
 * Keep one instance and bind it to one launcher session. No manifest edits needed here.
 */
public final class MoriWidget extends FrameLayout implements TextureView.SurfaceTextureListener {
    public interface Actions {
        /** Resolve start/cancel/stop against the LAUNCHER controller, never a local toggle. */
        void onConversationToggle();
        /** Optional telemetry for the local UI: true=animation, false=still art. Never a fatal error. */
        void onMotionAvailable(boolean available);
    }
    private static final ScheduledThreadPoolExecutor GPU=worker();
    private static ScheduledThreadPoolExecutor worker(){
        ScheduledThreadPoolExecutor e=new ScheduledThreadPoolExecutor(1,r->new Thread(r,"Mori-B4-GL"));
        e.setKeepAliveTime(5,TimeUnit.SECONDS);e.allowCoreThreadTimeOut(true);
        e.setRemoveOnCancelPolicy(true);return e;
    }
    private final TextureView texture;
    private final ImageView poster;
    private final TextView badge;
    private final AssetManager files;
    private final PowerManager power;
    private final MoriTapGate tap;
    private final GestureDetector detector;
    private final AtomicReference<MoriTurn> current=new AtomicReference<>();
    private final MoriActor actor=new MoriActor();
    private Actions actions;
    private boolean active,edit,disposed,attached,failed,loadingPoster,mic;
    private Bitmap still;
    private volatile Mode mode=Mode.IDLE;
    private volatile boolean reduced;
    private volatile float strength=1;
    private volatile int syncOffsetMs=0;
    private String folder=MoriGl.SHARED,name="모리";
    private SurfaceTexture target;
    private Worker running;

    public MoriWidget(Context context){
        super(context);files=context.getApplicationContext().getAssets();
        power=(PowerManager)context.getSystemService(Context.POWER_SERVICE);
        setBackgroundColor(0xffdbd7d0);
        setOutlineProvider(new ViewOutlineProvider(){
            public void getOutline(View v,Outline o){
                float r=Math.min(dp(20),Math.min(v.getWidth(),v.getHeight())*.11f);
                o.setRoundRect(0,0,v.getWidth(),v.getHeight(),r);
            }});
        setClipToOutline(true);
        poster=new ImageView(context);poster.setScaleType(ImageView.ScaleType.MATRIX);
        poster.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(poster,new LayoutParams(-1,-1));
        texture=new TextureView(context);texture.setOpaque(true);
        texture.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        texture.setSurfaceTextureListener(this);addView(texture,0,new LayoutParams(-1,-1));
        badge=new TextView(context);badge.setTextColor(Color.WHITE);badge.setTextSize(12);
        badge.setSingleLine(true);badge.setEllipsize(android.text.TextUtils.TruncateAt.END);
        badge.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        badge.setPadding(dp(10),dp(4),dp(10),dp(4));
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xd21b2936);bg.setCornerRadius(dp(14));badge.setBackground(bg);
        LayoutParams lp=new LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);lp.bottomMargin=dp(9);
        addView(badge,lp);
        tap=new MoriTapGate(ViewConfiguration.get(context).getScaledTouchSlop(),ViewConfiguration.getLongPressTimeout());
        detector=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onDoubleTap(MotionEvent e){tap.second();return true;}
            @Override public boolean onDoubleTapEvent(MotionEvent e){return true;}
            @Override public void onLongPress(MotionEvent e){
                tap.cancel();if(ready()&&isLongClickable())performLongClick();
            }
        });
        setClickable(true);setFocusable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setOnClickListener(v->{if(ready())actions.onConversationToggle();});
        updateLabel();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private boolean ready(){return !disposed&&active&&attached&&!edit&&isEnabled()&&actions!=null&&isShown()&&getWindowVisibility()==VISIBLE;}
    @Override public boolean onInterceptTouchEvent(MotionEvent e){return !edit;}
    @Override public boolean onTouchEvent(MotionEvent e){
        if(tap==null)return false;
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_CANCEL){tap.cancel();detector.onTouchEvent(e);return false;}
        if(!ready()){tap.cancel();return false;}
        if(a==MotionEvent.ACTION_DOWN)tap.begin(e.getX(),e.getY(),e.getEventTime(),true);
        else if(a==MotionEvent.ACTION_POINTER_DOWN||a==MotionEvent.ACTION_POINTER_UP)tap.cancel();
        else if(a==MotionEvent.ACTION_MOVE)tap.move(e.getX(),e.getY(),e.getEventTime(),e.getPointerCount());
        detector.onTouchEvent(e);
        if(a==MotionEvent.ACTION_UP&&tap.finish(e.getX(),e.getY(),e.getEventTime())&&ready())performClick();
        return true;
    }
    private void resetGestures(){
        tap.cancel();
        long time=android.os.SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(time,time,MotionEvent.ACTION_CANCEL,0,0,0);
        detector.onTouchEvent(e);e.recycle();
    }
    // UI thread API. The view never claims the space around it or starts an Activity.
    public void setActions(Actions a){actions=a;}
    public void setEditing(boolean editing){edit=editing;resetGestures();sync();}
    public void setHomeActive(boolean visible){
        active=visible&&!disposed;
        if(!active){resetGestures();setReply(null);showState(Mode.IDLE,false);}
        sync();
    }
    /** Which portrait to show: an assets folder prepared like mori_b4, and the name read aloud for it. */
    public void setCharacter(String assets,String spokenName){
        if(disposed)return;
        if(!spokenName.equals(name)){name=spokenName;updateLabel();}
        if(assets.equals(folder))return;
        folder=assets;failed=false;
        if(running!=null){running.stop();running=null;}
        still=null;poster.setImageDrawable(null);poster.setVisibility(VISIBLE);
        sync();
    }
    public void setReducedMotion(boolean value){reduced=value;}
    /** Expression settings: richness .55 calm, 1 normal, 1.35 rich. */
    public void setExpression(float richness,boolean autoGesture,boolean idlePlay){
        actor.setRichness(richness);actor.setAutoGesture(autoGesture);actor.setIdlePlay(idlePlay);
    }
    /** One emotion and/or gesture for the current moment. Returns to the base face by itself. */
    public void express(MoriEmotion emotion,MoriGesture gesture,float intensity){
        if(!disposed&&active)actor.express(emotion,gesture,intensity);
    }
    /** Live level 0..1 while the microphone is really open; used for nods only. */
    public void setMicLevel(float level){actor.setMicLevel(level);}
    private static boolean nightNow(){
        int h=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);return h>=23||h<6;
    }
    public void setMouthStrength(float value){strength=value;}
    public void setSyncOffsetMs(int ms){
        syncOffsetMs=ms;
        MoriTurn activeTurn=current.get();
        if(activeTurn!=null)activeTurn.setSyncOffsetMs(ms);
    }
    /** Reject stale callbacks in your session coordinator BEFORE calling this method. */
    public void setReply(MoriTurn turn){
        // The audio player owns the turn and cancels it. A view only looks at it: the same reply goes on
        // after a page swipe, or on another widget once the phone is folded.
        if(turn!=null)turn.setSyncOffsetMs(syncOffsetMs);
        current.set(disposed||!active?null:turn);
    }
    /** Pass actual recording state, independent of response audio (barge-in). */
    public void showState(Mode next,boolean recording){
        if(disposed)return;
        mode=next==null?Mode.IDLE:next;mic=recording;
        if(mode==Mode.IDLE||mode==Mode.ERROR)setReply(null);
        updateLabel();
    }
    private void updateLabel(){
        String s;
        switch(mode){
            case CONNECTING:s="연결 중";break;
            case LISTENING:s=mic?"듣는 중":"마이크 대기";break;
            case THINKING:s="생각 중";break;
            case SPEAKING:s="답변 중";break;
            case ERROR:s="연결 확인";break;
            default:s="대기";
        }
        if(mic&&mode!=Mode.LISTENING)s="● 마이크 켜짐 · "+s;
        badge.setVisibility(mode==Mode.IDLE&&!mic?GONE:VISIBLE);
        badge.setText(s);setContentDescription(name+", "+s+", 대화 시작 또는 종료");
    }
    public void dispose(){
        if(disposed)return;
        setHomeActive(false);actions=null;disposed=true;
        poster.setImageDrawable(null);still=null;setOnClickListener(null);setClickable(false);
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;sync();}
    @Override protected void onDetachedFromWindow(){attached=false;setHomeActive(false);super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);sync();}
    @Override protected void onVisibilityChanged(View v,int visibility){super.onVisibilityChanged(v,visibility);sync();}
    @Override protected void onSizeChanged(int w,int h,int lastW,int lastH){
        super.onSizeChanged(w,h,lastW,lastH);if(poster!=null){fitPoster();invalidateOutline();}
    }
    private void fitPoster(){
        if(still==null||getWidth()<1||getHeight()<1)return;
        float span=Math.min(getWidth(),getHeight()*.75f),s=span/936;
        float x=(getWidth()-span)/2-56*s,y=(getHeight()-span*4/3)/2+36*s;
        Matrix mat=new Matrix();mat.setScale(1031f*s/still.getWidth(),1526f*s/still.getHeight());mat.postTranslate(x,y);
        poster.setImageMatrix(mat);
    }
    private void loadPoster(){
        if(loadingPoster||still!=null)return;
        final String from=folder;
        loadingPoster=true;GPU.execute(()->{
            Bitmap image=null;
            try{image=MoriGl.decode(files,from,"neutral",2);}catch(Exception|OutOfMemoryError ignored){}
            final Bitmap b=image;
            post(()->{
                loadingPoster=false;
                if(disposed||!attached){if(b!=null)b.recycle();return;}
                if(!from.equals(folder)){if(b!=null)b.recycle();loadPoster();return;}
                still=b;poster.setImageBitmap(b);fitPoster();
            });
        });
    }
    private void sync(){
        // May be called by View before child initialization.
        if(texture==null)return;
        boolean visible=active&&!disposed&&attached&&getWindowVisibility()==VISIBLE&&isShown();
        if(!visible||edit||target==null||failed){
            if(running!=null){running.stop();running=null;}
            poster.setVisibility(VISIBLE);
            if(visible)loadPoster();
            return;
        }
        if(running==null){
            loadPoster();running=new Worker(target);running.start();
        }
    }
    public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){target=t;failed=false;sync();}
    public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){fitPoster();}
    public void onSurfaceTextureUpdated(SurfaceTexture t){}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture t){
        if(t==target){target=null;sync();}
        // Deferred release: FIFO after all draw/cleanup work, never race a swap.
        GPU.execute(t::release);return false;
    }
    /** Battery saver is on, or the phone is getting warm. */
    private boolean saving(){
        if(power==null)return false;
        return power.isPowerSaveMode()||Build.VERSION.SDK_INT>=29&&power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_MODERATE;
    }
    /** Time between frames. Saving halves the rate; lips at 30 frames a second still follow speech. */
    static int frameMs(Mode status,boolean reduced,boolean moving,boolean calm){
        int ms=status==Mode.SPEAKING?16:reduced?450:moving?16:status==Mode.IDLE?84:50;
        return calm&&ms<450?ms*2:ms;
    }
    private final class Worker implements Runnable {
        private final SurfaceTexture surfaceTexture;
        private final AtomicBoolean done=new AtomicBoolean();
        private final String look=folder;
        private MoriGl gl;
        private MoriMotion motion;
        private volatile ScheduledFuture<?> pending;
        private boolean sent;
        private long nightCheck=Long.MIN_VALUE,powerCheck=Long.MIN_VALUE;
        private boolean calm;
        Worker(SurfaceTexture st){surfaceTexture=st;}
        void start(){pending=GPU.schedule(this,0,TimeUnit.MILLISECONDS);}
        void stop(){
            done.set(true);ScheduledFuture<?> f=pending;if(f!=null)f.cancel(false);
            GPU.execute(()->{if(gl!=null){gl.release();gl=null;}motion=null;});
        }
        public void run(){
            if(done.get())return;
            try{
                if(gl==null){gl=new MoriGl(files,look);motion=gl.init(surfaceTexture,actor);}
                if(done.get())return;
                Mode status=mode;long ns=System.nanoTime();
                if(ns>=nightCheck){nightCheck=ns+60000000000L;actor.setNight(nightNow());}
                if(ns>=powerCheck){powerCheck=ns+5000000000L;calm=saving();}
                float[] pose=motion.pose(ns,status,current.get(),reduced,strength);
                gl.draw(pose,motion.turned());
                if(!sent){
                    sent=true;post(()->{
                        if(running!=this||done.get())return;
                        poster.setVisibility(INVISIBLE);
                        if(actions!=null)actions.onMotionAvailable(true);
                    });
                }
                int ms=frameMs(status,reduced,actor.isMoving(),calm);
                // Hold the last gentle pose when reduced motion is on; keep speech responsive.
                if(!done.get()){
                    long cost=(System.nanoTime()-ns)/1000000;
                    pending=GPU.schedule(this,Math.max(2,ms-cost),TimeUnit.MILLISECONDS);
                }
            }catch(Exception|OutOfMemoryError|LinkageError failure){
                android.util.Log.w("MoriB4","Animation unavailable: "+failure.getClass().getSimpleName());
                if(gl!=null){gl.release();gl=null;}motion=null;
                post(()->{
                    if(running!=this||done.get())return;
                    failed=true;sync();if(actions!=null)actions.onMotionAvailable(false);
                });
            }
        }
    }
}
