package dev.mori.b4;
import java.nio.file.*;
import java.util.*;
import static dev.mori.b4.MoriMotion.Mode.*;

/** v4.1.0 additions to MotionChecks. JVM only, synthetic sound, nothing is played or saved. */
public final class AvatarChecks {
    static int tests;
    static void check(boolean v,String s){if(!v)throw new AssertionError(s);System.out.println("OK  "+s);tests++;}
    static final int BIN=240;
    static MoriViseme syl(float open,float round,float wide,boolean close){return new MoriViseme(open,round,wide,close,false,false,1,false,true,0);}

    /** Each syllable: 160 ms of voiced noise, with a weak 50 ms onset when its lips close. */
    static short[] speech(List<MoriViseme> units,boolean dips){
        short[] x=new short[(20+units.size()*16+30)*BIN];int n=29,a=0;
        for(int u=0;u<units.size();u++)for(int b=0;b<16;b++){
            float amp=units.get(u).closeStart&&dips&&b<5?.10f:b<2&&dips?.55f:1;
            for(int i=0;i<BIN;i++){n=n*1664525+1013904223;a=(a*7+(n>>16))/8;x[(20+u*16+b)*BIN+i]=(short)(a*amp);}
        }
        return x;
    }
    static MoriTurn turn(List<MoriViseme> units,short[] x,boolean text){
        MoriTurn t=new MoriTurn(24000,1);if(text)t.appendText(units);
        for(int i=0;i<x.length;i+=480)t.acceptShorts(x,i,Math.min(480,x.length-i));
        t.endOfWrites();return t;
    }
    /** Poses at 100 Hz, so index = 10 ms audio bin. */
    static float[][] play(byte[] d,MoriTurn t,int bins,MoriActor actor,boolean reduce){
        MoriMotion m=new MoriMotion(d,actor);float[][] out=new float[bins][];long ns=System.nanoTime()-1000000000L*60;
        for(int i=0;i<bins;i++){t.present(i*BIN+1,true);out[i]=m.pose(ns+=10000000L,SPEAKING,t,reduce,1).clone();}
        return out;
    }
    static float min(float[][] p,int c,int a,int b){float v=99;for(int i=a;i<b;i++)v=Math.min(v,p[i][c]);return v;}
    static float max(float[][] p,int c,int a,int b){float v=-99;for(int i=a;i<b;i++)v=Math.max(v,p[i][c]);return v;}

    public static void main(String[] args)throws Exception{
        byte[] d=Files.readAllBytes(Paths.get(args[0]));
        MoriViseme a=syl(1,0,.1f,false),ma=syl(1,0,.1f,true),u=syl(.4f,1,0,false),i=syl(.34f,0,.92f,false);

        List<MoriViseme> mama=Arrays.asList(a,ma,a,ma,a,ma);short[] x=speech(mama,true);
        float[][] p=play(d,turn(mama,x,true),x.length/BIN,null,false),q=play(d,turn(mama,x,false),x.length/BIN,null,false);
        float worst=0,open=99,plain=99;
        for(int k=1;k<6;k+=2){
            int b=20+k*16;worst=Math.max(worst,min(p,16,b-4,b+8));plain=Math.min(plain,min(q,16,b-4,b+8));
            open=Math.min(open,max(p,16,b+6,b+16));
        }
        System.out.println("probe closure gap="+worst+" (audio only "+plain+") vowel gap="+open);
        check(worst<.3f,"lips meet on every lip consonant");
        check(open>5,"mouth reopens for the following vowel");
        int longest=0,run=0;for(float[] f:p){run=f[16]<.5f&&f[21]>.5f?run+1:0;longest=Math.max(longest,run);}
        check(longest>=2&&longest<=10,"closure is short ("+longest*10+" ms)");

        float[][] s=play(d,turn(mama,speech(mama,false),true),x.length/BIN,null,false);
        check(min(s,16,40,20+6*16-4)>2,"no closure where the sound never weakens");

        List<MoriViseme> uu=Arrays.asList(u,u,u,u),ii=Arrays.asList(i,i,i,i);x=speech(uu,true);
        float[][] r=play(d,turn(uu,x,true),x.length/BIN,null,false),w=play(d,turn(ii,x,true),x.length/BIN,null,false);
        check(r[60][18]>.7f&&w[60][18]<.1f,"U is rounded, I is not");
        check(w[60][17]>1.5f&&r[60][17]<-2,"I is spread, U is narrow");

        // Text shorter than the sound: fall back to the audio mouth, not a frozen shape.
        short[] big=speech(Arrays.asList(a,a,a,a,a,a,a,a,a,a,a,a,a,a,a,a),true);
        float[][] e=play(d,turn(null,big,false),big.length/BIN,null,false),f=play(d,turn(null,big,false),big.length/BIN,null,false);
        MoriTurn some=turn(Arrays.asList(u,u),big,true);f=play(d,some,big.length/BIN,null,false);
        check(Math.abs(e[220][16]-f[220][16])<.01f&&Math.abs(e[220][18]-f[220][18])<.01f,"audio-only mouth returns when text runs out");

        // Gestures
        boolean back=true,range=true;
        for(MoriGesture g:MoriGesture.values()){
            float[] z=new float[MoriGesture.COUNT];g.add(.0005f,1,z);g.add(.9995f,1,z);
            for(float v:z)back&=Math.abs(v)<.06f;
            MoriActor actor=new MoriActor(new Random(3));actor.setAutoGesture(false);actor.setIdlePlay(false);actor.setRichness(1.4f);
            MoriMotion m=new MoriMotion(d,actor);long ns=1;
            actor.express(MoriEmotion.LAUGH,g,1);
            for(int k=0;k<600;k++){
                float[] v=m.pose(ns+=16000000L,IDLE,null,false,1);
                for(float c:v)range&=c==c&&Math.abs(c)<=22.4f;
                range&=v[0]>=-.2f&&v[0]<=.2f&&v[19]>=0&&v[19]<=1&&(v[15]<=1||v[15]>=2&&v[15]<=3||v[15]>=4&&v[15]<=5)&&(v[11]>=0&&v[11]<=1||v[11]>=2&&v[11]<=3);
            }
            back&=m.pose(ns+=16000000L,IDLE,null,false,1)[16]==0;
        }
        check(back,"every gesture starts and ends at the base pose");
        check(range,"all channels stay in range at maximum richness");

        MoriActor turner=new MoriActor(new Random(3));turner.setAutoGesture(false);turner.setIdlePlay(false);
        MoriMotion head=new MoriMotion(d,turner);long now=1;float far=0,front=0,hands=0;
        turner.express(MoriEmotion.NEUTRAL,MoriGesture.TILT_CURIOUS,1);
        for(int k=0;k<40;k++){head.pose(now+=16000000L,IDLE,null,false,1);far=Math.max(far,head.turned()[2]);}
        for(int k=0;k<25;k++)head.pose(now+=16000000L,SPEAKING,null,false,1);
        for(int k=0;k<3;k++)front=Math.max(front,Math.abs(head.turned()[k]));
        check(far>.6f&&front<.03f,"a turned head faces front within 0.4 s once she speaks");
        for(int k=0;k<200;k++)head.pose(now+=16000000L,IDLE,null,false,1);
        turner.express(MoriEmotion.HAPPY,MoriGesture.WAVE,1);
        for(int k=0;k<200;k++){head.pose(now+=16000000L,IDLE,null,false,1);hands=Math.max(hands,head.turned()[3]);}
        boolean away=head.turned()[3]==0&&head.turned()[4]==0;
        turner.express(MoriEmotion.HAPPY,MoriGesture.WAVE,1);float again=0;
        for(int k=0;k<200;k++){head.pose(now+=16000000L,IDLE,null,false,1);again=Math.max(again,head.turned()[3]);}
        check(hands>.99f&&away&&again==0,"one greeting, one wave, and the hand leaves the picture");

        MoriActor merry=new MoriActor(new Random(3));merry.setAutoGesture(false);merry.setIdlePlay(false);merry.setRichness(1.4f);
        MoriMotion lively=new MoriMotion(d,merry);long at=1;merry.express(MoriEmotion.LAUGH,MoriGesture.GIGGLE,1);
        float lid=1,gap=0;float[] v1=null;for(int k=0;k<60;k++){v1=lively.pose(at+=16000000L,IDLE,null,false,1);gap=Math.max(gap,v1[16]);if(k>25)lid=Math.min(lid,v1[11]);}
        check(lid<.01f&&gap==0&&v1[15]>2.95f,"a laugh shows the laughing portrait with relaxed upper lids");
        merry.express(MoriEmotion.LAUGH,MoriGesture.GIGGLE,1);float cover=0;
        for(int k=0;k<60;k++){float[] v=lively.pose(at+=16000000L,SPEAKING,null,false,1);if(k>10)cover=Math.max(cover,v[15]);}
        check(cover<=1,"the laughing portrait never covers lip sync");
        for(int k=0;k<40;k++)v1=lively.pose(at+=16000000L,LISTENING,null,false,1);
        check(v1[15]>2.9f,"she laughs once the joke has been told");
        MoriActor kind=new MoriActor(new Random(3));kind.setAutoGesture(false);kind.setIdlePlay(false);MoriMotion care=new MoriMotion(d,kind);at=1;
        kind.express(MoriEmotion.EMPATHY,MoriGesture.NONE,1);boolean smooth=true;float prev=4;
        for(int k=0;k<90;k++){v1=care.pose(at+=16000000L,IDLE,null,false,1);smooth&=v1[15]>=prev-1e-4f&&v1[15]-prev<(k==0?.13f:.08f);prev=v1[15];}
        check(smooth&&v1[15]>4.6f&&v1[15]<=4.86f,"empathy eases into the worried face and never at full strength");
        for(int k=0;k<1100;k++)v1=care.pose(at+=16000000L,IDLE,null,false,1);
        check(v1[15]<1,"the worried face goes away by itself");
        kind.express(MoriEmotion.LAUGH,MoriGesture.NONE,1);boolean fast=false;
        for(int k=0;k<12;k++){care.pose(at+=16000000L,IDLE,null,false,1);fast|=kind.isMoving();}
        check(fast,"a changing face is drawn at full frame rate");
        MoriActor awe=new MoriActor(new Random(3));awe.setRichness(1.4f);awe.express(MoriEmotion.SURPRISED,MoriGesture.BIG_EYES,1);
        MoriMotion start=new MoriMotion(d,awe);at=1;float wide=0;for(int k=0;k<120;k++)wide=Math.max(wide,start.pose(at+=16000000L,IDLE,null,false,1)[14]);
        check(wide<=.5f,"surprise widens the eyes only moderately");

        MoriActor calm=new MoriActor(new Random(3));MoriMotion still=new MoriMotion(d,calm);long ns=1;float moved=0;
        calm.express(MoriEmotion.NEUTRAL,MoriGesture.HEAD_SHAKE,1);
        for(int k=0;k<4000;k++){float[] v=still.pose(ns+=16000000L,k<2000?IDLE:LISTENING,null,true,1);
            moved=Math.max(moved,Math.max(Math.abs(v[0]),Math.max(Math.abs(v[2]),Math.abs(v[6]))));}
        check(moved==0,"reduced motion: no gestures at all");

        // Yawn: a tall, narrow mouth with the teeth covered, eyes shut at the top and open at both ends.
        MoriActor sleepy=new MoriActor(new Random(3));MoriMotion ym=new MoriMotion(d,sleepy);long yn=1;
        for(int k=0;k<120;k++)ym.pose(yn+=16000000L,IDLE,null,false,1);
        sleepy.express(MoriEmotion.NEUTRAL,MoriGesture.YAWN,1);float yGap=0,purse=0,wideMouth=0,shut=0,late=0;
        for(int k=0;k<236;k++){float[] v=ym.pose(yn+=16000000L,IDLE,null,false,1);yGap=Math.max(yGap,v[16]);
            if(v[16]>7){purse=Math.max(purse,v[18]);wideMouth=Math.max(wideMouth,v[17]);shut=Math.max(shut,v[11]);}
            if(k>222)late=Math.max(late,v[16]);}
        check(yGap>8&&purse>.4f&&wideMouth<1f&&shut>.8f&&late<1f,"yawn is round, covered and closes again");

        // Night: lids rest only slightly lower and never stay half closed, even at the richest setting.
        for(boolean told:new boolean[]{false,true}){
            MoriActor dark=new MoriActor(new Random(5));dark.setNight(true);dark.setRichness(1.4f);dark.setIdlePlay(false);dark.setAutoGesture(false);
            MoriMotion dm=new MoriMotion(d,dark);long dn=1;int half=0,stay=0;float rest=1;
            for(int k=0;k<3000;k++){if(told&&k%300==0)dark.express(MoriEmotion.SLEEPY,MoriGesture.NONE,1);
                float l=dm.pose(dn+=16000000L,IDLE,null,false,1)[11];if(k>200)rest=Math.min(rest,l);
                stay=l>.30f&&l<.85f?stay+1:0;half=Math.max(half,stay);}
            check(half<8&&rest>.05f&&rest<(told?.29f:.16f),told?"a sleepy face keeps its eyes open enough":"at night the lids rest only slightly lower");
        }

        // Speaking: the actor must not touch lip channels.
        MoriActor loud=new MoriActor(new Random(3));loud.express(MoriEmotion.LAUGH,MoriGesture.YAWN,1);
        float[][] h=play(d,turn(mama,speech(mama,true),true),100,loud,false);boolean lips=true;
        for(int k=0;k<100;k++)for(int c:new int[]{17,18})lips&=Math.abs(h[k][c]-p[k][c])<1e-4f;
        for(int k=24;k<100;k++)lips&=Math.abs(h[k][16]-p[k][16])<1e-4f;
        check(lips,"lip sync keeps priority over emotion and gesture");

        MoriActor ear=new MoriActor(new Random(3));MoriMotion lis=new MoriMotion(d,ear),ref=new MoriMotion(d);ns=1;float nod=0;
        for(int k=0;k<220;k++){ear.setMicLevel(k>30&&k<120?.3f:.01f);ns+=16000000L;
            nod=Math.max(nod,lis.pose(ns,LISTENING,null,false,1)[1]-ref.pose(ns,LISTENING,null,false,1)[1]);}
        check(nod>.03f,"nods when the user pauses");

        long t0=System.nanoTime();MoriMotion perf=new MoriMotion(d,new MoriActor());MoriTurn pt=turn(mama,x,true);ns=1;
        for(int k=0;k<200000;k++)perf.pose(ns+=16000000L,SPEAKING,pt,false,1);
        double us=(System.nanoTime()-t0)/200000./1000;System.out.printf("probe pose=%.2f us%n",us);
        check(us<200,"pose cost far below 1 ms");
        System.out.println("PASS "+tests);
    }
}
