package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Small, shape-coded actor statuses and production meters. No state ownership. */
final class FvsActorIndicators {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    void draw(Canvas c,FvsTrial.Actor a,float x,float ground,float scale,boolean producing,boolean wifi){
        if(scale<=0)return;
        if(producing){
            float ratio=CvsSkeleton.clamp01(a.production/FvsCampaignBattle.PRODUCTION_PERIOD);
            float l=x-27*scale,r=x+27*scale,y=ground+5*scale,h=Math.max(1.5f,4*scale);
            p.setStyle(Paint.Style.FILL);p.setColor(0xa51c2b31);c.drawRoundRect(l,y,r,y+h,h*.5f,h*.5f,p);
            if(ratio>0){p.setColor(wifi?0xff89d6d1:0xffefd178);c.drawRoundRect(l,y,l+(r-l)*ratio,y+h,h*.5f,h*.5f,p);}
        }
        int count=(a.muted>0?1:0)+(a.slow>0?1:0)+(a.marked>0?1:0);
        if(count==0)return;
        float radius=10*scale,y=ground-105*scale;
        float xx=x-(count-1)*radius*1.12f;
        if(a.muted>0){mark(c,xx,y,radius,0);xx+=radius*2.24f;}
        if(a.slow>0){mark(c,xx,y,radius,1);xx+=radius*2.24f;}
        if(a.marked>0)mark(c,xx,y,radius,2);
    }
    private void mark(Canvas c,float x,float y,float r,int kind){
        int saved=c.save();c.translate(x,y);c.scale(r/10,r/10);
        int tint=kind==0?0xffe6a4a4:kind==1?0xff99cee2:0xffe6bc8d;
        p.setStyle(Paint.Style.FILL);p.setColor(0xe5212e34);c.drawCircle(0,0,9.5f,p);
        p.setColor(tint);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        if(kind==0){
            c.drawCircle(0,0,4.7f,p);c.drawLine(-4,4,4,-4,p);
        }else if(kind==1){
            q.rewind();q.moveTo(-4,-3);q.lineTo(0,1);q.lineTo(4,-3);c.drawPath(q,p);
            q.rewind();q.moveTo(-4,1);q.lineTo(0,5);q.lineTo(4,1);c.drawPath(q,p);
        }else{
            c.drawCircle(0,0,4.5f,p);
            for(int i=0;i<4;i++){int n=c.save();c.rotate(i*90);c.drawLine(0,-6,0,-3,p);c.restoreToCount(n);}
            p.setStyle(Paint.Style.FILL);c.drawCircle(0,0,1.3f,p);
        }
        p.setStyle(Paint.Style.FILL);c.restoreToCount(saved);
    }
}
