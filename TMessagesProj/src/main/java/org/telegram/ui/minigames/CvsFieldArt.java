package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Shared emergency sweeper art used on the vertical field. */
final class CvsFieldArt {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private void color(int c) { paint.setColor(c); paint.setStyle(Paint.Style.FILL); }
    private void rect(Canvas c,int tint,float l,float t,float r,float b,float radius) {
        color(tint); c.drawRoundRect(l,t,r,b,radius,radius,paint);
    }
    void drawSweep(Canvas c,float x,float y,float scale,boolean active,float time) {
        int save=c.save();c.translate(x,y);c.scale(scale,scale);
        color(0x66000000);c.drawOval(-29,-5,29,8,paint);
        if(active) for(int i=0;i<3;i++) {
            float offset=(time*90+i*14)%42;
            rect(c,0x88e99e8e,-33-offset,-16+i*7,-20-offset,-13+i*7,2);
        }
        rect(c,0xff202d32,-27,-25,26,2,7);
        rect(c,active?0xffbd766f:0xff526d68,-24,-23,23,-2,5);
        rect(c,active?0xfff0b2a1:0xffa6c1b2,-22,-20,20,-16,2);
        rect(c,0xff25343a,-17,-15,14,-4,4);
        rect(c,0xff26343a,-24,-4,-12,5,3);rect(c,0xff26343a,11,-4,23,5,3);
        rect(c,active?0xffffd6be:0xffb7d5c7,17,-15,24,-10,2);
        color(0xffe6ede8);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);
        c.drawCircle(-2,-10,5,paint);c.drawLine(-6,-14,2,-6,paint);
        paint.setStyle(Paint.Style.FILL);c.restoreToCount(save);
    }
}
