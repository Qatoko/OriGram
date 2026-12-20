package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Landscape trial: tap a cell to place, or a lane to launch. */
final class FvsTrialScene implements OriGramGameView.Scene {
    final FvsTrial trial;
    final FvsCampaignBattle campaign;
    private final FvsUnitArt art=new FvsUnitArt();
    private final CvsCourtyardArt courtyard=new CvsCourtyardArt();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final FvsEnvironmentArt environmentArt=new FvsEnvironmentArt();
    private final Runnable changed;
    private FvsUnit selected;
    private FvsUnit.Role role;
    private int tick;
    FvsTrialScene(Runnable changed){this(null,changed);}
    FvsTrialScene(FvsCampaignBattle campaign,Runnable changed){this.campaign=campaign;this.changed=changed;trial=campaign==null?new FvsTrial():campaign.trial;}
    void select(FvsUnit unit,FvsUnit.Role role){this.selected=unit;this.role=role;}
    void reset(boolean flip){if(flip)trial.flip();else trial.reset();selected=null;changed.run();}
    public boolean cancelDrag(){if(selected==null)return false;selected=null;return true;}
    public void step(float dt){if(campaign==null)trial.step(dt);else campaign.step(dt);if(++tick%12==0)changed.run();}
    static float top(int h){return h*.085f;}
    static float bottom(int h){return h*.965f;}
    static float laneHeight(int h){return (bottom(h)-top(h))/FvsTrial.LANES;}
    static float laneY(float lane,int h){return top(h)+lane*laneHeight(h);}
    static int laneAt(float x,float y,int w,int h){
        if(w<=0||h<=0||!Float.isFinite(x)||!Float.isFinite(y)||x<0||x>=w||y<top(h)||y>=bottom(h))return -1;
        return Math.min(FvsTrial.LANES-1,(int)((y-top(h))/laneHeight(h)));
    }
    public void tap(float x,float y,int w,int h){
        if(campaign!=null&&campaign.collectAt(x/w,(y-top(h))/laneHeight(h))){changed.run();return;}
        int lane=laneAt(x,y,w,h);
        if(lane<0)return;
        if(trial.environment.thaw(trial,lane,x*FvsTrial.COLS/w)){changed.run();return;}
        if(selected==null)return;
        int col=(int)(x*FvsTrial.COLS/w);
        if(campaign==null)trial.spawn(selected,role,lane,col);else campaign.buy(selected,lane,col);
        changed.run();
    }
    public void draw(Canvas c,int w,int h,float alpha){
        if(w<=0||h<=0)return;
        float top=top(h),bottom=bottom(h);
        float laneHeight=laneHeight(h),cell=w/(float)FvsTrial.COLS;
        courtyard.surroundings(c,w,h,0,w,top,bottom,
                trial.defenders==FvsUnit.Faction.FREEDOM?CvsRoute.FREEDOM_DEFENSE:CvsRoute.SAFETY_DEFENSE,false);
        for(int r=0;r<FvsTrial.LANES;r++){
            float y=laneY(r+.5f,h);
            courtyard.lane(c,0,w,laneY(r,h),laneY(r+1,h),r,false,true,false);
            environmentArt.lane(c,trial.environment,r,w,laneY(r,h),laneY(r+1,h),cell,trial.clock);
            if(selected!=null&&role==FvsUnit.Role.DEFENSE){
                for(int col=0;col<FvsTrial.COLS-1;col++)if(trial.environment.broken[r][col]<=0&&(trial.environment.active!=FvsEnvironment.Mode.AIR||trial.environment.air.cloudAt(r,col+.5f)>=0))courtyard.placement(c,(col+.5f)*cell,y,cell,laneHeight);
            }else if(selected!=null)courtyard.placement(c,w-cell*.5f,y,cell,laneHeight);
        }
        if(campaign!=null&&campaign.role==FvsUnit.Role.DEFENSE){
            for(FvsCampaignBattle.Star star:campaign.stars){
                float xx=star.x*w,yy=laneY(star.lane+.5f,h);
                p.setColor(0xffefd178);c.drawCircle(xx,yy,cell*.24f,p);
                p.setColor(0xff68532e);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(cell*.37f);c.drawText("★",xx,yy+cell*.12f,p);
            }
        }
        float scale=Math.min(cell/116f,laneHeight/100f)*.92f;
        for(int r=0;r<FvsTrial.LANES;r++)for(FvsTrial.Actor a:trial.actors){
            if(a.lane!=r||a.deathAge>1.5f)continue;
            float x=CvsSkeleton.lerp(a.previous,a.x,alpha)*cell,y=laneY(r+.5f,h)+laneHeight*.32f;
            if(a.fallen){
                float sink=Math.min(1,a.deathAge/.65f);int saved=c.save();
                if(trial.environment.active!=FvsEnvironment.Mode.AIR)c.clipRect(0,laneY(r,h),w,y);
                else c.clipRect(0,laneY(r,h),w,laneY(r+1,h));
                c.translate(0,sink*laneHeight*.8f);
                art.draw(c,a.unit,a.role,x,y,scale*(1-.45f*sink),a.animationTime,a.motion.clip(),a.motion.progress(),a.damage);c.restoreToCount(saved);
            }else art.draw(c,a.unit,a.role,x,y,scale,a.animationTime,a.motion.clip(),a.motion.progress(),a.damage);
            if(a.alive()){
                if(a.ice>0)environmentArt.ice(c,x,y,scale,a.ice);
                float half=cell*.31f,yy=y-110*scale;
                p.setColor(0xff293338);c.drawRoundRect(x-half,yy,x+half,yy+4*scale,2*scale,2*scale,p);
                p.setColor(a.role==FvsUnit.Role.DEFENSE?0xffa4e0b7:0xffe6bc8d);
                c.drawRect(x-half,yy,x-half+2*half*a.ratio(),yy+4*scale,p);
                if(a.muted>0||a.slow>0||a.marked>0){p.setColor(a.muted>0?0xffe2a2a3:a.marked>0?0xffe6bc8d:0xff99cee2);c.drawCircle(x+half+4*scale,yy+2*scale,3*scale,p);}
            }
        }
        environmentArt.overlay(c,trial.environment,w,h,trial.clock);
    }
}
