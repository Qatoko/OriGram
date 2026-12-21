package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared flat vector symbols for permanent currencies. */
final class FvsCurrencyArt {
    private FvsCurrencyArt(){}
    static void draw(Canvas c,Paint p,Path q,FvsCurrency currency,float x,float y,float radius,float opacity){
        int saved=c.save();c.translate(x,y);c.scale(radius/12,radius/12);
        p.setColor(currency.tint);p.setAlpha(Math.round(255*Math.max(0,Math.min(1,opacity))));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.6f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        if(currency==FvsCurrency.KEYS){
            c.rotate(-38);c.drawCircle(-6,0,4.2f,p);
            q.rewind();q.moveTo(-1.5f,0);q.lineTo(10,0);q.lineTo(10,5);q.moveTo(5,0);q.lineTo(5,3.8f);c.drawPath(q,p);
        }else{
            q.rewind();q.moveTo(-11,0);q.quadTo(0,-13,11,0);q.quadTo(0,13,-11,0);q.close();c.drawPath(q,p);
            p.setStyle(Paint.Style.FILL);c.drawCircle(0,0,3.4f,p);
        }
        p.setStyle(Paint.Style.FILL);p.setAlpha(255);c.restoreToCount(saved);
    }
    static void seed(Canvas c,Paint p,Path q,float x,float y,float radius,float opacity){
        int saved=c.save();c.translate(x,y);c.scale(radius/12,radius/12);
        p.setColor(0xffb8d993);p.setAlpha(Math.round(255*Math.max(0,Math.min(1,opacity))));
        p.setStyle(Paint.Style.FILL);
        q.rewind();q.moveTo(-8,8);q.cubicTo(-14,-3,-3,-11,10,-10);
        q.cubicTo(12,2,4,12,-8,8);q.close();c.drawPath(q,p);
        p.setColor(0xff658953);p.setAlpha(Math.round(255*Math.max(0,Math.min(1,opacity))));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);
        q.rewind();q.moveTo(-7,7);q.quadTo(0,2,7,-6);c.drawPath(q,p);
        p.setStyle(Paint.Style.FILL);p.setAlpha(255);c.restoreToCount(saved);
    }
}
