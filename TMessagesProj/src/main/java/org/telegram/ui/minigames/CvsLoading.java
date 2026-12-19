package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Visible only while a local decode or catalogue transfer is pending. */
final class CvsLoading extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final CvsCampaign.Resource resource;
    CvsLoading(Context c,CvsCampaign side){
        super(c);setBackgroundColor(0xff14191e);setClickable(true);
        resource=side.resource();
    }
    @Override protected void onDraw(Canvas c){
        float density=getResources().getDisplayMetrics().density;
        float phase=(android.os.SystemClock.uptimeMillis()%1200)/1200f;
        int save=c.save();
        c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(density,density);
        if(resource==CvsCampaign.Resource.WIFI)CvsWifiArt.signal(c,p,0,0,40,phase,1);
        else{
            c.rotate(72*phase);
            CvsResourceArt.glowStar(c,p,path,0,0,17+2*(float)Math.sin(phase*Math.PI*2),1);
        }
        c.restoreToCount(save);
        if(isShown())postInvalidateOnAnimation();
    }
}
