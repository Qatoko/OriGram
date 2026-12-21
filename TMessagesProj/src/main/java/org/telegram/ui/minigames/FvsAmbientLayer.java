package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** A passive world-space overlay behind all clickable scene objects.
 * It has no callbacks of its own; the hub drives only its visible layers. */
final class FvsAmbientLayer extends View {
    private final FvsWorldCamera.Zone zone;
    private final FvsAmbientMotion motion=new FvsAmbientMotion();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final RadialGradient glow=new RadialGradient(0,0,20,
            new int[]{0x88ffe0a2,0x33ffe0a2,0x00ffe0a2},new float[]{0,.35f,1},Shader.TileMode.CLAMP);
    FvsAmbientLayer(Context c,FvsWorldCamera.Zone zone){
        super(c);this.zone=zone;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);setFocusable(false);
    }
    void advance(float dt){motion.step(dt);invalidate();}
    private void oval(Canvas c,float l,float t,float r,float b,int color){
        p.setColor(color);c.drawOval(l,t,r,b,p);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(getWidth()<=0||getHeight()<=0)return;
        int saved=c.save();c.scale(getWidth()/1000f,getHeight()/500f);c.clipRect(0,0,1000,500);
        float t=motion.time();
        boolean center=zone==FvsWorldCamera.Zone.CENTER;
        boolean library=zone==FvsWorldCamera.Zone.ALMANAC;
        boolean freedom=zone==FvsWorldCamera.Zone.FREEDOM;
        if(center){
            canopy(c,95,278,.76f,true,t,.3f);canopy(c,905,278,.76f,false,t,2.1f);
            lantern(c,212,267,t,0);lantern(c,788,267,t,1.8f);
            c.restoreToCount(saved);return;
        }
        canopy(c,275,288,.91f,freedom||center,t,.3f);
        canopy(c,725,288,.91f,freedom,t,2.1f);
        if(!library&&!center)canopy(c,500,253,.74f,freedom,t,1.3f);
        if(center){
            canopy(c,368,274,.60f,true,t,1.8f);canopy(c,632,274,.60f,false,t,2.8f);
            fountain(c,500,242,t);
        }
        float lx=center?280:library?332:245;
        float ly=center?342:library?340:343;
        lantern(c,lx,ly-78,t,0);lantern(c,1000-lx,ly-78,t,1.8f);
        fallingLeaves(c,t,center||freedom?3:2,center||freedom);
        c.restoreToCount(saved);
    }
    private void canopy(Canvas c,float x,float y,float scale,boolean organic,float t,float offset){
        // Move small peripheral leaf clusters rather than rotate the trunk or the whole tree.
        int saved=c.save();c.translate(x,y);c.scale(scale,scale);
        float d=FvsAmbientMotion.sway(t,offset)*(organic?3.5f:1.6f);
        c.rotate(d,-4,-112);
        int color=organic?0xff94af80:0xff94aa7e;
        oval(c,-24,-151,-3,-132,color);oval(c,-4,-157,17,-139,color);
        oval(c,17,-146,35,-132,organic?0xffa0b88b:0xff9aae83);
        c.restoreToCount(saved);
    }
    private void fountain(Canvas c,float x,float y,float t){
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(2.4f);
        p.setColor(0x9fe5f4ec);
        float wave=FvsAmbientMotion.sway(t,.7f)*3;
        path.rewind();path.moveTo(x,y-8);path.quadTo(x-25,y-72+wave,x-47,y-8);
        path.moveTo(x,y-8);path.quadTo(x+25,y-72-wave,x+47,y-8);
        path.moveTo(x,y-8);path.quadTo(x+3,y-66,x,y-24);
        c.drawPath(path,p);
        for(int i=0;i<3;i++){
            float phase=FvsAmbientMotion.phase(t,2f,i/3f);
            float r=13+phase*66;
            p.setColor(0xffe5f4e9);p.setAlpha((int)(76*FvsAmbientMotion.fade(phase)));
            p.setStrokeWidth(1.3f);
            c.drawOval(x-r,y-4-r*.19f,x+r,y-4+r*.19f,p);
        }
        p.setStyle(Paint.Style.FILL);p.setAlpha(255);
        for(int i=0;i<10;i++){
            int side=(i&1)==0?-1:1;
            float f=FvsAmbientMotion.phase(t,1.5f,(i/2)*.2f);
            float dx=side*(47*f+3*FvsAmbientMotion.sway(t,i));
            float dy=-8-108*f*(1-f);
            p.setColor(0xffe5f4ec);p.setAlpha((int)(200*FvsAmbientMotion.fade(f)));
            c.drawOval(x+dx-1.6f,y+dy-2.7f,x+dx+1.6f,y+dy+2.7f,p);
        }
        p.setAlpha(255);
    }
    private void lantern(Canvas c,float x,float y,float t,float offset){
        int saved=c.save();c.translate(x,y);
        p.setColor(0xffffffff);p.setShader(glow);
        p.setAlpha((int)(112+18*FvsAmbientMotion.sway(t,offset)));
        c.drawCircle(0,0,20,p);p.setShader(null);p.setAlpha(255);
        c.restoreToCount(saved);
    }
    private void fallingLeaves(Canvas c,float t,int count,boolean organic){
        for(int i=0;i<count;i++){
            // Each particle rests invisibly for most of its 10-second cycle.
            float f=FvsAmbientMotion.phase(t,10f,i*.37f+zone.ordinal()*.11f);
            if(f>.43f)continue;
            f/=.43f;
            float x=210+i*280+52*f+12*FvsAmbientMotion.sway(t,i+zone.ordinal());
            float y=135+i*15+194*f;
            int saved=c.save();c.translate(x,y);c.rotate(20+f*145+20*FvsAmbientMotion.sway(t,i));
            p.setColor(organic?0xff9aaa73:0xffb5a477);
            p.setAlpha((int)(175*FvsAmbientMotion.fade(f)));
            c.drawOval(-4,-2,4,2,p);p.setAlpha(255);
            c.restoreToCount(saved);
        }
    }
}
