package org.telegram.ui.minigames;

/** Visible, cosmetic damage thresholds. Never changes combat statistics. */
final class CvsDamageArt {
    static final float ARM_FLIGHT=.85f;
    private CvsDamageArt() {}
    static int nextSide(int previous){return previous<0?1:-1;}
    static float fall(float age){return CvsSkeleton.ease(age/.72f);}
    static float bodyOpacity(float age){return 1-CvsSkeleton.ease((age-.48f)/.52f);}
    static float partOpacity(float age){return 1-CvsSkeleton.ease((age-.70f)/.30f);}
    static float partY(float t){return -19*4*t*(1-t)+32*CvsSkeleton.ease(t);}
    static int stage(float hp,float max) {
        if(max<=0)return 0;
        if(hp<=max*.25f)return 3;
        if(hp<=max*.50f)return 2;
        if(hp<=max*.75f)return 1;
        return 0;
    }
}
