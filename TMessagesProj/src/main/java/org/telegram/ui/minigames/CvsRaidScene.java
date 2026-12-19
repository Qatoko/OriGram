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
    void setBackdrop(CvsBattleBackdrop value){backdrop=value;}
    private final CvsWifiArt wifiArt=new CvsWifiArt();
    private final CvsLootArt lootArt=new CvsLootArt();
    static final int REMOVE=8;
    final CvsRaid raid;
    private final CvsRoster.Fighter[] allies;
    CvsHudButton removeButton;
    CvsWifiReservoirView reservoir;
    private float lastAlpha;
    private final TextView status;
    final Button[] buttons=new Button[8];
    private final CvsAudio audio;
    private final Runnable done;
    private int selected=-1,tick;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    CvsRaidScene(CvsRaid raid,CvsRoster.Fighter[] allies,TextView status,CvsAudio audio,Runnable done){
        this.raid=raid;this.allies=allies;this.audio=audio;this.done=done;this.status=status;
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
            }else button.setEnabled(raid.wifi>=CvsRaid.UNITS[i].cost&&(i!=1||raid.producing()));
            button.setAlpha(button.isEnabled()?1:.5f);
        }
    }
    public void step(float dt){
        if(raid.loot.step(dt))audio.play(CvsSoundCue.EYE);
        int wave=raid.wave,points=raid.points;
        raid.stepRealTime(dt);wifiArt.step(dt,raid.wifi);
        if(raid.loot.takeDropSound())audio.play(CvsSoundCue.EYE_DROP);
        if(reservoir!=null)reservoir.refresh();
        long cues=raid.sounds.drain();
        if(cues!=0)audio.playBatch(cues);
        if(raid.ended()){if(!raid.loot.flying())done.run();return;}
        if(wave!=raid.wave)audio.play(CvsSoundCue.WAVE);
        if(points!=raid.points)audio.play(CvsSoundCue.WAVE_CLEAR);
        if(++tick%30==0){
            update();
            audio.raidScore(raid.producing()?raid.wave==1?0:1:2);
        }
    }
    public void tap(float x,float y,int width,int height){
        int lane=CvsRaid.laneAt(x,y,width,height);
        if(lane<0||selected<0)return;
        boolean removing=selected==REMOVE;
        boolean ok=removing?raid.remove(raid.botAt(x,y,width,height,lastAlpha)):
                selected>=6?raid.cast(lane,selected==7):raid.deploy(lane,selected);
        if(ok&&selected>=6)selected=-1;
        wifiArt.step(0,raid.wifi);
        audio.play(ok?(removing?CvsSoundCue.REMOVE:CvsSoundCue.PLACE):CvsSoundCue.REJECT);update();
    }
    private void box(Canvas c,float x,float y,float w,float h,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRoundRect(x-w,y-h,x+w,y+h,h*.4f,h*.4f,p);
    }
    public void draw(Canvas c,int w,int h,float alpha){
        int band=CvsRaid.hudHeight(w);
        if(w<=0||h<=2*band)return;
        if(backdrop!=null)backdrop.draw(c,w,h);
        h-=2*band;lastAlpha=alpha;
        int save=c.save();c.translate(0,band);
        float lane=w/5f,step=h/11f,s=Math.min(lane*.31f,step*.43f);
        for(int r=0;r<5;r++){
            float x=(r+.5f)*lane;
            box(c,x,h*.5f,lane*.48f,h*.495f,raid.rush[r]>0?0xff3d4149:backdrop==null?0xff213339:0x9c213339);
            boolean ready=selected>=0&&selected<6&&raid.launch[r]<=0&&raid.wifi>=CvsRaid.UNITS[selected].cost;
            box(c,x,h-step*.28f,lane*.44f,step*.15f,raid.launch[r]>0?0xff47565b:ready?0xffffda8b:0xff8a7760);
            box(c,x,step*.34f,lane*.44f,step*.17f,raid.delivered[r]?0xff82d7af:0xff47645c);
            for(int j=0;j<3;j++){
                float y=h-step*(.5f+CvsRaid.position(j));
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
                    float target=h-step*(.5f+g.aim);
                    float v=CvsSkeleton.lerp(target,y,g.attack/.24f);
                    if(g.type==0)box(c,x,v,s*.29f,s*.18f,tint);
                    else if(g.type==1)box(c,x,v,s*.47f,s*.08f,0xfffbdb96);
                    else {p.setColor(tint);c.drawCircle(x,v,s*.22f,p);box(c,x,v,s*.09f,s*.3f,0xffd9efff);}
                }
            }
        }
        for(int i=0;i<raid.bots.length;i++){
            CvsRaid.Bot b=raid.bots[i];if(b.hp<=0&&b.death<=0)continue;
            float x=CvsRaid.botX(i,b,lane);
            float pos=CvsSkeleton.lerp(b.previous,b.x,alpha);
            float y=CvsRaid.botY(pos,h);
            CvsBattleModel.EnemyKind kind=b.unit.model();
            float size=CvsRaid.botSize(b,pos,lane,h);
            float fall=b.hp>0?0:1-b.death/.48f;
            float phase=CvsPortraitMotion.phase(pos*86,CvsEnemyMotion.forKind(kind));
            int local=c.save();c.translate(x,y+size*.84f);c.scale(size/41,size/41);
            float reveal=CvsSpawnMotion.reveal(kind,b.spawnAge,b.hp<=0||b.hit>0);
            if(reveal<1)c.clipRect(-75,-108*reveal,75,15);
            rig.bot(c,kind,CvsCharacterRig.View.BACK,raid.clock+i,phase,b.x>b.previous?1:0,
                    b.attack/.24f,b.hp>0?b.hit/.24f:0,fall,CvsDamageArt.stage(b.hp,b.unit.hp),b.armLossAge,false,true,
                     (int)(255*CvsDamageArt.bodyOpacity(fall)*(.55f+.45f*reveal)),b.hitSide,b.hitSide,allies[b.unit.ordinal()],b.limbs);
            c.restoreToCount(local);
            if(selected==REMOVE&&b.hp>0){
                p.setStyle(Paint.Style.STROKE);p.setColor(0xffe99490);p.setStrokeWidth(Math.max(1,w/420f*1.3f));
                c.drawOval(x-size,y-size,x+size,y+size,p);p.setStyle(Paint.Style.FILL);
            }
            if(b.signal>0)CvsWifiArt.signal(c,p,x,y-size*(3-b.signal*2),size*1.25f,1-b.signal/.65f,Math.min(1,b.signal*4));
        }
        c.restoreToCount(save);
        wifiArt.draw(c,w*.5f,h+band*1.5f,w/420f);
        lootArt.draw(c,raid.loot,null,w,band,h);
    }
}
