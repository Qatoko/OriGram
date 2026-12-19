package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.Button;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The origin is at the player's launch pads. Both free and paid units use these lanes. */
final class CvsRaidScene implements OriGramGameView.Scene {
    private static final String[] GLYPHS={"•","+","◆","»","×","★"};
    private static final int[] TONES={0xff95bed3,0xff8ad9b7,0xffda897d,0xffc7b1ee,0xffffcc83,0xffdd9dba};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final CvsRaid raid;
    private final TextView status;
    final Button[] buttons=new Button[8];
    private final CvsAudio audio;
    private final Runnable done;
    private int selected,tick;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    CvsRaidScene(CvsRaid raid,TextView status,CvsAudio audio,Runnable done){
        this.raid=raid;this.audio=audio;this.done=done;this.status=status;
        p.setTextAlign(Paint.Align.CENTER);
    }
    void select(int i){selected=i;audio.play(CvsSoundCue.SELECT);update();}
    void update(){
        status.setText(text("pvs_traffic")+" "+raid.traffic+"   ·   "+raid.wave+"/"+raid.waves+
            (raid.producing()?"  "+(int)Math.ceil(raid.nextWave)+" "+text("pvs_seconds"):"  ■")+
            "\n"+text("pvs_breach")+" "+raid.points+"/"+raid.goal+"   ·   "+text("pvs_lanes")+" "+raid.distinct()+"/"+(raid.mission<=2?2:3));
        for(int i=0;i<buttons.length;i++){
            Button button=buttons[i];if(button==null)continue;
            button.setTextColor(selected==i?0xffffda8b:0xffe6edf0);
            if(i>=6){
                CvsAbilityState skill=i==6?raid.surge:raid.silence;
                button.setText(text(i==6?"pvs_surge":"pvs_silence")+(skill.ready()?"":" · "+(int)Math.ceil(skill.remaining())));
                button.setEnabled(skill.ready());
            }else button.setEnabled(raid.traffic>=CvsRaid.UNITS[i].cost&&(i!=1||raid.producing()));
            button.setAlpha(button.isEnabled()?1:.5f);
        }
    }
    public void step(float dt){
        if(raid.ended())return;
        int wave=raid.wave,points=raid.points;
        raid.step(dt);
        if(raid.ended()){done.run();return;}
        if(wave!=raid.wave)audio.play(CvsSoundCue.WAVE);
        if(points!=raid.points)audio.play(CvsSoundCue.COLLECT);
        if(++tick%30==0){
            update();
            audio.raidScore(raid.producing()?raid.wave==1?0:1:2);
        }
    }
    public void tap(float x,float y,int width,int height){
        if(width<=0||x<0||x>=width)return;
        int lane=(int)(5*x/width);
        boolean ok=selected>=6?raid.cast(lane,selected==7):raid.deploy(lane,selected);
        if(ok&&selected>=6)selected=0;
        audio.play(ok?CvsSoundCue.PLACE:CvsSoundCue.REJECT);update();
    }
    private void box(Canvas c,float x,float y,float w,float h,int color){
        p.setColor(color);c.drawRoundRect(x-w,y-h,x+w,y+h,h*.4f,h*.4f,p);
    }
    public void draw(Canvas c,int w,int h,float alpha){
        float lane=w/5f,step=h/11f,s=Math.min(lane*.31f,step*.43f);
        for(int r=0;r<5;r++){
            float x=(r+.5f)*lane;
            box(c,x,h*.5f,lane*.48f,h*.495f,raid.rush[r]>0?0xff3d4149:0xff213339);
            box(c,x,h-step*.28f,lane*.44f,step*.15f,raid.launch[r]>0?0xff47565b:0xffdcaf79);
            box(c,x,step*.34f,lane*.44f,step*.17f,raid.delivered[r]?0xff82d7af:0xff47645c);
            for(int j=0;j<3;j++){
                float y=h-step*(.5f+CvsRaid.position(j));
                if(raid.building==r&&raid.slot==j){
                    box(c,x,y,s,s,0xff385354);
                    box(c,x,y,s*(1-raid.construction/2.5f),s*.1f,0xffffce8c);
                }
                CvsRaid.Guard g=raid.guards[r][j];
                if(g.hp<=0)continue;
                box(c,x,y,s,s,g.hit>0?0xffffdfbf:g.jam>0?0xff747690:g.type==2?0xff90b8e4:0xff80cbb2);
                p.setTextSize(s*1.35f);p.setColor(0xff192328);
                c.drawText(g.type==0?"✎":g.type==1?"▥":"≈",x,y+s*.42f,p);
                box(c,x,y-s*1.18f,s*g.hp/(g.type==1?175f:g.type==2?88f:100f),s*.07f,0xffa3e6ce);
            }
        }
        for(int i=0;i<raid.bots.length;i++){
            CvsRaid.Bot b=raid.bots[i];if(b.hp<=0)continue;
            float x=(b.lane+.5f+(i%3-1)*.16f)*lane;
            float y=h-step*(.5f+b.previous+(b.x-b.previous)*alpha);
            float walk=(float)Math.sin(raid.clock*10+i)*s*.13f;
            int color=b.hit>0?0xffffeee1:TONES[b.unit.ordinal()];
            box(c,x-s*.4f,y+s*.8f+walk,s*.19f,s*.24f,color);
            box(c,x+s*.4f,y+s*.8f-walk,s*.19f,s*.24f,color);
            box(c,x,y,s*.81f,s*.72f,color);
            box(c,x,y-s*.45f,s*.5f,s*.1f,0xff192328);
            p.setTextSize(s);p.setColor(0xff192328);c.drawText(GLYPHS[b.unit.ordinal()],x,y+s*.48f,p);
            box(c,x,y-s*.93f,s*.78f*b.hp/b.unit.hp,s*.065f,0xfff0cc99);
        }
    }
}
