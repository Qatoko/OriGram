package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Framed ink illustration on a paper page. The logical scene bounds are
 * fixed for every clip so switching animation never zooms or moves the actor. */
final class FvsBookIllustration {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path window=new Path(),corners=new Path();
    private final RectF inside=new RectF();
    private float inset,radius;
    float x,ground,scale;
    private void color(int color){p.setColor(color);p.setStyle(Paint.Style.FILL);}
    private void outline(Canvas c,float l,float t,float r,float b,float rad,int color,float width){
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);
        c.drawRoundRect(l,t,r,b,rad,rad,p);p.setStyle(Paint.Style.FILL);
    }
    int begin(Canvas c,float w,float h,FvsUnit unit,FvsUnit.Role role,boolean paper){
        if(w<12||h<12){scale=0;return -1;}
        float u=Math.min(w,h);
        inset=Math.max(2,Math.min(7,u*.035f));radius=Math.max(2,inset*.72f);
        float edge=inset*.65f;
        inside.set(inset,inset,w-inset,h-inset);
        color(paper?0xffd5bf98:0xff9a8265);
        c.drawRoundRect(edge,edge,w-edge,h-edge,radius+edge,radius+edge,p);
        color(paper?0xffead9b5:0xffdac7a4);
        c.drawRoundRect(inside,radius,radius,p);
        float contentW=inside.width()-inset*2,contentH=inside.height()-inset*2;
        boolean bear=unit==FvsUnit.GLUTTON,plukh=unit==FvsUnit.SPAMMER;
        // Allow both flying attack objects and detached pieces in the composition.
        float logicalW=bear?260:plukh?254:264;
        float logicalH=bear?181:plukh?(role==FvsUnit.Role.DEFENSE?155:134):176;
        float offset=bear&&role==FvsUnit.Role.DEFENSE?27:plukh?12:0;
        if(role==FvsUnit.Role.ATTACK)offset=-offset;
        scale=Math.max(0,Math.min(contentW/logicalW,contentH/logicalH));
        x=inside.centerX()-offset*scale;
        ground=inside.centerY()+logicalH*scale*.5f-23*scale;
        int n=c.save();
        window.rewind();window.addRoundRect(inside,radius,radius,Path.Direction.CW);
        c.clipPath(window);
        color(0x16916d45);c.drawRect(inside.left,ground,inside.right,inside.bottom,p);
        p.setColor(0x54876548);p.setStrokeWidth(Math.max(.7f,scale*.9f));
        c.drawLine(inside.left+inset,ground,inside.right-inset,ground,p);
        return n;
    }
    void end(Canvas c,int saved){
        if(saved<0)return;
        c.restoreToCount(saved);
        outline(c,inside.left,inside.top,inside.right,inside.bottom,radius,0xffa78b63,Math.max(.7f,inset*.18f));
        float a=inset*.70f,b=inset*1.7f,l=inside.left+a,r=inside.right-a,t=inside.top+a,bot=inside.bottom-a;
        corners.rewind();
        corners.moveTo(l,t+b);corners.lineTo(l,t);corners.lineTo(l+b,t);
        corners.moveTo(r-b,t);corners.lineTo(r,t);corners.lineTo(r,t+b);
        corners.moveTo(l,bot-b);corners.lineTo(l,bot);corners.lineTo(l+b,bot);
        corners.moveTo(r-b,bot);corners.lineTo(r,bot);corners.lineTo(r,bot-b);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(.8f,inset*.18f));p.setColor(0xff98794f);
        c.drawPath(corners,p);p.setStyle(Paint.Style.FILL);
    }
}
