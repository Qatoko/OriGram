package org.telegram.ui.minigames;

/** Presentation-only displacement. Never changes the actor's collision position. */
final class FvsSurfaceMotion {
    static final float WIND_DURATION=.32f;
    private FvsSurfaceMotion(){}
    static float windOffset(float direction,float remaining){
        return -direction*CvsSkeleton.ease(remaining/WIND_DURATION);
    }
    static float windTilt(float direction,float remaining){
        float t=CvsSkeleton.clamp01(remaining/WIND_DURATION);
        return direction*9*(float)Math.sin(Math.PI*t);
    }
    static float airFall(float age){
        float t=CvsSkeleton.clamp01(age/.85f);
        return t*t;
    }
    static float iceSink(float age){return CvsSkeleton.ease(age/.64f);}
}
