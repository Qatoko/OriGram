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
        long now=android.os.SystemClock.uptimeMillis();
        float phase=(now%1500)/1500f;
        float scale=Math.min(d*1.35f,Math.min(w/300f,h/204f));if(scale<=0)return;
        int n=c.save();c.translate(w*.5f,h*.5f);c.scale(scale,scale);
        p.setStyle(Paint.Style.FILL);p.setColor(FvsUi.mix(FvsUi.BG,tint,.08f));
        c.drawCircle(0,-29,51,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.25f));c.drawCircle(0,-29,58,p);
        p.setStyle(Paint.Style.FILL);
        if(resource==CvsCampaign.Resource.WIFI)CvsWifiArt.signal(c,p,0,-29,37,phase,1);
        else FvsStarArt.spinningStar(c,p,path,0,-29,30,1,(now%4000)/1000f);
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(15);p.setColor(FvsUi.TEXT);
        c.drawText(OriGramSettingsStrings.ogText("fvs_title"),0,52,p);
        p.setTypeface(Typeface.DEFAULT);p.setTextSize(11);p.setColor(FvsUi.MUTED);
        c.drawText(OriGramSettingsStrings.ogText("fvs_loading"),0,72,p);
        for(int k=0;k<3;k++){
            float pulse=.5f+.5f*(float)Math.cos((phase-k/3f)*Math.PI*2);
            p.setColor(FvsUi.mix(FvsUi.PANEL,tint,.2f+.7f*pulse));
            c.drawCircle((k-1)*11,87,2.4f,p);
        }
        c.restoreToCount(n);
        if(isShown()&&isAttachedToWindow()&&hasWindowFocus())postInvalidateOnAnimation();
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)invalidate();}
}
