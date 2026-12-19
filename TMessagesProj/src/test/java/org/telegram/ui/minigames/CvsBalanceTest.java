package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBalanceTest {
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
