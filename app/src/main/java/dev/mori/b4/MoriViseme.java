package dev.mori.b4;

/** One spoken syllable or one written pause. Shape values are 0..1 targets, independent of time. */
public final class MoriViseme {
    /** Relative vowel opening (ㅏ = 1), lip rounding and lip spreading. */
    public final float open,round,wide;
    /** Lips must touch at the start (초성 ㅁ/ㅂ/ㅃ/ㅍ) or at the end (종성 ㅁ/ㅂ/ㅍ). */
    public final boolean closeStart,closeEnd;
    /** Teeth-visible onset (ㅅ/ㅆ/ㅈ/ㅉ/ㅊ). */
    public final boolean teeth;
    /** Relative duration, 1 = ordinary open syllable. */
    public final float weight;
    public final boolean pause;
    /** False when the reading is unknown (Latin words): the mouth stays audio-driven. */
    public final boolean known;
    /** Index of the source character, used to match TTS range callbacks. */
    public final int charIndex;

    public MoriViseme(float open,float round,float wide,boolean closeStart,boolean closeEnd,boolean teeth,
                      float weight,boolean pause,boolean known,int charIndex){
        this.open=open;this.round=round;this.wide=wide;this.closeStart=closeStart;this.closeEnd=closeEnd;
        this.teeth=teeth;this.weight=weight;this.pause=pause;this.known=known;this.charIndex=charIndex;
    }
    static MoriViseme pause(int charIndex){return new MoriViseme(0,0,0,false,false,false,0,true,true,charIndex);}
    static MoriViseme unknown(int charIndex){return new MoriViseme(.6f,0,.2f,false,false,false,1,false,false,charIndex);}
    MoriViseme lengthened(float by){
        return new MoriViseme(open,round,wide,closeStart,closeEnd,teeth,weight*by,pause,known,charIndex);
    }
}
