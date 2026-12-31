package dev.mori.b4;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static java.lang.Math.*;

/** Render-thread only. The silent reference is NEVER played as a speaking loop.
 * Channel 25 drives the chin independently of channel 16 (lip separation). */
public final class MoriMotion {
    public enum Mode { IDLE, CONNECTING, LISTENING, THINKING, SPEAKING, ERROR }
    private static final int N=720,C=26;
    private final float[] track=new float[N*C],p=new float[C],input=new float[4];
    private float open,round,wide,air,jaw,pulse,slow,listen,ponder;
    private long last;
    private double elapsed;
    private MoriTurn prior;

    public MoriMotion(byte[] bytes){
        if(bytes.length!=4*N*C)throw new IllegalArgumentException("B4 motion size");
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(track);
        for(float v:track)if(!(abs(v)<1024f))throw new IllegalArgumentException("B4 motion value");
    }
    private static float damp(float x,float target,float dt,double sec){
        return (float)(x+(target-x)*(1-exp(-dt/sec)));
    }
    /** Returned array reused; never mutate or share across threads. */
    public float[] pose(long ns,Mode mode,MoriTurn reply,boolean reduce,float intensity){
        float dt=last==0?1f/30:max(0f,min(.1f,(ns-last)*1e-9f)); last=ns;elapsed+=dt;
        double f=(elapsed*60)%N;int i=(int)f;float w=(float)(f-i);
        for(int k=0;k<C;k++)p[k]=track[i*C+k]*(1-w)+track[((i+1)%N)*C+k]*w;
        if(reply!=prior){
            open=round=wide=air=jaw=pulse=slow=0;prior=reply;
        }
        boolean talking=mode==Mode.SPEAKING&&reply!=null&&!reply.isCancelled();
        if(talking)reply.sampleAt(ns,input);
        float v=talking?input[0]:0;
        float base=talking?input[1]*.78f:0,stretch=talking?input[2]:0,fr=talking?input[3]:0;
        round=damp(round,base,dt,.042);wide=damp(wide,stretch,dt,.045);air=damp(air,fr,dt,.03);
        float gain=Float.isNaN(intensity)?1f:max(.5f,min(1.2f,intensity));
        float target=max(0f,22.1f*v*(1-.47f*round-.32f*wide)-.45f);
        open=damp(open,min(22.3f,target*gain),dt,target*gain>open?.025:.037);
        jaw=damp(jaw,min(9.4f,target*gain*.405f*(1-.21f*round)),dt,.056);
        if(!talking){open=jaw=wide=round=air=0;}
        if(open<.19f&&v==0)open=0;
        if(jaw<.12f&&v==0)jaw=0;
        pulse=damp(pulse,v,dt,.093);slow=damp(slow,v,dt,.19);
        listen=damp(listen,mode==Mode.LISTENING?1:0,dt,.29);
        ponder=damp(ponder,mode==Mode.THINKING?1:0,dt,.34);
        float g=reduce?0:.51f+.34f*slow+.11f*listen;
        for(int k=0;k<9;k++)p[k]*=g;
        p[1]+=(reduce?0:.042f*(slow-pulse)-.029f*listen);
        p[4]+=(reduce?0:3.8f*(slow-pulse));
        p[9]=reduce?0:.57f*p[9]+2*ponder;p[10]=reduce?0:.6f*p[10];
        if(reduce)p[11]=0;
        p[12]=reduce?0:.44f*p[12]+.43f*(pulse-slow)+.19f*listen+.1f*ponder;
        p[13]*=reduce?0:.46f;p[14]*=reduce?0:.34f;
        float smile=reduce?0:.16f*p[19]+.072f*slow+.087f*listen;
        p[15]=.85f*smile+.15f*wide;p[16]=open;p[17]=3*wide-4.15f*round-.3f*air;
        p[18]=round;p[19]=smile;p[20]=1.8f*wide+open*.091f-1.37f*round;
        p[21]=.6f*air*(1-pulse);p[22]=1-.68f*round;p[23]=.24f*pulse+.31f*air;
        p[24]=(reduce?0:.14f*p[24])+.09f*wide;p[25]=jaw;
        return p;
    }
}
