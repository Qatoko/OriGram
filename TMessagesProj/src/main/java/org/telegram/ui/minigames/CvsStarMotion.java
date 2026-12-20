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
    // One whole turn during the descent; decelerate into an upright landing.
    static float rotation(CvsBattleModel.Star s) {
        if(landed(s))return 0;
        float t=CvsSkeleton.clamp01(s.age/duration(s.row));
        return 360f*(1-(1-t)*(1-t));
    }
    private static float bankFlight(CvsBattleModel.Star s){float t=CvsSkeleton.clamp01(s.age/.55f);return 1-(1-t)*(1-t);}
    static float x(CvsBoardGeometry board,CvsBattleModel.Star s) { if(s.banked){float f=bankFlight(s);return board.x(CvsSkeleton.lerp(11.15f,s.x,f),CvsSkeleton.lerp(2.5f,s.row,f));}return board.x(s.x,s.row); }
    static float y(CvsBoardGeometry board,CvsBattleModel.Star s) {
        if(s.banked){float f=bankFlight(s);return board.y(CvsSkeleton.lerp(11.15f,s.x,f),CvsSkeleton.lerp(2.5f,s.row,f))-10*board.starScale()-18*(float)Math.sin(Math.PI*f);}
        float ground=board.y(s.x,s.row)-10*board.starScale();
        if(landed(s)) return ground;
        float t=CvsSkeleton.clamp01(s.age/duration(s.row));
        // Almost linear drift, gently easing out over the last part.
        float progress=t<.8f?t: .8f+.2f*(1-(1-(t-.8f)/.2f)*(1-(t-.8f)/.2f));
        return CvsSkeleton.lerp(board.skyY(),ground,progress);
    }
    static boolean contains(CvsBoardGeometry board,CvsBattleModel.Star s,float x,float y) {
        return intersects(board,s,x,y,x,y);
    }
    /** Swept circular hitbox: a fast finger cannot skip a star between samples. */
    static boolean intersects(CvsBoardGeometry board,CvsBattleModel.Star s,float ax,float ay,float bx,float by) {
        if(!s.active)return false;
        float cx=x(board,s),cy=y(board,s),vx=bx-ax,vy=by-ay;
        float len=vx*vx+vy*vy;
        float t=len>0?CvsSkeleton.clamp01(((cx-ax)*vx+(cy-ay)*vy)/len):0;
        float dx=ax+t*vx-cx,dy=ay+t*vy-cy;
        float radius=39*board.starScale();return dx*dx+dy*dy<=radius*radius;
    }
}
