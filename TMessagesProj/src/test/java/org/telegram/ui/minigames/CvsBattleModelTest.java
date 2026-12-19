package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBattleModelTest {
    private static void run(CvsBattleModel b, float seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) b.step(1f / 60);
    }

    @Test public void placementIsAtomicAndRemovalDoesNotRefund() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.place(0, 0, 0));
        assertEquals(50, b.balance);
        assertFalse(b.place(0, 1, 0));
        assertFalse(b.place(0, 0, 0));
        assertTrue(b.remove(0, 0));
        assertEquals(50, b.balance);
        assertFalse(b.remove(0, 0));
        assertFalse(b.place(0, 0, 0));
    }

    @Test public void starsAreCollectedOnceAndCooldownExpires() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.BLOGGER});
        assertTrue(b.place(0, 0, 0));
        run(b, 4.1f);
        int start = b.balance;
        int collected = 0;
        for (int i = 0; i < b.stars.length; i++) if (b.collect(i)) {
            collected++;
            assertFalse(b.collect(i));
        }
        assertTrue(collected >= 2);
        assertEquals(start + collected * 25, b.balance);
        assertTrue(b.canPlace(0));
    }

    @Test public void enemyStopsAtBarrierAndDamagesIt() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        assertTrue(b.place(0, 8, 0));
        run(b, 12f);
        assertTrue(b.enemies[0].active);
        assertEquals(9.1f, b.enemies[0].x, .04f);
        assertTrue(b.defenders[0][8].hp < CvsBattleModel.Kind.ADMIN.hp);
        assertTrue(b.defenders[0][8].hp > 0);
    }

    @Test public void writerCanDefeatEnemy() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.place(0, 0, 0));
        run(b, 18f);
        assertTrue(b.kills >= 1);
    }
}
