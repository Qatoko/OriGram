package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Lightweight field layer; purely visual, no random state changes while drawing. */
final class FvsEnvironmentArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    void lane(Canvas c,FvsEnvironment e,int lane,float width,float top,float bottom,float cell,float time){
        float h=bottom-top,y=(top+bottom)*.5f;
        if(e.active==FvsEnvironment.Mode.SNOW){
            p.setColor(0xffcedde0);c.drawRect(0,top,width,bottom,p);
            p.setColor(0xffaebfc6);c.drawRect(0,bottom-2,width,bottom,p);
            for(int i=0;i<FvsTrial.COLS;i++){
                float x=(i+.5f)*cell;
                if(e.broken[lane][i]>0){
                    p.setColor(0xff657f8d);c.drawOval(x-cell*.46f,y-h*.39f,x+cell*.46f,y+h*.39f,p);
                    p.setColor(0xff233e50);c.drawOval(x-cell*.36f,y-h*.30f,x+cell*.36f,y+h*.30f,p);
                }
                int level=e.cracks[lane][i];
                if(level>0){
                    p.setColor(level==3?0xff526f80:0xff819da9);p.setStrokeWidth(1.3f+level*.5f);
                    for(int j=0;j<level+1;j++){
                        float a=j*6.283185f/4+i*.7f+lane;
                        float dx=(float)Math.cos(a)*cell*.36f,dy=(float)Math.sin(a)*h*.36f;
                        c.drawLine(x,y,x+dx*.53f,y+dy*.43f,p);
                        c.drawLine(x+dx*.53f,y+dy*.43f,x+dx,y+dy,p);
                    }
                }
            }
        }else if(e.active==FvsEnvironment.Mode.AUTUMN){
            p.setColor(0x446d4828);c.drawRect(0,top,width,bottom,p);
            for(int i=0;i<FvsTrial.COLS;i++)if(e.leaves[lane][i]){
                float x=(i+.5f)*cell;
                for(int j=0;j<9;j++){
                    float dx=((j*19)%37-18)/40f*cell,dy=((j*13)%29-14)/34f*h;
                    leaf(c,x+dx,y+dy,cell*.12f,j*37,j%3);
                }
            }
        }else if(e.water(lane)){
            p.setColor(0xff416e83);c.drawRect(0,top,width,bottom,p);
            p.setColor(0xff80aab5);p.setStrokeWidth(1.6f);
            for(int j=0;j<FvsTrial.COLS*2;j++){
                float x=(j*.5f+.18f)*cell,y1=top+h*(.22f+(j%3)*.25f)+(float)Math.sin(time*2+j)*h*.05f;
                c.drawLine(x,y1,x+cell*.28f,y1,p);
            }
        }
    }
    private void leaf(Canvas c,float x,float y,float size,float angle,int tint){
        int save=c.save();c.translate(x,y);c.rotate(angle);
        p.setColor(tint==0?0xffbe783c:tint==1?0xffd5a359:0xff9a5637);
        path.rewind();path.moveTo(0,-size);path.quadTo(size,-size*.2f,0,size);path.quadTo(-size,-size*.2f,0,-size);path.close();c.drawPath(path,p);
        p.setColor(0xff754b34);p.setStrokeWidth(Math.max(1,size*.09f));c.drawLine(0,-size*.8f,0,size*.8f,p);c.restoreToCount(save);
    }
    void overlay(Canvas c,FvsEnvironment e,int w,int h,float time){
        if(e.active==FvsEnvironment.Mode.NIGHT){p.setColor(0x58324368);c.drawRect(0,0,w,h,p);}
        if(e.active==FvsEnvironment.Mode.FOG){
            p.setColor(0x228dabae);
            for(int i=0;i<8;i++){float x=(i*w*.22f+time*8)%(w+w*.4f)-w*.2f;float y=h*(.12f+(i%5)*.19f);c.drawOval(x-w*.25f,y-h*.1f,x+w*.25f,y+h*.1f,p);}
        }
        if(e.active==FvsEnvironment.Mode.SNOW){
            boolean storm=e.blizzard>0;int count=storm?90:22;
            p.setColor(storm?0xbdeff7fa:0x99eff7fa);p.setStrokeWidth(storm?1.8f:1.4f);
            for(int i=0;i<count;i++){
                float x=(i*67+time*(storm?145:16))%w,y=(i*43+time*(storm?70:24))%h;
                if(storm)c.drawLine(x,y,x-13,y-6,p);else c.drawCircle(x,y,1.8f,p);
            }
        }
        if(e.active==FvsEnvironment.Mode.AUTUMN){
            for(int i=0;i<16;i++){
                float x=(i*83+time*(e.gust>0?110:12))%w,y=(i*47+time*16)%h;
                if(e.windDirection<0&&e.gust>0)x=w-x;
                leaf(c,x,y,4+i%3,time*45+i*31,i%3);
            }
            if(e.warning>0||e.gust>0){
                p.setColor(0xfff0d7a1);p.setStrokeWidth(3);p.setStrokeCap(Paint.Cap.ROUND);
                float y=h*.055f,x=w*.5f,dir=e.windDirection;
                c.drawLine(x-dir*22,y,x+dir*22,y,p);c.drawLine(x+dir*22,y,x+dir*12,y-7,p);c.drawLine(x+dir*22,y,x+dir*12,y+7,p);
            }
        }
    }
    void ice(Canvas c,float x,float ground,float scale,int hits){
        int saved=c.save();c.translate(x,ground);c.scale(scale,scale);
        path.rewind();path.moveTo(-44,0);path.lineTo(-53,-76);path.lineTo(-30,-125);
        path.lineTo(27,-130);path.lineTo(53,-85);path.lineTo(45,0);path.close();
        p.setColor(0x7794d8ec);c.drawPath(path,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);p.setColor(0xffc7edf6);c.drawPath(path,p);
        p.setStyle(Paint.Style.FILL);p.setColor(0xffc7edf6);p.setStrokeWidth(2);
        for(int i=0;i<3-hits;i++){
            float xx=-30+i*40;
            c.drawLine(xx,-115,xx+9,-71,p);c.drawLine(xx+9,-71,xx-3,-36,p);c.drawLine(xx-3,-36,xx+13,-8,p);
        }
        c.restoreToCount(saved);
    }
}
