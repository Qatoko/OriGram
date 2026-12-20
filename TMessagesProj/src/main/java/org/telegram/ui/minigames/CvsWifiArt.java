package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Shared vector Wi-Fi signal; no roster or old price rendering. */
final class CvsWifiArt {
    private static final int MINT=0xff86dcd2;
    private CvsWifiArt(){}
    static void signal(Canvas c,Paint p,float x,float y,float width,float phase,float opacity){
        int save=c.save();
        float s=width/40;
        c.translate(x,y+11*s);c.scale(s,s);
        p.setColor(MINT);p.setAlpha((int)(255*opacity));p.setStyle(Paint.Style.FILL);
        c.drawCircle(0,0,2.7f,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(3.6f);
        for(int i=1;i<=3;i++){
            int r=i*8;
            float wave=phase<0?1:.64f+.36f*(float)Math.cos((phase-i*.17)*Math.PI*2);
            p.setAlpha((int)(255*opacity*wave));
            c.drawArc(-r,-r,r,r,226,88,false,p);
        }
        c.restoreToCount(save);
    }
}
