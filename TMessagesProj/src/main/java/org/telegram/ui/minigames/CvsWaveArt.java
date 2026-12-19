package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Quiet, continuous wave rail in the HUD; no labels or touch targets. */
final class CvsWaveArt extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final CvsLevel level;
    private float shown=-1;
    CvsWaveArt(Context context,CvsLevel level){
        super(context);this.level=level;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void update(){
        float value=level.hudProgress();
        if(value!=shown){shown=value;invalidate();}
    }
    @Override protected void onDraw(Canvas c){
        float d=getResources().getDisplayMetrics().density;
        float left=6*d,right=getWidth()-6*d,y=getHeight()*.5f;
        if(right<=left)return;
        float h=6*d,top=y-h*.5f,bottom=y+h*.5f;
        int count=level.hudSegments();
        float fraction=CvsSkeleton.clamp01(level.hudProgress()/count);
        p.setColor(0xff3a4b50);
        c.drawRoundRect(left,top,right,bottom,h*.5f,h*.5f,p);
        float edge=right-(right-left)*fraction;
        if(fraction>0){
            p.setColor(0xff80cbb2);
            int save=c.save();
            c.clipRect(edge,top,right,bottom);
            c.drawRoundRect(left,top,right,bottom,h*.5f,h*.5f,p);
            c.restoreToCount(save);
        }
        // Small stationary ticks separate the waves without numbers or words.
        for(int i=1;i<count;i++){
            float x=right-(right-left)*i/count;
            p.setColor(x>=edge?0xff294943:0xff708383);
            c.drawRoundRect(x-.65f*d,top+d,x+.65f*d,bottom-d,.65f*d,.65f*d,p);
        }
    }
}
