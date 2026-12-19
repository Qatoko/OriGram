package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Monochrome pictograms; class recognition never depends on accent color. */
final class CvsRoleIcon {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private void line(Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
    private void rect(Canvas c,float l,float t,float r,float b,float radius){c.drawRoundRect(l,t,r,b,radius,radius,p);}
    private void circle(Canvas c,float x,float y,float r){c.drawCircle(x,y,r,p);}
    private void poly(Canvas c,float... xy){path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);c.drawPath(path,p);}
    void draw(Canvas c,CvsBattleModel.Kind kind,int width,int height) {
        draw(c,kind,width,height,0xffe6edf0);
    }
    void draw(Canvas c,CvsBattleModel.Kind kind,int width,int height,int tint) {
        if(width<=0 || height<=0)return;
        int save=c.save();
        float s=Math.min(width,height)/24f;
        c.translate((width-24*s)*.5f,(height-24*s)*.5f);c.scale(s,s);
        p.setColor(tint);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        switch(kind) {
            case MINE:rect(c,3,13,21,19,3);circle(c,12,10,3);line(c,12,2,12,4);line(c,4,5,6,7);line(c,20,5,18,7);break;
            case PIERCER:line(c,3,21,19,5);poly(c,11,5,19,5,19,13);line(c,4,9,10,15);break;
            case MEDIC:circle(c,12,12,10);line(c,7,12,17,12);line(c,12,7,12,17);break;
            case ROUTER:poly(c,4,20,4,14,18,5,13,4);line(c,18,5,17,10);line(c,14,15,20,20);break;
            case WRITER:rect(c,3,4,21,17,3);poly(c,7,17,7,21,12,17);line(c,7,9,17,9);line(c,7,13,14,13);break;
            case BLOGGER:poly(c,12,2,15,9,22,10,17,15,18,22,12,18,6,22,7,15,2,10,9,9,12,2);break;
            case FLOODER:for(int i=0;i<3;i++){float y=4+i*6;rect(c,3+i*2,y,17+i*2,y+5,2);}break;
            case ADMIN:poly(c,12,2,21,6,20,14,17,19,12,22,7,19,4,14,3,6,12,2);poly(c,8,12,11,15,16,9);break;
            case VOICE:rect(c,9,2,15,15,3);c.drawArc(5,5,19,19,0,180,false,p);line(c,12,19,12,22);line(c,8,22,16,22);break;
            case STICKER:rect(c,3,3,21,21,5);circle(c,8,9,1);circle(c,16,9,1);c.drawArc(7,9,17,17,0,180,false,p);poly(c,15,21,15,15,21,15);break;
            case MODERATOR:circle(c,12,12,9);line(c,6,18,18,6);break;
            case REPOSTER:poly(c,4,10,4,6,19,6,16,3);poly(c,19,6,16,9);poly(c,20,14,20,18,5,18,8,15);poly(c,5,18,8,21);break;
            case SILENT:poly(c,3,9,8,9,13,5,13,19,8,15,3,15,3,9);line(c,16,9,21,15);line(c,21,9,16,15);break;
            case ARGUMENT:poly(c,13,2,5,13,11,13,9,22,20,10,13,10,13,2);break;
            case EDITOR:poly(c,4,20,5,14,16,3,21,8,10,19,4,20);line(c,13,6,18,11);break;
            case REACTOR:circle(c,6,12,3);circle(c,18,6,3);circle(c,18,18,3);line(c,9,11,15,7);line(c,9,13,15,17);break;
        }
        c.restoreToCount(save);
    }
}
