package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small original vector glyphs for the paper catalog. */
final class FvsBookGlyph extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private final FvsBookProfile.Feature feature;
    private final boolean health;
    private final int tint;
    FvsBookGlyph(Context c,boolean health,int tint){
        super(c);this.health=health;this.tint=tint;feature=null;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    FvsBookGlyph(Context c,FvsBookProfile.Feature feature,int tint){
        super(c);this.feature=feature;this.tint=tint;health=false;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void line(Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
    private void polygon(Canvas c,float... xy){
        q.rewind();q.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)q.lineTo(xy[i],xy[i+1]);
        q.close();c.drawPath(q,p);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float size=Math.min(getWidth(),getHeight())*.86f;if(size<=0)return;
        int n=c.save();c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(size/24,size/24);
        p.setColor(tint);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        if(feature==null){
            if(health){
                q.rewind();q.moveTo(0,9);q.cubicTo(-18,-1,-9,-14,0,-6);
                q.cubicTo(9,-14,18,-1,0,9);q.close();
                p.setStyle(Paint.Style.FILL);c.drawPath(q,p);
            }else{
                polygon(c,-8,8,2,-2,7,-9,10,-10,9,-7,2,2,-8,8);
                line(c,-7,1,-1,7);line(c,-9,9,-7,7);
            }
        }else switch(feature){
            case DECOY:
                c.drawCircle(0,0,8,p);c.drawCircle(0,0,3,p);
                line(c,0,-11,0,-8);line(c,-11,0,-8,0);line(c,8,0,11,0);line(c,0,8,0,11);break;
            case SPLASH:
                c.drawCircle(-5,0,4,p);c.drawCircle(5,-5,2.7f,p);c.drawCircle(6,5,3.2f,p);break;
            case LEECH:
                q.rewind();q.moveTo(0,-10);q.cubicTo(-3,-3,-9,0,-7,5);q.cubicTo(-5,12,8,12,8,3);
                q.cubicTo(7,-2,3,-7,0,-10);q.close();c.drawPath(q,p);line(c,-3,3,3,3);line(c,0,0,0,6);break;
            case STARS:
                q.rewind();for(int i=0;i<10;i++){double a=i*Math.PI/5-Math.PI/2;float r=i%2==0?10:4.5f;
                    float x=(float)Math.cos(a)*r,y=(float)Math.sin(a)*r;if(i==0)q.moveTo(x,y);else q.lineTo(x,y);}
                q.close();c.drawPath(q,p);break;
            case WIFI:
                for(int i=0;i<3;i++){float r=4+i*3.5f;c.drawArc(-r,-r+4,r,r+4,225,90,false,p);}
                p.setStyle(Paint.Style.FILL);c.drawCircle(0,5,1.8f,p);break;
            case WHEEL:
                c.drawCircle(0,0,9,p);c.drawCircle(0,0,4,p);
                for(int i=0;i<6;i++){double a=i*Math.PI/3;line(c,(float)Math.cos(a)*5,(float)Math.sin(a)*5,(float)Math.cos(a)*8,(float)Math.sin(a)*8);}break;
            case CRUSH:
                c.drawRoundRect(-9,-7,9,2,2,2,p);c.drawCircle(-5,5,3,p);c.drawCircle(5,5,3,p);
                line(c,-10,10,10,10);break;
            case BLAST:
                polygon(c,0,-11,3,-5,9,-8,7,-1,11,3,4,4,4,10,-2,6,-8,10,-7,2,-11,-2,-4,-4);break;
            case MUTE:
                polygon(c,-9,-3,-5,-3,1,-8,1,8,-5,3,-9,3);line(c,5,-4,10,4);line(c,10,-4,5,4);break;
            case SLOW:
                c.drawCircle(0,0,9,p);line(c,0,0,0,-6);line(c,0,0,5,3);break;
            case MARK:
                polygon(c,-10,0,0,-8,10,0,0,8);c.drawCircle(0,0,3,p);break;
            case COVER:
                polygon(c,-9,-7,0,-10,9,-7,7,3,0,10,-7,3);line(c,0,-6,0,6);break;
            case REPAIR:
                p.setStyle(Paint.Style.FILL);c.drawRoundRect(-3,-9,3,9,1,1,p);c.drawRoundRect(-9,-3,9,3,1,1,p);break;
        }
        p.setStyle(Paint.Style.FILL);c.restoreToCount(n);
    }
}
