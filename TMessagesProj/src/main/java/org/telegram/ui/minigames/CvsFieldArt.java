package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Original flat-color chat corridor. Projection stays shared with hit testing. */
final class CvsFieldArt {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private void color(int c) { paint.setColor(c); paint.setStyle(Paint.Style.FILL); }
    private void rect(Canvas c,int tint,float l,float t,float r,float b,float radius) {
        color(tint); c.drawRoundRect(l,t,r,b,radius,radius,paint);
    }
    private void tile(Canvas c,CvsBoardGeometry g,float l,float t,float r,float b,int tint,float dy) {
        path.rewind();path.moveTo(g.x(l,t),g.y(t)+dy);
        path.lineTo(g.x(r,t),g.y(t)+dy);path.lineTo(g.x(r,b),g.y(b)+dy);
        path.lineTo(g.x(l,b),g.y(b)+dy);path.close();color(tint);c.drawPath(path,paint);
    }
    void draw(Canvas c,CvsBoardGeometry g,int selected,boolean accepted,float age,int mask) {
        color(0xff192328);c.drawRect(0,0,CvsBoardGeometry.DESIGN_WIDTH,CvsBoardGeometry.DESIGN_HEIGHT,paint);
        rect(c,0xff141e24,24,52,976,88,10);
        rect(c,0xff27383d,42,64,200,68,2);rect(c,0xff27383d,800,64,958,68,2);
        for(int i=0;i<5;i++) rect(c,0xff35484d,445+i*24,64,455+i*24,68,2);
        tile(c,g,-.82f,-.12f,9.78f,5.12f,0xff10191d,12);
        tile(c,g,-.82f,-.12f,9.78f,5.12f,0xff34464a,5);
        tile(c,g,-.82f,-.12f,9.78f,5.12f,0xff1a292e,0);
        tile(c,g,-.04f,-.04f,9.04f,5.04f,0xff132327,0);
        for(int r=0;r<CvsBoardGeometry.ROWS;r++) {
            if((mask&(1<<r))==0) {
                tile(c,g,0,r,9,r+1,0xff1a292e,0);
                continue;
            }
            for(int col=0;col<CvsBoardGeometry.COLS;col++) {
                int fill=((r+col)&1)==0?0xff304b48:0xff2a423f;
                tile(c,g,col+.022f,r+.034f,col+.978f,r+.966f,fill,0);
                tile(c,g,col+.075f,r+.065f,col+.925f,r+.105f,0xff3b5550,0);
                tile(c,g,col+.085f,r+.82f,col+.17f,r+.87f,0xff48615b,0);
                if(selected==r*CvsBoardGeometry.COLS+col && age<.42f) {
                    int opacity=(int)(150*(1-CvsSkeleton.ease(age/.42f)));
                    int tint=accepted?0x008bc4aa:0x00e79b8a;
                    tile(c,g,col+.025f,r+.035f,col+.975f,r+.965f,(opacity<<24)|tint,0);
                }
            }
            float depth=r+.65f;
            float left=g.x(-.55f,depth),right=g.x(9.43f,depth),y=g.y(depth);
            rect(c,0xff131e23,left-29,y-10,left+29,y+11,6);
            rect(c,0xff47645c,left-21,y+5,left+21,y+8,1);
            rect(c,0xff202c32,right-17,y-13,right+17,y+8,5);
            rect(c,0xffa87b76,right-10,y-8,right+10,y-5,1);
            rect(c,0xff815c5d,right-6,y-2,right+6,y+1,1);
        }
        tile(c,g,-.8f,5.04f,9.65f,5.12f,0xff55706c,0);
        for(int i=0;i<6;i++) rect(c,0xff293a3e,365+i*45,400,393+i*45,405,2);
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
