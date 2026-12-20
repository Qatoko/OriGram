package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import org.telegram.messenger.OriGramSettingsStrings;

/** Indeterminate loading indicator; no simulated percentage or added wait. */
final class CvsLoading extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final CvsCampaign.Resource resource;
    private final int tint;
    CvsLoading(Context c,CvsCampaign side){
        super(c);setBackgroundColor(FvsUi.BG);setClickable(true);
        resource=side.resource();tint=resource==CvsCampaign.Resource.STARS?0xffefd178:0xff89d6d1;
        setContentDescription(OriGramSettingsStrings.ogText("fvs_title"));
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
        float phase=(android.os.SystemClock.uptimeMillis()%1500)/1500f;
        float scale=Math.min(d*1.35f,Math.min(w/300f,h/204f));if(scale<=0)return;
        int n=c.save();c.translate(w*.5f,h*.5f);c.scale(scale,scale);
        p.setStyle(Paint.Style.FILL);p.setColor(FvsUi.mix(FvsUi.BG,tint,.10f));
        FvsUi.outline(path,-140,-94,140,94,15);c.drawPath(path,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(FvsUi.mix(FvsUi.BG,tint,.52f));c.drawPath(path,p);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.38f));c.drawCircle(0,-22,55,p);p.setStyle(Paint.Style.FILL);
        int icon=c.save();c.translate(0,-22);
        if(resource==CvsCampaign.Resource.WIFI)CvsWifiArt.signal(c,p,0,0,58,phase,1);
        else{c.rotate(72*phase);CvsResourceArt.glowStar(c,p,path,0,0,43+3*(float)Math.sin(phase*Math.PI*2),1);}
        c.restoreToCount(icon);
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(13);p.setColor(FvsUi.TEXT);
        c.drawText(OriGramSettingsStrings.ogText("fvs_title"),0,50,p);
        for(int i=0;i<9;i++){
            int active=(int)(phase*9);int distance=(i-active+9)%9;
            p.setColor(FvsUi.mix(FvsUi.BG,tint,distance==0?1:distance==8?.70f:distance==7?.42f:.15f));
            c.drawRoundRect(-86+i*20,72,-70+i*20,76,1,1,p);
        }
        c.restoreToCount(n);
        if(isShown()&&isAttachedToWindow()&&hasWindowFocus())postInvalidateOnAnimation();
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)invalidate();}
}
