package dev.mori.b4;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static java.lang.Math.*;

/** Render-thread only. The silent reference is NEVER played as a speaking loop.
 * Channel 25 drives the chin independently of channel 16 (lip separation). */
public final class MoriMotion {
    public enum Mode { IDLE, CONNECTING, LISTENING, THINKING, SPEAKING, ERROR }
    private static final int N=720,C=26;
    private final float[] track=new float[N*C],p=new float[C],input=new float[4],shape=new float[5];
    private final MoriActor actor;
    private float closed;
    private float open,round,wide,air,jaw,pulse,slow,listen,ponder;
    private long last;
    private double elapsed;
    private MoriTurn prior;

    /** Audio-only base motion, exactly as v4.0.0. */
    public MoriMotion(byte[] bytes){this(bytes,null);}
    public MoriMotion(byte[] bytes,MoriActor actor){
        this.actor=actor;
        if(bytes.length!=4*N*C)throw new IllegalArgumentException("B4 motion size");
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(track);
        for(float v:track)if(!(abs(v)<1024f))throw new IllegalArgumentException("B4 motion value");
    }
    /** Beside the 26 channels, drawn from photographs: -1 left..1 right, 0..1 down, 0..1 tilted, hand raised 0..1, its lean. */
    public float[] turned(){return actor==null?new float[5]:actor.turned;}
    private static float damp(float x,float target,float dt,double sec){
        return (float)(x+(target-x)*(1-exp(-dt/sec)));
    }
    /** Returned array reused; never mutate or share across threads. */
    public float[] pose(long ns,Mode mode,MoriTurn reply,boolean reduce,float intensity){
        float dt=last==0?1f/30:max(0f,min(.1f,(ns-last)*1e-9f)); last=ns;elapsed+=dt;
        double f=(elapsed*60)%N;int i=(int)f;float w=(float)(f-i);
        for(int k=0;k<C;k++)p[k]=track[i*C+k]*(1-w)+track[((i+1)%N)*C+k]*w;
        if(reply!=prior){
            if(reply==null||reply.isCancelled()||mode!=Mode.SPEAKING){
                if(mode!=Mode.SPEAKING||(reply!=null&&reply.isCancelled())){
                    open=round=wide=air=jaw=pulse=slow=0;
                }
            }
            prior=reply;
        }
        boolean cancelled=reply!=null&&reply.isCancelled();
        boolean talking=mode==Mode.SPEAKING&&reply!=null&&!cancelled;
        if(talking)reply.sampleAt(ns,input);
        float v=talking?input[0]:0;
        float base=talking?input[1]*.84f:0,stretch=talking?input[2]*1.08f:0,fr=talking?input[3]:0;
        // Text shapes refine the audio mouth; weight 0 leaves the v4.0.0 path untouched.
        float text=0;
        if(talking){reply.sampleShape(ns,shape);text=shape[4];}
        if(text>0){
            float gate=min(1f,v*6);
            base+=(shape[1]*.95f*gate-base)*.88f*text;stretch+=(shape[2]*.95f*gate-stretch)*.85f*text;
        }
        closed=damp(closed,text>0?shape[3]:0,dt,text>0&&shape[3]>closed?.007:.020);
        round=damp(round,base,dt,.036);wide=damp(wide,stretch,dt,.038);air=damp(air,fr,dt,.028);
        float gain=Float.isNaN(intensity)?1f:max(.5f,min(1.2f,intensity));
        float target=max(0f,22.1f*v*(1-.45f*round-.30f*wide)-.42f);
        if(text>0){
            // Quiet syllables still open a little, so sentence endings do not mumble.
            float heard=v>.035f?max(v,.24f):v;
            float shaped=max(0f,22.1f*heard*(1-.45f*round-.30f*wide)-.42f)*(.42f+.76f*shape[0]);
            target+=(shaped-target)*text;
        }
        // Korean syllable articulation: crisp attack (19ms) + smooth natural release (44ms)
        open=damp(open,min(22.3f,target*gain),dt,target*gain>open?.019:actor!=null&&v<.02f?.070:.044);
        jaw=damp(jaw,min(9.4f,target*gain*.405f*(1-.21f*round)),dt,target*gain*.405f>jaw?.044:.058);
        if(mode!=Mode.SPEAKING||cancelled){
            open=jaw=wide=round=air=closed=0;
        }else if(!talking){
            // Smooth mouth close when a speaking turn drains naturally
            open=damp(open,0f,dt,.045);
            jaw=damp(jaw,0f,dt,.052);
            wide=damp(wide,0f,dt,.045);
            round=damp(round,0f,dt,.045);
            air=damp(air,0f,dt,.035);
        }
        if(open<.19f&&v==0)open=0;
        if(jaw<.12f&&v==0)jaw=0;
        pulse=damp(pulse,v,dt,.082);slow=damp(slow,v,dt,.18);
        listen=damp(listen,mode==Mode.LISTENING?1:0,dt,.26);
        ponder=damp(ponder,mode==Mode.THINKING?1:0,dt,.30);
        float g=reduce?0:.52f+.36f*slow+.12f*listen;
        for(int k=0;k<9;k++)p[k]*=g;
        float emphasis=max(-0.5f,min(0.8f,pulse-slow));
        float listenNod=reduce?0:(float)(Math.sin(elapsed*2.05)*0.016f*listen);
        float ponderTilt=reduce?0:(float)(Math.sin(elapsed*1.15)*0.012f*ponder);
        p[1]+=(reduce?0:-.052f*emphasis-.032f*listen+listenNod);
        p[2]+=(reduce?0:ponderTilt);
        p[4]+=(reduce?0:4.4f*(slow-pulse)+1.2f*listenNod*40f);
        p[9]=reduce?0:.57f*p[9]+2.4f*ponder;p[10]=reduce?0:.6f*p[10]+0.8f*ponder;
        if(reduce)p[11]=0;
        p[12]=reduce?0:.44f*p[12]+.54f*emphasis+.22f*listen+.14f*ponder;
        p[13]*=reduce?0:.46f;p[14]*=reduce?0:.34f;
        float smile=reduce?0:.16f*p[19]+.082f*slow+.105f*listen;
        p[15]=.85f*smile+.16f*wide;p[16]=open;p[17]=3.25f*wide-4.35f*round-.3f*air;
        p[18]=round;p[19]=smile;p[20]=1.9f*wide+open*.091f-1.42f*round;
        p[21]=.6f*air*(1-pulse);p[22]=1-.68f*round;p[23]=.26f*pulse+.32f*air;
        p[24]=(reduce?0:.14f*p[24])+.10f*wide;p[25]=jaw;
        if(closed>.002f){
            // Lips really meet: closure wins over every opening term.
            float c=min(1f,closed*1.12f),gap=open*(1-c);
            p[16]=gap;p[20]-=(open-gap)*.091f;p[21]=max(p[21],.85f*c);p[23]*=1-c;p[25]=jaw*(1-.30f*c);p[17]*=1-.3f*c;
        }
        if(actor!=null)actor.apply(p,dt,mode,v,emphasis,reduce);
        return p;
    }
}
