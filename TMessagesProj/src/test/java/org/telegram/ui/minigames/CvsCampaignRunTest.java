package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import static org.junit.Assert.*;
import static org.telegram.ui.minigames.CvsBattleModel.Kind.*;

/** A deterministic route with legal cards and purchases. No scripted damage,
 * balance injection, cooldown skips or forced wave completion. */
public class CvsCampaignRunTest {
    private static final int[] PRIORITY={2,0,4,1,3};
    private static final int[] CROSSING={1,3,2,4,0};
    private static final int[] DIVERSION={3,1,2,4,0};
    private static final CvsBattleModel.Kind[] TEAM={WRITER,BLOGGER,FLOODER,ADMIN,REPOSTER};

    @Test public void canWinAllChapters(){
        CvsCampaignProgress progress=CvsCampaignProgress.empty(CvsCampaign.CHATS);
        for(CvsStoryLevel story:CvsStoryLevel.values()){
            assertTrue(story.available(progress));
            ArrayList<CvsBattleModel.Kind> deck=new ArrayList<>();
            for(CvsBattleModel.Kind kind:TEAM)if(story.includesClass(kind.name()))deck.add(kind);
            if(story==CvsStoryLevel.FINAL_5)deck.add(MINE);
            if(story==CvsStoryLevel.NIGHT_9||story==CvsStoryLevel.WATER_7||story==CvsStoryLevel.FINAL_6)deck.add(PIERCER);
            if(story==CvsStoryLevel.FINAL_6){deck.remove(REPOSTER);deck.add(MINE);}
            CvsBattleModel b=new CvsBattleModel(deck.toArray(new CvsBattleModel.Kind[0]));
            b.enableStory(story,CvsBattleUpgrades.from(progress));
            for(int i=0;i<30000&&b.running();i++){
                b.step(1f/60);
                if(i%30==0)play(b,story);
            }
            assertEquals(story.name(),CvsLevel.Result.WON,b.level.result);
            progress=progress.complete(story.number,story.batteries,Collections.emptyMap());
            for(CvsUpgrade u:new CvsUpgrade[]{CvsUpgrade.RESERVE,CvsUpgrade.RELOAD,CvsUpgrade.ARMOR,
                    CvsUpgrade.BOOST,CvsUpgrade.FREEZE})
                if(progress.canBuy(u))progress=progress.buy(u,progress.rank(u));
        }
    }

    private static void play(CvsBattleModel b,CvsStoryLevel story){
        for(int k=0;k<b.stars.length;k++)b.collect(k);
        for(int r=0;r<5;r++)for(int c=0;c<5;c++){
            CvsBattleModel.Defender d=b.defenders[r][c];
            if(d.slot>=0&&d.asleep)b.interact(r,c);
        }
        for(int r=0;r<5;r++)for(CvsBattleModel.Enemy e:b.enemies[r]){
            if(!CvsBattleModel.alive(e)||e.x>=6||b.obscured(r,e.x))continue;
            b.power=1;b.activateThrottle(r,1);
            b.power=3;b.activateThrottle(r,(int)e.x);
        }
        for(int c=0;c<6;c++)for(int r:story==CvsStoryLevel.FINAL_5?DIVERSION:story==CvsStoryLevel.FINAL_6?CROSSING:PRIORITY){
            if(!b.activeLane(r)||b.defenders[r][c].slot>=0)continue;
            CvsBattleModel.Kind kind=WRITER;
            if((c==0&&story.number>1)||(c==1&&story.number>=7))kind=BLOGGER;
            else if(c==5&&story.number>2)kind=ADMIN;
            else if(c>=3&&story.number>3)kind=FLOODER;
            if((story==CvsStoryLevel.FINAL_9||story==CvsStoryLevel.FINAL_5)&&c==2&&r%2==1)kind=REPOSTER;
            if(story==CvsStoryLevel.FINAL_5&&c==3)kind=MINE;
            if((story==CvsStoryLevel.NIGHT_9||story==CvsStoryLevel.WATER_7||story==CvsStoryLevel.FINAL_6)&&c==1)kind=PIERCER;
            if(story==CvsStoryLevel.FINAL_6&&c==2)kind=MINE;
            if(b.water(r)&&!b.defenders[r][c].platform)b.interact(r,c);
            for(int slot=0;slot<b.team.length;slot++)if(b.team[slot]==kind)b.place(r,c,slot);
        }
    }
}
