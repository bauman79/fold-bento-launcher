package dev.mori.b4;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import static dev.mori.b4.MoriMotion.Mode.*;

/** JVM-only contract tests. No internet, keys, audio playback, or saved recordings. */
public final class MotionChecks {
    static int tests;
    static void check(boolean v,String s){if(!v)throw new AssertionError(s);System.out.println("OK  "+s);tests++;}
    static void pose(PrintWriter log,float[] p){log.println(Arrays.toString(p));}
    static short[] probe(){
        short[] x=new short[24000];int n=29,a=0;
        for(int i=4800;i<16800;i++){
            n=n*1664525+1013904223;
            a=(a*7+(n>>16))/8;
            x[i]=(short)a;
        }return x;
    }
    public static void main(String[] args)throws Exception{
        byte[] d=Files.readAllBytes(Paths.get(args[0]));
        MoriMotion face=new MoriMotion(d);MoriTurn r=new MoriTurn(24000,1);
        short[] x=probe();
        for(int i=0;i<x.length;i+=733)r.acceptShorts(x,i,Math.min(733,x.length-i));
        r.endOfWrites();float[] u=new float[4];r.present(1100,true);r.sampleAt(System.nanoTime(),u);
        check(u[0]==0,"prefetched speech does not animate a silent playback frame");
        r.present(8800,true);r.sampleAt(System.nanoTime(),u);float mark=u[0];
        check(mark>.10,"accepted output drives the mouth at the playback cursor");
        r.present(8800,false);r.sampleAt(System.nanoTime(),u);check(u[0]==0,"paused");
        r.present(8840,true);r.sampleAt(System.nanoTime()+130000000L,u);check(u[0]==0,"stalled cursor");
        r.present(23999,true);r.sampleAt(System.nanoTime(),u);check(u[0]==0,"trailing silence");
        r.present(24000,true);r.sampleAt(System.nanoTime(),u);check(u[0]==0,"end of playback");
        MoriTurn a=new MoriTurn(24000,1);a.bindTrack(0xfffffff0L,0x100000000L+225);
        a.acceptShorts(x,0,x.length);a.tickTrack(109,true);a.sampleAt(System.nanoTime(),u);
        check(u[0]==0,"before first reply frame, across uint32 rollover");
        a.tickTrack(9025,true);a.sampleAt(System.nanoTime(),u);check(u[0]==mark,"correct origin after rollover");
        a.tickTrack(0,true);check(a.isCancelled(),"unexpected head reset cancels animation only");
        byte[] s=new byte[x.length*4+10];for(int k=0;k<x.length;k++){
            s[10+4*k]=(byte)x[k];s[11+4*k]=(byte)(x[k]>>8);s[12+4*k]=s[10+4*k];s[13+4*k]=s[11+4*k];
        }
        MoriTurn st=new MoriTurn(24000,2);
        st.acceptBytes(s,10,4000);st.acceptBytes(s,4010,x.length*4-4000);st.present(8800,true);
        st.sampleAt(System.nanoTime(),u);check(u[0]==mark,"stereo little-endian PCM, offset and partial writes");
        st.acceptBytes(s,10,3);check(st.isCancelled(),"unaligned write disables only this visual tap");
        long base=System.nanoTime()-2000000000L;float max=0,jaw=0,tail=0;
        try(PrintWriter out=new PrintWriter(args[1],"UTF-8")){
            out.println("[");
            for(int i=0;i<=60;i++){
                r.present(i*400,true);float[] p=face.pose(base+i*16666666L,SPEAKING,r,false,1);
                if(i==0||i==30||i==59){if(i>0)out.println(",");pose(out,p);}
                max=Math.max(max,p[16]);jaw=Math.max(jaw,p[25]);tail=p[16];
            }
            System.out.println("probe gap="+max+" jaw="+jaw+" tail="+tail);
            check(max>=4&&max<=22.31f&&jaw>1&&jaw<=9.41f,"B4 gap and jaw have separate safe ranges");
            check(tail==0,"release to rest after silence");
            r.present(10000,true);float[] p=face.pose(base+1100000000L,LISTENING,r,false,1);
            check(p[16]==0&&p[25]==0,"no speaking mouth in listening mode");
            r.cancel();r.present(9100,true);p=face.pose(base+1120000000L,SPEAKING,r,false,1);
            check(p[16]==0&&p[25]==0,"interruption and late callback");
            out.println("]");
        }
        MoriTurn l=new MoriTurn(24000,1);
        for(int i=0;i<75;i++)l.acceptShorts(x,0,x.length);
        l.present(8900,true);l.sampleAt(System.nanoTime(),u);check(u[0]==0,"overwritten feature cannot animate old reply");
        l.present(74*24000+8800,true);l.sampleAt(System.nanoTime(),u);check(u[0]>0,"75s stream bounded queue");
        boolean ok=true;for(int i=0;i<800;i++){float[] p=face.pose(base+1200000000L+i*33333333L,IDLE,null,false,1);
            for(float v:p)ok&=Float.isFinite(v);ok&=p[16]==0&&p[25]==0;}
        check(ok,"idle through two loops, no prerecorded lip flapping");
        MoriTapGate g=new MoriTapGate(12,500);g.begin(0,0,50,true);
        check(!g.finish(0,0,100),"single release ignored");
        g.begin(0,0,140,true);g.second();check(g.finish(0,0,185)&&!g.finish(0,0,187),"exactly one second-up activation after platform pairing");
        g.begin(0,0,605,true);g.second();g.move(25,0,627,1);check(!g.finish(0,0,648),"second drag cannot toggle");
        g.begin(0,0,700,true);g.second();g.cancel();check(!g.finish(0,0,755),"gesture cancelled");
        g.begin(0,0,850,true);g.second();check(!g.finish(0,0,1360),"long press");
        g.begin(0,0,1520,true);g.second();g.move(0,1,1530,2);check(!g.finish(0,0,1590),"multi-pointer");
        g.begin(0,0,1750,false);g.second();check(!g.finish(0,0,1820),"editing state");
        System.out.println("PASS "+tests);
    }
}
