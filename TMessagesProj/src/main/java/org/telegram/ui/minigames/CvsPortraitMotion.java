package org.telegram.ui.minigames;

/** Shared portrait gait. Each foot has a stance half-cycle and a lifted swing.
 * All output is cosmetic and based on simulated distance, not wall-clock time. */
final class CvsPortraitMotion {
    private CvsPortraitMotion(){}
    static float phase(float distancePixels,CvsEnemyMotion profile) {
        float t=distancePixels/profile.cycle;
        return t-(float)Math.floor(t);
    }
    static float lift(float phase,float stance) {
        phase-= (float)Math.floor(phase);
        if(phase<=stance)return 0;
        return (float)Math.sin(Math.PI*(phase-stance)/(1-stance));
    }
    static float travel(float phase,float stance) {
        phase-=(float)Math.floor(phase);
        if(phase<=stance)return CvsSkeleton.lerp(1,-1,phase/stance);
        return CvsSkeleton.lerp(-1,1,CvsSkeleton.ease((phase-stance)/(1-stance)));
    }
    static float shoulder(float phase,float stance) {
        return -travel(phase,stance);
    }
}
