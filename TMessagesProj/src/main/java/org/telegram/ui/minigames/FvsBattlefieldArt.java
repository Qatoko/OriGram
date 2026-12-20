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
    void surroundings(Canvas c,FvsTrial trial,int w,int h,float top,float bottom){
        boolean night=trial.environment.active==FvsEnvironment.Mode.NIGHT;
        boolean safety=trial.defenders==FvsUnit.Faction.SAFETY;
        int accent=FvsUi.accent(trial.defenders);
        float u=Math.max(.5f,Math.min(w/680f,h/340f));
        int sky=night?0xff202b3b:0xff50636a;
        int facade=night?0xff303c49:safety?0xff627077:0xff756d63;
        int recess=night?0xff242e3a:0xff45545a;
        int curb=night?0xff46515a:0xff737b78;
        rect(c,sky,0,0,w,h);
        float roof=top*.16f,base=top*.79f;
        rect(c,facade,0,roof,w,base);
        rect(c,FvsUi.mix(facade,FvsUi.BG,.25f),0,roof,w,roof+2*u);
        float section=64*u;
        for(int i=0;i*section<w;i++){
            float x=i*section+9*u, y=roof+top*.12f, b=base-3*u;
            if(b<=y)continue;
            if(i%4==1){
                round(c,recess,x,y,x+18*u,base,2*u);
                rect(c,FvsUi.mix(recess,accent,.15f),x+2*u,y+2*u,x+16*u,base-1*u);
            }else{
                round(c,recess,x,y,x+25*u,b,2*u);
                rect(c,FvsUi.mix(recess,night?0xffe6c594:0xff87a2a3,night?.40f:.38f),x+2*u,y+2*u,x+23*u,b-2*u);
                line(c,recess,x+12.5f*u,y+1*u,x+12.5f*u,b-1*u,u);
            }
        }
        rect(c,curb,0,base,w,top);
        rect(c,FvsUi.mix(curb,FvsUi.BG,.27f),0,top-2*u,w,top);
        rect(c,night?0xff303c3c:0xff52645a,0,bottom,w,h);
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
        int ground=night?(lane%2==0?0xff414c57:0xff46515c):(lane%2==0?0xff626f71:0xff687577);
        rect(c,ground,0,top,w,bottom);
        // Long, fine paving seams separate lanes without a permanent cell grid.
        rect(c,FvsUi.mix(ground,FvsUi.BG,.19f),0,bottom-Math.max(1,h*.025f),w,bottom);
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
