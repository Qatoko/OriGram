package org.telegram.ui.minigames;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Vector insignia for existing upgrades; the actual upgrade data remains unchanged. */
final class FvsUpgradeArt extends View {
    private final CvsUpgrade upgrade;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    FvsUpgradeArt(Context c,CvsUpgrade u){super(c);upgrade=u;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    private void lines(Canvas c,float... xy){q.rewind();q.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)q.lineTo(xy[i],xy[i+1]);c.drawPath(q,p);}
    @Override protected void onDraw(Canvas c){
        float s=Math.min(getWidth(),getHeight())/64f;if(s<=0)return;
        int n=c.save();c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(s,s);
        int tint=FvsUi.accent(upgrade.campaign);
        p.setStyle(Paint.Style.FILL);p.setColor(FvsUi.mix(FvsUi.BG,tint,.18f));FvsUi.outline(q,-29,-29,29,29,9);c.drawPath(q,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.3f);p.setColor(FvsUi.mix(FvsUi.BG,tint,.65f));c.drawPath(q,p);
        p.setStrokeWidth(2.5f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(tint);
        switch(upgrade){
            case RESERVE:
                c.drawRoundRect(-13,-14,13,16,3,3,p);lines(c,-6,-18,6,-18);lines(c,-7,4,0,4,0,-6,7,-6);break;
            case RELOAD:
                c.drawArc(-15,-15,15,15,-65,285,false,p);lines(c,13,-17,15,-5,4,-5);break;
            case ARMOR:case SHIELD:
                lines(c,-14,-13,0,-18,14,-13,12,5,0,18,-12,5,-14,-13);
                if(upgrade==CvsUpgrade.SHIELD)lines(c,-6,0,-1,6,8,-6);else lines(c,-8,-8,0,-12,8,-8,6,4,0,10,-6,4,-8,-8);break;
            case THROTTLE:
                c.drawArc(-16,-11,16,21,180,180,false,p);lines(c,0,5,10,-7);c.drawCircle(0,5,2,p);break;
            case BOOST:case SURGE:
                lines(c,3,-19,-12,2,-2,2,-6,19,14,-5,3,-5,3,-19);break;
            case FREEZE:
                for(int i=0;i<3;i++){int v=c.save();c.rotate(i*60);lines(c,0,-17,0,17);lines(c,-5,-11,0,-6,5,-11);lines(c,-5,11,0,6,5,11);c.restoreToCount(v);}break;
            case BANDWIDTH:
                for(int i=1;i<=3;i++){float r=i*6;c.drawArc(-r,7-r,r,7+r,225,90,false,p);}c.drawCircle(0,7,1.3f,p);break;
            case SILENCE:
                lines(c,-14,-5,-8,-5,2,-14,2,14,-8,5,-14,5,-14,-5);lines(c,7,-6,17,6);lines(c,17,-6,7,6);break;
        }
        p.setStyle(Paint.Style.FILL);c.restoreToCount(n);
    }
}
