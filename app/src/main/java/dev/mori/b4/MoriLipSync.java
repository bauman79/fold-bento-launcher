package dev.mori.b4;

import java.util.ArrayList;
import java.util.List;
import static java.lang.Math.*;

/**
 * Aligns Korean mouth-shape units to the real audio, one 10 ms bin at a time.
 * Runs on the PCM producer (inside MoriTurn), a little ahead of playback.
 *
 * There is no per-syllable timing in the cloud transcript, so this is an estimate: syllables
 * advance only while sound is present, snap to energy onsets and resynchronise at pauses.
 * A lip closure is drawn only where the sound really dips. When text runs out the weight is 0
 * and the renderer falls back to the audio-only mouth.
 */
final class MoriLipSync {
    /** Writes one shape bin: open, round, wide, close (0..1) and weight (0..1). */
    interface Sink { void shape(long bin,float open,float round,float wide,float close,float weight); }

    static final int LOOK=8;              // bins of delay used to find dips around a boundary
    private static final int H=64;        // level history, power of two
    private static final float VOICED=.07f;
    private final Sink sink;
    private final List<MoriViseme> units=new ArrayList<>();
    private final float[] level=new float[H];
    private long[] anchorBin=new long[0];
    private int[] anchorUnit=new int[0];
    private int anchor,cursor=-1,silence;
    private long bin=-1,start;
    private float rate=16.5f,progress;    // bins per unit of weight
    private boolean fixedRate,sounded;
    private float phraseBins,phraseWeight;

    MoriLipSync(Sink sink){this.sink=sink;}

    void append(List<MoriViseme> more){units.addAll(more);}
    /** Known speaking rate (the whole file is available before playback). */
    void setRate(float binsPerUnit){rate=max(7f,min(34f,binsPerUnit));fixedRate=true;}
    /** Ascending TTS range marks: at bins[i] the voice starts units[i]. */
    void setAnchors(long[] bins,int[] unit){anchorBin=bins;anchorUnit=unit;anchor=0;}

    private float at(long b){return b<0||b>bin||b<=bin-H?0:level[(int)b&(H-1)];}

    void accept(long index,float energy){
        bin=index;level[(int)index&(H-1)]=energy;
        long b=index-LOOK;
        if(b>=0)step(b);
    }
    /** Flush the delayed tail after the last audio bin. */
    void finish(){for(int i=0;i<LOOK;i++)accept(bin+1,0);}

    private void step(long b){
        boolean loud=at(b)>VOICED;
        if(anchor<anchorBin.length&&b>=anchorBin[anchor]){
            while(anchor+1<anchorBin.length&&b>=anchorBin[anchor+1])anchor++;
            int target=anchorUnit[anchor++];
            if(target>=0&&target<units.size()&&target!=cursor){enter(target,b);silence=loud?0:silence+1;return;}
        }
        if(!loud){
            silence++;
            if(silence==16&&sounded)resync();
            // Short stops belong to the syllable; long silence does not advance the text.
            if(silence<=8&&cursor>=0){progress++;phraseBins++;}
            return;
        }
        boolean fresh=silence>=16||!sounded;
        silence=0;sounded=true;
        if(cursor<0||fresh){
            int next=nextSpoken(cursor<0?0:cursor);
            // After a resync the cursor already points at the pause before the next phrase.
            if(next<units.size())enter(next,b);
            return;
        }
        if(cursor>=units.size()){
            // The transcript can arrive slightly after the sound it describes.
            return;
        }
        progress++;phraseBins++;
        float due=rate*max(.5f,units.get(cursor).weight);
        boolean onset=at(b+2)-at(b-3)>.20f&&at(b-1)<=at(b+3);
        boolean go=progress>=due*1.28f||(onset&&progress>=due*.62f);
        if(!go&&progress>=due)go=!onsetSoon(b,(int)(due*.28f));
        if(go){
            int next=cursor+1;
            // Written pause without an audible one: simply read on.
            next=nextSpoken(next);
            if(next<units.size())enter(next,b);
            else {closeTail(b);cursor=units.size();}
        }
    }
    private boolean onsetSoon(long b,int within){
        for(int i=1;i<=min(within,LOOK-3);i++)if(at(b+i+2)-at(b+i-3)>.20f)return true;
        return false;
    }
    private int nextSpoken(int i){while(i<units.size()&&units.get(i).pause)i++;return i;}

    /** 160 ms of silence: move to the nearest written pause and correct the estimated rate. */
    private void resync(){
        if(cursor<0)return;
        int best=-1,dist=5;
        for(int i=max(0,cursor-3);i<min(units.size(),cursor+5);i++){
            if(!units.get(i).pause)continue;
            int d=i>=cursor?i-cursor-1:cursor-i;
            if(abs(d)<dist){dist=abs(d);best=i;}
        }
        if(best>=0){
            if(!fixedRate&&phraseWeight>=4){
                // Weight actually spoken in this phrase, had we been exactly on the pause.
                float w=phraseWeight;
                for(int i=cursor+1;i<best;i++)w+=units.get(i).weight;
                for(int i=best+1;i<=min(cursor,units.size()-1);i++)w-=units.get(i).weight;
                if(w>=3)rate=max(9f,min(28f,rate*.5f+.5f*phraseBins/w));
            }
            cursor=best;
        }else if(cursor<units.size())cursor++;
        phraseBins=phraseWeight=0;
    }

    private void enter(int next,long b){
        MoriViseme prev=cursor>=0&&cursor<units.size()?units.get(cursor):null;
        MoriViseme u=units.get(next);
        cursor=next;progress=0;start=b;phraseWeight+=u.weight;
        float w=u.known?1:0;
        float open=u.open;
        int hold=(int)(rate*max(.6f,u.weight)*1.45f)+10;
        for(int i=-2;i<hold;i++){
            boolean onset=i<3&&u.teeth;
            put(b+i,onset?min(open,.42f):open,u.round,onset?max(.45f*(1-u.round),u.wide):u.wide,0,w);
        }
        boolean end=prev!=null&&!prev.pause&&prev.closeEnd;
        if((u.closeStart&&u.known)||end)close(b,u);
    }
    private void closeTail(long b){
        if(cursor>=0&&cursor<units.size()&&units.get(cursor).closeEnd)close(b,units.get(cursor));
    }
    /** 60 ms closure centred on the real dip; nothing if the sound never weakens here. */
    private void close(long b,MoriViseme u){
        long low=b;float min=9,peak=0;
        for(long i=b-7;i<=b+4;i++)if(at(i)<min){min=at(i);low=i;}
        for(long i=b-14;i<=b+LOOK;i++)peak=max(peak,at(i));
        if(peak<VOICED||min>.62f*peak)return;
        for(long i=low-2;i<=low+3;i++)put(i,u.open,u.round,u.wide,1,1);
    }
    private void put(long b,float o,float r,float w,float c,float weight){if(b>=0)sink.shape(b,o,r,w,c,weight);}
}
