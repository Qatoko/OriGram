package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/** Small, centered icon-and-number label; independent of font emoji glyphs. */
final class CvsHudValue extends View {
    enum Icon { NONE, STAR, CLOCK }
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final float baseSize,density;
    private String value="";
    private Icon icon=Icon.NONE;
    private int tint=0xffffd477;
    private float textSize,iconSize,gap,left;
    CvsHudValue(Context context,int sp){
        super(context);
        density=getResources().getDisplayMetrics().density;
        baseSize=sp*getResources().getDisplayMetrics().scaledDensity;
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        p.setTextAlign(Paint.Align.LEFT);
        setFocusable(false);
    }
    void setValue(String value,Icon icon,int tint){
        if(this.value.equals(value)&&this.icon==icon&&this.tint==tint)return;
        this.value=value;this.icon=icon;this.tint=tint;
        invalidate();
    }
    private void metrics(){
        float w=getWidth(),h=getHeight();
        textSize=Math.max(0,Math.min(baseSize,h*.8f));
        p.setTextSize(textSize);
        iconSize=icon==Icon.NONE?0:textSize*.92f;
        gap=iconSize>0?Math.min(3*density,textSize*.23f):0;
        float total=iconSize+gap+p.measureText(value);
        float fit=total>0?Math.min(1,Math.max(0,w-2*density)/total):1;
        textSize*=fit;iconSize*=fit;gap*=fit;
        p.setTextSize(textSize);
        left=(w-iconSize-gap-p.measureText(value))*.5f;
    }
    float iconCenterX(){metrics();return icon==Icon.NONE?getWidth()*.5f:left+iconSize*.5f;}
    @Override protected void onDraw(Canvas c){
        if(value.isEmpty()||getWidth()<=0||getHeight()<=0)return;
        metrics();
        if(textSize<=0)return;
        float cx=left+iconSize*.5f,cy=getHeight()*.5f;
        p.setColor(tint);p.setStyle(Paint.Style.FILL);
        if(icon==Icon.STAR){
            CvsResourceArt.starPath(path,cx,cy,iconSize*.5f);
            c.drawPath(path,p);
        }else if(icon==Icon.CLOCK){
            p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(.7f*density,iconSize*.095f));
            float r=iconSize*.44f;
            c.drawCircle(cx,cy,r,p);
            c.drawLine(cx,cy,cx,cy-r*.58f,p);
            c.drawLine(cx,cy,cx+r*.48f,cy+r*.22f,p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawText(value,left+iconSize+gap,cy-(p.ascent()+p.descent())*.5f,p);
    }
}
