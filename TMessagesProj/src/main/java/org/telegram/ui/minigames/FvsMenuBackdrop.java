package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Sparse moving network artwork behind actual menu content. No input or extra assets. */
final class FvsMenuBackdrop extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private final int tint;
    private long previous;
    private float time;
    FvsMenuBackdrop(Context c,int tint){
        super(c);this.tint=tint;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        long now=android.os.SystemClock.uptimeMillis();
        boolean running=isAttachedToWindow()&&isShown()&&hasWindowFocus();
        if(running){if(previous!=0)time=(time+Math.min(.1f,(now-previous)/1000f))%120;previous=now;}else previous=0;
        if(tint==0){
            c.drawColor(FvsUi.BG);drawSide(c,0,0,w*.5f,h,FvsUi.FREEDOM);drawSide(c,w*.5f,0,w,h,FvsUi.SAFETY);
        }else drawSide(c,0,0,w,h,tint);
        if(running)postInvalidateDelayed(66);
    }
    private void drawSide(Canvas c,float l,float t,float r,float b,int color){
        float w=r-l,h=b-t;int n=c.save();c.clipRect(l,t,r,b);
        p.setStyle(Paint.Style.FILL);p.setColor(FvsUi.mix(FvsUi.BG,color,.055f));c.drawRect(l,t,r,b,p);
        FvsUi.motif(c,p,l,t,r,b,color);
        float u=Math.min(w,h)/100f;
        p.setStrokeWidth(Math.max(.8f,u*.45f));p.setStrokeCap(Paint.Cap.ROUND);
        if(color==FvsUi.FREEDOM){
            for(int i=0;i<5;i++){
                float phase=(time*.10f+i*.21f)%1;
                float x=l+w*(.08f+.84f*phase),y=t+h*(.12f+.17f*i)+(float)Math.sin(phase*6.283f+i)*h*.07f;
                p.setColor(FvsUi.mix(FvsUi.BG,color,.42f));c.drawCircle(x,y,Math.max(1.2f,u*1.1f),p);
                p.setColor(FvsUi.mix(FvsUi.BG,color,.20f));c.drawLine(x-u*5,y,x-u*2,y,p);
            }
        }else{
            for(int i=0;i<5;i++){
                float phase=(time*.09f+i*.19f)%1,x=l+w*(.13f+i*.18f),y=t+h*(.1f+.8f*phase);
                p.setColor(FvsUi.mix(FvsUi.BG,color,.34f));c.drawRect(x-u,y-u,x+u,y+u,p);
                p.setColor(FvsUi.mix(FvsUi.BG,color,.15f));c.drawLine(x,y-u*7,x,y-u*2,p);
            }
        }
        c.restoreToCount(n);
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);previous=0;if(focused)invalidate();}
}
