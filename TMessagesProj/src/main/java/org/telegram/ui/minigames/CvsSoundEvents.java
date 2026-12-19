package org.telegram.ui.minigames;

/** One bit per cue, no queue or allocations. Many simultaneous hits coalesce.
 * Draining consumes the whole batch; skipped sounds never replay next frame. */
final class CvsSoundEvents {
    private static final CvsSoundCue[] CUES=CvsSoundCue.values();
    private long pending;
    private final float[] positions=new float[CUES.length];
    private final int[] counts=new int[CUES.length];
    private final float[] strengths=new float[CUES.length];
    void emit(CvsSoundCue cue){emit(cue,0);}
    void emit(CvsSoundCue cue,float pan){emit(cue,pan,.5f);}
    void impact(CvsSoundCue cue,float pan,float damage){
        emit(cue,pan,CvsImpactAudio.strength(damage));
    }
    private void emit(CvsSoundCue cue,float pan,float strength){
        if(cue==null)return;
        long bit=bit(cue);int i=cue.ordinal();
        if((pending&bit)==0){positions[i]=0;counts[i]=0;strengths[i]=0;}
        strengths[i]=Math.max(strengths[i],strength);
        positions[i]+=clampPan(pan);counts[i]++;
        pending|=bit;
    }
    // Read synchronously after drain, before the next simulation step.
    float pan(CvsSoundCue cue){
        int i=cue.ordinal();
        return counts[i]==0?0:clampPan(positions[i]/counts[i]);
    }
    int count(CvsSoundCue cue){return counts[cue.ordinal()];}
    float strength(CvsSoundCue cue){return counts[cue.ordinal()]==0?.5f:strengths[cue.ordinal()];}
    static float clampPan(float pan){return Float.isFinite(pan)?Math.max(-1,Math.min(1,pan)):0;}
    static float lanePan(float row){return clampPan(2*row/CvsBoardGeometry.ROWS-1);}
    static float boardPan(float col,float row){
        float depth=Math.max(0,Math.min(1,1-col/CvsBoardGeometry.COLS));
        return lanePan(row)*(.66f+.26f*depth);
    }
    static float left(float pan){return 1-.72f*Math.max(0,clampPan(pan));}
    static float right(float pan){return 1-.72f*Math.max(0,-clampPan(pan));}
    long drain() { long value=pending;pending=0;return value; }
    static long bit(CvsSoundCue cue) { return 1L << cue.ordinal(); }
    static CvsSoundCue highest(long mask) { return highest(mask,0); }
    static CvsSoundCue highest(long mask,int start) {
        CvsSoundCue best=null;
        for(int i=0;i<CUES.length;i++) {
            CvsSoundCue cue=CUES[(start+i)%CUES.length];
            if((mask&bit(cue))!=0 && (best==null || CvsMixDynamics.priority(cue)>CvsMixDynamics.priority(best))) best=cue;
        }
        return best;
    }
}
