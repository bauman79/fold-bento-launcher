package dev.mori.b4;

import static java.lang.Math.*;

/**
 * Short additive head/face/shoulder curves. Every curve starts and ends at exactly zero,
 * so the avatar always returns to its base motion. The only hand is {@link #WAVE}, from a photograph.
 */
public enum MoriGesture {
    NONE(0f),
    NOD(.62f), DOUBLE_NOD(1.05f), HEAD_SHAKE(1.15f), TILT_CURIOUS(1.9f), SHRUG(1.1f),
    LEAN_IN(1.6f), LEAN_BACK(1.5f), LOOK_AWAY_THINK(1.6f), EYE_ROLL_PLAYFUL(1.2f),
    WINK(.55f), BIG_EYES(1.1f), SIGH(1.6f), GIGGLE(1.3f),
    /** A hello or goodbye with the open hand. */
    WAVE(2.9f),
    /** Idle-only behaviour, never requested by the AI. */
    LOOK_AROUND(4.2f), YAWN(3.8f), STRETCH(2.2f), GLANCE_SMILE(2.8f), LOOK_DOWN(3.6f);

    static final int YAW=0,PITCH=1,TILT=2,X=3,Y=4,BODY=5,LIFT=6,BREATH=7,GAZE_X=8,GAZE_Y=9,
        RAISE=10,BROW=11,WIDE=12,SMILE=13,CHEEK=14,BLINK=15,WINKED=16,GAP=17,JAW=18,PURSE=19,SIDE=20,DOWN=21,LEAN=22,HAND=23,SWING=24,COUNT=25;
    final float seconds;
    MoriGesture(float seconds){this.seconds=seconds;}
    public boolean isIdleOnly(){return ordinal()>=LOOK_AROUND.ordinal();}

    /** 0 -> 1 -> 0 with flat ends. */
    private static float hump(float t,float in,float out){
        return smooth(t/in)*smooth((1-t)/(1-out));
    }
    private static float smooth(float x){x=max(0f,min(1f,x));return x*x*(3-2*x);}
    private static float wave(float t,float turns){return (float)sin(2*PI*turns*t);}

    /** Adds this gesture at normalized time t (0..1) to out. */
    void add(float t,float k,float[] out){
        if(t<=0||t>=1)return;
        float e;
        switch(this){
            case NOD: e=(float)pow(sin(PI*t),2)*k;out[PITCH]+=.085f*e;out[Y]+=3.5f*e;break;
            case DOUBLE_NOD: e=(float)pow(sin(2*PI*t),2)*k*(t<.5f?1:.68f);out[PITCH]+=.080f*e;out[Y]+=3.2f*e;break;
            case HEAD_SHAKE: e=hump(t,.2f,.7f)*k;out[YAW]+=.115f*wave(t,2)*e;out[GAZE_X]-=2f*wave(t,2)*e;break;
            case TILT_CURIOUS: e=hump(t,.28f,.66f)*k;out[TILT]+=.095f*e;out[X]+=4f*e;out[RAISE]+=.28f*e;out[BROW]+=.28f*e;out[LEAN]+=.8f*e;break;
            case SHRUG: e=hump(t,.34f,.55f)*k;out[LIFT]+=15f*e;out[TILT]-=.035f*e;out[RAISE]+=.34f*e;out[Y]+=2f*e;break;
            case LEAN_IN: e=hump(t,.34f,.62f)*k;out[PITCH]+=.045f*e;out[Y]+=6f*e;out[BODY]+=3f*e;out[WIDE]+=.20f*e;break;
            case LEAN_BACK: e=hump(t,.32f,.62f)*k;out[PITCH]-=.060f*e;out[Y]-=5f*e;out[BODY]-=3f*e;out[RAISE]+=.18f*e;break;
            case LOOK_AWAY_THINK: e=hump(t,.24f,.72f)*k;out[YAW]+=.050f*e;out[GAZE_X]+=6f*e;out[GAZE_Y]-=3.2f*e;out[BROW]+=.30f*e;out[SIDE]+=.75f*e;break;
            case EYE_ROLL_PLAYFUL: e=hump(t,.2f,.8f)*k;
                out[GAZE_X]+=7f*(float)-cos(PI*t)*e;out[GAZE_Y]-=4.6f*(float)sin(PI*t)*e;out[TILT]-=.035f*e;out[RAISE]+=.20f*e;break;
            case WINK: e=hump(t,.34f,.62f);out[WINKED]+=e;out[SMILE]+=.25f*e*k;out[TILT]+=.030f*e*k;break;
            case BIG_EYES: e=hump(t,.16f,.62f)*k;out[WIDE]+=.28f*e;out[RAISE]+=.30f*e;out[PITCH]-=.018f*e;break;
            case SIGH: e=hump(t,.35f,.45f)*k;out[BREATH]+=1.1f*e;out[LIFT]+=4f*e;
                e=hump(t,.6f,.8f)*k;out[PITCH]+=.045f*e;out[BLINK]+=.95f*hump(max(0f,min(1f,(t-.48f)/.46f)),.20f,.72f)*k;break;
            case GIGGLE: e=hump(t,.15f,.65f)*k;out[LIFT]+=4.5f*(float)abs(sin(PI*5*t))*e;out[PITCH]+=.022f*wave(t,4)*e;
                break;
            case WAVE: {
                float up=hump(t,.20f,.80f);
                out[HAND]+=up;out[SWING]+=-.035f*up+.095f*wave(t,4.5f)*hump(t,.24f,.78f);
                out[SMILE]+=.45f*hump(t,.16f,.78f)*k;out[CHEEK]+=.30f*up*k;out[TILT]+=.025f*up*k;out[RAISE]+=.15f*up*k;break;
            }
            case LOOK_AROUND: {
                // Right, a short stop, left, a short stop. The eyes leave first and the head follows.
                float r=hump(min(.999f,t/.5f),.36f,.64f)*(t<.5f?1:0)*k,l=t>.46f?hump(min(.999f,(t-.46f)/.54f),.36f,.64f)*k:0;
                float er=hump(min(.999f,t/.46f),.20f,.70f)*(t<.46f?1:0)*k,el=t>.42f?hump(min(.999f,(t-.42f)/.54f),.20f,.70f)*k:0;
                out[YAW]+=.100f*(r-l);out[SIDE]+=r-l;out[GAZE_X]+=5f*(er-el);break;
            }
            case LOOK_DOWN: e=hump(t,.22f,.80f)*k;out[DOWN]+=e;out[PITCH]+=.02f*e;
                // People blink as their eyes travel down to a page and back.
                out[BLINK]+=hump(max(0f,min(1f,(t-.055f)/.11f)),.34f,.60f)+hump(max(0f,min(1f,(t-.845f)/.11f)),.34f,.60f);break;
            case YAWN: {
                // A small, held-back yawn: a slow breath in through a narrow round mouth, eyes shut only at the top.
                // The lids move as fast as a blink: resting half closed shows the white under the iris.
                float in=hump(t,.46f,.60f)*k,top=hump(max(0f,min(1f,(t-.27f)/.44f)),.15f,.83f)*k;
                out[GAP]+=10.5f*in;out[JAW]+=5.5f*in;out[PURSE]+=.52f*in;
                out[BLINK]+=.92f*top;out[PITCH]-=.026f*in;out[BREATH]+=1.1f*in;out[LIFT]+=5f*in;
                out[RAISE]+=.16f*in;out[BROW]+=.16f*top;break;
            }
            case STRETCH: e=hump(t,.4f,.62f)*k;out[LIFT]+=13f*e;out[PITCH]-=.050f*e;out[TILT]+=.05f*wave(t,1)*e;out[BLINK]+=.95f*hump(max(0f,min(1f,(t-.24f)/.50f)),.12f,.86f)*k;break;
            case GLANCE_SMILE: {
                float away=hump(min(.999f,t/.5f),.35f,.7f)*(t<.5f?1:0)*k,back=t>.5f?hump((t-.5f)*2,.3f,.6f)*k:0;
                out[YAW]-=.075f*away;out[SIDE]-=.85f*away;out[GAZE_X]-=7f*away;out[SMILE]+=.50f*back;out[CHEEK]+=.42f*back;out[RAISE]+=.15f*back;break;
            }
            default: break;
        }
    }
}
