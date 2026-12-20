package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Independent shared vector star, with no legacy board geometry. */
final class FvsStarArt {
    private FvsStarArt(){}
    private static final float[] SX=new float[10], SY=new float[10];
    static {
        for(int i=0;i<10;i++) {
            double a=-Math.PI/2+i*Math.PI/5;float r=i%2==0?1f:.46f;
            SX[i]=(float)Math.cos(a)*r;SY[i]=(float)Math.sin(a)*r;
        }
    }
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
}
