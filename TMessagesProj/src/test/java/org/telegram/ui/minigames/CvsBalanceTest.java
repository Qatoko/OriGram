package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBalanceTest {
    @Test public void chapterPricesAndEconomyAreConsistent(){
        CvsBattleModel.Kind writer=CvsBattleModel.Kind.WRITER,blogger=CvsBattleModel.Kind.BLOGGER;
        assertEquals(100,CvsBattleModel.storyPrice(1,writer));
        assertEquals(100,CvsBattleModel.storyPrice(6,writer));
        assertEquals(125,CvsBattleModel.storyPrice(17,writer));
        assertEquals(50,CvsBattleModel.storyPrice(46,blogger));
        assertEquals(17f,CvsBattleModel.bloggerPeriod(1),0f);
        assertEquals(23f,CvsBattleModel.bloggerPeriod(46),0f);
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{writer,blogger});
        b.enableStory(CvsStoryLevel.FOG_1);
        assertEquals(18f,b.skyInterval,0f);
        b.balance=b.placementPrice(0)-1;
        assertFalse(b.canPlace(0));
        b.balance=b.placementPrice(0);
        assertTrue(b.place(0,2,0));assertEquals(0,b.balance);
        b.balance=50;assertTrue(b.place(1,0,1));assertEquals(0,b.balance);
    }
    private static void run(CvsBattleModel b, float seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) b.step(1f / 60f);
    }

    @Test public void initialEconomyIsLevelSpecificAndIdempotent() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertEquals(150, b.balance);
        b.enableLevel();
        assertEquals(250, b.balance);
        assertTrue(b.place(0, 0, 0));
        b.enableLevel();
        assertEquals(150, b.balance);
        run(b, 12.1f);
        int stars = 0;
        for (int i = 0; i < b.stars.length; i++) if (b.collect(i)) stars++;
        assertEquals(2, stars);
        assertEquals(250, b.balance);
    }

    @Test public void waveRewardIsPaidOnlyOnce() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableLevel();
        for(int tick=0;tick<6000&&!b.level.waitingForClear;tick++)b.level.advance(b,1f/60);
        assertTrue(b.level.waitingForClear);
        assertEquals(250,b.balance);
        for(CvsBattleModel.Enemy[] lane:b.enemies)for(CvsBattleModel.Enemy e:lane)e.active=false;
        b.level.advance(b,1f/60);
        assertEquals(300, b.balance);
        assertEquals(1, b.level.cleared);
        assertFalse(b.level.preparing);
        assertEquals(2, b.level.wave);
        b.level.advance(b, 1f / 60f);
        assertEquals(300, b.balance);
    }

    @Test public void teamAdviceIsNotAPlacementRestriction() {
        assertEquals(CvsTeamAdvice.Advice.ADD_ATTACKER, CvsTeamAdvice.evaluate(
            new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN, CvsBattleModel.Kind.BLOGGER}));
        assertEquals(CvsTeamAdvice.Advice.ADD_ECONOMY, CvsTeamAdvice.evaluate(
            new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER, CvsBattleModel.Kind.SILENT}));
        assertEquals(CvsTeamAdvice.Advice.READY, CvsTeamAdvice.evaluate(
            new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER, CvsBattleModel.Kind.SILENT, CvsBattleModel.Kind.BLOGGER}));
    }
}
