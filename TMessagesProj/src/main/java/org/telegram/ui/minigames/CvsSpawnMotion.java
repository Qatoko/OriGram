package org.telegram.ui.minigames;

/** Cosmetic only: immediate combat eligibility; a hit completes materialization. */
final class CvsSpawnMotion {
    static final float DURATION=.42f;
    private CvsSpawnMotion(){}
    static float reveal(float age,boolean interrupted){
        return interrupted?1:CvsSkeleton.ease(age/DURATION);
    }
    static float glow(float age){
        return 1-CvsSkeleton.ease(age/.65f);
    }
}
