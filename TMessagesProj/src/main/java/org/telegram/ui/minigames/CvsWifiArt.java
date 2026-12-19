package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.widget.Button;
import org.telegram.messenger.OriGramSettingsStrings;

/** The same signal shape at purchase, production and battle entry. No font glyphs. */
final class CvsWifiArt {
    private static final int MINT=0xff86dcd2;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private String digits="";
    private int shown=-1;
    private float pulse;
    private boolean spending;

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
    static void price(Button button,String name,int cost){
        SpannableString title=new SpannableString(name+"  \uFFFC "+cost);
        int start=name.length()+2;
        Drawable icon=new Drawable(){
            final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas c){
                signal(c,brush,getBounds().exactCenterX(),getBounds().exactCenterY(),getBounds().width(),-1,1);
            }
            @Override public void setAlpha(int value){}
            @Override public void setColorFilter(android.graphics.ColorFilter filter){}
            @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
        };
        int size=Math.round(button.getTextSize()*1.14f);
        icon.setBounds(0,0,size,size);
        title.setSpan(new ImageSpan(icon,ImageSpan.ALIGN_BASELINE),start,start+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        button.setText(title);
        button.setContentDescription(name+" · "+cost+" "+OriGramSettingsStrings.ogText("pvs_wifi"));
    }
    static void portrait(Button button,CvsRoster.Fighter ally){
        if(ally==null||ally.avatar==null||ally.avatar.isRecycled())return;
        android.graphics.drawable.BitmapDrawable icon=new android.graphics.drawable.BitmapDrawable(button.getResources(),ally.avatar);
        int size=Math.round(24*button.getResources().getDisplayMetrics().density);
        icon.setBounds(0,0,size,size);
        button.setCompoundDrawables(null,icon,null,null);
        button.setCompoundDrawablePadding(Math.round(2*button.getResources().getDisplayMetrics().density));
        button.setContentDescription(ally.name+" · "+button.getContentDescription());
    }
    void step(float dt,int balance){
        pulse=Math.max(0,pulse-dt*2.2f);
        if(shown==balance)return;
        spending=balance<shown;
        pulse=shown<0?0:1;
        shown=balance;digits=Integer.toString(balance);
    }
    void draw(Canvas c,float x,float y,float unit){
        int save=c.save();c.translate(x,y);
        float bump=(float)Math.sin(pulse*Math.PI);
        float s=unit*(1+(spending?-.10f:.15f)*bump);
        c.scale(s,s);
        p.setTextSize(15);p.setStyle(Paint.Style.FILL);
        float span=p.measureText(digits)*.5f+14;
        p.setColor(0xec1b262f);c.drawRoundRect(-span-8,-13,span+8,13,13,13,p);
        p.setColor(MINT);c.drawText(digits,28-span,5,p);
        signal(c,p,11-span,0,23,pulse==0?-1:spending?pulse:1-pulse,1);
        c.restoreToCount(save);
    }
}
