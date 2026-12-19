package org.telegram.ui.minigames;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Local scenic motifs behind the scouting models; no hit areas or simulation state. */
final class CvsPreviewDecor {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final String chapter;
    private final int ground,accent;
    CvsPreviewDecor(String chapter){
        this.chapter=chapter;
        switch(chapter){
            case "NIGHT":ground=0xff252840;accent=0xffa6a4e8;break;
            case "FOG":ground=0xff283a36;accent=0xffa7d1b3;break;
            case "WATER":ground=0xff203844;accent=0xff83c9e8;break;
            case "FINAL":ground=0xff3d2932;accent=0xffe0a0a9;break;
            case "RAID":ground=0xff3b332f;accent=0xffe7c181;break;
            default:ground=0xff343b2e;accent=0xffe4c47f;break;
        }
    }
    void draw(Canvas c,float w,float h,float t){
        p.setStyle(Paint.Style.FILL);p.setColor(ground);c.drawRect(0,0,w,h,p);
        float u=Math.min(w/420f,h/180f);
        if(u<=0)return;
        for(int i=0;i<12;i++){
            float x=w*(.04f+(i%6)*.185f),y=h*(.12f+(i/6)*.70f);
            p.setColor((accent&0xffffff)|0x22000000);
            if("WATER".equals(chapter)||"FOG".equals(chapter)){
                x+=(float)Math.sin(t*.6+i)*7*u;
                c.drawOval(x-25*u,y-4*u,x+25*u,y+4*u,p);
            }else if("NIGHT".equals(chapter)){
                float pulse=.65f+.35f*(float)Math.sin(t*1.5+i);
                p.setColor((accent&0xffffff)|((int)(45*pulse)<<24));c.drawCircle(x,y,(2+i%3)*u,p);
            }else if("DAY".equals(chapter)){
                c.drawOval(x-12*u,y-3*u,x+12*u,y+3*u,p);
                p.setStrokeWidth(1.7f*u);
                c.drawLine(x,y,x-5*u,y-10*u,p);c.drawLine(x,y,x+7*u,y-8*u,p);
            }else{
                c.drawRoundRect(x-9*u,y-10*u,x+9*u,y+10*u,3*u,3*u,p);
                p.setColor((accent&0xffffff)|0x44000000);c.drawCircle(x,y+(float)Math.sin(t+i)*3*u,2*u,p);
            }
        }
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f*u);p.setColor((accent&0xffffff)|0x28000000);
        path.rewind();path.moveTo(0,h*.72f);path.cubicTo(w*.25f,h*.65f,w*.7f,h*.86f,w,h*.75f);c.drawPath(path,p);
        p.setStyle(Paint.Style.FILL);
    }
}
