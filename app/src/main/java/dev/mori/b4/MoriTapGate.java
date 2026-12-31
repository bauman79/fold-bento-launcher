package dev.mori.b4;

/** Android GestureDetector supplies the pair. Commit only if the SECOND touch also ends as a tap. */
final class MoriTapGate {
    private final long radiusSquared, maxPress;
    private float x,y;
    private long down, last=-100000;
    private boolean valid, paired;
    MoriTapGate(int slop,int longPressMs){radiusSquared=(long)slop*slop;maxPress=longPressMs;}
    void begin(float px,float py,long time,boolean allowed){
        x=px;y=py;down=time;valid=allowed;paired=false;
    }
    void second(){paired=valid;}
    void cancel(){valid=paired=false;}
    void move(float px,float py,long time,int pointers){
        float dx=px-x,dy=py-y;
        if(pointers!=1||dx*dx+dy*dy>radiusSquared||time-down>=maxPress)cancel();
    }
    boolean finish(float px,float py,long time){
        move(px,py,time,1);boolean push=paired&&valid&&time>=down&&time-last>=350;
        cancel();if(push)last=time;return push;
    }
}
