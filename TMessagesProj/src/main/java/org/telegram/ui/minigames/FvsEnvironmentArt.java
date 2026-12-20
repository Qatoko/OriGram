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
        if(e.active==FvsEnvironment.Mode.AIR){airLane(c,e.air,lane,width,top,bottom,cell);}
        else if(e.active==FvsEnvironment.Mode.SNOW){
            p.setColor(lane%2==0?0xffaebfc6:0xffb5c5ca);c.drawRect(0,top,width,bottom,p);
            p.setColor(0xff8e9fa8);c.drawRect(0,bottom-Math.max(1,h*.025f),width,bottom,p);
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
                for(int j=0;j<6;j++){
                    float dx=((j*19)%37-18)/40f*cell,dy=((j*13)%29-14)/34f*h;
                    leaf(c,x+dx,y+dy,cell*.12f,j*37,j%3);
                }
            }
        }else if(e.water(lane)){
            p.setColor(0xff416e83);c.drawRect(0,top,width,bottom,p);
            p.setStyle(Paint.Style.FILL);p.setColor(0xff345b70);c.drawRect(0,bottom-h*.07f,width,bottom,p);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(1,h*.018f));
            for(int j=0;j<FvsTrial.COLS*2;j++){
                float x=(j*.5f+.18f)*cell,y1=top+h*(.22f+(j%3)*.25f)+(float)Math.sin(time*1.6f+j)*h*.045f;
                p.setColor(0x608fb6c1);c.drawLine(x,y1,x+cell*.28f,y1,p);
                p.setColor(0x304b7187);c.drawLine(x+cell*.07f,y1+h*.065f,x+cell*.34f,y1+h*.065f,p);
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
        // Night is baked into the battlefield palette, not a tint over units.
        if(e.active==FvsEnvironment.Mode.FOG){
            p.setColor(0x148dabae);
            for(int i=0;i<8;i++){float x=(i*w*.22f+time*8)%(w+w*.4f)-w*.2f;float y=h*(.12f+(i%5)*.19f);c.drawOval(x-w*.25f,y-h*.1f,x+w*.25f,y+h*.1f,p);}
        }
        if(e.active==FvsEnvironment.Mode.SNOW){
            boolean storm=e.blizzard>0;int count=storm?64:24;
            float u=Math.max(.6f,Math.min(w/680f,h/340f));p.setColor(storm?0x80eff7fa:0x66eff7fa);p.setStrokeWidth(storm?1.8f*u:1.4f*u);
            for(int i=0;i<count;i++){
                float x=(i*67+time*(storm?145:16))%w,y=(i*43+time*(storm?70:24))%h;
                if(storm)c.drawLine(x,y,x-13*u,y-6*u,p);else c.drawCircle(x,y,(1.2f+(i%3)*.35f)*u,p);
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
    void waterContact(Canvas c,float x,float ground,float scale,float gait,float time,boolean frozen){
        float t=frozen?0:time,weight=frozen?0:gait;
        p.setStyle(Paint.Style.FILL);p.setColor(0x49304757);
        c.drawOval(x-40*scale,ground-4*scale,x+40*scale,ground+7*scale,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,1.3f*scale));
        for(int i=0;i<2;i++){
            float phase=(t*.9f+i*.5f)%1f,r=(30+20*phase+8*weight)*scale;
            p.setColor((Math.round((1-phase)*54)<<24)|0x00b8dce2);
            c.drawOval(x-r,ground-r*.19f,x+r,ground+r*.19f,p);
        }
        p.setStyle(Paint.Style.FILL);
    }
    void waterFront(Canvas c,float x,float ground,float scale,float gait,float time,boolean frozen){
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(1,1.5f*scale));
        p.setColor(0x997aaebd);
        c.drawArc(x-34*scale,ground-5*scale,x+34*scale,ground+8*scale,18,144,false,p);
        p.setStyle(Paint.Style.FILL);
        if(frozen||gait<=.05f)return;
        for(int i=0;i<3;i++){
            float t=(time*2+i*.33f)%1f,dx=(i-1)*23*scale;
            p.setColor((Math.round(135*(1-t)*gait)<<24)|0x00b4dce4);
            c.drawCircle(x+dx+(i-1)*t*9*scale,ground-(float)Math.sin(Math.PI*t)*11*scale,2.1f*scale,p);
        }
    }
    void snowContact(Canvas c,float x,float ground,float scale,float gait,float phase){
        if(gait<=.05f)return;
        float t=(phase*2)%1f;
        p.setStyle(Paint.Style.FILL);
        for(int i=0;i<3;i++){
            float dx=(i-1)*15*scale;
            p.setColor((Math.round(100*(1-t)*gait)<<24)|0x00f1f7f9);
            c.drawCircle(x+dx+(i-1)*t*12*scale,ground-t*(5+i*2)*scale,(2.3f-t)*scale,p);
        }
    }
    void iceFall(Canvas c,float x,float ground,float unit,float age){
        float t=CvsSkeleton.clamp01(age/.60f);if(t>=1)return;
        float r=unit*(.14f+.38f*t);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,unit*.024f));
        p.setColor((Math.round(145*(1-t))<<24)|0x00c5e7ef);
        c.drawOval(x-r,ground-r*.20f,x+r,ground+r*.20f,p);p.setStyle(Paint.Style.FILL);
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
    private void airLane(Canvas c,FvsAirField a,int lane,float w,float top,float bottom,float cell){
        float h=bottom-top,y=bottom-h*.18f;
        p.setColor(lane%2==0?0xff648da9:0xff6a94b0);c.drawRect(0,top,w,bottom,p);
        for(int i=0;i<3;i++){
            float l=a.start(lane,i)*cell,r=a.end(lane,i)*cell;
            p.setColor(0xff9bbecf);c.drawRoundRect(l,y-h*.20f,r,y+h*.16f,h*.14f,h*.14f,p);
            p.setColor(0xffe6f1f3);c.drawRoundRect(l,y-h*.30f,r,y+h*.04f,h*.13f,h*.13f,p);
            p.setColor(0xfff1f7f7);
            for(int j=0;j<4;j++){
                float x=l+(r-l)*(j+.5f)/4;
                c.drawOval(x-(r-l)*.14f,y-h*.35f-(j%2)*h*.05f,x+(r-l)*.14f,y-h*.06f,p);
            }
        }
        for(int gap=0;gap<2;gap++){
            float f=a.ready(lane,gap)?1:a.progress[lane][gap]/FvsAirField.BUILD;
            if(f<=0)continue;
            float right=a.start(lane,gap+1)*cell,left=right-(right-a.end(lane,gap)*cell)*f;
            p.setColor(0xff705d4b);p.setStrokeWidth(Math.max(1.5f,h*.035f));p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(left,y-h*.04f,right,y-h*.04f,p);c.drawLine(left,y+h*.09f,right,y+h*.09f,p);
            p.setColor(a.ready(lane,gap)&&a.health[lane][gap]<40?0xff9e7760:0xffd5ba8e);
            for(float x=left+h*.04f;x<right;x+=Math.max(3,h*.10f))c.drawLine(x,y-h*.04f,x,y+h*.09f,p);
        }
    }
}
