package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import org.telegram.messenger.OriGramSettingsStrings;

/** A non-modal, simulation-clock announcement; never delays spawns or intercepts input. */
final class FvsWaveNotice {
    static final float DURATION=2.15f;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private float age=DURATION;
    private String title="",number="";
    private boolean last;
    void show(int wave,int total){
        if(wave<1||total<1)return;
        age=0;last=wave==total;
        title=OriGramSettingsStrings.ogText(last?"fvs_wave_final":"fvs_pilot_wave");
        number=wave+" / "+total;
    }
    void step(float dt){age=Math.min(DURATION,age+dt);}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private static int opacity(int color,float alpha){return ((int)(255*Math.max(0,Math.min(1,alpha)))<<24)|(color&0xffffff);}
    private void label(Canvas c,String s,float y,float size,float width,int color,float alpha){
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(size);
        float measured=p.measureText(s);if(measured>width)p.setTextSize(size*width/measured);
        p.setColor(opacity(color,alpha));c.drawText(s,0,y-(p.ascent()+p.descent())*.5f,p);
    }
    void draw(Canvas c,int w,int h){
        if(age>=DURATION||w<=0||h<=0)return;
        float enter=smooth(age/.24f),leave=smooth((DURATION-age)/.36f),alpha=enter*leave;
        float unit=Math.min(w/440f,h/235f),scale=unit*(.86f+.14f*enter);
        if(scale<=0)return;
        int n=c.save();c.translate(w*.5f,Math.max(26*unit,h*.18f)-6*unit*(1-enter));c.scale(scale,scale);
        int tint=last?0xffefb87a:0xffa4dec6;
        float reveal=58+80*enter;
        p.setStyle(Paint.Style.FILL);p.setColor(opacity(0xff142128,alpha*.94f));c.drawRoundRect(-reveal,-24,reveal,24,12,12,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(opacity(tint,alpha*.62f));c.drawRoundRect(-reveal,-24,reveal,24,12,12,p);
        label(c,title+" · "+number,0,17,Math.max(1,reveal*2-18),tint,alpha);
        c.restoreToCount(n);
    }
}
