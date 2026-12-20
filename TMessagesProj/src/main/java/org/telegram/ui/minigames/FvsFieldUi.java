package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Placement hints are secondary to the actors; only the aimed target has a strong outline. */
final class FvsFieldUi {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    void cell(Canvas c,float x,float y,float w,float h,int tint,boolean active){
        float hw=w*.43f,hh=h*.38f,r=Math.min(hw,hh)*.22f;
        p.setStyle(Paint.Style.FILL);p.setColor(((active?0x38:0x12)<<24)|(tint&0xffffff));
        c.drawRoundRect(x-hw,y-hh,x+hw,y+hh,r,r,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,h*(active?.028f:.012f)));
        p.setColor(((active?0xf0:0x75)<<24)|(tint&0xffffff));
        c.drawRoundRect(x-hw,y-hh,x+hw,y+hh,r,r,p);
        p.setStyle(Paint.Style.FILL);
    }
    void targetMark(Canvas c,float x,float y,float width,float height,int tint,boolean valid){
        float r=Math.min(width,height)*.15f;
        p.setColor((valid?0xb8000000:0xc8000000)|(tint&0xffffff));p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(1.3f,r*.18f));
        if(valid){
            float dx=width*.34f,dy=height*.29f;
            for(int i=0;i<4;i++){float sx=i%2==0?-1:1,sy=i<2?-1:1;
                float xx=x+sx*dx,yy=y+sy*dy;
                c.drawLine(xx,yy,xx-sx*r,yy,p);c.drawLine(xx,yy,xx,yy-sy*r,p);
            }
        }else{c.drawLine(x-r,y-r,x+r,y+r,p);c.drawLine(x+r,y-r,x-r,y+r,p);}
        p.setStyle(Paint.Style.FILL);
    }
    void lane(Canvas c,float y,float width,float height,int tint,boolean active){
        float h=height*.37f,inset=Math.max(2,height*.06f),r=height*.12f;
        p.setStyle(Paint.Style.FILL);p.setColor(((active?0x35:0x12)<<24)|(tint&0xffffff));
        c.drawRoundRect(inset,y-h,width-inset,y+h,r,r,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,height*(active?.028f:.012f)));
        p.setColor(((active?0xe0:0x68)<<24)|(tint&0xffffff));
        c.drawRoundRect(inset,y-h,width-inset,y+h,r,r,p);p.setStyle(Paint.Style.FILL);
    }
}
