package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsArcadeTest {
    @Test public void allRaidsHaveLegalSolutionsAndStackingOneLaneLoses(){
        for(int m=1;m<=CvsRaid.MISSIONS;m++)for(int tactic=0;tactic<2;tactic++){
            CvsRaid b=new CvsRaid(m,CvsCampaignProgress.empty(CvsCampaign.BOTS));
            assertFalse(b.deploy(0,b.unlocked));
            for(int i=0;i<12000&&!b.ended();i++){
                b.step(1f/60);
                if(i%90!=0)continue;
                int lane=i/90%5;
                if(tactic==1)b.deploy(1,0);
                else if(m==2&&i<270)b.deploy(lane,1);
                else if(m==4||m==7)b.deploy(lane,2);
                else b.deploy(lane,0);
                assertTrue(b.traffic>=0);
            }
            assertEquals("mission "+m,tactic==0,b.won);
            assertTrue(b.ended());
            assertFalse(b.deploy(0,0));
        }
    }
    @Test public void reserveCanBeSpentAfterIncomeStops(){
        CvsRaid b=new CvsRaid(2,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        assertTrue(b.deploy(2,1));
        for(int i=0;i<3600;i++)b.step(1f/60);
        assertFalse(b.producing());assertFalse(b.ended());
        int reserve=b.traffic;
        assertFalse(b.deploy(1,1));assertTrue(b.deploy(1,0));
        for(int i=0;i<1200;i++)b.step(1f/60);
        assertEquals(reserve-20,b.traffic);
    }
    @Test public void reinforcementIsTelegraphedAndCostsBudget(){
        CvsRaid b=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        b.breaches[4]=2;
        int budget=b.budget;
        for(int i=0;i<450;i++)b.step(1f/60);
        assertEquals(4,b.building);assertEquals(0,b.guards[4][b.slot].hp);
        for(int i=0;i<150;i++)b.step(1f/60);
        assertEquals(budget-1,b.budget);assertTrue(b.guards[4][b.slot].hp>0);
    }
    @Test public void packetsAreLocalAndCannotChargeTwice(){
        CvsPackets b=new CvsPackets(false,1);
        for(int i=0;i<25;i++)if(b.cells[i]){b.tap(i);b.tap(i);break;}
        assertEquals(2,b.lives);
        for(int i=0;i<25;i++)if(!b.cells[i])b.tap(i);
        assertEquals(0,b.remaining);assertTrue(b.ended());
    }
    @Test public void switchesNeverWrapAcrossEdges(){
        CvsPackets b=new CvsPackets(true,17);
        boolean left=b.cells[4],right=b.cells[5];
        b.tap(4);assertEquals(!left,b.cells[4]);assertEquals(right,b.cells[5]);
        b.tap(4);assertEquals(left,b.cells[4]);
    }
    @Test public void endlessRestartsWithoutPayingForClearedWavesTwice(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableLevel(false);b.level.endless=true;
        for(int t=0;t<40000&&b.level.rounds<2;t++){
            b.step(1f/60);
            for(CvsBattleModel.Enemy[] lane:b.enemies)for(CvsBattleModel.Enemy e:lane)
                if(CvsBattleModel.alive(e))b.hurt(e,2000,false);
        }
        assertEquals(2,b.level.rounds);assertEquals(250+350*2,b.balance);
        assertTrue(b.running());assertFalse(b.level.bossStarted);
    }
}
