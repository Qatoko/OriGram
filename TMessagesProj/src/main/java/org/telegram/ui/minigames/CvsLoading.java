package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Visible only while a local decode or catalogue transfer is pending. */
final class CvsLoading extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    CvsLoading(Context c){
        super(c);setBackgroundColor(0xff14191e);setClickable(true);
        p.setColor(0xff91d6c0);p.setStrokeCap(Paint.Cap.ROUND);
    }
    @Override protected void onDraw(Canvas c){
        float d=getResources().getDisplayMetrics().density;
        c.translate(getWidth()*.5f,getHeight()*.5f+10*d);c.scale(d,d);
        p.setAlpha(255);p.setStyle(Paint.Style.FILL);c.drawCircle(0,0,2.4f,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.2f);
        float phase=(android.os.SystemClock.uptimeMillis()%1200)/1200f;
        for(int i=1;i<=3;i++){
            int r=i*8;
            p.setAlpha((int)(158+92*Math.cos((phase-i*.17)*Math.PI*2)));
            c.drawArc(-r,-r,r,r,226,88,false,p);
        }
        if(isShown())postInvalidateOnAnimation();
    }
}
