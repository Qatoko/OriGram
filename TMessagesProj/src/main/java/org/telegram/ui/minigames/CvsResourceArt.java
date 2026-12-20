package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Visible resource lifetime, stable collection centre and reusable star path. */
final class CvsResourceArt {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private static final float[] SX=new float[10], SY=new float[10];
    static {
        for(int i=0;i<10;i++) {
            double a=-Math.PI/2+i*Math.PI/5;float r=i%2==0?1f:.46f;
            SX[i]=(float)Math.cos(a)*r;SY[i]=(float)Math.sin(a)*r;
        }
    }
    static boolean contains(CvsBoardGeometry board,CvsBattleModel.Star star,float x,float y) {
        return CvsStarMotion.contains(board,star,x,y);
    }
    private void color(int c){paint.setColor(c);paint.setStyle(Paint.Style.FILL);}
    // A soft halo follows the star contour, without a circular badge or a
    // software blur layer. Also used by the collection flight overlay.
    static void glowStar(Canvas c,Paint paint,Path path,float x,float y,float radius,float opacity){
        starPath(path,x,y,radius);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(radius*.55f);
        paint.setColor(((int)(20*opacity)<<24)|0x00ffd477);
        c.drawPath(path,paint);
        paint.setStrokeWidth(radius*.28f);
        paint.setColor(((int)(48*opacity)<<24)|0x00ffd477);
        c.drawPath(path,paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(((int)(255*opacity)<<24)|0x00ffe09a);
        c.drawPath(path,paint);
    }
    static void spinningStar(Canvas c,Paint p,Path path,float x,float y,float radius,float opacity,float age){
        int saved=c.save();c.rotate((age*90f)%360f,x,y);
        glowStar(c,p,path,x,y,radius,opacity);c.restoreToCount(saved);
    }
    static void starPath(Path path,float x,float y,float radius){
        path.rewind();
        for(int i=0;i<10;i++){
            float px=x+SX[i]*radius,py=y+SY[i]*radius;
            if(i==0)path.moveTo(px,py);else path.lineTo(px,py);
        }
        path.close();
    }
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
