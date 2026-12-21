package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Landscape trial: tap a cell to place, or a lane to launch. */
final class FvsTrialScene implements OriGramGameView.Scene {
    final FvsTrial trial;
    final FvsCampaignBattle campaign;
    private final FvsUnitArt art=new FvsUnitArt();
    private final FvsBearArt bearArt=new FvsBearArt();
    private final FvsBattlefieldArt battlefield=new FvsBattlefieldArt();
    private final FvsVectorCache groundCache=new FvsVectorCache(),edgeCache=new FvsVectorCache();
    private final boolean[][] placement=new boolean[FvsTrial.LANES][FvsTrial.COLS];
    private boolean placementDirty=true;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final FvsEnvironmentArt environmentArt=new FvsEnvironmentArt();
    private final FvsFieldUi fieldUi=new FvsFieldUi();
    private final FvsActorIndicators indicators=new FvsActorIndicators();
    private final FvsBattleFeedback effects=new FvsBattleFeedback();
    private final FvsCombatFx combat=new FvsCombatFx();
    private final android.graphics.Path starPath=new android.graphics.Path();
    private int aimLane=-1,aimCol=-1;
    private float aimX=-1;
    private final Runnable changed;
    private FvsUnit selected;
    private boolean removing;
    boolean isRemoving(){return removing;}
    int modeTint(){return removing?FvsModeGlow.REMOVE:selected==null?0:FvsUi.accent(selected.faction);}
    void toggleRemove(){placementDirty=true;removing=!removing;selected=null;clearAim();sound(CvsSoundCue.SELECT);tactile(FvsHaptics.Kind.SELECT);changed.run();}
    private FvsUnit.Role role;
    private int tick,announcedWave;
    private float musicSample;
    private CvsAudio audio;
    private java.util.function.Consumer<FvsHaptics.Kind> haptics;
    void setHaptics(java.util.function.Consumer<FvsHaptics.Kind> value){haptics=value;}
    private void tactile(FvsHaptics.Kind kind){if(haptics!=null)haptics.accept(kind);}
    private void respond(boolean ok,CvsSoundCue cue,float pan){if(audio!=null)audio.play(ok?cue:CvsSoundCue.REJECT,pan);tactile(ok?FvsHaptics.Kind.ACCEPT:FvsHaptics.Kind.REJECT);}
    private final FvsWaveNotice waveNotice=new FvsWaveNotice();
    void setAudio(CvsAudio value){audio=value;}
    private void sound(CvsSoundCue cue){if(audio!=null)audio.play(cue);}
    FvsTrialScene(Runnable changed){this(null,changed);}
    FvsTrialScene(FvsCampaignBattle campaign,Runnable changed){this.campaign=campaign;this.changed=changed;trial=campaign==null?new FvsTrial():campaign.trial;if(campaign==null)trial.setFeedback(combat);else{campaign.setCombatFeedback(combat);campaign.setProductionFeedback((a,amount)->effects.production(a.x/FvsTrial.COLS,a.lane,amount,campaign.role==FvsUnit.Role.ATTACK));campaign.setLootFeedback((a,amount)->effects.loot(a.x/FvsTrial.COLS,a.lane,amount,FvsCurrency.of(campaign.faction)));}}
    boolean isSelected(FvsUnit unit,FvsUnit.Role role){return selected==unit&&this.role==role;}
    void select(FvsUnit unit,FvsUnit.Role role){
        if(!isSelected(unit,role)&&campaign!=null&&!campaign.canBuy(unit)){respond(false,CvsSoundCue.SELECT,0);return;}
        placementDirty=true;removing=false;this.selected=isSelected(unit,role)?null:unit;this.role=role;clearAim();sound(CvsSoundCue.SELECT);tactile(FvsHaptics.Kind.SELECT);changed.run();
    }
    @Override public boolean supportsCollection(){return campaign!=null&&campaign.role==FvsUnit.Role.DEFENSE;}
    public boolean targeting(){return removing||selected!=null;}
    public void aim(float x,float y,int w,int h){aimLane=laneAt(x,y,w,h);aimX=aimLane<0?-1:x*FvsTrial.COLS/w;aimCol=aimLane<0?-1:Math.min(FvsTrial.COLS-1,(int)aimX);}
    public void releaseAim(float x,float y,int w,int h){tap(x,y,w,h);clearAim();}
    public void clearAim(){aimLane=aimCol=-1;aimX=-1;}
    void reset(boolean flip){placementDirty=true;if(flip)trial.flip();else trial.reset();selected=null;removing=false;clearAim();effects.reset();combat.reset();changed.run();}
    public boolean cancelDrag(){if(selected==null&&!removing)return false;selected=null;removing=false;clearAim();changed.run();return true;}
    public void step(float dt){
        placementDirty=true;
        waveNotice.step(dt);effects.step(dt);combat.step(dt);
        if(campaign==null)trial.step(dt);else{
            float bankBurst=campaign.bank.burst();campaign.step(dt);
            if(campaign.bank.burst()>bankBurst)sound(CvsSoundCue.STAR_READY);
            musicSample+=dt;
            if(musicSample>=.5f){musicSample=0;if(audio!=null&&!campaign.ended)audio.battleScore(FvsMusicPolicy.pressure(campaign));}
            if(!campaign.ended&&!campaign.concluding()&&announcedWave!=campaign.wave){announcedWave=campaign.wave;waveNotice.show(campaign.wave,FvsCampaignBattle.WAVES);if(audio!=null)audio.play(CvsSoundCue.WAVE);}
        }
        for(FvsBearPhysics.Blast blast:trial.bearPhysics.blasts)if(blast.soundPending){
            blast.soundPending=false;
            if(audio!=null)audio.play(CvsSoundCue.BLAST,Math.max(-1,Math.min(1,2*blast.x/FvsTrial.COLS-1)));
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
        placementDirty=true;
        if(!targeting()&&collectStar(x,y,w,h))return;
        int lane=laneAt(x,y,w,h);
        if(lane<0)return;
        if(removing){
            float pos=x*FvsTrial.COLS/w;
            FvsTrial.Actor target=trial.removalTarget(lane,pos,campaign==null?null:campaign.role);
            boolean ok=target!=null&&(campaign==null?trial.removeAt(lane,pos,null):campaign.removeAt(lane,pos));
            if(ok)effects.removed(target.x/FvsTrial.COLS,lane);else effects.placement(x/w,lane,FvsModeGlow.REMOVE,false);
            respond(ok,CvsSoundCue.REMOVE,CvsSoundEvents.fieldPan(pos));changed.run();return;
        }
        if(selected==null&&trial.environment.thaw(trial,lane,x*FvsTrial.COLS/w)){effects.thaw(x/w,lane);respond(true,CvsSoundCue.REMOVE,2*x/w-1);changed.run();return;}
        if(selected==null)return;
        int col=(int)(x*FvsTrial.COLS/w);
        float position=role==FvsUnit.Role.DEFENSE?col+.5f:FvsTrial.COLS-.25f;
        boolean ok=valid(lane,col)&&(campaign==null?trial.spawn(selected,role,lane,col):campaign.buy(selected,lane,col));
        effects.placement(position/FvsTrial.COLS,lane,FvsUi.accent(selected.faction),ok);
        if(ok){selected=null;clearAim();}
        respond(ok,CvsSoundCue.PLACE,CvsSoundEvents.fieldPan(position));changed.run();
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
        placementDirty=true;tactile(FvsHaptics.Kind.COLLECT);changed.run();return true;
    }
    private void refreshPlacement(){
        if(!placementDirty||selected==null)return;
        placementDirty=false;
        int first=role==FvsUnit.Role.DEFENSE?0:FvsTrial.COLS-1;
        int last=role==FvsUnit.Role.DEFENSE?FvsTrial.COLS-1:FvsTrial.COLS;
        for(int r=0;r<FvsTrial.LANES;r++)for(int col=first;col<last;col++)placement[r][col]=valid(r,col);
        if(role==FvsUnit.Role.DEFENSE)for(int r=0;r<FvsTrial.LANES;r++)placement[r][FvsTrial.COLS-1]=false;
    }
    private void drawGround(Canvas c,int w,int h,float top,float bottom){
        battlefield.surroundings(c,trial,w,h,top,bottom);
        for(int r=0;r<FvsTrial.LANES;r++)battlefield.lane(c,trial,w,laneY(r,h),laneY(r+1,h),r);
    }
    private void drawScenery(Canvas c,int w,int h,float top,float bottom,float cell){
        // Picture records the static vector paths once, while moving weather stays live.
        int key=trial.environment.active.ordinal()*2+trial.defenders.ordinal();
        boolean cache=android.os.Build.VERSION.SDK_INT>=23||!c.isHardwareAccelerated();
        if(cache){
            if(!groundCache.matches(w,h,key))groundCache.record(w,h,key,layer->drawGround(layer,w,h,top,bottom));
            groundCache.draw(c);
        }else drawGround(c,w,h,top,bottom);
        for(int r=0;r<FvsTrial.LANES;r++)environmentArt.lane(c,trial.environment,r,w,laneY(r,h),laneY(r+1,h),cell,trial.clock);
        if(cache){
            if(!edgeCache.matches(w,h,key))edgeCache.record(w,h,key,layer->battlefield.endpoints(layer,trial,w,top,bottom,cell));
            edgeCache.draw(c);
        }else battlefield.endpoints(c,trial,w,top,bottom,cell);
    }
    public void draw(Canvas c,int w,int h,float alpha){
        if(w<=0||h<=0)return;
        float top=top(h),bottom=bottom(h);
        float laneHeight=laneHeight(h),cell=w/(float)FvsTrial.COLS;
        drawScenery(c,w,h,top,bottom,cell);
        refreshPlacement();
        for(int r=0;r<FvsTrial.LANES;r++){
            float y=laneY(r+.5f,h);
            if(selected!=null){
                int tint=FvsUi.accent(selected.faction);
                if(role==FvsUnit.Role.DEFENSE){
                    for(int col=0;col<FvsTrial.COLS-1;col++)if(placement[r][col])fieldUi.cell(c,(col+.5f)*cell,y,cell,laneHeight,tint,false);
                }else if(placement[r][FvsTrial.COLS-1])fieldUi.lane(c,y,w,laneHeight,tint,r==aimLane);
            }
        }
        float scale=Math.min(cell/108f,laneHeight/130f);
        for(int r=0;r<FvsTrial.LANES;r++)for(FvsTrial.Actor a:trial.actors){
            if(a.lane!=r||a.deathAge>1.5f)continue;
            float x=(CvsSkeleton.lerp(a.previous,a.x,alpha)+FvsSurfaceMotion.windOffset(a.windDirection,a.windRemaining))*cell,y=laneY(r+.5f,h)+laneHeight*.32f;
            if(a.fallen){
                int saved=c.save();
                if(a.fallenAir){
                    float fall=FvsSurfaceMotion.airFall(a.deathAge);
                    c.clipRect(0,laneY(r,h),w,laneY(r+1,h));
                    c.translate(0,fall*laneHeight*1.35f);
                    art.drawActor(c,a,x,y,scale*(1-.18f*fall));
                }else{
                    float sink=FvsSurfaceMotion.iceSink(a.deathAge);
                    c.clipRect(0,laneY(r,h),w,y);
                    c.translate(0,sink*laneHeight*1.12f);
                    art.drawActor(c,a,x,y,scale);
                }
                c.restoreToCount(saved);
                if(!a.fallenAir)environmentArt.iceFall(c,x,y,Math.min(cell,laneHeight),a.deathAge);
            }else{
                boolean onWater=trial.environment.water(r)&&!FvsAirField.flies(a);
                if(a.alive()&&onWater)environmentArt.waterContact(c,x,y,scale,a.motion.gaitWeight(),a.animationTime,a.ice>0);
                int surface=c.save();
                if(a.windRemaining>0)c.rotate(FvsSurfaceMotion.windTilt(a.windDirection,a.windRemaining),x,y);
                float entry=CvsSkeleton.ease(a.animationTime/.21f);
                if(a.alive()&&entry<1){
                    int saved=c.save();
                    c.translate(x,y-laneHeight*.12f*(1-entry));c.scale(.88f+.12f*entry,.80f+.20f*entry);c.translate(-x,-y);
                    art.drawActor(c,a,x,y,scale);c.restoreToCount(saved);
                }else art.drawActor(c,a,x,y,scale);
                c.restoreToCount(surface);
                if(a.alive()&&onWater)environmentArt.waterFront(c,x,y,scale,a.motion.gaitWeight(),a.animationTime,a.ice>0);
                if(a.alive()&&trial.environment.active==FvsEnvironment.Mode.SNOW&&a.ice==0&&!FvsAirField.flies(a))
                    environmentArt.snowContact(c,x,y,scale,a.motion.gaitWeight(),a.motion.gaitPhase());
            }
            if(a.alive()){
                if(a.ice>0)environmentArt.ice(c,x,y,scale,a.ice);
                // Ordinary units communicate health through the damage rig. Meters only show production.
                boolean wifi=campaign!=null&&campaign.role==FvsUnit.Role.ATTACK;
                boolean producing=campaign!=null&&!campaign.concluding()&&a.unit.faction==campaign.faction&&campaign.isProducer(a.unit)&&(!wifi||a.farm);
                indicators.draw(c,a,x,y,scale,producing,wifi);
            }
        }
        for(FvsBearPhysics.Roller r:trial.bearPhysics.rollers){
            float xx=CvsSkeleton.lerp(r.previous,r.x,alpha)*cell;
            float foot=laneY(r.lane+.5f,h)+laneHeight*.32f;
            if(r.wreck)bearArt.wreck(c,xx,foot,scale,r.rotation,r.age,r.movingWreck,r.fuse());
            else{
                float radius=17*scale;
                float drop=1-Math.min(1,r.age/FvsBearPhysics.DROP_TIME);
                float handX=r.origin*cell+FvsBearArt.THROW_X*scale;
                float yy=foot-radius+(FvsBearArt.THROW_Y*scale+radius)*drop*drop;
                bearArt.wheel(c,CvsSkeleton.lerp(xx,handX,drop),yy,radius,r.rotation);
            }
        }
        for(FvsBearPhysics.Blast blast:trial.bearPhysics.blasts)
            bearArt.blast(c,blast.x*cell,laneY(blast.lane+.5f,h),FvsBearPhysics.BLAST_X*cell,
                    FvsBearPhysics.BLAST_LANES*laneHeight,blast.age/FvsBearPhysics.BLAST_LIFE);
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
            boolean ok=placement[aimLane][role==FvsUnit.Role.DEFENSE?aimCol:FvsTrial.COLS-1];int tint=ok?FvsUi.accent(selected.faction):0xffe6958b;
            float x=(role==FvsUnit.Role.DEFENSE?aimCol+.5f:FvsTrial.COLS-.25f)*cell,y=laneY(aimLane+.5f,h);
            if(role==FvsUnit.Role.DEFENSE||!ok)fieldUi.cell(c,x,y,cell,laneHeight,tint,true);
            if(ok){
                float foot=y+laneHeight*.32f,extent=scale*160f;
                int ghost=c.saveLayerAlpha(Math.max(0,x-extent),Math.max(0,foot-extent),Math.min(w,x+extent),Math.min(h,foot+extent*.45f),158);
                art.draw(c,selected,role,x,foot,scale,0,FvsMotion.Clip.IDLE,0);c.restoreToCount(ghost);
            }
            fieldUi.targetMark(c,x,y,cell,laneHeight,tint,ok);
        }
        if(removing&&aimLane>=0){
            FvsTrial.Actor target=trial.removalTarget(aimLane,aimX,campaign==null?null:campaign.role);
            float x=(target==null?aimX:target.x)*cell,y=laneY(aimLane+.5f,h);
            fieldUi.targetMark(c,x,y,cell,laneHeight,FvsModeGlow.REMOVE,target!=null);
        }
        combat.draw(c,w,h);
        effects.draw(c,w,h);
        if(campaign!=null&&!campaign.ended&&!campaign.concluding())waveNotice.draw(c,w,h);
    }
}
