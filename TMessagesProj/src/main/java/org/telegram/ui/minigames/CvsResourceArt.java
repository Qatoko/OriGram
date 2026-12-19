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
    private void star(Canvas c,float x,float y,float radius,int tint){
        path.rewind();
        for(int i=0;i<10;i++){
            float px=x+SX[i]*radius,py=y+SY[i]*radius;
            if(i==0)path.moveTo(px,py);else path.lineTo(px,py);
        }
        path.close();color(tint);c.drawPath(path,paint);
    }
    private void canvasTrail(Canvas c,float x,float y) {
        c.drawRoundRect(x-2,y-39,x+2,y-26,2,2,paint);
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
        float urgency=CvsSkeleton.clamp01((resource.age-10)/3);
        color(0xbb172126);c.drawCircle(x,y,23,paint);
        color(0xff756544);c.drawCircle(x,y,21,paint);
        color(0xff302e28);c.drawCircle(x,y,18,paint);
        star(c,x,y+bob,16.5f*entry,0xfff8d77f);
        star(c,x-1,y+bob-1,9.5f*entry,0xffffe7ad);
        if(urgency>0){
            color(0xffec9c78);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.5f);
            c.drawArc(x-23,y-23,x+23,y+23,-90,360*(1-urgency),false,paint);
            paint.setStyle(Paint.Style.FILL);
        }
        c.restoreToCount(save);
    }
}
