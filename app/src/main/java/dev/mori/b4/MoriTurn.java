package dev.mori.b4;

import java.util.concurrent.atomic.AtomicLongArray;
import static java.lang.Math.*;

/**
 * Per-response, visual-only tap. One producer on the EXISTING PCM writer; one consumer
 * on the GL thread. No PCM is retained. Only 10ms energy and band weights are stored.
 * No audio device handles, network access, microphone, locks, I/O or playback here.
 */
public final class MoriTurn {
    // Roughly 20.48s of features: bounded for long replies. Don't prefill a whole file.
    private static final int N=2048;
    private final AtomicLongArray cues = new AtomicLongArray(N);
    private final int rate, channels, window;
    private final double a,b,c;
    private final double[] lo=new double[2], mid=new double[2], hi=new double[2];
    private long written,seq;
    private double pow,below,vowel,air;
    private int count;
    private boolean sealed;
    private volatile boolean dead;
    private volatile long end=Long.MAX_VALUE;
    private volatile long frame=-1, updateNs;
    private long lastFrame=-1;
    private double peak=.088;
    private long extended,origin,prior;
    private boolean trackBound;

    public MoriTurn(int sampleRateHz,int channels) {
        if(sampleRateHz<8000||sampleRateHz>192000||channels<1||channels>2)
            throw new IllegalArgumentException("PCM16 output: 8–192 kHz mono or stereo");
        rate=sampleRateHz;this.channels=channels; window=round(rate*.01f);
        a=1-exp(-2*PI*440/rate); b=1-exp(-2*PI*1030/rate); c=1-exp(-2*PI*2350/rate);
    }
    private void sample(int x){
        int k=count%channels;double s=x/32768.;
        lo[k]+=a*(s-lo[k]);mid[k]+=b*(s-mid[k]);hi[k]+=c*(s-hi[k]);
        pow+=s*s;below+=lo[k]*lo[k];vowel+=(hi[k]-mid[k])*(hi[k]-mid[k]);air+=(s-hi[k])*(s-hi[k]);
        if(++count==window*channels)emit();
    }
    private static double sat(double x){return max(0,min(1,x));}
    private static double ease(double x){x=sat(x);return x*x*(3-2*x);}
    private static long q(double x){return round(255*sat(x));}
    private void emit(){
        double rms=sqrt(pow/count),div=1/(pow+1e-12);
        peak=max(.045,max(rms,peak*.996));
        double level=rms<=.0028?0:pow(sat((rms-.0028)/(peak-.0028)),.68);
        double high=vowel*div,noise=air*div;
        double hiss=ease((noise+.42*high-.14)/.48);
        double strength=level*(1-.76*hiss);
        double round=sat((below*div-.40-.68*high-.82*noise)*2.08)*ease(strength*2.45);
        double wide=sat((high+.52*noise-.054)*4.1)*strength;
        // A single atomic write publishes generation + four weights.
        long data=(q(strength)<<24)|(q(round)<<16)|(q(wide)<<8)|q(hiss*ease(level*5.5));
        cues.set((int)seq&(N-1),((seq+1)<<32)|data);
        seq++;count=0;pow=below=vowel=air=0;
    }
    /** Only the bytes that the original write accepted, little endian, final output format. */
    public void acceptBytes(byte[] pcm,int offset,int length){
        if(dead||length==0)return;
        if(sealed||pcm==null||offset<0||length<0||offset>pcm.length-length||length%(2*channels)!=0){cancel();return;}
        for(int i=offset;i<offset+length;i+=2)sample((pcm[i]&255)|(pcm[i+1]<<8));
        written+=length/(2*channels);
    }
    /** Offsets and lengths in shorts, not bytes. Use one of the two accept methods per write. */
    public void acceptShorts(short[] pcm,int offset,int length){
        if(dead||length==0)return;
        if(sealed||pcm==null||offset<0||length<0||offset>pcm.length-length||length%channels!=0){cancel();return;}
        for(int i=offset;i<offset+length;i++)sample(pcm[i]);
        written+=length/channels;
    }
    /** Producer only. Do not cancel while the final audio is still queued. */
    public void endOfWrites(){if(!dead&&!sealed){sealed=true;if(count!=0)emit();end=written;}}
    public void cancel(){dead=true;frame=-1;}
    public boolean isCancelled(){return dead;}

    /** Playback owner only, every 16–33 ms. Position RELATIVE to the first accepted
     * frame of this response, not the number of frames in the network queue. */
    public void present(long playedFrames,boolean advancing){
        if(dead)return;
        if(advancing&&playedFrames>=0&&playedFrames!=lastFrame){
            lastFrame=playedFrames;updateNs=System.nanoTime();
        }
        frame=advancing?playedFrames:-1;
    }
    /** Optional adapter: call once BEFORE first write to this mixer generation.
     * Both arguments are absolute extended frames since last flush/reset. */
    public void bindTrack(long headNow,long firstResponseFrame){
        if(headNow<0||firstResponseFrame<0||trackBound){cancel();return;}
        extended=headNow;prior=headNow&0xffffffffL;origin=firstResponseFrame;trackBound=true;
    }
    /** Use this INSTEAD of present() if the host has a 32-bit AudioTrack cursor.
     * Never call through a stale player. Recreate this turn on flush/restart. */
    public void tickTrack(int playbackHead,boolean playing){
        if(dead||!trackBound)return;
        long now=playbackHead&0xffffffffL,d=(now-prior)&0xffffffffL;
        if(d>0x7fffffffL){cancel();return;}
        prior=now;extended+=d;present(extended-origin,playing);
    }
    private long at(long i){
        if(i<0)return 0;
        long v=cues.get((int)i&(N-1));
        return (v>>>32)==i+1?v:0;
    }
    private volatile int syncOffsetMs = 0;

    /** Optional latency offset in ms (positive delays lip motion to match Bluetooth/speaker output). */
    public void setSyncOffsetMs(int ms){
        syncOffsetMs=max(-80,min(200,ms));
    }

    /** Renderer only. smoothed energy, rounding, spread, frication, 10 ms bins. */
    void sampleAt(long ns,float[] x){
        x[0]=x[1]=x[2]=x[3]=0;
        long f=frame;
        if(dead||f<0||ns-updateNs>120000000L)return;
        int offMs=syncOffsetMs;
        long adj=offMs==0?f:f-(long)offMs*rate/1000L;
        if(adj<0||adj>=end)return;
        long k=adj/window;if(at(k)==0)return;
        float sum=0;
        for(int i=-2;i<=3;i++){
            long r=at(k+i);if(r==0)continue;
            int weight=i==0?6:(i==1||i==-1?4:i==3?1:2);
            x[0]+=weight*((r>>>24)&255);x[1]+=weight*((r>>>16)&255);
            x[2]+=weight*((r>>>8)&255);x[3]+=weight*(r&255);sum+=weight;
        }
        if(sum>0)for(int i=0;i<4;i++)x[i]/=sum*255f;
        if(dead)x[0]=x[1]=x[2]=x[3]=0;
    }
}
