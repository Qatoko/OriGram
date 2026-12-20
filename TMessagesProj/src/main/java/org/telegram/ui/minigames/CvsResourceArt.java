package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Visible resource lifetime, stable collection centre and reusable star path. */
final class CvsResourceArt {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    static boolean contains(CvsBoardGeometry board,CvsBattleModel.Star star,float x,float y) {
        return CvsStarMotion.contains(board,star,x,y);
    }
    private void color(int c){paint.setColor(c);paint.setStyle(Paint.Style.FILL);}
    static void glowStar(Canvas c,Paint p,Path path,float x,float y,float radius,float opacity){FvsStarArt.glowStar(c,p,path,x,y,radius,opacity);}
    static void spinningStar(Canvas c,Paint p,Path path,float x,float y,float radius,float opacity,float age){FvsStarArt.spinningStar(c,p,path,x,y,radius,opacity,age);}
    static void starPath(Path path,float x,float y,float radius){FvsStarArt.starPath(path,x,y,radius);}
    private void canvasTrail(Canvas c,float x,float y) {
        c.drawRoundRect(x-1.5f,y-26,x+1.5f,y-18,2,2,paint);
    }
    void drawStar(Canvas c,CvsBoardGeometry board,CvsBattleModel.Star resource){
        float x=CvsStarMotion.x(board,resource),y=CvsStarMotion.y(board,resource);
        int save=c.save();
        c.scale(board.starScale(),board.starScale(),x,y);
        boolean landed=CvsStarMotion.landed(resource);
        float entry=.82f+.18f*CvsSkeleton.ease(resource.age/.25f);
        float bob=landed?2f*(float)Math.sin(resource.age*4):0;
        if(!landed) {
            color(0x55f8d77f);
            canvasTrail(c,x,y);
        }
        float urgency=resource.banked?0:CvsSkeleton.clamp01((resource.age-10)/3);
        // A gentle pulse replaces the circular expiration indicator.
        float pulse=.5f+.5f*(float)Math.cos(resource.age*9);
        float opacity=1-urgency*(.18f+.36f*pulse);
        spinningStar(c,paint,path,x,y+bob,15f*entry*(1+.07f*pulse),opacity,resource.age);
        c.restoreToCount(save);
    }
}
