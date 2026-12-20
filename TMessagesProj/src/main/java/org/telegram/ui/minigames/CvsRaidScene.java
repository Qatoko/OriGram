package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.Button;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The origin is at the player's launch pads. Both free and paid units use these lanes. */
final class CvsRaidScene implements OriGramGameView.Scene {
    private final CvsCharacterRig rig=new CvsCharacterRig();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private CvsBattleBackdrop backdrop;
    private final CvsCourtyardArt courtyard=new CvsCourtyardArt();
    void setBackdrop(CvsBattleBackdrop value){backdrop=value;}
    private final CvsWifiArt wifiArt=new CvsWifiArt();
    private final CvsLootArt lootArt=new CvsLootArt();
    static final int REMOVE=8;
    final CvsRaid raid;
    private final CvsRoster.Fighter[] allies;
    CvsHudButton removeButton;
    FvsModeGlow modeGlow;
    CvsWifiReservoirView reservoir;
    private float lastAlpha;
    private final TextView status;
    final Button[] buttons=new Button[8];
    private final CvsAudio audio;
    private final FvsWaveNotice waveNotice=new FvsWaveNotice();
    private final CvsFinishDelay finishDelay=new CvsFinishDelay();
    private int announcedWave;
    private final Runnable done;
    private int selected=-1,tick;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    CvsRaidScene(CvsRaid raid,CvsRoster.Fighter[] allies,TextView status,CvsAudio audio,Runnable done){
        this.raid=raid;this.allies=allies;this.audio=audio;this.done=done;this.status=status;
        courtyard.setLocation(CvsLocation.attack(raid.mission));
        wifiArt.step(0,raid.wifi);
    }
    void select(int i){selected=selected==i?-1:i;audio.play(CvsSoundCue.SELECT);update();}
    @Override public boolean cancelDrag(){
        if(selected<0)return false;
        selected=-1;update();return true;
    }
    boolean drainWifi(){
        if(!raid.drainWifi())return false;
        wifiArt.step(0,raid.wifi);
        audio.play(CvsSoundCue.WIFI_COLLECT);update();return true;
    }
    void update(){
        if(modeGlow!=null)modeGlow.setTint(finishDelay.ready()?0:selected==REMOVE?FvsModeGlow.REMOVE:selected>=0&&selected<6?FvsUi.accent(raid.route.mentor):0);
        if(reservoir!=null)reservoir.refresh();
        if(removeButton!=null)removeButton.setSelected(selected==REMOVE);
        status.setText(raid.wave+"/"+raid.waves+
            (raid.producing()?"  "+CvsRaid.realSeconds(raid.nextWave)+" "+text("pvs_seconds"):"  ■")+
            "\n"+text("pvs_breach")+" "+raid.points+"/"+raid.goal+"   ·   "+text("pvs_lanes")+" "+raid.distinct()+"/"+(raid.mission<=2?2:3));
        for(int i=0;i<buttons.length;i++){
            Button button=buttons[i];if(button==null)continue;
            button.setTextColor(selected==i?0xffffda8b:0xffe6edf0);
            if(i>=6){
                CvsAbilityState skill=i==6?raid.surge:raid.silence;
                button.setText(text(i==6?"pvs_surge":"pvs_silence")+(skill.ready()?"":" · "+CvsRaid.realSeconds(skill.remaining())));
                button.setEnabled(skill.ready());
            }else button.setEnabled(raid.wifi>=CvsRaid.UNITS[i].cost);
            button.setAlpha(button.isEnabled()?1:.5f);
        }
    }
    public void step(float dt){
        if(raid.loot.step(dt))audio.play(CvsSoundCue.EYE);
        waveNotice.step(dt);
        int points=raid.points;
        raid.stepRealTime(dt);wifiArt.step(dt,raid.wifi);
        if(raid.loot.takeDropSound())audio.play(CvsSoundCue.EYE_DROP,raid.loot.dropPan());
        if(reservoir!=null)reservoir.refresh();
        audio.playEvents(raid.sounds);
        if(raid.ended()){
            finishDelay.step(dt);
            if(finishDelay.ready()&&!raid.loot.flying())done.run();
            return;
        }
        if(announcedWave!=raid.wave){announcedWave=raid.wave;waveNotice.show(raid.wave,raid.waves);audio.play(CvsSoundCue.WAVE);}
        if(points!=raid.points)audio.play(CvsSoundCue.WAVE_CLEAR);
        if(++tick%30==0){
            update();
            audio.raidScore(raid.producing()?raid.wave==1?0:1:2);
        }
    }
    public void tap(float x,float y,int width,int height){
        int lane=CvsRaidGeometry.laneAt(x,y,width,height);
        if(lane<0||selected<0||finishDelay.ready())return;
        boolean removing=selected==REMOVE;
        boolean ok=removing?raid.remove(CvsRaidGeometry.botAt(raid,x,y,width,height,lastAlpha),raid.ended()):
                selected>=6?raid.cast(lane,selected==7):raid.deploy(lane,selected);
        if(ok&&selected>=6)selected=-1;
        wifiArt.step(0,raid.wifi);
        audio.play(ok?(removing?CvsSoundCue.REMOVE:CvsSoundCue.PLACE):CvsSoundCue.REJECT);update();
    }
    private void box(Canvas c,float x,float y,float w,float h,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRoundRect(x-w,y-h,x+w,y+h,h*.4f,h*.4f,p);
    }
    public void draw(Canvas c,int w,int h,float alpha){
        float band=CvsRaidGeometry.band(h);
        if(w<=0||CvsRaidGeometry.field(h)<=0)return;
        courtyard.surroundings(c,w,h,0,w,band,h-CvsRaidGeometry.bottomBand(h),raid.route,false);
        lastAlpha=alpha;
        float lane=CvsRaidGeometry.laneHeight(h),step=w/11f,s=Math.min(lane*.40f,step*.43f);
        for(int r=0;r<5;r++){
            courtyard.lane(c,0,w,CvsRaidGeometry.y(r,h),CvsRaidGeometry.y(r+1,h),r,false,true,false);
            if(raid.rush[r]>0)box(c,w*.5f,CvsRaidGeometry.y(r+.5f,h),w*.495f,lane*.48f,0x386fd9c3);
        }
        for(int r=0;r<5;r++){
            float y=CvsRaidGeometry.y(r+.5f,h);
            boolean ready=selected>=0&&selected<6&&raid.canDeploy(r,selected);
            if(ready)courtyard.placement(c,w-step*.5f,y,step,lane);
            courtyard.launch(c,w-step*.28f,y,step*.15f,lane*.40f,ready,raid.launch[r]>0,false,false);
            courtyard.launch(c,step*.34f,y,step*.17f,lane*.40f,false,false,raid.delivered[r],true);
            for(int j=0;j<3;j++){
                float x=CvsRaidGeometry.x(CvsRaid.position(j),w);
                if(raid.building==r&&raid.slot==j){
                    box(c,x,y,s,s,0xff385354);
                    box(c,x,y,s*CvsSkeleton.clamp01(1-raid.construction/CvsRaid.BUILD_TIME),s*.1f,0xffffce8c);
                }
                CvsRaid.Guard g=raid.guards[r][j];
                if(g.hp<=0&&g.death<=0)continue;
                int tint=g.jam>0?0xff747690:g.type==2?0xff90b8e4:g.type==CvsRaid.BLOGGER?0xffe6c46c:0xff80cbb2;
                float fall=g.hp>0?0:1-g.death/.48f;
                int local=c.save();c.translate(x,y+s*.84f);c.scale(s/36,s/36);
                if(g.hp>0){float prepare=g.readiness.preparing();c.rotate(prepare*(float)Math.sin(raid.clock*5+r+j)*4);c.translate(0,-2.5f*prepare);}
                rig.fighter(c,g.role(),CvsCharacterRig.View.FRONT,null,tint,raid.clock+r+j,
                        g.attack/.24f,g.hp>0?g.hit/.22f:0,fall,0,(int)(255*CvsDamageArt.bodyOpacity(fall)),g.hitSide,g.hp/(float)CvsRaid.guardHealth(g.type));
                c.restoreToCount(local);
                if(g.hp>0&&g.signal>0){
                    // Brief star pulse above the Blogger; no enemy balance display.
                    float t=1-g.signal/.9f,cy=y-s*(1.55f+t*.7f);
                    p.setColor(((int)(220*(1-t))<<24)|0x00ffdb82);
                    float rad=s*.24f*(1+.2f*t);
                    c.drawLine(x-rad,cy,x+rad,cy,p);c.drawLine(x,cy-rad,x,cy+rad,p);
                    c.drawCircle(x,cy,rad*.55f,p);
                }
                if(g.attack>0){
                    float target=CvsRaidGeometry.x(g.aim,w);
                    float v=CvsSkeleton.lerp(target,x,g.attack/.24f);
                    if(g.type==0)box(c,v,y-s*.45f,s*.29f,s*.18f,tint);
                    else if(g.type==1)box(c,v,y-s*.45f,s*.47f,s*.08f,0xfffbdb96);
                    else {p.setColor(tint);c.drawCircle(v,y-s*.45f,s*.22f,p);box(c,v,y-s*.45f,s*.3f,s*.09f,0xffd9efff);}
                }
            }
        }
        for(int i=0;i<raid.bots.length;i++){
            CvsRaid.Bot b=raid.bots[i];if(b.hp<=0&&b.death<=0)continue;
            float pos=CvsSkeleton.lerp(b.previous,b.x,alpha);
            float x=CvsRaidGeometry.x(pos,w),y=CvsRaidGeometry.botY(i,b,h);
            CvsBattleModel.EnemyKind kind=b.unit.model();
            float size=CvsRaidGeometry.botSize(b,pos,w,h);
            float fall=b.hp>0?0:1-b.death/.48f;
            float phase=CvsPortraitMotion.phase(pos*86,CvsEnemyMotion.forKind(kind));
            int local=c.save();c.translate(x,y+size*.84f);c.scale(size/41,size/41);
            float reveal=CvsSpawnMotion.reveal(kind,b.spawnAge,b.hp<=0||b.hit>0);
            if(reveal<1)c.clipRect(-75,-108*reveal,75,15);
            rig.bot(c,kind,CvsCharacterRig.View.FRONT,raid.clock+i,phase,b.x>b.previous?1:0,
                    b.attack/.24f,b.hp>0?b.hit/.24f:0,fall,CvsDamageArt.stage(b.hp,b.unit.hp),b.armLossAge,false,true,
                     (int)(255*CvsDamageArt.bodyOpacity(fall)*(.55f+.45f*reveal)),b.hitSide,b.hitSide,allies[b.unit.ordinal()],b.limbs);
            c.restoreToCount(local);
            if(selected==REMOVE&&b.hp>0){
                p.setStyle(Paint.Style.STROKE);p.setColor(0xffe99490);p.setStrokeWidth(Math.max(1,w/420f*1.3f));
                c.drawOval(x-size,y-size,x+size,y+size,p);p.setStyle(Paint.Style.FILL);
            }
            if(b.signal>0)CvsWifiArt.signal(c,p,x,y-size*(3-b.signal*2),size*1.25f,1-b.signal/.65f,Math.min(1,b.signal*4));
        }
        wifiArt.draw(c,w*.85f,h-CvsRaidGeometry.bottomBand(h)*.5f,Math.min(w/420f,h/300f));
        lootArt.drawRaidHorizontal(c,raid.loot,w,h);
        waveNotice.draw(c,w,h);
    }
}
