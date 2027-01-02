package dev.mori.b4;

import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import static java.lang.Math.*;
import static dev.mori.b4.MoriGesture.*;

/**
 * Emotion, gesture, blink and automatic reactions, added to the 26 channels.
 * {@link #express} and the setters may be called from any thread; apply() is render-thread only.
 * While speaking, lip channels (gap, spread, purse, jaw) always belong to the lip sync.
 */
public final class MoriActor {
    private static final class Cue {
        final MoriEmotion emotion;final MoriGesture gesture;final float power;
        Cue(MoriEmotion e,MoriGesture g,float p){emotion=e;gesture=g;power=p;}
    }
    private final ConcurrentLinkedQueue<Cue> cues=new ConcurrentLinkedQueue<>();
    private final Random random;
    private volatile float richness=1,mic;
    private volatile boolean autoGesture=true,idlePlay=true,night;

    private final float[] face=new float[MoriEmotion.COUNT],g=new float[MoriGesture.COUNT];
    private MoriEmotion emotion=MoriEmotion.NEUTRAL;
    private float emotionPower,emotionLeft;
    private MoriGesture gesture=NONE;
    private float gestureTime,gesturePower,gestureGap;
    private float blinkTime=-1,blinkWait=3,sinceBlink=9;
    private boolean blinkAgain;
    private float saccadeX,saccadeY,eyeX,eyeY,saccadeWait=1;
    private float idleWait=25,voice,quiet,heard,heardQuiet,emphasisWait,regaze=4,noise=.02f;
    private MoriMotion.Mode lastMode=MoriMotion.Mode.IDLE;

    public MoriActor(){this(new Random());}
    MoriActor(Random random){this.random=random;}

    /** 0.55 calm, 1 normal, 1.35 rich. */
    public void setRichness(float value){richness=Float.isNaN(value)?1:max(.3f,min(1.4f,value));}
    public void setAutoGesture(boolean on){autoGesture=on;}
    public void setIdlePlay(boolean on){idlePlay=on;}
    public void setNight(boolean on){night=on;}
    /** Live microphone level 0..1, used only for listening nods. Never stored. */
    public void setMicLevel(float level){mic=Float.isNaN(level)?0:level;}
    public void express(MoriEmotion e,MoriGesture m,float power){
        if(cues.size()>8)cues.poll();
        cues.add(new Cue(e,m==null?NONE:m,Float.isNaN(power)?1:max(.2f,min(1f,power))));
    }
    /** True while a short movement needs full frame rate. */
    boolean isMoving(){return gesture!=NONE||blinkTime>=0||changing||!cues.isEmpty();}

    /** See {@link MoriMotion#turned()}. */
    final float[] turned=new float[5];
    private float free=1,waved=99;
    private float range(float a,float b){return a+(b-a)*random.nextFloat();}
    private float laugh,worry,sinceCue=99;
    /** A whole face is on its way in or out; at the idle frame rate that would look jerky. */
    private boolean changing;
    private float smileBefore;
    private static float damp(float x,float to,float dt,double sec){return (float)(x+(to-x)*(1-exp(-dt/sec)));}
    private void play(MoriGesture m,float power){
        if(m==NONE||gesture!=NONE)return;
        // "Hello" is answered by "hello": one wave is enough for both.
        if(m==WAVE){if(waved<20){m=NOD;power*=.8f;}else waved=0;}
        gesture=m;gestureTime=0;gesturePower=power;
    }
    private void auto(MoriGesture m,float power){
        if(!autoGesture||gestureGap>0||gesture!=NONE)return;
        play(m,power);gestureGap=range(1.8f,3.2f);
    }
    private void blink(){if(blinkTime<0&&sinceBlink>.9f){blinkTime=0;blinkAgain=random.nextFloat()<.14f;}}

    void apply(float[] p,float dt,MoriMotion.Mode mode,float speech,float emphasis,boolean reduce){
        boolean speaking=mode==MoriMotion.Mode.SPEAKING;
        for(Cue c;(c=cues.poll())!=null;){
            if(c.emotion!=null){sinceCue=0;emotion=c.emotion;emotionPower=c.power;emotionLeft=c.emotion.hold*range(.85f,1.2f);}
            // An explicit request replaces an automatic one once it is nearly over; never cut mid-motion.
            if(c.gesture!=NONE&&!reduce)play(c.gesture,.6f+.4f*c.power);
        }
        sinceCue+=dt;waved+=dt;
        // Something funny was just said: laugh once the mouth is free.
        if(lastMode==MoriMotion.Mode.SPEAKING&&!speaking&&emotion==MoriEmotion.LAUGH&&sinceCue<12)emotionLeft=max(emotionLeft,1.8f);
        if(mode!=lastMode){voice=quiet=heard=heardQuiet=0;idleWait=range(20,60);lastMode=mode;}
        emotionLeft-=dt;gestureGap-=dt;emphasisWait-=dt;sinceBlink+=dt;
        if(reduce){gesture=NONE;blinkTime=-1;}
        else react(dt,mode,speech,emphasis);

        // Emotion: quick in, slow out.
        MoriEmotion base=mode==MoriMotion.Mode.THINKING?MoriEmotion.THINKING
            :night&&mode==MoriMotion.Mode.IDLE?MoriEmotion.SLEEPY:MoriEmotion.NEUTRAL;
        boolean held=emotionLeft>0&&emotion!=MoriEmotion.NEUTRAL;
        MoriEmotion now=held?emotion:base;
        float power=(held?emotionPower:base==MoriEmotion.SLEEPY?.6f:.8f)*richness*(reduce?.25f:1);
        for(int i=0;i<face.length;i++)face[i]=damp(face[i],now.target[i]*power*(i==MoriEmotion.LID&&!held?.45f:1),dt,held||base!=MoriEmotion.NEUTRAL?.17:.75);

        for(int i=0;i<g.length;i++)g[i]=0;
        if(gesture!=NONE){
            gestureTime+=dt;float t=gestureTime/gesture.seconds;
            if(t>=1)gesture=NONE;
            else gesture.add(t,gesturePower*min(1.2f,.25f+.75f*richness),g);
        }
        // A talking mouth is measured on the face that looks ahead, so the head comes back before she speaks.
        free=damp(free,speaking||reduce?0:1,dt,speaking?.09:.30);
        turned[0]=max(-1,min(1,g[SIDE]))*free;turned[1]=max(0,min(1,g[DOWN]))*free;turned[2]=max(0,min(1,g[LEAN]))*free;
        turned[3]=max(0,min(1,g[HAND]));turned[4]=g[SWING];
        float mouth=speaking?.38f:1;
        p[0]+=g[YAW];p[1]+=g[PITCH]+face[MoriEmotion.PITCH];p[2]+=g[TILT]+face[MoriEmotion.TILT];
        p[3]+=g[X];p[4]+=g[Y];p[5]+=g[BODY];p[6]+=g[LIFT];p[7]+=g[BREATH];
        p[9]+=g[GAZE_X]+face[MoriEmotion.GAZE_X]+eyeX;p[10]+=g[GAZE_Y]+face[MoriEmotion.GAZE_Y]+eyeY;
        p[12]+=g[RAISE]+face[MoriEmotion.RAISE];p[13]+=g[BROW]+face[MoriEmotion.BROW];
        p[14]+=g[WIDE]+face[MoriEmotion.WIDE];
        p[15]+=g[CHEEK]+face[MoriEmotion.CHEEK];
        // A pursed or closed mouth cannot smile widely without tearing the corners.
        p[19]+=(g[SMILE]+face[MoriEmotion.SMILE])*mouth*(1-.6f*max(p[18],p[21]));
        if(!speaking){
            p[16]+=g[GAP];p[25]+=g[JAW];
            // A rounded yawn: lips draw in and cover the teeth.
            p[18]=max(p[18],g[PURSE]);p[17]-=3.2f*g[PURSE];p[22]*=1-min(1,1.5f*g[PURSE]);
        }
        float laughed=laugh,worried=worry,smiled=smileBefore;
        boolean laughing=!speaking&&!reduce&&p[16]<.5f&&(gesture==GIGGLE||held&&now==MoriEmotion.LAUGH&&power>.35f);
        laugh=damp(laugh,laughing?1:0,dt,laughing?.12:speaking?.030:.20);
        if(laugh<.01f&&!laughing)laugh=0;
        // Worry may stay while speaking: only brows and cheeks show it, the mouth belongs to the lip sync.
        boolean worrying=!reduce&&laugh==0&&held&&now==MoriEmotion.EMPATHY;
        worry=damp(worry,worrying?min(.85f,.85f*power):0,dt,worrying?.24:laugh>0?.05:.45);
        if(worry<.01f&&!worrying)worry=0;
        smileBefore=face[MoriEmotion.SMILE];
        changing=abs(laugh-laughed)+abs(worry-worried)+abs(smileBefore-smiled)>.15f*dt;

        // Eyes never rest half closed: a drowsy lid only lowers a little, anything deeper is a passing movement.
        float lid=max(p[11],max(g[BLINK],min(.28f,face[MoriEmotion.LID])));
        if(blinkTime>=0){
            blinkTime+=dt;
            float t=blinkTime;
            lid=max(lid,t<.075f?t/.075f:t<.105f?1:max(0,1-(t-.105f)/.135f));
            if(t>=.24f){blinkTime=-1;sinceBlink=blinkAgain?1:0;if(blinkAgain){blinkAgain=false;blinkTime=0;}}
        }
        if(p[11]>.5f)sinceBlink=0;
        clamp(p,0,.20f);clamp(p,1,.15f);clamp(p,2,.17f);clamp(p,3,20);clamp(p,4,16);clamp(p,5,13);clamp(p,6,16);
        clamp(p,7,2.2f);clamp(p,9,9);clamp(p,10,5);
        p[12]=max(-.35f,min(1f,p[12]));clamp(p,13,.7f);p[14]=max(-.1f,min(.5f,p[14]));
        p[15]=laugh>0?2+min(1,laugh):worry>0?4+min(1,worry):max(0,min(1f,p[15]));p[19]=max(0,min(1f,p[19]));
        // Channel 15: 0..1 ordinary cheek, 2..3 laughing face, 4..5 worried face.
        // 2..3 means "only one eye closes" (see gaze() in mori.frag); 0..1 stays the ordinary blink.
        p[11]=g[WINKED]>.001f&&lid<.3f?2+min(1,g[WINKED]):min(1,lid);
    }
    private static void clamp(float[] p,int i,float limit){p[i]=max(-limit,min(limit,p[i]));}

    private void react(float dt,MoriMotion.Mode mode,float speech,float emphasis){
        blinkWait-=dt;
        if(blinkWait<=0){if(sinceBlink>1.6f)blink();blinkWait=range(2.4f,5.5f);}
        saccadeWait-=dt;
        if(saccadeWait<=0){
            // Mostly rests on the user; tiny shifts keep the eyes alive.
            boolean rest=random.nextFloat()<.5f;
            saccadeX=rest?0:range(-1.3f,1.3f);saccadeY=rest?0:range(-.6f,.6f);
            saccadeWait=random.nextFloat()<.3f?range(.1f,.3f):range(.6f,2.2f);
        }
        eyeX=damp(eyeX,saccadeX,dt,.022);eyeY=damp(eyeY,saccadeY,dt,.022);
        switch(mode){
            case SPEAKING:
                if(speech>.06f){voice+=dt;quiet=0;
                    if(emphasis>.20f&&emphasisWait<=0&&voice>.5f){
                        if(autoGesture)face[MoriEmotion.RAISE]+=.16f*richness;
                        emphasisWait=range(1.8f,3.6f);
                    }
                }else{
                    float before=quiet;quiet+=dt;
                    if(before<.17f&&quiet>=.17f&&voice>.9f){
                        blink();auto(NOD,.50f);voice=0;
                    }
                }
                break;
            case LISTENING:
                // Rooms and recognizers differ: compare with the recent background level.
                noise=mic<noise?damp(noise,mic,dt,.15):damp(noise,mic,dt,6);
                if(mic>noise*1.7f+.015f){heard+=dt;heardQuiet=0;}
                else{
                    float before=heardQuiet;heardQuiet+=dt;
                    if(before<.28f&&heardQuiet>=.28f){if(heard>.6f)auto(random.nextFloat()<.25f?DOUBLE_NOD:NOD,.55f);heard=0;}
                }
                regaze-=dt;if(regaze<=0){saccadeX=saccadeY=0;saccadeWait=range(.8f,1.6f);regaze=range(3,6);}
                break;
            case THINKING:
                auto(LOOK_AWAY_THINK,.7f);
                break;
            case IDLE:
                idleWait-=dt;
                if(idleWait<=0){
                    idleWait=range(20,60);
                    if(idlePlay){
                        float r=random.nextFloat();
                        play(night?(r<.5f?YAWN:r<.75f?STRETCH:GLANCE_SMILE)
                            :r<.30f?LOOK_AROUND:r<.48f?LOOK_DOWN:r<.56f?YAWN:r<.68f?STRETCH:GLANCE_SMILE,1);
                    }
                }
                break;
            default: break;
        }
    }
}
