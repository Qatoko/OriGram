package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import org.telegram.messenger.OriGramSettingsStrings;

/** The librarian is a physical, accessible hit target beside the shelf. */
final class FvsLibrarian extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String label;
    FvsLibrarian(Context c,Runnable action){
        super(c);label=OriGramSettingsStrings.ogText("fvs_exchange_title");
        setFocusable(true);setContentDescription(OriGramSettingsStrings.ogText("fvs_librarian")+" · "+label);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setOnClickListener(v->action.run());
    }
    private void box(Canvas c,float l,float t,float r,float b,float rad,int color){
        p.setColor(color);c.drawRoundRect(l,t,r,b,rad,rad,p);
    }
    private void oval(Canvas c,float l,float t,float r,float b,int color){
        p.setColor(color);c.drawOval(l,t,r,b,p);
    }
    private void line(Canvas c,float x,float y,float a,float b,float width,int color){
        p.setColor(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,a,b,p);
    }
    @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
    @Override protected void onDraw(Canvas c){
        float s=Math.min(getWidth()/112f,getHeight()/96f);if(s<=0)return;
        int n=c.save();c.translate((getWidth()-112*s)/2,getHeight()-96*s);c.scale(s,s);
        int wood=0xff805d42,ink=0xff493c34;
        oval(c,5,85,107,96,0x44332b25);
        box(c,31,34,81,73,11,0xff607b70);
        oval(c,33,1,79,47,ink);
        oval(c,37,9,75,47,0xffe6c6a2);
        oval(c,33,1,79,20,0xff635347);
        // Spectacles and a tiny book on the counter.
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setColor(ink);
        c.drawCircle(46,27,6,p);c.drawCircle(66,27,6,p);c.drawLine(52,27,60,27,p);
        p.setStyle(Paint.Style.FILL);line(c,52,36,60,36,1.8f,ink);
        line(c,39,47,24,57,6,0xff607b70);line(c,73,47,90,57,6,0xff607b70);
        box(c,7,59,105,91,5,wood);
        box(c,3,54,109,64,3,0xffb38b61);
        box(c,16,43,32,55,3,0xff779b85);box(c,80,43,96,55,3,0xffbd9b73);
        box(c,44,49,68,55,1,0xffe4d3ad);
        line(c,56,49,56,55,1,ink);
        p.setColor(isSelected()||isPressed()?0xffd9c292:0xffe4d3ad);
        c.drawRoundRect(13,69,99,87,3,3,p);
        p.setColor(ink);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(11);
        float w=p.measureText(label);if(w>80)p.setTextSize(11*80/w);
        c.drawText(label,56,81,p);
        c.restoreToCount(n);
    }
}
