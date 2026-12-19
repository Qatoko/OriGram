package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsArcadeTest {
    @Test public void destroyingBloggersReducesFutureEnemyIncome(){
        CvsRaid rich=new CvsRaid(5,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        CvsRaid cut=new CvsRaid(5,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        assertEquals(2,rich.livingBloggers());assertEquals(rich.defenderStars,cut.defenderStars);
        rich.buildDelay=cut.buildDelay=1000;
        for(CvsRaid.Bot b:rich.bots)b.hp=0;
        for(CvsRaid.Bot b:cut.bots)b.hp=0;
        for(CvsRaid.Guard[] lane:cut.guards)for(CvsRaid.Guard g:lane)if(g.type==CvsRaid.BLOGGER)g.hp=0;
        int reserve=cut.defenderStars;
        assertEquals(0,cut.livingBloggers());assertEquals(reserve,cut.defenderStars);
        for(int i=0;i<12*60;i++){rich.step(1f/60);cut.step(1f/60);}
        assertEquals(2*CvsRaid.BLOGGER_INCOME,rich.defenderStars-cut.defenderStars);
        assertEquals(reserve+15,cut.defenderStars);
    }
    @Test public void enemyCannotOrderUnaffordableDefense(){
        CvsRaid b=new CvsRaid(3,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        b.defenderStars=0;b.buildDelay=0;b.step(1f/60);
        assertEquals(-1,b.building);assertEquals(0,b.defenderStars);
    }
    @Test public void damageMotionAlternatesAndSettlesBeforeFading(){
        assertEquals(-1,CvsDamageArt.nextSide(1));assertEquals(1,CvsDamageArt.nextSide(-1));
        assertEquals(0f,CvsDamageArt.fall(0),.001f);assertEquals(1f,CvsDamageArt.fall(.75f),.001f);
        assertEquals(1f,CvsDamageArt.bodyOpacity(.45f),.001f);assertEquals(0f,CvsDamageArt.bodyOpacity(1),.001f);
        assertTrue(CvsDamageArt.partY(.25f)<0);assertTrue(CvsDamageArt.partY(1)>0);
        assertEquals(0f,CvsDamageArt.partOpacity(1),.001f);
    }
    @Test public void raidDeckRestrictsPurchasesWithoutChangingReinforcements(){
        CvsRaid b=new CvsRaid(3,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        b.setDeck(new int[]{2,0});
        int balance=b.wifi;
        assertFalse(b.deploy(0,1));assertEquals(balance,b.wifi);
        assertTrue(b.deploy(0,2));assertTrue(b.deploy(1,0));
        for(int[] invalid:new int[][]{{},{1},{0,0},{0,4},{0,-1}}){
            try{b.setDeck(invalid);fail("Invalid deck accepted");}
            catch(IllegalArgumentException expected){}
        }
    }
    @Test public void removeTargetsOneBotAndNeverRefundsWifi(){
        CvsRaid b=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        assertTrue(b.deploy(0,0));
        int index=-1;for(int i=0;i<b.bots.length;i++)if(b.bots[i].hp>0&&b.bots[i].purchased)index=i;
        assertTrue(index>=0);
        int w=420,h=840,band=CvsRaid.hudHeight(w),wifi=b.wifi,points=b.points;
        float x=CvsRaid.botX(index,b.bots[index],w/5f),y=band+CvsRaid.botY(b.bots[index].x,h-2*band);
        assertEquals(index,b.botAt(x,y,w,h,1));
        assertEquals(-1,b.botAt(x,band-1,w,h,1));
        assertTrue(b.remove(index));assertFalse(b.remove(index));
        assertEquals(0,b.bots[index].hp);assertTrue(b.bots[index].death>0);
        assertEquals(wifi,b.wifi);assertEquals(points,b.points);
        assertEquals(-1,b.botAt(x,y,w,h,1));
        assertFalse(b.remove(-1));
    }
    @Test public void raidPresentationPaceSlowsTheWholeSimulation(){
        CvsRaid b=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        float before=b.nextWave;
        for(int i=0;i<60;i++)b.stepRealTime(1f/60);
        assertEquals(.65f,b.clock,.001f);
        assertEquals(before-.65f,b.nextWave,.001f);
        assertEquals(28,CvsRaid.realSeconds(18));
        assertEquals(0,CvsRaid.realSeconds(0));
    }
    @Test public void raidHudAndOutsideCanvasAreNotLaunchLanes(){
        for(int w:new int[]{320,420,1080}){
            int h=w*2,band=CvsRaid.hudHeight(w);
            for(int lane=0;lane<CvsRaid.LANES;lane++){
                float x=(lane+.5f)*w/CvsRaid.LANES;
                assertEquals(-1,CvsRaid.laneAt(x,band-1,w,h));
                assertEquals(lane,CvsRaid.laneAt(x,band,w,h));
                assertEquals(lane,CvsRaid.laneAt(x,h-band-1,w,h));
                assertEquals(-1,CvsRaid.laneAt(x,h-band,w,h));
                assertEquals(-1,CvsRaid.laneAt(x,h-1,w,h));
                assertEquals(-1,CvsRaid.laneAt(x,h,w,h));
            }
            assertEquals(-1,CvsRaid.laneAt(-1,band,w,h));
            assertEquals(-1,CvsRaid.laneAt(w,band,w,h));
            assertEquals(-1,CvsRaid.laneAt(0,band,w,band));
        }
        assertEquals(-1,CvsRaid.laneAt(0,0,0,0));
        assertEquals(-1,CvsRaid.laneAt(Float.NaN,100,420,840));
    }
    @Test public void allRaidsHaveLegalSolutionsAndStackingOneLaneLoses(){
        for(int m=1;m<=CvsRaid.MISSIONS;m++)for(int tactic=0;tactic<2;tactic++){
            CvsRaid b=new CvsRaid(m,CvsCampaignProgress.empty(CvsCampaign.BOTS));
            assertFalse(b.deploy(0,b.unlocked));
            for(int i=0;i<12000&&!b.ended();i++){
                b.step(1f/60);
                if(i%90!=0)continue;
                b.drainWifi(); // a player must pull the lever to spend new income
                int lane=i/90%5;
                if(tactic==1)b.deploy(1,0);
                else if(m==2&&i<270)b.deploy(lane,1);
                else if(m==4||m==7)b.deploy(lane,2);
                else b.deploy(lane,0);
                assertTrue(b.wifi>=0);
            }
            assertEquals("mission "+m,tactic==0,b.won);
            assertTrue(b.ended());
            assertFalse(b.deploy(0,0));
        }
    }
    @Test public void wifiMustAccumulateAndBeDrainedManually(){
        CvsRaid b=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        b.buildDelay=1000;b.nextWave=1000;b.income=.01f;
        int initial=b.wifi;
        b.step(.02f);
        assertEquals(10,b.storedWifi);assertEquals(initial,b.wifi);
        assertFalse(b.drainWifi());
        for(int i=0;i<8;i++){b.income=.01f;b.step(.02f);}
        assertEquals(90,b.storedWifi);assertFalse(b.drainWifi());
        b.income=.01f;b.step(.02f);
        assertTrue(b.canDrainWifi());assertEquals(initial,b.wifi);
        assertTrue(b.drainWifi());assertEquals(initial+100,b.wifi);
        assertEquals(0,b.storedWifi);assertFalse(b.drainWifi());
    }
    @Test public void reserveAndSurvivingFarmKeepFinalWavePlayable(){
        CvsRaid b=new CvsRaid(2,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        for(CvsRaid.Bot bot:b.bots)bot.hp=0;
        for(CvsRaid.Guard[] lane:b.guards)for(CvsRaid.Guard g:lane)g.hp=0;
        b.buildDelay=1000;
        assertTrue(b.deploy(2,1));
        b.wave=b.waves;b.wifi=0;b.storedWifi=0;b.income=0;
        CvsRaid.Bot farm=null;
        for(CvsRaid.Bot bot:b.bots)if(bot.hp>0&&bot.unit==CvsRaid.Unit.FARM)farm=bot;
        assertNotNull(farm);
        farm.timer=0;b.step(.02f);
        assertEquals(15,b.storedWifi);assertEquals(0,b.wifi);assertFalse(b.ended());
        assertFalse(b.drainWifi());
        for(int i=0;i<6;i++){farm.timer=0;b.step(.02f);}
        assertEquals(105,b.storedWifi);assertEquals(0,b.wifi);
        assertFalse(b.deploy(1,1)); // Reserve is not yet spendable.
        farm.hp=0;b.step(.02f);
        assertFalse(b.ended()); // A full reserve must not be mistaken for defeat.
        assertTrue(b.drainWifi());assertTrue(b.deploy(1,0));
    }
    @Test public void finalWaveAllowsNewFarmsButNoAutomaticIncomeOrReinforcements(){
        CvsRaid b=new CvsRaid(2,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        for(CvsRaid.Bot bot:b.bots)bot.hp=0;
        for(CvsRaid.Guard[] lane:b.guards)for(CvsRaid.Guard g:lane)g.hp=0;
        b.buildDelay=1000;b.wave=b.waves;b.nextWave=0;b.income=0;
        b.wifi=45;b.storedWifi=0;
        assertTrue(b.deploy(2,1));
        assertEquals(0,b.wifi);
        CvsRaid.Bot farm=null;
        for(CvsRaid.Bot bot:b.bots)if(bot.hp>0&&bot.unit==CvsRaid.Unit.FARM)farm=bot;
        assertNotNull(farm);
        farm.timer=0;b.step(.02f);
        assertEquals(15,b.storedWifi);
        assertEquals(0,b.wifi);assertFalse(b.ended());
        assertEquals(b.waves,b.wave);
        int living=0;
        for(CvsRaid.Bot bot:b.bots)if(bot.hp>0)living++;
        assertEquals(1,living);
        b.wifi=90;b.launch[2]=0;
        assertTrue(b.deploy(2,1));
        assertEquals(45,b.wifi);
        assertTrue(farm.farmTarget>CvsRaid.FARM_HOME);
        assertTrue(b.deploy(3,1));
        assertEquals(0,b.wifi);
    }
    @Test public void farmsPushForwardWithoutMovingOtherLanesOrChargingForBlockedPlacement(){
        CvsRaid b=new CvsRaid(2,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        for(CvsRaid.Bot bot:b.bots)bot.hp=0;
        for(CvsRaid.Guard[] lane:b.guards)for(CvsRaid.Guard g:lane)g.hp=0;
        b.buildDelay=1000;b.wave=b.waves;b.wifi=1000;
        assertTrue(b.deploy(0,1));CvsRaid.Bot first=b.bots[0];
        assertTrue(b.deploy(1,1));CvsRaid.Bot other=b.bots[1];
        b.launch[0]=0;assertTrue(b.deploy(0,1));CvsRaid.Bot second=b.bots[2];
        b.launch[0]=0;assertTrue(b.deploy(0,1));CvsRaid.Bot third=b.bots[3];
        assertEquals(CvsRaid.FARM_HOME+2*CvsRaid.FARM_GAP,first.farmTarget,.001f);
        assertEquals(CvsRaid.FARM_HOME+CvsRaid.FARM_GAP,second.farmTarget,.001f);
        assertEquals(CvsRaid.FARM_HOME,third.farmTarget,.001f);
        assertEquals(CvsRaid.FARM_HOME,other.farmTarget,.001f);
        assertEquals(CvsRaid.FARM_HOME,first.x,.001f);
        b.step(.05f);assertTrue(first.x>CvsRaid.FARM_HOME);assertTrue(first.x<first.farmTarget);
        for(int i=0;i<120;i++)b.step(1f/60);
        assertEquals(first.farmTarget,first.x,.001f);
        third.hp=0;float position=first.x;b.step(.05f);
        assertEquals(position,first.x,.001f);
        b.guards[0][0].build(0);
        // Fill remaining space, then a blocked purchase must leave both balance
        // and existing push targets untouched.
        int attempts=0;
        while(attempts++<64){
            b.launch[0]=0;
            if(!b.deploy(0,1))break;
        }
        assertTrue(attempts<64);
        int reserve=b.wifi;float target=first.farmTarget;
        b.launch[0]=0;assertFalse(b.deploy(0,1));
        assertEquals(reserve,b.wifi);assertEquals(target,first.farmTarget,.001f);
    }
    @Test public void finalWaveWithoutFundsOrFarmLoses(){
        CvsRaid b=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        for(CvsRaid.Bot bot:b.bots)bot.hp=0;
        b.wave=b.waves;b.wifi=0;b.storedWifi=15;b.income=0;
        b.step(.02f);
        assertEquals(15,b.storedWifi);assertTrue(b.lost);
        assertFalse(b.drainWifi());
    }
    @Test public void finalWaveDefenseTargetsLivingFarm(){
        CvsRaid b=new CvsRaid(2,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        for(CvsRaid.Bot bot:b.bots)bot.hp=0;
        for(CvsRaid.Guard[] lane:b.guards)for(CvsRaid.Guard g:lane)g.hp=0;
        assertTrue(b.deploy(3,1));
        b.wave=b.waves;b.buildDelay=0;b.defenderStars=100;
        b.step(.02f);
        assertEquals(3,b.building);
    }
    @Test public void reinforcementIsTelegraphedAndCostsBudget(){
        CvsRaid b=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        b.breaches[4]=2;
        int budget=b.defenderStars;
        for(int i=0;i<450;i++)b.step(1f/60);
        assertEquals(4,b.building);assertEquals(0,b.guards[4][b.slot].hp);
        assertEquals(budget-CvsRaid.guardPrice(b.buildType),b.defenderStars);
        int slot=b.slot;
        for(int i=0;i<150;i++)b.step(1f/60);
        assertTrue(b.guards[4][slot].hp>0);assertTrue(b.defenderStars>=0);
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
