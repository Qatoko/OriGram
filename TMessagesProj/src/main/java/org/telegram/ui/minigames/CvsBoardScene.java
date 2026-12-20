package org.telegram.ui.minigames;

import android.graphics.Canvas;

/** Vertical battle scene: simulation, input and rendering. */
final class CvsBoardScene implements OriGramGameView.Scene {
    private final CvsBoardGeometry board = new CvsBoardGeometry();
    final CvsBattleModel battle;
    private final CvsBattleInput input = new CvsBattleInput();
    private final CvsResourceArt resourceArt = new CvsResourceArt();
    private final CvsPortraitArt portraitArt=new CvsPortraitArt();
    private Runnable onChanged;
    private final CvsLootArt lootArt=new CvsLootArt();
    private CvsAudio audio;
    private final FvsWaveNotice waveNotice=new FvsWaveNotice();
    private final CvsFinishDelay finishDelay=new CvsFinishDelay();
    boolean resultReady(){return !battle.running()&&finishDelay.ready();}
    private CvsStarFlightView starFlights;
    void setStarFlights(CvsStarFlightView value) { starFlights=value; }
    void setAudio(CvsAudio value) { audio=value; }
    private void sound(CvsSoundCue cue) { if(audio!=null) audio.play(cue); }
    private final CvsRoster.Fighter[] team;
    private float previousTime;
    private float time;
    private int selected = -1;
    private float feedbackAge = 99;
    private boolean placementAccepted;
    private int dragSlot=-1, dragCell=-1;
    private boolean aiming;
    private int aimCell=-1,castCell=-1;
    private float castAge=99;
    void setHorizontal(boolean value){board.setHorizontal(value);}
    void setHudHeight(int height){board.setHudHeight(height);}
    void setBottomHudHeight(int height){board.setBottomHudHeight(height);}

    boolean beginDrag(int slot) {
        if(!battle.canPlace(slot))return false;
        aiming=false;aimCell=-1;
        input.cancel();
        dragSlot=slot;dragCell=-1;
        sound(CvsSoundCue.SELECT);
        changed();
        return true;
    }

    void moveDrag(float x,float y,int width,int height) {
        if(dragSlot<0)return;
        board.resize(width,height);
        dragCell=board.hit(x,y);
    }

    @Override public boolean cancelDrag() {
        if(dragSlot<0&&!aiming)return false;
        aiming=false;aimCell=-1;
        dragSlot=dragCell=-1;
        changed();
        return true;
    }

    void finishDrag(float x,float y,int width,int height) {
        if(dragSlot<0)return;
        moveDrag(x,y,width,height);
        int slot=dragSlot,cell=dragCell;
        dragSlot=dragCell=-1;
        if(cell>=0 && battle.canPlaceAt(cell/CvsBoardGeometry.COLS,cell%CvsBoardGeometry.COLS,slot)) {
            selected=cell;
            placementAccepted=battle.place(cell/CvsBoardGeometry.COLS,cell%CvsBoardGeometry.COLS,slot);
            feedbackAge=0;
            if(placementAccepted)sound(CvsSoundCue.PLACE);
        }
        changed();
    }

    CvsBoardScene(CvsRoster.Fighter[] team) { this(team,null); }
    CvsBoardScene(CvsRoster.Fighter[] team,CvsStoryLevel story){this(team,story,CvsBattleUpgrades.NONE);}
    CvsBoardScene(CvsRoster.Fighter[] team,CvsStoryLevel story,CvsBattleUpgrades upgrades) {this(team,story,upgrades,0);}
    CvsBoardScene(CvsRoster.Fighter[] team,CvsStoryLevel story,CvsBattleUpgrades upgrades,int mode) {
        this(team,story,upgrades,mode,null);
    }
    CvsBoardScene(CvsRoster.Fighter[] team,CvsStoryLevel story,CvsBattleUpgrades upgrades,int mode,CvsRoute route) {
        this.team = team.clone();
        portraitArt.setRoute(route);
        portraitArt.setLocation(CvsLocation.defense(story));
        CvsBattleModel.Kind[] kinds = new CvsBattleModel.Kind[team.length];
        for (int i = 0; i < team.length; i++) kinds[i] = CvsBattleModel.Kind.valueOf(team[i].role.name());
        battle = new CvsBattleModel(kinds,System.nanoTime());
        if(story!=null)battle.enableStory(story,upgrades,route);
        else {
            battle.enableLevel(mode==0);
            battle.level.endless=mode==1;
            if(mode==2)for(CvsBattleModel.Sweep sweep:battle.sweeps)sweep.used=true;
            if(mode==3){battle.fog=true;battle.fogEdge=3;battle.balance=350;}
        }
    }

    void togglePower(int index){
        if(aiming&&battle.power==index){cancelDrag();return;}
        if(!battle.powers[index].ready())return;
        battle.power=index;
        if(!battle.canThrottle())return;
        dragSlot=dragCell=-1;input.cancel();
        aiming=true;aimCell=-1;selected=-1;
        sound(CvsSoundCue.SELECT);changed();
    }
    @Override public boolean targeting(){return aiming;}
    @Override public void aim(float x,float y,int width,int height){
        if(!aiming)return;
        board.resize(width,height);
        int hit=board.hit(x,y);
        aimCell=hit>=0&&battle.activeLane(hit/CvsBoardGeometry.COLS)?hit:-1;
    }
    @Override public void clearAim(){aimCell=-1;}
    @Override public void releaseAim(float x,float y,int width,int height){
        if(!aiming)return;
        aim(x,y,width,height);
        int cell=aimCell;
        aimCell=-1;
        if(cell>=0&&battle.activateThrottle(cell/CvsBoardGeometry.COLS,cell%CvsBoardGeometry.COLS)){
            aiming=false;castCell=cell;castAge=0;
            if(audio!=null)audio.playEvents(battle.sounds);else battle.sounds.drain();
        }else sound(CvsSoundCue.REJECT);
        changed();
    }

    void setActiveFighter(int index) {
        if(index<0 || index>=team.length) return;
        aiming=false;aimCell=-1;
        sound(input.select(battle,index)?CvsSoundCue.SELECT:CvsSoundCue.REJECT);
        changed();
    }

    void setRemoving(boolean value) {
        aiming=false;aimCell=-1;
        if(input.removing()!=value) sound(CvsSoundCue.SELECT);
        input.setRemoving(value);
        changed();
    }
    boolean isRemoving() { return input.removing(); }
    int modeTint(){return isRemoving()?FvsModeGlow.REMOVE:activeFighter()>=0?FvsUi.FREEDOM:0;}
    int activeFighter() { return dragSlot>=0?dragSlot:input.fighter(); }
    void setOnChanged(Runnable listener) { onChanged = listener; }
    private void changed() { if (onChanged != null) onChanged.run(); }
    boolean depositStars(){if(!battle.depositStars())return false;sound(CvsSoundCue.SELECT);changed();return true;}
    boolean startBank(){if(!battle.startBank())return false;sound(CvsSoundCue.SELECT);changed();return true;}
    boolean claimBank(){if(!battle.claimBank())return false;sound(CvsSoundCue.COLLECT);changed();return true;}

    @Override public void step(float seconds) {
        if(battle.loot!=null&&battle.loot.step(seconds))sound(CvsSoundCue.BATTERY);
        if (!battle.running()){
            finishDelay.step(seconds);waveNotice.step(seconds);
            previousTime=time;time+=seconds;feedbackAge=Math.min(99,feedbackAge+seconds);castAge=Math.min(99,castAge+seconds);
            if(starFlights!=null)starFlights.step(seconds);
            if(aiming||dragSlot>=0){aiming=false;aimCell=-1;dragSlot=dragCell=-1;}input.validate(battle);
            changed();return;
        }
        waveNotice.step(seconds);
        previousTime = time;
        time += seconds;
        if(starFlights!=null) starFlights.step(seconds);
        feedbackAge = Math.min(99, feedbackAge + seconds);
        castAge=Math.min(99,castAge+seconds);
        // Only breathing time wraps; battle state uses fixed-step timers.
        if (time >= 120f) { time -= 120f; previousTime -= 120f; }
        int oldWave=battle.level.wave;
        boolean wasPreparing=battle.level.preparing, wasBoss=battle.level.bossStarted;
        battle.step(seconds);
        if(battle.loot!=null&&battle.loot.takeDropSound()&&audio!=null)audio.play(CvsSoundCue.BATTERY_DROP,battle.loot.dropPan());
        input.validate(battle);
        if(!(!wasBoss&&battle.level.bossStarted)&&(oldWave!=battle.level.wave || wasPreparing) && !battle.level.preparing){
            battle.sounds.emit(CvsSoundCue.WAVE);
            waveNotice.show(battle.level.wave,battle.level.waveCount());
        }
        if(audio!=null)audio.playEvents(battle.sounds);else battle.sounds.drain();
        changed();
    }

    void setBackdrop(CvsBattleBackdrop value){portraitArt.setBackdrop(value);}
    @Override public void draw(Canvas canvas, int width, int height, float interpolation) {
        canvas.drawColor(0xff14191e);
        if (width <= 0 || height <= 0) return;
        board.resize(width, height);
        int save = canvas.save();
        canvas.translate(board.offsetX(), board.offsetY());
        canvas.scale(board.scale(), board.scale());
        canvas.clipRect(0, 0, board.designWidth(), board.designHeight());

        float a = CvsSkeleton.clamp01(interpolation);
        float renderTime = previousTime + (time - previousTime) * a;
        portraitArt.setPlacementSlot(activeFighter());
        portraitArt.draw(canvas,board,battle,team,a,renderTime,selected,placementAccepted,feedbackAge,dragSlot,dragCell,aiming,aimCell,castCell,castAge);
        for(CvsBattleModel.Star star:battle.stars)if(star.active)resourceArt.drawStar(canvas,board,star);
        if(battle.loot!=null)lootArt.draw(canvas,battle.loot,board,board.designWidth(),0,0);
        canvas.restoreToCount(save);
        waveNotice.draw(canvas,width,height);
    }

    @Override public boolean collectAlong(float x0,float y0,float x1,float y1,int width,int height) {
        if (aiming || resultReady() || width<=0 || height<=0) return false;
        board.resize(width,height);
        float scale=board.scale(),ox=board.offsetX(),oy=board.offsetY();
        float ax=(x0-ox)/scale,ay=(y0-oy)/scale,bx=(x1-ox)/scale,by=(y1-oy)/scale;
        boolean collected=false;
        float collectPan=0;int collectCount=0;
        for(int i=battle.stars.length-1;i>=0;i--) {
            CvsBattleModel.Star star=battle.stars[i];
            if(!CvsStarMotion.intersects(board,star,ax,ay,bx,by))continue;
            float sx=ox+CvsStarMotion.x(board,star)*scale;
            float sy=oy+CvsStarMotion.y(board,star)*scale;
            if(battle.collect(i,!battle.running())) {
                if(starFlights!=null)starFlights.launch(sx,sy,scale*board.starScale());
                collected=true;
                collectPan+=CvsSoundEvents.clampPan(2*sx/width-1);collectCount++;
            }
        }
        if(collected) {
            if(audio!=null)audio.play(CvsSoundCue.COLLECT,collectPan/Math.max(1,collectCount));
            changed();
        }
        return collected;
    }

    @Override public void tap(float x, float y, int width, int height) {
        if (resultReady()) return;
        if(aiming){releaseAim(x,y,width,height);return;}
        if(collectAlong(x,y,x,y,width,height))return;
        board.resize(width, height);
        int hit = board.hit(x, y);
        if (hit < 0 || !battle.activeLane(hit / CvsBoardGeometry.COLS)) {
            selected = -1;
            input.cancel();
            changed();
            return;
        }
        if(!input.hasAction()){
            if(!battle.running())return;
            if(battle.interact(hit/CvsBoardGeometry.COLS,hit%CvsBoardGeometry.COLS)){
                selected=hit;placementAccepted=true;feedbackAge=0;sound(CvsSoundCue.PLACE);changed();
            }
            return;
        }
        selected = hit;
        int row = hit / CvsBoardGeometry.COLS;
        int col = hit % CvsBoardGeometry.COLS;
        boolean wasRemoving=input.removing();
        if(!battle.running()){
            if(!wasRemoving)return;
            placementAccepted=battle.remove(row,col,true);if(placementAccepted)input.cancel();
        }else placementAccepted = input.apply(battle,row,col);
        feedbackAge = 0;
        sound(!placementAccepted ? CvsSoundCue.REJECT : wasRemoving ? CvsSoundCue.REMOVE : CvsSoundCue.PLACE);
        changed();
    }
}
