package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Provisional, original vector guide models. No external images or assets. */
final class CvsGuideView extends View {
    private final CvsCampaign side;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    CvsGuideView(Context c,CvsCampaign side){
        super(c);this.side=side;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void rect(Canvas c,int color,float l,float t,float r,float b,float radius){
        p.setColor(color);c.drawRoundRect(l,t,r,b,radius,radius,p);
    }
    private void circle(Canvas c,int color,float x,float y,float radius){
        p.setColor(color);c.drawCircle(x,y,radius,p);
    }
    private void line(Canvas c,int color,float x,float y,float x2,float y2,float width){
        p.setColor(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);
    }
    private void poly(Canvas c,int color,float... points){
        path.rewind();path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        path.close();p.setColor(color);c.drawPath(path,p);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float scale=Math.min(getWidth()/116f,getHeight()/112f);
        if(scale<=0)return;
        int save=c.save();c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(scale,scale);
        p.setStyle(Paint.Style.FILL);
        final int ink=0xff202a32,skin=0xffedc4a4,light=0xfff0eee3;
        p.setColor(0xff26373b);c.drawOval(-33,47,33,53,p);
        if(side==CvsCampaign.CHATS){
            // Improvised pilot jacket, dishevelled hair, battery and oversized goggles.
            rect(c,ink,-17,18,-2,49,5);rect(c,ink,2,18,17,49,5);
            rect(c,0xff4b6269,-20,42,-1,50,4);rect(c,0xff4b6269,1,42,20,50,4);
            line(c,ink,-18,0,-29,26,13);line(c,0xff557d79,18,1,28,21,12);
            circle(c,skin,-29,28,6);circle(c,skin,29,23,6);
            rect(c,ink,-22,-9,22,32,8);rect(c,0xff538a7d,-19,-6,19,29,6);
            poly(c,light,-12,-6,0,9,12,-6);line(c,ink,0,9,0,28,2);
            rect(c,0xffd5a35b,-16,11,-5,25,2);rect(c,light,-13,9,-8,12,1);
            circle(c,ink,0,-28,23);circle(c,skin,0,-25,19);
            poly(c,0xff393c40,-22,-31,-25,-43,-15,-40,-10,-53,0,-45,10,-53,16,-44,23,-42,22,-31);
            rect(c,ink,-18,-32,-1,-19,5);rect(c,ink,1,-32,18,-19,5);
            rect(c,0xff9ad5cc,-15,-29,-4,-22,3);rect(c,0xff9ad5cc,4,-29,15,-22,3);
            line(c,ink,-1,-25,1,-25,3);line(c,0xff8e6255,-5,-12,6,-13,2);
        }else{
            // Original bureaucratic uniform, badge and clipboard.
            rect(c,0xff46515d,-14,25,-2,48,4);rect(c,0xff46515d,2,25,14,48,4);
            rect(c,ink,-18,43,-1,50,4);rect(c,ink,1,43,18,50,4);
            rect(c,0xff4c424b,-25,-43,25,10,15);
            line(c,ink,-17,3,-27,24,12);line(c,ink,17,3,28,13,12);
            circle(c,skin,-27,26,5);circle(c,skin,28,14,5);
            rect(c,ink,-19,-9,19,20,6);rect(c,0xffaa8070,-16,-6,16,19,5);
            poly(c,0xff555261,-16,17,16,17,21,33,-21,33);
            poly(c,light,-10,-6,0,7,10,-6);poly(c,0xffcbb17c,-2,5,2,5,4,14,0,17,-4,14);
            rect(c,0xffd9ba84,8,2,13,8,1);
            circle(c,skin,0,-25,18);
            poly(c,0xff4c424b,-20,-34,-14,-44,10,-45,21,-34,19,-18,12,-34,4,-28,-5,-34,-13,-23,-20,-17);
            circle(c,0xff4b3b40,-7,-24,2.4f);circle(c,0xff4b3b40,7,-24,2.4f);
            line(c,0xff96635e,-4,-14,4,-14,1.8f);
            rect(c,ink,-22,-46,22,-36,3);rect(c,0xffb39673,-17,-51,17,-39,3);
            circle(c,0xffe6ce93,0,-44,3);
            rect(c,0xff665446,19,5,36,29,3);rect(c,light,21,7,34,26,2);
            for(int i=0;i<3;i++)line(c,0xffa59483,24,12+i*4,31,12+i*4,1);
        }
        c.restoreToCount(save);
    }
}
