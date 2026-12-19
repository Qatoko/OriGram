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
    static float starX(CvsBoardGeometry board,CvsBattleModel.Star star) { return board.x(star.x,star.row); }
    static float starY(CvsBoardGeometry board,CvsBattleModel.Star star) { return board.y(star.row)-10; }
    static boolean contains(CvsBoardGeometry board,CvsBattleModel.Star star,float x,float y) {
        float dx=x-starX(board,star),dy=y-starY(board,star);
        return dx*dx+dy*dy<=29*29;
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
    void drawStar(Canvas c,CvsBoardGeometry board,CvsBattleModel.Star resource){
        float x=starX(board,resource),y=starY(board,resource);
        float entry=.82f+.18f*CvsSkeleton.ease(resource.age/.25f);
        float bob=2f*(float)Math.sin(resource.age*4);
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
    }
}
