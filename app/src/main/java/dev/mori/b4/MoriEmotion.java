package dev.mori.b4;

/** Face targets added on top of the base motion. Mouth-opening channels are never touched here. */
public enum MoriEmotion {
    //         smile cheek raise brow  wide  pitch  tilt  gazeX gazeY lid  hold(s)
    NEUTRAL   (0f,   0f,   0f,   0f,   0f,   0f,    0f,    0f,   0f,  0f,  1f),
    HAPPY     (.55f, .50f, .15f, 0f,   0f,   -.010f,.012f, 0f,   0f,  0f,  4f),
    /** While speaking only this soft smile; otherwise MoriActor shows the laughing portrait. */
    LAUGH     (.55f, .50f, .10f, 0f,   0f,   -.015f,.020f, 0f,   0f,  0f,  3f),
    SURPRISED (0f,   0f,   .55f, 0f,   .30f, -.025f,0f,    0f,   0f,  0f,  2f),
    EMPATHY   (.06f, .08f, .36f, .10f, 0f,   .022f, .045f, 0f,   .5f, .08f,5f),
    THINKING  (0f,   0f,   .12f, .42f, 0f,   -.012f,-.030f,4.2f, -2.6f,0f, 4f),
    PLAYFUL   (.45f, .40f, .20f, .45f, .10f, -.006f,-.045f,1.2f, 0f,  0f,  3.5f),
    SHY       (.34f, .58f, .10f, 0f,   0f,   .040f, .035f, -3.2f,2.0f,.03f,3.5f),
    SLEEPY    (0f,   0f,   -.10f,0f,   -.05f,.030f, .025f, 0f,   1.0f,.40f,6f);

    static final int SMILE=0,CHEEK=1,RAISE=2,BROW=3,WIDE=4,PITCH=5,TILT=6,GAZE_X=7,GAZE_Y=8,LID=9,COUNT=10;
    final float[] target;
    final float hold;
    MoriEmotion(float smile,float cheek,float raise,float brow,float wide,float pitch,float tilt,
                float gazeX,float gazeY,float lid,float hold){
        target=new float[]{smile,cheek,raise,brow,wide,pitch,tilt,gazeX,gazeY,lid};this.hold=hold;
    }
}
