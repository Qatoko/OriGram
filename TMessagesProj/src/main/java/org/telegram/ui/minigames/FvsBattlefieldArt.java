package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Quiet, flat side-view courtyard for the new battlefield. The lane geometry
 * belongs to the scene; scenery is never used for hit testing. */
final class FvsBattlefieldArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private void rect(Canvas c,int tint,float x,float y,float r,float b){
        p.setColor(tint);p.setStyle(Paint.Style.FILL);c.drawRect(x,y,r,b,p);
    }
    private void round(Canvas c,int tint,float x,float y,float r,float b,float radius){
        p.setColor(tint);p.setStyle(Paint.Style.FILL);c.drawRoundRect(x,y,r,b,radius,radius,p);
    }
    private void line(Canvas c,int tint,float x,float y,float r,float b,float stroke){
        p.setColor(tint);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,r,b,p);
    }
    private static int climate(FvsEnvironment.Mode mode,int color){
        switch(mode){
            case FOG:return FvsUi.mix(color,0xff899b9d,.19f);
            case SNOW:return FvsUi.mix(color,0xffa4bdc9,.28f);
            case AUTUMN:return FvsUi.mix(color,0xffa27a53,.20f);
            case WATER:return FvsUi.mix(color,0xff4b8190,.16f);
            case AIR:return FvsUi.mix(color,0xff809fb7,.32f);
            default:return color;
        }
    }
    void surroundings(Canvas c,FvsTrial trial,int w,int h,float top,float bottom){
        boolean night=trial.environment.active==FvsEnvironment.Mode.NIGHT;
        boolean safety=trial.defenders==FvsUnit.Faction.SAFETY;
        int accent=FvsUi.accent(trial.defenders);
        float u=Math.max(.5f,Math.min(w/680f,h/340f));
        FvsEnvironment.Mode mode=trial.environment.active;
        int sky=climate(mode,night?0xff202b3b:0xff51636c);
        int facade=climate(mode,night?0xff303c49:safety?0xff627077:0xff756d63);
        int recess=climate(mode,night?0xff242e3a:0xff45545a);
        int curb=climate(mode,night?0xff46515a:0xff737b78);
        rect(c,sky,0,0,w,h);
        float roof=top*.16f,base=top*.79f;
        // A second skyline layer is visible between roofs; no detail overlaps the lanes.
        int distant=FvsUi.mix(sky,facade,.45f);
        for(int i=0;i<9;i++){
            float l=w*i/9f,r=w*(i+1)/9f;
            rect(c,distant,l,top*(.015f+.06f*(i%3)),r-2*u,roof+2*u);
        }
        float section=w/Math.max(4,Math.round(w/(96*u)));
        for(int i=0;i*section<w-.5f;i++){
            float l=i*section,r=Math.min(w,l+section),x=(l+r)*.5f;
            float rt=roof+(safety?0:(i%3)*top*.045f);
            int wall=FvsUi.mix(facade,sky,.06f*(i%3));
            rect(c,wall,l,rt,r,base);
            rect(c,FvsUi.mix(wall,recess,.45f),l,rt,r,rt+Math.max(1,1.8f*u));
            rect(c,FvsUi.mix(wall,recess,.22f),r-2*u,rt,r,base);
            float y=rt+(base-rt)*.17f,b=base-3*u;
            if(b-y<5*u)continue;
            if(safety){
                float half=Math.min(section*.30f,26*u);
                round(c,recess,x-half,y,x+half,b,1.8f*u);
                int glass=FvsUi.mix(recess,night?0xffe6c594:0xff87a2a3,night?.37f:.31f);
                rect(c,glass,x-half+2*u,y+2*u,x+half-2*u,b-2*u);
                for(int k=-1;k<=1;k++)line(c,recess,x+k*half*.52f,y+2*u,x+k*half*.52f,b-2*u,Math.max(1,u));
                if(i%3==1)rect(c,FvsUi.mix(recess,accent,.48f),x-half,y-2*u,x+half,y-u);
            }else{
                float half=Math.min(section*.19f,17*u);
                for(int k=-1;k<=1;k+=2){
                    float cx=x+k*(half+2*u);
                    round(c,recess,cx-half,y,cx+half,b,3*u);
                    round(c,FvsUi.mix(recess,night?0xffe8c99a:0xff9bb3a7,night?.43f:.31f),cx-half+2*u,y+2*u,cx+half-2*u,b-2*u,1.5f*u);
                    line(c,recess,cx,y+2*u,cx,b-2*u,Math.max(1,u));
                }
                if(i%3==0)rect(c,FvsUi.mix(wall,accent,.33f),x-section*.31f,b+u,x+section*.31f,b+2*u);
            }
        }
        rect(c,curb,0,base,w,top);
        rect(c,FvsUi.mix(curb,facade,.16f),0,base,w,base+Math.max(1,u));
        rect(c,FvsUi.mix(curb,FvsUi.BG,.27f),0,top-2*u,w,top);
        rect(c,climate(mode,night?0xff303c3c:0xff52645a),0,bottom,w,h);
        rect(c,curb,0,bottom,w,Math.min(h,bottom+2*u));
        for(int i=0;i<5;i++){
            float x=w*(i+.5f)/5f, y=bottom+(h-bottom)*.62f;
            float size=Math.min(11*u,(h-bottom)*.39f);
            if(size<=0)continue;
            if(safety){
                round(c,FvsUi.mix(recess,accent,.12f),x-size*1.6f,y-size*.5f,x+size*1.6f,y+size*.5f,2*u);
                line(c,FvsUi.mix(recess,accent,.42f),x-size*.8f,y,x+size*.8f,y,u);
            }else{
                p.setColor(night?0xff41564b:0xff71876b);c.drawOval(x-size*1.6f,y-size,x+size*.2f,y+size,p);
                p.setColor(night?0xff4a5e50:0xff82936f);c.drawOval(x-size*.2f,y-size*.9f,x+size*1.6f,y+size,p);
            }
        }
    }
    void lane(Canvas c,FvsTrial trial,int w,float top,float bottom,int lane){
        boolean night=trial.environment.active==FvsEnvironment.Mode.NIGHT;
        float h=bottom-top;
        int ground=climate(trial.environment.active,night?(lane%2==0?0xff414c57:0xff46515c):(lane%2==0?0xff626f71:0xff687577));
        rect(c,ground,0,top,w,bottom);
        // Narrow edge bevel and staggered paving joints. The middle stays uncluttered.
        float edge=Math.max(1,h*.035f);
        rect(c,FvsUi.mix(ground,0xffb3bebc,.09f),0,top,w,top+edge);
        rect(c,FvsUi.mix(ground,FvsUi.BG,.19f),0,bottom-edge,w,bottom);
        int seam=FvsUi.mix(ground,FvsUi.BG,.09f);
        float spacing=w/7f;
        for(int i=0;i<7;i++){
            float x=(i+.18f+(lane%2)*.42f)*spacing;
            line(c,seam,x,top+edge,x,top+h*.12f,Math.max(1,h*.012f));
            float xx=x+spacing*.34f;
            if(xx<w)line(c,seam,xx,bottom-h*.12f,xx,bottom-edge,Math.max(1,h*.012f));
        }
    }
    void endpoints(Canvas c,FvsTrial trial,int w,float top,float bottom,float cell){
        float h=(bottom-top)/FvsTrial.LANES;
        int left=FvsUi.accent(trial.defenders),right=FvsUi.accent(trial.attackers());
        float width=Math.max(2,cell*.12f);
        for(int i=0;i<FvsTrial.LANES;i++){
            float y=top+(i+.5f)*h;
            round(c,FvsUi.mix(FvsUi.BG,left,.62f),0,y-h*.28f,width,y+h*.28f,width*.5f);
            round(c,FvsUi.mix(FvsUi.BG,right,.62f),w-width,y-h*.28f,w,y+h*.28f,width*.5f);
        }
    }
}
