package org.telegram.ui.minigames;

/** Visible, cosmetic damage thresholds. Never changes combat statistics. */
final class CvsDamageArt {
    private CvsDamageArt() {}
    static int stage(float hp,float max) {
        if(max<=0)return 0;
        if(hp<=max*.25f)return 3;
        if(hp<=max*.50f)return 2;
        if(hp<=max*.75f)return 1;
        return 0;
    }
}
