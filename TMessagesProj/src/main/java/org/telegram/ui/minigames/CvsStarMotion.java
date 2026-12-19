package org.telegram.ui.minigames;

/** Falling stars are collected at their displayed position, not their destination.
 * A landed star retains the existing bobbing art and total 13s lifetime. */
final class CvsStarMotion {
    private CvsStarMotion() {}
    static final float SKY_START_Y=-24f;
    static float duration(float row) {
        return 1.25f + 1.10f*CvsSkeleton.clamp01(row/CvsBoardGeometry.ROWS);
    }
    static boolean landed(CvsBattleModel.Star s) { return !s.sky || s.age>=duration(s.row); }
    static float x(CvsBoardGeometry board,CvsBattleModel.Star s) { return board.x(s.x,s.row); }
    static float y(CvsBoardGeometry board,CvsBattleModel.Star s) {
        float ground=board.y(s.row)-10;
        if(landed(s)) return ground;
        float t=CvsSkeleton.clamp01(s.age/duration(s.row));
        // Almost linear drift, gently easing out over the last part.
        float progress=t<.8f?t: .8f+.2f*(1-(1-(t-.8f)/.2f)*(1-(t-.8f)/.2f));
        return CvsSkeleton.lerp(SKY_START_Y,ground,progress);
    }
    static boolean contains(CvsBoardGeometry board,CvsBattleModel.Star s,float x,float y) {
        if(!s.active) return false;
        float dx=x-x(board,s),dy=y-y(board,s);
        return dx*dx+dy*dy<=32*32;
    }
}
