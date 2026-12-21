package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Hand-drawn, resolution-independent book pictograms. */
final class FvsBookIcon extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private final FvsBookEntry.Symbol symbol;
    FvsBookIcon(Context c,FvsBookEntry.Symbol symbol,int color){
        super(c);this.symbol=symbol;p.setColor(color);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void poly(Canvas c,float... xy){
        q.rewind();q.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)q.lineTo(xy[i],xy[i+1]);
        c.drawPath(q,p);
    }
    @Override protected void onDraw(Canvas c){
        float s=Math.min(getWidth(),getHeight())/26f;if(s<=0)return;
        int n=c.save();c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(s,s);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        switch(symbol){
            case HP:
                q.rewind();q.moveTo(0,9);q.cubicTo(-18,-2,-8,-14,0,-6);
                q.cubicTo(8,-14,18,-2,0,9);q.close();p.setStyle(Paint.Style.FILL);c.drawPath(q,p);break;
            case DAMAGE:
                poly(c,-9,9,6,-6,9,-10,10,-3,-5,9,-9,9);
                c.drawLine(-9,2,-2,9,p);break;
            case DISTANCE: c.drawLine(-9,0,9,0,p);poly(c,-5,-4,-9,0,-5,4);poly(c,5,-4,9,0,5,4);break;
            case FLIGHT:poly(c,0,8,-10,-3,-10,-9,0,-2,10,-9,10,-3,0,8);break;
            case LURE: c.drawCircle(0,0,8,p);c.drawCircle(0,0,3,p);c.drawLine(-12,0,-6,0,p);c.drawLine(6,0,12,0,p);break;
            case SPLASH:poly(c,-10,7,0,-7,10,7);c.drawCircle(0,-7,2,p);c.drawCircle(-10,7,2,p);c.drawCircle(10,7,2,p);break;
            case HEAL:case REPAIR:
                c.drawLine(-8,0,8,0,p);c.drawLine(0,-8,0,8,p);
                if(symbol==FvsBookEntry.Symbol.REPAIR)c.drawCircle(0,0,11,p);
                else c.drawArc(-11,-11,11,11,35,275,false,p);
                break;
            case PRODUCE:
                for(int i=0;i<10;i++){double a=i*Math.PI/5-Math.PI/2;float r=i%2==0?11:4.7f;
                    if(i==0){q.rewind();q.moveTo(0,-11);}else q.lineTo((float)Math.cos(a)*r,(float)Math.sin(a)*r);}
                q.close();c.drawPath(q,p);break;
            case WIFI:
                c.drawArc(-12,-7,12,17,220,100,false,p);c.drawArc(-8,-3,8,13,220,100,false,p);
                c.drawArc(-4,1,4,9,220,100,false,p);p.setStyle(Paint.Style.FILL);c.drawCircle(0,7,1.8f,p);break;
            case HASTE:
                poly(c,-10,-6,-3,0,-10,6);poly(c,-2,-6,5,0,-2,6);poly(c,6,-6,12,0,6,6);break;
            case WHEEL:c.drawCircle(0,0,10,p);c.drawCircle(0,0,4,p);
                for(int i=0;i<6;i++){double a=i*Math.PI/3;c.drawLine((float)Math.cos(a)*4,(float)Math.sin(a)*4,(float)Math.cos(a)*9,(float)Math.sin(a)*9,p);}break;
            case CRUSH:poly(c,-10,-7,10,-7,10,1,-10,1,-10,-7);c.drawCircle(-5,5,3,p);c.drawCircle(5,5,3,p);c.drawLine(-11,11,11,11,p);break;
            case BLAST:
                q.rewind();for(int i=0;i<16;i++){double a=i*Math.PI/8;float r=i%2==0?11:4.8f;float x=(float)Math.cos(a)*r,y=(float)Math.sin(a)*r;
                    if(i==0)q.moveTo(x,y);else q.lineTo(x,y);}q.close();c.drawPath(q,p);break;
            case MUTE: c.drawRoundRect(-3,-10,3,3,3,3,p);c.drawArc(-7,-5,7,8,0,180,false,p);c.drawLine(0,8,0,11,p);c.drawLine(-10,-10,10,10,p);break;
            case SLOW:c.drawCircle(0,0,10,p);poly(c,0,-7,0,0,5,3);break;
            case MARK: c.drawCircle(0,0,7,p);for(int i=0;i<4;i++){double a=i*Math.PI/2;c.drawLine((float)Math.cos(a)*7,(float)Math.sin(a)*7,(float)Math.cos(a)*12,(float)Math.sin(a)*12,p);}break;
            case COVER:poly(c,-9,-9,9,-9,9,1,0,11,-9,1,-9,-9);poly(c,-4,0,-1,3,5,-4);break;
        }
        c.restoreToCount(n);
    }
}
