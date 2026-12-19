package org.telegram.ui.minigames;

/** One bit per cue, no queue or allocations. Many simultaneous hits coalesce.
 * Draining consumes the whole batch; skipped sounds never replay next frame. */
final class CvsSoundEvents {
    private static final CvsSoundCue[] CUES=CvsSoundCue.values();
    private long pending;
    void emit(CvsSoundCue cue) { pending |= bit(cue); }
    long drain() { long value=pending;pending=0;return value; }
    static long bit(CvsSoundCue cue) { return 1L << cue.ordinal(); }
    static CvsSoundCue highest(long mask) { return highest(mask,0); }
    static CvsSoundCue highest(long mask,int start) {
        CvsSoundCue best=null;
        for(int i=0;i<CUES.length;i++) {
            CvsSoundCue cue=CUES[(start+i)%CUES.length];
            if((mask&bit(cue))!=0 && (best==null || cue.priority>best.priority)) best=cue;
        }
        return best;
    }
}
