package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Landscape trial: tap a cell to place, or a lane to launch. */
final class FvsTrialScene implements OriGramGameView.Scene {
    final FvsTrial trial;
    final FvsCampaignBattle campaign;
    private final FvsUnitArt art=new FvsUnitArt();
    private final FvsBattlefieldArt battlefield=new FvsBattlefieldArt();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final FvsEnvironmentArt environmentArt=new FvsEnvironmentArt();
    private final FvsFieldUi fieldUi=new FvsFieldUi();
    private final FvsBattleFeedback effects=new FvsBattleFeedback();
    private final FvsCombatFx combat=new FvsCombatFx();
    private final android.graphics.Path starPath=new android.graphics.Path();
    private int aimLane=-1,aimCol=-1;
    private float feedbackTime;
    private int feedbackLane=-1,feedbackCol=-1;
    private boolean feedbackOk;
    private final Runnable changed;
    private FvsUnit selected;
    private boolean removing;
    boolean isRemoving(){return removing;}
    int modeTint(){return removing?FvsModeGlow.REMOVE:selected==null?0:FvsUi.accent(selected.faction);}
    void toggleRemove(){removing=!removing;selected=null;clearAim();sound(CvsSoundCue.SELECT);changed.run();}
    private FvsUnit.Role role;
    private int tick,announcedWave;
    private float musicSample;
    private CvsAudio audio;
    private final FvsWaveNotice waveNotice=new FvsWaveNotice();
    void setAudio(CvsAudio value){audio=value;}
    private void sound(CvsSoundCue cue){if(audio!=null)audio.play(cue);}
    FvsTrialScene(Runnable changed){this(null,changed);}
    FvsTrialScene(FvsCampaignBattle campaign,Runnable changed){this.campaign=campaign;this.changed=changed;trial=campaign==null?new FvsTrial():campaign.trial;trial.setFeedback(combat);}
    boolean isSelected(FvsUnit unit,FvsUnit.Role role){return selected==unit&&this.role==role;}
    void select(FvsUnit unit,FvsUnit.Role role){removing=false;this.selected=isSelected(unit,role)?null:unit;this.role=role;clearAim();sound(CvsSoundCue.SELECT);changed.run();}
    public boolean targeting(){return removing||selected!=null;}
    public void aim(float x,float y,int w,int h){aimLane=laneAt(x,y,w,h);aimCol=aimLane<0?-1:(int)(x*FvsTrial.COLS/w);}
    public void releaseAim(float x,float y,int w,int h){tap(x,y,w,h);clearAim();}
    public void clearAim(){aimLane=aimCol=-1;}
    void reset(boolean flip){if(flip)trial.flip();else trial.reset();selected=null;removing=false;clearAim();feedbackTime=0;effects.reset();combat.reset();changed.run();}
    public boolean cancelDrag(){if(selected==null&&!removing)return false;selected=null;removing=false;clearAim();changed.run();return true;}
    public void step(float dt){
        feedbackTime=Math.max(0,feedbackTime-dt);waveNotice.step(dt);effects.step(dt);combat.step(dt);
        if(campaign==null)trial.step(dt);else{
            float bankBurst=campaign.bank.burst();campaign.step(dt);
            if(campaign.bank.burst()>bankBurst)sound(CvsSoundCue.STAR_READY);
            musicSample+=dt;
            if(musicSample>=.5f){musicSample=0;if(audio!=null&&!campaign.ended)audio.battleScore(FvsMusicPolicy.pressure(campaign));}
            if(!campaign.ended&&!campaign.concluding()&&announcedWave!=campaign.wave){announcedWave=campaign.wave;waveNotice.show(campaign.wave,FvsCampaignBattle.WAVES);if(audio!=null)audio.play(CvsSoundCue.WAVE);}
        }
        if(audio!=null)audio.playEvents(combat.sounds);else combat.sounds.drain();
        if(++tick%12==0||campaign!=null&&campaign.ended)changed.run();
    }
    static float top(int h){return h*.12f;}
    static float bottom(int h){return h*.95f;}
    static float laneHeight(int h){return (bottom(h)-top(h))/FvsTrial.LANES;}
    static float laneY(float lane,int h){return top(h)+lane*laneHeight(h);}
    static int laneAt(float x,float y,int w,int h){
        if(w<=0||h<=0||!Float.isFinite(x)||!Float.isFinite(y)||x<0||x>=w||y<top(h)||y>=bottom(h))return -1;
        return Math.min(FvsTrial.LANES-1,(int)((y-top(h))/laneHeight(h)));
    }
    private boolean valid(int lane,int col){
        if(selected==null||lane<0||col<0||col>=FvsTrial.COLS||campaign!=null&&!campaign.canBuy(selected))return false;
        if(role==FvsUnit.Role.DEFENSE){if(col>=FvsTrial.COLS-1||trial.environment.broken[lane][col]>0)return false;}
        // The same pure farm plan is used for preview and committed placement.
        if(campaign!=null&&role==FvsUnit.Role.ATTACK&&campaign.isProducer(selected))return trial.canSpawnFarm(selected,lane);
        return trial.canSpawnAt(selected,role,lane,role==FvsUnit.Role.DEFENSE?col+.5f:FvsTrial.COLS-.25f);
    }
    public void tap(float x,float y,int w,int h){
        if(w<=0||h<=0||campaign!=null&&campaign.ended)return;
        if(collectStar(x,y,w,h))return;
        int lane=laneAt(x,y,w,h);
        if(lane<0)return;
        if(removing){boolean ok=trial.removeAt(lane,x*FvsTrial.COLS/w,campaign==null?null:campaign.role);sound(ok?CvsSoundCue.REMOVE:CvsSoundCue.REJECT);changed.run();return;}
        if(trial.environment.thaw(trial,lane,x*FvsTrial.COLS/w)){effects.thaw(x/w,lane);sound(CvsSoundCue.REMOVE);changed.run();return;}
        if(selected==null)return;
        int col=(int)(x*FvsTrial.COLS/w);
        feedbackLane=lane;feedbackCol=role==FvsUnit.Role.DEFENSE?col:FvsTrial.COLS-1;feedbackTime=.35f;
        feedbackOk=valid(lane,col)&&(campaign==null?trial.spawn(selected,role,lane,col):campaign.buy(selected,lane,col));
        effects.placement((feedbackCol+.5f)/FvsTrial.COLS,lane,FvsUi.accent(selected.faction),feedbackOk);
        if(feedbackOk){selected=null;clearAim();}
        sound(feedbackOk?CvsSoundCue.PLACE:CvsSoundCue.REJECT);changed.run();
    }
    private boolean collectStar(float x,float y,int w,int h){
        return collectAlong(x,y,x,y,w,h);
    }
    @Override public boolean collectAlong(float x0,float y0,float x1,float y1,int w,int h){
        if(campaign==null||w<=0||h<=0||campaign.ended)return false;
        float lane=laneHeight(h),top=top(h);
        int count=0;float pan=0;
        FvsCampaignBattle.Star star;
        while((star=campaign.takeStarAlong(x0/w,(y0-top)/lane,x1/w,(y1-top)/lane))!=null){
            float x=star.displayX(),y=star.displayLane();
            effects.star(x,y,25);pan+=2*x-1;count++;
        }
        if(count==0)return false;
        if(audio!=null)audio.play(CvsSoundCue.COLLECT,pan/count);
        changed.run();return true;
    }
    public void draw(Canvas c,int w,int h,float alpha){
        if(w<=0||h<=0)return;
        float top=top(h),bottom=bottom(h);
        float laneHeight=laneHeight(h),cell=w/(float)FvsTrial.COLS;
        battlefield.surroundings(c,trial,w,h,top,bottom);
        for(int r=0;r<FvsTrial.LANES;r++){
            float y=laneY(r+.5f,h);
            battlefield.lane(c,trial,w,laneY(r,h),laneY(r+1,h),r);
            environmentArt.lane(c,trial.environment,r,w,laneY(r,h),laneY(r+1,h),cell,trial.clock);
        }
        battlefield.endpoints(c,trial,w,top,bottom,cell);
        for(int r=0;r<FvsTrial.LANES;r++){
            float y=laneY(r+.5f,h);
            if(selected!=null){
                int tint=FvsUi.accent(selected.faction);
                if(role==FvsUnit.Role.DEFENSE){
                    for(int col=0;col<FvsTrial.COLS-1;col++)if(valid(r,col))fieldUi.cell(c,(col+.5f)*cell,y,cell,laneHeight,tint,false);
                }else if(valid(r,FvsTrial.COLS-1))fieldUi.lane(c,y,w,laneHeight,tint,r==aimLane);
            }
        }
        float scale=Math.min(cell/108f,laneHeight/130f);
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
                // Ordinary units communicate health through their damage rig, not a HUD bar.
                // Keep transient status feedback independent of remaining HP.
                if(a.muted>0||a.slow>0||a.marked>0){p.setColor(a.muted>0?0xffe2a2a3:a.marked>0?0xffe6bc8d:0xff99cee2);c.drawCircle(x+cell*.31f+4*scale,y-108*scale,3*scale,p);}
            }
        }
        environmentArt.overlay(c,trial.environment,w,h,trial.clock);
        if(campaign!=null&&campaign.role==FvsUnit.Role.DEFENSE){
            for(FvsCampaignBattle.Star star:campaign.stars){
                float xx=star.displayX()*w,yy=laneY(star.displayLane(),h);
                float appear=Math.min(1,star.age*5),fade=star.banked()?1:Math.min(1,star.life*2);
                float pulse=1+.09f*(float)Math.sin(star.age*6);
                FvsStarArt.spinningStar(c,p,starPath,xx,yy,Math.min(cell,laneHeight)*.22f*(.72f+.28f*appear)*pulse,fade,star.age);
            }
        }
        if(selected!=null&&aimLane>=0&&aimCol>=0){
            boolean ok=valid(aimLane,aimCol);int tint=ok?FvsUi.accent(selected.faction):0xffe6958b;
            float x=(role==FvsUnit.Role.DEFENSE?aimCol+.5f:FvsTrial.COLS-.25f)*cell,y=laneY(aimLane+.5f,h);
            if(role==FvsUnit.Role.DEFENSE||!ok)fieldUi.cell(c,x,y,cell,laneHeight,tint,true);
            if(ok){int ghost=c.saveLayerAlpha(0,0,w,h,135);art.draw(c,selected,role,x,y+laneHeight*.32f,scale,0,FvsMotion.Clip.IDLE,0);c.restoreToCount(ghost);}
        }
        if(feedbackTime>0&&feedbackLane>=0)fieldUi.cell(c,(feedbackCol+.5f)*cell,laneY(feedbackLane+.5f,h),cell,laneHeight,feedbackOk?0xffa4e0b7:0xffe6958b,true);
        combat.draw(c,w,h);
        effects.draw(c,w,h);
        if(campaign!=null&&!campaign.ended&&!campaign.concluding())waveNotice.draw(c,w,h);
    }
}
