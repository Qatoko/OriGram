package org.telegram.ui.minigames;

/** Bounded, allocation-free cue admission using monotonic real time. */
final class CvsSoundGate {
    private final long[] last = new long[CvsSoundCue.values().length];
    private long lastAny;
    CvsSoundGate() { reset(); }
    void reset() {
        java.util.Arrays.fill(last,Long.MIN_VALUE/2);
        lastAny=Long.MIN_VALUE/2;
    }
    boolean allow(CvsSoundCue cue,long now) {
        int i=cue.ordinal();
        if(now-last[i]<cue.minGapMs || (cue!=CvsSoundCue.BOSS&&now-lastAny<24)) return false;
        last[i]=now;lastAny=now;
        return true;
    }
}
